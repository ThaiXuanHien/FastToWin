// Hình vector cho Vòng quay may mắn (#189): vòng 8 ô, khung "May Mắn", icon thu nhỏ.
export const L = '#1c4f86';
const INK = '#173b66';

/** 8 ô theo chiều kim đồng hồ, ô 0 ở đỉnh (dưới kim). Tỉ lệ = bảng đề xuất trong #189. */
export const SLOTS = [
  { id: 'gold100', kind: 'gold', amount: 100, label: '100', name: '100 Vàng', rate: '36%', fill: '#ffd84a' },
  { id: 'xp25', kind: 'xp', amount: 25, label: '25 XP', name: '25 XP', rate: '20%', fill: '#8ccaff' },
  { id: 'gem1', kind: 'gem', amount: 1, label: 'x1', name: '1 Gem', rate: '5%', fill: '#9cf07a' },
  { id: 'play2', kind: 'play', amount: 2, label: 'x2', name: '2 lượt chơi', rate: '15%', fill: '#ffb3cf' },
  { id: 'xp50', kind: 'xp', amount: 50, label: '50 XP', name: '50 XP', rate: '12%', fill: '#ffffff' },
  { id: 'gold500', kind: 'gold3', amount: 500, label: '500', name: '500 Vàng', rate: '9%', fill: '#ffb057' },
  { id: 'gem5', kind: 'gem3', amount: 5, label: 'x5', name: '5 Gem', rate: '1,5%', fill: '#6fe3c8' },
  { id: 'jackpot', kind: 'jackpot', amount: 0, label: 'MAY MẮN', name: 'Khung + danh hiệu “May Mắn”', rate: '1,5%', fill: '#7a4dff' },
];

let uid = 0;
const id = (p) => `${p}${++uid}`;

const star = (r, ri = r * 0.45) => {
  let d = '';
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + (i * Math.PI) / 5;
    const rr = i % 2 ? ri : r;
    d += `${i ? 'L' : 'M'}${(Math.cos(a) * rr).toFixed(2)} ${(Math.sin(a) * rr).toFixed(2)} `;
  }
  return d + 'Z';
};

export const coinG = (r = 14) => `<g><circle r="${r}" fill="#ffd23f" stroke="#7a4d00" stroke-width="${r * 0.16}"/><circle r="${r * 0.72}" fill="none" stroke="#c98700" stroke-width="${r * 0.1}"/><path d="${star(r * 0.42)}" fill="#fff7cc"/></g>`;
export const gemG = (s = 30) => `<g transform="translate(${-s / 2} ${-s * 0.45})"><path d="M${s * 0.22} 0 L${s * 0.78} 0 L${s} ${s * 0.3} L${s / 2} ${s * 0.9} L0 ${s * 0.3} Z" fill="#2fcf6a" stroke="#0b4d24" stroke-width="${s * 0.08}" stroke-linejoin="round"/><path d="M${s * 0.22} 0 L${s * 0.78} 0 L${s} ${s * 0.3} L0 ${s * 0.3} Z" fill="#c9ffd9" opacity=".75"/></g>`;
export const xpG = (r = 15) => `<path d="${star(r)}" fill="#2a7de0" stroke="${L}" stroke-width="${r * 0.18}" stroke-linejoin="round"/>`;
export const ticketG = (w = 34) => {
  const h = w * 0.66, n = h * 0.22;
  return `<g transform="translate(${-w / 2} ${-h / 2})"><path d="M3 0 H${w - 3} Q${w} 0 ${w} 3 V${h / 2 - n} A${n} ${n} 0 0 0 ${w} ${h / 2 + n} V${h - 3} Q${w} ${h} ${w - 3} ${h} H3 Q0 ${h} 0 ${h - 3} V${h / 2 + n} A${n} ${n} 0 0 0 0 ${h / 2 - n} V3 Q0 0 3 0 Z" fill="#ff5f96" stroke="#8a1f55" stroke-width="2.4"/><path d="M${w * 0.64} 4 V${h - 4}" stroke="#fff" stroke-width="2" stroke-dasharray="3 3"/></g>`;
};

