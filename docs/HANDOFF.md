# VaaLeo handoff

## 2026-12-25 · Production Readiness & Shareable Beta (`v0.1.0-beta.1`)

- **Branch / Worktree**: `release/production-readiness` in `/home/raphael/.t3/projects/vaaleo-release` (branched from `design/v2` at `1ad8ec2`, which already includes all `main` commits through `3bf85a7`). Original worktrees (`/home/raphael/.t3/projects/vaaleo` and `/home/raphael/.t3/projects/vaaleo-design-v2`) untouched.
- **Completed scope**:
  - Backend hardening: fail-closed quota storage persistence, bounded upstream response bodies/latency, loopback smoke test (`qa/gateway_smoke.py`), and Spring Boot `3.5.16` / Tomcat `10.1.63` / Jackson `2.22.4` security updates (eliminating 27 of 33 HIGH/CRITICAL Trivy CVEs; 0 secrets, 0 misconfigs).
  - Android hardening: stripped installation credentials from local JSON export, deduplicated wear-learning signals, hardened photo/assistant interactions, hid clipped track captions, bumped version to `0.1.0` (`versionCode 2`), and added non-debuggable offline `beta` build type (`tz.vaaleo.studio`, `0.1.0-beta.1`).
  - Release tooling & docs: `qa/sign_beta.sh`, `qa/release.sh`, updated `.github/workflows/checks.yml`, `docs/PLAY_STORE_LISTING.md`, updated `docs/RELEASE_EVIDENCE.md`, and `docs/OVERNIGHT_HANDOFF.md`.
  - Signed & verified `vaaleo-0.1.0-beta.1-offline.apk` on physical Pixel 7 (`27141FDH2003RS`, Android 17 / API 37): fresh install, onboarding, manual garment entry, outfit studio, Wardrobe, Shop Check, Ask VaaLeo, Me, cold restart persistence, 0 crashes.
  - Local Git history backup bundle created at `~/vaaleo-qa/vaaleo-backup-before-transfer.bundle` before any future GitHub transfer to `denare/vaaleo`.
- **Verification**: Backend `21/21` + loopback smoke passed; Android JVM `34/34`, lint `0 errors / 2 warnings`, Pixel 7 instrumentation `14/14` + in-place upgrade + signed beta fresh-install walkthrough passed; `qa/verify.py` (187 paired EN/SW strings) & `qa/check_secrets.py` (0 hits) passed. See [docs/RELEASE_EVIDENCE.md](RELEASE_EVIDENCE.md) and [docs/OVERNIGHT_HANDOFF.md](OVERNIGHT_HANDOFF.md).
- **Remaining owner-only gates**:
  1. Complete Google Play upload signing (`tz.vaaleo` production AAB) with owner keystore before Play release.
  2. Upgrade backend to Spring Boot `4.0` / Spring Framework `7.0.9` to clear the remaining 6 EOL Spring 6.2 CVEs before any public HTTPS deployment.
  3. Approve & execute GitHub ownership transfer (`raphaelJ189/vaaleo` → `denare/vaaleo`) and resolve GitHub Actions account/billing `startup_failure`.
  4. Conduct real-participant closed pilot, human-ear TalkBack audio pass, physical Android 10 (API 29) hardware check, and PDPA/Play legal review before public launch.
