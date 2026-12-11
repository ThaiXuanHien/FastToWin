package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.navigation.GameMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ADR 0005: when the sign-up invite shows, and which practice modes a signed-out player can try. */
class PlayFirstRulesTest {
    @Test
    fun inviteShowsAfterTheFirstAndTheThirdFinishedGame() {
        assertTrue(shouldShowSignupInvite(gamesFinished = 1, invitesToday = 0))
        assertFalse(shouldShowSignupInvite(gamesFinished = 2, invitesToday = 1))
        assertTrue(shouldShowSignupInvite(gamesFinished = 3, invitesToday = 1))
        assertFalse(shouldShowSignupInvite(gamesFinished = 4, invitesToday = 0))
        assertFalse(shouldShowSignupInvite(gamesFinished = 10, invitesToday = 0))
    }

    @Test
    fun inviteShowsAtMostTwiceADay() {
        assertFalse(shouldShowSignupInvite(gamesFinished = 3, invitesToday = 2))
        assertFalse(shouldShowSignupInvite(gamesFinished = 1, invitesToday = 2))
    }

    @Test
    fun signedOutPlayersTryTheFirstFourModes() {
        assertEquals(listOf(GameMode.ORDER, GameMode.RANDOM_TARGET, GameMode.TIME_BONUS, GameMode.SPEED_UP), GUEST_PRACTICE_MODES)
    }
}
