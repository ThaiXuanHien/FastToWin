package com.hienthai.fastowin.ui.components

import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.ui.unit.sp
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
    onDismiss: () -> Unit,
    /** Opens Shop › Plays; null hides the button (guests, checkout paused). */
    onBuyPlays: (() -> Unit)? = null,
    /** Starts a casual match of the same mode instead; null hides the button. */
    onPlayCasual: (() -> Unit)? = null
) {
    val total = (quota?.baseMatches ?: 20) + (quota?.bonusMatchesGranted ?: 0)
    ArcadeDialog(
        title = localized(TextKey.QsRankedOutTitle),
        onDismissRequest = onDismiss,
        // Thiết kế "Hết lượt đấu xếp hạng" (docs/design/quota-shop ô 3): ô vé hồng nhô lên, đấu thường vẫn miễn phí.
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
                    text = androidx.compose.ui.text.buildAnnotatedString {
                        append(localized(TextKey.QsRankedOutBody, "total" to (quota?.baseMatches ?: 20)))
                        append(" ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold))
                        append(localized(TextKey.QsRankedOutCasualFree))
                        pop()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = A1Palette.Ink,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = localized(
                        TextKey.QsRankedOutStatus,
                        "left" to (quota?.dailyMatchesRemaining ?: 0),
                        "total" to total,
                        "banked" to (quota?.bankedMatches ?: 0L)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("online_quota_dialog_remaining"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = A1Palette.Ink,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                if (rewardedAdState.isReady) {
                    ArcadeActionButton(
                        label = localized(if (rewardedAdState.isPendingVerification) TextKey.RewardedAdVerifyRetry else TextKey.QsWatchAdPlus2),
                        onClick = onWatchAd,
                        enabled = !rewardedAdState.isLoading && !isClaiming,
                        icon = androidx.compose.material.icons.Icons.Rounded.SmartDisplay,
                        modifier = Modifier.fillMaxWidth().testTag("watch_rewarded_ad")
                    )
                } else {
                    // Không có quảng cáo (vd. Android đang tắt quảng cáo): nói rõ lý do thay vì ẩn nút không lời giải thích.
                    Text(
                        text = rewardedAdState.error?.let { localized(it) } ?: localized(TextKey.RewardedAdUnavailable),
                        modifier = Modifier.fillMaxWidth().testTag("rewarded_ad_unavailable"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = A1Palette.Muted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                onBuyPlays?.let { buy ->
                    val offer = com.hienthai.fastowin.protocol.PLAY_CREDIT_OFFERS.first()
                    ArcadeActionButton(
                        label = localized(TextKey.QsBuyPlaysCaps),
                        onClick = buy,
                        style = ArcadeActionStyle.SUCCESS,
                        icon = androidx.compose.material.icons.Icons.Rounded.Storefront,
                        modifier = Modifier.fillMaxWidth().testTag("play_quota_buy"),
                        trailing = {
                            WhitePricePill(
                                text = localized(TextKey.QsBuyPlaysTag, "gems" to offer.gems, "plays" to offer.plays),
                                ink = A1Palette.GreenDeep
                            )
                        }
                    )
                }
                onPlayCasual?.let { play ->
                    ArcadeActionButton(
                        label = localized(TextKey.QsPlayCasual),
                        onClick = play,
                        style = ArcadeActionStyle.OUTLINE,
                        icon = CrossedSwordsIcon,
                        modifier = Modifier.fillMaxWidth().testTag("play_quota_casual")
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
            androidx.compose.material3.TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("play_quota_close")
            ) {
                Text(
                    localized(TextKey.Close),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Muted
                )
            }
        }
    }
}

/** White price pill inside a coloured button: solid white, coloured border and text, Gem first. */
@Composable
fun WhitePricePill(text: String, ink: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    androidx.compose.foundation.layout.Row(
        modifier.heightIn(min = 28.dp)
            .background(androidx.compose.ui.graphics.Color.White, shape)
            .border(2.dp, ink, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        A1GemIcon(size = 18.dp)
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp, shadow = null),
            fontWeight = FontWeight.ExtraBold,
            color = ink,
            maxLines = 1,
            softWrap = false
        )
    }
}
