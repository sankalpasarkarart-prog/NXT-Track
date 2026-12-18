package com.purpleglass.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.audio.AudioOutputOption
import com.purpleglass.music.audio.OutputDeviceKind
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.LyricsResult
import com.purpleglass.music.model.RepeatMode
import com.purpleglass.music.model.SleepTimerOption
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.formatDuration
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.ui.theme.frostedGlassSurface
import com.purpleglass.music.util.Haptics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MiniPlayerBar(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    isHiddenForMorph: Boolean = false,
    alphaProvider: () -> Float = { if (isHiddenForMorph) 0f else 1f },
    activeOutput: AudioOutputOption? = null,
    onOpenOutputPicker: () -> Unit = {},
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onBarBoundsChanged: (Rect) -> Unit = {},
    onArtBoundsChanged: (Rect) -> Unit = {}
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(24.dp)

    val dragX = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "miniPressScale"
    )
    val maxSwipePx = with(density) { 108.dp.toPx() }
    val triggerSwipePx = with(density) { 54.dp.toPx() }

    val onExpandState = rememberUpdatedState(onExpand)
    val onNextState = rememberUpdatedState(onNext)
    val onPrevState = rememberUpdatedState(onPrevious)
    val onLongPressState = rememberUpdatedState(onLongPress)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    onBarBoundsChanged(coords.boundsInRoot())
                }
                .graphicsLayer {
                    alpha = alphaProvider()
                    scaleX = pressScale
                    scaleY = pressScale
                    translationX = dragX.value
                    rotationZ = (dragX.value / maxSwipePx) * 2.2f
                }
                .frostedGlassSurface(
                    shape = shape,
                    hazeState = hazeState,
                    blurRadius = 24.dp,
                    darkAlpha = 0.68f,
                    lightAlpha = 0.78f,
                    fallbackColor = if (palette.isDark) palette.surfaceHigh.copy(alpha = 0.92f) else palette.surfaceLowest.copy(alpha = 0.94f)
                )
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    val longPressMs = 410L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (alphaProvider() < 0.5f) return@awaitEachGesture
                        isPressed = true
                        var draggingHoriz = false
                        var firedLongPress = false
                        var crossedThresholdHaptic = false
                        var totalDx = 0f
                        var totalDy = 0f

                        val lpJob = scope.launch {
                            delay(longPressMs)
                            if (!draggingHoriz) {
                                firedLongPress = true
                                isPressed = false
                                Haptics.tick(context, view, strong = true)
                                onLongPressState.value()
                            }
                        }

                        try {
                            var lastPos = down.position
                            var wasConsumedByChild = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null) break

                                val delta = change.position - lastPos
                                lastPos = change.position
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!change.pressed) {
                                    wasConsumedByChild = change.isConsumed
                                    if (firedLongPress || draggingHoriz) change.consume()
                                    break
                                }

                                if (!draggingHoriz && !firedLongPress &&
                                    abs(totalDx) > slop && abs(totalDx) > abs(totalDy) * 1.1f
                                ) {
                                    draggingHoriz = true
                                    lpJob.cancel()
                                    isPressed = false
                                }

                                if (draggingHoriz) {
                                    change.consume()
                                    val rubberX = totalDx.coerceIn(-maxSwipePx, maxSwipePx)
                                    scope.launch { dragX.snapTo(rubberX) }
                                    if (!crossedThresholdHaptic && abs(rubberX) >= triggerSwipePx) {
                                        crossedThresholdHaptic = true
                                        Haptics.tick(context, view, strong = false)
                                    } else if (crossedThresholdHaptic && abs(rubberX) < triggerSwipePx * 0.8f) {
                                        crossedThresholdHaptic = false
                                    }
                                } else if (abs(totalDy) > slop) {
                                    lpJob.cancel()
                                    isPressed = false
                                }
                            }

                            lpJob.cancel()
                            isPressed = false

                            when {
                                draggingHoriz -> {
                                    val finalDx = dragX.value
                                    scope.launch {
                                        if (finalDx <= -triggerSwipePx) {
                                            onNextState.value()
                                            dragX.animateTo(-maxSwipePx * 0.45f, tween(90))
                                        } else if (finalDx >= triggerSwipePx) {
                                            onPrevState.value()
                                            dragX.animateTo(maxSwipePx * 0.45f, tween(90))
                                        }
                                        dragX.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.68f, stiffness = 420f)
                                        )
                                    }
                                }
                                !firedLongPress && !wasConsumedByChild &&
                                    abs(totalDx) <= slop && abs(totalDy) <= slop -> {
                                    onExpandState.value()
                                }
                            }
                        } finally {
                            lpJob.cancel()
                            isPressed = false
                        }
                    }
                }
        ) {
            MiniPlayerRowContent(
                song = song,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                showArtwork = true,
                activeOutput = activeOutput,
                onOpenOutputPicker = onOpenOutputPicker,
                onRowClick = null,
                onTogglePlayPause = onTogglePlayPause,
                onArtBoundsChanged = onArtBoundsChanged
            )
        }
    }
}

