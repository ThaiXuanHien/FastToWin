package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.MAX_PROFILE_DISPLAY_NAME_LENGTH
import com.hienthai.fastowin.protocol.MODERATED_AVATAR_ID
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1FieldLabel
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField

/**
 * Trang "Chỉnh sửa hồ sơ" (thiết kế A1, bảng "Chỉnh sửa hồ sơ"): ảnh đại diện lớn trong khung, nút
 * "Tải ảnh lên" xanh và "Đổi khung" trắng; thẻ Biệt danh + Danh hiệu hiển thị; nút vàng LƯU THAY ĐỔI.
 * Khung và danh hiệu được trang bị ngay khi chọn trong bảng; biệt danh và ảnh lưu bằng nút LƯU.
 */
@Composable
internal fun ProfileEditContent(
    profile: PlayerProfileSnapshot,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    avatarPreview: ImageBitmap?,
    isPreparingAvatar: Boolean,
    isSaving: Boolean,
    canSave: Boolean,
    equippingCosmeticId: String?,
    onPickAvatar: @Composable (content: @Composable (onClick: () -> Unit) -> Unit) -> Unit,
    onEquipCosmetics: (frameId: String, titleId: String) -> Unit,
    onSave: () -> Unit
) {
    val cosmetics = profile.progression.cosmetics
    val equippedFrame = cosmetics.firstOrNull { it.type == CosmeticType.FRAME && it.equipped }
    val equippedTitle = cosmetics.firstOrNull { it.type == CosmeticType.TITLE && it.equipped }
    val frameId = equippedFrame?.id ?: "frame_default"
    val titleId = equippedTitle?.id ?: "title_rookie"
    var picker by remember { mutableStateOf<CosmeticType?>(null) }

    Column(
        Modifier.fillMaxWidth().a1Card().padding(20.dp).testTag("profile_edit_avatar_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlayerAvatar(
            displayName = displayName.ifBlank { profile.displayName },
            avatarId = if (profile.avatarId == MODERATED_AVATAR_ID) null else profile.avatarId,
            userId = profile.userId,
            frameId = frameId,
            size = 150.dp,
            previewBitmap = avatarPreview,
            modifier = Modifier.testTag(if (avatarPreview != null) "profile_avatar_preview" else "profile_edit_avatar")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            onPickAvatar { onClick ->
                ArcadeActionButton(
                    label = localized(if (isPreparingAvatar) TextKey.Processing else TextKey.UploadImage),
                    onClick = onClick,
                    icon = Icons.Rounded.PhotoCamera,
                    style = ArcadeActionStyle.PRIMARY,
                    compact = true,
                    enabled = !isSaving,
                    modifier = Modifier.width(IntrinsicSize.Max).testTag("profile_avatar_picker")
                )
            }
            ArcadeActionButton(
                label = localized(TextKey.ChangeFrame),
                onClick = { picker = CosmeticType.FRAME },
                style = ArcadeActionStyle.OUTLINE,
                compact = true,
                enabled = !isSaving,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("profile_change_frame")
            )
        }
    }

    Column(
        Modifier.fillMaxWidth().a1Card().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = displayName,
            onValueChange = { if (it.length <= MAX_PROFILE_DISPLAY_NAME_LENGTH) onDisplayNameChange(it) },
            label = localized(TextKey.Nickname),
            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null, tint = A1Palette.Ink) },
            singleLine = true,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().testTag("profile_display_name")
        )
        // Dòng gợi ý nằm dưới ô (".help" của thiết kế), không nằm trong khung ô nhập.
        Text(
            localized(TextKey.NicknameLengthHint, "count" to displayName.length, "max" to MAX_PROFILE_DISPLAY_NAME_LENGTH),
            style = MaterialTheme.typography.bodySmall,
            color = A1Palette.Muted,
            modifier = Modifier.offset(y = (-8).dp).testTag("profile_display_name_hint")
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            A1FieldLabel(localized(TextKey.DisplayTitle))
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(androidx.compose.ui.graphics.Color.White, shape)
                    .border(3.dp, A1Palette.Line, shape)
                    .clickable(enabled = !isSaving, role = Role.DropdownList) { picker = CosmeticType.TITLE }
                    .padding(horizontal = 16.dp)
                    .testTag("profile_title_picker"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = A1Palette.Purple2)
                Text(
                    equippedTitle?.localizedName() ?: localized(TextKey.Rookie),
                    style = MaterialTheme.typography.bodyLarge,
                    color = A1Palette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = A1Palette.Ink)
            }
        }
    }

    ArcadeActionButton(
        label = localized(
            when {
                isSaving -> TextKey.Saving
                isPreparingAvatar -> TextKey.Processing
                else -> TextKey.SaveChanges
            }
        ),
        onClick = onSave,
        enabled = canSave,
        style = ArcadeActionStyle.GOLD,
        large = true,
        modifier = Modifier.fillMaxWidth().testTag("profile_save")
    )

    when (picker) {
        CosmeticType.FRAME -> CosmeticPickerSheet(
            title = localized(TextKey.ChooseFrame),
            items = cosmetics.filter { it.type == CosmeticType.FRAME },
            equippingId = equippingCosmeticId,
            onDismiss = { picker = null },
            onPick = { onEquipCosmetics(it.id, titleId); picker = null },
            leading = { frame ->
                PlayerAvatar(
                    displayName = profile.displayName,
                    avatarId = if (profile.avatarId == MODERATED_AVATAR_ID) null else profile.avatarId,
                    userId = profile.userId,
                    frameId = frame.id,
                    size = 48.dp
                )
            }
        )
        CosmeticType.TITLE -> CosmeticPickerSheet(
            title = localized(TextKey.ChooseTitle),
            items = cosmetics.filter { it.type == CosmeticType.TITLE },
            equippingId = equippingCosmeticId,
            onDismiss = { picker = null },
            onPick = { onEquipCosmetics(frameId, it.id); picker = null },
            leading = {
                Box(
                    Modifier.size(40.dp).background(A1Palette.Purple2.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = A1Palette.Purple2) }
            }
        )
        else -> Unit
    }
}

