package com.example.remote

enum class ProRestrictionTrigger(
    val key: String,
    val label: String,
    val defaultReasonTitle: String,
    val defaultReasonMessage: String
) {
    AI_DAILY_LIMIT(
        key = "AI_DAILY_LIMIT",
        label = "AI Daily Message Limit",
        defaultReasonTitle = "Daily AI Limit Reached",
        defaultReasonMessage = "You have used today's free AI messages. Upgrade to Pro for unlimited daily AI replies."
    ),
    AI_MODEL_SWITCH_LOCK(
        key = "AI_MODEL_SWITCH_LOCK",
        label = "Locked AI Model Switching",
        defaultReasonTitle = "Model Switching is Pro",
        defaultReasonMessage = "Switching between OpenRouter AI and GPT Astra 6.3 is locked for free members. Upgrade to Pro to switch anytime."
    ),
    CHAT_EDIT_EXPIRED(
        key = "CHAT_EDIT_EXPIRED",
        label = "Chat Edit Time Expired",
        defaultReasonTitle = "Edit Time Limit Expired",
        defaultReasonMessage = "Standard members can only edit messages within the club time limit. Upgrade to Pro to edit anytime."
    ),
    CHAT_READ_ONLY(
        key = "CHAT_READ_ONLY",
        label = "Club Lounge Read-Only Mode",
        defaultReasonTitle = "Club Lounge Read-Only",
        defaultReasonMessage = "Only admins and Pro members can send messages during Read-Only mode. Upgrade to Pro to join in."
    ),
    CHAT_BLOCKED(
        key = "CHAT_BLOCKED",
        label = "Chat Paused by Moderator",
        defaultReasonTitle = "Chat Access Paused",
        defaultReasonMessage = "Your chat access is paused right now. Upgrade to Pro or message club support on WhatsApp."
    ),
    AI_PAUSED(
        key = "AI_PAUSED",
        label = "AI Assistant Paused Screen",
        defaultReasonTitle = "AI Paused for Free Tier",
        defaultReasonMessage = "The AI Assistant is currently paused for standard members. Upgrade to Pro for uninterrupted AI access."
    ),
    CONSTRUCTION_BLUR(
        key = "CONSTRUCTION_BLUR",
        label = "Blurred Under Construction",
        defaultReasonTitle = "Screen Under Maintenance",
        defaultReasonMessage = "This screen is currently restricted during updates. Upgrade to Pro for priority early access."
    );

    companion object {
        fun fromKey(raw: String?): ProRestrictionTrigger? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class ProUpgradeRequest(
    val trigger: ProRestrictionTrigger? = null,
    val customReasonTitle: String? = null,
    val customReasonMessage: String? = null,
    val isPreviewFromStudio: Boolean = false
)

data class ProUpgradeConfig(
    val enabled: Boolean = true,
    val badgeLabel: String = "GYMCHAL PRO",
    val title: String = "Upgrade to Pro",
    val subtitle: String = "Unlock priority AI, unrestricted chat tools, and early access across GymChal.",
    val perksHeader: String = "What's Included in Pro",
    val perks: List<String> = DEFAULT_PERKS,
    val priceTag: String = "",
    val ctaLabel: String = "Upgrade to Pro",
    val whatsAppPrefillMessage: String = "Assalam-o-Alaikum! I want to upgrade to GymChal Pro.",
    val accentHex: String = "#F59E0B",
    val showJazzCash: Boolean = true,
    val showEasyPaisa: Boolean = true,
    val showUpi: Boolean = true,
    val showWhatsApp: Boolean = true,
    val showSupportLink: Boolean = false,
    val enabledTriggerKeys: List<String> = ProRestrictionTrigger.entries.map { it.key },
    val paymentProofFollowUpEnabled: Boolean = true,
    val paymentProofPromptTitle: String = "Have you paid?",
    val paymentProofPromptMessage: String = "If you already paid for Pro or Donate, send your payment screenshot on WhatsApp for fast confirmation.",
    val paymentProofButtonLabel: String = "Send Picture on WhatsApp"
) {
    fun isTriggerEnabled(trigger: ProRestrictionTrigger): Boolean =
        enabled && enabledTriggerKeys.any { it.equals(trigger.key, ignoreCase = true) }

    fun resolvedPerks(): List<String> =
        perks.map { it.trim() }.filter { it.isNotBlank() }

    fun toMap(): Map<String, Any> = mapOf(
        "enabled" to enabled,
        "badgeLabel" to badgeLabel.trim(),
        "title" to title.trim(),
        "subtitle" to subtitle.trim(),
        "perksHeader" to perksHeader.trim(),
        "perks" to perks.map { it.trim() }.filter { it.isNotBlank() }.take(20),
        "priceTag" to priceTag.trim(),
        "ctaLabel" to ctaLabel.trim(),
        "whatsAppPrefillMessage" to whatsAppPrefillMessage.trim(),
        "accentHex" to accentHex.trim(),
        "showJazzCash" to showJazzCash,
        "showEasyPaisa" to showEasyPaisa,
        "showUpi" to showUpi,
        "showWhatsApp" to showWhatsApp,
        "showSupportLink" to showSupportLink,
        "enabledTriggerKeys" to enabledTriggerKeys.distinct(),
        "paymentProofFollowUpEnabled" to paymentProofFollowUpEnabled,
        "paymentProofPromptTitle" to paymentProofPromptTitle.trim(),
        "paymentProofPromptMessage" to paymentProofPromptMessage.trim(),
        "paymentProofButtonLabel" to paymentProofButtonLabel.trim()
    )

    companion object {
        val DEFAULT_PERKS: List<String> = listOf(
            "Unlimited daily Creator AI messages",
            "Switch freely between OpenRouter AI & GPT Astra 6.3",
            "Edit chat messages anytime past the time limit",
            "Message in Club Lounge even during Read-Only mode",
            "Priority AI & Under Construction early access"
        )

        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>?): ProUpgradeConfig {
            val defaults = ProUpgradeConfig()
            if (map == null) return defaults

            val parsedPerks = (map["perks"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { line -> line.isNotBlank() } }
                ?: defaults.perks

            val parsedTriggers = (map["enabledTriggerKeys"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.uppercase()?.takeIf { key -> key.isNotBlank() } }
                ?.distinct()
                ?: defaults.enabledTriggerKeys

            return ProUpgradeConfig(
                enabled = (map["enabled"] as? Boolean) ?: defaults.enabled,
                badgeLabel = (map["badgeLabel"] as? String) ?: defaults.badgeLabel,
                title = (map["title"] as? String) ?: defaults.title,
                subtitle = (map["subtitle"] as? String) ?: defaults.subtitle,
                perksHeader = (map["perksHeader"] as? String) ?: defaults.perksHeader,
                perks = parsedPerks,
                priceTag = (map["priceTag"] as? String).orEmpty(),
                ctaLabel = (map["ctaLabel"] as? String) ?: defaults.ctaLabel,
                whatsAppPrefillMessage = (map["whatsAppPrefillMessage"] as? String)
                    ?: defaults.whatsAppPrefillMessage,
                accentHex = (map["accentHex"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.accentHex,
                showJazzCash = (map["showJazzCash"] as? Boolean) ?: defaults.showJazzCash,
                showEasyPaisa = (map["showEasyPaisa"] as? Boolean) ?: defaults.showEasyPaisa,
                showUpi = (map["showUpi"] as? Boolean) ?: defaults.showUpi,
                showWhatsApp = (map["showWhatsApp"] as? Boolean) ?: defaults.showWhatsApp,
                showSupportLink = (map["showSupportLink"] as? Boolean) ?: defaults.showSupportLink,
                enabledTriggerKeys = parsedTriggers,
                paymentProofFollowUpEnabled = (map["paymentProofFollowUpEnabled"] as? Boolean)
                    ?: defaults.paymentProofFollowUpEnabled,
                paymentProofPromptTitle = (map["paymentProofPromptTitle"] as? String)
                    ?: defaults.paymentProofPromptTitle,
                paymentProofPromptMessage = (map["paymentProofPromptMessage"] as? String)
                    ?: defaults.paymentProofPromptMessage,
                paymentProofButtonLabel = (map["paymentProofButtonLabel"] as? String)
                    ?: defaults.paymentProofButtonLabel
            )
        }
    }
}
