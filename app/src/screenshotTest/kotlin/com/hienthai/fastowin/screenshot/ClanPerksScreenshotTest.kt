package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.ClanPerksUiState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.screens.ClanChestCard
import com.hienthai.fastowin.ui.screens.ClanChestRewardDialog
import com.hienthai.fastowin.ui.screens.ClanDetailView
import com.hienthai.fastowin.ui.screens.ClanPerkTiersScreen
import com.hienthai.fastowin.ui.screens.ClanScreen
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/*
 * ADR 0004 clan perks, matching docs/design/clan-perks (boards 1–10): chest states, perks card, full tier list,
 * clan discovery chips, the result-screen clan line, the extra wheel spin and the chest popup.
 */

private const val CP_NOW = 1796435247000L // 05/12/2026 18:47:27 VN: 05:12:33 before the reset
private const val CP_RESET = 1796454000000L

private fun perksClan(level: Int, members: Int = 12, current: Int = 2_900, next: Int = 4_500) = ClanSnapshot(
    id = "clan-1", name = "Thần Tốc Việt", description = "Nhanh, chính xác và luôn đồng đội.", ownerId = "player-1",
    members = listOf(
        ClanMemberSnapshot("player-1", "HienTX", ClanRole.LEADER, 1_742, avatarId = "avatar_player_blue"),
        ClanMemberSnapshot("player-2", "Minh Anh", ClanRole.CO_LEADER, 1_698, avatarId = "avatar_player_coral"),
        ClanMemberSnapshot("player-3", "Kenji", ClanRole.MEMBER, 1_521)
    ).take(members.coerceAtMost(3)),
    trophies = 6_449, logoId = "dragon", level = level, experiencePoints = 30_000L,
    currentLevelExperience = current, nextLevelExperience = next, donatedGold = 32_000, donatedGems = 120
)

private fun perks(level: Int, state: ClanChestState, played: Int = 1, required: Int = 3, mine: Int = 40,
    reward: ClanChestReward? = null, playedByYou: Boolean = true) = ClanPerksResponse(
    clanId = "clan-1", level = level, currentExperience = 2_900, nextLevelExperience = 4_500,
    current = ClanPerks.forLevel(level), next = ClanPerks.nextTier(level), todayMatchExperience = mine,
    chest = ClanChestView(state, played, required, 12, playedByYou = playedByYou, reward = reward),
    nextResetEpochMillis = CP_RESET, serverNowEpochMillis = CP_NOW
)

@Composable
private fun PerksFrame(language: AppLanguage = AppLanguage.VIETNAMESE, content: @Composable () -> Unit) {
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) { content() }
            }
        }
    }
}

@Composable
private fun Overview(clan: ClanSnapshot, perks: ClanPerksResponse, reward: ClanChestReward? = null) = ClanDetailView(
    serverUrl = "", currentUserId = "player-1", clan = clan, notice = null,
    onLeave = {}, onKickMember = { _, _ -> }, onRespondJoinRequest = { _, _, _ -> }, onUpdateLogo = {},
    onClaimQuest = {}, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    clanPerks = ClanPerksUiState(perks = perks, openedReward = reward)
)

@PreviewTest
@Preview(name = "clan_perks_progress_vi_phone_360", widthDp = 360, heightDp = 1500)
@Preview(name = "clan_perks_progress_vi_phone_430", widthDp = 430, heightDp = 1500)
@Composable
fun clanPerksChestProgress() = PerksFrame { Overview(perksClan(8), perks(8, ClanChestState.PROGRESS)) }

@PreviewTest
@Preview(name = "clan_perks_progress_en_phone_360", widthDp = 360, heightDp = 1500)
@Composable
fun clanPerksChestProgressEnglish() = PerksFrame(AppLanguage.ENGLISH) { Overview(perksClan(8), perks(8, ClanChestState.PROGRESS)) }

@PreviewTest
@Preview(name = "clan_perks_ready_vi_phone_360", widthDp = 360, heightDp = 1500)
@Composable
fun clanPerksChestReady() = PerksFrame { Overview(perksClan(8), perks(8, ClanChestState.READY, played = 3, mine = 100)) }

