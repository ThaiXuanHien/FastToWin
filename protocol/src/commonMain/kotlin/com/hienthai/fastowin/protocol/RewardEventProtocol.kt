package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

@Serializable enum class RewardEventState { DRAFT, SCHEDULED, ACTIVE, ENDED, CANCELLED }
@Serializable data class RewardEventSourceSnapshot(
    val id:String,val version:Long,val nameVi:String,val nameEn:String,
    val startsAtEpochMillis:Long,val endsAtEpochMillis:Long,val goldMultiplier:Int,val xpMultiplier:Int
)
@Serializable data class MatchRewardEventSnapshot(
    val capturedAtEpochMillis:Long?=null,val goldMultiplier:Int=1,val xpMultiplier:Int=1,
    val sources:List<RewardEventSourceSnapshot> = emptyList()
)
@Serializable data class MatchRewardBreakdown(
    val baseGold:Int=0,val bonusGold:Int=0,val totalGold:Int=0,
    val baseXp:Int=0,val bonusXp:Int=0,val totalXp:Int=0,
    val sources:List<RewardEventSourceSnapshot> = emptyList(),
    val clanBonusGold: Int = 0,
    /** A casual match after the day's rewarded casual matches: no Gold/XP was paid. */
    val dailyCapReached: Boolean = false,
    /** The day's last rewarded casual match: paid normally, the next casual matches pay nothing. */
    val lastDailyReward: Boolean = false,
    /** ADR 0004: the clan perk's extra XP (already inside [totalXp]). */
    val clanBonusXp: Int = 0,
    /** ADR 0004: clan experience this match adds, within the member's daily cap known at match start. */
    val clanExperience: Int = 0,
    /** ADR 0004: the member had already given the day's clan experience cap, so this match adds 0. */
    val clanExperienceCapReached: Boolean = false,
    /** The clan level frozen at match start; 0 without a clan. */
    val clanLevel: Int = 0
)
/** Player-safe HTTP contract. Administrative identities, audit reasons and preview tokens stay server-side. */
@Serializable data class RewardEventPublicView(
    val id:String,val version:Long,val state:RewardEventState,
    val nameVi:String,val nameEn:String,val contentVi:String,val contentEn:String,val timezone:String,
    val startsAtEpochMillis:Long,val endsAtEpochMillis:Long,val goldMultiplier:Int,val xpMultiplier:Int,
    val matchTypes:Set<MatchType>
)
@Serializable data class RewardEventPublicPage(
    val items:List<RewardEventPublicView>,val serverNowEpochMillis:Long,val page:Int,val pageSize:Int,val total:Long
)
@Serializable data class RewardEventPublicDetail(val event:RewardEventPublicView,val serverNowEpochMillis:Long)