@Composable
private fun MiniPlayerRowContent(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    showArtwork: Boolean,
    activeOutput: AudioOutputOption? = null,
    onOpenOutputPicker: () -> Unit = {},
    onRowClick: (() -> Unit)?,
    onTogglePlayPause: () -> Unit,
    onArtBoundsChanged: (Rect) -> Unit = {}
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val rowModifier = Modifier
        .fillMaxWidth()
        .let { m -> if (onRowClick != null) m.expressiveTouchReactive(onClick = onRowClick) else m }
        .padding(horizontal = 10.dp, vertical = 8.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showArtwork) {
            ArtworkImage(
                url = song.thumbnailUrl,
                modifier = Modifier
                    .size(46.dp)
                    .onGloballyPositioned { coords ->
                        onArtBoundsChanged(coords.boundsInRoot())
                    },
                cornerRadius = 14.dp
            )
        } else {
            Spacer(modifier = Modifier.size(46.dp))
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = palette.textPrimary,
                fontFamily = SatoshiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = palette.textSecondary,
                fontFamily = SfProFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        val outKind = activeOutput?.kind ?: OutputDeviceKind.PHONE_SPEAKER
        val isExternalOut = outKind != OutputDeviceKind.PHONE_SPEAKER
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (isExternalOut) palette.primaryContainer else palette.surfaceHighest.copy(alpha = 0.72f))
                .clickable {
                    Haptics.tick(context, view, strong = false)
                    onOpenOutputPicker()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = outputDeviceIcon(outKind),
                contentDescription = activeOutput?.name ?: "Audio output",
                tint = if (isExternalOut) palette.primary else palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(palette.evergreenBrand)
                .clickable {
                    Haptics.tick(context, view, strong = true)
                    onTogglePlayPause()
                },
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color(0xFFD6F5D7),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color(0xFFD6F5D7),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Pixel-style Squiggly / Wave Playback Seekbar.
 * Unified single-gesture tracker with rememberUpdatedState so dragging & tapping always seek cleanly without snapping back.
 */
@Composable
fun PixelWaveSeekBar(
    fraction: Float,
    isPlaying: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val currentPreview by rememberUpdatedState(onSeekPreview)
    val currentCommit by rememberUpdatedState(onSeekCommit)

    var wavePhase by remember { mutableFloatStateOf(0f) }
    var vibePhase by remember { mutableFloatStateOf(0f) }
    var smoothBeatEnergy by remember { mutableFloatStateOf(0f) }
    var smoothBassPulse by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            smoothBeatEnergy = 0f
            smoothBassPulse = 0f
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns
                val analyzer = PurpleGlassApp.instance.beatAnalyzer
                val targetEnergy = analyzer.liveBeatEnergy.coerceIn(0f, 1f)
                val targetBass = analyzer.liveBassPulse.coerceIn(0f, 1f)
                // Fast attack on beats, crisp decay back to straight baseline
                smoothBeatEnergy = if (targetEnergy > smoothBeatEnergy) {
                    smoothBeatEnergy * 0.45f + targetEnergy * 0.55f
                } else {
                    smoothBeatEnergy * 0.80f + targetEnergy * 0.20f
                }
                smoothBassPulse = if (targetBass > smoothBassPulse) {
                    smoothBassPulse * 0.35f + targetBass * 0.65f
                } else {
                    smoothBassPulse * 0.76f + targetBass * 0.24f
                }
                val impact = maxOf(smoothBassPulse, smoothBeatEnergy * 0.85f).coerceIn(0f, 1f)
                wavePhase = (wavePhase + (2.6f + impact * 5.8f) * PI.toFloat() * dt) % (2f * PI.toFloat())
                vibePhase = (vibePhase + (22f + impact * 42f) * dt) % (2f * PI.toFloat() * 100f)
            }
        }
    }

    val amplitudeFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(260, easing = EaseInOutCubic),
        label = "waveAmp"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    var lastFrac = (down.position.x / width).coerceIn(0f, 1f)
                    currentPreview(lastFrac)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            change.consume()
                            lastFrac = (change.position.x / width).coerceIn(0f, 1f)
                            currentPreview(lastFrac)
                        } else {
                            change.consume()
                            currentCommit(lastFrac)
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val totalW = size.width
            val activeEndX = (totalW * fraction.coerceIn(0f, 1f))

            // Primarily straight baseline; thresholded smoothstep curve + vibration/shake burst on beats
            val rawImpact = maxOf(smoothBassPulse, smoothBeatEnergy * 0.85f).coerceIn(0f, 1f)
            val gated = ((rawImpact - 0.14f) / 0.86f).coerceIn(0f, 1f)
            val beatReact = (gated * gated * (3f - 2f * gated)) * amplitudeFactor

            val strokePx = 3.2.dp.toPx() * (1f + 0.28f * beatReact)
            val barShakeY = if (beatReact > 0.02f) 1.25.dp.toPx() * beatReact * sin(vibePhase * 1.37f) else 0f
            val thumbShakeX = if (beatReact > 0.08f) 1.1.dp.toPx() * beatReact * cos(vibePhase * 1.91f) else 0f
            val thumbShakeY = if (beatReact > 0.08f) 1.35.dp.toPx() * beatReact * sin(vibePhase * 1.63f) else 0f

            if (activeEndX < totalW) {
                drawLine(
                    color = palette.surfaceHighest,
                    start = Offset(activeEndX, midY),
                    end = Offset(totalW, midY),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (activeEndX > 2f) {
                if (beatReact <= 0.015f) {
                    // Calm / default state: crisp straight horizontal progress line
                    drawLine(
                        color = palette.primary,
                        start = Offset(0f, midY),
                        end = Offset(activeEndX, midY),
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else {
                    // Beat-reactive state: curves dynamically + high-frequency visual vibration & shake
                    val path = Path()
                    val curveAmp = 4.9.dp.toPx() * beatReact
                    val vibeAmp = 1.65.dp.toPx() * beatReact
                    val wavelengthPx = 34.dp.toPx()
                    val step = 3f

                    var x = 0f
                    var first = true
                    while (x <= activeEndX) {
                        val normX = (x / activeEndX.coerceAtLeast(1f))
                        // Arch envelope tapers gently near ends while vibrating across the string
                        val stringEnvelope = sin(normX * PI.toFloat()).coerceAtLeast(0.25f)
                        val curveY = curveAmp * stringEnvelope * sin((x / wavelengthPx) * 2f * PI.toFloat() - wavePhase)
                        val microVibeY = vibeAmp * sin(x * 0.24f + vibePhase)
                        val y = midY + barShakeY + curveY + microVibeY
                        if (first) {
                            path.moveTo(x, y)
                            first = false
                        } else {
                            path.lineTo(x, y)
                        }
                        x += step
                    }
                    val endCurveY = curveAmp * 0.25f * sin((activeEndX / wavelengthPx) * 2f * PI.toFloat() - wavePhase)
                    val endVibeY = vibeAmp * sin(activeEndX * 0.24f + vibePhase)
                    path.lineTo(activeEndX, midY + barShakeY + endCurveY + endVibeY)

                    if (beatReact > 0.2f) {
                        drawPath(
                            path = path,
                            color = palette.primary.copy(alpha = 0.28f * beatReact),
                            style = Stroke(width = strokePx + 3.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    drawPath(
                        path = path,
                        color = palette.primary,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }

            val thumbH = 17.dp.toPx() + (2.5.dp.toPx() * beatReact)
            val thumbW = 4.5.dp.toPx() + (0.6.dp.toPx() * beatReact)
            val thumbX = (activeEndX + thumbShakeX).coerceIn(0f, totalW)
            val thumbMidY = midY + thumbShakeY
            drawLine(
                color = palette.primary,
                start = Offset(thumbX, thumbMidY - thumbH / 2f),
                end = Offset(thumbX, thumbMidY + thumbH / 2f),
                strokeWidth = thumbW,
                cap = StrokeCap.Round
            )
        }
    }
}

private data class MorphRectClipShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = right.coerceAtLeast(left + 1f)
        val b = bottom.coerceAtLeast(top + 1f)
        val c = cornerPx.coerceIn(0f, minOf(r - left, b - top) * 0.5f)
        return Outline.Rounded(
            RoundRect(
                left = left,
                top = top,
                right = r,
                bottom = b,
                cornerRadius = CornerRadius(c, c)
            )
        )
    }
}

@Composable
fun ExpandedMusicPlayerOverlay(
    visible: Boolean,
    isLyricsOpen: Boolean,
    lyricsState: LyricsResult?,
    isLoadingLyrics: Boolean,
    song: Song?,
    queue: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepTimerOption: SleepTimerOption?,
    sleepTimerRemainingMs: Long?,
    downloadProgress: DownloadProgress?,
    onToggleLyrics: (Boolean) -> Unit,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onDownloadOrRemove: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenRingtone: (Song) -> Unit,
    onShareSong: (Song) -> Unit = {},
    onOpenOriginalSource: (Song) -> Unit = {},
    onRetryLyrics: (Song) -> Unit = {},
    onSelectSleepTimer: (SleepTimerOption?) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    activeOutput: AudioOutputOption? = null,
    eqEnabled: Boolean = false,
    onOpenOutputPicker: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    morphProgress: Animatable<Float, AnimationVector1D> = remember { Animatable(if (visible && song != null) 1f else 0f) },
    rootBounds: Rect = Rect.Zero,
    miniBarBounds: Rect = Rect.Zero,
    miniArtBounds: Rect = Rect.Zero,
    onMorphActiveChanged: (Boolean) -> Unit = {}
) {
    var showQueueSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }

    val visibleState = rememberUpdatedState(visible)
    val songState = rememberUpdatedState(song)
    val isLyricsOpenState = rememberUpdatedState(isLyricsOpen)

    val isOverlayPresent by remember {
        derivedStateOf {
            (visibleState.value && songState.value != null) ||
                (morphProgress.value > 0.0001f && songState.value != null)
        }
    }
    val hideMiniBar by remember {
        derivedStateOf {
            (morphProgress.value > 0.0001f || visibleState.value) && songState.value != null
        }
    }

    var overlayContentCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var artSlotCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var measuredUnscaledArtRect by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(hideMiniBar) {
        onMorphActiveChanged(hideMiniBar)
    }
    DisposableEffect(Unit) {
        onDispose { onMorphActiveChanged(false) }
    }

    LaunchedEffect(visible, song != null) {
        if (visible && song != null) {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 360,
                    easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
                )
            )
        } else {
            morphProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 310,
                    easing = CubicBezierEasing(0.22f, 0.90f, 0.34f, 1.0f)
                )
            )
        }
    }

    if (isOverlayPresent && song != null) {
        val palette = LocalEvergreenColors.current
        val context = LocalContext.current
        val view = LocalView.current
        val density = LocalDensity.current

        var isSeeking by remember(song.id) { mutableStateOf(false) }
        var seekPreviewFraction by remember(song.id) { mutableFloatStateOf(0f) }

        // +1 = swipe left -> next (slides right-to-left)
        // -1 = swipe right -> previous (slides left-to-right)
        var trackSlideDir by remember { mutableIntStateOf(1) }

        val effectiveDuration = durationMs.takeIf { it > 0L } ?: song.durationMs.coerceAtLeast(1L)
        val displayFraction = if (isSeeking) {
            seekPreviewFraction
        } else {
            (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
        }

        val artScale by animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0.93f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 320f),
            label = "albumArtSpring"
        )
        val artScaleState = rememberUpdatedState(artScale)

        fun syncArtTargetRect() {
            val rootC = overlayContentCoords
            val artC = artSlotCoords
            if (rootC != null && artC != null && rootC.isAttached && artC.isAttached) {
                runCatching {
                    val box = rootC.localBoundingBoxOf(artC, clipBounds = false)
                    val prev = measuredUnscaledArtRect
                    if (box.width > 12f && box.height > 12f &&
                        (prev == null || abs(prev.left - box.left) > 2f || abs(prev.top - box.top) > 2f || abs(prev.width - box.width) > 2f)
                    ) {
                        measuredUnscaledArtRect = box
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = visible,
                    onClick = {}
                )
        ) {
            val fullWPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val fullHPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            val originX = rootBounds.left
            val originY = rootBounds.top
            val startBarRect = remember(miniBarBounds, rootBounds, fullWPx, fullHPx) {
                if (miniBarBounds.width > 1f && miniBarBounds.height > 1f) {
                    miniBarBounds.translate(-originX, -originY)
                } else {
                    val w = minOf(fullWPx - with(density) { 32.dp.toPx() }, with(density) { 500.dp.toPx() })
                    val h = with(density) { 62.dp.toPx() }
                    val l = (fullWPx - w) * 0.5f
                    val top = (fullHPx - with(density) { 154.dp.toPx() }).coerceAtLeast(0f)
                    Rect(l, top, l + w, top + h)
                }
            }
            val startArtRect = remember(miniArtBounds, rootBounds, startBarRect) {
                if (miniArtBounds.width > 1f && miniArtBounds.height > 1f) {
                    miniArtBounds.translate(-originX, -originY)
                } else {
                    val artPx = with(density) { 46.dp.toPx() }
                    val padH = with(density) { 10.dp.toPx() }
                    val l = startBarRect.left + padH
                    val top = startBarRect.top + (startBarRect.height - artPx) * 0.5f
                    Rect(l, top, l + artPx, top + artPx)
                }
            }
            val startBarWDp = with(density) { startBarRect.width.toDp() }
            val startBarHDp = with(density) { startBarRect.height.toDp() }

            val fallbackEndArtRect = remember(fullWPx, fullHPx, density) {
                val availW = (fullWPx - with(density) { 48.dp.toPx() }).coerceAtLeast(100f)
                val artW = minOf(availW * 0.84f, fullHPx * 0.44f)
                val cx = fullWPx * 0.5f
                val cy = fullHPx * 0.37f
                Rect(cx - artW * 0.5f, cy - artW * 0.5f, cx + artW * 0.5f, cy + artW * 0.5f)
            }
            val unscaledEndArt = measuredUnscaledArtRect ?: fallbackEndArtRect
            val endArtWDp = with(density) { unscaledEndArt.width.toDp() }
            val endArtHDp = with(density) { unscaledEndArt.height.toDp() }

            val miniBgColor = if (palette.isDark) palette.surfaceHigh else palette.surfaceLowest
            val startCornerPx = with(density) { 24.dp.toPx() }
            val contentSlidePx = with(density) { 44.dp.toPx() }
            val startArtCornerPx = with(density) { 14.dp.toPx() }
            val endArtCornerPx = with(density) { 28.dp.toPx() }
            val artBloomPx = with(density) { 8.dp.toPx() }

            // Cover-matched palette colors for minimal beat particles right beside the cover art
            var extractedArtPalette by remember {
                mutableStateOf(
                    AlbumArtPalette(
                        spotPrimary = palette.primary,
                        spotSecondary = palette.secondaryContainer,
                        spotTertiary = palette.evergreenBrand,
                        pageBase = palette.background
                    )
                )
            }
            var blurredArtBitmap by remember(song.thumbnailUrl) {
                mutableStateOf(AlbumColorExtractor.getCachedBlurredBackdrop(song.thumbnailUrl))
            }
            LaunchedEffect(song.id, song.thumbnailUrl, palette.isDark) {
                extractedArtPalette = AlbumColorExtractor.extractPalette(
                    context = context,
                    imageUrl = song.thumbnailUrl,
                    isDarkTheme = palette.isDark,
                    fallbackPrimary = palette.primary,
                    fallbackBackground = palette.background
                )
                if (blurredArtBitmap == null) {
                    blurredArtBitmap = AlbumColorExtractor.getOrCreateBlurredBackdrop(
                        context = context,
                        imageUrl = song.thumbnailUrl
                    )
                }
            }
            val animParticle1 by animateColorAsState(extractedArtPalette.spotPrimary, tween(650, easing = EaseInOutCubic), label = "part1")
            val animParticle2 by animateColorAsState(extractedArtPalette.spotSecondary, tween(650, easing = EaseInOutCubic), label = "part2")
            val animParticle3 by animateColorAsState(extractedArtPalette.spotTertiary, tween(650, easing = EaseInOutCubic), label = "part3")

            val coverParticles = remember {
                val rng = java.util.Random(4207L)
                List(72) { i ->
                    val side = if (i % 2 == 0) -1f else 1f
                    CoverEdgeParticle(
                        side = side,
                        yFrac = (rng.nextFloat() * 0.94f) - 0.47f,
                        distanceFrac = rng.nextFloat(),
                        radiusDp = 0.65f + rng.nextFloat() * 0.72f,
                        phaseSeed = rng.nextFloat() * 6.283f,
                        speedMul = 0.85f + rng.nextFloat() * 0.75f,
                        colorSlot = i % 3
                    )
                }
            }

            var particlePhase by remember { mutableFloatStateOf(0f) }
            var smoothBeatEnergy by remember { mutableFloatStateOf(0f) }
            var smoothBassPulse by remember { mutableFloatStateOf(0f) }
            val isPlayingState = rememberUpdatedState(isPlaying)

            LaunchedEffect(isOverlayPresent, isPlaying, isLyricsOpen) {
                if (!isOverlayPresent || !isPlaying || isLyricsOpen) {
                    smoothBeatEnergy = 0f
                    smoothBassPulse = 0f
                    return@LaunchedEffect
                }
                var lastNanos = System.nanoTime()
                while (true) {
                    withFrameNanos { now ->
                        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        lastNanos = now
                        // Pause heavy particle math during active expand/collapse morph so morph runs at peak FPS
                        if (morphProgress.value > 0.96f) {
                            val analyzer = PurpleGlassApp.instance.beatAnalyzer
                            val targetEnergy = if (isPlayingState.value) analyzer.liveBeatEnergy else 0f
                            val targetPulse = if (isPlayingState.value) analyzer.liveBassPulse else 0f
                            smoothBeatEnergy = smoothBeatEnergy * 0.85f + targetEnergy * 0.15f
                            smoothBassPulse = smoothBassPulse * 0.78f + targetPulse * 0.22f
                            val speed = 0.44f + smoothBeatEnergy * 3.15f
                            particlePhase += dt * speed
                        }
                    }
                }
            }

            fun containerCornerPx(t: Float): Float {
                val ramp = 1f - ((t - 0.14f) / 0.86f).coerceIn(0f, 1f)
                val bloom = sin(t * PI).toFloat() * 0.45f * (1f - t)
                return (startCornerPx * (ramp + bloom)).coerceAtLeast(0f)
            }

            // Pure Skia hardware-accelerated backdrop scrim + clipped morphing container (ZERO live Haze/blur passes!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val t = morphProgress.value.coerceIn(0f, 1f)
                        if (t > 0.001f && t < 0.999f) {
                            drawRect(Color.Black.copy(alpha = 0.36f * t))
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = morphProgress.value.coerceIn(0f, 1f)
                            if (t < 0.999f) {
                                val l = startBarRect.left * (1f - t)
                                val top = startBarRect.top * (1f - t)
                                val r = startBarRect.right + (fullWPx - startBarRect.right) * t
                                val b = startBarRect.bottom + (fullHPx - startBarRect.bottom) * t
                                val c = containerCornerPx(t)
                                shape = MorphRectClipShape(l, top, r, b, c)
                                clip = true
                            } else {
                                shape = RectangleShape
                                clip = false
                            }
                        }
                        .drawBehind {
                            val t = morphProgress.value.coerceIn(0f, 1f)
                            val l = startBarRect.left * (1f - t)
                            val top = startBarRect.top * (1f - t)
                            val r = startBarRect.right + (size.width - startBarRect.right) * t
                            val b = startBarRect.bottom + (size.height - startBarRect.bottom) * t
                            val c = containerCornerPx(t)
                            val bg = lerpColor(miniBgColor, palette.background, (t * 1.18f).coerceIn(0f, 1f))
                            val bgAlpha = if (palette.isDark) {
                                0.82f + 0.18f * (t / 0.22f).coerceIn(0f, 1f)
                            } else {
                                0.88f + 0.12f * (t / 0.22f).coerceIn(0f, 1f)
                            }
                            if (t < 0.999f) {
                                drawRect(color = bg.copy(alpha = bgAlpha))
                            } else {
                                drawRect(color = palette.background)
                            }

                            val particleVis = ((t - 0.85f) / 0.15f).coerceIn(0f, 1f) *
                                (if (isLyricsOpenState.value) 0f else 1f)
                            if (particleVis > 0.01f && unscaledEndArt.width > 40f) {
                                val artCenterY = (unscaledEndArt.top + unscaledEndArt.bottom) * 0.5f
                                val artH = unscaledEndArt.height
                                val minOut = 4.dp.toPx()
                                val maxOut = 32.dp.toPx()
                                val driftAmpY = 6.5.dp.toPx()
                                val beatPushPx = smoothBassPulse * 8.5.dp.toPx()

                                coverParticles.forEach { pt ->
                                    val edgeX = if (pt.side < 0f) unscaledEndArt.left else unscaledEndArt.right
                                    val swayX = sin(particlePhase * pt.speedMul + pt.phaseSeed) * 4.5.dp.toPx()
                                    val baseDist = minOut + pt.distanceFrac * (maxOut - minOut) + beatPushPx * (0.4f + pt.distanceFrac * 0.6f)
                                    val px = edgeX + pt.side * baseDist + swayX
                                    val py = artCenterY + pt.yFrac * artH +
                                        cos(particlePhase * pt.speedMul * 0.92f + pt.phaseSeed) * driftAmpY

                                    val dotColor = when (pt.colorSlot) {
                                        0 -> animParticle1
                                        1 -> animParticle2
                                        else -> animParticle3
                                    }
                                    val rPx = pt.radiusDp.dp.toPx() * (1f + smoothBassPulse * 0.24f)
                                    val twinkle = (0.5f + 0.5f * sin(particlePhase * 1.25f + pt.phaseSeed * 1.4f))
                                    val baseAlpha = (0.28f + twinkle * 0.36f + smoothBeatEnergy * 0.32f).coerceIn(0f, 0.92f) * particleVis

                                    drawCircle(
                                        color = dotColor.copy(alpha = baseAlpha * 0.20f),
                                        radius = rPx * 2.1f,
                                        center = Offset(px, py)
                                    )
                                    drawCircle(
                                        color = dotColor.copy(alpha = baseAlpha),
                                        radius = rPx,
                                        center = Offset(px, py)
                                    )
                                }
                            }

                            val tailStrokeFade = (t / 0.14f).coerceIn(0f, 1f) * (1f - t)
                            if (t > 0.002f && t < 0.998f) {
                                drawRoundRect(
                                    color = palette.primary.copy(alpha = 0.16f * tailStrokeFade),
                                    topLeft = Offset(l, top),
                                    size = Size((r - l).coerceAtLeast(1f), (b - top).coerceAtLeast(1f)),
                                    cornerRadius = CornerRadius(c, c),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
            ) {
                // Pre-rendered & cached blurred album-art texture + color aura (0ms GPU blur cost!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = morphProgress.value.coerceIn(0f, 1f)
                            alpha = ((t - 0.32f) / 0.56f).coerceIn(0f, 1f)
                        }
                        .drawBehind {
                            val auraAlpha = if (palette.isDark) 0.30f else 0.22f
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(animParticle1.copy(alpha = auraAlpha), Color.Transparent),
                                    center = Offset(size.width * 0.20f, size.height * 0.26f),
                                    radius = size.maxDimension * 0.72f
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(animParticle2.copy(alpha = auraAlpha * 0.85f), Color.Transparent),
                                    center = Offset(size.width * 0.82f, size.height * 0.64f),
                                    radius = size.maxDimension * 0.68f
                                )
                            )
                        }
                ) {
                    blurredArtBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = if (palette.isDark) 0.34f else 0.25f,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                // Pre-warmed mini-bar ghost row anchored to startBarRect, fading smoothly without sudden pop
                Box(
                    modifier = Modifier
                        .offset { IntOffset(startBarRect.left.roundToInt(), startBarRect.top.roundToInt()) }
                        .size(startBarWDp, startBarHDp)
                        .graphicsLayer {
                            val t = morphProgress.value.coerceIn(0f, 1f)
                            alpha = (1f - (t / 0.28f)).coerceIn(0f, 1f)
                            translationY = (0f - startBarRect.top) * t * 0.08f
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    MiniPlayerRowContent(
                        song = song,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        showArtwork = false,
                        activeOutput = activeOutput,
                        onOpenOutputPicker = onOpenOutputPicker,
                        onRowClick = null,
                        onTogglePlayPause = onTogglePlayPause
                    )
                }

                // Full Now Playing UI laid out ONCE; reaches alpha 0 cleanly before morph reaches MiniPlayer size!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = morphProgress.value.coerceIn(0f, 1f)
                            alpha = ((t - 0.36f) / 0.52f).coerceIn(0f, 1f)
                            val s = 0.94f + 0.06f * t
                            scaleX = s
                            scaleY = s
                            translationY = (1f - t) * contentSlidePx
                        }
                        .onGloballyPositioned { coords ->
                            overlayContentCoords = coords
                            syncArtTargetRect()
                        }
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                    val isWide = maxWidth >= 600.dp

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .frostedGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        hazeState = null,
                                        darkAlpha = 0.54f,
                                        lightAlpha = 0.68f,
                                        fallbackColor = palette.surface.copy(alpha = if (palette.isDark) 0.58f else 0.72f)
                                    )
                                    .expressiveTouchReactive {
                                        if (isLyricsOpen) onToggleLyrics(false) else onCollapse()
                                    }
                            ) {
                                Box(modifier = Modifier.padding(8.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Minimize",
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isLyricsOpen) "LYRICS" else "NOW PLAYING",
                                    color = palette.textMuted,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.5.sp
                                )
                                if (sleepTimerOption != null) {
                                    val badge = sleepTimerRemainingMs?.let { formatTimerCountdown(it) }
                                        ?: sleepTimerOption.label
                                    Text(
                                        text = "Sleep: $badge",
                                        color = palette.primary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .frostedGlassSurface(
                                            shape = RoundedCornerShape(16.dp),
                                            hazeState = null,
                                            darkAlpha = 0.54f,
                                            lightAlpha = 0.68f,
                                            fallbackColor = palette.surface.copy(alpha = if (palette.isDark) 0.58f else 0.72f)
                                        )
                                        .expressiveTouchReactive {
                                            Haptics.tick(context, view, strong = false)
                                            onShareSong(song)
                                        }
                                ) {
                                    Box(modifier = Modifier.padding(8.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Share track",
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .frostedGlassSurface(
                                            shape = RoundedCornerShape(16.dp),
                                            hazeState = null,
                                            darkAlpha = 0.54f,
                                            lightAlpha = 0.68f,
                                            fallbackColor = palette.surface.copy(alpha = if (palette.isDark) 0.58f else 0.72f)
                                        )
                                        .expressiveTouchReactive { onAddToPlaylist(song) }
                                ) {
                                    Box(modifier = Modifier.padding(8.dp)) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                            contentDescription = "Add to playlist",
                                            tint = palette.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Smooth animated switch between Now Playing and Lyrics page
                        AnimatedContent(
                            targetState = isLyricsOpen,
                            transitionSpec = {
                                if (targetState) {
                                    (slideInVertically(spring(dampingRatio = 0.84f, stiffness = 400f)) { it / 6 } +
                                        fadeIn(tween(240, easing = EaseOutCubic))) togetherWith
                                        fadeOut(tween(180))
                                } else {
                                    fadeIn(tween(240, easing = EaseOutCubic)) togetherWith
                                        (slideOutVertically(tween(220, easing = EaseInOutCubic)) { it / 6 } +
                                            fadeOut(tween(180)))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            label = "lyricsToggleAnim"
                        ) { showLyrics ->
                            if (showLyrics) {
                                LyricsPageContent(
                                    song = song,
                                    lyricsResult = lyricsState,
                                    isLoading = isLoadingLyrics,
                                    positionMs = positionMs,
                                    onSeek = onSeek,
                                    onRetryLyrics = { onRetryLyrics(song) },
                                    onCloseLyrics = { onToggleLyrics(false) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(0.86f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SwipeableTrackArtwork(
                                            song = song,
                                            artScale = artScale,
                                            slideDirection = trackSlideDir,
                                            morphAlphaProvider = {
                                                if (!isLyricsOpenState.value && morphProgress.value < 0.96f) 0f else 1f
                                            },
                                            onSwipeNext = {
                                                trackSlideDir = 1
                                                Haptics.tick(context, view, strong = false)
                                                onNext()
                                            },
                                            onSwipePrevious = {
                                                trackSlideDir = -1
                                                Haptics.tick(context, view, strong = false)
                                                onPrevious()
                                            },
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .onGloballyPositioned { coords ->
                                                    artSlotCoords = coords
                                                    syncArtTargetRect()
                                                }
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1.1f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        PlayerControlsBlock(
                                            song = song,
                                            slideDirection = trackSlideDir,
                                            queue = queue,
                                            isPlaying = isPlaying,
                                            isBuffering = isBuffering,
                                            positionMs = positionMs,
                                            effectiveDuration = effectiveDuration,
                                            displayFraction = displayFraction,
                                            isSeeking = isSeeking,
                                            seekPreviewFraction = seekPreviewFraction,
                                            shuffleEnabled = shuffleEnabled,
                                            repeatMode = repeatMode,
                                            sleepTimerOption = sleepTimerOption,
                                            downloadProgress = downloadProgress,
                                            onSeekPreview = {
                                                isSeeking = true
                                                seekPreviewFraction = it
                                            },
                                            onSeekCommit = { finalFrac ->
                                                isSeeking = false
                                                onSeek((finalFrac * effectiveDuration).toLong())
                                            },
                                            onTogglePlayPause = {
                                                Haptics.tick(context, view, strong = true)
                                                onTogglePlayPause()
                                            },
                                            onNext = {
                                                trackSlideDir = 1
                                                onNext()
                                            },
                                            onPrevious = {
                                                trackSlideDir = -1
                                                onPrevious()
                                            },
                                            onToggleShuffle = {
                                                Haptics.tick(context, view, strong = false)
                                                onToggleShuffle()
                                            },
                                            onCycleRepeat = {
                                                Haptics.tick(context, view, strong = false)
                                                onCycleRepeat()
                                            },
                                            onOpenLyrics = { onToggleLyrics(true) },
                                            onToggleLike = onToggleLike,
                                            onDownloadOrRemove = onDownloadOrRemove,
                                            onOpenQueue = { showQueueSheet = true },
                                            onOpenTimer = { showTimerSheet = true },
                                            onOpenRingtone = onOpenRingtone,
                                            activeOutput = activeOutput,
                                            eqEnabled = eqEnabled,
                                            onOpenOutputPicker = onOpenOutputPicker,
                                            onOpenEqualizer = onOpenEqualizer,
                                            onOpenOriginalSource = { onOpenOriginalSource(song) }
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Spacer(modifier = Modifier.weight(0.35f))
                                    SwipeableTrackArtwork(
                                        song = song,
                                        artScale = artScale,
                                        slideDirection = trackSlideDir,
                                        morphAlphaProvider = {
                                            if (!isLyricsOpenState.value && morphProgress.value < 0.96f) 0f else 1f
                                        },
                                        onSwipeNext = {
                                            trackSlideDir = 1
                                            Haptics.tick(context, view, strong = false)
                                            onNext()
                                        },
                                        onSwipePrevious = {
                                            trackSlideDir = -1
                                            Haptics.tick(context, view, strong = false)
                                            onPrevious()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth(0.84f)
                                            .aspectRatio(1f)
                                            .onGloballyPositioned { coords ->
                                                artSlotCoords = coords
                                                syncArtTargetRect()
                                            }
                                    )
                                    Spacer(modifier = Modifier.weight(0.45f))

                                    PlayerControlsBlock(
                                        song = song,
                                        slideDirection = trackSlideDir,
                                        queue = queue,
                                        isPlaying = isPlaying,
                                        isBuffering = isBuffering,
                                        positionMs = positionMs,
                                        effectiveDuration = effectiveDuration,
                                        displayFraction = displayFraction,
                                        isSeeking = isSeeking,
                                        seekPreviewFraction = seekPreviewFraction,
                                        shuffleEnabled = shuffleEnabled,
                                        repeatMode = repeatMode,
                                        sleepTimerOption = sleepTimerOption,
                                        downloadProgress = downloadProgress,
                                        onSeekPreview = {
                                            isSeeking = true
                                            seekPreviewFraction = it
                                        },
                                        onSeekCommit = { finalFrac ->
                                            isSeeking = false
                                            onSeek((finalFrac * effectiveDuration).toLong())
                                        },
                                        onTogglePlayPause = {
                                            Haptics.tick(context, view, strong = true)
                                            onTogglePlayPause()
                                        },
                                        onNext = {
                                            trackSlideDir = 1
                                            onNext()
                                        },
                                        onPrevious = {
                                            trackSlideDir = -1
                                            onPrevious()
                                        },
                                        onToggleShuffle = {
                                            Haptics.tick(context, view, strong = false)
                                            onToggleShuffle()
                                        },
                                        onCycleRepeat = {
                                            Haptics.tick(context, view, strong = false)
                                            onCycleRepeat()
                                        },
                                        onOpenLyrics = { onToggleLyrics(true) },
                                        onToggleLike = onToggleLike,
                                        onDownloadOrRemove = onDownloadOrRemove,
                                        onOpenQueue = { showQueueSheet = true },
                                        onOpenTimer = { showTimerSheet = true },
                                        onOpenRingtone = onOpenRingtone,
                                        activeOutput = activeOutput,
                                        eqEnabled = eqEnabled,
                                        onOpenOutputPicker = onOpenOutputPicker,
                                        onOpenEqualizer = onOpenEqualizer,
                                        onOpenOriginalSource = { onOpenOriginalSource(song) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
            }

            // Pre-warmed GPU Flying Artwork (fixed target size; pure RenderNode scale/translate/clip, zero HWUI shadow hull churn)
            Box(
                modifier = Modifier
                    .size(endArtWDp, endArtHDp)
                    .graphicsLayer {
                        val t = morphProgress.value.coerceIn(0f, 1f)
                        val lyricsOpen = isLyricsOpenState.value
                        val showFlying = if (!lyricsOpen) t < 0.999f else t < 0.24f
                        alpha = if (!showFlying) {
                            0f
                        } else if (!lyricsOpen) {
                            if (t >= 0.96f) ((1f - t) / 0.04f).coerceIn(0f, 1f) else 1f
                        } else {
                            (1f - (t / 0.24f)).coerceIn(0f, 1f)
                        }

                        if (showFlying) {
                            val startCx = (startArtRect.left + startArtRect.right) * 0.5f
                            val startCy = (startArtRect.top + startArtRect.bottom) * 0.5f
                            val endCx = (unscaledEndArt.left + unscaledEndArt.right) * 0.5f
                            val endCy = (unscaledEndArt.top + unscaledEndArt.bottom) * 0.5f

                            val xProgress = sin(t * PI * 0.5).toFloat()
                            val curCx = startCx + (endCx - startCx) * xProgress
                            val curCy = startCy + (endCy - startCy) * t

                            val baseScaleX = startArtRect.width / unscaledEndArt.width.coerceAtLeast(1f)
                            val baseScaleY = startArtRect.height / unscaledEndArt.height.coerceAtLeast(1f)
                            val targetScale = artScaleState.value
                            val curScaleX = baseScaleX + (targetScale - baseScaleX) * t
                            val curScaleY = baseScaleY + (targetScale - baseScaleY) * t

                            scaleX = curScaleX
                            scaleY = curScaleY
                            translationX = curCx - unscaledEndArt.width * 0.5f
                            translationY = curCy - unscaledEndArt.height * 0.5f

                            val targetCornerPx = startArtCornerPx + (endArtCornerPx - startArtCornerPx) * t +
                                sin(t * PI).toFloat() * artBloomPx
                            val safeScale = curScaleX.coerceAtLeast(0.05f)
                            val maxHalf = minOf(unscaledEndArt.width, unscaledEndArt.height) * 0.5f
                            val unscaledCorner = (targetCornerPx / safeScale).coerceIn(0f, maxHalf)
                            shape = MorphRectClipShape(0f, 0f, unscaledEndArt.width, unscaledEndArt.height, unscaledCorner)
                            clip = true
                        } else {
                            shape = RectangleShape
                            clip = false
                        }
                    }
            ) {
                ArtworkImage(
                    url = song.thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp
                )
            }
        }

        if (showQueueSheet) {
                QueueBottomSheet(
                    queue = queue,
                    currentIndex = currentIndex,
                    onDismiss = { showQueueSheet = false },
                    onSelectIndex = { idx -> onPlayQueueIndex(idx) },
                    onRemoveIndex = onRemoveFromQueue,
                    onMoveItem = onMoveQueueItem
                )
            }

            if (showTimerSheet) {
                SleepTimerBottomSheet(
                    activeOption = sleepTimerOption,
                    remainingMs = sleepTimerRemainingMs,
                    onSelect = { opt ->
                        onSelectSleepTimer(opt)
                        showTimerSheet = false
                    },
                    onDismiss = { showTimerSheet = false }
                )
            }
    }
}

/**
 * Swipe left -> tilts left and exits left, while next track enters tilted from right and straightens at center.
 * Swipe right -> tilts right and exits right, while previous track enters tilted from left and straightens at center.
 */
@Composable
private fun SwipeableTrackArtwork(
    song: Song,
    artScale: Float,
    slideDirection: Int,
    morphAlphaProvider: () -> Float = { 1f },
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 74.dp.toPx() }
    val scope = rememberCoroutineScope()

    var widthPx by remember { mutableFloatStateOf(with(density) { 300.dp.toPx() }) }
    var displayedSong by remember { mutableStateOf(song) }
    var outgoingSong by remember { mutableStateOf<Song?>(null) }

    val incomingX = remember { Animatable(0f) }
    val incomingTilt = remember { Animatable(0f) }
    val incomingAlpha = remember { Animatable(1f) }

    val outgoingX = remember { Animatable(0f) }
    val outgoingTilt = remember { Animatable(0f) }
    val outgoingAlpha = remember { Animatable(0f) }

    val currentNext by rememberUpdatedState(onSwipeNext)
    val currentPrev by rememberUpdatedState(onSwipePrevious)

    fun runTransition(newSong: Song, dirSign: Float, startOutgoingX: Float, startOutgoingTilt: Float) {
        outgoingSong = displayedSong
        displayedSong = newSong
        val w = widthPx.coerceAtLeast(300f)

        scope.launch {
            outgoingX.snapTo(startOutgoingX)
            outgoingTilt.snapTo(startOutgoingTilt)
            outgoingAlpha.snapTo(1f)

            // Incoming starts on the opposite side tilted, then slides in and straightens at center
            incomingX.snapTo(-dirSign * w * 0.92f)
            incomingTilt.snapTo(-dirSign * 13f)
            incomingAlpha.snapTo(0.3f)

            launch {
                outgoingX.animateTo(dirSign * w * 1.18f, tween(270, easing = EaseInOutCubic))
            }
            launch {
                outgoingTilt.animateTo(dirSign * 16f, tween(270, easing = EaseInOutCubic))
            }
            launch {
                outgoingAlpha.animateTo(0f, tween(240, easing = EaseInOutCubic))
                outgoingSong = null
            }

            launch {
                incomingAlpha.animateTo(1f, tween(240, easing = EaseOutCubic))
            }
            launch {
                incomingX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 310f))
            }
            launch {
                incomingTilt.animateTo(0f, spring(dampingRatio = 0.74f, stiffness = 290f))
            }
        }
    }

    LaunchedEffect(song.id) {
        if (song.id != displayedSong.id) {
            val dirSign = if (slideDirection >= 0) -1f else 1f
            runTransition(
                newSong = song,
                dirSign = dirSign,
                startOutgoingX = incomingX.value,
                startOutgoingTilt = incomingTilt.value
            )
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(displayedSong.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            val dx = incomingX.value
                            val activeIdAtRelease = displayedSong.id
                            when {
                                dx <= -swipeThresholdPx -> {
                                    currentNext()
                                    kotlinx.coroutines.delay(220L)
                                    if (displayedSong.id == activeIdAtRelease) {
                                        launch { incomingX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f)) }
                                        launch { incomingTilt.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f)) }
                                    }
                                }
                                dx >= swipeThresholdPx -> {
                                    currentPrev()
                                    kotlinx.coroutines.delay(220L)
                                    if (displayedSong.id == activeIdAtRelease) {
                                        launch { incomingX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f)) }
                                        launch { incomingTilt.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f)) }
                                    }
                                }
                                else -> {
                                    launch {
                                        incomingX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                                    }
                                    launch {
                                        incomingTilt.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                                    }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            launch {
                                incomingX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                            }
                            launch {
                                incomingTilt.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                            }
                        }
                    }
                ) { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        val nextDx = (incomingX.value + dragAmount).coerceIn(-widthPx * 0.9f, widthPx * 0.9f)
                        incomingX.snapTo(nextDx)
                        incomingTilt.snapTo((nextDx / widthPx.coerceAtLeast(1f)) * 15f)
                    }
                }
            }
    ) {
        // Incoming / Active Artwork Card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = incomingX.value
                    rotationZ = incomingTilt.value
                    alpha = incomingAlpha.value * morphAlphaProvider()
                    scaleX = artScale
                    scaleY = artScale
                }
                .shadow(22.dp, RoundedCornerShape(28.dp))
        ) {
            ArtworkImage(
                url = displayedSong.thumbnailUrl,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 28.dp
            )
        }

        // Outgoing Artwork Card flying away tilted in swipe direction
        outgoingSong?.let { out ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = outgoingX.value
                        rotationZ = outgoingTilt.value
                        alpha = outgoingAlpha.value
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .shadow(22.dp, RoundedCornerShape(28.dp))
            ) {
                ArtworkImage(
                    url = out.thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 28.dp
                )
            }
        }
    }
}

