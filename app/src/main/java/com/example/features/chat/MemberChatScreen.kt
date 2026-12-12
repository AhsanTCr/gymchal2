package com.example.features.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun MemberChatScreen(
    viewModel: MemberChatViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark

    var composerText by remember { mutableStateOf("") }
    var showMemberPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = state.selectedTab == ChatHubTab.DIRECT && state.activeDmPartner != null) {
        viewModel.closeDirectThread()
    }

    val canvasBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF070B14), Color(0xFF0B1222), Color(0xFF070B14)))
    } else {
        Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.background
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            val activePartner = state.activeDmPartner
            if (state.selectedTab == ChatHubTab.DIRECT && activePartner != null) {
                // Dedicated 1-on-1 Direct Message Top Header
                DirectThreadHeader(
                    partner = activePartner,
                    onBack = { viewModel.closeDirectThread() }
                )
            } else {
                // Studio Chat Hub Top Header + Segmented Switcher
                ChatHubTopHeader(
                    selectedTab = state.selectedTab,
                    threadCount = state.directThreads.size,
                    onSelectTab = viewModel::selectTab
                )
            }

            // Dismissible Error Banner
            state.errorMessage?.let { msg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.alertCoralContainer,
                    border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.5f))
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
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = viewModel::clearError,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = semantic.infoCyan)
                }
            } else when {
                state.selectedTab == ChatHubTab.LOUNGE -> {
                    LoungeMessagesBody(
                        messages = state.loungeMessages,
                        canLoadEarlier = state.canLoadEarlierLounge,
                        isLoadingEarlier = state.isLoadingEarlierLounge,
                        onLoadEarlier = viewModel::loadEarlierLoungeMessages,
                        onDeleteMessage = viewModel::deleteLoungeMessage,
                        modifier = Modifier.weight(1f)
                    )
                    ChatComposerBar(
                        placeholder = stringResource(R.string.chat_composer_placeholder),
                        text = composerText,
                        onTextChange = { composerText = it },
                        isSending = state.isSending,
                        showQuickPrompts = composerText.isBlank(),
                        onQuickPromptClick = { prompt -> composerText = prompt },
                        onSend = {
                            val toSend = composerText
                            viewModel.sendLoungeMessage(toSend) { composerText = "" }
                        }
                    )
                }

                state.activeDmPartner != null -> {
                    LoungeMessagesBody(
                        messages = state.directMessages,
                        canLoadEarlier = state.canLoadEarlierDirect,
                        isLoadingEarlier = state.isLoadingEarlierDirect,
                        onLoadEarlier = viewModel::loadEarlierDirectMessages,
                        onDeleteMessage = viewModel::deleteDirectMessage,
                        emptyTitle = "Start the conversation",
                        emptySubtitle = "Say hello to ${state.activeDmPartner?.memberName ?: "your training partner"}.",
                        modifier = Modifier.weight(1f)
                    )
                    ChatComposerBar(
                        placeholder = stringResource(R.string.chat_dm_composer_placeholder),
                        text = composerText,
                        onTextChange = { composerText = it },
                        isSending = state.isSending,
                        showQuickPrompts = false,
                        onQuickPromptClick = {},
                        onSend = {
                            val toSend = composerText
                            viewModel.sendDirectMessage(toSend) { composerText = "" }
                        }
                    )
                }

                else -> {
                    DirectThreadsListBody(
                        threads = state.directThreads,
                        onOpenThread = viewModel::openDirectThreadFromRow,
                        onOpenNewChat = { showMemberPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showMemberPicker) {
        MemberPickerBottomSheet(
            members = state.availableMembers,
            onDismiss = { showMemberPicker = false },
            onSelectMember = { member ->
                showMemberPicker = false
                viewModel.openDirectThread(member)
            }
        )
    }
}

@Composable
private fun ChatHubTopHeader(
    selectedTab: ChatHubTab,
    threadCount: Int,
    onSelectTab: (ChatHubTab) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isDark) Color(0xFF0C1324) else MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MEMBER HUB",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.infoCyan
                    )
                    Text(
                        text = stringResource(R.string.chat_screen_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF13223B) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockClock,
                            contentDescription = null,
                            tint = semantic.activeGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (selectedTab == ChatHubTab.LOUNGE) "30D AUTO-CLEAN" else "90D DM HISTORY",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.activeGreen
                        )
                    }
                }
            }

            // Segmented Switcher: Club Lounge | Direct Messages
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                shape = CircleShape,
                color = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF233457) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val loungeSelected = selectedTab == ChatHubTab.LOUNGE
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("chat_tab_lounge"),
                        shape = CircleShape,
                        color = if (loungeSelected) {
                            if (isDark) Color(0xFF1D3559) else MaterialTheme.colorScheme.primary
                        } else Color.Transparent,
                        border = if (loungeSelected && isDark) {
                            BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.5f))
                        } else null,
                        onClick = { onSelectTab(ChatHubTab.LOUNGE) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.chat_lounge_tab),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (loungeSelected) {
                                    if (isDark) Color.White else MaterialTheme.colorScheme.onPrimary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val dmSelected = selectedTab == ChatHubTab.DIRECT
                    val dmLabel = if (threadCount > 0) {
                        "${stringResource(R.string.chat_dm_tab)} ($threadCount)"
                    } else {
                        stringResource(R.string.chat_dm_tab)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("chat_tab_dm"),
                        shape = CircleShape,
                        color = if (dmSelected) {
                            if (isDark) Color(0xFF1D3559) else MaterialTheme.colorScheme.primary
                        } else Color.Transparent,
                        border = if (dmSelected && isDark) {
                            BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.5f))
                        } else null,
                        onClick = { onSelectTab(ChatHubTab.DIRECT) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dmLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (dmSelected) {
                                    if (isDark) Color.White else MaterialTheme.colorScheme.onPrimary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = if (isDark) Color(0xFF1B2844) else MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun DirectThreadHeader(
    partner: ChatMemberSummary,
    onBack: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isDark) Color(0xFF0C1324) else MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_dm_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_button),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                MemberAvatar(
                    fullName = partner.memberName,
                    avatarUri = partner.avatarData,
                    size = 40.dp,
                    borderColor = semantic.infoCyan
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = partner.memberName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (partner.streakDays > 0) "${partner.streakDays}d streak • Direct Chat"
                        else "Direct Message",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.infoCyan
                    )
                }
            }
            HorizontalDivider(
                color = if (isDark) Color(0xFF1B2844) else MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun LoungeMessagesBody(
    messages: List<ChatMessageUi>,
    canLoadEarlier: Boolean,
    isLoadingEarlier: Boolean,
    onLoadEarlier: () -> Unit,
    onDeleteMessage: (String) -> Unit,
    emptyTitle: String = "Club Lounge is quiet",
    emptySubtitle: String = "Drop a workout check-in or challenge the club.",
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val lastId = messages.lastOrNull()?.id
    LaunchedEffect(lastId) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (messages.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                icon = Icons.Rounded.Forum,
                title = emptyTitle,
                subtitle = emptySubtitle
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canLoadEarlier) {
                item(key = "load_earlier") {
                    LoadEarlierMessagesButton(
                        isLoading = isLoadingEarlier,
                        onClick = onLoadEarlier
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                ChatMessageBubbleRow(
                    message = msg,
                    showSenderHeader = true,
                    onDelete = { onDeleteMessage(msg.id) }
                )
            }
        }
    }
}

@Composable
private fun DirectThreadsListBody(
    threads: List<DirectThreadUi>,
    onOpenThread: (DirectThreadUi) -> Unit,
    onOpenNewChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "1-ON-1 CONVERSATIONS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("chat_new_dm_button"),
                shape = CircleShape,
                color = semantic.infoCyanContainer,
                border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.5f)),
                onClick = onOpenNewChat
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = stringResource(R.string.cd_chat_new_dm),
                        tint = semantic.infoCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.chat_new_dm),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = semantic.infoCyan
                    )
                }
            }
        }

        if (threads.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "No Direct Chats Yet",
                        subtitle = "Message any gym member 1-on-1 to plan sessions or share progress."
                    )
                    Button(onClick = onOpenNewChat) {
                        Text("Start a 1-on-1 Chat")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(threads, key = { it.threadId }) { thread ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color(0xFF233457) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = { onOpenThread(thread) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MemberAvatar(
                                fullName = thread.partnerName,
                                avatarUri = thread.partnerAvatarData,
                                size = 46.dp,
                                borderColor = semantic.infoCyan.copy(alpha = 0.5f)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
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
                                    if (thread.updatedTimeLabel.isNotBlank()) {
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(
                                            text = thread.updatedTimeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = if (thread.lastMessageFromMe) "You: ${thread.lastMessageText}"
                                    else thread.lastMessageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
