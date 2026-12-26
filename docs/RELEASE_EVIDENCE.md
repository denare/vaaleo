# Zero-Cost Serverless Deployment & Online Beta Verification (`v0.1.0-beta.3`) · 2026-12-26

Branch `feat/cloudflare-gateway-beta3` (branched from `origin/main` at `5139ff4`). Deploys the TypeScript Cloudflare Workers gateway (`cloudflare-gateway/`) with SQLite-backed Durable Objects (`GatewayState`) on the Cloudflare Workers Free plan (`$0/month`), live Open-Meteo weather (CC BY 4.0) with 1-hour SQLite caching, Gemini Free Tier (`gemini-3.5-flash-lite`) strictly bounded to non-sensitive `/intent` classification (`AI_DATA_TIER=free` blocks `/tag` and `/assistant` so photos and private wardrobe records stay on-device), and optional privacy-preserving installation analytics (`POST /analytics/ping`, `DELETE /analytics/me`, private `/admin/analytics` & `/admin/dashboard`).

- **Live Cloudflare Workers URL**: `https://vaaleo-gateway.vaaleo-cloudflare-gateway.workers.dev`
- **Deployed Worker Version ID**: `1ef5fefb-bf28-45a4-9df9-bc2817cdb822`
- **Configured Worker Secrets**: `ADMIN_ANALYTICS_SECRET` (owner copy saved `chmod 600` at `~/.local/share/vaaleo-beta/admin-analytics-secret`), `GEMINI_API_KEY` (stored encrypted in Cloudflare Worker Secrets only).

