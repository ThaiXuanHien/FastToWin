// Bảng thiết kế "Phúc lợi bang" (ADR 0004): thẻ Phúc lợi + Rương bang ở màn bang, popup mở rương, bảng phúc lợi đầy đủ,
// thẻ bang ở Tìm bang, dòng thưởng bang ở màn kết quả, ghi chú ở Vòng quay, và bản rộng cho tablet/desktop.
// node docs/design/clan-perks/src/build.mjs   → ghi ClanPerks.dc.html vào docs/design/clan-perks/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { wheelSvg } from '../../lucky-wheel/src/wheel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const AV = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_blue.png';
const AV2 = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_coral.png';
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';
const W = 360;

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 20) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 19) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;

const STYLE = `<style>body{margin:0}.cap{font:800 15px var(--f-display);color:var(--ink);margin:0 0 10px 4px;max-width:${W}px}.panel-wrap{display:flex;flex-direction:column}
.board{font-family:var(--f-body);color:var(--ink)}
.cap2{font:600 12.5px/1.45 var(--f-body);color:var(--ink);margin:0;background:#ffffffcc;border:2px solid #b9d2ee;border-radius:12px;padding:8px 10px}
.chead{display:flex;gap:14px;align-items:center;padding:14px}
.chead .sh{width:78px;height:88px;flex:none;background:linear-gradient(#b48cff,#7a4dff)}
.chead .nm{font:800 22px/1.15 var(--f-display);color:var(--ink)}.chead .ds{font:500 13px/1.4 var(--f-body);color:var(--muted);margin-top:4px}
.stats{display:flex;gap:10px}.stats>div{flex:1;background:#fff;border:3px solid var(--line);border-radius:18px;box-shadow:0 4px 0 var(--line);text-align:center;padding:8px 4px}
.stats b{display:block;font:800 19px var(--f-display);color:var(--ink)}.stats span:not(.ms){font:600 12px var(--f-body);color:var(--muted);white-space:nowrap}
.sec{padding:14px 16px;display:flex;flex-direction:column;gap:10px}
.sec .h{display:flex;align-items:center;gap:8px}.sec .h b{flex:1;min-width:0;white-space:nowrap;font:800 18px var(--f-display);color:var(--ink)}.sec .h>span:not(.ms):not(.tag){font:700 13px var(--f-body);color:var(--muted);white-space:nowrap}
.note{font:600 12.5px/1.4 var(--f-body);color:var(--muted);display:flex;gap:6px;align-items:flex-start}
.perk{display:flex;align-items:center;gap:10px;min-height:44px}
.perk .pi{width:36px;height:36px;border-radius:11px;display:grid;place-items:center;flex:none;border:2px solid var(--line)}
.perk .pt{flex:1;font:700 14px/1.3 var(--f-body);color:var(--ink)}.perk .pt small{display:block;font:600 12px var(--f-body);color:var(--muted)}
.perk.off .pi{background:#eef3fa!important;border-color:#8aa6c8;color:#8aa6c8!important}.perk.off .pt{color:#4f6f96}
.next{border-radius:16px;background:#f3eeff;border:2px dashed #a98af0;padding:10px 12px;display:flex;gap:10px;align-items:center}
.next b{font:800 14px var(--f-display);color:#3a1a8a}.next span:not(.ms){font:600 12.5px/1.4 var(--f-body);color:#4b2fa0}
.chestbox{display:flex;gap:12px;align-items:center}
.chest.sm{transform:scale(.62);transform-origin:left center;width:72px;height:56px;margin-right:-0px}
.chest.gray .lid{background:linear-gradient(#b9c6d8,#94a6bf);border-color:#5b6f8c;animation:none}.chest.gray .body{background:linear-gradient(#a8b7cb,#8497b2);border-color:#5b6f8c}.chest.gray .lock{background:#dfe7f2;border-color:#5b6f8c}
.chest.still .lid{animation:none}
.dots{display:flex;gap:6px;align-items:center}.dots i{width:30px;height:30px;border-radius:50%;border:2.5px solid var(--line);display:grid;place-items:center;font-style:normal;background:#eef3fa;color:#8aa6c8}
.dots i.on{background:var(--g2);color:#fff}
.rtile{flex:1;background:#fff;border:3px solid var(--line);border-radius:18px;box-shadow:0 4px 0 var(--line);display:flex;flex-direction:column;align-items:center;gap:2px;padding:10px 4px}
.rtile b{font:800 20px var(--f-display);color:var(--ink)}.rtile>span:last-child{font:600 12.5px var(--f-body);color:var(--muted)}
.btn .lbl{text-shadow:-1.5px -1.5px 0 #7a3d00,1.5px -1.5px 0 #7a3d00,-1.5px 1.5px 0 #7a3d00,1.5px 1.5px 0 #7a3d00,0 3px 0 #7a3d00}
.btn.g .lbl{text-shadow:-1.5px -1.5px 0 var(--gd),1.5px -1.5px 0 var(--gd),-1.5px 1.5px 0 var(--gd),1.5px 1.5px 0 var(--gd),0 3px 0 var(--gd)}
.btn.b .lbl{text-shadow:-1.5px -1.5px 0 var(--bd),1.5px -1.5px 0 var(--bd),-1.5px 1.5px 0 var(--bd),1.5px 1.5px 0 var(--bd),0 3px 0 var(--bd)}
.btn.off{background:#dfe7f2;border-color:#8aa6c8;box-shadow:0 4px 0 #8aa6c8;color:#4f6f96}.btn.off .lbl{text-shadow:none;color:#4f6f96}
.tier{display:flex;gap:12px;align-items:flex-start;padding:12px 14px;border-bottom:2px dashed var(--alt2)}
.tier:last-child{border-bottom:none}.tier .lv{width:46px;height:46px;flex:none;border-radius:14px;display:grid;place-items:center;font:800 18px var(--f-display);border:2.5px solid var(--line);background:#fff}
.tier .tx{flex:1;font:600 13px/1.5 var(--f-body);color:var(--ink)}.tier .tx b{font:800 14px var(--f-display)}
.tier.done .lv{background:linear-gradient(var(--p1),var(--p2));color:#fff}.tier.cur{background:#f3eeff;border-radius:16px;border-bottom-color:transparent}
.tier.lock .lv{background:#eef3fa;color:#8aa6c8;border-color:#8aa6c8}.tier.lock .tx{color:#4f6f96}
.crow{display:flex;gap:12px;align-items:center;padding:12px 14px}
.crow .sh{width:56px;height:64px;flex:none}.crow .t{font:800 17px var(--f-display);color:var(--ink)}.crow .s{font:600 12.5px var(--f-body);color:var(--muted)}
.cnt{flex:1;min-width:0;display:flex;align-items:center;gap:6px;padding:8px 6px 8px 8px;border-radius:16px;background:#eef5ff;border:2px solid #c9dcf3}
.cnt .n{font:800 19px/1 var(--f-display);color:var(--ink)}.cnt .l{font:600 11px var(--f-body);color:var(--muted);white-space:nowrap}
.cnt.on{background:#fff7e0;border-color:#e0a100}
.cnt .ci{width:28px;height:28px;border-radius:9px;display:grid;place-items:center;flex:none;border:2px solid var(--line);background:#c9d6e8;color:#fff}.cnt.on .ci{background:var(--y2);color:#6a3300}
.wheelbtn{height:60px;border-radius:20px;display:flex;align-items:center;justify-content:center;gap:10px;font:800 21px var(--f-display);border:3px solid;background:linear-gradient(#ffd84a,#ffb300 55%,#f59200);border-color:#7a3d00;box-shadow:0 6px 0 var(--yd);color:#fff;text-shadow:-1.5px -1.5px 0 #7a3d00,1.5px -1.5px 0 #7a3d00,-1.5px 1.5px 0 #7a3d00,1.5px 1.5px 0 #7a3d00,0 3px 0 #7a3d00}
.wheelbtn .sub{font:800 14px var(--f-display);background:#fff;border-radius:10px;padding:3px 9px;text-shadow:none;color:#7a3d00;border:2px solid #7a3d00}
.clanchip{display:flex;align-items:center;gap:10px;border-radius:16px;background:#f3eeff;border:2px solid #a98af0;padding:9px 12px}
.clanchip b{font:800 14px var(--f-display);color:#3a1a8a}.clanchip span:not(.ms){font:600 12.5px var(--f-body);color:#4b2fa0}
.gain{display:flex;align-items:center;gap:14px;flex-wrap:wrap}.gain>span{display:inline-flex;align-items:center;gap:5px;font:800 15px/1 var(--f-display);color:var(--ink)}
.gain.sm>span{font-size:14px;color:#3a1a8a}.gain.sm{gap:12px}
.chips{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px}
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

const screen = (n, cap, inner, opts = {}) => `<div class="panel-wrap" id="p${n}"><p class="cap" style="max-width:${opts.w ?? W}px">${n}. ${cap}</p><main class="scr tall" style="width:${opts.w ?? W}px;${opts.style ?? ''}">${opts.deco ?? ''}${inner}</main>${opts.note ? `<p class="cap2" style="width:${opts.w ?? W}px;box-sizing:border-box;margin-top:10px">${opts.note}</p>` : ''}</div>`;
const header = (title) => `<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">${title}</h1></header>`;
const body = (html, top = 84) => `<div style="position:relative;z-index:2;padding:${top}px 16px 28px;display:flex;flex-direction:column;gap:14px">${html}</div>`;
const scrim = `<div style="position:absolute;inset:0;background:#0b2447a6;z-index:20"></div>`;

