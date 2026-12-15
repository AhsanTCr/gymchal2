package com.example.features.ai

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.profile.copyTextToClipboard
import com.example.remote.ProRestrictionTrigger
import com.example.remote.RemoteControlConfig
import com.example.ui.components.InfoHintButton
import com.example.ui.theme.LocalGymSemanticColors
import kotlin.math.abs

@Composable
fun CreatorAiAssistantScreen(
    viewModel: CreatorAiViewModel,
    remoteConfig: RemoteControlConfig,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .testTag("creator_ai_screen")
    ) {
        // Minimal Flagship Top Bar (Back + Centered Model Capsule Switcher + New Chat)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("creator_ai_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // Centered Model Capsule Switcher: GPT Astra 6.3 | Sonnet 5.5
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive
                    val canPromptLockedSwitch = remoteConfig.proConfig.isTriggerEnabled(
                        ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK
                    )
                    val orderedProviders = listOf(AiProvider.GROQ, AiProvider.GEMINI)
                    orderedProviders.forEach { provider ->
                        val selected = state.selectedProvider == provider
                        val clickable = !state.isGenerating && (canSwitchModels || (!selected && canPromptLockedSwitch))
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = clickable) {
                                    viewModel.selectProvider(provider)
                                }
                                .testTag("ai_provider_pill_${provider.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (provider == AiProvider.GEMINI) {
                                        Icons.Rounded.AutoAwesome
                                    } else {
                                        Icons.Rounded.Bolt
                                    },
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    if (!canSwitchModels) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Pro required to switch models",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(13.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = { viewModel.clearConversation() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("creator_ai_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = "New conversation",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // Offline Quick Info Card (only when offline)
        if (state.isOffline) {
            OfflineQuickInfoBanner(quick = state.quickInfo)
        }

        // Quota / Anti-Spam Notice
        state.quotaNotice?.let { notice ->
            Surface(
                color = semantic.warningAmberContainer,
                border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.dismissNotice() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Main Chat / Flagship Empty Hero Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.messages.isEmpty() && state.failoverError == null) {
                AiEmptyHeroWorkspace(
                    selectedProvider = state.selectedProvider,
                    welcomeMessage = remoteConfig.aiWelcomeMessage,
                    usage = state.usage,
                    starterPrompts = state.starterPrompts,
                    onSelectStarter = { viewModel.sendPrompt(it) }
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    val canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive
                    val canShowSwitchAction = canSwitchModels ||
                        remoteConfig.proConfig.isTriggerEnabled(ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK)

                    items(state.messages, key = { it.id }) { msg ->
                        if (msg.isUser) {
                            UserPromptRow(text = msg.text)
                        } else {
                            EditorialAssistantRow(
                                message = msg,
                                canSwitchModel = canShowSwitchAction && !state.isGenerating,
                                isSwitchLockedToPro = !canSwitchModels,
                                onCopy = { copyTextToClipboard(context, "AI Reply", msg.text) },
                                onRetry = { viewModel.retryAssistantMessage(msg.id, switchProvider = false) },
                                onSwitchAndRetry = { viewModel.retryAssistantMessage(msg.id, switchProvider = true) }
                            )
                        }
                    }

                    state.failoverError?.let { err ->
                        item(key = "failover_error_card") {
                            AiFailoverRecoveryCard(
                                error = err,
                                canSwitch = canShowSwitchAction,
                                isSwitchLockedToPro = !canSwitchModels,
                                onSwitchAndRetry = { viewModel.switchToAlternateAiAndRetry() },
                                onRetrySame = { viewModel.retrySameProvider() }
                            )
                        }
                    }
                }
            }
        }

        // Floating Pill Composer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (inputText.isNotBlank()) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    }
                ),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp, max = 120.dp)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Message ${state.selectedProvider.displayName}...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creator_ai_prompt_input")
                        )
                    }

                    Surface(
                        onClick = {
                            val toSend = inputText
                            if (toSend.isNotBlank() && !state.isGenerating) {
                                inputText = ""
                                viewModel.sendPrompt(toSend)
                            }
                        },
                        enabled = inputText.isNotBlank() && !state.isGenerating,
                        shape = CircleShape,
                        color = if (inputText.isNotBlank() && !state.isGenerating) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("creator_ai_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Send AI message",
                                    tint = if (inputText.isNotBlank()) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiEmptyHeroWorkspace(
    selectedProvider: AiProvider,
    welcomeMessage: String,
    usage: AiUsageSnapshot,
    starterPrompts: List<String>,
    onSelectStarter: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                        semantic.infoCyan.copy(alpha = 0.16f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selectedProvider == AiProvider.GEMINI) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.Bolt
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "Ask anything",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = welcomeMessage.ifBlank {
                        "Workouts, nutrition & club info."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        val quotaLabel = if (usage.isUnlimitedDevMode) {
                            "${selectedProvider.displayName} • Unlimited"
                        } else {
                            "${selectedProvider.displayName} • ${usage.remainingToday}/${usage.dailyLimit} left"
                        }
                        Text(
                            text = quotaLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    InfoHintButton(
                        title = selectedProvider.displayName,
                        details = buildString {
                            append("Model: ${selectedProvider.displayName}\n")
                            if (usage.isUnlimitedDevMode) {
                                append("Unlimited messages active.")
                            } else {
                                append("${usage.remainingToday} of ${usage.dailyLimit} messages remaining today.")
                            }
                        },
                        testTag = "ai_quota_info_button"
                    )
                }
            }
        }

        if (starterPrompts.isNotEmpty()) {
            item {
                val rows = starterPrompts.chunked(2)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { prompt ->
                                Surface(
                                    onClick = { onSelectStarter(prompt) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 74.dp)
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPromptRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp
            ),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
            )
        }
    }
}

@Composable
private fun EditorialAssistantRow(
    message: AiChatMessage,
    canSwitchModel: Boolean,
    isSwitchLockedToPro: Boolean,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onSwitchAndRetry: () -> Unit
) {
    val provider = message.provider ?: AiProvider.GEMINI
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (provider == AiProvider.GEMINI) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.Bolt
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = provider.displayName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (message.isStreaming && message.text.isBlank()) {
            StreamingPulseDots()
        } else {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (!message.isStreaming && message.text.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onCopy,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy response",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    onClick = onRetry,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Regenerate reply",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (canSwitchModel) {
                    Surface(
                        onClick = onSwitchAndRetry,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isSwitchLockedToPro) Icons.Rounded.Lock else Icons.Rounded.SwapHoriz,
                                contentDescription = "Ask ${provider.opposite().displayName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isSwitchLockedToPro) {
                                    "Try ${provider.opposite().displayName} (Pro)"
                                } else {
                                    "Try ${provider.opposite().displayName}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingPulseDots() {
    val transition = rememberInfiniteTransition(label = "ai_streaming_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_phase"
    )
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until 3) {
            val alpha = (1f - abs(phase - idx).coerceAtMost(1f)).coerceIn(0.25f, 1f)
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
fun AiPausedScreen(
    title: String,
    message: String,
    onNavigateBack: () -> Unit,
    showUpgradeToPro: Boolean = false,
    upgradeCtaLabel: String = "Upgrade to Pro",
    onUpgradeToPro: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(24.dp)
            .testTag("ai_paused_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = semantic.warningAmberContainer,
            border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PauseCircleOutline,
                    contentDescription = "Assistant paused",
                    tint = semantic.warningAmber,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title.ifBlank { "AI Assistant Paused" },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message.ifBlank { "Temporarily paused by admin." },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        )
        Spacer(Modifier.height(20.dp))
        if (showUpgradeToPro) {
            Button(
                onClick = onUpgradeToPro,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_paused_upgrade_pro_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = upgradeCtaLabel.ifBlank { "Upgrade to Pro" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        OutlinedButton(
            onClick = onNavigateBack,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("Go Back")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiFailoverRecoveryCard(
    error: AiFailoverError,
    canSwitch: Boolean,
    isSwitchLockedToPro: Boolean,
    onSwitchAndRetry: () -> Unit,
    onRetrySame: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = semantic.alertCoralContainer,
        border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_failover_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${error.failedProvider.displayName} failed",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = semantic.alertCoral
            )
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canSwitch) {
                    Button(
                        onClick = onSwitchAndRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_switch_retry_button")
                    ) {
                        Icon(
                            imageVector = if (isSwitchLockedToPro) Icons.Rounded.Lock else Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            if (isSwitchLockedToPro) {
                                "Switch to ${error.alternateProvider.displayName} (Pro)"
                            } else {
                                "Switch to ${error.alternateProvider.displayName} & Retry"
                            }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRetrySame,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_retry_same_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Retry ${error.failedProvider.displayName}")
                }
            }
        }
    }
}

@Composable
private fun OfflineQuickInfoBanner(quick: CreatorQuickInfoSnapshot) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semantic.warningAmberContainer,
        border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("ai_offline_quick_info_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = semantic.warningAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = "Offline Cache",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.warningAmber
                )
            }
            Text(
                text = "${quick.creatorName} (${quick.creatorHandle}) • ${quick.clubName}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Monthly Fee: Rs. ${quick.monthlyFeeAmount} (${quick.membershipGraceDays}d grace) • WhatsApp: ${quick.whatsAppNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
