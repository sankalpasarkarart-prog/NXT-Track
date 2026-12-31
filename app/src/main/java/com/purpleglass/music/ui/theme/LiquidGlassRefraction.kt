package com.purpleglass.music.ui.theme

import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purpleglass.music.util.Haptics
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.tanh

/**
 * Shared backdrop capture handle for real-time AGSL Liquid Glass refraction (Android 13+ / API 33+).
 * Records the sibling content hierarchy once into a hardware RenderNode so floating capsules,
 * nav droplets, buttons, and glass sheets optically bend, disperse, and blur the exact pixels behind them.
 */
class LiquidGlassBackdropState {
    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val sourceNode: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        RenderNode("nxt_liquid_glass_source").apply { setClipToBounds(true) }
    } else null

    var sourceOriginInRoot by mutableStateOf(Offset.Zero)
    var sourceBackgroundColor: Int = android.graphics.Color.BLACK

    // Read only inside floating-glass onDrawWithContent so scrolling never triggers recomposition
    val frameVersion = mutableIntStateOf(0)
    private val pendingInvalidate = AtomicBoolean(false)
    private var attachedView: View? = null

    fun attachHostView(view: View) {
        attachedView = view
    }

    fun scheduleChildRefresh() {
        val v = attachedView ?: return
        if (pendingInvalidate.compareAndSet(false, true)) {
            v.postOnAnimation {
                pendingInvalidate.set(false)
                frameVersion.intValue = frameVersion.intValue + 1
            }
        }
    }
}

val LocalLiquidBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Captures the live content tree into [state]'s hardware RenderNode (zero extra passes on API < 33).
 * Must wrap ONLY content drawn behind the floating dock / buttons / sheets to keep a strict DAG.
 */
@Composable
fun Modifier.liquidGlassBackdropSource(
    state: LiquidGlassBackdropState,
    backgroundColor: Color
): Modifier {
    if (!state.isSupported) return this
    val hostView = LocalView.current
    DisposableEffect(state, hostView) {
        state.attachHostView(hostView)
        onDispose {}
    }
    state.sourceBackgroundColor = backgroundColor.toArgb()

    return this
        .onGloballyPositioned { coords ->
            state.sourceOriginInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val rn = state.sourceNode as? RenderNode
                val nc = drawContext.canvas.nativeCanvas
                if (rn != null && nc.isHardwareAccelerated) {
                    val w = size.width.toInt().coerceAtLeast(1)
                    val h = size.height.toInt().coerceAtLeast(1)
                    rn.setPosition(0, 0, w, h)
                    val recCanvas = rn.beginRecording(w, h)
                    val prevCanvas = drawContext.canvas
                    drawContext.canvas = Canvas(recCanvas)
                    try {
                        drawContent()
                    } finally {
                        drawContext.canvas = prevCanvas
                        rn.endRecording()
                    }
                    nc.drawRenderNode(rn)
                    state.scheduleChildRefresh()
                    return@drawWithContent
                }
            }
            drawContent()
        }
}

private data class RefractEffectParams(
    val width: Int,
    val height: Int,
    val cornerRadiusPx: Float,
    val blurPx: Float,
    val refraction: Float,
    val noiseFactor: Float,
    val tintAlpha: Float,
    val tintArgb: Int,
    val isDark: Boolean,
    val glowX: Float,
    val glowY: Float,
    val glowAlpha: Float,
    val glowArgb: Int
)

