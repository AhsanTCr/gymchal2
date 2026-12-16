package com.example.services

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.utils.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SmartReminderSnapshot(
    val uid: String = "",
    val attendanceReminders: Boolean = true,
    val nutritionGoalReminders: Boolean = true,
    val hydrationNudgeEnabled: Boolean = true,
    val streakAtRiskAlertEnabled: Boolean = true,
    val workoutReminderHour: Int = 18,
    val lastCheckInDateKey: String = "",
    val currentStreakDays: Int = 0,
    val todayWaterGlasses: Int = 0,
    val waterGoalGlasses: Int = 8,
    val todayProteinGrams: Int = 0,
    val proteinGoalGrams: Int = 140,
    val waterDateKey: String = "",
    val lastWorkoutAlertDay: String = "",
    val lastHydrationAlertSlot: String = "",
    val lastStreakRiskAlertDay: String = ""
)

data class DueSmartReminder(
    val notificationId: Int,
    val title: String,
    val body: String,
    val throttleKey: String,
    val throttleValue: String
)

object SmartReminderEvaluator {
    const val KEY_LAST_WORKOUT_DAY = "last_workout_alert_day"
    const val KEY_LAST_HYDRATION_SLOT = "last_hydration_alert_slot"
    const val KEY_LAST_STREAK_RISK_DAY = "last_streak_risk_alert_day"

    const val NOTIF_ID_WORKOUT_WINDOW = 2101
    const val NOTIF_ID_HYDRATION = 2102
    const val NOTIF_ID_STREAK_AT_RISK = 2103

    val presetWorkoutHours: List<Int> = listOf(6, 9, 17, 18, 20)

    fun formatHourLabel(hour24: Int): String {
        val normalized = hour24.coerceIn(0, 23)
        return when {
            normalized == 0 -> "12 AM"
            normalized < 12 -> "$normalized AM"
            normalized == 12 -> "12 PM"
            else -> "${normalized - 12} PM"
        }
    }

    fun evaluateDueNotification(
        snapshot: SmartReminderSnapshot,
        currentHour: Int,
        todayDateKey: String
    ): DueSmartReminder? {
        if (snapshot.uid.isBlank() || todayDateKey.isBlank()) return null

        val checkedInToday = snapshot.lastCheckInDateKey == todayDateKey

        // 1. Evening Streak-at-Risk Alert (only when streak >= 2 and not scanned today)
        if (snapshot.attendanceReminders &&
            snapshot.streakAtRiskAlertEnabled &&
            !checkedInToday &&
            snapshot.currentStreakDays >= 2 &&
            currentHour in 20..22 &&
            snapshot.lastStreakRiskAlertDay != todayDateKey
        ) {
            return DueSmartReminder(
                notificationId = NOTIF_ID_STREAK_AT_RISK,
                title = "Streak at Risk (${snapshot.currentStreakDays} Days)",
                body = "Scan entrance QR before midnight to keep your ${snapshot.currentStreakDays}-day streak alive.",
                throttleKey = KEY_LAST_STREAK_RISK_DAY,
                throttleValue = todayDateKey
            )
        }

        // 2. Preferred Smart Workout Window reminder
        val targetHour = snapshot.workoutReminderHour.coerceIn(5, 22)
        val windowEnd = (targetHour + 1).coerceAtMost(22)
        if (snapshot.attendanceReminders &&
            !checkedInToday &&
            currentHour in targetHour..windowEnd &&
            snapshot.lastWorkoutAlertDay != todayDateKey
        ) {
            val hourText = formatHourLabel(targetHour)
            val bodyText = if (snapshot.currentStreakDays > 0) {
                "Your $hourText workout window is open — keep your ${snapshot.currentStreakDays}-day streak going."
            } else {
                "Your $hourText workout window is open. Scan reception QR when you arrive."
            }
            return DueSmartReminder(
                notificationId = NOTIF_ID_WORKOUT_WINDOW,
                title = "Training Window Open",
                body = bodyText,
                throttleKey = KEY_LAST_WORKOUT_DAY,
                throttleValue = todayDateKey
            )
        }

        // 3. Hydration Interval Nudge (midday through early evening, max once per 3-hour slot)
        if (snapshot.nutritionGoalReminders &&
            snapshot.hydrationNudgeEnabled &&
            currentHour in 11..19
        ) {
            val waterGoal = snapshot.waterGoalGlasses.coerceIn(4, 16)
            val waterToday = if (snapshot.waterDateKey == todayDateKey) {
                snapshot.todayWaterGlasses.coerceAtLeast(0)
            } else {
                0
            }
            val slot = "${todayDateKey}_${currentHour / 3}"
            if (waterToday < waterGoal && snapshot.lastHydrationAlertSlot != slot) {
                val remaining = waterGoal - waterToday
                return DueSmartReminder(
                    notificationId = NOTIF_ID_HYDRATION,
                    title = "Hydration Check ($waterToday/$waterGoal cups)",
                    body = "Have a glass of water — $remaining more cup${if (remaining == 1) "" else "s"} to hit today's hydration target.",
                    throttleKey = KEY_LAST_HYDRATION_SLOT,
                    throttleValue = slot
                )
            }
        }

        return null
    }
}

