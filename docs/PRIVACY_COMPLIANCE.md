# VaaLeo — Privacy & Compliance Checklist (Draft for Owner Review)

> **Important:** This checklist documents what is actually implemented in VaaLeo and what remains for owner legal/policy review. It is **not** a claim of formal legal certification or Play Store approval.

## 1. Implemented privacy-by-design controls

- **Local-first storage**: Wardrobe items, photos, plans, wear history, and learned preference signals stay on-device in sandboxed Room SQLite (`closet`) and app-private `files/pieces/`.
- **Backup exclusion**: `android:allowBackup="false"`, `android:fullBackupContent="false"`, `android:dataExtractionRules="@xml/transfer"`.
- **No third-party analytics or ad SDKs**: Zero advertising SDKs, zero third-party telemetry libraries, zero crash-reporting PII collectors.
- **Explicit opt-in for external processing**: Cloud features (`online = false`, `autoPhoto = false`) and optional usage analytics (`analytics = false`) are disabled by default. Default builds without `-PapiUrl` ship with `BuildConfig.API = ""`.
- **Gemini Free Tier privacy boundary (`AI_DATA_TIER=free`)**:
  - Unpaid Gemini API terms allow Google to use prompts/inputs to improve models and allow human review.
  - Therefore, on the zero-cost Cloudflare deployment (`AI_DATA_TIER=free`), the gateway **blocks `/tag` (garment photos) and `/assistant` (wardrobe records + free-form user messages)** with `503` before any upstream call. Android falls back cleanly to local entry and the on-device `AssistantEngine`.
  - Only sanitized, non-PII short slot strings (`<= 200` chars, emails/phones/URLs rejected) are permitted on `/intent`.
- **Weather data minimization & attribution**:
  - `/weather` transmits only a manually selected Tanzanian city/town name — never GPS coordinates.
  - Weather forecasts are sourced from Open-Meteo's non-commercial API under **CC BY 4.0** with attribution shown in the Android UI (`Open-Meteo`) and Privacy notice, and cached 1 hour in SQLite to minimize upstream traffic.
- **Optional privacy-preserving usage analytics**:
  - Separate opt-in toggle in `Me → Privacy and data` (default off).
  - Transmits only a random pseudonymous `installId` (UUID) and `appVersion` at most once per UTC day (`POST /analytics/ping`). Never collects wardrobe items, photos, assistant messages, contact info, advertising IDs, or GPS.
  - Clearly distinguishes **opted-in installations** from unique human users.
  - Individual installation records are automatically pruned after 30 days (`ANALYTICS_RETENTION_DAYS=30`); aggregated daily/monthly/yearly totals remain for project evaluation.
  - Turning off analytics or deleting all local data issues `DELETE /analytics/me` (authenticated by `X-Analytics-Id` + `X-Analytics-Key`) to immediately remove the installation record and clears all local analytics identifiers.
  - Owner analytics endpoints (`/admin/analytics`, `/admin/dashboard`) require a separate `ADMIN_ANALYTICS_SECRET` Bearer token and fail closed (`503`) if unconfigured.
- **User control & export**: Users can inspect and reset learned preferences (`Me → Style preferences`), export local JSON without photos, installation keys, or analytics keys (`Me → Privacy and data`), revoke online/analytics consent, or permanently delete all local data.
- **Redacted server logs**: Both the Cloudflare Workers gateway and Java Spring Boot gateway emit only `trace=<uuid> status=<code>` on errors and never log request bodies, secrets, or user content.

## 2. Tanzania Personal Data Protection Act (PDPA 2022) — Owner Review Items

- [ ] Confirm data controller registration and lawful basis / explicit consent wording in Kiswahili and English before wider public release beyond the colleague pilot.
- [ ] Review cross-border transfer requirements for Cloudflare Workers edge processing and Open-Meteo / Gemini API requests outside Tanzania.
- [ ] Upgrade Gemini API from Free Tier to **Paid Tier** (`AI_DATA_TIER=paid`, where Google excludes inputs from model training) before ever enabling cloud `/tag` or `/assistant` for real users.
- [ ] Verify Open-Meteo commercial licensing terms before any commercial launch.
- [ ] Publish owner-controlled privacy policy URL and user rights contact (access, correction, deletion) prior to Play Store publication.

## 3. Google Play Data Safety Declaration — Draft Mapping (Default Offline Build vs. Online Beta)

- **Default offline build (`BuildConfig.API = ""`)**: Collects/shares **no** user data off-device.
- **Online zero-cost beta build (`-PapiUrl=https://...`, `AI_DATA_TIER=free`)**: Disclose optional, user-initiated transmission of (a) manually selected city name (`Approximate location`) for Open-Meteo weather, (b) optional pseudonymous installation UUID + app version (`App info and performance`) only when usage statistics are opted in, and (c) sanitized non-personal garment slot text if `/intent` is invoked — all encrypted in transit (HTTPS) and removable via in-app controls. Personal photos and private wardrobe records stay strictly on-device.
