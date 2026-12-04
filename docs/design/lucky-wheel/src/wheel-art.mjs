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

/** Khung "May Mắn": vòng vàng, 4 cỏ bốn lá, sao, đá quý ở đỉnh. Lỗ giữa bán kính 0,39 (avatar 78%). */
export function luckyFrameSvg(size = 148, { flat = false } = {}) {
  const g = id('lf'), s = id('ls');
  const clover = (x, y, rot, sc = 1) => `<g transform="translate(${x} ${y}) rotate(${rot}) scale(${sc})">${[0, 90, 180, 270].map((a) => `<path transform="rotate(${a})" d="M0 0 C-14 -6 -14 -26 0 -20 C14 -26 14 -6 0 0 Z" fill="#3cc226" stroke="${L}" stroke-width="4" stroke-linejoin="round"/>`).join('')}<circle r="4" fill="#ffe066" stroke="${L}" stroke-width="2.5"/></g>`;
  const sp = (x, y, r) => `<path transform="translate(${x} ${y})" d="${star(r, r * 0.38)}" fill="#fff6b0" stroke="${L}" stroke-width="2.5" stroke-linejoin="round"/>`;
  return `<svg viewBox="0 0 512 512" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible">
<defs><linearGradient id="${g}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff1a0"/><stop offset=".45" stop-color="#ffc928"/><stop offset="1" stop-color="#e68a00"/></linearGradient>
<linearGradient id="${s}" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#d6c2ff"/><stop offset="1" stop-color="#7a4dff"/></linearGradient></defs>
<circle cx="256" cy="256" r="226" fill="none" stroke="${L}" stroke-width="66"/>
<circle cx="256" cy="256" r="226" fill="none" stroke="url(#${g})" stroke-width="50"/>
<circle cx="256" cy="256" r="226" fill="none" stroke="#fff" stroke-width="5" stroke-dasharray="2 26" stroke-linecap="round" opacity=".9"/>
<circle cx="256" cy="256" r="${flat ? 196 : 197}" fill="none" stroke="#7a4dff" stroke-width="10"/>
${clover(256 - 160, 256 - 160, -45, 1.5)}${clover(256 + 160, 256 - 160, 45, 1.5)}${clover(256 - 160, 256 + 160, -135, 1.5)}${clover(256 + 160, 256 + 160, 135, 1.5)}
${sp(256 - 226, 256, 18)}${sp(256 + 226, 256, 18)}
<g transform="translate(256 44)"><path d="M-34 -14 L-18 -34 H18 L34 -14 L0 30 Z" fill="url(#${s})" stroke="${L}" stroke-width="7" stroke-linejoin="round"/><path d="M-18 -34 L-8 -14 L0 30 M18 -34 L8 -14 L0 30 M-34 -14 H34" fill="none" stroke="#fff" stroke-width="3" opacity=".7"/></g>
<g transform="translate(256 476)"><path d="M-96 -24 H96 L82 0 L96 24 H-96 L-82 0 Z" fill="#ff4f5a" stroke="${L}" stroke-width="7" stroke-linejoin="round"/>
<text y="10" text-anchor="middle" font-family="Baloo 2" font-weight="800" font-size="34" fill="#fff" stroke="#8a1a22" stroke-width="6" paint-order="stroke">MAY MẮN</text></g>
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
    const lab = `<text y="${-rIn + 38}"${flip ? ` transform="rotate(180 0 ${-rIn + 29})"` : ''} text-anchor="middle" font-family="Baloo 2" font-weight="800" font-size="${jp ? 21 : s.label.length > 4 ? 22 : 26}" fill="${text}" stroke="${strokeT}" stroke-width="5" paint-order="stroke" letter-spacing="0">${s.label}</text>`;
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
