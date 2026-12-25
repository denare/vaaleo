import { verifyBearerSecret } from "./crypto";
import { renderDashboardHtml } from "./dashboard";
import {
  assistWardrobe,
  cleanText,
  fetchWeather,
  matchIntent,
  tagGarment,
  validateFreeTierIntentText,
  validateJpegBase64,
} from "./providers";
import { GatewayState } from "./state";
import {
  GatewayError,
  isAiOperational,
  parseConfig,
  type AnalyticsSummary,
  type Env,
  type SessionResponse,
  type WeatherResult,
} from "./types";

export { GatewayState };

const SECURITY_HEADERS: Record<string, string> = {
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
  "Referrer-Policy": "no-referrer",
  "X-Frame-Options": "DENY",
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...SECURITY_HEADERS,
    },
  });
}

function htmlResponse(html: string, status = 200): Response {
  return new Response(html, {
    status,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'",
      ...SECURITY_HEADERS,
    },
  });
}

function clientIp(request: Request): string {
  const cfIp = request.headers.get("CF-Connecting-IP");
  if (cfIp && cfIp.trim().length > 0 && cfIp.trim().length <= 64) {
    return cfIp.trim();
  }
  const xff = request.headers.get("X-Forwarded-For");
  if (xff) {
    const first = xff.split(",")[0]?.trim();
    if (first && first.length <= 64) return first;
  }
  return "unknown";
}

async function readBoundedBody(request: Request, maxBytes: number): Promise<string> {
  const contentLength = request.headers.get("Content-Length");
  if (contentLength) {
    const parsed = Number.parseInt(contentLength, 10);
    if (Number.isFinite(parsed) && parsed > maxBytes) {
      throw new GatewayError(413);
    }
  }
  if (!request.body) {
    throw new GatewayError(400);
  }
  const reader = request.body.getReader();
  const chunks: Uint8Array[] = [];
  let total = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (!value) continue;
      total += value.byteLength;
      if (total > maxBytes) {
        await reader.cancel();
        throw new GatewayError(413);
      }
      chunks.push(value);
    }
  } finally {
    reader.releaseLock();
  }
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }
  const text = new TextDecoder().decode(merged).trim();
  if (!text) throw new GatewayError(400);
  return text;
}

function requireContentType(request: Request, allowed: string[]): void {
  const ct = (request.headers.get("Content-Type") ?? "").toLowerCase().split(";")[0].trim();
  if (!allowed.includes(ct)) {
    throw new GatewayError(415);
  }
}

