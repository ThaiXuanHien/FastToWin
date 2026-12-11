package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.MissionAction
import com.hienthai.fastowin.protocol.MissionClaimState
import com.hienthai.fastowin.protocol.MissionInstanceView
import com.hienthai.fastowin.protocol.MissionReward
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * ADR 0006: the daily play-time missions (one per mark, target in seconds) shown as one card with a
 * track of marks. The app groups every PLAY_TIME mission of the period; the server keeps them apart.
 */
internal fun List<MissionInstanceView>.playTimeTiers(): List<MissionInstanceView> =
    filter { it.action == MissionAction.PLAY_TIME }.sortedBy { it.target }

private val CardBlue = Color(0xFF2A7DE0)
private val ClaimedGrey = Color(0xFF8AA6C8)
private val ClaimedChip = Color(0xFF4F6F96)
private val NodeLock = Color(0xFF8AA0BD)

@Composable
internal fun PlayTimeMissionCard(tiers: List<MissionInstanceView>, pendingIds: Set<String>, errorIds: Set<String>, onClaim: (String) -> Unit) {
    if (tiers.isEmpty()) return
    val totalSeconds = tiers.last().target.coerceAtLeast(60)
    // Every mark gets the same seconds; the biggest one is capped last, so it holds today's total.
    val played = tiers.maxOf { it.progress }.coerceIn(0, totalSeconds) / 60
    val total = totalSeconds / 60
    val allClaimed = tiers.all { it.state == MissionClaimState.CLAIMED }
    val canClaim = tiers.any { it.state == MissionClaimState.CLAIMABLE }
    val allReached = tiers.all { it.state != MissionClaimState.IN_PROGRESS }
    val next = tiers.firstOrNull { it.state == MissionClaimState.IN_PROGRESS }
    val (border, depth, fill) = when {
        allClaimed -> Triple(ClaimedGrey, 4.dp, Brush.verticalGradient(listOf(Color(0xFFEEF5FD), Color(0xFFEEF5FD))))
        canClaim -> Triple(A1Palette.GreenDeep, 5.dp, Brush.verticalGradient(0f to Color(0xFFEAFBE3), 1f to Color.White, endY = 74f * 3))
        else -> Triple(CardBlue, 5.dp, Brush.verticalGradient(0f to Color(0xFFEAF4FF), 1f to Color.White, endY = 74f * 3))
    }
    val shadow = if (border == CardBlue) A1Palette.Line else border
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().padding(bottom = depth)
            .drawBehind { drawRoundRect(shadow, topLeft = Offset(0f, depth.toPx()), size = size, cornerRadius = CornerRadius(22.dp.toPx())) }
            .background(Color.White, shape).background(fill, shape).border(3.dp, border, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp).testTag("play_time_card"),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(A1Palette.Blue2, RoundedCornerShape(14.dp)).border(2.dp, A1Palette.Line, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Timer, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Text(localized(TextKey.MissionPlayTimeTitle), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 20.sp),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, modifier = Modifier.weight(1f).semantics { heading() })
            if (canClaim) A1Tag(localized(TextKey.MissionPlayTimeGiftTag), A1TagTone.GREEN)
            else A1Tag(localized(TextKey.MissionDailyPinnedTag), A1TagTone.PURPLE, icon = Icons.Rounded.PushPin)
        }
        com.hienthai.fastowin.ui.components.MissionDescriptionLine(tiers.first())
        // ".now": the big minutes, "/ 60 phút" and the hint share one baseline.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$played", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 30.sp), fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Ink, modifier = Modifier.alignByBaseline().testTag("play_time_minutes"))
            Text(localized(TextKey.MissionPlayTimeOfTotal, "total" to total), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Muted, modifier = Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    allClaimed -> localized(TextKey.MissionPlayTimeSeeYou)
                    next != null -> localized(TextKey.MissionPlayTimeNext, "minutes" to (next.target / 60 - played).coerceAtLeast(1), "tier" to next.target / 60)
                    else -> localized(TextKey.MissionPlayTimeAllReached)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
                textAlign = TextAlign.End, modifier = Modifier.alignByBaseline()
            )
        }
        PlayTimeTrack(tiers, played.toFloat() / total, green = allClaimed || allReached, totalSeconds)
        if (allClaimed) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF2F9E44), modifier = Modifier.size(20.dp))
                Text(localized(TextKey.MissionPlayTimeAllClaimed, "count" to tiers.size, "rewards" to rewardSummary(tiers)),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 18.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
            }
        } else Column(Modifier.fillMaxWidth().dashedLine(top = true)) {
            tiers.forEachIndexed { index, tier ->
                PlayTimeTierRow(tier, played, tier.instanceId in pendingIds, tier.instanceId in errorIds, last = index == tiers.lastIndex) { onClaim(tier.instanceId) }
            }
        }
    }
}

