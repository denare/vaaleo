# VaaLeo Gateway API Contract (Phase II)

**Service:** `backend/target/gateway-0.1.jar` (Java 21, Spring Boot 3.5.12)  
**Transport:** HTTPS required in all non-local environments (`BuildConfig.API` enforces `https://`; debug-only `127.0.0.1:18647` exception when built with `-PlocalGateway`).  
**Authentication:** Short-lived (90s), single-use Bearer tokens issued via `POST /session` with durable file-backed quota state (`QUOTA_STATE_PATH`, surviving restarts) and cryptographic `X-Installation` + `X-Installation-Key` verification (server stores SHA-256 hash only). CGNAT-safe limits default to 8 grants/installation/hour, 24 grants/installation/day, 12 new enrollments/IP/hour, 40 unauthenticated requests/IP/hour, 180 total requests/IP/hour, process-wide `AI_HOURLY_CAP`, and max 3 concurrent upstream calls.

## Endpoints

### `GET /health`
Returns liveness and non-sensitive capability flags:
```json
{ "status": "up", "ai": "gemini", "weather": true, "durableQuota": true }
```

### `POST /session` (`text/plain`)
Optional headers for returning installations: `X-Installation: <server-issued-uuid>` and `X-Installation-Key: <secret>`.  
Returns `200` (`secret` is returned only on initial enrollment; empty string on returning sessions):
```json
{ "token": "<single-use-uuid>", "installation": "<uuid>", "secret": "<base64url-256bit-or-empty>" }
```
Returns `401` if an existing `X-Installation` presents a missing or invalid `X-Installation-Key`, `503` if AI is disabled (`AI_HOURLY_CAP <= 0` or missing provider key), `429` on quota exhaustion.

### `POST /tag` (`text/plain`, `Authorization: Bearer <token>`)
Body: Base64-encoded JPEG (`<= 1.6 MB`, decoded dimensions validated `<= 1024×1024`). Invalid inputs return `400`/`413` **without consuming provider budget**.  
Returns `200` (structured garment attributes; uncertain fields remain `""` or `0`):
```json
{
  "kind": 0,
  "name": "Blue Oxford Shirt",
  "subcategory": "shirt",
  "color": "blue",
  "secondaryColors": "",
  "pattern": 1,
  "material": "cotton",
  "warmth": 1,
  "dress": 2,
  "style": "smart casual",
  "coverage": 2,
  "weatherFit": "warm",
  "occasions": "office,university,meeting"
}
```
`kind`: `0=top`, `1=bottom`, `2=one-piece`, `3=shoes`, `4=layer`, `5=accessory`, `9=ambiguous/unrelated`.

### `POST /assistant` (`application/json`, `Authorization: Bearer <token>`)
Body (`<= 12 KB`): Sanitized canonical wardrobe summary ONLY (no photos, no calendar titles, no PII):
```json
{
  "message": "Ninaenda kwenye harusi jioni.",
  "language": "sw",
  "occasion": 0,
  "weather": "28 °C · 70% hum",
  "wardrobe": [{ "id": "...", "name": "White Kanzu", "kind": 2, "color": "white", "dress": 3, "warmth": 1 }]
}
```
Returns `200` with a strictly allowlisted tool call (`get_outfit_suggestions`, `replace_garment`, `search_wardrobe`, `explain_outfit`, `wardrobe_gaps`, `check_item_compatibility`, `none`). Every returned `anchorId` and `excludeIds` entry is validated server-side against the request's real `wardrobe` ID set; any fabricated ID is stripped, and any unknown/destructive tool is coerced to `none`.

### `POST /intent` (`text/plain`, `Authorization: Bearer <token>`)
Legacy single-slot classifier (`<= 500 bytes`), returning `{"kind": 0..5|9}`.

### `POST /weather` (`text/plain`)
Body: Tanzanian city/town name (`<= 60` chars, alphabetic). Uses built-in coordinates for 24 major Tanzanian cities plus Open-Meteo Geocoding (`countryCode=TZ`) for other Tanzanian towns. Cached 1 hour (max 200 entries).  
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
  "city": "Dar es Salaam"
}
```

## Error contract
All errors return redacted JSON with a random trace ID and log only `trace=<uuid> status=<code>` (zero request bodies, keys, or PII):
```json
{ "error": 401, "trace": "uuid" }
```
