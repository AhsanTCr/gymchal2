package com.example.remote

import com.example.navigation.AppRoutes

enum class FeatureIntroTarget(
    val id: String,
    val label: String,
    val route: String?,
    val bottomTabRoute: String?
) {
    NONE("NONE", "Home", null, null),
    AI("AI", "Ask AI", AppRoutes.ROUTE_CREATOR_AI, AppRoutes.ROUTE_MEMBER_CHAT),
    CHAT("CHAT", "Chats & Stories", AppRoutes.ROUTE_MEMBER_CHAT, AppRoutes.ROUTE_MEMBER_CHAT),
    LEADERBOARD("LEADERBOARD", "Ranks", AppRoutes.ROUTE_LEADERBOARD, AppRoutes.ROUTE_LEADERBOARD),
    GOALS("GOALS", "Goals", AppRoutes.ROUTE_DAILY_GOALS, AppRoutes.ROUTE_DAILY_GOALS),
    QR("QR", "QR Check-In", AppRoutes.ROUTE_QR_ATTENDANCE, null),
    MEMBERSHIP("MEMBERSHIP", "Membership", AppRoutes.ROUTE_MY_MEMBERSHIP, null),
    PROFILE("PROFILE", "Profile", AppRoutes.ROUTE_MEMBER_PROFILE, AppRoutes.ROUTE_MEMBER_PROFILE);

    companion object {
        fun fromId(raw: String?): FeatureIntroTarget =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

data class FeatureIntroConfig(
    val enabled: Boolean = false,
    val campaignId: String = "v1",
    val badgeLabel: String = "NEW",
    val title: String = "What's New in GymSlot",
    val subtitle: String = "We polished the experience so you can train, chat, and track faster.",
    val highlights: List<String> = listOf(
        "Redesigned Chats with top member Stories & Lounge",
        "Cleaner GPT 6.3 & OpenRouter AI coaching experience",
        "Smoother navigation transitions across every screen"
    ),
    val ctaLabel: String = "Try It Now",
    val targetScreen: String = FeatureIntroTarget.AI.id,
    val accentHex: String = "#3B82F6",
    val showNavBadge: Boolean = true
) {
    fun resolvedTarget(): FeatureIntroTarget = FeatureIntroTarget.fromId(targetScreen)

    fun resolvedHighlights(): List<String> =
        highlights.map { it.trim() }.filter { it.isNotBlank() }.take(3)

    fun isReadyToShow(): Boolean =
        enabled &&
            campaignId.trim().isNotBlank() &&
            (title.isNotBlank() || subtitle.isNotBlank() || resolvedHighlights().isNotEmpty())

    fun toMap(): Map<String, Any> = mapOf(
        "enabled" to enabled,
        "campaignId" to campaignId.trim().ifBlank { "v1" },
        "badgeLabel" to badgeLabel.trim().ifBlank { "NEW" },
        "title" to title.trim(),
        "subtitle" to subtitle.trim(),
        "highlights" to highlights.map { it.trim() }.filter { it.isNotBlank() }.take(3),
        "ctaLabel" to ctaLabel.trim().ifBlank { "Try It Now" },
        "targetScreen" to resolvedTarget().id,
        "accentHex" to accentHex.trim().ifBlank { "#3B82F6" },
        "showNavBadge" to showNavBadge
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): FeatureIntroConfig {
            if (map == null) return FeatureIntroConfig()
            val defaults = FeatureIntroConfig()
            val parsedHighlights = (map["highlights"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { line -> line.isNotBlank() } }
                ?.take(3)
                ?: defaults.highlights
            return FeatureIntroConfig(
                enabled = (map["enabled"] as? Boolean) ?: defaults.enabled,
                campaignId = (map["campaignId"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: defaults.campaignId,
                badgeLabel = (map["badgeLabel"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: defaults.badgeLabel,
                title = (map["title"] as? String)?.trim() ?: defaults.title,
                subtitle = (map["subtitle"] as? String)?.trim() ?: defaults.subtitle,
                highlights = parsedHighlights,
                ctaLabel = (map["ctaLabel"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: defaults.ctaLabel,
                targetScreen = FeatureIntroTarget.fromId(map["targetScreen"] as? String).id,
                accentHex = (map["accentHex"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: defaults.accentHex,
                showNavBadge = (map["showNavBadge"] as? Boolean) ?: defaults.showNavBadge
            )
        }
    }
}
