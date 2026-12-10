package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventCard
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.server.MatchOutcome
import java.nio.ByteBuffer
import java.security.MessageDigest

internal const val CARD_EVENT_MIN_CARDS = 4
internal const val CARD_EVENT_MAX_CARDS = 12
private const val MAX_THEME = 16
private const val MAX_NAME = 80
private const val MAX_DESCRIPTION = 2000
private val CARD_CODE = Regex("^[a-z0-9]+(_[a-z0-9]+)*$")
private val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
private val FRAME_ID = Regex("^frame_[a-z0-9]+(_[a-z0-9]+)*$")
private val TITLE_ID = Regex("^title_[a-z0-9]+(_[a-z0-9]+)*$")

/**
 * Pure rules for card events. Every random draw comes from a SHA-256 seed over stable identifiers,
 * so a retried settlement or request produces the same card and never a second, different one.
 */
internal object CardEventRules {
    fun phase(definition: CardEventDefinition, now: Long): CardEventPhase = when {
        now < definition.startsAtEpochMillis -> CardEventPhase.UPCOMING
        now < definition.endsAtEpochMillis -> CardEventPhase.ACTIVE
        now < definition.claimEndsAtEpochMillis -> CardEventPhase.CLAIM_ONLY
        else -> CardEventPhase.ENDED
    }

    /** Returns human-readable problems; empty means the definition can be scheduled. */
    fun validate(definition: CardEventDefinition): List<String> = buildList {
        fun text(value: String, field: String, max: Int) {
            if (value.isBlank()) add("$field is required.")
            if (value.codePointCount(0, value.length) > max) add("$field is longer than $max characters.")
            if (value.any { it.isISOControl() && it != '\n' }) add("$field contains control characters.")
        }
        text(definition.nameVi, "nameVi", MAX_NAME); text(definition.nameEn, "nameEn", MAX_NAME)
        text(definition.descriptionVi, "descriptionVi", MAX_DESCRIPTION); text(definition.descriptionEn, "descriptionEn", MAX_DESCRIPTION)
        if (!(definition.startsAtEpochMillis < definition.endsAtEpochMillis && definition.endsAtEpochMillis <= definition.claimEndsAtEpochMillis))
            add("Times must satisfy start < end <= claim end.")
        if (!COLOR.matches(definition.accentColor)) add("accentColor must be #RRGGBB.")
        listOf(definition.themeVi to "themeVi", definition.themeEn to "themeEn").forEach { (value, field) ->
            if (value.length > MAX_THEME || value != value.trim() || value.any { it.isISOControl() }) add("$field must be at most $MAX_THEME characters.")
        }
        val cards = definition.cards
        if (cards.size !in CARD_EVENT_MIN_CARDS..CARD_EVENT_MAX_CARDS) add("An event needs $CARD_EVENT_MIN_CARDS-$CARD_EVENT_MAX_CARDS cards.")
        if (cards.map { it.code }.toSet().size != cards.size) add("Card codes must be unique.")
        cards.forEach { card ->
            if (!CARD_CODE.matches(card.code) || card.code.length > 40 || card.code == "banner") add("Invalid card code ${card.code}.")
            text(card.nameVi, "card ${card.code} nameVi", MAX_NAME); text(card.nameEn, "card ${card.code} nameEn", MAX_NAME)
            if (card.weight !in 1..1_000_000) add("Card ${card.code} weight must be 1-1000000.")
        }
        val drops = definition.drops
        listOf(drops.winChancePercent, drops.drawChancePercent, drops.lossChancePercent).forEach {
            if (it !in 0..100) add("Drop chances must be 0-100.")
        }
        if (drops.cardsPerMatchDrop !in 1..5) add("cardsPerMatchDrop must be 1-5.")
        if (drops.checkInCards !in 0..5) add("checkInCards must be 0-5.")
        if (drops.matchTypes.isEmpty()) add("At least one match type must drop cards.")
        if (definition.exchange.cost !in 2..10) add("Exchange cost must be 2-10.")
        val milestones = definition.milestones
        if (milestones.isEmpty()) add("At least one milestone is required.")
        if (milestones.map { it.distinctCards }.toSet().size != milestones.size) add("Milestones must have distinct card counts.")
        milestones.forEach { milestone ->
            if (milestone.distinctCards !in 1..cards.size) add("Milestone ${milestone.distinctCards} exceeds the card count.")
            if (listOf(milestone.gold, milestone.gems, milestone.xp).any { it !in 0..1_000_000 }) add("Milestone rewards must be 0-1000000.")
            if (milestone.frameId?.let(FRAME_ID::matches) == false || (milestone.frameId?.length ?: 0) > 32) add("Invalid frame id.")
            if (milestone.titleId?.let(TITLE_ID::matches) == false || (milestone.titleId?.length ?: 0) > 32) add("Invalid title id.")
            if (milestone.gold == 0 && milestone.gems == 0 && milestone.xp == 0 && milestone.frameId == null && milestone.titleId == null)
                add("Milestone ${milestone.distinctCards} has no reward.")
        }
    }

