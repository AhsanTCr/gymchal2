package com.example.remote

import com.example.navigation.AppRoutes
import java.util.UUID

/**
 * Screens that can be targeted independently by Blurred Construction overlays
 * or per-screen scheduled notice + optional banner image overrides.
 */
enum class OverlayTargetScreen(
    val id: String,
    val label: String,
    val route: String
) {
    HOME("HOME", "Home", AppRoutes.ROUTE_MEMBER_HOME),
    LEADERBOARD("LEADERBOARD", "Ranks", AppRoutes.ROUTE_LEADERBOARD),
    CHAT("CHAT", "Chats", AppRoutes.ROUTE_MEMBER_CHAT),
    GOALS("GOALS", "Goals", AppRoutes.ROUTE_DAILY_GOALS),
    QR("QR", "QR Check-In", AppRoutes.ROUTE_QR_ATTENDANCE),
    MEMBERSHIP("MEMBERSHIP", "Membership", AppRoutes.ROUTE_MY_MEMBERSHIP),
    PROFILE("PROFILE", "Profile", AppRoutes.ROUTE_MEMBER_PROFILE),
    AI("AI", "Ask AI", AppRoutes.ROUTE_CREATOR_AI);

    companion object {
        fun fromRoute(route: String?): OverlayTargetScreen? {
            if (route.isNullOrBlank()) return null
            if (route == AppRoutes.ROUTE_CLUB_LOUNGE_ROOM || route == AppRoutes.ROUTE_DIRECT_CHAT_ROOM) {
                return CHAT
            }
            return entries.firstOrNull { it.route == route }
        }

        fun fromId(id: String?): OverlayTargetScreen? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

enum class OverlayLinkType(val label: String, val defaultButtonText: String) {
    WHATSAPP("WhatsApp", "Contact on WhatsApp"),
    GITHUB("GitHub", "GitHub"),
    INSTAGRAM("Instagram", "Instagram"),
    CUSTOM("Custom Link", "Open Link");

    companion object {
        fun fromName(raw: String?): OverlayLinkType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CUSTOM
    }
}

data class OverlayLinkButton(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: OverlayLinkType = OverlayLinkType.CUSTOM,
    val label: String = "",
    val url: String = "",
    val enabled: Boolean = true
) {
    fun resolvedLabel(): String =
        label.trim().ifBlank { type.defaultButtonText }

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "type" to type.name,
        "label" to label.trim(),
        "url" to url.trim(),
        "enabled" to enabled
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): OverlayLinkButton? {
            if (map == null) return null
            val url = (map["url"] as? String).orEmpty().trim()
            val label = (map["label"] as? String).orEmpty().trim()
            val type = OverlayLinkType.fromName(map["type"] as? String)
            if (url.isBlank() && type != OverlayLinkType.WHATSAPP) return null
            return OverlayLinkButton(
                id = (map["id"] as? String)?.takeIf { it.isNotBlank() }
                    ?: UUID.randomUUID().toString().take(8),
                type = type,
                label = label,
                url = url,
                enabled = (map["enabled"] as? Boolean) ?: true
            )
        }
    }
}

/**
 * Independent configuration for Full-Screen Lock or Blurred Construction overlays.
 */
data class OverlayLayerConfig(
    val enabled: Boolean = false,
    val title: String = "Scheduled Maintenance",
    val message: String = "We are upgrading GymSlot servers right now. Please check back shortly.",
    val accentHex: String = "#0EA5E9",
    val scheduleStartMs: Long = 0L,
    val scheduleEndMs: Long = 0L,
    val showWhatsAppButton: Boolean = true,
    val whatsAppLabel: String = "Contact on WhatsApp",
    val links: List<OverlayLinkButton> = emptyList()
) {
    fun isActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!enabled) return false
        if (scheduleStartMs > 0L && nowMs < scheduleStartMs) return false
        if (scheduleEndMs > 0L && nowMs > scheduleEndMs) return false
        return true
    }

    fun toMap(): Map<String, Any> = mapOf(
        "enabled" to enabled,
        "title" to title.trim(),
        "message" to message.trim(),
        "accentHex" to accentHex.trim(),
        "scheduleStartMs" to scheduleStartMs,
        "scheduleEndMs" to scheduleEndMs,
        "showWhatsAppButton" to showWhatsAppButton,
        "whatsAppLabel" to whatsAppLabel.trim(),
        "links" to links.map { it.toMap() }
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>?, default: OverlayLayerConfig): OverlayLayerConfig {
            if (map == null) return default
            val parsedLinks = (map["links"] as? List<*>)
                ?.mapNotNull { OverlayLinkButton.fromMap(it as? Map<String, Any?>) }
                ?: default.links
            return OverlayLayerConfig(
                enabled = (map["enabled"] as? Boolean) ?: default.enabled,
                title = (map["title"] as? String) ?: default.title,
                message = (map["message"] as? String) ?: default.message,
                accentHex = (map["accentHex"] as? String)?.takeIf { it.isNotBlank() } ?: default.accentHex,
                scheduleStartMs = (map["scheduleStartMs"] as? Number)?.toLong() ?: default.scheduleStartMs,
                scheduleEndMs = (map["scheduleEndMs"] as? Number)?.toLong() ?: default.scheduleEndMs,
                showWhatsAppButton = (map["showWhatsAppButton"] as? Boolean) ?: default.showWhatsAppButton,
                whatsAppLabel = (map["whatsAppLabel"] as? String) ?: default.whatsAppLabel,
                links = parsedLinks
            )
        }
    }
}

