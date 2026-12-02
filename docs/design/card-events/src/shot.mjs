// Chụp ảnh trang HTML bằng Chrome headless qua DevTools Protocol (không cần thư viện ngoài).
// node shot.mjs jobs.json   — jobs: [{ url, width, height?, scale?, out, transparent?, selector? }]
// Không có height: chụp toàn bộ chiều cao trang. selector: chỉ chụp phần tử đó.
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const CHROME = process.env.CHROME ?? 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PORT = 9300 + Math.floor(Math.random() * 500);
const jobs = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'ftw-shot-'));
const chrome = spawn(CHROME, ['--headless=new', '--disable-gpu', '--hide-scrollbars', `--remote-debugging-port=${PORT}`,
  `--user-data-dir=${profile}`, '--no-first-run', 'about:blank'], { stdio: 'ignore' });

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let ws, seq = 0;
const pending = new Map();
const waiters = [];
function send(method, params = {}, sessionId) {
  const id = ++seq;
  ws.send(JSON.stringify({ id, method, params, sessionId }));
  return new Promise((res, rej) => pending.set(id, { res, rej }));
}
function once(method) { return new Promise((res) => waiters.push({ method, res })); }

try {
  let info;
  for (let i = 0; i < 50 && !info; i++) {
    try { info = await (await fetch(`http://127.0.0.1:${PORT}/json/version`)).json(); } catch { await sleep(200); }
  }
  ws = new WebSocket(info.webSocketDebuggerUrl);
  await new Promise((r) => ws.addEventListener('open', r));
  ws.addEventListener('message', (ev) => {
    const msg = JSON.parse(ev.data);
    if (msg.id && pending.has(msg.id)) {
      const p = pending.get(msg.id); pending.delete(msg.id);
      msg.error ? p.rej(new Error(JSON.stringify(msg.error))) : p.res(msg.result);
    } else if (msg.method) {
      const i = waiters.findIndex((w) => w.method === msg.method);
      if (i >= 0) waiters.splice(i, 1)[0].res(msg.params);
    }
  });
  const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
  const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
  const s = (m, p) => send(m, p, sessionId);
  await s('Page.enable');
  for (const job of jobs) {
    const scale = job.scale ?? 2;
    await s('Emulation.setDeviceMetricsOverride', { width: job.width, height: job.height ?? 900, deviceScaleFactor: scale, mobile: false });
    await s('Emulation.setDefaultBackgroundColorOverride', job.transparent ? { color: { r: 0, g: 0, b: 0, a: 0 } } : {});
    const loaded = once('Page.loadEventFired');
    await s('Page.navigate', { url: job.url });
    await loaded;
    await s('Runtime.evaluate', { expression: 'document.fonts.ready.then(() => 1)', awaitPromise: true });
    await sleep(job.wait ?? 400);
    let clip;
    if (job.selector) {
      const r = await s('Runtime.evaluate', { returnByValue: true, expression:
        `(() => { const b = document.querySelector(${JSON.stringify(job.selector)}).getBoundingClientRect(); return { x: b.x, y: b.y + scrollY, width: b.width, height: b.height }; })()` });
      clip = { ...r.result.value, scale: 1 };
    }
    if (!job.height) {
      const h = await s('Runtime.evaluate', { returnByValue: true, expression: 'Math.ceil(document.documentElement.scrollHeight)' });
      await s('Emulation.setDeviceMetricsOverride', { width: job.width, height: h.result.value, deviceScaleFactor: scale, mobile: false });
      await sleep(150);
    }
    const shot = await s('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true, ...(clip ? { clip } : {}) });
    fs.mkdirSync(path.dirname(job.out), { recursive: true });
    fs.writeFileSync(job.out, Buffer.from(shot.data, 'base64'));
    console.log(`${job.out}  ${(fs.statSync(job.out).size / 1024).toFixed(0)} KB`);
  }
} finally {
  ws?.close();
  chrome.kill();
  await sleep(300);
  try { fs.rmSync(profile, { recursive: true, force: true }); } catch {}
}
