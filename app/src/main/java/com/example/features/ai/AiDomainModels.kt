package com.example.features.ai

import com.example.BuildConfig
import com.example.config.AppConfig
import com.example.remote.RemoteControlConfig
import java.util.UUID

enum class AiProvider(
    val displayName: String,
    val badgeLabel: String,
    val configKey: String
) {
    GPT_6_3("GPT 6.3", "Astra Fast", "GPT_6_3"),
    SONNET_5_5("Sonnet 5.5", "Balanced Pro", "SONNET_5_5"),
    GEMINI_4("Gemini 4", "Google Studio", "GEMINI_4");

    fun next(): AiProvider = when (this) {
        GPT_6_3 -> SONNET_5_5
        SONNET_5_5 -> GEMINI_4
        GEMINI_4 -> GPT_6_3
    }

    fun opposite(): AiProvider = next()

    companion object {
        fun fromConfigKey(raw: String): AiProvider = when (raw.trim().uppercase()) {
            "GEMINI", "GEMINI_4" -> GEMINI_4
            "OPENROUTER", "SONNET_5_5" -> SONNET_5_5
            else -> GPT_6_3
        }
    }
}

enum class ByokProvider(
    val id: String,
    val displayName: String,
    val endpointUrl: String,
    val defaultModel: String,
    val consoleUrl: String,
    val keyPlaceholder: String
) {
    GROQ(
        id = "GROQ",
        displayName = "Groq",
        endpointUrl = AiProviderConfig.GROQ_CHAT_URL,
        defaultModel = "openai/gpt-oss-20b",
        consoleUrl = "https://console.groq.com/keys",
        keyPlaceholder = "gsk_..."
    ),
    GEMINI(
        id = "GEMINI",
        displayName = "Google Gemini",
        endpointUrl = AiProviderConfig.GEMINI_OPENAI_CHAT_URL,
        defaultModel = "gemini-2.5-flash",
        consoleUrl = "https://aistudio.google.com/apikey",
        keyPlaceholder = "AIza..."
    );

    companion object {
        fun fromId(raw: String?): ByokProvider = when (raw?.trim()?.uppercase()) {
            "GEMINI" -> GEMINI
            else -> GROQ
        }
    }
}

data class ByokKeyConfig(
    val provider: ByokProvider,
    val apiKey: String
) {
    val maskedKey: String
        get() = if (apiKey.length <= 10) {
            "••••${apiKey.takeLast(4)}"
        } else {
            "${apiKey.take(5)}••••${apiKey.takeLast(4)}"
        }
}

