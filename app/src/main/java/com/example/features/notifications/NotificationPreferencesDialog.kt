package com.example.features.notifications

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.models.NotificationPreferences
import com.example.services.SmartReminderEvaluator
import com.example.ui.components.InfoHintButton
import com.example.ui.components.StudioModalSurface
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.NotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationPreferencesDialog(
    preferences: NotificationPreferences,
    statusMessage: String?,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSendTestReminder: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var sendPendingAfterGrant by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted && NotificationHelper.hasNotificationPermission(context)
        if (hasPermission && sendPendingAfterGrant) {
            sendPendingAfterGrant = false
            onSendTestReminder()
        } else {
            sendPendingAfterGrant = false
        }
    }

    fun requestNotificationPermission(triggerTestAfter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sendPendingAfterGrant = triggerTestAfter
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    StudioModalSurface(
        title = "Alerts & Reminders",
        subtitle = "Preferences",
        icon = Icons.Rounded.NotificationsActive,
        accentColor = semantic.infoCyan,
        onDismiss = onDismiss,
        testTag = "notifications_preferences_dialog"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // System Permission Status Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (hasPermission) semantic.activeGreenContainer else semantic.warningAmberContainer,
                border = BorderStroke(
                    1.dp,
                    (if (hasPermission) semantic.activeGreen else semantic.warningAmber).copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (hasPermission) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = if (hasPermission) semantic.activeGreen else semantic.warningAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (hasPermission) "Alerts on" else "Alerts off",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (!hasPermission) {
                        TextButton(
                            onClick = { requestNotificationPermission(triggerTestAfter = false) },
                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.warningAmber),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("notifications_allow_button")
                        ) {
                            Text("Allow", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            PrefToggleItem(
                title = "Attendance Streak Alerts",
                subtitle = "Daily workout-window reminder if you haven't scanned today",
                checked = preferences.attendanceReminders,
                testTag = "pref_attendance_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(attendanceReminders = checked) }
                }
            )

            // Smart Workout Window picker
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_workout_window),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = SmartReminderEvaluator.formatHourLabel(preferences.workoutReminderHour),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmartReminderEvaluator.presetWorkoutHours.forEach { hour ->
                            val selected = preferences.workoutReminderHour == hour
                            FilterChip(
                                selected = selected,
                                enabled = preferences.attendanceReminders,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdate { it.copy(workoutReminderHour = hour) }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("pref_workout_hour_$hour"),
                                label = {
                                    Text(
                                        text = SmartReminderEvaluator.formatHourLabel(hour),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }

            PrefToggleItem(
                title = stringResource(R.string.reminders_streak_at_risk),
                subtitle = "Evening nudge (8 PM - 10 PM) if an active 2+ day streak isn't logged yet",
                checked = preferences.streakAtRiskAlertEnabled,
                testTag = "pref_streak_at_risk_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(streakAtRiskAlertEnabled = checked) }
                }
            )

            PrefToggleItem(
                title = "Nutrition & Protein Alerts",
                subtitle = "Reminders for daily food goal checklists",
                checked = preferences.nutritionGoalReminders,
                testTag = "pref_nutrition_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(nutritionGoalReminders = checked) }
                }
            )

            PrefToggleItem(
                title = stringResource(R.string.reminders_hydration_nudges),
                subtitle = "Periodic daytime hydration pacing when water intake is behind target",
                checked = preferences.hydrationNudgeEnabled,
                testTag = "pref_hydration_nudge_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(hydrationNudgeEnabled = checked) }
                }
            )

            PrefToggleItem(
                title = "Membership Expiry Alerts",
                subtitle = "Alert 5 days before pass renewal date",
                checked = preferences.membershipExpiryAlerts,
                testTag = "pref_expiry_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(membershipExpiryAlerts = checked) }
                }
            )
            PrefToggleItem(
                title = "Gym Events & Notices",
                subtitle = "Club announcements and challenges",
                checked = preferences.gymAnnouncements,
                testTag = "pref_announcements_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(gymAnnouncements = checked) }
                }
            )
            PrefToggleItem(
                title = "Leaderboard Updates",
                subtitle = "Weekly podium and rank highlights",
                checked = preferences.leaderboardUpdates,
                testTag = "pref_leaderboard_switch",
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate { it.copy(leaderboardUpdates = checked) }
                }
            )

            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (hasPermission) {
                        onSendTestReminder()
                    } else {
                        requestNotificationPermission(triggerTestAfter = true)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("notifications_send_test_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Test Alert")
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.infoCyanContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.infoCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("notifications_done_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Done", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PrefToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                InfoHintButton(
                    title = title,
                    details = subtitle
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
