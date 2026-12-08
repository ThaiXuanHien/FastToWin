package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.dismissKeyboardOnTapOutside
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.PublicTournamentSummary
import com.hienthai.fastowin.protocol.TournamentFeeFilter
import com.hienthai.fastowin.protocol.TournamentInvitationSnapshot
import com.hienthai.fastowin.protocol.TournamentMatchPhase
import com.hienthai.fastowin.protocol.TournamentMatchSnapshot
import com.hienthai.fastowin.protocol.TournamentPhase
import com.hienthai.fastowin.protocol.TournamentSnapshot
import com.hienthai.fastowin.protocol.TournamentVisibility
import com.hienthai.fastowin.state.ConnectionStatus
import com.hienthai.fastowin.state.GameState
import com.hienthai.fastowin.state.PublicTournamentFilters
import com.hienthai.fastowin.state.ServerClock
import com.hienthai.fastowin.state.TournamentScheduleStage
import com.hienthai.fastowin.state.stageAt
import com.hienthai.fastowin.state.tournamentDisplayZone
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1HeroTone
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeChoiceChip
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.ArcadeSegmentedControl
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.components.FriendPresenceIndicator
import com.hienthai.fastowin.ui.components.LocalNewOnlineIntentAllowed
import com.hienthai.fastowin.ui.components.NativeDialogInputScope
import com.hienthai.fastowin.ui.components.OnlineStatusIndicator
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.arcadeDialogProperties
import com.hienthai.fastowin.ui.components.rememberClockMillis
import com.hienthai.fastowin.ui.format.fullNumber
import com.hienthai.fastowin.ui.layout.ResponsiveScreen
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.components.AppOutlinedTextField as OutlinedTextField

/*
 * Màn "Giải đấu" theo thiết kế A1 (bảng "Giải đấu" và "Giải đấu – tạo, tham gia, đang đấu"):
 * thẻ giải hệ thống nổi bật, danh sách giải công khai, trang tạo giải, hộp thoại tham gia,
 * giải đang diễn ra (nhánh đấu) và kết quả giải.
 */

private val A1YellowInk = Color(0xFF6A3300)
private val A1PurpleWash = Color(0xFFECE3FF)

