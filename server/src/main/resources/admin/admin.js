'use strict';

// All credentials/CSRF and retry state live only in this document's memory.
const app = document.getElementById('app');
const roles = { OWNER: 'Owner', OPERATOR: 'Operator', SUPPORT: 'Support' };
const labels = {
  ANALYTICS_READ: 'Xem thống kê',
  REGISTERED: 'Đã đăng ký', GUEST: 'Khách', ACTIVE: 'Đang hoạt động', DELETED: 'Đã xóa', BLOCKED: 'Đã khóa', BANNED: 'Đã khóa',
  CASUAL: 'Đấu thường', RANKED: 'Đấu hạng', WIN: 'Thắng', LOSS: 'Thua', DRAW: 'Hòa',
  MATCH: 'Thưởng trận đấu', MATCH_REWARD: 'Thưởng trận đấu', DAILY_CHECK_IN: 'Điểm danh', MISSION: 'Nhiệm vụ',
  SEASON_REWARD: 'Thưởng mùa giải', CLAN_QUEST: 'Nhiệm vụ bang', CLAN_DONATION: 'Đóng góp bang',
  GOLD_EXCHANGE: 'Đổi Vàng', PLAY_CREDIT_EXCHANGE: 'Đổi lượt chơi', GIFT_CODE: 'Mã quà tặng',
  COSMETIC_PURCHASE: 'Mua vật phẩm', STORE_PURCHASE: 'Mua trong cửa hàng', STORE_REFUND: 'Hoàn tiền cửa hàng',
  TOURNAMENT_ENTRY: 'Phí tham gia giải', TOURNAMENT_ENTRY_REFUND: 'Hoàn phí giải', TOURNAMENT_ENTRY_REVERSED: 'Phí giải đã đảo',
  ADMIN_GIFT: 'Quà quản trị', COMPENSATION: 'Bồi hoàn',
  GIFT_LIST: 'Xem chiến dịch quà', GIFT_DETAIL: 'Xem báo cáo quà', GIFT_CREATE: 'Tạo bản nháp quà', GIFT_UPDATE: 'Sửa bản nháp quà',
  GIFT_PREVIEW: 'Xem trước quà', GIFT_PUBLISH: 'Công bố quà', GIFT_CANCEL: 'Hủy chiến dịch quà',
  AVATAR_FRAME_CREATE: 'Thêm khung avatar', AVATAR_FRAME_UPDATE: 'Sửa khung avatar',
  CARD_EVENT_CREATE: 'Tạo sự kiện thẻ', CARD_EVENT_UPDATE: 'Sửa sự kiện thẻ', CARD_EVENT_IMAGE: 'Tải ảnh sự kiện thẻ',
  CARD_EVENT_PUBLISH: 'Phát hành sự kiện thẻ', CARD_EVENT_CANCEL: 'Hủy sự kiện thẻ', CARD_EVENT_CLONE: 'Nhân bản sự kiện thẻ',
  EVENT_LIST: 'Xem sự kiện thưởng', EVENT_DETAIL: 'Xem chi tiết sự kiện', EVENT_CREATE: 'Tạo bản nháp sự kiện', EVENT_UPDATE: 'Sửa bản nháp sự kiện', EVENT_PREVIEW: 'Xem trước sự kiện', EVENT_SCHEDULE: 'Lên lịch sự kiện', EVENT_CANCEL: 'Hủy sự kiện',
  ANNOUNCEMENT_CREATE: 'Tạo bản nháp thông báo', ANNOUNCEMENT_UPDATE: 'Sửa bản nháp thông báo',
  ANNOUNCEMENT_PUBLISH: 'Công bố thông báo', ANNOUNCEMENT_CANCEL: 'Hủy thông báo', ANNOUNCEMENT_PUSH_UNKNOWN: 'Push thông báo chưa rõ kết quả',
  MAINTENANCE_READ: 'Xem trạng thái bảo trì', MAINTENANCE_UPDATE: 'Cập nhật bảo trì', MAINTENANCE_TRANSITION: 'Chuyển giai đoạn bảo trì',
  TOURNAMENT_MAINTENANCE_REFUND: 'Hoàn phí giải do bảo trì',
  ADMIN_LOGIN: 'Đăng nhập quản trị', ADMIN_LOGOUT: 'Đăng xuất quản trị', ADMIN_SESSION: 'Khôi phục phiên',
  ADMIN_BOOTSTRAP: 'Cấp Owner ban đầu', ADMIN_CREATE: 'Cấp tài khoản quản trị', ADMIN_ACCESS: 'Thay đổi quyền truy cập',
  ADMIN_LIST: 'Xem tài khoản quản trị', AUDIT_READ: 'Xem nhật ký kiểm toán', USER_SEARCH: 'Tra cứu người chơi',
  PLAYER_OVERVIEW: 'Xem tổng quan người chơi', USER_DETAIL: 'Xem hồ sơ người chơi', USER_MATCHES: 'Xem lịch sử trận', USER_WALLET: 'Xem lịch sử ví', USER_GIFTS: 'Xem nguồn quà',
  PLAYER_SUPPORT_CREATE: 'Tạo tài khoản người chơi để hỗ trợ',
  PLAYER_TEST_ACCOUNT: 'Đổi cờ tài khoản test', PLAYER_DELETE: 'Xoá tài khoản người chơi', PLAYER_TEST_PACK: 'Cấp gói full cho tài khoản test', ADMIN_TEST_PACK: 'Gói full tài khoản test',
  ADMIN_MFA_ENROLL: 'Bật xác thực hai lớp', ADMIN_MFA_FAILED: 'Mã xác thực sai', ADMIN_MFA_RESET: 'Đặt lại xác thực hai lớp',
  ADMIN_MFA_RECOVERY_CODE_USED: 'Đăng nhập bằng mã khôi phục', ADMIN_OFFLINE_RECOVERY: 'Khôi phục tài khoản ngoại tuyến',
  PUBLISH_APPROVAL_REQUESTED: 'Yêu cầu duyệt công bố vượt trần', PUBLISH_APPROVAL_GRANTED: 'Duyệt công bố vượt trần',
};
const label = value => Object.hasOwn(labels, value) ? labels[value] : value;
let session = null;
let sessionVersion = 0;
let viewVersion = 0;
let loggedOut = false;
let authRequests = 0;
const pending = new Set();
const aborted = () => new DOMException('Request superseded', 'AbortError');

