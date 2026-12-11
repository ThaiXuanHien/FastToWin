package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.LuckyWheelApiException
import com.hienthai.fastowin.data.network.LuckyWheelGateway
import com.hienthai.fastowin.protocol.LuckyWheelGrant
import com.hienthai.fastowin.protocol.LuckyWheelRewardKind
import com.hienthai.fastowin.protocol.LuckyWheelSlot
import com.hienthai.fastowin.protocol.LuckyWheelSpinResponse
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.LuckyWheelSpinView
import com.hienthai.fastowin.protocol.LuckyWheelStateResponse
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LuckyWheelControllerTest {
    private val now = 1_800_000_000_000L
    private val slots = List(8) { LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 1250, amount = 100) }

    private fun view(free: Int = 1, credits: Int = 0, adLeft: Int = 3) = LuckyWheelStateResponse(
        available = true, configVersion = 1, slots = slots, freeSpinsLeft = free, adSpinsLeft = adLeft, adSpinsPerDay = 3,
        adCredits = credits, nextResetEpochMillis = now + 3_600_000, serverNowEpochMillis = now + 5_000
    )

    private class FakeGateway(var state: LuckyWheelStateResponse) : LuckyWheelGateway {
        val spins = mutableListOf<Pair<String, LuckyWheelSpinSource>>()
        var failures = ArrayDeque<String>()
        override suspend fun state() = state
        override suspend fun spin(requestId: String, source: LuckyWheelSpinSource): LuckyWheelSpinResponse {
            spins += requestId to source
            failures.removeFirstOrNull()?.let { throw LuckyWheelApiException(it) }
            state = if (source == LuckyWheelSpinSource.FREE) state.copy(freeSpinsLeft = 0) else state.copy(adCredits = state.adCredits - 1)
            return LuckyWheelSpinResponse(LuckyWheelSpinView("spin-${spins.size}", source, 3, 1, LuckyWheelGrant(gold = 100), 0), state)
        }
    }

    /** ADR 0006: spends free, then ad credits, then mission bonus spins, then bought spins. */
    private class BonusGateway(var state: LuckyWheelStateResponse) : LuckyWheelGateway {
        val calls = mutableListOf<String>()
        override suspend fun state() = state
        private fun answer(kind: String, next: LuckyWheelStateResponse): LuckyWheelSpinResponse {
            calls += kind; state = next
            return LuckyWheelSpinResponse(LuckyWheelSpinView("spin-${calls.size}", LuckyWheelSpinSource.AD, 1, 1, LuckyWheelGrant(gold = 100), 0, bonus = kind == "bonus"), state)
        }
        override suspend fun spin(requestId: String, source: LuckyWheelSpinSource) =
            if (source == LuckyWheelSpinSource.FREE) answer("free", state.copy(freeSpinsLeft = 0)) else answer("ad", state.copy(adCredits = state.adCredits - 1))
        override suspend fun spinBonus(requestId: String) = answer("bonus", state.copy(bonusSpins = state.bonusSpins - 1))
        override suspend fun spinBought(requestId: String) = answer("bought", state.copy(boughtSpins = state.boughtSpins - 1))
    }

    @Test
    fun `mission bonus spins go after free and ad spins but before bought ones and light the home dot`() = runTest {
        val gateway = BonusGateway(view(free = 1, credits = 1).copy(bonusSpins = 1, boughtSpins = 1))
        var n = 0
        val wheel = LuckyWheelController(gateway, {}, nowMillis = { now }, newRequestId = { "req-${++n}" }).also { it.setContext("user-1") }
        wheel.refresh()
        repeat(4) { wheel.spin(); wheel.onLanded(); wheel.dismissResult() }
        assertEquals(listOf("free", "ad", "bonus", "bought"), gateway.calls)
        assertFalse(wheel.state.value.canSpin)
        val onlyBonus = BonusGateway(view(free = 0, credits = 0).copy(bonusSpins = 2))
        val other = LuckyWheelController(onlyBonus, {}, nowMillis = { now }).also { it.setContext("user-1") }
        other.refresh()
        assertTrue(other.state.value.hasWaitingSpin && other.state.value.canSpin)
        assertEquals(2, other.state.value.bonusSpins)
    }

    private fun controller(gateway: FakeGateway, paid: () -> Unit = {}): LuckyWheelController {
        var n = 0
        return LuckyWheelController(gateway, paid, nowMillis = { now }, newRequestId = { "req-${++n}" }).also { it.setContext("user-1") }
    }

    @Test
    fun `the result is shown only after the wheel lands, then the wallet reloads`() = runTest {
        val gateway = FakeGateway(view())
        var paid = 0
        val wheel = controller(gateway) { paid++ }
        wheel.refresh()
        assertEquals(5_000, wheel.state.value.clockOffsetMillis)
        assertTrue(wheel.state.value.canSpin && wheel.state.value.hasWaitingSpin)
        wheel.spin()
        assertEquals(listOf("req-1" to LuckyWheelSpinSource.FREE), gateway.spins)
        assertEquals(3, wheel.state.value.landing?.slotIndex)
        assertNull(wheel.state.value.result)
        assertTrue(wheel.state.value.isSpinning)
        wheel.spin() // ignored while the wheel turns
        assertEquals(1, gateway.spins.size)
        wheel.onLanded()
        assertEquals("spin-1", wheel.state.value.result?.id)
        assertFalse(wheel.state.value.isSpinning)
        assertEquals(1, paid)
        assertFalse(wheel.state.value.hasWaitingSpin)
        wheel.dismissResult()
        assertNull(wheel.state.value.result)
    }

    @Test
    fun `a lost answer is retried with the same request id, a refusal starts over`() = runTest {
        val gateway = FakeGateway(view())
        gateway.failures.addAll(listOf("NETWORK_ERROR", "LUCKY_WHEEL_NO_FREE_SPIN"))
        val wheel = controller(gateway)
        wheel.refresh()
        wheel.spin()
        assertEquals("NETWORK_ERROR", wheel.state.value.actionError)
        assertFalse(wheel.state.value.isSpinning)
        wheel.spin()
        assertEquals(listOf("req-1", "req-1"), gateway.spins.map { it.first }, "same id after a lost answer")
        assertEquals("LUCKY_WHEEL_NO_FREE_SPIN", wheel.state.value.actionError)
        wheel.clearError()
        wheel.spin()
        assertEquals("req-2", gateway.spins.last().first, "a refused request is not reused")
    }

    @Test
    fun `free spin goes first, then earned ad spins, and nothing to spin does nothing`() = runTest {
        val gateway = FakeGateway(view(free = 1, credits = 1))
        val wheel = controller(gateway)
        wheel.refresh()
        wheel.spin(); wheel.onLanded()
        wheel.spin(); wheel.onLanded()
        assertEquals(listOf(LuckyWheelSpinSource.FREE, LuckyWheelSpinSource.AD), gateway.spins.map { it.second })
        assertFalse(wheel.state.value.canSpin)
        wheel.spin()
        assertEquals(2, gateway.spins.size)
        // A verified wheel ad adds a credit; the wheel reloads it.
        gateway.state = gateway.state.copy(adCredits = 1, adSpinsLeft = 1)
        wheel.onAdCredited()
        assertTrue(wheel.state.value.canSpin)
    }

    @Test
    fun `switching account forgets the previous player's wheel`() = runTest {
        val gateway = FakeGateway(view())
        val wheel = controller(gateway)
        wheel.refresh()
        wheel.setContext("user-2")
        assertNull(wheel.state.value.view)
        assertFalse(wheel.state.value.loaded)
    }
}
