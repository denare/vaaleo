import { generateSecret, isUuid, sha256Base64Url, verifySecretHash } from "./crypto";
import {
  GatewayError,
  type AnalyticsSummary,
  type Env,
  type GatewayConfig,
  type RequestCounts,
  type SessionResponse,
  type WeatherResult,
} from "./types";

const MAX_INSTALLATIONS = 10_000;
const MAX_IPS = 5_000;
const MAX_GRANTS = 500;
const MAX_WEATHER_CACHE = 200;
const INSTALL_TTL_HOURS = 30 * 24;
const GRANT_TTL_MS = 90_000;
const WEATHER_TTL_MS = 3_600_000;

export interface SqlCursor {
  toArray(): Array<Record<string, unknown>>;
}

export interface SqlExecutor {
  exec(query: string, ...bindings: unknown[]): SqlCursor;
}

function utcDay(ms: number): string {
  return new Date(ms).toISOString().slice(0, 10);
}

function utcMonth(ms: number): string {
  return new Date(ms).toISOString().slice(0, 7);
}

function utcYear(ms: number): string {
  return new Date(ms).toISOString().slice(0, 4);
}

function errorRate(errors: number, total: number): number {
  if (total <= 0) return 0;
  return Math.round((errors / total) * 1000) / 10;
}

function toCounts(total: number, ai: number, weather: number, errors: number): RequestCounts {
  return {
    total,
    ai,
    weather,
    errors,
    errorRatePercent: errorRate(errors, total),
  };
}

export class GatewayStateCore {
  private readonly sql: SqlExecutor;
  private initialized = false;

  constructor(sql: SqlExecutor) {
    this.sql = sql;
  }

  private ensureSchema(): void {
    if (this.initialized) return;
    this.sql.exec(`
      CREATE TABLE IF NOT EXISTS installations (
        id TEXT PRIMARY KEY,
        secret_hash TEXT NOT NULL,
        last_seen_hour INTEGER NOT NULL,
        hour_window INTEGER NOT NULL,
        hour_count INTEGER NOT NULL,
        day_window INTEGER NOT NULL,
        day_count INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS grants (
        token_hash TEXT PRIMARY KEY,
        installation_id TEXT NOT NULL,
        ip TEXT NOT NULL,
        expires_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS ip_usage (
        ip TEXT PRIMARY KEY,
        hour_window INTEGER NOT NULL,
        total_count INTEGER NOT NULL,
        unauth_count INTEGER NOT NULL,
        enroll_count INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS global_quota (
        id INTEGER PRIMARY KEY CHECK (id = 1),
        hour_window INTEGER NOT NULL,
        day_window INTEGER NOT NULL,
        ai_hour_spent INTEGER NOT NULL,
        ai_day_spent INTEGER NOT NULL,
        weather_hour_spent INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS weather_cache (
        city_key TEXT PRIMARY KEY,
        payload_json TEXT NOT NULL,
        fetched_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS analytics_installs (
        install_id TEXT PRIMARY KEY,
        key_hash TEXT NOT NULL,
        app_version TEXT NOT NULL,
        last_day TEXT NOT NULL,
        last_month TEXT NOT NULL,
        last_year TEXT NOT NULL,
        updated_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS analytics_daily (
        day TEXT PRIMARY KEY,
        total_requests INTEGER NOT NULL DEFAULT 0,
        ai_requests INTEGER NOT NULL DEFAULT 0,
        weather_requests INTEGER NOT NULL DEFAULT 0,
        error_count INTEGER NOT NULL DEFAULT 0
      );
    `);
    this.initialized = true;
  }

