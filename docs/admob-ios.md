# iOS AdMob rewarded ads

Issue: [#167](https://github.com/ThaiXuanHien/FastToWin/issues/167) (Android: #51). Same reward as Android: **+2 online matches**, granted only by the server from Google's signed SSV callback.

## Status

Code is in place with ads **DISABLED by default** in every build. Nothing in AdMob, App Store Connect or the production backend has been changed. LIVE needs the owner steps below.

## AdMob identities (public)

Created 2026-12-02 from the live App Store listing `id6835730095`:

- iOS app: `ca-app-pub-1914037185148012~6867827416` (AdMob status "Requires review"; app-ads.txt verification pending, see below)
- Rewarded unit "iOS Rewarded +2 online matches": `ca-app-pub-1914037185148012/8657927943`, reward `2 online_matches`, SSV not configured yet
- Repository variables `ADMOB_IOS_APP_ID` and `ADMOB_IOS_AD_UNIT_ID` hold these for the TestFlight workflow.

Update 2026-12-04: 1.0.27 and 1.0.28 (with Marketing URL `https://fasttowin.xyz`) are released and 1.0.29 is in review, so the listing now names the developer domain. Next owner step: AdMob → Apps → Fast To Win (iOS) → **Check for updates**.

app-ads.txt (history): `https://fasttowin.xyz/app-ads.txt` already has the right line, but the App Store listing had no Marketing URL (`sellerUrl` is empty in the iTunes lookup), so AdMob cannot find the developer domain. The live 1.0.26 version locks that field, so on 2026-12-02 a draft version **1.0.27** (Prepare for Submission, Vietnamese localization) was created with Marketing URL `https://fasttowin.xyz`. After 1.0.27 is released, run "Check for updates" in AdMob.

## How it works

| Layer | File | Role |
| --- | --- | --- |
| Swift host | `iosApp/iosApp/RewardedAdCoordinator.swift` | Google Mobile Ads 13.x + UMP 3.x (SPM). Consent update/form, SDK start, load, present with SSV `customRewardText`, privacy options form |
| Bridge | `shared/src/iosMain/.../IosRewardedAdBridge.kt` | `IosRewardedAdHost` protocol implemented in Swift; token-based replies on the main thread |
| Driver | `shared/src/iosMain/.../IosRewardedAdDriver.kt` | Same policy as Android: age gate → UMP → `canRequestAds` → start → load → server session → show |
| Gateway | `shared/src/iosMain/.../RewardedAds.ios.kt` | `VerifiedRewardedAdGateway` (shared with Android) + Settings privacy options + age dialog |
| Backend | `server/.../ads/*`, migration `V91` | iOS unit, `platform` in prepare, sessions store `provider` (`ADMOB_IOS`), receipts verified per provider |

Privacy decisions (phase 1):

- **No App Tracking Transparency.** No `NSUserTrackingUsageDescription`, no ATT prompt, IDFA never read.
- **Always non-personalized**: `publisherPrivacyPersonalizationState = .disabled` for every age band, content rating G.
- Age gate reused: under 13 blocked; 13–15 tagged under age of consent + `ageRestrictedTreatment = .child`; 16–17 `.teen`.
- `custom_data` is the server's opaque single-use nonce. No account ID, email or token goes to Google.
- `GADDelayAppMeasurementInit = true`; the SDK starts only after the age gate and UMP.

## Build modes

Set by Xcode build settings (Info.plist placeholders). Defaults in the project: `DISABLED` and Google's sample app ID (the SDK requires `GADApplicationIdentifier` whenever it is linked).

| Setting | Meaning |
| --- | --- |
| `FASTTOWIN_ADMOB_MODE` | `DISABLED` (default), `SIMULATED`, `DEMO`, `TEST`, `LIVE` |
| `FASTTOWIN_ADMOB_APP_ID` | AdMob iOS app ID `ca-app-pub-…~…` |
| `FASTTOWIN_ADMOB_IOS_AD_UNIT_ID` | AdMob iOS rewarded unit `ca-app-pub-…/…` |
| `FASTTOWIN_ADMOB_TEST_DEVICE_IDS` | TEST only: comma-separated SDK test device IDs |
| `FASTTOWIN_ADMOB_DEBUG_GEOGRAPHY` | `EEA` forces the UMP form in DEMO/TEST; ignored in LIVE |

TestFlight: run **iOS TestFlight** with `admob_mode`. TEST/LIVE read repository variables `ADMOB_IOS_APP_ID`, `ADMOB_IOS_AD_UNIT_ID` and (TEST) `ADMOB_IOS_TEST_DEVICE_IDS`. DEMO uses Google's sample IDs and only exercises the UI: the server session carries the owned unit, so DEMO never completes a reward.

Backend: `FASTTOWIN_ADMOB_ENABLED=true` plus `FASTTOWIN_ADMOB_IOS_AD_UNIT_ID` enables iOS sessions. Android stays off unless `FASTTOWIN_ADMOB_ANDROID_AD_UNIT_ID` is also set.

Per-platform availability: quota snapshots carry `rewardedAdPlatforms` (the platforms with a configured unit). A client only offers the ad when its own platform is listed, so enabling iOS alone never shows a broken ad button in an Android LIVE build (and vice versa). Older servers send an empty list and clients fall back to the shared `rewardedAdAvailability` flag; older clients ignore the field.

TEST caution: iOS has no SDK "is test device" check, so an own unit on a device that is not registered could serve real ads. Also register the iPhone under AdMob → Settings → Test devices.

## Owner steps (not done by Claude)

1. AdMob: add the **iOS app** (link the App Store listing, `id6835730095`, now that the app is on sale) and create a **Rewarded** unit with reward **2 `online_matches`**. Set the SSV callback to `https://<staging>/api/rewarded-ads/ssv` while testing, the production `/api/rewarded-ads/ssv` for LIVE.
2. AdMob: apply the GDPR / US-states messages (drafts from #51) to the iOS app and publish them before LIVE. Skip the IDFA explainer (no ATT).
3. Wait for AdMob app readiness (store link + `app-ads.txt` on the App Store listing's marketing/support domain).
4. App Store Connect → App Privacy: add the data Google's SDK collects for **Third-Party Advertising** before submitting a build with LIVE ads. Compare with the archive's Privacy Report. With no ATT and non-personalized requests, mark the data **not used for tracking**.
5. Approve TEST on a real iPhone (staging backend + staging SSV), then LIVE build + backend `FASTTOWIN_ADMOB_IOS_AD_UNIT_ID`.

## Test checklist (real iPhone, TestFlight TEST build)

- Under 13 blocked; 13–15 / 16–17 / adult proceed.
- UMP with EEA debug geography: accept, refuse, reopen privacy options from Settings.
- Watch fully → +2 after SSV; close early → no credit; no-fill message; duplicate callback → `ALREADY_GRANTED`.
- Kill the app while pending → recovery after relaunch; switch account mid-flow; offline.
- No ATT prompt; SDK logs show no request before age gate + consent.
