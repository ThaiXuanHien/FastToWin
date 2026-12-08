// Bảng thiết kế "Lượt chơi & Cửa hàng" (góp ý 07/12): 20 lượt chỉ cho xếp hạng, đấu thường miễn phí
// (20 trận đầu mỗi ngày có thưởng), gói đổi Gem lấy lượt mới, tab mua lượt Vòng quay.
// node docs/design/quota-shop/src/build.mjs   → ghi QuotaShop.dc.html vào docs/design/quota-shop/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { wheelSvg, miniWheelSvg } from '../../lucky-wheel/src/wheel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const AV = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_blue.png';
const AV2 = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_coral.png';
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';
const W = 360;

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 20) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 19) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;
const ticket = (s = 26) => `<span class="tk" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.66)}px"></span>`;

const STYLE = `<style>body{margin:0}.cap{font:800 15px var(--f-display);color:var(--ink);margin:0 0 10px 4px;max-width:${W}px}.panel-wrap{display:flex;flex-direction:column}
.board{font-family:var(--f-body);color:var(--ink)}
.cap2{font:600 12.5px/1.45 var(--f-body);color:var(--ink);margin:0;background:#ffffffcc;border:2px solid #b9d2ee;border-radius:12px;padding:8px 10px}
.tk{display:inline-block;flex:none;background:#ff4f8a;border-radius:4px;-webkit-mask:radial-gradient(circle at 0 50%,#0000 22%,#000 23%) left/51% 100% no-repeat,radial-gradient(circle at 100% 50%,#0000 22%,#000 23%) right/51% 100% no-repeat;mask:radial-gradient(circle at 0 50%,#0000 22%,#000 23%) left/51% 100% no-repeat,radial-gradient(circle at 100% 50%,#0000 22%,#000 23%) right/51% 100% no-repeat}
.tkbox{width:52px;height:52px;border-radius:16px;display:grid;place-items:center;background:#ffe3ee;border:2.5px solid #ff4f8a;flex:none}
.mode{display:flex;align-items:center;gap:12px;padding:12px 14px}
.mode .t{font:800 17px/1.2 var(--f-display);color:var(--ink)}.mode .s{font:500 12.5px/1.4 var(--f-body);color:var(--muted);margin-top:2px}
.mode .meta{display:flex;flex-wrap:wrap;gap:6px;margin-top:7px}
.mode.off{background:#eef3fa;border-color:#8aa6c8;box-shadow:0 4px 0 #8aa6c8}.mode.off .t{color:#4f6f96}
.ico.lg{width:52px;height:52px;border-radius:16px}.ico.lg .ms{font-size:30px}
.chev{color:var(--line);font-size:26px}
.quota{display:flex;align-items:center;gap:10px;padding:10px 12px;border-radius:16px;background:#fff7e0;border:2px solid #e0a100}
.quota b{font:800 15px var(--f-display);color:#5a2b00}.quota span:not(.ms){font:600 12.5px/1.35 var(--f-body);color:#7a4d00}
.pack{display:flex;align-items:center;gap:12px;padding:12px 14px}
.pack .t{font:800 19px var(--f-display);color:var(--ink)}.pack .s{font:600 12.5px var(--f-body);color:var(--muted)}
.pricebtn{display:inline-flex;align-items:center;justify-content:center;gap:6px;min-width:104px;height:46px;padding:0 14px;border-radius:14px;border:3px solid var(--gd);background:linear-gradient(var(--g1),var(--g2));box-shadow:0 4px 0 var(--gd);font:800 19px var(--f-display);color:#fff;text-shadow:0 2px 0 var(--gd)}
.seg4>span{font-size:14px}
.note{display:flex;gap:10px;align-items:flex-start;padding:12px 14px}
.note .t{font:800 15.5px/1.25 var(--f-display);color:var(--ink)}.note .s{font:500 13px/1.45 var(--f-body);color:var(--muted);margin-top:3px}
.rtile{flex:1;background:#fff;border:3px solid var(--line);border-radius:18px;box-shadow:0 4px 0 var(--line);display:flex;flex-direction:column;align-items:center;gap:2px;padding:10px 4px}
.rtile b{font:800 20px var(--f-display);color:var(--ink)}.rtile>span:last-child{font:600 12.5px var(--f-body);color:var(--muted)}
.rtile.off{background:#eef3fa;border-color:#8aa6c8;box-shadow:0 4px 0 #8aa6c8}.rtile.off b{color:#4f6f96}
.stat{display:flex;justify-content:space-around;text-align:center}.stat b{display:block;font:800 18px var(--f-display);color:var(--ink)}.stat span{font:600 12.5px var(--f-body);color:var(--muted)}
.cnt{flex:1;min-width:0;display:flex;align-items:center;gap:6px;padding:8px 6px 8px 8px;border-radius:16px;background:#eef5ff;border:2px solid #c9dcf3}
.cnt .n{font:800 19px/1 var(--f-display);color:var(--ink)}.cnt .l{font:600 11px var(--f-body);color:var(--muted);white-space:nowrap}
.cnt.on{background:#fff7e0;border-color:#e0a100}
.cnt .ci{width:28px;height:28px;border-radius:9px;display:grid;place-items:center;flex:none;border:2px solid var(--line);background:#c9d6e8;color:#fff}
.cnt.on .ci{background:var(--y2);color:#6a3300}
.wheelbtn{height:60px;border-radius:20px;display:flex;align-items:center;justify-content:center;gap:10px;font:800 21px var(--f-display);border:3px solid}
.wheelbtn.y{background:linear-gradient(#ffd84a,#ffb300 55%,#f59200);border-color:#7a3d00;box-shadow:0 6px 0 var(--yd);color:#fff;text-shadow:0 2px 0 var(--yd)}
.wheelbtn.g{background:linear-gradient(var(--g1),var(--g2));border-color:var(--gd);box-shadow:0 6px 0 var(--gd);color:#fff;text-shadow:0 2px 0 var(--gd)}
.wheelbtn .sub{font:800 14px var(--f-display);background:#fff;border-radius:10px;padding:3px 9px;text-shadow:none}.wheelbtn.y .sub{color:#7a3d00;border:2px solid #7a3d00}.wheelbtn.g .sub{color:var(--gd);border:2px solid var(--gd)}
.pricebtn{text-shadow:-1.5px -1.5px 0 var(--gd),1.5px -1.5px 0 var(--gd),-1.5px 1.5px 0 var(--gd),1.5px 1.5px 0 var(--gd),0 3px 0 var(--gd)}.wheelbtn.y{text-shadow:-1.5px -1.5px 0 #7a3d00,1.5px -1.5px 0 #7a3d00,-1.5px 1.5px 0 #7a3d00,1.5px 1.5px 0 #7a3d00,0 3px 0 #7a3d00}.wheelbtn.g{text-shadow:-1.5px -1.5px 0 var(--gd),1.5px -1.5px 0 var(--gd),-1.5px 1.5px 0 var(--gd),1.5px 1.5px 0 var(--gd),0 3px 0 var(--gd)}.btn.g .lbl{text-shadow:-1.5px -1.5px 0 var(--gd),1.5px -1.5px 0 var(--gd),-1.5px 1.5px 0 var(--gd),1.5px 1.5px 0 var(--gd),0 3px 0 var(--gd)}.btn.y .lbl{text-shadow:-1.5px -1.5px 0 #7a3d00,1.5px -1.5px 0 #7a3d00,-1.5px 1.5px 0 #7a3d00,1.5px 1.5px 0 #7a3d00,0 3px 0 #7a3d00}.btn.b .lbl{text-shadow:-1.5px -1.5px 0 var(--bd),1.5px -1.5px 0 var(--bd),-1.5px 1.5px 0 var(--bd),1.5px 1.5px 0 var(--bd),0 3px 0 var(--bd)}.bpill{display:inline-flex;align-items:center;gap:4px;white-space:nowrap;font:800 15px var(--f-display);background:#fff;color:var(--gd);border:2px solid var(--gd);border-radius:10px;padding:2px 8px;text-shadow:none}
.link{display:inline-flex;align-items:center;gap:2px;font:800 14px var(--f-display);color:#1f5fb0;text-decoration:none}.link u{text-underline-offset:3px}
</style>`;

