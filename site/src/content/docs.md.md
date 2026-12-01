# Documentation

[Set up and launch Nishi](/download/#run-the-editor) with the Gradle wrapper, then open a local file or folder.

## Open and edit

1. Choose **Open File…** for a single file or **Open Folder…** to browse a workspace. Use the arrow keys in the explorer to move through the list or expand and collapse folders. Press Enter to open the selected file.
2. Choose **New** for an untitled buffer. **Save** opens a file chooser when the buffer has no path.
3. Use the split control at the right of the tab strip to open a second view of the same buffer. Edits and undo history are shared.
4. Click the language in the bottom-right status bar to open the searchable picker. Select a mode for the current tab or choose **Auto Detect** to restore filename-based selection.

For example, a file ending in `.kt` is detected as Kotlin.

```kotlin
fun main() {
    val editor = "Nishi"
    println("Hello, $editor")
}
```

## Search, replace, and save

Use Find to search within the active buffer. The controls support case matching, whole-word matching, and regular expressions. Expand Replace to change one match at a time or all matches together. A Replace All operation can be undone in one step.

Use **Save to New File…** if you need a separate copy. If the original file changes on disk while you are editing, review the conflict before saving over it. Opening another workspace leaves existing tabs attached to their original files.

## Recover unsaved edits

Nishi journals unsaved edits locally and reopens them as drafts on the next launch. A tab may show a disk conflict if its original file changed externally. Review the disk file and the recovered draft before deciding what to save.

## Language servers

Open a saved file and choose **Connect or Disconnect Language Server** from the workbench menu. The status bar reports the connection and diagnostic counts. Choose **Show Hover Documentation** with the caret on a symbol. Use **Go to Definition**, **Go to Declaration**, or **Find References** when the server supports those commands. Each document has its own connection, shared by its split views.

Install your server separately. Nishi detects a matching executable on `PATH`. Set an absolute executable path and arguments per language in `~/.nishi/language-servers.json`, or in `.nishi/language-servers.json` in the workspace root. Workspace launch commands require confirmation.

```json
{
  "python": ["/opt/python-tools/bin/pyright-langserver", "--stdio"]
}
```

## Integrated terminal

Click **Open Terminal** in the activity bar, choose **Toggle Terminal** from the Nishi menu, or press Ctrl plus backtick (Cmd plus backtick on macOS). Press **F6** to move focus between the terminal grid and toolbar. The first session starts in the open workspace, or your home directory if no folder is open. The profile list shows detected Bash, Zsh, Fish, PowerShell, Windows PowerShell, and Command Prompt installations. Select **Stop**, choose a shell, and select **Start** to switch.

The terminal stays active when hidden. The text uses the theme’s monospace font and the editor font size. The terminal shares the editor’s background, and its default text, 16-color ANSI palette, links, selection, and search highlights update when you switch themes. Explicit RGB and extended ANSI colors stay as supplied by the shell. As the window changes size, Nishi updates the shell’s row and column counts.

## Source Control

Install Git and make sure it is on `PATH`. Select the branch icon in the activity bar. Open a repository, initialize the current folder, or clone into an empty folder. Click a changed file to review its diff. Stage the changes you want, enter a commit message, and select **Commit**.

## Color themes

Open **Editor Settings → Theme…** or choose **Color Theme…** from the workbench menu. Edit color and font values to preview them live. Use **Reset Preview** to restore the selected theme or **Save as New Theme** to keep your edits. **Night** is the default dark theme. **Day** is the built-in light theme. Nishi applies your selection to the open workbench and remembers it across launches.

To add a custom theme, place a UTF-8 `.properties` file in `~/.nishi/themes/` and restart Nishi. Give the file a unique lowercase `id` and a display `name`. Omitted tokens inherit Night. Colors use `#RRGGBB`.

```properties
id=violet
name=Violet
primary=#B39DFF
focus=#B39DFF
font-mono=JetBrains Mono
syntax.keyword=#E0BEFF
```

[See all supported theme tokens](https://github.com/AurielSolaris/Nishi#themes).

Use the **Site theme** selector in the website’s title bar to switch between Night and Day here. The site remembers your choice in your browser.

## Windows shortcuts

| Shortcut | Action |
| --- | --- |
| `Ctrl+O` / `Ctrl+Shift+O` | Open file / open folder |
| `Ctrl+N` / `Ctrl+S` | New buffer / save |
| `Ctrl+F` / `Ctrl+H` | Find / replace |
| `Ctrl+Shift+T` | Open the theme page |
| `Ctrl+Shift+L` | Select language mode |
| `Ctrl+Shift+K` | Connect or disconnect the language server |
| `Ctrl+Shift+I` | Show hover documentation |
| `Ctrl+\` | Toggle split view |
| `` Ctrl+` `` | Toggle integrated terminal |
| `Ctrl+B` / `Ctrl+,` | Toggle explorer / editor settings |
