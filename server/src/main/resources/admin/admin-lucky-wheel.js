const base = '/lucky-wheel';
const vietnam = 7 * 3600 * 1000;
const toInput = ms => new Date(ms + vietnam).toISOString().slice(0, 16);
const fromInput = value => { const ms = Date.parse(value + ':00Z'); return Number.isFinite(ms) ? ms - vietnam : NaN; };
const vnTime = ms => new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short', hourCycle: 'h23' }).format(ms);
const number = value => new Intl.NumberFormat('vi-VN').format(value);
const percent = weight => new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 }).format(weight / 100) + '%';
const kinds = { GOLD: 'Vàng', GEMS: 'Gem', XP: 'XP', PLAYS: 'Lượt chơi', COSMETIC: 'Khung / danh hiệu' };
const SLOT_COUNT = 8, TOTAL = 10000;

/** The wheel the owner approved in #189; the cosmetic slot waits for the "May Mắn" frame and title. */
function approvedWheel(catalog) {
  const frame = catalog.frames.find(item => item.id === 'frame_lucky_wheel')?.id ?? null;
  const title = catalog.titles.find(item => item.id === 'title_lucky_wheel')?.id ?? null;
  return {
    enabled: true, adSpinsPerDay: 3,
    slots: [
      { kind: 'GOLD', weight: 3600, amount: 100 }, { kind: 'XP', weight: 2000, amount: 25 },
      { kind: 'GEMS', weight: 500, amount: 1 }, { kind: 'PLAYS', weight: 1500, amount: 2 },
      { kind: 'XP', weight: 1200, amount: 50 }, { kind: 'GOLD', weight: 900, amount: 500 },
      { kind: 'GEMS', weight: 150, amount: 5 },
      { kind: 'COSMETIC', weight: 150, amount: 0, frameId: frame, titleId: title, duplicateGems: 10 },
    ],
  };
}

/**
 * Lucky wheel (issue #189): the live configuration, scheduled versions, daily statistics and, for the
 * Owner, an editor that publishes a new immutable version (now or at a chosen time).
 */
