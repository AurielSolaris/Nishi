# Contributing

Open a [GitHub issue](https://github.com/AurielSolaris/Nishi/issues) with steps to reproduce a problem, your OS and JDK, and relevant logs that are safe to share. For a code change, fork the repository, create a branch, and open a pull request with the behavior changed and the checks you ran.

## Project layout

| Module | Responsibility |
| --- | --- |
| `editor-core` | Document revisions, snapshots, text format, and syntax tokenization |
| `workspace-io` | File paths, conflict-aware saves, drafts, and the stdio language-server client |
| `desktop` | Swing workbench, editing commands, and application packaging |
| `site` | Static marketing and documentation website |

## Check a desktop change

On Windows run:

```powershell
.\gradlew.bat check
```

Use `./gradlew check` with the Unix wrapper. The [source setup](/download/) explains the JDK requirement and how to launch the editor.

## Check a website change

From the `site/` directory, install dependencies with `bun install --frozen-lockfile`. Build with `bun run build`, run Astro checks with `bun run check`, and verify generated pages with `bun run test`. Use `bun run test:browser` to exercise navigation and accessibility in Chromium.

For a UI issue, include your browser, viewport width, and the page or shortcut that triggered it. For a desktop issue, share a small example file or workspace when possible and remove private paths or contents from logs.