// ---------- Khối dùng chung của màn Bang ----------
const clanHead = (level, name = 'Thần Tốc Việt') => `<section class="card chead"><span class="shield sh">${ms('bolt', 'font-size:40px;color:#fff')}</span>
<div style="flex:1;min-width:0"><span class="tag p">Cấp ${level}</span><div class="nm" style="margin-top:6px">${name}</div><div class="ds">Nhanh, chính xác và luôn đồng đội.</div></div></section>`;
const clanStats = (members) => `<div class="stats"><div><b>${members}/50</b><span>Thành viên</span></div><div><b>6.449</b><span>Điểm bang</span></div><div><b>1.742</b><span>Elo TB</span></div></div>`;
const tabs = `<div class="seg"><span class="on">Tổng quan</span><span>Chat (3)</span></div>`;
const progress = ({ cur, need, pct, mine }) => `<section class="card sec"><div class="h"><b>Tiến trình bang</b><span>${cur}/${need} KN</span></div>
<div class="bar p"><i style="width:${pct}%"></i></div>
<div class="note">${ms('sports_esports', 'font-size:18px;color:#7a4dff')}<span>Mỗi trận có thưởng của bạn góp <b style="color:var(--ink)">+10 KN</b> khi thắng, +5 khi hoà/thua. Hôm nay bạn đã góp <b style="color:var(--ink)">${mine}/100</b>.</span></div>
<div class="btn y lg full" style="height:54px;font-size:20px">${ms('volunteer_activism', 'font-size:24px')}<span class="lbl">QUYÊN GÓP</span></div></section>`;
const chest = (cls = '') => `<div class="chest sm ${cls}"><div class="lid"></div><div class="body"></div><div class="lock"></div></div>`;
const dots = (on, total) => `<div class="dots" aria-label="${on}/${total} người đã chơi">${Array.from({ length: total }, (_, i) => `<i class="${i < on ? 'on' : ''}">${ms(i < on ? 'check' : 'person', 'font-size:18px')}</i>`).join('')}</div>`;

