# Local QA evidence

## 25 December 2026 · GitHub handoff checks

Self-review on Linux with OpenJDK 21.0.13.1. The implementation and CI changes on `main` through `d43e34e` are based on `0aaed64`. The remaining changes concern setup instructions, engineering documentation and synthetic test evidence. The original owner specification is unchanged.

The working checkout passed the following checks with exit code 0.

```sh
(cd backend && ./mvnw -o -B test)
(cd android && ./gradlew --offline --max-workers=3 :app:testDebugUnitTest :app:lintDebug)
python3 qa/verify.py
python3 qa/check_secrets.py
```

The gateway passed 13 tests and Android passed 17 JVM tests. Lint reported 0 errors and 3 documented warnings. The translation check found 122 matched keys, all three package checks passed and the credential pattern scan found no matches. Reports are generated under `backend/target/surefire-reports/`, `android/app/build/test-results/testDebugUnitTest/` and `android/app/build/reports/lint-results-debug.txt`.

A separate clean export of `d43e34e` used the same local SDK and dependency caches, without the ignored environment or prior build outputs. These commands all exited 0.

```sh
snapshot=$(mktemp -d)
git archive d43e34e | tar -x -C "$snapshot"
cd "$snapshot"  # Set ANDROID_HOME to the installed SDK before running Gradle.
(cd backend && ./mvnw -o -B clean verify)
(cd android && ./gradlew --offline --max-workers=3 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:bundleRelease)
python3 qa/verify.py
```

All 30 tests passed again. Clean lint reported 0 errors and 2 warnings, omitting the wrapper update notice. The APK, unsigned AAB and gateway JAR passed packaging checks. The clean build produced different hashes from the prior artifacts below. APK and JAR entry names and CRCs matched. The AAB also had a different CRC for `base/resources.pb`. This check demonstrates a successful rebuild, without establishing byte-for-byte reproducibility.

No new physical-device, emulator or live provider runs were performed for this source handoff. The following dated results record the prior integration work.

## 24 December 2026 · Integration run

24 December 2026 (23:42 EAT). Working tree over `0aaed64` (`main`, fast-forwarded from `docs/agent-handoff`). No remote publication. No release signature. No real personal wardrobe data. Active configured local AI provider: **Google Gemini 3.5 Flash-Lite** (`AI_PROVIDER=auto`, `GEMINI_API_KEY` in gitignored `infra/.env`, `0600`, `AI_HOURLY_CAP=12`, `WEATHER_ENABLED=true`). OpenAI GPT-4.1 mini remains supported via `AI_PROVIDER=openai` + `OPENAI_API_KEY` and is covered by loopback HTTP contract tests.

## Reproduction

From the project root on Linux with OpenJDK 21, Android SDK 37.0, build-tools 36.0.0, Android emulator 37.2.13, Gradle 9.6.0, Maven 3.9.11.

```sh
(cd backend && ./mvnw -B -o clean verify)
docker compose -f infra/compose.yaml config -q
(cd android && ./gradlew --offline --max-workers=3 assembleDebug testDebugUnitTest assembleDebugAndroidTest bundleRelease lintDebug)
python3 qa/verify.py
python3 qa/check_secrets.py
apksigner verify --verbose android/app/build/outputs/apk/debug/app-debug.apk
jarsigner -verify android/app/build/outputs/bundle/release/app-release.aab
```

## Security & Git History Audit

- **Git history scan**: Scanned all **364 Git objects** across `--all` (including all branches and checkpoint refs) for private keys, OpenAI `sk-`, AWS `AKIA`, Google `AIza`, and GitHub tokens → **0 hits**.
- **Working tree & archive scan**: `python3 qa/check_secrets.py` → **0 hits** across all tracked/untracked sources and first-level archive entries.
- **Runtime secrets**: `infra/.env` is gitignored (`.gitignore`) and `chmod 600`; `infra/.env.example` holds empty placeholders only.
- **Gateway logs**: Checked after every live run → **0 leaks** (only `trace=<uuid> status=<code>` logged; no keys, prompts, or image payloads).

## Backend

Maven verification exited 0 with **13/13 tests passed** (`GatewayTest`, zero failures/errors/skips):
- Single-use IP-bound grants, replay rejection (`401`), per-IP and installation quotas (`429`), invalid inputs rejected before spending provider budget, JPEG validation (8×8 valid, 1025×8 rejected `400`), weather cache, disabled mode (`503`), MockMvc redacted error boundary, `AI_PROVIDER` selection modes (`auto`, `gemini`, `openai`, invalid, cap=0), and loopback `HttpServer` contract tests for **both** Google Gemini 3.5 Flash-Lite and OpenAI GPT-4.1 mini plus Open-Meteo.
- `docker compose -f infra/compose.yaml config -q` → **OK** (exit 0).

Live provider checks against packaged `gateway-0.1.jar`:
- **Active live provider (Gemini 3.5 Flash-Lite + Open-Meteo)**: `GET /health` (200), `POST /weather` Dodoma (`25.0 °C`, 200), `POST /session` (200), `POST /intent` `"I want different footwear"` → `{"kind":3}` (200), replay → `401`, adversarial deletion prompt → `{"kind":9}` (200), multimodal `POST /tag` synthetic T-shirt JPEG → `{"kind":0}` (200), 0 log leaks.
- **OpenAI live check (historical)**: Reached `api.openai.com` and mapped live `HTTP 429` (`insufficient_quota` / `credit_balance_exhausted`) cleanly to redacted `HTTP 429`; replaced by Gemini per owner decision.

