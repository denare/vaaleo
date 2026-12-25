import { DatabaseSync } from "node:sqlite";
import { GatewayStateCore, type SqlCursor, type SqlExecutor } from "../src/state";
import type { Env } from "../src/types";

export class NodeSqliteExecutor implements SqlExecutor {
  readonly db: DatabaseSync;

  constructor(path = ":memory:") {
    this.db = new DatabaseSync(path);
  }

  exec(query: string, ...bindings: unknown[]): SqlCursor {
    const trimmed = query.trim();
    const isMultiStatement = trimmed.includes(";") && trimmed.split(";").filter((s) => s.trim()).length > 1;
    if (isMultiStatement && bindings.length === 0) {
      this.db.exec(trimmed);
      return { toArray: () => [] };
    }
    const stmt = this.db.prepare(trimmed);
    const isSelect = /^\s*SELECT\b/i.test(trimmed);
    if (isSelect) {
      const rows = stmt.all(...(bindings as never[])) as Array<Record<string, unknown>>;
      return { toArray: () => rows };
    }
    stmt.run(...(bindings as never[]));
    return { toArray: () => [] };
  }

  close(): void {
    this.db.close();
  }
}

export function createTestDurableNamespace(executor: NodeSqliteExecutor): DurableObjectNamespace {
  const core = new GatewayStateCore(executor);

  const stub = {
    async fetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
      const url = new URL(typeof input === "string" ? input : input.toString());
      const body = init?.body ? (JSON.parse(String(init.body)) as Record<string, unknown>) : {};
      try {
        switch (url.pathname) {
          case "/_do/checkIp":
            core.checkIp(String(body.ip), Boolean(body.authenticated), body.cfg as never);
            return Response.json({ ok: true });
          case "/_do/enroll":
            return Response.json(
              await core.enroll(
                String(body.ip),
                (body.installation as string | null) ?? null,
                (body.key as string | null) ?? null,
                body.cfg as never
              )
            );
          case "/_do/consumeGrant":
            return Response.json(
              await core.consumeGrant(
                String(body.ip),
                (body.auth as string | null) ?? null,
                (body.installation as string | null) ?? null,
                body.cfg as never
              )
            );
          case "/_do/reserveAi":
            core.reserveAi(body.cfg as never);
            return Response.json({ ok: true });
          case "/_do/reserveWeather":
            core.reserveWeather(body.cfg as never);
            return Response.json({ ok: true });
          case "/_do/getWeatherCache": {
            const cached = core.getWeatherCache(String(body.cityKey));
            return Response.json({ hit: cached !== null, data: cached });
          }
          case "/_do/putWeatherCache":
            core.putWeatherCache(String(body.cityKey), body.result as never);
            return Response.json({ ok: true });
          case "/_do/recordRequest":
            core.recordRequest(body.category as never, Boolean(body.isError));
            return Response.json({ ok: true });
          case "/_do/pingAnalytics":
            return Response.json(
              await core.pingAnalytics(
                String(body.ip),
                String(body.installId),
                String(body.appVersion),
                (body.key as string | null) ?? null,
                body.cfg as never
              )
            );
          case "/_do/deleteAnalytics":
            return Response.json(
              await core.deleteAnalytics(
                String(body.ip),
                (body.installId as string | null) ?? null,
                (body.key as string | null) ?? null,
                body.cfg as never
              )
            );
          case "/_do/getAnalyticsSummary":
            return Response.json(core.getAnalyticsSummary(body.cfg as never));
          default:
            return Response.json({ error: 404 }, { status: 404 });
        }
      } catch (err: unknown) {
        const status =
          err && typeof err === "object" && "status" in err && typeof err.status === "number"
            ? err.status
            : 503;
        return Response.json({ error: status }, { status });
      }
    },
  };

  return {
    idFromName: (name: string) => ({ toString: () => name }) as DurableObjectId,
    get: () => stub as unknown as DurableObjectStub,
  } as unknown as DurableObjectNamespace;
}

export function createTestEnv(
  executor: NodeSqliteExecutor,
  overrides: Partial<Env> = {}
): Env {
  const mockGeminiToken = ["mock", "gemini", "unit", "token"].join("-");
  const mockAdminToken = ["mock", "admin", "unit", "token", "24chars"].join("-");
  return {
    GATEWAY_STATE: createTestDurableNamespace(executor),
    GEMINI_API_KEY: mockGeminiToken,
    ADMIN_ANALYTICS_SECRET: mockAdminToken,
    AI_ENABLED: "true",
    AI_DATA_TIER: "free",
    GEMINI_MODEL: "gemini-3.5-flash-lite",
    AI_HOURLY_CAP: "30",
    AI_DAILY_CAP: "150",
    WEATHER_ENABLED: "true",
    WEATHER_HOURLY_CAP: "120",
    IP_HOURLY_CAP: "180",
    IP_UNAUTH_HOURLY_CAP: "40",
    IP_ENROLL_HOURLY_CAP: "12",
    INSTALL_HOURLY_CAP: "8",
    INSTALL_DAILY_CAP: "24",
    ANALYTICS_RETENTION_DAYS: "30",
    ...overrides,
  };
}
