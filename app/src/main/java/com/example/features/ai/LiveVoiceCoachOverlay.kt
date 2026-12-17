package com.example.features.ai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun LiveVoiceCoachOverlay(
    visible: Boolean,
    providerTitle: String,
    voiceStatus: VoiceCoachStatus,
    partialTranscript: String,
    rmsLevel: Float,
    voiceError: String?,
    isAutoListenEnabled: Boolean,
    isGenerating: Boolean,
    latestUserPrompt: String?,
    latestAssistantReply: String?,
    onOrbTap: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleAutoListen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
        modifier = modifier
    ) {
        BackHandler(enabled = visible) { onClose() }

        val semantic = LocalGymSemanticColors.current
        val skyCobalt = MaterialTheme.colorScheme.primary
        val softIndigo = MaterialTheme.colorScheme.tertiary
        val skyCyan = semantic.infoCyan

        val effectiveStatus = when {
            isGenerating -> VoiceCoachStatus.THINKING
            else -> voiceStatus
        }

        val pulseTransition = rememberInfiniteTransition(label = "live_voice_orb_pulse")
        val ambientBreath by pulseTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (effectiveStatus) {
                        VoiceCoachStatus.LISTENING -> 900
                        VoiceCoachStatus.SPEAKING -> 720
                        VoiceCoachStatus.THINKING -> 1100
                        else -> 2100
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_breath"
        )
        val liveRmsScale by animateFloatAsState(
            targetValue = when (effectiveStatus) {
                VoiceCoachStatus.LISTENING -> 1f + (rmsLevel * 0.24f)
                VoiceCoachStatus.SPEAKING -> 1.06f
                else -> 1f
            },
            animationSpec = spring(stiffness = 280f),
            label = "live_rms_scale"
        )
        val orbTint by animateColorAsState(
            targetValue = when (effectiveStatus) {
                VoiceCoachStatus.LISTENING -> skyCyan
                VoiceCoachStatus.THINKING -> softIndigo
                VoiceCoachStatus.SPEAKING -> semantic.activeGreen
                VoiceCoachStatus.ERROR -> semantic.alertCoral
                VoiceCoachStatus.IDLE -> skyCobalt
            },
            animationSpec = tween(250),
            label = "orb_tint"
        )

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("live_voice_overlay"),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                orbTint.copy(alpha = if (semantic.isDark) 0.14f else 0.08f),
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top header bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = orbTint.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, orbTint.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = orbTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "On-Device Live • $providerTitle",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = onToggleAutoListen,
                                shape = CircleShape,
                                color = if (isAutoListenEnabled) {
                                    skyCobalt.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isAutoListenEnabled) skyCobalt.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_voice_autolisten_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Hearing,
                                        contentDescription = "Auto listen after reply",
                                        tint = if (isAutoListenEnabled) skyCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isAutoListenEnabled) "Auto" else "Manual",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isAutoListenEnabled) skyCobalt else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_voice_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close live voice mode",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Center orb + live transcript/reply preview
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val statusTitle = when (effectiveStatus) {
                            VoiceCoachStatus.LISTENING -> "Listening..."
                            VoiceCoachStatus.THINKING -> "Thinking..."
                            VoiceCoachStatus.SPEAKING -> "Speaking on your phone..."
                            VoiceCoachStatus.ERROR -> "Tap the orb to try again"
                            VoiceCoachStatus.IDLE -> "Tap the orb & speak"
                        }
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = orbTint,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(22.dp))

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(210.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val s = ambientBreath * liveRmsScale
                                        scaleX = s
                                        scaleY = s
                                    }
                            ) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(
                                            orbTint.copy(alpha = 0.28f),
                                            softIndigo.copy(alpha = 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                            }

                            Surface(
                                onClick = onOrbTap,
                                shape = CircleShape,
                                shadowElevation = 14.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(124.dp)
                                    .graphicsLayer {
                                        scaleX = liveRmsScale
                                        scaleY = liveRmsScale
                                    }
                                    .testTag("live_voice_orb_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(orbTint, softIndigo)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (effectiveStatus) {
                                            VoiceCoachStatus.LISTENING -> Icons.Rounded.GraphicEq
                                            VoiceCoachStatus.SPEAKING -> Icons.AutoMirrored.Rounded.VolumeUp
                                            VoiceCoachStatus.THINKING -> Icons.Rounded.AutoAwesome
                                            else -> Icons.Rounded.Mic
                                        },
                                        contentDescription = statusTitle,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(46.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        val displayBody = when {
                            !voiceError.isNullOrBlank() -> voiceError
                            partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                            !latestAssistantReply.isNullOrBlank() -> latestAssistantReply
                            !latestUserPrompt.isNullOrBlank() -> "You asked: \"$latestUserPrompt\""
                            else -> "Speak any fitness, diet, or club question. Speech recognition & voice playback run right on your phone."
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            border = BorderStroke(
                                1.dp,
                                if (!voiceError.isNullOrBlank()) {
                                    semantic.alertCoral.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!latestUserPrompt.isNullOrBlank() && partialTranscript.isBlank() && voiceError.isNullOrBlank()) {
                                    Text(
                                        text = "You: $latestUserPrompt",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = skyCobalt,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = displayBody,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = if (!voiceError.isNullOrBlank()) {
                                        semantic.alertCoral
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }

                    // Bottom controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        if (effectiveStatus == VoiceCoachStatus.SPEAKING) {
                            OutlinedButton(
                                onClick = onStopSpeaking,
                                shape = CircleShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("live_voice_mute_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = "Mute voice",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text("Mute")
                            }
                        }

                        Button(
                            onClick = onOrbTap,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = orbTint,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("live_voice_primary_action_button")
                        ) {
                            Icon(
                                imageVector = when (effectiveStatus) {
                                    VoiceCoachStatus.LISTENING,
                                    VoiceCoachStatus.THINKING,
                                    VoiceCoachStatus.SPEAKING -> Icons.Rounded.Stop
                                    else -> Icons.Rounded.Mic
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = when (effectiveStatus) {
                                    VoiceCoachStatus.LISTENING -> "Stop Mic"
                                    VoiceCoachStatus.THINKING -> "Cancel"
                                    VoiceCoachStatus.SPEAKING -> "Interrupt & Speak"
                                    else -> "Speak Now"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        OutlinedButton(
                            onClick = onClose,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.alertCoral),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("live_voice_end_button")
                        ) {
                            Text("End", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
