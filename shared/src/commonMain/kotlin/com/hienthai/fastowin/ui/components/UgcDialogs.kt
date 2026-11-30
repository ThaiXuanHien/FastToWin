package com.hienthai.fastowin.ui.components

import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.hienthai.fastowin.ui.theme.A1Palette
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.*
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.*
import kotlinx.coroutines.launch

data class UgcTarget(val type: UgcTargetType, val id: String?, val label: String)
private data class UgcActions(val selfId: String?, val report: (UgcTarget) -> Unit)
private val LocalUgcActions = staticCompositionLocalOf<UgcActions?> { null }

/** Supplies report actions without coupling content layouts to the socket/controller lifecycle. */
@Composable
fun ProvideUgcReportActions(currentPlayerId: String?, onReport: (UgcTarget) -> Unit,
    content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalUgcActions provides UgcActions(currentPlayerId, onReport), content = content)
}

@Composable
fun UgcSafetyProvider(serverUrl: String, revision: Long, controller: GameController,
    isGuest: Boolean, currentPlayerId: String?, suppressedAvatarIds: Set<String> = emptySet(),
    invalidatedAvatarIds: Set<String> = emptySet(), connected: Boolean = true,
    collectionOpen: Boolean = false, content: @Composable () -> Unit) {
    val state by controller.ugc.state.collectAsState()
    val scope = rememberCoroutineScope()
    var blockTarget by remember(currentPlayerId) { mutableStateOf<UgcReportDraft?>(null) }
    LaunchedEffect(state.report?.request?.requestId, state.report?.pending) {
        if (state.report?.pending == true) {
            kotlinx.coroutines.delay(15_000)
            state.report?.request?.requestId?.let(controller.ugc::reportTimedOut)
        }
    }
    LaunchedEffect(state.termsPending) {
        if (state.termsPending) { kotlinx.coroutines.delay(15_000); controller.ugc.termsTimedOut() }
    }
    ProvideUgcReportActions(currentPlayerId, { target ->
        target.id?.let { controller.ugc.openReport(target.type, it, target.label) }
    }) {
        AvatarImageProvider(serverUrl, revision, suppressedAvatarIds, invalidatedAvatarIds, connected, collectionOpen, content)
        state.report?.let { draft ->
            UgcReportDialog(draft,
                onEdit = { reason, note, type -> controller.ugc.editReport(reason, note, type) },
                onSubmit = { scope.launch { controller.ugc.submitReport() } },
                onDismiss = controller.ugc::dismissReport,
                onBlock = if (!isGuest && draft.targetType in playerTypes) ({ blockTarget = draft }) else null)
        }
        if (state.showTerms) ContentTermsDialog(state, controller.ugc::checkTerms,
            { scope.launch { controller.ugc.acceptTerms() } },
            { scope.launch { controller.ugc.retryTerms() } }, controller::dismissContentTerms)
        blockTarget?.let { target ->
            UgcBlockConfirmationDialog(target.targetLabel,
                onBlock = {
                    controller.blockPlayer(target.targetId)
                    blockTarget = null
                },
                onDismiss = { blockTarget = null })
        }
    }
}

@Composable
fun UgcBlockConfirmationDialog(targetLabel: String, onBlock: () -> Unit, onDismiss: () -> Unit) {
    A1BlockConfirmDialog(
        title = localized(TextKey.BlockPlayerTitle, "player" to targetLabel),
        description = localized(TextKey.BlockFriendDescription, "player" to targetLabel),
        onBlock = onBlock,
        onDismiss = onDismiss
    )
}

/** Xác nhận chặn (A1): ô icon đỏ nhô lên, nút đỏ CHẶN và nút trắng Huỷ. */
@Composable
fun A1BlockConfirmDialog(title: String, description: String, onBlock: () -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier, confirmTag: String = "confirm_block") {
    ArcadeDialog(title, onDismiss, subtitle = description, heroIcon = Icons.Rounded.Block, heroTone = A1HeroTone.RED,
        modifier = modifier) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadeActionButton(localized(TextKey.Block), onBlock, style = ArcadeActionStyle.DANGER, large = true,
                modifier = Modifier.fillMaxWidth().testTag(confirmTag))
            ArcadeActionButton(localized(TextKey.Cancel), onDismiss, style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth())
        }
    }
}

