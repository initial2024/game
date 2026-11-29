#!/usr/bin/env bash
set -euo pipefail
classes="$1"
report_dir="$2"
mkdir -p "$report_dir"
adb shell getprop ro.build.version.release > "$report_dir/device.txt"
adb shell getprop ro.build.fingerprint >> "$report_dir/device.txt"
adb shell dumpsys webviewupdate > "$report_dir/webview-provider.txt" || true
# Capture an isolated crash log for each instrumentation invocation.
adb shell am force-stop cn.chronicle.shanhe
adb logcat -b crash -c || true
adb shell wm size >> "$report_dir/device.txt"
adb shell wm density >> "$report_dir/device.txt"
adb shell cat /proc/meminfo >> "$report_dir/device.txt"
if [[ "${CI:-}" == "true" && "${CHRONICLE_ONLINE_TEST:-}" == "true" ]]; then
  adb shell svc wifi enable
  adb shell svc data enable
  # Restore the guest network after an earlier offline test group.
  sleep 2
elif [[ "${CI:-}" == "true" ]]; then
  adb shell svc wifi disable
  adb shell svc data disable
  echo "Guest network switches after disabling:" >> "$report_dir/device.txt"
  adb shell settings get global wifi_on >> "$report_dir/device.txt"
  adb shell settings get global mobile_data >> "$report_dir/device.txt"
fi
set +e
model_variant="${CHRONICLE_RELEASE_MODEL:-baseline}"
case "$model_variant" in baseline|dense|moe) ;; *) echo "Unknown model variant"; exit 2;; esac
adb shell am instrument -w -e ci_emulator true -e chronicle_release_model "$model_variant" -e class "$classes" cn.chronicle.shanhe.test/androidx.test.runner.AndroidJUnitRunner | tee "$report_dir/instrumentation.txt"
runner_status=${PIPESTATUS[0]}
set -e
if [[ "$classes" == *CharacterFeatureTest* || "$classes" == *GlobalCampaignDeviceTest* || "$classes" == *ScreenTest* || "$classes" == *MapIntegrationTest* || "$classes" == *MapRestartTest* || "$classes" == *ReleaseSmokeTest* || "$classes" == *ReleaseRestoreTest* ]]; then
  adb pull /sdcard/Pictures/ChronicleCI "$report_dir/screenshots" || true
fi
if [[ "$classes" == *GlobalCampaignDeviceTest* ]]; then
  adb pull /sdcard/Android/data/cn.chronicle.shanhe/files/ui-verification "$report_dir/ui-verification" || true
fi
if [[ "$classes" == *ReleaseSmokeTest* ]]; then
  adb pull /sdcard/Android/data/cn.chronicle.shanhe/files/release-failure.xml "$report_dir/release-failure.xml" || true
  if [[ -s "$report_dir/release-failure.xml" ]]; then
    python3 - "$report_dir/release-failure.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    if node.get("resource-id") == "android:id/alertTitle":
        print("RELEASE_VISIBLE_SYSTEM_DIALOG=" + node.get("text", "")[:200])
PY
  fi
fi
adb logcat -d -b crash > "$report_dir/crash.log" || true
adb logcat -d -s AndroidRuntime:E libc:F DEBUG:F > "$report_dir/runtime-errors.log" || true
adb logcat -d -s System.out:I ChronicleMap:V ChronicleOrder:V ChronicleUiDiagnostic:V ChronicleInference:I ChronicleModelLoader:E ChronicleModelTransfer:I chromium:E > "$report_dir/model-output.log" || true
if [[ "$runner_status" -ne 0 ]] || ! grep -Eq '^OK \([1-9][0-9]* tests?\)' "$report_dir/instrumentation.txt"; then
  echo 'Instrumentation did not report a successful test run.'
  exit 1
fi

if [[ "$classes" == *RealModelTest* ]]; then
  grep -q 'REAL_MODEL ' "$report_dir/model-output.log"
  grep -q 'REAL_APP_CHARACTER_CHAT' "$report_dir/model-output.log"
  grep -q 'REAL_APP_LOCAL_OFFICER_CHAT' "$report_dir/model-output.log"
  grep -q 'REAL_CHARACTER_CHAT' "$report_dir/model-output.log"
  grep -q 'REAL_INTENT_STRUCTURED_VALID=true' "$report_dir/model-output.log"
fi

if [[ "$classes" == *OnlineModelTransferTest* ]]; then
  grep -F "REAL_ONLINE_MODEL_INSTALL=true variant=$model_variant" "$report_dir/model-output.log"
  grep -F "Verified HTTP resume offset=" "$report_dir/model-output.log"
fi

if [[ "$classes" == *GlobalCampaignDeviceTest* ]]; then
  test -s "$report_dir/ui-verification/global-atlas-redesign.png" || { echo 'Required atlas screenshot is missing'; exit 1; }
fi
