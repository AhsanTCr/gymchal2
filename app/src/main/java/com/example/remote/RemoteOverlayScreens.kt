package com.example.remote

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.features.profile.buildWhatsAppUrl
import com.example.features.profile.openExternalLink
import com.example.ui.theme.LocalGymSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RemoteTopAnnouncementTicker(
    text: String,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("remote_top_ticker_banner"),
        color = semantic.infoCyanContainer,
        border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = "Club announcement",
                tint = semantic.infoCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun RemoteCustomPromoBannerCard(
    config: RemoteControlConfig,
    modifier: Modifier = Modifier,
    onActionClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val accent = remember(config.promoBannerAccentHex, semantic.infoCyan) {
        parseHexColorOrNull(config.promoBannerAccentHex) ?: semantic.infoCyan
    }
    val hasAction = config.promoBannerCtaLabel.isNotBlank() &&
        (config.promoBannerActionUrl.isNotBlank() || config.whatsAppNumber.isNotBlank() || onActionClick != null)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("remote_custom_promo_banner"),
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = if (semantic.isDark) 0.16f else 0.10f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (config.promoBannerTitle.isNotBlank()) {
                Text(
                    text = config.promoBannerTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (config.promoBannerSubtitle.isNotBlank()) {
                Text(
                    text = config.promoBannerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasAction) {
                Button(
                    onClick = {
                        if (onActionClick != null) {
                            onActionClick()
                        } else {
                            val targetUrl = config.promoBannerActionUrl.trim().ifBlank {
                                buildWhatsAppUrl(config.whatsAppNumber)
                            }
                            if (targetUrl.isNotBlank()) {
                                openExternalLink(context, targetUrl)
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("remote_promo_banner_cta")
                ) {
                    Text(
                        text = config.promoBannerCtaLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

fun parseHexColorOrNull(rawHex: String?): Color? {
    val clean = rawHex?.trim().orEmpty()
    if (clean.isEmpty()) return null
    val normalized = if (clean.startsWith("#")) clean else "#$clean"
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

/**
 * Full-Screen Lock Banner Overlay (`RemoteOverlayMode.FULL_LOCK`).
 * Blocks all underlying navigation & interactions. Silent 7-tap on the top lock emblem opens
 * the hidden PIN gate without any visible developer clue for regular members.
 */
@Composable
fun FullScreenLockOverlay(
    config: RemoteControlConfig,
    onSilentSevenTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { /* Locked screen intentionally consumes back press */ }

    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    var tapCount by remember { mutableIntStateOf(0) }
    var windowStartMs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF060B18),
                        Color(0xFF0E1B38),
                        Color(0xFF050812)
                    )
                )
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("remote_full_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0F1930).copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, semantic.infoCyan.copy(alpha = 0.45f)),
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Silent 7-tap crest (no visual hint)
                Surface(
                    shape = CircleShape,
                    color = semantic.infoCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, semantic.infoCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(72.dp)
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
                        .testTag("full_lock_emblem")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "App locked notice",
                            tint = semantic.infoCyan,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = config.overlayTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = config.overlayMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )

                val scheduleSummary = formatScheduleWindow(config.overlayScheduleStartMs, config.overlayScheduleEndMs)
                if (scheduleSummary != null) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E293B)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = semantic.infoCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = scheduleSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }

                if (config.showWhatsAppOnLock && config.whatsAppNumber.isNotBlank()) {
                    Button(
                        onClick = {
                            openExternalLink(context, buildWhatsAppUrl(config.whatsAppNumber))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("full_lock_whatsapp_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.activeGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = config.overlayButtonLabel.ifBlank { "Contact on WhatsApp" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Text(
                    text = "${config.creatorName} • ${config.creatorHandle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

/**
 * Blurred Construction Screen (`RemoteOverlayMode.CONSTRUCTION_BLUR`).
 * NO top banner! Shows blurred underlying app behind a frosted dark scrim with a centered
 * orbiting orbital animation + custom message. Silent 7-tap on the central emblem opens PIN gate.
 */
@Composable
fun ConstructionBlurOverlay(
    config: RemoteControlConfig,
    onSilentSevenTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { /* Construction lock intentionally consumes back press */ }

    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    var tapCount by remember { mutableIntStateOf(0) }
    var windowStartMs by remember { mutableLongStateOf(0L) }

    val infiniteTransition = rememberInfiniteTransition(label = "construction_orbit")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040813).copy(alpha = 0.78f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("remote_construction_blur_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0B1426).copy(alpha = 0.90f),
            border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Animated orbiting construction emblem (silent 7-tap unlock)
                Box(
                    modifier = Modifier
                        .size(104.dp)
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
                        .testTag("construction_emblem"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        rotate(degrees = outerAngle) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(
                                        Color.Transparent,
                                        semantic.warningAmber.copy(alpha = 0.45f),
                                        semantic.warningAmber
                                    )
                                ),
                                startAngle = 0f,
                                sweepAngle = 220f,
                                useCenter = false,
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        rotate(degrees = innerAngle) {
                            drawArc(
                                color = semantic.infoCyan,
                                startAngle = 20f,
                                sweepAngle = 120f,
                                useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(12.dp.toPx(), 12.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(
                                    size.width - 24.dp.toPx(),
                                    size.height - 24.dp.toPx()
                                ),
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = semantic.warningAmber.copy(alpha = 0.16f),
                        modifier = Modifier.size((54 * pulseScale).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Construction,
                                contentDescription = "Under construction",
                                tint = semantic.warningAmber,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Text(
                    text = config.overlayTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = config.overlayMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )

                if (config.showWhatsAppOnLock && config.whatsAppNumber.isNotBlank()) {
                    Button(
                        onClick = {
                            openExternalLink(context, buildWhatsAppUrl(config.whatsAppNumber))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("construction_whatsapp_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.activeGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = config.overlayButtonLabel.ifBlank { "Contact on WhatsApp" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun formatScheduleWindow(startMs: Long, endMs: Long): String? {
    if (startMs <= 0L && endMs <= 0L) return null
    val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return when {
        startMs > 0L && endMs > 0L -> "${fmt.format(Date(startMs))} – ${fmt.format(Date(endMs))}"
        endMs > 0L -> "Until ${fmt.format(Date(endMs))}"
        else -> "From ${fmt.format(Date(startMs))}"
    }
}