private object SmartReminderStore {
    private const val PREFS_NAME = "gymchal_smart_reminders"

    private const val KEY_UID = "uid"
    private const val KEY_ATTENDANCE_ENABLED = "attendance_reminders"
    private const val KEY_NUTRITION_ENABLED = "nutrition_reminders"
    private const val KEY_HYDRATION_NUDGE = "hydration_nudge_enabled"
    private const val KEY_STREAK_RISK = "streak_at_risk_alert_enabled"
    private const val KEY_WORKOUT_HOUR = "workout_reminder_hour"
    private const val KEY_LAST_CHECKIN_DAY = "last_checkin_date_key"
    private const val KEY_STREAK_DAYS = "current_streak_days"
    private const val KEY_WATER_GLASSES = "today_water_glasses"
    private const val KEY_WATER_GOAL = "water_goal_glasses"
    private const val KEY_PROTEIN_GRAMS = "today_protein_grams"
    private const val KEY_PROTEIN_GOAL = "protein_goal_grams"
    private const val KEY_WATER_DATE_KEY = "water_date_key"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(context: Context): SmartReminderSnapshot {
        val sp = prefs(context)
        return SmartReminderSnapshot(
            uid = sp.getString(KEY_UID, "").orEmpty(),
            attendanceReminders = sp.getBoolean(KEY_ATTENDANCE_ENABLED, true),
            nutritionGoalReminders = sp.getBoolean(KEY_NUTRITION_ENABLED, true),
            hydrationNudgeEnabled = sp.getBoolean(KEY_HYDRATION_NUDGE, true),
            streakAtRiskAlertEnabled = sp.getBoolean(KEY_STREAK_RISK, true),
            workoutReminderHour = sp.getInt(KEY_WORKOUT_HOUR, 18).coerceIn(5, 22),
            lastCheckInDateKey = sp.getString(KEY_LAST_CHECKIN_DAY, "").orEmpty(),
            currentStreakDays = sp.getInt(KEY_STREAK_DAYS, 0).coerceAtLeast(0),
            todayWaterGlasses = sp.getInt(KEY_WATER_GLASSES, 0).coerceAtLeast(0),
            waterGoalGlasses = sp.getInt(KEY_WATER_GOAL, 8).coerceIn(4, 16),
            todayProteinGrams = sp.getInt(KEY_PROTEIN_GRAMS, 0).coerceAtLeast(0),
            proteinGoalGrams = sp.getInt(KEY_PROTEIN_GOAL, 140).coerceIn(40, 400),
            waterDateKey = sp.getString(KEY_WATER_DATE_KEY, "").orEmpty(),
            lastWorkoutAlertDay = sp.getString(SmartReminderEvaluator.KEY_LAST_WORKOUT_DAY, "").orEmpty(),
            lastHydrationAlertSlot = sp.getString(SmartReminderEvaluator.KEY_LAST_HYDRATION_SLOT, "").orEmpty(),
            lastStreakRiskAlertDay = sp.getString(SmartReminderEvaluator.KEY_LAST_STREAK_RISK_DAY, "").orEmpty()
        )
    }

    fun writePrefs(
        context: Context,
        uid: String,
        attendanceReminders: Boolean,
        nutritionGoalReminders: Boolean,
        hydrationNudgeEnabled: Boolean,
        streakAtRiskAlertEnabled: Boolean,
        workoutReminderHour: Int
    ) {
        prefs(context).edit()
            .putString(KEY_UID, uid)
            .putBoolean(KEY_ATTENDANCE_ENABLED, attendanceReminders)
            .putBoolean(KEY_NUTRITION_ENABLED, nutritionGoalReminders)
            .putBoolean(KEY_HYDRATION_NUDGE, hydrationNudgeEnabled)
            .putBoolean(KEY_STREAK_RISK, streakAtRiskAlertEnabled)
            .putInt(KEY_WORKOUT_HOUR, workoutReminderHour.coerceIn(5, 22))
            .apply()
    }

