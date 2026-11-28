#!/usr/bin/env bash
set -euo pipefail
# Source-only research build; no gated weights, no HF credentials.
: "${ANDROID_NDK:?Set Android NDK r28c directory}"
: "${EXECUTORCH_SRC:?Set checked-out ExecuTorch v1.6.0 source directory}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$EXECUTORCH_SRC"
[[ "$(basename "$PWD")" == executorch ]] || { echo "Upstream CMake requires source directory named executorch" >&2; exit 2; }
test "$(git rev-parse HEAD)" = 4776f71b6f0daa5dfc7d758d5836fc1cc0d40154
git diff --exit-code -- examples/models/llama/main.cpp
python "$SCRIPT_DIR/patch-mobilemoe-probe.py" examples/models/llama/main.cpp
git diff --check -- examples/models/llama/main.cpp
grep -q 'Pkg.Revision = 28.2' "$ANDROID_NDK/source.properties"
TORCH_CMAKE=$(python -c 'import torch; print(torch.utils.cmake_prefix_path)')
TORCH_LIB=$(python -c 'import torch,pathlib; print(pathlib.Path(torch.__file__).parent / "lib" / "libtorch.so")')
OUT="$PWD/cmake-out-android"
common=(-DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DCMAKE_EXE_LINKER_FLAGS=-Wl,-z,max-page-size=16384 -DCMAKE_INSTALL_PREFIX="$OUT" -DCMAKE_BUILD_TYPE=Release -DPYTHON_EXECUTABLE="$(command -v python)" -DEXECUTORCH_BUILD_XNNPACK=ON -DEXECUTORCH_BUILD_KERNELS_OPTIMIZED=ON -DEXECUTORCH_BUILD_KERNELS_QUANTIZED=ON -DEXECUTORCH_BUILD_KERNELS_LLM=ON)
cmake "${common[@]}" \
 -DEXECUTORCH_BUILD_EXTENSION_DATA_LOADER=ON -DEXECUTORCH_BUILD_EXTENSION_FLAT_TENSOR=ON \
 -DEXECUTORCH_BUILD_EXTENSION_MODULE=ON -DEXECUTORCH_BUILD_EXTENSION_TENSOR=ON \
 -DEXECUTORCH_BUILD_EXTENSION_NAMED_DATA_MAP=ON -DEXECUTORCH_BUILD_EXTENSION_LLM=ON \
 -DEXECUTORCH_BUILD_EXTENSION_LLM_RUNNER=ON -DEXECUTORCH_ENABLE_LOGGING=1 \
 -DEXECUTORCH_BUILD_CPUINFO=ON -DEXECUTORCH_BUILD_PTHREADPOOL=ON \
 -DEXECUTORCH_BUILD_KERNELS_TORCHAO=ON -DEXECUTORCH_BUILD_KERNELS_LLM_QUANTIZED_MOE_OPTIMIZED=ON \
 -DTorch_DIR="$TORCH_CMAKE/Torch" -DCaffe2_DIR="$TORCH_CMAKE/Caffe2" -DTORCH_LIBRARY="$TORCH_LIB" \
 -B "$OUT" .
cmake --build "$OUT" --parallel "${JOBS:-2}" --target install --config Release
cmake "${common[@]}" -DSUPPORT_REGEX_LOOKAHEAD=ON -B "$OUT/examples/models/llama" examples/models/llama
cmake --build "$OUT/examples/models/llama" --parallel "${JOBS:-2}" --config Release
runner="$OUT/examples/models/llama/llama_main"
test -s "$runner"
python "$SCRIPT_DIR/mobilemoe-elf-audit.py" "$runner" > "$OUT/runner-elf-audit.json"
cat "$OUT/runner-elf-audit.json"
sha256sum "$runner"
