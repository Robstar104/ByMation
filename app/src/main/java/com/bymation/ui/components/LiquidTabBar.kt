package com.bymation.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bymation.ui.Tab
import com.bymation.ui.glass.liquidGlass
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Schwebende Tab-Leiste aus Liquid Glass. Die Auswahl gleitet federnd zum
 * nächsten Tab, dehnt sich dabei wie ein Tropfen und lässt sich mit dem Finger ziehen.
 */
@Composable
fun LiquidTabBar(
    tabs: List<Tab>,
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ByTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val position = remember { Animatable(selectedIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(
        if (dragging) 1f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "grow",
    )

    LaunchedEffect(selectedIndex) {
        if (!dragging) {
            position.animateTo(
                selectedIndex.toFloat(),
                spring(dampingRatio = 0.68f, stiffness = 420f),
            )
        }
    }

    BoxWithConstraints(
        modifier
            .height(66.dp)
            .liquidGlass(Capsule(), refractionHeight = 16.dp, refractionAmount = 30.dp),
    ) {
        val inset = 5.dp
        val itemWidth = (maxWidth - inset * 2) / tabs.size
        val itemWidthPx = with(density) { itemWidth.toPx() }

        // Auswahl-Tropfen
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = inset)
                .width(itemWidth)
                .offset { IntOffset((with(density) { inset.toPx() } + position.value * itemWidthPx).roundToInt(), 0) }
                .graphicsLayer {
                    val velocity = abs(position.velocity)
                    val stretch = (velocity * 0.06f).coerceAtMost(0.28f)
                    scaleX = 1f + stretch + grow * 0.08f
                    scaleY = 1f - stretch * 0.35f + grow * 0.08f
                }
                .background(colors.indicator, Capsule()),
        )

        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = inset)
                .pointerInput(tabs) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val target = position.value.roundToInt().coerceIn(0, tabs.lastIndex)
                            onSelect(tabs[target])
                            scope.launch { position.animateTo(target.toFloat(), spring(dampingRatio = 0.68f, stiffness = 420f)) }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { position.animateTo(selectedIndex.toFloat(), spring(dampingRatio = 0.7f)) }
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch {
                                position.snapTo((position.value + amount / itemWidthPx).coerceIn(-0.15f, tabs.lastIndex + 0.15f))
                            }
                        },
                    )
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEachIndexed { index, tab ->
                val active = index == selectedIndex
                val tint by animateColorAsState(if (active) colors.accent else colors.text.copy(alpha = 0.78f), label = "tabTint")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(tab.label, style = ByType.tab, color = tint, maxLines = 1)
                }
            }
        }
    }
}
