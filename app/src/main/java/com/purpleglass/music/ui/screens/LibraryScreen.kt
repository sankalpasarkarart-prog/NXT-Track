package com.purpleglass.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.SongRowItem
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.util.Haptics

private sealed interface LibraryView {
    data object Root : LibraryView
    data object Liked : LibraryView
    data object Offline : LibraryView
    data object History : LibraryView
    data class CustomPlaylist(val playlistId: Long) : LibraryView
}

private enum class PlaylistDialogMode {
    NONE,
    CHOOSE,
    MANUAL,
    AI_GENERATE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    likedSongs: List<Song>,
    downloadedSongs: List<Song>,
    historySongs: List<Song>,
    playlists: List<Playlist>,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onPlayQueue: (List<Song>, Int) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song, Long?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    isGeneratingAiPlaylist: Boolean = false,
    onGenerateAiPlaylist: (name: String, description: String, songCount: Int, onCreated: (Long) -> Unit) -> Unit = { _, _, _, _ -> },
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
        val sidePad = if (isWide) 28.dp else 18.dp

        AnimatedContent(
            targetState = currentView,
            transitionSpec = {
                (fadeIn(tween(260, easing = EaseInOutCubic)) +
                    slideInHorizontally(tween(260, easing = EaseInOutCubic)) { it / 10 }) togetherWith
                    (fadeOut(tween(180, easing = EaseInOutCubic)) +
                        slideOutHorizontally(tween(180, easing = EaseInOutCubic)) { -it / 10 })
            },
            label = "libraryNav"
        ) { view ->
            when (view) {
                LibraryView.Root -> {
                    RubberBandContainer {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 18.dp,
                                bottom = bottomPadding,
                                start = sidePad,
                                end = sidePad
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                ScrollRevealItem(itemKey = "lib_hdr", staggerIndex = 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 12.dp)
                                        ) {
                                            Text(
                                                text = "Library",
                                                color = palette.textPrimary,
                                                fontFamily = SatoshiFontFamily,
                                                fontSize = 29.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Liked songs, history, offline downloads & playlists",
                                                color = palette.textSecondary,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 13.sp
                                            )
                                        }

                                        ExpressiveSurface(
                                            shape = CircleShape,
                                            containerColor = palette.primaryContainer,
                                            onClick = {
                                                Haptics.tick(context, hostView)
                                                dialogMode = PlaylistDialogMode.CHOOSE
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "New Playlist",
                                                    tint = palette.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                ScrollRevealItem(itemKey = "lib_cards", staggerIndex = 1) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CollectionCard(
                                            title = "Liked Songs",
                                            subtitle = "${likedSongs.size} saved tracks",
                                            icon = Icons.Rounded.Favorite,
                                            onOpen = { currentView = LibraryView.Liked },
                                            onPlayAll = { if (likedSongs.isNotEmpty()) onPlayQueue(likedSongs, 0) }
                                        )
                                        CollectionCard(
                                            title = "Listening History",
                                            subtitle = "${historySongs.size} played tracks",
                                            icon = Icons.Rounded.History,
                                            onOpen = { currentView = LibraryView.History },
                                            onPlayAll = { if (historySongs.isNotEmpty()) onPlayQueue(historySongs, 0) }
                                        )
                                        CollectionCard(
                                            title = "Downloaded Songs",
                                            subtitle = "${downloadedSongs.size} offline tracks",
                                            icon = Icons.Rounded.DownloadDone,
                                            onOpen = { currentView = LibraryView.Offline },
                                            onPlayAll = { if (downloadedSongs.isNotEmpty()) onPlayQueue(downloadedSongs, 0) }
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
                                                    val anyDownloading = pl.songs.any { downloadsInProgress.containsKey(it.id) }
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
                    CollectionDetailView(
                        title = "Downloaded Songs",
                        subtitle = "${downloadedSongs.size} offline tracks",
                        songs = downloadedSongs,
                        playlistId = null,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        onBack = { currentView = LibraryView.Root },
                        onPlayAll = { if (downloadedSongs.isNotEmpty()) onPlayQueue(downloadedSongs, 0) },
                        onPlayIndex = { idx -> onPlayQueue(downloadedSongs, idx) },
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = { song -> onMoreSongOptions(song, null) },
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
                                        tint = Color(0xFFD6F5D7)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Generate Playlist (Local AI)",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp
                                    )
                                    Text(
                                        "Describe the mood, artists & style — 100% free on-device",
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
            var selectedCount by remember { mutableStateOf(18) }
            val promptChips = listOf(
                "Midnight rainy acoustic drive",
                "High energy gym workout beats",
                "90s romantic Hindi & Sufi",
                "Calm lo-fi focus chill",
                "Indie roadtrip good vibes"
            )

            AlertDialog(
                onDismissRequest = { if (!isGeneratingAiPlaylist) dialogMode = PlaylistDialogMode.NONE },
                containerColor = palette.surfaceLow,
                titleContentColor = palette.textPrimary,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Generate Playlist (AI)",
                            fontFamily = SatoshiFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "100% free on-device NLP & TF-IDF ranking • Zero cloud APIs",
                            color = palette.textMuted,
                            fontFamily = SfProFontFamily,
                            fontSize = 11.5.sp
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            enabled = !isGeneratingAiPlaylist,
                            label = { Text("Playlist Name", fontFamily = SfProFontFamily) },
                            placeholder = { Text("e.g. Monsoon Night Drive", fontFamily = SfProFontFamily) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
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
                            label = { Text("Playlist Description", fontFamily = SfProFontFamily) },
                            placeholder = {
                                Text(
                                    "Describe mood, languages, artists, tempo or vibe (e.g. Soft romantic Hindi & indie songs by Arijit Singh for calm night driving)",
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.5.sp
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outline,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textSecondary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Quick mood ideas",
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            promptChips.forEach { idea ->
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    containerColor = palette.surfaceHigh,
                                    onClick = if (!isGeneratingAiPlaylist) {
                                        {
                                            Haptics.tick(context, hostView)
                                            if (description.isBlank()) {
                                                description = idea
                                            } else if (!description.contains(idea, ignoreCase = true)) {
                                                description = "${description.trim()}, $idea"
                                            }
                                            if (name.isBlank()) {
                                                name = idea.split(" ").take(3).joinToString(" ")
                                            }
                                        }
                                    } else null
                                ) {
                                    Text(
                                        text = idea,
                                        color = palette.textPrimary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Tracks:",
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 12.5.sp
                            )
                            listOf(12, 18, 25).forEach { cnt ->
                                val active = selectedCount == cnt
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(10.dp),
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
                                        fontFamily = SfProFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (isGeneratingAiPlaylist) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Analyzing prompt & ranking tracks locally...",
                                    color = palette.primary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isGeneratingAiPlaylist && name.isNotBlank() && description.isNotBlank(),
                        onClick = {
                            Haptics.tick(context, hostView, strong = true)
                            onGenerateAiPlaylist(
                                name.trim(),
                                description.trim(),
                                selectedCount
                            ) { createdId ->
                                dialogMode = PlaylistDialogMode.NONE
                                currentView = LibraryView.CustomPlaylist(createdId)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isGeneratingAiPlaylist) "Generating..." else "Generate",
                            fontFamily = SfProFontFamily,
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
    }
}

@Composable
private fun CollectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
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
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.evergreenBrand),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color(0xFFD6F5D7), modifier = Modifier.size(25.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
                Text(subtitle, color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 13.sp)
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onPlayAll) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play All", tint = palette.onSecondaryContainer)
                }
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
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    RubberBandContainer {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 14.dp,
                bottom = bottomPadding,
                start = sidePad,
                end = sidePad
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpressiveSurface(shape = RoundedCornerShape(16.dp), containerColor = palette.surface, onClick = onBack) {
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
                        Button(
                            onClick = onPlayAll,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.evergreenBrand,
                                contentColor = Color(0xFFF0FDF4)
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play", fontFamily = SfProFontFamily, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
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
