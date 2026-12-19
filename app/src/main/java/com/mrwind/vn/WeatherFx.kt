package com.mrwind.vn

import android.content.Context
import android.os.PowerManager
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import java.util.TimeZone

/**
 * Hiệu ứng thời tiết động cho widget (mưa, mưa phùn, dông, tuyết, sương mù, mây, nắng, sao).
 *
 * Widget Android không vẽ hoạt ảnh tùy ý được, nên mỗi hiệu ứng là một ViewFlipper xoay vòng 8-24 khung hình vector
 * (res/drawable/fx_*.xml, tạo bởi tools/gen_fx.py), chạy ngay trong launcher. Khung hình dùng centerCrop nên tự co giãn
 * theo cỡ widget. Cách dùng: trong layout có FrameLayout id w_fx; bind() gọi WeatherFx.attach(context, views).
 */
object WeatherFx {
    private const val PREFS = "weather_fx"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        try { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false) } catch (_: Exception) { false }

    fun setEnabled(context: Context, enabled: Boolean) {
        try { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply() } catch (_: Exception) {}
    }

    /** Mã thời tiết WMO (Open-Meteo) + ban ngày/đêm -> layout hiệu ứng; null = không có hiệu ứng. */
    @LayoutRes
    fun layoutFor(code: Int, isDay: Boolean): Int? = when (code) {
        0, 1 -> if (isDay) R.layout.widget_fx_sun else R.layout.widget_fx_stars
        2, 3 -> R.layout.widget_fx_cloud
        45, 48 -> R.layout.widget_fx_fog
        51, 53, 55, 56, 57 -> R.layout.widget_fx_drizzle
        61, 63, 65, 66, 67, 80, 81, 82 -> R.layout.widget_fx_rain
        71, 73, 75, 77, 85, 86 -> R.layout.widget_fx_snow
        95, 96, 99 -> R.layout.widget_fx_storm
        else -> null
    }

    /** Gắn (hoặc gỡ) hiệu ứng vào container w_fx của layout. Layout không có w_fx thì RemoteViews tự bỏ qua. */
    fun attach(context: Context, views: RemoteViews) {
        views.removeAllViews(R.id.w_fx)
        if (!isEnabled(context)) return
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isPowerSaveMode == true) return // tiết kiệm pin: không chạy hoạt ảnh
        } catch (_: Exception) {}
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { return }
        val hour = java.util.Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(java.util.Calendar.HOUR_OF_DAY)
        val isDay = hour in 6..17
        // Ban đêm trời quang / ít mây (mã 0, 1, 2): sao + trăng theo ngày âm nằm dưới, mây (mã 2) phủ lên trên.
        // Nhiều mây (mã 3) thì chỉ có mây.
        if (!isDay && code in 0..2) {
            views.addView(R.id.w_fx, RemoteViews(context.packageName, R.layout.widget_fx_stars))
            val moonRes = moonDrawableForToday()
            if (moonRes != null) {
                views.addView(R.id.w_fx, RemoteViews(context.packageName, R.layout.widget_fx_moonglow)) // vầng sáng nhịp thở, nằm dưới trăng
                val moon = RemoteViews(context.packageName, R.layout.widget_fx_moon)
                moon.setImageViewResource(R.id.fx_moon, moonRes)
                views.addView(R.id.w_fx, moon)
            }
            if (code == 2) views.addView(R.id.w_fx, RemoteViews(context.packageName, R.layout.widget_fx_cloud))
            return
        }
        val layout = layoutFor(code, isDay) ?: return
        views.addView(R.id.w_fx, RemoteViews(context.packageName, layout))
    }

    /** Hình trăng theo ngày âm hôm nay (1..30); lỗi thì trả null để widget vẫn chỉ có sao. */
    @DrawableRes
    private fun moonDrawableForToday(): Int? = try {
        val day = LunarCalendar.todayLunar().day.coerceIn(1, 30)
        MOON_BY_LUNAR_DAY[day - 1]
    } catch (_: Exception) { null }

    private val MOON_BY_LUNAR_DAY = intArrayOf(
        R.drawable.fx_moon_1, R.drawable.fx_moon_2, R.drawable.fx_moon_3, R.drawable.fx_moon_4, R.drawable.fx_moon_5,
        R.drawable.fx_moon_6, R.drawable.fx_moon_7, R.drawable.fx_moon_8, R.drawable.fx_moon_9, R.drawable.fx_moon_10,
        R.drawable.fx_moon_11, R.drawable.fx_moon_12, R.drawable.fx_moon_13, R.drawable.fx_moon_14, R.drawable.fx_moon_15,
        R.drawable.fx_moon_16, R.drawable.fx_moon_17, R.drawable.fx_moon_18, R.drawable.fx_moon_19, R.drawable.fx_moon_20,
        R.drawable.fx_moon_21, R.drawable.fx_moon_22, R.drawable.fx_moon_23, R.drawable.fx_moon_24, R.drawable.fx_moon_25,
        R.drawable.fx_moon_26, R.drawable.fx_moon_27, R.drawable.fx_moon_28, R.drawable.fx_moon_29, R.drawable.fx_moon_30
    )
}