/** Shared with host previews to verify long player names alongside presence and Invite. */
@Composable
fun TournamentFriendInviteRow(
    friend: com.hienthai.fastowin.protocol.FriendSnapshot,
    onInvite: (String) -> Unit,
    modifier: Modifier = Modifier,
    invited: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                friend.displayName,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            FriendPresenceIndicator(friend.presence)
        }
        // Bạn đang ở phòng/giải khác thì máy chủ sẽ từ chối lời mời: hiện nhãn "Đang bận" thay vì nút.
        when {
            invited -> A1Tag(localized(TextKey.InviteSent), A1TagTone.GREEN,
                modifier = Modifier.testTag("tournament_invited_${friend.userId}"))
            !isInvitablePresence(friend.presence) -> A1Tag(localized(TextKey.FriendBusyShort), A1TagTone.INK,
                modifier = Modifier.testTag("tournament_invite_busy_${friend.userId}"))
            else -> ArcadeActionButton(
                label = localized(TextKey.InviteAction),
                onClick = { onInvite(friend.userId) },
                icon = Icons.Rounded.GroupAdd,
                compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 88.dp).testTag("tournament_invite_${friend.userId}")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentScreen(
    state: GameState,
    onBack: () -> Unit,
    onCreate: (String, GameMode, Int, Int, TournamentVisibility) -> Unit,
    onInvite: (String) -> Unit,
    onRespondInvitation: (String, Boolean) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    onOpenFriendProfile: (String) -> Unit,
    onPublicFiltersChange: (PublicTournamentFilters) -> Unit = {},
    onRefreshPublic: () -> Unit = {},
    onJoinPublic: (String) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    modifier: Modifier = Modifier,
    onCheckIn: () -> Unit = {},
    nowEpochMillis: Long? = null,
    onReady: (String) -> Unit = {}
) {
    SystemBackHandler(onBack = onBack)

    val tournament = state.tournamentHub.activeTournament
    val now = rememberClockMillis(state.tournamentServerClock, nowEpochMillis)
    var showCreate by rememberSaveable { mutableStateOf(false) }
    // Đã tạo/vào giải thì đóng trang Tạo giải; huỷ giải xong không tự mở lại trang đó.
    LaunchedEffect(tournament?.tournamentId) { if (tournament != null) showCreate = false }
    val canCreate = LocalNewOnlineIntentAllowed.current && !state.isTournamentLoading
    if (showCreate && tournament == null) {
        CreateTournamentPage(
            playerLevel = state.profile?.progression?.level ?: 1,
            enabled = canCreate,
            onCreate = onCreate,
            error = state.error,
            onClose = { showCreate = false }
        )
    }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("tournament_screen"),
        containerColor = Color.Transparent,
        topBar = {
            // Như thiết kế: nút quay lại, tiêu đề (tên giải khi đang trong giải) và ô Vàng; giải đang đấu có nhãn vòng.
            FastToWinHeader(
                title = tournament?.name ?: localized(TextKey.HomeTournament),
                gold = state.profile?.progression?.gold ?: 0,
                gems = state.profile?.progression?.gems ?: 0,
                unreadNotifications = state.unreadNotificationCount,
                onNotifications = onOpenNotifications,
                onBack = onBack,
                showNotifications = false,
                showBalances = tournament == null,
                actions = { tournament?.let { TournamentPhaseTag(it) } }
            )
        }
    ) { paddingValues ->
        ResponsiveScreen(
            modifier = Modifier.padding(paddingValues),
            maxContentWidth = 720.dp,
            applySafeDrawingInsets = false
        ) { contentModifier ->
            Column(
                modifier = contentModifier
                    .testTag("tournament_content")
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.error?.takeIf { !showCreate }?.let { MessageCard(it, isError = true) }
                if (state.isTournamentLoading && tournament == null) {
                    Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
                if (tournament == null) {
                    PublicTournamentSection(
                        tournaments = state.publicTournaments.filterNot { it.gameMode == ProtocolGameMode.TEAM_2V2 },
                        filters = state.publicTournamentFilters,
                        isLoading = state.isPublicTournamentsLoading,
                        isJoining = state.isTournamentLoading,
                        isConnected = LocalNewOnlineIntentAllowed.current && state.connectionStatus == ConnectionStatus.CONNECTED,
                        canCreate = canCreate,
                        onCreate = { showCreate = true },
                        onFiltersChange = onPublicFiltersChange,
                        onRefresh = onRefreshPublic,
                        onJoin = onJoinPublic,
                        now = now
                    )
                    if (state.tournamentHub.invitations.isNotEmpty()) {
                        SectionLabel(localized(TextKey.JoinInvitations))
                        state.tournamentHub.invitations.forEach { invitation ->
                            InvitationCard(invitation, onRespondInvitation, now)
                        }
                    }
                    if (state.tournamentHub.recentTournaments.isNotEmpty()) {
                        SectionLabel(localized(TextKey.RecentTournaments))
                        state.tournamentHub.recentTournaments.forEach { history ->
                            TournamentHistoryCard(
                                tournament = history,
                                initiallyExpanded = history.tournamentId == state.currentTournamentId
                            )
                        }
                    }
                } else {
                    ActiveTournamentContent(
                        state = state,
                        tournament = tournament,
                        onInvite = onInvite,
                        onStart = onStart,
                        onLeave = onLeave,
                        onOpenFriendProfile = onOpenFriendProfile,
                        onCheckIn = onCheckIn,
                        now = now,
                        onReady = onReady
                    )
                }
            }
        }
    }
}

/** Nhãn trạng thái trên tiêu đề: "● Vòng bán kết" khi đang đấu, "Đang chờ" / "Đã kết thúc" / "Đã hủy". */
@Composable
private fun TournamentPhaseTag(tournament: TournamentSnapshot) {
    val (text, tone) = when (tournament.phase) {
        TournamentPhase.RUNNING -> {
            val active = tournament.matches.filter { it.phase != TournamentMatchPhase.FINISHED }.minOfOrNull { it.round }
            val finalRound = tournament.matches.maxOfOrNull { it.round } ?: 1
            ("● " + tournamentRoundLabel(active ?: finalRound, finalRound).lowercase().replaceFirstChar { it.uppercase() }) to A1TagTone.RED
        }
        TournamentPhase.LOBBY -> tournament.phase.label() to A1TagTone.BLUE
        TournamentPhase.FINISHED -> tournament.phase.label() to A1TagTone.YELLOW
        TournamentPhase.CANCELLED -> tournament.phase.label() to A1TagTone.INK
    }
    A1Tag(text, tone, modifier = Modifier.testTag("tournament_phase_tag"))
}

/**
 * Lời mời giải đấu (người được mời), cùng kiểu popup "Tham gia giải?" của thiết kế: cúp vàng nhô lên,
 * "{chủ giải} mời bạn tham gia “tên giải”", hàng nhãn (chế độ · số người · phí), giải thưởng khi đủ người,
 * nút vàng THAM GIA (· phí), rồi Để sau / Từ chối nằm cạnh nhau.
 */
@Composable
fun TournamentInvitationDialog(
    invitation: TournamentInvitationSnapshot,
    onRespond: (Boolean) -> Unit,
    onDefer: () -> Unit,
    serverClock: ServerClock? = null,
    nowEpochMillis: Long? = null
) {
    val now = rememberClockMillis(serverClock, nowEpochMillis)
    val canJoin = LocalNewOnlineIntentAllowed.current &&
        (invitation.schedule?.registrationClosesAtEpochMillis?.let { now < it } ?: true)
    ArcadeDialog(
        title = localized(TextKey.TournamentInvitationTitle),
        subtitle = localized(TextKey.TournamentInviteBody, "host" to invitation.hostDisplayName, "tournament" to invitation.tournamentName),
        onDismissRequest = onDefer,
        heroIcon = Icons.Rounded.EmojiEvents,
        heroTone = A1HeroTone.YELLOW,
        modifier = Modifier.testTag("tournament_invitation_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                A1Tag(invitation.gameMode.title(), A1TagTone.BLUE)
                A1Tag(localized(TextKey.TournamentPlayersCountTag, "count" to invitation.maxPlayers), A1TagTone.PURPLE)
                if (invitation.entryFee == 0) A1Tag(localized(TextKey.Free), A1TagTone.GREEN)
                else A1Tag(localized(TextKey.TournamentFeeTag, "fee" to fullNumber(invitation.entryFee.toLong())), A1TagTone.YELLOW)
            }
            if (invitation.entryFee > 0) {
                Text(
                    localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(tournamentPrizeAtCapacity(invitation.entryFee, invitation.maxPlayers))),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = A1Palette.Muted, textAlign = TextAlign.Center
                )
            }
            invitation.schedule?.let {
                TournamentSchedulePanel(it, now, invitation.maxPlayers, showCountdown = false)
                if (now >= it.registrationClosesAtEpochMillis) SmallMutedText(localized(TextKey.TournamentRegistrationClosed))
            }
            ArcadeActionButton(
                label = localized(TextKey.JoinTournament),
                onClick = { onRespond(true) },
                enabled = canJoin,
                style = ArcadeActionStyle.GOLD,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("accept_tournament_invitation")
            ) {
                val color = if (canJoin) Color.White else A1Palette.Muted
                if (invitation.entryFee > 0) {
                    Text(localized(TextKey.TournamentJoinWithFee, "fee" to fullNumber(invitation.entryFee.toLong())),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
                    Spacer(Modifier.width(6.dp))
                    A1CoinIcon(22.dp)
                } else {
                    Text(localized(TextKey.JoinTournament), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcadeActionButton(
                    label = localized(TextKey.DecideLater),
                    onClick = onDefer,
                    style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.weight(1f).testTag("defer_tournament_invitation")
                )
                ArcadeActionButton(
                    label = localized(TextKey.Decline),
                    onClick = { onRespond(false) },
                    style = ArcadeActionStyle.DANGER,
                    modifier = Modifier.weight(1f).testTag("decline_tournament_invitation")
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Danh sách giải

@Composable
private fun PublicTournamentSection(
    tournaments: List<PublicTournamentSummary>,
    filters: PublicTournamentFilters,
    isLoading: Boolean,
    isJoining: Boolean,
    isConnected: Boolean,
    canCreate: Boolean,
    onCreate: () -> Unit,
    onFiltersChange: (PublicTournamentFilters) -> Unit,
    onRefresh: () -> Unit,
    onJoin: (String) -> Unit,
    now: Long
) {
    var pendingJoinId by remember { mutableStateOf<String?>(null) }
    var showMoreFilters by rememberSaveable { mutableStateOf(false) }
    val currentPending = tournaments.firstOrNull { it.tournamentId == pendingJoinId && it.entryFee > 0 }
    LaunchedEffect(currentPending) {
        if (currentPending == null) pendingJoinId = null
    }
    if (currentPending != null) {
        val canConfirm = isConnected && !isLoading && !isJoining &&
            (currentPending.schedule?.registrationClosesAtEpochMillis?.let { now < it } ?: true)
        PaidTournamentJoinDialog(
            tournament = currentPending,
            now = now,
            enabled = canConfirm,
            onConfirm = {
                if (canConfirm) {
                    pendingJoinId = null
                    onJoin(currentPending.tournamentId)
                }
            },
            onDismiss = { pendingJoinId = null }
        )
    }
    fun canJoin(tournament: PublicTournamentSummary) = isConnected && !isJoining && !isLoading &&
        tournament.playerCount < tournament.maxPlayers &&
        (tournament.schedule?.registrationClosesAtEpochMillis?.let { now < it } ?: true)
    fun join(tournament: PublicTournamentSummary) {
        if (tournament.entryFee == 0) onJoin(tournament.tournamentId) else pendingJoinId = tournament.tournamentId
    }

    // Giải hệ thống (có lịch) nổi bật ở đầu như thẻ "GIẢI HỆ THỐNG" của thiết kế.
    val (featured, community) = tournaments.partition { it.schedule != null }
    featured.forEach { tournament ->
        FeaturedTournamentCard(tournament, canJoin(tournament), now) { join(tournament) }
    }

    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        A1OutlinedText(
            localized(TextKey.TournamentPublicSection),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 24.sp),
            outlineWidth = 2.5.dp,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        ArcadeActionButton(
            label = localized(TextKey.TournamentCreateShort),
            onClick = onCreate,
            enabled = canCreate,
            icon = Icons.Rounded.Add,
            compact = true,
            modifier = Modifier.width(IntrinsicSize.Max).testTag("open_create_tournament")
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.weight(1f).testTag("public_tournament_filter_fee"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TournamentFeeFilter.entries.forEach { fee ->
                ArcadeChoiceChip(
                    label = localized(
                        when (fee) {
                            TournamentFeeFilter.ALL -> TextKey.All
                            TournamentFeeFilter.FREE -> TextKey.Free
                            TournamentFeeFilter.PAID -> TextKey.TournamentPaid
                        }
                    ),
                    selected = filters.fee == fee,
                    onClick = { onFiltersChange(filters.copy(fee = fee)) },
                    modifier = Modifier.testTag("public_tournament_filter_fee_${fee.name}")
                )
            }
        }
        val moreLabel = localized(TextKey.TournamentMoreFilters)
        val activeExtra = filters.nameQuery.isNotBlank() || filters.gameMode != null || filters.maxPlayers != null
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (showMoreFilters || activeExtra) A1Palette.Ink else Color.White, RoundedCornerShape(14.dp))
                .border(2.dp, A1Palette.Line, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { showMoreFilters = !showMoreFilters }
                .semantics { contentDescription = moreLabel }
                .testTag("public_tournament_more_filters"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = if (showMoreFilters || activeExtra) Color.White else A1Palette.Ink)
        }
    }
    if (showMoreFilters) {
        MoreTournamentFilters(filters, onFiltersChange, isConnected && !isLoading, onRefresh)
    }
    when {
        !isConnected -> InfoCard(localized(TextKey.PublicTournamentsReconnect), Modifier.testTag("public_tournament_reconnect"))
        isLoading -> Row(
            Modifier.fillMaxWidth().a1Card().padding(16.dp).testTag("public_tournament_loading"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), color = A1Palette.Blue2)
            Text(localized(TextKey.PublicTournamentsLoading), color = A1Palette.Ink, fontWeight = FontWeight.SemiBold)
        }
        tournaments.isEmpty() -> InfoCard(localized(TextKey.PublicTournamentsEmpty), Modifier.testTag("public_tournament_empty"))
    }
    community.forEach { tournament ->
        PublicTournamentCard(tournament, canJoin(tournament), now) { join(tournament) }
    }
}

/** Bộ lọc thêm (tên, chế độ, số người) mở bằng nút điều chỉnh cạnh hàng chip phí. */
@Composable
private fun MoreTournamentFilters(
    filters: PublicTournamentFilters,
    onChange: (PublicTournamentFilters) -> Unit,
    canRefresh: Boolean,
    onRefresh: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().a1Card().padding(16.dp).testTag("public_tournament_filters"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = filters.nameQuery,
            onValueChange = { onChange(filters.copy(nameQuery = it)) },
            label = localized(TextKey.PublicTournamentSearch),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("public_tournament_search")
        )
        FilterGroup(localized(TextKey.GameModeLabel), "public_tournament_filter_mode") {
            ArcadeChoiceChip(localized(TextKey.All), filters.gameMode == null, { onChange(filters.copy(gameMode = null)) },
                Modifier.testTag("public_tournament_filter_mode_ALL"))
            ProtocolGameMode.entries.filterNot { it == ProtocolGameMode.TEAM_2V2 }.forEach { mode ->
                ArcadeChoiceChip(mode.title(), filters.gameMode == mode, { onChange(filters.copy(gameMode = mode)) },
                    Modifier.testTag("public_tournament_filter_mode_${mode.name}"))
            }
        }
        FilterGroup(localized(TextKey.TournamentSize), "public_tournament_filter_size") {
            ArcadeChoiceChip(localized(TextKey.All), filters.maxPlayers == null, { onChange(filters.copy(maxPlayers = null)) },
                Modifier.testTag("public_tournament_filter_size_ALL"))
            listOf(4, 8, 16).forEach { size ->
                ArcadeChoiceChip(localized(TextKey.PlayerCountUpper, "count" to size), filters.maxPlayers == size,
                    { onChange(filters.copy(maxPlayers = size)) }, Modifier.testTag("public_tournament_filter_size_$size"))
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.PublicTournamentRefresh),
            onClick = onRefresh,
            enabled = canRefresh,
            style = ArcadeActionStyle.OUTLINE,
            modifier = Modifier.fillMaxWidth().testTag("public_tournament_refresh")
        )
    }
}

@Composable
private fun FilterGroup(title: String, tag: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun CoinAmount(amount: Long, size: androidx.compose.ui.unit.Dp = 18.dp, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        A1CoinIcon(size)
        Text(fullNumber(amount), style = MaterialTheme.typography.titleSmall.copy(fontSize = fontSize), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
    }
}

/** Thẻ giải hệ thống (có lịch): nền tím nhạt, cúp vàng nghiêng, Bắt đầu / Quỹ thưởng / Đã đăng ký, nút ĐĂNG KÝ. */
@Composable
private fun FeaturedTournamentCard(tournament: PublicTournamentSummary, enabled: Boolean, now: Long, onJoin: () -> Unit) {
    val schedule = tournament.schedule ?: return
    val zone = remember(schedule.timeZoneId) { tournamentDisplayZone(schedule.timeZoneId) }
    val start = remember(schedule.startsAtEpochMillis, zone) {
        com.hienthai.fastowin.state.tournamentLocalDateTime(schedule.startsAtEpochMillis, zone).substringAfter(' ').substringBefore(' ')
    }
    Box(
        Modifier
            .fillMaxWidth()
            .testTag("public_tournament_${tournament.tournamentId}")
            .a1Card(background = Color.Transparent)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    0f to Color.White, 0.5f to Color.White, 1f to A1PurpleWash,
                    start = Offset.Zero, end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
    ) {
        // Cúp vàng nghiêng có viền nâu (lớp nâu to hơn nằm dưới).
        Box(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp).size(116.dp).rotate(12f), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.YellowBorder, modifier = Modifier.size(116.dp))
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Gold, modifier = Modifier.size(104.dp))
        }
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            A1Tag(localized(TextKey.TournamentSystemTag), A1TagTone.PURPLE)
            Text(
                tournament.name,
                modifier = Modifier.padding(end = 70.dp, top = 2.dp),
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 28.sp),
                fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Ink
            )
            Text(
                localized(TextKey.TournamentModeFormat, "mode" to tournament.gameMode.title(), "max" to tournament.maxPlayers),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted
            )
            // Chữ lớn: các ô số liệu xuống dòng thay vì bị ép hẹp.
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FeaturedStat(localized(TextKey.TournamentStartsLabel)) {
                    Text(start, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                }
                FeaturedStat(localized(TextKey.TournamentPrizePoolLabel)) {
                    CoinAmount(maxOf(tournament.prizePool.toLong(), tournamentPrizeAtCapacity(tournament.entryFee, tournament.maxPlayers)), 20.dp, 22.sp)
                }
                FeaturedStat(localized(TextKey.TournamentRegisteredLabel)) {
                    Text("${tournament.playerCount}/${tournament.maxPlayers}", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                }
            }
            if (now >= schedule.registrationClosesAtEpochMillis) {
                Text(localized(TextKey.TournamentRegistrationClosed), style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
            }
            ArcadeActionButton(
                label = if (tournament.entryFee > 0) localized(TextKey.TournamentRegisterWithFee, "fee" to fullNumber(tournament.entryFee.toLong()))
                    else localized(TextKey.TournamentRegisterCaps),
                onClick = onJoin,
                enabled = enabled,
                style = ArcadeActionStyle.GOLD,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("public_tournament_join_${tournament.tournamentId}")
            ) {
                Text(
                    if (tournament.entryFee > 0) localized(TextKey.TournamentRegisterWithFee, "fee" to fullNumber(tournament.entryFee.toLong()))
                    else localized(TextKey.TournamentRegisterCaps),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                if (tournament.entryFee > 0) {
                    Spacer(Modifier.width(6.dp))
                    A1CoinIcon(22.dp)
                }
            }
        }
    }
}

@Composable
private fun FeaturedStat(label: String, value: @Composable () -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
        value()
    }
}

/** Thẻ giải công khai (".card.soft.tr"): tên + nhãn phí, chủ giải · chế độ · số người, giải thưởng + nút THAM GIA. */
@Composable
private fun PublicTournamentCard(tournament: PublicTournamentSummary, enabled: Boolean, now: Long, onJoin: () -> Unit) {
    val projectedPrize = tournamentPrizeAtCapacity(tournament.entryFee, tournament.maxPlayers)
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("public_tournament_${tournament.tournamentId}")
            .a1SoftCard()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                tournament.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp),
                fontWeight = FontWeight.ExtraBold,
                color = A1Palette.Ink
            )
            if (tournament.entryFee == 0) A1Tag(localized(TextKey.Free), A1TagTone.GREEN)
            else A1Tag(localized(TextKey.TournamentFeeTag, "fee" to fullNumber(tournament.entryFee.toLong())), A1TagTone.YELLOW)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallMutedText(localized(TextKey.TournamentHostShort, "host" to tournament.hostDisplayName))
            SmallMutedText(localized(TextKey.TournamentModePlayers, "mode" to tournament.gameMode.title(), "current" to tournament.playerCount, "max" to tournament.maxPlayers))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        localized(if (tournament.entryFee > 0) TextKey.TournamentPoolNow else TextKey.TournamentPrizeShort),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = A1Palette.Ink
                    )
                    CoinAmount(tournament.prizePool.toLong())
                }
                if (projectedPrize > tournament.prizePool) {
                    SmallMutedText(localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(projectedPrize)))
                }
            }
            ArcadeActionButton(
                label = localized(TextKey.JoinTournament),
                onClick = onJoin,
                enabled = enabled,
                style = ArcadeActionStyle.GOLD,
                compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("public_tournament_join_${tournament.tournamentId}")
            )
        }
    }
}

