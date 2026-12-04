package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

/** Friend invites with rewards (issue #187). The invite code is the inviter's player code. */
const val REFERRAL_PATH = "/api/referrals"
const val REFERRAL_CLAIM_PATH = "/api/referrals/claim"
/** Public: the invite page reads the inviter's display name from `…/invite/{code}`. */
const val REFERRAL_INVITE_PREVIEW_PATH = "/api/referrals/invite"

/** Online matches (casual or ranked) a new player finishes before both sides are rewarded. */
const val REFERRAL_REQUIRED_MATCHES = 3

/** A new account may enter an invite code for this many days after it was created. */
const val REFERRAL_CLAIM_WINDOW_DAYS = 7

/** Public invite link; the web page shows the code and store buttons, the app reads the code. */
const val REFERRAL_WEB_LINK_PREFIX = "https://fasttowin.xyz/invite/"
const val REFERRAL_APP_LINK_PREFIX = "fasttowin://invite/"

/** Value Google Play passes back through the Install Referrer API: `invite_<code>`. */
const val REFERRAL_INSTALL_REFERRER_PREFIX = "invite_"

private val referralCodePattern = Regex("[A-Z0-9]{6,12}")

/** Trims and upper-cases a typed or linked code; `null` when it cannot be a player code. */
fun normalizeReferralCode(value: String): String? =
    value.trim().uppercase().takeIf(referralCodePattern::matches)

fun referralShareLink(code: String): String = REFERRAL_WEB_LINK_PREFIX + code

/** Reads the code from `https://fasttowin.xyz/invite/CODE`, `fasttowin://invite/CODE` or `invite_CODE`. */
fun parseReferralLink(value: String): String? {
    val trimmed = value.trim()
    val raw = listOf(REFERRAL_WEB_LINK_PREFIX, "http://fasttowin.xyz/invite/", "https://www.fasttowin.xyz/invite/",
        REFERRAL_APP_LINK_PREFIX, REFERRAL_INSTALL_REFERRER_PREFIX)
        .firstOrNull { trimmed.startsWith(it, ignoreCase = true) }
        ?.let { trimmed.substring(it.length) }
        ?: return null
    return normalizeReferralCode(raw.substringBefore('?').substringBefore('#').substringBefore('/').substringBefore('&'))
}

@Serializable
data class ReferralReward(val gold: Int = 0, val gems: Int = 0)

@Serializable
enum class ReferralInviteStatus {
    /** Still playing towards [REFERRAL_REQUIRED_MATCHES]. */
    PLAYING,
    /** Played enough but the email is not verified yet. */
    NEEDS_VERIFICATION,
    /** Completed and the inviter was rewarded. */
    REWARDED,
    /** Completed after the inviter's monthly limit was used up. */
    COMPLETED_WITHOUT_REWARD
}

@Serializable
data class ReferralInvitee(
    val userId: String,
    val displayName: String,
    val avatarId: String? = null,
    val frameId: String = "frame_default",
    val matches: Int,
    val status: ReferralInviteStatus,
    val joinedAtEpochMillis: Long,
    val completedAtEpochMillis: Long? = null
)

/** The caller's own progress as an invited player, while the claim is open or the referral exists. */
@Serializable
data class ReferralOwnProgress(
    val inviterName: String,
    val matches: Int,
    val emailVerified: Boolean,
    val rewarded: Boolean,
    /** When the third match was counted (with a verified email); `null` while still playing. */
    val completedAtEpochMillis: Long? = null
)

@Serializable
data class ReferralSummary(
    val enabled: Boolean,
    val code: String,
    val link: String,
    val inviterReward: ReferralReward,
    val newPlayerReward: ReferralReward,
    val requiredMatches: Int = REFERRAL_REQUIRED_MATCHES,
    val monthlyLimit: Int,
    val rewardedThisMonth: Int,
    val invitees: List<ReferralInvitee> = emptyList(),
    /** Set when the caller was invited by someone. */
    val invitedBy: ReferralOwnProgress? = null,
    /** Until when the caller may still enter a code; `null` when it is too late or already entered. */
    val claimOpenUntilEpochMillis: Long? = null
)

@Serializable
data class ReferralClaimRequest(val code: String)

@Serializable
data class ReferralClaimResponse(
    val summary: ReferralSummary,
    val inviterName: String,
    val inviterAvatarId: String? = null,
    val inviterFrameId: String = "frame_default"
)

/** What the public invite page may show about the inviter: only the display name. */
@Serializable
data class ReferralInvitePreview(val code: String, val inviterName: String)

@Serializable
data class ReferralApiError(val code: String, val message: String)

object ReferralErrorCodes {
    const val INVALID_CODE = "INVALID_REFERRAL_CODE"
    const val SELF = "REFERRAL_SELF"
    const val ALREADY_SET = "REFERRAL_ALREADY_SET"
    const val WINDOW_EXPIRED = "REFERRAL_WINDOW_EXPIRED"
    const val BLOCKED = "REFERRAL_BLOCKED"
    const val DISABLED = "REFERRAL_DISABLED"
    const val RATE_LIMITED = "REFERRAL_RATE_LIMITED"
}
