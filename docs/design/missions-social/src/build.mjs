// Dựng bảng thiết kế cho #193–#198 (Thần Tài, nhiệm vụ QC, Tân thủ, mô tả nhiệm vụ, kết bạn sau trận, admin Nhiệm vụ).
// node docs/design/missions-social/src/build.mjs   → ghi *.dc.html, admin-*.html và frame-than-tai.svg vào docs/design/missions-social/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { thanTaiFrameSvg, thanTaiBadgeSvg } from './art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const AV = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_blue.png';
const AV2 = '../../../shared/src/commonMain/composeResources/drawable/avatar_player_coral.png';
const FR = (n) => `../../../artwork/avatar-frames/arcade_frame_${n}.png`;
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';
const W = 360; // màn nhỏ nhất (360dp)

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 20) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 19) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;
const xp = (s = 20) => ms('star', `font-size:${s + 2}px;color:#2a7de0`);

/** Avatar tròn có khung: frame = 'thantai' | tên PNG khung | '' */
const avatar = (size, frame = '', src = AV) => {
  const f = frame === 'thantai' ? `<span style="position:absolute;inset:0">${thanTaiFrameSvg(size)}</span>`
    : frame ? `<img src="${FR(frame)}" alt="" style="position:absolute;inset:0;width:100%;height:100%">` : '';
  const a = frame ? 0.78 : 1;
  return `<span class="avw" style="width:${size}px;height:${size}px"><img class="face" src="${src}" alt="" style="left:${(1 - a) / 2 * 100}%;top:${(1 - a) / 2 * 100}%;width:${a * 100}%;height:${a * 100}%">${f}</span>`;
};

const STYLE = `<style>body{margin:0}.cap{font:800 15px var(--f-display);color:var(--ink);margin:0 0 10px 4px;max-width:${W}px}.panel-wrap{display:flex;flex-direction:column}
.avw{position:relative;flex:none;display:inline-block}.avw img{position:absolute}.avw img.face{border-radius:50%;object-fit:cover;background:#dbe9fb}.board{font-family:var(--f-body);color:var(--ink)}
.mc{display:flex;flex-direction:column;gap:9px;padding:14px 16px}
.mc.done{border-color:var(--gd);box-shadow:0 5px 0 var(--gd)}
.mc.claimed{background:#eef5fd;border-color:#8aa6c8;box-shadow:0 4px 0 #8aa6c8}
.mt{display:flex;align-items:flex-start;gap:8px}.mt .h3{flex:1}
.md{font:500 13px/1.45 var(--f-body);color:var(--muted);margin:-3px 0 0;display:flex;gap:6px}
.md .ms{font-size:16px;color:#6a8bb5;margin-top:1px}
.pr{display:flex;align-items:center;gap:10px}.pr .bar{flex:1}.pr b{font:800 15px var(--f-display);color:var(--muted);min-width:34px;text-align:right}
.rw{display:flex;align-items:center;gap:10px;font:800 14.5px var(--f-display);color:var(--ink)}.rw>span{display:inline-flex;align-items:center;gap:4px;white-space:nowrap}.rw .btn{white-space:nowrap;flex:none}
.rw .grow{flex:1}
.seg3>span{font-size:14px}
.cap2{font:600 12.5px/1.45 var(--f-body);color:var(--ink);margin:0;background:#ffffffcc;border:2px solid #b9d2ee;border-radius:12px;padding:8px 10px}
.nb{display:flex;align-items:center;gap:12px;padding:12px 14px;border-bottom:2px dashed var(--alt2)}.nb:last-child{border-bottom:0}
.nb .grow{flex:1;min-width:0}.nb .t{font:800 15.5px/1.2 var(--f-display);color:var(--ink)}.nb .s{font:500 12.5px/1.4 var(--f-body);color:var(--muted);margin-top:2px}
.nb .r{font:800 13px var(--f-display);color:var(--ink);display:inline-flex;align-items:center;gap:4px;margin-top:4px}
.nb.claimed .t,.nb.claimed .s{opacity:.6}
.clm{display:inline-flex;align-items:center;gap:5px;height:34px;padding:0 12px;border-radius:12px;background:#4f6f96;color:#fff;font:800 13px var(--f-display);flex:none}
.toast{display:flex;gap:10px;align-items:flex-start;padding:12px 14px;border:3px solid var(--line);border-radius:16px;background:#fff;box-shadow:0 4px 0 var(--line);font:600 13.5px/1.4 var(--f-body);color:var(--ink)}
.toast .ms{font-size:22px}
.vs{display:flex;align-items:flex-start;justify-content:space-between;gap:6px}
.pcol{display:flex;flex-direction:column;align-items:center;gap:6px;width:104px}
.pcol .n{font:800 16px var(--f-display);color:var(--ink);text-align:center;line-height:1.15}
.score{font:800 44px var(--f-display);line-height:1;margin-top:18px}
.fbtn{display:inline-flex;align-items:center;justify-content:center;gap:4px;height:36px;padding:0 10px;border-radius:12px;font:800 14px var(--f-display);border:2px solid;white-space:nowrap}
.fbtn .ms{font-size:18px}
.fbtn.add{background:linear-gradient(var(--b1),var(--b2));color:#fff;border-color:var(--bd);box-shadow:0 3px 0 var(--bd);text-shadow:0 1.5px 0 var(--bd)}
.fbtn.acc{background:linear-gradient(var(--g1),var(--g2));color:#fff;border-color:var(--gd);box-shadow:0 3px 0 var(--gd);text-shadow:0 1.5px 0 var(--gd)}
.fbtn.sent{background:#eef3fa;color:var(--muted);border-color:#c3d3e6}
.fbtn.fr{background:#dff8d0;color:#1f5a10;border-color:#6cc24a}
.fbadge{position:absolute;right:-4px;bottom:-4px;width:30px;height:30px;border-radius:50%;display:grid;place-items:center;border:2.5px solid #fff;box-shadow:0 0 0 2px var(--line);color:#fff}.fbadge .ms{font-size:18px}.fbadge.add{background:var(--b2)}.fbadge.sent{background:#8aa0bd}.fbadge.acc{background:var(--g2)}.fbadge.fr{background:#2f9e44}
.fbtn.ic{width:44px;height:44px;padding:0;border-radius:14px;border-width:2.5px}.fbtn.ic .ms{font-size:26px}.fbtn.ic.add,.fbtn.ic.acc{box-shadow:0 4px 0 var(--bd)}.fbtn.ic.acc{box-shadow:0 4px 0 var(--gd)}
.stat{display:flex;justify-content:space-around;text-align:center}.stat b{display:block;font:800 18px var(--f-display);color:var(--ink)}.stat span{font:600 12.5px var(--f-body);color:var(--muted)}
.rtile{flex:1;background:#fff;border:3px solid var(--line);border-radius:18px;box-shadow:0 4px 0 var(--line);display:flex;flex-direction:column;align-items:center;gap:2px;padding:10px 4px}
.rtile b{font:800 20px var(--f-display);color:var(--ink)}.rtile>span:last-child{font:600 12.5px var(--f-body);color:var(--muted)}
.titlechip{display:inline-flex;align-items:center;gap:5px;padding:2px 12px;border-radius:12px;font:800 14px var(--f-display);color:#7a1a00;background:linear-gradient(#fff3a6,#ffc928);border:2px solid #b36b00;box-shadow:0 2px 0 #b36b00}
.rays{position:absolute;left:50%;top:50%;width:520px;height:520px;margin:-260px 0 0 -260px;border-radius:50%;background:repeating-conic-gradient(#fff5b060 0 10deg,transparent 10deg 20deg);-webkit-mask:radial-gradient(circle,#000 10%,transparent 62%);animation:spin 30s linear infinite;pointer-events:none}
.secth{display:flex;align-items:center;gap:8px;padding:12px 16px 6px}.secth .h3{flex:1}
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
<div class="board" style="width:${width}px;display:flex;gap:26px;align-items:flex-start;background:#0b244714;padding:16px">
${body}
</div>
</x-dc>
</body>
</html>
`;

