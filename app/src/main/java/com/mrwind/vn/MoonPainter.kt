package com.mrwind.vn

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** Mặt trăng dùng chung: pha theo ngày âm (cùng cách tính với widget Neon) và tiến độ đi trong đêm. */
internal object MoonPainter {

    fun lunarDayOf(day: Calendar): Int = LunarCalendar.convertSolarToLunar(
        day.get(Calendar.DAY_OF_MONTH), day.get(Calendar.MONTH) + 1, day.get(Calendar.YEAR)
    ).day

    fun lunarDayNow(): Int = lunarDayOf(trueCalendar(AppTz.local()))

    /** 0 = lúc mặt trời lặn, 1 = lúc mặt trời mọc. Ban ngày trả về 0 hoặc 1 (khi đó không vẽ trăng). */
    fun nightProgress(minute: Int, riseMin: Int, setMin: Int): Float {
        val since = (minute - setMin + 1440) % 1440
        val length = (riseMin - setMin + 1440) % 1440
        if (length == 0) return 0.5f
        if (since <= length) return since.toFloat() / length
        return if (minute < 720) 1f else 0f
    }

    /** Như trên, giờ mọc / lặn tính theo vị trí thời tiết (không tính được thì 6h - 18h). */
    fun nightProgress(context: Context, minute: Int): Float {
        val sun = try {
            val w = AppPrefs.getWeather(context)
            SunTimes.compute(w.latitude, w.longitude, AppTz.weather(context), TrueTime.now())
        } catch (_: Exception) { null }
        return nightProgress(minute, sun?.sunriseMin ?: 360, sun?.sunsetMin ?: 1080)
    }

    /** Đĩa tối mờ + phần sáng đúng pha (mùng 1 = trăng non, 15 = tròn). Quầng sáng do từng widget tự vẽ. */
    fun draw(c: Canvas, cx: Float, cy: Float, r: Float, lunarDay: Int, color: Int, alpha: Float = 1f) {
        val a = alpha.coerceIn(0f, 1f)
        val rgb = color and 0x00FFFFFF
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = rgb or ((40 * a).toInt() shl 24) // phần không sáng
        c.drawCircle(cx, cy, r, p)

        val age = (lunarDay - 1).coerceIn(0, 29) + 0.5f
        val phase = age / 29.53f
        val cosv = cos(2.0 * PI * phase).toFloat()
        val rx = maxOf(r * abs(cosv), 0.01f)
        val path = Path()
        path.arcTo(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 180f, true)
        path.arcTo(RectF(cx - rx, cy - r, cx + rx, cy + r), 90f, if (cosv > 0f) -180f else 180f, false)
        path.close()
        c.save()
        if (phase >= 0.5f) c.scale(-1f, 1f, cx, cy) // cuối tháng: sáng bên trái
        p.color = rgb or ((255 * a).toInt() shl 24)
        c.drawPath(path, p)
        c.restore()
    }
}
