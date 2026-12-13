package com.example.remote

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioOverlaysPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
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
                onClick = { onUpdateDraft(draft.copy(overlayMode = mode)) },
                label = { Text(mode.label) }
            )
        }
    }
    OutlinedTextField(
        value = draft.overlayTitle,
        onValueChange = { onUpdateDraft(draft.copy(overlayTitle = it)) },
        label = { Text("Overlay Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.overlayMessage,
        onValueChange = { onUpdateDraft(draft.copy(overlayMessage = it)) },
        label = { Text("Overlay Message") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
    StudioSwitchRow("Show WhatsApp CTA button", draft.showWhatsAppOnLock) {
        onUpdateDraft(draft.copy(showWhatsAppOnLock = it))
    }
    if (draft.showWhatsAppOnLock) {
        OutlinedTextField(
            value = draft.overlayButtonLabel,
            onValueChange = { onUpdateDraft(draft.copy(overlayButtonLabel = it)) },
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
            onUpdateDraft(draft.copy(overlayScheduleStartMs = 0L, overlayScheduleEndMs = 0L))
        }) { Text("Always") }
        OutlinedButton(onClick = {
            val now = System.currentTimeMillis()
            onUpdateDraft(draft.copy(overlayScheduleStartMs = now, overlayScheduleEndMs = now + 15 * 60_000L))
        }) { Text("Next 15m") }
        OutlinedButton(onClick = {
            val now = System.currentTimeMillis()
            onUpdateDraft(draft.copy(overlayScheduleStartMs = now, overlayScheduleEndMs = now + 60 * 60_000L))
        }) { Text("Next 1h") }
        OutlinedButton(onClick = {
            val now = System.currentTimeMillis()
            onUpdateDraft(draft.copy(overlayScheduleStartMs = now, overlayScheduleEndMs = now + 24 * 60 * 60_000L))
        }) { Text("Next 24h") }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    StudioSwitchRow("Top Announcement Ticker", draft.tickerEnabled) {
        onUpdateDraft(draft.copy(tickerEnabled = it))
    }
    OutlinedTextField(
        value = draft.tickerText,
        onValueChange = { onUpdateDraft(draft.copy(tickerText = it)) },
        label = { Text("Ticker Banner Text") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioPopupsPane(
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onDismissStudio: () -> Unit
) {
    var popupEditorTab by remember { mutableIntStateOf(0) } // 0 = Donate, 1 = Tell Us

    Text(
        text = "Popup Display Strategy",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PopupDisplayMode.entries.forEach { mode ->
            FilterChip(
                selected = draft.popupMode == mode,
                onClick = { onUpdateDraft(draft.copy(popupMode = mode)) },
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
        onUpdateDraft(
            if (popupEditorTab == 0) draft.copy(donatePopup = updated)
            else draft.copy(tellUsPopup = updated)
        )
    }

    StudioSwitchRow("Popup Enabled", editing.enabled) {
        updateEditing(editing.copy(enabled = it))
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
            value = editing.primaryButtonLabel,
            onValueChange = { updateEditing(editing.copy(primaryButtonLabel = it)) },
            label = { Text("Primary CTA Override") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = editing.accentHex,
            onValueChange = { updateEditing(editing.copy(accentHex = it)) },
            label = { Text("Popup Accent Hex") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
    if (popupEditorTab == 1) {
        OutlinedTextField(
            value = editing.secondaryButtonLabel,
            onValueChange = { updateEditing(editing.copy(secondaryButtonLabel = it)) },
            label = { Text("Secondary Link Label Override") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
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

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        text = "Donate Payment Slot Visibility",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    StudioSwitchRow("Show JazzCash in Donate Popup", draft.showJazzCashInPopup) {
        onUpdateDraft(draft.copy(showJazzCashInPopup = it))
    }
    StudioSwitchRow("Show EasyPaisa in Donate Popup", draft.showEasyPaisaInPopup) {
        onUpdateDraft(draft.copy(showEasyPaisaInPopup = it))
    }
    StudioSwitchRow("Show UPI ID in Donate Popup", draft.showUpiInPopup) {
        onUpdateDraft(draft.copy(showUpiInPopup = it))
    }
    StudioSwitchRow("Show WhatsApp Row in Popups", draft.showWhatsAppInPopup) {
        onUpdateDraft(draft.copy(showWhatsAppInPopup = it))
    }
    StudioSwitchRow("Show Support Link in Donate Popup", draft.showSupportLinkInPopup) {
        onUpdateDraft(draft.copy(showSupportLinkInPopup = it))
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
                onDismissStudio()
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

@Composable
internal fun StudioBrandingPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    Text(
        text = "Creator Branding, Club Name & Payment Slots",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    OutlinedTextField(
        value = draft.clubDisplayNameOverride,
        onValueChange = { onUpdateDraft(draft.copy(clubDisplayNameOverride = it)) },
        label = { Text("Club Display Name Override (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.creatorName,
        onValueChange = { onUpdateDraft(draft.copy(creatorName = it)) },
        label = { Text("Creator Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.creatorHandle,
        onValueChange = { onUpdateDraft(draft.copy(creatorHandle = it)) },
        label = { Text("Creator Handle") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.creatorTagline,
        onValueChange = { onUpdateDraft(draft.copy(creatorTagline = it)) },
        label = { Text("Tagline") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.jazzCashNumber,
        onValueChange = { onUpdateDraft(draft.copy(jazzCashNumber = it)) },
        label = { Text("JazzCash Number") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.whatsAppNumber,
        onValueChange = { onUpdateDraft(draft.copy(whatsAppNumber = it)) },
        label = { Text("WhatsApp Number") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.easyPaisaNumber,
        onValueChange = { onUpdateDraft(draft.copy(easyPaisaNumber = it)) },
        label = { Text("EasyPaisa (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.upiId,
        onValueChange = { onUpdateDraft(draft.copy(upiId = it)) },
        label = { Text("UPI ID (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.supportLink,
        onValueChange = { onUpdateDraft(draft.copy(supportLink = it)) },
        label = { Text("Support Link (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.githubUrl,
        onValueChange = { onUpdateDraft(draft.copy(githubUrl = it)) },
        label = { Text("GitHub URL") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.instagramUrl,
        onValueChange = { onUpdateDraft(draft.copy(instagramUrl = it)) },
        label = { Text("Instagram URL") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun StudioBusinessPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    Text(
        text = "Business, Fee & Entrance QR Rules",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    OutlinedTextField(
        value = draft.monthlyFeeAmount.toString(),
        onValueChange = { v ->
            val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 3000
            onUpdateDraft(draft.copy(monthlyFeeAmount = parsed.coerceIn(0, 100000)))
        },
        label = { Text("Monthly Fee Amount") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.membershipGraceDays.toString(),
        onValueChange = { v ->
            val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 3
            onUpdateDraft(draft.copy(membershipGraceDays = parsed.coerceIn(0, 30)))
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
            onUpdateDraft(draft.copy(qrRefreshSeconds = parsed.coerceIn(5, 120)))
        },
        label = { Text("QR Code Rotation Interval (Sec)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    StudioSwitchRow("Allow Offline Guest Mode", draft.allowOfflineGuestMode) {
        onUpdateDraft(draft.copy(allowOfflineGuestMode = it))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioFeaturesAndAiPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    Text(
        text = "Remote Module Feature Toggles",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    StudioSwitchRow("Member Chat & Lounge", draft.featureChatEnabled) {
        onUpdateDraft(draft.copy(featureChatEnabled = it))
    }
    StudioSwitchRow("QR Gym Check-In", draft.featureQrCheckInEnabled) {
        onUpdateDraft(draft.copy(featureQrCheckInEnabled = it))
    }
    StudioSwitchRow("Leaderboard & Ranks", draft.featureLeaderboardEnabled) {
        onUpdateDraft(draft.copy(featureLeaderboardEnabled = it))
    }
    StudioSwitchRow("Daily Nutrition & Goals", draft.featureNutritionEnabled) {
        onUpdateDraft(draft.copy(featureNutritionEnabled = it))
    }
    StudioSwitchRow("Timed Promotional Popups", draft.featurePopupsEnabled) {
        onUpdateDraft(draft.copy(featurePopupsEnabled = it))
    }
    StudioSwitchRow("Forced App Updates Gate", draft.featureUpdatesEnabled) {
        onUpdateDraft(draft.copy(featureUpdatesEnabled = it))
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        text = "Dual-Provider Creator AI Assistant (Gemini + Groq)",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    StudioSwitchRow("Enable Creator & Club AI Assistant", draft.aiAssistantEnabled) {
        onUpdateDraft(draft.copy(aiAssistantEnabled = it))
    }
    StudioSwitchRow("Allow Members to Switch Gemini / Groq", draft.allowMemberAiSwitch) {
        onUpdateDraft(draft.copy(allowMemberAiSwitch = it))
    }

    Text(
        text = "Default AI Engine",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = draft.resolvedDefaultAiProvider() == "GEMINI",
            onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GEMINI")) },
            label = { Text("Gemini (Firebase AI)") }
        )
        FilterChip(
            selected = draft.resolvedDefaultAiProvider() == "GROQ",
            onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GROQ")) },
            label = { Text("Groq (Llama / Gemma)") }
        )
    }

    OutlinedTextField(
        value = draft.aiAssistantName,
        onValueChange = { onUpdateDraft(draft.copy(aiAssistantName = it)) },
        label = { Text("Assistant Display Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.aiWelcomeMessage,
        onValueChange = { onUpdateDraft(draft.copy(aiWelcomeMessage = it)) },
        label = { Text("AI Welcome Greeting") },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.creatorAiKnowledge,
        onValueChange = { onUpdateDraft(draft.copy(creatorAiKnowledge = it)) },
        label = { Text("About Me & Creator Knowledge Base (Live Synced)") },
        placeholder = { Text("Bio, projects, gym timings, pricing details, FAQ for members...") },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = draft.aiSystemPromptOverride,
        onValueChange = { onUpdateDraft(draft.copy(aiSystemPromptOverride = it)) },
        label = { Text("AI System Prompt / Persona Override") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )

    Text(
        text = "Groq Model Preset",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "gemma2-9b-it"
        ).forEach { modelId ->
            FilterChip(
                selected = draft.groqModel == modelId,
                onClick = { onUpdateDraft(draft.copy(groqModel = modelId)) },
                label = { Text(modelId) }
            )
        }
    }
    OutlinedTextField(
        value = draft.groqApiKeyOverride,
        onValueChange = { onUpdateDraft(draft.copy(groqApiKeyOverride = it)) },
        label = { Text("Live Groq Key Override (Optional — else Secrets key)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = draft.dailyAiMessageLimit.toString(),
            onValueChange = { v ->
                val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 15
                onUpdateDraft(draft.copy(dailyAiMessageLimit = parsed.coerceIn(1, 500)))
            },
            label = { Text("Daily Limit") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = draft.aiRateLimitSeconds.toString(),
            onValueChange = { v ->
                val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 4
                onUpdateDraft(draft.copy(aiRateLimitSeconds = parsed.coerceIn(1, 60)))
            },
            label = { Text("Cooldown (s)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = draft.aiMaxReplyTokens.toString(),
            onValueChange = { v ->
                val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 600
                onUpdateDraft(draft.copy(aiMaxReplyTokens = parsed.coerceIn(100, 4096)))
            },
            label = { Text("Max Tokens") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}
