package com.example.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGymSemanticColors

data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isPrimaryQr: Boolean = false
)

val memberBottomTabs = listOf(
    BottomNavTab(
        route = AppRoutes.ROUTE_MEMBER_HOME,
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    BottomNavTab(
        route = AppRoutes.ROUTE_LEADERBOARD,
        label = "Ranks",
        selectedIcon = Icons.Rounded.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_tab_leaderboard"
    ),
    BottomNavTab(
        route = AppRoutes.ROUTE_MEMBER_CHAT,
        label = "Chat",
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_tab_chat",
        isPrimaryQr = true
    ),
    BottomNavTab(
        route = AppRoutes.ROUTE_DAILY_GOALS,
        label = "Goals",
        selectedIcon = Icons.Rounded.Restaurant,
        unselectedIcon = Icons.Outlined.Restaurant,
        testTag = "nav_tab_goals"
    ),
    BottomNavTab(
        route = AppRoutes.ROUTE_MEMBER_PROFILE,
        label = "Profile",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_tab_profile"
    )
)

@Composable
fun MemberBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    chatUnreadCount: Int = 0,
    newBadgeRoute: String? = null,
    newBadgeLabel: String = "NEW",
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val semantic = LocalGymSemanticColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 3.dp,
        shadowElevation = 10.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle luminous top border hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                semantic.infoCyan.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                semantic.infoCyan.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                memberBottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    StudioBottomTabItem(
                        tab = tab,
                        selected = selected,
                        chatUnreadCount = chatUnreadCount,
                        showNewBadge = newBadgeRoute == tab.route,
                        newBadgeLabel = newBadgeLabel,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(tab.route)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioBottomTabItem(
    tab: BottomNavTab,
    selected: Boolean,
    chatUnreadCount: Int,
    showNewBadge: Boolean,
    newBadgeLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val interactionSource = remember { MutableInteractionSource() }

    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "tab_pill_alpha_${tab.route}"
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-1.5).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "tab_lift_${tab.route}"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "tab_label_color_${tab.route}"
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            tab.isPrimaryQr && selected -> MaterialTheme.colorScheme.onPrimary
            selected -> MaterialTheme.colorScheme.primary
            tab.isPrimaryQr -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "tab_icon_color_${tab.route}"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
            .testTag(tab.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier.offset(y = liftY),
            contentAlignment = Alignment.Center
        ) {
            if (tab.isPrimaryQr) {
                val centerOrbBrush = if (selected) {
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, semantic.infoCyan)
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 32.dp)
                            .clip(CircleShape)
                            .background(centerOrbBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = iconColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    NavTabBadge(
                        chatUnreadCount = chatUnreadCount,
                        showNewBadge = showNewBadge,
                        newBadgeLabel = newBadgeLabel,
                        isChatTab = true
                    )
                }
            } else {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 30.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = pillAlpha * 0.85f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = iconColor,
                            modifier = Modifier
                                .size(20.dp)
                                .scale(if (selected) 1.06f else 1f)
                        )
                    }
                    if (showNewBadge) {
                        NavTabBadge(
                            chatUnreadCount = 0,
                            showNewBadge = true,
                            newBadgeLabel = newBadgeLabel,
                            isChatTab = false,
                            customTag = "nav_tab_new_badge_${tab.testTag}"
                        )
                    }
                }
            }
        }

        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        // Subtle active pill indicator bar
        Box(
            modifier = Modifier
                .width(if (selected) 16.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                )
        )
    }
}

@Composable
fun MemberNavigationRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    chatUnreadCount: Int = 0,
    newBadgeRoute: String? = null,
    newBadgeLabel: String = "NEW",
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                memberBottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigate(tab.route)
                        },
                        modifier = Modifier.testTag("${tab.testTag}_rail"),
                        icon = {
                            NavTabIcon(
                                tab = tab,
                                selected = selected,
                                chatUnreadCount = chatUnreadCount,
                                showNewBadge = newBadgeRoute == tab.route,
                                newBadgeLabel = newBadgeLabel
                            )
                        },
                        label = {
                            NavTabLabel(label = tab.label, selected = selected)
                        },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
        VerticalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun NavTabBadge(
    chatUnreadCount: Int,
    showNewBadge: Boolean,
    newBadgeLabel: String,
    isChatTab: Boolean,
    customTag: String? = null
) {
    val visible = (isChatTab && chatUnreadCount > 0) || showNewBadge
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)) + fadeIn(tween(160)),
        exit = scaleOut() + fadeOut(tween(140))
    ) {
        val badgeText = when {
            isChatTab && chatUnreadCount > 99 -> "99+"
            isChatTab && chatUnreadCount > 0 -> chatUnreadCount.toString()
            else -> newBadgeLabel.take(6).uppercase()
        }
        Surface(
            modifier = Modifier.testTag(customTag ?: "nav_tab_chat_badge"),
            shape = CircleShape,
            color = if (isChatTab && chatUnreadCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = if (isChatTab && chatUnreadCount > 0) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    tab: BottomNavTab,
    selected: Boolean,
    chatUnreadCount: Int,
    showNewBadge: Boolean = false,
    newBadgeLabel: String = "NEW"
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_icon_scale_${tab.route}"
    )

    if (tab.isPrimaryQr) {
        val pillColor by animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            animationSpec = tween(200),
            label = "chat_pill_bg"
        )
        val iconTint by animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            animationSpec = tween(200),
            label = "chat_pill_tint"
        )
        Box(
            modifier = Modifier.scale(iconScale),
            contentAlignment = Alignment.TopEnd
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(pillColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            NavTabBadge(
                chatUnreadCount = chatUnreadCount,
                showNewBadge = showNewBadge,
                newBadgeLabel = newBadgeLabel,
                isChatTab = true
            )
        }
    } else {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                modifier = Modifier.scale(iconScale)
            )
            if (showNewBadge) {
                NavTabBadge(
                    chatUnreadCount = 0,
                    showNewBadge = true,
                    newBadgeLabel = newBadgeLabel,
                    isChatTab = false,
                    customTag = "nav_tab_new_badge_${tab.testTag}"
                )
            }
        }
    }
}

@Composable
private fun NavTabLabel(
    label: String,
    selected: Boolean
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