/**
 * Renders true Snell's Law optical refraction + Cauchy RGB chromatic dispersion + Gaussian blur +
 * Fresnel meniscus sheen + blue-noise frosted grain + interactive touch glow directly on live pixels.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Modifier.liquidGlassAgslBackdrop(
    backdropState: LiquidGlassBackdropState,
    blurDp: Dp,
    tintColor: Color,
    tintAlpha: Float,
    noiseFactor: Float,
    refraction: Float,
    isDark: Boolean,
    cornerRadiusCapDp: Dp = 32.dp,
    glowPosProvider: () -> Offset = { Offset.Unspecified },
    glowAlphaProvider: () -> Float = { 0f },
    glowColor: Color = Color(0xFFFFFFFF),
    blurMultiplier: Float = 0.16f
): Modifier {
    val density = LocalDensity.current
    val childNode = remember { RenderNode("nxt_liquid_glass_lens").apply { setClipToBounds(true) } }
    val shader = remember {
        runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }
            .onFailure { android.util.Log.e("LiquidGlass", "AGSL shader compile failed", it) }
            .getOrNull()
    }
    var childOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val cachedParams = remember { arrayOfNulls<RefractEffectParams>(1) }

    val blurPx = (blurDp.value * density.density * blurMultiplier).coerceIn(0f, 20f)
    val cornerCapPx = with(density) { cornerRadiusCapDp.toPx() }
    val safeTintArgb = tintColor.toArgb()
    val safeGlowArgb = glowColor.toArgb()

    return this
        .onGloballyPositioned { coords ->
            childOriginInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            val activeShader = shader
            val sourceRn = backdropState.sourceNode as? RenderNode
            val nativeCanvas = drawContext.canvas.nativeCanvas

            if (activeShader != null && sourceRn != null && nativeCanvas.isHardwareAccelerated) {
                @Suppress("UNUSED_VARIABLE")
                val v = backdropState.frameVersion.intValue

                val w = size.width.toInt().coerceAtLeast(1)
                val h = size.height.toInt().coerceAtLeast(1)
                val crPx = (minOf(w, h) * 0.48f).coerceAtMost(cornerCapPx)
                val bezelPx = (minOf(w, h) * 0.44f).coerceIn(18f, 88f)

                val dx = backdropState.sourceOriginInRoot.x - childOriginInRoot.x
                val dy = backdropState.sourceOriginInRoot.y - childOriginInRoot.y

                val rawGlow = glowPosProvider()
                val gX = if (rawGlow == Offset.Unspecified) w * 0.5f else rawGlow.x.coerceIn(0f, w.toFloat())
                val gY = if (rawGlow == Offset.Unspecified) h * 0.5f else rawGlow.y.coerceIn(0f, h.toFloat())
                val gA = glowAlphaProvider().coerceIn(0f, 1f)

                val drewLens = runCatching {
                    childNode.setPosition(0, 0, w, h)
                    val rec = childNode.beginRecording(w, h)
                    try {
                        rec.drawColor(backdropState.sourceBackgroundColor)
                        rec.save()
                        rec.translate(dx, dy)
                        rec.drawRenderNode(sourceRn)
                        rec.restore()
                    } finally {
                        childNode.endRecording()
                    }

                    val nextParams = RefractEffectParams(
                        width = w,
                        height = h,
                        cornerRadiusPx = crPx,
                        blurPx = blurPx,
                        refraction = refraction,
                        noiseFactor = noiseFactor,
                        tintAlpha = tintAlpha,
                        tintArgb = safeTintArgb,
                        isDark = isDark,
                        glowX = (gX / 3f).toInt() * 3f,
                        glowY = (gY / 3f).toInt() * 3f,
                        glowAlpha = (gA * 40f).toInt() / 40f,
                        glowArgb = safeGlowArgb
                    )
                    if (cachedParams[0] != nextParams) {
                        cachedParams[0] = nextParams
                        val ior = 1.0f + 0.68f * refraction
                        val disp = 0.14f
                        val rF = android.graphics.Color.red(safeTintArgb) / 255f
                        val gF = android.graphics.Color.green(safeTintArgb) / 255f
                        val bF = android.graphics.Color.blue(safeTintArgb) / 255f
                        val grF = android.graphics.Color.red(safeGlowArgb) / 255f
                        val ggF = android.graphics.Color.green(safeGlowArgb) / 255f
                        val gbF = android.graphics.Color.blue(safeGlowArgb) / 255f

                        activeShader.setFloatUniform("uSize", w.toFloat(), h.toFloat())
                        activeShader.setFloatUniform("uCornerRadius", crPx)
                        activeShader.setFloatUniform("uBezelWidth", bezelPx)
                        activeShader.setFloatUniform("uIor", ior)
                        activeShader.setFloatUniform("uRefractionStrength", refraction)
                        activeShader.setFloatUniform("uDispersion", disp)
                        activeShader.setFloatUniform("uNoiseFactor", noiseFactor)
                        activeShader.setFloatUniform("uTintAlpha", tintAlpha)
                        activeShader.setFloatUniform("uTintColor", rF, gF, bF, 1.0f)
                        activeShader.setFloatUniform("uIsDark", if (isDark) 1.0f else 0.0f)
                        activeShader.setFloatUniform("uGlowPos", gX, gY)
                        activeShader.setFloatUniform("uGlowAlpha", gA)
                        activeShader.setFloatUniform("uGlowColor", grF, ggF, gbF)

                        val refractEffect = RenderEffect.createRuntimeShaderEffect(activeShader, "content")
                        val finalEffect = if (blurPx >= 0.5f) {
                            val blurEffect = RenderEffect.createBlurEffect(
                                blurPx,
                                blurPx,
                                Shader.TileMode.CLAMP
                            )
                            RenderEffect.createChainEffect(refractEffect, blurEffect)
                        } else {
                            refractEffect
                        }
                        childNode.setRenderEffect(finalEffect)
                    }

                    nativeCanvas.drawRenderNode(childNode)
                }.isSuccess

                if (!drewLens) {
                    drawRect(tintColor.copy(alpha = tintAlpha))
                }
            } else {
                drawRect(tintColor.copy(alpha = tintAlpha))
            }

            drawContent()
        }
}

/**
 * Seamless dissolving status bar overlay — eliminates any hard horizontal cutoff line between
 * Android's system status bar (clock/Wi-Fi/battery) and the scrolling app interface.
 * Uses a smoothstep vertical feather AGSL blur/fade on API 33+, gradient scrim fallback on API < 33.
 */
@Composable
fun Modifier.dissolvingStatusBarBlur(
    backdropState: LiquidGlassBackdropState?,
    tintColor: Color,
    blurDp: Dp,
    isDark: Boolean
): Modifier = dissolvingTopEdgeBlur(
    backdropState = backdropState,
    tintColor = tintColor,
    blurDp = blurDp,
    isDark = isDark,
    fadeStartFrac = 0.18f,
    tintMaxAlpha = if (isDark) 0.72f else 0.68f
)

/**
 * Reusable silky vertical smoothstep-feathered blur overlay (used for status bar AND Charts pinned header).
 * Holds a soft frosted blur across the top text/controls and melts cleanly into transparent zero with NO hard edge.
 */
