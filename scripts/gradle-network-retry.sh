#!/usr/bin/env bash
# Retry only explicitly observed repository rate limiting; never turn compiler/test failures into passes.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
  set +e
  ./gradlew "$@" --console=plain 2>&1 | tee "$log"
  codes=("${PIPESTATUS[@]}")
  set -e
  status="${codes[0]}"
  (( codes[1] == 0 )) || exit "${codes[1]}"
  if (( status == 0 )); then exit 0; fi
  if (( attempt == 3 )); then exit "$status"; fi
  if ! grep -Eqi 'Received status code 429|HTTP (status code |error )?429|429 Too Many Requests' "$log"; then exit "$status"; fi
  if grep -Eq '^e: |[0-9]+ tests? completed, [1-9][0-9]* failed|There were failing tests|Compilation error|Lint found [1-9][0-9]* error' "$log"; then exit "$status"; fi
  delay=$((attempt * 45))
  echo "Confirmed repository rate limit; retry $((attempt+1))/3 after ${delay}s"
  sleep "$delay"
done
