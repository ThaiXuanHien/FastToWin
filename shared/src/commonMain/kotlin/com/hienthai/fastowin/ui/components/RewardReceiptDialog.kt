package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.theme.A1Palette

/** Granted amounts for one acknowledged action; callers own receipt identity and consumption. */
data class RewardReceiptAmounts(val gold: Long = 0, val xp: Long = 0, val gems: Long = 0, val plays: Long = 0)

/**
 * Hộp thoại "Nhận thưởng!" (thiết kế A1): ô quà vàng nhô lên, dòng mô tả, các ô phần thưởng nằm ngang
 * (Vàng, XP, Gem, lượt chơi) và nút vàng lớn TUYỆT VỜI.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RewardReceiptDialog(
    reward: RewardReceiptAmounts,
    onDismiss: () -> Unit,
    title: String = localized(TextKey.RewardDialogTitle),
    subtitle: String? = null,
    xpLabel: String = "XP"
) {
    ArcadeDialog(
        title = title,
        onDismissRequest = onDismiss,
        subtitle = subtitle,
        heroIcon = Icons.Rounded.Redeem,
        heroTone = A1HeroTone.YELLOW,
        modifier = Modifier.testTag("reward_receipt_dialog"),
        fixedActions = {
            ArcadeActionButton(
                localized(TextKey.ShopAwesome), onDismiss,
                modifier = Modifier.fillMaxWidth().testTag("reward_receipt_close"),
                style = ArcadeActionStyle.GOLD,
                large = true
            )
        }
    ) {
        val groupSeparator = if (LocalLocalization.current.language == AppLanguage.VIETNAMESE) "." else ","
        fun format(amount: Long) = "+" + amount.toString().reversed().chunked(3).joinToString(groupSeparator).reversed()
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (reward.gold > 0) A1RewardTile({ A1CoinIcon(size = 36.dp) }, format(reward.gold), Modifier.testTag("reward_receipt_gold"))
            if (reward.xp > 0) A1RewardTile(
                { Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(38.dp)) },
                "${format(reward.xp)} $xpLabel",
                Modifier.testTag("reward_receipt_xp")
            )
            if (reward.gems > 0) A1RewardTile({ A1GemIcon(size = 34.dp) }, format(reward.gems), Modifier.testTag("reward_receipt_gems"))
            if (reward.plays > 0) A1RewardTile(
                { Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, tint = Color(0xFFFF4F8A), modifier = Modifier.size(38.dp)) },
                "${format(reward.plays)} ${localized(TextKey.BankedPlays)}",
                Modifier.testTag("reward_receipt_plays")
            )
        }
    }
}