/**
 * Khung "May Mắn" (bản 3, cùng phong cách khung Noel 2026): viền navy dày, màu phẳng tươi, vòng lá cỏ bốn lá,
 * chuỗi hạt vàng + đèn màu, đồng xu treo, cầu vồng + vòng quay nhỏ trên đỉnh, móng ngựa vàng hai bên,
 * túi tiền vàng hai góc dưới, ruy băng đỏ "MAY MẮN". Lỗ giữa giống khung Noel (vòng hạt bán kính 186/512).
 */
export function luckyFrameSvg(size = 148) {
  const C = 256;
  const pt = (deg, r) => [C + Math.sin((deg * Math.PI) / 180) * r, C - Math.cos((deg * Math.PI) / 180) * r];
  const f = (n) => n.toFixed(1);
  const heart = 'M0 0 C-5 -6 -17 -9 -17 -20 C-17 -29 -6 -31 0 -23 C6 -31 17 -29 17 -20 C17 -9 5 -6 0 0 Z';
  const clover = (deg, r, tilt, light, s = 1, four = false) => {
    const [x, y] = pt(deg, r);
    const leaves = (four ? [0, 90, 180, 270] : [-62, 0, 62, 180]).map((a, i) => four || i < 3
      ? `<path transform="rotate(${a})" d="${heart}" fill="url(#${light ? 'lfLeafL' : 'lfLeafD'})" stroke="${L}" stroke-width="4" stroke-linejoin="round"/>`
      : `<path d="M0 0 Q4 14 -2 26" fill="none" stroke="${L}" stroke-width="7" stroke-linecap="round"/><path d="M0 0 Q4 14 -2 26" fill="none" stroke="#2f9e44" stroke-width="3.5" stroke-linecap="round"/>`).join('');
    const shine = `<path d="M-9 -22 Q-11 -16 -7 -11" stroke="#fff" stroke-width="2.6" stroke-linecap="round" fill="none" opacity="${light ? '.6' : '.3'}"/>`;
    return `<g transform="translate(${f(x)} ${f(y)}) rotate(${f(deg + tilt)}) scale(${s})">${leaves}${shine}<circle r="3.4" fill="${light ? '#c9f7b8' : '#4fc64a'}" stroke="${L}" stroke-width="2"/></g>`;
  };
  let back = '', front = '';
  for (let d = -130; d <= 130; d += 13) back += clover(d + 180, 226, 50, false, 0.95);
  for (let d = -124; d <= 124; d += 13) front += clover(d + 180, 210, -40, true, 0.84);
  const coin = (deg, r = 238) => {
    const [x, y] = pt(deg, r);
    return `<g transform="translate(${f(x)} ${f(y)})"><path d="M0 -30 L0 -16" stroke="${L}" stroke-width="3"/><circle r="17" fill="url(#lfGold)" stroke="${L}" stroke-width="4.5"/><circle r="11" fill="none" stroke="#d98a00" stroke-width="2.5"/><path d="${star(7, 3)}" fill="#fff6c2" stroke="#a36b00" stroke-width="1.6" stroke-linejoin="round"/><circle cx="-7" cy="-7" r="3.2" fill="#fff" opacity=".9"/></g>`;
  };
  const beads = Array.from({ length: 36 }, (_, i) => {
    const [x, y] = pt(i * 10 + 5, 186);
    return `<circle cx="${f(x)}" cy="${f(y)}" r="3.2" fill="#fff8d6" stroke="#a36b00" stroke-width="1.2"/>`;
  }).join('');
  const lights = Array.from({ length: 10 }, (_, i) => {
    const [x, y] = pt(70 + i * 24.4, 200);
    const c = ['#ffe066', '#6ab8ff', '#ff8a7a', '#b48cff', '#8cf35c'][i % 5];
    return `<circle cx="${f(x)}" cy="${f(y)}" r="9" fill="${c}" opacity=".35"/><circle cx="${f(x)}" cy="${f(y)}" r="5.5" fill="${c}" stroke="${L}" stroke-width="2.5"/><circle cx="${f(x - 1.6)}" cy="${f(y - 1.6)}" r="1.6" fill="#fff"/>`;
  }).join('');
  const arc = (r, a0, a1) => { const [x1, y1] = pt(a0, r), [x2, y2] = pt(a1, r); return `M${f(x1)} ${f(y1)} A${r} ${r} 0 0 1 ${f(x2)} ${f(y2)}`; };
  // Cầu vồng ôm đỉnh vòng.
  const bands = ['#ff4f5a', '#ff9f0a', '#ffe066', '#3cc226', '#2a7de0', '#7a4dff'];
  const rainbow = `<path d="${arc(222, -56, 56)}" fill="none" stroke="${L}" stroke-width="54" stroke-linecap="butt"/>`
    + bands.map((c, i) => `<path d="${arc(242 - i * 8, -56, 56)}" fill="none" stroke="${c}" stroke-width="8.4"/>`).join('')
    + `<path d="${arc(244, -56, 56)}" fill="none" stroke="#fff" stroke-width="2.5" opacity=".7"/>`;
  const cloud = (deg) => {
    const [x, y] = pt(deg, 222);
    const lumps = [[-20, 6, 16], [0, -6, 20], [20, 6, 16], [0, 12, 15]];
    return `<g transform="translate(${f(x)} ${f(y)})">${lumps.map(([dx, dy, r]) => `<circle cx="${dx}" cy="${dy}" r="${r}" fill="#fff" stroke="${L}" stroke-width="5"/>`).join('')}${lumps.map(([dx, dy, r]) => `<circle cx="${dx}" cy="${dy}" r="${r - 2.5}" fill="#fff"/>`).join('')}<path d="M-14 -4 Q-6 -16 6 -14" stroke="#dbe9fb" stroke-width="4" fill="none" stroke-linecap="round"/></g>`;
  };
  // Vòng quay nhỏ trên đỉnh thay ngôi sao Noel.
  const segCols = ['#ffd84a', '#8ccaff', '#9cf07a', '#ffb3cf', '#ffffff', '#ffb057', '#6fe3c8', '#7a4dff'];
  const topWheel = (() => {
    const r = 34;
    const segs = segCols.map((c, i) => {
      const a0 = (i * 45 - 22.5) * Math.PI / 180, a1 = (i * 45 + 22.5) * Math.PI / 180;
      return `<path d="M0 0 L${f(Math.sin(a0) * r)} ${f(-Math.cos(a0) * r)} A${r} ${r} 0 0 1 ${f(Math.sin(a1) * r)} ${f(-Math.cos(a1) * r)} Z" fill="${c}" stroke="${L}" stroke-width="2.5"/>`;
    }).join('');
    const bulbs = Array.from({ length: 8 }, (_, i) => { const a = (i * 45 + 22.5) * Math.PI / 180; return `<circle cx="${f(Math.sin(a) * 40)}" cy="${f(-Math.cos(a) * 40)}" r="3" fill="${i % 2 ? '#fff' : '#ffe066'}" stroke="#7a3d00" stroke-width="1.3"/>`; }).join('');
    return `<g transform="translate(256 50)"><circle r="70" fill="url(#lfHalo)"/>
<g stroke="#ffe066" stroke-width="5" stroke-linecap="round"><path d="M-58 -30 L-48 -24 M58 -30 L48 -24 M-66 4 H-54 M66 4 H54"/></g>
<circle r="46" fill="${L}"/><circle r="43" fill="#ff4f5a"/>${bulbs}${segs}
<circle r="9" fill="url(#lfGold)" stroke="${L}" stroke-width="3.5"/><path d="${star(5, 2.2)}" fill="#fff" />
<path d="M-11 -54 H11 L0 -36 Z" fill="#ff4f5a" stroke="${L}" stroke-width="4.5" stroke-linejoin="round"/></g>`;
  })();
  const glints = [[96, 70, 9], [416, 80, 8], [30, 252, 8], [482, 236, 9], [64, 392, 7], [450, 396, 7]].map(([x, y, r]) =>
    `<path transform="translate(${x} ${y})" d="M0 ${-r} Q${r * 0.2} ${-r * 0.2} ${r} 0 Q${r * 0.2} ${r * 0.2} 0 ${r} Q${-r * 0.2} ${r * 0.2} ${-r} 0 Q${-r * 0.2} ${-r * 0.2} 0 ${-r} Z" fill="#fff"/>`).join('');
  // Móng ngựa vàng hai bên (thay kẹo gậy), miệng hướng lên để "giữ may mắn".
  const horseshoe = (x, y, rot) => {
    const p = 'M-22 -18 L-22 6 A22 22 0 0 0 22 6 L22 -18';
    const nails = [[-22, -6], [-17, 18], [0, 28], [17, 18], [22, -6]].map(([nx, ny]) => `<circle cx="${nx}" cy="${ny}" r="2.6" fill="#a36b00"/>`).join('');
    return `<g transform="translate(${x} ${y}) rotate(${rot})"><path d="${p}" fill="none" stroke="${L}" stroke-width="20" stroke-linecap="round"/><path d="${p}" fill="none" stroke="url(#lfGold)" stroke-width="12" stroke-linecap="round"/>${nails}<path d="M-22 -14 L-22 2" stroke="#fff" stroke-width="3.5" stroke-linecap="round" opacity=".8"/></g>`;
  };
  // Túi tiền vàng hai góc dưới (thay chuông).
  const bag = (x, y, rot) => `<g transform="translate(${x} ${y}) rotate(${rot})"><path d="M-12 -26 Q0 -20 12 -26 L8 -14 Q30 -4 30 16 Q30 38 0 38 Q-30 38 -30 16 Q-30 -4 -8 -14 Z" fill="url(#lfBag)" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<path d="M-12 -14 Q0 -9 12 -14" stroke="#c81e2c" stroke-width="5" fill="none" stroke-linecap="round"/>
<circle cy="14" r="11" fill="url(#lfGold)" stroke="${L}" stroke-width="3.5"/><path transform="translate(0 14)" d="${star(5.5, 2.4)}" fill="#fff6c2"/>
<path d="M-20 2 Q-23 14 -18 26" stroke="#fff" stroke-width="4" stroke-linecap="round" fill="none" opacity=".7"/></g>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible">
<defs>
<linearGradient id="lfGold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff6c2"/><stop offset=".45" stop-color="#ffc928"/><stop offset="1" stop-color="#d98a00"/></linearGradient>
<linearGradient id="lfRing" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff3a6"/><stop offset=".5" stop-color="#f0b400"/><stop offset="1" stop-color="#ffe066"/></linearGradient>
<linearGradient id="lfRed" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff8a7a"/><stop offset=".55" stop-color="#ff4f5a"/><stop offset="1" stop-color="#d42a38"/></linearGradient>
<linearGradient id="lfBag" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff8a7a"/><stop offset="1" stop-color="#d42a38"/></linearGradient>
<linearGradient id="lfLeafL" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#9cf08f"/><stop offset=".5" stop-color="#3cc226"/><stop offset="1" stop-color="#27962f"/></linearGradient>
<linearGradient id="lfLeafD" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4fc64a"/><stop offset="1" stop-color="#1f7a2a"/></linearGradient>
<radialGradient id="lfHalo" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#fff5b0"/><stop offset=".6" stop-color="#ffe066" stop-opacity=".5"/><stop offset="1" stop-color="#ffe066" stop-opacity="0"/></radialGradient>
</defs>
<circle cx="256" cy="256" r="212" fill="none" stroke="${L}" stroke-width="54"/>
<circle cx="256" cy="256" r="212" fill="none" stroke="#1f7a2a" stroke-width="44"/>
<circle cx="256" cy="256" r="226" fill="none" stroke="#2f9e44" stroke-width="10" opacity=".8"/>
${back}
${front}
<circle cx="256" cy="256" r="186" fill="none" stroke="${L}" stroke-width="16"/>
<circle cx="256" cy="256" r="186" fill="none" stroke="url(#lfRing)" stroke-width="9"/>
${beads}
${lights}
${clover(84, 214, 20, true, 1.05, true)}${clover(276, 214, -20, true, 1.05, true)}
${coin(116)}${coin(244)}${coin(150, 240)}${coin(210, 240)}
${rainbow}
${clover(-57, 224, 0, true, 1.3, true)}${clover(57, 224, 0, true, 1.3, true)}
${topWheel}
${horseshoe(36, 312, -16)}${horseshoe(476, 312, 16)}
<path d="M156 446 L90 446 L108 473 L90 500 L156 500 Z" fill="#d42a38" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<path d="M356 446 L422 446 L404 473 L422 500 L356 500 Z" fill="#d42a38" stroke="${L}" stroke-width="5" stroke-linejoin="round"/>
<path d="M136 486 L154 500 L154 486 Z M376 486 L358 500 L358 486 Z" fill="#8a1a22" stroke="${L}" stroke-width="4" stroke-linejoin="round"/>
${bag(90, 392, 14)}${bag(422, 392, -14)}
<path d="M136 432 Q256 421 376 432 L376 488 Q256 477 136 488 Z" fill="url(#lfRed)" stroke="${L}" stroke-width="6" stroke-linejoin="round"/>
<text x="256" y="467" text-anchor="middle" font-family="'Baloo 2',system-ui,sans-serif" font-weight="800" font-size="37" fill="#fff" stroke="#8a1a22" stroke-width="8" stroke-linejoin="round" paint-order="stroke" letter-spacing="1">MAY MẮN</text>
${glints}
</svg>`;
}

