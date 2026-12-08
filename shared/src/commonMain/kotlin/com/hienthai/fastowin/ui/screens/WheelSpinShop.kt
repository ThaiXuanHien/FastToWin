package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SPIN_PACKS
import com.hienthai.fastowin.state.LuckyWheelUiState
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1HeroTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.WhitePricePill
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette

/** Shop › Wheel (design docs/design/quota-shop ô 6): bought spins, packs 1/5/10 and the odds. */
@Composable
internal fun WheelSpinShop(
    wheel: LuckyWheelUiState,
    gems: Int,
    onBuy: (Int) -> Unit,
    onOdds: () -> Unit,
    onOpenWheel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val price = wheel.spinPriceGems
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp).testTag("wheel_spin_balance"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ShopIconBox(ShopIconBoxTone.YELLOW) { MiniWheelIcon(wiggle = false, width = 36.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    localized(TextKey.QsBoughtSpinsTitle, "count" to wheel.boughtSpins),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = A1Palette.Ink
                )
                Text(
                    localized(TextKey.QsBoughtSpinsBody),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = A1Palette.Muted
                )
            }
        }
        LUCKY_WHEEL_SPIN_PACKS.forEach { spins ->
            val cost = spins * price
            ShopOfferRow(
                icon = { ShopIconBox(ShopIconBoxTone.YELLOW) { MiniWheelIcon(wiggle = false, width = 36.dp) } },
                title = spinPackName(spins),
                subtitle = null,
                gemsCost = cost,
                enabled = !wheel.isPurchasing,
                buttonLabel = if (gems < cost) localized(TextKey.NotEnoughGems) else localized(TextKey.ShopExchangeFor, "gems" to cost),
                onClick = { onBuy(spins) },
                modifier = Modifier.testTag("wheel_spin_offer:$spins"),
                buttonTag = "wheel_spin_buy:$spins",
                // "10 lượt quay" stays on one line at 360dp (the price has at most two digits).
                buttonMaxWidth = 96.dp
            )
        }
        Row(
            Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp).testTag("wheel_spin_odds_note"),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).background(Color.White, RoundedCornerShape(12.dp)).border(2.dp, A1Palette.Line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Percent, null, tint = A1Palette.Line, modifier = Modifier.size(24.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    localized(TextKey.QsSpinOddsNote),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = A1Palette.Ink
                )
                OddsLink(onOdds)
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.QsGoToWheel),
            onClick = onOpenWheel,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("wheel_spin_go")
        )
    }
}

@Composable
private fun spinPackName(spins: Int): String =
    if (spins == 1) localized(TextKey.QsSpinPackOne) else localized(TextKey.QsSpinPack, "count" to spins)

/** "Xem tỉ lệ ›": underlined link text, the chevron is not underlined. 48dp touch target. */
@Composable
internal fun OddsLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = 32.dp).clickable(role = Role.Button, onClick = onClick).testTag("wheel_odds_link"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            localized(TextKey.QsSeeOdds),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, textDecoration = TextDecoration.Underline),
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF1F5FB0)
        )
        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF1F5FB0), modifier = Modifier.size(20.dp))
    }
}

/**
 * Buy-spins confirmation (design ô 7): wheel hero, the odds note and link, the Gem balance before → after,
 * a green MUA button with the price, and Huỷ. Without enough Gems the button becomes NẠP GEM.
 */
@Composable
fun BuySpinsDialog(
    spins: Int,
    priceGems: Int,
    gems: Int,
    pending: Boolean,
    onConfirm: () -> Unit,
    onTopUp: () -> Unit,
    onOdds: () -> Unit,
    onDismiss: () -> Unit,
    /** Shown from the wheel screen: a link to the Shop for bigger packs. */
    onMoreInShop: (() -> Unit)? = null
) {
    val cost = spins * priceGems
    val enough = gems >= cost
    ArcadeDialog(
        title = if (spins == 1) localized(TextKey.QsBuySpinTitleOne) else localized(TextKey.QsBuySpinsTitle, "count" to spins),
        onDismissRequest = { if (!pending) onDismiss() },
        heroContent = {
            androidx.compose.foundation.layout.Box(
                Modifier.size(88.dp).background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(A1Palette.Yellow1, A1Palette.Yellow3)), RoundedCornerShape(26.dp)
                ).border(3.dp, A1Palette.YellowBorder, RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) { MiniWheelIcon(wiggle = false, width = 56.dp) }
        },
        heroOverlap = 44.dp,
        modifier = Modifier.testTag("wheel_buy_dialog")
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                localized(TextKey.QsBuySpinsBody),
                style = MaterialTheme.typography.bodyLarge,
                color = A1Palette.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            OddsLink(onOdds)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("wheel_buy_balance")) {
                A1GemIcon(size = 24.dp)
                Spacer(Modifier.width(6.dp))
                Text(gems.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = A1Palette.Muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                A1GemIcon(size = 24.dp)
                Spacer(Modifier.width(6.dp))
                Text((gems - cost).coerceAtLeast(0).toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                    color = if (enough) A1Palette.Ink else Color(0xFF8A1A22))
            }
            if (enough) ArcadeActionButton(
                label = localized(TextKey.QsBuyCaps),
                onClick = onConfirm,
                enabled = !pending,
                style = ArcadeActionStyle.SUCCESS,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("wheel_buy_confirm"),
                trailing = { WhitePricePill(cost.toString(), A1Palette.GreenDeep) }
            ) else ArcadeActionButton(
                label = localized(TextKey.QsTopUpGems),
                onClick = onTopUp,
                style = ArcadeActionStyle.SUCCESS,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("wheel_buy_top_up")
            )
            ArcadeActionButton(
                label = localized(TextKey.Cancel),
                onClick = onDismiss,
                enabled = !pending,
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth().testTag("wheel_buy_cancel")
            )
            onMoreInShop?.let {
                TextButton(onClick = it, enabled = !pending, modifier = Modifier.heightIn(min = 48.dp).testTag("wheel_buy_more")) {
                    Text(localized(TextKey.QsMoreInShop), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                        color = A1Palette.BlueDeep)
                }
            }
        }
    }
}
