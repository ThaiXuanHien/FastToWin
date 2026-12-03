'use strict';

// Card collection events (issue #173). Auth, CSRF, fences and dialogs come from admin.js.
const rarities = { COMMON: 'Thường', RARE: 'Hiếm', LEGENDARY: 'Cực hiếm' };
const stars = { COMMON: '★', RARE: '★★', LEGENDARY: '★★★' };
const modes = { CASUAL: 'Đấu thường', RANKED: 'Đấu hạng' };
const sources = { MATCH: 'Sau trận', CHECK_IN: 'Điểm danh', EXCHANGE: 'Đổi thẻ' };
const hour = 3600000, day = 24 * hour, vietnam = 7 * hour;
const maxPngBytes = 256 * 1024;
const codePattern = '[a-z0-9]+(_[a-z0-9]+)*';
const toInput = ms => new Date(ms + vietnam).toISOString().slice(0, 16);
const fromInput = value => { const ms = Date.parse(value + ':00Z'); return Number.isFinite(ms) ? ms - vietnam : NaN; };
const vnTime = ms => new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short', hourCycle: 'h23' }).format(ms);
const number = value => new Intl.NumberFormat('vi-VN').format(value);

function status(item) {
  if (item.state === 'DRAFT') return ['Bản nháp', 'badge-draft'];
  if (item.state === 'CANCELLED') return ['Đã hủy', 'badge-inactive'];
  return {
    UPCOMING: ['Đã lên lịch', 'badge-scheduled'], ACTIVE: ['Đang diễn ra', 'badge-active'],
    CLAIM_ONLY: ['Chỉ nhận quà', 'badge-claim'], ENDED: ['Đã kết thúc', 'badge-ended'],
  }[item.phase] ?? ['Đã lên lịch', 'badge-scheduled'];
}

/** Server rule messages are English; show them in Vietnamese where they are known. */
function translate(message) {
  const names = { nameVi: 'Tên tiếng Việt', nameEn: 'Tên tiếng Anh', descriptionVi: 'Mô tả tiếng Việt', descriptionEn: 'Mô tả tiếng Anh', themeVi: 'Chủ đề tiếng Việt', themeEn: 'Chủ đề tiếng Anh' };
  const rules = [
    [/^card (\S+) (name(?:Vi|En)) is required\.$/, (_, c, f) => `Thẻ ${c}: thiếu ${names[f].toLowerCase()}.`],
    [/^(\w+) is required\.$/, (_, f) => `${names[f] ?? f}: bắt buộc.`],
    [/^(.+) is longer than (\d+) characters\.$/, (_, f, n) => `${names[f] ?? f}: tối đa ${n} ký tự.`],
    [/^(.+) contains control characters\.$/, (_, f) => `${names[f] ?? f}: có ký tự điều khiển.`],
    [/^(theme(?:Vi|En)) must be at most (\d+) characters\.$/, (_, f, n) => `${names[f]}: tối đa ${n} ký tự, không có khoảng trắng ở đầu/cuối.`],
    [/^Times must satisfy/, () => 'Thời gian phải theo thứ tự: bắt đầu < kết thúc ≤ hết hạn nhận quà.'],
    [/^accentColor/, () => 'Màu nhấn phải có dạng #RRGGBB.'],
    [/^An event needs (\d+)-(\d+) cards\.$/, (_, a, b) => `Sự kiện cần ${a}–${b} thẻ.`],
    [/^Card codes must be unique\.$/, () => 'Mã thẻ không được trùng.'],
    [/^Invalid card code (.*)\.$/, (_, c) => `Mã thẻ không hợp lệ: ${c}.`],
    [/^Card (\S+) weight must be/, (_, c) => `Thẻ ${c}: trọng số phải từ 1 đến 1.000.000.`],
    [/^Drop chances must be 0-100\.$/, () => 'Tỉ lệ rơi phải từ 0 đến 100%.'],
    [/^cardsPerMatchDrop/, () => 'Số thẻ mỗi lần rơi phải từ 1 đến 5.'],
    [/^checkInCards/, () => 'Thẻ khi điểm danh phải từ 0 đến 5.'],
    [/^At least one match type/, () => 'Chọn ít nhất một chế độ đấu rơi thẻ.'],
    [/^Exchange cost/, () => 'Số thẻ trùng mỗi lần đổi phải từ 2 đến 10.'],
    [/^At least one milestone/, () => 'Cần ít nhất một mốc thưởng.'],
    [/^Milestones must have distinct/, () => 'Các mốc phải có số thẻ khác nhau.'],
    [/^Milestone (\d+) exceeds the card count\.$/, (_, m) => `Mốc ${m} vượt quá số thẻ của bộ.`],
    [/^Milestone rewards must be/, () => 'Phần thưởng mốc phải từ 0 đến 1.000.000.'],
    [/^Invalid frame id\.$/, () => 'Mã khung không hợp lệ (dạng frame_…).'],
    [/^Invalid title id\.$/, () => 'Mã danh hiệu không hợp lệ (dạng title_…).'],
    [/^Milestone (\d+) has no reward\.$/, (_, m) => `Mốc ${m} chưa có phần thưởng.`],
  ];
  return String(message).split('\n').map(line => {
    for (const [pattern, text] of rules) { const match = line.match(pattern); if (match) return text(...match); }
    return line;
  }).join('\n');
}

