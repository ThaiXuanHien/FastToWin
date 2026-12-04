// Âm thanh Vòng quay may mắn (#189): tổng hợp hoàn toàn bằng code (không dùng âm thanh của bên thứ ba).
// Dùng chung cho: node (xuất WAV vào docs/design/lucky-wheel/sounds/) và trang thử preview-sound.html (WebAudio).
// Mỗi hàm trả về Float32Array mẫu mono ở tần số lấy mẫu sr, biên độ trong [-1, 1].

export const SOUND_RATE = 22050;

function rng(seed) {
  let s = seed >>> 0;
  return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 4294967296) * 2 - 1;
}
const env = (t, a, d) => (t < a ? t / a : Math.exp(-(t - a) / d));
const note = (n) => 440 * Math.pow(2, (n - 69) / 12);

/** Tiếng "tách" khi kim lướt qua vạch giữa hai ô: 25 ms, gỗ + kim loại nhẹ. */
export function tick(sr = SOUND_RATE, { pitch = 1 } = {}) {
  const n = Math.round(sr * 0.025), out = new Float32Array(n), r = rng(7);
  let lp = 0;
  for (let i = 0; i < n; i++) {
    const t = i / sr;
    lp += 0.35 * (r() - lp);
    const body = Math.sin(2 * Math.PI * 1650 * pitch * t) * Math.exp(-t / 0.006);
    const knock = Math.sin(2 * Math.PI * 420 * pitch * t) * Math.exp(-t / 0.009);
    out[i] = 0.55 * body + 0.35 * knock + 0.35 * lp * Math.exp(-t / 0.003);
  }
  return out;
}

function tones(sr, dur, parts) {
  const n = Math.round(sr * dur), out = new Float32Array(n);
  for (const p of parts) {
    const f = note(p.n), s0 = Math.round(p.at * sr), len = Math.round((p.len ?? 0.5) * sr);
    for (let i = 0; i < len && s0 + i < n; i++) {
      const t = i / sr;
      const vib = p.vib ? 1 + 0.004 * Math.sin(2 * Math.PI * 5.5 * t) : 1;
      const ph = 2 * Math.PI * f * vib * t;
      // tam giác mềm + bồi âm chuông
      const tri = (2 / Math.PI) * Math.asin(Math.sin(ph));
      const bell = Math.sin(ph * 2.01) * 0.25 + Math.sin(ph * 3.98) * 0.08;
      out[s0 + i] += (p.v ?? 0.3) * env(t, 0.006, p.d ?? 0.18) * (tri * 0.8 + bell);
    }
  }
  return out;
}

/** Trúng thưởng thường: 4 nốt đi lên (Đô trưởng) + lấp lánh, ~0,8 s. */
export function win(sr = SOUND_RATE) {
  return tones(sr, 0.85, [
    { n: 72, at: 0.0, len: 0.3, d: 0.12 }, { n: 76, at: 0.08, len: 0.3, d: 0.12 },
    { n: 79, at: 0.16, len: 0.3, d: 0.12 }, { n: 84, at: 0.24, len: 0.6, d: 0.22, v: 0.34 },
    { n: 91, at: 0.32, len: 0.4, d: 0.1, v: 0.1 }, { n: 96, at: 0.4, len: 0.4, d: 0.1, v: 0.08 },
  ]);
}

/** Nốt hộp nhạc: sin + bồi âm bậc 2 và 3 tắt nhanh, đuôi ngân dài. */
function musicBoxNote(out, sr, at, n, v, d = 0.5) {
  const f = note(n), s0 = Math.round(at * sr), m = Math.round(Math.min(1.4, d * 4) * sr);
  for (let i = 0; i < m && s0 + i < out.length; i++) {
    const t = i / sr, a = Math.min(1, t / 0.003) * Math.exp(-t / d);
    out[s0 + i] += v * a * (Math.sin(2 * Math.PI * f * t) + 0.3 * Math.sin(4 * Math.PI * f * t) * Math.exp(-t / 0.12) + 0.12 * Math.sin(6 * Math.PI * f * t) * Math.exp(-t / 0.05));
  }
}
/** Nốt 8-bit: sóng vuông độ rộng 25%, có thể rung khi ngân. */
function chipNote(out, sr, at, n, len, v, vib = false) {
  const f = note(n), s0 = Math.round(at * sr), m = Math.round(len * sr);
  let ph = 0;
  for (let i = 0; i < m && s0 + i < out.length; i++) {
    const t = i / sr;
    ph += (f * (vib && t > 0.12 ? 1 + 0.012 * Math.sin(2 * Math.PI * 6 * t) : 1)) / sr;
    const sq = (ph % 1) < 0.25 ? 1 : -0.33;
    const a = Math.min(1, t / 0.004) * (t > len - 0.03 ? Math.max(0, (len - t) / 0.03) : 1) * (len > 0.3 ? Math.exp(-t / 1.2) : 1);
    out[s0 + i] += v * a * sq;
  }
}
/** Tiếng đồng xu "ting": hai tần số cao không hoà âm, tắt nhanh. */
function coinDing(out, sr, at, n, v, d = 0.16) {
  const f = note(n), s0 = Math.round(at * sr), m = Math.round(d * 5 * sr);
  for (let i = 0; i < m && s0 + i < out.length; i++) {
    const t = i / sr, a = Math.min(1, t / 0.002) * Math.exp(-t / d);
    out[s0 + i] += v * a * (Math.sin(2 * Math.PI * f * t) + 0.6 * Math.sin(2 * Math.PI * f * 1.5 * t) * (t < 0.06 ? 1 : Math.exp(-(t - 0.06) / 0.05)));
  }
}

