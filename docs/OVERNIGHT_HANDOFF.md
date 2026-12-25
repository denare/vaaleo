# VaaLeo — Overnight Production Engineering & Beta Release Handoff

- **Date**: 2026-12-25 (EAT)
- **Branch**: `release/production-readiness` (worktree `/home/raphael/.t3/projects/vaaleo-release`)
- **Release Tag**: `v0.1.0-beta.1`
- **Private Pre-Release**: https://github.com/raphaelJ189/vaaleo/releases/tag/v0.1.0-beta.1
- **Direct Beta APK Download**: https://github.com/raphaelJ189/vaaleo/releases/download/v0.1.0-beta.1/vaaleo-0.1.0-beta.1-offline.apk

---

## 1. Executive Summary

- **What was completed overnight**:
  - Integrated Design V2 (`1ad8ec2`, which already contains all `main` technical hardening commits through `3bf85a7`) onto an isolated `release/production-readiness` branch without modifying the main or Design V2 worktrees or touching the owner's `tz.vaaleo` installation.
  - Fixed concrete security, data-integrity, and UX defects across both Android and backend: stripped installation credentials from local JSON export, deduplicated wear-learning preference signals, hardened photo/assistant interactions, hid clipped track captions, made backend quota storage fail closed on persistence faults, bounded upstream provider response bodies/latency, and patched Spring Boot `3.5.16` / Tomcat `10.1.63` / Jackson `2.22.4` (eliminating 27 of 33 HIGH/CRITICAL Trivy CVEs).
  - Built, signed, and verified an installable, non-debuggable, offline-only internal beta APK (`vaaleo-0.1.0-beta.1-offline.apk`, package `tz.vaaleo.studio`, `versionCode 2`, `versionName 0.1.0-beta.1`) using a dedicated internal beta signing key (`CN=VaaLeo Internal Beta`), plus an unsigned production AAB (`vaaleo-0.1.0-release-unsigned.aab`, package `tz.vaaleo`).
  - Verified the actual signed beta APK on the physical Pixel 7 (`27141FDH2003RS`, Android 17 / API 37): fresh install, cold start (`698 ms`), onboarding, manual garment creation, Today outfit studio with honest offline explanations, Wardrobe, Shop Check, Ask VaaLeo, Me, cold restart (`299 ms`) with full Room persistence, and zero crashes.
  - Published the private GitHub pre-release `v0.1.0-beta.1` on `raphaelJ189/vaaleo` (repository verified private) with the signed beta APK, unsigned production AAB, `SHA256SUMS.txt`, and non-developer installation instructions for colleagues.
  - Prepared Play Store / colleague distribution materials (`docs/PLAY_STORE_LISTING.md`), updated `docs/RELEASE_EVIDENCE.md` and `docs/HANDOFF.md`, added local full-pipeline scripts (`qa/release.sh`, `qa/gateway_smoke.py`, `qa/sign_beta.sh`), updated `.github/workflows/checks.yml`, and created a full local Git backup bundle (`~/vaaleo-qa/vaaleo-backup-before-transfer.bundle`) ahead of future ownership transfer to `denare/vaaleo`.
- **Is the application working?**: **Yes.** All core offline wardrobe, outfit studio, shopping check, bilingual (EN/SW) assistant, privacy controls, and persistence journeys are verified working on the physical Pixel 7 with zero crashes.
- **Is it ready for production?**: **No — ready for closed internal testing only.** Public production release still requires owner-controlled Google Play upload signing, Spring Boot 4.0 backend upgrade before public hosting, live HTTPS gateway deployment & paid AI provider terms, physical Android 10 hardware & human-ear TalkBack checks, PDPA/Play legal review, and real closed-pilot feedback.
- **What remains blocked**: Remote GitHub Actions (`startup_failure` at account/billing level), GitHub ownership transfer to `denare/vaaleo` (requires owner approval), production upload keystore, physical Android 10 hardware, human-ear TalkBack walkthrough, and live paid provider/hosting authorization.

---

## 2. Implementation Summary

### Android App (`android/`)
- **Privacy & Export Hardening (`d296133`)**: Removed installation credentials from local JSON settings export and added `PrivacyTest` instrumentation coverage.
- **Recommendation & Wear Learning (`d296133`)**: Deduplicated repeated wear events so logging the same wear does not double-count learned preference signals.
- **Photo, Assistant & UI Polish (`d296133`, `1cc9351`)**: Hardened photo EXIF/decoding and assistant interaction synchronization; hid clipped captions on inactive studio tracks (`Tracks.kt`).
- **Release & Beta Packaging (`1cc9351`)**: Bumped `versionCode` to `2` and `versionName` to `0.1.0`; added non-debuggable offline `beta` build type (`tz.vaaleo.studio`, `0.1.0-beta.1`, `BuildConfig.API = ""`, `CALENDAR = false`).

