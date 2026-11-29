package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.a1ShadowOffset
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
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
import com.hienthai.fastowin.platform.rememberAppVersionLabel
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.TiaMascot
import com.hienthai.fastowin.ui.components.TiaMood
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1StandHills
import com.hienthai.fastowin.ui.components.a1TrimTextBox
import com.hienthai.fastowin.ui.components.drawLightRays
import com.hienthai.fastowin.ui.components.drawSplashDecor
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * Màn khởi động A1 ("Splash"): trời nắng, đồi có bụi hoa, Tia cổ vũ giữa ô số 1 và 50, chữ FAST TO WIN,
 * khẩu hiệu, ba chấm đang tải nhún nhảy và dòng phiên bản (nếu nền tảng có).
 */
@Composable
fun SplashScreen(modifier: Modifier = Modifier, versionLabel: String? = rememberAppVersionLabel()) {
    val loading = localized(TextKey.Loading)
    A1SkyBackdrop(modifier.fillMaxSize().testTag("splash_screen"), showHills = false) {
        Box(
            Modifier
                .fillMaxSize()
                .a1StandHills()
                .drawBehind {
                    drawLightRays(Offset(size.width / 2f, size.height * 0.45f), 320.dp.toPx())
                    drawSplashDecor()
                }
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 70.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.8f))
            Box(contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.clearAndSetSemantics { }
                    ) {
                        SplashTile("1", Color(0xFFFF5A8A), -8f)
                        TiaMascot(TiaMood.CHEER, size = 150.dp)
                        SplashTile("50", A1Palette.Blue2, 7f)
                    }
                    A1OutlinedText(
                        text = "FAST TO WIN",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 50.sp,
                            lineHeight = 50.sp,
                            shadow = Shadow(A1Palette.Line, a1ShadowOffset(3.dp), 0f)
                        ),
                        outlineWidth = 5.dp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.a1TrimTextBox(top = 14.dp, bottom = 12.dp)
                    )
                    Text(
                        localized(TextKey.AuthTagline),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(A1Palette.Line, a1ShadowOffset(2.dp), 0f)
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LoadingDots(Modifier.semantics { contentDescription = loading })
                versionLabel?.let {
                    Text(
                        localized(TextKey.SplashVersion, "version" to it),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            shadow = Shadow(A1Palette.GreenDeep, a1ShadowOffset(2.dp), 0f)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/** Ô số trang trí 44dp nghiêng nhẹ (như ở màn Đăng nhập). */
@Composable
private fun SplashTile(number: String, color: Color, degrees: Float) {
    Box(
        Modifier
            .rotate(degrees)
            .size(width = 44.dp, height = 49.dp)
            .a1Card(radius = 15.dp, depth = 5.dp, background = color),
        contentAlignment = Alignment.Center
    ) {
        Text(text = number, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = Color.White)
    }
}

/** Ba chấm trắng viền navy nhún lần lượt (".dot"). */
@Composable
private fun LoadingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "splash_dots")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(3) { index ->
            val offset by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(600, delayMillis = index * 150), RepeatMode.Reverse),
                label = "dot$index"
            )
            Dot(offset, 10.dp)
        }
    }
}

@Composable
private fun Dot(progress: Float, lift: Dp) {
    Box(
        Modifier
            .graphicsLayer { translationY = -lift.toPx() * progress }
            .size(12.dp)
            .background(Color.White, CircleShape)
            .border(2.dp, A1Palette.Line, CircleShape)
    )
}

