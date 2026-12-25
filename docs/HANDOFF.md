# VaaLeo handoff

## 2026-12-26 · Zero-Cost Cloudflare Serverless Deployment & Online Beta (`v0.1.0-beta.3`)

- **Branch**: `feat/cloudflare-gateway-beta3` (branched from `origin/main` at `5139ff4`), integrated via PR into `main` on `denare/vaaleo` (Private).
- **Live Cloudflare Workers Gateway**:
  - URL: `https://vaaleo-gateway.vaaleo-cloudflare-gateway.workers.dev`
  - Worker Version ID: `1ef5fefb-bf28-45a4-9df9-bc2817cdb822`
  - Plan / Cost: Cloudflare Workers Free plan + SQLite-backed Durable Object (`GatewayState`) + Open-Meteo non-commercial API + Gemini API Free Tier (`gemini-3.5-flash-lite`) = **$0/month**.
  - Secrets: `GEMINI_API_KEY` and `ADMIN_ANALYTICS_SECRET` stored exclusively in Cloudflare Worker Secrets (local owner backup of `ADMIN_ANALYTICS_SECRET` at `~/.local/share/vaaleo-beta/admin-analytics-secret`, `chmod 600`, outside Git).
- **Completed scope**:
  - Implemented TypeScript Cloudflare Workers gateway (`cloudflare-gateway/`) with SQLite-backed Durable Object `GatewayState` for persistent installation identities, single-use 90s Bearer tokens with replay protection, CGNAT-safe IP & per-installation/global quotas, 1-hour weather caching (24 built-in Tanzanian cities + Open-Meteo TZ geocoding), and optional privacy-preserving installation analytics (`POST /analytics/ping`, `DELETE /analytics/me`, private `GET /admin/analytics` & `GET /admin/dashboard`).
  - Enforced Gemini Free Tier privacy boundary (`AI_DATA_TIER=free`): `/tag` and `/assistant` return `503` without calling Gemini so personal photos and private wardrobe records stay strictly on-device; sanitized non-PII `/intent` uses `gemini-3.5-flash-lite`.
  - Preserved the Java Spring Boot `4.0.11` gateway (`backend/`) untouched (`21/21` tests + `qa/gateway_smoke.py` passing).
  - Updated Android app (`0.1.0-beta.3`, `versionCode 4`): added optional opt-in installation analytics toggle & deletion control in `Me → Privacy and data`, paired EN/SW strings (`189` pairs), Open-Meteo CC BY 4.0 attribution, and `OnlinePrivacyTest` unit tests.
  - Added Cloudflare Workers typecheck & Vitest suite to `.github/workflows/checks.yml`.
  - Built, signed (`CN=VaaLeo Internal Beta`), and verified `vaaleo-0.1.0-beta.3-online.apk` (`SHA-256: 40dce5e4d14c88ed7b92ecd752e88d4852c126b590b83a098fe7d18d86753aa5`), upgraded physical Pixel 7 (`27141FDH2003RS`) in place from `v0.1.0-beta.2` → `v0.1.0-beta.3` with data preserved and 0 crashes.
  - Updated `docs/API_CONTRACT.md`, `docs/DEPLOYMENT_GUIDE.md`, `docs/PRIVACY_COMPLIANCE.md`, `docs/RELEASE_EVIDENCE.md`, and `qa/cloudflare_smoke.py`.
- **Verification**: Cloudflare `10/10` + `0` npm audit vulnerabilities + live HTTPS smoke test (all checks passed); Java backend `21/21` + loopback smoke passed; Android JVM `37/37`, lint `0 errors`, `qa/verify.py` (`189` paired strings), `qa/check_secrets.py` (`0` hits), Pixel 7 in-place upgrade passed. See [docs/RELEASE_EVIDENCE.md](RELEASE_EVIDENCE.md).
- **Remaining manual / owner checks**:
  1. Unlock Pixel 7 and do a quick interactive tap-through on `v0.1.0-beta.3` (toggle Smart helpers in `Me → Privacy and data`, fetch live Dar es Salaam/Dodoma weather on `Today`, verify airplane-mode offline fallback, and optionally toggle anonymous installation stats).
  2. Complete Google Play upload signing (`tz.vaaleo` production AAB) and PDPA/Play legal review before any public Play Store launch.
  3. Only if cloud photo tagging (`/tag`) or cloud assistant (`/assistant`) is desired later: link a billed Google Cloud project to Gemini (Paid Tier) and set `AI_DATA_TIER = "paid"` in `cloudflare-gateway/wrangler.toml`.
