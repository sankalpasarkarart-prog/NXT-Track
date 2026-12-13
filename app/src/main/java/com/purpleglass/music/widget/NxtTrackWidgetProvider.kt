package com.purpleglass.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.purpleglass.music.MainActivity
import com.purpleglass.music.PurpleGlassApp
import com.purpleglass.music.R
import com.purpleglass.music.player.MusicPlaybackService

class NxtTrackWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val player = runCatching { PurpleGlassApp.instance.playerController }.getOrNull()
        val song = player?.currentSong?.value
        val playing = player?.isPlaying?.value == true

        appWidgetIds.forEach { id ->
            val views = buildRemoteViews(
                context = context,
                title = song?.title ?: "NXT Track",
                artist = song?.artist ?: "Tap to start listening",
                isPlaying = playing
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    companion object {
        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NxtTrackWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildRemoteViews(context, title, artist, isPlaying)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_nxt_track)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            val openAppIntent = PendingIntent.getActivity(
                context,
                10,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

            views.setOnClickPendingIntent(
                R.id.widget_prev,
                serviceActionIntent(context, MusicPlaybackService.ACTION_WIDGET_PREV, 11)
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                serviceActionIntent(context, MusicPlaybackService.ACTION_WIDGET_PLAY_PAUSE, 12)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                serviceActionIntent(context, MusicPlaybackService.ACTION_WIDGET_NEXT, 13)
            )
            return views
        }

        private fun serviceActionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                this.action = action
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            } else {
                PendingIntent.getService(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
        }
    }
}