@Composable
private fun SmallMutedText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
        fontWeight = FontWeight.SemiBold,
        color = A1Palette.Muted
    )
}

private fun tournamentPrizeAtCapacity(entryFee: Int, maxPlayers: Int): Long = entryFee.toLong() * maxPlayers

/** "Tham gia giải?": cúp vàng, phí sẽ bị trừ, nhãn số người + quỹ, nút THAM GIA · phí và Hủy. */
@Composable
private fun PaidTournamentJoinDialog(
    tournament: PublicTournamentSummary,
    now: Long,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ArcadeDialog(
        title = localized(TextKey.TournamentJoinConfirmTitle),
        subtitle = localized(TextKey.TournamentJoinConfirmBody, "tournament" to tournament.name, "fee" to fullNumber(tournament.entryFee.toLong())),
        onDismissRequest = onDismiss,
        heroIcon = Icons.Rounded.EmojiEvents,
        heroTone = A1HeroTone.YELLOW
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                A1Tag(localized(TextKey.TournamentPlayersTag, "current" to tournament.playerCount, "max" to tournament.maxPlayers), A1TagTone.BLUE)
                A1Tag(localized(TextKey.TournamentPoolTag, "pool" to fullNumber(tournament.prizePool.toLong())), A1TagTone.YELLOW)
            }
            val projectedPrize = tournamentPrizeAtCapacity(tournament.entryFee, tournament.maxPlayers)
            if (projectedPrize > tournament.prizePool) {
                Text(
                    localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(projectedPrize)),
                    modifier = Modifier.fillMaxWidth().testTag("join_tournament_projected_prize"),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = A1Palette.Muted,
                    textAlign = TextAlign.Center
                )
            }
            tournament.schedule?.let { TournamentSchedulePanel(it, now, tournament.maxPlayers) }
            ArcadeActionButton(
                label = localized(TextKey.TournamentJoinWithFee, "fee" to fullNumber(tournament.entryFee.toLong())),
                onClick = onConfirm,
                enabled = enabled,
                style = ArcadeActionStyle.GOLD,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("confirm_public_tournament_join")
            ) {
                Text(
                    localized(TextKey.TournamentJoinWithFee, "fee" to fullNumber(tournament.entryFee.toLong())),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (enabled) Color.White else A1Palette.Muted
                )
                Spacer(Modifier.width(6.dp))
                A1CoinIcon(22.dp)
            }
            ArcadeActionButton(
                label = localized(TextKey.Cancel),
                onClick = onDismiss,
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth().testTag("cancel_public_tournament_join")
            )
        }
    }
}

