package com.example.remote

import com.example.config.AppConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue

data class RemoteControlConfig(
    // Update & Version Gate
    val forceUpdateEnabled: Boolean = true,
    val minRequiredVersion: String = "",
    val updateForceMessage: String = "A newer GymSlot build is required to keep your club data synced.",

    // Independent Priority Overlays: Full-Screen Lock & Per-Screen Blurred Construction
    val fullLockConfig: OverlayLayerConfig = OverlayLayerConfig(
        enabled = false,
        title = "Scheduled Maintenance",
        message = "We are upgrading GymSlot servers right now. Please check back shortly.",
        accentHex = "#3B82F6",
        showWhatsAppButton = true,
        whatsAppLabel = "Contact on WhatsApp"
    ),
    val blurredConstructionConfig: OverlayLayerConfig = OverlayLayerConfig(
        enabled = false,
        title = "Under Construction",
        message = "This section is being upgraded with new features. Check back shortly.",
        accentHex = "#F59E0B",
        showWhatsAppButton = true,
        whatsAppLabel = "Contact on WhatsApp"
    ),
    val blurredConstructionScreens: List<String> = emptyList(),

    // Scheduled Top Announcement Ticker
    val tickerEnabled: Boolean = false,
    val tickerText: String = "",
    val tickerScheduleStartMs: Long = 0L,
    val tickerScheduleEndMs: Long = 0L,
    val tickerAccentHex: String = "#0EA5E9",

    // Scheduled Custom Promotional Banner Builder + Optional Image
    val promoBannerEnabled: Boolean = false,
    val promoBannerTitle: String = "",
    val promoBannerSubtitle: String = "",
    val promoBannerCtaLabel: String = "",
    val promoBannerActionUrl: String = "",
    val promoBannerPlacement: String = BannerPlacement.HOME.name,
    val promoBannerAccentHex: String = "#0EA5E9",
    val promoBannerImageUrl: String = "",
    val promoBannerScheduleStartMs: Long = 0L,
    val promoBannerScheduleEndMs: Long = 0L,

    // Per-Screen Deep Copy, Layout, Optional Image & Schedule Overrides
    val homeHeroGreetingOverride: String = "",
    val homeHeroBadgeOverride: String = "",
    val homeHideWeeklyRhythm: Boolean = false,
    val homeHideClubSpotlight: Boolean = false,
    val homeBannerOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val leaderboardOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val chatLoungeOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val nutritionOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val qrOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val membershipOverride: ScreenOverrideConfig = ScreenOverrideConfig(),
    val profileOverride: ScreenOverrideConfig = ScreenOverrideConfig(),

    // Live Visual Accent Override
    val themeAccentPreset: String = StudioAccentPreset.DEFAULT.name,
    val customAccentHex: String = "",

    // Independent & Dynamically Addable Popups
    val featurePopupsEnabled: Boolean = true,
    val donatePopup: SinglePopupConfig = SinglePopupConfig(
        id = "donate",
        enabled = true,
        title = "Support ${AppConfig.CREATOR_NAME}",
        message = "Enjoying GymSlot? Support ongoing updates & club features with a quick contribution or reach out anytime.",
        accentHex = "#3B82F6",
        delaySeconds = 10,
        closeUnlockSeconds = 5,
        cooldownHours = 12,
        maxImpressions = 100,
        campaignVersion = 1,
        showJazzCash = true,
        showEasyPaisa = true,
        showUpi = true,
        showWhatsApp = true,
        showSupportLink = true
    ),
    val tellUsPopup: SinglePopupConfig = SinglePopupConfig(
        id = "tell_us",
        enabled = true,
        title = "Need an App Like This? Tell Us Freely!",
        message = "Want a custom Android app, gym system, or dashboard built for your business? Chat directly—no pressure, tell us freely!",
        accentHex = "#0EA5E9",
        delaySeconds = 12,
        closeUnlockSeconds = 5,
        cooldownHours = 24,
        maxImpressions = 100,
        campaignVersion = 1,
        showJazzCash = false,
        showEasyPaisa = false,
        showUpi = false,
        showWhatsApp = true,
        showSupportLink = false
    ),
    val customPopups: List<SinglePopupConfig> = emptyList(),

    // Module Flags (kept for backward runtime enforcement without cluttering AI tab)
    val featureChatEnabled: Boolean = true,
    val featureQrCheckInEnabled: Boolean = true,
    val featureLeaderboardEnabled: Boolean = true,
    val featureNutritionEnabled: Boolean = true,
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

    // Club Operations & Fees
    val monthlyFeeAmount: Int = 3000,
    val membershipGraceDays: Int = 3,
    val qrRefreshSeconds: Int = 15,

    // Creator AI Assistant & AI Paused Screen
    val aiAssistantEnabled: Boolean = true,
    val aiPausedTitle: String = "AI Assistant Paused",
    val aiPausedMessage: String = "The assistant is temporarily offline for tuning. Please check back shortly.",
    val defaultAiProvider: String = "GPT_6_3",
    val allowMemberAiSwitch: Boolean = true,
    val aiAssistantName: String = "Creator Assistant",
    val aiWelcomeMessage: String = "Assalam-o-Alaikum! Ask me anything about AhsanTCr, club memberships, QR check-in, or nutrition.",
    val creatorAiKnowledge: String = "",
    val aiSystemPromptOverride: String = "You are a helpful, concise fitness and club assistant.",
    val groqModel: String = "openai/gpt-oss-20b",
    val groqApiKeyOverride: String = "",
    val openRouterModel: String = "openrouter/free",
    val openRouterApiKeyOverride: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val geminiApiKeyOverride: String = "",
    val dailyAiMessageLimit: Int = 12,
    val aiRateLimitSeconds: Int = 5,
    val aiMaxReplyTokens: Int = 400,
    val aiMaxPromptChars: Int = 2000,
    val aiHistoryMessagesLimit: Int = 2,
    val groqKeyDisabled: Boolean = false,
    val geminiKeyDisabled: Boolean = false,
    val openRouterKeyDisabled: Boolean = false,
    val trustedAppCertSha256: String = "",
    val blockAiOnTamperedSignature: Boolean = true,

    // Chat Moderation
    val maxChatEditMinutes: Int = 10,
    val blockedChatUserIds: List<String> = emptyList(),
    val clubChatReadOnlyMode: Boolean = false,
    val clubChatPinnedNotice: String = "",

    // Scheduled Sound Broadcast Push
    val broadcastId: String = "",
    val broadcastNotificationTitle: String = "GymSlot Club Announcement",
    val broadcastNotificationBody: String = "Check out the latest club updates and workout schedules!",
    val broadcastScheduleMs: Long = 0L,
    val broadcastChannelType: String = "CLUB",
    val broadcastSoundEnabled: Boolean = true,

    // Pro Upgrade Popup, Perks & Allowlist
    val proConfig: ProUpgradeConfig = ProUpgradeConfig(),
    val proMemberUserIds: List<String> = emptyList(),

    // One-Time Google-style Feature Spotlight / What's New Intro
    val featureIntro: FeatureIntroConfig = FeatureIntroConfig(),

    // Passwordless Developer Studio access when owner Gmail is verified
    val developerPasswordlessWhenVerified: Boolean = true,

    // Sync metadata
    val updatedByEmail: String = "",
    val updatedAtMs: Long = 0L
) {
    fun resolvedDefaultAiProvider(): String = when (defaultAiProvider.trim().uppercase()) {
        "GEMINI", "GEMINI_4" -> "GEMINI_4"
        "OPENROUTER", "SONNET_5_5" -> "SONNET_5_5"
        else -> "GPT_6_3"
    }

    fun isFullLockActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean =
        fullLockConfig.isActiveNow(nowMs)

    fun isBlurredConstructionActiveForRoute(
        route: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!blurredConstructionConfig.isActiveNow(nowMs)) return false
        val target = OverlayTargetScreen.fromRoute(route) ?: return false
        return blurredConstructionScreens.any { it.equals(target.id, ignoreCase = true) }
    }

    fun isOverlayActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean =
        isFullLockActiveNow(nowMs)

    fun isTickerActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!tickerEnabled || tickerText.isBlank()) return false
        if (tickerScheduleStartMs > 0L && nowMs < tickerScheduleStartMs) return false
        if (tickerScheduleEndMs > 0L && nowMs > tickerScheduleEndMs) return false
        return true
    }

    fun isUserGloballyChatBlocked(userId: String): Boolean =
        userId.isNotBlank() && userId in blockedChatUserIds

    fun isUserProMember(userId: String, isStudioUnlocked: Boolean = false): Boolean =
        isStudioUnlocked || (userId.isNotBlank() && userId in proMemberUserIds)

    fun shouldShowPromoBannerFor(
        placement: BannerPlacement,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!promoBannerEnabled) return false
        if (promoBannerScheduleStartMs > 0L && nowMs < promoBannerScheduleStartMs) return false
        if (promoBannerScheduleEndMs > 0L && nowMs > promoBannerScheduleEndMs) return false
        if (promoBannerTitle.isBlank() && promoBannerSubtitle.isBlank() && promoBannerImageUrl.isBlank()) {
            return false
        }
        return promoBannerPlacement == BannerPlacement.ALL.name ||
            promoBannerPlacement == placement.name
    }

    fun allPopups(): List<SinglePopupConfig> =
        listOf(donatePopup, tellUsPopup) + customPopups

    fun findPopupById(popupId: String?): SinglePopupConfig? {
        if (popupId.isNullOrBlank()) return null
        return allPopups().firstOrNull { it.id == popupId }
    }

    fun sanitizedAiName(): String {
        val clean = aiAssistantName.trim()
        return if (clean.isBlank() ||
            clean.equals("GymChal AI", ignoreCase = true) ||
            clean.equals("GymSlot AI", ignoreCase = true)
        ) {
            "Creator Assistant"
        } else {
            clean
        }
    }

    fun isProviderKeyDisabled(providerId: String): Boolean = when (providerId.trim().uppercase()) {
        "GROQ" -> groqKeyDisabled
        "GEMINI" -> geminiKeyDisabled
        "OPENROUTER" -> openRouterKeyDisabled
        else -> false
    }

    fun withProviderKeyRevoked(providerId: String, disabled: Boolean = true): RemoteControlConfig =
        when (providerId.trim().uppercase()) {
            "GROQ" -> copy(
                groqKeyDisabled = disabled,
                groqApiKeyOverride = if (disabled) "" else groqApiKeyOverride
            )
            "GEMINI" -> copy(
                geminiKeyDisabled = disabled,
                geminiApiKeyOverride = if (disabled) "" else geminiApiKeyOverride
            )
            "OPENROUTER" -> copy(
                openRouterKeyDisabled = disabled,
                openRouterApiKeyOverride = if (disabled) "" else openRouterApiKeyOverride
            )
            else -> this
        }

    fun toFirestoreMap(publisherEmail: String): Map<String, Any> = buildMap {
        put("forceUpdateEnabled", forceUpdateEnabled)
        put("minRequiredVersion", minRequiredVersion.trim())
        put("updateForceMessage", updateForceMessage.trim())
        put("fullLockConfig", fullLockConfig.toMap())
        put("blurredConstructionConfig", blurredConstructionConfig.toMap())
        put("blurredConstructionScreens", blurredConstructionScreens.distinct())
        put("tickerEnabled", tickerEnabled)
        put("tickerText", tickerText.trim())
        put("tickerScheduleStartMs", tickerScheduleStartMs)
        put("tickerScheduleEndMs", tickerScheduleEndMs)
        put("tickerAccentHex", tickerAccentHex.trim())
        put("promoBannerEnabled", promoBannerEnabled)
        put("promoBannerTitle", promoBannerTitle.trim())
        put("promoBannerSubtitle", promoBannerSubtitle.trim())
        put("promoBannerCtaLabel", promoBannerCtaLabel.trim())
        put("promoBannerActionUrl", promoBannerActionUrl.trim())
        put("promoBannerPlacement", promoBannerPlacement)
        put("promoBannerAccentHex", promoBannerAccentHex.trim())
        put("promoBannerImageUrl", promoBannerImageUrl.trim())
        put("promoBannerScheduleStartMs", promoBannerScheduleStartMs)
        put("promoBannerScheduleEndMs", promoBannerScheduleEndMs)
        put("homeHeroGreetingOverride", homeHeroGreetingOverride.trim())
        put("homeHeroBadgeOverride", homeHeroBadgeOverride.trim())
        put("homeHideWeeklyRhythm", homeHideWeeklyRhythm)
        put("homeHideClubSpotlight", homeHideClubSpotlight)
        put("homeBannerOverride", homeBannerOverride.toMap())
        put("leaderboardOverride", leaderboardOverride.toMap())
        put("chatLoungeOverride", chatLoungeOverride.toMap())
        put("nutritionOverride", nutritionOverride.toMap())
        put("qrOverride", qrOverride.toMap())
        put("membershipOverride", membershipOverride.toMap())
        put("profileOverride", profileOverride.toMap())
        put("themeAccentPreset", themeAccentPreset)
        put("customAccentHex", customAccentHex.trim())
        put("featurePopupsEnabled", featurePopupsEnabled)
        put("donatePopup", donatePopup.toMap())
        put("tellUsPopup", tellUsPopup.toMap())
        put("customPopups", customPopups.map { it.toMap() })
        put("featureChatEnabled", featureChatEnabled)
        put("featureQrCheckInEnabled", featureQrCheckInEnabled)
        put("featureLeaderboardEnabled", featureLeaderboardEnabled)
        put("featureNutritionEnabled", featureNutritionEnabled)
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
        put("aiAssistantEnabled", aiAssistantEnabled)
        put("aiPausedTitle", aiPausedTitle.trim().ifBlank { "AI Assistant Paused" })
        put("aiPausedMessage", aiPausedMessage.trim())
        put("defaultAiProvider", resolvedDefaultAiProvider())
        put("allowMemberAiSwitch", allowMemberAiSwitch)
        put("aiAssistantName", sanitizedAiName())
        put("aiWelcomeMessage", aiWelcomeMessage.trim())
        put("creatorAiKnowledge", creatorAiKnowledge.trim())
        put("aiSystemPromptOverride", aiSystemPromptOverride.trim())
        put("groqModel", groqModel.trim().ifBlank { "openai/gpt-oss-20b" })
        put("groqApiKeyOverride", groqApiKeyOverride.trim())
        put("openRouterModel", openRouterModel.trim().ifBlank { "openrouter/free" })
        put("openRouterApiKeyOverride", openRouterApiKeyOverride.trim())
        put("geminiModel", geminiModel.trim().ifBlank { "gemini-2.5-flash" })
        put("geminiApiKeyOverride", geminiApiKeyOverride.trim())
        put("dailyAiMessageLimit", dailyAiMessageLimit.coerceIn(1, 500))
        put("aiRateLimitSeconds", aiRateLimitSeconds.coerceIn(1, 60))
        put("aiMaxReplyTokens", aiMaxReplyTokens.coerceIn(100, 4096))
        put("aiMaxPromptChars", aiMaxPromptChars.coerceIn(250, 8000))
        put("aiHistoryMessagesLimit", aiHistoryMessagesLimit.coerceIn(0, 12))
        put("groqKeyDisabled", groqKeyDisabled)
        put("geminiKeyDisabled", geminiKeyDisabled)
        put("openRouterKeyDisabled", openRouterKeyDisabled)
        put("trustedAppCertSha256", trustedAppCertSha256.trim())
        put("blockAiOnTamperedSignature", blockAiOnTamperedSignature)
        put("maxChatEditMinutes", maxChatEditMinutes.coerceIn(1, 120))
        put("blockedChatUserIds", blockedChatUserIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(200))
        put("clubChatReadOnlyMode", clubChatReadOnlyMode)
        put("clubChatPinnedNotice", clubChatPinnedNotice.trim())
        put("broadcastId", broadcastId.trim())
        put("broadcastNotificationTitle", broadcastNotificationTitle.trim())
        put("broadcastNotificationBody", broadcastNotificationBody.trim())
        put("broadcastScheduleMs", broadcastScheduleMs)
        put("broadcastChannelType", broadcastChannelType)
        put("broadcastSoundEnabled", broadcastSoundEnabled)
        put("proConfig", proConfig.toMap())
        put("proMemberUserIds", proMemberUserIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(500))
        put("featureIntro", featureIntro.toMap())
        put("developerPasswordlessWhenVerified", developerPasswordlessWhenVerified)
        put("updatedByEmail", publisherEmail)
        put("updatedAtMs", System.currentTimeMillis())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        /**
         * Clean zeroed factory baseline restoring GymChal to normal without popups, locks,
         * screen blurs, feature pauses, banners, or overrides.
         */
        fun factoryNormalDefaults(): RemoteControlConfig {
            val base = RemoteControlConfig()
            return base.copy(
                featurePopupsEnabled = false,
                donatePopup = base.donatePopup.copy(enabled = false),
                tellUsPopup = base.tellUsPopup.copy(enabled = false),
                customPopups = emptyList(),
                proConfig = ProUpgradeConfig(
                    enabled = false,
                    enabledTriggerKeys = emptyList(),
                    paymentProofFollowUpEnabled = false
                ),
                proMemberUserIds = emptyList(),
                featureIntro = FeatureIntroConfig(enabled = false)
            )
        }

        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>?): RemoteControlConfig {
            if (map == null) return RemoteControlConfig()
            val defaults = RemoteControlConfig()
            val updatedAtServer = (map["updatedAt"] as? Timestamp)?.toDate()?.time
            val updatedAtMs = (map["updatedAtMs"] as? Number)?.toLong() ?: updatedAtServer ?: 0L
            val parsedBlockedChatIds = (map["blockedChatUserIds"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { uid -> uid.isNotBlank() } }
                ?.distinct()
                .orEmpty()
            val parsedProMemberIds = (map["proMemberUserIds"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { uid -> uid.isNotBlank() } }
                ?.distinct()
                .orEmpty()

            // Legacy migration for overlayMode -> independent fullLockConfig / blurredConstructionConfig
            val legacyOverlayMode = (map["overlayMode"] as? String).orEmpty()
            val legacyTitle = (map["overlayTitle"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.fullLockConfig.title
            val legacyMsg = (map["overlayMessage"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.fullLockConfig.message
            val legacyLabel = (map["overlayButtonLabel"] as? String)?.takeIf { it.isNotBlank() } ?: "Contact on WhatsApp"
            val legacyStart = (map["overlayScheduleStartMs"] as? Number)?.toLong() ?: 0L
            val legacyEnd = (map["overlayScheduleEndMs"] as? Number)?.toLong() ?: 0L
            val legacyWa = (map["showWhatsAppOnLock"] as? Boolean) ?: true

            val fullLock = OverlayLayerConfig.fromMap(
                map = map["fullLockConfig"] as? Map<String, Any?>,
                default = defaults.fullLockConfig.copy(
                    enabled = legacyOverlayMode == "FULL_LOCK",
                    title = legacyTitle,
                    message = legacyMsg,
                    scheduleStartMs = legacyStart,
                    scheduleEndMs = legacyEnd,
                    showWhatsAppButton = legacyWa,
                    whatsAppLabel = legacyLabel
                )
            )
            val blurredConstruction = OverlayLayerConfig.fromMap(
                map = map["blurredConstructionConfig"] as? Map<String, Any?>,
                default = defaults.blurredConstructionConfig.copy(
                    enabled = legacyOverlayMode == "CONSTRUCTION_BLUR",
                    title = if (legacyOverlayMode == "CONSTRUCTION_BLUR") legacyTitle else defaults.blurredConstructionConfig.title,
                    message = if (legacyOverlayMode == "CONSTRUCTION_BLUR") legacyMsg else defaults.blurredConstructionConfig.message,
                    scheduleStartMs = if (legacyOverlayMode == "CONSTRUCTION_BLUR") legacyStart else 0L,
                    scheduleEndMs = if (legacyOverlayMode == "CONSTRUCTION_BLUR") legacyEnd else 0L,
                    showWhatsAppButton = legacyWa,
                    whatsAppLabel = legacyLabel
                )
            )
            val parsedBlurredScreens = (map["blurredConstructionScreens"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.uppercase()?.takeIf { id -> id.isNotBlank() } }
                ?.distinct()
                ?: if (legacyOverlayMode == "CONSTRUCTION_BLUR") {
                    OverlayTargetScreen.entries.map { it.id }
                } else {
                    emptyList()
                }

            // Legacy migration for popupMode & show*InPopup
            val legacyPopupMode = (map["popupMode"] as? String).orEmpty()
            val legacyShowJazz = (map["showJazzCashInPopup"] as? Boolean)
            val legacyShowEasy = (map["showEasyPaisaInPopup"] as? Boolean)
            val legacyShowUpi = (map["showUpiInPopup"] as? Boolean)
            val legacyShowSupport = (map["showSupportLinkInPopup"] as? Boolean)
            val legacyShowWa = (map["showWhatsAppInPopup"] as? Boolean)

            val parsedDonate = SinglePopupConfig.fromMap(
                map = map["donatePopup"] as? Map<String, Any?>,
                default = defaults.donatePopup.copy(
                    showJazzCash = legacyShowJazz ?: defaults.donatePopup.showJazzCash,
                    showEasyPaisa = legacyShowEasy ?: defaults.donatePopup.showEasyPaisa,
                    showUpi = legacyShowUpi ?: defaults.donatePopup.showUpi,
                    showSupportLink = legacyShowSupport ?: defaults.donatePopup.showSupportLink,
                    showWhatsApp = legacyShowWa ?: defaults.donatePopup.showWhatsApp
                )
            ).let { p ->
                val enabled = when (legacyPopupMode) {
                    "OFF", "TELL_US_ONLY" -> if ((map["donatePopup"] as? Map<*, *>)?.containsKey("enabled") == true) p.enabled else false
                    else -> p.enabled
                }
                p.copy(id = "donate", enabled = enabled)
            }

            val parsedTellUs = SinglePopupConfig.fromMap(
                map = map["tellUsPopup"] as? Map<String, Any?>,
                default = defaults.tellUsPopup.copy(
                    showWhatsApp = legacyShowWa ?: defaults.tellUsPopup.showWhatsApp
                )
            ).let { p ->
                val enabled = when (legacyPopupMode) {
                    "OFF", "DONATE_ONLY" -> if ((map["tellUsPopup"] as? Map<*, *>)?.containsKey("enabled") == true) p.enabled else false
                    else -> p.enabled
                }
                p.copy(id = "tell_us", enabled = enabled)
            }

            val parsedCustomPopups = (map["customPopups"] as? List<*>)
                ?.mapIndexedNotNull { idx, item ->
                    val m = item as? Map<String, Any?> ?: return@mapIndexedNotNull null
                    SinglePopupConfig.fromMap(
                        map = m,
                        default = SinglePopupConfig(id = "custom_${idx + 1}")
                    )
                }.orEmpty()

            val rawAiName = (map["aiAssistantName"] as? String).orEmpty().trim()
            val cleanAiName = if (rawAiName.isBlank() ||
                rawAiName.equals("GymChal AI", ignoreCase = true) ||
                rawAiName.equals("GymSlot AI", ignoreCase = true)
            ) {
                defaults.aiAssistantName
            } else {
                rawAiName
            }

            return RemoteControlConfig(
                forceUpdateEnabled = (map["forceUpdateEnabled"] as? Boolean) ?: defaults.forceUpdateEnabled,
                minRequiredVersion = (map["minRequiredVersion"] as? String).orEmpty(),
                updateForceMessage = (map["updateForceMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.updateForceMessage,
                fullLockConfig = fullLock,
                blurredConstructionConfig = blurredConstruction,
                blurredConstructionScreens = parsedBlurredScreens,
                tickerEnabled = (map["tickerEnabled"] as? Boolean) ?: defaults.tickerEnabled,
                tickerText = (map["tickerText"] as? String).orEmpty(),
                tickerScheduleStartMs = (map["tickerScheduleStartMs"] as? Number)?.toLong() ?: 0L,
                tickerScheduleEndMs = (map["tickerScheduleEndMs"] as? Number)?.toLong() ?: 0L,
                tickerAccentHex = (map["tickerAccentHex"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.tickerAccentHex,
                promoBannerEnabled = (map["promoBannerEnabled"] as? Boolean) ?: defaults.promoBannerEnabled,
                promoBannerTitle = (map["promoBannerTitle"] as? String).orEmpty(),
                promoBannerSubtitle = (map["promoBannerSubtitle"] as? String).orEmpty(),
                promoBannerCtaLabel = (map["promoBannerCtaLabel"] as? String).orEmpty(),
                promoBannerActionUrl = (map["promoBannerActionUrl"] as? String).orEmpty(),
                promoBannerPlacement = (map["promoBannerPlacement"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.promoBannerPlacement,
                promoBannerAccentHex = (map["promoBannerAccentHex"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.promoBannerAccentHex,
                promoBannerImageUrl = (map["promoBannerImageUrl"] as? String).orEmpty(),
                promoBannerScheduleStartMs = (map["promoBannerScheduleStartMs"] as? Number)?.toLong() ?: 0L,
                promoBannerScheduleEndMs = (map["promoBannerScheduleEndMs"] as? Number)?.toLong() ?: 0L,
                homeHeroGreetingOverride = (map["homeHeroGreetingOverride"] as? String).orEmpty(),
                homeHeroBadgeOverride = (map["homeHeroBadgeOverride"] as? String).orEmpty(),
                homeHideWeeklyRhythm = (map["homeHideWeeklyRhythm"] as? Boolean) ?: false,
                homeHideClubSpotlight = (map["homeHideClubSpotlight"] as? Boolean) ?: false,
                homeBannerOverride = ScreenOverrideConfig.fromMap(map["homeBannerOverride"] as? Map<String, Any?>),
                leaderboardOverride = ScreenOverrideConfig.fromMap(
                    map["leaderboardOverride"] as? Map<String, Any?>,
                    fallbackText = (map["leaderboardHeaderOverride"] as? String).orEmpty()
                ),
                chatLoungeOverride = ScreenOverrideConfig.fromMap(
                    map["chatLoungeOverride"] as? Map<String, Any?>,
                    fallbackText = (map["chatLoungeNoticeOverride"] as? String).orEmpty()
                ),
                nutritionOverride = ScreenOverrideConfig.fromMap(
                    map["nutritionOverride"] as? Map<String, Any?>,
                    fallbackText = (map["nutritionTipOverride"] as? String).orEmpty()
                ),
                qrOverride = ScreenOverrideConfig.fromMap(
                    map["qrOverride"] as? Map<String, Any?>,
                    fallbackText = (map["qrScreenSubtitleOverride"] as? String).orEmpty()
                ),
                membershipOverride = ScreenOverrideConfig.fromMap(
                    map["membershipOverride"] as? Map<String, Any?>,
                    fallbackText = (map["membershipNoticeOverride"] as? String).orEmpty()
                ),
                profileOverride = ScreenOverrideConfig.fromMap(
                    map["profileOverride"] as? Map<String, Any?>,
                    fallbackText = (map["profileNoticeOverride"] as? String).orEmpty()
                ),
                themeAccentPreset = (map["themeAccentPreset"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.themeAccentPreset,
                customAccentHex = (map["customAccentHex"] as? String).orEmpty(),
                featurePopupsEnabled = (map["featurePopupsEnabled"] as? Boolean) ?: (legacyPopupMode != "OFF"),
                donatePopup = parsedDonate,
                tellUsPopup = parsedTellUs,
                customPopups = parsedCustomPopups,
                featureChatEnabled = (map["featureChatEnabled"] as? Boolean) ?: true,
                featureQrCheckInEnabled = (map["featureQrCheckInEnabled"] as? Boolean) ?: true,
                featureLeaderboardEnabled = (map["featureLeaderboardEnabled"] as? Boolean) ?: true,
                featureNutritionEnabled = (map["featureNutritionEnabled"] as? Boolean) ?: true,
                featureUpdatesEnabled = (map["featureUpdatesEnabled"] as? Boolean) ?: true,
                creatorName = (map["creatorName"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.creatorName,
                creatorHandle = (map["creatorHandle"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.creatorHandle,
                creatorTagline = (map["creatorTagline"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.creatorTagline,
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
                qrRefreshSeconds = (map["qrRefreshSeconds"] as? Number)?.toInt()?.coerceIn(5, 120) ?: defaults.qrRefreshSeconds,
                aiAssistantEnabled = (map["aiAssistantEnabled"] as? Boolean) ?: defaults.aiAssistantEnabled,
                aiPausedTitle = (map["aiPausedTitle"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiPausedTitle,
                aiPausedMessage = (map["aiPausedMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiPausedMessage,
                defaultAiProvider = when ((map["defaultAiProvider"] as? String)?.trim()?.uppercase()) {
                    "GROQ", "GPT_6_3" -> "GPT_6_3"
                    "OPENROUTER", "SONNET_5_5" -> "SONNET_5_5"
                    "GEMINI", "GEMINI_4" -> "GEMINI_4"
                    else -> defaults.defaultAiProvider
                },
                allowMemberAiSwitch = (map["allowMemberAiSwitch"] as? Boolean) ?: defaults.allowMemberAiSwitch,
                aiAssistantName = cleanAiName,
                aiWelcomeMessage = (map["aiWelcomeMessage"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiWelcomeMessage,
                creatorAiKnowledge = (map["creatorAiKnowledge"] as? String).orEmpty(),
                aiSystemPromptOverride = (map["aiSystemPromptOverride"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.aiSystemPromptOverride,
                groqModel = (map["groqModel"] as? String)?.takeIf { it.isNotBlank() } ?: defaults.groqModel,
                groqApiKeyOverride = (map["groqApiKeyOverride"] as? String).orEmpty(),
                openRouterModel = (map["openRouterModel"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.openRouterModel,
                openRouterApiKeyOverride = (map["openRouterApiKeyOverride"] as? String).orEmpty(),
                geminiModel = (map["geminiModel"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.geminiModel,
                geminiApiKeyOverride = (map["geminiApiKeyOverride"] as? String).orEmpty(),
                dailyAiMessageLimit = (map["dailyAiMessageLimit"] as? Number)?.toInt()?.coerceIn(1, 500)
                    ?: defaults.dailyAiMessageLimit,
                aiRateLimitSeconds = (map["aiRateLimitSeconds"] as? Number)?.toInt()?.coerceIn(1, 60)
                    ?: defaults.aiRateLimitSeconds,
                aiMaxReplyTokens = (map["aiMaxReplyTokens"] as? Number)?.toInt()?.coerceIn(100, 4096)
                    ?: defaults.aiMaxReplyTokens,
                aiMaxPromptChars = (map["aiMaxPromptChars"] as? Number)?.toInt()?.coerceIn(250, 8000)
                    ?: defaults.aiMaxPromptChars,
                aiHistoryMessagesLimit = (map["aiHistoryMessagesLimit"] as? Number)?.toInt()?.coerceIn(0, 12)
                    ?: defaults.aiHistoryMessagesLimit,
                groqKeyDisabled = (map["groqKeyDisabled"] as? Boolean) ?: defaults.groqKeyDisabled,
                geminiKeyDisabled = (map["geminiKeyDisabled"] as? Boolean) ?: defaults.geminiKeyDisabled,
                openRouterKeyDisabled = (map["openRouterKeyDisabled"] as? Boolean) ?: defaults.openRouterKeyDisabled,
                trustedAppCertSha256 = (map["trustedAppCertSha256"] as? String).orEmpty(),
                blockAiOnTamperedSignature = (map["blockAiOnTamperedSignature"] as? Boolean)
                    ?: defaults.blockAiOnTamperedSignature,
                maxChatEditMinutes = (map["maxChatEditMinutes"] as? Number)?.toInt()?.coerceIn(1, 120)
                    ?: defaults.maxChatEditMinutes,
                blockedChatUserIds = parsedBlockedChatIds,
                clubChatReadOnlyMode = (map["clubChatReadOnlyMode"] as? Boolean) ?: false,
                clubChatPinnedNotice = (map["clubChatPinnedNotice"] as? String).orEmpty(),
                broadcastId = (map["broadcastId"] as? String).orEmpty(),
                broadcastNotificationTitle = (map["broadcastNotificationTitle"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.broadcastNotificationTitle,
                broadcastNotificationBody = (map["broadcastNotificationBody"] as? String)?.takeIf { it.isNotBlank() }
                    ?: defaults.broadcastNotificationBody,
                broadcastScheduleMs = (map["broadcastScheduleMs"] as? Number)?.toLong() ?: 0L,
                broadcastChannelType = (map["broadcastChannelType"] as? String)?.takeIf {
                    it == "CLUB" || it == "REMINDERS"
                } ?: defaults.broadcastChannelType,
                broadcastSoundEnabled = (map["broadcastSoundEnabled"] as? Boolean) ?: defaults.broadcastSoundEnabled,
                proConfig = ProUpgradeConfig.fromMap(map["proConfig"] as? Map<String, Any?>),
                proMemberUserIds = parsedProMemberIds,
                featureIntro = FeatureIntroConfig.fromMap(map["featureIntro"] as? Map<String, Any?>),
                developerPasswordlessWhenVerified = (map["developerPasswordlessWhenVerified"] as? Boolean)
                    ?: defaults.developerPasswordlessWhenVerified,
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
    val activeTimedPopupId: String? = null,
    val isTimedPopupPreviewFromStudio: Boolean = false,
    val popupShownThisSession: Boolean = false,
    val activeProUpgradeRequest: ProUpgradeRequest? = null,
    val isFeatureIntroPreviewActive: Boolean = false,
    val isPaymentProofPreviewActive: Boolean = false
) {
    val effectiveConfig: RemoteControlConfig
        get() = localPreviewConfig ?: liveConfig

    val isPreviewingLocally: Boolean
        get() = localPreviewConfig != null

    val activeTimedPopup: SinglePopupConfig?
        get() = effectiveConfig.findPopupById(activeTimedPopupId)

    fun isProActiveForUser(userId: String): Boolean =
        effectiveConfig.isUserProMember(userId, isPinUnlockedSession)
}
