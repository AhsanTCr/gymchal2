package com.example.remote

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.database.safeFirebaseAuth
import com.example.features.profile.PaymentMethodsList
import com.example.features.profile.buildWhatsAppUrl
import com.example.features.profile.copyTextToClipboard
import com.example.features.profile.openExternalLink
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

/**
 * Timed foreground promotional popup supporting:
 * - Built-in Donate & Need-an-App popups + unlimited dynamically added custom popups
 * - Per-popup independent accent, payment slots, and dynamic extra link buttons
 * - Picture popup mode (preloaded before reveal; proportional framing within safe bounds;
 *   optionally image-only or image + text + buttons)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimedPromotionalPopupDialog(
    popup: SinglePopupConfig,
    remoteConfig: RemoteControlConfig,
    isPreviewFromStudio: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val isDonate = popup.id == "donate"
    val currentUid = remember(context) { safeFirebaseAuth(context)?.currentUser?.uid.orEmpty() }
    val recordDonateIntentIfNeeded: () -> Unit = {
        if (isDonate && !isPreviewFromStudio && currentUid.isNotBlank()) {
            PaymentProofFollowUpPrefs.recordPaymentIntent(context, currentUid, PaymentFollowUpSource.DONATE)
        }
    }
    val totalLockSec = popup.closeUnlockSeconds.coerceIn(0, 30)
    val customAccent = remember(popup.accentHex) { parseHexColorOrNull(popup.accentHex) }
    val resolvedAccent = customAccent ?: if (isDonate) {
        MaterialTheme.colorScheme.primary
    } else {
        semantic.infoCyan
    }

    var secondsLeft by remember(popup.id, totalLockSec, popup.campaignVersion, isPreviewFromStudio) {
        mutableIntStateOf(totalLockSec)
    }

    LaunchedEffect(popup.id, popup.campaignVersion, isPreviewFromStudio) {
        if (!isPreviewFromStudio) {
            DeveloperAnalyticsRepository.recordPopupEventAsync(
                context = context,
                event = if (isDonate) PopupTelemetryEvent.DONATE_IMPRESSION else PopupTelemetryEvent.TELL_US_IMPRESSION,
                detailLabel = "Viewed Popup: ${popup.title.ifBlank { popup.id }}"
            )
        }
    }

    LaunchedEffect(popup.id, totalLockSec, popup.campaignVersion, isPreviewFromStudio) {
        secondsLeft = totalLockSec
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val closeUnlocked = secondsLeft <= 0
    val arcProgress by animateFloatAsState(
        targetValue = if (totalLockSec <= 0) 1f else 1f - (secondsLeft.toFloat() / totalLockSec.toFloat()),
        animationSpec = tween(durationMillis = 450),
        label = "popup_close_countdown"
    )

    val handleDismissWithTelemetry: () -> Unit = {
        if (!isPreviewFromStudio) {
            DeveloperAnalyticsRepository.recordPopupEventAsync(
                context = context,
                event = PopupTelemetryEvent.POPUP_DISMISS,
                detailLabel = "Closed Popup: ${popup.title.ifBlank { popup.id }}"
            )
        }
        onDismiss()
    }

    val hasImage = popup.imageUrl.isNotBlank()
    val isImageOnly = hasImage && popup.imageOnlyNoButtons
    val resolvedEyebrow = when {
        popup.eyebrowLabel.trim().equals("NONE", ignoreCase = true) -> ""
        popup.eyebrowLabel.isNotBlank() -> popup.eyebrowLabel.trim()
        else -> "${remoteConfig.creatorName} • ${remoteConfig.creatorHandle}"
    }

    Dialog(
        onDismissRequest = { if (closeUnlocked) handleDismissWithTelemetry() },
        properties = DialogProperties(
            dismissOnBackPress = closeUnlocked || isPreviewFromStudio,
            dismissOnClickOutside = (closeUnlocked && popup.dismissOnOutsideTap)
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (hasImage) 390.dp else 420.dp)
                .testTag(if (isDonate) "timed_donate_popup" else "timed_custom_popup_${popup.id}"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.2.dp, resolvedAccent.copy(alpha = 0.48f)),
            tonalElevation = 10.dp
        ) {
            if (isImageOnly) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = popup.imageUrl.trim(),
                        contentDescription = popup.title.ifBlank { "Promotional image" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 460.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Surface(
                        shape = CircleShape,
                        color = semantic.modalSurface.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        PopupCloseCountdownControl(
                            closeUnlocked = closeUnlocked,
                            secondsLeft = secondsLeft,
                            arcProgress = arcProgress,
                            accent = resolvedAccent,
                            onDismiss = handleDismissWithTelemetry
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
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
                            if (popup.showHeaderRow) {
                                Surface(
                                    shape = CircleShape,
                                    color = resolvedAccent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isDonate) Icons.Rounded.Favorite else Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = resolvedAccent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (popup.showHeaderRow && resolvedEyebrow.isNotBlank()) {
                                    Text(
                                        text = resolvedEyebrow,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = resolvedAccent
                                    )
                                }
                                if (popup.title.isNotBlank() && (!hasImage || popup.showTextWithImage)) {
                                    Text(
                                        text = popup.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        PopupCloseCountdownControl(
                            closeUnlocked = closeUnlocked,
                            secondsLeft = secondsLeft,
                            arcProgress = arcProgress,
                            accent = resolvedAccent,
                            onDismiss = handleDismissWithTelemetry
                        )
                    }

                    if (hasImage) {
                        AsyncImage(
                            model = popup.imageUrl.trim(),
                            contentDescription = popup.title.ifBlank { "Promotional visual" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 380.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }

                    if (popup.message.isNotBlank() && (!hasImage || popup.showTextWithImage)) {
                        Text(
                            text = popup.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val hasPaymentSlots =
                        (popup.showJazzCash && remoteConfig.jazzCashNumber.isNotBlank()) ||
                            (popup.showEasyPaisa && remoteConfig.easyPaisaNumber.isNotBlank()) ||
                            (popup.showUpi && remoteConfig.upiId.isNotBlank()) ||
                            (popup.showWhatsApp && remoteConfig.whatsAppNumber.isNotBlank()) ||
                            (popup.showSupportLink && remoteConfig.supportLink.isNotBlank())

                    if (hasPaymentSlots) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PaymentMethodsList(
                            remoteConfig = remoteConfig,
                            onCopyValue = { label, value ->
                                recordDonateIntentIfNeeded()
                                DeveloperAnalyticsRepository.recordPopupEventAsync(
                                    context = context,
                                    event = if (label.equals("WhatsApp", true)) {
                                        PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                    } else {
                                        PopupTelemetryEvent.DONATE_CTA_TAP
                                    },
                                    detailLabel = "Copied $label"
                                )
                                copyTextToClipboard(context, label, value)
                            },
                            onOpenUrl = { url ->
                                recordDonateIntentIfNeeded()
                                DeveloperAnalyticsRepository.recordPopupEventAsync(
                                    context = context,
                                    event = if (url.contains("wa.me", true)) {
                                        PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                    } else {
                                        PopupTelemetryEvent.SUPPORT_LINK_TAP
                                    },
                                    detailLabel = "Opened Popup Link"
                                )
                                openExternalLink(context, url)
                            },
                            showJazzCash = popup.showJazzCash,
                            showEasyPaisa = popup.showEasyPaisa,
                            showUpi = popup.showUpi,
                            showWhatsApp = popup.showWhatsApp,
                            showSupportLink = popup.showSupportLink
                        )
                    }

                    if (popup.primaryButtonLabel.isNotBlank()) {
                        val primaryTarget = popup.primaryButtonUrl.trim().ifBlank {
                            remoteConfig.supportLink.trim().ifBlank {
                                if (remoteConfig.whatsAppNumber.isNotBlank()) {
                                    buildWhatsAppUrlWithPrefill(
                                        remoteConfig.whatsAppNumber,
                                        popup.whatsAppPrefillMessage
                                    )
                                } else ""
                            }
                        }
                        if (primaryTarget.isNotBlank()) {
                            Button(
                                onClick = {
                                    recordDonateIntentIfNeeded()
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = if (primaryTarget.contains("wa.me", true)) {
                                            PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                        } else {
                                            PopupTelemetryEvent.DONATE_CTA_TAP
                                        },
                                        detailLabel = "Primary CTA: ${popup.primaryButtonLabel}"
                                    )
                                    openExternalLink(context, primaryTarget)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("popup_primary_cta_${popup.id}"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = resolvedAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = popup.primaryButtonLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    if (popup.secondaryButtonLabel.isNotBlank()) {
                        val secTarget = popup.secondaryButtonUrl.trim().ifBlank {
                            remoteConfig.instagramUrl.ifBlank { remoteConfig.githubUrl }
                        }
                        if (secTarget.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = PopupTelemetryEvent.SUPPORT_LINK_TAP,
                                        detailLabel = "Secondary CTA: ${popup.secondaryButtonLabel}"
                                    )
                                    openExternalLink(context, secTarget)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(popup.secondaryButtonLabel)
                            }
                        }
                    }

                    val enabledExtraLinks = popup.extraLinks.filter { it.enabled }
                    if (enabledExtraLinks.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            enabledExtraLinks.forEach { link ->
                                val resolvedUrl = link.url.trim().ifBlank {
                                    when (link.type) {
                                        OverlayLinkType.WHATSAPP -> buildWhatsAppUrlWithPrefill(
                                            remoteConfig.whatsAppNumber,
                                            popup.whatsAppPrefillMessage
                                        )
                                        OverlayLinkType.GITHUB -> remoteConfig.githubUrl
                                        OverlayLinkType.INSTAGRAM -> remoteConfig.instagramUrl
                                        OverlayLinkType.CUSTOM -> ""
                                    }
                                }
                                if (resolvedUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            DeveloperAnalyticsRepository.recordPopupEventAsync(
                                                context = context,
                                                event = if (link.type == OverlayLinkType.WHATSAPP) {
                                                    PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                                } else {
                                                    PopupTelemetryEvent.SUPPORT_LINK_TAP
                                                },
                                                detailLabel = link.resolvedLabel()
                                            )
                                            openExternalLink(context, resolvedUrl)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (link.type) {
                                                OverlayLinkType.WHATSAPP -> Icons.Rounded.Chat
                                                OverlayLinkType.GITHUB -> Icons.Rounded.Code
                                                OverlayLinkType.INSTAGRAM -> Icons.Rounded.PhotoCamera
                                                OverlayLinkType.CUSTOM -> Icons.AutoMirrored.Rounded.OpenInNew
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(link.resolvedLabel())
                                    }
                                }
                            }
                        }
                    }

                    if (popup.dismissButtonLabel.isNotBlank() || isPreviewFromStudio) {
                        TextButton(
                            onClick = { if (closeUnlocked || isPreviewFromStudio) handleDismissWithTelemetry() },
                            enabled = closeUnlocked || isPreviewFromStudio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("timed_popup_bottom_dismiss")
                        ) {
                            Text(
                                text = when {
                                    isPreviewFromStudio && popup.dismissButtonLabel.isBlank() -> "Close Preview"
                                    closeUnlocked -> popup.dismissButtonLabel.ifBlank { "Close Preview" }
                                    else -> "${popup.dismissButtonLabel} (${secondsLeft}s)"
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
private fun PopupCloseCountdownControl(
    closeUnlocked: Boolean,
    secondsLeft: Int,
    arcProgress: Float,
    accent: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        if (closeUnlocked) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("timed_popup_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close popup",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            val trackColor = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .testTag("timed_popup_countdown_badge"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(34.dp)) {
                    drawCircle(
                        color = trackColor,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * arcProgress,
                        useCenter = false,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "${secondsLeft}s",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