// ---------------------------------------------------------------- Tạo giải

/** Trang "Tạo giải đấu" toàn màn hình trên nền trời: một thẻ trường nhập và nút TẠO GIẢI. */
@Composable
private fun CreateTournamentPage(
    playerLevel: Int,
    enabled: Boolean,
    onCreate: (String, GameMode, Int, Int, TournamentVisibility) -> Unit,
    error: String?,
    onClose: () -> Unit
) {
    com.hienthai.fastowin.ui.components.StartupAwareDialog(onDismissRequest = onClose, properties = arcadeDialogProperties()) {
        A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
            NativeDialogInputScope {
 androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().dismissKeyboardOnTapOutside()) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val backLabel = localized(TextKey.Back)
                        Box(
                            Modifier
                                .size(48.dp)
                                .a1Card(radius = 14.dp, depth = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button, onClick = onClose)
                                .semantics { contentDescription = backLabel }
                                .testTag("arcade_dialog_close"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = A1Palette.Line)
                        }
                        A1OutlinedText(
                            localized(TextKey.CreateTournamentTitle),
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 28.sp),
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        CreateTournamentForm(playerLevel, enabled, onCreate, error)
                    }
                }
            }
}
        }
    }
}

@Composable
private fun CreateTournamentForm(
    playerLevel: Int,
    enabled: Boolean,
    onCreate: (String, GameMode, Int, Int, TournamentVisibility) -> Unit,
    error: String?
) {
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(GameMode.ORDER) }
    var maxPlayers by remember { mutableStateOf(4) }
    var visibility by rememberSaveable { mutableStateOf(TournamentVisibility.PUBLIC) }
    var presetFee by remember { mutableStateOf(100) }
    var isCustomFee by remember { mutableStateOf(false) }
    var customFeeText by remember { mutableStateOf("") }
    val entryFeeOptions = listOf(50, 100, 200, 500, 1000)
    val entryFee = if (isCustomFee) customFeeText.toIntOrNull()?.takeIf { it > 0 } else presetFee
    val hasCustomFeeError = isCustomFee && customFeeText.isNotEmpty() && entryFee == null
    val customFeeBringIntoViewRequester = remember { BringIntoViewRequester() }
    val errorBringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(error) { if (error != null) errorBringIntoViewRequester.bringIntoView() }
    LaunchedEffect(isCustomFee) { if (isCustomFee) customFeeBringIntoViewRequester.bringIntoView() }
    val modes = GameMode.entries.filter { it != GameMode.TEAM_2V2 && it.unlockLevel <= playerLevel }

    Column(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)
            .testTag("tournament_create_form"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        error?.let {
            Box(Modifier.testTag("tournament_create_error").bringIntoViewRequester(errorBringIntoViewRequester)) {
                MessageCard(it, isError = true)
            }
        }
        Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(48) },
                label = localized(TextKey.TournamentName),
                placeholder = localized(TextKey.TournamentNameExample),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Line) },
                modifier = Modifier.fillMaxWidth().testTag("tournament_name")
            )
            FormField(localized(TextKey.GameModeLabel)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modes.forEach { option ->
                        ArcadeChoiceChip(option.title, mode == option, { mode = option }, Modifier.testTag("tournament_mode_${option.name}"))
                    }
                }
            }
            FormField(localized(TextKey.TournamentSize)) {
                val sizes = listOf(4, 8, 16)
                ArcadeSegmentedControl(
                    labels = sizes.map { it.toString() },
                    selectedIndex = sizes.indexOf(maxPlayers).coerceAtLeast(0),
                    onSelected = { maxPlayers = sizes[it] },
                    itemTestTag = { "tournament_size_${sizes[it]}" }
                )
                SmallMutedText(
                    when (maxPlayers) {
                        4 -> localized(TextKey.TournamentFourFormat)
                        8 -> localized(TextKey.TournamentEightFormat)
                        else -> localized(TextKey.TournamentSixteenFormat)
                    }
                )
            }
            Column(Modifier.testTag("tournament_fee_section"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel(localized(TextKey.EntryFeeGold))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entryFeeOptions.forEach { fee ->
                        ArcadeChoiceChip(
                            label = fullNumber(fee.toLong()),
                            selected = !isCustomFee && presetFee == fee,
                            onClick = {
                                isCustomFee = false
                                presetFee = fee
                            },
                            modifier = Modifier.testTag("tournament_fee_$fee")
                        )
                    }
                    ArcadeChoiceChip(localized(TextKey.Custom), isCustomFee, { isCustomFee = true }, Modifier.testTag("tournament_fee_custom"))
                }
                if (isCustomFee) {
                    OutlinedTextField(
                        value = customFeeText,
                        onValueChange = {
                            if (it.isEmpty() || (it.length <= 6 && it.all { char -> char.isDigit() })) customFeeText = it
                        },
                        label = localized(TextKey.EnterEntryFee),
                        placeholder = localized(TextKey.EntryFeeExample),
                        isError = hasCustomFeeError,
                        singleLine = true,
                        leadingIcon = { A1CoinIcon(20.dp) },
                        suffix = { Text(localized(TextKey.Gold)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                            .bringIntoViewRequester(customFeeBringIntoViewRequester)
                            .testTag("tournament_custom_fee_input")
                    )
                }
                if (hasCustomFeeError) {
                    Text(localized(TextKey.TournamentEntryFeeMustBePositive), style = MaterialTheme.typography.bodySmall, color = A1Palette.RedText, fontWeight = FontWeight.SemiBold)
                }
                entryFee?.let { SmallMutedText(localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(tournamentPrizeAtCapacity(it, maxPlayers)))) }
            }
            FormField(localized(TextKey.TournamentVisibilityLabel)) {
                val options = TournamentVisibility.entries
                ArcadeSegmentedControl(
                    labels = options.map { localized(if (it == TournamentVisibility.PUBLIC) TextKey.TournamentPublic else TextKey.TournamentPrivate) },
                    selectedIndex = options.indexOf(visibility),
                    onSelected = { visibility = options[it] },
                    itemTestTag = { "tournament_visibility_${options[it].name.lowercase()}" }
                )
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.TournamentCreateCaps),
            onClick = { entryFee?.let { onCreate(name.trim(), mode, it, maxPlayers, visibility) } },
            enabled = enabled && name.trim().length >= 3 && entryFee != null,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("create_tournament")
        )
        A1OutlinedText(
            localized(TextKey.TournamentNoElo),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            outlineWidth = 2.dp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
}

