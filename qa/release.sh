#!/usr/bin/env bash
# From any checkout. Requires JDK 21, Android SDK, Docker Compose, Python and Trivy.
set -euo pipefail
cd "$(dirname "$0")/.."
maven=()
gradle=()
if [[ ${OFFLINE:-0} == 1 ]]; then maven+=(-o); gradle+=(--offline); fi
(cd backend && ./mvnw -B "${maven[@]}" clean verify)
python3 qa/gateway_smoke.py
docker compose -f infra/compose.yaml config -q
(cd android && ./gradlew "${gradle[@]}" -PstudioQA --max-workers=2 :app:assembleDebug \
 :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleBeta \
 :app:assembleRelease :app:bundleRelease)
python3 qa/verify.py
python3 qa/check_secrets.py
if [[ -n ${QA_SERIAL:-} ]]; then
  # Use only a clean studio installation on an explicitly selected disposable target.
  adb -s "$QA_SERIAL" install -r android/app/build/outputs/apk/debug/app-debug.apk
  adb -s "$QA_SERIAL" install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb -s "$QA_SERIAL" shell am instrument -w tz.vaaleo.studio.test/androidx.test.runner.AndroidJUnitRunner \
    | tee android/app/build/instrumentation.txt
  grep -Eq '^OK \([1-9][0-9]* tests\)' android/app/build/instrumentation.txt
else
  echo "Device checks NOT RUN. Set QA_SERIAL to a disposable test target." >&2
fi
trivy fs --timeout 30m --scanners vuln,secret,misconfig --severity HIGH,CRITICAL --exit-code 1 .
