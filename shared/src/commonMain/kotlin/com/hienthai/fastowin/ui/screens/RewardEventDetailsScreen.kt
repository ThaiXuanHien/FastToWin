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
            unreadNotifications = 0, onNotifications = {}, onBack = onBack, showBalances = false, showNotifications = false)
    }) { padding ->
        ResponsiveScreen(modifier = Modifier.padding(padding), maxContentWidth = 760.dp, applySafeDrawingInsets = false) { content ->
            Column(content.verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                RewardEventActionButton(label = localized(TextKey.RewardEventsRefresh), onClick = onRefresh,
                    enabled = state.load != RewardEventLoad.LOADING && !state.isRefreshing)
                if (state.isRefreshing) Text(localized(TextKey.RewardEventsLoading))
                if (state.load != RewardEventLoad.READY || (state.selected == null && state.items.isEmpty())) Text(localized(rewardEventLoadKey(state.load)))
                val events = if (state.load == RewardEventLoad.READY) state.selected?.let { listOf(it) } ?: state.items else emptyList()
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
                Text(localized(TextKey.RewardEventAuthority), style = MaterialTheme.typography.bodySmall, color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
                if (state.selected == null && state.hasMore) RewardEventActionButton(label = localized(TextKey.RewardEventsMore), onClick = onMore,
                    enabled = state.load == RewardEventLoad.READY && !state.isLoadingMore && !state.isRefreshing)
            }
        }
    }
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
