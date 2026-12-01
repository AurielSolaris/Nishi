<div align="center">
  <img src="desktop/src/main/resources/dev/nishi/desktop/nishi.png" width="96" height="96" alt="Nishi crescent moon and stars">
  <h1>Nishi</h1>
  <p><em>nishi</em> — निशा / নিশি, <strong>night</strong></p>
  <p>Your code deserves an editor. <strong>Not a browser.</strong></p>
</div>

![Nishi highlighting HTML and its embedded CSS and JavaScript in the dark workbench](docs/workbench.png)

## The transition to Kotlin

Nishi started as a TypeScript editor built on Bun and Electrobun. Development has moved to **Kotlin/JVM and Swing**, with Compose for the theme page, file picker, explorer, Source Control panel, and terminal toolbar. The rewrite keeps Nishi’s original icon, dark workbench, and split-pane editing while rebuilding the editor around separate document, filesystem, and desktop modules. The [v0.3.1 source](https://github.com/AurielSolaris/Nishi/tree/c27f6785973c2a5c3f89e7b268d39f9ae6cabecc) remains available in Git history.

The Kotlin build is in early development. File watching, idle buffer eviction, extensions, and Lua support are planned.

See the [changelog](CHANGELOG.md) for the history of both workbench implementations and the website.

## What works

- **Editing** · Open and save individual UTF-8 files directly, or open a folder to browse a workspace. Split a document into two views with independent carets and shared text and undo history.
- **Find and replace** · Search with case matching, whole-word matching, or regular expressions. Replace all matches in one undo step.
- **Syntax highlighting** · Bundled TextMate grammars cover HTML, CSS, SCSS, JavaScript, TypeScript, JSX, TSX, Java, Kotlin, Groovy, Bash, Batch, Go, JSON, JSONC, Markdown, Python, and Rust. Gradle scripts use Groovy or Kotlin, and `gradlew` uses Bash. Highlighting covers embedded CSS and JavaScript in HTML, TypeScript expressions in TSX, and fenced code blocks in Markdown. [Grammar sources](editor-core/src/main/resources/dev/nishi/editor/grammars/UPSTREAM.md)
- **Language modes** · Click the language in the bottom-right status bar to open a searchable picker at the top of the window. Select a mode for the current tab or choose **Auto Detect** to use the filename again.
- **Language servers** · Connect a local server from the workbench menu. Nishi synchronizes the active document, shows diagnostics in both split views, and can request hover documentation or navigate to definitions, declarations, and references. [Configuration and limitations](#language-servers).
- **Integrated terminal** · Run an installed shell inside the workbench using JediTerm and Pty4J. The terminal starts in your workspace and stays active when hidden.
- **Source Control** · Open, clone, or initialize a Git repository, review diffs, stage or unstage changes, and commit from the sidebar. Requires Git on `PATH`.
- **Themes** · Switch between Night and Day or save your own palette and fonts.
- **Safer saves** · Tabs keep their original workspace when you open another folder. Nishi checks for external changes before replacing a file, and preserves its line-ending style and UTF-8 BOM.
- **Draft recovery** · Unsaved edits are journaled under `~/.nishi/kotlin-journal/` and reopened as drafts on the next launch. Files with disk conflicts are marked in the tab strip.
- **Editor controls** · Adjust font size, tab width, wrapping, line numbers, and current-line highlighting from the settings panel. These settings apply to the current session.

## Screenshots

**Source Control in Night.** Staged and unstaged files appear alongside the editor.

![Night theme with the Source Control panel showing staged and unstaged files beside a Kotlin weather preview](docs/source-control.png)

**Integrated terminal in Day.** The shell profile and session controls sit above the live prompt.

![Day theme with a Kotlin file open and Bash running in the integrated terminal below it](docs/day-terminal.png)

## Run from source

Install a JDK. The build targets Java 17 and has been verified with JDK 25. The checked-in Gradle wrapper manages the build.

**Windows**

```powershell
.\gradlew.bat :desktop:run
```

**macOS and Linux**

```sh
./gradlew :desktop:run
```

On Linux, the embedded Compose surfaces use Skiko software rendering by default. Set `SKIKO_RENDER_API` to select another renderer.

Use **Open File…** for an individual file or **Open Folder…** to browse a workspace. The themed Compose picker handles opening files and folders and saving to a new file. The Compose explorer lists workspace files, loads folders when expanded, and supports arrow-key navigation. The sidebar narrows at medium window sizes and starts collapsed in compact windows. The split button sits at the right of the tab strip.

| Shortcut on Windows | Action |
| --- | --- |
| `Ctrl+O` / `Ctrl+Shift+O` | Open file / open folder |
| `Ctrl+N` / `Ctrl+S` | New buffer / save |
| `Ctrl+F` / `Ctrl+H` | Find / replace |
| `Ctrl+Shift+L` | Change language mode |
| `Ctrl+\` | Toggle split view |
| `` Ctrl+` `` | Toggle integrated terminal |
| `Ctrl+B` / `Ctrl+,` | Toggle explorer / editor settings |

## Integrated terminal

Click **Open Terminal** in the activity bar, choose **Toggle Terminal** from the Nishi menu, or press Ctrl plus backtick (Cmd plus backtick on macOS). Press **F6** to move focus between the terminal grid and toolbar. Nishi starts a shell in the open workspace, or in your home directory when no folder is open. The shell selector shows detected Bash, Zsh, Fish, PowerShell, Windows PowerShell, and Command Prompt installations where available. To change shells, select **Stop**, pick a profile, and select **Start**.

The terminal supports ANSI colors, interactive prompts, scrollback, and Unicode output. It uses the theme’s monospace font and the editor font size, with a monospace fallback for proportional font choices. The terminal and editor share a background. Default text, the 16-color ANSI palette, selection, search matches, and links follow the active theme live. Explicit RGB colors and extended ANSI colors are preserved. The dock reserves at least 220 px for the terminal and updates the shell’s character grid when the window changes size. Local sessions use a PTY on Unix-like systems and ConPTY on supported Windows versions.

## Project layout

| Module | Responsibility |
| --- | --- |
| [`editor-core`](editor-core/) | Document revisions, immutable snapshots, text format, and syntax tokenization |
| [`workspace-io`](workspace-io/) | File paths, conflict-aware saves, draft persistence, and the stdio language-server client |
| [`desktop`](desktop/) | Swing workbench, editor views, commands, and application packaging |

Run `./gradlew check` for the regression suite or `./gradlew :desktop:installDist` to build a local desktop distribution. On Windows, use `.\gradlew.bat` for either command. The installed distribution is under `desktop/build/install/desktop/`.

## Language servers

Open a saved file and choose **Connect or Disconnect Language Server** from the workbench menu (Ctrl+Shift+K on Windows/Linux). The status bar shows connection or launch errors and counts of errors and warnings. Choose **Show Hover Documentation** (Ctrl+Shift+I) with the caret on a symbol. Nishi starts one local server process per connected document, and split views share that connection. The language server is installed separately.

Nishi looks for a matching executable on `PATH` and uses project markers to select its working directory. Override the launcher in `~/.nishi/language-servers.json` or in `.nishi/language-servers.json` under the document’s workspace root. Keys are lowercase language names, and values are arrays containing an absolute executable path followed by individual arguments.

```json
{
  "python": ["/opt/python-tools/bin/pyright-langserver", "--stdio"]
}
```

Workspace configuration takes precedence and asks for confirmation before launching. Windows configurations can use an absolute native executable, such as `node.exe`, followed by the server script and its arguments. The client supports stdio framing, initialization, full and incremental document synchronization, push diagnostics, hover, local definition and declaration navigation, references, and shutdown. Completion, signature help, workspace edits, symbols, and semantic tokens are planned. The JSON-RPC implementation uses Gson, already used by the editor core. [LSP 3.17 specification](https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/)

## Themes

Open **Editor Settings → Theme…**, choose **Color Theme…** from the workbench menu, or press **Ctrl+Shift+T** (**Cmd+Shift+T** on macOS). The Compose theme page lists available themes. **Night** is the default dark theme. **Day** is the built-in light theme. Selection applies to the open workbench and is saved in `~/.nishi/theme`. Edit color and font values to preview them live. **Reset Preview** restores the selected theme and **Save as New Theme** stores your edits as a separate theme.

Put UTF-8 `.properties` files in `~/.nishi/themes/` before starting Nishi. Each file needs a unique lowercase `id` and a display `name`. The built-in IDs are `night` and `day`. Omitted tokens inherit Night. Color values use `#RRGGBB`.

```properties
id=violet
name=Violet
primary=#B39DFF
focus=#B39DFF
font-mono=JetBrains Mono
syntax.keyword=#E0BEFF
```

| Tokens | Purpose |
| --- | --- |
| `primary`, `secondary` | Accents |
| `primary-bg`, `secondary-bg`, `chrome` | Editor, panel, and window chrome surfaces |
| `foreground`, `foreground-secondary`, `muted`, `border` | Text emphasis and separation |
| `warn`, `error`, `pass` | Semantic statuses |
| `selection`, `focus`, `hover`, `active`, `current-line` | Interaction and editor states |
| `folder-foreground` | Explorer folder names, white in Night |
| `font-ui`, `font-serif`, `font-mono`, `font-emoji` | Font families |
| `syntax.<kind>` | Editor syntax colors, keyed by lowercase `SyntaxKind` |

`editor-core` owns the typed tokens and theme registry. `workspace-io` translates theme files and persists selection. The desktop applies the registry's theme in Swing and observes it in the Compose page. The desktop adds Compose Multiplatform and its Kotlin compiler plugin. Compose Desktop uses Skiko for rendering.

The [Nishi website](https://nishi-kt.vercel.app/) also has a Night and Day switch in its title bar. The site remembers your selection in your browser.

## Performance & Resource Usage

| Benchmark environment | Configuration |
| --- | --- |
| Hardware | Intel Core Ultra 7 155H, 16 cores / 22 logical CPUs, 30.8 GiB visible RAM, Samsung NVMe SSD |
| System | Arch Linux x86-64, kernel `7.3.6-arch1-2`, private Xvfb display at 1440 × 900 |
| Nishi | Packaged desktop ZIP at [`4ad6aa7`](https://github.com/AurielSolaris/Nishi/commit/4ad6aa7efc202ba17a685e53cf32d40e79c83957), OpenJDK `21.0.13.1+2`, Java2D X11 and Skiko SOFTWARE |
| VS Code | `1.148.0`, Electron on X11 with `--disable-gpu`, Dark Modern and Light Modern |

Every cell shows **median / maximum across five trials**. Startup measures a fresh process and profile up to the mapped main window, with the OS page cache retained. Memory comes from the complete process tree. RSS can count shared pages more than once, while PSS apportions them. Idle readings followed eight seconds of stabilization. Per-trial idle RSS and PSS use the median sample. CPU is averaged over four-second idle and active windows, with 100% equal to one logical CPU. Memory peaks are the highest simultaneous totals captured at roughly 250 ms intervals.

### Complete process tree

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

### Nishi core and optional processes

The terminal row’s external child is Bash. The JSON language server row’s external child is the server bundled with VS Code 1.148.0, run in stdio mode. Nishi’s terminal UI and native mappings are included in the core rows.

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

The campaign accepted 120 trials and discarded 3 above the CPU contention limit. The largest outside-tree CPU residual in an accepted idle or active window was 15.7% of one logical CPU.

### Reproduce

Build the ZIP with `./gradlew :desktop:distZip --no-daemon`, then run the Linux harness with fresh profiles on separate editor and driver CPU sets. The guide lists the dependencies, setup commands, and input for each scenario. Run `python3 scripts/benchmark/report.py scripts/benchmark/results` to regenerate the published tables. [Benchmark guide](scripts/benchmark/README.md) · [Environment and raw results](scripts/benchmark/results/) · [Benchmark findings](scripts/benchmark/FINDINGS.md) · [Website benchmark page](https://nishi-kt.vercel.app/benchmarks/)

## License

Nishi uses the same component-based licensing as the TypeScript release. The core application and build infrastructure are [Apache-2.0](LICENSE). Nishi-maintained extensions, themes, documentation examples, templates, and sample projects are [MIT](LICENSE-MIT). Third-party dependencies and assets retain their upstream licenses. [Project notice](NOTICE.md) · [Third-party licenses](THIRD_PARTY_LICENSE.md)
