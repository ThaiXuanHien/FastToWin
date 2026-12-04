// Dựng bảng thiết kế Vòng quay may mắn (#189).
// node docs/design/lucky-wheel/src/build.mjs   → ghi *.dc.html và preview-*.html vào docs/design/lucky-wheel/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { SLOTS, wheelSvg, luckyFrameSvg, miniWheelSvg, slotIconSvg, L } from './wheel-art.mjs';
import { noelBannerSvg } from '../../card-events/src/noel-art.mjs';
import { SOUNDS, SOUND_GAIN, SOUND_RATE, JACKPOT_OPTIONS, toWav, tickSchedule } from './wheel-sound.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const CE = path.resolve(HERE, '../../card-events');
const AVATAR = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_blue.png';
const LIGHTNING = '../../../artwork/avatar-frames/arcade_frame_lightning.png';
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 18) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 17) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;
const S = Object.fromEntries(SLOTS.map((s, i) => [s.id, i]));

const mascot = (size = 120) => `<svg viewBox="0 0 140 150" width="${size}" height="${Math.round(size * 150 / 140)}" aria-hidden="true" style="display:block;overflow:visible" class="bob">
<defs><linearGradient id="tiaBody" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe066"/><stop offset=".6" stop-color="#ffc21a"/><stop offset="1" stop-color="#ff9f0a"/></linearGradient></defs>
<ellipse cx="70" cy="144" rx="38" ry="6" fill="#0b2447" opacity=".18"/>
<path d="M74 2 L56 34 H70 L62 54 L88 22 H74 L82 2 Z" fill="#fff3a6" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<rect x="44" y="118" width="20" height="20" rx="9" fill="#ff9f0a" stroke="${L}" stroke-width="5"/><rect x="76" y="118" width="20" height="20" rx="9" fill="#ff9f0a" stroke="${L}" stroke-width="5"/>
<path d="M28 76 Q12 60 16 38" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/><path d="M112 76 Q128 60 124 38" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/>
<circle cx="16" cy="34" r="9" fill="#ffc21a" stroke="${L}" stroke-width="5"/><circle cx="124" cy="34" r="9" fill="#ffc21a" stroke="${L}" stroke-width="5"/>
<rect x="22" y="36" width="96" height="88" rx="30" fill="url(#tiaBody)" stroke="${L}" stroke-width="6"/><rect x="34" y="46" width="44" height="12" rx="6" fill="#fff" opacity=".6"/>
<ellipse cx="54" cy="78" rx="11" ry="13" fill="#fff" stroke="${L}" stroke-width="4"/><circle cx="56" cy="80" r="6" fill="#173b66"/><circle cx="58.5" cy="77" r="2.2" fill="#fff"/>
<ellipse cx="86" cy="78" rx="11" ry="13" fill="#fff" stroke="${L}" stroke-width="4"/><circle cx="88" cy="80" r="6" fill="#173b66"/><circle cx="90.5" cy="77" r="2.2" fill="#fff"/>
<ellipse cx="40" cy="96" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/><ellipse cx="100" cy="96" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/>
<path d="M58 98 Q70 114 82 98 Z" fill="#ff6f6f" stroke="${L}" stroke-width="4" stroke-linejoin="round"/></svg>`;

const avatar = (size, frame = 'lightning') => {
  const f = frame === 'lucky' ? `<span style="position:absolute;inset:0">${luckyFrameSvg(size)}</span>`
    : frame === 'lightning' ? `<img src="${LIGHTNING}" alt="" style="position:absolute;inset:0;width:100%;height:100%">` : '';
  const a = frame ? 0.78 : 1;
  return `<span style="position:relative;width:${size}px;height:${size}px;flex:none;display:inline-block"><img src="${AVATAR}" alt="" style="position:absolute;left:${(1 - a) / 2 * 100}%;top:${(1 - a) / 2 * 100}%;width:${a * 100}%;height:${a * 100}%;border-radius:50%;object-fit:cover;background:#dbe9fb">${f}</span>`;
};

function sky(width, height) {
  let s = '';
  for (let i = 0; i < 6; i++) {
    const x = (i * 131) % width, y = 120 + ((i * 173) % (height - 300));
    s += `<span class="deco" style="left:${x}px;top:${y}px;color:#fff;opacity:.8;font-size:${10 + (i % 3) * 5}px;animation:twinkle ${2 + (i % 3)}s ease-in-out infinite;animation-delay:-${i * 0.4}s">✦</span>`;
  }
  return s;
}

// ---------- Màn vòng quay ----------
/**
 * state: 'free' (còn lượt miễn phí) · 'spinning' · 'ad' (hết miễn phí, còn xem QC) · 'credit' (vừa xem QC, có 1 lượt)
 *        'done' (hết lượt hôm nay) · 'web' (web, hết lượt miễn phí, không có QC)
 */
