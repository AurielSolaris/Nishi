export interface WorkbenchPage {
  filename: string;
  route: string;
  title: string;
  description: string;
  icon: string;
  language: string;
  content: string;
  order: number;
}

export const repository = 'https://github.com/AurielSolaris/Nishi';

export const pages = [
  { filename: 'home.kt', route: '/', title: 'Nishi — Desktop code editor', description: 'Discover Nishi, an Atom-inspired desktop code editor built with Kotlin. Explore split editing, TextMate highlighting, local recovery, and release plans.', icon: 'file-code', language: 'Kotlin', content: 'home.kt.md', order: 1 },
  { filename: 'features.json', route: '/features/', title: 'Editor features', description: 'Explore Nishi’s split views, find and replace, syntax highlighting, local language servers, theme editor, and conflict-aware saves.', icon: 'file-json', language: 'JSON', content: 'features.json.md', order: 2 },
  { filename: 'docs.md', route: '/docs/', title: 'Documentation', description: 'Learn how to open workspaces, use keyboard shortcuts, configure local language servers, recover drafts, and customize themes in Nishi.', icon: 'book-open', language: 'Markdown', content: 'docs.md.md', order: 3 },
  { filename: 'download.sh', route: '/download/', title: 'Download and source setup', description: 'See Nishi’s Q2 2027 binary release target, JDK requirements, Gradle launch commands, and steps to build a local distribution.', icon: 'terminal', language: 'Shell Script', content: 'download.sh.md', order: 4 },
  { filename: 'benchmarks.csv', route: '/benchmarks/', title: 'Benchmarks', description: 'Read how Nishi plans to measure cold startup, warm startup, and process-tree memory, and see which figures are still pending.', icon: 'file-text', language: 'CSV', content: 'benchmarks.csv.md', order: 5 },
  { filename: 'roadmap.yaml', route: '/roadmap/', title: 'Roadmap', description: 'Check what ships in the Kotlin workbench, what is planned next, and when downloadable Nishi binaries are expected.', icon: 'file-cog', language: 'YAML', content: 'roadmap.yaml.md', order: 6 },
  { filename: 'changelog.log', route: '/changelog/', title: 'Changelog', description: 'Follow Nishi’s move from Bun and Electrobun to Kotlin/JVM and find the changes that added themes, Compose controls, and language servers.', icon: 'file-text', language: 'Log', content: 'changelog.log.md', order: 7 },
  { filename: 'extensions.lua', route: '/extensions/', title: 'Extensions', description: 'Learn what Nishi supports today through built-in grammars and themes, and where to follow plans for a Lua extension API.', icon: 'file-code', language: 'Lua', content: 'extensions.lua.md', order: 8 },
  { filename: 'privacy.env.local', route: '/privacy/', title: 'Privacy', description: 'Learn how Nishi uses browser storage for Quick Access and how the desktop editor handles local files, draft recovery, and language servers.', icon: 'file-lock', language: 'Environment', content: 'privacy.env.local.md', order: 9 },
  { filename: 'LICENSE', route: '/license/', title: 'Licensing', description: 'Find Nishi’s Apache-2.0 and MIT license terms, source notices, and attributions for bundled grammars, icons, and website fonts.', icon: 'file-text', language: 'Plain Text', content: 'LICENSE.md', order: 10 },
  { filename: 'CONTRIBUTING.md', route: '/contributing/', title: 'Contributing', description: 'Find Nishi’s module layout, how to report a reproducible bug, and which Gradle or Bun checks to run before opening a pull request.', icon: 'book-open', language: 'Markdown', content: 'CONTRIBUTING.md.md', order: 11 },
] satisfies WorkbenchPage[];

export const errorPage: WorkbenchPage = {
  filename: '404.err', route: '/404.html', title: 'File not found', description: 'This page is unavailable. Browse the Nishi explorer to find what you need.', icon: 'file', language: 'Plain Text', content: '404.err.md', order: 12,
};
