// Hình vector cho sự kiện thẻ Noel 2026 theo style A1 "Ngày nắng":
// nét viền navy dày (#1c4f86), mảng màu phẳng, một vệt sáng trắng, bóng nhẹ.
// Mỗi hình thẻ dùng viewBox 0 0 200 200, nền trong suốt (app tự vẽ nền theo độ hiếm).

export const L = '#1c4f86';
const S = `stroke="${L}" stroke-width="5" stroke-linejoin="round" stroke-linecap="round"`;
const S4 = `stroke="${L}" stroke-width="4" stroke-linejoin="round" stroke-linecap="round"`;

const sparkle = (x, y, r, fill = '#fff') =>
  `<path d="M${x} ${y - r} Q${x + r * 0.18} ${y - r * 0.18} ${x + r} ${y} Q${x + r * 0.18} ${y + r * 0.18} ${x} ${y + r} Q${x - r * 0.18} ${y + r * 0.18} ${x - r} ${y} Q${x - r * 0.18} ${y - r * 0.18} ${x} ${y - r} Z" fill="${fill}" stroke="${L}" stroke-width="2.5" stroke-linejoin="round"/>`;

const shadow = (cx = 100, cy = 188, rx = 52) => `<ellipse cx="${cx}" cy="${cy}" rx="${rx}" ry="7" fill="#0b2447" opacity=".16"/>`;

const snowman = (id) => `
<defs><radialGradient id="${id}s" cx=".38" cy=".32" r=".75"><stop offset="0" stop-color="#fff"/><stop offset=".7" stop-color="#eef7ff"/><stop offset="1" stop-color="#bfe0ff"/></radialGradient></defs>
${shadow(100, 188, 56)}
<path d="M52 122 L22 100 M30 106 L20 116 M150 122 L178 98 M170 104 L182 110" fill="none" stroke="#8a4a1a" stroke-width="6" stroke-linecap="round"/>
<circle cx="100" cy="140" r="46" fill="url(#${id}s)" ${S}/>
<circle cx="100" cy="80" r="34" fill="url(#${id}s)" ${S}/>
<circle cx="100" cy="128" r="5" fill="${L}"/><circle cx="100" cy="146" r="5" fill="${L}"/><circle cx="100" cy="164" r="5" fill="${L}"/>
<path d="M68 104 Q100 118 132 104 L132 114 Q100 128 68 114 Z" fill="#ff4f5a" ${S4}/>
<path d="M114 114 L122 146 L108 146 L104 118 Z" fill="#ff4f5a" ${S4}/>
<path d="M110 132 L120 132 M108 140 L121 140" stroke="#fff" stroke-width="3" stroke-linecap="round"/>
<ellipse cx="88" cy="76" rx="4.5" ry="5.5" fill="${L}"/><ellipse cx="112" cy="76" rx="4.5" ry="5.5" fill="${L}"/>
<circle cx="89.5" cy="74" r="1.6" fill="#fff"/><circle cx="113.5" cy="74" r="1.6" fill="#fff"/>
<path d="M100 84 L128 90 L100 93 Z" fill="#ff9f0a" ${S4}/>
<path d="M90 96 Q100 102 110 96" fill="none" stroke="${L}" stroke-width="3.5" stroke-linecap="round"/>
<ellipse cx="80" cy="88" rx="5" ry="3" fill="#ff8fb0" opacity=".8"/><ellipse cx="120" cy="88" rx="5" ry="3" fill="#ff8fb0" opacity=".8"/>
<path d="M68 60 Q74 22 104 20 Q128 20 134 56 Z" fill="#ff4f5a" ${S}/>
<rect x="64" y="52" width="74" height="15" rx="7.5" fill="#fff" ${S4}/>
<circle cx="104" cy="18" r="10" fill="#fff" ${S4}/>
<path d="M82 34 Q88 28 96 28" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".7"/>
${sparkle(36, 50, 9)}${sparkle(166, 60, 7)}`;

const candyCane = (id) => `
${shadow(100, 188, 40)}
<path id="${id}p" d="M84 176 L84 70 Q84 30 114 30 Q144 30 144 64 L144 74" fill="none" stroke="${L}" stroke-width="34" stroke-linecap="round"/>
<path d="M84 176 L84 70 Q84 30 114 30 Q144 30 144 64 L144 74" fill="none" stroke="#fff" stroke-width="24" stroke-linecap="round"/>
<path d="M84 176 L84 70 Q84 30 114 30 Q144 30 144 64 L144 74" fill="none" stroke="#ff4f5a" stroke-width="24" stroke-dasharray="11 11" stroke-dashoffset="4"/>
<path d="M78 172 L78 72 Q78 40 100 34" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".75"/>
<path d="M84 108 L56 94 L58 124 Z" fill="#3cc226" ${S4}/>
<path d="M84 108 L112 94 L110 124 Z" fill="#3cc226" ${S4}/>
<path d="M76 116 L64 146 L76 140 L82 150 L86 118" fill="#2f9e44" ${S4}/>
<path d="M92 116 L104 146 L92 140 L86 150 L82 118" fill="#2f9e44" ${S4}/>
<rect x="76" y="100" width="16" height="16" rx="5" fill="#8cf35c" ${S4}/>
${sparkle(156, 112, 10, '#ffe066')}${sparkle(44, 60, 8)}${sparkle(160, 160, 6)}`;