  private rollWindows(nowMs: number, retentionDays: number): { hour: number; day: number } {
    this.ensureSchema();
    const hour = Math.floor(nowMs / 3_600_000);
    const day = Math.floor(nowMs / 86_400_000);
    const rows = this.sql
      .exec("SELECT hour_window, day_window FROM global_quota WHERE id = 1")
      .toArray();

    if (rows.length === 0) {
      this.sql.exec(
        "INSERT INTO global_quota (id, hour_window, day_window, ai_hour_spent, ai_day_spent, weather_hour_spent) VALUES (1, ?, ?, 0, 0, 0)",
        hour,
        day
      );
    } else {
      const prevHour = Number(rows[0].hour_window);
      const prevDay = Number(rows[0].day_window);
      if (prevHour !== hour || prevDay !== day) {
        if (prevHour !== hour) {
          this.sql.exec("DELETE FROM ip_usage WHERE hour_window != ?", hour);
          this.sql.exec(
            "DELETE FROM installations WHERE ? - last_seen_hour >= ?",
            hour,
            INSTALL_TTL_HOURS
          );
          this.sql.exec("DELETE FROM grants WHERE expires_at <= ?", nowMs);
          this.sql.exec(
            "UPDATE global_quota SET hour_window = ?, ai_hour_spent = 0, weather_hour_spent = 0 WHERE id = 1",
            hour
          );
        }
        if (prevDay !== day) {
          this.sql.exec(
            "UPDATE global_quota SET day_window = ?, ai_day_spent = 0 WHERE id = 1",
            day
          );
        }
      }
    }

    // Prune individual analytics installation records past retention window
    const cutoffMs = nowMs - retentionDays * 86_400_000;
    this.sql.exec("DELETE FROM analytics_installs WHERE updated_at < ?", cutoffMs);

    return { hour, day };
  }

  private incrementIp(
    ip: string,
    hour: number,
    cfg: GatewayConfig,
    opts: { unauth?: boolean; enroll?: boolean }
  ): void {
    const existing = this.sql
      .exec(
        "SELECT hour_window, total_count, unauth_count, enroll_count FROM ip_usage WHERE ip = ?",
        ip
      )
      .toArray();

    if (existing.length === 0) {
      const countRow = this.sql.exec("SELECT COUNT(*) AS c FROM ip_usage").toArray();
      if (Number(countRow[0]?.c ?? 0) >= MAX_IPS) {
        throw new GatewayError(429);
      }
      const total = 1;
      const unauth = opts.unauth ? 1 : 0;
      const enroll = opts.enroll ? 1 : 0;
      this.sql.exec(
        "INSERT INTO ip_usage (ip, hour_window, total_count, unauth_count, enroll_count) VALUES (?, ?, ?, ?, ?)",
        ip,
        hour,
        total,
        unauth,
        enroll
      );
      if (
        total > cfg.ipHourlyCap ||
        (opts.unauth && unauth > cfg.ipUnauthHourlyCap) ||
        (opts.enroll && enroll > cfg.ipEnrollHourlyCap)
      ) {
        throw new GatewayError(429);
      }
      return;
    }

    const row = existing[0];
    const sameHour = Number(row.hour_window) === hour;
    const total = (sameHour ? Number(row.total_count) : 0) + 1;
    const unauth = (sameHour ? Number(row.unauth_count) : 0) + (opts.unauth ? 1 : 0);
    const enroll = (sameHour ? Number(row.enroll_count) : 0) + (opts.enroll ? 1 : 0);

    this.sql.exec(
      "UPDATE ip_usage SET hour_window = ?, total_count = ?, unauth_count = ?, enroll_count = ? WHERE ip = ?",
      hour,
      total,
      unauth,
      enroll,
      ip
    );

    if (
      total > cfg.ipHourlyCap ||
      (opts.unauth && unauth > cfg.ipUnauthHourlyCap) ||
      (opts.enroll && enroll > cfg.ipEnrollHourlyCap)
    ) {
      throw new GatewayError(429);
    }
  }

  checkIp(ip: string, authenticated: boolean, cfg: GatewayConfig, nowMs = Date.now()): void {
    const { hour } = this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    this.incrementIp(ip, hour, cfg, { unauth: !authenticated });
  }

