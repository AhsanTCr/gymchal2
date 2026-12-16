package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.remote.BannerPlacement
import com.example.remote.RemoteControlConfig
import com.example.remote.RemoteCustomPromoBannerCard
import com.example.remote.ScreenOverrideBanner
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoHintButton
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver

@Composable
fun ChatsHubScreen(
    viewModel: MemberChatViewModel,
    onOpenClubLounge: () -> Unit,
    onOpenDirectThread: (DirectThreadUi) -> Unit,
    onOpenNewDirectPartner: (ChatMemberSummary) -> Unit,
    remoteConfig: RemoteControlConfig = RemoteControlConfig(),
    onOpenCreatorAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showMemberPicker by remember { mutableStateOf(false) }
    var showBlockedSheet by remember { mutableStateOf(false) }
    var showStoryRecorder by remember { mutableStateOf(false) }
    var activePlayingStoryId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (state.activeRoomId != null) {
            viewModel.closeActiveRoom()
        }
    }

    val studioBrush = rememberChatStudioBackdropBrush()
    val queryLower = state.hubSearchQuery.trim().lowercase()
    val showLoungeCard = queryLower.isEmpty() ||
        "club lounge".contains(queryLower) ||
        state.loungeLatestPreview.lowercase().contains(queryLower) ||
        state.loungeLatestSender.lowercase().contains(queryLower)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(studioBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.chat_screen_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            InfoHintButton(
                                title = "GymChal Chats",
                                details = "Club Lounge is shared with all club members. Long-press or tap any message to reply, react, or block. Tap + to start a private DM.",
                                testTag = "chat_hub_info_button"
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.blockedMembers.isNotEmpty()) {
                                Surface(
                                    onClick = { showBlockedSheet = true },
                                    shape = CircleShape,
                                    color = semantic.alertCoralContainer,
                                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.4f)),
                                    modifier = Modifier.testTag("chat_blocked_users_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Block,
                                            contentDescription = "Blocked members",
                                            tint = semantic.alertCoral,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "${state.blockedMembers.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = semantic.alertCoral
                                        )
                                    }
                                }
                            }
                            if (remoteConfig.aiAssistantEnabled) {
                                Surface(
                                    onClick = onOpenCreatorAi,
                                    shape = CircleShape,
                                    color = semantic.infoCyanContainer,
                                    border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_hub_ask_ai_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "Ask Creator AI",
                                            tint = semantic.infoCyan,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Ask AI",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = semantic.infoCyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = semantic.activeGreenContainer,
                                border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OnlinePulseDot(
                                        isOnline = state.totalActiveNowCount > 0,
                                        size = 8.dp,
                                        borderColor = semantic.activeGreenContainer
                                    )
                                    Text(
                                        text = "${state.totalActiveNowCount} online",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.activeGreen,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Conversation Search Input
                    OutlinedTextField(
                        value = state.hubSearchQuery,
                        onValueChange = viewModel::updateHubSearchQuery,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.chat_search_hub_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_chat_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (state.hubSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.updateHubSearchQuery("") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_hub_search_input")
                    )
                }

                // Conversations List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (remoteConfig.chatLoungeOverride.resolvedText().isNotBlank() ||
                        remoteConfig.chatLoungeOverride.resolvedImageUrl().isNotBlank()
                    ) {
                        item(key = "remote_chat_lounge_override") {
                            ScreenOverrideBanner(
                                override = remoteConfig.chatLoungeOverride,
                                title = "Lounge Notice",
                                accentColor = semantic.infoCyan,
                                containerColor = semantic.infoCyanContainer
                            )
                        }
                    }

                    if (remoteConfig.shouldShowPromoBannerFor(BannerPlacement.CHAT)) {
                        item(key = "remote_chat_promo_banner") {
                            RemoteCustomPromoBannerCard(config = remoteConfig)
                        }
                    }

                    if (showLoungeCard) {
                        item(key = "featured_club_lounge") {
                            ClubLoungeFeaturedCard(
                                onlineCount = state.loungeOnlineCount,
                                latestSender = state.loungeLatestSender,
                                latestPreview = state.loungeLatestPreview,
                                latestTimeLabel = state.loungeLatestTimeLabel,
                                unreadCount = state.loungeUnreadCount,
                                isMuted = state.isLoungeMuted,
                                onClick = onOpenClubLounge
                            )
                        }
                    }

                    item(key = "dm_section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.chat_dm_tab).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${state.filteredDirectThreads.size} chats",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.isLoading && state.directThreads.isEmpty()) {
                        item(key = "hub_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else if (state.filteredDirectThreads.isEmpty()) {
                        item(key = "hub_dm_empty") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                EmptyStateView(
                                    icon = Icons.Rounded.ChatBubbleOutline,
                                    title = if (queryLower.isEmpty()) "No DMs Yet" else "No Matches",
                                    subtitle = if (queryLower.isEmpty()) {
                                        "Tap + to message a member."
                                    } else {
                                        "Try another search."
                                    }
                                )
                                if (queryLower.isEmpty()) {
                                    Button(
                                        onClick = { showMemberPicker = true },
                                        modifier = Modifier.testTag("chat_empty_start_dm_button")
                                    ) {
                                        Text("New Chat")
                                    }
                                }
                            }
                        }
                    } else {
                        items(state.filteredDirectThreads, key = { it.threadId }) { thread ->
                            DirectThreadRowCard(
                                thread = thread,
                                onClick = { onOpenDirectThread(thread) }
                            )
                        }
                    }

                    // Ranked 15s Camera Stories Section (Below Chat Cards)
                    item(key = "stories_section_header") {
                        RankedStoriesSectionHeader(
                            totalActiveStories = state.totalActiveStoriesCount,
                            filterMode = state.storyFilterMode,
                            onFilterChange = viewModel::setStoryFilterMode,
                            onRecordStoryClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.clearStoryStatusMessage()
                                showStoryRecorder = true
                            }
                        )
                    }

                    if (state.rankedStories.isEmpty()) {
                        item(key = "stories_empty") {
                            EmptyStateView(
                                icon = Icons.Rounded.Videocam,
                                title = stringResource(R.string.stories_empty_title),
                                subtitle = stringResource(R.string.stories_empty_subtitle),
                                actionLabel = stringResource(R.string.stories_record_cta),
                                onActionClick = {
                                    viewModel.clearStoryStatusMessage()
                                    showStoryRecorder = true
                                }
                            )
                        }
                    } else {
                        items(state.rankedStories, key = { "story_${it.storyId}" }) { story ->
                            RankedStoryCard(
                                story = story,
                                onOpenStory = { activePlayingStoryId = story.storyId },
                                onToggleLike = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleStoryLike(story)
                                },
                                onToggleSubscribe = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleSubscribeAuthor(story.authorUid)
                                }
                            )
                        }
                    }
                }
            }

            // Floating + New Chat FAB
            FloatingActionButton(
                onClick = { showMemberPicker = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 18.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("chat_new_dm_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = stringResource(R.string.cd_chat_new_dm)
                )
            }
        }
    }

    if (showMemberPicker) {
        MemberPickerBottomSheet(
            members = state.availableMembers,
            onSelectMember = { member ->
                showMemberPicker = false
                onOpenNewDirectPartner(member)
            },
            onDismiss = { showMemberPicker = false }
        )
    }

    if (showBlockedSheet) {
        BlockedMembersBottomSheet(
            blockedMembers = state.blockedMembers,
            onUnblock = { uid -> viewModel.unblockUser(uid) },
            onDismiss = { showBlockedSheet = false }
        )
    }

    if (showStoryRecorder) {
        CameraStoryRecorderDialog(
            isUploading = state.isUploadingStory,
            errorMessage = state.storyStatusMessage,
            onUploadClip = { file, durationSeconds, caption ->
                viewModel.uploadCameraStory(
                    videoFile = file,
                    durationSeconds = durationSeconds,
                    caption = caption,
                    onSuccess = { showStoryRecorder = false }
                )
            },
            onDismiss = {
                viewModel.clearStoryStatusMessage()
                showStoryRecorder = false
            }
        )
    }

    val playingStory = state.rankedStories.firstOrNull { it.storyId == activePlayingStoryId }
    if (playingStory != null) {
        StoryPlayerDialog(
            story = playingStory,
            onLoadVideoFile = { storyId -> viewModel.loadStoryVideoFile(context, storyId) },
            onToggleLike = { viewModel.toggleStoryLike(playingStory) },
            onToggleSubscribe = { viewModel.toggleSubscribeAuthor(playingStory.authorUid) },
            onDeleteStory = if (playingStory.isMine) {
                { viewModel.deleteClubStory(playingStory.storyId) }
            } else {
                null
            },
            onDismiss = { activePlayingStoryId = null }
        )
    }
}

