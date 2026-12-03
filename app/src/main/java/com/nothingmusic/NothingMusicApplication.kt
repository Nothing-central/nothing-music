package com.nothingmusic

import android.app.Application

class NothingMusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            if (HmsUtils.isHmsAvailable(this)) {
                // HMS available; push/analytics handled by their services
            }
        } catch (t: Throwable) {
            // ignore
        }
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
