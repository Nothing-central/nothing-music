package com.nothingmusic

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class MusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(context, MusicWidgetProvider::class.java))
            for (id in ids) updateWidget(context, mgr, id)
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, id: Int) {
            val song = VlcMusicPlayer.currentSong()
            val views = RemoteViews(context.packageName, R.layout.widget_mini)
            views.setTextViewText(R.id.widget_title, song?.title ?: "NothingMusic")
            views.setTextViewText(R.id.widget_artist, song?.artist ?: "")
            val playPause = if (VlcMusicPlayer.isPlaying.value) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            views.setImageViewResource(R.id.widget_play, playPause)

            val playIntent = Intent(context, MusicWidgetProvider::class.java).apply { action = "ACTION_PLAY_PAUSE" }
            val nextIntent = Intent(context, MusicWidgetProvider::class.java).apply { action = "ACTION_NEXT" }
            views.setOnClickPendingIntent(R.id.widget_play, PendingIntent.getBroadcast(context, 0, playIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            views.setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(context, 1, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

            mgr.updateAppWidget(id, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            "ACTION_PLAY_PAUSE" -> VlcMusicPlayer.togglePlayPause()
            "ACTION_NEXT" -> VlcMusicPlayer.playNext()
        }
        updateAll(context)
    }
}