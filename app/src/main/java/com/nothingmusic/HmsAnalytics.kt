package com.nothingmusic

import android.content.Context
import android.os.Bundle
import com.huawei.hms.analytics.HiAnalytics

object HmsAnalytics {
    fun trackSongPlayed(context: Context, title: String, artist: String) {
        if (!HmsUtils.isHmsAvailable(context)) return
        try {
            val bundle = Bundle().apply {
                putString("song_title", title)
                putString("artist", artist)
            }
            HiAnalytics.getInstance(context).onEvent("song_played", bundle)
        } catch (t: Throwable) {
            // ignore
        }
    }

    fun trackSongPaused(context: Context, title: String) {
        if (!HmsUtils.isHmsAvailable(context)) return
        try {
            val bundle = Bundle().apply {
                putString("song_title", title)
            }
            HiAnalytics.getInstance(context).onEvent("song_paused", bundle)
        } catch (t: Throwable) {
            // ignore
        }
    }

    fun trackSongSkipped(context: Context, title: String) {
        if (!HmsUtils.isHmsAvailable(context)) return
        try {
            val bundle = Bundle().apply {
                putString("song_title", title)
            }
            HiAnalytics.getInstance(context).onEvent("song_skipped", bundle)
        } catch (t: Throwable) {
            // ignore
        }
    }
}