const perkRow = (icon, bg, color, text, sub = '', off = false) => `<div class="perk${off ? ' off' : ''}"><span class="pi" style="background:${bg};color:${color}">${ms(icon, 'font-size:20px')}</span><div class="pt">${text}${sub ? `<small>${sub}</small>` : ''}</div>${off ? ms('lock', 'font-size:20px;color:#8aa6c8') : ms('check_circle', 'font-size:22px;color:#2fb344')}</div>`;
const perksCard = (level) => {
  const l = level;
  return `<section class="card sec"><div class="h"><b>Phúc lợi bang</b><a class="link" href="#p5"><u>Tất cả</u>${ms('chevron_right', 'font-size:18px')}</a></div>
${perkRow('star', '#dcebff', '#2a7de0', l >= 10 ? '+15% XP mỗi trận' : l >= 5 ? '+10% XP mỗi trận' : l >= 2 ? '+5% XP mỗi trận' : '+5% XP mỗi trận', l >= 2 ? '' : 'Mở ở cấp 2', l < 2)}
${perkRow('paid', '#fff3c4', '#a35200', l >= 10 ? '+10% Vàng khi thắng' : '+5% Vàng khi thắng', l >= 5 ? '' : 'Mở ở cấp 5', l < 5)}
${perkRow('cyclone', '#ffe3ee', '#c2185b', l >= 15 ? '3 lượt quay miễn phí mỗi ngày' : '2 lượt quay miễn phí mỗi ngày', l >= 3 ? '+1 lượt so với người chưa có bang' : 'Mở ở cấp 3', l < 3)}
${perkRow('redeem', '#f3e3d0', '#7d3d10', 'Rương bang mỗi ngày', l >= 7 ? '' : 'Mở ở cấp 7', l < 7)}
${l < 10 ? `<div class="next">${ms('lock_open', 'font-size:22px;color:#7a4dff')}<div><b>Cấp 10:</b> <span>+15% XP · +10% Vàng khi thắng · thẻ sự kiện khi hoà/thua 60%</span></div></div>` : ''}
</section>`;
};

