// Dựng các board thiết kế sự kiện thẻ Noel 2026 (PR 0 của #173).
// node docs/design/card-events/src/build.mjs   → ghi *.dc.html và preview-*.html vào docs/design/card-events/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { NOEL_CARDS as CARDS, cardArtSvg, cardBackSvg, noelFrameSvg, noelBannerSvg, L } from './noel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const AVATAR = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_blue.png';
const AVATAR2 = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_coral.png';
const LIGHTNING = '../../../artwork/avatar-frames/arcade_frame_lightning.png';
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';

const RARITY = {
  common: { vi: 'Thường', en: 'Common', stars: 1, tag: 'b' },
  rare: { vi: 'Hiếm', en: 'Rare', stars: 2, tag: 'p' },
  ultra: { vi: 'Cực hiếm', en: 'Ultra rare', stars: 3, tag: 'y' },
};
const byId = Object.fromEntries(CARDS.map((c) => [c.id.replace('noel26_', ''), c]));

// Trạng thái mẫu: 5/8 thẻ khác nhau, 4 thẻ trùng, mốc 3 chờ nhận.
const MID = { snowman: 2, candy_cane: 1, jingle_bell: 4, gingerbread: 1, twinkle_tree: 1 };
// Gần hết sự kiện: đủ 7/8, chỉ thiếu cực hiếm.
const LATE = { snowman: 3, candy_cane: 2, jingle_bell: 2, gingerbread: 1, stocking: 2, twinkle_tree: 1, reindeer: 1 };
const FULL = { snowman: 2, candy_cane: 1, jingle_bell: 2, gingerbread: 1, stocking: 1, twinkle_tree: 1, reindeer: 2, santa_tia: 1 };
const count = (owned, c) => owned[c.id.replace('noel26_', '')] ?? 0;
const distinct = (owned) => Object.values(owned).filter((n) => n > 0).length;
const dupes = (owned) => Object.values(owned).reduce((s, n) => s + Math.max(0, n - 1), 0);

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;

function card(c, { owned = true, n = 1, isNew = false, extra = '' } = {}) {
  const r = RARITY[c.rarity];
  const stars = ms('star').repeat(r.stars);
  const tw = c.rarity === 'ultra' && owned
    ? `<span class="tw" style="left:14%;top:52%">✦</span><span class="tw" style="right:12%;top:24%;animation-delay:-.9s">✦</span>` : '';
  const badge = !owned ? '' : isNew ? '<span class="new">MỚI</span>' : n > 1 ? `<span class="cnt" aria-label="Có ${n} thẻ">x${n}</span>` : '';
  return `<div class="nc r-${c.rarity}${owned ? '' : ' off'}" role="img" aria-label="${c.vi}, ${r.vi}, ${owned ? `có ${n}` : 'chưa có'}"${extra}>
<span class="rar" aria-hidden="true">${stars}</span>${badge}
<div class="art">${cardArtSvg(c)}${owned ? '' : `<span class="lock">${ms('lock')}</span>`}</div>${tw}
<div class="nm">${c.vi}</div></div>`;
}

const flipCard = (c, cls = '', isNew = true, n = 1) =>
  `<div class="flip ${cls}"><div class="in"><div class="face back">${cardBackSvg()}</div><div class="face front">${card(c, { isNew, n })}</div></div></div>`;

const coin = (s = 18) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 17) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;
const xp = () => ms('star', 'color:var(--b2)');
const chip = (icon, text, cls = '') => `<span class="rchip ${cls}">${icon}${text}</span>`;
const frameMini = (s = 22) => `<span class="mini-frame" aria-hidden="true" style="width:${s}px;height:${s}px;display:inline-block">${noelFrameSvg(s)}</span>`;

const MILESTONES = [
  { at: 3, chips: () => [chip(coin(), '500'), chip(xp(), '50 XP'), chip(gem(), '2')] },
  { at: 6, chips: () => [chip(gem(), '10'), chip(coin(), '500'), chip(xp(), '100 XP')] },
  { at: 8, chips: () => [chip(coin(), '1.000'), chip(gem(), '20'), chip(frameMini(), 'Khung Noel 2026', 'special'), chip(ms('workspace_premium', 'color:#e09a00'), 'Danh hiệu Noel 2026', 'special')] },
];

function cols(width, n) {
  if (width < 600) return n <= 4 ? 2 : 3;
  return 4;
}

function milestoneTrack(have, total, claimed) {
  const fill = Math.min(100, (have / total) * 100);
  const nodes = MILESTONES.map((m) => {
    const st = claimed.includes(m.at) ? 'done' : have >= m.at ? 'claim' : 'lock';
    const icon = st === 'done' ? 'check_circle' : m.at === total ? 'workspace_premium' : 'redeem';
    return `<span class="mnode ${st}${m.at === total ? ' big' : ''}" style="left:${(m.at / total) * 100}%"><span class="gb">${ms(icon)}</span><b>${m.at} thẻ</b></span>`;
  }).join('');
  return `<div class="mtrack" role="img" aria-label="Tiến độ ${have} trên ${total} thẻ, mốc 3, 6 và 8"><div class="bar"><i style="width:${fill}%"></i></div>${nodes}</div>`;
}

function milestoneRows(have, claimed) {
  return MILESTONES.map((m) => {
    const st = claimed.includes(m.at) ? 'done' : have >= m.at ? 'claim' : 'lock';
    const act = st === 'done' ? `<span class="tag g">${ms('check', 'font-size:14px')}Đã nhận</span>`
      : st === 'claim' ? '<button class="btn y sm shine"><span class="lbl">NHẬN</span></button>'
        : `<span class="tag" style="background:var(--alt);color:var(--muted);border:2px solid var(--alt2)">${ms('lock', 'font-size:14px')}${have}/${m.at}</span>`;
    return `<div class="mrow ${st}"><span class="mi"><b>${m.at}</b><span>thẻ</span></span><div class="grow"><div class="rchips">${m.chips().join('')}</div></div><div class="act">${act}</div></div>`;
  }).join('');
}