    /** Cards a finished match drops for one player; empty when the match is not eligible. */
    fun matchDrop(
        definition: CardEventDefinition, eventId: String, matchId: String, playerId: String,
        matchType: MatchType, outcome: MatchOutcome, intentionalLeave: Boolean, tournamentMatch: Boolean, endedAt: Long,
        /** ADR 0004: the clan perk's floor for the draw/loss chance (0 = none). */
        clanDrawLossChancePercent: Int = 0
    ): List<String> {
        if (tournamentMatch || intentionalLeave || matchType !in definition.drops.matchTypes) return emptyList()
        if (phase(definition, endedAt) != CardEventPhase.ACTIVE) return emptyList()
        val chance = when (outcome) {
            MatchOutcome.WIN -> definition.drops.winChancePercent
            MatchOutcome.DRAW -> maxOf(definition.drops.drawChancePercent, clanDrawLossChancePercent)
            MatchOutcome.LOSS -> maxOf(definition.drops.lossChancePercent, clanDrawLossChancePercent)
        }.coerceAtMost(100)
        val seed = "match|$eventId|$matchId|$playerId"
        if (roll(seed, 0) % 100 >= chance) return emptyList()
        return (1..definition.drops.cardsPerMatchDrop).map { pick(definition.cards, roll(seed, it)).code }
    }

    fun checkInDrop(definition: CardEventDefinition, eventId: String, playerId: String, date: String, at: Long): List<String> {
        if (phase(definition, at) != CardEventPhase.ACTIVE) return emptyList()
        val seed = "check-in|$eventId|$playerId|$date"
        return (1..definition.drops.checkInCards).map { pick(definition.cards, roll(seed, it)).code }
    }

    /** Spare copies (beyond the first of each card) that can feed an exchange. */
    fun spareCopies(owned: Map<String, Int>): Int = owned.values.sumOf { (it - 1).coerceAtLeast(0) }

    fun exchangeCandidates(definition: CardEventDefinition, owned: Map<String, Int>): List<CardEventCard> =
        definition.cards.filter { (owned[it.code] ?: 0) == 0 && it.rarity !in definition.exchange.excludedRarities }

    /**
     * Chooses which spare copies to spend: the most plentiful first, then the most common
     * card (highest weight), then code order, so a player keeps their rarer spares longest.
     */
    fun exchangeConsumption(definition: CardEventDefinition, owned: Map<String, Int>): Map<String, Int> {
        val spares = owned.mapValues { (it.value - 1).coerceAtLeast(0) }.toMutableMap()
        val weightOf = definition.cards.associate { it.code to it.weight }
        val consumed = linkedMapOf<String, Int>()
        repeat(definition.exchange.cost) {
            val next = spares.filterValues { it > 0 }.keys.sortedWith(
                compareByDescending<String> { spares.getValue(it) }.thenByDescending { weightOf[it] ?: 0 }.thenBy { it }
            ).firstOrNull() ?: return emptyMap()
            spares[next] = spares.getValue(next) - 1
            consumed[next] = (consumed[next] ?: 0) + 1
        }
        return consumed
    }

    /**
     * Validates a player's own choice of spare copies: known cards, positive counts, never the last copy,
     * and exactly `exchange.cost` in total. Returns null when the choice is not allowed.
     */
    fun chosenConsumption(definition: CardEventDefinition, owned: Map<String, Int>, choice: List<PlayerCardView>): Map<String, Int>? {
        if (choice.isEmpty() || choice.size > definition.cards.size) return null
        val codes = definition.cards.map { it.code }.toSet()
        val consumed = linkedMapOf<String, Int>()
        for (item in choice) {
            if (item.code !in codes || item.quantity !in 1..definition.exchange.cost || item.code in consumed) return null
            consumed[item.code] = item.quantity
        }
        if (consumed.values.sum() != definition.exchange.cost) return null
        return consumed.takeIf { it.all { (code, count) -> (owned[code] ?: 0) - 1 >= count } }
    }

    fun exchangePick(candidates: List<CardEventCard>, eventId: String, playerId: String, requestId: String): CardEventCard =
        pick(candidates, roll("exchange|$eventId|$playerId|$requestId", 0))

    private fun pick(cards: List<CardEventCard>, roll: Long): CardEventCard {
        val total = cards.sumOf { it.weight.toLong() }
        var target = roll % total
        for (card in cards) {
            target -= card.weight
            if (target < 0) return card
        }
        return cards.last()
    }

    private fun roll(seed: String, index: Int): Long {
        val digest = MessageDigest.getInstance("SHA-256").digest("$seed|$index".toByteArray(Charsets.UTF_8))
        return ByteBuffer.wrap(digest, 0, 8).long and Long.MAX_VALUE
    }
}
