package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.MatchType
import kotlinx.serialization.Serializable

@Serializable
enum class MatchOutcome {
    WIN,
    LOSS,
    DRAW
}

@Serializable
data class CompletedMatchPlayer(
    val playerId: String,
    val displayName: String,
    val score: Int,
    val outcome: MatchOutcome,
    val intentionalLeave: Boolean = false,
    val rewardCapped: Boolean = false
)

@Serializable
enum class SelectionResult {
    ACCEPTED,
    REJECTED
}

@Serializable
data class MatchSelectionEvent(
    val playerId: String,
    val requestId: String,
    val number: Int,
    val expectedNumber: Int,
    val result: SelectionResult,
    val occurredAtMillis: Long,
    val sequence: Int
)

@Serializable
data class CompletedMatch(
    val matchId: String,
    val roomName: String,
    val gameMode: ProtocolGameMode,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val winnerPlayerId: String?,
    val players: List<CompletedMatchPlayer>,
    val events: List<MatchSelectionEvent> = emptyList(),
    val matchType: MatchType = MatchType.RANKED,
    val eventRewards: com.hienthai.fastowin.protocol.MatchRewardEventSnapshot = com.hienthai.fastowin.protocol.MatchRewardEventSnapshot(),
    val roomId: String? = null,
    val clanLevels: Map<String, Int> = emptyMap(),
    /** Tournament bracket matches never drop event cards (issue #173). */
    val tournamentMatch: Boolean = false,
    /**
     * ADR 0003: a casual match against the server bot. Pays half the casual reward and counts for missions and
     * event cards, but never touches Elo, win stats, match history, clans or referrals. Only humans are listed.
     */
    val botMatch: Boolean = false
)

/**
 * ADR 0004: what a saved match changed in clans, for the engine to announce after the commit.
 * [levelUps]: clan id -> the level it reached. [chestsReady]: clan id -> members who can now open today's chest.
 */
data class ClanMatchEvents(
    val levelUps: Map<String, Int> = emptyMap(),
    val chestsReady: Map<String, List<String>> = emptyMap(),
    /** #219: the match was already settled earlier, so this save changed nothing. */
    val alreadySettled: Boolean = false
)

fun interface MatchResultRepository {
    suspend fun save(match: CompletedMatch)

    /** Saves like [save] and reports the clan changes; stores without clans report none. */
    suspend fun saveReportingClanEvents(match: CompletedMatch): ClanMatchEvents {
        save(match)
        return ClanMatchEvents()
    }
}

object NoOpMatchResultRepository : MatchResultRepository {
    override suspend fun save(match: CompletedMatch) = Unit
}