function grid(owned, width, n = CARDS.length, newId) {
  const list = cardsFor(n);
  const have = Math.round(n * 0.6);
  return `<div class="cgrid" style="--cols:${cols(width, n)}">${list.map((c, i) => {
    const k = n === CARDS.length ? count(owned, c) : (c.rarity !== 'ultra' && i < have + 1 && i % 4 !== 3 ? 1 + (i % 3 === 0 ? 1 : 0) : 0);
    return card(c, { owned: k > 0, n: k, isNew: c.id === newId });
  }).join('')}</div>`;
}

/** Với bộ 4–12 thẻ (thử co giãn lưới) lặp lại hình Noel, đổi tên để dễ đếm. */
function cardsFor(n) {
  if (n === CARDS.length) return CARDS;
  const commons = CARDS.filter((c) => c.rarity === 'common');
  const rares = CARDS.filter((c) => c.rarity === 'rare');
  const ultra = CARDS.find((c) => c.rarity === 'ultra');
  const plan = { 4: [3, 0], 6: [4, 1], 12: [8, 3] }[n] ?? [n - 3, 2];
  const out = [];
  for (let i = 0; i < plan[0]; i++) out.push({ ...commons[i % commons.length], id: `x_c${i}`, vi: `Thẻ thường ${i + 1}` });
  for (let i = 0; i < plan[1]; i++) out.push({ ...rares[i % rares.length], id: `x_r${i}`, vi: `Thẻ hiếm ${i + 1}` });
  out.push({ ...ultra, id: 'x_u', vi: 'Thẻ cực hiếm' });
  return out;
}

function ownedIn(n) {
  const h = Math.round(n * 0.6);
  return cardsFor(n).filter((c, i) => c.rarity !== 'ultra' && i < h + 1 && i % 4 !== 3).length;
}

function hero({ ended = false } = {}) {
  const cd = ended
    ? `<span class="cd warn">${ms('hourglass_bottom')}Hết rơi thẻ · còn 2 ngày nhận quà</span>`
    : `<span class="cd">${ms('timer')}Còn 9 ngày 04:12:33</span>`;
  return `<section class="card evhero" aria-label="Săn thẻ Noel">
<div class="art">${noelBannerSvg()}<div class="ttl"><span class="tag r">20/12 – 03/01</span><h2 class="h1 stroke">Săn thẻ Noel</h2></div></div>
<div class="meta">${cd}<span class="small muted" style="font-weight:600">${ended ? 'Đổi thẻ và nhận quà đến 23:59 06/01' : 'Đổi thẻ, nhận quà đến 06/01'}</span></div></section>`;
}

function rules() {
  const li = (icon, color, text) => `<li style="display:flex;gap:10px;align-items:flex-start"><span class="ico" style="width:30px;height:30px;border-radius:9px;background:${color}">${ms(icon, 'font-size:17px')}</span><span class="body" style="flex:1">${text}</span></li>`;
  const rate = (r, k, rate) => `<div class="row" style="gap:8px;padding:8px 0;border-bottom:2px dashed var(--alt2)"><span class="tag ${RARITY[r].tag}" style="min-width:94px;justify-content:center">${ms('star', 'font-size:13px').repeat(RARITY[r].stars)} ${RARITY[r].vi}</span><span class="body" style="flex:1">${k}</span><b class="d" style="font-size:16px">${rate}</b></div>`;
  return `<section class="card pad stack" id="rules" style="gap:12px">
<h2 class="h2 row" style="gap:8px">${ms('menu_book', 'color:var(--b2);font-size:26px')}Luật chơi</h2>
<ul style="list-style:none;margin:0;padding:0;display:flex;flex-direction:column;gap:10px">
${li('emoji_events', 'var(--y2)', '<b>Thắng</b> trận đấu thường hoặc đấu hạng: chắc chắn nhận 1 thẻ.')}
${li('balance', 'var(--b2)', '<b>Hòa hoặc thua</b>: 50% cơ hội nhận 1 thẻ. Chủ động rời trận: không có thẻ.')}
${li('calendar_month', 'var(--g2)', '<b>Điểm danh</b> mỗi ngày: thêm 1 thẻ.')}
${li('block', '#8aa6c8', 'Luyện tập, đấu giải và đấu với máy không rơi thẻ.')}
${li('swap_horiz', 'var(--p2)', '<b>3 thẻ trùng</b> đổi 1 thẻ bạn chưa có. Không đổi ra thẻ cực hiếm.')}
${li('schedule', 'var(--r2)', 'Rơi thẻ đến 23:59 ngày 03/01, đổi thẻ và nhận quà đến 23:59 ngày 06/01 (giờ Việt Nam). Sau đó thẻ chỉ còn trong lịch sử.')}
</ul>
<div><p class="h3" style="margin:4px 0 2px">Tỉ lệ rơi mỗi thẻ</p>${rate('common', '5 thẻ', '16,3%')}${rate('rare', '2 thẻ', '8,5%')}${rate('ultra', '1 thẻ', '1,5%')}</div>
</section>`;
}

function snow(count = 14, w = 390, h = 900) {
  let s = '';
  for (let i = 0; i < count; i++) {
    const x = (i * 97) % w, y = (i * 211) % h, r = 3 + (i % 3) * 2;
    s += `<i class="deco" style="left:${x}px;top:${y}px;width:${r}px;height:${r}px;border-radius:50%;background:#fff;opacity:.85;animation:fall ${9 + (i % 5)}s linear infinite;animation-delay:-${i}s"></i>`;
  }
  return s;
}

