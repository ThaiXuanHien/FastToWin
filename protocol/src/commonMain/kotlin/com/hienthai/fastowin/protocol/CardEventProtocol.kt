package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

/** Rarity tiers of a themed card collection event (issue #173). */
@Serializable enum class CardRarity { COMMON, RARE, LEGENDARY }

/** Admin-side lifecycle; ACTIVE/ENDED/CLAIM_ONLY are derived from server time for scheduled events. */
@Serializable enum class CardEventState { DRAFT, SCHEDULED, CANCELLED }

/** Player-facing phase of the event that is currently visible. */
@Serializable enum class CardEventPhase { UPCOMING, ACTIVE, CLAIM_ONLY, ENDED }

@Serializable enum class CardGrantSource { MATCH, CHECK_IN, EXCHANGE }

@Serializable enum class CardMilestoneState { LOCKED, CLAIMABLE, CLAIMED }

/** One card of a themed set. [weight] is its relative drop weight; images are served by the server. */
@Serializable data class CardEventCard(
    val code: String,
    val nameVi: String,
    val nameEn: String,
    val rarity: CardRarity,
    val weight: Int,
    val imageVersion: Int = 0
)

/**
 * Drop sources. Only casual/ranked online matches that are not tournament matches drop cards.
 * A player who intentionally leaves a started match never receives a card.
 */
@Serializable data class CardEventDropRules(
    val winChancePercent: Int = 100,
    val drawChancePercent: Int = 50,
    val lossChancePercent: Int = 50,
    val cardsPerMatchDrop: Int = 1,
    val matchTypes: Set<MatchType> = setOf(MatchType.CASUAL, MatchType.RANKED),
    val checkInCards: Int = 1
)

/** Duplicates exchange: [cost] spare copies become one missing card, never of [excludedRarities]. */
@Serializable data class CardEventExchangeRules(
    val cost: Int = 3,
    val excludedRarities: Set<CardRarity> = setOf(CardRarity.LEGENDARY)
)

@Serializable data class CardEventMilestone(
    val distinctCards: Int,
    val gold: Int = 0,
    val gems: Int = 0,
    val xp: Int = 0,
    val frameId: String? = null,
    val titleId: String? = null
)

@Serializable data class CardEventDefinition(
    val nameVi: String,
    val nameEn: String,
    val descriptionVi: String,
    val descriptionEn: String,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
    val claimEndsAtEpochMillis: Long,
    val cards: List<CardEventCard>,
    val milestones: List<CardEventMilestone>,
    val drops: CardEventDropRules = CardEventDropRules(),
    val exchange: CardEventExchangeRules = CardEventExchangeRules(),
    val accentColor: String = "#E0473B",
    val bannerVersion: Int = 0,
    /** Short theme word used in app copy ("Thẻ Noel", "Sự kiện Noel"); blank falls back to generic wording. */
    val themeVi: String = "",
    val themeEn: String = "",
    /** Push when the event starts and before drops and claims end (players can still opt out). */
    val pushEnabled: Boolean = true
)

@Serializable data class PlayerCardView(val code: String, val quantity: Int)

@Serializable data class CardMilestoneView(val milestone: CardEventMilestone, val state: CardMilestoneState)

@Serializable data class CardGrantView(
    val source: CardGrantSource,
    val sourceId: String,
    val cardCode: String,
    val quantity: Int,
    val grantedAtEpochMillis: Long
)

/** `GET /api/card-events/current`: the visible event (if any) with the caller's progress. */
@Serializable data class CardEventPlayerView(
    val eventId: String,
    val version: Long,
    val phase: CardEventPhase,
    val definition: CardEventDefinition,
    val cards: List<PlayerCardView>,
    val distinctOwned: Int,
    val spareCopies: Int,
    val exchangeAvailable: Boolean,
    val milestones: List<CardMilestoneView>,
    val recentGrants: List<CardGrantView>
)

@Serializable data class CardEventCurrentResponse(val event: CardEventPlayerView? = null, val serverNowEpochMillis: Long)

/**
 * [consume] lets the player choose which spare copies to spend (must total `exchange.cost`).
 * Empty keeps the server's automatic choice (most plentiful first), used by older apps.
 */
@Serializable data class CardEventExchangeRequest(val requestId: String, val consume: List<PlayerCardView> = emptyList())
@Serializable data class CardEventExchangeResponse(val grantedCardCode: String, val consumed: List<PlayerCardView>, val event: CardEventPlayerView)

@Serializable data class CardEventClaimRequest(val requestId: String)
@Serializable data class CardEventClaimResponse(val distinctCards: Int, val milestone: CardEventMilestone, val event: CardEventPlayerView)

@Serializable data class CardEventApiError(val code: String, val message: String)
