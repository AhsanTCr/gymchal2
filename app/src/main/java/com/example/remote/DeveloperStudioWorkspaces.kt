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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.database.ClubChatMessageDoc
import com.example.database.LeaderboardStatDoc
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateManagerState
import com.example.utils.NotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioScreenAndBannerPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    Text(
        text = "Custom Promotional Banner Builder",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = draft.promoBannerCtaLabel,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerCtaLabel = it)) },
            label = { Text("CTA Button Label") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = draft.promoBannerAccentHex,
            onValueChange = { onUpdateDraft(draft.copy(promoBannerAccentHex = it)) },
            label = { Text("Accent Hex (#0EA5E9)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
    OutlinedTextField(
        value = draft.promoBannerActionUrl,
        onValueChange = { onUpdateDraft(draft.copy(promoBannerActionUrl = it)) },
        label = { Text("Tap URL or WhatsApp Link (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    if (draft.promoBannerTitle.isNotBlank() || draft.promoBannerSubtitle.isNotBlank()) {
        Text(
            text = "Live Banner Preview",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        RemoteCustomPromoBannerCard(
            config = draft.copy(promoBannerEnabled = true),
            onActionClick = {}
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Text(
        text = "Theme Accent Override",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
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

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Text(
        text = "Deep Per-Screen Live Copy & Layout Overrides",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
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
    OutlinedTextField(
        value = draft.qrScreenSubtitleOverride,
        onValueChange = { onUpdateDraft(draft.copy(qrScreenSubtitleOverride = it)) },
        label = { Text("QR Entrance Subtitle Override") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.membershipNoticeOverride,
        onValueChange = { onUpdateDraft(draft.copy(membershipNoticeOverride = it)) },
        label = { Text("Membership Notice Banner Text") },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.leaderboardHeaderOverride,
        onValueChange = { onUpdateDraft(draft.copy(leaderboardHeaderOverride = it)) },
        label = { Text("Leaderboard Header Note") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.nutritionTipOverride,
        onValueChange = { onUpdateDraft(draft.copy(nutritionTipOverride = it)) },
        label = { Text("Nutrition Screen Tip Override") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.chatLoungeNoticeOverride,
        onValueChange = { onUpdateDraft(draft.copy(chatLoungeNoticeOverride = it)) },
        label = { Text("Club Lounge Top Rules Notice") },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.profileNoticeOverride,
        onValueChange = { onUpdateDraft(draft.copy(profileNoticeOverride = it)) },
        label = { Text("Profile Screen Custom Notice") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = semantic.infoCyanContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Leave any per-screen override blank to keep the default dynamic copy.",
            style = MaterialTheme.typography.labelSmall,
            color = semantic.infoCyan,
            modifier = Modifier.padding(10.dp)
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

    Text(
        text = "Club Lounge Moderation & Rules",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    StudioSwitchRow("Club Lounge Read-Only Mode (Owner/Admin Only)", draft.clubChatReadOnlyMode) {
        onUpdateDraft(draft.copy(clubChatReadOnlyMode = it))
    }
    OutlinedTextField(
        value = draft.clubChatPinnedNotice,
        onValueChange = { onUpdateDraft(draft.copy(clubChatPinnedNotice = it)) },
        label = { Text("Club Lounge Moderator Notice") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.maxChatEditMinutes.toString(),
        onValueChange = { v ->
            val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 10
            onUpdateDraft(draft.copy(maxChatEditMinutes = parsed.coerceIn(1, 1440)))
        },
        label = { Text("Chat Message Edit Window (Min)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Club Lounge Messages (${clubMessages.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Tap trash to delete any club message permanently",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Text(
        text = "Global Chat Block / Unblock Members (${draft.blockedChatUserIds.size} blocked)",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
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

    Text(
        text = "Forced GitHub Update & Cache",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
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

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Live JSON Backup & Import",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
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

@Composable
internal fun StudioBroadcastPane(
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    var useClubChannel by remember { mutableStateOf(true) }

    Text(
        text = "Push Notification & Broadcast Studio",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = useClubChannel,
            onClick = { useClubChannel = true },
            label = { Text("Club Channel") }
        )
        FilterChip(
            selected = !useClubChannel,
            onClick = { useClubChannel = false },
            label = { Text("Reminder Channel") }
        )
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
    Button(
        onClick = {
            NotificationHelper.showSystemNotification(
                context = context,
                channelId = if (useClubChannel) NotificationHelper.CHANNEL_CLUB else NotificationHelper.CHANNEL_REMINDERS,
                notificationId = 7777,
                title = draft.broadcastNotificationTitle.ifBlank { "GymChal Announcement" },
                body = draft.broadcastNotificationBody.ifBlank { "New club update available." }
            )
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text("Dispatch Test Push Now")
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