@Composable
private fun FormField(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(label)
        content()
    }
}

// ---------------------------------------------------------------- Giải đang diễn ra

@Composable
private fun ActiveTournamentContent(
    state: GameState,
    tournament: TournamentSnapshot,
    onInvite: (String) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    onOpenFriendProfile: (String) -> Unit,
    onCheckIn: () -> Unit,
    now: Long,
    onReady: (String) -> Unit = {}
) {
    val myId = state.player.id
    val isHost = tournament.hostPlayerId == myId
    val schedule = tournament.schedule
    val registrationOpen = schedule?.registrationClosesAtEpochMillis?.let { now < it } ?: true
    val myParticipant = tournament.players.firstOrNull { it.playerId == myId }
    val names = tournament.players.associate { it.playerId to it.displayName }

    if (tournament.phase == TournamentPhase.FINISHED) {
        TournamentResultCard(tournament, myId, names)
    }

    TournamentSummaryCard(tournament)

    if (schedule != null) {
        TournamentSchedulePanel(
            schedule, now, tournament.maxPlayers,
            checkedInCount = tournament.players.count { it.isCheckedIn }, compact = true,
            showCountdown = tournament.phase == TournamentPhase.LOBBY
        )
        if (tournament.phase == TournamentPhase.LOBBY) {
            InfoCard(localized(TextKey.TournamentScheduledHostInfo))
            if (schedule.stageAt(now) == TournamentScheduleStage.CHECK_IN || myParticipant?.isCheckedIn == true) {
                ArcadeActionButton(
                    label = localized(if (myParticipant?.isCheckedIn == true) TextKey.TournamentCheckedIn else TextKey.TournamentCheckIn),
                    onClick = onCheckIn,
                    enabled = LocalNewOnlineIntentAllowed.current && state.connectionStatus == ConnectionStatus.CONNECTED &&
                        !state.isTournamentLoading && myParticipant?.isCheckedIn == false &&
                        schedule.stageAt(now) == TournamentScheduleStage.CHECK_IN && state.currentRoomId == null &&
                        !state.isSearching && !state.isMatchmaking,
                    icon = Icons.Rounded.CheckCircle,
                    style = ArcadeActionStyle.GOLD,
                    large = true,
                    modifier = Modifier.fillMaxWidth().testTag("tournament_check_in")
                )
            }
        }
    }

    if (tournament.phase != TournamentPhase.LOBBY || tournament.matches.any { it.playerOneId != null }) {
        Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CardTitle(localized(TextKey.Bracket))
            TournamentBracket(tournament, myId)
        }
    }

    if (tournament.phase == TournamentPhase.RUNNING) {
        val myMatches = tournament.matches.filter { it.playerOneId == myId || it.playerTwoId == myId }
        val current = myMatches.filter { it.phase != TournamentMatchPhase.FINISHED }.minByOrNull { it.round }
        val lastFinished = myMatches.filter { it.phase == TournamentMatchPhase.FINISHED }.maxByOrNull { it.round }
        when {
            current != null && current.readyDeadlineEpochMillis != null -> {
                val opponentId = if (current.playerOneId == myId) current.playerTwoId else current.playerOneId
                TournamentReadyCard(
                    opponentName = opponentId?.let { names[it] } ?: localized(TextKey.Player),
                    remainingMillis = checkNotNull(current.readyDeadlineEpochMillis) - now,
                    iAmReady = myId in current.readyPlayerIds,
                    opponentReady = opponentId != null && opponentId in current.readyPlayerIds,
                    enabled = state.connectionStatus == ConnectionStatus.CONNECTED,
                    onReady = { onReady(current.matchId) }
                )
            }
            current != null -> {
                val opponentId = if (current.playerOneId == myId) current.playerTwoId else current.playerOneId
                TournamentStatusCard(
                    title = localized(TextKey.TournamentNextMatch, "name" to (opponentId?.let { names[it] } ?: localized(TextKey.WaitingEllipsis))),
                    subtitle = localized(if (current.phase == TournamentMatchPhase.PLAYING) TextKey.TournamentMatchStartsSoon else TextKey.TournamentWaitingRound),
                    live = current.phase == TournamentMatchPhase.PLAYING
                )
            }
            // Đã thắng trận gần nhất, vòng sau chưa xếp cặp: báo trước đối thủ (hoặc cặp đấu sẽ chọn ra đối thủ).
            lastFinished != null && lastFinished.winnerPlayerId == myId -> {
                val roundMatches = tournament.matches.filter { it.round == lastFinished.round }.sortedBy { it.position }
                val sibling = roundMatches.getOrNull(roundMatches.indexOf(lastFinished) xor 1)
                TournamentStatusCard(
                    title = localized(TextKey.TournamentNextMatch, "name" to (sibling?.let { tournamentOpponentName(it, names) } ?: localized(TextKey.WaitingEllipsis))),
                    subtitle = localized(TextKey.TournamentWaitingRound),
                    live = false
                )
            }
            lastFinished != null -> TournamentStatusCard(
                title = localized(TextKey.TournamentEliminatedTitle),
                subtitle = localized(TextKey.TournamentEliminatedHint),
                live = false,
                eliminated = true
            )
            else -> InfoCard(localized(TextKey.AutomaticMatchesDescription))
        }
    }

    SectionLabel(localized(TextKey.Participants))
    Column(Modifier.fillMaxWidth().a1Card().clip(RoundedCornerShape(22.dp)).padding(vertical = 4.dp)) {
        repeat(tournament.maxPlayers) { index ->
            val participant = tournament.players.getOrNull(index)
            val isMe = participant?.playerId == myId
            val friend = state.social.friends.firstOrNull { it.userId == participant?.playerId }
            ParticipantRow(
                participant = participant,
                isMe = isMe,
                showDivider = index < tournament.maxPlayers - 1,
                onOpen = { participant?.playerId?.takeIf { it != myId }?.let(onOpenFriendProfile) },
                avatarId = if (isMe) state.player.avatarId else friend?.avatarId,
                frameId = (if (isMe) state.player.frameId else friend?.frameId) ?: "frame_default"
            )
        }
    }

    if (tournament.phase == TournamentPhase.LOBBY && isHost) {
        val availableFriends = state.social.friends.filter { friend -> tournament.players.none { it.playerId == friend.userId } }
        if (registrationOpen && tournament.players.size < tournament.maxPlayers) {
            SectionLabel(localized(TextKey.InviteFriends))
            // Lỗi mời (bạn đang bận, giải đã đủ…) hiện ngay trên danh sách, không nằm khuất ở đầu trang.
            state.error?.let { MessageCard(it, isError = true) }
            if (availableFriends.isEmpty()) {
                InfoCard(localized(TextKey.TournamentInviteEmpty), Modifier.testTag("tournament_invite_empty"))
            } else {
                var invitedIds by remember(tournament.tournamentId) { mutableStateOf(emptySet<String>()) }
                LaunchedEffect(state.error) { if (state.error != null) invitedIds = emptySet() }
                Column(Modifier.fillMaxWidth().a1Card().padding(vertical = 4.dp)) {
                    availableFriends.forEachIndexed { index, friend ->
                        TournamentFriendInviteRow(
                            friend = friend,
                            onInvite = { id -> invitedIds = invitedIds + id; onInvite(id) },
                            modifier = Modifier.a1DashedDivider(index < availableFriends.lastIndex),
                            invited = friend.userId in invitedIds
                        )
                    }
                }
            }
        }
        if (schedule == null) ArcadeActionButton(
            label = localized(TextKey.StartTournament),
            onClick = onStart,
            enabled = LocalNewOnlineIntentAllowed.current && tournament.players.size == tournament.maxPlayers &&
                tournament.players.all { it.isOnline } && !state.isTournamentLoading,
            icon = Icons.Rounded.PlayArrow,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("start_tournament")
        )
    }

    if (tournament.phase == TournamentPhase.LOBBY) {
        ArcadeActionButton(
            label = localized(if (isHost) TextKey.CancelTournament else TextKey.LeaveTournament),
            onClick = onLeave,
            enabled = !state.isTournamentLoading && state.connectionStatus == ConnectionStatus.CONNECTED &&
                (schedule == null || if (isHost) now < schedule.startsAtEpochMillis else registrationOpen),
            style = ArcadeActionStyle.DANGER,
            modifier = Modifier.fillMaxWidth().testTag("leave_tournament")
        )
    }
}

