#!/usr/bin/env python3
"""Apply one fail-closed compatibility change to the pinned experimental engine only."""
import pathlib
import subprocess
import sys

PIN = "bc098c3cf0aac93e57e9bda9d95e2456acf88894"
OLD = "            case LLM_ARCH_QWEN3MOE:\n                {\n                    tok_embd = create_tensor(tn(LLM_TENSOR_TOKEN_EMBD, \"weight\"), {n_embd, n_vocab}, 0);\n\n                    // output\n                    output_norm = create_tensor(tn(LLM_TENSOR_OUTPUT_NORM, \"weight\"), {n_embd}, 0);\n                    output      = create_tensor(tn(LLM_TENSOR_OUTPUT,      \"weight\"), {n_embd, n_vocab}, 0);\n"
NEW = "            case LLM_ARCH_QWEN3MOE:\n                {\n                    tok_embd = create_tensor(tn(LLM_TENSOR_TOKEN_EMBD, \"weight\"), {n_embd, n_vocab}, 0);\n\n                    // output\n                    output_norm = create_tensor(tn(LLM_TENSOR_OUTPUT_NORM, \"weight\"), {n_embd}, 0);\n                    output      = create_tensor(tn(LLM_TENSOR_OUTPUT,      \"weight\"), {n_embd, n_vocab}, TENSOR_NOT_REQUIRED);\n                    // Match Qwen3 Dense: tied embeddings omit the separate output tensor.\n                    if (output == NULL) {\n                        output = create_tensor(tn(LLM_TENSOR_TOKEN_EMBD, \"weight\"), {n_embd, n_vocab}, TENSOR_DUPLICATED);\n                    }\n"

def transform(source):
    if source.count(OLD) != 1 or NEW in source:
        raise ValueError("Unexpected Qwen3MoE loader: refuse to patch")
    return source.replace(OLD, NEW, 1)

if __name__ == "__main__":
    root = pathlib.Path(sys.argv[1]).resolve()
    revision = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    if revision != PIN:
        raise SystemExit("Unexpected engine revision")
    path = root / "src/llama-model.cpp"
    original = subprocess.check_output(["git", "-C", str(root), "show", "HEAD:src/llama-model.cpp"])
    if path.read_bytes() != original:
        raise SystemExit("Engine source differs from pinned revision")
    updated = transform(original.decode("utf-8"))
    path.write_bytes(updated.encode("utf-8"))
    print("QWEN3MOE_TIED_OUTPUT_PATCH_APPLIED=" + PIN)