@Composable
private fun PlayerControlsBlock(
    song: Song,
    slideDirection: Int,
    queue: List<Song>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    effectiveDuration: Long,
    displayFraction: Float,
    isSeeking: Boolean,
    seekPreviewFraction: Float,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepTimerOption: SleepTimerOption?,
    downloadProgress: DownloadProgress?,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onDownloadOrRemove: (Song) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenRingtone: (Song) -> Unit,
    activeOutput: AudioOutputOption? = null,
    eqEnabled: Boolean = false,
    onOpenOutputPicker: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenOriginalSource: () -> Unit = {}
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Synchronized directional slide animation for Song Title & Artist
        AnimatedContent(
            targetState = song,
            contentKey = { it.id },
            transitionSpec = {
                val dir = if (slideDirection >= 0) 1 else -1
                (slideInHorizontally(tween(340, easing = EaseOutCubic)) { fullW -> dir * fullW } +
                    fadeIn(tween(280))) togetherWith
                    (slideOutHorizontally(tween(280, easing = EaseInOutCubic)) { fullW -> -dir * fullW } +
                        fadeOut(tween(220)))
            },
            label = "titleSlide"
        ) { targetSong ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = targetSong.title,
                    color = palette.textPrimary,
                    fontFamily = SatoshiFontFamily,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = targetSong.artist,
                    color = palette.textSecondary,
                    fontFamily = SfProFontFamily,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        PixelWaveSeekBar(
            fraction = displayFraction,
            isPlaying = isPlaying && !isSeeking,
            onSeekPreview = onSeekPreview,
            onSeekCommit = onSeekCommit
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val shownPos = if (isSeeking) (seekPreviewFraction * effectiveDuration).toLong() else positionMs
            Text(formatDuration(shownPos), color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 12.sp)
            Text(formatDuration(effectiveDuration), color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (shuffleEnabled) palette.primary else palette.textMuted,
                    modifier = Modifier.size(23.dp)
                )
            }

            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(palette.evergreenBrand)
                    .expressiveTouchReactive(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = Color(0xFFD6F5D7),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFFD6F5D7),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatMode != RepeatMode.OFF) palette.primary else palette.textMuted,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Lyrics + Audio Output Switcher side by side (frosted glass pills)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .frostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        hazeState = null,
                        darkAlpha = 0.56f,
                        lightAlpha = 0.72f,
                        fallbackColor = palette.secondaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.84f)
                    )
                    .expressiveTouchReactive(onClick = onOpenLyrics)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        tint = palette.onSecondaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Lyrics",
                        color = palette.onSecondaryContainer,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            val outKind = activeOutput?.kind ?: OutputDeviceKind.PHONE_SPEAKER
            val isExternal = outKind != OutputDeviceKind.PHONE_SPEAKER
            val outLabel = if (outKind == OutputDeviceKind.PHONE_SPEAKER) {
                "Speaker"
            } else {
                activeOutput?.name ?: "Audio"
            }
            Box(
                modifier = Modifier
                    .frostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        hazeState = null,
                        darkAlpha = 0.62f,
                        lightAlpha = 0.76f,
                        fallbackColor = if (isExternal) {
                            palette.primaryContainer.copy(alpha = if (palette.isDark) 0.82f else 0.88f)
                        } else {
                            palette.secondaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.84f)
                        }
                    )
                    .expressiveTouchReactive {
                        Haptics.tick(context, view, strong = false)
                        onOpenOutputPicker()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 158.dp)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = outputDeviceIcon(outKind),
                        contentDescription = "Audio Output",
                        tint = if (isExternal) palette.primary else palette.onSecondaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = outLabel,
                        color = if (isExternal) palette.primary else palette.onSecondaryContainer,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .frostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        hazeState = null,
                        darkAlpha = 0.56f,
                        lightAlpha = 0.72f,
                        fallbackColor = palette.secondaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.84f)
                    )
                    .expressiveTouchReactive {
                        Haptics.tick(context, view, strong = false)
                        onOpenOriginalSource()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open Original Video",
                        tint = palette.onSecondaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .frostedGlassSurface(
                    shape = RoundedCornerShape(36.dp),
                    hazeState = null,
                    darkAlpha = 0.58f,
                    lightAlpha = 0.74f,
                    fallbackColor = palette.surface.copy(alpha = if (palette.isDark) 0.68f else 0.80f)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerActionChip(
                    icon = if (song.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = "Like",
                    active = song.isLiked,
                    onClick = { onToggleLike(song) }
                )
                PlayerActionChip(
                    icon = if (song.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    label = if (downloadProgress != null) "${(downloadProgress.progress * 100).toInt()}%"
                    else if (song.isDownloaded) "Saved" else "Save",
                    active = song.isDownloaded || downloadProgress != null,
                    onClick = { onDownloadOrRemove(song) }
                )
                PlayerActionChip(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue (${queue.size})",
                    active = false,
                    onClick = onOpenQueue
                )
                PlayerActionChip(
                    icon = Icons.Rounded.Equalizer,
                    label = "EQ",
                    active = eqEnabled,
                    onClick = {
                        Haptics.tick(context, view, strong = false)
                        onOpenEqualizer()
                    }
                )
                PlayerActionChip(
                    icon = Icons.Rounded.Bedtime,
                    label = if (sleepTimerOption != null) "Timer On" else "Timer",
                    active = sleepTimerOption != null,
                    onClick = onOpenTimer
                )
                PlayerActionChip(
                    icon = Icons.Rounded.ContentCut,
                    label = "Ringtone",
                    active = false,
                    onClick = { onOpenRingtone(song) }
                )
            }
        }
    }
}