function wheelScreen({ width = 390, height = 844, state = 'free', adUsed = 0, overlay = '', dim = false, rotation = 0, win = -1, desktop = false } = {}) {
  const wheelSize = desktop ? 400 : width < 380 ? 292 : width > 600 ? 380 : 316;
  const freeLeft = state === 'free' || state === 'spinning' ? 1 : 0;
  const adLeft = 3 - adUsed;
  const spins = `<div class="spins">
<div class="sp${freeLeft ? ' on' : ' used'}"><span class="ico" style="background:${freeLeft ? 'var(--y2)' : '#b9c8dc'};border-color:${freeLeft ? '#7a3d00' : '#7d93b2'}">${ms('redeem')}</span><span class="t"><b>${freeLeft}/1</b><span>Miễn phí</span></span></div>
<div class="sp${state === 'web' ? ' used' : adLeft ? '' : ' used'}"><span class="ico" style="background:${state === 'web' || !adLeft ? '#b9c8dc' : 'var(--b2)'};border-color:${state === 'web' || !adLeft ? '#7d93b2' : 'var(--bd)'}">${ms('smart_display')}</span><span class="t"><b>${state === 'web' ? '–' : `${adLeft}/3`}</b><span>Xem quảng cáo</span></span></div></div>`;
  const tagAd = `<span class="tagc">${adLeft}/3</span>`;
  const primary = {
    free: `<button class="btn y lg full shine breathe"><span class="lbl">QUAY MIỄN PHÍ</span></button>`,
    spinning: `<button class="btn y lg full off" disabled aria-disabled="true"><span class="lbl">ĐANG QUAY...</span></button>`,
    ad: `<button class="btn y lg full shine">${ms('smart_display', 'font-size:30px')}<span class="lbl">XEM QC · QUAY</span>${tagAd}</button>`,
    credit: `<button class="btn y lg full shine breathe"><span class="lbl">QUAY</span><span class="tagc">1 lượt QC</span></button>`,
    done: `<button class="btn y lg full off" disabled aria-disabled="true"><span class="lbl">HẾT LƯỢT HÔM NAY</span></button>`,
    web: `<button class="btn y lg full off" disabled aria-disabled="true"><span class="lbl">HẾT LƯỢT HÔM NAY</span></button>`,
  }[state];
  const secondary = state === 'free'
    ? `<button class="btn b full">${ms('smart_display')}<span class="lbl">Xem QC · thêm lượt</span>${tagAd}</button>` : '';
  const timer = state === 'free' || state === 'spinning' ? ''
    : `<p class="nextfree">${ms('schedule', 'font-size:18px;color:var(--b2)')}Lượt miễn phí mới sau <b>05:12:33</b></p>`;
  const webNote = state === 'web' ? `<div class="note">${ms('info')}<span>Quay thêm bằng quảng cáo chỉ có trên app Android và iOS.</span></div>` : '';
  const links = `<div class="linkbtns"><button class="btn w sm"${state === 'spinning' ? ' disabled style="opacity:.5"' : ''}>${ms('percent', 'font-size:20px')}Tỉ lệ</button><button class="btn w sm"${state === 'spinning' ? ' disabled style="opacity:.5"' : ''}>${ms('history', 'font-size:20px')}Lịch sử</button></div>`;
  const colW = desktop ? 'max-width:720px;margin:0 auto;' : '';
  const hdrW = width > 760 ? 'max-width:720px;margin:0 auto;left:0;right:0;padding:0 20px' : '';
  const spinRot = state === 'spinning' ? 17 : rotation;
  return `<main class="scr${dim ? ' dim' : ''}" style="width:${width}px;height:${height}px">
<div class="deco burst" style="top:280px"></div><span class="cloud2" style="top:520px"></span>${sky(width, height)}
<div class="deco hill" style="height:260px"></div><div class="deco hill2" style="height:200px"></div>
<header class="hdr" style="${hdrW}"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title" style="font-size:${width < 380 ? 22 : 24}px">Vòng quay may mắn</h1><span style="width:44px;flex:none"></span></header>
<div class="page notabs" style="padding-top:${desktop ? 92 : 84}px;gap:${width < 380 ? 12 : 16}px;${colW}">
<div class="wheelstage">${wheelSvg({ size: wheelSize, rotation: spinRot, win, blur: state === 'spinning', spinning: state === 'spinning' })}</div>
<section class="card pad stack" style="gap:12px;${width < 380 ? 'padding:14px' : ''}" aria-label="Lượt quay hôm nay">
${spins}
${primary}
${secondary}${webNote}${timer}
${links}
</section>
</div>${overlay}</main>`;
}

