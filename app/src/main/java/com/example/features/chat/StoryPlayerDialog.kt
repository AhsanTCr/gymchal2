package com.example.features.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import java.io.File

@Composable
fun StoryPlayerDialog(
    stories: List<RankedClubStoryUi>,
    activeStoryId: String,
    onSelectStory: (String) -> Unit,
    onLoadVideoFile: suspend (storyId: String) -> Result<File>,
    onToggleLike: (RankedClubStoryUi) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onDeleteStory: ((String) -> Unit)? = null,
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
        onLoadVideoFile(story.storyId)
            .onSuccess { videoFile = it }
            .onFailure { loadError = it.message ?: "Unable to stream story clip." }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070A10))
                .testTag("story_player_dialog")
        ) {
            // Video & tap-to-advance/previous layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(story.storyId, stories.size, currentIndex) {
                        detectTapGestures { offset ->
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
                // Multi-segment queue indicator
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

            // Bottom caption + Like & Subscribe bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.8f)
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
        }
    }
}
