package com.hienthai.fastowin

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.CardEventCard
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventMilestone
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventPlayerView
import com.hienthai.fastowin.protocol.CardMilestoneState
import com.hienthai.fastowin.protocol.CardMilestoneView
import com.hienthai.fastowin.protocol.CardRarity
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.state.CardEventUiState
import com.hienthai.fastowin.ui.screens.CardEventScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Card event screen (#173): equal tile heights and milestone track navigation. */
class CardEventScreenUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val start = 1_797_699_600_000L
    private val cards = listOf(
        CardEventCard("noel26_snowman", "Người tuyết tí hon", "Tiny Snowman", CardRarity.COMMON, 163),
        CardEventCard("noel26_candy_cane", "Kẹo gậy sọc", "Candy Cane", CardRarity.COMMON, 163),
        CardEventCard("noel26_jingle_bell", "Chuông leng keng", "Jingle Bell", CardRarity.COMMON, 163),
        CardEventCard("noel26_gingerbread", "Bánh gừng vui vẻ", "Gingerbread Pal", CardRarity.COMMON, 163),
        CardEventCard("noel26_stocking", "Tất quà đỏ", "Gift Stocking", CardRarity.COMMON, 163),
        CardEventCard("noel26_twinkle_tree", "Cây thông lấp lánh", "Twinkle Tree", CardRarity.RARE, 85),
        CardEventCard("noel26_reindeer", "Tuần lộc Tia Chớp", "Lightning Reindeer", CardRarity.RARE, 85),
        CardEventCard("noel26_santa_tia", "Tia Chớp Noel", "Santa Lightning", CardRarity.LEGENDARY, 15)
    )
    private val milestones = listOf(CardEventMilestone(3, gems = 2), CardEventMilestone(6, gold = 500, xp = 100), CardEventMilestone(8))
    private val definition = CardEventDefinition(
        nameVi = "Noel 2026", nameEn = "Christmas 2026", descriptionVi = "Thu thập thẻ Noel", descriptionEn = "Collect Christmas cards",
        startsAtEpochMillis = start, endsAtEpochMillis = start + 15 * 86_400_000L, claimEndsAtEpochMillis = start + 18 * 86_400_000L,
        cards = cards, milestones = milestones, themeVi = "Noel", themeEn = "Christmas"
    )
    private val owned = listOf(PlayerCardView("noel26_snowman", 1), PlayerCardView("noel26_candy_cane", 2), PlayerCardView("noel26_jingle_bell", 1))
    private val view = CardEventPlayerView(
        eventId = "noel", version = 1, phase = CardEventPhase.ACTIVE, definition = definition, cards = owned,
        distinctOwned = 3, spareCopies = 1, exchangeAvailable = false,
        milestones = milestones.map { CardMilestoneView(it, if (it.distinctCards == 3) CardMilestoneState.CLAIMABLE else CardMilestoneState.LOCKED) },
        recentGrants = emptyList()
    )

    private fun show() = composeRule.setContent {
        ProvideLocalization(AppLanguage.VIETNAMESE) {
            FastToWinTheme {
                CardEventScreen(
                    state = CardEventUiState(view = view, loaded = true), imageUrl = { _, _, _ -> "" }, onBack = {}, onRefresh = {},
                    onExchange = {}, onClaim = {}, onDismissError = {}, frozenNow = start + 86_400_000L, animate = false
                )
            }
        }
    }

    @Test
    fun everyCardTileHasTheSameHeight() {
        show()
        // Layout size, not on-screen bounds: tiles below the fold would otherwise read 0.
        val heights = cards.map { composeRule.onNodeWithTag("card_event_card:${it.code}", useUnmergedTree = true).fetchSemanticsNode().size.height }
        // One-line names ("Kẹo gậy sọc", "Tất quà đỏ") reserve two lines like the others.
        assertTrue("tile heights $heights", heights.first() > 0)
        heights.forEach { assertEquals("tile heights $heights", heights.first(), it) }
    }

    @Test
    fun tappingAMilestoneScrollsToTheMilestoneRewards() {
        show()
        fun top() = composeRule.onNodeWithTag("card_event_milestones").fetchSemanticsNode().positionInRoot.y
        val before = top()
        composeRule.onNodeWithTag("card_event_milestone_node:6", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        val after = top()
        val density = composeRule.density.density
        assertTrue("milestone rewards moved up: $before -> $after", after < before - 50 * density)
        assertTrue("milestone rewards near the top: $after", after < 200 * density)
    }
}
