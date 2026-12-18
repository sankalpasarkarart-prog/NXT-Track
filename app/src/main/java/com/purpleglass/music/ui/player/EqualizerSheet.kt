package com.purpleglass.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.audio.AudioEffectsManager
import com.purpleglass.music.audio.EqBandUi
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.util.Haptics
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    audioEffectsManager: AudioEffectsManager,
    onDismiss: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val enabled by audioEffectsManager.eqEnabled.collectAsState()
    val presetId by audioEffectsManager.presetId.collectAsState()
    val bands by audioEffectsManager.bands.collectAsState()
    val bassBoost by audioEffectsManager.bassBoost.collectAsState()
    val virtualizer by audioEffectsManager.virtualizer.collectAsState()
    val loudnessMb by audioEffectsManager.loudnessMb.collectAsState()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceLow.copy(alpha = 0.94f),
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Top Header + Reset + Master Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (enabled) palette.primary else palette.surfaceHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = if (enabled) palette.onPrimary else palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Studio Equalizer",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    val activeName = if (!enabled) {
                        "Bypassed (Original audio)"
                    } else if (presetId == "custom") {
                        "Custom EQ • Bass ${(bassBoost / 10)}% • Preamp +${(loudnessMb / 100f).roundToInt()}dB"
                    } else {
                        AudioEffectsManager.PRESETS.firstOrNull { it.id == presetId }?.let {
                            "${it.name} • ${it.subtitle}"
                        } ?: "Active"
                    }
                    Text(
                        text = activeName,
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = {
                        Haptics.tick(context, view, strong = true)
                        audioEffectsManager.resetFlat()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset Flat",
                        tint = palette.textSecondary
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        Haptics.tick(context, view, strong = true)
                        audioEffectsManager.setEnabled(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onPrimary,
                        checkedTrackColor = palette.primary,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.surfaceHighest
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Preset Pills Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (presetId == "custom") {
                    PresetPill(
                        label = "Custom",
                        selected = true,
                        onClick = {}
                    )
                }
                AudioEffectsManager.PRESETS.forEach { preset ->
                    val selected = enabled && presetId == preset.id
                    PresetPill(
                        label = preset.name,
                        selected = selected,
                        onClick = {
                            Haptics.tick(context, view, strong = true)
                            audioEffectsManager.applyPreset(preset)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Animated Frequency Response Curve Visualizer
            ExpressiveSurface(
                shape = RoundedCornerShape(24.dp),
                containerColor = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.58f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    EqCurveCanvas(
                        bands = bands,
                        enabled = enabled,
                        lineColor = palette.primary,
                        gridColor = palette.outline.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Tactile Hardware Band Faders (60Hz .. 14kHz)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        bands.forEach { band ->
                            EqVerticalBandFader(
                                band = band,
                                enabled = enabled,
                                onLevelChange = { levelMb ->
                                    audioEffectsManager.setBandLevel(band.index, levelMb)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Tone Balance Macros (Lows • Mids • Treble)
            val lowAvg = bands.take((bands.size / 2).coerceAtLeast(1)).map { it.levelMb }.average().roundToInt()
            val midVal = bands.getOrNull(bands.size / 2)?.levelMb ?: 0
            val highAvg = bands.drop((bands.size / 2) + 1).ifEmpty { bands.takeLast(1) }.map { it.levelMb }.average().roundToInt()
            val range = bands.firstOrNull()?.let { it.minMb.toFloat()..it.maxMb.toFloat() } ?: (-1500f..1500f)

            ExpressiveSurface(
                shape = RoundedCornerShape(24.dp),
                containerColor = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.6f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tone Shaping (Lows • Mids • Treble)",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    ToneMacroSlider(
                        label = "Bass / Lows",
                        valueMb = lowAvg,
                        range = range,
                        onChange = { audioEffectsManager.applyMacroTone(lowsMb = it) }
                    )
                    ToneMacroSlider(
                        label = "Vocals / Mids",
                        valueMb = midVal,
                        range = range,
                        onChange = { audioEffectsManager.applyMacroTone(midsMb = it) }
                    )
                    ToneMacroSlider(
                        label = "Treble / Highs",
                        valueMb = highAvg,
                        range = range,
                        onChange = { audioEffectsManager.applyMacroTone(highsMb = it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Hardware DSP Boosters: Bass Boost, Surround Virtualizer, Loudness Preamp
            ExpressiveSurface(
                shape = RoundedCornerShape(24.dp),
                containerColor = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.6f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Audio Engine Boosters",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    DspBoosterRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Sub-Bass Boost",
                        valueText = "${(bassBoost / 10f).roundToInt()}%",
                        value = bassBoost.toFloat(),
                        valueRange = 0f..1000f,
                        onChange = { audioEffectsManager.setBassBoost(it.roundToInt()) }
                    )
                    DspBoosterRow(
                        icon = Icons.Rounded.SurroundSound,
                        title = "Spatial Virtualizer",
                        valueText = "${(virtualizer / 10f).roundToInt()}%",
                        value = virtualizer.toFloat(),
                        valueRange = 0f..1000f,
                        onChange = { audioEffectsManager.setVirtualizer(it.roundToInt()) }
                    )
                    DspBoosterRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Preamp / Gain",
                        valueText = "+${String.format("%.1f dB", loudnessMb / 100f)}",
                        value = loudnessMb.toFloat(),
                        valueRange = 0f..1200f,
                        onChange = { audioEffectsManager.setLoudnessGain(it.roundToInt()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.surfaceHigh,
        label = "presetBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) palette.onPrimary else palette.textPrimary,
        label = "presetFg"
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (selected) 0.dp else 0.7.dp,
                color = if (selected) Color.Transparent else palette.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = SatoshiFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun EqCurveCanvas(
    bands: List<EqBandUi>,
    enabled: Boolean,
    lineColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedNorms = bands.map { band ->
        val span = (band.maxMb - band.minMb).coerceAtLeast(1).toFloat()
        val norm = ((band.levelMb - band.minMb) / span).coerceIn(0f, 1f)
        animateFloatAsState(
            targetValue = if (enabled) norm else 0.5f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "curve_${band.index}"
        ).value
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padY = 10.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)

        // Grid lines (+max, 0dB, -min)
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = padY + usableH * frac
            drawLine(
                color = if (frac == 0.5f) gridColor.copy(alpha = 0.7f) else gridColor.copy(alpha = 0.35f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (animatedNorms.size >= 2) {
            val pts = animatedNorms.mapIndexed { idx, norm ->
                val x = (idx.toFloat() / (animatedNorms.size - 1)) * w
                val y = padY + (1f - norm) * usableH
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.x + p1.x) * 0.5f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, h)
                lineTo(pts.first().x, h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.28f),
                        lineColor.copy(alpha = 0.02f)
                    )
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )
            pts.forEach { pt ->
                drawCircle(color = lineColor, radius = 4.2.dp.toPx(), center = pt)
                drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun EqVerticalBandFader(
    band: EqBandUi,
    enabled: Boolean,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val callbackState = rememberUpdatedState(onLevelChange)

    val span = (band.maxMb - band.minMb).coerceAtLeast(1).toFloat()
    val norm = ((band.levelMb - band.minMb) / span).coerceIn(0f, 1f)
    val zeroNorm = ((0 - band.minMb) / span).coerceIn(0f, 1f)

    val dbVal = (band.levelMb / 100f).roundToInt()
    val dbText = if (dbVal > 0) "+$dbVal" else "$dbVal"

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${dbText}dB",
            color = if (enabled) palette.primary else palette.textMuted,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(146.dp)
                .pointerInput(band.index, band.minMb, band.maxMb) {
                    val padY = 12.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var lastDb = Int.MIN_VALUE

                        fun pushY(y: Float) {
                            val usable = (size.height - padY * 2f).coerceAtLeast(1f)
                            val frac = (1f - ((y - padY) / usable)).coerceIn(0f, 1f)
                            val targetMb = (band.minMb + frac * span).roundToInt()
                            val curDb = targetMb / 100
                            if (curDb != lastDb) {
                                lastDb = curDb
                                Haptics.tick(context, view, strong = false)
                            }
                            callbackState.value(targetMb)
                        }

                        pushY(down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            change.consume()
                            pushY(change.position.y)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.width(24.dp).height(146.dp)) {
                val cx = size.width * 0.5f
                val padY = 12.dp.toPx()
                val usable = (size.height - padY * 2f).coerceAtLeast(1f)
                val trackW = 5.dp.toPx()

                // Track background
                drawRoundRect(
                    color = palette.surfaceHighest,
                    topLeft = Offset(cx - trackW * 0.5f, padY),
                    size = Size(trackW, usable),
                    cornerRadius = CornerRadius(trackW, trackW)
                )

                // Active fill from 0dB center line to thumb
                val zeroY = padY + (1f - zeroNorm) * usable
                val thumbY = padY + (1f - norm) * usable
                val fillTop = minOf(zeroY, thumbY)
                val fillHeight = kotlin.math.abs(zeroY - thumbY).coerceAtLeast(2f)
                drawRoundRect(
                    color = palette.primary,
                    topLeft = Offset(cx - trackW * 0.5f, fillTop),
                    size = Size(trackW, fillHeight),
                    cornerRadius = CornerRadius(trackW, trackW)
                )

                // Center 0dB tick
                drawLine(
                    color = palette.outline,
                    start = Offset(cx - 8.dp.toPx(), zeroY),
                    end = Offset(cx + 8.dp.toPx(), zeroY),
                    strokeWidth = 1.dp.toPx()
                )

                // Thumb
                drawCircle(
                    color = palette.primary,
                    radius = 9.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = band.label,
            color = palette.textSecondary,
            fontFamily = SfProFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ToneMacroSlider(
    label: String,
    valueMb: Int,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Int) -> Unit
) {
    val palette = LocalEvergreenColors.current
    val dbVal = (valueMb / 100f).roundToInt()
    val dbStr = if (dbVal > 0) "+${dbVal} dB" else "${dbVal} dB"
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontFamily = SfProFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = dbStr,
                color = palette.primary,
                fontFamily = SatoshiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
        }
        Slider(
            value = valueMb.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.surfaceHighest
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun DspBoosterRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val palette = LocalEvergreenColors.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontFamily = SfProFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                color = palette.primary,
                fontFamily = SatoshiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.surfaceHighest
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