@Composable
private fun ClubLoungeFeaturedCard(
    onlineCount: Int,
    latestSender: String,
    latestPreview: String,
    latestTimeLabel: String,
    unreadCount: Int,
    isMuted: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("chat_hub_lounge_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBrush)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = stringResource(R.string.chat_lounge_tab),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                OnlinePulseDot(
                    isOnline = onlineCount > 0,
                    size = 11.dp,
                    borderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.chat_lounge_tab),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = CircleShape,
                            color = semantic.activeGreenContainer
                        ) {
                            Text(
                                text = "$onlineCount online",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.activeGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isMuted) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (latestTimeLabel.isNotBlank()) {
                            Text(
                                text = latestTimeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val previewLine = if (latestSender.isNotBlank()) {
                        "$latestSender: $latestPreview"
                    } else {
                        latestPreview
                    }
                    Text(
                        text = previewLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.size(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectThreadRowCard(
    thread: DirectThreadUi,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("chat_dm_thread_${thread.partnerUid}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (thread.unreadCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                MemberAvatar(
                    fullName = thread.partnerName,
                    avatarUri = thread.partnerAvatarData,
                    size = 48.dp
                )
                OnlinePulseDot(
                    isOnline = thread.partnerIsOnline,
                    size = 10.dp,
                    borderColor = MaterialTheme.colorScheme.surface
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = thread.partnerName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (thread.isMuted) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (thread.updatedTimeLabel.isNotBlank()) {
                            Text(
                                text = thread.updatedTimeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (thread.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (thread.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (thread.partnerIsTyping) {
                        TypingDotsIndicator(modifier = Modifier.weight(1f))
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (thread.lastMessageFromMe) {
                                Icon(
                                    imageVector = if (thread.lastMessageReadByPartner) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                    contentDescription = if (thread.lastMessageReadByPartner) "Read" else "Sent",
                                    tint = if (thread.lastMessageReadByPartner) semantic.infoCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (thread.lastMessageIsPhoto) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = thread.lastMessageText.ifBlank { "Tap to chat" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (thread.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (thread.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (thread.unreadCount > 0) {
                        Spacer(modifier = Modifier.size(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = thread.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedStoriesSectionHeader(
    totalActiveStories: Int,
    filterMode: StoryFilterMode,
    onFilterChange: (StoryFilterMode) -> Unit,
    onRecordStoryClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stories_section_title).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.infoCyan
                )
                Text(
                    text = if (totalActiveStories == 0) {
                        stringResource(R.string.stories_camera_only_hint)
                    } else {
                        "$totalActiveStories live • Ranked by club engagement"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onRecordStoryClick,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("chat_record_story_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = stringResource(R.string.cd_story_record),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.stories_record_cta),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = filterMode == StoryFilterMode.ALL_CLUB,
                onClick = { onFilterChange(StoryFilterMode.ALL_CLUB) },
                label = { Text(stringResource(R.string.stories_filter_all)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("stories_filter_all_chip")
            )
            FilterChip(
                selected = filterMode == StoryFilterMode.SUBSCRIBED,
                onClick = { onFilterChange(StoryFilterMode.SUBSCRIBED) },
                label = { Text(stringResource(R.string.stories_filter_subscribed)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("stories_filter_subscribed_chip")
            )
        }
    }
}

@Composable
private fun RankedStoryCard(
    story: RankedClubStoryUi,
    onOpenStory: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSubscribe: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val podiumColor: Color? = when (story.rankPosition) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> null
    }
    val borderColor = podiumColor?.copy(alpha = 0.72f)
        ?: MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ranked_story_card_${story.storyId}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (podiumColor != null) 1.4.dp else 1.dp, borderColor),
        onClick = onOpenStory
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            (podiumColor ?: semantic.infoCyan).copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = podiumColor ?: MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "#${story.rankPosition}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (podiumColor != null) Color(0xFF0B0E14) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                MemberAvatar(
                    fullName = story.authorName,
                    avatarUri = story.authorAvatarData,
                    size = 44.dp,
                    borderColor = podiumColor ?: semantic.infoCyan
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = story.authorName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (story.authorStreakDays > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semantic.warningAmberContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = semantic.warningAmber,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "${story.authorStreakDays}d",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.warningAmber
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = story.caption.ifBlank { "${story.durationSeconds}s camera workout clip" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = semantic.infoCyanContainer,
                    border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Watch story",
                            tint = semantic.infoCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${story.durationSeconds}s",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.infoCyan
                        )
                    }
                }
            }

            // Bottom action strip: time remaining + small Like button + Subscribe button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${story.timeRemainingLabel} • Camera clip",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Small Like button (accessible 48dp touch area via minimumInteractiveComponentSize)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (story.isLikedByMe) semantic.alertCoralContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            if (story.isLikedByMe) semantic.alertCoral.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = onToggleLike,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("story_like_${story.storyId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (story.isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_story_like),
                                tint = if (story.isLikedByMe) semantic.alertCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${story.likeCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (story.isLikedByMe) semantic.alertCoral else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (!story.isMine) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (story.isAuthorSubscribed) semantic.activeGreenContainer else MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (story.isAuthorSubscribed) semantic.activeGreen.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            ),
                            onClick = onToggleSubscribe,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("story_subscribe_${story.storyId}")
                        ) {
                            Text(
                                text = if (story.isAuthorSubscribed) {
                                    stringResource(R.string.stories_subscribed)
                                } else {
                                    stringResource(R.string.stories_subscribe)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (story.isAuthorSubscribed) semantic.activeGreen else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