/** Thẻ tóm tắt giải: chế độ, số người, phí và quỹ thưởng. */
@Composable
private fun TournamentSummaryCard(tournament: TournamentSnapshot) {
    Column(
        Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A1IconTile(Icons.Rounded.EmojiEvents, A1Palette.Yellow2, A1YellowInk, size = 48.dp, radius = 14.dp, iconSize = 28.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    tournament.gameMode.title(),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Ink
                )
                SmallMutedText(tournament.phase.label())
            }
            A1Tag("${tournament.players.size}/${tournament.maxPlayers}", A1TagTone.BLUE)
        }
        if (tournament.entryFee > 0) {
            val projectedPrize = tournamentPrizeAtCapacity(tournament.entryFee, tournament.maxPlayers)
                .takeIf { tournament.phase == TournamentPhase.LOBBY && it > tournament.prizePool }
            Row(Modifier.fillMaxWidth().a1DashedDividerTop().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    SmallMutedText(localized(TextKey.EntryFee))
                    CoinAmount(tournament.entryFee.toLong())
                }
                Column(horizontalAlignment = Alignment.End) {
                    SmallMutedText(localized(if (projectedPrize != null) TextKey.TournamentPoolNow else TextKey.Prize))
                    CoinAmount(tournament.prizePool.toLong())
                }
            }
            projectedPrize?.let { SmallMutedText(localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(it))) }
        }
    }
}

private fun Modifier.a1DashedDividerTop(): Modifier = this.drawBehind {
    drawLine(
        A1Palette.SurfaceAlt2,
        Offset(0f, 1.dp.toPx()),
        Offset(size.width, 1.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    )
}

/** Thẻ "Trận tiếp theo: vs X" (thiết kế "Giải đang diễn ra"); cũng dùng cho trạng thái chờ vòng sau / đã bị loại. */
@Composable
private fun TournamentStatusCard(title: String, subtitle: String, live: Boolean, eliminated: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(if (eliminated) "tournament_eliminated" else "tournament_next_match")
            .a1Card(border = if (eliminated) A1Palette.Line else A1Palette.Blue2)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (eliminated) A1IconTile(Icons.Rounded.EmojiEvents, A1Palette.SurfaceAlt2, A1Palette.Muted)
        else A1IconTile(Icons.Rounded.SportsEsports, A1Palette.Blue2)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (live) A1Palette.RedText else A1Palette.Muted
            )
        }
    }
}

/** "m:ss" còn lại trước khi trận giải tự bắt đầu. */
private fun readyCountdown(remainingMillis: Long): String {
    val seconds = ((remainingMillis.coerceAtLeast(0L) + 999L) / 1_000L)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/** Thiết kế "Giải đang diễn ra": thẻ "Trận tiếp theo: vs X · Bắt đầu sau 0:45" và nút vàng SẴN SÀNG. */
@Composable
private fun TournamentReadyCard(
    opponentName: String,
    remainingMillis: Long,
    iAmReady: Boolean,
    opponentReady: Boolean,
    enabled: Boolean,
    onReady: () -> Unit
) {
    val time = readyCountdown(remainingMillis)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TournamentStatusCard(
            title = localized(TextKey.TournamentNextMatch, "name" to opponentName),
            subtitle = when {
                iAmReady -> localized(TextKey.TournamentWaitingOpponentReady, "name" to opponentName, "time" to time)
                opponentReady -> localized(TextKey.TournamentOpponentReadyStarts, "name" to opponentName, "time" to time)
                else -> localized(TextKey.TournamentStartsIn, "time" to time)
            },
            live = false
        )
        ArcadeActionButton(
            label = localized(if (iAmReady) TextKey.TournamentReadyDoneCaps else TextKey.TournamentReadyCaps),
            onClick = onReady,
            enabled = enabled && !iAmReady,
            icon = if (iAmReady) Icons.Rounded.CheckCircle else null,
            style = ArcadeActionStyle.GOLD,
            large = true,
            modifier = Modifier.fillMaxWidth().testTag("tournament_ready")
        )
    }
}

