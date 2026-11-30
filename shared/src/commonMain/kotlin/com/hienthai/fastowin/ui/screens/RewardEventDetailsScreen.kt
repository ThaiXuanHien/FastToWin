package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.*
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.*
import com.hienthai.fastowin.ui.components.*
import com.hienthai.fastowin.ui.layout.ResponsiveScreen
import kotlinx.datetime.IllegalTimeZoneException
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

@Composable
fun RewardEventDetailsScreen(state: RewardEventUiState, onBack: () -> Unit, onRefresh: () -> Unit,
    onSelect: (String) -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val language = LocalLocalization.current.language
    val localization = LocalLocalization.current
    SystemBackHandler(onBack = onBack)
    Scaffold(modifier = modifier.fillMaxSize().testTag("reward_event_details"), containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = {
        FastToWinHeader(title = localized(TextKey.RewardEventsTitle), gold = 0, gems = 0,
            unreadNotifications = 0, onNotifications = {}, onBack = onBack, showBalances = false, showNotifications = false,
            actions = {
                HeaderRefreshAction(isRefreshing = state.isRefreshing || state.load == RewardEventLoad.LOADING,
                    onRefresh = { if (state.load != RewardEventLoad.LOADING && !state.isRefreshing) onRefresh() })
            })
    }) { padding ->
        ResponsiveScreen(modifier = Modifier.padding(padding), maxContentWidth = 760.dp, applySafeDrawingInsets = false) { content ->
            Column(content.verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (state.load != RewardEventLoad.READY || (state.selected == null && state.items.isEmpty())) {
                    // Trạng thái trống / đang tải / lỗi: thẻ A1 có biểu tượng, không để chữ trơ trên nền trời.
                    Row(
                        Modifier.fillMaxWidth().a1Card().padding(18.dp).testTag("reward_events_empty"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(Modifier.size(52.dp).background(com.hienthai.fastowin.ui.theme.A1Palette.Yellow2, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = androidx.compose.ui.graphics.Color(0xFF6A3300), modifier = Modifier.size(30.dp))
                        }
                        Text(localized(rewardEventLoadKey(state.load)), style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink, modifier = Modifier.weight(1f))
                    }
                }
                val ready = state.load == RewardEventLoad.READY
                // Danh sách (thiết kế "Sự kiện thưởng"): sự kiện đang diễn ra là thẻ lớn; sắp tới / đã kết thúc là các dòng.
                val heroIds = if (ready && state.selected == null) state.items.filter { it.state == RewardEventState.ACTIVE }.map { it.id }.toSet() else emptySet()
                val events = if (ready) state.selected?.let { listOf(it) } ?: state.items.filter { it.id in heroIds } else emptyList()
                events.forEach { event ->
                    val displayZone = try {
                        TimeZone.of(event.timezone)
                    } catch (_: IllegalTimeZoneException) {
                        TimeZone.UTC
                    }
                    val start = Instant.fromEpochMilliseconds(event.startsAtEpochMillis)
                    val end = Instant.fromEpochMilliseconds(event.endsAtEpochMillis)
                    val startOffset = utcOffsetLabel(displayZone, start)
                    val endOffset = utcOffsetLabel(displayZone, end)
                    val zoneLabel = if (startOffset != null || endOffset != null) displayZone.id
                    else localization.timeZoneDisplayLabel(displayZone.id)
                    // Thiết kế A1 "Chi tiết sự kiện": dải ảnh cam vàng có biểu tượng pháo hoa, nhãn trạng thái, tên, nội dung.
                    Column(Modifier.fillMaxWidth().a1Card().testTag("reward_event_card:${event.id}")) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFFFFE066), androidx.compose.ui.graphics.Color(0xFFFF8A3D))),
                                    androidx.compose.foundation.shape.RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                                )
                                .drawBehind {
                                    drawLine(com.hienthai.fastowin.ui.theme.A1Palette.Line, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 3.dp.toPx())
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = androidx.compose.ui.graphics.Color(0xFF9A3A00), modifier = Modifier.size(96.dp))
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(88.dp))
                        }
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            A1Tag(localized(rewardEventStateKey(event.state)), A1TagTone.YELLOW)
                            Text(if (language == AppLanguage.VIETNAMESE) event.nameVi else event.nameEn,
                                style = MaterialTheme.typography.headlineSmall, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink)
                            Text(if (language == AppLanguage.VIETNAMESE) event.contentVi else event.contentEn,
                                style = MaterialTheme.typography.bodyMedium, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink)
                            RewardEventValues(event.goldMultiplier, event.xpMultiplier, factors = true)
                            Text(localized(TextKey.RewardEventModes, "modes" to event.matchTypes.sortedBy { it.name }.joinToString(" · ") {
                                localization.text(if (it == MatchType.RANKED) TextKey.Ranked else TextKey.Casual)
                            }), style = MaterialTheme.typography.bodySmall, color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
                            Text(
                                localized(
                                    TextKey.RewardEventBounds,
                                    "start" to eventDisplayTime(start, displayZone, language, startOffset),
                                    "end" to eventDisplayTime(end, displayZone, language, endOffset),
                                    "zone" to zoneLabel
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = com.hienthai.fastowin.ui.theme.A1Palette.Muted
                            )
                            if (state.selected == null) RewardEventActionButton(label = localized(TextKey.RewardEventsDetails), onClick = { onSelect(event.id) },
                                enabled = state.load != RewardEventLoad.LOADING && !state.isRefreshing)
                        }
                    }
                }
                val others = if (ready && state.selected == null) state.items.filter { it.id !in heroIds } else emptyList()
                if (others.isNotEmpty()) {
                    A1OutlinedText(localized(TextKey.RewardEventsOtherSection),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
                        modifier = Modifier.padding(start = 4.dp))
                    Column(Modifier.fillMaxWidth().a1Card().testTag("reward_events_others")) {
                        others.forEachIndexed { index, event ->
                            RewardEventRow(event, language, showDivider = index < others.lastIndex,
                                enabled = !state.isRefreshing, onClick = { onSelect(event.id) })
                        }
                    }
                }
                A1OutlinedText(localized(TextKey.RewardEventAuthority),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold), outlineWidth = 2.dp)
                if (state.selected == null && state.hasMore) RewardEventActionButton(label = localized(TextKey.RewardEventsMore), onClick = onMore,
                    enabled = state.load == RewardEventLoad.READY && !state.isLoadingMore && !state.isRefreshing)
            }
        }
    }
}

