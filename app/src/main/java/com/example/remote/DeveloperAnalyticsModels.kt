package com.example.remote

enum class PopupTelemetryEvent {
    DONATE_IMPRESSION,
    TELL_US_IMPRESSION,
    DONATE_CTA_TAP,
    WHATSAPP_CTA_TAP,
    SUPPORT_LINK_TAP,
    POPUP_DISMISS
}

data class PopupTelemetryRecord(
    val userId: String = "",
    val memberName: String = "",
    val donateImpressions: Int = 0,
    val tellUsImpressions: Int = 0,
    val totalPopupTaps: Int = 0,
    val donateCtaTaps: Int = 0,
    val whatsAppCtaTaps: Int = 0,
    val supportLinkTaps: Int = 0,
    val dismissTaps: Int = 0,
    val lastActionLabel: String = "",
    val lastInteractedAtMs: Long = 0L
) {
    val totalImpressions: Int
        get() = donateImpressions + tellUsImpressions
}

data class MemberGymAnalyticsRow(
    val userId: String,
    val memberName: String,
    val handle: String,
    val totalVisits: Int,
    val monthlyVisits: Int,
    val currentStreakDays: Int,
    val checkedInToday: Boolean,
    val isOnline: Boolean,
    val popupImpressions: Int,
    val popupTaps: Int,
    val lastPopupAction: String
)

data class DeveloperStudioAnalytics(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastRefreshedMs: Long = 0L,
    val totalMembersCount: Int = 0,
    val onlineNowCount: Int = 0,
    val membersAttendedEverCount: Int = 0,
    val checkedInTodayCount: Int = 0,
    val totalGymCheckInsRecorded: Int = 0,
    val activeMembershipsCount: Int = 0,
    val expiringOrOverdueCount: Int = 0,
    val popupImpressionsCount: Int = 0,
    val popupUniqueUsersViewedCount: Int = 0,
    val popupTotalTapsCount: Int = 0,
    val popupUniqueUsersTappedCount: Int = 0,
    val donateCtaTapsCount: Int = 0,
    val whatsAppCtaTapsCount: Int = 0,
    val supportLinkTapsCount: Int = 0,
    val popupDismissCount: Int = 0,
    val topStreakDays: Int = 0,
    val totalVerifiedReferrals: Int = 0,
    val memberRows: List<MemberGymAnalyticsRow> = emptyList(),
    val recentPopupActors: List<PopupTelemetryRecord> = emptyList()
)

data class StudioMemberSummary(
    val userId: String,
    val memberName: String,
    val handle: String = "",
    val email: String = "",
    val memberCode: String = "",
    val isInRanks: Boolean = false,
    val currentStreakDays: Int = 0,
    val monthlyVisits: Int = 0,
    val isOnline: Boolean = false
)

