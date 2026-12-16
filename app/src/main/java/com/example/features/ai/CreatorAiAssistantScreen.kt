package com.example.features.ai

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.profile.copyTextToClipboard
import com.example.remote.ProRestrictionTrigger
import com.example.remote.RemoteControlConfig
import com.example.ui.components.InfoHintButton
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private fun AiProvider.cleanUiTitle(): String = when (this) {
    AiProvider.GROQ -> "GPT 6.3"
    AiProvider.OPENROUTER -> "OpenRouter"
}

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
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val activeTitle = state.selectedProvider.cleanUiTitle()
    val openRouterSlug = remoteConfig.openRouterModel.substringAfterLast('/')
    val groqSlug = remoteConfig.groqModel.substringAfterLast('/')
    val activeModelSubtitle = if (state.selectedProvider == AiProvider.GROQ) groqSlug else openRouterSlug

    val skyCobalt = MaterialTheme.colorScheme.primary
    val softIndigo = MaterialTheme.colorScheme.tertiary
    val skyCyan = semantic.infoCyan

    val canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive
    val canPromptLockedSwitch = remoteConfig.proConfig.isTriggerEnabled(
        ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK
    )
    val canShowSwitchAction = canSwitchModels || canPromptLockedSwitch

    val canvasTopColor = if (semantic.isDark) {
        MaterialTheme.colorScheme.background
    } else {
        Color(0xFFFAFBFD)
    }
    val canvasBottomColor = if (semantic.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        Color(0xFFFFFFFF)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(canvasTopColor, canvasBottomColor)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .testTag("creator_ai_screen")
    ) {
        // Subtle ambient top atmospheric glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowAlpha = if (semantic.isDark) 0.09f else 0.06f
            val r = (size.minDimension * 0.65f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        skyCobalt.copy(alpha = glowAlpha),
                        softIndigo.copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.10f),
                    radius = r
                ),
                center = Offset(size.width * 0.5f, size.height * 0.10f),
                radius = r
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Single-row clean editorial top bar (clean GPT 6.3 / OpenRouter title, no club-coach branding)
            SingleRowEditorialAiHeader(
                activeTitle = activeTitle,
                isGenerating = state.isGenerating,
                hasConversation = state.messages.isNotEmpty() || state.failoverError != null,
                onBack = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNavigateBack()
                },
                onNewChat = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.clearConversation()
                }
            )

            AnimatedVisibility(visible = state.isOffline) {
                OfflineStatusBanner(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    onRetryCheck = { viewModel.recheckConnectivity() },
                    testTag = "ai_offline_quick_info_card"
                )
            }

            AnimatedVisibility(visible = !state.quotaNotice.isNullOrBlank()) {
                val notice = state.quotaNotice.orEmpty()
                Surface(
                    color = semantic.warningAmberContainer.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissNotice() },
                            modifier = Modifier.minimumInteractiveComponentSize()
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

            // Main stage + sleek bottom pill bar with integrated model toggle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isEmptyState = state.messages.isEmpty() && state.failoverError == null
                AnimatedContent(
                    targetState = isEmptyState,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    },
                    label = "ai_workspace_stage",
                    modifier = Modifier.fillMaxSize()
                ) { empty ->
                    if (empty) {
                        AiCompactHeroEmptyWorkspace(
                            selectedProvider = state.selectedProvider,
                            activeModelSlug = activeModelSubtitle,
                            welcomeMessage = remoteConfig.aiWelcomeMessage,
                            usage = state.usage,
                            starterPrompts = state.starterPrompts,
                            onSelectStarter = { prompt ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendPrompt(prompt)
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 740.dp),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = 12.dp,
                                bottom = 146.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            items(state.messages, key = { it.id }) { msg ->
                                if (msg.isUser) {
                                    CleanUserPromptBubble(
                                        text = msg.text,
                                        skyCobalt = skyCobalt,
                                        softIndigo = softIndigo
                                    )
                                } else {
                                    BorderlessAssistantReplyStream(
                                        message = msg,
                                        canSwitchModel = canShowSwitchAction && !state.isGenerating,
                                        isSwitchLockedToPro = !canSwitchModels,
                                        skyCobalt = skyCobalt,
                                        softIndigo = softIndigo,
                                        onCopy = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            copyTextToClipboard(context, "AI Reply", msg.text)
                                        },
                                        onRetry = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.retryAssistantMessage(msg.id, switchProvider = false)
                                        },
                                        onSwitchAndRetry = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.retryAssistantMessage(msg.id, switchProvider = true)
                                        }
                                    )
                                }
                            }

                            state.failoverError?.let { err ->
                                item(key = "failover_error_card") {
                                    AiFailoverRecoveryCard(
                                        error = err,
                                        canSwitch = canShowSwitchAction,
                                        isSwitchLockedToPro = !canSwitchModels,
                                        onSwitchAndRetry = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.switchToAlternateAiAndRetry()
                                        },
                                        onRetrySame = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.retrySameProvider()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating sleek bottom composer pill with embedded OpenRouter / GPT 6.3 toggle
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.30f to canvasBottomColor.copy(alpha = 0.90f),
                                1.0f to canvasBottomColor
                            )
                        )
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SleekPillMessageBar(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        selectedProvider = state.selectedProvider,
                        isGenerating = state.isGenerating,
                        canSwitchModels = canSwitchModels,
                        canPromptLockedSwitch = canPromptLockedSwitch,
                        skyCobalt = skyCobalt,
                        softIndigo = softIndigo,
                        skyCyan = skyCyan,
                        onSelectProvider = { provider ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectProvider(provider)
                        },
                        onSend = {
                            val toSend = inputText
                            if (toSend.isNotBlank() && !state.isGenerating) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inputText = ""
                                viewModel.sendPrompt(toSend)
                            }
                        },
                        onStop = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.stopGeneration()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleRowEditorialAiHeader(
    activeTitle: String,
    isGenerating: Boolean,
    hasConversation: Boolean,
    onBack: () -> Unit,
    onNewChat: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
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

            // Centered clean active model title (GPT 6.3 / OpenRouter)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (isGenerating) semantic.infoCyan else semantic.activeGreen
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = activeTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onNewChat,
                enabled = hasConversation,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .alpha(if (hasConversation) 1f else 0.35f)
                    .testTag("creator_ai_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = "New conversation",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    }
}

@Composable
private fun AiCompactHeroEmptyWorkspace(
    selectedProvider: AiProvider,
    activeModelSlug: String,
    welcomeMessage: String,
    usage: AiUsageSnapshot,
    starterPrompts: List<String>,
    onSelectStarter: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val cleanTitle = selectedProvider.cleanUiTitle()

    val transition = rememberInfiniteTransition(label = "ai_orb_pulse")
    val orbScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_orb_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Centered ambient orb + GPT 6.3 / OpenRouter title
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                primary.copy(alpha = 0.22f),
                                tertiary.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = orbScale
                            scaleY = orbScale
                        }
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(primary, tertiary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (selectedProvider == AiProvider.GROQ) {
                            Icons.Rounded.Bolt
                        } else {
                            Icons.Rounded.AutoAwesome
                        },
                        contentDescription = cleanTitle,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = welcomeMessage
                    .takeIf { it.isNotBlank() && !it.contains("Wali", ignoreCase = true) }
                    ?: "Workouts, nutrition targets & instant club guidance.",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 320.dp)
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val quotaText = if (usage.isUnlimitedDevMode) {
                        "$cleanTitle • Unlimited Pro"
                    } else {
                        "${usage.remainingToday}/${usage.dailyLimit} replies left today"
                    }
                    Text(
                        text = quotaText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (usage.isUnlimitedDevMode) tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    InfoHintButton(
                        title = cleanTitle,
                        details = buildString {
                            append("Active Model: $activeModelSlug\n")
                            if (usage.isUnlimitedDevMode) {
                                append("Unlimited Pro quota active.")
                            } else {
                                append("${usage.remainingToday} of ${usage.dailyLimit} daily messages remaining.")
                            }
                        },
                        testTag = "ai_quota_info_button"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Inside Highlights: centered on canvas, each with a left icon anchor + centered highlight label
        if (starterPrompts.isNotEmpty()) {
            val badgeSpecs = listOf(
                Icons.Rounded.Verified to primary,
                Icons.Rounded.FitnessCenter to semantic.infoCyan,
                Icons.Rounded.QrCodeScanner to tertiary,
                Icons.Rounded.Restaurant to semantic.warningAmber
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                starterPrompts.take(4).forEachIndexed { idx, prompt ->
                    val (icon, tint) = badgeSpecs.getOrElse(idx) {
                        Icons.Rounded.AutoAwesome to primary
                    }
                    CenteredPromptHighlightPill(
                        prompt = prompt,
                        icon = icon,
                        accentColor = tint,
                        onClick = { onSelectStarter(prompt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredPromptHighlightPill(
    prompt: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left icon anchor
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Centered inside highlight text
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )

            // Balancing spacer so highlight text stays visually centered
            Spacer(modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun CleanUserPromptBubble(
    text: String,
    skyCobalt: Color,
    softIndigo: Color
) {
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
            shadowElevation = 2.dp,
            color = skyCobalt,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Box(
                modifier = Modifier.background(
                    Brush.linearGradient(listOf(skyCobalt, softIndigo))
                )
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 21.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BorderlessAssistantReplyStream(
    message: AiChatMessage,
    canSwitchModel: Boolean,
    isSwitchLockedToPro: Boolean,
    skyCobalt: Color,
    softIndigo: Color,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onSwitchAndRetry: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val provider = message.provider ?: AiProvider.GROQ
    val cleanSenderTitle = provider.cleanUiTitle()
    var justCopied by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2000)
            justCopied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                skyCobalt.copy(alpha = 0.16f),
                                softIndigo.copy(alpha = 0.16f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (provider == AiProvider.OPENROUTER) {
                        Icons.Rounded.Hub
                    } else {
                        Icons.Rounded.Bolt
                    },
                    contentDescription = null,
                    tint = skyCobalt,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = cleanSenderTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        AnimatedContent(
            targetState = message.isStreaming && message.text.isBlank(),
            transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
            },
            label = "ai_reply_content_stage"
        ) { waitingForFirstToken ->
            if (waitingForFirstToken) {
                AiMinimalThinkingLine(
                    providerName = cleanSenderTitle,
                    skyCobalt = skyCobalt,
                    softIndigo = softIndigo
                )
            } else {
                AiRichMarkdownText(
                    markdown = message.text,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        AnimatedVisibility(
            visible = !message.isStreaming && message.text.isNotBlank(),
            enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }
        ) {
            FlowRow(
                modifier = Modifier.padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SubtleInlineActionItem(
                    icon = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    label = if (justCopied) "Copied" else "Copy",
                    tint = if (justCopied) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        justCopied = true
                        onCopy()
                    }
                )

                SubtleInlineActionItem(
                    icon = Icons.Rounded.Refresh,
                    label = "Retry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onRetry
                )

                if (canSwitchModel) {
                    val altName = provider.opposite().cleanUiTitle()
                    SubtleInlineActionItem(
                        icon = if (isSwitchLockedToPro) Icons.Rounded.Lock else Icons.Rounded.SwapHoriz,
                        label = if (isSwitchLockedToPro) "Try $altName • Pro" else "Try $altName",
                        tint = skyCobalt,
                        onClick = onSwitchAndRetry
                    )
                }
            }
        }
    }
}

@Composable
private fun SubtleInlineActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun AiMinimalThinkingLine(
    providerName: String,
    skyCobalt: Color,
    softIndigo: Color
) {
    val transition = rememberInfiniteTransition(label = "ai_minimal_thinking")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(14.dp)
        ) {
            for (i in 0 until 4) {
                val v = ((sin(wavePhase - i * 0.75f) + 1f) * 0.5f)
                val barHeight = (4f + v * 10f).dp
                val barColor = if (i % 2 == 0) skyCobalt else softIndigo
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(barHeight)
                        .clip(CircleShape)
                        .background(barColor.copy(alpha = 0.65f + v * 0.35f))
                )
            }
        }
        Text(
            text = "Thinking with $providerName...",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SleekPillMessageBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    selectedProvider: AiProvider,
    isGenerating: Boolean,
    canSwitchModels: Boolean,
    canPromptLockedSwitch: Boolean,
    skyCobalt: Color,
    softIndigo: Color,
    skyCyan: Color,
    onSelectProvider: (AiProvider) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val hasText = inputText.isNotBlank()
    val cleanTitle = selectedProvider.cleanUiTitle()
    val buttonScale by animateFloatAsState(
        targetValue = if (hasText || isGenerating) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "send_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (hasText || isGenerating) {
            skyCobalt.copy(alpha = 0.50f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
        },
        animationSpec = tween(200),
        label = "composer_border"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (hasText) 8.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 740.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top input row: subtle sparkle icon on left + clean text input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(skyCobalt.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = skyCobalt,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 32.dp, max = 120.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Ask $cleanTitle anything...",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(skyCobalt),
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_ai_prompt_input")
                    )
                }
            }

            // Bottom utility bar inside the pill: segmented model toggle on left + Send/Stop button on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("ai_model_dropdown_trigger")
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        listOf(AiProvider.GROQ, AiProvider.OPENROUTER).forEach { provider ->
                            val isSelected = selectedProvider == provider
                            val isLocked = !canSwitchModels && !isSelected
                            val enabled = !isGenerating && (canSwitchModels || isSelected || canPromptLockedSwitch)
                            val pillColor by animateColorAsState(
                                targetValue = if (isSelected) skyCobalt else Color.Transparent,
                                animationSpec = tween(180),
                                label = "toggle_pill_bg_${provider.name}"
                            )
                            val labelColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Surface(
                                onClick = { if (enabled) onSelectProvider(provider) },
                                enabled = enabled,
                                shape = CircleShape,
                                color = pillColor,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_provider_pill_${provider.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (provider == AiProvider.GROQ) {
                                            Icons.Rounded.Bolt
                                        } else {
                                            Icons.Rounded.Hub
                                        },
                                        contentDescription = null,
                                        tint = labelColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = provider.cleanUiTitle(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = labelColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (isLocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Pro feature",
                                            tint = skyCyan,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = {
                        if (isGenerating) onStop() else onSend()
                    },
                    enabled = isGenerating || hasText,
                    shape = CircleShape,
                    color = when {
                        isGenerating -> MaterialTheme.colorScheme.errorContainer
                        hasText -> skyCobalt
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = buttonScale
                            scaleY = buttonScale
                        }
                        .testTag("creator_ai_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (hasText && !isGenerating) {
                                    Modifier.background(Brush.linearGradient(listOf(skyCobalt, softIndigo)))
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isGenerating) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop generating",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Send AI message",
                                tint = if (hasText) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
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
            shape = RoundedCornerShape(24.dp),
            color = semantic.warningAmberContainer,
            border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.4f)),
            shadowElevation = 6.dp,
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
        Spacer(Modifier.height(20.dp))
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
        Spacer(Modifier.height(22.dp))
        if (showUpgradeToPro) {
            Button(
                onClick = onUpgradeToPro,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ai_paused_upgrade_pro_button"),
                shape = CircleShape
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
            shape = CircleShape,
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
    val failedName = error.failedProvider.cleanUiTitle()
    val altName = error.alternateProvider.cleanUiTitle()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = semantic.alertCoralContainer.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_failover_banner")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "$failedName unavailable",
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
                        shape = CircleShape,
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
                                "Switch to $altName • Pro"
                            } else {
                                "Switch to $altName"
                            }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRetrySame,
                    shape = CircleShape,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_retry_same_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Retry $failedName")
                }
            }
        }
    }
}