// ---------- Kết quả ----------
function rewardDialog({ slot = SLOTS[S.gold500] } = {}) {
  const tile = slot.kind === 'play'
    ? `<div class="rw"><span class="ticket" aria-hidden="true" style="width:36px;height:24px"></span><span class="v">+2</span><span class="l">Lượt chơi</span></div>`
    : slot.kind.startsWith('gem') ? `<div class="rw">${gem(30)}<span class="v">+${slot.amount}</span><span class="l">Gem</span></div>`
      : slot.kind === 'xp' ? `<div class="rw">${ms('star', 'font-size:34px;color:var(--b2)')}<span class="v">+${slot.amount}</span><span class="l">XP</span></div>`
        : `<div class="rw">${coin(30)}<span class="v">+${slot.amount}</span><span class="l">Vàng</span></div>`;
  return `<section class="dialog" role="dialog" aria-label="Nhận thưởng" style="top:250px;padding-top:24px">
<div class="herobox">${ms('redeem')}</div>
<h2 class="h2" style="font-size:26px">Nhận thưởng!</h2>
<p class="small muted" style="margin:4px 0 14px;font-weight:600">Vòng quay may mắn</p>
<div style="display:flex;justify-content:center;gap:10px">${tile}</div>
<button class="btn y lg full shine" style="margin-top:18px"><span class="lbl">TUYỆT VỜI</span></button>
</section>`;
}

function jackpotDialog({ dup = false } = {}) {
  const conf = Array.from({ length: 14 }, (_, i) => `<i class="conf" style="left:${(i * 37) % 340}px;background:${['#ffc21a', '#ff4f5a', '#3cc226', '#7a4dff', '#2a7de0'][i % 5]};animation-delay:-${(i * 0.33).toFixed(2)}s"></i>`).join('');
  const body = dup
    ? `<div style="position:relative;display:flex;justify-content:center">${avatar(120, 'lucky')}</div>
<p class="small" style="margin:12px 0 10px;position:relative;font-weight:600">Bạn đã có khung và danh hiệu <b>May Mắn</b>,<br>mỗi món trùng đổi thành 10 Gem.</p>
<div style="display:flex;justify-content:center;position:relative"><div class="rw">${gem(30)}<span class="v">+20</span><span class="l">Gem</span></div></div>
<div class="stack" style="gap:12px;margin-top:16px;position:relative"><button class="btn y lg full shine"><span class="lbl">TUYỆT VỜI</span></button></div>`
    : `<div style="position:relative;display:flex;justify-content:center">${avatar(148, 'lucky')}</div>
<p class="h3" style="margin:10px 0 6px;position:relative">Khung avatar mới</p>
<div style="margin:4px 0 4px;position:relative;display:flex;flex-direction:column;align-items:center;gap:4px"><span class="small muted" style="font-weight:600">Danh hiệu mới</span><span class="tag p" style="font-size:16px;padding:3px 14px">${ms('workspace_premium', 'font-size:18px;color:#e09a00')}May Mắn</span></div>
<div class="stack" style="gap:12px;margin-top:16px;position:relative"><button class="btn y lg full shine"><span class="lbl">ĐEO KHUNG NGAY</span></button><button class="btn w full">Để sau</button></div>`;
  return `<div class="deco" style="inset:0;z-index:25;overflow:hidden">${conf}</div>
<section class="dialog" role="dialog" aria-label="Trúng May Mắn" style="top:${dup ? 200 : 140}px;padding-top:30px;overflow:hidden">
<div class="rays2" style="top:36%;width:460px;height:460px;margin:-230px 0 0 -230px"></div>
<h2 class="ribbon" style="font-size:26px;height:50px;margin:-8px 0 14px;position:relative;background:linear-gradient(var(--p1),var(--p2));border-color:var(--pd);box-shadow:0 5px 0 var(--pd);text-shadow:0 3px 0 var(--pd)">MAY MẮN!</h2>
${body}
</section>`;
}

// ---------- Bảng trượt ----------
function oddsSheet() {
  const rows = [...SLOTS].sort((a, b) => parseFloat(b.rate.replace(',', '.')) - parseFloat(a.rate.replace(',', '.'))).map((s) => {
    const jp = s.kind === 'jackpot';
    const name = jp ? 'Khung + danh hiệu “May Mắn”<small>Món đã có đổi thành 10 Gem</small>' : s.name;
    return `<div class="oddrow"><span class="sw" style="background:${jp ? '#ece3ff' : s.fill}">${slotIconSvg(s, 28)}</span><span class="nm">${name}</span><span class="pc">${s.rate}</span></div>`;
  }).join('');
  return `<section class="sheet" aria-label="Tỉ lệ phần thưởng" style="padding:12px 20px 22px">
<div class="grab"></div>
<div class="row" style="justify-content:space-between"><h2 class="h2" style="font-size:26px">Tỉ lệ phần thưởng</h2><button class="ib w" aria-label="Đóng">${ms('close')}</button></div>
<p class="small muted" style="margin:4px 0 6px">Mỗi lượt quay độc lập, tỉ lệ không đổi theo số lần quay.</p>
<div>${rows}</div>
<p class="small muted" style="margin:8px 0 0;font-weight:600">Mỗi ngày 1 lượt miễn phí và tối đa 3 lượt xem quảng cáo. Lượt mới lúc 00:00 giờ Việt Nam. Cập nhật 04/12/2026.</p>
</section>`;
}

