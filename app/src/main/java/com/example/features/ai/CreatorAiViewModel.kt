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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreatorAiUiState(
    val selectedProvider: AiProvider = AiProvider.OPENROUTER,
    val messages: List<AiChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val isOffline: Boolean = false,
    val failoverError: AiFailoverError? = null,
    val quotaNotice: String? = null,
    val usage: AiUsageSnapshot = AiUsageSnapshot(),
    val quickInfo: CreatorQuickInfoSnapshot = CreatorQuickInfoSnapshot(),
    val starterPrompts: List<String> = emptyList(),
    val isProActive: Boolean = false
)

class CreatorAiViewModel(
    context: Context,
    private val uid: String,
    private val openRouterAiEngine: OpenRouterAiEngine = OpenRouterAiEngine(),
    private val groqAiEngine: GroqAiEngine = GroqAiEngine()
) : ViewModel() {

    private val appContext = context.applicationContext
    private val quotaPrefs = AiQuotaPrefs(appContext, uid)
    private var activeJob: Job? = null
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
                quotaPrefs.saveQuickInfoCache(quick)
                val usage = quotaPrefs.getUsageSnapshot(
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
                        isProActive = isProOrDev
                    )
                }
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
        val quick = quotaPrefs.loadQuickInfoCache(CreatorQuickInfoSnapshot.fromConfig(config))
        quotaPrefs.saveQuickInfoCache(quick)
        return CreatorAiUiState(
            selectedProvider = initialProvider,
            messages = emptyList(),
            isOffline = !NetworkConnectivityHelper.isConnectedToInternet(appContext),
            usage = quotaPrefs.getUsageSnapshot(
                dailyLimit = config.dailyAiMessageLimit,
                isUnlimitedDevMode = isProOrDev
            ),
            quickInfo = quick,
            starterPrompts = buildStarterPrompts(config),
            isProActive = isProOrDev
        )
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
                isGenerating = false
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
                quotaNotice = null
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
            baseProvider.opposite()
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

        when (
            val check = quotaPrefs.checkCanSend(
                dailyLimit = config.dailyAiMessageLimit,
                cooldownSeconds = config.aiRateLimitSeconds,
                isUnlimitedDevMode = isDevUnlimited
            )
        ) {
            is AiQuotaCheckResult.Blocked -> {
                _uiState.update { it.copy(quotaNotice = check.reason) }
                if (check.isDailyLimit) {
                    DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_DAILY_LIMIT)
                }
                return
            }
            AiQuotaCheckResult.Allowed -> Unit
        }

        val priorHistory = _uiState.value.messages
            .filter { !it.isStreaming && it.id.startsWith("welcome_greeting").not() }

        val userBubble = if (appendUserBubble) {
            AiChatMessage(isUser = true, text = prompt)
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
                        isOffline = true,
                        quotaNotice = "Offline — Connect to the internet to ask live AI."
                    )
                }
                return@launch
            }

            quotaPrefs.recordSend(isUnlimitedDevMode = isDevUnlimited)
            val refreshedUsage = quotaPrefs.getUsageSnapshot(
                dailyLimit = config.dailyAiMessageLimit,
                isUnlimitedDevMode = isDevUnlimited
            )
            _uiState.update { it.copy(isOffline = false, usage = refreshedUsage) }

            val systemPrompt = buildCreatorSystemPrompt(config)
            try {
                when (provider) {
                    AiProvider.OPENROUTER -> {
                        val result = openRouterAiEngine.streamReply(
                            userPrompt = prompt,
                            priorTurns = priorHistory,
                            systemPrompt = systemPrompt,
                            modelId = config.openRouterModel,
                            maxReplyTokens = config.aiMaxReplyTokens,
                            remoteApiKeyOverride = config.openRouterApiKeyOverride,
                            onPartialText = { partial, modelName ->
                                updateStreamingBubble(streamingId, partial, AiProvider.OPENROUTER, modelName, isDone = false)
                            }
                        )
                        updateStreamingBubble(
                            id = streamingId,
                            text = result.fullText,
                            provider = AiProvider.OPENROUTER,
                            modelLabel = result.modelUsed,
                            isDone = true
                        )
                    }

                    AiProvider.GROQ -> {
                        val result = groqAiEngine.streamReply(
                            userPrompt = prompt,
                            priorTurns = priorHistory,
                            systemPrompt = systemPrompt,
                            modelId = config.groqModel,
                            maxReplyTokens = config.aiMaxReplyTokens,
                            remoteApiKeyOverride = config.groqApiKeyOverride,
                            onPartialText = { partial, activeModel ->
                                updateStreamingBubble(
                                    id = streamingId,
                                    text = partial,
                                    provider = AiProvider.GROQ,
                                    modelLabel = activeModel,
                                    isDone = false
                                )
                            }
                        )
                        updateStreamingBubble(
                            id = streamingId,
                            text = result.fullText,
                            provider = AiProvider.GROQ,
                            modelLabel = result.modelUsed,
                            isDone = true
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = when (provider) {
                    AiProvider.OPENROUTER -> openRouterAiEngine.toFriendlyErrorMessage(e)
                    AiProvider.GROQ -> groqAiEngine.toFriendlyErrorMessage(e)
                }
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == streamingId },
                        isGenerating = false,
                        failoverError = AiFailoverError(
                            failedProvider = provider,
                            message = friendly,
                            originalPrompt = prompt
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
            state.copy(
                messages = updated,
                isGenerating = if (isDone) false else state.isGenerating
            )
        }
    }
}
