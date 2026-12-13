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

data class SinglePopupConfig(
    val enabled: Boolean = true,
    val title: String = "",
    val message: String = "",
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

    // Dual Independent Popups
    val popupMode: PopupDisplayMode = PopupDisplayMode.DONATE_ONLY,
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
    val jazzCashNumber: String = AppConfig.CREATOR_JAZZCASH_NUMBER,
    val whatsAppNumber: String = AppConfig.CREATOR_WHATSAPP_NUMBER,
    val githubUrl: String = AppConfig.CREATOR_GITHUB_URL,
    val instagramUrl: String = AppConfig.CREATOR_INSTAGRAM_URL,
    val easyPaisaNumber: String = "",
    val upiId: String = "",
    val supportLink: String = "",

    // Deep Business & Operational Rules
    val monthlyFeeAmount: Int = 3000,
    val membershipGraceDays: Int = 3,
    val qrRefreshSeconds: Int = 15,
    val allowOfflineGuestMode: Boolean = true,
    val aiAssistantEnabled: Boolean = true,
    val aiSystemPromptOverride: String = "You are GymChal Pro fitness and nutrition coach.",
    val maxChatEditMinutes: Int = 10,
    val broadcastNotificationTitle: String = "GymChal Club Announcement",
    val broadcastNotificationBody: String = "Check out the latest club updates and workout schedules!",

    // Sync metadata
    val updatedByEmail: String = "",
    val updatedAtMs: Long = 0L
) {
    fun isOverlayActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (overlayMode == RemoteOverlayMode.NONE) return false
        if (overlayScheduleStartMs > 0L && nowMs < overlayScheduleStartMs) return false
        if (overlayScheduleEndMs > 0L && nowMs > overlayScheduleEndMs) return false
        return true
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
        put("popupMode", popupMode.name)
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
        put("aiSystemPromptOverride", aiSystemPromptOverride.trim())
        put("maxChatEditMinutes", maxChatEditMinutes.coerceIn(1, 1440))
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
                popupMode = parsedPopupMode,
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
                aiSystemPromptOverride = (map["aiSystemPromptOverride"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiSystemPromptOverride,
                maxChatEditMinutes = (map["maxChatEditMinutes"] as? Number)?.toInt() ?: defaults.maxChatEditMinutes,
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
