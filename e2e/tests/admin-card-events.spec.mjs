import { readFile } from 'node:fs/promises';
import { test, expect, login, securityHeaders } from '../support/admin-fixture.mjs';

const artwork = new URL('../../artwork/card-events/noel-2026/', import.meta.url);
const base = '/admin/api/card-events';
const day = 86400000;
const now = Date.parse('2026-12-25T05:00:00Z');
const draftId = '11111111-1111-4111-8111-111111111111';
const liveId = '22222222-2222-4222-8222-222222222222';
const codes = ['noel26_snowman', 'noel26_candy_cane', 'noel26_jingle_bell', 'noel26_gingerbread', 'noel26_stocking', 'noel26_twinkle_tree', 'noel26_reindeer', 'noel26_santa_tia'];
const names = [['Người tuyết tí hon', 'Tiny Snowman'], ['Kẹo gậy sọc', 'Candy Cane'], ['Chuông leng keng', 'Jingle Bell'], ['Bánh gừng vui vẻ', 'Gingerbread Pal'],
  ['Tất quà đỏ', 'Gift Stocking'], ['Cây thông lấp lánh', 'Twinkle Tree'], ['Tuần lộc Tia Chớp', 'Lightning Reindeer'], ['Tia Chớp Noel', 'Santa Lightning']];

function definition(start, overrides = {}) {
  return {
    nameVi: 'Noel 2026', nameEn: 'Christmas 2026', descriptionVi: 'Thu thập 8 thẻ Noel để nhận khung và danh hiệu.', descriptionEn: 'Collect all 8 Christmas cards for a frame and a title.',
    themeVi: 'Noel', themeEn: 'Christmas',
    startsAtEpochMillis: start, endsAtEpochMillis: start + 15 * day, claimEndsAtEpochMillis: start + 18 * day,
    cards: codes.map((code, i) => ({ code, nameVi: names[i][0], nameEn: names[i][1], rarity: i < 5 ? 'COMMON' : i < 7 ? 'RARE' : 'LEGENDARY', weight: i < 5 ? 1630 : i < 7 ? 850 : 150, imageVersion: 3 })),
    milestones: [{ distinctCards: 3, gold: 0, gems: 2, xp: 0 }, { distinctCards: 6, gold: 500, gems: 0, xp: 100 }, { distinctCards: 8, gold: 0, gems: 0, xp: 0, frameId: 'frame_noel_2026', titleId: 'title_noel_2026' }],
    drops: { winChancePercent: 100, drawChancePercent: 50, lossChancePercent: 50, cardsPerMatchDrop: 1, matchTypes: ['CASUAL', 'RANKED'], checkInCards: 1 },
    exchange: { cost: 3, excludedRarities: ['LEGENDARY'] }, accentColor: '#E0473B', bannerVersion: 3, ...overrides,
  };
}
const images = Object.fromEntries([...codes, 'banner'].map(key => [key, 3]));
function view(id, state, phase, editScope, d, extra = {}) {
  return { id, version: 12, state, phase, editScope, definition: d, images, createdAtEpochMillis: now - 9 * day, updatedAtEpochMillis: now - day, publishedAtEpochMillis: state === 'DRAFT' ? null : now - 8 * day, ...extra };
}
const percent = Object.fromEntries(codes.map((code, i) => [code, i < 5 ? 16.3 : i < 7 ? 8.5 : 1.5]));

