// Renders each <section class="poster"> in posters.html to out/<id>.png at
// 1080x1350 (Instagram 4:5). Usage: node render.mjs
// Uses the Playwright that ships with the global @playwright/mcp install;
// set PLAYWRIGHT=<path to playwright package> to use another one.
import { createRequire } from "node:module";
import { fileURLToPath, pathToFileURL } from "node:url";
import path from "node:path";
import fs from "node:fs";

const here = path.dirname(fileURLToPath(import.meta.url));
const require = createRequire(import.meta.url);
const pwPath =
  process.env.PLAYWRIGHT ??
  path.join(process.env.APPDATA ?? "", "npm", "node_modules", "@playwright", "mcp", "node_modules", "playwright");
const { chromium } = require(pwPath);

const out = path.join(here, "out");
fs.mkdirSync(out, { recursive: true });

// Your installed Chrome, so nothing extra has to be downloaded.
const browser = await chromium.launch({ channel: process.env.BROWSER ?? "chrome" });
const page = await browser.newPage({ viewport: { width: 1200, height: 1500 }, deviceScaleFactor: 1 });
await page.goto(pathToFileURL(path.join(here, "posters.html")).href);
await page.evaluate(() => document.fonts.ready);
const ids = await page.$$eval("section.poster", (els) => els.map((e) => e.id));
for (const [i, id] of ids.entries()) {
  const file = path.join(out, `velmora-0.8.0-${i + 1}-${id}.png`);
  await page.locator(`#${id}`).screenshot({ path: file });
  console.log("wrote", path.relative(here, file));
}
await browser.close();
