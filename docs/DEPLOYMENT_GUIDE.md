# VaaLeo — Zero-Cost Serverless Deployment & Maintenance Guide

Primary pilot hosting runs on **Cloudflare Workers Free Plan + SQLite-backed Durable Objects** (`cloudflare-gateway/`) at **$0/month**, with the existing Java Spring Boot gateway (`backend/`) preserved below as a self-hosted VPS alternative.

---

## Part A — Cloudflare Workers Zero-Cost Gateway (Recommended for Pilot)

### 1. Free-Tier Architecture & Verified Limits ($0/month)

- **Compute & HTTPS:** Cloudflare Workers Free plan (`*.workers.dev` automatic TLS), 100,000 requests/day.
- **Persistent State & Atomic Quotas:** SQLite-backed Durable Object (`GatewayState`, `new_sqlite_classes = ["GatewayState"]`), available on Workers Free plan (up to 5 GB total SQLite storage, 100,000 DO requests/day, 13,000 GB-s/day).
- **Weather:** Open-Meteo non-commercial API (10,000 calls/day, 5,000/hour, CC BY 4.0 attribution required). Forecasts are cached for 1 hour in SQLite (max 200 cities) to minimize upstream calls.
- **AI (Optional / Restricted on Free Tier):** Google Gemini API Free Tier (`gemini-3.5-flash-lite`). Because unpaid Gemini services permit Google to train on and review inputs, `AI_DATA_TIER = "free"` (default) **blocks `/tag` (photos) and `/assistant` (wardrobe/free-form messages)** and allows only sanitized, non-PII `/intent` classification. All personal styling, photo entry, and Ask VaaLeo interactions remain on-device.

### 2. Prerequisites & First-Time Deployment

```bash
cd cloudflare-gateway
npm ci
npm run typecheck
npm test

# Authenticate with Cloudflare (interactive browser OAuth)
npx wrangler login
npx wrangler whoami

# Configure secrets (never commit or paste into source files)
npx wrangler secret put ADMIN_ANALYTICS_SECRET   # generate e.g.: openssl rand -base64 36
npx wrangler secret put GEMINI_API_KEY           # optional: Gemini AI Studio key

# Deploy to workers.dev HTTPS endpoint
npx wrangler deploy
```

### 3. Updating, Rotating Secrets & Emergency Kill Switch

- **Deploy an update:**
  ```bash
  cd cloudflare-gateway && npm ci && npm run typecheck && npm test && npx wrangler deploy
  ```
- **Rotate secrets (zero downtime):**
  ```bash
  cd cloudflare-gateway
  npx wrangler secret put ADMIN_ANALYTICS_SECRET
  npx wrangler secret put GEMINI_API_KEY
  ```
- **Emergency AI kill switch (disable online AI immediately without affecting weather or the local Android app):**
  Set `AI_ENABLED = "false"` (or `AI_HOURLY_CAP = "0"`) in `cloudflare-gateway/wrangler.toml` and run `npx wrangler deploy`.
  To disable weather as well, set `WEATHER_ENABLED = "false"` and redeploy.
- **Rollback a broken deployment:**
  ```bash
  cd cloudflare-gateway
  npx wrangler deployments list
  npx wrangler rollback <deployment-id>
  ```

### 4. Viewing Private Usage Analytics

Never share `ADMIN_ANALYTICS_SECRET` publicly. Access read-only statistics with:

```bash
# JSON summary
curl -fsS -H "Authorization: Bearer ${ADMIN_ANALYTICS_SECRET}" \
  "https://<your-worker>.workers.dev/admin/analytics" | jq

# Read-only HTML dashboard (save and open locally or use a header extension)
curl -fsS -H "Authorization: Bearer ${ADMIN_ANALYTICS_SECRET}" \
  "https://<your-worker>.workers.dev/admin/dashboard" > /tmp/vaaleo-dashboard.html
```

Monitor free-tier utilization in the Cloudflare Dashboard (*Workers & Pages → vaaleo-gateway → Metrics*) and in `/admin/analytics` (`quotas.aiHourlySpent`, `quotas.aiDailySpent`, `quotas.weatherHourlySpent`).

### 5. Building & Distributing Subsequent Android Beta Releases

`android/app/build.gradle` validates that `-PapiUrl` is strictly `https://...` and defaults to `""` (offline-only) when omitted.

```bash
# 1. Increment versionCode and beta versionNameSuffix in android/app/build.gradle
# 2. Build online-enabled internal beta APK (preserves tz.vaaleo.studio)
export ANDROID_HOME="$HOME/Android/Sdk"
(cd android && ./gradlew -PstudioQA -PapiUrl="https://<your-worker>.workers.dev" :app:assembleBeta --no-daemon)

# 3. Sign with the existing internal beta key (colleagues upgrade in place without data loss)
./qa/sign_beta.sh ~/vaaleo-qa/vaaleo-0.1.0-beta.X-online.apk

# 4. Verify signature, alignment, and checksums (printed by sign_beta.sh), then publish private GitHub pre-release:
gh release create v0.1.0-beta.X --prerelease --title "VaaLeo v0.1.0-beta.X" --notes-file release-notes.md \
  ~/vaaleo-qa/vaaleo-0.1.0-beta.X-online.apk
```

### 6. Upgrading to Paid Infrastructure (Only If Genuinely Needed Later)

- **Gemini Paid Tier (unlocks cloud `/tag` and `/assistant`):** Link a billed Google Cloud project to your Gemini API key (so inputs are excluded from Google model training), set `AI_DATA_TIER = "paid"` in `wrangler.toml`, and redeploy.
- **Cloudflare Workers Paid ($5/month):** Only needed if daily traffic exceeds 100,000 requests/day or 5 GB Durable Object SQLite storage.
- **Open-Meteo Commercial Plan:** Required before any commercial monetization (ads, subscriptions, or commercial promotion).

---

## Part B — Alternative Self-Hosted VPS Deployment (Java Spring Boot)

The Spring Boot `4.0.11` gateway (`backend/`) with Docker Compose + Caddy (`infra/compose.yaml` + `infra/compose.prod.yaml` + `infra/Caddyfile`) remains fully supported and tested if you ever prefer a single Linux VPS (~$4–$6/month, 1–2 vCPU, 1–2 GB RAM).

```bash
# On VPS (outside Git, chmod 600 /opt/vaaleo/.env)
(cd backend && ./mvnw -B clean verify)
set -a && source /opt/vaaleo/.env && set +a
docker compose -f infra/compose.yaml -f infra/compose.prod.yaml up -d --build
curl -fsS "https://${VAALEO_DOMAIN}/health"
```
