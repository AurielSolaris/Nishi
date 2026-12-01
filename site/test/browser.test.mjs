import assert from 'node:assert/strict';
import { mkdir } from 'node:fs/promises';
import { after, before, test } from 'node:test';
import { createRequire } from 'node:module';
import { setTimeout as delay } from 'node:timers/promises';
import { preview } from 'astro';
import { chromium } from 'playwright-core';
import { pages } from '../src/pages.ts';

const require = createRequire(import.meta.url);
let server;
let browser;
let origin;

before(async () => {
  if (process.env.SITE_PREVIEW_ORIGIN) {
    origin = process.env.SITE_PREVIEW_ORIGIN;
  } else {
    server = await preview({ server: { host: '127.0.0.1', port: 49237 } });
    origin = `http://127.0.0.1:${server.port}`;
  }
  browser = await chromium.launch(process.env.BROWSER_EXECUTABLE
    ? { executablePath: process.env.BROWSER_EXECUTABLE }
    : { channel: 'msedge' });
});

after(async () => {
  await browser?.close();
  await server?.stop();
});

test('deep links, refresh, back, forward and real 404 without JavaScript', async () => {
  const context = await browser.newContext({ javaScriptEnabled: false, viewport: { width: 1440, height: 950 } });
  try {
    const page = await context.newPage();
    for (const entry of pages) {
      assert.equal((await page.goto(origin + entry.route)).status(), 200, entry.route);
      assert.equal((await page.reload()).status(), 200, entry.route);
      assert.equal(await page.locator('main h1').count(), 1);
      for (const label of ['File explorer']) {
        const active = page.getByRole('navigation', { name: label }).locator('[aria-current="page"]');
        assert.equal(await active.getAttribute('href'), entry.route);
      }
    }
    await page.goto(origin);
    await page.getByRole('link', { name: 'Read the docs' }).click();
    await page.getByRole('link', { name: 'download.sh' }).first().click();
    assert.equal(new URL(page.url()).pathname, '/download/');
    await page.goBack();
    assert.equal(new URL(page.url()).pathname, '/docs/');
    await page.goForward();
    assert.equal(new URL(page.url()).pathname, '/download/');
    const [newTab] = await Promise.all([
      context.waitForEvent('page'),
      page.getByRole('navigation', { name: 'File explorer' }).getByText('docs.md').click({ modifiers: ['ControlOrMeta'] }),
    ]);
    await newTab.waitForURL(origin + '/docs/');
    assert.equal(await newTab.locator('main h1').innerText(), 'Documentation');

    assert.equal((await page.goto(origin + '/does-not-exist/')).status(), 404);
    assert.equal(await page.locator('h1').innerText(), 'File not found');
    assert.equal((await page.goto(origin + '/.env.local')).status(), 404);
    assert.equal((await page.goto(origin + '/.git/config')).status(), 404);
  } finally {
    await context.close();
  }
});

test('Quick Access remembers visits, supports native shortcuts and can close the active entry', async () => {
  const context = await browser.newContext({ viewport: { width: 1440, height: 950 } });
  try {
    const page = await context.newPage();
    const quick = page.getByRole('navigation', { name: 'Quick Access' });
    await page.goto(origin);
    await quick.getByRole('link', { name: 'home.kt' }).waitFor();
    assert.deepEqual(await quick.getByRole('link').allTextContents().then((names) => names.map((name) => name.trim())), ['home.kt']);
    const sidebar = page.getByRole('navigation', { name: 'File explorer' });
    assert.equal(await sidebar.getByRole('link').count(), pages.length);
    await sidebar.getByRole('link', { name: 'docs.md' }).click();
    await quick.getByRole('link', { name: 'docs.md' }).waitFor();
    assert.equal(await quick.locator('[aria-current]').getAttribute('href'), '/docs/');
    await quick.getByRole('button', { name: 'Remove docs.md from Quick Access' }).press('Enter');
    assert.equal(new URL(page.url()).pathname, '/docs/');
    assert.equal(await quick.getByRole('link', { name: 'docs.md' }).count(), 0);
    assert.equal(await page.evaluate(() => document.activeElement.getAttribute('aria-label')), 'Remove home.kt from Quick Access');
    await quick.getByRole('link', { name: 'home.kt' }).click();
    await page.reload();
    assert.equal(await quick.getByRole('link').count(), 1);
    await sidebar.getByRole('link', { name: 'docs.md' }).click();
    await quick.getByRole('link', { name: 'docs.md' }).waitFor();
    assert.equal(await quick.getByRole('link').count(), 2);
  } finally {
    await context.close();
  }
});

test('theme selection works on phones and persists across pages, reloads, and back navigation', async () => {
  const context = await browser.newContext({ viewport: { width: 320, height: 840 } });
  try {
    const page = await context.newPage();
    await page.goto(origin);
    const selector = page.getByRole('combobox', { name: 'Site theme' });
    const scheme = () => page.locator('html').evaluate((root) => getComputedStyle(root).colorScheme);
    assert.equal(await selector.inputValue(), 'night');
    assert.equal(await scheme(), 'dark');
    await selector.selectOption('day');
    assert.equal(await scheme(), 'light');
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await page.getByRole('link', { name: 'Read the docs' }).click();
    assert.equal(await selector.inputValue(), 'day');
    await page.reload();
    assert.equal(await scheme(), 'light');
    await selector.selectOption('night');
    await page.goBack();
    await page.waitForFunction(() => document.querySelector('#site-theme').value === 'night');
    assert.equal(await selector.inputValue(), 'night');
    assert.equal(await scheme(), 'dark');
  } finally {
    await context.close();
  }
});