data class AiProviderConfig(
    val stepIndex: Int,
    val id: String,
    val label: String,
    val url: String,
    val model: String,
    val apiKey: String?,
    val switcherGroup: AiProvider,
    val sendOpenRouterHeaders: Boolean = false
) {
    companion object {
        const val GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
        const val GEMINI_OPENAI_CHAT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
        const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"

        fun buildSevenStepFallbackChain(
            config: RemoteControlConfig,
            selectedProvider: AiProvider = AiProvider.GPT_6_3
        ): List<AiProviderConfig> {
            val groqKey = if (config.groqKeyDisabled) {
                null
            } else {
                sanitizeGroqKey(config.groqApiKeyOverride)
                    ?: sanitizeGroqKey(BuildConfig.GROQ_API_KEY)
            }
            val geminiKey = if (config.geminiKeyDisabled) {
                null
            } else {
                sanitizeApiKey(config.geminiApiKeyOverride)
                    ?: sanitizeApiKey(BuildConfig.GEMINI_API_KEY)
            }
            val openRouterKey = if (config.openRouterKeyDisabled) {
                null
            } else {
                sanitizeApiKey(config.openRouterApiKeyOverride)
                    ?: sanitizeApiKey(BuildConfig.OPENROUTER_API_KEY)
            }

            val primaryGroqModel = config.groqModel.trim().ifBlank { "openai/gpt-oss-20b" }
            val primaryGeminiModel = config.geminiModel.trim().ifBlank { "gemini-2.5-flash" }
            val secondaryGeminiModel = if (primaryGeminiModel == "gemini-2.5-flash-lite") {
                "gemini-2.5-flash"
            } else {
                "gemini-2.5-flash-lite"
            }
            val primaryOpenRouterModel = config.openRouterModel.trim()
                .takeIf { it.isNotBlank() && it != "openrouter/free" }
                ?: "meta-llama/llama-3.3-70b-instruct:free"

            val baseSevenSteps = listOf(
                AiProviderConfig(
                    stepIndex = 1,
                    id = "groq_primary",
                    label = "Groq • Model 1",
                    url = GROQ_CHAT_URL,
                    model = if (primaryGroqModel == "openai/gpt-oss-120b" || primaryGroqModel == "qwen/qwen3.8-27b") {
                        "openai/gpt-oss-20b"
                    } else {
                        primaryGroqModel
                    },
                    apiKey = groqKey,
                    switcherGroup = AiProvider.GPT_6_3
                ),
                AiProviderConfig(
                    stepIndex = 2,
                    id = "groq_fallback_1",
                    label = "Groq • Model 2",
                    url = GROQ_CHAT_URL,
                    model = "openai/gpt-oss-120b",
                    apiKey = groqKey,
                    switcherGroup = AiProvider.GPT_6_3
                ),
                AiProviderConfig(
                    stepIndex = 3,
                    id = "groq_fallback_2",
                    label = "Groq • Model 3",
                    url = GROQ_CHAT_URL,
                    model = "qwen/qwen3.8-27b",
                    apiKey = groqKey,
                    switcherGroup = AiProvider.SONNET_5_5
                ),
                AiProviderConfig(
                    stepIndex = 4,
                    id = "gemini_fallback_3",
                    label = "Google AI Studio • Gemini Flash",
                    url = GEMINI_OPENAI_CHAT_URL,
                    model = primaryGeminiModel,
                    apiKey = geminiKey,
                    switcherGroup = AiProvider.GEMINI_4
                ),
                AiProviderConfig(
                    stepIndex = 5,
                    id = "gemini_fallback_4",
                    label = "Google AI Studio • Gemini Flash Lite",
                    url = GEMINI_OPENAI_CHAT_URL,
                    model = secondaryGeminiModel,
                    apiKey = geminiKey,
                    switcherGroup = AiProvider.GEMINI_4
                ),
                AiProviderConfig(
                    stepIndex = 6,
                    id = "openrouter_fallback_5",
                    label = "OpenRouter • Llama Free",
                    url = OPENROUTER_CHAT_URL,
                    model = primaryOpenRouterModel,
                    apiKey = openRouterKey,
                    switcherGroup = AiProvider.SONNET_5_5,
                    sendOpenRouterHeaders = true
                ),
                AiProviderConfig(
                    stepIndex = 7,
                    id = "openrouter_fallback_6",
                    label = "OpenRouter • Auto Free",
                    url = OPENROUTER_CHAT_URL,
                    model = "openrouter/free",
                    apiKey = openRouterKey,
                    switcherGroup = AiProvider.SONNET_5_5,
                    sendOpenRouterHeaders = true
                )
            )

            return when (selectedProvider) {
                AiProvider.GPT_6_3 -> baseSevenSteps
                AiProvider.GEMINI_4 -> {
                    val prioritized = baseSevenSteps.filter { it.switcherGroup == AiProvider.GEMINI_4 }
                    val rest = baseSevenSteps.filter { it.switcherGroup != AiProvider.GEMINI_4 }
                    prioritized + rest
                }
                AiProvider.SONNET_5_5 -> {
                    val openRouterFirst = baseSevenSteps.filter { it.sendOpenRouterHeaders }
                    val qwenStep = baseSevenSteps.filter { !it.sendOpenRouterHeaders && it.switcherGroup == AiProvider.SONNET_5_5 }
                    val rest = baseSevenSteps.filter { it.switcherGroup != AiProvider.SONNET_5_5 }
                    openRouterFirst + qwenStep + rest
                }
            }
        }
    }
}

sealed interface AiQuotaCheckResult {
    data object Allowed : AiQuotaCheckResult
    data class Blocked(
        val reason: String,
        val isDailyLimit: Boolean = false
    ) : AiQuotaCheckResult
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Cooldown(val remainingSeconds: Int) : AiUiState
    data object Generating : AiUiState
    data class LimitReached(
        val reason: String,
        val isAllProvidersFailed: Boolean = false
    ) : AiUiState
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val provider: AiProvider? = null,
    val modelLabel: String? = null,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AiFailoverError(
    val failedProvider: AiProvider,
    val message: String,
    val originalPrompt: String
) {
    val alternateProvider: AiProvider
        get() = failedProvider.next()
}

data class AiUsageSnapshot(
    val dateKey: String = "",
    val usedToday: Int = 0,
    val dailyLimit: Int = 12,
    val isUnlimitedDevMode: Boolean = false,
    val isByokActive: Boolean = false
) {
    val remainingToday: Int
        get() = if (isUnlimitedDevMode || isByokActive) {
            Int.MAX_VALUE
        } else {
            (dailyLimit - usedToday).coerceAtLeast(0)
        }
}

data class CreatorQuickInfoSnapshot(
    val creatorName: String = AppConfig.CREATOR_NAME,
    val creatorHandle: String = AppConfig.CREATOR_HANDLE,
    val creatorTagline: String = AppConfig.CREATOR_TAGLINE,
    val clubName: String = AppConfig.DEFAULT_CLUB_BRAND_NAME,
    val whatsAppNumber: String = AppConfig.CREATOR_WHATSAPP_NUMBER,
    val jazzCashNumber: String = AppConfig.CREATOR_JAZZCASH_NUMBER,
    val easyPaisaNumber: String = "",
    val upiId: String = "",
    val githubUrl: String = AppConfig.CREATOR_GITHUB_URL,
    val instagramUrl: String = AppConfig.CREATOR_INSTAGRAM_URL,
    val monthlyFeeAmount: Int = 3000,
    val membershipGraceDays: Int = 3,
    val creatorKnowledge: String = ""
) {
    companion object {
        fun fromConfig(config: RemoteControlConfig): CreatorQuickInfoSnapshot = CreatorQuickInfoSnapshot(
            creatorName = config.creatorName.ifBlank { AppConfig.CREATOR_NAME },
            creatorHandle = config.creatorHandle.ifBlank { AppConfig.CREATOR_HANDLE },
            creatorTagline = config.creatorTagline.ifBlank { AppConfig.CREATOR_TAGLINE },
            clubName = config.clubDisplayNameOverride.ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME },
            whatsAppNumber = config.whatsAppNumber,
            jazzCashNumber = config.jazzCashNumber,
            easyPaisaNumber = config.easyPaisaNumber,
            upiId = config.upiId,
            githubUrl = config.githubUrl,
            instagramUrl = config.instagramUrl,
            monthlyFeeAmount = config.monthlyFeeAmount,
            membershipGraceDays = config.membershipGraceDays,
            creatorKnowledge = config.creatorAiKnowledge
        )
    }
}

