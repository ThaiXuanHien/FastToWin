package com.hienthai.fastowin.ui.screens

import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.CLAN_CREATION_GEM_COST
import com.hienthai.fastowin.protocol.CLAN_CREATION_GOLD_COST
import com.hienthai.fastowin.protocol.CLAN_CREATION_MIN_LEVEL
import com.hienthai.fastowin.protocol.ClanDonationCurrency
import com.hienthai.fastowin.protocol.ClanJoinRequestSnapshot
import com.hienthai.fastowin.ui.components.A1Badge
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeSegmentedControl
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.format.fullNumber
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField

/**
 * Thiết kế "Tạo bang hội": trang phủ trên nền trời, một thẻ gồm Tên bang (gợi ý giới hạn ký tự),
 * Mô tả bang, điều kiện cấp, rồi nút vàng "TẠO · 10.000 [vàng] · 100 [gem]".
 * Logo chọn sau khi tạo (menu ⋮ → Đổi logo bang), vì máy chủ chưa nhận logo lúc tạo.
 */
@Composable
fun CreateClanScreen(
    gold: Int,
    gems: Int,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
    playerLevel: Int = 1,
    /** Tạo kèm logo đã chọn và cờ "mở bước tải ảnh ngay sau khi tạo". */
    onCreateWithLogo: ((name: String, description: String, logoId: String?, uploadAfter: Boolean) -> Unit)? = null
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var logoId by remember { mutableStateOf("shield") }
    var uploadAfter by remember { mutableStateOf(false) }
    val levelOk = playerLevel >= CLAN_CREATION_MIN_LEVEL
    val affordable = gold >= CLAN_CREATION_GOLD_COST && gems >= CLAN_CREATION_GEM_COST
    val enabled = name.isNotBlank() && levelOk && affordable
    AccountFullScreen(localized(TextKey.CreateClanScreenTitle), onDismiss, "create_clan_dialog") {
        Column(Modifier.fillMaxWidth().a1Card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldTitle(localized(TextKey.ClanName))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                placeholder = localized(TextKey.ClanName),
                leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, tint = A1Palette.Muted) },
                singleLine = true,
                accessibilityLabel = localized(TextKey.ClanName),
                modifier = Modifier.fillMaxWidth().testTag("create_clan_name")
            )
            Text(localized(TextKey.ClanNameLimit, "max" to 32), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            Spacer(Modifier.size(2.dp))
            FieldTitle(localized(TextKey.ClanDescription))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(160) },
                placeholder = localized(TextKey.DefaultClanDescription),
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null, tint = A1Palette.Muted) },
                minLines = 2,
                maxLines = 4,
                accessibilityLabel = localized(TextKey.ClanDescription),
                modifier = Modifier.fillMaxWidth().testTag("create_clan_description")
            )
            if (onCreateWithLogo != null) {
                Spacer(Modifier.size(2.dp))
                FieldTitle(localized(TextKey.CreateClanChooseLogo))
                // Thiết kế: 4 khiên (logo khoá mờ kèm ổ khoá), rồi nút "Tải logo".
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.hienthai.fastowin.protocol.CLAN_LOGOS.take(4).forEach { logo ->
                        val unlocked = logo.requiredLevel <= 1
                        val selected = !uploadAfter && logoId == logo.id
                        Box(
                            Modifier
                                .size(width = 52.dp, height = 58.dp)
                                .then(if (selected) Modifier.border(3.dp, A1Palette.Blue2, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable(enabled = unlocked, role = Role.RadioButton) { logoId = logo.id; uploadAfter = false }
                                .padding(4.dp)
                                .testTag("create_clan_logo:${logo.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            ClanLogoMark(logo.id, Modifier.fillMaxSize().then(if (unlocked) Modifier else Modifier.alpha(0.4f)))
                            if (!unlocked) Icon(Icons.Rounded.Lock, contentDescription = null, tint = A1Palette.Ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                ArcadeActionButton(
                    label = localized(TextKey.CreateClanUploadLogo),
                    onClick = { uploadAfter = !uploadAfter },
                    style = if (uploadAfter) ArcadeActionStyle.PRIMARY else ArcadeActionStyle.OUTLINE,
                    icon = if (uploadAfter) Icons.Rounded.Check else Icons.Rounded.Upload,
                    compact = true,
                    modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).testTag("create_clan_upload_logo")
                )
                if (uploadAfter) Text(localized(TextKey.CreateClanUploadAfterHint), style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
            Text(
                localized(TextKey.ClanCreationLevelRequirement, "level" to CLAN_CREATION_MIN_LEVEL, "current" to playerLevel),
                modifier = Modifier.padding(top = 4.dp).testTag("create_clan_level_requirement"),
                color = if (levelOk) A1Palette.GreenText else A1Palette.RedText,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall
            )
            if (!affordable) {
                Text(
                    localized(TextKey.DonationBalance, "amount" to fullNumber(gold.toLong()), "currency" to localized(TextKey.Gold)) +
                        " · " + fullNumber(gems.toLong()) + " " + localized(TextKey.Gems),
                    modifier = Modifier.testTag("create_clan_cost"),
                    color = A1Palette.RedText,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.CreateClanCta),
            onClick = {
                if (onCreateWithLogo != null) onCreateWithLogo(name.trim(), description.trim(), logoId.takeUnless { uploadAfter }, uploadAfter)
                else onCreate(name.trim(), description.trim())
            },
            enabled = enabled,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("create_clan_submit")
        ) {
            val color = if (enabled) Color.White else A1Palette.Muted
            Text("${localized(TextKey.CreateClanCostCta)} · ${fullNumber(CLAN_CREATION_GOLD_COST.toLong())}",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            A1CoinIcon(22.dp)
            Text(" · ${fullNumber(CLAN_CREATION_GEM_COST.toLong())}", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            A1GemIcon(22.dp)
        }
    }
}

@Composable
private fun FieldTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
}

/**
 * Thiết kế "Quyên góp": bảng trượt "Quyên góp cho bang", chọn Vàng/Gem, các mức góp dạng ô,
 * dòng số dư (trái) và XP bang nhận (phải, tím), nút vàng "QUYÊN GÓP 5.000", ghi chú không hoàn tác.
 */
@Composable
fun ClanDonationSheet(
    gold: Int,
    gems: Int,
    isPending: Boolean,
    onConfirm: (ClanDonationCurrency, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var currency by remember { mutableStateOf(ClanDonationCurrency.GOLD) }
    var selectedIndex by remember(currency) { mutableStateOf(1) }
    val amounts = if (currency == ClanDonationCurrency.GOLD) listOf(500, 1_000, 5_000) else listOf(5, 10, 50)
    val amount = amounts[selectedIndex]
    val balance = if (currency == ClanDonationCurrency.GOLD) gold else gems
    val currencyLabel = localized(if (currency == ClanDonationCurrency.GOLD) TextKey.Gold else TextKey.Gems)
    val experience = if (currency == ClanDonationCurrency.GOLD) amount / 10 else amount * 10
    val canConfirm = !isPending && amount <= balance
    A1BottomSheet(
        title = localized(TextKey.DonateSheetTitle),
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("clan_donation_dialog")
    ) {
        Text(localized(TextKey.DonateSheetSubtitle), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            color = A1Palette.Muted)
        ArcadeSegmentedControl(
            labels = listOf(localized(TextKey.Gold), localized(TextKey.Gems)),
            selectedIndex = currency.ordinal,
            onSelected = { currency = ClanDonationCurrency.entries[it] },
            itemTestTag = { "donation_currency_${ClanDonationCurrency.entries[it].name.lowercase()}" }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            amounts.forEachIndexed { index, value ->
                val selected = index == selectedIndex
                val shape = RoundedCornerShape(16.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .background(if (selected) Color(0xFFEEF5FF) else Color.White, shape)
                        .border(2.dp, if (selected) A1Palette.Blue2 else A1Palette.SurfaceAlt2, shape)
                        .clickable(role = Role.RadioButton) { selectedIndex = index }
                        .testTag("donate_${currency.name.lowercase().removeSuffix("s")}_$value"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(fullNumber(value.toLong()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                        color = A1Palette.Ink)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(localized(TextKey.DonationBalance, "amount" to fullNumber(balance.toLong()), "currency" to currencyLabel),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                color = if (amount <= balance) A1Palette.Muted else A1Palette.RedText)
            Text(localized(TextKey.DonationClanGetsXp, "xp" to experience), style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Purple2)
        }
        ArcadeActionButton(
            label = localized(TextKey.DonateAmountCta, "amount" to fullNumber(amount.toLong())),
            onClick = { onConfirm(currency, amount) },
            enabled = canConfirm,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("confirm_clan_donation")
        )
        Text(localized(TextKey.DonationCannotUndo), modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted, textAlign = TextAlign.Center)
    }
}

/** Ô lối vào "Yêu cầu tham gia" ở trang bang (bang chủ): huy hiệu số đỏ, bấm mở màn duyệt. */
@Composable
internal fun ClanJoinRequestsEntry(count: Int, onClick: () -> Unit) {
    val badge = localized(TextKey.ClanJoinRequestsBadge, "count" to count)
    Row(
        Modifier
            .fillMaxWidth()
            .a1Card(border = A1Palette.Blue2)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = badge }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("clan_join_requests_entry"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            A1IconTile(Icons.Rounded.GroupAdd, A1Palette.Blue2)
            A1Badge(if (count > 99) "99+" else count.toString(), Modifier.align(Alignment.TopEnd).padding(start = 30.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(localized(TextKey.ClanJoinRequestsEntry), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            Text(localized(TextKey.ClanJoinRequestsEntryHint, "count" to count), style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = A1Palette.Line)
    }
}

/**
 * Thiết kế "Yêu cầu tham gia (2)": trang phủ, một thẻ danh sách; mỗi dòng avatar, tên, "1931 Elo · cấp 38",
 * nút ✓ xanh lá và ✕ trắng.
 */
@Composable
fun ClanJoinRequestsScreen(
    requests: List<ClanJoinRequestSnapshot>,
    onBack: () -> Unit,
    onRespond: (userId: String, approve: Boolean) -> Unit
) {
    AccountFullScreen(localized(TextKey.ClanJoinRequestsTitle, "count" to requests.size), onBack, "clan_join_requests_screen") {
        Column(Modifier.fillMaxWidth().a1Card().padding(vertical = 4.dp)) {
            if (requests.isEmpty()) {
                Text(localized(TextKey.ClanJoinRequestsEmpty), modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
            requests.forEachIndexed { index, request ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .a1DashedDivider(index < requests.lastIndex)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("clan_join_request:${request.userId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayerAvatar(request.displayName, request.avatarId, request.userId, request.frameId, size = 44.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(request.displayName, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (request.rating != null && request.level != null) {
                                localized(TextKey.ClanJoinRequestMeta, "elo" to request.rating, "level" to request.level)
                            } else localized(TextKey.PlayerCodeShort, "code" to request.playerCode),
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    ArcadeActionButton(
                        label = localized(TextKey.Approve),
                        onClick = { onRespond(request.userId, true) },
                        style = ArcadeActionStyle.SUCCESS,
                        compact = true,
                        modifier = Modifier.width(52.dp).testTag("clan_join_approve:${request.userId}")
                    ) { Icon(Icons.Rounded.Check, contentDescription = localized(TextKey.Approve), tint = Color.White, modifier = Modifier.size(26.dp)) }
                    ArcadeActionButton(
                        label = localized(TextKey.Decline),
                        onClick = { onRespond(request.userId, false) },
                        style = ArcadeActionStyle.OUTLINE,
                        compact = true,
                        modifier = Modifier.width(52.dp).testTag("clan_join_reject:${request.userId}")
                    ) { Icon(Icons.Rounded.Close, contentDescription = localized(TextKey.Decline), tint = A1Palette.Ink, modifier = Modifier.size(26.dp)) }
                }
            }
        }
    }
}
