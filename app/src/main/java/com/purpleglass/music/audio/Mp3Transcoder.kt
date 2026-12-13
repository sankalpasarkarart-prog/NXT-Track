package com.purpleglass.music.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder

/**
 * Decodes any Android-supported audio stream/file (M4A/AAC, WebM/Opus, MP3, OGG)
 * using MediaExtractor + MediaCodec PCM output and encodes it to a genuine MP3 file
 * with ID3v2 tags via pure-Java LAME (jump3r).
 */
object Mp3Transcoder {

    fun transcodeToMp3(
        sourceFile: File,
        destinationMp3: File,
        title: String,
        artist: String,
        startMs: Long = 0L,
        endMs: Long = Long.MAX_VALUE,
        bitrateKbps: Int = 192,
        onProgress: (Float) -> Unit = {}
    ) {
        val extractor = MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)

        var trackIndex = -1
        var inputFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                trackIndex = i
                inputFormat = fmt
                break
            }
        }
        if (trackIndex < 0 || inputFormat == null) {
            extractor.release()
            error("No audio track found in source")
        }

        val mime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        val formatDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
            inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
        } else 0L

        extractor.selectTrack(trackIndex)
        val startUs = (startMs.coerceAtLeast(0L)) * 1000L
        val endUs = if (endMs == Long.MAX_VALUE || endMs <= 0L) {
            Long.MAX_VALUE
        } else {
            (endMs.coerceAtLeast(startMs + 1000L)) * 1000L
        }
        if (startUs > 0L) {
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        }

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(inputFormat, null, null, 0)
        codec.start()

        var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else 44100
        var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else 2
        var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

        var encoderSession: LameSession? = null
        val outStream = BufferedOutputStream(FileOutputStream(destinationMp3), 64 * 1024)

        val effectiveSpanUs = if (endUs < Long.MAX_VALUE) {
            (endUs - startUs).coerceAtLeast(1L)
        } else if (formatDurationUs > startUs) {
            (formatDurationUs - startUs).coerceAtLeast(1L)
        } else 0L

        val encoderBatchCap = 16384
        var leftBuf = IntArray(encoderBatchCap + 8192)
        var rightBuf = IntArray(encoderBatchCap + 8192)
        var bufferedFrames = 0
        var shortTmp = ShortArray(16384)
        var floatTmp = FloatArray(16384)
        var mp3OutBuf = ByteArray(49152)
        var lastReportedPct = -1

        fun flushEncodedBatch(session: LameSession, count: Int) {
            if (count <= 0) return
            val needed = (count * 1.25 + 8192).toInt()
            if (mp3OutBuf.size < needed) mp3OutBuf = ByteArray(needed)
            val encoded = session.lame.lame_encode_buffer_int(
                session.gfp,
                leftBuf,
                rightBuf,
                count,
                mp3OutBuf,
                0,
                mp3OutBuf.size
            )
            if (encoded > 0) {
                outStream.write(mp3OutBuf, 0, encoded)
            }
        }

        try {
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var stopFeedingByEndUs = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(0L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (stopFeedingByEndUs || inBuf == null) {
                            codec.queueInputBuffer(
                                inIdx, 0, 0, 0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            inBuf.clear()
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else if (sampleTimeUs > endUs) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, sampleTimeUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                                stopFeedingByEndUs = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 500L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                            newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        val ptsUs = bufferInfo.presentationTimeUs
                        if (outBuf != null && bufferInfo.size > 0 && ptsUs <= endUs) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)

                            // Trim leading frames before startUs accurately when seeking landed slightly early
                            val session = encoderSession ?: LameSession.create(
                                sampleRate = sampleRate,
                                channels = channels.coerceIn(1, 2),
                                bitrateKbps = bitrateKbps,
                                title = title,
                                artist = artist
                            ).also { created ->
                                encoderSession = created
                                val id3Bytes = ByteArray(8192)
                                val id3Len = created.id3.lame_get_id3v2_tag(created.gfp, id3Bytes, id3Bytes.size)
                                if (id3Len > 0) {
                                    outStream.write(id3Bytes, 0, id3Len)
                                }
                            }

                            val ch = channels.coerceAtLeast(1)
                            val isFloatPcm = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                            val bytesPerSample = if (isFloatPcm) 4 else 2
                            val bytesPerFrame = bytesPerSample * ch
                            val totalFrames = bufferInfo.size / bytesPerFrame

                            if (totalFrames > 0) {
                                val bufferDurationUs = (totalFrames * 1_000_000L) / sampleRate.coerceAtLeast(1)
                                val bufferEndUs = ptsUs + bufferDurationUs
                                if (bufferEndUs > startUs) {
                                    val skipFrames = if (ptsUs < startUs) {
                                        (((startUs - ptsUs) * sampleRate) / 1_000_000L).toInt()
                                            .coerceIn(0, totalFrames)
                                    } else 0
                                    val keepFrames = totalFrames - skipFrames
                                    if (keepFrames > 0) {
                                        if (bufferedFrames + keepFrames > leftBuf.size) {
                                            leftBuf = leftBuf.copyOf(bufferedFrames + keepFrames + 4096)
                                            rightBuf = rightBuf.copyOf(bufferedFrames + keepFrames + 4096)
                                        }

                                        val pcmSlice = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
                                        val totalSampleCount = keepFrames * ch
                                        if (isFloatPcm) {
                                            val fBuf = pcmSlice.asFloatBuffer()
                                            fBuf.position(skipFrames * ch)
                                            if (floatTmp.size < totalSampleCount) floatTmp = FloatArray(totalSampleCount)
                                            fBuf.get(floatTmp, 0, totalSampleCount)
                                            if (ch == 1) {
                                                for (f in 0 until keepFrames) {
                                                    val v = (floatTmp[f].coerceIn(-1f, 1f) * 32767f).toInt() shl 16
                                                    leftBuf[bufferedFrames + f] = v
                                                    rightBuf[bufferedFrames + f] = v
                                                }
                                            } else {
                                                var idx = 0
                                                for (f in 0 until keepFrames) {
                                                    leftBuf[bufferedFrames + f] = (floatTmp[idx].coerceIn(-1f, 1f) * 32767f).toInt() shl 16
                                                    rightBuf[bufferedFrames + f] = (floatTmp[idx + 1].coerceIn(-1f, 1f) * 32767f).toInt() shl 16
                                                    idx += ch
                                                }
                                            }
                                        } else {
                                            val sBuf = pcmSlice.asShortBuffer()
                                            sBuf.position(skipFrames * ch)
                                            if (shortTmp.size < totalSampleCount) shortTmp = ShortArray(totalSampleCount)
                                            sBuf.get(shortTmp, 0, totalSampleCount)
                                            if (ch == 1) {
                                                for (f in 0 until keepFrames) {
                                                    val v = shortTmp[f].toInt() shl 16
                                                    leftBuf[bufferedFrames + f] = v
                                                    rightBuf[bufferedFrames + f] = v
                                                }
                                            } else {
                                                var idx = 0
                                                for (f in 0 until keepFrames) {
                                                    leftBuf[bufferedFrames + f] = shortTmp[idx].toInt() shl 16
                                                    rightBuf[bufferedFrames + f] = shortTmp[idx + 1].toInt() shl 16
                                                    idx += ch
                                                }
                                            }
                                        }

                                        bufferedFrames += keepFrames
                                        if (bufferedFrames >= encoderBatchCap) {
                                            flushEncodedBatch(session, bufferedFrames)
                                            bufferedFrames = 0
                                        }
                                    }
                                }
                            }

                            if (effectiveSpanUs > 0L) {
                                val pct = ((ptsUs - startUs).coerceAtLeast(0L).toFloat() / effectiveSpanUs.toFloat())
                                    .coerceIn(0f, 0.98f)
                                val rounded = (pct * 100f).toInt()
                                if (rounded != lastReportedPct) {
                                    lastReportedPct = rounded
                                    onProgress(pct)
                                }
                            }
                        }

                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || ptsUs >= endUs) {
                            outputDone = true
                        }
                    }
                }
            }

            encoderSession?.let { session ->
                if (bufferedFrames > 0) {
                    flushEncodedBatch(session, bufferedFrames)
                    bufferedFrames = 0
                }
                val flushBuf = ByteArray(16384)
                val flushed = session.lame.lame_encode_flush(session.gfp, flushBuf, 0, flushBuf.size)
                if (flushed > 0) {
                    outStream.write(flushBuf, 0, flushed)
                }
                session.lame.lame_close(session.gfp)
            }
            outStream.flush()
            onProgress(1f)
        } finally {
            runCatching { outStream.close() }
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }
    }

    private class LameSession(
        val lame: Lame,
        val id3: ID3Tag,
        val gfp: LameGlobalFlags
    ) {
        companion object {
            fun create(
                sampleRate: Int,
                channels: Int,
                bitrateKbps: Int,
                title: String,
                artist: String
            ): LameSession {
                val lame = Lame()
                val ga = GainAnalysis()
                val bs = BitStream()
                val presets = Presets()
                val qupvt = QuantizePVT()
                val qu = Quantize()
                val vbr = VBRTag()
                val ver = Version()
                val id3 = ID3Tag()
                val rv = Reservoir()
                val tak = Takehiro()
                val mpg = MPGLib()
                val intf = Interface()
                val common = Common()

                lame.setModules(ga, bs, presets, qupvt, qu, vbr, ver, id3, mpg)
                bs.setModules(ga, mpg, ver, vbr)
                id3.setModules(bs, ver)
                presets.setModules(lame)
                qu.setModules(bs, rv, qupvt, tak)
                qupvt.setModules(tak, rv, lame.enc.psy)
                rv.setModules(bs)
                tak.setModules(qupvt)
                vbr.setModules(lame, bs, ver)
                mpg.setModules(intf, common)
                intf.setModules(vbr, common)

                val gfp = lame.lame_init()
                gfp.num_channels = channels.coerceIn(1, 2)
                gfp.in_samplerate = sampleRate
                gfp.out_samplerate = sampleRate
                gfp.mode = if (gfp.num_channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
                gfp.VBR = VbrMode.vbr_off
                gfp.brate = bitrateKbps
                // Quality 8 with reservoir disabled achieves fast mobile JVM encoding while keeping clean CBR audio
                gfp.quality = 8
                gfp.disable_reservoir = true
                gfp.write_id3tag_automatic = false
                gfp.findReplayGain = false

                id3.id3tag_init(gfp)
                id3.id3tag_v2_only(gfp)
                if (title.isNotBlank()) id3.id3tag_set_title(gfp, title)
                if (artist.isNotBlank()) id3.id3tag_set_artist(gfp, artist)
                id3.id3tag_set_album(gfp, "NXT Track")

                val rc = lame.lame_init_params(gfp)
                require(rc >= 0) { "LAME initialization failed (code $rc)" }
                return LameSession(lame = lame, id3 = id3, gfp = gfp)
            }
        }
    }
}
