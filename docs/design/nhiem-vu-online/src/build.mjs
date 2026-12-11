// Bảng thiết kế "Nhiệm vụ thời gian chơi" (ADR 0006): thẻ 10/30/60 phút, nhận lượt quay, vòng quay có lượt thưởng, admin.
// node docs/design/nhiem-vu-online/src/build.mjs   → ghi NhiemVuOnline.dc.html và admin-play-minutes.html vào docs/design/nhiem-vu-online/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { wheelSvg, miniWheelSvg } from '../../lucky-wheel/src/wheel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';
const W = 360; // màn nhỏ nhất (360dp)

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 20) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;
const gem = (s = 19) => `<span class="gem" aria-hidden="true" style="width:${s}px;height:${Math.round(s * 0.9)}px"></span>`;
const xp = (s = 20) => ms('star', `font-size:${s + 2}px;color:#2a7de0`);
const spinIc = (s = 20) => `<span aria-hidden="true" style="display:inline-block;width:${s}px;height:${s}px;flex:none">${miniWheelSvg(s)}</span>`;

const STYLE = `<style>body{margin:0}.cap{font:800 15px var(--f-display);color:var(--ink);margin:0 0 10px 4px;max-width:${W}px}.panel-wrap{display:flex;flex-direction:column}
.board{font-family:var(--f-body);color:var(--ink)}
.cap2{font:600 12.5px/1.45 var(--f-body);color:var(--ink);margin:0;background:#ffffffcc;border:2px solid #b9d2ee;border-radius:12px;padding:8px 10px}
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
.clm{display:inline-flex;align-items:center;gap:5px;height:34px;padding:0 12px;border-radius:12px;background:#4f6f96;color:#fff;font:800 13px var(--f-display);flex:none}
/* Thẻ thời gian chơi */
.tm{border-color:#2a7de0;box-shadow:0 5px 0 #1c4f86;background:linear-gradient(#eaf4ff,#fff 74px)}
.tm.done{background:linear-gradient(#eafbe3,#fff 74px)}
.tm .head{display:flex;gap:12px;align-items:center}
.tm .head .ico{width:44px;height:44px;border-radius:14px}
.tm .head .ico .ms{font-size:26px}
.tm .now{display:flex;align-items:baseline;gap:6px;font:800 15px var(--f-display);color:var(--muted)}
.tm .now b{font:800 30px/1 var(--f-display);color:var(--ink)}
.tm .now .hint{margin-left:auto;font:600 12.5px var(--f-body);color:var(--muted)}
.trk{position:relative;height:30px;margin:2px 13px 18px}
.trk .bar{position:absolute;left:0;right:0;top:8px}
.node{position:absolute;top:0;width:30px;height:30px;margin-left:-15px;border-radius:50%;display:grid;place-items:center;border:2.5px solid var(--line);background:#fff;box-sizing:border-box}
.node .ms{font-size:18px}
.node.got{background:var(--g2);color:#fff;border-color:var(--gd)}
.node.can{background:linear-gradient(var(--y1),var(--y2));color:#6a3300;border-color:#7a3d00;box-shadow:0 0 0 4px #ffd84d66}
.node.clm2{background:#4f6f96;color:#fff;border-color:#3b5576}
.node.lock{background:#fff;color:#8aa0bd}
.node i{position:absolute;top:33px;left:50%;transform:translateX(-50%);font:800 12px var(--f-display);font-style:normal;color:var(--muted);white-space:nowrap}
.tiers{display:flex;flex-direction:column;border-top:2px dashed var(--alt2);margin:0 -4px}
.tier{display:flex;align-items:center;gap:10px;padding:9px 4px;min-height:44px;border-bottom:2px dashed var(--alt2)}.tier:last-child{border-bottom:0;padding-bottom:0}
.tier .mn{width:62px;flex:none;white-space:nowrap;font:800 15px var(--f-display);color:var(--ink)}
.tier .rv{flex:1;min-width:0;display:flex;flex-wrap:wrap;gap:4px 10px;font:800 14px var(--f-display);color:var(--ink)}
.tier .rv>span{display:inline-flex;align-items:center;gap:3px;white-space:nowrap}
.tier.claimed .mn,.tier.claimed .rv{opacity:.55}
.tier .left{font:700 12.5px var(--f-body);color:var(--muted);white-space:nowrap}
.tier .btn.sm{height:36px;padding:0 12px;font-size:14px}
.spinchip{display:inline-flex;align-items:center;gap:4px;padding:1px 8px 1px 4px;border-radius:11px;background:#fff3c4;border:2px solid #e0a100;color:#7a4d00;font:800 12.5px var(--f-display)}
.btn .lbl{text-shadow:-1.5px -1.5px 0 var(--s,#7a3d00),1.5px -1.5px 0 var(--s,#7a3d00),-1.5px 1.5px 0 var(--s,#7a3d00),1.5px 1.5px 0 var(--s,#7a3d00),0 3px 0 var(--s,#7a3d00)}
.btn.w .lbl{text-shadow:none}
/* Hộp thoại */
.scrim{position:absolute;inset:0;background:#0b2447a6;z-index:20}
.dlg{position:absolute;left:20px;right:20px;top:170px;z-index:21;background:#fff;border:3px solid var(--line);border-radius:26px;box-shadow:0 6px 0 var(--line);padding:22px 18px 18px;display:flex;flex-direction:column;align-items:center;gap:14px;text-align:center}
.rtiles{display:flex;gap:8px;width:100%}
.rt{flex:1;border:2.5px solid var(--line);border-radius:16px;background:#f4f8ff;display:flex;flex-direction:column;align-items:center;gap:4px;padding:10px 4px;box-shadow:0 3px 0 var(--line)}
.rt b{font:800 18px var(--f-display);color:var(--ink)}.rt span:last-child{font:600 12px var(--f-body);color:var(--muted)}
.rt.hi{background:#fff8d6;border-color:#b36b00;box-shadow:0 3px 0 #b36b00}
/* Vòng quay */
.wcard{background:#fff;border:3px solid var(--line);border-radius:24px;box-shadow:0 5px 0 var(--line);padding:12px;display:flex;flex-direction:column;gap:12px}
.ctr{display:flex;gap:6px}
.ct{flex:1;min-width:0;display:flex;align-items:center;gap:6px;border-radius:16px;border:2.5px solid #d3e2f5;background:#eef4fc;padding:8px 5px}
.ct .ci{width:28px;height:28px;border-radius:10px;display:grid;place-items:center;flex:none;background:#b9c8dc;border:2px solid #7d93b2;color:#fff}.ct .ci .ms{font-size:19px}
.ct b{display:block;font:800 20px/1 var(--f-display);color:var(--ink)}.ct span.l{display:block;font:600 12px/1.25 var(--f-body);color:var(--muted);white-space:nowrap}
.ct.on{background:#fff8dc;border-color:#e0a100}.ct.on .ci{background:var(--y2);border-color:#7a3d00;color:#6a3300}
.bonus{display:flex;gap:8px;align-items:flex-start;border-radius:14px;background:#eafbea;border:2px solid #4cb85c;padding:9px 12px;font:600 12.5px/1.4 var(--f-body);color:#24461c}
.bonus .ms{font-size:20px;color:#2f9e44}
.tagc{display:inline-flex;align-items:center;height:28px;padding:0 12px;border-radius:14px;background:#fff;border:2.5px solid #b36b00;color:#7a3d00;font:800 15px var(--f-display);margin-left:8px}
.nextfree{display:flex;justify-content:center;align-items:center;gap:6px;margin:0;font:600 13px var(--f-body);color:var(--muted)}.nextfree b{font:800 14px var(--f-display);color:var(--ink)}
</style>`;