/**
 * Optional scheduled text + optional remote image override for an individual screen.
 * When `imageUrl` is blank, UI must render zero image placeholder trace.
 */
data class ScreenOverrideConfig(
    val text: String = "",
    val imageUrl: String = "",
    val scheduleStartMs: Long = 0L,
    val scheduleEndMs: Long = 0L
) {
    fun isScheduleActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (scheduleStartMs > 0L && nowMs < scheduleStartMs) return false
        if (scheduleEndMs > 0L && nowMs > scheduleEndMs) return false
        return true
    }

    fun resolvedText(nowMs: Long = System.currentTimeMillis()): String =
        if (isScheduleActive(nowMs)) text.trim() else ""

    fun resolvedImageUrl(nowMs: Long = System.currentTimeMillis()): String =
        if (isScheduleActive(nowMs)) imageUrl.trim() else ""

    fun toMap(): Map<String, Any> = mapOf(
        "text" to text.trim(),
        "imageUrl" to imageUrl.trim(),
        "scheduleStartMs" to scheduleStartMs,
        "scheduleEndMs" to scheduleEndMs
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?, fallbackText: String = ""): ScreenOverrideConfig {
            if (map == null) return ScreenOverrideConfig(text = fallbackText)
            return ScreenOverrideConfig(
                text = (map["text"] as? String) ?: fallbackText,
                imageUrl = (map["imageUrl"] as? String).orEmpty(),
                scheduleStartMs = (map["scheduleStartMs"] as? Number)?.toLong() ?: 0L,
                scheduleEndMs = (map["scheduleEndMs"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}

enum class StudioAccentPreset(val label: String, val hex: String) {
    DEFAULT("Theme Default", ""),
    STUDIO_BLUE("Studio Blue", "#3B82F6"),
    CYAN_PULSE("Cyan Pulse", "#0EA5E9"),
    EMERALD_VOLT("Emerald Volt", "#10B981"),
    AMBER_GOLD("Amber Gold", "#F59E0B"),
    CRIMSON_PRO("Crimson Pro", "#EF4444"),
    VIOLET_ARC("Violet Arc", "#8B5CF6"),
    CUSTOM("Custom Hex", "")
}

enum class BannerPlacement(val label: String) {
    HOME("Home Screen"),
    CHAT("Chat Hub"),
    PROFILE("Profile Screen"),
    ALL("All Major Screens")
}

data class SinglePopupConfig(
    val id: String = "custom_${UUID.randomUUID().toString().take(6)}",
    val enabled: Boolean = true,
    val showHeaderRow: Boolean = true,
    val eyebrowLabel: String = "",
    val title: String = "",
    val message: String = "",
    val primaryButtonLabel: String = "",
    val primaryButtonUrl: String = "",
    val secondaryButtonLabel: String = "",
    val secondaryButtonUrl: String = "",
    val dismissButtonLabel: String = "",
    val whatsAppPrefillMessage: String = "",
    val extraLinks: List<OverlayLinkButton> = emptyList(),
    val accentHex: String = "",
    val delaySeconds: Int = 10,
    val closeUnlockSeconds: Int = 5,
    val dismissOnOutsideTap: Boolean = false,
    val cooldownHours: Int = 24,
    val maxImpressions: Int = 50,
    val campaignVersion: Int = 1,
    val scheduleStartMs: Long = 0L,
    val scheduleEndMs: Long = 0L,
    // Picture popup support
    val imageUrl: String = "",
    val showTextWithImage: Boolean = true,
    val imageOnlyNoButtons: Boolean = false,
    // Per-popup payment & contact slots
    val showJazzCash: Boolean = false,
    val showEasyPaisa: Boolean = false,
    val showUpi: Boolean = false,
    val showWhatsApp: Boolean = true,
    val showSupportLink: Boolean = false
) {
    fun isScheduleActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!enabled) return false
        if (scheduleStartMs > 0L && nowMs < scheduleStartMs) return false
        if (scheduleEndMs > 0L && nowMs > scheduleEndMs) return false
        val hasVisual = title.isNotBlank() || message.isNotBlank() || imageUrl.isNotBlank()
        return hasVisual
    }

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "enabled" to enabled,
        "showHeaderRow" to showHeaderRow,
        "eyebrowLabel" to eyebrowLabel.trim(),
        "title" to title.trim(),
        "message" to message.trim(),
        "primaryButtonLabel" to primaryButtonLabel.trim(),
        "primaryButtonUrl" to primaryButtonUrl.trim(),
        "secondaryButtonLabel" to secondaryButtonLabel.trim(),
        "secondaryButtonUrl" to secondaryButtonUrl.trim(),
        "dismissButtonLabel" to dismissButtonLabel.trim(),
        "whatsAppPrefillMessage" to whatsAppPrefillMessage.trim(),
        "extraLinks" to extraLinks.map { it.toMap() },
        "accentHex" to accentHex.trim(),
        "delaySeconds" to delaySeconds.coerceIn(0, 120),
        "closeUnlockSeconds" to closeUnlockSeconds.coerceIn(0, 30),
        "dismissOnOutsideTap" to dismissOnOutsideTap,
        "cooldownHours" to cooldownHours.coerceIn(0, 720),
        "maxImpressions" to maxImpressions.coerceIn(0, 1000),
        "campaignVersion" to campaignVersion.coerceAtLeast(1),
        "scheduleStartMs" to scheduleStartMs,
        "scheduleEndMs" to scheduleEndMs,
        "imageUrl" to imageUrl.trim(),
        "showTextWithImage" to showTextWithImage,
        "imageOnlyNoButtons" to imageOnlyNoButtons,
        "showJazzCash" to showJazzCash,
        "showEasyPaisa" to showEasyPaisa,
        "showUpi" to showUpi,
        "showWhatsApp" to showWhatsApp,
        "showSupportLink" to showSupportLink
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>?, default: SinglePopupConfig): SinglePopupConfig {
            if (map == null) return default
            val parsedExtraLinks = (map["extraLinks"] as? List<*>)
                ?.mapNotNull { OverlayLinkButton.fromMap(it as? Map<String, Any?>) }
                ?: default.extraLinks
            return SinglePopupConfig(
                id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: default.id,
                enabled = (map["enabled"] as? Boolean) ?: default.enabled,
                showHeaderRow = (map["showHeaderRow"] as? Boolean) ?: default.showHeaderRow,
                eyebrowLabel = (map["eyebrowLabel"] as? String) ?: default.eyebrowLabel,
                title = (map["title"] as? String) ?: default.title,
                message = (map["message"] as? String) ?: default.message,
                primaryButtonLabel = (map["primaryButtonLabel"] as? String) ?: default.primaryButtonLabel,
                primaryButtonUrl = (map["primaryButtonUrl"] as? String) ?: default.primaryButtonUrl,
                secondaryButtonLabel = (map["secondaryButtonLabel"] as? String) ?: default.secondaryButtonLabel,
                secondaryButtonUrl = (map["secondaryButtonUrl"] as? String) ?: default.secondaryButtonUrl,
                dismissButtonLabel = (map["dismissButtonLabel"] as? String) ?: default.dismissButtonLabel,
                whatsAppPrefillMessage = (map["whatsAppPrefillMessage"] as? String) ?: default.whatsAppPrefillMessage,
                extraLinks = parsedExtraLinks,
                accentHex = (map["accentHex"] as? String) ?: default.accentHex,
                delaySeconds = (map["delaySeconds"] as? Number)?.toInt()?.coerceIn(0, 120)
                    ?: default.delaySeconds,
                closeUnlockSeconds = (map["closeUnlockSeconds"] as? Number)?.toInt()?.coerceIn(0, 30)
                    ?: default.closeUnlockSeconds,
                dismissOnOutsideTap = (map["dismissOnOutsideTap"] as? Boolean) ?: default.dismissOnOutsideTap,
                cooldownHours = (map["cooldownHours"] as? Number)?.toInt()?.coerceIn(0, 720)
                    ?: default.cooldownHours,
                maxImpressions = (map["maxImpressions"] as? Number)?.toInt()?.coerceIn(0, 1000)
                    ?: default.maxImpressions,
                campaignVersion = (map["campaignVersion"] as? Number)?.toInt()?.coerceAtLeast(1)
                    ?: default.campaignVersion,
                scheduleStartMs = (map["scheduleStartMs"] as? Number)?.toLong() ?: default.scheduleStartMs,
                scheduleEndMs = (map["scheduleEndMs"] as? Number)?.toLong() ?: default.scheduleEndMs,
                imageUrl = (map["imageUrl"] as? String) ?: default.imageUrl,
                showTextWithImage = (map["showTextWithImage"] as? Boolean) ?: default.showTextWithImage,
                imageOnlyNoButtons = (map["imageOnlyNoButtons"] as? Boolean) ?: default.imageOnlyNoButtons,
                showJazzCash = (map["showJazzCash"] as? Boolean) ?: default.showJazzCash,
                showEasyPaisa = (map["showEasyPaisa"] as? Boolean) ?: default.showEasyPaisa,
                showUpi = (map["showUpi"] as? Boolean) ?: default.showUpi,
                showWhatsApp = (map["showWhatsApp"] as? Boolean) ?: default.showWhatsApp,
                showSupportLink = (map["showSupportLink"] as? Boolean) ?: default.showSupportLink
            )
        }
    }
}