const bell = (id) => `
<defs><linearGradient id="${id}g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff3a6"/><stop offset=".45" stop-color="#ffc928"/><stop offset="1" stop-color="#e09a00"/></linearGradient></defs>
${shadow(100, 186, 50)}
<path d="M100 40 Q60 40 56 92 Q54 128 36 146 Q36 160 100 160 Q164 160 164 146 Q146 128 144 92 Q140 40 100 40 Z" fill="url(#${id}g)" ${S}/>
<path d="M40 146 Q100 136 160 146" fill="none" stroke="${L}" stroke-width="4" stroke-linecap="round"/>
<path d="M74 66 Q66 82 66 110" fill="none" stroke="#fff" stroke-width="7" stroke-linecap="round" opacity=".7"/>
<circle cx="100" cy="168" r="14" fill="#ffc928" ${S}/>
<path d="M100 40 Q86 22 70 30 Q62 40 76 46 Z" fill="#ff4f5a" ${S4}/>
<path d="M100 40 Q114 22 130 30 Q138 40 124 46 Z" fill="#ff4f5a" ${S4}/>
<path d="M92 40 L80 66 M108 40 L120 66" stroke="#ff4f5a" stroke-width="9" stroke-linecap="round"/>
<path d="M92 40 L80 66 M108 40 L120 66" stroke="${L}" stroke-width="0"/>
<circle cx="100" cy="40" r="9" fill="#ff4f5a" ${S4}/>
<path d="M128 44 Q150 26 168 40 Q154 46 150 60 Q140 48 128 44 Z" fill="#3cc226" ${S4}/>
<circle cx="126" cy="50" r="6" fill="#ff4f5a" ${S4}/><circle cx="136" cy="56" r="5" fill="#ff4f5a" ${S4}/>
<path d="M30 70 Q22 80 30 90 M170 70 Q178 80 170 90" fill="none" stroke="#fff" stroke-width="5" stroke-linecap="round"/>
<path d="M18 62 Q6 80 18 98 M182 62 Q194 80 182 98" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".7"/>`;

const gingerbread = (id) => `
<defs><linearGradient id="${id}b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e59655"/><stop offset="1" stop-color="#b8611f"/></linearGradient></defs>
${shadow(100, 188, 56)}
<path d="M100 18 Q128 18 128 46 Q128 62 118 70 L150 72 Q170 74 168 92 Q166 106 146 104 L128 102 L132 134 L152 164 Q160 180 144 184 Q132 186 124 172 L100 144 L76 172 Q68 186 56 184 Q40 180 48 164 L68 134 L72 102 L54 104 Q34 106 32 92 Q30 74 50 72 L82 70 Q72 62 72 46 Q72 18 100 18 Z" fill="url(#${id}b)" ${S}/>
<path d="M44 82 l6 6 l6 -6 l6 6 M138 82 l6 6 l6 -6 l6 6 M56 170 l5 -6 l5 6 l5 -6 M129 170 l5 -6 l5 6 l5 -6" fill="none" stroke="#fff" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"/>
<ellipse cx="90" cy="42" rx="4.5" ry="5.5" fill="${L}"/><ellipse cx="110" cy="42" rx="4.5" ry="5.5" fill="${L}"/>
<circle cx="91.5" cy="40" r="1.6" fill="#fff"/><circle cx="111.5" cy="40" r="1.6" fill="#fff"/>
<path d="M88 54 Q100 64 112 54" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round"/>
<ellipse cx="80" cy="52" rx="5" ry="3" fill="#ff8fb0" opacity=".85"/><ellipse cx="120" cy="52" rx="5" ry="3" fill="#ff8fb0" opacity=".85"/>
<path d="M82 70 Q100 80 118 70 L114 82 Q100 88 86 82 Z" fill="#3cc226" ${S4}/>
<circle cx="100" cy="98" r="7" fill="#ff4f5a" ${S4}/><circle cx="100" cy="118" r="7" fill="#2a7de0" ${S4}/>
<path d="M84 26 Q90 22 96 22" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".6"/>
${sparkle(30, 40, 8)}${sparkle(172, 140, 8, '#ffe066')}`;

const stocking = (id) => `
${shadow(96, 188, 50)}
<rect x="96" y="22" width="40" height="34" rx="5" fill="#7a4dff" ${S4} transform="rotate(10 116 40)"/>
<path d="M116 20 L118 56" stroke="#ffe066" stroke-width="7" transform="rotate(10 116 40)"/>
<path d="M104 20 Q116 8 120 22 Q126 8 134 20" fill="none" stroke="#ffe066" stroke-width="5" stroke-linecap="round" transform="rotate(10 116 40)"/>
<path d="M64 52 L136 52 L136 118 Q136 128 146 136 Q164 150 156 170 Q148 188 124 182 L80 168 Q56 160 60 132 L64 104 Z" fill="#ff4f5a" ${S}/>
<path d="M100 118 Q118 112 128 124" fill="none" stroke="#fff" stroke-width="4" stroke-dasharray="1 9" stroke-linecap="round"/>
<path d="M76 74 L76 140" stroke="#fff" stroke-width="6" stroke-linecap="round" opacity=".45"/>
<path d="M126 158 Q146 152 152 170 Q146 182 126 178 Z" fill="#fff" ${S4}/>
<rect x="54" y="38" width="92" height="28" rx="12" fill="#fff" ${S}/>
<circle cx="70" cy="52" r="4" fill="#dbe9fb"/><circle cx="92" cy="48" r="3" fill="#dbe9fb"/><circle cx="116" cy="54" r="4" fill="#dbe9fb"/><circle cx="134" cy="48" r="3" fill="#dbe9fb"/>
<path d="M100 92 l5 10 l11 1.5 l-8 7.5 l2 11 l-10 -5 l-10 5 l2 -11 l-8 -7.5 l11 -1.5 Z" fill="#ffe066" ${S4}/>
${sparkle(36, 96, 9)}${sparkle(168, 92, 7, '#ffe066')}`;