function historySheet({ empty = false } = {}) {
  const row = (when, src, s, extra = '') => {
    const amt = s.kind === 'jackpot' ? 'May Mắn' : s.kind === 'play' ? '+2 lượt chơi' : s.kind.startsWith('gem') ? `+${s.amount} Gem` : s.kind === 'xp' ? `+${s.amount} XP` : `+${s.amount} vàng`;
    return `<div class="histrow"><span class="sw" style="width:40px;height:40px;border-radius:12px;border:2px solid var(--line);display:grid;place-items:center;flex:none;background:${s.kind === 'jackpot' ? '#ece3ff' : s.fill}">${slotIconSvg(s, 28)}</span>
<span class="when"><b>${extra ? extra : amt}</b><span>${extra ? 'Đổi từ May Mắn · ' : ''}${when}</span></span>${src === 'ad' ? `<span class="tag b">${ms('smart_display', 'font-size:14px')}QC</span>` : '<span class="tag y">Miễn phí</span>'}</div>`;
  };
  const list = empty
    ? `<div style="display:flex;flex-direction:column;align-items:center;gap:8px;padding:26px 0 16px;text-align:center">${ms('history', 'font-size:44px;color:#9db3cf')}<b class="h3">Chưa có lượt quay nào</b><span class="small muted">Quay lượt miễn phí đầu tiên để nhận quà.</span></div>`
    : row('Hôm nay · 08:14', 'free', SLOTS[S.gold500]) + row('Hôm qua · 21:40', 'ad', SLOTS[S.play2]) + row('Hôm qua · 21:38', 'ad', SLOTS[S.gold100])
      + row('Hôm qua 07:02', 'free', SLOTS[S.jackpot], '+20 Gem') + row('02/12 · 19:25', 'free', SLOTS[S.xp50]);
  return `<section class="sheet" aria-label="Lịch sử quay" style="padding:12px 20px 22px">
<div class="grab"></div>
<div class="row" style="justify-content:space-between"><h2 class="h2" style="font-size:26px">Lịch sử quay</h2><button class="ib w" aria-label="Đóng">${ms('close')}</button></div>
<p class="small muted" style="margin:4px 0 4px">20 lượt gần nhất.</p>
<div>${list}</div>
</section>`;
}

// ---------- Trang chủ ----------
function homeScreen({ width = 390, height = 844, desktop = false } = {}) {
  const sidei = (icon, label, badge = '') => `<a class="sidei" href="#"><span class="box">${icon}${badge}</span>${label}</a>`;
  const colW = desktop ? 'max-width:1040px;margin:0 auto;' : '';
  const banner = `<a class="evb" href="#" aria-label="Săn thẻ Noel, 5 trên 8 thẻ, còn 9 ngày"><div class="art">${noelBannerSvg()}<span class="cd">${ms('timer')}9 ngày</span></div>
<div class="info"><div class="grow"><b>Săn thẻ Noel</b><span class="row" style="gap:6px"><span class="bar thin" style="flex:1;display:block"><i style="width:62.5%"></i></span><span class="n">5/8</span></span></div>${ms('chevron_right', 'font-size:24px;color:var(--line)')}</div></a>`;
  return `<main class="scr" style="width:${width}px;height:${height}px">
<div class="deco burst" style="top:360px"></div><span class="sun" style="left:-34px;top:200px"></span>
<span class="cloud2" style="top:250px"></span>
<div class="deco hill" style="height:300px"></div><div class="deco hill2" style="height:240px"></div>
<header class="topbar"><span class="pill">${coin(20)}12,5K<span class="plus">+</span></span><span class="pill">${gem(20)}320<span class="plus">+</span></span><span style="flex:1"></span><a class="ib" href="#" aria-label="Thông báo">${ms('notifications')}<span class="badge">2</span></a></header>
<div class="page" style="padding-top:86px;gap:18px;${colW}">
<a href="#" class="card pad" style="display:flex;gap:14px;align-items:center;color:inherit;padding:10px 16px">${avatar(84)}<span style="flex:1;min-width:0;display:flex;flex-direction:column;gap:6px"><span class="h3" style="font-size:20px">HienTX</span><span class="small muted" style="font-weight:600;display:flex;gap:8px;align-items:center">Elo 1742 <span class="tag y">Đang phân hạng</span></span><span class="bar thin" style="display:block"><i style="width:88%"></i></span></span></a>
<section style="position:relative;height:${desktop ? 340 : 300}px">
<nav aria-label="Sự kiện, hộp quà, vòng quay" style="position:absolute;left:0;top:0;display:flex;flex-direction:column;gap:14px">${sidei(ms('celebration', 'color:#e0401a'), 'Sự kiện')}${sidei(ms('mail', 'color:var(--p2)'), 'Hộp quà')}${sidei(`<span class="wig" style="display:block">${miniWheelSvg(38)}</span>`, 'Vòng quay', '<span class="badge" style="background:#d0303a" aria-label="Còn lượt quay miễn phí">!</span>')}</nav>
<div style="position:absolute;left:${desktop ? 'calc(50% - 190px)' : '76px'};right:${desktop ? 'calc(50% - 190px)' : '76px'};top:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:flex-start;gap:10px">
${banner}
${mascot(desktop ? 100 : 112)}
</div>
<nav aria-label="Lối tắt" style="position:absolute;right:0;top:0;display:flex;flex-direction:column;gap:14px">${sidei(ms('calendar_month', 'color:var(--b2)'), 'Điểm danh')}${sidei(ms('task_alt', 'color:var(--g2)'), 'Nhiệm vụ')}${sidei(ms('emoji_events', 'color:#e09a00'), 'Giải đấu')}</nav>
</section>
<div class="stack" style="gap:18px"><a href="#" class="btn y xl full shine breathe"><span class="lbl">CHƠI NGAY</span></a>
<div style="display:flex;gap:14px;width:100%"><a href="#" class="btn b" style="flex:1;white-space:nowrap;padding:0 10px">${ms('add_circle')}<span class="lbl">Tạo phòng</span></a><a href="#" class="btn p" style="flex:1;white-space:nowrap;padding:0 10px">${ms('login')}<span class="lbl">Vào phòng</span></a></div></div>
</div>
<nav class="tabs" aria-label="Điều hướng chính"><a class="tab on" href="#">${ms('home')}Trang chủ</a><a class="tab" href="#">${ms('leaderboard')}Hạng</a><a class="tab play" href="#">${ms('play_arrow')}Chơi</a><a class="tab" href="#">${ms('shield')}Bang</a><a class="tab" href="#">${ms('person')}Tôi</a></nav>
</main>`;
}

