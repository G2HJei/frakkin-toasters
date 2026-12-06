// Renders public/og-image.jpg, the picture a shared link shows (index.html's og:image), at the 1200 x 630 the link
// previews crop to: node scripts/og-image.mjs. The colors and the font are styles.css's.
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { chromium } from '@playwright/test';

const WIDTH = 1200;
const HEIGHT = 630;
const publicDir = new URL('../public/', import.meta.url);

const logo = (await readFile(new URL('logo.svg', publicDir))).toString('base64');

const html = `<!doctype html>
<html>
<head>
<style>
  * { box-sizing: border-box; }
  html, body { margin: 0; }
  body {
    width: ${WIDTH}px;
    height: ${HEIGHT}px;
    overflow: hidden;
    display: grid;
    place-items: center;
    position: relative;
    background: radial-gradient(ellipse at 50% 38%, #18212c 0%, #0d1117 62%);
    font-family: Bahnschrift, 'DIN Alternate', 'Roboto Condensed', 'Arial Narrow', sans-serif;
  }
  .rings {
    position: absolute;
    inset: 0;
    background:
      repeating-radial-gradient(circle at 50% 38%, transparent 0 89px, #4fa3e01f 89px 90px),
      conic-gradient(from 210deg at 50% 38%, #4fa3e026, transparent 40deg, transparent 360deg);
    -webkit-mask-image: radial-gradient(circle at 50% 38%, #000 0, #000 30%, transparent 72%);
    mask-image: radial-gradient(circle at 50% 38%, #000 0, #000 30%, transparent 72%);
  }
  .content {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    margin-top: -18px;
  }
  .logo {
    width: 168px;
    height: 168px;
    filter: drop-shadow(0 0 36px #8fd0ff40);
  }
  h1 {
    margin: 22px 0 18px;
    background: linear-gradient(#f6f8fa 30%, #98a2ad);
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
    font-size: 112px;
    font-weight: 700;
    line-height: 1;
  }
  .tagline {
    margin: 0;
    color: #aeb6c0;
    font-size: 26px;
    font-weight: 600;
    letter-spacing: 0.24em;
    text-transform: uppercase;
  }
  .bar {
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    height: 8px;
    background: #e0a73a;
  }
  .site {
    position: absolute;
    bottom: 34px;
    color: #6d7783;
    font-size: 22px;
    font-weight: 600;
    letter-spacing: 0.12em;
  }
</style>
</head>
<body>
  <div class="rings"></div>
  <div class="content">
    <img class="logo" src="data:image/svg+xml;base64,${logo}" alt="">
    <h1>Frakkin Toasters</h1>
    <p class="tagline">The Battlestar Galactica board game, online</p>
  </div>
  <div class="site">frakkintoasters.com</div>
  <div class="bar"></div>
</body>
</html>`;

const browser = await chromium.launch();
try {
  const page = await browser.newPage({ viewport: { width: WIDTH, height: HEIGHT } });
  await page.setContent(html);
  await page.evaluate(() => document.fonts.ready);
  const out = fileURLToPath(new URL('og-image.jpg', publicDir));
  // a JPEG: WhatsApp shows no picture of over about 300 KB, which the gradients make a PNG
  await page.screenshot({ path: out, type: 'jpeg', quality: 90 });
  console.log(`Wrote ${out}`);
} finally {
  await browser.close();
}
