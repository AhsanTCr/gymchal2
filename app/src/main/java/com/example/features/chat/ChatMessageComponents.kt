package com.example.features.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.ImageCompressionUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun ChatTimelineDatePill(
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun ChatUnreadDividerPill(
    unreadCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            val label = if (unreadCount == 1) "1 New Message" else "$unreadCount New Messages"
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatMessageBubbleRow(
    row: ChatTimelineRow.MessageBubble,
    isDirectMessage: Boolean,
    isHighlighted: Boolean,
    onSwipeReply: (ChatMessageUi) -> Unit,
    onToggleReaction: (ChatMessageUi, String) -> Unit,
    onPinMessage: (ChatMessageUi) -> Unit,
    onEditMessage: (ChatMessageUi) -> Unit,
    onDeleteRequest: (ChatMessageUi) -> Unit,
    onOpenPhoto: (ChatMessageUi) -> Unit,
    onJumpToMessage: (String) -> Unit,
    onBlockUser: ((ChatMessageUi) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val msg = row.message
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var showActionMenu by remember(msg.id) { mutableStateOf(false) }

    val swipeThresholdPx = with(density) { 54.dp.toPx() }
    val maxSwipePx = with(density) { 74.dp.toPx() }
    val swipeOffsetX = remember(msg.id) { Animatable(0f) }
    var hapticTriggeredInGesture by remember(msg.id) { mutableStateOf(false) }

    val entrance = remember(msg.id) { Animatable(0f) }
    LaunchedEffect(msg.id) {
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    val highlightScale by animateFloatAsState(
        targetValue = if (isHighlighted || row.isActiveSearchMatch) 1.025f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bubble_highlight_scale"
    )
    val entranceOffsetYPx = with(density) { 12.dp.toPx() }

    val highlightColor by animateColorAsState(
        targetValue = when {
            isHighlighted || row.isActiveSearchMatch -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            row.isSearchMatch -> semantic.infoCyan.copy(alpha = 0.14f)
            else -> Color.Transparent
        },
        animationSpec = tween(240),
        label = "bubble_highlight"
    )

    val bubbleContainerColor = if (msg.isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val bubbleContentColor = if (msg.isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val bubbleBorderColor = when {
        isHighlighted || row.isActiveSearchMatch -> MaterialTheme.colorScheme.primary
        msg.isMine -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    }

    val bubbleShape = RoundedCornerShape(
        topStart = if (!msg.isMine && row.compactTop) 8.dp else 18.dp,
        topEnd = if (msg.isMine && row.compactTop) 8.dp else 18.dp,
        bottomStart = if (!msg.isMine && row.showAvatar) 4.dp else 18.dp,
        bottomEnd = if (msg.isMine) 4.dp else 18.dp
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(highlightColor, RoundedCornerShape(14.dp))
            .padding(
                top = if (row.compactTop) 2.dp else 8.dp,
                bottom = 2.dp
            )
    ) {
        val maxBubbleWidth = minOf(maxWidth * 0.78f, 360.dp)
        val swipeProgress = (swipeOffsetX.value / swipeThresholdPx).coerceIn(0f, 1f)

        // Reply hint icon revealed while swiping right
        if (swipeOffsetX.value > 4f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .alpha(swipeProgress),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val progress = entrance.value
                    alpha = 0.45f + 0.55f * progress
                    translationY = (1f - progress) * entranceOffsetYPx
                    val s = (0.95f + 0.05f * progress) * highlightScale
                    scaleX = s
                    scaleY = s
                }
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                .pointerInput(msg.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { hapticTriggeredInGesture = false },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (swipeOffsetX.value + dragAmount).coerceIn(0f, maxSwipePx)
                            scope.launch { swipeOffsetX.snapTo(next) }
                            if (!hapticTriggeredInGesture && next >= swipeThresholdPx) {
                                hapticTriggeredInGesture = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDragEnd = {
                            val triggered = swipeOffsetX.value >= swipeThresholdPx
                            scope.launch {
                                swipeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)
                                )
                            }
                            if (triggered) {
                                onSwipeReply(msg)
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                swipeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)
                                )
                            }
                        }
                    )
                },
            horizontalArrangement = if (msg.isMine) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!msg.isMine && isDirectMessage.not()) {
                if (row.showAvatar) {
                    MemberAvatar(
                        fullName = msg.senderName,
                        avatarUri = msg.avatarData,
                        size = 32.dp
                    )
                } else {
                    Spacer(modifier = Modifier.width(32.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                horizontalAlignment = if (msg.isMine) Alignment.End else Alignment.Start
            ) {
                Box {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 78.dp, max = maxBubbleWidth)
                            .clip(bubbleShape)
                            .combinedClickable(
                                onClick = {},
                                onDoubleClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleReaction(msg, "🔥")
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showActionMenu = true
                                }
                            )
                            .testTag("chat_message_${msg.id}"),
                        shape = bubbleShape,
                        color = bubbleContainerColor,
                        shadowElevation = if (isHighlighted || row.isActiveSearchMatch) 6.dp else 2.dp,
                        border = BorderStroke(
                            width = if (isHighlighted || row.isActiveSearchMatch) 1.6.dp else 1.dp,
                            color = bubbleBorderColor
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (row.showSenderHeader) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (msg.senderStreakDays > 0) {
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
                                                    text = "${msg.senderStreakDays}d",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = semantic.warningAmber
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Quoted Reply Block
                            if (!msg.replyToSnippet.isNullOrBlank()) {
                                val targetId = msg.replyToId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (!targetId.isNullOrBlank()) {
                                                Modifier.clickable { onJumpToMessage(targetId) }
                                            } else Modifier
                                        ),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.replyToSender?.ifBlank { "Member" } ?: "Member",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = msg.replyToSnippet,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Photo Attachment
                            if (!msg.imageData.isNullOrBlank()) {
                                val photoBitmap = remember(msg.imageData) {
                                    ImageCompressionUtils.decodeBase64DataUri(msg.imageData)?.asImageBitmap()
                                }
                                if (photoBitmap != null) {
                                    Image(
                                        bitmap = photoBitmap,
                                        contentDescription = stringResource(R.string.cd_chat_photo_attachment),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenPhoto(msg) }
                                            .testTag("chat_photo_${msg.id}")
                                    )
                                }
                            }

                            // Today's Workout Progress Card
                            val cardData = remember(msg.workoutCardSummary) {
                                ChatDomainUtils.parseWorkoutCardSummary(msg.workoutCardSummary)
                            }
                            if (cardData != null) {
                                WorkoutProgressBubbleCard(data = cardData)
                            }

                            // Text Body
                            if (msg.text.isNotBlank()) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bubbleContentColor
                                )
                            }

                            // Footer Metadata: edited + time + DM read receipt
                            Row(
                                modifier = Modifier.align(Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (msg.isEdited) {
                                    Text(
                                        text = stringResource(R.string.chat_edited_tag),
                                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                        color = bubbleContentColor.copy(alpha = 0.65f)
                                    )
                                }
                                Text(
                                    text = msg.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bubbleContentColor.copy(alpha = 0.7f)
                                )
                                if (isDirectMessage && msg.isMine) {
                                    Icon(
                                        imageVector = if (msg.isReadByPartner) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                        contentDescription = if (msg.isReadByPartner) "Read" else "Sent",
                                        tint = if (msg.isReadByPartner) semantic.infoCyan else bubbleContentColor.copy(alpha = 0.65f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Long-Press Quick Reaction + Action Menu
                    DropdownMenu(
                        expanded = showActionMenu,
                        onDismissRequest = { showActionMenu = false },
                        containerColor = semantic.modalSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChatDomainUtils.QuickReactions.forEach { emoji ->
                                val selected = msg.myReaction == emoji
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    onClick = {
                                        showActionMenu = false
                                        onToggleReaction(msg, emoji)
                                    },
                                    modifier = Modifier.testTag("chat_react_${emoji}_${msg.id}")
                                ) {
                                    Text(
                                        text = emoji,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_reply_action)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                            onClick = {
                                showActionMenu = false
                                onSwipeReply(msg)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_pin_message)) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                            onClick = {
                                showActionMenu = false
                                onPinMessage(msg)
                            }
                        )
                        if (msg.text.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_copy_action)) },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    clipboard.setText(AnnotatedString(msg.text))
                                    showActionMenu = false
                                }
                            )
                        }
                        if (msg.canEdit) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_edit_action)) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    showActionMenu = false
                                    onEditMessage(msg)
                                }
                            )
                        } else if (msg.canPromptProEdit) {
                            DropdownMenuItem(
                                text = { Text("${stringResource(R.string.chat_edit_action)} (Pro)") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                onClick = {
                                    showActionMenu = false
                                    onEditMessage(msg)
                                },
                                modifier = Modifier.testTag("chat_edit_pro_menu_${msg.id}")
                            )
                        }
                        if (msg.isMine) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.chat_delete_action),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showActionMenu = false
                                    onDeleteRequest(msg)
                                }
                            )
                        } else if (onBlockUser != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Block ${msg.senderName.substringBefore(' ')}",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showActionMenu = false
                                    onBlockUser(msg)
                                },
                                modifier = Modifier.testTag("chat_block_user_menu_${msg.senderId}")
                            )
                        }
                    }
                }

                // Anchored Live-Animated Reaction Chips Row
                AnimatedVisibility(
                    visible = msg.reactions.isNotEmpty(),
                    enter = fadeIn(tween(180)) + expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    val grouped = remember(msg.reactions) {
                        msg.reactions.values.groupingBy { it }.eachCount().entries.toList()
                    }
                    Row(
                        modifier = Modifier
                            .padding(top = 3.dp, start = 4.dp, end = 4.dp)
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        grouped.forEach { (emoji, count) ->
                            val isMyReaction = msg.myReaction == emoji
                            var prevCount by remember(msg.id, emoji) { mutableIntStateOf(count) }
                            var prevMine by remember(msg.id, emoji) { mutableStateOf(isMyReaction) }
                            var popTrigger by remember(msg.id, emoji) { mutableStateOf(false) }

                            LaunchedEffect(count, isMyReaction) {
                                if (count > prevCount || (!prevMine && isMyReaction)) {
                                    popTrigger = true
                                    delay(180L)
                                    popTrigger = false
                                }
                                prevCount = count
                                prevMine = isMyReaction
                            }

                            val chipScale by animateFloatAsState(
                                targetValue = if (popTrigger) 1.18f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "reaction_chip_pop"
                            )
                            val chipBgColor by animateColorAsState(
                                targetValue = if (isMyReaction) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                animationSpec = tween(200),
                                label = "reaction_chip_bg"
                            )
                            val chipBorderColor by animateColorAsState(
                                targetValue = if (isMyReaction) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                animationSpec = tween(200),
                                label = "reaction_chip_border"
                            )

                            Surface(
                                shape = CircleShape,
                                color = chipBgColor,
                                border = BorderStroke(1.dp, chipBorderColor),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleReaction(msg, emoji)
                                },
                                modifier = Modifier.graphicsLayer {
                                    scaleX = chipScale
                                    scaleY = chipScale
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(text = emoji, style = MaterialTheme.typography.labelSmall)
                                    if (count > 1) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutProgressBubbleCard(
    data: WorkoutProgressCardData,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Today's Progress",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = semantic.warningAmberContainer
                ) {
                    Text(
                        text = "${data.streakDays}d streak",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.warningAmber,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (data.checkedInToday) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (data.checkedInToday) "Checked in at gym today" else "Training day pending check-in",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (data.checkedInToday) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Protein Goal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${data.proteinPercent}% (${data.proteinSummary})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { (data.proteinPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = semantic.infoCyan,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            }
        }
    }
}
