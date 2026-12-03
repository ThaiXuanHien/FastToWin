package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.AvatarFrameDefinition
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventState
import com.hienthai.fastowin.protocol.TitleDefinition
import kotlinx.serialization.Serializable

/**
 * What an admin may still change: everything before the event starts, only the safe fields
 * (texts, artwork, accent colour, later end times) while it runs, nothing once it is over.
 */
@Serializable enum class CardEventEditScope { FULL, SAFE, NONE }

@Serializable data class CardEventAdminSummary(
    val id: String,
    val version: Long,
    val state: CardEventState,
    /** Derived from server time for SCHEDULED events; null for drafts and cancelled events. */
    val phase: CardEventPhase? = null,
    val nameVi: String,
    val nameEn: String,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
    val claimEndsAtEpochMillis: Long,
    val cardCount: Int,
    val accentColor: String,
    val bannerVersion: Int,
    val updatedAtEpochMillis: Long,
    val publishedAtEpochMillis: Long? = null
)

@Serializable data class CardEventAdminView(
    val id: String,
    val version: Long,
    val state: CardEventState,
    val phase: CardEventPhase? = null,
    val editScope: CardEventEditScope,
    val definition: CardEventDefinition,
    /** Uploaded artwork by key (card code or `banner`) with its cache version. */
    val images: Map<String, Int>,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val publishedAtEpochMillis: Long? = null
)

@Serializable data class CardEventAdminList(val items: List<CardEventAdminSummary>, val serverNowEpochMillis: Long)

/** Create (expectedVersion 0) or update a definition. Image versions in [definition] are ignored. */
@Serializable data class CardEventDraftRequest(val expectedVersion: Long, val reason: String, val definition: CardEventDefinition)

@Serializable data class CardEventMutationRequest(val expectedVersion: Long, val reason: String)

@Serializable data class CardEventImageRequest(val expectedVersion: Long, val reason: String, val pngBase64: String)

/** Publish readiness: [problems] must be empty before the event can be scheduled. */
@Serializable data class CardEventPreview(
    val event: CardEventAdminView,
    val problems: List<String>,
    val overlaps: List<CardEventAdminSummary>,
    /** Chance (0-100) that one dropped card is each code; exchange odds exclude [CardEventDefinition.exchange] rarities. */
    val dropPercent: Map<String, Double>,
    val serverNowEpochMillis: Long
)

@Serializable data class CardEventCount(val key: Int, val players: Int)
@Serializable data class CardEventCardStats(val code: String, val owners: Int, val copies: Long)

@Serializable data class CardEventStats(
    val eventId: String,
    /** Players who received at least one card. */
    val participants: Int,
    /** How many players own exactly [CardEventCount.key] different cards (zero omitted). */
    val distinctCards: List<CardEventCount>,
    /** Claims per milestone, keyed by its distinct-card threshold. */
    val milestoneClaims: List<CardEventCount>,
    val exchanges: Int,
    val grantsBySource: Map<String, Int>,
    val cards: List<CardEventCardStats>,
    val serverNowEpochMillis: Long
)

/** Frames and titles a milestone can award, for the admin pickers. */
@Serializable data class CardEventRewardCatalog(val frames: List<AvatarFrameDefinition>, val titles: List<TitleDefinition>)
