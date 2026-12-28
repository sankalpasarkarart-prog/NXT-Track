package com.purpleglass.music.ui

import android.app.Application
import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.audio.RingtoneMaker
import com.purpleglass.music.audio.RingtoneResult
import com.purpleglass.music.data.remote.ChartCountryOption
import com.purpleglass.music.data.remote.RecommendationSection
import com.purpleglass.music.data.remote.SearchSuggestionBundle
import com.purpleglass.music.model.ArtistProfile
import com.purpleglass.music.model.ChartRegion
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.FavoriteArtistStat
import com.purpleglass.music.model.LyricsResult
import com.purpleglass.music.model.MonthlyPlaybackStat
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.ProfileStatsSnapshot
import com.purpleglass.music.model.RemotePlaylist
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class RingtoneUiState(
    val song: Song? = null,
    val isProcessing: Boolean = false,
    val statusText: String = "",
    val result: RingtoneResult? = null,
    val errorText: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PurpleGlassApp
    val repository = app.repository
    val playerController = app.playerController
    val audioEffectsManager = app.audioEffectsManager
    val audioOutputManager = app.audioOutputManager
    private val ringtoneMaker = RingtoneMaker(application, repository)

    val openingSentence: String = repository.prefs.pickUniqueOpeningSentence()

    val userName: StateFlow<String?> = repository.prefs.userName
    val profileImagePath: StateFlow<String?> = repository.prefs.profileImagePath
    val isDarkMode: StateFlow<Boolean> = repository.prefs.isDarkMode
    val downloadQuality: StateFlow<DownloadQuality> = repository.prefs.downloadQuality
    val incognitoMode: StateFlow<Boolean> = repository.prefs.incognitoMode
    val crossfadeEnabled: StateFlow<Boolean> = repository.prefs.crossfadeEnabled
    val crossfadeSeconds: StateFlow<Int> = repository.prefs.crossfadeSeconds
    val backgroundPlayEnabled: StateFlow<Boolean> = repository.prefs.backgroundPlayEnabled
    val speakerKillSwitchEnabled: StateFlow<Boolean> = repository.prefs.speakerKillSwitchEnabled
    val glassBlurDp: StateFlow<Float> = repository.prefs.glassBlurDp
    val glassTintAlpha: StateFlow<Float> = repository.prefs.glassTintAlpha
    val glassNoiseFactor: StateFlow<Float> = repository.prefs.glassNoiseFactor
    val glassRefraction: StateFlow<Float> = repository.prefs.glassRefraction
    val onboardingCompleted: StateFlow<Boolean> = repository.prefs.onboardingCompleted
    val preferredLanguages: StateFlow<List<String>> = repository.prefs.preferredLanguages
    val preferredArtists: StateFlow<List<String>> = repository.prefs.preferredArtists
    val downloadsInProgress: StateFlow<Map<String, DownloadProgress>> = repository.downloadsInProgress

    private val _onboardingArtistAvatars = MutableStateFlow<Map<String, String>>(emptyMap())
    val onboardingArtistAvatars: StateFlow<Map<String, String>> = _onboardingArtistAvatars.asStateFlow()

    private val savedSongsMap: StateFlow<Map<String, Song>> = repository.allSavedSongsMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val recentSongs: StateFlow<List<Song>> = repository.recentSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val historySongs: StateFlow<List<Song>> = repository.historySongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val likedSongs: StateFlow<List<Song>> = repository.likedSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloadedSongs: StateFlow<List<Song>> = repository.downloadedSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val blacklistedSongs: StateFlow<List<Song>> = repository.blacklistedSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlists: StateFlow<List<Playlist>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val profileStats: StateFlow<ProfileStatsSnapshot> = combine(
        repository.dailyListening,
        savedSongsMap
    ) { dailyRows, savedMap ->
        val calNow = Calendar.getInstance()
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthDisplayFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val todayDisplayFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

        val todayKey = dayFmt.format(calNow.time)
        val currentMonthKey = monthFmt.format(calNow.time)
        val todayLabel = todayDisplayFmt.format(calNow.time)
        val thisMonthLabel = monthDisplayFmt.format(calNow.time)

        val calPrev = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val prevMonthKey = monthFmt.format(calPrev.time)
        val prevMonthLabel = monthDisplayFmt.format(calPrev.time)

        val todayMs = dailyRows.firstOrNull { it.dayKey == todayKey }?.durationMs ?: 0L
        val monthTotals = dailyRows.groupBy { it.monthKey }
            .mapValues { (_, list) -> list.sumOf { it.durationMs } }
            .toMutableMap()

        // Ensure current and previous month keys exist in the breakdown if any listening occurred or for comparison
        val thisMonthMs = monthTotals[currentMonthKey] ?: 0L
        val previousMonthMs = monthTotals[prevMonthKey] ?: 0L
        val allTimeMs = dailyRows.sumOf { it.durationMs }

        if (allTimeMs > 0L) {
            monthTotals.putIfAbsent(currentMonthKey, 0L)
        }

        val monthlyBreakdown = monthTotals.entries
            .sortedByDescending { it.key }
            .map { (mKey, ms) ->
                val prettyLabel = runCatching {
                    val parsed = monthFmt.parse(mKey)
                    if (parsed != null) monthDisplayFmt.format(parsed) else mKey
                }.getOrDefault(mKey)
                MonthlyPlaybackStat(
                    monthKey = mKey,
                    label = prettyLabel,
                    durationMs = ms,
                    isCurrentMonth = mKey == currentMonthKey,
                    isPreviousMonth = mKey == prevMonthKey
                )
            }

        val playedSongs = savedMap.values
            .filter { !it.isBlacklisted && it.playCount > 0 }

        val favoriteArtists = playedSongs
            .groupBy { it.artist.trim().ifBlank { "Unknown Artist" } }
            .map { (artistName, tracks) ->
                val totalPlays = tracks.sumOf { it.playCount }
                val art = tracks.maxByOrNull { it.lastPlayedAt }?.thumbnailUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: tracks.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
                    ?: ""
                FavoriteArtistStat(
                    artistName = artistName,
                    totalPlays = totalPlays,
                    uniqueTracks = tracks.size,
                    artworkUrl = art
                )
            }
            .sortedWith(compareByDescending<FavoriteArtistStat> { it.totalPlays }.thenByDescending { it.uniqueTracks })
            .take(8)

        val mostReplayedSongs = playedSongs
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
            .take(25)

        ProfileStatsSnapshot(
            todayMs = todayMs,
            thisMonthMs = thisMonthMs,
            previousMonthMs = previousMonthMs,
            allTimeMs = allTimeMs,
            todayLabel = todayLabel,
            thisMonthLabel = thisMonthLabel,
            previousMonthLabel = prevMonthLabel,
            monthlyBreakdown = monthlyBreakdown,
            favoriteArtists = favoriteArtists,
            mostReplayedSongs = mostReplayedSongs
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProfileStatsSnapshot())

    val showTasteBanner: StateFlow<Boolean> = combine(recentSongs, likedSongs) { recent, liked ->
        val realizedTaste = recent.isNotEmpty() || liked.isNotEmpty()
        repository.prefs.shouldShowTasteBanner(realizedTaste)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        repository.prefs.shouldShowTasteBanner(false)
    )

    private val _rawSections = MutableStateFlow<List<RecommendationSection>>(emptyList())
    val recommendationSections: StateFlow<List<RecommendationSection>> = combine(_rawSections, savedSongsMap) { sections, saved ->
        sections.mapNotNull { sec ->
            val filtered = filterAndMerge(sec.songs, saved)
            if (filtered.isEmpty()) null else sec.copy(songs = filtered)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isLoadingRecommendations = MutableStateFlow(false)
    val isLoadingRecommendations: StateFlow<Boolean> = _isLoadingRecommendations.asStateFlow()

    private val _chartRegion = MutableStateFlow(ChartRegion.GLOBAL)
    val chartRegion: StateFlow<ChartRegion> = _chartRegion.asStateFlow()

    private val _selectedCountry = MutableStateFlow<ChartCountryOption?>(null)
    val selectedCountry: StateFlow<ChartCountryOption?> = _selectedCountry.asStateFlow()

    private val _rawGlobalChart = MutableStateFlow<List<Song>>(emptyList())
    private val _rawIndiaChart = MutableStateFlow<List<Song>>(emptyList())
    private val _rawCountryChart = MutableStateFlow<List<Song>>(emptyList())

    val activeChartSongs: StateFlow<List<Song>> = combine(
        _chartRegion,
        _selectedCountry,
        _rawGlobalChart,
        _rawIndiaChart,
        _rawCountryChart,
        savedSongsMap
    ) { arr ->
        val region = arr[0] as ChartRegion
        val country = arr[1] as ChartCountryOption?
        @Suppress("UNCHECKED_CAST")
        val global = arr[2] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val india = arr[3] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val countryList = arr[4] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val saved = arr[5] as Map<String, Song>
        val raw = when {
            country != null -> countryList
            region == ChartRegion.GLOBAL -> global
            else -> india
        }
        filterAndMerge(raw, saved)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isLoadingCharts = MutableStateFlow(false)
    val isLoadingCharts: StateFlow<Boolean> = _isLoadingCharts.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchSuggestions = MutableStateFlow(SearchSuggestionBundle())
    val searchSuggestions: StateFlow<SearchSuggestionBundle> = combine(_searchSuggestions, savedSongsMap) { bundle, saved ->
        bundle.copy(quickMatches = filterAndMerge(bundle.quickMatches, saved))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchSuggestionBundle())

    private val _searchArtists = MutableStateFlow<List<ArtistProfile>>(emptyList())
    val searchArtists: StateFlow<List<ArtistProfile>> = _searchArtists.asStateFlow()

    private val _searchPlaylists = MutableStateFlow<List<RemotePlaylist>>(emptyList())
    val searchPlaylists: StateFlow<List<RemotePlaylist>> = _searchPlaylists.asStateFlow()

    private val _rawSearchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = combine(_rawSearchResults, savedSongsMap) { list, saved ->
        filterAndMerge(list, saved)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _selectedArtist = MutableStateFlow<ArtistProfile?>(null)
    val selectedArtist: StateFlow<ArtistProfile?> = combine(_selectedArtist, savedSongsMap) { artist, saved ->
        artist?.copy(topSongs = filterAndMerge(artist.topSongs, saved))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _selectedRemotePlaylist = MutableStateFlow<RemotePlaylist?>(null)
    val selectedRemotePlaylist: StateFlow<RemotePlaylist?> = combine(_selectedRemotePlaylist, savedSongsMap) { pl, saved ->
        pl?.copy(songs = filterAndMerge(pl.songs, saved))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isLoadingDetail = MutableStateFlow(false)
    val isLoadingDetail: StateFlow<Boolean> = _isLoadingDetail.asStateFlow()

    private val _lyricsResult = MutableStateFlow<LyricsResult?>(null)
    val lyricsResult: StateFlow<LyricsResult?> = _lyricsResult.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _isGeneratingAiPlaylist = MutableStateFlow(false)
    val isGeneratingAiPlaylist: StateFlow<Boolean> = _isGeneratingAiPlaylist.asStateFlow()

    private val _isImportingPlaylist = MutableStateFlow(false)
    val isImportingPlaylist: StateFlow<Boolean> = _isImportingPlaylist.asStateFlow()

    private val _isDownloadingLink = MutableStateFlow(false)
    val isDownloadingLink: StateFlow<Boolean> = _isDownloadingLink.asStateFlow()

    private val _linkDownloadStatus = MutableStateFlow("")
    val linkDownloadStatus: StateFlow<String> = _linkDownloadStatus.asStateFlow()

    private val _downloadsSizeBytes = MutableStateFlow(0L)
    val downloadsSizeBytes: StateFlow<Long> = _downloadsSizeBytes.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _ringtoneState = MutableStateFlow(RingtoneUiState())
    val ringtoneState: StateFlow<RingtoneUiState> = _ringtoneState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _shareSongEvents = MutableSharedFlow<Pair<Song, String>>(extraBufferCapacity = 4)
    val shareSongEvents: SharedFlow<Pair<Song, String>> = _shareSongEvents.asSharedFlow()

    private val _openOriginUrlEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openOriginUrlEvents: SharedFlow<String> = _openOriginUrlEvents.asSharedFlow()

    private var searchJob: Job? = null
    private var suggestJob: Job? = null
    private var lyricsJob: Job? = null

    init {
        refreshRecommendations()
        loadChart(ChartRegion.GLOBAL)
        loadChart(ChartRegion.INDIA, showSpinner = false)
        refreshStorageStats()
    }

    fun getGreetingPrefix(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..15 -> "Good noon"
            in 16..20 -> "Good evening"
            else -> "Good night"
        }
    }

    fun setUserName(name: String) {
        if (name.isNotBlank()) repository.prefs.setUserName(name)
    }

    fun updateProfilePicture(uri: Uri) {
        viewModelScope.launch {
            repository.saveProfilePicture(uri)
                .onSuccess { _toastEvents.tryEmit("Profile picture updated") }
                .onFailure { _toastEvents.tryEmit("Could not save profile picture") }
        }
    }

    fun clearProfilePicture() {
        viewModelScope.launch {
            repository.removeProfilePicture()
            _toastEvents.tryEmit("Profile picture removed")
        }
    }

    fun setDarkMode(dark: Boolean) = repository.prefs.setDarkMode(dark)

    fun setDownloadQuality(quality: DownloadQuality) = repository.prefs.setDownloadQuality(quality)

    fun setIncognitoMode(enabled: Boolean) {
        repository.prefs.setIncognitoMode(enabled)
        _toastEvents.tryEmit(if (enabled) "Incognito mode enabled" else "Incognito mode disabled")
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        repository.prefs.setCrossfadeEnabled(enabled)
        _toastEvents.tryEmit(
            if (enabled) "Crossfade enabled (${crossfadeSeconds.value}s)" else "Crossfade disabled"
        )
    }

    fun setCrossfadeSeconds(seconds: Int) {
        repository.prefs.setCrossfadeSeconds(seconds)
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        repository.prefs.setBackgroundPlayEnabled(enabled)
        _toastEvents.tryEmit(
            if (enabled) "Background play keeps music running after closing from Recents"
            else "Playback will stop when app is closed from Recent apps"
        )
    }

    fun setSpeakerKillSwitchEnabled(enabled: Boolean) {
        repository.prefs.setSpeakerKillSwitchEnabled(enabled)
        if (enabled) {
            playerController.enforceSpeakerKillSwitchNow()
            _toastEvents.tryEmit("Speaker Kill Switch ON • Bluetooth/TWS required")
        } else {
            _toastEvents.tryEmit("Speaker Kill Switch OFF • Phone speaker allowed")
        }
    }

    fun completeOnboarding(name: String, languages: List<String>, artists: List<String>) {
        repository.prefs.completeOnboarding(name, languages, artists)
        refreshRecommendations()
    }

    fun updateMusicTaste(languages: List<String>, artists: List<String>) {
        repository.prefs.updateMusicTaste(languages, artists)
        refreshRecommendations()
        _toastEvents.tryEmit("Updated your language & artist taste profile")
    }

    fun loadArtistAvatarsForOnboarding(names: List<String>) {
        val missing = names.distinct().filter { !_onboardingArtistAvatars.value.containsKey(it) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            missing.chunked(10).forEach { batch ->
                val fetched = runCatching { repository.fetchArtistAvatarUrls(batch) }
                    .getOrDefault(emptyMap())
                if (fetched.isNotEmpty()) {
                    _onboardingArtistAvatars.value = _onboardingArtistAvatars.value + fetched
                }
            }
        }
    }

    fun setGlassBlurDp(blurDp: Float) {
        repository.prefs.setGlassBlurDp(blurDp)
    }

    fun setGlassTintAlpha(alpha: Float) {
        repository.prefs.setGlassTintAlpha(alpha)
    }

    fun setGlassNoiseFactor(noise: Float) {
        repository.prefs.setGlassNoiseFactor(noise)
    }

    fun setGlassRefraction(refraction: Float) {
        repository.prefs.setGlassRefraction(refraction)
    }

    fun downloadAudioFromLink(rawUrl: String) {
        val url = rawUrl.trim()
        if (url.isBlank() || _isDownloadingLink.value) return
        viewModelScope.launch {
            _isDownloadingLink.value = true
            _linkDownloadStatus.value = "Starting extraction…"
            val res = repository.downloadAudioFromLink(url) { status ->
                _linkDownloadStatus.value = status
            }
            _isDownloadingLink.value = false
            _linkDownloadStatus.value = ""
            res.onSuccess { extracted ->
                refreshStorageStats()
                _toastEvents.tryEmit("Saved \"${extracted.song.title}\" from ${extracted.sourcePlatform}")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to extract audio from link")
            }
        }
    }

    fun selectChartRegion(region: ChartRegion) {
        _selectedCountry.value = null
        _chartRegion.value = region
        if ((region == ChartRegion.GLOBAL && _rawGlobalChart.value.isEmpty()) ||
            (region == ChartRegion.INDIA && _rawIndiaChart.value.isEmpty())
        ) {
            loadChart(region)
        }
    }

    fun selectChartCountry(country: ChartCountryOption?) {
        _selectedCountry.value = country
        if (country == null) return
        viewModelScope.launch {
            _isLoadingCharts.value = true
            _rawCountryChart.value = emptyList()
            val list = runCatching {
                repository.getCountryChart(country.code, country.name)
            }.getOrDefault(emptyList())
            if (_selectedCountry.value?.code == country.code) {
                _rawCountryChart.value = list
                _isLoadingCharts.value = false
            }
        }
    }

    fun refreshRecommendations() {
        viewModelScope.launch {
            _isLoadingRecommendations.value = true
            val history = repository.historySongs.first()
            val liked = repository.likedSongs.first()
            val saved = savedSongsMap.value
            val blacklisted = saved.values.filter { it.isBlacklisted }.map { it.id }.toSet()
            val hidden = saved.values.filter { it.isHidden }.map { it.id }.toSet()
            val sections = runCatching {
                repository.getPersonalizedHomeSections(history, liked, blacklisted, hidden)
            }.getOrDefault(emptyList())
            if (sections.isNotEmpty()) {
                _rawSections.value = sections
            }
            _isLoadingRecommendations.value = false
        }
    }

    fun loadChart(region: ChartRegion, showSpinner: Boolean = true) {
        val activeCountry = _selectedCountry.value
        if (activeCountry != null) {
            selectChartCountry(activeCountry)
            return
        }
        viewModelScope.launch {
            if (showSpinner && _chartRegion.value == region) _isLoadingCharts.value = true
            val chart = runCatching { repository.getSpotifyChart(region) }.getOrDefault(emptyList())
            if (region == ChartRegion.GLOBAL) _rawGlobalChart.value = chart else _rawIndiaChart.value = chart
            if (_chartRegion.value == region) _isLoadingCharts.value = false
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        suggestJob?.cancel()

        if (query.isBlank()) {
            _rawSearchResults.value = emptyList()
            _searchArtists.value = emptyList()
            _searchPlaylists.value = emptyList()
            _searchSuggestions.value = SearchSuggestionBundle()
            _isSearching.value = false
            return
        }

        suggestJob = viewModelScope.launch {
            delay(140L)
            val bundle = runCatching { repository.getSearchSuggestions(query) }
                .getOrDefault(SearchSuggestionBundle())
            _searchSuggestions.value = bundle
        }

        searchJob = viewModelScope.launch {
            delay(360L)
            executeSearch(query.trim())
        }
    }

    fun applySuggestedQuery(suggested: String) {
        _searchQuery.value = suggested
        submitSearchNow()
    }

    fun submitSearchNow() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { executeSearch(q) }
    }

    private suspend fun executeSearch(query: String) {
        _isSearching.value = true
        val res = runCatching { repository.searchEverything(query) }.getOrNull()
        _searchArtists.value = res?.artists ?: emptyList()
        _searchPlaylists.value = res?.playlists ?: emptyList()
        _rawSearchResults.value = res?.songs ?: emptyList()
        _isSearching.value = false
    }

    fun clearSearch() {
        searchJob?.cancel()
        suggestJob?.cancel()
        _searchQuery.value = ""
        _rawSearchResults.value = emptyList()
        _searchArtists.value = emptyList()
        _searchPlaylists.value = emptyList()
        _searchSuggestions.value = SearchSuggestionBundle()
        _isSearching.value = false
    }

    fun openArtistProfile(artist: ArtistProfile) {
        _selectedArtist.value = artist
        _selectedRemotePlaylist.value = null
        viewModelScope.launch {
            _isLoadingDetail.value = true
            val full = runCatching { repository.fetchArtistProfile(artist) }.getOrDefault(artist)
            _selectedArtist.value = full
            _isLoadingDetail.value = false
        }
    }

    fun openRemotePlaylist(playlist: RemotePlaylist) {
        _selectedRemotePlaylist.value = playlist
        viewModelScope.launch {
            _isLoadingDetail.value = true
            val tracks = runCatching { repository.fetchRemotePlaylistTracks(playlist) }.getOrDefault(emptyList())
            _selectedRemotePlaylist.value = playlist.copy(songs = tracks)
            _isLoadingDetail.value = false
        }
    }

    fun closeHomeDetail(): Boolean {
        return when {
            _selectedRemotePlaylist.value != null -> {
                _selectedRemotePlaylist.value = null
                true
            }
            _selectedArtist.value != null -> {
                _selectedArtist.value = null
                true
            }
            else -> false
        }
    }

    fun loadLyricsFor(song: Song, forceRefresh: Boolean = false) {
        if (!forceRefresh && _lyricsResult.value?.songId == song.id && !_isLoadingLyrics.value) return
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            _lyricsResult.value = null
            val res = runCatching { repository.fetchLyrics(song, forceRefresh) }
                .getOrDefault(LyricsResult(songId = song.id))
            _lyricsResult.value = res
            _isLoadingLyrics.value = false
        }
    }

    fun shareSong(song: Song) {
        viewModelScope.launch {
            val fastUrl = song.effectiveVideoId?.let { "https://www.youtube.com/watch?v=$it" }
            val url = fastUrl ?: run {
                _toastEvents.tryEmit("Preparing share link...")
                repository.resolveOriginUrl(song)
            }
            if (url.isNullOrBlank()) {
                _toastEvents.tryEmit("Could not find origin link for \"${song.title}\"")
            } else {
                _shareSongEvents.tryEmit(song to url)
            }
        }
    }

    fun openOriginalSource(song: Song) {
        viewModelScope.launch {
            val fastUrl = song.effectiveVideoId?.let { "https://www.youtube.com/watch?v=$it" }
            val url = fastUrl ?: run {
                _toastEvents.tryEmit("Locating original source...")
                repository.resolveOriginUrl(song)
            }
            if (url.isNullOrBlank()) {
                _toastEvents.tryEmit("Original source link unavailable for \"${song.title}\"")
            } else {
                _openOriginUrlEvents.tryEmit(url)
            }
        }
    }

    fun playSong(song: Song, contextQueue: List<Song>? = null) {
        playerController.playSong(song, contextQueue)
    }

    fun playPlaylist(playlist: Playlist, startIndex: Int = 0) {
        if (playlist.songs.isEmpty()) {
            _toastEvents.tryEmit("Playlist is empty")
            return
        }
        playerController.playQueue(playlist.songs, startIndex)
    }

    fun addToQueue(song: Song) {
        playerController.addToQueue(song)
        _toastEvents.tryEmit("Added \"${song.title}\" to queue")
    }

    fun playNext(song: Song) {
        playerController.playNext(song)
        _toastEvents.tryEmit("\"${song.title}\" will play next")
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val liked = repository.toggleLike(song)
            playerController.syncCurrentSongLikedState(song.id, liked)
            _toastEvents.tryEmit(if (liked) "Saved to Liked Songs" else "Removed from Liked Songs")
            if (liked) refreshRecommendations()
        }
    }

    fun hideSong(song: Song) {
        viewModelScope.launch {
            repository.hideSong(song)
            _toastEvents.tryEmit("Hidden \"${song.title}\"")
        }
    }

    fun blacklistSong(song: Song) {
        viewModelScope.launch {
            repository.blacklistSong(song)
            playerController.removeSongByIdFromQueue(song.id)
            _toastEvents.tryEmit("Blocked \"${song.title}\"")
            refreshRecommendations()
        }
    }

    fun unblacklistSong(song: Song) {
        viewModelScope.launch {
            repository.unblacklistSong(song.id)
            _toastEvents.tryEmit("Removed \"${song.title}\" from Blacklist")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _toastEvents.tryEmit("Listening history cleared")
        }
    }

    fun downloadSong(song: Song) {
        if (downloadsInProgress.value.containsKey(song.id)) return
        viewModelScope.launch {
            _toastEvents.tryEmit("Downloading \"${song.title}\"...")
            val result = repository.downloadSong(song)
            result.onSuccess { file ->
                playerController.syncCurrentSongDownloadState(song.id, file.absolutePath)
                refreshStorageStats()
                _toastEvents.tryEmit("Downloaded \"${song.title}\" for offline listening")
            }.onFailure { err ->
                _toastEvents.tryEmit("Download failed: ${err.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun removeDownload(song: Song) {
        viewModelScope.launch {
            repository.removeDownloadedSong(song.id)
            playerController.syncCurrentSongDownloadState(song.id, null)
            refreshStorageStats()
            _toastEvents.tryEmit("Removed offline copy of \"${song.title}\"")
        }
    }

    fun downloadLocallyAsMp3(song: Song) {
        if (downloadsInProgress.value.containsKey(song.id)) return
        viewModelScope.launch {
            _toastEvents.tryEmit("Saving MP3 for \"${song.title}\"...")
            val result = repository.downloadSongLocallyAsMp3(song)
            result.onSuccess { location ->
                _toastEvents.tryEmit("Saved MP3 to $location")
            }.onFailure { err ->
                _toastEvents.tryEmit("MP3 download failed: ${err.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun createPlaylist(name: String, initialSong: Song? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialSong != null) {
                repository.addSongToPlaylist(id, initialSong)
                _toastEvents.tryEmit("Created \"$name\" and added song")
            } else {
                _toastEvents.tryEmit("Playlist \"$name\" created")
            }
        }
    }

    fun generateAiPlaylist(
        name: String,
        description: String,
        songCount: Int = 18,
        selectedMood: String? = null,
        selectedLanguage: String? = null,
        onCreated: (Long) -> Unit = {}
    ) {
        val cleanName = name.trim()
        val cleanDesc = description.trim()
        if (cleanName.isBlank() || _isGeneratingAiPlaylist.value) return
        viewModelScope.launch {
            _isGeneratingAiPlaylist.value = true
            val saved = savedSongsMap.value
            val blacklisted = saved.values.filter { it.isBlacklisted }.map { it.id }.toSet()
            val hidden = saved.values.filter { it.isHidden }.map { it.id }.toSet()
            val localPool = (likedSongs.value + historySongs.value).distinctBy { it.id }

            val result = runCatching {
                repository.generateAiPlaylist(
                    name = cleanName,
                    description = cleanDesc.ifBlank { listOfNotNull(selectedMood, cleanName).joinToString(" ") },
                    targetCount = songCount,
                    localLibraryPool = localPool,
                    blacklistedIds = blacklisted,
                    hiddenIds = hidden,
                    selectedMood = selectedMood,
                    selectedLanguage = selectedLanguage
                )
            }
            _isGeneratingAiPlaylist.value = false
            result.onSuccess { (playlistId, draft) ->
                _toastEvents.tryEmit(draft.summary)
                onCreated(playlistId)
            }.onFailure { err ->
                _toastEvents.tryEmit("Could not generate playlist: ${err.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun importExternalPlaylist(
        rawInput: String,
        overrideName: String? = null,
        onCreated: (Long) -> Unit = {}
    ) {
        if (rawInput.isBlank() || _isImportingPlaylist.value) return
        viewModelScope.launch {
            _isImportingPlaylist.value = true
            val result = repository.importExternalPlaylist(rawInput, overrideName)
            _isImportingPlaylist.value = false
            result.onSuccess { (playlistId, imported) ->
                _toastEvents.tryEmit("Imported ${imported.songs.size}/${imported.totalParsed} tracks from ${imported.sourcePlatform}")
                onCreated(playlistId)
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not import playlist")
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, playlistName: String, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song)
            _toastEvents.tryEmit("Added to $playlistName")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _toastEvents.tryEmit("Playlist deleted")
        }
    }

    fun downloadPlaylistOffline(playlist: Playlist) {
        val pending = playlist.songs.filter { !it.isDownloaded && !downloadsInProgress.value.containsKey(it.id) }
        if (pending.isEmpty()) {
            _toastEvents.tryEmit("\"${playlist.name}\" is already saved offline")
            return
        }
        viewModelScope.launch {
            _toastEvents.tryEmit("Downloading ${pending.size} tracks in \"${playlist.name}\" offline...")
            var ok = 0
            coroutineScope {
                pending.chunked(3).forEach { batch ->
                    batch.map { song ->
                        async {
                            repository.downloadSong(song).onSuccess { file ->
                                playerController.syncCurrentSongDownloadState(song.id, file.absolutePath)
                                ok++
                            }
                        }
                    }.awaitAll()
                }
            }
            refreshStorageStats()
            _toastEvents.tryEmit("Saved $ok/${pending.size} tracks from \"${playlist.name}\" offline")
        }
    }

    fun offloadPlaylistOffline(playlist: Playlist) {
        val downloaded = playlist.songs.filter { it.isDownloaded }
        if (downloaded.isEmpty()) {
            _toastEvents.tryEmit("No offline tracks to offload in \"${playlist.name}\"")
            return
        }
        viewModelScope.launch {
            downloaded.forEach { song ->
                repository.removeDownloadedSong(song.id)
                playerController.syncCurrentSongDownloadState(song.id, null)
            }
            refreshStorageStats()
            _toastEvents.tryEmit("Offloaded ${downloaded.size} offline tracks from \"${playlist.name}\"")
        }
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            val freed = repository.deleteAllDownloadedSongs()
            refreshStorageStats()
            _toastEvents.tryEmit("Deleted all offline songs (${formatBytes(freed)} freed)")
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val freed = repository.clearAppCache()
            refreshStorageStats()
            _toastEvents.tryEmit("Cleared cache (${formatBytes(freed)} freed)")
        }
    }

    fun playFromAssistantIntent(intent: Intent?) {
        val action = intent?.action ?: return
        if (action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH &&
            action != "com.google.android.gms.actions.SEARCH_ACTION"
        ) return

        val extras = intent.extras
        val query = intent.getStringExtra(SearchManager.QUERY)
            ?: extras?.getString(MediaStore.EXTRA_MEDIA_TITLE)
            ?: extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST)
            ?: ""

        if (query.isNotBlank()) {
            _toastEvents.tryEmit("Assistant playing: \"$query\"")
        }
        playerController.playFromAssistantQuery(query, extras) {
            _toastEvents.tryEmit("No matching tracks found for \"$query\"")
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _downloadsSizeBytes.value = repository.calculateDownloadsSizeBytes()
            _cacheSizeBytes.value = repository.calculateCacheSizeBytes()
        }
    }

    fun openRingtoneMaker(song: Song) {
        _ringtoneState.value = RingtoneUiState(song = song)
    }

    fun closeRingtoneMaker() {
        _ringtoneState.value = RingtoneUiState()
    }

    fun createRingtone(song: Song, startMs: Long, endMs: Long) {
        viewModelScope.launch {
            _ringtoneState.value = RingtoneUiState(
                song = song,
                isProcessing = true,
                statusText = "Starting..."
            )
            val res = ringtoneMaker.createAndSaveRingtone(song, startMs, endMs) { status ->
                _ringtoneState.value = _ringtoneState.value.copy(statusText = status)
            }
            res.onSuccess { result ->
                _ringtoneState.value = RingtoneUiState(
                    song = song,
                    isProcessing = false,
                    result = result
                )
                _toastEvents.tryEmit("Ringtone saved: ${result.displayName}")
            }.onFailure { err ->
                _ringtoneState.value = RingtoneUiState(
                    song = song,
                    isProcessing = false,
                    errorText = err.localizedMessage ?: "Failed to create ringtone"
                )
            }
        }
    }

    fun saveClipOrFullLocallyAsMp3(song: Song, startMs: Long, endMs: Long) {
        viewModelScope.launch {
            _ringtoneState.value = RingtoneUiState(
                song = song,
                isProcessing = true,
                statusText = "Starting MP3 export..."
            )
            val res = ringtoneMaker.saveClipOrFullLocallyAsMp3(song, startMs, endMs) { status ->
                _ringtoneState.value = _ringtoneState.value.copy(statusText = status)
            }
            res.onSuccess { result ->
                _ringtoneState.value = RingtoneUiState(
                    song = song,
                    isProcessing = false,
                    result = result
                )
                _toastEvents.tryEmit("Downloaded MP3: ${result.displayName}")
            }.onFailure { err ->
                _ringtoneState.value = RingtoneUiState(
                    song = song,
                    isProcessing = false,
                    errorText = err.localizedMessage ?: "Failed to save MP3"
                )
            }
        }
    }

    private fun filterAndMerge(source: List<Song>, saved: Map<String, Song>): List<Song> {
        return source.mapNotNull { item ->
            val stored = saved[item.id]
            if (stored?.isBlacklisted == true || stored?.isHidden == true) {
                null
            } else if (stored != null) {
                item.copy(
                    isLiked = stored.isLiked,
                    isHidden = stored.isHidden,
                    isBlacklisted = stored.isBlacklisted,
                    localPath = stored.localPath,
                    downloadQuality = stored.downloadQuality,
                    lastPlayedAt = stored.lastPlayedAt,
                    playCount = stored.playCount,
                    youtubeVideoId = item.youtubeVideoId ?: stored.youtubeVideoId
                )
            } else item
        }
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format("%.1f MB", mb)
            return String.format("%.2f GB", mb / 1024.0)
        }
    }
}