function eventScreen({ width = 390, owned = MID, claimed = [], ended = false, height, n = 8, newId } = {}) {
  const have = n === 8 ? distinct(owned) : Math.round(n * 0.6);
  const d = dupes(owned);
  const onlyUltra = have === CARDS.length - 1 && !count(owned, byId.santa_tia);
  const exchange = onlyUltra
    ? `<button class="btn b full off" disabled aria-disabled="true">${ms('swap_horiz')}<span class="lbl">Đổi thẻ trùng</span></button>
<p class="small muted" style="margin:0;text-align:center">Chỉ còn thiếu thẻ cực hiếm. Thẻ này chỉ rơi từ trận đấu và điểm danh.</p>`
    : `<button class="btn b full">${ms('swap_horiz')}<span class="lbl">Đổi thẻ trùng</span><span class="tag" style="background:#fff;color:var(--bd);border:2px solid var(--bd);margin-left:2px">${d} trùng</span></button>
<p class="small muted" style="margin:0;text-align:center">3 thẻ trùng đổi 1 thẻ bạn chưa có.</p>`;
  return `<main class="scr tall" style="width:${width}px;${height ? `height:${height}px;min-height:0;` : ''}">
<div class="deco burst" style="top:220px"></div>${snow(16, width, 1400)}
<div class="deco hill" style="height:420px;bottom:0"></div><div class="deco hill2" style="height:340px"></div>
<header class="hdr" style="${width > 760 ? 'max-width:720px;margin:0 auto;left:0;right:0;padding:0 20px' : ''}"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">Sự kiện Noel</h1><a class="ib w" href="#rules" aria-label="Luật chơi">${ms('help')}</a></header>
<div class="page notabs wrapc" style="padding-top:82px;gap:18px">
${hero({ ended })}
<section class="card pad stack" style="gap:12px" aria-label="Bộ sưu tập">
<div class="row" style="justify-content:space-between"><h2 class="h2">Bộ sưu tập</h2><span class="tag b" style="font-size:14px">${have}/${n} thẻ</span></div>
${milestoneTrack(have, n, claimed)}
${grid(owned, width, n, newId)}
${exchange}
</section>
<section class="card" aria-label="Quà mốc"><div class="pad" style="padding-bottom:4px"><h2 class="h2">Quà mốc</h2><p class="small muted" style="margin:2px 0 0;font-weight:600">Tính theo số thẻ khác nhau bạn đã có. Mỗi mốc nhận 1 lần.</p></div>${milestoneRows(have, claimed)}</section>
${rules()}
</div></main>`;
}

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

const avatar = (size, frame = 'lightning', src = AVATAR) => {
  const f = frame === 'noel' ? `<span style="position:absolute;inset:0">${noelFrameSvg(size)}</span>`
    : frame === 'lightning' ? `<img src="${LIGHTNING}" alt="" style="position:absolute;inset:0;width:100%;height:100%">` : '';
  const a = frame ? 0.78 : 1;
  return `<span style="position:relative;width:${size}px;height:${size}px;flex:none;display:inline-block"><img src="${src}" alt="" style="position:absolute;left:${(1 - a) / 2 * 100}%;top:${(1 - a) / 2 * 100}%;width:${a * 100}%;height:${a * 100}%;border-radius:50%;object-fit:cover;background:#dbe9fb">${f}</span>`;
};

function homeBanner() {
  return `<a class="evb" href="NoelEvent.dc.html" aria-label="Săn thẻ Noel, 5 trên 8 thẻ, còn 9 ngày">
<div class="art">${noelBannerSvg()}<span class="cd">${ms('timer')}9 ngày</span></div>
<div class="info"><div class="grow"><b>Săn thẻ Noel</b><span class="row" style="gap:6px"><span class="bar thin" style="flex:1;display:block"><i style="width:62.5%"></i></span><span class="n">5/8</span></span></div>${ms('chevron_right', 'font-size:24px;color:var(--line)')}</div></a>`;
}

function homeScreen({ width = 390, height = 920, desktop = false } = {}) {
  const sidei = (icon, color, label, badge = '') => `<a class="sidei" href="#"><span class="box">${ms(icon, `color:${color}`)}${badge}</span>${label}</a>`;
  const colW = desktop ? 'max-width:1040px;margin:0 auto;' : '';
  return `<main class="scr" style="width:${width}px;height:${height}px">
<div class="deco burst" style="top:360px"></div><span class="sun" style="left:-34px;top:200px"></span>
<span class="cloud2" style="top:250px"></span>${snow(12, width, height)}
<div class="deco hill" style="height:300px"></div><div class="deco hill2" style="height:240px"></div>
<header class="topbar"><span class="pill">${coin(20)}12,5K<span class="plus">+</span></span><span class="pill">${gem(20)}320<span class="plus">+</span></span><span style="flex:1"></span><a class="ib" href="#" aria-label="Thông báo">${ms('notifications')}<span class="badge">2</span></a></header>
<div class="page" style="padding-top:86px;gap:18px;${colW}">
<a href="#" class="card pad" style="display:flex;gap:14px;align-items:center;color:inherit;padding:10px 16px">${avatar(84)}<span style="flex:1;min-width:0;display:flex;flex-direction:column;gap:6px"><span class="h3" style="font-size:20px">HienTX</span><span class="small muted" style="font-weight:600;display:flex;gap:8px;align-items:center">Elo 1742 <span class="tag y">Đang phân hạng</span></span><span class="bar thin" style="display:block"><i style="width:88%"></i></span></span></a>
<section style="position:relative;height:${desktop ? 340 : 300}px">
<nav aria-label="Sự kiện và hộp quà" style="position:absolute;left:0;top:0;display:flex;flex-direction:column;gap:14px">${sidei('celebration', '#e0401a', 'Sự kiện', '<span class="badge" style="background:#d0303a">!</span>')}${sidei('mail', 'var(--p2)', 'Hộp quà')}</nav>
<div style="position:absolute;left:${desktop ? 'calc(50% - 190px)' : '76px'};right:${desktop ? 'calc(50% - 190px)' : '76px'};top:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:flex-start;gap:10px">
${homeBanner()}
${mascot(desktop ? 100 : 112)}
</div>
<nav aria-label="Lối tắt" style="position:absolute;right:0;top:0;display:flex;flex-direction:column;gap:14px">${sidei('calendar_month', 'var(--b2)', 'Điểm danh', '<span class="badge">!</span>')}${sidei('task_alt', 'var(--g2)', 'Nhiệm vụ')}${sidei('emoji_events', '#e09a00', 'Giải đấu')}</nav>
</section>
<div class="stack" style="gap:18px"><a href="#" class="btn y xl full shine breathe"><span class="lbl">CHƠI NGAY</span></a>
<div style="display:flex;gap:14px;width:100%"><a href="#" class="btn b" style="flex:1;white-space:nowrap;padding:0 10px">${ms('add_circle')}<span class="lbl">Tạo phòng</span></a><a href="#" class="btn p" style="flex:1;white-space:nowrap;padding:0 10px">${ms('login')}<span class="lbl">Vào phòng</span></a></div></div>
</div>
<nav class="tabs" aria-label="Điều hướng chính"><a class="tab on" href="#">${ms('home')}Trang chủ</a><a class="tab" href="#">${ms('leaderboard')}Hạng</a><a class="tab play" href="#">${ms('play_arrow')}Chơi</a><a class="tab" href="#">${ms('shield')}Bang</a><a class="tab" href="#">${ms('person')}Tôi</a></nav>
</main>`;
}

