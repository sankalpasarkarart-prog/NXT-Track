package com.purpleglass.music.data.remote

import com.purpleglass.music.model.ArtistProfile
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.LyricLine
import com.purpleglass.music.model.RemotePlaylist
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ResolvedStream(
    val url: String,
    val bitrateKbps: Int,
    val isM4a: Boolean,
    val extension: String,
    val headers: Map<String, String> = emptyMap(),
    val resolvedAtMs: Long = System.currentTimeMillis()
) {
    fun isStillValid(): Boolean {
        if (System.currentTimeMillis() - resolvedAtMs > TimeUnit.MINUTES.toMillis(35)) return false
        val expMatch = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (expMatch != null) {
            val nowSec = System.currentTimeMillis() / 1000L
            if (expMatch - nowSec < 600L) return false
        }
        return true
    }
}

data class YtMusicLyricsPayload(
    val plainLyrics: String = "",
    val syncedLines: List<LyricLine> = emptyList(),
    val source: String = "YouTube Music"
) {
    val isAvailable: Boolean get() = syncedLines.isNotEmpty() || plainLyrics.isNotBlank()
}

data class SearchSuggestionBundle(
    val querySuggestions: List<String> = emptyList(),
    val quickMatches: List<Song> = emptyList()
)

data class SearchEverythingResult(
    val artists: List<ArtistProfile> = emptyList(),
    val playlists: List<RemotePlaylist> = emptyList(),
    val songs: List<Song> = emptyList()
)

data class RecommendationSection(
    val title: String,
    val subtitle: String,
    val songs: List<Song>
)