const screen = (n, cap, inner, opts = {}) => `<div class="panel-wrap" id="p${n}"><p class="cap">${n}. ${cap}</p><main class="scr tall" style="width:${W}px;${opts.style ?? ''}">${opts.deco ?? ''}${inner}</main>${opts.note ? `<p class="cap2" style="width:${W}px;margin-top:10px">${opts.note}</p>` : ''}</div>`;
const header = (title, right = '') => `<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">${title}</h1>${right}</header>`;
const body = (html, top = 92) => `<div style="position:relative;z-index:2;padding:${top}px 16px 28px;display:flex;flex-direction:column;gap:14px">${html}</div>`;

// ---------- Nhiệm vụ ----------
const seg = (on) => `<div class="seg seg3" role="tablist" aria-label="Loại nhiệm vụ">${[['Ngày', '2/5'], ['Tuần', '1/4'], ['Tân thủ', '3/7']].map(([t, c], i) =>
  `<span role="tab" aria-selected="${i === on}" class="${i === on ? 'on' : ''}">${t} · ${c}</span>`).join('')}</div>`;
const diff = { de: '<span class="tag b">Dễ</span>', vua: '<span class="tag y">Vừa</span>', kho: '<span class="tag r">Khó</span>', elite: '<span class="tag p">Tinh anh</span>', daily: `<span class="tag p">${ms('push_pin', 'font-size:13px')}Mỗi ngày</span>` };
const reward = (items) => items.map(([k, v]) => `<span>${k === 'c' ? coin() : k === 'g' ? gem() : xp()}+${v}${k === 'x' ? ' XP' : ''}</span>`).join('');
const mission = ({ title, tag = '', desc, cur, max, rw, state = 'go', bar = 'y', action, extra = '' }) => {
  const pct = Math.min(100, Math.round(cur / max * 100));
  const btn = state === 'done' ? '<button class="btn sm g"><span class="lbl">NHẬN THƯỞNG</span></button>'
    : state === 'claimed' ? `<span class="clm">${ms('check', 'font-size:18px')}Đã nhận</span>`
      : action ?? '';
  return `<section class="card mc ${state === 'done' ? 'done' : state === 'claimed' ? 'claimed' : ''}">
<div class="mt"><div class="h3">${title}</div>${state === 'done' ? '<span class="tag g">Xong</span>' : tag}</div>
<p class="md">${ms('info', '')}<span>${desc}</span></p>${extra}
${state === 'claimed' ? '' : `<div class="pr"><div class="bar ${state === 'done' ? 'g' : bar}"><i style="width:${pct}%"></i></div><b>${cur}/${max}</b></div>`}
<div class="rw">${reward(rw)}<span class="grow"></span>${btn}</div></section>`;
};
const refresh = (t) => `<span class="pill" style="padding:6px 12px 6px 8px">${ms('schedule', 'font-size:20px;color:#2a7de0')}${t}</span>`;

