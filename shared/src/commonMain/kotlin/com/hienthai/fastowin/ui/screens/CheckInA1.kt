package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_REWARDS_GEMS
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_REWARDS_GOLD
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_REWARDS_XP
import com.hienthai.fastowin.protocol.DailyCheckInRewardSnapshot
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

private val CheckedBg = Color(0xFFDFF8D0)
private val CheckedInk = Color(0xFF1F5A10)
private val MissedBg = Color(0xFFFFE0E0)
private val MissedInk = Color(0xFF8A1A22)
private val GiftBg = Color(0xFFECE3FF)

/** Nhãn "Chuỗi N ngày" có ngọn lửa, đặt cạnh tiêu đề bảng Điểm danh. */
@Composable
fun CheckInStreakTag(checkIn: DailyCheckInSnapshot) {
    A1Tag(
        text = localized(TextKey.StreakDays, "count" to checkIn.currentStreak),
        tone = A1TagTone.YELLOW,
        icon = Icons.Rounded.LocalFireDepartment,
        medium = true,
        modifier = Modifier.testTag("daily_check_in_streak")
    )
}

/**
 * Nội dung bảng Điểm danh A1: lời nhắc quy tắc, dải 7 ngày của chu kỳ thưởng, lịch tháng (đã điểm danh xanh,
 * bỏ lỡ đỏ, hôm nay vàng) kèm chú thích + chuỗi tốt nhất, và nút vàng "ĐIỂM DANH · +200".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun A1CheckInContent(
    checkIn: DailyCheckInSnapshot,
    isClaiming: Boolean,
    onClaim: () -> Unit,
    onOpenDetails: (String) -> Unit
) {
    val today = checkIn.todayDate?.toProfileCalendarDate()
    Column(Modifier.fillMaxWidth().testTag("daily_check_in_card")) {
        Text(
            localized(TextKey.CheckInResetRule),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = A1Palette.Muted,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        if (today != null) {
            CycleStrip(checkIn, LocalDate(today.year, today.month, today.day))
            MonthCalendar(checkIn, today, onOpenDetails)
        }
        // Sự kiện thẻ đang rơi thẻ: thêm dòng "Sự kiện Noel · +1 thẻ" và "+1 [thẻ]" trên nút (thiết kế "Điểm danh · có sự kiện thẻ").
        val cardEvent = com.hienthai.fastowin.ui.components.LocalCardEvent.current?.state?.visibleEvent
            ?.takeIf { it.phase == com.hienthai.fastowin.protocol.CardEventPhase.ACTIVE && it.definition.drops.checkInCards > 0 }
        if (cardEvent != null) {
            Spacer(Modifier.height(14.dp))
            com.hienthai.fastowin.ui.components.CheckInCardEventRow(cardEvent)
        }
        Spacer(Modifier.height(14.dp))
        if (checkIn.claimedToday) {
            ArcadeActionButton(
                label = localized(TextKey.CheckInDoneToday),
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().testTag("daily_check_in_done")
            )
        } else {
            ArcadeActionButton(
                label = if (isClaiming) localized(TextKey.Claiming) else localized(TextKey.CheckInClaimWithGold, "gold" to checkIn.todayRewardGold),
                onClick = onClaim,
                enabled = !isClaiming,
                style = ArcadeActionStyle.GOLD,
                large = true,
                trailing = when {
                    isClaiming -> null
                    cardEvent != null -> ({ com.hienthai.fastowin.ui.components.CheckInCardTrailing(cardEvent.definition.drops.checkInCards) })
                    else -> ({ A1CoinIcon(size = 26.dp) })
                },
                modifier = Modifier.fillMaxWidth().testTag("daily_check_in_claim")
            )
        }
    }
}

private data class CycleDay(val date: LocalDate, val reward: DailyCheckInRewardSnapshot, val claimed: Boolean, val isToday: Boolean)

/** 7 ngày của chu kỳ thưởng hiện tại (ngày 1 → 7), bắt đầu từ ngày đầu chuỗi đang chạy. */
private fun cycleDays(checkIn: DailyCheckInSnapshot, today: LocalDate): List<CycleDay> {
    val cycleLength = DAILY_CHECK_IN_REWARDS_GOLD.size
    val todayIndex = checkIn.cycleDay.coerceIn(1, cycleLength) - 1
    val start = today.plus(DatePeriod(days = -todayIndex))
    val claimedDates = checkIn.historyDates.toSet()
    return List(cycleLength) { i ->
        val date = start.plus(DatePeriod(days = i))
        val key = date.toString()
        val isToday = i == todayIndex
        val reward = checkIn.historyRewards[key] ?: when {
            isToday -> DailyCheckInRewardSnapshot(checkIn.todayRewardGold, checkIn.todayRewardXp, checkIn.todayRewardGems)
            i == todayIndex + 1 -> DailyCheckInRewardSnapshot(checkIn.nextRewardGold, checkIn.nextRewardXp, checkIn.nextRewardGems)
            else -> DailyCheckInRewardSnapshot(DAILY_CHECK_IN_REWARDS_GOLD[i], DAILY_CHECK_IN_REWARDS_XP[i], DAILY_CHECK_IN_REWARDS_GEMS[i])
        }
        CycleDay(date, reward, claimed = key in claimedDates || i < todayIndex || (isToday && checkIn.claimedToday), isToday = isToday)
    }
}

