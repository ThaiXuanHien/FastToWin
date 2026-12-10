package com.hienthai.fastowin.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.ClanChestReward
import com.hienthai.fastowin.protocol.ClanChestState
import com.hienthai.fastowin.protocol.ClanPerkTier
import com.hienthai.fastowin.protocol.ClanPerks
import com.hienthai.fastowin.protocol.ClanPerksResponse
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.theme.A1Palette

// ADR 0004 "Phúc lợi bang": thẻ Rương bang, thẻ Phúc lợi bang, bảng phúc lợi đầy đủ, popup mở rương,
// nhãn phúc lợi ở Tìm bang và dòng thưởng bang ở màn kết quả (docs/design/clan-perks).

private val PurpleSoft = Color(0xFFF3EEFF)
private val PurpleBorder = Color(0xFFA98AF0)
private val PurpleInk = Color(0xFF3A1A8A)
private val PurpleText = Color(0xFF4B2FA0)
private val OffBackground = Color(0xFFEEF3FA)
private val OffBorder = Color(0xFF8AA6C8)
private val OffText = Color(0xFF4F6F96)
private val CheckGreen = Color(0xFF2FB344)
private val ReadyBackground = Color(0xFFFFF7E0)
private val ReadyBorder = A1Palette.YellowDeep
private val Brown = Color(0xFF5A2B00)

/** Rương gỗ (".chest" của thiết kế). [gray] khi khoá/đã nhận; [wobble] lắc nắp khi rương mở được. */
@Composable
fun ClanChestArt(modifier: Modifier = Modifier, scale: Float = 0.62f, gray: Boolean = false, wobble: Boolean = false, lidOpen: Boolean = false) {
    val angle = if (wobble && !androidx.compose.ui.platform.LocalInspectionMode.current) {
        val t = rememberInfiniteTransition(label = "chestLid")
        t.animateFloat(-3f, 3f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "lidAngle").value
    } else 0f
    val w = (116 * scale).dp
    val h = (88 * scale).dp
    val edge = if (gray) Color(0xFF5B6F8C) else Color(0xFF4A2208)
    val lidColors = if (gray) listOf(Color(0xFFB9C6D8), Color(0xFF94A6BF)) else listOf(Color(0xFFC46A2A), Color(0xFF9A4C18))
    val bodyColors = if (gray) listOf(Color(0xFFA8B7CB), Color(0xFF8497B2)) else listOf(Color(0xFFB05C20), Color(0xFF7D3D10))
    val lockColor = if (gray) Color(0xFFDFE7F2) else Color(0xFFFFD23F)
    val border = (3 * scale).coerceAtLeast(2f).dp
    Box(modifier.size(w, h)) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = (52 * scale).dp).size(w, (52 * scale).dp)
                .background(Brush.verticalGradient(bodyColors), RoundedCornerShape(6.dp, 6.dp, (14 * scale).dp, (14 * scale).dp))
                .border(border, edge, RoundedCornerShape(6.dp, 6.dp, (14 * scale).dp, (14 * scale).dp))
        )
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = if (lidOpen) (-18 * scale).dp else 0.dp)
                .rotate(if (lidOpen) -8f else angle).size(w, (40 * scale).dp)
                .background(Brush.verticalGradient(lidColors), RoundedCornerShape((26 * scale).dp, (26 * scale).dp, 6.dp, 6.dp))
                .border(border, edge, RoundedCornerShape((26 * scale).dp, (26 * scale).dp, 6.dp, 6.dp))
        )
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = ((if (lidOpen) 46 else 29) * scale).dp).size((26 * scale).dp, (28 * scale).dp)
                .background(lockColor, RoundedCornerShape((7 * scale).dp)).border(border, edge, RoundedCornerShape((7 * scale).dp))
        )
    }
}

