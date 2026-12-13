package com.example.remote

import com.example.config.AppConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue

enum class RemoteOverlayMode(val label: String) {
    NONE("Live App (Normal)"),
    FULL_LOCK("Full-Screen Lock"),
    CONSTRUCTION_BLUR("Blurred Construction")
}

enum class PopupDisplayMode(val label: String) {
    OFF("Off"),
    DONATE_ONLY("Donate Only"),
    TELL_US_ONLY("App Inquiry Only"),
    ALTERNATE("Alternate Both")
}

enum class ActivePopupKind {
    DONATE,
    TELL_US
}

enum class StudioAccentPreset(val label: String, val hex: String) {
    DEFAULT("Theme Default", ""),
    STUDIO_BLUE("Studio Blue", "#3B82F6"),
    CYAN_PULSE("Cyan Pulse", "#0EA5E9"),
    EMERALD_VOLT("Emerald Volt", "#10B981"),
    AMBER_GOLD("Amber Gold", "#F59E0B"),
    CRIMSON_PRO("Crimson Pro", "#EF4444"),
    CUSTOM("Custom Hex", "")
}

enum class BannerPlacement(val label: String) {
    HOME("Home Screen"),
    CHAT("Chat Hub"),
    PROFILE("Profile Screen"),
    ALL("All Major Screens")
}

data class SinglePopupConfig(
    val enabled: Boolean = true,
    val title: String = "",
    val message: String = "",
    val primaryButtonLabel: String = "",
    val secondaryButtonLabel: String = "",
    val accentHex: String = "",
    val delaySeconds: Int = 10,
    val closeUnlockSeconds: Int = 5,
    val cooldownHours: Int = 24,
    val maxImpressions: Int = 50,
    val campaignVersion: Int = 1
) {
    fun toMap(): Map<String, Any> = mapOf(
        "enabled" to enabled,
        "title" to title,
        "message" to message,
        "primaryButtonLabel" to primaryButtonLabel.trim(),
        "secondaryButtonLabel" to secondaryButtonLabel.trim(),
        "accentHex" to accentHex.trim(),
        "delaySeconds" to delaySeconds.coerceIn(0, 120),
        "closeUnlockSeconds" to closeUnlockSeconds.coerceIn(0, 30),
        "cooldownHours" to cooldownHours.coerceIn(0, 720),
        "maxImpressions" to maxImpressions.coerceIn(0, 9999),
        "campaignVersion" to campaignVersion.coerceAtLeast(1)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?, default: SinglePopupConfig): SinglePopupConfig {
            if (map == null) return default
            return SinglePopupConfig(
                enabled = (map["enabled"] as? Boolean) ?: default.enabled,
                title = (map["title"] as? String)?.takeIf { it.isNotBlank() } ?: default.title,
                message = (map["message"] as? String)?.takeIf { it.isNotBlank() } ?: default.message,
                primaryButtonLabel = (map["primaryButtonLabel"] as? String).orEmpty(),
                secondaryButtonLabel = (map["secondaryButtonLabel"] as? String).orEmpty(),
                accentHex = (map["accentHex"] as? String).orEmpty(),
                delaySeconds = (map["delaySeconds"] as? Number)?.toInt()?.coerceIn(0, 120)
                    ?: default.delaySeconds,
                closeUnlockSeconds = (map["closeUnlockSeconds"] as? Number)?.toInt()?.coerceIn(0, 30)
                    ?: default.closeUnlockSeconds,
                cooldownHours = (map["cooldownHours"] as? Number)?.toInt()?.coerceIn(0, 720)
                    ?: default.cooldownHours,
                maxImpressions = (map["maxImpressions"] as? Number)?.toInt()?.coerceIn(0, 9999)
                    ?: default.maxImpressions,
                campaignVersion = (map["campaignVersion"] as? Number)?.toInt()?.coerceAtLeast(1)
                    ?: default.campaignVersion
            )
        }
    }
}