function scoreCard() {
  return `<section class="card pad" style="display:flex;flex-direction:column;gap:14px">
<div class="row" style="justify-content:space-between"><span style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(66)}<b class="h3">Bạn</b></span><span class="row" style="gap:12px"><span class="d" style="font-size:40px;line-height:1">50</span><span class="d muted" style="font-size:20px">vs</span><span class="d" style="font-size:40px;line-height:1;color:#b3202b">43</span></span><span style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(56, '', AVATAR2)}<b class="h3" style="white-space:nowrap">Minh Anh</b></span></div>
<div class="row small muted" style="justify-content:space-around;font-weight:700;border-top:2px dashed var(--alt2);padding-top:12px;text-align:center"><span><b class="d" style="display:block;font-size:17px;color:var(--ink)">1:14</b>Thời gian</span><span><b class="d" style="display:block;font-size:17px;color:var(--ink)">98%</b>Chính xác</span><span><b class="d" style="display:block;font-size:17px;color:var(--ink)">--</b>Phản xạ TB</span></div>
<div style="display:flex;flex-direction:column;gap:6px"><div class="row" style="justify-content:space-between"><span class="h3">Elo 1760 <span style="color:#1f7a14">+18</span></span><span class="tag y">Bạch kim</span></div><div class="bar"><i style="width:84%"></i></div></div></section>`;
}

function rewardTiles() {
  const t = (icon, v, l) => `<div class="card soft" style="flex:1;padding:12px 6px;display:flex;flex-direction:column;align-items:center;gap:4px">${icon}<span class="d" style="font-size:20px">${v}</span><span class="small muted" style="font-weight:700">${l}</span></div>`;
  return `<div style="display:flex;gap:12px">${t(coin(30), '+100', 'Vàng')}${t(ms('star', 'font-size:32px;color:var(--b2)'), '+30', 'XP')}${t(ms('task_alt', 'font-size:32px;color:var(--g2)'), '1/2', 'Nhiệm vụ')}</div>`;
}

function cardResultRow({ c = byId.reindeer, kind = 'new', have = 6 } = {}) {
  if (kind === 'none') {
    return `<section class="card evrow" aria-label="Thẻ Noel"><span class="cback-mini" style="width:46px;height:62px;filter:grayscale(1);opacity:.55">${cardBackSvg()}</span>
<div class="grow"><span class="h3">Lần này chưa có thẻ Noel</span><span class="small muted" style="font-weight:600">Hòa hoặc thua có 50% cơ hội nhận thẻ. Thắng chắc chắn có thẻ.</span></div></section>`;
  }
  const tag = kind === 'new' ? '<span class="tag r">MỚI</span>' : '<span class="tag b">Trùng · có 2</span>';
  return `<section class="card evrow" aria-label="Nhận thẻ Noel"><div class="mini">${card(c, { isNew: false })}</div>
<div class="grow"><span class="small muted" style="font-weight:700">Thẻ Noel · bộ sưu tập ${have}/8</span><span class="h3">${c.vi}</span><span class="row" style="gap:6px;flex-wrap:wrap"><span class="tag ${RARITY[c.rarity].tag}">${ms('star', 'font-size:13px').repeat(RARITY[c.rarity].stars)} ${RARITY[c.rarity].vi}</span>${tag}</span></div>
<a href="NoelEvent.dc.html" class="ib w" aria-label="Xem sự kiện Noel">${ms('chevron_right')}</a></section>`;
}

function resultScreen({ width = 390, height, reveal = false, row = 'new', still = false } = {}) {
  const ov = reveal ? revealOverlay({}) : '';
  return `<main class="scr${reveal ? '' : ' tall'}" style="width:${width}px;${height ? `height:${height}px;` : ''}">
<div class="deco" style="left:50%;top:170px;width:760px;height:760px;margin:-380px 0 0 -380px;border-radius:50%;background:repeating-conic-gradient(#fff5b070 0 10deg,transparent 10deg 20deg);-webkit-mask:radial-gradient(circle,#000 5%,transparent 60%)"></div>
<div class="deco hill" style="height:320px"></div><div class="deco hill2" style="height:240px"></div>
<i class="conf" style="left:30px;background:#ffd23f"></i><i class="conf" style="left:160px;background:#3d8bff;animation-delay:-2.2s"></i><i class="conf" style="left:300px;background:#7a4dff;animation-delay:-3.1s"></i>
<div class="page notabs wrapc" style="padding-top:18px;gap:20px">
<div class="row" style="justify-content:space-between;align-items:flex-start"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a>
<div style="display:flex;flex-direction:column;align-items:center;gap:4px"><div style="display:flex;align-items:flex-end;gap:2px"><span class="ms star" style="font-size:44px">star</span><span class="ms star" style="font-size:60px">star</span><span class="ms star" style="font-size:44px">star</span></div>${mascot(100)}</div><span style="width:44px"></span></div>
<h1 class="ribbon" style="margin:-6px 4px 0">CHIẾN THẮNG!</h1>
${scoreCard()}
${rewardTiles()}
${cardResultRow({ kind: row })}
<div class="stack" style="gap:16px"><a href="#" class="btn y xl full shine" style="height:72px;font-size:30px"><span class="lbl">CHƠI TIẾP</span></a>
<div style="display:flex;gap:14px"><button class="btn b" style="flex:1">${ms('replay')}<span class="lbl">Tái đấu</span></button><a href="#" class="btn w" style="flex:1">${ms('home')}Về sảnh</a></div></div>
</div>${ov}</main>`;
}

