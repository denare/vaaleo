# VaaLeo — Production Backend Deployment & Online Beta Guide

Simple, reliable, low-cost deployment runbook for the VaaLeo Spring Boot `4.0.11` gateway (`backend/`) using Docker Compose and automatic HTTPS via Caddy (`infra/compose.yaml` + `infra/compose.prod.yaml` + `infra/Caddyfile`).

---

## 1. Recommended Hosting (Simple & Affordable)

- **Server**: One small Linux VPS (**1–2 vCPU, 1–2 GB RAM, 20 GB SSD** — ~$4–$6/month on Hetzner Cloud, DigitalOcean, Linode, or similar, Ubuntu 24.04 LTS).
- **Why single-node**: The gateway uses an atomic file-backed quota store (`/data/quota-state.json` on Docker volume `quota_data`) and fits comfortably inside `512 MB` RAM (`-XX:MaxRAMPercentage=65`). No Redis, Kubernetes, or external database is needed for pilot or early production traffic.
- **Firewall**: Allow only `22/tcp` (SSH key-only), `80/tcp` (ACME HTTP-01 challenge + HTTPS redirect), and `443/tcp` (HTTPS). Never expose port `8080` publicly.
- **DNS**: Create an `A` (and optional `AAAA`) record for your API subdomain (e.g., `api.vaaleo.tz`) pointing to the VPS IP.

---

## 2. Environment & Provider Configuration

On the VPS (outside Git, `chmod 600 /opt/vaaleo/.env`):

```bash
# Public domain for Caddy automatic Let's Encrypt TLS
VAALEO_DOMAIN=api.vaaleo.tz

# AI provider: auto | gemini | openai
# Use Gemini Paid Tier (not Free Tier) or funded OpenAI (store=false) before real users.
AI_PROVIDER=gemini
GEMINI_API_KEY=<owner-supplied-gemini-paid-key>
GEMINI_MODEL=gemini-3.5-flash-lite

# Optional fallback / alternative provider
OPENAI_API_KEY=
OPENAI_MODEL=gpt-4.1-mini

# Global hourly AI request cap (0 disables AI; set e.g. 200 for closed pilot)
AI_HOURLY_CAP=200

# Optional weather (Open-Meteo — verify commercial terms before commercial launch)
WEATHER_ENABLED=true

# Durable quota & rate limits (defaults match infra/compose.yaml)
QUOTA_STATE_PATH=/data/quota-state.json
IP_HOURLY_CAP=180
IP_UNAUTH_HOURLY_CAP=40
IP_ENROLL_HOURLY_CAP=12
INSTALL_HOURLY_CAP=8
INSTALL_DAILY_CAP=24
```

> **Security note**: Never embed `GEMINI_API_KEY` or `OPENAI_API_KEY` in the Android app. All provider credentials live exclusively on the gateway host.

---

## 3. Build, Deploy & Verify

```bash
# 1. On the VPS, clone denare/vaaleo (private) and build the Spring Boot 4.0.11 JAR
cd /opt/vaaleo/repo
(cd backend && ./mvnw -B clean verify)

# 2. Launch gateway + Caddy TLS reverse proxy (read_only rootfs, uid 10001, cap_drop ALL)
set -a && source /opt/vaaleo/.env && set +a
docker compose -f infra/compose.yaml -f infra/compose.prod.yaml up -d --build

# 3. Verify HTTPS, health, and durable quota
curl -fsS "https://${VAALEO_DOMAIN}/health"
# Expected: {"status":"up","ai":"gemini","weather":true,"durableQuota":true}

# 4. Verify disabled/redacted error handling and weather endpoint
curl -fsS -X POST -H "Content-Type: text/plain" -d "Dar es Salaam" "https://${VAALEO_DOMAIN}/weather"
```

### Container Hardening Verified Locally (`2026-12-25`)
- Built `backend/Dockerfile` (`eclipse-temurin:21-jre-alpine`, UID `10001`), ran with `--read-only --tmpfs /tmp --cap-drop ALL -m 512m` and named volume `/data`, verified `/health`, persistent `/data/quota-state.json` across container restarts, and clean `Graceful shutdown complete` on `docker stop`.

---

## 4. Health Monitoring & Rollback

- **Uptime check**: Poll `GET https://${VAALEO_DOMAIN}/health` every 60s (e.g., UptimeRobot / Better Stack free tier). Alert on non-200 or `status != "up"`.
- **Logs**: `docker compose -f infra/compose.yaml -f infra/compose.prod.yaml logs --tail 100 api` (gateway logs only emit `trace=<uuid> status=<code>`; no user prompts or photos are logged).
- **Emergency kill switch** (disable AI/weather immediately without taking `/health` down): set `AI_HOURLY_CAP=0` and `WEATHER_ENABLED=false` in `/opt/vaaleo/.env`, then run:
  ```bash
  set -a && source /opt/vaaleo/.env && set +a
  docker compose -f infra/compose.yaml -f infra/compose.prod.yaml up -d api
  ```
- **Rollback to previous known-good revision**:
  ```bash
  git checkout <previous-verified-tag>
  (cd backend && ./mvnw -B clean verify)
  set -a && source /opt/vaaleo/.env && set +a
  docker compose -f infra/compose.yaml -f infra/compose.prod.yaml up -d --build
  ```

---

## 5. Building an Online-Enabled Android Beta (After Backend Verification)

`android/app/build.gradle` validates that `-PapiUrl` is strictly `https://...` and defaults to `""` (offline-only) when omitted. Once the deployed HTTPS gateway and authorized provider keys are verified:

```bash
# 1. Build online-enabled internal beta APK (preserves tz.vaaleo.studio & beta signing identity)
(cd android && ./gradlew -PstudioQA -PapiUrl="https://${VAALEO_DOMAIN}" :app:assembleBeta)

# 2. Sign with the existing internal beta key (colleagues upgrade in place without data loss)
./qa/sign_beta.sh ~/vaaleo-qa/vaaleo-0.1.0-beta.3-online.apk

# 3. Verify on physical device: online consent toggle in Me, live weather, AI tagging/assistant,
#    and graceful offline fallback when airplane mode is enabled.
```
