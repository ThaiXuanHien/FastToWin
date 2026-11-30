package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.RankedTier
import com.hienthai.fastowin.protocol.SeasonCosmeticRewardSnapshot
import com.hienthai.fastowin.protocol.SeasonRewardReceiptSnapshot
import com.hienthai.fastowin.state.AppNotification
import com.hienthai.fastowin.state.AppNotificationDestination
import com.hienthai.fastowin.state.AppNotificationKind
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.ProgressionUnlockDialog
import com.hienthai.fastowin.ui.components.RewardReceiptAmounts
import com.hienthai.fastowin.ui.components.RewardReceiptDialog
import com.hienthai.fastowin.ui.components.SeasonRewardSummaryDialog
import com.hienthai.fastowin.ui.components.UpdateAvailableDialog
import com.hienthai.fastowin.ui.theme.FastToWinTheme

@Composable
private fun DialogFrame(content: @Composable () -> Unit) {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            A1SkyBackdrop(Modifier.fillMaxSize()) { content() }
        }
    }
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun rewardDialogA1() = DialogFrame {
    RewardReceiptDialog(RewardReceiptAmounts(gold = 200, xp = 20), onDismiss = {}, subtitle = "Điểm danh ngày 12 · Chuỗi 12 ngày")
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun updateDialogA1() = DialogFrame { UpdateAvailableDialog(onUpdate = {}, onDismiss = {}) }

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun levelUpDialogA1() = DialogFrame {
    ProgressionUnlockDialog(
        AppNotification(
            "lv", AppNotificationKind.COSMETIC, "Lên cấp 45!", "Chế độ mới đã mở khoá.", 0L,
            destination = AppNotificationDestination.PROFILE, rewardGold = 500, rewardXp = 0, rewardGems = 5
        ),
        onDismiss = {}
    )
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun seasonSummaryDialogA1() = DialogFrame {
    SeasonRewardSummaryDialog(
        SeasonRewardReceiptSnapshot(
            seasonNumber = 6, seasonName = "Mùa 6", tier = RankedTier.GOLD, peakRating = 1810, gold = 0, gems = 40,
            awardedAtEpochMillis = 0L, cosmetic = SeasonCosmeticRewardSnapshot("frame_gold", "Khung mùa", CosmeticType.FRAME)
        ),
        onAcknowledge = {}
    )
}