function iconFor(slot, k = 1) {
  switch (slot.kind) {
    case 'gold': return coinG(15 * k);
    case 'gold3': return `<g transform="translate(${-9 * k} ${5 * k})">${coinG(12 * k)}</g><g transform="translate(${9 * k} ${5 * k})">${coinG(12 * k)}</g><g transform="translate(0 ${-8 * k})">${coinG(12 * k)}</g>`;
    case 'xp': return xpG(17 * k);
    case 'gem': return gemG(30 * k);
    case 'gem3': return `<g transform="translate(${-10 * k} ${4 * k})">${gemG(22 * k)}</g><g transform="translate(${10 * k} ${4 * k})">${gemG(22 * k)}</g><g transform="translate(0 ${-10 * k})">${gemG(22 * k)}</g>`;
    case 'play': return ticketG(36 * k);
    case 'jackpot': return `<g transform="translate(${-21 * k} ${-21 * k})"><svg width="${42 * k}" height="${42 * k}" viewBox="0 0 512 512" overflow="visible">${luckyFrameSvg(512).replace(/^<svg[^>]*>/, '').replace(/<\/svg>$/, '')}</svg></g>`;
    default: return '';
  }
}

export const slotIconSvg = (slot, size = 28) =>
  `<svg viewBox="-24 -24 48 48" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible;flex:none">${iconFor(slot, 0.95)}</svg>`;

