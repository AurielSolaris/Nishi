# Desktop benchmark

The Linux harness launches the distribution ZIP through its packaged `bin/desktop` script. It starts a private Xvfb display and gives each trial a fresh home and editor profile. Run it as an ordinary user on a quiet machine with Python 3.11+, Xvfb, libX11, libXtst, Tesseract with English data, and util-linux. Use a Java version supported by the distribution. Install VS Code separately for the comparison.

## Reproduce the matrix

Build the artifact before collecting data.

```sh
./gradlew :desktop:distZip --no-daemon
```

Set `CODE_BIN` to the VS Code installation’s GUI executable, the sibling of `resources/`. Use the VS Code distribution’s bundled JSON server in its stdio mode:

```sh
export CODE_BIN=/absolute/path/to/VSCode-linux-x64/code
cat > /tmp/nishi-json-lsp <<EOF_LSP
#!/bin/sh
export ELECTRON_RUN_AS_NODE=1
exec "$CODE_BIN" "$(dirname "$CODE_BIN")/resources/app/extensions/json-language-features/server/dist/node/jsonServerMain.js" "\$@"
EOF_LSP
chmod +x /tmp/nishi-json-lsp
```

Choose disjoint CPU lists for the editor and the driver. Use `lscpu -e=CPU,CORE` to put SMT siblings on the same side. Keep other workloads and builds off the benchmark machine while collecting. The example affinity matches the published machine. Record the installed VS Code version in `--lsp-version`.

```sh
python3 scripts/benchmark/run.py \
  --zip desktop/build/distributions/desktop.zip \
  --output /tmp/nishi-benchmark-results \
  --app-cpus 1-4,6-9 --driver-cpus 20-21 \
  --editors nishi code \
  --code "$CODE_BIN" --code-flag=--ozone-platform=x11 \
  --lsp-wrapper /tmp/nishi-json-lsp --lsp-process code \
  --lsp-version 'VS Code 1.148.0 bundled JSON language server' \
  --runs 5
python3 scripts/benchmark/report.py /tmp/nishi-benchmark-results
```

Use `--editors`, `--scenarios`, and `--themes` to narrow the matrix. To select a custom language server, supply a stdio launcher, its version, and its Linux process name as shown in `/proc/PID/comm`. Use `--max-trials` to stop after a batch of new trials. Repeat the same command with `--resume` to continue the output directory. `--runs 1 --smoke` verifies UI setup and saves audit screenshots without taking reportable samples.

## Workloads

| Scenario | Setup | Active input |
| --- | --- | --- |
| Empty workbench | Fresh profile and no files | Alternate between two window sizes |
| Loaded workspace | Synthetic workspace with 12 directories and 247 files | Alternate between two window sizes |
| Five open documents | Five 1,000-line text documents | Page Down, insert and erase one character, Page Up |
| Split editing | One 1,000-line text document in both panes | Same input in the right pane |
| Large file | One 50,000-line text document, 2.10 MB | Same input |
| Embedded terminal | Interactive Bash and verified command output | Repeated `echo` commands |
| JSON language server | Connected stdio JSON server with one 200-key document | Repeated whitespace edits |

The first five scenarios use the same fixture across editors. The terminal and LSP scenarios exercise Nishi’s integrations. VS Code uses Dark Modern and Light Modern with installed extensions and AI features disabled. Nishi uses Night and Day. The harness pins the display server and driver to cores separate from the editor and requests software rendering. It uses a 1440 × 900 Xvfb screen with a 1280 × 800 workbench. The resize workload alternates between 1280 × 800 and 1240 × 780. Active input runs at five actions per second.

## Measurements

- Startup is wall time from spawning the packaged launcher to the main X11 window being mapped. Each run starts a new app process and profile. The OS page cache persists, and the startup endpoint precedes any post-launch automation.
- A stabilization interval follows UI setup. Idle CPU covers the subsequent quiet window. Active CPU covers the fixed input window. CPU is expressed relative to one logical CPU, so values may exceed 100%. The driver also records busy time on the editor CPUs and retries a trial when time outside its process tree exceeds the configured limit.
- The sampler reads `/proc/PID/stat` and `smaps_rollup`. It follows session membership, descendants and the inherited trial identifier, including helper processes that detach. RSS includes mapped native libraries and may count shared resident pages more than once. PSS apportions shared pages across their users. Both metrics omit graphics or kernel allocations outside process maps. The Xvfb server and sampler are outside the reported tree.
- Memory peaks are simultaneous process-tree totals sampled throughout launch, setup, stabilization, idle and input. Short peaks between samples may be missed. For Bash and LSP scenarios, the raw records identify the external subtree. The integrated terminal UI, JVM and native mappings remain part of core editor usage.
- The raw directory contains environment metadata, line-delimited JSON with per-sample process data, and first-trial screenshots. Rejected trials, if any, are saved separately. The reporter accepts plain JSONL or gzip-compressed JSONL and verifies the complete run matrix before calculating results. It reports medians across trials and the maximum trial statistic for each column.
