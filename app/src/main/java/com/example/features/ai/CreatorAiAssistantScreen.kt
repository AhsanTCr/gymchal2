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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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

    val assistantName = remoteConfig.sanitizedAiName()
    val openRouterSlug = remoteConfig.openRouterModel.substringAfterLast('/')
    val groqSlug = remoteConfig.groqModel.substringAfterLast('/')
    val activeModelSubtitle = if (state.selectedProvider == AiProvider.GROQ) groqSlug else openRouterSlug

    val skyCobalt = MaterialTheme.colorScheme.primary
    val softIndigo = MaterialTheme.colorScheme.tertiary
    val skyCyan = semantic.infoCyan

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
        // Ultra-subtle ambient atmospheric glow behind top center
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
            // Single-row clean top bar with compact interactive model dropdown pill
            SingleRowEditorialAiHeader(
                assistantName = assistantName,
                selectedProvider = state.selectedProvider,
                openRouterSlug = openRouterSlug,
                groqSlug = groqSlug,
                isGenerating = state.isGenerating,
                hasConversation = state.messages.isNotEmpty() || state.failoverError != null,
                canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive,
                canPromptLockedSwitch = remoteConfig.proConfig.isTriggerEnabled(
                    ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK
                ),
                skyCobalt = skyCobalt,
                skyCyan = skyCyan,
                onBack = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNavigateBack()
                },
                onNewChat = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.clearConversation()
                },
                onSelectProvider = { provider ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectProvider(provider)
                }
            )

            // Offline status banner (tap Recheck re-evaluates connectivity immediately)
            AnimatedVisibility(visible = state.isOffline) {
                OfflineStatusBanner(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    onRetryCheck = { viewModel.recheckConnectivity() },
                    testTag = "ai_offline_quick_info_card"
                )
            }

            // Quota / Rate-limit notice pill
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

            // Main scrollable viewport + sleek pill message bar hovering at bottom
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
                            assistantName = assistantName,
                            selectedProvider = state.selectedProvider,
                            activeModelSlug = activeModelSubtitle,
                            welcomeMessage = remoteConfig.aiWelcomeMessage,
                            usage = state.usage,
                            quickInfo = state.quickInfo,
                            starterPrompts = state.starterPrompts,
                            onSelectStarter = { prompt ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendPrompt(prompt)
                            }
                        )
                    } else {
                        val canSwitchModels = remoteConfig.allowMemberAiSwitch || state.isProActive
                        val canShowSwitchAction = canSwitchModels ||
                            remoteConfig.proConfig.isTriggerEnabled(ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK)

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 740.dp),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = 10.dp,
                                bottom = 106.dp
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

                // Sleek Pill Input Bar hovering over a soft bottom fade scrim
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to canvasBottomColor.copy(alpha = 0.88f),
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
                        assistantName = assistantName,
                        isGenerating = state.isGenerating,
                        skyCobalt = skyCobalt,
                        softIndigo = softIndigo,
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
    assistantName: String,
    selectedProvider: AiProvider,
    openRouterSlug: String,
    groqSlug: String,
    isGenerating: Boolean,
    hasConversation: Boolean,
    canSwitchModels: Boolean,
    canPromptLockedSwitch: Boolean,
    skyCobalt: Color,
    skyCyan: Color,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onSelectProvider: (AiProvider) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var dropdownExpanded by remember { mutableStateOf(false) }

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

            // Compact centered Model Dropdown Pill in single-row header
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val activeLabel = if (selectedProvider == AiProvider.OPENROUTER) "OpenRouter" else "Astra 6.3"
                Surface(
                    onClick = { if (!isGenerating) dropdownExpanded = true },
                    enabled = !isGenerating,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_model_dropdown_trigger")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isGenerating) semantic.infoCyan else semantic.activeGreen
                                )
                        )
                        Text(
                            text = assistantName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = skyCobalt,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (!canSwitchModels) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Pro required to switch models",
                                tint = skyCyan,
                                modifier = Modifier.size(12.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Choose AI model",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    listOf(AiProvider.OPENROUTER, AiProvider.GROQ).forEach { provider ->
                        val isSelected = selectedProvider == provider
                        val isLocked = !canSwitchModels && !isSelected
                        val enabled = canSwitchModels || isSelected || canPromptLockedSwitch
                        val title = if (provider == AiProvider.OPENROUTER) "OpenRouter" else "Astra 6.3"
                        val slug = if (provider == AiProvider.OPENROUTER) openRouterSlug else groqSlug

                        DropdownMenuItem(
                            enabled = enabled,
                            onClick = {
                                dropdownExpanded = false
                                onSelectProvider(provider)
                            },
                            modifier = Modifier.testTag("ai_provider_pill_${provider.name.lowercase()}"),
                            leadingIcon = {
                                Icon(
                                    imageVector = if (provider == AiProvider.OPENROUTER) {
                                        Icons.Rounded.Hub
                                    } else {
                                        Icons.Rounded.Bolt
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) skyCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Column {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) skyCobalt else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = slug,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            trailingIcon = {
                                when {
                                    isSelected -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Active",
                                        tint = skyCobalt,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    isLocked -> Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Pro feature",
                                        tint = skyCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        )
                    }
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
    }
}

@Composable
private fun AiCompactHeroEmptyWorkspace(
    assistantName: String,
    selectedProvider: AiProvider,
    activeModelSlug: String,
    welcomeMessage: String,
    usage: AiUsageSnapshot,
    quickInfo: CreatorQuickInfoSnapshot,
    starterPrompts: List<String>,
    onSelectStarter: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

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
            .padding(bottom = 86.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // Smaller, airy centered hero
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = assistantName,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = "${quickInfo.clubName} Coach",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = welcomeMessage.ifBlank {
                    "Training splits, protein targets, and gym info."
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 20.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 320.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val quotaText = if (usage.isUnlimitedDevMode) {
                    "${selectedProvider.displayName} • Unlimited Pro"
                } else {
                    "${usage.remainingToday}/${usage.dailyLimit} replies left today"
                }
                Text(
                    text = quotaText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (usage.isUnlimitedDevMode) tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                InfoHintButton(
                    title = selectedProvider.displayName,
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

        Spacer(modifier = Modifier.weight(1f))

        // Quick horizontal scrollable prompt chips docked cleanly above the floating bar
        if (starterPrompts.isNotEmpty()) {
            val badgeSpecs = listOf(
                Icons.Rounded.Verified to primary,
                Icons.Rounded.FitnessCenter to semantic.infoCyan,
                Icons.Rounded.QrCodeScanner to tertiary,
                Icons.Rounded.Restaurant to semantic.warningAmber
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(starterPrompts) { idx, prompt ->
                    val (icon, tint) = badgeSpecs.getOrElse(idx) {
                        Icons.Rounded.AutoAwesome to primary
                    }
                    QuickHorizontalPromptChip(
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
private fun QuickHorizontalPromptChip(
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
            .heightIn(min = 48.dp)
            .widthIn(min = 148.dp, max = 230.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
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
    val provider = message.provider ?: AiProvider.OPENROUTER
    var justCopied by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2000)
            justCopied = false
        }
    }

    // Open borderless layout directly on the canvas — no boxed card wrapper
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(skyCobalt.copy(alpha = 0.12f)),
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
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = provider.displayName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            message.modelLabel?.takeIf { it.isNotBlank() }?.let { slug ->
                Text(
                    text = "• ${slug.substringAfterLast('/')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
                    providerName = provider.displayName,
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

        // Subtle inline icon action row flush beneath the borderless response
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
                    val altName = if (provider == AiProvider.OPENROUTER) "Astra 6.3" else "OpenRouter"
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
    assistantName: String,
    isGenerating: Boolean,
    skyCobalt: Color,
    softIndigo: Color,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val hasText = inputText.isNotBlank()
    val buttonScale by animateFloatAsState(
        targetValue = if (hasText || isGenerating) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "send_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (hasText || isGenerating) {
            skyCobalt.copy(alpha = 0.48f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.70f)
        },
        animationSpec = tween(200),
        label = "composer_border"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (hasText) 6.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 740.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = 132.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Message $assistantName...",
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
                    .size(48.dp)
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
                            modifier = Modifier.size(20.dp)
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
                            modifier = Modifier.size(20.dp)
                        )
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
                text = "${error.failedProvider.displayName} unavailable",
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
                                "Switch to ${error.alternateProvider.displayName} • Pro"
                            } else {
                                "Switch to ${error.alternateProvider.displayName}"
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
                    Text("Retry ${error.failedProvider.displayName}")
                }
            }
        }
    }
}