/**
 * Vòng quay. rotation: góc xoay (độ) của đĩa; win: chỉ số ô trúng (đã nằm dưới kim) để làm sáng.
 * blur: hiệu ứng đang quay. lights: 'a' | 'b' cho bóng đèn nhấp nháy xen kẽ.
 */
export function wheelSvg({ size = 320, rotation = 0, win = -1, blur = false, spinning = false } = {}) {
  const R = 200, rIn = 168, c = 220;
  const gid = id('wg'), bl = id('bl'), hub = id('hb'), glow = id('gl');
  const seg = SLOTS.map((s, i) => {
    const a0 = ((i * 45 - 22.5 - 90) * Math.PI) / 180, a1 = ((i * 45 + 22.5 - 90) * Math.PI) / 180;
    const p = (a, r) => `${(c + Math.cos(a) * r).toFixed(2)} ${(c + Math.sin(a) * r).toFixed(2)}`;
    const jp = s.kind === 'jackpot';
    const fill = jp ? `url(#${gid})` : s.fill;
    const text = jp ? '#fff' : INK;
    const strokeT = jp ? '#3a1a8a' : '#fff';
    const flip = i >= 3 && i <= 5;
    const lab = `<text y="${-rIn + 38}"${flip ? ` transform="rotate(180 0 ${-rIn + 29})"` : ''} text-anchor="middle" font-family="Baloo 2" font-weight="800" font-size="${jp ? 17 : s.label.length > 4 ? 22 : 26}" fill="${text}" stroke="${strokeT}" stroke-width="5" paint-order="stroke" letter-spacing="0">${s.label}</text>`;
    const ic = `<g transform="translate(0 ${-rIn + 82})">${iconFor(s, jp ? 1.25 : 1.15)}</g>`;
    const hi = i === win ? `<path d="M${c} ${c} L${p(a0, rIn)} A${rIn} ${rIn} 0 0 1 ${p(a1, rIn)} Z" fill="#fff6b0" opacity=".55"/>` : '';
    return `<path d="M${c} ${c} L${p(a0, rIn)} A${rIn} ${rIn} 0 0 1 ${p(a1, rIn)} Z" fill="${fill}" stroke="${L}" stroke-width="4" stroke-linejoin="round"/>${hi}
<g transform="translate(${c} ${c}) rotate(${i * 45})">${ic}${lab}</g>`;
  }).join('\n');
  const bulbs = Array.from({ length: 16 }, (_, i) => {
    const a = ((i * 22.5 - 90) * Math.PI) / 180;
    const x = c + Math.cos(a) * 184, y = c + Math.sin(a) * 184;
    return `<circle class="bulb ${i % 2 ? 'b' : 'a'}" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="7" fill="${i % 2 ? '#ffffff' : '#ffe066'}" stroke="#7a3d00" stroke-width="2.5"/>`;
  }).join('');
  const winRing = win >= 0 ? (() => {
    const a0 = ((-22.5 - 90) * Math.PI) / 180, a1 = ((22.5 - 90) * Math.PI) / 180;
    const p = (a, r) => `${(c + Math.cos(a) * r).toFixed(2)} ${(c + Math.sin(a) * r).toFixed(2)}`;
    return `<path class="winseg" d="M${c} ${c} L${p(a0, rIn + 2)} A${rIn + 2} ${rIn + 2} 0 0 1 ${p(a1, rIn + 2)} Z" fill="none" stroke="#fff6b0" stroke-width="8" stroke-linejoin="round" filter="url(#${glow})"/>`;
  })() : '';
  return `<svg class="wheel${spinning ? ' spinning' : ''}" viewBox="0 0 440 470" width="${size}" height="${Math.round(size * 470 / 440)}" role="img" aria-label="Vòng quay 8 ô${win >= 0 ? `, trúng ${SLOTS[win].name}` : ''}" style="display:block;overflow:visible">
<defs>
<radialGradient id="${gid}" cx=".5" cy=".85" r=".9"><stop offset="0" stop-color="#ffe066"/><stop offset=".35" stop-color="#b48cff"/><stop offset="1" stop-color="#5a2ed0"/></radialGradient>
<radialGradient id="${hub}" cx=".38" cy=".32" r=".8"><stop offset="0" stop-color="#fff6b0"/><stop offset=".5" stop-color="#ffc928"/><stop offset="1" stop-color="#e68a00"/></radialGradient>
<filter id="${bl}" x="-10%" y="-10%" width="120%" height="120%"><feGaussianBlur stdDeviation="2.6"/></filter>
<filter id="${glow}" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="3" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>
</defs>
<path d="M150 440 L180 360 H260 L290 440 Z" fill="#7a4dff" stroke="${L}" stroke-width="6" stroke-linejoin="round"/>
<rect x="118" y="432" width="204" height="30" rx="15" fill="#b48cff" stroke="${L}" stroke-width="6"/>
<ellipse cx="${c}" cy="${c + 8}" rx="${R + 4}" ry="${R + 4}" fill="${L}"/>
<circle cx="${c}" cy="${c}" r="${R}" fill="#ff4f5a" stroke="${L}" stroke-width="6"/>
<circle cx="${c}" cy="${c}" r="${R - 10}" fill="none" stroke="#ff8a7a" stroke-width="4" opacity=".8"/>
${bulbs}
<g class="disc" style="transform-origin:${c}px ${c}px;transform:rotate(${rotation}deg)"${blur ? ` filter="url(#${bl})"` : ''}>
<circle cx="${c}" cy="${c}" r="${rIn + 2}" fill="${L}"/>
${seg}
</g>
${winRing}
<circle cx="${c}" cy="${c}" r="40" fill="${L}"/><circle cx="${c}" cy="${c - 3}" r="36" fill="url(#${hub})" stroke="${L}" stroke-width="5"/>
<path transform="translate(${c} ${c - 4})" d="${star(17, 7.5)}" fill="#fff" stroke="#a35200" stroke-width="3" stroke-linejoin="round"/>
<g transform="translate(${c} 22)"><path d="M-24 -14 Q-24 -30 0 -30 Q24 -30 24 -14 L0 34 Z" fill="#ff4f5a" stroke="${L}" stroke-width="6" stroke-linejoin="round"/><circle cy="-12" r="8" fill="#fff" stroke="${L}" stroke-width="4"/></g>
</svg>`;
}

