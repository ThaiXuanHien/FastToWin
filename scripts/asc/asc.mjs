// Minimal App Store Connect API client (ES256 JWT with Node crypto). Node 18+.
// The key never lives in the repo: set ASC_KEY_PATH (the .p8 file), ASC_KEY_ID and ASC_ISSUER_ID.
// Key ID and issuer are the GitHub repository variables APP_STORE_CONNECT_KEY_ID / _ISSUER_ID.
import crypto from 'node:crypto';
import fs from 'node:fs';

export const APP_ID = '6835730095';

const need = (name) => {
  const value = process.env[name];
  if (!value) { console.error(`Missing environment variable ${name}`); process.exit(64); }
  return value;
};
const KEY_ID = need('ASC_KEY_ID');
const ISSUER = need('ASC_ISSUER_ID');
const KEY = fs.readFileSync(need('ASC_KEY_PATH'), 'utf8');

function token() {
  const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const head = b64({ alg: 'ES256', kid: KEY_ID, typ: 'JWT' });
  const body = b64({ iss: ISSUER, iat: now, exp: now + 15 * 60, aud: 'appstoreconnect-v1' });
  const sig = crypto.sign('sha256', Buffer.from(`${head}.${body}`), { key: KEY, dsaEncoding: 'ieee-p1363' });
  return `${head}.${body}.${sig.toString('base64url')}`;
}

export async function api(method, path, body) {
  const res = await fetch(path.startsWith('http') ? path : `https://api.appstoreconnect.apple.com${path}`, {
    method,
    headers: { Authorization: `Bearer ${token()}`, 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  const json = text ? JSON.parse(text) : null;
  if (!res.ok) throw new Error(`${method} ${path} -> ${res.status}: ${text.slice(0, 800)}`);
  return json;
}
