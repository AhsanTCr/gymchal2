package com.example.navigation

/**
 * Unique route identifiers for every screen in ApexPulse.
 */
object AppRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_LOGIN = "login"
    const val ROUTE_REGISTER = "register"

    // Member bottom navigation tabs
    const val ROUTE_MEMBER_HOME = "member_home"
    const val ROUTE_LEADERBOARD = "leaderboard"
    const val ROUTE_MEMBER_CHAT = "member_chat"
    const val ROUTE_DAILY_GOALS = "daily_goals"
    const val ROUTE_MEMBER_PROFILE = "member_profile"

    // Secondary Member screens (launched from Home, Chat Hub, or Profile)
    const val ROUTE_QR_ATTENDANCE = "qr_attendance"
    const val ROUTE_MY_MEMBERSHIP = "my_membership"
    const val ROUTE_ACHIEVEMENTS = "achievements"
    const val ROUTE_ANNOUNCEMENTS = "announcements"
    const val ROUTE_CLUB_LOUNGE_ROOM = "chat_room_lounge"
    const val ROUTE_DIRECT_CHAT_ROOM = "chat_room_direct"
    const val ROUTE_CREATOR_AI = "creator_ai"
    const val ROUTE_DEVELOPER_STUDIO = "developer_studio"

    // [ARCHIVED: Admin Portal] Moved to archived/admin_portal/
    // const val ROUTE_ADMIN_PORTAL = "admin_portal"

    val bottomBarRoutes = setOf(
        ROUTE_MEMBER_HOME,
        ROUTE_LEADERBOARD,
        ROUTE_MEMBER_CHAT,
        ROUTE_DAILY_GOALS,
        ROUTE_MEMBER_PROFILE
    )
}
