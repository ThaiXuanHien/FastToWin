package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.ReferralApiException
import com.hienthai.fastowin.data.network.ReferralGateway
import com.hienthai.fastowin.protocol.ReferralClaimResponse
import com.hienthai.fastowin.protocol.ReferralOwnProgress
import com.hienthai.fastowin.protocol.ReferralReward
import com.hienthai.fastowin.protocol.ReferralSummary
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferralControllerTest {
    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1_000

    private fun summary(open: Boolean = true, invitedBy: ReferralOwnProgress? = null) = ReferralSummary(
        enabled = true, code = "OWNCODE123", link = "https://fasttowin.xyz/invite/OWNCODE123",
        inviterReward = ReferralReward(500), newPlayerReward = ReferralReward(300), monthlyLimit = 5, rewardedThisMonth = 0,
        invitedBy = invitedBy, claimOpenUntilEpochMillis = if (open) now + 5 * day + 1 else null
    )

    private class FakeGateway(var summary: ReferralSummary) : ReferralGateway {
        val claims = mutableListOf<String>()
        var failure: String? = null
        override suspend fun summary() = summary
        override suspend fun claim(code: String): ReferralClaimResponse {
            claims += code
            failure?.let { throw ReferralApiException(it) }
            summary = summary.copy(claimOpenUntilEpochMillis = null, invitedBy = ReferralOwnProgress("Khoa", 0, true, false))
            return ReferralClaimResponse(summary, "Khoa")
        }
    }

    @Test
    fun `a linked code is claimed once the account is known to be in its window`() = runTest {
        val gateway = FakeGateway(summary())
        val store = InMemoryPendingReferralCodeStore()
        var claimed = 0
        val controller = ReferralController(gateway, store) { claimed++ }
        controller.offerCode(" khoa2026ab ")
        assertEquals("KHOA2026AB", store.load())
        assertEquals(emptyList(), gateway.claims) // not signed in yet

        controller.setContext("user-1")
        assertEquals("KHOA2026AB", controller.state.value.draftCode)
        controller.refresh()
        assertEquals(listOf("KHOA2026AB"), gateway.claims)
        assertNull(store.load())
        assertEquals("Khoa", controller.state.value.claimedInviterName)
        assertFalse(controller.state.value.canClaim)
        assertEquals(1, claimed)
        controller.dismissClaimed()
        assertNull(controller.state.value.claimedInviterName)
    }

    @Test
    fun `refused codes are dropped, transient failures are kept for the next start`() = runTest {
        val gateway = FakeGateway(summary()).apply { failure = "NETWORK_ERROR" }
        val store = InMemoryPendingReferralCodeStore("KHOA2026AB")
        val controller = ReferralController(gateway, store)
        controller.setContext("user-1")
        controller.refresh()
        assertEquals("KHOA2026AB", store.load())
        assertEquals("NETWORK_ERROR", controller.state.value.claimError)

        gateway.failure = "REFERRAL_SELF"
        controller.claim()
        assertNull(store.load())
        assertEquals("REFERRAL_SELF", controller.state.value.claimError)

        controller.updateDraft("ab-c")
        assertEquals("ABC", controller.state.value.draftCode)
        assertNull(controller.state.value.claimError)
        controller.claim()
        assertEquals("INVALID_REFERRAL_CODE", controller.state.value.claimError)
    }

    @Test
    fun `a pending code is forgotten when the window is closed and days left round up`() = runTest {
        val store = InMemoryPendingReferralCodeStore("KHOA2026AB")
        val gateway = FakeGateway(summary(open = false))
        val controller = ReferralController(gateway, store)
        controller.setContext("user-1")
        controller.refresh()
        assertTrue(gateway.claims.isEmpty())
        assertNull(store.load())

        val open = ReferralUiState(summary = summary())
        assertEquals(6, open.claimDaysLeft(now))
        assertNull(open.claimDaysLeft(now + 6 * day))

        val playing = ReferralUiState(summary = summary(open = false, invitedBy = ReferralOwnProgress("Khoa", 2, true, false)))
        assertTrue(playing.showOwnProgress(now))
        val rewarded = ReferralUiState(summary = summary(open = false,
            invitedBy = ReferralOwnProgress("Khoa", 3, true, true, completedAtEpochMillis = now - 6 * day)))
        assertTrue(rewarded.showOwnProgress(now))
        assertFalse(rewarded.showOwnProgress(now + 2 * day))
    }
}