function node(tag, text, attributes = {}) {
  const result = document.createElement(tag);
  if (text !== undefined && text !== null) result.textContent = String(text);
  for (const [name, value] of Object.entries(attributes)) result.setAttribute(name, value);
  return result;
}
function append(parent, ...children) { parent.append(...children); return parent; }
function button(text, action, attributes = {}) {
  const result = node('button', text, { type: 'button', ...attributes });
  if (action) result.addEventListener('click', action);
  return result;
}
// Decorative vectors use fixed paths; all server-provided content stays text-only.
function icon(name) {
  const paths = {
    analytics: 'M3 3h18v18H3z M7 17v-4 M12 17v-8 M17 17v-2',
    bolt: 'M13 2 4 14h7l-1 8 10-13h-7l1-7Z',
    users: 'M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM23 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75',
    accounts: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M12 6a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z M6 19.5a7 7 0 0 1 12 0',
    avatarFrames: 'M3 9V3h6 M15 3h6v6 M21 15v6h-6 M9 21H3v-6 M17 12a5 5 0 1 1-10 0 5 5 0 0 1 10 0Z',
    referrals: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M19 8v6 M22 11h-6',
    titles: 'M12 3l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.4 6.8 19.1l1-5.8-4.3-4.1 5.9-.9Z',
    audit: 'M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2 M9 5a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2v0a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2z M9 12h6 M9 16h6',
    arrow: 'M5 12h14M13 6l6 6-6 6',
    refresh: 'M20 11a8 8 0 0 0-14-5L3 9M3 3v6h6M4 13a8 8 0 0 0 14 5l3-3M15 15h6v6',
    logout: 'M9 3H4v18h5M9 12h12M17 8l4 4-4 4',
    lock: 'M7 10V7a5 5 0 0 1 10 0v3M5 10h14v12H5ZM12 15v3',
    close: 'M6 6l12 12M18 6 6 18',
    previous: 'M15 6l-6 6 6 6',
    next: 'M9 6l6 6-6 6',
    back: 'M19 12H5M11 6l-6 6 6 6',
    edit: 'm16 3 5 5M4 20l4-1L21 6a2 2 0 0 0-3-3L5 16l-1 4Z',
    eye: 'M2 12s3-7 10-7 10 7 10 7-3 7-10 7S2 12 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z',
    search: 'M21 21l-5-5M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z',
    add: 'M12 5v14M5 12h14',
    gifts: 'M3 8h18v4H3ZM5 12v9h14v-9M12 8v13M12 8H7a3 3 0 1 1 3-3l2 3ZM12 8h5a3 3 0 1 0-3-3l-2 3Z',
    maintenance: 'M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z M9 15l-4 4 M19 5l-1 1',
    missions: 'M4 3h16v18H4z M8 8l2 2 4-4 M8 15h8',
    luckyWheel: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Z M12 2v20 M2 12h20 M4.9 4.9l14.2 14.2 M19.1 4.9 4.9 19.1 M12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5Z',
    cardEvents: 'M8 3h11a2 2 0 0 1 2 2v12 M4 7h11a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7Z M10.5 11.5l.9 1.8 2 .3-1.45 1.4.35 2-1.8-.95-1.8.95.35-2-1.45-1.4 2-.3z',
    clanRace: 'M8 3h8v6a4 4 0 0 1-8 0z M8 5H4v3a4 4 0 0 0 4 4 M16 5h4v3a4 4 0 0 1-4 4 M12 13v5 M7 21h10 M9 18h6',
    events: 'M3 4h18v18H3z M16 2v4 M8 2v4 M3 10h18 M12 12.5l.8 1.6 1.8.3-1.3 1.3.3 1.8-1.6-.8-1.6.8.3-1.8-1.3-1.3 1.8-.3z',
    moderation: 'M5 3h14v11l-7 7-7-7V3ZM9 11l2 2 4-4',
    announcements: 'M3 11l18-5v12L3 14v-3z M11.6 16.8a3 3 0 1 1-5.8-1.6',
    coin: 'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 7v10M15 9h-4a2 2 0 0 0 0 4h2a2 2 0 0 1 0 4H9',
    star: 'm12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9L12 3Z',
    speedometer: 'M12 2a10 10 0 0 0-10 10c0 4.1 2.5 7.6 6.1 9.2l1.6-3.2a6 6 0 1 1 4.6 0l1.6 3.2C19.5 19.6 22 16.1 22 12A10 10 0 0 0 12 2z M12 8v4l3 2',
    sliders: 'M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6',
    barchart: 'M3 3h18v18H3z M8 17v-4M12 17v-8M16 17v-2',
    trending: 'M23 6l-9.5 9.5-5-5L1 18',
    clock: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20ZM12 6v6l4 2',
    trophy: 'M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0V4ZM17 6h3a2 2 0 0 1 2 2 5 5 0 0 1-5 5M7 6H4a2 2 0 0 0-2 2 5 5 0 0 0 5 5',
  };
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  for (const [key, value] of Object.entries({ viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.7', 'stroke-linecap': 'round', 'stroke-linejoin': 'round', 'aria-hidden': 'true', focusable: 'false', class: 'icon' })) svg.setAttribute(key, value);
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path'); path.setAttribute('d', paths[name] || paths.bolt); svg.append(path);
  return svg;
}
function brand() {
  return append(node('div', null, { class: 'brand' }), append(node('span', null, { class: 'brand-mark' }), icon('bolt')), node('span', 'FastToWin'));
}
function portraitAvatar(seed, size = 44) {
  const svgNS = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(svgNS, 'svg');
  svg.setAttribute('viewBox', '0 0 48 48');
  svg.setAttribute('width', String(size));
  svg.setAttribute('height', String(size));
  svg.setAttribute('class', 'avatar portrait-avatar');
  svg.setAttribute('aria-hidden', 'true');
  svg.setAttribute('focusable', 'false');

  const defs = document.createElementNS(svgNS, 'defs');
  const clipId = 'clip-avatar-' + Math.random().toString(36).slice(2, 9);
  const clipPath = document.createElementNS(svgNS, 'clipPath');
  clipPath.setAttribute('id', clipId);
  const clipCircle = document.createElementNS(svgNS, 'circle');
  clipCircle.setAttribute('cx', '24');
  clipCircle.setAttribute('cy', '24');
  clipCircle.setAttribute('r', '24');
  clipPath.append(clipCircle);
  defs.append(clipPath);
  svg.append(defs);

  const group = document.createElementNS(svgNS, 'g');
  group.setAttribute('clip-path', `url(#${clipId})`);

  const bgs = ['#cbd5e1', '#fbcfe8', '#fed7aa', '#e2e8f0', '#bbf7d0', '#ddd6fe'];
  const skinTones = ['#fbd38d', '#f6ad55', '#fed7d7', '#ed8936', '#fcddec', '#fbd38d'];
  const hairColors = ['#1e293b', '#4a3018', '#0f172a', '#78350f', '#18181b', '#334155'];
  const clothesColors = ['#1e293b', '#e2e8f0', '#3b82f6', '#475569', '#059669', '#6366f1'];

  const num = typeof seed === 'number' ? seed : String(seed).split('').reduce((acc, c) => acc + c.charCodeAt(0), 0);
  const idx = Math.abs(num) % bgs.length;

  const bg = document.createElementNS(svgNS, 'rect');
  bg.setAttribute('width', '48');
  bg.setAttribute('height', '48');
  bg.setAttribute('fill', bgs[idx]);
  group.append(bg);

  const clothes = document.createElementNS(svgNS, 'path');
  clothes.setAttribute('d', 'M 8 48 C 8 36, 16 33, 24 33 C 32 33, 40 36, 40 48 Z');
  clothes.setAttribute('fill', clothesColors[idx]);
  group.append(clothes);

  const neck = document.createElementNS(svgNS, 'rect');
  neck.setAttribute('x', '20');
  neck.setAttribute('y', '25');
  neck.setAttribute('width', '8');
  neck.setAttribute('height', '9');
  neck.setAttribute('fill', skinTones[idx]);
  group.append(neck);

  const head = document.createElementNS(svgNS, 'ellipse');
  head.setAttribute('cx', '24');
  head.setAttribute('cy', '21');
  head.setAttribute('rx', '9.5');
  head.setAttribute('ry', '11.5');
  head.setAttribute('fill', skinTones[idx]);
  group.append(head);

  const hair = document.createElementNS(svgNS, 'path');
  if (idx % 2 === 1) {
    hair.setAttribute('d', 'M 13 23 C 13 11, 35 11, 35 23 C 35 30, 33 36, 33 36 C 30 33, 31 22, 24 20 C 17 22, 18 33, 15 36 C 15 36, 13 30, 13 23 Z');
  } else {
    hair.setAttribute('d', 'M 14 20 C 14 11, 34 11, 34 20 C 33 16, 30 14, 24 14 C 18 14, 15 16, 14 20 Z');
  }
  hair.setAttribute('fill', hairColors[idx]);
  group.append(hair);

  if (idx === 2 || idx === 5) {
    const glasses = document.createElementNS(svgNS, 'path');
    glasses.setAttribute('d', 'M 18 20 A 3 3 0 1 0 22 20 M 26 20 A 3 3 0 1 0 30 20 M 22 20 L 26 20');
    glasses.setAttribute('stroke', '#0f172a');
    glasses.setAttribute('stroke-width', '1.5');
    glasses.setAttribute('fill', 'none');
    group.append(glasses);
  }

  svg.append(group);
  return svg;
}
function avatar(text, index) {
  const seed = typeof index === 'number' ? index : text;
  return portraitAvatar(seed);
}
function decoratedButton(text, action, name, attributes = {}) {
  const control = button(text, action, attributes); control.prepend(icon(name)); return control;
}
function iconButton(label, action, name, attributes = {}) {
  const { class: variant = '', ...rest } = attributes;
  const control = decoratedButton('', action, name, { class: ('icon-button ' + variant).trim(), 'aria-label': label, 'data-tooltip': label, ...rest });
  const tooltip = append(node('span', null, { class: 'tooltip', 'aria-hidden': 'true' }), node('span', control.getAttribute('data-tooltip'), { class: 'tooltip-label' }));
  tooltip.addEventListener('click', event => { event.preventDefault(); event.stopPropagation(); });
  control.append(tooltip);
  for (const event of ['pointerenter', 'focus']) control.addEventListener(event, () => control.removeAttribute('data-tooltip-dismissed'));
  return control;
}
document.addEventListener('keydown', event => {
  if (event.key === 'Escape') document.querySelectorAll('.icon-button[data-tooltip]').forEach(control => control.setAttribute('data-tooltip-dismissed', ''));
});
document.addEventListener('click', event => {
  const target = event.target;
  if (target instanceof HTMLInputElement && (target.type === 'date' || target.type === 'datetime-local')) {
    if (!target.disabled && !target.readOnly && typeof target.showPicker === 'function') {
      try { target.showPicker(); } catch {}
    }
  }
});
let modalSequence = 0;
function modal(title, restoreFocus = document.activeElement) {
  const headingId = 'modal-heading-' + ++modalSequence;
  const dialog = node('dialog', null, { class: 'modal', 'aria-labelledby': headingId });
  const opener = restoreFocus;
  let busy = false;
  const dismiss = () => { if (!busy) dialog.close(); };
  const close = iconButton('Đóng hộp thoại', dismiss, 'close');
  const cancel = button('Hủy', dismiss, { class: 'text-button' });
  const header = append(node('div', null, { class: 'modal-header' }), node('h2', title, { id: headingId }), close);
  dialog.append(header);
  dialog.addEventListener('cancel', event => { event.preventDefault(); dismiss(); });
  dialog.addEventListener('keydown', event => {
    if (event.key !== 'Tab') return;
    const controls = [...dialog.querySelectorAll('button, input, select, textarea, [tabindex="0"]')].filter(control => !control.disabled && control.getClientRects().length);
    const first = controls[0], last = controls.at(-1);
    if (!first) { event.preventDefault(); return; }
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
    else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
  });
  dialog.addEventListener('click', event => {
    if (event.target !== dialog) return;
    const bounds = dialog.getBoundingClientRect();
    if (event.clientX < bounds.left || event.clientX > bounds.right || event.clientY < bounds.top || event.clientY > bounds.bottom) dismiss();
  });
  dialog.addEventListener('close', () => {
    for (const field of dialog.querySelectorAll('input[type="password"]')) field.value = '';
    dialog.replaceChildren(); dialog.remove();
    if (opener?.isConnected && !document.querySelector('dialog[open]')) opener.focus();
  });
  return { dialog, cancel,
    show(firstField) { app.append(dialog); dialog.showModal(); firstField.focus(); },
    finish() { dialog.close(); },
    pending(value) {
      busy = value; close.disabled = value; cancel.disabled = value;
      dialog.setAttribute('aria-busy', String(value));
      for (const field of dialog.querySelectorAll('input, select, textarea')) field.disabled = value;
    },
  };
}
function cancelRequests() { for (const controller of pending) controller.abort(); pending.clear(); }
function changeView() {
  viewVersion++; cancelRequests();
  for (const dialog of app.querySelectorAll('dialog[open]')) dialog.close();
  app.replaceChildren();
}
function feedback(parent) {
  const status = node('p', '', { role: 'status', class: 'status', 'aria-live': 'polite' });
  const error = node('div', '', { role: 'alert', class: 'alert', tabindex: '-1' });
  append(parent, status, error);
  return { status, error, clear() { status.textContent = ''; error.textContent = ''; }, fail(e, focus = false) {
    status.textContent = ''; error.textContent = e.message || 'Không thể kết nối. Vui lòng thử lại.';
    if (focus) error.focus();
  } };
}
function field(form, label, name, type = 'text', attributes = {}) {
  const wrapper = node(type === 'checkbox' ? 'label' : 'div', null, { class: type === 'checkbox' ? 'checkbox' : 'field' });
  const id = `field-${name}`;
  const input = node(type === 'textarea' ? 'textarea' : 'input', null, { id, name, ...(type === 'textarea' ? {} : { type }), ...attributes });
  append(wrapper, node(type === 'checkbox' ? 'span' : 'label', label, type === 'checkbox' ? {} : { for: id }), input); form.append(wrapper); return input;
}
function roleField(form, label, name) {
  const wrapper = node('div', null, { class: 'field' });
  const input = node('select', null, { id: `field-${name}`, name });
  for (const [value, text] of Object.entries(roles)) input.append(node('option', text, { value }));
  append(wrapper, node('label', label, { for: input.id }), input); form.append(wrapper); return input;
}
const utcDate = (value, missing = 'Chưa có dữ liệu') => value == null
  ? missing : new Date(value).toISOString().replace('T', ' ').replace('Z', ' UTC');
const amount = value => new Intl.NumberFormat('vi-VN').format(value);

// A channel fences success, errors and finally callbacks from older requests.
function channel() {
  let sequence = 0;
  let previous;
  return () => {
    previous?.abort();
    const controller = new AbortController(); previous = controller; pending.add(controller);
    const s = sessionVersion, v = viewVersion, n = ++sequence;
    const current = () => !controller.signal.aborted && s === sessionVersion && v === viewVersion && n === sequence;
    return { controller, current, sessionVersion: s };
  };
}
const navigationRequest = channel();
function beginNavigation(title, section) {
  // Every destination's shell advances the shared view fence synchronously.
  // Keep navigation available, but remove the outgoing private view before import.
  const notices = feedback(shell(title, section));
  notices.status.textContent = 'Đang tải…';
  return { task: navigationRequest(), notices };
}
async function api(path, task, payload, csrf = session?.csrfToken, method = 'POST', liveness = false) {
  let authRequest = false;
  try {
    let controller;
    try {
      const network = await import('./admin-network.js');
      controller = await network.ensureAdminNetwork();
    } catch {
      if (task.current()) showNetworkBlocked();
      throw aborted();
    }
    if (!task.current() || (navigator.serviceWorker?.controller ?? null) !== controller) throw aborted();
    authRequest = path === '/login' || path === '/login/mfa' || path === '/logout';
    if (authRequest) authRequests++;
    const response = await fetch(liveness ? '/health' : '/admin/api' + path, {
      credentials: 'same-origin', cache: 'no-store', signal: task.controller.signal,
      ...(payload === undefined ? {} : { method, headers: { 'Content-Type': 'application/json', ...(csrf ? { 'X-Admin-CSRF': csrf } : {}) }, body: JSON.stringify(payload) }),
    });
    if (!task.current()) throw aborted();
    if ((navigator.serviceWorker?.controller ?? null) !== controller) throw new Error('Kết nối đã thay đổi. Kết quả chưa được xác nhận; vui lòng thử lại.');
    const body = liveness ? await response.text() : await response.json();
    if (!task.current()) throw aborted();
    if ((navigator.serviceWorker?.controller ?? null) !== controller) throw new Error('Kết nối đã thay đổi. Kết quả chưa được xác nhận; vui lòng thử lại.');
    if (response.status === 401 && session) { showLogin('Phiên quản trị đã hết hạn. Vui lòng đăng nhập lại.'); throw aborted(); }
    if (response.status === 403 && session && path !== '/session') { restore(); throw aborted(); }
    if (!response.ok) { const error = new Error(typeof body.message === 'string' ? body.message : 'Yêu cầu không thành công. Vui lòng thử lại.'); error.status = response.status; error.code = body.code; throw error; }
    return body;
  } catch (error) {
    if (!task.current()) throw aborted();
    if (error.name === 'AbortError') throw error;
    if (error instanceof TypeError || error instanceof SyntaxError) throw new Error('Không thể kết nối. Vui lòng thử lại.');
    throw error;
  } finally { if (authRequest) authRequests--; pending.delete(task.controller); }
}
function showNetworkBlocked() {
  sessionVersion++; session = null; changeView();
  const main = node('main', null, { id: 'main', class: 'panel login stack' });
  append(main, node('h1', 'Cần cập nhật trang quản trị'), node('p', 'Chưa thể kết nối an toàn. Kiểm tra mạng rồi thử lại; nếu vẫn lỗi, đóng các thẻ của trang này và mở lại.', { role: 'alert' }), button('Thử lại', restore));
  app.append(main);
}
function shell(title, section) {
  changeView();
  const header = node('header', null, { class: 'header' });
  header.append(brand());
  const identity = node('div', null, { class: 'identity' });
  append(identity,
    node('span', roles[session.admin.role], { class: 'role' }),
    avatar(session.admin.email),
    append(node('div', null, { class: 'identity-info' }), node('span', session.admin.email)),
    button('Logout', logout, { class: 'logout-button', 'aria-label': 'Đăng xuất' })
  );
  header.append(identity);
  const layout = node('div', null, { class: 'layout' });
  const nav = node('nav', null, { 'aria-label': 'Quản trị' });
  const links = [['users', 'Người chơi', directory]];
  if (session.admin.role !== 'SUPPORT') links.push(['analytics', 'Thống kê', analytics]);
  links.push(['maintenance', 'Bảo trì', maintenance]);
  if (session.admin.role !== 'SUPPORT') links.push(['gifts', 'Quà admin', giftCampaigns]);
  if (session.admin.role === 'OWNER') links.push(['giftCodes', 'Mã quà tặng', giftCodes]);
  if (session.admin.role !== 'SUPPORT') links.push(['events', 'Sự kiện thưởng', rewardEvents]);
  if (session.admin.role !== 'SUPPORT') links.push(['cardEvents', 'Sự kiện thẻ', cardEvents]);
  if (session.admin.role !== 'SUPPORT') links.push(['luckyWheel', 'Vòng quay may mắn', luckyWheel]);
  if (session.admin.role !== 'SUPPORT') links.push(['missions', 'Nhiệm vụ', missions]);
  if (session.admin.role !== 'SUPPORT') links.push(['clanRace', 'Đua top bang', clanRace]);
  if (session.admin.role !== 'SUPPORT') links.push(['referrals', 'Mời bạn bè', referrals]);
  if (session.admin.role === 'OWNER') links.push(['avatarFrames', 'Khung avatar', avatarFrames], ['titles', 'Danh hiệu', titles]);
  links.push(['announcements', 'Thông báo', announcements]);
  links.push(['moderation', 'Kiểm duyệt', moderation]);
  if (session.admin.role === 'OWNER') links.push(['accounts', 'Tài khoản quản trị', accounts], ['audit', 'Nhật ký kiểm toán', audit]);
  for (const [key, label, action] of links) nav.append(decoratedButton(label, action, key, key === section ? { 'aria-current': 'page' } : {}));
  const main = node('main', null, { id: 'main', class: 'panel stack page-' + section, tabindex: '-1' });
  main.append(node('h1', title));
  append(layout, nav, main); append(app, header, layout);
  return main;
}
async function analytics() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Thống kê', 'analytics');
  try {
    const { openAnalytics } = await import('./admin-analytics.js');
    if (!task.current()) return;
    openAnalytics({ node, append, button, iconButton, field, modal, feedback, shell, channel,
      role: () => session?.admin.role,
      api: (path, request) => api(path, request),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải thống kê. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function maintenance() {
  if (!session) return;
  const { task, notices } = beginNavigation('Bảo trì', 'maintenance');
  try {
    const { openMaintenance } = await import('./admin-maintenance.js');
    if (!task.current()) return;
    openMaintenance({ node, append, button, iconButton, field, modal, feedback, shell, channel,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
      health: request => api('/health', request, undefined, undefined, 'GET', true),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải quản lý bảo trì. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function giftCampaigns() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Quà admin', 'gifts');
  try {
    const { openGiftCampaigns } = await import('./admin-gifts.js');
    if (!task.current()) return;
    openGiftCampaigns({ node, append, button, iconButton, field, modal, feedback, shell, channel, pagination, amount,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải chiến dịch quà. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function giftCodes() {
  if (session?.admin.role !== 'OWNER') return;
  const { task, notices } = beginNavigation('Mã quà tặng', 'giftCodes');
  try {
    const { openGiftCodes } = await import('./admin-gift-codes.js');
    if (!task.current()) return;
    openGiftCodes({ node, append, button, field, modal, feedback, shell, channel, pagination,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) {
    if (task.current() && error.name !== 'AbortError') notices.fail(error);
  } finally { pending.delete(task.controller); }
}
async function avatarFrames() {
  if (session?.admin.role !== 'OWNER') return;
  const { task, notices } = beginNavigation('Khung avatar', 'avatarFrames');
  try {
    const { openAvatarFrames } = await import('./admin-avatar-frames.js');
    if (!task.current()) return;
    openAvatarFrames({ node, append, button, field, modal, feedback, shell, channel,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) {
    if (task.current() && error.name !== 'AbortError') notices.fail(error);
  } finally { pending.delete(task.controller); }
}
async function referrals() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Mời bạn bè', 'referrals');
  try {
    const { openReferrals } = await import('./admin-referrals.js');
    if (!task.current()) return;
    openReferrals({ node, append, field, feedback, shell, channel, amount, canEdit: session.admin.role === 'OWNER',
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) {
    if (task.current() && error.name !== 'AbortError') notices.fail(error);
  } finally { pending.delete(task.controller); }
}
async function titles() {
  if (session?.admin.role !== 'OWNER') return;
  const { task, notices } = beginNavigation('Danh hiệu', 'titles');
  try {
    const { openTitles } = await import('./admin-titles.js');
    if (!task.current()) return;
    openTitles({ node, append, button, field, modal, feedback, shell, channel, icon,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) {
    if (task.current() && error.name !== 'AbortError') notices.fail(error);
  } finally { pending.delete(task.controller); }
}
async function rewardEvents() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Sự kiện thưởng', 'events');
  try {
    const { openRewardEvents } = await import('./admin-events.js');
    if (!task.current()) return;
    openRewardEvents({ node, append, button, icon, iconButton, field, modal, feedback, shell, channel, pagination, amount,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải sự kiện thưởng. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function cardEvents() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Sự kiện thẻ', 'cardEvents');
  try {
    const { openCardEvents } = await import('./admin-card-events.js');
    if (!task.current()) return;
    openCardEvents({ node, append, button, iconButton, field, modal, feedback, shell, channel,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải sự kiện thẻ. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function luckyWheel() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Vòng quay may mắn', 'luckyWheel');
  try {
    const { openLuckyWheel } = await import('./admin-lucky-wheel.js');
    if (!task.current()) return;
    openLuckyWheel({ node, append, button, field, modal, feedback, shell, channel,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải vòng quay may mắn. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function missions() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Nhiệm vụ', 'missions');
  try {
    const { openMissions } = await import('./admin-missions.js');
    if (!task.current()) return;
    openMissions({ node, append, button, iconButton, field, modal, feedback, shell, channel, pagination, amount,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải nhiệm vụ. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function clanRace() {
  if (!session || session.admin.role === 'SUPPORT') return;
  const { task, notices } = beginNavigation('Đua top bang', 'clanRace');
  try {
    const { openClanRace } = await import('./admin-clan-race.js');
    if (!task.current()) return;
    openClanRace({ node, append, button, iconButton, field, modal, feedback, shell, channel, pagination,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải tuần đua. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function announcements() {
  if (!session) return;
  const { task, notices } = beginNavigation('Thông báo', 'announcements');
  try {
    const { openAnnouncements } = await import('./admin-announcements.js');
    if (!task.current() || !session) return;
    openAnnouncements({ node, append, button, iconButton, field, modal, feedback, shell, channel,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải thông báo. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
async function moderation() {
  if (!session) return;
  const { task, notices } = beginNavigation('Kiểm duyệt', 'moderation');
  try {
    const { openModeration } = await import('./admin-moderation.js');
    if (!task.current() || !session) return;
    openModeration({ node, append, button, iconButton, field, modal, feedback, shell, channel, utcDate,
      role: () => session?.admin.role,
      api: (path, request, payload, method) => api(path, request, payload, session?.csrfToken, method),
    });
  } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(new Error('Không thể tải kiểm duyệt. Vui lòng thử lại.')); }
  finally { pending.delete(task.controller); }
}
function showLogin(message = '', blocked = false) {
  sessionVersion++; session = null; changeView();
  const header = node('header', null, { class: 'header' }); header.append(brand());
  const main = node('main', null, { id: 'main', class: 'panel login stack' });
  append(main, append(node('span', null, { class: 'login-mark' }), icon('lock')), node('p', 'Không gian quản trị', { class: 'eyebrow' }), node('h1', 'Đăng nhập quản trị'), node('p', 'Sử dụng tài khoản quản trị được Owner cấp.', { class: 'muted' }));
  const form = node('form', null, { class: 'stack' });
  const email = field(form, 'Email quản trị', 'email', 'email', { autocomplete: 'username', required: '', maxlength: '254' });
  const password = field(form, 'Mật khẩu', 'password', 'password', { autocomplete: 'current-password', required: '', maxlength: '128' });
  const notices = feedback(form); if (message) notices.error.textContent = message;
  const submit = node('button', 'Đăng nhập', { type: 'submit', class: 'primary' }); submit.disabled = blocked; form.append(submit);
  const request = channel(); let busy = false;
  form.addEventListener('submit', async event => {
    event.preventDefault(); if (busy || blocked) return;
    busy = true; submit.disabled = true; submit.textContent = 'Đang đăng nhập…'; notices.clear();
    const task = request();
    try {
      const result = await api('/login', task, { email: email.value.trim(), password: password.value }, null);
      password.value = '';
      if (result.mfa) { showMfa(result); return; }
      sessionVersion++; session = result; loggedOut = false; directory();
    } catch (error) { if (task.current() && error.name !== 'AbortError') { password.value = ''; notices.fail(error, true); } }
    finally { if (task.current()) { busy = false; submit.disabled = false; submit.textContent = 'Đăng nhập'; } }
  });
  const footerInfo = node('div', null, { class: 'login-footer' });
  append(footerInfo,
    append(node('span', null, { class: 'login-footer-security', 'aria-hidden': 'true' }), icon('lock')),
    node('span', 'FastToWin Management · Xác thực bảo mật phiên')
  );
  main.append(form, footerInfo);
  append(app, header, main);
}
// ADM-04: second sign-in step. The challenge token lives only in this closure and the
// session cookie is issued only after the code verifies.
function showMfa(challenge) {
  sessionVersion++; session = null; changeView();
  const enrolling = challenge.mfa === 'ENROLL';
  const header = node('header', null, { class: 'header' }); header.append(brand());
  const main = node('main', null, { id: 'main', class: 'panel login stack' });
  append(main, append(node('span', null, { class: 'login-mark' }), icon('lock')), node('p', 'Xác thực hai lớp', { class: 'eyebrow' }),
    node('h1', enrolling ? 'Bật xác thực hai lớp' : 'Nhập mã xác thực'),
    node('p', enrolling ? 'Tài khoản quản trị cần ứng dụng xác thực (Google Authenticator, Microsoft Authenticator…) trước khi tiếp tục.'
      : 'Mở ứng dụng xác thực và nhập mã 6 số hiện tại.', { class: 'muted' }));
  const form = node('form', null, { class: 'stack' });
  if (enrolling) {
    const steps = node('ol', null, { class: 'mfa-steps' });
    const secret = challenge.secret.match(/.{1,4}/g).join(' ');
    const key = node('code', secret, { class: 'mfa-secret', 'aria-label': 'Khóa thiết lập: ' + secret });
    const copied = node('span', '', { role: 'status', 'aria-live': 'polite', class: 'muted' });
    const copy = button('Sao chép khóa', async () => {
      try { await navigator.clipboard.writeText(challenge.secret); copied.textContent = 'Đã sao chép.'; }
      catch { copied.textContent = 'Không sao chép được; hãy nhập khóa thủ công.'; }
    }, { class: 'text-button' });
    append(steps,
      node('li', 'Trong ứng dụng xác thực, chọn thêm tài khoản và nhập khóa thiết lập bên dưới (loại: theo thời gian).'),
      append(node('li', null, { class: 'mfa-secret-row' }), key, copy, copied),
      append(node('li'), node('a', 'Hoặc mở trực tiếp trong ứng dụng xác thực trên thiết bị này', { href: challenge.otpauthUri })),
      node('li', 'Nhập mã 6 số mà ứng dụng hiển thị để hoàn tất.'));
    form.append(steps);
  }
  const code = field(form, 'Mã xác thực 6 số', 'mfa-code', 'text', {
    inputmode: 'numeric', autocomplete: 'one-time-code', pattern: '[0-9 ]{6,8}', maxlength: '8', required: '', 'aria-describedby': 'mfa-code-help',
  });
  form.append(node('p', 'Bạn có thể dán mã; khoảng trắng được bỏ qua.', { class: 'muted field-help', id: 'mfa-code-help' }));
  let recovery = null;
  const notices = feedback(form);
  const submit = node('button', enrolling ? 'Xác nhận và bật' : 'Xác nhận', { type: 'submit', class: 'primary' });
  const actions = node('div', null, { class: 'mfa-actions' });
  if (!enrolling) {
    const toggle = button('Dùng mã khôi phục', () => {
      const useRecovery = !recovery;
      code.closest('.field').hidden = useRecovery; code.required = !useRecovery; code.value = '';
      document.getElementById('mfa-code-help').hidden = useRecovery;
      if (useRecovery) {
        recovery = field(form, 'Mã khôi phục', 'mfa-recovery', 'text', { autocomplete: 'off', maxlength: '32', required: '', spellcheck: 'false' });
        form.insertBefore(recovery.closest('.field'), notices.status);
        toggle.textContent = 'Dùng mã từ ứng dụng'; recovery.focus();
      } else { recovery.closest('.field').remove(); recovery = null; toggle.textContent = 'Dùng mã khôi phục'; code.focus(); }
    }, { class: 'text-button' });
    actions.append(toggle);
  }
  actions.append(button('Quay lại đăng nhập', () => showLogin(), { class: 'text-button' }));
  append(form, submit, actions);
  const request = channel(); let busy = false;
  form.addEventListener('submit', async event => {
    event.preventDefault(); if (busy) return;
    busy = true; submit.disabled = true; const label = submit.textContent; submit.textContent = 'Đang xác minh…'; notices.clear();
    const task = request();
    const body = recovery ? { challengeToken: challenge.challengeToken, recoveryCode: recovery.value.trim() }
      : { challengeToken: challenge.challengeToken, code: code.value.replace(/\s/g, '') };
    try {
      const result = await api('/login/mfa', task, body, null);
      const established = { admin: result.admin, csrfToken: result.csrfToken };
      sessionVersion++; session = established; loggedOut = false;
      if (result.recoveryCodes?.length) showRecoveryCodes(result.recoveryCodes); else directory();
    } catch (error) {
      if (!task.current() || error.name === 'AbortError') return;
      if (error.code === 'MFA_CHALLENGE_EXPIRED') { showLogin(error.message); return; }
      code.value = ''; if (recovery) recovery.value = ''; notices.fail(error, true);
    } finally { if (task.current()) { busy = false; submit.disabled = false; submit.textContent = label; } }
  });
  main.append(form);
  append(app, header, main);
  code.focus();
}
function showRecoveryCodes(codes) {
  changeView();
  const header = node('header', null, { class: 'header' }); header.append(brand());
  const main = node('main', null, { id: 'main', class: 'panel login stack' });
  append(main, append(node('span', null, { class: 'login-mark' }), icon('lock')), node('p', 'Xác thực hai lớp đã bật', { class: 'eyebrow' }),
    node('h1', 'Lưu mã khôi phục'),
    node('p', 'Mỗi mã dùng được một lần khi bạn không có ứng dụng xác thực. Mã chỉ hiển thị lần này.', { class: 'muted' }));
  const list = node('ol', null, { class: 'recovery-codes', 'aria-label': 'Mã khôi phục' });
  for (const value of codes) list.append(node('li', value));
  const copied = node('span', '', { role: 'status', 'aria-live': 'polite', class: 'muted' });
  const copy = button('Sao chép tất cả', async () => {
    try { await navigator.clipboard.writeText(codes.join('\n')); copied.textContent = 'Đã sao chép.'; }
    catch { copied.textContent = 'Không sao chép được; hãy chép thủ công.'; }
  }, { class: 'text-button' });
  const form = node('form', null, { class: 'stack' });
  const saved = field(form, 'Tôi đã lưu các mã này ở nơi an toàn', 'recovery-saved', 'checkbox', { required: '' });
  const next = node('button', 'Tiếp tục', { type: 'submit', class: 'primary' }); next.disabled = true;
  saved.addEventListener('change', () => { next.disabled = !saved.checked; });
  form.append(next);
  form.addEventListener('submit', event => { event.preventDefault(); if (saved.checked) { list.replaceChildren(); directory(); } });
  append(main, list, append(node('div', null, { class: 'mfa-actions' }), copy, copied), form);
  append(app, header, main);
  copy.focus();
}
async function restore() {
  if (loggedOut) { showLogin(); return; }
  sessionVersion++; session = null; changeView();
  const main = node('main', null, { id: 'main', class: 'panel login' }); main.append(node('p', 'Đang kiểm tra phiên quản trị…', { role: 'status' })); app.append(main);
  const task = channel()();
  try { session = await api('/session', task); sessionVersion++; directory(); }
  catch (error) { if (task.current() && error.name !== 'AbortError') showLogin(error.message); }
}
async function logout() {
  const csrf = session?.csrfToken;
  loggedOut = true;
  // Hide sensitive data immediately; retain only the in-flight logout header.
  showLogin('Đang đăng xuất…', true);
  const task = channel()();
  try { await api('/logout', task, {}, csrf); if (task.current()) showLogin('Đã đăng xuất.'); }
  catch (error) { if (task.current() && error.name !== 'AbortError') showLogin('Dữ liệu đã được ẩn. Đăng xuất chưa được xác nhận; vui lòng thử lại bằng cách đăng nhập.'); }
}
function pagination(parent, data, load) {
  const pager = node('div', null, { class: 'pagination', role: 'group', 'aria-label': 'Phân trang' });
  const before = iconButton('Trang trước', () => load(data.page - 1), 'previous'); before.disabled = data.page === 0;
  const after = iconButton('Trang sau', () => load(data.page + 1), 'next'); after.disabled = (data.page + 1) * data.pageSize >= data.total;
  append(pager, node('span', `Trang ${data.page + 1} · ${amount(data.total)} mục`), before, after); parent.append(pager);
}
function countValue(value) {
  if (typeof value === 'number' && !Number.isSafeInteger(value)) return null;
  return value != null && /^\d+$/.test(String(value)) ? BigInt(value) : null;
}
function countLabel(value) { const n = countValue(value); return n == null ? '—' : n.toLocaleString('vi-VN'); }
function percentage(numerator, denominator) {
  const n = countValue(numerator), d = countValue(denominator);
  if (n == null || d == null || d === 0n) return null;
  return (n * 1000n + d / 2n) / d;
}
function percentLabel(tenths) {
  return tenths == null ? '—' : `${(tenths / 10n).toLocaleString('vi-VN')}${tenths % 10n ? ',' + tenths % 10n : ''}%`;
}
const bangkokDay = 86400000, bangkokOffset = 7 * 3600000;
const bangkokDate = value => new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Bangkok', day: '2-digit', month: '2-digit' }).format(new Date(value));
const bangkokTime = value => new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Bangkok', dateStyle: 'short', timeStyle: 'short', hourCycle: 'h23' }).format(new Date(value));
function createBarChart(points = []) {
  const svgNS = 'http://www.w3.org/2000/svg';
  const make = (tag, attributes = {}, text) => {
    const element = document.createElementNS(svgNS, tag);
    for (const [key, value] of Object.entries(attributes)) element.setAttribute(key, String(value));
    if (text != null) element.textContent = text;
    return element;
  };
  const svg = make('svg', { viewBox: '0 0 660 220', class: 'bar-chart-svg', 'aria-hidden': 'true', focusable: 'false' });
  const defs = make('defs');
  for (const [id, colors] of [['bar-gradient', ['#3b82f6', '#1d4ed8']], ['bar-gradient-active', ['#60a5fa', '#2563eb']]]) {
    const gradient = make('linearGradient', { id, x1: 0, y1: 0, x2: 0, y2: 1 });
    gradient.append(make('stop', { offset: '0%', 'stop-color': colors[0] }), make('stop', { offset: '100%', 'stop-color': colors[1] }));
    defs.append(gradient);
  }
  svg.append(defs);
  const known = points.map(p => countValue(p.value)).filter(n => n != null);
  const max = known.reduce((a, b) => a > b ? a : b, 0n);
  const step = max === 0n ? 1n : (max + 3n) / 4n, ceiling = step * 4n;
  const short = value => {
    if (value < 10000n) return value.toLocaleString('vi-VN');
    for (const [scale, suffix] of [[1000000000000n, 'T'], [1000000000n, 'B'], [1000000n, 'M'], [1000n, 'k']]) {
      if (value >= scale) return `${(value * 10n / scale) / 10n},${(value * 10n / scale) % 10n}${suffix}`;
    }
  };
  if (known.length) for (let i = 0; i <= 4; i++) {
    const y = 185 - i * 40;
    svg.append(make('text', { x: 40, y: y + 4, 'text-anchor': 'end', class: 'chart-axis-label' }, short(step * BigInt(i))),
      make('line', { x1: 46, y1: y, x2: 640, y2: y, class: 'chart-grid-line' }));
  }
  const width = points.length ? 574 / points.length : 82;
  points.forEach((point, i) => {
    const x = 54 + i * width + (width - 36) / 2, value = countValue(point.value);
    const active = i === points.length - 1;
    svg.append(make('rect', { x, y: 25, width: 36, height: 160, rx: 6, class: 'chart-bar-track' }));
    if (value != null) {
      const height = Number(value * 160000n / ceiling) / 1000;
      svg.append(make('rect', { x, y: 185 - height, width: 36, height, rx: 6,
        fill: `url(#${active ? 'bar-gradient-active' : 'bar-gradient'})`, class: 'chart-bar' + (active ? ' active' : '') }));
    }
    svg.append(make('text', { x: x + 18, y: value == null ? 174 : Math.max(17, 176 - Number(value * 160000n / ceiling) / 1000),
      'text-anchor': 'middle', class: 'chart-bar-value' + (active ? ' active' : '') }, value == null ? '—' : short(value)),
      make('text', { x: x + 18, y: 210, 'text-anchor': 'middle', class: 'chart-axis-label' + (active ? ' active-day' : '') }, bangkokDate(point.from)));
  });
  if (!points.length) svg.append(make('text', { x: 330, y: 110, 'text-anchor': 'middle', class: 'chart-axis-label' }, 'Chưa có dữ liệu biểu đồ'));
  return svg;
}

function directory(creationNotice = '') {
  if (!session) return;
  const main = shell('Người chơi', 'users');
  main.classList.add('page-directory');
  const support = session.admin.role === 'SUPPORT';
  if (typeof creationNotice === 'string' && creationNotice) main.append(node('p', creationNotice, { role: 'status', 'aria-live': 'polite' }));
  if (session.admin.role === 'OWNER') {
    const toolbar = node('div', null, { class: 'toolbar' });
    toolbar.append(button('Tạo tài khoản', createPlayer, { class: 'primary' })); main.append(toolbar);
  }
  function createPlayer() {
    const surface = modal('Tạo tài khoản người chơi');
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    form.append(node('p', 'Tài khoản hỗ trợ có thể đăng nhập và chơi ngay. Email vẫn chưa được xác minh; việc đặt lại mật khẩu và chứng minh email tiếp tục dùng quy trình hiện có.', { class: 'muted' }));
    const email = field(form, 'Email', 'support-player-email', 'email', { required: '', maxlength: '254', autocomplete: 'off' });
    const displayName = field(form, 'Tên hiển thị', 'support-player-name', 'text', { required: '', maxlength: '32', autocomplete: 'off' });
    const password = field(form, 'Mật khẩu ban đầu', 'support-player-password', 'password', { required: '', minlength: '12', maxlength: '128', autocomplete: 'new-password', 'aria-describedby': 'support-player-password-help' });
    form.append(node('p', '12–128 ký tự, gồm chữ hoa, chữ thường, chữ số và ký tự đặc biệt.', { class: 'muted field-help', id: 'support-player-password-help' }));
    const reason = field(form, 'Lý do hỗ trợ', 'support-player-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', 'Tạo tài khoản', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, '/users', () => ({ email: email.value.trim(), displayName: displayName.value.trim(), password: password.value, reason: reason.value.trim() }), () => {
      surface.finish(); directory('Đã tạo tài khoản hỗ trợ. Chưa xác minh email; người chơi có thể đăng nhập và chơi.');
    }, value => surface.pending(value));
    surface.show(email);
  }

  const metricsGrid = node('div', null, { class: 'dashboard-metrics-grid' });
  const metricValues = new Map(), insightValues = new Map();
  const kpiData = [
    { key: 'totalPlayers', val: '—', lbl: 'Tổng người chơi', icon: 'users' },
    { key: 'matchesToday', val: '—', lbl: 'Trận đấu hôm nay', icon: 'trending' },
    { key: 'iapPurchases', val: '—', lbl: 'Lượt mua IAP · 7 ngày', icon: 'sliders' },
    { key: 'registeredPlayers', val: '—', lbl: 'Tài khoản đã đăng ký', icon: 'barchart' },
    { key: 'iapBuyers', val: '—', lbl: 'Người mua IAP · 7 ngày', icon: 'users' },
    { key: 'rewardedAdViews', val: '—', lbl: 'Lượt xem quảng cáo thưởng · 7 ngày', icon: 'star' },
  ];
  for (const kpi of kpiData) {
    const card = node('div', null, { class: 'metric-card' });
    const info = node('div', null, { class: 'metric-info' });
    const value = node('span', kpi.val, { class: 'metric-val' }); metricValues.set(kpi.key, value);
    append(info, value, node('span', kpi.lbl, { class: 'metric-lbl' }));
    const iconWrap = node('div', null, { class: 'metric-icon-wrap', 'aria-hidden': 'true' });
    iconWrap.append(icon(kpi.icon));
    append(card, info, iconWrap);
    metricsGrid.append(card);
  }
  main.append(metricsGrid);

  const middleGrid = node('div', null, { class: 'dashboard-middle-grid' });
  const miniStack = node('div', null, { class: 'mini-cards-stack' });
  const miniData = [
    { key: 'registeredToday', val: '—', lbl: 'Đăng ký mới hôm nay', extraText: '', icon: 'speedometer' },
  ];
  for (const mini of miniData) {
    const card = node('div', null, { class: 'metric-card mini-card' });
    const info = node('div', null, { class: 'metric-info' });
    const labelSpan = append(node('span', mini.lbl, { class: 'metric-lbl' }), node('span', mini.extraText, { class: 'sr-only' }));
    const value = node('span', mini.val, { class: 'metric-val' }); metricValues.set(mini.key, value);
    append(info, value, labelSpan);
    const iconWrap = node('div', null, { class: 'metric-icon-wrap', 'aria-hidden': 'true' });
    iconWrap.append(icon(mini.icon));
    append(card, info, iconWrap);
    miniStack.append(card);
  }
  middleGrid.append(miniStack);

  const chartCard = node('div', null, { class: 'trend-chart-card' });
  const chartHeader = node('div', null, { class: 'chart-header-row' });
  const chartTitleWrap = node('div', null, { class: 'chart-title-wrap' });
  append(chartTitleWrap,
    node('h2', 'Hoạt động tài khoản theo ngày', { class: 'chart-title' }),
    node('span', '7 ngày gần nhất · Mỗi tài khoản được tính một lần mỗi ngày · UTC+7', { class: 'chart-subtitle muted' })
  );
  const chartBadge = node('div', null, { class: 'chart-meta-badge' });
  append(chartBadge,
    node('span', '—', { class: 'badge-growth' }),
    node('span', 'so với kỳ trước', { class: 'muted text-xs' })
  );
  append(chartHeader, chartTitleWrap, chartBadge);
  chartCard.append(chartHeader);
  const chartContent = node('div', null, { class: 'player-chart-content' }); chartContent.append(createBarChart());
  const sourceNote = node('p', support ? 'Support không có quyền xem số liệu tổng hợp.' : 'Đang tải số liệu từ hệ thống…', { class: 'muted text-xs', 'aria-live': 'polite' });
  chartCard.append(chartContent, sourceNote);
  const commerceNote = node('p', support ? 'Support không có quyền xem giao dịch tổng hợp.' : 'Đang tải nguồn IAP và quảng cáo thưởng…', { class: 'muted text-xs', 'aria-live': 'polite' });
  chartCard.append(commerceNote);
  middleGrid.append(chartCard);
  main.append(middleGrid);

  const insightsGrid = node('div', null, { class: 'player-insights-grid' });
  const insightsData = [
    { key: 'wins', title: 'Tỉ lệ thắng đã ghi nhận', desc: 'Trên tổng lượt thi đấu của người chơi', icon: 'trophy' },
    { key: 'played', title: 'Hồ sơ đã thi đấu', desc: 'Có ít nhất một trận được ghi nhận', icon: 'trending' },
    { key: 'clans', title: 'Thành viên bang hội', desc: 'Tỉ lệ hồ sơ đang thuộc một bang', icon: 'users' },
    { key: 'registered', title: 'Tỉ lệ tài khoản đăng ký', desc: 'Tài khoản đăng ký trên tổng hồ sơ', icon: 'accounts' },
  ];
  for (const item of insightsData) {
    const card = node('div', null, { class: 'player-insight-card' });
    const header = node('div', null, { class: 'insight-header' });
    append(header, node('span', item.title, { class: 'insight-title' }), append(node('span', null, { class: 'insight-icon-wrap', 'aria-hidden': 'true' }), icon(item.icon)));
    const value = node('div', '—', { class: 'insight-value' });
    const desc = node('p', item.desc, { class: 'insight-desc muted' });
    const progWrap = node('div', null, { class: 'insight-progress-wrap', 'aria-hidden': 'true' });
    const progBar = node('div', null, { class: 'insight-progress-bar' });
    const progFill = node('div', null, { class: 'insight-progress-fill' });
    progFill.style.width = '0%'; progBar.hidden = true;
    progBar.append(progFill);
    const meta = node('div', null, { class: 'insight-meta' });
    const left = node('span', '—'), right = node('span', '—');
    append(meta, left, right); insightValues.set(item.key, { value, progBar, progFill, left, right });
    append(progWrap, progBar, meta);
    append(card, header, value, desc, progWrap);
    insightsGrid.append(card);
  }
  main.append(insightsGrid);

  const aggregateRequest = channel();
  const setCount = (key, raw) => { metricValues.get(key).textContent = countLabel(raw); };
  function insight(key, numerator, denominator, left, right) {
    const refs = insightValues.get(key), pct = percentage(numerator, denominator);
    refs.value.textContent = percentLabel(pct); refs.left.textContent = left; refs.right.textContent = right;
    refs.progBar.hidden = pct == null;
    refs.progFill.style.width = `${pct == null ? 0 : Number(pct > 1000n ? 1000n : pct) / 10}%`;
  }
  async function loadDashboard() {
    if (support) return;
    const task = aggregateRequest(); let snapshotAt = Date.now(), overviewAvailable = false;
    try {
      const data = await api('/player-overview', task);
      if (!task.current()) return;
      overviewAvailable = true; snapshotAt = data.snapshotAt;
      for (const key of ['totalPlayers', 'matchesToday', 'registeredPlayers']) setCount(key, data[key]);
      for (const key of ['iapPurchases', 'iapBuyers', 'rewardedAdViews']) setCount(key, data.commerce?.[key]);
      const commerce = data.commerce;
      commerceNote.textContent = commerce && commerce.coverage !== 'UNAVAILABLE'
        ? `IAP và quảng cáo thưởng: ${bangkokTime(commerce.from)} → ${bangkokTime(commerce.until)} (không gồm mốc đến), UTC+7. Chỉ tính biên nhận mua hàng và lượt cấp thưởng đã xác minh còn lưu trong hệ thống; mỗi người mua IAP được tính một lần. Không phải doanh thu hoặc lượt hiển thị quảng cáo. Lần ghi nhận gần nhất: ${commerce.freshness == null ? 'chưa có dữ liệu' : bangkokTime(commerce.freshness)}.`
        : 'Nguồn IAP và quảng cáo thưởng chưa có dữ liệu; không thay bằng số 0.';
      insight('wins', data.recordedWins, data.recordedParticipations, `Thắng: ${countLabel(data.recordedWins)}`, `Thua: ${countLabel(data.recordedLosses)}`);
      insight('played', data.playedProfiles, data.totalPlayers, `Đã thi đấu: ${countLabel(data.playedProfiles)}`, `Tổng: ${countLabel(data.totalPlayers)}`);
      insight('clans', data.clanMembers, data.totalPlayers, `Thành viên: ${countLabel(data.clanMembers)}`, `Số bang: ${countLabel(data.clanCount)}`);
      insight('registered', data.registeredPlayers, data.totalPlayers, `Đăng ký: ${countLabel(data.registeredPlayers)}`, `Tổng: ${countLabel(data.totalPlayers)}`);
    } catch (error) {
      if (!task.current() || error.name === 'AbortError') return;
      commerceNote.textContent = 'Chưa tải được nguồn IAP và quảng cáo thưởng; vui lòng tải lại trang.';
    }
    try {
      const todayFrom = Math.floor((snapshotAt + bangkokOffset) / bangkokDay) * bangkokDay - bangkokOffset;
      const params = new URLSearchParams({ from: String(todayFrom - 6 * bangkokDay), until: String(snapshotAt), bucket: 'DAY', metric: 'ACTIVE_PLAYERS,REGISTRATIONS' });
      const data = await api('/analytics?' + params, task);
      if (!task.current()) return;
      const result = name => data.metrics.find(item => item.metric === name);
      const active = result('ACTIVE_PLAYERS'), registrations = result('REGISTRATIONS');
      const activeGroup = active?.groups.find(g => g.source === 'SERVER' && g.unit === 'PLAYERS');
      const registrationsGroup = registrations?.groups.find(g => g.source === 'SERVER' && g.unit === 'REGISTRATIONS');
      const points = activeGroup?.series || [];
      setCount('registeredToday', registrationsGroup?.series.find(p => p.from === todayFrom)?.value);
      const comparison = activeGroup?.comparison;
      const growth = comparison?.coverage?.status === 'COMPLETE' && active?.coverage?.every(c => c.status === 'COMPLETE') ? comparison.percentageChange : null;
      chartBadge.querySelector('.badge-growth').textContent = growth != null && /^-?\d+(\.\d+)?$/.test(growth)
        ? `${growth.startsWith('-') ? '' : '+'}${growth.replace('.', ',')}%` : '—';
      chartContent.replaceChildren(createBarChart(points));
      if (points.length) {
        const details = node('details'), table = node('table', null, { class: 'data-table' });
        const heading = append(node('tr'), node('th', 'Ngày · Giờ Việt Nam (UTC+7)', { scope: 'col' }), node('th', 'Tài khoản kết nối', { scope: 'col' }));
        table.append(append(node('thead'), heading)); const body = node('tbody');
        for (const p of points) body.append(append(node('tr'), node('td', bangkokDate(p.from)), node('td', countValue(p.value) == null ? 'Chưa có dữ liệu' : countLabel(p.value))));
        table.append(body); append(details, node('summary', 'Dữ liệu theo ngày'), table); chartContent.append(details);
      }
      const coverage = active?.coverage?.find(c => c.source === 'SERVER');
      const statuses = { COMPLETE: 'Đầy đủ', PARTIAL: 'Một phần', UNAVAILABLE: 'Chưa có dữ liệu' };
      const status = statuses[coverage?.status] || 'Chưa có dữ liệu';
      const registrationCoverage = registrations?.coverage?.find(c => c.source === 'SERVER');
      const registrationStatus = statuses[registrationCoverage?.status] || 'Chưa có dữ liệu';
      const registrationFreshness = registrationCoverage?.freshness == null ? 'chưa có dữ liệu' : bangkokTime(registrationCoverage.freshness);
      metricValues.get('registeredToday').title = `Nguồn đăng ký: ${registrationStatus}. Cập nhật: ${registrationFreshness}.`;

      sourceNote.textContent = `${overviewAvailable ? 'Hồ sơ: ' + bangkokTime(snapshotAt) + '. ' : 'Chưa tải được tổng quan hồ sơ. '}Nguồn hoạt động: ${status}. ${bangkokTime(data.range.from)} → ${bangkokTime(data.range.until)} (không gồm mốc đến), UTC+7. Cập nhật nguồn: ${coverage?.freshness == null ? 'chưa có dữ liệu' : bangkokTime(coverage.freshness)}. Nguồn đăng ký: ${registrationStatus}, cập nhật: ${registrationFreshness}; số của nguồn một phần chỉ là số đã ghi nhận. Lịch sử hoạt động lưu 90 ngày; không đồng nghĩa đang trực tuyến hoặc đang thi đấu.`;
    } catch (error) {
      if (task.current() && error.name !== 'AbortError') sourceNote.textContent = `${overviewAvailable ? 'Đã tải tổng quan hồ sơ. ' : 'Chưa tải được tổng quan hồ sơ. '}Không thể tải thống kê kết nối game. Vui lòng tải lại trang.`;
    } finally { pending.delete(task.controller); }
  }
  loadDashboard();

  const dirCard = node('div', null, { class: 'directory-card' });
  const help = node('p', support ? 'Support chỉ tìm bằng mã người chơi hoặc tên. Email được che bởi máy chủ.' : 'Tra cứu mã người chơi, tên hoặc email.', { class: 'muted', id: 'search-help' });
  dirCard.append(help);

  const form = node('form', null, { class: 'search' });
  const query = field(form, 'Tìm người chơi', 'query', 'search', { maxlength: '128', 'aria-describedby': 'search-help', autocomplete: 'off' });
  query.setAttribute('placeholder', support ? 'Nhập mã người chơi hoặc tên…' : 'Nhập mã người chơi, tên hoặc email…');
  const search = iconButton('Tìm kiếm', null, 'search', { type: 'submit', class: 'primary' });
  form.append(search);

  const searchBar = node('div', null, { class: 'search-bar-wrap' });
  searchBar.append(form);
  dirCard.append(searchBar);

  const notices = feedback(dirCard);
  const tableContainer = node('div', null, { class: 'table-container' });
  const tableHeader = node('div', null, { class: 'table-header-row', 'aria-hidden': 'true' });
  append(tableHeader,
    node('span', 'Avatar'),
    node('span', 'Name'),
    node('span', 'Status Badges'),
    node('span', 'Level'),
    node('span', 'Actions', { class: 'col-actions' })
  );
  tableContainer.append(tableHeader);

  const results = node('div', null, { class: 'results' });
  tableContainer.append(results);
  dirCard.append(tableContainer);
  main.append(dirCard);

  const request = channel();
  let currentQuery = '';
  async function load(page = 0) {
    const task = request();
    results.replaceChildren();
    notices.clear();
    if (support && currentQuery.includes('@')) {
      notices.fail(new Error('Support chỉ tìm bằng mã người chơi hoặc tên.'), true);
      return;
    }
    notices.status.textContent = 'Đang tải người chơi…';
    try {
      const data = await api(`/users?q=${encodeURIComponent(currentQuery)}&page=${page}&pageSize=25`, task);
      notices.status.textContent = `${amount(data.total)} người chơi phù hợp.`;
      if (!data.items.length) results.append(node('p', 'Không có người chơi phù hợp.', { class: 'muted' }));
      for (let i = 0; i < data.items.length; i++) {
        const user = data.items[i];
        const row = node('article', null, { class: 'row' });
        const text = node('div', null, { class: 'row-info' });
        const metadata = node('div', null, { class: 'row-meta' });
        append(text,
          node('strong', user.displayName),
          append(node('p', null, { class: 'muted' }),
            node('span', `Mã: ${user.playerCode || '—'}`),
            node('span', ' · ', { 'aria-hidden': 'true' }),
            node('span', user.email ?? 'Không có email')
          )
        );
        append(metadata,
          node('span', label(user.status), { class: 'badge badge-' + (user.status === 'ACTIVE' ? 'active' : 'inactive') }),
          node('span', label(user.accountType), { class: 'badge badge-account' })
        );
        if (user.testAccount) metadata.append(node('span', 'Tài khoản test', { class: 'badge badge-test' }));
        const level = node('span', countLabel(user.level), { class: 'row-level' });
        const actions = node('div', null, { class: 'row-actions' });
        const viewBtn = button('View', () => detail(user.id), { class: 'btn-view', 'aria-label': 'Xem người chơi' });
        const editBtn = button('Edit', () => detail(user.id), { class: 'btn-edit' });
        const banBtn = button('Ban', () => {}, { class: 'btn-ban' });
        append(actions, viewBtn, editBtn, banBtn);
        append(row, avatar(user.displayName, i), text, metadata, level, actions);
        results.append(row);
      }
      pagination(results, data, load);
    } catch (error) {
      if (task.current() && error.name !== 'AbortError') notices.fail(error);
    }
  }

  form.addEventListener('submit', event => {
    event.preventDefault();
    currentQuery = query.value.trim();
    load();
  });
  load();
}
function detail(id) {
  if (!session) return;
  const main = shell('Hồ sơ người chơi', 'users');
  const toolbar = node('div', null, { class: 'toolbar' });
  append(toolbar, iconButton('Quay lại danh sách', directory, 'back'), iconButton('Làm mới', load, 'refresh')); main.append(toolbar);
  const notices = feedback(main), content = node('div', null, { class: 'stack' }); main.append(content);
  const request = channel();
  async function load() {
    const task = request(); content.replaceChildren(); main.querySelector('h1').textContent = 'Hồ sơ người chơi'; notices.clear(); notices.status.textContent = 'Đang tải hồ sơ…';
    try {
      const user = await api('/users/' + encodeURIComponent(id), task);
      notices.status.textContent = ''; main.querySelector('h1').textContent = user.displayName;
      append(content, node('p', user.email ?? 'Không có email'), node('p', `Mã người chơi: ${user.playerCode || '—'}`, { class: 'mono' }), node('p', `UUID: ${user.id}`, { class: 'mono muted' }));
      if (user.accountType === 'REGISTERED' && typeof user.emailVerified === 'boolean') content.append(node('p', user.emailVerified ? 'Email đã xác minh' : `Chưa xác minh email${user.supportEmailVerificationExempt ? ' · Được hỗ trợ đăng nhập và chơi' : ''}`, { class: 'muted' }));
      content.append(testAccountPanel(user, load));
      const metrics = node('dl', null, { class: 'metrics' });
      const formatMetric = v => v == null ? '—' : typeof v === 'number' ? amount(v) : String(v);
      for (const [label, value] of [
        ['Cấp độ', user.level], ['XP', user.xp], ['Vàng', user.gold], ['Gem', user.gems], ['Elo', user.elo],
        ['Tỉ lệ thắng', percentLabel(percentage(user.wins, user.totalMatches))], ['Tổng số trận', user.totalMatches ?? '—'], ['Thời gian chơi', 'Chưa có nguồn dữ liệu']
      ]) append(metrics, append(node('div', null, { class: 'metric' }), node('dt', label), node('dd', formatMetric(value))));
      const facts = node('dl', null, { class: 'facts' });
      for (const [name, value] of [['Loại tài khoản', label(user.accountType)], ['Trạng thái', label(user.status)], ['Ngày tạo', utcDate(user.createdAtEpochMillis)], ['Hoạt động gần nhất', utcDate(user.lastActivityAtEpochMillis)], ['Bang', user.clanName ?? 'Không có bang'], ['ID bang', user.clanId ?? '—']]) append(facts, append(node('div'), node('dt', name), node('dd', value)));
      append(content, metrics, facts); histories(content, id);
      const removal = deleteAccountPanel(user); if (removal) content.append(removal);
    } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error); }
  }
  load();
}
// Owner-only controls; other roles only see whether the account is an internal test account.
function testAccountPanel(user, reload) {
  const panel = node('section', null, { class: 'test-account-panel', 'aria-label': 'Tài khoản test nội bộ' });
  const heading = append(node('div', null, { class: 'test-account-heading' }), node('h2', 'Tài khoản test nội bộ'),
    node('span', user.testAccount ? 'Đang bật' : 'Đang tắt', { class: 'badge ' + (user.testAccount ? 'badge-test' : 'badge-account') }));
  panel.append(heading, node('p', user.testAccount
    ? 'Không tính vào số liệu trang quản trị, không hiện trên bảng xếp hạng công khai, chỉ ghép trận ngẫu nhiên với tài khoản test khác hoặc bot, không giới hạn lượt chơi. Phòng riêng và lời mời bạn bè vẫn dùng được.'
    : 'Bật cờ để tài khoản này test trên production mà không làm sai số liệu thật.', { class: 'muted' }));
  if (session?.admin.role !== 'OWNER' || user.status === 'DELETED') return panel;
  const actions = node('div', null, { class: 'toolbar' }); panel.append(actions);
  // The primary action comes first: the pack while the flag is on, otherwise turning it on.
  if (user.testAccount) actions.append(button('Cấp gói full', () => pack(), { class: 'primary' }));
  actions.append(button(user.testAccount ? 'Tắt tài khoản test' : 'Bật tài khoản test', () => toggle(), { class: user.testAccount ? 'text-button' : 'primary' }));
  function reasonModal(title, intro, path, payload, submitLabel, done) {
    const surface = modal(title);
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    form.append(node('p', intro, { class: 'muted' }));
    const reason = field(form, 'Lý do', 'test-account-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', submitLabel, { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, path, () => ({ ...payload, reason: reason.value.trim() }), () => { surface.finish(); done(); }, value => surface.pending(value));
    surface.show(reason);
  }
  const path = suffix => `/users/${encodeURIComponent(user.id)}/${suffix}`;
  function toggle() {
    const enabling = !user.testAccount;
    reasonModal(enabling ? 'Bật tài khoản test nội bộ' : 'Tắt tài khoản test nội bộ',
      enabling ? `${user.displayName} sẽ bị loại khỏi số liệu, bảng xếp hạng công khai và chỉ ghép trận ngẫu nhiên với tài khoản test. Thao tác được ghi nhật ký kiểm toán.`
        : `${user.displayName} sẽ được tính lại vào số liệu và bảng xếp hạng như người chơi thường, gồm cả hoạt động khi đang là tài khoản test. Thao tác được ghi nhật ký kiểm toán.`,
      path('test-account'), { enabled: enabling }, enabling ? 'Bật tài khoản test' : 'Tắt tài khoản test', reload);
  }
  function pack() {
    reasonModal('Cấp gói full', 'Nâng Vàng lên 1.000.000, Gem lên 100.000, cấp độ lên 30 và mở toàn bộ khung avatar, danh hiệu. Không tạo lịch sử trận, thành tích, điểm danh hay dữ liệu mùa. Có thể cấp lại khi số dư đã giảm.',
      path('test-pack'), {}, 'Cấp gói full', reload);
  }
  return panel;
}
// Owner-only and irreversible: same erasure as in-app account deletion. The typed player code guards the row.
function deleteAccountPanel(user) {
  // Owners may remove registered players and leftover guest accounts (guest sign-up is closed).
  if (session?.admin.role !== 'OWNER' || !['REGISTERED', 'GUEST'].includes(user.accountType) || user.status !== 'ACTIVE') return null;
  const panel = node('section', null, { class: 'test-account-panel danger-zone', 'aria-label': 'Xoá tài khoản' });
  append(panel, node('h2', 'Xoá tài khoản'),
    node('p', user.accountType === 'GUEST'
      ? 'Xoá vĩnh viễn tài khoản khách và dữ liệu của nó. Người còn dùng tài khoản khách này trên ứng dụng cũ sẽ mất tài khoản. Không thể hoàn tác.'
      : 'Xoá vĩnh viễn tài khoản và dữ liệu cá nhân, giống khi người chơi tự xoá trong ứng dụng. Không thể hoàn tác.', { class: 'muted' }));
  const actions = node('div', null, { class: 'toolbar' }); panel.append(actions);
  actions.append(button('Xoá tài khoản', open, { class: 'danger' }));
  function open() {
    const surface = modal('Xoá vĩnh viễn tài khoản');
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    form.append(node('p', `${user.displayName} (${user.playerCode}) sẽ bị xoá cùng dữ liệu cá nhân. Thao tác không thể hoàn tác và được ghi nhật ký kiểm toán.`, { class: 'muted' }));
    const code = field(form, `Nhập mã ${user.playerCode} để xác nhận`, 'delete-account-code', 'text', { required: '', autocomplete: 'off', spellcheck: 'false' });
    const reason = field(form, 'Lý do', 'delete-account-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', 'Xoá vĩnh viễn', { type: 'submit', class: 'danger', disabled: '' });
    const matches = () => code.value.trim().toUpperCase() === user.playerCode.toUpperCase();
    form.addEventListener('input', () => { submit.disabled = !matches(); });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, `/users/${encodeURIComponent(user.id)}/delete`,
      () => ({ playerCode: code.value.trim(), reason: reason.value.trim() }), () => { surface.finish(); directory(); }, value => surface.pending(value));
    surface.show(code);
  }
  return panel;
}
function histories(parent, id) {
  const section = node('section', null, { class: 'stack', 'aria-label': 'Lịch sử người chơi' });
  section.append(node('h2', 'Lịch sử người chơi'));
  const tabs = node('div', null, { class: 'tabs', 'aria-label': 'Chọn lịch sử' }); section.append(tabs);
  const notices = feedback(section), results = node('div', null, { class: 'results' }); section.append(results); parent.append(section);
  const request = channel(), pages = { matches: 0, wallet: 0, gifts: 0 };
  let selected = 'matches'; const controls = {};
  for (const [key, label] of [['matches', 'Trận đấu'], ['wallet', 'Ví'], ['gifts', 'Nguồn quà']]) {
    controls[key] = button(label, () => { selected = key; load(pages[key]); }, { 'aria-pressed': String(key === selected) }); tabs.append(controls[key]);
  }
  async function load(page) {
    pages[selected] = page; const type = selected, task = request();
    for (const [key, control] of Object.entries(controls)) control.setAttribute('aria-pressed', String(key === type));
    results.replaceChildren(); notices.clear(); notices.status.textContent = 'Đang tải lịch sử…';
    try {
      const data = await api(`/users/${encodeURIComponent(id)}/${type}?page=${page}&pageSize=25`, task);
      notices.status.textContent = `${amount(data.total)} bản ghi.`;
      if (!data.items.length) results.append(node('p', 'Chưa có lịch sử.', { class: 'muted' }));
      for (const entry of data.items) {
        const row = node('article', null, { class: 'history-row' });
        if (type === 'matches') append(row, node('strong', label(entry.matchType)), node('p', `${label(entry.outcome)} · Điểm: ${amount(entry.score)}`), node('p', utcDate(entry.finishedAtEpochMillis), { class: 'muted' }));
        else {
          const deltas = [`Vàng: ${amount(entry.goldDelta)}`, `Gem: ${amount(entry.gemsDelta)}`, `XP: ${amount(entry.xpDelta)}`];
          if (entry.playCreditDelta) deltas.push(`Lượt tích lũy: ${amount(entry.playCreditDelta)}`);
          append(row, node('strong', label(entry.sourceType)),
            node('p', 'Nguồn: ' + entry.sourceId, { class: 'mono' }), node('p', deltas.join(' · ')),
            node('p', utcDate(entry.createdAtEpochMillis), { class: 'muted' }));
        }
        row.append(node('p', entry.id, { class: 'mono muted' })); results.append(row);
      }
      pagination(results, data, load);
    } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error); }
  }
  load(0);
}
function mutationForm(form, submit, notices, path, payload, success, pendingChange = () => {}) {
  const request = channel(); let busy = false, previousPayload = null, requestId = null;
  // Editing any field ends the old retry; a failed identical submission retains its ID.
  form.addEventListener('input', () => { previousPayload = null; requestId = null; });
  form.addEventListener('submit', async event => {
    event.preventDefault(); if (busy) return;
    const body = payload(); const signature = JSON.stringify(body);
    if (signature !== previousPayload) { requestId = crypto.randomUUID(); previousPayload = signature; }
    busy = true; submit.disabled = true; pendingChange(true); const label = submit.textContent; submit.textContent = 'Đang lưu…'; notices.clear();
    const task = request();
    try {
      const result = await api(path, task, { ...body, requestId });
      previousPayload = null; requestId = null;
      success(result);
    } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error, true); }
    finally { if (task.current()) { busy = false; submit.disabled = false; submit.textContent = label; pendingChange(false); } }
  });
}
function accounts() {
  if (session?.admin.role !== 'OWNER') return;
  const main = shell('Tài khoản quản trị', 'accounts');
  main.append(node('p', 'Cấp tài khoản và quản lý quyền truy cập.', { class: 'muted' }));
  const toolbar = node('div', null, { class: 'toolbar' }); main.append(toolbar);
  const createControl = iconButton('Cấp tài khoản', create, 'add', { class: 'primary' });
  const refresh = iconButton('Làm mới', () => { if (!mutationPending) load(currentPage); }, 'refresh');
  append(toolbar, createControl, refresh);
  const notices = feedback(main), confirmation = node('p', '', { role: 'status', 'aria-live': 'polite', class: 'confirmation' });
  main.append(confirmation);
  const results = node('div', null, { class: 'results' }); main.append(results);
  const request = channel(); let currentPage = 0, mutationPending = false;
  const editControls = [];
  function setMutationPending(value, surface) {
    mutationPending = value; surface.pending(value);
    for (const control of editControls) control.disabled = value;
    createControl.disabled = value; refresh.disabled = value;
  }
  function create() {
    if (mutationPending) return;
    confirmation.textContent = '';
    const surface = modal('Cấp tài khoản mới');
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    const email = field(form, 'Email quản trị mới', 'new-email', 'email', { required: '', maxlength: '254', autocomplete: 'off' });
    const password = field(form, 'Mật khẩu tạm', 'new-password', 'password', { required: '', minlength: '12', maxlength: '128', autocomplete: 'new-password', 'aria-describedby': 'new-password-help' });
    form.append(node('p', 'Mật khẩu từ 12 đến 128 ký tự.', { class: 'muted field-help', id: 'new-password-help' }));
    const role = roleField(form, 'Vai trò mới', 'new-role'); role.value = 'SUPPORT';
    const reason = field(form, 'Lý do tạo', 'create-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', 'Tạo tài khoản', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, '/accounts', () => ({ email: email.value.trim(), password: password.value, role: role.value, reason: reason.value.trim() }), () => {
      password.value = ''; surface.finish(); confirmation.textContent = 'Đã tạo tài khoản quản trị.'; load(currentPage);
    }, value => setMutationPending(value, surface));
    surface.show(email);
  }
  async function load(page = 0) {
    currentPage = page; const task = request(); results.replaceChildren(); editControls.length = 0; notices.clear(); notices.status.textContent = 'Đang tải tài khoản quản trị…';
    try {
      const data = await api(`/accounts?page=${page}&pageSize=25`, task); notices.status.textContent = `${amount(data.total)} tài khoản quản trị.`;
      if (!data.items.length) results.append(node('p', 'Chưa có tài khoản quản trị.'));
      for (const account of data.items) {
        const row = node('article', null, { class: 'row account-row' });
        const editControl = iconButton('Sửa quyền ' + account.email, () => edit(account), 'edit', { 'data-tooltip': 'Sửa quyền' }); editControl.disabled = mutationPending; editControls.push(editControl);
        const meta = append(node('div', null, { class: 'row-meta' }), node('span', roles[account.role], { class: 'badge' }),
          node('span', account.active ? 'Đang hoạt động' : 'Đã thu hồi', { class: 'badge badge-' + (account.active ? 'active' : 'inactive') }),
          node('span', account.mfaEnabled ? 'Đã bật 2 lớp' : 'Chưa bật 2 lớp', { class: 'badge badge-' + (account.mfaEnabled ? 'active' : 'inactive') }));
        append(row, avatar(account.email), append(node('div', null, { class: 'row-info' }), node('strong', account.email)), meta, editControl);
        if (account.mfaEnabled && account.id !== session.admin.id) {
          const resetControl = iconButton('Đặt lại xác thực hai lớp cho ' + account.email, () => resetMfa(account), 'lock', { 'data-tooltip': 'Đặt lại 2 lớp' });
          resetControl.disabled = mutationPending; editControls.push(resetControl); row.append(resetControl);
        }
        results.append(row);
      }
      pagination(results, data, load);
    } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error); }
  }
  function edit(account) {
    if (mutationPending) return;
    confirmation.textContent = '';
    const surface = modal('Quyền truy cập');
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    append(form, node('p', account.email), node('p', 'Thay đổi quyền sẽ đăng xuất mọi phiên của tài khoản này.', { class: 'muted' }));
    const role = roleField(form, 'Vai trò truy cập', 'access-role'); role.value = account.role;
    const active = field(form, 'Cho phép truy cập', 'access-active', 'checkbox'); active.checked = account.active; active.parentElement.className = 'checkbox';
    const reason = field(form, 'Lý do thay đổi', 'access-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', 'Lưu quyền truy cập', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, '/accounts/' + encodeURIComponent(account.id) + '/access', () => ({ role: role.value, active: active.checked, reason: reason.value.trim() }), () => {
      if (account.id === session.admin.id) { loggedOut = true; showLogin('Quyền của bạn đã thay đổi. Vui lòng đăng nhập lại.'); }
      else { surface.finish(); confirmation.textContent = 'Đã cập nhật quyền truy cập.'; load(currentPage); }
    }, value => setMutationPending(value, surface));
    surface.show(role);
  }
  function resetMfa(account) {
    if (mutationPending) return;
    confirmation.textContent = '';
    const surface = modal('Đặt lại xác thực hai lớp');
    const form = node('form', null, { class: 'stack modal-form' }); surface.dialog.append(form);
    append(form, node('p', account.email),
      node('p', 'Dùng khi người này mất thiết bị xác thực. Mọi phiên của họ sẽ bị đăng xuất và họ phải thiết lập lại ở lần đăng nhập tới.', { class: 'muted' }));
    const reason = field(form, 'Lý do đặt lại', 'mfa-reset-reason', 'textarea', { required: '', maxlength: '500' });
    const notices = feedback(form), submit = node('button', 'Đặt lại', { type: 'submit', class: 'primary' });
    form.append(append(node('div', null, { class: 'modal-actions' }), surface.cancel, submit));
    mutationForm(form, submit, notices, '/accounts/' + encodeURIComponent(account.id) + '/mfa/reset', () => ({ reason: reason.value.trim() }), () => {
      surface.finish(); confirmation.textContent = 'Đã đặt lại xác thực hai lớp.'; load(currentPage);
    }, value => setMutationPending(value, surface));
    surface.show(reason);
  }
  load();
}
function audit() {
  if (session?.admin.role !== 'OWNER') return;
  const main = shell('Nhật ký kiểm toán', 'audit');
  main.append(node('p', 'Lịch sử truy cập và thay đổi quyền quản trị được lưu bởi máy chủ.', { class: 'muted' }));
  const notices = feedback(main), results = node('div', null, { class: 'results' }); main.append(results);
  const request = channel(); let currentPage = 0;
  async function load(page = 0) {
    currentPage = page; const task = request(); results.replaceChildren(); notices.clear(); notices.status.textContent = 'Đang tải nhật ký…';
    try {
      const data = await api(`/audit?page=${page}&pageSize=25`, task); notices.status.textContent = `${amount(data.total)} bản ghi kiểm toán.`;
      if (!data.items.length) results.append(node('p', 'Chưa có nhật ký kiểm toán.'));
      for (const entry of data.items) {
        const row = node('article', null, { class: 'history-row' });
        append(row, node('strong', label(entry.action)), node('p', utcDate(entry.createdAtEpochMillis), { class: 'muted' }));
        for (const [label, value] of [['Người thực hiện', entry.actorId], ['Đối tượng', entry.targetId], ['Mã yêu cầu', entry.requestId], ['Lý do', entry.reason], ['Trước', entry.beforeSummary], ['Sau', entry.afterSummary]]) row.append(node('p', `${label}: ${value ?? '—'}`));
        row.append(node('p', entry.id, { class: 'mono muted' })); results.append(row);
      }
      pagination(results, data, load);
    } catch (error) { if (task.current() && error.name !== 'AbortError') notices.fail(error); }
  }
  main.append(iconButton('Làm mới', () => load(currentPage), 'refresh')); load();
}

// BFCache snapshots contain only the cleared view. Revalidate when returning.
window.addEventListener('pagehide', () => { sessionVersion++; session = null; changeView(); });
window.addEventListener('pageshow', event => { if (event.persisted) restore(); });
window.addEventListener('popstate', () => { if (loggedOut) showLogin(); else restore(); });
navigator.serviceWorker?.addEventListener('controllerchange', () => {
  // Invalidate rendered data and callbacks. Abort cannot undo a server mutation.
  // Login/logout already show no private view. Wait for their cookie-changing
  // response before enabling another sign-in; api rejects the changed controller.
  if (authRequests) return;
  restore();
});
restore();