const page = (title, body, width) => `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>${title}</title>
<link rel="stylesheet" href="./a1.css">
<script>if(location.hash==='#still')document.documentElement.classList.add('still')</script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="${FONTS}">
${STYLE}
</helmet>
<div class="board" style="width:${width}px;display:flex;gap:26px;align-items:flex-start;flex-wrap:wrap;background:#0b244714;padding:16px">
${body}
</div>
</x-dc>
</body>
</html>
`;

const screen = (n, cap, inner, opts = {}) => `<div class="panel-wrap" id="p${n}"><p class="cap">${n}. ${cap}</p><main class="scr tall" style="width:${W}px;${opts.style ?? ''}">${opts.deco ?? ''}${inner}</main>${opts.note ? `<p class="cap2" style="width:${W}px;margin-top:10px">${opts.note}</p>` : ''}</div>`;
const header = (title, right = '') => `<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">${title}</h1>${right}</header>`;
const body = (html, top = 92) => `<div style="position:relative;z-index:2;padding:${top}px 16px 28px;display:flex;flex-direction:column;gap:14px">${html}</div>`;
const balances = `<div class="row" style="justify-content:flex-end;gap:10px;margin-top:-6px"><span class="pill">${coin()}12,5K</span><span class="pill">${gem()}320</span></div>`;
const scrim = `<div style="position:absolute;inset:0;background:#0b2447a6;z-index:20"></div>`;

