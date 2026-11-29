#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP required}"
[[ "${CI:-}" == true ]] || { echo 'Requires disposable CI emulator'; exit 2; }
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || { echo 'Refusing to clear a physical device'; exit 2; }
[[ "$(adb shell getprop ro.product.cpu.abi | tr -d '\r')" == x86_64 ]] || { echo 'Requires x86_64 CI emulator'; exit 2; }
for variant in baseline moe; do
  adb shell pm clear cn.chronicle.shanhe | grep -qx Success
  CHRONICLE_ONLINE_TEST=true CHRONICLE_RELEASE_MODEL="$variant" bash scripts/run-device-tests.sh cn.chronicle.game.OnlineModelTransferTest "$RUNNER_TEMP/online-transfer-$variant"
  grep -F "REAL_ONLINE_MODEL_INSTALL=true variant=$variant" "$RUNNER_TEMP/online-transfer-$variant/model-output.log"
  grep -F "Verified HTTP resume offset=" "$RUNNER_TEMP/online-transfer-$variant/model-output.log"
done