/** Bảng chọn khung / danh hiệu: dòng đã mở khoá bấm để dùng ngay, dòng khoá hiện điều kiện mở. */
@Composable
private fun CosmeticPickerSheet(
    title: String,
    items: List<CosmeticSnapshot>,
    equippingId: String?,
    onDismiss: () -> Unit,
    onPick: (CosmeticSnapshot) -> Unit,
    leading: @Composable (CosmeticSnapshot) -> Unit
) {
    // Đã mở khoá xếp trước, đang dùng đứng đầu.
    val ordered = items.sortedWith(compareByDescending<CosmeticSnapshot> { it.equipped }.thenByDescending { it.unlocked })
    A1BottomSheet(title = title, onDismissRequest = onDismiss, modifier = Modifier.testTag("cosmetic_picker_sheet")) {
        Column(
            Modifier
                .fillMaxWidth()
                .a1Card(depth = 0.dp)
        ) {
            ordered.forEachIndexed { index, cosmetic ->
                val canPick = cosmetic.unlocked && !cosmetic.equipped && equippingId == null
                Row(
                    Modifier
                        .fillMaxWidth()
                        .a1DashedDivider(index < ordered.lastIndex)
                        .clickable(enabled = canPick) { onPick(cosmetic) }
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("cosmetic_option:${cosmetic.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    leading(cosmetic)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            cosmetic.localizedName(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (cosmetic.unlocked) A1Palette.Ink else A1Palette.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!cosmetic.unlocked) {
                            Text(
                                cosmetic.localizedUnlockRequirement() ?: localized(TextKey.Locked),
                                style = MaterialTheme.typography.bodySmall,
                                color = A1Palette.Muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    when {
                        equippingId == cosmetic.id -> Text(localized(TextKey.Equipping), style = MaterialTheme.typography.labelLarge,
                            color = A1Palette.Muted, textAlign = TextAlign.End)
                        cosmetic.equipped -> Icon(Icons.Rounded.CheckCircle, contentDescription = localized(TextKey.CollectionInUse),
                            tint = A1Palette.Green2, modifier = Modifier.size(26.dp))
                        !cosmetic.unlocked -> Icon(Icons.Rounded.Lock, contentDescription = localized(TextKey.Locked),
                            tint = A1Palette.Muted, modifier = Modifier.size(22.dp))
                        else -> Spacer(Modifier.size(26.dp))
                    }
                }
            }
        }
    }
}
