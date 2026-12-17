package com.example.features.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.core.content.ContextCompat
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

private fun AiProvider.cleanUiTitle(): String = displayName

private fun AiProvider.uiIcon(): ImageVector = when (this) {
    AiProvider.GPT_6_3 -> Icons.Rounded.Bolt
    AiProvider.SONNET_5_5 -> Icons.Rounded.Hub
    AiProvider.GEMINI_4 -> Icons.Rounded.AutoAwesome
}

private fun AiProvider.uiSubtitle(): String = when (this) {
    AiProvider.GPT_6_3 -> "Fast reasoning • Groq chain"
    AiProvider.SONNET_5_5 -> "Deep analysis • OpenRouter & Qwen"
    AiProvider.GEMINI_4 -> "Google AI Studio • Gemini Flash"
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

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openLiveVoiceMode(startListeningNow = true)
        } else {
            viewModel.reportVoicePermissionDenied()
        }
    }

    val launchLiveVoice: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.openLiveVoiceMode(startListeningNow = true)
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val activeTitle = state.selectedProvider.cleanUiTitle()
    val openRouterSlug = remoteConfig.openRouterModel.substringAfterLast('/')
    val groqSlug = remoteConfig.groqModel.substringAfterLast('/')
    val geminiSlug = remoteConfig.geminiModel.substringAfterLast('/')
    val activeModelSubtitle = when (state.selectedProvider) {
        AiProvider.GPT_6_3 -> groqSlug
        AiProvider.SONNET_5_5 -> openRouterSlug
        AiProvider.GEMINI_4 -> geminiSlug
    }

    val skyCobalt = MaterialTheme.colorScheme.primary
    val softIndigo = MaterialTheme.colorScheme.tertiary
    val skyCyan = semantic.infoCyan

    val targetAccentPrimary = when (state.selectedProvider) {
        AiProvider.GPT_6_3 -> skyCobalt
        AiProvider.SONNET_5_5 -> softIndigo
        AiProvider.GEMINI_4 -> skyCyan
    }
    val targetAccentSecondary = when (state.selectedProvider) {
        AiProvider.GPT_6_3 -> skyCyan
        AiProvider.SONNET_5_5 -> semantic.warningAmber
        AiProvider.GEMINI_4 -> skyCobalt
    }
    val modeAccentPrimary by animateColorAsState(
        targetValue = targetAccentPrimary,
        animationSpec = tween(320),
        label = "ai_mode_accent_primary"
    )
    val modeAccentSecondary by animateColorAsState(
        targetValue = targetAccentSecondary,
        animationSpec = tween(320),
        label = "ai_mode_accent_secondary"
    )

    val canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive
    val canPromptLockedSwitch = remoteConfig.proConfig.isTriggerEnabled(
        ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK
    )
    val showProUpgradeFromLimit = remoteConfig.proConfig.enabled &&
        remoteConfig.proConfig.isTriggerEnabled(ProRestrictionTrigger.AI_DAILY_LIMIT)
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
        // Mode-reactive ambient top atmospheric glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowAlpha = if (semantic.isDark) 0.13f else 0.08f
            val r = (size.minDimension * 0.72f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        modeAccentPrimary.copy(alpha = glowAlpha),
                        modeAccentSecondary.copy(alpha = glowAlpha * 0.50f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                    radius = r
                ),
                center = Offset(size.width * 0.5f, size.height * 0.12f),
                radius = r
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Elevated editorial top bar with shadow, mode tint, compact Live voice icon & credits pill
            SingleRowEditorialAiHeader(
                selectedProvider = state.selectedProvider,
                activeTitle = activeTitle,
                accentPrimary = modeAccentPrimary,
                accentSecondary = modeAccentSecondary,
                isGenerating = state.isGenerating,
                isLiveVoiceActive = state.isLiveVoiceOpen,
                hasConversation = state.messages.isNotEmpty() || state.failoverError != null,
                usage = state.usage,
                byokConfig = state.byokConfig,
                isProActive = state.isProActive,
                showProUpgradeChip = showProUpgradeFromLimit && !state.isProActive && state.byokConfig == null,
                onOpenLiveVoice = launchLiveVoice,
                onOpenByokSheet = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.openByokSheet()
                },
                onUpgradeToPro = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.requestProUpgradeFromAi()
                },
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
                            accentPrimary = modeAccentPrimary,
                            accentSecondary = modeAccentSecondary,
                            welcomeMessage = remoteConfig.aiWelcomeMessage,
                            usage = state.usage,
                            byokConfig = state.byokConfig,
                            isProActive = state.isProActive,
                            showProUpgradeChip = showProUpgradeFromLimit && !state.isProActive && state.byokConfig == null,
                            starterPrompts = state.starterPrompts,
                            onOpenByokSheet = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.openByokSheet()
                            },
                            onUpgradeToPro = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.requestProUpgradeFromAi()
                            },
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
                                    val isSpeakingThis = state.speakingMessageId == msg.id &&
                                        state.voiceStatus == VoiceCoachStatus.SPEAKING
                                    BorderlessAssistantReplyStream(
                                        message = msg,
                                        isSpeakingThisMessage = isSpeakingThis,
                                        canSwitchModel = canShowSwitchAction && !state.isGenerating,
                                        isSwitchLockedToPro = !canSwitchModels,
                                        skyCobalt = skyCobalt,
                                        softIndigo = softIndigo,
                                        onToggleSpeak = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleSpeakMessage(msg.id, msg.text)
                                        },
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
                        onInputChange = { next ->
                            val cap = remoteConfig.aiMaxPromptChars.coerceIn(250, 8000)
                            inputText = if (next.length > cap) next.take(cap) else next
                        },
                        maxPromptChars = remoteConfig.aiMaxPromptChars,
                        selectedProvider = state.selectedProvider,
                        isGenerating = state.isGenerating,
                        cooldownRemainingSeconds = state.cooldownRemainingSeconds,
                        hasByokKey = state.byokConfig != null,
                        canSwitchModels = canSwitchModels,
                        canPromptLockedSwitch = canPromptLockedSwitch,
                        skyCobalt = modeAccentPrimary,
                        softIndigo = modeAccentSecondary,
                        skyCyan = skyCyan,
                        onSelectProvider = { provider ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectProvider(provider)
                        },
                        onOpenByokSheet = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.openByokSheet()
                        },
                        onSend = {
                            val toSend = inputText
                            if (toSend.isNotBlank() && !state.isGenerating && state.cooldownRemainingSeconds <= 0) {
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

        if (state.isByokSheetVisible || state.requestState is AiUiState.LimitReached) {
            AiLimitAndByokModalSheet(
                requestState = state.requestState,
                usage = state.usage,
                byokConfig = state.byokConfig,
                preferredProvider = state.preferredByokProvider,
                feedbackMessage = state.byokFeedbackMessage,
                isProActive = state.isProActive,
                showProUpgradeCta = showProUpgradeFromLimit || remoteConfig.proConfig.enabled,
                onSaveKey = { provider, key -> viewModel.saveByokKey(provider, key) },
                onClearKey = { viewModel.clearByokKey() },
                onUpgradeToPro = { viewModel.requestProUpgradeFromAi() },
                onDismiss = { viewModel.dismissLimitOrByokSheet() }
            )
        }

        val latestUserTurn = state.messages.lastOrNull { it.isUser }?.text
        val latestAssistantTurn = state.messages.lastOrNull { !it.isUser }?.text?.let { raw ->
            sanitizeMarkdownForSpeech(raw).ifBlank { null }
        }
        LiveVoiceCoachOverlay(
            visible = state.isLiveVoiceOpen,
            providerTitle = activeTitle,
            voiceStatus = state.voiceStatus,
            partialTranscript = state.voicePartialTranscript,
            rmsLevel = state.voiceRmsLevel,
            voiceError = state.voiceError,
            isAutoListenEnabled = state.isAutoListenInLiveMode,
            isGenerating = state.isGenerating,
            latestUserPrompt = latestUserTurn,
            latestAssistantReply = latestAssistantTurn,
            onOrbTap = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.toggleLiveOrbAction()
            },
            onStopSpeaking = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.stopVoicePlayback()
            },
            onToggleAutoListen = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.toggleLiveAutoListen()
            },
            onClose = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.closeLiveVoiceMode()
            }
        )
    }
}

