# Local QA evidence (Phase II)

25 December 2026 (16:56 EAT). Working tree over `79e53c1` (`main`, Phase II Intelligent Fashion Assistant & Production Engineering + independent review fixes & physical Pixel 7 walkthrough). No release signature. Active local dev AI config: Google Gemini 3.5 Flash-Lite (`AI_PROVIDER=auto`, `GEMINI_API_KEY` in gitignored `infra/.env`, `0600`, `AI_HOURLY_CAP=12`, `WEATHER_ENABLED=true`).

## Verification commands & results

```sh
(cd backend && ./mvnw -B -o clean verify)
(cd android && ./gradlew --no-configuration-cache :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug)
(cd android && ./gradlew --no-configuration-cache :app:bundleRelease)
python3 qa/verify.py
python3 qa/check_secrets.py
java -cp "<bundletool-jars>" qa/BundleCheck.java android/app/build/outputs/bundle/release/app-release.aab
apksigner verify --verbose android/app/build/outputs/apk/debug/app-debug.apk
jarsigner -verify android/app/build/outputs/bundle/release/app-release.aab
adb -s emulator-5554 shell am instrument -w -e class tz.vaaleo.JourneyTest tz.vaaleo.test/androidx.test.runner.AndroidJUnitRunner
adb -s <device-serial> install -r android/app/build/outputs/apk/debug/app-debug.apk
```

| Check | Result |
|---|---|
| Backend unit & HTTP contract tests (`GatewayTest`) | **16/16 passed** (exit 0; post-review remediation) |
| Live packaged gateway smoke test (`gateway-0.1.jar` on `127.0.0.1:18080`, Gemini 3.5 Flash-Lite + Open-Meteo) | **Passed on post-review JAR** (`GET /health` → `200 ai=gemini, weather=true`; `POST /weather` `"Dar  es  Salaam"` normalized → `200 28.2°C, 79% hum, 97% rain` & geocoded `"Bagamoyo"` → `200 30.7°C`; `POST /assistant` control-char-only → `400` before AI budget; `POST /assistant` Kiswahili `"Ninaenda kwenye harusi jioni."` → `200 get_outfit_suggestions, occasion=3, dress=-1, 0 fabricated IDs`; token replay → `401`; `POST /tag` synthetic blue T-shirt JPEG → `200 kind=0, color=blue, material=""`; `0` log leaks) |
| Android JVM unit & evaluation tests (`EngineTest` 17 + `EngineEvaluationTest` 11) | **28/28 passed** (exit 0; post-review remediation) |
| Android Lint (`lintDebug`) | **0 errors, 3 documented warnings** (`ObsoleteLintCustomCheck`, `AppBundleLocaleChanges` disproved by `BundleCheck.java`, pinned Gradle 9.6.0 wrapper) |
| Android Instrumentation tests (`JourneyTest`, disposable API 37 emulator, `-gpu host`) | **8/8 passed on post-review APK** in `49.948s`, including `migrationFromV1PreservesWardrobeData` and `localAssistantSwapAndAdversarialText` ([instrumentation.txt](evidence/instrumentation.txt)) |
| String parity & archive integrity (`qa/verify.py`) | **179 paired EN/SW strings**, all choice counts match |
| Credential scan (`qa/check_secrets.py`) | **0 hits** |
| Release AAB audit (`BundleCheck.java` + manifest) | **Passed on post-review AAB**: unsigned, `LANGUAGE negate=true`, `READ_CALENDAR=False`, `debug_network=False` |
| Docker Compose config check (`docker compose -f infra/compose.yaml config -q`) | **Passed** (exit 0) |
| Physical Pixel 7 (`panther`, Android 17 / API 37) | **Passed interactive walkthrough (`install -r`, existing data preserved)**: cold start `982 ms`, `0` crashes in `logcat`; real Camera intent opened via `FileProvider` & canceled cleanly; synthetic Tanzanian wardrobe (`White Kanzu`, `Brown Loafers`, `Black Boots`) added & cleaned up; Today outfit + bilingual assistant (Kiswahili `"Ninaenda kwenye harusi jioni"` + English `"Change shoes"`) grounded; Shop Check (`Khaki Jacket` → `"Works with your wardrobe"`, `Outfits found · 2`); offline cold-restart persistence verified; Calendar in-app rationale → OS `READ_CALENDAR` prompt → Deny handled gracefully (`"Calendar unavailable"`); EN↔SW switch verified; accessibility tree audit (`0` small click targets, `0` unlabeled clickables). Note: manual spoken TalkBack audio check, 500-item stress scroll, reboot/timezone alarm, and Android 10 hardware check remain pending. |

## Final artifact hashes (default offline config, `BuildConfig.API = ""`)

```text
373ab3a30c357deefbb8f4f3f3f18bd88933c00e302fbe7c8e5434b305932e39  android/app/build/outputs/apk/debug/app-debug.apk
14d8646e81737d74873a4d14f2abc50701f688d1f67b792347dbd9dbb1f08ebe  android/app/build/outputs/bundle/release/app-release.aab
7bb0189a315f6ded183e66d9da5f2ec760bce1b19cca4c9e95bf2e761ded9689  backend/target/gateway-0.1.jar
```

## Supporting reports

- [API_CONTRACT.md](API_CONTRACT.md) — Phase II backend endpoints, schemas, and security bounds.
- [EVALUATION_REPORT.md](EVALUATION_REPORT.md) — Synthetic wardrobe recommendation, color harmony, weather, shopping, and bilingual assistant evaluation.
- [PRIVACY_COMPLIANCE.md](PRIVACY_COMPLIANCE.md) — Data minimization, consent boundaries, retention, and deletion verification.
- [DESIGN_REVIEW.md](DESIGN_REVIEW.md) — Visual audit and curated screenshots under `docs/evidence/redesign/`.

## Remaining blockers before closed-beta / production release

1. **Remaining hardware checks**: Manual spoken TalkBack audio pass, 500-item stress scrolling, reboot/timezone alarm delivery, and Android 10 physical-device validation before enabling `CALENDAR=true` in release builds.
2. **Gemini Paid Tier & Open-Meteo commercial terms**: Upgrade from Gemini Free Tier to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial licensing before real-user traffic.
3. **Release signing, hosting & compliance**: Supply owner upload keystore, private HTTPS staging host, Play Data Safety / Tanzania privacy legal review, and remote CI/Trivy verification.
