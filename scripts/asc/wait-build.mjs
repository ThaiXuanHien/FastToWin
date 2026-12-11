// Waits (up to 60 minutes) until the newest build of a version finishes processing.
// Usage: node scripts/asc/wait-build.mjs 1.0.36
import { api, APP_ID } from './asc.mjs';

const version = process.argv[2];
if (!version) { console.error('Usage: wait-build.mjs <marketing version>'); process.exit(64); }
for (let i = 0; i < 60; i++) {
  const b = (await api('GET', `/v1/builds?filter[app]=${APP_ID}&filter[preReleaseVersion.version]=${version}&sort=-uploadedDate&limit=1`)).data[0];
  const state = b?.attributes.processingState;
  console.log(new Date().toISOString(), 'build', b?.attributes.version ?? '-', state ?? 'not uploaded yet');
  if (state === 'VALID') process.exit(0);
  if (state === 'INVALID' || state === 'FAILED') process.exit(1);
  await new Promise((r) => setTimeout(r, 60_000));
}
console.log('TIMEOUT'); process.exit(2);
