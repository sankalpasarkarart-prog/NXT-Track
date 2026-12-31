package com.purpleglass.music.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.LocalGlassSettings
import com.purpleglass.music.ui.theme.LocalLiquidBackdrop
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.frostedGlassSurface
import com.purpleglass.music.ui.theme.liquidGlassAgslBackdrop
import com.purpleglass.music.ui.theme.liquidGlassBackdropSource
import com.purpleglass.music.util.Haptics
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt

enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    CHARTS("Charts", Icons.AutoMirrored.Rounded.ShowChart),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

/**
 * Interactive Apple-style Liquid Glass Floating Navigation Bar.
 * Features real AGSL refraction on BOTH the dock capsule AND the hovering active tab droplet.
 * Dragging the droplet across tabs stretches it elastically (volume-preserving jelly physics),
 * morphs its capsule curvature, refracts live backdrop pixels, and radiates a finger-tracked glow.
 */
@Composable
fun PixelExpressiveNavBar(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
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
    var fingerLocalInBar by remember { mutableStateOf(Offset.Unspecified) }

    val targetFraction = if (isInteracting) activeFraction else selectedIdx.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isInteracting) {
            spring(dampingRatio = 0.88f, stiffness = 500f)
        } else {
            tween(
                durationMillis = 580,
                easing = CubicBezierEasing(0.18f, 1.0f, 0.30f, 1.0f)
            )
        },
        label = "m3NavIndicator"
    )

    // Elastic jelly lag between target finger position and gliding glass droplet (NO tilting!)
    val dragLag = (targetFraction - animatedFraction)
    val isMoving = isInteracting || abs(dragLag) > 0.025f
    val stretchAmount = (abs(dragLag) * 0.40f).coerceIn(0f, 0.32f)
    val motionBlurRaw = if (!isInteracting) (abs(dragLag) * 6.5f).coerceIn(0f, 8.5f) else (abs(dragLag) * 3.0f).coerceIn(0f, 4f)
    val motionBlurPx = if (motionBlurRaw >= 1.2f) (motionBlurRaw * 2f).roundToInt() / 2f else 0f

    // Smoothly activates rich Liquid Glass ONLY while hovering/dragging/transitioning;
    // settles calmly back to sleek minimal monochrome glass while resting on a tab.
    val activeGlassStrength by animateFloatAsState(
        targetValue = if (isMoving) 1f else 0f,
        animationSpec = tween(durationMillis = if (isMoving) 150 else 380),
        label = "activeDropletGlass"
    )

    val dropletLift by animateDpAsState(
        targetValue = if (isInteracting) (-2).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "dropletLift"
    )
    val dropletCorner by animateDpAsState(
        targetValue = if (isMoving) 34.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 240f),
        label = "dropletCornerMorph"
    )
    val dropletGlowAlpha by animateFloatAsState(
        targetValue = if (isInteracting) 0.86f else if (abs(dragLag) > 0.04f) 0.42f else 0f,
        animationSpec = tween(durationMillis = if (isInteracting) 120 else 300),
        label = "dropletGlow"
    )
    val dropletBaseScaleX by animateFloatAsState(
        targetValue = if (isInteracting) 1.09f else if (isMoving) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "dropletScaleX"
    )
    val dropletBaseScaleY by animateFloatAsState(
        targetValue = if (isInteracting) 1.14f else if (isMoving) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "dropletScaleY"
    )

    val barShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(dropletCorner)
    val navCompositeBackdrop = remember { LiquidGlassBackdropState() }
    val useDropletAgsl = navCompositeBackdrop.isSupported &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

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
                    elevation = if (palette.isDark) 12.dp else 3.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.34f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.34f else 0.10f)
                )
                .clip(barShape)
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
                                    fingerLocalInBar = pos
                                    activeFraction = continuousIdx
                                    lastHapticSlot = snappedIdx
                                    Haptics.tick(context, view, strong = false)
                                    change.consume()
                                }
                                PointerEventType.Move -> {
                                    isInteracting = true
                                    fingerLocalInBar = pos
                                    activeFraction = continuousIdx
                                    if (snappedIdx != lastHapticSlot) {
                                        lastHapticSlot = snappedIdx
                                        Haptics.tick(context, view, strong = false)
                                    }
                                    change.consume()
                                }
                                PointerEventType.Enter -> {
                                    isInteracting = true
                                    fingerLocalInBar = pos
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
            // Layer 1: Live page backdrop refraction + ALL tab icons & labels captured into navCompositeBackdrop
            // so the hovering Liquid Glass droplet bends the ACTUAL icons & text right under its meniscus dome!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .let { m ->
                        if (useDropletAgsl) {
                            m.liquidGlassBackdropSource(navCompositeBackdrop, palette.background)
                        } else m
                    }
                    .frostedGlassSurface(
                        shape = barShape,
                        hazeState = hazeState
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val closestIdx = animatedFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                    tabs.forEachIndexed { idx, tab ->
                        val isActive = idx == closestIdx
                        val itemColor by animateColorAsState(
                            targetValue = if (isActive) {
                                palette.textPrimary
                            } else palette.textMuted,
                            animationSpec = tween(200),
                            label = "navItemColor_$idx"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isActive) (if (isInteracting) 1.12f else 1.06f) else 0.96f,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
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

            // Layer 2: Moving Liquid Glass droplet lens (STRICTLY outside navCompositeBackdrop -> zero cycle!)
            // Refracts live background + underlying icons & text, stretches without tilting, adds horizontal motion blur!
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
                val liftPx = with(density) { dropletLift.toPx() }
                val padPx = with(density) { 6.dp.toPx() }

                val dropletTintBase = if (palette.isDark) Color(0xFF262626) else Color(0xFFDCDCDC)
                val dropletGlowColor = if (palette.isDark) Color.White else Color(0xFFCFCFCF)
                val dropletRimColor = if (palette.isDark) {
                    Color.White.copy(alpha = 0.16f + activeGlassStrength * 0.24f + dropletGlowAlpha * 0.22f)
                } else {
                    Color(0xFF141414).copy(alpha = 0.12f + activeGlassStrength * 0.12f + dropletGlowAlpha * 0.14f)
                }

                // Translucent while moving so underlying icons & text visibly refract through the dome;
                // softly tinted & crystal crisp once settled on the destination tab.
                val idleTint = if (palette.isDark) 0.26f else 0.30f
                val activeTint = if (palette.isDark) 0.14f else 0.18f
                val liveTintAlpha = idleTint + (activeTint - idleTint) * activeGlassStrength
                val liveRefraction = 0.14f + (0.98f - 0.14f) * activeGlassStrength

                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX, liftPx.roundToInt()) }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            // Pure volume-preserving horizontal stretch — ZERO tilting!
                            scaleX = dropletBaseScaleX + stretchAmount
                            scaleY = (dropletBaseScaleY - stretchAmount * 0.16f).coerceAtLeast(0.95f)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && motionBlurPx >= 1.2f) {
                                renderEffect = RenderEffect.createBlurEffect(
                                    motionBlurPx,
                                    0.4f,
                                    Shader.TileMode.CLAMP
                                ).asComposeRenderEffect()
                            } else {
                                renderEffect = null
                            }
                        }
                        .clip(pillShape)
                        .let { m ->
                            if (useDropletAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                m.liquidGlassAgslBackdrop(
                                    backdropState = navCompositeBackdrop,
                                    blurDp = (glass.blurDp * (0.14f + 0.08f * (1f - activeGlassStrength))).coerceIn(0f, 6f).dp,
                                    tintColor = dropletTintBase,
                                    tintAlpha = liveTintAlpha,
                                    noiseFactor = glass.noiseFactor * (0.30f + 0.35f * activeGlassStrength),
                                    refraction = liveRefraction,
                                    isDark = palette.isDark,
                                    cornerRadiusCapDp = dropletCorner,
                                    glowPosProvider = {
                                        if (fingerLocalInBar == Offset.Unspecified) Offset.Unspecified
                                        else Offset(
                                            x = fingerLocalInBar.x - padPx - offsetX,
                                            y = fingerLocalInBar.y - padPx
                                        )
                                    },
                                    glowAlphaProvider = { dropletGlowAlpha },
                                    glowColor = dropletGlowColor,
                                    blurMultiplier = 0.08f
                                )
                            } else {
                                m.background(
                                    palette.primaryContainer.copy(alpha = if (palette.isDark) 0.46f else 0.42f)
                                )
                            }
                        }
                        .drawBehind {
                            if (activeGlassStrength > 0.02f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.White.copy(alpha = (if (palette.isDark) 0.16f else 0.24f) * activeGlassStrength),
                                        0.42f to Color.Transparent,
                                        1.0f to dropletGlowColor.copy(alpha = 0.10f * activeGlassStrength)
                                    )
                                )
                            }
                            if (dropletGlowAlpha > 0.01f) {
                                val gCenter = if (fingerLocalInBar == Offset.Unspecified) {
                                    Offset(size.width * 0.5f, size.height * 0.5f)
                                } else {
                                    Offset(
                                        x = (fingerLocalInBar.x - padPx - offsetX).coerceIn(0f, size.width),
                                        y = (fingerLocalInBar.y - padPx).coerceIn(0f, size.height)
                                    )
                                }
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            dropletGlowColor.copy(alpha = 0.34f * dropletGlowAlpha),
                                            Color.Transparent
                                        ),
                                        center = gCenter,
                                        radius = size.width * 0.95f
                                    ),
                                    center = gCenter,
                                    radius = size.width * 0.95f
                                )
                            }
                        }
                        .border(
                            width = (0.9f + dropletGlowAlpha * 0.5f).dp,
                            color = dropletRimColor,
                            shape = pillShape
                        )
                )

                // Ultra-crisp settled active label/icon layer fading smoothly back once the lens stops moving
                val settledAlpha = (1f - activeGlassStrength * 0.85f).coerceIn(0f, 1f)
                if (settledAlpha > 0.05f) {
                    val settledIdx = animatedFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                    val activeTab = tabs[settledIdx]
                    Column(
                        modifier = Modifier
                            .offset { IntOffset((settledIdx * slotWidthPx).roundToInt().coerceIn(0, maxOffsetPx), 0) }
                            .width(slotWidth)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = settledAlpha },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = activeTab.icon,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = activeTab.label,
                            color = palette.textPrimary,
                            fontFamily = SfProFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
