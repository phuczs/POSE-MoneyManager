package com.example.moneymanager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.moneymanager.R
import com.example.moneymanager.ui.theme.MoneyManagerTheme
import com.example.moneymanager.ui.theme.MoneyTheme

private val DarkPillSurfaceColor = Color(0xFF171D1B)
private val DarkPillBorderColor = Color(0xFF2E3734)
private val DarkMutedNavSlate = Color(0xFF8C9AAD)
private val DarkAddBorderRim = Color(0xFF4B5753)

enum class BottomNavTab {
    HOME,
    TRANSACTIONS,
    BUDGETS,
    PROFILE
}

/**
 * Compact theme-aware floating capsule navigation bar with a raised center action squircle
 * supporting both quick tap and hold-to-drag radial menu.
 */
@Composable
fun FloatingNavBar(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRadialMenuOpen: Boolean = false,
    onAddCenterPositioned: (Offset) -> Unit = {},
    onAddLongPressStart: () -> Unit = {},
    onAddDragOffsetChanged: (Offset) -> Unit = {},
    onAddDragRelease: () -> Unit = {},
    onAddDragCancel: () -> Unit = {}
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val horizontalOuterPadding = if (screenWidthDp < 360) 10.dp else 14.dp
    val centerSlotWidth = if (screenWidthDp < 360) 56.dp else 60.dp
    val centerButtonSize = if (screenWidthDp < 360) 46.dp else 48.dp

    val isDark = MoneyTheme.colors.isDark
    val accentColor = MaterialTheme.colorScheme.primary
    val pillSurfaceColor by animateColorAsState(
        targetValue = if (isDark) DarkPillSurfaceColor else MaterialTheme.colorScheme.surface,
        label = "navPillSurface"
    )
    val pillBorderColor by animateColorAsState(
        targetValue = if (isDark) DarkPillBorderColor else MoneyTheme.colors.subtleBorder,
        label = "navPillBorder"
    )
    val activeIconColor = if (isDark) Color(0xFF00C47D) else accentColor
    val activeLabelColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
    val unselectedColor = if (isDark) DarkMutedNavSlate else MaterialTheme.colorScheme.onSurfaceVariant
    val activeIndicatorBg = if (isDark) accentColor.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.12f)
    val addRimColor = if (isDark) DarkAddBorderRim.copy(alpha = 0.8f) else MaterialTheme.colorScheme.surface
    val pillShadowAlphaAmbient = if (isDark) 0.42f else 0.12f
    val pillShadowAlphaSpot = if (isDark) 0.48f else 0.18f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalOuterPadding, vertical = 6.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Compact floating capsule container
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = Color.Black.copy(alpha = pillShadowAlphaAmbient),
                        spotColor = Color.Black.copy(alpha = pillShadowAlphaSpot)
                    ),
                shape = RoundedCornerShape(28.dp),
                color = pillSurfaceColor,
                border = BorderStroke(1.dp, pillBorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FloatingNavItem(
                        selected = selectedTab == BottomNavTab.HOME,
                        selectedIcon = Icons.Rounded.Home,
                        unselectedIcon = Icons.Outlined.Home,
                        label = stringResource(R.string.nav_home),
                        activeIconColor = activeIconColor,
                        activeLabelColor = activeLabelColor,
                        unselectedColor = unselectedColor,
                        activeIndicatorBg = activeIndicatorBg,
                        onClick = { onSelectTab(BottomNavTab.HOME) }
                    )

                    FloatingNavItem(
                        selected = selectedTab == BottomNavTab.TRANSACTIONS,
                        selectedIcon = Icons.Rounded.SwapVert,
                        unselectedIcon = Icons.Rounded.SwapVert,
                        label = stringResource(R.string.nav_transactions),
                        activeIconColor = activeIconColor,
                        activeLabelColor = activeLabelColor,
                        unselectedColor = unselectedColor,
                        activeIndicatorBg = activeIndicatorBg,
                        onClick = { onSelectTab(BottomNavTab.TRANSACTIONS) }
                    )

                    Spacer(modifier = Modifier.width(centerSlotWidth))

                    FloatingNavItem(
                        selected = selectedTab == BottomNavTab.BUDGETS,
                        selectedIcon = Icons.Rounded.PieChart,
                        unselectedIcon = Icons.Outlined.PieChart,
                        label = stringResource(R.string.nav_budgets),
                        activeIconColor = activeIconColor,
                        activeLabelColor = activeLabelColor,
                        unselectedColor = unselectedColor,
                        activeIndicatorBg = activeIndicatorBg,
                        onClick = { onSelectTab(BottomNavTab.BUDGETS) }
                    )

                    FloatingNavItem(
                        selected = selectedTab == BottomNavTab.PROFILE,
                        selectedIcon = Icons.Rounded.Person,
                        unselectedIcon = Icons.Outlined.Person,
                        label = stringResource(R.string.nav_profile),
                        activeIconColor = activeIconColor,
                        activeLabelColor = activeLabelColor,
                        unselectedColor = unselectedColor,
                        activeIndicatorBg = activeIndicatorBg,
                        onClick = { onSelectTab(BottomNavTab.PROFILE) }
                    )
                }
            }

            // Compact raised accent squircle '+' button with hold-to-drag gesture
            val haptic = LocalHapticFeedback.current
            val buttonScale by animateFloatAsState(
                targetValue = if (isRadialMenuOpen) 0.90f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "addBtnScale"
            )
            val gradientTop = if (isRadialMenuOpen) Color(0xFF1B5E20) else if (isDark) Color(0xFF00C47D) else accentColor
            val gradientBottom = if (isRadialMenuOpen) Color(0xFF144718) else if (isDark) Color(0xFF00965E) else MoneyTheme.colors.headerBackground

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .size(centerButtonSize)
                    .scale(buttonScale)
                    .onGloballyPositioned { coords ->
                        onAddCenterPositioned(coords.boundsInRoot().center)
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var longPressActivated = false
                            var finishedCleanly = false

                            try {
                                val quickRelease = withTimeoutOrNull(240L) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            return@withTimeoutOrNull change
                                        }
                                    }
                                    null
                                }

                                if (quickRelease != null) {
                                    quickRelease.consume()
                                    finishedCleanly = true
                                    onAddClick()
                                    return@awaitEachGesture
                                }

                                // Kích hoạt chế độ nhấn giữ bung 4 section
                                longPressActivated = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAddLongPressStart()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val delta = change.position - startPos
                                    if (change.pressed) {
                                        change.consume()
                                        onAddDragOffsetChanged(delta)
                                    } else {
                                        change.consume()
                                        finishedCleanly = true
                                        onAddDragRelease()
                                        break
                                    }
                                }
                            } finally {
                                if (longPressActivated && !finishedCleanly) {
                                    onAddDragCancel()
                                }
                            }
                        }
                    }
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = accentColor.copy(alpha = if (isDark) 0.55f else 0.35f),
                        spotColor = accentColor.copy(alpha = if (isDark) 0.65f else 0.45f)
                    ),
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.5.dp, addRimColor)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(gradientTop, gradientBottom)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_transaction),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.FloatingNavItem(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    label: String,
    activeIconColor: Color,
    activeLabelColor: Color,
    unselectedColor: Color,
    activeIndicatorBg: Color,
    onClick: () -> Unit
) {
    val iconColor by animateColorAsState(
        targetValue = if (selected) activeIconColor else unselectedColor,
        label = "navIconColor"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) activeLabelColor else unselectedColor,
        label = "navLabelColor"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) activeIndicatorBg else Color.Transparent,
        label = "navPillBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "navIconScale"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(pillBg)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier
                    .size(19.dp)
                    .scale(iconScale)
            )
        }

        Spacer(modifier = Modifier.height(1.dp))

        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF0F2F5, name = "Light")
@Composable
private fun FloatingNavBarLightPreview() {
    MoneyManagerTheme(darkTheme = false) {
        FloatingNavBar(
            selectedTab = BottomNavTab.HOME,
            onSelectTab = {},
            onAddClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1110, name = "Dark")
@Composable
private fun FloatingNavBarDarkPreview() {
    MoneyManagerTheme(darkTheme = true) {
        FloatingNavBar(
            selectedTab = BottomNavTab.HOME,
            onSelectTab = {},
            onAddClick = {}
        )
    }
}