package com.purpleglass.music.data.remote

import com.purpleglass.music.model.LyricLine
import com.purpleglass.music.model.LyricsResult
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class LyricsClient(
    private val client: OkHttpClient,
    private val ytMusicEngine: YouTubeMusicEngine
) {
    private val cache = ConcurrentHashMap<String, LyricsResult>()

    suspend fun fetchLyrics(song: Song, forceRefresh: Boolean = false): LyricsResult = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cache[song.id]?.takeIf { it.isAvailable }?.let { return@withContext it }
        } else {
            cache.remove(song.id)
        }

        val parsed = parseTitleAndArtist(song)
        val cleanTitle = parsed.title
        val altTitle = parsed.shortTitle
        val cleanArtist = parsed.artist

        // 1. Run LRCLIB exact + search and YouTube Music lyrics in parallel so synced lyrics win fast
        val (lrcBest, ytMusicDirect) = coroutineScope {
            val lrcJob = async {
                runCatching {
                    fetchLrcLibExact(cleanTitle, cleanArtist, song.durationMs, song.id)
                        ?: fetchLrcLibSearch(cleanTitle, cleanArtist, song.durationMs, song.id)
                        ?: if (altTitle != cleanTitle) {
                            fetchLrcLibExact(altTitle, cleanArtist, song.durationMs, song.id)
                                ?: fetchLrcLibSearch(altTitle, cleanArtist, song.durationMs, song.id)
                        } else null
                }.getOrNull()
            }
            val ytmJob = async {
                val vid = song.effectiveVideoId ?: ytMusicEngine.resolvePlayableVideoId(song)
                if (!vid.isNullOrBlank()) {
                    runCatching { ytMusicEngine.fetchYtMusicLyrics(vid) }.getOrNull()
                } else null
            }
            lrcJob.await() to ytmJob.await()
        }

        if (lrcBest != null && lrcBest.syncedLines.isNotEmpty()) {
            cache[song.id] = lrcBest
            return@withContext lrcBest
        }
        if (ytMusicDirect != null && ytMusicDirect.syncedLines.isNotEmpty()) {
            val res = LyricsResult(
                songId = song.id,
                plainLyrics = ytMusicDirect.plainLyrics,
                syncedLines = ytMusicDirect.syncedLines,
                source = ytMusicDirect.source
            )
            cache[song.id] = res
            return@withContext res
        }

        // Plain lyrics from LRCLIB or YT Music direct
        if (lrcBest != null && lrcBest.isAvailable) {
            cache[song.id] = lrcBest
            return@withContext lrcBest
        }
        if (ytMusicDirect != null && ytMusicDirect.isAvailable) {
            val res = LyricsResult(
                songId = song.id,
                plainLyrics = ytMusicDirect.plainLyrics,
                syncedLines = ytMusicDirect.syncedLines,
                source = ytMusicDirect.source
            )
            cache[song.id] = res
            return@withContext res
        }

        // 2. Official YT Music Song-shelf lookup (unlocks lyrics for music videos & Spotify charts)
        val currentVid = song.effectiveVideoId
        val officialCandidates = runCatching {
            ytMusicEngine.searchYtMusicTracks("$altTitle $cleanArtist".trim(), 4)
        }.getOrDefault(emptyList())
        for (cand in officialCandidates) {
            val candVid = cand.effectiveVideoId ?: continue
            if (candVid == currentVid) continue
            val ytmPayload = runCatching { ytMusicEngine.fetchYtMusicLyrics(candVid) }.getOrNull()
            if (ytmPayload != null && ytmPayload.isAvailable) {
                val res = LyricsResult(
                    songId = song.id,
                    plainLyrics = ytmPayload.plainLyrics,
                    syncedLines = ytmPayload.syncedLines,
                    source = ytmPayload.source
                )
                cache[song.id] = res
                return@withContext res
            }
        }

        // 3. LRCLIB title-only fallback (helpful for movie soundtracks / duet credits)
        if (altTitle.length >= 3) {
            val lrcTitleOnly = runCatching {
                fetchLrcLibSearch(altTitle, "", song.durationMs, song.id, expectedArtist = cleanArtist)
            }.getOrNull()
            if (lrcTitleOnly != null && lrcTitleOnly.isAvailable) {
                cache[song.id] = lrcTitleOnly
                return@withContext lrcTitleOnly
            }
        }

        // 4. Genius + lyrics.ovh parallel lookup (covers Bollywood, Punjabi, Pop, Rap, Indie, K-Pop)
        val (geniusRes, ovhRes) = coroutineScope {
            val geniusJob = async {
                runCatching { fetchGeniusLyrics(altTitle, cleanArtist, song.id) }.getOrNull()
            }
            val ovhJob = async {
                if (cleanArtist.isNotBlank()) {
                    runCatching { fetchLyricsOvh(altTitle, cleanArtist, song.id) }.getOrNull()
                } else null
            }
            geniusJob.await() to ovhJob.await()
        }

        if (geniusRes != null && geniusRes.isAvailable) {
            cache[song.id] = geniusRes
            return@withContext geniusRes
        }
        if (ovhRes != null && ovhRes.isAvailable) {
            cache[song.id] = ovhRes
            return@withContext ovhRes
        }

        // 5. YouTube manual closed-captions / lyric subtitles fallback
        val capVid = currentVid ?: officialCandidates.firstOrNull()?.effectiveVideoId
        if (!capVid.isNullOrBlank()) {
            val capLines = runCatching { ytMusicEngine.fetchYouTubeCaptionsAsLyrics(capVid) }
                .getOrDefault(emptyList())
            if (capLines.isNotEmpty()) {
                val res = LyricsResult(
                    songId = song.id,
                    syncedLines = capLines,
                    source = "YouTube Captions"
                )
                cache[song.id] = res
                return@withContext res
            }
        }

        LyricsResult(songId = song.id)
    }

    private fun fetchLrcLibExact(
        title: String,
        artist: String,
        durationMs: Long,
        songId: String
    ): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val durParam = if (durationMs > 10_000L) "&duration=${durationMs / 1000L}" else ""
        val url = "https://lrclib.net/api/get?track_name=$tEnc&artist_name=$aEnc$durParam"
        val req = Request.Builder().url(url).header("User-Agent", APP_UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val obj = JSONObject(resp.body?.string() ?: return null)
            return parseLrcLibObject(obj, songId).takeIf { it.isAvailable }
        }
    }

    private fun fetchLrcLibSearch(
        title: String,
        artist: String,
        durationMs: Long,
        songId: String,
        expectedArtist: String = artist
    ): LyricsResult? {
        val q = "$title $artist".trim()
        if (q.isBlank()) return null
        val qEnc = URLEncoder.encode(q, "UTF-8")
        val url = "https://lrclib.net/api/search?q=$qEnc"
        val req = Request.Builder().url(url).header("User-Agent", APP_UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val arr = JSONArray(resp.body?.string() ?: return null)
            var bestScore = -1.0
            var bestResult: LyricsResult? = null

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseLrcLibObject(obj, songId)
                if (!parsed.isAvailable) continue

                val candTitle = obj.optString("trackName")
                val candArtist = obj.optString("artistName")
                val candDurSec = obj.optDouble("duration", 0.0)

                val titleSim = YouTubeMusicEngine.fuzzyScore(title, candTitle)
                if (titleSim < 0.48) continue

                val artistSim = if (expectedArtist.isNotBlank()) {
                    YouTubeMusicEngine.fuzzyScore(expectedArtist, candArtist)
                } else 0.5
                if (artist.isBlank() && expectedArtist.isNotBlank() && artistSim < 0.42) continue

                var score = titleSim * 0.55 + artistSim * 0.35
                if (parsed.syncedLines.isNotEmpty()) score += 0.20
                if (durationMs > 10_000L && candDurSec > 10.0) {
                    val diffSec = abs((durationMs / 1000.0) - candDurSec)
                    if (diffSec <= 6.0) score += 0.12
                    else if (diffSec > 25.0) score -= 0.20
                }
                if (score > bestScore) {
                    bestScore = score
                    bestResult = parsed
                }
            }
            return bestResult
        }
    }

    private fun fetchGeniusLyrics(title: String, artist: String, songId: String): LyricsResult? {
        val q = "$title $artist".trim()
        if (q.isBlank()) return null
        val qEnc = URLEncoder.encode(q, "UTF-8")
        val searchUrl = "https://genius.com/api/search/multi?q=$qEnc"
        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", CHROME_UA)
            .build()

        var bestPageUrl: String? = null
        var bestScore = 0.0

        client.newCall(searchReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string() ?: return null
            val sections = JSONObject(raw)
                .optJSONObject("response")
                ?.optJSONArray("sections") ?: return null

            for (i in 0 until sections.length()) {
                val sec = sections.optJSONObject(i) ?: continue
                if (sec.optString("type") != "song") continue
                val hits = sec.optJSONArray("hits") ?: continue
                for (j in 0 until hits.length()) {
                    val res = hits.optJSONObject(j)?.optJSONObject("result") ?: continue
                    val pageUrl = res.optString("url").takeIf { it.startsWith("http") } ?: continue
                    val hitTitle = res.optString("title")
                    val hitArtist = res.optJSONObject("primary_artist")?.optString("name").orEmpty()
                    val tScore = YouTubeMusicEngine.fuzzyScore(title, hitTitle)
                    if (tScore < 0.50) continue
                    val aScore = if (artist.isNotBlank()) YouTubeMusicEngine.fuzzyScore(artist, hitArtist) else 0.5
                    val total = tScore * 0.65 + aScore * 0.35
                    if (total > bestScore) {
                        bestScore = total
                        bestPageUrl = pageUrl
                    }
                }
            }
        }

        val targetUrl = bestPageUrl ?: return null
        val pageReq = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", CHROME_UA)
            .build()

        val html = client.newCall(pageReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string() ?: return null
        }

        val extracted = extractGeniusHtmlLyrics(html).takeIf { it.isNotBlank() } ?: return null
        return LyricsResult(
            songId = songId,
            plainLyrics = extracted,
            source = "Genius"
        )
    }

    private fun extractGeniusHtmlLyrics(html: String): String {
        // Genius renders lyrics inside <div data-lyrics-container="true" ...>...</div>
        val containerRegex = Regex(
            """<div[^>]*data-lyrics-container="true"[^>]*>(.*?)</div>(?=\s*(?:<div[^>]*data-lyrics-container|<div[^>]*class="Lyrics__Footer|<!--))""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        val blocks = containerRegex.findAll(html).map { it.groupValues[1] }.toList()
        val rawChunk = if (blocks.isNotEmpty()) {
            blocks.joinToString("\n\n")
        } else {
            // Fallback balanced scan for data-lyrics-container="true"
            extractBalancedLyricsContainers(html)
        }
        if (rawChunk.isBlank()) return ""

        val cleaned = rawChunk
            .replace(Regex("""<div[^>]*LyricsHeader[^>]*>.*?</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</p>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), "")
            .let(::decodeHtmlEntities)
            .lines()
            .map { it.trimEnd() }
            .joinToString("\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()

        return if (cleaned.length >= 20) cleaned else ""
    }

    private fun extractBalancedLyricsContainers(html: String): String {
        val marker = """data-lyrics-container="true""""
        val out = StringBuilder()
        var idx = 0
        while (true) {
            val found = html.indexOf(marker, idx, ignoreCase = true)
            if (found == -1) break
            val openEnd = html.indexOf('>', found)
            if (openEnd == -1) break
            var depth = 1
            var pos = openEnd + 1
            while (pos < html.length && depth > 0) {
                val nextOpen = html.indexOf("<div", pos, ignoreCase = true)
                val nextClose = html.indexOf("</div>", pos, ignoreCase = true)
                if (nextClose == -1) break
                if (nextOpen != -1 && nextOpen < nextClose) {
                    depth++
                    pos = nextOpen + 4
                } else {
                    depth--
                    if (depth == 0) {
                        out.append(html.substring(openEnd + 1, nextClose)).append("\n\n")
                        idx = nextClose + 6
                        break
                    }
                    pos = nextClose + 6
                }
            }
            if (depth > 0) break
        }
        return out.toString()
    }

    private fun fetchLyricsOvh(title: String, artist: String, songId: String): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val aEnc = URLEncoder.encode(artist, "UTF-8").replace("+", "%20")
        val tEnc = URLEncoder.encode(title, "UTF-8").replace("+", "%20")
        val url = "https://api.lyrics.ovh/v1/$aEnc/$tEnc"
        val req = Request.Builder().url(url).header("User-Agent", APP_UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string() ?: return null
            val lyrics = JSONObject(raw).optString("lyrics")
                .replace("\r\n", "\n")
                .replace(Regex("""^Paroles de la chanson .*?\n+""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (lyrics.length < 20) return null
            return LyricsResult(
                songId = songId,
                plainLyrics = lyrics,
                source = "Lyrics.ovh"
            )
        }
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

    private data class ParsedQuery(
        val title: String,
        val shortTitle: String,
        val artist: String
    )

    private fun parseTitleAndArtist(song: Song): ParsedQuery {
        var rawTitle = song.title
            .replace(Regex("""\([^)]*(official|audio|video|lyric|lyrical|remix|from|version|full song|full video|4k|hd|remastered|slowed|reverb|feat\.|ft\.)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^]]*]"""), "")
            .replace(Regex("""\|.*$"""), "")
            .trim()

        var rawArtist = song.artist
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""VEVO$""", RegexOption.IGNORE_CASE), "")
            .split(",", "•", "feat.", "ft.", "&", " x ", " X ")
            .firstOrNull()
            ?.trim()
            .orEmpty()

        if (rawArtist.equals("YouTube Music", ignoreCase = true) ||
            rawArtist.equals("Spotify Artist", ignoreCase = true)
        ) {
            rawArtist = ""
        }

        if (rawTitle.contains(" - ")) {
            val left = rawTitle.substringBefore(" - ").trim()
            val right = rawTitle.substringAfter(" - ").trim()
            if (rawArtist.isNotBlank() && YouTubeMusicEngine.fuzzyScore(rawArtist, left) >= 0.72) {
                rawTitle = right
            } else if (rawArtist.isBlank() && right.isNotBlank()) {
                rawArtist = left
                rawTitle = right
            }
        }

        val cleanTitle = rawTitle.replace(Regex("""\s+"""), " ").trim()
        val shortTitle = cleanTitle
            .substringBefore(" - ")
            .substringBefore(" (")
            .replace(Regex("""\s+(feat\.|ft\.)\s+.*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { cleanTitle }

        return ParsedQuery(
            title = cleanTitle.ifBlank { song.title },
            shortTitle = shortTitle.ifBlank { cleanTitle.ifBlank { song.title } },
            artist = rawArtist
        )
    }

    private fun decodeHtmlEntities(input: String): String {
        var out = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        out = Regex("""&#(\d+);""").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null) code.toChar().toString() else m.value
        }
        out = Regex("""&#x([0-9a-fA-F]+);""").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null) code.toChar().toString() else m.value
        }
        return out
    }

    companion object {
        private const val APP_UA = "NXTTrack/18.0"
        private const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