fun sanitizeApiKey(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isBlank()) return null
    if (trimmed.contains("PLACEHOLDER", ignoreCase = true)) return null
    if (trimmed.equals("null", ignoreCase = true)) return null
    return trimmed
}

fun sanitizeGroqKey(raw: String?): String? = sanitizeApiKey(raw)

fun buildCreatorSystemPrompt(config: RemoteControlConfig): String = buildString {
    val clubName = config.clubDisplayNameOverride.ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME }
    appendLine("Identity & Role: You are \"${config.aiAssistantName.ifBlank { "Creator Assistant" }}\", the official AI assistant for ${config.creatorName} (${config.creatorHandle}) and $clubName in the GymChal Android app.")
    if (config.aiSystemPromptOverride.isNotBlank()) {
        appendLine("Persona Directive: ${config.aiSystemPromptOverride.trim()}")
    }
    appendLine()
    appendLine("Live Creator Profile & Contacts:")
    appendLine("- Creator Name: ${config.creatorName}")
    appendLine("- Handle: ${config.creatorHandle}")
    appendLine("- Tagline: ${config.creatorTagline}")
    if (config.whatsAppNumber.isNotBlank()) appendLine("- WhatsApp Contact: ${config.whatsAppNumber}")
    if (config.jazzCashNumber.isNotBlank()) appendLine("- Support JazzCash: ${config.jazzCashNumber}")
    if (config.easyPaisaNumber.isNotBlank()) appendLine("- Support EasyPaisa: ${config.easyPaisaNumber}")
    if (config.upiId.isNotBlank()) appendLine("- Support UPI: ${config.upiId}")
    if (config.supportLink.isNotBlank()) appendLine("- Support Link: ${config.supportLink}")
    if (config.githubUrl.isNotBlank()) appendLine("- GitHub: ${config.githubUrl}")
    if (config.instagramUrl.isNotBlank()) appendLine("- Instagram: ${config.instagramUrl}")
    appendLine()
    appendLine("Live Club & App Facts:")
    appendLine("- Gym Club: $clubName")
    appendLine("- Standard Monthly Membership Fee: Rs. ${config.monthlyFeeAmount}")
    appendLine("- Membership Renewal Grace Period: ${config.membershipGraceDays} days")
    appendLine("- Entrance QR Code Rotation Interval: every ${config.qrRefreshSeconds} seconds (requires physical entrance QR scan + valid club proximity)")
    appendLine("- App Features: Daily QR Check-In, Streak & Habits Leaderboard, Club Lounge & Direct Chat, Nutrition & Hydration Tracker, Membership Pass & Renewals.")
    if (config.creatorAiKnowledge.isNotBlank()) {
        appendLine()
        appendLine("Creator Knowledge Base (Live Notes from ${config.creatorName}):")
        appendLine(config.creatorAiKnowledge.trim())
    }
    appendLine()
    appendLine("Guidelines:")
    appendLine("- Answer clearly, warmly, and concisely (ideal under 160 words unless asked for a detailed workout/diet plan).")
    appendLine("- Use clean Markdown formatting (short headings, bold key metrics, and numbered or bulleted lists).")
    appendLine("- Reply in the user's language (English, Urdu, or Roman Urdu).")
    appendLine("- Never invent personal numbers, secrets, or member private data; rely only on the verified facts above.")
}

fun buildStarterPrompts(config: RemoteControlConfig): List<String> {
    val clubName = config.clubDisplayNameOverride.ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME }
    return listOf(
        "Who is ${config.creatorName} & what did he build?",
        "$clubName membership fee & grace rules?",
        "How does QR entrance attendance work?",
        "High-protein desi meal plan for muscle recovery"
    )
}