const tree = (id) => `
<defs><linearGradient id="${id}t" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#6fdc6a"/><stop offset="1" stop-color="#2f9e44"/></linearGradient></defs>
${shadow(100, 190, 58)}
<rect x="88" y="160" width="24" height="24" rx="4" fill="#a0581f" ${S4}/>
<path d="M100 26 L150 96 L126 96 L162 148 Q164 162 148 164 L52 164 Q36 162 38 148 L74 96 L50 96 Z" fill="url(#${id}t)" ${S}/>
<path d="M58 92 Q100 108 142 92 M50 144 Q100 166 150 144" fill="none" stroke="#1f6b14" stroke-width="4" stroke-linecap="round" opacity=".5"/>
<path d="M66 82 Q100 102 128 74" fill="none" stroke="#ffe066" stroke-width="5" stroke-linecap="round"/>
<path d="M58 134 Q104 156 146 122" fill="none" stroke="#ffe066" stroke-width="5" stroke-linecap="round"/>
<circle cx="80" cy="110" r="8" fill="#ff4f5a" ${S4}/><circle cx="122" cy="106" r="8" fill="#2a7de0" ${S4}/>
<circle cx="100" cy="76" r="7" fill="#b48cff" ${S4}/><circle cx="70" cy="146" r="7" fill="#2a7de0" ${S4}/>
<circle cx="132" cy="146" r="8" fill="#ff4f5a" ${S4}/><circle cx="102" cy="128" r="7" fill="#ffc928" ${S4}/>
<circle cx="77.5" cy="107.5" r="2.4" fill="#fff"/><circle cx="119.5" cy="103.5" r="2.4" fill="#fff"/><circle cx="129.5" cy="143.5" r="2.4" fill="#fff"/>
<path d="M100 6 l7 14 l15 2 l-11 10.5 l3 15 l-14 -7.5 l-14 7.5 l3 -15 l-11 -10.5 l15 -2 Z" fill="#ffe066" ${S4}/>
<path d="M84 52 L72 72" stroke="#fff" stroke-width="5" stroke-linecap="round" opacity=".55"/>
${sparkle(30, 46, 11, '#ffe066')}${sparkle(170, 56, 9)}${sparkle(176, 122, 7, '#ffe066')}${sparkle(24, 118, 7)}`;

const reindeer = (id) => `
<defs><linearGradient id="${id}r" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#d98a4e"/><stop offset="1" stop-color="#a45a22"/></linearGradient>
<radialGradient id="${id}n" cx=".4" cy=".35" r=".7"><stop offset="0" stop-color="#ffb3a8"/><stop offset=".5" stop-color="#ff4f5a"/><stop offset="1" stop-color="#c0202c"/></radialGradient></defs>
${shadow(100, 190, 54)}
<path d="M70 66 L48 22 L60 24 L50 2 L76 34 L64 32 L80 60 Z" fill="#fff3a6" ${S4}/>
<path d="M130 66 L152 22 L140 24 L150 2 L124 34 L136 32 L120 60 Z" fill="#fff3a6" ${S4}/>
<path d="M56 80 Q30 70 30 92 Q40 100 60 96 Z" fill="url(#${id}r)" ${S4}/>
<path d="M144 80 Q170 70 170 92 Q160 100 140 96 Z" fill="url(#${id}r)" ${S4}/>
<path d="M100 50 Q146 50 146 100 Q146 132 128 150 Q116 166 100 166 Q84 166 72 150 Q54 132 54 100 Q54 50 100 50 Z" fill="url(#${id}r)" ${S}/>
<path d="M100 118 Q128 118 128 142 Q120 166 100 166 Q80 166 72 142 Q72 118 100 118 Z" fill="#f6dcc0" ${S4}/>
<ellipse cx="84" cy="96" rx="9" ry="11" fill="#fff" ${S4}/><ellipse cx="116" cy="96" rx="9" ry="11" fill="#fff" ${S4}/>
<circle cx="86" cy="98" r="5" fill="#173b66"/><circle cx="118" cy="98" r="5" fill="#173b66"/>
<circle cx="88" cy="95.5" r="1.8" fill="#fff"/><circle cx="120" cy="95.5" r="1.8" fill="#fff"/>
<circle cx="100" cy="126" r="22" fill="#ff4f5a" opacity=".22"/>
<circle cx="100" cy="126" r="13" fill="url(#${id}n)" ${S4}/>
<circle cx="96" cy="121" r="3.5" fill="#fff" opacity=".9"/>
<path d="M90 150 Q100 158 110 150" fill="none" stroke="${L}" stroke-width="3.5" stroke-linecap="round"/>
<ellipse cx="68" cy="122" rx="6" ry="3.5" fill="#ff8fb0" opacity=".75"/><ellipse cx="132" cy="122" rx="6" ry="3.5" fill="#ff8fb0" opacity=".75"/>
<path d="M76 62 Q86 56 96 56" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".5"/>
${sparkle(24, 40, 9, '#ffe066')}${sparkle(178, 44, 8, '#ffe066')}${sparkle(176, 150, 7)}`;