const chestCard = (state) => {
  if (state === 'locked') return `<section class="card sec"><div class="h"><b>Rương bang</b><span class="tag" style="background:#eef3fa;color:#4f6f96;border:2px solid #b9c9de">${ms('lock', 'font-size:14px')}Cấp 7</span></div>
<div class="chestbox">${chest('gray')}<div style="flex:1"><div style="font:800 15px var(--f-display)">Bang cấp 7 mở Rương bang</div><div class="note" style="margin-top:4px">Mỗi ngày khi đủ người chơi, ai đã chơi đều được mở rương: Vàng và cơ hội nhận Gem.</div></div></div></section>`;
  if (state === 'progress') return `<section class="card sec"><div class="h"><b>Rương bang hôm nay</b><span>Còn 05:12:33</span></div>
<div class="chestbox">${chest('still')}<div style="flex:1;display:flex;flex-direction:column;gap:8px"><div style="font:800 15px var(--f-display)">1/3 người đã chơi</div>${dots(1, 3)}</div></div>
<div class="note">${ms('info', 'font-size:18px;color:#2a7de0')}<span>Cần thêm 2 thành viên chơi 1 trận có thưởng. Bạn đã chơi hôm nay nên sẽ được nhận.</span></div>
<div class="btn off lg full" style="height:52px;font-size:18px">${ms('lock', 'font-size:22px')}<span class="lbl">CẦN THÊM 2 NGƯỜI</span></div></section>`;
  if (state === 'ready') return `<section class="card sec" style="background:#fff7e0;border-color:#a35200;box-shadow:0 5px 0 #a35200"><div class="h"><b>Rương bang hôm nay</b><span style="color:#7a4d00">Còn 05:12:33</span></div>
<div class="chestbox">${chest()}<div style="flex:1;display:flex;flex-direction:column;gap:8px"><div style="font:800 15px var(--f-display);color:#5a2b00">Đủ 3/3 người · Rương đã mở!</div>${dots(3, 3)}</div></div>
<div class="btn y lg full" style="height:56px;font-size:21px">${ms('redeem', 'font-size:26px')}<span class="lbl">MỞ RƯƠNG</span></div></section>`;
  if (state === 'notplayed') return `<section class="card sec"><div class="h"><b>Rương bang hôm nay</b><span>Còn 05:12:33</span></div>
<div class="chestbox">${chest('still')}<div style="flex:1;display:flex;flex-direction:column;gap:8px"><div style="font:800 15px var(--f-display)">Đủ 3/3 người · Rương đã mở!</div>${dots(3, 3)}</div></div>
<div class="note">${ms('info', 'font-size:18px;color:#2a7de0')}<span>Bạn chưa chơi hôm nay. Chơi 1 trận có thưởng để nhận phần rương của bạn.</span></div>
<div class="btn b lg full" style="height:52px;font-size:19px">${ms('play_arrow', 'font-size:26px')}<span class="lbl">CHƠI NGAY</span></div></section>`;
  return `<section class="card sec"><div class="h"><b>Rương bang</b><span class="tag g">${ms('check', 'font-size:14px')}Đã nhận</span></div>
<div class="chestbox">${chest('gray')}<div style="flex:1"><div style="font:800 15px var(--f-display)">Bạn đã nhận</div><div class="gain" style="margin-top:6px"><span>${coin(20)}+150</span><span>${gem(19)}+1</span></div><div class="note" style="margin-top:6px">Rương mới lúc 00:00.</div></div></div></section>`;
};

