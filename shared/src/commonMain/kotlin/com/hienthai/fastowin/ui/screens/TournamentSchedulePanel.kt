package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.timeZoneDisplayLabel
import com.hienthai.fastowin.protocol.TournamentScheduleSnapshot
import com.hienthai.fastowin.state.*
import com.hienthai.fastowin.ui.theme.A1Palette

@Composable
internal fun TournamentSchedulePanel(
    schedule: TournamentScheduleSnapshot,
    now: Long,
    maxPlayers: Int,
    checkedInCount: Int? = null,
    compact: Boolean = false,
    showCountdown: Boolean = true
) {
    val stage = schedule.stageAt(now)
    val zone = remember(schedule.timeZoneId) { tournamentDisplayZone(schedule.timeZoneId) }
    // Thẻ nhẹ A1: giờ bắt đầu, hạn đăng ký/điểm danh và đếm ngược (chữ navy, đếm ngược vàng đậm).
    Box(Modifier.fillMaxWidth().testTag("tournament_schedule_panel").a1SoftCard()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(22.dp))
                Text(LocalLocalization.current.timeZoneDisplayLabel(zone.id), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
            Text(localized(TextKey.TournamentStartDeadline, "time" to tournamentLocalDateTime(schedule.startsAtEpochMillis, zone)),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            if (!compact) {
                Text(localized(TextKey.TournamentRegistrationDeadline, "time" to tournamentLocalDateTime(schedule.registrationClosesAtEpochMillis, zone)), color = A1Palette.Ink)
                Text(localized(TextKey.TournamentCheckInDeadline, "time" to tournamentLocalDateTime(schedule.checkInOpensAtEpochMillis, zone)), color = A1Palette.Ink)
            }
            if (showCountdown) Text(
                when (stage) {
                    TournamentScheduleStage.REGISTRATION -> localized(TextKey.TournamentCheckInCountdown,
                        "time" to tournamentCountdown(schedule.checkInOpensAtEpochMillis - now))
                    TournamentScheduleStage.CHECK_IN -> localized(TextKey.TournamentStartCountdown,
                        "time" to tournamentCountdown(schedule.startsAtEpochMillis - now))
                    TournamentScheduleStage.STARTING -> localized(TextKey.TournamentStarting)
                }, modifier = Modifier.testTag("tournament_countdown"), color = A1Palette.YellowDeep,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (now >= schedule.registrationClosesAtEpochMillis && showCountdown) {
                Text(localized(TextKey.TournamentRegistrationClosed), color = A1Palette.Muted)
            }
            checkedInCount?.let {
                Text(localized(TextKey.TournamentCheckInCount, "current" to it, "max" to maxPlayers),
                    modifier = Modifier.testTag("tournament_check_in_count"), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
            Text(localized(if (compact) TextKey.TournamentRefundRuleCompact else TextKey.TournamentRefundRule, "max" to maxPlayers),
                style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
        }
    }
}