function install(fixture, overrides = {}) {
  const events = {
    [draftId]: view(draftId, 'DRAFT', null, 'FULL', definition(Date.parse('2027-02-05T17:00:00Z'), { nameVi: 'Tết Đinh Mùi 2027', nameEn: 'Lunar New Year 2027', accentColor: '#C2410C' })),
    [liveId]: view(liveId, 'SCHEDULED', 'ACTIVE', 'SAFE', definition(Date.parse('2026-12-19T17:00:00Z'))),
    ...overrides,
  };
  const summary = e => ({ id: e.id, version: e.version, state: e.state, phase: e.phase, nameVi: e.definition.nameVi, nameEn: e.definition.nameEn,
    startsAtEpochMillis: e.definition.startsAtEpochMillis, endsAtEpochMillis: e.definition.endsAtEpochMillis, claimEndsAtEpochMillis: e.definition.claimEndsAtEpochMillis,
    cardCount: e.definition.cards.length, accentColor: e.definition.accentColor, bannerVersion: e.definition.bannerVersion, updatedAtEpochMillis: e.updatedAtEpochMillis, publishedAtEpochMillis: e.publishedAtEpochMillis });
  fixture.handlers.set(base, (call, send) => {
    if (call.method === 'GET') send(200, { items: Object.values(events).map(summary), serverNowEpochMillis: now });
    else { const created = view('33333333-3333-4333-8333-333333333333', 'DRAFT', null, 'FULL', call.body.definition, { version: 1, images: {} }); events[created.id] = created; routes(created.id); send(200, created); }
    return true;
  });
  function routes(id) {
    fixture.handlers.set(`${base}/${id}`, (call, send) => {
      if (call.method === 'PUT') events[id] = { ...events[id], version: events[id].version + 1, definition: call.body.definition };
      send(200, events[id]); return true;
    });
    fixture.handlers.set(`${base}/${id}/preview`, (_, send) => {
      const problems = events[id].state === 'DRAFT' && events[id].definition.nameVi === 'Tết thiếu ảnh' ? ['Thiếu ảnh thẻ noel26_santa_tia.', 'Card codes must be unique.'] : [];
      send(200, { event: events[id], problems, overlaps: [], dropPercent: percent, serverNowEpochMillis: now }); return true;
    });
    fixture.handlers.set(`${base}/${id}/stats`, (_, send) => {
      send(200, { eventId: id, participants: 1284, exchanges: 312, grantsBySource: { MATCH: 9120, CHECK_IN: 2310, EXCHANGE: 312 },
        distinctCards: [[1, 140], [2, 210], [3, 260], [4, 230], [5, 190], [6, 140], [7, 84], [8, 30]].map(([key, players]) => ({ key, players })),
        milestoneClaims: [{ key: 3, players: 640 }, { key: 6, players: 231 }, { key: 8, players: 28 }],
        cards: codes.map((code, i) => ({ code, owners: i < 5 ? 900 - i * 40 : i < 7 ? 420 - i * 10 : 61, copies: i < 5 ? 2100 - i * 90 : i < 7 ? 700 : 61 })), serverNowEpochMillis: now });
      return true;
    });
    for (const action of ['publish', 'cancel', 'clone']) {
      fixture.handlers.set(`${base}/${id}/${action}`, (call, send) => {
        if (action === 'publish') events[id] = { ...events[id], version: events[id].version + 1, state: 'SCHEDULED', phase: 'UPCOMING', publishedAtEpochMillis: now };
        if (action === 'cancel') events[id] = { ...events[id], version: events[id].version + 1, state: 'CANCELLED', phase: null, editScope: 'NONE' };
        send(200, events[id]); return true;
      });
    }
    for (const key of [...codes, 'banner']) {
      fixture.handlers.set(`${base}/${id}/images/${key}`, async (call, send, _, res) => {
        if (call.method === 'PUT') { events[id] = { ...events[id], version: events[id].version + 1 }; send(200, events[id]); return true; }
        const png = await readFile(new URL(key === 'banner' ? 'noel26_banner.png' : `${key}.png`, artwork));
        res.writeHead(200, { ...securityHeaders, 'Content-Type': 'image/png' }); res.end(png); return true;
      });
    }
  }
  fixture.handlers.set(`${base}/rewards`, (_, send) => {
    send(200, {
      frames: [{ id: 'frame_gold', nameVi: 'Khung vàng', nameEn: 'Gold frame', imagePath: '/avatar-frames/frame_gold.png' },
        { id: 'frame_noel_2026', nameVi: 'Khung Noel 2026', nameEn: 'Noel 2026 frame', imagePath: '/avatar-frames/frame_noel_2026.png' }],
      titles: [{ id: 'title_rookie', nameVi: 'Tân binh', nameEn: 'Rookie', builtIn: true },
        { id: 'title_noel_2026', nameVi: 'Sứ giả Noel', nameEn: 'Noel Envoy', builtIn: false },
        { id: 'title_tet_2027', nameVi: 'Lộc Xuân', nameEn: 'Spring Fortune', builtIn: false }],
    });
    return true;
  });
  Object.keys(events).forEach(routes);
  return events;
}

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
}

