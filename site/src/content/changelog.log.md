# Changelog

## Recent Kotlin workbench changes

- The terminal shares the editor background and uses theme tokens for ANSI colors, selections, search matches, and links. The website also offers Night and Day themes.

- The integrated terminal runs detected local shells in a PTY and follows the workbench’s font settings. The Compose toolbar adds a keyboard-accessible shell selector, and the activity bar opens the terminal directly.
- The Source Control panel adds repository cloning and initialization, diffs, staging, and commits.
- Day joins the default Night theme. The workbench uses larger shared controls and smoother Swing text.

- [Live theme customization and accessible contrast](https://github.com/AurielSolaris/Nishi/commit/123d37ef5dca2a1fe1c9cf24ec5a697f9ff3db61) added editable theme values, a settings entry, and contrast adjustments for the explorer and Compose controls.
- [Language servers and Compose workspace controls](https://github.com/AurielSolaris/Nishi/commit/f840b9a341f94362b72a8da2a9e10d459aa3c737) added local diagnostics and navigation, the Compose file picker and explorer, and an adaptive desktop layout.

## Kotlin/JVM development

- [TextMate highlighting and standalone files](https://github.com/AurielSolaris/Nishi/commit/a1c8547a90665538cb61a10c1ac8b809ae874dc2) added bundled grammars and direct file editing to the Kotlin workbench.
- [Transition to Kotlin/JVM](https://github.com/AurielSolaris/Nishi/commit/75e6d7e406f207ed79f57595c6d53825f72f939c) moved development to Kotlin and Swing, splitting the source into editor core, workspace I/O, and desktop modules.

## TypeScript history

- [v0.3.1 source](https://github.com/AurielSolaris/Nishi/tree/c27f6785973c2a5c3f89e7b268d39f9ae6cabecc) preserves the Bun and Electrobun workbench before the rewrite.
- [v0.2.1 source merge](https://github.com/AurielSolaris/Nishi/commit/9112fcd1810b4619e227e9713f552ce93e0268e4) records the earlier core editor stage.

These entries point to verified source revisions. Check [GitHub Releases](https://github.com/AurielSolaris/Nishi/releases) for published packages.
