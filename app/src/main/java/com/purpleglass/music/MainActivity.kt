package com.purpleglass.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import androidx.core.content.ContextCompat
import com.purpleglass.music.audio.AudioEffectsManager
import com.purpleglass.music.model.Song
import com.purpleglass.music.ui.MainViewModel
import com.purpleglass.music.ui.components.DownloadModeSheet
import com.purpleglass.music.ui.components.NavTab
import com.purpleglass.music.ui.components.PixelExpressiveNavBar
import com.purpleglass.music.ui.components.PlaylistPickerDialog
import com.purpleglass.music.ui.components.SongOptionsSheet
import com.purpleglass.music.ui.player.AlbumColorExtractor
import com.purpleglass.music.ui.player.EqualizerSheet
import com.purpleglass.music.ui.player.ExpandedMusicPlayerOverlay
import com.purpleglass.music.ui.player.MiniPlayerBar
import com.purpleglass.music.ui.player.MiniPlayerOptionsSheet
import com.purpleglass.music.ui.player.OutputDeviceSheet
import com.purpleglass.music.ui.player.QueueBottomSheet
import com.purpleglass.music.ui.player.RingtoneTrimmerSheet
import com.purpleglass.music.ui.player.SleepTimerBottomSheet
import com.purpleglass.music.ui.screens.ChartsScreen
import com.purpleglass.music.ui.screens.HomeScreen
import com.purpleglass.music.ui.screens.LibraryScreen
import com.purpleglass.music.ui.screens.OnboardingScreen
import com.purpleglass.music.ui.screens.ProfileScreen
import com.purpleglass.music.ui.screens.SettingsScreen
import androidx.compose.runtime.CompositionLocalProvider
import com.purpleglass.music.ui.theme.GlassStyleSettings
import com.purpleglass.music.ui.theme.LiquidGlassBackdropState
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.LocalGlassSettings
import com.purpleglass.music.ui.theme.LocalLiquidBackdrop
import com.purpleglass.music.ui.theme.NextTrackTheme
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.dissolvingStatusBarBlur
import com.purpleglass.music.ui.theme.frostedGlassSurface
import com.purpleglass.music.ui.theme.liquidGlassBackdropSource
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions handled gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHelpfulPermissions()
        handleAssistantIntent(intent)

        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsState()
            val userName by viewModel.userName.collectAsState()
            val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
            val artistAvatars by viewModel.onboardingArtistAvatars.collectAsState()

            var revealBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            var revealOrigin by remember { mutableStateOf(Offset.Zero) }
            var revealMaxRadius by remember { mutableFloatStateOf(1f) }
            var revealToDark by remember { mutableStateOf(true) }
            val revealProgress = remember { Animatable(0f) }

            LaunchedEffect(revealBitmap, revealToDark) {
                if (revealBitmap != null) {
                    revealProgress.snapTo(0f)
                    // Hold static screenshot curtain for 2 frames while underlying theme switches cleanly
                    withFrameNanos { }
                    withFrameNanos { }
                    revealProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 520, easing = EaseInOutCubic)
                    )
                    revealBitmap = null
                }
            }

            fun triggerCircularThemeTransition(targetDark: Boolean, switchCenterWindow: Offset) {
                if (targetDark == isDarkMode) return
                val decor = window.decorView
                val w = decor.width.coerceAtLeast(1)
                val h = decor.height.coerceAtLeast(1)
                val safeOrigin = if (switchCenterWindow == Offset.Zero) {
                    Offset(w * 0.85f, h * 0.35f)
                } else switchCenterWindow

                val maxR = hypot(
                    maxOf(safeOrigin.x, w - safeOrigin.x).toDouble(),
                    maxOf(safeOrigin.y, h - safeOrigin.y).toDouble()
                ).toFloat().coerceAtLeast(120f)

                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                fun commitReveal(captured: ImageBitmap) {
                    revealOrigin = safeOrigin
                    revealMaxRadius = maxR
                    revealToDark = targetDark
                    revealBitmap = captured
                    viewModel.setDarkMode(targetDark)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        PixelCopy.request(
                            window,
                            bmp,
                            { result ->
                                if (result == PixelCopy.SUCCESS) {
                                    commitReveal(bmp.asImageBitmap())
                                } else {
                                    runCatching {
                                        decor.draw(android.graphics.Canvas(bmp))
                                        commitReveal(bmp.asImageBitmap())
                                    }.onFailure { viewModel.setDarkMode(targetDark) }
                                }
                            },
                            Handler(Looper.getMainLooper())
                        )
                    }.onFailure {
                        viewModel.setDarkMode(targetDark)
                    }
                } else {
                    viewModel.setDarkMode(targetDark)
                }
            }

            LaunchedEffect(Unit) {
                viewModel.playerController.shutdownEvent.collect {
                    finishAndRemoveTask()
                }
            }

            val activeSnap = revealBitmap
            Box(modifier = Modifier.fillMaxSize()) {
                // Live app UI always renders unclipped on GPU without Haze/shadow stencil churn
                NextTrackTheme(darkTheme = isDarkMode) {
                    if (!onboardingCompleted || userName.isNullOrBlank()) {
                        OnboardingScreen(
                            artistAvatars = artistAvatars,
                            onLoadArtistAvatars = viewModel::loadArtistAvatarsForOnboarding,
                            onCompleteOnboarding = { enteredName, langs, artists ->
                                viewModel.completeOnboarding(enteredName, langs, artists)
                            }
                        )
                    } else {
                        NxtTrackMainApp(
                            viewModel = viewModel,
                            userName = userName!!,
                            onToggleThemeAnimated = ::triggerCircularThemeTransition
                        )
                    }
                }

                // Pure single-texture GPU circular curtain overlay (zero recomposition/clipping on live UI!)
                if (activeSnap != null) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                    ) {
                        val dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                        val p = revealProgress.value.coerceIn(0f, 1f)
                        if (revealToDark) {
                            // Light -> Dark: draw old Light curtain and punch expanding clear hole from switch
                            drawImage(image = activeSnap, dstSize = dstSize)
                            val r = (revealMaxRadius * p).coerceAtLeast(0.5f)
                            drawCircle(
                                color = Color.Black,
                                radius = r,
                                center = revealOrigin,
                                blendMode = BlendMode.Clear
                            )
                        } else {
                            // Dark -> Light: shrink old Dark circle smoothly down into the switch
                            val r = (revealMaxRadius * (1f - p)).coerceAtLeast(0.5f)
                            val ovalPath = Path().apply {
                                addOval(Rect(revealOrigin.x - r, revealOrigin.y - r, revealOrigin.x + r, revealOrigin.y + r))
                            }
                            clipPath(ovalPath) {
                                drawImage(image = activeSnap, dstSize = dstSize)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun requestHelpfulPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAssistantIntent(intent)
    }

    private fun handleAssistantIntent(incoming: Intent?) {
        val action = incoming?.action ?: return
        if (action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ||
            action == "com.google.android.gms.actions.SEARCH_ACTION"
        ) {
            viewModel.playFromAssistantIntent(incoming)
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.playerController.consumePendingShutdown()) {
            finishAndRemoveTask()
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.playerController.persistPlaybackState()
    }
}

@Composable
private fun NxtTrackMainApp(
    viewModel: MainViewModel,
    userName: String,
    onToggleThemeAnimated: (Boolean, Offset) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalEvergreenColors.current

    val tabHistory = remember { mutableStateListOf(NavTab.HOME) }
    val selectedTab = tabHistory.last()

    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isLyricsOpen by remember { mutableStateOf(false) }
    var isProfileOpen by remember { mutableStateOf(false) }

    var sheetSong by remember { mutableStateOf<Song?>(null) }
    var sheetPlaylistId by remember { mutableStateOf<Long?>(null) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    var downloadModeSong by remember { mutableStateOf<Song?>(null) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showOutputSheet by remember { mutableStateOf(false) }
    var showMiniQuickMenu by remember { mutableStateOf(false) }
    var showGlobalQueueSheet by remember { mutableStateOf(false) }
    var showGlobalTimerSheet by remember { mutableStateOf(false) }
    var showSpeakerKillSwitchPopup by remember { mutableStateOf(false) }

    val player = viewModel.playerController
    val eqEnabled by viewModel.audioEffectsManager.eqEnabled.collectAsState()
    val eqPresetId by viewModel.audioEffectsManager.presetId.collectAsState()
    val activeOutput by viewModel.audioOutputManager.activeOutput.collectAsState()
    val currentSong by player.currentSong.collectAsState()
    val queue by player.queue.collectAsState()
    val currentIndex by player.currentIndex.collectAsState()
    val isPlaying by player.isPlaying.collectAsState()
    val isBuffering by player.isBuffering.collectAsState()
    val positionMs by player.positionMs.collectAsState()
    val durationMs by player.durationMs.collectAsState()
    val shuffleEnabled by player.shuffleEnabled.collectAsState()
    val repeatMode by player.repeatMode.collectAsState()
    val sleepTimerOption by player.sleepTimerOption.collectAsState()
    val sleepTimerRemainingMs by player.sleepTimerRemainingMs.collectAsState()

    val showTasteBanner by viewModel.showTasteBanner.collectAsState()
    val incognitoMode by viewModel.incognitoMode.collectAsState()
    val crossfadeEnabled by viewModel.crossfadeEnabled.collectAsState()
    val crossfadeSeconds by viewModel.crossfadeSeconds.collectAsState()
    val backgroundPlayEnabled by viewModel.backgroundPlayEnabled.collectAsState()
    val speakerKillSwitchEnabled by viewModel.speakerKillSwitchEnabled.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val searchArtists by viewModel.searchArtists.collectAsState()
    val searchPlaylists by viewModel.searchPlaylists.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val selectedArtist by viewModel.selectedArtist.collectAsState()
    val selectedRemotePlaylist by viewModel.selectedRemotePlaylist.collectAsState()
    val isLoadingDetail by viewModel.isLoadingDetail.collectAsState()

    val recentSongs by viewModel.recentSongs.collectAsState()
    val historySongs by viewModel.historySongs.collectAsState()
    val recommendationSections by viewModel.recommendationSections.collectAsState()
    val isLoadingRecs by viewModel.isLoadingRecommendations.collectAsState()
    val chartRegion by viewModel.chartRegion.collectAsState()
    val selectedCountry by viewModel.selectedCountry.collectAsState()
    val chartSongs by viewModel.activeChartSongs.collectAsState()
    val isLoadingCharts by viewModel.isLoadingCharts.collectAsState()

    val likedSongs by viewModel.likedSongs.collectAsState()
    val downloadedSongs by viewModel.downloadedSongs.collectAsState()
    val blacklistedSongs by viewModel.blacklistedSongs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val downloadsInProgress by viewModel.downloadsInProgress.collectAsState()
    val isGeneratingAiPlaylist by viewModel.isGeneratingAiPlaylist.collectAsState()
    val isImportingPlaylist by viewModel.isImportingPlaylist.collectAsState()
    val preferredLanguages by viewModel.preferredLanguages.collectAsState()
    val preferredArtists by viewModel.preferredArtists.collectAsState()
    val glassBlurDp by viewModel.glassBlurDp.collectAsState()
    val glassTintAlpha by viewModel.glassTintAlpha.collectAsState()
    val glassNoiseFactor by viewModel.glassNoiseFactor.collectAsState()
    val glassRefraction by viewModel.glassRefraction.collectAsState()
    val isDownloadingLink by viewModel.isDownloadingLink.collectAsState()
    val linkDownloadStatus by viewModel.linkDownloadStatus.collectAsState()

    val lyricsResult by viewModel.lyricsResult.collectAsState()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsState()

    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val profileImagePath by viewModel.profileImagePath.collectAsState()
    val profileStats by viewModel.profileStats.collectAsState()
    val downloadQuality by viewModel.downloadQuality.collectAsState()
    val downloadsSizeBytes by viewModel.downloadsSizeBytes.collectAsState()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsState()
    val ringtoneState by viewModel.ringtoneState.collectAsState()

    LaunchedEffect(currentSong?.id, currentSong?.thumbnailUrl, isDarkMode) {
        currentSong?.let { active ->
            AlbumColorExtractor.extractPalette(
                context = context,
                imageUrl = active.thumbnailUrl,
                isDarkTheme = isDarkMode,
                fallbackPrimary = palette.primary,
                fallbackBackground = palette.background
            )
            AlbumColorExtractor.getOrCreateBlurredBackdrop(
                context = context,
                imageUrl = active.thumbnailUrl
            )
        }
    }

    LaunchedEffect(currentSong?.id, isLyricsOpen) {
        if (isLyricsOpen) {
            currentSong?.let { viewModel.loadLyricsFor(it) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        player.errorMessages.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        player.speakerKillSwitchBlocked.collect {
            showSpeakerKillSwitchPopup = true
        }
    }
    LaunchedEffect(Unit) {
        viewModel.shareSongEvents.collect { (song, url) ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${song.title} — ${song.artist}")
                putExtra(Intent.EXTRA_TEXT, "Listen to \"${song.title}\" by ${song.artist}\n$url")
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "Share Music"))
            }.onFailure {
                Toast.makeText(context, "No sharing app found", Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.openOriginUrlEvents.collect { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                Toast.makeText(context, "Unable to open original source link", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Proper Back Navigation Stack:
    // Topmost Sheet/Dialog -> Lyrics -> Expanded Player -> Profile -> Home Artist/Playlist -> Home Search -> Previous Tab -> Exit only at Home root
    val hasAnySheetOpen = playlistPickerSong != null ||
        downloadModeSong != null ||
        ringtoneState.song != null ||
        showEqualizerSheet ||
        showOutputSheet ||
        showGlobalQueueSheet ||
        showGlobalTimerSheet ||
        showMiniQuickMenu ||
        sheetSong != null

    val canHandleBack = hasAnySheetOpen ||
        isLyricsOpen ||
        isPlayerExpanded ||
        isProfileOpen ||
        (selectedTab == NavTab.HOME && (selectedArtist != null || selectedRemotePlaylist != null || searchQuery.isNotBlank())) ||
        tabHistory.size > 1

    BackHandler(enabled = canHandleBack) {
        when {
            playlistPickerSong != null -> playlistPickerSong = null
            downloadModeSong != null -> downloadModeSong = null
            ringtoneState.song != null -> viewModel.closeRingtoneMaker()
            showEqualizerSheet -> showEqualizerSheet = false
            showOutputSheet -> showOutputSheet = false
            showGlobalQueueSheet -> showGlobalQueueSheet = false
            showGlobalTimerSheet -> showGlobalTimerSheet = false
            showMiniQuickMenu -> showMiniQuickMenu = false
            sheetSong != null -> sheetSong = null
            isLyricsOpen -> isLyricsOpen = false
            isPlayerExpanded -> isPlayerExpanded = false
            isProfileOpen -> isProfileOpen = false
            selectedTab == NavTab.HOME && viewModel.closeHomeDetail() -> Unit
            selectedTab == NavTab.HOME && searchQuery.isNotBlank() -> viewModel.clearSearch()
            tabHistory.size > 1 -> tabHistory.removeAt(tabHistory.lastIndex)
        }
    }

    val showMiniPlayer = currentSong != null && selectedTab != NavTab.SETTINGS && !isProfileOpen
    val bottomContentPadding = if (showMiniPlayer) 174.dp else 104.dp

    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var miniBarBounds by remember { mutableStateOf(Rect.Zero) }
    var miniArtBounds by remember { mutableStateOf(Rect.Zero) }
    val playerMorphProgress = remember { Animatable(0f) }
    val navHazeState = remember { HazeState() }
    val liquidBackdropState = remember { LiquidGlassBackdropState() }
    val playerAuraBackdropState = remember { LiquidGlassBackdropState() }
    val playerSheetBackdropState = remember { LiquidGlassBackdropState() }
    val activeSheetBackdrop = if (isPlayerExpanded && currentSong != null) {
        playerSheetBackdropState
    } else {
        liquidBackdropState
    }

    CompositionLocalProvider(
        LocalGlassSettings provides GlassStyleSettings(
            blurDp = glassBlurDp,
            tintAlpha = glassTintAlpha,
            noiseFactor = glassNoiseFactor,
            refraction = glassRefraction
        ),
        LocalLiquidBackdrop provides liquidBackdropState
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> rootBounds = coords.boundsInRoot() }
            .background(palette.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { m ->
                    if (liquidBackdropState.isSupported) {
                        m.liquidGlassBackdropSource(liquidBackdropState, palette.background)
                    } else {
                        m.haze(
                            state = navHazeState,
                            style = HazeDefaults.style(backgroundColor = palette.background)
                        )
                    }
                }
                .background(palette.background)
                .statusBarsPadding()
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn(tween(240, easing = EaseInOutCubic)) togetherWith
                        fadeOut(tween(160, easing = EaseInOutCubic)))
                        .using(SizeTransform(clip = false))
                },
                label = "tabTransition"
            ) { tab ->
                when (tab) {
                    NavTab.HOME -> HomeScreen(
                        greeting = viewModel.getGreetingPrefix(),
                        userName = userName,
                        profileImagePath = profileImagePath,
                        openingSentence = viewModel.openingSentence,
                        incognitoMode = incognitoMode,
                        showTasteBanner = showTasteBanner,
                        searchQuery = searchQuery,
                        searchSuggestions = searchSuggestions,
                        searchArtists = searchArtists,
                        searchPlaylists = searchPlaylists,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        selectedArtist = selectedArtist,
                        selectedRemotePlaylist = selectedRemotePlaylist,
                        isLoadingDetail = isLoadingDetail,
                        recentSongs = recentSongs,
                        recommendationSections = recommendationSections,
                        isLoadingRecommendations = isLoadingRecs,
                        currentPlayingId = currentSong?.id,
                        downloadsInProgress = downloadsInProgress,
                        onToggleIncognito = viewModel::setIncognitoMode,
                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                        onApplySuggestion = viewModel::applySuggestedQuery,
                        onSearchSubmit = viewModel::submitSearchNow,
                        onClearSearch = viewModel::clearSearch,
                        onOpenArtist = viewModel::openArtistProfile,
                        onOpenRemotePlaylist = viewModel::openRemotePlaylist,
                        onCloseDetail = { viewModel.closeHomeDetail() },
                        onRefreshRecommendations = viewModel::refreshRecommendations,
                        onOpenProfile = { isProfileOpen = true },
                        onPlaySong = { song, list -> viewModel.playSong(song, list) },
                        onToggleLike = viewModel::toggleLike,
                        onMoreSongOptions = { song ->
                            sheetSong = song
                            sheetPlaylistId = null
                        },
                        bottomPadding = bottomContentPadding
                    )

                    NavTab.CHARTS -> ChartsScreen(
                        chartRegion = chartRegion,
                        selectedCountry = selectedCountry,
                        chartSongs = chartSongs,
                        isLoading = isLoadingCharts,
                        currentPlayingId = currentSong?.id,
                        downloadsInProgress = downloadsInProgress,
                        onSelectRegion = viewModel::selectChartRegion,
                        onSelectCountry = viewModel::selectChartCountry,
                        onRefresh = { viewModel.loadChart(it, showSpinner = true) },
                        onPlaySong = { song, list -> viewModel.playSong(song, list) },
                        onToggleLike = viewModel::toggleLike,
                        onMoreSongOptions = { song ->
                            sheetSong = song
                            sheetPlaylistId = null
                        },
                        bottomPadding = bottomContentPadding
                    )

                    NavTab.LIBRARY -> LibraryScreen(
                        likedSongs = likedSongs,
                        downloadedSongs = downloadedSongs,
                        historySongs = historySongs,
                        playlists = playlists,
                        preferredLanguages = preferredLanguages,
                        currentPlayingId = currentSong?.id,
                        downloadsInProgress = downloadsInProgress,
                        onPlayQueue = { list, idx -> player.playQueue(list, idx) },
                        onToggleLike = viewModel::toggleLike,
                        onMoreSongOptions = { song, plId ->
                            sheetSong = song
                            sheetPlaylistId = plId
                        },
                        onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                        isGeneratingAiPlaylist = isGeneratingAiPlaylist,
                        onGenerateAiPlaylist = { name, desc, count, mood, lang, onCreated ->
                            viewModel.generateAiPlaylist(name, desc, count, mood, lang, onCreated)
                        },
                        isImportingPlaylist = isImportingPlaylist,
                        onImportPlaylist = { raw, nameOverride, onCreated ->
                            viewModel.importExternalPlaylist(raw, nameOverride, onCreated)
                        },
                        isDownloadingLink = isDownloadingLink,
                        linkDownloadStatus = linkDownloadStatus,
                        onDownloadFromLink = viewModel::downloadAudioFromLink,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onDownloadPlaylistOffline = viewModel::downloadPlaylistOffline,
                        onOffloadPlaylistOffline = viewModel::offloadPlaylistOffline,
                        onClearHistory = viewModel::clearHistory,
                        bottomPadding = bottomContentPadding
                    )

                    NavTab.SETTINGS -> SettingsScreen(
                        userName = userName,
                        profileImagePath = profileImagePath,
                        isDarkMode = isDarkMode,
                        incognitoMode = incognitoMode,
                        crossfadeEnabled = crossfadeEnabled,
                        crossfadeSeconds = crossfadeSeconds,
                        backgroundPlayEnabled = backgroundPlayEnabled,
                        speakerKillSwitchEnabled = speakerKillSwitchEnabled,
                        glassBlurDp = glassBlurDp,
                        glassTintAlpha = glassTintAlpha,
                        glassNoiseFactor = glassNoiseFactor,
                        glassRefraction = glassRefraction,
                        preferredLanguages = preferredLanguages,
                        preferredArtists = preferredArtists,
                        downloadQuality = downloadQuality,
                        blacklistedSongs = blacklistedSongs,
                        downloadsSizeBytes = downloadsSizeBytes,
                        cacheSizeBytes = cacheSizeBytes,
                        onRefreshStats = viewModel::refreshStorageStats,
                        onChangeName = viewModel::setUserName,
                        onToggleDarkMode = onToggleThemeAnimated,
                        onToggleIncognito = viewModel::setIncognitoMode,
                        onToggleCrossfade = viewModel::setCrossfadeEnabled,
                        onChangeCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                        onToggleBackgroundPlay = viewModel::setBackgroundPlayEnabled,
                        onToggleSpeakerKillSwitch = viewModel::setSpeakerKillSwitchEnabled,
                        onChangeGlassBlur = viewModel::setGlassBlurDp,
                        onChangeGlassTintAlpha = viewModel::setGlassTintAlpha,
                        onChangeGlassNoise = viewModel::setGlassNoiseFactor,
                        onChangeGlassRefraction = viewModel::setGlassRefraction,
                        onUpdateMusicTaste = viewModel::updateMusicTaste,
                        onSelectQuality = viewModel::setDownloadQuality,
                        eqEnabled = eqEnabled,
                        eqSummary = if (eqPresetId == "custom") "Custom tuning" else (AudioEffectsManager.PRESETS.firstOrNull { it.id == eqPresetId }?.name ?: "Active"),
                        onOpenEqualizer = { showEqualizerSheet = true },
                        onUnblacklistSong = viewModel::unblacklistSong,
                        onClearHistory = viewModel::clearHistory,
                        onDeleteAllDownloads = viewModel::deleteAllDownloads,
                        onClearCache = viewModel::clearAppCache,
                        onOpenProfile = { isProfileOpen = true },
                        bottomPadding = bottomContentPadding
                    )
                }
            }

            AnimatedVisibility(
                visible = isProfileOpen,
                enter = fadeIn(tween(220, easing = EaseInOutCubic)) +
                    slideInVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) { it / 16 },
                exit = fadeOut(tween(180, easing = EaseInOutCubic))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                ) {
                    ProfileScreen(
                        userName = userName,
                        profileImagePath = profileImagePath,
                        stats = profileStats,
                        historySongs = historySongs,
                        currentPlayingId = currentSong?.id,
                        downloadsInProgress = downloadsInProgress,
                        onBack = { isProfileOpen = false },
                        onChangeName = viewModel::setUserName,
                        onPickProfilePicture = viewModel::updateProfilePicture,
                        onClearProfilePicture = viewModel::clearProfilePicture,
                        onPlaySong = { song, list -> viewModel.playSong(song, list) },
                        onToggleLike = viewModel::toggleLike,
                        onMoreSongOptions = { song ->
                            sheetSong = song
                            sheetPlaylistId = null
                        },
                        bottomPadding = bottomContentPadding
                    )
                }
            }
        }

        // Subtle status bar dissolve (tight 8.dp feather so it NEVER overlaps or slices top buttons!)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(
                    with(androidx.compose.ui.platform.LocalDensity.current) {
                        WindowInsets.statusBars.getTop(this).toDp() + 8.dp
                    }
                )
                .dissolvingStatusBarBlur(
                    backdropState = liquidBackdropState,
                    tintColor = palette.background,
                    blurDp = glassBlurDp.coerceIn(6f, 28f).dp,
                    isDark = palette.isDark
                )
        )

        // Material 3 Floating Dock (Mini Player + 4-Tab Pixel Nav Bar)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            AnimatedVisibility(
                visible = showMiniPlayer,
                enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 360f)) { it / 2 } +
                    fadeIn(tween(240, easing = EaseInOutCubic)),
                exit = slideOutVertically(tween(200, easing = EaseInOutCubic)) { it / 2 } +
                    fadeOut(tween(160))
            ) {
                currentSong?.let { activeSong ->
                    Column {
                        MiniPlayerBar(
                            song = activeSong,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            onExpand = { isPlayerExpanded = true },
                            onTogglePlayPause = { player.togglePlayPause() },
                            hazeState = navHazeState,
                            alphaProvider = {
                                if (isPlayerExpanded || playerMorphProgress.value > 0.001f) {
                                    (1f - (playerMorphProgress.value / 0.06f)).coerceIn(0f, 1f)
                                } else {
                                    1f
                                }
                            },
                            activeOutput = activeOutput,
                            onOpenOutputPicker = { showOutputSheet = true },
                            onNext = { player.skipToNext() },
                            onPrevious = { player.skipToPrevious() },
                            onLongPress = { showMiniQuickMenu = true },
                            onBarBoundsChanged = { miniBarBounds = it },
                            onArtBoundsChanged = { miniArtBounds = it }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            PixelExpressiveNavBar(
                selectedTab = selectedTab,
                hazeState = navHazeState,
                onSelectTab = { newTab ->
                    isProfileOpen = false
                    val current = tabHistory.lastOrNull()
                    if (newTab != current) {
                        if (newTab == NavTab.HOME) {
                            tabHistory.clear()
                            tabHistory.add(NavTab.HOME)
                        } else {
                            tabHistory.remove(newTab)
                            tabHistory.add(newTab)
                        }
                    }
                }
            )
        }

        ExpandedMusicPlayerOverlay(
            visible = isPlayerExpanded,
            isLyricsOpen = isLyricsOpen,
            lyricsState = lyricsResult,
            isLoadingLyrics = isLoadingLyrics,
            song = currentSong,
            queue = queue,
            currentIndex = currentIndex,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = positionMs,
            durationMs = durationMs,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            sleepTimerOption = sleepTimerOption,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            downloadProgress = currentSong?.let { downloadsInProgress[it.id] },
            onToggleLyrics = { open ->
                isLyricsOpen = open
                if (open) currentSong?.let { viewModel.loadLyricsFor(it) }
            },
            onCollapse = {
                isLyricsOpen = false
                isPlayerExpanded = false
            },
            onTogglePlayPause = { player.togglePlayPause() },
            onSeek = { player.seekTo(it) },
            onNext = { player.skipToNext() },
            onPrevious = { player.skipToPrevious() },
            onToggleShuffle = { player.toggleShuffle() },
            onCycleRepeat = { player.cycleRepeatMode() },
            onToggleLike = viewModel::toggleLike,
            onDownloadOrRemove = { s ->
                downloadModeSong = s
            },
            onAddToPlaylist = { s -> playlistPickerSong = s },
            onOpenRingtone = viewModel::openRingtoneMaker,
            onShareSong = viewModel::shareSong,
            onOpenOriginalSource = viewModel::openOriginalSource,
            onRetryLyrics = { s -> viewModel.loadLyricsFor(s, forceRefresh = true) },
            onSelectSleepTimer = { player.setSleepTimer(it) },
            onPlayQueueIndex = { player.playFromQueueIndex(it) },
            onRemoveFromQueue = { player.removeFromQueue(it) },
            onMoveQueueItem = { from, to -> player.moveQueueItem(from, to) },
            activeOutput = activeOutput,
            eqEnabled = eqEnabled,
            onOpenOutputPicker = { showOutputSheet = true },
            onOpenEqualizer = { showEqualizerSheet = true },
            morphProgress = playerMorphProgress,
            rootBounds = rootBounds,
            miniBarBounds = miniBarBounds,
            miniArtBounds = miniArtBounds,
            playerAuraBackdropState = playerAuraBackdropState,
            playerSheetBackdropState = playerSheetBackdropState
        )

        // Rendered INSIDE the main Window so SongOptionsSheet gets TRUE real-time AGSL refraction!
        sheetSong?.let { target ->
            val plId = sheetPlaylistId
            SongOptionsSheet(
                song = target,
                onDismiss = { sheetSong = null },
                onPlayNext = { viewModel.playNext(target) },
                onAddToQueue = { viewModel.addToQueue(target) },
                onToggleLike = { viewModel.toggleLike(target) },
                onAddToPlaylist = { playlistPickerSong = target },
                onDownloadOrDelete = {
                    if (target.isDownloaded) viewModel.removeDownload(target) else viewModel.downloadSong(target)
                },
                onDownloadLocallyMp3 = { viewModel.downloadLocallyAsMp3(target) },
                onCreateRingtone = { viewModel.openRingtoneMaker(target) },
                onShareSong = { viewModel.shareSong(target) },
                onOpenOriginalSource = { viewModel.openOriginalSource(target) },
                onHideSong = { viewModel.hideSong(target) },
                onBlacklistSong = { viewModel.blacklistSong(target) },
                extraRemoveFromPlaylistLabel = if (plId != null) "Remove from this Playlist" else null,
                onRemoveFromPlaylist = if (plId != null) {
                    { viewModel.removeSongFromPlaylist(plId, target.id) }
                } else null,
                backdropOverride = liquidBackdropState
            )
        }

        downloadModeSong?.let { target ->
            DownloadModeSheet(
                song = target,
                onDismiss = { downloadModeSong = null },
                onDownloadOffline = { viewModel.downloadSong(target) },
                onRemoveOffline = { viewModel.removeDownload(target) },
                onDownloadLocallyMp3 = { viewModel.downloadLocallyAsMp3(target) },
                backdropOverride = activeSheetBackdrop
            )
        }

        if (showEqualizerSheet) {
            EqualizerSheet(
                audioEffectsManager = viewModel.audioEffectsManager,
                onDismiss = { showEqualizerSheet = false },
                backdropOverride = activeSheetBackdrop
            )
        }

        if (showMiniQuickMenu) {
            currentSong?.let { active ->
                MiniPlayerOptionsSheet(
                    song = active,
                    queueSize = queue.size,
                    activeOutput = activeOutput,
                    eqEnabled = eqEnabled,
                    sleepTimerActive = sleepTimerOption != null,
                    onDismiss = { showMiniQuickMenu = false },
                    onAddToPlaylist = { playlistPickerSong = active },
                    onOpenLyrics = {
                        isLyricsOpen = true
                        isPlayerExpanded = true
                        viewModel.loadLyricsFor(active)
                    },
                    onOpenAudioOutput = { showOutputSheet = true },
                    onToggleLike = { viewModel.toggleLike(active) },
                    onOpenDownloadModes = { downloadModeSong = active },
                    onOpenQueue = { showGlobalQueueSheet = true },
                    onOpenEqualizer = { showEqualizerSheet = true },
                    onOpenTimer = { showGlobalTimerSheet = true },
                    onOpenRingtone = { viewModel.openRingtoneMaker(active) },
                    onShareSong = { viewModel.shareSong(active) },
                    onOpenOriginalSource = { viewModel.openOriginalSource(active) },
                    backdropOverride = liquidBackdropState
                )
            }
        }

        if (showGlobalQueueSheet) {
            QueueBottomSheet(
                queue = queue,
                currentIndex = currentIndex,
                onDismiss = { showGlobalQueueSheet = false },
                onSelectIndex = { player.playFromQueueIndex(it) },
                onRemoveIndex = { player.removeFromQueue(it) },
                onMoveItem = { from, to -> player.moveQueueItem(from, to) },
                backdropOverride = activeSheetBackdrop
            )
        }

        if (showGlobalTimerSheet) {
            SleepTimerBottomSheet(
                activeOption = sleepTimerOption,
                remainingMs = sleepTimerRemainingMs,
                onSelect = { player.setSleepTimer(it) },
                onDismiss = { showGlobalTimerSheet = false },
                backdropOverride = activeSheetBackdrop
            )
        }

        playlistPickerSong?.let { target ->
            PlaylistPickerDialog(
                playlists = playlists,
                song = target,
                onDismiss = { playlistPickerSong = null },
                onSelectPlaylist = { pl -> viewModel.addSongToPlaylist(pl.id, pl.name, target) },
                onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, initialSong = target) },
                backdropOverride = activeSheetBackdrop
            )
        }

        if (ringtoneState.song != null) {
            RingtoneTrimmerSheet(
                state = ringtoneState,
                knownDurationMs = if (currentSong?.id == ringtoneState.song?.id) durationMs else 0L,
                onDismiss = viewModel::closeRingtoneMaker,
                onPreviewSegment = { s, startMs ->
                    if (currentSong?.id == s.id) {
                        player.seekTo(startMs)
                        if (!isPlaying) player.togglePlayPause()
                    } else {
                        viewModel.playSong(s, null)
                    }
                },
                onSaveRingtone = viewModel::createRingtone,
                onDownloadClipAsMp3 = viewModel::saveClipOrFullLocallyAsMp3,
                backdropOverride = activeSheetBackdrop
            )
        }

        if (showOutputSheet) {
            OutputDeviceSheet(
                audioOutputManager = viewModel.audioOutputManager,
                speakerKillSwitchEnabled = speakerKillSwitchEnabled,
                onKillSwitchBlocked = { showSpeakerKillSwitchPopup = true },
                onDismiss = { showOutputSheet = false },
                backdropOverride = activeSheetBackdrop
            )
        }
    }
    }

    if (showSpeakerKillSwitchPopup) {
        AlertDialog(
            onDismissRequest = { showSpeakerKillSwitchPopup = false },
            containerColor = palette.surfaceLow,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.BluetoothAudio,
                    contentDescription = null,
                    tint = palette.primary
                )
            },
            title = {
                Text(
                    text = "Bluetooth Device Required",
                    fontFamily = SatoshiFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Speaker Kill Switch is turned on, so music can only play on a connected TWS or Bluetooth device. Please connect a Bluetooth device or turn off Speaker Kill Switch in the Settings.",
                    fontFamily = SfProFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSpeakerKillSwitchPopup = false
                        isLyricsOpen = false
                        isPlayerExpanded = false
                        isProfileOpen = false
                        if (tabHistory.lastOrNull() != NavTab.SETTINGS) {
                            tabHistory.remove(NavTab.SETTINGS)
                            tabHistory.add(NavTab.SETTINGS)
                        }
                    }
                ) {
                    Text(
                        text = "Open Settings",
                        color = palette.primary,
                        fontFamily = SfProFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSpeakerKillSwitchPopup = false }) {
                    Text(
                        text = "OK",
                        color = palette.textSecondary,
                        fontFamily = SfProFontFamily
                    )
                }
            }
        )
    }
}
