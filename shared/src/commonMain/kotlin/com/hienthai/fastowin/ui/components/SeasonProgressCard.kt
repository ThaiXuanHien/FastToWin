package com.hienthai.fastowin.ui.components

import com.hienthai.fastowin.ui.screens.localizedName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.protocol.RankedTier
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.SeasonCosmeticRewardSnapshot
import com.hienthai.fastowin.protocol.SeasonSnapshot
import com.hienthai.fastowin.protocol.SeasonRewardReceiptSnapshot
import com.hienthai.fastowin.protocol.SeasonTierRewardSnapshot
import com.hienthai.fastowin.protocol.rankedTierFor
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.localizedRankedTierName
import com.hienthai.fastowin.localization.localizedNetworkText
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.state.ServerClock
import com.hienthai.fastowin.ui.theme.ArcadePalette

@Composable
fun SeasonProgressCard(
    season: SeasonSnapshot,
    modifier: Modifier = Modifier,
    serverClock: ServerClock? = null
) {
    var rewardsExpanded by remember(season.name) { mutableStateOf(false) }
    val nowMillis = rememberClockMillis(serverClock, tickMillis = SEASON_TIMER_REFRESH_MILLIS,
        deadlineMillis = season.endsAtEpochMillis)

    val isPlacement = season.placementMatchesPlayed < season.placementMatchesRequired
    val currentTier = rankedTierFor(season.rating)
    val nextTier = nextRankedTier(season.rating)
    val currentTierName = localizedRankedTierName(currentTier)
    val nextTierName = nextTier?.let { localizedRankedTierName(it) }
    val progress = if (isPlacement) {
        season.placementMatchesPlayed.toFloat() / season.placementMatchesRequired.coerceAtLeast(1)
    } else {
        ratingProgressWithinTier(season.rating)
    }.coerceIn(0f, 1f)
    val progressDescription = if (isPlacement) {
        localized(
            TextKey.SeasonProgressPlacement,
            "played" to season.placementMatchesPlayed,
            "required" to season.placementMatchesRequired
        )
    } else if (nextTier == null) {
        localized(TextKey.HighestTierReached)
    } else {
        localized(
            TextKey.EloToNextTier,
            "count" to (nextTier.minimumRating - season.rating).coerceAtLeast(0),
            "tier" to requireNotNull(nextTierName)
        )
    }
    val peakTier = rankedTierFor(season.peakRating)
    val peakTierName = localizedRankedTierName(peakTier)
    val heldReward = if (isPlacement) null else season.tierRewards
        .lastOrNull { season.peakRating >= it.tier.minimumRating }

    ArcadePanel(
        modifier = modifier.fillMaxWidth().testTag("season_progress_card"),
        accent = ArcadePalette.Gold500
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    localizedNetworkText(season.nameKey, season.nameArgs, season.name),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = ArcadePalette.Gold500
                )
                if (season.tierRewards.isNotEmpty()) {
                    TextButton(
                        onClick = { rewardsExpanded = !rewardsExpanded },
                        modifier = Modifier.testTag("season_rewards_toggle")
                    ) {
                        Text(localized(if (rewardsExpanded) TextKey.HideTierRewards else TextKey.ViewTierRewards))
                        Icon(
                            if (rewardsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    localizedSeasonTimeRemaining(season.endsAtEpochMillis, nowMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                if (isPlacement) localized(TextKey.PlacementPending) else "$currentTierName • ${season.rating} Elo",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .testTag("season_progress")
                    .semantics { stateDescription = progressDescription }
            )
            Text(progressDescription, style = MaterialTheme.typography.bodySmall)

            if (isPlacement) {
                Text(
                    localized(TextKey.FinishPlacementHint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    localized(TextKey.SeasonPeakElo, "elo" to season.peakRating, "tier" to peakTierName),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                heldReward?.let { reward ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(localized(TextKey.HeldReward), style = MaterialTheme.typography.labelMedium)
                                reward.cosmetic?.let { cosmetic ->
                                    Text(
                                        cosmetic.localizedName(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = com.hienthai.fastowin.ui.theme.A1Palette.Ink
                                    )
                                }
                            }
                            RewardAmounts(gold = reward.gold, xp = 0, gems = reward.gems)
                        }
                    }
                }
            }

            if (season.tierRewards.isNotEmpty()) {
                if (rewardsExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("season_rewards"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        season.tierRewards.sortedBy { it.tier.minimumRating }.forEach { reward ->
                            SeasonRewardRow(
                                reward = reward,
                                reached = !isPlacement && season.peakRating >= reward.tier.minimumRating,
                                current = !isPlacement && reward.tier == peakTier
                            )
                        }
                    }
                }
            } else {
                Text(
                    localizedNetworkText(
                        season.rewardDescriptionKey,
                        season.rewardDescriptionArgs,
                        season.rewardDescription
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun SeasonRewardRow(
    reward: SeasonTierRewardSnapshot,
    reached: Boolean,
    current: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("season_reward:${reward.tier.name}"),
        color = if (current) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(localizedRankedTierName(reward.tier), fontWeight = FontWeight.Bold)
                Text(
                    when {
                        current -> localized(TextKey.ReachedHighestTier)
                        reached -> localized(TextKey.PassedTier)
                        else -> localized(TextKey.TierStartsAtElo, "elo" to reward.tier.minimumRating)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                reward.cosmetic?.let { cosmetic ->
                    Text(
                        "${cosmetic.type.rewardTypeLabel()}: ${cosmetic.localizedName()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("season_reward_cosmetic:${reward.tier.name}")
                    )
                }
            }
            RewardAmounts(gold = reward.gold, xp = 0, gems = reward.gems)
        }
    }
}

@Composable
fun SeasonRewardReceiptCard(
    receipt: SeasonRewardReceiptSnapshot,
    modifier: Modifier = Modifier
) {
    val tierName = localizedRankedTierName(receipt.tier)
    val seasonName = localizedNetworkText(receipt.seasonNameKey, receipt.seasonNameArgs, receipt.seasonName)
    val receiptDescription = localized(TextKey.RewardReceiptDescription, "season" to seasonName, "tier" to tierName)
    ArcadePanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("season_reward_receipt")
            .semantics {
                stateDescription = receiptDescription
            },
        accent = ArcadePalette.Gold500
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        Icons.Default.EmojiEvents,
                        contentDescription = null,
                        modifier = Modifier.padding(10.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(localized(TextKey.SeasonRewardReceived), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "$seasonName • $tierName • ${receipt.peakRating} Elo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        localized(TextKey.SeasonRewardAdded),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            RewardAmounts(gold = receipt.gold, xp = 0, gems = receipt.gems)
            receipt.cosmetic?.let { cosmetic -> SeasonCosmeticRewardCard(cosmetic) }
        }
    }
}

/**
 * Hộp thoại "Tổng kết mùa" (thiết kế A1): ô huy chương vàng kim nhô lên, lời chúc mừng, ba dòng
 * Bậc cao nhất (nhãn vàng) · Elo cao nhất · Phần thưởng (Vàng/Gem · vật phẩm mùa) và nút vàng TUYỆT VỜI.
 */
@Composable
fun SeasonRewardSummaryDialog(
    receipt: SeasonRewardReceiptSnapshot,
    onAcknowledge: () -> Unit
) {
    val seasonName = localizedNetworkText(receipt.seasonNameKey, receipt.seasonNameArgs, receipt.seasonName)
    ArcadeDialog(
        title = localized(TextKey.SeasonSummaryTitle),
        subtitle = localized(TextKey.SeasonSummaryCongratulations),
        onDismissRequest = onAcknowledge,
        heroIcon = Icons.Default.WorkspacePremium,
        heroTone = A1HeroTone.GOLD,
        modifier = Modifier.testTag("season_reward_summary_dialog"),
        fixedActions = {
            ArcadeActionButton(
                label = localized(TextKey.ShopAwesome),
                onClick = onAcknowledge,
                style = ArcadeActionStyle.GOLD,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("acknowledge_season_reward")
            )
        }
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                seasonName,
                style = MaterialTheme.typography.titleMedium,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            SeasonSummaryRow(localized(TextKey.SeasonSummaryPeakTier)) {
                A1Tag(localizedRankedTierName(receipt.tier), A1TagTone.YELLOW)
            }
            SeasonSummaryRow(localized(TextKey.SeasonSummaryPeakElo)) {
                Text(
                    text = receipt.peakRating.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    color = com.hienthai.fastowin.ui.theme.A1Palette.Ink
                )
            }
            SeasonSummaryRow(localized(TextKey.SeasonRewardsLabel)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (receipt.gold > 0) {
                        A1CoinIcon(size = 16.dp)
                        Text(text = receipt.gold.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink)
                    }
                    if (receipt.gems > 0) {
                        A1GemIcon(size = 16.dp)
                        Text(text = receipt.gems.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink)
                    }
                    receipt.cosmetic?.let {
                        Text(
                            text = "· ${it.localizedName()}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                            modifier = Modifier.testTag("season_reward_receipt_cosmetic")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonSummaryRow(label: String, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.Bold,
            color = com.hienthai.fastowin.ui.theme.A1Palette.Muted,
            modifier = Modifier.weight(1f)
        )
        value()
    }
}

@Composable
internal fun SeasonCosmeticRewardCard(cosmetic: SeasonCosmeticRewardSnapshot) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("season_reward_receipt_cosmetic"),
        shape = RoundedCornerShape(16.dp),
        color = com.hienthai.fastowin.ui.theme.A1Palette.Highlight,
        border = androidx.compose.foundation.BorderStroke(2.dp, com.hienthai.fastowin.ui.theme.A1Palette.Line)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cosmetic.type == CosmeticType.FRAME) {
                PlayerAvatar(
                    displayName = localized(TextKey.SeasonRewardAvatarName),
                    avatarId = "trophy",
                    frameId = cosmetic.id,
                    size = 48.dp
                )
            } else {
                Icon(
                    Icons.Default.MilitaryTech,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = com.hienthai.fastowin.ui.theme.A1Palette.YellowDeep
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    cosmetic.type.rewardTypeLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = com.hienthai.fastowin.ui.theme.A1Palette.Ink
                )
                Text(
                    cosmetic.localizedName(),
                    fontWeight = FontWeight.Bold,
                    color = com.hienthai.fastowin.ui.theme.A1Palette.Ink
                )
                Text(
                    localized(TextKey.AddedToCollection),
                    style = MaterialTheme.typography.bodySmall,
                    color = com.hienthai.fastowin.ui.theme.A1Palette.Ink
                )
            }
        }
    }
}

@Composable
private fun CosmeticType.rewardTypeLabel(): String = localized(when (this) {
    CosmeticType.FRAME -> TextKey.ExclusiveSeasonFrame
    CosmeticType.TITLE -> TextKey.ExclusiveSeasonTitle
    else -> TextKey.ExclusiveSeasonCosmetic
})

internal fun nextRankedTier(rating: Int): RankedTier? = RankedTier.entries
    .firstOrNull { it.minimumRating > rating }

internal fun ratingProgressWithinTier(rating: Int): Float {
    val current = rankedTierFor(rating)
    val next = nextRankedTier(rating) ?: return 1f
    return (rating - current.minimumRating).toFloat() /
        (next.minimumRating - current.minimumRating).coerceAtLeast(1)
}

internal fun seasonTimeRemaining(endsAtEpochMillis: Long, nowMillis: Long): String {
    val localization = LocalizationService(AppLanguage.VIETNAMESE)
    val remainingMillis = (endsAtEpochMillis - nowMillis).coerceAtLeast(0L)
    if (remainingMillis == 0L) return localization.text(TextKey.SeasonEnded)
    val totalMinutes = (remainingMillis + 59_999L) / 60_000L
    val totalHours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    if (totalHours >= 24L) {
        val days = totalHours / 24L
        val hours = totalHours % 24L
        return if (hours == 0L) localization.text(TextKey.DaysRemaining, mapOf("days" to days))
        else localization.text(TextKey.DaysHoursRemaining, mapOf("days" to days, "hours" to hours))
    }
    return if (totalHours > 0L) localization.text(
        TextKey.HoursMinutesRemaining,
        mapOf("hours" to totalHours, "minutes" to minutes)
    ) else localization.text(TextKey.MinutesRemaining, mapOf("minutes" to minutes))
}

@Composable
internal fun localizedSeasonTimeRemaining(endsAtEpochMillis: Long, nowMillis: Long): String {
    val remainingMillis = (endsAtEpochMillis - nowMillis).coerceAtLeast(0L)
    if (remainingMillis == 0L) return localized(TextKey.SeasonEnded)
    val totalMinutes = (remainingMillis + 59_999L) / 60_000L
    val totalHours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    if (totalHours >= 24L) {
        val days = totalHours / 24L
        val hours = totalHours % 24L
        return if (hours == 0L) localized(TextKey.DaysRemaining, "days" to days)
        else localized(TextKey.DaysHoursRemaining, "days" to days, "hours" to hours)
    }
    return if (totalHours > 0L) localized(TextKey.HoursMinutesRemaining, "hours" to totalHours, "minutes" to minutes)
    else localized(TextKey.MinutesRemaining, "minutes" to minutes)
}

internal const val SEASON_TIMER_REFRESH_MILLIS = 60_000L
