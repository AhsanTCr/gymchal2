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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors

internal val ClubQuickPrompts = listOf(
    "Anyone training today?",
    "Legs day check-in",
    "PR hit today!",
    "Post-workout protein?"
)

@Composable
internal fun LoadEarlierMessagesButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("chat_load_earlier_button"),
            shape = CircleShape,
            color = if (semantic.isDark) Color(0xFF14213B) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.45f)),
            onClick = { if (!isLoading) onClick() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = semantic.infoCyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = null,
                        tint = semantic.infoCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = if (isLoading) "Loading..." else stringResource(R.string.chat_load_earlier),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = semantic.infoCyan
                )
            }
        }
    }
}

@Composable
internal fun ChatMessageBubbleRow(
    message: ChatMessageUi,
    showSenderHeader: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    val bubbleBg = if (message.isMine) {
        if (isDark) Color(0xFF163554) else MaterialTheme.colorScheme.primaryContainer
    } else {
        if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface
    }
    val bubbleBorder = if (message.isMine) {
        semantic.infoCyan.copy(alpha = 0.48f)
    } else {
        if (isDark) Color(0xFF243454) else MaterialTheme.colorScheme.outlineVariant
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!message.isMine) {
            MemberAvatar(
                fullName = message.senderName,
                avatarUri = message.avatarData,
                size = 34.dp,
                borderColor = semantic.infoCyan.copy(alpha = 0.4f)
            )
            Spacer(modifier = Modifier.size(8.dp))
        }

        Surface(
            modifier = Modifier.widthIn(max = 300.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isMine) 18.dp else 6.dp,
                bottomEnd = if (message.isMine) 6.dp else 18.dp
            ),
            color = bubbleBg,
            border = BorderStroke(1.dp, bubbleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showSenderHeader) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (message.isMine) "You" else message.senderName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (message.isMine) semantic.infoCyan else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (message.senderStreakDays > 0) {
                            Surface(
                                shape = CircleShape,
                                color = semantic.warningAmberContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
                                        text = "${message.senderStreakDays}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.warningAmber
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.isMine) {
                        Spacer(modifier = Modifier.size(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_chat_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDelete)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatComposerBar(
    placeholder: String,
    text: String,
    onTextChange: (String) -> Unit,
    isSending: Boolean,
    showQuickPrompts: Boolean,
    onQuickPromptClick: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    val canSend = text.trim().isNotEmpty() && !isSending

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        color = if (isDark) Color(0xFF0C1324) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDark) Color(0xFF1E2D4A) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showQuickPrompts) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ClubQuickPrompts) { prompt ->
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color(0xFF14213A) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                semantic.infoCyan.copy(alpha = 0.35f)
                            ),
                            onClick = { onQuickPromptClick(prompt) }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { updated -> if (updated.length <= 500) onTextChange(updated) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                    placeholder = {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { if (canSend) onSend() }
                    ),
                    supportingText = if (text.length >= 380) {
                        {
                            Text(
                                text = "${text.length}/500",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (text.length >= 490) semantic.alertCoral
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = if (isDark) Color(0xFF111B30) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        unfocusedContainerColor = if (isDark) Color(0xFF111B30) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        focusedBorderColor = semantic.infoCyan,
                        unfocusedBorderColor = if (isDark) Color(0xFF253759) else MaterialTheme.colorScheme.outlineVariant
                    )
                )

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("chat_send_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    onClick = { if (canSend) onSend() }
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF34D399)))
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_chat_send),
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemberPickerBottomSheet(
    members: List<ChatMemberSummary>,
    onDismiss: () -> Unit,
    onSelectMember: (ChatMemberSummary) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(members, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) members else members.filter { it.memberName.lowercase().contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("chat_member_picker_sheet"),
        containerColor = if (semantic.isDark) Color(0xFF0F182B) else MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Start Direct Message",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search club members...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                shape = RoundedCornerShape(16.dp)
            )

            if (filtered.isEmpty()) {
                Text(
                    text = "No matching club members found yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.userId }) { member ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (semantic.isDark) Color(0xFF15223C) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (semantic.isDark) Color(0xFF253759) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = { onSelectMember(member) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MemberAvatar(
                                    fullName = member.memberName,
                                    avatarUri = member.avatarData,
                                    size = 42.dp,
                                    borderColor = semantic.infoCyan.copy(alpha = 0.5f)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.memberName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${member.streakDays}d active streak",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.activeGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Color.Transparent)
        }
    }
}