const santaTia = (id) => `
<defs><linearGradient id="${id}b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe066"/><stop offset=".6" stop-color="#ffc21a"/><stop offset="1" stop-color="#ff9f0a"/></linearGradient></defs>
${shadow(100, 190, 58)}
<path d="M24 120 Q6 104 14 84" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/>
<circle cx="14" cy="80" r="9" fill="#ffc21a" ${S4}/>
<rect x="70" y="166" width="22" height="20" rx="9" fill="#ff9f0a" ${S4}/><rect x="108" y="166" width="22" height="20" rx="9" fill="#ff9f0a" ${S4}/>
<rect x="34" y="70" width="132" height="104" rx="36" fill="url(#${id}b)" ${S}/>
<rect x="50" y="82" width="52" height="13" rx="6.5" fill="#fff" opacity=".6"/>
<path d="M58 136 Q60 176 100 178 Q140 176 142 136 Q122 146 100 140 Q78 146 58 136 Z" fill="#fff" ${S4}/>
<path d="M82 136 Q100 126 118 136 Q100 142 82 136 Z" fill="#fff" ${S4}/>
<ellipse cx="78" cy="112" rx="11" ry="13" fill="#fff" ${S4}/><ellipse cx="122" cy="112" rx="11" ry="13" fill="#fff" ${S4}/>
<circle cx="80" cy="114" r="6" fill="#173b66"/><circle cx="124" cy="114" r="6" fill="#173b66"/>
<circle cx="82.5" cy="111" r="2.2" fill="#fff"/><circle cx="126.5" cy="111" r="2.2" fill="#fff"/>
<ellipse cx="58" cy="128" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/><ellipse cx="142" cy="128" rx="7" ry="4.5" fill="#ff6f91" opacity=".65"/>
<path d="M90 140 Q100 152 110 140 Z" fill="#ff6f6f" ${S4}/>
<path d="M40 74 Q46 20 102 16 Q150 14 170 52 Q178 70 164 76 Z" fill="#ff4f5a" ${S}/>
<path d="M102 16 Q150 14 170 52" fill="none" stroke="#fff" stroke-width="0"/>
<path d="M60 52 Q74 32 96 28" fill="none" stroke="#fff" stroke-width="5" stroke-linecap="round" opacity=".55"/>
<rect x="30" y="64" width="144" height="22" rx="11" fill="#fff" ${S}/>
<circle cx="172" cy="56" r="13" fill="#fff" ${S4}/>
<path d="M114 4 L100 30 H112 L104 48 L126 20 H114 L122 4 Z" fill="#fff3a6" ${S4}/>
<rect x="138" y="118" width="48" height="44" rx="6" fill="#2a7de0" ${S4}/>
<path d="M162 118 L162 162 M138 136 L186 136" stroke="#ffe066" stroke-width="7"/>
<path d="M162 118 Q150 102 144 110 Q144 118 162 118 Q174 102 180 110 Q180 118 162 118 Z" fill="#ffe066" ${S4}/>
<path d="M176 134 Q190 116 184 104" fill="none" stroke="${L}" stroke-width="6" stroke-linecap="round"/>
<circle cx="184" cy="100" r="9" fill="#ffc21a" ${S4}/>
${sparkle(20, 30, 11, '#ffe066')}${sparkle(184, 186, 8, '#ffe066')}${sparkle(16, 168, 8)}`;

/** Bộ 8 thẻ Noel 2026. rarity: common | rare | ultra. Tỉ lệ theo đặc tả #173. */
export const NOEL_CARDS = [
  { id: 'noel26_snowman', vi: 'Người tuyết tí hon', en: 'Tiny Snowman', rarity: 'common', rate: '16,3%', art: snowman },
  { id: 'noel26_candy_cane', vi: 'Kẹo gậy sọc', en: 'Candy Cane', rarity: 'common', rate: '16,3%', art: candyCane },
  { id: 'noel26_jingle_bell', vi: 'Chuông leng keng', en: 'Jingle Bell', rarity: 'common', rate: '16,3%', art: bell },
  { id: 'noel26_gingerbread', vi: 'Bánh gừng vui vẻ', en: 'Gingerbread Pal', rarity: 'common', rate: '16,3%', art: gingerbread },
  { id: 'noel26_stocking', vi: 'Tất quà đỏ', en: 'Gift Stocking', rarity: 'common', rate: '16,3%', art: stocking },
  { id: 'noel26_twinkle_tree', vi: 'Cây thông lấp lánh', en: 'Twinkle Tree', rarity: 'rare', rate: '8,5%', art: tree },
  { id: 'noel26_reindeer', vi: 'Tuần lộc Tia Chớp', en: 'Lightning Reindeer', rarity: 'rare', rate: '8,5%', art: reindeer },
  { id: 'noel26_santa_tia', vi: 'Tia Chớp Noel', en: 'Santa Lightning', rarity: 'ultra', rate: '1,5%', art: santaTia },
];

