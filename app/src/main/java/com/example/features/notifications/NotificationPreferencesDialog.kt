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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.models.NotificationPreferences
import com.example.ui.components.InfoHintButton
import com.example.ui.components.StudioModalSurface
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.NotificationHelper

@Composable
fun NotificationPreferencesDialog(
    preferences: NotificationPreferences,
    statusMessage: String?,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSendTestReminder: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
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
                .heightIn(max = 390.dp)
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
                            modifier = Modifier.testTag("notifications_allow_button")
                        ) {
                            Text("Allow", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            PrefToggleItem(
                title = "Attendance Streak Alerts",
                subtitle = "Daily reminder if you haven't scanned today",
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
                subtitle = "Alert 5 days before pass renewal date",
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
                onClick = {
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
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
