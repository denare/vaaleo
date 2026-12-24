# VaaLeo handoff

## 25 December 2026 · Source handoff

The implementation previously held as working changes above `0aaed64` is now split into commits on `main`. The sequence covers repository safeguards, the gateway, Compose staging, Android, Android tests, CI and documentation. The application and gateway sources are unchanged during this packaging pass. The documentation removes device identifiers and clarifies weather consent. See [release evidence](RELEASE_EVIDENCE.md) for the new checks.

After publication, fetch `main` and fast-forward a clean checkout. Preserve local edits in their original worktree. Configure credentials locally only for approved online tests. The next acceptance task is physical-device verification, including camera recovery and calendar permissions. A source push does not approve a pilot, a deployment or a signed release.

## 2026-12-24 23:42 EAT · Final State Reconciliation & Product Acceptance Status

**Branch & revision**: `main` at `0aaed64` (`Document shared VaaLeo engineering workflow and preserve owner brief`, fast-forwarded from `docs/agent-handoff`). At the time of this snapshot the implementation, QA, infrastructure and reconciled docs were still local changes.

**Authoritative reconciled state**

1. **AI provider abstraction & active provider**: `Providers.java` now uses a clean `AiAdapter` abstraction supporting `AI_PROVIDER=auto|gemini|openai` with zero duplicated prompt, JPEG validation, HTTP timeout/size cap, or `[0-59]` parsing logic. Active local config in gitignored `infra/.env` (`chmod 600`) is **Google Gemini 3.5 Flash-Lite** (`GEMINI_API_KEY`, `AI_HOURLY_CAP=12`, `WEATHER_ENABLED=true`). Both Gemini and OpenAI are covered by loopback HTTP contract tests (13/13 backend tests passing); Gemini 3.5 Flash-Lite and Open-Meteo are live-verified.
2. **Credentials & Git history**: Audited all **364 Git objects** across `--all` (0 hits) and ran `qa/check_secrets.py` across working tree + archives (0 hits). `infra/.env.example` holds empty placeholders only; gateway logs had 0 leaks.
3. **Simplified UI & natural online/offline transitions**: Removed technical API/gateway buttons from the UI — unified `"Ask VaaLeo"` / `"Uliza VaaLeo"` (automatically tries cloud helper when enabled and seamlessly falls back to deterministic local matching when offline), `"Detect category"` / `"Tambua aina"`, `"Check weather"` / `"Angalia hali ya hewa"`, `"Smart helpers (weather and photo tagging)"`, silent weather auto-fetch on Today when online helpers are on, and single-line ellipsized bottom navigation labels.
4. **Verification results (all exit 0)**:
   - Backend `(cd backend && ./mvnw -B -o clean verify)` → **13/13 passed**; `docker compose -f infra/compose.yaml config -q` → OK.
   - Android `(cd android && ./gradlew --offline --max-workers=3 assembleDebug testDebugUnitTest assembleDebugAndroidTest bundleRelease lintDebug)` → **17/17 JVM unit tests passed**, **Lint 0 errors / 3 documented warnings**.
   - Emulator instrumentation (`JourneyTest` on API 37 AVD) → **7/7 passed** (`115.743s`, `docs/evidence/instrumentation.txt`).
   - Emulator live E2E → verified auto-weather (`Dodoma · 21.3 °C · Open-Meteo`), unified `Ask VaaLeo` live Gemini swap, seamless offline fallback after stopping gateway, multimodal `/tag` (`Shoes` → `Top`), and calendar import (`deny`/`empty`/`select`/`save`/`revoke`).
   - `qa/verify.py` → **122 paired EN/SW strings**, archive integrity verified; `BundleCheck.java` → `LANGUAGE negate=true`; release AAB manifest guard → `READ_CALENDAR=False`, `debug_network=False`, unsigned.
5. **Honest physical-device status**: Earlier in the session, the debug APK was installed and cold-launched on Pixel 7 (Android 17) and Samsung SM-M236L (Android 14). At reconciliation time, **`adb devices` is empty**, so automated physical-device QA on the Pixel 7 (real camera capture/process death, TalkBack, 500-item scrolling, reboot/timezone alarms, physical calendar import) remains **pending reconnection**.

**Final default offline artifacts (SHA-256)**

- `android/app/build/outputs/apk/debug/app-debug.apk`: `af8ea94331a9eee7f87aed638828fa3c177faa450974f1fc6cb31c85df7aed3b`
- `android/app/build/outputs/bundle/release/app-release.aab`: `ba8a55b26f5e1394e52fecffb203394065669b6f643fd4a23445a2639e9fb1cd`
- `backend/target/gateway-0.1.jar`: `8cf401f5aeb484bf1668bd2fc7bc76422e30d704442076bfcb8aeef04a52d1df`

**Remaining blockers before closed-beta / production release**

1. Reconnect Pixel 7 (plus Android 10 hardware) to complete physical camera, TalkBack, 500-item performance, alarm reboot/timezone, and real-device calendar QA.
2. Upgrade Gemini API from Free Tier to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial terms before real-user pilot traffic.
3. Supply owner release upload keystore, private HTTPS staging host, Play Data Safety / Tanzania legal review, remote CI/Trivy scan, and independent second-agent recheck.