async function callState<T>(
  env: Env,
  action: string,
  payload: Record<string, unknown>
): Promise<T> {
  const id = env.GATEWAY_STATE.idFromName("global");
  const stub = env.GATEWAY_STATE.get(id);
  const res = await stub.fetch(`https://gateway-state/_do/${action}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  if (!res.ok) {
    throw new GatewayError(res.status >= 400 && res.status < 600 ? res.status : 503);
  }
  return (await res.json()) as T;
}

async function recordMetric(
  env: Env,
  category: "ai" | "weather" | "other",
  isError: boolean
): Promise<void> {
  try {
    await callState(env, "recordRequest", { category, isError });
  } catch {
    // Analytics recording must never break the primary request path.
  }
}

export async function handleRequest(
  request: Request,
  env: Env,
  fetchFn: typeof fetch = fetch
): Promise<Response> {
  const url = new URL(request.url);
  const path = url.pathname;
  const method = request.method.toUpperCase();
  const cfg = parseConfig(env);
  const aiUp = isAiOperational(env, cfg);

  const metricCategory: "ai" | "weather" | "other" =
    path === "/weather"
      ? "weather"
      : path === "/intent" || path === "/tag" || path === "/assistant"
        ? "ai"
        : "other";

  try {
    if (method === "GET" && path === "/health") {
      return jsonResponse({
        status: "up",
        ai: aiUp ? "gemini" : "none",
        aiTier: cfg.aiDataTier,
        weather: cfg.weatherEnabled,
        durableQuota: true,
        analytics: true,
        endpoints: {
          weather: cfg.weatherEnabled,
          intent: aiUp,
          tag: aiUp && cfg.aiDataTier === "paid",
          assistant: aiUp && cfg.aiDataTier === "paid",
        },
      });
    }

    if (method === "POST" && path === "/session") {
      requireContentType(request, ["text/plain"]);
      if (!aiUp) throw new GatewayError(503);
      const ip = clientIp(request);
      const session = await callState<SessionResponse>(env, "enroll", {
        ip,
        installation: request.headers.get("X-Installation"),
        key: request.headers.get("X-Installation-Key"),
        cfg,
      });
      await recordMetric(env, "other", false);
      return jsonResponse(session);
    }

    if (method === "POST" && path === "/intent") {
      requireContentType(request, ["text/plain"]);
      const ip = clientIp(request);
      await callState(env, "consumeGrant", {
        ip,
        auth: request.headers.get("Authorization"),
        installation: request.headers.get("X-Installation"),
        cfg,
      });
      if (!aiUp) throw new GatewayError(503);
      const raw = await readBoundedBody(request, 500);
      const sanitized =
        cfg.aiDataTier === "free" ? validateFreeTierIntentText(raw) : cleanText(raw, 500);
      if (!sanitized) throw new GatewayError(400);
      await callState(env, "reserveAi", { cfg });
      const kind = await matchIntent(env, cfg, sanitized, fetchFn);
      await recordMetric(env, "ai", false);
      return jsonResponse({ kind });
    }

    if (method === "POST" && path === "/tag") {
      requireContentType(request, ["text/plain"]);
      const ip = clientIp(request);
      await callState(env, "consumeGrant", {
        ip,
        auth: request.headers.get("Authorization"),
        installation: request.headers.get("X-Installation"),
        cfg,
      });
      // Enforce Gemini Free Tier privacy boundary: never transmit personal wardrobe photos to unpaid Gemini.
      if (!aiUp || cfg.aiDataTier !== "paid") {
        throw new GatewayError(503);
      }
      const data = await readBoundedBody(request, 1_600_000);
      validateJpegBase64(data);
      await callState(env, "reserveAi", { cfg });
      const result = await tagGarment(env, cfg, data, fetchFn);
      await recordMetric(env, "ai", false);
      return jsonResponse(result);
    }

    if (method === "POST" && path === "/assistant") {
      requireContentType(request, ["application/json", "text/plain"]);
      const ip = clientIp(request);
      await callState(env, "consumeGrant", {
        ip,
        auth: request.headers.get("Authorization"),
        installation: request.headers.get("X-Installation"),
        cfg,
      });
      // Enforce Gemini Free Tier privacy boundary: never transmit private wardrobe records or free-form user messages to unpaid Gemini.
      if (!aiUp || cfg.aiDataTier !== "paid") {
        throw new GatewayError(503);
      }
      const raw = await readBoundedBody(request, 12_000);
      let payload: Record<string, unknown>;
      try {
        const parsed = JSON.parse(raw);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          throw new Error("not object");
        }
        payload = parsed as Record<string, unknown>;
      } catch {
        throw new GatewayError(400);
      }
      if (!cleanText(payload.message, 300)) throw new GatewayError(400);
      await callState(env, "reserveAi", { cfg });
      const result = await assistWardrobe(env, cfg, payload, fetchFn);
      await recordMetric(env, "ai", false);
      return jsonResponse(result);
    }

    if (method === "POST" && path === "/weather") {
      requireContentType(request, ["text/plain"]);
      const ip = clientIp(request);
      await callState(env, "checkIp", { ip, authenticated: false, cfg });
      if (!cfg.weatherEnabled) throw new GatewayError(503);
      const rawCity = await readBoundedBody(request, 60);
      const cityKey = rawCity.toLowerCase().replace(/\s+/g, " ").trim();
      if (!/^[a-z][a-z\s\-']{1,59}$/.test(cityKey)) {
        throw new GatewayError(400);
      }
      const cached = await callState<{ hit: boolean; data: WeatherResult | null }>(
        env,
        "getWeatherCache",
        { cityKey }
      );
      if (cached.hit && cached.data) {
        await recordMetric(env, "weather", false);
        return jsonResponse(cached.data);
      }
      await callState(env, "reserveWeather", { cfg });
      const result = await fetchWeather(env, cityKey, Date.now(), fetchFn);
      await callState(env, "putWeatherCache", { cityKey, result });
      await recordMetric(env, "weather", false);
      return jsonResponse(result);
    }

    if (method === "POST" && path === "/analytics/ping") {
      requireContentType(request, ["application/json"]);
      const ip = clientIp(request);
      const raw = await readBoundedBody(request, 512);
      let payload: Record<string, unknown>;
      try {
        const parsed = JSON.parse(raw);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          throw new Error("not object");
        }
        payload = parsed as Record<string, unknown>;
      } catch {
        throw new GatewayError(400);
      }
      // Strictly allow only installId and appVersion — reject any unexpected fields.
      const keys = Object.keys(payload);
      if (keys.some((k) => k !== "installId" && k !== "appVersion")) {
        throw new GatewayError(400);
      }
      const installId = typeof payload.installId === "string" ? payload.installId : "";
      const appVersion = typeof payload.appVersion === "string" ? payload.appVersion : "";
      const res = await callState<{ ok: true; installId: string; key: string }>(
        env,
        "pingAnalytics",
        {
          ip,
          installId,
          appVersion,
          key: request.headers.get("X-Analytics-Key"),
          cfg,
        }
      );
      await recordMetric(env, "other", false);
      return jsonResponse(res);
    }

    if (method === "DELETE" && path === "/analytics/me") {
      const ip = clientIp(request);
      const res = await callState<{ deleted: boolean }>(env, "deleteAnalytics", {
        ip,
        installId: request.headers.get("X-Analytics-Id"),
        key: request.headers.get("X-Analytics-Key"),
        cfg,
      });
      await recordMetric(env, "other", false);
      return jsonResponse(res);
    }

    if (method === "GET" && (path === "/admin/analytics" || path === "/admin/dashboard")) {
      if (!env.ADMIN_ANALYTICS_SECRET || env.ADMIN_ANALYTICS_SECRET.trim().length < 24) {
        throw new GatewayError(503);
      }
      const authorized = await verifyBearerSecret(
        request.headers.get("Authorization"),
        env.ADMIN_ANALYTICS_SECRET
      );
      if (!authorized) {
        throw new GatewayError(401);
      }
      const summary = await callState<AnalyticsSummary>(env, "getAnalyticsSummary", { cfg });
      if (path === "/admin/dashboard") {
        return htmlResponse(renderDashboardHtml(summary));
      }
      return jsonResponse(summary);
    }

    throw new GatewayError(404);
  } catch (err) {
    const status = err instanceof GatewayError ? err.status : 502;
    const trace = crypto.randomUUID();
    console.warn(`trace=${trace} status=${status}`);
    if (path !== "/health" && !path.startsWith("/admin/")) {
      await recordMetric(env, metricCategory, true);
    }
    return jsonResponse({ error: status, trace }, status);
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    return handleRequest(request, env);
  },
};