@Composable
fun Modifier.dissolvingTopEdgeBlur(
    backdropState: LiquidGlassBackdropState?,
    tintColor: Color,
    blurDp: Dp,
    isDark: Boolean,
    fadeStartFrac: Float = 0.42f,
    tintMaxAlpha: Float = if (isDark) 0.76f else 0.74f,
    scrollRevealAlpha: Float = 1f
): Modifier {
    if (scrollRevealAlpha <= 0.005f) return this
    val density = LocalDensity.current
    val supportsAgsl = backdropState != null &&
        backdropState.isSupported &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    if (!supportsAgsl || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this.drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to tintColor.copy(alpha = (tintMaxAlpha * 1.08f).coerceAtMost(0.92f) * scrollRevealAlpha),
                    fadeStartFrac.coerceIn(0.1f, 0.85f) to tintColor.copy(alpha = tintMaxAlpha * 0.82f * scrollRevealAlpha),
                    0.84f to tintColor.copy(alpha = tintMaxAlpha * 0.25f * scrollRevealAlpha),
                    1.0f to Color.Transparent
                )
            )
        }
    }

    val blurNode = remember { RenderNode("nxt_top_dissolve").apply { setClipToBounds(true) } }
    val dissolveShader = remember {
        runCatching { RuntimeShader(TOP_DISSOLVE_AGSL) }
            .onFailure { android.util.Log.e("LiquidGlass", "Top dissolve shader failed", it) }
            .getOrNull()
    }
    var myOrigin by remember { mutableStateOf(Offset.Zero) }
    val lastKey = remember { arrayOfNulls<List<Any>>(1) }
    val blurPx = (blurDp.value * density.density * 0.24f).coerceIn(5f, 14f)
    val tintArgb = tintColor.toArgb()

    return this
        .onGloballyPositioned { coords ->
            myOrigin = coords.positionInRoot()
        }
        .graphicsLayer {
            alpha = scrollRevealAlpha.coerceIn(0f, 1f)
        }
        .drawBehind {
            if (scrollRevealAlpha <= 0.008f) return@drawBehind
            val activeShader = dissolveShader
            val sourceRn = backdropState?.sourceNode as? RenderNode
            val nc = drawContext.canvas.nativeCanvas
            if (activeShader != null && sourceRn != null && nc.isHardwareAccelerated) {
                @Suppress("UNUSED_VARIABLE")
                val v = backdropState.frameVersion.intValue
                val w = size.width.toInt().coerceAtLeast(1)
                val h = size.height.toInt().coerceAtLeast(1)
                val dx = backdropState.sourceOriginInRoot.x - myOrigin.x
                val dy = backdropState.sourceOriginInRoot.y - myOrigin.y

                val drew = runCatching {
                    blurNode.setPosition(0, 0, w, h)
                    val rec = blurNode.beginRecording(w, h)
                    try {
                        rec.drawColor(backdropState.sourceBackgroundColor)
                        rec.save()
                        rec.translate(dx, dy)
                        rec.drawRenderNode(sourceRn)
                        rec.restore()
                    } finally {
                        blurNode.endRecording()
                    }
                    // RenderEffect is built ONCE per geometry/blur change — zero per-frame shader rebuild during scroll!
                    val key = listOf(w, h, blurPx, tintArgb, isDark, fadeStartFrac, tintMaxAlpha)
                    if (lastKey[0] != key) {
                        lastKey[0] = key
                        activeShader.setFloatUniform("uHeight", h.toFloat())
                        activeShader.setFloatUniform("uFadeStart", fadeStartFrac.coerceIn(0.05f, 0.85f))
                        activeShader.setFloatUniform("uOpacity", 1.0f)
                        activeShader.setFloatUniform(
                            "uTint",
                            android.graphics.Color.red(tintArgb) / 255f,
                            android.graphics.Color.green(tintArgb) / 255f,
                            android.graphics.Color.blue(tintArgb) / 255f,
                            tintMaxAlpha
                        )
                        val blurEff = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                        val maskEff = RenderEffect.createRuntimeShaderEffect(activeShader, "content")
                        blurNode.setRenderEffect(RenderEffect.createChainEffect(maskEff, blurEff))
                    }
                    nc.drawRenderNode(blurNode)
                }.isSuccess

                if (drew) return@drawBehind
            }

            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to tintColor.copy(alpha = (tintMaxAlpha * 1.08f).coerceAtMost(0.92f)),
                    fadeStartFrac.coerceIn(0.1f, 0.85f) to tintColor.copy(alpha = tintMaxAlpha * 0.72f),
                    1.0f to Color.Transparent
                )
            )
        }
}

/**
 * Fully interactive physics-simulated Liquid Glass button (Apple iOS 26 style):
 * - Samples real live backdrop pixels behind the button through AGSL Snell's Law refraction.
 * - Press & hold swells gently and casts a luminous radial caustic centered at the finger.
 * - Dragging stretches elastically along the pull vector (volume-preserving jelly squash/stretch),
 *   tracks smoothly with tanh rubber resistance, and snaps back cleanly on release.
 */
