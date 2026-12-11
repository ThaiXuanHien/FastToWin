// Creates (or reuses) the App Store version, attaches the newest VALID build, sets "What's New"
// and rewrites the reviewer notes from docs/release-notes-<version>.md. Does NOT submit.
// Screenshots are carried over by App Store Connect from the previous version and left as they are.
//
// Usage: node scripts/asc/prepare-version.mjs <version> <previous live version> [--dry]
//   e.g. node scripts/asc/prepare-version.mjs 1.0.36 1.0.35 --dry   (prints the texts, changes nothing)
//
// Notes doc format (see docs/release-notes-1.0.36.md):
//   "## App Store — Có gì mới (vi)" and optional "## App Store — What's New (en)" code blocks;
//   "## App Store — Ghi chú cho người duyệt" code block replaces the notes from "Changes in this version ("
//   up to (not including) "- Rewarded ads (unchanged since 1.0.31)";
//   optional "## App Store — Thay thế thêm trong ghi chú" code block, one "OLD ||| NEW" per line.
import { api, APP_ID } from './asc.mjs';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const [VERSION, PREV] = process.argv.slice(2).filter((a) => !a.startsWith('--'));
const DRY = process.argv.includes('--dry');
if (!VERSION || !PREV) { console.error('Usage: prepare-version.mjs <version> <previous version> [--dry]'); process.exit(64); }

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const doc = readFileSync(path.join(root, `docs/release-notes-${VERSION}.md`), 'utf8').replace(/\r\n/g, '\n');
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const block = (heading, required = true) => {
  const m = doc.match(new RegExp(`## ${esc(heading)}[^\\n]*\\n(?:[^\\n]*\\n)*?\`\`\`\\n([\\s\\S]*?)\\n\`\`\``));
  if (!m && required) throw new Error('missing block: ' + heading);
  return m?.[1];
};
const WHATS_NEW = { vi: block('App Store — Có gì mới (vi)'), en: block("App Store — What's New (en)", false) };
const CHANGES = block('App Store — Ghi chú cho người duyệt') + '\n';
const EXTRA = (block('App Store — Thay thế thêm trong ghi chú', false) ?? '')
  .split('\n').filter((l) => l.includes('|||')).map((l) => l.split('|||').map((s) => s.trim()));

const prev = (await api('GET', `/v1/apps/${APP_ID}/appStoreVersions?filter[platform]=IOS&filter[versionString]=${PREV}`)).data[0];
if (!prev) throw new Error('previous version not found: ' + PREV);
const prevRd = (await api('GET', `/v1/appStoreVersions/${prev.id}/appStoreReviewDetail`)).data;
let notes = prevRd.attributes.notes;
const start = notes.indexOf('Changes in this version (');
const keep = notes.indexOf('- Rewarded ads (unchanged since 1.0.31)');
if (start < 0 || keep < 0) throw new Error('notes markers not found in ' + PREV);
notes = notes.slice(0, start) + CHANGES + notes.slice(keep);
for (const [oldText, newText] of EXTRA) {
  if (!notes.includes(oldText)) throw new Error('replacement text not found: ' + oldText);
  notes = notes.replace(oldText, newText);
}
console.log('NOTES_LEN', notes.length, 'WHATSNEW_LEN', WHATS_NEW.vi.length);
if (notes.length > 4000) throw new Error('notes longer than 4000 characters');
if (DRY) {
  console.log(WHATS_NEW.vi); console.log('----');
  // Hide the sign-in lines: the demo password belongs in Sign-In Information, never in logs.
  console.log(notes.replace(/(password)[^\n]*/gi, '$1 [hidden]'));
  process.exit(0);
}

const build = (await api('GET', `/v1/builds?filter[app]=${APP_ID}&filter[preReleaseVersion.version]=${VERSION}&sort=-uploadedDate&limit=1`)).data[0];
console.log('BUILD', build?.attributes.version, build?.attributes.processingState);
if (!build || build.attributes.processingState !== 'VALID') { console.log('BUILD_NOT_READY'); process.exit(2); }

let version = (await api('GET', `/v1/apps/${APP_ID}/appStoreVersions?filter[platform]=IOS&filter[versionString]=${VERSION}`)).data[0];
if (!version) {
  version = (await api('POST', '/v1/appStoreVersions', {
    data: { type: 'appStoreVersions', attributes: { platform: 'IOS', versionString: VERSION, releaseType: 'AFTER_APPROVAL' },
      relationships: { app: { data: { type: 'apps', id: APP_ID } } } },
  })).data;
}
await api('PATCH', `/v1/appStoreVersions/${version.id}/relationships/build`, { data: { type: 'builds', id: build.id } });

const locs = (await api('GET', `/v1/appStoreVersions/${version.id}/appStoreVersionLocalizations`)).data;
for (const loc of locs) {
  const text = loc.attributes.locale.startsWith('en') && WHATS_NEW.en ? WHATS_NEW.en : WHATS_NEW.vi;
  await api('PATCH', `/v1/appStoreVersionLocalizations/${loc.id}`, { data: { type: 'appStoreVersionLocalizations', id: loc.id, attributes: { whatsNew: text } } });
  console.log('LOC', loc.attributes.locale, 'whatsNew set');
}

let rd = (await api('GET', `/v1/appStoreVersions/${version.id}/appStoreReviewDetail`).catch(() => ({ data: null }))).data;
if (!rd) {
  const a = prevRd.attributes;
  rd = (await api('POST', '/v1/appStoreReviewDetails', {
    data: { type: 'appStoreReviewDetails', attributes: {
      contactFirstName: a.contactFirstName, contactLastName: a.contactLastName, contactPhone: a.contactPhone, contactEmail: a.contactEmail,
      demoAccountName: a.demoAccountName, demoAccountPassword: a.demoAccountPassword, demoAccountRequired: a.demoAccountRequired, notes },
      relationships: { appStoreVersion: { data: { type: 'appStoreVersions', id: version.id } } } },
  })).data;
} else {
  await api('PATCH', `/v1/appStoreReviewDetails/${rd.id}`, { data: { type: 'appStoreReviewDetails', id: rd.id, attributes: { notes } } });
}
const v = (await api('GET', `/v1/appStoreVersions/${version.id}`)).data;
console.log('VERSION', v.id, v.attributes.versionString, v.attributes.appStoreState, v.attributes.releaseType, 'build', build.attributes.version);
