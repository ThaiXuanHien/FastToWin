package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SmartDisplay
import com.hienthai.fastowin.protocol.MissionAction
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.missionTitle
import com.hienthai.fastowin.ui.components.MissionDescriptionLine
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.protocol.MissionCadence
import com.hienthai.fastowin.protocol.MissionClaimState
import com.hienthai.fastowin.protocol.MissionDifficulty
import com.hienthai.fastowin.protocol.MissionInstanceView
import com.hienthai.fastowin.protocol.MissionScope
import com.hienthai.fastowin.state.MissionState
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeSegmentedControl
import com.hienthai.fastowin.ui.components.RewardReceiptAmounts
import com.hienthai.fastowin.ui.components.RewardReceiptDialog
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay

private const val VIETNAM_OFFSET_MILLIS = 7 * 3_600_000L
private const val DAY_MILLIS = 86_400_000L

/**
 * Màn Nhiệm vụ A1: thanh chọn "Hằng ngày · 3/5" / "Hằng tuần · 1/4" và thẻ từng nhiệm vụ (tên, nhãn độ khó,
 * thanh tiến độ, phần thưởng, nút xanh NHẬN THƯỞNG khi xong; nhiệm vụ đã nhận mờ đi với nhãn "Đã nhận").
 */
@Composable
fun A1MissionsContent(
    state: MissionState,
    onRefresh: () -> Unit,
    onClaim: (String) -> Unit,
    onDismissReward: () -> Unit = {},
    onWatchAd: (() -> Unit)? = null,
    onClaimNewbie: (String) -> Unit = {},
    onNewbieAction: ((String) -> Unit)? = null,
    selectedTab: Int? = null,
    onSelectTab: (Int) -> Unit = {},
    /** Opens the lucky wheel from the play-time dialog (ADR 0006); null hides "Spin now". */
    onOpenWheel: (() -> Unit)? = null
) {
    var dismissedRewardId by remember { mutableStateOf<String?>(null) }
    state.lastClaimedReward?.takeIf { it.instanceId != dismissedRewardId }?.let { receipt ->
        if (receipt.reward.wheelSpins > 0 && onOpenWheel != null) {
            val dismiss = { dismissedRewardId = receipt.instanceId; onDismissReward() }
            val minutes = state.items.firstOrNull { it.instanceId == receipt.instanceId }?.takeIf { it.action == MissionAction.PLAY_TIME }?.target?.div(60)
            PlayTimeSpinDialog(minutes ?: 60, receipt.reward, onSpinNow = { dismiss(); onOpenWheel() }, onLater = dismiss)
            return@let
        }
        RewardReceiptDialog(
            RewardReceiptAmounts(gold = receipt.reward.gold.toLong(), xp = receipt.reward.xp.toLong(), gems = receipt.reward.gems.toLong()),
            onDismiss = {
                dismissedRewardId = receipt.instanceId
                onDismissReward()
            }
        )
    }
    var localTab by rememberSaveable { mutableStateOf(0) }
    val cadenceIndex = selectedTab ?: localTab
    val newbie = state.newbie.known()
    // Tab Tân thủ chỉ hiện khi server có danh sách (server cũ / lỗi tải thì giữ 2 tab như trước).
    val tabCount = if (newbie.isEmpty()) 2 else 3
    val selected = cadenceIndex.coerceAtMost(tabCount - 1)
    val cadence = if (selected == 0) MissionCadence.DAILY else MissionCadence.WEEKLY
    fun counts(c: MissionCadence): Pair<Int, Int> {
        val items = state.items.filter { it.period == c }
        return items.count { it.state != MissionClaimState.IN_PROGRESS } to items.size
    }
    val (dailyDone, dailyTotal) = counts(MissionCadence.DAILY)
    val (weeklyDone, weeklyTotal) = counts(MissionCadence.WEEKLY)
    Column(Modifier.fillMaxWidth().testTag("server_missions"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArcadeSegmentedControl(
            labels = if (tabCount == 2) listOf(
                localized(TextKey.MissionsTabDaily, "done" to dailyDone, "total" to dailyTotal),
                localized(TextKey.MissionsTabWeekly, "done" to weeklyDone, "total" to weeklyTotal)
            ) else listOf(
                localized(TextKey.MissionsTabDailyShort, "done" to dailyDone, "total" to dailyTotal),
                localized(TextKey.MissionsTabWeeklyShort, "done" to weeklyDone, "total" to weeklyTotal),
                if (newbie.all { it.state == MissionClaimState.CLAIMED }) localized(TextKey.MissionsTabNewbieDone)
                else localized(TextKey.MissionsTabNewbie, "done" to newbie.count { it.state != MissionClaimState.IN_PROGRESS }, "total" to newbie.size)
            ),
            selectedIndex = selected,
            onSelected = { localTab = it; onSelectTab(it) },
            modifier = Modifier.fillMaxWidth().testTag("missions_cadence"),
            widthByLabelLength = tabCount == 3,
            itemTestTag = { when (it) { 0 -> "missions_tab_daily"; 1 -> "missions_tab_weekly"; else -> "missions_tab_newbie" } }
        )
        if (selected == 2) {
            A1NewbieMissions(newbie, state.pendingIds, state.itemErrors, onClaimNewbie, onNewbieAction)
            return@Column
        }
        if (state.isLoading && state.items.isEmpty()) {
            Text(
                localized(TextKey.Loading),
                color = A1Palette.Muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        val visible = state.items.filter { it.period == cadence }
        if (state.loadError != null || (!state.isLoading && visible.isEmpty())) {
            Column(
                Modifier.fillMaxWidth().a1Card().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Lỗi tải: chỉ còn nút thử lại; thông báo kết nối chung đã nói lý do.
                if (state.loadError == null) Text(
                    localized(TextKey.NoMissions),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = A1Palette.Muted,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                ArcadeActionButton(
                    label = localized(if (state.loadError != null) TextKey.Retry else TextKey.MissionRefresh),
                    onClick = onRefresh,
                    enabled = !state.isLoading,
                    style = ArcadeActionStyle.OUTLINE,
                    compact = true,
                    modifier = Modifier.fillMaxWidth().testTag("refresh_missions")
                )
            }
        }
        // ADR 0006: mọi nhiệm vụ Thời gian chơi gộp thành một thẻ nhiều mốc, đứng đầu tab.
        val playTime = visible.playTimeTiers()
        PlayTimeMissionCard(playTime, state.pendingIds, state.itemErrors.keys) { onClaim(it) }
        // "Xem 1 quảng cáo" ghim ở đầu danh sách (#194); còn lại: chưa nhận thưởng lên trước, đang làm ở giữa,
        // đã nhận xuống cuối (như thiết kế).
        (visible - playTime.toSet()).sortedWith(compareBy<MissionInstanceView>({ it.action != MissionAction.WATCH_AD }, {
            when (it.state) {
                MissionClaimState.CLAIMABLE -> 0
                MissionClaimState.IN_PROGRESS -> 1
                MissionClaimState.CLAIMED -> 2
            }
        })).forEach { mission ->
            key(mission.instanceId) {
                A1MissionCard(
                    mission = mission,
                    pending = mission.instanceId in state.pendingIds,
                    hasError = state.itemErrors[mission.instanceId] != null,
                    onClaim = { onClaim(mission.instanceId) },
                    onWatchAd = onWatchAd
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun A1MissionCard(mission: MissionInstanceView, pending: Boolean, hasError: Boolean, onClaim: () -> Unit, onWatchAd: (() -> Unit)? = null) {
    val watchAd = mission.action == MissionAction.WATCH_AD
    val claimable = mission.state == MissionClaimState.CLAIMABLE
    val claimed = mission.state == MissionClaimState.CLAIMED
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (claimed) 0.75f else 1f)
            .a1Card(border = if (claimable) A1Palette.GreenDeep else A1Palette.Line)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("mission_instance:${mission.instanceId}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                LocalLocalization.current.missionTitle(mission),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                color = A1Palette.Ink,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            when {
                claimed -> A1Tag(localized(TextKey.Claimed), A1TagTone.INK, icon = Icons.Rounded.Check)
                claimable -> A1Tag(localized(TextKey.MissionDoneTag), A1TagTone.GREEN)
                // Nhiệm vụ xem quảng cáo luôn có mỗi ngày (ghim, không xoay vòng) nên thay nhãn độ khó.
                watchAd -> A1Tag(localized(TextKey.MissionDailyPinnedTag), A1TagTone.PURPLE, icon = Icons.Rounded.PushPin)
                else -> {
                    val (label, tone) = when (mission.difficulty) {
                        MissionDifficulty.EASY -> TextKey.DifficultyEasy to A1TagTone.BLUE
                        MissionDifficulty.NORMAL -> TextKey.DifficultyNormal to A1TagTone.YELLOW
                        MissionDifficulty.HARD -> TextKey.DifficultyHard to A1TagTone.RED
                        MissionDifficulty.ELITE -> TextKey.DifficultyElite to A1TagTone.PURPLE
                    }
                    A1Tag(localized(label), tone)
                }
            }
        }
        MissionDescriptionLine(mission)
        if (claimed) return@Column
        val progress = (mission.progress.toFloat() / mission.target.coerceAtLeast(1)).coerceIn(0f, 1f)
        if (claimable) {
            A1ProgressBar(1f, listOf(A1Palette.Green1, A1Palette.Green2), height = 14.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                A1ProgressBar(progress, listOf(A1Palette.Yellow1, A1Palette.Yellow2), modifier = Modifier.weight(1f), height = 14.dp)
                Text(
                    text = "${mission.progress}/${mission.target}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Muted
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (mission.reward.gold > 0) RewardAmountChip({ A1CoinIcon(size = 20.dp) }, "+${mission.reward.gold}")
                if (mission.reward.gems > 0) RewardAmountChip({ A1GemIcon(size = 17.dp) }, "+${mission.reward.gems}")
                if (mission.reward.xp > 0) RewardAmountChip({
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(20.dp))
                }, "+${mission.reward.xp} XP")
            }
            if (watchAd && !claimable && onWatchAd != null) {
                ArcadeActionButton(
                    label = localized(TextKey.MissionWatchAdGo),
                    onClick = onWatchAd,
                    icon = Icons.Rounded.SmartDisplay,
                    style = ArcadeActionStyle.PRIMARY,
                    compact = true,
                    modifier = Modifier.width(IntrinsicSize.Max).testTag("watch_ad_mission:${mission.instanceId}")
                )
            }
            if (claimable) {
                ArcadeActionButton(
                    label = localized(when { pending -> TextKey.Claiming; hasError -> TextKey.Retry; else -> TextKey.ClaimReward }),
                    onClick = onClaim,
                    enabled = !pending,
                    style = ArcadeActionStyle.SUCCESS,
                    compact = true,
                    modifier = Modifier.width(IntrinsicSize.Max).testTag("claim_mission_instance:${mission.instanceId}")
                )
            }
        }
        if (mission.scope == MissionScope.CLAN) {
            Text(
                localized(TextKey.MissionYouContributed, "count" to mission.personalContribution),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted
            )
        }
    }
}

@Composable
private fun RewardAmountChip(icon: @Composable () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        icon()
        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
    }
}

/** Ô "Làm mới 07:42" trên tiêu đề: thời gian tới 00:00 giờ Việt Nam, lúc nhiệm vụ ngày làm mới. */
@Composable
fun MissionsRefreshPill(nowEpochMillis: (() -> Long)? = null) {
    val clock = nowEpochMillis ?: ::epochMillis
    val now by produceState(clock()) {
        while (true) {
            delay(30_000)
            value = clock()
        }
    }
    val local = now + VIETNAM_OFFSET_MILLIS
    val left = DAY_MILLIS - (local % DAY_MILLIS)
    val minutes = (left + 59_999) / 60_000
    val time = "${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .background(Color(0xEBFFFFFF), shape)
            .border(2.dp, A1Palette.Line, shape)
            .padding(start = 7.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
            .testTag("missions_refresh_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(Icons.Rounded.WatchLater, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(22.dp))
        Text(
            localized(TextKey.MissionsRefreshIn, "time" to time),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            fontWeight = FontWeight.ExtraBold,
            color = A1Palette.Ink
        )
    }
}