data class RemoteControlConfig(
    // Update & Version Gate
    val forceUpdateEnabled: Boolean = true,
    val minRequiredVersion: String = "",
    val updateForceMessage: String = "A newer GymChal build is required to keep your club data synced.",

    // Priority Overlays + Top Ticker
    val overlayMode: RemoteOverlayMode = RemoteOverlayMode.NONE,
    val overlayTitle: String = "Scheduled Maintenance",
    val overlayMessage: String = "We are upgrading GymChal servers right now. Please check back shortly.",
    val overlayButtonLabel: String = "Contact on WhatsApp",
    val overlayScheduleStartMs: Long = 0L,
    val overlayScheduleEndMs: Long = 0L,
    val showWhatsAppOnLock: Boolean = true,

    val tickerEnabled: Boolean = false,
    val tickerText: String = "",

    // Custom Promotional / Branding Banner Builder
    val promoBannerEnabled: Boolean = false,
    val promoBannerTitle: String = "",
    val promoBannerSubtitle: String = "",
    val promoBannerCtaLabel: String = "",
    val promoBannerActionUrl: String = "",
    val promoBannerPlacement: String = BannerPlacement.HOME.name,
    val promoBannerAccentHex: String = "#0EA5E9",

    // Per-Screen Deep Copy & Layout Overrides
    val homeHeroGreetingOverride: String = "",
    val homeHeroBadgeOverride: String = "",
    val homeHideWeeklyRhythm: Boolean = false,
    val homeHideClubSpotlight: Boolean = false,
    val qrScreenSubtitleOverride: String = "",
    val membershipNoticeOverride: String = "",
    val leaderboardHeaderOverride: String = "",
    val nutritionTipOverride: String = "",
    val chatLoungeNoticeOverride: String = "",
    val profileNoticeOverride: String = "",

    // Live Visual Accent Override
    val themeAccentPreset: String = StudioAccentPreset.DEFAULT.name,
    val customAccentHex: String = "",

    // Dual Independent Popups & Payment Method Visibility
    val popupMode: PopupDisplayMode = PopupDisplayMode.DONATE_ONLY,
    val showJazzCashInPopup: Boolean = true,
    val showEasyPaisaInPopup: Boolean = true,
    val showUpiInPopup: Boolean = true,
    val showSupportLinkInPopup: Boolean = true,
    val showWhatsAppInPopup: Boolean = true,
    val donatePopup: SinglePopupConfig = SinglePopupConfig(
        enabled = true,
        title = "Support ${AppConfig.CREATOR_NAME}",
        message = "Enjoying GymChal? Support ongoing updates & club features with a quick contribution or reach out anytime.",
        delaySeconds = 10,
        closeUnlockSeconds = 5,
        cooldownHours = 12,
        maxImpressions = 100,
        campaignVersion = 1
    ),
    val tellUsPopup: SinglePopupConfig = SinglePopupConfig(
        enabled = true,
        title = "Need an App Like This? Tell Us Freely!",
        message = "Want a custom Android app, gym system, or dashboard built for your business? Chat directly—no pressure, tell us freely!",
        delaySeconds = 12,
        closeUnlockSeconds = 5,
        cooldownHours = 24,
        maxImpressions = 100,
        campaignVersion = 1
    ),

    // Feature Toggles
    val featureChatEnabled: Boolean = true,
    val featureQrCheckInEnabled: Boolean = true,
    val featureLeaderboardEnabled: Boolean = true,
    val featureNutritionEnabled: Boolean = true,
    val featurePopupsEnabled: Boolean = true,
    val featureUpdatesEnabled: Boolean = true,

    // Live Creator Branding & Editable Payment Slots
    val creatorName: String = AppConfig.CREATOR_NAME,
    val creatorHandle: String = AppConfig.CREATOR_HANDLE,
    val creatorTagline: String = AppConfig.CREATOR_TAGLINE,
    val clubDisplayNameOverride: String = "",
    val jazzCashNumber: String = AppConfig.CREATOR_JAZZCASH_NUMBER,
    val whatsAppNumber: String = AppConfig.CREATOR_WHATSAPP_NUMBER,
    val githubUrl: String = AppConfig.CREATOR_GITHUB_URL,
    val instagramUrl: String = AppConfig.CREATOR_INSTAGRAM_URL,
    val easyPaisaNumber: String = "",
    val upiId: String = "",
    val supportLink: String = "",

    // Deep Business, Chat Moderation, AI Assistant & Operational Rules
    val monthlyFeeAmount: Int = 3000,
    val membershipGraceDays: Int = 3,
    val qrRefreshSeconds: Int = 15,
    val allowOfflineGuestMode: Boolean = true,
    val aiAssistantEnabled: Boolean = true,
    val defaultAiProvider: String = "GEMINI",
    val allowMemberAiSwitch: Boolean = true,
    val aiAssistantName: String = "GymChal AI",
    val aiWelcomeMessage: String = "Assalam-o-Alaikum! Ask me anything about AhsanTCr, club memberships, QR check-in, or nutrition.",
    val creatorAiKnowledge: String = "",
    val aiSystemPromptOverride: String = "You are GymChal Pro fitness and nutrition coach.",
    val groqModel: String = "llama-3.3-70b-versatile",
    val groqApiKeyOverride: String = "",
    val dailyAiMessageLimit: Int = 15,
    val aiRateLimitSeconds: Int = 4,
    val aiMaxReplyTokens: Int = 600,
    val maxChatEditMinutes: Int = 10,
    val blockedChatUserIds: List<String> = emptyList(),
    val clubChatReadOnlyMode: Boolean = false,
    val clubChatPinnedNotice: String = "",
    val broadcastNotificationTitle: String = "GymChal Club Announcement",
    val broadcastNotificationBody: String = "Check out the latest club updates and workout schedules!",

    // Sync metadata
    val updatedByEmail: String = "",
    val updatedAtMs: Long = 0L
) {
    fun resolvedDefaultAiProvider(): String =
        if (defaultAiProvider.equals("GROQ", ignoreCase = true)) "GROQ" else "GEMINI"

    fun isOverlayActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (overlayMode == RemoteOverlayMode.NONE) return false
        if (overlayScheduleStartMs > 0L && nowMs < overlayScheduleStartMs) return false
        if (overlayScheduleEndMs > 0L && nowMs > overlayScheduleEndMs) return false
        return true
    }

    fun isUserGloballyChatBlocked(userId: String): Boolean =
        userId.isNotBlank() && userId in blockedChatUserIds

    fun shouldShowPromoBannerFor(placement: BannerPlacement): Boolean {
        if (!promoBannerEnabled) return false
        if (promoBannerTitle.isBlank() && promoBannerSubtitle.isBlank()) return false
        return promoBannerPlacement == BannerPlacement.ALL.name ||
            promoBannerPlacement == placement.name
    }

    fun toFirestoreMap(publisherEmail: String): Map<String, Any> = buildMap {
        put("forceUpdateEnabled", forceUpdateEnabled)
        put("minRequiredVersion", minRequiredVersion.trim())
        put("updateForceMessage", updateForceMessage.trim())
        put("overlayMode", overlayMode.name)
        put("overlayTitle", overlayTitle.trim())
        put("overlayMessage", overlayMessage.trim())
        put("overlayButtonLabel", overlayButtonLabel.trim())
        put("overlayScheduleStartMs", overlayScheduleStartMs)
        put("overlayScheduleEndMs", overlayScheduleEndMs)
        put("showWhatsAppOnLock", showWhatsAppOnLock)
        put("tickerEnabled", tickerEnabled)
        put("tickerText", tickerText.trim())
        put("promoBannerEnabled", promoBannerEnabled)
        put("promoBannerTitle", promoBannerTitle.trim())
        put("promoBannerSubtitle", promoBannerSubtitle.trim())
        put("promoBannerCtaLabel", promoBannerCtaLabel.trim())
        put("promoBannerActionUrl", promoBannerActionUrl.trim())
        put("promoBannerPlacement", promoBannerPlacement)
        put("promoBannerAccentHex", promoBannerAccentHex.trim())
        put("homeHeroGreetingOverride", homeHeroGreetingOverride.trim())
        put("homeHeroBadgeOverride", homeHeroBadgeOverride.trim())
        put("homeHideWeeklyRhythm", homeHideWeeklyRhythm)
        put("homeHideClubSpotlight", homeHideClubSpotlight)
        put("qrScreenSubtitleOverride", qrScreenSubtitleOverride.trim())
        put("membershipNoticeOverride", membershipNoticeOverride.trim())
        put("leaderboardHeaderOverride", leaderboardHeaderOverride.trim())
        put("nutritionTipOverride", nutritionTipOverride.trim())
        put("chatLoungeNoticeOverride", chatLoungeNoticeOverride.trim())
        put("profileNoticeOverride", profileNoticeOverride.trim())
        put("themeAccentPreset", themeAccentPreset)
        put("customAccentHex", customAccentHex.trim())
        put("popupMode", popupMode.name)
        put("showJazzCashInPopup", showJazzCashInPopup)
        put("showEasyPaisaInPopup", showEasyPaisaInPopup)
        put("showUpiInPopup", showUpiInPopup)
        put("showSupportLinkInPopup", showSupportLinkInPopup)
        put("showWhatsAppInPopup", showWhatsAppInPopup)
        put("donatePopup", donatePopup.toMap())
        put("tellUsPopup", tellUsPopup.toMap())
        put("featureChatEnabled", featureChatEnabled)
        put("featureQrCheckInEnabled", featureQrCheckInEnabled)
        put("featureLeaderboardEnabled", featureLeaderboardEnabled)
        put("featureNutritionEnabled", featureNutritionEnabled)
        put("featurePopupsEnabled", featurePopupsEnabled)
        put("featureUpdatesEnabled", featureUpdatesEnabled)
        put("creatorName", creatorName.trim().ifBlank { AppConfig.CREATOR_NAME })
        put("creatorHandle", creatorHandle.trim().ifBlank { AppConfig.CREATOR_HANDLE })
        put("creatorTagline", creatorTagline.trim().ifBlank { AppConfig.CREATOR_TAGLINE })
        put("clubDisplayNameOverride", clubDisplayNameOverride.trim())
        put("jazzCashNumber", jazzCashNumber.trim())
        put("whatsAppNumber", whatsAppNumber.trim())
        put("githubUrl", githubUrl.trim())
        put("instagramUrl", instagramUrl.trim())
        put("easyPaisaNumber", easyPaisaNumber.trim())
        put("upiId", upiId.trim())
        put("supportLink", supportLink.trim())
        put("monthlyFeeAmount", monthlyFeeAmount.coerceIn(0, 100000))
        put("membershipGraceDays", membershipGraceDays.coerceIn(0, 30))
        put("qrRefreshSeconds", qrRefreshSeconds.coerceIn(5, 120))
        put("allowOfflineGuestMode", allowOfflineGuestMode)
        put("aiAssistantEnabled", aiAssistantEnabled)
        put("defaultAiProvider", resolvedDefaultAiProvider())
        put("allowMemberAiSwitch", allowMemberAiSwitch)
        put("aiAssistantName", aiAssistantName.trim().ifBlank { "GymChal AI" })
        put("aiWelcomeMessage", aiWelcomeMessage.trim())
        put("creatorAiKnowledge", creatorAiKnowledge.trim())
        put("aiSystemPromptOverride", aiSystemPromptOverride.trim())
        put("groqModel", groqModel.trim().ifBlank { "llama-3.3-70b-versatile" })
        put("groqApiKeyOverride", groqApiKeyOverride.trim())
        put("dailyAiMessageLimit", dailyAiMessageLimit.coerceIn(1, 500))
        put("aiRateLimitSeconds", aiRateLimitSeconds.coerceIn(1, 60))
        put("aiMaxReplyTokens", aiMaxReplyTokens.coerceIn(100, 4096))
        put("maxChatEditMinutes", maxChatEditMinutes.coerceIn(1, 1440))
        put("blockedChatUserIds", blockedChatUserIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(200))
        put("clubChatReadOnlyMode", clubChatReadOnlyMode)
        put("clubChatPinnedNotice", clubChatPinnedNotice.trim())
        put("broadcastNotificationTitle", broadcastNotificationTitle.trim())
        put("broadcastNotificationBody", broadcastNotificationBody.trim())
        put("updatedByEmail", publisherEmail)
        put("updatedAtMs", System.currentTimeMillis())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>?): RemoteControlConfig {
            if (map == null) return RemoteControlConfig()
            val defaults = RemoteControlConfig()
            val overlayName = (map["overlayMode"] as? String).orEmpty()
            val parsedOverlay = RemoteOverlayMode.entries.firstOrNull { it.name == overlayName }
                ?: RemoteOverlayMode.NONE
            val popupModeName = (map["popupMode"] as? String).orEmpty()
            val parsedPopupMode = PopupDisplayMode.entries.firstOrNull { it.name == popupModeName }
                ?: defaults.popupMode
            val updatedAtServer = (map["updatedAt"] as? Timestamp)?.toDate()?.time
            val updatedAtMs = (map["updatedAtMs"] as? Number)?.toLong() ?: updatedAtServer ?: 0L
            val parsedBlockedChatIds = (map["blockedChatUserIds"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { uid -> uid.isNotBlank() } }
                ?.distinct()
                .orEmpty()

            return RemoteControlConfig(
                forceUpdateEnabled = (map["forceUpdateEnabled"] as? Boolean) ?: defaults.forceUpdateEnabled,
                minRequiredVersion = (map["minRequiredVersion"] as? String).orEmpty(),
                updateForceMessage = (map["updateForceMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.updateForceMessage,
                overlayMode = parsedOverlay,
                overlayTitle = (map["overlayTitle"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.overlayTitle,
                overlayMessage = (map["overlayMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.overlayMessage,
                overlayButtonLabel = (map["overlayButtonLabel"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.overlayButtonLabel,
                overlayScheduleStartMs = (map["overlayScheduleStartMs"] as? Number)?.toLong() ?: 0L,
                overlayScheduleEndMs = (map["overlayScheduleEndMs"] as? Number)?.toLong() ?: 0L,
                showWhatsAppOnLock = (map["showWhatsAppOnLock"] as? Boolean) ?: defaults.showWhatsAppOnLock,
                tickerEnabled = (map["tickerEnabled"] as? Boolean) ?: defaults.tickerEnabled,
                tickerText = (map["tickerText"] as? String).orEmpty(),
                promoBannerEnabled = (map["promoBannerEnabled"] as? Boolean) ?: defaults.promoBannerEnabled,
                promoBannerTitle = (map["promoBannerTitle"] as? String).orEmpty(),
                promoBannerSubtitle = (map["promoBannerSubtitle"] as? String).orEmpty(),
                promoBannerCtaLabel = (map["promoBannerCtaLabel"] as? String).orEmpty(),
                promoBannerActionUrl = (map["promoBannerActionUrl"] as? String).orEmpty(),
                promoBannerPlacement = (map["promoBannerPlacement"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.promoBannerPlacement,
                promoBannerAccentHex = (map["promoBannerAccentHex"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.promoBannerAccentHex,
                homeHeroGreetingOverride = (map["homeHeroGreetingOverride"] as? String).orEmpty(),
                homeHeroBadgeOverride = (map["homeHeroBadgeOverride"] as? String).orEmpty(),
                homeHideWeeklyRhythm = (map["homeHideWeeklyRhythm"] as? Boolean) ?: false,
                homeHideClubSpotlight = (map["homeHideClubSpotlight"] as? Boolean) ?: false,
                qrScreenSubtitleOverride = (map["qrScreenSubtitleOverride"] as? String).orEmpty(),
                membershipNoticeOverride = (map["membershipNoticeOverride"] as? String).orEmpty(),
                leaderboardHeaderOverride = (map["leaderboardHeaderOverride"] as? String).orEmpty(),
                nutritionTipOverride = (map["nutritionTipOverride"] as? String).orEmpty(),
                chatLoungeNoticeOverride = (map["chatLoungeNoticeOverride"] as? String).orEmpty(),
                profileNoticeOverride = (map["profileNoticeOverride"] as? String).orEmpty(),
                themeAccentPreset = (map["themeAccentPreset"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.themeAccentPreset,
                customAccentHex = (map["customAccentHex"] as? String).orEmpty(),
                popupMode = parsedPopupMode,
                showJazzCashInPopup = (map["showJazzCashInPopup"] as? Boolean) ?: true,
                showEasyPaisaInPopup = (map["showEasyPaisaInPopup"] as? Boolean) ?: true,
                showUpiInPopup = (map["showUpiInPopup"] as? Boolean) ?: true,
                showSupportLinkInPopup = (map["showSupportLinkInPopup"] as? Boolean) ?: true,
                showWhatsAppInPopup = (map["showWhatsAppInPopup"] as? Boolean) ?: true,
                donatePopup = SinglePopupConfig.fromMap(
                    map["donatePopup"] as? Map<String, Any?>,
                    defaults.donatePopup
                ),
                tellUsPopup = SinglePopupConfig.fromMap(
                    map["tellUsPopup"] as? Map<String, Any?>,
                    defaults.tellUsPopup
                ),
                featureChatEnabled = (map["featureChatEnabled"] as? Boolean) ?: true,
                featureQrCheckInEnabled = (map["featureQrCheckInEnabled"] as? Boolean) ?: true,
                featureLeaderboardEnabled = (map["featureLeaderboardEnabled"] as? Boolean) ?: true,
                featureNutritionEnabled = (map["featureNutritionEnabled"] as? Boolean) ?: true,
                featurePopupsEnabled = (map["featurePopupsEnabled"] as? Boolean) ?: true,
                featureUpdatesEnabled = (map["featureUpdatesEnabled"] as? Boolean) ?: true,
                creatorName = (map["creatorName"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.creatorName,
                creatorHandle = (map["creatorHandle"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.creatorHandle,
                creatorTagline = (map["creatorTagline"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.creatorTagline,
                clubDisplayNameOverride = (map["clubDisplayNameOverride"] as? String).orEmpty(),
                jazzCashNumber = (map["jazzCashNumber"] as? String) ?: defaults.jazzCashNumber,
                whatsAppNumber = (map["whatsAppNumber"] as? String) ?: defaults.whatsAppNumber,
                githubUrl = (map["githubUrl"] as? String) ?: defaults.githubUrl,
                instagramUrl = (map["instagramUrl"] as? String) ?: defaults.instagramUrl,
                easyPaisaNumber = (map["easyPaisaNumber"] as? String).orEmpty(),
                upiId = (map["upiId"] as? String).orEmpty(),
                supportLink = (map["supportLink"] as? String).orEmpty(),
                monthlyFeeAmount = (map["monthlyFeeAmount"] as? Number)?.toInt() ?: defaults.monthlyFeeAmount,
                membershipGraceDays = (map["membershipGraceDays"] as? Number)?.toInt() ?: defaults.membershipGraceDays,
                qrRefreshSeconds = (map["qrRefreshSeconds"] as? Number)?.toInt() ?: defaults.qrRefreshSeconds,
                allowOfflineGuestMode = (map["allowOfflineGuestMode"] as? Boolean) ?: defaults.allowOfflineGuestMode,
                aiAssistantEnabled = (map["aiAssistantEnabled"] as? Boolean) ?: defaults.aiAssistantEnabled,
                defaultAiProvider = (map["defaultAiProvider"] as? String)?.takeIf {
                    it.equals("GEMINI", true) || it.equals("GROQ", true)
                }?.uppercase() ?: defaults.defaultAiProvider,
                allowMemberAiSwitch = (map["allowMemberAiSwitch"] as? Boolean) ?: defaults.allowMemberAiSwitch,
                aiAssistantName = (map["aiAssistantName"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiAssistantName,
                aiWelcomeMessage = (map["aiWelcomeMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiWelcomeMessage,
                creatorAiKnowledge = (map["creatorAiKnowledge"] as? String).orEmpty(),
                aiSystemPromptOverride = (map["aiSystemPromptOverride"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiSystemPromptOverride,
                groqModel = (map["groqModel"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.groqModel,
                groqApiKeyOverride = (map["groqApiKeyOverride"] as? String).orEmpty(),
                dailyAiMessageLimit = (map["dailyAiMessageLimit"] as? Number)?.toInt()?.coerceIn(1, 500)
                    ?: defaults.dailyAiMessageLimit,
                aiRateLimitSeconds = (map["aiRateLimitSeconds"] as? Number)?.toInt()?.coerceIn(1, 60)
                    ?: defaults.aiRateLimitSeconds,
                aiMaxReplyTokens = (map["aiMaxReplyTokens"] as? Number)?.toInt()?.coerceIn(100, 4096)
                    ?: defaults.aiMaxReplyTokens,
                maxChatEditMinutes = (map["maxChatEditMinutes"] as? Number)?.toInt() ?: defaults.maxChatEditMinutes,
                blockedChatUserIds = parsedBlockedChatIds,
                clubChatReadOnlyMode = (map["clubChatReadOnlyMode"] as? Boolean) ?: false,
                clubChatPinnedNotice = (map["clubChatPinnedNotice"] as? String).orEmpty(),
                broadcastNotificationTitle = (map["broadcastNotificationTitle"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.broadcastNotificationTitle,
                broadcastNotificationBody = (map["broadcastNotificationBody"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.broadcastNotificationBody,
                updatedByEmail = (map["updatedByEmail"] as? String).orEmpty(),
                updatedAtMs = updatedAtMs
            )
        }
    }
}

data class DeveloperStudioState(
    val liveConfig: RemoteControlConfig = RemoteControlConfig(),
    val localPreviewConfig: RemoteControlConfig? = null,
    val isSyncConnected: Boolean = false,
    val isPublishing: Boolean = false,
    val lastSyncError: String? = null,
    val publishFeedback: String? = null,
    val isPinUnlockedSession: Boolean = false,
    val activeTimedPopup: ActivePopupKind? = null,
    val popupShownThisSession: Boolean = false
) {
    val effectiveConfig: RemoteControlConfig
        get() = localPreviewConfig ?: liveConfig

    val isPreviewingLocally: Boolean
        get() = localPreviewConfig != null
}