function revealOverlay({ c = byId.reindeer, title = 'Nhận thẻ Noel!', sub = '', extra = '', flipCls = '' }) {
  return `<div class="reveal" role="dialog" aria-label="${title} ${c.vi}"><div class="rays2" style="top:44%"></div>
<h2 class="h1 stroke">${title}</h2>${sub}
<div style="width:min(210px,56vw)">${flipCard(c, flipCls)}</div>
<div class="row" style="gap:8px;justify-content:center;flex-wrap:wrap"><span class="tag ${RARITY[c.rarity].tag}" style="font-size:14px">${ms('star', 'font-size:14px').repeat(RARITY[c.rarity].stars)} ${RARITY[c.rarity].vi}</span><span class="tag r" style="font-size:14px">Thẻ mới · 6/8</span></div>
${extra}
<button class="btn y lg shine" style="width:min(300px,100%)"><span class="lbl">TIẾP TỤC</span></button>
<span class="small" style="color:#fff;font-weight:600">Chạm để lật ngay · tự đóng sau 4 giây</span></div>`;
}

function checkInSheet({ width = 390, height = 844, reveal = false } = {}) {
  const dd = (bg, color, inner, extra = '') => `<div style="height:58px;border-radius:13px;border:2px solid ${extra.includes('border') ? '#7a3d00' : 'var(--line)'};background:${bg};color:${color};display:flex;flex-direction:column;align-items:center;justify-content:center;gap:2px;font:800 13px var(--f-display);${extra}">${inner}</div>`;
  const ov = reveal ? revealOverlay({ c: byId.stocking, title: 'Quà điểm danh', sub: `<span class="row" style="gap:8px"><span class="pill">${coin(20)}+80</span><span class="pill">${ms('style', 'color:#d0303a;font-size:20px')}+1 thẻ Noel</span></span>` }) : '';
  return `<main class="scr dim" style="width:${width}px;height:${height}px">
<div class="deco burst"></div><div class="deco hill"></div><div class="deco hill2"></div>
<section class="sheet" aria-label="Điểm danh" style="padding:12px 20px 22px">
<div class="grab"></div>
<div class="row" style="justify-content:space-between"><h2 class="h2" style="font-size:26px">Điểm danh</h2><span class="tag y" style="font-size:13px">${ms('local_fire_department', 'font-size:16px;color:#e06a00')}Chuỗi 12 ngày</span></div>
<p class="small muted" style="margin:4px 0 12px">Sang ngày mới lúc 00:00 giờ Việt Nam. Bỏ lỡ một ngày, chuỗi tính lại từ đầu.</p>
<div style="display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:6px">
${dd('#dff8d0', '#1f5a10', ms('check', 'font-size:18px') + 'T2')}${dd('#dff8d0', '#1f5a10', ms('check', 'font-size:18px') + 'T3')}${dd('#dff8d0', '#1f5a10', ms('check', 'font-size:18px') + 'T4')}
${dd('linear-gradient(var(--y1),var(--y2))', '#5a2b00', coin(18) + '80', 'border-color:#7a3d00;box-shadow:0 3px 0 var(--yd);animation:pulse 1.6s infinite')}${dd('#fff', 'var(--muted)', coin(18) + '100')}${dd('#fff', 'var(--muted)', coin(18) + '120')}${dd('#ece3ff', 'var(--pd)', ms('redeem', 'font-size:20px') + 'CN')}</div>
<div class="card soft" style="margin-top:14px;padding:10px 12px;box-shadow:none;border-width:2px;height:118px;overflow:hidden;position:relative"><div class="row" style="justify-content:space-between"><span class="ib w" style="width:40px;height:40px">${ms('chevron_left')}</span><span class="h3">Tháng 12/2026</span><span class="ib w" style="width:40px;height:40px;opacity:.4">${ms('chevron_right')}</span></div><p class="small muted" style="margin:10px 0 0;text-align:center">(lịch tháng giữ nguyên như hiện tại)</p></div>
<div class="card soft" style="margin-top:14px;padding:10px 12px;display:flex;align-items:center;gap:12px;border-color:#c0202c;box-shadow:0 3px 0 #8a1a22;background:linear-gradient(90deg,#fff0f0,#fff)">
<span class="cback-mini">${cardBackSvg()}</span><span style="flex:1;min-width:0;display:flex;flex-direction:column;gap:2px"><b class="h3" style="font-size:15px">Sự kiện Noel</b><span class="small muted" style="font-weight:600">Mỗi lần điểm danh nhận thêm 1 thẻ.</span></span><span class="tag r" style="font-size:14px">+1 thẻ</span></div>
<button class="btn y lg full shine" style="margin-top:14px"><span class="lbl">ĐIỂM DANH · +80</span>${coin(26)}<span class="lbl">+1</span>${ms('style', 'font-size:24px;color:#fff;-webkit-text-stroke:1px #a35200')}</button>
</section>${ov}</main>`;
}