/** Chấm người chơi: xanh có dấu tích = đã chơi hôm nay, xám = còn thiếu. */
@Composable
private fun ClanChestDots(played: Int, required: Int) {
    val label = localized(TextKey.ClanChestPlayed, "played" to played, "required" to required)
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(required) { index ->
            val on = index < played
            Box(
                Modifier.size(30.dp).background(if (on) A1Palette.Green2 else OffBackground, CircleShape).border(2.5.dp, A1Palette.Line, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Person, null, tint = if (on) Color.White else OffBorder, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ClanNote(icon: ImageVector, tint: Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
    }
}

@Composable
private fun CardHeader(title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = A1Palette.Ink, maxLines = 1)
        trailing()
    }
}

/** "Còn hh:mm:ss" tới lúc rương làm mới (00:00 giờ VN), đếm theo đồng hồ server. */
@Composable
private fun rememberChestCountdown(perks: ClanPerksResponse): String {
    // Previews/screenshots freeze the clock at the server time of the read.
    val frozen = androidx.compose.ui.platform.LocalInspectionMode.current
    val offset = remember(perks) { perks.serverNowEpochMillis - com.hienthai.fastowin.platform.epochMillis() }
    var now by remember(perks) { mutableLongStateOf(if (frozen) perks.serverNowEpochMillis else com.hienthai.fastowin.platform.epochMillis() + offset) }
    LaunchedEffect(perks, frozen) {
        while (!frozen) {
            now = com.hienthai.fastowin.platform.epochMillis() + offset
            kotlinx.coroutines.delay(1_000)
        }
    }
    val seconds = ((perks.nextResetEpochMillis - now) / 1000).coerceAtLeast(0)
    fun two(v: Long) = v.toString().padStart(2, '0')
    return localized(TextKey.ClanChestTimeLeft, "time" to "${two(seconds / 3600)}:${two(seconds / 60 % 60)}:${two(seconds % 60)}")
}

/** Thẻ "Rương bang" ở trang Tổng quan của bang mình (6 trạng thái do server quyết định). */
@Composable
fun ClanChestCard(
    perks: ClanPerksResponse,
    isClaiming: Boolean,
    onClaim: () -> Unit,
    onPlayNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chest = perks.chest
    val ready = chest.state == ClanChestState.READY
    Column(
        modifier.fillMaxWidth()
            .a1Card(background = if (ready) ReadyBackground else A1Palette.Surface, border = if (ready) ReadyBorder else A1Palette.Line)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("clan_chest_card:${chest.state.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (chest.state) {
            ClanChestState.LOCKED -> {
                CardHeader(localized(TextKey.ClanChestTitle)) {
                    A1Tag(localized(TextKey.ClanPerkLevel, "level" to ClanPerks.CHEST_MIN_LEVEL), A1TagTone.SLATE, icon = Icons.Rounded.Lock)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClanChestArt(gray = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(localized(TextKey.ClanChestLockedTitle, "level" to ClanPerks.CHEST_MIN_LEVEL),
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = A1Palette.Ink)
                        Text(localized(TextKey.ClanChestLockedBody), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    }
                }
            }
            ClanChestState.CLAIMED -> {
                CardHeader(localized(TextKey.ClanChestTitle)) {
                    A1Tag(localized(TextKey.ClanChestClaimedTag), A1TagTone.GREEN, icon = Icons.Rounded.Check)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClanChestArt(gray = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(localized(TextKey.ClanChestClaimedTitle), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = A1Palette.Ink)
                        chest.reward?.let { ClanRewardGain(it.gold, it.gems) }
                        Text(localized(TextKey.ClanChestNextAt), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    }
                }
            }
            else -> {
                val countdown = rememberChestCountdown(perks)
                CardHeader(localized(TextKey.ClanChestTodayTitle)) {
                    Text(countdown, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), fontWeight = FontWeight.Bold,
                        color = if (ready) Color(0xFF7A4D00) else A1Palette.Muted, maxLines = 1)
                }
                val open = chest.playedToday >= chest.required
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClanChestArt(wobble = ready)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (open) localized(TextKey.ClanChestOpenTitle, "played" to chest.playedToday.coerceAtMost(chest.required), "required" to chest.required)
                            else localized(TextKey.ClanChestPlayed, "played" to chest.playedToday, "required" to chest.required),
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = if (ready) Brown else A1Palette.Ink
                        )
                        ClanChestDots(chest.playedToday.coerceAtMost(chest.required), chest.required)
                    }
                }
                when (chest.state) {
                    ClanChestState.READY -> ArcadeActionButton(
                        label = localized(TextKey.ClanChestOpenButton), onClick = onClaim, icon = Icons.Rounded.Redeem,
                        style = ArcadeActionStyle.GOLD, large = true, enabled = !isClaiming,
                        modifier = Modifier.fillMaxWidth().testTag("clan_chest_claim")
                    )
                    ClanChestState.NOT_PLAYED -> {
                        ClanNote(Icons.Rounded.Info, A1Palette.Blue2, localized(TextKey.ClanChestNotPlayedBody))
                        ArcadeActionButton(
                            label = localized(TextKey.ClanChestPlayNow), onClick = onPlayNow, icon = Icons.Rounded.PlayArrow,
                            style = ArcadeActionStyle.PRIMARY, large = true, modifier = Modifier.fillMaxWidth().testTag("clan_chest_play")
                        )
                    }
                    ClanChestState.NEW_MEMBER -> ClanNote(Icons.Rounded.Info, A1Palette.Blue2, localized(TextKey.ClanChestNewMemberBody))
                    else -> {
                        val missing = (chest.required - chest.playedToday).coerceAtLeast(1)
                        ClanNote(Icons.Rounded.Info, A1Palette.Blue2, localized(TextKey.ClanChestNeedMoreBody, "count" to missing) + " " +
                            localized(if (chest.playedByYou) TextKey.ClanChestYouPlayed else TextKey.ClanChestYouNotPlayed))
                        ArcadeActionButton(
                            label = localized(TextKey.ClanChestNeedMoreButton, "count" to missing), onClick = {}, icon = Icons.Rounded.Lock,
                            enabled = false, large = true, modifier = Modifier.fillMaxWidth().testTag("clan_chest_waiting")
                        )
                    }
                }
            }
        }
    }
}

