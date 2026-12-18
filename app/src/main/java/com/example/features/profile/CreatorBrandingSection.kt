package com.example.features.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.database.safeFirebaseAuth
import com.example.remote.PaymentFollowUpSource
import com.example.remote.PaymentProofFollowUpPrefs
import com.example.remote.RemoteControlConfig
import com.example.ui.theme.LocalGymSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorBrandingSection(
    remoteConfig: RemoteControlConfig,
    installedVersion: String,
    onSilentSevenTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    var showDonateModal by remember { mutableStateOf(false) }

    // Silent 7-tap detector on the plain version pill: zero hints, zero visual cues, zero toasts
    var tapCount by remember { mutableIntStateOf(0) }
    var windowStartMs by remember { mutableLongStateOf(0L) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_creator_branding_card"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = remoteConfig.creatorName.take(1).uppercase().ifBlank { "A" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = remoteConfig.creatorName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = remoteConfig.creatorHandle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = remoteConfig.creatorTagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (remoteConfig.githubUrl.isNotBlank()) {
                        CreatorLinkChip(
                            icon = Icons.Rounded.Code,
                            label = "GitHub",
                            testTag = "creator_github_chip",
                            onClick = { openExternalLink(context, remoteConfig.githubUrl) }
                        )
                    }
                    if (remoteConfig.instagramUrl.isNotBlank()) {
                        CreatorLinkChip(
                            icon = Icons.Rounded.PhotoCamera,
                            label = "Instagram",
                            testTag = "creator_instagram_chip",
                            onClick = { openExternalLink(context, remoteConfig.instagramUrl) }
                        )
                    }
                    if (remoteConfig.whatsAppNumber.isNotBlank()) {
                        CreatorLinkChip(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            label = "WhatsApp",
                            accentColor = semantic.activeGreen,
                            testTag = "creator_whatsapp_chip",
                            onClick = {
                                openExternalLink(context, buildWhatsAppUrl(remoteConfig.whatsAppNumber))
                            }
                        )
                    }
                }

                Button(
                    onClick = {
                        val uid = safeFirebaseAuth(context)?.currentUser?.uid.orEmpty()
                        if (uid.isNotBlank()) {
                            PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.DONATE)
                        }
                        showDonateModal = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_donate_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.creator_support_donate),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Completely plain, unassuming version badge — silently handles 7 taps in 2.5s without ripples/clues
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - windowStartMs > 2500L) {
                            windowStartMs = now
                            tapCount = 1
                        } else {
                            tapCount += 1
                            if (tapCount >= 7) {
                                tapCount = 0
                                windowStartMs = 0L
                                onSilentSevenTap()
                            }
                        }
                    }
                )
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("profile_version_badge"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "GymSlot v$installedVersion",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }
    }

    if (showDonateModal) {
        DonateSupportDialog(
            remoteConfig = remoteConfig,
            onDismiss = { showDonateModal = false }
        )
    }
}

