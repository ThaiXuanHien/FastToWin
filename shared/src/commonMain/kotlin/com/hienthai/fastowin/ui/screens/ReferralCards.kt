package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.ReferralInviteStatus
import com.hienthai.fastowin.protocol.ReferralInvitee
import com.hienthai.fastowin.protocol.ReferralReward
import com.hienthai.fastowin.protocol.ReferralSummary
import com.hienthai.fastowin.state.ReferralUiState
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.ArcadeHeaderIconButton
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/** What the Friends screen needs to draw the invite cards (issue #187). */
class ReferralBinding(
    val state: ReferralUiState,
    val nowMillis: Long,
    val onDraftChange: (String) -> Unit,
    val onClaim: () -> Unit,
    val onShare: () -> Unit,
    val onPlayNow: () -> Unit,
    val onDismissClaimed: () -> Unit
)

/** Hides the "Enter code · Add friend" card while the invite-code card asks for the same kind of code. */
internal fun ReferralBinding?.hidesFriendCodeCard(): Boolean = this?.state?.canClaim == true

private val YellowBorder = Color(0xFFE0A100)
private val YellowSoft = Color(0xFFFFF8DC)
private val YellowText = Color(0xFF7A4D00)
private val DashedBlue = Color(0xFFB9D2EE)

@Composable
internal fun referralRewardText(reward: ReferralReward): String = when {
    reward.gems <= 0 -> localized(TextKey.ReferralAmountGold, "gold" to reward.gold)
    reward.gold <= 0 -> localized(TextKey.ReferralAmountGems, "gems" to reward.gems)
    else -> localized(TextKey.ReferralAmountBoth, "gold" to reward.gold, "gems" to reward.gems)
}

@Composable
private fun RewardAmount(reward: ReferralReward, large: Boolean = false, color: Color = YellowText) {
    val style = MaterialTheme.typography.titleMedium.copy(fontSize = if (large) 18.sp else 15.sp)
    val icon = if (large) 20.dp else 16.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {}) {
        if (reward.gold > 0 || reward.gems <= 0) {
            Text(reward.gold.toString(), style = style, color = color)
            A1CoinIcon(size = icon)
        }
        if (reward.gems > 0) {
            if (reward.gold > 0) Spacer(Modifier.width(2.dp))
            Text(reward.gems.toString(), style = style, color = color)
            A1GemIcon(size = icon)
        }
    }
}

@Composable
private fun GiftBadge(size: androidx.compose.ui.unit.Dp = 56.dp) {
    Box(
        Modifier
            .size(size)
            .a1Card(radius = 18.dp, depth = 4.dp, border = Color(0xFF7A4D00), background = Color.Transparent)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF3A6), Color(0xFFE0A100))), RoundedCornerShape(18.dp))
            .border(3.dp, Color(0xFF7A4D00), RoundedCornerShape(18.dp))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
private fun TileIcon(icon: ImageVector, background: Color, tint: Color = Color.White) {
    Box(
        Modifier.size(40.dp).background(background, RoundedCornerShape(12.dp)).border(2.dp, A1Palette.Line, RoundedCornerShape(12.dp))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun CardTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = A1Palette.Ink)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
    }
}

@Composable
private fun OwnCodeBox(code: String, large: Boolean) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .border(3.dp, DashedBlue, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(localized(TextKey.ReferralYourCode), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = A1Palette.Muted)
            Text(code, style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = if (large) 28.sp else 24.sp, letterSpacing = 3.sp), color = A1Palette.Ink,
                modifier = Modifier.testTag("referral_own_code"))
        }
        ArcadeHeaderIconButton(onClick = { clipboard.setText(AnnotatedString(code)); copied = true }) {
            Icon(
                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = localized(if (copied) TextKey.Copied else TextKey.ReferralCopyCode),
                tint = A1Palette.Ink
            )
        }
    }
}

