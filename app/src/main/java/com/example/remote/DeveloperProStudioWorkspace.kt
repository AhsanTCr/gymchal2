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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.LeaderboardStatDoc
import com.example.ui.theme.LocalGymSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioProWorkspacePane(
    draft: RemoteControlConfig,
    clubMembers: List<LeaderboardStatDoc>,
    isCloudPublishAuthorized: Boolean,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onPublishImmediate: (RemoteControlConfig) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val pro = draft.proConfig
    var newPerkText by remember { mutableStateOf("") }
    var manualProUid by remember { mutableStateOf("") }
    var memberQuery by remember { mutableStateOf("") }
    var inlineProStatus by remember { mutableStateOf<String?>(null) }
    var selectedCauseTrigger by remember { mutableStateOf(ProRestrictionTrigger.AI_DAILY_LIMIT) }

    val updatePro: (ProUpgradeConfig) -> Unit = { updatedPro ->
        onUpdateDraft(draft.copy(proConfig = updatedPro))
    }

    StudioSectionCard(
        title = "Two-Part Upgrade Popup (Cause → Auto-Open Plans)",
        subtitle = "Part 1 shows what limit/cause triggered Pro, with a button + countdown that auto-opens Part 2 after the delay"
    ) {
        StudioSwitchRow("Enable Upgrade to Pro Popups", pro.enabled) {
            updatePro(pro.copy(enabled = it))
        }
        StudioSwitchRow("Two-Part Mode (Part 1 Cause → Part 2 Plans)", pro.twoPartModeEnabled) {
            updatePro(pro.copy(twoPartModeEnabled = it))
        }

        if (pro.twoPartModeEnabled) {
            SliderWithStepper(
                label = "Auto-Open Delay (0 = tap button only)",
                value = pro.stageOneAutoAdvanceSeconds,
                valueRange = 0..15,
                step = 1,
                valueSuffix = "s",
                onValueChange = { updatePro(pro.copy(stageOneAutoAdvanceSeconds = it)) }
            )
            OutlinedTextField(
                value = pro.stageOneBadgeLabel,
                onValueChange = { updatePro(pro.copy(stageOneBadgeLabel = it)) },
                label = { Text("Part 1 Badge Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.stageOneButtonLabel,
                onValueChange = { updatePro(pro.copy(stageOneButtonLabel = it)) },
                label = { Text("Part 1 Button Below Cause") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.stageOneDismissLabel,
                onValueChange = { updatePro(pro.copy(stageOneDismissLabel = it)) },
                label = { Text("Part 1 Dismiss Label (blank = icon only)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.stageOneFallbackTitle,
                onValueChange = { updatePro(pro.copy(stageOneFallbackTitle = it)) },
                label = { Text("Generic Cause Title (when no trigger specified)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.stageOneFallbackMessage,
                onValueChange = { updatePro(pro.copy(stageOneFallbackMessage = it)) },
                label = { Text("Generic Cause Message") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                DeveloperControlStore.setLocalPreview(draft)
                DeveloperControlStore.openProUpgradePopup(
                    trigger = selectedCauseTrigger,
                    isPreviewFromStudio = true
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("dev_studio_preview_pro_popup_button")
        ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Preview 2-Part Popup (${selectedCauseTrigger.label})")
        }
    }

    StudioSectionCard(
        title = "Part 2: Pro Plans & Branding",
        subtitle = "Customize every headline, button, payment heading, accent & outside-tap rule on Part 2"
    ) {
        OutlinedTextField(
            value = pro.badgeLabel,
            onValueChange = { updatePro(pro.copy(badgeLabel = it)) },
            label = { Text("Badge Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.priceTag,
            onValueChange = { updatePro(pro.copy(priceTag = it)) },
            label = { Text("Price Tag (Optional, e.g. Rs. 500/mo)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.title,
            onValueChange = { updatePro(pro.copy(title = it)) },
            label = { Text("Popup Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.subtitle,
            onValueChange = { updatePro(pro.copy(subtitle = it)) },
            label = { Text("Popup Subtitle") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.paymentSectionTitle,
            onValueChange = { updatePro(pro.copy(paymentSectionTitle = it)) },
            label = { Text("Payment Section Heading") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.ctaLabel,
            onValueChange = { updatePro(pro.copy(ctaLabel = it)) },
            label = { Text("Upgrade Button Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.maybeLaterLabel,
            onValueChange = { updatePro(pro.copy(maybeLaterLabel = it)) },
            label = { Text("Dismiss Button Text (e.g. Maybe Later)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pro.whatsAppPrefillMessage,
            onValueChange = { updatePro(pro.copy(whatsAppPrefillMessage = it)) },
            label = { Text("WhatsApp Prefill Message") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Pro Popup Accent",
            selectedHex = pro.accentHex,
            onHexChange = { updatePro(pro.copy(accentHex = it)) }
        )
        StudioSwitchRow("Allow Tap Outside to Dismiss", pro.dismissOnOutsideTap) {
            updatePro(pro.copy(dismissOnOutsideTap = it))
        }
    }

    StudioSectionCard(
        title = "What's Included in Pro (${pro.perks.size} items)",
        subtitle = "Shown directly above the Upgrade button — edit, add, or remove lines anytime"
    ) {
        OutlinedTextField(
            value = pro.perksHeader,
            onValueChange = { updatePro(pro.copy(perksHeader = it)) },
            label = { Text("Checklist Header") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        pro.perks.forEachIndexed { index, perkLine ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = perkLine,
                    onValueChange = { edited ->
                        val next = pro.perks.toMutableList()
                        next[index] = edited
                        updatePro(pro.copy(perks = next))
                    },
                    label = { Text("Perk ${index + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val next = pro.perks.toMutableList().also { it.removeAt(index) }
                        updatePro(pro.copy(perks = next))
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dev_studio_remove_perk_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Remove perk ${index + 1}",
                        tint = semantic.alertCoral
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newPerkText,
                onValueChange = { newPerkText = it },
                label = { Text("Add New Pro Benefit") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val clean = newPerkText.trim()
                    if (clean.isNotBlank()) {
                        updatePro(pro.copy(perks = pro.perks + clean))
                        newPerkText = ""
                    }
                },
                enabled = newPerkText.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("dev_studio_add_perk_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text("Add")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = { updatePro(pro.copy(perks = ProUpgradeConfig.DEFAULT_PERKS)) }
            ) {
                Text("Reset Default Perks")
            }
        }
    }

    StudioSectionCard(
        title = "Trigger Points & Part 1 Cause Copy",
        subtitle = "Toggle each limit trigger and customize the exact Part 1 cause text shown before Upgrade Plans"
    ) {
        ProRestrictionTrigger.entries.forEach { trigger ->
            val enabledForTrigger = pro.enabledTriggerKeys.any { it.equals(trigger.key, ignoreCase = true) }
            StudioSwitchRow(trigger.label, enabledForTrigger) { checked ->
                val next = if (checked) {
                    (pro.enabledTriggerKeys + trigger.key).distinct()
                } else {
                    pro.enabledTriggerKeys.filterNot { it.equals(trigger.key, ignoreCase = true) }
                }
                updatePro(pro.copy(enabledTriggerKeys = next))
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "Edit Part 1 Cause Text Per Trigger",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProRestrictionTrigger.entries.forEach { trigger ->
                FilterChip(
                    selected = selectedCauseTrigger == trigger,
                    onClick = { selectedCauseTrigger = trigger },
                    label = { Text(trigger.label) }
                )
            }
        }

        val currentTitleValue = pro.triggerCustomTitles[selectedCauseTrigger.key]
            ?: selectedCauseTrigger.defaultReasonTitle
        val currentMessageValue = pro.triggerCustomMessages[selectedCauseTrigger.key]
            ?: selectedCauseTrigger.defaultReasonMessage

        OutlinedTextField(
            value = currentTitleValue,
            onValueChange = { nextTitle ->
                val nextMap = pro.triggerCustomTitles.toMutableMap().apply {
                    put(selectedCauseTrigger.key, nextTitle)
                }
                updatePro(pro.copy(triggerCustomTitles = nextMap))
            },
            label = { Text("Cause Title (${selectedCauseTrigger.label})") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = currentMessageValue,
            onValueChange = { nextMsg ->
                val nextMap = pro.triggerCustomMessages.toMutableMap().apply {
                    put(selectedCauseTrigger.key, nextMsg)
                }
                updatePro(pro.copy(triggerCustomMessages = nextMap))
            },
            label = { Text("Cause Explanation (${selectedCauseTrigger.label})") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    DeveloperControlStore.setLocalPreview(draft)
                    DeveloperControlStore.openProUpgradePopup(
                        trigger = selectedCauseTrigger,
                        isPreviewFromStudio = true
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Preview This Cause")
            }
            TextButton(
                onClick = {
                    val nextTitles = pro.triggerCustomTitles.toMutableMap().apply { remove(selectedCauseTrigger.key) }
                    val nextMsgs = pro.triggerCustomMessages.toMutableMap().apply { remove(selectedCauseTrigger.key) }
                    updatePro(pro.copy(triggerCustomTitles = nextTitles, triggerCustomMessages = nextMsgs))
                }
            ) {
                Text("Reset Cause Copy")
            }
        }
    }

    StudioSectionCard(
        title = "Payment Options & Receipt Follow-Up Popup",
        subtitle = "Full control over payment rows & the one-time 'Have you paid?' popup on next app open"
    ) {
        StudioSwitchRow("Show JazzCash in Pro Popup", pro.showJazzCash) {
            updatePro(pro.copy(showJazzCash = it))
        }
        StudioSwitchRow("Show EasyPaisa in Pro Popup", pro.showEasyPaisa) {
            updatePro(pro.copy(showEasyPaisa = it))
        }
        StudioSwitchRow("Show UPI in Pro Popup", pro.showUpi) {
            updatePro(pro.copy(showUpi = it))
        }
        StudioSwitchRow("Show WhatsApp Direct Row", pro.showWhatsApp) {
            updatePro(pro.copy(showWhatsApp = it))
        }
        StudioSwitchRow("Show Support Link Row", pro.showSupportLink) {
            updatePro(pro.copy(showSupportLink = it))
        }
        StudioSwitchRow("One-Time 'Have You Paid?' Follow-Up", pro.paymentProofFollowUpEnabled) {
            updatePro(pro.copy(paymentProofFollowUpEnabled = it))
        }
        if (pro.paymentProofFollowUpEnabled) {
            AccentSwatchSelector(
                label = "Follow-Up Popup Accent",
                selectedHex = pro.paymentProofAccentHex,
                onHexChange = { updatePro(pro.copy(paymentProofAccentHex = it)) }
            )
            OutlinedTextField(
                value = pro.paymentProofPromptTitle,
                onValueChange = { updatePro(pro.copy(paymentProofPromptTitle = it)) },
                label = { Text("Follow-Up Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofPromptMessage,
                onValueChange = { updatePro(pro.copy(paymentProofPromptMessage = it)) },
                label = { Text("Follow-Up Message") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofButtonLabel,
                onValueChange = { updatePro(pro.copy(paymentProofButtonLabel = it)) },
                label = { Text("WhatsApp Photo Button Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofSecondaryLabel,
                onValueChange = { updatePro(pro.copy(paymentProofSecondaryLabel = it)) },
                label = { Text("Secondary WhatsApp Chat Button (blank = hide)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofDismissLabel,
                onValueChange = { updatePro(pro.copy(paymentProofDismissLabel = it)) },
                label = { Text("Dismiss Button Text") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofProPrefill,
                onValueChange = { updatePro(pro.copy(paymentProofProPrefill = it)) },
                label = { Text("Pro Receipt WhatsApp Prefill") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pro.paymentProofDonatePrefill,
                onValueChange = { updatePro(pro.copy(paymentProofDonatePrefill = it)) },
                label = { Text("Donate Receipt WhatsApp Prefill") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    DeveloperControlStore.setLocalPreview(draft)
                    DeveloperControlStore.openPaymentProofPreview()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dev_studio_preview_receipt_popup_button")
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Preview Receipt Follow-Up Popup")
            }
        }
    }

    StudioSectionCard(
        title = "Pro Members (${draft.proMemberUserIds.size} active)",
        subtitle = "Pro members bypass AI limits, model lock, AI pause, chat edit limit, read-only lounge, and construction blur"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualProUid,
                onValueChange = { manualProUid = it },
                label = { Text("Grant Pro by Member UID") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val clean = manualProUid.trim()
                    if (clean.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val updated = draft.copy(
                            proMemberUserIds = (draft.proMemberUserIds + clean).distinct()
                        )
                        manualProUid = ""
                        inlineProStatus = "Granted Pro to UID ${clean.take(12)}."
                        onUpdateDraft(updated)
                        if (isCloudPublishAuthorized) {
                            onPublishImmediate(updated)
                        }
                    }
                },
                enabled = manualProUid.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("dev_studio_grant_pro_uid_button")
            ) {
                Text("Grant")
            }
        }

        OutlinedTextField(
            value = memberQuery,
            onValueChange = { memberQuery = it },
            label = { Text("Search Club Members") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (memberQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { memberQuery = "" },
                        modifier = Modifier.testTag("dev_studio_clear_member_search")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear member search"
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_studio_member_search_input")
        )

        if (!inlineProStatus.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.activeGreenContainer,
                border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = inlineProStatus.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = semantic.activeGreen,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        val filteredMembers = remember(clubMembers, memberQuery) {
            val q = memberQuery.trim().lowercase()
            if (q.isBlank()) clubMembers.take(25)
            else clubMembers.filter {
                it.memberName.lowercase().contains(q) ||
                    it.handle.orEmpty().lowercase().contains(q) ||
                    it.userId.lowercase().contains(q)
            }.take(25)
        }

        if (filteredMembers.isEmpty()) {
            Text(
                text = "No matching members found.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredMembers.forEach { member ->
                val isPro = member.userId in draft.proMemberUserIds
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (isPro) {
                        BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f))
                    } else null,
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = member.memberName.ifBlank { "Club Member" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isPro) {
                                    Surface(
                                        shape = CircleShape,
                                        color = semantic.warningAmberContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WorkspacePremium,
                                                contentDescription = null,
                                                tint = semantic.warningAmber,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "PRO",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = semantic.warningAmber
                                            )
                                        }
                                    }
                                }
                            }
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
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val next = if (isPro) {
                                    draft.proMemberUserIds - member.userId
                                } else {
                                    (draft.proMemberUserIds + member.userId).distinct()
                                }
                                val updated = draft.copy(proMemberUserIds = next)
                                val nameLabel = member.memberName.ifBlank { member.userId.take(10) }
                                inlineProStatus = if (isPro) {
                                    "Revoked Pro from $nameLabel."
                                } else {
                                    "Granted Pro to $nameLabel."
                                }
                                onUpdateDraft(updated)
                                if (isCloudPublishAuthorized) {
                                    onPublishImmediate(updated)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isPro) semantic.alertCoral else semantic.warningAmber
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(if (isPro) "Revoke" else "Grant Pro")
                        }
                    }
                }
            }
        }
    }
}
