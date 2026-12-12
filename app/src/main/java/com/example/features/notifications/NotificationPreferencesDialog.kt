package com.example.features.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.features.profile.StudioModalSurface
import com.example.models.NotificationPreferences
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun NotificationPreferencesDialog(
    preferences: NotificationPreferences,
    statusMessage: String?,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSendTestReminder: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    StudioModalSurface(
        title = "In-App Alerts",
        subtitle = "Permissionless studio reminders",
        icon = Icons.Rounded.NotificationsActive,
        accentColor = semantic.infoCyan,
        onDismiss = onDismiss,
        testTag = "notifications_preferences_dialog"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrefToggleItem(
                title = "Attendance Streak Alerts",
                subtitle = "In-app nudge if you haven't scanned today",
                checked = preferences.attendanceReminders,
                onCheckedChange = { checked ->
                    onUpdate { it.copy(attendanceReminders = checked) }
                }
            )
            PrefToggleItem(
                title = "Nutrition & Protein Alerts",
                subtitle = "Reminders for daily food goal checklists",
                checked = preferences.nutritionGoalReminders,
                onCheckedChange = { checked ->
                    onUpdate { it.copy(nutritionGoalReminders = checked) }
                }
            )
            PrefToggleItem(
                title = "Membership Expiry Alerts",
                subtitle = "Banner 5 days before renewal date",
                checked = preferences.membershipExpiryAlerts,
                onCheckedChange = { checked ->
                    onUpdate { it.copy(membershipExpiryAlerts = checked) }
                }
            )
            PrefToggleItem(
                title = "Gym Events & Notices",
                subtitle = "Club announcements and challenges",
                checked = preferences.gymAnnouncements,
                onCheckedChange = { checked ->
                    onUpdate { it.copy(gymAnnouncements = checked) }
                }
            )
            PrefToggleItem(
                title = "Leaderboard Updates",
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
                Text("Preview In-App Alert")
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