// ---------- Trang ----------
function page(title, body, { width, dc = true, bg = '#0b244714', previewW, previewH } = {}) {
  return `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title}</title>
${dc ? '<script src="./support.js"></script>' : ''}
<link rel="stylesheet" href="./a1.css">
<link rel="stylesheet" href="./card-events.css">
<link rel="stylesheet" href="./lucky-wheel.css">
<script>if(location.hash==='#still')document.documentElement.classList.add('still')</script>
</head>
<body style="margin:0;background:${bg}">
${dc ? '<x-dc>' : ''}
<helmet><link rel="stylesheet" href="${FONTS}"></helmet>
${body}
${dc ? `</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":${previewW ?? width ?? 1640},"height":${previewH ?? 900}}}'>
class Component extends DCLogic {
  renderVals() { return {}; }
}
</script>` : ''}
</body>
</html>
`;
}

const panel = (caption, inner, note = '') => `<div class="panel-wrap"><p class="cap">${caption}</p>${inner}${note ? `<p class="annot" style="width:390px;margin:12px 0 0">${note}</p>` : ''}</div>`;

function spinBoard() {
  return page('Vòng quay may mắn – màn vòng quay', `<div class="boardwrap" style="width:2200px">
${panel('Trang chủ · nút Vòng quay', homeScreen({}), 'Nút "Vòng quay" ở cột trái dưới "Hộp quà" (hai cột cùng 3 nút). Bánh xe nhỏ lắc nhẹ và có chấm đỏ khi còn lượt miễn phí hoặc còn lượt QC chưa dùng.')}
${panel('Còn lượt miễn phí', wheelScreen({}), 'Vàng cho hành động chính QUAY MIỄN PHÍ. Nút xanh "Xem QC · thêm lượt" chỉ hiện trên nền tảng có ad unit (theo <code>rewardedAdPlatforms</code>). Hai ô trên cho biết lượt còn lại hôm nay.')}
${panel('Đang quay', wheelScreen({ state: 'spinning' }), 'Kết quả do máy chủ quyết định trước khi quay; vòng quay 3 giây, chậm dần và dừng đúng ô trúng, mỗi lần kim lướt qua vạch có tiếng tách + rung nhẹ (nghe thử: <code>LuckyWheelSound.html</code>). Tắt hiệu ứng: dừng ngay ở ô trúng. Các nút khoá trong lúc quay.')}
${panel('Hết lượt miễn phí · còn lượt QC', wheelScreen({ state: 'ad', adUsed: 1 }), 'Nút chính chuyển sang xem quảng cáo, kèm số lượt QC còn lại. Xem xong (máy chủ nhận SSV) nút đổi thành QUAY.')}
${panel('Đã xem QC · có 1 lượt', wheelScreen({ state: 'credit', adUsed: 2 }), 'Lượt QC được giữ trên máy chủ: thoát app rồi vào lại vẫn còn, hết hạn lúc 00:00.')}
${panel('Hết lượt hôm nay', wheelScreen({ state: 'done', adUsed: 3 }), 'Nút khoá, đếm ngược đến 00:00 giờ Việt Nam. Chấm đỏ ở Trang chủ tắt.')}
</div>`, { width: 2200, previewH: 1900 });
}