/** Nhắc khi trận giải chờ SẴN SÀNG mà người chơi đang ở màn khác (kết quả trận, sảnh…). */
@Composable
fun TournamentReadyPromptDialog(
    opponentName: String,
    deadlineEpochMillis: Long,
    serverClock: com.hienthai.fastowin.state.ServerClock?,
    onReady: () -> Unit,
    onViewBracket: () -> Unit,
    onDismiss: () -> Unit,
    nowEpochMillis: Long? = null
) {
    val now = rememberClockMillis(serverClock, nowEpochMillis, deadlineMillis = deadlineEpochMillis)
    com.hienthai.fastowin.ui.components.ArcadeDialog(
        title = localized(TextKey.TournamentReadyPromptTitle),
        subtitle = localized(TextKey.TournamentReadyPromptBody, "name" to opponentName, "time" to readyCountdown(deadlineEpochMillis - now)),
        onDismissRequest = onDismiss,
        heroIcon = Icons.Rounded.SportsEsports,
        heroTone = com.hienthai.fastowin.ui.components.A1HeroTone.BLUE,
        modifier = Modifier.testTag("tournament_ready_prompt")
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadeActionButton(
                label = localized(TextKey.TournamentReadyCaps),
                onClick = onReady,
                style = ArcadeActionStyle.GOLD,
                large = true,
                modifier = Modifier.fillMaxWidth().testTag("tournament_ready_prompt_ready")
            )
            ArcadeActionButton(
                label = localized(TextKey.ViewBracket),
                onClick = onViewBracket,
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth().testTag("tournament_ready_prompt_bracket")
            )
        }
    }
}

/** Trận ở vòng trước đưa người chơi vào ô [slot] (0 = trên, 1 = dưới) của [match]; server ghép winners[index * 2 + slot]. */
private fun TournamentSnapshot.feederMatch(match: TournamentMatchSnapshot, slot: Int): TournamentMatchSnapshot? {
    if (match.round <= 1) return null
    val index = matches.filter { it.round == match.round }.sortedBy { it.position }.indexOfFirst { it.matchId == match.matchId }
    if (index < 0) return null
    return matches.filter { it.round == match.round - 1 }.sortedBy { it.position }.getOrNull(index * 2 + slot)
}

/** Tên cho một ô nhánh đấu chưa có người: người thắng trận trước nếu đã xong, không thì "Thắng A – B". */
@Composable
private fun tournamentSlotName(feeder: TournamentMatchSnapshot, names: Map<String, String>): String? {
    feeder.winnerPlayerId?.let { winner -> return names[winner] }
    val a = feeder.playerOneId?.let { names[it] } ?: return null
    val b = feeder.playerTwoId?.let { names[it] } ?: return null
    return localized(TextKey.TournamentWinnerOfMatch, "a" to a, "b" to b)
}

/** Đối thủ vòng sau: người thắng trận kia nếu đã xong, không thì "A hoặc B". */
@Composable
private fun tournamentOpponentName(sibling: TournamentMatchSnapshot, names: Map<String, String>): String? {
    sibling.winnerPlayerId?.let { winner -> return names[winner] }
    val a = sibling.playerOneId?.let { names[it] } ?: return null
    val b = sibling.playerTwoId?.let { names[it] } ?: return null
    return localized(TextKey.TournamentOpponentEither, "a" to a, "b" to b)
}

@Composable
private fun ParticipantRow(
    participant: com.hienthai.fastowin.protocol.TournamentPlayerSnapshot?,
    isMe: Boolean,
    showDivider: Boolean,
    onOpen: () -> Unit,
    avatarId: String? = null,
    frameId: String = "frame_default"
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (isMe) A1Palette.Highlight else Color.Transparent)
            .then(if (participant != null && !isMe) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
            .a1DashedDivider(showDivider)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (participant != null) {
            com.hienthai.fastowin.ui.components.PlayerAvatar(participant.displayName, avatarId, participant.playerId, frameId, size = 40.dp)
        } else {
            A1IconTile(Icons.Rounded.GroupAdd, Color.White, A1Palette.Muted, size = 40.dp, radius = 12.dp, iconSize = 20.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(
                participant?.displayName ?: localized(TextKey.WaitingForPlayerEllipsis),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = if (participant != null) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (participant != null) A1Palette.Ink else A1Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (participant?.isCheckedIn == true) SmallMutedText(localized(TextKey.TournamentCheckedIn))
        }
        if (isMe) A1Tag(localized(TextKey.You), A1TagTone.YELLOW)
        if (participant?.isHost == true) A1Tag(localized(TextKey.TournamentHost), A1TagTone.PURPLE)
        if (participant != null) OnlineStatusIndicator(participant.isOnline)
    }
}

/** Nhánh đấu: mỗi vòng một nhãn, các trận xếp lưới 2 cột (thẻ nhỏ viền mỏng, người thắng chữ đậm + cúp). */
@Composable
private fun TournamentBracket(tournament: TournamentSnapshot, myId: String? = null) {
    val names = tournament.players.associate { it.playerId to it.displayName }
    val roundNumbers = tournament.matches.map(TournamentMatchSnapshot::round).distinct().sorted()
    val finalRound = roundNumbers.maxOrNull() ?: 1
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        roundNumbers.forEach { round ->
            val matches = tournament.matches.filter { it.round == round }.sortedBy(TournamentMatchSnapshot::position)
            val isFinal = round == finalRound
            Text(
                tournamentRoundLabel(round, finalRound),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.ExtraBold,
                color = if (isFinal) A1TagTone.YELLOW.content else A1Palette.Muted
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (matches.size > 1 && maxWidth >= 300.dp) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    matches.chunked(columns).forEach { rowMatches ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowMatches.forEach { match ->
                                Box(Modifier.weight(1f)) { TournamentMatchCard(tournament, match, names, myId, isFinal) }
                            }
                            repeat(columns - rowMatches.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        tournament.championPlayerId?.let { championId ->
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Gold, modifier = Modifier.size(24.dp))
                Text(
                    localized(TextKey.ChampionCompact, "player" to (names[championId] ?: localized(TextKey.Player))),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Ink
                )
            }
        }
    }
}

@Composable
private fun tournamentRoundLabel(round: Int, finalRound: Int): String = when (round) {
    finalRound -> localized(TextKey.FinalRound)
    finalRound - 1 -> localized(TextKey.SemifinalRound)
    finalRound - 2 -> localized(TextKey.QuarterfinalRound)
    finalRound - 3 -> localized(TextKey.RoundOfSixteen)
    else -> localized(TextKey.RoundNumber, "round" to round)
}

@Composable
private fun TournamentMatchCard(tournament: TournamentSnapshot, match: TournamentMatchSnapshot, names: Map<String, String>, myId: String?, isFinal: Boolean) {
    val isPlaying = match.phase == TournamentMatchPhase.PLAYING
    val mine = myId != null && (match.playerOneId == myId || match.playerTwoId == myId)
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (mine) A1Palette.Highlight else Color.White, shape)
            .border(2.dp, when {
                isPlaying -> A1Palette.Red2
                isFinal -> A1TagTone.YELLOW.border
                else -> A1Palette.Line
            }, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(match.playerOneId, match.playerTwoId).forEachIndexed { slot, playerId ->
            val feeder = if (playerId == null) tournament.feederMatch(match, slot) else null
            TournamentPlayerLine(
                playerId ?: feeder?.winnerPlayerId,
                match.winnerPlayerId,
                names,
                placeholder = feeder?.let { tournamentSlotName(it, names) },
                score = if (slot == 0) match.playerOneScore else match.playerTwoScore
            )
        }
        Text(
            when (match.phase) {
                TournamentMatchPhase.PENDING -> localized(TextKey.MatchPending)
                TournamentMatchPhase.PLAYING -> localized(TextKey.MatchPlaying)
                TournamentMatchPhase.FINISHED -> localized(TextKey.MatchFinished)
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = when (match.phase) {
                TournamentMatchPhase.PLAYING -> A1Palette.RedText
                TournamentMatchPhase.FINISHED -> A1Palette.GreenText
                TournamentMatchPhase.PENDING -> A1Palette.Muted
            }
        )
    }
}

@Composable
private fun TournamentPlayerLine(
    playerId: String?,
    winnerId: String?,
    names: Map<String, String>,
    placeholder: String? = null,
    /** Điểm cuối trận (thiết kế "Giải đang diễn ra": tên bên trái, điểm bên phải, người thắng chữ đậm). */
    score: Int? = null
) {
    val isWinner = playerId != null && playerId == winnerId
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            playerId?.let { names[it] } ?: placeholder ?: localized(TextKey.WaitingEllipsis),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (playerId == null) A1Palette.Muted else A1Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (score != null) {
            Text(
                score.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = A1Palette.Ink
            )
        } else if (isWinner) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Gold, modifier = Modifier.size(16.dp))
        }
    }
}

