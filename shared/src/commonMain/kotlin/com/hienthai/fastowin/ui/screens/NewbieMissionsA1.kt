package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.MissionClaimState
import com.hienthai.fastowin.protocol.NewbieMissionCodes
import com.hienthai.fastowin.protocol.NewbieMissionView
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.CrossedSwordsIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette

private data class NewbieLook(val icon: ImageVector, val tile: Color, val tint: Color, val title: TextKey, val description: TextKey, val go: TextKey)

private val YellowTileInk = Color(0xFF6A3300)

private fun newbieLook(code: String): NewbieLook? = when (code) {
    NewbieMissionCodes.AVATAR -> NewbieLook(Icons.Rounded.AccountCircle, A1Palette.Blue2, Color.White, TextKey.NewbieTitleAVATAR, TextKey.NewbieDescAVATAR, TextKey.NewbieGoChange)
    NewbieMissionCodes.FRIEND -> NewbieLook(Icons.Rounded.PersonAdd, A1Palette.Green2, Color.White, TextKey.NewbieTitleFRIEND, TextKey.NewbieDescFRIEND, TextKey.NewbieGoOpen)
    NewbieMissionCodes.INVITE -> NewbieLook(Icons.Rounded.GroupAdd, A1Palette.Blue2, Color.White, TextKey.NewbieTitleINVITE, TextKey.NewbieDescINVITE, TextKey.NewbieGoInvite)
    NewbieMissionCodes.CHALLENGE -> NewbieLook(CrossedSwordsIcon, A1Palette.Purple2, Color.White, TextKey.NewbieTitleCHALLENGE, TextKey.NewbieDescCHALLENGE, TextKey.NewbieGoOpen)
    NewbieMissionCodes.RANKED -> NewbieLook(Icons.Rounded.MilitaryTech, A1Palette.Yellow2, YellowTileInk, TextKey.NewbieTitleRANKED, TextKey.NewbieDescRANKED, TextKey.NewbieGoPlay)
    NewbieMissionCodes.CLAN -> NewbieLook(Icons.Rounded.Shield, A1Palette.Green2, Color.White, TextKey.NewbieTitleCLAN, TextKey.NewbieDescCLAN, TextKey.NewbieGoOpen)
    NewbieMissionCodes.WHEEL -> NewbieLook(Icons.Rounded.Cyclone, A1Palette.Red2, Color.White, TextKey.NewbieTitleWHEEL, TextKey.NewbieDescWHEEL, TextKey.NewbieGoSpin)
    NewbieMissionCodes.WHEEL_50 -> NewbieLook(Icons.Rounded.Autorenew, A1Palette.Red2, Color.White, TextKey.NewbieTitleWHEEL_50, TextKey.NewbieDescWHEEL_50, TextKey.NewbieGoSpin)
    NewbieMissionCodes.DONATE -> NewbieLook(Icons.Rounded.VolunteerActivism, A1Palette.Yellow2, YellowTileInk, TextKey.NewbieTitleDONATE, TextKey.NewbieDescDONATE, TextKey.NewbieGoOpen)
    NewbieMissionCodes.PURCHASE -> NewbieLook(Icons.Rounded.Diamond, A1Palette.Purple2, Color.White, TextKey.NewbieTitlePURCHASE, TextKey.NewbieDescPURCHASE, TextKey.NewbieGoTopUp)
    else -> null
}

/** Danh sách mà app hiện được (bỏ mã server mới hơn app). */
internal fun List<NewbieMissionView>.known(): List<NewbieMissionView> = filter { newbieLook(it.code) != null }

/**
 * Tab "Tân thủ" (#195): thẻ đầu "Làm quen Fast To Win" + tiến độ x/N, rồi một thẻ chứa từng dòng nhiệm vụ
 * (ô icon màu, tên, điều kiện, thưởng; nút xanh "Nhận" khi xong, nút trắng đi tới chỗ làm, dấu ✓ khi đã nhận).
 */
