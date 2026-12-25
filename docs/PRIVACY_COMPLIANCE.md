# VaaLeo — Privacy & Compliance Checklist (Draft for Owner Review)

> **Important:** This checklist documents what is actually implemented in VaaLeo and what remains for owner legal/policy review. It is **not** a claim of formal legal certification or Play Store approval.

## 1. Implemented privacy-by-design controls

- **Local-first storage**: Wardrobe items, photos, plans, wear history, and learned preference signals stay on-device in sandboxed Room SQLite (`closet`) and app-private `files/pieces/`.
- **Backup exclusion**: `android:allowBackup="false"`, `android:fullBackupContent="false"`, `android:dataExtractionRules="@xml/transfer"`.
- **No unnecessary SDKs**: Zero advertising SDKs, zero analytics trackers, zero crash-reporting PII collectors.
- **Explicit opt-in for external processing**: Cloud features are disabled by default (`online = false`, `autoPhoto = false`). Default builds ship with `BuildConfig.API = ""`.
- **Data minimization**:
  - Photos are resized to `<= 960px` and re-encoded to JPEG (stripping EXIF/GPS metadata) before storage or opt-in `/tag` upload.
  - `/assistant` transmits only canonical wardrobe tags (`id`, `name`, `kind`, `color`, `dress`, `warmth`) — never photos, never calendar titles, never personal notes.
  - `/weather` transmits only a city/town name — never GPS coordinates.
  - On-device calendar import (`READ_CALENDAR`, debug-only until physical-device sign-off) reads only `TITLE` and `BEGIN` for up to 30 upcoming timed events over 30 days locally and never transmits calendar data to any server.
- **User control & deletion**: Users can inspect and reset learned preferences (`Me → Style preferences`), export local JSON without photos or installation tokens (`Me → Privacy and data`), revoke online consent (clearing `installation` and `autoPhoto`), or permanently delete all local data.
- **Redacted server logs & hardened gateway**: Gateway runs on Spring Boot `4.0.11` / Jackson 3 (`0` HIGH/CRITICAL Trivy CVEs), emits only `trace=<uuid> status=<code>`, fails closed (`503`) on quota storage faults, and ships with a TLS reverse-proxy overlay (`infra/compose.prod.yaml` + `infra/Caddyfile`) that enforces HTTPS, HSTS, and a 1.6 MB request body cap.

## 2. Tanzania Personal Data Protection Act (PDPA 2022) — Owner Review Items

- [ ] Confirm data controller registration and lawful basis / explicit consent wording in Kiswahili and English for optional cloud photo/text processing.
- [ ] Review cross-border transfer requirements before sending real user garment photos or styling queries to Google (Gemini API) or OpenAI servers outside Tanzania.
- [ ] Upgrade Gemini API from Free Tier (where Google may review/use inputs to improve services) to **Paid Tier** (or funded OpenAI with `store=false` and DPA) before inviting real pilot users.
- [ ] Verify Open-Meteo commercial licensing terms before commercial launch.
- [ ] Publish owner-controlled privacy policy URL and user rights contact (access, correction, deletion).

## 3. Google Play Data Safety Declaration — Draft Mapping (Default Offline Build vs. Online Staging)

- **Default offline build (`BuildConfig.API = ""`)**: Collects/shares **no** user data off-device.
- **Online-enabled build (`-PapiUrl=https://...`)**: Disclose optional, user-initiated transmission of (a) selected garment photo (`Photos and videos`) for category/attribute detection, (b) typed styling query (`App activity / user content`) for assistant intent, and (c) manually selected city name (`Approximate location`) for weather — all ephemeral on VaaLeo's gateway, encrypted in transit (HTTPS), and subject to the selected AI/weather provider's retention terms.
