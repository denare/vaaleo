import { describe, expect, it } from "vitest";
import { handleRequest } from "../src/index";
import { createTestEnv, NodeSqliteExecutor } from "./sqlite-harness";

function makeValidJpegBase64(width = 64, height = 64): string {
  // Minimal valid JPEG with SOI, SOF0 (width x height), EOI
  const bytes = new Uint8Array([
    0xff, 0xd8, // SOI
    0xff, 0xc0, // SOF0
    0x00, 0x0b, // length = 11
    0x08, // precision
    (height >> 8) & 0xff,
    height & 0xff,
    (width >> 8) & 0xff,
    width & 0xff,
    0x01, 0x01, 0x11, 0x00,
    0xff, 0xd9, // EOI
  ]);
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin);
}

function mockWeatherPayload(temp = 28.4) {
  const nowSec = Math.floor(Date.now() / 1000) - 60;
  return {
    current: {
      time: nowSec,
      temperature_2m: temp,
      relative_humidity_2m: 72,
      wind_speed_10m: 11.5,
      precipitation_probability: 35,
    },
    daily: {
      temperature_2m_min: [23.0],
      temperature_2m_max: [31.0],
      precipitation_probability_max: [45],
    },
  };
}

describe("Cloudflare Workers Gateway API integration", () => {
  it("serves /health with capability flags and security headers", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec);
    const res = await handleRequest(new Request("https://gw.test/health"), env);
    expect(res.status).toBe(200);
    expect(res.headers.get("X-Content-Type-Options")).toBe("nosniff");
    expect(res.headers.get("Cache-Control")).toBe("no-store");
    const body = (await res.json()) as Record<string, unknown>;
    expect(body).toMatchObject({
      status: "up",
      ai: "gemini",
      aiTier: "free",
      weather: true,
      durableQuota: true,
      endpoints: { weather: true, intent: true, tag: false, assistant: false },
    });
    exec.close();
  });

  it("handles /weather for Tanzanian cities, caches for 1 hour, and includes Open-Meteo attribution", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec);
    let upstreamCalls = 0;
    const mockFetch: typeof fetch = async (input) => {
      upstreamCalls++;
      const url = String(input);
      expect(url).toContain("api.open-meteo.com/v1/forecast");
      expect(url).toContain("-6.1700"); // Dodoma
      return Response.json(mockWeatherPayload(26.5));
    };

    const req1 = new Request("https://gw.test/weather", {
      method: "POST",
      headers: { "Content-Type": "text/plain", "CF-Connecting-IP": "198.51.100.5" },
      body: "Dodoma",
    });
    const res1 = await handleRequest(req1, env, mockFetch);
    expect(res1.status).toBe(200);
    const w1 = (await res1.json()) as Record<string, unknown>;
    expect(w1.city).toBe("Dodoma");
    expect(w1.temp).toBe(26.5);
    expect(w1.attribution).toBe("Open-Meteo (CC BY 4.0)");
    expect(upstreamCalls).toBe(1);

    // Second request for Dodoma hits SQLite cache (no second upstream call)
    const req2 = new Request("https://gw.test/weather", {
      method: "POST",
      headers: { "Content-Type": "text/plain", "CF-Connecting-IP": "198.51.100.6" },
      body: "dodoma",
    });
    const res2 = await handleRequest(req2, env, mockFetch);
    expect(res2.status).toBe(200);
    expect(upstreamCalls).toBe(1);

    // Invalid city rejected with 400
    const badRes = await handleRequest(
      new Request("https://gw.test/weather", {
        method: "POST",
        headers: { "Content-Type": "text/plain" },
        body: "12345!!!",
      }),
      env,
      mockFetch
    );
    expect(badRes.status).toBe(400);
    exec.close();
  });

  it("enforces Gemini free-tier privacy boundaries: allows sanitized /intent, blocks /tag and /assistant", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec, { AI_DATA_TIER: "free" });
    let geminiCalls = 0;
    const mockFetch: typeof fetch = async (input) => {
      geminiCalls++;
      expect(String(input)).toContain("generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent");
      return Response.json({
        candidates: [{ content: { parts: [{ text: "3" }] } }],
      });
    };

    const enroll = async (inst?: string, key?: string) => {
      const headers: Record<string, string> = {
        "Content-Type": "text/plain",
        "CF-Connecting-IP": "198.51.100.20",
      };
      if (inst) headers["X-Installation"] = inst;
      if (key) headers["X-Installation-Key"] = key;
      const r = await handleRequest(
        new Request("https://gw.test/session", { method: "POST", headers, body: "start" }),
        env,
        mockFetch
      );
      expect(r.status).toBe(200);
      return (await r.json()) as { token: string; installation: string; secret: string };
    };

    // 1. Valid non-sensitive /intent works on free tier
    const s1 = await enroll();
    const intentRes = await handleRequest(
      new Request("https://gw.test/intent", {
        method: "POST",
        headers: {
          "Content-Type": "text/plain",
          "CF-Connecting-IP": "198.51.100.20",
          Authorization: `Bearer ${s1.token}`,
          "X-Installation": s1.installation,
        },
        body: "swap shoes please",
      }),
      env,
      mockFetch
    );
    expect(intentRes.status).toBe(200);
    expect(await intentRes.json()).toEqual({ kind: 3 });
    expect(geminiCalls).toBe(1);

    // 2. PII in /intent is rejected on free tier without calling Gemini
    const s2 = await enroll(s1.installation, s1.secret);
    const piiRes = await handleRequest(
      new Request("https://gw.test/intent", {
        method: "POST",
        headers: {
          "Content-Type": "text/plain",
          "CF-Connecting-IP": "198.51.100.20",
          Authorization: `Bearer ${s2.token}`,
          "X-Installation": s1.installation,
        },
        body: "email me at alice@example.com about my shirt",
      }),
      env,
      mockFetch
    );
    expect(piiRes.status).toBe(400);
    expect(geminiCalls).toBe(1);

    // 3. /tag (personal photo) blocked on free tier with 503 before touching Gemini
    const s3 = await enroll(s1.installation, s1.secret);
    const tagRes = await handleRequest(
      new Request("https://gw.test/tag", {
        method: "POST",
        headers: {
          "Content-Type": "text/plain",
          "CF-Connecting-IP": "198.51.100.20",
          Authorization: `Bearer ${s3.token}`,
          "X-Installation": s1.installation,
        },
        body: makeValidJpegBase64(),
      }),
      env,
      mockFetch
    );
    expect(tagRes.status).toBe(503);
    expect(geminiCalls).toBe(1);

    // 4. /assistant (private wardrobe) blocked on free tier with 503 before touching Gemini
    const s4 = await enroll(s1.installation, s1.secret);
    const assistRes = await handleRequest(
      new Request("https://gw.test/assistant", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "CF-Connecting-IP": "198.51.100.20",
          Authorization: `Bearer ${s4.token}`,
          "X-Installation": s1.installation,
        },
        body: JSON.stringify({ message: "Wedding outfit", language: "en", wardrobe: [] }),
      }),
      env,
      mockFetch
    );
    expect(assistRes.status).toBe(503);
    expect(geminiCalls).toBe(1);
    exec.close();
  });

  it("supports /tag and /assistant with strict validation when AI_DATA_TIER=paid", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec, { AI_DATA_TIER: "paid" });
    const mockFetch: typeof fetch = async (_input, init) => {
      const bodyStr = String(init?.body ?? "");
      if (bodyStr.includes("inline_data")) {
        return Response.json({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      kind: 0,
                      name: "Blue Shirt",
                      color: "blue",
                      dress: 2,
                      weatherFit: "warm",
                      occasions: "office,invalid_occ,meeting",
                    }),
                  },
                ],
              },
            },
          ],
        });
      }
      return Response.json({
        candidates: [
          {
            content: {
              parts: [
                {
                  text: JSON.stringify({
                    tool: "get_outfit_suggestions",
                    args: {
                      occasion: 3,
                      anchorId: "real-id-1",
                      excludeIds: ["real-id-2", "fabricated-id"],
                    },
                    reply: "Here is a wedding look.",
                  }),
                },
              ],
            },
          },
        ],
      });
    };

    const s1 = (await (
      await handleRequest(
        new Request("https://gw.test/session", {
          method: "POST",
          headers: { "Content-Type": "text/plain" },
          body: "start",
        }),
        env,
        mockFetch
      )
    ).json()) as { token: string; installation: string; secret: string };

    // Valid JPEG /tag
    const tagRes = await handleRequest(
      new Request("https://gw.test/tag", {
        method: "POST",
        headers: {
          "Content-Type": "text/plain",
          Authorization: `Bearer ${s1.token}`,
          "X-Installation": s1.installation,
        },
        body: makeValidJpegBase64(512, 512),
      }),
      env,
      mockFetch
    );
    expect(tagRes.status).toBe(200);
    const tagged = (await tagRes.json()) as Record<string, unknown>;
    expect(tagged.kind).toBe(0);
    expect(tagged.occasions).toBe("office,meeting");

    // /assistant strips fabricated IDs
    const s2 = (await (
      await handleRequest(
        new Request("https://gw.test/session", {
          method: "POST",
          headers: {
            "Content-Type": "text/plain",
            "X-Installation": s1.installation,
            "X-Installation-Key": s1.secret,
          },
          body: "start",
        }),
        env,
        mockFetch
      )
    ).json()) as { token: string };

    const assistRes = await handleRequest(
      new Request("https://gw.test/assistant", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${s2.token}`,
          "X-Installation": s1.installation,
        },
        body: JSON.stringify({
          message: "Wedding outfit",
          language: "en",
          wardrobe: [
            { id: "real-id-1", name: "White Kanzu", kind: 2, color: "white", dress: 3, warmth: 1 },
            { id: "real-id-2", name: "Sneakers", kind: 3, color: "black", dress: 1, warmth: 1 },
          ],
        }),
      }),
      env,
      mockFetch
    );
    expect(assistRes.status).toBe(200);
    const assisted = (await assistRes.json()) as {
      tool: string;
      args: { anchorId: string; excludeIds: string[] };
    };
    expect(assisted.tool).toBe("get_outfit_suggestions");
    expect(assisted.args.anchorId).toBe("real-id-1");
    expect(assisted.args.excludeIds).toEqual(["real-id-2"]);
    exec.close();
  });

  it("supports emergency AI kill switch without breaking weather or /health", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec, { AI_ENABLED: "false" });
    const mockFetch: typeof fetch = async () => Response.json(mockWeatherPayload(29.0));

    const health = (await (
      await handleRequest(new Request("https://gw.test/health"), env, mockFetch)
    ).json()) as Record<string, unknown>;
    expect(health.ai).toBe("none");
    expect(health.weather).toBe(true);

    const sessRes = await handleRequest(
      new Request("https://gw.test/session", {
        method: "POST",
        headers: { "Content-Type": "text/plain" },
        body: "start",
      }),
      env,
      mockFetch
    );
    expect(sessRes.status).toBe(503);

    const weatherRes = await handleRequest(
      new Request("https://gw.test/weather", {
        method: "POST",
        headers: { "Content-Type": "text/plain" },
        body: "Dar es Salaam",
      }),
      env,
      mockFetch
    );
    expect(weatherRes.status).toBe(200);
    exec.close();
  });

  it("protects private analytics endpoints and rejects extra fields in /analytics/ping", async () => {
    const exec = new NodeSqliteExecutor();
    const env = createTestEnv(exec);

    // Reject extra fields in /analytics/ping
    const badPing = await handleRequest(
      new Request("https://gw.test/analytics/ping", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          installId: "33333333-3333-4333-8333-333333333333",
          appVersion: "0.1.0-beta.3",
          gps: "-6.79,39.21",
        }),
      }),
      env
    );
    expect(badPing.status).toBe(400);

    // Valid ping
    const goodPing = await handleRequest(
      new Request("https://gw.test/analytics/ping", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          installId: "33333333-3333-4333-8333-333333333333",
          appVersion: "0.1.0-beta.3",
        }),
      }),
      env
    );
    expect(goodPing.status).toBe(200);

    // Admin analytics without auth -> 401
    const unauth = await handleRequest(new Request("https://gw.test/admin/analytics"), env);
    expect(unauth.status).toBe(401);

    // Admin analytics when secret not configured -> 503 (fail-closed)
    const noSecretEnv = createTestEnv(exec, { ADMIN_ANALYTICS_SECRET: "" });
    const unconfigured = await handleRequest(
      new Request("https://gw.test/admin/analytics", {
        headers: { Authorization: "Bearer anything" },
      }),
      noSecretEnv
    );
    expect(unconfigured.status).toBe(503);

    // Valid admin auth -> JSON & HTML dashboard
    const authJson = await handleRequest(
      new Request("https://gw.test/admin/analytics", {
        headers: { Authorization: `Bearer ${env.ADMIN_ANALYTICS_SECRET}` },
      }),
      env
    );
    expect(authJson.status).toBe(200);
    const stats = (await authJson.json()) as {
      installations: { optedInActive: number };
      disclaimer: string;
    };
    expect(stats.installations.optedInActive).toBe(1);
    expect(stats.disclaimer).toContain("not unique human users");

    const authHtml = await handleRequest(
      new Request("https://gw.test/admin/dashboard", {
        headers: { Authorization: `Bearer ${env.ADMIN_ANALYTICS_SECRET}` },
      }),
      env
    );
    expect(authHtml.status).toBe(200);
    expect(authHtml.headers.get("Content-Security-Policy")).toContain("default-src 'none'");
    const html = await authHtml.text();
    expect(html).toContain("VaaLeo Private Usage Analytics");
    expect(html).toContain("0.1.0-beta.3");
    exec.close();
  });
});
