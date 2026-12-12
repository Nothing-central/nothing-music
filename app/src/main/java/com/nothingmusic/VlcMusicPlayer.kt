package com.nothingmusic

import com.nothingmusic.data.Song

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.util.concurrent.Executors

object VlcMusicPlayer {

    private var appContext: Context? = null
    private var libVLC: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _queueLabel = MutableStateFlow("")
    val queueLabel: StateFlow<String> = _queueLabel.asStateFlow()

    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var scheduled: java.util.concurrent.ScheduledFuture<*>? = null

    private var equalizer: MediaPlayer.Equalizer? = null

    enum class RepeatMode { OFF, ALL, ONE }

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _repeat = MutableStateFlow(RepeatMode.OFF)
    val repeat: StateFlow<RepeatMode> = _repeat.asStateFlow()

    private var originalQueue: List<Song> = emptyList()
    private var ended = false

    fun toggleShuffle() {
        val current = currentSong()
        _shuffle.value = !_shuffle.value
        if (current == null) return
        if (_shuffle.value) {
            val rest = _queue.value.toMutableList().apply { removeAt(_currentIndex.value) }
            _queue.value = listOf(current) + rest.shuffled()
            _currentIndex.value = 0
        } else {
            _queue.value = originalQueue
            _currentIndex.value = originalQueue.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        }
    }

