package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

@Serializable enum class MissionScope { PERSONAL, CLAN }
@Serializable enum class MissionCadence { DAILY, WEEKLY }
/**
 * WATCH_AD (#194) and PLAY_TIME (ADR 0006) are only sent to clients that list them in [MISSION_FEATURES_HEADER];
 * older apps cannot decode them. PLAY_TIME counts seconds of online play: target and progress are in seconds.
 */
@Serializable enum class MissionAction { PLAY, WIN, CORRECT, ACCURACY, PERFECT_WIN, WIN_STREAK, CHECK_IN, DONATE_GOLD, DONATE_GEMS, WATCH_AD, PLAY_TIME }
@Serializable enum class MissionCatalogState { DRAFT, PUBLISHED, ARCHIVED }
@Serializable enum class MissionClaimState { IN_PROGRESS, CLAIMABLE, CLAIMED }
/** [wheelSpins] (ADR 0006) go to the player's lucky-wheel bonus spins; personal missions only, at most [MISSION_WHEEL_SPINS_MAX]. */
@Serializable data class MissionReward(val xp: Int = 0, val gold: Int = 0, val gems: Int = 0, val contributionPoints: Int = 0, val wheelSpins: Int = 0)
@Serializable data class MissionConfig(
    val code: String, val scope: MissionScope, val action: MissionAction, val period: MissionCadence,
    val difficulty: MissionDifficulty, val target: Int, val reward: MissionReward,
    val matchType: MatchType? = null, val accuracyPercent: Int? = null,
    val startsOn: String? = null, val endsOn: String? = null, val streakThreshold: Int? = null,
    /** Optional admin override of the auto-generated player description (#196); blank means auto. */
    val descriptionVi: String? = null, val descriptionEn: String? = null,
    /** Always shown each period, outside the difficulty rotation (#194, personal missions only). */
    val pinned: Boolean = false
)
@Serializable data class MissionDraftRequest(val draft: MissionConfig, val expectedVersion: Long = 0, val reason: String, val requestId: String)
@Serializable data class MissionMutationRequest(val expectedVersion: Long, val reason: String, val requestId: String)
@Serializable data class MissionAdminView(val id: String, val version: Long, val state: MissionCatalogState, val draft: MissionConfig, val publishedRevision: Long? = null, val effectiveFrom: String? = null)
@Serializable data class MissionPreview(val mission: MissionAdminView, val effectiveFrom: String, val reward: MissionReward, val selectedCodes: List<String>, val warnings: List<String>, val serverNowEpochMillis: Long)
@Serializable data class MissionInstanceView(
    val instanceId: String, val code: String, val scope: MissionScope, val action: MissionAction,
    val period: MissionCadence, val difficulty: MissionDifficulty, val periodStart: String, val periodEndExclusive: String,
    val target: Int, val progress: Int, val personalContribution: Int, val reward: MissionReward,
    val state: MissionClaimState, val titleKey: String, val titleArguments: Map<String,String>,
    val matchType: MatchType? = null, val accuracyPercent: Int? = null, val streakThreshold: Int? = null,
    val descriptionVi: String? = null, val descriptionEn: String? = null
)
@Serializable data class MissionListResponse(val items: List<MissionInstanceView>, val serverNowEpochMillis: Long)
@Serializable data class MissionClaimRequest(val requestId: String)
@Serializable data class MissionClaimResponse(val instanceId: String, val state: MissionClaimState, val reward: MissionReward)
@Serializable data class MissionApiError(val code: String, val message: String)

/** Longest admin description override accepted by the server and admin form (#196). */
const val MISSION_DESCRIPTION_MAX_LENGTH = 160

/** Request header listing optional mission actions the client can decode, e.g. "WATCH_AD,PLAY_TIME" (#194, ADR 0006). */
const val MISSION_FEATURES_HEADER = "X-FTW-Mission-Actions"

/** ADR 0006: one match adds at most this many seconds of play time. */
const val MISSION_PLAY_TIME_MATCH_CAP_SECONDS = 300
/** ADR 0006: a match counts toward play time only when the player picked at least this many numbers correctly. */
const val MISSION_PLAY_TIME_MIN_CORRECT = 10
/** ADR 0006: most lucky-wheel spins one mission may give. */
const val MISSION_WHEEL_SPINS_MAX = 3

/**
 * One-time "Tân thủ" missions (#195). The list is fixed in code; admins only tune rewards.
 * Codes stay plain strings so a client ignores codes it does not know yet.
 */
object NewbieMissionCodes {
    const val AVATAR = "NEWBIE_AVATAR"
    const val FRIEND = "NEWBIE_FRIEND"
    const val INVITE = "NEWBIE_INVITE"
    const val CHALLENGE = "NEWBIE_CHALLENGE"
    const val RANKED = "NEWBIE_RANKED"
    const val CLAN = "NEWBIE_CLAN"
    const val WHEEL = "NEWBIE_WHEEL"
    const val WHEEL_50 = "NEWBIE_WHEEL_50"
    const val DONATE = "NEWBIE_DONATE"
    const val PURCHASE = "NEWBIE_PURCHASE"
    val all: List<String> = listOf(AVATAR, FRIEND, INVITE, CHALLENGE, RANKED, CLAN, WHEEL, WHEEL_50, DONATE, PURCHASE)
}
/** Spins needed for "Quay Vòng quay 50 lần". */
const val NEWBIE_WHEEL_SPIN_TARGET = 50
@Serializable data class NewbieMissionView(val code: String, val reward: MissionReward, val state: MissionClaimState, val progress: Int = 0, val target: Int = 1)
@Serializable data class NewbieMissionListResponse(val items: List<NewbieMissionView>, val serverNowEpochMillis: Long)
@Serializable data class NewbieMissionClaimResponse(val code: String, val state: MissionClaimState, val reward: MissionReward)
@Serializable data class NewbieRewardAdminView(val code: String, val reward: MissionReward, val version: Long, val claimedCount: Long)
@Serializable data class NewbieRewardUpdateRequest(val reward: MissionReward, val expectedVersion: Long, val reason: String, val requestId: String)

/** Admin "Đang hiển thị trên app" / "Kỳ tới sẽ hiện" panels (#198). */
@Serializable data class MissionScheduleItem(
    val definitionId: String, val code: String, val action: MissionAction, val difficulty: MissionDifficulty,
    val pinned: Boolean, val completed: Long = 0, val claimed: Long = 0
)
/** [frozen] is true once the server has fixed this period's list; otherwise it is the forecast from the current catalog. */
@Serializable data class MissionSchedulePeriod(val start: String, val endExclusive: String, val frozen: Boolean, val items: List<MissionScheduleItem>)
@Serializable data class MissionScheduleCadence(
    val period: MissionCadence, val current: MissionSchedulePeriod, val next: MissionSchedulePeriod,
    /** Published rotating missions (pinned excluded) by difficulty for the next period. */
    val pool: Map<MissionDifficulty, Int>, val catalogCount: Int
)
@Serializable data class MissionScheduleResponse(val scope: MissionScope, val cadences: List<MissionScheduleCadence>, val newbieCount: Int)
