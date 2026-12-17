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
import androidx.compose.ui.layout.ContentScale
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
    featureIntro: FeatureIntroConfig = FeatureIntroConfig(),
    appUpdateState: AppUpdateManagerState? = null,
    onLoadStoryVideo: (suspend (String) -> Result<File>)? = null,
    onToggleStoryLike: ((RankedClubStoryUi) -> Unit)? = null,
    onToggleStorySubscribe: ((String) -> Unit)? = null,
    onDeleteStory: ((String) -> Unit)? = null,
    onOpenClubLounge: () -> Unit = {},
    onOpenDirectThread: (DirectThreadUi) -> Unit = {},
    onOpenUpdatesDialog: () -> Unit = {},
    onOpenFeatureIntroTarget: (FeatureIntroTarget) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    var selectedAnnouncement by remember { mutableStateOf<GymAnnouncement?>(null) }
    var selectedHubFilter by remember { mutableStateOf(RingHubFilter.ALL) }
    var activePlayingStoryId by remember { mutableStateOf<String?>(null) }

    val stories = chatState.rankedStories
    val orderedThreads = remember(chatState.directThreads) {
        chatState.directThreads.sortedWith(
            compareByDescending<DirectThreadUi> { it.unreadCount > 0 }
                .thenByDescending { it.updatedAtMillis }
        )
    }
    val hasNewUpdate = appUpdateState?.hasNewerRelease == true && appUpdateState.release != null
    val whatsNewCount = (if (featureIntro.resolvedHighlights().isNotEmpty() || featureIntro.isReadyToShow()) 1 else 0) +
        (if (hasNewUpdate) 1 else 0)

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
                subtitle = "Stories • Chats • Announcements • What's New",
                onBackClick = onNavigateBack,
                trailingContent = {
                    InfoHintButton(
                        title = "Unified Activity Hub",
                        details = "Catch missed 24h stories, jump into unread Lounge or DM chats, browse club announcements, and see What's New in one place.",
                        testTag = "announcements_info_button"
                    )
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
                        RingHubFilter.ALL -> 0
                        RingHubFilter.STORIES -> stories.size
                        RingHubFilter.CHATS -> chatState.totalUnreadCount
                        RingHubFilter.ANNOUNCEMENTS -> state.allAnnouncements.size
                        RingHubFilter.WHATS_NEW -> whatsNewCount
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
                    // Compact Quick-Pulse Bento Strip when viewing All
                    if (activeFilter == RingHubFilter.ALL) {
                        item(key = "section_overview_pulse") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RingOverviewTile(
                                    count = stories.size,
                                    label = "Stories",
                                    accent = PodiumGold,
                                    onClick = { selectedHubFilter = RingHubFilter.STORIES },
                                    modifier = Modifier.weight(1f)
                                )
                                RingOverviewTile(
                                    count = chatState.totalUnreadCount,
                                    label = "Unread",
                                    accent = semantic.infoCyan,
                                    onClick = { selectedHubFilter = RingHubFilter.CHATS },
                                    modifier = Modifier.weight(1f)
                                )
                                RingOverviewTile(
                                    count = state.allAnnouncements.size + whatsNewCount,
                                    label = "Updates",
                                    accent = semantic.activeGreen,
                                    onClick = { selectedHubFilter = RingHubFilter.ANNOUNCEMENTS },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 1. MISSED STORIES
                    if (activeFilter == RingHubFilter.ALL || activeFilter == RingHubFilter.STORIES) {
                        item(key = "section_stories_header") {
                            HubSectionHeader(
                                title = "Missed Stories",
                                subtitle = if (stories.isNotEmpty()) "${stories.size} live 24h clips" else "24h club highlights",
                                accent = PodiumGold
                            )
                        }
                        if (stories.isEmpty()) {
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
                                            text = "No missed stories right now. Record or watch 15s clips in Chats.",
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
                                    items(stories, key = { it.storyId }) { story ->
                                        MissedStoryMiniCard(
                                            story = story,
                                            onClick = { activePlayingStoryId = story.storyId }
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
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.2.dp, semantic.infoCyan.copy(alpha = 0.55f)),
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
                                                        semantic.infoCyanContainer.copy(alpha = 0.65f),
                                                        MaterialTheme.colorScheme.surface
                                                    )
                                                )
                                            )
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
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
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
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
                                            onClick = onOpenUpdatesDialog,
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
                            val whatsNewBrush = Brush.horizontalGradient(
                                listOf(
                                    semantic.activeGreen.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.2.dp, semantic.activeGreen.copy(alpha = 0.40f)),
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semantic.activeGreen.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = featureIntro.badgeLabel.ifBlank { "NEW" },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = semantic.activeGreen,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = featureIntro.title.ifBlank { "What's New in GymChal" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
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
                                        onClick = { onOpenFeatureIntroTarget(featureIntro.resolvedTarget()) },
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
                                AnnouncementCard(
                                    announcement = item,
                                    onClick = { selectedAnnouncement = item }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    val playingStory = stories.firstOrNull { it.storyId == activePlayingStoryId }
    if (playingStory != null && onLoadStoryVideo != null) {
        StoryPlayerDialog(
            stories = stories,
            activeStoryId = playingStory.storyId,
            onSelectStory = { activePlayingStoryId = it },
            onLoadVideoFile = onLoadStoryVideo,
            onToggleLike = { story -> onToggleStoryLike?.invoke(story) },
            onToggleSubscribe = { uid -> onToggleStorySubscribe?.invoke(uid) },
            onDeleteStory = onDeleteStory,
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
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        border = BorderStroke(1.2.dp, ringColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .width(164.dp)
            .testTag("ring_hub_story_card_${story.storyId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ringColor.copy(alpha = 0.14f),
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
                    borderColor = ringColor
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
                        color = ringColor,
                        maxLines = 1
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
            width = if (announcement.isImportant) 1.4.dp else 1.dp,
            color = cardAccent.copy(alpha = if (announcement.isImportant) 0.58f else 0.30f)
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
