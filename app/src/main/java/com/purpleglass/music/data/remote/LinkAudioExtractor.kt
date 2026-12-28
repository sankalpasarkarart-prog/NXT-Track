package com.purpleglass.music.data.remote

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.purpleglass.music.audio.Mp3Transcoder
import com.purpleglass.music.model.DownloadQuality
import com.purpleglass.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat as NpMediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

data class ExtractedLinkAudio(
    val song: Song,
    val outputFile: File,
    val sourcePlatform: String
)

/**
 * Extracts audio from pasted video/audio URLs (YouTube, YouTube Shorts, YouTube Music,
 * Instagram Reels/Posts, direct .mp4/.m4a/.mp3 URLs, and public og:video pages).
 * Uses lossless MediaExtractor + MediaMuxer for video-to-M4A extraction with MP3 fallback.
 */
class LinkAudioExtractor(
    private val context: Context,
    private val client: OkHttpClient,
    private val ytMusic: YouTubeMusicEngine
) {
    private val linkVaultDir: File by lazy {
        File(context.filesDir, "link_downloads").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) nomedia.createNewFile()
        }
    }

    suspend fun extractAndSave(
        rawUrl: String,
        quality: DownloadQuality = DownloadQuality.HIGH,
        onStatus: (String) -> Unit = {}
    ): Result<ExtractedLinkAudio> = withContext(Dispatchers.IO) {
        runCatching {
            val url = normalizeUrl(rawUrl)
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                error("Please paste a valid http/https video link")
            }

            val idHash = shortSha256(url)
            val tempDir = File(context.cacheDir, "link_extract_tmp").apply { mkdirs() }
            val songId = "link:$idHash"

            try {
                // 1. YouTube / YouTube Shorts / YouTube Music video links (single metadata+stream resolution!)
                val ytId = extractYouTubeVideoId(url)
                if (ytId != null) {
                    onStatus("Resolving YouTube audio…")
                    val (title, artist, thumb, durMs, resolvedStream) = resolveYouTubeOnce(ytId, quality)
                        ?: error("Could not extract audio stream from this YouTube video")

                    val ext = resolvedStream.extension.ifBlank { if (resolvedStream.isM4a) "m4a" else "webm" }
                    val outFile = File(linkVaultDir, "link_${idHash}.$ext")
                    val partFile = File(tempDir, "yt_${idHash}.part")
                    onStatus("Downloading audio…")
                    var ok = runCatching {
                        fastParallelDownload(resolvedStream.url, resolvedStream.headers, partFile) { pct ->
                            onStatus("Downloading audio… $pct%")
                        }
                    }.isSuccess

                    if (!ok || !partFile.exists() || partFile.length() < 16_384L) {
                        // Retry once with alternate format/stream via NewPipe if first attempt failed or returned 403
                        onStatus("Retrying audio download…")
                        if (partFile.exists()) partFile.delete()
                        val alt = ytMusic.resolveStreamUrl(
                            videoId = ytId,
                            quality = DownloadQuality.MEDIUM,
                            preferM4a = !resolvedStream.isM4a,
                            forceRefresh = true,
                            preferNewPipeFallback = true
                        ) ?: error("Audio stream was blocked or unavailable")
                        fastParallelDownload(alt.url, alt.headers, partFile) { pct ->
                            onStatus("Downloading audio… $pct%")
                        }
                    }

                    if (!partFile.exists() || partFile.length() < 16_384L) {
                        error("Downloaded audio file was empty")
                    }
                    if (outFile.exists()) outFile.delete()
                    partFile.copyTo(outFile, overwrite = true)
                    partFile.delete()

                    val finalDur = if (durMs > 0L) durMs else probeAudioDurationMs(outFile)
                    val song = Song(
                        id = songId,
                        title = title,
                        artist = artist,
                        durationMs = finalDur,
                        thumbnailUrl = thumb,
                        localPath = outFile.absolutePath,
                        downloadQuality = "Link Audio",
                        youtubeVideoId = ytId
                    )
                    return@runCatching ExtractedLinkAudio(song, outFile, "YouTube")
                }

                // 2. Instagram Reels / Posts / TV
                if (url.contains("instagram.com", ignoreCase = true)) {
                    onStatus("Reading Instagram video…")
                    val (title, thumb, videoUrl) = resolveInstagramVideo(url)
                        ?: error("Could not access Instagram video (make sure the Reel/Post is public)")
                    return@runCatching downloadAndExtractVideoAudio(
                        songId = songId,
                        idHash = idHash,
                        title = title,
                        artist = "Instagram",
                        thumb = thumb,
                        mediaUrl = videoUrl,
                        headers = mapOf("User-Agent" to MOBILE_UA),
                        platform = "Instagram",
                        tempDir = tempDir,
                        onStatus = onStatus
                    )
                }

                // 3. Direct audio/video file URL or public og:video page
                val lowerUrl = url.substringBefore('?').lowercase()
                if (lowerUrl.endsWith(".mp3") || lowerUrl.endsWith(".m4a") || lowerUrl.endsWith(".wav") || lowerUrl.endsWith(".ogg")) {
                    val ext = lowerUrl.substringAfterLast('.')
                    val outFile = File(linkVaultDir, "link_${idHash}.$ext")
                    onStatus("Downloading audio…")
                    fastParallelDownload(url, mapOf("User-Agent" to DESKTOP_UA), outFile) { pct ->
                        onStatus("Downloading audio… $pct%")
                    }
                    if (!outFile.exists() || outFile.length() < 8_192L) error("Downloaded audio was empty")
                    val rawName = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
                        .replace(Regex("[_-]+"), " ").trim().ifBlank { "Saved Audio" }
                    val song = Song(
                        id = songId,
                        title = rawName,
                        artist = "Downloaded by Link",
                        localPath = outFile.absolutePath,
                        downloadQuality = "Direct Audio"
                    )
                    return@runCatching ExtractedLinkAudio(song, outFile, "Direct Link")
                }

                if (lowerUrl.endsWith(".mp4") || lowerUrl.endsWith(".webm") || lowerUrl.endsWith(".mov")) {
                    val rawName = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
                        .replace(Regex("[_-]+"), " ").trim().ifBlank { "Extracted Audio" }
                    return@runCatching downloadAndExtractVideoAudio(
                        songId = songId,
                        idHash = idHash,
                        title = rawName,
                        artist = "Downloaded by Link",
                        thumb = "",
                        mediaUrl = url,
                        headers = mapOf("User-Agent" to DESKTOP_UA),
                        platform = "Video Link",
                        tempDir = tempDir,
                        onStatus = onStatus
                    )
                }

                // 4. Generic webpage: try og:video / JSON video_url meta
                onStatus("Scanning video link…")
                val html = fetchHtml(url, DESKTOP_UA)
                    ?: error("Could not load that link. Check your connection or verify it is public.")
                val ogVideo = extractMeta(html, "og:video:secure_url")
                    ?: extractMeta(html, "og:video:url")
                    ?: extractMeta(html, "og:video")
                    ?: Regex("""<video[^>]*src="(https?://[^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                    ?: Regex(""""video_url"\s*:\s*"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                        ?.replace("\\/", "/")?.replace("\\u0026", "&")
                    ?: error("No public video/audio stream found on that link")

                val ogTitle = extractMeta(html, "og:title")?.trim()?.take(80)?.ifBlank { null } ?: "Extracted Audio"
                val ogImage = extractMeta(html, "og:image").orEmpty()
                downloadAndExtractVideoAudio(
                    songId = songId,
                    idHash = idHash,
                    title = ogTitle,
                    artist = hostLabel(url),
                    thumb = ogImage,
                    mediaUrl = ogVideo,
                    headers = mapOf("User-Agent" to DESKTOP_UA, "Referer" to url),
                    platform = hostLabel(url),
                    tempDir = tempDir,
                    onStatus = onStatus
                )
            } finally {
                tempDir.listFiles()?.forEach { f ->
                    if (f.name.contains(idHash)) runCatching { f.delete() }
                }
            }
        }
    }

    private suspend fun downloadAndExtractVideoAudio(
        songId: String,
        idHash: String,
        title: String,
        artist: String,
        thumb: String,
        mediaUrl: String,
        headers: Map<String, String>,
        platform: String,
        tempDir: File,
        onStatus: (String) -> Unit
    ): ExtractedLinkAudio {
        val tmpVideo = File(tempDir, "vid_${idHash}.mp4")
        onStatus("Downloading video from $platform…")
        fastParallelDownload(mediaUrl, headers, tmpVideo) { pct ->
            onStatus("Downloading video… $pct%")
        }
        if (!tmpVideo.exists() || tmpVideo.length() < 16_384L) {
            error("Video stream was empty or blocked")
        }

        onStatus("Extracting audio track…")
        val m4aOut = File(linkVaultDir, "link_${idHash}.m4a")
        if (m4aOut.exists()) m4aOut.delete()
        val remuxed = remuxAudioTrackToM4a(tmpVideo, m4aOut)
        val finalFile = if (remuxed && m4aOut.exists() && m4aOut.length() > 4_096L) {
            m4aOut
        } else {
            runCatching { m4aOut.delete() }
            val mp3Out = File(linkVaultDir, "link_${idHash}.mp3")
            if (mp3Out.exists()) mp3Out.delete()
            Mp3Transcoder.transcodeToMp3(
                sourceFile = tmpVideo,
                destinationMp3 = mp3Out,
                title = title,
                artist = artist,
                startMs = 0L,
                endMs = Long.MAX_VALUE,
                bitrateKbps = 192
            )
            mp3Out
        }
        tmpVideo.delete()

        val durMs = probeAudioDurationMs(finalFile)
        val song = Song(
            id = songId,
            title = title,
            artist = artist,
            durationMs = durMs,
            thumbnailUrl = thumb,
            localPath = finalFile.absolutePath,
            downloadQuality = "Link Audio"
        )
        return ExtractedLinkAudio(song, finalFile, platform)
    }

    private fun resolveInstagramVideo(url: String): Triple<String, String, String>? {
        val shortcode = Regex("""/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""").find(url)?.groupValues?.getOrNull(1)
        val targets = buildList {
            if (shortcode != null) add("https://www.instagram.com/reel/$shortcode/embed/captioned/")
            if (shortcode != null) add("https://www.instagram.com/p/$shortcode/embed/captioned/")
            add(url)
        }
        for (target in targets) {
            val html = fetchHtml(target, MOBILE_UA) ?: fetchHtml(target, DESKTOP_UA) ?: continue
            val rawVideo = Regex(""""video_url"\s*:\s*"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                ?.replace("\\/", "/")?.replace("\\u0026", "&")
                ?: extractMeta(html, "og:video:secure_url")
                ?: extractMeta(html, "og:video")
                ?: Regex("""<video[^>]*src="(https?://[^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                    ?.replace("&amp;", "&")
                ?: continue
            val title = extractMeta(html, "og:title")
                ?.replace("on Instagram:", "")
                ?.trim()
                ?.take(72)
                ?.ifBlank { null }
                ?: "Instagram Audio (${shortcode ?: "Reel"})"
            val thumb = extractMeta(html, "og:image").orEmpty()
            return Triple(title, thumb, rawVideo)
        }
        return null
    }

    private fun remuxAudioTrackToM4a(sourceVideo: File, destM4a: File): Boolean {
        return runCatching {
            val extractor = MediaExtractor()
            extractor.setDataSource(sourceVideo.absolutePath)
            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) {
                extractor.release()
                return@runCatching false
            }
            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!mime.contains("mp4a", true) && !mime.contains("aac", true)) {
                extractor.release()
                return@runCatching false
            }

            extractor.selectTrack(audioTrackIdx)
            val muxer = MediaMuxer(destM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
            muxer.stop()
            muxer.release()
            extractor.release()
            true
        }.getOrDefault(false)
    }

    private fun probeAudioDurationMs(file: File): Long {
        return runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val dur = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            retriever.release()
            dur
        }.getOrDefault(0L)
    }

    private data class YtLinkBundle(
        val title: String,
        val artist: String,
        val thumb: String,
        val durationMs: Long,
        val stream: ResolvedStream
    )

    private suspend fun resolveYouTubeOnce(
        ytId: String,
        quality: DownloadQuality
    ): YtLinkBundle? = coroutineScope {
        // Fast oEmbed JSON (~200ms) in parallel with stream URL resolution — avoids double watch-page scrapes
        val oembedJob = async(Dispatchers.IO) { fetchYouTubeOembed(ytId) }
        val streamJob = async(Dispatchers.IO) {
            ytMusic.resolveStreamUrl(
                videoId = ytId,
                quality = quality,
                preferM4a = true,
                forceRefresh = false,
                preferNewPipeFallback = true
            )
        }
        val stream = streamJob.await()
        if (stream != null) {
            val meta = oembedJob.await()
            return@coroutineScope YtLinkBundle(
                title = meta?.first?.takeIf { it.isNotBlank() } ?: "YouTube Audio ($ytId)",
                artist = meta?.second?.takeIf { it.isNotBlank() } ?: "YouTube",
                thumb = meta?.third?.takeIf { it.isNotBlank() } ?: "https://i.ytimg.com/vi/$ytId/sddefault.jpg",
                durationMs = 0L,
                stream = stream
            )
        }
        oembedJob.cancel()
        // Fallback single StreamInfo scrape returning BOTH metadata and stream URLs together
        val info = runCatching {
            StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$ytId")
        }.getOrNull() ?: return@coroutineScope null
        val allAudio = info.audioStreams.filter {
            it.content.isNotBlank() && it.content.startsWith("http", ignoreCase = true)
        }
        if (allAudio.isEmpty()) return@coroutineScope null
        val pool = allAudio.filter { it.format == NpMediaFormat.M4A }.ifEmpty { allAudio }
        val chosen = when (quality) {
            DownloadQuality.HIGH -> pool.maxByOrNull { it.averageBitrate } ?: pool.first()
            DownloadQuality.MEDIUM -> pool.minByOrNull { abs(it.averageBitrate - 128) } ?: pool.first()
            DownloadQuality.LOW -> pool.minByOrNull { abs(it.averageBitrate - 64) } ?: pool.first()
        }
        val isM4a = chosen.format == NpMediaFormat.M4A || chosen.format?.suffix?.equals("m4a", true) == true
        val ext = chosen.format?.suffix ?: if (isM4a) "m4a" else "webm"
        val headers = mapOf(
            "User-Agent" to DESKTOP_UA,
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/"
        )
        YtLinkBundle(
            title = info.name?.takeIf { it.isNotBlank() } ?: "YouTube Audio ($ytId)",
            artist = info.uploaderName?.takeIf { it.isNotBlank() } ?: "YouTube",
            thumb = info.thumbnails?.maxByOrNull { it.width }?.url
                ?: "https://i.ytimg.com/vi/$ytId/sddefault.jpg",
            durationMs = (info.duration * 1000L).coerceAtLeast(0L),
            stream = ResolvedStream(
                url = chosen.content,
                bitrateKbps = chosen.averageBitrate.coerceAtLeast(64),
                isM4a = isM4a,
                extension = ext,
                headers = headers
            )
        )
    }

    private fun fetchYouTubeOembed(ytId: String): Triple<String, String, String>? {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$ytId&format=json")
                .header("User-Agent", DESKTOP_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string() ?: return@use null)
                Triple(
                    json.optString("title"),
                    json.optString("author_name"),
                    json.optString("thumbnail_url")
                )
            }
        }.getOrNull()
    }

    private suspend fun fastParallelDownload(
        url: String,
        headers: Map<String, String>,
        dest: File,
        onPercent: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val effHeaders = headers.ifEmpty { mapOf("User-Agent" to DESKTOP_UA) }
        val probeReq = Request.Builder()
            .url(url)
            .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
            .header("Range", "bytes=0-0")
            .build()

        var totalBytes = -1L
        var supportsRange = false
        runCatching {
            client.newCall(probeReq).execute().use { probeResp ->
                if (probeResp.code == 206) {
                    supportsRange = true
                    totalBytes = probeResp.header("Content-Range")
                        ?.substringAfterLast("/")?.toLongOrNull() ?: -1L
                } else if (probeResp.isSuccessful) {
                    totalBytes = probeResp.body?.contentLength() ?: -1L
                }
            }
        }

        val lastReportMs = AtomicLong(0L)
        fun report(done: Long, total: Long) {
            if (total <= 0L) return
            val now = System.currentTimeMillis()
            val prev = lastReportMs.get()
            if (now - prev >= 180L || done >= total) {
                if (lastReportMs.compareAndSet(prev, now)) {
                    onPercent(((done.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100))
                }
            }
        }

        val okRange = if (supportsRange && totalBytes > 384L * 1024L) {
            runCatching {
                RandomAccessFile(dest, "rw").use { raf -> raf.setLength(totalBytes) }
                val chunkSize = 512L * 1024L
                val ranges = mutableListOf<Pair<Long, Long>>()
                var start = 0L
                while (start < totalBytes) {
                    val end = minOf(start + chunkSize - 1L, totalBytes - 1L)
                    ranges.add(start to end)
                    start = end + 1L
                }
                val doneCounter = AtomicLong(0L)
                val queue = ConcurrentLinkedQueue(ranges)
                coroutineScope {
                    (0 until 6).map {
                        async(Dispatchers.IO) {
                            RandomAccessFile(dest, "rw").use { raf ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val range = queue.poll() ?: break
                                    val req = Request.Builder()
                                        .url(url)
                                        .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
                                        .header("Range", "bytes=${range.first}-${range.second}")
                                        .build()
                                    client.newCall(req).execute().use { resp ->
                                        if (!resp.isSuccessful) error("Chunk failed (HTTP ${resp.code})")
                                        val input = resp.body?.byteStream() ?: error("Empty chunk")
                                        raf.seek(range.first)
                                        while (true) {
                                            val r = input.read(buf)
                                            if (r == -1) break
                                            raf.write(buf, 0, r)
                                            report(doneCounter.addAndGet(r.toLong()), totalBytes)
                                        }
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            }.isSuccess
        } else false

        if (!okRange) {
            if (dest.exists()) dest.delete()
            val req = Request.Builder()
                .url(url)
                .apply { effHeaders.forEach { (k, v) -> header(k, v) } }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty media response")
                val len = body.contentLength()
                var done = 0L
                body.byteStream().use { input ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r == -1) break
                            out.write(buf, 0, r)
                            done += r.toLong()
                            report(done, len)
                        }
                    }
                }
            }
        }
    }

    private fun fetchHtml(url: String, ua: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun extractMeta(html: String, prop: String): String? {
        val rx = Regex("""<meta[^>]*property="${Regex.escape(prop)}"[^>]*content="([^"]*)"[^>]*>""", RegexOption.IGNORE_CASE)
        return rx.find(html)?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?.replace("&quot;", "\"")
            ?.replace("&#39;", "'")
            ?.trim()
    }

    private fun extractYouTubeVideoId(url: String): String? {
        if (!url.contains("youtube.com", true) && !url.contains("youtu.be", true)) return null
        return Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?.*v=|shorts/|embed/|live/))([A-Za-z0-9_-]{11})""")
            .find(url)?.groupValues?.getOrNull(1)
    }

    private fun normalizeUrl(raw: String): String {
        val t = raw.trim()
        // If user pasted a share caption containing a URL, extract just the URL
        return Regex("""https?://\S+""").find(t)?.value?.trimEnd('.', ',', ')') ?: t
    }

    private fun hostLabel(url: String): String = runCatching {
        java.net.URI(url).host?.removePrefix("www.")?.replaceFirstChar { it.uppercase() } ?: "Link"
    }.getOrDefault("Link")

    private fun shortSha256(s: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
