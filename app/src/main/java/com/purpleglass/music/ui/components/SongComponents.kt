package com.purpleglass.music.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Size
import com.purpleglass.music.data.remote.YouTubeMusicEngine
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LiquidGlassSheetOverlay
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics
import java.io.File

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

fun formatListeningDuration(ms: Long): String {
    if (ms < 1_000L) return "0m"
    val totalSec = ms / 1_000L
    val hours = totalSec / 3_600L
    val mins = (totalSec % 3_600L) / 60L
    val secs = totalSec % 60L
    return when {
        hours > 0L -> if (mins > 0L) "${hours}h ${mins}m" else "${hours}h"
        mins > 0L -> if (secs > 0L && mins < 10L) "${mins}m ${secs}s" else "${mins}m"
        else -> "${secs}s"
    }
}

@Composable
fun ProfileAvatarButton(
    profileImagePath: String?,
    userName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val avatarFile = remember(profileImagePath) {
        profileImagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.primaryContainer)
            .border(1.3.dp, palette.primary.copy(alpha = 0.50f), CircleShape)
            .expressiveTouchReactive {
                Haptics.tick(context, view, strong = false)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (avatarFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(avatarFile)
                    .crossfade(180)
                    .scale(Scale.FILL)
                    .build(),
                contentDescription = "$userName profile",
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "$userName profile",
                tint = palette.onPrimaryContainer,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

@Composable
fun ArtworkImage(
    url: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val hdUrl = remember(url) { url?.let { YouTubeMusicEngine.upgradeArtworkUrl(it) } }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(palette.evergreenBrand, palette.surfaceHighest)
                )
            )
            .border(0.6.dp, palette.outline.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = palette.onPrimaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.size(24.dp)
        )
        if (!hdUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(hdUrl)
                    .size(Size.ORIGINAL)
                    .scale(Scale.FILL)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Material 3 Pixel-style expressive song row with touch/hover reactivity.
 */
@Composable
fun SongRowItem(
    song: Song,
    isCurrentlyPlaying: Boolean = false,
    downloadProgress: DownloadProgress? = null,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isCurrentlyPlaying) palette.secondaryContainer.copy(alpha = 0.72f)
                    else Color.Transparent
                )
                .expressiveTouchReactive(onLongClick = onMoreClick, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (song.chartRank != null) {
                Column(
                    modifier = Modifier.width(34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${song.chartRank}",
                        color = if (song.chartRank <= 3) palette.primary else palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (!song.chartMovement.isNullOrBlank()) {
                        Text(
                            text = song.chartMovement,
                            color = when (song.chartMovement) {
                                "▲", "NEW" -> palette.textPrimary
                                "▼" -> palette.textMuted
                                else -> palette.textMuted
                            },
                            fontFamily = SfProFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            ArtworkImage(
                url = song.thumbnailUrl,
                modifier = Modifier.size(54.dp),
                cornerRadius = 14.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isCurrentlyPlaying) palette.primary else palette.textPrimary,
                    fontFamily = SatoshiFontFamily,
                    fontWeight = if (isCurrentlyPlaying) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (song.isDownloaded) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Offline",
                            tint = palette.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = song.artist,
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (downloadProgress != null) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { downloadProgress.progress },
                        modifier = Modifier.size(20.dp),
                        color = palette.primary,
                        strokeWidth = 2.4.dp
                    )
                }
            }

            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (song.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (song.isLiked) palette.primary else palette.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        HorizontalDivider(
            color = palette.outline.copy(alpha = 0.25f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = if (song.chartRank != null) 114.dp else 76.dp, end = 10.dp)
        )
    }
}

@Composable
fun SongOptionsSheet(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadOrDelete: () -> Unit,
    onDownloadLocallyMp3: () -> Unit = {},
    onCreateRingtone: () -> Unit,
    onShareSong: () -> Unit = {},
    onOpenOriginalSource: () -> Unit = {},
    onHideSong: () -> Unit = {},
    onBlacklistSong: () -> Unit = {},
    extraRemoveFromPlaylistLabel: String? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    backdropOverride: LiquidGlassBackdropState? = null
) {
    val palette = LocalEvergreenColors.current

    LiquidGlassSheetOverlay(
        onDismiss = onDismiss,
        backdropOverride = backdropOverride,
        refractionScale = 0.50f,
        frostMultiplier = 1.48f,
        maxHeightDp = 590.dp,
        headerContent = {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(url = song.thumbnailUrl, modifier = Modifier.size(56.dp), cornerRadius = 16.dp)
                Spacer(modifier = Modifier.width(14.dp))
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
        }
    ) { dismissAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 16.dp)
        ) {
            SheetOptionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play Next") {
                onPlayNext()
                dismissAnimated()
            }
            SheetOptionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Queue") {
                onAddToQueue()
                dismissAnimated()
            }
            SheetOptionRow(
                if (song.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (song.isLiked) "Remove from Liked Songs" else "Save to Liked Songs"
            ) {
                onToggleLike()
                dismissAnimated()
            }
            SheetOptionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to Playlist") {
                dismissAnimated()
                onAddToPlaylist()
            }
            SheetOptionRow(
                if (song.isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.OfflinePin,
                if (song.isDownloaded) "Remove Offline Copy (In-App)" else "Download Offline (In-App)"
            ) {
                onDownloadOrDelete()
                dismissAnimated()
            }
            SheetOptionRow(Icons.Rounded.Folder, "Download Locally (Internal Storage MP3)") {
                dismissAnimated()
                onDownloadLocallyMp3()
            }
            SheetOptionRow(Icons.Rounded.ContentCut, "Set Ringtone / Trim MP3") {
                dismissAnimated()
                onCreateRingtone()
            }
            SheetOptionRow(Icons.Rounded.Share, "Share Music Link") {
                dismissAnimated()
                onShareSong()
            }
            SheetOptionRow(
                Icons.AutoMirrored.Rounded.OpenInNew,
                if (song.effectiveVideoId != null) "Open Original YouTube Video" else "Open Original Source"
            ) {
                dismissAnimated()
                onOpenOriginalSource()
            }
            SheetOptionRow(Icons.Rounded.VisibilityOff, "Hide This Track") {
                onHideSong()
                dismissAnimated()
            }
            SheetOptionRow(Icons.Rounded.Block, "Block This Song") {
                onBlacklistSong()
                dismissAnimated()
            }
            if (extraRemoveFromPlaylistLabel != null && onRemoveFromPlaylist != null) {
                SheetOptionRow(Icons.Rounded.DeleteOutline, extraRemoveFromPlaylistLabel) {
                    onRemoveFromPlaylist()
                    dismissAnimated()
                }
            }
        }
    }
}

@Composable
private fun SheetOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.22f))
            .expressiveTouchReactive(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.secondaryContainer.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = palette.onSecondaryContainer, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = palette.textPrimary,
            fontFamily = SfProFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
fun PlaylistPickerDialog(
    playlists: List<Playlist>,
    song: Song,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    backdropOverride: LiquidGlassBackdropState? = null
) {
    val palette = LocalEvergreenColors.current
    var showCreateInput by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LiquidGlassSheetOverlay(
        onDismiss = onDismiss,
        backdropOverride = backdropOverride,
        refractionScale = 0.44f,
        frostMultiplier = 1.48f,
        maxHeightDp = 460.dp,
        headerContent = {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add to Playlist",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    Text(
                        text = song.title,
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { dismissAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            AnimatedVisibility(
                visible = showCreateInput,
                enter = fadeIn(tween(220, easing = EaseInOutCubic)),
                exit = fadeOut(tween(180))
            ) {
                Column {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = {
                            Text("Playlist name", fontFamily = SfProFontFamily, color = palette.textMuted)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.outline,
                            focusedContainerColor = palette.surfaceLow.copy(alpha = 0.65f),
                            unfocusedContainerColor = palette.surfaceLow.copy(alpha = 0.55f),
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showCreateInput = false }) {
                            Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                        }
                        TextButton(
                            onClick = {
                                if (newName.isNotBlank()) {
                                    onCreateNewPlaylist(newName.trim())
                                    dismissAnimated()
                                }
                            }
                        ) {
                            Text("Create & Add", color = palette.primary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (!showCreateInput) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.primaryContainer.copy(alpha = 0.88f))
                        .clickable { showCreateInput = true }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.onPrimaryContainer)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Create New Playlist",
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            LazyColumn(modifier = Modifier.height(220.dp)) {
                items(playlists, key = { it.id }) { pl ->
                    val alreadyIn = pl.songs.any { it.id == song.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectPlaylist(pl)
                                dismissAnimated()
                            }
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Medium)
                            Text("${pl.songs.size} tracks", color = palette.textMuted, fontFamily = SfProFontFamily, fontSize = 12.sp)
                        }
                        if (alreadyIn) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Added",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadModeSheet(
    song: Song,
    onDismiss: () -> Unit,
    onDownloadOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
    onDownloadLocallyMp3: () -> Unit,
    backdropOverride: LiquidGlassBackdropState? = null
) {
    val palette = LocalEvergreenColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current

    LiquidGlassSheetOverlay(
        onDismiss = onDismiss,
        backdropOverride = backdropOverride,
        refractionScale = 0.44f,
        frostMultiplier = 1.48f,
        maxHeightDp = 360.dp,
        headerContent = {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(url = song.thumbnailUrl, modifier = Modifier.size(54.dp), cornerRadius = 15.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Save Track",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "${song.title} • ${song.artist}",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { dismissAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 20.dp)
        ) {
            // Option 1: In-app offline vault
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceHigh.copy(alpha = 0.72f))
                    .expressiveTouchReactive {
                        com.purpleglass.music.util.Haptics.tick(context, view, strong = true)
                        if (song.isDownloaded) onRemoveOffline() else onDownloadOffline()
                        dismissAnimated()
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (song.isDownloaded) palette.surfaceHighest else palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (song.isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.OfflinePin,
                        contentDescription = null,
                        tint = if (song.isDownloaded) palette.textPrimary else palette.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (song.isDownloaded) "Remove Offline Copy" else "Download Offline",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    )
                    Text(
                        text = if (song.isDownloaded) {
                            "Saved inside NXT Track • Tap to free offline storage"
                        } else {
                            "Saves inside NXT Track app only for offline listening"
                        },
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option 2: Download Locally as MP3 into Internal Storage/Music/NXT Track
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.primaryContainer.copy(alpha = 0.76f))
                    .border(0.8.dp, palette.primary.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                    .expressiveTouchReactive {
                        com.purpleglass.music.util.Haptics.tick(context, view, strong = true)
                        onDownloadLocallyMp3()
                        dismissAnimated()
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = palette.onPrimary
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Download Locally (MP3)",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    )
                    Text(
                        text = "Exports .mp3 file directly to Internal Storage/Music/NXT Track",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
