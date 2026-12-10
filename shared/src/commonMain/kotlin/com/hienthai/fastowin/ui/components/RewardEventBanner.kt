package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.ui.theme.A1Palette
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.*
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.*
import com.hienthai.fastowin.ui.theme.ArcadePalette

fun rewardEventStateKey(state: RewardEventState): TextKey = when (state) {
    RewardEventState.ACTIVE -> TextKey.RewardEventActive
    RewardEventState.SCHEDULED -> TextKey.RewardEventScheduled
    RewardEventState.ENDED -> TextKey.RewardEventEnded
    RewardEventState.CANCELLED -> TextKey.RewardEventCancelled
    RewardEventState.DRAFT -> TextKey.RewardEventsUnavailable
}
fun rewardEventLoadKey(load: RewardEventLoad): TextKey = when (load) {
    RewardEventLoad.UNKNOWN, RewardEventLoad.LOADING -> TextKey.RewardEventsLoading
    RewardEventLoad.UNAVAILABLE -> TextKey.RewardEventsUnavailable
    RewardEventLoad.ERROR -> TextKey.RewardEventsError
    RewardEventLoad.READY -> TextKey.RewardEventsEmpty
}

@Composable
fun RewardEventBanner(state: RewardEventUiState, onDetails: () -> Unit, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val language = LocalLocalization.current.language
    val refreshingLabel = localized(TextKey.RewardEventsLoading)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(onClick = onDetails, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reward_event_banner"),
            shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ArcadePalette.Gold500.copy(alpha = 0.42f))) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val active = state.active.firstOrNull()
                    if (active != null) {
                        Text(if (language == AppLanguage.VIETNAMESE) active.nameVi else active.nameEn,
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        RewardEventValues(active.goldMultiplier, active.xpMultiplier, factors = true)
                        Text(localized(TextKey.RewardEventActive), style = MaterialTheme.typography.labelMedium)
                    } else {
                        Text(localized(TextKey.RewardEventsTitle), fontWeight = FontWeight.Bold)
                        Text(localized(if (state.load == RewardEventLoad.READY && state.items.isNotEmpty())
                            rewardEventStateKey(state.items.first().state) else rewardEventLoadKey(state.load)),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(Modifier.size(24.dp).semantics { contentDescription = refreshingLabel },
                            strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = localized(TextKey.RewardEventsDetails))
                    }
                }
            }
        }
        if (state.load == RewardEventLoad.ERROR || state.load == RewardEventLoad.UNAVAILABLE) {
            RewardEventActionButton(label = localized(TextKey.RewardEventsRefresh), onClick = onRefresh)
        }
    }
}

@Composable
fun RewardEventActionButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    // A1: nút trắng viền navy gọn.
    ArcadeActionButton(label = label, onClick = onClick, enabled = enabled, style = ArcadeActionStyle.OUTLINE,
        compact = true, modifier = Modifier.fillMaxWidth())
}

/** Existing currency/progression glyphs, with one localized spoken label for both values. */
@Composable
fun RewardEventValues(gold: Int, xp: Int, factors: Boolean = false, emphasis: Boolean = false) {
    val description = localized(if (factors) TextKey.RewardEventFactors else TextKey.RewardResultAmounts,
        "gold" to gold, "xp" to xp)
    val typography = if (emphasis) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium
    val weight = if (emphasis) FontWeight.Black else FontWeight.Bold
    val goldLabel = if (factors) localized(TextKey.RewardEventFactorValue, "count" to gold) else gold.toString()
    val xpLabel = if (factors) localized(TextKey.RewardEventFactorValue, "count" to xp) else xp.toString()
    FlowRow(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RewardAmount(goldLabel, RewardCurrency.GOLD, Modifier.align(Alignment.CenterVertically), typography, weight)
        RewardAmount("$xpLabel XP", RewardCurrency.XP, Modifier.align(Alignment.CenterVertically), typography, weight)
    }
}