const membersStub = `<section class="card sec"><div class="h"><b>Thành viên</b><span>12/50</span></div>
<div class="perk"><img src="${AV}" alt="" style="width:44px;height:44px;border-radius:50%;border:3px solid var(--line)"><div class="pt">HienTX <small>1742 Elo</small></div><span class="tag k">Bang chủ</span></div></section>`;

const clanOverview = (level, members, chestState, mine) => body(`${clanHead(level)}${clanStats(members)}${tabs}
${chestCard(chestState)}
${perksCard(level)}
${progress(level >= 7 ? { cur: '2.900', need: '4.500', pct: 64, mine } : { cur: '2.100', need: '2.500', pct: 84, mine })}
${membersStub}`, 22);

// ---------- 1–4. Màn Bang › Tổng quan ----------
const p1 = screen(1, 'Bang › Tổng quan – rương đang chờ đủ người (cấp 8)', clanOverview(8, 12, 'progress', 40), {
  note: 'Thứ tự mới: Rương bang → Phúc lợi bang → Tiến trình bang → Thành viên. Rương: 3 chấm là số người cần (max(2, 30% thành viên)); chấm xanh = người đã chơi trận có thưởng hôm nay. Nút xám nói rõ còn thiếu bao nhiêu. Đếm ngược tới 00:00 giờ VN. Tiến trình bang thêm dòng "hôm nay bạn đã góp 40/100 KN từ trận đấu".'
});
const p2 = screen(2, 'Rương đã đủ người – bạn được nhận', clanOverview(8, 12, 'ready', 100), {
  note: 'Đủ người: thẻ chuyển nền vàng, rương lắc nhẹ (tắt khi bật giảm chuyển động), nút vàng MỞ RƯƠNG. Gửi 1 thông báo đẩy cho các thành viên có thể nhận (không gửi 22:00–08:00).'
});
const p3 = screen(3, 'Rương đã mở nhưng bạn chưa chơi / đã nhận', body(`${clanHead(8)}${tabs}${chestCard('notplayed')}${chestCard('claimed')}
<p class="cap2" style="margin:0">Hai trạng thái minh hoạ trên cùng một màn: trên là người chưa chơi hôm nay (nút CHƠI NGAY mở bảng chọn trận); dưới là sau khi đã nhận.</p>`, 22), {
  note: 'Người vào bang sau 00:00 hôm nay: chấm vẫn tính họ nếu đã chơi, nhưng thẻ của họ ghi "Bạn vào bang hôm nay – rương của bạn bắt đầu từ ngày mai" thay cho nút.'
});
const p4 = screen(4, 'Bang cấp 4 – rương còn khoá', clanOverview(4, 5, 'locked', 25), {
  note: 'Chưa tới cấp 7: rương xám kèm nhãn "Cấp 7". Phúc lợi chưa mở hiện xám + ổ khoá + "Mở ở cấp N", để thành viên biết cần cày tiếp. Thẻ tím "Cấp 10" luôn hiện phúc lợi mốc kế tiếp lớn.'
});

