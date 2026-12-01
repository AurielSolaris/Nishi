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

## License

Nishi uses the same component-based licensing as the TypeScript release. The core application and build infrastructure are [Apache-2.0](LICENSE). Nishi-maintained extensions, themes, documentation examples, templates, and sample projects are [MIT](LICENSE-MIT). Third-party dependencies and assets retain their upstream licenses. [Project notice](NOTICE.md) · [Third-party licenses](THIRD_PARTY_LICENSE.md)
