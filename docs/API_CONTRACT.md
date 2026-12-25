# VaaLeo Gateway API Contract (Phase II + Cloudflare Zero-Cost Gateway)

**Implementations:**
- **Primary zero-cost serverless gateway:** `cloudflare-gateway/` (TypeScript, Cloudflare Workers Free Plan + SQLite-backed Durable Object `GatewayState`)
- **Alternative self-hosted gateway (preserved):** `backend/target/gateway-0.1.jar` (Java 21, Spring Boot 4.0.11)

**Transport:** HTTPS required in all non-local environments (`BuildConfig.API` enforces `https://`; debug-only `127.0.0.1:18647` exception when built with `-PlocalGateway`).  
**Authentication:** Short-lived (90s), single-use Bearer tokens issued via `POST /session` with atomic durable quota state (SQLite Durable Object on Cloudflare; file-backed `QUOTA_STATE_PATH` on Java) and cryptographic `X-Installation` + `X-Installation-Key` verification (server stores SHA-256 hash only). CGNAT-safe defaults: 8 grants/installation/hour, 24 grants/installation/day, 12 new enrollments/IP/hour, 40 unauthenticated requests/IP/hour, 180 total requests/IP/hour, conservative global AI hourly/daily caps (`AI_HOURLY_CAP=30`, `AI_DAILY_CAP=150` on Cloudflare).

## Endpoints

### `GET /health`
Returns liveness and non-sensitive capability flags:
```json
{
  "status": "up",
  "ai": "gemini",
  "aiTier": "free",
  "weather": true,
  "durableQuota": true,
  "analytics": true,
  "endpoints": {
    "weather": true,
    "intent": true,
    "tag": false,
    "assistant": false
  }
}
```
(`aiTier`, `analytics`, and `endpoints` are included by the Cloudflare gateway; Java backend returns `{ status, ai, weather, durableQuota }`.)

### `POST /session` (`text/plain`)
Optional headers for returning installations: `X-Installation: <server-issued-uuid>` and `X-Installation-Key: <secret>`.  
Returns `200` (`secret` is returned only on initial enrollment; empty string on returning sessions):
```json
{ "token": "<single-use-uuid>", "installation": "<uuid>", "secret": "<base64url-256bit-or-empty>" }
```
Returns `401` if an existing `X-Installation` presents a missing or invalid `X-Installation-Key`, `503` if AI is disabled (`AI_ENABLED=false`, `AI_HOURLY_CAP <= 0`, or missing `GEMINI_API_KEY`), `429` on quota exhaustion.

### `POST /intent` (`text/plain`, `Authorization: Bearer <token>`)
Short garment-slot classifier (`<= 500` bytes; `<= 200` chars on `AI_DATA_TIER=free`, rejecting emails, phone numbers, and URLs before reaching Gemini), returning `{"kind": 0..5|9}`.

### `POST /tag` (`text/plain`, `Authorization: Bearer <token>`)
Body: Base64-encoded JPEG (`<= 1.6 MB`, decoded dimensions validated `<= 1024×1024`).
- **On `AI_DATA_TIER=free` (default zero-cost deployment):** returns `503` without calling Gemini or consuming AI quota, so personal wardrobe photos are never transmitted to unpaid Gemini services. Android falls back cleanly to local entry.
- **On `AI_DATA_TIER=paid`:** validates JPEG, reserves quota, and returns structured garment attributes (`kind`, `name`, `subcategory`, `color`, `secondaryColors`, `pattern`, `material`, `warmth`, `dress`, `style`, `coverage`, `weatherFit`, `occasions`).

### `POST /assistant` (`application/json`, `Authorization: Bearer <token>`)
Body (`<= 12 KB`): Sanitized canonical wardrobe summary ONLY (no photos, no calendar titles, no PII).
- **On `AI_DATA_TIER=free` (default zero-cost deployment):** returns `503` without calling Gemini or consuming AI quota, so private wardrobe records and free-form user messages remain on-device. Android falls back cleanly to the local `AssistantEngine`.
- **On `AI_DATA_TIER=paid`:** returns a strictly allowlisted tool call (`get_outfit_suggestions`, `replace_garment`, `search_wardrobe`, `explain_outfit`, `wardrobe_gaps`, `check_item_compatibility`, `none`) with server-side validation of `anchorId` and `excludeIds` against the request's real `wardrobe` ID set.

### `POST /weather` (`text/plain`)
Body: Tanzanian city/town name (`<= 60` chars, alphabetic). Uses built-in coordinates for 24 major Tanzanian cities (including Dar es Salaam and Dodoma) plus Open-Meteo Geocoding (`countryCode=TZ`) for other Tanzanian towns. Cached 1 hour in SQLite Durable Object (max 200 entries).  
Returns `200`:
```json
{
  "temp": 28.4,
  "time": 1798127100000,
  "minTemp": 24.0,
  "maxTemp": 31.5,
  "humidity": 78,
  "windKmh": 12.0,
  "rainProb": 70,
  "city": "Dar es Salaam",
  "attribution": "Open-Meteo (CC BY 4.0)"
}
```

### `POST /analytics/ping` (`application/json`) — Optional Opt-In Only
Body (`<= 512` bytes, strictly two fields only):
```json
{ "installId": "<pseudonymous-uuid>", "appVersion": "0.1.0-beta.3" }
```
Optional header for returning pings: `X-Analytics-Key: <secret>`.  
Returns `{ "ok": true, "installId": "<uuid>", "key": "<256-bit-secret-or-empty>" }`. Any extra fields or invalid UUID/version return `400`. Individual installation activity records are automatically purged after `ANALYTICS_RETENTION_DAYS` (default 30 days).

### `DELETE /analytics/me`
Headers: `X-Analytics-Id: <uuid>` and `X-Analytics-Key: <secret>`.  
Immediately deletes the installation's individual activity record while leaving historical aggregate counts intact. Returns `{ "deleted": true }`.

### `GET /admin/analytics` & `GET /admin/dashboard` (Private Owner Only)
Requires `Authorization: Bearer <ADMIN_ANALYTICS_SECRET>` (constant-time SHA-256 verification). Fails closed with `503` if `ADMIN_ANALYTICS_SECRET` is unset or shorter than 24 characters, and `401` on invalid credentials.
- `/admin/analytics`: JSON summary of opted-in installations (DAI/MAI/YAI, explicitly distinguished from unique human users), request counts, AI/weather breakdown, aggregate error rates, quota usage, and app version distribution.
- `/admin/dashboard`: Zero-dependency, responsive, read-only HTML dashboard with strict CSP (`default-src 'none'; style-src 'unsafe-inline'`).

## Error contract
All errors return redacted JSON with a random trace ID and log only `trace=<uuid> status=<code>` (zero request bodies, keys, or PII):
```json
{ "error": 401, "trace": "uuid" }
```