// Nền màn Home phía sau bảng chọn loại trận.
const homeBehind = `<div class="deco hill"></div>${header('Trang chủ')}${body(`<div class="card" style="height:120px"></div><div style="height:240px"></div><div class="btn y xl full"><span class="lbl">CHƠI NGAY</span></div>`)}`;

// ---------- 1–2. Bảng chọn loại trận ----------
const modeCard = ({ icon, ico, title, sub, meta, off = false }) => `<section class="card mode${off ? ' off' : ''}">
<span class="ico ${ico} lg">${icon}</span><div style="flex:1;min-width:0"><div class="t">${title}</div><div class="s">${sub}</div><div class="meta">${meta}</div></div>${ms('chevron_right', '')}</section>`;
const swords = ms('swords');
const trophy = ms('emoji_events');

const sheet = (inner) => `${scrim}<div class="sheet" style="padding-bottom:22px"><div class="grab"></div>${inner}</div>`;
const sheetHead = `<div class="row" style="margin-bottom:4px"><div class="h3" style="flex:1;font-size:20px">Chơi ngay · Cổ điển</div><span class="ib w" style="width:40px;height:40px">${ms('close')}</span></div>
<p class="small muted" style="margin:0 0 12px;font-weight:600">Chọn cách tính kết quả trận đấu</p>`;

const p1 = screen(1, 'Chọn loại trận – còn lượt', homeBehind + sheet(`${sheetHead}
<div class="stack" style="gap:12px">
${modeCard({ icon: swords, ico: 'b', title: 'Đấu thường', sub: 'Luyện kỹ năng, không ảnh hưởng Elo', meta: `<span class="tag g">${ms('all_inclusive', 'font-size:14px')}Miễn phí</span><span class="tag y">${coin(14)}Còn thưởng 12/20 trận</span>` })}
${modeCard({ icon: trophy, ico: 'y', title: 'Đấu xếp hạng', sub: 'Thắng hoặc thua sẽ thay đổi Elo', meta: `<span class="tag r" style="background:#ffe3ee;border-color:#ff4f8a;color:#8a1f55">${ticket(18)}1 lượt · còn 18/20</span><span class="tag b">Tích lũy 15</span>` })}
<div class="btn w lg full" style="height:52px;font-size:18px">Đóng</div></div>`), {
  note: 'Đấu thường không tốn lượt. Chỉ 20 trận đấu thường đầu tiên mỗi ngày có Vàng/XP; nhãn vàng đếm số trận có thưởng còn lại. Đấu xếp hạng tốn 1 lượt (20 lượt/ngày, reset 00:00 giờ VN); lượt tích lũy (mua bằng Gem, quà) dùng sau lượt ngày. Phòng riêng, mời bạn, giải đấu là đấu thường → miễn phí.'
});