@Composable
fun InteractiveLiquidGlassButton(
    backdropState: LiquidGlassBackdropState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    cornerRadiusCapDp: Dp = 24.dp,
    tintColorOverride: Color? = null,
    tintAlphaOverride: Float? = null,
    glowColorOverride: Color? = null,
    refractionOverride: Float? = null,
    blurDpOverride: Dp? = null,
    borderColorOverride: Color? = null,
    maxPullDp: Dp = 14.dp,
    pressScaleTarget: Float = 1.13f,
    onInteractionChanged: (Boolean) -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnInteract by rememberUpdatedState(onInteractionChanged)

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var rawDragOffset by remember { mutableStateOf(Offset.Zero) }
    val dragOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var touchLocal by remember { mutableStateOf(Offset.Unspecified) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) pressScaleTarget else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f),
        label = "glassBtnPressScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 110 else 260),
        label = "glassBtnGlow"
    )

    val maxPullPx = with(density) { maxPullDp.toPx() }
    val tapMaxTravelPx = with(density) { 36.dp.toPx() }

    val baseTint = tintColorOverride ?: if (palette.isDark) Color(0xFF141414) else Color(0xFFEBEBEB)
    val effectiveTintAlpha = tintAlphaOverride ?: (glass.tintAlpha * 0.85f).coerceIn(0.14f, 0.52f)
    val effectiveBlur = blurDpOverride ?: (glass.blurDp * 0.55f).coerceIn(2f, 16f).dp
    val effectiveRefraction = refractionOverride ?: maxOf(glass.refraction, 0.72f)
    val glowColor = glowColorOverride ?: if (palette.isDark) Color.White else Color(0xFFDADADA)
    val borderColor = borderColorOverride ?: if (palette.isDark) {
        Color.White.copy(alpha = 0.18f + glowAlpha * 0.24f)
    } else {
        Color(0xFF141414).copy(alpha = 0.12f + glowAlpha * 0.16f)
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { hostCoords = it }
            .graphicsLayer {
                val activeOff = if (isDragging) rawDragOffset else dragOffset.value
                val dx = activeOff.x
                val dy = activeOff.y
                val pullNormX = abs(dx) / maxPullPx.coerceAtLeast(1f)
                val pullNormY = abs(dy) / maxPullPx.coerceAtLeast(1f)
                // Volume-preserving elastic jelly stretch along drag direction
                translationX = dx
                translationY = dy
                scaleX = pressScale * (1f + pullNormX * 0.18f - pullNormY * 0.08f)
                scaleY = pressScale * (1f + pullNormY * 0.18f - pullNormX * 0.08f)
            }
            .clip(shape)
            .let { m ->
                if (backdropState != null &&
                    backdropState.isSupported &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    m.liquidGlassAgslBackdrop(
                        backdropState = backdropState,
                        blurDp = effectiveBlur,
                        tintColor = baseTint,
                        tintAlpha = effectiveTintAlpha,
                        noiseFactor = glass.noiseFactor,
                        refraction = effectiveRefraction,
                        isDark = palette.isDark,
                        cornerRadiusCapDp = cornerRadiusCapDp,
                        glowPosProvider = { touchLocal },
                        glowAlphaProvider = { glowAlpha },
                        glowColor = glowColor,
                        blurMultiplier = 0.14f
                    )
                } else {
                    m.background(baseTint.copy(alpha = effectiveTintAlpha.coerceAtLeast(if (palette.isDark) 0.58f else 0.72f)))
                }
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val center = if (touchLocal == Offset.Unspecified) {
                        Offset(size.width * 0.5f, size.height * 0.5f)
                    } else touchLocal
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.34f * glowAlpha), Color.Transparent),
                            center = center,
                            radius = maxOf(size.width, size.height) * 0.95f
                        ),
                        center = center,
                        radius = maxOf(size.width, size.height) * 0.95f
                    )
                }
            }
            .border(width = (0.85f + glowAlpha * 0.55f).dp, color = borderColor, shape = shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    settleJob?.cancel()
                    isPressed = true
                    isDragging = true
                    rawDragOffset = Offset.Zero
                    currentOnInteract(true)
                    touchLocal = down.position
                    val startWin = hostCoords?.takeIf { it.isAttached }?.localToWindow(down.position) ?: down.position
                    Haptics.tick(context, view, strong = false)
                    var totalTravel = 0f
                    var lastWin = startWin

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null) break

                            val curWin = hostCoords?.takeIf { it.isAttached }?.localToWindow(change.position) ?: change.position
                            totalTravel += hypot(curWin.x - lastWin.x, curWin.y - lastWin.y)
                            lastWin = curWin
                            touchLocal = change.position

                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()

                            val raw = curWin - startWin
                            val dist = hypot(raw.x, raw.y)
                            rawDragOffset = if (dist > 0.5f) {
                                val mag = maxPullPx * tanh(dist / (maxPullPx * 2.1f))
                                Offset((raw.x / dist) * mag, (raw.y / dist) * mag)
                            } else Offset.Zero
                        }
                    } finally {
                        val releaseOff = rawDragOffset
                        isPressed = false
                        currentOnInteract(false)
                        settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dragOffset.snapTo(releaseOff)
                            isDragging = false
                            dragOffset.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 400f)
                            )
                        }
                    }

                    if (totalTravel <= tapMaxTravelPx) {
                        currentOnClick()
                    }
                }
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Pass-through interactive Liquid Glass container for bars & morphing controls with clickable children
 * (e.g. Now Playing bottom action dock or Home's morphing Incognito button).
 * Uses `PointerEventPass.Initial` WITHOUT consuming initial taps so every child remains 100% clickable,
 * while still swelling on press, stretching elastically on slide/drag, refracting live pixels,
 * and projecting a smooth finger-tracked slide glow across the entire panel.
 */
@Composable
fun InteractiveLiquidGlassPanel(
    backdropState: LiquidGlassBackdropState?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(36.dp),
    cornerRadiusCapDp: Dp = 36.dp,
    tintColorOverride: Color? = null,
    tintAlphaOverride: Float? = null,
    glowColorOverride: Color? = null,
    refractionOverride: Float? = null,
    blurDpOverride: Dp? = null,
    blurMultiplier: Float = 0.16f,
    maxPullDp: Dp = 7.dp,
    pressScaleTarget: Float = 1.032f,
    stretchFactorX: Float = 0.045f,
    stretchFactorY: Float = 0.065f,
    hapticOnDown: Boolean = false,
    onInteractionChanged: (Boolean) -> Unit = {},
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnInteract by rememberUpdatedState(onInteractionChanged)

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var rawDragOffset by remember { mutableStateOf(Offset.Zero) }
    val dragOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var touchLocal by remember { mutableStateOf(Offset.Unspecified) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) pressScaleTarget else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 380f),
        label = "glassPanelPressScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 110 else 280),
        label = "glassPanelGlow"
    )

    val maxPullPx = with(density) { maxPullDp.toPx() }
    val baseTint = tintColorOverride ?: if (palette.isDark) Color(0xFF141414) else Color(0xFFEBEBEB)
    val effectiveTintAlpha = tintAlphaOverride ?: (glass.tintAlpha * 0.90f).coerceIn(0.16f, 0.56f)
    val effectiveBlur = blurDpOverride ?: (glass.blurDp * 0.65f).coerceIn(3f, 18f).dp
    val effectiveRefraction = refractionOverride ?: maxOf(glass.refraction, 0.72f)
    val glowColor = glowColorOverride ?: if (palette.isDark) Color.White else Color(0xFFDADADA)
    val borderColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.16f + glowAlpha * 0.24f)
    } else {
        Color(0xFF141414).copy(alpha = 0.12f + glowAlpha * 0.14f)
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { hostCoords = it }
            .graphicsLayer {
                val activeOff = if (isDragging) rawDragOffset else dragOffset.value
                val dx = activeOff.x
                val dy = activeOff.y
                val pullNormX = abs(dx) / maxPullPx.coerceAtLeast(1f)
                val pullNormY = abs(dy) / maxPullPx.coerceAtLeast(1f)
                translationX = dx
                translationY = dy
                scaleX = pressScale * (1f + pullNormX * stretchFactorX)
                scaleY = pressScale * (1f + pullNormY * stretchFactorY)
            }
            .clip(shape)
            .let { m ->
                if (backdropState != null &&
                    backdropState.isSupported &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    m.liquidGlassAgslBackdrop(
                        backdropState = backdropState,
                        blurDp = effectiveBlur,
                        tintColor = baseTint,
                        tintAlpha = effectiveTintAlpha,
                        noiseFactor = glass.noiseFactor,
                        refraction = effectiveRefraction,
                        isDark = palette.isDark,
                        cornerRadiusCapDp = cornerRadiusCapDp,
                        glowPosProvider = { touchLocal },
                        glowAlphaProvider = { glowAlpha },
                        glowColor = glowColor,
                        blurMultiplier = blurMultiplier
                    )
                } else {
                    m.background(baseTint.copy(alpha = effectiveTintAlpha.coerceAtLeast(if (palette.isDark) 0.58f else 0.72f)))
                }
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val center = if (touchLocal == Offset.Unspecified) {
                        Offset(size.width * 0.5f, size.height * 0.5f)
                    } else touchLocal
                    val radius = (maxOf(size.width, size.height) * 0.58f).coerceAtLeast(60f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.30f * glowAlpha), Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        center = center,
                        radius = radius
                    )
                }
            }
            .border(width = (0.85f + glowAlpha * 0.50f).dp, color = borderColor, shape = shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    settleJob?.cancel()
                    isPressed = true
                    isDragging = true
                    rawDragOffset = Offset.Zero
                    currentOnInteract(true)
                    touchLocal = down.position
                    val startWin = hostCoords?.takeIf { it.isAttached }?.localToWindow(down.position) ?: down.position
                    if (hapticOnDown) Haptics.tick(context, view, strong = false)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null) break
                            touchLocal = change.position
                            if (!change.pressed) break
                            val curWin = hostCoords?.takeIf { it.isAttached }?.localToWindow(change.position) ?: change.position
                            val raw = curWin - startWin
                            val dist = hypot(raw.x, raw.y)
                            rawDragOffset = if (dist > 0.5f) {
                                val mag = maxPullPx * tanh(dist / (maxPullPx * 2.4f))
                                Offset((raw.x / dist) * mag, (raw.y / dist) * mag)
                            } else Offset.Zero
                        }
                    } finally {
                        val releaseOff = rawDragOffset
                        isPressed = false
                        currentOnInteract(false)
                        settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dragOffset.snapTo(releaseOff)
                            isDragging = false
                            dragOffset.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = spring(dampingRatio = 0.64f, stiffness = 390f)
                            )
                        }
                    }
                }
            },
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Shared in-window interactive Liquid Glass bottom sheet overlay.
 * Tracks vertical drag in stationary window coordinates (`localToWindow`) so scaling/translation
 * NEVER feeds back into pointer positions (eliminating visual vibration completely!).
 */
