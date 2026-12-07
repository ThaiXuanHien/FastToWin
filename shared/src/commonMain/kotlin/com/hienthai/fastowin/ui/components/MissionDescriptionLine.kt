package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.missionDescription
import com.hienthai.fastowin.protocol.MissionInstanceView
import com.hienthai.fastowin.ui.theme.A1Palette

/** Dòng mô tả ⓘ luôn hiện dưới tiêu đề nhiệm vụ (#196), chữ 13sp màu muted. */
@Composable
fun MissionDescriptionLine(mission: MissionInstanceView, modifier: Modifier = Modifier) {
    Row(
        modifier.testTag("mission_description:${mission.instanceId}"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFF6A8BB5), modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Text(
            LocalLocalization.current.missionDescription(mission),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp),  // design: 500 13px/1.45, không giãn chữ
            fontWeight = FontWeight.Medium,
            color = A1Palette.Muted
        )
    }
}