function noelTemplate() {
  const start = Date.UTC(2026, 11, 20) - vietnam, end = Date.UTC(2027, 0, 4) - vietnam;
  const card = (code, nameVi, nameEn, rarity, weight) => ({ code, nameVi, nameEn, rarity, weight, imageVersion: 0 });
  return {
    nameVi: 'Noel 2026', nameEn: 'Christmas 2026', themeVi: 'Noel', themeEn: 'Christmas',
    descriptionVi: 'Chơi trận đấu thường hoặc đấu hạng và điểm danh mỗi ngày để nhận thẻ Noel. Đủ 8 thẻ nhận khung Noel 2026 và danh hiệu.',
    descriptionEn: 'Play casual or ranked matches and check in daily to collect Christmas cards. Complete all 8 for the Noel 2026 frame and a title.',
    startsAtEpochMillis: start, endsAtEpochMillis: end, claimEndsAtEpochMillis: end + 3 * day,
    cards: [
      card('noel26_snowman', 'Người tuyết tí hon', 'Tiny Snowman', 'COMMON', 1630),
      card('noel26_candy_cane', 'Kẹo gậy sọc', 'Candy Cane', 'COMMON', 1630),
      card('noel26_jingle_bell', 'Chuông leng keng', 'Jingle Bell', 'COMMON', 1630),
      card('noel26_gingerbread', 'Bánh gừng vui vẻ', 'Gingerbread Pal', 'COMMON', 1630),
      card('noel26_stocking', 'Tất quà đỏ', 'Gift Stocking', 'COMMON', 1630),
      card('noel26_twinkle_tree', 'Cây thông lấp lánh', 'Twinkle Tree', 'RARE', 850),
      card('noel26_reindeer', 'Tuần lộc Tia Chớp', 'Lightning Reindeer', 'RARE', 850),
      card('noel26_santa_tia', 'Tia Chớp Noel', 'Santa Lightning', 'LEGENDARY', 150),
    ],
    milestones: [
      { distinctCards: 3, gold: 0, gems: 2, xp: 0, frameId: null, titleId: null },
      { distinctCards: 6, gold: 500, gems: 0, xp: 100, frameId: null, titleId: null },
      { distinctCards: 8, gold: 0, gems: 0, xp: 0, frameId: 'frame_noel_2026', titleId: 'title_noel_2026' },
    ],
    drops: { winChancePercent: 100, drawChancePercent: 50, lossChancePercent: 50, cardsPerMatchDrop: 1, matchTypes: ['CASUAL', 'RANKED'], checkInCards: 1 },
    exchange: { cost: 3, excludedRarities: ['LEGENDARY'] },
    accentColor: '#E0473B', bannerVersion: 0,
  };
}

function rewardText(milestone) {
  return [
    milestone.gold ? `+${number(milestone.gold)} Vàng` : null, milestone.gems ? `+${number(milestone.gems)} Gem` : null,
    milestone.xp ? `+${number(milestone.xp)} XP` : null, milestone.frameId ? `Khung ${milestone.frameId}` : null,
    milestone.titleId ? `Danh hiệu ${milestone.titleId}` : null,
  ].filter(Boolean).join(' · ') || '—';
}