/** Cặp icon + số (Vàng, Gem) thẳng hàng, cách nhau 14dp. */
@Composable
private fun ClanRewardGain(gold: Int, gems: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            A1CoinIcon(size = 20.dp); Text("+$gold", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = A1Palette.Ink)
        }
        if (gems > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            A1GemIcon(size = 19.dp); Text("+$gems", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = A1Palette.Ink)
        }
    }
}

@Composable
private fun PerkRow(icon: ImageVector, iconBackground: Color, iconTint: Color, text: String, sub: String?, unlocked: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(36.dp).background(if (unlocked) iconBackground else OffBackground, RoundedCornerShape(11.dp))
                .border(2.dp, if (unlocked) A1Palette.Line else OffBorder, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = if (unlocked) iconTint else OffBorder, modifier = Modifier.size(20.dp)) }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp), fontWeight = FontWeight.Bold,
                color = if (unlocked) A1Palette.Ink else OffText)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted) }
        }
        if (unlocked) Icon(Icons.Rounded.CheckCircle, null, tint = CheckGreen, modifier = Modifier.size(22.dp))
        else Icon(Icons.Rounded.Lock, null, tint = OffBorder, modifier = Modifier.size(20.dp))
    }
}

/** Mốc đầu tiên có [pick] > 0, để ghi "Mở ở cấp N" cho phúc lợi chưa có. */
private fun firstLevel(pick: (ClanPerkTier) -> Int): Int = ClanPerks.tiers.first { pick(it) > 0 }.level