const missionsBoard = () => page('Nhiệm vụ: QC hằng ngày, Tân thủ, mô tả (#194 #195 #196)', [
  screen(1, 'Hằng ngày – thêm "Xem 1 quảng cáo" cố định', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([
    seg(0),
    mission({ title: 'Xem 1 quảng cáo', tag: diff.daily, desc: 'Xem hết 1 quảng cáo có thưởng bất kỳ: nhận thêm lượt chơi hoặc quay Vòng quay.', cur: 0, max: 1, rw: [['c', 50], ['x', 10]], bar: 'p',
      action: `<button class="btn sm b">${ms('smart_display', 'font-size:20px')}<span class="lbl">Đi xem</span></button>` }),
    mission({ title: 'Thắng 3 trận', desc: 'Thắng trận online, Đấu thường hoặc Đấu hạng. Không tính trận với máy.', cur: 3, max: 3, rw: [['c', 300], ['x', 40]], state: 'done' }),
    mission({ title: 'Thắng hoàn hảo 1 trận', tag: diff.vua, desc: 'Thắng trận online mà không chọn sai số nào.', cur: 0, max: 1, rw: [['c', 200], ['x', 30]] }),
    mission({ title: 'Chơi 5 trận', tag: diff.de, desc: 'Hoàn thành trận online, thắng hay thua đều được tính.', cur: 3, max: 5, rw: [['c', 150]] }),
    mission({ title: 'Đạt độ chính xác 90% trong 1 trận', tag: diff.kho, desc: 'Một trận được tính khi tỉ lệ chọn đúng của bạn từ 90% trở lên.', cur: 0, max: 1, rw: [['g', 5], ['x', 60]] }),
  ].join('')), { note: '"Xem 1 quảng cáo" luôn ở đầu danh sách, nhãn tím "Mỗi ngày" (ghim). "Đi xem" mở bảng chọn: Nhận lượt chơi / Vòng quay. Xem QC ở bất kỳ đâu cũng tính. Bản web không có quảng cáo nên ẩn nhiệm vụ này, tab Ngày còn 4 nhiệm vụ. Mỗi thẻ có dòng mô tả ⓘ luôn hiện (#196).' }),
  screen(2, 'Hằng ngày – đã xem QC, nhận thưởng', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([
    seg(0),
    mission({ title: 'Xem 1 quảng cáo', tag: diff.daily, desc: 'Xem hết 1 quảng cáo có thưởng bất kỳ: nhận thêm lượt chơi hoặc quay Vòng quay.', cur: 1, max: 1, rw: [['c', 50], ['x', 10]], state: 'done' }),
    mission({ title: 'Thắng 3 trận', desc: 'Thắng trận online, Đấu thường hoặc Đấu hạng. Không tính trận với máy.', cur: 3, max: 3, rw: [['c', 300], ['x', 40]], state: 'claimed' }),
    mission({ title: 'Thắng hoàn hảo 1 trận', tag: diff.vua, desc: 'Thắng trận online mà không chọn sai số nào.', cur: 0, max: 1, rw: [['c', 200], ['x', 30]] }),
  ].join('')), { note: 'Thẻ đã nhận: nền nhạt, ẩn thanh tiến độ, nút "Đã nhận" — giống hiện tại.' }),
  screen(3, 'Hằng tuần – mô tả rõ điều kiện', header('Nhiệm vụ', refresh('Còn 3 ngày')) + body([
    seg(1),
    mission({ title: 'Đạt chuỗi thắng 3', tag: diff.kho, desc: 'Thắng liên tiếp 3 trận online, tính chung Đấu thường và Đấu hạng. Thua 1 trận thì đếm lại từ đầu.', cur: 2, max: 3, rw: [['c', 500], ['x', 80]] }),
    mission({ title: 'Chọn đúng 500 số', tag: diff.vua, desc: 'Cộng dồn số lần bạn chọn đúng qua mọi trận online trong tuần.', cur: 312, max: 500, rw: [['c', 400], ['x', 60]] }),
    mission({ title: 'Thắng 3 trận Đấu hạng', tag: diff.kho, desc: 'Chỉ tính trận Đấu hạng online.', cur: 1, max: 3, rw: [['g', 3], ['x', 80]] }),
    mission({ title: 'Thắng hoàn hảo 3 trận', tag: diff.elite, desc: 'Thắng trận online mà không chọn sai số nào. Cần 3 trận như vậy trong tuần.', cur: 0, max: 3, rw: [['g', 5], ['x', 120]] }),
  ].join('')), { note: 'Mô tả tự sinh theo loại nhiệm vụ + điều kiện (loại trận, % chính xác, mốc chuỗi). Admin có thể ghi đè câu mô tả cho từng nhiệm vụ.' }),
  screen(4, 'Tân thủ – nhiệm vụ 1 lần', header('Nhiệm vụ') + body([
    seg(2),
    `<section class="card pad" style="display:flex;flex-direction:column;gap:10px"><div class="row" style="gap:12px"><span class="ico y" aria-hidden="true">${ms('rocket_launch')}</span><div style="flex:1"><div class="h3">Làm quen Fast To Win</div><div class="small muted" style="font-weight:600">Mỗi nhiệm vụ nhận thưởng 1 lần, không giới hạn thời gian</div></div></div>
<div class="pr"><div class="bar g"><i style="width:43%"></i></div><b>3/7</b></div></section>`,
    `<section class="card" style="padding:4px 0">${[
      ['person_add', 'g', 'Kết bạn đầu tiên', 'Gửi hoặc chấp nhận 1 lời mời kết bạn', [['c', 100], ['x', 20]], 'done'],
      ['group_add', 'b', 'Mời 1 bạn chơi', 'Bạn mới nhập mã mời của bạn (Bạn bè › Mời bạn)', [['g', 2], ['c', 100]], 'go', 'Mời'],
      ['swords', 'p', 'Thách đấu bạn bè', 'Chơi xong 1 trận thách đấu với bạn bè', [['c', 100], ['x', 20]], 'go', 'Đi tới'],
      ['cyclone', 'r', 'Quay Vòng quay lần đầu', 'Dùng lượt quay miễn phí trên Trang chủ', [['c', 100], ['x', 20]], 'go', 'Quay'],
      ['volunteer_activism', 'y', 'Quyên góp bang lần đầu', 'Quyên góp Vàng hoặc Gem cho bang của bạn', [['c', 100], ['x', 20]], 'go', 'Đi tới'],
      ['account_circle', 'b', 'Đổi ảnh đại diện', 'Chọn hoặc tải ảnh đại diện khác ảnh mặc định', [['c', 100], ['x', 20]], 'claimed'],
      ['military_tech', 'y', 'Đấu hạng lần đầu', 'Chơi xong 1 trận Đấu hạng', [['c', 100], ['x', 20]], 'claimed'],
    ].map(([ic, tone, t, s, rw, st, go]) => `<div class="nb ${st === 'claimed' ? 'claimed' : ''}"><span class="ico ${tone}" aria-hidden="true" style="${st === 'claimed' ? 'filter:grayscale(.6);opacity:.7' : ''}">${ms(ic)}</span><div class="grow"><div class="t">${t}</div><div class="s">${s}</div><div class="r">${reward(rw).replace(/<span>/g, '<span style="display:inline-flex;align-items:center;gap:3px;margin-right:8px">')}</div></div>${
      st === 'done' ? '<button class="btn sm g" style="padding:0 10px"><span class="lbl">Nhận</span></button>' : st === 'claimed' ? `<span class="clm" style="padding:0 8px" aria-label="Đã nhận">${ms('check', 'font-size:18px')}</span>` : `<button class="btn sm w" style="padding:0 10px">${go}</button>`}</div>`).join('')}</section>`,
  ].join('')), { note: 'Tab thứ 3 trên màn Nhiệm vụ. Sắp xếp: có thể nhận → đang làm → đã nhận. Nhận hết 7 nhiệm vụ thì tab đổi thành dấu ✓ và chuyển xuống cuối; không có đồng hồ làm mới. Không có nhiệm vụ đánh giá app (Google/Apple cấm tặng thưởng). Thưởng đề xuất, admin chỉnh được.' }),
  screen(5, 'Nhiệm vụ bang – mô tả cách tính', header('Nhiệm vụ bang') + body([
    `<div class="pill" style="align-self:flex-start;padding:6px 12px 6px 8px;margin-top:-4px">${ms('schedule', 'font-size:20px;color:#2a7de0')}Còn 3 ngày · làm mới thứ Hai</div>`,
    mission({ title: 'Cả bang thắng 50 trận', tag: diff.vua, desc: 'Tiến độ cộng dồn của mọi thành viên. Xong thì mỗi thành viên tự nhận thưởng 1 lần.', cur: 34, max: 50, rw: [['c', 300], ['x', 50]],
      extra: `<div class="small" style="font-weight:700;color:var(--ink);margin-top:-2px">${ms('person', 'font-size:16px;vertical-align:-3px;color:#2a7de0')} Bạn đã góp 6 trận</div>` }),
    mission({ title: '5 thành viên đạt chuỗi 3 trận thắng', tag: diff.kho, desc: 'Mỗi người tự thắng liên tiếp 3 trận (Đấu thường + Đấu hạng). Không cộng chuỗi của nhiều người.', cur: 3, max: 5, rw: [['g', 2], ['x', 80]],
      extra: `<div class="small" style="font-weight:700;color:var(--gd);margin-top:-2px">${ms('check_circle', 'font-size:16px;vertical-align:-3px')} Bạn đã đạt mốc</div>` }),
    mission({ title: 'Quyên góp 20.000 Vàng', tag: diff.vua, desc: 'Cộng dồn Vàng mọi thành viên quyên góp cho bang (Bang › Quyên góp).', cur: 12400, max: 20000, rw: [['x', 100]],
      extra: '<div class="small muted" style="font-weight:700;margin-top:-2px">+40 điểm cống hiến cho bang</div>' }),
  ].join('')).replace('<b>12400/20000</b>', '<b>12,4k/20k</b>'), { note: 'Thẻ nhiệm vụ bang có thêm dòng phần đóng góp của bạn. Cùng kiểu dòng mô tả ⓘ với nhiệm vụ cá nhân.' }),
].join('\n'), 5 * (W + 26) + 6);

