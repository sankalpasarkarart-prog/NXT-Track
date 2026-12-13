package com.purpleglass.music

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.purpleglass.music.audio.AudioEffectsManager
import com.purpleglass.music.audio.AudioOutputManager
import com.purpleglass.music.audio.BeatAnalyzer
import com.purpleglass.music.data.MusicRepository
import com.purpleglass.music.player.PlayerController
import java.io.File

@OptIn(UnstableApi::class)
class PurpleGlassApp : Application() {
    lateinit var repository: MusicRepository
        private set

    lateinit var playerController: PlayerController
        private set

    lateinit var audioEffectsManager: AudioEffectsManager
        private set

    lateinit var audioOutputManager: AudioOutputManager
        private set

    lateinit var beatAnalyzer: BeatAnalyzer
        private set

    lateinit var mediaCache: SimpleCache
        private set

    lateinit var cacheDataSourceFactory: CacheDataSource.Factory
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        val cacheFolder = File(cacheDir, "exo_audio_cache").apply { mkdirs() }
        val evictor = LeastRecentlyUsedCacheEvictor(250L * 1024L * 1024L)
        val dbProvider = StandaloneDatabaseProvider(this)
        mediaCache = SimpleCache(cacheFolder, evictor, dbProvider)

        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/",
                    "Accept-Language" to "en-US,en;q=0.9"
                )
            )
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")

        val upstreamFactory = DefaultDataSource.Factory(this, httpFactory)
        cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(mediaCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        repository = MusicRepository(this)
        audioEffectsManager = AudioEffectsManager(repository.prefs)
        audioOutputManager = AudioOutputManager(this)
        beatAnalyzer = BeatAnalyzer()
        playerController = PlayerController(this, repository, audioEffectsManager, audioOutputManager)
    }

    companion object {
        lateinit var instance: PurpleGlassApp
            private set
    }
}
