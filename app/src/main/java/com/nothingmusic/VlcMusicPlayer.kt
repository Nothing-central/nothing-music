package com.nothingmusic

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.nothingmusic.data.Song
import kotlinx.coroutines.Job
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
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumeOnFocusGain = false
    private var pausedByFocus = false
    private var duckedVolume: Int? = null
    private var baseVolume = 100
    private var fadeJob: Job? = null

    // Keep the current Media and its descriptor alive until the next track loads.
    // Releasing them immediately could close the file while libVLC is still reading it.
    private var currentMedia: Media? = null
    private var currentAfd: android.content.res.AssetFileDescriptor? = null
    private var handlingEnd = false

    private val mainHandler = Handler(Looper.getMainLooper())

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

    private val _autoIds = MutableStateFlow<Set<Long>>(emptySet())
    val autoIds: StateFlow<Set<Long>> = _autoIds.asStateFlow()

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

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob())

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    resumeOnFocusGain = false
                    pausedByFocus = false
                    if (_isPlaying.value) {
                        mediaPlayer?.pause()
                        _isPlaying.value = false
                        PlaybackService.instance?.updateNotification()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (_isPlaying.value) {
                        mediaPlayer?.pause()
                        _isPlaying.value = false
                        pausedByFocus = true
                        resumeOnFocusGain = true
                        PlaybackService.instance?.updateNotification()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    val current = mediaPlayer?.volume ?: baseVolume
                    duckedVolume = current
                    mediaPlayer?.volume = (current / 4).coerceAtLeast(10)
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    duckedVolume?.let {
                        mediaPlayer?.volume = it
                        duckedVolume = null
                    }
                    if (resumeOnFocusGain && pausedByFocus) {
                        pausedByFocus = false
                        resumeOnFocusGain = false
                        if (ended) {
                            playCurrent()
                        } else {
                            mediaPlayer?.play()
                            _isPlaying.value = true
                            PlaybackService.instance?.updateNotification()
                        }
                    }
                }
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val am = audioManager ?: return true
        val granted = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(focusListener, mainHandler)
                    .setWillPauseWhenDucked(false)
                    .build()
                focusRequest = req
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) ==
                    AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Throwable) {
            false
        }
        hasAudioFocus = granted
        return granted
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        try {
            val am = audioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am?.abandonAudioFocus(focusListener)
            }
        } catch (_: Throwable) {
        }
        hasAudioFocus = false
    }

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
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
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
                    // libVLC delivers events on its own thread. Do playback work on main.
                    mainHandler.post {
                        when (ev.type) {
                            MediaPlayer.Event.Playing -> _isPlaying.value = true
                            MediaPlayer.Event.Paused -> _isPlaying.value = false
                            MediaPlayer.Event.Stopped -> {
                                // setMedia() emits Stopped just before the new track starts.
                                if (mediaPlayer?.isPlaying != true) _isPlaying.value = false
                            }
                            MediaPlayer.Event.EndReached -> {
                                if (!handlingEnd) {
                                    handlingEnd = true
                                    playNext(true)
                                }
                            }
                            MediaPlayer.Event.EncounteredError -> {
                                if (!handlingEnd) {
                                    handlingEnd = true
                                    playNext(true)
                                }
                            }
                            else -> {}
                        }
                        PlaybackService.instance?.updateNotification()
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
                    val t = mp.time
                    if (t >= 0) _position.value = t
                    val len = mp.length
                    if (len > 0) _duration.value = len
                }
            } catch (_: Throwable) {}
        }, 0, 500, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    fun playQueue(
        context: Context? = null,
        songs: List<Song>,
        startIndex: Int = 0,
        label: String = "",
        autoIds: Set<Long> = emptySet()
    ) {
        if (songs.isEmpty()) return
        originalQueue = songs
        _autoIds.value = autoIds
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
        _autoIds.value = _autoIds.value - song.id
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
        _autoIds.value = _autoIds.value - song.id
    }

    /** Songs the user picked, without the auto-added tail. Used when saving a playlist. */
    fun selectedSongs(): List<Song> = _queue.value.filter { it.id !in _autoIds.value }

    fun playSong(song: Song) {
        playQueue(null, listOf(song), 0, song.artist)
    }

    fun playSong(context: Context, song: Song) {
        val result = com.nothingmusic.data.AutoQueue.buildForSong(context, song)
        val idx = result.queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playQueue(context, result.queue, idx, result.label, result.autoIds)
    }

    private fun releaseCurrentMedia() {
        try { currentMedia?.release() } catch (_: Throwable) {}
        try { currentAfd?.close() } catch (_: Throwable) {}
        currentMedia = null
        currentAfd = null
    }

    private fun playCurrent(context: Context? = null) {
        val list = _queue.value
        val idx = _currentIndex.value
        if (idx !in list.indices) return
        val song = list[idx]
        val vlc = libVLC ?: return
        val player = mediaPlayer ?: return
        if (!requestAudioFocus()) return
        try {
            val ctx = appContext ?: context
            var afd: android.content.res.AssetFileDescriptor? = null
            val media = try {
                val cUri = song.contentUri ?: song.uri
                if (cUri.startsWith("content://") && ctx != null) {
                    afd = ctx.contentResolver.openAssetFileDescriptor(android.net.Uri.parse(cUri), "r")
                    if (afd != null) Media(vlc, afd) else Media(vlc, song.uri)
                } else {
                    Media(vlc, song.uri)
                }
            } catch (_: Throwable) {
                afd = null
                try { Media(vlc, song.uri) } catch (_: Throwable) {
                    Media(vlc, android.net.Uri.parse(song.contentUri ?: song.uri))
                }
            }
            media.setHWDecoderEnabled(true, false)
            fadeJob?.cancel()
            player.media = media
            // Hold the new media, then drop the previous one.
            val oldMedia = currentMedia
            val oldAfd = currentAfd
            currentMedia = media
            currentAfd = afd
            try { oldMedia?.release() } catch (_: Throwable) {}
            try { oldAfd?.close() } catch (_: Throwable) {}
            if (ctx != null && com.nothingmusic.data.SettingsStore.eqEnabled(ctx)) {
                equalizer?.let { player.setEqualizer(it) }
            } else {
                try { player.setEqualizer(null) } catch (_: Throwable) {}
            }
            ended = false
            handlingEnd = false
            pausedByFocus = false
            resumeOnFocusGain = false
            duckedVolume = null
            player.volume = baseVolume
            player.play()
            _isPlaying.value = true
            context?.let { c ->
                try { c.startService(android.content.Intent(c, PlaybackService::class.java)) } catch (_: Throwable) {}
            }
            PlaybackService.instance?.updateNotification()
        } catch (t: Throwable) {
            android.util.Log.e("VlcMusicPlayer", "playCurrent failed", t)
            handlingEnd = false
        }
    }

    fun playNext(auto: Boolean = false) {
        val list = _queue.value
        if (list.isEmpty()) {
            handlingEnd = false
            return
        }
        if (auto && _repeat.value == RepeatMode.ONE) {
            playCurrent()
            return
        }
        if (auto && _repeat.value == RepeatMode.OFF && _currentIndex.value >= list.size - 1) {
            ended = true
            handlingEnd = false
            _isPlaying.value = false
            PlaybackService.instance?.updateNotification()
            return
        }
        val next = (_currentIndex.value + 1) % list.size
        _currentIndex.value = next
        if (auto) {
            val cf = appContext?.let { com.nothingmusic.data.SettingsStore.crossfadeEnabled(it) } ?: true
            if (cf) {
                fadeJob?.cancel()
                mediaPlayer?.volume = 0
                playCurrent()
                fadeJob = scope.launch {
                    val target = baseVolume
                    for (i in 1..20) {
                        kotlinx.coroutines.delay(100)
                        mediaPlayer?.volume = (target * i / 20).coerceAtMost(target)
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
        pausedByFocus = false
        resumeOnFocusGain = false
        fadeJob?.cancel()
        mediaPlayer?.pause()
        _isPlaying.value = false
    }

    fun resume() {
        if (!requestAudioFocus()) return
        if (ended) {
            playCurrent()
            return
        }
        if (currentMedia == null) return
        mediaPlayer?.play()
        _isPlaying.value = true
        PlaybackService.instance?.updateNotification()
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else resume()
    }

    fun stop() {
        fadeJob?.cancel()
        mediaPlayer?.stop()
        _isPlaying.value = false
        ended = false
        pausedByFocus = false
        resumeOnFocusGain = false
        abandonAudioFocus()
    }

    fun seekTo(ms: Long) {
        mediaPlayer?.let { it.time = ms }
        _position.value = ms
    }

    fun setVolume(vol: Int) {
        baseVolume = vol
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
            fadeJob?.cancel()
            scheduled?.cancel(false)
            abandonAudioFocus()
            mediaPlayer?.release()
            releaseCurrentMedia()
            libVLC?.release()
        } catch (_: Throwable) {}
        mediaPlayer = null
        libVLC = null
    }
}
