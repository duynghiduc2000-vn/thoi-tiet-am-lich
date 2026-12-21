package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.DashPathEffect
import android.graphics.RectF
import android.widget.RemoteViews
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
// Kiểu "Sun 1x2" (1 ô ngang x 2 ô dọc): nền kính chuẩn (bg_w_glass_soft, kéo được độ trong).
// Cung đường đi của mặt trời (vẽ bằng bitmap), giờ mọc / lặn, độ dài ngày. Giờ mọc / lặn tự tính theo
// vĩ độ, kinh độ, ngày và múi giờ của địa điểm thời tiết (xem SunTimes), không cần mạng.
// TOÀN BỘ chữ BOLD và theo MÀU CHỦ ĐỀ. Ban ngày: chấm mặt trời đặc trên cung. Ban đêm: chấm rỗng, mờ ở đầu cung.
// Không hỗ trợ hiệu ứng Fx (xem WidgetStyle.FX_UNSUPPORTED).
// =====================================================================================
object Sun1x2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_sun1x2

    private const val BMP_W = 288
    private const val BMP_H = 176

    private fun hhmm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.SUN_1X2, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)
        val weather = AppPrefs.getWeather(context)
        val tz = AppTz.weather(context)
        val now = TrueTime.now()
        val sun = SunTimes.compute(weather.latitude, weather.longitude, tz, now)

        val cal = Calendar.getInstance(tz).apply { timeInMillis = now }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        views.setTextViewText(R.id.w_sun_title, "Hôm nay")
        views.setTextColor(R.id.w_sun_title, accent)

        if (sun != null) {
            views.setTextViewText(R.id.w_sun_rise, hhmm(sun.sunriseMin))
            views.setTextViewText(R.id.w_sun_set, hhmm(sun.sunsetMin))
            views.setTextViewText(R.id.w_sun_len, "${sun.dayLengthMin / 60}g ${sun.dayLengthMin % 60}p")
        } else {
            views.setTextViewText(R.id.w_sun_rise, "--:--")
            views.setTextViewText(R.id.w_sun_set, "--:--")
            views.setTextViewText(R.id.w_sun_len, "--")
        }
        views.setTextColor(R.id.w_sun_rise, accent)
        views.setTextColor(R.id.w_sun_set, accent)
        views.setTextColor(R.id.w_sun_len_label, accent)
        views.setTextColor(R.id.w_sun_len, accent)
        views.setInt(R.id.w_sun_line, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x66000000)

        views.setImageViewBitmap(R.id.w_sun_arc, arcBitmap(accent, sun, nowMin))
    }

    /** Cung nửa vòng tròn đứt nét + đường chân trời + chấm mặt trời theo giờ hiện tại. */
    private fun arcBitmap(accent: Int, sun: SunTimes.Result?, nowMin: Int): Bitmap {
        val bmp = Bitmap.createBitmap(BMP_W, BMP_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = BMP_W / 2f
        val cy = BMP_H - 22f
        val r = BMP_W / 2f - 26f
        val base = accent and 0x00FFFFFF

        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            color = base or 0x59000000
            pathEffect = DashPathEffect(floatArrayOf(10f, 16f), 0f)
        }
        val path = Path().apply { addArc(RectF(cx - r, cy - r, cx + r, cy + r), 180f, 180f) }
        c.drawPath(path, arc)

        val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            color = base or 0x99000000.toInt()
        }
        c.drawLine(cx - r - 14f, cy, cx + r + 14f, cy, ground)

        // Vị trí chấm: f = 0 (lúc mọc) .. 1 (lúc lặn). Ngoài khoảng đó là ban đêm.
        val rise = sun?.sunriseMin
        val set = sun?.sunsetMin
        val isDay = rise != null && set != null && rise < set && nowMin in rise..set
        val f = when {
            rise == null || set == null -> 0.5f
            isDay -> (nowMin - rise).toFloat() / (set - rise).toFloat()
            nowMin < rise -> 0f
            else -> 1f
        }
        val ang = Math.PI * f
        val px = (cx - r * cos(ang)).toFloat()
        val py = (cy - r * sin(ang)).toFloat()

        if (sun == null) return bmp
        if (isDay) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = base or 0x40000000 }
            c.drawCircle(px, py, 25f, glow)
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            c.drawCircle(px, py, 15f, dot)
        } else {
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5f
                color = base or 0x99000000.toInt()
            }
            c.drawCircle(px, py, 13f, ring)
        }
        return bmp
    }
}
