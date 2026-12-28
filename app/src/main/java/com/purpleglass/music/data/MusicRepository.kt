package com.purpleglass.music.data

import android.app.SearchManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.purpleglass.music.data.local.ListeningDayEntity
import com.purpleglass.music.data.local.MusicDatabase
import com.purpleglass.music.data.local.PlaylistEntity
import com.purpleglass.music.data.local.PlaylistSongCrossRef
import com.purpleglass.music.data.local.SongEntity
import com.purpleglass.music.data.ai.GeneratedPlaylistDraft
import com.purpleglass.music.data.ai.LocalPlaylistGenerator
import com.purpleglass.music.data.ai.LocalTasteModel
import com.purpleglass.music.data.prefs.AppPreferences
import com.purpleglass.music.data.remote.ExternalPlaylistImporter
import com.purpleglass.music.data.remote.ExtractedLinkAudio
import com.purpleglass.music.data.remote.ImportedPlaylistResult
import com.purpleglass.music.data.remote.LinkAudioExtractor
import com.purpleglass.music.data.remote.LyricsClient
import com.purpleglass.music.data.remote.RecommendationSection
import com.purpleglass.music.data.remote.SearchEverythingResult
import com.purpleglass.music.data.remote.SearchSuggestionBundle
import com.purpleglass.music.data.remote.SpotifyChartsClient
import com.purpleglass.music.data.remote.YouTubeMusicEngine
import com.purpleglass.music.model.ArtistProfile
import com.purpleglass.music.model.ChartRegion
import com.purpleglass.music.model.DownloadProgress
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.LyricsResult
import com.purpleglass.music.model.Playlist
import com.purpleglass.music.model.RemotePlaylist
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class ResolvedPlayback(
    val song: Song,
    val sourceUrlOrPath: String,
    val cacheKey: String,
    val extension: String,
    val headers: Map<String, String> = emptyMap(),
    val resolvedAtMs: Long = System.currentTimeMillis()
) {
    fun isStillValid(): Boolean {
        if (!sourceUrlOrPath.startsWith("http", ignoreCase = true)) return true
        if (System.currentTimeMillis() - resolvedAtMs > TimeUnit.MINUTES.toMillis(12)) return false
        val expMatch = Regex("[?&]expire=(\\d+)").find(sourceUrlOrPath)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (expMatch != null) {
            val nowSec = System.currentTimeMillis() / 1000L
            if (expMatch - nowSec < 900L) return false
        }
        return true
    }
}

