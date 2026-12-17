package com.example.features.ai

import com.example.config.AppConfig
import com.example.remote.RemoteControlConfig
import java.util.UUID

enum class AiProvider(
    val displayName: String,
    val badgeLabel: String
) {
    GPT_6_3("GPT 6.3", "Astra Engine"),
    SONNET_5_5("Sonnet 5.5", "Claude Engine"),
    GEMINI_4("Gemini 4", "Google AI");

    fun next(): AiProvider = when (this) {
        GPT_6_3 -> SONNET_5_5
        SONNET_5_5 -> GEMINI_4
        GEMINI_4 -> GPT_6_3
    }

    fun opposite(): AiProvider = next()

    companion object {
        fun fromConfigKey(raw: String): AiProvider = when {
            raw.equals("SONNET", ignoreCase = true) -> SONNET_5_5
            raw.equals("GEMINI", ignoreCase = true) -> GEMINI_4
            else -> GPT_6_3
        }
    }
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
    val dailyLimit: Int = 15,
    val isUnlimitedDevMode: Boolean = false
) {
    val remainingToday: Int
        get() = if (isUnlimitedDevMode) Int.MAX_VALUE else (dailyLimit - usedToday).coerceAtLeast(0)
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
