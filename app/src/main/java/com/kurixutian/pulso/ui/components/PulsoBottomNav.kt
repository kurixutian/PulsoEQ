package com.kurixutian.pulso.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kurixutian.pulso.ui.theme.PulsoMotion
import com.kyant.backdrop.Backdrop

enum class PulsoTab(val label: String) {
    EQ("EQ"),
    PROFILES("Profiles"),
    APPS("Apps"),
    SETTINGS("Settings");

    val icon: ImageVector
        get() = when (this) {
            EQ -> PulsoIcons.Tune
            PROFILES -> PulsoIcons.Bookmark
            APPS -> PulsoIcons.Apps
            SETTINGS -> PulsoIcons.Settings
        }
}

/** Icon-only floating Liquid Glass bottom navigation bar (clean, minimal, zero labels). */
@Composable
fun PulsoBottomNav(
    selectedTab: PulsoTab,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onSelectTab: (PulsoTab) -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val indicatorIndex by animateFloatAsState(
        targetValue = selectedTab.ordinal.toFloat(),
        animationSpec = PulsoMotion.NavIndicatorSpring,
        label = "pulsoNavIndicator"
    )

    Box(
        modifier = modifier.liquidGlassChrome(
            backdrop = backdrop,
            fallbackShape = RoundedCornerShape(32.dp),
            frostPercentFloor = 24,
            edgeOptics = true
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val count = PulsoTab.entries.size.toFloat()
            val slotWidth = maxWidth / count
            val indicatorWidth = (slotWidth - 12.dp).coerceAtLeast(48.dp)
            val indicatorOffsetX = slotWidth * indicatorIndex + (slotWidth - indicatorWidth) / 2f

            Box(
                modifier = Modifier
                    .offset { IntOffset(with(density) { indicatorOffsetX.roundToPx() }, 0) }
                    .width(indicatorWidth)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = 0.18f))
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulsoTab.entries.forEach { tab ->
                    PulsoNavItem(
                        tab = tab,
                        selected = tab == selectedTab,
                        activeColor = activeColor,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulsoNavItem(
    tab: PulsoTab,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeColor else Color.White.copy(alpha = 0.62f),
        animationSpec = tween(durationMillis = 180),
        label = "navItemTint"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                this.contentDescription = tab.label
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
    }
}
