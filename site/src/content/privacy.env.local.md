# Privacy

## Website

The website serves static pages and local assets. It includes no analytics, third-party trackers, or cookies. Quick Access keeps a list of visited Nishi pages in local browser storage. Removing a shortcut updates that list. The site also stores your Night or Day theme preference locally. It never transmits either setting. You can also clear it by deleting local site data in your browser. A hosting provider may keep ordinary request logs. The repository, source, release, and issue links take you to GitHub, where GitHub’s own policies apply.

`privacy.env.local` is the display name for this public document.

## Desktop editor

Nishi reads the files and folders you open and writes files when you save. Draft recovery stores unsaved text in the local journal at `~/.nishi/kotlin-journal/`, which can contain sensitive buffer contents. Treat this folder as you would your source files and use your operating system’s normal controls to protect access to your account and disk.

Language-server detection inspects the local environment and project paths to find a suitable command. When you connect a language server, Nishi sends the document text, file URI, and project root to the local process. The server’s own settings and privacy policy determine how it handles that data. The checked-in Gradle wrapper may download build dependencies when you build or run from source.