test('theme selection can still change the page when browser storage is blocked', async () => {
  const context = await browser.newContext();
  try {
    await context.addInitScript(() => {
      Object.defineProperty(window, 'localStorage', { get() { throw new DOMException('Blocked', 'SecurityError'); } });
    });
    const page = await context.newPage();
    await page.goto(origin);
    await page.getByRole('combobox', { name: 'Site theme' }).selectOption('day');
    assert.equal(await page.locator('html').getAttribute('data-theme'), 'day');
  } finally {
    await context.close();
  }
});

test('the site renders with its bundled UI and code fonts', async () => {
  const page = await browser.newPage();
  try {
    await page.goto(origin + '/docs/');
    const fonts = await page.evaluate(async () => {
      await document.fonts.ready;
      return {
        body: getComputedStyle(document.body).fontFamily,
        code: getComputedStyle(document.querySelector('pre code')).fontFamily,
        loaded: [...document.fonts].filter((face) => face.status === 'loaded').map((face) => face.family),
      };
    });
    assert.match(fonts.body, /^"Open Sans Variable"/);
    assert.match(fonts.code, /^"JetBrains Mono Variable"/);
    for (const name of ['Open Sans Variable', 'JetBrains Mono Variable']) {
      assert.ok(fonts.loaded.some((family) => family.replaceAll('"', '') === name), name);
    }
  } finally {
    await page.close();
  }
});

for (const width of [320, 768, 1440]) {
  test(`responsive layout, keyboard controls and reduced motion at ${width}px`, async () => {
    const context = await browser.newContext({
      javaScriptEnabled: false, reducedMotion: 'reduce', viewport: { width, height: 940 },
    });
    try {
      const page = await context.newPage();
      await page.goto(origin);
      await page.keyboard.press('Tab');
      assert.equal(await page.evaluate(() => document.activeElement.textContent), 'Skip to content');
      const skip = page.getByRole('link', { name: 'Skip to content' });
      assert.equal(await skip.evaluate((link) => getComputedStyle(link).outlineStyle), 'solid');
      await page.keyboard.press('Enter');
      assert.equal(await page.evaluate(() => document.activeElement.id), 'main-content');

      const menu = page.locator('.mobile-explorer summary');
      if (width <= 768) {
        assert.ok(await menu.isVisible());
        assert.equal(await page.getByRole('navigation', { name: 'File explorer' }).count(), 0);
        await menu.focus();
        await page.keyboard.press('Space');
        assert.equal(await page.getByRole('navigation', { name: 'File explorer' }).count(), 1);
        await page.getByRole('link', { name: 'features.json' }).press('Enter');
        assert.equal(new URL(page.url()).pathname, '/features/');
        assert.equal(await page.locator('.mobile-explorer').getAttribute('open'), null);
      } else {
        assert.ok(!(await menu.isVisible()));
        assert.ok(await page.getByRole('navigation', { name: 'File explorer' }).isVisible());
      }

      for (const entry of pages) {
        await page.goto(origin + entry.route);
        assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), entry.route);
        const active = page.locator('.desktop-explorer [aria-current]');
        assert.equal(await active.evaluate((link) => getComputedStyle(link).transitionDuration), '0s');
        assert.ok(!(await page.getByRole('navigation', { name: 'Quick Access' }).isVisible()));
      }

      await page.goto(origin + '/benchmarks/');
      const region = page.getByRole('region', { name: 'Scrollable table' }).first();
      assert.ok(await region.isVisible());
      if (width === 320) {
        assert.ok(await region.evaluate((node) => node.scrollWidth > node.clientWidth));
        await region.focus();
        assert.ok(await region.evaluate((node) => document.activeElement === node));
        await page.keyboard.press('ArrowRight');
        for (let attempt = 0; attempt < 10 && await region.evaluate((node) => !node.scrollLeft); attempt++) {
          await delay(50);
        }
        assert.ok(await region.evaluate((node) => node.scrollLeft > 0));
      }
      if (process.env.SITE_TEST_SCREENSHOTS) {
        await mkdir('.test-output', { recursive: true });
        await page.goto(origin);
        await page.locator('img[alt*="workbench"]').evaluate((image) => image.decode());
        await page.screenshot({ path: `.test-output/home-${width}.png` });
      }
    } finally {
      await context.close();
    }
  });
}

for (const theme of ['night', 'day']) test(`automated accessibility audit for ${theme} and the open mobile explorer`, async () => {
  const page = await browser.newPage({ viewport: { width: 768, height: 900 } });
  try {
    for (const route of [...pages.map((entry) => entry.route), '/does-not-exist/']) {
      await page.goto(origin + route);
      await page.getByRole('combobox', { name: 'Site theme' }).selectOption(theme);
      await page.locator('.mobile-explorer summary').click();
      await page.addScriptTag({ path: require.resolve('axe-core/axe.min.js') });
      const violations = await page.evaluate(async () => {
        const results = await window.axe.run({ runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'] } });
        return results.violations.map(({ id, nodes }) => ({ id, targets: nodes.map(({ target }) => target) }));
      });
      assert.deepEqual(violations, [], route);
    }
  } finally {
    await page.close();
  }
});