const p2 = screen(2, 'Chọn loại trận – hết lượt xếp hạng, hết thưởng', homeBehind + sheet(`${sheetHead}
<div class="stack" style="gap:12px">
${modeCard({ icon: swords, ico: 'b', title: 'Đấu thường', sub: 'Luyện kỹ năng, không ảnh hưởng Elo', meta: `<span class="tag g">${ms('all_inclusive', 'font-size:14px')}Miễn phí</span><span class="tag" style="background:#eef3fa;color:#4f6f96;border:2px solid #b9c9de">Đã nhận đủ thưởng hôm nay</span>` })}
${modeCard({ icon: trophy, ico: 'y', title: 'Đấu xếp hạng', sub: 'Thắng hoặc thua sẽ thay đổi Elo', off: true, meta: `<span class="tag" style="background:#ffe0e0;color:#8a1a22;border:2px solid #f08a8a">${ticket(18)}Hết lượt · 0/20</span><span class="tag b">Mua thêm lượt</span>` })}
<div class="btn w lg full" style="height:52px;font-size:18px">Đóng</div></div>`), {
  note: 'Hết thưởng đấu thường: vẫn chơi được, nhãn xám "Đã nhận đủ thưởng hôm nay". Hết lượt xếp hạng: thẻ nhạt (vẫn bấm được) và mở hộp thoại ở ô 3 thay vì vào trận.'
});

// ---------- 3. Hộp thoại hết lượt xếp hạng ----------
const p3 = screen(3, 'Hộp thoại hết lượt xếp hạng', homeBehind + `${scrim}
<div class="dialog" style="top:150px;padding-top:66px;overflow:visible">
<div style="position:absolute;left:50%;top:-46px;transform:translateX(-50%);width:88px;height:88px;border-radius:26px;background:linear-gradient(#ff9fc4,#ff4f8a);border:3px solid #8a1f55;box-shadow:0 5px 0 #8a1f55;display:grid;place-items:center"><span class="tk" style="width:46px;height:30px;background:#fff"></span></div>
<div class="h2" style="margin-bottom:10px">Hết lượt đấu xếp hạng</div>
<p class="body" style="margin:0 0 12px">Bạn đã dùng hết 20 lượt xếp hạng hôm nay. Lượt mới lúc 00:00 giờ Việt Nam. <b>Đấu thường vẫn chơi miễn phí.</b></p>
<div style="font:800 16px var(--f-display);margin-bottom:14px">Lượt xếp hạng: 0/20 · Tích lũy: 0</div>
<div class="stack" style="gap:12px">
<div class="btn b lg full" style="height:54px;font-size:18px">${ms('smart_display', 'font-size:24px')}<span class="lbl" style="white-space:nowrap">XEM QC · +2 LƯỢT</span></div>
<div class="btn g lg full" style="height:54px;font-size:18px">${ms('storefront', 'font-size:24px')}<span class="lbl" style="white-space:nowrap">MUA LƯỢT</span><span class="bpill">${gem(16)}10 · 5 lượt</span></div>
<div class="btn w lg full" style="height:54px;font-size:18px">${swords}Chơi đấu thường</div>
<div class="btn w lg full" style="height:48px;font-size:16px;box-shadow:none;border-color:transparent;color:var(--muted)">Đóng</div>
</div></div>`, {
  note: 'Nút xem quảng cáo chỉ hiện trên bản có quảng cáo (iOS). "Mua lượt" mở Cửa hàng › tab Lượt. "Chơi đấu thường" vào luôn tìm trận đấu thường cùng chế độ.'
});

