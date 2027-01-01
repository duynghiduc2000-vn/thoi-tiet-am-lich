package com.mrwind.vn

import android.content.Context

/** Buổi của bầu trời theo giờ mặt trời mọc / lặn tại vị trí thời tiết (cùng cách tính với Sun 1x2). */
internal object SkyTime {

    /** [period]: 0 = sáng, 1 = trưa, 2 = hoàng hôn, 3 = tối. [lampsOn]: đèn lồng / đèn cửa sổ bật. */
    class Sky(val period: Int, val lampsOn: Boolean, val riseMin: Int = 360, val setMin: Int = 1080) {
        /** Đường đi của mặt trời: 0 = vừa mọc, 0.5 = giữa trưa, 1 = lặn. */
        fun sunProgress(minute: Int): Float =
            ((minute - riseMin).toFloat() / (setMin - riseMin).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    fun of(context: Context, minute: Int): Sky {
        val sun = try {
            val w = AppPrefs.getWeather(context)
            SunTimes.compute(w.latitude, w.longitude, AppTz.weather(context), TrueTime.now())
        } catch (_: Exception) { null }
        val rise = sun?.sunriseMin ?: 360   // không tính được thì coi như 6h - 18h
        val set = sun?.sunsetMin ?: 1080
        val period = when {
            minute < rise - 30 || minute >= set + 30 -> 3
            minute >= set - 45 -> 2
            minute < rise + 180 -> 0
            else -> 1
        }
        return Sky(period, minute >= set - 15 || minute < rise, rise, set)
    }
}
