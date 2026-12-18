package com.example.features.profile

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.MembershipOverview
import com.example.models.MembershipStatus
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun MembershipPassStripCard(
    membership: MembershipOverview,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val totalDays = membership.currentCycle.totalDaysInCycle.coerceAtLeast(1)
    val daysRemaining = membership.currentCycle.daysRemaining.coerceAtLeast(0)
    val targetFraction = (daysRemaining.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

    var animateSweep by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateSweep = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateSweep) targetFraction else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pass_days_ring"
    )
    val animatedDays by animateIntAsState(
        targetValue = if (animateSweep) daysRemaining else 0,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pass_days_count"
    )

    val ringColor = when (membership.status) {
        MembershipStatus.ACTIVE -> semantic.activeGreen
        MembershipStatus.EXPIRING_SOON -> semantic.warningAmber
        MembershipStatus.EXPIRED,
        MembershipStatus.PAYMENT_OVERDUE -> semantic.alertCoral
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_membership_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackBadgeBelow = maxWidth < 360.dp

            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Days-Left Circular Progress Ring
                Box(
                    modifier = Modifier.size(54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.outlineVariant
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 5.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * sweepProgress,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${animatedDays}d",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val concisePassTitle = when (membership.status) {
                    MembershipStatus.ACTIVE -> "Active Pass"
                    MembershipStatus.EXPIRING_SOON -> "Expiring Pass"
                    MembershipStatus.EXPIRED -> "Expired Pass"
                    MembershipStatus.PAYMENT_OVERDUE -> "Payment Due"
                }
                val shortPlan = membership.planName.removePrefix("GymSlot ").removePrefix("GymChal ").ifBlank { membership.planName }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = concisePassTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$shortPlan • ${daysRemaining}d left • ${membership.nextRenewalDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stackBadgeBelow) {
                        Box(modifier = Modifier.padding(top = 3.dp)) {
                            MembershipStatusBadge(status = membership.status)
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!stackBadgeBelow) {
                        MembershipStatusBadge(status = membership.status)
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open My Membership",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private enum class StatVisualMotif { BARS, ARC, GAUGE, CROWN }

@Composable
fun MinimalAnimatedStatsGrid(
    visits: Int,
    streakDays: Int,
    habitsScore: Int,
    bestStreakDays: Int
) {
    val semantic = LocalGymSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KineticStatTile(
                label = "Visits",
                targetValue = visits,
                suffix = "",
                icon = Icons.Rounded.FitnessCenter,
                accentColor = MaterialTheme.colorScheme.primary,
                motif = StatVisualMotif.BARS,
                modifier = Modifier
                    .weight(1f)
                    .testTag("stat_tile_visits")
            )
            KineticStatTile(
                label = "Streak",
                targetValue = streakDays,
                suffix = "d",
                icon = Icons.Rounded.LocalFireDepartment,
                accentColor = semantic.warningAmber,
                motif = StatVisualMotif.ARC,
                modifier = Modifier
                    .weight(1f)
                    .testTag("stat_tile_streak")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KineticStatTile(
                label = "Score",
                targetValue = habitsScore,
                suffix = "",
                icon = Icons.Rounded.Star,
                accentColor = semantic.infoCyan,
                motif = StatVisualMotif.GAUGE,
                modifier = Modifier
                    .weight(1f)
                    .testTag("stat_tile_score")
            )
            KineticStatTile(
                label = "Best",
                targetValue = bestStreakDays,
                suffix = "d",
                icon = Icons.Rounded.EmojiEvents,
                accentColor = semantic.activeGreen,
                motif = StatVisualMotif.CROWN,
                modifier = Modifier
                    .weight(1f)
                    .testTag("stat_tile_best")
            )
        }
    }
}

@Composable
private fun KineticStatTile(
    label: String,
    targetValue: Int,
    suffix: String,
    icon: ImageVector,
    accentColor: Color,
    motif: StatVisualMotif,
    modifier: Modifier = Modifier
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    val animatedCount by animateIntAsState(
        targetValue = if (revealed) targetValue else 0,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "stat_count_$label"
    )
    val sweepFraction by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "stat_motif_$label"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 106.dp)
                .padding(14.dp)
        ) {
            // Subtle geometric Canvas motif in corner
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(44.dp)
            ) {
                val color = accentColor.copy(alpha = 0.22f)
                when (motif) {
                    StatVisualMotif.BARS -> {
                        val heights = listOf(0.4f, 0.65f, 0.5f, 0.9f)
                        val barW = size.width / 6f
                        heights.forEachIndexed { idx, hRatio ->
                            val bh = size.height * hRatio * sweepFraction
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(idx * (barW * 1.4f), size.height - bh),
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                    StatVisualMotif.ARC -> {
                        drawArc(
                            color = color,
                            startAngle = 140f,
                            sweepAngle = 260f * sweepFraction,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    StatVisualMotif.GAUGE -> {
                        val scoreRatio = (targetValue.coerceIn(0, 100) / 100f).coerceAtLeast(0.18f)
                        drawArc(
                            color = accentColor.copy(alpha = 0.10f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawArc(
                            color = color,
                            startAngle = -90f,
                            sweepAngle = 360f * scoreRatio * sweepFraction,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    StatVisualMotif.CROWN -> {
                        val w = size.width
                        val h = size.height * (1f - 0.15f * (1f - sweepFraction))
                        val crown = Path().apply {
                            moveTo(w * 0.1f, h * 0.85f)
                            lineTo(w * 0.22f, h * 0.35f)
                            lineTo(w * 0.48f, h * 0.62f)
                            lineTo(w * 0.72f, h * 0.28f)
                            lineTo(w * 0.9f, h * 0.85f)
                            close()
                        }
                        drawPath(path = crown, color = color)
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "$animatedCount$suffix",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
