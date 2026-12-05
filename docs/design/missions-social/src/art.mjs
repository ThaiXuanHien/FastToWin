// Hình vector cho bản vẽ #193–#198: khung + huy hiệu "Thần Tài".
export const L = '#1c4f86';

const f = (n) => n.toFixed(1);
const star = (r, ri = r * 0.45) => {
  let d = '';
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + (i * Math.PI) / 5;
    const rr = i % 2 ? ri : r;
    d += `${i ? 'L' : 'M'}${f(Math.cos(a) * rr)} ${f(Math.sin(a) * rr)} `;
  }
  return d + 'Z';
};

/** Thỏi vàng (nén vàng hình thuyền) tâm ở (0,0), rộng ~ 2*w. */
export const ingotG = (w = 44, grad = 'ttGold') => {
  const k = w / 44;
  const s = (n) => f(n * k);
  return `<g>
<path d="M${s(-22)} ${s(-6)} Q${s(-20)} ${s(-36)} 0 ${s(-36)} Q${s(20)} ${s(-36)} ${s(22)} ${s(-6)} Z" fill="url(#${grad})" stroke="${L}" stroke-width="${s(4.5)}" stroke-linejoin="round"/>
<path d="M${s(-12)} ${s(-14)} Q${s(-10)} ${s(-28)} ${s(-2)} ${s(-30)}" stroke="#fff" stroke-width="${s(4)}" stroke-linecap="round" fill="none" opacity=".75"/>
<path d="M${s(-44)} ${s(-6)} Q${s(-50)} ${s(-24)} ${s(-30)} ${s(-22)} Q${s(-20)} ${s(-8)} 0 ${s(-9)} Q${s(20)} ${s(-8)} ${s(30)} ${s(-22)} Q${s(50)} ${s(-24)} ${s(44)} ${s(-6)} Q${s(40)} ${s(22)} 0 ${s(24)} Q${s(-40)} ${s(22)} ${s(-44)} ${s(-6)} Z" fill="url(#${grad})" stroke="${L}" stroke-width="${s(5)}" stroke-linejoin="round"/>
<path d="M${s(-34)} ${s(2)} Q0 ${s(12)} ${s(34)} ${s(2)}" stroke="#c98700" stroke-width="${s(3.5)}" fill="none" stroke-linecap="round"/>
<path d="M${s(-38)} ${s(-12)} Q${s(-36)} ${s(-18)} ${s(-31)} ${s(-17)}" stroke="#fff" stroke-width="${s(3.5)}" stroke-linecap="round" fill="none" opacity=".8"/>
</g>`;
};

/** Đồng xu lỗ vuông. */
export const squareCoinG = (r = 20, grad = 'ttGold') => `<g><circle r="${r}" fill="url(#${grad})" stroke="${L}" stroke-width="${f(r * 0.22)}"/>
<circle r="${f(r * 0.72)}" fill="none" stroke="#d98a00" stroke-width="${f(r * 0.1)}"/>
<rect x="${f(-r * 0.28)}" y="${f(-r * 0.28)}" width="${f(r * 0.56)}" height="${f(r * 0.56)}" rx="${f(r * 0.06)}" fill="#a32030" stroke="${L}" stroke-width="${f(r * 0.12)}"/>
<circle cx="${f(-r * 0.42)}" cy="${f(-r * 0.42)}" r="${f(r * 0.16)}" fill="#fff" opacity=".85"/></g>`;


/**
 * Khuôn mặt ông Thần Tài kiểu hoạt hình (tâm ở giữa mặt): mũ đỏ có hai cánh chuồn, viên ngọc vàng,
 * mắt cười híp (không lông mày), má hồng, ria mép và chòm râu đen ngắn.
 */