@Composable
internal fun A1NewbieMissions(
    items: List<NewbieMissionView>,
    pendingIds: Set<String>,
    itemErrors: Map<String, String>,
    onClaim: (String) -> Unit,
    onAction: ((String) -> Unit)?
) {
    val visible = items.known()
    val done = visible.count { it.state != MissionClaimState.IN_PROGRESS }
    Column(Modifier.fillMaxWidth().a1Card().padding(16.dp).testTag("newbie_header"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A1IconTile(Icons.Rounded.RocketLaunch, A1Palette.Yellow2, YellowTileInk)
            Column(Modifier.weight(1f)) {
                Text(localized(TextKey.NewbieHeaderTitle), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = A1Palette.Ink, modifier = Modifier.semantics { heading() })
                Text(localized(TextKey.NewbieHeaderBody), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A1ProgressBar(if (visible.isEmpty()) 0f else done.toFloat() / visible.size, listOf(A1Palette.Green1, A1Palette.Green2), modifier = Modifier.weight(1f), height = 14.dp)
            Text("$done/${visible.size}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Muted)
        }
    }
    Column(Modifier.fillMaxWidth().a1Card().padding(vertical = 4.dp).testTag("newbie_list")) {
        visible.forEachIndexed { index, mission ->
            NewbieRow(mission, index < visible.lastIndex, "newbie:${mission.code}" in pendingIds, itemErrors["newbie:${mission.code}"] != null, { onClaim(mission.code) }, onAction?.let { { it(mission.code) } })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewbieRow(mission: NewbieMissionView, showDivider: Boolean, pending: Boolean, hasError: Boolean, onClaim: () -> Unit, onAction: (() -> Unit)?) {
    val look = newbieLook(mission.code) ?: return
    val claimed = mission.state == MissionClaimState.CLAIMED
    val claimable = mission.state == MissionClaimState.CLAIMABLE
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).a1DashedDivider(showDivider).padding(horizontal = 14.dp, vertical = 12.dp).testTag("newbie_mission:${mission.code}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        A1IconTile(look.icon, if (claimed) look.tile.desaturated() else look.tile, look.tint, modifier = Modifier.alpha(if (claimed) 0.7f else 1f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val textAlpha = if (claimed) 0.6f else 1f
            Text(localized(look.title), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp, lineHeight = 18.5.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, modifier = Modifier.alpha(textAlpha))
            Text(localized(look.description), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.5.sp, letterSpacing = 0.sp), fontWeight = FontWeight.Medium, color = A1Palette.Muted, modifier = Modifier.alpha(textAlpha))
            if (mission.target > 1 && !claimed) {
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    A1ProgressBar((mission.progress.toFloat() / mission.target).coerceIn(0f, 1f),
                        if (claimable) listOf(A1Palette.Green1, A1Palette.Green2) else listOf(A1Palette.Yellow1, A1Palette.Yellow2),
                        modifier = Modifier.weight(1f), height = 10.dp)
                    Text("${mission.progress}/${mission.target}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Muted)
                }
            }
            FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                if (mission.reward.gold > 0) SmallReward({ A1CoinIcon(size = 20.dp) }, "+${mission.reward.gold}")
                if (mission.reward.gems > 0) SmallReward({ A1GemIcon(size = 18.dp) }, "+${mission.reward.gems}")
                if (mission.reward.xp > 0) SmallReward({ Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(22.dp)) }, "+${mission.reward.xp} XP")
            }
        }
        when {
            claimed -> {
                val label = localized(TextKey.Claimed)
                Box(
                    Modifier.size(34.dp).background(ClaimedBadge, RoundedCornerShape(12.dp)).semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            claimable -> ArcadeActionButton(
                label = localized(when { pending -> TextKey.Claiming; hasError -> TextKey.Retry; else -> TextKey.NewbieClaim }),
                onClick = onClaim,
                enabled = !pending,
                style = ArcadeActionStyle.SUCCESS,
                compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("claim_newbie:${mission.code}")
            )
            onAction != null -> ArcadeActionButton(
                label = localized(look.go),
                onClick = onAction,
                style = ArcadeActionStyle.OUTLINE,
                compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("go_newbie:${mission.code}")
            )
        }
    }
}

/** Nền ô "Đã nhận" (design .clm #4f6f96). */
private val ClaimedBadge = Color(0xFF4F6F96)

/** Icon nhiệm vụ đã nhận: bớt màu như filter grayscale(.6) của design. */
private fun Color.desaturated(amount: Float = 0.6f): Color {
    val gray = 0.299f * red + 0.587f * green + 0.114f * blue
    return Color(red + (gray - red) * amount, green + (gray - green) * amount, blue + (gray - blue) * amount, alpha)
}

@Composable
private fun SmallReward(icon: @Composable () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        icon()
        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 18.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
    }
}
