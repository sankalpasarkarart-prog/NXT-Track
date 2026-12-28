package com.purpleglass.music.data.remote

import com.purpleglass.music.model.ChartRegion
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
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class ChartCountryOption(
    val code: String,
    val name: String,
    val flag: String = ""
)

class SpotifyChartsClient(
    private val client: OkHttpClient
) {
    private val oEmbedArtCache = ConcurrentHashMap<String, String>()

    suspend fun fetchLiveChart(region: ChartRegion): List<Song> = withContext(Dispatchers.IO) {
        when (region) {
            ChartRegion.GLOBAL -> {
                val primary = runCatching { fetchSpotifyPublicGlobal() }.getOrDefault(emptyList())
                if (primary.isNotEmpty()) primary
                else runCatching { fetchKworbChart("https://kworb.net/spotify/country/global_daily.html", "global") }
                    .getOrDefault(emptyList())
            }
            ChartRegion.INDIA -> {
                runCatching { fetchKworbChart("https://kworb.net/spotify/country/in_daily.html", "in") }
                    .getOrDefault(emptyList())
            }
        }
    }

    suspend fun fetchCountryChart(countryCode: String): List<Song> = withContext(Dispatchers.IO) {
        val clean = countryCode.trim().lowercase()
        if (clean.isBlank()) return@withContext emptyList()
        if (clean == "global") return@withContext fetchLiveChart(ChartRegion.GLOBAL)
        runCatching { fetchKworbChart("https://kworb.net/spotify/country/${clean}_daily.html", clean) }
            .getOrDefault(emptyList())
    }

    companion object {
        val SUPPORTED_COUNTRIES = listOf(
            ChartCountryOption("us", "United States"),
            ChartCountryOption("gb", "United Kingdom"),
            ChartCountryOption("de", "Germany"),
            ChartCountryOption("in", "India"),
            ChartCountryOption("jp", "Japan"),
            ChartCountryOption("br", "Brazil"),
            ChartCountryOption("fr", "France"),
            ChartCountryOption("kr", "South Korea"),
            ChartCountryOption("ca", "Canada"),
            ChartCountryOption("au", "Australia"),
            ChartCountryOption("it", "Italy"),
            ChartCountryOption("es", "Spain"),
            ChartCountryOption("mx", "Mexico"),
            ChartCountryOption("nl", "Netherlands"),
            ChartCountryOption("se", "Sweden"),
            ChartCountryOption("no", "Norway"),
            ChartCountryOption("dk", "Denmark"),
            ChartCountryOption("fi", "Finland"),
            ChartCountryOption("pl", "Poland"),
            ChartCountryOption("tr", "Turkey"),
            ChartCountryOption("id", "Indonesia"),
            ChartCountryOption("ph", "Philippines"),
            ChartCountryOption("th", "Thailand"),
            ChartCountryOption("vn", "Vietnam"),
            ChartCountryOption("my", "Malaysia"),
            ChartCountryOption("sg", "Singapore"),
            ChartCountryOption("ar", "Argentina"),
            ChartCountryOption("co", "Colombia"),
            ChartCountryOption("cl", "Chile"),
            ChartCountryOption("pe", "Peru"),
            ChartCountryOption("za", "South Africa"),
            ChartCountryOption("ng", "Nigeria"),
            ChartCountryOption("eg", "Egypt"),
            ChartCountryOption("sa", "Saudi Arabia"),
            ChartCountryOption("ae", "United Arab Emirates"),
            ChartCountryOption("il", "Israel"),
            ChartCountryOption("pk", "Pakistan"),
            ChartCountryOption("nz", "New Zealand"),
            ChartCountryOption("ie", "Ireland"),
            ChartCountryOption("ch", "Switzerland"),
            ChartCountryOption("at", "Austria"),
            ChartCountryOption("be", "Belgium"),
            ChartCountryOption("pt", "Portugal"),
            ChartCountryOption("gr", "Greece"),
            ChartCountryOption("cz", "Czech Republic"),
            ChartCountryOption("hu", "Hungary"),
            ChartCountryOption("ro", "Romania"),
            ChartCountryOption("ua", "Ukraine"),
            ChartCountryOption("tw", "Taiwan"),
            ChartCountryOption("hk", "Hong Kong")
        )
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    private fun fetchSpotifyPublicGlobal(): List<Song> {
        val req = Request.Builder()
            .url("https://charts-spotify-com-service.spotify.com/public/v0/charts")
            .header("User-Agent", USER_AGENT)
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string() ?: return emptyList()
            val root = JSONObject(body)
            val responses = root.optJSONArray("chartEntryViewResponses") ?: return emptyList()

            for (i in 0 until responses.length()) {
                val view = responses.optJSONObject(i) ?: continue
                val meta = view.optJSONObject("displayChart")?.optJSONObject("chartMetadata") ?: continue
                if (meta.optString("entityType") != "TRACK") continue

                val entries = view.optJSONArray("entries") ?: continue
                val list = mutableListOf<Song>()
                for (j in 0 until entries.length()) {
                    val entry = entries.optJSONObject(j) ?: continue
                    val entryData = entry.optJSONObject("chartEntryData") ?: continue
                    val trackMeta = entry.optJSONObject("trackMetadata") ?: continue

                    val rank = entryData.optInt("currentRank", j + 1)
                    val movement = when (entryData.optString("entryStatus")) {
                        "MOVED_UP" -> "▲"
                        "MOVED_DOWN" -> "▼"
                        "NEW_ENTRY" -> "NEW"
                        "RE_ENTRY" -> "RE"
                        else -> "•"
                    }
                    val title = trackMeta.optString("trackName").takeIf { it.isNotBlank() } ?: continue
                    val uri = trackMeta.optString("trackUri")
                    val spotifyId = uri.removePrefix("spotify:track:").ifBlank { "${rank}_${title.hashCode()}" }
                    val rawImage = trackMeta.optString("displayImageUri")
                    val hdImage = YouTubeMusicEngine.upgradeArtworkUrl(rawImage)

                    val artistsArr = trackMeta.optJSONArray("artists")
                    val artists = buildList {
                        if (artistsArr != null) {
                            for (a in 0 until artistsArr.length()) {
                                val name = artistsArr.optJSONObject(a)?.optString("name").orEmpty()
                                if (name.isNotBlank()) add(name)
                            }
                        }
                    }.joinToString(", ").ifBlank { "Spotify Artist" }

                    list.add(
                        Song(
                            id = "sp:$spotifyId",
                            title = title,
                            artist = artists,
                            thumbnailUrl = hdImage,
                            chartRank = rank,
                            chartMovement = movement
                        )
                    )
                }
                if (list.isNotEmpty()) return list.take(50)
            }
        }
        return emptyList()
    }

    private suspend fun fetchKworbChart(url: String, tag: String): List<Song> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()

        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }

        val tbodyStart = html.indexOf("<tbody>")
        if (tbodyStart == -1) return emptyList()
        val tbody = html.substring(tbodyStart)

        val rowRegex = Regex(
            """<tr>\s*<td[^>]*>(\d+)</td>\s*<td[^>]*>([^<]*)</td>\s*<td[^>]*><div>(.*?)</div></td>""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        val linkRegex = Regex("""<a[^>]*href="([^"]*)"[^>]*>(.*?)</a>""")

        val parsed = mutableListOf<Song>()
        for (match in rowRegex.findAll(tbody)) {
            if (parsed.size >= 50) break
            val rank = match.groupValues[1].toIntOrNull() ?: continue
            val rawMove = match.groupValues[2].trim()
            val movement = when {
                rawMove.startsWith("+") -> "▲"
                rawMove.startsWith("-") -> "▼"
                rawMove.equals("NEW", true) -> "NEW"
                rawMove.equals("RE", true) -> "RE"
                else -> "•"
            }
            val divHtml = match.groupValues[3]
            val links = linkRegex.findAll(divHtml).toList()
            if (links.size < 2) continue

            val artist = decodeHtml(links[0].groupValues[2])
            val trackLink = links.firstOrNull { it.groupValues[1].contains("/track/") } ?: links[1]
            val trackHref = trackLink.groupValues[1]
            val title = decodeHtml(trackLink.groupValues[2])
            val spotifyId = trackHref.substringAfterLast("/").substringBefore(".html")
                .ifBlank { "${tag}_$rank" }

            parsed.add(
                Song(
                    id = "sp:$spotifyId",
                    title = title,
                    artist = artist,
                    thumbnailUrl = oEmbedArtCache[spotifyId].orEmpty(),
                    chartRank = rank,
                    chartMovement = movement
                )
            )
        }

        // Enrich all 50 India tracks with HD 640x640 artwork using bounded concurrency
        val semaphore = Semaphore(8)
        return coroutineScope {
            parsed.map { song ->
                async {
                    val spId = song.id.removePrefix("sp:")
                    if (song.thumbnailUrl.isBlank() && spId.length in 18..26) {
                        val thumb = semaphore.withPermit { fetchSpotifyOEmbedThumb(spId) }
                        if (!thumb.isNullOrBlank()) song.copy(thumbnailUrl = thumb) else song
                    } else song
                }
            }.awaitAll()
        }
    }

    private fun fetchSpotifyOEmbedThumb(spotifyTrackId: String): String? {
        oEmbedArtCache[spotifyTrackId]?.let { return it }
        val url = "https://open.spotify.com/oembed?url=https://open.spotify.com/track/$spotifyTrackId"
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val rawThumb = JSONObject(body).optString("thumbnail_url")
                if (rawThumb.isNotBlank()) {
                    val hdThumb = YouTubeMusicEngine.upgradeArtworkUrl(rawThumb)
                    oEmbedArtCache[spotifyTrackId] = hdThumb
                    hdThumb
                } else null
            }
        }.getOrNull()
    }

    private fun decodeHtml(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}
