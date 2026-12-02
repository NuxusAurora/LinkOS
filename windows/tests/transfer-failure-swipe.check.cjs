// Run against the isolated Vite fixture with the desktop UI test ticket.
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');

(async () => {
  const browser = await chromium.launch({ headless: true,
    ...(process.env.LINKOS_BROWSER ? { executablePath: process.env.LINKOS_BROWSER } : {}) });
  try {
    const page = await browser.newPage({ viewport: { width: 960, height: 720 } });
    const errors = [];
    page.on('pageerror', error => errors.push(String(error)));
    await page.goto(`${process.env.LINKOS_UI_URL || 'http://127.0.0.1:5194'}/tests/transfer-preview.html`);
    const island = page.locator('.transfer-island');
    const phase = async value => {
      await page.locator('#phase').selectOption(value);
      if (value === 'idle') await island.waitFor({ state: 'hidden' });
      else await page.waitForFunction(p => {
        const entry = document.querySelector('.transfer-island');
        return !entry.hidden && entry.dataset.phase === p;
      }, value);
    };
    const swipe = async distance => {
      const box = await island.boundingBox();
      const x = box.x + box.width / 2, y = box.y + 24;
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x + distance, y, { steps: 8 });
      await page.mouse.up();
    };
    for (const [distance, motion] of [[-160, 'no-preference'], [160, 'reduce']]) {
      await page.emulateMedia({ reducedMotion: motion });
      await phase('failed');
      await swipe(32);
      await page.waitForFunction(() => !document.querySelector('.transfer-island').getAnimations().length);
      assert.equal(await island.getAttribute('data-expanded'), 'true');
      await swipe(distance);
      await island.waitFor({ state: 'hidden' });
      await page.waitForTimeout(600); // Includes the next transfer_status polling tick.
      assert.equal(await island.isHidden(), true);
      assert.equal(await page.locator('.history-state').innerText(), '未完成');
      assert.equal(await page.locator('#action').innerText(), '没有执行动作');
      await page.waitForFunction(() => getComputedStyle(document.querySelector('#app')).paddingTop === '0px');
      await phase('transferring');
      await swipe(distance);
      assert.equal(await island.isVisible(), true);
      await phase('idle');
    }
    await phase('failed');
    await island.locator('.island-toggle').focus();
    await page.keyboard.press('Escape');
    await island.waitFor({ state: 'hidden' });
    assert.deepEqual(errors, []);
    console.log('transfer failures: left/right dismissal, short drag, reduced motion, polling, active transfers, keyboard and history passed');
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
