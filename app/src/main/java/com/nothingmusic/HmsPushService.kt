package com.nothingmusic

import com.huawei.hms.push.HmsMessageService
import com.huawei.hms.push.RemoteMessage

class HmsPushService : HmsMessageService() {
    override fun onNewToken(token: String) {
        try {
            // send token to backend
        } catch (t: Throwable) {
            // ignore
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        try {
            // handle push notification
        } catch (t: Throwable) {
            // ignore
        }
    }
}
