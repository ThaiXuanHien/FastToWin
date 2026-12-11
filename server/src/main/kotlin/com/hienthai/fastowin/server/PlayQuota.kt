package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.PlayQuotaSnapshot
import com.hienthai.fastowin.protocol.RewardedAdBonusStatus
import com.hienthai.fastowin.protocol.RewardedAdProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** FASTTOWIN_RANKED_PLAY_LIMIT=true brings back the old 20-a-day ranked limit (off since 11/12/2026). */
fun rankedPlayLimitConfigured(value: String? = System.getenv("FASTTOWIN_RANKED_PLAY_LIMIT")): Boolean =
    value?.trim()?.lowercase() == "true"

object PlayQuotaRules {
    /**
     * Shown to older apps as the daily ranked allowance. Since 11/12/2026 ranked matches are unlimited and spend no
     * quota (owner decision); like casual matches, only the first [RANKED_REWARDED_MATCHES] of the day pay Gold/XP.
     */
    const val BASE_MATCHES = 20
    const val REWARDED_AD_MATCHES = 2
    /** Casual matches per Vietnam day that pay Gold/XP; later casual matches still count for missions. */
    const val CASUAL_REWARDED_MATCHES = 20
    /** Ranked matches per Vietnam day that pay Gold/XP; every ranked match still counts for Elo. */
    const val RANKED_REWARDED_MATCHES = 20

    private val quotaZone = ZoneId.of("Asia/Bangkok")

    fun quotaDate(nowMillis: Long): LocalDate =
        Instant.ofEpochMilli(nowMillis).atZone(quotaZone).toLocalDate()

    fun nextResetAtEpochMillis(nowMillis: Long): Long =
        quotaDate(nowMillis)
            .plusDays(1)
            .atStartOfDay(quotaZone)
            .toInstant()
            .toEpochMilli()

    fun remaining(matchesConsumed: Int, bonusMatchesGranted: Int): Int =
        (BASE_MATCHES.toLong() + bonusMatchesGranted - matchesConsumed).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

    fun totalRemaining(daily: Int, banked: Long): Int =
        (daily + banked.coerceAtMost(Int.MAX_VALUE.toLong())).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

enum class PlayQuotaConsumptionStatus {
    CONSUMED,
    ALREADY_CONSUMED,
    EXHAUSTED
}

data class PlayQuotaConsumption(
    val status: PlayQuotaConsumptionStatus,
    val quotas: Map<String, PlayQuotaSnapshot>,
    val exhaustedUserIds: Set<String> = emptySet()
)

data class PlayQuotaCheck(
    val allowed: Boolean,
    val quotas: Map<String, PlayQuotaSnapshot>,
    val exhaustedUserIds: Set<String> = emptySet()
)

data class PlayQuotaGrant(
    val status: RewardedAdBonusStatus,
    val quota: PlayQuotaSnapshot
)

interface PlayQuotaRepository {
    /** Reserve atomically before the event gate; release must refund only this exact reservation's original day. */
    suspend fun prepareMatch(userIds: Set<String>, matchId: String, nowMillis: Long): PlayQuotaConsumption
    suspend fun finalizeMatch(userIds: Set<String>, matchId: String)
    suspend fun releaseMatch(userIds: Set<String>, matchId: String, durableMatchIds: Set<String>)
    /** Called before admission on startup. Durable active/pending/completed work wins over abandonment. */
    suspend fun recoverPreparedMatches(durableMatchIds: Set<String>)

    suspend fun getSnapshot(userId: String, nowMillis: Long): PlayQuotaSnapshot

    suspend fun canPlay(userIds: Set<String>, nowMillis: Long): PlayQuotaCheck

    suspend fun consumeMatch(
        userIds: Set<String>,
        matchId: String,
        nowMillis: Long
    ): PlayQuotaConsumption

    suspend fun grantRewardedAd(
        userId: String,
        provider: RewardedAdProvider,
        providerTransactionId: String,
        nowMillis: Long
    ): PlayQuotaGrant

    /** Casual matches that already paid Gold/XP to each player on the Vietnam day of [nowMillis]. */
    suspend fun casualRewardedToday(userIds: Set<String>, nowMillis: Long): Map<String, Int>

    /** Stores without a durable count (in-memory) learn of a paid casual match here; Postgres counts wallet rows. */
    /**
     * Counts a paid casual match toward today's reward cap. Settling the same [matchId] again (#219)
     * must not count it twice. Postgres needs nothing here: it counts the match's MATCH wallet rows.
     */
    suspend fun recordCasualRewards(userIds: Set<String>, matchId: String, nowMillis: Long) {}

    /** Ranked matches that already paid Gold/XP to each player on the Vietnam day of [nowMillis]. */
    suspend fun rankedRewardedToday(userIds: Set<String>, nowMillis: Long): Map<String, Int> = emptyMap()