function resultBoard() {
  const landed = (k) => ({ rotation: -S[k] * 45, win: S[k] });
  const vSlots = SLOTS.map((s) => `<div style="display:flex;flex-direction:column;align-items:center;gap:6px;width:100px"><span class="sw" style="width:64px;height:64px;border-radius:18px;border:3px solid var(--line);display:grid;place-items:center;background:${s.kind === 'jackpot' ? '#ece3ff' : s.fill}">${slotIconSvg(s, 44)}</span><b class="small" style="text-align:center;line-height:1.25">${s.kind === 'jackpot' ? 'May Mắn' : s.name}</b><span class="small muted" style="font-weight:700">${s.rate}</span></div>`).join('');
  return page('Vòng quay may mắn – kết quả, tỉ lệ, lịch sử', `<div class="boardwrap" style="width:2200px">
<div class="panel-wrap" style="width:900px"><p class="cap">Vòng quay · 8 ô (bảng đề xuất trong #189, admin đổi được)</p>
<div class="card pad" style="display:flex;gap:24px;align-items:center;flex-wrap:wrap"><div class="wheelstage">${wheelSvg({ size: 360 })}</div>
<div style="display:flex;flex-wrap:wrap;gap:12px;width:436px">${vSlots}</div></div>
<p class="annot" style="margin:12px 0 0">Mỗi ô có <b>màu riêng + icon + số</b>, không chỉ dựa vào màu. Ô May Mắn nền tím, chữ trắng. Admin đổi phần thưởng, app vẽ lại icon/số theo loại (Vàng, Gem, XP, lượt chơi, khung/danh hiệu); số ô cố định 8 cho bản đầu. Viền đỏ có 16 bóng đèn nhấp nháy, nhanh hơn khi đang quay.</p>
<p class="cap" style="margin-top:22px">Khung avatar "May Mắn" + danh hiệu</p>
<div class="card pad" style="display:flex;gap:22px;align-items:flex-end;flex-wrap:wrap"><div style="background:repeating-conic-gradient(#d9e3ef 0 25%,#fff 0 50%) 0 0/20px 20px;border-radius:12px;border:2px solid var(--line)">${luckyFrameSvg(200)}</div>
${[148, 96, 66, 44].map((s) => `<div style="display:flex;flex-direction:column;align-items:center;gap:6px">${avatar(s, 'lucky')}<span class="small muted" style="font-weight:600">${s}dp</span></div>`).join('')}
<span class="tag p" style="font-size:16px;padding:3px 14px">${ms('workspace_premium', 'font-size:18px;color:#e09a00')}May Mắn</span></div>
<p class="annot" style="margin:12px 0 0">Khung PNG 512×512 nền trong suốt ≤ 256 KB, lỗ tròn giữa cho avatar 78% (giống khung Noel). Đề xuất id <code>frame_lucky_wheel</code>, danh hiệu <code>title_lucky_wheel</code>, cả hai tạo trong admin như vật phẩm thường.</p></div>
${panel('Trúng thưởng thường', wheelScreen({ ...landed('gold500'), state: 'ad', dim: true, overlay: rewardDialog({}) }), 'Dùng lại hộp thoại "Nhận thưởng!" hiện có (ô quà vàng, TUYỆT VỜI). Ô trúng sáng nhấp nháy phía sau. Lượt chơi dùng vé hồng, Gem/XP dùng icon hiện có.')}
${panel('Trúng May Mắn', wheelScreen({ ...landed('jackpot'), state: 'ad', dim: true, overlay: jackpotDialog({}) }), 'Pháo giấy + tia sáng, xem trước khung trên avatar. "Đeo khung ngay" đổi khung trên hồ sơ. Rung mạnh hơn trên điện thoại.')}
${panel('Trúng May Mắn · đã có', wheelScreen({ ...landed('jackpot'), state: 'done', adUsed: 3, dim: true, overlay: jackpotDialog({ dup: true }) }), 'Mỗi món đã có đổi thành 10 Gem: có cả khung và danh hiệu → +20 Gem; chỉ có một món thì nhận món còn thiếu + 10 Gem.')}
${panel('Tỉ lệ', wheelScreen({ dim: true, overlay: oddsSheet() }), 'Mở từ nút "Tỉ lệ". Lấy từ cấu hình đang hiệu lực trên máy chủ, xếp từ cao xuống thấp.')}
${panel('Lịch sử', wheelScreen({ state: 'ad', adUsed: 2, dim: true, overlay: historySheet() }), 'Nhãn nguồn: Miễn phí (vàng) / QC (xanh). May Mắn trùng ghi rõ đã đổi sang Gem. Chưa quay lần nào: biểu tượng + "Chưa có lượt quay nào".')}
${panel('Web · hết lượt miễn phí', wheelScreen({ state: 'web' }), 'Web không có quảng cáo có thưởng: ô QC hiện "–" và một dòng giải thích, không có nút xem QC.')}
</div>`, { width: 2200, previewH: 2000 });
}