  async enroll(
    ip: string,
    installationHeader: string | null,
    keyHeader: string | null,
    cfg: GatewayConfig,
    nowMs = Date.now()
  ): Promise<SessionResponse> {
    const { hour, day } = this.rollWindows(nowMs, cfg.analyticsRetentionDays);

    // Prune expired grants and enforce max active grants
    this.sql.exec("DELETE FROM grants WHERE expires_at <= ?", nowMs);
    const grantCount = Number(
      this.sql.exec("SELECT COUNT(*) AS c FROM grants").toArray()[0]?.c ?? 0
    );
    if (grantCount >= MAX_GRANTS) {
      throw new GatewayError(429);
    }

    const presentedId = (installationHeader ?? "").trim();
    const existingRows = presentedId
      ? this.sql
          .exec(
            "SELECT id, secret_hash, hour_window, hour_count, day_window, day_count FROM installations WHERE id = ?",
            presentedId
          )
          .toArray()
      : [];

    let installationId: string;
    let issuedSecret = "";

    if (existingRows.length > 0) {
      this.incrementIp(ip, hour, cfg, {});
      const row = existingRows[0];
      const presentedKey = (keyHeader ?? "").trim();
      const valid = await verifySecretHash(presentedKey, String(row.secret_hash));
      if (!valid) {
        throw new GatewayError(401);
      }
      const hourCount = Number(row.hour_window) === hour ? Number(row.hour_count) : 0;
      const dayCount = Number(row.day_window) === day ? Number(row.day_count) : 0;
      if (hourCount >= cfg.installHourlyCap || dayCount >= cfg.installDailyCap) {
        throw new GatewayError(429);
      }
      this.sql.exec(
        "UPDATE installations SET last_seen_hour = ?, hour_window = ?, hour_count = ?, day_window = ?, day_count = ? WHERE id = ?",
        hour,
        hour,
        hourCount + 1,
        day,
        dayCount + 1,
        presentedId
      );
      installationId = presentedId;
    } else {
      const totalInstalls = Number(
        this.sql.exec("SELECT COUNT(*) AS c FROM installations").toArray()[0]?.c ?? 0
      );
      if (totalInstalls >= MAX_INSTALLATIONS) {
        throw new GatewayError(429);
      }
      this.incrementIp(ip, hour, cfg, { enroll: true });
      installationId = crypto.randomUUID();
      issuedSecret = generateSecret(32);
      const secretHash = await sha256Base64Url(issuedSecret);
      this.sql.exec(
        "INSERT INTO installations (id, secret_hash, last_seen_hour, hour_window, hour_count, day_window, day_count) VALUES (?, ?, ?, ?, 1, ?, 1)",
        installationId,
        secretHash,
        hour,
        hour,
        day
      );
    }

    const token = crypto.randomUUID();
    const tokenHash = await sha256Base64Url(token);
    this.sql.exec(
      "INSERT INTO grants (token_hash, installation_id, ip, expires_at) VALUES (?, ?, ?, ?)",
      tokenHash,
      installationId,
      ip,
      nowMs + GRANT_TTL_MS
    );

    return { token, installation: installationId, secret: issuedSecret };
  }