const page = (title, body, width) => `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>${title}</title>
<link rel="stylesheet" href="./a1.css">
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

const screen = (n, cap, inner, opts = {}) => `<div class="panel-wrap" id="p${n}"><p class="cap">${n}. ${cap}</p><main class="scr" style="width:${W}px;height:${opts.h ?? 800}px">${opts.deco ?? '<div class="deco hill"></div>'}${inner}</main>${opts.note ? `<p class="cap2" style="width:${W}px;box-sizing:border-box;margin-top:10px">${opts.note}</p>` : ''}</div>`;
const header = (title, right = '') => `<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">${title}</h1>${right}</header>`;
const body = (html, top = 92) => `<div style="position:relative;z-index:2;padding:${top}px 16px 24px;display:flex;flex-direction:column;gap:14px">${html}</div>`;
const refresh = (t) => `<span class="pill" style="padding:6px 12px 6px 8px">${ms('schedule', 'font-size:20px;color:#2a7de0')}${t}</span>`;
const seg = (count) => `<div class="seg seg3" role="tablist" aria-label="Loại nhiệm vụ">${[['Ngày', count], ['Tuần', '1/4'], ['Tân thủ', '3/7']].map(([t, c], i) =>
  `<span role="tab" aria-selected="${i === 0}" class="${i === 0 ? 'on' : ''}">${t} · ${c}</span>`).join('')}</div>`;