let uid = 0;
export function cardArtSvg(card, { size = '100%', cls = '' } = {}) {
  const id = `${card.id}_${uid++}`;
  return `<svg class="${cls}" viewBox="0 0 200 200" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible">${card.art(id)}</svg>`;
}

/** Mặt sau thẻ (vector trong app, dùng chung cho mọi sự kiện, đổi màu theo màu nhấn sự kiện). */
export function cardBackSvg(accent = '#ff4f5a', dark = '#8a1a22') {
  const id = `back_${uid++}`;
  return `<svg viewBox="0 0 120 160" width="100%" height="100%" preserveAspectRatio="none" aria-hidden="true" style="display:block">
<defs><pattern id="${id}p" width="20" height="20" patternUnits="userSpaceOnUse" patternTransform="rotate(45)"><rect width="20" height="20" fill="${accent}"/><rect width="10" height="20" fill="#ffffff22"/></pattern></defs>
<rect width="120" height="160" fill="url(#${id}p)"/>
<rect x="9" y="9" width="102" height="142" rx="10" fill="none" stroke="#fff" stroke-width="3" stroke-dasharray="6 5" opacity=".8"/>
<circle cx="60" cy="80" r="30" fill="#fff" stroke="${dark}" stroke-width="4"/>
<g stroke="#2a7de0" stroke-width="3.5" stroke-linecap="round" opacity=".35"><path d="M60 56 V104 M39 68 L81 92 M81 68 L39 92"/></g>
<path d="M64 58 L50 82 H60 L54 102 L72 76 H62 L68 58 Z" fill="#ffd23f" stroke="${L}" stroke-width="3.5" stroke-linejoin="round"/>
</svg>`;
}

/** Khung avatar "Noel 2026": vòng lá nhựa ruồi hai lớp, viền vàng hạt châu, tuyết có nhũ băng, quả châu treo,
 * kẹo gậy, ngôi sao toả sáng, xe trượt tuyết đỏ "NOEL 2026" ở đáy giữa hai chuông. 512×512, lỗ tròn giữa (mép trong ~178/512). */
