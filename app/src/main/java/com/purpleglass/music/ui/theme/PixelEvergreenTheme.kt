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
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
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

/**
 * Golden-ratio & 8dp grid spacing tokens for consistent, breathable UI rhythm.
 */
object NxtSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val screenMargin = 20.dp
    val xl = 24.dp
    val phiGap = 26.dp
    val xxl = 32.dp
    val sectionGap = 20.dp
}

val EvergreenHex = Color(0xFF1F1F1F) // Neutral monochrome graphite brand surface (zero green)

private val PixelDarkEvergreen = EvergreenPalette(
    isDark = true,
    evergreenBrand = EvergreenHex,
    background = Color(0xFF000000),
    surfaceLowest = Color(0xFF0A0A0A),
    surfaceLow = Color(0xFF111111),
    surface = Color(0xFF171717),
    surfaceHigh = Color(0xFF222222),
    surfaceHighest = Color(0xFF2F2F2F),
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2B2B2B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1F1F1F),
    onSecondaryContainer = Color(0xFFEBEBEB),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB3B3B3),
    textMuted = Color(0xFF7A7A7A),
    outline = Color(0xFF333333),
    frostedTint = Color(0xD9121212),
    danger = Color(0xFFD9D9D9)
)

private val PixelLightEvergreen = EvergreenPalette(
    isDark = false,
    evergreenBrand = Color(0xFF121212),
    background = Color(0xFFF3F3F3),
    surfaceLowest = Color(0xFFFFFFFF),
    surfaceLow = Color(0xFFEBEBEB),
    surface = Color(0xFFE5E5E5),
    surfaceHigh = Color(0xFFDCDCDC),
    surfaceHighest = Color(0xFFD0D0D0),
    primary = Color(0xFF0B0B0B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1A1A1A),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCDCDC),
    onSecondaryContainer = Color(0xFF111111),
    textPrimary = Color(0xFF0A0A0A),
    textSecondary = Color(0xFF4A4A4A),
    textMuted = Color(0xFF757575),
    outline = Color(0xFFC5C5C5),
    frostedTint = Color(0xE8F3F3F3),
    danger = Color(0xFF242424)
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

data class GlassStyleSettings(
    val blurDp: Float = 15f,
    val tintAlpha: Float = 0.60f,
    val noiseFactor: Float = 0.066f,
    val refraction: Float = 0.40f
)

val LocalGlassSettings = compositionLocalOf { GlassStyleSettings() }

