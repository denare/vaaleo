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
