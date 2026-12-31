package com.purpleglass.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.RingtoneUiState
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LiquidGlassSheetOverlay
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sin

@Composable
fun RingtoneTrimmerSheet(
    state: RingtoneUiState,
    knownDurationMs: Long = 0L,
    onDismiss: () -> Unit,
    onPreviewSegment: (Song, Long) -> Unit,
    onSaveRingtone: (Song, Long, Long) -> Unit,
    onDownloadClipAsMp3: (Song, Long, Long) -> Unit,
    backdropOverride: LiquidGlassBackdropState? = null
) {
    val song = state.song ?: return
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val totalDurationMs = maxOf(song.durationMs, knownDurationMs).coerceAtLeast(5_000L)
    val minGapMs = 1_000L.coerceAtMost(totalDurationMs)

    var startMs by remember(song.id) { mutableLongStateOf(0L) }
    var endMs by remember(song.id) { mutableLongStateOf(minOf(30_000L, totalDurationMs)) }

    LaunchedEffect(song.id, totalDurationMs) {
        startMs = 0L
        endMs = minOf(30_000L, totalDurationMs)
    }

    LiquidGlassSheetOverlay(
        onDismiss = onDismiss,
        backdropOverride = backdropOverride,
        refractionScale = 0.44f,
        frostMultiplier = 1.48f,
        maxHeightDp = 620.dp
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = palette.onPrimaryContainer)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Trimmer & MP3 Saver",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    Text(
                        text = "Pick any clip length or Full Song, then save as Ringtone or local MP3",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .padding(10.dp),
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
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} • ${formatTimeMs(totalDurationMs)}",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val selectedDurationSec = ((endMs - startMs) / 1000L).coerceAtLeast(1L)
            val isFullSong = startMs <= 500L && endMs >= totalDurationMs - 500L

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Start: ${formatTimeMs(startMs)}",
                    color = palette.primary,
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                AnimatedContent(
                    targetState = if (isFullSong) "Full Song (${selectedDurationSec}s)" else "${selectedDurationSec}s clip",
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "trimBadge"
                ) { badge ->
                    Text(
                        text = badge,
                        color = palette.onSecondaryContainer,
                        fontFamily = SfProFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.secondaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "End: ${formatTimeMs(endMs)}",
                    color = palette.primary,
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Custom Dual-Thumb Animated & Haptic Trimmer Slider (NO 45s cap, both handles drag cleanly)
            ExpressiveDualRangeTrimmer(
                totalDurationMs = totalDurationMs,
                startMs = startMs,
                endMs = endMs,
                minGapMs = minGapMs,
                enabled = !state.isProcessing,
                onRangeChanged = { newStart, newEnd ->
                    startMs = newStart
                    endMs = newEnd
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick duration & Full Song presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val applyPreset: (Long) -> Unit = { targetLen ->
                    Haptics.tick(context, view, strong = true)
                    if (targetLen >= totalDurationMs) {
                        startMs = 0L
                        endMs = totalDurationMs
                    } else {
                        val s = startMs.coerceIn(0L, (totalDurationMs - minGapMs).coerceAtLeast(0L))
                        val e = (s + targetLen).coerceAtMost(totalDurationMs)
                        startMs = if (e - targetLen < 0L) 0L else (e - targetLen)
                        endMs = e
                    }
                }
                TrimPresetChip(
                    label = "30s",
                    selected = !isFullSong && abs((endMs - startMs) - 30_000L) <= 1_000L,
                    onClick = { applyPreset(30_000L) },
                    modifier = Modifier.weight(1f)
                )
                TrimPresetChip(
                    label = "60s",
                    selected = !isFullSong && totalDurationMs >= 60_000L && abs((endMs - startMs) - 60_000L) <= 1_000L,
                    onClick = { applyPreset(60_000L) },
                    modifier = Modifier.weight(1f)
                )
                TrimPresetChip(
                    label = "Full Song",
                    selected = isFullSong,
                    onClick = { applyPreset(totalDurationMs) },
                    modifier = Modifier.weight(1.25f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (state.isProcessing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.primaryContainer)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = state.statusText.ifBlank { "Processing audio..." },
                        color = palette.onPrimaryContainer,
                        fontFamily = SfProFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "You can safely minimize or swipe down — download continues in background.",
                    color = palette.textSecondary,
                    fontFamily = SfProFontFamily,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            state.errorText?.let { err ->
                Text(
                    text = err,
                    color = if (palette.isDark) Color(0xFFFF8A80) else Color(0xFFC62828),
                    fontFamily = SfProFontFamily,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            state.result?.let { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.secondaryContainer)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (res.isRingtone) "Saved Ringtone (MP3)" else "Downloaded MP3 Locally",
                            color = palette.textPrimary,
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = res.savedLocation,
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        Haptics.tick(context, view, strong = false)
                        onPreviewSegment(song, startMs)
                    },
                    enabled = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        Haptics.tick(context, view, strong = true)
                        onSaveRingtone(song, startMs, endMs)
                    },
                    enabled = !state.isProcessing,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.secondaryContainer,
                        contentColor = palette.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Set Ringtone", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    Haptics.tick(context, view, strong = true)
                    onDownloadClipAsMp3(song, startMs, endMs)
                },
                enabled = !state.isProcessing,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFullSong) "Download Full Song Locally (MP3)" else "Download Trimmed Clip Locally (MP3)",
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                )
            }
        }
    }
}

@Composable
private fun TrimPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.primaryContainer else palette.surface)
            .border(
                width = if (selected) 1.dp else 0.7.dp,
                color = if (selected) palette.primary else palette.outline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
            fontFamily = SatoshiFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.5.sp,
            maxLines = 1
        )
    }
}

