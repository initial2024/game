#!/usr/bin/env bash
# Dedicated, empty ARM64 device only. Never replace or clear existing packages.
set -euo pipefail
umask 077
[[ $# == 5 ]] || { echo 'Usage: test-arm64-private.sh PAIR_DIR EXPECTED_SOURCE_SHA MODEL_FILE baseline|dense|moe NEW_REPORT_DIR' >&2; exit 2; }
: "${ANDROID_SERIAL:?Explicit device selection required}"
[[ "${CHRONICLE_DEDICATED_DEVICE:-}" == yes ]] || { echo 'Explicit dedicated-device authorization required.' >&2; exit 2; }
pair=$(cd "$1" && pwd); expected="$2"; model="$3"; variant="$4"; report="$5"
scripts=$(cd "$(dirname "$0")" && pwd)
[[ "$expected" =~ ^[a-f0-9]{40}$ ]]
case "$variant" in
  baseline) size=491400032; sha=74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db ;;
  dense) size=1282439264; sha=d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5 ;;
  moe) size=717028512; sha=07cab5a4beb9a62c5c3c917c633a70748c6bb703075bcff06b92c673f7643bfd ;;
  *) exit 2 ;;
esac
# The expected SHA must be independently obtained from the trusted successful CI run.
python3 - "$pair" "$expected" <<'PY'
import hashlib, pathlib, re, sys
root = pathlib.Path(sys.argv[1])
names = {"game.apk", "test.apk", "source-sha.txt", "engine-sha.txt"}
seen = set()
for line in (root/"SHA256SUMS").read_text().splitlines():
    m = re.fullmatch(r"([a-f0-9]{64})  (game\.apk|test\.apk|source-sha\.txt|engine-sha\.txt)", line)
    if not m or m[2] in seen:
        raise SystemExit("Invalid pair manifest")
    seen.add(m[2])
    with (root/m[2]).open("rb") as f:
        if hashlib.file_digest(f, "sha256").hexdigest() != m[1]:
            raise SystemExit("Pair hash mismatch")
if seen != names or (root/"source-sha.txt").read_text().strip() != sys.argv[2]:
    raise SystemExit("Wrong source or incomplete pair")
if (root/"engine-sha.txt").read_text().strip() != "bc098c3cf0aac93e57e9bda9d95e2456acf88894":
    raise SystemExit("Wrong engine revision")
PY
python3 "$scripts/audit-arm64-apk.py" "$pair/game.apk"
[[ "$(wc -c < "$model")" == "$size" ]]
[[ "$(sha256sum "$model" | awk '{print $1}')" == "$sha" ]]
readiness=$(bash "$scripts/check-arm64-readiness.sh" "$variant")
printf '%s\n' "$readiness"
# Restrict to an empty owner-only device, including uninstalled packages known to it.
users=$(adb shell pm list users | tr -d '\r')
[[ "$(grep -c 'UserInfo{' <<< "$users")" == 1 && "$(adb shell am get-current-user | tr -d '\r')" == 0 ]]
packages=$(adb shell pm list packages -u --user 0 cn.chronicle.shanhe | tr -d '\r')
if grep -Eq '^package:cn\.chronicle\.shanhe(\.test)?$' <<< "$packages"; then
  echo 'BLOCKED_EXISTING_GAME_OR_TEST_PACKAGE' >&2; exit 2
fi
# Reject unexpected package IDs or mismatched signing identities before installation.
: "${ANDROID_HOME:?Set ANDROID_HOME to SDK}"
tools="$ANDROID_HOME/build-tools/35.0.0"
game_package=$("$tools/aapt" dump badging "$pair/game.apk" | sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)' versionName='\([^']*\)'.*/\1 \2 \3/p")
test_package=$("$tools/aapt" dump badging "$pair/test.apk" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
[[ "$game_package" == 'cn.chronicle.shanhe 16 0.8.3' && "$test_package" == cn.chronicle.shanhe.test ]]
cert(){ "$tools/apksigner" verify --print-certs "$1" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p'; }
game_cert=$(cert "$pair/game.apk"); test_cert=$(cert "$pair/test.apk")
[[ "$game_cert" =~ ^[a-f0-9]{64}$ && "$game_cert" == "$test_cert" ]]
mkdir "$report"
printf '%s\n' "$readiness" > "$report/readiness.txt"
cp "$pair/SHA256SUMS" "$pair/source-sha.txt" "$pair/engine-sha.txt" "$report/"
printf '%s\n' "$game_cert" > "$report/test-signing-cert.txt"
# Installation is explicit; no -r, pm clear, uninstall, network or display setting changes.
adb install "$pair/game.apk"
adb install -t "$pair/test.apk"
adb shell mkdir -p /sdcard/Android/data/cn.chronicle.shanhe/files
adb push "$model" /sdcard/Android/data/cn.chronicle.shanhe/files/qwen.gguf
[[ "$(adb shell sha256sum /sdcard/Android/data/cn.chronicle.shanhe/files/qwen.gguf | awk '{print $1}' | tr -d '\r')" == "$sha" ]]
nonce=$(python3 -c 'import secrets; print(secrets.token_hex(16))')
instrument(){
  local class="$1" out="$2" marker="$3"
  adb shell am instrument -w -e chronicle_release_model "$variant" -e chronicle_evidence_nonce "$nonce" -e class "cn.chronicle.game.$class" cn.chronicle.shanhe.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee "$out"
  grep -qx 'OK (1 test)' "$out"
  grep -Fx "INSTRUMENTATION_STATUS: chronicle_evidence=$nonce $marker" "$out"
}
instrument ReleaseSmokeTest "$report/inference.txt" "REAL_MODEL_CHAT model=$variant sha=$sha"
adb shell am force-stop cn.chronicle.shanhe
instrument ReleaseRestoreTest "$report/restart.txt" "MAP_RESTART_PASS"
printf '%s\n' "ARM64_PRIVATE_CANDIDATE_PASS=true variant=$variant source=$expected model_sha=$sha nonce=$nonce" | tee "$report/result.txt"
echo 'Candidate test only; no final signing or publication authorization. Test packages remain on the dedicated device.'
