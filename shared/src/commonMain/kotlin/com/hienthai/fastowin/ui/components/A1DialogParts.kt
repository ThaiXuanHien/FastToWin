package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.ui.theme.A1Palette

/** Màu ô biểu tượng trong danh sách thao tác (".ico.b/.g/.y/.r/.p"). */
enum class A1IconTone(val background: Color, val tint: Color) {
    BLUE(A1Palette.Blue2, Color.White),
    GREEN(A1Palette.Green2, Color.White),
    YELLOW(A1Palette.Yellow2, Color(0xFF6A3300)),
    RED(A1Palette.Red2, Color.White),
    PURPLE(A1Palette.Purple2, Color.White)
}

/** Khung danh sách thao tác trong bảng trượt (".card.soft.list"): viền navy 2dp, bo 18dp, các dòng cách bằng nét đứt. */
@Composable
fun A1ActionList(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(18.dp))
            .border(2.dp, A1Palette.Line, RoundedCornerShape(18.dp))
    ) { content() }
}

/**
 * Một dòng thao tác (".li"): ô biểu tượng màu 40dp, tên (đỏ khi nguy hiểm), mô tả nhỏ tuỳ chọn, mũi tên phải.
 * [showDivider] vẽ nét đứt phía trên (từ dòng thứ hai trở đi).
 */
@Composable
fun A1ActionListItem(
    icon: ImageVector,
    tone: A1IconTone,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    showDivider: Boolean = true
) {
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .then(if (showDivider) Modifier.drawBehind {
                val y = 1.dp.toPx()
                val dash = 6.dp.toPx()
                var x = 16.dp.toPx()
                while (x < size.width - 16.dp.toPx()) {
                    drawLine(A1Palette.SurfaceAlt2, Offset(x, y), Offset((x + dash).coerceAtMost(size.width - 16.dp.toPx()), y), strokeWidth = 2.dp.toPx())
                    x += dash + 4.dp.toPx()
                }
            } else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(tone.background, RoundedCornerShape(12.dp))
                .border(2.dp, A1Palette.Line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tone.tint, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = if (danger) A1Palette.RedText else A1Palette.Ink
            )
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = A1Palette.Muted)
            }
        }
        if (showChevron) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = A1Palette.Muted, modifier = Modifier.size(24.dp))
    }
}

/** Đầu bảng trượt người chơi: ảnh đại diện, tên lớn và dòng phụ (Elo, bang, trạng thái). */
@Composable
fun A1SheetPlayerHeader(avatar: @Composable () -> Unit, name: String, subtitle: String?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        avatar()
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = A1Palette.Ink, maxLines = 1)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
        }
    }
}

/** Ô phần thưởng trong hộp thoại ("+200" dưới biểu tượng), thẻ nhẹ viền navy. */
@Composable
fun A1RewardTile(icon: @Composable () -> Unit, amount: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(min = 84.dp)
            .a1Card(radius = 18.dp, depth = 3.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Text(text = amount, style = MaterialTheme.typography.headlineSmall, color = A1Palette.Ink)
    }
}

/** Nút trắng chữ đỏ (".btn.w" màu #b3202b) cho thao tác huỷ/rời: Rời trận, Rời bang… */
@Composable
fun A1DangerOutlineButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    ArcadeActionButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ArcadeActionStyle.OUTLINE,
        content = {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) A1Palette.RedText else A1Palette.Muted
            )
        }
    )
}

/**
 * Menu bật lên A1 (menu giữ lâu tin nhắn trong bảng "Chat bang"): thẻ trắng viền navy 3dp, bo 18dp,
 * mỗi dòng có biểu tượng màu và chữ đậm. Dùng cho mọi nút ⋮ để các menu cùng một kiểu.
 */
@Composable
fun A1PopoverMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 200.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(3.dp, A1Palette.Line),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        content = content
    )
}

/** Một dòng trong [A1PopoverMenu]: biểu tượng màu, chữ đậm (đỏ khi là thao tác nguy hiểm). */
@Composable
fun A1PopoverMenuItem(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = A1Palette.Blue2,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    androidx.compose.material3.DropdownMenuItem(
        text = {
            Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                color = if (danger) A1Palette.RedText else A1Palette.Ink)
        },
        leadingIcon = { Icon(icon, contentDescription = null, tint = if (danger) A1Palette.Red2 else iconTint, modifier = Modifier.size(22.dp)) },
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp)
    )
}
