package com.example.features.announcements

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.features.chat.DirectThreadUi
import com.example.features.chat.MemberChatUiState
import com.example.features.chat.RankedClubStoryUi
import com.example.features.chat.StoryPlayerDialog
import com.example.models.AnnouncementCategory
import com.example.models.GymAnnouncement
import com.example.remote.FeatureIntroConfig
import com.example.remote.FeatureIntroTarget
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoHintButton
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.updater.AppUpdateManagerState
import com.example.utils.ImageCompressionUtils
import java.io.File

private enum class RingHubFilter(val label: String) {
    ALL("All"),
    STORIES("Missed Stories"),
    CHATS("Chats"),
    ANNOUNCEMENTS("Announcements"),
    WHATS_NEW("What's New")
}

@Composable
fun AnnouncementsScreen(
    viewModel: AnnouncementsViewModel,
    onNavigateBack: () -> Unit,
    chatState: MemberChatUiState = MemberChatUiState(isLoading = false),
    currentUserId: String = "",
    featureIntro: FeatureIntroConfig = FeatureIntroConfig(),
    appUpdateState: AppUpdateManagerState? = null,
    onMarkAllChatsRead: () -> Unit = {},
    onLoadStoryVideo: (suspend (String) -> Result<File>)? = null,
    onToggleStoryLike: ((RankedClubStoryUi) -> Unit)? = null,
    onToggleStorySubscribe: ((String) -> Unit)? = null,
    onDeleteStory: ((String) -> Unit)? = null,
    onRecordStoryView: ((RankedClubStoryUi) -> Unit)? = null,
    onOpenClubLounge: () -> Unit = {},
    onOpenDirectThread: (DirectThreadUi) -> Unit = {},
    onOpenUpdatesDialog: () -> Unit = {},
    onOpenFeatureIntroTarget: (FeatureIntroTarget) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val context = LocalContext.current
    val resolvedUid = currentUserId.ifBlank { chatState.currentUserId }
    LaunchedEffect(resolvedUid) {
        ActivityHubSeenStore.ensureLoaded(context)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val seenSnapshot by ActivityHubSeenStore.state.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    var selectedAnnouncement by remember { mutableStateOf<GymAnnouncement?>(null) }
    var selectedHubFilter by remember { mutableStateOf(RingHubFilter.ALL) }
    var activePlayingStoryId by remember { mutableStateOf<String?>(null) }

    // Only peer stories count as missed/unread activity notifications (never user's own story)
    val peerStories = remember(chatState.rankedStories) {
        chatState.rankedStories.filterNot { it.isMine }
    }
    val orderedThreads = remember(chatState.directThreads) {
        chatState.directThreads.sortedWith(
            compareByDescending<DirectThreadUi> { it.unreadCount > 0 }
                .thenByDescending { it.updatedAtMillis }
        )
    }

    val releaseVersionKey = appUpdateState?.release?.version
        ?.ifBlank { appUpdateState.minRequiredVersion }
        .orEmpty()
    val hasNewUpdate = appUpdateState?.hasNewerRelease == true && appUpdateState.release != null
    val isUpdateUnseen = hasNewUpdate && !seenSnapshot.isUpdateSeen(resolvedUid, releaseVersionKey)

    val introCampaignId = featureIntro.campaignId.ifBlank { "default_intro" }
    val hasIntroCard = featureIntro.resolvedHighlights().isNotEmpty() || featureIntro.isReadyToShow()
    val isIntroUnseen = hasIntroCard && !seenSnapshot.isFeatureIntroSeen(resolvedUid, introCampaignId)

    val unseenStoriesCount = peerStories.count { !seenSnapshot.isStorySeen(resolvedUid, it.storyId) }
    val unseenAnnouncementsCount = state.allAnnouncements.count { !seenSnapshot.isAnnouncementSeen(resolvedUid, it.id) }
    val unseenWhatsNewCount = (if (isUpdateUnseen) 1 else 0) + (if (isIntroUnseen) 1 else 0)
    val totalUnseenCount = unseenStoriesCount +
        chatState.totalUnreadCount +
        unseenAnnouncementsCount +
        unseenWhatsNewCount

    val studioCanvas = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(studioCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("ring_activity_hub_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            ApexSubScreenTopBar(
                title = "Activity Hub",
                subtitle = if (totalUnseenCount > 0) {
                    "$totalUnseenCount new across stories, chats & notices"
                } else {
                    "All caught up"
                },
                onBackClick = onNavigateBack,
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (totalUnseenCount > 0) {
                            Surface(
                                onClick = {
                                    ActivityHubSeenStore.markAllSeen(
                                        context = context,
                                        uid = resolvedUid,
                                        storyIds = peerStories.map { it.storyId },
                                        announcementIds = state.allAnnouncements.map { it.id },
                                        updateVersionKey = if (hasNewUpdate) releaseVersionKey else null,
                                        featureIntroCampaignId = if (hasIntroCard) introCampaignId else null
                                    )
                                    onMarkAllChatsRead()
                                },
                                shape = CircleShape,
                                color = semantic.infoCyanContainer,
                                border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ring_hub_clear_all_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DoneAll,
                                        contentDescription = "Clear all notifications",
                                        tint = semantic.infoCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.infoCyan,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        InfoHintButton(
                            title = "Unified Activity Hub",
                            details = "Tap any story, message, update, or announcement to clear its badge, or tap Clear all.",
                            testTag = "announcements_info_button"
                        )
                    }
                }
            )

            // Sleek Studio Segmented Filter Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RingHubFilter.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        RingHubFilter.ALL -> totalUnseenCount
                        RingHubFilter.STORIES -> unseenStoriesCount
                        RingHubFilter.CHATS -> chatState.totalUnreadCount
                        RingHubFilter.ANNOUNCEMENTS -> unseenAnnouncementsCount
                        RingHubFilter.WHATS_NEW -> unseenWhatsNewCount
                    }
                    val selected = selectedHubFilter == tab
                    val tabAccent = when (tab) {
                        RingHubFilter.ALL -> MaterialTheme.colorScheme.primary
                        RingHubFilter.STORIES -> PodiumGold
                        RingHubFilter.CHATS -> semantic.infoCyan
                        RingHubFilter.ANNOUNCEMENTS -> semantic.alertCoral
                        RingHubFilter.WHATS_NEW -> semantic.activeGreen
                    }
                    val containerColor by animateColorAsState(
                        targetValue = if (selected) tabAccent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        animationSpec = tween(200),
                        label = "hub_tab_bg_${tab.name}"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) tabAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        animationSpec = tween(200),
                        label = "hub_tab_border_${tab.name}"
                    )
                    Surface(
                        onClick = { selectedHubFilter = tab },
                        shape = CircleShape,
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ring_hub_filter_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) tabAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (badgeCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) tabAccent else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "$badgeCount",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Smooth Transition When Switching Hub Categories
            AnimatedContent(
                targetState = selectedHubFilter,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(240)) { (it * 0.08f).toInt() * dir } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(200)) { -(it * 0.06f).toInt() * dir } + fadeOut(tween(160)))
                },
                label = "ring_hub_filter_transition",
                modifier = Modifier.weight(1f)
            ) { activeFilter ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Balanced 2x2 Quick-Pulse Bento Grid when viewing All
                    if (activeFilter == RingHubFilter.ALL) {
                        item(key = "section_overview_pulse") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RingOverviewTile(
                                        count = unseenStoriesCount,
                                        label = "Missed Stories",
                                        subtitle = if (unseenStoriesCount == 0 && peerStories.isNotEmpty()) "${peerStories.size} caught up" else "24h club clips",
                                        icon = Icons.Rounded.PlayArrow,
                                        accent = PodiumGold,
                                        onClick = { selectedHubFilter = RingHubFilter.STORIES },
                                        modifier = Modifier.weight(1f)
                                    )
                                    RingOverviewTile(
                                        count = chatState.totalUnreadCount,
                                        label = "Unread Chats",
                                        subtitle = if (chatState.totalUnreadCount > 0) "Lounge & DMs" else "All caught up",
                                        icon = Icons.Rounded.Forum,
                                        accent = semantic.infoCyan,
                                        onClick = { selectedHubFilter = RingHubFilter.CHATS },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RingOverviewTile(
                                        count = unseenWhatsNewCount,
                                        label = "What's New",
                                        subtitle = if (hasNewUpdate) "Update ready" else "New spotlights",
                                        icon = Icons.Rounded.AutoAwesome,
                                        accent = semantic.activeGreen,
                                        onClick = { selectedHubFilter = RingHubFilter.WHATS_NEW },
                                        modifier = Modifier.weight(1f)
                                    )
                                    RingOverviewTile(
                                        count = unseenAnnouncementsCount,
                                        label = "Notices",
                                        subtitle = "${state.allAnnouncements.size} total posts",
                                        icon = Icons.Rounded.Campaign,
                                        accent = semantic.alertCoral,
                                        onClick = { selectedHubFilter = RingHubFilter.ANNOUNCEMENTS },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // 1. MISSED STORIES
                    if (activeFilter == RingHubFilter.ALL || activeFilter == RingHubFilter.STORIES) {
                        item(key = "section_stories_header") {
                            HubSectionHeader(
                                title = "Missed Stories",
                                subtitle = if (unseenStoriesCount > 0) {
                                    "$unseenStoriesCount unseen of ${peerStories.size} live clips"
                                } else if (peerStories.isNotEmpty()) {
                                    "All ${peerStories.size} club clips viewed"
                                } else {
                                    "24h club highlights from members"
                                },
                                accent = PodiumGold
                            )
                        }
                        if (peerStories.isEmpty()) {
                            item(key = "section_stories_empty") {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, PodiumGold.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = PodiumGold.copy(alpha = 0.16f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = PodiumGold,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "No missed member stories right now. Record or watch 15s clips in Chats.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "section_stories_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(peerStories, key = { it.storyId }) { story ->
                                        val isSeen = seenSnapshot.isStorySeen(resolvedUid, story.storyId)
                                        MissedStoryMiniCard(
                                            story = story,
                                            isSeen = isSeen,
                                            onClick = {
                                                ActivityHubSeenStore.markStorySeen(context, resolvedUid, story.storyId)
                                                activePlayingStoryId = story.storyId
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. CHATS (LOUNGE + DIRECT MESSAGES)
                    if (activeFilter == RingHubFilter.ALL || activeFilter == RingHubFilter.CHATS) {
                        item(key = "section_chats_header") {
                            HubSectionHeader(
                                title = "Chats",
                                subtitle = if (chatState.totalUnreadCount > 0) {
                                    "${chatState.totalUnreadCount} unread messages"
                                } else {
                                    "Club Lounge & Direct Messages"
                                },
                                accent = semantic.infoCyan
                            )
                        }

                        item(key = "section_chats_lounge") {
                            val loungeBrush = Brush.horizontalGradient(
                                listOf(
                                    semantic.infoCyanContainer.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                            Surface(
                                onClick = onOpenClubLounge,
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (chatState.loungeUnreadCount > 0) semantic.infoCyan.copy(alpha = 0.65f)
                                    else semantic.infoCyan.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ring_hub_club_lounge_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(loungeBrush)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = semantic.infoCyan,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Forum,
                                                contentDescription = "Club Lounge",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Club Lounge",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val preview = if (chatState.loungeLatestSender.isNotBlank()) {
                                            "${chatState.loungeLatestSender}: ${chatState.loungeLatestPreview}"
                                        } else {
                                            chatState.loungeLatestPreview
                                        }
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (chatState.loungeUnreadCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semantic.infoCyan
                                        ) {
                                            Text(
                                                text = "${chatState.loungeUnreadCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val displayThreads = if (activeFilter == RingHubFilter.ALL) {
                            orderedThreads.take(3)
                        } else {
                            orderedThreads
                        }
                        if (displayThreads.isEmpty() && activeFilter == RingHubFilter.CHATS) {
                            item(key = "section_chats_dm_empty") {
                                EmptyStateView(
                                    icon = Icons.Rounded.ChatBubbleOutline,
                                    title = "No Direct Chats Yet",
                                    subtitle = "Start a 1-to-1 message from the Chats tab anytime."
                                )
                            }
                        } else {
                            items(displayThreads, key = { "hub_dm_${it.threadId}" }) { thread ->
                                DirectThreadHubCard(
                                    thread = thread,
                                    onClick = { onOpenDirectThread(thread) }
                                )
                            }
                        }
                    }

                    // 3. WHAT'S NEW (Feature Intro + Live Release Updates)
                    if (activeFilter == RingHubFilter.ALL || activeFilter == RingHubFilter.WHATS_NEW) {
                        item(key = "section_whats_new_header") {
                            HubSectionHeader(
                                title = "What's New",
                                subtitle = "Latest features & build highlights",
                                accent = semantic.activeGreen
                            )
                        }

                        if (hasNewUpdate && appUpdateState?.release != null) {
                            val release = appUpdateState.release
                            item(key = "section_whats_new_release") {
                                val openReleaseAndClear = {
                                    ActivityHubSeenStore.markUpdateSeen(context, resolvedUid, releaseVersionKey)
                                    onOpenUpdatesDialog()
                                }
                                Surface(
                                    onClick = openReleaseAndClear,
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        if (isUpdateUnseen) 1.4.dp else 1.dp,
                                        if (isUpdateUnseen) semantic.infoCyan.copy(alpha = 0.72f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ring_hub_update_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        semantic.infoCyanContainer.copy(alpha = if (isUpdateUnseen) 0.72f else 0.35f),
                                                        MaterialTheme.colorScheme.surface
                                                    )
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = semantic.infoCyan.copy(alpha = 0.16f),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SystemUpdate,
                                                        contentDescription = "New Update",
                                                        tint = semantic.infoCyan,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${release.releaseName} (v${release.version})",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isUpdateUnseen) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(semantic.infoCyan)
                                                )
                                            }
                                        }
                                        release.highlights.take(3).forEach { line ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = semantic.infoCyan,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = line,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = openReleaseAndClear,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = semantic.infoCyan,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Download Update", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "section_whats_new_feature_intro") {
                            val highlights = featureIntro.resolvedHighlights()
                            val openIntroAndClear = {
                                ActivityHubSeenStore.markFeatureIntroSeen(context, resolvedUid, introCampaignId)
                                onOpenFeatureIntroTarget(featureIntro.resolvedTarget())
                            }
                            val whatsNewBrush = Brush.horizontalGradient(
                                listOf(
                                    semantic.activeGreen.copy(alpha = if (isIntroUnseen) 0.18f else 0.08f),
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isIntroUnseen) 0.28f else 0.14f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                            Surface(
                                onClick = openIntroAndClear,
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (isIntroUnseen) 1.4.dp else 1.dp,
                                    if (isIntroUnseen) semantic.activeGreen.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ring_hub_whats_new_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(whatsNewBrush)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semantic.activeGreen.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = if (isIntroUnseen) featureIntro.badgeLabel.ifBlank { "NEW" } else "SEEN",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = semantic.activeGreen,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = featureIntro.title.ifBlank { "What's New in GymChal" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isIntroUnseen) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(semantic.activeGreen)
                                            )
                                        }
                                    }
                                    if (featureIntro.subtitle.isNotBlank()) {
                                        Text(
                                            text = featureIntro.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    highlights.forEach { bullet ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = semantic.activeGreen,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = bullet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = openIntroAndClear,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.55f)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = featureIntro.ctaLabel.ifBlank { "Explore" },
                                            color = semantic.activeGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = semantic.activeGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. ANNOUNCEMENTS
                    if (activeFilter == RingHubFilter.ALL || activeFilter == RingHubFilter.ANNOUNCEMENTS) {
                        item(key = "section_announcements_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HubSectionHeader(
                                    title = "Announcements",
                                    subtitle = "Club events, competitions & notices",
                                    accent = semantic.alertCoral
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AnnouncementCategory.entries.forEach { cat ->
                                        val isSelected = state.selectedFilter == cat
                                        Surface(
                                            onClick = { viewModel.selectFilter(cat) },
                                            shape = CircleShape,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("announcement_filter_${cat.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoading) {
                            item(key = "section_announcements_loading") {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                ) {}
                            }
                        } else if (!state.errorMessage.isNullOrBlank()) {
                            item(key = "section_announcements_error") {
                                EmptyStateView(
                                    icon = Icons.Rounded.Campaign,
                                    title = "Announcements Unavailable",
                                    subtitle = state.errorMessage.orEmpty()
                                )
                            }
                        } else if (state.filteredAnnouncements.isEmpty()) {
                            item(key = "section_announcements_empty") {
                                EmptyStateView(
                                    icon = Icons.Rounded.Campaign,
                                    title = "No Announcements",
                                    subtitle = "Club events and notices appear here."
                                )
                            }
                        } else {
                            items(state.filteredAnnouncements, key = { it.id }) { item ->
                                val isSeen = seenSnapshot.isAnnouncementSeen(resolvedUid, item.id)
                                AnnouncementCard(
                                    announcement = item,
                                    isSeen = isSeen,
                                    onClick = {
                                        ActivityHubSeenStore.markAnnouncementSeen(context, resolvedUid, item.id)
                                        selectedAnnouncement = item
                                    }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    val playingStory = peerStories.firstOrNull { it.storyId == activePlayingStoryId }
    if (playingStory != null && onLoadStoryVideo != null) {
        StoryPlayerDialog(
            stories = peerStories,
            activeStoryId = playingStory.storyId,
            onSelectStory = { selectedId ->
                ActivityHubSeenStore.markStorySeen(context, resolvedUid, selectedId)
                activePlayingStoryId = selectedId
            },
            onLoadVideoFile = onLoadStoryVideo,
            onToggleLike = { story -> onToggleStoryLike?.invoke(story) },
            onToggleSubscribe = { uid -> onToggleStorySubscribe?.invoke(uid) },
            onDeleteStory = onDeleteStory,
            onRecordStoryView = onRecordStoryView,
            onDismiss = { activePlayingStoryId = null }
        )
    }

    selectedAnnouncement?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedAnnouncement = null },
            title = { Text(item.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnnouncementBannerImage(
                        bannerDrawableRes = item.bannerDrawableRes,
                        bannerImageData = item.bannerImageData,
                        height = 130.dp,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = "${item.category.label} • ${item.dateLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAnnouncement = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun RingOverviewTile(
    count: Int,
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (count > 0) accent.copy(alpha = 0.52f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        tonalElevation = 1.dp,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (count > 0) 0.16f else 0.06f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (count > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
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
        }
    }
}

@Composable
private fun HubSectionHeader(
    title: String,
    subtitle: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MissedStoryMiniCard(
    story: RankedClubStoryUi,
    isSeen: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val ringColor = when (story.rankPosition) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> semantic.infoCyan
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSeen) 1.dp else 1.4.dp,
            color = if (isSeen) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f) else ringColor.copy(alpha = 0.78f)
        ),
        modifier = Modifier
            .width(172.dp)
            .testTag("ring_hub_story_card_${story.storyId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ringColor.copy(alpha = if (isSeen) 0.06f else 0.16f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MemberAvatar(
                    fullName = story.authorName,
                    avatarUri = story.authorAvatarData,
                    size = 38.dp,
                    borderColor = if (isSeen) MaterialTheme.colorScheme.outlineVariant else ringColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = story.authorName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "#${story.rankPosition} • ${story.timeRemainingLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSeen) MaterialTheme.colorScheme.onSurfaceVariant else ringColor,
                        maxLines = 1
                    )
                }
                if (!isSeen) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ringColor)
                    )
                }
            }
            Text(
                text = story.caption.ifBlank { "${story.durationSeconds}s camera story" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DirectThreadHubCard(
    thread: DirectThreadUi,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (thread.unreadCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ring_hub_dm_card_${thread.threadId}")
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemberAvatar(
                fullName = thread.partnerName,
                avatarUri = thread.partnerAvatarData,
                size = 42.dp,
                borderColor = if (thread.partnerIsOnline) semantic.activeGreen else MaterialTheme.colorScheme.outline
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = thread.partnerName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = thread.updatedTimeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (thread.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (thread.lastMessageIsPhoto && thread.lastMessageText.isBlank()) {
                        "Sent a photo"
                    } else {
                        thread.lastMessageText.ifBlank { "Tap to open chat" }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (thread.unreadCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "${thread.unreadCount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    announcement: GymAnnouncement,
    isSeen: Boolean = false,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val cardAccent = when {
        announcement.isImportant -> semantic.alertCoral
        announcement.category == AnnouncementCategory.COMPETITION -> PodiumGold
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_card_${announcement.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (!isSeen && announcement.isImportant) 1.5.dp else 1.dp,
            color = if (isSeen) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            } else {
                cardAccent.copy(alpha = if (announcement.isImportant) 0.65f else 0.40f)
            }
        ),
        onClick = onClick
    ) {
        Column {
            Box {
                AnnouncementBannerImage(
                    bannerDrawableRes = announcement.bannerDrawableRes,
                    bannerImageData = announcement.bannerImageData,
                    height = 156.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (announcement.isImportant) {
                            Surface(
                                shape = CircleShape,
                                color = semantic.alertCoralContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PriorityHigh,
                                        contentDescription = "Important",
                                        tint = semantic.alertCoral,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "IMPORTANT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.alertCoral
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = cardAccent.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (announcement.category == AnnouncementCategory.COMPETITION) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = PodiumGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = announcement.category.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = cardAccent
                                )
                            }
                        }
                    }

                    Text(
                        text = announcement.dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = announcement.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!announcement.ctaLabel.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = cardAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.32f))
                    ) {
                        Text(
                            text = announcement.ctaLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = cardAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementBannerImage(
    bannerDrawableRes: Int?,
    bannerImageData: String?,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val decoded = remember(bannerImageData) {
        bannerImageData?.let { ImageCompressionUtils.decodeBase64DataUri(it)?.asImageBitmap() }
    }
    when {
        decoded != null -> {
            Image(
                bitmap = decoded,
                contentDescription = stringResource(R.string.cd_announcement_image),
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
            )
        }
        bannerDrawableRes != null -> {
            Image(
                painter = painterResource(id = bannerDrawableRes),
                contentDescription = stringResource(R.string.cd_announcement_image),
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
            )
        }
    }
}
