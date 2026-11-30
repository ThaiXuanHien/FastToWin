package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.a1ShadowOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.platformLanguageTags
import com.hienthai.fastowin.localization.resolveSavedLanguage
import com.hienthai.fastowin.platform.PublicEndpoints
import com.hienthai.fastowin.protocol.DEFAULT_FEMALE_AVATAR_ID
import com.hienthai.fastowin.protocol.DEFAULT_MALE_AVATAR_ID
import com.hienthai.fastowin.protocol.PlayerGender
import com.hienthai.fastowin.state.AuthStage
import com.hienthai.fastowin.state.AuthState
import com.hienthai.fastowin.state.MAX_ACCOUNT_PASSWORD_LENGTH
import com.hienthai.fastowin.state.MIN_ACCOUNT_PASSWORD_LENGTH
import com.hienthai.fastowin.state.accountPasswordConfirmationError
import com.hienthai.fastowin.state.accountPasswordError
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeSegmentedControl
import com.hienthai.fastowin.ui.components.AvatarImageProvider
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.TiaMascot
import com.hienthai.fastowin.ui.components.TiaMood
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1StandHills
import com.hienthai.fastowin.ui.components.a1TrimTextBox
import com.hienthai.fastowin.ui.components.a1RoundHill
import com.hienthai.fastowin.ui.components.drawLightRays
import com.hienthai.fastowin.ui.components.usesNativeWebTextInput
import com.hienthai.fastowin.ui.layout.ResponsiveScreen
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay

/** Thời gian chờ trước khi cho gửi lại mã xác minh email (giây). */
private const val RESEND_COOLDOWN_SECONDS = 60

@Composable
fun AuthScreen(
    state: AuthState,
    onOpenLogin: () -> Unit,
    onOpenRegister: () -> Unit,
    onOpenPasswordReset: () -> Unit,
    onPlayAsGuest: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, PlayerGender) -> Unit,
    onUpgradeGuest: (String, String) -> Unit,
    onRequestPasswordReset: (String) -> Unit,
    onConfirmPasswordReset: (String, String, String) -> Unit,
    onRequestEmailVerification: () -> Unit,
    onConfirmEmailVerification: (String) -> Unit,
    onBack: () -> Unit,
    onCancelUpgrade: () -> Unit,
    onCancelEmailVerification: () -> Unit,
    serverUrl: String = "",
    /** Mã ngôn ngữ đang lưu ("system", "vi"…); cùng [onLanguageSelected] để hiện chip ngôn ngữ ở màn Đăng nhập. */
    languageCode: String = "system",
    onLanguageSelected: ((String) -> Unit)? = null
) {
    // Màn chào mừng và màn đăng nhập là một (như thiết kế), nên nút Back hệ thống ở đó thoát ứng dụng.
    SystemBackHandler(
        enabled = state.stage != AuthStage.WELCOME && state.stage != AuthStage.LOGIN && state.stage != AuthStage.PLAYING
    ) {
        if (!state.isLoading) {
            when (state.stage) {
                AuthStage.UPGRADE_GUEST -> onCancelUpgrade()
                AuthStage.VERIFY_EMAIL -> onCancelEmailVerification()
                else -> onBack()
            }
        }
    }
    when (state.stage) {
        AuthStage.WELCOME, AuthStage.LOGIN -> LoginContent(
            state, onLogin, onOpenPasswordReset, onOpenRegister, onPlayAsGuest, languageCode, onLanguageSelected
        )
        AuthStage.REGISTER -> AvatarImageProvider(serverUrl, revision = 0L) {
            RegisterContent(state, onRegister, onBack)
        }
        AuthStage.RESET_PASSWORD -> PasswordResetContent(
            state,
            onRequestPasswordReset,
            onConfirmPasswordReset,
            onOpenPasswordReset,
            onBack
        )
        AuthStage.VERIFY_EMAIL -> EmailVerificationContent(
            state = state,
            onRequest = onRequestEmailVerification,
            onConfirm = onConfirmEmailVerification,
            onCancel = onCancelEmailVerification
        )
        AuthStage.UPGRADE_GUEST -> UpgradeGuestContent(state, onUpgradeGuest, onCancelUpgrade)
        AuthStage.PLAYING -> Unit
    }
}

