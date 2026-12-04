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

/** Một nốt kèn đồng: hoà âm 1–7, bồi âm cao tắt nhanh hơn (tiếng "sáng" lúc đầu, tròn dần), rung nhẹ khi ngân. */
function brass(out, sr, at, n, len, v) {
  const f = note(n), s0 = Math.round(at * sr), m = Math.round(len * sr);
  for (let i = 0; i < m && s0 + i < out.length; i++) {
    const t = i / sr;
    const a = Math.min(1, t / 0.018) * (t > len - 0.06 ? Math.max(0, (len - t) / 0.06) : 1);
    const vib = 1 + (t > 0.18 ? 0.005 * Math.sin(2 * Math.PI * 5.2 * t) : 0);
    let x = 0;
    for (let h = 1; h <= 7; h++) x += Math.sin(2 * Math.PI * f * h * vib * t) * Math.exp(-t * (h - 1) * 1.6) / h;
    out[s0 + i] += v * a * x;
  }
}
/** Chuông lấp lánh: sóng sin + bồi âm không hoà âm, tắt nhanh. */
function bell(out, sr, at, n, v) {
  const f = note(n), s0 = Math.round(at * sr), m = Math.round(0.7 * sr);
  for (let i = 0; i < m && s0 + i < out.length; i++) {
    const t = i / sr;
    out[s0 + i] += v * Math.exp(-t / 0.22) * (Math.sin(2 * Math.PI * f * t) + 0.35 * Math.sin(2 * Math.PI * f * 2.76 * t) * Math.exp(-t / 0.08));
  }
}

/**
 * Trúng May Mắn (~2 s): kèn đồng "ta-ta-ta-taaa" (Sol–Đô–Mi–Sol → Đô cao ngân) trên nền hợp âm Đô trưởng,
 * chuông lấp lánh rơi xuống và một lớp "xèo" nhẹ như mưa vàng.
 */
export function jackpot(sr = SOUND_RATE) {
  const dur = 2.1, out = new Float32Array(Math.round(sr * dur));
  [[0, 67], [0.11, 72], [0.22, 76]].forEach(([at, n]) => brass(out, sr, at, n, 0.13, 0.22));
  brass(out, sr, 0.33, 79, 0.2, 0.24);
  brass(out, sr, 0.55, 84, 1.3, 0.26);
  [72, 76, 79].forEach((n) => brass(out, sr, 0.55, n, 1.3, 0.1));
  brass(out, sr, 0.55, 60, 1.3, 0.12);
  [108, 103, 100, 96, 103, 100, 96, 91].forEach((n, i) => bell(out, sr, 0.6 + i * 0.09, n, 0.07));
  const r = rng(23); let hp = 0, prev = 0;
  for (let i = Math.round(0.55 * sr); i < out.length; i++) {
    const t = i / sr - 0.55, x = r();
    hp = 0.9 * (hp + x - prev); prev = x;
    out[i] += 0.035 * hp * Math.exp(-t / 0.5) * Math.min(1, t / 0.05);
  }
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

export const SOUNDS = { spin_tick: tick, win, jackpot };
/** Độ lớn tương đối (đỉnh sau chuẩn hoá): tiếng tách nhỏ để không át nhạc. */
export const SOUND_GAIN = { spin_tick: 0.45, win: 0.8, jackpot: 0.9 };
