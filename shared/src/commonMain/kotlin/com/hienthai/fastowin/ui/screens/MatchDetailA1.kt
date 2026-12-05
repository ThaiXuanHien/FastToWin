package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.relationTo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.MatchDetailSnapshot
import com.hienthai.fastowin.protocol.MatchHistoryOutcome
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.theme.A1Palette

private val HitBg = Color(0xFFDDF6CF)
private val MissBg = Color(0xFFFFE0E0)
private const val MATCH_DETAIL_EVENT_LIMIT = 30

/**
 * Chi tiết trận (thiết kế "Chi tiết trận"): bảng trượt có nhãn kết quả + Elo, dòng chế độ / thời lượng, ô điểm
 * hai bên, ô số liệu (chính xác, phản xạ, vàng nhận) và "Diễn biến" — mỗi lượt chọn là ô số xanh (đúng) / đỏ (sai).
 */
@Composable
internal fun MatchDetailSheet(
    detail: MatchDetailSnapshot?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onOpenRewardEvent: ((String) -> Unit)? = null,
    social: com.hienthai.fastowin.protocol.FriendsSnapshot = com.hienthai.fastowin.protocol.FriendsSnapshot(),
    onFriendAction: (String, com.hienthai.fastowin.ui.components.FriendRelation) -> Unit = { _, _ -> }
) {
    A1BottomSheet(
        title = localized(if (isLoading) TextKey.LoadingMatch else TextKey.MatchDetails),
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("match_detail_sheet"),
        titleTrailing = detail?.let { d -> { OutcomeTag(d) } },
        footer = {
            ArcadeActionButton(localized(TextKey.Close), onDismiss, style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth())
        }
    ) {
        if (isLoading || detail == null) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = A1Palette.Blue2) }
            return@A1BottomSheet
        }
        val summary = detail.summary
        val events = detail.events.sortedBy { it.sequence }
        val mine = events.filter { it.isCurrentPlayer }
        val correct = mine.count { it.accepted }
        val accuracy = if (mine.isEmpty()) 0 else correct * 100 / mine.size
        val acceptedTimes = mine.filter { it.accepted }.map { it.occurredAtEpochMillis }.sorted()
        val reactions = acceptedTimes.zipWithNext { a, b -> (b - a).coerceAtLeast(0L) }
        val averageReaction = if (reactions.isEmpty()) (if (correct == 0) 0L else detail.durationMillis / correct) else reactions.average().toLong()
        Text(
            listOf(
                summary.gameMode.localizedDisplayName(),
                localized(if (summary.matchType == MatchType.RANKED) TextKey.Ranked else TextKey.Casual),
                formatDetailDuration(detail.durationMillis)
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted
        )
        Row(Modifier.fillMaxWidth().testTag("match_detail_scoreboard"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailTile(summary.playerScore.toString(), localized(TextKey.You), Modifier.weight(1f))
            DetailTile(summary.opponentScore.toString(), summary.opponentName, Modifier.weight(1f), background = Color(0xFFFFF0F0))
        }
        // #197: dòng đối thủ với nút kết bạn (trận với máy không lưu nên không có dòng này).
        summary.opponentUserId?.let { opponentId ->
            val relation = social.relationTo(opponentId) ?: return@let
            val code = (social.recentPlayers.firstOrNull { it.userId == opponentId }?.playerCode
                ?: social.friends.firstOrNull { it.userId == opponentId }?.playerCode)
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFF4F9FF), RoundedCornerShape(14.dp))
                    .border(2.dp, Color(0xFFB9D2EE), RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("match_detail_opponent"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(summary.opponentName, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = A1Palette.Ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (code != null) Text(localized(TextKey.PlayerCodeShort, "code" to code), style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                }
                com.hienthai.fastowin.ui.components.FriendStatusPill(relation, summary.opponentName, onClick = { onFriendAction(opponentId, relation) })
            }
        }
        Row(Modifier.fillMaxWidth().testTag("match_detail_metrics"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailTile("$accuracy%", localized(TextKey.AccuracyLabel), Modifier.weight(1f))
            DetailTile(formatReactionSeconds(averageReaction), localized(TextKey.ReactionLabel), Modifier.weight(1f))
            summary.rewardBreakdown?.totalGold?.takeIf { it > 0 }?.let {
                DetailTile("+$it", localized(TextKey.Gold), Modifier.weight(1f))
            }
        }
        com.hienthai.fastowin.ui.components.RewardBreakdownCard(summary.rewardBreakdown, persisted = true, onOpenEvent = onOpenRewardEvent)
        if (events.isNotEmpty()) {
            Text(localized(TextKey.MatchTimeline), style = MaterialTheme.typography.titleMedium, color = A1Palette.Ink)
            val start = events.first().occurredAtEpochMillis
            Column(Modifier.fillMaxWidth().testTag("match_detail_timeline")) {
                // Mới nhất ở trên, như thiết kế; trận dài chỉ hiện các lượt gần cuối.
                val shown = events.takeLast(MATCH_DETAIL_EVENT_LIMIT).asReversed()
                shown.forEachIndexed { index, event ->
                    Row(
                        Modifier.fillMaxWidth().a1DashedDivider(index < shown.lastIndex).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier.size(34.dp).background(if (event.accepted) HitBg else MissBg, RoundedCornerShape(11.dp))
                                .border(2.dp, A1Palette.Line, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text(event.number.toString(), style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink) }
                        val who = if (event.isCurrentPlayer) localized(TextKey.You) else event.playerName
                        Text(
                            if (event.accepted) localized(TextKey.MatchEventPicked, "player" to who, "number" to event.number)
                            else localized(TextKey.MatchEventWrong, "player" to who, "expected" to event.expectedNumber),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = A1Palette.Ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        Text(formatDetailDuration(event.occurredAtEpochMillis - start), style = MaterialTheme.typography.labelMedium,
                            color = A1Palette.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutcomeTag(detail: MatchDetailSnapshot) {
    val summary = detail.summary
    val outcome = localized(when (summary.outcome) {
        MatchHistoryOutcome.WIN -> TextKey.Win
        MatchHistoryOutcome.LOSS -> TextKey.Loss
        MatchHistoryOutcome.DRAW -> TextKey.Draw
    })
    val elo = if (summary.matchType == MatchType.RANKED) {
        " · " + (if (summary.eloChange >= 0) "+${summary.eloChange}" else summary.eloChange.toString()) + " Elo"
    } else ""
    A1Tag(outcome + elo, when (summary.outcome) {
        MatchHistoryOutcome.WIN -> A1TagTone.GREEN
        MatchHistoryOutcome.LOSS -> A1TagTone.RED
        MatchHistoryOutcome.DRAW -> A1TagTone.YELLOW
    }, modifier = Modifier.testTag("match_detail_outcome"))
}

@Composable
private fun DetailTile(value: String, label: String, modifier: Modifier = Modifier, background: Color = A1Palette.SurfaceAlt) {
    Column(
        modifier.background(background, RoundedCornerShape(16.dp)).border(2.dp, A1Palette.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = A1Palette.Ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatDetailDuration(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1_000L
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
