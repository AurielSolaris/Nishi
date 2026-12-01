# Benchmarks

Packaged Nishi and VS Code were measured on the same Linux machine with fresh processes and profiles. The shared scenarios use the same workspace and file fixtures. Nishi’s Bash terminal and JSON language server were also measured with their external processes tracked separately.

> Startup is process-cold time to the mapped X11 workbench. The OS page cache remains in place between trials.

## Complete process tree

Every cell shows **median / maximum across five trials**. Idle CPU and memory were recorded after eight seconds of stabilization. Per-trial idle RSS and PSS use the median sample. The idle and active windows each lasted four seconds, and 100% CPU represents one logical CPU. RSS includes resident mappings such as native libraries and can count shared pages more than once. PSS apportions those pages. The peak columns show the highest concurrent tree totals sampled during each run.

| Scenario | Theme | Editor | Startup ms | Idle RSS MiB | Idle PSS MiB | Idle CPU % | Active CPU % | Peak RSS MiB | Peak PSS MiB |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Empty workbench | Night | Nishi | 1213 / 1237 | 200.2 / 208.8 | 172.9 / 181.6 | 0.0 / 0.2 | 19.2 / 22.2 | 211.7 / 212.4 | 184.5 / 185.4 |
| Empty workbench | Dark Modern | VS Code | 370 / 375 | 1567.5 / 1583.3 | 842.7 / 859.4 | 0.0 / 0.5 | 13.2 / 13.5 | 1617.7 / 1634.8 | 888.1 / 910.3 |
| Empty workbench | Day | Nishi | 1191 / 1244 | 193.9 / 202.7 | 166.6 / 173.8 | 0.0 / 0.2 | 19.2 / 22.2 | 206.1 / 207.2 | 177.2 / 179.5 |
| Empty workbench | Light Modern | VS Code | 378 / 384 | 1555.8 / 1568.3 | 832.1 / 843.9 | 0.2 / 6.0 | 12.5 / 13.2 | 1620.0 / 1628.1 | 887.0 / 899.9 |
| Loaded workspace | Night | Nishi | 1225 / 1255 | 219.9 / 229.3 | 192.3 / 202.0 | 0.2 / 0.2 | 29.0 / 32.7 | 226.1 / 235.3 | 198.4 / 208.0 |
| Loaded workspace | Dark Modern | VS Code | 371 / 380 | 1578.8 / 1584.4 | 848.8 / 853.9 | 0.0 / 0.5 | 14.7 / 21.5 | 1641.3 / 1649.7 | 907.2 / 914.6 |
| Loaded workspace | Day | Nishi | 1221 / 1262 | 215.2 / 222.9 | 187.8 / 193.4 | 0.2 / 0.2 | 29.0 / 32.7 | 224.1 / 228.0 | 196.6 / 198.5 |
| Loaded workspace | Light Modern | VS Code | 369 / 382 | 1571.9 / 1589.0 | 840.6 / 860.5 | 0.0 / 0.0 | 21.2 / 22.7 | 1635.9 / 1654.9 | 899.6 / 917.9 |
| Five open documents | Night | Nishi | 1210 / 1240 | 247.5 / 250.0 | 218.6 / 220.2 | 0.7 / 1.0 | 9.0 / 9.5 | 251.4 / 253.9 | 221.5 / 222.7 |
| Five open documents | Dark Modern | VS Code | 369 / 380 | 1619.1 / 1629.9 | 885.2 / 897.2 | 1.2 / 1.5 | 27.0 / 27.2 | 1675.2 / 1702.4 | 936.1 / 962.3 |
| Five open documents | Day | Nishi | 1220 / 1234 | 248.7 / 259.7 | 217.5 / 230.4 | 0.7 / 1.2 | 9.2 / 9.5 | 249.6 / 264.1 | 218.3 / 234.8 |
| Five open documents | Light Modern | VS Code | 375 / 381 | 1617.2 / 1643.5 | 882.3 / 906.7 | 1.2 / 1.7 | 26.7 / 28.7 | 1679.9 / 1706.7 | 938.3 / 963.3 |
| Split editing | Night | Nishi | 1226 / 1345 | 246.6 / 250.2 | 215.3 / 220.9 | 0.5 / 0.7 | 11.5 / 11.7 | 247.5 / 252.9 | 216.2 / 223.6 |
| Split editing | Dark Modern | VS Code | 372 / 384 | 1623.1 / 1657.0 | 886.3 / 922.2 | 1.5 / 1.7 | 33.5 / 33.7 | 1683.8 / 1724.1 | 941.8 / 981.3 |
| Split editing | Day | Nishi | 1217 / 1246 | 244.3 / 255.9 | 215.0 / 226.5 | 0.5 / 0.5 | 10.2 / 11.0 | 245.4 / 263.4 | 215.8 / 234.0 |
| Split editing | Light Modern | VS Code | 376 / 383 | 1625.7 / 1643.7 | 893.5 / 909.6 | 1.5 / 2.0 | 34.5 / 37.5 | 1696.5 / 1724.6 | 955.4 / 982.5 |
| Large file | Night | Nishi | 1199 / 1236 | 251.2 / 253.2 | 220.7 / 224.6 | 0.5 / 0.5 | 16.5 / 17.5 | 347.8 / 376.1 | 319.1 / 347.3 |
| Large file | Dark Modern | VS Code | 368 / 382 | 1630.2 / 1675.2 | 899.2 / 942.7 | 1.2 / 1.5 | 40.2 / 40.7 | 1732.9 / 1751.2 | 994.1 / 1013.1 |
| Large file | Day | Nishi | 1213 / 1246 | 255.7 / 259.9 | 227.7 / 229.5 | 0.5 / 0.5 | 16.7 / 18.0 | 345.2 / 351.3 | 315.5 / 320.9 |
| Large file | Light Modern | VS Code | 380 / 384 | 1633.0 / 1644.2 | 900.7 / 911.6 | 1.0 / 1.7 | 40.0 / 41.0 | 1704.8 / 1722.8 | 964.3 / 983.1 |
| Embedded terminal | Night | Nishi | 1214 / 1227 | 244.3 / 248.8 | 213.8 / 218.1 | 2.5 / 3.5 | 24.2 / 25.7 | 248.9 / 254.2 | 218.4 / 223.4 |
| Embedded terminal | Day | Nishi | 1213 / 1236 | 238.5 / 247.9 | 207.8 / 216.0 | 2.5 / 2.7 | 24.0 / 24.7 | 245.5 / 251.7 | 214.8 / 219.8 |
| JSON language server | Night | Nishi | 1202 / 1234 | 338.9 / 349.8 | 297.5 / 306.6 | 0.5 / 0.7 | 20.7 / 21.0 | 345.1 / 354.7 | 302.4 / 311.5 |
| JSON language server | Day | Nishi | 1203 / 1232 | 344.2 / 352.6 | 302.1 / 309.5 | 0.5 / 0.7 | 21.0 / 22.2 | 357.7 / 359.2 | 314.6 / 317.6 |