### Backend Gateway (`backend/`)
- **Fail-Closed Quota & Bounded Upstream Calls (`1937e1e`)**: Rejected quota grants when durable counter persistence fails, rejected unreadable quota state at startup, and bounded upstream provider response bodies and latency (expanding `GatewayTest` to 21 tests).
- **Security Dependency Patch (`5b9a6a1`)**: Updated `backend/pom.xml` to Spring Boot `3.5.16`, Tomcat `10.1.63`, and Jackson `2.22.4` — eliminating all 15 Tomcat CVEs, all 8 Jackson CVEs, and 4 Spring CVEs (33 → 6 remaining).

### CI, Verification & Distribution Tooling (`qa/`, `.github/`, `docs/`)
- Added `qa/sign_beta.sh` (manifest/permission assertions, RSA-3072 v3 signing, `apksigner verify`, 16 KB `zipalign` check, SHA-256).
- Added `qa/gateway_smoke.py` (loopback `/health`, disabled-provider `503`, redacted errors, persistent quota across restart, graceful shutdown).
- Added `qa/release.sh` (local end-to-end verification pipeline equivalent to CI).
- Updated `.github/workflows/checks.yml` (gateway smoke test, `assembleBeta` + `assembleRelease`, API 29 & 35 emulator matrix, artifact uploads).
- Added `docs/PLAY_STORE_LISTING.md` (store copy, permission explanations, Play Data Safety worksheet, non-developer colleague install guide, known limitations) and updated `docs/RELEASE_EVIDENCE.md` and `docs/HANDOFF.md`.

---

## 3. Final Verification

| Check Performed | Result | Evidence Location | Tested Revision | Remaining Limitations |
|---|---|---|---|---|
| Backend Maven build & unit tests (`./mvnw -B clean verify`) | **21/21 passed** (exit 0) | `~/vaaleo-qa/logs/backend-final.log`, `backend/target/surefire-reports/` | `5b9a6a1` | Live paid Gemini/OpenAI/Open-Meteo calls not executed without authorization |
| Packaged gateway loopback smoke test (`python3 qa/gateway_smoke.py`) | **Passed** (exit 0) | `~/vaaleo-qa/logs/smoke` | `5b9a6a1` | Loopback disabled-provider mode only |
| Docker Compose validation (`docker compose -f infra/compose.yaml config -q`) | **Passed** (exit 0) | `docs/RELEASE_EVIDENCE.md` | `1cc9351` | No public host deployment |
| Android JVM unit & evaluation tests (`:app:testDebugUnitTest`) | **34/34 passed** (exit 0) | `android/app/build/test-results/testDebugUnitTest/` | `1cc9351` | JVM synthetic datasets |
| Android Lint (`:app:lintDebug`) | **0 errors, 2 warnings** (exit 0) | `android/app/build/reports/lint-results-debug.txt` | `1cc9351` | 2 informational warnings (`lifecycle-runtime` lint jar API, `AppBundleLocaleChanges`) |
| Android build (`assembleDebug`, `assembleBeta`, `assembleRelease`, `bundleRelease`) | **Passed** (exit 0) | `~/vaaleo-qa/logs/gradle-final.log` | `1cc9351` | Production AAB unsigned (owner keystore required) |
| Pixel 7 instrumentation (`JourneyTest`, `PrivacyTest`, `StudioJourneyTest`) | **14/14 passed** in `36.912s` | `~/vaaleo-qa/logs/pixel-fix` | `d296133` | Pixel 7 (API 37) only; physical API 29 hardware unavailable |
| Pixel 7 in-place upgrade (`0.1` → `release/production-readiness`) | **Passed** (exit 0) | `~/vaaleo-qa/logs/upgrade` | `d296133` | Tested in isolated `tz.vaaleo.studio` profile |
| Signed beta APK verification (`./qa/sign_beta.sh`) | **Passed** (exit 0) | `~/vaaleo-qa/release-v0.1.0-beta.1/SHA256SUMS.txt` | `1cc9351` | Internal beta key (`CN=VaaLeo Internal Beta`), not Play upload key |
| Signed beta APK fresh install, UI walkthrough & cold restart on Pixel 7 | **Passed** (`0` crashes; cold start `698 ms`, restart `299 ms`) | `~/vaaleo-qa/release-v0.1.0-beta.1/screenshots/` (7 PNGs) | `1cc9351` | Offline-only beta; human-ear TalkBack & physical camera capture remain manual |
| String parity & archive check (`python3 qa/verify.py`) | **Passed** (187 paired EN/SW strings) | `docs/RELEASE_EVIDENCE.md` | `5b9a6a1` | — |
| Credential scan (`python3 qa/check_secrets.py`) | **0 hits** (exit 0) | `docs/RELEASE_EVIDENCE.md` | `5b9a6a1` | — |
| Trivy FS scan (`vuln,secret,misconfig`, `HIGH,CRITICAL`) | **0 secrets, 0 misconfigs, 6 EOL Spring 6.2 CVEs** | `~/vaaleo-qa/trivy-final.json` | `5b9a6a1` | Remaining 6 CVEs require major Spring Boot `4.0` / Spring `7.0.9` upgrade before public backend hosting |
| Remote GitHub Actions CI | **Blocked (`startup_failure`)** | `gh run list` (all runs fail in `0s–2s` including Dependabot) | `811f574` | Account/billing-level Actions runner restriction on `raphaelJ189/vaaleo` |