/** "Invite friends, both get rewards": full on the inviter's screen, [compact] for a brand-new player. */
@Composable
internal fun ReferralInviteCard(summary: ReferralSummary, nowMillis: Long, compact: Boolean, onShare: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().a1Card().padding(16.dp).testTag("referral_invite_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GiftBadge(if (compact) 48.dp else 56.dp)
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(localized(TextKey.ReferralInviteTitle), style = MaterialTheme.typography.titleMedium, color = A1Palette.Ink)
                    Text(
                        localized(TextKey.ReferralCompactRewards, "inviter" to referralRewardText(summary.inviterReward),
                            "friend" to referralRewardText(summary.newPlayerReward)),
                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted
                    )
                }
            } else {
                CardTitle(localized(TextKey.ReferralInviteTitle),
                    localized(TextKey.ReferralInviteSubtitle, "count" to summary.requiredMatches))
            }
        }
        if (!compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RewardPill(localized(TextKey.ReferralYouGet), summary.inviterReward, Modifier.weight(1f))
                RewardPill(localized(TextKey.ReferralFriendGets), summary.newPlayerReward, Modifier.weight(1f))
            }
        }
        OwnCodeBox(summary.code, large = !compact)
        ArcadeActionButton(
            label = localized(TextKey.ReferralShareCaps),
            onClick = onShare,
            icon = Icons.Rounded.Share,
            style = ArcadeActionStyle.GOLD,
            modifier = Modifier.fillMaxWidth().testTag("referral_share")
        )
        if (!compact) MonthlyLimit(summary, nowMillis)
    }
}

@Composable
private fun RewardPill(label: String, reward: ReferralReward, modifier: Modifier) {
    Column(
        modifier.background(YellowSoft, RoundedCornerShape(16.dp)).border(2.dp, YellowBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = YellowText)
        RewardAmount(reward, large = true)
    }
}

@Composable
private fun MonthlyLimit(summary: ReferralSummary, nowMillis: Long) {
    val limit = summary.monthlyLimit
    if (limit <= 0) return
    val used = summary.rewardedThisMonth.coerceIn(0, limit)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(localized(TextKey.ReferralMonthTitle), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Ink, modifier = Modifier.weight(1f))
            Text(localized(TextKey.ReferralMonthCount, "count" to used, "limit" to limit), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
        }
        // A1 ".bar.thin": navy outline, yellow fill.
        Box(
            Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)).background(A1Palette.SurfaceAlt2)
                .border(2.dp, A1Palette.Line, RoundedCornerShape(6.dp)).clearAndSetSemantics { }
        ) {
            Box(Modifier.fillMaxWidth(used.toFloat() / limit).height(10.dp)
                .background(Brush.verticalGradient(listOf(A1Palette.Yellow1, A1Palette.Yellow2))))
        }
        Text(
            if (used >= limit) localized(TextKey.ReferralMonthFull, "limit" to limit)
            else localized(TextKey.ReferralMonthHint, "limit" to limit, "date" to nextMonthStart(nowMillis)),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted
        )
    }
}

/** "01/01": the first day of next month in Vietnam time, when the monthly count starts again. */
internal fun nextMonthStart(nowMillis: Long): String {
    val today = LocalDate.fromEpochDays(((nowMillis + VN_OFFSET) / DAY).toInt())
    val first = LocalDate(today.year, today.month, 1).plus(DatePeriod(months = 1))
    return "01/" + (first.month.ordinal + 1).toString().padStart(2, '0')
}

private const val DAY = 24L * 60 * 60 * 1_000
private const val VN_OFFSET = 7L * 60 * 60 * 1_000

/** "Friends you invited": newest first, with each one's progress. */
@Composable
internal fun ReferralInviteesCard(summary: ReferralSummary) {
    Column(Modifier.fillMaxWidth().a1Card().padding(vertical = 6.dp).testTag("referral_invitees")) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(localized(TextKey.ReferralInviteesTitle), style = MaterialTheme.typography.titleMedium, color = A1Palette.Ink,
                modifier = Modifier.weight(1f))
            Text(summary.invitees.size.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted)
        }
        summary.invitees.forEachIndexed { index, invitee ->
            if (index > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 3.dp).height(2.dp).background(A1Palette.SurfaceAlt2))
            InviteeRow(invitee, summary)
        }
    }
}

