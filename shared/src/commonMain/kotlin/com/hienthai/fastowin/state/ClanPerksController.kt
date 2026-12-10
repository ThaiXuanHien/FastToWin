package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.ClanPerksApiException
import com.hienthai.fastowin.data.network.ClanPerksGateway
import com.hienthai.fastowin.protocol.ClanChestReward
import com.hienthai.fastowin.protocol.ClanPerksResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ClanPerksUiState(
    val perks: ClanPerksResponse? = null,
    val isLoading: Boolean = false,
    val isClaiming: Boolean = false,
    /** The chest just opened: shown in the reward popup until dismissed. */
    val openedReward: ClanChestReward? = null,
    val error: String? = null
)

/** ADR 0004: reads the player's clan perks and opens the daily chest. Never computes perks or rewards itself. */
class ClanPerksController(private val gateway: ClanPerksGateway) {
    private var account: String? = null
    private var clan: String? = null
    private var generation = 0L
    private var closed = false
    private val mutableState = MutableStateFlow(ClanPerksUiState())
    val state: StateFlow<ClanPerksUiState> = mutableState.asStateFlow()

    /** A different account or clan drops everything read for the previous one. */
    fun setContext(account: String?, clan: String?) {
        if (closed || (this.account == account && this.clan == clan)) return
        this.account = account
        this.clan = clan
        generation++
        mutableState.value = ClanPerksUiState()
    }

    suspend fun refresh() {
        if (closed || account == null || clan == null) return
        val fence = generation
        mutableState.value = mutableState.value.copy(isLoading = true, error = null)
        try {
            val perks = gateway.perks()
            if (generation == fence && !closed) mutableState.value = mutableState.value.copy(perks = perks.takeIf { it.clanId == clan })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (generation == fence && !closed) mutableState.value = mutableState.value.copy(error = (error as? ClanPerksApiException)?.code ?: "NETWORK_ERROR")
        } finally {
            if (generation == fence && !closed) mutableState.value = mutableState.value.copy(isLoading = false)
        }
    }

    /** Returns the new Gold/Gem balances when the chest opened, so the wallet can update at once. */
    suspend fun claimChest(): Pair<Int, Int>? {
        if (closed || account == null || clan == null || mutableState.value.isClaiming) return null
        val fence = generation
        mutableState.value = mutableState.value.copy(isClaiming = true, error = null)
        return try {
            val result = gateway.claimChest()
            if (generation != fence || closed) return null
            mutableState.value = mutableState.value.copy(perks = result.perks, openedReward = result.reward)
            result.gold to result.gems
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (generation == fence && !closed) mutableState.value = mutableState.value.copy(error = (error as? ClanPerksApiException)?.code ?: "NETWORK_ERROR")
            // The chest may have changed state (claimed elsewhere, new day): read it again.
            if (generation == fence && !closed) refresh()
            null
        } finally {
            if (generation == fence && !closed) mutableState.value = mutableState.value.copy(isClaiming = false)
        }
    }

    fun dismissReward() { mutableState.value = mutableState.value.copy(openedReward = null) }

    fun close() {
        if (closed) return
        closed = true
        generation++
        mutableState.value = ClanPerksUiState()
        gateway.close()
    }
}
