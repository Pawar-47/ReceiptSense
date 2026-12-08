package com.receiptsense.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.navigation.Routes
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.LocalHighContrast

data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * 4 balanced Samsung One UI 9 navigation destinations so labels remain crisp and legible
 * at every font scale, while Global Search launches from screen headers.
 */
val topLevelDestinations = listOf(
    TopLevelDestination(Routes.HOME, "Home", AppIcons.home, AppIcons.homeFilled),
    TopLevelDestination(Routes.PURCHASES, "Vault", AppIcons.purchases, AppIcons.purchasesFilled),
    TopLevelDestination(Routes.DEADLINES, "Deadlines", AppIcons.deadlines, AppIcons.deadlinesFilled),
    TopLevelDestination(Routes.CLAIMS, "Claims", AppIcons.claims, AppIcons.claimsFilled),
)

/**
 * Samsung One UI 9 Floating Translucent Capsule Bottom Dock.
 */
@Composable
fun AppBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkTheme.current
    val highContrast = LocalHighContrast.current
    val scheme = MaterialTheme.colorScheme

    val dockContainer = when {
        highContrast && isDark -> Color(0xFF141418)
        highContrast -> Color(0xFFFFFFFF)
        isDark -> Color(0xFF1A1A21)
        else -> Color(0xFFFFFFFF)
    }
    val dockBorder = when {
        highContrast -> BorderStroke(1.25.dp, scheme.outlineVariant)
        isDark -> BorderStroke(0.75.dp, Color.White.copy(alpha = 0.10f))
        else -> BorderStroke(0.75.dp, Color.Black.copy(alpha = 0.06f))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = dockContainer,
            contentColor = scheme.onSurface,
            border = dockBorder,
            shadowElevation = if (isDark) 0.dp else 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topLevelDestinations.forEach { destination ->
                    val selected = currentRoute == destination.route
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            scheme.primaryContainer.copy(alpha = if (isDark) 0.78f else 0.95f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "oneUiDockPill",
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "oneUiDockTint",
                    )

                    Surface(
                        onClick = { onNavigate(destination.route) },
                        shape = RoundedCornerShape(26.dp),
                        color = pillColor,
                        contentColor = tint,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_tab_${destination.route}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        ) {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.icon,
                                contentDescription = destination.label,
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Adaptive side navigation rail for medium/expanded screens (tablets & foldables). */
@Composable
fun AppNavigationRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onAddPurchase: () -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        header = {
            FloatingActionButton(
                onClick = onAddPurchase,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .padding(top = 12.dp)
                    .testTag("add_purchase_rail_fab"),
            ) {
                Icon(AppIcons.addPhoto, contentDescription = "Add purchase")
            }
            Spacer(Modifier.height(12.dp))
        },
    ) {
        topLevelDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(destination.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) destination.selectedIcon else destination.icon,
                        contentDescription = destination.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_rail_${destination.route}"),
            )
        }
    }
}

/**
 * Samsung One UI 9 continuous-corner squircle/capsule Scan button positioned in the thumb zone.
 */
@Composable
fun AddPurchaseFab(
    expanded: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (expanded) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp,
            ),
            icon = {
                Icon(
                    AppIcons.camera,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = {
                Text(
                    text = "Scan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            modifier = modifier.testTag("add_purchase_fab"),
        )
    } else {
        FloatingActionButton(
            onClick = onClick,
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp,
            ),
            modifier = modifier.testTag("add_purchase_fab"),
        ) {
            Icon(
                AppIcons.addPhoto,
                contentDescription = "Add purchase",
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
