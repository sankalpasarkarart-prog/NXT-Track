package com.purpleglass.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.data.remote.ChartCountryOption
import com.purpleglass.music.data.remote.SpotifyChartsClient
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartsScreen(
    chartRegion: ChartRegion,
    selectedCountry: ChartCountryOption? = null,
    chartSongs: List<Song>,
    isLoading: Boolean,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onSelectRegion: (ChartRegion) -> Unit,
    onSelectCountry: (ChartCountryOption?) -> Unit = {},
    onRefresh: (ChartRegion) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val focusManager = LocalFocusManager.current
    var countryQuery by remember { mutableStateOf("") }
    val activeLabel = selectedCountry?.name ?: chartRegion.label
    val matchedCountries = remember(countryQuery) {
        val q = countryQuery.trim().lowercase()
        if (q.isBlank()) {
            SpotifyChartsClient.SUPPORTED_COUNTRIES.take(8)
        } else {
            SpotifyChartsClient.SUPPORTED_COUNTRIES.filter {
                it.name.lowercase().contains(q) || it.code.lowercase() == q
            }.take(12)
        }
    }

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
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.6).sp
                                )
                                Text(
                                    text = if (selectedCountry != null) {
                                        "Top tracks in ${selectedCountry.name}"
                                    } else {
                                        "Spotify Global, India & worldwide country charts"
                                    },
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
                                    val selected = selectedCountry == null && region == chartRegion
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
                                            .expressiveTouchReactive {
                                                onSelectCountry(null)
                                                onSelectRegion(region)
                                            }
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

                // Search Your Country Chart Picker
                item {
                    ScrollRevealItem(itemKey = "charts_country_search", staggerIndex = 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveSurface(
                                shape = RoundedCornerShape(22.dp),
                                containerColor = palette.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (countryQuery.isBlank()) Icons.Rounded.Public else Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (countryQuery.isBlank()) {
                                            Text(
                                                text = selectedCountry?.let { "Country: ${it.name} (search another)" }
                                                    ?: "Search your country (e.g. United States, Germany, Japan)",
                                                color = palette.textMuted,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 13.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = countryQuery,
                                            onValueChange = { countryQuery = it },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = palette.textPrimary,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 14.sp
                                            ),
                                            cursorBrush = SolidColor(palette.primary),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(
                                                onSearch = {
                                                    focusManager.clearFocus()
                                                    val typed = countryQuery.trim()
                                                    if (typed.isNotBlank()) {
                                                        val hit = matchedCountries.firstOrNull()
                                                            ?: ChartCountryOption(
                                                                code = typed.take(2).lowercase(),
                                                                name = typed.replaceFirstChar { it.uppercase() }
                                                            )
                                                        onSelectCountry(hit)
                                                        countryQuery = ""
                                                    }
                                                }
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (countryQuery.isNotBlank() || selectedCountry != null) {
                                        IconButton(
                                            onClick = {
                                                if (countryQuery.isNotBlank()) {
                                                    countryQuery = ""
                                                } else {
                                                    onSelectCountry(null)
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear country",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                matchedCountries.forEach { country ->
                                    val isChosen = selectedCountry?.code == country.code
                                    ExpressiveSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = if (isChosen) palette.primaryContainer else palette.surfaceHigh,
                                        onClick = {
                                            focusManager.clearFocus()
                                            countryQuery = ""
                                            onSelectCountry(country)
                                        }
                                    ) {
                                        Text(
                                            text = country.name,
                                            color = if (isChosen) palette.onPrimaryContainer else palette.textPrimary,
                                            fontFamily = if (isChosen) SatoshiFontFamily else SfProFontFamily,
                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
                    val heroKey = selectedCountry?.code ?: chartRegion.name
                    item(key = "hero_$heroKey") {
                        ScrollRevealItem(itemKey = "hero_$heroKey", staggerIndex = 2) {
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
                                            text = "#1 IN ${activeLabel.uppercase()}",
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
                    val listRegionKey = selectedCountry?.code ?: chartRegion.name
                    itemsIndexed(chartSongs.drop(1), key = { _, s -> "${listRegionKey}_${s.id}" }) { idx, song ->
                        ScrollRevealItem(
                            itemKey = "${listRegionKey}_${song.id}",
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
