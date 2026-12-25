#!/usr/bin/env bash
# Sign only the isolated offline beta. Never generate or replace a signing identity.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/36.0.0"
keys="${VAALEO_BETA_KEYS:-$HOME/.local/share/vaaleo-beta}"
input=android/app/build/outputs/apk/beta/app-beta-unsigned.apk
output="${1:?Supply a new output APK path}"
test ! -e "$output"
manifest=$("$tools/aapt" dump badging "$input")
grep -Eq "^package: name='tz\.vaaleo\.studio'.*versionName='0\.1\.0-beta\.[0-9]+'" <<<"$manifest"
if grep -Eq 'application-debuggable|READ_CALENDAR|android.permission.CAMERA' <<<"$manifest"; then
  echo 'Unexpected beta manifest' >&2
  exit 1
fi
"$tools/apksigner" sign --ks "$keys/beta.p12" --ks-key-alias vaaleo-internal-beta \
  --ks-pass "file:$keys/password" --v4-signing-enabled false --out "$output" "$input"
"$tools/apksigner" verify --verbose --print-certs "$output"
"$tools/zipalign" -c -P 16 4 "$output"
sha256sum "$output"