/** Bánh xe thu nhỏ cho nút Trang chủ. */
export function miniWheelSvg(size = 38) {
  const c = 24, r = 20;
  const cols = ['#ffd84a', '#8ccaff', '#ffffff', '#9cf07a', '#ffb3cf', '#ffb057', '#6fe3c8', '#7a4dff'];
  const seg = cols.map((f, i) => {
    const a0 = ((i * 45 - 22.5 - 90) * Math.PI) / 180, a1 = ((i * 45 + 22.5 - 90) * Math.PI) / 180;
    const p = (a) => `${(c + Math.cos(a) * r).toFixed(2)} ${(c + Math.sin(a) * r).toFixed(2)}`;
    return `<path d="M${c} ${c} L${p(a0)} A${r} ${r} 0 0 1 ${p(a1)} Z" fill="${f}" stroke="${L}" stroke-width="1.6"/>`;
  }).join('');
  return `<svg viewBox="0 0 48 52" width="${size}" height="${Math.round(size * 52 / 48)}" aria-hidden="true" style="display:block;overflow:visible">
<circle cx="${c}" cy="${c}" r="${r + 3}" fill="#ff4f5a" stroke="${L}" stroke-width="2.6"/>${seg}
<circle cx="${c}" cy="${c}" r="5.5" fill="#ffc928" stroke="${L}" stroke-width="2"/>
<path d="M${c - 6} 1 H${c + 6} L${c} 11 Z" fill="#ff4f5a" stroke="${L}" stroke-width="2.2" stroke-linejoin="round"/></svg>`;
}