const reward = (items) => items.map(([k, v]) => `<span>${k === 'c' ? coin(18) : k === 'g' ? gem(17) : k === 's' ? spinIc(20) : xp(18)}+${v}${k === 'x' ? ' XP' : k === 's' ? ' lượt quay' : ''}</span>`).join('');
const diff = { de: '<span class="tag b">Dễ</span>', vua: '<span class="tag y">Vừa</span>', daily: `<span class="tag p">${ms('push_pin', 'font-size:13px')}Mỗi ngày</span>` };

// ---------- Thẻ "Thời gian chơi hôm nay" ----------
const TIERS = [
  { min: 10, rw: [['c', 100], ['x', 20]] },
  { min: 30, rw: [['c', 200], ['x', 40]] },
  { min: 60, rw: [['c', 300], ['x', 60], ['s', 1]] },
];
/** played: phút đã chơi; claimed: số mốc đã nhận (theo thứ tự). */
const timeCard = (played, claimed) => {
  const reached = TIERS.filter((t) => played >= t.min).length;
  const allDone = claimed === 3;
  const canClaim = reached > claimed;
  const pct = Math.min(100, played / 60 * 100);
  const next = TIERS.find((t) => played < t.min);
  const hint = allDone ? 'Hẹn mai nhé!' : next ? `Còn ${next.min - played} phút tới mốc ${next.min}` : 'Đủ 3 mốc hôm nay';
  const node = (t, i) => {
    const st = i < claimed ? 'got' : i < reached ? 'can' : 'lock';
    const ic = st === 'got' ? ms('check') : st === 'can' ? ms('redeem') : i === 2 ? spinIc(18) : ms('lock', 'font-size:16px');
    return `<span class="node ${st}" style="left:${t.min / 60 * 100}%" aria-hidden="true">${ic}<i>${t.min} phút</i></span>`;
  };
  const tier = (t, i) => {
    const st = i < claimed ? 'claimed' : i < reached ? 'can' : 'lock';
    const right = st === 'claimed' ? `<span class="clm" style="height:32px;padding:0 10px" aria-label="Đã nhận">${ms('check', 'font-size:18px')}</span>`
      : st === 'can' ? `<button class="btn sm g"><span class="lbl">Nhận</span></button>`
        : `<span class="left">Còn ${t.min - played} phút</span>`;
    return `<div class="tier ${st === 'claimed' ? 'claimed' : ''}"><span class="mn">${t.min} phút</span><span class="rv">${reward(t.rw)}</span>${right}</div>`;
  };
  return `<section class="card mc tm${canClaim ? ' done' : ''}${allDone ? ' claimed' : ''}" aria-label="Thời gian chơi hôm nay">
<div class="head"><span class="ico b" aria-hidden="true">${ms('timer')}</span><div style="flex:1;min-width:0"><div class="mt"><div class="h3">Thời gian chơi hôm nay</div>${canClaim ? '<span class="tag g">Có quà</span>' : diff.daily}</div></div></div>
<p class="md">${ms('info')}<span>Cộng thời gian trận online, thắng thua đều tính (tối đa 5 phút mỗi trận). Không tính luyện tập, trận bỏ dở.</span></p>
<div class="now"><b>${played}</b>/ 60 phút<span class="hint">${hint}</span></div>
<div class="trk"><div class="bar ${allDone || reached === 3 ? 'g' : 'b'}"><i style="width:${pct}%"></i></div>${TIERS.map(node).join('')}</div>
${allDone ? `<div class="rw" style="font:700 13.5px var(--f-body);color:var(--muted)">${ms('check_circle', 'font-size:20px;color:#2f9e44')}Đã nhận cả 3 mốc: 600 Vàng, 120 XP, 1 lượt quay</div>` : `<div class="tiers">${TIERS.map(tier).join('')}</div>`}
</section>`;
};