// ---------- Trang nghe thử âm thanh (tương tác) ----------
function soundDemo() {
  const synth = fs.readFileSync(path.join(HERE, 'wheel-sound.mjs'), 'utf8').replace(/^export /gm, '');
  const weights = SLOTS.map((s) => parseFloat(s.rate.replace(',', '.')));
  const names = SLOTS.map((s) => s.name);
  const row = (k, label, when) => `<tr><td><button class="btn w sm" data-play="${k}">${ms('volume_up', 'font-size:20px')}Nghe</button></td><td><b>${label}</b></td><td class="small muted">${when}</td><td class="small"><code>sounds/${k}.wav</code></td></tr>`;
  return `<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Vòng quay may mắn – âm thanh</title>
<link rel="stylesheet" href="./a1.css"><link rel="stylesheet" href="./card-events.css"><link rel="stylesheet" href="./lucky-wheel.css">
<link rel="stylesheet" href="${FONTS}">
<style>body{margin:0;background:#eaf3ff;font-family:var(--f-body);color:var(--ink)}
.wrap{display:flex;gap:28px;flex-wrap:wrap;padding:24px;align-items:flex-start}
table{border-collapse:collapse}td{padding:8px 10px;border-bottom:2px dashed var(--alt2);vertical-align:middle}
#res{min-height:30px}.wheel .disc{transition:none}</style></head>
<body><div class="wrap">
<div class="card pad stack" style="gap:14px;width:380px;align-items:center">
<h1 class="h2">Thử vòng quay có âm thanh</h1>
<div class="wheelstage">${wheelSvg({ size: 320 })}</div>
<button id="spin" class="btn y lg full shine"><span class="lbl">QUAY THỬ</span></button>
<label class="row small" style="gap:8px;font-weight:700"><input type="checkbox" id="snd" checked> Âm thanh (theo cài đặt "Âm thanh" trong app)</label>
<p id="res" class="h3" aria-live="polite"></p>
<button id="force" class="btn p sm full">Quay thử ra May Mắn</button>
<p class="small muted" style="margin:0">Kết quả ở trang này chọn ngẫu nhiên theo tỉ lệ trong bảng, chỉ để thử. Trong app máy chủ quyết định kết quả.</p>
</div>
<div class="card pad stack" style="gap:12px;max-width:760px">
<h2 class="h2">Âm thanh</h2>
<table>
${row('spin_tick', 'Tách', 'Mỗi lần kim qua vạch giữa hai ô; dày lúc đầu, thưa dần khi vòng chậm lại (tối thiểu cách 35 ms)')}
${row('win', 'Trúng thưởng', 'Khi vòng dừng ở ô thường: 4 nốt đi lên + lấp lánh, 0,85 s')}
<tr><td colspan="4" style="padding-top:16px"><b class="h3">Trúng May Mắn · chọn 1 trong 3 bản</b><br><span class="small muted">Tích chọn một bản: vòng quay thử (và nút "Quay thử ra May Mắn") sẽ phát bản đó khi trúng.</span></td></tr>
${JACKPOT_OPTIONS.map(([k, label, desc], i) => `<tr><td><button class="btn w sm" data-play="${k}">${ms('volume_up', 'font-size:20px')}Nghe</button></td><td><label class="row" style="gap:6px"><input type="radio" name="jp" value="${k}"${i ? '' : ' checked'}><b>${label}</b></label></td><td class="small muted">${desc}</td><td class="small"><code>sounds/${k}.wav</code></td></tr>`).join('\n')}
</table>
<p class="annot" style="margin:0">Tất cả âm thanh <b>tổng hợp bằng code</b> (<code>src/wheel-sound.mjs</code>), không dùng file của bên thứ ba nên không lo bản quyền. Xuất WAV 22 kHz mono, tổng ~${'${SIZE}'} KB.
App phát bằng SoundPool (Android), AVAudioPlayer (iOS), WebAudio (web); tắt khi người chơi tắt "Âm thanh" trong Cài đặt, không phát khi điện thoại ở chế độ im lặng (iOS). Mỗi tiếng tách đi kèm rung nhẹ trên điện thoại; trúng May Mắn rung mạnh hơn.</p>
</div></div>
<script>
${synth}
const WEIGHTS = ${JSON.stringify(weights)}, NAMES = ${JSON.stringify(names)};
let ctx, bufs = {}, angle = 0, busy = false;
function audio() {
  if (!ctx) {
    ctx = new AudioContext({ sampleRate: SOUND_RATE });
    for (const [k, f] of Object.entries(SOUNDS)) {
      const d = f(SOUND_RATE); let peak = 0; for (const x of d) peak = Math.max(peak, Math.abs(x));
      const b = ctx.createBuffer(1, d.length, SOUND_RATE), ch = b.getChannelData(0);
      for (let i = 0; i < d.length; i++) ch[i] = d[i] / peak * SOUND_GAIN[k];
      bufs[k] = b;
    }
  }
  ctx.resume(); return ctx;
}
function play(k, at = 0) {
  if (!document.getElementById('snd').checked) return;
  const c = audio(), s = c.createBufferSource(); s.buffer = bufs[k]; s.connect(c.destination); s.start(c.currentTime + at / 1000);
}
document.querySelectorAll('[data-play]').forEach((b) => b.onclick = () => { audio(); play(b.dataset.play); });
const disc = document.querySelector('.wheel .disc');
function spin(force) {
  if (busy) return; busy = true; audio();
  const total = WEIGHTS.reduce((a, b) => a + b, 0); let r = Math.random() * total, idx = 0;
  while ((r -= WEIGHTS[idx]) > 0) idx++;
  if (force) idx = WEIGHTS.length - 1;
  const start = angle, target = -idx * 45, base = ((start % 360) + 360) % 360;
  const delta = 5 * 360 + ((((target % 360) + 360) % 360 - base) + 360) % 360; // quay theo chiều kim đồng hồ, dừng đúng ô
  const dur = 3000, t0 = performance.now();
  document.getElementById('res').textContent = '';
  tickSchedule(delta, dur).forEach((ms) => play('spin_tick', ms));
  const ease = (x) => 1 - Math.pow(1 - x, 3);
  (function step(now) {
    const k = Math.min(1, (now - t0) / dur);
    angle = start + ease(k) * delta;
    disc.style.transform = 'rotate(' + angle + 'deg)';
    if (k < 1) return requestAnimationFrame(step);
    busy = false;
    play(idx === ${SLOTS.length - 1} ? document.querySelector('input[name=jp]:checked').value : 'win');
    document.getElementById('res').textContent = 'Trúng: ' + NAMES[idx];
  })(t0);
}
document.getElementById('spin').onclick = () => spin(false);
document.getElementById('force').onclick = () => spin(true);
</script></body></html>
`;
}

