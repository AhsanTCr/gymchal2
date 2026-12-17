package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.MembershipStatus
import com.example.ui.theme.LocalGymSemanticColors

@Composable
fun MembershipStatusBadge(
    status: MembershipStatus,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val (fg, bg, icon) = when (status) {
        MembershipStatus.ACTIVE -> Triple(semantic.activeGreen, semantic.activeGreenContainer, Icons.Rounded.CheckCircle)
        MembershipStatus.EXPIRING_SOON -> Triple(semantic.warningAmber, semantic.warningAmberContainer, Icons.Rounded.Schedule)
        MembershipStatus.EXPIRED -> Triple(semantic.alertCoral, semantic.alertCoralContainer, Icons.Rounded.Error)
        MembershipStatus.PAYMENT_OVERDUE -> Triple(semantic.alertCoral, semantic.alertCoralContainer, Icons.Rounded.Warning)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun OfflineStatusBanner(
    modifier: Modifier = Modifier,
    title: String = "Offline — Connect to the internet",
    onRetryCheck: (() -> Unit)? = null,
    testTag: String = "offline_status_banner"
) {
    val semantic = LocalGymSemanticColors.current
    Surface(
        onClick = { onRetryCheck?.invoke() },
        enabled = onRetryCheck != null,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = semantic.warningAmberContainer.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.warningAmber.copy(alpha = 0.16f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = title,
                        tint = semantic.warningAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onRetryCheck != null) {
                Text(
                    text = "Recheck",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.warningAmber
                )
            }
        }
    }
}

