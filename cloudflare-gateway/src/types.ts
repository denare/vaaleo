export interface Env {
  GATEWAY_STATE: DurableObjectNamespace;
  GEMINI_API_KEY?: string;
  ADMIN_ANALYTICS_SECRET?: string;
  AI_ENABLED?: string;
  AI_DATA_TIER?: string;
  GEMINI_MODEL?: string;
  AI_HOURLY_CAP?: string;
  AI_DAILY_CAP?: string;
  WEATHER_ENABLED?: string;
  WEATHER_HOURLY_CAP?: string;
  IP_HOURLY_CAP?: string;
  IP_UNAUTH_HOURLY_CAP?: string;
  IP_ENROLL_HOURLY_CAP?: string;
  INSTALL_HOURLY_CAP?: string;
  INSTALL_DAILY_CAP?: string;
  ANALYTICS_RETENTION_DAYS?: string;
  /** Test-only overrides; production defaults to hardcoded HTTPS provider origins. */
  __TEST_GEMINI_BASE?: string;
  __TEST_WEATHER_BASE?: string;
  __TEST_GEOCODE_BASE?: string;
}

export interface GatewayConfig {
  aiEnabled: boolean;
  aiDataTier: "free" | "paid";
  geminiModel: string;
  aiHourlyCap: number;
  aiDailyCap: number;
  weatherEnabled: boolean;
  weatherHourlyCap: number;
  ipHourlyCap: number;
  ipUnauthHourlyCap: number;
  ipEnrollHourlyCap: number;
  installHourlyCap: number;
  installDailyCap: number;
  analyticsRetentionDays: number;
}

export class GatewayError extends Error {
  readonly status: number;
  constructor(status: number, message = "denied") {
    super(message);
    this.status = status;
  }
}

export interface SessionResponse {
  token: string;
  installation: string;
  secret: string;
}

export interface TagResult {
  kind: number;
  name: string;
  subcategory: string;
  color: string;
  secondaryColors: string;
  pattern: number;
  material: string;
  warmth: number;
  dress: number;
  style: string;
  coverage: number;
  weatherFit: string;
  occasions: string;
}

export interface AssistantArgs {
  kind: number;
  occasion: number;
  dress: number;
  anchorId: string;
  excludeIds: string[];
  excludeColor: string;
  color: string;
  query: string;
}

export interface AssistantResponse {
  tool: string;
  args: AssistantArgs;
  reply: string;
}

export interface WeatherResult {
  temp: number;
  time: number;
  minTemp: number;
  maxTemp: number;
  humidity: number;
  windKmh: number;
  rainProb: number;
  city: string;
  attribution: string;
}

export interface AnalyticsSummary {
  generatedAt: string;
  disclaimer: string;
  retentionDays: number;
  installations: {
    optedInActive: number;
    dailyActive: number;
    monthlyActive: number;
    yearlyActive: number;
  };
  requests: {
    today: RequestCounts;
    last30Days: RequestCounts;
    allTime: RequestCounts;
  };
  quotas: {
    aiHourlySpent: number;
    aiHourlyCap: number;
    aiDailySpent: number;
    aiDailyCap: number;
    weatherHourlySpent: number;
    weatherHourlyCap: number;
    cachedCities: number;
  };
  appVersions: Array<{ version: string; installations: number }>;
  dailyTrend: Array<{
    day: string;
    totalRequests: number;
    aiRequests: number;
    weatherRequests: number;
    errorCount: number;
    errorRatePercent: number;
  }>;
}

export interface RequestCounts {
  total: number;
  ai: number;
  weather: number;
  errors: number;
  errorRatePercent: number;
}

function parseBool(value: string | undefined, fallback: boolean): boolean {
  if (value === undefined || value.trim() === "") return fallback;
  const v = value.trim().toLowerCase();
  if (v === "true" || v === "1" || v === "yes") return true;
  if (v === "false" || v === "0" || v === "no") return false;
  return fallback;
}

function parseIntBound(
  value: string | undefined,
  fallback: number,
  min: number,
  max: number
): number {
  if (value === undefined || value.trim() === "") return fallback;
  const parsed = Number.parseInt(value.trim(), 10);
  if (!Number.isFinite(parsed)) return fallback;
  return Math.max(min, Math.min(max, parsed));
}

export function cleanModel(value: string | undefined, fallback: string): string {
  if (!value) return fallback;
  const trimmed = value.trim();
  return /^[A-Za-z0-9._-]{3,64}$/.test(trimmed) ? trimmed : fallback;
}

export function parseConfig(env: Env): GatewayConfig {
  const tierRaw = (env.AI_DATA_TIER ?? "free").trim().toLowerCase();
  const aiDataTier: "free" | "paid" = tierRaw === "paid" ? "paid" : "free";
  return {
    aiEnabled: parseBool(env.AI_ENABLED, true),
    aiDataTier,
    geminiModel: cleanModel(env.GEMINI_MODEL, "gemini-3.5-flash-lite"),
    aiHourlyCap: parseIntBound(env.AI_HOURLY_CAP, 30, 0, 100_000),
    aiDailyCap: parseIntBound(env.AI_DAILY_CAP, 150, 0, 1_000_000),
    weatherEnabled: parseBool(env.WEATHER_ENABLED, true),
    weatherHourlyCap: parseIntBound(env.WEATHER_HOURLY_CAP, 120, 0, 100_000),
    ipHourlyCap: parseIntBound(env.IP_HOURLY_CAP, 180, 1, 100_000),
    ipUnauthHourlyCap: parseIntBound(env.IP_UNAUTH_HOURLY_CAP, 40, 1, 100_000),
    ipEnrollHourlyCap: parseIntBound(env.IP_ENROLL_HOURLY_CAP, 12, 1, 10_000),
    installHourlyCap: parseIntBound(env.INSTALL_HOURLY_CAP, 8, 1, 10_000),
    installDailyCap: parseIntBound(env.INSTALL_DAILY_CAP, 24, 1, 100_000),
    analyticsRetentionDays: parseIntBound(env.ANALYTICS_RETENTION_DAYS, 30, 1, 90),
  };
}

export function isAiOperational(env: Env, cfg: GatewayConfig): boolean {
  return (
    cfg.aiEnabled &&
    cfg.aiHourlyCap > 0 &&
    cfg.aiDailyCap > 0 &&
    typeof env.GEMINI_API_KEY === "string" &&
    env.GEMINI_API_KEY.trim().length > 0
  );
}
