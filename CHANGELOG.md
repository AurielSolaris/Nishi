# Changelog

## Unreleased — Kotlin/JVM

### 2026-12-01

- Added a PTY-backed integrated terminal for installed shells. Sessions stay active when hidden, the keyboard-accessible toolbar switches shells, and terminal fonts and colors follow the workbench theme. [Integrated terminal](https://github.com/AurielSolaris/Nishi/commit/eb4e64b063142e03d0c7c8e7a59c91b798f1fb4e) · [Terminal toolbar](https://github.com/AurielSolaris/Nishi/commit/ee842b8d72e0862193a8e9f57c741a01dd3a9dee)
- Added a Source Control panel to open, clone, or initialize Git repositories, review diffs, stage or unstage changes, and commit. [Source Control](https://github.com/AurielSolaris/Nishi/commit/eb4e64b063142e03d0c7c8e7a59c91b798f1fb4e)
- Added the Day theme to the desktop workbench, enlarged shared controls, and smoothed Swing text. The website gained a Night and Day switch that remembers the selected theme. [Day theme](https://github.com/AurielSolaris/Nishi/commit/eb4e64b063142e03d0c7c8e7a59c91b798f1fb4e) · [Theme switching and terminal colors](https://github.com/AurielSolaris/Nishi/commit/4ad6aa7efc202ba17a685e53cf32d40e79c83957)
- Published Linux benchmarks comparing packaged Nishi with VS Code for startup, process-tree memory, and CPU usage, along with the harness, methodology, and raw results. [Benchmark source](https://github.com/AurielSolaris/Nishi/commit/d077499f83e9fb2b04c8c690d6d86cd1fa35ca7d)

### 2026-11-30

- Introduced the Night palette and Compose theme settings. Added live palette and font editing, saved custom themes, and improved contrast in the explorer and Compose controls. [Night theme](https://github.com/AurielSolaris/Nishi/commit/bb023db57750fe29b80090aff182f9a02ee7383e) · [Live theme customization](https://github.com/AurielSolaris/Nishi/commit/123d37ef5dca2a1fe1c9cf24ec5a697f9ff3db61)
- Connected locally installed language servers for diagnostics, hover documentation, definitions, declarations, and references. Rebuilt the file picker and explorer with Compose and added an adaptive desktop layout. [Language servers and workspace controls](https://github.com/AurielSolaris/Nishi/commit/f840b9a341f94362b72a8da2a9e10d459aa3c737)
- Improved website navigation with keyboard-accessible Quick Access, updated release information, and expanded search and social metadata. [Website updates](https://github.com/AurielSolaris/Nishi/commit/87166f47e4ebfca944650fe6fce7110ed45830ab)

### 2026-11-24

- Moved desktop development from TypeScript, Bun, and Electrobun to Kotlin/JVM and Swing. Split the code into editor core, workspace I/O, and desktop modules with split editing, find and replace, conflict-aware saves, and draft recovery. [Kotlin/JVM transition](https://github.com/AurielSolaris/Nishi/commit/75e6d7e406f207ed79f57595c6d53825f72f939c)
- Added bundled TextMate grammars, a searchable language-mode picker, and direct editing of standalone files. [TextMate and standalone files](https://github.com/AurielSolaris/Nishi/commit/a1c8547a90665538cb61a10c1ac8b809ae874dc2)
- Built the documentation website with editor features, source setup, licensing, and the roadmap. [Documentation website](https://github.com/AurielSolaris/Nishi/commit/b39a2271a45a763d538504f1701081769084382e)

## v0.3.1 — 2026-09-02

The TypeScript workbench’s Modern Runtime milestone introduced workspace-relative virtual filesystem paths resolved by the host. The host watched the workspace for external changes, idle documents unloaded and reloaded on demand, and unsaved edits were journaled for recovery. [v0.3.1 source](https://github.com/AurielSolaris/Nishi/tree/c27f6785973c2a5c3f89e7b268d39f9ae6cabecc)

## v0.2.1 — 2026-08-25

The Core Editor milestone brought the buffer, explorer, split views, search, and settings to a native Electrobun window. The browser development host used HTTP for filesystem access, while the desktop used RPC to reach the same filesystem service. [v0.2.1 source](https://github.com/AurielSolaris/Nishi/tree/9112fcd1810b4619e227e9713f552ce93e0268e4)

See [GitHub Releases](https://github.com/AurielSolaris/Nishi/releases) for published packages.