const mission = ({ title, tag = '', desc, cur, max, rw, state = 'go', bar = 'y', action }) => {
  const pct = Math.min(100, Math.round(cur / max * 100));
  const btn = state === 'done' ? '<button class="btn sm g"><span class="lbl">NHẬN THƯỞNG</span></button>'
    : state === 'claimed' ? `<span class="clm">${ms('check', 'font-size:18px')}Đã nhận</span>` : action ?? '';
  return `<section class="card mc ${state === 'done' ? 'done' : state === 'claimed' ? 'claimed' : ''}">
<div class="mt"><div class="h3">${title}</div>${state === 'done' ? '<span class="tag g">Xong</span>' : tag}</div>
<p class="md">${ms('info')}<span>${desc}</span></p>
${state === 'claimed' ? '' : `<div class="pr"><div class="bar ${state === 'done' ? 'g' : bar}"><i style="width:${pct}%"></i></div><b>${cur}/${max}</b></div>`}
<div class="rw">${reward(rw)}<span class="grow"></span>${btn}</div></section>`;
};
const adMission = (cur = 0) => mission({ title: 'Xem 1 quảng cáo', tag: diff.daily, desc: 'Xem hết 1 quảng cáo có thưởng bất kỳ.', cur, max: 1, rw: [['c', 50], ['x', 10]], bar: 'p', state: cur ? 'claimed' : 'go',
  action: `<button class="btn sm b">${ms('smart_display', 'font-size:20px')}<span class="lbl">Đi xem</span></button>` });
const play5 = (cur) => mission({ title: 'Chơi 5 trận', tag: diff.de, desc: 'Hoàn thành trận online, thắng hay thua đều được tính.', cur, max: 5, rw: [['c', 150]], state: cur >= 5 ? 'claimed' : 'go' });

// ---------- Vòng quay ----------
const wheelScreen = () => `<div class="deco hill" style="height:250px"></div>
<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title" style="font-size:22px">Vòng quay may mắn</h1></header>
<div style="position:relative;z-index:2;padding:80px 16px 24px;display:flex;flex-direction:column;gap:12px;align-items:center">
<div style="margin-bottom:-4px">${wheelSvg({ size: 286 })}</div>
<section class="wcard" style="align-self:stretch" aria-label="Lượt quay hôm nay">
<div class="ctr">
<div class="ct"><span class="ci">${ms('redeem')}</span><span><b>0/1</b><span class="l">Miễn phí</span></span></div>
<div class="ct"><span class="ci">${ms('smart_display')}</span><span><b>0/3</b><span class="l">Xem QC</span></span></div>
<div class="ct on"><span class="ci">${ms('shopping_bag')}</span><span><b>2</b><span class="l">Đã mua</span></span></div>
</div>
<div class="bonus">${ms('redeem')}<span>Bạn có <b>1 lượt thưởng</b> từ nhiệm vụ. Không hết hạn, được dùng trước lượt đã mua.</span></div>
<button class="btn y lg full shine"><span class="lbl">QUAY</span><span class="tagc">1 lượt thưởng</span></button>
<p class="nextfree">${ms('schedule', 'font-size:18px;color:var(--b2)')}Lượt miễn phí mới sau <b>05:12:33</b></p>
</section></div>`;

const dialog = `<div class="scrim"></div><div class="dlg" role="dialog" aria-label="Đạt mốc 60 phút">
<div style="position:relative;margin-top:-62px">${wheelSvg({ size: 96 })}</div>
<div><div class="h2" style="font:800 26px/1.1 var(--f-display);color:var(--ink)">Đạt mốc 60 phút!</div><p class="small muted" style="margin:6px 0 0;font-weight:600">Bạn đã chơi đủ 1 tiếng hôm nay. Quà đã vào tài khoản.</p></div>
<div class="rtiles"><div class="rt">${coin(30)}<b>+300</b><span>Vàng</span></div><div class="rt">${xp(28)}<b>+60</b><span>XP</span></div><div class="rt hi">${spinIc(32)}<b>+1</b><span>Lượt quay</span></div></div>
<button class="btn y lg full shine"><span class="lbl">QUAY NGAY</span></button>
<button class="btn w full" style="height:48px">Để sau</button>
</div>`;