/**
 * Custom responsive dual-handle waveform trimmer slider.
 * Fixes end-thumb stickiness by separating touch tracking cleanly with rememberUpdatedState
 * and independent bounds, adding smooth spring thumb zoom and haptic ticks on second transitions.
 */
@Composable
private fun ExpressiveDualRangeTrimmer(
    totalDurationMs: Long,
    startMs: Long,
    endMs: Long,
    minGapMs: Long,
    enabled: Boolean,
    onRangeChanged: (Long, Long) -> Unit
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val currentStartState = rememberUpdatedState(startMs)
    val currentEndState = rememberUpdatedState(endMs)
    val currentCallback = rememberUpdatedState(onRangeChanged)

    // -1 = none, 0 = start handle, 1 = end handle
    var activeHandle by remember { mutableIntStateOf(-1) }

    val startThumbScale by animateFloatAsState(
        targetValue = if (activeHandle == 0) 1.28f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "startScale"
    )
    val endThumbScale by animateFloatAsState(
        targetValue = if (activeHandle == 1) 1.28f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "endScale"
    )

    val startFraction = (startMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    val endFraction = (endMs.toFloat() / totalDurationMs.toFloat()).coerceIn(startFraction, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .border(0.7.dp, palette.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .pointerInput(totalDurationMs, minGapMs, enabled) {
                if (!enabled) return@pointerInput
                val horizontalPadPx = 18.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val trackWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)
                    val touchX = down.position.x

                    val curStart = currentStartState.value
                    val curEnd = currentEndState.value
                    val startX = horizontalPadPx + (curStart.toFloat() / totalDurationMs) * trackWidth
                    val endX = horizontalPadPx + (curEnd.toFloat() / totalDurationMs) * trackWidth

                    val distStart = abs(touchX - startX)
                    val distEnd = abs(touchX - endX)

                    // Pick whichever handle is closer; if stacked close together, prefer end when tapping right of midpoint
                    val pickedHandle = when {
                        abs(distStart - distEnd) < 6f -> if (touchX >= (startX + endX) * 0.5f) 1 else 0
                        distEnd < distStart -> 1
                        else -> 0
                    }

                    activeHandle = pickedHandle
                    Haptics.tick(context, view, strong = true)
                    down.consume()

                    var lastHapticSec = ((if (pickedHandle == 0) curStart else curEnd) / 1000L)

                    fun updateFromX(x: Float) {
                        val frac = ((x - horizontalPadPx) / trackWidth).coerceIn(0f, 1f)
                        val targetMs = (frac * totalDurationMs).roundToLong()
                        val sNow = currentStartState.value
                        val eNow = currentEndState.value
                        if (pickedHandle == 0) {
                            val clampedStart = targetMs.coerceIn(0L, (eNow - minGapMs).coerceAtLeast(0L))
                            val sec = clampedStart / 1000L
                            if (sec != lastHapticSec) {
                                lastHapticSec = sec
                                Haptics.tick(context, view, strong = false)
                            }
                            currentCallback.value(clampedStart, eNow)
                        } else {
                            val clampedEnd = targetMs.coerceIn((sNow + minGapMs).coerceAtMost(totalDurationMs), totalDurationMs)
                            val sec = clampedEnd / 1000L
                            if (sec != lastHapticSec) {
                                lastHapticSec = sec
                                Haptics.tick(context, view, strong = false)
                            }
                            currentCallback.value(sNow, clampedEnd)
                        }
                    }

                    updateFromX(touchX)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                        updateFromX(change.position.x)
                    }
                    activeHandle = -1
                    Haptics.tick(context, view, strong = false)
                }
            }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
            val w = size.width
            val h = size.height
            val cy = h * 0.5f
            val sX = startFraction * w
            val eX = endFraction * w

            // Decorative deterministic audio waveform bars
            val barCount = 44
            val step = w / barCount
            for (i in 0 until barCount) {
                val barX = i * step + step * 0.5f
                val frac = barX / w
                val inSelection = frac in startFraction..endFraction
                val amp = (0.28f + 0.65f * abs(sin(i * 0.63f + 0.9f))).coerceIn(0.22f, 0.92f)
                val barH = h * 0.62f * amp
                drawRoundRect(
                    color = if (inSelection) palette.primary.copy(alpha = 0.72f) else palette.textMuted.copy(alpha = 0.25f),
                    topLeft = Offset(barX - 1.6.dp.toPx(), cy - barH * 0.5f),
                    size = Size(3.2.dp.toPx(), barH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Highlighted selection span bar
            drawRoundRect(
                color = palette.primaryContainer.copy(alpha = 0.24f),
                topLeft = Offset(sX, 2.dp.toPx()),
                size = Size((eX - sX).coerceAtLeast(2f), h - 4.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            // Start & End Animated Handles
            fun drawHandle(x: Float, scale: Float, active: Boolean) {
                val radius = 10.dp.toPx() * scale
                if (active) {
                    drawCircle(
                        color = palette.primary.copy(alpha = 0.24f),
                        radius = radius * 1.65f,
                        center = Offset(x, cy)
                    )
                }
                drawLine(
                    color = palette.primary,
                    start = Offset(x, 2.dp.toPx()),
                    end = Offset(x, h - 2.dp.toPx()),
                    strokeWidth = (2.5.dp.toPx() * scale)
                )
                drawCircle(
                    color = palette.primary,
                    radius = radius,
                    center = Offset(x, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = radius * 0.42f,
                    center = Offset(x, cy)
                )
            }

            drawHandle(sX, startThumbScale, activeHandle == 0)
            drawHandle(eX, endThumbScale, activeHandle == 1)
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format("%d:%02d", mins, secs)
}