// ---------- 5. Bảng phúc lợi đầy đủ ----------
const tierRows = [
  [2, '+5% XP mỗi trận'],
  [3, '+1 lượt quay miễn phí (2/ngày)'],
  [5, '+10% XP · +5% Vàng khi thắng'],
  [7, 'Mở <b>Rương bang</b> mỗi ngày'],
  [10, '+15% XP · +10% Vàng khi thắng · thẻ sự kiện khi hoà/thua 60%'],
  [15, '+1 lượt quay (3/ngày) · rương lớn hơn: 250 Vàng'],
  [20, '+20% XP · +15% Vàng khi thắng · thẻ sự kiện 70%'],
];
const p5 = screen(5, 'Bảng phúc lợi đầy đủ (bấm "Tất cả")', `${header('Phúc lợi bang')}${body(`
<section class="card sec"><div class="h"><b>Thần Tốc Việt · Cấp 8</b></div><div class="bar p"><i style="width:64%"></i></div><div class="note"><span>2.900/4.500 KN tới cấp 9 · bang lên cấp nhờ trận đấu và quyên góp của thành viên</span></div></section>
<section class="card" style="padding:6px">${tierRows.map(([lv, tx]) => `<div class="tier ${lv <= 8 ? 'done' : 'lock'}${lv === 7 ? ' cur' : ''}"><span class="lv">${lv}</span><div class="tx"><b>Cấp ${lv}</b><br>${tx}</div>${lv <= 8 ? ms('check_circle', 'font-size:22px;color:#2fb344') : ms('lock', 'font-size:20px;color:#8aa6c8')}</div>`).join('')}</section>
<div class="note">${ms('info', 'font-size:18px;color:#2a7de0')}<span>Phúc lợi áp cho trận có thưởng. Trận với máy chỉ nhận phần XP. Cấp bang được chốt lúc trận bắt đầu.</span></div>`)}`, {
  note: 'Mở từ "Tất cả" ở thẻ Phúc lợi. Mốc đã đạt: số cấp tím + dấu tích; mốc cao nhất đang hưởng nền tím nhạt; mốc chưa đạt xám + ổ khoá. Danh sách cuộn, có sẵn trên web/desktop (cột giữa tối đa 720dp).'
});