function exchangeSheet({ width = 390, height = 844 } = {}) {
  const x = (c, have, pick) => `<div class="xrow"><div class="mini">${card(c, { n: have })}</div><div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:2px"><b class="h3" style="font-size:15px">${c.vi}</b><span class="small muted" style="font-weight:600">${have - 1} thẻ trùng</span></div>
<div class="step"><button class="ib w" aria-label="Bớt 1 ${c.vi}"${pick === 0 ? ' disabled style="opacity:.4"' : ''}>${ms('remove')}</button><b aria-live="polite">${pick}</b><button class="ib w" aria-label="Thêm 1 ${c.vi}"${pick >= have - 1 ? ' disabled style="opacity:.4"' : ''}>${ms('add')}</button></div></div>`;
  return `<main class="scr dim" style="width:${width}px;height:${height}px">
<div class="deco burst"></div><div class="deco hill"></div>
<section class="sheet" aria-label="Đổi thẻ trùng" style="padding:12px 20px 22px">
<div class="grab"></div>
<div class="row" style="justify-content:space-between"><h2 class="h2" style="font-size:26px">Đổi thẻ trùng</h2><button class="ib w" aria-label="Đóng">${ms('close')}</button></div>
<p class="small muted" style="margin:6px 0 12px">Chọn 3 thẻ trùng. Bạn nhận ngẫu nhiên 1 thẻ <b>chưa có</b>: thẻ thường dễ ra hơn thẻ hiếm, không ra thẻ cực hiếm.</p>
<div class="card soft" style="box-shadow:none;border-width:2px;padding:10px 12px;display:flex;align-items:center;gap:12px"><div class="slots" aria-hidden="true"><i class="f"></i><i class="f"></i><i class="f"></i></div><b class="h3" style="flex:1">Đã chọn 3/3</b>${ms('arrow_forward', 'color:var(--line)')}<span class="cback-mini" style="position:relative">${cardBackSvg()}<span class="ms" style="position:absolute;inset:0;display:grid;place-items:center;color:#fff;font-size:20px;text-shadow:0 1px 0 #8a1a22">question_mark</span></span></div>
<div style="margin-top:6px">${x(byId.jingle_bell, 4, 2)}${x(byId.snowman, 2, 1)}</div>
<div class="row small muted" style="gap:6px;margin:8px 0 0;font-weight:600;flex-wrap:wrap">Có thể ra:<span class="tag b">Tất quà đỏ</span><span class="tag p">Tuần lộc Tia Chớp</span></div>
<button class="btn y lg full shine" style="margin-top:16px">${ms('swap_horiz', 'font-size:28px')}<span class="lbl">ĐỔI 3 THẺ</span></button>
</section></main>`;
}

function fullSetDialog({ width = 390, height = 844 } = {}) {
  return `<main class="scr dim" style="width:${width}px;height:${height}px">
<div class="deco burst"></div><div class="deco hill"></div><div class="deco hill2"></div>
<section class="dialog" role="dialog" aria-label="Quà mốc 8 thẻ" style="top:120px;padding-top:30px;overflow:hidden">
<div class="rays2" style="top:36%;width:460px;height:460px;margin:-230px 0 0 -230px"></div>
<h2 class="ribbon" style="font-size:26px;height:50px;margin:-8px 0 14px;position:relative">ĐỦ BỘ NOEL!</h2>
<div style="position:relative;display:flex;justify-content:center">${avatar(148, 'noel')}</div>
<p class="h3" style="margin:10px 0 6px;position:relative">Quà mốc 8 thẻ</p>
<div class="rchips" style="justify-content:center;position:relative">${chip(coin(), '+1.000')}${chip(gem(), '+20')}${chip(frameMini(), 'Khung Noel 2026', 'special')}</div>
<div style="margin:12px 0 4px;position:relative;display:flex;flex-direction:column;align-items:center;gap:4px"><span class="small muted" style="font-weight:600">Danh hiệu mới</span><span class="tag p" style="font-size:16px;padding:3px 14px">${ms('workspace_premium', 'font-size:18px;color:#e09a00')}Noel 2026</span></div>
<div class="stack" style="gap:12px;margin-top:16px;position:relative"><button class="btn y lg full shine"><span class="lbl">ĐEO KHUNG NGAY</span></button><button class="btn w full">Để sau</button></div>
</section></main>`;
}

function cardDetailSheet({ width = 390, height = 844 } = {}) {
  const c = byId.reindeer;
  return `<main class="scr dim" style="width:${width}px;height:${height}px">
<div class="deco burst"></div><div class="deco hill"></div>
<section class="sheet" aria-label="Chi tiết thẻ" style="padding:12px 20px 24px;text-align:center">
<div class="grab"></div><div class="row" style="justify-content:flex-end;margin-bottom:-36px"><button class="ib w" aria-label="Đóng">${ms('close')}</button></div>
<div style="width:180px;margin:0 auto">${card(c, { n: 2 })}</div>
<h2 class="h2" style="margin-top:14px">${c.vi}</h2><p class="small muted" style="margin:2px 0 8px;font-weight:600">${c.en}</p>
<div class="row" style="justify-content:center;gap:8px"><span class="tag p" style="font-size:14px">${ms('star', 'font-size:14px').repeat(2)} Hiếm · 8,5%</span><span class="tag b" style="font-size:14px">Bạn có 2</span></div>
<p class="small muted" style="margin:12px 0 0">Nhận từ: thắng/hòa/thua trận đấu thường và đấu hạng, điểm danh, đổi 3 thẻ trùng.</p>
</section></main>`;
}

// ---------- trang ----------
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