// ---------- 4. Kết quả đấu thường khi hết thưởng ----------
const avatar = (src, size) => `<span style="width:${size}px;height:${size}px;border-radius:50%;overflow:hidden;display:block;border:3px solid var(--line);background:#dbe9fb"><img src="${src}" alt="" style="width:100%;height:100%;object-fit:cover"></span>`;
const p4 = screen(4, 'Kết quả đấu thường – đã hết thưởng hôm nay', `<div class="deco hill"></div>${header('')}${body(`
<div class="ribbon" style="font-size:28px;height:54px">CHIẾN THẮNG!</div>
<section class="card" style="padding:14px 16px">
<div class="row" style="justify-content:space-between"><div style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(AV, 62)}<b style="font:800 15px var(--f-display)">Bạn</b></div>
<div style="font:800 40px var(--f-display)">50 <span style="font-size:18px;color:var(--muted)">vs</span> <span style="color:#c0202e">43</span></div>
<div style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(AV2, 62)}<b style="font:800 15px var(--f-display)">Minh Anh</b></div></div>
<div style="border-top:2px dashed var(--alt2);margin:12px 0 10px"></div>
<div class="stat"><div><b>1:14</b><span>Thời gian</span></div><div><b>98%</b><span>Chính xác</span></div><div><b>1,2s</b><span>Phản xạ TB</span></div></div></section>
<section class="card note" style="background:#fff7e0;border-color:#e0a100;box-shadow:0 4px 0 #b37b00">
<span class="ico y" style="width:44px;height:44px;border-radius:14px">${ms('redeem', 'font-size:26px')}</span>
<div style="flex:1"><div class="t">Đã đủ 20 trận có thưởng hôm nay</div><div class="s" style="color:#7a4d00">Trận này không cộng Vàng/XP nhưng vẫn tính nhiệm vụ và thành tích. Thưởng đấu thường làm mới lúc 00:00; đấu xếp hạng vẫn có thưởng.</div></div></section>
<div class="row" style="gap:10px;align-items:stretch"><div class="rtile off">${coin(26)}<b>+0</b><span>Vàng</span></div><div class="rtile off">${ms('star', 'font-size:28px;color:#8aa6c8')}<b>+0</b><span>XP</span></div><div class="rtile">${ms('check_circle', 'font-size:28px;color:#2fb344')}<b>1/2</b><span>Nhiệm vụ</span></div></div>
<div class="btn y lg full"><span class="lbl">CHƠI TIẾP</span></div>
<div class="row" style="gap:10px"><div class="btn b sm" style="flex:1;height:48px;font-size:17px">${ms('replay')}<span class="lbl">Đấu lại</span></div><div class="btn w sm" style="flex:1;height:48px;font-size:17px">${ms('home')}Về sảnh</div></div>`, 86)}`, {
  note: 'Trận thứ 21 trở đi trong ngày: ô Vàng/XP hiện +0 màu xám và thẻ vàng giải thích. Ở trận thứ 20 (cuối cùng có thưởng) hiện dòng nhỏ "Trận có thưởng cuối cùng hôm nay" dưới các ô thưởng.'
});

// ---------- 5–6. Cửa hàng ----------
const shopSeg = (on) => `<div class="seg seg4" role="tablist" aria-label="Cửa hàng">${['Gem', 'Vàng', 'Lượt', 'Vòng quay'].map((t, i) => `<span role="tab" aria-selected="${i === on}" class="${i === on ? 'on' : ''}">${t}</span>`).join('')}</div>`;
const pack = (icon, title, sub, price) => `<section class="card pack">${icon}<div style="flex:1;min-width:0"><div class="t">${title}</div>${sub ? `<div class="s">${sub}</div>` : ''}</div><span class="pricebtn">${gem(22)}${price}</span></section>`;