@Composable
private fun LyricsPageContent(
    song: Song,
    lyricsResult: LyricsResult?,
    isLoading: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onRetryLyrics: () -> Unit = {},
    onCloseLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val listState = rememberLazyListState()

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(url = song.thumbnailUrl, modifier = Modifier.size(48.dp), cornerRadius = 12.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = palette.textPrimary,
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subLine = if (lyricsResult != null && lyricsResult.isAvailable && lyricsResult.source.isNotBlank()) {
                    val syncTag = if (lyricsResult.syncedLines.isNotEmpty()) "Synced" else "Lyrics"
                    "${song.artist} • $syncTag (${lyricsResult.source})"
                } else {
                    song.artist
                }
                Text(
                    text = subLine,
                    color = palette.textSecondary,
                    fontFamily = SfProFontFamily,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onCloseLyrics) {
                Text("Close", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .frostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    hazeState = null,
                    darkAlpha = 0.56f,
                    lightAlpha = 0.72f,
                    fallbackColor = palette.surface.copy(alpha = if (palette.isDark) 0.68f else 0.80f)
                )
        ) {
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.primary)
                    }
                }
                lyricsResult == null || !lyricsResult.isAvailable -> {
                    RubberBandContainer(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Lyrics is not available for this song",
                                color = palette.textSecondary,
                                fontFamily = SatoshiFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = palette.primaryContainer,
                                onClick = onRetryLyrics
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Retry",
                                        tint = palette.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Retry Search",
                                        color = palette.onPrimaryContainer,
                                        fontFamily = SfProFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
                lyricsResult.syncedLines.isNotEmpty() -> {
                    val activeIdx = lyricsResult.syncedLines.indexOfLast { it.timeMs <= positionMs }
                    LaunchedEffect(activeIdx) {
                        if (activeIdx >= 0) {
                            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                        }
                    }

                    RubberBandContainer(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            itemsIndexed(lyricsResult.syncedLines) { idx, line ->
                                val isActive = idx == activeIdx
                                val lineColor by animateColorAsState(
                                    targetValue = if (isActive) palette.primary else palette.textSecondary.copy(alpha = 0.55f),
                                    animationSpec = tween(260, easing = EaseOutCubic),
                                    label = "lyricColor_$idx"
                                )
                                val lineScale by animateFloatAsState(
                                    targetValue = if (isActive) 1.04f else 0.98f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                    label = "lyricScale_$idx"
                                )
                                Text(
                                    text = line.text,
                                    color = lineColor,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = if (isActive) 21.sp else 17.sp,
                                    lineHeight = 28.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = lineScale
                                            scaleY = lineScale
                                        }
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSeek(line.timeMs) }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                else -> {
                    RubberBandContainer(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(22.dp)
                        ) {
                            Text(
                                text = lyricsResult.plainLyrics,
                                color = palette.textPrimary,
                                fontFamily = SatoshiFontFamily,
                                fontSize = 18.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .expressiveTouchReactive(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.primary else palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) palette.primary else palette.textSecondary,
            fontFamily = SfProFontFamily,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<Song>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    // Fixed uniform slot geometry eliminates asynchronous LazyColumn measurement feedback loops
    val rowHeightDp = 66.dp
    val spacingDp = 8.dp
    val stepPx = with(density) { (rowHeightDp + spacingDp).toPx() }
    val edgeThresholdPx = with(density) { 52.dp.toPx() }

    val listState = rememberLazyListState()
    val queueState = rememberUpdatedState(queue)
    val onMoveItemState = rememberUpdatedState(onMoveItem)

    // Non-mutating drag state: list never jumps underneath the user's finger mid-drag
    var dragStartIndex by remember { mutableStateOf<Int?>(null) }
    var dragTargetIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragScrollAccumY by remember { mutableFloatStateOf(0f) }

    val handleZonePx = with(density) { 54.dp.toPx() }
    val deleteZonePx = with(density) { 44.dp.toPx() }

    val dragNestedScrollBlocker = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                return if (dragStartIndex != null) Offset(0f, available.y) else Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                return if (dragStartIndex != null) available else Velocity.Zero
            }
        }
    }

    // Scroll safely near top or bottom of queue during drag without mutating item list until drop
    LaunchedEffect(dragStartIndex) {
        val activeStart = dragStartIndex ?: return@LaunchedEffect
        while (dragStartIndex == activeStart) {
            val info = listState.layoutInfo
            val anchorItem = info.visibleItemsInfo.firstOrNull { it.index == activeStart }
            if (anchorItem != null) {
                val centerY = anchorItem.offset + anchorItem.size * 0.5f + dragOffsetY
                val vTop = info.viewportStartOffset.toFloat()
                val vBot = info.viewportEndOffset.toFloat()
                val speed = when {
                    centerY < vTop + edgeThresholdPx && listState.canScrollBackward -> -13f
                    centerY > vBot - edgeThresholdPx && listState.canScrollForward -> 13f
                    else -> 0f
                }
                if (speed != 0f) {
                    val consumed = listState.dispatchRawDelta(speed)
                    if (consumed != 0f) {
                        dragScrollAccumY += consumed
                        dragOffsetY += consumed
                        val qNow = queueState.value
                        val newTarget = (activeStart + (dragOffsetY / stepPx).roundToInt())
                            .coerceIn(0, qNow.lastIndex.coerceAtLeast(0))
                        if (newTarget != dragTargetIndex) {
                            dragTargetIndex = newTarget
                        }
                    }
                }
            }
            delay(16L)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceLow.copy(alpha = 0.94f),
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Playback Queue",
                color = palette.textPrimary,
                fontFamily = SatoshiFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${queue.size} tracks • Press & hold any track or drag ≡ to reorder",
                color = palette.textSecondary,
                fontFamily = SfProFontFamily,
                fontSize = 12.5.sp
            )
            Spacer(modifier = Modifier.height(14.dp))

            RubberBandContainer(modifier = Modifier.height(380.dp).nestedScroll(dragNestedScrollBlocker)) {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = dragStartIndex == null,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(spacingDp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { idx, s -> "${s.id}_$idx" }
                    ) { idx, item ->
                        val isCurrent = idx == currentIndex
                        val dStart = dragStartIndex
                        val isDragged = dStart == idx

                        val targetSlotShift = when {
                            dStart == null -> 0
                            idx == dStart -> 0
                            dStart < dragTargetIndex && idx in (dStart + 1)..dragTargetIndex -> -1
                            dStart > dragTargetIndex && idx in dragTargetIndex until dStart -> +1
                            else -> 0
                        }

                        // Siblings smoothly spring out of the dragged row's path; snapped cleanly on drop when queue updates
                        val siblingAnim = remember(queue) { Animatable(0f) }
                        LaunchedEffect(targetSlotShift, dStart != null) {
                            if (dStart == null) {
                                siblingAnim.snapTo(0f)
                            } else {
                                siblingAnim.animateTo(
                                    targetValue = targetSlotShift * stepPx,
                                    animationSpec = spring(
                                        dampingRatio = 0.86f,
                                        stiffness = 460f
                                    )
                                )
                            }
                        }

                        val draggedScale by animateFloatAsState(
                            targetValue = if (isDragged) 1.022f else 1f,
                            animationSpec = tween(160, easing = EaseOutCubic),
                            label = "queueDragScale"
                        )

                        // Outer wrapper stays completely stationary so pointerInput coordinates NEVER fight translationY!
                        var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeightDp)
                                .zIndex(if (isDragged) 10f else 0f)
                                .onGloballyPositioned { rowCoords = it }
                                .pointerInput(idx, queue, isCurrent) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        // Let the remove button work immediately without interception
                                        if (!isCurrent && down.position.x > size.width - deleteZonePx) {
                                            return@awaitEachGesture
                                        }

                                        val touchedHandle = down.position.x <= handleZonePx
                                        var startWinY = rowCoords?.takeIf { it.isAttached }
                                            ?.localToWindow(down.position)?.y ?: down.position.y

                                        if (touchedHandle) {
                                            down.consume()
                                        } else {
                                            // Timed press-and-hold anywhere on row (~230ms), works even when finger is completely still
                                            val slopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
                                            val deadline = System.currentTimeMillis() + 230L
                                            var aborted = false
                                            while (true) {
                                                val rem = deadline - System.currentTimeMillis()
                                                if (rem <= 0L) break
                                                val ev = withTimeoutOrNull(rem) {
                                                    awaitPointerEvent(PointerEventPass.Initial)
                                                } ?: break
                                                val ch = ev.changes.firstOrNull { it.id == down.id }
                                                    ?: ev.changes.firstOrNull()
                                                if (ch == null || !ch.pressed) {
                                                    aborted = true
                                                    break
                                                }
                                                val dx = ch.position.x - down.position.x
                                                val dy = ch.position.y - down.position.y
                                                if (dx * dx + dy * dy > slopSq) {
                                                    aborted = true
                                                    break
                                                }
                                            }
                                            if (aborted) return@awaitEachGesture

                                            val curEv = currentEvent
                                            val ch = curEv.changes.firstOrNull { it.id == down.id }
                                            if (ch != null) {
                                                ch.consume()
                                                startWinY = rowCoords?.takeIf { it.isAttached }
                                                    ?.localToWindow(ch.position)?.y ?: startWinY
                                            } else {
                                                down.consume()
                                            }
                                        }

                                        Haptics.tick(context, view)
                                        dragScrollAccumY = 0f
                                        dragStartIndex = idx
                                        dragTargetIndex = idx
                                        dragOffsetY = 0f

                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                if (change == null || !change.pressed) {
                                                    change?.consume()
                                                    break
                                                }
                                                change.consume()

                                                val curWinY = rowCoords?.takeIf { it.isAttached }
                                                    ?.localToWindow(change.position)?.y ?: change.position.y
                                                val rawDelta = (curWinY - startWinY) + dragScrollAccumY

                                                val qNow = queueState.value
                                                val minOff = -(idx * stepPx)
                                                val maxOff = ((qNow.lastIndex - idx).coerceAtLeast(0) * stepPx)
                                                dragOffsetY = rawDelta.coerceIn(minOff, maxOff)

                                                val nextTarget = (idx + (dragOffsetY / stepPx).roundToInt())
                                                    .coerceIn(0, qNow.lastIndex.coerceAtLeast(0))
                                                if (nextTarget != dragTargetIndex) {
                                                    dragTargetIndex = nextTarget
                                                    Haptics.tick(context, view)
                                                }
                                            }
                                        } finally {
                                            val finalTarget = dragTargetIndex
                                            val committedStart = dragStartIndex
                                            dragStartIndex = null
                                            dragTargetIndex = -1
                                            dragOffsetY = 0f
                                            dragScrollAccumY = 0f
                                            if (committedStart != null && finalTarget in queueState.value.indices && finalTarget != committedStart) {
                                                onMoveItemState.value(committedStart, finalTarget)
                                            }
                                        }
                                    }
                                }
                        ) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = when {
                                    isDragged -> palette.surfaceHighest
                                    isCurrent -> palette.primaryContainer
                                    else -> palette.surface
                                },
                                onClick = if (dragStartIndex == null) ({ onSelectIndex(idx) }) else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isDragged) {
                                            Modifier.border(
                                                1.2.dp,
                                                palette.primary.copy(alpha = 0.65f),
                                                RoundedCornerShape(18.dp)
                                            )
                                        } else Modifier
                                    )
                                    .graphicsLayer {
                                        translationY = if (isDragged) dragOffsetY else siblingAnim.value
                                        scaleX = draggedScale
                                        scaleY = draggedScale
                                        if (isDragged) {
                                            shadowElevation = 18f
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragHandle,
                                            contentDescription = "Drag to reorder",
                                            tint = when {
                                                isDragged -> palette.primary
                                                isCurrent -> palette.onPrimaryContainer
                                                else -> palette.textMuted
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }

                                ArtworkImage(url = item.thumbnailUrl, modifier = Modifier.size(44.dp), cornerRadius = 10.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = if (isCurrent) palette.onPrimaryContainer else palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isCurrent) "Playing now • ${item.artist}" else item.artist,
                                        color = if (isCurrent) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isCurrent) {
                                    IconButton(
                                        onClick = { onRemoveIndex(idx) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = palette.textMuted, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerBottomSheet(
    activeOption: SleepTimerOption?,
    remainingMs: Long?,
    onSelect: (SleepTimerOption?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalEvergreenColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceLow.copy(alpha = 0.94f),
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sleep Timer",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Automatically pause music & close app",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp
                    )
                }
                if (activeOption != null) {
                    TextButton(onClick = { onSelect(null) }) {
                        Text("Turn Off", color = palette.danger, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (activeOption != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ExpressiveSurface(shape = RoundedCornerShape(16.dp), containerColor = palette.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = palette.onPrimaryContainer)
                        Spacer(modifier = Modifier.width(10.dp))
                        val status = remainingMs?.let { "Closes in ${formatTimerCountdown(it)}" }
                            ?: "Active: ${activeOption.label}"
                        Text(status, color = palette.onPrimaryContainer, fontFamily = SfProFontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val durationOptions = SleepTimerOption.entries.filter { it.durationMs != null }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                durationOptions.forEach { option ->
                    val selected = option == activeOption
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) palette.evergreenBrand else palette.surface)
                            .border(
                                width = 1.dp,
                                color = if (selected) palette.primary else palette.outline,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .expressiveTouchReactive { onSelect(option) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = option.label,
                            color = if (selected) Color(0xFFF0FDF4) else palette.textPrimary,
                            fontFamily = SfProFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            listOf(SleepTimerOption.END_OF_TRACK, SleepTimerOption.END_OF_PLAYLIST).forEach { mode ->
                val selected = mode == activeOption
                ExpressiveSurface(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = if (selected) palette.primaryContainer else palette.surface,
                    onClick = { onSelect(mode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (mode == SleepTimerOption.END_OF_TRACK) {
                                    "Pause music and close app when current track ends"
                                } else {
                                    "Stop playback and close app when all playlist songs finish"
                                },
                                color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimerCountdown(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniPlayerOptionsSheet(
    song: Song,
    queueSize: Int,
    activeOutput: AudioOutputOption?,
    eqEnabled: Boolean,
    sleepTimerActive: Boolean,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenDownloadModes: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenRingtone: () -> Unit,
    onShareSong: () -> Unit = {},
    onOpenOriginalSource: () -> Unit = {}
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceLow.copy(alpha = 0.94f),
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(url = song.thumbnailUrl, modifier = Modifier.size(54.dp), cornerRadius = 15.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val outKind = activeOutput?.kind ?: OutputDeviceKind.PHONE_SPEAKER
            val isExternalOut = outKind != OutputDeviceKind.PHONE_SPEAKER
            val outTitle = if (outKind == OutputDeviceKind.PHONE_SPEAKER) "Audio Output" else activeOutput?.name ?: "Audio Output"

            // Row 1: Save to Playlist • Lyrics • Audio Output
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniOptionTile(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "Playlist",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onAddToPlaylist() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lyrics",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenLyrics() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = outputDeviceIcon(outKind),
                    label = outTitle,
                    active = isExternalOut,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenAudioOutput() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 2: Like • Save • Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniOptionTile(
                    icon = if (song.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (song.isLiked) "Liked" else "Like",
                    active = song.isLiked,
                    onClick = { Haptics.tick(context, view, strong = true); onToggleLike(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = if (song.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    label = if (song.isDownloaded) "Saved" else "Save",
                    active = song.isDownloaded,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenDownloadModes() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue ($queueSize)",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenQueue() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 3: Equalizer • Timer • Ringtone
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniOptionTile(
                    icon = Icons.Rounded.Equalizer,
                    label = "Equalizer",
                    active = eqEnabled,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenEqualizer() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = Icons.Rounded.Bedtime,
                    label = if (sleepTimerActive) "Timer On" else "Timer",
                    active = sleepTimerActive,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenTimer() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = Icons.Rounded.ContentCut,
                    label = "Ringtone",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenRingtone() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 4: Share Link • Open Original Source
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniOptionTile(
                    icon = Icons.Rounded.Share,
                    label = "Share Link",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onShareSong() },
                    modifier = Modifier.weight(1f)
                )
                MiniOptionTile(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = if (song.effectiveVideoId != null) "YouTube Video" else "Original Source",
                    active = false,
                    onClick = { Haptics.tick(context, view, strong = false); onDismiss(); onOpenOriginalSource() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniOptionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (active) palette.primaryContainer else palette.surface)
            .border(
                width = if (active) 1.dp else 0.7.dp,
                color = if (active) palette.primary else palette.outline,
                shape = RoundedCornerShape(22.dp)
            )
            .expressiveTouchReactive(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.primary else palette.textPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (active) palette.onPrimaryContainer else palette.textPrimary,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class CoverEdgeParticle(
    val side: Float,        // -1f left of cover, +1f right of cover
    val yFrac: Float,       // -0.45..+0.45 along cover height
    val distanceFrac: Float,// 0..1 normalized offset from cover edge
    val radiusDp: Float,    // tiny 1.5..2.9 dp dot
    val phaseSeed: Float,
    val speedMul: Float,
    val colorSlot: Int      // 0..2 mapped to extracted cover colors
)
