import { test, expect, login, player, pageOf } from '../support/admin-fixture.mjs';

// Internal test account controls on the player profile (Owner only, CSRF + reason + request ID).
function install(fixture) {
  let current = { ...player, testAccount: false };
  const detail = '/admin/api/users/' + player.id;
  fixture.handlers.set(detail, async (_, send) => { send(200, current); return true; });
  fixture.handlers.set('/admin/api/users', async (_, send) => { send(200, pageOf([current])); return true; });
  fixture.handlers.set(detail + '/test-account', async (call, send) => {
    current = { ...current, testAccount: call.body.enabled }; send(200, current); return true;
  });
  fixture.handlers.set(detail + '/test-pack', async (_, send) => {
    current = { ...current, gold: 1000000, gems: 100000, level: 30 }; send(200, current); return true;
  });
}
const openProfile = async page => {
  await page.getByRole('button', { name: 'Xem người chơi', exact: true }).first().click();
  await expect(page.getByRole('heading', { name: 'Tài khoản test nội bộ' })).toBeVisible();
};

for (const width of [360, 1440]) test(`owner flags a test account and grants the full pack at ${width}`, async ({ page, fixture }) => {
  await page.setViewportSize({ width, height: 900 }); install(fixture); await login(page, fixture); await openProfile(page);
  const panel = page.getByRole('region', { name: 'Tài khoản test nội bộ' });
  await expect(panel.getByText('Đang tắt', { exact: true })).toBeVisible();
  await expect(panel.getByRole('button', { name: 'Cấp gói full' })).toHaveCount(0);

  await panel.getByRole('button', { name: 'Bật tài khoản test' }).click();
  const dialog = page.getByRole('dialog', { name: 'Bật tài khoản test nội bộ' });
  await dialog.getByLabel('Lý do').fill('Owner QA trên production');
  await dialog.getByRole('button', { name: 'Bật tài khoản test' }).click();
  await expect(panel.getByText('Đang bật', { exact: true })).toBeVisible();
  const flag = fixture.calls.find(c => c.route.endsWith('/test-account'));
  expect(flag.method).toBe('POST'); expect(flag.headers['x-admin-csrf']).toBe('fixture-csrf');
  expect(flag.body).toMatchObject({ enabled: true, reason: 'Owner QA trên production' }); expect(flag.body.requestId).toBeTruthy();

  await panel.getByRole('button', { name: 'Cấp gói full' }).click();
  const pack = page.getByRole('dialog', { name: 'Cấp gói full' });
  await expect(pack).toContainText('Không tạo lịch sử trận');
  await pack.getByLabel('Lý do').fill('Mở khóa đủ để test');
  await pack.getByRole('button', { name: 'Cấp gói full' }).click();
  await expect(page.locator('.metric').filter({ has: page.getByText('Vàng', { exact: true }) }).locator('dd')).toHaveText('1.000.000');
  await panel.screenshot({ path: `../.artifacts/admin-test-account/panel-${width}.png` });
  expect(fixture.calls.find(c => c.route.endsWith('/test-pack')).headers['x-admin-csrf']).toBe('fixture-csrf');

  await page.getByRole('button', { name: 'Quay lại danh sách' }).click();
  await expect(page.locator('.badge-test').first()).toHaveText('Tài khoản test');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
});

for (const role of ['OPERATOR', 'SUPPORT']) test(`${role} sees the flag but cannot change it`, async ({ page, fixture }) => {
  install(fixture); fixture.role = role; await login(page, fixture); await openProfile(page);
  const panel = page.getByRole('region', { name: 'Tài khoản test nội bộ' });
  await expect(panel.getByRole('button')).toHaveCount(0);
});