export const godFaceG = () => `<g>
<defs><linearGradient id="ttSkin" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe6c7"/><stop offset="1" stop-color="#f6b98a"/></linearGradient>
<linearGradient id="ttHat" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff6b6b"/><stop offset="1" stop-color="#c81e2c"/></linearGradient></defs>
<g stroke="${L}" stroke-width="4.5" stroke-linejoin="round">
<path d="M-74 -30 Q-70 -42 -50 -38 L-30 -32 L-30 -22 L-50 -22 Q-72 -18 -74 -30 Z" fill="#2b2f45"/>
<path d="M74 -30 Q70 -42 50 -38 L30 -32 L30 -22 L50 -22 Q72 -18 74 -30 Z" fill="#2b2f45"/>
<circle cx="-8" cy="8" r="9" fill="url(#ttSkin)" transform="translate(-26 0)"/><circle cx="8" cy="8" r="9" fill="url(#ttSkin)" transform="translate(26 0)"/>
<ellipse cx="0" cy="6" rx="33" ry="31" fill="url(#ttSkin)"/>
<path d="M-34 -18 Q-34 -62 0 -62 Q34 -62 34 -18 Z" fill="url(#ttHat)"/>
<rect x="-37" y="-24" width="74" height="12" rx="6" fill="url(#ttGold)"/>
<circle cx="0" cy="-40" r="9" fill="url(#ttGold)"/>
</g>
<circle cx="0" cy="-40" r="3.6" fill="#c81e2c"/>
<path d="M-16 -54 Q-6 -60 6 -58" stroke="#fff" stroke-width="4" stroke-linecap="round" fill="none" opacity=".55"/>
<path d="M-66 -33 Q-58 -38 -48 -35" stroke="#8b93b8" stroke-width="3" stroke-linecap="round" fill="none"/><path d="M66 -33 Q58 -38 48 -35" stroke="#8b93b8" stroke-width="3" stroke-linecap="round" fill="none"/>
<path d="M-22 -4 Q-15 -10 -8 -4" stroke="${L}" stroke-width="4" stroke-linecap="round" fill="none"/><path d="M8 -4 Q15 -10 22 -4" stroke="${L}" stroke-width="4" stroke-linecap="round" fill="none"/>
<ellipse cx="-21" cy="10" rx="7" ry="4.5" fill="#ff7f8f" opacity=".7"/><ellipse cx="21" cy="10" rx="7" ry="4.5" fill="#ff7f8f" opacity=".7"/>
<ellipse cx="0" cy="6" rx="5" ry="4" fill="#f3a978" stroke="${L}" stroke-width="2.5"/>
<path d="M-9 22 Q0 31 9 22 Z" fill="#c0392b" stroke="${L}" stroke-width="3" stroke-linejoin="round"/>
<path d="M-1 15 Q-10 11 -24 19 Q-28 22 -24 24 Q-14 18 -1 20 Z" fill="#2b2f45" stroke="${L}" stroke-width="2.5" stroke-linejoin="round"/>
<path d="M1 15 Q10 11 24 19 Q28 22 24 24 Q14 18 1 20 Z" fill="#2b2f45" stroke="${L}" stroke-width="2.5" stroke-linejoin="round"/>
<path d="M-9 31 Q-6 44 0 54 Q6 44 9 31 Q0 35 -9 31 Z" fill="#2b2f45" stroke="${L}" stroke-width="3" stroke-linejoin="round"/>
</g>`;

const defs = `<defs>
<linearGradient id="ttGold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff6c2"/><stop offset=".45" stop-color="#ffc928"/><stop offset="1" stop-color="#d98a00"/></linearGradient>
<linearGradient id="ttGoldV" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff3a6"/><stop offset=".5" stop-color="#f0b400"/><stop offset="1" stop-color="#ffe066"/></linearGradient>
<linearGradient id="ttRed" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff8a7a"/><stop offset=".55" stop-color="#ff4f5a"/><stop offset="1" stop-color="#d42a38"/></linearGradient>
<linearGradient id="ttRing" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff5a5f"/><stop offset="1" stop-color="#b81d2c"/></linearGradient>
<radialGradient id="ttHalo" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#fff5b0"/><stop offset=".6" stop-color="#ffe066" stop-opacity=".55"/><stop offset="1" stop-color="#ffe066" stop-opacity="0"/></radialGradient>
</defs>`;

/**
 * Khung "Thần Tài" (cùng phong cách khung Noel 2026 / May Mắn): viền navy dày, vòng đỏ son, chuỗi đồng xu lỗ vuông,
 * vòng hạt vàng, khuôn mặt ông Thần Tài toả sáng trên đỉnh, hai bao lì xì hai bên đỉnh, chồng thỏi vàng hai góc dưới,
 * ruy băng đỏ "THẦN TÀI". Lỗ giữa giống khung Noel (vòng hạt bán kính 186/512).
 */