// ---------------------------------------------------------------------------------------------
// Đăng nhập (gộp màn chào mừng): linh vật + ô số, chữ FAST TO WIN, thẻ đăng nhập, Tạo tài khoản, chơi khách.
// ---------------------------------------------------------------------------------------------

@Composable
private fun LoginContent(
    state: AuthState,
    onLogin: (String, String) -> Unit,
    onOpenPasswordReset: () -> Unit,
    onOpenRegister: () -> Unit,
    onPlayAsGuest: () -> Unit,
    languageCode: String,
    onLanguageSelected: ((String) -> Unit)?
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    if (showLanguageSheet && onLanguageSelected != null) {
        LanguageDialog(
            selectedCode = languageCode,
            systemLanguage = resolveSavedLanguage("system", platformLanguageTags()),
            onSelected = { code ->
                onLanguageSelected(code)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false }
        )
    }
    val canSubmit = email.isNotBlank() && password.isNotBlank() && !state.isLoading
    A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
        Box(Modifier.fillMaxSize().a1StandHills())
        ResponsiveScreen(maxContentWidth = 480.dp, avoidKeyboard = true) { contentModifier ->
            Column(
                modifier = contentModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp).heightIn(min = 38.dp), horizontalArrangement = Arrangement.End) {
                    if (onLanguageSelected != null) {
                        LanguageChip(onClick = { showLanguageSheet = true })
                    }
                }
                AuthBrand(Modifier.padding(top = 14.dp))
                Spacer(Modifier.height(32.dp))
                AuthCard(contentSpacing = 16.dp, padding = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            localized(TextKey.AuthLoginTitle),
                            style = MaterialTheme.typography.headlineSmall,
                            color = A1Palette.Ink
                        )
                        Text(
                            localized(TextKey.AuthLoginDescription),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = A1Palette.Muted
                        )
                    }
                    EmailField(email) { email = it }
                    PasswordField(
                        password,
                        localized(TextKey.Password),
                        onDone = { if (canSubmit) onLogin(email, password) }
                    ) { password = it }
                    AuthLink(
                        text = localized(TextKey.ForgotPassword),
                        onClick = onOpenPasswordReset,
                        enabled = !state.isLoading,
                        modifier = Modifier.align(Alignment.End)
                    )
                    AuthFeedback(state)
                    ArcadeActionButton(
                        label = localized(if (state.isLoading) TextKey.LoggingIn else TextKey.Login),
                        onClick = { onLogin(email, password) },
                        enabled = canSubmit,
                        modifier = Modifier.fillMaxWidth().testTag("auth_login_submit"),
                        style = ArcadeActionStyle.GOLD,
                        large = true,
                        content = authLoadingContent(state.isLoading)
                    )
                }
                Spacer(Modifier.height(24.dp))
                ArcadeActionButton(
                    label = localized(TextKey.CreateAccount),
                    onClick = onOpenRegister,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth().testTag("auth_open_register"),
                    style = ArcadeActionStyle.OUTLINE
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(enabled = !state.isLoading, role = Role.Button, onClick = onPlayAsGuest)
                        .padding(horizontal = 12.dp)
                        .testTag("auth_play_guest"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        localized(TextKey.PlayAsGuest),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(A1Palette.GreenDeep, a1ShadowOffset(2.dp), 0f)
                        ),
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Chip ngôn ngữ (".chip") ở góc trên bên phải: biểu tượng quả địa cầu + tên ngôn ngữ đang dùng. */
@Composable
private fun LanguageChip(onClick: () -> Unit) {
    val shape = RoundedCornerShape(19.dp)
    val languageName = LocalLocalization.current.language.nativeName
    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .background(Color.White, shape)
            .border(2.dp, A1Palette.Line, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = languageName }
            .testTag("auth_language")
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.Language, contentDescription = null, tint = A1Palette.Ink, modifier = Modifier.size(20.dp))
        Text(
            text = languageName,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MaterialTheme.typography.titleMedium.fontFamily),
            fontWeight = FontWeight.ExtraBold,
            color = A1Palette.Ink
        )
    }
}