function responsive(name, width, body) {
  return [`preview-${name}-${width}.html`, page(`Xem trước ${name} ${width}`, body, { dc: false, bg: '#7ad8ff' })];
}
const files = [
  ['LuckyWheelSpin.dc.html', spinBoard()],
  ['LuckyWheelResult.dc.html', resultBoard()],
  responsive('home', 360, homeScreen({ width: 360, height: 740 })),
  responsive('wheel', 360, wheelScreen({ width: 360, height: 740 })),
  responsive('wheel', 430, wheelScreen({ width: 430, height: 932 })),
  responsive('wheel', 768, wheelScreen({ width: 768, height: 1024 })),
  responsive('wheel', 1280, wheelScreen({ width: 1280, height: 860, desktop: true, state: 'web' })),
  responsive('ad', 360, wheelScreen({ width: 360, height: 740, state: 'ad', adUsed: 1 })),
  responsive('done', 360, wheelScreen({ width: 360, height: 740, state: 'done', adUsed: 3 })),
  responsive('reward', 360, wheelScreen({ width: 360, height: 740, rotation: -S.gold500 * 45, win: S.gold500, state: 'ad', dim: true, overlay: rewardDialog({}) })),
  responsive('jackpot', 360, wheelScreen({ width: 360, height: 740, rotation: -S.jackpot * 45, win: S.jackpot, state: 'ad', dim: true, overlay: jackpotDialog({}) })),
  responsive('odds', 360, wheelScreen({ width: 360, height: 740, dim: true, overlay: oddsSheet() })),
  responsive('history', 360, wheelScreen({ width: 360, height: 740, state: 'ad', adUsed: 2, dim: true, overlay: historySheet() })),
];
fs.mkdirSync(path.join(OUT, 'sounds'), { recursive: true });
let size = 0;
for (const [k, f] of Object.entries(SOUNDS)) { const w = toWav(f(SOUND_RATE), SOUND_RATE, SOUND_GAIN[k]); size += w.length; fs.writeFileSync(path.join(OUT, 'sounds', `${k}.wav`), w); }
files.push(['LuckyWheelSound.html', soundDemo().replace('${SIZE}', String(Math.round(size / 1024)))]);
for (const [name, html] of files) fs.writeFileSync(path.join(OUT, name), html);
fs.copyFileSync(path.join(HERE, 'lucky-wheel.css'), path.join(OUT, 'lucky-wheel.css'));
fs.copyFileSync(path.join(CE, 'a1.css'), path.join(OUT, 'a1.css'));
fs.copyFileSync(path.join(CE, 'card-events.css'), path.join(OUT, 'card-events.css'));
console.log(files.map(([n]) => n).join('\n'));
