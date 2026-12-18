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
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.purpleglass.music.MainActivity
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException

class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var primaryPlayer: ExoPlayer
    private lateinit var secondaryPlayer: ExoPlayer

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
                val resolved = runBlocking(Dispatchers.IO) {
                    app.repository.resolvePlaybackSource(song)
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

        val cacheMediaSourceFactory = DefaultMediaSourceFactory(resolvingFactory)

        val fastLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                60_000, // maxBufferMs
                450,    // bufferForPlaybackMs (snappy start!)
                1_500   // bufferForPlaybackAfterRebufferMs
            )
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
        val session = MediaSession.Builder(this, playerController.wrapSessionPlayer(primaryPlayer))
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
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> PurpleGlassApp.instance.playerController.togglePlayPause()
            ACTION_WIDGET_NEXT -> PurpleGlassApp.instance.playerController.skipToNext()
            ACTION_WIDGET_PREV -> PurpleGlassApp.instance.playerController.skipToPrevious()
        }

        // Satisfy Android 12-14 startForegroundService() 5s contract immediately even while
        // YouTube stream URL is still resolving asynchronously, then Media3 updates ID 1001.
        if (primaryPlayer.currentMediaItem == null || primaryPlayer.playbackState == Player.STATE_IDLE) {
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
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
    }
}