/** Linh vật Tia giữa hai ô số nghiêng, tia nắng phía sau, chữ FAST TO WIN viền navy và khẩu hiệu. */
@Composable
private fun AuthBrand(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawLightRays(Offset(size.width / 2f, 66.dp.toPx()), 320.dp.toPx()) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clearAndSetSemantics { }
        ) {
            BrandNumberTile("1", Color(0xFFFF5A8A), -8f)
            TiaMascot(TiaMood.CHEER, size = 120.dp)
            BrandNumberTile("2", A1Palette.Blue2, 7f)
        }
        A1OutlinedText(
            text = "FAST TO WIN",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 46.sp,
                lineHeight = 46.sp,
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    androidx.compose.ui.text.style.LineHeightStyle.Trim.Both
                ),
                shadow = Shadow(A1Palette.Line, a1ShadowOffset(3.dp), 0f)
            ),
            outlineWidth = 5.dp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp).a1TrimTextBox(top = 14.dp, bottom = 12.dp)
        )
        Text(
            localized(TextKey.AuthTagline),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(A1Palette.Line, a1ShadowOffset(2.dp), 0f)
            ),
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** Ô số trang trí (".tile"): 46dp, nền màu, viền + đế navy, chữ trắng, nghiêng nhẹ. */
@Composable
private fun BrandNumberTile(number: String, color: Color, degrees: Float) {
    Box(
        Modifier
            .rotate(degrees)
            .size(width = 46.dp, height = 51.dp)
            .a1Card(radius = 15.dp, depth = 5.dp, background = color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
            color = Color.White
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Tạo tài khoản
// ---------------------------------------------------------------------------------------------

@Composable
private fun RegisterContent(
    state: AuthState,
    onRegister: (String, String, String, PlayerGender) -> Unit,
    onBack: () -> Unit
) {
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf(PlayerGender.MALE) }
    val passwordError = accountPasswordError(password)
    val confirmationError = accountPasswordConfirmationError(password, confirmPassword)
    val canSubmit = displayName.isNotBlank() && email.isNotBlank() && passwordError == null &&
        confirmationError == null && confirmPassword.isNotEmpty() && !state.isLoading
    AuthSubPage(title = localized(TextKey.CreateAccountTitle), state = state, onBack = onBack, cardTopGap = 14.dp, cardPadding = 20.dp, cardSpacing = 16.dp, showHill = true) {
        Column {
            com.hienthai.fastowin.ui.components.A1FieldLabel(localized(TextKey.GenderAvatarLabel))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(PlayerGender.MALE, PlayerGender.FEMALE).forEach { option ->
                    val selected = gender == option
                    Box(
                        Modifier
                            .alpha(if (selected) 1f else 0.55f)
                            .drawBehind {
                                if (selected) {
                                    val gap = 2.dp.toPx() + 2.dp.toPx()
                                    val r = 17.dp.toPx() + gap
                                    drawRoundRect(
                                        A1Palette.Yellow2,
                                        topLeft = Offset(-gap, -gap),
                                        size = Size(size.width + gap * 2, size.height + gap * 2),
                                        cornerRadius = CornerRadius(r, r),
                                        style = Stroke(4.dp.toPx())
                                    )
                                }
                            }
                            .clearAndSetSemantics { }
                            .clickable(enabled = !state.isLoading) { gender = option }
                    ) {
                        PlayerAvatar(
                            displayName = displayName.ifBlank { localized(TextKey.Player) },
                            avatarId = if (option == PlayerGender.MALE) DEFAULT_MALE_AVATAR_ID else DEFAULT_FEMALE_AVATAR_ID,
                            size = 56.dp
                        )
                    }
                }
                ArcadeSegmentedControl(
                    labels = listOf(localized(TextKey.Male), localized(TextKey.Female)),
                    selectedIndex = if (gender == PlayerGender.MALE) 0 else 1,
                    onSelected = { gender = if (it == 0) PlayerGender.MALE else PlayerGender.FEMALE },
                    modifier = Modifier.weight(1f).testTag("auth_gender"),
                    itemTestTag = { if (it == 0) "auth_gender_male" else "auth_gender_female" }
                )
            }
        }
        Column {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = localized(TextKey.DisplayName),
                leadingIcon = { Icon(Icons.Outlined.Badge, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("auth_display_name")
            )
            FieldHelp(localized(TextKey.DisplayNameHelp))
        }
        EmailField(email) { email = it }
        Column {
            PasswordField(
                password,
                localized(TextKey.PasswordWithMinimum, "minimum" to MIN_ACCOUNT_PASSWORD_LENGTH),
                isError = password.isNotEmpty() && passwordError != null,
                imeAction = ImeAction.Next
            ) { password = it }
            if (password.isNotEmpty() && passwordError != null) FieldError(localized(passwordError))
        }
        Column {
            PasswordField(
                confirmPassword,
                localized(TextKey.ConfirmPassword),
                testTag = "auth_password_confirm",
                isError = confirmationError != null,
                onDone = { if (canSubmit) onRegister(email, password, displayName, gender) }
            ) { confirmPassword = it }
            confirmationError?.let { FieldError(localized(it)) }
        }
        AuthFeedback(state)
        ArcadeActionButton(
            label = localized(if (state.isLoading) TextKey.Creating else TextKey.CreateAccount),
            onClick = { onRegister(email, password, displayName, gender) },
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("auth_register_submit"),
            style = ArcadeActionStyle.GOLD,
            large = true,
            content = authLoadingContent(state.isLoading)
        )
        TermsNotice()
    }
}

/** "Tiếp tục nghĩa là bạn đồng ý Điều khoản và Chính sách quyền riêng tư." với hai liên kết xanh. */
@Composable
private fun TermsNotice() {
    val language = LocalLocalization.current.language
    val terms = localized(TextKey.AuthTermsLink)
    val privacy = localized(TextKey.AuthPrivacyLink)
    val template = localized(TextKey.AuthTermsNotice, "terms" to "\u0000T\u0000", "privacy" to "\u0000P\u0000")
    val linkStyle = TextLinkStyles(SpanStyle(color = A1Palette.Blue2, fontWeight = FontWeight.Bold))
    val text = buildAnnotatedString {
        template.split('\u0000').forEach { part ->
            when (part) {
                "T" -> withLink(LinkAnnotation.Url(PublicEndpoints.legalUrl("terms", language), linkStyle)) { append(terms) }
                "P" -> withLink(LinkAnnotation.Url(PublicEndpoints.legalUrl("privacy", language), linkStyle)) { append(privacy) }
                else -> append(part)
            }
        }
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        color = A1Palette.Muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("auth_terms_notice")
    )
}

// ---------------------------------------------------------------------------------------------
// Lưu tài khoản khách
// ---------------------------------------------------------------------------------------------

@Composable
private fun UpgradeGuestContent(
    state: AuthState,
    onUpgradeGuest: (String, String) -> Unit,
    onBack: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val passwordError = accountPasswordError(password)
    val confirmationError = accountPasswordConfirmationError(password, confirmPassword)
    val canSubmit = email.isNotBlank() && passwordError == null && confirmationError == null &&
        confirmPassword.isNotEmpty() && !state.isLoading
    AuthSubPage(title = localized(TextKey.SaveGuestAccountTitle), state = state, onBack = onBack) {
        Text(localized(TextKey.SaveGuestAccountDescription), style = MaterialTheme.typography.bodyMedium, color = A1Palette.Ink)
        EmailField(email) { email = it }
        Column {
            PasswordField(
                password,
                localized(TextKey.PasswordWithMinimum, "minimum" to MIN_ACCOUNT_PASSWORD_LENGTH),
                isError = password.isNotEmpty() && passwordError != null,
                imeAction = ImeAction.Next
            ) { password = it }
            if (password.isNotEmpty() && passwordError != null) FieldError(localized(passwordError))
        }
        Column {
            PasswordField(
                confirmPassword,
                localized(TextKey.ConfirmPassword),
                testTag = "auth_password_confirm",
                isError = confirmationError != null,
                onDone = { if (canSubmit) onUpgradeGuest(email, password) }
            ) { confirmPassword = it }
            confirmationError?.let { FieldError(localized(it)) }
        }
        AuthFeedback(state)
        ArcadeActionButton(
            label = localized(if (state.isLoading) TextKey.Saving else TextKey.SaveAndCreateAccount),
            onClick = { onUpgradeGuest(email, password) },
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth().testTag("auth_upgrade_submit"),
            style = ArcadeActionStyle.GOLD,
            large = true,
            content = authLoadingContent(state.isLoading)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Khôi phục mật khẩu: bước 1 nhập email, bước 2 "Đặt mật khẩu mới".
// ---------------------------------------------------------------------------------------------

@Composable
private fun PasswordResetContent(
    state: AuthState,
    onRequest: (String) -> Unit,
    onConfirm: (String, String, String) -> Unit,
    onUseDifferentEmail: () -> Unit,
    onBack: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var resetToken by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val requestedEmail = state.passwordResetEmail
    val passwordError = accountPasswordError(newPassword)
    val confirmationError = accountPasswordConfirmationError(newPassword, confirmPassword)
    LaunchedEffect(state.devResetToken) {
        state.devResetToken?.let { resetToken = it }
    }
    if (requestedEmail == null) {
        AuthSubPage(title = localized(TextKey.ResetPasswordTitle), state = state, onBack = onBack) {
            Text(localized(TextKey.ResetPasswordDescription), style = MaterialTheme.typography.bodyMedium, color = A1Palette.Ink)
            EmailField(email, enabled = !state.isLoading, imeAction = ImeAction.Done) { email = it }
            AuthFeedback(state)
            ArcadeActionButton(
                label = localized(if (state.isLoading) TextKey.Sending else TextKey.SendResetCode),
                onClick = { onRequest(email) },
                enabled = email.isNotBlank() && !state.isLoading,
                modifier = Modifier.fillMaxWidth().testTag("auth_reset_request"),
                style = ArcadeActionStyle.GOLD,
                large = true,
                content = authLoadingContent(state.isLoading)
            )
        }
    } else {
        val canSubmit = resetToken.isNotBlank() && passwordError == null &&
            confirmationError == null && confirmPassword.isNotEmpty() && !state.isLoading
        AuthSubPage(title = localized(TextKey.NewPasswordTitle), state = state, onBack = onBack) {
            state.devResetToken?.let { token -> DevCode("${localized(TextKey.DevResetCode)}\n$token", "auth_dev_reset_code") }
            OutlinedTextField(
                value = resetToken,
                onValueChange = { resetToken = it.trim() },
                label = localized(TextKey.ResetCode),
                leadingIcon = { Icon(Icons.Outlined.Pin, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("auth_reset_token")
            )
            Column {
                PasswordField(
                    newPassword,
                    localized(TextKey.NewPasswordLabel),
                    isError = newPassword.isNotEmpty() && passwordError != null,
                    imeAction = ImeAction.Next
                ) { newPassword = it }
                if (newPassword.isNotEmpty() && passwordError != null) {
                    FieldError(localized(passwordError))
                } else {
                    FieldHelp(localized(TextKey.PasswordMinimumHelp, "minimum" to MIN_ACCOUNT_PASSWORD_LENGTH))
                }
            }
            Column {
                PasswordField(
                    confirmPassword,
                    localized(TextKey.ConfirmNewPassword),
                    testTag = "auth_password_confirm",
                    isError = confirmationError != null,
                    onDone = { if (canSubmit) onConfirm(requestedEmail, resetToken, newPassword) }
                ) { confirmPassword = it }
                confirmationError?.let { FieldError(localized(it)) }
            }
            AuthFeedback(state)
            ArcadeActionButton(
                label = localized(if (state.isLoading) TextKey.Updating else TextKey.ResetPasswordAction),
                onClick = { onConfirm(requestedEmail, resetToken, newPassword) },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().testTag("auth_reset_confirm"),
                style = ArcadeActionStyle.GOLD,
                large = true,
                content = authLoadingContent(state.isLoading)
            )
            AuthLink(
                text = localized(TextKey.UseDifferentEmail),
                onClick = onUseDifferentEmail,
                enabled = !state.isLoading,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Xác minh email: ô biểu tượng xanh, mô tả có email đậm, 6 ô số, XÁC MINH, gửi lại mã có đếm ngược.
// ---------------------------------------------------------------------------------------------

@Composable
private fun EmailVerificationContent(
    state: AuthState,
    onRequest: () -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var resendRound by rememberSaveable { mutableIntStateOf(0) }
    var secondsLeft by rememberSaveable { mutableIntStateOf(RESEND_COOLDOWN_SECONDS) }
    LaunchedEffect(state.devEmailVerificationCode) {
        state.devEmailVerificationCode?.let { code = it }
    }
    LaunchedEffect(resendRound) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
    }
    AuthSubPage(title = localized(TextKey.VerifyEmailTitle), state = state, onBack = onCancel, centered = true) {
        Box(
            Modifier
                .size(64.dp)
                .background(A1Palette.Blue2, RoundedCornerShape(20.dp))
                .border(2.dp, A1Palette.Line, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        val email = state.session?.email.orEmpty()
        val description = if (email.isBlank()) {
            buildAnnotatedString { append(localized(TextKey.VerifyEmailDescription)) }
        } else {
            val template = localized(TextKey.VerifyEmailSentTo, "email" to "\u0000")
            buildAnnotatedString {
                val parts = template.split('\u0000')
                parts.forEachIndexed { index, part ->
                    append(part)
                    if (index < parts.lastIndex) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(email) }
                }
            }
        }
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = A1Palette.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("auth_verification_email")
        )
        state.devEmailVerificationCode?.let {
            DevCode("${localized(TextKey.DevVerificationCode)}\n$it", "auth_dev_verification_code")
        }
        VerificationCodeInput(
            code = code,
            onCodeChange = { code = it },
            onDone = { if (code.length == 6 && !state.isLoading) onConfirm(code) },
            enabled = !state.isLoading
        )
        AuthFeedback(state)
        ArcadeActionButton(
            label = localized(if (state.isLoading) TextKey.Verifying else TextKey.Verify),
            onClick = { onConfirm(code) },
            enabled = code.length == 6 && !state.isLoading,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_verification_confirm"),
            style = ArcadeActionStyle.GOLD,
            large = true,
            content = authLoadingContent(state.isLoading)
        )
        val waiting = secondsLeft > 0
        AuthLink(
            text = if (waiting) {
                localized(TextKey.ResendCodeCountdown, "time" to "${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}")
            } else {
                localized(TextKey.ResendCodeLink)
            },
            onClick = {
                onRequest()
                secondsLeft = RESEND_COOLDOWN_SECONDS
                resendRound += 1
            },
            enabled = !waiting && !state.isLoading,
            modifier = Modifier.testTag("auth_email_verification_resend")
        )
    }
}

/**
 * Ô nhập mã 6 số dạng 6 ô (".tile" 42×54): ô đang nhập viền xanh. Trên web dùng ô nhập gốc của trình duyệt
 * (bàn phím ảo trên trình duyệt di động chỉ mở được với thẻ input thật).
 */
@Composable
private fun VerificationCodeInput(code: String, onCodeChange: (String) -> Unit, onDone: () -> Unit, enabled: Boolean) {
    val accept: (String) -> Unit = { value -> onCodeChange(value.filter(Char::isDigit).take(6)) }
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done)
    val label = localized(TextKey.VerificationCode)
    if (usesNativeWebTextInput) {
        OutlinedTextField(
            value = code,
            onValueChange = accept,
            label = label,
            keyboardOptions = keyboard,
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
            enabled = enabled,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_verification_code")
        )
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = TextFieldValue(code, TextRange(code.length)),
        onValueChange = { accept(it.text) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = keyboard,
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
        interactionSource = interaction,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.Transparent),
        modifier = Modifier
            .semantics { contentDescription = label }
            .testTag("auth_email_verification_code"),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { index ->
                        val active = focused && index == code.length.coerceAtMost(5)
                        Box(
                            Modifier
                                .size(width = 42.dp, height = 59.dp)
                                .a1Card(radius = 15.dp, depth = 5.dp, border = if (active) A1Palette.Blue2 else A1Palette.Line),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = code.getOrNull(index)?.toString().orEmpty(),
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                                color = A1Palette.Ink
                            )
                        }
                    }
                }
                Box(Modifier.size(1.dp).alpha(0f)) { inner() }
            }
        }
    )
}

// ---------------------------------------------------------------------------------------------
// Khung chung
// ---------------------------------------------------------------------------------------------

/** Trang phụ A1: nút quay lại + tiêu đề trên nền trời, một thẻ trắng chứa biểu mẫu (Tạo tài khoản có thêm đồi cỏ thấp). */
@Composable
private fun AuthSubPage(
    title: String,
    state: AuthState,
    onBack: () -> Unit,
    centered: Boolean = false,
    cardTopGap: Dp = 30.dp,
    cardPadding: Dp = 0.dp,
    cardSpacing: Dp = 14.dp,
    showHill: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
        if (showHill) Box(Modifier.fillMaxSize().a1RoundHill(height = 160.dp))
        Column(Modifier.fillMaxSize()) {
            FastToWinHeader(
                title = title,
                gold = 0,
                gems = 0,
                unreadNotifications = 0,
                onNotifications = {},
                onBack = { if (!state.isLoading) onBack() },
                showNotifications = false,
                showBalances = false
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = cardTopGap, bottom = 24.dp)
                ) {
                    AuthCard(
                        contentSpacing = cardSpacing,
                        padding = cardPadding,
                        centered = centered,
                        content = content
                    )
                }
            }
        }
    }
}

/** Thẻ trắng A1 (".card"); [padding] = 0 dùng ".pad" của thiết kế (16 × 18dp). */
@Composable
private fun AuthCard(
    contentSpacing: Dp,
    padding: Dp,
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .a1Card()
            .then(if (padding > 0.dp) Modifier.padding(padding) else Modifier.padding(horizontal = 18.dp, vertical = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(contentSpacing),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        content = content
    )
}

@Composable
private fun EmailField(
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = localized(TextKey.Email),
        leadingIcon = { Icon(Icons.Outlined.Mail, null) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction),
        enabled = enabled,
        singleLine = true,
        modifier = modifier.fillMaxWidth().testTag("auth_email")
    )
}

@Composable
private fun PasswordField(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String = "auth_password",
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    onValueChange: (String) -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= MAX_ACCOUNT_PASSWORD_LENGTH) onValueChange(it) },
        label = label,
        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {
                Icon(
                    if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = localized(if (isVisible) TextKey.HidePassword else TextKey.ShowPassword),
                    tint = A1Palette.Muted
                )
            }
        },
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
        singleLine = true,
        modifier = modifier.fillMaxWidth().testTag(testTag)
    )
}

