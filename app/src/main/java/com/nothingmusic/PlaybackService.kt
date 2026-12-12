package com.nothingmusic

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
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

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
                override fun onPlay() {
                    VlcMusicPlayer.resume()
                }

                override fun onPause() {
                    VlcMusicPlayer.pause()
                }

                override fun onSkipToNext() {
                    VlcMusicPlayer.playNext()
                }

                override fun onSkipToPrevious() {
                    VlcMusicPlayer.playPrevious()
                }

                override fun onStop() {
                    VlcMusicPlayer.stop()
                }

                override fun onSeekTo(pos: Long) {
                    VlcMusicPlayer.seekTo(pos)
                    updatePlaybackState(VlcMusicPlayer.isPlaying.value, pos)
                }
            })
            isActive = true
        }
        observeState()
    }

    private fun observeState() {
        scope.launch { VlcMusicPlayer.isPlaying.collectLatest { updateNotification() } }
        scope.launch { VlcMusicPlayer.queue.collectLatest { updateNotification() } }
        scope.launch { VlcMusicPlayer.currentIndex.collectLatest { updateNotification() } }
        scope.launch { VlcMusicPlayer.duration.collectLatest { updateNotification() } }
        scope.launch {
            var last = 0L
            VlcMusicPlayer.position.collect { pos ->
                // resync the slider after a seek made inside the app
                if (abs(pos - last) > 1500) updatePlaybackState(VlcMusicPlayer.isPlaying.value)
                last = pos
            }
        }
    }

    private fun updatePlaybackState(playing: Boolean, position: Long = VlcMusicPlayer.position.value) {
        val state = if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(state, position, if (playing) 1f else 0f)
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                            PlaybackStateCompat.ACTION_STOP or PlaybackStateCompat.ACTION_SEEK_TO
                )
                .build()
        )
    }

    fun updateNotification() {
        val song = VlcMusicPlayer.currentSong() ?: return
        val playing = VlcMusicPlayer.isPlaying.value
        val art = loadAlbumArt(song.artKey)

        mediaSession?.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, VlcMusicPlayer.duration.value)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art)
                .build()
        )
        updatePlaybackState(playing)

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setSubText(getString(R.string.app_name))
            .setContentIntent(openApp)
            .setSmallIcon(R.drawable.ic_tab_tracks)
            .setLargeIcon(art)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                android.R.drawable.ic_media_previous,
                "Prev",
                button(PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS)
            )
            .addAction(
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (playing) "Pause" else "Play",
                button(if (playing) PlaybackStateCompat.ACTION_PAUSE else PlaybackStateCompat.ACTION_PLAY)
            )
            .addAction(android.R.drawable.ic_media_next, "Next", button(PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
            .setStyle(MediaStyle().setMediaSession(mediaSession?.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .setOngoing(playing)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, notification)
        MusicWidgetProvider.updateAll(this)
        if (playing) startForeground(NOTIF_ID, notification) else stopForeground(false)
    }

    private fun button(action: Long) = MediaButtonReceiver.buildMediaButtonPendingIntent(this, action)

    private fun loadAlbumArt(uri: String?): Bitmap? =
        uri?.let { ArtLoader.load(this, it, 512) }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Playback",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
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