@Composable
fun DonateSupportDialog(
    remoteConfig: RemoteControlConfig,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val donate = remoteConfig.donatePopup
    val accent = remember(donate.accentHex) {
        com.example.remote.parseHexColorOrNull(donate.accentHex)
    } ?: MaterialTheme.colorScheme.primary
    val eyebrow = when {
        donate.eyebrowLabel.trim().equals("NONE", ignoreCase = true) -> ""
        donate.eyebrowLabel.isNotBlank() -> donate.eyebrowLabel.trim()
        else -> remoteConfig.creatorHandle
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("profile_donate_modal"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.modalSurface,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
            tonalElevation = 8.dp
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (donate.showHeaderRow) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Column {
                            Text(
                                text = donate.title.ifBlank { "Support ${remoteConfig.creatorName}" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (donate.showHeaderRow && eyebrow.isNotBlank()) {
                                Text(
                                    text = eyebrow,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("donate_modal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close support dialog"
                        )
                    }
                }

                Text(
                    text = donate.message.ifBlank {
                        "Support ongoing updates:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                PaymentMethodsList(
                    remoteConfig = remoteConfig,
                    onCopyValue = { label, value ->
                        val uid = safeFirebaseAuth(context)?.currentUser?.uid.orEmpty()
                        if (uid.isNotBlank()) {
                            PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.DONATE)
                        }
                        copyTextToClipboard(context, label, value)
                    },
                    onOpenUrl = { url ->
                        val uid = safeFirebaseAuth(context)?.currentUser?.uid.orEmpty()
                        if (uid.isNotBlank()) {
                            PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.DONATE)
                        }
                        openExternalLink(context, url)
                    },
                    showJazzCash = donate.showJazzCash,
                    showEasyPaisa = donate.showEasyPaisa,
                    showUpi = donate.showUpi,
                    showWhatsApp = donate.showWhatsApp,
                    showSupportLink = donate.showSupportLink
                )

                if (donate.primaryButtonLabel.isNotBlank()) {
                    val primaryUrl = donate.primaryButtonUrl.trim().ifBlank {
                        remoteConfig.supportLink.trim().ifBlank {
                            if (remoteConfig.whatsAppNumber.isNotBlank()) {
                                buildWhatsAppUrl(remoteConfig.whatsAppNumber)
                            } else ""
                        }
                    }
                    if (primaryUrl.isNotBlank()) {
                        Button(
                            onClick = {
                                val uid = safeFirebaseAuth(context)?.currentUser?.uid.orEmpty()
                                if (uid.isNotBlank()) {
                                    PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.DONATE)
                                }
                                openExternalLink(context, primaryUrl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = donate.primaryButtonLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentMethodsList(
    remoteConfig: RemoteControlConfig,
    onCopyValue: (label: String, value: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    showJazzCash: Boolean = true,
    showEasyPaisa: Boolean = true,
    showUpi: Boolean = true,
    showWhatsApp: Boolean = true,
    showSupportLink: Boolean = true
) {
    val semantic = LocalGymSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showJazzCash && remoteConfig.jazzCashNumber.isNotBlank()) {
            CopyablePaymentRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                label = "JazzCash",
                value = remoteConfig.jazzCashNumber,
                accentColor = semantic.warningAmber,
                testTag = "copy_jazzcash_row",
                onCopy = { onCopyValue("JazzCash", remoteConfig.jazzCashNumber) }
            )
        }
        if (showEasyPaisa && remoteConfig.easyPaisaNumber.isNotBlank()) {
            CopyablePaymentRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                label = "EasyPaisa",
                value = remoteConfig.easyPaisaNumber,
                accentColor = semantic.activeGreen,
                testTag = "copy_easypaisa_row",
                onCopy = { onCopyValue("EasyPaisa", remoteConfig.easyPaisaNumber) }
            )
        }
        if (showUpi && remoteConfig.upiId.isNotBlank()) {
            CopyablePaymentRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                label = "UPI",
                value = remoteConfig.upiId,
                accentColor = semantic.infoCyan,
                testTag = "copy_upi_row",
                onCopy = { onCopyValue("UPI ID", remoteConfig.upiId) }
            )
        }
        if (showWhatsApp && remoteConfig.whatsAppNumber.isNotBlank()) {
            Surface(
                onClick = { onOpenUrl(buildWhatsAppUrl(remoteConfig.whatsAppNumber)) },
                shape = RoundedCornerShape(14.dp),
                color = semantic.activeGreenContainer,
                border = BorderStroke(1.dp, semantic.activeGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("donate_whatsapp_row")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        tint = semantic.activeGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WhatsApp Direct",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.activeGreen
                        )
                        Text(
                            text = remoteConfig.whatsAppNumber,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onCopyValue("WhatsApp", remoteConfig.whatsAppNumber) },
                        modifier = Modifier.testTag("copy_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy WhatsApp number",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        if (showSupportLink && remoteConfig.supportLink.isNotBlank()) {
            Surface(
                onClick = { onOpenUrl(remoteConfig.supportLink) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_support_link_row")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = remoteConfig.supportLink,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open support link",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CopyablePaymentRow(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    testTag: String,
    onCopy: () -> Unit
) {
    Surface(
        onClick = onCopy,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun CreatorLinkChip(
    icon: ImageVector,
    label: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.32f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

fun copyTextToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

fun openExternalLink(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return
    val lower = trimmed.lowercase()
    if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("intent:")) {
        Toast.makeText(context, "Unsupported link format", Toast.LENGTH_SHORT).show()
        return
    }
    val normalized = when {
        lower.startsWith("https://") -> trimmed
        lower.startsWith("http://") -> "https://${trimmed.substring(7)}"
        else -> "https://$trimmed"
    }
    val parsed = Uri.parse(normalized)
    val scheme = parsed.scheme?.lowercase()
    if (scheme != "https" || parsed.host.isNullOrBlank()) {
        Toast.makeText(context, "Unsupported link format", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No app found to open link", Toast.LENGTH_SHORT).show()
    }
}

fun buildWhatsAppUrl(rawPhone: String): String {
    val digits = rawPhone.filter { it.isDigit() }
    val normalized = when {
        digits.startsWith("00") -> digits.drop(2)
        digits.startsWith("0") && digits.length >= 10 -> "92${digits.drop(1)}"
        else -> digits
    }
    return "https://wa.me/$normalized"
}
