package com.example.features.chat

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.remote.DeveloperControlStore
import com.example.remote.ProRestrictionTrigger
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.ImageCompressionUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatRoomScreen(
    viewModel: MemberChatViewModel,
    isClubLounge: Boolean,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler {
        onNavigateBack()
    }

    var showRoomInfo by remember { mutableStateOf(false) }
    var lightboxMessage by remember { mutableStateOf<ChatMessageUi?>(null) }
    var deleteCandidate by remember { mutableStateOf<ChatMessageUi?>(null) }
    var blockCandidate by remember { mutableStateOf<Pair<String, String>?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var newWhileScrolledUp by remember { mutableIntStateOf(0) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachGalleryPhoto(context, uri.toString())
        }
    }

    val roomKey = if (isClubLounge) ChatDomainUtils.ROOM_CLUB_LOUNGE else state.activeThreadId.orEmpty()
    val messages = if (isClubLounge) state.loungeMessages else state.directMessages
    val timeline = if (isClubLounge) state.loungeTimeline else state.directTimeline
    val sharedPhotos = if (isClubLounge) state.loungeSharedPhotos else state.directSharedPhotos
    val canLoadEarlier = if (isClubLounge) state.canLoadEarlierLounge else state.canLoadEarlierDirect
    val isLoadingEarlier = if (isClubLounge) state.isLoadingEarlierLounge else state.isLoadingEarlierDirect
    val pinnedMessageId = if (isClubLounge) state.loungePinnedMessageId else state.activeDmPinnedMessageId
    val pinnedPreviewText = if (isClubLounge) state.loungePinnedPreviewText else state.activeDmPinnedPreviewText
    val isMuted = if (isClubLounge) state.isLoungeMuted else state.activeDmMuted
    val draftText = state.draftsByRoom[roomKey].orEmpty()

    val listState = rememberLazyListState()
    val isAtBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) true
            else (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= total - 2
        }
    }

    fun jumpToMessage(targetId: String?) {
        if (targetId.isNullOrBlank()) return
        val rowOffset = if (canLoadEarlier) 1 else 0
        val timelineIndex = timeline.indexOfFirst {
            it is ChatTimelineRow.MessageBubble && it.message.id == targetId
        }
        if (timelineIndex >= 0) {
            scope.launch {
                listState.animateScrollToItem(timelineIndex + rowOffset)
                highlightedMessageId = targetId
                delay(1500L)
                if (highlightedMessageId == targetId) {
                    highlightedMessageId = null
                }
            }
        }
    }

    // Track message arrival & keep pinned to bottom when appropriate
    var prevLastMessageId by remember(roomKey) { mutableStateOf<String?>(null) }
    var initialScrollDone by remember(roomKey) { mutableStateOf(false) }

    LaunchedEffect(roomKey, messages.size, messages.lastOrNull()?.id) {
        val newest = messages.lastOrNull()
        if (timeline.isNotEmpty()) {
            if (!initialScrollDone) {
                initialScrollDone = true
                listState.scrollToItem(timeline.lastIndex + if (canLoadEarlier) 1 else 0)
            } else if (newest != null && newest.id != prevLastMessageId) {
                if (newest.isMine || isAtBottom) {
                    listState.animateScrollToItem(timeline.lastIndex + if (canLoadEarlier) 1 else 0)
                    newWhileScrolledUp = 0
                    viewModel.markActiveRoomReadNow()
                } else {
                    newWhileScrolledUp += 1
                }
            }
        }
        prevLastMessageId = newest?.id
    }

    LaunchedEffect(isAtBottom) {
        if (isAtBottom && newWhileScrolledUp > 0) {
            newWhileScrolledUp = 0
            viewModel.markActiveRoomReadNow()
        }
    }

    // Keep latest messages visible above the keyboard when IME expands
    val isImeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && !wasImeVisible && timeline.isNotEmpty() && isAtBottom) {
            delay(60L)
            listState.animateScrollToItem(timeline.lastIndex + if (canLoadEarlier) 1 else 0)
        }
        wasImeVisible = isImeVisible
    }

    LaunchedEffect(state.inRoomSearchVisible, state.inRoomMatchCursor, state.inRoomMatchMessageIds) {
        if (state.inRoomSearchVisible && state.inRoomMatchMessageIds.isNotEmpty()) {
            val matchId = state.inRoomMatchMessageIds.getOrNull(state.inRoomMatchCursor)
            jumpToMessage(matchId)
        }
    }

    val studioBrush = rememberChatStudioBackdropBrush()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(studioBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Single Top Inset Owner: Room Header
            ChatRoomHeader(
                isClubLounge = isClubLounge,
                loungeOnlineCount = state.loungeOnlineCount,
                partner = state.activeDmPartner,
                partnerOnline = state.activeDmOnline,
                partnerTyping = state.activeDmTyping,
                onBack = onNavigateBack,
                onToggleSearch = viewModel::toggleInRoomSearch,
                onOpenInfo = { showRoomInfo = true }
            )

            // In-Chat Search Bar
            AnimatedVisibility(visible = state.inRoomSearchVisible) {
                InRoomSearchBar(
                    query = state.inRoomSearchQuery,
                    matchCount = state.inRoomMatchMessageIds.size,
                    matchCursor = state.inRoomMatchCursor,
                    onQueryChange = viewModel::updateInRoomSearchQuery,
                    onStep = viewModel::stepInRoomSearchMatch,
                    onClose = viewModel::toggleInRoomSearch
                )
            }

            // Pinned Message Banner
            AnimatedVisibility(visible = !pinnedPreviewText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { jumpToMessage(pinnedMessageId) }
                        .testTag("chat_pinned_banner"),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 1.dp
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = pinnedPreviewText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::unpinActiveRoomMessage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_unpin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_unpin_message),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            // Club Lounge Moderator Notice Strip (from Developer Studio)
            val moderatorNoticeBanner = if (isClubLounge) {
                state.loungePinnedModeratorNotice.ifBlank { state.loungeNoticeText }
            } else {
                ""
            }
            AnimatedVisibility(visible = moderatorNoticeBanner.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_lounge_moderator_notice"),
                    color = semantic.infoCyanContainer,
                    border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.32f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Club Lounge notice",
                            tint = semantic.infoCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = moderatorNoticeBanner,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Dismissible Error Banner
            state.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.alertCoralContainer,
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = semantic.alertCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = viewModel::clearError,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = semantic.alertCoral,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Timeline Area + Scroll-to-Bottom Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
            ) {
                if (state.isLoading && messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (timeline.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.Forum,
                            title = if (isClubLounge) "Club Lounge Quiet" else "Start Chat",
                            subtitle = if (isClubLounge) {
                                "Say hello or share progress."
                            } else {
                                "Message ${state.activeDmPartner?.memberName ?: "member"}."
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(if (isClubLounge) "chat_lounge_timeline" else "chat_dm_timeline"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (canLoadEarlier) {
                            item(key = "load_earlier_btn") {
                                LoadEarlierMessagesButton(
                                    isLoading = isLoadingEarlier,
                                    onClick = {
                                        if (isClubLounge) viewModel.loadEarlierLoungeMessages()
                                        else viewModel.loadEarlierDirectMessages()
                                    }
                                )
                            }
                        }

                        items(
                            items = timeline,
                            key = { it.rowKey }
                        ) { row ->
                            when (row) {
                                is ChatTimelineRow.DateHeader -> {
                                    ChatTimelineDatePill(
                                        label = row.label,
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                is ChatTimelineRow.UnreadDivider -> {
                                    ChatUnreadDividerPill(
                                        unreadCount = row.unreadCount,
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                is ChatTimelineRow.MessageBubble -> {
                                    ChatMessageBubbleRow(
                                        row = row,
                                        isDirectMessage = !isClubLounge,
                                        isHighlighted = highlightedMessageId == row.message.id,
                                        onSwipeReply = viewModel::startReply,
                                        onToggleReaction = viewModel::toggleReaction,
                                        onPinMessage = viewModel::pinMessage,
                                        onEditMessage = viewModel::startEditMessage,
                                        onDeleteRequest = { deleteCandidate = it },
                                        onOpenPhoto = { lightboxMessage = it },
                                        onJumpToMessage = { targetId -> jumpToMessage(targetId) },
                                        onBlockUser = { msg ->
                                            blockCandidate = msg.senderId to msg.senderName
                                        },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Scroll-to-Bottom Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isAtBottom && timeline.isNotEmpty(),
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 14.dp)
                ) {
                    Surface(
                        onClick = {
                            scope.launch {
                                val lastIdx = (timeline.lastIndex + if (canLoadEarlier) 1 else 0).coerceAtLeast(0)
                                listState.animateScrollToItem(lastIdx)
                                newWhileScrolledUp = 0
                                viewModel.markActiveRoomReadNow()
                            }
                        },
                        shape = CircleShape,
                        color = semantic.modalSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 6.dp,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_scroll_bottom_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = stringResource(R.string.cd_chat_scroll_bottom),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            if (newWhileScrolledUp > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = newWhileScrolledUp.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Single-Owner IME + NavigationBars Composer (or Blocked/Read-Only Bar)
            if (isClubLounge && state.clubLoungeReadOnly && !state.isDeveloperOwner && !state.isProMember) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("chat_lounge_readonly_banner"),
                    color = semantic.warningAmberContainer,
                    border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Read only mode",
                            tint = semantic.warningAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Read-only (Admins & Pro).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.canPromptChatReadOnlyPro) {
                            Button(
                                onClick = {
                                    DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CHAT_READ_ONLY)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_readonly_upgrade_pro_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(state.proUpgradeCtaLabel)
                            }
                        }
                    }
                }
            } else if (!isClubLounge && state.isActiveDmPartnerBlocked && state.activeDmPartner != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars),
                    color = semantic.alertCoralContainer,
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "You blocked ${state.activeDmPartner?.memberName ?: "this member"}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.alertCoral
                            )
                            Text(
                                text = "Unblock to send or view new messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { state.activeDmPartner?.userId?.let { viewModel.unblockUser(it) } },
                            modifier = Modifier.testTag("chat_unblock_partner_button")
                        ) {
                            Text("Unblock", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                ChatComposerBar(
                    isClubLounge = isClubLounge,
                    draftText = draftText,
                    isSending = state.isSending,
                    isCompressingPhoto = state.isCompressingPhoto,
                    replyTarget = state.activeReplyTarget,
                    isEditing = state.editingMessageId != null,
                    maxEditMinutes = state.maxChatEditMinutes,
                    pendingPhotoDataUri = state.pendingPhotoDataUri,
                    pendingWorkoutCardSummary = state.pendingWorkoutCardSummary,
                    onDraftChanged = viewModel::onDraftChanged,
                    onPickGalleryPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleProgressCard = viewModel::toggleAttachTodayProgress,
                    onClearReply = viewModel::cancelReply,
                    onCancelEdit = viewModel::cancelEdit,
                    onClearPhoto = viewModel::clearPendingPhoto,
                    onClearProgressCard = viewModel::clearPendingWorkoutCard,
                    onSubmit = {
                        viewModel.submitActiveMessage {
                            scope.launch {
                                if (timeline.isNotEmpty()) {
                                    listState.animateScrollToItem(timeline.lastIndex + if (canLoadEarlier) 1 else 0)
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showRoomInfo) {
        RoomInfoBottomSheet(
            isClubLounge = isClubLounge,
            onlineCount = state.loungeOnlineCount,
            partner = state.activeDmPartner,
            isMuted = isMuted,
            isPartnerBlocked = state.isActiveDmPartnerBlocked,
            sharedPhotos = sharedPhotos,
            onToggleMute = viewModel::toggleActiveRoomMuted,
            onToggleBlockPartner = {
                val partner = state.activeDmPartner
                if (partner != null) {
                    if (state.isActiveDmPartnerBlocked) {
                        viewModel.unblockUser(partner.userId)
                    } else {
                        showRoomInfo = false
                        blockCandidate = partner.userId to partner.memberName
                    }
                }
            },
            onOpenPhoto = { msg ->
                showRoomInfo = false
                lightboxMessage = msg
            },
            onDismiss = { showRoomInfo = false }
        )
    }

    lightboxMessage?.let { photoMsg ->
        ChatPhotoLightboxDialog(
            message = photoMsg,
            onDismiss = { lightboxMessage = null }
        )
    }

    deleteCandidate?.let { candidate ->
        DeleteMessageConfirmDialog(
            onConfirm = {
                viewModel.deleteActiveRoomMessage(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }

    blockCandidate?.let { (targetUid, targetName) ->
        AlertDialog(
            onDismissRequest = { blockCandidate = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Block $targetName?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Hide all Lounge & DM messages from $targetName? You can unblock anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.blockUser(targetUid)
                        blockCandidate = null
                        if (!isClubLounge && state.activeDmPartner?.userId == targetUid) {
                            onNavigateBack()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("chat_confirm_block_button")
                ) {
                    Text("Block", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { blockCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatRoomHeader(
    isClubLounge: Boolean,
    loungeOnlineCount: Int,
    partner: ChatMemberSummary?,
    partnerOnline: Boolean,
    partnerTyping: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenInfo: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val headerAccent by animateColorAsState(
        targetValue = if (isClubLounge) MaterialTheme.colorScheme.primary else semantic.infoCyan,
        animationSpec = tween(320),
        label = "chat_header_accent"
    )
    val statusBadgeColor by animateColorAsState(
        targetValue = when {
            isClubLounge && loungeOnlineCount > 0 -> semantic.activeGreen
            !isClubLounge && partnerTyping -> headerAccent
            !isClubLounge && partnerOnline -> semantic.activeGreen
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(260),
        label = "chat_header_status_color"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(3f),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.97f),
        shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            headerAccent.copy(alpha = if (semantic.isDark) 0.12f else 0.07f),
                            Color.Transparent,
                            semantic.infoCyan.copy(alpha = if (semantic.isDark) 0.08f else 0.04f)
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_room_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_button),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenInfo)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("chat_room_header_info"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isClubLounge) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.2.dp, headerAccent.copy(alpha = 0.45f)),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(
                                    modifier = Modifier.background(
                                        Brush.linearGradient(
                                            listOf(
                                                headerAccent.copy(alpha = 0.24f),
                                                semantic.infoCyan.copy(alpha = 0.16f)
                                            )
                                        )
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Forum,
                                        contentDescription = null,
                                        tint = headerAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            OnlinePulseDot(
                                isOnline = loungeOnlineCount > 0,
                                size = 10.dp,
                                borderColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.chat_lounge_tab),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            AnimatedContent(
                                targetState = loungeOnlineCount,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                                        (fadeOut(tween(120)) + slideOutVertically { -it / 3 })
                                },
                                label = "lounge_online_count_anim"
                            ) { count ->
                                Text(
                                    text = "$count online in club",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = statusBadgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = if (partnerOnline) 1.5.dp else 1.dp,
                                    color = if (partnerOnline) {
                                        semantic.activeGreen.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    }
                                ),
                                shadowElevation = 2.dp
                            ) {
                                Box(modifier = Modifier.padding(2.dp)) {
                                    MemberAvatar(
                                        fullName = partner?.memberName ?: "Club Member",
                                        avatarUri = partner?.avatarData,
                                        size = 38.dp
                                    )
                                }
                            }
                            OnlinePulseDot(
                                isOnline = partnerOnline,
                                size = 10.dp,
                                borderColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = partner?.memberName ?: "Direct Message",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val partnerStatusKey = when {
                                partnerTyping -> "typing"
                                partnerOnline -> "online"
                                (partner?.streakDays ?: 0) > 0 -> "streak_${partner?.streakDays}"
                                else -> "offline"
                            }
                            AnimatedContent(
                                targetState = partnerStatusKey,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                                        (fadeOut(tween(120)) + slideOutVertically { -it / 3 })
                                },
                                label = "dm_partner_status_anim"
                            ) { key ->
                                if (key == "typing") {
                                    TypingDotsIndicator()
                                } else {
                                    val statusText = when {
                                        key == "online" -> "Online now"
                                        key.startsWith("streak_") -> "${partner?.streakDays}d streak"
                                        else -> "Offline"
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = statusBadgeColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_room_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_chat_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onOpenInfo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_room_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_chat_room_info),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                headerAccent.copy(alpha = 0.45f),
                                semantic.infoCyan.copy(alpha = 0.32f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun InRoomSearchBar(
    query: String,
    matchCount: Int,
    matchCursor: Int,
    onQueryChange: (String) -> Unit,
    onStep: (Int) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_search_room_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_room_search_input")
                )
                if (query.isNotBlank()) {
                    val countText = if (matchCount == 0) "0 / 0" else "${matchCursor + 1} / $matchCount"
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onStep(-1) },
                        enabled = matchCount > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_search_prev")
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                    }
                    IconButton(
                        onClick = { onStep(1) },
                        enabled = matchCount > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_search_next")
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close search")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatComposerBar(
    isClubLounge: Boolean,
    draftText: String,
    isSending: Boolean,
    isCompressingPhoto: Boolean,
    replyTarget: ChatReplyTarget?,
    isEditing: Boolean,
    maxEditMinutes: Int,
    pendingPhotoDataUri: String?,
    pendingWorkoutCardSummary: String?,
    onDraftChanged: (String) -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onToggleProgressCard: () -> Unit,
    onClearReply: () -> Unit,
    onCancelEdit: () -> Unit,
    onClearPhoto: () -> Unit,
    onClearProgressCard: () -> Unit,
    onSubmit: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var showAttachMenu by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var isInputFocused by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible
    val quickEmojis = remember {
        listOf("🔥", "💪", "🙌", "👏", "❤️", "⚡", "🏆", "💯", "👊", "🥳", "🥗", "🏃")
    }

    val canSend = if (isEditing) {
        draftText.isNotBlank() && !isSending
    } else {
        (draftText.isNotBlank() || !pendingPhotoDataUri.isNullOrBlank() || !pendingWorkoutCardSummary.isNullOrBlank()) &&
            !isSending && !isCompressingPhoto
    }

    val showQuickPrompts = isClubLounge &&
        draftText.isEmpty() &&
        !isEditing &&
        pendingPhotoDataUri == null &&
        pendingWorkoutCardSummary == null &&
        !isImeVisible &&
        !isInputFocused

    val sendScale by animateFloatAsState(
        targetValue = if (canSend || isSending) 1f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chat_send_btn_scale"
    )
    val emojiSpinScale by animateFloatAsState(
        targetValue = if (showEmojiBar) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chat_emoji_scale"
    )
    val pillShadow by animateDpAsState(
        targetValue = if (isInputFocused || canSend || showEmojiBar) 12.dp else 7.dp,
        animationSpec = tween(220),
        label = "chat_pill_shadow"
    )
    val pillBorderColor by animateColorAsState(
        targetValue = when {
            isEditing -> semantic.warningAmber.copy(alpha = 0.72f)
            isInputFocused || showEmojiBar || canSend -> MaterialTheme.colorScheme.primary.copy(alpha = 0.68f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
        },
        animationSpec = tween(220),
        label = "chat_pill_border"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.28f to MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                    1.0f to MaterialTheme.colorScheme.background
                )
            )
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(top = 4.dp, bottom = 6.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Reply Quote Preview
            AnimatedVisibility(
                visible = replyTarget != null,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                if (replyTarget != null) {
                    ComposerBannerStrip(
                        icon = null,
                        accent = MaterialTheme.colorScheme.primary,
                        title = "Replying to ${replyTarget.senderName}",
                        subtitle = replyTarget.snippet,
                        onClear = onClearReply
                    )
                }
            }

            // Edit Mode Preview
            AnimatedVisibility(
                visible = isEditing,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                ComposerBannerStrip(
                    icon = Icons.Rounded.Edit,
                    accent = semantic.warningAmber,
                    title = "Editing message",
                    subtitle = "Edit within ${maxEditMinutes}m",
                    onClear = onCancelEdit
                )
            }

            // Pending Photo Thumbnail
            AnimatedVisibility(
                visible = isCompressingPhoto || !pendingPhotoDataUri.isNullOrBlank(),
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCompressingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Preparing photo...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (pendingPhotoDataUri != null) {
                        val thumb = remember(pendingPhotoDataUri) {
                            ImageCompressionUtils.decodeBase64DataUri(pendingPhotoDataUri)?.asImageBitmap()
                        }
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = stringResource(R.string.cd_chat_photo_attachment),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Photo ready",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add caption",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClearPhoto,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo")
                        }
                    }
                }
            }

            // Pending Today's Progress Card
            AnimatedVisibility(
                visible = !pendingWorkoutCardSummary.isNullOrBlank(),
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                if (!pendingWorkoutCardSummary.isNullOrBlank()) {
                    ComposerBannerStrip(
                        icon = Icons.Rounded.FitnessCenter,
                        accent = semantic.infoCyan,
                        title = "Progress Card Attached",
                        subtitle = pendingWorkoutCardSummary,
                        onClear = onClearProgressCard
                    )
                }
            }

            // Quick Prompts: smoothly collapse when keyboard opens or input is focused
            AnimatedVisibility(
                visible = showQuickPrompts,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ClubQuickPrompts) { prompt ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                            shadowElevation = 2.dp,
                            onClick = { onDraftChanged(prompt) }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Quick Emoji Bar: toggled from the capsule smile icon
            AnimatedVisibility(
                visible = showEmojiBar,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 4.dp
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_quick_emoji_bar"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(quickEmojis) { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                onClick = {
                                    if (draftText.length < 498) {
                                        onDraftChanged(draftText + emoji)
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = emoji,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Elevated Floating Bottom Composer Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                border = BorderStroke(1.1.dp, pillBorderColor),
                tonalElevation = 4.dp,
                shadowElevation = pillShadow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            enabled = !isEditing,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_attach_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isEditing) MaterialTheme.colorScheme.surfaceContainerHighest
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = stringResource(R.string.cd_chat_attach),
                                    tint = if (isEditing) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false },
                            containerColor = semantic.modalSurface
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_gallery_photo)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    onPickGalleryPhoto()
                                },
                                modifier = Modifier.testTag("chat_attach_photo_option")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_share_progress)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FitnessCenter,
                                        contentDescription = null,
                                        tint = semantic.infoCyan
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    onToggleProgressCard()
                                },
                                modifier = Modifier.testTag("chat_attach_progress_option")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .padding(start = 4.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draftText.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (isClubLounge) R.string.chat_composer_placeholder
                                    else R.string.chat_dm_composer_placeholder
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = draftText,
                            onValueChange = onDraftChanged,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (canSend) {
                                        showEmojiBar = false
                                        onSubmit()
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    isInputFocused = focusState.isFocused
                                }
                                .testTag("chat_message_input")
                        )
                    }

                    IconButton(
                        onClick = { showEmojiBar = !showEmojiBar },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_emoji_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = "Quick emojis",
                            tint = if (showEmojiBar) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = emojiSpinScale
                                    scaleY = emojiSpinScale
                                }
                        )
                    }

                    val sendBrush = if (canSend) {
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primary, semantic.infoCyan)
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = canSend) {
                                showEmojiBar = false
                                onSubmit()
                            }
                            .padding(2.dp)
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    scaleX = sendScale
                                    scaleY = sendScale
                                }
                                .clip(CircleShape)
                                .background(sendBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = if (isEditing) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(
                                        if (isEditing) R.string.cd_chat_save_edit else R.string.cd_chat_send
                                    ),
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (draftText.length >= 380) {
                Text(
                    text = "${draftText.length} / 500",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (draftText.length >= 490) semantic.alertCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 20.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ComposerBannerStrip(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    accent: Color,
    title: String,
    subtitle: String,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(accent)
        )
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onClear,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
