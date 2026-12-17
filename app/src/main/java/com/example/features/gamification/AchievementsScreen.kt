package com.example.features.gamification

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.AchievementBadgeUi
import com.example.models.BadgeTier
import com.example.ui.components.ApexSubScreenTopBar
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.PodiumGold

private enum class AchievementsFilter {
    ALL,
    UNLOCKED,
    IN_PROGRESS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AchievementsScreen(
    badges: List<AchievementBadgeUi>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var activeFilter by remember { mutableStateOf(AchievementsFilter.ALL) }
    var inspectedBadge by remember { mutableStateOf<AchievementBadgeUi?>(null) }

    BackHandler(onBack = onNavigateBack)

    val unlockedCount = remember(badges) { badges.count { it.isUnlocked } }
    val inProgressCount = (badges.size - unlockedCount).coerceAtLeast(0)
    val completionFraction = if (badges.isEmpty()) 0f else unlockedCount.toFloat() / badges.size.toFloat()
    val animatedCompletion by animateFloatAsState(
        targetValue = completionFraction,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "achievements_screen_completion"
    )

    val filteredBadges = remember(badges, activeFilter) {
        when (activeFilter) {
            AchievementsFilter.ALL -> badges
            AchievementsFilter.UNLOCKED -> badges.filter { it.isUnlocked }
            AchievementsFilter.IN_PROGRESS -> badges.filter { !it.isUnlocked }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("achievements_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ApexSubScreenTopBar(
                title = stringResource(R.string.badges_section_title),
                subtitle = "$unlockedCount of ${badges.size} unlocked",
                onBackClick = onNavigateBack
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val horizontalPad = if (maxWidth < 360.dp) 14.dp else 18.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = 14.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "summary_card") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("achievements_summary_card"),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, PodiumGold.copy(alpha = 0.42f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            PodiumGold.copy(alpha = 0.14f),
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = PodiumGold.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, PodiumGold.copy(alpha = 0.42f)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = PodiumGold,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Club Milestones & Trophies",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val percent = (completionFraction * 100).toInt()
                                    Text(
                                        text = "$percent% complete • $unlockedCount earned, $inProgressCount remaining",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { animatedCompletion },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = PodiumGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BadgeTier.entries.forEach { tier ->
                                    val tierTotal = badges.count { it.definition.tier == tier }
                                    val tierUnlocked = badges.count { it.definition.tier == tier && it.isUnlocked }
                                    if (tierTotal > 0) {
                                        val tierColor = badgeTierColor(tier, semantic.infoCyan)
                                        Surface(
                                            shape = CircleShape,
                                            color = tierColor.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, tierColor.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "${tier.label} $tierUnlocked/$tierTotal",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = tierColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "filter_chips") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeFilter == AchievementsFilter.ALL,
                            onClick = { activeFilter = AchievementsFilter.ALL },
                            label = { Text("All (${badges.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("achievements_filter_all")
                        )
                        FilterChip(
                            selected = activeFilter == AchievementsFilter.UNLOCKED,
                            onClick = { activeFilter = AchievementsFilter.UNLOCKED },
                            label = { Text("Unlocked ($unlockedCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = semantic.activeGreenContainer,
                                selectedLabelColor = semantic.activeGreen
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("achievements_filter_unlocked")
                        )
                        FilterChip(
                            selected = activeFilter == AchievementsFilter.IN_PROGRESS,
                            onClick = { activeFilter = AchievementsFilter.IN_PROGRESS },
                            label = { Text("In Progress ($inProgressCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = semantic.infoCyanContainer,
                                selectedLabelColor = semantic.infoCyan
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("achievements_filter_progress")
                        )
                    }
                }

                if (filteredBadges.isEmpty()) {
                    item(key = "empty_badges") {
                        EmptyStateView(
                            icon = Icons.Rounded.WorkspacePremium,
                            title = "Nothing in this filter",
                            subtitle = "Check another category or keep logging sessions and nutrition goals."
                        )
                    }
                } else {
                    items(filteredBadges, key = { it.definition.key }) { badge ->
                        AchievementBadgeRowCard(
                            badge = badge,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inspectedBadge = badge
                            }
                        )
                    }
                }
            }
        }
    }

    inspectedBadge?.let { selected ->
        BadgeDetailDialog(
            badge = selected,
            onDismiss = { inspectedBadge = null }
        )
    }
}

@Composable
private fun AchievementBadgeRowCard(
    badge: AchievementBadgeUi,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val tierColor = badgeTierColor(badge.definition.tier, semantic.infoCyan)
    val animatedProgress by animateFloatAsState(
        targetValue = badge.progressFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "badge_row_progress_${badge.definition.key}"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .alpha(if (badge.isUnlocked) 1f else 0.85f)
            .testTag("badge_tile_${badge.definition.key}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (badge.isUnlocked) 3.dp else 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (badge.isUnlocked) tierColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (badge.isUnlocked) {
                        Brush.horizontalGradient(
                            listOf(tierColor.copy(alpha = 0.11f), MaterialTheme.colorScheme.surface)
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
                        )
                    }
                )
                .padding(15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (badge.isUnlocked) {
                            Brush.linearGradient(
                                listOf(tierColor.copy(alpha = 0.34f), tierColor.copy(alpha = 0.12f))
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (badge.isUnlocked) badgeIconForKey(badge.definition.iconKey) else Icons.Rounded.Lock,
                    contentDescription = badge.definition.title,
                    tint = if (badge.isUnlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = badge.definition.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = tierColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = badge.definition.tier.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = tierColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = badge.definition.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape),
                        color = if (badge.isUnlocked) semantic.activeGreen else tierColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    if (badge.isUnlocked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Unlocked",
                                tint = semantic.activeGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = badge.unlockedDateLabel ?: "Unlocked",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.activeGreen
                            )
                        }
                    } else {
                        Text(
                            text = "${badge.currentProgress}/${badge.definition.targetValue}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
