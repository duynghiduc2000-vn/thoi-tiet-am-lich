package com.mrwind.vn

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Giờ mặt trời mọc / lặn tính bằng công thức thiên văn (Almanac for Computers), KHÔNG cần mạng.
 * Sai số vài phút, đủ cho widget. Đầu vào: vĩ độ, kinh độ, ngày và múi giờ của địa điểm.
 * Kết quả là PHÚT trong ngày theo giờ địa phương của địa điểm (0..1439). null = không mọc hoặc không lặn (vùng cực).
 */
object SunTimes {

    class Result(val sunriseMin: Int, val sunsetMin: Int) {
        /** Độ dài ngày, tính bằng phút. */
        val dayLengthMin: Int get() = ((sunsetMin - sunriseMin) + 1440) % 1440
    }

    private const val ZENITH = 90.833 // mặt trời mọc / lặn chuẩn (tính cả khúc xạ khí quyển)

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun mod(x: Double, m: Double): Double = ((x % m) + m) % m

    fun compute(lat: Double, lon: Double, timeZone: TimeZone, nowMillis: Long): Result? {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val offsetHours = timeZone.getOffset(nowMillis) / 3_600_000.0
        val rise = event(lat, lon, dayOfYear, true, offsetHours) ?: return null
        val set = event(lat, lon, dayOfYear, false, offsetHours) ?: return null
        return Result(Math.round(rise * 60).toInt() % 1440, Math.round(set * 60).toInt() % 1440)
    }

    /** Giờ địa phương (số thực, 0..24) của sự kiện mọc (rising = true) hoặc lặn. */
    private fun event(lat: Double, lon: Double, dayOfYear: Int, rising: Boolean, offsetHours: Double): Double? {
        val lngHour = lon / 15.0
        val t = dayOfYear + ((if (rising) 6.0 else 18.0) - lngHour) / 24.0
        val m = 0.9856 * t - 3.289
        val l = mod(m + 1.916 * sin(rad(m)) + 0.020 * sin(rad(2 * m)) + 282.634, 360.0)
        var ra = mod(deg(atan(0.91764 * tan(rad(l)))), 360.0)
        ra += floor(l / 90.0) * 90.0 - floor(ra / 90.0) * 90.0
        ra /= 15.0
        val sinDec = 0.39782 * sin(rad(l))
        val cosDec = cos(asin(sinDec))
        val cosH = (cos(rad(ZENITH)) - sinDec * sin(rad(lat))) / (cosDec * cos(rad(lat)))
        if (cosH > 1.0 || cosH < -1.0) return null
        val h = (if (rising) 360.0 - deg(acos(cosH)) else deg(acos(cosH))) / 15.0
        val localMean = h + ra - 0.06571 * t - 6.622
        val ut = mod(localMean - lngHour, 24.0)
        return mod(ut + offsetHours, 24.0)
    }
}