@Composable
private fun InviteeRow(invitee: ReferralInvitee, summary: ReferralSummary) {
    val total = summary.requiredMatches
    val completed = invitee.completedAtEpochMillis
    val (subtitle, tag) = when (invitee.status) {
        ReferralInviteStatus.REWARDED -> localized(TextKey.ReferralInviteeDone, "date" to (completed?.let(::vnDayMonth) ?: "")) to null
        ReferralInviteStatus.COMPLETED_WITHOUT_REWARD -> {
            val date = completed?.let(::vnDayMonth).orEmpty()
            localized(TextKey.ReferralInviteeNoReward, "date" to date, "month" to date.substringAfter('/').trimStart('0'),
                "limit" to summary.monthlyLimit) to localized(TextKey.ReferralNoRewardTag)
        }
        else -> (if (invitee.matches == 0) localized(TextKey.ReferralInviteeJustJoined, "total" to total)
            else localized(TextKey.ReferralInviteePlaying, "count" to invitee.matches.coerceAtMost(total), "total" to total)) to
            "${invitee.matches.coerceAtMost(total)}/$total"
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}
            .testTag("referral_invitee:${invitee.userId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlayerAvatar(invitee.displayName, avatarId = invitee.avatarId, userId = invitee.userId, frameId = invitee.frameId, size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(invitee.displayName, style = MaterialTheme.typography.titleSmall, color = A1Palette.Ink, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        }
        when (invitee.status) {
            ReferralInviteStatus.REWARDED -> Row(
                Modifier.background(A1TagTone.GREEN.background, RoundedCornerShape(11.dp))
                    .border(2.dp, A1TagTone.GREEN.border, RoundedCornerShape(11.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("+", style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), color = A1TagTone.GREEN.content)
                RewardAmount(summary.inviterReward, color = A1TagTone.GREEN.content)
            }
            ReferralInviteStatus.COMPLETED_WITHOUT_REWARD -> Text(
                tag.orEmpty(),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                color = A1Palette.Muted,
                modifier = Modifier.background(Color(0xFFEEF3FA), RoundedCornerShape(11.dp))
                    .border(2.dp, Color(0xFFC3D3E6), RoundedCornerShape(11.dp)).padding(horizontal = 10.dp, vertical = 2.dp)
            )
            else -> A1Tag(tag.orEmpty(), A1TagTone.BLUE)
        }
    }
}

/** The new player's "Were you invited?" card with the code field (first 7 days). */
@Composable
internal fun ReferralClaimCard(binding: ReferralBinding) {
    val state = binding.state
    val summary = state.summary ?: return
    Column(
        Modifier.fillMaxWidth().a1Card(border = A1Palette.Blue2).padding(16.dp).testTag("referral_claim_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TileIcon(Icons.Rounded.ConfirmationNumber, A1Palette.Blue2)
            CardTitle(localized(TextKey.ReferralClaimTitle), localized(TextKey.ReferralClaimSubtitle,
                "reward" to referralRewardText(summary.newPlayerReward), "count" to summary.requiredMatches))
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.draftCode,
                onValueChange = binding.onDraftChange,
                placeholder = localized(TextKey.ReferralClaimPlaceholder),
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = A1Palette.Muted) },
                singleLine = true,
                isError = state.claimError != null,
                accessibilityLabel = localized(TextKey.ReferralClaimPlaceholder),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { binding.onClaim() }),
                modifier = Modifier.weight(1f).height(56.dp).testTag("referral_code_field")
            )
            // Face as tall as the 56dp field; the 5dp base sits below it.
            ArcadeActionButton(
                label = localized(TextKey.ReferralClaimAction),
                onClick = binding.onClaim,
                enabled = state.draftCode.isNotBlank() && !state.isClaiming,
                style = ArcadeActionStyle.PRIMARY,
                modifier = Modifier.width(104.dp).height(61.dp).testTag("referral_claim")
            )
        }
        state.claimError?.let { code ->
            Text(referralErrorText(code), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                color = A1Palette.RedText, modifier = Modifier.testTag("referral_claim_error"))
        }
        state.claimDaysLeft(binding.nowMillis)?.let { days ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = A1Palette.Muted, modifier = Modifier.size(16.dp))
                Text(localized(TextKey.ReferralClaimDaysLeft, "count" to days), style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold, color = A1Palette.Muted)
            }
        }
    }
}

@Composable
internal fun referralErrorText(code: String): String = localized(
    when (code) {
        "INVALID_REFERRAL_CODE" -> TextKey.ReferralErrorInvalid
        "REFERRAL_SELF" -> TextKey.ReferralErrorSelf
        "REFERRAL_ALREADY_SET" -> TextKey.ReferralErrorAlready
        "REFERRAL_WINDOW_EXPIRED" -> TextKey.ReferralErrorExpired
        "REFERRAL_BLOCKED" -> TextKey.ReferralErrorBlocked
        "REFERRAL_DISABLED" -> TextKey.ReferralErrorDisabled
        "REFERRAL_RATE_LIMITED" -> TextKey.ReferralErrorRateLimited
        else -> TextKey.ReferralErrorNetwork
    }
)

