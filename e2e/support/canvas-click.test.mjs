import test from 'node:test';
import assert from 'node:assert/strict';
import { chromium, selectors } from 'playwright';
import { click, sameSpot } from './game.mjs';

// Model the CI trace where selector resolution takes longer than 500 ms.
await selectors.register('delayed', () => ({
  query(root, selector) {
    const until = performance.now() + 650;
    while (performance.now() < until) { /* Simulate a busy browser main thread. */ }
    return root.querySelector(selector);
  },
  queryAll(root, selector) {
    const until = performance.now() + 650;
    while (performance.now() < until) { /* Simulate a busy browser main thread. */ }
    return [...root.querySelectorAll(selector)];
  },
}));

test('canvas click reaches an attached checkbox when selector resolution exceeds 500 ms', async () => {
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({ viewport: { width: 1280, height: 900 } });
    await page.setContent(`
      <div id="arcade_dialog" style="position:absolute;left:430px;top:238px;width:420px;height:425px">
        <button id="agreement" role="checkbox" aria-checked="false"
          style="position:absolute;left:18px;top:232px;width:384px;height:48px"
          onclick="this.setAttribute('aria-checked', 'true')">Agree</button>
      </div>
    `);
    await click(page, page.locator('delayed=#agreement'));
    assert.equal(await page.locator('#agreement').getAttribute('aria-checked'), 'true');
  } finally {
    await browser.close();
  }
});

test('canvas click reaches a hero button that "breathes" around its centre', async () => {
  // Hero CTAs such as SẴN SÀNG scale 1 → 1.035 every 0.9 s (ArcadeActionButton `hero`). The box
  // of a wide button changes by ~14 px while its centre, where we click, does not move.
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({ viewport: { width: 430, height: 932 } });
    await page.setContent(`
      <style>
        @keyframes breathe { from { transform: scale(1); } to { transform: scale(1.035); } }
        #ready { animation: breathe 0.9s cubic-bezier(0.4, 0, 0.2, 1) infinite alternate; }
      </style>
      <button id="ready" style="position:absolute;left:10px;top:752px;width:410px;height:70px"
        onclick="this.dataset.clicked = 'yes'">SẴN SÀNG</button>
    `);
    await click(page, page.locator('#ready'));
    assert.equal(await page.locator('#ready').getAttribute('data-clicked'), 'yes');
  } finally {
    await browser.close();
  }
});

test('sameSpot tolerates a breathing button but not a scroll or layout move', () => {
  // Values from the CI trace of SẴN SÀNG: same 398 px width, x shifting 9–16 px.
  const box = { x: 9.125, y: 752.77, width: 398, height: 71 };
  assert.equal(sameSpot(box, { ...box, x: 15.9, y: 753.97 }), true);
  assert.equal(sameSpot(box, { x: 2, y: 751, width: 412, height: 73.5 }), true);
  assert.equal(sameSpot(box, { ...box, y: box.y + 40 }), false);
  assert.equal(sameSpot(box, { ...box, x: box.x + 30 }), false);
  assert.equal(sameSpot({ x: 0, y: 0, width: 20, height: 20 }, { x: 2, y: 0, width: 20, height: 20 }), false);
});