@Composable
private fun SingleRowEditorialAiHeader(
    selectedProvider: AiProvider,
    activeTitle: String,
    accentPrimary: Color,
    accentSecondary: Color,
    isGenerating: Boolean,
    isLiveVoiceActive: Boolean,
    hasConversation: Boolean,
    usage: AiUsageSnapshot,
    byokConfig: ByokKeyConfig?,
    isProActive: Boolean,
    showProUpgradeChip: Boolean,
    onOpenLiveVoice: () -> Unit,
    onOpenByokSheet: () -> Unit,
    onUpgradeToPro: () -> Unit,
    onBack: () -> Unit,
    onNewChat: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    accentPrimary.copy(alpha = 0.36f),
                    accentSecondary.copy(alpha = 0.24f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
            )
        ),
        tonalElevation = 4.dp,
        shadowElevation = 10.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accentPrimary.copy(alpha = if (semantic.isDark) 0.14f else 0.08f),
                            Color.Transparent,
                            accentSecondary.copy(alpha = if (semantic.isDark) 0.10f else 0.05f)
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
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

                // Active model emblem + title
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(accentPrimary, accentSecondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = selectedProvider.uiIcon(),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isGenerating) accentSecondary else semantic.activeGreen)
                            )
                            Text(
                                text = if (isGenerating) "Thinking..." else "Ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Credits / BYOK pill + Upgrade + Compact Live Voice icon + New chat
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (hasConversation) {
                        Surface(
                            onClick = onOpenByokSheet,
                            shape = CircleShape,
                            color = when {
                                byokConfig != null -> semantic.activeGreenContainer.copy(alpha = 0.72f)
                                isProActive -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                                usage.remainingToday <= 2 -> semantic.warningAmberContainer.copy(alpha = 0.8f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    byokConfig != null -> semantic.activeGreen.copy(alpha = 0.45f)
                                    usage.remainingToday <= 2 && !isProActive -> semantic.warningAmber.copy(alpha = 0.5f)
                                    else -> accentPrimary.copy(alpha = 0.35f)
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_top_credits_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (byokConfig != null) Icons.Rounded.Key else Icons.Rounded.AutoAwesome,
                                    contentDescription = "AI Credits and BYOK",
                                    tint = when {
                                        byokConfig != null -> semantic.activeGreen
                                        isProActive -> MaterialTheme.colorScheme.tertiary
                                        else -> accentPrimary
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = when {
                                        byokConfig != null -> "BYOK"
                                        isProActive -> "Pro"
                                        else -> "${usage.remainingToday}/${usage.dailyLimit}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        if (showProUpgradeChip) {
                            Surface(
                                onClick = onUpgradeToPro,
                                shape = CircleShape,
                                color = accentPrimary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_top_upgrade_chip")
                            ) {
                                Text(
                                    text = "Pro",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Compact Live voice small icon in top bar
                    IconButton(
                        onClick = onOpenLiveVoice,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_top_live_voice_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLiveVoiceActive) {
                                        Brush.linearGradient(listOf(accentPrimary, accentSecondary))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                accentPrimary.copy(alpha = 0.18f),
                                                accentSecondary.copy(alpha = 0.16f)
                                            )
                                        )
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Open Live voice mode",
                                tint = if (isLiveVoiceActive) MaterialTheme.colorScheme.onPrimary else accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiCompactHeroEmptyWorkspace(
    selectedProvider: AiProvider,
    activeModelSlug: String,
    accentPrimary: Color,
    accentSecondary: Color,
    welcomeMessage: String,
    usage: AiUsageSnapshot,
    byokConfig: ByokKeyConfig?,
    isProActive: Boolean,
    showProUpgradeChip: Boolean,
    starterPrompts: List<String>,
    onOpenByokSheet: () -> Unit,
    onUpgradeToPro: () -> Unit,
    onSelectStarter: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val cleanTitle = selectedProvider.cleanUiTitle()

    val transition = rememberInfiniteTransition(label = "ai_orb_pulse")
    val orbScale by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_orb_scale"
    )
    val haloAlpha by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_orb_halo"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Upgraded first showcase widget with shadow, gradient aura, and mode-reactive accents
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(
                    listOf(
                        accentPrimary.copy(alpha = 0.48f),
                        accentSecondary.copy(alpha = 0.34f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                )
            ),
            tonalElevation = 4.dp,
            shadowElevation = 12.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentPrimary.copy(alpha = if (semantic.isDark) 0.16f else 0.09f),
                                accentSecondary.copy(alpha = if (semantic.isDark) 0.08f else 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(76.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        accentPrimary.copy(alpha = haloAlpha),
                                        accentSecondary.copy(alpha = haloAlpha * 0.5f),
                                        Color.Transparent
                                    )
                                )
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(50.dp)
                                .graphicsLayer {
                                    scaleX = orbScale
                                    scaleY = orbScale
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.linearGradient(listOf(accentPrimary, accentSecondary))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = selectedProvider.uiIcon(),
                                    contentDescription = cleanTitle,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = cleanTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onOpenByokSheet,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.35f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_hero_quota_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                val quotaText = when {
                                    byokConfig != null -> "$cleanTitle • BYOK Active"
                                    isProActive -> "$cleanTitle • Unlimited Pro"
                                    else -> "${usage.remainingToday}/${usage.dailyLimit} free left"
                                }
                                Text(
                                    text = quotaText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = when {
                                        byokConfig != null -> semantic.activeGreen
                                        isProActive -> accentSecondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                InfoHintButton(
                                    title = cleanTitle,
                                    details = buildString {
                                        append("Active Model: $activeModelSlug\n")
                                        when {
                                            byokConfig != null -> append("Running directly via your encrypted ${byokConfig.provider.displayName} key.")
                                            isProActive -> append("Unlimited Pro quota active.")
                                            else -> append("${usage.remainingToday} of ${usage.dailyLimit} daily free requests remaining. Tap to add a free personal key.")
                                        }
                                    },
                                    testTag = "ai_quota_info_button"
                                )
                            }
                        }

                        if (showProUpgradeChip) {
                            Surface(
                                onClick = onUpgradeToPro,
                                shape = CircleShape,
                                color = accentPrimary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.50f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_quota_upgrade_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accentPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Upgrade",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accentPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Inside Highlights: centered on canvas, each with a left icon anchor + centered highlight label
        if (starterPrompts.isNotEmpty()) {
            val badgeSpecs = listOf(
                Icons.Rounded.Verified to accentPrimary,
                Icons.Rounded.FitnessCenter to accentSecondary,
                Icons.Rounded.QrCodeScanner to MaterialTheme.colorScheme.tertiary,
                Icons.Rounded.Restaurant to semantic.warningAmber
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 390.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                starterPrompts.take(4).forEachIndexed { idx, prompt ->
                    val (icon, tint) = badgeSpecs.getOrElse(idx) {
                        Icons.Rounded.AutoAwesome to accentPrimary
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
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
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
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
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
                    fontWeight = FontWeight.SemiBold,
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
            Spacer(modifier = Modifier.size(32.dp))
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
    isSpeakingThisMessage: Boolean,
    canSwitchModel: Boolean,
    isSwitchLockedToPro: Boolean,
    skyCobalt: Color,
    softIndigo: Color,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onSwitchAndRetry: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val provider = message.provider ?: AiProvider.GPT_6_3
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
                    imageVector = provider.uiIcon(),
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
                    icon = if (isSpeakingThisMessage) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = if (isSpeakingThisMessage) "Stop" else "Listen",
                    tint = if (isSpeakingThisMessage) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onToggleSpeak
                )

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
    maxPromptChars: Int,
    selectedProvider: AiProvider,
    isGenerating: Boolean,
    cooldownRemainingSeconds: Int,
    hasByokKey: Boolean,
    canSwitchModels: Boolean,
    canPromptLockedSwitch: Boolean,
    skyCobalt: Color,
    softIndigo: Color,
    skyCyan: Color,
    onSelectProvider: (AiProvider) -> Unit,
    onOpenByokSheet: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val hasText = inputText.isNotBlank()
    val inCooldown = cooldownRemainingSeconds > 0 && !isGenerating
    val canSend = hasText && !inCooldown
    val cleanTitle = selectedProvider.cleanUiTitle()
    var modelMenuExpanded by remember { mutableStateOf(false) }

    val buttonScale by animateFloatAsState(
        targetValue = if ((canSend) || isGenerating) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "send_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (hasText || isGenerating) {
            skyCobalt.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
        },
        animationSpec = tween(200),
        label = "composer_border"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (hasText) 10.dp else 5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 740.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top input row: subtle sparkle icon on left + clean text input + optional char indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(skyCobalt.copy(alpha = 0.16f), softIndigo.copy(alpha = 0.16f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = selectedProvider.uiIcon(),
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
                            text = if (inCooldown) {
                                "Cooldown ${cooldownRemainingSeconds}s • Type your next question..."
                            } else {
                                "Ask $cleanTitle anything..."
                            },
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

                val safeCap = maxPromptChars.coerceIn(250, 8000)
                if (inputText.length >= (safeCap * 0.75f).toInt()) {
                    Text(
                        text = "${inputText.length}/$safeCap",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inputText.length >= safeCap) semantic.warningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Bottom sleek utility row:
            // Left: tap-to-open Model Switcher pill (GPT 6.3 / Sonnet 5.5 / Gemini 4)
            // Right: BYOK Key icon button + Cooldown/Send/Stop action button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    val triggerEnabled = !isGenerating && (canSwitchModels || canPromptLockedSwitch)
                    Surface(
                        onClick = { if (triggerEnabled) modelMenuExpanded = true },
                        enabled = triggerEnabled,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(
                            1.dp,
                            if (modelMenuExpanded) skyCobalt.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        ),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_model_dropdown_trigger")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(skyCobalt, softIndigo))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = selectedProvider.uiIcon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = cleanTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = if (modelMenuExpanded) {
                                    Icons.Rounded.KeyboardArrowDown
                                } else {
                                    Icons.Rounded.KeyboardArrowUp
                                },
                                contentDescription = "Switch AI model",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.widthIn(min = 236.dp)
                    ) {
                        AiProvider.entries.forEach { provider ->
                            val isSelected = selectedProvider == provider
                            val isLocked = !canSwitchModels && !isSelected
                            DropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = provider.cleanUiTitle(),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                color = if (isSelected) skyCobalt else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isLocked) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Pro",
                                                    tint = skyCyan,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = provider.uiSubtitle(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) {
                                                    Brush.linearGradient(listOf(skyCobalt, softIndigo))
                                                } else {
                                                    SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = provider.uiIcon(),
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else skyCobalt,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = skyCobalt,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    modelMenuExpanded = false
                                    onSelectProvider(provider)
                                },
                                modifier = Modifier.testTag("ai_provider_pill_${provider.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Composer BYOK Key button (48.dp touch target)
                    IconButton(
                        onClick = onOpenByokSheet,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_composer_byok_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasByokKey) semantic.activeGreenContainer.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = "Personal API Key Settings",
                                tint = if (hasByokKey) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Cooldown countdown / Send / Stop button
                    Surface(
                        onClick = {
                            if (isGenerating) onStop() else onSend()
                        },
                        enabled = isGenerating || canSend,
                        shape = CircleShape,
                        color = when {
                            isGenerating -> MaterialTheme.colorScheme.errorContainer
                            inCooldown -> MaterialTheme.colorScheme.surfaceContainerHighest
                            canSend -> skyCobalt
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
                                    if (canSend && !isGenerating) {
                                        Modifier.background(Brush.linearGradient(listOf(skyCobalt, softIndigo)))
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isGenerating -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "Stop generating",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                inCooldown -> {
                                    Text(
                                        text = "${cooldownRemainingSeconds}s",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.warningAmber,
                                        modifier = Modifier.testTag("ai_cooldown_countdown_label")
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Send AI message",
                                        tint = if (canSend) {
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