private val playerTypes = setOf(UgcTargetType.PLAYER_PROFILE, UgcTargetType.PLAYER_AVATAR)

/** Lets lazy containers omit the entire item when its report control is unavailable. */
@Composable
fun canReportUgcTarget(type: UgcTargetType, id: String?): Boolean {
    val actions = LocalUgcActions.current ?: return false
    return !id.isNullOrBlank() && !(type in playerTypes && id == actions.selfId)
}

/** Opens player reports from the friend actions menu with the shared target guards. */
@Composable
fun UgcReportMenuItem(type: UgcTargetType, id: String?, label: String, onDismissMenu: () -> Unit) {
    val actions = LocalUgcActions.current ?: return
    if (!canReportUgcTarget(type, id)) return
    DropdownMenuItem(
        text = { Text(localized(if (type == UgcTargetType.CLAN) TextKey.UgcReportClan else TextKey.UgcReportPlayer)) },
        leadingIcon = { Icon(Icons.Rounded.Report, contentDescription = null) },
        onClick = { onDismissMenu(); actions.report(UgcTarget(type, id, label)) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("report:${type.name}:$id")
    )
}

/** A report opener for [type]/[id], or null when reporting is unavailable (signed out, own content). */
@Composable
fun rememberUgcReport(type: UgcTargetType, id: String?, label: String): (() -> Unit)? {
    val actions = LocalUgcActions.current ?: return null
    if (!canReportUgcTarget(type, id)) return null
    return { actions.report(UgcTarget(type, id, label)) }
}

@Composable
fun UgcClanReportAction(id: String, label: String, modifier: Modifier = Modifier) {
    val actions = LocalUgcActions.current ?: return
    if (!canReportUgcTarget(UgcTargetType.CLAN, id)) return
    ArcadeActionButton(
        label = localized(TextKey.UgcReportClan),
        onClick = { actions.report(UgcTarget(UgcTargetType.CLAN, id, label)) },
        icon = Icons.Rounded.Report,
        style = ArcadeActionStyle.OUTLINE,
        modifier = modifier.testTag("report:CLAN:$id")
    )
}

/**
 * Đồng ý quy tắc nội dung (thiết kế A1 "Quy tắc nội dung cộng đồng"): ô icon tài liệu nhô lên, tiêu đề căn giữa,
 * mô tả, nhãn phiên bản, nút viền "Đọc Điều khoản sử dụng", ô tích kiểu A1, nút vàng ĐỒNG Ý VÀ TIẾP TỤC và nút Huỷ.
 */
@Composable
fun ContentTermsDialog(state: UgcState, onChecked: (Boolean) -> Unit, onAccept: () -> Unit,
    onRetry: () -> Unit, onDismiss: () -> Unit, dismissWhileSubmitting: Boolean = true) {
    val dismissEnabled = dismissWhileSubmitting || !state.termsPending || !state.termsChecked
    val dismiss = { if (dismissEnabled) onDismiss() }
    val uri = LocalUriHandler.current
    val language = LocalLocalization.current.language
    ArcadeDialog(
        localized(TextKey.UgcTermsTitle), dismiss, scrollableContent = true,
        subtitle = localized(TextKey.UgcTermsDescription),
        heroIcon = Icons.Rounded.Gavel,
        heroTone = A1HeroTone.BLUE,
        modifier = Modifier.testTag("ugc_terms_dialog")
    ) {
        state.terms?.let { A1Tag(localized(TextKey.UgcTermsVersion, "version" to it.requiredVersion), A1TagTone.BLUE) }
        ArcadeActionButton(
            label = localized(TextKey.UgcTermsRead),
            onClick = { uri.openUri(contentTermsLegalUrl(language)) },
            style = ArcadeActionStyle.OUTLINE,
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            compact = true,
            modifier = Modifier.fillMaxWidth().testTag("ugc_terms_read")
        )
        val checkShape = RoundedCornerShape(16.dp)
        val checkEnabled = !state.termsPending && state.terms != null
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(if (state.termsChecked) Color(0xFFEEF5FF) else Color.White, checkShape)
                .border(2.dp, if (state.termsChecked) A1Palette.Blue2 else A1Palette.SurfaceAlt2, checkShape)
                .clip(checkShape)
                .toggleable(state.termsChecked, enabled = checkEnabled, role = Role.Checkbox, onValueChange = onChecked)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("ugc_terms_checkbox"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Ô tích A1: vuông bo góc viền navy, tích trắng trên nền xanh khi đã chọn.
            Box(
                Modifier
                    .size(26.dp)
                    .background(if (state.termsChecked) A1Palette.Blue2 else Color.White, RoundedCornerShape(8.dp))
                    .border(3.dp, A1Palette.Line, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (state.termsChecked) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(localized(TextKey.UgcTermsAgreement), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, color = if (checkEnabled) A1Palette.Ink else A1Palette.Muted)
        }
        if (state.termsPending) LinearProgressIndicator(Modifier.fillMaxWidth(), color = A1Palette.Blue2)
        state.termsError?.let {
            Text(localized(if (it == "CONNECTION_FAILED") TextKey.UgcConnectionInterrupted else TextKey.UgcTermsFailed),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = A1Palette.RedText,
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            ArcadeActionButton(localized(TextKey.Retry), onRetry, style = ArcadeActionStyle.OUTLINE, compact = true,
                enabled = !state.termsPending, modifier = Modifier.fillMaxWidth())
        }
        ArcadeActionButton(localized(TextKey.UgcTermsAccept), onAccept,
            enabled = state.termsChecked && state.terms != null && !state.termsPending && state.termsError == null,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("ugc_terms_accept"), style = ArcadeActionStyle.GOLD)
        ArcadeActionButton(localized(TextKey.Cancel), dismiss, style = ArcadeActionStyle.OUTLINE, enabled = dismissEnabled,
            modifier = Modifier.fillMaxWidth().testTag("ugc_terms_cancel"))
    }
}

fun contentTermsLegalUrl(language: AppLanguage): String =
    com.hienthai.fastowin.platform.PublicEndpoints.legalUrl("terms", language)

/**
 * Báo cáo nội dung (thiết kế A1 "Báo cáo tin nhắn" / "Báo cáo bang"): bảng trượt, chọn lý do bằng danh sách
 * radio, ghi chú tuỳ chọn, nút đỏ GỬI BÁO CÁO cố định ở đáy. Sau khi gửi xong thì hiện mã tiếp nhận.
 */
@Composable
fun UgcReportDialog(draft: UgcReportDraft,
    onEdit: (UgcReportReason, String, UgcTargetType) -> Unit, onSubmit: () -> Unit,
    onDismiss: () -> Unit, onBlock: (() -> Unit)? = null) {
    val frozen = draft.request != null || draft.pending || draft.receipt != null
    val title = when (draft.targetType) {
        UgcTargetType.CLAN, UgcTargetType.CLAN_LOGO -> localized(TextKey.UgcReportClanTitle, "clan" to draft.targetLabel)
        UgcTargetType.CLAN_MESSAGE -> localized(TextKey.UgcReportMessageTitle)
        UgcTargetType.PLAYER_PROFILE, UgcTargetType.PLAYER_AVATAR -> localized(TextKey.UgcReportPlayerTitle, "player" to draft.targetLabel)
        else -> localized(TextKey.UgcReportTitle)
    }
    A1BottomSheet(
        title = title,
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ugc_report_dialog"),
        footer = {
            if (draft.receipt == null) {
                ArcadeActionButton(localized(when {
                    draft.pending -> TextKey.UgcReportSending
                    draft.request != null -> TextKey.UgcReportRetry
                    else -> TextKey.UgcReportSend
                }), onSubmit, enabled = !draft.pending, large = true,
                    modifier = Modifier.fillMaxWidth().testTag("ugc_report_submit"), style = ArcadeActionStyle.DANGER)
                onBlock?.let {
                    ArcadeActionButton(localized(TextKey.BlockPlayerAction, "player" to draft.targetLabel), it,
                        style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth().testTag("ugc_report_block"))
                }
            } else {
                ArcadeActionButton(localized(TextKey.Close), onDismiss, style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth().testTag("ugc_report_close"))
            }
        }
    ) {
        if (draft.receipt != null) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = A1Palette.Green2,
                    modifier = Modifier.size(48.dp))
                Text(localized(TextKey.UgcReportReceived), style = MaterialTheme.typography.titleMedium,
                    color = A1Palette.Ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(localized(TextKey.UgcReportReceipt, "id" to draft.receipt.reportId),
                    style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
            }
        } else {
            Text(localized(TextKey.UgcReportDescription), style = MaterialTheme.typography.bodyMedium, color = A1Palette.Muted)
            if (draft.targetType in playerTypes) ArcadeSegmentedControl(
                labels = listOf(localized(TextKey.UgcPlayerProfile), localized(TextKey.UgcPlayerAvatar)),
                selectedIndex = if (draft.targetType == UgcTargetType.PLAYER_AVATAR) 1 else 0,
                onSelected = { onEdit(draft.reason, draft.note, if (it == 1) UgcTargetType.PLAYER_AVATAR else UgcTargetType.PLAYER_PROFILE) },
                enabled = { !frozen }, modifier = Modifier.fillMaxWidth(),
                itemTestTag = { if (it == 1) "ugc_report_avatar" else "ugc_report_nickname" })
            Column(Modifier.fillMaxWidth().testTag("ugc_report_reasons"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UgcReportReason.entries.forEach { reason ->
                    ReportReasonOption(
                        label = localized(reason.labelKey()),
                        selected = reason == draft.reason,
                        enabled = !frozen,
                        onClick = { onEdit(reason, draft.note, draft.targetType) },
                        modifier = Modifier.testTag("ugc_report_reason:${reason.name}")
                    )
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppOutlinedTextField(draft.note, { onEdit(draft.reason, it, draft.targetType) },
                    label = localized(TextKey.UgcReportNote), enabled = !frozen, minLines = 2, maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("ugc_report_note"))
                // Số ký tự nằm ngoài ô nhập, góc phải bên dưới.
                Text("${draft.note.length}/500", modifier = Modifier.fillMaxWidth().testTag("ugc_report_note_count"),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    color = A1Palette.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            if (draft.pending) LinearProgressIndicator(Modifier.fillMaxWidth(), color = A1Palette.Blue2)
            draft.error?.let { code ->
                Text(localized(when (code) {
                    "RATE_LIMITED", "REPORT_RATE_LIMITED" -> TextKey.UgcReportRateLimit
                    "TARGET_NOT_FOUND", "CONTENT_NOT_FOUND" -> TextKey.UgcReportUnavailable
                    else -> TextKey.UgcReportFailed
                }), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = A1Palette.RedText,
                    fontWeight = FontWeight.SemiBold)
                Text(localized(TextKey.UgcReportFrozen), style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
            }
        }
    }
}

/** Một lựa chọn lý do (".opt" của thiết kế): viền nhạt, chọn thì viền xanh nền xanh nhạt, chấm radio. */
@Composable
private fun ReportReasonOption(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (selected) Color(0xFFEEF5FF) else Color.White, shape)
            .border(2.dp, if (selected) A1Palette.Blue2 else A1Palette.SurfaceAlt2, shape)
            .clip(shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(22.dp)
                .border(3.dp, A1Palette.Line, CircleShape)
                .padding(5.dp)
                .background(if (selected) A1Palette.Blue2 else Color.Transparent, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            color = if (enabled) A1Palette.Ink else A1Palette.Muted)
    }
}

private fun UgcTargetType.labelKey(): TextKey = when (this) {
    UgcTargetType.PLAYER_PROFILE -> TextKey.UgcPlayerProfile
    UgcTargetType.PLAYER_AVATAR -> TextKey.UgcPlayerAvatar
    UgcTargetType.CLAN -> TextKey.UgcClan
    UgcTargetType.ROOM -> TextKey.UgcRoom
    UgcTargetType.TOURNAMENT -> TextKey.UgcTournament
    UgcTargetType.CLAN_LOGO -> TextKey.UgcClanLogo
    UgcTargetType.CLAN_MESSAGE -> TextKey.UgcClanMessage
}
private fun UgcReportReason.labelKey(): TextKey = when (this) {
    UgcReportReason.HARASSMENT -> TextKey.UgcHarassment
    UgcReportReason.HATE -> TextKey.UgcHate
    UgcReportReason.SEXUAL_CONTENT -> TextKey.UgcSexualContent
    UgcReportReason.VIOLENCE -> TextKey.UgcViolence
    UgcReportReason.SPAM -> TextKey.UgcSpam
    UgcReportReason.PERSONAL_INFORMATION -> TextKey.UgcPersonalInformation
    UgcReportReason.OTHER -> TextKey.UgcOther
}