/** Thẻ "Phúc lợi bang": 4 phúc lợi chính (đã có / còn khoá) và mốc lớn kế tiếp. */
@Composable
fun ClanPerksCard(level: Int, onOpenAll: () -> Unit, modifier: Modifier = Modifier) {
    val tier = ClanPerks.forLevel(level)
    val firstSpins = ClanPerks.tiers.first { it.freeWheelSpins > 1 }
    Column(
        modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp).testTag("clan_perks_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CardHeader(localized(TextKey.ClanPerksTitle)) {
            Row(
                Modifier.heightIn(min = 44.dp).clickable(onClick = onOpenAll).padding(start = 8.dp).testTag("clan_perks_all"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(localized(TextKey.ClanPerksAll), style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    color = Color(0xFF1F5FB0), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF1F5FB0), modifier = Modifier.size(18.dp))
            }
        }
        val xpLevel = firstLevel { it.xpBonusPercent }
        PerkRow(Icons.Rounded.Star, Color(0xFFDCEBFF), A1Palette.Blue2,
            localized(TextKey.ClanPerkXp, "percent" to (tier.xpBonusPercent.takeIf { it > 0 } ?: ClanPerks.forLevel(xpLevel).xpBonusPercent)),
            if (tier.xpBonusPercent > 0) null else localized(TextKey.ClanPerkUnlockAt, "level" to xpLevel), tier.xpBonusPercent > 0)
        val goldLevel = firstLevel { it.winGoldBonusPercent }
        PerkRow(Icons.Rounded.Paid, Color(0xFFFFF3C4), A1Palette.YellowDeep,
            localized(TextKey.ClanPerkWinGold, "percent" to (tier.winGoldBonusPercent.takeIf { it > 0 } ?: ClanPerks.forLevel(goldLevel).winGoldBonusPercent)),
            if (tier.winGoldBonusPercent > 0) null else localized(TextKey.ClanPerkUnlockAt, "level" to goldLevel), tier.winGoldBonusPercent > 0)
        val spinsUnlocked = tier.freeWheelSpins > 1
        PerkRow(Icons.Rounded.Cyclone, Color(0xFFFFE3EE), Color(0xFFC2185B),
            localized(TextKey.ClanPerkSpins, "count" to (if (spinsUnlocked) tier.freeWheelSpins else firstSpins.freeWheelSpins)),
            if (spinsUnlocked) localized(TextKey.ClanPerkSpinsSub, "count" to tier.freeWheelSpins - 1)
            else localized(TextKey.ClanPerkUnlockAt, "level" to firstSpins.level), spinsUnlocked)
        PerkRow(Icons.Rounded.Redeem, Color(0xFFF3E3D0), Color(0xFF7D3D10), localized(TextKey.ClanPerkChest),
            if (tier.chestUnlocked) null else localized(TextKey.ClanPerkUnlockAt, "level" to ClanPerks.CHEST_MIN_LEVEL), tier.chestUnlocked)
        // Mốc lớn kế tiếp có thẻ sự kiện tăng (cấp 10, 20) – thẻ tím luôn chỉ ra phần thưởng đáng cày tiếp.
        ClanPerks.tiers.firstOrNull { it.level > level && it.eventCardChancePercent > tier.eventCardChancePercent }?.let { goal ->
            Row(
                Modifier.fillMaxWidth().background(PurpleSoft, RoundedCornerShape(16.dp)).border(2.dp, PurpleBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.LockOpen, null, tint = A1Palette.Purple2, modifier = Modifier.size(22.dp))
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = PurpleInk)) { append(localized(TextKey.ClanPerkLevel, "level" to goal.level) + ": ") }
                    withStyle(SpanStyle(color = PurpleText)) { append(clanTierSummary(goal, tier, includeChest = false)) }
                }, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Những gì [tier] thêm so với [previous], nối bằng " · " (dùng ở thẻ "Cấp 10" và bảng phúc lợi).
 * Thẻ "Phúc lợi bang" đã có dòng "Rương bang mỗi ngày · Mở ở cấp 7" nên bỏ rương khỏi thẻ mốc ([includeChest] = false).
 */
@Composable
fun clanTierSummary(tier: ClanPerkTier, previous: ClanPerkTier?, includeChest: Boolean = true): String {
    val parts = buildList {
        if (tier.xpBonusPercent > (previous?.xpBonusPercent ?: 0)) add(localized(TextKey.ClanPerkTierXp, "percent" to tier.xpBonusPercent))
        if (tier.winGoldBonusPercent > (previous?.winGoldBonusPercent ?: 0)) add(localized(TextKey.ClanPerkWinGold, "percent" to tier.winGoldBonusPercent))
        if (tier.freeWheelSpins > (previous?.freeWheelSpins ?: 1)) add(localized(TextKey.ClanPerkTierSpins, "count" to tier.freeWheelSpins))
        if (tier.chestUnlocked && previous?.chestUnlocked != true) { if (includeChest) add(localized(TextKey.ClanPerkTierChest)) }
        else if (tier.chestGold > (previous?.chestGold ?: 0)) add(localized(TextKey.ClanPerkTierBiggerChest, "gold" to tier.chestGold))
        if (tier.eventCardChancePercent > (previous?.eventCardChancePercent ?: 0)) add(localized(TextKey.ClanPerkTierCards, "percent" to tier.eventCardChancePercent))
    }
    // Một mốc chỉ có XP thì ghi rõ "mỗi trận" như thẻ phúc lợi.
    return if (parts.size == 1 && tier.xpBonusPercent > (previous?.xpBonusPercent ?: 0)) localized(TextKey.ClanPerkXp, "percent" to tier.xpBonusPercent)
    else parts.joinToString(" · ")
}

