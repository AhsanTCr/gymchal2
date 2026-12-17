package com.example.database

/**
 * Database collection definitions and contract constants for Gymimpulse.
 */
object DatabaseConfig {
    const val LOCAL_DB_NAME = "apexpulse_gym.db"
    const val LOCAL_DB_VERSION = 1

    object Collections {
        const val MEMBERS = "members"
        const val MEMBERSHIPS = "memberships"
        const val PAYMENTS = "payments"
        const val ATTENDANCE_LOGS = "attendance_logs"
        const val NUTRITION_LOGS = "nutrition_logs"
        const val ANNOUNCEMENTS = "announcements"
        const val LEADERBOARD_SNAPSHOTS = "leaderboard_snapshots"
        const val GYM_QR_CONFIG = "gym_qr_config"
        const val CLUB_CHAT_MESSAGES = "club_chat_messages"
        const val CLUB_ROOM_META = "club_room_meta"
        const val CLUB_STORIES = "club_stories"
        const val STORY_CHUNKS = "chunks"
        const val BADGES = "badges"
        const val CHAT_THREADS = "chat_threads"
        const val CHAT_MESSAGES = "messages"
        const val PRESENCE = "presence"
        const val API_SECURITY_ALERTS = "api_security_alerts"
    }
}

/**
 * Contract for repository wiring and session cache operations.
 */
interface GymDatabaseContract {
    suspend fun initializeDatabase()
    suspend fun clearLocalSessionCache()
}
