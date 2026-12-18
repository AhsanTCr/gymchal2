package com.example.features.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.database.MemberFirestoreRepository
import com.example.database.MemberSettingsDoc
import com.example.models.NotificationPreferences
import com.example.services.SmartReminderScheduler
import com.example.utils.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationsViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String,
    private val appContext: Context? = null
) : ViewModel() {

    private val _latestDoc = MutableStateFlow(MemberSettingsDoc(userId = currentUserId))
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val preferences: StateFlow<NotificationPreferences> = repository
        .observeMemberSettings(currentUserId)
        .map { doc ->
            val resolved = doc ?: MemberSettingsDoc(userId = currentUserId)
            _latestDoc.value = resolved
            val prefs = NotificationPreferences(
                attendanceReminders = resolved.attendanceReminders,
                nutritionGoalReminders = resolved.nutritionGoalReminders,
                membershipExpiryAlerts = resolved.membershipExpiryAlerts,
                gymAnnouncements = resolved.gymAnnouncements,
                leaderboardUpdates = resolved.leaderboardUpdates,
                workoutReminderHour = resolved.workoutReminderHour.toInt().coerceIn(5, 22),
                hydrationNudgeEnabled = resolved.hydrationNudgeEnabled,
                streakAtRiskAlertEnabled = resolved.streakAtRiskAlertEnabled
            )
            appContext?.let { ctx ->
                SmartReminderScheduler.syncPrefs(
                    context = ctx,
                    uid = currentUserId,
                    attendanceReminders = prefs.attendanceReminders,
                    nutritionGoalReminders = prefs.nutritionGoalReminders,
                    hydrationNudgeEnabled = prefs.hydrationNudgeEnabled,
                    streakAtRiskAlertEnabled = prefs.streakAtRiskAlertEnabled,
                    workoutReminderHour = prefs.workoutReminderHour
                )
            }
            prefs
        }
        .catch { emit(NotificationPreferences()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = NotificationPreferences()
        )

    fun updatePreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        val current = preferences.value
        val next = transform(current)
        val mergedDoc = _latestDoc.value.copy(
            userId = currentUserId,
            attendanceReminders = next.attendanceReminders,
            nutritionGoalReminders = next.nutritionGoalReminders,
            membershipExpiryAlerts = next.membershipExpiryAlerts,
            gymAnnouncements = next.gymAnnouncements,
            leaderboardUpdates = next.leaderboardUpdates,
            workoutReminderHour = next.workoutReminderHour.coerceIn(5, 22).toLong(),
            hydrationNudgeEnabled = next.hydrationNudgeEnabled,
            streakAtRiskAlertEnabled = next.streakAtRiskAlertEnabled
        )
        _latestDoc.value = mergedDoc
        appContext?.let { ctx ->
            SmartReminderScheduler.syncPrefs(
                context = ctx,
                uid = currentUserId,
                attendanceReminders = next.attendanceReminders,
                nutritionGoalReminders = next.nutritionGoalReminders,
                hydrationNudgeEnabled = next.hydrationNudgeEnabled,
                streakAtRiskAlertEnabled = next.streakAtRiskAlertEnabled,
                workoutReminderHour = next.workoutReminderHour
            )
        }
        viewModelScope.launch {
            runCatching { repository.saveMemberSettings(mergedDoc) }
                .onFailure { _statusMessage.value = "Could not save notification preferences." }
        }
    }

    fun sendTestReminder(context: Context) {
        val delivered = NotificationHelper.showReminderNotification(
            context = context,
            notificationId = 2099,
            title = "GymSlot Daily Reminder",
            body = "Scan entrance QR at reception and lock in today's protein target."
        )
        _statusMessage.value = if (delivered) {
            "Notification sent to your status bar!"
        } else {
            "Allow system notifications in device settings to receive alerts."
        }
    }

    fun evaluateSessionNudges(
        context: Context,
        checkedInToday: Boolean,
        daysRemaining: Int,
        isExpiringOrOverdue: Boolean
    ) {
        if (!NotificationHelper.hasNotificationPermission(context)) return
        val prefs = preferences.value
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val store = context.applicationContext.getSharedPreferences(
            "gymchal_notif_throttle_$currentUserId",
            Context.MODE_PRIVATE
        )

        if (prefs.membershipExpiryAlerts && isExpiringOrOverdue) {
            val expiryNotifiedKey = "expiry_last_day"
            if (store.getString(expiryNotifiedKey, null) != todayKey) {
                val msg = if (daysRemaining <= 0) {
                    "Your GymSlot pass needs renewal to keep entrance QR active."
                } else {
                    "Only ${daysRemaining}d left on your membership pass."
                }
                if (NotificationHelper.showClubNoticeNotification(
                        context = context,
                        notificationId = 3005,
                        title = "Membership Pass Alert",
                        body = msg
                    )
                ) {
                    store.edit().putString(expiryNotifiedKey, todayKey).apply()
                }
            }
        }

        if (prefs.attendanceReminders && !checkedInToday) {
            val reminderKey = "daily_checkin_nudge_day"
            if (store.getString(reminderKey, null) != todayKey) {
                if (NotificationHelper.showReminderNotification(
                        context = context,
                        notificationId = 2004,
                        title = "Keep Your Streak Alive",
                        body = "Ready for today's workout? Scan reception QR when you arrive."
                    )
                ) {
                    store.edit().putString(reminderKey, todayKey).apply()
                }
            }
        }
    }

    fun setStatusMessage(message: String) {
        _statusMessage.value = message
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
