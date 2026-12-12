package com.example.features.member

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.PromotionalOfferDoc
import com.example.models.GymAnnouncement
import com.example.models.MemberProfile
import com.example.models.MembershipOverview
import com.example.models.TodayAttendanceState
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.LocalGymSemanticColors

private enum class HeroDialMode {
    WEEKLY_RING,
    LIVE_RANK
}

@Composable
internal fun StudioHeroStreakAndRankCard(
    state: HomeDashboardUiState,
    member: MemberProfile,
    membership: MembershipOverview,
    onCheckInClick: () -> Unit,
    onRankDetailsClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    val checkedIn = state.todayAttendance == TodayAttendanceState.CHECKED_IN
    var dialMode by remember { mutableStateOf(HeroDialMode.WEEKLY_RING) }

    val glassSurface = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface
    val glassBorder = if (isDark) {
        Brush.linearGradient(
            listOf(Color(0xFF38BDF8).copy(alpha = 0.42f), Color(0xFF1E2D4D))
        )
    } else {
        Brush.linearGradient(
            listOf(Color(0xFF93C5FD), MaterialTheme.colorScheme.outlineVariant)
        )
    }

    val weeklyProgress = (state.weeklyCompletedCount.toFloat() /
        state.weeklyTargetCount.coerceAtLeast(1)).coerceIn(0.08f, 1f)
    val rankProgress = if (state.clubRank > 0 && state.totalClubMembers > 0) {
        ((state.totalClubMembers - state.clubRank + 1).toFloat() / state.totalClubMembers).coerceIn(0.15f, 1f)
    } else 0.15f

    val targetProgress = if (dialMode == HeroDialMode.WEEKLY_RING) weeklyProgress else rankProgress
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hero_dial_sweep"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = glassSurface,
        border = BorderStroke(1.2.dp, glassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF14213D), Color(0xFF0E172B))
                        else listOf(Color(0xFFF0F6FF), Color(0xFFE5EFFD))
                    )
                )
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Dual-mode Hero Switcher + Streak pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF0B1324) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (isDark) Color(0xFF233559) else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        HeroModePill(
                            label = "Weekly Ring",
                            selected = dialMode == HeroDialMode.WEEKLY_RING,
                            onClick = { dialMode = HeroDialMode.WEEKLY_RING }
                        )
                        HeroModePill(
                            label = "Live Rank",
                            selected = dialMode == HeroDialMode.LIVE_RANK,
                            onClick = { dialMode = HeroDialMode.LIVE_RANK }
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = semantic.warningAmberContainer,
                    border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = semantic.warningAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${member.stats.currentStreakDays}D",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.warningAmber
                        )
                    }
                }
            }

            // Kinetic Dial Core
            AnimatedContent(
                targetState = dialMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hero_dial_mode_content"
            ) { mode ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KineticDialRing(
                        progress = animatedProgress,
                        primaryColor = if (mode == HeroDialMode.WEEKLY_RING) {
                            if (checkedIn) Color(0xFF34D399) else Color(0xFF38BDF8)
                        } else {
                            Color(0xFFF59E0B)
                        },
                        secondaryColor = if (mode == HeroDialMode.WEEKLY_RING) {
                            Color(0xFF34D399)
                        } else {
                            Color(0xFF38BDF8)
                        },
                        trackColor = if (isDark) Color(0xFF1F2E4D) else Color(0xFFC8DCFF),
                        centerValue = if (mode == HeroDialMode.WEEKLY_RING) {
                            "${member.stats.currentStreakDays}d"
                        } else {
                            if (state.clubRank > 0) "#${state.clubRank}" else "--"
                        },
                        centerLabel = if (mode == HeroDialMode.WEEKLY_RING) {
                            "STREAK"
                        } else {
                            "OF ${state.totalClubMembers}"
                        }
                    )

                    Text(
                        text = if (mode == HeroDialMode.WEEKLY_RING) {
                            if (checkedIn) "Session Verified Today" else "Ready for Today's Session"
                        } else {
                            if (state.clubRank == 1 && state.leaderStreakDays > 0) {
                                "Club Streak Leader"
                            } else if (state.leaderName.isNotBlank()) {
                                "${state.streakDeltaToLeader}d behind ${state.leaderName}"
                            } else {
                                "Club Leaderboard Standing"
                            }
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (mode == HeroDialMode.WEEKLY_RING) {
                            "${state.weeklyCompletedCount}/${state.weeklyTargetCount} weekly sessions • ${membership.currentCycle.daysRemaining}d left on pass"
                        } else {
                            "Tap below to view full standings"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = if (mode == HeroDialMode.LIVE_RANK) {
                            Modifier.clip(RoundedCornerShape(8.dp))
                        } else Modifier
                    )
                }
            }

            // Telemetry Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) Color(0xFF0B1324).copy(alpha = 0.85f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF223354) else MaterialTheme.colorScheme.outlineVariant
                ),
                onClick = { if (dialMode == HeroDialMode.LIVE_RANK) onRankDetailsClick() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TelemetryCell(
                        label = "Weekly",
                        value = "${state.weeklyCompletedCount}/${state.weeklyTargetCount}",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryDivider()
                    TelemetryCell(
                        label = "Workouts",
                        value = "${member.stats.totalWorkouts}",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryDivider()
                    TelemetryCell(
                        label = "Protein",
                        value = "${state.proteinLoggedGrams}g",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Embedded CHECK IN / ENTRANCE VERIFIED CTA Dock
            val ctaGradient = if (checkedIn) {
                listOf(Color(0xFF10B981), Color(0xFF0D9488))
            } else {
                listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("home_today_attendance_card"),
                shape = CircleShape,
                shadowElevation = 4.dp,
                onClick = onCheckInClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(ctaGradient))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (checkedIn) Icons.Rounded.CheckCircle else Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (checkedIn) "ENTRANCE VERIFIED" else "CHECK IN",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WeeklyRhythmStripCard(
    days: List<RhythmDaySlot>,
    completedCount: Int,
    targetCount: Int,
    onCheckInClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    var inspectedDayKey by remember { mutableStateOf<String?>(null) }
    val inspectedSlot = days.firstOrNull { it.dateKey == inspectedDayKey }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_weekly_rhythm_card"),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color(0xFF243558) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "7-DAY RHYTHM",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.infoCyan
                    )
                    Text(
                        text = "$completedCount of $targetCount target sessions",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Tap day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { slot ->
                    val isSelected = inspectedDayKey == slot.dateKey
                    val (bg, border, contentColor) = when (slot.state) {
                        RhythmDayState.COMPLETED_WORKOUT -> Triple(
                            semantic.activeGreenContainer,
                            semantic.activeGreen,
                            semantic.activeGreen
                        )
                        RhythmDayState.REST_BRIDGE -> Triple(
                            semantic.infoCyanContainer,
                            semantic.infoCyan,
                            semantic.infoCyan
                        )
                        RhythmDayState.TODAY_PENDING -> Triple(
                            if (isDark) Color(0xFF172C4D) else MaterialTheme.colorScheme.primaryContainer,
                            Color(0xFF38BDF8),
                            Color(0xFF38BDF8)
                        )
                        RhythmDayState.MISSED -> Triple(
                            if (isDark) Color(0xFF0D1424) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            if (isDark) Color(0xFF1E2B45) else MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        RhythmDayState.UPCOMING -> Triple(
                            if (isDark) Color(0xFF0D1424) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            if (isDark) Color(0xFF1E2B45) else MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("rhythm_day_${slot.dateKey}"),
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, border),
                        onClick = {
                            when (slot.state) {
                                RhythmDayState.TODAY_PENDING -> onCheckInClick()
                                RhythmDayState.COMPLETED_WORKOUT,
                                RhythmDayState.REST_BRIDGE -> {
                                    inspectedDayKey = if (isSelected) null else slot.dateKey
                                }
                                else -> inspectedDayKey = null
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = slot.dayInitial,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = contentColor
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(contentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                when (slot.state) {
                                    RhythmDayState.COMPLETED_WORKOUT -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = slot.fullDayLabel,
                                        tint = contentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    RhythmDayState.REST_BRIDGE -> Icon(
                                        imageVector = Icons.Rounded.Hotel,
                                        contentDescription = slot.fullDayLabel,
                                        tint = contentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    RhythmDayState.TODAY_PENDING -> Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = "Check in today",
                                        tint = contentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    else -> Text(
                                        text = slot.dayNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = inspectedSlot != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                inspectedSlot?.let { slot ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) Color(0xFF0C1426) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = semantic.infoCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${slot.fullDayLabel} • ${slot.checkInTime.orEmpty()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = slot.zoneLabel.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MembershipPassStripCard(
    memberCode: String,
    membership: MembershipOverview,
    onManageMembership: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    var expanded by remember { mutableStateOf(false) }
    val daysRemaining = membership.currentCycle.daysRemaining.coerceAtLeast(0)
    val totalDays = membership.currentCycle.totalDaysInCycle.coerceAtLeast(1)
    val daysFraction = (daysRemaining.toFloat() / totalDays).coerceIn(0.06f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = daysFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "pass_days_ring"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("home_membership_pass_card"),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color(0xFF243558) else MaterialTheme.colorScheme.outlineVariant
        ),
        onClick = { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 4.dp.toPx()
                        val inset = stroke / 2f
                        drawArc(
                            color = if (isDark) Color(0xFF213152) else Color(0xFFD6E4FF),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = semantic.activeGreen,
                            startAngle = -90f,
                            sweepAngle = animatedFraction * 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${daysRemaining}d",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = semantic.infoCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = membership.planName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Renews ${membership.nextRenewalDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                MembershipStatusBadge(status = membership.status)
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle pass details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(
                        color = if (isDark) Color(0xFF213152) else MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "PASS ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = memberCode,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "BILLING WINDOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${membership.currentCycle.startDate} – ${membership.currentCycle.endDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(14.dp),
                        color = semantic.infoCyanContainer,
                        border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.45f)),
                        onClick = onManageMembership
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manage Pass & Payments",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = semantic.infoCyan
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = semantic.infoCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClubPulseSpotlightCard(
    announcement: GymAnnouncement?,
    activeOffer: PromotionalOfferDoc?,
    onOpenAnnouncements: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    val cardAccent = semantic.warningAmber
    val border = if (isDark) Color(0xFF473A20) else Color(0xFFF0D9A3)
    val arrowBg = if (isDark) Color(0xFF332914) else Color(0xFFFEF3C7)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("home_latest_announcement_card"),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) Color(0xFF121C33) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, border),
        onClick = onOpenAnnouncements
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFF59E0B)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "Club Pulse",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Club Pulse Spotlight",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (announcement != null) {
                            Text(
                                text = "${announcement.category.label} • ${announcement.dateLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cardAccent
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(arrowBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Club Announcements",
                        tint = cardAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (activeOffer != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.infoCyanContainer,
                    border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = semantic.infoCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${activeOffer.badgeText}: ${activeOffer.title}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (announcement != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = announcement.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "View club events, challenges, and coaching schedules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeroModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val isDark = semantic.isDark
    Surface(
        shape = CircleShape,
        color = if (selected) {
            if (isDark) Color(0xFF1A3356) else MaterialTheme.colorScheme.primary
        } else Color.Transparent,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun KineticDialRing(
    progress: Float,
    primaryColor: Color,
    secondaryColor: Color,
    trackColor: Color,
    centerValue: String,
    centerLabel: String
) {
    Box(
        modifier = Modifier.size(134.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val dialRadius = size.minDimension * 0.47f

            val tickCount = 28
            for (i in 0 until tickCount) {
                val angleRad = Math.toRadians((i * (360.0 / tickCount)) - 90.0)
                val innerR = if (i % 7 == 0) dialRadius - 7.dp.toPx() else dialRadius - 4.dp.toPx()
                val start = Offset(
                    x = center.x + (innerR * kotlin.math.cos(angleRad)).toFloat(),
                    y = center.y + (innerR * kotlin.math.sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (dialRadius * kotlin.math.cos(angleRad)).toFloat(),
                    y = center.y + (dialRadius * kotlin.math.sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (i % 7 == 0) primaryColor.copy(alpha = 0.6f) else trackColor,
                    start = start,
                    end = end,
                    strokeWidth = if (i % 7 == 0) 2.dp.toPx() else 1.2.dp.toPx()
                )
            }

            val arcInset = 14.dp.toPx()
            val arcSize = Size(
                width = size.width - arcInset * 2,
                height = size.height - arcInset * 2
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, primaryColor)),
                startAngle = -90f,
                sweepAngle = progress.coerceIn(0.08f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = primaryColor
            )
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TelemetryDivider() {
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = 24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