    fun writeTelemetry(
        context: Context,
        uid: String,
        lastCheckInDateKey: String? = null,
        currentStreakDays: Int? = null,
        todayWaterGlasses: Int? = null,
        waterGoalGlasses: Int? = null,
        todayProteinGrams: Int? = null,
        proteinGoalGrams: Int? = null,
        waterDateKey: String? = null
    ) {
        val editor = prefs(context).edit().putString(KEY_UID, uid)
        if (lastCheckInDateKey != null) editor.putString(KEY_LAST_CHECKIN_DAY, lastCheckInDateKey)
        if (currentStreakDays != null) editor.putInt(KEY_STREAK_DAYS, currentStreakDays.coerceAtLeast(0))
        if (todayWaterGlasses != null) editor.putInt(KEY_WATER_GLASSES, todayWaterGlasses.coerceAtLeast(0))
        if (waterGoalGlasses != null) editor.putInt(KEY_WATER_GOAL, waterGoalGlasses.coerceIn(4, 16))
        if (todayProteinGrams != null) editor.putInt(KEY_PROTEIN_GRAMS, todayProteinGrams.coerceAtLeast(0))
        if (proteinGoalGrams != null) editor.putInt(KEY_PROTEIN_GOAL, proteinGoalGrams.coerceIn(40, 400))
        if (waterDateKey != null) editor.putString(KEY_WATER_DATE_KEY, waterDateKey)
        editor.apply()
    }

    fun recordDelivered(context: Context, throttleKey: String, throttleValue: String) {
        prefs(context).edit().putString(throttleKey, throttleValue).apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}

object SmartReminderScheduler {
    private const val UNIQUE_WORK_NAME = "gymchal_smart_reminders"

    fun syncPrefs(
        context: Context,
        uid: String,
        attendanceReminders: Boolean,
        nutritionGoalReminders: Boolean,
        hydrationNudgeEnabled: Boolean,
        streakAtRiskAlertEnabled: Boolean,
        workoutReminderHour: Int
    ) {
        if (uid.isBlank()) return
        val appContext = context.applicationContext
        SmartReminderStore.writePrefs(
            context = appContext,
            uid = uid,
            attendanceReminders = attendanceReminders,
            nutritionGoalReminders = nutritionGoalReminders,
            hydrationNudgeEnabled = hydrationNudgeEnabled,
            streakAtRiskAlertEnabled = streakAtRiskAlertEnabled,
            workoutReminderHour = workoutReminderHour
        )
        refreshSchedule(appContext)
    }

    fun syncTelemetry(
        context: Context,
        uid: String,
        lastCheckInDateKey: String? = null,
        currentStreakDays: Int? = null,
        todayWaterGlasses: Int? = null,
        waterGoalGlasses: Int? = null,
        todayProteinGrams: Int? = null,
        proteinGoalGrams: Int? = null,
        waterDateKey: String? = null
    ) {
        if (uid.isBlank()) return
        SmartReminderStore.writeTelemetry(
            context = context.applicationContext,
            uid = uid,
            lastCheckInDateKey = lastCheckInDateKey,
            currentStreakDays = currentStreakDays,
            todayWaterGlasses = todayWaterGlasses,
            waterGoalGlasses = waterGoalGlasses,
            todayProteinGrams = todayProteinGrams,
            proteinGoalGrams = proteinGoalGrams,
            waterDateKey = waterDateKey
        )
    }

    fun refreshSchedule(context: Context) {
        val appContext = context.applicationContext
        val snapshot = SmartReminderStore.read(appContext)
        val shouldRun = snapshot.uid.isNotBlank() &&
            (snapshot.attendanceReminders || snapshot.nutritionGoalReminders)

        runCatching {
            val wm = WorkManager.getInstance(appContext)
            if (shouldRun) {
                val request = PeriodicWorkRequestBuilder<SmartReminderWorker>(2, TimeUnit.HOURS)
                    .setInitialDelay(45, TimeUnit.MINUTES)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } else {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        SmartReminderStore.clearAll(appContext)
        runCatching {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}

class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!NotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val snapshot = SmartReminderStore.read(applicationContext)
        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

        val due = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = snapshot,
            currentHour = currentHour,
            todayDateKey = todayKey
        ) ?: return Result.success()

        val delivered = NotificationHelper.showReminderNotification(
            context = applicationContext,
            notificationId = due.notificationId,
            title = due.title,
            body = due.body
        )
        if (delivered) {
            SmartReminderStore.recordDelivered(
                context = applicationContext,
                throttleKey = due.throttleKey,
                throttleValue = due.throttleValue
            )
        }
        return Result.success()
    }
}
