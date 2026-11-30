package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * [required] (APP-02) is shown when the server rejects this app version: it cannot be
 * dismissed, because nothing online works until the player updates.
 *
 * Thiết kế A1 "Cập nhật game": ô tên lửa xanh nhô lên, "Sẵn sàng tăng tốc?", mô tả, dòng giữ tiến trình,
 * nút vàng CẬP NHẬT NGAY và nút trắng "Để sau".
 */
@Composable
fun UpdateAvailableDialog(
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    required: Boolean = false
) {
    ArcadeDialog(
        title = localized(TextKey.UpdateHeroQuestion),
        subtitle = localized(if (required) TextKey.ServerProtocolMismatch else TextKey.UpdateDescription),
        onDismissRequest = if (required) ({}) else onDismiss,
        heroIcon = Icons.Rounded.RocketLaunch,
        heroTone = A1HeroTone.BLUE,
        modifier = Modifier.testTag("app_update_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                localized(TextKey.UpdateProgressPreserved),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = A1Palette.Muted,
                textAlign = TextAlign.Center
            )
            ArcadeActionButton(
                label = localized(TextKey.UpdateNow),
                onClick = onUpdate,
                modifier = Modifier.fillMaxWidth().testTag("app_update_now"),
                style = ArcadeActionStyle.GOLD,
                large = true
            )
            if (!required) ArcadeActionButton(
                label = localized(TextKey.LaterSentence),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().testTag("app_update_later"),
                style = ArcadeActionStyle.OUTLINE
            )
        }
    }
}
