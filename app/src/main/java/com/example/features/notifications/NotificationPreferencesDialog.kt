package com.example.features.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.models.NotificationPreferences

@Composable
fun NotificationPreferencesDialog(
    preferences: NotificationPreferences,
    statusMessage: String?,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSendTestReminder: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("In-App Alert Preferences") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PrefToggleItem(
                    title = "Attendance Streak Alerts",
                    subtitle = "In-app nudge if you haven't scanned entrance QR today",
                    checked = preferences.attendanceReminders,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(attendanceReminders = checked) }
                    }
                )
                PrefToggleItem(
                    title = "Nutrition & Protein Alerts",
                    subtitle = "In-app reminders for daily healthy food checklists",
                    checked = preferences.nutritionGoalReminders,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(nutritionGoalReminders = checked) }
                    }
                )
                PrefToggleItem(
                    title = "Membership Expiry Alerts",
                    subtitle = "Show banner 5 days before renewal date",
                    checked = preferences.membershipExpiryAlerts,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(membershipExpiryAlerts = checked) }
                    }
                )
                PrefToggleItem(
                    title = "Gym Events & Announcements",
                    subtitle = "Important club notices and competitions",
                    checked = preferences.gymAnnouncements,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(gymAnnouncements = checked) }
                    }
                )
                PrefToggleItem(
                    title = "Leaderboard Rank Updates",
                    subtitle = "Weekly podium and rank highlights",
                    checked = preferences.leaderboardUpdates,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(leaderboardUpdates = checked) }
                    }
                )

                OutlinedButton(
                    onClick = onSendTestReminder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notifications_send_test_button")
                ) {
                    Text("Preview In-App Alert")
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun PrefToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