@Composable
fun LiquidGlassSheetOverlay(
    onDismiss: () -> Unit,
    backdropOverride: LiquidGlassBackdropState? = null,
    refractionScale: Float = 0.44f,
    frostMultiplier: Float = 1.45f,
    maxHeightDp: Dp = 620.dp,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val backdrop = backdropOverride ?: LocalLiquidBackdrop.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val enterProgress = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var touchLocal by remember { mutableStateOf(Offset.Unspecified) }
    var headerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f)
        )
    }

    fun dismissAnimated() {
        scope.launch {
            enterProgress.animateTo(0f, tween(180, easing = EaseInOutCubic))
            onDismiss()
        }
    }

    val glowAlpha by animateFloatAsState(
        targetValue = if (isHolding) 0.72f else 0f,
        animationSpec = tween(durationMillis = if (isHolding) 120 else 280),
        label = "liquidSheetGlow"
    )
    val maxExpandPx = with(density) { 26.dp.toPx() }
    val dismissThresholdPx = with(density) { 104.dp.toPx() }
    val sheetShape = RoundedCornerShape(30.dp)
    val baseTint = if (palette.isDark) Color(0xFF121212) else Color(0xFFEBEBEB)
    val glowColor = if (palette.isDark) Color.White else Color(0xFFD8D8D8)
    val effectiveTintAlpha = (glass.tintAlpha * frostMultiplier).coerceIn(0.42f, 0.74f)
    val effectiveRefraction = (glass.refraction * refractionScale).coerceIn(0.16f, 0.56f)
    val borderColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.16f + glowAlpha * 0.18f)
    } else {
        Color(0xFF141414).copy(alpha = 0.12f + glowAlpha * 0.12f)
    }
    val useAgsl = backdrop != null &&
        backdrop.isSupported &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = enterProgress.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::dismissAnimated
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .heightIn(max = maxHeightDp)
                .graphicsLayer {
                    val p = enterProgress.value
                    val d = dragY.value
                    val slideOffset = (1f - p) * (size.height * 0.50f + 90f)
                    val upPull = if (d < 0f) -tanh(abs(d) / (maxExpandPx * 2.8f)) * maxExpandPx else 0f
                    val downPull = if (d > 0f) d else 0f
                    val expandNorm = (abs(upPull) / maxExpandPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

                    translationY = slideOffset + upPull + downPull
                    scaleY = 1f + expandNorm * 0.028f + (if (isHolding) 0.008f else 0f)
                    scaleX = 1f + expandNorm * 0.008f + (if (isHolding) 0.004f else 0f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .clip(sheetShape)
                .let { m ->
                    if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        m.liquidGlassAgslBackdrop(
                            backdropState = backdrop!!,
                            blurDp = glass.blurDp.coerceIn(10f, 30f).dp,
                            tintColor = baseTint,
                            tintAlpha = effectiveTintAlpha,
                            noiseFactor = glass.noiseFactor,
                            refraction = effectiveRefraction,
                            isDark = palette.isDark,
                            cornerRadiusCapDp = 30.dp,
                            glowPosProvider = { touchLocal },
                            glowAlphaProvider = { glowAlpha },
                            glowColor = glowColor,
                            blurMultiplier = 0.20f
                        )
                    } else {
                        m.background(palette.surfaceLow.copy(alpha = 0.92f))
                    }
                }
                .drawBehind {
                    if (glowAlpha > 0.01f) {
                        val c = if (touchLocal == Offset.Unspecified) {
                            Offset(size.width * 0.5f, 44f)
                        } else touchLocal
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor.copy(alpha = 0.18f * glowAlpha), Color.Transparent),
                                center = c,
                                radius = size.width * 0.72f
                            ),
                            center = c,
                            radius = size.width * 0.72f
                        )
                    }
                }
                .border(width = (0.85f + glowAlpha * 0.45f).dp, color = borderColor, shape = sheetShape)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Stationary window-coordinate drag zone — zero feedback loop, silky smooth!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { headerCoords = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                isHolding = true
                                touchLocal = down.position
                                val startWinY = headerCoords?.takeIf { it.isAttached }
                                    ?.localToWindow(down.position)?.y ?: down.position.y
                                Haptics.tick(context, view, strong = false)
                                var lastDragY = 0f

                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                            ?: ev.changes.firstOrNull()
                                        if (ch == null) break
                                        touchLocal = ch.position
                                        if (!ch.pressed) {
                                            ch.consume()
                                            break
                                        }
                                        ch.consume()
                                        val curWinY = headerCoords?.takeIf { it.isAttached }
                                            ?.localToWindow(ch.position)?.y ?: (startWinY + (ch.position.y - down.position.y))
                                        lastDragY = curWinY - startWinY
                                        scope.launch { dragY.snapTo(lastDragY) }
                                    }
                                } finally {
                                    isHolding = false
                                    if (lastDragY >= dismissThresholdPx) {
                                        dismissAnimated()
                                    } else {
                                        scope.launch {
                                            dragY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 300f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        .padding(top = 12.dp, bottom = if (headerContent != null) 10.dp else 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(if (isHolding) 48.dp else 36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isHolding) glowColor.copy(alpha = 0.85f)
                                else palette.textMuted.copy(alpha = 0.45f)
                            )
                    )
                    if (headerContent != null) {
                        headerContent()
                    }
                }

                content(::dismissAnimated)
            }
        }
    }
}

