package com.purpleglass.music.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.SongRowItem
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.InteractiveLiquidGlassButton
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.LocalGlassSettings
import com.purpleglass.music.ui.theme.NxtSpacing
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.liquidGlassBackdropSource
import com.purpleglass.music.util.Haptics

private sealed interface LibraryView {
    data object Root : LibraryView
    data object Liked : LibraryView
    data object Offline : LibraryView
    data object DownloadedByLink : LibraryView
    data object History : LibraryView
    data class CustomPlaylist(val playlistId: Long) : LibraryView
}

private enum class PlaylistDialogMode {
    NONE,
    CHOOSE,
    MANUAL,
    AI_GENERATE,
    IMPORT
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    likedSongs: List<Song>,
    downloadedSongs: List<Song>,
    historySongs: List<Song>,
    playlists: List<Playlist>,
    preferredLanguages: List<String> = emptyList(),
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song, Long?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    isGeneratingAiPlaylist: Boolean = false,
    onGenerateAiPlaylist: (
        name: String,
        description: String,
        songCount: Int,
        mood: String?,
        language: String?,
        onCreated: (Long) -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    isImportingPlaylist: Boolean = false,
    onImportPlaylist: (input: String, nameOverride: String?, onCreated: (Long) -> Unit) -> Unit = { _, _, _ -> },
    isDownloadingLink: Boolean = false,
    linkDownloadStatus: String = "",
    onDownloadFromLink: (String) -> Unit = {},
    onDeletePlaylist: (Long) -> Unit,
    onDownloadPlaylistOffline: (Playlist) -> Unit = {},
    onOffloadPlaylistOffline: (Playlist) -> Unit = {},
    onClearHistory: () -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val hostView = LocalView.current
    var currentView by remember { mutableStateOf<LibraryView>(LibraryView.Root) }
    var dialogMode by remember { mutableStateOf(PlaylistDialogMode.NONE) }

    BackHandler(enabled = currentView != LibraryView.Root) {
        currentView = LibraryView.Root
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sidePad = if (isWide) 32.dp else NxtSpacing.screenMargin

        AnimatedContent(
            targetState = currentView,
            transitionSpec = {
                ((fadeIn(tween(260, easing = EaseInOutCubic)) +
                    slideInHorizontally(tween(260, easing = EaseInOutCubic)) { it / 10 }) togetherWith
                    (fadeOut(tween(180, easing = EaseInOutCubic)) +
                        slideOutHorizontally(tween(180, easing = EaseInOutCubic)) { -it / 10 }))
                    .using(SizeTransform(clip = false))
            },
            label = "libraryNav"
        ) { view ->
            when (view) {
                LibraryView.Root -> {
                    val glass = LocalGlassSettings.current
                    val density = LocalDensity.current
                    val libraryListState = rememberLazyListState()
                    val libraryAuraBackdropState = remember { LiquidGlassBackdropState() }
                    val libraryScrollBackdropState = remember { LiquidGlassBackdropState() }
                    val headerScrollPx by remember {
                        derivedStateOf {
                            if (libraryListState.firstVisibleItemIndex == 0) {
                                libraryListState.firstVisibleItemScrollOffset.toFloat()
                            } else 10_000f
                        }
                    }
                    val showFloatingAdd by remember {
                        derivedStateOf { headerScrollPx < with(density) { 80.dp.toPx() } }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .liquidGlassBackdropSource(libraryScrollBackdropState, palette.background)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .liquidGlassBackdropSource(libraryAuraBackdropState, palette.background)
                                    .drawBehind {
                                        drawRect(color = palette.background)
                                        val a = if (palette.isDark) 0.14f else 0.10f
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(palette.primary.copy(alpha = a), Color.Transparent),
                                                center = Offset(size.width * 0.82f, size.height * 0.16f),
                                                radius = size.maxDimension * 0.56f
                                            )
                                        )
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(palette.primary.copy(alpha = a * 0.6f), Color.Transparent),
                                                center = Offset(size.width * 0.18f, size.height * 0.52f),
                                                radius = size.maxDimension * 0.50f
                                            )
                                        )
                                    }
                            )

                            RubberBandContainer {
                                LazyColumn(
                                    state = libraryListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = 22.dp,
                                        bottom = bottomPadding,
                                        start = sidePad,
                                        end = sidePad
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(NxtSpacing.lg)
                                ) {
                                    item {
                                        ScrollRevealItem(itemKey = "lib_hdr", staggerIndex = 0) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(end = 60.dp)
                                            ) {
                                                Text(
                                                    text = "Library",
                                                    color = palette.textPrimary,
                                                    fontFamily = SatoshiFontFamily,
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = (-0.6).sp
                                                )
                                                Text(
                                                    text = "Liked songs, history, offline downloads & playlists",
                                                    color = palette.textSecondary,
                                                    fontFamily = SfProFontFamily,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }

                                    item {
                                        ScrollRevealItem(itemKey = "lib_cards", staggerIndex = 1) {
                                            val regularDownloads = downloadedSongs.filterNot { it.id.startsWith("link:") }
                                            val linkDownloads = downloadedSongs.filter { it.id.startsWith("link:") }
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                CollectionCard(
                                                    title = "Liked Songs",
                                                    subtitle = "${likedSongs.size} saved tracks",
                                                    icon = Icons.Rounded.Favorite,
                                                    backdropState = libraryAuraBackdropState,
                                                    onOpen = { currentView = LibraryView.Liked },
                                                    onPlayAll = { if (likedSongs.isNotEmpty()) onPlayQueue(likedSongs, 0) }
                                                )
                                                CollectionCard(
                                                    title = "Listening History",
                                                    subtitle = "${historySongs.size} played tracks",
                                                    icon = Icons.Rounded.History,
                                                    backdropState = libraryAuraBackdropState,
                                                    onOpen = { currentView = LibraryView.History },
                                                    onPlayAll = { if (historySongs.isNotEmpty()) onPlayQueue(historySongs, 0) }
                                                )
                                                CollectionCard(
                                                    title = "Downloaded Songs",
                                                    subtitle = "${regularDownloads.size} offline tracks",
                                                    icon = Icons.Rounded.DownloadDone,
                                                    backdropState = libraryAuraBackdropState,
                                                    onOpen = { currentView = LibraryView.Offline },
                                                    onPlayAll = { if (regularDownloads.isNotEmpty()) onPlayQueue(regularDownloads, 0) }
                                                )
                                                CollectionCard(
                                                    title = "Downloaded by Link",
                                                    subtitle = "${linkDownloads.size} saved from video links",
                                                    icon = Icons.Rounded.Link,
                                                    backdropState = libraryAuraBackdropState,
                                                    onOpen = { currentView = LibraryView.DownloadedByLink },
                                                    onPlayAll = { if (linkDownloads.isNotEmpty()) onPlayQueue(linkDownloads, 0) }
                                                )
                                            }
                                        }
                                    }

                            item {
                                ScrollRevealItem(itemKey = "lib_pl_hdr", staggerIndex = 2) {
                                    Text(
                                        text = "Your Playlists",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (playlists.isEmpty()) {
                                item {
                                    ScrollRevealItem(itemKey = "lib_empty_pl", staggerIndex = 3) {
                                        ExpressiveSurface(
                                            shape = RoundedCornerShape(24.dp),
                                            containerColor = palette.surface,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                Haptics.tick(context, hostView)
                                                dialogMode = PlaylistDialogMode.CHOOSE
                                            }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                    contentDescription = null,
                                                    tint = palette.primary,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "No playlists yet",
                                                    color = palette.textPrimary,
                                                    fontFamily = SatoshiFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Tap to create your first playlist",
                                                    color = palette.textMuted,
                                                    fontFamily = SfProFontFamily,
                                                    fontSize = 12.5.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(playlists, key = { _, pl -> pl.id }) { idx, pl ->
                                    ScrollRevealItem(itemKey = "lib_pl_${pl.id}", staggerIndex = idx % 6) {
                                        ExpressiveSurface(
                                            shape = RoundedCornerShape(22.dp),
                                            containerColor = palette.surface,
                                            onClick = { currentView = LibraryView.CustomPlaylist(pl.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ArtworkImage(
                                                    url = pl.coverUrl,
                                                    modifier = Modifier.size(56.dp),
                                                    cornerRadius = 14.dp
                                                )
                                                Spacer(modifier = Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = pl.name,
                                                        color = palette.textPrimary,
                                                        fontFamily = SatoshiFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 16.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val offlineCount = pl.songs.count { it.isDownloaded }
                                                    Text(
                                                        text = if (offlineCount > 0) {
                                                            "${pl.songs.size} songs • $offlineCount offline"
                                                        } else {
                                                            "${pl.songs.size} songs"
                                                        },
                                                        color = palette.textSecondary,
                                                        fontFamily = SfProFontFamily,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                                if (pl.songs.isNotEmpty()) {
                                                    val offlineCount = pl.songs.count { it.isDownloaded }
                                                    val allOffline = offlineCount == pl.songs.size
                                                    val anyDownloading = pl.songs.any { downloadsInProgress.containsKey(it.id) }
                                                    if (anyDownloading) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier
                                                                .padding(horizontal = 8.dp)
                                                                .size(18.dp),
                                                            strokeWidth = 2.dp,
                                                            color = palette.primary
                                                        )
                                                    } else if (!allOffline) {
                                                        IconButton(onClick = { onDownloadPlaylistOffline(pl) }) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Download,
                                                                contentDescription = "Download playlist offline",
                                                                tint = palette.primary
                                                            )
                                                        }
                                                    } else {
                                                        IconButton(onClick = { onOffloadPlaylistOffline(pl) }) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.CloudOff,
                                                                contentDescription = "Offload playlist",
                                                                tint = palette.textSecondary
                                                            )
                                                        }
                                                    }
                                                    IconButton(onClick = { onPlayQueue(pl.songs, 0) }) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.PlayArrow,
                                                            contentDescription = "Play playlist",
                                                            tint = palette.primary
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete playlist",
                                                        tint = palette.textMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                            }
                        }

                        // Floating Interactive Liquid Glass "+" button (same expand/drag/glow as Home buttons)
                        if (showFloatingAdd) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 12.dp, end = (sidePad - 12.dp).coerceAtLeast(4.dp))
                                    .graphicsLayer {
                                        translationY = -headerScrollPx
                                        alpha = (1f - headerScrollPx / with(density) { 64.dp.toPx() }).coerceIn(0f, 1f)
                                    }
                                    .padding(12.dp)
                            ) {
                                InteractiveLiquidGlassButton(
                                    backdropState = libraryScrollBackdropState,
                                    onClick = {
                                        Haptics.tick(context, hostView)
                                        dialogMode = PlaylistDialogMode.CHOOSE
                                    },
                                    shape = CircleShape,
                                    cornerRadiusCapDp = 24.dp,
                                    refractionOverride = maxOf(glass.refraction, 0.72f),
                                    maxPullDp = 10.dp,
                                    pressScaleTarget = 1.12f,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "New Playlist",
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryView.Liked -> {
                    CollectionDetailView(
                        title = "Liked Songs",
                        subtitle = "${likedSongs.size} songs",
                        songs = likedSongs,
                        playlistId = null,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        onBack = { currentView = LibraryView.Root },
                        onPlayAll = { if (likedSongs.isNotEmpty()) onPlayQueue(likedSongs, 0) },
                        onPlayIndex = { idx -> onPlayQueue(likedSongs, idx) },
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = { song -> onMoreSongOptions(song, null) },
                        bottomPadding = bottomPadding
                    )
                }

                LibraryView.History -> {
                    CollectionDetailView(
                        title = "Listening History",
                        subtitle = "${historySongs.size} played tracks",
                        songs = historySongs,
                        playlistId = null,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        onBack = { currentView = LibraryView.Root },
                        onPlayAll = { if (historySongs.isNotEmpty()) onPlayQueue(historySongs, 0) },
                        onPlayIndex = { idx -> onPlayQueue(historySongs, idx) },
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = { song -> onMoreSongOptions(song, null) },
                        onClearAction = if (historySongs.isNotEmpty()) onClearHistory else null,
                        bottomPadding = bottomPadding
                    )
                }

                LibraryView.Offline -> {
                    val regularDownloads = downloadedSongs.filterNot { it.id.startsWith("link:") }
                    CollectionDetailView(
                        title = "Downloaded Songs",
                        subtitle = "${regularDownloads.size} offline tracks",
                        songs = regularDownloads,
                        playlistId = null,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        onBack = { currentView = LibraryView.Root },
                        onPlayAll = { if (regularDownloads.isNotEmpty()) onPlayQueue(regularDownloads, 0) },
                        onPlayIndex = { idx -> onPlayQueue(regularDownloads, idx) },
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = { song -> onMoreSongOptions(song, null) },
                        isDownloadingLink = isDownloadingLink,
                        linkDownloadStatus = linkDownloadStatus,
                        onDownloadFromLink = onDownloadFromLink,
                        bottomPadding = bottomPadding
                    )
                }

                LibraryView.DownloadedByLink -> {
                    val linkDownloads = downloadedSongs.filter { it.id.startsWith("link:") }
                    CollectionDetailView(
                        title = "Downloaded by Link",
                        subtitle = "${linkDownloads.size} extracted audio tracks",
                        songs = linkDownloads,
                        playlistId = null,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        onBack = { currentView = LibraryView.Root },
                        onPlayAll = { if (linkDownloads.isNotEmpty()) onPlayQueue(linkDownloads, 0) },
                        onPlayIndex = { idx -> onPlayQueue(linkDownloads, idx) },
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = { song -> onMoreSongOptions(song, null) },
                        isDownloadingLink = isDownloadingLink,
                        linkDownloadStatus = linkDownloadStatus,
                        onDownloadFromLink = onDownloadFromLink,
                        bottomPadding = bottomPadding
                    )
                }

                is LibraryView.CustomPlaylist -> {
                    val playlist = playlists.firstOrNull { it.id == view.playlistId }
                    if (playlist == null) {
                        currentView = LibraryView.Root
                    } else {
                        CollectionDetailView(
                            title = playlist.name,
                            subtitle = "${playlist.songs.size} songs",
                            songs = playlist.songs,
                            playlistId = playlist.id,
                            currentPlayingId = currentPlayingId,
                            downloadsInProgress = downloadsInProgress,
                            sidePad = sidePad,
                            onBack = { currentView = LibraryView.Root },
                            onPlayAll = { if (playlist.songs.isNotEmpty()) onPlayQueue(playlist.songs, 0) },
                            onPlayIndex = { idx -> onPlayQueue(playlist.songs, idx) },
                            onToggleLike = onToggleLike,
                            onMoreSongOptions = { song -> onMoreSongOptions(song, playlist.id) },
                            onDownloadPlaylistOffline = if (playlist.songs.isNotEmpty()) {
                                { onDownloadPlaylistOffline(playlist) }
                            } else null,
                            onOffloadPlaylistOffline = if (playlist.songs.any { it.isDownloaded }) {
                                { onOffloadPlaylistOffline(playlist) }
                            } else null,
                            bottomPadding = bottomPadding
                        )
                    }
                }
            }
        }
    }

    when (dialogMode) {
        PlaylistDialogMode.NONE -> Unit
        PlaylistDialogMode.CHOOSE -> {
            AlertDialog(
                onDismissRequest = { dialogMode = PlaylistDialogMode.NONE },
                containerColor = palette.surfaceLow,
                shape = RoundedCornerShape(28.dp),
                titleContentColor = palette.textPrimary,
                title = {
                    Text(
                        "New Playlist",
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = palette.surfaceHigh,
                            onClick = {
                                Haptics.tick(context, hostView)
                                dialogMode = PlaylistDialogMode.MANUAL
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = null,
                                        tint = palette.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Create Manual Playlist",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp
                                    )
                                    Text(
                                        "Start an empty playlist & pick tracks yourself",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        ExpressiveSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = palette.primaryContainer.copy(alpha = 0.45f),
                            onClick = {
                                Haptics.tick(context, hostView)
                                dialogMode = PlaylistDialogMode.AI_GENERATE
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.evergreenBrand),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Generate Playlist",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp
                                    )
                                    Text(
                                        "Pick a mood, language & vibe for a custom mix",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        ExpressiveSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = palette.surfaceHigh,
                            onClick = {
                                Haptics.tick(context, hostView)
                                dialogMode = PlaylistDialogMode.IMPORT
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileDownload,
                                        contentDescription = null,
                                        tint = palette.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Import Playlist",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp
                                    )
                                    Text(
                                        "Spotify, YouTube Music, JioSaavn, Apple Music or text",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { dialogMode = PlaylistDialogMode.NONE }) {
                        Text("Close", color = palette.textSecondary, fontFamily = SfProFontFamily)
                    }
                }
            )
        }

        PlaylistDialogMode.MANUAL -> {
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialogMode = PlaylistDialogMode.NONE },
                containerColor = palette.surfaceLow,
                titleContentColor = palette.textPrimary,
                title = { Text("Create Manual Playlist", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text("e.g. Late Night Drive", fontFamily = SfProFontFamily) },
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
                            if (name.isNotBlank()) {
                                Haptics.tick(context, hostView, strong = true)
                                onCreatePlaylist(name.trim())
                                dialogMode = PlaylistDialogMode.NONE
                            }
                        }
                    ) {
                        Text("Create", color = palette.primary, fontFamily = SfProFontFamily, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialogMode = PlaylistDialogMode.NONE }) {
                        Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                    }
                }
            )
        }

        PlaylistDialogMode.AI_GENERATE -> {
            var name by remember { mutableStateOf("") }
            var description by remember { mutableStateOf("") }
            var selectedMood by remember { mutableStateOf<String?>(null) }
            val availableLanguages = remember(preferredLanguages) {
                preferredLanguages.ifEmpty { listOf("English", "Hindi") }
            }
            var selectedLanguage by remember(availableLanguages) {
                mutableStateOf<String?>(availableLanguages.firstOrNull())
            }
            var selectedCount by remember { mutableStateOf(18) }
            val moodOptions = listOf(
                "Happy", "Sad", "Gym", "Energy", "Spark",
                "Motivation", "Peace", "Acceptance", "Romantic", "Focus",
                "Late Night", "Party"
            )

            AlertDialog(
                onDismissRequest = { if (!isGeneratingAiPlaylist) dialogMode = PlaylistDialogMode.NONE },
                containerColor = palette.surfaceLow,
                shape = RoundedCornerShape(28.dp),
                titleContentColor = palette.textPrimary,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.evergreenBrand),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.onPrimaryContainer,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Generate Playlist",
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            enabled = !isGeneratingAiPlaylist,
                            shape = RoundedCornerShape(18.dp),
                            label = {
                                Text("Playlist Name", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Medium)
                            },
                            placeholder = {
                                Text("e.g. Evening Calm", fontFamily = SfProFontFamily, color = palette.textMuted)
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary
                            ),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textSecondary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            enabled = !isGeneratingAiPlaylist,
                            shape = RoundedCornerShape(18.dp),
                            label = {
                                Text("Description", fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Medium)
                            },
                            placeholder = {
                                Text(
                                    "Describe the style, artists, or vibe…",
                                    fontFamily = SfProFontFamily,
                                    fontSize = 13.sp,
                                    color = palette.textMuted
                                )
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = SfProFontFamily,
                                color = palette.textPrimary
                            ),
                            minLines = 2,
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textSecondary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Single-select Mood section
                        Text(
                            text = "Mood (select one)",
                            color = palette.textSecondary,
                            fontFamily = SatoshiFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            moodOptions.forEach { mood ->
                                val isSelected = selectedMood == mood
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = if (isSelected) palette.primaryContainer else palette.surfaceHigh,
                                    onClick = if (!isGeneratingAiPlaylist) {
                                        {
                                            Haptics.tick(context, hostView)
                                            selectedMood = if (isSelected) null else mood
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = mood,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        fontFamily = if (isSelected) SatoshiFontFamily else SfProFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        // Language section from initial setup / settings
                        Text(
                            text = "Language",
                            color = palette.textSecondary,
                            fontFamily = SatoshiFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            availableLanguages.forEach { lang ->
                                val isSelected = selectedLanguage == lang
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = if (isSelected) palette.primaryContainer else palette.surfaceHigh,
                                    onClick = if (!isGeneratingAiPlaylist) {
                                        {
                                            Haptics.tick(context, hostView)
                                            selectedLanguage = if (isSelected) null else lang
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = lang,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        fontFamily = if (isSelected) SatoshiFontFamily else SfProFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Tracks",
                                color = palette.textSecondary,
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            listOf(12, 18, 25, 30).forEach { cnt ->
                                val active = selectedCount == cnt
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (active) palette.primaryContainer else palette.surfaceHigh,
                                    onClick = if (!isGeneratingAiPlaylist) {
                                        {
                                            Haptics.tick(context, hostView)
                                            selectedCount = cnt
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = "$cnt",
                                        color = if (active) palette.onPrimaryContainer else palette.textPrimary,
                                        fontFamily = if (active) SatoshiFontFamily else SfProFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (isGeneratingAiPlaylist) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Curating your playlist…",
                                    color = palette.primary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isGeneratingAiPlaylist && name.isNotBlank() && (description.isNotBlank() || selectedMood != null),
                        onClick = {
                            Haptics.tick(context, hostView, strong = true)
                            onGenerateAiPlaylist(
                                name.trim(),
                                description.trim(),
                                selectedCount,
                                selectedMood,
                                selectedLanguage
                            ) { createdId ->
                                dialogMode = PlaylistDialogMode.NONE
                                currentView = LibraryView.CustomPlaylist(createdId)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.evergreenBrand,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            text = if (isGeneratingAiPlaylist) "Generating…" else "Generate",
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    if (!isGeneratingAiPlaylist) {
                        TextButton(onClick = { dialogMode = PlaylistDialogMode.NONE }) {
                            Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                        }
                    }
                }
            )
        }

        PlaylistDialogMode.IMPORT -> {
            var importInput by remember { mutableStateOf("") }
            var nameOverride by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { if (!isImportingPlaylist) dialogMode = PlaylistDialogMode.NONE },
                containerColor = palette.surfaceLow,
                shape = RoundedCornerShape(28.dp),
                titleContentColor = palette.textPrimary,
                title = {
                    Text(
                        "Import Playlist",
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Paste a public playlist link from Spotify, YouTube Music, JioSaavn, Apple Music, or Amazon Music — or paste song lines (Song - Artist).",
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 12.5.sp
                        )
                        OutlinedTextField(
                            value = importInput,
                            onValueChange = { importInput = it },
                            enabled = !isImportingPlaylist,
                            shape = RoundedCornerShape(18.dp),
                            label = { Text("Link or Track List", fontFamily = SatoshiFontFamily) },
                            placeholder = { Text("https://open.spotify.com/playlist/…", fontFamily = SfProFontFamily, fontSize = 12.sp) },
                            minLines = 3,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = nameOverride,
                            onValueChange = { nameOverride = it },
                            enabled = !isImportingPlaylist,
                            shape = RoundedCornerShape(18.dp),
                            label = { Text("Custom Name (optional)", fontFamily = SatoshiFontFamily) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isImportingPlaylist) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    "Matching tracks to playable audio…",
                                    color = palette.primary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isImportingPlaylist && importInput.isNotBlank(),
                        onClick = {
                            Haptics.tick(context, hostView, strong = true)
                            onImportPlaylist(
                                importInput.trim(),
                                nameOverride.trim().takeIf { it.isNotBlank() }
                            ) { createdId ->
                                dialogMode = PlaylistDialogMode.NONE
                                currentView = LibraryView.CustomPlaylist(createdId)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.evergreenBrand,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            if (isImportingPlaylist) "Importing…" else "Import",
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    if (!isImportingPlaylist) {
                        TextButton(onClick = { dialogMode = PlaylistDialogMode.NONE }) {
                            Text("Cancel", color = palette.textSecondary, fontFamily = SfProFontFamily)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun CollectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backdropState: LiquidGlassBackdropState,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    ExpressiveSurface(
        shape = RoundedCornerShape(24.dp),
        containerColor = palette.surface,
        onClick = onOpen,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(palette.evergreenBrand)
                    .border(0.8.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
            }
            InteractiveLiquidGlassButton(
                backdropState = backdropState,
                onClick = {
                    Haptics.tick(context, view, strong = true)
                    onPlayAll()
                },
                shape = CircleShape,
                cornerRadiusCapDp = 22.dp,
                tintColorOverride = if (palette.isDark) Color(0xFF282828) else Color(0xFFE4E4E4),
                tintAlphaOverride = glass.tintAlpha.coerceIn(0.28f, 0.68f),
                refractionOverride = maxOf(glass.refraction, 0.56f),
                maxPullDp = 8.dp,
                pressScaleTarget = 1.12f,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play All",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CollectionDetailView(
    title: String,
    subtitle: String,
    songs: List<Song>,
    playlistId: Long?,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    sidePad: Dp,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit,
    onClearAction: (() -> Unit)? = null,
    onDownloadPlaylistOffline: (() -> Unit)? = null,
    onOffloadPlaylistOffline: (() -> Unit)? = null,
    isDownloadingLink: Boolean = false,
    linkDownloadStatus: String = "",
    onDownloadFromLink: ((String) -> Unit)? = null,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    val detailAuraBackdrop = remember { LiquidGlassBackdropState() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdropSource(detailAuraBackdrop, palette.background)
                .drawBehind {
                    drawRect(color = palette.background)
                    val a = if (palette.isDark) 0.14f else 0.10f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.primary.copy(alpha = a), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.12f),
                            radius = size.maxDimension * 0.50f
                        )
                    )
                }
        )

        RubberBandContainer {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 20.dp,
                    bottom = bottomPadding,
                    start = sidePad,
                    end = sidePad
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveSurface(shape = CircleShape, containerColor = palette.surface, onClick = onBack) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = palette.textPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = palette.textPrimary,
                                fontFamily = SatoshiFontFamily,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(text = subtitle, color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                        }
                        if (onClearAction != null) {
                            IconButton(onClick = onClearAction) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear History", tint = palette.danger)
                            }
                        }
                        if (songs.isNotEmpty()) {
                            InteractiveLiquidGlassButton(
                                backdropState = detailAuraBackdrop,
                                onClick = {
                                    Haptics.tick(context, view, strong = true)
                                    onPlayAll()
                                },
                                shape = CircleShape,
                                cornerRadiusCapDp = 22.dp,
                                tintColorOverride = if (palette.isDark) Color(0xFF282828) else Color(0xFFE4E4E4),
                                tintAlphaOverride = glass.tintAlpha.coerceIn(0.28f, 0.68f),
                                refractionOverride = maxOf(glass.refraction, 0.56f),
                                maxPullDp = 8.dp,
                                pressScaleTarget = 1.09f
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "Play",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

            if (onDownloadFromLink != null) {
                item(key = "link_dl_box") {
                    var pastedUrl by remember { mutableStateOf("") }
                    val clipboard = LocalClipboardManager.current
                    ExpressiveSurface(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = palette.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Extract Audio from Video Link",
                                color = palette.textPrimary,
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = pastedUrl,
                                    onValueChange = { pastedUrl = it },
                                    enabled = !isDownloadingLink,
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    textStyle = TextStyle(
                                        color = palette.textPrimary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 13.5.sp
                                    ),
                                    placeholder = {
                                        Text(
                                            "Paste YouTube, Instagram or video link…",
                                            color = palette.textMuted,
                                            fontFamily = SfProFontFamily,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = {
                                        if (pastedUrl.isNotEmpty() && !isDownloadingLink) {
                                            IconButton(onClick = { pastedUrl = "" }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Clear link",
                                                    tint = palette.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else if (!isDownloadingLink) {
                                            IconButton(onClick = {
                                                val clip = clipboard.getText()?.text?.trim().orEmpty()
                                                if (clip.isNotBlank()) pastedUrl = clip
                                            }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentPaste,
                                                    contentDescription = "Paste link",
                                                    tint = palette.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = palette.primary,
                                        unfocusedBorderColor = palette.outline,
                                        disabledBorderColor = palette.outline.copy(alpha = 0.6f),
                                        focusedContainerColor = palette.surfaceLow,
                                        unfocusedContainerColor = palette.surfaceLow,
                                        disabledContainerColor = palette.surfaceLow,
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        disabledTextColor = palette.textPrimary.copy(alpha = 0.78f),
                                        cursorColor = palette.primary,
                                        focusedPlaceholderColor = palette.textMuted,
                                        unfocusedPlaceholderColor = palette.textMuted
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                )
                                Button(
                                    enabled = !isDownloadingLink && pastedUrl.isNotBlank(),
                                    onClick = {
                                        Haptics.tick(context, view, strong = true)
                                        onDownloadFromLink(pastedUrl.trim())
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.evergreenBrand,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                    modifier = Modifier.heightIn(min = 52.dp)
                                ) {
                                    if (isDownloadingLink) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Download, contentDescription = "Download", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            if (isDownloadingLink) {
                                LinearProgressIndicator(
                                    color = palette.primary,
                                    trackColor = palette.surfaceHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                )
                                if (linkDownloadStatus.isNotBlank()) {
                                    Text(
                                        text = linkDownloadStatus,
                                        color = palette.primary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (playlistId != null && songs.isNotEmpty()) {
                item {
                    val offlineCount = songs.count { it.isDownloaded }
                    val downloadingCount = songs.count { downloadsInProgress.containsKey(it.id) }
                    val allOffline = offlineCount == songs.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!allOffline) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = palette.primaryContainer,
                                onClick = {
                                    Haptics.tick(context, view, strong = true)
                                    onDownloadPlaylistOffline?.invoke()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (downloadingCount > 0) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Downloading ($downloadingCount)...",
                                            color = palette.onPrimaryContainer,
                                            fontFamily = SatoshiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Download All Offline",
                                            color = palette.onPrimaryContainer,
                                            fontFamily = SatoshiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (onOffloadPlaylistOffline != null && offlineCount > 0) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = palette.surfaceHigh,
                                onClick = {
                                    Haptics.tick(context, view, strong = true)
                                    onOffloadPlaylistOffline()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Offload All ($offlineCount)",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (songs.isEmpty()) {
                item {
                    ExpressiveSurface(shape = RoundedCornerShape(20.dp), containerColor = palette.surface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (playlistId != null) {
                                "This playlist is empty. Tap the ⋮ menu on any song to add it here."
                            } else {
                                "No tracks here yet."
                            },
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(songs, key = { idx, s -> "${s.id}_$idx" }) { idx, song ->
                    ScrollRevealItem(itemKey = "det_${song.id}_$idx", staggerIndex = idx % 6) {
                        SongRowItem(
                            song = song,
                            isCurrentlyPlaying = song.id == currentPlayingId,
                            downloadProgress = downloadsInProgress[song.id],
                            onClick = { onPlayIndex(idx) },
                            onToggleLike = { onToggleLike(song) },
                            onMoreClick = { onMoreSongOptions(song) }
                        )
                    }
                }
            }
        }
    }
    }
}