const p5 = screen(5, 'Cửa hàng – tab Lượt (gói mới)', header('Cửa hàng') + body(`${balances}${shopSeg(2)}
<section class="card" style="padding:14px 16px;display:flex;gap:12px;align-items:center"><span class="tkbox">${ticket(30)}</span><div style="flex:1"><div class="h3">Còn 18 lượt xếp hạng</div><div class="small muted" style="font-weight:600">Lượt ngày 3/20 · tích lũy 15 · hồi 20 lượt lúc 00:00</div></div></section>
<div class="quota">${ms('all_inclusive', 'font-size:22px;color:#7a4d00')}<span><b>Đấu thường miễn phí.</b> Lượt chỉ dùng cho đấu xếp hạng.</span></div>
${pack(`<span class="tkbox">${ticket(30)}</span>`, '5 lượt', '2 Gem / lượt', 10)}
${pack(`<span class="tkbox">${ticket(30)}</span>`, '15 lượt', '2 Gem / lượt', 30)}
${pack(`<span class="tkbox">${ticket(30)}</span>`, '30 lượt', '2 Gem / lượt', 60)}`), {
  note: 'Gói mới 10/30/60 Gem → 5/15/30 lượt (2 Gem = 1 lượt). Lượt mua vào "tích lũy", không hết hạn, dùng sau lượt ngày. Tab đổi tên "Lượt chơi" → "Lượt" để đủ chỗ 4 tab ở 360dp.'
});

const wheelTile = `<span style="width:52px;height:52px;border-radius:16px;display:grid;place-items:center;background:#fff3c4;border:2.5px solid #e0a100;flex:none">${miniWheelSvg(36)}</span>`;
const p6 = screen(6, 'Cửa hàng – tab Vòng quay (mới)', header('Cửa hàng') + body(`${balances}${shopSeg(3)}
<section class="card" style="padding:14px 16px;display:flex;gap:12px;align-items:center">${wheelTile}<div style="flex:1"><div class="h3">Lượt quay đã mua: 2</div><div class="small muted" style="font-weight:600">Dùng sau lượt miễn phí và lượt xem QC · không hết hạn</div></div></section>
${pack(wheelTile, '1 lượt quay', '', 5)}
${pack(wheelTile, '5 lượt quay', '', 25)}
${pack(wheelTile, '10 lượt quay', '', 50)}
<section class="card note"><span class="ico w" style="width:40px;height:40px">${ms('percent', 'font-size:24px')}</span><div style="flex:1"><div class="s" style="margin:0;color:var(--ink)">Mỗi lượt cho 1 phần thưởng ngẫu nhiên theo tỉ lệ công bố. Trúng khung/danh hiệu đã có sẽ đổi thành Gem.</div><span class="link" style="margin-top:6px"><u>Xem tỉ lệ</u>${ms('chevron_right', 'font-size:18px')}</span></div></section>
<div class="btn y lg full" style="height:56px;font-size:20px"><span class="lbl">ĐẾN VÒNG QUAY</span></div>`), {
  note: '5 Gem / lượt, không giới hạn số lượt mua. Tỉ lệ luôn hiện ngay trên tab (yêu cầu của Apple/Google khi phần thưởng ngẫu nhiên mua được bằng tiền thật qua Gem).'
});

// ---------- 7. Xác nhận mua lượt quay ----------
const p7 = screen(7, 'Xác nhận mua lượt quay', header('Cửa hàng') + body(`${balances}${shopSeg(3)}<div style="height:420px"></div>`) + `${scrim}
<div class="dialog" style="top:170px;padding-top:62px;overflow:visible">
<div style="position:absolute;left:50%;top:-46px;transform:translateX(-50%);width:88px;height:88px;border-radius:26px;background:linear-gradient(#ffe066,#ffb300);border:3px solid #7a3d00;box-shadow:0 5px 0 #7a3d00;display:grid;place-items:center">${miniWheelSvg(56)}</div>
<div class="h2" style="margin-bottom:8px">Mua 5 lượt quay?</div>
<p class="body" style="margin:0 0 10px">Mỗi lượt cho 1 phần thưởng ngẫu nhiên theo tỉ lệ công bố. Lượt mua không hết hạn.</p>
<span class="link" style="margin-bottom:14px"><u>Xem tỉ lệ</u>${ms('chevron_right', 'font-size:18px')}</span>
<div class="row" style="justify-content:center;gap:8px;font:800 16px var(--f-display);margin:12px 0 16px">${gem(20)}320 ${ms('arrow_forward', 'font-size:18px;color:var(--muted)')} ${gem(20)}295</div>
<div class="stack" style="gap:12px"><div class="btn g lg full" style="height:54px;font-size:20px"><span class="lbl">MUA</span><span class="bpill">${gem(17)}25</span></div>
<div class="btn w lg full" style="height:50px;font-size:17px">Huỷ</div></div></div>`, {
  note: 'Cùng hộp thoại xác nhận như mua lượt chơi. Không đủ Gem: nút đổi thành "NẠP GEM" mở tab Gem.'
});

