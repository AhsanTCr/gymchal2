package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.remote.BannerPlacement
import com.example.remote.RemoteControlConfig
import com.example.remote.RemoteCustomPromoBannerCard
import com.example.remote.ScreenOverrideBanner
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
        if (state.hubSearchQuery.isNotEmpty()) {
            viewModel.updateHubSearchQuery("")
        }
        if (state.storyFilterMode != StoryFilterMode.ALL_CLUB) {
            viewModel.setStoryFilterMode(StoryFilterMode.ALL_CLUB)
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
            // Single-row crisp header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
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
                        title = "GymSlot Chats",
                        details = "Watch 15s member stories at the top, open Club Lounge, ask AI Coach, or tap + next to Direct Messages to message a member.",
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
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_blocked_users_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

                    Surface(
                        shape = CircleShape,
                        color = semantic.activeGreenContainer,
                        border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

            // Cleanly Placed Pillars: Stories -> Club Lounge -> Direct Messages (+ Floating AI & + FABs)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 152.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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

                // 1. Stories Bar
                item(key = "pillar_stories_bar") {
                    TopStoriesBarCard(
                        stories = state.rankedStories,
                        totalActiveStories = state.totalActiveStoriesCount,
                        currentUserName = state.currentUserName,
                        currentUserAvatarData = state.currentUserAvatarData,
                        onRecordStoryClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.clearStoryStatusMessage()
                            showStoryRecorder = true
                        },
                        onOpenStory = { story -> activePlayingStoryId = story.storyId }
                    )
                }

                // 2. Club Lounge Featured Bar
                item(key = "pillar_club_lounge") {
                    ClubLoungeFeaturedBar(
                        onlineCount = state.loungeOnlineCount,
                        latestSender = state.loungeLatestSender,
                        latestPreview = state.loungeLatestPreview,
                        latestTimeLabel = state.loungeLatestTimeLabel,
                        unreadCount = state.loungeUnreadCount,
                        isMuted = state.isLoungeMuted,
                        onClick = onOpenClubLounge
                    )
                }

                // 3. Direct Messages Section Bar & Thread List
                item(key = "pillar_dm_header") {
                    DirectMessagesHeaderBar(
                        threadCount = state.directThreads.size
                    )
                }

                if (state.isLoading && state.directThreads.isEmpty()) {
                    item(key = "pillar_dm_loading") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                        ) {}
                    }
                } else if (state.directThreads.isEmpty()) {
                    item(key = "pillar_dm_empty") {
                        Surface(
                            onClick = { showMemberPicker = true },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Start a Direct Chat",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap here or the + button to message a club member.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = state.directThreads,
                        key = { "dm_thread_${it.partnerUid}" }
                    ) { thread ->
                        DirectThreadCardItem(
                            thread = thread,
                            onClick = { onOpenDirectThread(thread) }
                        )
                    }
                }
            }
        }

        // Stacked Floating Buttons: Clear AI Pill Button above Message-Plus FAB
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (remoteConfig.aiAssistantEnabled) {
                FloatingAiOrbButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCreatorAi()
                    }
                )
            }

            FloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showMemberPicker = true
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .size(56.dp)
                    .testTag("chat_new_dm_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = stringResource(R.string.cd_chat_new_dm),
                    modifier = Modifier.size(25.dp)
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
            stories = state.rankedStories,
            activeStoryId = playingStory.storyId,
            onSelectStory = { nextId -> activePlayingStoryId = nextId },
            onLoadVideoFile = { storyId -> viewModel.loadStoryVideoFile(context, storyId) },
            onToggleLike = { target -> viewModel.toggleStoryLike(target) },
            onToggleSubscribe = { authorUid -> viewModel.toggleSubscribeAuthor(authorUid) },
            onDeleteStory = { storyId -> viewModel.deleteClubStory(storyId) },
            onAddStoryClick = {
                viewModel.clearStoryStatusMessage()
                showStoryRecorder = true
            },
            onRecordStoryView = { target -> viewModel.recordStoryView(target) },
            onDismiss = { activePlayingStoryId = null }
        )
    }
}

