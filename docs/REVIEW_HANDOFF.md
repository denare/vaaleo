# Local review handoff

The initial review used the working tree based on `0aaed64` on `main`. Use the implementation checklist, ADR, threat model and release evidence alongside the source.

## Independent review and subsequent self-review

1. **Initial independent review (Gemini Neon in Antigravity, prior to remediation)**: Traced Android and backend paths, independently ran eight Maven tests, checked string parity and build logs. Did not operate an emulator or make provider calls. All P0/P1 findings below were remediated by Codex.
2. **Production-readiness integration and self-review (2026-12-24, Codex → Gemini Neon handoff continuation)**:
   - Integrated `docs/agent-handoff` (`0aaed64`) while preserving local `AGENTS.md` conventions.
   - Resolved 10 of 13 Android lint warnings (`9 × UseKtx`, `1 × DataExtractionRules`), fixed `NetworkSecurityConfig` (`includeSubdomains="false"`) in debug config, and documented the remaining 3 toolchain/false-positive/wrapper exceptions (`0 errors, 3 warnings`).
   - Completed and verified optional on-device `CalendarImport.kt` on the API 37 emulator (permission deny, grant/empty, synthetic event select/review/save, revoke) while keeping it strictly feature-flagged off (`CALENDAR=false`, `READ_CALENDAR` absent) in `app-release.aab`.
   - Fixed `Device.kt` `compress()` to use `ImageDecoder.setTargetSize` (`<= 960px`) + `bitmap.recycle()` so non-power-of-2 photos never exceed the gateway's `1024px` guard.
   - Guarded stale in-flight weather and photo-tagging callbacks in `MainActivity.kt` and `Journeys.kt`.
   - Migrated the optional AI provider adapter from OpenAI to Google Gemini 3.5 Flash-Lite (`gemini-3.5-flash-lite` via `x-goog-api-key` header) per owner decision, updated English/Kiswahili consent copy (`cloudNotice`) to disclose Gemini Free Tier review/training terms honestly, and updated loopback `HttpServer` contract tests in `GatewayTest.java` (12/12 passing).
   - Verified live Gemini 3.5 Flash-Lite (`/intent` footwear → `3`, replay → `401`, adversarial → `9`, multimodal `/tag` synthetic T-shirt JPEG → `0`) and live Open-Meteo weather end-to-end through `gateway-0.1.jar` and the Android emulator (`vaa-ai-tag.png`, `vaa-ai-intent.png`, `vaa-weather.png`, 0 crashes, 0 log leaks).
   - Expanded Android instrumentation tests to 7/7 passing (adding plan date validation/packing and local assistant/adversarial text tests) and unit tests to 17/17 passing (adding `everyResultUsesCurrentAvailableObjects`).
   - **Self-review note**: An independent second-agent re-review of this final diff has not yet been executed.
3. **Phase II implementation & self-review (2026-12-25, Gemini Neon)**:
   - Implemented Room schema v2 (`MIGRATION_1_2`, `2.json` exported) with structured garment attributes and inspectable/resettable `PreferenceSignal` table.
   - Upgraded `Engine.kt` with `ColorHarmony`, rich weather rules, 11 occasions, preference learning, diverse top-K reranking, and multi-factor `evaluateShop`; added `EngineEvaluationTest.kt` (8 evaluation tests, total 25/25 JVM tests passing).
   - Replaced single-category `/intent` UI with grounded tool-calling `POST /assistant` + offline bilingual `AssistantEngine.kt` (English/Kiswahili/mixed, strict tool allowlist, 0 fabricated IDs), upgraded `POST /tag` to structured `TagResult`, and expanded `POST /weather` to 24 Tanzanian cities + Open-Meteo TZ geocoding.
   - Live smoke testing of the packaged JAR caught a missing `@Autowired` annotation on `Gateway(Providers, ObjectMapper)` (which unit tests masked by calling the constructor directly). Fixed in `Gateway.java`, re-verified `15/15` Maven tests and live Gemini 3.5 Flash-Lite + Open-Meteo endpoints with 0 log leaks.
   - Cleaned 2 unused string resources (`newOutfit`, `unknownRequest`) to hold Android lint at `0 errors, 3 documented warnings`; verified `8/8` instrumentation tests on isolated API 37 emulator (including `migrationFromV1PreservesWardrobeData`) and in-place Room v1→v2 upgrade on physical Pixel 7 (`0` crashes).
   - **Self-review note**: Independent second-agent review of the Phase II diff was completed below.
