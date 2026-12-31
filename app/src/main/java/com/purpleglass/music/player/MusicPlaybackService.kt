package com.purpleglass.music.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.purpleglass.music.MainActivity
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.R
import com.purpleglass.music.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class MusicPlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private lateinit var primaryPlayer: ExoPlayer
    private lateinit var secondaryPlayer: ExoPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val assistantSearchCache = ConcurrentHashMap<String, List<Song>>()

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val resolvingFactory = ResolvingDataSource.Factory(
            PurpleGlassApp.instance.cacheDataSourceFactory
        ) { dataSpec: DataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme == "nxttrack" && uri.host == "song") {
                val songId = uri.lastPathSegment
                val app = PurpleGlassApp.instance
                val song = app.playerController.findSongById(songId)
                    ?: throw IOException("Track not in active queue: $songId")
                val resolved = runCatching {
                    runBlocking(Dispatchers.IO) {
                        app.repository.resolvePlaybackSource(song)
                    }
                }.getOrElse { err ->
                    throw IOException("Failed to resolve stream for ${song.title}: ${err.message}", err)
                } ?: throw IOException("Unable to resolve stream for ${song.title}")
                val targetUri = if (resolved.sourceUrlOrPath.startsWith("http", ignoreCase = true)) {
                    Uri.parse(resolved.sourceUrlOrPath)
                } else {
                    Uri.fromFile(File(resolved.sourceUrlOrPath))
                }
                val builder = dataSpec.buildUpon()
                    .setUri(targetUri)
                    .setKey(resolved.cacheKey)
                if (resolved.headers.isNotEmpty()) {
                    builder.setHttpRequestHeaders(resolved.headers)
                }
                builder.build()
            } else {
                dataSpec
            }
        }

        val smartRetryPolicy = object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(3) {
            override fun getRetryDelayMsFor(
                loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
            ): Long {
                val err = loadErrorInfo.exception
                if (err is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                    val code = err.responseCode
                    if (code == 403 || code == 404 || code == 410 || code == 416) {
                        // Fail fast so PlayerController swaps to a healthy stream client in <500ms!
                        return C.TIME_UNSET
                    }
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }
        }
        val cacheMediaSourceFactory = DefaultMediaSourceFactory(resolvingFactory)
            .setLoadErrorHandlingPolicy(smartRetryPolicy)

        val fastLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                60_000,  // minBufferMs - 60s cushion survives tunnels & vehicle signal dropouts
                360_000, // maxBufferMs - up to 6 minutes (full track) buffered ahead in RAM
                400,     // bufferForPlaybackMs (instant start!)
                1_200    // bufferForPlaybackAfterRebufferMs (snappy resume)
            )
            .setBackBuffer(60_000, true) // Keep 60s played audio in RAM for zero-network rewind
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(TeeAudioProcessor(PurpleGlassApp.instance.beatAnalyzer)))
                    .build()
            }
        }

        primaryPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(cacheMediaSourceFactory)
            .setLoadControl(fastLoadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        secondaryPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(cacheMediaSourceFactory)
            .setLoadControl(fastLoadControl)
            .setAudioAttributes(audioAttributes, false)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .build().apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        setMediaNotificationProvider(notificationProvider)

        val playerController = PurpleGlassApp.instance.playerController
        val session = MediaLibrarySession.Builder(
            this,
            playerController.wrapSessionPlayer(primaryPlayer),
            AssistantLibraryCallback()
        )
            .setSessionActivity(sessionActivityIntent)
            .build()
        mediaSession = session
        addSession(session)

        playerController.attachServicePlayers(
            service = this,
            primary = primaryPlayer,
            secondary = secondaryPlayer,
            session = mediaSession
        )
    }

    @OptIn(UnstableApi::class)
    private inner class AssistantLibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = buildFolderItem(
                mediaId = ROOT_ID,
                title = "NXT Track",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            )
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                runCatching {
                    val repo = PurpleGlassApp.instance.repository
                    val items: List<MediaItem> = when {
                        parentId == ROOT_ID -> listOf(
                            buildFolderItem(CAT_RECENT, "Recently Played", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                            buildFolderItem(CAT_LIKED, "Liked Songs", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                            buildFolderItem(CAT_PLAYLISTS, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                        )
                        parentId == CAT_RECENT -> {
                            repo.recentSongs.first().map { buildBrowsableSongItem(it, "$BROWSE_SONG_PREFIX${it.id}") }
                        }
                        parentId == CAT_LIKED -> {
                            repo.likedSongs.first().map { buildBrowsableSongItem(it, "$BROWSE_SONG_PREFIX${it.id}") }
                        }
                        parentId == CAT_PLAYLISTS -> {
                            repo.playlists.first().map { pl ->
                                buildFolderItem(
                                    mediaId = "$BROWSE_PL_PREFIX${pl.id}",
                                    title = "${pl.name} (${pl.songs.size})",
                                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                                )
                            }
                        }
                        parentId.startsWith(BROWSE_PL_PREFIX) -> {
                            val plId = parentId.removePrefix(BROWSE_PL_PREFIX).toLongOrNull()
                            val pl = repo.playlists.first().firstOrNull { it.id == plId }
                            pl?.songs.orEmpty().map { song ->
                                buildBrowsableSongItem(song, "$BROWSE_PL_SONG_PREFIX${plId}:${song.id}")
                            }
                        }
                        else -> emptyList()
                    }
                    val paged = paginate(items, page, pageSize)
                    LibraryResult.ofItemList(ImmutableList.copyOf(paged), params)
                }.onSuccess { result ->
                    future.set(result)
                }.onFailure {
                    future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch {
                runCatching {
                    val repo = PurpleGlassApp.instance.repository
                    val pc = PurpleGlassApp.instance.playerController
                    val item = when {
                        mediaId == ROOT_ID -> buildFolderItem(ROOT_ID, "NXT Track", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        mediaId.startsWith(BROWSE_SONG_PREFIX) -> {
                            val songId = mediaId.removePrefix(BROWSE_SONG_PREFIX)
                            val s = pc.findSongById(songId)
                                ?: (repo.recentSongs.first() + repo.likedSongs.first()).firstOrNull { it.id == songId }
                            s?.let { buildBrowsableSongItem(it, mediaId) }
                        }
                        else -> null
                    }
                    if (item != null) LibraryResult.ofItem(item, null)
                    else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }.onSuccess { future.set(it) }
                    .onFailure { future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_UNKNOWN)) }
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch {
                val results = runCatching {
                    PurpleGlassApp.instance.repository.resolveAssistantSongs(query, params?.extras)
                }.getOrDefault(emptyList())
                assistantSearchCache[query.trim()] = results
                withContext(Dispatchers.Main.immediate) {
                    session.notifySearchResultChanged(browser, query, results.size, params)
                }
                future.set(LibraryResult.ofVoid(params))
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val songs = assistantSearchCache[query.trim()] ?: runCatching {
                    PurpleGlassApp.instance.repository.resolveAssistantSongs(query, params?.extras)
                }.getOrDefault(emptyList()).also { assistantSearchCache[query.trim()] = it }

                val items = songs.map { buildBrowsableSongItem(it, "$BROWSE_SONG_PREFIX${it.id}") }
                val paged = paginate(items, page, pageSize)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
            return future
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val first = mediaItems.firstOrNull()
                ?: return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs))

            val searchQuery = first.requestMetadata.searchQuery
            val requestExtras = first.requestMetadata.extras
            val reqMediaId = first.mediaId

            val isVoiceSearch = searchQuery != null || requestExtras != null
            val isBrowsePlay = reqMediaId.startsWith(BROWSE_SONG_PREFIX) ||
                reqMediaId.startsWith(BROWSE_PL_SONG_PREFIX) ||
                reqMediaId.startsWith(BROWSE_PL_PREFIX) ||
                reqMediaId == CAT_LIKED ||
                reqMediaId == CAT_RECENT

            if (!isVoiceSearch && !isBrowsePlay) {
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
                )
            }

            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val app = PurpleGlassApp.instance
                val repo = app.repository
                val pc = app.playerController

                val resolvedPair: Pair<List<Song>, Int> = when {
                    isVoiceSearch -> {
                        val songs = runCatching {
                            repo.resolveAssistantSongs(searchQuery, requestExtras)
                        }.getOrDefault(emptyList())
                        songs to 0
                    }
                    reqMediaId == CAT_LIKED -> repo.likedSongs.first() to 0
                    reqMediaId == CAT_RECENT -> repo.recentSongs.first() to 0
                    reqMediaId.startsWith(BROWSE_PL_PREFIX) -> {
                        val plId = reqMediaId.removePrefix(BROWSE_PL_PREFIX).toLongOrNull()
                        val songs = repo.playlists.first().firstOrNull { it.id == plId }?.songs.orEmpty()
                        songs to 0
                    }
                    reqMediaId.startsWith(BROWSE_PL_SONG_PREFIX) -> {
                        val rest = reqMediaId.removePrefix(BROWSE_PL_SONG_PREFIX)
                        val plId = rest.substringBefore(':').toLongOrNull()
                        val songId = rest.substringAfter(':', "")
                        val songs = repo.playlists.first().firstOrNull { it.id == plId }?.songs.orEmpty()
                        val idx = songs.indexOfFirst { it.id == songId }.coerceAtLeast(0)
                        songs to idx
                    }
                    else -> {
                        val songId = reqMediaId.removePrefix(BROWSE_SONG_PREFIX)
                        val pool = (repo.recentSongs.first() + repo.likedSongs.first() +
                            assistantSearchCache.values.flatten()).distinctBy { it.id }
                        val idx = pool.indexOfFirst { it.id == songId }
                        if (idx >= 0) pool to idx
                        else {
                            val single = pc.findSongById(songId)
                            if (single != null) listOf(single) to 0 else emptyList<Song>() to 0
                        }
                    }
                }

                val (songs, targetIdx) = resolvedPair
                if (songs.isEmpty()) {
                    future.setException(IllegalStateException("No matching songs found"))
                    return@launch
                }

                val preparedItems = withContext(Dispatchers.Main.immediate) {
                    pc.prepareExternalQueueFromSession(songs, targetIdx, 0L)
                }
                future.set(MediaSession.MediaItemsWithStartPosition(preparedItems, targetIdx, 0L))
            }
            return future
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val app = PurpleGlassApp.instance
                val snapshot = app.repository.prefs.loadPlaybackSnapshot()
                val queue = snapshot?.queue?.filterNot { it.isBlacklisted }.orEmpty()
                if (queue.isEmpty()) {
                    future.setException(IllegalStateException("No previous queue to resume"))
                    return@launch
                }
                val idx = snapshot!!.currentIndex.coerceIn(0, queue.lastIndex)
                val pos = snapshot.positionMs.coerceAtLeast(0L)
                val items = withContext(Dispatchers.Main.immediate) {
                    app.playerController.prepareExternalQueueFromSession(queue, idx, pos)
                }
                future.set(MediaSession.MediaItemsWithStartPosition(items, idx, pos))
            }
            return future
        }

        private fun buildFolderItem(mediaId: String, title: String, mediaType: Int): MediaItem {
            val meta = MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(mediaType)
                .build()
            return MediaItem.Builder()
                .setMediaId(mediaId)
                .setMediaMetadata(meta)
                .build()
        }

        private fun buildBrowsableSongItem(song: Song, browseId: String): MediaItem {
            val meta = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setArtworkUri(song.thumbnailUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
            return MediaItem.Builder()
                .setMediaId(browseId)
                .setMediaMetadata(meta)
                .build()
        }

        private fun <T> paginate(list: List<T>, page: Int, pageSize: Int): List<T> {
            if (pageSize <= 0 || page < 0) return list
            val from = (page * pageSize).coerceAtMost(list.size)
            val to = (from + pageSize).coerceAtMost(list.size)
            return list.subList(from, to)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> PurpleGlassApp.instance.playerController.togglePlayPause()
            ACTION_WIDGET_NEXT -> PurpleGlassApp.instance.playerController.skipToNext()
            ACTION_WIDGET_PREV -> PurpleGlassApp.instance.playerController.skipToPrevious()
        }

        // Satisfy Android 12-14 startForegroundService() 5s contract immediately even while
        // YouTube stream URL is still resolving asynchronously, then Media3 updates ID 1001.
        val active = mediaSession?.player ?: primaryPlayer
        if (active.currentMediaItem == null || active.playbackState == Player.STATE_IDLE) {
            ensureForegroundStarted()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    @OptIn(UnstableApi::class)
    fun ensureForegroundStarted() {
        val session = mediaSession ?: return
        val song = PurpleGlassApp.instance.playerController.currentSong.value
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(song?.title ?: "NXT Track")
            .setContentText(song?.artist ?: "Preparing playback…")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(MediaStyleNotificationHelper.MediaStyle(session))
            .build()

        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                notification,
                fgsType
            )
        }
    }

    @OptIn(UnstableApi::class)
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val keepForeground = startInForegroundRequired ||
            session.player.playWhenReady ||
            session.player.isPlaying ||
            session.player.playbackState == Player.STATE_BUFFERING
        super.onUpdateNotification(session, keepForeground)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val app = PurpleGlassApp.instance
        app.playerController.persistPlaybackState()
        val keepPlayingInRecents = app.repository.prefs.backgroundPlayEnabled.value
        if (!keepPlayingInRecents) {
            runCatching {
                primaryPlayer.pause()
                primaryPlayer.stop()
                secondaryPlayer.pause()
                secondaryPlayer.stop()
            }
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        val p = mediaSession?.player
        if (p == null || (!p.playWhenReady && p.playbackState == Player.STATE_IDLE)) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        PurpleGlassApp.instance.playerController.detachServicePlayer()
        mediaSession?.run {
            release()
            mediaSession = null
        }
        primaryPlayer.release()
        secondaryPlayer.release()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NXT Track Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active NXT Track music playback controls"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "nxt_track_playback"
        const val ACTION_WIDGET_PLAY_PAUSE = "com.purpleglass.music.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.purpleglass.music.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.purpleglass.music.WIDGET_PREV"

        private const val ROOT_ID = "nxt_root"
        private const val CAT_RECENT = "nxt_recent"
        private const val CAT_LIKED = "nxt_liked"
        private const val CAT_PLAYLISTS = "nxt_playlists"
        private const val BROWSE_SONG_PREFIX = "song:"
        private const val BROWSE_PL_PREFIX = "pl:"
        private const val BROWSE_PL_SONG_PREFIX = "pl_song:"
    }
}
