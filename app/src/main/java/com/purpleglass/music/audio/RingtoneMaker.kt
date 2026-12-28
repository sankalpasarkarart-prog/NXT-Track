package com.purpleglass.music.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.purpleglass.music.data.MusicRepository
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class RingtoneResult(
    val displayName: String,
    val savedLocation: String,
    val uri: Uri?,
    val isRingtone: Boolean = true
)

class RingtoneMaker(
    private val context: Context,
    private val repository: MusicRepository
) {
    suspend fun createAndSaveRingtone(
        song: Song,
        startMs: Long,
        endMs: Long,
        onStatus: (String) -> Unit = {}
    ): Result<RingtoneResult> = exportMp3ToStorage(
        song = song,
        startMs = startMs,
        endMs = endMs,
        saveAsRingtone = true,
        onStatus = onStatus
    )

    suspend fun saveClipOrFullLocallyAsMp3(
        song: Song,
        startMs: Long,
        endMs: Long,
        onStatus: (String) -> Unit = {}
    ): Result<RingtoneResult> = exportMp3ToStorage(
        song = song,
        startMs = startMs,
        endMs = endMs,
        saveAsRingtone = false,
        onStatus = onStatus
    )

    private suspend fun exportMp3ToStorage(
        song: Song,
        startMs: Long,
        endMs: Long,
        saveAsRingtone: Boolean,
        onStatus: (String) -> Unit
    ): Result<RingtoneResult> = withContext(Dispatchers.IO) {
        runCatching {
            val totalMs = song.durationMs.coerceAtLeast(0L)
            val safeStart = startMs.coerceAtLeast(0L)
            val isFullTrack = (totalMs > 0L && safeStart <= 500L && endMs >= totalMs - 500L) || endMs <= 0L
            val effectiveStart = if (isFullTrack) 0L else safeStart
            val effectiveEnd = if (isFullTrack) Long.MAX_VALUE else endMs.coerceAtLeast(effectiveStart + 1_000L)

            onStatus("Fetching track audio...")
            val tempDir = File(context.cacheDir, "mp3_export_tmp").apply { mkdirs() }
            val sourceFile = resolveAudioSource(song, tempDir)
            val outMp3 = File(tempDir, "export_${System.currentTimeMillis()}.mp3")

            try {
                onStatus(if (isFullTrack) "Encoding MP3..." else "Trimming & encoding MP3...")
                val bitrate = when (repository.prefs.downloadQuality.value) {
                    DownloadQuality.LOW -> 128
                    DownloadQuality.MEDIUM -> 160
                    DownloadQuality.HIGH -> 192
                }
                Mp3Transcoder.transcodeToMp3(
                    sourceFile = sourceFile,
                    destinationMp3 = outMp3,
                    title = song.title,
                    artist = song.artist,
                    startMs = effectiveStart,
                    endMs = effectiveEnd,
                    bitrateKbps = bitrate,
                    onProgress = { pct ->
                        val p = (pct * 100f).toInt().coerceIn(0, 100)
                        onStatus(if (isFullTrack) "Encoding MP3 ($p%)..." else "Trimming MP3 ($p%)...")
                    }
                )

                val cleanTitle = song.title.replace(Regex("[^a-zA-Z0-9 _-]"), "").trim()
                    .ifBlank { "NXTTrack_Audio" }
                    .take(48)

                if (saveAsRingtone) {
                    onStatus("Saving MP3 to Ringtones...")
                    val fileName = "${cleanTitle}_Ringtone_${System.currentTimeMillis() % 10000}.mp3"
                    saveMp3ToMediaStore(
                        mp3File = outMp3,
                        fileName = fileName,
                        song = song,
                        asRingtone = true
                    )
                } else {
                    onStatus("Saving MP3 to Music/NXT Track...")
                    val suffix = if (isFullTrack) "" else "_Clip_${System.currentTimeMillis() % 10000}"
                    val fileName = "${cleanTitle}${suffix}.mp3"
                    saveMp3ToMediaStore(
                        mp3File = outMp3,
                        fileName = fileName,
                        song = song,
                        asRingtone = false
                    )
                }
            } finally {
                if (sourceFile.parentFile == tempDir) sourceFile.delete()
                outMp3.delete()
            }
        }
    }

    private suspend fun resolveAudioSource(song: Song, tempDir: File): File {
        val local = song.localPath?.let(::File)
        if (local != null && local.exists() && local.length() > 0L) {
            return local
        }

        val safeId = song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val cachedCopy = File(tempDir, "cached_${safeId}.bin")
        if (repository.copyCachedTrackIfComplete(song.id, cachedCopy)) {
            return cachedCopy
        }

        val videoId = repository.ytMusic.resolvePlayableVideoId(song)
            ?: error("Could not resolve song on YouTube Music")
        val stream = repository.ytMusic.resolveStreamUrl(
            videoId = videoId,
            quality = DownloadQuality.MEDIUM,
            preferM4a = true
        ) ?: repository.ytMusic.resolveStreamUrl(
            videoId = videoId,
            quality = repository.prefs.downloadQuality.value,
            preferM4a = true
        ) ?: error("No audio stream available")

        val tmpSource = File(tempDir, "src_${videoId}.${stream.extension}")
        repository.fastDownloadStreamToFile(stream.url, stream.headers, tmpSource) { _ -> }
        return tmpSource
    }

    private fun saveMp3ToMediaStore(
        mp3File: File,
        fileName: String,
        song: Song,
        asRingtone: Boolean
    ): RingtoneResult {
        val subFolder = if (asRingtone) "${Environment.DIRECTORY_RINGTONES}/NXTTrack" else "${Environment.DIRECTORY_MUSIC}/NXT Track"
        val label = if (asRingtone) "${song.title} (Ringtone)" else song.title

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.TITLE, label)
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                put(MediaStore.Audio.Media.RELATIVE_PATH, subFolder)
                put(MediaStore.Audio.Media.IS_RINGTONE, if (asRingtone) 1 else 0)
                put(MediaStore.Audio.Media.IS_MUSIC, if (asRingtone) 0 else 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create audio entry in MediaStore")

            resolver.openOutputStream(uri)?.use { out ->
                mp3File.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: error("Failed writing MP3 stream")

            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            return RingtoneResult(
                displayName = fileName,
                savedLocation = "Internal Storage/$subFolder/$fileName",
                uri = uri,
                isRingtone = asRingtone
            )
        } else {
            val baseType = if (asRingtone) Environment.DIRECTORY_RINGTONES else Environment.DIRECTORY_MUSIC
            val leaf = if (asRingtone) "NXTTrack" else "NXT Track"
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(baseType),
                leaf
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            mp3File.copyTo(outFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("audio/mpeg"), null)
            return RingtoneResult(
                displayName = fileName,
                savedLocation = outFile.absolutePath,
                uri = Uri.fromFile(outFile),
                isRingtone = asRingtone
            )
        }
    }
}