const board = () => page('Nhiệm vụ thời gian chơi (ADR 0006)', [
  screen(1, 'Nhiệm vụ ngày · đang chơi, chưa tới mốc', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([
    seg('0/6'), timeCard(7, 0), adMission(0), play5(3),
  ].join('')), { note: 'Thẻ "Thời gian chơi hôm nay" luôn ở đầu tab Ngày (ghim, nhãn tím "Mỗi ngày"), trên "Xem 1 quảng cáo". Thanh chạy tới 60 phút với 3 điểm mốc; mốc 60 có biểu tượng vòng quay. Mỗi mốc là một dòng: thưởng và "Còn x phút". Ba mốc tính là 3 nhiệm vụ trong số đếm của tab.' }),
  screen(2, 'Đạt mốc 10 phút · nhận thưởng', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([
    seg('1/6'), timeCard(12, 0), adMission(1), play5(5),
  ].join('')), { note: 'Đạt mốc: viền thẻ xanh lá, nhãn "Có quà", điểm mốc vàng sáng, dòng mốc có nút Nhận xanh lá (cùng kiểu nút nhận thưởng hiện có). Chấm đỏ ở nút Nhiệm vụ trên Trang chủ tính cả mốc có thể nhận.' }),
  screen(3, 'Mốc 60 phút · có lượt quay', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([
    seg('5/6'), timeCard(63, 2), adMission(1),
  ].join('')), { note: 'Mốc đã nhận: dấu tích xám, chữ mờ. Quá 60 phút thanh dừng ở cuối, số phút vẫn tăng. Nhận mốc 60 mở hộp thoại ở ô 4.' }),
  screen(4, 'Nhận mốc 60 · hộp thoại', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([seg('6/6'), timeCard(63, 3), adMission(1)].join('')) + dialog,
    { note: 'Chỉ mốc có lượt quay mới mở hộp thoại; mốc 10 và 30 nhận như nhiệm vụ thường (cộng số, rung nhẹ). "QUAY NGAY" mở Vòng quay; "Để sau" đóng, lượt thưởng vẫn giữ.' }),
  screen(5, 'Nhận đủ 3 mốc', header('Nhiệm vụ', refresh('Làm mới 07:42')) + body([seg('6/6'), timeCard(71, 3), adMission(1), play5(5)].join('')),
    { note: 'Nhận hết: thẻ thu gọn nền nhạt như nhiệm vụ đã nhận, một dòng tổng kết thay cho 3 dòng mốc, vẫn ở đầu danh sách tới 00:00 giờ Việt Nam.' }),
  screen(6, 'Vòng quay · có lượt thưởng', wheelScreen(), { deco: '', h: 800,
    note: 'Ba ô đếm giữ nguyên như hiện tại (ô "Đã mua" chỉ đếm lượt mua). Khi có lượt thưởng thì hiện thêm dòng xanh lá bên dưới và nhãn trên nút QUAY. Thứ tự dùng: miễn phí → lượt QC đã xem → lượt thưởng → lượt mua. Không có lượt thưởng thì màn y như bây giờ.' }),
].join('\n'), 3 * (W + 26) + 6);