// ---------- 8–9. Vòng quay với lượt mua ----------
const wheelTop = `<div style="display:grid;place-items:center;margin-top:-4px">${wheelSvg({ size: 300 })}</div>`;
const counters = (free, ad, bought) => `<div class="row" style="gap:8px">
<div class="cnt${free ? ' on' : ''}"><span class="ci">${ms('redeem', 'font-size:17px')}</span><div><div class="n">${free}/1</div><div class="l">Miễn phí</div></div></div>
<div class="cnt${ad ? ' on' : ''}"><span class="ci">${ms('smart_display', 'font-size:17px')}</span><div><div class="n">${ad}/3</div><div class="l">Xem QC</div></div></div>
<div class="cnt${bought ? ' on' : ''}"><span class="ci">${ms('shopping_bag', 'font-size:17px')}</span><div><div class="n">${bought}</div><div class="l">Đã mua</div></div></div></div>`;
const wheelPanel = (inner) => `<section class="card" style="padding:14px;display:flex;flex-direction:column;gap:12px">${inner}
<div class="row" style="gap:10px"><div class="btn w sm" style="flex:1;height:46px;font-size:16px">${ms('percent')}Tỉ lệ</div><div class="btn w sm" style="flex:1;height:46px;font-size:16px">${ms('history')}Lịch sử</div></div></section>`;

const p8 = screen(8, 'Vòng quay – dùng lượt đã mua', `<div class="deco hill"></div>${header('Vòng quay may mắn')}${body(wheelTop + wheelPanel(`${counters(0, 0, 2)}
<div class="wheelbtn y">QUAY <span class="sub">còn 2 lượt mua</span></div>
<div class="row" style="justify-content:center;gap:6px;font:600 13px var(--f-body);color:var(--muted)">${ms('schedule', 'font-size:18px;color:#2a7de0')}Lượt miễn phí mới sau <b style="color:var(--ink)">05:12:33</b></div>`), 80)}`, {
  note: 'Ô thứ 3 "Đã mua" chỉ hiện khi có lượt mua hoặc từng mua. Thứ tự dùng lượt: miễn phí → QC → đã mua. Trên web cũng mua được (web không có QC).'
});

const p9 = screen(9, 'Vòng quay – hết lượt, mua thêm', `<div class="deco hill"></div>${header('Vòng quay may mắn')}${body(wheelTop + wheelPanel(`${counters(0, 0, 0)}
<div class="wheelbtn g">${ms('shopping_bag', 'font-size:24px')}MUA LƯỢT QUAY <span class="sub" style="display:inline-flex;align-items:center;gap:4px">${gem(16)}5</span></div>
<div class="row" style="justify-content:center;gap:6px;font:600 13px var(--f-body);color:var(--muted)">${ms('schedule', 'font-size:18px;color:#2a7de0')}Lượt miễn phí mới sau <b style="color:var(--ink)">05:12:33</b></div>`), 80)}`, {
  note: 'Thay nút khoá "HẾT LƯỢT HÔM NAY" bằng nút xanh mua lượt: bấm mở hộp thoại xác nhận 1 lượt (5 Gem) với lựa chọn sang Cửa hàng để mua nhiều lượt.'
});

const board = page('Lượt chơi & Cửa hàng (góp ý 07/12)', [p1, p2, p3, p4, p5, p6, p7, p8, p9].join('\n'), 5 * (W + 26) + 32);
fs.writeFileSync(path.join(OUT, 'QuotaShop.dc.html'), board);
console.log('ok');
