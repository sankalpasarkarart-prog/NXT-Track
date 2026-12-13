package com.purpleglass.music.data.remote

import com.purpleglass.music.model.LyricLine
import com.purpleglass.music.model.LyricsResult
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class LyricsClient(
    private val client: OkHttpClient,
    private val ytMusicEngine: YouTubeMusicEngine
) {
    private val cache = ConcurrentHashMap<String, LyricsResult>()

    suspend fun fetchLyrics(song: Song): LyricsResult = withContext(Dispatchers.IO) {
        cache[song.id]?.let { return@withContext it }

        val cleanTitle = cleanTrackTitle(song.title)
        val cleanArtist = song.artist.split(",", "•", "feat.", "ft.").firstOrNull()?.trim().orEmpty()

        // 1. Exact LRCLIB lookup
        val exact = runCatching { fetchLrcLibExact(cleanTitle, cleanArtist, song.id) }.getOrNull()
        if (exact != null && exact.isAvailable) {
            cache[song.id] = exact
            return@withContext exact
        }

        // 2. Fuzzy LRCLIB search
        val searched = runCatching { fetchLrcLibSearch(cleanTitle, cleanArtist, song.id) }.getOrNull()
        if (searched != null && searched.isAvailable) {
            cache[song.id] = searched
            return@withContext searched
        }

        // 3. YouTube Music lyrics tab fallback
        val videoId = song.effectiveVideoId ?: ytMusicEngine.resolvePlayableVideoId(song)
        if (!videoId.isNullOrBlank()) {
            val ytLyrics = runCatching { ytMusicEngine.fetchYtMusicLyrics(videoId) }.getOrNull()
            if (!ytLyrics.isNullOrBlank()) {
                val res = LyricsResult(
                    songId = song.id,
                    plainLyrics = ytLyrics,
                    source = "YouTube Music"
                )
                cache[song.id] = res
                return@withContext res
            }
        }

        val empty = LyricsResult(songId = song.id)
        cache[song.id] = empty
        empty
    }

    private fun fetchLrcLibExact(title: String, artist: String, songId: String): LyricsResult? {
        if (title.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val url = "https://lrclib.net/api/get?track_name=$tEnc&artist_name=$aEnc"
        val req = Request.Builder().url(url).header("User-Agent", "NXTTrack/4.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val obj = JSONObject(resp.body?.string() ?: return null)
            return parseLrcLibObject(obj, songId)
        }
    }

    private fun fetchLrcLibSearch(title: String, artist: String, songId: String): LyricsResult? {
        val q = "$title $artist".trim()
        if (q.isBlank()) return null
        val qEnc = URLEncoder.encode(q, "UTF-8")
        val url = "https://lrclib.net/api/search?q=$qEnc"
        val req = Request.Builder().url(url).header("User-Agent", "NXTTrack/4.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val arr = JSONArray(resp.body?.string() ?: return null)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseLrcLibObject(obj, songId)
                if (parsed.isAvailable) return parsed
            }
        }
        return null
    }

    private fun parseLrcLibObject(obj: JSONObject, songId: String): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics").takeIf { it != "null" }.orEmpty()
        val plainRaw = obj.optString("plainLyrics").takeIf { it != "null" }.orEmpty()
        val synced = parseLrcLines(syncedRaw)
        return LyricsResult(
            songId = songId,
            plainLyrics = plainRaw,
            syncedLines = synced,
            source = "LRCLIB"
        )
    }

    private fun parseLrcLines(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val regex = Regex("""\[(\d+):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")
        return raw.lineSequence().mapNotNull { line ->
            val m = regex.find(line.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = m.groupValues[3]
            val millis = when (fracStr.length) {
                0 -> 0L
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                else -> fracStr.take(3).toLongOrNull() ?: 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isBlank()) null else LyricLine(timeMs = min * 60_000L + sec * 1000L + millis, text = text)
        }.toList()
    }

    private fun cleanTrackTitle(raw: String): String {
        return raw
            .replace(Regex("""\([^)]*(official|audio|video|lyric|remix|from|version)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^]]*]"""), "")
            .trim()
    }
}
