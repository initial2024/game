#!/usr/bin/env python3
"""Apply a small evidence-only patch to the pinned upstream research CLI."""
import sys
from pathlib import Path

path = Path(sys.argv[1])
source = path.read_text(encoding='utf-8')
for old, new in [
    ("DEFINE_double(\n    temperature,", "DEFINE_string(chronicle_response_file, \"\", \"Private response-only file; requires stats file.\");\nDEFINE_string(chronicle_stats_file, \"\", \"Private structured runner evidence file; requires response file.\");\n\nDEFINE_double(\n    temperature,"),
    ("  auto error = runner->generate(prompt, config);", "  // Research-only evidence. Default CLI behaviour stays unchanged.\n  const bool capture = !FLAGS_chronicle_response_file.empty();\n  if (capture != !FLAGS_chronicle_stats_file.empty() ||\n      (capture && FLAGS_chronicle_response_file == FLAGS_chronicle_stats_file)) {\n    ET_LOG(Error, \"Both distinct evidence output paths are required\");\n    return 1;\n  }\n  std::ofstream response, stats_file;\n  size_t callback_count = 0, output_size = 0;\n  bool capture_failed = false, stats_seen = false;\n  std::function<void(const std::string&)> on_token;\n  std::function<void(const ::executorch::extension::llm::Stats&)> on_stats;\n  if (capture) {\n    response.open(FLAGS_chronicle_response_file, std::ios::binary | std::ios::trunc);\n    stats_file.open(FLAGS_chronicle_stats_file, std::ios::binary | std::ios::trunc);\n    if (!response || !stats_file) return 1;\n    config.echo = false;\n    on_token = [&](const std::string& piece) {\n      ++callback_count;\n      if (piece.size() > 65536 - output_size) { capture_failed = true; return; }\n      output_size += piece.size();\n      response.write(piece.data(), piece.size());\n      if (!response) capture_failed = true;\n    };\n    on_stats = [&](const ::executorch::extension::llm::Stats& stats) {\n      stats_seen = true;\n      stats_file << \"{\\\"output_callbacks\\\":\" << callback_count\n                 << \",\\\"runner_stats\\\":\"\n                 << ::executorch::extension::llm::stats_to_json_string(stats)\n                 << \"}\\n\";\n    };\n  }\n  auto error = runner->generate(prompt, config, on_token, on_stats);\n  if (capture) {\n    response.flush(); stats_file.flush();\n    if (capture_failed || !stats_seen || !response || !stats_file || output_size == 0) {\n      ET_LOG(Error, \"Incomplete private generation evidence\");\n      return 1;\n    }\n  }"),
]:
    if source.count(old) != 1:
        raise SystemExit('Pinned upstream source anchor changed; refuse patch')
    source = source.replace(old, new, 1)
path.write_text(source, encoding='utf-8')