/**
 * Physics-based Apple iOS 26 Liquid Glass AGSL shader.
 * Models a superellipse rounded-capsule dome, traces Snell's Law rays with Cauchy RGB
 * chromatic dispersion, convex interior magnification, safe Fresnel sheen, frosted micro-grain,
 * and interactive finger-tracked caustic glow.
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uBezelWidth;
uniform float uIor;
uniform float uRefractionStrength;
uniform float uDispersion;
uniform float uNoiseFactor;
uniform float uTintAlpha;
uniform float4 uTintColor;
uniform float uIsDark;
uniform float2 uGlowPos;
uniform float uGlowAlpha;
uniform float3 uGlowColor;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 sdGradient(float2 p, float2 b, float r) {
    float eps = 1.0;
    float dx = sdRoundedBox(p + float2(eps, 0.0), b, r) - sdRoundedBox(p - float2(eps, 0.0), b, r);
    float dy = sdRoundedBox(p + float2(0.0, eps), b, r) - sdRoundedBox(p - float2(0.0, eps), b, r);
    float2 g = float2(dx, dy);
    return g / max(length(g), 0.0001);
}

float2 snellBendXY(float3 N, float eta, float opticalDepth) {
    float c = clamp(N.z, 0.0, 1.0);
    float k = 1.0 - eta * eta * (1.0 - c * c);
    if (k < 0.0) {
        return float2(0.0);
    }
    return -(sqrt(k) - eta * c) * N.xy * opticalDepth;
}

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float2 p = fragCoord - halfSize;
    float minHalf = min(halfSize.x, halfSize.y);
    float cr = clamp(uCornerRadius, 1.0, minHalf);

    float sd = sdRoundedBox(p, halfSize, cr);
    float edgeDist = max(-sd, 0.0);
    float bezel = max(uBezelWidth, 8.0);

    float t = clamp(edgeDist / bezel, 0.0, 1.0);
    float u = 1.0 - t;
    float u2 = u * u;
    float u3 = u2 * u;
    float u4 = u2 * u2;
    float domeZ = sqrt(max(1.0 - u4, 0.0004));
    float slope = clamp((2.0 * u3) / max(domeZ, 0.18), 0.0, 4.6);
    float rimWeight = u2;

    float2 grad2 = sdGradient(p, halfSize, cr);
    float3 N = normalize(float3(grad2 * slope * (0.55 + 1.15 * uRefractionStrength), 1.0));

    float opticalDepth = bezel * (1.85 + 2.35 * rimWeight) * uRefractionStrength;

    float2 normCenter = p / halfSize;
    float2 interiorMag = -normCenter * (0.115 * uRefractionStrength) * minHalf;

    float disp = uDispersion * uRefractionStrength;
    float etaR = 1.0 / max(uIor - disp, 1.01);
    float etaG = 1.0 / max(uIor, 1.01);
    float etaB = 1.0 / max(uIor + disp, 1.01);

    float2 maxCoord = max(uSize - float2(1.0), float2(0.0));
    float2 uvR = clamp(fragCoord + snellBendXY(N, etaR, opticalDepth) + interiorMag * 0.91, float2(0.0), maxCoord);
    float2 uvG = clamp(fragCoord + snellBendXY(N, etaG, opticalDepth) + interiorMag * 1.00, float2(0.0), maxCoord);
    float2 uvB = clamp(fragCoord + snellBendXY(N, etaB, opticalDepth) + interiorMag * 1.09, float2(0.0), maxCoord);

    float4 cR = float4(content.eval(uvR));
    float4 cG = float4(content.eval(uvG));
    float4 cB = float4(content.eval(uvB));
    float3 refracted = float3(cR.r, cG.g, cB.b);

    float luma = dot(refracted, float3(0.2126, 0.7152, 0.0722));
    refracted = clamp(mix(float3(luma), refracted, 1.0 + 0.24 * uRefractionStrength), 0.0, 1.0);

    float nDotV = clamp(N.z, 0.0, 1.0);
    float r0Base = (1.0 - uIor) / (1.0 + uIor);
    float f0 = r0Base * r0Base;
    float omv = max(1.0 - nDotV, 0.0);
    float omv2 = omv * omv;
    float fresnel = f0 + (1.0 - f0) * (omv2 * omv2);

    float2 keyDir = normalize(float2(-0.30, -0.95));
    float specAlign = clamp(dot(grad2, keyDir), 0.0, 1.0);
    float backAlign = clamp(dot(grad2, -keyDir), 0.0, 1.0);
    float rimBand = smoothstep(bezel * 0.55, 0.0, edgeDist);

    float3 col = mix(refracted, uTintColor.rgb, uTintAlpha);

    float sheenStrength = mix(0.26, 0.78, uIsDark) * uRefractionStrength;
    float3 keyColor = mix(float3(0.92, 0.92, 0.92), float3(1.0, 1.0, 1.0), uIsDark);
    float3 bounceColor = mix(float3(0.28, 0.28, 0.28), float3(0.82, 0.82, 0.82), uIsDark);
    col += keyColor * (fresnel * (0.30 + 0.58 * specAlign) * sheenStrength);
    col += bounceColor * (rimBand * backAlign * mix(0.06, 0.16, uIsDark) * uRefractionStrength);

    // Interactive touch-tracked luminous glass caustic
    if (uGlowAlpha > 0.005) {
        float gRadius = max(minHalf * 1.9, 28.0);
        float dGlow = length(fragCoord - uGlowPos);
        float glowFalloff = exp(-(dGlow * dGlow) / max(gRadius * gRadius * 0.55, 1.0));
        float rimGlow = rimBand * (0.45 + 0.55 * glowFalloff);
        col += uGlowColor * ((glowFalloff * 0.30 + rimGlow * 0.22) * uGlowAlpha);
    }

    float absorption = rimBand * (1.0 - specAlign * 0.65) * mix(0.06, 0.08, uIsDark) * uRefractionStrength;
    col *= (1.0 - absorption);

    float grain = (hash12(fragCoord + float2(17.13, 91.7)) - 0.5) * uNoiseFactor * 0.80;
    col = clamp(col + float3(grain), 0.0, 1.0);

    return half4(half3(col), half(1.0));
}
"""

/**
 * Silky vertical smoothstep feather mask for the top Android status bar dissolve.
 * Outputs premultiplied RGBA so the mild blurred content fades seamlessly into transparent zero,
 * completely eliminating the sharp horizontal line below clock/Wi-Fi/battery icons.
 */
