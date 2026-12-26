# Acceptance checklist

The Android app is authoritative for garments, context, history, shopping and plans. The optional Spring gateway handles provider calls. See ADR.md for the schema and recommendation policy. A checked item describes implemented scope, not release approval.

- [x] Inspect starter repository, integrate `docs/agent-handoff` safely, preserve unrelated work. Bootstrap Android and backend wrappers, CI configuration, schema v1 and deployment files.
- [x] Local bilingual entry (179 matched English/Kiswahili strings with Gemini Flash consent notices), private photo intake (bounded `<= 960px` decode), structured garment recognition (`/tag`), manual CRUD, archive, search, availability, inspectable/resettable preference learning, and history.
- [x] Phase II hybrid recommendation engine (`Engine.kt`) with `ColorHarmony`, rich weather rules (heat, humidity, rain, wind, cool evenings), 11 occasions, diverse top-K reranking, explanations, pins, swaps, logging, undo, rejection, and multi-factor shopping/gap evaluation (`ShopVerdict`).
- [x] Grounded bilingual AI fashion assistant (`POST /assistant` + offline `AssistantEngine.kt`) with strict tool allowlist, zero fabricated garment IDs, and English/Kiswahili/mixed-language support.
- [x] Room schema v2 (`MIGRATION_1_2`) exported and verified on both isolated emulator (`migrationFromV1PreservesWardrobeData`) and physical Pixel 7 in-place upgrade (0 crashes).
- [x] Expanded Tanzanian weather (`POST /weather`: 24 built-in cities + Open-Meteo TZ geocoding with rich temp/humidity/wind/rain metrics).
- [x] Manual plans with date validation, multi-day packing deduplication, on-device calendar occasion heuristic, localized reminder scheduling, local export, reset and feedback draft.
- [x] Optional on-device calendar import (read-only, max 30 upcoming timed events over 30 days, user-reviewed before local save, zero cloud sync) implemented and verified on API 37 emulator; gated off (`CALENDAR=false`, `READ_CALENDAR` absent) in release builds until physical-device verification.
- [x] Offline-first mode with gated HTTPS weather (Open-Meteo) and multimodal AI (Google Gemini 3.5 Flash-Lite / OpenAI GPT-4.1 mini behind `AiAdapter`), disabled by default. Live Open-Meteo `/weather` (`Dodoma` + geocoded `Bagamoyo`) and live Gemini 3.5 Flash-Lite `/assistant` + structured `/tag` verified against packaged `gateway-0.1.jar` with 0 log leaks.
- [x] Android lint: 0 errors, 3 documented toolchain/wrapper/false-positive warnings.
- [x] Initial independent code review + Phase II self-review completed (see REVIEW_HANDOFF.md; independent second-agent review of Phase II diff pending).
- [ ] Upgrade Gemini API project from Free Tier to Paid Tier (no training on user inputs) and verify Open-Meteo commercial terms before enabling cloud features for real users.
- [ ] Verify all hardware and accessibility paths on a physical Android device and Android 10 (physical camera/process death, TalkBack, low-end 500-item scrolling, reboot/timezone alarms, real-device calendar import, signed upgrade).
- [ ] Complete human native-speaker review of Kiswahili/English copy and regional Tanzanian clothing tag accuracy.
- [ ] Validate approved private HTTPS staging host, billing controls, realistic NAT traffic, abuse protections, privacy and incident response. Verify CI and Trivy scan on an authorized host.
- [ ] Owner sign-off on brand, privacy, release signing, store declarations and consenting pilot. No live recruitment, publication or deployment.

## Design V2 · local Android scope

- [x] Independent body tracks, photo peeks, pinning, accessible navigation, explicit mode switch, missing-slot entry and exact Engine validation.
- [x] Wardrobe photo tiles, editor preview, shopping combinations, explicit Ask previews, grouped Me and shared dock.
- [x] English/Kiswahili parity, dark theme, device visual review and isolated debug package.
- [ ] Complete manual spoken TalkBack, keyboard-only, reduced motion, 320dp at large text and Android 10 hardware checks before wider distribution.

## Smart Laundry · 2026-12-26

- [x] Two-state lifecycle, conservative Room upgrade, thresholds, daily wear and undo.
- [x] Local availability across wardrobe, Today tracks, locks, Ask and Shop Check.
- [x] Batch controls, history, bilingual settings, local estimates and fresh forecast guidance.
- [ ] GitHub integration and distribution await explicit authorization. Current delivery is local only.
- 2027 roadmap deferred by owner: virtual try-on, advanced color analysis, shopping integrations and weekly outfit planning.