/** Kết quả giải: cúp vàng, "VÔ ĐỊCH!" (hoặc tên nhà vô địch), thẻ hạng và giải thưởng. */
@Composable
private fun TournamentResultCard(tournament: TournamentSnapshot, myId: String?, names: Map<String, String>) {
    val championId = tournament.championPlayerId
    val iWon = championId != null && championId == myId
    Column(
        Modifier.fillMaxWidth().testTag("tournament_result"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Gold, modifier = Modifier.size(96.dp))
        A1OutlinedText(
            if (iWon) localized(TextKey.TournamentChampionCaps)
            else localized(TextKey.ChampionName, "player" to (championId?.let { names[it] } ?: localized(TextKey.TournamentUpdating))),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
            outline = A1Palette.YellowDeep,
            textAlign = TextAlign.Center
        )
        Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tournament.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                if (iWon) A1Tag(localized(TextKey.TournamentRankTag, "rank" to 1, "max" to tournament.maxPlayers), A1TagTone.YELLOW)
            }
            if (tournament.prizePool > 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(localized(TextKey.Prize), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
                    CoinAmount(tournament.prizePool.toLong(), 22.dp, 20.sp)
                }
                if (iWon) SmallMutedText(localized(TextKey.TournamentPrizeAwarded, "prize" to fullNumber(tournament.prizePool.toLong())))
            }
        }
    }
}

// ---------------------------------------------------------------- Lời mời, lịch sử, phụ trợ

@Composable
private fun InvitationCard(invitation: TournamentInvitationSnapshot, onRespond: (String, Boolean) -> Unit, now: Long) {
    Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A1IconTile(Icons.Rounded.EmojiEvents, A1Palette.Yellow2, A1YellowInk)
            Column(Modifier.weight(1f)) {
                Text(invitation.tournamentName, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                SmallMutedText(localized(TextKey.TournamentInviteCompact, "host" to invitation.hostDisplayName, "mode" to invitation.gameMode.title(), "players" to invitation.maxPlayers))
            }
        }
        InvitationDetails(invitation, now)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadeActionButton(
                label = localized(TextKey.Decline),
                onClick = { onRespond(invitation.invitationId, false) },
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.weight(1f)
            )
            ArcadeActionButton(
                label = localized(TextKey.JoinTournament),
                onClick = { onRespond(invitation.invitationId, true) },
                enabled = LocalNewOnlineIntentAllowed.current &&
                    (invitation.schedule?.registrationClosesAtEpochMillis?.let { now < it } ?: true),
                style = ArcadeActionStyle.GOLD,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InvitationDetails(invitation: TournamentInvitationSnapshot, now: Long) {
    if (invitation.entryFee == 0) A1Tag(localized(TextKey.Free), A1TagTone.GREEN)
    else {
        Text(
            localized(TextKey.PublicTournamentEntryFee, "fee" to invitation.entryFee),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
            fontWeight = FontWeight.ExtraBold,
            color = A1Palette.Ink
        )
        SmallMutedText(localized(TextKey.TournamentPrizeAtCapacity, "count" to fullNumber(tournamentPrizeAtCapacity(invitation.entryFee, invitation.maxPlayers))))
    }
    invitation.schedule?.let {
        TournamentSchedulePanel(it, now, invitation.maxPlayers, showCountdown = false)
        if (now >= it.registrationClosesAtEpochMillis) SmallMutedText(localized(TextKey.TournamentRegistrationClosed))
    }
}

@Composable
private fun TournamentHistoryCard(tournament: TournamentSnapshot, initiallyExpanded: Boolean = false) {
    val champion = tournament.players.firstOrNull { it.playerId == tournament.championPlayerId }?.displayName
    var expanded by remember(tournament.tournamentId) { mutableStateOf(initiallyExpanded) }
    Column(
        Modifier
            .fillMaxWidth()
            .a1SoftCard()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button) { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tournament.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            A1Tag(tournament.phase.label(), if (tournament.phase == TournamentPhase.CANCELLED) A1TagTone.INK else A1TagTone.BLUE)
        }
        SmallMutedText(tournament.gameMode.title())
        if (tournament.schedule != null && tournament.phase == TournamentPhase.CANCELLED) {
            SmallMutedText(localized(TextKey.TournamentCancelledRefund))
            val entries = (tournament.players + tournament.recordedPlayers).distinctBy { it.playerId }
            SmallMutedText(localized(TextKey.TournamentRecordedParticipants, "players" to entries.joinToString { it.displayName }))
        }
        champion?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = A1Palette.Gold, modifier = Modifier.size(18.dp))
                Text(localized(TextKey.ChampionCompact, "player" to it), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
        }
        if (tournament.phase == TournamentPhase.FINISHED && tournament.prizePool > 0) {
            SmallMutedText(localized(TextKey.TournamentPrizeTotal, "count" to fullNumber(tournament.prizePool.toLong())))
        }
        Text(
            localized(if (expanded) TextKey.HideBracket else TextKey.ViewBracket),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.Bold,
            color = A1Palette.Blue2
        )
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            TournamentBracket(tournament)
        }
    }
}

/** Tiêu đề nhóm trên nền trời (chữ trắng viền navy). */
@Composable
private fun SectionLabel(text: String) {
    A1OutlinedText(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 24.sp),
        outlineWidth = 2.5.dp,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() }
    )
}

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, modifier = Modifier.semantics { heading() })
}

@Composable
private fun InfoCard(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().a1SoftCard().padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        fontWeight = FontWeight.SemiBold,
        color = A1Palette.Muted
    )
}

@Composable
private fun MessageCard(message: String, isError: Boolean) {
    Text(
        message,
        modifier = Modifier
            .fillMaxWidth()
            .a1SoftCard(background = if (isError) Color(0xFFFFF4F4) else Color(0xFFEEF5FF))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (isError) A1Palette.RedText else A1Palette.Ink
    )
}

@Composable
private fun ProtocolGameMode.title(): String = localized(when (this) {
    ProtocolGameMode.ORDER -> TextKey.ModeClassicTitle
    ProtocolGameMode.RANDOM_TARGET -> TextKey.ModeRandomTitle
    ProtocolGameMode.TIME_BONUS -> TextKey.ModeTimeBonusTitle
    ProtocolGameMode.SPEED_UP -> TextKey.ModeSpeedUpTitle
    ProtocolGameMode.SURVIVAL -> TextKey.ModeSurvivalTitle
    ProtocolGameMode.COMBO -> TextKey.ModeComboTitle
    ProtocolGameMode.TIME_ATTACK -> TextKey.ModeTimeAttackTitle
    ProtocolGameMode.TEAM_2V2 -> TextKey.ModeTeamTitle
})

@Composable
private fun TournamentPhase.label(): String = localized(when (this) {
    TournamentPhase.LOBBY -> TextKey.TournamentPhaseLobby
    TournamentPhase.RUNNING -> TextKey.TournamentPhaseRunning
    TournamentPhase.FINISHED -> TextKey.TournamentPhaseFinished
    TournamentPhase.CANCELLED -> TextKey.TournamentPhaseCancelled
})