class MusicRepository(
    private val context: Context
) {
    private val okHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 40
            maxRequestsPerHost = 14
        })
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val db = MusicDatabase.getInstance(context)
    private val dao = db.musicDao()

    val prefs = AppPreferences(context)
    val ytMusic = YouTubeMusicEngine(okHttpClient)
    val lyricsClient = LyricsClient(okHttpClient, ytMusic)
    val localTasteModel = LocalTasteModel(ytMusic)
    val localPlaylistGenerator = LocalPlaylistGenerator(ytMusic)
    val playlistImporter = ExternalPlaylistImporter(okHttpClient, ytMusic)
    val linkAudioExtractor = LinkAudioExtractor(context, okHttpClient, ytMusic)
    private val spotifyCharts = SpotifyChartsClient(okHttpClient)
    private val freshPlaybackCache = ConcurrentHashMap<String, ResolvedPlayback>()

    private val offlineVaultDir: File by lazy {
        File(context.filesDir, "offline_vault").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) nomedia.createNewFile()
        }
    }

    private val _downloadsInProgress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloadsInProgress: StateFlow<Map<String, DownloadProgress>> = _downloadsInProgress.asStateFlow()

    val recentSongs: Flow<List<Song>> = dao.observeRecentSongs(20).map { list -> list.map { it.toModel() } }
    val historySongs: Flow<List<Song>> = dao.observeHistorySongs(100).map { list -> list.map { it.toModel() } }
    val likedSongs: Flow<List<Song>> = dao.observeLikedSongs().map { list -> list.map { it.toModel() } }
    val blacklistedSongs: Flow<List<Song>> = dao.observeBlacklistedSongs().map { list -> list.map { it.toModel() } }
    val downloadedSongs: Flow<List<Song>> = dao.observeDownloadedSongs().map { list ->
        list.map { it.toModel() }.filter { !it.localPath.isNullOrBlank() && File(it.localPath).exists() }
    }
    val allSavedSongsMap: Flow<Map<String, Song>> = dao.observeAllSongs().map { list ->
        list.associate { it.id to it.toModel() }
    }
    val dailyListening: Flow<List<ListeningDayEntity>> = dao.observeDailyListening()
    val playlists: Flow<List<Playlist>> = dao.observePlaylistsWithSongs().map { list ->
        list.map { it.toModel() }
    }

    suspend fun getSearchSuggestions(query: String): SearchSuggestionBundle {
        return ytMusic.getSearchSuggestions(query)
    }

    suspend fun searchEverything(query: String): SearchEverythingResult {
        return ytMusic.searchEverything(query, limit = 25)
    }

    suspend fun fetchArtistProfile(artist: ArtistProfile): ArtistProfile {
        return ytMusic.fetchArtistProfile(artist)
    }

    suspend fun fetchRemotePlaylistTracks(playlist: RemotePlaylist): List<Song> {
        return ytMusic.fetchRemotePlaylistTracks(playlist)
    }

    suspend fun fetchLyrics(song: Song, forceRefresh: Boolean = false): LyricsResult {
        return lyricsClient.fetchLyrics(song, forceRefresh)
    }

    suspend fun getUpNextRadio(song: Song): List<Song> {
        val vid = song.effectiveVideoId ?: ytMusic.resolvePlayableVideoId(song) ?: return emptyList()
        val radio = ytMusic.getUpNextRadio(vid)
        return if (radio.isNotEmpty()) radio else ytMusic.searchFallbackRadio(song)
    }

    suspend fun searchFallbackRadio(song: Song): List<Song> {
        return ytMusic.searchFallbackRadio(song)
    }

    suspend fun resolveOriginUrl(song: Song): String? = withContext(Dispatchers.IO) {
        val dbEntry = dao.getSongById(song.id)
        val vid = dbEntry?.youtubeVideoId
            ?: song.effectiveVideoId
            ?: ytMusic.resolvePlayableVideoId(song)
        if (!vid.isNullOrBlank()) {
            return@withContext "https://www.youtube.com/watch?v=$vid"
        }
        if (song.id.startsWith("sp:")) {
            val spId = song.id.removePrefix("sp:")
            if (spId.isNotBlank()) {
                return@withContext "https://open.spotify.com/track/$spId"
            }
        }
        null
    }

    suspend fun fetchArtistAvatarUrls(names: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        coroutineScope {
            names.distinct().map { name ->
                async {
                    val url = runCatching { ytMusic.findArtistAvatarUrl(name) }.getOrNull()
                    if (!url.isNullOrBlank()) name to url else null
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    suspend fun getPersonalizedHomeSections(
        history: List<Song>,
        liked: List<Song>,
        blacklistedIds: Set<String>,
        hiddenIds: Set<String>
    ): List<RecommendationSection> {
        return localTasteModel.generatePersonalizedSections(
            recentHistory = history,
            likedSongs = liked,
            blacklistedIds = blacklistedIds,
            hiddenIds = hiddenIds,
            preferredLanguages = prefs.preferredLanguages.value,
            preferredArtists = prefs.preferredArtists.value
        )
    }

    suspend fun getSpotifyChart(region: ChartRegion): List<Song> {
        return spotifyCharts.fetchLiveChart(region)
    }

    suspend fun getCountryChart(countryCode: String, countryName: String): List<Song> = withContext(Dispatchers.IO) {
        val kworb = spotifyCharts.fetchCountryChart(countryCode)
        if (kworb.isNotEmpty()) return@withContext kworb
        runCatching {
            ytMusic.searchSongs("top 50 $countryName songs", limit = 30)
        }.getOrDefault(emptyList()).mapIndexed { idx, song ->
            song.copy(chartRank = idx + 1, chartMovement = "•")
        }
    }

    suspend fun isSongBlacklisted(songId: String): Boolean = withContext(Dispatchers.IO) {
        dao.getSongById(songId)?.isBlacklisted == true
    }

    /**
     * Resolves digital assistant voice playback queries (Google Assistant MEDIA_PLAY_FROM_SEARCH /
     * MediaSession onPlayFromSearch) using structured extras + local library + YouTube Music.
     */
    suspend fun resolveAssistantSongs(rawQuery: String?, extras: Bundle? = null): List<Song> = withContext(Dispatchers.IO) {
        val focus = extras?.getString(MediaStore.EXTRA_MEDIA_FOCUS).orEmpty()
        val titleHint = extras?.getString(MediaStore.EXTRA_MEDIA_TITLE)?.trim()?.takeIf { it.isNotBlank() }
        val artistHint = extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST)?.trim()?.takeIf { it.isNotBlank() }
        val albumHint = extras?.getString(MediaStore.EXTRA_MEDIA_ALBUM)?.trim()?.takeIf { it.isNotBlank() }
        val playlistHint = extras?.getString("android.intent.extra.playlist")?.trim()?.takeIf { it.isNotBlank() }
        val extraQuery = extras?.getString(SearchManager.QUERY)?.trim()?.takeIf { it.isNotBlank() }

        val cleanRaw = rawQuery?.trim()?.takeIf { it.isNotBlank() } ?: extraQuery
        val query = when {
            titleHint != null && artistHint != null -> "$titleHint $artistHint"
            titleHint != null -> titleHint
            albumHint != null && artistHint != null -> "$albumHint $artistHint"
            artistHint != null -> artistHint
            cleanRaw != null -> cleanRaw
            else -> ""
        }.trim()

        val savedMap = allSavedSongsMap.first()
        val blacklisted = savedMap.values.filter { it.isBlacklisted }.map { it.id }.toSet()
        val liked = likedSongs.first().filterNot { it.id in blacklisted }
        val recent = recentSongs.first().filterNot { it.id in blacklisted }
        val localPlaylists = playlists.first()

        val qLower = query.lowercase()
        // 1. Generic "play music" / empty voice command -> resume taste mix / liked / recent
        if (qLower.isBlank() || qLower in setOf("music", "song", "songs", "some music", "my music", "something")) {
            val localMix = (liked + recent).distinctBy { it.id }
            if (localMix.isNotEmpty()) return@withContext localMix
            val fallback = runCatching {
                ytMusic.searchSongs("top trending music hits", limit = 15)
            }.getOrDefault(emptyList()).filterNot { it.id in blacklisted }
            return@withContext fallback
        }

        // 2. "Liked songs" / "favorites"
        if (qLower.contains("liked song") || qLower.contains("my favorite") || qLower == "liked" || qLower == "favorites") {
            if (liked.isNotEmpty()) return@withContext liked
        }

        // 3. Playlist intent or matching user playlist name
        val targetPlName = (playlistHint ?: query).lowercase()
        if (focus.contains("playlist", ignoreCase = true) || playlistHint != null || qLower.contains("playlist")) {
            val matchedPl = localPlaylists.firstOrNull { pl ->
                val pLow = pl.name.lowercase()
                pLow == targetPlName || targetPlName.contains(pLow) || pLow.contains(targetPlName.removeSuffix("playlist").trim())
            }
            if (matchedPl != null) {
                val plSongs = matchedPl.songs.filterNot { it.id in blacklisted }
                if (plSongs.isNotEmpty()) return@withContext plSongs
            }
        }

        // 4. Local downloaded/liked exact title quick check (works offline too!)
        val localMatches = (liked + recent + downloadedSongs.first())
            .distinctBy { it.id }
            .filterNot { it.id in blacklisted }
            .filter { song ->
                val tLow = song.title.lowercase()
                val aLow = song.artist.lowercase()
                (titleHint != null && tLow.contains(titleHint.lowercase()) && (artistHint == null || aLow.contains(artistHint.lowercase()))) ||
                    (tLow == qLower) ||
                    (tLow.contains(qLower) && qLower.length >= 4)
            }

        val remote = runCatching {
            ytMusic.searchSongs(query, limit = 15)
        }.getOrDefault(emptyList()).filterNot { it.id in blacklisted }

        val combined = (localMatches + remote).distinctBy { it.id }
        if (combined.isEmpty()) return@withContext emptyList()

        // Rank best match to index 0 so the exact requested track plays first
        val targetTitle = (titleHint ?: query).lowercase()
        val targetTokens = targetTitle.split(Regex("\\s+")).filter { it.length >= 2 }
        val artistLow = artistHint?.lowercase()
        val scored = combined.mapIndexed { idx, song ->
            val sTitle = song.title.lowercase()
            val sArtist = song.artist.lowercase()
            var score = (combined.size - idx) * 0.25
            if (sTitle == targetTitle) score += 20.0
            else if (sTitle.startsWith(targetTitle)) score += 10.0
            else if (sTitle.contains(targetTitle)) score += 6.0
            val overlap = targetTokens.count { sTitle.contains(it) || sArtist.contains(it) }
            score += overlap * 2.2
            if (artistLow != null && sArtist.contains(artistLow)) score += 9.0
            if (sTitle.contains("cover") && !qLower.contains("cover")) score -= 4.0
            if (sTitle.contains("karaoke") && !qLower.contains("karaoke")) score -= 6.0
            song to score
        }.sortedByDescending { it.second }.map { it.first }

        scored
    }

    suspend fun resolveSongForPlayback(song: Song): Pair<Song, String>? {
        val res = resolvePlaybackSource(song) ?: return null
        return res.song to res.sourceUrlOrPath
    }

    suspend fun resolvePlaybackSource(
        song: Song,
        forceRefresh: Boolean = false,
        preferM4a: Boolean = true,
        tryAlternateVideo: Boolean = false,
        avoidExtension: String? = null,
        preferNewPipeFallback: Boolean = false
    ): ResolvedPlayback? = withContext(Dispatchers.IO) {
        val dbEntry = dao.getSongById(song.id)
        if (dbEntry?.isBlacklisted == true || song.isBlacklisted) {
            return@withContext null
        }

        val localPath = dbEntry?.localPath ?: song.localPath
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            val updated = song.copy(
                localPath = localPath,
                isLiked = dbEntry?.isLiked ?: song.isLiked,
                youtubeVideoId = dbEntry?.youtubeVideoId ?: song.youtubeVideoId
            )
            val ext = File(localPath).extension.ifBlank { "m4a" }.lowercase()
            return@withContext ResolvedPlayback(
                song = updated,
                sourceUrlOrPath = localPath,
                cacheKey = "local_${updated.id}_$ext",
                extension = ext
            )
        }

        if (!forceRefresh && !tryAlternateVideo && avoidExtension == null) {
            freshPlaybackCache[song.id]?.let { cached ->
                if (cached.isStillValid()) {
                    return@withContext cached
                } else {
                    freshPlaybackCache.remove(song.id)
                }
            }
        }

        val currentVid = dbEntry?.youtubeVideoId ?: song.effectiveVideoId
        val videoId = if (tryAlternateVideo) {
            ytMusic.findAlternateVideoId(song, excludeVideoId = currentVid) ?: currentVid
        } else {
            currentVid ?: ytMusic.resolvePlayableVideoId(song)
        } ?: return@withContext null

        val quality = prefs.downloadQuality.value
        val stream = ytMusic.resolveStreamUrl(
            videoId = videoId,
            quality = quality,
            preferM4a = preferM4a,
            forceRefresh = forceRefresh,
            avoidExtension = avoidExtension,
            preferNewPipeFallback = preferNewPipeFallback || forceRefresh
        ) ?: ytMusic.resolveStreamUrl(
            videoId = videoId,
            quality = quality,
            preferM4a = !preferM4a,
            forceRefresh = true,
            avoidExtension = null,
            preferNewPipeFallback = !preferNewPipeFallback
        ) ?: return@withContext null

        val ext = stream.extension.ifBlank { if (stream.isM4a) "m4a" else "webm" }.lowercase()
        val updatedSong = song.copy(
            youtubeVideoId = videoId,
            isLiked = dbEntry?.isLiked ?: song.isLiked
        )
        dao.upsertPreservingState(SongEntity.fromModel(updatedSong))
        val result = ResolvedPlayback(
            song = updatedSong,
            sourceUrlOrPath = stream.url,
            cacheKey = "track_${updatedSong.id}_$ext",
            extension = ext,
            headers = stream.headers
        )
        freshPlaybackCache[updatedSong.id] = result
        result
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun invalidatePlaybackCache(song: Song, markClientFailed: Boolean = true) {
        val removed = freshPlaybackCache.remove(song.id)
        val lastExt = removed?.extension
        if (markClientFailed && removed != null) {
            ytMusic.markStreamClientFailed(removed.sourceUrlOrPath)
        }
        song.youtubeVideoId?.let { ytMusic.invalidateStreamCache(it) }
        song.effectiveVideoId?.let { ytMusic.invalidateStreamCache(it) }
        runCatching {
            val cache = com.purpleglass.music.PurpleGlassApp.instance.mediaCache
            val candidateKeys = buildList {
                if (!lastExt.isNullOrBlank()) add("track_${song.id}_${lastExt.lowercase()}")
                add("track_${song.id}_m4a")
                add("track_${song.id}_webm")
                add("track_${song.id}_opus")
                add("track_${song.id}")
            }.distinct()
            candidateKeys.forEach { key ->
                runCatching { cache.removeResource(key) }
            }
        }
    }

    suspend fun markSongPlayed(song: Song) = withContext(Dispatchers.IO) {
        if (prefs.incognitoMode.value) return@withContext
        dao.upsertPreservingState(SongEntity.fromModel(song))
        dao.markPlayed(song.id, System.currentTimeMillis())
    }

    suspend fun recordListeningDuration(deltaMs: Long) = withContext(Dispatchers.IO) {
        if (deltaMs <= 0L || prefs.incognitoMode.value) return@withContext
        val now = Date()
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(now)
        dao.addListeningMs(dayKey = dayKey, monthKey = monthKey, deltaMs = deltaMs)
    }

    suspend fun saveProfilePicture(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "profile").apply { if (!exists()) mkdirs() }
            val oldPath = prefs.profileImagePath.value
            val destFile = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected image")
            if (!oldPath.isNullOrBlank()) {
                runCatching {
                    val oldFile = File(oldPath)
                    if (oldFile.exists() && oldFile.absolutePath != destFile.absolutePath) {
                        oldFile.delete()
                    }
                }
            }
            prefs.setProfileImagePath(destFile.absolutePath)
            destFile.absolutePath
        }
    }

    suspend fun removeProfilePicture() = withContext(Dispatchers.IO) {
        val oldPath = prefs.profileImagePath.value
        if (!oldPath.isNullOrBlank()) {
            runCatching { File(oldPath).delete() }
        }
        prefs.setProfileImagePath(null)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearHistory()
    }

    suspend fun toggleLike(song: Song): Boolean = withContext(Dispatchers.IO) {
        dao.upsertPreservingState(SongEntity.fromModel(song))
        val existing = dao.getSongById(song.id)
        val newLiked = !(existing?.isLiked ?: song.isLiked)
        dao.setLiked(song.id, newLiked)
        newLiked
    }

    suspend fun hideSong(song: Song) = withContext(Dispatchers.IO) {
        dao.upsertPreservingState(SongEntity.fromModel(song))
        dao.setHidden(song.id, true)
    }

    suspend fun unhideAllSongs() = withContext(Dispatchers.IO) {
        dao.unhideAll()
    }

    suspend fun blacklistSong(song: Song) = withContext(Dispatchers.IO) {
        dao.upsertPreservingState(SongEntity.fromModel(song))
        dao.setBlacklisted(song.id, true)
    }

    suspend fun unblacklistSong(songId: String) = withContext(Dispatchers.IO) {
        dao.setBlacklisted(songId, false)
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun generateAiPlaylist(
        name: String,
        description: String,
        targetCount: Int,
        localLibraryPool: List<Song>,
        blacklistedIds: Set<String>,
        hiddenIds: Set<String>,
        selectedMood: String? = null,
        selectedLanguage: String? = null
    ): Pair<Long, GeneratedPlaylistDraft> = withContext(Dispatchers.IO) {
        val draft = localPlaylistGenerator.generatePlaylist(
            playlistName = name,
            description = description,
            targetCount = targetCount.coerceIn(8, 35),
            localLibraryPool = localLibraryPool,
            preferredLanguages = prefs.preferredLanguages.value,
            preferredArtists = prefs.preferredArtists.value,
            blacklistedIds = blacklistedIds,
            hiddenIds = hiddenIds,
            selectedMood = selectedMood,
            selectedLanguage = selectedLanguage
        )
        val playlistId = dao.insertPlaylist(PlaylistEntity(name = name.trim()))
        draft.songs.forEach { song ->
            dao.upsertPreservingState(SongEntity.fromModel(song))
            dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = song.id))
        }
        playlistId to draft
    }

    suspend fun importExternalPlaylist(
        rawInput: String,
        overrideName: String? = null
    ): Result<Pair<Long, ImportedPlaylistResult>> = withContext(Dispatchers.IO) {
        playlistImporter.importFromInput(rawInput, overrideName).map { imported ->
            val playlistId = dao.insertPlaylist(PlaylistEntity(name = imported.playlistName.trim()))
            imported.songs.forEach { song ->
                dao.upsertPreservingState(SongEntity.fromModel(song))
                dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = song.id))
            }
            playlistId to imported
        }
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        dao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun addSongToPlaylist(playlistId: Long, song: Song) = withContext(Dispatchers.IO) {
        dao.upsertPreservingState(SongEntity.fromModel(song))
        dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = song.id))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) = withContext(Dispatchers.IO) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun downloadSong(song: Song): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val quality = prefs.downloadQuality.value
            updateProgress(song.id, 0.04f, "Locating audio...")

            val dbEntry = dao.getSongById(song.id)
            val primaryVid = dbEntry?.youtubeVideoId
                ?: ytMusic.resolvePlayableVideoId(song)
                ?: error("Could not locate track on YouTube Music")

            val safeId = song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val tempFile = File(offlineVaultDir, "${safeId}.part")

            data class DlAttempt(
                val videoId: String,
                val preferM4a: Boolean,
                val forceRefresh: Boolean,
                val avoidExt: String? = null
            )

            val attempts = listOf(
                DlAttempt(primaryVid, preferM4a = true, forceRefresh = false),
                DlAttempt(primaryVid, preferM4a = false, forceRefresh = true, avoidExt = "m4a"),
                DlAttempt(primaryVid, preferM4a = true, forceRefresh = true)
            )

            var lastError: Throwable? = null
            var chosenExt = "m4a"
            var usedVideoId = primaryVid
            var downloadedOk = false

            suspend fun tryDownload(att: DlAttempt): Boolean {
                if (tempFile.exists()) tempFile.delete()
                val stream = ytMusic.resolveStreamUrl(
                    videoId = att.videoId,
                    quality = quality,
                    preferM4a = att.preferM4a,
                    forceRefresh = att.forceRefresh,
                    avoidExtension = att.avoidExt
                ) ?: return false

                val headers = stream.headers.ifEmpty { mapOf("User-Agent" to STREAM_UA) }
                val probeReq = Request.Builder()
                    .url(stream.url)
                    .apply { headers.forEach { (k, v) -> header(k, v) } }
                    .header("Range", "bytes=0-0")
                    .build()

                var totalBytes = -1L
                var supportsRange = false
                runCatching {
                    okHttpClient.newCall(probeReq).execute().use { probeResp ->
                        if (probeResp.code == 206) {
                            supportsRange = true
                            val contentRange = probeResp.header("Content-Range")
                            totalBytes = contentRange?.substringAfterLast("/")?.toLongOrNull() ?: -1L
                        } else if (probeResp.isSuccessful) {
                            totalBytes = probeResp.body?.contentLength() ?: -1L
                        }
                    }
                }

                val okRange = if (supportsRange && totalBytes > 512L * 1024L) {
                    runCatching {
                        downloadParallelRanges(song.id, stream.url, headers, tempFile, totalBytes)
                    }.isSuccess
                } else {
                    false
                }

                if (!okRange) {
                    if (tempFile.exists()) tempFile.delete()
                    downloadSingleStream(song.id, stream.url, headers, tempFile)
                }

                if (tempFile.exists() && tempFile.length() > 32L * 1024L) {
                    chosenExt = stream.extension.ifBlank { if (stream.isM4a) "m4a" else "webm" }
                    usedVideoId = att.videoId
                    return true
                }
                return false
            }

            for (att in attempts) {
                val res = runCatching { tryDownload(att) }
                if (res.getOrDefault(false)) {
                    downloadedOk = true
                    break
                }
                lastError = res.exceptionOrNull()
            }

            if (!downloadedOk) {
                val fallbackVid = ytMusic.findAlternateVideoId(song, excludeVideoId = primaryVid)
                if (!fallbackVid.isNullOrBlank()) {
                    for (preferM4a in listOf(true, false)) {
                        val res = runCatching {
                            tryDownload(DlAttempt(fallbackVid, preferM4a = preferM4a, forceRefresh = true))
                        }
                        if (res.getOrDefault(false)) {
                            downloadedOk = true
                            break
                        }
                        lastError = res.exceptionOrNull()
                    }
                }
            }

            if (!downloadedOk) {
                if (tempFile.exists()) tempFile.delete()
                throw (lastError ?: IllegalStateException("Audio stream unavailable"))
            }

            val targetFile = File(offlineVaultDir, "${safeId}.${chosenExt}")
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val updatedSong = song.copy(youtubeVideoId = usedVideoId)
            dao.upsertPreservingState(SongEntity.fromModel(updatedSong))
            dao.setDownloaded(
                id = song.id,
                localPath = targetFile.absolutePath,
                quality = quality.label,
                sizeBytes = targetFile.length()
            )
            clearProgress(song.id)
            targetFile
        }.onFailure {
            clearProgress(song.id)
        }
    }

    suspend fun downloadSongLocallyAsMp3(song: Song): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val quality = prefs.downloadQuality.value
            updateProgress(song.id, 0.04f, "Preparing MP3...")

            val tempDir = File(context.cacheDir, "local_mp3_tmp").apply { mkdirs() }
            val existingLocal = song.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            val cachedPart = File(tempDir, "cached_${song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.bin")
            val srcFile = if (existingLocal != null) {
                existingLocal
            } else if (copyCachedTrackIfComplete(song.id, cachedPart)) {
                updateProgress(song.id, 0.48f, "Using cached audio...")
                cachedPart
            } else {
                val dbEntry = dao.getSongById(song.id)
                val videoId = dbEntry?.youtubeVideoId
                    ?: ytMusic.resolvePlayableVideoId(song)
                    ?: error("Could not locate track on YouTube Music")
                val stream = ytMusic.resolveStreamUrl(videoId, quality = DownloadQuality.MEDIUM, preferM4a = true)
                    ?: ytMusic.resolveStreamUrl(videoId, quality = quality, preferM4a = true)
                    ?: error("Audio stream unavailable")
                val safeId = song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val partFile = File(tempDir, "${safeId}.${stream.extension}")
                if (partFile.exists()) partFile.delete()
                fastDownloadStreamToFile(stream.url, stream.headers, partFile) { p ->
                    updateProgress(song.id, (p * 0.50f).coerceIn(0.05f, 0.50f), "Downloading audio...")
                }
                partFile
            }

            val encodedMp3 = File(tempDir, "out_${System.currentTimeMillis()}.mp3")
            try {
                updateProgress(song.id, 0.52f, "Encoding MP3...")
                val bitrate = when (quality) {
                    DownloadQuality.LOW -> 128
                    DownloadQuality.MEDIUM -> 160
                    DownloadQuality.HIGH -> 192
                }
                com.purpleglass.music.audio.Mp3Transcoder.transcodeToMp3(
                    sourceFile = srcFile,
                    destinationMp3 = encodedMp3,
                    title = song.title,
                    artist = song.artist,
                    startMs = 0L,
                    endMs = Long.MAX_VALUE,
                    bitrateKbps = bitrate,
                    onProgress = { pct ->
                        updateProgress(song.id, 0.52f + pct * 0.44f, "Encoding MP3...")
                    }
                )

                val cleanTitle = song.title.replace(Regex("[^a-zA-Z0-9 _-]"), "").trim()
                    .ifBlank { "NXTTrack_Audio" }
                    .take(50)
                val fileName = "${cleanTitle}.mp3"

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(android.provider.MediaStore.Audio.Media.TITLE, song.title)
                        put(android.provider.MediaStore.Audio.Media.ARTIST, song.artist)
                        put(android.provider.MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                        put(
                            android.provider.MediaStore.Audio.Media.RELATIVE_PATH,
                            "${android.os.Environment.DIRECTORY_MUSIC}/NXT Track"
                        )
                        put(android.provider.MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(android.provider.MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(
                        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: error("Could not save MP3 to Music folder")

                    resolver.openOutputStream(uri)?.use { out ->
                        encodedMp3.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Failed writing MP3 output")

                    values.clear()
                    values.put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC),
                        "NXT Track"
                    ).apply { mkdirs() }
                    val outFile = File(dir, fileName)
                    encodedMp3.copyTo(outFile, overwrite = true)
                    android.media.MediaScannerConnection.scanFile(
                        context,
                        arrayOf(outFile.absolutePath),
                        arrayOf("audio/mpeg"),
                        null
                    )
                }

                clearProgress(song.id)
                "Internal Storage/Music/NXT Track/$fileName"
            } finally {
                if (srcFile.parentFile == tempDir) srcFile.delete()
                encodedMp3.delete()
            }
        }.onFailure {
            clearProgress(song.id)
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun copyCachedTrackIfComplete(songId: String, destFile: File): Boolean {
        return runCatching {
            val cache = com.purpleglass.music.PurpleGlassApp.instance.mediaCache
            val candidateKeys = listOf(
                "track_${songId}_m4a",
                "track_${songId}_webm",
                "track_${songId}_opus",
                "track_$songId"
            )
            val matchedKeyAndLen = candidateKeys.firstNotNullOfOrNull { k ->
                val meta = cache.getContentMetadata(k)
                val len = androidx.media3.datasource.cache.ContentMetadata.getContentLength(meta)
                if (len > 0L && cache.getCachedBytes(k, 0L, len) >= len) k to len else null
            } ?: return@runCatching false

            val (key, contentLen) = matchedKeyAndLen

            val readOnlyFactory = androidx.media3.datasource.cache.CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(null)
            val ds = readOnlyFactory.createDataSource()
            val spec = androidx.media3.datasource.DataSpec.Builder()
                .setUri(android.net.Uri.parse("nxttrack://song/$songId"))
                .setKey(key)
                .build()
            ds.open(spec)
            try {
                FileOutputStream(destFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val r = ds.read(buf, 0, buf.size)
                        if (r == -1) break
                        out.write(buf, 0, r)
                    }
                }
            } finally {
                runCatching { ds.close() }
            }
            destFile.exists() && destFile.length() >= contentLen
        }.getOrDefault(false)
    }

    private suspend fun downloadParallelRanges(
        songId: String,
        url: String,
        headers: Map<String, String>,
        tempFile: File,
        totalBytes: Long
    ) = coroutineScope {
        RandomAccessFile(tempFile, "rw").use { raf ->
            raf.setLength(totalBytes)
        }

        val chunkSize = 512L * 1024L
        val ranges = mutableListOf<Pair<Long, Long>>()
        var start = 0L
        while (start < totalBytes) {
            val end = minOf(start + chunkSize - 1L, totalBytes - 1L)
            ranges.add(start to end)
            start = end + 1L
        }

        val downloadedCounter = AtomicLong(0L)
        val workerCount = 4
        val chunkQueue = java.util.concurrent.ConcurrentLinkedQueue(ranges)

        val workers = (0 until workerCount).map {
            async(Dispatchers.IO) {
                RandomAccessFile(tempFile, "rw").use { raf ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val range = chunkQueue.poll() ?: break
                        val req = Request.Builder()
                            .url(url)
                            .apply { headers.forEach { (k, v) -> header(k, v) } }
                            .header("Range", "bytes=${range.first}-${range.second}")
                            .build()

                        okHttpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) error("Chunk failed (HTTP ${resp.code})")
                            val stream = resp.body?.byteStream() ?: error("Empty chunk")
                            raf.seek(range.first)
                            while (true) {
                                val read = stream.read(buffer)
                                if (read == -1) break
                                raf.write(buffer, 0, read)
                                val done = downloadedCounter.addAndGet(read.toLong())
                                val pct = (done.toFloat() / totalBytes.toFloat()).coerceIn(0.06f, 0.98f)
                                updateProgress(songId, pct, "Saving offline...")
                            }
                        }
                    }
                }
            }
        }
        workers.awaitAll()
    }

    suspend fun fastDownloadStreamToFile(
        url: String,
        headers: Map<String, String> = emptyMap(),
        targetFile: File,
        onProgress: (Float) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        val effHeaders = headers.ifEmpty { mapOf("User-Agent" to STREAM_UA) }
        val probeReq = Request.Builder()
            .url(url)
            .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
            .header("Range", "bytes=0-0")
            .build()

        var totalBytes = -1L
        var supportsRange = false
        runCatching {
            okHttpClient.newCall(probeReq).execute().use { probeResp ->
                if (probeResp.code == 206) {
                    supportsRange = true
                    val contentRange = probeResp.header("Content-Range")
                    totalBytes = contentRange?.substringAfterLast("/")?.toLongOrNull() ?: -1L
                } else if (probeResp.isSuccessful) {
                    totalBytes = probeResp.body?.contentLength() ?: -1L
                }
            }
        }

        val okRange = if (supportsRange && totalBytes > 384L * 1024L) {
            runCatching {
                RandomAccessFile(targetFile, "rw").use { raf -> raf.setLength(totalBytes) }
                val chunkSize = 512L * 1024L
                val ranges = mutableListOf<Pair<Long, Long>>()
                var start = 0L
                while (start < totalBytes) {
                    val end = minOf(start + chunkSize - 1L, totalBytes - 1L)
                    ranges.add(start to end)
                    start = end + 1L
                }
                val downloadedCounter = AtomicLong(0L)
                val chunkQueue = java.util.concurrent.ConcurrentLinkedQueue(ranges)
                val workers = (0 until 6).map {
                    async(Dispatchers.IO) {
                        RandomAccessFile(targetFile, "rw").use { raf ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val range = chunkQueue.poll() ?: break
                                val req = Request.Builder()
                                    .url(url)
                                    .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
                                    .header("Range", "bytes=${range.first}-${range.second}")
                                    .build()
                                okHttpClient.newCall(req).execute().use { resp ->
                                    if (!resp.isSuccessful) error("Chunk failed (HTTP ${resp.code})")
                                    val stream = resp.body?.byteStream() ?: error("Empty chunk")
                                    raf.seek(range.first)
                                    while (true) {
                                        val read = stream.read(buffer)
                                        if (read == -1) break
                                        raf.write(buffer, 0, read)
                                        val done = downloadedCounter.addAndGet(read.toLong())
                                        onProgress((done.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                            }
                        }
                    }
                }
                workers.awaitAll()
            }.isSuccess
        } else {
            false
        }

        if (!okRange) {
            if (targetFile.exists()) targetFile.delete()
            val req = Request.Builder()
                .url(url)
                .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty audio")
                val total = body.contentLength()
                var downloaded = 0L
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }
    }

    private fun downloadSingleStream(
        songId: String,
        url: String,
        headers: Map<String, String>,
        tempFile: File
    ) {
        val req = Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()

        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
            val body = resp.body ?: error("Empty audio response")
            val total = body.contentLength()
            var downloaded = 0L

            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (total > 0) (downloaded.toFloat() / total).coerceIn(0.08f, 0.98f) else 0.5f
                        updateProgress(songId, pct, "Saving offline...")
                    }
                }
            }
        }
    }

    suspend fun downloadAudioFromLink(
        rawUrl: String,
        onStatus: (String) -> Unit = {}
    ): Result<ExtractedLinkAudio> = withContext(Dispatchers.IO) {
        val res = linkAudioExtractor.extractAndSave(rawUrl, prefs.downloadQuality.value, onStatus)
        res.onSuccess { extracted ->
            dao.upsertPreservingState(SongEntity.fromModel(extracted.song))
            dao.setDownloaded(
                id = extracted.song.id,
                localPath = extracted.outputFile.absolutePath,
                quality = extracted.song.downloadQuality ?: "Link Audio",
                sizeBytes = extracted.outputFile.length()
            )
        }
        res
    }

    suspend fun removeDownloadedSong(songId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getSongById(songId)
        entity?.localPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.setDownloaded(songId, null, null, 0L)
    }

    suspend fun deleteAllDownloadedSongs(): Long = withContext(Dispatchers.IO) {
        val bytes = calculateDownloadsSizeBytes()
        offlineVaultDir.listFiles()?.forEach { file ->
            if (file.name != ".nomedia") file.delete()
        }
        val linkDir = File(context.filesDir, "link_downloads")
        linkDir.listFiles()?.forEach { file ->
            if (file.name != ".nomedia") file.delete()
        }
        dao.clearAllDownloads()
        bytes
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearAppCache(): Long = withContext(Dispatchers.IO) {
        val bytes = calculateCacheSizeBytes()
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        runCatching {
            val imageLoader = Coil.imageLoader(context)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
        bytes
    }

    fun calculateDownloadsSizeBytes(): Long {
        val vaultBytes = offlineVaultDir.listFiles()
            ?.filter { it.isFile && it.name != ".nomedia" }
            ?.sumOf { it.length() } ?: 0L
        val linkBytes = File(context.filesDir, "link_downloads").listFiles()
            ?.filter { it.isFile && it.name != ".nomedia" }
            ?.sumOf { it.length() } ?: 0L
        return vaultBytes + linkBytes
    }

    fun calculateCacheSizeBytes(): Long {
        return dirSize(context.cacheDir)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun updateProgress(songId: String, progress: Float, status: String) {
        _downloadsInProgress.update { map ->
            map + (songId to DownloadProgress(songId, progress, status))
        }
    }

    private fun clearProgress(songId: String) {
        _downloadsInProgress.update { map -> map - songId }
    }

    fun getOkHttpClient(): OkHttpClient = okHttpClient

    companion object {
        private const val STREAM_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