// Board 1: bộ thẻ, độ hiếm, trạng thái, khung, banner
function cardsBoard() {
  const big = CARDS.map((c) => `<div style="width:170px;display:flex;flex-direction:column;gap:8px">${card(c)}<div class="small" style="text-align:center;line-height:1.3"><b>${c.vi}</b><br><span class="muted">${c.en} · ${RARITY[c.rarity].vi} · ${c.rate}</span></div></div>`).join('');
  const states = `<div style="display:flex;gap:16px;flex-wrap:wrap;align-items:flex-start">
${[['Chưa có · thường', card(byId.stocking, { owned: false })], ['Chưa có · hiếm', card(byId.reindeer, { owned: false })], ['Chưa có · cực hiếm', card(byId.santa_tia, { owned: false })], ['Có 4 (3 trùng)', card(byId.jingle_bell, { n: 4 })], ['Vừa nhận', card(byId.twinkle_tree, { isNew: true })], ['Mặt sau (lật)', `<div class="flip at0 solo">${'<div class="in"><div class="face back">' + cardBackSvg() + '</div></div>'}</div>`]]
    .map(([t, h]) => `<div style="width:120px;display:flex;flex-direction:column;gap:6px"><span class="small" style="font-weight:700;text-align:center">${t}</span>${h}</div>`).join('')}</div>`;
  const frames = `<div style="display:flex;gap:22px;align-items:flex-end;flex-wrap:wrap">
<div style="display:flex;flex-direction:column;align-items:center;gap:6px"><div style="background:repeating-conic-gradient(#d9e3ef 0 25%,#fff 0 50%) 0 0/20px 20px;border-radius:12px;border:2px solid var(--line)">${noelFrameSvg(220)}</div><span class="small muted" style="font-weight:600">PNG 512×512, nền trong suốt</span></div>
${[148, 96, 66, 44].map((s) => `<div style="display:flex;flex-direction:column;align-items:center;gap:6px">${avatar(s, 'noel')}<span class="small muted" style="font-weight:600">${s}dp</span></div>`).join('')}
<div style="display:flex;flex-direction:column;align-items:flex-start;gap:8px"><span class="small muted" style="font-weight:600">Danh hiệu (dùng kiểu thẻ danh hiệu hiện có)</span><span class="tag p" style="font-size:16px;padding:3px 14px">${ms('workspace_premium', 'font-size:18px;color:#e09a00')}Noel 2026</span><span class="small muted">EN: Noel 2026</span></div></div>`;
  const banner = `<div style="display:flex;gap:22px;align-items:flex-start;flex-wrap:wrap"><div style="width:520px;aspect-ratio:2/1;border:3px solid var(--line);border-radius:18px;overflow:hidden">${noelBannerSvg()}</div>
<div style="width:200px">${homeBanner()}</div><div style="width:164px">${homeBanner()}</div></div>
<p class="annot" style="max-width:920px;margin-top:12px">Hình banner tải lên <b>không có chữ</b> (1080×540, tỉ lệ 2:1, chủ thể ở nửa phải). App tự vẽ tên sự kiện, đếm ngược và tiến độ theo ngôn ngữ người chơi, rồi cắt hình theo khung (Trang chủ 2,2:1 · màn sự kiện 2:1). Bên phải: banner Trang chủ ở 390dp và 360dp.</p>`;
  return page('Thẻ Noel 2026 – bộ thẻ, khung, banner', `<div style="width:1640px;display:flex;flex-direction:column;gap:26px;padding:24px;box-sizing:border-box;background:#eaf3ff;font-family:var(--f-body);color:var(--ink)">
<div><p class="cap">Bộ 8 thẻ Noel 2026 · 5 thường (1★, viền navy) · 2 hiếm (2★, viền tím) · 1 cực hiếm (3★, viền vàng, tia sáng, lấp lánh)</p><div style="display:flex;gap:22px;flex-wrap:wrap">${big}</div></div>
<div><p class="cap">Trạng thái thẻ</p>${states}<p class="annot" style="max-width:920px;margin-top:12px">Độ hiếm hiển thị bằng <b>số sao + màu viền</b> (không chỉ dựa vào màu). Thẻ chưa có: hình bóng mờ + ổ khoá, vẫn giữ tên và viền độ hiếm để người chơi biết cần săn thẻ nào. Số lượng ở góc phải (x4 = có 4, trong đó 3 thẻ trùng). Chạm thẻ mở bảng chi tiết.</p></div>
<div><p class="cap">Khung avatar "Noel 2026" (quà mốc 8 thẻ)</p>${frames}<p class="annot" style="max-width:920px;margin-top:12px">Lỗ tròn chính giữa, bán kính trong 188/512 — khớp cách app đặt avatar cho khung do admin tải lên (avatar tròn 78% ở giữa, khung đè lên mép). Dung lượng PNG ≤ 256 KB, đúng quy định bảng <code>avatar_frames</code>.</p></div>
<div><p class="cap">Banner sự kiện</p>${banner}</div>
</div>`, { width: 1640, previewH: 2000 });
}

function eventBoard() {
  return page('Thẻ Noel 2026 – màn sự kiện', `<div class="boardwrap" style="width:1700px">
${panel('Màn sự kiện · 5/8 thẻ, mốc 3 chờ nhận', eventScreen({}), 'Cuộn dọc. Nút <b>?</b> trên tiêu đề cuộn xuống Luật chơi. Lưới tự xếp theo số thẻ (4–12): điện thoại 2 cột khi ≤4 thẻ, 3 cột khi nhiều hơn; tablet/desktop 4 cột; hàng cuối căn giữa.')}
${panel('Đổi thẻ trùng (bảng trượt)', exchangeSheet({}), 'Chọn đúng 3 thẻ trùng bằng nút −/+ (giữ lại ít nhất 1 thẻ mỗi loại). Kết quả lật thẻ giống màn kết quả trận.')}
${panel('Nhận quà mốc 8 (đủ bộ)', fullSetDialog({}), 'Mốc 3 và 6 dùng cùng hộp thoại, chỉ hiện Vàng/Gem/XP. "Đeo khung ngay" đổi khung ngay trên hồ sơ.')}
${panel('Chi tiết thẻ', cardDetailSheet({}))}
${panel('Gần hết sự kiện · đủ 7/8, chỉ thiếu cực hiếm, hết thời gian rơi thẻ', eventScreen({ owned: LATE, claimed: [3, 6], ended: true, height: 1500 }), 'Sau 03/01 không rơi thẻ nữa, vẫn đổi thẻ và nhận quà đến hết 06/01. Đổi thẻ tắt khi chỉ còn thiếu thẻ cực hiếm (có lý do ngay dưới nút).')}
</div>`, { width: 1700, previewH: 3200 });
}