@PreviewTest
@Preview(name = "clan_perks_states_vi_phone_360", widthDp = 360, heightDp = 900)
@Composable
fun clanPerksChestStates() = PerksFrame {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ClanChestCard(perks(8, ClanChestState.NOT_PLAYED, played = 3, playedByYou = false), false, {}, {})
        ClanChestCard(perks(8, ClanChestState.CLAIMED, played = 3, reward = ClanChestReward(150, 1)), false, {}, {})
        ClanChestCard(perks(8, ClanChestState.NEW_MEMBER, played = 3, playedByYou = true), false, {}, {})
    }
}

@PreviewTest
@Preview(name = "clan_perks_locked_vi_phone_360", widthDp = 360, heightDp = 1500)
@Composable
fun clanPerksLocked() = PerksFrame {
    Overview(perksClan(4, members = 3, current = 2_100, next = 2_500), perks(4, ClanChestState.LOCKED, required = 2, mine = 25))
}

@PreviewTest
@Preview(name = "clan_perks_tiers_vi_phone_360", widthDp = 360, heightDp = 1000)
@Preview(name = "clan_perks_tiers_vi_tablet_768", widthDp = 768, heightDp = 1024)
@Composable
fun clanPerksTiers() = PerksFrame { ClanPerkTiersScreen("Thần Tốc Việt", 8, 2_900, 4_500, onBack = {}) }

@PreviewTest
@Preview(name = "clan_perks_discovery_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun clanPerksDiscovery() = PerksFrame {
    ClanScreen(
        serverUrl = "", currentUserId = "player-9", myClanId = null,
        clanList = listOf(
            ClanSummarySnapshot("c1", "Thần Tốc Việt", 12, 50, 6_449, logoId = "eagle", level = 8),
            ClanSummarySnapshot("c2", "Sói Đêm", 5, 50, 1_102, logoId = "wolf", level = 3),
            ClanSummarySnapshot("c3", "Vương Miện 50", 2, 50, 120, logoId = "crown", level = 1)
        ),
        pendingJoinClanIds = emptySet(), currentClan = null, notice = null,
        onCreateClan = { _, _ -> }, onJoinClan = {}, onLeaveClan = {}, onSearch = {}, onKickMember = { _, _ -> },
        onRespondJoinRequest = { _, _, _ -> }, onUpdateLogo = { _, _ -> }, onClaimQuest = {}, onViewClan = {}, onBack = {}
    )
}

@PreviewTest
@Preview(name = "clan_perks_result_vi_phone_360", widthDp = 360, heightDp = 1000)
@Composable
fun clanPerksResult() = PerksFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(rewardBreakdowns = mapOf(win.player.id.orEmpty() to MatchRewardBreakdown(
            baseGold = 80, totalGold = 84, baseXp = 24, totalXp = 26, clanBonusGold = 4, clanBonusXp = 2, clanExperience = 10, clanLevel = 8
        ))),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false, visualEffectsEnabled = false)
    )
}

/** Đã góp đủ 100 KN hôm nay: dòng thưởng bang ghi "+0 KN (đã góp đủ hôm nay)". */
@PreviewTest
@Preview(name = "clan_perks_result_capped_vi_phone_360", widthDp = 360, heightDp = 1000)
@Composable
fun clanPerksResultCapped() = PerksFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(rewardBreakdowns = mapOf(win.player.id.orEmpty() to MatchRewardBreakdown(
            baseGold = 80, totalGold = 84, baseXp = 24, totalXp = 26, clanBonusGold = 4, clanBonusXp = 2, clanExperience = 0,
            clanExperienceCapReached = true, clanLevel = 8
        ))),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false, visualEffectsEnabled = false)
    )
}

@PreviewTest
@Preview(name = "clan_perks_chest_popup_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun clanPerksChestPopup() = PerksFrame { ClanChestRewardDialog(ClanChestReward(150, 1), onDismiss = {}) }

@PreviewTest
@Preview(name = "clan_perks_wide_vi_tablet_768", widthDp = 768, heightDp = 1300)
@Composable
fun clanPerksWide() = PerksFrame { Overview(perksClan(8), perks(8, ClanChestState.READY, played = 3, mine = 100)) }
