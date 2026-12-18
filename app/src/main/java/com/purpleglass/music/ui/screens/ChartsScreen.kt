package com.purpleglass.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.model.ChartRegion
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.SongRowItem
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive

@Composable
fun ChartsScreen(
    chartRegion: ChartRegion,
    chartSongs: List<Song>,
    isLoading: Boolean,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onSelectRegion: (ChartRegion) -> Unit,
    onRefresh: (ChartRegion) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sidePad = if (isWide) 28.dp else 18.dp

        RubberBandContainer {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 18.dp,
                    bottom = bottomPadding,
                    start = sidePad,
                    end = sidePad
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ScrollRevealItem(itemKey = "charts_hdr", staggerIndex = 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Charts",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontSize = 29.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Spotify Global & India Top 50",
                                    color = palette.textSecondary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 13.sp
                                )
                            }
                            ExpressiveSurface(
                                shape = RoundedCornerShape(16.dp),
                                containerColor = palette.surface,
                                onClick = { onRefresh(chartRegion) }
                            ) {
                                Box(modifier = Modifier.padding(11.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh Charts",
                                        tint = palette.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Material 3 Expressive Segmented Button Group
                item {
                    ScrollRevealItem(itemKey = "charts_seg", staggerIndex = 1) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(26.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            ) {
                                ChartRegion.entries.forEach { region ->
                                    val selected = region == chartRegion
                                    val bgColor by animateColorAsState(
                                        targetValue = if (selected) palette.evergreenBrand else Color.Transparent,
                                        animationSpec = tween(220),
                                        label = "segBg"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(bgColor)
                                            .expressiveTouchReactive { onSelectRegion(region) }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (region == ChartRegion.GLOBAL) "Global Top 50" else "India Top 50",
                                            color = if (selected) Color(0xFFF0FDF4) else palette.textSecondary,
                                            fontFamily = if (selected) SatoshiFontFamily else SfProFontFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading && chartSongs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.primary)
                        }
                    }
                } else if (chartSongs.isEmpty()) {
                    item {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Could not load chart right now. Tap refresh above.",
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    // #1 Evergreen Spotlight Card
                    val topTrack = chartSongs.first()
                    item(key = "hero_${chartRegion.name}") {
                        ScrollRevealItem(itemKey = "hero_${chartRegion.name}", staggerIndex = 2) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(26.dp),
                                containerColor = palette.primaryContainer,
                                onClick = { onPlaySong(topTrack, chartSongs) },
                                onLongClick = { onMoreSongOptions(topTrack) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        url = topTrack.thumbnailUrl,
                                        modifier = Modifier.size(84.dp),
                                        cornerRadius = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "#1 IN ${chartRegion.label.uppercase()}",
                                            color = palette.onPrimaryContainer.copy(alpha = 0.85f),
                                            fontFamily = SfProFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 1.2.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = topTrack.title,
                                            color = palette.onPrimaryContainer,
                                            fontFamily = SatoshiFontFamily,
                                            fontSize = 18.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = topTrack.artist,
                                            color = palette.onPrimaryContainer.copy(alpha = 0.8f),
                                            fontFamily = SfProFontFamily,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(palette.onPrimaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play #1",
                                            tint = palette.primaryContainer,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scroll-triggered reveal for every track in the chart
                    itemsIndexed(chartSongs.drop(1), key = { _, s -> "${chartRegion.name}_${s.id}" }) { idx, song ->
                        ScrollRevealItem(
                            itemKey = "${chartRegion.name}_${song.id}",
                            staggerIndex = idx % 6
                        ) {
                            SongRowItem(
                                song = song,
                                isCurrentlyPlaying = song.id == currentPlayingId,
                                downloadProgress = downloadsInProgress[song.id],
                                onClick = { onPlaySong(song, chartSongs) },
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
