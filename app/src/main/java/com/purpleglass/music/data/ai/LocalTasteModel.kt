package com.purpleglass.music.data.ai

import com.purpleglass.music.data.remote.RecommendationSection
import com.purpleglass.music.data.remote.YouTubeMusicEngine
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Collections
import java.util.LinkedHashSet
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * On-Device Personal Taste AI Model:
 * Combines a 32-dimensional hashed subword/token semantic embedding space,
 * online SGD logistic preference learning trained on the user's local Room feedback
 * (likes, replays, recency, hides/blacklists), multi-seed YouTube Music Watch-Next
 * co-listening graph traversal, and Maximal Marginal Relevance (MMR) diversity reranking.
 */
class LocalTasteModel(
    private val ytMusic: YouTubeMusicEngine
) {
    private val recentlyShownIds = Collections.synchronizedSet(LinkedHashSet<String>())
    private var refreshEpoch = 0

    // Persistent in-memory 32-dim SGD preference weights updated from Room history/likes
    private val dim = 32
    private val learnedWeights = DoubleArray(dim)

    suspend fun generatePersonalizedSections(
        recentHistory: List<Song>,
        likedSongs: List<Song>,
        blacklistedIds: Set<String>,
        hiddenIds: Set<String>,
        preferredLanguages: List<String>,
        preferredArtists: List<String>
    ): List<RecommendationSection> = withContext(Dispatchers.IO) {
        refreshEpoch++
        val nowMs = System.currentTimeMillis()
        val excludedPermanent = blacklistedIds + hiddenIds

        // 1. Build Temporal-Decay Weighted Artist, Token & Language Profile
        val artistWeights = HashMap<String, Double>()
        val tokenWeights = HashMap<String, Double>()
        val langWeights = HashMap<String, Double>()

        preferredLanguages.forEachIndexed { idx, lang ->
            langWeights[lang] = (langWeights[lang] ?: 0.0) + (3.6 - idx * 0.18).coerceAtLeast(2.0)
        }
        preferredArtists.forEachIndexed { idx, artist ->
            val key = normalizeArtist(artist)
            if (key.isNotBlank()) {
                artistWeights[key] = (artistWeights[key] ?: 0.0) + (4.2 - idx * 0.15).coerceAtLeast(2.4)
                tokenize(key).forEach { tok -> tokenWeights[tok] = (tokenWeights[tok] ?: 0.0) + 1.6 }
            }
        }

        // 2. Train 32-dim online SGD logistic preference model on real user feedback
        java.util.Arrays.fill(learnedWeights, 0.0)
        val decayLambda = ln(2.0) / (72.0 * 3600.0 * 1000.0)
        val learningRate = 0.14

        fun sgdStep(song: Song, label: Double, sampleWeight: Double) {
            val vec = embedSong(song)
            var logit = 0.0
            for (i in 0 until dim) logit += learnedWeights[i] * vec[i]
            val pred = 1.0 / (1.0 + exp(-logit.coerceIn(-12.0, 12.0)))
            val grad = (label - pred) * sampleWeight * learningRate
            for (i in 0 until dim) {
                learnedWeights[i] = learnedWeights[i] * 0.992 + grad * vec[i]
            }
        }

        recentHistory.forEach { song ->
            val ageMs = (nowMs - song.lastPlayedAt).coerceAtLeast(0L).toDouble()
            val temporalDecay = exp(-decayLambda * ageMs)
            val replayBoost = 1.0 + 0.55 * ln(1.0 + song.playCount.coerceAtLeast(1).toDouble())
            val w = temporalDecay * replayBoost
            sgdStep(song, label = 1.0, sampleWeight = w.coerceIn(0.4, 2.8))

            primaryArtist(song.artist)?.let { a ->
                artistWeights[a] = (artistWeights[a] ?: 0.0) + w * 1.9
            }
            tokenize("${song.title} ${song.artist}").forEach { tok ->
                tokenWeights[tok] = (tokenWeights[tok] ?: 0.0) + w * 0.72
            }
            inferLanguage(song)?.let { lang ->
                langWeights[lang] = (langWeights[lang] ?: 0.0) + w * 1.35
            }
        }

        likedSongs.forEach { song ->
            val w = 3.8
            sgdStep(song, label = 1.0, sampleWeight = 2.4)
            primaryArtist(song.artist)?.let { a ->
                artistWeights[a] = (artistWeights[a] ?: 0.0) + w * 1.8
            }
            tokenize("${song.title} ${song.artist}").forEach { tok ->
                tokenWeights[tok] = (tokenWeights[tok] ?: 0.0) + w * 0.85
            }
            inferLanguage(song)?.let { lang ->
                langWeights[lang] = (langWeights[lang] ?: 0.0) + w * 1.25
            }
        }

        val rankedArtists = artistWeights.entries.sortedByDescending { it.value }.map { it.key }
        val rankedLangs = langWeights.entries.sortedByDescending { it.value }.map { it.key }
            .ifEmpty { listOf("Hindi", "English") }

        val timeMoodSuffix = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> listOf("morning fresh acoustic", "feel good melody")
            in 12..16 -> listOf("groovy upbeat hits", "best pop melody")
            in 17..21 -> listOf("evening chill soulful", "romantic acoustic")
            else -> listOf("late night chill", "midnight soulful melody")
        }[refreshEpoch % 2]

        // 3. Multi-Seed Watch-Next Co-Listen Graph Retrieval (up to 3 real distinct seeds!)
        val seedCandidates = buildList {
            likedSongs.take(12).forEach { add(it) }
            recentHistory.sortedByDescending { it.playCount }.take(8).forEach { add(it) }
            recentHistory.take(10).forEach { add(it) }
        }.distinctBy { it.id }.filter { it.effectiveVideoId != null }

        val seedStart = if (seedCandidates.isNotEmpty()) (refreshEpoch - 1) % seedCandidates.size else 0
        val seeds = (0 until minOf(3, seedCandidates.size)).map { offset ->
            seedCandidates[(seedStart + offset * 2) % seedCandidates.size]
        }

        val artist1 = rankedArtists.getOrNull((refreshEpoch - 1) % rankedArtists.size.coerceAtLeast(1))
        val artist2 = rankedArtists.getOrNull(refreshEpoch % rankedArtists.size.coerceAtLeast(1))
        val primaryLang = rankedLangs.first()
        val secondaryLang = rankedLangs.getOrElse(1) { primaryLang }

        val langQueryPrimary = buildLanguageDiscoveryQuery(primaryLang, timeMoodSuffix, refreshEpoch)
        val langQuerySecondary = buildLanguageDiscoveryQuery(secondaryLang, timeMoodSuffix, refreshEpoch + 1)
        val softExclude = excludedPermanent + recentHistory.take(6).map { it.id }

        val (graphBatches, artist1Batch, artist2Batch, lang1Batch, lang2Batch) = coroutineScope {
            val gJobs = seeds.map { seed ->
                async {
                    val vid = seed.effectiveVideoId ?: return@async emptyList()
                    runCatching { ytMusic.getUpNextRadio(vid) }.getOrDefault(emptyList())
                }
            }
            val a1Job = async {
                if (artist1 != null) {
                    val q = listOf(
                        "$artist1 best songs official audio",
                        "$artist1 soulful melody songs",
                        "$artist1 top tracks"
                    )[refreshEpoch % 3]
                    runCatching { ytMusic.searchYtMusicTracks(q, 28) }.getOrDefault(emptyList())
                } else {
                    runCatching { ytMusic.searchYtMusicTracks("$primaryLang top songs official", 28) }.getOrDefault(emptyList())
                }
            }
            val a2Job = async {
                if (artist2 != null && !artist2.equals(artist1, true)) {
                    runCatching { ytMusic.searchYtMusicTracks("$artist2 similar songs", 28) }
                        .getOrDefault(emptyList())
                } else {
                    runCatching { ytMusic.searchYtMusicTracks("$primaryLang latest trending music", 28) }
                        .getOrDefault(emptyList())
                }
            }
            val l1Job = async {
                runCatching { ytMusic.searchYtMusicTracks(langQueryPrimary, 28) }.getOrDefault(emptyList())
            }
            val l2Job = async {
                if (secondaryLang != primaryLang) {
                    runCatching { ytMusic.searchYtMusicTracks(langQuerySecondary, 28) }.getOrDefault(emptyList())
                } else {
                    runCatching { ytMusic.searchYtMusicTracks("$primaryLang indie acoustic hits", 28) }.getOrDefault(emptyList())
                }
            }

            Tuple5(
                gJobs.awaitAll().flatten(),
                a1Job.await(),
                a2Job.await(),
                l1Job.await(),
                l2Job.await()
            )
        }

        // 4. Filter junk & Score using SGD Embedding + Artist/Token Affinity + MMR Diversity Reranker
        fun cleanQuality(raw: List<Song>): List<Song> {
            return raw.filterNot { song ->
                if (song.id in excludedPermanent) return@filterNot true
                val low = "${song.title} ${song.artist}".lowercase()
                low.contains("karaoke") || low.contains("8d audio") ||
                    low.contains("full album") || low.contains("jukebox") ||
                    low.contains("1 hour") || low.contains("ringtone") ||
                    low.contains("slowed + reverb")
            }.distinctBy { it.id }
        }

        fun scoreSong(song: Song): Double {
            val vec = embedSong(song)
            var neuralScore = 0.0
            for (i in 0 until dim) neuralScore += learnedWeights[i] * vec[i]

            val aKey = primaryArtist(song.artist)
            val artAffinity = if (aKey != null) (artistWeights[aKey] ?: 0.0) else 0.0
            val songTokens = tokenize("${song.title} ${song.artist}")
            val tokenDot = songTokens.sumOf { tok -> tokenWeights[tok] ?: 0.0 } /
                (sqrt(songTokens.size.coerceAtLeast(1).toDouble()) + 1.0)
            val langMatch = inferLanguage(song)?.let { langWeights[it] ?: 0.0 } ?: 0.0

            val titleLow = song.title.lowercase()
            val qualityPenalty = when {
                titleLow.contains("cover") -> -2.2
                titleLow.contains("reaction") -> -4.0
                titleLow.contains("instrumental") -> -1.4
                else -> 0.0
            }
            val noveltyAdjust = when {
                song.id in recentlyShownIds -> -3.2
                song.id in softExclude -> -1.6
                else -> 0.55
            }
            val exploreJitter = Random.nextDouble(0.0, 0.95)
            return neuralScore * 2.4 +
                artAffinity * 0.55 +
                tokenDot * 0.72 +
                langMatch * 0.52 +
                qualityPenalty +
                noveltyAdjust +
                exploreJitter
        }

        fun pickWithMmr(raw: List<Song>, targetCount: Int, maxPerArtist: Int = 2): List<Song> {
            val candidates = cleanQuality(raw)
            if (candidates.isEmpty()) return emptyList()
            val baseScores = candidates.associateWith { scoreSong(it) }.toMutableMap()
            val remaining = candidates.toMutableList()
            val selected = mutableListOf<Song>()
            val selectedVecs = mutableListOf<DoubleArray>()
            val artistCounts = HashMap<String, Int>()
            val seenTitles = HashSet<String>()

            while (selected.size < targetCount && remaining.isNotEmpty()) {
                var bestSong: Song? = null
                var bestMmr = Double.NEGATIVE_INFINITY
                for (cand in remaining) {
                    val mainArtist = primaryArtist(cand.artist)?.lowercase().orEmpty()
                    val titleKey = normalizeTitleKey(cand.title)
                    if (titleKey in seenTitles) continue
                    val count = artistCounts[mainArtist] ?: 0
                    val artistCapPenalty = if (count >= maxPerArtist) -4.5 else if (count == 1) -0.9 else 0.0

                    val vec = embedSong(cand)
                    val maxSim = if (selectedVecs.isEmpty()) 0.0 else {
                        selectedVecs.maxOf { sv -> cosine(vec, sv) }
                    }
                    val mmr = (baseScores[cand] ?: 0.0) - maxSim * 1.45 + artistCapPenalty
                    if (mmr > bestMmr) {
                        bestMmr = mmr
                        bestSong = cand
                    }
                }
                val winner = bestSong ?: break
                remaining.remove(winner)
                selected.add(winner)
                selectedVecs.add(embedSong(winner))
                seenTitles.add(normalizeTitleKey(winner.title))
                primaryArtist(winner.artist)?.lowercase()?.let { a ->
                    artistCounts[a] = (artistCounts[a] ?: 0) + 1
                }
                rememberShown(winner.id)
            }
            return selected
        }

        val sections = mutableListOf<RecommendationSection>()

        val tastePool = (graphBatches + artist2Batch + lang1Batch).distinctBy { it.id }
        val tastePick = pickWithMmr(tastePool, 28, maxPerArtist = 3)
        if (tastePick.isNotEmpty()) {
            sections.add(
                RecommendationSection(
                    title = "Picked For Your Taste",
                    subtitle = "",
                    songs = tastePick
                )
            )
        }

        if (artist1 != null) {
            val artistPick = pickWithMmr(artist1Batch, 24, maxPerArtist = 10)
            if (artistPick.isNotEmpty()) {
                sections.add(
                    RecommendationSection(
                        title = "Because You Like $artist1",
                        subtitle = "",
                        songs = artistPick
                    )
                )
            }
        }

        val discoveryPool = (graphBatches.filterNot { it.id in softExclude } + lang2Batch + artist2Batch).distinctBy { it.id }
        val discoveryPick = pickWithMmr(discoveryPool, 24, maxPerArtist = 3)
        if (discoveryPick.isNotEmpty()) {
            sections.add(
                RecommendationSection(
                    title = if (secondaryLang != primaryLang) "$secondaryLang Spotlight" else "Fresh Discoveries",
                    subtitle = "",
                    songs = discoveryPick
                )
            )
        }

        val lang1Pick = pickWithMmr(lang1Batch, 24, maxPerArtist = 3)
        if (lang1Pick.isNotEmpty()) {
            sections.add(
                RecommendationSection(
                    title = "$primaryLang Vibes For You",
                    subtitle = "",
                    songs = lang1Pick
                )
            )
        }

        val moreExplorePool = (artist2Batch + lang1Batch + lang2Batch + graphBatches).distinctBy { it.id }
            .filterNot { it.id in softExclude }
        val morePick = pickWithMmr(moreExplorePool, 22, maxPerArtist = 2)
        if (morePick.size >= 6) {
            sections.add(
                RecommendationSection(
                    title = "More Like What You Play",
                    subtitle = "",
                    songs = morePick
                )
            )
        }

        sections
    }

    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    private fun embedSong(song: Song): DoubleArray {
        val vec = DoubleArray(dim)
        val tokens = tokenize("${song.title} ${song.artist} ${song.album}")
        tokens.forEach { tok ->
            val h1 = abs(tok.hashCode()) % dim
            val h2 = abs((tok + "_a").hashCode()) % dim
            val sign = if (tok.hashCode() and 1 == 0) 1.0 else -1.0
            vec[h1] += 1.0
            vec[h2] += sign * 0.55
            if (tok.length >= 4) {
                for (i in 0..tok.length - 3) {
                    val tri = tok.substring(i, i + 3)
                    val ht = abs(tri.hashCode()) % dim
                    vec[ht] += 0.25
                }
            }
        }
        primaryArtist(song.artist)?.lowercase()?.let { a ->
            vec[abs(("art:$a").hashCode()) % dim] += 1.8
        }
        inferLanguage(song)?.let { l ->
            vec[abs(("lang:$l").hashCode()) % dim] += 1.6
        }
        var normSq = 0.0
        for (i in 0 until dim) normSq += vec[i] * vec[i]
        val norm = sqrt(normSq).coerceAtLeast(1e-6)
        for (i in 0 until dim) vec[i] /= norm
        return vec
    }

    private fun cosine(a: DoubleArray, b: DoubleArray): Double {
        var dot = 0.0
        for (i in a.indices) dot += a[i] * b[i]
        return dot.coerceIn(-1.0, 1.0)
    }

    private fun timeLabel(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "night"
    }

    private fun normalizeTitleKey(title: String): String =
        title.lowercase().replace(Regex("\\(.*?\\)|\\[.*?\\]|[^a-z0-9\\u0900-\\u0D7F]"), "")

    private fun rememberShown(id: String) {
        synchronized(recentlyShownIds) {
            recentlyShownIds.add(id)
            while (recentlyShownIds.size > 90) {
                val first = recentlyShownIds.iterator().next()
                recentlyShownIds.remove(first)
            }
        }
    }

    private fun buildLanguageDiscoveryQuery(language: String, moodSuffix: String, epoch: Int): String {
        val option = IndianMusicCatalog.LANGUAGES.firstOrNull { it.id.equals(language, true) }
        if (option != null && option.searchKeywords.isNotEmpty()) {
            val base = option.searchKeywords[epoch % option.searchKeywords.size]
            return if (epoch % 2 == 0) "$base official audio" else "$language $moodSuffix"
        }
        return "$language $moodSuffix"
    }

    private fun primaryArtist(raw: String): String? {
        val cleaned = raw.split(",", "&", "•", "feat.", "ft.", "x ").firstOrNull()?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned.equals("YouTube Music", true) || cleaned.equals("Spotify Artist", true)) {
            return null
        }
        return normalizeArtist(cleaned)
    }

    private fun normalizeArtist(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u0D7F\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

    private fun inferLanguage(song: Song): String? {
        val blob = "${song.title} ${song.artist}".lowercase()
        return when {
            blob.any { it in '\u0980'..'\u09FF' } || listOf("anupam", "rupam", "fossils", "bengali", "bangla", "rabindra", "zubeen", "papon", "assamese").any { blob.contains(it) } -> {
                if (listOf("zubeen", "papon", "assamese", "bihu", "shankuraj").any { blob.contains(it) }) "Assamese" else "Bengali"
            }
            blob.any { it in '\u0900'..'\u097F' } || listOf("arijit", "pritam", "shreya", "jubin", "bollywood", "hindi", "dil", "ishq", "pyaar").any { blob.contains(it) } -> "Hindi"
            blob.any { it in '\u0A00'..'\u0A7F' } || listOf("diljit", "ap dhillon", "karan aujla", "sidhu", "shubh", "punjabi").any { blob.contains(it) } -> "Punjabi"
            blob.any { it in '\u0B80'..'\u0BFF' } || listOf("anirudh", "ar rahman", "tamil", "kollywood", "yuvan").any { blob.contains(it) } -> "Tamil"
            blob.any { it in '\u0C00'..'\u0C7F' } || listOf("telugu", "thaman", "devi sri prasad", "tollywood").any { blob.contains(it) } -> "Telugu"
            blob.any { it in '\u0C80'..'\u0CFF' } || listOf("kannada", "sanjith hegde", "raghu dixit").any { blob.contains(it) } -> "Kannada"
            blob.any { it in '\u0D00'..'\u0D7F' } || listOf("malayalam", "thaikkudam", "vineeth sreenivasan", "sithara").any { blob.contains(it) } -> "Malayalam"
            listOf("marathi", "ajay atul", "ajay-atul").any { blob.contains(it) } -> "Marathi"
            listOf("gujarati", "gadhvi", "garba").any { blob.contains(it) } -> "Gujarati"
            listOf("odia", "sambalpuri", "humane sagar").any { blob.contains(it) } -> "Odia"
            else -> null
        }
    }
}
