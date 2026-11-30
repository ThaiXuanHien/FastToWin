package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.a1ShadowOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.CrossedSwordsIcon
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.TiaMascot
import com.hienthai.fastowin.ui.components.TiaMood
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1StandHills
import com.hienthai.fastowin.ui.components.a1TrimTextBox
import com.hienthai.fastowin.ui.components.drawLightRays
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.launch

private const val TUTORIAL_PAGES = 3

/**
 * Hướng dẫn 3 bước (thiết kế A1 "Hướng dẫn"): nhãn BƯỚC x / 3 + nút Bỏ qua, minh hoạ bàn số,
 * tiêu đề trên nền trời và khung giải thích; chấm tiến trình + nút vàng ở đáy.
 */
@Composable
fun TutorialScreen(
    onComplete: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: Int = 0
) {
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { TUTORIAL_PAGES })
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage
    val isLastPage = page == TUTORIAL_PAGES - 1

    // Back: về bước trước; ở bước đầu thì bỏ qua hướng dẫn.
    SystemBackHandler {
        if (page > 0) scope.launch { pagerState.animateScrollToPage(page - 1) } else onSkip()
    }

    A1SkyBackdrop(modifier.fillMaxSize().testTag("tutorial_screen"), showHills = false) {
        Box(Modifier.fillMaxSize().a1StandHills())
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .align(Alignment.TopCenter)
                .widthIn(max = 520.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp).heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                A1Tag(
                    text = localized(TextKey.TutorialStep, "current" to page + 1, "total" to TUTORIAL_PAGES),
                    tone = A1TagTone.INK,
                    medium = true
                )
                Spacer(Modifier.weight(1f))
                if (!isLastPage) {
                    ArcadeActionButton(
                        label = localized(TextKey.Skip),
                        onClick = onSkip,
                        style = ArcadeActionStyle.OUTLINE,
                        compact = true,
                        modifier = Modifier.width(IntrinsicSize.Max).testTag("tutorial_skip")
                    )
                }
            }
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (index) {
                        0 -> FindNumbersPage()
                        1 -> SharedTargetPage()
                        else -> ChooseModePage()
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TutorialDots(page)
                ArcadeActionButton(
                    label = localized(if (isLastPage) TextKey.StartPlaying else TextKey.Continue),
                    onClick = {
                        if (isLastPage) onComplete() else scope.launch { pagerState.animateScrollToPage(page + 1) }
                    },
                    style = ArcadeActionStyle.GOLD,
                    large = true,
                    modifier = Modifier.fillMaxWidth().testTag("tutorial_continue")
                )
            }
        }
    }
}

/** Bước 1: bàn số nghiêng với ô 4 đang được chạm, tiêu đề và hai dòng giải thích. */
@Composable
private fun FindNumbersPage() {
    IllustrationArea(height = 340.dp, raysCenterY = 222.dp) {
        Box(Modifier.padding(top = 24.dp).rotate(-3f)) {
            MiniBoard(
                label = localized(TextKey.TutorialFindLabel),
                target = "4",
                tiles = listOf(
                    "1" to TileState.DONE, "9" to TileState.IDLE, "3" to TileState.DONE, "7" to TileState.IDLE,
                    "5" to TileState.IDLE, "4" to TileState.HIT, "11" to TileState.IDLE, "2" to TileState.DONE,
                    "8" to TileState.IDLE, "12" to TileState.IDLE, "6" to TileState.IDLE, "10" to TileState.IDLE
                )
            )
            // Bàn tay chỉ vào ô đang tìm.
            Box(Modifier.offset(x = 116.dp, y = 150.dp)) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = A1Palette.Line, modifier = Modifier.size(48.dp))
                Icon(
                    Icons.Rounded.TouchApp, contentDescription = null, tint = Color.White,
                    modifier = Modifier.padding(2.dp).size(44.dp)
                )
            }
        }
    }
    TutorialExplanation(
        title = localized(TextKey.TutorialFindNumbersTitle),
        lines = listOf(
            Icons.Rounded.CheckCircle to A1Palette.Green2 to localized(TextKey.TutorialFindNumbersDescription),
            Icons.Rounded.Cancel to A1Palette.Red2 to localized(TextKey.TutorialFindNumbersHint)
        )
    )
}

