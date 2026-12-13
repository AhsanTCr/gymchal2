package com.example.remote

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGymSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AnalyticsMemberFilter(val label: String) {
    ALL("All"),
    ATTENDED("Attended Gym"),
    POPUP_TAPPERS("Tapped Popup"),
    ONLINE("Online")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioAnalyticsPane(
    context: Context,
    analytics: DeveloperStudioAnalytics,
    onRefresh: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AnalyticsMemberFilter.ALL) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Live Club & Popup Analytics",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            val updatedText = if (analytics.lastRefreshedMs > 0L) {
                "Updated ${SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(analytics.lastRefreshedMs))}"
            } else {
                "Real-time Firestore club telemetry"
            }
            Text(
                text = updatedText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onRefresh,
            enabled = !analytics.isLoading,
            modifier = Modifier.testTag("dev_studio_analytics_refresh")
        ) {
            if (analytics.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.size(6.dp))
            Text("Refresh")
        }
    }

    if (!analytics.errorMessage.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = semantic.alertCoralContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = analytics.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.alertCoral,
                modifier = Modifier.padding(12.dp)
            )
        }
    }

    // Section 1: Promotional Popup Engagement
    Text(
        text = "Promotional Popup Engagement",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnalyticsStatTile(
            icon = Icons.Rounded.TouchApp,
            label = "Users Tapped Popup",
            value = analytics.popupUniqueUsersTappedCount.toString(),
            subtitle = "${analytics.popupTotalTapsCount} total taps",
            accent = semantic.activeGreen,
            container = semantic.activeGreenContainer,
            modifier = Modifier.weight(1f)
        )
        AnalyticsStatTile(
            icon = Icons.Rounded.Visibility,
            label = "Popup Viewers",
            value = analytics.popupUniqueUsersViewedCount.toString(),
            subtitle = "${analytics.popupImpressionsCount} views",
            accent = semantic.infoCyan,
            container = semantic.infoCyanContainer,
            modifier = Modifier.weight(1f)
        )
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnalyticsBreakdownBadge("Donate / Copy: ${analytics.donateCtaTapsCount}", MaterialTheme.colorScheme.primary)
        AnalyticsBreakdownBadge("WhatsApp CTA: ${analytics.whatsAppCtaTapsCount}", semantic.activeGreen)
        AnalyticsBreakdownBadge("Links / Social: ${analytics.supportLinkTapsCount}", semantic.infoCyan)
        AnalyticsBreakdownBadge("Closed (X): ${analytics.popupDismissCount}", semantic.warningAmber)
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // Section 2: Gym Attendance & Membership Health
    Text(
        text = "Gym Attendance & Club Activity",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnalyticsStatTile(
            icon = Icons.Rounded.FitnessCenter,
            label = "Members Went to Gym",
            value = analytics.membersAttendedEverCount.toString(),
            subtitle = "of ${analytics.totalMembersCount} total",
            accent = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f)
        )
        AnalyticsStatTile(
            icon = Icons.Rounded.QrCodeScanner,
            label = "Checked In Today",
            value = analytics.checkedInTodayCount.toString(),
            subtitle = "${analytics.totalGymCheckInsRecorded} total scans",
            accent = semantic.activeGreen,
            container = semantic.activeGreenContainer,
            modifier = Modifier.weight(1f)
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnalyticsStatTile(
            icon = Icons.Rounded.Groups,
            label = "Online Right Now",
            value = analytics.onlineNowCount.toString(),
            subtitle = "Active passes: ${analytics.activeMembershipsCount}",
            accent = semantic.infoCyan,
            container = semantic.infoCyanContainer,
            modifier = Modifier.weight(1f)
        )
        AnalyticsStatTile(
            icon = Icons.Rounded.DirectionsRun,
            label = "Top Streak",
            value = "${analytics.topStreakDays}d",
            subtitle = "Referrals: ${analytics.totalVerifiedReferrals}",
            accent = semantic.warningAmber,
            container = semantic.warningAmberContainer,
            modifier = Modifier.weight(1f)
        )
    }

    if (analytics.expiringOrOverdueCount > 0) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = semantic.warningAmberContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${analytics.expiringOrOverdueCount} memberships are Expiring Soon, Overdue, or Expired.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (analytics.recentPopupActors.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "Recent Popup Activity (${analytics.recentPopupActors.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            analytics.recentPopupActors.take(8).forEach { actor ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = actor.memberName.ifBlank { "Member" },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = actor.lastActionLabel.ifBlank { "Viewed Popup" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (actor.totalPopupTaps > 0) semantic.activeGreenContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = "${actor.totalPopupTaps} taps • ${actor.totalImpressions} views",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (actor.totalPopupTaps > 0) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Text(
        text = "Per-Member Gym & Popup Breakdown (${analytics.memberRows.size})",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    )
    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search Member Name or @handle") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnalyticsMemberFilter.entries.forEach { item ->
            FilterChip(
                selected = filter == item,
                onClick = { filter = item },
                label = { Text(item.label) }
            )
        }
    }

    val filteredRows = remember(analytics.memberRows, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        analytics.memberRows
            .filter { row ->
                val matchesFilter = when (filter) {
                    AnalyticsMemberFilter.ALL -> true
                    AnalyticsMemberFilter.ATTENDED -> row.totalVisits > 0 || row.monthlyVisits > 0
                    AnalyticsMemberFilter.POPUP_TAPPERS -> row.popupTaps > 0
                    AnalyticsMemberFilter.ONLINE -> row.isOnline
                }
                val matchesQuery = q.isBlank() ||
                    row.memberName.lowercase().contains(q) ||
                    row.handle.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
            .take(40)
    }

    if (filteredRows.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (analytics.isLoading) "Loading club records..." else "No matching member analytics yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredRows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (row.checkedInToday) semantic.activeGreen.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = row.memberName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (row.handle.isNotBlank()) {
                                    Text(
                                        text = "@${row.handle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (row.checkedInToday) {
                                Surface(shape = CircleShape, color = semantic.activeGreenContainer) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = semantic.activeGreen,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "In Today",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = semantic.activeGreen
                                        )
                                    }
                                }
                            } else if (row.isOnline) {
                                Surface(shape = CircleShape, color = semantic.infoCyanContainer) {
                                    Text(
                                        text = "Online",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.infoCyan,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Gym Visits: ${row.totalVisits} • Streak: ${row.currentStreakDays}d • Popup: ${row.popupTaps} taps (${row.popupImpressions} views)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnalyticsBreakdownBadge(text: String, accent: Color) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
