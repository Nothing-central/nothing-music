package com.nothingmusic

import android.content.Context
import com.huawei.hms.api.ConnectionResult
import com.huawei.hms.api.HuaweiApiAvailability

object HmsUtils {
    fun isHmsAvailable(context: Context): Boolean {
        return try {
            val result = HuaweiApiAvailability.getInstance()
                .isHuaweiMobileServicesAvailable(context)
            result == ConnectionResult.SUCCESS
        } catch (t: Throwable) {
            false
        }
    }
}
