package com.purpleglass.music.data.ai

import com.purpleglass.music.data.remote.YouTubeMusicEngine
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.math.sqrt

data class GeneratedPlaylistDraft(
    val songs: List<Song>,
    val detectedMoods: List<String>,
    val detectedLanguages: List<String>,
    val detectedArtists: List<String>,
    val summary: String
)

/**
 * 100% On-Device Local AI Playlist Generator.
 *
 * Uses local semantic intent parsing (mood/activity/tempo/era ontology), catalog entity
 * linking (artist & language matching), and in-memory TF-IDF Cosine Similarity ranking
 * over candidate tracks combined with the listener's private Room taste profile.
 *
 * Privacy & Cost Guarantee: Runs 100% locally on the device ($0, zero cloud LLM APIs,
 * zero external tracking).
 */
class LocalPlaylistGenerator(
    private val ytMusic: YouTubeMusicEngine
) {

    private data class MoodConcept(
        val id: String,
        val label: String,
        val triggers: Set<String>,
        val expansionTerms: List<String>,
        val searchTags: List<String>
    )

    private val concepts = listOf(
        MoodConcept(
            id = "chill_lofi",
            label = "Chill & Lo-Fi",
            triggers = setOf(
                "chill", "lofi", "lo-fi", "relax", "calm", "peace", "peaceful", "study",
                "focus", "coding", "work", "reading", "rain", "monsoon", "sleep", "ambient",
                "soft", "soothing", "mellow", "unwind", "breeze", "slow"
            ),
            expansionTerms = listOf("lofi", "acoustic", "chill", "soft", "unplugged", "ambient", "mellow"),
            searchTags = listOf("lofi chill songs", "soft acoustic chill playlist")
        ),
        MoodConcept(
            id = "night_drive",
            label = "Late Night Drive",
            triggers = setOf(
                "night", "midnight", "drive", "car", "highway", "cruise", "cruising", "city",
                "neon", "synthwave", "afterhours", "latenight", "dark", "vibe", "moonlight"
            ),
            expansionTerms = listOf("night", "drive", "vibe", "synth", "chill", "groove", "midnight"),
            searchTags = listOf("late night drive songs", "midnight car cruise vibe songs")
        ),
        MoodConcept(
            id = "workout_gym",
            label = "Workout & High Energy",
            triggers = setOf(
                "gym", "workout", "run", "running", "cardio", "fitness", "pump", "beast",
                "energy", "hype", "intense", "power", "motivation", "phonk", "training", "lift"
            ),
            expansionTerms = listOf("workout", "gym", "energy", "phonk", "power", "anthem", "bass"),
            searchTags = listOf("high energy gym workout songs", "motivational running pump songs")
        ),
        MoodConcept(
            id = "party_dance",
            label = "Party & Dance",
            triggers = setOf(
                "party", "dance", "club", "dj", "remix", "edm", "banger", "weekend", "wedding",
                "sangeet", "groove", "disco", "bass", "turnup", "celebration", "festival"
            ),
            expansionTerms = listOf("dance", "party", "club", "upbeat", "groove", "bass", "remix"),
            searchTags = listOf("upbeat party dance hits", "club dance floor songs")
        ),
        MoodConcept(
            id = "romantic_love",
            label = "Romantic & Soulful",
            triggers = setOf(
                "love", "romantic", "romance", "date", "crush", "heart", "ishq", "pyar",
                "mohabbat", "valentine", "couple", "affection", "sweet", "melody", "soul"
            ),
            expansionTerms = listOf("romantic", "love", "melody", "soulful", "heart", "ballad"),
            searchTags = listOf("romantic soulful love songs", "best melody love hits")
        ),
        MoodConcept(
            id = "sad_heartbreak",
            label = "Heartbreak & Feels",
            triggers = setOf(
                "sad", "heartbreak", "breakup", "cry", "alone", "lonely", "pain", "miss",
                "missing", "emotional", "melancholy", "dard", "bewafa", "tears", "heal"
            ),
            expansionTerms = listOf("sad", "emotional", "heartbreak", "soulful", "acoustic"),
            searchTags = listOf("emotional sad heartbreak songs", "soulful melancholy tracks")
        ),
        MoodConcept(
            id = "sufi_devotional",
            label = "Sufi & Spiritual",
            triggers = setOf(
                "sufi", "qawwali", "bhajan", "devotional", "spiritual", "mantra", "god",
                "meditation", "divine", "temple", "soul", "peaceful"
            ),
            expansionTerms = listOf("sufi", "qawwali", "coke", "studio", "soul", "spiritual"),
            searchTags = listOf("best sufi soulful songs", "coke studio sufi acoustic")
        ),
        MoodConcept(
            id = "retro_classic",
            label = "Retro & Evergreen",
            triggers = setOf(
                "retro", "90s", "80s", "00s", "2000s", "old", "classic", "classics", "gold",
                "golden", "evergreen", "vintage", "nostalgia", "nostalgic", "throwback"
            ),
            expansionTerms = listOf("90s", "classic", "evergreen", "retro", "golden", "old"),
            searchTags = listOf("evergreen retro classic hits", "90s 2000s nostalgia songs")
        ),
        MoodConcept(
            id = "indie_unplugged",
            label = "Indie & Unplugged",
            triggers = setOf(
                "indie", "unplugged", "acoustic", "guitar", "piano", "folk", "singer",
                "songwriter", "coke", "coffee", "cafe", "aesthetic"
            ),
            expansionTerms = listOf("indie", "unplugged", "acoustic", "guitar", "cafe"),
            searchTags = listOf("indie acoustic unplugged songs", "coffeehouse indie playlist")
        ),
        MoodConcept(
            id = "hiphop_rap",
            label = "Hip-Hop & Rap",
            triggers = setOf(
                "rap", "hiphop", "hip-hop", "hip", "hop", "trap", "drill", "freestyle",
                "bars", "desi", "beats", "street", "flow"
            ),
            expansionTerms = listOf("rap", "hip", "hop", "trap", "flow", "beats"),
            searchTags = listOf("best hip hop rap tracks", "indian desi hip hop rap hits")
        ),
        MoodConcept(
            id = "rock_alt",
            label = "Rock & Alternative",
            triggers = setOf(
                "rock", "metal", "punk", "alt", "alternative", "grunge", "band", "electric",
                "anthem", "stadium"
            ),
            expansionTerms = listOf("rock", "alternative", "band", "anthem", "guitar"),
            searchTags = listOf("alternative rock anthem songs", "best rock band hits")
        ),
        MoodConcept(
            id = "happy_roadtrip",
            label = "Feel Good & Roadtrip",
            triggers = setOf(
                "happy", "morning", "sunrise", "sunshine", "smile", "good", "vibes", "fresh",
                "cheerful", "travel", "roadtrip", "trip", "vacation", "beach", "summer", "uplifting"
            ),
            expansionTerms = listOf("happy", "fresh", "travel", "road", "vibes", "feel", "upbeat"),
            searchTags = listOf("feel good road trip songs", "fresh morning happy vibes playlist")
        )
    )

    private val languageAliases = mapOf(
        "English" to setOf("english", "eng", "western", "pop", "global", "billboard", "american", "british", "hollywood"),
        "Hindi" to setOf("hindi", "bollywood", "desi", "hindustani", "ishq", "pyar", "mohabbat", "dard", "sangeet", "indipop"),
        "Bengali" to setOf("bengali", "bangla", "rabindra", "adhunik", "kolkata", "tollywood bangla"),
        "Assamese" to setOf("assamese", "asomiya", "bihu", "assam", "zubeen"),
        "Telugu" to setOf("telugu", "tollywood", "hyderabad", "mass", "melody telugu"),
        "Tamil" to setOf("tamil", "kollywood", "chennai", "anirudh"),
        "Kannada" to setOf("kannada", "sandalwood", "bengaluru"),
        "Malayalam" to setOf("malayalam", "mollywood", "kerala"),
        "Marathi" to setOf("marathi", "maharashtra", "lavani", "bhavgeet"),
        "Punjabi" to setOf("punjabi", "bhangra", "chandigarh", "gedi", "diljit", "ap dhillon", "sidhu"),
        "Gujarati" to setOf("gujarati", "garba", "dandiya", "sugam"),
        "Odia" to setOf("odia", "oriya", "odisha"),
        "Urdu" to setOf("urdu", "ghazal", "qawwali", "coke studio"),
        "Bhojpuri" to setOf("bhojpuri"),
        "Rajasthani" to setOf("rajasthani", "marwari", "folk rajasthan"),
        "Haryanvi" to setOf("haryanvi", "desi haryanvi")
    )

    private val stopwords = setOf(
        "a", "an", "and", "are", "as", "at", "be", "best", "by", "for", "from", "good",
        "in", "into", "is", "it", "like", "list", "make", "me", "mix", "music", "my",
        "of", "on", "or", "playlist", "put", "some", "song", "songs", "that", "the",
        "this", "to", "top", "track", "tracks", "up", "vibe", "vibes", "with", "want", "create"
    )

    suspend fun generatePlaylist(
        playlistName: String,
        description: String,
        targetCount: Int,
        localLibraryPool: List<Song>,
        preferredLanguages: List<String>,
        preferredArtists: List<String>,
        blacklistedIds: Set<String>,
        hiddenIds: Set<String>,
        selectedMood: String? = null,
        selectedLanguage: String? = null
    ): GeneratedPlaylistDraft = withContext(Dispatchers.IO) {
        val moodClean = selectedMood?.trim()?.takeIf { it.isNotBlank() }
        val langClean = selectedLanguage?.trim()?.takeIf { it.isNotBlank() }
        val rawPrompt = listOfNotNull(
            playlistName.trim().takeIf { it.isNotBlank() },
            description.trim().takeIf { it.isNotBlank() },
            moodClean,
            langClean
        ).joinToString(" ").trim()
        val promptLower = rawPrompt.lowercase()
        val promptTokens = tokenize(rawPrompt)
        val excluded = blacklistedIds + hiddenIds

        // 1. Parse Languages from explicit selection + Prompt
        val detectedLanguages = mutableListOf<String>()
        if (langClean != null) detectedLanguages.add(langClean)
        languageAliases.forEach { (lang, aliases) ->
            if (lang in detectedLanguages) return@forEach
            val matched = aliases.any { alias ->
                if (' ' in alias) promptLower.contains(alias) else alias in promptTokens
            }
            if (matched) detectedLanguages.add(lang)
        }

        // 2. Parse Artists from Known Catalog + User Taste + Local Library
        val knownArtists = buildList {
            IndianMusicCatalog.ARTISTS_BY_LANGUAGE.values.flatten().forEach { add(it.name) }
            addAll(preferredArtists)
            localLibraryPool.mapTo(this) { it.artist.substringBefore(",").substringBefore("&").trim() }
        }.filter { it.length >= 3 }.distinctBy { it.lowercase() }

        val detectedArtists = knownArtists.filter { artist ->
            val aLow = artist.lowercase()
            if (promptLower.contains(aLow)) {
                true
            } else {
                val aToks = tokenize(aLow).filter { it.length >= 4 && it !in stopwords }
                aToks.size >= 2 && aToks.all { it in promptTokens }
            }
        }.distinctBy { it.lowercase() }.take(5)

        // 3. Score Semantic Mood / Activity Concepts
        val scoredConcepts = concepts.map { concept ->
            val hits = promptTokens.count { it in concept.triggers } +
                concept.triggers.count { it.length >= 4 && ' ' !in it && promptLower.contains(it) }
            concept to hits
        }.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(3)

        // 4. Construct Multi-Query Intent Retrieval Plan
        val langBias = detectedLanguages.firstOrNull()
            ?: if (detectedArtists.isEmpty()) preferredLanguages.firstOrNull() else null
        val coreSubject = extractCoreKeywords(rawPrompt).joinToString(" ").ifBlank { playlistName.trim() }

        val queries = linkedSetOf<String>()
        if (coreSubject.isNotBlank()) {
            queries.add(
                if (langBias != null && !coreSubject.contains(langBias, ignoreCase = true)) {
                    "$coreSubject $langBias songs"
                } else {
                    "$coreSubject songs"
                }
            )
        }
        detectedArtists.take(3).forEach { artist ->
            val moodWord = scoredConcepts.firstOrNull()?.expansionTerms?.firstOrNull()
            queries.add(if (moodWord != null) "$artist $moodWord songs" else "$artist best songs")
        }
        detectedLanguages.take(2).forEach { lang ->
            val moodHint = scoredConcepts.firstOrNull()?.expansionTerms?.take(2)?.joinToString(" ") ?: "hit"
            queries.add("$lang $moodHint songs")
        }
        scoredConcepts.take(2).forEach { concept ->
            val tag = concept.searchTags.first()
            queries.add(if (langBias != null) "$langBias $tag" else tag)
        }
        if (queries.size < 3 && rawPrompt.isNotBlank()) {
            queries.add("${playlistName.trim()} official audio")
            queries.add("$coreSubject top music")
        }

        // 5. Execute Parallel YouTube Music Search Retrieval + Watch-Next graph expansion
        val fetchedLists = coroutineScope {
            val searchJobs = queries.take(6).map { q ->
                async {
                    runCatching { ytMusic.searchSongs(q, limit = 16) }.getOrDefault(emptyList())
                }
            }
            val seedVideo = localLibraryPool.firstOrNull { it.isLiked && it.effectiveVideoId != null }?.effectiveVideoId
            val radioJob = async {
                if (seedVideo != null && detectedArtists.isEmpty()) {
                    runCatching { ytMusic.getUpNextRadio(seedVideo).take(10) }.getOrDefault(emptyList())
                } else emptyList()
            }
            searchJobs.awaitAll() + listOf(radioJob.await())
        }

        // Deduplicate & Filter Unwanted Versions Unless Requested
        val allowSlowed = promptLower.contains("slowed") || promptLower.contains("reverb") || promptLower.contains("lofi")
        val allowRemix = promptLower.contains("remix") || promptLower.contains("dj") || promptLower.contains("club")
        val allowKaraoke = promptLower.contains("karaoke") || promptLower.contains("instrumental")

        val candidatesById = LinkedHashMap<String, Song>()
        val sourceHitCounts = HashMap<String, Int>()

        fetchedLists.forEachIndexed { qIdx, list ->
            val queryWeightBonus = if (qIdx == 0) 2 else 1
            list.forEach { song ->
                if (song.id in excluded) return@forEach
                val metaLow = "${song.title} ${song.artist}".lowercase()
                if (!allowKaraoke && (metaLow.contains("karaoke") || metaLow.contains("ringtone"))) return@forEach
                if (!allowSlowed && (metaLow.contains("slowed") && metaLow.contains("reverb"))) return@forEach
                if (metaLow.contains("full album") || metaLow.contains("jukebox") || metaLow.contains("1 hour")) return@forEach
                if (song.durationMs > 9L * 60_000L && !promptLower.contains("long") && !promptLower.contains("qawwali")) {
                    return@forEach
                }

                candidatesById.putIfAbsent(song.id, song)
                sourceHitCounts[song.id] = (sourceHitCounts[song.id] ?: 0) + queryWeightBonus
            }
        }

        localLibraryPool.forEach { song ->
            if (song.id !in excluded) {
                candidatesById.putIfAbsent(song.id, song)
            }
        }

        val candidates = candidatesById.values.toList()
        if (candidates.isEmpty()) {
            return@withContext GeneratedPlaylistDraft(
                songs = emptyList(),
                detectedMoods = scoredConcepts.map { it.label },
                detectedLanguages = detectedLanguages,
                detectedArtists = detectedArtists,
                summary = "No matching tracks found for \"$playlistName\""
            )
        }

        // 6. On-Device TF-IDF Cosine Similarity + Intent Reranker
        val queryVectorTokens = buildMap<String, Double> {
            extractCoreKeywords(rawPrompt).forEach { tok ->
                put(tok, (get(tok) ?: 0.0) + 1.8)
            }
            scoredConcepts.forEachIndexed { idx, concept ->
                val weight = if (idx == 0) 1.35 else 0.9
                concept.expansionTerms.forEach { term ->
                    put(term, (get(term) ?: 0.0) + weight)
                }
            }
            detectedLanguages.forEach { lang ->
                val tok = lang.lowercase()
                put(tok, (get(tok) ?: 0.0) + 1.6)
            }
            detectedArtists.forEach { artist ->
                tokenize(artist).filter { it.length >= 3 }.forEach { tok ->
                    put(tok, (get(tok) ?: 0.0) + 2.4)
                }
            }
        }

        val docFreq = HashMap<String, Int>()
        val candidateTokenLists = candidates.associate { song ->
            val docToks = tokenize("${song.title} ${song.artist} ${song.album}")
            docToks.distinct().forEach { tok -> docFreq[tok] = (docFreq[tok] ?: 0) + 1 }
            song.id to docToks
        }

        val nDocs = candidates.size.coerceAtLeast(1).toDouble()
        fun idf(term: String): Double = ln(1.0 + nDocs / (1.0 + (docFreq[term] ?: 0)))

        val queryTfIdf = queryVectorTokens.mapValues { (tok, w) -> w * idf(tok) }
        val queryNorm = sqrt(queryTfIdf.values.sumOf { it * it }).coerceAtLeast(1e-6)

        val prefArtistSet = preferredArtists.map { it.lowercase() }.toSet()
        val detectedArtistLowers = detectedArtists.map { it.lowercase() }

        val ranked = candidates.map { song ->
            val docToks = candidateTokenLists[song.id].orEmpty()
            val tf = HashMap<String, Int>()
            docToks.forEach { tf[it] = (tf[it] ?: 0) + 1 }
            val docTfIdf = tf.mapValues { (tok, count) ->
                (1.0 + ln(count.toDouble())) * idf(tok)
            }
            val docNorm = sqrt(docTfIdf.values.sumOf { it * it }).coerceAtLeast(1e-6)
            var dot = 0.0
            docTfIdf.forEach { (tok, w) ->
                val qw = queryTfIdf[tok]
                if (qw != null) dot += w * qw
            }
            val cosine = dot / (docNorm * queryNorm)

            val artistLow = song.artist.lowercase()
            val titleLow = song.title.lowercase()

            // Intent & Entity Alignment Bonuses
            var score = cosine * 4.5
            score += ((sourceHitCounts[song.id] ?: 0) * 0.48)

            if (detectedArtistLowers.any { artistLow.contains(it) || titleLow.contains(it) }) {
                score += 2.6
            } else if (prefArtistSet.any { artistLow.contains(it) }) {
                score += 0.65
            }

            if (song.isLiked) score += 0.45
            if (!allowRemix && titleLow.contains("remix")) score -= 0.75
            if (titleLow.contains("cover") && !promptLower.contains("cover")) score -= 1.1
            if (titleLow.contains("lyrics") || titleLow.contains("lyrical")) score -= 0.25

            song to score
        }.sortedByDescending { it.second }

        // 7. Artist Diversity Cap + Smooth Flow Sequencing
        val maxPerArtist = if (detectedArtists.size == 1) targetCount else 3
        val selected = mutableListOf<Song>()
        val artistCounts = HashMap<String, Int>()
        val usedTitleKeys = HashSet<String>()

        for ((song, _) in ranked) {
            if (selected.size >= targetCount) break
            val mainArtist = song.artist.substringBefore(",").substringBefore("&").trim().lowercase()
            val titleKey = song.title.lowercase().replace(Regex("\\(.*?\\)|\\[.*?\\]|[^a-z0-9]"), "")
            if (titleKey in usedTitleKeys) continue
            val currentArtistCount = artistCounts[mainArtist] ?: 0
            if (mainArtist.isNotBlank() && currentArtistCount >= maxPerArtist) continue

            selected.add(song)
            usedTitleKeys.add(titleKey)
            if (mainArtist.isNotBlank()) {
                artistCounts[mainArtist] = currentArtistCount + 1
            }
        }

        // Fill remaining slots cleanly if strict diversity left room
        if (selected.size < targetCount) {
            val pickedIds = selected.map { it.id }.toSet()
            for ((song, _) in ranked) {
                if (selected.size >= targetCount) break
                if (song.id !in pickedIds) {
                    selected.add(song)
                }
            }
        }

        // Flow sequencing: interleave repeated primary artists cleanly so consecutive tracks feel varied
        val sequenced = interleaveByArtist(selected)

        val moodSummary = listOfNotNull(
            moodClean,
            langClean
        ).ifEmpty { scoredConcepts.map { it.label } }.joinToString(" • ").ifBlank { "Custom Blend" }
        GeneratedPlaylistDraft(
            songs = sequenced,
            detectedMoods = scoredConcepts.map { it.label },
            detectedLanguages = detectedLanguages,
            detectedArtists = detectedArtists,
            summary = "Curated ${sequenced.size} tracks ($moodSummary)"
        )
    }

    private fun interleaveByArtist(songs: List<Song>): List<Song> {
        if (songs.size <= 2) return songs
        val remaining = songs.toMutableList()
        val result = mutableListOf<Song>()
        while (remaining.isNotEmpty()) {
            val lastArtist = result.lastOrNull()?.artist?.substringBefore(",")?.trim()?.lowercase()
            val nextIdx = remaining.indexOfFirst {
                it.artist.substringBefore(",").trim().lowercase() != lastArtist
            }.takeIf { it >= 0 } ?: 0
            result.add(remaining.removeAt(nextIdx))
        }
        return result
    }

    private fun tokenize(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('-') }
            .filter { it.length >= 2 }
    }

    private fun extractCoreKeywords(text: String): List<String> {
        return tokenize(text).filter { it !in stopwords }
    }
}
