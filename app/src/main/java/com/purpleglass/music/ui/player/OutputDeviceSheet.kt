package com.purpleglass.music.ui.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.purpleglass.music.audio.AudioOutputManager
import com.purpleglass.music.audio.AudioOutputOption
import com.purpleglass.music.audio.OutputDeviceKind
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LiquidGlassSheetOverlay
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics
import kotlin.math.roundToInt

fun outputDeviceIcon(kind: OutputDeviceKind): ImageVector {
    return when (kind) {
        OutputDeviceKind.BLUETOOTH_HEADPHONES,
        OutputDeviceKind.WIRED_HEADPHONES -> Icons.Rounded.Headphones
        OutputDeviceKind.BLUETOOTH_SPEAKER -> Icons.Rounded.BluetoothAudio
        OutputDeviceKind.PHONE_SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
    }
}

@Composable
fun OutputDeviceSheet(
    audioOutputManager: AudioOutputManager,
    speakerKillSwitchEnabled: Boolean = false,
    onKillSwitchBlocked: () -> Unit = {},
    onDismiss: () -> Unit,
    backdropOverride: LiquidGlassBackdropState? = null
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val outputs by audioOutputManager.outputs.collectAsState()
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumeLevel by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume))
    }
    var sliderFloat by remember { mutableFloatStateOf(volumeLevel.toFloat()) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val updated = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
                volumeLevel = updated
                sliderFloat = updated.toFloat()
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        audioOutputManager.refreshDevices()
        val updated = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        volumeLevel = updated
        sliderFloat = updated.toFloat()
    }

    LiquidGlassSheetOverlay(
        onDismiss = onDismiss,
        backdropOverride = backdropOverride,
        refractionScale = 0.52f,
        frostMultiplier = 1.42f,
        maxHeightDp = 520.dp,
        headerContent = {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Output & Volume",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    Text(
                        text = "Control media volume or switch connected output devices",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = {
                        Haptics.tick(context, view, strong = false)
                        audioOutputManager.refreshDevices()
                    }
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = palette.textSecondary)
                }
            }
        }
    ) { dismissAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Playback Volume Control Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.surface.copy(alpha = if (palette.isDark) 0.56f else 0.64f))
                    .border(0.7.dp, palette.outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val volPct = ((sliderFloat / maxVolume.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (volPct == 0) {
                            Icons.AutoMirrored.Rounded.VolumeMute
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Volume",
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Media Volume",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$volPct%",
                        color = palette.primary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Slider(
                    value = sliderFloat.coerceIn(0f, maxVolume.toFloat()),
                    onValueChange = { raw ->
                        sliderFloat = raw
                        val step = raw.roundToInt().coerceIn(0, maxVolume)
                        if (step != volumeLevel) {
                            volumeLevel = step
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                            Haptics.tick(context, view, strong = false)
                        }
                    },
                    valueRange = 0f..maxVolume.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = palette.surfaceHighest
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            outputs.forEach { option: AudioOutputOption ->
                val isBluetooth = option.kind == OutputDeviceKind.BLUETOOTH_HEADPHONES ||
                    option.kind == OutputDeviceKind.BLUETOOTH_SPEAKER
                val blockedByKillSwitch = speakerKillSwitchEnabled && !isBluetooth
                val selected = option.isActive && !blockedByKillSwitch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) palette.primaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.78f)
                            else palette.surface.copy(alpha = if (palette.isDark) 0.54f else 0.62f)
                        )
                        .border(
                            width = if (selected) 1.dp else 0.7.dp,
                            color = if (selected) palette.primary else palette.outline.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .expressiveTouchReactive {
                            Haptics.tick(context, view, strong = true)
                            if (blockedByKillSwitch) {
                                dismissAnimated()
                                onKillSwitchBlocked()
                            } else {
                                audioOutputManager.selectOutput(option)
                                dismissAnimated()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.primary else palette.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = outputDeviceIcon(option.kind),
                            contentDescription = null,
                            tint = if (selected) palette.onPrimary else palette.onSecondaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.name,
                            color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                blockedByKillSwitch -> "Blocked by Speaker Kill Switch"
                                selected -> "Playing here • ${option.subtitle}"
                                else -> option.subtitle
                            },
                            color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
