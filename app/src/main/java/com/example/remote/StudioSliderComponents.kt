package com.example.remote

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.InfoHintButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Cleanly separates each logical studio group into its own padded card.
 */
@Composable
internal fun StudioSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (!subtitle.isNullOrBlank()) {
                    InfoHintButton(
                        title = title,
                        details = subtitle
                    )
                }
            }
            content()
        }
    }
}

/**
 * Universal numeric control replacing keyboard number fields across Developer Studio:
 * M3 Slider + 48dp +/- fine-tune stepper buttons + live formatted badge.
 */
@Composable
internal fun SliderWithStepper(
    label: String,
    value: Int,
    valueRange: IntRange,
    step: Int = 1,
    valueSuffix: String = "",
    valuePrefix: String = "",
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeStep = step.coerceAtLeast(1)
    val clamped = value.coerceIn(valueRange.first, valueRange.last)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$valuePrefix$clamped$valueSuffix",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        onValueChange((clamped - safeStep).coerceIn(valueRange.first, valueRange.last))
                    },
                    enabled = clamped > valueRange.first,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease $label"
                    )
                }

                Slider(
                    value = clamped.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw - valueRange.first) / safeStep).roundToInt() * safeStep + valueRange.first
                        onValueChange(snapped.coerceIn(valueRange.first, valueRange.last))
                    },
                    valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        onValueChange((clamped + safeStep).coerceIn(valueRange.first, valueRange.last))
                    },
                    enabled = clamped < valueRange.last,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase $label"
                    )
                }
            }
        }
    }
}

/**
 * Slider-driven scheduling controls (start delay + active duration) for overlays,
 * tickers, banners, screen overrides, and individual popups.
 */
@Composable
internal fun ScheduleWindowSliders(
    title: String = "Schedule Window",
    startMs: Long,
    endMs: Long,
    onScheduleChange: (startMs: Long, endMs: Long) -> Unit
) {
    var startOffsetHours by remember(startMs, endMs) {
        val diffHrs = if (startMs > System.currentTimeMillis()) {
            ((startMs - System.currentTimeMillis()) / 3_600_000L).toInt().coerceIn(0, 168)
        } else 0
        mutableIntStateOf(diffHrs)
    }
    var durationHours by remember(startMs, endMs) {
        val hrs = if (endMs > 0L) {
            val base = if (startMs > 0L) startMs else System.currentTimeMillis()
            ((endMs - base) / 3_600_000L).toInt().coerceIn(1, 336)
        } else 0
        mutableIntStateOf(hrs)
    }

    val applySliderSchedule: (Int, Int) -> Unit = { sHrs, dHrs ->
        val now = System.currentTimeMillis()
        if (sHrs == 0 && dHrs == 0) {
            onScheduleChange(0L, 0L)
        } else {
            val nextStart = if (sHrs > 0) now + sHrs * 3_600_000L else now
            val nextEnd = if (dHrs > 0) nextStart + dHrs * 3_600_000L else 0L
            onScheduleChange(nextStart, nextEnd)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                if (startMs > 0L || endMs > 0L) {
                    TextButton(
                        onClick = {
                            startOffsetHours = 0
                            durationHours = 0
                            onScheduleChange(0L, 0L)
                        }
                    ) {
                        Text("Always On")
                    }
                }
            }

            val windowSummary = formatStudioScheduleRange(startMs, endMs)
            Text(
                text = windowSummary ?: "Active immediately",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SliderWithStepper(
                label = "Start Delay",
                value = startOffsetHours,
                valueRange = 0..168,
                step = 1,
                valueSuffix = "h",
                onValueChange = { hrs ->
                    startOffsetHours = hrs
                    applySliderSchedule(hrs, durationHours)
                }
            )

            SliderWithStepper(
                label = "Duration (0 = ∞)",
                value = durationHours,
                valueRange = 0..336,
                step = 1,
                valueSuffix = "h",
                onValueChange = { hrs ->
                    durationHours = hrs
                    applySliderSchedule(startOffsetHours, hrs)
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentSwatchSelector(
    label: String,
    selectedHex: String,
    onHexChange: (String) -> Unit
) {
    val swatches = remember {
        listOf(
            "Default" to "",
            "Blue" to "#3B82F6",
            "Cyan" to "#0EA5E9",
            "Emerald" to "#10B981",
            "Amber" to "#F59E0B",
            "Coral" to "#EF4444",
            "Violet" to "#8B5CF6",
            "Pink" to "#EC4899"
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { (name, hex) ->
                val selected = selectedHex.equals(hex, ignoreCase = true)
                val parsed = parseHexColorOrNull(hex) ?: MaterialTheme.colorScheme.primary
                Surface(
                    onClick = { onHexChange(hex) },
                    shape = CircleShape,
                    color = if (selected) parsed.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) parsed else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (hex.isBlank()) Color.Transparent else parsed)
                                .border(1.dp, parsed, CircleShape)
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = parsed,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
        OutlinedTextField(
            value = selectedHex,
            onValueChange = onHexChange,
            label = { Text("Custom Hex") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DynamicLinkButtonsEditor(
    title: String = "Link Buttons",
    links: List<OverlayLinkButton>,
    onUpdateLinks: (List<OverlayLinkButton>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    onUpdateLinks(links + OverlayLinkButton(type = OverlayLinkType.CUSTOM))
                }
            ) {
                Icon(Icons.Rounded.AddLink, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Add Link")
            }
        }

        links.forEachIndexed { idx, link ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            OverlayLinkType.entries.forEach { linkType ->
                                FilterChip(
                                    selected = link.type == linkType,
                                    onClick = {
                                        val next = links.toMutableList()
                                        next[idx] = link.copy(type = linkType)
                                        onUpdateLinks(next)
                                    },
                                    label = { Text(linkType.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val next = links.toMutableList()
                                next.removeAt(idx)
                                onUpdateLinks(next)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Remove link",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    OutlinedTextField(
                        value = link.label,
                        onValueChange = { valNext ->
                            val next = links.toMutableList()
                            next[idx] = link.copy(label = valNext)
                            onUpdateLinks(next)
                        },
                        label = { Text("Button Label (${link.type.defaultButtonText})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = link.url,
                        onValueChange = { valNext ->
                            val next = links.toMutableList()
                            next[idx] = link.copy(url = valNext)
                            onUpdateLinks(next)
                        },
                        label = {
                            Text(
                                if (link.type == OverlayLinkType.WHATSAPP) {
                                    "WhatsApp URL (optional)"
                                } else {
                                    "URL (https://...)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

internal fun formatStudioScheduleRange(startMs: Long, endMs: Long): String? {
    if (startMs <= 0L && endMs <= 0L) return null
    val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return when {
        startMs > 0L && endMs > 0L -> "${fmt.format(Date(startMs))} -> ${fmt.format(Date(endMs))}"
        endMs > 0L -> "Ends ${fmt.format(Date(endMs))}"
        else -> "Starts ${fmt.format(Date(startMs))}"
    }
}