function playBoard() {
  return page('Thẻ Noel 2026 – trang chủ, kết quả trận, điểm danh', `<div class="boardwrap" style="width:2200px">
${panel('Trang chủ · banner sự kiện', homeScreen({}), 'Banner thay chỗ bong bóng "Kỷ lục" khi có sự kiện thẻ, để nút CHƠI NGAY không bị đẩy xuống trên màn 360dp. Chạm banner mở màn sự kiện. Nút "Sự kiện" bên trái có chấm đỏ khi có mốc chờ nhận.')}
${panel('Kết quả trận · lật thẻ vừa nhận', resultScreen({ reveal: true, height: 844 }), 'Lớp phủ hiện ngay khi vào màn kết quả: thẻ bay lên, lắc nhẹ, lật (0,5 giây) kèm tia sáng. Chạm để lật ngay; tự đóng sau 4 giây. Tôn trọng cài đặt tắt hiệu ứng: hiện thẳng mặt trước.')}
${panel('Kết quả trận · sau khi đóng lớp phủ', resultScreen({}), 'Ô "Thẻ Noel" nằm dưới phần thưởng, chạm mũi tên mở màn sự kiện. Thẻ trùng: nhãn "Trùng · có 2".')}
${panel('Kết quả trận · hòa/thua không rơi thẻ', resultScreen({ row: 'none', height: 1100 }).replace('CHIẾN THẮNG!', 'THUA RỒI!').replace('class="ribbon"', 'class="ribbon b"'), 'Không có lớp phủ. Ô báo nhẹ để người chơi hiểu luật 50%.')}
${panel('Điểm danh · có sự kiện thẻ', checkInSheet({}), 'Không thêm nút mới: thêm dòng sự kiện và "+1 thẻ" trên nút điểm danh.')}
${panel('Điểm danh · lật thẻ quà', checkInSheet({ reveal: true }))}
<div class="panel-wrap"><p class="cap">Hiệu ứng lật (khung hình)</p><div style="display:flex;gap:14px;background:#0b2447c4;padding:20px;border-radius:20px">
${[['0 ms · mặt sau, lắc', 'at0'], ['250 ms · đang lật', 'at90'], ['500 ms · mặt trước', 'at180']].map(([t, cls]) => `<div style="width:130px;display:flex;flex-direction:column;gap:8px;align-items:center"><div style="width:120px">${flipCard(byId.reindeer, cls)}</div><span class="small" style="color:#fff;font-weight:700">${t}</span></div>`).join('')}
</div><p class="annot" style="width:430px;margin:12px 0 0">Thẻ cực hiếm: tia sáng vàng xoay + lấp lánh kéo dài thêm 1 giây và rung nhẹ (haptic) trên điện thoại.</p></div>
</div>`, { width: 2200, previewH: 1400 });
}

// Bản co giãn để chụp ở 360 / 430 / 768 / 1280
function responsive(name, width, body) {
  return [`preview-${name}-${width}.html`, page(`Xem trước ${name} ${width}`, body, { dc: false, bg: '#7ad8ff' })];
}
const wide = (w, inner) => `<div style="width:${w}px">${inner}</div>`;
const files = [
  ['NoelCards.dc.html', cardsBoard()],
  ['NoelEvent.dc.html', eventBoard()],
  ['NoelPlay.dc.html', playBoard()],
  ...[360, 430, 768, 1280].map((w) => responsive('event', w, eventScreen({ width: w }))),
  responsive('home', 360, homeScreen({ width: 360, height: 740 })),
  responsive('home', 1280, homeScreen({ width: 1280, height: 860, desktop: true })),
  responsive('result-reveal', 360, resultScreen({ width: 360, height: 740, reveal: true })),
  responsive('result', 360, resultScreen({ width: 360 })),
  responsive('checkin', 360, checkInSheet({ width: 360, height: 740 })),
  responsive('exchange', 360, exchangeSheet({ width: 360, height: 740 })),
  responsive('fullset', 360, fullSetDialog({ width: 360, height: 740 })),
  responsive('grid', 360, `<div style="width:360px;background:#7ad8ff;padding:16px 20px;box-sizing:border-box;display:flex;flex-direction:column;gap:16px;font-family:var(--f-body);color:var(--ink)">
${[4, 6, 12].map((n) => `<section class="card pad stack" style="gap:12px"><div class="row" style="justify-content:space-between"><h2 class="h2">Bộ ${n} thẻ</h2><span class="tag b">${ownedIn(n)}/${n}</span></div>${grid(MID, 360, n)}</section>`).join('')}</div>`),
  responsive('grid', 768, `<div style="width:768px;background:#7ad8ff;padding:16px 24px;box-sizing:border-box;display:flex;flex-direction:column;gap:16px;font-family:var(--f-body);color:var(--ink)">
${[4, 12].map((n) => `<section class="card pad stack wrapc" style="gap:12px"><div class="row" style="justify-content:space-between"><h2 class="h2">Bộ ${n} thẻ</h2><span class="tag b">${ownedIn(n)}/${n}</span></div>${grid(MID, 768, n)}</section>`).join('')}</div>`),
];
for (const [name, html] of files) fs.writeFileSync(path.join(OUT, name), html);
fs.copyFileSync(path.join(HERE, 'card-events.css'), path.join(OUT, 'card-events.css'));
console.log(files.map(([n]) => n).join('\n'));
export { FULL };
