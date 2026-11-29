#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP required}"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
dense_status=0
moe_status=0
bash "$script_dir/run-device-tests.sh" cn.chronicle.game.ExperimentalModelTest "$RUNNER_TEMP/experimental-model-report" || dense_status=$?
bash "$script_dir/run-device-tests.sh" cn.chronicle.game.ExperimentalMoeTest "$RUNNER_TEMP/experimental-moe-report" || moe_status=$?
printf 'dense_status=%s\nmoe_status=%s\n' "$dense_status" "$moe_status" | tee "$RUNNER_TEMP/model-gate.txt"
if (( moe_status != 0 )); then
  log="$RUNNER_TEMP/experimental-moe-report/model-output.log"
  if [[ -f "$log" ]]; then grep -F 'ChronicleModelLoader' "$log" | tail -n 40 || true; fi
fi
(( dense_status == 0 && moe_status == 0 ))