/** Một dòng sự kiện sắp tới / đã kết thúc: ô biểu tượng màu theo trạng thái, tên, mốc thời gian, nhãn. */
@Composable
private fun RewardEventRow(event: RewardEventPublicView, language: AppLanguage, showDivider: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val zone = try { TimeZone.of(event.timezone) } catch (_: IllegalTimeZoneException) { TimeZone.UTC }
    val upcoming = event.state == RewardEventState.SCHEDULED
    val ended = event.state != RewardEventState.ACTIVE && !upcoming
    val (tileColor, icon) = when {
        upcoming -> com.hienthai.fastowin.ui.theme.A1Palette.Purple2 to Icons.Rounded.EmojiEvents
        ended -> com.hienthai.fastowin.ui.theme.A1Palette.Green2 to Icons.Rounded.Redeem
        else -> com.hienthai.fastowin.ui.theme.A1Palette.Yellow3 to Icons.Rounded.Celebration
    }
    val whenText = when {
        upcoming -> localized(TextKey.RewardEventStartsAt, "time" to eventShortTime(Instant.fromEpochMilliseconds(event.startsAtEpochMillis), zone))
        ended -> localized(TextKey.RewardEventEndedAt, "time" to eventShortTime(Instant.fromEpochMilliseconds(event.endsAtEpochMillis), zone))
        else -> localized(TextKey.RewardEventEndsAt, "time" to eventShortTime(Instant.fromEpochMilliseconds(event.endsAtEpochMillis), zone))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .a1DashedDivider(showDivider)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("reward_event_row:${event.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(52.dp)
                .background(tileColor, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .border(2.dp, com.hienthai.fastowin.ui.theme.A1Palette.Line, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(28.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (language == AppLanguage.VIETNAMESE) event.nameVi else event.nameEn,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink, maxLines = 2)
            Text(whenText, style = MaterialTheme.typography.bodySmall, color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
        }
        A1Tag(localized(rewardEventStateKey(event.state)), if (upcoming) A1TagTone.BLUE else if (ended) A1TagTone.INK else A1TagTone.YELLOW)
    }
}

private fun eventShortTime(instant: Instant, zone: TimeZone): String {
    val local = instant.toLocalDateTime(zone)
    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${two(local.day)}/${two(local.month.ordinal + 1)} ${two(local.hour)}:${two(local.minute)}"
}

private val eventVietnameseDate = LocalDate.Format {
    day()
    char('/')
    monthNumber()
    char('/')
    year()
}

private val eventClockTime = LocalTime.Format {
    hour()
    char(':')
    minute()
    char(':')
    second()
    char('.')
    secondFraction(fixedLength = 3)
}

private fun eventDisplayTime(instant: Instant, zone: TimeZone, language: AppLanguage, offset: String?): String {
    val local = instant.toLocalDateTime(zone)
    val dateFormat = if (language == AppLanguage.VIETNAMESE) eventVietnameseDate else LocalDate.Formats.ISO
    val dateTime = "${dateFormat.format(local.date)} ${eventClockTime.format(local.time)}"
    return if (offset == null) dateTime else "$dateTime ($offset)"
}
