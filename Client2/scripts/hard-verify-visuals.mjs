/**
 * Hard-verify Client2 battlefield visuals (cache off, headed Chrome).
 */
import { chromium } from 'playwright-core';
import fs from 'fs';
import path from 'path';

const ARTIFACTS = process.env.ARTIFACTS_DIR || '/opt/cursor/artifacts';
const CLIENT_URL = process.env.CLIENT_URL || 'http://127.0.0.1:5173/';
const SERVER_URL = process.env.SERVER_URL || 'http://127.0.0.1:8080';

fs.mkdirSync(ARTIFACTS, { recursive: true });

const stamp = new Date().toISOString().replace(/[:.]/g, '-');

const browser = await chromium.launch({
  headless: false,
  channel: 'chrome',
  args: [
    '--window-size=1400,900',
    '--window-position=0,0',
    '--disable-gpu-sandbox',
    '--enable-unsafe-swiftshader',
    '--use-angle=swiftshader',
    '--ignore-gpu-blocklist',
  ],
});

const context = await browser.newContext({
  viewport: { width: 1400, height: 900 },
  recordVideo: { dir: ARTIFACTS, size: { width: 1400, height: 900 } },
  locale: 'ru-RU',
});

const page = await context.newPage();
const cdp = await context.newCDPSession(page);
await cdp.send('Network.enable');
await cdp.send('Network.clearBrowserCache');
await cdp.send('Network.setCacheDisabled', { cacheDisabled: true });

const bust = `${CLIENT_URL}${CLIENT_URL.includes('?') ? '&' : '?'}_cb=${Date.now()}`;
await page.goto(bust, { waitUntil: 'load', timeout: 60_000 });
await page.keyboard.press('Control+Shift+R');
await page.waitForSelector('#btn-bot', { state: 'visible', timeout: 30_000 });
await page.waitForTimeout(600);
await page.fill('#server-url-input', SERVER_URL);
await page.click('#btn-bot');

await page.waitForSelector('#hand-list .play-btn:not([disabled])', { timeout: 90_000 });
await page.waitForTimeout(2500);

const emptyFieldPath = path.join(ARTIFACTS, `screenshot_empty_field_kings_${stamp}.png`);
const emptyCanvasPath = path.join(ARTIFACTS, `screenshot_empty_canvas_${stamp}.png`);
const box = await page.locator('#game-canvas').boundingBox();
if (box) {
  await page.screenshot({ path: emptyCanvasPath, clip: box });
}
await page.screenshot({ path: emptyFieldPath, fullPage: false });

/** Prefer multi-spawn footman ×8 / legion ×9; avoid queen-as-last when possible. */
const played = await page.evaluate(() => {
  const rows = [...document.querySelectorAll('#hand-list .hand-row')];
  const score = (row) => {
    const title = row.querySelector('.title')?.textContent || '';
    const tags = row.querySelector('.tags')?.textContent || '';
    const unitsM = tags.match(/×(\d+)/);
    const units = unitsM ? Number(unitsM[1]) : 0;
      const isQueen = /\bКоролева\b/.test(title);
    let s = units;
    if (/\bПехотинец\b/.test(title) && units >= 8) s += 100;
    else if (/\bЛегион\b/.test(title) && units >= 9) s += 100;
    else if (units >= 8) s += 40;
    if (isQueen) s -= 50;
    return { s, title, tags, units, isQueen };
  };
  let best = null;
  let bestRow = null;
  for (const row of rows) {
    const btn = row.querySelector('.play-btn:not([disabled])');
    if (!btn) continue;
    const sc = score(row);
    if (!best || sc.s > best.s) {
      best = sc;
      bestRow = row;
    }
  }
  if (!bestRow) return { kind: 'none' };
  const btn = bestRow.querySelector('.play-btn:not([disabled])');
  btn.click();
  return { kind: 'card', ...best };
});

if (played.kind === 'none') {
  throw new Error('No playable card in hand');
}

if (/\bКоролева\b/.test(played.title || '')) {
  await page.waitForSelector('#color-order.visible button[data-color="red"]', { timeout: 10_000 }).catch(() => {});
  const colorBtn = await page.$('#color-order.visible button[data-color="red"]');
  if (colorBtn) await colorBtn.click();
}

await page.waitForFunction(
  () => {
    const el = document.getElementById('player-army');
    const m = el?.textContent?.match(/Армия:\s*(\d+)/);
    return m && Number(m[1]) > 3;
  },
  { timeout: 120_000 },
);

const armyText = await page.locator('#player-army').textContent();
await page.waitForTimeout(3500);

const unitsFieldPath = path.join(ARTIFACTS, `screenshot_units_and_kings_${stamp}.png`);
const unitsCanvasPath = path.join(ARTIFACTS, `screenshot_units_canvas_${stamp}.png`);
if (box) {
  await page.screenshot({ path: unitsCanvasPath, clip: box });
}
await page.screenshot({ path: unitsFieldPath, fullPage: false });

// ~12s marching footage
await page.waitForTimeout(12_000);

const report = {
  stamp,
  played,
  armyText: armyText?.trim(),
  paths: {
    emptyFieldPath,
    emptyCanvasPath,
    unitsFieldPath,
    unitsCanvasPath,
  },
};

await context.close();
await browser.close();

const videos = fs.readdirSync(ARTIFACTS).filter((f) => f.endsWith('.webm'));
const latestVideo = videos.sort().at(-1);
const videoPath = path.join(ARTIFACTS, `video_units_marching_12s_${stamp}.webm`);
if (latestVideo) {
  fs.renameSync(path.join(ARTIFACTS, latestVideo), videoPath);
  report.paths.videoPath = videoPath;
}

const reportPath = path.join(ARTIFACTS, `hard_verify_report_${stamp}.json`);
fs.writeFileSync(reportPath, JSON.stringify(report, null, 2));
console.log(JSON.stringify(report, null, 2));