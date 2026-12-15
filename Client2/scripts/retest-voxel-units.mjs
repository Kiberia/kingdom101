/**
 * Kingdom101 Client2 voxel unit visibility retest (headed Chrome).
 */
import { chromium } from 'playwright-core';
import fs from 'fs';
import path from 'path';

const ARTIFACTS = process.env.ARTIFACTS_DIR || '/opt/cursor/artifacts';
const CLIENT_URL = process.env.CLIENT_URL || 'http://127.0.0.1:5173/';
const SERVER_URL = process.env.SERVER_URL || 'http://127.0.0.1:8080';

fs.mkdirSync(ARTIFACTS, { recursive: true });

const relevantLine = (text) =>
  /UnitActor|WebGL|three|THREE|voxel|WebGLRenderingContext/i.test(text);

/** @type {string[]} */
const consoleLines = [];
/** @type {string[]} */
const pageErrors = [];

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

const videoName = `voxel_units_battlefield_${Date.now()}.webm`;
const context = await browser.newContext({
  viewport: { width: 1400, height: 900 },
  recordVideo: { dir: ARTIFACTS, size: { width: 1400, height: 900 } },
  locale: 'ru-RU',
});

const page = await context.newPage();

page.on('console', (msg) => {
  const text = msg.text();
  const type = msg.type();
  if (type === 'error') consoleLines.push(`[error] ${text}`);
  else if (type === 'warning' && relevantLine(text)) consoleLines.push(`[warning] ${text}`);
});

page.on('pageerror', (err) => {
  const msg = err?.message || String(err);
  pageErrors.push(msg);
  if (relevantLine(msg)) consoleLines.push(`[pageerror] ${msg}`);
});

const cdp = await context.newCDPSession(page);
await cdp.send('Network.enable');
await cdp.send('Network.clearBrowserCache');
await cdp.send('Network.setCacheDisabled', { cacheDisabled: true });

const bust = `${CLIENT_URL}${CLIENT_URL.includes('?') ? '&' : '?'}_cb=${Date.now()}`;
await page.goto(bust, { waitUntil: 'load', timeout: 60_000 });
await page.waitForSelector('#btn-bot', { state: 'visible', timeout: 30_000 });
await page.keyboard.press('Control+Shift+R');
await page.waitForSelector('#btn-bot', { state: 'visible', timeout: 30_000 });
await page.waitForTimeout(800);
await page.fill('#server-url-input', SERVER_URL);
await page.click('#btn-bot');

await page.waitForSelector('#hand-list .play-btn:not([disabled])', { timeout: 90_000 });

const played = await page.evaluate(() => {
  const rows = [...document.querySelectorAll('#hand-list .hand-row')];
  let queenRow = null;
  for (const row of rows) {
    const btn = row.querySelector('.play-btn:not([disabled])');
    if (!btn) continue;
    const title = row.querySelector('.title')?.textContent || '';
    const isQueen = /\bКоролева\b/.test(title);
    if (!isQueen) {
      btn.click();
      return { kind: 'card', title };
    }
    if (!queenRow) queenRow = row;
  }
  if (queenRow) {
    const btn = queenRow.querySelector('.play-btn:not([disabled])');
    const title = queenRow.querySelector('.title')?.textContent || '';
    btn?.click();
    return { kind: 'queen', title };
  }
  return { kind: 'none' };
});

if (played.kind === 'queen') {
  await page.waitForSelector('#color-order.visible button[data-color="red"]', { timeout: 10_000 });
  await page.click('#color-order button[data-color="red"]');
}

await page.waitForFunction(
  () => {
    const el = document.getElementById('player-army');
    const m = el?.textContent?.match(/Армия:\s*(\d+)/);
    return m && Number(m[1]) > 0;
  },
  { timeout: 120_000 },
);

await page.waitForTimeout(6000);

const sceneProbe = await page.evaluate(() => {
  const canvas = document.getElementById('game-canvas');
  /** @type {any} */
  const out = {
    canvasSize: canvas ? { w: canvas.width, h: canvas.height } : null,
    webgl: null,
    blankFrame: null,
  };
  if (!canvas) return out;
  const gl =
    canvas.getContext('webgl2', { preserveDrawingBuffer: true }) ||
    canvas.getContext('webgl', { preserveDrawingBuffer: true });
  if (!gl) {
    out.webgl = 'missing';
    return out;
  }
  out.webgl = gl instanceof WebGL2RenderingContext ? 'webgl2' : 'webgl';
  const w = canvas.width;
  const h = canvas.height;
  const pixels = new Uint8Array(w * h * 4);
  gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, pixels);
  let nonBg = 0;
  let sum = 0;
  const step = 16;
  for (let y = 0; y < h; y += step) {
    for (let x = 0; x < w; x += step) {
      const i = (y * w + x) * 4;
      const r = pixels[i];
      const g = pixels[i + 1];
      const b = pixels[i + 2];
      const a = pixels[i + 3];
      if (a < 10) continue;
      sum += r + g + b;
      if (r + g + b > 40) nonBg++;
    }
  }
  out.blankFrame = nonBg < 50;
  out.sampleNonBg = nonBg;
  out.sampleSum = sum;
  return out;
});

const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const screenshotPath = path.join(ARTIFACTS, `screenshot_voxel_units_field_${stamp}.png`);
const fullUiPath = path.join(ARTIFACTS, `screenshot_full_ui_with_field_${stamp}.png`);
const box = await page.locator('#game-canvas').boundingBox();
if (box) {
  await page.screenshot({ path: screenshotPath, clip: box });
}
await page.screenshot({ path: fullUiPath, fullPage: false });

// ~10s of unit movement for video (after units visible)
await page.waitForTimeout(10_000);

const report = {
  played,
  sceneProbe,
  consoleRelevant: [...new Set([...consoleLines, ...pageErrors.filter(relevantLine)])],
  allConsoleErrors: [...new Set(consoleLines)],
  pageErrors,
  screenshotPath,
  videoPending: videoName,
};

await context.close();
await browser.close();

const videos = fs.readdirSync(ARTIFACTS).filter((f) => f.endsWith('.webm'));
const latestVideo = videos.sort().at(-1);
if (latestVideo) {
  const dest = path.join(ARTIFACTS, `video_units_moving_10s_${stamp}.webm`);
  fs.renameSync(path.join(ARTIFACTS, latestVideo), dest);
  report.videoPath = dest;
  try {
    const { execSync } = await import('node:child_process');
    execSync(
      `ffmpeg -y -sseof -3 -i "${dest}" -vframes 1 "${path.join(ARTIFACTS, 'video_frame_units_end.png')}"`,
      { stdio: 'ignore' },
    );
    report.videoEndFrame = path.join(ARTIFACTS, 'video_frame_units_end.png');
  } catch {
    /* optional */
  }
}

const reportPath = path.join(ARTIFACTS, 'voxel_retest_report.json');
fs.writeFileSync(reportPath, JSON.stringify(report, null, 2));
console.log(JSON.stringify(report, null, 2));