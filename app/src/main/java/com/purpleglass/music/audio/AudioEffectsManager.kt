package com.purpleglass.music.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.purpleglass.music.data.prefs.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class EqPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val normalizedBands: List<Int>, // 5 normalized millibel points [-1500..1500]
    val bassBoost: Int,
    val virtualizer: Int,
    val loudnessMb: Int
)

data class EqBandUi(
    val index: Int,
    val label: String,
    val centerHz: Int,
    val minMb: Int,
    val maxMb: Int,
    val levelMb: Int
)

/**
 * Hardware Android AudioEffect DSP engine attached directly to ExoPlayer's active AudioSessionId.
 * Drives multi-band Equalizer, BassBoost, Surround Virtualizer, and Loudness/Preamp Gain cleanly.
 */
class AudioEffectsManager(
    private val prefs: AppPreferences
) {
    val eqEnabled: StateFlow<Boolean> = prefs.eqEnabled
    val presetId: StateFlow<String> = prefs.eqPresetId
    val bandLevelsMb: StateFlow<List<Int>> = prefs.eqBandLevelsMb
    val bassBoost: StateFlow<Int> = prefs.eqBassBoost
    val virtualizer: StateFlow<Int> = prefs.eqVirtualizer
    val loudnessMb: StateFlow<Int> = prefs.eqLoudnessMb

    private val _bands = MutableStateFlow(defaultUiBands(prefs.eqBandLevelsMb.value))
    val bands: StateFlow<List<EqBandUi>> = _bands.asStateFlow()

    private val _bandRangeMb = MutableStateFlow(-1500 to 1500)
    val bandRangeMb: StateFlow<Pair<Int, Int>> = _bandRangeMb.asStateFlow()

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassFx: BassBoost? = null
    private var virtualizerFx: Virtualizer? = null
    private var loudnessFx: LoudnessEnhancer? = null

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (currentSessionId == audioSessionId && equalizer != null) {
            applyAllEffects()
            return
        }

        releaseEffectsOnly()
        currentSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            _bandRangeMb.value = minMb to maxMb

            val count = eq.numberOfBands.toInt().coerceAtLeast(5)
            val saved = prefs.eqBandLevelsMb.value
            val syncedLevels = MutableList(count) { idx ->
                val raw = saved.getOrElse(idx) {
                    val mappedIdx = ((idx.toFloat() / count.coerceAtLeast(1)) * saved.size)
                        .toInt()
                        .coerceIn(0, (saved.size - 1).coerceAtLeast(0))
                    saved.getOrElse(mappedIdx) { 0 }
                }
                raw.coerceIn(minMb, maxMb)
            }
            if (syncedLevels != saved) {
                prefs.setEqBandLevels(syncedLevels, presetId = prefs.eqPresetId.value)
            }
            refreshUiBandsFromHardware(eq, syncedLevels, minMb, maxMb)
        }

        runCatching {
            bassFx = BassBoost(0, audioSessionId)
        }
        runCatching {
            virtualizerFx = Virtualizer(0, audioSessionId)
        }
        runCatching {
            loudnessFx = LoudnessEnhancer(audioSessionId)
        }

        applyAllEffects()
    }

    private fun refreshUiBandsFromHardware(
        eq: Equalizer,
        levels: List<Int>,
        minMb: Int,
        maxMb: Int
    ) {
        val count = eq.numberOfBands.toInt().coerceAtLeast(1)
        _bands.value = List(count) { i ->
            val freqHz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20)
            EqBandUi(
                index = i,
                label = formatFreqLabel(freqHz),
                centerHz = freqHz,
                minMb = minMb,
                maxMb = maxMb,
                levelMb = levels.getOrElse(i) { 0 }.coerceIn(minMb, maxMb)
            )
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        prefs.setEqEnabled(enabled)
        applyAllEffects()
    }

    @Synchronized
    fun applyPreset(preset: EqPreset) {
        val (minMb, maxMb) = _bandRangeMb.value
        val hwCount = equalizer?.numberOfBands?.toInt() ?: _bands.value.size.coerceAtLeast(5)
        val mappedBands = List(hwCount) { idx ->
            val srcPos = if (hwCount <= 1) 0f else (idx.toFloat() / (hwCount - 1)) * (preset.normalizedBands.size - 1)
            val lo = srcPos.toInt().coerceIn(0, preset.normalizedBands.lastIndex)
            val hi = (lo + 1).coerceIn(0, preset.normalizedBands.lastIndex)
            val frac = srcPos - lo
            val interp = preset.normalizedBands[lo] + (preset.normalizedBands[hi] - preset.normalizedBands[lo]) * frac
            interp.roundToInt().coerceIn(minMb, maxMb)
        }

        prefs.setEqEnabled(true)
        prefs.setEqPreset(
            presetId = preset.id,
            bandLevelsMb = mappedBands,
            bassBoost = preset.bassBoost,
            virtualizer = preset.virtualizer,
            loudnessMb = preset.loudnessMb
        )
        _bands.value = _bands.value.mapIndexed { idx, band ->
            band.copy(levelMb = mappedBands.getOrElse(idx) { 0 })
        }
        applyAllEffects()
    }

    @Synchronized
    fun setBandLevel(index: Int, levelMb: Int) {
        val (minMb, maxMb) = _bandRangeMb.value
        val clamped = levelMb.coerceIn(minMb, maxMb)
        val count = _bands.value.size.coerceAtLeast(5)
        val current = _bands.value.map { it.levelMb }.toMutableList()
        while (current.size < count) current.add(0)
        if (index !in current.indices) return
        current[index] = clamped

        prefs.setEqEnabled(true)
        prefs.setEqBandLevels(current, presetId = "custom")
        _bands.value = _bands.value.mapIndexed { i, b ->
            if (i == index) b.copy(levelMb = clamped) else b
        }
        applyAllEffects()
    }

    /**
     * Adjusts Lows (sub-bass/bass), Mids (vocals/instruments), or Highs/Treble macro sliders cleanly.
     */
    @Synchronized
    fun applyMacroTone(lowsMb: Int? = null, midsMb: Int? = null, highsMb: Int? = null) {
        val (minMb, maxMb) = _bandRangeMb.value
        val current = _bands.value.map { it.levelMb }.toMutableList()
        if (current.isEmpty()) return
        val last = current.lastIndex
        val midIdx = last / 2

        lowsMb?.let { target ->
            val v = target.coerceIn(minMb, maxMb)
            for (i in 0 until midIdx.coerceAtLeast(1)) {
                current[i] = if (i == 0) v else ((v * 0.72f).roundToInt()).coerceIn(minMb, maxMb)
            }
        }
        midsMb?.let { target ->
            current[midIdx] = target.coerceIn(minMb, maxMb)
        }
        highsMb?.let { target ->
            val v = target.coerceIn(minMb, maxMb)
            for (i in (midIdx + 1)..last) {
                current[i] = if (i == last) v else ((v * 0.78f).roundToInt()).coerceIn(minMb, maxMb)
            }
        }

        prefs.setEqEnabled(true)
        prefs.setEqBandLevels(current, presetId = "custom")
        _bands.value = _bands.value.mapIndexed { idx, band ->
            band.copy(levelMb = current.getOrElse(idx) { band.levelMb })
        }
        applyAllEffects()
    }

    @Synchronized
    fun setBassBoost(strength: Int) {
        prefs.setEqEnabled(true)
        prefs.setEqBassBoost(strength)
        applyAllEffects()
    }

    @Synchronized
    fun setVirtualizer(strength: Int) {
        prefs.setEqEnabled(true)
        prefs.setEqVirtualizer(strength)
        applyAllEffects()
    }

    @Synchronized
    fun setLoudnessGain(gainMb: Int) {
        prefs.setEqEnabled(true)
        prefs.setEqLoudnessMb(gainMb)
        applyAllEffects()
    }

    @Synchronized
    fun resetFlat() {
        applyPreset(PRESETS.first())
    }

    @Synchronized
    private fun applyAllEffects() {
        val enabled = prefs.eqEnabled.value
        val levels = prefs.eqBandLevelsMb.value
        val bassVal = prefs.eqBassBoost.value.coerceIn(0, 1000)
        val virtVal = prefs.eqVirtualizer.value.coerceIn(0, 1000)
        val loudVal = prefs.eqLoudnessMb.value.coerceIn(0, 1200)

        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                val count = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until count) {
                    val lvl = levels.getOrElse(i) { 0 }.coerceIn(minMb, maxMb)
                    eq.setBandLevel(i.toShort(), lvl.toShort())
                }
            }
        }

        bassFx?.let { bass ->
            runCatching {
                bass.enabled = enabled && bassVal > 0
                if (bass.strengthSupported) {
                    bass.setStrength(if (enabled) bassVal.toShort() else 0)
                }
            }
        }

        virtualizerFx?.let { virt ->
            runCatching {
                virt.enabled = enabled && virtVal > 0
                if (virt.strengthSupported) {
                    virt.setStrength(if (enabled) virtVal.toShort() else 0)
                }
            }
        }

        loudnessFx?.let { loud ->
            runCatching {
                loud.enabled = enabled && loudVal > 0
                loud.setTargetGain(if (enabled) loudVal else 0)
            }
        }
    }

    @Synchronized
    fun release() {
        releaseEffectsOnly()
        currentSessionId = 0
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassFx?.release() }
        runCatching { virtualizerFx?.release() }
        runCatching { loudnessFx?.release() }
        equalizer = null
        bassFx = null
        virtualizerFx = null
        loudnessFx = null
    }

    companion object {
        val PRESETS = listOf(
            EqPreset("flat", "Flat", "Reference studio curve", listOf(0, 0, 0, 0, 0), 0, 0, 0),
            EqPreset("bass_boost", "Bass Boost", "Deep punchy sub-bass", listOf(780, 440, -40, 140, 260), 650, 180, 240),
            EqPreset("jazz", "Jazz", "Warm brass & crisp highs", listOf(450, 210, -160, 340, 520), 220, 340, 120),
            EqPreset("rock", "Rock", "Driving drums & guitars", listOf(580, 260, -120, 440, 640), 420, 220, 200),
            EqPreset("classical", "Classical", "Open hall clarity", listOf(400, 160, 80, 340, 580), 140, 420, 100),
            EqPreset("party", "Party", "High energy club curve", listOf(660, 280, -40, 380, 640), 560, 360, 320),
            EqPreset("pop", "Pop", "Balanced chart polish", listOf(-120, 320, 480, 320, -100), 260, 220, 180),
            EqPreset("vocal", "Vocal", "Crystal clear voice", listOf(-260, 120, 580, 500, 180), 80, 140, 240),
            EqPreset("treble_boost", "Treble", "Sparkling air & detail", listOf(-100, 0, 200, 560, 840), 120, 220, 140)
        )

        private fun defaultUiBands(levels: List<Int>): List<EqBandUi> {
            val freqs = listOf(60, 230, 910, 3600, 14000)
            return freqs.mapIndexed { i, hz ->
                EqBandUi(
                    index = i,
                    label = formatFreqLabel(hz),
                    centerHz = hz,
                    minMb = -1500,
                    maxMb = 1500,
                    levelMb = levels.getOrElse(i) { 0 }.coerceIn(-1500, 1500)
                )
            }
        }

        private fun formatFreqLabel(hz: Int): String {
            return if (hz >= 1000) {
                val khz = hz / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
            } else {
                "${hz}Hz"
            }
        }
    }
}
