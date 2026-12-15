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
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
    var showMemberPicker by remember { mutableStateOf(false) }
    var showBlockedSheet by remember { mutableStateOf(false) }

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
