#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP required}"
[[ "${CI:-}" == true ]] || { echo 'Requires disposable CI emulator'; exit 2; }
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || { echo 'Refusing to clear a physical device'; exit 2; }
[[ "$(adb shell getprop ro.product.cpu.abi | tr -d '\r')" == x86_64 ]] || { echo 'Requires x86_64 CI emulator'; exit 2; }
variant="${1:?Required model variant: baseline, dense or moe}"
case "$variant" in baseline|dense|moe) ;; *) echo 'Unknown model variant'; exit 2;; esac
adb shell pm clear cn.chronicle.shanhe | tr -d '\r' | grep -qx Success
# Clear only the disposable emulator's main log so earlier instrumentation cannot satisfy this gate.
adb logcat -b main -c
report="$RUNNER_TEMP/online-transfer-$variant"
status=0
CHRONICLE_ONLINE_TEST=true CHRONICLE_RELEASE_MODEL="$variant" bash scripts/run-device-tests.sh cn.chronicle.game.OnlineModelTransferTest "$report" || status=$?
if (( status != 0 )); then
  adb pull /sdcard/Android/data/cn.chronicle.shanhe/files/online-transfer-failure.xml "$report/online-transfer-failure.xml" || true
  exit "$status"
fi
grep -E "REAL_ONLINE_MODEL_INSTALL=true variant=$variant resumed=[1-9][0-9]* bytes=[1-9][0-9]* AUTO_LOAD=true" "$report/model-output.log"
grep -E 'Verified HTTP resume offset=[1-9][0-9]*' "$report/model-output.log"
