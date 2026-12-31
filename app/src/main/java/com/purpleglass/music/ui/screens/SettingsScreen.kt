package com.purpleglass.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.BuildConfig
import com.purpleglass.music.R
import com.purpleglass.music.data.ai.IndianMusicCatalog
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.MainViewModel
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.ProfileAvatarButton
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.IosLiquidGlassSwitch
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.NxtSpacing
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userName: String,
    profileImagePath: String?,
    isDarkMode: Boolean,
    incognitoMode: Boolean,
    crossfadeEnabled: Boolean,
    crossfadeSeconds: Int,
    backgroundPlayEnabled: Boolean = false,
    speakerKillSwitchEnabled: Boolean = false,
    glassBlurDp: Float = 15f,
    glassTintAlpha: Float = 0.60f,
    glassNoiseFactor: Float = 0.066f,
    glassRefraction: Float = 0.40f,
    preferredLanguages: List<String> = emptyList(),
    preferredArtists: List<String> = emptyList(),
    downloadQuality: DownloadQuality,
    blacklistedSongs: List<Song>,
    downloadsSizeBytes: Long,
    cacheSizeBytes: Long,
    onRefreshStats: () -> Unit,
    onChangeName: (String) -> Unit,
    onToggleDarkMode: (Boolean, Offset) -> Unit,
    onToggleIncognito: (Boolean) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onChangeCrossfadeSeconds: (Int) -> Unit,
    onToggleBackgroundPlay: (Boolean) -> Unit = {},
    onToggleSpeakerKillSwitch: (Boolean) -> Unit = {},
    onChangeGlassBlur: (Float) -> Unit = {},
    onChangeGlassTintAlpha: (Float) -> Unit = {},
    onChangeGlassNoise: (Float) -> Unit = {},
    onChangeGlassRefraction: (Float) -> Unit = {},
    onUpdateMusicTaste: (List<String>, List<String>) -> Unit = { _, _ -> },
    onSelectQuality: (DownloadQuality) -> Unit,
    eqEnabled: Boolean = false,
    eqSummary: String = "Studio presets & custom bands",
    onOpenEqualizer: () -> Unit = {},
    onUnblacklistSong: (Song) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteAllDownloads: () -> Unit,
    onClearCache: () -> Unit,
    onOpenProfile: () -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showConfirmDeleteDownloads by remember { mutableStateOf(false) }
    var showConfirmClearHistory by remember { mutableStateOf(false) }
    var showBlacklistDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showHelpFeedbackDialog by remember { mutableStateOf(false) }
    var showLanguagesDialog by remember { mutableStateOf(false) }
    var showArtistsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefreshStats() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sidePad = if (isWide) 32.dp else NxtSpacing.screenMargin

        RubberBandContainer {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = NxtSpacing.phiGap,
                    bottom = bottomPadding,
                    start = sidePad,
                    end = sidePad
                ),
                verticalArrangement = Arrangement.spacedBy(NxtSpacing.lg)
            ) {
                item {
                    ScrollRevealItem(itemKey = "set_hdr", staggerIndex = 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Settings",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.6).sp
                                )
                                Text(
                                    text = "Personalize NXT Track",
                                    color = palette.textSecondary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            ProfileAvatarButton(
                                profileImagePath = profileImagePath,
                                userName = userName,
                                onClick = onOpenProfile,
                                size = 44.dp
                            )
                        }
                    }
                }

                // Profile Name
                item {
                    ScrollRevealItem(itemKey = "set_name", staggerIndex = 1) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showEditNameDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.onPrimaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Your Name", color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 12.sp)
                                    Text(userName, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Change Name", tint = palette.primary)
                            }
                        }
                    }
                }

                // Dark Mode Toggle (ONLY "Dark Mode" text + silent haptic)
                item {
                    ScrollRevealItem(itemKey = "set_dark", staggerIndex = 2) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                        contentDescription = null,
                                        tint = palette.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Dark Mode",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                var switchCenter by remember { mutableStateOf(Offset.Zero) }
                                IosLiquidGlassSwitch(
                                    checked = isDarkMode,
                                    onCheckedChange = {
                                        onToggleDarkMode(it, switchCenter)
                                    },
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val bounds = coords.boundsInWindow()
                                        switchCenter = Offset(bounds.center.x, bounds.center.y)
                                    }
                                )
                            }
                        }
                    }
                }

                // Liquid Frosted Glass Transparency & Blur Sliders
                item {
                    ScrollRevealItem(itemKey = "set_glass_fx", staggerIndex = 2) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(palette.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = palette.onSecondaryContainer)
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Frosted Glass Effect",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp
                                        )
                                        Text(
                                            text = "Android 13 required",
                                            color = palette.textSecondary,
                                            fontFamily = SfProFontFamily,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Blur Intensity", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                                    Text("${glassBlurDp.roundToInt()} dp", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                                Slider(
                                    value = glassBlurDp,
                                    onValueChange = { onChangeGlassBlur(it) },
                                    valueRange = 0f..44f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.primary,
                                        activeTrackColor = palette.primary,
                                        inactiveTrackColor = palette.surfaceHighest
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Glass Tint / Frost", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                                    Text("${(glassTintAlpha * 100).roundToInt()}%", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                                Slider(
                                    value = glassTintAlpha,
                                    onValueChange = { onChangeGlassTintAlpha(it) },
                                    valueRange = 0.10f..0.92f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.primary,
                                        activeTrackColor = palette.primary,
                                        inactiveTrackColor = palette.surfaceHighest
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Grain / Noise", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                                    Text("${(glassNoiseFactor / 0.22f * 100f).roundToInt().coerceIn(0, 100)}%", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                                Slider(
                                    value = glassNoiseFactor,
                                    onValueChange = { onChangeGlassNoise(it) },
                                    valueRange = 0f..0.22f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.primary,
                                        activeTrackColor = palette.primary,
                                        inactiveTrackColor = palette.surfaceHighest
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Optical Refraction", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                                    Text("${(glassRefraction * 100f).roundToInt().coerceIn(0, 100)}%", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                                Slider(
                                    value = glassRefraction,
                                    onValueChange = { onChangeGlassRefraction(it) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.primary,
                                        activeTrackColor = palette.primary,
                                        inactiveTrackColor = palette.surfaceHighest
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Music Language Preference (App UI remains English)
                item {
                    ScrollRevealItem(itemKey = "set_music_langs", staggerIndex = 2) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showLanguagesDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, tint = palette.onPrimaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Music Languages",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = if (preferredLanguages.isEmpty()) {
                                            "Choose languages for recommendations (App stays English)"
                                        } else {
                                            preferredLanguages.joinToString(", ")
                                        },
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit Languages", tint = palette.primary)
                            }
                        }
                    }
                }

                // Favorite Artists Preference
                item {
                    ScrollRevealItem(itemKey = "set_music_artists", staggerIndex = 2) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showArtistsDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.onPrimaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Favorite Artists",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = if (preferredArtists.isEmpty()) {
                                            "Pick artists to personalize your feed & AI playlists"
                                        } else {
                                            preferredArtists.take(5).joinToString(", ") +
                                                if (preferredArtists.size > 5) " +${preferredArtists.size - 5}" else ""
                                        },
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit Artists", tint = palette.primary)
                            }
                        }
                    }
                }

                // Background Play Kill Switch
                item {
                    ScrollRevealItem(itemKey = "set_background_play", staggerIndex = 3) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (backgroundPlayEnabled) palette.primaryContainer else palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = if (backgroundPlayEnabled) palette.primary else palette.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Background Play",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = if (backgroundPlayEnabled) {
                                            "Keep playing even after closing from Recent apps"
                                        } else {
                                            "Plays in background, stops when closed from Recent apps"
                                        },
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                                IosLiquidGlassSwitch(
                                    checked = backgroundPlayEnabled,
                                    onCheckedChange = {
                                        onToggleBackgroundPlay(it)
                                    }
                                )
                            }
                        }
                    }
                }

                // Incognito Mode Toggle (silent haptic)
                item {
                    ScrollRevealItem(itemKey = "set_incognito", staggerIndex = 3) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_incognito),
                                        contentDescription = null,
                                        tint = palette.onSecondaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Incognito Mode",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "Pause saving listening history",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                                IosLiquidGlassSwitch(
                                    checked = incognitoMode,
                                    onCheckedChange = {
                                        onToggleIncognito(it)
                                    }
                                )
                            }
                        }
                    }
                }

                // Crossfade Toggle + 1s..8s Duration Slider
                item {
                    ScrollRevealItem(itemKey = "set_crossfade", staggerIndex = 4) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(palette.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.onSecondaryContainer)
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Crossfade",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp
                                        )
                                        Text(
                                            text = if (crossfadeEnabled) {
                                                "Smooth ${crossfadeSeconds}s transition between queued songs"
                                            } else {
                                                "Blend ending & start of consecutive tracks (1s – 10s)"
                                            },
                                            color = palette.textSecondary,
                                            fontFamily = SfProFontFamily,
                                            fontSize = 12.sp
                                        )
                                    }
                                    IosLiquidGlassSwitch(
                                        checked = crossfadeEnabled,
                                        onCheckedChange = {
                                            onToggleCrossfade(it)
                                        }
                                    )
                                }

                                AnimatedVisibility(visible = crossfadeEnabled) {
                                    var sliderValue by remember(crossfadeSeconds) {
                                        mutableFloatStateOf(crossfadeSeconds.toFloat())
                                    }
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Crossfade Duration",
                                                color = palette.textSecondary,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${sliderValue.roundToInt()} sec",
                                                color = palette.primary,
                                                fontFamily = SatoshiFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = sliderValue,
                                            onValueChange = { raw ->
                                                val rounded = raw.roundToInt().coerceIn(1, 10)
                                                if (rounded != sliderValue.roundToInt()) {
                                                    Haptics.tick(context, view, strong = false)
                                                    onChangeCrossfadeSeconds(rounded)
                                                }
                                                sliderValue = raw
                                            },
                                            onValueChangeFinished = {
                                                val finalSec = sliderValue.roundToInt().coerceIn(1, 10)
                                                sliderValue = finalSec.toFloat()
                                                onChangeCrossfadeSeconds(finalSec)
                                            },
                                            valueRange = 1f..10f,
                                            steps = 8,
                                            colors = SliderDefaults.colors(
                                                thumbColor = palette.primary,
                                                activeTrackColor = palette.primary,
                                                inactiveTrackColor = palette.surfaceHighest
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("1s", color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 11.sp)
                                            Text("5s", color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 11.sp)
                                            Text("10s", color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Studio Equalizer Card
                item {
                    ScrollRevealItem(itemKey = "set_equalizer", staggerIndex = 4) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = {
                                Haptics.tick(context, view, strong = false)
                                onOpenEqualizer()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (eqEnabled) palette.primary else palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Equalizer,
                                        contentDescription = null,
                                        tint = if (eqEnabled) palette.onPrimary else palette.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Studio Equalizer",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = if (eqEnabled) "Active • $eqSummary" else "Off • Bass, Spatial & 5-band tuning",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (eqEnabled) "ON" else "OPEN",
                                    color = if (eqEnabled) palette.primary else palette.textSecondary,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // Download & Stream Quality (silent haptic on switch)
                item {
                    ScrollRevealItem(itemKey = "set_quality", staggerIndex = 5) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = palette.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Download & Stream Quality",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                        Text(
                                            text = "Choose offline audio resolution",
                                            color = palette.textSecondary,
                                            fontFamily = SfProFontFamily,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                DownloadQuality.entries.forEach { quality ->
                                    val selected = quality == downloadQuality
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (selected) palette.primaryContainer else Color.Transparent)
                                            .border(
                                                width = if (selected) 1.dp else 0.7.dp,
                                                color = if (selected) palette.primary else palette.outline,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .expressiveTouchReactive {
                                                if (quality != downloadQuality) {
                                                    Haptics.tick(context, view, strong = true)
                                                }
                                                onSelectQuality(quality)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = quality.label,
                                                color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                                fontFamily = SatoshiFontFamily,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 14.5.sp
                                            )
                                            Text(
                                                text = quality.description,
                                                color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textSecondary,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) palette.primary else Color.Transparent)
                                                .border(1.5.dp, palette.primary, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Advanced Section: Speaker Kill Switch
                item {
                    ScrollRevealItem(itemKey = "set_adv_hdr", staggerIndex = 5) {
                        Text(
                            text = "Advanced",
                            color = palette.primary,
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                        )
                    }
                }

                item {
                    ScrollRevealItem(itemKey = "set_speaker_kill_switch", staggerIndex = 5) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (speakerKillSwitchEnabled) palette.primaryContainer else palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BluetoothAudio,
                                        contentDescription = null,
                                        tint = if (speakerKillSwitchEnabled) palette.primary else palette.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Speaker Kill Switch",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = if (speakerKillSwitchEnabled) {
                                            "Bluetooth / TWS only • Phone speaker playback blocked"
                                        } else {
                                            "Play only on connected TWS or Bluetooth devices"
                                        },
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                                IosLiquidGlassSwitch(
                                    checked = speakerKillSwitchEnabled,
                                    onCheckedChange = {
                                        onToggleSpeakerKillSwitch(it)
                                    }
                                )
                            }
                        }
                    }
                }

                // Blacklist / Blocked Music
                item {
                    ScrollRevealItem(itemKey = "set_blacklist", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showBlacklistDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.danger.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Block, contentDescription = null, tint = palette.danger)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Blacklist Music",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "${blacklistedSongs.size} blocked tracks • Tap to manage",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Clear Listening History
                item {
                    ScrollRevealItem(itemKey = "set_history", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showConfirmClearHistory = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, tint = palette.onSecondaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Clear Listening History",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "Reset played songs history",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Delete All Downloaded Songs
                item {
                    ScrollRevealItem(itemKey = "set_del_dl", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showConfirmDeleteDownloads = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.danger.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = palette.danger)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Delete All Downloaded Songs",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "Offline storage used: ${MainViewModel.formatBytes(downloadsSizeBytes)}",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Clear App Cache
                item {
                    ScrollRevealItem(itemKey = "set_cache", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = onClearCache,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = palette.onSecondaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Clear App Cache",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "Cached artwork & temp files: ${MainViewModel.formatBytes(cacheSizeBytes)}",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Help and Feedback
                item {
                    ScrollRevealItem(itemKey = "set_help", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showHelpFeedbackDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = palette.onPrimaryContainer)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Help & Feedback",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "Send feedback or report any technical problem",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Privacy Policy & Open Source
                item {
                    ScrollRevealItem(itemKey = "set_privacy", staggerIndex = 6) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = palette.surface,
                            onClick = { showPrivacyDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.primary)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Privacy Policy & Open Source",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp
                                    )
                                    Text(
                                        text = "100% private • Zero ads • Zero trackers • Free forever",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Build Version & Creator Footer
                item {
                    ScrollRevealItem(itemKey = "set_footer", staggerIndex = 6) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "NXT Track • Build ${BuildConfig.VERSION_CODE} (v${BuildConfig.VERSION_NAME})",
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Created with love in India by ESHAN",
                                color = palette.primary,
                                fontFamily = SatoshiFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        var edited by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            title = { Text("Change Your Name", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = edited,
                    onValueChange = { edited = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (edited.isNotBlank()) {
                            onChangeName(edited.trim())
                            showEditNameDialog = false
                        }
                    }
                ) {
                    Text("Save", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                }
            }
        )
    }

    if (showBlacklistDialog) {
        AlertDialog(
            onDismissRequest = { showBlacklistDialog = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Blocked & Blacklisted Music", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                if (blacklistedSongs.isEmpty()) {
                    Text(
                        text = "No blocked songs. Press and hold any song (or tap ⋮) and choose \"Block This Song\" so it never appears or plays.",
                        fontFamily = SfProFontFamily,
                        fontSize = 13.5.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(blacklistedSongs, key = { it.id }) { song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surface)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkImage(url = song.thumbnailUrl, modifier = Modifier.size(40.dp), cornerRadius = 10.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { onUnblacklistSong(song) }) {
                                    Text("Remove", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlacklistDialog = false }) {
                    Text("Done", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showConfirmClearHistory) {
        AlertDialog(
            onDismissRequest = { showConfirmClearHistory = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Clear Listening History?", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text("This will clear your recently played and listening history.", fontFamily = SfProFontFamily)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showConfirmClearHistory = false
                    }
                ) {
                    Text("Clear", color = palette.danger, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearHistory = false }) {
                    Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                }
            }
        )
    }

    if (showConfirmDeleteDownloads) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteDownloads = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Delete Offline Songs?", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This will remove all downloaded songs stored offline (${MainViewModel.formatBytes(downloadsSizeBytes)}).",
                    fontFamily = SfProFontFamily
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAllDownloads()
                        showConfirmDeleteDownloads = false
                    }
                ) {
                    Text("Delete All", color = palette.danger, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteDownloads = false }) {
                    Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                }
            }
        )
    }

    if (showLanguagesDialog) {
        var draftLangs by remember(preferredLanguages) { mutableStateOf(preferredLanguages.toSet()) }
        AlertDialog(
            onDismissRequest = { showLanguagesDialog = false },
            containerColor = palette.surfaceLow,
            shape = RoundedCornerShape(28.dp),
            titleContentColor = palette.textPrimary,
            title = {
                Text("Music Languages", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "The app interface stays in English. Select the song languages you want recommended.",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IndianMusicCatalog.LANGUAGES.forEach { lang ->
                            val selected = lang.id in draftLangs
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = if (selected) palette.primaryContainer else palette.surfaceHigh,
                                onClick = {
                                    Haptics.tick(context, view)
                                    draftLangs = if (selected) draftLangs - lang.id else draftLangs + lang.id
                                }
                            ) {
                                Text(
                                    text = "${lang.name} • ${lang.nativeLabel}",
                                    color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                    fontFamily = if (selected) SatoshiFontFamily else SfProFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Haptics.tick(context, view, strong = true)
                        onUpdateMusicTaste(draftLangs.toList(), preferredArtists)
                        showLanguagesDialog = false
                    }
                ) {
                    Text("Save", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLanguagesDialog = false }) {
                    Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                }
            }
        )
    }

    if (showArtistsDialog) {
        var draftArtists by remember(preferredArtists) { mutableStateOf(preferredArtists.toSet()) }
        var customArtist by remember { mutableStateOf("") }
        val activeLangs = preferredLanguages.ifEmpty { listOf("Hindi", "English") }
        val catalogArtists = remember(activeLangs) {
            activeLangs.flatMap { IndianMusicCatalog.ARTISTS_BY_LANGUAGE[it].orEmpty() }
                .distinctBy { it.name }
        }
        AlertDialog(
            onDismissRequest = { showArtistsDialog = false },
            containerColor = palette.surfaceLow,
            shape = RoundedCornerShape(28.dp),
            titleContentColor = palette.textPrimary,
            title = {
                Text("Favorite Artists", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customArtist,
                        onValueChange = { customArtist = it },
                        placeholder = { Text("Add any artist name…", fontFamily = SfProFontFamily, fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        trailingIcon = {
                            if (customArtist.isNotBlank()) {
                                TextButton(onClick = {
                                    draftArtists = draftArtists + customArtist.trim()
                                    customArtist = ""
                                }) {
                                    Text("Add", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.outline,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val allNames = (draftArtists + catalogArtists.map { it.name }).distinct()
                        allNames.forEach { name ->
                            val selected = name in draftArtists
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = if (selected) palette.primaryContainer else palette.surfaceHigh,
                                onClick = {
                                    Haptics.tick(context, view)
                                    draftArtists = if (selected) draftArtists - name else draftArtists + name
                                }
                            ) {
                                Text(
                                    text = name,
                                    color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                    fontFamily = if (selected) SatoshiFontFamily else SfProFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Haptics.tick(context, view, strong = true)
                        onUpdateMusicTaste(preferredLanguages, draftArtists.toList())
                        showArtistsDialog = false
                    }
                ) {
                    Text("Save", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showArtistsDialog = false }) {
                    Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                }
            }
        )
    }

    if (showHelpFeedbackDialog) {
        AlertDialog(
            onDismissRequest = { showHelpFeedbackDialog = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text("Help & Feedback", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Have feedback, feature ideas, or facing any technical issue? Reach out directly via email:",
                        fontFamily = SfProFontFamily,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                    EmailContactCard(
                        email = "sankalpa@evxstudio.in",
                        label = "Primary Contact",
                        onSendEmail = { openEmailClient(context, "sankalpa@evxstudio.in") },
                        onCopy = { copyEmail(context, "sankalpa@evxstudio.in") }
                    )
                    EmailContactCard(
                        email = "sankalpasarkar684@gmail.com",
                        label = "Support & Bug Reports",
                        onSendEmail = { openEmailClient(context, "sankalpasarkar684@gmail.com") },
                        onCopy = { copyEmail(context, "sankalpasarkar684@gmail.com") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpFeedbackDialog = false }) {
                    Text("Close", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = palette.surfaceLow,
            shape = RoundedCornerShape(28.dp),
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    "Privacy Policy & Open Source",
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "100% Safe — Zero Personal Data Access",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "NXT Track does NOT collect, upload, sell, or share any personal data. There are zero user accounts, zero analytics or telemetry SDKs, zero advertising networks, and zero background trackers. It never asks for or reads your contacts, location, call logs, SMS, photos library (unless you explicitly pick a profile picture), or camera.",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )
                    Text(
                        text = "Your name, liked songs, listening history, playlists, preferences, and downloaded files remain strictly inside your phone's local app-private storage. Turning on Incognito Mode pauses history saving completely, and you can wipe history, downloads, or cache in one tap anytime.",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )

                    Text(
                        text = "How NXT Track Actually Works",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "• Stream Discovery: Searches, artist profiles, playlists, and playable audio streams are resolved directly on your device using NewPipeExtractor (v0.27.1) from public YouTube Music endpoints — with no middleman tracking server.\n• Audio Engine & Preloading: Playback runs through AndroidX Media3 ExoPlayer (1.3.1) with a foreground MediaSessionService for lock-screen/notification controls, smart caching via SimpleCache, crossfade transitions, and real-time audio effects.\n• Local Storage & Smart Library: Playlists, liked songs, playback stats, history, and your blacklist live in an on-device Room (2.6.1) SQLite database. MP3 exports and ringtone trims are encoded right on your device using the pure-Java LAME encoder (jump3r 1.0.5).\n• Visual Engine: The monochrome Liquid Glass optics use hardware-accelerated Android AGSL RuntimeShaders (Android 13+ required) with graceful frosted blur fallbacks on older versions. Beat particles react directly to decoded PCM bass and treble energy on-device.",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )

                    Text(
                        text = "Permissions Used & Why",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "• Internet & Network State — Fetch streams, artwork, lyrics, and charts, and auto-resume after signal drops.\n• Foreground Media Service & Wake Lock — Keep music playing smoothly when minimized or with the screen off.\n• Notifications (Android 13+) — Display lock-screen and shade playback controls.\n• Bluetooth Connect — Power the Audio Output switcher and Speaker Kill Switch.\n• Vibrate — Provide subtle silent haptic feedback on toggles, tabs, and sliders.\n• Legacy Storage (Android 9 & below only) — Save exported MP3s and ringtones to Music storage.",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )

                    Text(
                        text = "Coding Language & Technical Stack",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "• Language: Kotlin 1.9.22 (JVM 17 bytecode, Coroutines & StateFlow)\n• UI Framework: Jetpack Compose (BOM 2024.05.00), Material 3 & custom AGSL shaders\n• Build System: Android Gradle Plugin 8.2.2, KSP 1.9.22-1.0.17\n• Platform Support: minSdk 26 (Android 8.0) • targetSdk / compileSdk 34 (Android 14)\n• Core Libraries: Media3 1.3.1, Room 2.6.1, OkHttp 4.12.0, Gson 2.10.1, Coil 2.6.0, Haze 0.7.3, NewPipeExtractor v0.27.1, jump3r 1.0.5\n• Fonts: Satoshi & SF Pro",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )

                    Text(
                        text = "Why NXT Track Is Free Forever",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "NXT Track is an open-source, community-transparent passion project with no proprietary cloud servers to rent, no paid AI API bills, no subscriptions, no paywalls, and no ads. Every feature runs directly on your device so it costs nothing to operate — free today and free forever. Because the source code is public, anyone can inspect exactly how every line works.",
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp
                    )

                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE} (v${BuildConfig.VERSION_NAME}) • Created with love in India by ESHAN",
                        color = palette.primary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Got It", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun EmailContactCard(
    email: String,
    label: String,
    onSendEmail: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceHigh)
            .clickable(onClick = onSendEmail)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Email, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 11.sp)
            Text(email, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy email", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

private fun openEmailClient(context: Context, email: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, "NXT Track Feedback / Issue (Build ${BuildConfig.VERSION_CODE})")
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, "No email app found. Copied address instead.", Toast.LENGTH_SHORT).show()
        copyEmail(context, email)
    }
}

private fun copyEmail(context: Context, email: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("NXT Track Email", email))
    Toast.makeText(context, "Copied $email", Toast.LENGTH_SHORT).show()
}
