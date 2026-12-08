package com.hienthai.fastowin.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * `true` khi splash lúc mở app còn phủ lên Home đang dựng bên dưới. Hộp thoại và toast là cửa sổ riêng nên sẽ nổi
 * lên trên splash; chúng chờ tới khi splash tắt rồi mới hiện (trạng thái của chúng vẫn giữ nguyên).
 */
val LocalStartupSplashVisible = compositionLocalOf { false }

/** [Dialog] nhưng hoãn hiện trong lúc splash mở app còn phủ (xem [LocalStartupSplashVisible]). */
@Composable
fun StartupAwareDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    if (LocalStartupSplashVisible.current) return
    Dialog(onDismissRequest = onDismissRequest, properties = properties, content = content)
}