---

## 4. Release Artifacts & Hashes

### Private GitHub Pre-Release (`v0.1.0-beta.1`)
- **Release page**: https://github.com/raphaelJ189/vaaleo/releases/tag/v0.1.0-beta.1
- **Installable Signed Beta APK**: https://github.com/raphaelJ189/vaaleo/releases/download/v0.1.0-beta.1/vaaleo-0.1.0-beta.1-offline.apk
- **Unsigned Production AAB**: https://github.com/raphaelJ189/vaaleo/releases/download/v0.1.0-beta.1/vaaleo-0.1.0-release-unsigned.aab
- **Checksums**: https://github.com/raphaelJ189/vaaleo/releases/download/v0.1.0-beta.1/SHA256SUMS.txt

### Verified Local Paths & SHA-256 Hashes
| Artifact | Local Path | SHA-256 |
|---|---|---|
| Signed Beta APK (`tz.vaaleo.studio`, `0.1.0-beta.1`) | `/home/raphael/vaaleo-qa/release-v0.1.0-beta.1/vaaleo-0.1.0-beta.1-offline.apk` | `66c23388f8682d0f5e36771814920bcba1395f242af383f871aa427c838224ec` |
| Unsigned Production AAB (`tz.vaaleo`, `0.1.0`) | `/home/raphael/vaaleo-qa/release-v0.1.0-beta.1/vaaleo-0.1.0-release-unsigned.aab` | `f465d53e776638abdabd022a4f382247d55c5741e5509422d59d8f42a5e272a3` |
| Debug QA APK (`tz.vaaleo.studio`) | `/home/raphael/.t3/projects/vaaleo-release/android/app/build/outputs/apk/debug/app-debug.apk` | `8db661f6d1b1d8cc0a72aa617291ce0433533d65559a800ca3d7579f9dc4200c` |
| Backend Gateway JAR (`0.1`) | `/home/raphael/.t3/projects/vaaleo-release/backend/target/gateway-0.1.jar` | `243eab22d278b720def42983a83083d5ca073caddcbc90cbf7786dab35bd0519` |
| Local Git Backup Bundle (pre-transfer) | `/home/raphael/vaaleo-qa/vaaleo-backup-before-transfer.bundle` | `e603d6db5e873ce4b8177f59233e081fc64af70aceabdf762a12aa8d4d536944` |
| Beta Screenshots (7 real Pixel 7 PNGs) | `/home/raphael/vaaleo-qa/release-v0.1.0-beta.1/screenshots/` (`01-onboarding.png` … `07-ask-vaaleo.png`) | Verified on Pixel 7 |
| Test, Security & Build Logs | `/home/raphael/vaaleo-qa/logs/` (`gradle-final.log`, `backend-final.log`, `pixel-fix`, `upgrade`, `smoke`) & `/home/raphael/vaaleo-qa/trivy-final.json` | — |

