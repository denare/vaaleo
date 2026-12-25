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
