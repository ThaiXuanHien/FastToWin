// Tách các bảng nhiều màn thành từng artboard cho canvas dùng chung "Fast To Win – Thiết kế A1 Ngày nắng".
// node docs/design/missions-social/src/canvas.mjs <thư-mục-ra>  (chạy build.mjs trước)
// Ghi <Tên>.dc.html cho từng màn + manifest.json (tên, tiêu đề, chiều rộng, ghi chú) để thêm vào canvas.json.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SRC = path.resolve(HERE, '..');
const OUT = path.resolve(process.argv[2] ?? path.join(SRC, 'canvas'));
fs.mkdirSync(OUT, { recursive: true });

const BOARDS = {
  'ThanTai.dc.html': ['TtFrame', 'TtAchievement', 'TtUnlock', 'TtProfile'],
  'Missions.dc.html': ['NvDaily', 'NvDailyClaimed', 'NvWeekly', 'NvNewbie', 'NvClan'],
  'FriendsAfterMatch.dc.html': ['KbResult', 'KbStates', 'KbMatchDetail', 'KbRecent'],
};

// Canvas không có ảnh avatar/khung PNG của repo: avatar vẽ bằng màu như các bảng khác, khung PNG bỏ đi.
const faces = { blue: 'linear-gradient(#c8e6ff,#5aa9f0)', coral: 'linear-gradient(#ffd6a8,#f4a259)' };
const forCanvas = (html) => html
  .replace(/<img class="face" src="[^"]*avatar_player_(blue|coral)\.png" alt="" style="([^"]*)">/g,
    (_, c, st) => `<span class="face" style="position:absolute;border-radius:50%;border:3px solid var(--line);box-sizing:border-box;background:${faces[c]};${st}"></span>`)
  .replace(/<img src="[^"]*artwork\/avatar-frames\/[^"]*" alt="" style="[^"]*">/g, '');

const head = (html) => html.match(/<helmet>[\s\S]*?<\/helmet>/)[0];
const manifest = [];
for (const [file, names] of Object.entries(BOARDS)) {
  const html = fs.readFileSync(path.join(SRC, file), 'utf8');
  const helmet = head(html);
  const boardHtml = html.slice(0, html.lastIndexOf('</x-dc>')).replace(/<\/div>\s*$/, '');
  const panels = boardHtml.split(/<div class="panel-wrap" id="p\d+">/).slice(1);
  panels.forEach((p, i) => {
    const cap = p.match(/<p class="cap">\d+\. ([\s\S]*?)<\/p>/)[1];
    let body = p.replace(/<p class="cap">[\s\S]*?<\/p>/, '');
    const noteM = body.match(/<p class="cap2"[^>]*>([\s\S]*?)<\/p>\s*<\/div>\s*$/);
    const note = noteM ? noteM[1].replace(/<[^>]+>/g, '') : '';
    body = body.replace(/<p class="cap2"[^>]*>[\s\S]*?<\/p>\s*<\/div>\s*$/, '').replace(/<\/div>\s*$/, '');
    const width = Number((body.match(/width:(\d+)px/) ?? [])[1] ?? 360);
    const name = `${names[i]}.dc.html`;
    const title = cap.replace(/&quot;/g, '"');
    fs.writeFileSync(path.join(OUT, name), page(title, helmet, `<div class="board">${forCanvas(body.trim())}</div>`, width));
    manifest.push({ name, title, w: width, note: note.replace(/&quot;/g, '"').trim() });
  });
}

// Admin: một artboard 1440 cho mỗi tab, một bản điện thoại 390.
for (const [src, name, title, w] of [
  ['admin-missions.html', 'AdmMissions.dc.html', 'Admin Nhiệm vụ · tab Hằng ngày (1440)', 1440],
  ['admin-missions.html', 'AdmMissionsPhone.dc.html', 'Admin Nhiệm vụ · điện thoại 390', 390],
  ['admin-missions-tanthu.html', 'AdmNewbie.dc.html', 'Admin Nhiệm vụ · tab Tân thủ (1440)', 1440],
]) {
  const html = fs.readFileSync(path.join(SRC, src), 'utf8');
  const style = html.match(/<style>[\s\S]*?<\/style>/)[0];
  let body = html.match(/<body>([\s\S]*)<\/body>/)[1];
  // Trong canvas, bản điện thoại dùng class thay cho @media.
  const css = w === 390 ? style.replace(/@media \(max-width:700px\)\{([\s\S]*)\}\s*<\/style>/, (_, r) => r.replace(/(^|\})([^{}]+)\{/g, (m, b, sel) => `${b}${sel.split(',').map((s) => `.phone ${s.trim()}`).join(',')}{`) + '</style>') : style;
  if (w === 390) body = `<div class="phone" style="width:390px">${body}</div>`;
  const helmet = `<helmet>\n<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700;800&amp;family=Be+Vietnam+Pro:wght@400;500;600;700&amp;family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,600,0..1,0&amp;display=block">\n${css}\n</helmet>`;
  fs.writeFileSync(path.join(OUT, name), page(title, helmet, body, w, false));
  manifest.push({ name, title, w, note: '' });
}
fs.writeFileSync(path.join(OUT, 'manifest.json'), JSON.stringify(manifest, null, 2));
console.log(manifest.map((m) => m.name).join('\n'));

function page(title, helmet, body, width, a1 = true) {
  return `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>${title}</title>
<script src="./support.js"></script>
${a1 ? '<link rel="stylesheet" href="./a1.css">\n' : ''}</head>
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