### Beta Signing Implication
- Signed with a dedicated internal beta keystore at `~/.local/share/vaaleo-beta/beta.p12` (alias `vaaleo-internal-beta`, cert SHA-256 `44248fe708412f12dda80626e6384471dc5b1b9ec58d7d3033f5cefeefab35e8`, never committed to Git).
- Because the package ID is `tz.vaaleo.studio` and the key is separate from Google Play's future production upload key (`tz.vaaleo`), beta installs can coexist alongside a future Play Store production app and will **not** auto-upgrade into the production app (testers can export their local JSON backup in `Me → Privacy and data` before migrating).

---

## 5. Git Status & Repository Migration

- **Current branch**: `release/production-readiness` (pushed to `origin`)
- **Base revision**: `1ad8ec2` (`design/v2`, containing `main` through `3bf85a7`)
- **Remote repository**: `raphaelJ189/vaaleo` (`private: true`)
- **Commits created on `release/production-readiness`**:
  - `1937e1e` — Fail closed on quota storage faults and bound provider response bodies and latency
  - `d296133` — Protect installation credentials, deduplicate wear learning and harden photo and assistant interactions
  - `1cc9351` — Build an offline non-debuggable 0.1.0-beta.1 APK with separate signing and hide clipped track captions
  - `5b9a6a1` — Patch backend security dependencies, add gateway smoke test and release CI scripts
  - `811f574` — Document v0.1.0-beta.1 verification evidence, Play listing and colleague install guide
  - *(plus this handoff commit)*
- **Tag**: `v0.1.0-beta.1` pushed to `origin`
- **Repository migration status (`raphaelJ189/vaaleo` → `denare/vaaleo`)**: **Ready for owner action (not initiated without approval).**
  - Verified `denare` exists on GitHub and already has `write` collaborator access on `raphaelJ189/vaaleo`; `denare/vaaleo` does not exist (`404`), so GitHub's native transfer will preserve full commit history, branches, tags, and releases.
  - Full local backup bundle saved at `/home/raphael/vaaleo-qa/vaaleo-backup-before-transfer.bundle`.

---

## 6. Owner Actions Required

1. **Share the beta with colleagues**:
   - Ensure invited colleagues have access to the private repo `raphaelJ189/vaaleo` (or download `vaaleo-0.1.0-beta.1-offline.apk` from https://github.com/raphaelJ189/vaaleo/releases/tag/v0.1.0-beta.1 and share it directly).
   - Send them the 5-step install guide in `docs/PLAY_STORE_LISTING.md` §4 and the anonymous pilot questionnaire in `docs/PILOT_GUIDE.md`.
2. **Transfer repository ownership to `denare/vaaleo`** (when ready):
   - In GitHub web UI: open `https://github.com/raphaelJ189/vaaleo/settings` → **Danger Zone → Transfer** → enter `denare` → confirm (keep repository **Private**).
   - Have `denare` accept the transfer email/notification.
   - Update local remotes in all worktrees: `git remote set-url origin https://github.com/denare/vaaleo.git`.
3. **Resolve GitHub Actions `startup_failure`**:
   - Check GitHub Billing / Actions spending limits on `raphaelJ189` (or re-verify Actions on `denare/vaaleo` after transfer). Until then, run `./qa/release.sh` locally.
4. **Before Google Play Production Release**:
   - Generate/supply the permanent Google Play upload keystore (never commit it) and sign `vaaleo-0.1.0-release-unsigned.aab` (`tz.vaaleo`) with `jarsigner` / Play App Signing.
   - Complete manual physical Android 10 (API 29) test, human-ear TalkBack audio walkthrough, physical camera capture/cancel check, and 7–14 day closed pilot (`docs/PILOT_GUIDE.md`).
   - Complete Tanzania PDPA 2022 legal review & Play Data Safety submission (`docs/PRIVACY_COMPLIANCE.md`, `docs/PLAY_STORE_LISTING.md`).
5. **Before Enabling Online Features / Public Backend Hosting**:
   - Upgrade `backend/pom.xml` from Spring Boot `3.5.16` to Spring Boot `4.0.x` (Spring Framework `7.0.9+`, migrating Jackson 2 → 3 imports) to clear the remaining 6 EOL Spring 6.2 CVEs.
   - Upgrade Gemini to Paid Tier (or funded OpenAI) and verify Open-Meteo commercial terms, then deploy `infra/compose.yaml` behind private HTTPS (`docs/OPERATIONS.md`).
   - To start the local backend for development/testing right now:
     ```bash
     cd /home/raphael/.t3/projects/vaaleo-release
     java -jar backend/target/gateway-0.1.jar --server.address=127.0.0.1 --server.port=18647
     ```

---

## 7. Release Verdict

**`READY FOR CLOSED TESTING`**