export function noelFrameSvg(size = 512) {
  const C = 256;
  const pt = (deg, r) => [C + Math.sin((deg * Math.PI) / 180) * r, C - Math.cos((deg * Math.PI) / 180) * r];
  const f = (n) => n.toFixed(1);
  const holly = 'M0 -30 L6 -22 L14 -21 L10 -12 L17 -6 L11 1 L15 10 L7 12 L5 21 L0 30 L-5 21 L-7 12 L-15 10 L-11 1 L-17 -6 L-10 -12 L-14 -21 L-6 -22 Z';
  const leaf = (deg, r, tilt, light, s = 1) => {
    const [x, y] = pt(deg, r);
    const vein = light ? '#1f7a2a' : '#0f5a1f';
    return `<g transform="translate(${f(x)} ${f(y)}) rotate(${f(deg + tilt)}) scale(${s})"><path d="${holly}" fill="url(#${light ? 'nfLeafL' : 'nfLeafD'})" stroke="${L}" stroke-width="4.5" stroke-linejoin="round"/><path d="M0 -24 L0 24" stroke="${vein}" stroke-width="2.6" stroke-linecap="round"/><path d="M0 -8 L6 -13 M0 4 L-6 -1 M0 14 L5 10" stroke="${vein}" stroke-width="2" stroke-linecap="round" opacity=".7"/><path d="M-4 -18 Q-6 -8 -5 4" stroke="#fff" stroke-width="2.6" stroke-linecap="round" fill="none" opacity="${light ? '.55' : '.3'}"/></g>`;
  };
  // lá: lớp sau tối, lớp trước sáng; chừa đỉnh (tuyết) và đáy (dải chữ)
  let back = '', front = '';
  for (let d = -130; d <= 130; d += 12) back += leaf(d + 180, 224, 62, false, 1.05);
  for (let d = -124; d <= 124; d += 12) front += leaf(d + 180, 208, -58, true, 0.92);
  const berries = (deg) => {
    const [x, y] = pt(deg, 216);
    return `<g transform="translate(${f(x)} ${f(y)})">${[[-8, 2, 9], [7, 4, 8.5], [0, -8, 8]].map(([dx, dy, r]) =>
      `<circle cx="${dx}" cy="${dy}" r="${r}" fill="url(#nfBerry)" stroke="${L}" stroke-width="3.5"/><circle cx="${f(dx - r * 0.35)}" cy="${f(dy - r * 0.35)}" r="${f(r * 0.3)}" fill="#fff" opacity=".9"/>`).join('')}</g>`;
  };
  const bauble = (deg, color, dark) => {
    const [x, y] = pt(deg, 240);
    return `<g transform="translate(${f(x)} ${f(y)})"><path d="M0 -26 L0 -14" stroke="${L}" stroke-width="3"/><rect x="-6" y="-17" width="12" height="8" rx="2" fill="url(#nfGold)" stroke="${L}" stroke-width="3"/><circle cx="0" cy="2" r="13" fill="${color}" stroke="${L}" stroke-width="4"/><path d="M-11 0 Q0 6 11 0" stroke="${dark}" stroke-width="2.5" fill="none"/><path d="M-9 6 Q0 11 9 6" stroke="#fff" stroke-width="2" fill="none" opacity=".6"/><circle cx="-5" cy="-3" r="3.4" fill="#fff" opacity=".9"/></g>`;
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
  const lumpAt = [-52, -40, -27, -14, 14, 27, 40, 52];
  const lumps = lumpAt.map((d, i) => { const [x, y] = pt(d, 234); return `<circle cx="${f(x)}" cy="${f(y)}" r="${i % 2 ? 15 : 18}" fill="#fff" stroke="${L}" stroke-width="5"/>`; }).join('');
  const lumpsFill = lumpAt.map((d, i) => { const [x, y] = pt(d, 234); return `<circle cx="${f(x)}" cy="${f(y)}" r="${(i % 2 ? 15 : 18) - 2.5}" fill="#fff"/>`; }).join('');
  const icicles = [-46, -34, -20, 20, 34, 46].map((d, i) => {
    const [xt, yt] = pt(d, 186 + (i % 2 ? 4 : 0));
    const [xl, yl] = pt(d - 3, 199), [xr, yr] = pt(d + 3, 199);
    return `<path d="M${f(xl)} ${f(yl)} L${f(xt)} ${f(yt)} L${f(xr)} ${f(yr)} Z" fill="#dff3ff" stroke="${L}" stroke-width="3" stroke-linejoin="round"/>`;
  }).join('');
  const glints = [[96, 70, 9], [416, 80, 8], [30, 252, 8], [482, 236, 9], [64, 392, 7], [450, 396, 7]].map(([x, y, r]) => sparkle(x, y, r, '#fff')).join('');
  const cane = (x, y, rot, sc) => {
    const p = 'M0 46 L0 -10 Q0 -30 18 -30 Q36 -30 36 -12';
    return `<g transform="translate(${x} ${y}) rotate(${rot}) scale(${sc} ${Math.abs(sc)})"><path d="${p}" fill="none" stroke="${L}" stroke-width="17" stroke-linecap="round"/><path d="${p}" fill="none" stroke="#fff" stroke-width="10" stroke-linecap="round"/><path d="${p}" fill="none" stroke="#ff4f5a" stroke-width="10" stroke-dasharray="6 7"/></g>`;
  };
  const bell = (x, rot) => `<g transform="translate(${x} 408) rotate(${rot})"><path d="M0 -28 Q-25 -28 -27 4 Q-27 20 -38 29 Q-38 38 0 38 Q38 38 38 29 Q27 20 27 4 Q25 -28 0 -28 Z" fill="url(#nfGold)" stroke="${L}" stroke-width="5" stroke-linejoin="round"/><path d="M-30 30 Q0 24 30 30" stroke="#a36b00" stroke-width="3" fill="none"/><path d="M-20 -6 Q0 -2 20 -6" stroke="#a36b00" stroke-width="2.5" fill="none" opacity=".6"/><circle cx="0" cy="42" r="8" fill="#ffc928" stroke="${L}" stroke-width="4"/><path d="M-13 -15 Q-17 -2 -17 13" stroke="#fff" stroke-width="5" stroke-linecap="round" fill="none" opacity=".75"/><circle cx="0" cy="-30" r="6" fill="#ff4f5a" stroke="${L}" stroke-width="3.5"/></g>`;
  const [s1x, s1y] = pt(-44, 230), [s2x, s2y] = pt(-6, 230), [s3x, s3y] = pt(6, 230), [s4x, s4y] = pt(44, 230);
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="${size}" height="${size}" aria-hidden="true" style="display:block;overflow:visible">
<defs>
<linearGradient id="nfGold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff6c2"/><stop offset=".45" stop-color="#ffc928"/><stop offset="1" stop-color="#d98a00"/></linearGradient>
<linearGradient id="nfRing" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff3a6"/><stop offset=".5" stop-color="#f0b400"/><stop offset="1" stop-color="#ffe066"/></linearGradient>
<linearGradient id="nfRed" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff8a7a"/><stop offset=".55" stop-color="#ff4f5a"/><stop offset="1" stop-color="#d42a38"/></linearGradient>
<linearGradient id="nfLeafL" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#9cf08f"/><stop offset=".5" stop-color="#3cc226"/><stop offset="1" stop-color="#27962f"/></linearGradient>
<linearGradient id="nfLeafD" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4fc64a"/><stop offset="1" stop-color="#1f7a2a"/></linearGradient>
<radialGradient id="nfBerry" cx=".35" cy=".3" r=".75"><stop offset="0" stop-color="#ffb3a8"/><stop offset=".45" stop-color="#ff3b4a"/><stop offset="1" stop-color="#b0182a"/></radialGradient>
<linearGradient id="nfDeer" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#d98a4e"/><stop offset="1" stop-color="#a45a22"/></linearGradient>
<radialGradient id="nfHalo" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#fff5b0"/><stop offset=".6" stop-color="#ffe066" stop-opacity=".5"/><stop offset="1" stop-color="#ffe066" stop-opacity="0"/></radialGradient>
</defs>
<circle cx="256" cy="256" r="212" fill="none" stroke="${L}" stroke-width="54"/>
<circle cx="256" cy="256" r="212" fill="none" stroke="#1f7a2a" stroke-width="44"/>
<circle cx="256" cy="256" r="226" fill="none" stroke="#2f9e44" stroke-width="10" opacity=".8"/>
${back}
${front}
<circle cx="256" cy="256" r="186" fill="none" stroke="${L}" stroke-width="16"/>
<circle cx="256" cy="256" r="186" fill="none" stroke="url(#nfRing)" stroke-width="9"/>
${beads}
${lights}
${[84, 276, 150, 210, 120, 240].map(berries).join('')}
${bauble(114, '#2a7de0', '#0d3a7a')}${bauble(246, '#7a4dff', '#3a1a8a')}${bauble(278, '#ff4f5a', '#8a1a22')}${bauble(82, '#3cc226', '#1f6b14')}
<path d="${arc(222, -58, 58)}" fill="none" stroke="${L}" stroke-width="44" stroke-linecap="round"/>
${lumps}
<path d="${arc(222, -58, 58)}" fill="none" stroke="#fff" stroke-width="34" stroke-linecap="round"/>
${lumpsFill}
<path d="M${f(s1x)} ${f(s1y)} A230 230 0 0 1 ${f(s2x)} ${f(s2y)} M${f(s3x)} ${f(s3y)} A230 230 0 0 1 ${f(s4x)} ${f(s4y)}" fill="none" stroke="#dbe9fb" stroke-width="5" stroke-linecap="round"/>
${icicles}
<g transform="translate(0 -7)">
<circle cx="256" cy="48" r="64" fill="url(#nfHalo)"/>
<g stroke="#ffe066" stroke-width="5" stroke-linecap="round"><path d="M210 20 L218 28 M302 20 L294 28 M198 56 H210 M314 56 H302"/></g>
<path d="M256 10 l15 30 l33 5 l-24 23 l6 33 l-30 -16 l-30 16 l6 -33 l-24 -23 l33 -5 Z" fill="url(#nfGold)" stroke="${L}" stroke-width="6" stroke-linejoin="round"/>
<path d="M256 32 l7 14 l15 2 l-11 10 l3 15 l-14 -7 l-14 7 l3 -15 l-11 -10 l15 -2 Z" fill="#fff3a6" opacity=".8"/>
<path d="M244 40 l-7 13" stroke="#fff" stroke-width="5" stroke-linecap="round"/>
</g>
${cane(30, 318, -18, 0.62)}${cane(482, 318, 18, -0.62)}
${bell(98, 22)}${bell(414, -22)}
<path d="M182 492 V504 M318 492 V504" stroke="${L}" stroke-width="10" stroke-linecap="round"/><path d="M182 492 V504 M318 492 V504" stroke="url(#nfGold)" stroke-width="5" stroke-linecap="round"/>
<path d="M146 474 Q126 505 160 505 L348 505 Q374 505 380 488" fill="none" stroke="${L}" stroke-width="11" stroke-linecap="round"/>
<path d="M146 474 Q126 505 160 505 L348 505 Q374 505 380 488" fill="none" stroke="url(#nfGold)" stroke-width="5.5" stroke-linecap="round"/>
<path d="M162 438 Q144 438 144 456 Q148 494 186 494 L328 494 Q356 494 358 466 L360 410 Q360 396 346 396 Q332 396 332 410 L332 438 Z" fill="url(#nfRed)" stroke="${L}" stroke-width="6" stroke-linejoin="round"/>
<path d="M346 406 V430" stroke="#fff" stroke-width="5" stroke-linecap="round" opacity=".55"/>
<path d="M152 486 Q220 490 354 484" fill="none" stroke="url(#nfGold)" stroke-width="5" stroke-linecap="round"/>
<path d="M150 458 Q128 456 128 436 Q128 418 145 418 Q158 418 158 431 Q158 440 148 440" fill="none" stroke="${L}" stroke-width="11" stroke-linecap="round"/>
<path d="M150 458 Q128 456 128 436 Q128 418 145 418 Q158 418 158 431 Q158 440 148 440" fill="none" stroke="url(#nfGold)" stroke-width="5.5" stroke-linecap="round"/>
<text x="242" y="476" text-anchor="middle" font-family="'Baloo 2',system-ui,sans-serif" font-weight="800" font-size="34" fill="#fff" stroke="#8a1a22" stroke-width="8" stroke-linejoin="round" paint-order="stroke" letter-spacing=".5">NOEL 2026</text>
${glints}
</svg>`;
}

/** Hình banner sự kiện (nền, không chữ; app tự vẽ tiêu đề, tiến độ, đếm ngược). 2:1, chủ thể ở nửa phải. */
export function noelBannerSvg(w = '100%', h = '100%') {
  const flakes = [[80, 90, 10], [210, 200, 7], [330, 70, 8], [470, 170, 6], [560, 60, 9], [140, 300, 6], [400, 290, 7], [620, 240, 5], [1120, 80, 8], [960, 50, 6], [700, 120, 7]]
    .map(([x, y, r]) => `<g transform="translate(${x} ${y})" stroke="#fff" stroke-width="${r / 2.6}" stroke-linecap="round" opacity=".9"><path d="M0 -${r} V${r} M-${r * 0.87} -${r / 2} L${r * 0.87} ${r / 2} M${r * 0.87} -${r / 2} L-${r * 0.87} ${r / 2}"/></g>`).join('');
  const bulbs = Array.from({ length: 16 }, (_, i) => {
    const x = 20 + i * 76, y = 26 + Math.sin((i / 15) * Math.PI) * 34 + (i % 2) * 4;
    const c = ['#ffe066', '#ff4f5a', '#6ab8ff', '#8cf35c'][i % 4];
    return `<rect x="${x - 2}" y="${y - 10}" width="12" height="9" rx="2" fill="#173b66"/><ellipse cx="${x + 4}" cy="${y + 8}" rx="10" ry="14" fill="${c}" stroke="${L}" stroke-width="4"/><ellipse cx="${x + 1}" cy="${y + 3}" rx="3" ry="5" fill="#fff" opacity=".7"/>`;
  }).join('');
  const pine = (x, y, s) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-8" y="60" width="16" height="22" fill="#a0581f" stroke="${L}" stroke-width="5"/><path d="M0 -70 L40 -10 L22 -10 L56 44 Q58 62 40 62 L-40 62 Q-58 62 -56 44 L-22 -10 L-40 -10 Z" fill="#3cc226" stroke="${L}" stroke-width="6" stroke-linejoin="round"/><path d="M-30 -14 Q0 -2 30 -14 L20 -30 Q0 -22 -20 -30 Z M-44 40 Q0 58 44 40 L34 22 Q0 36 -34 22 Z" fill="#fff" stroke="${L}" stroke-width="4" stroke-linejoin="round"/></g>`;
  const gift = (x, y, w2, h2, c, r = '#ffe066') => `<g transform="translate(${x} ${y})"><rect x="0" y="0" width="${w2}" height="${h2}" rx="8" fill="${c}" stroke="${L}" stroke-width="6"/><rect x="${w2 / 2 - 8}" y="0" width="16" height="${h2}" fill="${r}"/><rect x="0" y="${h2 * 0.32}" width="${w2}" height="14" fill="${r}"/><rect x="0" y="0" width="${w2}" height="${h2}" rx="8" fill="none" stroke="${L}" stroke-width="6"/><path d="M${w2 / 2} 0 Q${w2 / 2 - 34} -30 ${w2 / 2 - 30} -6 Q${w2 / 2 - 24} 4 ${w2 / 2} 0 Q${w2 / 2 + 34} -30 ${w2 / 2 + 30} -6 Q${w2 / 2 + 24} 4 ${w2 / 2} 0 Z" fill="${r}" stroke="${L}" stroke-width="5" stroke-linejoin="round"/></g>`;
  const tia = NOEL_CARDS[7].art('banner_tia');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 600" width="${w}" height="${h}" preserveAspectRatio="xMidYMid slice" aria-hidden="true" style="display:block">
<defs>
<linearGradient id="nbSky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#4fc8ff"/><stop offset=".6" stop-color="#7ad8ff"/><stop offset="1" stop-color="#c4f0ff"/></linearGradient>
<radialGradient id="nbGlow" cx=".72" cy=".5" r=".5"><stop offset="0" stop-color="#fff5b0" stop-opacity=".9"/><stop offset="1" stop-color="#fff5b0" stop-opacity="0"/></radialGradient>
</defs>
<rect width="1200" height="600" fill="url(#nbSky)"/>
<rect width="1200" height="600" fill="url(#nbGlow)"/>
<g opacity=".35">${Array.from({ length: 18 }, (_, i) => `<path d="M860 300 L${860 + Math.cos(i / 18 * Math.PI * 2) * 900} ${300 + Math.sin(i / 18 * Math.PI * 2) * 900} L${860 + Math.cos((i + 0.5) / 18 * Math.PI * 2) * 900} ${300 + Math.sin((i + 0.5) / 18 * Math.PI * 2) * 900} Z" fill="#fff"/>`).join('')}</g>
<path d="M0 40 Q300 110 600 60 Q900 10 1200 70" fill="none" stroke="#173b66" stroke-width="4"/>
${bulbs}
${flakes}
<path d="M-40 600 L-40 470 Q200 380 470 460 Q700 520 900 430 Q1080 360 1240 420 L1240 600 Z" fill="#eaf6ff" stroke="${L}" stroke-width="6"/>
<path d="M-40 600 L-40 530 Q260 470 560 530 Q860 590 1240 500 L1240 600 Z" fill="#fff" stroke="${L}" stroke-width="6"/>
<path d="M60 488 Q200 446 330 460" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round"/>
${pine(620, 400, 1)}${pine(1130, 360, 1.15)}${pine(520, 452, 0.7)}
${gift(640, 470, 92, 74, '#7a4dff')}${gift(1030, 486, 80, 62, '#2a7de0', '#ff8a7a')}${gift(740, 500, 70, 56, '#ff4f5a')}
<g transform="translate(700 70) scale(2.05)">${tia}</g>
</svg>`;
}