| Check | Result | Notes / Evidence |
|---|---|---|
| Cloudflare gateway typecheck & Vitest (`cd cloudflare-gateway && npm run typecheck && npm test`) | **10/10 passed** (exit 0) | Real SQLite (`node:sqlite`) persistence across restart, cryptographic `X-Installation` + `X-Installation-Key`, single-use Bearer replay protection, hourly/daily quotas, free-tier privacy boundaries, weather cache, analytics opt-in/deletion/retention, and private admin auth. |
| Cloudflare `npm audit --audit-level=high` | **0 vulnerabilities** (exit 0) | Upgraded `vitest` to `5.1.2` to clear transitive `tinypool` CVEs. |
| Live Cloudflare HTTPS smoke test (`python3 qa/cloudflare_smoke.py https://vaaleo-gateway.vaaleo-cloudflare-gateway.workers.dev`) | **All passed** (exit 0) | Verified `/health` (`ai: "gemini"`, `aiTier: "free"`, `weather: true`, `durableQuota: true`), live `/weather` for Dodoma (`20.1 °C`) & Dar es Salaam (`25.3 °C`) with Open-Meteo CC BY 4.0 attribution, invalid city redacted `400`, `/session` enrollment, live `gemini-3.5-flash-lite` `/intent` (`{"kind": 3}`), token replay `401`, wrong key `401`, free-tier `/assistant` blocked (`503`), `/analytics/ping`, `DELETE /analytics/me`, unauthenticated `/admin/analytics` `401`, and authenticated `/admin/analytics` + `/admin/dashboard` `200`. |
| Java Spring Boot gateway preserved (`(cd backend && ./mvnw -B clean verify) && python3 qa/gateway_smoke.py`) | **21/21 + smoke passed** (exit 0) | Existing self-hosted Java backend untouched and passing. |
| Android unit tests, lint & builds (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleBeta :app:assembleRelease :app:bundleRelease`) | **37/37 passed** (exit 0) | Added `OnlinePrivacyTest` (3 tests) verifying analytics credential stripping in export, consent revocation cleanup, and Open-Meteo attribution. `lintDebug` passed (`0` errors). |
| String parity & credential scan (`python3 qa/verify.py`, `python3 qa/check_secrets.py`) | **Passed** (exit 0) | `189` paired EN/SW strings; `0` credential hits across source and archives. |
| Online-enabled `v0.1.0-beta.3` APK build & signing (`-PapiUrl=https://vaaleo-gateway.vaaleo-cloudflare-gateway.workers.dev`, `./qa/sign_beta.sh`) | **Passed** (exit 0) | Package `tz.vaaleo.studio`, `versionName=0.1.0-beta.3`, `versionCode=4`, RSA-3072 `CN=VaaLeo Internal Beta` (v3 scheme), `zipalign -c -P 16 4`, non-debuggable, no `CAMERA` or `READ_CALENDAR`. |
| Physical Pixel 7 (`27141FDH2003RS`) in-place upgrade `beta.2` → `beta.3` | **Passed** (exit 0) | Upgraded `tz.vaaleo.studio` in place (`versionCode 3 → 4`, `firstInstallTime` preserved), launched `MainActivity` cleanly (`pid=21634`), `0` crashes in `logcat`. Interactive UI walkthrough on screen was not executed while the device remained lockscreen-locked. |

## Verified artifact SHA-256 hashes (`v0.1.0-beta.3`)

```text
40dce5e4d14c88ed7b92ecd752e88d4852c126b590b83a098fe7d18d86753aa5  vaaleo-0.1.0-beta.3-online.apk  (signed internal beta, tz.vaaleo.studio, versionCode 4)
```

---

# CI Operationalization & Production Deployment Verification · 2026-12-25

Repository transferred to `denare/vaaleo` (**Private**, owner `denare`, contributor `raphaelJ189`). PR #15 merged into `main` (`2b16a7b`) preserving commit history; superseded Dependabot PRs #2, #3, #4, #5, #7 closed.

| Check | Result | Notes / Evidence |
|---|---|---|
| Remote GitHub Actions CI on `main` (`2b16a7b`) | **3/3 jobs passed** | Run [`51840049056`](https://github.com/denare/vaaleo/actions/runs/51840049056): `Backend, Android, QA & Security` (Maven, gateway smoke, Compose, Gradle JVM/lint/APK/AAB, string parity, secret scan, Trivy `v0.36.0`), `Android Instrumentation (API 29)` (14/14), `Android Instrumentation (API 35)` (14/14). |
| Local Docker production container verification (`backend/Dockerfile`) | **Passed** (exit 0) | Built `eclipse-temurin:21-jre-alpine` image, ran with `--read-only --tmpfs /tmp --cap-drop ALL -m 512m` and named volume `/data` as UID `10001`; verified `/health`, persistent `/data/quota-state.json` across container restart, and `Graceful shutdown complete`. |
| Online-beta Android configuration (`android/app/build.gradle`) | **Verified** | Removed hardcoded empty `API` override in `beta` buildType so `beta` defaults to offline (`API = ""`) and cleanly accepts `-PapiUrl=https://<VAALEO_DOMAIN>` when building an online-enabled beta. See [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md). |

---

# Final Production Completion & Beta.2 Verification (`v0.1.0-beta.2`) · 2026-12-25

Branch `release/production-readiness`, worktree `/home/raphael/.t3/projects/vaaleo-release`. Supersedes `v0.1.0-beta.1` with Spring Boot `4.0.11` / Jackson 3 backend upgrade (**0 HIGH/CRITICAL Trivy CVEs**), production HTTPS reverse-proxy overlay (`infra/Caddyfile` + `infra/compose.prod.yaml`), Play App Signing script (`qa/sign_release.sh`), live Open-Meteo gateway verification, multi-device Android 14 side-by-side install, and physical Pixel 7 `v0.1.0-beta.1` → `v0.1.0-beta.2` upgrade + compact `320dp` / `1.3x` large-font / reduced-motion verification.

| Check | Result | Notes / Evidence |
|---|---|---|
| Backend Spring Boot `4.0.11` + Jackson 3 (`(cd backend && ./mvnw -B clean verify)`) | **21/21 passed** (exit 0) | Migrated `Gateway.java`, `Providers.java`, `QuotaStore.java`, `GatewayTest.java` to `tools.jackson.databind.*`. |
| Packaged gateway loopback smoke (`python3 qa/gateway_smoke.py`) | **Passed** (exit 0) | `/health`, disabled providers (`503`), redacted `trace`+`error`, persistent quota across restart, graceful shutdown. |
| Live Open-Meteo & fail-closed AI probe (loopback `WEATHER_ENABLED=true`) | **Passed** (exit 0) | Real Dar es Salaam forecast returned (`27.2°C`, `86%` humidity, `98%` rain prob); `/session` returned `503` without AI keys. |
| Trivy FS scan (`vuln,secret,misconfig`, `HIGH,CRITICAL`) | **0 Vulns, 0 Secrets, 0 Misconfigs** | All 6 previous Spring 6.2 EOL CVEs eliminated (`~/vaaleo-qa/trivy-sb4.json`). |
| Docker Compose base + prod HTTPS overlay (`infra/compose.yaml` + `infra/compose.prod.yaml`) | **Passed** (exit 0) | Validated Caddy TLS termination, HSTS, 1.6 MB body cap, `TRUST_PROXY_HEADERS=true`, `read_only: true`. |
| Android full build (`versionCode 3`, `0.1.0-beta.2` + `0.1.0` AAB) | **Passed** (exit 0) | `34/34` JVM tests (`EngineTest` 17, `EngineEvaluationTest` 12, `StudioTest` 5), Lint `0 errors / 2 warnings`. |
| String parity & credential scan (`qa/verify.py`, `qa/check_secrets.py`) | **Passed** (exit 0) | 187 paired EN/SW strings; `0` credential hits. |
| Signed `v0.1.0-beta.2` APK (`./qa/sign_beta.sh`) | **Passed** (exit 0) | Same `CN=VaaLeo Internal Beta` RSA-3072 key (`v3` scheme), `zipalign -c -P 16 4`, non-debuggable, no `CAMERA` / `READ_CALENDAR`. |
| Physical Pixel 7 (`27141FDH2003RS`, Android 17 / API 37): `beta.1` → `beta.2` upgrade | **Passed** (exit 0) | Seeded 3 garments on `v0.1.0-beta.1` (`versionCode 2`), upgraded in-place to `v0.1.0-beta.2` (`versionCode 3`), verified all 3 garments and language preserved intact, `0` crashes. |
| Physical Pixel 7: Compact `320dp` (`wm density 540`) + `1.3x` Large Font + Reduced Motion (`0`) | **Passed** (exit 0) | Verified `Today` and `Wardrobe` screens remain reachable and unclipped with `0` crashes; 2 PNGs saved in `~/vaaleo-qa/release-v0.1.0-beta.2/screenshots/`. |
| Physical Samsung Galaxy M23 5G (`RFCWA05JQ4B`, Android 14 / API 34) | **Side-by-side install passed** | Verified `tz.vaaleo.studio` (`v0.1.0-beta.1`) installs cleanly alongside `tz.vaaleo` on Android 14; interactive UI skipped because device was PIN-locked. |
| Local headless API 37 emulator (`qa.avd`) | **Blocked (SwiftShader SIGSEGV)** | QEMU2 CPU thread hang / exit 139 under headless SwiftShader; physical Pixel 7 used for all runtime checks instead. Physical Android 10 (API 29) hardware remains unavailable locally. |

## Verified artifact SHA-256 hashes (`v0.1.0-beta.2`)

```text
1dd09e646e3debca8dbbb6cb06fb49b36a4df95c70c18befcbd57b094ae92b42  vaaleo-0.1.0-beta.2-offline.apk  (signed internal beta, tz.vaaleo.studio, versionCode 3)
78137816b5ba1b1975bcbc4a524c6887fbb767429e21f5bc20cf073ac1712053  vaaleo-0.1.0-release-unsigned.aab (unsigned production AAB, tz.vaaleo, versionCode 3)
2804009ab019bb192fdb9800cd5d1d7e4494517540e61fbf2f9e218b896dfb74  android/app/build/outputs/apk/debug/app-debug.apk
35b38fb17713650b337f7c3e7d7647684177555c69b7dde13a398bebf1c3a208  backend/target/gateway-0.1.jar
```

---

# Release Readiness & Beta Verification (`v0.1.0-beta.1`) · 2026-12-25

Branch `release/production-readiness`, worktree `/home/raphael/.t3/projects/vaaleo-release`, based on `design/v2` (`1ad8ec2`, which already includes all `main` commits through `3bf85a7`). Ubuntu x86_64, OpenJDK 21.0.13.1, Gradle 9.6.0, Maven wrapper, Docker Compose, Trivy, Android SDK compile/target 37 (`minSdk 29`), physical Pixel 7 (`27141FDH2003RS`, Android 17 / API 37). Only the isolated `tz.vaaleo.studio` package was installed/modified on the Pixel 7; `tz.vaaleo` was untouched.

## Verification commands & results

| Check | Result | Notes / Evidence |
|---|---|---|
| Backend unit, durability & fail-closed tests (`(cd backend && ./mvnw -B clean verify)`) | **21/21 passed** (exit 0) | Includes quota storage fault fail-closed, bounded provider response bodies/latency, durable restart, CGNAT fairness, and installation key hijack rejection. Patched `backend/pom.xml` to Spring Boot `3.5.16`, Tomcat `10.1.63`, Jackson `2.22.4`. |
| Packaged gateway loopback smoke test (`python3 qa/gateway_smoke.py`) | **Passed** (exit 0) | Verified `/health`, disabled providers (`503`), redacted error payloads (`trace` + `error` only), persistent quota counter across restart, and graceful Tomcat shutdown. |
| Docker Compose validation (`docker compose -f infra/compose.yaml config -q`) | **Passed** (exit 0) | Validated read-only rootfs and `quota_data:/data` mount. |
| Android JVM unit & evaluation tests (`:app:testDebugUnitTest`) | **34/34 passed** (exit 0) | `EngineTest` (17), `EngineEvaluationTest` (12), `StudioTest` (5); 0 skipped, 0 failures. |
| Android Lint (`:app:lintDebug`) | **0 errors, 2 warnings** (exit 0) | `android/app/build/reports/lint-results-debug.txt` (library lint API compatibility + `AppBundleLocaleChanges`). |
| Full Android build (`:app:assembleDebug :app:assembleDebugAndroidTest :app:assembleBeta :app:assembleRelease :app:bundleRelease`) | **Passed** (exit 0) | Produced `app-beta-unsigned.apk` (`tz.vaaleo.studio`, `0.1.0-beta.1`, `versionCode 2`, non-debuggable, `BuildConfig.API=""`, `CALENDAR=false`) and unsigned `app-release.aab` (`tz.vaaleo`, `0.1.0`, `versionCode 2`). |
| Physical Pixel 7 instrumentation (`JourneyTest`, `PrivacyTest`, `StudioJourneyTest`) | **14/14 passed** in `36.912s` (exit 0) | Includes credential-free export check, wear-learning deduplication, EXIF rotation, 500-item photo-backed wardrobe scrolling (`2` licensed JPEGs, `TOTAL PSS 218 MB`), and assistant IME/semantics checks. |
| In-place upgrade safety on Pixel 7 (`tz.vaaleo.studio` `0.1` → `release/production-readiness`) | **Passed** (exit 0) | Preserved `Piece`, `Plan`, `PreferenceSignal`, `Record`, installation identity, reminder hour, and image across upgrade. |
| Signed beta APK verification (`./qa/sign_beta.sh`) | **Passed** (exit 0) | RSA-3072 internal beta key (`CN=VaaLeo Internal Beta`), `apksigner verify` (v3 scheme) passed, `zipalign -c -P 16 4` passed, manifest verified non-debuggable with no `CAMERA` or `READ_CALENDAR`. |
| Signed beta APK fresh install & end-to-end walkthrough on Pixel 7 | **Passed** (exit 0) | Fresh install (`0` preloaded test items), cold start `698 ms`, onboarding (`English`), manual Top/Bottom/Shoes creation, `Today` studio + honest offline explanation (`Weather not checked`), `Wardrobe`, `Check`, `Ask VaaLeo`, `Me`, cold restart (`299 ms`) preserving all data, `0` crashes in `logcat`. Real screenshots captured locally. |
| String parity & archive check (`python3 qa/verify.py`) | **Passed** (exit 0) | 187 paired EN/SW strings; all choice counts match. |
| Secret scan (`python3 qa/check_secrets.py`) | **0 hits** (exit 0) | Source and first-level archives clean. |
| Trivy filesystem scan (`vuln,secret,misconfig`, `HIGH,CRITICAL`) | **0 secrets, 0 misconfigs; 6 remaining CVEs in `backend/pom.xml`** | Reduced from 33 to 6 HIGH/CRITICAL CVEs by updating to Spring Boot `3.5.16`, Tomcat `10.1.63`, Jackson `2.22.4`. Remaining 6 CVEs (`CVE-2026-59414`, `CVE-2026-59282`, `CVE-2026-47889`, `CVE-2026-47884`, `CVE-2026-47890`, `CVE-2026-59313`) require a major Spring Boot `4.0` / Spring Framework `7.0.9` upgrade; intentionally deferred while `v0.1.0-beta.1` is offline-only and backend is not publicly hosted. |
| Remote GitHub Actions CI | **Blocked by account/billing `startup_failure`** | Repo Actions enabled (`allowed_actions: all`), yet all push runs and GitHub's own Dependabot runs fail in `0s–2s` with `startup_failure`. Local equivalent pipeline codified in `qa/release.sh` and `.github/workflows/checks.yml` updated with API 29+35 matrix, gateway smoke test, and artifact uploads. |

## Verified artifact SHA-256 hashes (`v0.1.0-beta.1`)

```text
66c23388f8682d0f5e36771814920bcba1395f242af383f871aa427c838224ec  vaaleo-0.1.0-beta.1-offline.apk  (signed internal beta, tz.vaaleo.studio)
f465d53e776638abdabd022a4f382247d55c5741e5509422d59d8f42a5e272a3  vaaleo-0.1.0-release-unsigned.aab (unsigned production AAB, tz.vaaleo)
8db661f6d1b1d8cc0a72aa617291ce0433533d65559a800ca3d7579f9dc4200c  android/app/build/outputs/apk/debug/app-debug.apk
243eab22d278b720def42983a83083d5ca073caddcbc90cbf7786dab35bd0519  backend/target/gateway-0.1.jar
```

---

# Design V2 · local acceptance · 2026-12-25

Branch `design/v2`, base `3bf85a7`, app revision `e714d17`. Ubuntu x86_64, OpenJDK 21.0.13.1, Gradle 9.6.0, compile/target 37, minimum 29. Pixel 7, Android 17 API 37. Only the isolated `tz.vaaleo.studio` debug profile was used. Local build outputs and photos excluded from Git.

- Baseline `(cd android && ./gradlew --offline :app:testDebugUnitTest)` exited 0 with 29 tests. Initial instrumented run hit onboarding recreation timing. After awaiting the new screen the 11-test suite passed. A later 12-test iteration exposed full-width wrap and activity timing. The new gesture clamps to one garment and instrumentation awaits destruction of the language picker activity.
- `(cd android && ./gradlew --offline -PstudioQA --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:bundleRelease)` exited 0. JVM 34 passed (17 Engine, 12 EngineEvaluation, 5 Studio), no skipped tests. See `android/app/build/test-results/testDebugUnitTest/` and `android/app/build/reports/lint-results-debug.txt`.
- `python3 qa/verify.py` and `python3 qa/check_secrets.py` initially blocked by missing archives in fresh checkout. Both exited 0 after packaging and reusing the existing unchanged backend JAR. 188 paired resources, matching choice counts, unsigned release bundle, zero source/first-level archive pattern hits. No changes to backend or dependencies. Remote CI, full dependency scan and live services not run here.
- `apksigner verify android/app/build/outputs/apk/debug/app-debug.apk` and `aapt dump badging android/app/build/outputs/apk/debug/app-debug.apk` from SDK build-tools 36.0.0 passed. Debug SHA-256 `65f53e293c41e05c55601fb2c7943b37546a6f50629b95bf45ad6d69de8c3b3b`. Unsigned bundle `android/app/build/outputs/bundle/release/app-release.aab` SHA-256 `093f3528fb3274daa62aa08eeadafaae4ca365101199a8216d40716fa184e938`.
- Device setup from repository root, only on a disposable QA profile. `adb install -r android/app/build/outputs/apk/debug/app-debug.apk` and `adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` both exited 0. Run `adb -d shell am instrument -w -e class tz.vaaleo.StudioJourneyTest,tz.vaaleo.JourneyTest tz.vaaleo.studio.test/androidx.test.runner.AndroidJUnitRunner`. A USB interruption lost the first command's result. Android TestRunner logged 11 passes and an assistant timeout waiting for the offline reply. Isolated rerun with `-e class tz.vaaleo.JourneyTest#localAssistantSwapAndAdversarialText` passed in 4.452s.
- The second run also logged an assistant timeout, this time after the second Send tap. The test had tapped coordinates during keyboard motion. Test-only revision exercises the enabled Send semantics action and keyboard IME action. `(cd android && ./gradlew --offline -PstudioQA --max-workers=2 :app:assembleDebugAndroidTest :app:lintDebug)` exited 0. Lint had zero errors and four warnings (library lint compatibility, dynamic locales and two existing unused strings).
- Visual QA used a temporary instrumentation fixture reading the owner's PNG in the isolated QA cache. Only garment regions were used to seed local Room rows. No images or seed code in the app or Git. Pixel 7 screenshots during iteration are under ignored `android/app/build/outputs/qa/` including Today (before/after action spacing), dark Kiswahili, Kanzu, Wardrobe, detail, photo editor, Ask, manual shopping verdict and Me. The camera alignment frame is on the in-app preview after capture. The system camera handles capture. No fabricated forecast or generated outfit composite. The 500-row test used the existing synthetic bitmap fallback for this branch.
- Remaining unverified gates include the physical camera capture/cancel round trip, human-ear TalkBack, 320dp large text and keyboard-only walkthrough, reduced motion, Android 10 hardware, live gateway and pilot usability. No public deployment, paid operations or release signing. Existing release blockers below still apply.
- Final test revision `2a2014b` with app `e714d17`. Both APKs installed in the disposable studio package. `adb -d shell pm clear tz.vaaleo.studio` exited 0 before the clean run. The above instrumentation command exited 0, 12 passed in 41.596s, none skipped. Recorded output on-device to tolerate USB interruptions, retrieved [runner summary](evidence/design-v2-instrumentation.txt), removed the temporary log, uninstalled the test package and cleared QA fixtures. Verified English Today on the final APK, empty/partial closet and manual entry. Launch the installed app labelled VaaLeo via `adb shell am start -n tz.vaaleo.studio/tz.vaaleo.MainActivity` to distinguish from the original installation.

# Local & CI QA evidence (Phase III: Technical Hardening)

25 December 2026 (17:25 EAT). Working tree over `b1e12b0` (`main`, Phase III Technical Hardening: durable file-backed quota management + CGNAT-safe cryptographic installation identity, strictly grounded recommendation explanations, GitHub Actions CI with Trivy, physical Pixel 7 hardware checks, and closed pilot preparation). No release signature.

## Verification commands & results

```sh
(cd backend && ./mvnw -B -o test)
(cd backend && ./mvnw -B -o package -DskipTests)
docker compose -f infra/compose.yaml config -q
(cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug)
(cd android && ./gradlew :app:connectedDebugAndroidTest :app:bundleRelease)
python3 qa/verify.py
python3 qa/check_secrets.py
```

| Check | Result |
|---|---|
| Backend unit & durability tests (`GatewayTest`) | **18/18 passed** (exit 0; adds `durableQuotaSurvivesBackendRestart` across simulated restarts with `@TempDir`, cryptographic `X-Installation-Key` `401` hijack rejection, and `sharedMobileIpCgnatAndRoamingWorkFairly`) |
| Docker Compose config check (`infra/compose.yaml`) | **Passed** (exit 0; mounts `quota_data:/data` with `read_only: true` rootfs) |
| Android JVM unit & evaluation tests (`EngineTest` 17 + `EngineEvaluationTest` 12) | **29/29 passed** (exit 0; adds `groundedExplanationsNeverClaimUnverifiedWeatherColorOrOccasion` verifying EN/SW `Confirmed` vs `Unconfirmed` separation and zero ungrounded weather/colour/occasion claims) |
| Android Lint (`lintDebug`) | **0 errors** (exit 0) |
| Physical Pixel 7 (`27141FDH2003RS`, Android 17 / API 37) Instrumentation (`JourneyTest`) | **10/10 passed** in `36.033s` (direct `am instrument` run with 3 real open-licensed Wikimedia Commons high-res JPEGs — `1064×1600`, `1280×1920`, `734×1026` — staged locally, compressed via `Context.compress(Uri)` to `<= 960px`, decoded across Today + all 500 scrolled `LazyVerticalGrid` items in `wardrobe500ItemScrollingAndAccessibilityLabels`, `0` unlabeled clickables, plus `rebootAndTimezoneReminderReschedule`; all staged photos cleaned up after run) |
| String parity & archive integrity (`qa/verify.py`) | **179 paired EN/SW strings**, all choice counts match |
| Credential scan (`qa/check_secrets.py`) | **0 hits** |
| Remote GitHub Actions CI (`.github/workflows/checks.yml`) | **Triggered on `push` to `main` (`e19fdc6`), blocked by account-level `startup_failure`** — Run [`51799165078`](https://github.com/raphaelJ189/vaaleo/actions/runs/51799165078) concluded with `startup_failure` (`0` jobs started); YAML validated locally (`yaml.safe_load` OK). GitHub's own dynamic `Dependabot Updates` runs (`51671797677`, `51671797696`, `51671797729`) also concluded with `startup_failure` prior to this push, indicating an account/billing-level Actions runner block on this private repository (owner action required in GitHub Billing / Actions settings). |
| Physical Android 10 (API 29) hardware & human-ear TalkBack audio pass | **Blocked / hardware unavailable locally** (only Pixel 7 on Android 17 attached; `minSdk 29` and API-level lint verified; automated TalkBack semantics passed) |

## Final artifact hashes (default offline config, `BuildConfig.API = ""`)

```text
a996644e961d0a8be271ea64bb4ffb2c14d6eefaf780f1f6fdfdccd33f16d834  android/app/build/outputs/apk/debug/app-debug.apk
0e9817f993bebf20abf4f9c72ddf4e9a4b6857facbabd0e65a8e3e77d64ed2e3  android/app/build/outputs/bundle/release/app-release.aab
b75a5686d35d9db594fd59918c0a14986c60229420fdf8fd015f26e73197d59a  backend/target/gateway-0.1.jar
```

## Supporting reports

- [API_CONTRACT.md](API_CONTRACT.md) — Phase III gateway endpoints, durable quota & installation key auth, and security bounds.
- [PILOT_GUIDE.md](PILOT_GUIDE.md) — Closed pilot user testing guide, anonymous feedback questionnaire, and measurable Go/No-Go acceptance criteria.
- [EVALUATION_REPORT.md](EVALUATION_REPORT.md) — Synthetic wardrobe recommendation, color harmony, weather, shopping, and bilingual assistant evaluation.
- [PRIVACY_COMPLIANCE.md](PRIVACY_COMPLIANCE.md) — Data minimization, consent boundaries, retention, and deletion verification.
- [DESIGN_REVIEW.md](DESIGN_REVIEW.md) — Visual audit and curated screenshots under `docs/evidence/redesign/`.

## Remaining blockers before closed-beta / production release

1. **Physical hardware checks**: Manual human-ear TalkBack audio walkthrough and physical Android 10 (API 29) device validation before enabling `CALENDAR=true` in release builds.
2. **Gemini Paid Tier & Open-Meteo commercial terms**: Upgrade from Gemini Free Tier to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial licensing before real-user traffic.
3. **Release signing, hosting & compliance**: Supply owner upload keystore, private HTTPS staging host, and complete Play Data Safety / Tanzania PDPA legal review.

## 2026-12-26 · Smart Laundry beta 4 (local)

Baseline eab0a47 fetched from origin/main, branch feature/smart-laundry. Android implementation f7d5f33, resource copy f469919, and Today navigation fix 43cd08e. Ubuntu, JDK 21.0.13, Android SDK 37, build tools 36.0.0, Gradle 9.6.0. No gateway or hosting changes. No push or hosted CI. GitHub API reported public visibility on denare/vaaleo and the owner selected local delivery only.

| Final check | Outcome and evidence |
| --- | --- |
| `(cd android && ./gradlew -PlaundryQA --max-workers=2 :app:testDebugUnitTest :app:connectedDebugAndroidTest)` | Exit 0, BUILD SUCCESSFUL on commit 43cd08e. 41 JVM and 20 Pixel 7 Android 17 tests (including `LaundryUiTest.firstManualAdditionCanReturnToToday`), zero failures or skips. XML under android/app/build/{test-results/testDebugUnitTest,outputs/androidTest-results/connected/debug}. Isolated application ID protects both existing packages. |
| `(cd backend && ./mvnw test)`, `(cd backend && ./mvnw -B clean verify)`, `python3 qa/gateway_smoke.py` | Exit 0 each, 21/21 and loopback restart smoke. See backend/target/surefire-reports. |
| `(cd cloudflare-gateway && npm run typecheck && npm test && npm audit)`, `docker compose -f infra/compose.yaml config -q` | Exit 0, 10/10, no npm audit findings. |
| `~/vaaleo-qa/trivy fs --offline-scan --skip-db-update --skip-java-db-update --skip-check-update --scanners vuln,secret,misconfig --severity HIGH,CRITICAL --exit-code 1 .` | Exit 0, no high or critical findings in locally scanned targets. Uses cached database and bundled checks. |
| `(cd android && ./gradlew --max-workers=2 :app:lintDebug :app:assembleDebug :app:bundleRelease :app:testDebugUnitTest)` | Exit 0 after copy fixes, 41 JVM tests, 0 failures, lint 0 errors and 3 warnings (lifecycle lint API incompatibility, dynamic locale configuration, Gradle version). See android/app/build/reports/lint-results-debug.txt and reports/tests/testDebugUnitTest. |
| `(cd android && ./gradlew --max-workers=2 -PapiUrl=https://vaaleo-gateway.vaaleo-cloudflare-gateway.workers.dev :app:assembleBeta)` | Exit 0, unchanged live gateway. No deployment. |
| `python3 qa/verify.py` and `python3 qa/check_secrets.py` | Both 0. 219 shared keys with matched list sizes. Zero credential-pattern hits in source, debug APK, release bundle and JAR. |
| `bash qa/sign_beta.sh ~/Downloads/VaaLeo-Beta-4/vaaleo-0.1.0-beta.4.apk` | Exit 0, non-debuggable tz.vaaleo.studio versionCode 5. APK v3, zipalign -c -P 16 4 and unzip -tq passed. Certificate SHA-256 44248fe708412f12dda80626e6384471dc5b1b9ec58d7d3033f5cefeefab35e8 matched downloaded Beta 3 using apksigner verify --print-certs. APK SHA-256 3764f9d24891b5a50a9c02a73f774e81baefbe91b5bce19c4b0fe1736ed94ba0. |
| `adb -d install -r ~/Downloads/VaaLeo-Beta-4/vaaleo-0.1.0-beta.4.apk` then `adb -d shell am start -W -n tz.vaaleo.studio/tz.vaaleo.MainActivity` | Exit 0 on Pixel 7. 4 → 5, original Dec 25 install timestamp retained. Kiswahili Today and navigation loaded. No production data cleared or copied. |

Intermediate checks: initial concurrent baseline lint failed in Kotlin analysis. A compile error using RoomDatabase.use, stale Studio ranking, pinned-item undo collision and ambiguous UI test selector were corrected. One packaging run was interrupted (143), then passed on rerun. A cold emulator launch alongside Gradle exhausted available resources, so emulator checks were separated. Pixel screenshots with synthetic data inspected locally for wardrobe, selection, basket, confirmation, empty state, details, insights, English and Kiswahili settings. No personal screenshots retained in Git.

### Signed APK checks

- Downloaded the previous release with `gh release download v0.1.0-beta.3 -p '*.apk'`. SHA-256 40dce5e4d14c88ed7b92ecd752e88d4852c126b590b83a098fe7d18d86753aa5 matched Beta 3 evidence. Checked the signed Beta 4 archive separately with the same credential patterns and confirmed the expected HTTPS origin in DEX.
- Disposable Android 17/API 37 emulator, synthetic manual Kanzu and Viatu, one confirmed Beta 3 outfit. Installed the downloaded APK with adb install and upgraded with adb install -r. Both installs succeeded. Confirmed English preference, two records, clean review, lifetime count 1, last-worn date and Already worn today after initialization. Photo path preservation tested at Room level. No inspection of personal photos.
- In the signed emulator app, selected Dar es Salaam and Dodoma. Both live requests returned HTTP 200 but had observations older than one hour. Android correctly withheld stale advice. Arusha showed a fresh 17.4 °C, 83% precipitation probability and rain caution in the basket. After airplane mode, Wi-Fi off and a cold restart, no weather hint, two preserved dirty items. Granted notification permission and set Saturday 08:00 using disposable emulator local time. Verified an actual private notification with estimate, snoozed it, confirmed new 09:00 RTC alarm, then restored both items and Today while still offline. Changed only the disposable emulator clock and restored it afterward. Toggled cloud consent off and tested optional analytics on then off offline, without sending usage data.
- Uninstalled only on disposable emulator, reinstalled the signed APK in airplane mode. Verified bilingual onboarding, English selection, empty start and no sample data. Local automation sessions occasionally terminated with 143 during UI driving. Resumed from the visible app state and verified installation and end states directly. Images from synthetic checks are in docs/evidence/laundry.

No hosted Actions, API 29/35 CI matrix, PR, upload, merge, Play or deployment. No human-ear TalkBack pass. No live personal analytics test. No payment, cloud changes, new permissions or production signing. Baseline lint warnings are not a guarantee of full lifecycle lint coverage. The gateway caches for an hour from fetch while Android checks the provider observation time. A cached observation can age out before the gateway refreshes it. Keep the local freshness check.
