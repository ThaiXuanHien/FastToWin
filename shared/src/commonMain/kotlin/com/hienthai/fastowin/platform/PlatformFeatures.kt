package com.hienthai.fastowin.platform

/** True where the app can show rewarded ads (Android, iOS); the web build has none (#194). */
expect fun rewardedAdsSupportedOnPlatform(): Boolean