export function openLuckyWheel({ node, append, button, field, modal, feedback, shell, channel, api, role }) {
  const owner = () => role() === 'OWNER';
  let catalog = { frames: [], titles: [] };
  const nameOf = (list, id) => list.find(item => item.id === id)?.nameVi ?? id;

  function reward(slot) {
    if (slot.kind !== 'COSMETIC') return `${number(slot.amount)} ${kinds[slot.kind]}`;
    const parts = [];
    if (slot.frameId) parts.push(`Khung “${nameOf(catalog.frames, slot.frameId)}”`);
    if (slot.titleId) parts.push(`Danh hiệu “${nameOf(catalog.titles, slot.titleId)}”`);
    return (parts.join(' + ') || 'Chưa chọn khung/danh hiệu') + (slot.duplicateGems ? ` · đã có → ${number(slot.duplicateGems)} Gem/món` : '');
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
  function table(parent, caption, head, rows, numericFrom = 1, wide = false) {
    const t = node('table', null, { class: 'card-event-table lucky-wheel-table' + (wide ? ' wide' : '') });
    t.append(node('caption', caption, { class: 'sr-only' }));
    t.append(append(node('thead'), append(node('tr'), ...head.map((h, i) => node('th', h, i > 0 && i < numericFrom ? { scope: 'col', class: 'text' } : { scope: 'col' })))));
    const tbody = node('tbody');
    for (const row of rows) {
      const tr = node('tr');
      row.forEach((cell, i) => tr.append(i === 0 ? node('th', cell, { scope: 'row' }) : node('td', cell, i < numericFrom ? { class: 'text' } : {})));
      tbody.append(tr);
    }
    t.append(tbody);
    parent.append(append(node('div', null, { class: 'card-event-table-wrap' }), t));
  }
  function slotsTable(parent, definition) {
    table(parent, 'Các ô của vòng quay', ['Ô', 'Phần thưởng', 'Tỉ lệ'],
      definition.slots.map((slot, i) => [String(i + 1), reward(slot), percent(slot.weight)]), 2);
  }

  // ── Overview ────────────────────────────────────────────────────────────
  function overview(message = '') {
    const main = shell('Vòng quay may mắn', 'luckyWheel');
    main.append(node('p', 'Mỗi ngày người chơi có 1 lượt miễn phí và thêm lượt khi xem quảng cáo (reset 00:00 giờ Việt Nam). ' +
      'Máy chủ chọn ô theo tỉ lệ dưới đây. Mỗi lần xuất bản tạo một phiên bản mới, không sửa được phiên bản cũ.', { class: 'muted' }));
    const toolbar = node('div', null, { class: 'toolbar' });
    const notices = feedback(main), body = node('div', null, { class: 'stack lucky-wheel-body' });
    main.append(toolbar, body);
    let view = null;
    const editButton = button('Sửa và xuất bản', () => view && edit(view, editButton), { class: 'primary', disabled: '' });
    if (owner()) toolbar.append(editButton);
    const statsTask = channel();
    (async () => {
      const task = channel()();
      notices.status.textContent = 'Đang tải cấu hình…';
      try {
        view = await api(base, task); if (!task.current()) return;
        catalog = view.rewards;
        editButton.disabled = false;
        notices.status.textContent = message;
        render(body, view);
        loadStats(body, statsTask);
      } catch (error) { if (task.current()) notices.fail(error); }
    })();
  }

  function render(body, view) {
    body.replaceChildren();
    const live = section(body, 'Đang áp dụng');
    if (!view.live) {
      live.append(node('p', 'Chưa có cấu hình nào được xuất bản: vòng quay đang ẩn trong app.', { class: 'card-event-note' }));
    } else {
      const c = view.live, d = c.definition;
      if (!d.enabled) live.append(node('p', 'Phiên bản này đang TẮT vòng quay: app ẩn vòng quay.', { class: 'card-event-note' }));
      facts(live, [['Phiên bản', String(c.version)], ['Trạng thái', d.enabled ? 'Đang bật' : 'Đang tắt'],
        ['Lượt xem quảng cáo mỗi ngày', `Tối đa ${d.adSpinsPerDay}`], ['Áp dụng từ (giờ VN)', vnTime(c.effectiveFromEpochMillis)],
        ['Người xuất bản', c.publishedBy], ['Lý do', c.reason]]);
      slotsTable(live, d);
      const missing = d.slots.flatMap(s => [s.frameId && !catalog.frames.some(f => f.id === s.frameId) ? s.frameId : null,
        s.titleId && !catalog.titles.some(t => t.id === s.titleId) ? s.titleId : null]).filter(Boolean);
      if (missing.length) live.append(node('p', `Không còn trong danh mục: ${missing.join(', ')}. Người chơi trúng ô này sẽ nhận Gem đổi đồ trùng.`, { class: 'card-event-note' }));
    }
    if (view.scheduled.length) {
      const scheduled = section(body, 'Đã hẹn giờ', 'Các phiên bản sẽ tự áp dụng khi đến giờ.');
      for (const c of view.scheduled) {
        const box = append(node('div', null, { class: 'stack lucky-wheel-version' }),
          node('h3', `Phiên bản ${c.version} · từ ${vnTime(c.effectiveFromEpochMillis)}${c.definition.enabled ? '' : ' · TẮT vòng quay'}`),
          node('p', `${c.publishedBy} · ${c.reason}`, { class: 'muted' }));
        slotsTable(box, c.definition); scheduled.append(box);
      }
    }
    body.append(node('div', null, { class: 'lucky-wheel-stats-slot' }));
    const history = section(body, 'Lịch sử phiên bản', '20 phiên bản gần nhất.');
    if (!view.history.length) history.append(node('p', 'Chưa có phiên bản nào.', { class: 'muted' }));
    else table(history, 'Lịch sử phiên bản', ['Phiên bản', 'Áp dụng từ', 'Trạng thái', 'Người xuất bản', 'Lý do'],
      view.history.map(c => [String(c.version), vnTime(c.effectiveFromEpochMillis), c.definition.enabled ? 'Bật' : 'Tắt', c.publishedBy, c.reason]), 5, true);
  }

  async function loadStats(body, statsTask) {
    const slot = body.querySelector('.lucky-wheel-stats-slot');
    const stats = section(slot, 'Thống kê 14 ngày', 'Theo ngày giờ Việt Nam, mới nhất ở trên.');
    const status = node('p', 'Đang tải thống kê…', { class: 'muted', role: 'status' }); stats.append(status);
    const task = statsTask();
    try {
      const data = await api(base + '/stats?days=14', task); if (!task.current()) return;
      status.remove();
      const sum = key => data.days.reduce((total, day) => total + (day[key] ?? 0), 0);
      const metrics = node('dl', null, { class: 'metrics card-event-metrics' });
      for (const [label, value] of [['Lượt miễn phí', sum('freeSpins')], ['Lượt quảng cáo', sum('adSpins')], ['Lượt thưởng nhiệm vụ', sum('bonusSpins')], ['Vàng đã phát', sum('gold')], ['Gem đã phát', sum('gems')]])
        metrics.append(append(node('div', null, { class: 'metric' }), node('dt', label), node('dd', number(value))));
      stats.append(metrics);
      table(stats, 'Thống kê theo ngày', ['Ngày', 'Người chơi', 'Miễn phí', 'Quảng cáo', 'QC đã xem', 'Lượt thưởng', 'Vàng', 'Gem', 'XP', 'Lượt chơi', 'Trúng khung'],
        data.days.map(d => [d.day.split('-').reverse().join('/'), number(d.players), number(d.freeSpins), number(d.adSpins), number(d.adCredits), number(d.bonusSpins ?? 0),
          number(d.gold), number(d.gems), number(d.xp), number(d.plays), number(d.cosmeticWins)]), 1, true);
    } catch (error) {
      if (!task.current() || error.name === 'AbortError') return;
      status.textContent = 'Không tải được thống kê. Tải lại trang để thử lại.';
    }
  }

  // ── Editor (Owner) ──────────────────────────────────────────────────────
  function select(parent, label, name, options, value) {
    const wrapper = node('div', null, { class: 'field' }), control = node('select', null, { id: 'field-' + name, name });
    for (const [key, text] of options) control.append(node('option', text, { value: key }));
    control.value = value ?? ''; append(wrapper, node('label', label, { for: control.id }), control); parent.append(wrapper); return control;
  }

  function edit(view, opener) {
    const start = structuredClone(view.live?.definition ?? approvedWheel(catalog));
    const latest = view.history.reduce((max, c) => Math.max(max, c.version), 0);
    const surface = modal('Sửa và xuất bản vòng quay', opener);
    surface.dialog.classList.add('event-modal', 'card-event-modal');
    const form = node('form', null, { class: 'stack modal-form', novalidate: '' });
    form.append(node('p', view.live ? `Đang sửa từ phiên bản ${view.live.version}. Xuất bản sẽ tạo phiên bản ${latest + 1}.`
      : 'Đã điền sẵn bảng phần thưởng đã duyệt trong #189. Ô 8 cần chọn khung và danh hiệu “May Mắn” (tạo ở trang Khung avatar và Danh hiệu).', { class: 'muted' }));

    const general = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Chung'));
    const enabled = field(general, 'Bật vòng quay (tắt thì app ẩn vòng quay, lượt đã quay vẫn giữ trong lịch sử)', 'lw-enabled', 'checkbox');
    enabled.checked = start.enabled;
    const ads = field(general, 'Số lượt xem quảng cáo tối đa mỗi ngày (0–10)', 'lw-ads', 'number', { required: '', min: '0', max: '10', step: '1', inputmode: 'numeric' });
    ads.value = start.adSpinsPerDay;
    form.append(general);

    const slotsSet = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Tám ô (theo chiều kim đồng hồ, ô 1 ở đỉnh)'));
    slotsSet.append(node('p', 'Tỉ lệ tính theo %, tối đa 2 chữ số thập phân; tổng phải đúng 100%. Ô khung/danh hiệu: mỗi món người chơi đã có đổi thành số Gem nhập ở đây.', { class: 'muted' }));
    const total = node('p', '', { class: 'lucky-wheel-total', 'aria-live': 'polite' });
    const rows = node('div', null, { class: 'stack card-event-rows' });
    append(slotsSet, rows, total);
    const frameOptions = [['', 'Không'], ...catalog.frames.map(f => [f.id, `${f.nameVi} · ${f.id}`])];
    const titleOptions = [['', 'Không'], ...catalog.titles.map(t => [t.id, `${t.nameVi} · ${t.id}`])];
    const withSaved = (options, id) => id && !options.some(([key]) => key === id) ? [...options, [id, `${id} (không còn trong danh mục)`]] : options;
    const slotRows = start.slots.map((slot, i) => {
      const n = i + 1, row = node('div', null, { class: 'card-event-row-fields lucky-wheel-slot' });
      row.append(node('strong', `Ô ${n}`, { class: 'lucky-wheel-slot-index' }));
      const kind = select(row, 'Loại', `lw-kind-${n}`, Object.entries(kinds), slot.kind);
      const amount = field(row, 'Số lượng', `lw-amount-${n}`, 'number', { min: '0', max: '1000000', step: '1', inputmode: 'numeric' });
      amount.value = slot.kind === 'COSMETIC' ? '' : slot.amount;
      const rate = field(row, 'Tỉ lệ (%)', `lw-rate-${n}`, 'number', { required: '', min: '0.01', max: '100', step: '0.01', inputmode: 'decimal' });
      rate.value = String(slot.weight / 100);
      const frame = select(row, 'Khung avatar', `lw-frame-${n}`, withSaved(frameOptions, slot.frameId), slot.frameId);
      const title = select(row, 'Danh hiệu', `lw-title-${n}`, withSaved(titleOptions, slot.titleId), slot.titleId);
      const dup = field(row, 'Gem đổi mỗi món đã có', `lw-dup-${n}`, 'number', { min: '0', max: '1000', step: '1', inputmode: 'numeric' });
      dup.value = slot.duplicateGems ?? 0;
      const sync = () => {
        const cosmetic = kind.value === 'COSMETIC';
        row.classList.toggle('cosmetic', cosmetic);
        for (const control of [frame, title, dup]) control.closest('.field').hidden = !cosmetic;
        amount.closest('.field').hidden = cosmetic;
      };
      kind.addEventListener('change', () => { sync(); refresh(); });
      rate.addEventListener('input', refresh);
      sync(); rows.append(row);
      return {
        rate,
        read() {
          const weight = Math.round(Number(rate.value) * 100);
          if (kind.value === 'COSMETIC') return { kind: 'COSMETIC', weight, amount: 0, frameId: frame.value || null, titleId: title.value || null, duplicateGems: Number(dup.value) || 0 };
          return { kind: kind.value, weight, amount: Number(amount.value), frameId: null, titleId: null, duplicateGems: 0 };
        },
      };
    });
    function refresh() {
      const sum = slotRows.reduce((s, r) => s + (Math.round(Number(r.rate.value) * 100) || 0), 0);
      total.textContent = `Tổng tỉ lệ: ${percent(sum)}` + (sum === TOTAL ? '' : ` (còn ${sum < TOTAL ? 'thiếu' : 'thừa'} ${percent(Math.abs(TOTAL - sum))})`);
      total.classList.toggle('bad', sum !== TOTAL);
    }
    refresh();
    form.append(slotsSet);

    const when = append(node('fieldset', null, { class: 'stack card-event-fieldset' }), node('legend', 'Thời điểm áp dụng (giờ Việt Nam)'));
    const later = field(when, 'Hẹn giờ thay vì áp dụng ngay', 'lw-later', 'checkbox');
    const at = field(when, 'Áp dụng lúc', 'lw-at', 'datetime-local', {});
    at.value = toInput(view.serverNowEpochMillis + 3600 * 1000);
    const syncWhen = () => { at.closest('.field').hidden = !later.checked; };
    later.addEventListener('change', syncWhen); syncWhen();
    form.append(when);

    const reason = field(form, 'Lý do (ghi vào nhật ký kiểm toán)', 'lw-reason', 'text', { required: '', maxlength: '500' });
    const problems = node('ul', null, { class: 'card-event-problems', hidden: '' });
    const errors = feedback(form);
    form.insertBefore(problems, errors.status);
    const check = button('Kiểm tra', () => validate(), { class: 'secondary' });
    const submit = node('button', 'Xuất bản', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'toolbar' }), surface.cancel, check, submit));
    surface.dialog.append(form);

    const next = channel();
    const task = () => { const t = next(), current = t.current; t.current = () => current() && surface.dialog.isConnected && surface.dialog.open; return t; };
    const definition = () => ({ enabled: enabled.checked, adSpinsPerDay: Number(ads.value), slots: slotRows.map(r => r.read()) });
    function showProblems(list) {
      problems.replaceChildren(...list.map(text => node('li', text)));
      problems.hidden = !list.length;
    }
    async function validate() {
      const t = task(); errors.clear(); showProblems([]);
      errors.status.textContent = 'Đang kiểm tra…';
      try {
        const result = await api(base + '/validate', t, { definition: definition() }); if (!t.current()) return;
        showProblems(result.problems);
        errors.status.textContent = result.problems.length ? '' : 'Cấu hình hợp lệ, có thể xuất bản.';
        return result.problems.length === 0;
      } catch (error) { if (t.current()) errors.fail(error, true); return false; }
    }
    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (submit.disabled) return;
      errors.clear(); showProblems([]);
      const effective = later.checked ? fromInput(at.value) : null;
      if (!reason.value.trim()) { errors.fail(new Error('Nhập lý do thay đổi.'), true); reason.focus(); return; }
      if (later.checked && !(effective > Date.now())) { errors.fail(new Error('Chọn thời điểm áp dụng trong tương lai.'), true); at.focus(); return; }
      const t = task();
      surface.pending(true); submit.disabled = true; check.disabled = true;
      errors.status.textContent = 'Đang xuất bản…';
      try {
        await api(base + '/publish', t, { definition: definition(), effectiveFromEpochMillis: effective, expectedLatestVersion: latest, reason: reason.value.trim() });
        if (!t.current()) return;
        surface.pending(false); surface.finish();
        overview(later.checked ? `Đã hẹn giờ phiên bản ${latest + 1} lúc ${vnTime(effective)}.` : `Đã xuất bản phiên bản ${latest + 1}.`);
      } catch (error) {
        if (!t.current()) return;
        surface.pending(false); submit.disabled = false; check.disabled = false;
        if (error.code === 'LUCKY_WHEEL_INVALID') { showProblems(String(error.message).split('\n')); errors.status.textContent = ''; problems.scrollIntoView({ block: 'nearest' }); return; }
        errors.fail(error, true);
        if (error.status === 409 && error.code === 'STALE_VERSION') errors.error.append(' ', button('Tải lại', () => { surface.finish(); overview(); }));
      }
    });
    surface.show(enabled);
  }

  overview();
}
