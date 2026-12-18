package com.purpleglass.music.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.R
import com.purpleglass.music.util.Haptics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.tanh

val SatoshiFontFamily = FontFamily(
    Font(R.font.satoshi_medium, FontWeight.Medium),
    Font(R.font.satoshi_bold, FontWeight.Bold),
    Font(R.font.satoshi_black, FontWeight.Black)
)

val SfProFontFamily = FontFamily(
    Font(R.font.sf_pro_regular, FontWeight.Normal),
    Font(R.font.sf_pro_medium, FontWeight.Medium),
    Font(R.font.sf_pro_semibold, FontWeight.SemiBold)
)

@Immutable
data class EvergreenPalette(
    val isDark: Boolean,
    val evergreenBrand: Color,
    val background: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val outline: Color,
    val frostedTint: Color,
    val danger: Color
)

val EvergreenHex = Color(0xFF132A13) // Lab 15,-15,12 | RGB 19,42,19 | #132A13

private val PixelDarkEvergreen = EvergreenPalette(
    isDark = true,
    evergreenBrand = EvergreenHex,
    background = Color(0xFF000000),
    surfaceLowest = Color(0xFF080B08),
    surfaceLow = Color(0xFF101410),
    surface = Color(0xFF151C15),
    surfaceHigh = Color(0xFF1C251C),
    surfaceHighest = Color(0xFF243024),
    primary = Color(0xFF96E39A),
    onPrimary = Color(0xFF072109),
    primaryContainer = EvergreenHex,
    onPrimaryContainer = Color(0xFFD6F5D7),
    secondaryContainer = Color(0xFF1E321E),
    onSecondaryContainer = Color(0xFFCDE8CE),
    textPrimary = Color(0xFFF3F7F3),
    textSecondary = Color(0xFFB5C4B5),
    textMuted = Color(0xFF7B8C7B),
    outline = Color(0xFF2A382A),
    frostedTint = Color(0xD9121812),
    danger = Color(0xFFFF6B6B)
)

private val PixelLightEvergreen = EvergreenPalette(
    isDark = false,
    evergreenBrand = EvergreenHex,
    background = Color(0xFFD6E4D6),
    surfaceLowest = Color(0xFFE2EDE2),
    surfaceLow = Color(0xFFCCE0CC),
    surface = Color(0xFFC3D9C3),
    surfaceHigh = Color(0xFFB7D0B7),
    surfaceHighest = Color(0xFFA8C5A8),
    primary = EvergreenHex,
    onPrimary = Color(0xFFE7F3E7),
    primaryContainer = Color(0xFF1E421E),
    onPrimaryContainer = Color(0xFFE6F4E6),
    secondaryContainer = Color(0xFFADC9AD),
    onSecondaryContainer = EvergreenHex,
    textPrimary = Color(0xFF0A1C0A),
    textSecondary = Color(0xFF234223),
    textMuted = Color(0xFF426342),
    outline = Color(0xFF93B293),
    frostedTint = Color(0xE8D6E4D6),
    danger = Color(0xFFBA1A1A)
)

val LocalEvergreenColors = staticCompositionLocalOf { PixelDarkEvergreen }
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun NextTrackTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) PixelDarkEvergreen else PixelLightEvergreen

    val bg by animateColorAsState(target.background, tween(360, easing = EaseOutCubic), label = "m3Bg")
    val surface by animateColorAsState(target.surface, tween(340, easing = EaseOutCubic), label = "m3Surf")
    val textPrimary by animateColorAsState(target.textPrimary, tween(300, easing = EaseOutCubic), label = "m3Txt")

    val palette = target.copy(
        background = bg,
        surface = surface,
        textPrimary = textPrimary
    )

    val m3Colors = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.primary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceHigh,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.outline,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.primary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceHigh,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.outline,
            error = palette.danger
        )
    }

    val typography = Typography(
        displayLarge = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Black, fontSize = 34.sp, letterSpacing = (-0.8).sp),
        headlineLarge = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 29.sp, letterSpacing = (-0.6).sp),
        headlineMedium = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp),
        headlineSmall = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.3).sp),
        titleLarge = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.2).sp),
        titleMedium = TextStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Medium, fontSize = 15.5.sp),
        titleSmall = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        bodyLarge = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp),
        bodyMedium = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp),
        bodySmall = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp),
        labelLarge = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
        labelMedium = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
        labelSmall = TextStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Medium, fontSize = 10.5.sp)
    )

    CompositionLocalProvider(LocalEvergreenColors provides palette) {
        MaterialTheme(
            colorScheme = m3Colors,
            typography = typography,
            content = content
        )
    }
}

