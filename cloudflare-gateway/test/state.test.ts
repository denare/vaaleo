import { describe, expect, it } from "vitest";
import { GatewayStateCore } from "../src/state";
import { GatewayError, parseConfig } from "../src/types";
import { NodeSqliteExecutor } from "./sqlite-harness";
import { mkdtempSync, rmSync } from "node:fs";
import { join } from "node:path";
import { tmpdir } from "node:os";

const baseCfg = parseConfig({ GATEWAY_STATE: {} as DurableObjectNamespace });

describe("GatewayStateCore (SQLite-backed Durable Object logic)", () => {
  it("persists installations, enforces cryptographic keys, and survives restart", async () => {
    const dir = mkdtempSync(join(tmpdir(), "vaaleo-do-"));
    const dbPath = join(dir, "state.sqlite");
    try {
      const exec1 = new NodeSqliteExecutor(dbPath);
      const core1 = new GatewayStateCore(exec1);
      const now = 1_800_000_000_000;

      const s1 = await core1.enroll("10.0.0.1", null, null, baseCfg, now);
      expect(s1.installation).toBeTruthy();
      expect(s1.secret.length).toBeGreaterThanOrEqual(40);
      expect(s1.token).toBeTruthy();

      // Simulate Durable Object eviction / restart by opening a fresh core on the same SQLite DB
      exec1.close();
      const exec2 = new NodeSqliteExecutor(dbPath);
      const core2 = new GatewayStateCore(exec2);

      // Returning installation with wrong key fails with 401
      await expect(
        core2.enroll("10.0.0.2", s1.installation, "wrong-key", baseCfg, now + 1000)
      ).rejects.toMatchObject({ status: 401 });

      // Returning installation with valid key succeeds and returns empty secret
      const s2 = await core2.enroll("10.0.0.2", s1.installation, s1.secret, baseCfg, now + 2000);
      expect(s2.installation).toBe(s1.installation);
      expect(s2.secret).toBe("");
      expect(s2.token).not.toBe(s1.token);

      exec2.close();
    } finally {
      rmSync(dir, { recursive: true, force: true });
    }
  });

  it("enforces single-use Bearer token replay protection and 90s expiry", async () => {
    const exec = new NodeSqliteExecutor();
    const core = new GatewayStateCore(exec);
    const now = 1_800_000_000_000;

    const session = await core.enroll("198.51.100.10", null, null, baseCfg, now);
    const consumed = await core.consumeGrant(
      "198.51.100.10",
      `Bearer ${session.token}`,
      session.installation,
      baseCfg,
      now + 10_000
    );
    expect(consumed.installation).toBe(session.installation);

    // Replaying the same token must fail with 401
    await expect(
      core.consumeGrant(
        "198.51.100.10",
        `Bearer ${session.token}`,
        session.installation,
        baseCfg,
        now + 11_000
      )
    ).rejects.toMatchObject({ status: 401 });

    // Expired token (> 90s) must fail with 401
    const s2 = await core.enroll(
      "198.51.100.10",
      session.installation,
      session.secret,
      baseCfg,
      now + 12_000
    );
    await expect(
      core.consumeGrant(
        "198.51.100.10",
        `Bearer ${s2.token}`,
        s2.installation,
        baseCfg,
        now + 105_000
      )
    ).rejects.toMatchObject({ status: 401 });

    exec.close();
  });

  it("enforces per-installation hourly/daily and global AI quotas", async () => {
    const exec = new NodeSqliteExecutor();
    const core = new GatewayStateCore(exec);
    const cfg = {
      ...baseCfg,
      installHourlyCap: 2,
      installDailyCap: 3,
      aiHourlyCap: 2,
      aiDailyCap: 3,
    };
    const now = 1_800_000_000_000;

    const s1 = await core.enroll("203.0.113.1", null, null, cfg, now);
    await core.enroll("203.0.113.1", s1.installation, s1.secret, cfg, now + 1000);
    // 3rd grant in same hour exceeds installHourlyCap=2
    await expect(
      core.enroll("203.0.113.1", s1.installation, s1.secret, cfg, now + 2000)
    ).rejects.toMatchObject({ status: 429 });

    // Next hour allows 1 more, then hits installDailyCap=3
    const nextHour = now + 3_600_000;
    await core.enroll("203.0.113.1", s1.installation, s1.secret, cfg, nextHour);
    await expect(
      core.enroll("203.0.113.1", s1.installation, s1.secret, cfg, nextHour + 1000)
    ).rejects.toMatchObject({ status: 429 });

    // Global AI quota
    core.reserveAi(cfg, nextHour);
    core.reserveAi(cfg, nextHour);
    expect(() => core.reserveAi(cfg, nextHour)).toThrow(GatewayError);
    exec.close();
  });

  it("tracks analytics, respects deletion, and prunes individual records after retention window", async () => {
    const exec = new NodeSqliteExecutor();
    const core = new GatewayStateCore(exec);
    const cfg = { ...baseCfg, analyticsRetentionDays: 30 };
    const day1 = Date.UTC(2026, 5, 1, 12, 0, 0);
    const id1 = "11111111-1111-4111-8111-111111111111";
    const id2 = "22222222-2222-4222-8222-222222222222";

    const p1 = await core.pingAnalytics("192.0.2.1", id1, "0.1.0-beta.3", null, cfg, day1);
    expect(p1.key.length).toBeGreaterThanOrEqual(40);
    await core.pingAnalytics("192.0.2.2", id2, "0.1.0-beta.3", null, cfg, day1);
    core.recordRequest("weather", false, day1);
    core.recordRequest("ai", false, day1);
    core.recordRequest("ai", true, day1);

    const summary1 = core.getAnalyticsSummary(cfg, day1);
    expect(summary1.installations.optedInActive).toBe(2);
    expect(summary1.installations.dailyActive).toBe(2);
    expect(summary1.requests.today.total).toBe(3);
    expect(summary1.requests.today.ai).toBe(2);
    expect(summary1.requests.today.weather).toBe(1);
    expect(summary1.requests.today.errors).toBe(1);
    expect(summary1.appVersions).toEqual([{ version: "0.1.0-beta.3", installations: 2 }]);

    // Delete id1 with wrong key -> 401
    await expect(
      core.deleteAnalytics("192.0.2.1", id1, "wrong-key", cfg, day1 + 1000)
    ).rejects.toMatchObject({ status: 401 });

    // Delete id1 with right key -> deleted
    const del = await core.deleteAnalytics("192.0.2.1", id1, p1.key, cfg, day1 + 2000);
    expect(del.deleted).toBe(true);
    expect(core.getAnalyticsSummary(cfg, day1 + 3000).installations.optedInActive).toBe(1);

    // 31 days later: id2 individual record pruned, but aggregated all-time request history preserved
    const day32 = day1 + 31 * 86_400_000;
    const summaryLater = core.getAnalyticsSummary(cfg, day32);
    expect(summaryLater.installations.optedInActive).toBe(0);
    expect(summaryLater.requests.allTime.total).toBe(3);
    exec.close();
  });
});