// ---------- Thần Tài ----------
const thanTaiBoard = () => page('Danh hiệu + khung "Thần Tài" (#193)', [
  `<div class="panel-wrap" id="p1"><p class="cap">1. Khung "Thần Tài" (PNG 512×512) và cỡ nhỏ</p><div class="card" style="width:${W + 40}px;padding:20px;display:flex;flex-direction:column;align-items:center;gap:18px;background:linear-gradient(var(--sky2),var(--sky3))">
${avatar(300, 'thantai')}
<div class="row" style="gap:22px;align-items:flex-end">${avatar(96, 'thantai')}${avatar(64, 'thantai')}${avatar(44, 'thantai')}${thanTaiBadgeSvg(56)}</div>
</div><p class="cap2" style="width:${W + 40}px;margin-top:10px">Cùng phong cách khung Noel 2026 / May Mắn: viền navy dày, vòng đỏ son viền vàng, chuỗi đồng xu lỗ vuông, khuôn mặt ông Thần Tài toả sáng trên đỉnh, chồng thỏi vàng hai góc dưới, ruy băng "THẦN TÀI". Lỗ giữa giống khung Noel. Mặt ông Thần Tài: mũ đỏ cánh chuồn, mắt cười, râu đen; hai bao lì xì hai bên đỉnh. Ô vuông đỏ là biểu tượng thành tựu.</p></div>`,
  screen(2, 'Thành tựu – đang tích luỹ', header('Thành tựu', '<span class="pill" style="padding:6px 12px">12/20</span>') + body([
    `<section class="card mc" style="border-color:#b36b00;box-shadow:0 5px 0 #b36b00">
<div class="row" style="gap:12px;align-items:flex-start">${thanTaiBadgeSvg(56)}<div style="flex:1;min-width:0"><div class="mt"><div class="h3">Thần Tài</div><span class="tag r">Mới</span></div>
<p class="md" style="margin-top:3px">${ms('info')}<span>Kiếm tổng cộng 100.000 Vàng trong game (trận đấu, nhiệm vụ, quà…). Không tính Vàng mua hay đổi.</span></p></div></div>
<div class="pr"><div class="bar"><i style="width:64%"></i></div><b style="min-width:auto">64.200/100k</b></div>
<div class="rw" style="flex-wrap:wrap;gap:8px"><span class="titlechip" style="font-size:13px">${ms('workspace_premium', 'font-size:16px')}Danh hiệu</span><span class="tag y" style="padding:2px 10px">${ms('account_circle', 'font-size:15px')}Khung Thần Tài</span><span>${coin()}+1.000</span><span>${gem()}+3</span></div></section>`,
    `<section class="card mc"><div class="row" style="gap:12px"><span class="ico b" style="width:56px;height:56px;border-radius:17px">${ms('emoji_events', 'font-size:30px')}</span><div style="flex:1"><div class="h3">Cao Thủ</div><p class="md" style="margin-top:3px"><span>Thắng 10 trận online.</span></p></div></div><div class="pr"><div class="bar"><i style="width:70%"></i></div><b>7/10</b></div></section>`,
    `<section class="card mc claimed"><div class="row" style="gap:12px"><span class="ico g" style="width:56px;height:56px;border-radius:17px">${ms('bolt', 'font-size:30px')}</span><div style="flex:1"><div class="h3">Khai Chiến</div><p class="md" style="margin-top:3px"><span>Thắng trận online đầu tiên.</span></p></div><span class="clm">${ms('check', 'font-size:18px')}Đã nhận</span></div></section>`,
  ].join('')), { note: 'Thành tựu Tinh anh (ELITE): 1.000 Vàng + 3 Gem + 200 XP + danh hiệu + khung. Tiến độ lấy từ Vàng kiếm được trọn đời (đã có trên server). Người chơi cũ đã vượt mốc thấy ngay "Nhận thưởng" sau khi cập nhật.' }),
  screen(3, 'Mở khoá – hộp thoại nhận thưởng', `<div class="deco hill"></div>` + header('Thành tựu') + `<div style="position:absolute;inset:0;background:#0b2447a6;z-index:20"></div>
<div class="dialog" style="top:176px;padding-top:118px;overflow:visible"><div style="position:absolute;left:50%;top:-86px;transform:translateX(-50%);width:200px;height:200px;display:grid;place-items:center"><div class="rays"></div>${avatar(196, 'thantai')}</div>
<div class="ribbon" style="font-size:26px;height:50px;margin:0 -8px 14px;background:linear-gradient(#ffe066,#ffb300);border-color:#7a3d00;box-shadow:0 5px 0 #7a3d00;text-shadow:0 2px 0 #7a3d00">MỞ KHOÁ THẦN TÀI!</div>
<p class="body" style="margin:0 0 12px;font-weight:600">Bạn đã kiếm được <b>100.000 Vàng</b>. Nhận danh hiệu và khung avatar mới:</p>
<div class="row" style="justify-content:center;gap:10px;margin-bottom:12px"><span class="titlechip">${ms('workspace_premium', 'font-size:17px')}Thần Tài</span><span class="tag y" style="padding:3px 12px;font-size:13px">${ms('account_circle', 'font-size:16px')}Khung</span></div>
<div class="row" style="justify-content:center;gap:16px;margin-bottom:18px;font:800 17px var(--f-display)"><span class="row" style="gap:5px">${coin(22)}+1.000</span><span class="row" style="gap:5px">${gem(21)}+3</span><span class="row" style="gap:5px">${xp(20)}+200 XP</span></div>
<button class="btn y full shine"><span class="lbl">ĐEO NGAY</span></button>
<button class="btn w full" style="margin-top:12px;height:46px;font-size:16px">Để sau</button></div>`, { style: 'min-height:780px', note: '"Đeo ngay" gắn cả khung và danh hiệu Thần Tài. Có pháo giấy vàng + tiếng jackpot giống hộp thoại May Mắn; tắt theo Giảm chuyển động.' }),
  screen(4, 'Hồ sơ và BXH khi đeo', `<div class="deco hill"></div>` + header('Tôi') + body([
    `<section class="card pad" style="display:flex;flex-direction:column;align-items:center;gap:8px">${avatar(120, 'thantai')}<div class="h2">Hiền Thái</div><span class="titlechip">${ms('workspace_premium', 'font-size:17px')}Thần Tài</span><div class="small muted" style="font-weight:600">Cấp 24 · Bạch kim</div></section>`,
    `<section class="card" style="padding:4px 0"><div class="secth"><span class="h3">Bảng xếp hạng Vàng</span></div>${[
      ['1', 'Hiền Thái', 'thantai', 'Thần Tài', '128.400'], ['2', 'Minh Anh', 'lightning', 'Cao Thủ', '96.250'], ['3', 'Tuấn Kiệt', '', 'Khai Chiến', '81.900']].map(([r, n, fr, t, g], i) =>
      `<div class="nb"><b class="d" style="width:18px;font-size:18px">${r}</b>${avatar(48, fr, i === 1 ? AV2 : AV)}<div class="grow"><div class="t">${n}</div><div class="s" style="font-weight:700;color:${fr === 'thantai' ? '#b35a00' : 'var(--muted)'}">${t}</div></div><span class="row" style="gap:4px;font:800 15px var(--f-display)">${coin(18)}${g}</span></div>`).join('')}</section>`,
  ].join('')), { note: 'Danh hiệu Thần Tài dùng chip vàng-đỏ riêng (các danh hiệu khác giữ kiểu chữ thường) để nổi bật.' }),
].join('\n'), (W + 40 + 26) + 3 * (W + 26) + 6);

