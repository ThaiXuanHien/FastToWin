package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_FRAME_TARGET
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_STREAK_ACHIEVEMENT_TARGET
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_TITLE_TARGET
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette

private val DayCheckedBg = Color(0xFFDDF6CF)
private val DayCheckedEdge = Color(0xFF6CC24A)
private val DayMissedBg = Color(0xFFFFE0E0)
private val DayMissedEdge = Color(0xFFF08A8A)

/**
 * Trang chi tiết Điểm danh (theo bộ thẻ A1 của bảng "Điểm danh"): thẻ phần thưởng theo tháng (chuyển tháng,
 * chú thích, lưới ô ngày có phần thưởng) và thẻ các mốc điểm danh với thanh tiến độ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun A1CheckInDetailContent(checkIn: DailyCheckInSnapshot, initialMonth: String?) {
    val date = checkIn.todayDate?.toProfileCalendarDate()
    if (date != null) {
        val currentMonth = ProfileCalendarMonth(date.year, date.month)
        val earliestMonth = currentMonth.shift(-11)
        val startMonth = initialMonth?.let { "$it-01".toProfileCalendarDate() }
            ?.let { ProfileCalendarMonth(it.year, it.month).coerceIn(earliestMonth, currentMonth) }
            ?: currentMonth
        var monthOffset by rememberSaveable(startMonth.year, startMonth.month) { mutableStateOf(0) }
        val month = startMonth.shift(monthOffset).coerceIn(earliestMonth, currentMonth)
        val rewards = remember(month, checkIn) { monthlyCheckInRewards(month, checkIn) }
        SkyTitle(localized(TextKey.CheckInMonthlyRewards))
        Column(
            Modifier.fillMaxWidth().a1Card().padding(16.dp).testTag("daily_check_in_month_rewards"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonthArrow(Icons.Rounded.ChevronLeft, localized(TextKey.PreviousMonth), month > earliestMonth) { monthOffset-- }
                Text(
                    localized(TextKey.MonthYear, "month" to month.month, "year" to month.year),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = A1Palette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                MonthArrow(Icons.Rounded.ChevronRight, localized(TextKey.NextMonth), month < currentMonth) { monthOffset++ }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Legend(DayCheckedBg, DayCheckedEdge, localized(TextKey.CheckedIn))
                Legend(DayMissedBg, DayMissedEdge, localized(TextKey.CheckInMissed))
            }
            if (month == currentMonth && date.day < rewards.size) {
                Text(localized(TextKey.CheckInForecast), style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
            }
            // Lưới 4 cột: mỗi ô là một ngày, ô hôm nay viền vàng.
            rewards.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { day -> DayRewardTile(day, Modifier.weight(1f)) }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    CheckInMilestonesCard(bestStreak = checkIn.bestStreak, totalCheckIns = checkIn.totalCheckIns)
}

@Composable
private fun SkyTitle(text: String) {
    A1OutlinedText(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
        modifier = Modifier.padding(start = 4.dp, top = 4.dp))
}

@Composable
private fun MonthArrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    ArcadeActionButton(label = label, onClick = onClick, enabled = enabled, style = ArcadeActionStyle.OUTLINE, compact = true,
        modifier = Modifier.width(52.dp)) {
        Icon(icon, contentDescription = label, tint = if (enabled) A1Palette.Ink else A1Palette.Muted)
    }
}

@Composable
private fun Legend(fill: Color, edge: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(16.dp).background(fill, RoundedCornerShape(5.dp)).border(2.dp, edge, RoundedCornerShape(5.dp)))
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
    }
}

/** Ô một ngày: số ngày, phần thưởng (vàng / XP / gem); xanh lá khi đã nhận, đỏ nhạt khi bỏ lỡ, viền vàng hôm nay. */
@Composable
private fun DayRewardTile(entry: CheckInRewardDay, modifier: Modifier = Modifier) {
    val reward = entry.reward
    val missed = !entry.claimed && reward == null && !entry.isToday
    val statusLabel = when {
        entry.claimed -> localized(TextKey.Claimed)
        missed -> localized(TextKey.CheckInMissed)
        else -> null
    }
    val shape = RoundedCornerShape(14.dp)
    val (fill, edge) = when {
        entry.isToday -> A1Palette.Highlight to A1Palette.Yellow2
        entry.claimed -> DayCheckedBg to DayCheckedEdge
        missed -> DayMissedBg to DayMissedEdge
        else -> Color.White to A1Palette.SurfaceAlt2
    }
    Column(
        modifier
            .heightIn(min = 76.dp)
            .background(fill, shape)
            .border(if (entry.isToday) 3.dp else 2.dp, edge, shape)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .semantics { if (statusLabel != null) stateDescription = statusLabel }
            .testTag("daily_check_in_reward:${entry.day}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(entry.day.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
            color = if (missed) A1Palette.RedText else A1Palette.Ink)
        if (reward != null) {
            RewardLine({ A1CoinIcon(size = 14.dp) }, reward.gold.toString())
            if (reward.gems > 0) RewardLine({ A1GemIcon(size = 14.dp) }, reward.gems.toString())
            RewardLine({ Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(14.dp)) }, "${reward.xp}")
        } else if (entry.claimed) {
            Text(localized(TextKey.CheckInRewardUnavailable), style = MaterialTheme.typography.labelSmall,
                color = A1Palette.Muted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun RewardLine(icon: @Composable () -> Unit, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        icon()
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = A1Palette.Ink, maxLines = 1)
    }
}

private data class CheckInMilestoneA1(val icon: ImageVector, val title: String, val reward: String, val progress: Int, val target: Int)

/** Thẻ "Mốc điểm danh": mỗi mốc là ô icon màu, tên, phần thưởng, thanh tiến độ A1 và số đạt được. */
@Composable
private fun CheckInMilestonesCard(bestStreak: Int, totalCheckIns: Int) {
    val milestones = listOf(
        CheckInMilestoneA1(Icons.Rounded.EmojiEvents, localized(TextKey.ConsecutiveDays, "count" to 7),
            localized(TextKey.SteadyStartAchievement), bestStreak, DAILY_CHECK_IN_STREAK_ACHIEVEMENT_TARGET),
        CheckInMilestoneA1(Icons.Rounded.MilitaryTech, localized(TextKey.ConsecutiveDays, "count" to 30),
            localized(TextKey.DiligentTitle), bestStreak, DAILY_CHECK_IN_TITLE_TARGET),
        CheckInMilestoneA1(Icons.Rounded.Shield, localized(TextKey.TotalCheckIns, "count" to 100),
            localized(TextKey.PersistentFrame), totalCheckIns, DAILY_CHECK_IN_FRAME_TARGET)
    )
    SkyTitle(localized(TextKey.CheckInMilestones))
    Column(Modifier.fillMaxWidth().a1Card().padding(vertical = 4.dp).testTag("daily_check_in_milestones")) {
        Text(
            localized(TextKey.CheckInSummary, "best" to bestStreak, "total" to totalCheckIns),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        milestones.forEachIndexed { index, milestone ->
            val progress = milestone.progress.coerceAtMost(milestone.target)
            val done = progress >= milestone.target
            Row(
                Modifier.fillMaxWidth().a1DashedDivider(index < milestones.lastIndex).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(44.dp)
                        .background(if (done) A1Palette.Yellow2 else A1Palette.SurfaceAlt, RoundedCornerShape(14.dp))
                        .border(2.dp, A1Palette.Line, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(milestone.icon, contentDescription = null, tint = if (done) Color(0xFF6A3300) else A1Palette.Muted) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(milestone.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                    Text(milestone.reward, style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
                    Box(
                        Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(A1Palette.SurfaceAlt2)
                    ) {
                        Box(Modifier.fillMaxWidth(progress.toFloat() / milestone.target).height(10.dp)
                            .background(if (done) A1Palette.Green2 else A1Palette.Blue2, CircleShape))
                    }
                }
                Text("$progress/${milestone.target}", style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink)
            }
        }
    }
}
