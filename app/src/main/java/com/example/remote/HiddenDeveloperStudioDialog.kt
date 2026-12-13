package com.example.remote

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.AppConfig
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateManagerState
import com.example.utils.NotificationHelper

/**
 * Completely plain, unbranded numeric passcode prompt so casual users see zero Developer clues.
 */
@Composable
fun HiddenPinGateDialog(
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var invalidPin by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .testTag("hidden_pin_gate_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Enter Access Code",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter { ch -> ch.isDigit() }.take(12)
                        invalidPin = false
                    },
                    label = { Text("Passcode") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = invalidPin,
                    supportingText = if (invalidPin) {
                        { Text("Incorrect code") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hidden_pin_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = {
                            if (DeveloperControlStore.verifyPinAndUnlock(pinInput)) {
                                onUnlocked()
                            } else {
                                invalidPin = true
                            }
                        },
                        modifier = Modifier.testTag("hidden_pin_verify_button")
                    ) {
                        Text("Continue")
                    }
                }
            }
        }
    }
}

private enum class StudioSectionTab(val label: String) {
    OVERLAYS("Overlays"),
    POPUPS("Popups"),
    FEATURES("Toggles"),
    UPDATES("Updates"),
    BRANDING("Branding"),
    BUSINESS("Business"),
    AI_CHAT("AI & Chat"),
    BROADCAST("Broadcast")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HiddenDeveloperStudioModal(
    studioState: DeveloperStudioState,
    updaterState: AppUpdateManagerState,
    isCloudPublishAuthorized: Boolean,
    signedInEmail: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    var draft by remember(studioState.effectiveConfig) { mutableStateOf(studioState.effectiveConfig) }
    var activeTab by remember { mutableStateOf(StudioSectionTab.OVERLAYS) }
    var popupEditorTab by remember { mutableIntStateOf(0) } // 0 = Donate, 1 = Tell Us

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 760.dp)
                .testTag("hidden_developer_studio_modal"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            tonalElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Professional Command Center",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (studioState.isSyncConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (studioState.isSyncConnected) semantic.activeGreen else semantic.warningAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isCloudPublishAuthorized) {
                                    "Owner: $signedInEmail"
                                } else {
                                    "Local Preview ($signedInEmail)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dev_studio_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close studio"
                        )
                    }
                }

                // Summary Metric Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Overlay: ${draft.overlayMode.name}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Popups: ${draft.popupMode.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (studioState.isPreviewingLocally) "Local Preview" else "Cloud Synced",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (studioState.isPreviewingLocally) semantic.warningAmber else semantic.activeGreen
                            )
                            Text(
                                text = if (draft.updatedByEmail.isNotBlank()) "By: ${draft.updatedByEmail.substringBefore('@')}" else "Fee: PKR ${draft.monthlyFeeAmount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Quick Preset Mode Bar
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                overlayMode = RemoteOverlayMode.NONE,
                                popupMode = PopupDisplayMode.ALTERNATE,
                                tickerEnabled = false
                            )
                        },
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text("Preset: Normal", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                overlayMode = RemoteOverlayMode.CONSTRUCTION_BLUR,
                                overlayTitle = "Scheduled Maintenance",
                                overlayMessage = "Upgrading servers and database. Back shortly!",
                                showWhatsAppOnLock = true
                            )
                        },
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text("Preset: Maintenance", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                popupMode = PopupDisplayMode.ALTERNATE,
                                tickerEnabled = true,
                                tickerText = "🔥 GymChal Championship & Monthly Perks Are Live!"
                            )
                        },
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text("Preset: Promo Event", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Spacer(modifier = Modifier.size(4.dp))

                // Section Chips
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioSectionTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(modifier = Modifier.size(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        StudioSectionTab.OVERLAYS -> {
                            Text(
                                text = "Screen Lock & Blurred Construction",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RemoteOverlayMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = draft.overlayMode == mode,
                                        onClick = { draft = draft.copy(overlayMode = mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = draft.overlayTitle,
                                onValueChange = { draft = draft.copy(overlayTitle = it) },
                                label = { Text("Overlay Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.overlayMessage,
                                onValueChange = { draft = draft.copy(overlayMessage = it) },
                                label = { Text("Overlay Message") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Show WhatsApp CTA button", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = draft.showWhatsAppOnLock,
                                    onCheckedChange = { draft = draft.copy(showWhatsAppOnLock = it) }
                                )
                            }
                            if (draft.showWhatsAppOnLock) {
                                OutlinedTextField(
                                    value = draft.overlayButtonLabel,
                                    onValueChange = { draft = draft.copy(overlayButtonLabel = it) },
                                    label = { Text("Button Label") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = "Quick Schedule Window",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(onClick = {
                                    draft = draft.copy(overlayScheduleStartMs = 0L, overlayScheduleEndMs = 0L)
                                }) { Text("Always") }
                                OutlinedButton(onClick = {
                                    val now = System.currentTimeMillis()
                                    draft = draft.copy(
                                        overlayScheduleStartMs = now,
                                        overlayScheduleEndMs = now + 15 * 60_000L
                                    )
                                }) { Text("Next 15m") }
                                OutlinedButton(onClick = {
                                    val now = System.currentTimeMillis()
                                    draft = draft.copy(
                                        overlayScheduleStartMs = now,
                                        overlayScheduleEndMs = now + 60 * 60_000L
                                    )
                                }) { Text("Next 1h") }
                                OutlinedButton(onClick = {
                                    val now = System.currentTimeMillis()
                                    draft = draft.copy(
                                        overlayScheduleStartMs = now,
                                        overlayScheduleEndMs = now + 24 * 60 * 60_000L
                                    )
                                }) { Text("Next 24h") }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Top Announcement Ticker",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Switch(
                                    checked = draft.tickerEnabled,
                                    onCheckedChange = { draft = draft.copy(tickerEnabled = it) }
                                )
                            }
                            OutlinedTextField(
                                value = draft.tickerText,
                                onValueChange = { draft = draft.copy(tickerText = it) },
                                label = { Text("Ticker Banner Text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StudioSectionTab.POPUPS -> {
                            Text(
                                text = "Popup Mode",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PopupDisplayMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = draft.popupMode == mode,
                                        onClick = { draft = draft.copy(popupMode = mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = popupEditorTab == 0,
                                    onClick = { popupEditorTab = 0 },
                                    label = { Text("Donate Popup") }
                                )
                                FilterChip(
                                    selected = popupEditorTab == 1,
                                    onClick = { popupEditorTab = 1 },
                                    label = { Text("Need an App? Popup") }
                                )
                            }

                            val editing = if (popupEditorTab == 0) draft.donatePopup else draft.tellUsPopup
                            val updateEditing: (SinglePopupConfig) -> Unit = { updated ->
                                draft = if (popupEditorTab == 0) {
                                    draft.copy(donatePopup = updated)
                                } else {
                                    draft.copy(tellUsPopup = updated)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Popup Enabled", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = editing.enabled,
                                    onCheckedChange = { updateEditing(editing.copy(enabled = it)) }
                                )
                            }
                            OutlinedTextField(
                                value = editing.title,
                                onValueChange = { updateEditing(editing.copy(title = it)) },
                                label = { Text("Popup Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editing.message,
                                onValueChange = { updateEditing(editing.copy(message = it)) },
                                label = { Text("Popup Message") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editing.delaySeconds.toString(),
                                    onValueChange = { v ->
                                        val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                                        updateEditing(editing.copy(delaySeconds = parsed.coerceIn(0, 120)))
                                    },
                                    label = { Text("Delay (s)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editing.closeUnlockSeconds.toString(),
                                    onValueChange = { v ->
                                        val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                                        updateEditing(editing.copy(closeUnlockSeconds = parsed.coerceIn(0, 30)))
                                    },
                                    label = { Text("X Lock (s)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editing.cooldownHours.toString(),
                                    onValueChange = { v ->
                                        val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                                        updateEditing(editing.copy(cooldownHours = parsed.coerceIn(0, 720)))
                                    },
                                    label = { Text("Cooldown (hr)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editing.maxImpressions.toString(),
                                    onValueChange = { v ->
                                        val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                                        updateEditing(editing.copy(maxImpressions = parsed.coerceIn(0, 9999)))
                                    },
                                    label = { Text("Max Views") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        DeveloperControlStore.setLocalPreview(draft)
                                        DeveloperControlStore.triggerTestPopup(
                                            if (popupEditorTab == 0) ActivePopupKind.DONATE else ActivePopupKind.TELL_US
                                        )
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Preview Now")
                                }
                                OutlinedButton(
                                    onClick = {
                                        DeveloperControlStore.resetPopupCooldowns(context)
                                        updateEditing(editing.copy(campaignVersion = editing.campaignVersion + 1))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Reset Views")
                                }
                            }
                        }

                        StudioSectionTab.FEATURES -> {
                            Text(
                                text = "Remote Module Feature Toggles",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            FeatureToggleRow("Member Chat & Lounge", draft.featureChatEnabled) {
                                draft = draft.copy(featureChatEnabled = it)
                            }
                            FeatureToggleRow("QR Gym Check-In", draft.featureQrCheckInEnabled) {
                                draft = draft.copy(featureQrCheckInEnabled = it)
                            }
                            FeatureToggleRow("Leaderboard & Ranks", draft.featureLeaderboardEnabled) {
                                draft = draft.copy(featureLeaderboardEnabled = it)
                            }
                            FeatureToggleRow("Daily Nutrition & Goals", draft.featureNutritionEnabled) {
                                draft = draft.copy(featureNutritionEnabled = it)
                            }
                            FeatureToggleRow("Timed Promotional Popups", draft.featurePopupsEnabled) {
                                draft = draft.copy(featurePopupsEnabled = it)
                            }
                            FeatureToggleRow("Forced App Updates Gate", draft.featureUpdatesEnabled) {
                                draft = draft.copy(featureUpdatesEnabled = it)
                            }
                        }

                        StudioSectionTab.UPDATES -> {
                            Text(
                                text = "Forced GitHub Update & Cache",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            FeatureToggleRow("Block App Until Updated", draft.forceUpdateEnabled) {
                                draft = draft.copy(forceUpdateEnabled = it)
                            }
                            OutlinedTextField(
                                value = draft.minRequiredVersion,
                                onValueChange = { draft = draft.copy(minRequiredVersion = it) },
                                label = { Text("Remote Min Version (e.g. 1.2.0)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.updateForceMessage,
                                onValueChange = { draft = draft.copy(updateForceMessage = it) },
                                label = { Text("Force Update Message") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Installed: v${AppConfig.INSTALLED_VERSION} • Repo: ${AppConfig.DEFAULT_GITHUB_REPO}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = if (updaterState.cachedApkVersion != null) {
                                            "Cached APK: v${updaterState.cachedApkVersion} (${updaterState.cachedApkSizeBytes / (1024 * 1024)} MB)"
                                        } else {
                                            "Cached APK: None"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(onClick = { AppUpdateManager.checkForUpdates(context, force = true) }) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Check GitHub")
                                }
                                OutlinedButton(onClick = { AppUpdateManager.clearCachedApks(context) }) {
                                    Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Clear APK Cache")
                                }
                                OutlinedButton(onClick = {
                                    AppUpdateManager.setSimulatedUpdate(!updaterState.isSimulatedUpdate)
                                }) {
                                    Text(if (updaterState.isSimulatedUpdate) "Stop Sim Update" else "Simulate Update")
                                }
                            }
                        }

                        StudioSectionTab.BRANDING -> {
                            Text(
                                text = "Creator Branding & Payment Slots",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            OutlinedTextField(
                                value = draft.creatorName,
                                onValueChange = { draft = draft.copy(creatorName = it) },
                                label = { Text("Creator Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.creatorHandle,
                                onValueChange = { draft = draft.copy(creatorHandle = it) },
                                label = { Text("Handle") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.creatorTagline,
                                onValueChange = { draft = draft.copy(creatorTagline = it) },
                                label = { Text("Tagline") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.jazzCashNumber,
                                onValueChange = { draft = draft.copy(jazzCashNumber = it) },
                                label = { Text("JazzCash Number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.whatsAppNumber,
                                onValueChange = { draft = draft.copy(whatsAppNumber = it) },
                                label = { Text("WhatsApp Number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.easyPaisaNumber,
                                onValueChange = { draft = draft.copy(easyPaisaNumber = it) },
                                label = { Text("EasyPaisa (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.upiId,
                                onValueChange = { draft = draft.copy(upiId = it) },
                                label = { Text("UPI ID (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.supportLink,
                                onValueChange = { draft = draft.copy(supportLink = it) },
                                label = { Text("Support Link (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.githubUrl,
                                onValueChange = { draft = draft.copy(githubUrl = it) },
                                label = { Text("GitHub URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.instagramUrl,
                                onValueChange = { draft = draft.copy(instagramUrl = it) },
                                label = { Text("Instagram URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StudioSectionTab.BUSINESS -> {
                            Text(
                                text = "Business & Membership Rules",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            OutlinedTextField(
                                value = draft.monthlyFeeAmount.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 3000
                                    draft = draft.copy(monthlyFeeAmount = parsed.coerceIn(0, 100000))
                                },
                                label = { Text("Monthly Fee Amount (PKR / USD)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.membershipGraceDays.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 3
                                    draft = draft.copy(membershipGraceDays = parsed.coerceIn(0, 30))
                                },
                                label = { Text("Membership Grace Period (Days)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.qrRefreshSeconds.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 15
                                    draft = draft.copy(qrRefreshSeconds = parsed.coerceIn(5, 120))
                                },
                                label = { Text("QR Code Rotation Interval (Sec)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FeatureToggleRow("Allow Offline Guest Mode", draft.allowOfflineGuestMode) {
                                draft = draft.copy(allowOfflineGuestMode = it)
                            }
                        }

                        StudioSectionTab.AI_CHAT -> {
                            Text(
                                text = "AI Assistant & Lounge Rules",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            FeatureToggleRow("Enable AI Assistant & Gemini", draft.aiAssistantEnabled) {
                                draft = draft.copy(aiAssistantEnabled = it)
                            }
                            OutlinedTextField(
                                value = draft.aiSystemPromptOverride,
                                onValueChange = { draft = draft.copy(aiSystemPromptOverride = it) },
                                label = { Text("AI System Prompt Override") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.maxChatEditMinutes.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 10
                                    draft = draft.copy(maxChatEditMinutes = parsed.coerceIn(1, 1440))
                                },
                                label = { Text("Chat Message Edit Window (Min)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StudioSectionTab.BROADCAST -> {
                            Text(
                                text = "Instant Push Notification Broadcast",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            OutlinedTextField(
                                value = draft.broadcastNotificationTitle,
                                onValueChange = { draft = draft.copy(broadcastNotificationTitle = it) },
                                label = { Text("Broadcast Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.broadcastNotificationBody,
                                onValueChange = { draft = draft.copy(broadcastNotificationBody = it) },
                                label = { Text("Broadcast Message Body") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    NotificationHelper.showSystemNotification(
                                        context = context,
                                        channelId = NotificationHelper.CHANNEL_CLUB,
                                        notificationId = 7777,
                                        title = draft.broadcastNotificationTitle,
                                        body = draft.broadcastNotificationBody
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Dispatch Test Broadcast Now")
                            }
                        }
                    }

                    if (!studioState.publishFeedback.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = studioState.publishFeedback,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Actions: Local Preview + Live Global Publish
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (studioState.isPreviewingLocally) {
                        TextButton(
                            onClick = {
                                DeveloperControlStore.setLocalPreview(null)
                                draft = studioState.liveConfig
                            }
                        ) {
                            Text("Clear Preview")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            DeveloperControlStore.setLocalPreview(draft)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dev_studio_preview_button")
                    ) {
                        Text("Preview Locally")
                    }

                    Button(
                        onClick = {
                            DeveloperControlStore.publishRemoteConfig(context, draft)
                        },
                        enabled = !studioState.isPublishing && isCloudPublishAuthorized,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dev_studio_publish_button")
                    ) {
                        if (studioState.isPublishing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(if (isCloudPublishAuthorized) "Publish Live" else "Owner Only")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
