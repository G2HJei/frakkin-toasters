// Renders public/logo-512.png, the installed app's icon (manifest.webmanifest): node scripts/app-icon.mjs. Chrome offers
// the install only with one of 512 px. Android cuts it to its own shape, at most down to a circle of 80% of its width,
// which the helmet stays inside.
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { chromium } from '@playwright/test';

const SIZE = 512;
const HELMET = 370;
const publicDir = new URL('../public/', import.meta.url);

const logo = (await readFile(new URL('logo.svg', publicDir))).toString('base64');

const browser = await chromium.launch();
try {
  const page = await browser.newPage({ viewport: { width: SIZE, height: SIZE } });
  await page.setContent(`<body style="margin:0;height:100vh;display:grid;place-items:center;background:#000">
    <img width="${HELMET}" height="${HELMET}" src="data:image/svg+xml;base64,${logo}" alt=""></body>`);
  const out = fileURLToPath(new URL('logo-512.png', publicDir));
  await page.screenshot({ path: out });
  console.log(`Wrote ${out}`);
} finally {
  await browser.close();
}
