package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

/** Older Android clients omit the platform, so it defaults to Android. */
@Serializable enum class RewardedAdPlatform { ANDROID, IOS }
/** What a watched ad pays for. Older clients omit it: online play quota. LUCKY_WHEEL = one wheel spin (#189). */
@Serializable enum class RewardedAdPurpose { PLAY_QUOTA, LUCKY_WHEEL }
@Serializable data class RewardedAdSessionRequest(
    val requestId: String,
    val platform: RewardedAdPlatform = RewardedAdPlatform.ANDROID,
    val purpose: RewardedAdPurpose = RewardedAdPurpose.PLAY_QUOTA
)
@Serializable enum class RewardedAdSessionStatus { PENDING, GRANTED, EXPIRED, FAILED }
@Serializable data class RewardedAdSessionView(
    val sessionId: String,
    val customData: String,
    val adUnitId: String,
    val expiresAtEpochMillis: Long,
    val status: RewardedAdSessionStatus,
    val providerTransactionId: String? = null,
    val quota: PlayQuotaSnapshot? = null,
    val serverNowEpochMillis: Long? = null,
    val purpose: RewardedAdPurpose = RewardedAdPurpose.PLAY_QUOTA
)
