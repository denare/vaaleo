# Acceptance checklist

The Android app is authoritative for garments, context, history, shopping and plans. The optional Spring gateway handles provider calls. See ADR.md for the schema and recommendation policy. A checked item describes implemented scope, not release approval.

- [x] Inspect starter repository, integrate `docs/agent-handoff` safely, preserve unrelated work. Bootstrap Android and backend wrappers, CI configuration, schema v1 and deployment files.
- [x] Local bilingual entry (122 matched English/Kiswahili strings with Gemini Flash consent notices), private photo intake (bounded `<= 960px` decode), manual CRUD, archive, search, availability, preferences and history.
- [x] Real-ID outfit ranking with explanations, alternatives, pins, swaps, logging, undo, rejection, shopping and gap checks.
- [x] Manual plans with date validation, multi-day packing deduplication, localized reminder scheduling, local export, reset and feedback draft.
- [x] Optional on-device calendar import (read-only, max 30 upcoming timed events over 30 days, user-reviewed before local save, zero cloud sync) implemented and verified on API 37 emulator; gated off (`CALENDAR=false`, `READ_CALENDAR` absent) in release builds until physical-device verification.
- [x] Offline-first mode with gated HTTPS weather (Open-Meteo) and multimodal AI (Google Gemini 3.5 Flash-Lite) integrations, disabled by default. Both live Open-Meteo `/weather` and live Gemini 3.5 Flash-Lite `/intent` + multimodal `/tag` verified end-to-end through the local gateway and Android emulator using synthetic fixtures.
- [x] Android lint warnings reduced from 13 to 3 documented toolchain/wrapper/false-positive exceptions; 0 lint errors.
- [x] Independent initial code review and remediation. See REVIEW_HANDOFF.md.
- [ ] Upgrade Gemini API project from Free Tier to Paid Tier (no training on user inputs) and verify Open-Meteo commercial terms before enabling cloud features for real users.
- [ ] Verify all hardware and accessibility paths on a physical Android device and Android 10 (physical camera/process death, TalkBack, low-end 500-item scrolling, reboot/timezone alarms, real-device calendar import, signed upgrade).
- [ ] Complete human review of language, regional clothing tag accuracy and usability. Broader assistant intents and multi-attribute remote tagging remain incomplete.
- [ ] Validate approved private HTTPS staging host, billing controls, realistic NAT traffic, abuse protections, privacy and incident response. Verify CI and Trivy scan on an authorized host.
- [ ] Owner sign-off on brand, privacy, release signing, store declarations and consenting pilot. No live recruitment, publication or deployment.
