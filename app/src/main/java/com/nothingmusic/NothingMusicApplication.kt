package com.nothingmusic

import android.app.Application

class NothingMusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            VlcMusicPlayer.init(this)
        } catch (t: Throwable) {
            // ignore
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        VlcMusicPlayer.release()
    }
}