  async consumeGrant(
    ip: string,
    authHeader: string | null,
    installationHeader: string | null,
    cfg: GatewayConfig,
    nowMs = Date.now()
  ): Promise<{ installation: string }> {
    const { hour } = this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    const match = authHeader ? /^Bearer\s+(.+)$/.exec(authHeader.trim()) : null;
    if (!match) {
      this.incrementIp(ip, hour, cfg, { unauth: true });
      throw new GatewayError(401);
    }

    const tokenHash = await sha256Base64Url(match[1].trim());
    const rows = this.sql
      .exec(
        "SELECT installation_id, ip, expires_at FROM grants WHERE token_hash = ?",
        tokenHash
      )
      .toArray();

    // Always delete immediately on lookup (atomic single-use)
    if (rows.length > 0) {
      this.sql.exec("DELETE FROM grants WHERE token_hash = ?", tokenHash);
    }

    if (rows.length === 0 || Number(rows[0].expires_at) <= nowMs) {
      this.incrementIp(ip, hour, cfg, { unauth: true });
      throw new GatewayError(401);
    }

    const grantIp = String(rows[0].ip);
    const grantInstall = String(rows[0].installation_id);
    const presentedInstall = (installationHeader ?? "").trim();
    const sameIp = grantIp === ip;
    const sameInstall = presentedInstall.length > 0 && presentedInstall === grantInstall;
    if (!sameIp && !sameInstall) {
      this.incrementIp(ip, hour, cfg, { unauth: true });
      throw new GatewayError(401);
    }

    this.incrementIp(ip, hour, cfg, { unauth: false });
    return { installation: grantInstall };
  }

  reserveAi(cfg: GatewayConfig, nowMs = Date.now()): void {
    this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    const row = this.sql
      .exec("SELECT ai_hour_spent, ai_day_spent FROM global_quota WHERE id = 1")
      .toArray()[0];
    const hourSpent = Number(row?.ai_hour_spent ?? 0);
    const daySpent = Number(row?.ai_day_spent ?? 0);
    if (hourSpent >= cfg.aiHourlyCap || daySpent >= cfg.aiDailyCap) {
      throw new GatewayError(429);
    }
    this.sql.exec(
      "UPDATE global_quota SET ai_hour_spent = ?, ai_day_spent = ? WHERE id = 1",
      hourSpent + 1,
      daySpent + 1
    );
  }

  reserveWeather(cfg: GatewayConfig, nowMs = Date.now()): void {
    this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    const row = this.sql
      .exec("SELECT weather_hour_spent FROM global_quota WHERE id = 1")
      .toArray()[0];
    const spent = Number(row?.weather_hour_spent ?? 0);
    if (spent >= cfg.weatherHourlyCap) {
      throw new GatewayError(429);
    }
    this.sql.exec("UPDATE global_quota SET weather_hour_spent = ? WHERE id = 1", spent + 1);
  }

  getWeatherCache(cityKey: string, nowMs = Date.now()): WeatherResult | null {
    this.ensureSchema();
    const rows = this.sql
      .exec("SELECT payload_json, fetched_at FROM weather_cache WHERE city_key = ?", cityKey)
      .toArray();
    if (rows.length === 0) return null;
    const fetchedAt = Number(rows[0].fetched_at);
    if (nowMs - fetchedAt >= WEATHER_TTL_MS) {
      this.sql.exec("DELETE FROM weather_cache WHERE city_key = ?", cityKey);
      return null;
    }
    try {
      return JSON.parse(String(rows[0].payload_json)) as WeatherResult;
    } catch {
      this.sql.exec("DELETE FROM weather_cache WHERE city_key = ?", cityKey);
      return null;
    }
  }

  putWeatherCache(cityKey: string, result: WeatherResult, nowMs = Date.now()): void {
    this.ensureSchema();
    const count = Number(
      this.sql.exec("SELECT COUNT(*) AS c FROM weather_cache").toArray()[0]?.c ?? 0
    );
    if (count >= MAX_WEATHER_CACHE) {
      this.sql.exec(
        "DELETE FROM weather_cache WHERE city_key IN (SELECT city_key FROM weather_cache ORDER BY fetched_at ASC LIMIT 20)"
      );
    }
    this.sql.exec(
      "INSERT OR REPLACE INTO weather_cache (city_key, payload_json, fetched_at) VALUES (?, ?, ?)",
      cityKey,
      JSON.stringify(result),
      nowMs
    );
  }

