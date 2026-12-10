// Tách bảng "Phúc lợi bang" thành từng artboard cho canvas dùng chung "Fast To Win – Thiết kế A1 Ngày nắng".
// node docs/design/clan-perks/src/canvas.mjs <thư-mục-ra>   (chạy build.mjs trước)
// Ghi Cp*.dc.html cho từng màn + manifest.json (tên, tiêu đề, chiều rộng, ghi chú) để thêm vào canvas.json.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SRC = path.resolve(HERE, '..');
const OUT = path.resolve(process.argv[2] ?? path.join(SRC, 'canvas'));
fs.mkdirSync(OUT, { recursive: true });

const NAMES = ['CpOverview', 'CpChestReady', 'CpChestStates', 'CpLocked', 'CpTiers', 'CpDiscovery', 'CpResult', 'CpWheel', 'CpChestOpen', 'CpWide'];

// Canvas không có PNG avatar của repo: vẽ avatar bằng màu như các bảng khác.
const faces = { blue: 'linear-gradient(#c8e6ff,#5aa9f0)', coral: 'linear-gradient(#ffd6a8,#f4a259)' };
const forCanvas = (html) => html
  .replace(/<img src="[^"]*avatar_player_(blue|coral)\.png" alt="" style="([^"]*)">/g,
    (_, c, st) => `<span style="display:block;flex:none;box-sizing:border-box;background:${faces[c]};${st}"></span>`);

const html = fs.readFileSync(path.join(SRC, 'ClanPerks.dc.html'), 'utf8');
const helmet = html.match(/<helmet>[\s\S]*?<\/helmet>/)[0];
const boardHtml = html.slice(0, html.lastIndexOf('</x-dc>')).replace(/<\/div>\s*$/, '');
const panels = boardHtml.split(/<div class="panel-wrap" id="p\d+">/).slice(1);
const manifest = panels.map((p, i) => {
  const cap = p.match(/<p class="cap"[^>]*>\d+\. ([\s\S]*?)<\/p>/)[1];
  let body = p.replace(/<p class="cap"[^>]*>[\s\S]*?<\/p>/, '');
  const noteM = body.match(/<p class="cap2"[^>]*>([\s\S]*?)<\/p>\s*<\/div>\s*$/);
  const note = noteM ? noteM[1].replace(/<[^>]+>/g, '') : '';
  body = body.replace(/<p class="cap2"[^>]*>[\s\S]*?<\/p>\s*<\/div>\s*$/, '').replace(/<\/div>\s*$/, '');
  const width = Number((body.match(/width:(\d+)px/) ?? [])[1] ?? 360);
  const name = `${NAMES[i]}.dc.html`;
  const title = `Phúc lợi bang · ${cap.replace(/&quot;/g, '"')}`;
  fs.writeFileSync(path.join(OUT, name), page(title, helmet, `<div class="board">${forCanvas(body.trim())}</div>`, width));
  return { name, title, w: width, note: note.replace(/&quot;/g, '"').trim() };
});
fs.writeFileSync(path.join(OUT, 'manifest.json'), JSON.stringify(manifest, null, 2));
console.log(manifest.map((m) => `${m.name} ${m.w}`).join('\n'));

function page(title, helmet, body, width) {
  return `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>${title}</title>
<script src="./support.js"></script>
<link rel="stylesheet" href="./a1.css">
</head>
<body>
<x-dc>
${helmet}
${body}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":${width},"height":844}}'>
class Component extends DCLogic {
renderVals() { return {}; }
}
</script>
</body>
</html>
`;
}