/**
 * Clean Material 3 Pixel Surface with lightweight GPU spring touch feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = LocalEvergreenColors.current.surface,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && (onClick != null || onLongClick != null)) 0.972f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = 520f
        ),
        label = "expressiveScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = rememberRipple(color = palette.primary),
                        onClick = { onClick?.invoke() },
                        onLongClick = if (onLongClick != null) {
                            {
                                Haptics.tick(context, view, strong = true)
                                onLongClick()
                            }
                        } else null
                    )
                } else Modifier
            ),
        content = content
    )
}

/**
 * Interactive modifier for rows/chips: lightweight GPU spring press scale & long-press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.expressiveTouchReactive(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.976f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 540f),
        label = "rowSpringScale"
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = rememberRipple(color = palette.primary),
            onClick = onClick,
            onLongClick = if (onLongClick != null) {
                {
                    Haptics.tick(context, view, strong = true)
                    onLongClick()
                }
            } else null
        )
}

/**
 * Elastic Rubber-Band Overscroll Container (top & bottom).
 * Pulls smoothly with asymptotic resistance and snaps back with spring physics.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RubberBandContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val rawPull = remember { Animatable(0f) }
    val maxPullPx = 150f

    val dampedOffset = remember(rawPull.value) {
        val v = rawPull.value
        if (abs(v) < 0.5f) 0f else sign(v) * maxPullPx * tanh(abs(v) / 380f)
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && rawPull.value != 0f) {
                    val current = rawPull.value
                    if ((current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)) {
                        val next = current + available.y
                        val consumedY = if (sign(next) != sign(current)) -current else available.y
                        scope.launch {
                            rawPull.snapTo((current + consumedY).coerceIn(-900f, 900f))
                        }
                        return Offset(0f, consumedY)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.Drag && available.y != 0f) {
                    scope.launch {
                        rawPull.snapTo((rawPull.value + available.y * 0.72f).coerceIn(-900f, 900f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPull.value != 0f) {
                    rawPull.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (rawPull.value != 0f || abs(available.y) > 80f) {
                    val kick = (available.y * 0.03f).coerceIn(-120f, 120f)
                    if (rawPull.value == 0f && abs(kick) > 8f) {
                        rawPull.snapTo(kick)
                    }
                    rawPull.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }
        }
    }

    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.type == PointerEventType.Release && rawPull.value != 0f) {
                                scope.launch {
                                    rawPull.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                .graphicsLayer {
                    translationY = dampedOffset
                    val stretch = 1f + (abs(dampedOffset) / maxPullPx) * 0.025f
                    scaleY = stretch
                },
            content = content
        )
    }
}

/**
 * Smooth GPU-only scroll-triggered reveal animation (zero per-item RenderEffect blur churn).
 */
@Composable
fun ScrollRevealItem(
    itemKey: Any,
    staggerIndex: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember(itemKey) { mutableStateOf(false) }

    LaunchedEffect(itemKey) {
        if (!visible) {
            val delayMs = (staggerIndex.coerceIn(0, 5) * 18L)
            if (delayMs > 0L) delay(delayMs)
            visible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220, easing = EaseOutCubic),
        label = "revealAlpha"
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 460f
        ),
        label = "revealY"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.975f,
        animationSpec = tween(220, easing = EaseOutCubic),
        label = "revealScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                this.alpha = alpha
                this.translationY = offsetY.toPx()
                this.scaleX = scale
                this.scaleY = scale
            }
    ) {
        content()
    }
}

/**
 * Shared silky frosted Liquid Glass modifier using Haze backdrop blur and a seamless
 * rim highlight (no tiled noise bitmaps that could produce horizontal seams).
 */
@Composable
fun Modifier.frostedGlassSurface(
    shape: Shape,
    hazeState: HazeState?,
    blurRadius: Dp = 24.dp,
    darkAlpha: Float = 0.66f,
    lightAlpha: Float = 0.72f,
    fallbackColor: Color? = null
): Modifier {
    val palette = LocalEvergreenColors.current
    val frostedTint = if (palette.isDark) {
        Color(0xFF101710).copy(alpha = darkAlpha)
    } else {
        Color(0xFFE7F0E7).copy(alpha = lightAlpha)
    }
    val rimBrush = remember(palette.isDark, palette.outline) {
        Brush.verticalGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    palette.outline.copy(alpha = 0.24f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.62f),
                    palette.outline.copy(alpha = 0.30f)
                )
            }
        )
    }

    return this
        .clip(shape)
        .let { m ->
            if (hazeState != null) {
                m.hazeChild(
                    state = hazeState,
                    shape = shape,
                    style = HazeStyle(
                        tint = frostedTint,
                        blurRadius = blurRadius,
                        noiseFactor = if (palette.isDark) 0.08f else 0.04f
                    )
                )
            } else {
                m.background(fallbackColor ?: frostedTint)
            }
        }
        .border(width = 0.9.dp, brush = rimBrush, shape = shape)
}
