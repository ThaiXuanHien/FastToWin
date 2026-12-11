// Shows the latest builds, App Store versions and review submissions. Read-only.
// Usage: node scripts/asc/status.mjs
import { api, APP_ID } from './asc.mjs';

const builds = (await api('GET', `/v1/builds?filter[app]=${APP_ID}&sort=-uploadedDate&limit=5&include=preReleaseVersion`));
const versionOf = Object.fromEntries((builds.included ?? []).map((v) => [v.id, v.attributes.version]));
for (const b of builds.data) {
  console.log('BUILD', versionOf[b.relationships?.preReleaseVersion?.data?.id] ?? '?', '(' + b.attributes.version + ')', b.attributes.processingState, b.attributes.uploadedDate);
}
const versions = (await api('GET', `/v1/apps/${APP_ID}/appStoreVersions?filter[platform]=IOS&limit=3`)).data;
for (const v of versions) console.log('VERSION', v.attributes.versionString, v.attributes.appStoreState, v.attributes.releaseType, v.id);
const subs = (await api('GET', `/v1/reviewSubmissions?filter[app]=${APP_ID}&filter[platform]=IOS&limit=3`)).data;
for (const s of subs) console.log('SUBMISSION', s.id, s.attributes.state, s.attributes.submittedDate ?? '');
