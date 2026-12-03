package com.nothingmusic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PlaybackService : Service() {

    companion object {
        var instance: PlaybackService? = null
        const val CHANNEL_ID = "nothing_playback"
        const val NOTIF_ID = 42
    }

    private var mediaSession: MediaSessionCompat? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        createChannel()
        mediaSession = MediaSessionCompat(this, "NothingMusic").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { VlcMusicPlayer.resume() }
                override fun onPause() { VlcMusicPlayer.pause() }
                override fun onSkipToNext() { VlcMusicPlayer.playNext() }
                override fun onSkipToPrevious() { VlcMusicPlayer.playPrevious() }
                override fun onStop() { VlcMusicPlayer.stop() }
            })
            setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            isActive = true
        }
        observeState()
    }

    private fun observeState() {
        scope.launch {
            VlcMusicPlayer.isPlaying.collectLatest { playing ->
                updatePlaybackState(playing)
                updateNotification()
            }
        }
        scope.launch {
            VlcMusicPlayer.queue.collectLatest { updateNotification() }
        }
        scope.launch {
            VlcMusicPlayer.currentIndex.collectLatest { updateNotification() }
        }
    }

    private fun updatePlaybackState(playing: Boolean) {
        val state = if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(state, VlcMusicPlayer.position.value, 1f)
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP
                )
                .build()
        )
    }

    fun updateNotification() {
        val song = VlcMusicPlayer.currentSong() ?: return
        val playing = VlcMusicPlayer.isPlaying.value
        val playPauseAction = if (playing) {
            NotificationCompat.Action(android.R.drawable.ic_media_pause, "Pause",
                MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_PAUSE))
        } else {
            NotificationCompat.Action(android.R.drawable.ic_media_play, "Play",
                MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_PLAY))
        }
        val artBitmap = loadAlbumArt(song.albumArtUri)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setSmallIcon(com.nothingmusic.R.drawable.ic_tab_tracks)
            .setLargeIcon(artBitmap)
            .addAction(android.R.drawable.ic_media_previous, "Prev", MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
            .addAction(playPauseAction)
            .addAction(android.R.drawable.ic_media_next, "Next", MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
            .setStyle(MediaStyle().setMediaSession(mediaSession?.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .setOngoing(playing)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, notification)
        MusicWidgetProvider.updateAll(this)
        if (playing) startForeground(NOTIF_ID, notification) else stopForeground(false)
    }

    private fun loadAlbumArt(uri: String?): Bitmap? {
        if (uri.isNullOrBlank()) return null
        return try {
            if (uri.startsWith("content://")) {
                contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            } else {
                BitmapFactory.decodeFile(uri)
            }
        } catch (_: Throwable) { null }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Playback", NotificationManager.IMPORTANCE_LOW))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        return START_STICKY
    }

    override fun onDestroy() {
        instance = null
        mediaSession?.release()
        scope.cancel()
        super.onDestroy()
    }
}