    /** Like [recordCasualRewards] for paid ranked matches. */
    suspend fun recordRankedRewards(userIds: Set<String>, matchId: String, nowMillis: Long) {}
}

class InMemoryPlayQuotaRepository(
    private val rankedPlayLimit: Boolean = rankedPlayLimitConfigured()
) : PlayQuotaRepository {
    private val mutex = Mutex()
    private val dailyQuotas = mutableMapOf<DailyQuotaKey, MutableDailyQuota>()
    private val consumedMatches = mutableMapOf<MatchConsumptionKey, LocalDate>()
    private val reservations = mutableMapOf<String, Set<String>>()
    private val rewardedAdTransactions = mutableSetOf<RewardedAdTransactionKey>()
    private val casualRewards = mutableMapOf<DailyQuotaKey, Int>()
    private val casualRewardedMatches = mutableSetOf<Pair<String, String>>()

    override suspend fun casualRewardedToday(userIds: Set<String>, nowMillis: Long): Map<String, Int> = mutex.withLock {
        val date = PlayQuotaRules.quotaDate(nowMillis)
        userIds.associateWith { casualRewards[DailyQuotaKey(it, date)] ?: 0 }
    }

    override suspend fun recordCasualRewards(userIds: Set<String>, matchId: String, nowMillis: Long) = mutex.withLock {
        val date = PlayQuotaRules.quotaDate(nowMillis)
        userIds.filter { casualRewardedMatches.add(it to matchId) }.forEach { casualRewards.merge(DailyQuotaKey(it, date), 1, Int::plus) }
    }

    private val rankedRewards = mutableMapOf<DailyQuotaKey, Int>()
    private val rankedRewardedMatches = mutableSetOf<Pair<String, String>>()

    override suspend fun rankedRewardedToday(userIds: Set<String>, nowMillis: Long): Map<String, Int> = mutex.withLock {
        val date = PlayQuotaRules.quotaDate(nowMillis)
        userIds.associateWith { rankedRewards[DailyQuotaKey(it, date)] ?: 0 }
    }

    override suspend fun recordRankedRewards(userIds: Set<String>, matchId: String, nowMillis: Long) = mutex.withLock {
        val date = PlayQuotaRules.quotaDate(nowMillis)
        userIds.filter { rankedRewardedMatches.add(it to matchId) }.forEach { rankedRewards.merge(DailyQuotaKey(it, date), 1, Int::plus) }
    }

    override suspend fun getSnapshot(userId: String, nowMillis: Long): PlayQuotaSnapshot = mutex.withLock {
        snapshot(userId, nowMillis)
    }

    override suspend fun canPlay(userIds: Set<String>, nowMillis: Long): PlayQuotaCheck = mutex.withLock {
        require(userIds.isNotEmpty()) { "At least one user is required." }
        val quotas = userIds.associateWith { userId -> snapshot(userId, nowMillis) }
        val exhaustedUserIds = quotas.filterValues { it.remainingMatches <= 0 }.keys
        PlayQuotaCheck(
            allowed = exhaustedUserIds.isEmpty(),
            quotas = quotas,
            exhaustedUserIds = exhaustedUserIds
        )
    }

    override suspend fun consumeMatch(
        userIds: Set<String>,
        matchId: String,
        nowMillis: Long
    ): PlayQuotaConsumption = consume(userIds, matchId, nowMillis, false)

    override suspend fun prepareMatch(userIds: Set<String>, matchId: String, nowMillis: Long): PlayQuotaConsumption =
        consume(userIds, matchId, nowMillis, true)

    private suspend fun consume(userIds: Set<String>, matchId: String, nowMillis: Long, reserved: Boolean): PlayQuotaConsumption = mutex.withLock {
        require(userIds.isNotEmpty()) { "At least one user is required." }
        require(matchId.isNotBlank()) { "Match ID must not be blank." }
        val existingParticipants = consumedMatches.keys.filter { it.matchId == matchId }.map { it.userId }.toSet()
        check(existingParticipants.isEmpty() || existingParticipants == userIds) { "Quota match participants changed" }

        val receiptKeys = userIds.mapTo(mutableSetOf()) { MatchConsumptionKey(it, matchId) }
        val existingReceiptCount = receiptKeys.count(consumedMatches::contains)
        if (existingReceiptCount == receiptKeys.size) {
            return@withLock PlayQuotaConsumption(
                status = PlayQuotaConsumptionStatus.ALREADY_CONSUMED,
                quotas = userIds.associateWith { userId -> snapshot(userId, nowMillis) }
            )
        }
        check(existingReceiptCount == 0) { "Partial quota consumption detected for match $matchId." }

        val currentQuotas = userIds.associateWith { userId -> snapshot(userId, nowMillis) }
        val exhaustedUserIds = currentQuotas.filterValues { it.remainingMatches <= 0 }.keys
        if (exhaustedUserIds.isNotEmpty()) {
            return@withLock PlayQuotaConsumption(
                status = PlayQuotaConsumptionStatus.EXHAUSTED,
                quotas = currentQuotas,
                exhaustedUserIds = exhaustedUserIds
            )
        }

        val quotaDate = PlayQuotaRules.quotaDate(nowMillis)
        userIds.forEach { userId ->
            dailyQuota(userId, quotaDate).matchesConsumed++
        }
        receiptKeys.forEach { consumedMatches[it] = quotaDate }
        if (reserved) reservations[matchId] = userIds.toSet()
        PlayQuotaConsumption(
            status = PlayQuotaConsumptionStatus.CONSUMED,
            quotas = userIds.associateWith { userId -> snapshot(userId, nowMillis) }
        )
    }

    override suspend fun finalizeMatch(userIds: Set<String>, matchId: String) = mutex.withLock {
        reservations[matchId]?.let { check(it == userIds); reservations.remove(matchId) }
        Unit
    }

    override suspend fun releaseMatch(userIds: Set<String>, matchId: String, durableMatchIds: Set<String>) = mutex.withLock {
        release(userIds, matchId, durableMatchIds)
    }

    override suspend fun recoverPreparedMatches(durableMatchIds: Set<String>) = mutex.withLock {
        reservations.toMap().forEach { (match, users) -> release(users, match, durableMatchIds) }
    }

    private fun release(userIds: Set<String>, matchId: String, durableMatchIds: Set<String>) {
        val reserved = reservations[matchId] ?: return
        check(reserved == userIds) { "Reservation participants changed" }
        if (matchId !in durableMatchIds) reserved.forEach { user ->
            val date = consumedMatches.remove(MatchConsumptionKey(user, matchId)) ?: error("Missing reservation receipt")
            dailyQuota(user, date).matchesConsumed--
        }
        reservations.remove(matchId)
    }

    override suspend fun grantRewardedAd(
        userId: String,
        provider: RewardedAdProvider,
        providerTransactionId: String,
        nowMillis: Long
    ): PlayQuotaGrant = mutex.withLock {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        require(providerTransactionId.isNotBlank()) { "Provider transaction ID must not be blank." }

        val transactionKey = RewardedAdTransactionKey(provider, providerTransactionId)
        if (!rewardedAdTransactions.add(transactionKey)) {
            return@withLock PlayQuotaGrant(
                status = RewardedAdBonusStatus.ALREADY_GRANTED,
                quota = snapshot(userId, nowMillis)
            )
        }

        dailyQuota(userId, PlayQuotaRules.quotaDate(nowMillis)).bonusMatchesGranted +=
            PlayQuotaRules.REWARDED_AD_MATCHES
        PlayQuotaGrant(
            status = RewardedAdBonusStatus.GRANTED,
            quota = snapshot(userId, nowMillis)
        )
    }

    private fun snapshot(userId: String, nowMillis: Long): PlayQuotaSnapshot {
        val quotaDate = PlayQuotaRules.quotaDate(nowMillis)
        val quota = dailyQuota(userId, quotaDate)
        return PlayQuotaSnapshot(
            quotaDate = quotaDate.toString(),
            baseMatches = PlayQuotaRules.BASE_MATCHES,
            matchesConsumed = quota.matchesConsumed,
            bonusMatchesGranted = quota.bonusMatchesGranted,
            remainingMatches = PlayQuotaRules.remaining(
                matchesConsumed = quota.matchesConsumed,
                bonusMatchesGranted = quota.bonusMatchesGranted
            ),
            nextResetAtEpochMillis = PlayQuotaRules.nextResetAtEpochMillis(nowMillis),
            casualRewardedMatches = casualRewards[DailyQuotaKey(userId, quotaDate)] ?: 0,
            casualRewardLimit = PlayQuotaRules.CASUAL_REWARDED_MATCHES,
            rankedRewardedMatches = if (rankedPlayLimit) 0 else rankedRewards[DailyQuotaKey(userId, quotaDate)] ?: 0,
            rankedRewardLimit = if (rankedPlayLimit) 0 else PlayQuotaRules.RANKED_REWARDED_MATCHES
        )
    }

    private fun dailyQuota(userId: String, quotaDate: LocalDate): MutableDailyQuota =
        dailyQuotas.getOrPut(DailyQuotaKey(userId, quotaDate)) { MutableDailyQuota() }

    private data class DailyQuotaKey(val userId: String, val quotaDate: LocalDate)
    private data class MatchConsumptionKey(val userId: String, val matchId: String)
    private data class RewardedAdTransactionKey(
        val provider: RewardedAdProvider,
        val providerTransactionId: String
    )

    private data class MutableDailyQuota(
        var matchesConsumed: Int = 0,
        var bonusMatchesGranted: Int = 0
    )
}