/** The invited player's own card: 3 match steps, then "received" for a week. */
@Composable
internal fun ReferralProgressCard(summary: ReferralSummary, onPlayNow: () -> Unit) {
    val own = summary.invitedBy ?: return
    val total = summary.requiredMatches
    val name = own.inviterName.ifBlank { null }
    if (own.rewarded) {
        Row(
            Modifier.fillMaxWidth().a1Card().padding(16.dp).semantics(mergeDescendants = true) {}.testTag("referral_rewarded"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TileIcon(Icons.Rounded.CheckCircle, A1Palette.Green2)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(localized(TextKey.ReferralRewardedTitle, "reward" to "").trim(), style = MaterialTheme.typography.titleMedium,
                        color = A1Palette.Ink)
                    RewardAmount(summary.newPlayerReward, color = A1Palette.Ink)
                }
                Text(localized(TextKey.ReferralRewardedSubtitle, "name" to (name ?: "FastToWin")),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
        }
        return
    }
    val played = own.matches.coerceIn(0, total)
    Column(
        Modifier.fillMaxWidth().a1Card(border = A1Palette.Green2).padding(16.dp).testTag("referral_progress"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TileIcon(Icons.Rounded.SportsEsports, A1Palette.Green2)
            CardTitle(
                if (name != null) localized(TextKey.ReferralProgressTitle, "name" to name) else localized(TextKey.ReferralProgressTitleNoName),
                localized(TextKey.ReferralProgressSubtitle, "count" to total, "reward" to referralRewardText(summary.newPlayerReward))
            )
        }
        val stepsDescription = localized(TextKey.ReferralProgressA11y, "count" to played, "total" to total)
        Row(
            Modifier.fillMaxWidth().semantics { contentDescription = stepsDescription },
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(total) { index ->
                val on = index < played
                Box(
                    Modifier.weight(1f).height(38.dp)
                        .background(
                            if (on) Brush.verticalGradient(listOf(A1Palette.Green1, A1Palette.Green2))
                            else Brush.verticalGradient(listOf(A1Palette.SurfaceAlt2, A1Palette.SurfaceAlt2)),
                            RoundedCornerShape(12.dp)
                        )
                        .border(3.dp, A1Palette.Line, RoundedCornerShape(12.dp))
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center
                ) {
                    Text((index + 1).toString(), style = MaterialTheme.typography.titleSmall,
                        color = if (on) Color.White else A1Palette.Muted)
                }
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.ReferralPlayNowCaps),
            onClick = onPlayNow,
            style = ArcadeActionStyle.SUCCESS,
            modifier = Modifier.fillMaxWidth().testTag("referral_play_now")
        )
    }
}

/** "You and {name} are friends!" after a code was accepted. */
@Composable
internal fun ReferralClaimedDialog(
    inviterName: String,
    summary: ReferralSummary,
    ownName: String,
    ownAvatarId: String?,
    ownUserId: String? = null,
    ownFrameId: String = "frame_default",
    inviterAvatarId: String? = null,
    inviterFrameId: String = "frame_default",
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit
) {
    ArcadeDialog(
        title = localized(TextKey.ReferralClaimedTitle, "name" to inviterName),
        onDismissRequest = onDismiss,
        heroContent = {
            Row(horizontalArrangement = Arrangement.spacedBy((-22).dp)) {
                PlayerAvatar(ownName, avatarId = ownAvatarId, userId = ownUserId, frameId = ownFrameId, size = 96.dp)
                PlayerAvatar(inviterName, avatarId = inviterAvatarId, frameId = inviterFrameId, size = 96.dp)
            }
        },
        heroOverlap = 50.dp
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("referral_claimed_dialog")) {
            Text(localized(TextKey.ReferralClaimedBody, "count" to summary.requiredMatches), style = MaterialTheme.typography.bodyMedium,
                color = A1Palette.Ink, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                A1Tag(localized(TextKey.ReferralClaimedRewardTag, "reward" to referralRewardText(summary.newPlayerReward)), A1TagTone.YELLOW)
                A1Tag(localized(TextKey.ReferralMatchesTag, "count" to (summary.invitedBy?.matches ?: 0), "total" to summary.requiredMatches),
                    A1TagTone.BLUE)
            }
            ArcadeActionButton(localized(TextKey.ReferralPlayNowCaps), onClick = onPlayNow, style = ArcadeActionStyle.SUCCESS,
                large = true, modifier = Modifier.fillMaxWidth())
            ArcadeActionButton(localized(TextKey.ReferralLater), onClick = onDismiss, style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Red dot on the "Me" tab while a new player has not looked at the invite-code field yet. */
val LocalReferralAccountDot = androidx.compose.runtime.compositionLocalOf { false }

/** Small red dot used on the "Me" tab and the Friends menu row while an invite code is waiting. */
@Composable
internal fun ReferralDot(modifier: Modifier = Modifier) {
    Box(modifier.size(14.dp).background(A1Palette.Red2, CircleShape).border(2.dp, Color.White, CircleShape).clearAndSetSemantics { })
}