@Composable
private fun CycleStrip(checkIn: DailyCheckInSnapshot, today: LocalDate) {
    val days = remember(checkIn, today) { cycleDays(checkIn, today) }
    val weekdays = calendarWeekdayLabels()
    val checkedLabel = localized(TextKey.CheckedIn)
    Row(Modifier.fillMaxWidth().testTag("daily_check_in_strip"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { day ->
            val weekday = weekdays[day.date.dayOfWeek.ordinal]
            val shape = RoundedCornerShape(13.dp)
            val (background, ink, edge) = when {
                day.claimed -> Triple(Brush.verticalGradient(listOf(CheckedBg, CheckedBg)), CheckedInk, A1Palette.Line)
                day.isToday -> Triple(Brush.verticalGradient(listOf(A1Palette.Yellow1, A1Palette.Yellow2)), Color(0xFF5A2B00), A1Palette.YellowBorder)
                day.reward.gems > 0 -> Triple(Brush.verticalGradient(listOf(GiftBg, GiftBg)), A1Palette.PurpleDeep, A1Palette.Line)
                else -> Triple(Brush.verticalGradient(listOf(Color.White, Color.White)), A1Palette.Muted, A1Palette.Line)
            }
            val base = Modifier
                .weight(1f)
                .then(if (day.isToday && !day.claimed) Modifier.a1Card(radius = 13.dp, depth = 3.dp, background = A1Palette.Yellow2, border = A1Palette.YellowBorder) else Modifier)
                .height(if (day.isToday && !day.claimed) 55.dp else 52.dp)
                .background(background, shape)
                .border(2.dp, edge, shape)
            Column(
                base.semantics(mergeDescendants = true) {
                    if (day.claimed) stateDescription = checkedLabel
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
            ) {
                val label = when {
                    day.claimed -> {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)); weekday
                    }
                    day.reward.gems > 0 && !day.isToday -> {
                        Icon(Icons.Rounded.Redeem, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp)); weekday
                    }
                    day.reward.gems > 0 -> { A1GemIcon(size = 15.dp); day.reward.gems.toString() }
                    else -> { A1CoinIcon(size = 18.dp); day.reward.gold.toString() }
                }
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontFamily = MaterialTheme.typography.titleSmall.fontFamily), fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthCalendar(checkIn: DailyCheckInSnapshot, today: ProfileCalendarDate, onOpenDetails: (String) -> Unit) {
    val currentMonth = ProfileCalendarMonth(today.year, today.month)
    val earliestMonth = currentMonth.shift(-11)
    var monthOffset by rememberSaveable(currentMonth.year, currentMonth.month) { mutableIntStateOf(0) }
    val month = currentMonth.shift(monthOffset)
    val days = remember(month, checkIn) { monthlyCheckInRewards(month, checkIn) }
    val firstCheckIn = remember(checkIn) { (checkIn.historyDates + checkIn.historyRewards.keys).minOrNull() }
    val cells = profileCalendarCells(month)
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(18.dp))
            .border(2.dp, A1Palette.Line, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("daily_check_in_calendar")
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            MonthArrow(Icons.Rounded.ChevronLeft, localized(TextKey.PreviousMonth), month > earliestMonth) { monthOffset-- }
            Text(
                localized(TextKey.MonthYear, "month" to month.month, "year" to month.year),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                color = A1Palette.Ink,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            MonthArrow(Icons.Rounded.ChevronRight, localized(TextKey.NextMonth), month < currentMonth) { monthOffset++ }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            calendarWeekdayLabels().forEach { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                val entry = days[day - 1]
                                val dateKey = LocalDate(month.year, month.month, day).toString()
                                val isPast = LocalDate(month.year, month.month, day) < LocalDate(today.year, today.month, today.day)
                                val missed = isPast && !entry.claimed && firstCheckIn != null && dateKey > firstCheckIn
                                val shape = RoundedCornerShape(10.dp)
                                val cell = when {
                                    entry.isToday -> Modifier.background(A1Palette.Yellow2, shape).border(2.dp, A1Palette.YellowBorder, shape)
                                    entry.claimed -> Modifier.background(CheckedBg, shape)
                                    missed -> Modifier.background(MissedBg, shape)
                                    else -> Modifier
                                }
                                Box(Modifier.matchParentSizeCompat().then(cell), contentAlignment = Alignment.Center) {
                                    Text(
                                        day.toString(),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                        fontWeight = if (entry.isToday) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (missed) MissedInk else A1Palette.Ink
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            LegendSwatch(CheckedBg, Color(0xFF6CC24A), localized(TextKey.CheckedIn))
            LegendSwatch(MissedBg, Color(0xFFF08A8A), localized(TextKey.CheckInMissed))
            LegendText(localized(TextKey.CheckInBestStreak, "count" to checkIn.bestStreak))
            Text(
                localized(TextKey.CheckInDetails),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.Bold,
                color = A1Palette.Blue2,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { onOpenDetails(month.routeMonth) }
                    .heightIn(min = 28.dp)
                    .padding(horizontal = 4.dp, vertical = 5.dp)
                    .testTag("daily_check_in_details")
            )
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().height(34.dp))

@Composable
private fun MonthArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .a1Card(radius = 12.dp, depth = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = A1Palette.Ink, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun LegendSwatch(fill: Color, edge: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(12.dp).background(fill, RoundedCornerShape(4.dp)).border(1.dp, edge, RoundedCornerShape(4.dp)))
        LegendText(label)
    }
}

@Composable
private fun LegendText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
}

@Composable
private fun calendarWeekdayLabels() = listOf(
    localized(TextKey.WeekMonday), localized(TextKey.WeekTuesday), localized(TextKey.WeekWednesday),
    localized(TextKey.WeekThursday), localized(TextKey.WeekFriday), localized(TextKey.WeekSaturday),
    localized(TextKey.WeekSunday)
)