/** May Mắn A · Hộp nhạc (~2 s): giai điệu ngũ cung vui, trong trẻo, một nhạc cụ. */
export function jackpotMusicBox(sr = SOUND_RATE) {
  const out = new Float32Array(Math.round(sr * 2.2));
  const mel = [[0, 88], [0.13, 91], [0.26, 93], [0.39, 96], [0.58, 93], [0.71, 96], [0.84, 100, 0.9]];
  mel.forEach(([at, n, d]) => musicBoxNote(out, sr, at, n, 0.3, d ?? 0.45));
  [[0.84, 84], [0.84, 79], [0.84, 76]].forEach(([at, n]) => musicBoxNote(out, sr, at, n, 0.16, 0.9));
  [[0, 72], [0.39, 76], [0.58, 77]].forEach(([at, n]) => musicBoxNote(out, sr, at, n, 0.12, 0.5));
  return out;
}

/** May Mắn B · 8-bit (~1,8 s): rải hợp âm thật nhanh rồi "đa-đa-đaaa" kiểu game điện tử. */
export function jackpotChiptune(sr = SOUND_RATE) {
  const out = new Float32Array(Math.round(sr * 1.85));
  [72, 76, 79, 84, 88, 91].forEach((n, i) => chipNote(out, sr, i * 0.05, n, 0.05, 0.16));
  chipNote(out, sr, 0.36, 91, 0.12, 0.18); chipNote(out, sr, 0.5, 91, 0.12, 0.18);
  chipNote(out, sr, 0.64, 96, 1.1, 0.2, true);
  chipNote(out, sr, 0.36, 67, 0.12, 0.1); chipNote(out, sr, 0.5, 67, 0.12, 0.1);
  chipNote(out, sr, 0.64, 72, 1.1, 0.1);
  return out;
}

/** May Mắn C · Mưa xu (~1,9 s): đồng xu rơi leng keng dồn dập rồi một tiếng "ting" lớn. */
export function jackpotCoins(sr = SOUND_RATE) {
  const out = new Float32Array(Math.round(sr * 1.9));
  const pitches = [95, 98, 96, 100, 97, 99, 101, 98, 100, 103, 101, 104];
  let at = 0;
  pitches.forEach((n, i) => { coinDing(out, sr, at, n, 0.2, 0.09); at += Math.max(0.045, 0.11 - i * 0.006); });
  [96, 100, 103].forEach((n) => coinDing(out, sr, at + 0.05, n, 0.22, 0.32));
  return out;
}

/**
 * Lịch tiếng tách cho một lượt quay: vòng quay chậm dần theo easeOutCubic trong `durationMs`,
 * mỗi lần kim qua vạch giữa hai ô (45°) phát một tiếng. Bỏ tiếng nếu cách tiếng trước < 35 ms
 * (đầu lượt quay quá nhanh) để không thành tiếng rè.
 */
export function tickSchedule(totalDegrees, durationMs = 3000, segment = 45, minGapMs = 35) {
  const ease = (x) => 1 - Math.pow(1 - x, 3);
  const times = [];
  let next = segment / 2, last = -Infinity;
  for (let ms = 0; ms <= durationMs; ms += 2) {
    const deg = ease(ms / durationMs) * totalDegrees;
    while (deg >= next) {
      if (ms - last >= minGapMs) { times.push(ms); last = ms; }
      next += segment;
    }
  }
  return times;
}

/** PCM 16-bit mono WAV. */
export function toWav(samples, sr = SOUND_RATE, gain = 0.9) {
  const n = samples.length, buf = new ArrayBuffer(44 + n * 2), v = new DataView(buf);
  const w = (o, s) => [...s].forEach((c, i) => v.setUint8(o + i, c.charCodeAt(0)));
  w(0, 'RIFF'); v.setUint32(4, 36 + n * 2, true); w(8, 'WAVE'); w(12, 'fmt ');
  v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true);
  v.setUint32(24, sr, true); v.setUint32(28, sr * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true);
  w(36, 'data'); v.setUint32(40, n * 2, true);
  let peak = 0;
  for (const x of samples) peak = Math.max(peak, Math.abs(x));
  const k = peak > 0 ? gain / peak : 0;
  for (let i = 0; i < n; i++) {
    const fade = Math.min(1, (n - i) / (sr * 0.005)); // tránh tiếng "bụp" ở cuối
    v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, samples[i] * k * fade)) * 32767, true);
  }
  return new Uint8Array(buf);
}

export const SOUNDS = { spin_tick: tick, win, jackpot_a: jackpotMusicBox, jackpot_b: jackpotChiptune, jackpot_c: jackpotCoins };
/** Độ lớn tương đối (đỉnh sau chuẩn hoá): tiếng tách nhỏ để không át nhạc. */
export const SOUND_GAIN = { spin_tick: 0.45, win: 0.8, jackpot_a: 0.9, jackpot_b: 0.75, jackpot_c: 0.85 };
/** Các bản nhạc May Mắn để chủ dự án chọn một. */
export const JACKPOT_OPTIONS = [['jackpot_a', 'A · Hộp nhạc', 'giai điệu ngũ cung trong trẻo, 2 s'], ['jackpot_b', 'B · 8-bit', 'rải hợp âm nhanh rồi đa-đa-đaaa kiểu game điện tử, 1,8 s'], ['jackpot_c', 'C · Mưa xu', 'đồng xu rơi leng keng dồn dập rồi ting lớn, 1,9 s']];