4. **Independent Phase II review & remediation (2026-12-25, independent reviewer pass)**:
   - Audited backend (`Gateway.java`, `Providers.java`, `GatewayTest.java`, `infra/compose.yaml`, `infra/.env.example`), Android (`Closet.kt`, `Engine.kt`, `AssistantEngine.kt`, `Online.kt`, `MainActivity.kt`, `Journeys.kt`, `Capture.kt`, `Wardrobe.kt`, `Profile.kt`, `Device.kt`, EN/SW `strings.xml`), Room `1.json`→`2.json` migration, and redesigned screenshots (`docs/evidence/redesign/*.png`).
   - **Confirmed defects fixed & covered with targeted regression tests**:
     - **P1 — Consent disclosure accuracy (`strings.xml`, `values-sw/strings.xml`)**: `onlineNotice` omitted that `/assistant` sends basic garment names/tags (no photos) alongside questions; updated both EN and SW notices while keeping 179-string parity.
     - **P1 — Assistant over-filtering & state leaks (`AssistantEngine.kt`, `Journeys.kt`, `MainActivity.kt`)**:
       - `detectLocalPlan` set hard `dress` filters for `"comfortable"` (`dress=2`, excluding casual clothes) and occasion keywords (`harusi`/`wedding`/`office`), overriding `ContextRules.target` soft formality. Restricted hard `dress` filters to explicit dress-code words (`formal`/`rasmi`, `smart`/`nadhifu`/`professional`).
       - `check_item_compatibility` wrote synthetic `"prospective"` ID into `session.selection`; gated via `applyToToday = false` and rendered `previewLook` inline while keeping `session.selection` strictly owned IDs.
       - `get_outfit_suggestions` synced `updatedDress` and reconciled conflicting `session.pins` with `anchorPin` so `MainActivity` preserves the assistant's grounded selection.
       - `localKind` matched `"kitenge"`/`"kanga"` before `"shirt"`/`"shati"`/`"skirt"`/`"suruali"`, misclassifying `"Kitenge shirt"` as one-piece (`2`) instead of top (`0`); reordered specific garment types ahead of fabric/one-piece terms and added Tanzanian/Swahili footwear/garment synonyms (`ndala`, `sendo`, `kaptula`, `mkanda`, etc.).
       - `Today` hid `Ask VaaLeo` when `look == null`; changed to `items.isNotEmpty()` so users can ask wardrobe-gap/compatibility questions even when missing a category.
     - **P1 — Recommendation & data completeness (`Engine.kt`, `Wardrobe.kt`, `Profile.kt`)**:
       - Fixed unreachable pure-neutral branch in `ColorHarmony.score` (pure neutrals `3` vs neutral+accent `4`).
       - Extended rainy-weather open-footwear check to cover Swahili/subcategory terms (`ndala`, `sendo`, `slipper`, `flip`, `subcategory`).
       - Exposed Phase II attributes (`subcategory`, `material`, `style`, `weatherFit`, `occasions`) in `Wardrobe.kt` search and `Detail` ("More details").
       - Included `PreferenceSignal` (`preferences`) in `Profile.kt` JSON export and bumped export `"version"` to `2`.
     - **P2 — Gateway hardening (`Gateway.java`, `Providers.java`)**:
       - Validated sanitized `message` (`Providers.cleanText`) before `reserve()` so control-char-only `/assistant` requests return `400` without consuming AI budget.
       - Normalized whitespace in `/weather` city lookup so multi-space names (`"Dar  es  Salaam"`) hit `TZ_CITIES` directly.
       - Raised `/assistant` `maxTokens` from `220` to `300` to avoid JSON truncation on multi-UUID `excludeIds` + Swahili replies.
   - **Verification after remediation**: Backend `16/16` (`./mvnw -B -o clean verify`), Android JVM `28/28` (`EngineTest` 17 + `EngineEvaluationTest` 11), Android Lint `0 errors, 3 documented warnings`, `qa/verify.py` (`179` paired strings), `qa/check_secrets.py` (`0` hits), `docker compose config -q` (exit `0`).
   - **Not re-run in this session**: `JourneyTest` instrumentation suite (`adb devices -l` had no attached emulator/device; last passed `8/8` prior to these post-review edits and must be re-run before release) and live provider smoke test.

## Findings and disposition (initial independent review)