/** Dòng gợi ý dưới ô nhập (".help"). */
@Composable
private fun FieldHelp(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        color = A1Palette.Muted,
        modifier = Modifier.padding(top = 6.dp)
    )
}

/** Dòng lỗi dưới ô nhập (".error"): biểu tượng lỗi + chữ đỏ đậm vừa. */
@Composable
private fun FieldError(text: String) {
    Row(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Error, contentDescription = null, tint = A1Palette.RedText, modifier = Modifier.size(15.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = A1Palette.RedText
        )
    }
}

/** Liên kết chữ xanh đậm (Quên mật khẩu?, Gửi lại mã…), cao tối thiểu 32dp. */
@Composable
private fun AuthLink(text: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 32.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.Bold,
            color = A1Palette.Blue2
        )
    }
}

/** Mã điền sẵn ở môi trường dev (không hiện ở bản phát hành). */
@Composable
private fun DevCode(text: String, tag: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        color = A1Palette.Blue2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

/** Thông báo thành công (xanh lá) hoặc lỗi (đỏ) trong thẻ, nền nhạt bo 14dp. */
@Composable
private fun AuthFeedback(state: AuthState) {
    state.notice?.let { FeedbackBox(it, A1Palette.GreenText, Color(0xFFEFFBEA)) }
    state.error?.let { FeedbackBox(it, A1Palette.RedText, Color(0xFFFFEEF0)) }
}

@Composable
private fun FeedbackBox(message: String, color: Color, background: Color) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        message,
        modifier = Modifier
            .fillMaxWidth()
            .background(background, shape)
            .border(2.dp, color.copy(alpha = 0.45f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        style = MaterialTheme.typography.bodySmall,
        color = color,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun authLoadingContent(isLoading: Boolean): (@Composable RowScope.() -> Unit)? =
    if (isLoading) {
        {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color.White,
                strokeWidth = 3.dp
            )
        }
    } else {
        null
    }
