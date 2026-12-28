package com.purpleglass.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purpleglass.music.R
import com.purpleglass.music.data.remote.RecommendationSection
import com.purpleglass.music.data.remote.SearchSuggestionBundle
import com.purpleglass.music.model.ArtistProfile
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.RemotePlaylist
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.components.ArtworkImage
import com.purpleglass.music.ui.components.ProfileAvatarButton
import com.purpleglass.music.ui.components.SongRowItem
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.RubberBandContainer
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.ScrollRevealItem
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    greeting: String,
    userName: String,
    profileImagePath: String?,
    openingSentence: String,
    incognitoMode: Boolean,
    showTasteBanner: Boolean,
    searchQuery: String,
    searchSuggestions: SearchSuggestionBundle,
    searchArtists: List<ArtistProfile>,
    searchPlaylists: List<RemotePlaylist>,
    searchResults: List<Song>,
    isSearching: Boolean,
    selectedArtist: ArtistProfile?,
    selectedRemotePlaylist: RemotePlaylist?,
    isLoadingDetail: Boolean,
    recentSongs: List<Song>,
    recommendationSections: List<RecommendationSection>,
    isLoadingRecommendations: Boolean,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    onToggleIncognito: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onApplySuggestion: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onOpenArtist: (ArtistProfile) -> Unit,
    onOpenRemotePlaylist: (RemotePlaylist) -> Unit,
    onCloseDetail: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onOpenProfile: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit,
    bottomPadding: Dp
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val homeListState = rememberLazyListState()

    val dismissKeyboardOnScroll = remember(focusManager, keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && kotlin.math.abs(available.y) > 2f) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }

    // Sequenced Opening Animation:
    // 1: Greeting -> 2: User Name -> 3: Emotional Sentence -> 4: Search Bar -> 5: Songs & Tracks
    var introStage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        introStage = 1
        delay(80L)
        introStage = 2
        delay(90L)
        introStage = 3
        delay(100L)
        introStage = 4
        delay(80L)
        introStage = 5
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sidePad = if (isWide) 28.dp else 18.dp
        val shelfSpacing = 14.dp
        // Spacious 2-cards-visible horizontal shelf with subtle peek of the 3rd card
        val cardWidth = if (isWide) 174.dp else 158.dp

        val viewMode = when {
            selectedRemotePlaylist != null -> 2
            selectedArtist != null -> 1
            else -> 0
        }

        AnimatedContent(
            targetState = viewMode,
            transitionSpec = {
                if (targetState > initialState) {
                    (fadeIn(tween(240, easing = EaseOutCubic)) +
                        slideInHorizontally(tween(240, easing = EaseOutCubic)) { it / 10 }) togetherWith
                        (fadeOut(tween(180, easing = EaseInOutCubic)) +
                            slideOutHorizontally(tween(180, easing = EaseInOutCubic)) { -it / 14 })
                } else {
                    (fadeIn(tween(240, easing = EaseOutCubic)) +
                        slideInHorizontally(tween(240, easing = EaseOutCubic)) { -it / 14 }) togetherWith
                        (fadeOut(tween(180, easing = EaseInOutCubic)) +
                            slideOutHorizontally(tween(180, easing = EaseInOutCubic)) { it / 10 })
                }
            },
            label = "homeDetailNav"
        ) { mode ->
            when (mode) {
                2 -> selectedRemotePlaylist?.let { pl ->
                    RemotePlaylistDetailView(
                        playlist = pl,
                        isLoading = isLoadingDetail,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        bottomPadding = bottomPadding,
                        onBack = onCloseDetail,
                        onPlaySong = onPlaySong,
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = onMoreSongOptions
                    )
                }

                1 -> selectedArtist?.let { art ->
                    ArtistProfileView(
                        artist = art,
                        isLoading = isLoadingDetail,
                        currentPlayingId = currentPlayingId,
                        downloadsInProgress = downloadsInProgress,
                        sidePad = sidePad,
                        cardWidth = cardWidth,
                        bottomPadding = bottomPadding,
                        onBack = onCloseDetail,
                        onOpenPlaylist = onOpenRemotePlaylist,
                        onPlaySong = onPlaySong,
                        onToggleLike = onToggleLike,
                        onMoreSongOptions = onMoreSongOptions
                    )
                }

                else -> {
                RubberBandContainer {
                    LazyColumn(
                        state = homeListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(dismissKeyboardOnScroll),
                        contentPadding = PaddingValues(
                            top = 18.dp,
                            bottom = bottomPadding,
                            start = sidePad,
                            end = sidePad
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Stage 1 -> 2 -> 3: Greeting, Name, Motivational Sentence + Incognito Toggle
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        SequencedElement(visible = introStage >= 1) {
                                            Text(
                                                text = "$greeting,",
                                                color = palette.textSecondary,
                                                fontFamily = SatoshiFontFamily,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = (-0.2).sp
                                            )
                                        }
                                        SequencedElement(visible = introStage >= 2) {
                                            Text(
                                                text = userName,
                                                color = palette.textPrimary,
                                                fontFamily = SatoshiFontFamily,
                                                fontSize = 32.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = (-0.6).sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    SequencedElement(visible = introStage >= 2) {
                                        val morphSpring = spring<androidx.compose.ui.unit.Dp>(
                                            dampingRatio = 0.72f,
                                            stiffness = 340f
                                        )
                                        val incognitoCorner by animateDpAsState(
                                            targetValue = if (incognitoMode) 22.dp else 13.dp,
                                            animationSpec = morphSpring,
                                            label = "incognitoCorner"
                                        )
                                        val incognitoPadHorizontal by animateDpAsState(
                                            targetValue = if (incognitoMode) 14.dp else 10.dp,
                                            animationSpec = morphSpring,
                                            label = "incognitoPadH"
                                        )
                                        val incognitoContainerColor by animateColorAsState(
                                            targetValue = if (incognitoMode) palette.primaryContainer else palette.surface,
                                            animationSpec = tween(260, easing = EaseInOutCubic),
                                            label = "incognitoBg"
                                        )
                                        val incognitoContentColor by animateColorAsState(
                                            targetValue = if (incognitoMode) palette.onPrimaryContainer else palette.textSecondary,
                                            animationSpec = tween(240, easing = EaseInOutCubic),
                                            label = "incognitoTint"
                                        )
                                        val incognitoIconScale by animateFloatAsState(
                                            targetValue = if (incognitoMode) 1.07f else 1.0f,
                                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 400f),
                                            label = "incognitoIconScale"
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ExpressiveSurface(
                                                shape = RoundedCornerShape(incognitoCorner),
                                                containerColor = incognitoContainerColor,
                                                onClick = {
                                                    Haptics.tick(context, view, strong = true)
                                                    onToggleIncognito(!incognitoMode)
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .animateContentSize(
                                                            animationSpec = spring(
                                                                dampingRatio = 0.74f,
                                                                stiffness = 340f
                                                            )
                                                        )
                                                        .padding(
                                                            horizontal = incognitoPadHorizontal,
                                                            vertical = 10.dp
                                                        ),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_incognito),
                                                        contentDescription = "Incognito Mode",
                                                        tint = incognitoContentColor,
                                                        modifier = Modifier
                                                            .size(19.dp)
                                                            .graphicsLayer {
                                                                scaleX = incognitoIconScale
                                                                scaleY = incognitoIconScale
                                                            }
                                                    )
                                                    AnimatedVisibility(
                                                        visible = incognitoMode,
                                                        enter = expandHorizontally(
                                                            animationSpec = spring(
                                                                dampingRatio = 0.74f,
                                                                stiffness = 340f
                                                            ),
                                                            expandFrom = Alignment.Start
                                                        ) + fadeIn(tween(220, delayMillis = 50)),
                                                        exit = shrinkHorizontally(
                                                            animationSpec = spring(
                                                                dampingRatio = 0.86f,
                                                                stiffness = 380f
                                                            ),
                                                            shrinkTowards = Alignment.Start
                                                        ) + fadeOut(tween(140))
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = "Incognito",
                                                                color = incognitoContentColor,
                                                                fontFamily = SfProFontFamily,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            ExpressiveSurface(
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = palette.surface,
                                                onClick = onRefreshRecommendations
                                            ) {
                                                Box(modifier = Modifier.padding(9.5.dp)) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Refresh",
                                                        tint = palette.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }

                                            ProfileAvatarButton(
                                                profileImagePath = profileImagePath,
                                                userName = userName,
                                                onClick = onOpenProfile,
                                                size = 39.dp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                SequencedElement(visible = introStage >= 3) {
                                    Text(
                                        text = openingSentence,
                                        color = palette.primary,
                                        fontFamily = SatoshiFontFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }

                        // Stage 4: Search Bar
                        item {
                            SequencedElement(visible = introStage >= 4) {
                                ExpressiveSurface(
                                    shape = RoundedCornerShape(28.dp),
                                    containerColor = palette.surfaceHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "Search",
                                            tint = palette.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Search songs, artists, or playlists...",
                                                    color = palette.textMuted,
                                                    fontFamily = SfProFontFamily,
                                                    fontSize = 14.5.sp
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = onSearchQueryChange,
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    color = palette.textPrimary,
                                                    fontFamily = SfProFontFamily,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                cursorBrush = SolidColor(palette.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = onClearSearch,
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Clear",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Stage 5: Content (Search Results OR Recently Played + Recommendations)
                        if (introStage >= 5) {
                            if (searchQuery.isNotBlank()) {
                                if (searchSuggestions.querySuggestions.isNotEmpty()) {
                                    item {
                                        ScrollRevealItem(itemKey = "sr_chips", staggerIndex = 0) {
                                            Column {
                                                Text(
                                                    text = "Closest Matches",
                                                    color = palette.textMuted,
                                                    fontFamily = SfProFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    items(searchSuggestions.querySuggestions) { suggestion ->
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(18.dp))
                                                                .background(palette.secondaryContainer)
                                                                .expressiveTouchReactive { onApplySuggestion(suggestion) }
                                                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                                        ) {
                                                            Text(
                                                                text = suggestion,
                                                                color = palette.onSecondaryContainer,
                                                                fontFamily = SfProFontFamily,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Matching Artist Profiles
                                if (searchArtists.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Artists",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    item {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(searchArtists, key = { "art_${it.browseId}" }) { artist ->
                                                ExpressiveSurface(
                                                    shape = RoundedCornerShape(22.dp),
                                                    containerColor = palette.surface,
                                                    onClick = { onOpenArtist(artist) },
                                                    modifier = Modifier.width(230.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        ArtworkImage(
                                                            url = artist.thumbnailUrl,
                                                            modifier = Modifier.size(56.dp),
                                                            cornerRadius = 28.dp
                                                        )
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = artist.name,
                                                                color = palette.textPrimary,
                                                                fontFamily = SatoshiFontFamily,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 15.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = artist.subscribers.ifBlank { "Artist Profile" },
                                                                color = palette.textSecondary,
                                                                fontFamily = SfProFontFamily,
                                                                fontSize = 12.sp,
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

                                // Matching YouTube Playlists
                                if (searchPlaylists.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "YouTube Playlists",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    item {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(searchPlaylists, key = { "rpl_${it.browseId}_${it.title}" }) { rpl ->
                                                RemotePlaylistTile(
                                                    playlist = rpl,
                                                    width = cardWidth,
                                                    onClick = { onOpenRemotePlaylist(rpl) }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (searchResults.isEmpty() && searchSuggestions.quickMatches.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Suggested Tracks",
                                            color = palette.textPrimary,
                                            fontFamily = SatoshiFontFamily,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    itemsIndexed(searchSuggestions.quickMatches, key = { _, s -> "qm_${s.id}" }) { idx, song ->
                                        ScrollRevealItem(itemKey = "qm_${song.id}", staggerIndex = idx) {
                                            SongRowItem(
                                                song = song,
                                                isCurrentlyPlaying = song.id == currentPlayingId,
                                                downloadProgress = downloadsInProgress[song.id],
                                                onClick = { onPlaySong(song, searchSuggestions.quickMatches) },
                                                onToggleLike = { onToggleLike(song) },
                                                onMoreClick = { onMoreSongOptions(song) }
                                            )
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = "Songs",
                                        color = palette.textPrimary,
                                        fontFamily = SatoshiFontFamily,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (isSearching) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 28.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = palette.primary)
                                        }
                                    }
                                } else if (searchResults.isEmpty()) {
                                    item {
                                        ExpressiveSurface(
                                            shape = RoundedCornerShape(20.dp),
                                            containerColor = palette.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Try tapping one of the closest matches above or refining your search.",
                                                color = palette.textSecondary,
                                                fontFamily = SfProFontFamily,
                                                modifier = Modifier.padding(18.dp)
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(searchResults, key = { _, s -> "sr_${s.id}" }) { idx, song ->
                                        ScrollRevealItem(itemKey = "sr_${song.id}", staggerIndex = idx % 6) {
                                            SongRowItem(
                                                song = song,
                                                isCurrentlyPlaying = song.id == currentPlayingId,
                                                downloadProgress = downloadsInProgress[song.id],
                                                onClick = { onPlaySong(song, emptyList()) },
                                                onToggleLike = { onToggleLike(song) },
                                                onMoreClick = { onMoreSongOptions(song) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                // First-day 3-hour banner
                                if (showTasteBanner) {
                                    item {
                                        AnimatedVisibility(
                                            visible = showTasteBanner,
                                            enter = fadeIn(),
                                            exit = fadeOut()
                                        ) {
                                            ScrollRevealItem(itemKey = "taste_banner_3h", staggerIndex = 0) {
                                                ExpressiveSurface(
                                                    shape = RoundedCornerShape(22.dp),
                                                    containerColor = palette.primaryContainer,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(16.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(CircleShape)
                                                                .background(palette.onPrimaryContainer.copy(alpha = 0.14f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.AutoAwesome,
                                                                contentDescription = null,
                                                                tint = palette.onPrimaryContainer,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(14.dp))
                                                        Text(
                                                            text = "Play music and we will adapt to your taste and recommend you music you like.",
                                                            color = palette.onPrimaryContainer,
                                                            fontFamily = SfProFontFamily,
                                                            fontSize = 13.5.sp,
                                                            lineHeight = 19.sp,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (recentSongs.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        ScrollRevealItem(itemKey = "home_rec_hdr", staggerIndex = 0) {
                                            SectionTitle(title = "Recently Played")
                                        }
                                    }
                                    item {
                                        ScrollRevealItem(itemKey = "home_rec_row", staggerIndex = 1) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(shelfSpacing)) {
                                                itemsIndexed(recentSongs, key = { _, s -> "rec_${s.id}" }) { idx, song ->
                                                    ScrollRevealItem(itemKey = "rec_tile_${song.id}", staggerIndex = idx % 5) {
                                                        PixelAlbumTile(
                                                            song = song,
                                                            isPlaying = song.id == currentPlayingId,
                                                            width = cardWidth,
                                                            onClick = { onPlaySong(song, recentSongs) },
                                                            onLongClick = { onMoreSongOptions(song) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isLoadingRecommendations && recommendationSections.isEmpty()) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(160.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = palette.primary)
                                        }
                                    }
                                } else {
                                    recommendationSections.forEachIndexed { secIdx, section ->
                                        item(key = "sec_hdr_${section.title}") {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            ScrollRevealItem(itemKey = "sec_hdr_${section.title}", staggerIndex = 1 + secIdx) {
                                                SectionTitle(title = section.title)
                                            }
                                        }
                                        item(key = "sec_row_${section.title}") {
                                            ScrollRevealItem(itemKey = "sec_row_${section.title}", staggerIndex = 2 + secIdx) {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(shelfSpacing)) {
                                                    itemsIndexed(section.songs, key = { _, s -> "${section.title}_${s.id}" }) { idx, song ->
                                                        ScrollRevealItem(itemKey = "tile_${section.title}_${song.id}", staggerIndex = idx % 5) {
                                                            PixelAlbumTile(
                                                                song = song,
                                                                isPlaying = song.id == currentPlayingId,
                                                                width = cardWidth,
                                                                onClick = { onPlaySong(song, section.songs) },
                                                                onLongClick = { onMoreSongOptions(song) }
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
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SequencedElement(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(260, easing = EaseOutCubic),
        label = "seqAlpha"
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
        label = "seqY"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                this.alpha = alpha
                this.translationY = offsetY.toPx()
            }
    ) {
        content()
    }
}

@Composable
private fun ArtistProfileView(
    artist: ArtistProfile,
    isLoading: Boolean,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    sidePad: Dp,
    cardWidth: Dp,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenPlaylist: (RemotePlaylist) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit
) {
    val palette = LocalEvergreenColors.current

    RubberBandContainer {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding, start = sidePad, end = sidePad),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveSurface(shape = RoundedCornerShape(16.dp), containerColor = palette.surface, onClick = onBack) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Artist Profile", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 14.sp)
                }
            }

            item {
                ExpressiveSurface(
                    shape = RoundedCornerShape(26.dp),
                    containerColor = palette.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(url = artist.thumbnailUrl, modifier = Modifier.size(82.dp), cornerRadius = 41.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                color = palette.onPrimaryContainer,
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (artist.subscribers.isNotBlank()) {
                                Text(
                                    text = artist.subscribers,
                                    color = palette.onPrimaryContainer.copy(alpha = 0.8f),
                                    fontFamily = SfProFontFamily,
                                    fontSize = 13.sp
                                )
                            }
                            if (artist.topSongs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { onPlaySong(artist.topSongs.first(), artist.topSongs) },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.onPrimaryContainer,
                                        contentColor = palette.primaryContainer
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play Top Songs", fontFamily = SfProFontFamily, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading && artist.topSongs.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.primary)
                    }
                }
            } else {
                if (artist.topSongs.isNotEmpty()) {
                    item {
                        Text(
                            text = "Popular Songs",
                            color = palette.textPrimary,
                            fontFamily = SatoshiFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(artist.topSongs, key = { _, s -> "art_s_${s.id}" }) { idx, song ->
                        ScrollRevealItem(itemKey = "art_s_${song.id}", staggerIndex = idx % 6) {
                            SongRowItem(
                                song = song,
                                isCurrentlyPlaying = song.id == currentPlayingId,
                                downloadProgress = downloadsInProgress[song.id],
                                onClick = { onPlaySong(song, artist.topSongs) },
                                onToggleLike = { onToggleLike(song) },
                                onMoreClick = { onMoreSongOptions(song) }
                            )
                        }
                    }
                }

                if (artist.playlists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Playlists & Albums",
                            color = palette.textPrimary,
                            fontFamily = SatoshiFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(artist.playlists, key = { "art_pl_${it.browseId}_${it.title}" }) { rpl ->
                                RemotePlaylistTile(
                                    playlist = rpl,
                                    width = cardWidth,
                                    onClick = { onOpenPlaylist(rpl) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemotePlaylistDetailView(
    playlist: RemotePlaylist,
    isLoading: Boolean,
    currentPlayingId: String?,
    downloadsInProgress: Map<String, DownloadProgress>,
    sidePad: Dp,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onMoreSongOptions: (Song) -> Unit
) {
    val palette = LocalEvergreenColors.current

    RubberBandContainer {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding, start = sidePad, end = sidePad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveSurface(shape = RoundedCornerShape(16.dp), containerColor = palette.surface, onClick = onBack) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("YouTube Music Playlist", color = palette.textSecondary, fontFamily = SfProFontFamily, fontSize = 14.sp)
                }
            }

            item {
                ExpressiveSurface(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(url = playlist.thumbnailUrl, modifier = Modifier.size(76.dp), cornerRadius = 16.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.title,
                                color = palette.textPrimary,
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = playlist.author.ifBlank { "YouTube Music" },
                                color = palette.textSecondary,
                                fontFamily = SfProFontFamily,
                                fontSize = 13.sp
                            )
                            if (playlist.songs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = { onPlaySong(playlist.songs.first(), playlist.songs) },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.evergreenBrand,
                                        contentColor = Color(0xFFF0FDF4)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All (${playlist.songs.size})", fontFamily = SfProFontFamily, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading && playlist.songs.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.primary)
                    }
                }
            } else if (playlist.songs.isEmpty()) {
                item {
                    ExpressiveSurface(shape = RoundedCornerShape(20.dp), containerColor = palette.surface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No playable tracks found in this playlist.",
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(playlist.songs, key = { idx, s -> "rpl_s_${s.id}_$idx" }) { idx, song ->
                    ScrollRevealItem(itemKey = "rpl_s_${song.id}_$idx", staggerIndex = idx % 6) {
                        SongRowItem(
                            song = song,
                            isCurrentlyPlaying = song.id == currentPlayingId,
                            downloadProgress = downloadsInProgress[song.id],
                            onClick = { onPlaySong(song, playlist.songs) },
                            onToggleLike = { onToggleLike(song) },
                            onMoreClick = { onMoreSongOptions(song) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemotePlaylistTile(
    playlist: RemotePlaylist,
    width: Dp,
    onClick: () -> Unit
) {
    val palette = LocalEvergreenColors.current
    Column(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(18.dp))
            .expressiveTouchReactive(onClick = onClick)
            .padding(2.dp)
    ) {
        Box {
            ArtworkImage(
                url = playlist.thumbnailUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(width),
                cornerRadius = 18.dp
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.evergreenBrand)
                    .border(1.dp, palette.primary.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = "Open Playlist",
                    tint = Color(0xFFD6F5D7),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = playlist.title,
            color = palette.textPrimary,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = playlist.author.ifBlank { "Playlist" },
            color = palette.textSecondary,
            fontFamily = SfProFontFamily,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    val palette = LocalEvergreenColors.current
    Text(
        text = title,
        color = palette.textPrimary,
        fontFamily = SatoshiFontFamily,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun PixelAlbumTile(
    song: Song,
    isPlaying: Boolean,
    width: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val palette = LocalEvergreenColors.current

    val isCompact = width < 112.dp
    val cornerRad = if (isCompact) 13.dp else 18.dp
    val badgeSize = if (isCompact) 22.dp else 34.dp
    val badgeIconSize = if (isCompact) 13.dp else 19.dp

    Column(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(cornerRad))
            .expressiveTouchReactive(onLongClick = onLongClick, onClick = onClick)
            .padding(1.dp)
    ) {
        Box {
            ArtworkImage(
                url = song.thumbnailUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(width),
                cornerRadius = cornerRad
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (isCompact) 5.dp else 8.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(palette.evergreenBrand.copy(alpha = 0.92f))
                    .border(0.8.dp, palette.primary.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color(0xFFD6F5D7),
                    modifier = Modifier.size(badgeIconSize)
                )
            }
        }
        Spacer(modifier = Modifier.height(if (isCompact) 5.dp else 8.dp))
        Text(
            text = song.title,
            color = if (isPlaying) palette.primary else palette.textPrimary,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isCompact) 11.5.sp else 14.sp,
            lineHeight = if (isCompact) 13.5.sp else 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            color = palette.textSecondary,
            fontFamily = SfProFontFamily,
            fontSize = if (isCompact) 10.sp else 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