test('Owner reviews, edits and publishes a draft; desktop and 360dp captures', async ({ page, fixture }, testInfo) => {
  const events = install(fixture);
  await page.clock.setFixedTime(new Date(now));
  await login(page, fixture);
  await page.getByRole('button', { name: 'Sự kiện thẻ', exact: true }).click();
  await expect(page.locator('.card-event-row')).toHaveCount(2);
  await expect(page.locator('.card-event-row').filter({ hasText: 'Tết Đinh Mùi 2027' })).toContainText('Bản nháp');
  await expect(page.locator('.card-event-row').filter({ hasText: 'Noel 2026' })).toContainText('Đang diễn ra');
  await page.locator('.card-event-row img').first().evaluate(img => img.decode());
  await page.screenshot({ path: testInfo.outputPath('card-events-list-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('card-events-list-360.png'), fullPage: true });

  await page.getByRole('button', { name: 'Xem Tết Đinh Mùi 2027' }).click();
  await expect(page.getByRole('heading', { name: 'Tết Đinh Mùi 2027', level: 1 })).toBeVisible();
  await expect(page.getByText('Sẵn sàng phát hành')).toBeVisible();
  await expect(page.locator('.card-event-card')).toHaveCount(8);
  await expect(page.locator('.card-event-card').last()).toContainText('★★★ Cực hiếm · 1,5%');
  await expect(page.getByText('Danh hiệu title_noel_2026')).toBeVisible();
  for (const img of await page.locator('.card-event-detail img').all()) await img.evaluate(element => element.decode());
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('card-events-detail-360.png'), fullPage: true });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.screenshot({ path: testInfo.outputPath('card-events-detail-1440.png'), fullPage: true });

  // Edit the draft: every field is open, the payload keeps the version and CSRF.
  await page.getByRole('button', { name: 'Sửa sự kiện' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByLabel('Mã thẻ').first()).toBeEnabled();
  await page.screenshot({ path: testInfo.outputPath('card-events-form-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('card-events-form-360.png') });
  const content = dialog.locator('fieldset').filter({ hasText: 'Nội dung' });
  await expect(content.getByLabel('Chủ đề tiếng Việt (tùy chọn)')).toHaveValue('Noel');
  await content.getByLabel('Chủ đề tiếng Anh (tùy chọn)').scrollIntoViewIfNeeded();
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('card-events-content-360.png') });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await content.screenshot({ path: testInfo.outputPath('card-events-content-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  // Milestone frames and titles are picked from the catalog, not typed.
  const lastTitle = dialog.getByLabel('Danh hiệu', { exact: true }).last();
  await expect(lastTitle.locator('option')).toHaveText(['Không', 'Tân binh · title_rookie', 'Sứ giả Noel · title_noel_2026', 'Lộc Xuân · title_tet_2027']);
  await expect(lastTitle).toHaveValue('title_noel_2026');
  await expect(dialog.getByLabel('Khung avatar', { exact: true }).last()).toHaveValue('frame_noel_2026');
  await expect(dialog.getByLabel('Danh hiệu', { exact: true }).first()).toHaveValue('');
  await lastTitle.selectOption('title_tet_2027');
  await lastTitle.scrollIntoViewIfNeeded();
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('card-events-milestones-360.png') });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await dialog.locator('fieldset').filter({ hasText: 'Mốc thưởng' }).screenshot({ path: testInfo.outputPath('card-events-milestones-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  await dialog.getByLabel('Tên tiếng Việt', { exact: true }).first().fill('Tết 2027');
  await dialog.getByLabel('Lý do thay đổi (ghi vào nhật ký kiểm toán)').fill('Đổi tên');
  await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
  await expect(page.getByRole('heading', { name: 'Tết 2027', level: 1 })).toBeVisible();
  const put = fixture.calls.find(call => call.route === `${base}/${draftId}` && call.method === 'PUT');
  expect(put.headers['x-admin-csrf']).toBe('fixture-csrf');
  expect(put.body.expectedVersion).toBe(12);
  expect(put.body.reason).toBe('Đổi tên');
  expect(put.body.definition.nameVi).toBe('Tết 2027');
  expect(put.body.definition.cards).toHaveLength(8);
  expect(put.body.definition.milestones.map(m => m.titleId)).toEqual([null, null, 'title_tet_2027']);
  expect(put.body.definition.milestones[2].frameId).toBe('frame_noel_2026');
  expect(put.body.definition.startsAtEpochMillis).toBe(Date.parse('2027-02-05T17:00:00Z'));

  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.getByRole('button', { name: 'Phát hành', exact: true }).click();
  await expect(page.getByRole('dialog')).toContainText('Sau khi bắt đầu, bộ thẻ, tỉ lệ và mốc thưởng sẽ bị khóa.');
  await page.screenshot({ path: testInfo.outputPath('card-events-publish-1440.png') });
  await page.getByRole('dialog').getByRole('button', { name: 'Phát hành', exact: true }).click();
  await expect(page.getByText('Đã phát hành sự kiện.')).toBeVisible();
  await expect(page.locator('.card-event-top .badge')).toHaveText('Đã lên lịch');
  const publish = fixture.calls.find(call => call.route === `${base}/${draftId}/publish`);
  expect(publish.body).toEqual({ expectedVersion: 13, reason: 'Phát hành sự kiện' });
  expect(events[draftId].state).toBe('SCHEDULED');
});

test('running event locks the card set and shows statistics', async ({ page, fixture }, testInfo) => {
  install(fixture);
  await page.clock.setFixedTime(new Date(now));
  await login(page, fixture);
  await page.getByRole('button', { name: 'Sự kiện thẻ', exact: true }).click();
  await page.getByRole('button', { name: 'Xem Noel 2026' }).click();
  await expect(page.getByText('Sự kiện đã bắt đầu: chỉ sửa được tên')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Thống kê' })).toBeVisible();
  await expect(page.locator('.card-event-metrics')).toContainText('1.284');
  await expect(page.locator('.card-event-bar-row').filter({ hasText: 'Mốc 8' })).toContainText('28');
  await expect(page.getByRole('button', { name: 'Phát hành', exact: true })).toHaveCount(0);
  const stats = page.locator('.card-event-section').filter({ has: page.getByRole('heading', { name: 'Thống kê' }) });
  await stats.screenshot({ path: testInfo.outputPath('card-events-stats-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  await noOverflow(page);
  await stats.screenshot({ path: testInfo.outputPath('card-events-stats-360.png') });

  await page.getByRole('button', { name: 'Sửa nội dung an toàn' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByLabel('Trọng số').first()).toBeDisabled();
  await expect(dialog.getByLabel('Bắt đầu', { exact: true })).toBeDisabled();
  await expect(dialog.getByRole('button', { name: 'Thêm thẻ' })).toBeDisabled();
  await expect(dialog.getByLabel('Hết hạn đổi thẻ và nhận quà')).toBeEnabled();
  await expect(dialog.getByLabel('Chủ đề tiếng Việt (tùy chọn)')).toBeEnabled();
  await dialog.getByLabel('Chủ đề tiếng Việt (tùy chọn)').fill('  Giáng sinh ');
  await expect(dialog.getByLabel('Gửi thông báo đẩy cho người chơi')).toBeEnabled();
  await dialog.getByLabel('Gửi thông báo đẩy cho người chơi').uncheck();
  await dialog.getByLabel('Lý do thay đổi (ghi vào nhật ký kiểm toán)').fill('Thêm 1 ngày nhận quà');
  await dialog.getByLabel('Hết hạn đổi thẻ và nhận quà').fill('2027-01-08T00:00');
  await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
  await expect(page.getByText('Đã lưu thay đổi.')).toBeVisible();
  const put = fixture.calls.find(call => call.route === `${base}/${liveId}` && call.method === 'PUT');
  expect(put.body.definition.claimEndsAtEpochMillis).toBe(Date.parse('2027-01-07T17:00:00Z'));
  expect(put.body.definition.themeVi).toBe('Giáng sinh');
  expect(put.body.definition.pushEnabled).toBe(false);
  expect(put.body.definition.cards.map(card => card.weight)).toEqual([1630, 1630, 1630, 1630, 1630, 850, 850, 150]);
});

test('new event starts from the Noel template and artwork uploads chain versions', async ({ page, fixture }) => {
  install(fixture);
  await login(page, fixture);
  await page.getByRole('button', { name: 'Sự kiện thẻ', exact: true }).click();
  await page.getByRole('button', { name: 'Tạo sự kiện thẻ' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByLabel('Mã thẻ')).toHaveCount(8);
  await expect(dialog.getByLabel('Bắt đầu', { exact: true })).toHaveValue('2026-12-20T00:00');
  await expect(dialog.getByLabel('Hết hạn đổi thẻ và nhận quà')).toHaveValue('2027-01-07T00:00');
  await expect(dialog.getByLabel('Chủ đề tiếng Việt (tùy chọn)')).toHaveValue('Noel');
  await expect(dialog.getByLabel('Chủ đề tiếng Anh (tùy chọn)')).toHaveValue('Christmas');
  await expect(dialog.getByLabel('Chủ đề tiếng Việt (tùy chọn)')).toHaveAttribute('maxlength', '16');
  await expect(dialog.getByLabel('Gửi thông báo đẩy cho người chơi')).toBeChecked();
  const timesSet = dialog.locator('fieldset').filter({ hasText: 'Thời gian (giờ Việt Nam' });
  await timesSet.screenshot({ path: test.info().outputPath('card-events-push-1440.png') });
  await page.setViewportSize({ width: 360, height: 800 });
  await dialog.getByLabel('Gửi thông báo đẩy cho người chơi').scrollIntoViewIfNeeded();
  await noOverflow(page);
  await page.screenshot({ path: test.info().outputPath('card-events-push-360.png') });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await dialog.getByRole('button', { name: 'Tạo bản nháp' }).click();
  await expect(page.getByText('Đã tạo bản nháp. Tiếp theo: tải ảnh thẻ và banner.')).toBeVisible();
  const create = fixture.calls.find(call => call.route === base && call.method === 'POST');
  expect(create.body.expectedVersion).toBe(0);
  expect(create.body.definition.cards.map(card => card.code)).toEqual(codes);
  expect(create.body.definition.milestones.map(m => m.distinctCards)).toEqual([3, 6, 8]);
  expect([create.body.definition.themeVi, create.body.definition.themeEn]).toEqual(['Noel', 'Christmas']);
  expect(create.body.definition.pushEnabled).toBe(true);
  expect(create.body.definition.claimEndsAtEpochMillis - create.body.definition.endsAtEpochMillis).toBe(3 * day);

  await page.getByRole('button', { name: 'Tải ảnh', exact: true }).click();
  const upload = page.getByRole('dialog');
  const file = async name => ({ name, mimeType: 'image/png', buffer: name === 'notes.png' ? Buffer.from('x') : await readFile(new URL(name, artwork)) });
  await upload.getByLabel('Tệp PNG').setInputFiles(await Promise.all(['noel26_snowman.png', 'noel26_banner.png', 'notes.png'].map(file)));
  await expect(upload.locator('.card-event-upload-plan .bad')).toContainText('notes.png: không khớp mã thẻ nào');
  await expect(upload.locator('.card-event-upload-plan .ok')).toHaveCount(2);
  await upload.getByRole('button', { name: 'Tải lên' }).click();
  await expect(page.getByText('Đã tải 2 ảnh.')).toBeVisible();
  const puts = fixture.calls.filter(call => call.method === 'PUT' && call.route.includes('/images/'));
  expect(puts.map(call => call.route.split('/').at(-1))).toEqual(['noel26_snowman', 'banner']);
  expect(puts.map(call => call.body.expectedVersion)).toEqual([1, 2]);
  expect(puts[0].body.pngBase64.length).toBeGreaterThan(1000);
});

test('Operator prepares drafts but cannot publish or cancel; problems are translated', async ({ page, fixture }) => {
  install(fixture, { [draftId]: view(draftId, 'DRAFT', null, 'FULL', definition(Date.parse('2027-02-05T17:00:00Z'), { nameVi: 'Tết thiếu ảnh' })) });
  fixture.role = 'OPERATOR';
  await login(page, fixture);
  await page.getByRole('button', { name: 'Sự kiện thẻ', exact: true }).click();
  await page.getByRole('button', { name: 'Xem Tết thiếu ảnh' }).click();
  await expect(page.locator('.card-event-problems li')).toHaveText(['Thiếu ảnh thẻ noel26_santa_tia.', 'Mã thẻ không được trùng.']);
  await expect(page.getByRole('button', { name: 'Sửa sự kiện' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Phát hành', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Hủy sự kiện', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Nhân bản' })).toBeVisible();
});
