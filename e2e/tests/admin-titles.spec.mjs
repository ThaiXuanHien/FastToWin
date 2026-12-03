import { test, expect, login } from '../support/admin-fixture.mjs';

const base = '/admin/api/titles';
const builtIn = [
  ['title_rookie', 'Tân binh', 'Rookie'], ['title_champion', 'NHÀ VÔ ĐỊCH', 'CHAMPION'], ['title_speed', 'Tốc độ tia chớp', 'Lightning speed'],
  ['title_diligent', 'Danh hiệu Chuyên cần', 'Title: Diligent'], ['title_first_battle', 'Khai Chiến', 'First Battle'], ['title_godspeed', 'Thần Tốc', 'Godspeed'],
  ['title_undefeated', 'Bất Bại', 'Undefeated'], ['title_master', 'Cao Thủ', 'Master'],
].map(([id, nameVi, nameEn]) => ({ builtIn: true, definition: { id, nameVi, nameEn } }));

function install(fixture) {
  const titles = [{ builtIn: false, definition: { id: 'title_noel_2026', nameVi: 'Noel 2026', nameEn: 'Noel 2026' } }, ...builtIn];
  fixture.handlers.set(base, (call, send) => {
    if (call.method === 'GET') send(200, titles);
    else { titles.splice(1, 0, { builtIn: false, definition: call.body.title ?? call.body }); send(200, {}); }
    return true;
  });
  return titles;
}

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
}

test('titles page lists admin and built-in titles as chips; desktop and 360dp captures', async ({ page, fixture }, testInfo) => {
  install(fixture);
  await login(page, fixture);
  await page.getByRole('button', { name: 'Danh hiệu', exact: true }).click();
  const custom = page.locator('.title-row');
  await expect(custom).toHaveCount(1);
  await expect(custom.locator('.title-chip')).toHaveText('Noel 2026');
  await expect(custom).toContainText('title_noel_2026');
  await expect(page.locator('.title-card')).toHaveCount(builtIn.length);
  await expect(page.locator('.title-count')).toHaveText(['1', String(builtIn.length)]);

  // The edit button keeps its own width next to the names, never a full-width bar on desktop.
  const edit = page.getByRole('button', { name: 'Sửa Noel 2026' });
  const [row, button] = await Promise.all([custom.boundingBox(), edit.boundingBox()]);
  expect(button.width).toBeLessThan(row.width / 3);
  expect(button.height).toBeGreaterThanOrEqual(44);
  // Names stay on one line at desktop width instead of wrapping letter by letter.
  const chip = await custom.locator('.title-chip').boundingBox();
  expect(chip.height).toBeLessThan(40);
  await page.screenshot({ path: testInfo.outputPath('titles-1440.png'), fullPage: true });

  await page.setViewportSize({ width: 360, height: 800 });
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('titles-360.png'), fullPage: true });

  await edit.click();
  await expect(page.getByRole('dialog')).toBeVisible();
});