@Composable
private fun PlayTimeTrack(tiers: List<MissionInstanceView>, progress: Float, green: Boolean, totalSeconds: Int) {
    // ".trk": 30dp nodes on a 14dp bar, inset 13dp; each minute label hangs 3dp under its node and never
    // leaves the card (the last one shifts left when the text is large).
    Layout(
        content = {
            A1ProgressBar(progress, if (green) listOf(A1Palette.Green1, A1Palette.Green2) else listOf(A1Palette.Blue1, A1Palette.Blue2), height = 14.dp)
            tiers.forEach { tier -> TrackNode(tier) }
            tiers.forEach { tier ->
                Text(localized(TextKey.MissionPlayTimeTier, "minutes" to tier.target / 60), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 14.sp),
                    fontWeight = FontWeight.ExtraBold, color = A1Palette.Muted, maxLines = 1, softWrap = false)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, top = 2.dp).semantics(mergeDescendants = true) {}
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val inset = 13.dp.roundToPx()
        val bar = measurables.first().measure(constraints.copy(minHeight = 0))
        val nodes = measurables.subList(1, 1 + tiers.size).map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val labels = measurables.subList(1 + tiers.size, measurables.size).map { it.measure(androidx.compose.ui.unit.Constraints(maxWidth = width + 2 * inset)) }
        val labelTop = 33.dp.roundToPx()
        layout(width, labelTop + (labels.maxOfOrNull { it.height } ?: 0)) {
            bar.place(0, 8.dp.roundToPx())
            tiers.indices.forEach { i ->
                val x = (width * tiers[i].target.toFloat() / totalSeconds).toInt()
                nodes[i].place(x - nodes[i].width / 2, 0)
                val label = labels[i]
                labels[i].place((x - label.width / 2).coerceIn(-inset, (width + inset - label.width).coerceAtLeast(-inset)), labelTop)
            }
        }
    }
}

