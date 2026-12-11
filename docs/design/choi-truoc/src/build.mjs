// Bảng thiết kế "Chơi trước, đăng ký sau" (ADR 0005, đợt A) và xem trước đăng nhập một chạm (đợt B).
// node docs/design/choi-truoc/src/build.mjs   → ghi ChoiTruoc.dc.html vào docs/design/choi-truoc/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { L } from '../../lucky-wheel/src/wheel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, '..');
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block';
const W = 360;

const ms = (name, style = '') => `<span class="ms" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const coin = (s = 20) => `<span class="coin" aria-hidden="true" style="width:${s}px;height:${s}px"></span>`;

// Mascot Tia, giống TiaMascot trong app (nét #1c4f86).
const mascot = (size = 120, id = 'a') => `<svg viewBox="0 0 140 150" width="${size}" height="${Math.round(size * 150 / 140)}" aria-hidden="true" style="display:block;overflow:visible">
<defs><linearGradient id="tia${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe066"/><stop offset=".6" stop-color="#ffc21a"/><stop offset="1" stop-color="#ff9f0a"/></linearGradient></defs>
<ellipse cx="70" cy="144" rx="38" ry="6" fill="#0b2447" opacity=".18"/>
<path d="M74 2 L56 34 H70 L62 54 L88 22 H74 L82 2 Z" fill="#fff3a6" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<rect x="44" y="118" width="20" height="20" rx="9" fill="#ff9f0a" stroke="${L}" stroke-width="5"/><rect x="76" y="118" width="20" height="20" rx="9" fill="#ff9f0a" stroke="${L}" stroke-width="5"/>
<path d="M28 76 Q12 60 16 38" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/><path d="M112 76 Q128 60 124 38" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/>
<circle cx="16" cy="34" r="9" fill="#ffc21a" stroke="${L}" stroke-width="5"/><circle cx="124" cy="34" r="9" fill="#ffc21a" stroke="${L}" stroke-width="5"/>
<rect x="22" y="36" width="96" height="88" rx="30" fill="url(#tia${id})" stroke="${L}" stroke-width="6"/><rect x="34" y="46" width="44" height="12" rx="6" fill="#fff" opacity=".6"/>
<ellipse cx="54" cy="78" rx="11" ry="13" fill="#fff" stroke="${L}" stroke-width="4"/><circle cx="56" cy="80" r="6" fill="#173b66"/><circle cx="58.5" cy="77" r="2.2" fill="#fff"/>
<ellipse cx="86" cy="78" rx="11" ry="13" fill="#fff" stroke="${L}" stroke-width="4"/><circle cx="88" cy="80" r="6" fill="#173b66"/><circle cx="90.5" cy="77" r="2.2" fill="#fff"/>
<ellipse cx="40" cy="96" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/><ellipse cx="100" cy="96" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/>
<path d="M58 98 Q70 114 82 98 Z" fill="#ff6f6f" stroke="${L}" stroke-width="4" stroke-linejoin="round"/></svg>`;
// Avatar mặc định mới: mascot trong khung tròn.
const mascotAvatar = (size, id) => `<span style="width:${size}px;height:${size}px;border-radius:50%;border:3px solid var(--line);background:#dbe9fb;display:grid;place-items:center;flex:none;overflow:hidden">${mascot(size * 0.78, id)}</span>`;

const STYLE = `<style>body{margin:0}.cap{font:800 15px var(--f-display);color:var(--ink);margin:0 0 10px 4px;max-width:${W}px}.panel-wrap{display:flex;flex-direction:column}
.board{font-family:var(--f-body);color:var(--ink)}
.cap2{font:600 12.5px/1.45 var(--f-body);color:var(--ink);margin:0;background:#ffffffcc;border:2px solid #b9d2ee;border-radius:12px;padding:8px 10px}
.sec{padding:14px 16px;display:flex;flex-direction:column;gap:10px}
.sec .h{display:flex;align-items:center;gap:8px}.sec .h b{flex:1;min-width:0;font:800 18px var(--f-display);color:var(--ink)}
.note{font:600 12.5px/1.4 var(--f-body);color:var(--muted);display:flex;gap:6px;align-items:flex-start}
.btn .lbl{text-shadow:-1.5px -1.5px 0 #7a3d00,1.5px -1.5px 0 #7a3d00,-1.5px 1.5px 0 #7a3d00,1.5px 1.5px 0 #7a3d00,0 3px 0 #7a3d00}
.btn.w .lbl{text-shadow:none}
.logo{font:800 44px/1 var(--f-display);text-align:center;letter-spacing:.5px}
.ben{display:flex;align-items:center;gap:12px;min-height:44px}
.ben .bi{width:38px;height:38px;border-radius:12px;display:grid;place-items:center;flex:none;border:2px solid var(--line)}
.ben .bt{flex:1;font:700 14px/1.35 var(--f-body);color:var(--ink)}.ben .bt small{display:block;font:600 12px/1.35 var(--f-body);color:var(--muted)}
.trust{border-radius:18px;background:#eafbea;border:2.5px solid #4cb85c;padding:12px 14px;display:flex;flex-direction:column;gap:8px}
.trust b{font:800 15px var(--f-display);color:#1f5a10}.trust .tr{display:flex;gap:8px;align-items:flex-start;font:600 13px/1.4 var(--f-body);color:#24461c}
.mode{background:#fff;border:3px solid var(--line);border-radius:18px;box-shadow:0 4px 0 var(--line);padding:12px;display:flex;flex-direction:column;gap:6px}
.mode .mi{width:42px;height:42px;border-radius:13px;display:grid;place-items:center;border:2.5px solid var(--line);color:#fff}
.mode b{font:800 16px var(--f-display);color:var(--ink)}.mode>span:not(.mi){font:600 12px var(--f-body);color:var(--muted)}
.lockcard{border-radius:20px;border:3px dashed #8aa6c8;background:#eef3faee;padding:14px;display:flex;gap:12px;align-items:center}
.onetap{height:54px;border-radius:16px;border:3px solid var(--line);display:flex;align-items:center;justify-content:center;gap:10px;font:700 16px var(--f-body);box-shadow:0 4px 0 var(--line)}
.divider{display:flex;align-items:center;gap:10px;font:600 12.5px var(--f-body);color:var(--muted)}.divider::before,.divider::after{content:'';flex:1;height:2px;background:var(--alt2)}
.textbtn{font:800 15px var(--f-display);color:#1f5fb0;text-align:center;padding:8px}
.badge-new{position:absolute;top:-10px;right:-6px;background:#ff4f5a;color:#fff;font:800 11px var(--f-display);border:2px solid var(--line);border-radius:10px;padding:1px 7px}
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
const header = (title) => `<header class="hdr"><a class="ib w" href="#" aria-label="Quay lại">${ms('arrow_back')}</a><h1 class="title">${title}</h1></header>`;
const body = (html, top = 84) => `<div style="position:relative;z-index:2;padding:${top}px 16px 24px;display:flex;flex-direction:column;gap:14px">${html}</div>`;
const scrim = `<div style="position:absolute;inset:0;background:#0b2447a6;z-index:20"></div>`;

const benefits = (rows) => rows.map(([icon, bg, color, text, sub]) =>
  `<div class="ben"><span class="bi" style="background:${bg};color:${color}">${ms(icon, 'font-size:21px')}</span><div class="bt">${text}${sub ? `<small>${sub}</small>` : ''}</div></div>`).join('');
const allBenefits = [
  ['sports_esports', '#dcebff', '#2a7de0', 'Đấu online 1-1 với người thật', 'Đấu thường, xếp hạng Elo, phòng riêng với bạn bè'],
  ['redeem', '#fff3c4', '#a35200', 'Quà tân thủ và nhiệm vụ mỗi ngày', 'Vàng, XP và lượt quay may mắn'],
  ['shield', '#efe6ff', '#7a4dff', 'Bang hội và bạn bè', 'Vào bang để lên cấp nhanh hơn'],
  ['cloud_done', '#dff6e2', '#1f7a2e', 'Lưu tiến độ trên mọi máy', 'Đổi điện thoại vẫn giữ Elo và phần thưởng'],
];
const ctaButtons = (primary = 'TẠO TÀI KHOẢN') => `<div class="btn y lg full" style="height:56px;font-size:20px">${ms('person_add', 'font-size:24px')}<span class="lbl">${primary}</span></div>
<div class="btn w full" style="height:50px;font-size:16px"><span class="lbl">Đã có tài khoản? Đăng nhập</span></div>`;

// ---------- 1. Màn chào ----------
const p1 = screen(1, 'Màn chào khi chưa đăng nhập', body(`
<div style="display:flex;justify-content:flex-end"><span class="pill" style="font:700 13px var(--f-body);gap:6px">${ms('language', 'font-size:18px')}Tiếng Việt</span></div>
<div style="display:grid;place-items:center;margin-top:10px;position:relative">
<div class="tile" style="position:absolute;left:40px;top:60px;width:52px;height:52px;font-size:22px;background:#ff8fb3;color:#fff;transform:rotate(-10deg)">1</div>
<div class="tile" style="position:absolute;right:40px;top:60px;width:52px;height:52px;font-size:22px;background:#2a7de0;color:#fff;transform:rotate(9deg)">2</div>
${mascot(150, 'w')}</div>
<div class="logo stroke">FAST TO WIN</div>
<p style="margin:-6px 0 0;text-align:center;font:600 15px var(--f-body);color:#174a7c">Tìm số 1 → 50 nhanh hơn bạn bè!</p>
<div style="height:28px"></div>
<div class="btn y xl full">${ms('play_arrow', 'font-size:40px')}<span class="lbl">CHƠI NGAY</span></div>
<div class="btn w full" style="height:54px;font-size:17px"><span class="lbl">Đã có tài khoản? Đăng nhập</span></div>
<p class="note" style="justify-content:center;text-align:center;color:#174a7c">${ms('lock', 'font-size:17px')}<span>Chơi thử không cần tài khoản. Chỉ đăng ký khi bạn muốn đấu online.</span></p>`, 24), {
  note: 'Thay màn Đăng nhập/Tạo tài khoản đầu tiên. CHƠI NGAY lần đầu mở Hướng dẫn rồi vào sảnh khách; lần sau vào thẳng sảnh khách. Không tạo gì trên server. Nút phụ mở màn Đăng nhập hiện có. Dòng khoá nói rõ không bắt đăng ký.'
});

// ---------- 2. Sảnh khách ----------
const mode = (bg, icon, name, desc) => `<div class="mode"><span class="mi" style="background:${bg}">${ms(icon, 'font-size:24px')}</span><b>${name}</b><span>${desc}</span></div>`;
const p2 = screen(2, 'Sảnh khách: chỉ luyện tập', body(`
<div class="row" style="gap:10px">${mascotAvatar(52, 'h')}<div style="flex:1"><div style="font:800 19px var(--f-display);color:#fff;text-shadow:0 2px 0 var(--line)">Xin chào!</div><div style="font:600 13px var(--f-body);color:#174a7c">Bạn đang chơi thử</div></div>
<div class="btn y sm" style="height:42px;font-size:15px;padding:0 14px"><span class="lbl">ĐĂNG KÝ</span></div></div>
<section class="card sec" style="flex-direction:row;align-items:center;gap:12px">${ms('emoji_events', 'font-size:34px;color:#e0a100')}<div style="flex:1"><div style="font:600 12.5px var(--f-body);color:var(--muted)">Kỷ lục · Cổ điển</div><div style="font:800 24px var(--f-display)">38,2 giây</div></div><span class="tag y">Lưu trên máy</span></section>
<div style="font:800 18px var(--f-display);color:#fff;text-shadow:0 2px 0 var(--line)">Luyện tập</div>
<div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
${mode('#2a7de0', 'grid_view', 'Cổ điển', 'Tìm từ 1 đến 50')}${mode('#7a4dff', 'shuffle', 'Ngẫu nhiên', 'Mục tiêu bất ngờ')}
${mode('#173b66', 'timer', 'Thưởng thời gian', 'Đúng +2 giây')}${mode('#ff4f5a', 'speed', 'Tăng tốc', 'Thời gian giảm dần')}</div>
<div class="lockcard">${ms('lock', 'font-size:30px;color:#4f6f96')}<div style="flex:1"><div style="font:800 16px var(--f-display);color:#2b4b72">Đấu với người thật</div><div style="font:600 12.5px/1.4 var(--f-body);color:#4f6f96">Đăng ký để đấu online, nhận thưởng và vào bang.</div></div>${ms('chevron_right', 'font-size:26px;color:#4f6f96')}</div>`, 20), {
  note: 'Sảnh rút gọn: chỉ Luyện tập (4 chế độ đầu, như hiện nay) và Hướng dẫn trong menu. Kỷ lục luyện tập lưu trên máy và vẫn giữ sau khi đăng ký. Bấm thẻ khoá, nút ĐĂNG KÝ, hoặc các mục cần tài khoản đều mở sheet ở ô 4.'
});

// ---------- 3. Thẻ mời sau ván đầu ----------
const p3 = screen(3, 'Mời đăng ký sau ván luyện tập đầu tiên', body(`
<div class="ribbon" style="font-size:26px;height:52px">HOÀN THÀNH!</div>
<section class="card sec" style="align-items:center"><div style="font:800 40px var(--f-display)">41,7 giây</div><span class="tag g">${ms('emoji_events', 'font-size:15px')}Kỷ lục mới</span></section>`, 30) + `${scrim}
<div class="sheet"><div class="grab"></div>
<div class="row" style="gap:12px;margin-bottom:6px">${mascotAvatar(56, 's3')}<div style="flex:1;font:800 20px/1.2 var(--f-display)">Lưu kỷ lục và đấu với người thật?</div></div>
<p style="margin:0 0 8px;font:600 13.5px/1.45 var(--f-body);color:var(--muted)">Đăng ký mất khoảng 1 phút. Bạn nhận ngay quà tân thủ.</p>
<div style="display:flex;flex-direction:column;gap:4px;margin-bottom:14px">${benefits(allBenefits)}</div>
<div style="display:flex;flex-direction:column;gap:10px">${ctaButtons()}<div class="textbtn">Để sau</div></div></div>`, {
  deco: '<div class="deco hill"></div>',
  note: 'Hiện sau ván luyện tập đầu tiên và nhắc lại sau ván thứ 3, tối đa 2 lần mỗi ngày. "Để sau" đóng sheet, không hỏi lại trong ngày nếu đã đủ 2 lần. Quà tân thủ là nhiệm vụ tân thủ đang có, không thêm thưởng mới. Đợt B thêm 2 nút một chạm (ô 6) lên trên nút vàng.'
});

// ---------- 4. Sheet "Cần tài khoản" ----------
const p4 = screen(4, 'Bấm vào chức năng cần tài khoản', body(`
<div class="row" style="gap:10px">${mascotAvatar(52, 'h4')}<div style="flex:1;font:800 19px var(--f-display);color:#fff;text-shadow:0 2px 0 var(--line)">Xin chào!</div></div>
<div style="height:420px"></div>`, 20) + `${scrim}
<div class="sheet"><div class="grab"></div>
<div style="display:grid;place-items:center;margin:4px 0 8px"><span style="width:64px;height:64px;border-radius:20px;background:linear-gradient(#b48cff,#7a4dff);border:3px solid var(--line);display:grid;place-items:center">${ms('shield', 'font-size:36px;color:#fff')}</span></div>
<div style="font:800 21px/1.2 var(--f-display);text-align:center">Cần tài khoản để vào bang</div>
<p style="margin:6px 0 12px;text-align:center;font:600 13.5px/1.45 var(--f-body);color:var(--muted)">Bang hội cần tài khoản để lưu cấp bang, phần thưởng và chat với thành viên.</p>
<div style="display:flex;flex-direction:column;gap:4px;margin-bottom:14px">${benefits(allBenefits.slice(0, 2))}</div>
<div style="display:flex;flex-direction:column;gap:10px">${ctaButtons('ĐĂNG KÝ MIỄN PHÍ')}<div class="textbtn">Để sau</div></div></div>`, {
  note: 'Cùng một sheet cho mọi lối vào cần tài khoản; biểu tượng, tiêu đề và câu giải thích đổi theo chức năng: Đấu online (tay cầm), Vòng quay (vòng quay), Cửa hàng (túi), Bang (khiên), Bạn bè (người), Nhiệm vụ (cờ). Không giới hạn số lần, vì người chơi chủ động bấm.'
});

// ---------- 5. Form đăng ký mới ----------
const check = ms('check_circle', 'font-size:18px;color:#2fb344;flex:none');
const p5 = screen(5, 'Tạo tài khoản: gọn và nói rõ thu thập gì', `${header('Tạo tài khoản')}${body(`
<div class="trust"><b>Chúng tôi chỉ cần email</b>
<div class="tr">${check}<span>Email để lưu tiến độ và lấy lại tài khoản</span></div>
<div class="tr">${check}<span>Không cần số điện thoại hay tên thật</span></div>
<div class="tr">${check}<span>Không đăng gì lên mạng xã hội của bạn</span></div>
<div class="tr">${check}<span>Xoá tài khoản bất cứ lúc nào trong mục Tài khoản</span></div></div>
<section class="card sec" style="gap:12px">
<div class="field"><label>Email</label><div class="in">${ms('mail', 'font-size:22px;color:var(--ink)')}<span>ban@email.com</span></div></div>
<div class="field"><label>Mật khẩu</label><div class="in">${ms('lock', 'font-size:22px;color:var(--ink)')}<span style="flex:1">••••••••</span>${ms('visibility', 'font-size:22px;color:var(--ink)')}</div><span class="help">Ít nhất 8 ký tự.</span></div>
<div class="field"><label>Biệt danh</label><div class="in" style="color:var(--ink)">${ms('badge', 'font-size:22px')}<span>Người chơi 4821</span></div><span class="help">Gợi ý sẵn, đổi được ngay hoặc sau trong Hồ sơ.</span></div>
<div class="row" style="gap:10px">${mascotAvatar(46, 'f5')}<div style="flex:1;font:600 12.5px/1.4 var(--f-body);color:var(--muted)">Ảnh đại diện mặc định là linh vật. Đổi sang ảnh khác trong Hồ sơ.</div></div>
<div class="btn y lg full" style="height:56px;font-size:20px"><span class="lbl">TẠO TÀI KHOẢN</span></div>
<p style="margin:0;text-align:center;font:500 12.5px/1.45 var(--f-body);color:var(--muted)">Tiếp tục nghĩa là bạn đồng ý <b style="color:#1f5fb0">Điều khoản</b> và <b style="color:#1f5fb0">Chính sách quyền riêng tư</b>.</p></section>`, 100)}`, {
  deco: '', h: 884,
  note: 'So với form hiện tại: bỏ câu giới tính (chỉ dùng để chọn avatar), bỏ ô "Nhập lại mật khẩu" (đã có nút hiện mật khẩu), biệt danh gợi ý sẵn. Thẻ xanh "Chúng tôi chỉ cần email" luôn ở trên cùng. Sau bước này vẫn xác minh email bằng mã 6 số như cũ.'
});

// ---------- 6. Đợt B: đăng nhập một chạm ----------
const gLogo = `<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.4h6.5c-.3 1.5-1.1 2.7-2.4 3.6v3h3.9c2.2-2.1 3.5-5.1 3.5-8.7z"/><path fill="#34A853" d="M12 24c3.2 0 6-1.1 8-2.9l-3.9-3c-1.1.7-2.5 1.2-4.1 1.2-3.1 0-5.8-2.1-6.7-5H1.3v3.1C3.3 21.3 7.3 24 12 24z"/><path fill="#FBBC05" d="M5.3 14.3c-.2-.7-.4-1.5-.4-2.3s.1-1.6.4-2.3V6.6H1.3C.5 8.2 0 10 0 12s.5 3.8 1.3 5.4l4-3.1z"/><path fill="#EA4335" d="M12 4.8c1.8 0 3.3.6 4.6 1.8l3.4-3.4C17.9 1.2 15.2 0 12 0 7.3 0 3.3 2.7 1.3 6.6l4 3.1c.9-2.9 3.6-4.9 6.7-4.9z"/></svg>`;
const appleLogo = `<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="#fff" d="M16.4 12.6c0-2.6 2.1-3.8 2.2-3.9-1.2-1.8-3.1-2-3.7-2-1.6-.2-3.1.9-3.9.9-.8 0-2-.9-3.3-.9-1.7 0-3.3 1-4.2 2.5-1.8 3.1-.5 7.7 1.3 10.2.9 1.2 1.9 2.6 3.2 2.6 1.3-.1 1.8-.8 3.3-.8 1.6 0 2 .8 3.4.8 1.4 0 2.3-1.3 3.1-2.5 1-1.4 1.4-2.8 1.4-2.9 0 0-2.8-1.1-2.8-4zM13.8 4.9c.7-.9 1.2-2 1-3.2-1 0-2.3.7-3 1.6-.7.8-1.3 2-1.1 3.1 1.2.1 2.3-.6 3.1-1.5z"/></svg>`;
const p6 = screen(6, 'Đợt B: đăng nhập một chạm (iOS)', `${header('Đăng nhập')}${body(`
<section class="card sec" style="gap:12px">
<div class="onetap" style="background:#000;color:#fff;border-color:#000;box-shadow:0 4px 0 #444">${appleLogo}<span>Tiếp tục với Apple</span></div>
<div class="onetap" style="background:#fff;color:#1f1f1f">${gLogo}<span>Tiếp tục với Google</span></div>
<p class="note" style="margin:0">${ms('visibility_off', 'font-size:17px;color:#2fb344')}<span>Với Apple, bạn có thể ẩn email thật. Chúng tôi không dùng tên thật làm biệt danh.</span></p>
<div class="divider">hoặc dùng email</div>
<div class="field"><label>Email</label><div class="in">${ms('mail', 'font-size:22px;color:var(--ink)')}<span>ban@email.com</span></div></div>
<div class="field"><label>Mật khẩu</label><div class="in">${ms('lock', 'font-size:22px;color:var(--ink)')}<span style="flex:1">••••••••</span>${ms('visibility', 'font-size:22px;color:var(--ink)')}</div></div>
<div class="btn b lg full" style="height:54px;font-size:19px"><span class="lbl">ĐĂNG NHẬP</span></div>
<div class="textbtn" style="padding:0">Quên mật khẩu?</div></section>`, 100)}`, {
  deco: '', h: 820,
  note: 'Đợt B, làm sau đợt A. iOS: Apple trên cùng (Apple yêu cầu khi có Google), rồi Google. Android: chỉ Google. Web: cả hai. Nút theo hướng dẫn thương hiệu của Apple/Google (nền đen, nền trắng có logo G). Người mới qua một chạm được tạo tài khoản với biệt danh gợi ý "Người chơi ####", không cần mã email.'
});

const board = page('Chơi trước, đăng ký sau (ADR 0005)', [p1, p2, p3, p4, p5, p6].join('\n'), 3 * (W + 26) + 32);
fs.writeFileSync(path.join(OUT, 'ChoiTruoc.dc.html'), board);
console.log('ok');