  recordRequest(
    category: "ai" | "weather" | "other",
    isError: boolean,
    nowMs = Date.now()
  ): void {
    this.ensureSchema();
    const day = utcDay(nowMs);
    const aiInc = category === "ai" ? 1 : 0;
    const weatherInc = category === "weather" ? 1 : 0;
    const errInc = isError ? 1 : 0;
    this.sql.exec(
      `INSERT INTO analytics_daily (day, total_requests, ai_requests, weather_requests, error_count)
       VALUES (?, 1, ?, ?, ?)
       ON CONFLICT(day) DO UPDATE SET
         total_requests = total_requests + 1,
         ai_requests = ai_requests + excluded.ai_requests,
         weather_requests = weather_requests + excluded.weather_requests,
         error_count = error_count + excluded.error_count`,
      day,
      aiInc,
      weatherInc,
      errInc
    );
  }

  async pingAnalytics(
    ip: string,
    installId: string,
    appVersion: string,
    keyHeader: string | null,
    cfg: GatewayConfig,
    nowMs = Date.now()
  ): Promise<{ ok: true; installId: string; key: string }> {
    const { hour } = this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    this.incrementIp(ip, hour, cfg, { unauth: false });

    const cleanId = installId.trim();
    const cleanVer = appVersion.trim();
    if (!isUuid(cleanId) || !/^[0-9A-Za-z._-]{1,32}$/.test(cleanVer)) {
      throw new GatewayError(400);
    }

    const day = utcDay(nowMs);
    const month = utcMonth(nowMs);
    const year = utcYear(nowMs);

    const existing = this.sql
      .exec("SELECT key_hash FROM analytics_installs WHERE install_id = ?", cleanId)
      .toArray();

    if (existing.length > 0) {
      const presentedKey = (keyHeader ?? "").trim();
      const valid = await verifySecretHash(presentedKey, String(existing[0].key_hash));
      if (!valid) {
        throw new GatewayError(401);
      }
      this.sql.exec(
        "UPDATE analytics_installs SET app_version = ?, last_day = ?, last_month = ?, last_year = ?, updated_at = ? WHERE install_id = ?",
        cleanVer,
        day,
        month,
        year,
        nowMs,
        cleanId
      );
      return { ok: true, installId: cleanId, key: "" };
    }

    const totalAnalytics = Number(
      this.sql.exec("SELECT COUNT(*) AS c FROM analytics_installs").toArray()[0]?.c ?? 0
    );
    if (totalAnalytics >= MAX_INSTALLATIONS) {
      throw new GatewayError(429);
    }

    const newKey = generateSecret(32);
    const keyHash = await sha256Base64Url(newKey);
    this.sql.exec(
      "INSERT INTO analytics_installs (install_id, key_hash, app_version, last_day, last_month, last_year, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
      cleanId,
      keyHash,
      cleanVer,
      day,
      month,
      year,
      nowMs
    );
    return { ok: true, installId: cleanId, key: newKey };
  }

  async deleteAnalytics(
    ip: string,
    installId: string | null,
    keyHeader: string | null,
    cfg: GatewayConfig,
    nowMs = Date.now()
  ): Promise<{ deleted: boolean }> {
    const { hour } = this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    this.incrementIp(ip, hour, cfg, { unauth: false });

    const cleanId = (installId ?? "").trim();
    const presentedKey = (keyHeader ?? "").trim();
    if (!isUuid(cleanId) || !presentedKey) {
      throw new GatewayError(400);
    }
    const existing = this.sql
      .exec("SELECT key_hash FROM analytics_installs WHERE install_id = ?", cleanId)
      .toArray();
    if (existing.length === 0) {
      return { deleted: false };
    }
    const valid = await verifySecretHash(presentedKey, String(existing[0].key_hash));
    if (!valid) {
      throw new GatewayError(401);
    }
    this.sql.exec("DELETE FROM analytics_installs WHERE install_id = ?", cleanId);
    return { deleted: true };
  }

