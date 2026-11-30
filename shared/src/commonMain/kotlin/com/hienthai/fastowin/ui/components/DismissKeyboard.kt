package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Chạm vào chỗ trống (ngoài ô nhập, ngoài nút) thì bỏ focus và đóng bàn phím.
 * Gắn ở gốc app và gốc mỗi cửa sổ popup/bảng trượt/trang phủ, vì mỗi Dialog là một cửa sổ riêng.
 * Ô nhập và nút tiêu thụ cú chạm trước, nên chạm vào chúng không bị ảnh hưởng.
 */
fun Modifier.dismissKeyboardOnTapOutside(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    pointerInput(focusManager, keyboard) {
        detectTapGestures(onTap = {
            focusManager.clearFocus()
            keyboard?.hide()
        })
    }
}
