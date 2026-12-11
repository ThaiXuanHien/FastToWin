// Sends an App Store version to App Review (reuses an open review submission if there is one).
// Usage: node scripts/asc/submit.mjs <appStoreVersionId>   (the id prepare-version.mjs prints)
import { api, APP_ID } from './asc.mjs';

const VERSION_ID = process.argv[2];
if (!VERSION_ID) { console.error('Usage: submit.mjs <appStoreVersionId>'); process.exit(64); }

// 1) Screenshots must be processed.
const locs = await api('GET', `/v1/appStoreVersions/${VERSION_ID}/appStoreVersionLocalizations`);
for (const loc of locs.data) {
  const sets = (await api('GET', `/v1/appStoreVersionLocalizations/${loc.id}/appScreenshotSets`)).data;
  for (const s of sets) {
    const shots = (await api('GET', `/v1/appScreenshotSets/${s.id}/appScreenshots`)).data;
    const states = shots.map((x) => x.attributes.assetDeliveryState?.state);
    console.log(s.attributes.screenshotDisplayType, shots.length, [...new Set(states)].join(','));
    if (states.some((st) => st !== 'COMPLETE')) { console.log('NOT_READY'); process.exit(2); }
  }
}

// 2) Review submission.
const open = await api('GET', `/v1/reviewSubmissions?filter[app]=${APP_ID}&filter[platform]=IOS&filter[state]=READY_FOR_REVIEW`);
let sub = open.data[0];
if (!sub) {
  sub = (await api('POST', '/v1/reviewSubmissions', {
    data: { type: 'reviewSubmissions', attributes: { platform: 'IOS' },
      relationships: { app: { data: { type: 'apps', id: APP_ID } } } },
  })).data;
}
const items = await api('GET', `/v1/reviewSubmissions/${sub.id}/items`);
if (!items.data.length) {
  await api('POST', '/v1/reviewSubmissionItems', {
    data: { type: 'reviewSubmissionItems',
      relationships: { reviewSubmission: { data: { type: 'reviewSubmissions', id: sub.id } },
        appStoreVersion: { data: { type: 'appStoreVersions', id: VERSION_ID } } } },
  });
}
const done = await api('PATCH', `/v1/reviewSubmissions/${sub.id}`, {
  data: { type: 'reviewSubmissions', id: sub.id, attributes: { submitted: true } },
});
console.log('SUBMITTED', done.data.id, done.data.attributes.state);
const v = await api('GET', `/v1/appStoreVersions/${VERSION_ID}`);
console.log('VERSION_STATE', v.data.attributes.appStoreState, v.data.attributes.releaseType);