/**
 * Thẻ "Thưởng trận đấu" (A1) ở màn kết quả và chi tiết trận: hai ô tổng Vàng/XP, bảng nhỏ
 * Cơ bản / Thêm từ sự kiện / Thưởng bang, các sự kiện lúc bắt đầu trận và ghi chú.
 * Số liệu lấy nguyên từ server, không tự tính.
 */
@Composable
fun RewardBreakdownCard(breakdown: MatchRewardBreakdown?, persisted: Boolean = false,
    onOpenEvent: ((String) -> Unit)? = null, modifier: Modifier = Modifier) {
    val language = LocalLocalization.current.language
    Column(
        modifier.fillMaxWidth().testTag("reward_breakdown").a1Card().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            localized(TextKey.RewardResultTitle),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = A1Palette.Ink,
            modifier = Modifier.semantics { heading() }
        )
        if (breakdown == null) {
            Text(localized(TextKey.RewardResultLegacy), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            return@Column
        }
        Text(localized(TextKey.RewardResultTotal), style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold, color = A1Palette.Muted)
        val totalDescription = localized(TextKey.RewardResultAmounts, "gold" to breakdown.totalGold, "xp" to breakdown.totalXp)
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = totalDescription },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RewardTotalTile(RewardCurrency.GOLD, breakdown.totalGold, Modifier.weight(1f))
            RewardTotalTile(RewardCurrency.XP, breakdown.totalXp, Modifier.weight(1f))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(A1Palette.SurfaceAlt, RoundedCornerShape(16.dp))
                .border(2.dp, A1Palette.SurfaceAlt2, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            RewardBreakdownLine(TextKey.RewardResultBase, breakdown.baseGold, breakdown.baseXp)
            RewardBreakdownLine(TextKey.RewardResultBonus, breakdown.bonusGold, breakdown.bonusXp)
            if (breakdown.clanBonusGold > 0 || breakdown.clanBonusXp > 0) RewardBreakdownLine(TextKey.RewardResultClanBonus,
                breakdown.clanBonusGold, breakdown.clanBonusXp.takeIf { it > 0 })
        }
        Text(localized(TextKey.RewardResultSources), style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink)
        if (breakdown.sources.isEmpty()) {
            Text(localized(TextKey.RewardResultNoSources), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        }
        breakdown.sources.forEach { source ->
            val name = if (language == AppLanguage.VIETNAMESE) source.nameVi else source.nameEn
            if (onOpenEvent == null) A1Tag(name, A1TagTone.YELLOW, icon = Icons.Rounded.Celebration)
            else RewardEventActionButton(name, { onOpenEvent(source.id) })
        }
        Text(localized(if (persisted) TextKey.RewardResultPersisted else TextKey.RewardResultWalletAuthority),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
    }
}

/** Ô tổng: nền vàng nhạt cho Vàng, xanh nhạt cho XP; icon + số lớn. */
@Composable
private fun RewardTotalTile(currency: RewardCurrency, amount: Int, modifier: Modifier) {
    val gold = currency == RewardCurrency.GOLD
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .background(if (gold) A1Palette.Highlight else Color(0xFFDCEBFF), shape)
            .border(2.dp, if (gold) A1Palette.Yellow2 else A1Palette.Blue1, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (gold) A1CoinIcon(size = 26.dp)
        else Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(26.dp))
        Text(
            if (gold) "+$amount" else "+" + localized(TextKey.RewardXpDescription, "count" to amount),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp),
            color = A1Palette.Ink,
            maxLines = 1
        )
    }
}

/** Một dòng chi tiết: nhãn bên trái, Vàng và XP gọn bên phải (null = không có XP). */
@Composable
private fun RewardBreakdownLine(key: TextKey, gold: Int, xp: Int?) {
    val label = localized(key)
    val amounts = localized(TextKey.RewardResultAmounts, "gold" to gold, "xp" to (xp ?: 0))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clearAndSetSemantics { contentDescription = "$label: $amounts" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        A1CoinIcon(size = 18.dp)
        Text(gold.toString(), style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink)
        if (xp != null) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
            Text(localized(TextKey.RewardXpDescription, "count" to xp), style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink)
        }
    }
}