// ---------- Admin ----------
const adminCss = `<style>*{box-sizing:border-box}body{margin:0;font:14px/1.5 'Be Vietnam Pro',system-ui,sans-serif;color:#0f172a;background:#f8fafc}
.shell{display:flex;min-height:100vh}.side{width:250px;background:#fff;border-right:1px solid #e2e8f0;flex:none}.brand{padding:22px 24px;font-weight:700;font-size:16px;border-bottom:1px solid #e2e8f0}
.nav a{display:flex;align-items:center;gap:12px;padding:14px 16px;margin:10px 14px;border-radius:10px;color:#334155;font-size:14px}.nav a.on{background:#eef2ff;color:#1d4ed8;font-weight:600;box-shadow:inset -3px 0 0 #1d4ed8}
.ms{font-family:'Material Symbols Rounded';font-size:20px;line-height:1;font-variation-settings:'FILL' 0,'wght' 400}
.top{height:68px;background:linear-gradient(110deg,#475569 0 55%,#94a3b8 55% 58%,#e2e8f0 58%,#f1f5f9)}
main{flex:1;min-width:0}.wrap{padding:32px 48px 48px;max-width:1240px}
h1{font-size:26px;margin:0 0 8px}.lead{color:#475569;margin:0 0 20px;max-width:900px}
.grid{display:grid;grid-template-columns:minmax(0,1.25fr) minmax(0,1fr);gap:18px;align-items:start}
.box{background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:18px 20px}.box h2{font-size:16px;margin:0 0 4px;display:flex;align-items:center;gap:8px}.box .sub{color:#64748b;margin:0 0 14px;font-size:13px}
.f{display:flex;flex-direction:column;gap:6px;margin-bottom:14px}.f label{font-weight:600;font-size:13px;color:#334155}
.inp{border:1px solid #cbd5e1;border-radius:10px;padding:9px 12px;background:#fff;color:#0f172a;display:flex;gap:8px;align-items:center;min-height:42px}
.inp.sel::after{content:'expand_more';font-family:'Material Symbols Rounded';margin-left:auto;color:#64748b;font-size:20px}
.inp .u{margin-left:auto;color:#64748b}
.row{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:10px}
.row2{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
.new{outline:2px solid #f59e0b;outline-offset:2px;border-radius:10px}
.newtag{background:#fef3c7;color:#92400e;border-radius:999px;padding:0 8px;font-size:11.5px;font-weight:700;margin-left:6px}
.hint{font-size:12.5px;color:#64748b}
.chk{display:flex;gap:8px;align-items:center;font-weight:600}.chk .bx{width:20px;height:20px;border-radius:6px;background:#2563eb;color:#fff;display:grid;place-items:center}.chk .bx .ms{font-size:16px;color:#fff}
.btnp{background:#2563eb;color:#fff;border-radius:10px;padding:9px 16px;font-weight:600;display:inline-flex;gap:6px;align-items:center}.btno{border:1px solid #cbd5e1;background:#fff;border-radius:10px;padding:8px 14px;font-weight:600;color:#0f172a;display:inline-flex;gap:6px;align-items:center}
.mrow{display:flex;align-items:center;gap:10px;padding:10px 0;border-top:1px solid #f1f5f9}.mrow:first-of-type{border-top:0}.mrow .t{flex:1;min-width:0}.mrow .c{display:block;font-family:ui-monospace,Consolas,monospace;font-size:12px;color:#64748b}
.b{display:inline-flex;align-items:center;gap:4px;border-radius:999px;padding:1px 9px;font-size:12px;font-weight:600;white-space:nowrap}.b.pin{background:#f3e8ff;color:#6b21a8}.b.e{background:#dbeafe;color:#1e40af}.b.n{background:#fef9c3;color:#854d0e}.b.grp{background:#e0f2fe;color:#075985}
.note{background:#eff6ff;border:1px solid #bfdbfe;color:#1e3a8a;border-radius:12px;padding:10px 14px;font-size:13px;margin:0 0 18px;display:flex;gap:8px}
@media (max-width:700px){.side{display:none}.wrap{padding:20px 16px}.grid{grid-template-columns:minmax(0,1fr)}.row2{grid-template-columns:minmax(0,1fr)}.row{grid-template-columns:repeat(2,minmax(0,1fr))}.top{height:56px}h1{font-size:22px}}
</style>`;
const adminPage = () => `<!doctype html><html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Admin · Nhiệm vụ thời gian chơi (ADR 0006)</title>
<link rel="stylesheet" href="${FONTS}">${adminCss}</head><body><div class="shell">
<aside class="side"><div class="brand">FastToWin · Quản trị</div><nav class="nav">${[['group', 'Người chơi'], ['monitoring', 'Thống kê'], ['task_alt', 'Nhiệm vụ', 1], ['workspace_premium', 'Danh hiệu'], ['style', 'Sự kiện thẻ'], ['cyclone', 'Vòng quay may mắn'], ['person_add', 'Mời bạn bè']].map(([i, t, on]) => `<a class="${on ? 'on' : ''}"><span class="ms">${i}</span>${t}</a>`).join('')}</nav></aside>
<main><div class="top"></div><div class="wrap">
<h1>Sửa nhiệm vụ · DAILY_PLAY_MINUTES_60</h1><p class="lead">Ba mốc thời gian chơi là 3 nhiệm vụ ghim cùng nhóm <b>DAILY_PLAY_MINUTES</b>, dùng chung tiến độ. App gộp chúng thành một thẻ, xếp mốc theo số phút. Sửa và phát hành như mọi nhiệm vụ khác; thay đổi áp dụng từ kỳ sau.</p>
<div class="grid">
<section class="box"><h2><span class="ms" style="color:#2563eb">edit_note</span>Cấu hình</h2><p class="sub">Ô viền cam là phần mới của ADR 0006.</p>
<div class="row2"><div class="f"><label>Mã</label><div class="inp" style="font-family:ui-monospace,Consolas,monospace">DAILY_PLAY_MINUTES_60</div></div><div class="f"><label>Kỳ</label><div class="inp sel">Hằng ngày · Cá nhân</div></div></div>
<div class="row2"><div class="f"><label>Loại nhiệm vụ<span class="newtag">MỚI</span></label><div class="inp sel new"><span class="ms" style="color:#2563eb">timer</span>Thời gian chơi (phút)</div></div><div class="f"><label>Mục tiêu</label><div class="inp new">60<span class="u">phút</span></div></div></div>
<div class="row2"><div class="f"><label>Nhóm hiển thị<span class="newtag">MỚI</span></label><div class="inp new" style="font-family:ui-monospace,Consolas,monospace">DAILY_PLAY_MINUTES</div><span class="hint">Cùng nhóm thì app gộp vào một thẻ nhiều mốc.</span></div><div class="f"><label>Độ khó</label><div class="inp sel" style="color:#64748b">— (ghim, không xoay)</div></div></div>
<div class="f"><label class="chk"><span class="bx"><span class="ms">check</span></span>Luôn hiện (ghim)</label><span class="hint">Loại "Thời gian chơi" bắt buộc ghim và chỉ dùng cho nhiệm vụ cá nhân.</span></div>
<div class="f"><label>Thưởng</label><div class="row">
<div class="inp">300<span class="u">Vàng</span></div><div class="inp">0<span class="u">Gem</span></div><div class="inp">60<span class="u">XP</span></div><div class="inp new">1<span class="u">Lượt quay</span></div></div>
<span class="hint">Lượt quay vào "lượt thưởng" của Vòng quay, không hết hạn. Tối đa 3 lượt mỗi nhiệm vụ.</span></div>
<div class="f"><label>Mô tả cho người chơi (bỏ trống = tự sinh)</label><div class="inp" style="color:#64748b">Cộng thời gian các trận online, thắng hay thua đều tính. Mỗi trận tính tối đa 5 phút…</div></div>
<div style="display:flex;gap:10px;justify-content:flex-end"><span class="btno">Huỷ</span><span class="btnp"><span class="ms" style="color:#fff">save</span>Lưu bản nháp</span></div>
</section>
<div>
<section class="box" style="margin-bottom:18px"><h2><span class="ms" style="color:#16a34a">visibility</span>Nhóm DAILY_PLAY_MINUTES</h2><p class="sub">Hôm nay 12/12/2026 · đã phát hành sẵn khi deploy</p>
${[['DAILY_PLAY_MINUTES_10', 'Chơi 10 phút', '100 Vàng · 20 XP', '3.410 xong · 3.120 nhận'], ['DAILY_PLAY_MINUTES_30', 'Chơi 30 phút', '200 Vàng · 40 XP', '1.208 xong · 1.150 nhận'], ['DAILY_PLAY_MINUTES_60', 'Chơi 60 phút', '300 Vàng · 60 XP · 1 lượt quay', '402 xong · 388 nhận']]
  .map(([c, t, r, s]) => `<div class="mrow"><span class="t"><span style="font-weight:600">${t}</span><span style="color:#64748b;font-size:12.5px"> · ${r}</span><span class="c">${c} · ${s}</span></span><span class="b pin"><span class="ms" style="font-size:14px">push_pin</span>Luôn hiện</span></div>`).join('')}
</section>
<div class="note"><span class="ms">info</span><span>Thời gian lấy từ trận online đã lưu trên máy chủ: mỗi trận tối đa 5 phút, không tính trận bỏ giữa chừng hoặc chọn đúng dưới 10 số. Không tính luyện tập. App cũ (chưa hỗ trợ loại này) không thấy nhóm nhiệm vụ này.</span></div>
<section class="box"><h2><span class="ms" style="color:#9333ea">cyclone</span>Vòng quay · lượt thưởng</h2><p class="sub">Trang Vòng quay may mắn thêm cột thống kê</p>
<div class="mrow"><span class="t">Lượt thưởng đã phát hôm nay</span><b>388</b></div><div class="mrow"><span class="t">Đã quay bằng lượt thưởng</span><b>301</b></div><div class="mrow"><span class="t">Lịch sử quay: nguồn mới</span><span class="b grp">MISSION</span></div>
</section></div></div>
</div></main></div></body></html>`;

fs.writeFileSync(path.join(OUT, 'NhiemVuOnline.dc.html'), board());
fs.writeFileSync(path.join(OUT, 'admin-play-minutes.html'), adminPage());
console.log('ok');
