package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.resolveSavedLanguage
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.localization.platformLanguageTags
import com.hienthai.fastowin.protocol.DEFAULT_MASCOT_AVATAR_ID
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1StandHills
import com.hienthai.fastowin.ui.layout.ResponsiveScreen

/** ADR 0005: practice modes a signed-out player may try (the first four, as on the welcome board). */
internal val GUEST_PRACTICE_MODES = listOf(GameMode.ORDER, GameMode.RANDOM_TARGET, GameMode.TIME_BONUS, GameMode.SPEED_UP)

/**
 * ADR 0005 · ô 1: first screen for a signed-out player. CHƠI NGAY goes to the tutorial or the guest lobby without
 * creating anything on the server; the secondary button opens the existing login screen.
 */
@Composable
fun PlayFirstWelcomeScreen(
    onPlayNow: () -> Unit,
    onLogin: () -> Unit,
    languageCode: String,
    onLanguageSelected: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    if (showLanguageSheet && onLanguageSelected != null) {
        LanguageDialog(
            selectedCode = languageCode,
            systemLanguage = resolveSavedLanguage("system", platformLanguageTags()),
            onSelected = { code -> onLanguageSelected(code); showLanguageSheet = false },
            onDismiss = { showLanguageSheet = false }
        )
    }
    A1SkyBackdrop(modifier.fillMaxSize(), showHills = false) {
        Box(Modifier.fillMaxSize().a1StandHills())
        ResponsiveScreen(maxContentWidth = 480.dp) { contentModifier ->
            Column(
                modifier = contentModifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp).heightIn(min = 38.dp), horizontalArrangement = Arrangement.End) {
                    if (onLanguageSelected != null) LanguageChip(onClick = { showLanguageSheet = true })
                }
                AuthBrand(Modifier.padding(top = 14.dp))
                Spacer(Modifier.height(36.dp))
                ArcadeActionButton(
                    label = localized(TextKey.PlayNow),
                    onClick = onPlayNow,
                    icon = Icons.Rounded.PlayArrow,
                    style = ArcadeActionStyle.GOLD,
                    hero = true,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).testTag("welcome_play_now")
                )
                Spacer(Modifier.height(14.dp))
                ArcadeActionButton(
                    label = localized(TextKey.PfHaveAccount),
                    onClick = onLogin,
                    style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth().testTag("welcome_open_login")
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = Color(0xFF174A7C), modifier = Modifier.padding(top = 1.dp).size(17.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        localized(TextKey.PfNoAccountNote),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF174A7C),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * ADR 0005 · ô 2: lobby while signed out. Only practice (kept on the device) and the tutorial; online play,
 * the sign-up button and every account feature open [onNeedAccount].
 */
@Composable
fun GuestLobbyScreen(
    bestMillis: Map<String, Long>,
    onPractice: (GameMode) -> Unit,
    onNeedAccount: () -> Unit,
    onTutorial: () -> Unit,
    modifier: Modifier = Modifier
) {
    A1SkyBackdrop(modifier.fillMaxSize()) {
        ResponsiveScreen(maxContentWidth = 560.dp) { contentModifier ->
            Column(
                modifier = contentModifier.verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlayerAvatar(displayName = localized(TextKey.PfMascotAvatar), avatarId = DEFAULT_MASCOT_AVATAR_ID, size = 56.dp)
                    Column(Modifier.weight(1f)) {
                        com.hienthai.fastowin.ui.components.A1OutlinedText(
                            text = localized(TextKey.PfHello),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                            outlineWidth = 3.dp,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(localized(TextKey.PfTryingOut), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold, color = Color(0xFF174A7C))
                    }
                    ArcadeActionButton(
                        label = localized(TextKey.PfSignUp),
                        onClick = onNeedAccount,
                        style = ArcadeActionStyle.GOLD,
                        compact = true,
                        // The button fills its width; a fixed width keeps the greeting readable at 360dp.
                        modifier = Modifier.width(118.dp).testTag("guest_sign_up")
                    )
                }
                GuestRecordCard(bestMillis)
                com.hienthai.fastowin.ui.components.A1OutlinedText(
                    text = localized(TextKey.PfPracticeTitle),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    outlineWidth = 3.dp,
                    modifier = Modifier.semantics { heading() }
                )
                EqualHeightGrid(spacing = 12.dp) {
                    GUEST_PRACTICE_MODES.forEach { mode ->
                        ModeCard(
                            mode = mode, selected = false, unlocked = true, wide = false,
                            onClick = { onPractice(mode) },
                            modifier = Modifier.testTag("guest_practice:${mode.name}")
                        )
                    }
                }
                GuestOnlineLockedCard(onNeedAccount)
                ArcadeActionButton(
                    label = localized(TextKey.PfHowToPlay),
                    onClick = onTutorial,
                    style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth().testTag("guest_tutorial")
                )
            }
        }
    }
}

@Composable
private fun GuestRecordCard(bestMillis: Map<String, Long>) {
    val best = GUEST_PRACTICE_MODES.firstNotNullOfOrNull { mode -> bestMillis[mode.name]?.let { mode to it } }
    Row(
        Modifier.fillMaxWidth().a1Card(radius = 20.dp).padding(horizontal = 16.dp, vertical = 14.dp).testTag("guest_record"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFFE0A100), modifier = Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            if (best != null) {
                Text(localized(TextKey.PfRecordLabel, "mode" to localized(best.first.titleKey)),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = A1Palette.Muted)
                Text(formatPracticeTime(best.second), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                    fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            } else {
                Text(localized(TextKey.PfRecordNone), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Bold, color = A1Palette.Ink)
            }
        }
        if (best != null) {
            val shape = RoundedCornerShape(12.dp)
            Text(
                localized(TextKey.PfSavedOnDevice),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF6A3300),
                modifier = Modifier.background(Color(0xFFFFF3C4), shape).border(2.dp, Color(0xFFE0A100), shape)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun GuestOnlineLockedCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Color(0xFFEEF3FA), shape)
            .border(3.dp, Color(0xFF8AA6C8), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
            .testTag("guest_online_locked"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Color(0xFF4F6F96), modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f)) {
            Text(localized(TextKey.PfOnlineLockedTitle), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                fontWeight = FontWeight.ExtraBold, color = Color(0xFF2B4B72))
            Text(localized(TextKey.PfOnlineLockedBody), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold, color = Color(0xFF4F6F96))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF4F6F96), modifier = Modifier.size(26.dp))
    }
}

/** Why a player is being asked to sign up: after a practice game (ô 3) or at an account-only feature (ô 4). */
enum class SignupPromptReason { AFTER_PRACTICE, ONLINE_PLAY }

/** ADR 0005 · ô 3 và 4: sign-up sheet with the benefits, CREATE ACCOUNT, log in and "Later". */
@Composable
fun SignupPromptSheet(
    reason: SignupPromptReason,
    onCreateAccount: () -> Unit,
    onLogin: () -> Unit,
    onDismiss: () -> Unit
) {
    val afterPractice = reason == SignupPromptReason.AFTER_PRACTICE
    com.hienthai.fastowin.ui.components.A1BottomSheet(
        title = localized(if (afterPractice) TextKey.PfInviteTitle else TextKey.PfNeedAccountOnlineTitle),
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(if (afterPractice) "signup_invite_sheet" else "signup_required_sheet")
    ) {
        Text(
            localized(if (afterPractice) TextKey.PfInviteBody else TextKey.PfNeedAccountOnlineBody),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            fontWeight = FontWeight.SemiBold,
            color = A1Palette.Muted
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SignupBenefit(Icons.Rounded.SportsEsports, Color(0xFFDCEBFF), Color(0xFF2A7DE0), TextKey.PfBenefitOnline, TextKey.PfBenefitOnlineSub)
            SignupBenefit(Icons.Rounded.Redeem, Color(0xFFFFF3C4), Color(0xFFA35200), TextKey.PfBenefitGifts, TextKey.PfBenefitGiftsSub)
            if (afterPractice) {
                SignupBenefit(Icons.Rounded.Shield, Color(0xFFEFE6FF), Color(0xFF7A4DFF), TextKey.PfBenefitClan, TextKey.PfBenefitClanSub)
                SignupBenefit(Icons.Rounded.CloudDone, Color(0xFFDFF6E2), Color(0xFF1F7A2E), TextKey.PfBenefitSync, TextKey.PfBenefitSyncSub)
            }
        }
        ArcadeActionButton(
            label = localized(if (afterPractice) TextKey.PfCreateAccount else TextKey.PfSignUpFree),
            onClick = onCreateAccount,
            icon = Icons.Rounded.PersonAdd,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("signup_create_account")
        )
        ArcadeActionButton(
            label = localized(TextKey.PfHaveAccount),
            onClick = onLogin,
            style = ArcadeActionStyle.OUTLINE,
            modifier = Modifier.fillMaxWidth().testTag("signup_open_login")
        )
        Text(
            localized(TextKey.PfLater),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF1F5FB0),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onDismiss).padding(vertical = 12.dp).testTag("signup_later")
        )
    }
}

@Composable
private fun SignupBenefit(icon: ImageVector, background: Color, tint: Color, title: TextKey, subtitle: TextKey) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val shape = RoundedCornerShape(12.dp)
        Box(Modifier.size(38.dp).background(background, shape).border(2.dp, A1Palette.Line, shape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(localized(title), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 19.sp),
                fontWeight = FontWeight.Bold, color = A1Palette.Ink)
            Text(localized(subtitle), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        }
    }
}

/** ADR 0005: show the after-practice invite after the 1st and the 3rd finished game, at most twice per Vietnam day. */
fun shouldShowSignupInvite(gamesFinished: Int, invitesToday: Int): Boolean =
    (gamesFinished == 1 || gamesFinished == 3) && invitesToday < 2