@Composable
private fun TrackNode(tier: MissionInstanceView) {
    val (fill, stroke, content) = when (tier.state) {
        MissionClaimState.CLAIMED -> Triple(Brush.verticalGradient(listOf(A1Palette.Green2, A1Palette.Green2)), A1Palette.GreenDeep, Color.White)
        MissionClaimState.CLAIMABLE -> Triple(Brush.verticalGradient(listOf(A1Palette.Yellow1, A1Palette.Yellow2)), A1Palette.YellowBorder, Color(0xFF6A3300))
        MissionClaimState.IN_PROGRESS -> Triple(Brush.verticalGradient(listOf(Color.White, Color.White)), A1Palette.Line, NodeLock)
    }
    Box(
        Modifier.size(30.dp)
            // ".node.can" glows with a 4dp yellow ring outside its border.
            .drawBehind { if (tier.state == MissionClaimState.CLAIMABLE) drawCircle(Color(0x66FFD84D), size.minDimension / 2 + 4.dp.toPx()) }
            .background(fill, CircleShape).border(2.5.dp, stroke, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            tier.state == MissionClaimState.CLAIMED -> Icon(Icons.Rounded.Check, null, tint = content, modifier = Modifier.size(18.dp))
            tier.state == MissionClaimState.CLAIMABLE -> Icon(Icons.Rounded.Redeem, null, tint = content, modifier = Modifier.size(18.dp))
            tier.reward.wheelSpins > 0 -> MiniWheelIcon(wiggle = false, width = 18.dp)
            else -> Icon(Icons.Rounded.Lock, null, tint = content, modifier = Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayTimeTierRow(tier: MissionInstanceView, played: Int, pending: Boolean, hasError: Boolean, last: Boolean, onClaim: () -> Unit) {
    val claimed = tier.state == MissionClaimState.CLAIMED
    // Large system text (>= 1.3x) has no room for three columns: the rewards go on their own line.
    val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    val minutes: @Composable () -> Unit = {
        Text(localized(TextKey.MissionPlayTimeTier, "minutes" to tier.target / 60), maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
            modifier = Modifier.widthIn(min = 62.dp).alpha(if (claimed) 0.55f else 1f))
    }
    val rewards: @Composable (Modifier) -> Unit = { modifier ->
        FlowRow(
            modifier.alpha(if (claimed) 0.55f else 1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) { PlayTimeRewards(tier.reward) }
    }
    val action: @Composable () -> Unit = {
        when (tier.state) {
            MissionClaimState.CLAIMED -> Box(
                Modifier.height(32.dp).background(ClaimedChip, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Check, localized(TextKey.Claimed), tint = Color.White, modifier = Modifier.size(18.dp)) }
            MissionClaimState.CLAIMABLE -> ArcadeActionButton(
                localized(when { pending -> TextKey.Claiming; hasError -> TextKey.Retry; else -> TextKey.MissionPlayTimeClaim }),
                onClick = onClaim, enabled = !pending, style = ArcadeActionStyle.SUCCESS, compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("claim_mission_instance:${tier.instanceId}")
            )
            MissionClaimState.IN_PROGRESS -> Text(localized(TextKey.MissionPlayTimeLeft, "minutes" to (tier.target / 60 - played).coerceAtLeast(1)),
                maxLines = 1, softWrap = false, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
        }
    }
    val modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).dashedLine(top = false, show = !last)
        .padding(start = 4.dp, end = 4.dp, top = 9.dp, bottom = if (last) 0.dp else 9.dp)
        .testTag("play_time_tier:${tier.target / 60}")
    if (stacked) Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { minutes(); Spacer(Modifier.weight(1f)); action() }
        rewards(Modifier.fillMaxWidth())
    } else Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        minutes(); rewards(Modifier.weight(1f)); action()
    }
}

@Composable
private fun PlayTimeRewards(reward: MissionReward) {
    val style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp)
    if (reward.gold > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        A1CoinIcon(size = 18.dp); Text("+${reward.gold}", style = style, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1, softWrap = false)
    }
    if (reward.gems > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        com.hienthai.fastowin.ui.components.A1GemIcon(size = 17.dp); Text("+${reward.gems}", style = style, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1, softWrap = false)
    }
    if (reward.xp > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
        Text("+${reward.xp} XP", style = style, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
    }
    if (reward.wheelSpins > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        MiniWheelIcon(wiggle = false, width = 20.dp)
        Text(localized(TextKey.MissionRewardSpins, "amount" to reward.wheelSpins), style = style, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
    }
}

@Composable
private fun rewardSummary(tiers: List<MissionInstanceView>): String {
    val gold = tiers.sumOf { it.reward.gold }; val xp = tiers.sumOf { it.reward.xp }; val spins = tiers.sumOf { it.reward.wheelSpins }
    return buildList {
        if (gold > 0) add(localized(TextKey.MissionRewardGoldPart, "amount" to gold))
        if (xp > 0) add(localized(TextKey.MissionRewardXpPart, "amount" to xp))
        if (spins > 0) add(localized(TextKey.MissionRewardSpinPart, "amount" to spins))
    }.joinToString(", ")
}

/** 2dp dashed separator in the alt colour, at the top or bottom edge. */
private fun Modifier.dashedLine(top: Boolean, show: Boolean = true): Modifier = if (!show) this else drawBehind {
    val y = if (top) 1.dp.toPx() else size.height - 1.dp.toPx()
    drawLine(A1Palette.SurfaceAlt2, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
}

/** ADR 0006 mục 4: claiming a mark that gives a wheel spin opens this instead of the usual reward dialog. */
@Composable
internal fun PlayTimeSpinDialog(minutes: Int, reward: MissionReward, onSpinNow: () -> Unit, onLater: () -> Unit) {
    val separator = if (LocalLocalization.current.language == AppLanguage.VIETNAMESE) "." else ","
    fun format(amount: Int) = "+" + amount.toString().reversed().chunked(3).joinToString(separator).reversed()
    ArcadeDialog(
        title = localized(TextKey.MissionPlayTimeDialogTitle, "minutes" to minutes),
        subtitle = localized(TextKey.MissionPlayTimeDialogBody, "minutes" to minutes),
        onDismissRequest = onLater,
        heroContent = { MiniWheelIcon(wiggle = true, width = 96.dp) },
        // The 96dp wheel is ~104dp tall: half of it rises above the dialog, the title follows right under it.
        heroOverlap = 52.dp,
        modifier = Modifier.testTag("play_time_spin_dialog"),
        fixedActions = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeActionButton(localized(TextKey.MissionSpinNow), onSpinNow, style = ArcadeActionStyle.GOLD, large = true,
                    modifier = Modifier.fillMaxWidth().testTag("play_time_spin_now"))
                ArcadeActionButton(localized(TextKey.MissionLater), onLater, style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth().testTag("play_time_spin_later"))
            }
        }
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reward.gold > 0) RewardTile({ A1CoinIcon(size = 30.dp) }, format(reward.gold), localized(TextKey.MissionGoldLabel), false)
            if (reward.xp > 0) RewardTile({ Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(28.dp)) },
                format(reward.xp), localized(TextKey.MissionXpLabel), false)
            if (reward.gems > 0) RewardTile({ com.hienthai.fastowin.ui.components.A1GemIcon(size = 28.dp) }, format(reward.gems), "Gem", false)
            RewardTile({ MiniWheelIcon(wiggle = false, width = 28.dp) }, format(reward.wheelSpins), localized(TextKey.MissionSpinLabel), true)
        }
    }
}

@Composable
private fun RowScope.RewardTile(icon: @Composable () -> Unit, value: String, label: String, highlight: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    val stroke = if (highlight) Color(0xFFB36B00) else A1Palette.Line
    Column(
        Modifier.weight(1f).fillMaxHeight().padding(bottom = 3.dp)
            .drawBehind { drawRoundRect(stroke, topLeft = Offset(0f, 3.dp.toPx()), size = size, cornerRadius = CornerRadius(16.dp.toPx())) }
            .background(if (highlight) Color(0xFFFFF8D6) else Color(0xFFF4F8FF), shape).border(2.5.dp, stroke, shape)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        icon()
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted, maxLines = 1)
    }
}
