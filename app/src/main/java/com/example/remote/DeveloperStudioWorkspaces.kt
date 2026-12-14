package com.example.remote

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.database.ClubChatMessageDoc
import com.example.database.LeaderboardStatDoc
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateManagerState
import com.example.utils.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioScreenAndBannerPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    StudioSectionCard(
        title = "Custom Promotional Banner Builder",
        subtitle = "Optional image URL renders only when filled; leaves zero trace when blank"
    ) {
        StudioSwitchRow("Show Custom Promo Banner", draft.promoBannerEnabled) {
            onUpdateDraft(draft.copy(promoBannerEnabled = it))
        }

        Text(
            text = "Target Placement",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BannerPlacement.entries.forEach { placement ->
                FilterChip(
                    selected = draft.promoBannerPlacement == placement.name,
                    onClick = { onUpdateDraft(draft.copy(promoBannerPlacement = placement.name)) },
                    label = { Text(placement.label) }
                )
            }
        }

        OutlinedTextField(
            value = draft.promoBannerTitle,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerTitle = it)) },
            label = { Text("Banner Headline") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.promoBannerSubtitle,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerSubtitle = it)) },
            label = { Text("Banner Description") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.promoBannerImageUrl,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerImageUrl = it)) },
            label = { Text("Banner Picture URL (Optional)") },
            placeholder = { Text("Leave blank to hide image completely") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.promoBannerCtaLabel,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerCtaLabel = it)) },
            label = { Text("CTA Button Label (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.promoBannerActionUrl,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerActionUrl = it)) },
            label = { Text("Tap URL or WhatsApp Link (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        AccentSwatchSelector(
            label = "Promo Banner Accent",
            selectedHex = draft.promoBannerAccentHex,
            onHexChange = { onUpdateDraft(draft.copy(promoBannerAccentHex = it)) }
        )

        ScheduleWindowSliders(
            title = "Promo Banner Schedule",
            startMs = draft.promoBannerScheduleStartMs,
            endMs = draft.promoBannerScheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdateDraft(draft.copy(promoBannerScheduleStartMs = s, promoBannerScheduleEndMs = e))
            }
        )

        if (draft.promoBannerTitle.isNotBlank() ||
            draft.promoBannerSubtitle.isNotBlank() ||
            draft.promoBannerImageUrl.isNotBlank()
        ) {
            Text(
                text = "Live Banner Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RemoteCustomPromoBannerCard(
                config = draft.copy(
                    promoBannerEnabled = true,
                    promoBannerScheduleStartMs = 0L,
                    promoBannerScheduleEndMs = 0L
                ),
                onActionClick = {}
            )
        }
    }

    StudioSectionCard(
        title = "Global Theme Accent Override",
        subtitle = "Switch primary accent swatches across the app"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudioAccentPreset.entries.forEach { preset ->
                FilterChip(
                    selected = draft.themeAccentPreset == preset.name,
                    onClick = {
                        onUpdateDraft(
                            draft.copy(
                                themeAccentPreset = preset.name,
                                customAccentHex = if (preset == StudioAccentPreset.CUSTOM) {
                                    draft.customAccentHex
                                } else {
                                    preset.hex
                                }
                            )
                        )
                    },
                    label = { Text(preset.label) }
                )
            }
        }
        if (draft.themeAccentPreset == StudioAccentPreset.CUSTOM.name) {
            OutlinedTextField(
                value = draft.customAccentHex,
                onValueChange = { onUpdateDraft(draft.copy(customAccentHex = it)) },
                label = { Text("Custom Primary Accent Hex (e.g. #8B5CF6)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    StudioSectionCard(
        title = "Home Hero Copy & Layout",
        subtitle = "Customize Home greeting, badge, and card visibility"
    ) {
        OutlinedTextField(
            value = draft.homeHeroGreetingOverride,
            onValueChange = { onUpdateDraft(draft.copy(homeHeroGreetingOverride = it)) },
            label = { Text("Home Header Greeting Override") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.homeHeroBadgeOverride,
            onValueChange = { onUpdateDraft(draft.copy(homeHeroBadgeOverride = it)) },
            label = { Text("Home Hero Motive Title Override") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        StudioSwitchRow("Hide Weekly Rhythm Card on Home", draft.homeHideWeeklyRhythm) {
            onUpdateDraft(draft.copy(homeHideWeeklyRhythm = it))
        }
        StudioSwitchRow("Hide Club Spotlight Card on Home", draft.homeHideClubSpotlight) {
            onUpdateDraft(draft.copy(homeHideClubSpotlight = it))
        }
    }

    ScreenOverrideEditorCard(
        screenTitle = "Home Screen Scheduled Banner Override",
        override = draft.homeBannerOverride,
        textLabel = "Home Notice Text (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(homeBannerOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Ranks / Leaderboard Override",
        override = draft.leaderboardOverride,
        textLabel = "Leaderboard Header Note (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(leaderboardOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Chat Lounge Override",
        override = draft.chatLoungeOverride,
        textLabel = "Club Lounge Notice (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(chatLoungeOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Goals / Nutrition Override",
        override = draft.nutritionOverride,
        textLabel = "Nutrition Coach Tip (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(nutritionOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Check-In Override",
        override = draft.qrOverride,
        textLabel = "Check-In Subtitle (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(qrOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Membership Screen Override",
        override = draft.membershipOverride,
        textLabel = "Membership Notice Banner (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(membershipOverride = it)) }
    )
    ScreenOverrideEditorCard(
        screenTitle = "Profile Screen Override",
        override = draft.profileOverride,
        textLabel = "Profile Notice Text (Optional)",
        onUpdate = { onUpdateDraft(draft.copy(profileOverride = it)) }
    )
}

@Composable
private fun ScreenOverrideEditorCard(
    screenTitle: String,
    override: ScreenOverrideConfig,
    textLabel: String,
    onUpdate: (ScreenOverrideConfig) -> Unit
) {
    StudioSectionCard(
        title = screenTitle,
        subtitle = "Optional text, optional image, and independent schedule"
    ) {
        OutlinedTextField(
            value = override.text,
            onValueChange = { onUpdate(override.copy(text = it)) },
            label = { Text(textLabel) },
            minLines = 1,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = override.imageUrl,
            onValueChange = { onUpdate(override.copy(imageUrl = it)) },
            label = { Text("Override Image URL (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ScheduleWindowSliders(
            title = "Override Schedule",
            startMs = override.scheduleStartMs,
            endMs = override.scheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdate(override.copy(scheduleStartMs = s, scheduleEndMs = e))
            }
        )
    }
}

@Composable
internal fun StudioChatModerationPane(
    context: Context,
    draft: RemoteControlConfig,
    clubMessages: List<ClubChatMessageDoc>,
    clubMembers: List<LeaderboardStatDoc>,
    isCloudPublishAuthorized: Boolean,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onPublishImmediate: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var memberQuery by remember { mutableStateOf("") }
    var manualBlockUid by remember { mutableStateOf("") }
    var confirmClearAll by remember { mutableStateOf(false) }

    StudioSectionCard(
        title = "Club Lounge Moderation",
        subtitle = "Manage read-only locks, edit windows, and pinned moderator notices"
    ) {
        StudioSwitchRow("Club Lounge Read-Only Mode", draft.clubChatReadOnlyMode) {
            onUpdateDraft(draft.copy(clubChatReadOnlyMode = it))
        }
        OutlinedTextField(
            value = draft.clubChatPinnedNotice,
            onValueChange = { onUpdateDraft(draft.copy(clubChatPinnedNotice = it)) },
            label = { Text("Club Lounge Moderator Notice") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        SliderWithStepper(
            label = "Chat Message Edit Window",
            value = draft.maxChatEditMinutes,
            valueRange = 1..120,
            step = 1,
            valueSuffix = "m",
            onValueChange = { onUpdateDraft(draft.copy(maxChatEditMinutes = it)) }
        )
    }

    StudioSectionCard(
        title = "Club Lounge Messages (${clubMessages.size})",
        subtitle = "Tap trash to delete any club message permanently"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = { confirmClearAll = true },
                enabled = isCloudPublishAuthorized && clubMessages.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.alertCoral,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("dev_studio_clear_lounge_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, null, Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Clear All", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (clubMessages.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Club Lounge has no messages right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                clubMessages.take(25).forEach { msg ->
                    val isSenderBlocked = msg.senderId in draft.blockedChatUserIds
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (isSenderBlocked) semantic.alertCoral.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.senderName.ifBlank { "Member" },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSenderBlocked) {
                                        Surface(shape = CircleShape, color = semantic.alertCoralContainer) {
                                            Text(
                                                text = "BLOCKED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.alertCoral,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = msg.text.ifBlank {
                                        if (!msg.imageData.isNullOrBlank()) "[Photo Attachment]"
                                        else msg.workoutCardSummary ?: "[Activity Card]"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    val nextBlocked = if (isSenderBlocked) {
                                        draft.blockedChatUserIds - msg.senderId
                                    } else {
                                        (draft.blockedChatUserIds + msg.senderId).distinct()
                                    }
                                    val updated = draft.copy(blockedChatUserIds = nextBlocked)
                                    onUpdateDraft(updated)
                                    onPublishImmediate(updated)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isSenderBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                                    contentDescription = if (isSenderBlocked) "Unblock sender" else "Block sender from chat",
                                    tint = if (isSenderBlocked) semantic.activeGreen else semantic.warningAmber
                                )
                            }
                            IconButton(
                                onClick = {
                                    DeveloperControlStore.deleteClubMessageAsDeveloper(context, msg.id) { _, feedback ->
                                        onFeedback(feedback)
                                    }
                                },
                                enabled = isCloudPublishAuthorized,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dev_studio_delete_msg_${msg.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete message",
                                    tint = semantic.alertCoral
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    StudioSectionCard(
        title = "Global Chat Blocklist (${draft.blockedChatUserIds.size} blocked)"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualBlockUid,
                onValueChange = { manualBlockUid = it },
                label = { Text("Block Member UID Directly") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val clean = manualBlockUid.trim()
                    if (clean.isNotBlank()) {
                        val updated = draft.copy(
                            blockedChatUserIds = (draft.blockedChatUserIds + clean).distinct()
                        )
                        manualBlockUid = ""
                        onUpdateDraft(updated)
                        onPublishImmediate(updated)
                    }
                },
                enabled = manualBlockUid.isNotBlank(),
                modifier = Modifier.heightIn(min = 52.dp)
            ) {
                Text("Block")
            }
        }

        OutlinedTextField(
            value = memberQuery,
            onValueChange = { memberQuery = it },
            label = { Text("Search Club Members") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val filteredMembers = remember(clubMembers, memberQuery) {
            val q = memberQuery.trim().lowercase()
            if (q.isBlank()) clubMembers.take(25)
            else clubMembers.filter {
                it.memberName.lowercase().contains(q) ||
                    it.handle.orEmpty().lowercase().contains(q) ||
                    it.userId.lowercase().contains(q)
            }.take(25)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredMembers.forEach { member ->
                val blocked = member.userId in draft.blockedChatUserIds
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.memberName.ifBlank { "Club Member" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    if (!member.handle.isNullOrBlank()) append("@${member.handle} • ")
                                    append(member.userId.take(14))
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val next = if (blocked) {
                                    draft.blockedChatUserIds - member.userId
                                } else {
                                    (draft.blockedChatUserIds + member.userId).distinct()
                                }
                                val updated = draft.copy(blockedChatUserIds = next)
                                onUpdateDraft(updated)
                                onPublishImmediate(updated)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (blocked) semantic.activeGreen else semantic.alertCoral
                            )
                        ) {
                            Text(if (blocked) "Unblock" else "Block Chat")
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear All Club Lounge Chats?") },
            text = { Text("This permanently deletes every message and pinned banner in Club Lounge across all members.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearAll = false
                        DeveloperControlStore.clearAllClubLoungeAsDeveloper(context) { _, feedback ->
                            onFeedback(feedback)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.alertCoral,
                        contentColor = Color.White
                    )
                ) {
                    Text("Clear Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
internal fun StudioUpdatesAndJsonPane(
    context: Context,
    draft: RemoteControlConfig,
    updaterState: AppUpdateManagerState,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    var jsonText by remember(draft) { mutableStateOf(DeveloperControlStore.exportConfigToJson(draft)) }
    var showJsonEditor by remember { mutableStateOf(false) }

    StudioSectionCard(
        title = "Forced GitHub Update & Cache",
        subtitle = "Control minimum app version and in-app APK updates"
    ) {
        StudioSwitchRow("Enable Update Checks", draft.featureUpdatesEnabled) {
            onUpdateDraft(draft.copy(featureUpdatesEnabled = it))
        }
        StudioSwitchRow("Block App Until Updated", draft.forceUpdateEnabled) {
            onUpdateDraft(draft.copy(forceUpdateEnabled = it))
        }
        OutlinedTextField(
            value = draft.minRequiredVersion,
            onValueChange = { onUpdateDraft(draft.copy(minRequiredVersion = it)) },
            label = { Text("Remote Min Version (e.g. 1.2.0)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.updateForceMessage,
            onValueChange = { onUpdateDraft(draft.copy(updateForceMessage = it)) },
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { AppUpdateManager.checkForUpdates(context, force = true) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Check GitHub")
            }
            OutlinedButton(
                onClick = { AppUpdateManager.clearCachedApks(context) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Cache")
            }
        }
        OutlinedButton(
            onClick = { AppUpdateManager.setSimulatedUpdate(!updaterState.isSimulatedUpdate) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (updaterState.isSimulatedUpdate) "Stop Simulated Update" else "Simulate Update Prompt")
        }
    }

    StudioSectionCard(
        title = "Live JSON Backup & Import"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Configuration Snapshot",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showJsonEditor = !showJsonEditor }) {
                Text(if (showJsonEditor) "Hide JSON" else "Edit JSON")
            }
        }

        if (showJsonEditor) {
            OutlinedTextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                label = { Text("RemoteConfig JSON") },
                minLines = 6,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("GymChal Config", jsonText))
                        Toast.makeText(context, "JSON copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Copy JSON")
                }
                Button(
                    onClick = {
                        DeveloperControlStore.importConfigFromJson(jsonText)
                            .onSuccess { imported ->
                                onUpdateDraft(imported)
                                onFeedback("JSON configuration imported into draft.")
                            }
                            .onFailure { err ->
                                onFeedback("Invalid JSON: ${err.localizedMessage}")
                            }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Upload, null, Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Apply JSON")
                }
            }
        }
    }
}

@Composable
internal fun StudioBroadcastPane(
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onPublishImmediate: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    var delayMinutes by remember(draft.broadcastScheduleMs) {
        val diffMins = if (draft.broadcastScheduleMs > System.currentTimeMillis()) {
            ((draft.broadcastScheduleMs - System.currentTimeMillis()) / 60_000L).toInt().coerceIn(0, 1440)
        } else 0
        mutableIntStateOf(diffMins)
    }

    StudioSectionCard(
        title = "Scheduled Sound Push Broadcast",
        subtitle = "Deliver scheduled or immediate notifications with sound alerts to all signed-in devices"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = draft.broadcastChannelType != "REMINDERS",
                onClick = { onUpdateDraft(draft.copy(broadcastChannelType = "CLUB")) },
                label = { Text("Club Channel") }
            )
            FilterChip(
                selected = draft.broadcastChannelType == "REMINDERS",
                onClick = { onUpdateDraft(draft.copy(broadcastChannelType = "REMINDERS")) },
                label = { Text("Reminder Channel") }
            )
        }

        StudioSwitchRow("Play Notification Sound", draft.broadcastSoundEnabled) {
            onUpdateDraft(draft.copy(broadcastSoundEnabled = it))
        }

        OutlinedTextField(
            value = draft.broadcastNotificationTitle,
            onValueChange = { onUpdateDraft(draft.copy(broadcastNotificationTitle = it)) },
            label = { Text("Broadcast Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.broadcastNotificationBody,
            onValueChange = { onUpdateDraft(draft.copy(broadcastNotificationBody = it)) },
            label = { Text("Broadcast Message Body") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )

        SliderWithStepper(
            label = "Schedule Delay (0 = Immediate)",
            value = delayMinutes,
            valueRange = 0..1440,
            step = 5,
            valueSuffix = "m",
            onValueChange = { mins ->
                delayMinutes = mins
                val targetMs = if (mins > 0) System.currentTimeMillis() + mins * 60_000L else 0L
                onUpdateDraft(draft.copy(broadcastScheduleMs = targetMs))
            }
        )

        if (draft.broadcastScheduleMs > System.currentTimeMillis()) {
            val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            Text(
                text = "Scheduled for: ${fmt.format(Date(draft.broadcastScheduleMs))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val channel = if (draft.broadcastSoundEnabled) {
                        NotificationHelper.CHANNEL_BROADCAST_SOUND
                    } else if (draft.broadcastChannelType == "REMINDERS") {
                        NotificationHelper.CHANNEL_REMINDERS
                    } else {
                        NotificationHelper.CHANNEL_CLUB
                    }
                    NotificationHelper.showSystemNotification(
                        context = context,
                        channelId = channel,
                        notificationId = 7777,
                        title = draft.broadcastNotificationTitle.ifBlank { "GymChal Announcement" },
                        body = draft.broadcastNotificationBody.ifBlank { "New club update available." },
                        playSound = draft.broadcastSoundEnabled
                    )
                    onFeedback("Test push notification dispatched.")
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Test Here")
            }

            Button(
                onClick = {
                    val scheduledMs = if (delayMinutes > 0) {
                        System.currentTimeMillis() + delayMinutes * 60_000L
                    } else 0L
                    val updated = draft.copy(
                        broadcastId = "bc_${UUID.randomUUID().toString().take(8)}",
                        broadcastScheduleMs = scheduledMs
                    )
                    onUpdateDraft(updated)
                    onPublishImmediate(updated)
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (delayMinutes > 0) "Schedule Live" else "Push Live")
            }
        }
    }
}

@Composable
internal fun StudioSwitchRow(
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
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