/** Bước 2: hai người chơi cùng tìm một số; ô của đối thủ màu đỏ nhạt, +10 điểm. */
@Composable
private fun SharedTargetPage() {
    IllustrationArea(height = 374.dp, raysCenterY = 222.dp) {
        Column(Modifier.padding(top = 38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                ScoreChip(initial = "H", score = "40", opponent = false)
                A1OutlinedText(
                    text = "VS",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                    outline = A1Palette.RedDeep,
                    outlineWidth = 4.dp
                )
                ScoreChip(initial = "M", score = "30", opponent = true)
            }
            Box {
                MiniBoard(
                    label = localized(TextKey.TutorialBothFindLabel),
                    target = "8",
                    tiles = listOf(
                        "1" to TileState.DONE, "4" to TileState.OPPONENT, "3" to TileState.DONE, "11" to TileState.IDLE,
                        "5" to TileState.OPPONENT, "8" to TileState.HIT, "10" to TileState.IDLE, "2" to TileState.DONE,
                        "9" to TileState.IDLE, "6" to TileState.DONE, "12" to TileState.IDLE, "7" to TileState.OPPONENT
                    )
                )
                Text(
                    text = "+10",
                    style = MaterialTheme.typography.titleLarge,
                    color = A1Palette.Green2,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp)
                )
            }
        }
    }
    TutorialExplanation(
        title = localized(TextKey.TutorialSharedTargetTitle),
        lines = listOf(
            Icons.Rounded.Bolt to A1Palette.Blue2 to localized(TextKey.TutorialSharedTargetDescription),
            Icons.Rounded.AddCircle to A1Palette.Green2 to localized(TextKey.TutorialSharedTargetHint)
        ),
        spacing = 10.dp
    )
}

