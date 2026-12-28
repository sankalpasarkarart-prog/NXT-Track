package com.purpleglass.music.data.remote

import com.purpleglass.music.model.RemotePlaylist
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class ImportedPlaylistResult(
    val playlistName: String,
    val sourcePlatform: String,
    val songs: List<Song>,
    val totalParsed: Int
)

/**
 * Multi-platform public playlist importer supporting YouTube Music / YouTube,
 * Spotify public playlists (via embed JSON), JioSaavn, Apple Music, public
 * Amazon Music metadata, and pasted plain-text track lists ("Song - Artist").
 */
class ExternalPlaylistImporter(
    private val client: OkHttpClient,
    private val ytMusic: YouTubeMusicEngine
) {
    private data class RawTrackRef(val title: String, val artist: String)

    suspend fun importFromInput(
        rawInput: String,
        overrideName: String? = null
    ): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) error("Paste a playlist link or track list first")

            // 1. Direct YouTube / YouTube Music playlist URL
            val ytListId = extractYouTubeListId(trimmed)
            if (ytListId != null) {
                val remotePl = RemotePlaylist(
                    browseId = if (ytListId.startsWith("VL")) ytListId else "VL$ytListId",
                    playlistId = ytListId.removePrefix("VL"),
                    title = overrideName?.trim().takeUnless { it.isNullOrBlank() } ?: "YouTube Playlist"
                )
                val tracks = ytMusic.fetchRemotePlaylistTracks(remotePl)
                if (tracks.isEmpty()) error("No public tracks found in that YouTube playlist")
                val finalName = overrideName?.trim()?.takeIf { it.isNotBlank() } ?: remotePl.title
                return@runCatching ImportedPlaylistResult(
                    playlistName = finalName,
                    sourcePlatform = "YouTube Music",
                    songs = tracks,
                    totalParsed = tracks.size
                )
            }

            // 2. External platform URL or pasted text list
            val (platform, fetchedName, rawTracks) = when {
                trimmed.contains("spotify.com/playlist/", ignoreCase = true) ->
                    parseSpotifyPlaylist(trimmed)
                trimmed.contains("jiosaavn.com", ignoreCase = true) ->
                    parseJioSaavnPlaylist(trimmed)
                trimmed.contains("music.apple.com", ignoreCase = true) ->
                    parseAppleMusicPlaylist(trimmed)
                trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) ->
                    parseGenericOrAmazonPlaylist(trimmed)
                else -> Triple("Track List", "Imported Playlist", parsePlainTextTrackList(trimmed))
            }

            if (rawTracks.isEmpty()) {
                error(
                    "Could not read tracks from that $platform link (it may be private or protected). " +
                        "Make sure the playlist is public, or paste song lines as \"Song - Artist\"."
                )
            }

            val sem = Semaphore(4)
            val matchedSongs = coroutineScope {
                rawTracks.take(80).map { ref ->
                    async {
                        sem.withPermit {
                            val q = listOf(ref.title, ref.artist).filter { it.isNotBlank() }.joinToString(" ")
                            runCatching { ytMusic.searchSongs(q, limit = 3).firstOrNull() }.getOrNull()
                        }
                    }
                }.awaitAll().filterNotNull().distinctBy { it.id }
            }

            if (matchedSongs.isEmpty()) {
                error("Found ${rawTracks.size} track names, but could not match playable audio right now.")
            }

            val finalName = overrideName?.trim()?.takeIf { it.isNotBlank() }
                ?: fetchedName.ifBlank { "Imported $platform Playlist" }

            ImportedPlaylistResult(
                playlistName = finalName,
                sourcePlatform = platform,
                songs = matchedSongs,
                totalParsed = rawTracks.size
            )
        }
    }

    private fun extractYouTubeListId(input: String): String? {
        if (!input.contains("youtube.com", true) && !input.contains("youtu.be", true)) return null
        return Regex("[?&]list=([a-zA-Z0-9_-]+)").find(input)?.groupValues?.getOrNull(1)
    }

    private fun parseSpotifyPlaylist(url: String): Triple<String, String, List<RawTrackRef>> {
        val id = Regex("playlist/([a-zA-Z0-9]+)").find(url)?.groupValues?.getOrNull(1)
            ?: return Triple("Spotify", "Spotify Playlist", emptyList())

        val embedUrl = "https://open.spotify.com/embed/playlist/$id"
        val html = fetchHtml(embedUrl) ?: return Triple("Spotify", "Spotify Playlist", emptyList())
        val nextDataMatch = Regex(
            """<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        ).find(html)?.groupValues?.getOrNull(1) ?: return Triple("Spotify", "Spotify Playlist", emptyList())

        val root = runCatching { JSONObject(nextDataMatch) }.getOrNull()
            ?: return Triple("Spotify", "Spotify Playlist", emptyList())
        val entity = root.optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")
            ?: return Triple("Spotify", "Spotify Playlist", emptyList())

        val plName = entity.optString("name").ifBlank { entity.optString("title").ifBlank { "Spotify Playlist" } }
        val trackList = entity.optJSONArray("trackList") ?: JSONArray()
        val tracks = mutableListOf<RawTrackRef>()
        for (i in 0 until trackList.length()) {
            val t = trackList.optJSONObject(i) ?: continue
            val title = t.optString("title").trim()
            val subtitle = t.optString("subtitle").replace('\u00A0', ' ').trim()
            if (title.isNotBlank()) tracks.add(RawTrackRef(title, subtitle))
        }
        return Triple("Spotify", plName, tracks)
    }

    private fun parseJioSaavnPlaylist(url: String): Triple<String, String, List<RawTrackRef>> {
        val html = fetchHtml(url) ?: return Triple("JioSaavn", "JioSaavn Playlist", emptyList())
        val ogTitle = extractMetaContent(html, "og:title")
            ?.substringBefore(" - ")
            ?.substringBefore(" | ")
            ?.trim()
            .orEmpty()
            .ifBlank { "JioSaavn Playlist" }

        val listId = Regex(""""listid"\s*:\s*"?(\d+)"?""").find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""/playlist/[^/]+/([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)

        if (!listId.isNullOrBlank() && listId.all { it.isDigit() }) {
            val apiUrl = "https://www.jiosaavn.com/api.php?__call=playlist.getDetails&_format=json&_marker=0&cc=in&listid=$listId"
            val apiJson = fetchHtml(apiUrl)
            if (!apiJson.isNullOrBlank()) {
                val obj = runCatching { JSONObject(apiJson) }.getOrNull()
                val songsArr = obj?.optJSONArray("songs")
                if (songsArr != null && songsArr.length() > 0) {
                    val tracks = mutableListOf<RawTrackRef>()
                    for (i in 0 until songsArr.length()) {
                        val s = songsArr.optJSONObject(i) ?: continue
                        val title = decodeHtml(s.optString("song").ifBlank { s.optString("title") })
                        val artist = decodeHtml(s.optString("primary_artists").ifBlank { s.optString("singers") })
                        if (title.isNotBlank()) tracks.add(RawTrackRef(title, artist))
                    }
                    if (tracks.isNotEmpty()) {
                        val name = decodeHtml(obj.optString("listname")).ifBlank { ogTitle }
                        return Triple("JioSaavn", name, tracks)
                    }
                }
            }
        }

        val jsonLdTracks = parseJsonLdTracks(html)
        return Triple("JioSaavn", ogTitle, jsonLdTracks)
    }

    private fun parseAppleMusicPlaylist(url: String): Triple<String, String, List<RawTrackRef>> {
        val html = fetchHtml(url) ?: return Triple("Apple Music", "Apple Music Playlist", emptyList())
        val ogTitle = extractMetaContent(html, "og:title")
            ?.substringBefore(" by ")
            ?.substringBefore(" on Apple Music")
            ?.trim()
            .orEmpty()
            .ifBlank { "Apple Music Playlist" }

        val jsonLd = parseJsonLdTracks(html)
        if (jsonLd.isNotEmpty()) return Triple("Apple Music", ogTitle, jsonLd)

        val fallback = mutableListOf<RawTrackRef>()
        val metaSongRegex = Regex("""<meta[^>]*property="music:song"[^>]*content="[^"]*?/([^"/]+)(?:\?[^"]*)?"[^>]*>""")
        metaSongRegex.findAll(html).forEach { m ->
            val slug = m.groupValues[1].replace("-", " ").trim()
            if (slug.length >= 2 && !slug.all { it.isDigit() }) {
                fallback.add(RawTrackRef(slug, ""))
            }
        }
        return Triple("Apple Music", ogTitle, fallback)
    }

    private fun parseGenericOrAmazonPlaylist(url: String): Triple<String, String, List<RawTrackRef>> {
        val platform = when {
            url.contains("amazon.", true) -> "Amazon Music"
            url.contains("gaana.com", true) -> "Gaana"
            url.contains("wynk.", true) -> "Wynk"
            url.contains("deezer.", true) -> "Deezer"
            url.contains("tidal.", true) -> "Tidal"
            else -> "Web Link"
        }
        val html = fetchHtml(url) ?: return Triple(platform, "$platform Playlist", emptyList())
        val ogTitle = extractMetaContent(html, "og:title")
            ?.substringBefore(" | ")
            ?.trim()
            .orEmpty()
            .ifBlank { "$platform Playlist" }
        val tracks = parseJsonLdTracks(html)
        return Triple(platform, ogTitle, tracks)
    }

    private fun parseJsonLdTracks(html: String): List<RawTrackRef> {
        val tracks = mutableListOf<RawTrackRef>()
        val ldRegex = Regex(
            """<script[^>]*type="application/ld\+json"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        for (match in ldRegex.findAll(html)) {
            val raw = match.groupValues[1].trim()
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
            val arr = obj.optJSONArray("track")
                ?: obj.optJSONArray("tracks")
                ?: obj.optJSONObject("mainEntity")?.optJSONArray("track")
                ?: continue
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = decodeHtml(item.optString("name"))
                val artistObj = item.optJSONObject("byArtist")
                val artist = decodeHtml(
                    artistObj?.optString("name")
                        ?: item.optJSONArray("byArtist")?.optJSONObject(0)?.optString("name")
                        ?: item.optString("artist")
                )
                if (title.isNotBlank()) tracks.add(RawTrackRef(title, artist))
            }
        }
        return tracks
    }

    private fun parsePlainTextTrackList(text: String): List<RawTrackRef> {
        return text.lines()
            .map { it.trim().replace(Regex("""^\d+[.)\]]\s*"""), "") }
            .filter { it.length >= 2 }
            .map { line ->
                when {
                    line.contains(" - ") -> RawTrackRef(
                        title = line.substringBefore(" - ").trim(),
                        artist = line.substringAfter(" - ").trim()
                    )
                    line.contains(" — ") -> RawTrackRef(
                        title = line.substringBefore(" — ").trim(),
                        artist = line.substringAfter(" — ").trim()
                    )
                    line.contains(" by ", ignoreCase = true) -> RawTrackRef(
                        title = line.substringBefore(" by ").trim(),
                        artist = line.substringAfter(" by ").trim()
                    )
                    else -> RawTrackRef(title = line, artist = "")
                }
            }
    }

    private fun fetchHtml(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun extractMetaContent(html: String, property: String): String? {
        val pattern = Regex(
            """<meta[^>]*property="${Regex.escape(property)}"[^>]*content="([^"]*)"[^>]*>""",
            RegexOption.IGNORE_CASE
        )
        return pattern.find(html)?.groupValues?.getOrNull(1)?.let(::decodeHtml)
    }

    private fun decodeHtml(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()
}
