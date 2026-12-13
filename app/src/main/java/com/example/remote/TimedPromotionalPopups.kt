package com.example.remote

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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

/**
 * Timed foreground promotional popup supporting two completely distinct remote-configured modes:
 * 1) DONATE: Support creator (AhsanTCr) + copyable JazzCash / WhatsApp / optional extra payment slots.
 * 2) TELL_US: "Need an App Built? Tell Us Freely!" inquiry CTA with zero Donate UI.
 *
 * The top-right X close button unlocks only after `closeUnlockSeconds` (default 5s).
 */
@Composable
fun TimedPromotionalPopupDialog(
    kind: ActivePopupKind,
    remoteConfig: RemoteControlConfig,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val singleConfig = if (kind == ActivePopupKind.DONATE) remoteConfig.donatePopup else remoteConfig.tellUsPopup
    val totalLockSec = singleConfig.closeUnlockSeconds.coerceIn(0, 30)
    val customAccent = remember(singleConfig.accentHex) { parseHexColorOrNull(singleConfig.accentHex) }
    val resolvedAccent = customAccent ?: if (kind == ActivePopupKind.DONATE) {
        MaterialTheme.colorScheme.primary
    } else {
        semantic.infoCyan
    }

    var secondsLeft by remember(kind, totalLockSec, singleConfig.campaignVersion) {
        mutableIntStateOf(totalLockSec)
    }

    LaunchedEffect(kind, singleConfig.campaignVersion) {
        DeveloperAnalyticsRepository.recordPopupEventAsync(
            context = context,
            event = if (kind == ActivePopupKind.DONATE) {
                PopupTelemetryEvent.DONATE_IMPRESSION
            } else {
                PopupTelemetryEvent.TELL_US_IMPRESSION
            },
            detailLabel = if (kind == ActivePopupKind.DONATE) "Viewed Donate Popup" else "Viewed App Inquiry Popup"
        )
    }

    LaunchedEffect(kind, totalLockSec, singleConfig.campaignVersion) {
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
        DeveloperAnalyticsRepository.recordPopupEventAsync(
            context = context,
            event = PopupTelemetryEvent.POPUP_DISMISS,
            detailLabel = if (kind == ActivePopupKind.DONATE) "Closed Donate Popup" else "Closed App Inquiry Popup"
        )
        onDismiss()
    }

    Dialog(
        onDismissRequest = { if (closeUnlocked) handleDismissWithTelemetry() },
        properties = DialogProperties(
            dismissOnBackPress = closeUnlocked,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag(if (kind == ActivePopupKind.DONATE) "timed_donate_popup" else "timed_tell_us_popup"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.2.dp, resolvedAccent.copy(alpha = 0.48f)),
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
                            color = resolvedAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (kind == ActivePopupKind.DONATE) {
                                        Icons.Rounded.Favorite
                                    } else {
                                        Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = null,
                                    tint = resolvedAccent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${remoteConfig.creatorName} • ${remoteConfig.creatorHandle}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = resolvedAccent
                            )
                            Text(
                                text = singleConfig.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Top-right 48dp X close control with radial countdown unlock
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (closeUnlocked) {
                            IconButton(
                                onClick = handleDismissWithTelemetry,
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
                                        color = resolvedAccent,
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

                Text(
                    text = singleConfig.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (kind == ActivePopupKind.DONATE) {
                    PaymentMethodsList(
                        remoteConfig = remoteConfig,
                        onCopyValue = { label, value ->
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
                            DeveloperAnalyticsRepository.recordPopupEventAsync(
                                context = context,
                                event = if (url.contains("wa.me", true)) {
                                    PopupTelemetryEvent.WHATSAPP_CTA_TAP
                                } else {
                                    PopupTelemetryEvent.SUPPORT_LINK_TAP
                                },
                                detailLabel = if (url.contains("wa.me", true)) "Donate WhatsApp CTA" else "Donate Support Link"
                            )
                            openExternalLink(context, url)
                        },
                        showJazzCash = remoteConfig.showJazzCashInPopup,
                        showEasyPaisa = remoteConfig.showEasyPaisaInPopup,
                        showUpi = remoteConfig.showUpiInPopup,
                        showWhatsApp = remoteConfig.showWhatsAppInPopup,
                        showSupportLink = remoteConfig.showSupportLinkInPopup
                    )
                    if (singleConfig.primaryButtonLabel.isNotBlank() &&
                        (remoteConfig.supportLink.isNotBlank() || remoteConfig.whatsAppNumber.isNotBlank())
                    ) {
                        Button(
                            onClick = {
                                val targetUrl = remoteConfig.supportLink.trim().ifBlank {
                                    buildWhatsAppUrl(remoteConfig.whatsAppNumber)
                                }
                                DeveloperAnalyticsRepository.recordPopupEventAsync(
                                    context = context,
                                    event = PopupTelemetryEvent.DONATE_CTA_TAP,
                                    detailLabel = "Primary Donate CTA"
                                )
                                openExternalLink(context, targetUrl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("donate_custom_primary_cta"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = resolvedAccent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = singleConfig.primaryButtonLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                } else {
                    // Tell Us Freely — Inquiry Popup (zero Donate UI)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (remoteConfig.showWhatsAppInPopup && remoteConfig.whatsAppNumber.isNotBlank()) {
                            val primaryCta = singleConfig.primaryButtonLabel.ifBlank {
                                "Tell Us on WhatsApp (${remoteConfig.whatsAppNumber})"
                            }
                            Button(
                                onClick = {
                                    DeveloperAnalyticsRepository.recordPopupEventAsync(
                                        context = context,
                                        event = PopupTelemetryEvent.WHATSAPP_CTA_TAP,
                                        detailLabel = "Tell Us WhatsApp CTA"
                                    )
                                    openExternalLink(context, buildWhatsAppUrl(remoteConfig.whatsAppNumber))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("tell_us_whatsapp_cta"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = customAccent ?: semantic.activeGreen,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = primaryCta,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (remoteConfig.instagramUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        DeveloperAnalyticsRepository.recordPopupEventAsync(
                                            context = context,
                                            event = PopupTelemetryEvent.SUPPORT_LINK_TAP,
                                            detailLabel = "Popup Instagram CTA"
                                        )
                                        openExternalLink(context, remoteConfig.instagramUrl)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tell_us_instagram_cta"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(singleConfig.secondaryButtonLabel.ifBlank { "Instagram" })
                                }
                            }
                            if (remoteConfig.githubUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        DeveloperAnalyticsRepository.recordPopupEventAsync(
                                            context = context,
                                            event = PopupTelemetryEvent.SUPPORT_LINK_TAP,
                                            detailLabel = "Popup GitHub CTA"
                                        )
                                        openExternalLink(context, remoteConfig.githubUrl)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tell_us_github_cta"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("GitHub")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