/**
 * Elastic Rubber-Band Overscroll Container (top & bottom).
 * Single critically-damped return spring — zero double-bounce or overshoot oscillation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RubberBandContainer(
    modifier: Modifier = Modifier,
    pullOffsetState: MutableFloatState? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val rawPull = remember { Animatable(0f) }
    val settleJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val maxPullPx = 120f

    val dampedOffset = remember(rawPull.value) {
        val v = rawPull.value
        if (abs(v) < 0.5f) 0f else sign(v) * maxPullPx * tanh(abs(v) / 360f)
    }
    if (pullOffsetState != null) {
        pullOffsetState.floatValue = dampedOffset
    }

    fun settleToRest() {
        if (abs(rawPull.value) < 0.5f) return
        settleJob.value?.cancel()
        settleJob.value = scope.launch {
            rawPull.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.96f,
                    stiffness = 380f
                )
            )
            rawPull.snapTo(0f)
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && rawPull.value != 0f) {
                    settleJob.value?.cancel()
                    val current = rawPull.value
                    if ((current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)) {
                        val next = current + available.y
                        val consumedY = if (sign(next) != sign(current)) -current else available.y
                        scope.launch {
                            rawPull.snapTo((current + consumedY).coerceIn(-700f, 700f))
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
                    settleJob.value?.cancel()
                    scope.launch {
                        rawPull.snapTo((rawPull.value + available.y * 0.62f).coerceIn(-700f, 700f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPull.value != 0f) {
                    settleJob.value?.cancel()
                    rawPull.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.96f,
                            stiffness = 380f
                        )
                    )
                    rawPull.snapTo(0f)
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (abs(rawPull.value) >= 0.5f) {
                    settleJob.value?.cancel()
                    rawPull.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.96f,
                            stiffness = 380f
                        )
                    )
                    rawPull.snapTo(0f)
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
                            if (ev.type == PointerEventType.Release) {
                                settleToRest()
                            }
                        }
                    }
                }
                .graphicsLayer {
                    translationY = dampedOffset
                    val stretch = 1f + (abs(dampedOffset) / maxPullPx) * 0.018f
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
    blurRadius: Dp? = null,
    darkAlpha: Float? = null,
    lightAlpha: Float? = null,
    fallbackColor: Color? = null,
    refractionOverride: Float? = null,
    drawBorder: Boolean = true
): Modifier {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val liquidBackdrop = LocalLiquidBackdrop.current
    val effectiveBlur = blurRadius ?: glass.blurDp.dp
    val effectiveDarkAlpha = (darkAlpha ?: glass.tintAlpha).coerceIn(0.08f, 0.94f)
    val effectiveLightAlpha = (lightAlpha ?: (glass.tintAlpha * 0.92f)).coerceIn(0.08f, 0.94f)
    val effectiveNoise = glass.noiseFactor.coerceIn(0f, 0.22f)
    val refStrength = (refractionOverride ?: glass.refraction).coerceIn(0f, 1f)
    val effectiveTintAlpha = if (palette.isDark) effectiveDarkAlpha else effectiveLightAlpha

    val frostedBaseColor = if (palette.isDark) {
        Color(0xFF141414)
    } else {
        Color(0xFFEBEBEB)
    }
    val frostedTint = frostedBaseColor.copy(alpha = effectiveTintAlpha)

    val edgeColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.12f + refStrength * 0.12f)
    } else {
        Color(0xFF141414).copy(alpha = 0.08f + refStrength * 0.10f)
    }

    val useAgsl = hazeState != null &&
        liquidBackdrop != null &&
        liquidBackdrop.isSupported &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val cornerCapDp = when (shape) {
        androidx.compose.ui.graphics.RectangleShape -> 0.dp
        RoundedCornerShape(24.dp) -> 24.dp
        else -> 32.dp
    }

    return this
        .clip(shape)
        .let { m ->
            when {
                useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    m.liquidGlassAgslBackdrop(
                        backdropState = liquidBackdrop!!,
                        blurDp = effectiveBlur,
                        tintColor = frostedBaseColor,
                        tintAlpha = effectiveTintAlpha,
                        noiseFactor = effectiveNoise,
                        refraction = refStrength,
                        isDark = palette.isDark,
                        cornerRadiusCapDp = cornerCapDp
                    )
                }
                hazeState != null -> {
                    m.hazeChild(
                        state = hazeState,
                        shape = shape,
                        style = HazeStyle(
                            tint = frostedTint,
                            blurRadius = effectiveBlur,
                            noiseFactor = effectiveNoise
                        )
                    )
                }
                else -> m.background(fallbackColor ?: frostedTint)
            }
        }
        .drawWithCache {
            val h = size.height.coerceAtLeast(1f)
            val w = size.width.coerceAtLeast(1f)
            // Compute the EXACT corner radius from the caller's Shape so rounded squares & circles
            // NEVER get a mismatched circular border drawn on top of them!
            val outline = shape.createOutline(size, layoutDirection, this)
            val maxCr = minOf(w, h) * 0.5f
            val cr = when (outline) {
                is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x.coerceIn(0f, maxCr)
                is Outline.Rectangle -> 0f
                is Outline.Generic -> maxCr
            }
            val inset = 1.2.dp.toPx()

            val n2 = 1.0f + 0.52f * refStrength
            val fresnelR0 = (((1f - n2) / (1f + n2)) * ((1f - n2) / (1f + n2))).coerceIn(0f, 0.12f)
            val meniscusBrush = Brush.verticalGradient(
                0.0f to (if (palette.isDark) Color.White else Color(0xFFFFFFFF))
                    .copy(alpha = (0.06f + fresnelR0 * 2.2f) * refStrength),
                0.18f to Color.Transparent,
                0.82f to Color.Transparent,
                1.0f to (if (palette.isDark) Color(0xFFD0D0D0) else Color(0xFF202020))
                    .copy(alpha = (0.04f + fresnelR0 * 1.4f) * refStrength)
            )
            val dispersionBrush = Brush.horizontalGradient(
                0.0f to Color.White.copy(alpha = 0.14f * refStrength),
                0.14f to Color.Transparent,
                0.86f to Color.Transparent,
                1.0f to Color(0xFFCCCCCC).copy(alpha = (if (palette.isDark) 0.12f else 0.09f) * refStrength)
            )
            val bevelStroke = Stroke(width = (1.0f + refStrength * 2.0f).dp.toPx())
            val outerEdgeStroke = Stroke(width = 0.85.dp.toPx())

            onDrawWithContent {
                drawContent()
                if (!useAgsl && refStrength > 0.02f && cr > 0.5f) {
                    drawRoundRect(
                        brush = meniscusBrush,
                        topLeft = Offset(0f, 0f),
                        size = size,
                        cornerRadius = CornerRadius(cr, cr)
                    )
                    drawRoundRect(
                        brush = dispersionBrush,
                        topLeft = Offset(inset, inset),
                        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius((cr - inset).coerceAtLeast(0f), (cr - inset).coerceAtLeast(0f)),
                        style = bevelStroke
                    )
                }
                if (drawBorder) {
                    val strokeHalf = outerEdgeStroke.width * 0.5f
                    drawRoundRect(
                        color = edgeColor,
                        topLeft = Offset(strokeHalf, strokeHalf),
                        size = Size(
                            (w - outerEdgeStroke.width).coerceAtLeast(1f),
                            (h - outerEdgeStroke.width).coerceAtLeast(1f)
                        ),
                        cornerRadius = CornerRadius(
                            (cr - strokeHalf).coerceAtLeast(0f),
                            (cr - strokeHalf).coerceAtLeast(0f)
                        ),
                        style = outerEdgeStroke
                    )
                }
            }
        }
}
