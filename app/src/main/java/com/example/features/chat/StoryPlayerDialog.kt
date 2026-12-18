package com.example.features.chat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.utils.DateTimeUtils
import java.io.File
import kotlin.math.abs

@Composable
fun StoryPlayerDialog(
    stories: List<RankedClubStoryUi>,
    activeStoryId: String,
    onSelectStory: (String) -> Unit,
    onLoadVideoFile: suspend (storyId: String) -> Result<File>,
    onToggleLike: (RankedClubStoryUi) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onDeleteStory: ((String) -> Unit)? = null,
    onAddStoryClick: (() -> Unit)? = null,
    onRecordStoryView: ((RankedClubStoryUi) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val currentIndex = stories.indexOfFirst { it.storyId == activeStoryId }.takeIf { it >= 0 } ?: 0
    val story = stories.getOrNull(currentIndex)
    if (story == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var videoFile by remember(story.storyId) { mutableStateOf<File?>(null) }
    var loadError by remember(story.storyId) { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var progress by remember(story.storyId) { mutableFloatStateOf(0f) }
    var showViewersSheet by remember(story.storyId) { mutableStateOf(false) }

    val rankAccent = when (story.rankPosition) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> semantic.infoCyan
    }

    LaunchedEffect(story.storyId) {
        progress = 0f
        videoFile = null
        loadError = null
        showViewersSheet = false
        if (!story.isMine) {
            onRecordStoryView?.invoke(story)
        }
        onLoadVideoFile(story.storyId)
            .onSuccess { videoFile = it }
            .onFailure { loadError = it.message ?: "Unable to stream story clip." }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(enabled = showViewersSheet) {
            showViewersSheet = false
        }
        BackHandler(enabled = !showViewersSheet, onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070A10))
                .testTag("story_player_dialog")
        ) {
            // Video & tap-to-advance/previous + vertical pull to open viewers on own story
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(story.storyId, stories.size, currentIndex) {
                        detectTapGestures { offset ->
                            if (showViewersSheet) {
                                showViewersSheet = false
                                return@detectTapGestures
                            }
                            val isLeftZone = offset.x < size.width * 0.33f
                            if (isLeftZone) {
                                if (currentIndex > 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectStory(stories[currentIndex - 1].storyId)
                                } else {
                                    progress = 0f
                                }
                            } else {
                                if (currentIndex < stories.lastIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectStory(stories[currentIndex + 1].storyId)
                                } else {
                                    onDismiss()
                                }
                            }
                        }
                    }
                    .then(
                        if (story.isMine) {
                            Modifier.pointerInput(story.storyId) {
                                var dragAccum = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragAccum += dragAmount
                                        if (!showViewersSheet && abs(dragAccum) > 36f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showViewersSheet = true
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
            ) {
                val loadedFile = videoFile
                when {
                    loadedFile != null -> {
                        LoopingLocalMp4Texture(
                            videoFile = loadedFile,
                            muted = isMuted,
                            modifier = Modifier.fillMaxSize(),
                            onProgressFraction = { progress = it }
                        )
                    }
                    !loadError.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = loadError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            OutlinedButton(onClick = onDismiss) {
                                Text("Close", color = Color.White)
                            }
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = semantic.infoCyan)
                            Text(
                                text = "Loading ${story.durationSeconds}s story...",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Top segmented progress + creator chrome
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { index, _ ->
                        val segmentProgress = when {
                            index < currentIndex -> 1f
                            index == currentIndex -> progress.coerceIn(0f, 1f)
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segmentProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (index == currentIndex) rankAccent else Color.White.copy(alpha = 0.9f),
                            trackColor = Color.White.copy(alpha = 0.26f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MemberAvatar(
                            fullName = story.authorName,
                            avatarUri = story.authorAvatarData,
                            size = 38.dp,
                            borderColor = rankAccent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = story.authorName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = rankAccent.copy(alpha = 0.24f)
                                ) {
                                    Text(
                                        text = "#${story.rankPosition}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = rankAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = semantic.warningAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${story.authorStreakDays}d streak • ${story.timeRemainingLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Unmute story" else "Mute story",
                                tint = Color.White
                            )
                        }
                        if (story.isMine && onAddStoryClick != null) {
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onAddStoryClick()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("story_player_add")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_story_record),
                                    tint = Color.White
                                )
                            }
                        }
                        if (story.isMine && onDeleteStory != null) {
                            IconButton(
                                onClick = {
                                    val nextStory = stories.getOrNull(currentIndex + 1)
                                        ?: stories.getOrNull(currentIndex - 1)
                                    onDeleteStory(story.storyId)
                                    if (nextStory != null && stories.size > 1) {
                                        onSelectStory(nextStory.storyId)
                                    } else {
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("story_player_delete")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete story",
                                    tint = semantic.alertCoral
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("story_player_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_story_close),
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom caption + Like / Viewers / Subscribe bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (story.caption.isNotBlank()) {
                    Text(
                        text = story.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }

                if (story.isMine) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showViewersSheet = true
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .pointerInput(story.storyId) {
                                var dragDelta = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragDelta = 0f },
                                    onVerticalDrag = { _, dy ->
                                        dragDelta += dy
                                        if (abs(dragDelta) > 22f) {
                                            showViewersSheet = true
                                        }
                                    }
                                )
                            }
                            .testTag("story_player_viewers_handle")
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "Story viewers",
                                    tint = semantic.infoCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${story.viewers.size} ${if (story.viewers.size == 1) "viewer" else "viewers"}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                if (story.viewers.isNotEmpty()) {
                                    Box(modifier = Modifier.width((minOf(story.viewers.size, 3) * 16 + 10).dp)) {
                                        story.viewers.take(3).forEachIndexed { idx, viewer ->
                                            MemberAvatar(
                                                fullName = viewer.viewerName,
                                                avatarUri = viewer.viewerAvatarData,
                                                size = 22.dp,
                                                borderColor = Color.White,
                                                modifier = Modifier.offset(x = (idx * 14).dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Pull to view",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (story.isLikedByMe) semantic.alertCoral.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.dp,
                            if (story.isLikedByMe) semantic.alertCoral else Color.White.copy(alpha = 0.3f)
                        ),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLike(story)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("story_player_like_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (story.isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_story_like),
                                tint = if (story.isLikedByMe) semantic.alertCoral else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${story.likeCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (stories.size > 1) {
                            Text(
                                text = "${currentIndex + 1} / ${stories.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.68f)
                            )
                        }
                        if (!story.isMine) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleSubscribe(story.authorUid)
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (story.isAuthorSubscribed) semantic.activeGreen else MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("story_player_subscribe_button")
                            ) {
                                Text(
                                    text = if (story.isAuthorSubscribed) {
                                        stringResource(R.string.stories_subscribed)
                                    } else {
                                        stringResource(R.string.stories_subscribe)
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            // Story Viewers Drawer (shown on pull or tap for own story)
            AnimatedVisibility(
                visible = showViewersSheet && story.isMine,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.52f))
                        .clickable { showViewersSheet = false }
                )
            }

            AnimatedVisibility(
                visible = showViewersSheet && story.isMine,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .pointerInput(Unit) {
                            var closeDrag = 0f
                            detectVerticalDragGestures(
                                onDragStart = { closeDrag = 0f },
                                onVerticalDrag = { _, dy ->
                                    closeDrag += dy
                                    if (closeDrag > 52f) {
                                        showViewersSheet = false
                                    }
                                }
                            )
                        }
                        .testTag("story_player_viewers_sheet")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                                .align(Alignment.CenterHorizontally)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = semantic.infoCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Watched by (${story.viewers.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showViewersSheet = false },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close viewers",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        if (story.viewers.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No viewers yet — check back soon after members watch your clip.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                items(story.viewers, key = { it.viewerUid }) { viewer ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        MemberAvatar(
                                            fullName = viewer.viewerName,
                                            avatarUri = viewer.viewerAvatarData,
                                            size = 40.dp,
                                            borderColor = semantic.infoCyan
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = viewer.viewerName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (viewer.viewedAtMillis > 0L) {
                                                Text(
                                                    text = "Watched ${DateTimeUtils.formatChatTime(viewer.viewedAtMillis)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }
}
