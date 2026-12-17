package com.example.remote

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

    val updatePro: (ProUpgradeConfig) -> Unit = { updatedPro ->
        onUpdateDraft(draft.copy(proConfig = updatedPro))
    }

    StudioSectionCard(
        title = "Upgrade to Pro Popup",
        subtitle = "Customize copy, theme, and live preview of the Pro upgrade dialog"
    ) {
        StudioSwitchRow("Enable Upgrade to Pro Popups", pro.enabled) {
            updatePro(pro.copy(enabled = it))
        }

        OutlinedButton(
            onClick = {
                DeveloperControlStore.setLocalPreview(draft)
                DeveloperControlStore.openProUpgradePopup(
                    trigger = ProRestrictionTrigger.AI_DAILY_LIMIT,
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
            Text("Preview Pro Upgrade Popup")
        }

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
            value = pro.ctaLabel,
            onValueChange = { updatePro(pro.copy(ctaLabel = it)) },
            label = { Text("Upgrade Button Text") },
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
        title = "Restriction Trigger Points",
        subtitle = "Choose which member limits pop up Upgrade to Pro automatically"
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
    }

    StudioSectionCard(
        title = "Payment Options & Next-Open Receipt Prompt",
        subtitle = "Show payment accounts inside Pro popup & ask once on next app open after Pro/Donate taps"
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