## Nishi core and optional processes

The embedded terminal UI and JNI mappings are part of the editor’s core. The external rows measure the interactive Bash shell and the JSON language server bundled with VS Code 1.148.0 in stdio mode.

| Scenario | Theme | Processes | Idle RSS MiB | Idle PSS MiB | Idle CPU % | Active CPU % | Peak RSS MiB | Peak PSS MiB |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Embedded terminal | Night | Core editor | 239.8 / 244.3 | 212.2 / 216.5 | 2.5 / 3.5 | 24.0 / 25.5 | 244.4 / 249.7 | 216.8 / 221.8 |
| Embedded terminal | Night | External child | 4.5 / 4.5 | 1.6 / 2.2 | 0.0 / 0.0 | 0.2 / 0.2 | 4.5 / 4.5 | 1.6 / 2.2 |
| Embedded terminal | Day | Core editor | 233.9 / 243.4 | 206.2 / 213.8 | 2.5 / 2.7 | 24.0 / 24.7 | 240.9 / 247.1 | 213.2 / 217.6 |
| Embedded terminal | Day | External child | 4.6 / 4.6 | 1.7 / 2.2 | 0.0 / 0.0 | 0.0 / 0.2 | 4.6 / 4.6 | 1.7 / 2.2 |
| JSON language server | Night | Core editor | 234.4 / 245.1 | 206.7 / 215.6 | 0.5 / 0.7 | 20.5 / 20.5 | 238.7 / 246.9 | 210.7 / 217.8 |
| JSON language server | Night | External child | 104.6 / 104.8 | 90.8 / 91.1 | 0.0 / 0.0 | 0.2 / 0.5 | 107.9 / 108.3 | 94.1 / 94.7 |
| JSON language server | Day | Core editor | 239.5 / 248.7 | 211.1 / 219.6 | 0.5 / 0.5 | 20.7 / 21.7 | 250.4 / 253.1 | 221.3 / 225.3 |
| JSON language server | Day | External child | 104.6 / 105.0 | 90.8 / 91.2 | 0.0 / 0.2 | 0.5 / 0.5 | 107.7 / 108.1 | 93.8 / 94.4 |

## Environment

| Component | Configuration |
| --- | --- |
| Processor and memory | Intel Core Ultra 7 155H, 16 cores / 22 logical CPUs, 30.8 GiB visible RAM |
| Storage and OS | Samsung NVMe SSD, Arch Linux x86-64, kernel `7.3.6-arch1-2` |
| Nishi distribution | Commit `4ad6aa7efc202ba17a685e53cf32d40e79c83957`, OpenJDK `21.0.13.1+2` |
| Rendering | Private 1440 × 900 Xvfb display, Nishi Java2D X11 and Skiko SOFTWARE, VS Code Electron with `--disable-gpu` |
| Comparator | VS Code `1.148.0` with Dark Modern and Light Modern themes and installed extensions disabled |

The campaign accepted 120 trials and discarded 3 above the CPU contention limit. The largest outside-tree CPU residual in an accepted idle or active window was 15.7% of one logical CPU.

## Reproduce

1. Build `./gradlew :desktop:distZip --no-daemon` before taking measurements.
2. Run the Linux benchmark with VS Code and its JSON server using the commands in the guide. The runner uses disjoint CPU sets for the application and display driver, and rejects trials that exceed the background CPU threshold during the measured windows.
3. Generate the tables with `python3 scripts/benchmark/report.py /tmp/nishi-benchmark-results`.

[Benchmark guide](https://github.com/AurielSolaris/Nishi/tree/main/scripts/benchmark#desktop-benchmark) · [Raw results and environment metadata](https://github.com/AurielSolaris/Nishi/tree/main/scripts/benchmark/results) · [Benchmark findings](https://github.com/AurielSolaris/Nishi/blob/main/scripts/benchmark/FINDINGS.md)