@Composable
private fun TopStoriesBarCard(
    stories: List<RankedClubStoryUi>,
    totalActiveStories: Int,
    currentUserName: String,
    currentUserAvatarData: String?,
    onRecordStoryClick: () -> Unit,
    onOpenStory: (RankedClubStoryUi) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val myStory = remember(stories) { stories.firstOrNull { it.isMine } }
    val peerStories = remember(stories) { stories.filterNot { it.isMine } }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Stories",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (totalActiveStories > 0) {
                            semantic.infoCyanContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = if (totalActiveStories > 0) "$totalActiveStories live" else "15s camera",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (totalActiveStories > 0) {
                                semantic.infoCyan
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Text(
                    text = "24h spotlight",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                item(key = "your_story_ring") {
                    YourStoryRingItem(
                        myStory = myStory,
                        currentUserName = currentUserName,
                        currentUserAvatarData = currentUserAvatarData,
                        onOpenMyStory = { active -> onOpenStory(active) },
                        onRecordStoryClick = onRecordStoryClick
                    )
                }

                if (peerStories.isEmpty() && myStory == null) {
                    item(key = "stories_empty_ring_prompt") {
                        Surface(
                            onClick = onRecordStoryClick,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = semantic.infoCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Drop a 15s workout clip",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Be first in the club today",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(peerStories, key = { "story_ring_${it.storyId}" }) { story ->
                        MemberStoryRingItem(
                            story = story,
                            onClick = { onOpenStory(story) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YourStoryRingItem(
    myStory: RankedClubStoryUi?,
    currentUserName: String,
    currentUserAvatarData: String?,
    onOpenMyStory: (RankedClubStoryUi) -> Unit,
    onRecordStoryClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val activeRingBrush = Brush.sweepGradient(
        colors = listOf(
            semantic.infoCyan,
            MaterialTheme.colorScheme.primary,
            PodiumGold,
            semantic.infoCyan
        )
    )
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                if (myStory != null) {
                    onOpenMyStory(myStory)
                } else {
                    onRecordStoryClick()
                }
            }
            .then(
                if (myStory != null) Modifier.testTag("ranked_story_card_${myStory.storyId}") else Modifier
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            if (myStory != null) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .border(width = 2.5.dp, brush = activeRingBrush, shape = CircleShape)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MemberAvatar(
                        fullName = myStory.authorName.ifBlank { currentUserName },
                        avatarUri = myStory.authorAvatarData ?: currentUserAvatarData,
                        size = 52.dp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .border(
                            width = 1.8.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    semantic.infoCyan
                                )
                            ),
                            shape = CircleShape
                        )
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (!currentUserAvatarData.isNullOrBlank()) {
                        MemberAvatar(
                            fullName = currentUserName,
                            avatarUri = currentUserAvatarData,
                            size = 50.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = stringResource(R.string.cd_story_record),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Always render a crisp '+' action badge on Your Story whether a story is added or removed,
            // backed by a full 48dp touch target so taps never miss.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 8.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRecordStoryClick)
                    .testTag("chat_record_story_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_story_record),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = "Your Story",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (myStory != null) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (myStory != null) semantic.infoCyan else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (myStory != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = "${myStory.viewers.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MemberStoryRingItem(
    story: RankedClubStoryUi,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val ringAccent = when (story.rankPosition) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> semantic.infoCyan
    }
    val ringBrush = Brush.sweepGradient(
        colors = listOf(
            ringAccent,
            MaterialTheme.colorScheme.primary,
            ringAccent
        )
    )
    val firstName = story.authorName.trim().substringBefore(' ').ifBlank { "Member" }

    Column(
        modifier = Modifier
            .width(66.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("ranked_story_card_${story.storyId}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(60.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .border(width = 2.4.dp, brush = ringBrush, shape = CircleShape)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                MemberAvatar(
                    fullName = story.authorName,
                    avatarUri = story.authorAvatarData,
                    size = 52.dp
                )
            }
            Surface(
                shape = CircleShape,
                color = ringAccent,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = "#${story.rankPosition}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0B0E14),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }

        Text(
            text = firstName,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (story.likeCount > 0 || story.isLikedByMe) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = if (story.isLikedByMe) semantic.alertCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = "${story.likeCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            } else if (story.authorStreakDays > 0) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = semantic.warningAmber,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = "${story.authorStreakDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            } else {
                Text(
                    text = "${story.durationSeconds}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ClubLoungeFeaturedBar(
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
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.surface
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("chat_hub_lounge_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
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
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = stringResource(R.string.chat_lounge_tab),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                OnlinePulseDot(
                    isOnline = onlineCount > 0,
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
private fun FloatingAiOrbButton(
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val orbBrush = Brush.linearGradient(
        colors = listOf(
            semantic.infoCyan,
            MaterialTheme.colorScheme.primary
        )
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.6.dp, orbBrush),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("chat_hub_ask_ai_button")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            semantic.infoCyan.copy(alpha = 0.24f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Ask AI",
                tint = semantic.infoCyan,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Ask AI",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun DirectMessagesHeaderBar(
    threadCount: Int
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.chat_dm_tab),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (threadCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = semantic.infoCyanContainer
                    ) {
                        Text(
                            text = "$threadCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.infoCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "1-to-1 private",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DirectThreadCardItem(
    thread: DirectThreadUi,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("chat_dm_thread_${thread.partnerUid}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                MemberAvatar(
                    fullName = thread.partnerName,
                    avatarUri = thread.partnerAvatarData,
                    size = 46.dp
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