/** Bước 3: Tia cổ vũ, ba cách chơi và lời nhắc xem lại hướng dẫn trong Cài đặt. */
@Composable
private fun ChooseModePage() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .drawBehind { drawLightRays(Offset(size.width / 2f, 186.dp.toPx()), 320.dp.toPx()) },
        contentAlignment = Alignment.TopCenter
    ) {
        TiaMascot(TiaMood.CHEER, size = 120.dp, modifier = Modifier.clearAndSetSemantics { })
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 11.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnSkyTitle(localized(TextKey.TutorialChooseModeTitle), fontSize = 30)
        ModeOption(Icons.Rounded.SportsEsports, A1Palette.Green2, TextKey.TutorialModePracticeTitle, TextKey.TutorialModePracticeDescription)
        ModeOption(CrossedSwordsIcon, A1Palette.Blue2, TextKey.TutorialModeCasualTitle, TextKey.TutorialModeCasualDescription)
        ModeOption(Icons.Rounded.MilitaryTech, A1Palette.Purple2, TextKey.TutorialModeRankedTitle, TextKey.TutorialModeRankedDescription)
        Row(
            Modifier
                .fillMaxWidth()
                .tutorialPanel()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
            Text(
                localized(TextKey.TutorialChooseModeHint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.Bold,
                color = A1Palette.Ink,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Vùng minh hoạ cố định chiều cao (như vị trí tuyệt đối của thiết kế), tia nắng phía sau. */
@Composable
private fun IllustrationArea(height: Dp, raysCenterY: Dp, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clearAndSetSemantics { }
            .drawBehind { drawLightRays(Offset(size.width / 2f, raysCenterY.toPx()), 320.dp.toPx()) },
        contentAlignment = Alignment.TopCenter
    ) { content() }
}

private enum class TileState { IDLE, DONE, OPPONENT, HIT }

/** Thẻ bàn số mini rộng 270dp: "TÌM SỐ 4" và lưới 4 × 3 ô cao 48dp. */
@Composable
private fun MiniBoard(label: String, target: String, tiles: List<Pair<String, TileState>>) {
    Column(Modifier.width(270.dp).a1Card().padding(14.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Muted
            )
            Text(
                text = target,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp, lineHeight = 40.sp),
                color = A1Palette.Ink,
                modifier = Modifier.a1TrimTextBox(top = 10.dp, bottom = 10.dp)
            )
        }
        // Ô cao 48dp + đế 5dp nằm trong bố cục, nên khoảng cách hàng 2dp = khoảng 7dp của thiết kế.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            tiles.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { (number, state) -> MiniTile(number, state, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MiniTile(number: String, state: TileState, modifier: Modifier) {
    val shape = RoundedCornerShape(15.dp)
    val textStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
    when (state) {
        TileState.DONE, TileState.OPPONENT -> {
            val (bg, edge, ink) = if (state == TileState.DONE) {
                Triple(Color(0xFFCFE0F5), Color(0xFF8AA6C8), Color(0xFF5B7AA3))
            } else {
                Triple(Color(0xFFFFD9D9), Color(0xFFC07A7A), Color(0xFF9A4A4A))
            }
            // Ô đã chạm: chìm xuống 5dp, không có đế.
            Box(modifier.height(53.dp).padding(top = 5.dp).background(bg, shape).border(3.dp, edge, shape), contentAlignment = Alignment.Center) {
                Text(text = number, style = textStyle, color = ink)
            }
        }
        TileState.HIT -> Box(
            modifier
                .height(53.dp)
                .a1Card(radius = 15.dp, depth = 5.dp, background = A1Palette.Green2)
                .background(Brush.verticalGradient(listOf(A1Palette.Green1, A1Palette.Green2)), shape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = number, style = textStyle.copy(shadow = Shadow(A1Palette.GreenDeep, a1ShadowOffset(2.dp), 0f)), color = Color.White)
        }
        TileState.IDLE -> Box(modifier.height(53.dp).a1Card(radius = 15.dp, depth = 5.dp), contentAlignment = Alignment.Center) {
            Text(text = number, style = textStyle, color = A1Palette.Ink)
        }
    }
}

/** Thẻ điểm nhỏ của người chơi (bên đối thủ viền đỏ). */
@Composable
private fun ScoreChip(initial: String, score: String, opponent: Boolean) {
    val edge = if (opponent) A1Palette.RedDeep else A1Palette.Line
    Row(
        Modifier.a1Card(radius = 18.dp, depth = 3.dp, border = edge).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val gradient = if (opponent) listOf(Color(0xFFFFB3C7), Color(0xFFFF6F91)) else listOf(Color(0xFFFFD76A), Color(0xFFFF9F2E))
        Box(
            Modifier
                .size(32.dp)
                .background(Brush.verticalGradient(gradient), RoundedCornerShape(10.dp))
                .border(2.dp, edge, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = if (opponent) Color(0xFF7A1030) else Color(0xFF7A3500)
            )
        }
        Text(
            text = score,
            style = MaterialTheme.typography.headlineSmall,
            color = if (opponent) A1Palette.RedText else A1Palette.Ink
        )
    }
}

/** Tiêu đề trắng có bóng navy trên nền trời + khung trắng mờ chứa các dòng giải thích có biểu tượng. */
@Composable
private fun TutorialExplanation(title: String, lines: List<Pair<Pair<ImageVector, Color>, String>>, spacing: Dp = 8.dp) {
    OnSkyTitle(title, fontSize = 32)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .tutorialPanel()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        lines.forEach { (iconAndColor, text) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(iconAndColor.first, contentDescription = null, tint = iconAndColor.second, modifier = Modifier.size(24.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium, color = A1Palette.Ink)
            }
        }
    }
}

@Composable
private fun OnSkyTitle(text: String, fontSize: Int) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge.copy(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * 1.1f).sp,
            shadow = Shadow(A1Palette.Line, a1ShadowOffset(2.dp), 0f)
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Thẻ một cách chơi: ô biểu tượng màu 40dp, tên và mô tả ngắn. */
@Composable
private fun ModeOption(icon: ImageVector, tile: Color, title: TextKey, description: TextKey) {
    Row(
        Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(tile, RoundedCornerShape(12.dp))
                .border(2.dp, A1Palette.Line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(localized(title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = A1Palette.Ink)
            Text(
                localized(description),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted
            )
        }
    }
}

/** Chấm tiến trình: bước hiện tại là thanh vàng 28dp, các bước khác chấm trắng 10dp. */
@Composable
private fun TutorialDots(current: Int) {
    val description = localized(TextKey.TutorialStepProgress, "current" to current + 1, "total" to TUTORIAL_PAGES)
    Row(
        Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(TUTORIAL_PAGES) { index ->
            val active = index == current
            Box(
                Modifier
                    .size(width = if (active) 28.dp else 10.dp, height = 10.dp)
                    .background(if (active) A1Palette.Yellow2 else Color.White, RoundedCornerShape(5.dp))
                    .border(2.dp, A1Palette.Line, RoundedCornerShape(5.dp))
            )
        }
    }
}

/** Khung ".panel": nền trắng 90%, viền navy 3dp, bo 20dp. */
private fun Modifier.tutorialPanel(): Modifier = this
    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(20.dp))
    .border(3.dp, A1Palette.Line, RoundedCornerShape(20.dp))