  getAnalyticsSummary(cfg: GatewayConfig, nowMs = Date.now()): AnalyticsSummary {
    this.rollWindows(nowMs, cfg.analyticsRetentionDays);
    const day = utcDay(nowMs);
    const month = utcMonth(nowMs);
    const year = utcYear(nowMs);
    const day30Ago = utcDay(nowMs - 29 * 86_400_000);

    const optedInActive = Number(
      this.sql.exec("SELECT COUNT(*) AS c FROM analytics_installs").toArray()[0]?.c ?? 0
    );
    const dailyActive = Number(
      this.sql
        .exec("SELECT COUNT(*) AS c FROM analytics_installs WHERE last_day = ?", day)
        .toArray()[0]?.c ?? 0
    );
    const monthlyActive = Number(
      this.sql
        .exec("SELECT COUNT(*) AS c FROM analytics_installs WHERE last_month = ?", month)
        .toArray()[0]?.c ?? 0
    );
    const yearlyActive = Number(
      this.sql
        .exec("SELECT COUNT(*) AS c FROM analytics_installs WHERE last_year = ?", year)
        .toArray()[0]?.c ?? 0
    );

    const todayRow = this.sql
      .exec(
        "SELECT total_requests, ai_requests, weather_requests, error_count FROM analytics_daily WHERE day = ?",
        day
      )
      .toArray()[0];
    const last30Row = this.sql
      .exec(
        "SELECT COALESCE(SUM(total_requests),0) AS t, COALESCE(SUM(ai_requests),0) AS a, COALESCE(SUM(weather_requests),0) AS w, COALESCE(SUM(error_count),0) AS e FROM analytics_daily WHERE day >= ?",
        day30Ago
      )
      .toArray()[0];
    const allRow = this.sql
      .exec(
        "SELECT COALESCE(SUM(total_requests),0) AS t, COALESCE(SUM(ai_requests),0) AS a, COALESCE(SUM(weather_requests),0) AS w, COALESCE(SUM(error_count),0) AS e FROM analytics_daily"
      )
      .toArray()[0];

    const quotaRow = this.sql
      .exec("SELECT ai_hour_spent, ai_day_spent, weather_hour_spent FROM global_quota WHERE id = 1")
      .toArray()[0];
    const cachedCities = Number(
      this.sql.exec("SELECT COUNT(*) AS c FROM weather_cache").toArray()[0]?.c ?? 0
    );

    const versionRows = this.sql
      .exec(
        "SELECT app_version, COUNT(*) AS c FROM analytics_installs GROUP BY app_version ORDER BY c DESC, app_version DESC LIMIT 20"
      )
      .toArray();

    const trendRows = this.sql
      .exec(
        "SELECT day, total_requests, ai_requests, weather_requests, error_count FROM analytics_daily ORDER BY day DESC LIMIT 14"
      )
      .toArray();

    return {
      generatedAt: new Date(nowMs).toISOString(),
      disclaimer:
        "Counts represent opted-in pseudonymous app installations (not unique human users). Reinstalling the app or clearing app data creates a new installation identifier. Zero personal wardrobe data, photos, prompts, or precise locations are collected.",
      retentionDays: cfg.analyticsRetentionDays,
      installations: {
        optedInActive,
        dailyActive,
        monthlyActive,
        yearlyActive,
      },
      requests: {
        today: toCounts(
          Number(todayRow?.total_requests ?? 0),
          Number(todayRow?.ai_requests ?? 0),
          Number(todayRow?.weather_requests ?? 0),
          Number(todayRow?.error_count ?? 0)
        ),
        last30Days: toCounts(
          Number(last30Row?.t ?? 0),
          Number(last30Row?.a ?? 0),
          Number(last30Row?.w ?? 0),
          Number(last30Row?.e ?? 0)
        ),
        allTime: toCounts(
          Number(allRow?.t ?? 0),
          Number(allRow?.a ?? 0),
          Number(allRow?.w ?? 0),
          Number(allRow?.e ?? 0)
        ),
      },
      quotas: {
        aiHourlySpent: Number(quotaRow?.ai_hour_spent ?? 0),
        aiHourlyCap: cfg.aiHourlyCap,
        aiDailySpent: Number(quotaRow?.ai_day_spent ?? 0),
        aiDailyCap: cfg.aiDailyCap,
        weatherHourlySpent: Number(quotaRow?.weather_hour_spent ?? 0),
        weatherHourlyCap: cfg.weatherHourlyCap,
        cachedCities,
      },
      appVersions: versionRows.map((r) => ({
        version: String(r.app_version),
        installations: Number(r.c),
      })),
      dailyTrend: trendRows.map((r) => {
        const total = Number(r.total_requests);
        const errors = Number(r.error_count);
        return {
          day: String(r.day),
          totalRequests: total,
          aiRequests: Number(r.ai_requests),
          weatherRequests: Number(r.weather_requests),
          errorCount: errors,
          errorRatePercent: errorRate(errors, total),
        };
      }),
    };
  }
}