private const val TOP_DISSOLVE_AGSL = """
uniform shader content;
uniform float uHeight;
uniform float uFadeStart;
uniform float uOpacity;
uniform float4 uTint;

half4 main(float2 fragCoord) {
    float t = clamp(fragCoord.y / max(uHeight, 1.0), 0.0, 1.0);
    float fade = 1.0 - smoothstep(uFadeStart, 1.0, t);
    float fadeSq = fade * fade * uOpacity;
    float4 src = float4(content.eval(fragCoord));
    float3 mixed = mix(src.rgb, uTint.rgb, uTint.a * fade);
    return half4(half3(mixed * fadeSq), half(fadeSq));
}
"""

/**
 * Apple iOS 26-style Liquid Glass On/Off Switch (pure monochrome black/white/gray).
 * Supports both tap-to-toggle and horizontal swipe/drag. While pressed, dragged, or
 * transitioning, the thumb expands into a translucent liquid-glass lozenge with specular
 * rim sheen and smooth spring settling.
 */
@Composable
fun IosLiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    val trackW = 58.dp
    val trackH = 32.dp
    val pad = 3.dp
    val trackWPx = with(density) { trackW.toPx() }
    val padPx = with(density) { pad.toPx() }

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val targetFraction = if (isDragging) dragFraction else if (checked) 1f else 0f
    val animFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.90f, stiffness = 620f)
        } else {
            tween(durationMillis = 320, easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f))
        },
        label = "iosSwitchFrac"
    )
    val isMoving = isPressed || isDragging || abs(targetFraction - animFraction) > 0.04f

    val thumbWidthDp by animateDpAsState(
        targetValue = if (isMoving) 36.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "iosSwitchThumbW"
    )
    val thumbHeightDp by animateDpAsState(
        targetValue = if (isMoving) 29.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "iosSwitchThumbH"
    )
    val glassProgress by animateFloatAsState(
        targetValue = if (isMoving) 1f else 0f,
        animationSpec = tween(durationMillis = if (isMoving) 120 else 260),
        label = "iosSwitchGlass"
    )

    val trackColor by animateColorAsState(
        targetValue = if (animFraction > 0.5f) {
            if (palette.isDark) Color(0xFFFFFFFF) else Color(0xFF141414)
        } else {
            if (palette.isDark) Color(0xFF2B2B2B) else Color(0xFFD2D2D2)
        },
        animationSpec = tween(220),
        label = "iosSwitchTrack"
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (animFraction > 0.5f) {
            if (palette.isDark) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.3f)
        } else {
            if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
        },
        animationSpec = tween(220),
        label = "iosSwitchTrackRim"
    )
    val solidThumbColor by animateColorAsState(
        targetValue = if (checked && palette.isDark) Color(0xFF0E0E0E) else Color(0xFFFFFFFF),
        animationSpec = tween(200),
        label = "iosSwitchSolidThumb"
    )

    Box(
        modifier = modifier
            .size(width = trackW, height = trackH)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.8.dp, trackBorderColor, CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    isDragging = false
                    var dragStartX = down.position.x
                    val startFrac = if (currentChecked) 1f else 0f
                    val maxTravel = (trackWPx - with(density) { 26.dp.toPx() } - padPx * 2f).coerceAtLeast(1f)
                    var moved = false

                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                            if (ch == null) break
                            val dx = ch.position.x - dragStartX
                            if (!moved && abs(dx) > 6f) {
                                moved = true
                                isDragging = true
                            }
                            if (isDragging) {
                                dragFraction = (startFrac + dx / maxTravel).coerceIn(0f, 1f)
                            }
                            if (!ch.pressed) {
                                ch.consume()
                                break
                            }
                            ch.consume()
                        }
                    } finally {
                        val nextVal = if (moved) dragFraction >= 0.5f else !currentChecked
                        isDragging = false
                        isPressed = false
                        if (nextVal != currentChecked) {
                            Haptics.tick(context, view, strong = true)
                            currentOnChange(nextVal)
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbWPx = with(density) { thumbWidthDp.toPx() }
        val usableTravelPx = (trackWPx - thumbWPx - padPx * 2f).coerceAtLeast(0f)
        val thumbOffsetX = (padPx + usableTravelPx * animFraction).roundToInt()

        val activeThumbColor = if (glassProgress > 0.05f) {
            solidThumbColor.copy(alpha = (1f - 0.68f * glassProgress).coerceIn(0.28f, 1f))
        } else {
            solidThumbColor
        }
        val thumbBorderColor = if (glassProgress > 0.05f) {
            if (palette.isDark && checked) Color.Black.copy(alpha = 0.25f + glassProgress * 0.25f)
            else Color.White.copy(alpha = 0.55f + glassProgress * 0.35f)
        } else {
            Color.Black.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .size(width = thumbWidthDp, height = thumbHeightDp)
                .shadow(
                    elevation = (2f + glassProgress * 4f).dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.26f)
                )
                .clip(CircleShape)
                .background(activeThumbColor)
                .drawBehind {
                    if (glassProgress > 0.02f) {
                        // Refractive liquid-glass specular sheen inside expanded capsule thumb
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.62f * glassProgress),
                                0.45f to Color.White.copy(alpha = 0.14f * glassProgress),
                                0.78f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = 0.34f * glassProgress)
                            )
                        )
                    }
                }
                .border(
                    width = (0.6f + glassProgress * 0.9f).dp,
                    color = thumbBorderColor,
                    shape = CircleShape
                )
        )
    }
}