// ---------- 6. Tìm bang ----------
const crow = (bg, icon, name, meta, perk, btn) => `<section class="card crow"><span class="shield sh" style="background:${bg}">${ms(icon, 'font-size:30px;color:#fff')}</span>
<div style="flex:1;min-width:0"><div class="t">${name}</div><div class="s">${meta}</div><div class="chips">${perk}</div></div>${btn}</section>`;
const xin = `<div class="btn g sm" style="height:44px;font-size:16px;padding:0 12px"><span class="lbl">Xin vào</span></div>`;
const p6 = screen(6, 'Tìm bang – thẻ bang hiện phúc lợi chính', `${header('Bang hội')}${body(`
${crow('linear-gradient(#ffe066,#e0a100)', 'military_tech', 'Thần Tốc Việt', 'Cấp 8 · 12/50 · 6.449 điểm', `<span class="tag p">+10% XP</span><span class="tag y">${ms('redeem', 'font-size:15px')}Mỗi ngày</span>`, xin)}
${crow('linear-gradient(#b48cff,#7a4dff)', 'pets', 'Sói Đêm', 'Cấp 3 · 5/50 · 1.102 điểm', `<span class="tag p">+5% XP</span><span class="tag b" aria-label="2 lượt quay miễn phí mỗi ngày">${ms('cyclone', 'font-size:15px')}×2</span>`, xin)}
${crow('linear-gradient(#ff8a7a,#ff4f5a)', 'workspace_premium', 'Vương Miện 50', 'Cấp 1 · 2/50 · 120 điểm', '<span class="tag" style="background:#eef3fa;color:#4f6f96;border:2px solid #b9c9de">Bang mới</span>', xin)}`)}`, {
  note: 'Tối đa 2 nhãn phúc lợi nổi bật nhất theo cấp (XP cao nhất, rồi Rương/lượt quay); rương và lượt quay hiện bằng icon (rương = Rương bang mỗi ngày, vòng quay ×2 = 2 lượt quay miễn phí). Bang cấp 1 ghi "Bang mới". Giúp người chưa có bang thấy lý do để xin vào.'
});

// ---------- 7. Màn kết quả ----------
const avatar = (src, size) => `<span style="width:${size}px;height:${size}px;border-radius:50%;overflow:hidden;display:block;border:3px solid var(--line);background:#dbe9fb"><img src="${src}" alt="" style="width:100%;height:100%;object-fit:cover"></span>`;
const p7 = screen(7, 'Kết quả trận – dòng thưởng bang', `<div class="deco hill"></div>${body(`
<div class="ribbon" style="font-size:28px;height:54px">CHIẾN THẮNG!</div>
<section class="card" style="padding:14px 16px"><div class="row" style="justify-content:space-between"><div style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(AV, 60)}<b style="font:800 15px var(--f-display)">Bạn</b></div>
<div style="font:800 40px var(--f-display)">50 <span style="font-size:18px;color:var(--muted)">vs</span> <span style="color:#c0202e">43</span></div>
<div style="display:flex;flex-direction:column;align-items:center;gap:4px">${avatar(AV2, 60)}<b style="font:800 15px var(--f-display)">Minh Anh</b></div></div></section>
<div class="row" style="gap:10px;align-items:stretch"><div class="rtile">${coin(26)}<b>+84</b><span>Vàng</span></div><div class="rtile">${ms('star', 'font-size:28px;color:#2a7de0')}<b>+26</b><span>XP</span></div><div class="rtile">${ms('check_circle', 'font-size:28px;color:#2fb344')}<b>1/2</b><span>Nhiệm vụ</span></div></div>
<div class="clanchip">${ms('shield', 'font-size:24px;color:#7a4dff')}<div style="flex:1"><b>Thưởng bang cấp 8</b><div class="gain sm" style="margin-top:6px" aria-label="Thêm 4 Vàng, 2 XP; bang thêm 10 kinh nghiệm"><span>${coin(18)}+4</span><span>${ms('star', 'font-size:19px;color:#2a7de0')}+2</span><span>${ms('shield', 'font-size:18px;color:#7a4dff')}+10 KN</span></div></div></div>
<div class="btn y lg full"><span class="lbl">CHƠI TIẾP</span></div>`, 30)}`, {
  note: 'Đấu thường thắng 80 Vàng/24 XP: bang cấp 8 cộng +5% Vàng (4) và +10% XP (2,4 → làm tròn xuống 2), đã gộp vào ô Vàng/XP. Dòng tím tách riêng phần của bang (icon Vàng, XP, khiên = kinh nghiệm góp cho bang). Hết 100 KN/ngày: "bang +0 KN (đã góp đủ hôm nay)". Không có bang: không hiện dòng này.'
});

