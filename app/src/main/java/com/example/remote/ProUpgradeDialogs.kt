package com.example.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.features.profile.PaymentMethodsList
import com.example.features.profile.buildWhatsAppUrl
import com.example.features.profile.copyTextToClipboard
import com.example.features.profile.openExternalLink
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

@Composable
fun ProUpgradePopupDialog(
    request: ProUpgradeRequest,
    remoteConfig: RemoteControlConfig,
    currentUid: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val semantic = LocalGymSemanticColors.current
    val proConfig = remoteConfig.proConfig
    val accent = remember(proConfig.accentHex) {
        parseHexColorOrNull(proConfig.accentHex)
    } ?: semantic.warningAmber

    val recordProIntent = {
        if (!request.isPreviewFromStudio) {
            PaymentProofFollowUpPrefs.recordPaymentIntent(
                context = context,
                uid = currentUid,
                source = PaymentFollowUpSource.PRO
            )
        }
    }

    val perks = remember(proConfig.perks) { proConfig.resolvedPerks() }
    val reasonTitle = request.customReasonTitle?.takeIf { it.isNotBlank() }
        ?: request.trigger?.let { proConfig.resolvedTriggerTitle(it) }
        ?: proConfig.stageOneFallbackTitle.ifBlank { "Pro Access Required" }
    val reasonMessage = request.customReasonMessage?.takeIf { it.isNotBlank() }
        ?: request.trigger?.let { proConfig.resolvedTriggerMessage(it) }
        ?: proConfig.stageOneFallbackMessage.ifBlank {
            "This feature uses GymChal Pro benefits. Continue to view Pro options."
        }

    val startInStageOne = proConfig.twoPartModeEnabled
    val autoAdvanceSeconds = proConfig.stageOneAutoAdvanceSeconds.coerceIn(0, 15)

    var currentStage by remember(request, startInStageOne) {
        mutableIntStateOf(if (startInStageOne) 1 else 2)
    }
    var stageOneSecondsLeft by remember(request, autoAdvanceSeconds, startInStageOne) {
        mutableIntStateOf(autoAdvanceSeconds)
    }

    LaunchedEffect(request, currentStage, autoAdvanceSeconds, startInStageOne) {
        if (currentStage == 1 && autoAdvanceSeconds > 0) {
            stageOneSecondsLeft = autoAdvanceSeconds
            while (stageOneSecondsLeft > 0) {
                delay(1000L)
                stageOneSecondsLeft -= 1
            }
            currentStage = 2
        }
    }

    val countdownFraction by animateFloatAsState(
        targetValue = if (autoAdvanceSeconds <= 0) {
            1f
        } else {
            ((autoAdvanceSeconds - stageOneSecondsLeft).toFloat() / autoAdvanceSeconds.toFloat())
                .coerceIn(0f, 1f)
        },
        animationSpec = tween(durationMillis = 420),
        label = "pro_stage_one_progress"
    )

    val hasPaymentSlots =
        (proConfig.showJazzCash && remoteConfig.jazzCashNumber.isNotBlank()) ||
            (proConfig.showEasyPaisa && remoteConfig.easyPaisaNumber.isNotBlank()) ||
            (proConfig.showUpi && remoteConfig.upiId.isNotBlank()) ||
            (proConfig.showWhatsApp && remoteConfig.whatsAppNumber.isNotBlank()) ||
            (proConfig.showSupportLink && remoteConfig.supportLink.isNotBlank())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = proConfig.dismissOnOutsideTap
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .imePadding()
                .testTag("pro_upgrade_popup_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
            tonalElevation = 10.dp
        ) {
            AnimatedContent(
                targetState = currentStage,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                        .togetherWith(fadeOut(tween(160)))
                },
                label = "pro_two_stage_transition"
            ) { stage ->
                if (stage == 1) {
                    // PART 1: Cause / Limit Notice + Tap or Auto-Open after >3s
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                            .testTag("pro_upgrade_stage_one"),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockClock,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = proConfig.stageOneBadgeLabel.ifBlank { "LIMIT NOTICE" },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = reasonTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pro_upgrade_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Pro limit notice"
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pro_upgrade_reason_card")
                        ) {
                            Text(
                                text = reasonMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        if (autoAdvanceSeconds > 0) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pro_upgrade_stage_one_countdown")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Opening Pro options automatically...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${stageOneSecondsLeft.coerceAtLeast(1)}s",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { countdownFraction },
                                    color = accent,
                                    trackColor = accent.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentStage = 2
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pro_upgrade_stage_one_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = proConfig.stageOneButtonLabel.ifBlank { "Unlock Pro Plans" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (proConfig.stageOneDismissLabel.isNotBlank() || request.isPreviewFromStudio) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("pro_upgrade_stage_one_dismiss")
                            ) {
                                Text(
                                    text = if (request.isPreviewFromStudio) {
                                        "Close Preview"
                                    } else {
                                        proConfig.stageOneDismissLabel
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // PART 2: Full Pro Plans, Perks, Payment & Upgrade CTA
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                            .testTag("pro_upgrade_stage_two"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.WorkspacePremium,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = accent.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = proConfig.badgeLabel.ifBlank { "GYMCHAL PRO" },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (proConfig.priceTag.isNotBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = semantic.activeGreenContainer
                                            ) {
                                                Text(
                                                    text = proConfig.priceTag,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = semantic.activeGreen,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = proConfig.title.ifBlank { "Upgrade to Pro" },
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pro_upgrade_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Pro upgrade dialog"
                                )
                            }
                        }

                        if (reasonTitle.isNotBlank() && (!startInStageOne || request.trigger != null)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accent.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pro_upgrade_reason_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = reasonTitle,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                    if (!startInStageOne && reasonMessage.isNotBlank()) {
                                        Text(
                                            text = reasonMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (proConfig.subtitle.isNotBlank()) {
                            Text(
                                text = proConfig.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (perks.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pro_upgrade_perks_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = proConfig.perksHeader.ifBlank { "What's Included in Pro" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    perks.forEachIndexed { idx, perk ->
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("pro_perk_item_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = semantic.activeGreen,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Text(
                                                text = perk,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (hasPaymentSlots) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            if (proConfig.paymentSectionTitle.isNotBlank()) {
                                Text(
                                    text = proConfig.paymentSectionTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            PaymentMethodsList(
                                remoteConfig = remoteConfig,
                                onCopyValue = { label, value ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    recordProIntent()
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = PopupTelemetryEvent.DONATE_CTA_TAP,
                                        detailLabel = "Pro Payment Copied: $label"
                                    )
                                    copyTextToClipboard(context, label, value)
                                },
                                onOpenUrl = { url ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    recordProIntent()
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = if (url.contains("wa.me", true)) {
                                            PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                        } else {
                                            PopupTelemetryEvent.SUPPORT_LINK_TAP
                                        },
                                        detailLabel = "Pro Upgrade Link"
                                    )
                                    openExternalLink(context, url)
                                },
                                showJazzCash = proConfig.showJazzCash,
                                showEasyPaisa = proConfig.showEasyPaisa,
                                showUpi = proConfig.showUpi,
                                showWhatsApp = proConfig.showWhatsApp,
                                showSupportLink = proConfig.showSupportLink
                            )
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                recordProIntent()
                                val targetUrl = when {
                                    remoteConfig.whatsAppNumber.isNotBlank() ->
                                        buildWhatsAppUrlWithPrefill(
                                            remoteConfig.whatsAppNumber,
                                            proConfig.whatsAppPrefillMessage
                                        )
                                    remoteConfig.supportLink.isNotBlank() -> remoteConfig.supportLink
                                    else -> ""
                                }
                                if (targetUrl.isNotBlank()) {
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = PopupTelemetryEvent.WHATSAPP_CTA_TAP,
                                        detailLabel = "Tapped ${proConfig.ctaLabel.ifBlank { "Upgrade to Pro" }}"
                                    )
                                    openExternalLink(context, targetUrl)
                                    onDismiss()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Send payment via the details above and message your club admin to activate Pro.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pro_upgrade_cta_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = proConfig.ctaLabel.ifBlank { "Upgrade to Pro" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pro_upgrade_later_button")
                        ) {
                            Text(
                                text = if (request.isPreviewFromStudio) {
                                    "Close Preview"
                                } else {
                                    proConfig.maybeLaterLabel.ifBlank { "Maybe Later" }
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentProofFollowUpDialog(
    source: PaymentFollowUpSource,
    remoteConfig: RemoteControlConfig,
    isPreviewFromStudio: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val semantic = LocalGymSemanticColors.current
    val proConfig = remoteConfig.proConfig
    val accent = remember(proConfig.paymentProofAccentHex) {
        parseHexColorOrNull(proConfig.paymentProofAccentHex)
    } ?: semantic.activeGreen
    val sourceLabel = if (source == PaymentFollowUpSource.PRO) "Pro Upgrade" else "Creator Donate"
    val prefillText = if (source == PaymentFollowUpSource.PRO) {
        proConfig.paymentProofProPrefill.ifBlank {
            "Assalam-o-Alaikum! Here is my GymChal Pro payment screenshot."
        }
    } else {
        proConfig.paymentProofDonatePrefill.ifBlank {
            "Assalam-o-Alaikum! Here is my GymChal Donate payment screenshot."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            shareReceiptImageToWhatsApp(
                context = context,
                imageUri = uri,
                message = prefillText
            )
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 410.dp)
                .testTag("payment_proof_followup_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = sourceLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Text(
                                text = proConfig.paymentProofPromptTitle.ifBlank { "Have you paid?" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("payment_proof_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close payment proof dialog"
                        )
                    }
                }

                Text(
                    text = proConfig.paymentProofPromptMessage.ifBlank {
                        "If you paid, select your payment receipt picture to send it on WhatsApp for quick verification."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("payment_proof_send_picture_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = proConfig.paymentProofButtonLabel.ifBlank { "Send Picture on WhatsApp" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (remoteConfig.whatsAppNumber.isNotBlank() && proConfig.paymentProofSecondaryLabel.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            openExternalLink(
                                context,
                                buildWhatsAppUrlWithPrefill(remoteConfig.whatsAppNumber, prefillText)
                            )
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("payment_proof_open_whatsapp_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(proConfig.paymentProofSecondaryLabel)
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("payment_proof_dismiss_button")
                ) {
                    Text(
                        text = if (isPreviewFromStudio) {
                            "Close Preview"
                        } else {
                            proConfig.paymentProofDismissLabel.ifBlank { "Not Now" }
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun buildWhatsAppUrlWithPrefill(rawPhone: String, message: String): String {
    val base = buildWhatsAppUrl(rawPhone)
    val cleanMsg = message.trim()
    return if (cleanMsg.isBlank()) base else "$base?text=${Uri.encode(cleanMsg)}"
}

private fun shareReceiptImageToWhatsApp(
    context: Context,
    imageUri: Uri,
    message: String
) {
    val pm = context.packageManager
    val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
    val resolvedPkg = candidates.firstOrNull { pkg ->
        val probe = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            setPackage(pkg)
        }
        pm.resolveActivity(probe, 0) != null
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, imageUri)
        putExtra(Intent.EXTRA_TEXT, message)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (resolvedPkg != null) {
            setPackage(resolvedPkg)
        }
    }

    runCatching {
        val target = if (resolvedPkg != null) {
            sendIntent
        } else {
            Intent.createChooser(sendIntent, "Send payment picture to WhatsApp")
        }
        if (context !is android.app.Activity) {
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(target)
    }.onFailure {
        Toast.makeText(
            context,
            "Unable to attach picture automatically. Opening WhatsApp instead.",
            Toast.LENGTH_SHORT
        ).show()
    }
}
