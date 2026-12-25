#!/usr/bin/env bash
# Sign the production Google Play App Bundle (tz.vaaleo) using an owner-supplied upload keystore.
# Never commit keystores or password files. Never reuse the internal beta signing key.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."

input="${1:-android/app/build/outputs/bundle/release/app-release.aab}"
output="${2:?Supply a new output signed AAB path}"
keystore="${VAALEO_RELEASE_KEYSTORE:?Set VAALEO_RELEASE_KEYSTORE to the owner upload keystore path}"
alias_name="${VAALEO_RELEASE_KEY_ALIAS:?Set VAALEO_RELEASE_KEY_ALIAS to the upload key alias}"
store_pass_file="${VAALEO_RELEASE_STORE_PASS_FILE:?Set VAALEO_RELEASE_STORE_PASS_FILE to a 0600 password file}"
key_pass_file="${VAALEO_RELEASE_KEY_PASS_FILE:-$store_pass_file}"

test -f "$input"
test ! -e "$output"
test -f "$keystore"
test -f "$store_pass_file"
test -f "$key_pass_file"

cp "$input" "$output"
jarsigner -sigalg SHA256withRSA -digestalg SHA-256 \
  -keystore "$keystore" \
  -storepass:file "$store_pass_file" \
  -keypass:file "$key_pass_file" \
  "$output" "$alias_name"

jarsigner -verify -verbose -certs "$output" >/dev/null
echo "Verified signed Play App Bundle: $output"
sha256sum "$output"
