package com.example.features.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.remote.DeveloperControlStore
import com.example.remote.ProRestrictionTrigger
import com.example.remote.RemoteControlConfig
import com.example.utils.NetworkConnectivityHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreatorAiUiState(
    val selectedProvider: AiProvider = AiProvider.GPT_6_3,
    val requestState: AiUiState = AiUiState.Idle,
    val messages: List<AiChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val cooldownRemainingSeconds: Int = 0,
    val isOffline: Boolean = false,
    val failoverError: AiFailoverError? = null,
    val quotaNotice: String? = null,
    val usage: AiUsageSnapshot = AiUsageSnapshot(),
    val quickInfo: CreatorQuickInfoSnapshot = CreatorQuickInfoSnapshot(),
    val starterPrompts: List<String> = emptyList(),
    val isProActive: Boolean = false,
    val byokConfig: ByokKeyConfig? = null,
    val preferredByokProvider: ByokProvider = ByokProvider.GROQ,
    val isByokSheetVisible: Boolean = false,
    val byokFeedbackMessage: String? = null
)

class CreatorAiViewModel(
    context: Context,
    private val uid: String,
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private val appContext = context.applicationContext
    private val keyManager = SecureKeyManager(appContext, uid)
    private var activeJob: Job? = null
    private var cooldownTickerJob: Job? = null
    private var hasManualProviderSelection: Boolean = false

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<CreatorAiUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            DeveloperControlStore.state.collect { studioState ->
                val config = studioState.effectiveConfig
                val isProOrDev = studioState.isProActiveForUser(uid)
                val canSwitch = config.allowMemberAiSwitch || isProOrDev
                val quick = CreatorQuickInfoSnapshot.fromConfig(config)
                keyManager.saveQuickInfoCache(quick)
                val usage = keyManager.getUsageSnapshot(
                    dailyLimit = config.dailyAiMessageLimit,
                    isUnlimitedDevMode = isProOrDev
                )
                if (!canSwitch) {
                    hasManualProviderSelection = false
                }
                _uiState.update { current ->
                    val nextProvider = if (canSwitch && hasManualProviderSelection) {
                        current.selectedProvider
                    } else {
                        AiProvider.fromConfigKey(config.resolvedDefaultAiProvider())
                    }
                    current.copy(
                        selectedProvider = nextProvider,
                        usage = usage,
                        quickInfo = quick,
                        starterPrompts = buildStarterPrompts(config),
                        isProActive = isProOrDev,
                        byokConfig = keyManager.getByokConfig(),
                        preferredByokProvider = keyManager.getPreferredByokProvider()
                    )
                }
                syncCooldownTicker(config.aiRateLimitSeconds, isProOrDev)
            }
        }
        viewModelScope.launch {
            NetworkConnectivityHelper.observeIsOnline(appContext).collect { online ->
                _uiState.update { current ->
                    val clearedNotice = if (online && current.quotaNotice?.startsWith("Offline") == true) {
                        null
                    } else {
                        current.quotaNotice
                    }
                    current.copy(
                        isOffline = !online,
                        quotaNotice = clearedNotice
                    )
                }
            }
        }
    }

    private fun buildInitialState(): CreatorAiUiState {
        val studioState = DeveloperControlStore.state.value
        val config = studioState.effectiveConfig
        val isProOrDev = studioState.isProActiveForUser(uid)
        val initialProvider = AiProvider.fromConfigKey(config.resolvedDefaultAiProvider())
        val quick = keyManager.loadQuickInfoCache(CreatorQuickInfoSnapshot.fromConfig(config))
        keyManager.saveQuickInfoCache(quick)
        val cooldown = keyManager.getCooldownRemainingSeconds(
            cooldownSeconds = config.aiRateLimitSeconds,
            isUnlimitedDevMode = isProOrDev
        )
        return CreatorAiUiState(
            selectedProvider = initialProvider,
            requestState = if (cooldown > 0) AiUiState.Cooldown(cooldown) else AiUiState.Idle,
            messages = emptyList(),
            cooldownRemainingSeconds = cooldown,
            isOffline = !NetworkConnectivityHelper.isConnectedToInternet(appContext),
            usage = keyManager.getUsageSnapshot(
                dailyLimit = config.dailyAiMessageLimit,
                isUnlimitedDevMode = isProOrDev
            ),
            quickInfo = quick,
            starterPrompts = buildStarterPrompts(config),
            isProActive = isProOrDev,
            byokConfig = keyManager.getByokConfig(),
            preferredByokProvider = keyManager.getPreferredByokProvider()
        )
    }

    private fun syncCooldownTicker(cooldownSeconds: Int, isUnlimitedDevMode: Boolean) {
        val remaining = keyManager.getCooldownRemainingSeconds(cooldownSeconds, isUnlimitedDevMode)
        if (remaining <= 0) {
            cooldownTickerJob?.cancel()
            cooldownTickerJob = null
            _uiState.update { state ->
                val nextReq = if (!state.isGenerating && state.requestState is AiUiState.Cooldown) {
                    AiUiState.Idle
                } else {
                    state.requestState
                }
                state.copy(cooldownRemainingSeconds = 0, requestState = nextReq)
            }
            return
        }
        if (cooldownTickerJob?.isActive == true) return
        cooldownTickerJob = viewModelScope.launch {
            while (true) {
                val cfg = DeveloperControlStore.state.value.effectiveConfig
                val devUnlimited = DeveloperControlStore.state.value.isProActiveForUser(uid)
                val sec = keyManager.getCooldownRemainingSeconds(cfg.aiRateLimitSeconds, devUnlimited)
                _uiState.update { state ->
                    val nextReq = when {
                        state.isGenerating -> AiUiState.Generating
                        state.requestState is AiUiState.LimitReached -> state.requestState
                        sec > 0 -> AiUiState.Cooldown(sec)
                        else -> AiUiState.Idle
                    }
                    state.copy(cooldownRemainingSeconds = sec, requestState = nextReq)
                }
                if (sec <= 0) break
                delay(500L)
            }
        }
    }

    fun recheckConnectivity() {
        NetworkConnectivityHelper.requestRecheck()
    }

    fun selectProvider(provider: AiProvider) {
        val studioState = DeveloperControlStore.state.value
        val config = studioState.effectiveConfig
        val canSwitch = config.allowMemberAiSwitch || studioState.isProActiveForUser(uid)
        if (!canSwitch) {
            if (provider != _uiState.value.selectedProvider) {
                DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK)
            }
            return
        }
        hasManualProviderSelection = true
        _uiState.update { it.copy(selectedProvider = provider, quotaNotice = null) }
    }

    fun openByokSheet() {
        _uiState.update {
            it.copy(
                isByokSheetVisible = true,
                byokFeedbackMessage = null,
                preferredByokProvider = keyManager.getPreferredByokProvider(),
                byokConfig = keyManager.getByokConfig()
            )
        }
    }

    fun dismissLimitOrByokSheet() {
        _uiState.update { state ->
            val nextReq = when {
                state.isGenerating -> AiUiState.Generating
                state.cooldownRemainingSeconds > 0 -> AiUiState.Cooldown(state.cooldownRemainingSeconds)
                else -> AiUiState.Idle
            }
            state.copy(
                isByokSheetVisible = false,
                byokFeedbackMessage = null,
                requestState = nextReq
            )
        }
    }

    fun saveByokKey(provider: ByokProvider, rawKey: String) {
        val saved = keyManager.saveByokKey(provider, rawKey)
        if (!saved) {
            _uiState.update {
                it.copy(byokFeedbackMessage = "Please paste a valid ${provider.displayName} API key.")
            }
            return
        }
        val studioState = DeveloperControlStore.state.value
        val config = studioState.effectiveConfig
        val isProOrDev = studioState.isProActiveForUser(uid)
        val refreshedUsage = keyManager.getUsageSnapshot(config.dailyAiMessageLimit, isProOrDev)
        _uiState.update { state ->
            state.copy(
                byokConfig = keyManager.getByokConfig(),
                preferredByokProvider = provider,
                usage = refreshedUsage,
                isByokSheetVisible = false,
                byokFeedbackMessage = null,
                quotaNotice = "${provider.displayName} personal key encrypted on device. Unlimited daily calls enabled.",
                requestState = if (state.cooldownRemainingSeconds > 0) {
                    AiUiState.Cooldown(state.cooldownRemainingSeconds)
                } else {
                    AiUiState.Idle
                }
            )
        }
    }

    fun clearByokKey() {
        keyManager.clearByokKey()
        val studioState = DeveloperControlStore.state.value
        val config = studioState.effectiveConfig
        val isProOrDev = studioState.isProActiveForUser(uid)
        val refreshedUsage = keyManager.getUsageSnapshot(config.dailyAiMessageLimit, isProOrDev)
        _uiState.update { state ->
            state.copy(
                byokConfig = null,
                usage = refreshedUsage,
                byokFeedbackMessage = "Personal key removed. Using daily free quota (${refreshedUsage.remainingToday}/${refreshedUsage.dailyLimit} left).",
                quotaNotice = null
            )
        }
    }

    fun requestProUpgradeFromAi() {
        _uiState.update { it.copy(isByokSheetVisible = false) }
        DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_DAILY_LIMIT)
    }

    fun stopGeneration() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { state ->
            val settledMessages = state.messages.mapNotNull { msg ->
                when {
                    !msg.isStreaming -> msg
                    msg.text.isBlank() -> null
                    else -> msg.copy(isStreaming = false)
                }
            }
            state.copy(
                messages = settledMessages,
                isGenerating = false,
                requestState = if (state.cooldownRemainingSeconds > 0) {
                    AiUiState.Cooldown(state.cooldownRemainingSeconds)
                } else {
                    AiUiState.Idle
                }
            )
        }
    }

    fun clearConversation() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            it.copy(
                messages = emptyList(),
                isGenerating = false,
                failoverError = null,
                quotaNotice = null,
                requestState = if (it.cooldownRemainingSeconds > 0) {
                    AiUiState.Cooldown(it.cooldownRemainingSeconds)
                } else {
                    AiUiState.Idle
                }
            )
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(quotaNotice = null, failoverError = null) }
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _uiState.value.isGenerating) return
        val provider = _uiState.value.selectedProvider
        dispatchPrompt(prompt = prompt, provider = provider, appendUserBubble = true)
    }

    fun retrySameProvider() {
        val err = _uiState.value.failoverError ?: return
        if (_uiState.value.isGenerating) return
        dispatchPrompt(prompt = err.originalPrompt, provider = err.failedProvider, appendUserBubble = false)
    }

    fun switchToAlternateAiAndRetry() {
        val err = _uiState.value.failoverError ?: return
        if (_uiState.value.isGenerating) return
        val studioState = DeveloperControlStore.state.value
        val canSwitch = studioState.effectiveConfig.allowMemberAiSwitch || studioState.isProActiveForUser(uid)
        if (!canSwitch) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK)
            return
        }
        val alternate = err.alternateProvider
        hasManualProviderSelection = true
        _uiState.update { it.copy(selectedProvider = alternate) }
        dispatchPrompt(prompt = err.originalPrompt, provider = alternate, appendUserBubble = false)
    }

    fun retryAssistantMessage(assistantMessageId: String, switchProvider: Boolean) {
        if (_uiState.value.isGenerating) return
        val studioState = DeveloperControlStore.state.value
        val canSwitch = studioState.effectiveConfig.allowMemberAiSwitch || studioState.isProActiveForUser(uid)
        if (switchProvider && !canSwitch) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_MODEL_SWITCH_LOCK)
            return
        }
        val msgs = _uiState.value.messages
        val targetIndex = msgs.indexOfFirst { it.id == assistantMessageId && !it.isUser }
        if (targetIndex < 0) return
        val userTurn = msgs.take(targetIndex).lastOrNull { it.isUser } ?: return
        val baseProvider = msgs[targetIndex].provider ?: _uiState.value.selectedProvider
        val nextProvider = if (switchProvider && canSwitch) {
            hasManualProviderSelection = true
            baseProvider.next()
        } else {
            baseProvider
        }
        _uiState.update { state ->
            state.copy(
                selectedProvider = nextProvider,
                messages = state.messages.filterNot { it.id == assistantMessageId }
            )
        }
        dispatchPrompt(prompt = userTurn.text, provider = nextProvider, appendUserBubble = false)
    }

    private fun dispatchPrompt(
        prompt: String,
        provider: AiProvider,
        appendUserBubble: Boolean
    ) {
        val studioState = DeveloperControlStore.state.value
        val config: RemoteControlConfig = studioState.effectiveConfig
        val isDevUnlimited = studioState.isProActiveForUser(uid)
        val byokConfig = keyManager.getByokConfig()

        when (
            val check = keyManager.checkCanSend(
                dailyLimit = config.dailyAiMessageLimit,
                cooldownSeconds = config.aiRateLimitSeconds,
                isUnlimitedDevMode = isDevUnlimited
            )
        ) {
            is AiQuotaCheckResult.Blocked -> {
                if (check.isDailyLimit) {
                    _uiState.update {
                        it.copy(
                            requestState = AiUiState.LimitReached(
                                reason = check.reason,
                                isAllProvidersFailed = false
                            ),
                            isByokSheetVisible = true,
                            quotaNotice = null
                        )
                    }
                } else {
                    syncCooldownTicker(config.aiRateLimitSeconds, isDevUnlimited)
                    _uiState.update { it.copy(quotaNotice = check.reason) }
                }
                return
            }
            AiQuotaCheckResult.Allowed -> Unit
        }

        val cappedDisplayPrompt = AiRepository.truncatePrompt(prompt, config.aiMaxPromptChars)
        val priorHistory = _uiState.value.messages
            .filter { !it.isStreaming && it.id.startsWith("welcome_greeting").not() }

        val userBubble = if (appendUserBubble) {
            AiChatMessage(isUser = true, text = cappedDisplayPrompt)
        } else null
        val streamingId = "stream_${System.currentTimeMillis()}"
        val placeholderAssistant = AiChatMessage(
            id = streamingId,
            isUser = false,
            text = "",
            provider = provider,
            isStreaming = true
        )

        _uiState.update { state ->
            val nextList = buildList {
                addAll(state.messages)
                if (userBubble != null) add(userBubble)
                add(placeholderAssistant)
            }
            state.copy(
                messages = nextList,
                isGenerating = true,
                requestState = AiUiState.Generating,
                failoverError = null,
                quotaNotice = null
            )
        }

        activeJob = viewModelScope.launch {
            val isOnline = NetworkConnectivityHelper.verifyOnlineNow(appContext)
            if (!isOnline) {
                NetworkConnectivityHelper.requestRecheck()
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot {
                            it.id == streamingId || (userBubble != null && it.id == userBubble.id)
                        },
                        isGenerating = false,
                        requestState = AiUiState.Idle,
                        isOffline = true,
                        quotaNotice = "Offline — Connect to the internet to ask live AI."
                    )
                }
                return@launch
            }

            // Record cooldown timestamp immediately; deduct daily free quota only if NO BYOK & NOT Dev/Pro
            val shouldDeductFreeQuota = (byokConfig == null) && !isDevUnlimited
            keyManager.recordSend(countTowardDailyFreeQuota = shouldDeductFreeQuota)
            val refreshedUsage = keyManager.getUsageSnapshot(
                dailyLimit = config.dailyAiMessageLimit,
                isUnlimitedDevMode = isDevUnlimited
            )
            _uiState.update { it.copy(isOffline = false, usage = refreshedUsage) }
            syncCooldownTicker(config.aiRateLimitSeconds, isDevUnlimited)

            val systemPrompt = buildCreatorSystemPrompt(config)
            try {
                when (
                    val result = aiRepository.generateReply(
                        rawPrompt = cappedDisplayPrompt,
                        priorTurns = priorHistory,
                        systemPrompt = systemPrompt,
                        remoteConfig = config,
                        selectedProvider = provider,
                        byokConfig = byokConfig,
                        onPartialText = { partial, modelLabel, group ->
                            updateStreamingBubble(
                                id = streamingId,
                                text = partial,
                                provider = group,
                                modelLabel = modelLabel,
                                isDone = false
                            )
                        }
                    )
                ) {
                    is AiRepositoryResult.Success -> {
                        updateStreamingBubble(
                            id = streamingId,
                            text = result.fullText,
                            provider = result.switcherGroup,
                            modelLabel = result.modelUsed,
                            isDone = true
                        )
                    }

                    is AiRepositoryResult.AllProvidersExhausted -> {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.filterNot { it.id == streamingId },
                                isGenerating = false,
                                requestState = AiUiState.LimitReached(
                                    reason = "All 7 AI servers are currently busy or limited. Add your own free API key to continue instantly.",
                                    isAllProvidersFailed = true
                                ),
                                isByokSheetVisible = true
                            )
                        }
                    }

                    is AiRepositoryResult.ByokProviderFailure -> {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.filterNot { it.id == streamingId },
                                isGenerating = false,
                                requestState = if (state.cooldownRemainingSeconds > 0) {
                                    AiUiState.Cooldown(state.cooldownRemainingSeconds)
                                } else {
                                    AiUiState.Idle
                                },
                                failoverError = AiFailoverError(
                                    failedProvider = provider,
                                    message = result.message,
                                    originalPrompt = cappedDisplayPrompt
                                ),
                                isByokSheetVisible = result.isAuthError,
                                byokFeedbackMessage = if (result.isAuthError) result.message else null
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == streamingId },
                        isGenerating = false,
                        requestState = if (state.cooldownRemainingSeconds > 0) {
                            AiUiState.Cooldown(state.cooldownRemainingSeconds)
                        } else {
                            AiUiState.Idle
                        },
                        failoverError = AiFailoverError(
                            failedProvider = provider,
                            message = e.localizedMessage ?: "Unable to reach AI right now.",
                            originalPrompt = cappedDisplayPrompt
                        )
                    )
                }
            }
        }
    }

    private fun updateStreamingBubble(
        id: String,
        text: String,
        provider: AiProvider,
        modelLabel: String,
        isDone: Boolean
    ) {
        _uiState.update { state ->
            val updated = state.messages.map { msg ->
                if (msg.id == id) {
                    msg.copy(
                        text = text,
                        provider = provider,
                        modelLabel = modelLabel,
                        isStreaming = !isDone
                    )
                } else {
                    msg
                }
            }
            val nextReq = when {
                !isDone -> AiUiState.Generating
                state.cooldownRemainingSeconds > 0 -> AiUiState.Cooldown(state.cooldownRemainingSeconds)
                else -> AiUiState.Idle
            }
            state.copy(
                messages = updated,
                isGenerating = if (isDone) false else state.isGenerating,
                requestState = nextReq
            )
        }
    }
}
