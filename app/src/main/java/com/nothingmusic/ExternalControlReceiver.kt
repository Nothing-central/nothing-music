package com.nothingmusic

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.nothingmusic.data.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Entry point for other apps signed with the release key.
 * The manifest protects this receiver with the signature-level permission
 * com.nothingmusic.permission.CONTROL.
 */
class ExternalControlReceiver : BroadcastReceiver() {

    companion object {
        const val PERMISSION = "com.nothingmusic.permission.CONTROL"

        const val ACTION_PLAY = "com.nothingmusic.ACTION_PLAY"
        const val ACTION_PAUSE = "com.nothingmusic.ACTION_PAUSE"
        const val ACTION_NEXT = "com.nothingmusic.ACTION_NEXT"
        const val ACTION_SEARCH = "com.nothingmusic.ACTION_SEARCH"

        const val EXTRA_NAME = "name"

        const val EXTRA_COUNT = "count"
        const val EXTRA_RESULTS = "results"
        const val EXTRA_IDS = "ids"

        private const val MAX_RESULTS = 20
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY -> {
                val name = intent.getStringExtra(EXTRA_NAME)
                if (name.isNullOrBlank()) {
                    VlcMusicPlayer.resume()
                } else {
                    playByName(context, name.trim(), goAsync())
                }
            }
            ACTION_PAUSE -> {
                VlcMusicPlayer.pause()
            }
            ACTION_NEXT -> {
                VlcMusicPlayer.playNext()
            }
            ACTION_SEARCH -> {
                searchByName(context, intent.getStringExtra(EXTRA_NAME), goAsync())
            }
        }
    }

    private fun playByName(context: Context, name: String, pending: PendingResult) {
        val appContext = context.applicationContext
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope.launch {
            try {
                val match = findSongs(appContext, name).firstOrNull()
                withContext(Dispatchers.Main) {
                    if (match != null) {
                        VlcMusicPlayer.playSong(appContext, match)
                        pending.setResultCode(Activity.RESULT_OK)
                        pending.setResultExtras(Bundle().apply {
                            putInt(EXTRA_COUNT, 1)
                            putStringArray(EXTRA_RESULTS, arrayOf("${match.title} - ${match.artist}"))
                            putLongArray(EXTRA_IDS, longArrayOf(match.id))
                        })
                    } else {
                        pending.setResultCode(Activity.RESULT_CANCELED)
                        pending.setResultExtras(Bundle().apply { putInt(EXTRA_COUNT, 0) })
                    }
                }
            } catch (_: Throwable) {
                pending.setResultCode(Activity.RESULT_CANCELED)
            } finally {
                pending.finish()
                scope.cancel()
            }
        }
    }

    private fun searchByName(context: Context, name: String?, pending: PendingResult) {
        if (name.isNullOrBlank()) {
            pending.setResultCode(Activity.RESULT_CANCELED)
            pending.setResultExtras(Bundle().apply { putInt(EXTRA_COUNT, 0) })
            pending.finish()
            return
        }
        val appContext = context.applicationContext
        val query = name.trim()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope.launch {
            try {
                val matches = findSongs(appContext, query)
                pending.setResultCode(Activity.RESULT_OK)
                pending.setResultExtras(Bundle().apply {
                    putInt(EXTRA_COUNT, matches.size)
                    putStringArray(EXTRA_RESULTS, matches.map { "${it.title} - ${it.artist}" }.toTypedArray())
                    putLongArray(EXTRA_IDS, matches.map { it.id }.toLongArray())
                })
            } catch (_: Throwable) {
                pending.setResultCode(Activity.RESULT_CANCELED)
            } finally {
                pending.finish()
                scope.cancel()
            }
        }
    }

    private suspend fun findSongs(context: Context, name: String) =
        withContext(Dispatchers.IO) {
            if (!MusicRepository.ready.value) MusicRepository.scan(context)
            MusicRepository.songs.value
                .filter { it.title.contains(name, ignoreCase = true) }
                .sortedBy { it.title.lowercase() }
                .take(MAX_RESULTS)
        }
}
