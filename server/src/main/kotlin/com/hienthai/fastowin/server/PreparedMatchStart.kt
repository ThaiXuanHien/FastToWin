package com.hienthai.fastowin.server

/** Immutable admission identity, with the durable payload retained after an uncertain write. */
internal class PreparedMatchStart(
    val roomId: String,
    val matchId: String,
    val previousMatchId: String,
    val sequence: Long,
    val playerIds: Set<String>,
    val requesterId: String,
    val fromMatchmaking: Boolean = false,
    /** Spends the daily play quota: only ranked matches, and only while the old ranked limit is on. */
    val chargesQuota: Boolean = false,
    /** Decides which daily reward cap applies (casual or ranked). */
    val matchType: com.hienthai.fastowin.protocol.MatchType = com.hienthai.fastowin.protocol.MatchType.CASUAL,
    var consumption: PlayQuotaConsumption? = null,
    var candidate: StoredActiveRoom? = null
)