class YouTubeMusicEngine(
    private val client: OkHttpClient
) {
    init {
        if (NewPipe.getDownloader() == null) {
            NewPipe.init(NewPipeDownloaderImpl(client))
        }
    }

    private val streamCache = ConcurrentHashMap<String, ResolvedStream>()
    private val failedClientCooldownUntil = ConcurrentHashMap<String, Long>()

    fun markStreamClientFailed(streamUrl: String?) {
        if (streamUrl.isNullOrBlank()) return
        val clientTag = when {
            streamUrl.contains("c=ANDROID_VR", ignoreCase = true) -> "ANDROID_VR"
            streamUrl.contains("c=IOS", ignoreCase = true) -> "IOS"
            else -> return
        }
        // Cool down broken InnerTube client for 3 minutes so playback skips straight to healthy clients
        failedClientCooldownUntil[clientTag] = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(3)
    }

    private fun isClientCooledDown(clientTag: String): Boolean {
        val until = failedClientCooldownUntil[clientTag] ?: return false
        if (System.currentTimeMillis() >= until) {
            failedClientCooldownUntil.remove(clientTag)
            return false
        }
        return true
    }

    suspend fun getSearchSuggestions(query: String): SearchSuggestionBundle = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext SearchSuggestionBundle()

        coroutineScope {
            val ytmJob = async { runCatching { fetchYtMusicSuggestions(trimmed) }.getOrNull() }
            val autoJob = async { runCatching { fetchYouTubeAutocomplete(trimmed) }.getOrDefault(emptyList()) }

            val ytm = ytmJob.await()
            val auto = autoJob.await()

            val mergedQueries = ((ytm?.querySuggestions ?: emptyList()) + auto)
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .sortedByDescending { fuzzyScore(trimmed, it) }
                .take(8)

            val quickSongs = (ytm?.quickMatches ?: emptyList())
                .distinctBy { it.id }
                .sortedByDescending { max(fuzzyScore(trimmed, it.title), fuzzyScore(trimmed, "${it.title} ${it.artist}")) }
                .take(5)

            SearchSuggestionBundle(
                querySuggestions = mergedQueries,
                quickMatches = quickSongs
            )
        }
    }

    suspend fun searchEverything(query: String, limit: Int = 25): SearchEverythingResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext SearchEverythingResult()

        coroutineScope {
            val allJob = async { runCatching { searchGeneralEntities(trimmed) }.getOrNull() }
            val songsJob = async { runCatching { searchViaYtMusicInnerTube(trimmed, limit) }.getOrDefault(emptyList()) }
            val videosJob = async { runCatching { searchViaYtMusicVideos(trimmed, 14) }.getOrDefault(emptyList()) }
            val suggestJob = async { runCatching { fetchYtMusicSuggestions(trimmed) }.getOrNull() }
            val plJob = async { runCatching { searchYouTubePlaylists(trimmed) }.getOrDefault(emptyList()) }

            val general = allJob.await()
            val ytmSongs = songsJob.await()
            val ytmVideos = videosJob.await()
            val suggest = suggestJob.await()
            val extraPlaylists = plJob.await()

            val npFallback = if (ytmSongs.size + (general?.songs?.size ?: 0) < 8) {
                runCatching { searchViaNewPipe(trimmed, 12, appendOfficialAudio = false) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val mergedSongs = rankAndMergeSearchSongs(
                query = trimmed,
                quickMatches = suggest?.quickMatches.orEmpty(),
                topGeneralSongs = general?.songs.orEmpty(),
                ytmSongsShelf = ytmSongs,
                ytmVideosShelf = ytmVideos,
                newPipeFallback = npFallback,
                limit = limit
            )

            val artists = (general?.artists ?: emptyList()).distinctBy { it.browseId }.take(5)
            val playlists = ((general?.playlists ?: emptyList()) + extraPlaylists)
                .distinctBy { it.playlistId.ifBlank { it.browseId } }
                .take(12)

            SearchEverythingResult(
                artists = artists,
                playlists = playlists,
                songs = mergedSongs
            )
        }
    }

    suspend fun searchSongs(query: String, limit: Int = 25): List<Song> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        coroutineScope {
            val generalJob = async { runCatching { searchGeneralEntities(trimmed) }.getOrNull() }
            val ytmSongsJob = async { runCatching { searchViaYtMusicInnerTube(trimmed, limit) }.getOrDefault(emptyList()) }
            val ytmVideosJob = async { runCatching { searchViaYtMusicVideos(trimmed, 14) }.getOrDefault(emptyList()) }
            val suggestJob = async { runCatching { fetchYtMusicSuggestions(trimmed) }.getOrNull() }

            val general = generalJob.await()
            val ytmSongs = ytmSongsJob.await()
            val ytmVideos = ytmVideosJob.await()
            val suggest = suggestJob.await()

            val npFallback = if (ytmSongs.size + (general?.songs?.size ?: 0) < 6) {
                runCatching { searchViaNewPipe(trimmed, 12, appendOfficialAudio = false) }.getOrDefault(emptyList())
            } else emptyList()

            val ranked = rankAndMergeSearchSongs(
                query = trimmed,
                quickMatches = suggest?.quickMatches.orEmpty(),
                topGeneralSongs = general?.songs.orEmpty(),
                ytmSongsShelf = ytmSongs,
                ytmVideosShelf = ytmVideos,
                newPipeFallback = npFallback,
                limit = limit
            )
            if (ranked.isNotEmpty()) return@coroutineScope ranked

            runCatching { searchViaNewPipe(trimmed, limit, appendOfficialAudio = false) }.getOrDefault(emptyList())
        }
    }

    private fun rankAndMergeSearchSongs(
        query: String,
        quickMatches: List<Song>,
        topGeneralSongs: List<Song>,
        ytmSongsShelf: List<Song>,
        ytmVideosShelf: List<Song>,
        newPipeFallback: List<Song>,
        limit: Int
    ): List<Song> {
        val qLower = query.lowercase().trim()
        val derivativeTerms = listOf(
            "cover", "unplugged", "karaoke", "slowed", "reverb", "nightcore",
            "8d", "lofi", "lo-fi", "tribute", "tutorial", "reaction",
            "guitar cover", "piano cover", "instrumental", "status", "ringtone", "teaser"
        )
        val userWantsDerivative = derivativeTerms.any { qLower.contains(it) }

        val candidateScores = LinkedHashMap<String, Pair<Song, Double>>()

        fun addBatch(batch: List<Song>, baseBoost: Double, decay: Double) {
            batch.forEachIndexed { idx, song ->
                val tierScore = (baseBoost - idx * decay).coerceAtLeast(0.0)
                val existing = candidateScores[song.id]
                if (existing == null || tierScore > existing.second) {
                    val bestDuration = if (song.durationMs > 0L) song.durationMs else (existing?.first?.durationMs ?: 0L)
                    val merged = if (existing == null) song else song.copy(durationMs = bestDuration)
                    candidateScores[song.id] = merged to max(tierScore, existing?.second ?: 0.0)
                }
            }
        }

        // Preserve YTM Top Result & typing quickMatches authority so official songs never vanish after typing
        addBatch(quickMatches, baseBoost = 0.52, decay = 0.06)
        addBatch(topGeneralSongs, baseBoost = 0.46, decay = 0.04)
        addBatch(ytmSongsShelf, baseBoost = 0.36, decay = 0.022)
        addBatch(ytmVideosShelf, baseBoost = 0.24, decay = 0.018)
        addBatch(newPipeFallback, baseBoost = 0.18, decay = 0.015)

        if (candidateScores.isEmpty()) return emptyList()

        return candidateScores.values
            .map { (song, authorityBoost) ->
                val titleLower = song.title.lowercase()
                val artistLower = song.artist.lowercase()
                val titleMatch = fuzzyScore(qLower, titleLower)
                val combinedMatch = fuzzyScore(qLower, "$titleLower $artistLower")
                // Handle YouTube naming patterns like "Artist - Song Name" cleanly when searching only Song Name
                val dashRight = if (titleLower.contains(" - ")) {
                    titleLower.substringAfter(" - ").trim()
                } else ""
                val dashLeft = if (titleLower.contains(" - ")) {
                    titleLower.substringBefore(" - ").trim()
                } else ""
                val splitTitleMatch = if (dashRight.isNotEmpty()) {
                    max(fuzzyScore(qLower, dashRight), fuzzyScore(qLower, "$dashLeft $dashRight"))
                } else 0.0

                val relevance = max(max(titleMatch, combinedMatch), splitTitleMatch)

                var penalty = 0.0
                if (!userWantsDerivative) {
                    if (derivativeTerms.any { term -> titleLower.contains(term) }) {
                        penalty += 0.65
                    }
                    if (song.durationMs in 1L..48_000L) {
                        penalty += 0.35
                    }
                }
                var bonus = 0.0
                if (titleLower.contains("official audio") || titleLower.contains("official video") ||
                    titleLower.contains("official music video")
                ) {
                    bonus += 0.14
                }
                if (song.album.isNotBlank() && !userWantsDerivative) {
                    bonus += 0.08
                }

                val totalScore = (relevance * 0.95) + authorityBoost + bonus - penalty
                song to totalScore
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)
    }

    suspend fun findArtistAvatarUrl(artistName: String): String? = withContext(Dispatchers.IO) {
        val targetNorm = normalizeArtistForMatch(artistName)

        // 1. Official Deezer Artist Headshots (strict name check avoids mismatched singers/covers)
        val deezerUrl = runCatching {
            val enc = URLEncoder.encode(artistName, "UTF-8")
            val req = Request.Builder()
                .url("https://api.deezer.com/search/artist?q=$enc&limit=8")
                .header("User-Agent", CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string() ?: return@use null
                val arr = JSONObject(raw).optJSONArray("data") ?: return@use null
                var bestUrl: String? = null
                var bestScore = 0.0
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val candName = obj.optString("name").trim()
                    val pic = obj.optString("picture_big")
                        .ifBlank { obj.optString("picture_medium") }
                    if (candName.isBlank() || pic.isBlank() || pic.contains("/artist//")) continue
                    val candNorm = normalizeArtistForMatch(candName)
                    val score = when {
                        candNorm == targetNorm -> 1.0
                        fuzzyScore(targetNorm, candNorm) >= 0.86 -> fuzzyScore(targetNorm, candNorm)
                        else -> 0.0
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestUrl = pic
                    }
                }
                if (bestScore >= 0.86) bestUrl else null
            }
        }.getOrNull()
        if (!deezerUrl.isNullOrBlank()) return@withContext deezerUrl

        // 2. Fallback: YouTube Music Artists-Only Shelf with strict name verification (never random song covers!)
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("query", artistName)
            put("params", "EgWKAQIgAWoMEAMQBBAJEAoQBRAV")
        }
        val json = runCatching {
            postInnerTube("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
        }.getOrNull() ?: return@withContext null

        val artists = mutableListOf<ArtistProfile>()
        extractArtistsFromJson(json, artists)
        val matched = artists
            .filter { it.thumbnailUrl.isNotBlank() }
            .map { artist ->
                val candNorm = normalizeArtistForMatch(artist.name)
                val sc = if (candNorm == targetNorm) 1.0 else fuzzyScore(targetNorm, candNorm)
                artist to sc
            }
            .filter { it.second >= 0.85 }
            .maxByOrNull { it.second }
            ?.first

        matched?.thumbnailUrl
    }

    private fun normalizeArtistForMatch(raw: String): String {
        return raw.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    suspend fun fetchArtistProfile(artist: ArtistProfile): ArtistProfile = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", artist.browseId)
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false", payload)

        val songs = mutableListOf<Song>()
        val playlists = mutableListOf<RemotePlaylist>()
        var headerName = artist.name
        var subscribers = artist.subscribers
        var thumb = artist.thumbnailUrl

        if (json != null) {
            json.optJSONObject("header")?.optJSONObject("musicImmersiveHeaderRenderer")?.let { hdr ->
                readRunsText(hdr.optJSONObject("title")).takeIf { it.isNotBlank() }?.let { headerName = it }
                val sub = readRunsText(hdr.optJSONObject("subscriptionButton")?.optJSONObject("subscribeButtonRenderer")?.optJSONObject("subscriberCountText"))
                if (sub.isNotBlank()) subscribers = sub
                extractBestThumbnail(hdr.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail"))
                    ?.let { thumb = upgradeArtworkUrl(it) }
            }
            extractMusicItemsFromJson(json, songs)
            extractPlaylistsFromJson(json, playlists)
        }

        val finalSongs = songs.distinctBy { it.id }.ifEmpty {
            runCatching { searchSongs(headerName, limit = 18) }.getOrDefault(emptyList())
        }
        val finalPlaylists = playlists.distinctBy { it.playlistId.ifBlank { it.browseId } }.ifEmpty {
            runCatching { searchYouTubePlaylists(headerName) }.getOrDefault(emptyList())
        }

        artist.copy(
            name = headerName,
            subscribers = subscribers,
            thumbnailUrl = thumb,
            topSongs = finalSongs.take(25),
            playlists = finalPlaylists.take(12)
        )
    }

    suspend fun fetchRemotePlaylistTracks(playlist: RemotePlaylist): List<Song> = withContext(Dispatchers.IO) {
        val browseId = when {
            playlist.browseId.isNotBlank() -> playlist.browseId
            playlist.playlistId.startsWith("VL") -> playlist.playlistId
            playlist.playlistId.isNotBlank() -> "VL${playlist.playlistId}"
            else -> ""
        }

        if (browseId.isNotBlank()) {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
            }
            val json = postInnerTube("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false", payload)
            if (json != null) {
                val out = mutableListOf<Song>()
                extractMusicItemsFromJson(json, out)
                val distinct = out.distinctBy { it.id }
                if (distinct.isNotEmpty()) return@withContext distinct
            }
        }

        // Fallback via NewPipe YouTube playlist extractor
        val rawListId = playlist.playlistId.removePrefix("VL").ifBlank { playlist.browseId.removePrefix("VL") }
        if (rawListId.isNotBlank()) {
            val npSongs = runCatching {
                val ext = ServiceList.YouTube.getPlaylistExtractor("https://www.youtube.com/playlist?list=$rawListId")
                ext.fetchPage()
                ext.initialPage.items.filterIsInstance<StreamInfoItem>().mapNotNull { item ->
                    val videoId = extractVideoId(item.url) ?: return@mapNotNull null
                    val rawThumb = item.thumbnails.maxByOrNull { it.width }?.url
                        ?: "https://i.ytimg.com/vi/$videoId/sddefault.jpg"
                    Song(
                        id = videoId,
                        title = item.name ?: "Track",
                        artist = item.uploaderName ?: "YouTube Music",
                        durationMs = (item.duration.coerceAtLeast(0L)) * 1000L,
                        thumbnailUrl = upgradeArtworkUrl(rawThumb, videoId),
                        youtubeVideoId = videoId
                    )
                }
            }.getOrDefault(emptyList())
            if (npSongs.isNotEmpty()) return@withContext npSongs
        }

        emptyList()
    }

    suspend fun fetchYtMusicLyrics(videoId: String): YtMusicLyricsPayload? = withContext(Dispatchers.IO) {
        val nextPayload = JSONObject().apply {
            put("context", webRemixContext())
            put("videoId", videoId)
        }
        val nextJson = postInnerTube("https://music.youtube.com/youtubei/v1/next?prettyPrint=false", nextPayload)
            ?: return@withContext null

        val tabs = nextJson.optJSONObject("contents")
            ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
            ?.optJSONObject("tabbedRenderer")
            ?.optJSONObject("watchNextTabbedResultsRenderer")
            ?.optJSONArray("tabs") ?: return@withContext null

        var lyricsBrowseId: String? = null
        for (i in 0 until tabs.length()) {
            val tab = tabs.optJSONObject(i)?.optJSONObject("tabRenderer") ?: continue
            val title = tab.optString("title")
            val bId = tab.optJSONObject("endpoint")?.optJSONObject("browseEndpoint")?.optString("browseId")
            if (title.equals("Lyrics", ignoreCase = true) && !bId.isNullOrBlank()) {
                lyricsBrowseId = bId
                break
            }
        }
        if (lyricsBrowseId.isNullOrBlank()) return@withContext null

        val browsePayload = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", lyricsBrowseId)
        }
        val browseJson = postInnerTube("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false", browsePayload)
            ?: return@withContext null

        val timedLines = mutableListOf<LyricLine>()
        extractTimedLyrics(browseJson, timedLines)
        if (timedLines.isNotEmpty()) {
            return@withContext YtMusicLyricsPayload(
                syncedLines = timedLines.sortedBy { it.timeMs },
                source = "YouTube Music"
            )
        }

        val plain = extractLyricsText(browseJson)?.takeIf { it.isNotBlank() } ?: return@withContext null
        YtMusicLyricsPayload(plainLyrics = plain, source = "YouTube Music")
    }

    suspend fun fetchYouTubeCaptionsAsLyrics(videoId: String): List<LyricLine> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.60.19")
                    put("androidSdkVersion", 32)
                    put("hl", "en")
                    put("gl", "IN")
                })
            })
            put("videoId", videoId)
        }
        val json = postPlayerInnerTube(
            url = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            payload = payload,
            userAgent = ANDROID_VR_UA,
            clientName = "28",
            clientVersion = "1.60.19"
        ) ?: return@withContext emptyList()

        val tracks = json.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks") ?: return@withContext emptyList()

        var bestUrl: String? = null
        var bestScore = -1
        for (i in 0 until tracks.length()) {
            val t = tracks.optJSONObject(i) ?: continue
            val baseUrl = t.optString("baseUrl").takeIf { it.startsWith("http") } ?: continue
            val kind = t.optString("kind")
            if (kind.equals("asr", ignoreCase = true)) continue // skip noisy auto-captions
            val lang = t.optString("languageCode").lowercase()
            val name = readRunsText(t.optJSONObject("name")).lowercase()
            var score = 10
            if (lang.startsWith("en")) score += 5
            if (lang.startsWith("hi") || lang.startsWith("pa")) score += 4
            if (name.contains("lyric") || name.contains("sub") || t.optBoolean("isTranslatable", false)) score += 3
            if (score > bestScore) {
                bestScore = score
                bestUrl = baseUrl
            }
        }
        val capUrl = bestUrl ?: return@withContext emptyList()
        val json3Url = if (capUrl.contains("fmt=")) capUrl else "$capUrl&fmt=json3"
        val req = Request.Builder().url(json3Url).header("User-Agent", ANDROID_VR_UA).build()
        val bodyStr = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull() ?: return@withContext emptyList()

        val root = runCatching { JSONObject(bodyStr) }.getOrNull() ?: return@withContext emptyList()
        val events = root.optJSONArray("events") ?: return@withContext emptyList()
        val lines = mutableListOf<LyricLine>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val tStartMs = ev.optLong("tStartMs", -1L)
            if (tStartMs < 0L) continue
            val segs = ev.optJSONArray("segs") ?: continue
            val sb = StringBuilder()
            for (j in 0 until segs.length()) {
                sb.append(segs.optJSONObject(j)?.optString("utf8").orEmpty())
            }
            val cleaned = sb.toString()
                .replace("\n", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isBlank()) continue
            val lower = cleaned.lowercase()
            if (lower == "[music]" || lower == "[applause]" || lower == "(music)" || lower == "♪") continue
            lines.add(LyricLine(timeMs = tStartMs, text = cleaned))
        }
        if (lines.size >= 4) lines else emptyList()
    }

    suspend fun getUpNextRadio(videoId: String): List<Song> = withContext(Dispatchers.IO) {
        runCatching { getUpNextRecommendations(videoId) }.getOrDefault(emptyList())
    }

    suspend fun searchFallbackRadio(song: Song): List<Song> = withContext(Dispatchers.IO) {
        val artist = primaryArtist(song.artist)
        val queries = listOfNotNull(
            artist?.let { "$it top songs" },
            "${song.title} similar songs",
            "trending music hits"
        )
        for (q in queries) {
            val found = runCatching { searchViaYtMusicInnerTube(q, 16) }.getOrDefault(emptyList())
                .filter { it.id != song.id }
            if (found.isNotEmpty()) return@withContext found
        }
        runCatching { getYtMusicTrending() }.getOrDefault(emptyList()).filter { it.id != song.id }
    }

    suspend fun getPersonalizedHomeSections(
        recentSongs: List<Song>,
        likedSongs: List<Song>,
        blacklistedIds: Set<String> = emptySet()
    ): List<RecommendationSection> = withContext(Dispatchers.IO) {
        val sections = mutableListOf<RecommendationSection>()
        val excludedIds = recentSongs.take(8).map { it.id }.toSet() + blacklistedIds

        val artistWeights = mutableMapOf<String, Int>()
        likedSongs.forEach { song ->
            primaryArtist(song.artist)?.let { artist ->
                artistWeights[artist] = (artistWeights[artist] ?: 0) + 3
            }
        }
        recentSongs.forEach { song ->
            primaryArtist(song.artist)?.let { artist ->
                artistWeights[artist] = (artistWeights[artist] ?: 0) + 1
            }
        }
        val topArtists = artistWeights.entries.sortedByDescending { it.value }.map { it.key }
        val detectedLang = detectPreferredLanguage(likedSongs + recentSongs)

        coroutineScope {
            val seedSong = (likedSongs.firstOrNull() ?: recentSongs.firstOrNull())
            val radioDeferred = async {
                val vid = seedSong?.effectiveVideoId
                if (vid != null) {
                    runCatching { getUpNextRecommendations(vid) }.getOrDefault(emptyList())
                } else {
                    runCatching { getYtMusicTrending() }.getOrDefault(emptyList())
                }
            }

            val topArtist = topArtists.firstOrNull()
            val artistDeferred = async {
                if (topArtist != null) {
                    runCatching { searchViaYtMusicInnerTube("$topArtist best songs", 14) }
                        .getOrDefault(emptyList())
                } else emptyList()
            }

            val langDeferred = async {
                val query = when (detectedLang) {
                    "Hindi" -> "top hindi romantic chill songs latest"
                    "Punjabi" -> "trending punjabi hits songs"
                    "South Indian" -> "trending tamil telugu hit songs"
                    "Bengali" -> "best bengali modern songs"
                    "K-Pop" -> "trending kpop hits songs"
                    "Latin" -> "latin pop hits reggaeton"
                    else -> if (recentSongs.isEmpty()) "trending pop indie chill songs" else "popular music hits 2026"
                }
                runCatching { searchViaYtMusicInnerTube(query, 14) }.getOrDefault(emptyList())
            }

            val radioSongs = radioDeferred.await()
                .filterNot { it.id in excludedIds }
                .distinctBy { it.id }
            if (radioSongs.isNotEmpty()) {
                sections.add(
                    RecommendationSection(
                        title = if (seedSong != null) "Picked For Your Taste" else "Fresh Music Mix",
                        subtitle = if (seedSong != null) "Based on ${seedSong.title}" else "Curated from YouTube Music",
                        songs = radioSongs.take(15)
                    )
                )
            }

            val artistSongs = artistDeferred.await()
                .filterNot { it.id in excludedIds }
                .distinctBy { it.id }
            if (topArtist != null && artistSongs.isNotEmpty()) {
                sections.add(
                    RecommendationSection(
                        title = "Because You Like $topArtist",
                        subtitle = "Top tracks & similar sound",
                        songs = artistSongs.take(14)
                    )
                )
            }

            val langSongs = langDeferred.await()
                .filterNot { it.id in excludedIds }
                .distinctBy { it.id }
            if (langSongs.isNotEmpty()) {
                val title = if (detectedLang != null) "$detectedLang Vibes For You" else "Discover Weekly Mood"
                val subtitle = if (detectedLang != null) "Tailored to your $detectedLang listening" else "Explore new tracks"
                sections.add(
                    RecommendationSection(
                        title = title,
                        subtitle = subtitle,
                        songs = langSongs.take(14)
                    )
                )
            }
        }

        if (sections.isEmpty()) {
            val fallback = runCatching { getYtMusicTrending() }.getOrDefault(emptyList())
                .ifEmpty { runCatching { searchViaYtMusicInnerTube("top songs official audio", 16) }.getOrDefault(emptyList()) }
                .filterNot { it.id in blacklistedIds }
            if (fallback.isNotEmpty()) {
                sections.add(
                    RecommendationSection(
                        title = "Recommended For You",
                        subtitle = "Curated from YouTube Music",
                        songs = fallback
                    )
                )
            }
        }

        sections
    }

    fun invalidateStreamCache(videoId: String) {
        val prefix = "$videoId:"
        streamCache.keys.filter { it.startsWith(prefix) }.forEach { streamCache.remove(it) }
    }

    suspend fun findAlternateVideoId(song: Song, excludeVideoId: String?): String? = withContext(Dispatchers.IO) {
        val query = "${song.title} ${song.artist}".trim()
        val candidates = (
            runCatching { searchViaYtMusicInnerTube(query, 6) }.getOrDefault(emptyList()) +
                runCatching { searchViaNewPipe("$query official audio", 4) }.getOrDefault(emptyList())
            )
            .mapNotNull { it.effectiveVideoId }
            .distinct()
        candidates.firstOrNull { it != excludeVideoId }
    }

    suspend fun resolvePlayableVideoId(song: Song): String? = withContext(Dispatchers.IO) {
        song.effectiveVideoId?.let { return@withContext it }
        val query = "${song.title} ${song.artist}".trim()
        val found = searchViaYtMusicInnerTube(query, 5).firstOrNull()
            ?: searchViaNewPipe(query, 3).firstOrNull()
        found?.effectiveVideoId
    }

    suspend fun resolveStreamUrl(
        videoId: String,
        quality: DownloadQuality = DownloadQuality.HIGH,
        preferM4a: Boolean = false,
        forceRefresh: Boolean = false,
        avoidExtension: String? = null,
        preferNewPipeFallback: Boolean = false
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val cacheKey = "$videoId:${quality.name}:$preferM4a:${avoidExtension.orEmpty()}:$preferNewPipeFallback"
        if (!forceRefresh) {
            streamCache[cacheKey]?.let { cached ->
                if (cached.isStillValid()) {
                    return@withContext cached
                } else {
                    streamCache.remove(cacheKey)
                }
            }
        } else {
            invalidateStreamCache(videoId)
        }

        // 1. Fast InnerTube direct player API (unless caller explicitly requested NewPipe fallback)
        if (!preferNewPipeFallback) {
            val fastStream = resolveViaInnerTubePlayer(
                videoId = videoId,
                quality = quality,
                preferM4a = preferM4a,
                avoidExtension = avoidExtension
            )
            if (fastStream != null) {
                streamCache[cacheKey] = fastStream
                return@withContext fastStream
            }
        }

        // 2. NewPipeExtractor full watch-page + JS signature decipher (most resilient fallback)
        val info = runCatching {
            StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        }.getOrNull() ?: if (preferNewPipeFallback) {
            // Last resort if NewPipe returned null: try InnerTube anyway
            val fallbackIt = resolveViaInnerTubePlayer(
                videoId = videoId,
                quality = quality,
                preferM4a = preferM4a,
                avoidExtension = avoidExtension
            )
            if (fallbackIt != null) streamCache[cacheKey] = fallbackIt
            return@withContext fallbackIt
        } else {
            return@withContext null
        }

        val allAudioStreams = info.audioStreams.filter {
            it.content.isNotBlank() && it.content.startsWith("http", ignoreCase = true)
        }
        if (allAudioStreams.isEmpty()) return@withContext null

        val progressiveStreams = allAudioStreams.filterNot {
            it.content.contains(".m3u8", ignoreCase = true) ||
                it.content.contains("/manifest/", ignoreCase = true) ||
                it.content.contains("mime=application", ignoreCase = true)
        }.ifEmpty { allAudioStreams }

        val candidatePool = if (!avoidExtension.isNullOrBlank()) {
            progressiveStreams.filterNot {
                val suffix = it.format?.suffix ?: if (it.format == MediaFormat.M4A) "m4a" else "webm"
                suffix.equals(avoidExtension, ignoreCase = true)
            }.ifEmpty { progressiveStreams }
        } else {
            progressiveStreams
        }

        val chosen = pickBestStream(candidatePool, quality, preferM4a)
        val isM4a = chosen.format == MediaFormat.M4A || chosen.format?.suffix?.equals("m4a", true) == true
        val ext = chosen.format?.suffix ?: if (isM4a) "m4a" else "webm"
        val headers = buildHeadersForStreamUrl(chosen.content)

        val resolved = ResolvedStream(
            url = chosen.content,
            bitrateKbps = chosen.averageBitrate.coerceAtLeast(64),
            isM4a = isM4a,
            extension = ext,
            headers = headers
        )
        streamCache[cacheKey] = resolved
        resolved
    }

    private data class DirectFormatCandidate(
        val url: String,
        val bitrateKbps: Int,
        val isM4a: Boolean,
        val extension: String,
        val isDefaultTrack: Boolean
    )

    private fun resolveViaInnerTubePlayer(
        videoId: String,
        quality: DownloadQuality,
        preferM4a: Boolean,
        avoidExtension: String?
    ): ResolvedStream? {
        // Try non-cooled-down clients first: ANDROID_VR, then IOS (current versions)
        val allClients = listOf(
            Triple("ANDROID_VR", "1.62.27", "28") to ANDROID_VR_UA,
            Triple("IOS", "20.10.4", "5") to IOS_UA
        )
        val clients = allClients.filterNot { isClientCooledDown(it.first.first) }
        if (clients.isEmpty()) return null
        for ((meta, ua) in clients) {
            val (cName, cVer, cId) = meta
            val clientObj = JSONObject().apply {
                put("clientName", cName)
                put("clientVersion", cVer)
                put("hl", "en")
                put("gl", "US")
                if (cName == "ANDROID_VR") {
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("androidSdkVersion", 32)
                } else {
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.3.2.22D82")
                }
            }
            val payload = JSONObject().apply {
                put("context", JSONObject().apply { put("client", clientObj) })
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            val json = postPlayerInnerTube(
                url = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                payload = payload,
                userAgent = ua,
                clientName = cId,
                clientVersion = cVer
            ) ?: continue

            val status = json.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
            if (status != "OK" && status != "CONTENT_CHECK_REQUIRED") continue

            val adaptive = json.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: continue
            val candidates = mutableListOf<DirectFormatCandidate>()
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType").lowercase()
                if (!mime.startsWith("audio/")) continue
                val streamUrl = fmt.optString("url")
                if (streamUrl.isBlank() || !streamUrl.startsWith("http", ignoreCase = true)) continue
                if (streamUrl.contains(".m3u8", ignoreCase = true) ||
                    streamUrl.contains("/manifest/", ignoreCase = true)
                ) continue

                val isM4a = mime.contains("mp4") || mime.contains("m4a")
                val ext = when {
                    isM4a -> "m4a"
                    mime.contains("webm") -> "webm"
                    mime.contains("opus") -> "opus"
                    else -> "webm"
                }
                val bitrateBps = fmt.optInt("averageBitrate", 0).takeIf { it > 0 }
                    ?: fmt.optInt("bitrate", 128_000)
                val isDefault = fmt.optJSONObject("audioTrack")?.optBoolean("audioIsDefault", true) ?: true
                candidates.add(
                    DirectFormatCandidate(
                        url = streamUrl,
                        bitrateKbps = (bitrateBps / 1000).coerceAtLeast(48),
                        isM4a = isM4a,
                        extension = ext,
                        isDefaultTrack = isDefault
                    )
                )
            }
            if (candidates.isEmpty()) continue

            val defaultPool = candidates.filter { it.isDefaultTrack }.ifEmpty { candidates }
            val extFiltered = if (!avoidExtension.isNullOrBlank()) {
                defaultPool.filterNot { it.extension.equals(avoidExtension, ignoreCase = true) }.ifEmpty { defaultPool }
            } else {
                defaultPool
            }
            val formatPool = if (preferM4a) {
                extFiltered.filter { it.isM4a }.ifEmpty { extFiltered }
            } else {
                extFiltered
            }
            val chosen = when (quality) {
                DownloadQuality.HIGH -> formatPool.maxByOrNull { it.bitrateKbps } ?: formatPool.first()
                DownloadQuality.MEDIUM -> formatPool.minByOrNull { abs(it.bitrateKbps - 128) } ?: formatPool.first()
                DownloadQuality.LOW -> formatPool.minByOrNull { abs(it.bitrateKbps - 64) } ?: formatPool.first()
            }
            return ResolvedStream(
                url = chosen.url,
                bitrateKbps = chosen.bitrateKbps,
                isM4a = chosen.isM4a,
                extension = chosen.extension,
                headers = mapOf("User-Agent" to ua)
            )
        }
        return null
    }

    private fun buildHeadersForStreamUrl(url: String): Map<String, String> {
        return when {
            url.contains("c=IOS", ignoreCase = true) -> mapOf("User-Agent" to IOS_UA)
            url.contains("c=ANDROID_VR", ignoreCase = true) -> mapOf("User-Agent" to ANDROID_VR_UA)
            url.contains("c=VISIONOS", ignoreCase = true) -> mapOf(
                "User-Agent" to "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.6.0 Safari/605.1.15"
            )
            url.contains("c=ANDROID", ignoreCase = true) -> mapOf(
                "User-Agent" to "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"
            )
            else -> mapOf(
                "User-Agent" to CHROME_UA,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )
        }
    }

    private fun postPlayerInnerTube(
        url: String,
        payload: JSONObject,
        userAgent: String,
        clientName: String,
        clientVersion: String
    ): JSONObject? {
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", userAgent)
            .header("X-YouTube-Client-Name", clientName)
            .header("X-YouTube-Client-Version", clientVersion)
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val str = resp.body?.string() ?: return@use null
                JSONObject(str)
            }
        }.getOrNull()
    }

    private fun pickBestStream(
        streams: List<AudioStream>,
        quality: DownloadQuality,
        preferM4a: Boolean
    ): AudioStream {
        val pool = if (preferM4a) {
            streams.filter { it.format == MediaFormat.M4A }.ifEmpty { streams }
        } else {
            streams
        }

        return when (quality) {
            DownloadQuality.HIGH -> pool.maxByOrNull { it.averageBitrate } ?: pool.first()
            DownloadQuality.MEDIUM -> pool.minByOrNull { abs(it.averageBitrate - 128) } ?: pool.first()
            DownloadQuality.LOW -> pool.minByOrNull { abs(it.averageBitrate - 64) } ?: pool.first()
        }
    }

    private fun searchGeneralEntities(query: String): SearchEverythingResult {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("query", query)
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return SearchEverythingResult()

        val artists = mutableListOf<ArtistProfile>()
        val playlists = mutableListOf<RemotePlaylist>()
        val songs = mutableListOf<Song>()

        extractArtistsFromJson(json, artists)
        extractPlaylistsFromJson(json, playlists)
        extractMusicItemsFromJson(json, songs)

        return SearchEverythingResult(artists, playlists, songs)
    }

    private fun searchYouTubePlaylists(query: String): List<RemotePlaylist> {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgeKAQQoAEAB") // Community playlists filter on YT Music
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return emptyList()

        val playlists = mutableListOf<RemotePlaylist>()
        extractPlaylistsFromJson(json, playlists)
        return playlists.distinctBy { it.playlistId.ifBlank { it.browseId } }
    }

    private fun fetchYtMusicSuggestions(query: String): SearchSuggestionBundle {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("input", query)
        }
        val json = postInnerTube(
            "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false",
            payload
        ) ?: return SearchSuggestionBundle()

        val suggestions = mutableListOf<String>()
        val songs = mutableListOf<Song>()

        val contents = json.optJSONArray("contents") ?: return SearchSuggestionBundle()
        for (i in 0 until contents.length()) {
            val section = contents.optJSONObject(i)
                ?.optJSONObject("searchSuggestionsSectionRenderer")
                ?.optJSONArray("contents") ?: continue
            for (j in 0 until section.length()) {
                val entry = section.optJSONObject(j) ?: continue
                entry.optJSONObject("searchSuggestionRenderer")?.let { sr ->
                    val text = readRunsText(sr.optJSONObject("suggestion"))
                    if (text.isNotBlank()) suggestions.add(text)
                }
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { mr ->
                    parseResponsiveListItem(mr)?.let(songs::add)
                }
            }
        }
        return SearchSuggestionBundle(suggestions, songs)
    }

    private fun fetchYouTubeAutocomplete(query: String): List<String> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&q=$encoded"
        val req = Request.Builder().url(url).header("User-Agent", CHROME_UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body?.string() ?: return emptyList()
            val start = raw.indexOf('[')
            val end = raw.lastIndexOf(']')
            if (start == -1 || end <= start) return emptyList()
            val arr = JSONArray(raw.substring(start, end + 1))
            val inner = arr.optJSONArray(1) ?: return emptyList()
            return buildList {
                for (i in 0 until inner.length()) {
                    val item = inner.optJSONArray(i)?.optString(0)?.trim().orEmpty()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
    }

    fun searchYtMusicTracks(query: String, limit: Int = 14): List<Song> =
        searchViaYtMusicInnerTube(query, limit)

    fun searchYtMusicVideoTracks(query: String, limit: Int = 10): List<Song> =
        searchViaYtMusicVideos(query, limit)

    private fun searchViaYtMusicInnerTube(query: String, limit: Int): List<Song> {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgWKAQIIAWoMEAMQBBAJEAoQBRAV")
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return emptyList()

        val results = mutableListOf<Song>()
        extractMusicItemsFromJson(json, results)
        return results.distinctBy { it.id }.take(limit)
    }

    private fun searchViaYtMusicVideos(query: String, limit: Int): List<Song> {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("query", query)
            put("params", "EgWKAQIQAWoMEAMQBBAJEAoQBRAV")
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return emptyList()

        val results = mutableListOf<Song>()
        extractMusicItemsFromJson(json, results)
        return results.distinctBy { it.id }.take(limit)
    }

    private fun getUpNextRecommendations(videoId: String): List<Song> {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("videoId", videoId)
            put("playlistId", "RDAMVM$videoId")
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/next?prettyPrint=false", payload)
            ?: return emptyList()

        val results = mutableListOf<Song>()
        extractPlaylistPanelItems(json, results)
        return results.filter { it.id != videoId }.distinctBy { it.id }.take(20)
    }

    private fun getYtMusicTrending(): List<Song> {
        val payload = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", "FEmusic_explore")
        }
        val json = postInnerTube("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false", payload)
            ?: return emptyList()

        val results = mutableListOf<Song>()
        extractMusicItemsFromJson(json, results)
        if (results.size >= 8) return results.distinctBy { it.id }.take(20)

        val homePayload = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", "FEmusic_home")
        }
        postInnerTube("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false", homePayload)
            ?.let { extractMusicItemsFromJson(it, results) }
        return results.distinctBy { it.id }.take(20)
    }

    private fun searchViaNewPipe(
        query: String,
        limit: Int,
        appendOfficialAudio: Boolean = true
    ): List<Song> {
        val q = if (appendOfficialAudio) "$query official audio" else query
        val extractor = ServiceList.YouTube.getSearchExtractor(q)
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .take(limit)
            .mapNotNull { item ->
                val videoId = extractVideoId(item.url) ?: return@mapNotNull null
                val rawThumb = item.thumbnails.maxByOrNull { it.width }?.url
                    ?: "https://i.ytimg.com/vi/$videoId/sddefault.jpg"
                Song(
                    id = videoId,
                    title = item.name ?: "Unknown Track",
                    artist = item.uploaderName ?: "YouTube Music",
                    durationMs = (item.duration.coerceAtLeast(0L)) * 1000L,
                    thumbnailUrl = upgradeArtworkUrl(rawThumb, videoId),
                    youtubeVideoId = videoId
                )
            }
    }

    private fun postInnerTube(url: String, payload: JSONObject): JSONObject? {
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", CHROME_UA)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", "1.20240724.01.00")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val str = resp.body?.string() ?: return null
            return runCatching { JSONObject(str) }.getOrNull()
        }
    }

    private fun webRemixContext(): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20240724.01.00")
            put("hl", "en")
            put("gl", "IN")
        })
    }

    private fun extractArtistsFromJson(node: Any?, out: MutableList<ArtistProfile>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseArtistItem(node.getJSONObject("musicResponsiveListItemRenderer"))?.let(out::add)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer") {
                        extractArtistsFromJson(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractArtistsFromJson(node.opt(i), out)
                }
            }
        }
    }

    private fun extractPlaylistsFromJson(node: Any?, out: MutableList<RemotePlaylist>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseResponsivePlaylist(node.getJSONObject("musicResponsiveListItemRenderer"))?.let(out::add)
                }
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowPlaylist(node.getJSONObject("musicTwoRowItemRenderer"))?.let(out::add)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer" && key != "musicTwoRowItemRenderer") {
                        extractPlaylistsFromJson(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractPlaylistsFromJson(node.opt(i), out)
                }
            }
        }
    }

    private fun extractTimedLyrics(node: Any?, out: MutableList<LyricLine>) {
        when (node) {
            is JSONObject -> {
                if (node.has("timedLyricsModel")) {
                    val data = node.getJSONObject("timedLyricsModel").optJSONArray("timedLyricsData")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val item = data.optJSONObject(i) ?: continue
                            val line = item.optString("lyricLine").trim()
                            val startMs = item.optJSONObject("cueRange")?.optLong("startTimeMilliseconds", -1L) ?: -1L
                            if (line.isNotBlank() && startMs >= 0L) {
                                out.add(LyricLine(timeMs = startMs, text = line))
                            }
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    extractTimedLyrics(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractTimedLyrics(node.opt(i), out)
                }
            }
        }
    }

    private fun extractLyricsText(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("musicDescriptionShelfRenderer")) {
                    val text = readRunsText(node.getJSONObject("musicDescriptionShelfRenderer").optJSONObject("description"))
                    if (text.isNotBlank()) return text
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val res = extractLyricsText(node.opt(keys.next()))
                    if (!res.isNullOrBlank()) return res
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val res = extractLyricsText(node.opt(i))
                    if (!res.isNullOrBlank()) return res
                }
            }
        }
        return null
    }

    private fun parseArtistItem(item: JSONObject): ArtistProfile? {
        val nav = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint") ?: return null
        val browseId = nav.optString("browseId").takeIf { it.isNotBlank() } ?: return null
        val pageType = nav.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType").orEmpty()

        if (pageType != "MUSIC_PAGE_TYPE_ARTIST" && !browseId.startsWith("UC")) return null

        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        val name = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let(::readRunsText)
            ?.takeIf { it.isNotBlank() } ?: return null

        val subText = flexColumns.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let(::readRunsText).orEmpty()

        val thumb = extractBestThumbnail(
            item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )?.let { upgradeArtworkUrl(it) }.orEmpty()

        return ArtistProfile(
            browseId = browseId,
            name = name,
            subscribers = subText,
            thumbnailUrl = thumb
        )
    }

    private fun parseResponsivePlaylist(item: JSONObject): RemotePlaylist? {
        val nav = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint") ?: return null
        val browseId = nav.optString("browseId").takeIf { it.isNotBlank() } ?: return null
        val pageType = nav.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType").orEmpty()

        if (pageType != "MUSIC_PAGE_TYPE_PLAYLIST" && !browseId.startsWith("VL") && !browseId.startsWith("MPRE")) {
            return null
        }

        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        val title = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let(::readRunsText)
            ?.takeIf { it.isNotBlank() } ?: return null

        val sub = flexColumns.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let(::readRunsText).orEmpty()

        val parts = sub.split("•").map { it.trim() }.filter { it.isNotBlank() }
        val author = parts.firstOrNull { !it.equals("Playlist", true) && !it.equals("Album", true) }.orEmpty()
        val count = parts.lastOrNull { it.contains("song", true) || it.contains("track", true) }.orEmpty()

        val thumb = extractBestThumbnail(
            item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )?.let { upgradeArtworkUrl(it) }.orEmpty()

        return RemotePlaylist(
            browseId = browseId,
            playlistId = browseId.removePrefix("VL"),
            title = title,
            author = author.ifBlank { "YouTube Music" },
            trackCountText = count,
            thumbnailUrl = thumb
        )
    }

    private fun parseTwoRowPlaylist(item: JSONObject): RemotePlaylist? {
        val nav = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint") ?: return null
        val browseId = nav.optString("browseId").takeIf { it.isNotBlank() } ?: return null
        if (!browseId.startsWith("VL") && !browseId.startsWith("MPRE")) return null

        val title = readRunsText(item.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val subtitle = readRunsText(item.optJSONObject("subtitle"))
        val thumb = extractBestThumbnail(
            item.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )?.let { upgradeArtworkUrl(it) }.orEmpty()

        return RemotePlaylist(
            browseId = browseId,
            playlistId = browseId.removePrefix("VL"),
            title = title,
            author = subtitle,
            thumbnailUrl = thumb
        )
    }

    private fun extractMusicItemsFromJson(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseResponsiveListItem(node.getJSONObject("musicResponsiveListItemRenderer"))?.let(out::add)
                }
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowItem(node.getJSONObject("musicTwoRowItemRenderer"))?.let(out::add)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "musicResponsiveListItemRenderer" && key != "musicTwoRowItemRenderer") {
                        extractMusicItemsFromJson(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractMusicItemsFromJson(node.opt(i), out)
                }
            }
        }
    }

    private fun extractPlaylistPanelItems(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                if (node.has("playlistPanelVideoRenderer")) {
                    parsePanelVideo(node.getJSONObject("playlistPanelVideoRenderer"))?.let(out::add)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "playlistPanelVideoRenderer") {
                        extractPlaylistPanelItems(node.opt(key), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractPlaylistPanelItems(node.opt(i), out)
                }
            }
        }
    }

    private fun parseResponsiveListItem(item: JSONObject): Song? {
        val videoId = item.optJSONObject("playlistItemData")?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: item.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.isNotBlank() }
            ?: return null

        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        val title = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let(::readRunsText)
            ?.takeIf { it.isNotBlank() } ?: return null

        val subtitleRuns = flexColumns.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")

        var artist = "YouTube Music"
        var album = ""
        var durationMs = 0L

        if (subtitleRuns != null) {
            val parts = mutableListOf<String>()
            for (i in 0 until subtitleRuns.length()) {
                val text = subtitleRuns.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                if (text.isNotEmpty() && text != "•" && text != "·" && text != "&" && text != ",") {
                    parts.add(text)
                }
            }
            val filtered = parts.filterNot {
                it.equals("Song", true) || it.equals("Video", true) || it.contains("plays", true) || it.contains("views", true)
            }
            val durationCandidate = filtered.lastOrNull { parseDurationMs(it) > 0L }
            if (durationCandidate != null) {
                durationMs = parseDurationMs(durationCandidate)
            }
            val nonDuration = filtered.filter { it != durationCandidate }
            if (nonDuration.isNotEmpty()) artist = nonDuration.first()
            if (nonDuration.size > 1) album = nonDuration[1]
        }

        val rawThumb = extractBestThumbnail(
            item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        ) ?: "https://i.ytimg.com/vi/$videoId/sddefault.jpg"

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            thumbnailUrl = upgradeArtworkUrl(rawThumb, videoId),
            youtubeVideoId = videoId
        )
    }

    private fun parseTwoRowItem(item: JSONObject): Song? {
        val watchEndpoint = item.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")
            ?: return null
        val videoId = watchEndpoint.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = readRunsText(item.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val subtitle = readRunsText(item.optJSONObject("subtitle"))
        val artist = subtitle.split("•").lastOrNull()?.trim()?.ifBlank { "YouTube Music" } ?: "YouTube Music"
        val rawThumb = extractBestThumbnail(
            item.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        ) ?: "https://i.ytimg.com/vi/$videoId/sddefault.jpg"

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = upgradeArtworkUrl(rawThumb, videoId),
            youtubeVideoId = videoId
        )
    }

    private fun parsePanelVideo(item: JSONObject): Song? {
        val videoId = item.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = readRunsText(item.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val artist = readRunsText(item.optJSONObject("longBylineText"))
            .split("•").firstOrNull()?.trim()?.ifBlank { "YouTube Music" } ?: "YouTube Music"
        val durationMs = parseDurationMs(readRunsText(item.optJSONObject("lengthText")))
        val rawThumb = extractBestThumbnail(item.optJSONObject("thumbnail"))
            ?: "https://i.ytimg.com/vi/$videoId/sddefault.jpg"

        return Song(
            id = videoId,
            title = title,
            artist = artist,
            durationMs = durationMs,
            thumbnailUrl = upgradeArtworkUrl(rawThumb, videoId),
            youtubeVideoId = videoId
        )
    }

    private fun readRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val runs = obj.optJSONArray("runs") ?: return obj.optString("simpleText", "")
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun extractBestThumbnail(thumbnailObj: JSONObject?): String? {
        val arr = thumbnailObj?.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val w = t.optInt("width", 0)
            val u = t.optString("url")
            if (u.isNotBlank() && w >= bestWidth) {
                bestWidth = w
                bestUrl = u
            }
        }
        return bestUrl
    }

    private fun parseDurationMs(text: String): Long {
        val trimmed = text.trim()
        val parts = trimmed.split(":")
        if (parts.size !in 2..3) return 0L
        val nums = parts.mapNotNull { it.toLongOrNull() }
        if (nums.size != parts.size) return 0L
        val seconds = if (nums.size == 2) nums[0] * 60 + nums[1] else nums[0] * 3600 + nums[1] * 60 + nums[2]
        return seconds * 1000L
    }

    private fun extractVideoId(url: String): String? {
        val regex = Regex("[?&]v=([a-zA-Z0-9_-]{11})")
        return regex.find(url)?.groupValues?.getOrNull(1)
    }

    private fun primaryArtist(raw: String): String? {
        val cleaned = raw.split(",", "&", "•", "feat.", "ft.", "x ").firstOrNull()?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned.equals("YouTube Music", true) || cleaned.equals("Spotify Artist", true)) {
            return null
        }
        return cleaned
    }

    private fun detectPreferredLanguage(songs: List<Song>): String? {
        if (songs.isEmpty()) return null
        val scores = mutableMapOf<String, Int>()
        songs.forEach { song ->
            val blob = "${song.title} ${song.artist}".lowercase()
            when {
                blob.any { it in '\u0900'..'\u097F' } ||
                    listOf("arijit", "pritam", "atif", "shreya", "jubin", "tum", "dil", "ishq", "pyaar", "mere", "tere", "sanam", "kesariya", "bollywood", "hindi")
                        .any { blob.contains(it) } -> scores["Hindi"] = (scores["Hindi"] ?: 0) + 1

                blob.any { it in '\u0A00'..'\u0A7F' } ||
                    listOf("diljit", "sidhu", "ap dhillon", "karan aujla", "shubh", "talwiinder", "punjabi")
                        .any { blob.contains(it) } -> scores["Punjabi"] = (scores["Punjabi"] ?: 0) + 1

                blob.any { it in '\u0B80'..'\u0CFF' } ||
                    listOf("anirudh", "ar rahman", "sid sriram", "thaman", "tamil", "telugu")
                        .any { blob.contains(it) } -> scores["South Indian"] = (scores["South Indian"] ?: 0) + 1

                blob.any { it in '\u0980'..'\u09FF' } ||
                    listOf("bengali", "anupam", "fossils", "rabindra")
                        .any { blob.contains(it) } -> scores["Bengali"] = (scores["Bengali"] ?: 0) + 1

                blob.any { it in '\uAC00'..'\uD7AF' } ||
                    listOf("bts", "blackpink", "jungkook", "newjeans", "stray kids", "kpop")
                        .any { blob.contains(it) } -> scores["K-Pop"] = (scores["K-Pop"] ?: 0) + 1

                listOf("karol g", "bad bunny", "feid", "shakira", "reggaeton")
                    .any { blob.contains(it) } -> scores["Latin"] = (scores["Latin"] ?: 0) + 1
            }
        }
        return scores.maxByOrNull { it.value }?.key
    }

    companion object {
        private const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private const val ANDROID_VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/132.0.6808.3)"
        private const val IOS_UA =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

        fun upgradeArtworkUrl(rawUrl: String, videoId: String? = null): String {
            if (rawUrl.isBlank()) {
                return if (!videoId.isNullOrBlank()) "https://i.ytimg.com/vi/$videoId/sddefault.jpg" else ""
            }
            return when {
                rawUrl.contains("lh3.googleusercontent.com") || rawUrl.contains("yt3.ggpht.com") -> {
                    when {
                        Regex("=w\\d+-h\\d+.*").containsMatchIn(rawUrl) ->
                            rawUrl.replace(Regex("=w\\d+-h\\d+.*"), "=w1080-h1080-l90-rj")
                        Regex("=s\\d+.*").containsMatchIn(rawUrl) ->
                            rawUrl.replace(Regex("=s\\d+.*"), "=w1080-h1080-l90-rj")
                        else -> "$rawUrl=w1080-h1080-l90-rj"
                    }
                }
                rawUrl.contains("i.ytimg.com/vi/") -> {
                    rawUrl
                        .replace("/default.jpg", "/sddefault.jpg")
                        .replace("/mqdefault.jpg", "/sddefault.jpg")
                        .replace("/hqdefault.jpg", "/sddefault.jpg")
                }
                rawUrl.contains("i.scdn.co/image/") -> {
                    rawUrl
                        .replace("ab67616d00001e02", "ab67616d0000b273")
                        .replace("ab67616d00004851", "ab67616d0000b273")
                }
                else -> rawUrl
            }
        }

        fun fuzzyScore(query: String, candidate: String): Double {
            val a = query.lowercase().replace(Regex("[^a-z0-9\\s]"), "").trim()
            val b = candidate.lowercase().replace(Regex("[^a-z0-9\\s]"), "").trim()
            if (a.isEmpty() || b.isEmpty()) return 0.0
            if (b.contains(a)) return 0.98
            val tokensA = a.split(Regex("\\s+")).filter { it.isNotBlank() }
            val tokensB = b.split(Regex("\\s+")).filter { it.isNotBlank() }
            val tokenOverlap = if (tokensA.isNotEmpty() && tokensB.isNotEmpty()) {
                tokensA.count { ta -> tokensB.any { tb -> tb.contains(ta) || levenshteinSimilarity(ta, tb) >= 0.65 } }
                    .toDouble() / tokensA.size
            } else 0.0
            val charSim = levenshteinSimilarity(a, b)
            return max(charSim, tokenOverlap * 0.92)
        }

        private fun levenshteinSimilarity(s1: String, s2: String): Double {
            val len1 = s1.length
            val len2 = s2.length
            if (len1 == 0 || len2 == 0) return 0.0
            val prev = IntArray(len2 + 1) { it }
            val curr = IntArray(len2 + 1)
            for (i in 1..len1) {
                curr[0] = i
                for (j in 1..len2) {
                    val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                    curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                }
                curr.copyInto(prev)
            }
            val dist = prev[len2]
            return 1.0 - dist.toDouble() / max(len1, len2).toDouble()
        }
    }
}