export function openCardEvents(ui) {
  const { node, append, button, iconButton, field, modal, feedback, shell, channel, api, role } = ui;
  const base = '/card-events', path = id => `${base}/${encodeURIComponent(id)}`;
  const permitted = () => role() === 'OWNER' || role() === 'OPERATOR';
  const owner = () => role() === 'OWNER';
  const imageUrl = (id, key, version) => `/admin/api/card-events/${encodeURIComponent(id)}/images/${encodeURIComponent(key)}?v=${version}`;

  function badge(item) { const [text, kind] = status(item); return node('span', text, { class: 'badge ' + kind }); }
  function select(parent, label, name, options, value) {
    const wrapper = node('div', null, { class: 'field' }), control = node('select', null, { id: 'field-' + name, name });
    for (const [key, text] of Object.entries(options)) control.append(node('option', text, { value: key }));
    control.value = value; append(wrapper, node('label', label, { for: control.id }), control); parent.append(wrapper); return control;
  }
  function section(parent, title, description) {
    const wrapper = append(node('section', null, { class: 'card-event-section stack' }), node('h2', title));
    if (description) wrapper.append(node('p', description, { class: 'muted' }));
    parent.append(wrapper); return wrapper;
  }
  function facts(parent, entries) {
    const dl = node('dl', null, { class: 'facts' });
    for (const [label, value] of entries) dl.append(append(node('div'), node('dt', label), node('dd', value)));
    parent.append(dl); return dl;
  }
  function banner(event, compact = false) {
    const definition = event.definition ?? event;
    const version = definition.bannerVersion ?? event.bannerVersion;
    const frame = node('div', null, { class: 'card-event-banner' + (compact ? ' compact' : '') });
    frame.style.setProperty('--accent', definition.accentColor ?? event.accentColor);
    if (version) frame.append(node('img', null, { src: imageUrl(event.id, 'banner', version), alt: '', loading: 'lazy', decoding: 'async' }));
    else frame.append(node('span', compact ? '' : 'Chưa có banner', { class: 'card-event-banner-empty' }));
    return frame;
  }
  function modalTask(surface) {
    const next = channel();
    return () => { const task = next(), current = task.current; task.current = () => current() && surface.dialog.isConnected && surface.dialog.open; return task; };
  }
  function reloadOnConflict(notices, error, surface, id) {
    if (error.status !== 409 || !['STALE_VERSION', 'CONFLICT'].includes(error.code)) return false;
    notices.fail(new Error('Sự kiện vừa được thay đổi ở nơi khác. Tải lại để xem bản mới nhất.'), true);
    notices.error.append(' ', button('Tải lại', () => { surface.finish(); id ? detail(id) : list(); }));
    return true;
  }

  // ── List ────────────────────────────────────────────────────────────────
  function list(message = '') {
    if (!permitted()) return;
    const main = shell('Sự kiện thẻ', 'cardEvents');
    main.append(node('p', 'Mỗi lúc chỉ có một sự kiện thu thập thẻ. Tạo bản nháp song ngữ, tải ảnh, xem trước rồi Owner phát hành.', { class: 'muted' }));
    const toolbar = node('div', null, { class: 'toolbar' });
    const create = iconButton('Tạo sự kiện thẻ', () => edit(null, create), 'add', { class: 'primary' });
    append(toolbar, create, iconButton('Làm mới danh sách', () => load(), 'refresh')); main.append(toolbar);
    const notices = feedback(main), results = node('div', null, { class: 'results card-event-list' }); main.append(results);
    const request = channel();
    async function load() {
      const task = request(); notices.clear(); notices.status.textContent = 'Đang tải sự kiện thẻ…';
      try {
        const data = await api(base, task); if (!task.current()) return;
        results.replaceChildren(...data.items.map(item => {
          const open = iconButton(`Xem ${item.nameVi}`, () => detail(item.id), 'eye');
          const info = append(node('div', null, { class: 'row-info' }),
            append(node('div', null, { class: 'row-meta' }), node('strong', item.nameVi), badge(item)),
            node('span', item.nameEn, { class: 'muted', lang: 'en' }),
            node('span', `${vnTime(item.startsAtEpochMillis)} → ${vnTime(item.endsAtEpochMillis)} · nhận quà đến ${vnTime(item.claimEndsAtEpochMillis)} · ${item.cardCount} thẻ`, { class: 'muted text-xs' }));
          return append(node('article', null, { class: 'card-event-row' }), banner(item, true), info, open);
        }));
        if (!data.items.length) results.append(node('p', 'Chưa có sự kiện thẻ nào. Bấm “Tạo sự kiện thẻ” để bắt đầu từ mẫu Noel 2026.', { class: 'muted card-event-empty' }));
        notices.status.textContent = message;
      } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error); }
    }
    load();
  }

  // ── Detail and preview ──────────────────────────────────────────────────
  function detail(id, message = '') {
    if (!permitted()) return;
    const main = shell('Sự kiện thẻ', 'cardEvents');
    const back = iconButton('Quay lại danh sách', () => list(), 'back');
    const heading = main.querySelector('h1'); heading.textContent = 'Đang tải…';
    const top = append(node('div', null, { class: 'toolbar card-event-top' }), back); main.insertBefore(top, heading);
    const notices = feedback(main), body = node('div', null, { class: 'stack card-event-detail' }); main.append(body);
    const task = channel()();
    (async () => {
      try {
        const event = await api(path(id), task); if (!task.current()) return;
        const [preview, stats] = await Promise.all([
          api(path(id) + '/preview', task),
          event.publishedAtEpochMillis ? api(path(id) + '/stats', task) : Promise.resolve(null),
        ]);
        if (!task.current()) return;
        render(event, preview, stats); notices.status.textContent = message;
      } catch (error) { if (task.current() && error.name !== 'AbortError') { heading.textContent = 'Sự kiện thẻ'; notices.fail(error); } }
    })();

    function render(event, preview, stats) {
      const d = event.definition;
      heading.textContent = d.nameVi;
      const actions = node('div', null, { class: 'event-actions' });
      top.append(badge(event), actions);
      if (event.editScope !== 'NONE') {
        const editButton = iconButton(event.editScope === 'SAFE' ? 'Sửa nội dung an toàn' : 'Sửa sự kiện', () => edit(event, editButton), 'edit');
        const upload = button('Tải ảnh', () => uploadImages(event, upload), { class: 'secondary' });
        actions.append(editButton, upload);
      }
      const copy = button('Nhân bản', () => confirmAction(event, 'clone', copy), {});
      actions.append(copy);
      if (owner() && event.state === 'DRAFT') {
        const publish = button('Phát hành', () => confirmAction(event, 'publish', publish, preview), { class: 'primary' });
        publish.disabled = preview.problems.length > 0; actions.append(publish);
      }
      if (owner() && event.editScope !== 'NONE') {
        const cancel = button('Hủy sự kiện', () => confirmAction(event, 'cancel', cancel), { class: 'danger' }); actions.append(cancel);
      }
      actions.append(iconButton('Làm mới sự kiện', () => detail(id), 'refresh'));
      if (event.editScope === 'SAFE') body.append(node('p', 'Sự kiện đã bắt đầu: chỉ sửa được tên, mô tả, chủ đề, màu nhấn, ảnh và kéo dài thời gian. Bộ thẻ, tỉ lệ và mốc thưởng đã khóa.', { class: 'card-event-note' }));

      // Readiness
      const ready = section(body, event.state === 'DRAFT' ? 'Kiểm tra trước khi phát hành' : 'Kiểm tra cấu hình');
      if (preview.problems.length) {
        ready.classList.add('has-problems');
        ready.append(append(node('ul', null, { class: 'card-event-problems' }), ...preview.problems.map(problem => node('li', translate(problem)))));
        if (event.state === 'DRAFT' && owner()) ready.append(node('p', 'Sửa các mục trên rồi mới phát hành được.', { class: 'muted' }));
      } else ready.append(node('p', event.state === 'DRAFT' ? 'Sẵn sàng phát hành: đủ ảnh, phần thưởng hợp lệ, không trùng lịch.' : 'Cấu hình hợp lệ.', { class: 'card-event-ok' }));

      // Player-facing preview
      const look = section(body, 'Xem trước', 'Bố cục gần đúng như trong app; app tự vẽ khung độ hiếm, sao, tên và tiến độ.');
      const hero = banner(event);
      const languages = node('div', null, { class: 'event-languages' });
      for (const [lang, label, name, text] of [['vi', 'Tiếng Việt', d.nameVi, d.descriptionVi], ['en', 'English', d.nameEn, d.descriptionEn]]) {
        languages.append(append(node('section', null, { lang, class: 'event-message stack', 'aria-label': label }), node('p', label, { class: 'muted' }), node('h3', name), node('p', text, { class: 'event-body' })));
      }
      const grid = node('div', null, { class: 'card-event-grid' });
      grid.style.setProperty('--accent', d.accentColor);
      for (const card of d.cards) {
        const tile = node('figure', null, { class: 'card-event-card rarity-' + card.rarity.toLowerCase() });
        const art = node('div', null, { class: 'card-event-art' });
        if (event.images[card.code]) art.append(node('img', null, { src: imageUrl(event.id, card.code, event.images[card.code]), alt: '', loading: 'lazy', decoding: 'async' }));
        else art.append(node('span', 'Chưa có ảnh', { class: 'card-event-missing' }));
        append(tile, art, append(node('figcaption'),
          node('strong', card.nameVi), node('span', card.nameEn, { lang: 'en', class: 'muted' }),
          node('span', `${stars[card.rarity]} ${rarities[card.rarity]} · ${number(preview.dropPercent[card.code] ?? 0)}%`, { class: 'card-event-rarity' }),
          node('code', card.code)));
        grid.append(tile);
      }
      append(look, hero, languages, grid);

      // Rules
      const rules = section(body, 'Thời gian và luật');
      facts(rules, [
        ['Bắt đầu (giờ VN)', vnTime(d.startsAtEpochMillis)], ['Kết thúc rơi thẻ', vnTime(d.endsAtEpochMillis)],
        ['Hết hạn nhận quà', vnTime(d.claimEndsAtEpochMillis)], ['Màu nhấn', d.accentColor],
        ['Thông báo đẩy', d.pushEnabled === false ? 'Tắt' : 'Bật: lúc bắt đầu, trước khi ngừng rơi thẻ và trước khi hết hạn nhận quà'],
        ['Chủ đề trong app', d.themeVi || d.themeEn ? `${d.themeVi || '—'} · ${d.themeEn || '—'}` : 'Không đặt (app dùng câu chung)'],
        ['Rơi thẻ sau trận', `Thắng ${d.drops.winChancePercent}% · Hòa ${d.drops.drawChancePercent}% · Thua ${d.drops.lossChancePercent}%, mỗi lần ${d.drops.cardsPerMatchDrop} thẻ`],
        ['Chế độ', d.drops.matchTypes.map(mode => modes[mode] ?? mode).join(' · ')],
        ['Điểm danh', `${d.drops.checkInCards} thẻ mỗi ngày`],
        ['Đổi thẻ trùng', `${d.exchange.cost} thẻ trùng → 1 thẻ còn thiếu` + (d.exchange.excludedRarities.length ? `, không ra ${d.exchange.excludedRarities.map(r => rarities[r].toLowerCase()).join(', ')}` : '')],
      ]);
      const milestones = append(node('ol', null, { class: 'card-event-milestones' }), ...d.milestones.slice().sort((a, b) => a.distinctCards - b.distinctCards)
        .map(m => append(node('li'), node('strong', `${m.distinctCards} thẻ khác nhau`), node('span', rewardText(m)))));
      append(rules, node('h3', 'Mốc thưởng'), milestones);

      // Statistics
      if (stats) renderStats(section(body, 'Thống kê', `Cập nhật lúc ${vnTime(stats.serverNowEpochMillis)}.`), d, stats);

      const meta = section(body, 'Thông tin kỹ thuật');
      facts(meta, [['Mã sự kiện', event.id], ['Phiên bản', String(event.version)], ['Tạo lúc', vnTime(event.createdAtEpochMillis)],
        ['Sửa lần cuối', vnTime(event.updatedAtEpochMillis)], ['Phát hành lúc', event.publishedAtEpochMillis ? vnTime(event.publishedAtEpochMillis) : 'Chưa phát hành']]);
    }
  }

  function renderStats(parent, definition, stats) {
    const metrics = node('dl', null, { class: 'metrics card-event-metrics' });
    for (const [label, value] of [['Người tham gia', stats.participants], ['Lượt đổi thẻ', stats.exchanges],
      ['Thẻ sau trận', stats.grantsBySource.MATCH ?? 0], ['Thẻ điểm danh', stats.grantsBySource.CHECK_IN ?? 0]]) {
      metrics.append(append(node('div', null, { class: 'metric' }), node('dt', label), node('dd', number(value))));
    }
    parent.append(metrics);
    const bars = (title, rows, max) => {
      const wrap = append(node('div', null, { class: 'card-event-bars stack' }), node('h3', title));
      for (const [label, value] of rows) {
        const width = max ? Math.max(value / max * 100, value ? 2 : 0) : 0;
        // CSP blocks style attributes; CSSOM assignments are allowed.
        const bar = node('span', null, { class: 'card-event-bar' }); bar.style.width = `${width.toFixed(1)}%`;
        const track = append(node('span', null, { class: 'card-event-bar-track', 'aria-hidden': 'true' }), bar);
        wrap.append(append(node('div', null, { class: 'card-event-bar-row' }), node('span', label), track, node('strong', number(value))));
      }
      return wrap;
    };
    const distribution = Array.from({ length: definition.cards.length }, (_, i) => i + 1)
      .map(n => [`${n} thẻ`, stats.distinctCards.find(c => c.key === n)?.players ?? 0]);
    const claims = stats.milestoneClaims.map(c => [`Mốc ${c.key}`, c.players]);
    const top = Math.max(stats.participants, 1);
    append(parent, append(node('div', null, { class: 'card-event-stat-grid' }),
      bars('Số thẻ khác nhau mỗi người', distribution, top), bars('Lượt nhận mốc', claims, top)));
    const table = node('table', null, { class: 'card-event-table' });
    table.append(append(node('thead'), append(node('tr'), node('th', 'Thẻ', { scope: 'col' }), node('th', 'Người sở hữu', { scope: 'col' }), node('th', 'Tổng số bản', { scope: 'col' }))));
    const tbody = node('tbody');
    for (const row of stats.cards) {
      const card = definition.cards.find(c => c.code === row.code);
      tbody.append(append(node('tr'), node('th', `${card?.nameVi ?? row.code} (${stars[card?.rarity] ?? ''})`, { scope: 'row' }), node('td', number(row.owners)), node('td', number(row.copies))));
    }
    table.append(tbody);
    parent.append(append(node('div', null, { class: 'card-event-table-wrap' }), table));
  }

  // ── Draft form ──────────────────────────────────────────────────────────
  function edit(event, opener) {
    const scope = event?.editScope ?? 'FULL', safe = scope === 'SAFE';
    const d = structuredClone(event?.definition ?? noelTemplate());
    const surface = modal(event ? (safe ? 'Sửa sự kiện đang diễn ra' : 'Sửa sự kiện thẻ') : 'Tạo sự kiện thẻ', opener);
    surface.dialog.classList.add('event-modal', 'card-event-modal');
    const form = node('form', null, { class: 'stack modal-form', novalidate: '' });
    if (!event) form.append(node('p', 'Đã điền sẵn theo mẫu Noel 2026 đã duyệt. Sửa lại cho sự kiện khác (Tết, Halloween, sinh nhật game…).', { class: 'muted' }));
    if (safe) form.append(node('p', 'Sự kiện đã bắt đầu: bộ thẻ, độ hiếm, trọng số, tỉ lệ rơi và mốc thưởng đã khóa. Thời gian chỉ được kéo dài.', { class: 'card-event-note' }));
    const locked = [];
    const lock = control => { locked.push(control); return control; };
    const rewardTask = modalTask(surface);

    const texts = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Nội dung (bắt buộc cả hai ngôn ngữ)'));
    const pair1 = node('div', null, { class: 'event-field-pair' }); texts.append(pair1);
    const nameVi = field(pair1, 'Tên tiếng Việt', 'ce-name-vi', 'text', { required: '', maxlength: '80' }); nameVi.value = d.nameVi;
    const nameEn = field(pair1, 'Tên tiếng Anh', 'ce-name-en', 'text', { required: '', maxlength: '80', lang: 'en' }); nameEn.value = d.nameEn;
    const descVi = field(texts, 'Mô tả tiếng Việt', 'ce-desc-vi', 'textarea', { required: '', maxlength: '2000', rows: '3' }); descVi.value = d.descriptionVi;
    const descEn = field(texts, 'Mô tả tiếng Anh', 'ce-desc-en', 'textarea', { required: '', maxlength: '2000', rows: '3', lang: 'en' }); descEn.value = d.descriptionEn;
    const pair2 = node('div', null, { class: 'event-field-pair' }); texts.append(pair2);
    const themeVi = field(pair2, 'Chủ đề tiếng Việt (tùy chọn)', 'ce-theme-vi', 'text', { maxlength: '16', 'aria-describedby': 'ce-theme-help' }); themeVi.value = d.themeVi ?? '';
    const themeEn = field(pair2, 'Chủ đề tiếng Anh (tùy chọn)', 'ce-theme-en', 'text', { maxlength: '16', lang: 'en', 'aria-describedby': 'ce-theme-help' }); themeEn.value = d.themeEn ?? '';
    texts.append(node('p', 'Một từ ngắn app chèn vào câu chữ và thông báo đẩy, ví dụ "Noel" → "Sự kiện Noel", "Nhận thẻ Noel!". Để trống thì app dùng câu chung "Sự kiện thẻ".',
      { id: 'ce-theme-help', class: 'muted' }));
    const color = field(texts, 'Màu nhấn', 'ce-accent', 'color', {}); color.value = d.accentColor.toLowerCase();
    form.append(texts);

    const times = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Thời gian (giờ Việt Nam, UTC+7)'));
    const start = lock(field(times, 'Bắt đầu', 'ce-start', 'datetime-local', { required: '' })); start.value = toInput(d.startsAtEpochMillis);
    const end = field(times, 'Kết thúc rơi thẻ (không bao gồm)', 'ce-end', 'datetime-local', { required: '' }); end.value = toInput(d.endsAtEpochMillis);
    const claimEnd = field(times, 'Hết hạn đổi thẻ và nhận quà', 'ce-claim-end', 'datetime-local', { required: '' }); claimEnd.value = toInput(d.claimEndsAtEpochMillis);
    const plusThree = button('Đặt = kết thúc + 3 ngày', () => {
      const ms = fromInput(end.value); if (Number.isFinite(ms)) claimEnd.value = toInput(ms + 3 * day);
    }, { class: 'text-button' });
    times.append(plusThree);
    const push = field(times, 'Gửi thông báo đẩy cho người chơi', 'ce-push', 'checkbox', { 'aria-describedby': 'ce-push-help' }); push.checked = d.pushEnabled !== false;
    times.append(node('p', 'Lúc sự kiện bắt đầu, khi còn dưới 24 giờ rơi thẻ (người chưa đủ bộ) và khi còn dưới 24 giờ nhận quà (người còn quà mốc). Không gửi từ 22:00 đến 08:00; người chơi tắt được trong Cài đặt.',
      { id: 'ce-push-help', class: 'muted' }));
    form.append(times);

    // Cards
    const cardsSet = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Bộ thẻ (4–12 thẻ)'));
    cardsSet.append(node('p', 'Mã thẻ dùng chữ thường, số và dấu gạch dưới, ví dụ noel26_snowman. Ảnh tải sau ở trang chi tiết; tên tệp trùng mã thẻ sẽ tự khớp.', { class: 'muted' }));
    const cardRows = node('div', null, { class: 'stack card-event-rows' }); cardsSet.append(cardRows);
    let cardSequence = 0;
    function addCard(card = { code: '', nameVi: '', nameEn: '', rarity: 'COMMON', weight: 1000 }) {
      const n = ++cardSequence, row = node('div', null, { class: 'card-event-row-fields' });
      const code = lock(field(row, 'Mã thẻ', `ce-card-code-${n}`, 'text', { required: '', maxlength: '40', pattern: codePattern, autocapitalize: 'none', spellcheck: 'false' })); code.value = card.code;
      const vi = field(row, 'Tên tiếng Việt', `ce-card-vi-${n}`, 'text', { required: '', maxlength: '80' }); vi.value = card.nameVi;
      const en = field(row, 'Tên tiếng Anh', `ce-card-en-${n}`, 'text', { required: '', maxlength: '80', lang: 'en' }); en.value = card.nameEn;
      const rarity = lock(select(row, 'Độ hiếm', `ce-card-rarity-${n}`, rarities, card.rarity));
      const weight = lock(field(row, 'Trọng số', `ce-card-weight-${n}`, 'number', { required: '', min: '1', max: '1000000', step: '1', inputmode: 'numeric' })); weight.value = card.weight;
      const remove = lock(iconButton(`Xóa thẻ ${n}`, () => { row.remove(); refreshCounts(); }, 'close'));
      row.append(remove); row.read = () => ({ code: code.value.trim(), nameVi: vi.value.trim(), nameEn: en.value.trim(), rarity: rarity.value, weight: Number(weight.value), imageVersion: 0 });
      weight.addEventListener('input', refreshCounts);
      cardRows.append(row); refreshCounts(); return code;
    }
    const addCardButton = lock(button('Thêm thẻ', () => addCard().focus(), { class: 'secondary' }));
    const cardHint = node('p', '', { class: 'muted', 'aria-live': 'polite' });
    append(cardsSet, addCardButton, cardHint);
    function refreshCounts() {
      const rows = [...cardRows.children], total = rows.reduce((sum, row) => sum + (Number(row.read().weight) || 0), 0);
      cardHint.textContent = `${rows.length} thẻ · tổng trọng số ${number(total)}. Tỉ lệ một thẻ = trọng số ÷ tổng.`;
      addCardButton.disabled = safe || rows.length >= 12;
      for (const row of rows) row.querySelector('.icon-button').disabled = safe || rows.length <= 4;
    }
    form.append(cardsSet);

    // Drops and exchange
    const rulesSet = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Rơi thẻ và đổi thẻ'));
    const chances = node('div', null, { class: 'card-event-triple' }); rulesSet.append(chances);
    const percent = (label, name, value) => { const input = lock(field(chances, label, name, 'number', { required: '', min: '0', max: '100', step: '1', inputmode: 'numeric' })); input.value = value; return input; };
    const win = percent('Thắng (%)', 'ce-win', d.drops.winChancePercent), draw = percent('Hòa (%)', 'ce-draw', d.drops.drawChancePercent), loss = percent('Thua (%)', 'ce-loss', d.drops.lossChancePercent);
    const counts = node('div', null, { class: 'event-field-pair' }); rulesSet.append(counts);
    const perDrop = lock(field(counts, 'Số thẻ mỗi lần rơi', 'ce-per-drop', 'number', { required: '', min: '1', max: '5', step: '1' })); perDrop.value = d.drops.cardsPerMatchDrop;
    const checkIn = lock(field(counts, 'Thẻ khi điểm danh', 'ce-check-in', 'number', { required: '', min: '0', max: '5', step: '1' })); checkIn.value = d.drops.checkInCards;
    const modeBoxes = Object.entries(modes).map(([key, label]) => { const box = lock(field(rulesSet, `Rơi thẻ ở ${label.toLowerCase()}`, `ce-mode-${key}`, 'checkbox')); box.checked = d.drops.matchTypes.includes(key); box.value = key; return box; });
    rulesSet.append(node('p', 'Trận đấu giải, trận với máy, luyện tập và người chủ động rời trận không nhận thẻ.', { class: 'muted' }));
    const cost = lock(field(rulesSet, 'Số thẻ trùng cho một lần đổi', 'ce-cost', 'number', { required: '', min: '2', max: '10', step: '1' })); cost.value = d.exchange.cost;
    const excluded = Object.entries(rarities).map(([key, label]) => { const box = lock(field(rulesSet, `Đổi thẻ không ra thẻ ${label.toLowerCase()}`, `ce-excl-${key}`, 'checkbox')); box.checked = d.exchange.excludedRarities.includes(key); box.value = key; return box; });
    form.append(rulesSet);

    // Milestones
    const mileSet = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Mốc thưởng'));
    mileSet.append(node('p', 'Mốc tính theo số thẻ khác nhau. Khung và danh hiệu chọn từ trang “Khung avatar” và “Danh hiệu”; người chơi chỉ được mở khóa khi nhận mốc.', { class: 'muted' }));
    const rewardHint = node('p', 'Đang tải danh sách khung và danh hiệu…', { class: 'muted', 'aria-live': 'polite' }); mileSet.append(rewardHint);
    const rewardPickers = [];
    // Each picker keeps its saved id even when it is missing from the catalog, so saving never drops a reward silently.
    function rewardSelect(parent, label, name, kind, value) {
      const control = select(parent, label, name, { '': 'Không' }, '');
      if (value) { control.append(node('option', value, { value })); control.value = value; }
      control.kind = kind; rewardPickers.push(control); if (catalog) fillPicker(control); return control;
    }
    let catalog = null;
    function fillPicker(control) {
      const value = control.value; control.replaceChildren(node('option', 'Không', { value: '' }));
      for (const item of catalog[control.kind]) control.append(node('option', `${item.nameVi} · ${item.id}`, { value: item.id }));
      if (value && !catalog[control.kind].some(item => item.id === value)) control.append(node('option', `${value} (không còn trong danh sách)`, { value }));
      control.value = value;
    }
    (async () => {
      const task = rewardTask();
      try {
        const loaded = await api(base + '/rewards', task); if (!task.current()) return;
        catalog = loaded; rewardPickers.filter(control => control.isConnected).forEach(fillPicker);
        rewardHint.textContent = `${catalog.frames.length} khung · ${catalog.titles.length} danh hiệu có thể chọn.`;
      } catch (error) {
        if (!task.current() || error.name === 'AbortError') return;
        rewardHint.textContent = 'Không tải được danh sách khung và danh hiệu; mốc giữ nguyên lựa chọn đã lưu. Đóng và mở lại biểu mẫu để thử lại.';
      }
    })();
    const mileRows = node('div', null, { class: 'stack card-event-rows' }); mileSet.append(mileRows);
    let mileSequence = 0;
    function addMilestone(m = { distinctCards: 1, gold: 0, gems: 0, xp: 0, frameId: null, titleId: null }) {
      const n = ++mileSequence, row = node('div', null, { class: 'card-event-row-fields milestone' });
      const num = (label, name, value, min, max) => { const input = lock(field(row, label, `${name}-${n}`, 'number', { required: '', min, max, step: '1', inputmode: 'numeric' })); input.value = value; return input; };
      const distinct = num('Số thẻ khác nhau', 'ce-ms-count', m.distinctCards, '1', '12');
      const gold = num('Vàng', 'ce-ms-gold', m.gold, '0', '1000000'), gems = num('Gem', 'ce-ms-gems', m.gems, '0', '1000000'), xp = num('XP', 'ce-ms-xp', m.xp, '0', '1000000');
      const frame = lock(rewardSelect(row, 'Khung avatar', `ce-ms-frame-${n}`, 'frames', m.frameId));
      const title = lock(rewardSelect(row, 'Danh hiệu', `ce-ms-title-${n}`, 'titles', m.titleId));
      row.append(lock(iconButton(`Xóa mốc ${n}`, () => row.remove(), 'close')));
      row.read = () => ({ distinctCards: Number(distinct.value), gold: Number(gold.value), gems: Number(gems.value), xp: Number(xp.value), frameId: frame.value || null, titleId: title.value || null });
      mileRows.append(row); return distinct;
    }
    const addMileButton = lock(button('Thêm mốc', () => addMilestone().focus(), { class: 'secondary' }));
    mileSet.append(addMileButton); form.append(mileSet);
    d.cards.forEach(card => addCard(card)); d.milestones.forEach(m => addMilestone(m));

    const reason = field(form, 'Lý do thay đổi (ghi vào nhật ký kiểm toán)', 'ce-reason', 'text', { required: '', maxlength: '500' });
    reason.value = event ? '' : 'Tạo sự kiện thẻ';
    const notices = feedback(form);
    const submit = node('button', event ? 'Lưu thay đổi' : 'Tạo bản nháp', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    surface.dialog.append(form);
    function applyLocks() { for (const control of locked) { if (safe) { control.disabled = true; } } refreshCounts(); }
    applyLocks(); surface.show(nameVi);

    function read() {
      const startMs = safe ? d.startsAtEpochMillis : fromInput(start.value), endMs = fromInput(end.value), claimMs = fromInput(claimEnd.value);
      if (![startMs, endMs, claimMs].every(Number.isFinite)) throw new Error('Nhập đủ ngày giờ bắt đầu, kết thúc và hết hạn nhận quà.');
      if (!(startMs < endMs && endMs <= claimMs)) throw new Error('Thời gian phải theo thứ tự: bắt đầu < kết thúc ≤ hết hạn nhận quà.');
      const cards = [...cardRows.children].map(row => row.read());
      if (cards.length < 4 || cards.length > 12) throw new Error('Sự kiện cần 4–12 thẻ.');
      if (new Set(cards.map(c => c.code)).size !== cards.length) throw new Error('Mã thẻ không được trùng.');
      const milestones = [...mileRows.children].map(row => row.read());
      if (!milestones.length) throw new Error('Cần ít nhất một mốc thưởng.');
      const tooHigh = milestones.find(m => m.distinctCards > cards.length);
      if (tooHigh) throw new Error(`Mốc ${tooHigh.distinctCards} vượt quá số thẻ của bộ (${cards.length}).`);
      return {
        ...d, nameVi: nameVi.value.trim(), nameEn: nameEn.value.trim(), descriptionVi: descVi.value.trim(), descriptionEn: descEn.value.trim(),
        themeVi: themeVi.value.trim(), themeEn: themeEn.value.trim(), pushEnabled: push.checked,
        accentColor: color.value.toUpperCase(), startsAtEpochMillis: startMs, endsAtEpochMillis: endMs, claimEndsAtEpochMillis: claimMs,
        cards: safe ? d.cards.map((card, i) => ({ ...card, nameVi: cards[i].nameVi, nameEn: cards[i].nameEn })) : cards,
        milestones: safe ? d.milestones : milestones,
        drops: safe ? d.drops : { winChancePercent: Number(win.value), drawChancePercent: Number(draw.value), lossChancePercent: Number(loss.value),
          cardsPerMatchDrop: Number(perDrop.value), matchTypes: modeBoxes.filter(b => b.checked).map(b => b.value), checkInCards: Number(checkIn.value) },
        exchange: safe ? d.exchange : { cost: Number(cost.value), excludedRarities: excluded.filter(b => b.checked).map(b => b.value) },
      };
    }

    const request = modalTask(surface);
    form.addEventListener('submit', async submitEvent => {
      submitEvent.preventDefault(); notices.clear();
      const invalid = [...form.querySelectorAll('input, textarea, select')].find(control => !control.disabled && !control.checkValidity());
      if (invalid) { invalid.reportValidity(); invalid.focus(); return; }
      let definition;
      try { definition = read(); } catch (error) { notices.fail(error, true); return; }
      const task = request(); surface.pending(true); submit.disabled = true; notices.status.textContent = 'Đang lưu…';
      try {
        const payload = { expectedVersion: event?.version ?? 0, reason: reason.value.trim(), definition };
        const saved = event ? await api(path(event.id), task, payload, 'PUT') : await api(base, task, payload, 'POST');
        if (!task.current()) return;
        surface.finish(); detail(saved.id, event ? 'Đã lưu thay đổi.' : 'Đã tạo bản nháp. Tiếp theo: tải ảnh thẻ và banner.');
      } catch (error) {
        if (!task.current() || error.name === 'AbortError') return;
        if (!reloadOnConflict(notices, error, surface, event?.id)) notices.fail(new Error(translate(error.message)), true);
      } finally {
        if (task.current()) { surface.pending(false); submit.disabled = false; applyLocks(); }
      }
    });
  }

  // ── Artwork upload ──────────────────────────────────────────────────────
  function uploadImages(event, opener) {
    const surface = modal('Tải ảnh thẻ và banner', opener);
    surface.dialog.classList.add('event-modal', 'card-event-modal');
    const form = node('form', null, { class: 'stack modal-form' });
    const keys = [...event.definition.cards.map(c => c.code), 'banner'];
    form.append(node('p', 'Chọn một hoặc nhiều tệp PNG ≤ 256 KB. Tên tệp phải trùng mã thẻ (ví dụ noel26_snowman.png); tệp có đuôi _banner là banner. Thẻ: ảnh vuông 256–1024 px, nền trong suốt. Banner: tỉ lệ 2:1, ví dụ 1080×540, không chữ.', { class: 'muted' }));
    const files = field(form, 'Tệp PNG', 'ce-images', 'file', { accept: 'image/png,.png', multiple: '', required: '' });
    const plan = node('ul', null, { class: 'card-event-upload-plan', 'aria-live': 'polite' }); form.append(plan);
    const reason = field(form, 'Lý do (ghi vào nhật ký kiểm toán)', 'ce-image-reason', 'text', { required: '', maxlength: '500' });
    reason.value = event.images && Object.keys(event.images).length ? 'Cập nhật ảnh sự kiện' : 'Tải ảnh sự kiện';
    const notices = feedback(form);
    const submit = node('button', 'Tải lên', { type: 'submit', class: 'primary', disabled: '' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    surface.dialog.append(form); surface.show(files);
    let ready = [];

    const keyFor = name => {
      const base = name.toLowerCase().replace(/\.png$/, '');
      if (keys.includes(base)) return base;
      if (base === 'banner' || base.endsWith('_banner')) return 'banner';
      return null;
    };
    async function check(file, key) {
      if (file.size > maxPngBytes) throw new Error('lớn hơn 256 KB');
      const bitmap = await createImageBitmap(file);
      try {
        const { width, height } = bitmap;
        if (key === 'banner') { if (width < 720 || width > 2160 || Math.abs(height * 2 - width) > width * 0.1) throw new Error(`banner ${width}×${height}, cần tỉ lệ 2:1, rộng 720–2160 px`); }
        else if (width !== height || width < 256 || width > 1024) throw new Error(`ảnh ${width}×${height}, cần vuông 256–1024 px`);
        return `${width}×${height}, ${Math.round(file.size / 1024)} KB`;
      } finally { bitmap.close(); }
    }
    files.addEventListener('change', async () => {
      const selected = [...files.files]; ready = []; plan.replaceChildren(); submit.disabled = true; notices.clear();
      const seen = new Set();
      for (const file of selected) {
        const key = keyFor(file.name), item = node('li', `${file.name}: đang kiểm tra…`); plan.append(item);
        try {
          if (!key) throw new Error('không khớp mã thẻ nào');
          if (seen.has(key)) throw new Error(`trùng với tệp khác cho ${key}`);
          const info = await check(file, key);
          if (files.files[0] !== selected[0]) return;
          seen.add(key); ready.push({ file, key }); item.textContent = `${file.name} → ${key === 'banner' ? 'banner' : 'thẻ ' + key} (${info})`; item.className = 'ok';
        } catch (error) {
          item.textContent = `${file.name}: ${error.name === 'InvalidStateError' ? 'không mở được ảnh' : error.message}`; item.className = 'bad';
        }
      }
      submit.disabled = !ready.length;
      notices.status.textContent = ready.length ? `${ready.length} ảnh sẵn sàng tải lên.` : 'Không có tệp hợp lệ.';
    });
    const request = modalTask(surface);
    form.addEventListener('submit', async submitEvent => {
      submitEvent.preventDefault(); if (!ready.length) return;
      if (!reason.checkValidity()) { reason.reportValidity(); return; }
      const task = request(); surface.pending(true); submit.disabled = true; notices.clear();
      let version = event.version, done = 0;
      try {
        for (const { file, key } of ready) {
          notices.status.textContent = `Đang tải ${done + 1}/${ready.length}: ${key}…`;
          const pngBase64 = await new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.addEventListener('load', () => resolve(reader.result.split(',')[1]), { once: true });
            reader.addEventListener('error', () => reject(new Error('Không thể đọc tệp PNG.')), { once: true });
            reader.readAsDataURL(file);
          });
          if (!task.current()) return;
          const saved = await api(`${path(event.id)}/images/${encodeURIComponent(key)}`, task, { expectedVersion: version, reason: reason.value.trim(), pngBase64 }, 'PUT');
          if (!task.current()) return;
          version = saved.version; done++;
        }
        surface.finish(); detail(event.id, `Đã tải ${done} ảnh.`);
      } catch (error) {
        if (!task.current() || error.name === 'AbortError') return;
        notices.fail(new Error(`Đã tải ${done}/${ready.length} ảnh. ${error.message}`), true);
        notices.error.append(' ', button('Đóng và tải lại', () => { surface.finish(); detail(event.id); }));
      } finally { if (task.current()) surface.pending(false); }
    });
  }

  // ── Publish / cancel / clone ────────────────────────────────────────────
  function confirmAction(event, action, opener) {
    const d = event.definition;
    const copy = {
      publish: ['Phát hành sự kiện thẻ', 'Phát hành', `Người chơi sẽ thấy “${d.nameVi}” trên Trang chủ từ bây giờ (sắp diễn ra) và nhận thẻ từ ${vnTime(d.startsAtEpochMillis)}. Sau khi bắt đầu, bộ thẻ, tỉ lệ và mốc thưởng sẽ bị khóa.`, 'Phát hành sự kiện'],
      cancel: ['Hủy sự kiện thẻ', 'Hủy sự kiện', event.state === 'DRAFT' ? 'Bản nháp sẽ chuyển sang Đã hủy và không sửa được nữa.' : 'Sự kiện biến mất khỏi app ngay; người chơi không đổi thẻ hay nhận quà được nữa. Quà đã nhận vẫn giữ nguyên. Không thể hoàn tác.', 'Sự cố cần dừng sự kiện'],
      clone: ['Nhân bản sự kiện', 'Tạo bản sao', 'Tạo bản nháp mới chép toàn bộ nội dung, bộ thẻ, mốc thưởng và ảnh. Sửa lại tên và thời gian trước khi phát hành.', 'Dùng làm mẫu'],
    }[action];
    const surface = modal(copy[0], opener);
    const form = node('form', null, { class: 'stack' });
    form.append(node('p', copy[2]));
    facts(form, [['Sự kiện', d.nameVi], ['Thời gian', `${vnTime(d.startsAtEpochMillis)} → ${vnTime(d.claimEndsAtEpochMillis)}`], ['Bộ thẻ', `${d.cards.length} thẻ, ${d.milestones.length} mốc`]]);
    const reason = field(form, 'Lý do (ghi vào nhật ký kiểm toán)', 'ce-action-reason', 'text', { required: '', maxlength: '500' }); reason.value = copy[3];
    const notices = feedback(form);
    const submit = node('button', copy[1], { type: 'submit', class: action === 'cancel' ? 'danger' : 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    surface.dialog.append(form); surface.show(reason);
    const request = modalTask(surface);
    form.addEventListener('submit', async submitEvent => {
      submitEvent.preventDefault(); if (!reason.checkValidity()) { reason.reportValidity(); return; }
      const task = request(); surface.pending(true); submit.disabled = true; notices.clear();
      try {
        const result = await api(`${path(event.id)}/${action}`, task, { expectedVersion: event.version, reason: reason.value.trim() });
        if (!task.current()) return;
        surface.finish();
        detail(result.id, { publish: 'Đã phát hành sự kiện.', cancel: 'Đã hủy sự kiện.', clone: 'Đã tạo bản nháp từ sự kiện cũ. Sửa tên và thời gian trước khi phát hành.' }[action]);
      } catch (error) {
        if (!task.current() || error.name === 'AbortError') return;
        if (!reloadOnConflict(notices, error, surface, event.id)) notices.fail(new Error(translate(error.message)), true);
      } finally { if (task.current()) { surface.pending(false); submit.disabled = false; } }
    });
  }

  list();
}
