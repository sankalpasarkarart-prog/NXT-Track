package com.purpleglass.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.frostedGlassSurface
import com.purpleglass.music.util.Haptics
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    CHARTS("Charts", Icons.AutoMirrored.Rounded.ShowChart),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

/**
 * Frosted-glass Google Pixel Material 3 Expressive Floating Navigation Bar.
 * Uses GPU-accelerated Haze backdrop blur + subtle micro-grain + glass rim highlight.
 */
@Composable
fun PixelExpressiveNavBar(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val tabs = NavTab.entries
    val selectedIdx = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)

    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var isInteracting by remember { mutableStateOf(false) }
    var activeFraction by remember { mutableFloatStateOf(selectedIdx.toFloat()) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedIdx) }

    val targetFraction = if (isInteracting) activeFraction else selectedIdx.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = if (isInteracting) 0.9f else 0.62f,
            stiffness = if (isInteracting) 900f else 420f
        ),
        label = "m3NavIndicator"
    )

    val indicatorScale by animateFloatAsState(
        targetValue = if (isInteracting) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 450f),
        label = "indicatorBounce"
    )

    val barShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .height(66.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .shadow(
                    elevation = if (palette.isDark) 10.dp else 2.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.08f)
                )
                .frostedGlassSurface(
                    shape = barShape,
                    hazeState = hazeState
                )
                .pointerInput(tabs.size) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val pos = change.position
                            val tabCount = tabs.size
                            val innerPad = 12f
                            val usable = (barWidthPx - innerPad * 2).coerceAtLeast(1f)
                            val relX = ((pos.x - innerPad) / usable).coerceIn(0f, 1f)
                            val continuousIdx = (relX * tabCount - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
                            val snappedIdx = (relX * tabCount).toInt().coerceIn(0, tabCount - 1)

                            when (event.type) {
                                PointerEventType.Press -> {
                                    isInteracting = true
                                    activeFraction = continuousIdx
                                    lastHapticSlot = snappedIdx
                                    Haptics.tick(context, view, strong = false)
                                    change.consume()
                                }
                                PointerEventType.Move -> {
                                    isInteracting = true
                                    activeFraction = continuousIdx
                                    if (snappedIdx != lastHapticSlot) {
                                        lastHapticSlot = snappedIdx
                                        Haptics.tick(context, view, strong = false)
                                    }
                                    change.consume()
                                }
                                PointerEventType.Enter -> {
                                    isInteracting = true
                                    activeFraction = continuousIdx
                                }
                                PointerEventType.Release -> {
                                    isInteracting = false
                                    if (tabs[snappedIdx] != currentSelectedTab) {
                                        Haptics.tick(context, view, strong = true)
                                    }
                                    currentOnSelectTab(tabs[snappedIdx])
                                    change.consume()
                                }
                                PointerEventType.Exit -> {
                                    isInteracting = false
                                }
                            }
                        }
                    }
                }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val density = LocalDensity.current
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val slotWidth = maxWidth / tabs.size
                val slotWidthPx = totalWidthPx / tabs.size
                val maxOffsetPx = (totalWidthPx - slotWidthPx).roundToInt().coerceAtLeast(0)
                val offsetX = (animatedFraction * slotWidthPx).roundToInt().coerceIn(0, maxOffsetPx)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX, 0) }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = indicatorScale
                            scaleY = indicatorScale
                        }
                        .clip(pillShape)
                        .background(palette.primaryContainer.copy(alpha = if (palette.isDark) 0.68f else 0.72f))
                        .border(
                            width = 0.8.dp,
                            color = palette.primary.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                            shape = pillShape
                        )
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val closestIdx = animatedFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                    tabs.forEachIndexed { idx, tab ->
                        val isActive = idx == closestIdx
                        val itemColor by animateColorAsState(
                            targetValue = if (isActive) palette.onPrimaryContainer else palette.textMuted,
                            animationSpec = tween(180),
                            label = "navItemColor_$idx"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isActive) 1.08f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.58f, stiffness = 450f),
                            label = "navIconScale_$idx"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = itemColor,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                color = itemColor,
                                fontFamily = SfProFontFamily,
                                fontSize = 11.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
