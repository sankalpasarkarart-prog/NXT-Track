package com.purpleglass.music.player

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.audio.AudioEffectsManager
import com.purpleglass.music.audio.AudioOutputManager
import com.purpleglass.music.data.MusicRepository
import com.purpleglass.music.model.RepeatMode
import com.purpleglass.music.model.SleepTimerOption
import com.purpleglass.music.model.Song
import com.purpleglass.music.widget.NxtTrackWidgetProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

class PlayerController(
    private val context: Context,
    private val repository: MusicRepository,
    private val audioEffectsManager: AudioEffectsManager,
    private val audioOutputManager: AudioOutputManager
) {
    private val scopeErrorHandler = CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("PlayerController", "Unhandled playback coroutine error", throwable)
        _isBuffering.value = false
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + scopeErrorHandler)

    private var activePlayer: ExoPlayer? = null
    private var standbyPlayer: ExoPlayer? = null
    private var mediaSessionRef: MediaSession? = null
    private var serviceRef: MusicPlaybackService? = null
    private var mediaControllerStarted = false

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _sleepTimerOption = MutableStateFlow<SleepTimerOption?>(null)
    val sleepTimerOption: StateFlow<SleepTimerOption?> = _sleepTimerOption.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private val _isCrossfadePausedByTimer = MutableStateFlow(false)
    val isCrossfadePausedByTimer: StateFlow<Boolean> = _isCrossfadePausedByTimer.asStateFlow()

    private val _errorMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errorMessages: SharedFlow<String> = _errorMessages.asSharedFlow()

    private val _shutdownEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val shutdownEvent: SharedFlow<Unit> = _shutdownEvent.asSharedFlow()

    @Volatile
    private var forcedShutdownUntilElapsedMs = 0L

    private val _speakerKillSwitchBlocked = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val speakerKillSwitchBlocked: SharedFlow<Unit> = _speakerKillSwitchBlocked.asSharedFlow()

    private var pendingPlayJob: Job? = null
    private var preloadJob: Job? = null
    private var radioJob: Job? = null
    private var upcomingRadioJob: Job? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeJob: Job? = null
    private var serviceControllerFuture: ListenableFuture<MediaController>? = null
    private var serviceMediaController: MediaController? = null
    private var isCrossfading = false
    private var isUpdatingTimelineProgrammatically = false
    private var crossfadeTriggeredForIndex = -1
    private var pendingAutoPlayAfterAttach = false
    private var pendingResumePositionMs = 0L
    private var seekLockUntilMs = 0L
    private var lastPersistTickMs = 0L
    private var lastStatTickMs = 0L
    private var pendingStatMs = 0L
    private var bufferingStartedAtMs = 0L
    private var lastBufferingPosMs = -1L
    private var recoveryJob: Job? = null
    private var recoverySongId: String? = null
    private var recoveryAttempts = 0
    private var lastPlaybackFailed = false
    private var lastResolvedExt: String? = null
    private var lastUsedPreferM4a = true
    private var lastValidPositionMs: Long = 0L
    private var lastValidSongId: String? = null
    private var idleSinceMs: Long = 0L
    private var networkCallbackRegistered = false
    private val connectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                // Vehicle/mobile signal just returned — immediately resume full-song + next-5 preloading
                if (_currentSong.value != null && preloadJob?.isActive != true) {
                    preloadAdjacentTracks()
                }
            }
        }
    }

    init {
        val saved = repository.prefs.loadPlaybackSnapshot()
        if (saved != null && saved.queue.isNotEmpty() && !repository.prefs.incognitoMode.value) {
            val cleanQueue = saved.queue.filterNot { it.isBlacklisted }
            if (cleanQueue.isNotEmpty()) {
                val safeIdx = saved.currentIndex.coerceIn(0, cleanQueue.lastIndex)
                _queue.value = cleanQueue
                _currentIndex.value = safeIdx
                _currentSong.value = cleanQueue[safeIdx]
                _positionMs.value = saved.positionMs
                _durationMs.value = saved.durationMs.coerceAtLeast(cleanQueue[safeIdx].durationMs)
                pendingResumePositionMs = saved.positionMs
                lastValidPositionMs = saved.positionMs
                lastValidSongId = cleanQueue[safeIdx].id
                updateWidget()
            }
        }
        registerConnectivityResumeCallback()
    }

    private fun registerConnectivityResumeCallback() {
        if (networkCallbackRegistered) return
        runCatching {
            val cm = connectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun recordLastValidPosition(songId: String?, posMs: Long) {
        if (!songId.isNullOrBlank() && posMs > 0L) {
            lastValidSongId = songId
            lastValidPositionMs = posMs
        }
    }

    private fun resetPositionTracking(songId: String?) {
        lastValidSongId = songId
        lastValidPositionMs = 0L
        pendingResumePositionMs = 0L
        _positionMs.value = 0L
    }

    private fun computeResumePositionForCurrentSong(player: ExoPlayer? = activePlayer): Long {
        val curSong = _currentSong.value ?: return 0L
        val dur = _durationMs.value.coerceAtLeast(curSong.durationMs)
        val playerPos = if (player != null && player.currentMediaItem?.mediaId == curSong.id) {
            player.currentPosition.coerceAtLeast(0L)
        } else 0L
        val trackedPos = if (lastValidSongId == curSong.id) lastValidPositionMs else 0L
        val bestPos = maxOf(playerPos, _positionMs.value.coerceAtLeast(0L), trackedPos)
        return if (bestPos > 1_200L && (dur <= 0L || bestPos < dur - 2_500L)) bestPos else 0L
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isCrossfading) {
                _isPlaying.value = isPlaying
                if (!isPlaying) PurpleGlassApp.instance.beatAnalyzer.resetWhenPaused()
                updateWidget()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (isCrossfading) return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _isBuffering.value = true
                    if (bufferingStartedAtMs == 0L) {
                        bufferingStartedAtMs = System.currentTimeMillis()
                        lastBufferingPosMs = activePlayer?.currentPosition ?: -1L
                    }
                }
                Player.STATE_READY -> {
                    _isBuffering.value = false
                    bufferingStartedAtMs = 0L
                    lastBufferingPosMs = -1L
                    recoveryAttempts = 0
                    lastPlaybackFailed = false
                    val dur = activePlayer?.duration ?: 0L
                    if (dur > 0L) _durationMs.value = dur
                }
                Player.STATE_ENDED -> {
                    _isBuffering.value = false
                    bufferingStartedAtMs = 0L
                    lastBufferingPosMs = -1L
                    val p = activePlayer
                    val curSong = _currentSong.value
                    val dur = (p?.duration?.takeIf { it > 0L } ?: _durationMs.value)
                        .coerceAtLeast(curSong?.durationMs ?: 0L)
                    val bestPos = computeResumePositionForCurrentSong(p)
                    if (p != null && curSong != null && dur > 30_000L && bestPos in 4_000L..(dur - 12_000L) && recoveryAttempts < 3) {
                        // Stream closed early before song actually finished — recover cleanly in-place
                        recoverStalledOrFailedTrack(
                            player = p,
                            failingSong = curSong,
                            reasonLabel = "Stream ended early"
                        )
                    } else {
                        handleTrackEnded()
                    }
                }
                Player.STATE_IDLE -> {
                    _isBuffering.value = false
                    bufferingStartedAtMs = 0L
                    lastBufferingPosMs = -1L
                }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) {
                if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) {
                    activePlayer?.pause()
                }
            } else {
                bufferingStartedAtMs = 0L
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isCrossfading || isUpdatingTimelineProgrammatically || mediaItem == null) return
            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                    val timer = _sleepTimerOption.value
                    if (timer == SleepTimerOption.END_OF_TRACK ||
                        (timer == SleepTimerOption.END_OF_PLAYLIST && _currentIndex.value >= _queue.value.lastIndex)
                    ) {
                        triggerSleepTimerShutdown()
                    } else {
                        _positionMs.value = 0L
                    }
                    return
                }
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> {
                    val timer = _sleepTimerOption.value
                    val list = _queue.value
                    val oldIdx = _currentIndex.value
                    if (timer == SleepTimerOption.END_OF_TRACK) {
                        triggerSleepTimerShutdown()
                        return
                    }
                    if (timer == SleepTimerOption.END_OF_PLAYLIST && oldIdx >= list.lastIndex) {
                        triggerSleepTimerShutdown()
                        return
                    }
                    if (_repeatMode.value == RepeatMode.OFF && !_shuffleEnabled.value && oldIdx == list.lastIndex) {
                        activePlayer?.pause()
                        continueWithTasteRadio()
                        return
                    }
                }
            }

            val list = _queue.value
            if (list.isEmpty()) return
            val hintedIdx = mediaItem.mediaMetadata.extras?.getInt("queue_index", -1) ?: -1
            val targetIdx = if (hintedIdx in list.indices && list[hintedIdx].id == mediaItem.mediaId) {
                hintedIdx
            } else {
                list.indexOfFirst { it.id == mediaItem.mediaId }
            }
            if (targetIdx !in list.indices) return

            val newSong = list[targetIdx]
            _currentIndex.value = targetIdx
            _currentSong.value = newSong
            resetPositionTracking(newSong.id)
            _durationMs.value = newSong.durationMs
            _isBuffering.value = (activePlayer?.playbackState == Player.STATE_BUFFERING)
            bufferingStartedAtMs = if (_isBuffering.value) System.currentTimeMillis() else 0L
            lastBufferingPosMs = -1L
            recoverySongId = newSong.id
            recoveryAttempts = 0
            crossfadeTriggeredForIndex = -1
            updateWidget()
            persistPlaybackState()
            scope.launch(Dispatchers.IO) {
                repository.markSongPlayed(newSong)
            }

            // Keep ExoPlayer timeline populated without wrapping to index 0 when repeat is OFF
            val player = activePlayer
            if (player != null && list.size > 1) {
                val wIdx = player.currentMediaItemIndex
                val count = player.mediaItemCount
                if (wIdx >= count - 1) {
                    val nextIdx = computeNextIndexFrom(targetIdx, forceWrap = false)
                    if (nextIdx != null) {
                        player.addMediaItem(buildMediaItem(list[nextIdx], null, nextIdx))
                        if (player.mediaItemCount > 5) {
                            player.removeMediaItem(0)
                        }
                    } else {
                        ensureUpcomingRadioTracks()
                    }
                } else if (wIdx == 0) {
                    val prevIdx = if (targetIdx > 0) targetIdx - 1 else list.lastIndex
                    player.addMediaItem(0, buildMediaItem(list[prevIdx], null, prevIdx))
                    if (player.mediaItemCount > 5) {
                        player.removeMediaItem(player.mediaItemCount - 1)
                    }
                }
            } else if (list.size <= 1 || (_repeatMode.value == RepeatMode.OFF && !_shuffleEnabled.value && targetIdx >= list.lastIndex - 1)) {
                ensureUpcomingRadioTracks()
            }
            preloadAdjacentTracks()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (!isCrossfading && audioSessionId > 0) {
                audioEffectsManager.attachToSession(audioSessionId)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelActiveCrossfade()
            val failingSong = _currentSong.value
            val player = activePlayer
            if (failingSong == null || player == null) {
                _isBuffering.value = false
                _errorMessages.tryEmit("Playback issue: ${error.localizedMessage ?: "Stream unavailable"}")
                return
            }
            recoverStalledOrFailedTrack(
                player = player,
                failingSong = failingSong,
                reasonLabel = error.errorCodeName
            )
        }
    }

    fun ensureServiceStarted() {
        val intent = Intent(context, MusicPlaybackService::class.java)
        if (serviceRef == null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
                    .onFailure { context.startService(intent) }
            } else {
                context.startService(intent)
            }
        }
        if (!mediaControllerStarted) {
            mediaControllerStarted = true
            val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            serviceControllerFuture = future
            future.addListener({
                runCatching {
                    serviceMediaController = future.get()
                }.onFailure {
                    mediaControllerStarted = false
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    fun findSongById(songId: String?): Song? {
        if (songId.isNullOrBlank()) return null
        return _currentSong.value?.takeIf { it.id == songId }
            ?: _queue.value.firstOrNull { it.id == songId }
    }

    fun ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked: Boolean = true): Boolean {
        if (!repository.prefs.speakerKillSwitchEnabled.value) return true
        if (audioOutputManager.hasConnectedBluetoothDevice()) return true

        pendingPlayJob?.cancel()
        cancelActiveCrossfade()
        activePlayer?.pause()
        standbyPlayer?.pause()
        _isBuffering.value = false
        _isPlaying.value = false
        bufferingStartedAtMs = 0L
        updateWidget()
        if (notifyIfBlocked) {
            if (_speakerKillSwitchBlocked.subscriptionCount.value > 0) {
                _speakerKillSwitchBlocked.tryEmit(Unit)
            } else {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(
                        context,
                        "Please turn off Speaker Kill Switch in Settings or connect Bluetooth",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        return false
    }

    fun enforceSpeakerKillSwitchNow() {
        val p = activePlayer
        val wasTryingToPlay = p?.isPlaying == true || p?.playWhenReady == true || pendingPlayJob?.isActive == true || isCrossfading
        if (wasTryingToPlay) {
            ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)
        }
    }

    fun wrapSessionPlayer(target: ExoPlayer): Player {
        return object : ForwardingPlayer(target) {
            override fun play() {
                if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
                val cur = _currentSong.value
                val resumeAt = computeResumePositionForCurrentSong(target)
                if (cur != null && (target.playbackState == Player.STATE_IDLE || target.mediaItemCount == 0 || (target.playbackState == Player.STATE_ENDED && resumeAt > 0L))) {
                    pendingResumePositionMs = resumeAt
                    playCurrentIndexInternal()
                    return
                }
                super.play()
            }

            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady && !ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
                if (playWhenReady) {
                    val cur = _currentSong.value
                    val resumeAt = computeResumePositionForCurrentSong(target)
                    if (cur != null && (target.playbackState == Player.STATE_IDLE || target.mediaItemCount == 0 || (target.playbackState == Player.STATE_ENDED && resumeAt > 0L))) {
                        pendingResumePositionMs = resumeAt
                        playCurrentIndexInternal()
                        return
                    }
                }
                super.setPlayWhenReady(playWhenReady)
            }
        }
    }

    fun attachServicePlayers(
        service: MusicPlaybackService,
        primary: ExoPlayer,
        secondary: ExoPlayer,
        session: MediaSession?
    ) {
        serviceRef = service
        activePlayer = primary
        standbyPlayer = secondary
        mediaSessionRef = session
        primary.addListener(playerListener)
        audioEffectsManager.attachToSession(primary.audioSessionId)
        audioOutputManager.setRoutingListener { deviceInfo ->
            activePlayer?.setPreferredAudioDevice(deviceInfo)
            standbyPlayer?.setPreferredAudioDevice(deviceInfo)
        }
        audioOutputManager.setBluetoothStateListener { btConnected ->
            if (!btConnected && repository.prefs.speakerKillSwitchEnabled.value) {
                scope.launch {
                    enforceSpeakerKillSwitchNow()
                }
            }
        }
        startPositionTicker()
        if (pendingAutoPlayAfterAttach && _currentSong.value != null) {
            pendingAutoPlayAfterAttach = false
            val resumeAt = computeResumePositionForCurrentSong(primary)
            if (resumeAt > pendingResumePositionMs) {
                pendingResumePositionMs = resumeAt
            }
            playCurrentIndexInternal()
        }
    }

    fun detachServicePlayer() {
        val curPos = computeResumePositionForCurrentSong(activePlayer)
        if (curPos > 0L) {
            recordLastValidPosition(_currentSong.value?.id, curPos)
            pendingResumePositionMs = curPos
            _positionMs.value = curPos
        }
        flushPendingListeningMs()
        persistPlaybackState()
        crossfadeJob?.cancel()
        preloadJob?.cancel()
        radioJob?.cancel()
        upcomingRadioJob?.cancel()
        recoveryJob?.cancel()
        activePlayer?.removeListener(playerListener)
        activePlayer = null
        standbyPlayer = null
        mediaSessionRef = null
        serviceRef = null
        serviceMediaController = null
        serviceControllerFuture = null
        mediaControllerStarted = false
        positionTickerJob?.cancel()
    }

    fun playFromAssistantQuery(
        rawQuery: String?,
        extras: Bundle? = null,
        onEmpty: () -> Unit = {}
    ) {
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
        scope.launch {
            _isBuffering.value = true
            val resolvedSongs = withContext(Dispatchers.IO) {
                withTimeoutOrNull(12_000L) {
                    repository.resolveAssistantSongs(rawQuery, extras)
                }.orEmpty()
            }
            if (resolvedSongs.isEmpty()) {
                _isBuffering.value = false
                onEmpty()
                return@launch
            }
            playQueue(resolvedSongs, 0)
        }
    }

    /**
     * Synchronizes internal PlayerController state & window MediaItems when a digital assistant
     * or Android Auto controller injects tracks directly via MediaLibrarySession.Callback.
     */
    internal fun prepareExternalQueueFromSession(
        songs: List<Song>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L
    ): List<MediaItem> {
        val clean = songs.filterNot { it.isBlacklisted }
        if (clean.isEmpty()) return emptyList()
        val safeIdx = startIndex.coerceIn(0, clean.lastIndex)
        val firstSong = clean[safeIdx]

        cancelActiveCrossfade()
        pendingPlayJob?.cancel()
        recoveryJob?.cancel()

        _queue.value = clean
        _currentIndex.value = safeIdx
        _currentSong.value = firstSong
        if (startPositionMs > 1_000L) {
            lastValidSongId = firstSong.id
            lastValidPositionMs = startPositionMs
            _positionMs.value = startPositionMs
        } else {
            resetPositionTracking(firstSong.id)
        }
        _durationMs.value = firstSong.durationMs
        crossfadeTriggeredForIndex = -1
        updateWidget()
        persistPlaybackState()

        scope.launch(Dispatchers.IO) {
            repository.markSongPlayed(firstSong)
        }
        preloadAdjacentTracks()

        return clean.mapIndexed { idx, s -> buildMediaItem(s, null, idx) }
    }

    fun playSong(song: Song, contextQueue: List<Song>? = null) {
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
        scope.launch {
            if (withContext(Dispatchers.IO) { repository.isSongBlacklisted(song.id) }) {
                _errorMessages.tryEmit("\"${song.title}\" is blocked")
                return@launch
            }
            val filteredContext = contextQueue
                ?.filterNot { it.isBlacklisted }
                .orEmpty()
            val list = if (filteredContext.isNotEmpty()) {
                if (filteredContext.any { it.id == song.id }) filteredContext else listOf(song) + filteredContext
            } else {
                listOf(song)
            }
            val idx = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            playQueue(list, idx)
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
        val cleanSongs = songs.filterNot { it.isBlacklisted }
        if (cleanSongs.isEmpty()) return
        cancelActiveCrossfade()
        ensureServiceStarted()
        val safeIdx = startIndex.coerceIn(0, cleanSongs.lastIndex)
        _queue.value = cleanSongs
        _currentIndex.value = safeIdx
        _currentSong.value = cleanSongs[safeIdx]
        resetPositionTracking(cleanSongs[safeIdx].id)
        _durationMs.value = cleanSongs[safeIdx].durationMs
        crossfadeTriggeredForIndex = -1
        updateWidget()
        persistPlaybackState()

        if (activePlayer == null) {
            pendingAutoPlayAfterAttach = true
        } else {
            playCurrentIndexInternal()
        }
    }

    fun addToQueue(song: Song) {
        if (song.isBlacklisted) return
        val current = _queue.value.toMutableList()
        if (current.isEmpty()) {
            playSong(song)
            return
        }
        current.add(song)
        _queue.value = current
        val player = activePlayer
        if (player != null && current.size == 2 && player.mediaItemCount == 1) {
            player.addMediaItem(buildMediaItem(song, null, 1))
        }
        preloadAdjacentTracks()
    }

    fun playNext(song: Song) {
        if (song.isBlacklisted) return
        val current = _queue.value.toMutableList()
        if (current.isEmpty()) {
            playSong(song)
            return
        }
        val insertAt = (_currentIndex.value + 1).coerceIn(0, current.size)
        current.add(insertAt, song)
        _queue.value = current
        val player = activePlayer
        if (player != null && player.mediaItemCount > 0) {
            val wIdx = player.currentMediaItemIndex
            val item = buildMediaItem(song, null, insertAt)
            if (wIdx + 1 < player.mediaItemCount) {
                player.replaceMediaItem(wIdx + 1, item)
            } else {
                player.addMediaItem(item)
            }
        }
        preloadAdjacentTracks()
    }

    fun playFromQueueIndex(index: Int) {
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
        val list = _queue.value
        if (index !in list.indices) return
        cancelActiveCrossfade()
        preloadJob?.cancel()
        _currentIndex.value = index
        _currentSong.value = list[index]
        resetPositionTracking(list[index].id)
        _durationMs.value = list[index].durationMs
        crossfadeTriggeredForIndex = -1
        playCurrentIndexInternal()
    }

    fun removeFromQueue(index: Int) {
        val list = _queue.value.toMutableList()
        if (index !in list.indices) return
        val curIdx = _currentIndex.value
        if (index == curIdx) return
        list.removeAt(index)
        _queue.value = list
        if (index < curIdx) {
            _currentIndex.value = curIdx - 1
        }
    }

    fun removeSongByIdFromQueue(songId: String) {
        val list = _queue.value.toMutableList()
        val curSongId = _currentSong.value?.id
        val newList = list.filterNot { it.id == songId }
        _queue.value = newList
        val newCurIdx = newList.indexOfFirst { it.id == curSongId }
        if (newCurIdx >= 0) {
            _currentIndex.value = newCurIdx
        } else if (curSongId == songId) {
            if (newList.isNotEmpty()) {
                playQueue(newList, 0)
            } else {
                activePlayer?.stop()
                _currentIndex.value = -1
                _currentSong.value = null
                _isPlaying.value = false
                updateWidget()
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val list = _queue.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        val curIdx = _currentIndex.value
        val newCurIdx = when {
            curIdx == fromIndex -> toIndex
            fromIndex < curIdx && toIndex >= curIdx -> curIdx - 1
            fromIndex > curIdx && toIndex <= curIdx -> curIdx + 1
            else -> curIdx
        }
        _queue.value = list
        _currentIndex.value = newCurIdx
        preloadAdjacentTracks()
    }

    fun togglePlayPause() {
        val player = activePlayer
        if (player == null) {
            if (_currentSong.value != null) {
                if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
                pendingResumePositionMs = computeResumePositionForCurrentSong(null)
                pendingAutoPlayAfterAttach = true
                ensureServiceStarted()
            }
            return
        }
        if (player.isPlaying) {
            val pos = player.currentPosition.coerceAtLeast(_positionMs.value)
            recordLastValidPosition(_currentSong.value?.id, pos)
            pendingResumePositionMs = computeResumePositionForCurrentSong(player)
            flushPendingListeningMs()
            player.pause()
            persistPlaybackState()
        } else {
            if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
            ensureServiceStarted()
            val cur = _currentSong.value
            val resumeAt = computeResumePositionForCurrentSong(player)
            if (cur != null && (lastPlaybackFailed || player.playbackState == Player.STATE_IDLE || player.mediaItemCount == 0)) {
                pendingResumePositionMs = resumeAt
                playCurrentIndexInternal(forceFresh = lastPlaybackFailed)
            } else if (cur != null && player.playbackState == Player.STATE_ENDED) {
                if (resumeAt > 0L) {
                    pendingResumePositionMs = resumeAt
                    playCurrentIndexInternal(forceFresh = lastPlaybackFailed)
                } else {
                    resetPositionTracking(cur.id)
                    playCurrentIndexInternal(forceFresh = false)
                }
            } else {
                player.play()
            }
        }
        updateWidget()
    }

    fun seekTo(positionMs: Long) {
        val player = activePlayer
        val dur = (player?.duration?.takeIf { it > 1_000L } ?: _durationMs.value)
        val maxPos = if (dur > 1_000L) dur - 600L else positionMs
        val clamped = positionMs.coerceIn(0L, maxPos.coerceAtLeast(0L))
        seekLockUntilMs = System.currentTimeMillis() + 700L
        _positionMs.value = clamped
        recordLastValidPosition(_currentSong.value?.id, clamped)
        if (player == null || player.playbackState == Player.STATE_IDLE) {
            pendingResumePositionMs = clamped
        } else {
            player.seekTo(clamped)
        }
        persistPlaybackState()
    }

    fun persistPlaybackState() {
        if (repository.prefs.incognitoMode.value) return
        val q = _queue.value
        val idx = _currentIndex.value
        if (q.isNotEmpty() && idx in q.indices) {
            repository.prefs.savePlaybackSnapshot(
                queue = q,
                currentIndex = idx,
                positionMs = _positionMs.value,
                durationMs = _durationMs.value
            )
        }
    }

    fun skipToNext() {
        cancelActiveCrossfade()
        val list = _queue.value
        if (list.isEmpty()) return
        val nextIdx = computeNextIndex(forceWrap = false)
        if (nextIdx != null) {
            playFromQueueIndex(nextIdx)
        } else {
            // Queue finished — continue automatically from user's taste based on current song
            continueWithTasteRadio()
        }
    }

    fun skipToPrevious() {
        cancelActiveCrossfade()
        val player = activePlayer
        if (player != null && player.currentPosition > 3_000L) {
            player.seekTo(0L)
            _positionMs.value = 0L
            return
        }
        val list = _queue.value
        if (list.isEmpty()) return
        val prevIdx = if (_currentIndex.value > 0) _currentIndex.value - 1 else list.lastIndex
        playFromQueueIndex(prevIdx)
    }

    fun toggleShuffle() {
        _shuffleEnabled.value = !_shuffleEnabled.value
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        activePlayer?.repeatMode = if (_repeatMode.value == RepeatMode.ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }

    private fun isCrossfadeTemporarilyDisabledByTimer(): Boolean {
        val timer = _sleepTimerOption.value
        return timer == SleepTimerOption.END_OF_TRACK || timer == SleepTimerOption.END_OF_PLAYLIST
    }

    fun consumePendingShutdown(): Boolean {
        val active = forcedShutdownUntilElapsedMs > 0L &&
            SystemClock.elapsedRealtime() < forcedShutdownUntilElapsedMs
        forcedShutdownUntilElapsedMs = 0L
        return active
    }

    fun setSleepTimer(option: SleepTimerOption?) {
        sleepTimerJob?.cancel()
        forcedShutdownUntilElapsedMs = 0L
        _sleepTimerOption.value = option

        val disablesCrossfade = option == SleepTimerOption.END_OF_TRACK ||
            option == SleepTimerOption.END_OF_PLAYLIST
        _isCrossfadePausedByTimer.value = disablesCrossfade
        if (disablesCrossfade) {
            // Temporarily disable crossfade without altering the user's saved crossfade setting
            cancelActiveCrossfade()
            crossfadeTriggeredForIndex = -1
        }

        if (option == null) {
            _sleepTimerRemainingMs.value = null
            return
        }

        val duration = option.durationMs
        if (duration != null) {
            val endElapsedMs = SystemClock.elapsedRealtime() + duration
            _sleepTimerRemainingMs.value = duration
            sleepTimerJob = scope.launch {
                while (isActive) {
                    val remaining = (endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    _sleepTimerRemainingMs.value = remaining
                    if (remaining <= 0L) break
                    delay(minOf(500L, remaining))
                }
                if (isActive) {
                    triggerSleepTimerShutdown()
                }
            }
        } else {
            _sleepTimerRemainingMs.value = null
        }
    }

    fun syncCurrentSongLikedState(songId: String, liked: Boolean) {
        _queue.value = _queue.value.map { if (it.id == songId) it.copy(isLiked = liked) else it }
        _currentSong.value?.let { cur ->
            if (cur.id == songId) _currentSong.value = cur.copy(isLiked = liked)
        }
    }

    fun syncCurrentSongDownloadState(songId: String, localPath: String?) {
        _queue.value = _queue.value.map { if (it.id == songId) it.copy(localPath = localPath) else it }
        _currentSong.value?.let { cur ->
            if (cur.id == songId) _currentSong.value = cur.copy(localPath = localPath)
        }
    }

    private fun handleTrackEnded() {
        val timer = _sleepTimerOption.value
        if (timer == SleepTimerOption.END_OF_TRACK) {
            triggerSleepTimerShutdown()
            return
        }

        if (timer == SleepTimerOption.END_OF_PLAYLIST && _currentIndex.value >= _queue.value.lastIndex) {
            triggerSleepTimerShutdown()
            return
        }

        if (_repeatMode.value == RepeatMode.ONE) {
            activePlayer?.seekTo(0L)
            activePlayer?.play()
            return
        }

        val nextIdx = computeNextIndex(forceWrap = false)
        if (nextIdx != null) {
            playFromQueueIndex(nextIdx)
        } else {
            if (timer == SleepTimerOption.END_OF_PLAYLIST) {
                triggerSleepTimerShutdown()
            } else {
                // Auto-play next track according to user's taste based on current song
                continueWithTasteRadio()
            }
        }
    }

    private fun continueWithTasteRadio() {
        if (isCrossfadeTemporarilyDisabledByTimer()) {
            triggerSleepTimerShutdown()
            return
        }
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = false)) return
        val current = _currentSong.value ?: return
        radioJob?.cancel()
        radioJob = scope.launch {
            _isBuffering.value = true
            try {
                val related = withContext(Dispatchers.IO) {
                    val primary = withTimeoutOrNull(10_000L) {
                        repository.getUpNextRadio(current)
                    }.orEmpty().filterNot { candidate ->
                        candidate.id == current.id || repository.isSongBlacklisted(candidate.id)
                    }
                    if (primary.isNotEmpty()) {
                        primary
                    } else {
                        withTimeoutOrNull(10_000L) {
                            repository.searchFallbackRadio(current)
                        }.orEmpty().filterNot { candidate ->
                            candidate.id == current.id || repository.isSongBlacklisted(candidate.id)
                        }
                    }
                }
                if (!isActive) return@launch
                if (related.isNotEmpty()) {
                    val curList = _queue.value.toMutableList()
                    val existingIds = curList.map { it.id }.toSet()
                    val additions = related.filterNot { it.id in existingIds }
                        .ifEmpty { related.filter { it.id != current.id } }
                    if (additions.isNotEmpty()) {
                        val newStartIdx = curList.size
                        curList.addAll(additions.take(15))
                        _queue.value = curList
                        playFromQueueIndex(newStartIdx)
                        return@launch
                    }
                }
                _isBuffering.value = false
                _isPlaying.value = false
                activePlayer?.pause()
                updateWidget()
            } catch (t: Throwable) {
                _isBuffering.value = false
                _isPlaying.value = false
                updateWidget()
            }
        }
    }

    private fun ensureUpcomingRadioTracks() {
        if (isCrossfadeTemporarilyDisabledByTimer()) return
        val current = _currentSong.value ?: return
        if (_repeatMode.value != RepeatMode.OFF || _shuffleEnabled.value) return
        val list = _queue.value
        if (list.isEmpty() || _currentIndex.value < list.lastIndex) return
        if (upcomingRadioJob?.isActive == true) return

        upcomingRadioJob = scope.launch {
            val radio = withContext(Dispatchers.IO) {
                val primary = withTimeoutOrNull(10_000L) {
                    repository.getUpNextRadio(current)
                }.orEmpty().filterNot {
                    it.id == current.id || repository.isSongBlacklisted(it.id)
                }
                if (primary.isNotEmpty()) primary
                else withTimeoutOrNull(10_000L) {
                    repository.searchFallbackRadio(current)
                }.orEmpty().filterNot {
                    it.id == current.id || repository.isSongBlacklisted(it.id)
                }
            }
            if (!isActive || radio.isEmpty()) return@launch
            val curList = _queue.value
            val existingIds = curList.map { it.id }.toSet()
            val additions = radio.filterNot { it.id in existingIds }.take(15)
            if (additions.isEmpty()) return@launch

            val insertStartIdx = curList.size
            val updatedList = curList + additions
            _queue.value = updatedList

            val active = activePlayer
            if (active != null && _currentIndex.value == insertStartIdx - 1 && active.mediaItemCount > 0) {
                val curWindowIdx = active.currentMediaItemIndex
                if (curWindowIdx >= active.mediaItemCount - 1) {
                    active.addMediaItem(buildMediaItem(updatedList[insertStartIdx], null, insertStartIdx))
                }
            }
            preloadAdjacentTracks()
        }
    }

    private fun recoverStalledOrFailedTrack(
        player: ExoPlayer,
        failingSong: Song?,
        reasonLabel: String
    ) {
        if (failingSong == null) {
            _isBuffering.value = false
            _errorMessages.tryEmit("Playback issue: $reasonLabel")
            return
        }
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = false)) return

        if (recoverySongId != failingSong.id) {
            recoverySongId = failingSong.id
            recoveryAttempts = 0
        }
        val resumePos = computeResumePositionForCurrentSong(player)
        if (resumePos > 0L) {
            recordLastValidPosition(failingSong.id, resumePos)
            pendingResumePositionMs = resumePos
            _positionMs.value = resumePos
        }

        if (recoveryAttempts >= 3) {
            _isBuffering.value = false
            _isPlaying.value = false
            bufferingStartedAtMs = 0L
            lastPlaybackFailed = true
            persistPlaybackState()
            val nextIdx = computeNextIndex(forceWrap = false)
            if (resumePos < 5_000L && nextIdx != null && _queue.value.size > 1) {
                _errorMessages.tryEmit("Skipped \"${failingSong.title}\" (stream unavailable)")
                playFromQueueIndex(nextIdx)
            } else {
                _errorMessages.tryEmit("Stream interrupted — tap Play to retry \"${failingSong.title}\"")
            }
            return
        }

        val attempt = ++recoveryAttempts
        val prevExt = lastResolvedExt
        val nextPreferM4a = !lastUsedPreferM4a
        _isBuffering.value = true
        bufferingStartedAtMs = System.currentTimeMillis()
        lastBufferingPosMs = resumePos

        recoveryJob?.cancel()
        recoveryJob = scope.launch {
            if (attempt == 2) delay(450L) else if (attempt >= 3) delay(1_100L)
            val recovered = withContext(Dispatchers.IO) {
                val shouldMarkClientFailed = reasonLabel.contains("403") ||
                    reasonLabel.contains("410") ||
                    reasonLabel.contains("BAD_HTTP", ignoreCase = true) ||
                    reasonLabel.contains("INVALID_RESPONSE", ignoreCase = true) ||
                    attempt >= 1
                repository.invalidatePlaybackCache(failingSong, markClientFailed = shouldMarkClientFailed)
                withTimeoutOrNull(16_000L) {
                    repository.resolvePlaybackSource(
                        song = failingSong,
                        forceRefresh = true,
                        preferM4a = when (attempt) {
                            1 -> lastUsedPreferM4a
                            2 -> nextPreferM4a
                            else -> true
                        },
                        tryAlternateVideo = (attempt >= 3),
                        avoidExtension = if (attempt == 2) prevExt else null,
                        preferNewPipeFallback = true
                    )
                }
            }

            if (!isActive) return@launch
            if (recovered == null) {
                _isBuffering.value = false
                _isPlaying.value = false
                bufferingStartedAtMs = 0L
                lastPlaybackFailed = true
                if (resumePos > 0L) {
                    pendingResumePositionMs = resumePos
                    _positionMs.value = resumePos
                }
                persistPlaybackState()
                val nextIdx = computeNextIndex(forceWrap = false)
                if (resumePos < 5_000L && nextIdx != null && _queue.value.size > 1) {
                    _errorMessages.tryEmit("Skipped \"${failingSong.title}\" (stream unavailable)")
                    playFromQueueIndex(nextIdx)
                } else {
                    _errorMessages.tryEmit("Stream interrupted — tap Play to retry \"${failingSong.title}\"")
                }
                return@launch
            }

            lastResolvedExt = recovered.extension
            lastUsedPreferM4a = recovered.extension.equals("m4a", ignoreCase = true)
            val updatedSong = recovered.song
            _currentSong.value = updatedSong
            _queue.value = _queue.value.map { if (it.id == updatedSong.id) updatedSong else it }
            updateWidget()

            val p = activePlayer ?: return@launch
            val curIdx = _currentIndex.value
            val (windowItems, startWindowIdx) = buildWindowForIndex(curIdx, updatedSong, recovered.sourceUrlOrPath)
            isUpdatingTimelineProgrammatically = true
            try {
                p.setMediaItems(
                    windowItems,
                    startWindowIdx,
                    resumePos
                )
            } finally {
                isUpdatingTimelineProgrammatically = false
            }
            pendingResumePositionMs = 0L
            p.prepare()
            if (resumePos > 1_200L) {
                seekLockUntilMs = System.currentTimeMillis() + 900L
                _positionMs.value = resumePos
            }
            p.play()
        }
    }

    private fun computeNextIndex(forceWrap: Boolean): Int? {
        return computeNextIndexFrom(_currentIndex.value, forceWrap)
    }

    private fun computeNextIndexFrom(cur: Int, forceWrap: Boolean): Int? {
        val list = _queue.value
        if (list.isEmpty()) return null
        if (_shuffleEnabled.value && list.size > 1) {
            val candidates = list.indices.filter { it != cur }
            return candidates[Random.nextInt(candidates.size)]
        }
        val next = cur + 1
        return when {
            next < list.size -> next
            _repeatMode.value == RepeatMode.ALL || forceWrap -> 0
            else -> null
        }
    }

    private fun buildWindowForIndex(curIdx: Int, curSong: Song, curSourceUrlOrPath: String): Pair<List<MediaItem>, Int> {
        val list = _queue.value
        if (list.size <= 1 || curIdx !in list.indices) {
            return listOf(buildMediaItem(curSong, curSourceUrlOrPath, curIdx.coerceAtLeast(0))) to 0
        }
        val prevIdx = if (curIdx > 0) curIdx - 1 else list.lastIndex
        val nextIdx = computeNextIndexFrom(curIdx, forceWrap = false)
        val items = mutableListOf<MediaItem>()
        items.add(buildMediaItem(list[prevIdx], null, prevIdx))
        items.add(buildMediaItem(curSong, curSourceUrlOrPath, curIdx))
        if (nextIdx != null) {
            items.add(buildMediaItem(list[nextIdx], null, nextIdx))
        }
        return items to 1
    }

    private fun playCurrentIndexInternal(forceFresh: Boolean = false) {
        if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return
        val song = _currentSong.value ?: return
        pendingPlayJob?.cancel()
        preloadJob?.cancel()
        recoveryJob?.cancel()
        radioJob?.cancel()
        // Explicit user-initiated play/resume always resets retry counter so a track is never permanently stuck
        recoverySongId = song.id
        recoveryAttempts = 0
        lastPlaybackFailed = false
        pendingPlayJob = scope.launch {
            _isBuffering.value = true
            bufferingStartedAtMs = System.currentTimeMillis()
            lastBufferingPosMs = 0L

            val resolved = withContext(Dispatchers.IO) {
                if (forceFresh) {
                    repository.invalidatePlaybackCache(song, markClientFailed = true)
                }
                withTimeoutOrNull(16_000L) {
                    repository.resolvePlaybackSource(
                        song = song,
                        forceRefresh = forceFresh,
                        preferNewPipeFallback = true
                    )
                }
            }

            if (!isActive) return@launch
            if (resolved == null) {
                _isBuffering.value = false
                _isPlaying.value = false
                bufferingStartedAtMs = 0L
                _errorMessages.tryEmit("Unable to stream \"${song.title}\"")
                return@launch
            }

            if (!ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = true)) return@launch

            lastResolvedExt = resolved.extension
            lastUsedPreferM4a = resolved.extension.equals("m4a", ignoreCase = true)
            val updatedSong = resolved.song
            val sourceUrlOrPath = resolved.sourceUrlOrPath
            _currentSong.value = updatedSong
            _queue.value = _queue.value.map { if (it.id == updatedSong.id) updatedSong else it }
            updateWidget()

            withContext(Dispatchers.IO) {
                repository.markSongPlayed(updatedSong)
            }

            val player = activePlayer ?: return@launch
            player.volume = 1f
            player.repeatMode = if (_repeatMode.value == RepeatMode.ONE) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
            val resumeAt = pendingResumePositionMs
            pendingResumePositionMs = 0L

            val curIdx = _currentIndex.value
            val (windowItems, startWindowIdx) = buildWindowForIndex(curIdx, updatedSong, sourceUrlOrPath)
            isUpdatingTimelineProgrammatically = true
            try {
                player.setMediaItems(
                    windowItems,
                    startWindowIdx,
                    if (resumeAt > 1_000L) resumeAt else 0L
                )
            } finally {
                isUpdatingTimelineProgrammatically = false
            }

            player.prepare()
            if (resumeAt > 1_000L) {
                seekLockUntilMs = System.currentTimeMillis() + 800L
                _positionMs.value = resumeAt
            }
            player.play()
            persistPlaybackState()

            if (_queue.value.size == 1 || (_repeatMode.value == RepeatMode.OFF && !_shuffleEnabled.value && curIdx >= _queue.value.lastIndex)) {
                ensureUpcomingRadioTracks()
            } else {
                preloadAdjacentTracks()
            }
        }
    }

    /**
     * Full-track smart preloader engineered for spotty mobile/vehicle connections:
     * 1) Caches 100% of the CURRENT track into [PurpleGlassApp.mediaCache] first (survives dropouts!)
     * 2) Caches up to the NEXT 5 tracks in exact playback order (honors Shuffle window first)
     * 3) Caches the PREVIOUS 1 track for instant back-skipping
     * Automatically resumes whenever connectivity returns via [networkCallback].
     */
    @OptIn(UnstableApi::class)
    private fun preloadAdjacentTracks() {
        val list = _queue.value
        val curIdx = _currentIndex.value
        if (list.isEmpty() || curIdx !in list.indices) return

        val orderedTargets = LinkedHashSet<Song>()
        // Priority 1: Current playing song (cache 100% so losing signal mid-trip never pauses playback)
        orderedTargets.add(list[curIdx])

        // Priority 2: Next 5 tracks in queue (starting with ExoPlayer's actual next item for Shuffle)
        val p = activePlayer
        val nextIdsAdded = HashSet<String>()
        if (p != null) {
            val wIdx = p.currentMediaItemIndex
            if (wIdx + 1 in 0 until p.mediaItemCount) {
                val nextMediaId = p.getMediaItemAt(wIdx + 1).mediaId
                list.firstOrNull { it.id == nextMediaId }?.let { s ->
                    if (s.id != list[curIdx].id) {
                        orderedTargets.add(s)
                        nextIdsAdded.add(s.id)
                    }
                }
            }
        }
        var addedNext = nextIdsAdded.size
        var step = 1
        while (addedNext < 5 && step < list.size) {
            val raw = curIdx + step
            val wrapped = when {
                raw in list.indices -> raw
                _repeatMode.value == RepeatMode.ALL && list.size > 1 -> raw % list.size
                else -> -1
            }
            if (wrapped in list.indices && wrapped != curIdx) {
                if (orderedTargets.add(list[wrapped])) addedNext++
            } else if (wrapped == -1) {
                break
            }
            step++
        }

        // Priority 3: Previous 1 track for instant skip-back
        if (list.size > 1) {
            val prevIdx = if (curIdx > 0) curIdx - 1 else list.lastIndex
            if (prevIdx in list.indices && prevIdx != curIdx) {
                orderedTargets.add(list[prevIdx])
            }
        }
        if (orderedTargets.isEmpty()) return

        preloadJob?.cancel()
        preloadJob = scope.launch(Dispatchers.IO) {
            runCatching {
                // Give active stream a brief head start so first-byte playback starts instantly
                delay(450L)
                var waitCount = 0
                while (isActive && waitCount < 6) {
                    val hasHeadStart = withContext(Dispatchers.Main.immediate) {
                        val active = activePlayer
                        active == null ||
                            (active.playbackState == Player.STATE_READY && active.totalBufferedDuration >= 3_500L) ||
                            !active.isPlaying
                    }
                    if (hasHeadStart) break
                    waitCount++
                    delay(700L)
                }

                val app = PurpleGlassApp.instance
                val preloadList = orderedTargets.toList()
                for ((idx, targetSong) in preloadList.withIndex()) {
                    if (!isActive) break
                    // Skip songs already saved permanently in offline vault
                    if (!targetSong.localPath.isNullOrBlank() && File(targetSong.localPath).exists()) {
                        continue
                    }

                    val resolved = runCatching {
                        withTimeoutOrNull(14_000L) {
                            repository.resolvePlaybackSource(targetSong)
                        }
                    }.getOrNull() ?: continue

                    var sourceUrl = resolved.sourceUrlOrPath
                    var cacheKey = resolved.cacheKey
                    var headers = resolved.headers
                    if (!isActive || !sourceUrl.startsWith("http", ignoreCase = true)) continue

                    // Check if the ENTIRE track is already cached in SimpleCache
                    val totalLen = runCatching {
                        ContentMetadata.getContentLength(app.mediaCache.getContentMetadata(cacheKey))
                    }.getOrDefault(C.LENGTH_UNSET.toLong())
                    val alreadyFullyCached = if (totalLen > 0L) {
                        runCatching {
                            app.mediaCache.getCachedBytes(cacheKey, 0L, totalLen) >= totalLen
                        }.getOrDefault(false)
                    } else false
                    if (alreadyFullyCached) continue

                    suspend fun cacheFullTrack(url: String, key: String, reqHeaders: Map<String, String>): Boolean {
                        val specBuilder = DataSpec.Builder()
                            .setUri(Uri.parse(url))
                            .setKey(key)
                            .setPosition(0L)
                            .setLength(C.LENGTH_UNSET.toLong())
                        if (reqHeaders.isNotEmpty()) {
                            specBuilder.setHttpRequestHeaders(reqHeaders)
                        }
                        val writer = CacheWriter(
                            app.cacheDataSourceFactory.createDataSourceForDownloading(),
                            specBuilder.build(),
                            ByteArray(64 * 1024),
                            null
                        )
                        val job = coroutineContext[Job]
                        val handle = job?.invokeOnCompletion { writer.cancel() }
                        return try {
                            runCatching {
                                writer.cache()
                                true
                            }.getOrDefault(false)
                        } finally {
                            handle?.dispose()
                        }
                    }

                    val cachedOk = cacheFullTrack(sourceUrl, cacheKey, headers)
                    if (!cachedOk && isActive && idx <= 2) {
                        // Retry once on fresh stream URL (handles stale/403 URL mid-cache cleanly)
                        val fresh = runCatching {
                            withTimeoutOrNull(12_000L) {
                                repository.resolvePlaybackSource(
                                    song = targetSong,
                                    forceRefresh = true,
                                    preferNewPipeFallback = true
                                )
                            }
                        }.getOrNull()
                        if (fresh != null && fresh.sourceUrlOrPath.startsWith("http", ignoreCase = true)) {
                            sourceUrl = fresh.sourceUrlOrPath
                            cacheKey = fresh.cacheKey
                            headers = fresh.headers
                            cacheFullTrack(sourceUrl, cacheKey, headers)
                        }
                    }
                    // Tiny breather between tracks so active audio & UI stay silky
                    if (idx < preloadList.lastIndex) delay(180L)
                }
            }.onFailure { err ->
                android.util.Log.w("PlayerController", "Preload skipped: ${err.message}")
            }
        }
    }

    private fun startCrossfadeIfReady(nextIndex: Int) {
        if (isCrossfadeTemporarilyDisabledByTimer()) return
        val outgoing = activePlayer ?: return
        val incoming = standbyPlayer ?: return
        val nextSong = _queue.value.getOrNull(nextIndex) ?: return

        isCrossfading = true
        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                withTimeoutOrNull(8_000L) {
                    repository.resolvePlaybackSource(nextSong)
                }
            }
            if (resolved == null || !ensureSpeakerKillSwitchAllowsPlayback(notifyIfBlocked = false)) {
                isCrossfading = false
                return@launch
            }

            val updatedNext = resolved.song
            val sourceUrlOrPath = resolved.sourceUrlOrPath
            incoming.volume = 0f
            val (nextWindowItems, nextStartOffset) = buildWindowForIndex(nextIndex, updatedNext, sourceUrlOrPath)
            isUpdatingTimelineProgrammatically = true
            try {
                incoming.setMediaItems(nextWindowItems, nextStartOffset, 0L)
            } finally {
                isUpdatingTimelineProgrammatically = false
            }
            incoming.prepare()
            incoming.play()

            val fadeMs = (repository.prefs.crossfadeSeconds.value.coerceIn(1, 10)) * 1000L
            val stepMs = 50L
            val steps = (fadeMs / stepMs).toInt().coerceAtLeast(1)

            for (step in 1..steps) {
                if (!isActive) break
                val t = step.toFloat() / steps.toFloat()
                // Smooth equal-power cosine crossfade curve
                val inVol = ((1.0 - cos(t * PI)) * 0.5).toFloat().coerceIn(0f, 1f)
                val outVol = (1f - inVol).coerceIn(0f, 1f)
                outgoing.volume = outVol
                incoming.volume = inVol
                delay(stepMs)
            }

            incoming.volume = 1f
            outgoing.pause()
            outgoing.stop()
            outgoing.volume = 1f

            outgoing.removeListener(playerListener)
            incoming.addListener(playerListener)
            activePlayer = incoming
            standbyPlayer = outgoing
            mediaSessionRef?.player = wrapSessionPlayer(incoming)
            audioEffectsManager.attachToSession(incoming.audioSessionId)
            val pinnedId = audioOutputManager.selectedDeviceId.value
            val pinnedInfo = pinnedId?.let { id -> audioOutputManager.outputs.value.firstOrNull { it.id == id }?.deviceInfo }
            incoming.setPreferredAudioDevice(pinnedInfo)

            _currentIndex.value = nextIndex
            _currentSong.value = updatedNext
            _queue.value = _queue.value.map { if (it.id == updatedNext.id) updatedNext else it }
            _positionMs.value = incoming.currentPosition.coerceAtLeast(0L)
            if (incoming.duration > 0L) _durationMs.value = incoming.duration
            _isPlaying.value = true
            _isBuffering.value = (incoming.playbackState == Player.STATE_BUFFERING)
            isCrossfading = false
            crossfadeTriggeredForIndex = -1
            updateWidget()
            preloadAdjacentTracks()

            withContext(Dispatchers.IO) {
                repository.markSongPlayed(updatedNext)
            }
        }
    }

    private fun cancelActiveCrossfade() {
        if (!isCrossfading) return
        crossfadeJob?.cancel()
        standbyPlayer?.pause()
        standbyPlayer?.stop()
        standbyPlayer?.volume = 1f
        activePlayer?.volume = 1f
        isCrossfading = false
    }

    internal fun buildMediaItem(song: Song, sourceUrlOrPath: String?, queueIndex: Int = -1): MediaItem {
        val localFile = when {
            !sourceUrlOrPath.isNullOrBlank() && !sourceUrlOrPath.startsWith("http", ignoreCase = true) ->
                File(sourceUrlOrPath)
            !song.localPath.isNullOrBlank() ->
                File(song.localPath)
            else -> null
        }?.takeIf { it.exists() }

        val mediaUri = if (localFile != null) {
            Uri.fromFile(localFile)
        } else {
            // Route every remote stream through MusicPlaybackService's ResolvingDataSource
            // so format-scoped cache keys and auto-refreshed CDN URLs are always used seamlessly.
            Uri.parse("nxttrack://song/${song.id}")
        }

        val extras = Bundle().apply {
            if (queueIndex >= 0) putInt("queue_index", queueIndex)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.thumbnailUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(mediaUri)
            .setMediaMetadata(metadata)
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun triggerSleepTimerShutdown() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        pendingPlayJob?.cancel()
        preloadJob?.cancel()
        radioJob?.cancel()
        upcomingRadioJob?.cancel()
        recoveryJob?.cancel()
        cancelActiveCrossfade()

        _sleepTimerOption.value = null
        _sleepTimerRemainingMs.value = null
        _isCrossfadePausedByTimer.value = false
        _isBuffering.value = false
        _isPlaying.value = false
        pendingAutoPlayAfterAttach = false
        crossfadeTriggeredForIndex = -1
        forcedShutdownUntilElapsedMs = SystemClock.elapsedRealtime() + 5_000L

        flushPendingListeningMs()
        persistPlaybackState()

        runCatching {
            activePlayer?.apply {
                playWhenReady = false
                pause()
                stop()
                volume = 1f
                clearMediaItems()
            }
        }
        runCatching {
            standbyPlayer?.apply {
                playWhenReady = false
                pause()
                stop()
                volume = 1f
                clearMediaItems()
            }
        }
        PurpleGlassApp.instance.beatAnalyzer.resetWhenPaused()
        updateWidget()

        // Cancel media notification & stop foreground service unconditionally (even if minimized/backgrounded)
        serviceRef?.let { svc ->
            runCatching {
                ServiceCompat.stopForeground(svc, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
            runCatching { svc.stopSelf() }
        }
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        }

        // Force-close & remove all app tasks from Recents even when MainActivity is not in foreground
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { task ->
                runCatching { task.finishAndRemoveTask() }
            }
        }
        _shutdownEvent.tryEmit(Unit)
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val p = activePlayer
                if (p != null) {
                    val curSongId = _currentSong.value?.id
                    val hasSameItem = p.currentMediaItem?.mediaId == curSongId
                    val isLiveState = p.playbackState == Player.STATE_READY ||
                        p.playbackState == Player.STATE_BUFFERING ||
                        p.isPlaying
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration
                    if (hasSameItem && isLiveState && System.currentTimeMillis() >= seekLockUntilMs) {
                        _positionMs.value = pos
                        if (pos > 0L) recordLastValidPosition(curSongId, pos)
                    }
                    if (dur > 0L) _durationMs.value = dur

                    val now = System.currentTimeMillis()

                    // Keep _isBuffering synchronized and detect stuck streams
                    if (!isCrossfading &&
                        pendingPlayJob?.isActive != true &&
                        recoveryJob?.isActive != true &&
                        radioJob?.isActive != true
                    ) {
                        val isActuallyBuffering = p.playbackState == Player.STATE_BUFFERING && p.playWhenReady
                        if (!isActuallyBuffering && _isBuffering.value) {
                            _isBuffering.value = false
                            bufferingStartedAtMs = 0L
                        } else if (isActuallyBuffering) {
                            if (bufferingStartedAtMs == 0L || pos != lastBufferingPosMs) {
                                bufferingStartedAtMs = now
                                lastBufferingPosMs = pos
                            } else if (now - bufferingStartedAtMs >= 16_000L) {
                                bufferingStartedAtMs = now
                                recoverStalledOrFailedTrack(
                                    player = p,
                                    failingSong = _currentSong.value,
                                    reasonLabel = "Stream stalled"
                                )
                            }
                        }
                    }

                    if (p.isPlaying && !isCrossfading) {
                        if (lastStatTickMs > 0L) {
                            val delta = (now - lastStatTickMs).coerceIn(0L, 1_000L)
                            pendingStatMs += delta
                        }
                        lastStatTickMs = now
                        if (pendingStatMs >= 3_000L) {
                            flushPendingListeningMs()
                        }
                    } else {
                        lastStatTickMs = 0L
                        if (pendingStatMs >= 1_000L) {
                            flushPendingListeningMs()
                        }
                    }

                    if (p.isPlaying && now - lastPersistTickMs >= 2_000L) {
                        lastPersistTickMs = now
                        persistPlaybackState()
                    }

                    // Dynamic 1s..10s crossfade trigger (temporarily suspended ONLY when timer is End of Track / End of Playlist)
                    val fadeMs = (repository.prefs.crossfadeSeconds.value.coerceIn(1, 10)) * 1000L
                    if (
                        repository.prefs.crossfadeEnabled.value &&
                        !isCrossfadeTemporarilyDisabledByTimer() &&
                        !isCrossfading &&
                        p.isPlaying &&
                        dur > fadeMs + 4_000L &&
                        pos >= dur - (fadeMs + 150L) &&
                        _repeatMode.value != RepeatMode.ONE &&
                        crossfadeTriggeredForIndex != _currentIndex.value
                    ) {
                        val nextIdx = computeNextIndex(forceWrap = false)
                        if (nextIdx != null) {
                            crossfadeTriggeredForIndex = _currentIndex.value
                            startCrossfadeIfReady(nextIdx)
                        }
                    }
                    // Battery saver: stop background service cleanly if paused/idle for 5 minutes
                    if (!p.isPlaying && !p.playWhenReady && p.playbackState != Player.STATE_BUFFERING && !isCrossfading) {
                        if (idleSinceMs == 0L) {
                            idleSinceMs = now
                        } else if (now - idleSinceMs >= 5L * 60_000L) {
                            idleSinceMs = 0L
                            persistPlaybackState()
                            serviceRef?.stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
                            serviceRef?.stopSelf()
                        }
                    } else {
                        idleSinceMs = 0L
                    }
                }
                val isActiveNow = activePlayer?.let {
                    it.isPlaying || it.playWhenReady || it.playbackState == Player.STATE_BUFFERING || isCrossfading
                } == true
                delay(if (isActiveNow) 300L else 1_200L)
            }
        }
    }

    private fun flushPendingListeningMs() {
        val chunk = pendingStatMs
        pendingStatMs = 0L
        lastStatTickMs = if (activePlayer?.isPlaying == true) System.currentTimeMillis() else 0L
        if (chunk > 0L) {
            scope.launch(Dispatchers.IO) {
                runCatching { repository.recordListeningDuration(chunk) }
            }
        }
    }

    private fun updateWidget() {
        val s = _currentSong.value
        NxtTrackWidgetProvider.updateAllWidgets(
            context = context,
            title = s?.title ?: "NXT Track",
            artist = s?.artist ?: "Tap to start listening",
            isPlaying = _isPlaying.value
        )
    }
}