/** Màn "Phúc lợi bang" đầy đủ (bấm "Tất cả"): tiến trình bang và mọi mốc cấp. */
@Composable
fun ClanPerkTiersScreen(clanName: String, level: Int, currentExperience: Int, nextLevelExperience: Int, onBack: () -> Unit) {
    val current = ClanPerks.forLevel(level)
    AccountFullScreen(localized(TextKey.ClanPerksTitle), onBack, "clan_perk_tiers") {
        Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CardHeader("$clanName · ${localized(TextKey.ClanPerkLevel, "level" to level)}")
            val max = nextLevelExperience <= 0
            A1ProgressBar(if (max) 1f else currentExperience.toFloat() / nextLevelExperience, listOf(A1Palette.Purple1, A1Palette.Purple2))
            Text(
                if (max) localized(TextKey.MaximumLevel)
                else localized(TextKey.ClanPerkTiersProgress, "current" to formatNumber(currentExperience), "need" to formatNumber(nextLevelExperience), "next" to level + 1),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted
            )
        }
        Column(Modifier.fillMaxWidth().a1Card().padding(6.dp)) {
            val shown = ClanPerks.tiers.drop(1)
            shown.forEachIndexed { index, tier ->
                val done = tier.level <= level
                val isCurrent = tier.level == current.level
                // Đường gạch chỉ giữa hai mốc thường; mốc đang hưởng có nền tím riêng.
                val divider = index < shown.lastIndex && !isCurrent && shown[index + 1].level != current.level
                Row(
                    Modifier.fillMaxWidth().then(if (isCurrent) Modifier.background(PurpleSoft, RoundedCornerShape(16.dp)) else Modifier)
                        .a1DashedDivider(divider)
                        .padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}
                        .testTag("clan_perk_tier:${tier.level}"),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(46.dp)
                            .background(if (done) Brush.verticalGradient(listOf(A1Palette.Purple1, A1Palette.Purple2)) else Brush.verticalGradient(listOf(OffBackground, OffBackground)), RoundedCornerShape(14.dp))
                            .border(2.5.dp, if (done) A1Palette.Line else OffBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${tier.level}", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = if (done) Color.White else OffBorder)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(localized(TextKey.ClanPerkLevel, "level" to tier.level), style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            color = if (done) A1Palette.Ink else OffText)
                        Text(clanTierSummary(tier, ClanPerks.tiers.getOrNull(ClanPerks.tiers.indexOf(tier) - 1)),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp), fontWeight = FontWeight.SemiBold,
                            color = if (done) A1Palette.Ink else OffText)
                    }
                    if (done) Icon(Icons.Rounded.CheckCircle, null, tint = CheckGreen, modifier = Modifier.size(22.dp))
                    else Icon(Icons.Rounded.Lock, null, tint = OffBorder, modifier = Modifier.size(20.dp))
                }
            }
        }
        ClanNote(Icons.Rounded.Info, A1Palette.Blue2, localized(TextKey.ClanPerkTiersNote))
    }
}

/** Popup sau khi mở rương: nắp bật lên, ô Vàng (và Gem nếu có). */
@Composable
fun ClanChestRewardDialog(reward: ClanChestReward, onDismiss: () -> Unit) {
    ArcadeDialog(
        title = localized(TextKey.ClanChestDialogTitle),
        subtitle = localized(TextKey.ClanChestDialogBody),
        onDismissRequest = onDismiss,
        heroContent = { ClanChestArt(scale = 1.1f, lidOpen = true, modifier = Modifier.padding(top = 18.dp)) },
        heroOverlap = 60.dp
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).testTag("clan_chest_reward"), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            RewardTile(Modifier.widthIn(max = 160.dp).weight(1f), { A1CoinIcon(size = 30.dp) }, "+${reward.gold}", localized(TextKey.Gold))
            if (reward.gems > 0) RewardTile(Modifier.widthIn(max = 160.dp).weight(1f), { A1GemIcon(size = 28.dp) }, "+${reward.gems}", localized(TextKey.Gems))
        }
        ArcadeActionButton(localized(TextKey.ClanChestDialogClaim), onDismiss, style = ArcadeActionStyle.GOLD, large = true,
            modifier = Modifier.fillMaxWidth().testTag("clan_chest_reward_ok"))
    }
}

@Composable
private fun RewardTile(modifier: Modifier, icon: @Composable () -> Unit, value: String, label: String) {
    Column(
        modifier.fillMaxHeight().a1Card(radius = 18.dp, depth = 4.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Khung icon cố định để số và nhãn của ô Vàng/Gem thẳng hàng dù icon khác cỡ.
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { icon() }
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp), color = A1Palette.Ink)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
    }
}

