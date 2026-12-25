# Local QA evidence

25 December 2026 (01:45 EAT). Working tree over `85727e4` (`main`, containing the complete `DESIGN.md` Jetpack Compose UI redesign). Local changes only — not pushed to GitHub. No release signature. Active local dev AI config remains Google Gemini 3.5 Flash-Lite (`AI_PROVIDER=auto`, `GEMINI_API_KEY` in gitignored `infra/.env`, `0600`, `AI_HOURLY_CAP=12`, `WEATHER_ENABLED=true`).

## Verification commands & results

```sh
(cd backend && ./mvnw -B -o test)
(cd android && ./gradlew --offline --max-workers=3 assembleDebug testDebugUnitTest assembleDebugAndroidTest bundleRelease lintDebug)
python3 qa/verify.py
python3 qa/check_secrets.py
apksigner verify --verbose android/app/build/outputs/apk/debug/app-debug.apk
jarsigner -verify android/app/build/outputs/bundle/release/app-release.aab
adb -s emulator-5554 shell am instrument -w tz.vaaleo.test/androidx.test.runner.AndroidJUnitRunner
adb -s <device-serial> install -r android/app/build/outputs/apk/debug/app-debug.apk
```

| Check | Result |
|---|---|
| Backend unit & HTTP contract tests (`GatewayTest`) | **13/13 passed** (exit 0) |
| Android JVM unit tests (`EngineTest`) | **17/17 passed** (exit 0) |
| Android Lint (`lintDebug`) | **0 errors, 3 documented warnings** (`ObsoleteLintCustomCheck`, `AppBundleLocaleChanges` disproved by `BundleCheck.java`, pinned Gradle 9.6.0 wrapper) |
| Android Instrumentation tests (`JourneyTest`, API 37 emulator) | **7/7 passed** in `115.684s` ([instrumentation.txt](evidence/instrumentation.txt)) |
| String parity & archive integrity (`qa/verify.py`) | **175 paired EN/SW strings**, all choice counts match |
| Credential scan (`qa/check_secrets.py`) | **0 hits** |
| Release AAB audit (`BundleCheck.java` + manifest) | Unsigned, `LANGUAGE negate=true`, `READ_CALENDAR=False`, `debug_network=False` |
| Physical Pixel 7 (Android 17 / API 37) | In-place install succeeded, cold start `1,034 ms`, existing city preference preserved, 0 VaaLeo crashes ([pixel7-after.png](evidence/redesign/pixel7-after.png)) |

## Final artifact hashes (default offline config, `BuildConfig.API = ""`)

```text
175 paired strings, all choice counts match
85241d89362adfc779c901476faa20e46a8d2305d633e418d3dbed7ae9dece77 android/app/build/outputs/apk/debug/app-debug.apk
5051f5212c532b60d6df5c65932ad7146f327cf3e1e8900007e53d5047e93639 android/app/build/outputs/bundle/release/app-release.aab
8cf401f5aeb484bf1668bd2fc7bc76422e30d704442076bfcb8aeef04a52d1df backend/target/gateway-0.1.jar
Source and first-level archive credential pattern hits: 0
```

## Visual evidence

See [DESIGN_REVIEW.md](DESIGN_REVIEW.md) for the complete before/after visual audit and curated screenshots under `docs/evidence/redesign/`.

## Remaining blockers before closed-beta / production release

1. **Physical hardware walkthroughs**: Manual camera capture/process death, TalkBack, 500-item scrolling, reboot/timezone alarms, and real-device calendar import on Pixel 7 and Android 10 hardware before enabling `CALENDAR=true` in release builds.
2. **Gemini Paid Tier & Open-Meteo commercial terms**: Upgrade from Gemini Free Tier to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial licensing before real-user traffic.
3. **Release signing, hosting & compliance**: Supply owner upload keystore, private HTTPS staging host, Play Data Safety / Tanzania privacy legal review, and remote CI/Trivy verification.