// ---------- Kết bạn sau trận ----------
const FB = {
  add: ['add', 'person_add', 'Kết bạn', 'Kết bạn với Minh Anh'],
  sent: ['sent', 'schedule_send', 'Đã gửi', 'Đã gửi lời mời kết bạn'],
  acc: ['acc', 'how_to_reg', 'Chấp nhận', 'Chấp nhận lời mời kết bạn của Minh Anh'],
  fr: ['fr', 'group', 'Bạn bè', 'Đã là bạn bè – mở hồ sơ'],
};
/** Nút kết bạn: có chữ (Lịch sử, Bạn bè) hoặc chỉ icon (màn kết quả). */
const fbtn = (state, iconOnly = false) => {
  const [cls, icon, label, aria] = FB[state];
  return iconOnly ? `<span class="fbadge ${cls}" role="button" aria-label="${aria}" title="${label}">${ms(icon)}</span>` : `<span class="fbtn ${cls}">${ms(icon)}${label}</span>`;
};
const resultScreen = (state) => {
  const btn = fbtn(state, true);
  return `<div class="deco burst" style="top:150px"></div><div class="deco hill" style="height:300px"></div><div class="deco hill2" style="height:220px"></div>
${`<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a></header>`}
<div style="position:relative;z-index:2;padding:22px 16px 24px;display:flex;flex-direction:column;gap:14px">
<div style="display:flex;flex-direction:column;align-items:center;gap:2px;margin-top:-6px"><div style="display:flex;align-items:flex-end;gap:2px">${ms('star', 'font-size:40px').replace('class="ms"', 'class="ms star"')}${ms('star', 'font-size:54px').replace('class="ms"', 'class="ms star"')}${ms('star', 'font-size:40px').replace('class="ms"', 'class="ms star"')}</div></div>
<div class="ribbon" style="font-size:28px;height:54px">CHIẾN THẮNG!</div>
<section class="card" style="padding:14px 12px 14px"><div class="vs">
<div class="pcol">${avatar(72, 'lightning')}<span class="n">Bạn</span></div>
<span class="score" style="color:var(--ink)">50</span><span class="d" style="margin-top:30px;color:var(--muted);font-size:20px">vs</span><span class="score" style="color:#b3202b">43</span>
<div class="pcol"><span style="position:relative;display:inline-block">${avatar(72, '', AV2)}${btn}</span><span class="n">Minh Anh</span></div></div>
<div style="border-top:2px dashed var(--alt2);margin:12px 0 10px"></div>
<div class="stat"><div><b>1:14</b><span>Thời gian</span></div><div><b>98%</b><span>Chính xác</span></div><div><b>1,2s</b><span>Phản xạ TB</span></div></div></section>
<div class="row" style="gap:10px"><div class="rtile">${coin(28)}<b>+100</b><span>Vàng</span></div><div class="rtile">${xp(28)}<b>+30</b><span>XP</span></div><div class="rtile">${ms('task_alt', 'font-size:30px;color:#3cc226')}<b>1/2</b><span>Nhiệm vụ</span></div></div>
<button class="btn y full lg"><span class="lbl">CHƠI TIẾP</span></button>
<div class="row" style="gap:12px"><button class="btn b" style="flex:1">${ms('replay')}<span class="lbl">Đấu lại</span></button><button class="btn w" style="flex:1">${ms('home')}Về sảnh</button></div>
<div class="row" style="gap:12px"><button class="btn w sm" style="flex:1">${ms('share', 'color:#2a7de0')}Chia sẻ</button><button class="btn w sm" style="flex:1">${ms('flag', 'color:#c97a00')}Báo cáo / chặn</button></div>
</div>`;
};
const friendsBoard = () => page('Kết bạn sau trận, lịch sử đấu, đối thủ gần đây (#197)', [
  screen(1, 'Màn kết quả – nút "Kết bạn" trên thẻ đối thủ', resultScreen('add'), { note: 'Icon tròn nhỏ ở mép dưới-phải avatar đối thủ (không dạng nút, vùng chạm 44dp), đổi icon + màu theo trạng thái; trình đọc màn hình đọc "Kết bạn với Minh Anh". Nhấn giữ hiện chú thích. Không hiện khi đấu với máy, đối thủ chưa đăng ký hoặc đã chặn. Bảng "Báo cáo / chặn" giữ Báo cáo + Chặn, bỏ mục Kết bạn.' }),
  `<div class="panel-wrap" id="p2"><p class="cap">2. Trạng thái (icon ở mép avatar trên màn kết quả) và thông báo</p><div class="card pad" style="width:${W}px;display:flex;flex-direction:column;gap:14px">
${[['add', 'Chưa là bạn', 'Bấm → gửi lời mời, nút đổi ngay sang "Đã gửi"'], ['sent', 'Đã gửi lời mời', 'Không bấm được; về sau đối thủ chấp nhận thì thành "Bạn bè"'], ['acc', 'Đối thủ đã mời bạn', 'Bấm → thành bạn bè luôn'], ['fr', 'Đã là bạn bè', 'Bấm mở hồ sơ bạn']].map(([k, t, s]) =>
  `<div class="row" style="gap:12px;align-items:flex-start"><span style="width:52px;flex:none;display:flex;justify-content:center"><span style="position:relative;display:inline-block">${avatar(44, '', AV2)}${fbtn(k, true)}</span></span><div style="flex:1"><div class="h3" style="font-size:15px">${t}</div><div class="small muted" style="font-weight:600">${s}</div><div class="small" style="font-weight:700;margin-top:6px;display:flex;align-items:center;gap:8px">Nơi khác: ${fbtn(k)}</div></div></div>`).join('')}
<div style="border-top:2px dashed var(--alt2)"></div>
<div class="toast">${ms('celebration', 'color:#3cc226')}<span><b>Minh Anh cũng đã mời bạn</b> — hai bạn đã thành bạn bè!</span></div>
<div class="toast">${ms('check_circle', 'color:#2a7de0')}<span>Đã gửi lời mời kết bạn tới Minh Anh.</span></div>
<div class="toast" style="border-color:#d0303a;box-shadow:0 4px 0 #8a1a22">${ms('block', 'color:#d0303a')}<span>Hôm nay bạn đã gửi đủ 30 lời mời kết bạn. Thử lại sau 00:00.</span></div>
</div><p class="cap2" style="width:${W}px;margin-top:10px">Hai bên cùng gửi lời mời (kể cả cùng lúc) thì tự thành bạn bè. Giới hạn 30 lời mời mỗi ngày (giờ VN), server cấu hình được. Thông báo dạng snackbar ở cuối màn.</p></div>`,
  screen(3, 'Lịch sử thi đấu → chi tiết trận', header('Lịch sử thi đấu') + body([
    `<div class="chips"><span class="chip on">Tất cả</span><span class="chip">Thắng</span><span class="chip">Thua</span></div>`,
    `<section class="card" style="padding:4px 0">${[['g', 'Thắng', 'vs Minh Anh', 'Cổ điển · Thường · 5 phút trước', '—', true], ['g', 'Thắng', 'vs Lan', 'Tăng tốc · Xếp hạng · 1 giờ trước', '+15'], ['r', 'Thua', 'vs TocDoAnh', 'Cổ điển · Xếp hạng · hôm qua', '−9']].map(([t, o, n, s, e, sel]) =>
      `<div class="nb" style="${sel ? 'background:#fff8dc' : ''}"><span class="tag ${t}" style="width:56px;justify-content:center">${o}</span><div class="grow"><div class="t">${n}</div><div class="s">${s}</div></div><b class="d" style="color:${e.startsWith('+') ? '#1f6b14' : e.startsWith('−') ? '#b3202b' : 'var(--muted)'}">${e}</b></div>`).join('')}</section>`,
  ].join('')) + `<div style="position:absolute;inset:0;background:#0b2447a6;z-index:20"></div>
<div class="sheet" style="padding-bottom:20px"><div class="grab"></div><div class="row" style="justify-content:space-between"><span class="h2">Chi tiết trận</span><span class="tag g">Thắng</span></div>
<div class="small muted" style="font-weight:600;margin:2px 0 12px">Cổ điển · Đấu thường · 5 phút trước</div>
<div class="vs" style="align-items:center"><div class="pcol" style="width:auto">${avatar(56, 'lightning')}<span class="n" style="font-size:14px">Bạn</span></div><span class="d" style="font-size:34px">50 <span style="color:var(--muted);font-size:20px">–</span> <span style="color:#b3202b">43</span></span>
<div class="pcol" style="width:auto">${avatar(56, '', AV2)}<span class="n" style="font-size:14px">Minh Anh</span></div></div>
<div class="row" style="margin-top:12px;gap:10px;padding:10px 12px;border:2px solid #b9d2ee;border-radius:14px;background:#f4f9ff"><div style="flex:1"><div class="h3" style="font-size:15px">Minh Anh</div><div class="small muted" style="font-weight:600">Cấp 18 · Vàng II</div></div><span class="fbtn add">${ms('person_add')}Kết bạn</span></div>
<div class="stat" style="margin-top:14px"><div><b>98%</b><span>Chính xác</span></div><div><b>1,2s</b><span>Phản xạ TB</span></div><div><b>+100</b><span>Vàng</span></div></div>
<button class="btn w full" style="margin-top:16px;height:46px;font-size:16px">Đóng</button></div>`, { style: 'height:780px;min-height:0;padding:0', note: 'Bấm một trận trong Lịch sử thi đấu mở bảng Chi tiết trận (đã có). Thêm dòng đối thủ có nút Kết bạn cùng 4 trạng thái như ô 2. Trận với máy không có dòng này.' }),
  screen(4, 'Bạn bè – mục "Đối thủ gần đây"', header('Bạn bè', '<span class="tag g" style="font-size:14px;padding:4px 12px">● 2 online</span>') + body([
    `<section class="card" style="padding:4px 0"><div class="secth"><span class="h3">Lời mời kết bạn</span><span class="tag r">1 mới</span></div>
<div class="nb">${avatar(48, 'veteran', AV2)}<div class="grow"><div class="t">VyVy</div><div class="s">Mã: VYVY09</div></div><button class="btn sm g" style="padding:0 10px"><span class="lbl">Chấp nhận</span></button></div></section>`,
    `<section class="card" style="padding:4px 0"><div class="secth"><span class="h3">Đối thủ gần đây</span><span class="small muted" style="font-weight:700">10 trận cuối</span></div>${[
      ['Minh Anh', 'Thắng 50–43 · 5 phút trước', 'add', AV2, ''], ['Lan', 'Thắng · Xếp hạng · 1 giờ trước', 'sent', AV, 'gold'], ['TocDoAnh', 'Thua · Xếp hạng · hôm qua', 'acc', AV, ''], ['Khoa', 'Hoà · hôm qua', 'fr', AV2, 'warrior']].map(([n, s, st, src, fr]) =>
      `<div class="nb">${avatar(48, fr, src)}<div class="grow"><div class="t">${n}</div><div class="s">${s}</div></div>${{ add: `<span class="fbtn add">${ms('person_add')}Kết bạn</span>`, sent: `<span class="fbtn sent">${ms('schedule_send')}Đã gửi</span>`, acc: `<span class="fbtn acc">${ms('how_to_reg')}Chấp nhận</span>`, fr: `<span class="fbtn fr">${ms('group')}Bạn bè</span>` }[st]}</div>`).join('')}
<div style="padding:4px 16px 12px"><button class="btn w full sm">Xem thêm</button></div></section>`,
    `<section class="card" style="padding:4px 0"><div class="secth"><span class="h3">Danh sách bạn bè</span><span class="d muted">3</span></div>
<div class="nb">${avatar(48, 'gold')}<div class="grow"><div class="t">Lan</div><div class="s" style="color:var(--gd);font-weight:700">● Đang online</div></div>${ms('more_vert', 'color:var(--muted)')}</div></section>`,
  ].join('')), { note: 'Mục mới nằm giữa "Lời mời kết bạn" và "Danh sách bạn bè": tối đa 10 đối thủ người thật gần nhất (bỏ trùng, bỏ người đã chặn). Đã là bạn vẫn hiện để biết. Bấm tên mở hồ sơ. Không có trận nào thì ẩn cả mục.' }),
].join('\n'), 4 * (W + 26) + 6);

