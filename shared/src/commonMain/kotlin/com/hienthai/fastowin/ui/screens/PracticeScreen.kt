package com.hienthai.fastowin.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.ContentCopy
import com.hienthai.fastowin.ui.components.a1Card
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.platform.GameFeedbackEffect
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.platform.buildChallengeDeepLink
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.platform.playFeedbackSound
import com.hienthai.fastowin.platform.rememberTextSharer
import com.hienthai.fastowin.state.GAME_NUMBER_COUNT
import com.hienthai.fastowin.state.PracticeChallenge
import com.hienthai.fastowin.state.PracticeGameState
import com.hienthai.fastowin.state.createPracticeChallenge
import com.hienthai.fastowin.state.createPracticeGame
import com.hienthai.fastowin.state.parsePracticeChallenge
import com.hienthai.fastowin.resources.Res
import com.hienthai.fastowin.resources.arcade_leaderboard_trophy
import com.hienthai.fastowin.ui.components.ArcadeFeatureHero
import com.hienthai.fastowin.ui.components.ArcadePanel
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.layout.ResponsiveScreen
import com.hienthai.fastowin.ui.theme.ArcadePalette
import kotlinx.coroutines.delay

@Composable
fun PracticeScreen(
    mode: GameMode,
    challenge: PracticeChallenge? = null,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onShareChallenge: ((String) -> Unit)? = null,
    buildChallengeLink: (String) -> String = ::buildChallengeDeepLink,
    modifier: Modifier = Modifier,
    /**
     * ADR 0005: called once per finished game (also one ended early after at least one tap) with its mode, time,
     * and whether all 50 numbers were found in a timed-up mode (only those count as a record).
     */
    onCompleted: ((mode: GameMode, elapsedMillis: Long, fullBoard: Boolean) -> Unit)? = null
) {
    val localization = LocalLocalization.current
    var currentChallengeCode by rememberSaveable(mode.name, challenge?.code) {
        mutableStateOf(
            (challenge?.takeIf { it.mode == mode } ?: createPracticeChallenge(mode, challengeSeed())).code
        )
    }
    val currentChallenge = remember(mode, currentChallengeCode, challenge?.code) {
        parsePracticeChallenge(currentChallengeCode)
            ?.takeIf { it.mode == mode }
            ?: challenge?.takeIf { it.mode == mode }
            ?: createPracticeChallenge(mode, challengeSeed())
    }
    val gameStateSaver = remember(currentChallenge.code) {
        practiceGameMutableStateSaver(currentChallenge)
    }
    var game by rememberSaveable(mode.name, currentChallenge.code, saver = gameStateSaver) {
        mutableStateOf(createPracticeGame(mode, epochMillis(), challenge = currentChallenge))
    }
    var wrongNumber by remember(mode, currentChallenge.code) { mutableStateOf<Int?>(null) }
    var wrongFeedbackToken by remember(mode, currentChallenge.code) { mutableIntStateOf(0) }
    var accessibilityFeedback by remember(mode, currentChallenge.code) { mutableStateOf<String?>(null) }
    val hapticFeedback = LocalHapticFeedback.current
    // Kết thúc giữa chừng (nút "Kết thúc", nút quay lại trên tiêu đề hay nút Back của máy):
    // đã chọn ít nhất một số thì dừng và hiện màn kết quả; chưa chơi hoặc đã ở màn kết quả thì thoát.
    val endOrExit: () -> Unit = {
        if (!game.isComplete && game.correctSelections + game.wrongSelections > 0) {
            game = game.tick(epochMillis()).copy(isComplete = true)
        } else onBack()
    }
    SystemBackHandler(onBack = endOrExit)

    LaunchedEffect(currentChallenge.code, currentChallengeCode) {
        if (currentChallengeCode != currentChallenge.code) {
            currentChallengeCode = currentChallenge.code
        }
    }

    LaunchedEffect(game.isComplete, game.startedAtMillis) {
        while (!game.isComplete) {
            delay(100)
            game = game.tick(epochMillis())
        }
    }
    LaunchedEffect(game.isComplete) {
        if (game.isComplete && preferences.soundEnabled) {
            playFeedbackSound(GameFeedbackEffect.WIN)
        }
    }
    val currentOnCompleted by androidx.compose.runtime.rememberUpdatedState(onCompleted)
    // Saved with the game so a rotation or process restore does not report the same game twice.
    var reportedStart by rememberSaveable(mode.name, currentChallenge.code) { mutableStateOf(-1L) }
    LaunchedEffect(game.isComplete, game.startedAtMillis) {
        if (game.isComplete && reportedStart != game.startedAtMillis && game.correctSelections + game.wrongSelections > 0) {
            reportedStart = game.startedAtMillis
            val timed = game.mode !in setOf(GameMode.TIME_ATTACK, GameMode.TIME_BONUS, GameMode.SPEED_UP)
            currentOnCompleted?.invoke(game.mode, game.elapsedMillis, timed && game.correctSelections >= PRACTICE_BOARD_NUMBERS)
        }
    }
    LaunchedEffect(wrongFeedbackToken) {
        if (wrongFeedbackToken > 0) {
            delay(180)
            wrongNumber = null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactLandscape = maxHeight < 430.dp && maxWidth > maxHeight
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            FastToWinHeader(
                title = localized(TextKey.PracticeHeader, "mode" to localized(mode.titleKey)),
                subtitle = localized(TextKey.OfflineNoElo),
                gold = 0,
                gems = 0,
                unreadNotifications = 0,
                onNotifications = {},
                onBack = endOrExit,
                showBalances = false,
                showNotifications = false
            )
        },
        bottomBar = {
            if (!game.isComplete && !compactLandscape) {
                // "Kết thúc" giữa chừng: đã chọn ít nhất một số thì dừng và xem kết quả (KẾT THÚC!), chưa chơi thì thoát.
                PracticeExitBar(onBack = endOrExit)
            }
        }
    ) { paddingValues ->
        ResponsiveScreen(
            modifier = Modifier.padding(paddingValues),
            maxContentWidth = 760.dp,
            applySafeDrawingInsets = false
        ) { contentModifier ->
            if (game.isComplete) {
                PracticeResult(
                    game = game,
                    onRestart = {
                        game = createPracticeGame(mode, epochMillis(), challenge = currentChallenge)
                    },
                    onNewChallenge = {
                        currentChallengeCode = createPracticeChallenge(mode, challengeSeed()).code
                    },
                    onShareChallenge = onShareChallenge,
                    buildChallengeLink = buildChallengeLink,
                    onBack = onBack,
                    modifier = contentModifier
                )
            } else {
                Column(modifier = contentModifier) {
                    PracticeStatus(game, compact = compactLandscape)
                    NumberGrid(
                        numbers = game.numbers,
                        selectedNumbers = game.selectedNumbers,
                        wrongNumber = wrongNumber,
                        enabled = true,
                        onNumberClick = { number ->
                            val correct = number == game.currentTarget
                            val effect = if (correct) GameFeedbackEffect.CORRECT else GameFeedbackEffect.WRONG
                            accessibilityFeedback = if (correct) {
                                if (game.correctSelections + 1 >= GAME_NUMBER_COUNT) {
                                    localization.text(TextKey.CorrectBoardCompleted)
                                } else {
                                    localization.text(TextKey.CorrectNextTarget, mapOf("target" to game.currentTarget + 1))
                                }
                            } else {
                                localization.text(TextKey.WrongNeedTarget, mapOf("target" to game.currentTarget))
                            }
                            wrongNumber = if (!correct) number else null
                            if (!correct) wrongFeedbackToken += 1
                            if (preferences.soundEnabled) playFeedbackSound(effect)
                            if (preferences.vibrationEnabled) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            game = game.select(number, epochMillis())
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                liveRegion = LiveRegionMode.Polite
                                accessibilityFeedback?.let { stateDescription = it }
                            }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun PracticeStatus(game: PracticeGameState, compact: Boolean) {
    val isCountdownMode = game.mode in setOf(GameMode.TIME_ATTACK, GameMode.TIME_BONUS, GameMode.SPEED_UP)
    if (compact) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(3.dp, com.hienthai.fastowin.ui.theme.A1Palette.Line)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PracticeCompactMetric(
                    localized(TextKey.Target),
                    game.currentTarget.coerceAtMost(GAME_NUMBER_COUNT).toString(),
                    Modifier.weight(1f)
                )
                PracticeCompactMetric(localized(TextKey.Score), game.score.toString(), Modifier.weight(1f))
                PracticeCompactMetric(
                    localized(if (isCountdownMode) TextKey.Remaining else TextKey.Time),
                    formatPracticeTime(if (isCountdownMode) game.timeLeftMillis else game.elapsedMillis),
                    Modifier.weight(1f)
                )
                when (game.mode) {
                    GameMode.SURVIVAL -> PracticeCompactMetric(
                        localized(TextKey.Lives), game.lives.toString(), Modifier.weight(1f)
                    )
                    GameMode.COMBO -> PracticeCompactMetric(
                        localized(TextKey.ComboLabel), "x${game.combo}", Modifier.weight(1f)
                    )
                    else -> Unit
                }
            }
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .a1Card(background = Color(0xFFFFFBEA))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    localized(TextKey.Target).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = com.hienthai.fastowin.ui.theme.A1Palette.Muted,
                    fontWeight = FontWeight.ExtraBold
                )
                when (game.mode) {
                    GameMode.SURVIVAL -> localized(TextKey.LivesCount, "count" to game.lives)
                    GameMode.COMBO -> "${localized(TextKey.ComboLabel)} x${game.combo}"
                    GameMode.SPEED_UP -> localized(TextKey.PaceProgress, "current" to game.correctSelections + 1, "total" to GAME_NUMBER_COUNT)
                    else -> "${game.correctSelections}/$GAME_NUMBER_COUNT"
                }.let { supporting ->
                    Text(
                        supporting,
                        style = MaterialTheme.typography.labelLarge,
                        color = com.hienthai.fastowin.ui.theme.A1Palette.Muted,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                game.currentTarget.coerceAtMost(GAME_NUMBER_COUNT).toString(),
                modifier = Modifier.testTag("practice_target"),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 56.sp, lineHeight = 60.sp),
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PracticeMetric(
                localized(if (isCountdownMode) TextKey.Remaining else TextKey.Time),
                formatPracticeTime(if (isCountdownMode) game.timeLeftMillis else game.elapsedMillis),
                Modifier.weight(1f)
            )
            PracticeMetric(
                localized(TextKey.Score),
                game.score.toString(),
                Modifier.weight(1f),
                valueTestTag = "practice_score"
            )
            PracticeMetric(localized(TextKey.Accuracy), "${game.accuracyPercent}%", Modifier.weight(1f))
        }
    }
}

@Composable
private fun PracticeCompactMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = com.hienthai.fastowin.ui.theme.A1Palette.Muted,
            maxLines = 1
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

@Composable
private fun PracticeMetric(
    label: String,
    value: String,
    modifier: Modifier,
    valueTestTag: String? = null
) {
    Surface(
        modifier = modifier.heightIn(min = 58.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(3.dp, com.hienthai.fastowin.ui.theme.A1Palette.Line)
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
            Text(
                value,
                modifier = valueTestTag?.let { Modifier.testTag(it) } ?: Modifier,
                style = MaterialTheme.typography.titleLarge,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PracticeExitBar(onBack: () -> Unit) {
    Surface(color = Color.Transparent) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ArcadeActionButton(
                label = localized(TextKey.EndPractice),
                onClick = onBack,
                style = ArcadeActionStyle.DANGER,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PracticeResult(
    game: PracticeGameState,
    onRestart: () -> Unit,
    onNewChallenge: () -> Unit,
    onShareChallenge: ((String) -> Unit)?,
    buildChallengeLink: (String) -> String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val localization = LocalLocalization.current
    val textSharer = rememberTextSharer()
    var shareError by remember(game.challengeCode) { mutableStateOf<String?>(null) }
    val challengeText = game.challengeCode?.let {
        buildChallengeShareText(
            mode = game.mode,
            code = it,
            score = game.score,
            elapsedMillis = game.elapsedMillis,
            deepLink = buildChallengeLink(it),
            localization = LocalLocalization.current
        )
    }
    val completionMessage = when {
        game.correctSelections >= GAME_NUMBER_COUNT -> localized(TextKey.FoundAllNumbers)
        game.mode == GameMode.SURVIVAL -> localized(TextKey.SurvivalEnded)
        game.mode == GameMode.SPEED_UP -> localized(TextKey.SpeedUpEnded)
        game.mode == GameMode.TIME_BONUS -> localized(TextKey.TimeBonusEnded)
        game.mode == GameMode.TIME_ATTACK -> localized(TextKey.TimeAttackEnded)
        else -> localized(TextKey.ChallengeEnded)
    }
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val finishedBoard = game.correctSelections >= GAME_NUMBER_COUNT
    // Thiết kế "Kết quả luyện tập": chữ lớn trên nền trời, thẻ thời gian, 3 ô số liệu, thẻ mã thử thách,
    // nút vàng CHƠI LẠI, hàng Thách bạn / Về sảnh.
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp).testTag("practice_result"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        com.hienthai.fastowin.ui.components.A1OutlinedText(
            localized(if (finishedBoard) TextKey.PracticeDoneTitle else TextKey.PracticeEndedTitle),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 44.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        com.hienthai.fastowin.ui.components.A1Tag(
            localized(TextKey.PracticeHeader, "mode" to localized(game.mode.titleKey)),
            com.hienthai.fastowin.ui.components.A1TagTone.INK
        )
        Column(
            Modifier.fillMaxWidth().a1Card().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(localized(TextKey.Time), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
            Text(formatPracticeTime(game.elapsedMillis), style = MaterialTheme.typography.displayMedium.copy(fontSize = 52.sp),
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink, modifier = Modifier.testTag("practice_result_time"))
            Text(completionMessage, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Muted, textAlign = TextAlign.Center)
        }
        PracticeResultMetrics(game)
        game.challengeCode?.let { code ->
            Row(
                Modifier.fillMaxWidth().a1Card(depth = 3.dp, background = com.hienthai.fastowin.ui.theme.A1Palette.SurfaceAlt)
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(localized(TextKey.ChallengeCode), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        color = com.hienthai.fastowin.ui.theme.A1Palette.Muted)
                    Text(code, style = MaterialTheme.typography.titleMedium, color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                        modifier = Modifier.testTag("challenge_code"))
                }
                IconButton(onClick = {
                    scope.launch { clipboard.setClipEntry(com.hienthai.fastowin.platform.createPlainTextClipEntry(code)) }
                }, modifier = Modifier.testTag("challenge_code_copy")) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = localized(TextKey.CopyAction),
                        tint = com.hienthai.fastowin.ui.theme.A1Palette.Blue2)
                }
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.PlayAgainCaps),
            onClick = onRestart,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("practice_replay")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (challengeText != null) {
                ArcadeActionButton(
                    label = localized(TextKey.ChallengeFriendShort),
                    onClick = {
                        shareError = null
                        if (onShareChallenge != null) {
                            onShareChallenge(challengeText)
                        } else {
                            textSharer.share(challengeText, localization.text(TextKey.ShareChallengeSheetTitle), localization.text(TextKey.ChallengeCopiedNotice)).onFailure {
                                shareError = localization.text(TextKey.ShareSheetError)
                            }
                        }
                    },
                    style = ArcadeActionStyle.PRIMARY,
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f).testTag("share_challenge")
                )
            }
            ArcadeActionButton(
                label = localized(TextKey.BackToLobby),
                onClick = onBack,
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.weight(1f).testTag("practice_back_to_lobby")
            )
        }
        shareError?.let { Text(it, color = com.hienthai.fastowin.ui.theme.A1Palette.RedText, style = MaterialTheme.typography.bodySmall) }
        Text(
            localized(TextKey.CreateNewChallenge),
            style = MaterialTheme.typography.titleSmall,
            color = com.hienthai.fastowin.ui.theme.A1Palette.Blue2,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .clickable(onClick = onNewChallenge)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("practice_new_challenge")
        )
        com.hienthai.fastowin.ui.components.A1OutlinedText(
            localized(TextKey.PracticeNoElo),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            outlineWidth = 2.dp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PracticeResultMetrics(game: PracticeGameState) {
    val averageReaction = if (game.correctSelections == 0) 0L else game.elapsedMillis / game.correctSelections
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackMetrics = maxWidth < 330.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
        if (stackMetrics) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PracticeResultMetric(localized(TextKey.Score), game.score.toString(), Modifier.fillMaxWidth())
                PracticeResultMetric(localized(TextKey.Accuracy), "${game.accuracyPercent}%", Modifier.fillMaxWidth())
                PracticeResultMetric(localized(TextKey.Reaction), formatPracticeReaction(averageReaction), Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PracticeResultMetric(localized(TextKey.Score), game.score.toString(), Modifier.weight(1f))
                PracticeResultMetric(localized(TextKey.Accuracy), "${game.accuracyPercent}%", Modifier.weight(1f))
                PracticeResultMetric(localized(TextKey.Reaction), formatPracticeReaction(averageReaction), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PracticeResultMetric(label: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier.heightIn(min = 76.dp),
        shape = RoundedCornerShape(16.dp),
        color = com.hienthai.fastowin.ui.theme.A1Palette.SurfaceAlt,
        border = BorderStroke(2.dp, com.hienthai.fastowin.ui.theme.A1Palette.Line)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                textAlign = TextAlign.Center
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = com.hienthai.fastowin.ui.theme.A1Palette.Muted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PracticeLauncherDialog(
    onDismiss: () -> Unit,
    onStartNew: () -> Unit,
    onOpenChallenge: (PracticeChallenge) -> Unit,
    playerLevel: Int = 1
) {
    val localization = LocalLocalization.current
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // A1: ô icon xanh lá nhô lên, thẻ thông tin xanh nhạt, nút vàng Bắt đầu, phần nhập mã thử thách bên dưới.
    ArcadeDialog(
        title = localized(TextKey.PracticeHeroTitle),
        subtitle = localized(TextKey.PracticeHeroDescription),
        onDismissRequest = onDismiss,
        heroIcon = Icons.Rounded.FitnessCenter,
        heroTone = com.hienthai.fastowin.ui.components.A1HeroTone.GREEN,
        modifier = Modifier.testTag("practice_launcher")
    ) {
        Column(
            modifier = Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                localized(TextKey.PracticeNoServerNeeded),
                modifier = Modifier.fillMaxWidth()
                    .background(com.hienthai.fastowin.ui.theme.A1Palette.SurfaceAlt, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                color = com.hienthai.fastowin.ui.theme.A1Palette.Ink,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            ArcadeActionButton(
                label = localized(TextKey.StartNewPractice),
                onClick = onStartNew,
                icon = Icons.Rounded.FitnessCenter,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("practice_new"),
                style = ArcadeActionStyle.GOLD
            )
            com.hienthai.fastowin.ui.components.A1FieldLabel(localized(TextKey.HaveChallengeCode))
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it.uppercase().take(20)
                    error = null
                },
                placeholder = "FTW-CL-12345678-AB",
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> ({ Text(message) }) },
                modifier = Modifier.fillMaxWidth().testTag("challenge_input")
            )
            ArcadeActionButton(
                label = localized(TextKey.PlayChallenge),
                onClick = {
                    val challenge = parsePracticeChallenge(code)
                    when {
                        challenge == null -> error = localization.text(TextKey.InvalidChallengeCode)
                        playerLevel < challenge.mode.unlockLevel ->
                            error = localization.text(TextKey.ChallengeModeUnlock, mapOf("mode" to localization.text(challenge.mode.titleKey), "level" to challenge.mode.unlockLevel))
                        else -> onOpenChallenge(challenge)
                    }
                },
                enabled = code.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("challenge_open"),
                style = ArcadeActionStyle.PRIMARY
            )
        }
        ArcadeActionButton(
            label = localized(TextKey.Close),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            style = ArcadeActionStyle.OUTLINE
        )
    }
}

internal fun buildChallengeShareText(
    mode: GameMode,
    code: String,
    score: Int,
    elapsedMillis: Long,
    deepLink: String = buildChallengeDeepLink(code),
    localization: LocalizationService = LocalizationService(AppLanguage.VIETNAMESE)
): String = localization.text(
    TextKey.ChallengeShareText,
    mapOf(
        "practice" to localization.text(TextKey.OfflinePracticeTitle),
        "mode" to localization.text(mode.titleKey),
        "score" to score,
        "time" to formatPracticeTime(elapsedMillis),
        "link" to deepLink,
        "code" to code
    )
)

private fun practiceGameMutableStateSaver(
    challenge: PracticeChallenge
): Saver<MutableState<PracticeGameState>, String> = Saver(
    save = { state -> encodePracticeGameState(state.value) },
    restore = { encoded ->
        decodePracticeGameState(encoded, challenge)
            ?.tick(epochMillis())
            ?.let(::mutableStateOf)
    }
)

/**
 * Save only mutable progress. The challenge code restores the immutable board and target order,
 * keeping the SaveableStateRegistry payload small and portable between Android and iOS.
 */
internal fun encodePracticeGameState(state: PracticeGameState): String = listOf(
    PRACTICE_STATE_VERSION,
    state.mode.name,
    state.challengeCode.orEmpty(),
    state.currentTarget.toString(),
    state.score.toString(),
    state.correctSelections.toString(),
    state.wrongSelections.toString(),
    state.startedAtMillis.toString(),
    state.nowMillis.toString(),
    if (state.isComplete) "1" else "0",
    state.targetIndex.toString(),
    state.selectedNumbers.joinToString(","),
    state.combo.toString(),
    state.lives.toString(),
    state.timeAdjustmentMillis.toString(),
    state.targetStartedAtMillis.toString()
).joinToString("|")

internal fun decodePracticeGameState(
    encoded: String,
    challenge: PracticeChallenge
): PracticeGameState? {
    val fields = encoded.split('|')
    if (fields.size != PRACTICE_STATE_FIELD_COUNT || fields[0] != PRACTICE_STATE_VERSION) return null
    val mode = GameMode.entries.firstOrNull { it.name == fields[1] } ?: return null
    if (mode != challenge.mode) return null
    if (fields[2] != challenge.code) return null
    val currentTarget = fields[3].toIntOrNull() ?: return null
    val score = fields[4].toIntOrNull() ?: return null
    val correctSelections = fields[5].toIntOrNull() ?: return null
    val wrongSelections = fields[6].toIntOrNull() ?: return null
    val startedAtMillis = fields[7].toLongOrNull() ?: return null
    val nowMillis = fields[8].toLongOrNull() ?: return null
    val isComplete = when (fields[9]) {
        "0" -> false
        "1" -> true
        else -> return null
    }
    val targetIndex = fields[10].toIntOrNull() ?: return null
    val selectedNumbers = if (fields[11].isEmpty()) {
        emptyList()
    } else {
        fields[11].split(',').map { it.toIntOrNull() ?: return null }
    }
    val combo = fields[12].toIntOrNull() ?: return null
    val lives = fields[13].toIntOrNull() ?: return null
    val timeAdjustmentMillis = fields[14].toLongOrNull() ?: return null
    val targetStartedAtMillis = fields[15].toLongOrNull() ?: return null

    if (targetIndex !in 0..GAME_NUMBER_COUNT) return null
    if (correctSelections != targetIndex || selectedNumbers != challenge.targetOrder.take(targetIndex)) return null
    if (currentTarget != (challenge.targetOrder.getOrNull(targetIndex) ?: GAME_NUMBER_COUNT + 1)) return null
    if (score < 0 || wrongSelections < 0 || combo !in 0..correctSelections || lives !in 0..3) return null
    if (nowMillis < startedAtMillis || targetStartedAtMillis !in startedAtMillis..nowMillis) return null
    if (!isComplete && targetIndex == GAME_NUMBER_COUNT) return null

    return PracticeGameState(
        mode = mode,
        numbers = challenge.numbers,
        currentTarget = currentTarget,
        score = score,
        correctSelections = correctSelections,
        wrongSelections = wrongSelections,
        startedAtMillis = startedAtMillis,
        nowMillis = nowMillis,
        isComplete = isComplete,
        targetOrder = challenge.targetOrder,
        targetIndex = targetIndex,
        selectedNumbers = selectedNumbers,
        combo = combo,
        lives = lives,
        timeAdjustmentMillis = timeAdjustmentMillis,
        targetStartedAtMillis = targetStartedAtMillis,
        challengeCode = challenge.code
    )
}

private fun challengeSeed(): Int {
    val now = epochMillis()
    return (now xor (now ushr 32)).toInt()
}

internal fun formatPracticeTime(millis: Long): String {
    val totalTenths = millis.coerceAtLeast(0L) / 100
    val minutes = totalTenths / 600
    val seconds = totalTenths % 600 / 10
    val tenths = totalTenths % 10
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}.$tenths"
}

private fun formatPracticeReaction(millis: Long): String = when {
    millis <= 0L -> "--"
    millis < 1_000L -> "${millis}ms"
    else -> "${millis / 100 / 10.0}s"
}

private const val PRACTICE_STATE_VERSION = "1"
private const val PRACTICE_STATE_FIELD_COUNT = 16

/** Numbers on a practice board; finding all of them is a full board. */
private const val PRACTICE_BOARD_NUMBERS = 50
