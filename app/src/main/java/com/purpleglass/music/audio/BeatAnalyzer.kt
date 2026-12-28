package com.purpleglass.music.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight real-time PCM audio energy & kick-beat detector plugged into ExoPlayer's TeeAudioProcessor.
 * Zero permissions required; computes sub-bass pulse and loudness envelope straight from decoded PCM.
 */
@OptIn(UnstableApi::class)
class BeatAnalyzer : TeeAudioProcessor.AudioBufferSink {

    @Volatile
    var liveBeatEnergy: Float = 0f
        private set

    @Volatile
    var liveBassPulse: Float = 0f
        private set

    @Volatile
    private var sampleRateHz = 44100
    @Volatile
    private var channelCount = 2
    @Volatile
    private var encoding = C.ENCODING_PCM_16BIT

    private var lowPassSample = 0f
    private var avgBassEnergy = 0.02f
    private var avgTotalEnergy = 0.02f

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRateHz = sampleRateHz.coerceAtLeast(8000)
        this.channelCount = channelCount.coerceAtLeast(1)
        this.encoding = encoding
        lowPassSample = 0f
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val dup = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        val remaining = dup.remaining()
        if (remaining <= 0) return

        val ch = channelCount.coerceAtLeast(1)
        val enc = encoding
        var bassSqSum = 0.0
        var totalSqSum = 0.0
        var count = 0

        if (enc == C.ENCODING_PCM_FLOAT) {
            val fBuf = dup.asFloatBuffer()
            val fRem = fBuf.remaining()
            val totalFrames = fRem / ch
            if (totalFrames <= 0) return
            val stride = (totalFrames / 48).coerceAtLeast(1)
            var frame = 0
            while (frame < totalFrames) {
                val idx = frame * ch
                if (idx >= fRem) break
                val s = fBuf.get(idx).coerceIn(-1f, 1f)
                lowPassSample = lowPassSample * 0.86f + s * 0.14f
                bassSqSum += (lowPassSample * lowPassSample).toDouble()
                totalSqSum += (s * s).toDouble()
                count++
                frame += stride
            }
        } else {
            val sBuf = dup.asShortBuffer()
            val sRem = sBuf.remaining()
            val totalFrames = sRem / ch
            if (totalFrames <= 0) return
            val stride = (totalFrames / 48).coerceAtLeast(1)
            var frame = 0
            while (frame < totalFrames) {
                val idx = frame * ch
                if (idx >= sRem) break
                val s = sBuf.get(idx).toFloat() / 32768f
                lowPassSample = lowPassSample * 0.86f + s * 0.14f
                bassSqSum += (lowPassSample * lowPassSample).toDouble()
                totalSqSum += (s * s).toDouble()
                count++
                frame += stride
            }
        }

        if (count == 0) return

        val bassRms = sqrt(bassSqSum / count).toFloat()
        val totalRms = sqrt(totalSqSum / count).toFloat()

        avgBassEnergy = avgBassEnergy * 0.96f + bassRms * 0.04f
        avgTotalEnergy = avgTotalEnergy * 0.96f + totalRms * 0.04f

        val bassRatio = ((bassRms - avgBassEnergy * 0.92f) / (avgBassEnergy + 0.015f)).coerceIn(0f, 1.4f)
        val loudnessNorm = (totalRms / 0.28f).coerceIn(0f, 1f)
        val combined = (bassRatio * 0.65f + loudnessNorm * 0.45f).coerceIn(0f, 1f)

        // Snappy attack on drum hits, smooth velvet release
        val prev = liveBeatEnergy
        liveBeatEnergy = if (combined > prev) {
            prev * 0.45f + combined * 0.55f
        } else {
            prev * 0.91f + combined * 0.09f
        }

        val pulseTarget = (bassRatio * 0.85f).coerceIn(0f, 1f)
        val prevPulse = liveBassPulse
        liveBassPulse = if (pulseTarget > prevPulse) {
            prevPulse * 0.35f + pulseTarget * 0.65f
        } else {
            prevPulse * 0.88f + pulseTarget * 0.12f
        }
    }

    fun resetWhenPaused() {
        liveBeatEnergy *= 0.85f
        liveBassPulse *= 0.85f
        if (abs(liveBeatEnergy) < 0.01f) liveBeatEnergy = 0f
        if (abs(liveBassPulse) < 0.01f) liveBassPulse = 0f
    }
}