/** Ở Tìm bang: tối đa 2 nhãn phúc lợi nổi bật theo cấp; bang cấp 1 ghi "Bang mới". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClanPerkChips(level: Int, modifier: Modifier = Modifier) {
    val tier = ClanPerks.forLevel(level)
    FlowRow(modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (tier.xpBonusPercent == 0) {
            A1Tag(localized(TextKey.ClanNewTag), A1TagTone.SLATE)
            return@FlowRow
        }
        A1Tag("+${tier.xpBonusPercent}% XP", A1TagTone.PURPLE)
        val chestLabel = localized(TextKey.ClanPerkChest)
        val spinsLabel = localized(TextKey.ClanPerkSpins, "count" to tier.freeWheelSpins)
        when {
            tier.chestUnlocked -> A1Tag(localized(TextKey.ClanPerkChipDaily), A1TagTone.YELLOW, icon = Icons.Rounded.Redeem,
                modifier = Modifier.semantics { contentDescription = chestLabel })
            tier.freeWheelSpins > 1 -> A1Tag(localized(TextKey.ClanPerkChipSpins, "count" to tier.freeWheelSpins), A1TagTone.BLUE, icon = Icons.Rounded.Cyclone,
                modifier = Modifier.semantics { contentDescription = spinsLabel })
        }
    }
}

/** Dòng tím "Thưởng bang cấp N" ở màn kết quả: Vàng, XP thêm và kinh nghiệm góp cho bang. */
@Composable
fun ClanResultBonusRow(level: Int, gold: Int, xp: Int, clanExperience: Int, modifier: Modifier = Modifier, clanExperienceCapped: Boolean = false) {
    val cappedLabel = localized(TextKey.ClanResultKnCapped)
    val a11y = localized(TextKey.ClanResultBonusA11y, "gold" to gold, "xp" to xp, "kn" to clanExperience)
        .let { if (clanExperienceCapped) "$it. $cappedLabel" else it }
    Row(
        modifier.fillMaxWidth().background(PurpleSoft, RoundedCornerShape(16.dp)).border(2.dp, PurpleBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp).semantics(mergeDescendants = true) { contentDescription = a11y }
            .testTag("result_clan_bonus"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.Shield, null, tint = A1Palette.Purple2, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(localized(TextKey.ClanResultBonusTitle, "level" to level), style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), color = PurpleInk)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp)
                if (gold > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    A1CoinIcon(size = 18.dp); Text("+$gold", style = style, color = PurpleInk)
                }
                if (xp > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(19.dp)); Text("+$xp", style = style, color = PurpleInk)
                }
                if (clanExperience > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Shield, null, tint = A1Palette.Purple2, modifier = Modifier.size(18.dp))
                    Text(localized(TextKey.ClanResultKn, "amount" to clanExperience), style = style, color = PurpleInk)
                }
            }
            // Đã góp đủ 100 KN hôm nay: một dòng riêng "+0 KN (đã góp đủ hôm nay)" để không ngắt giữa chừng ở 360dp.
            if (clanExperience == 0 && clanExperienceCapped) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.Shield, null, tint = A1Palette.Purple2, modifier = Modifier.size(18.dp))
                Text(cappedLabel, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), fontWeight = FontWeight.SemiBold, color = PurpleText)
            }
        }
    }
}

/** Dòng ghi chú trong thẻ Tiến trình bang: phần kinh nghiệm góp từ trận đấu hôm nay. */
@Composable
fun ClanMatchExperienceNote(today: Int, cap: Int) {
    ClanNote(Icons.Rounded.SportsEsports, A1Palette.Purple2, localized(TextKey.ClanProgressMatchNote, "today" to today, "cap" to cap),
        Modifier.testTag("clan_match_experience_note"))
}

/** Dòng tím ở Vòng quay khi bang cho thêm lượt miễn phí. */
@Composable
fun LuckyWheelClanExtraNote(extra: Int, clanLevel: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("lucky_wheel_clan_extra"), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Shield, null, tint = A1Palette.Purple2, modifier = Modifier.size(18.dp))
        Text(localized(TextKey.LuckyWheelClanExtra, "count" to extra, "level" to clanLevel), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            fontWeight = FontWeight.SemiBold, color = PurpleText, textAlign = TextAlign.Center)
    }
}
