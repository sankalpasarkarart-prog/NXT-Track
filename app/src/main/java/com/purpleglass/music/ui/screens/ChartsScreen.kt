package com.purpleglass.music.ui.screens

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.purpleglass.music.ui.theme.InteractiveLiquidGlassButton
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.LocalGlassSettings
import com.purpleglass.music.ui.theme.NxtSpacing
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.dissolvingTopEdgeBlur
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.ui.theme.liquidGlassAgslBackdrop
import com.purpleglass.music.ui.theme.liquidGlassBackdropSource
import com.purpleglass.music.util.Haptics
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val chartsListState = rememberLazyListState()
    var countryQuery by remember { mutableStateOf("") }
    var pinnedHeaderHeightPx by remember { mutableIntStateOf(with(density) { 148.dp.toPx() }.roundToInt()) }
    val chartsAuraBackdropState = remember { LiquidGlassBackdropState() }
    val chartsScrollBackdropState = remember { LiquidGlassBackdropState() }
    val headerBlurAlpha by remember {
        derivedStateOf {
            if (chartsListState.firstVisibleItemIndex > 0) 1f
            else (chartsListState.firstVisibleItemScrollOffset / with(density) { 48.dp.toPx() }).coerceIn(0f, 1f)
        }
    }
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
        val sidePad = if (isWide) 32.dp else NxtSpacing.screenMargin
        val listTopPaddingDp = with(density) { pinnedHeaderHeightPx.toDp() } + 8.dp

        Box(modifier = Modifier.fillMaxSize()) {
            // Layer 1: Scrollable Charts list + subtle ambient aura recorded into chartsScrollBackdropState
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassBackdropSource(chartsScrollBackdropState, palette.background)
            ) {
                // Leaf ambient backdrop sampled gently by "Search your country" (zero RenderNode cycle)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassBackdropSource(chartsAuraBackdropState, palette.background)
                        .drawBehind {
                            drawRect(color = palette.background)
                            val auraAlpha = if (palette.isDark) 0.16f else 0.12f
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(palette.primary.copy(alpha = auraAlpha), Color.Transparent),
                                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                                    radius = size.maxDimension * 0.52f
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(palette.evergreenBrand.copy(alpha = auraAlpha * 0.9f), Color.Transparent),
                                    center = Offset(size.width * 0.15f, size.height * 0.42f),
                                    radius = size.maxDimension * 0.48f
                                )
                            )
                        }
                )

                RubberBandContainer {
                    LazyColumn(
                        state = chartsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = listTopPaddingDp,
                            bottom = bottomPadding,
                            start = sidePad,
                            end = sidePad
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Search Your Country Chart Picker (slightly Liquid Glass — subtle, understated frost & light bend)
                        item {
                            ScrollRevealItem(itemKey = "charts_country_search", staggerIndex = 2) {
                                val countryShape = RoundedCornerShape(22.dp)
                                val subtleTintBase = if (palette.isDark) Color(0xFF141414) else Color(0xFFEBEBEB)
                                val useSubtleAgsl = chartsAuraBackdropState.isSupported &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(countryShape)
                                            .let { m ->
                                                if (useSubtleAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    m.liquidGlassAgslBackdrop(
                                                        backdropState = chartsAuraBackdropState,
                                                        blurDp = (glass.blurDp * 0.55f).coerceIn(4f, 16f).dp,
                                                        tintColor = subtleTintBase,
                                                        tintAlpha = (glass.tintAlpha * 1.48f).coerceIn(0.56f, 0.78f),
                                                        noiseFactor = glass.noiseFactor * 0.65f,
                                                        refraction = (glass.refraction * 0.22f).coerceIn(0f, 0.22f),
                                                        isDark = palette.isDark,
                                                        cornerRadiusCapDp = 22.dp,
                                                        blurMultiplier = 0.14f
                                                    )
                                                } else {
                                                    m.background(palette.surface.copy(alpha = 0.86f))
                                                }
                                            }
                                            .border(
                                                width = 0.75.dp,
                                                color = if (palette.isDark) Color.White.copy(alpha = 0.12f)
                                                else Color(0xFF141414).copy(alpha = 0.09f),
                                                shape = countryShape
                                            )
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

            // Layer 2: Soft fading blurry header backdrop (NO hard horizontal bottom edge!)
            // Appears smoothly as the user scrolls down to separate pinned text & toggle from scrolling art.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(with(density) { pinnedHeaderHeightPx.toDp() } + 34.dp)
                    .dissolvingTopEdgeBlur(
                        backdropState = chartsScrollBackdropState,
                        tintColor = palette.background,
                        blurDp = glass.blurDp.coerceIn(10f, 34f).dp,
                        isDark = palette.isDark,
                        fadeStartFrac = 0.52f,
                        tintMaxAlpha = if (palette.isDark) 0.76f else 0.72f,
                        scrollRevealAlpha = headerBlurAlpha
                    )
            )

            // Layer 3: Floating pinned Live Charts Header + Rounded Liquid Glass Reload + Swipeable Global/India Slider
            // Strictly outside chartsScrollBackdropState so it refracts live scrolling album art & tracks!
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { if (it.height > 0) pinnedHeaderHeightPx = it.height }
                    .padding(top = 22.dp, start = sidePad, end = sidePad, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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
                        InteractiveLiquidGlassButton(
                            backdropState = chartsScrollBackdropState,
                            onClick = {
                                Haptics.tick(context, view, strong = false)
                                onRefresh(chartRegion)
                            },
                            shape = CircleShape,
                            cornerRadiusCapDp = 24.dp,
                            refractionOverride = maxOf(glass.refraction, 0.72f),
                            maxPullDp = 10.dp,
                            pressScaleTarget = 1.12f,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Charts",
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                ScrollRevealItem(itemKey = "charts_seg", staggerIndex = 1) {
                    LiquidGlassChartSegmentBar(
                        selectedRegion = chartRegion,
                        isCustomCountryActive = selectedCountry != null,
                        backdropState = chartsScrollBackdropState,
                        onSelectRegion = { region ->
                            onSelectCountry(null)
                            onSelectRegion(region)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Swipeable Liquid Glass Segmented Switcher for Global Top 50 / India Top 50,
 * matching the navigation bar's interactive droplet physics:
 * minimal refraction when settled, rich AGSL refraction + elastic stretch + finger-tracked glow
 * while dragging or gliding, and smooth 480ms ease-out motion on tap.
 */
@Composable
private fun LiquidGlassChartSegmentBar(
    selectedRegion: ChartRegion,
    isCustomCountryActive: Boolean,
    backdropState: LiquidGlassBackdropState,
    onSelectRegion: (ChartRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    val glass = LocalGlassSettings.current
    val context = LocalContext.current
    val view = LocalView.current
    val regions = ChartRegion.entries
    val selectedIdx = regions.indexOf(selectedRegion).coerceAtLeast(0)
    val currentSelectedRegion by rememberUpdatedState(selectedRegion)
    val currentIsCountry by rememberUpdatedState(isCustomCountryActive)
    val currentOnSelect by rememberUpdatedState(onSelectRegion)

    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var isInteracting by remember { mutableStateOf(false) }
    var activeFraction by remember { mutableFloatStateOf(selectedIdx.toFloat()) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedIdx) }
    var fingerLocalInBar by remember { mutableStateOf(Offset.Unspecified) }

    val targetFraction = if (isInteracting) activeFraction else selectedIdx.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isInteracting) {
            spring(dampingRatio = 0.88f, stiffness = 500f)
        } else {
            tween(
                durationMillis = 560,
                easing = CubicBezierEasing(0.18f, 1.0f, 0.30f, 1.0f)
            )
        },
        label = "chartSegIndicator"
    )

    val dragLag = targetFraction - animatedFraction
    val isMoving = isInteracting || abs(dragLag) > 0.025f
    val stretchAmount = (abs(dragLag) * 0.38f).coerceIn(0f, 0.26f)
    val motionBlurRaw = if (!isInteracting) (abs(dragLag) * 6.0f).coerceIn(0f, 8.5f) else (abs(dragLag) * 2.8f).coerceIn(0f, 3.8f)
    val motionBlurPx = if (motionBlurRaw >= 1.2f) (motionBlurRaw * 2f).roundToInt() / 2f else 0f

    val activeGlassStrength by animateFloatAsState(
        targetValue = if (isMoving) 1f else 0f,
        animationSpec = tween(durationMillis = if (isMoving) 150 else 380),
        label = "chartDropletGlass"
    )
    val dropletLift by animateDpAsState(
        targetValue = if (isInteracting) (-1.5).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "chartDropletLift"
    )
    val dropletCorner by animateDpAsState(
        targetValue = if (isMoving) 28.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 240f),
        label = "chartDropletCorner"
    )
    val dropletGlowAlpha by animateFloatAsState(
        targetValue = if (isInteracting) 0.86f else if (abs(dragLag) > 0.04f) 0.40f else 0f,
        animationSpec = tween(durationMillis = if (isInteracting) 120 else 300),
        label = "chartDropletGlow"
    )
    val dropletBaseScaleX by animateFloatAsState(
        targetValue = if (isInteracting) 1.05f else if (isMoving) 1.025f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "chartDropletScaleX"
    )
    val dropletBaseScaleY by animateFloatAsState(
        targetValue = if (isInteracting) 1.12f else if (isMoving) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 260f),
        label = "chartDropletScaleY"
    )
    val dropletPresence by animateFloatAsState(
        targetValue = if (isCustomCountryActive && !isInteracting) 0.24f else 1f,
        animationSpec = tween(220),
        label = "chartDropletPresence"
    )

    val barShape = RoundedCornerShape(28.dp)
    val pillShape = RoundedCornerShape(dropletCorner)
    val barTintBase = if (palette.isDark) Color(0xFF141414) else Color(0xFFEBEBEB)
    val barTintAlpha = (if (palette.isDark) glass.tintAlpha else glass.tintAlpha * 0.92f).coerceIn(0.08f, 0.94f)
    val barEdgeColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.12f + glass.refraction * 0.12f)
    } else {
        Color(0xFF141414).copy(alpha = 0.09f + glass.refraction * 0.10f)
    }
    val segCompositeBackdrop = remember { LiquidGlassBackdropState() }
    val useAgsl = backdropState.isSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    Box(
        modifier = modifier
            .height(54.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .shadow(
                elevation = if (palette.isDark) 10.dp else 3.dp,
                shape = barShape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.30f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.30f else 0.10f)
            )
            .clip(barShape)
            .pointerInput(regions.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        val pos = change.position
                        val count = regions.size
                        val innerPad = 10f
                        val usable = (barWidthPx - innerPad * 2).coerceAtLeast(1f)
                        val relX = ((pos.x - innerPad) / usable).coerceIn(0f, 1f)
                        val continuousIdx = (relX * count - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        val snappedIdx = (relX * count).toInt().coerceIn(0, count - 1)

                        when (event.type) {
                            PointerEventType.Press -> {
                                isInteracting = true
                                fingerLocalInBar = pos
                                activeFraction = continuousIdx
                                lastHapticSlot = snappedIdx
                                Haptics.tick(context, view, strong = false)
                                change.consume()
                            }
                            PointerEventType.Move -> {
                                isInteracting = true
                                fingerLocalInBar = pos
                                activeFraction = continuousIdx
                                if (snappedIdx != lastHapticSlot) {
                                    lastHapticSlot = snappedIdx
                                    Haptics.tick(context, view, strong = false)
                                }
                                change.consume()
                            }
                            PointerEventType.Enter -> {
                                isInteracting = true
                                fingerLocalInBar = pos
                                activeFraction = continuousIdx
                            }
                            PointerEventType.Release -> {
                                isInteracting = false
                                if (regions[snappedIdx] != currentSelectedRegion || currentIsCountry) {
                                    Haptics.tick(context, view, strong = true)
                                }
                                currentOnSelect(regions[snappedIdx])
                                change.consume()
                            }
                            PointerEventType.Exit -> {
                                isInteracting = false
                            }
                        }
                    }
                }
            }
    ) {
        // Layer 1: Live scrolling backdrop + labels captured so droplet refracts text too!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { m ->
                    if (useAgsl) m.liquidGlassBackdropSource(segCompositeBackdrop, palette.background) else m
                }
                .let { m ->
                    if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        m.liquidGlassAgslBackdrop(
                            backdropState = backdropState,
                            blurDp = glass.blurDp.dp,
                            tintColor = barTintBase,
                            tintAlpha = barTintAlpha,
                            noiseFactor = glass.noiseFactor.coerceIn(0f, 0.22f),
                            refraction = glass.refraction.coerceIn(0f, 1f),
                            isDark = palette.isDark,
                            cornerRadiusCapDp = 28.dp,
                            blurMultiplier = 0.16f
                        )
                    } else {
                        m.background(barTintBase.copy(alpha = barTintAlpha.coerceAtLeast(0.72f)))
                    }
                }
                .border(0.85.dp, barEdgeColor, barShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val closestIdx = animatedFraction.roundToInt().coerceIn(0, regions.lastIndex)
                regions.forEachIndexed { idx, region ->
                    val isActive = (!isCustomCountryActive || isInteracting) && idx == closestIdx
                    val textColor by animateColorAsState(
                        targetValue = if (isActive) palette.textPrimary else palette.textSecondary,
                        animationSpec = tween(180),
                        label = "chartSegText_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (region == ChartRegion.GLOBAL) "Global Top 50" else "India Top 50",
                            color = textColor,
                            fontFamily = if (isActive) SatoshiFontFamily else SfProFontFamily,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        // Layer 2: Moving Liquid Glass droplet lens (no tilt, horizontal motion blur, refracts labels & background!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
        ) {
            val density = LocalDensity.current
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val slotWidth = maxWidth / regions.size
            val slotWidthPx = totalWidthPx / regions.size
            val maxOffsetPx = (totalWidthPx - slotWidthPx).roundToInt().coerceAtLeast(0)
            val offsetX = (animatedFraction * slotWidthPx).roundToInt().coerceIn(0, maxOffsetPx)
            val liftPx = with(density) { dropletLift.toPx() }
            val padPx = with(density) { 5.dp.toPx() }

            val dropletTintBase = if (palette.isDark) Color(0xFF262626) else Color(0xFFDCDCDC)
            val dropletGlowColor = if (palette.isDark) Color.White else Color(0xFFCFCFCF)
            val dropletRimColor = if (palette.isDark) {
                Color.White.copy(alpha = 0.16f + activeGlassStrength * 0.24f + dropletGlowAlpha * 0.22f)
            } else {
                Color(0xFF141414).copy(alpha = 0.12f + activeGlassStrength * 0.12f + dropletGlowAlpha * 0.14f)
            }

            val idleTint = if (palette.isDark) 0.26f else 0.30f
            val activeTint = if (palette.isDark) 0.14f else 0.18f
            val liveTintAlpha = idleTint + (activeTint - idleTint) * activeGlassStrength
            val liveRefraction = 0.14f + (0.98f - 0.14f) * activeGlassStrength

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, liftPx.roundToInt()) }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        alpha = dropletPresence
                        scaleX = dropletBaseScaleX + stretchAmount
                        scaleY = (dropletBaseScaleY - stretchAmount * 0.16f).coerceAtLeast(0.95f)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && motionBlurPx >= 1.2f) {
                            renderEffect = RenderEffect.createBlurEffect(
                                motionBlurPx,
                                0.4f,
                                Shader.TileMode.CLAMP
                            ).asComposeRenderEffect()
                        } else {
                            renderEffect = null
                        }
                    }
                    .clip(pillShape)
                    .let { m ->
                        if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            m.liquidGlassAgslBackdrop(
                                backdropState = segCompositeBackdrop,
                                blurDp = (glass.blurDp * (0.14f + 0.08f * (1f - activeGlassStrength))).coerceIn(0f, 6f).dp,
                                tintColor = dropletTintBase,
                                tintAlpha = liveTintAlpha,
                                noiseFactor = glass.noiseFactor * (0.30f + 0.35f * activeGlassStrength),
                                refraction = liveRefraction,
                                isDark = palette.isDark,
                                cornerRadiusCapDp = dropletCorner,
                                glowPosProvider = {
                                    if (fingerLocalInBar == Offset.Unspecified) Offset.Unspecified
                                    else Offset(
                                        x = fingerLocalInBar.x - padPx - offsetX,
                                        y = fingerLocalInBar.y - padPx
                                    )
                                },
                                glowAlphaProvider = { dropletGlowAlpha },
                                glowColor = dropletGlowColor,
                                blurMultiplier = 0.08f
                            )
                        } else {
                            m.background(palette.primaryContainer.copy(alpha = if (palette.isDark) 0.46f else 0.42f))
                        }
                    }
                    .drawBehind {
                        if (activeGlassStrength > 0.02f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = (if (palette.isDark) 0.16f else 0.24f) * activeGlassStrength),
                                    0.42f to Color.Transparent,
                                    1.0f to dropletGlowColor.copy(alpha = 0.10f * activeGlassStrength)
                                )
                            )
                        }
                        if (dropletGlowAlpha > 0.01f) {
                            val gCenter = if (fingerLocalInBar == Offset.Unspecified) {
                                Offset(size.width * 0.5f, size.height * 0.5f)
                            } else {
                                Offset(
                                    x = (fingerLocalInBar.x - padPx - offsetX).coerceIn(0f, size.width),
                                    y = (fingerLocalInBar.y - padPx).coerceIn(0f, size.height)
                                )
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        dropletGlowColor.copy(alpha = 0.34f * dropletGlowAlpha),
                                        Color.Transparent
                                    ),
                                    center = gCenter,
                                    radius = size.width * 0.85f
                                ),
                                center = gCenter,
                                radius = size.width * 0.85f
                            )
                        }
                    }
                    .border(
                        width = (0.9f + dropletGlowAlpha * 0.5f).dp,
                        color = dropletRimColor,
                        shape = pillShape
                    )
            )

            val settledAlpha = if (isCustomCountryActive && !isInteracting) 0f else (1f - activeGlassStrength * 0.85f).coerceIn(0f, 1f)
            if (settledAlpha > 0.05f) {
                val settledIdx = animatedFraction.roundToInt().coerceIn(0, regions.lastIndex)
                val settledRegion = regions[settledIdx]
                Box(
                    modifier = Modifier
                        .offset { IntOffset((settledIdx * slotWidthPx).roundToInt().coerceIn(0, maxOffsetPx), 0) }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = settledAlpha },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (settledRegion == ChartRegion.GLOBAL) "Global Top 50" else "India Top 50",
                        color = palette.textPrimary,
                        fontFamily = SatoshiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
