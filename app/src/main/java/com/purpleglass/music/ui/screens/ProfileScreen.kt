package com.purpleglass.music.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.FavoriteArtistStat
import com.purpleglass.music.model.ProfileStatsSnapshot
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.ProfileAvatarButton
import com.purpleglass.music.ui.components.SongRowItem
import com.purpleglass.music.ui.components.formatListeningDuration
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.LocalGlassSettings
import com.purpleglass.music.ui.theme.NxtSpacing
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.ui.theme.liquidGlassAgslBackdrop
import com.purpleglass.music.ui.theme.liquidGlassBackdropSource
import com.purpleglass.music.util.Haptics

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userName: String,
    profileImagePath: String?,
    stats: ProfileStatsSnapshot,
    historySongs: List<Song>,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onBack: () -> Unit,
    onChangeName: (String) -> Unit,
    onPickProfilePicture: (Uri) -> Unit,
    onClearProfilePicture: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    var showEditNameDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickProfilePicture(uri)
        }
    }

    fun launchPhotoPicker() {
        Haptics.tick(context, view, strong = false)
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sidePad = if (isWide) 32.dp else NxtSpacing.screenMargin
        val profileAuraBackdropState = remember { LiquidGlassBackdropState() }

        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle monochrome ambient backdrop sampled lightly by every Profile glass tile (zero cycle)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassBackdropSource(profileAuraBackdropState, palette.background)
                    .drawBehind {
                        drawRect(color = palette.background)
                        val a = if (palette.isDark) 0.16f else 0.11f
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.primary.copy(alpha = a), Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.14f),
                                radius = size.maxDimension * 0.56f
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.primary.copy(alpha = a * 0.7f), Color.Transparent),
                                center = Offset(size.width * 0.84f, size.height * 0.42f),
                                radius = size.maxDimension * 0.52f
                            )
                        )
                    }
            )

            RubberBandContainer {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 22.dp,
                        bottom = bottomPadding,
                        start = sidePad,
                        end = sidePad
                    ),
                    verticalArrangement = Arrangement.spacedBy(NxtSpacing.lg)
                ) {
                // Header
                item {
                    ScrollRevealItem(itemKey = "prof_hdr", staggerIndex = 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(16.dp),
                                containerColor = palette.surface,
                                onClick = {
                                    Haptics.tick(context, view, strong = false)
                                    onBack()
                                }
                            ) {
                                Box(modifier = Modifier.padding(10.dp)) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Profile",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Identity, playback time & listening history",
                                    color = palette.textSecondary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Identity Hero Card (Avatar + Edit Name)
                item {
                    ScrollRevealItem(itemKey = "prof_hero", staggerIndex = 1) {
                        SubtleGlassTile(
                            backdropState = profileAuraBackdropState,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(modifier = Modifier.size(84.dp)) {
                                    ProfileAvatarButton(
                                        profileImagePath = profileImagePath,
                                        userName = userName,
                                        onClick = { launchPhotoPicker() },
                                        size = 84.dp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(palette.evergreenBrand)
                                            .border(2.dp, palette.surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = "Set Profile Picture",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = userName,
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ProfileActionChip(
                                            icon = Icons.Rounded.Edit,
                                            label = "Edit Name",
                                            containerColor = palette.primaryContainer,
                                            contentColor = palette.onPrimaryContainer,
                                            onClick = { showEditNameDialog = true }
                                        )
                                        ProfileActionChip(
                                            icon = Icons.Rounded.CameraAlt,
                                            label = if (profileImagePath.isNullOrBlank()) "Add Photo" else "Change Photo",
                                            containerColor = palette.surfaceHigh,
                                            contentColor = palette.textPrimary,
                                            onClick = { launchPhotoPicker() }
                                        )
                                        if (!profileImagePath.isNullOrBlank()) {
                                            ProfileActionChip(
                                                icon = Icons.Rounded.DeleteOutline,
                                                label = "Remove Photo",
                                                containerColor = palette.surfaceLow,
                                                contentColor = palette.danger,
                                                onClick = {
                                                    Haptics.tick(context, view, strong = false)
                                                    onClearProfilePicture()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Playback Time Overview (Today / 1 Day, This Month, Previous Month, All-Time)
                item {
                    ScrollRevealItem(itemKey = "prof_time_hdr", staggerIndex = 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccessTime,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Playback Time",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlaybackStatTile(
                                    title = "Today (1 Day)",
                                    value = formatListeningDuration(stats.todayMs),
                                    subtitle = stats.todayLabel,
                                    icon = Icons.Rounded.Today,
                                    highlighted = true,
                                    backdropState = profileAuraBackdropState,
                                    modifier = Modifier.weight(1f)
                                )
                                PlaybackStatTile(
                                    title = "This Month",
                                    value = formatListeningDuration(stats.thisMonthMs),
                                    subtitle = stats.thisMonthLabel,
                                    icon = Icons.Rounded.CalendarMonth,
                                    highlighted = false,
                                    backdropState = profileAuraBackdropState,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlaybackStatTile(
                                    title = "Previous Month",
                                    value = formatListeningDuration(stats.previousMonthMs),
                                    subtitle = stats.previousMonthLabel,
                                    icon = Icons.Rounded.History,
                                    highlighted = false,
                                    backdropState = profileAuraBackdropState,
                                    modifier = Modifier.weight(1f)
                                )
                                PlaybackStatTile(
                                    title = "Total Playback",
                                    value = formatListeningDuration(stats.allTimeMs),
                                    subtitle = if (stats.monthlyBreakdown.isEmpty()) "All-time" else "${stats.monthlyBreakdown.size} month(s)",
                                    icon = Icons.Rounded.Schedule,
                                    highlighted = false,
                                    backdropState = profileAuraBackdropState,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // All Months Breakdown
                item {
                    ScrollRevealItem(itemKey = "prof_months", staggerIndex = 3) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "All Months Playback",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${stats.monthlyBreakdown.size} months",
                                    color = palette.textMuted,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.sp
                                )
                            }

                            SubtleGlassTile(
                                backdropState = profileAuraBackdropState,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (stats.monthlyBreakdown.isEmpty()) {
                                    Text(
                                        text = "Start listening to music and your monthly playback history will build here automatically.",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                } else {
                                    val maxMs = stats.monthlyBreakdown.maxOf { it.durationMs }.coerceAtLeast(1L)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        stats.monthlyBreakdown.forEachIndexed { idx, month ->
                                            val frac = (month.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.03f, 1f)
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = month.label,
                                                        color = palette.textPrimary,
                                                        fontFamily = SatoshiFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 14.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (month.isCurrentMonth || month.isPreviousMonth) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(
                                                                    if (month.isCurrentMonth) palette.primaryContainer
                                                                    else palette.secondaryContainer
                                                                )
                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                        ) {
                                                            Text(
                                                                text = if (month.isCurrentMonth) "This Month" else "Previous",
                                                                color = if (month.isCurrentMonth) palette.onPrimaryContainer else palette.onSecondaryContainer,
                                                                fontFamily = SfProFontFamily,
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = formatListeningDuration(month.durationMs),
                                                        color = if (month.isCurrentMonth) palette.primary else palette.textPrimary,
                                                        fontFamily = SatoshiFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.5.sp
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.surfaceHigh)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(frac)
                                                            .fillMaxHeight()
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (month.isCurrentMonth) palette.primary
                                                                else palette.primary.copy(alpha = 0.58f)
                                                            )
                                                    )
                                                }
                                                if (idx < stats.monthlyBreakdown.lastIndex) {
                                                    HorizontalDivider(
                                                        color = palette.outline.copy(alpha = 0.18f),
                                                        thickness = 0.5.dp,
                                                        modifier = Modifier.padding(top = 4.dp)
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

                // Favorite Artists
                item {
                    ScrollRevealItem(itemKey = "prof_fav_artist", staggerIndex = 4) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Favorite Artist",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            val topArtist = stats.favoriteArtists.firstOrNull()
                            if (topArtist == null) {
                                SubtleGlassTile(
                                    backdropState = profileAuraBackdropState,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Play a few songs and your top favorite artist will appear here.",
                                        color = palette.textSecondary,
                                        fontFamily = SfProFontFamily,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                TopFavoriteArtistHeroCard(artist = topArtist, backdropState = profileAuraBackdropState)

                                val runnersUp = stats.favoriteArtists.drop(1)
                                if (runnersUp.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        itemsIndexed(runnersUp, key = { _, a -> a.artistName }) { idx, artist ->
                                            SubtleGlassTile(
                                                backdropState = profileAuraBackdropState,
                                                shape = RoundedCornerShape(20.dp),
                                                modifier = Modifier.width(142.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        ArtworkImage(
                                                            url = artist.artworkUrl,
                                                            modifier = Modifier.size(38.dp),
                                                            cornerRadius = 19.dp
                                                        )
                                                        Text(
                                                            text = "#${idx + 2}",
                                                            color = palette.primary,
                                                            fontFamily = SatoshiFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp
                                                        )
                                                    }
                                                    Text(
                                                        text = artist.artistName,
                                                        color = palette.textPrimary,
                                                        fontFamily = SatoshiFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${artist.totalPlays} plays • ${artist.uniqueTracks} songs",
                                                        color = palette.textMuted,
                                                        fontFamily = SfProFontFamily,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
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

                // Most Replayed Songs
                item {
                    ScrollRevealItem(itemKey = "prof_replay_hdr", staggerIndex = 5) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Most Replayed Songs",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${stats.mostReplayedSongs.size} tracks",
                                color = palette.textMuted,
                                fontFamily = SfProFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (stats.mostReplayedSongs.isEmpty()) {
                    item {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(22.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Songs you replay multiple times will be ranked here.",
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        stats.mostReplayedSongs,
                        key = { _, s -> "replay_${s.id}" }
                    ) { index, song ->
                        SubtleGlassTile(
                            backdropState = profileAuraBackdropState,
                            shape = RoundedCornerShape(20.dp),
                            highlighted = song.id == currentPlayingId,
                            onClick = { onPlaySong(song, stats.mostReplayedSongs) },
                            onLongClick = { onMoreSongOptions(song) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = if (index < 3) palette.primary else palette.textMuted,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.width(28.dp)
                                )
                                ArtworkImage(
                                    url = song.thumbnailUrl,
                                    modifier = Modifier.size(46.dp),
                                    cornerRadius = 12.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (song.id == currentPlayingId) palette.primary else palette.textPrimary,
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
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (song.playCount >= 2) palette.primaryContainer else palette.surfaceHigh
                                        )
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "${song.playCount}x",
                                        color = if (song.playCount >= 2) palette.onPrimaryContainer else palette.textSecondary,
                                        fontFamily = SatoshiFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Listening History
                item {
                    ScrollRevealItem(itemKey = "prof_hist_hdr", staggerIndex = 6) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Listening History",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${historySongs.size} songs",
                                color = palette.textMuted,
                                fontFamily = SfProFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (historySongs.isEmpty()) {
                    item {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(22.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Songs you listen to will appear in your history.",
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(historySongs, key = { "prof_hist_${it.id}" }) { song ->
                        SongRowItem(
                            song = song,
                            isCurrentlyPlaying = song.id == currentPlayingId,
                            downloadProgress = downloadsInProgress[song.id],
                            onClick = { onPlaySong(song, historySongs) },
                            onToggleLike = { onToggleLike(song) },
                            onMoreClick = { onMoreSongOptions(song) }
                        )
                    }
                }
            }
        }
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember(userName) { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = palette.surfaceLow,
            title = {
                Text("Edit Your Name", color = palette.textPrimary, fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text("Enter your name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            Haptics.tick(context, view, strong = false)
                            onChangeName(nameInput.trim())
                        }
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = palette.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProfileActionChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    ExpressiveSurface(
        shape = RoundedCornerShape(14.dp),
        containerColor = containerColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = contentColor,
                fontFamily = SfProFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlaybackStatTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    backdropState: LiquidGlassBackdropState,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val titleColor = if (highlighted) palette.onPrimaryContainer.copy(alpha = 0.80f) else palette.textSecondary
    val valueColor = if (highlighted) palette.onPrimaryContainer else palette.textPrimary
    val subColor = if (highlighted) palette.onPrimaryContainer.copy(alpha = 0.72f) else palette.textMuted
    val iconTint = if (highlighted) palette.onPrimaryContainer else palette.primary

    SubtleGlassTile(
        backdropState = backdropState,
        shape = RoundedCornerShape(22.dp),
        highlighted = highlighted,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    color = titleColor,
                    fontFamily = SfProFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                color = valueColor,
                fontFamily = SatoshiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subColor,
                fontFamily = SfProFontFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopFavoriteArtistHeroCard(
    artist: FavoriteArtistStat,
    backdropState: LiquidGlassBackdropState
) {
    val palette = LocalEvergreenColors.current
    SubtleGlassTile(
        backdropState = backdropState,
        shape = RoundedCornerShape(24.dp),
        highlighted = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (artist.artworkUrl.isNotBlank()) {
                ArtworkImage(
                    url = artist.artworkUrl,
                    modifier = Modifier.size(62.dp),
                    cornerRadius = 31.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "#1 FAVORITE ARTIST",
                    color = palette.onPrimaryContainer.copy(alpha = 0.78f),
                    fontFamily = SfProFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = artist.artistName,
                    color = palette.onPrimaryContainer,
                    fontFamily = SatoshiFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${artist.totalPlays} total plays • ${artist.uniqueTracks} track(s)",
                    color = palette.onPrimaryContainer.copy(alpha = 0.84f),
                    fontFamily = SfProFontFamily,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Understated, slightly Liquid Glass card surface for Profile tiles (light frost, gentle bend,
 * subtle monochrome border — NOT full heavy refraction).
 */
@Composable
private fun SubtleGlassTile(
    backdropState: LiquidGlassBackdropState,
    shape: Shape,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val useAgsl = backdropState.isSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val tintBase = if (highlighted) {
        palette.primaryContainer
    } else if (palette.isDark) {
        Color(0xFF161616)
    } else {
        Color(0xFFEEEEEE)
    }
    val tintAlpha = if (highlighted) {
        if (palette.isDark) 0.76f else 0.88f
    } else {
        (glass.tintAlpha * 1.48f).coerceIn(0.56f, 0.82f)
    }
    val borderColor = if (highlighted) {
        palette.primary.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
    } else if (palette.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color(0xFF141414).copy(alpha = 0.09f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .let { m ->
                if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    m.liquidGlassAgslBackdrop(
                        backdropState = backdropState,
                        blurDp = (glass.blurDp * 0.48f).coerceIn(3f, 14f).dp,
                        tintColor = tintBase,
                        tintAlpha = tintAlpha,
                        noiseFactor = glass.noiseFactor * 0.55f,
                        refraction = (glass.refraction * 0.22f).coerceIn(0f, 0.22f),
                        isDark = palette.isDark,
                        cornerRadiusCapDp = 26.dp,
                        blurMultiplier = 0.12f
                    )
                } else {
                    m.background(tintBase.copy(alpha = tintAlpha))
                }
            }
            .border(0.75.dp, borderColor, shape)
            .let { m ->
                if (onClick != null || onLongClick != null) {
                    m.expressiveTouchReactive(onLongClick = onLongClick, onClick = { onClick?.invoke() })
                } else m
            },
        content = content
    )
}
