package com.nothingmusic

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SleepTimer {
    private val _remainingMs = MutableStateFlow(0L)
    val remainingMs: StateFlow<Long> = _remainingMs.asStateFlow()

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private var job: Job? = null

    fun start(minutes: Int) {
        cancel()
        _active.value = true
        _remainingMs.value = minutes * 60_000L
        job = CoroutineScope(Dispatchers.Main).launch {
            while (_remainingMs.value > 0) {
                delay(1000)
                _remainingMs.value = (_remainingMs.value - 1000).coerceAtLeast(0)
            }
            VlcMusicPlayer.pause()
            _active.value = false
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _active.value = false
        _remainingMs.value = 0
    }
}