- **P0, bundle language delivery.** Disabled language splits. The lint warning persisted. Direct AAB protobuf inspection confirmed `LANGUAGE negate=true`. The Android test switched to Kiswahili and back on the emulator. Play-generated split APK delivery remains untested.
- **P0, cost limit.** Reserve capacity only after a valid, bounded payload and an available request slot. Invalid input consumes an abuse allowance but no provider budget. New test sends empty text, invalid JPEG and oversized text before two valid requests. Installation IDs now persist privately until opt-out and are excluded from export. The server retains known IDs for 24 hours of inactivity across hourly counter resets. A shared NAT still groups IP limits. Do not enable broad access until ingress and quotas are tested with realistic mobile traffic.
- **P0, shopping.** Only clean eligible items enter similarity and matching. Shop Check exposes editable occasion and dress code, distinguishes optional pairings and reports filter mismatches. A pinned core garment occupies one slot in its own category.
- **P0, release verification.** See RELEASE_EVIDENCE.md for actual runs. Use API 29 as the minimum. Reject invalid API origins at build time. Keep code shrinking off for the QA cycle. Unverified optimization is not a substitute for testing the signed distribution build.
- **P1, selection.** Rank category candidates for preference, formality, temperature and recent use before the cap. Favour less recently used IDs in a tie. Update only the requested optional slot when adding a layer. Reset the index on feedback changes. Added one-piece keywords and removed duplicate reset actions.
- **P1, scheduling.** Calculate the next local hour separately, force the next day on delivery, and check notification state before requesting access. Real reboot, time-zone change, permission withdrawal and OEM power management require testing on physical hardware.
- **P1, gateway.** Distinguish ambiguous classification from unavailable service. Allow five minutes of clock skew. Document cities, emit status and random trace ID without request content, and exercise the MVC boundary and loopback HTTP client contracts. Live OpenAI staging remains blocked on credentials.
- **P1, lifecycle.** Whole-app reset uses Android system data clearing and ends the process. Relaunch is required. Deleting a piece removes the associated outfit history. Further camera process-death, storage pressure, interrupted write and export testing is required on physical hardware.
- **P2, usability.** Localized plan dates, made checkbox rows clickable, matched system bars to the app theme and trimmed date input. Remaining checks include TalkBack, system dialogs, large fonts, mixed language formatting and a native-speaker copy review.

## Repeat verification

Use the README commands on a clean test emulator. Run `(cd backend && ./mvnw -B -o clean verify)` and `(cd android && ./gradlew --offline assembleDebug testDebugUnitTest lintDebug bundleRelease)`, plus `python3 qa/verify.py` and `python3 qa/check_secrets.py`. On a disposable emulator, run `JourneyTest` (7 tests) and verify offline mode, weather (if local gateway enabled), calendar import (debug only), and full data reset.

## Design V2 · 25 December 2026

Gemini 4 Neon independently reviewed local commit `93dee21` against `3bf85a7` read-only. The implementation owner ran builds and device tests. Disposition in `e714d17` follows.

- P1, Studio and Today. A stale body mode survived loss of the Kanzu. Prefer eligible body tracks after removal, preserve valid pins and allow explicit incomplete modes. Keep the selected deck mounted while ranks refresh on pin/history changes. Revalidate selected IDs before rendering.
- P1, Studio, Swap and AssistantEngine. Engine only includes requested optional pieces. Explicitly score replacement layers, cycle unlocked extras on shuffle and support removal through outfit options.
- P1/P2, Assistant. Label shopping results, show only owned matches, localize the placeholder and keep proposed IDs and context through activity recreation. Apply requires current ownership and Engine validation.
- P2, Tracks. Route partial taps to details, suppress duplicate image descriptions, reserve space for large labels, clamp narrow padding and use contrasting arrows.
- P3, Profile. Select date/time dialog theme from canvas luminance after the palette change.

Owner self-review also found a full drag could traverse both choices, and that the lower action was partially clipped on Pixel 7. Clamp the settled step and reserve more space for controls. See RELEASE_EVIDENCE.md for checks and remaining manual gates. Independent retest of fixes is pending.

## Smart Laundry · 2026-12-26

Independent Codex static review of feature/smart-laundry over eab0a47. Implementation owner handled builds and device tests. Addressed below-limit items in confirmed wash loads, inexact alarm replacement, context filters hiding laundry, selectable tile semantics, stale assistant and Studio candidates, editing over a newer wear, undo after saturated preference scores and earlier history removal, low-supply warnings before a pile forms, unconfirmed counts and weekday overflow. See LaundryTest, LaundryRoomTest and LaundryUiTest. The Pixel regression also caught unlock feedback replacing the Wear this undo action. Kept undo visible and released threshold-crossing pins on confirmation. Self-reviewed fixes and reran affected checks. No independent runtime attestation.

During manual first-install inspection, Today could restore the previous Wardrobe stack after returning from an editor. Back returned to the correct root. Commit 43cd08e skips restoreState for the existing Today root. Added LaundryUiTest.firstManualAdditionCanReturnToToday for the first-garment path.
