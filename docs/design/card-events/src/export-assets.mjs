// Xuất PNG để admin tải lên: 8 hình thẻ (512×512, trong suốt), banner (1080×540), khung avatar (512×512, trong suốt).
// node docs/design/card-events/src/export-assets.mjs  (cần Chrome; dùng shot.mjs)
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { NOEL_CARDS, cardArtSvg, noelFrameSvg, noelBannerSvg } from './noel-art.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '../../../..');
const TMP = fs.mkdtempSync(path.join(ROOT, 'build-noel-assets-'));
const FONTS = 'https://fonts.googleapis.com/css2?family=Baloo+2:wght@800&display=block';
const html = (w, h, svg) => `<!doctype html><meta charset="utf-8"><link rel="stylesheet" href="${FONTS}"><style>html,body{margin:0;background:transparent}div{width:${w}px;height:${h}px}svg{width:100%;height:100%}</style><div>${svg}</div>`;
const jobs = [];
const add = (name, w, h, svg, out, transparent = true) => {
  const file = path.join(TMP, `${name}.html`);
  fs.writeFileSync(file, html(w, h, svg));
  jobs.push({ url: pathToFileURL(file).href, width: w, height: h, scale: 1, transparent, out });
};
const cardsDir = path.join(ROOT, 'artwork/card-events/noel-2026');
for (const c of NOEL_CARDS) add(c.id, 512, 512, cardArtSvg(c), path.join(cardsDir, `${c.id}.png`));
add('banner', 1080, 540, noelBannerSvg(), path.join(cardsDir, 'noel26_banner.png'), false);
add('frame', 512, 512, noelFrameSvg(512), path.join(ROOT, 'artwork/avatar-frames/arcade_frame_noel_2026.png'));
fs.writeFileSync(path.join(TMP, 'jobs.json'), JSON.stringify(jobs));
try {
  execFileSync(process.execPath, [path.join(HERE, 'shot.mjs'), path.join(TMP, 'jobs.json')], { stdio: 'inherit' });
} finally {
  fs.rmSync(TMP, { recursive: true, force: true });
}
for (const j of jobs) {
  const kb = fs.statSync(j.out).size / 1024;
  if (kb > 256) throw new Error(`${j.out} nặng ${kb.toFixed(0)} KB > 256 KB`);
}