export function thanTaiFrameSvg(size = 148) {
  const C = 256;
  const pt = (deg, r) => [C + Math.sin((deg * Math.PI) / 180) * r, C - Math.cos((deg * Math.PI) / 180) * r];
  const at = (deg, r, body, rot = 0, s = 1) => { const [x, y] = pt(deg, r); return `<g transform="translate(${f(x)} ${f(y)}) rotate(${f(rot)}) scale(${s})">${body}</g>`; };
  let coins = '';
  // Đồng xu đối xứng hai bên quanh trục dọc (8 đồng mỗi bên).
  for (let k = 0; k < 8; k++) { const o = 7.4 + k * 14.8; coins += at(180 - o, 214, squareCoinG(20), 180 - o) + at(180 + o, 214, squareCoinG(20), 180 + o); }
  const beads = Array.from({ length: 36 }, (_, i) => { const [x, y] = pt(i * 10 + 5, 186); return `<circle cx="${f(x)}" cy="${f(y)}" r="3.2" fill="#fff8d6" stroke="#a36b00" stroke-width="1.2"/>`; }).join('');
  // Bao lì xì đỏ hai bên đỉnh (thay mây vàng): nắp vàng, đồng xu lỗ vuông ở giữa.
  const envelope = `<g><rect x="-24" y="-32" width="48" height="64" rx="7" fill="url(#ttRed)" stroke="${L}" stroke-width="5"/>
<path d="M-24 -20 Q0 2 24 -20 L24 -25 Q24 -32 17 -32 L-17 -32 Q-24 -32 -24 -25 Z" fill="url(#ttGold)" stroke="${L}" stroke-width="4.5" stroke-linejoin="round"/>
<g transform="translate(0 10)">${squareCoinG(11)}</g>
<path d="M-17 -6 L-17 22" stroke="#fff" stroke-width="3.5" stroke-linecap="round" opacity=".45"/></g>`;
  const rays = Array.from({ length: 12 }, (_, i) => { const a = (-75 + i * 13.6) * Math.PI / 180; return `<path d="M${f(Math.sin(a) * 52)} ${f(-Math.cos(a) * 52 + 6)} L${f(Math.sin(a) * 80)} ${f(-Math.cos(a) * 80 + 6)}" stroke="#ffe066" stroke-width="${i % 2 ? 4 : 6}" stroke-linecap="round"/>`; }).join('');
  const top = `<g transform="translate(256 46)"><circle r="84" fill="url(#ttHalo)"/>${rays}<g transform="scale(1.15)">${godFaceG()}</g></g>`;
  const stack = (x, y, rot, flip = false) => `<g transform="translate(${x} ${y}) rotate(${rot})${flip ? ' scale(-1 1)' : ''}"><g transform="translate(-20 18)">${ingotG(26)}</g><g transform="translate(22 18)">${ingotG(26)}</g><g transform="translate(0 -6)">${ingotG(30)}</g>
<g transform="translate(-36 -14) scale(.8)">${squareCoinG(14)}</g></g>`;
  const glints = [[92, 92, 9], [420, 92, 8], [28, 250, 8], [484, 250, 9], [70, 330, 7], [444, 330, 7]].map(([x, y, r]) =>
    `<path transform="translate(${x} ${y})" d="M0 ${-r} Q${r * 0.2} ${-r * 0.2} ${r} 0 Q${r * 0.2} ${r * 0.2} 0 ${r} Q${-r * 0.2} ${r * 0.2} ${-r} 0 Q${-r * 0.2} ${-r * 0.2} 0 ${-r} Z" fill="#fff"/>`).join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible">${defs}
<circle cx="256" cy="256" r="212" fill="none" stroke="${L}" stroke-width="56"/>
<circle cx="256" cy="256" r="212" fill="none" stroke="url(#ttRing)" stroke-width="46"/>
<circle cx="256" cy="256" r="230" fill="none" stroke="#ffc928" stroke-width="6"/>
<circle cx="256" cy="256" r="194" fill="none" stroke="#ffc928" stroke-width="5"/>
${coins}
<circle cx="256" cy="256" r="186" fill="none" stroke="${L}" stroke-width="16"/>
<circle cx="256" cy="256" r="186" fill="none" stroke="url(#ttGoldV)" stroke-width="9"/>
${beads}
${at(-48, 222, envelope, -14)}${at(48, 222, envelope, 14)}
${top}
<path d="M140 446 L72 446 L90 473 L72 500 L140 500 Z" fill="#d42a38" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<path d="M372 446 L440 446 L422 473 L440 500 L372 500 Z" fill="#d42a38" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<path d="M118 486 L138 500 L138 486 Z M394 486 L374 500 L374 486 Z" fill="#8a1a22" stroke="${L}" stroke-width="4" stroke-linejoin="round"/>
${stack(84, 392, 10)}${stack(428, 392, -10, true)}
<path d="M118 430 Q256 418 394 430 L394 490 Q256 478 118 490 Z" fill="url(#ttRed)" stroke="${L}" stroke-width="6" stroke-linejoin="round"/>
<text x="256" y="469" text-anchor="middle" font-family="'Baloo 2',system-ui,sans-serif" font-weight="800" font-size="32" fill="#ffe066" stroke="#8a1a22" stroke-width="7" stroke-linejoin="round" paint-order="stroke" letter-spacing="1">THẦN TÀI</text>
${glints}
</svg>`;
}

/** Huy hiệu thành tựu Thần Tài (ô vuông bo góc, nền đỏ, thỏi vàng). */
export function thanTaiBadgeSvg(size = 56) {
  return `<svg viewBox="0 0 64 64" width="${size}" height="${size}" aria-hidden="true" style="display:block">${defs.replace(/id="tt/g, 'id="tb').replace(/url\(#tt/g, 'url(#tb')}
<rect x="3" y="3" width="58" height="58" rx="17" fill="url(#tbRed)" stroke="${L}" stroke-width="3"/>
<circle cx="32" cy="30" r="22" fill="url(#tbHalo)"/>
<g transform="translate(32 38) scale(.5)">${ingotG(44, 'tbGold')}</g>
<path transform="translate(14 16)" d="${star(4.5, 1.8)}" fill="#fff"/><path transform="translate(50 20)" d="${star(3.5, 1.4)}" fill="#fff"/></svg>`;
}