    fun cycleRepeat() {
        _repeat.value = RepeatMode.values()[(_repeat.value.ordinal + 1) % 3]
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            libVLC = LibVLC(context, arrayListOf("--network-caching=1500", "--audio-time-stretch"))
            mediaPlayer = MediaPlayer(libVLC).apply {
                // restore EQ
                try {
                    if (com.nothingmusic.data.SettingsStore.eqEnabled(context)) {
                        val eq = MediaPlayer.Equalizer.create()
                        eq.setPreAmp(com.nothingmusic.data.EqSettings.loadPreamp(context))
                        val count = MediaPlayer.Equalizer.getBandCount()
                        for (b in 0 until count) {
                            eq.setAmp(b, com.nothingmusic.data.EqSettings.loadBand(context, b))
                        }
                        equalizer = eq
                        setEqualizer(eq)
                    }
                } catch (_: Throwable) {}
                setEventListener { ev ->
                    when (ev.type) {
                        MediaPlayer.Event.Playing -> _isPlaying.value = true
                        MediaPlayer.Event.Paused -> _isPlaying.value = false
                        MediaPlayer.Event.Stopped -> _isPlaying.value = false
                        MediaPlayer.Event.EndReached -> playNext(true)
                        else -> {}
                    }
                }
            }
            startProgressLoop()
        } catch (t: Throwable) {
            libVLC = null
            mediaPlayer = null
        }
    }

    private fun startProgressLoop() {
        scheduled?.cancel(false)
        scheduled = scheduler.scheduleAtFixedRate({
            try {
                mediaPlayer?.let { mp ->
                    _position.value = mp.time
                    _duration.value = mp.length
                }
            } catch (_: Throwable) {}
        }, 0, 500, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    fun playQueue(context: Context? = null, songs: List<Song>, startIndex: Int = 0, label: String = "") {
        if (songs.isEmpty()) return
        originalQueue = songs
        val start = startIndex.coerceIn(0, songs.size - 1)
        if (_shuffle.value) {
            val rest = songs.toMutableList()
            val first = rest.removeAt(start)
            _queue.value = listOf(first) + rest.shuffled()
            _currentIndex.value = 0
        } else {
            _queue.value = songs
            _currentIndex.value = start
        }
        _queueLabel.value = label
        playCurrent(context)
    }

    fun jumpTo(i: Int) {
        if (i !in _queue.value.indices) return
        _currentIndex.value = i
        playCurrent()
        PlaybackService.instance?.updateNotification()
    }

    fun move(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from !in list.indices || to !in list.indices) return
        val now = _currentIndex.value
        list.add(to, list.removeAt(from))
        _queue.value = list
        _currentIndex.value = when {
            now == from -> to
            now in (from + 1)..to -> now - 1
            now in to until from -> now + 1
            else -> now
        }
        if (!_shuffle.value) originalQueue = list
    }

    fun removeFromQueue(i: Int) {
        val list = _queue.value.toMutableList()
        if (i !in list.indices || list.size == 1) return
        val now = _currentIndex.value
        val song = list.removeAt(i)
        originalQueue = originalQueue - song
        _queue.value = list
        if (i < now) _currentIndex.value = now - 1
        if (i == now) jumpTo(now.coerceAtMost(list.size - 1))
    }

    fun addNext(context: Context, song: Song) {
        val list = _queue.value.toMutableList()
        if (list.isEmpty()) {
            playQueue(context, listOf(song), 0, song.artist)
            return
        }
        list.add(_currentIndex.value + 1, song)
        _queue.value = list
        originalQueue = originalQueue + song
    }

    fun playSong(song: Song) {
        playQueue(null, listOf(song), 0, song.artist)
    }

    fun playSong(context: Context, song: Song) {
        val (queue, label) = com.nothingmusic.data.AutoQueue.buildForSong(context, song)
        val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playQueue(context, queue, idx, label)
    }

    private fun playCurrent(context: Context? = null) {
        val list = _queue.value
        val idx = _currentIndex.value
        if (idx !in list.indices) return
        val song = list[idx]
        val vlc = libVLC ?: return
        val player = mediaPlayer ?: return
        try {
            val ctx = appContext ?: context
            val media = try {
                val cUri = song.contentUri ?: song.uri
                if (cUri.startsWith("content://") && ctx != null) {
                    val afd = ctx.contentResolver.openAssetFileDescriptor(android.net.Uri.parse(cUri), "r")
                    if (afd != null) Media(vlc, afd) else Media(vlc, song.uri)
                } else {
                    Media(vlc, song.uri)
                }
            } catch (_: Throwable) {
                try { Media(vlc, song.uri) } catch (_: Throwable) { Media(vlc, android.net.Uri.parse(song.contentUri ?: song.uri)) }
            }
            media.setHWDecoderEnabled(true, false)
            player.media = media
            media.release()
            if (ctx != null && com.nothingmusic.data.SettingsStore.eqEnabled(ctx)) {
                equalizer?.let { player.setEqualizer(it) }
            } else {
                try { player.setEqualizer(null) } catch (_: Throwable) {}
            }
            ended = false
            player.play()
            _isPlaying.value = true
            context?.let { ctx ->
                try { ctx.startService(android.content.Intent(ctx, PlaybackService::class.java)) } catch (_: Throwable) {}
            }
            PlaybackService.instance?.updateNotification()
        } catch (t: Throwable) { android.util.Log.e("VlcMusicPlayer", "playCurrent failed", t) }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob())

    fun playNext(auto: Boolean = false) {
        val list = _queue.value
        if (list.isEmpty()) return
        if (auto && _repeat.value == RepeatMode.ONE) {
            playCurrent()
            return
        }
        if (auto && _repeat.value == RepeatMode.OFF && _currentIndex.value == list.size - 1) {
            ended = true
            _isPlaying.value = false
            return
        }
        val next = (_currentIndex.value + 1) % list.size
        _currentIndex.value = next
        if (auto) {
            val cf = appContext?.let { com.nothingmusic.data.SettingsStore.crossfadeEnabled(it) } ?: true
            if (cf) {
                mediaPlayer?.volume = 0
                playCurrent()
                // fade in over 2s
                scope.launch {
                    for (i in 0..20) {
                        kotlinx.coroutines.delay(100)
                        mediaPlayer?.volume = (i * 5).coerceAtMost(100)
                    }
                }
            } else {
                playCurrent()
            }
        } else {
            playCurrent()
        }
        PlaybackService.instance?.updateNotification()
    }

    fun playPrevious() {
        val list = _queue.value
        if (list.isEmpty()) return
        val prev = if (_currentIndex.value - 1 < 0) list.size - 1 else _currentIndex.value - 1
        _currentIndex.value = prev
        playCurrent()
        PlaybackService.instance?.updateNotification()
    }

    fun pause() {
        mediaPlayer?.pause()
        _isPlaying.value = false
    }

    fun resume() {
        if (ended) {
            playCurrent()
            return
        }
        mediaPlayer?.play()
        _isPlaying.value = true
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else resume()
    }

    fun stop() {
        mediaPlayer?.stop()
        _isPlaying.value = false
    }

    fun seekTo(ms: Long) {
        mediaPlayer?.let { it.time = ms }
        _position.value = ms
    }

    fun setVolume(vol: Int) {
        mediaPlayer?.volume = vol
    }

    fun currentSong(): Song? {
        val list = _queue.value
        val idx = _currentIndex.value
        return if (idx in list.indices) list[idx] else null
    }

    // EQ
    fun eqPresets(): List<String> {
        val count = MediaPlayer.Equalizer.getPresetCount()
        return (0 until count).map { MediaPlayer.Equalizer.getPresetName(it) }
    }

    fun eqBandCount(): Int = MediaPlayer.Equalizer.getBandCount()

    fun eqBandFrequency(i: Int): Float = MediaPlayer.Equalizer.getBandFrequency(i)

    fun applyPreset(presetIndex: Int) {
        try {
            val eq = MediaPlayer.Equalizer.createFromPreset(presetIndex)
            equalizer = eq
            mediaPlayer?.setEqualizer(eq)
        } catch (_: Throwable) {}
    }

    fun setBandAmp(band: Int, amp: Float) {
        try {
            val eq = equalizer ?: MediaPlayer.Equalizer.create().also { equalizer = it }
            eq.setAmp(band, amp)
            mediaPlayer?.setEqualizer(eq)
        } catch (_: Throwable) {}
    }

    fun setPreAmp(amp: Float) {
        try {
            val eq = equalizer ?: MediaPlayer.Equalizer.create().also { equalizer = it }
            eq.setPreAmp(amp)
            mediaPlayer?.setEqualizer(eq)
        } catch (_: Throwable) {}
    }

    fun getBandAmp(band: Int): Float = equalizer?.getAmp(band) ?: 0f
    fun getPreAmp(): Float = equalizer?.getPreAmp() ?: 0f

    fun refreshEq(context: Context) {
        try {
            if (!com.nothingmusic.data.SettingsStore.eqEnabled(context)) {
                equalizer = null
                mediaPlayer?.setEqualizer(null)
                return
            }
            val eq = MediaPlayer.Equalizer.create()
            eq.setPreAmp(com.nothingmusic.data.EqSettings.loadPreamp(context))
            val count = MediaPlayer.Equalizer.getBandCount()
            for (b in 0 until count) {
                eq.setAmp(b, com.nothingmusic.data.EqSettings.loadBand(context, b))
            }
            equalizer = eq
            mediaPlayer?.setEqualizer(eq)
        } catch (_: Throwable) {}
    }

    fun release() {
        try {
            scheduled?.cancel(false)
            mediaPlayer?.release()
            libVLC?.release()
        } catch (_: Throwable) {}
        mediaPlayer = null
        libVLC = null
    }
}