// ---------- Admin ----------
const adminCss = `<style>
*{box-sizing:border-box}body{margin:0;font:14px/1.5 Inter,'Be Vietnam Pro',system-ui,sans-serif;color:#0f172a;background:#f8fafc}
.shell{display:flex;min-height:100vh}.side{width:240px;flex:none;background:#fff;border-right:1px solid #e2e8f0}.brand{height:68px;display:flex;align-items:center;padding:0 24px;font-weight:700;font-size:17px;border-bottom:1px solid #e2e8f0}
.nav a{display:flex;align-items:center;gap:12px;padding:14px 16px;margin:10px 14px;border-radius:10px;color:#334155;font-size:14px}.nav a.on{background:#eef2ff;color:#1d4ed8;font-weight:600;box-shadow:inset -3px 0 0 #1d4ed8}
.ms{font-family:'Material Symbols Rounded';font-size:20px;line-height:1;font-variation-settings:'FILL' 0,'wght' 400}
.top{height:68px;background:linear-gradient(110deg,#475569 0 55%,#94a3b8 55% 58%,#e2e8f0 58%,#f1f5f9)}
main{flex:1;min-width:0}.wrap{padding:32px 48px 48px;max-width:1240px}
h1{font-size:26px;margin:0 0 8px}.lead{color:#475569;margin:0 0 20px;max-width:900px}
.tabs{display:flex;gap:4px;border-bottom:1px solid #e2e8f0;margin-bottom:18px}.tabs a{padding:10px 16px;color:#475569;font-weight:600;border-bottom:2px solid transparent;margin-bottom:-1px;display:flex;gap:8px;align-items:center}.tabs a.on{color:#1d4ed8;border-color:#1d4ed8}
.cnt{background:#e2e8f0;color:#334155;border-radius:999px;padding:0 8px;font-size:12px}.tabs a.on .cnt{background:#dbeafe;color:#1d4ed8}
.tools{display:flex;gap:12px;align-items:center;flex-wrap:wrap;margin-bottom:18px}.segb{display:inline-flex;border:1px solid #cbd5e1;border-radius:10px;overflow:hidden}.segb span{padding:8px 16px;font-weight:600;color:#334155}.segb span.on{background:#0f172a;color:#fff}
.inp{border:1px solid #cbd5e1;border-radius:10px;padding:8px 12px;background:#fff;color:#64748b;min-width:220px;display:flex;gap:8px;align-items:center}
.btnp{background:#2563eb;color:#fff;border-radius:10px;padding:9px 16px;font-weight:600;display:inline-flex;gap:6px;align-items:center}.btno{border:1px solid #cbd5e1;background:#fff;border-radius:10px;padding:8px 14px;font-weight:600;color:#0f172a;display:inline-flex;gap:6px;align-items:center}
.grid2{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:18px;margin-bottom:22px}
.box{background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:18px 20px}.box h2{font-size:16px;margin:0 0 4px;display:flex;align-items:center;gap:8px}.box .sub{color:#64748b;margin:0 0 12px;font-size:13px}
.box.live{border-color:#86efac;background:linear-gradient(#f0fdf4,#fff 60px)}
.mrow{display:flex;align-items:center;gap:10px;padding:9px 0;border-top:1px solid #f1f5f9}.mrow:first-of-type{border-top:0}.mrow .c{display:block;font-family:ui-monospace,Consolas,monospace;font-size:12px;color:#64748b}.mrow .t{flex:1;min-width:0}
.mrow .k{color:#64748b;font-size:12.5px}
.b{display:inline-flex;align-items:center;gap:4px;border-radius:999px;padding:1px 9px;font-size:12px;font-weight:600;white-space:nowrap}
.b.show{background:#dcfce7;color:#166534}.b.pool{background:#e0e7ff;color:#3730a3}.b.draft{background:#fef3c7;color:#92400e}.b.arch{background:#f1f5f9;color:#475569}.b.pin{background:#f3e8ff;color:#6b21a8}
.b.e{background:#dbeafe;color:#1e40af}.b.n{background:#fef9c3;color:#854d0e}.b.h{background:#fee2e2;color:#991b1b}.b.x{background:#ede9fe;color:#5b21b6}
table{width:100%;border-collapse:collapse}th{text-align:left;font-size:12px;text-transform:uppercase;letter-spacing:.03em;color:#64748b;font-weight:600;padding:10px 12px;border-bottom:1px solid #e2e8f0}td{padding:12px;border-bottom:1px solid #f1f5f9;vertical-align:top}
td .c{font-family:ui-monospace,Consolas,monospace;font-size:12.5px;color:#334155}td .d{color:#64748b;font-size:12.5px;margin-top:2px}
.note{background:#eff6ff;border:1px solid #bfdbfe;color:#1e3a8a;border-radius:12px;padding:10px 14px;font-size:13px;margin-bottom:18px;display:flex;gap:8px}
.hint{font-size:12px;color:#64748b}
@media (max-width:700px){.side{display:none}.wrap{padding:20px 16px}.grid2{grid-template-columns:minmax(0,1fr)}.tabs{overflow-x:auto}.tabs a{white-space:nowrap;padding:10px 12px}.tbl-wrap{overflow-x:auto}table{min-width:640px}.top{height:56px}h1{font-size:22px}.inp{min-width:0;flex:1}}
</style>`;
const mrow = (code, title, badge, diffB, extra = '') => `<div class="mrow"><span class="t"><span style="font-weight:600">${title}</span>${extra}<span class="c">${code}</span></span>${diffB}${badge}</div>`;
const B = { show: '<span class="b show">● Đang hiện</span>', pool: '<span class="b pool">Trong kho</span>', draft: '<span class="b draft">Nháp</span>', arch: '<span class="b arch">Ngừng</span>', pin: '<span class="b pin"><span class="ms" style="font-size:14px">push_pin</span>Luôn hiện</span>' };
const D = { e: '<span class="b e">Dễ</span>', n: '<span class="b n">Vừa</span>', h: '<span class="b h">Khó</span>', x: '<span class="b x">Tinh anh</span>', '': '' };
const adminPage = () => `<!doctype html><html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Admin · Nhiệm vụ (#198)</title>
<link rel="stylesheet" href="${FONTS}">${adminCss}</head><body><div class="shell">
<aside class="side"><div class="brand">FastToWin · Quản trị</div><nav class="nav">${[['group', 'Người chơi'], ['monitoring', 'Thống kê'], ['task_alt', 'Nhiệm vụ', 1], ['workspace_premium', 'Danh hiệu'], ['style', 'Sự kiện thẻ'], ['cyclone', 'Vòng quay may mắn'], ['person_add', 'Mời bạn bè']].map(([i, t, on]) => `<a class="${on ? 'on' : ''}"><span class="ms">${i}</span>${t}</a>`).join('')}</nav></aside>
<main><div class="top"></div><div class="wrap">
<h1>Nhiệm vụ</h1><p class="lead">Mỗi kỳ máy chủ tự chọn nhiệm vụ từ kho đã phát hành: ngày lấy 1 Dễ + 2 Vừa + 1 Khó, tuần lấy 1 Vừa + 2 Khó + 1 Tinh anh. Nhiệm vụ "Luôn hiện" nằm ngoài vòng xoay. Danh sách của kỳ đã bắt đầu được giữ nguyên.</p>
<nav class="tabs" role="tablist"><a class="on" role="tab" aria-selected="true"><span class="ms">today</span>Hằng ngày <span class="cnt">14</span></a><a role="tab"><span class="ms">date_range</span>Hằng tuần <span class="cnt">11</span></a><a role="tab"><span class="ms">rocket_launch</span>Tân thủ <span class="cnt">7</span></a></nav>
<div class="tools"><div class="segb" role="group" aria-label="Nhóm"><span class="on">Cá nhân</span><span>Bang hội</span></div><span class="inp"><span class="ms">search</span>Tìm mã nhiệm vụ</span><span class="btno">Mọi trạng thái <span class="ms">expand_more</span></span><span style="flex:1"></span><span class="btnp"><span class="ms" style="color:#fff">add</span>Tạo nhiệm vụ</span></div>
<div class="grid2">
<section class="box live"><h2><span class="ms" style="color:#16a34a">visibility</span>Đang hiển thị trên app</h2><p class="sub">Hôm nay 05/12/2026 · 00:00 → trước 00:00 06/12 (giờ VN) · 5 nhiệm vụ</p>
${mrow('DAILY_WATCH_AD_1', 'Xem 1 quảng cáo', '', B.pin, '<span class="k"> · ẩn trên web · 8.412 xong · 7.990 nhận</span>')}
${mrow('DAILY_PLAY_5', 'Chơi 5 trận', '', D.e, '<span class="k"> · 6.120 xong · 5.870 nhận</span>')}
${mrow('DAILY_WIN_3', 'Thắng 3 trận', '', D.n, '<span class="k"> · 2.904 xong · 2.611 nhận</span>')}
${mrow('DAILY_PERFECT_1', 'Thắng hoàn hảo 1 trận', '', D.n, '<span class="k"> · 1.388 xong · 1.201 nhận</span>')}
${mrow('DAILY_ACC_90', 'Độ chính xác 90% trong 1 trận', '', D.h, '<span class="k"> · 902 xong · 840 nhận</span>')}
</section>
<section class="box"><h2><span class="ms" style="color:#4f46e5">event_upcoming</span>Kỳ tới sẽ hiện</h2><p class="sub">06/12/2026 · tính theo kho hiện tại, có thể đổi nếu phát hành/ngừng trước 00:00</p>
${mrow('DAILY_WATCH_AD_1', 'Xem 1 quảng cáo', '', B.pin)}
${mrow('DAILY_CHECKIN_1', 'Điểm danh 1 lần', '', D.e)}
${mrow('DAILY_CASUAL_2', 'Chơi 2 trận Đấu thường', '', D.n)}
${mrow('DAILY_CORRECT_100', 'Chọn đúng 100 số', '', D.n)}
${mrow('DAILY_RANKED_WIN_2', 'Thắng 2 trận Đấu hạng', '', D.h)}
</section></div>
<div class="note"><span class="ms">info</span><span>Kho Hằng ngày · Cá nhân: 3 Dễ, 5 Vừa, 3 Khó đã phát hành. Mỗi độ khó cần ít nhất số ô của kỳ (1 Dễ, 2 Vừa, 1 Khó), thiếu thì app hiện ít nhiệm vụ hơn.</span></div>
<div class="tbl-wrap"><table><thead><tr><th>Nhiệm vụ</th><th>Độ khó</th><th>Mục tiêu</th><th>Thưởng</th><th>Hiển thị</th><th></th></tr></thead><tbody>
${[
  ['DAILY_WATCH_AD_1', 'Xem 1 quảng cáo', 'Xem hết 1 quảng cáo có thưởng bất kỳ: nhận thêm lượt chơi hoặc quay Vòng quay.', '', '1 quảng cáo', '50 Vàng · 10 XP', B.pin],
  ['DAILY_PLAY_5', 'Chơi 5 trận', 'Hoàn thành trận online, thắng hay thua đều được tính.', 'e', '5 trận', '150 Vàng', B.show],
  ['DAILY_WIN_3', 'Thắng 3 trận', 'Thắng trận online, Đấu thường hoặc Đấu hạng. Không tính trận với máy.', 'n', '3 trận', '300 Vàng · 40 XP', B.show],
  ['DAILY_PERFECT_1', 'Thắng hoàn hảo 1 trận', '<i>Ghi đè:</i> Thắng mà không chọn sai số nào — một lần nhầm là hỏng.', 'n', '1 trận', '200 Vàng · 30 XP', B.show],
  ['DAILY_CHECKIN_1', 'Điểm danh 1 lần', 'Điểm danh trên Trang chủ.', 'e', '1 lần', '100 Vàng', B.pool],
  ['DAILY_CORRECT_100', 'Chọn đúng 100 số', 'Cộng dồn số lần chọn đúng qua mọi trận online.', 'n', '100 số', '200 Vàng · 20 XP', B.pool],
  ['DAILY_STREAK_5', 'Đạt chuỗi thắng 5', 'Thắng liên tiếp, tính chung Đấu thường và Đấu hạng.', 'h', '5 trận', '3 Gem · 60 XP', B.draft],
  ['DAILY_DONATE_500', 'Quyên góp 500 Vàng', 'Quyên góp Vàng cho bang của bạn.', 'e', '500 Vàng', '50 XP', B.arch],
].map(([c, t, d, df, tg, rw, b]) => `<tr><td><div style="font-weight:600">${t}</div><div class="c">${c}</div><div class="d">${d}</div></td><td>${D[df] || '—'}</td><td>${tg}</td><td>${rw}</td><td>${b}</td><td><span class="btno" style="padding:6px 10px" aria-label="Xem ${c}"><span class="ms">visibility</span></span></td></tr>`).join('')}
</tbody></table></div>
<p class="hint" style="margin-top:14px">Nhãn: <b>Đang hiện</b> = có trong kỳ hiện tại · <b>Trong kho</b> = đã phát hành, chờ tới lượt xoay · <b>Nháp</b> = chưa phát hành · <b>Ngừng</b> = đã ngừng từ kỳ sau · <b>Luôn hiện</b> = ghim, không xoay. Cột mô tả là câu người chơi thấy (tự sinh, hoặc ghi đè nếu admin nhập).</p>
</div></main></div></body></html>`;
const adminTanThuPage = () => adminPage()
  .replace('<a class="on" role="tab" aria-selected="true"><span class="ms">today</span>', '<a role="tab"><span class="ms">today</span>')
  .replace('<a role="tab"><span class="ms">rocket_launch</span>', '<a class="on" role="tab" aria-selected="true"><span class="ms">rocket_launch</span>')
  .replace(/<div class="tools">[\s\S]*<\/main>/, `<div class="note"><span class="ms">info</span><span>Danh sách nhiệm vụ Tân thủ cố định trong app; chỉ chỉnh thưởng. Mỗi người nhận mỗi nhiệm vụ 1 lần. Sửa thưởng áp dụng cho lần nhận sau, có lý do và ghi nhật ký.</span></div>
<div class="tbl-wrap"><table><thead><tr><th>Nhiệm vụ</th><th>Điều kiện</th><th>Vàng</th><th>Gem</th><th>XP</th><th>Đã nhận</th><th></th></tr></thead><tbody>
${[['NEWBIE_AVATAR', 'Đổi ảnh đại diện', 'Chọn hoặc tải avatar khác mặc định', 100, 0, 20, '4.210'], ['NEWBIE_FRIEND', 'Kết bạn đầu tiên', 'Có ít nhất 1 bạn bè', 100, 0, 20, '3.877'], ['NEWBIE_INVITE', 'Mời 1 bạn chơi', 'Có người nhập mã mời', 100, 2, 0, '612'], ['NEWBIE_CHALLENGE', 'Thách đấu bạn bè', 'Xong 1 trận thách đấu bạn bè', 100, 0, 20, '1.904'], ['NEWBIE_RANKED', 'Đấu hạng lần đầu', 'Xong 1 trận Đấu hạng', 100, 0, 20, '5.330'], ['NEWBIE_WHEEL', 'Quay Vòng quay lần đầu', 'Dùng 1 lượt Vòng quay', 100, 0, 20, '6.015'], ['NEWBIE_DONATE', 'Quyên góp bang lần đầu', 'Quyên góp Vàng hoặc Gem', 100, 0, 20, '2.188']]
  .map(([c, t, d, g, gm, x, n]) => `<tr><td><div style="font-weight:600">${t}</div><div class="c">${c}</div></td><td>${d}</td><td>${g}</td><td>${gm}</td><td>${x}</td><td>${n}</td><td><span class="btno" style="padding:6px 10px"><span class="ms">edit</span>Sửa thưởng</span></td></tr>`).join('')}
</tbody></table></div></div></main>`);

fs.writeFileSync(path.join(OUT, 'Missions.dc.html'), missionsBoard());
fs.writeFileSync(path.join(OUT, 'ThanTai.dc.html'), thanTaiBoard());
fs.writeFileSync(path.join(OUT, 'FriendsAfterMatch.dc.html'), friendsBoard());
fs.writeFileSync(path.join(OUT, 'admin-missions.html'), adminPage());
fs.writeFileSync(path.join(OUT, 'admin-missions-tanthu.html'), adminTanThuPage());
fs.writeFileSync(path.join(OUT, 'frame-than-tai.svg'), thanTaiFrameSvg(512).replace(' aria-hidden="true" style="display:block;overflow:visible"', ''));
fs.copyFileSync(path.resolve(OUT, '../lucky-wheel/a1.css'), path.join(OUT, 'a1.css'));
console.log('ok');
