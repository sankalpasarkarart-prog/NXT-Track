package com.purpleglass.music.data.prefs

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

data class SavedPlaybackSnapshot(
    val queue: List<Song>,
    val currentIndex: Int,
    val positionMs: Long,
    val durationMs: Long
)

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("nxt_track_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _userName = MutableStateFlow(prefs.getString(KEY_USER_NAME, null))
    val userName: StateFlow<String?> = _userName.asStateFlow()

    private val _isDarkMode = MutableStateFlow(prefs.getBoolean(KEY_DARK_MODE, true))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _downloadQuality = MutableStateFlow(loadInitialQuality())
    val downloadQuality: StateFlow<DownloadQuality> = _downloadQuality.asStateFlow()

    private val _incognitoMode = MutableStateFlow(loadInitialIncognito())
    val incognitoMode: StateFlow<Boolean> = _incognitoMode.asStateFlow()

    private val _crossfadeEnabled = MutableStateFlow(loadInitialCrossfadeEnabled())
    val crossfadeEnabled: StateFlow<Boolean> = _crossfadeEnabled.asStateFlow()

    private val _crossfadeSeconds = MutableStateFlow(loadInitialCrossfadeSeconds())
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    private val _backgroundPlayEnabled = MutableStateFlow(loadInitialBackgroundPlay())
    val backgroundPlayEnabled: StateFlow<Boolean> = _backgroundPlayEnabled.asStateFlow()

    private val _speakerKillSwitchEnabled = MutableStateFlow(loadInitialSpeakerKillSwitch())
    val speakerKillSwitchEnabled: StateFlow<Boolean> = _speakerKillSwitchEnabled.asStateFlow()

    private val _preferredLanguages = MutableStateFlow(loadStringList(KEY_PREFERRED_LANGUAGES))
    val preferredLanguages: StateFlow<List<String>> = _preferredLanguages.asStateFlow()

    private val _preferredArtists = MutableStateFlow(loadStringList(KEY_PREFERRED_ARTISTS))
    val preferredArtists: StateFlow<List<String>> = _preferredArtists.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(
        prefs.getBoolean(KEY_ONBOARDING_DONE, !prefs.getString(KEY_USER_NAME, null).isNullOrBlank())
    )
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _profileImagePath = MutableStateFlow(prefs.getString(KEY_PROFILE_IMAGE_PATH, null))
    val profileImagePath: StateFlow<String?> = _profileImagePath.asStateFlow()

    private val _eqEnabled = MutableStateFlow(prefs.getBoolean(KEY_EQ_ENABLED, false))
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqPresetId = MutableStateFlow(prefs.getString(KEY_EQ_PRESET, "flat") ?: "flat")
    val eqPresetId: StateFlow<String> = _eqPresetId.asStateFlow()

    private val _eqBandLevelsMb = MutableStateFlow(loadEqBands())
    val eqBandLevelsMb: StateFlow<List<Int>> = _eqBandLevelsMb.asStateFlow()

    private val _eqBassBoost = MutableStateFlow(prefs.getInt(KEY_EQ_BASS, 0).coerceIn(0, 1000))
    val eqBassBoost: StateFlow<Int> = _eqBassBoost.asStateFlow()

    private val _eqVirtualizer = MutableStateFlow(prefs.getInt(KEY_EQ_VIRTUALIZER, 0).coerceIn(0, 1000))
    val eqVirtualizer: StateFlow<Int> = _eqVirtualizer.asStateFlow()

    private val _eqLoudnessMb = MutableStateFlow(prefs.getInt(KEY_EQ_LOUDNESS, 0).coerceIn(0, 1200))
    val eqLoudnessMb: StateFlow<Int> = _eqLoudnessMb.asStateFlow()

    private val _glassBlurDp = MutableStateFlow(loadInitialGlassBlur())
    val glassBlurDp: StateFlow<Float> = _glassBlurDp.asStateFlow()

    private val _glassTintAlpha = MutableStateFlow(loadInitialGlassTint())
    val glassTintAlpha: StateFlow<Float> = _glassTintAlpha.asStateFlow()

    private val _glassNoiseFactor = MutableStateFlow(loadInitialGlassNoise())
    val glassNoiseFactor: StateFlow<Float> = _glassNoiseFactor.asStateFlow()

    private val _glassRefraction = MutableStateFlow(loadInitialGlassRefraction())
    val glassRefraction: StateFlow<Float> = _glassRefraction.asStateFlow()

    private fun ensureDefaultsV33() {
        if (!prefs.getBoolean(KEY_DEFAULTS_V33, false)) {
            prefs.edit()
                .putFloat(KEY_GLASS_BLUR_DP, DEFAULT_GLASS_BLUR_DP)
                .putFloat(KEY_GLASS_TINT_ALPHA, DEFAULT_GLASS_TINT_ALPHA)
                .putFloat(KEY_GLASS_NOISE, DEFAULT_GLASS_NOISE)
                .putFloat(KEY_GLASS_REFRACTION, DEFAULT_GLASS_REFRACTION)
                .putBoolean(KEY_BACKGROUND_PLAY, false)
                .putBoolean(KEY_INCOGNITO, false)
                .putBoolean(KEY_CROSSFADE, true)
                .putInt(KEY_CROSSFADE_SECONDS, DEFAULT_CROSSFADE_SECONDS)
                .putString(KEY_QUALITY, DownloadQuality.HIGH.name)
                .putBoolean(KEY_SPEAKER_KILL_SWITCH, false)
                .putBoolean(KEY_DEFAULTS_V33, true)
                .apply()
        }
    }

    private fun loadInitialQuality(): DownloadQuality {
        ensureDefaultsV33()
        return runCatching {
            DownloadQuality.valueOf(prefs.getString(KEY_QUALITY, DownloadQuality.HIGH.name)!!)
        }.getOrDefault(DownloadQuality.HIGH)
    }

    private fun loadInitialIncognito(): Boolean {
        ensureDefaultsV33()
        return prefs.getBoolean(KEY_INCOGNITO, false)
    }

    private fun loadInitialCrossfadeEnabled(): Boolean {
        ensureDefaultsV33()
        return prefs.getBoolean(KEY_CROSSFADE, true)
    }

    private fun loadInitialCrossfadeSeconds(): Int {
        ensureDefaultsV33()
        return prefs.getInt(KEY_CROSSFADE_SECONDS, DEFAULT_CROSSFADE_SECONDS).coerceIn(1, 10)
    }

    private fun loadInitialBackgroundPlay(): Boolean {
        ensureDefaultsV33()
        return prefs.getBoolean(KEY_BACKGROUND_PLAY, false)
    }

    private fun loadInitialSpeakerKillSwitch(): Boolean {
        ensureDefaultsV33()
        return prefs.getBoolean(KEY_SPEAKER_KILL_SWITCH, false)
    }

    private fun loadInitialGlassBlur(): Float {
        ensureDefaultsV33()
        return prefs.getFloat(KEY_GLASS_BLUR_DP, DEFAULT_GLASS_BLUR_DP).coerceIn(0f, 44f)
    }

    private fun loadInitialGlassTint(): Float {
        ensureDefaultsV33()
        return prefs.getFloat(KEY_GLASS_TINT_ALPHA, DEFAULT_GLASS_TINT_ALPHA).coerceIn(0.10f, 0.92f)
    }

    private fun loadInitialGlassNoise(): Float {
        ensureDefaultsV33()
        return prefs.getFloat(KEY_GLASS_NOISE, DEFAULT_GLASS_NOISE).coerceIn(0f, 0.22f)
    }

    private fun loadInitialGlassRefraction(): Float {
        ensureDefaultsV33()
        return prefs.getFloat(KEY_GLASS_REFRACTION, DEFAULT_GLASS_REFRACTION).coerceIn(0f, 1f)
    }

    private fun loadEqBands(): List<Int> {
        val raw = prefs.getString(KEY_EQ_BANDS, null) ?: return listOf(0, 0, 0, 0, 0)
        val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        return if (parsed.isNotEmpty()) parsed else listOf(0, 0, 0, 0, 0)
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val type = object : TypeToken<List<String>>() {}.type
        return runCatching { gson.fromJson<List<String>>(raw, type) }.getOrNull().orEmpty()
            .filter { it.isNotBlank() }
    }

    val firstInstallTimestampMs: Long

    init {
        val existing = prefs.getLong(KEY_FIRST_INSTALL_MS, 0L)
        if (existing <= 0L) {
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_FIRST_INSTALL_MS, now).apply()
            firstInstallTimestampMs = now
        } else {
            firstInstallTimestampMs = existing
        }
    }

    fun pickUniqueOpeningSentence(): String {
        val savedBag = prefs.getString(KEY_SENTENCE_BAG, null)
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in OPENING_SENTENCES.indices }
            ?.toMutableList()
            ?: mutableListOf()

        if (savedBag.isEmpty()) {
            val lastIdx = prefs.getInt(KEY_LAST_SENTENCE_IDX, -1)
            val fresh = OPENING_SENTENCES.indices.shuffled().toMutableList()
            if (fresh.firstOrNull() == lastIdx && fresh.size > 1) {
                val first = fresh.removeAt(0)
                fresh.add(first)
            }
            savedBag.addAll(fresh)
        }

        val chosenIdx = savedBag.removeAt(0)
        prefs.edit()
            .putString(KEY_SENTENCE_BAG, savedBag.joinToString(","))
            .putInt(KEY_LAST_SENTENCE_IDX, chosenIdx)
            .apply()

        return OPENING_SENTENCES[chosenIdx]
    }

    fun shouldShowTasteBanner(hasRealizedTaste: Boolean): Boolean {
        if (hasRealizedTaste) return false
        val now = System.currentTimeMillis()
        val elapsedMs = now - firstInstallTimestampMs
        if (elapsedMs !in 0L until THREE_HOURS_MS) return false

        val cInstall = Calendar.getInstance().apply { timeInMillis = firstInstallTimestampMs }
        val cNow = Calendar.getInstance().apply { timeInMillis = now }
        return cInstall.get(Calendar.YEAR) == cNow.get(Calendar.YEAR) &&
            cInstall.get(Calendar.DAY_OF_YEAR) == cNow.get(Calendar.DAY_OF_YEAR)
    }

    fun savePlaybackSnapshot(queue: List<Song>, currentIndex: Int, positionMs: Long, durationMs: Long) {
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        val trimmedQueue = queue.take(50)
        val safeIdx = currentIndex.coerceIn(0, trimmedQueue.lastIndex)
        val json = runCatching { gson.toJson(trimmedQueue) }.getOrNull() ?: return
        prefs.edit()
            .putString(KEY_RESUME_QUEUE_JSON, json)
            .putInt(KEY_RESUME_INDEX, safeIdx)
            .putLong(KEY_RESUME_POS_MS, positionMs.coerceAtLeast(0L))
            .putLong(KEY_RESUME_DUR_MS, durationMs.coerceAtLeast(0L))
            .apply()
    }

    fun loadPlaybackSnapshot(): SavedPlaybackSnapshot? {
        val json = prefs.getString(KEY_RESUME_QUEUE_JSON, null) ?: return null
        val type = object : TypeToken<List<Song>>() {}.type
        val queue: List<Song> = runCatching { gson.fromJson<List<Song>>(json, type) }.getOrNull() ?: return null
        if (queue.isEmpty()) return null
        val idx = prefs.getInt(KEY_RESUME_INDEX, 0).coerceIn(0, queue.lastIndex)
        val pos = prefs.getLong(KEY_RESUME_POS_MS, 0L).coerceAtLeast(0L)
        val dur = prefs.getLong(KEY_RESUME_DUR_MS, 0L).coerceAtLeast(0L)
        return SavedPlaybackSnapshot(queue = queue, currentIndex = idx, positionMs = pos, durationMs = dur)
    }

    fun clearPlaybackSnapshot() {
        prefs.edit()
            .remove(KEY_RESUME_QUEUE_JSON)
            .remove(KEY_RESUME_INDEX)
            .remove(KEY_RESUME_POS_MS)
            .remove(KEY_RESUME_DUR_MS)
            .apply()
    }

    fun setUserName(name: String) {
        val trimmed = name.trim()
        prefs.edit().putString(KEY_USER_NAME, trimmed).apply()
        _userName.value = trimmed
    }

    fun setDarkMode(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply()
        _isDarkMode.value = dark
    }

    fun setDownloadQuality(quality: DownloadQuality) {
        prefs.edit().putString(KEY_QUALITY, quality.name).apply()
        _downloadQuality.value = quality
    }

    fun setIncognitoMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INCOGNITO, enabled).apply()
        _incognitoMode.value = enabled
        if (enabled) clearPlaybackSnapshot()
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CROSSFADE, enabled).apply()
        _crossfadeEnabled.value = enabled
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 10)
        prefs.edit().putInt(KEY_CROSSFADE_SECONDS, clamped).apply()
        _crossfadeSeconds.value = clamped
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_PLAY, enabled).apply()
        _backgroundPlayEnabled.value = enabled
    }

    fun setSpeakerKillSwitchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPEAKER_KILL_SWITCH, enabled).apply()
        _speakerKillSwitchEnabled.value = enabled
    }

    fun completeOnboarding(name: String, languages: List<String>, artists: List<String>) {
        val trimmed = name.trim().ifBlank { "Listener" }
        val cleanLangs = languages.distinct()
        val cleanArtists = artists.distinct()
        prefs.edit()
            .putString(KEY_USER_NAME, trimmed)
            .putString(KEY_PREFERRED_LANGUAGES, gson.toJson(cleanLangs))
            .putString(KEY_PREFERRED_ARTISTS, gson.toJson(cleanArtists))
            .putBoolean(KEY_ONBOARDING_DONE, true)
            .apply()
        _userName.value = trimmed
        _preferredLanguages.value = cleanLangs
        _preferredArtists.value = cleanArtists
        _onboardingCompleted.value = true
    }

    fun updateMusicTaste(languages: List<String>, artists: List<String>) {
        val cleanLangs = languages.distinct()
        val cleanArtists = artists.distinct()
        prefs.edit()
            .putString(KEY_PREFERRED_LANGUAGES, gson.toJson(cleanLangs))
            .putString(KEY_PREFERRED_ARTISTS, gson.toJson(cleanArtists))
            .apply()
        _preferredLanguages.value = cleanLangs
        _preferredArtists.value = cleanArtists
    }

    fun setProfileImagePath(path: String?) {
        if (path.isNullOrBlank()) {
            prefs.edit().remove(KEY_PROFILE_IMAGE_PATH).apply()
            _profileImagePath.value = null
        } else {
            prefs.edit().putString(KEY_PROFILE_IMAGE_PATH, path).apply()
            _profileImagePath.value = path
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply()
        _eqEnabled.value = enabled
    }

    fun setEqPreset(
        presetId: String,
        bandLevelsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        loudnessMb: Int
    ) {
        prefs.edit()
            .putString(KEY_EQ_PRESET, presetId)
            .putString(KEY_EQ_BANDS, bandLevelsMb.joinToString(","))
            .putInt(KEY_EQ_BASS, bassBoost.coerceIn(0, 1000))
            .putInt(KEY_EQ_VIRTUALIZER, virtualizer.coerceIn(0, 1000))
            .putInt(KEY_EQ_LOUDNESS, loudnessMb.coerceIn(0, 1200))
            .apply()
        _eqPresetId.value = presetId
        _eqBandLevelsMb.value = bandLevelsMb
        _eqBassBoost.value = bassBoost.coerceIn(0, 1000)
        _eqVirtualizer.value = virtualizer.coerceIn(0, 1000)
        _eqLoudnessMb.value = loudnessMb.coerceIn(0, 1200)
    }

    fun setEqBandLevels(levelsMb: List<Int>, presetId: String = "custom") {
        prefs.edit()
            .putString(KEY_EQ_PRESET, presetId)
            .putString(KEY_EQ_BANDS, levelsMb.joinToString(","))
            .apply()
        _eqPresetId.value = presetId
        _eqBandLevelsMb.value = levelsMb
    }

    fun setEqBassBoost(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        prefs.edit().putInt(KEY_EQ_BASS, v).apply()
        _eqBassBoost.value = v
    }

    fun setEqVirtualizer(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        prefs.edit().putInt(KEY_EQ_VIRTUALIZER, v).apply()
        _eqVirtualizer.value = v
    }

    fun setEqLoudnessMb(gainMb: Int) {
        val v = gainMb.coerceIn(0, 1200)
        prefs.edit().putInt(KEY_EQ_LOUDNESS, v).apply()
        _eqLoudnessMb.value = v
    }

    fun setGlassBlurDp(blurDp: Float) {
        val v = blurDp.coerceIn(0f, 44f)
        prefs.edit().putFloat(KEY_GLASS_BLUR_DP, v).apply()
        _glassBlurDp.value = v
    }

    fun setGlassTintAlpha(alpha: Float) {
        val v = alpha.coerceIn(0.10f, 0.92f)
        prefs.edit().putFloat(KEY_GLASS_TINT_ALPHA, v).apply()
        _glassTintAlpha.value = v
    }

    fun setGlassNoiseFactor(noise: Float) {
        val v = noise.coerceIn(0f, 0.22f)
        prefs.edit().putFloat(KEY_GLASS_NOISE, v).apply()
        _glassNoiseFactor.value = v
    }

    fun setGlassRefraction(refraction: Float) {
        val v = refraction.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_GLASS_REFRACTION, v).apply()
        _glassRefraction.value = v
    }

    companion object {
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_QUALITY = "download_quality"
        private const val KEY_INCOGNITO = "incognito_mode"
        private const val KEY_CROSSFADE = "crossfade_enabled"
        private const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
        private const val KEY_BACKGROUND_PLAY = "background_play_enabled"
        private const val KEY_SPEAKER_KILL_SWITCH = "speaker_kill_switch_enabled"
        private const val KEY_PREFERRED_LANGUAGES = "preferred_languages"
        private const val KEY_PREFERRED_ARTISTS = "preferred_artists"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_PROFILE_IMAGE_PATH = "profile_image_path"
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET = "eq_preset"
        private const val KEY_EQ_BANDS = "eq_bands_mb"
        private const val KEY_EQ_BASS = "eq_bass_boost"
        private const val KEY_EQ_VIRTUALIZER = "eq_virtualizer"
        private const val KEY_EQ_LOUDNESS = "eq_loudness_mb"
        private const val KEY_GLASS_BLUR_DP = "glass_blur_dp"
        private const val KEY_GLASS_TINT_ALPHA = "glass_tint_alpha"
        private const val KEY_GLASS_NOISE = "glass_noise_factor"
        private const val KEY_GLASS_REFRACTION = "glass_refraction"
        private const val KEY_DEFAULTS_V33 = "defaults_v33_applied"
        const val DEFAULT_GLASS_BLUR_DP = 15f
        const val DEFAULT_GLASS_TINT_ALPHA = 0.60f
        const val DEFAULT_GLASS_NOISE = 0.066f // 30% on the 0..0.22 slider
        const val DEFAULT_GLASS_REFRACTION = 0.40f
        const val DEFAULT_CROSSFADE_SECONDS = 8
        private const val KEY_FIRST_INSTALL_MS = "first_install_ms"
        private const val KEY_SENTENCE_BAG = "sentence_bag"
        private const val KEY_LAST_SENTENCE_IDX = "last_sentence_idx"
        private const val KEY_RESUME_QUEUE_JSON = "resume_queue_json"
        private const val KEY_RESUME_INDEX = "resume_index"
        private const val KEY_RESUME_POS_MS = "resume_pos_ms"
        private const val KEY_RESUME_DUR_MS = "resume_dur_ms"
        private const val THREE_HOURS_MS = 3L * 60L * 60L * 1000L

        val OPENING_SENTENCES = listOf(
            "Take a deep breath.",
            "You are safe right here.",
            "Let the noise fade away.",
            "Slow down and just listen.",
            "Peace begins with a pause.",
            "Breathe in, let it go.",
            "Your quiet space awaits.",
            "Exhale the stress of today.",
            "You’ve got this, always.",
            "Keep going, you're doing great.",
            "Every beat is a fresh start",
            "Better days are on the way.",
            "You are stronger than today.",
            "Shine at your own pace.",
            "One step at a time.",
            "Believe in your own rhythm.",
            "It’s okay to just feel.",
            "Let the music hold you.",
            "You don't have to rush.",
            "Be gentle with yourself.",
            "Here for whatever you feel.",
            "You are never truly alone.",
            "Rest your mind for a bit.",
            "Press play on a new mood.",
            "Find your rhythm today.",
            "Let your soul sing along.",
            "Turn up your inner peace.",
            "Music heals what words can't.",
            "Tune out the world for now.",
            "Good vibes start right here."
        )
    }
}
