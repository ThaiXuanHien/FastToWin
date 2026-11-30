package com.hienthai.fastowin.ui.components

import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hienthai.fastowin.ui.theme.A1Palette
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.platform.RewardedAdGatewayState
import com.hienthai.fastowin.platform.rewardedAdFeedback
import com.hienthai.fastowin.protocol.PlayQuotaSnapshot

@Composable
fun PlayQuotaExhaustedDialog(
    quota: PlayQuotaSnapshot?,
    rewardedAdState: RewardedAdGatewayState,
    isClaiming: Boolean,
    onWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    ArcadeDialog(
        title = localized(TextKey.OnlineQuotaExhaustedTitle),
        subtitle = localized(TextKey.OnlineQuotaExhaustedMessage),
        onDismissRequest = onDismiss,
        // Thiết kế A1 "Hết lượt chơi": ô vé hồng nhô lên, nút xanh xem quảng cáo, nút trắng đóng.
        heroIcon = androidx.compose.material.icons.Icons.Rounded.ConfirmationNumber,
        heroTone = A1HeroTone.PINK,
        modifier = Modifier.testTag("play_quota_dialog")
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = localized(
                        TextKey.OnlineMatchesRemaining,
                        "remaining" to (quota?.dailyMatchesRemaining ?: 0),
                        "total" to ((quota?.baseMatches ?: 10) + (quota?.bonusMatchesGranted ?: 0))
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("online_quota_dialog_remaining"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = A1Palette.Ink,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                if (rewardedAdState.isReady) {
                    ArcadeActionButton(
                        label = localized(if (rewardedAdState.isPendingVerification) TextKey.RewardedAdVerifyRetry else TextKey.WatchAdForTwoMatches),
                        onClick = onWatchAd,
                        enabled = !rewardedAdState.isLoading && !isClaiming,
                        icon = androidx.compose.material.icons.Icons.Rounded.SmartDisplay,
                        modifier = Modifier.fillMaxWidth().testTag("watch_rewarded_ad")
                    )
                } else {
                    Text(
                        text = rewardedAdState.error?.let { localized(it) }
                            ?: localized(TextKey.RewardedAdUnavailable),
                        modifier = Modifier.fillMaxWidth().testTag("rewarded_ad_unavailable"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = A1Palette.Muted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                val feedback = rewardedAdFeedback(rewardedAdState)
                if (feedback.isNotEmpty() && rewardedAdState.isReady) {
                    Column(modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("rewarded_ad_feedback"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedback.forEach { message ->
                            Text(text = localized(message), style = MaterialTheme.typography.bodySmall,
                                color = A1Palette.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            ArcadeActionButton(
                label = localized(TextKey.Close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().testTag("play_quota_close"),
                style = ArcadeActionStyle.OUTLINE
            )
        }
    }
}