## Android

Final clean default offline build (`BuildConfig.API = ""`) exited 0:
- **17/17 JVM unit tests** (`EngineTest`) passed.
- **Android Lint**: **0 errors, 3 documented warnings** (`ObsoleteLintCustomCheck` in AndroidX lifecycle lint JAR, `AppBundleLocaleChanges` false positive disproved via `BundleCheck.java`, and pinned Gradle 9.6.0 wrapper).
- **String parity (`qa/verify.py`)**: **122 paired EN/SW strings**, all choice counts match.
- **Release AAB audit**: `jarsigner -verify` confirmed unsigned; `BundleCheck.java` confirmed `LANGUAGE negate=true`; manifest audit confirmed `READ_CALENDAR=False` and `debug_network=False`.
- **Debug APK**: `apksigner` v2 verified (`tz.vaaleo`, `versionCode=1`, `versionName=0.1`, `minSdk=29`, `targetSdk=37`).

```text
122 paired strings, all choice counts match
af8ea94331a9eee7f87aed638828fa3c177faa450974f1fc6cb31c85df7aed3b android/app/build/outputs/apk/debug/app-debug.apk
ba8a55b26f5e1394e52fecffb203394065669b6f643fd4a23445a2639e9fb1cd android/app/build/outputs/bundle/release/app-release.aab
8cf401f5aeb484bf1668bd2fc7bc76422e30d704442076bfcb8aeef04a52d1df backend/target/gateway-0.1.jar
Source and first-level archive credential pattern hits: 0
```

## Emulator & Physical Device Verification

- **API 37 Emulator Instrumentation Suite (`JourneyTest`)**: **7/7 passed** in `115.743s` ([instrumentation.txt](evidence/instrumentation.txt)) — manual CRUD, pin/swap/log/undo/dirty exclusion, Shop Check real-ID matches & single purchase, English ↔ Kiswahili switching, transactional deletion & stale-write rejection, plan date validation/packing & debug calendar presence, and unified `Ask VaaLeo` swap + adversarial text immunity.
- **API 37 Emulator Live E2E & Seamless Online→Offline Transitions** (using `-PlocalGateway` over `adb reverse` to `gateway-0.1.jar`, then rebuilt cleanly to offline-default):
  - **Auto-weather on Today**: Enabling `Smart helpers (weather and photo tagging)` with `Dodoma` auto-fetched `Dodoma · 21.3 °C · Open-Meteo · 11:30 PM` on Today without any manual API button ([vaa-final-today.png](evidence/vaa-final-today.png), [vaa-final-me.png](evidence/vaa-final-me.png)).
  - **Unified `Ask VaaLeo` online + seamless offline fallback**: Sent `"I want different footwear"` online → live Gemini 3.5 Flash-Lite swapped shoes; stopped gateway (simulating network drop) → sent `"change shoes"` on the exact same `Ask VaaLeo` button → seamlessly fell back to local deterministic swap with 0 error banners and 0 crashes.
  - **Multimodal photo tagging (`/tag`)**: Selected synthetic T-shirt JPEG via Photo Picker, set Category to `Shoes`, tapped `Detect category` → live Gemini updated Category to `Top` ([vaa-ai-tag.png](evidence/vaa-ai-tag.png), [vaa-ai-intent.png](evidence/vaa-ai-intent.png)).
  - **Optional Calendar Import (debug feature-flagged)**: Verified permission deny, grant/empty, synthetic event select/review/save ([vaa-calendar.png](evidence/vaa-calendar.png)), and permission revoke.
  - **Offline/Accessibility archive**: Airplane mode, dark mode, cold restart, notification deny/grant/alarm cancel, JSON export, full reset, Kiswahili UI, and 1.3× font scale ([vaa-look.png](evidence/vaa-look.png), [vaa-planned.png](evidence/vaa-planned.png), [vaa-sw.png](evidence/vaa-sw.png), [vaa-large.png](evidence/vaa-large.png)).
- **Physical devices (honest status)**:
  - Earlier in the session, the local-gateway debug APK was installed and cold-launched on **Pixel 7** (Android 17 / API 37, `TotalTime: 1,230 ms`) and **Samsung SM-M236L** (Android 14 / API 34, `TotalTime: 2,914 ms`) for owner manual inspection.
  - At final reconciliation (23:42 EAT), **`adb devices` is empty** (neither Pixel 7 nor SM-M236L is attached). Automated end-to-end physical hardware tests (real camera capture/process death, TalkBack, 500-item handset scrolling, reboot/timezone alarms, physical calendar import) remain **not executed** on the connected Pixel 7 until it is reattached.

## Remaining Release Blockers

1. **Physical Pixel 7 & Android 10 hardware QA**: Reconnect the Pixel 7 (and test on Android 10 hardware) to verify real camera capture/process death, TalkBack, 500-item scrolling, reboot/timezone alarms, signed upgrade retention, and real-device calendar import (required before enabling `CALENDAR=true` in release builds).
2. **Gemini Paid Tier & Open-Meteo commercial terms**: Upgrade from Gemini Free Tier (where Google may review/use inputs for service improvement) to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial licensing before inviting real users.
3. **Release signing, hosting & compliance**: Supply an owner upload keystore, private TLS staging host, Play Data Safety & Tanzania privacy legal review, remote CI/Trivy scan, and an independent second-agent recheck of this final diff.