// ---------- 8. Vòng quay ----------
const p8 = screen(8, 'Vòng quay – lượt miễn phí thêm nhờ bang', `<div class="deco hill"></div>${header('Vòng quay may mắn')}${body(`<div style="display:grid;place-items:center">${wheelSvg({ size: 290 })}</div>
<section class="card" style="padding:14px;display:flex;flex-direction:column;gap:12px">
<div class="row" style="gap:8px"><div class="cnt on"><span class="ci">${ms('redeem', 'font-size:17px')}</span><div><div class="n">2/2</div><div class="l">Miễn phí</div></div></div><div class="cnt on"><span class="ci">${ms('smart_display', 'font-size:17px')}</span><div><div class="n">3/3</div><div class="l">Xem QC</div></div></div></div>
<div class="row" style="justify-content:center;gap:6px;font:600 13px var(--f-body);color:#4b2fa0">${ms('shield', 'font-size:18px;color:#7a4dff')}+1 lượt miễn phí nhờ bang cấp 3</div>
<div class="wheelbtn">QUAY MIỄN PHÍ <span class="sub">2 lượt</span></div></section>`, 76)}`, {
  note: 'Ô "Miễn phí" đếm theo cấp bang lúc bấm quay (1 / 2 từ cấp 3 / 3 từ cấp 15). Dòng tím chỉ hiện khi có lượt thêm nhờ bang. Rời bang thì lượt thêm mất ngay hôm đó.'
});

// ---------- 9. Popup mở rương ----------
const p9 = screen(9, 'Popup mở rương', body(`${clanHead(8)}${tabs}<div style="height:520px"></div>`, 22) + `${scrim}
<div class="dialog" style="top:150px;padding-top:86px;overflow:visible">
<div style="position:absolute;left:50%;top:-40px;transform:translateX(-50%) scale(1.15)"><div class="chest"><div class="lid" style="transform:translateY(-18px) rotate(-8deg)"></div><div class="body"></div><div class="lock" style="top:46px"></div></div></div>
<div class="h2" style="margin-bottom:6px">Rương bang!</div>
<p class="body" style="margin:0 0 14px">Cảm ơn bạn đã cùng bang chơi hôm nay.</p>
<div class="row" style="gap:10px;margin-bottom:16px"><div class="rtile">${coin(30)}<b>+150</b><span>Vàng</span></div><div class="rtile">${gem(28)}<b>+1</b><span>Gem</span></div></div>
<div class="btn y lg full" style="height:54px;font-size:20px"><span class="lbl">NHẬN</span></div></div>`, {
  note: 'Bấm MỞ RƯƠNG: nắp bật lên, Vàng/Gem bay ra (giảm chuyển động: hiện thẳng kết quả). Kết quả do server quyết định trước theo (người chơi, bang, ngày) nên mở lại vẫn ra cùng phần quà. Không có Gem: chỉ 1 ô Vàng ở giữa.'
});

// ---------- 10. Bản rộng (tablet/desktop) ----------
const p10 = screen(10, 'Bản rộng 720dp (tablet, web/desktop)', body(`${clanHead(8)}${clanStats(12)}${tabs}
<div class="row" style="gap:16px;align-items:stretch"><div style="flex:1;display:flex;flex-direction:column">${chestCard('ready')}</div><div style="flex:1;display:flex;flex-direction:column">${perksCard(8)}</div></div>
${progress({ cur: '2.900', need: '4.500', pct: 64, mine: 100 })}`, 22), {
  w: 720,
  note: 'Từ 600dp trở lên: Rương và Phúc lợi đặt cạnh nhau (2 cột bằng nhau), các thẻ khác giữ 1 cột. Cột nội dung tối đa 720dp giống các màn khác trên desktop.'
});

const board = page('Phúc lợi bang (ADR 0004)', [p1, p2, p3, p4, p5, p6, p7, p8, p9, p10].join('\n'), 5 * (W + 26) + 32);
fs.writeFileSync(path.join(OUT, 'ClanPerks.dc.html'), board);
console.log('ok');
