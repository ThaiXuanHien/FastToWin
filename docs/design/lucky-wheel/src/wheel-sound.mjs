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

/** Bắt đầu quay: tiếng gió vút lên 450 ms + nhịp trầm. */
export function spinStart(sr = SOUND_RATE) {
  const dur = 0.45, n = Math.round(sr * dur), out = new Float32Array(n), r = rng(11);
  let lp = 0, lp2 = 0;
  for (let i = 0; i < n; i++) {
    const t = i / sr, k = t / dur;
    const cut = 0.02 + 0.25 * k; // bộ lọc mở dần → "vút"
    lp += cut * (r() - lp); lp2 += cut * (lp - lp2);
    const wind = lp2 * 2.4 * Math.sin(Math.PI * Math.min(1, k * 1.15));
    const thump = Math.sin(2 * Math.PI * (90 - 40 * k) * t) * Math.exp(-t / 0.06);
    out[i] = 0.6 * wind + 0.5 * thump;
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

/** Trúng May Mắn: kèn nhanh + hợp âm ngân có rung, ~1,6 s. */
export function jackpot(sr = SOUND_RATE) {
  const s = [];
  [67, 72, 76, 79, 84].forEach((n, i) => s.push({ n, at: i * 0.07, len: 0.25, d: 0.09, v: 0.26 }));
  [72, 76, 79, 84].forEach((n) => s.push({ n, at: 0.4, len: 1.2, d: 0.55, v: 0.17, vib: true }));
  [96, 100, 103, 108, 103, 108].forEach((n, i) => s.push({ n, at: 0.45 + i * 0.09, len: 0.3, d: 0.07, v: 0.06 }));
  const out = tones(sr, 1.65, s);
  for (let i = 0; i < out.length; i++) out[i] = Math.tanh(out[i] * 1.3) * 0.9;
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

export const SOUNDS = { spin_start: spinStart, spin_tick: tick, win, jackpot };
/** Độ lớn tương đối (đỉnh sau chuẩn hoá): tiếng tách nhỏ để không át nhạc. */
export const SOUND_GAIN = { spin_start: 0.55, spin_tick: 0.45, win: 0.8, jackpot: 0.9 };
