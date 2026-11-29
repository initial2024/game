#!/usr/bin/env bash
# One pinned source preparation path shared by every candidate build.
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP required}"
git init "$RUNNER_TEMP/chronicle-llama"
git -C "$RUNNER_TEMP/chronicle-llama" fetch --depth=1 https://github.com/ggml-org/llama.cpp.git bc098c3cf0aac93e57e9bda9d95e2456acf88894
git -C "$RUNNER_TEMP/chronicle-llama" checkout --detach FETCH_HEAD
test "$(git -C "$RUNNER_TEMP/chronicle-llama" rev-parse HEAD)" = bc098c3cf0aac93e57e9bda9d95e2456acf88894
grep -q LLM_ARCH_QWEN3MOE "$RUNNER_TEMP/chronicle-llama/src/llama-arch.cpp"
python3 scripts/test_patch_qwen3moe_tied_output.py
python3 scripts/patch_qwen3moe_tied_output.py "$RUNNER_TEMP/chronicle-llama"
git -C "$RUNNER_TEMP/chronicle-llama" diff --check
git -C "$RUNNER_TEMP/chronicle-llama" diff -- src/llama-model.cpp
