package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.state.AppNotification
import com.hienthai.fastowin.state.AppNotificationKind
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * Hộp thoại "Lên cấp" / mở khoá thành tích (thiết kế A1): ô xanh lá mũi tên lên (thành tích: cúp vàng kim),
 * tiêu đề + lời nhắn, các ô phần thưởng và nút vàng lớn TUYỆT VỜI.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressionUnlockDialog(notification: AppNotification, onDismiss: () -> Unit) {
    val achievement = notification.kind == AppNotificationKind.ACHIEVEMENT
    ArcadeDialog(
        title = notification.title,
        subtitle = notification.message,
        onDismissRequest = onDismiss,
        heroIcon = if (achievement) Icons.Rounded.EmojiEvents else Icons.Rounded.Upgrade,
        heroTone = if (achievement) A1HeroTone.GOLD else A1HeroTone.GREEN,
        modifier = Modifier.testTag("progression_unlock_dialog"),
        fixedActions = {
            ArcadeActionButton(
                label = localized(TextKey.ShopAwesome),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().testTag("progression_unlock_close"),
                style = ArcadeActionStyle.GOLD,
                large = true
            )
        }
    ) {
        val hasRewards = notification.rewardGold > 0 || notification.rewardXp > 0 || notification.rewardGems > 0
        if (hasRewards) FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (notification.rewardGold > 0) A1RewardTile({ A1CoinIcon(size = 36.dp) }, "+${notification.rewardGold}", Modifier.testTag("progression_unlock_gold"))
            if (notification.rewardXp > 0) A1RewardTile(
                { Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(38.dp)) },
                "+${notification.rewardXp} XP",
                Modifier.testTag("progression_unlock_xp")
            )
            if (notification.rewardGems > 0) A1RewardTile({ A1GemIcon(size = 34.dp) }, "+${notification.rewardGems}", Modifier.testTag("progression_unlock_gems"))
        }
    }
}
