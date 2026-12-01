# Editor features

Nishi combines a Swing editing workbench with Compose controls for the file picker, explorer, Source Control panel, terminal toolbar, and theme editor. The sections below describe what’s available in the Kotlin editor today.

## Editing and navigation

- **Files and workspaces.** Open a single UTF-8 file or browse a folder. Use arrow keys in the explorer to move through files and expand folders.
- **Split views.** Keep two parts of one file visible at the same time. Each view has its own caret, and both share the document and undo history.
- **Find and replace.** Match case, search whole words, or use regular expressions. Undo a Replace All operation in one step.
- **Editor controls.** Change the editor font size, tab width, wrapping, line numbers, and current-line highlight for the session.

## Syntax and language tools

Nishi uses bundled TextMate grammars for Kotlin, Java, JavaScript, TypeScript, Python, Rust, Go, HTML, CSS, Markdown, and other formats. TextMate highlighting handles embedded CSS and JavaScript in HTML and supported fenced code blocks inside Markdown. Change the language mode on a tab to control which grammar it uses.

Connect a separately installed language server for diagnostics, hover documentation, and navigation to definitions, declarations, or references. Split views share the connection for their document. The status bar shows the connection state and reported errors or warnings. [Set up a language server](/docs/#language-servers).

## Terminal and Git

Run Bash, Zsh, Fish, PowerShell, or Windows Command Prompt from the bottom dock when the shell is installed. The terminal starts in your workspace and supports ANSI colors, Unicode, and interactive commands. It shares the editor’s background and follows the active theme. [Use the integrated terminal](/docs/#integrated-terminal).

![Day theme with the Compose terminal toolbar and Bash open below a Kotlin file](../../../docs/day-terminal.png)

Use Source Control to clone or initialize a repository, inspect diffs, stage and unstage files, and commit your changes. [Work with Git](/docs/#source-control).

![Night theme with staged and unstaged files in Source Control beside a Kotlin file](../../../docs/source-control.png)

## Themes and layout

Start with the dark Night theme, switch to the light Day theme, or edit colors and fonts from **Editor Settings → Theme…**. Changes preview in the workbench as you type. Save the result as its own theme to switch back to it later. The sidebar also adapts to the width of the window, so a compact layout leaves more room for the editor. [Customize the theme](/docs/#color-themes).

## Saves and recovery

When saving, Nishi preserves the file’s line endings and UTF-8 byte-order mark. If another program modified the file on disk, Nishi flags the conflict before replacing it. Use **Save to New File…** to keep your edits in a separate file.

The local journal keeps unsaved edits available after a restart. Recovered drafts use their original workspace, even after you open another folder. [Learn about the workbench and draft recovery](/docs/).