export class GatewayState implements DurableObject {
  private readonly core: GatewayStateCore;

  constructor(ctx: DurableObjectState, _env: Env) {
    this.core = new GatewayStateCore(ctx.storage.sql as unknown as SqlExecutor);
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    try {
      const body = (await request.json()) as Record<string, unknown>;
      switch (url.pathname) {
        case "/_do/checkIp": {
          this.core.checkIp(
            String(body.ip),
            Boolean(body.authenticated),
            body.cfg as GatewayConfig
          );
          return Response.json({ ok: true });
        }
        case "/_do/enroll": {
          const res = await this.core.enroll(
            String(body.ip),
            (body.installation as string | null) ?? null,
            (body.key as string | null) ?? null,
            body.cfg as GatewayConfig
          );
          return Response.json(res);
        }
        case "/_do/consumeGrant": {
          const res = await this.core.consumeGrant(
            String(body.ip),
            (body.auth as string | null) ?? null,
            (body.installation as string | null) ?? null,
            body.cfg as GatewayConfig
          );
          return Response.json(res);
        }
        case "/_do/reserveAi": {
          this.core.reserveAi(body.cfg as GatewayConfig);
          return Response.json({ ok: true });
        }
        case "/_do/reserveWeather": {
          this.core.reserveWeather(body.cfg as GatewayConfig);
          return Response.json({ ok: true });
        }
        case "/_do/getWeatherCache": {
          const cached = this.core.getWeatherCache(String(body.cityKey));
          return Response.json({ hit: cached !== null, data: cached });
        }
        case "/_do/putWeatherCache": {
          this.core.putWeatherCache(String(body.cityKey), body.result as WeatherResult);
          return Response.json({ ok: true });
        }
        case "/_do/recordRequest": {
          this.core.recordRequest(
            body.category as "ai" | "weather" | "other",
            Boolean(body.isError)
          );
          return Response.json({ ok: true });
        }
        case "/_do/pingAnalytics": {
          const res = await this.core.pingAnalytics(
            String(body.ip),
            String(body.installId),
            String(body.appVersion),
            (body.key as string | null) ?? null,
            body.cfg as GatewayConfig
          );
          return Response.json(res);
        }
        case "/_do/deleteAnalytics": {
          const res = await this.core.deleteAnalytics(
            String(body.ip),
            (body.installId as string | null) ?? null,
            (body.key as string | null) ?? null,
            body.cfg as GatewayConfig
          );
          return Response.json(res);
        }
        case "/_do/getAnalyticsSummary": {
          const summary = this.core.getAnalyticsSummary(body.cfg as GatewayConfig);
          return Response.json(summary);
        }
        default:
          return Response.json({ error: 404 }, { status: 404 });
      }
    } catch (err) {
      if (err instanceof GatewayError) {
        return Response.json({ error: err.status }, { status: err.status });
      }
      return Response.json({ error: 503 }, { status: 503 });
    }
  }
}
