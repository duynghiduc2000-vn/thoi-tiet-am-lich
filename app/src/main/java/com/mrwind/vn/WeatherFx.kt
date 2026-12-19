package com.mrwind.vn

import android.content.Context
import android.os.PowerManager
import android.widget.RemoteViews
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
        val layout = layoutFor(code, hour in 6..17) ?: return
        views.addView(R.id.w_fx, RemoteViews(context.packageName, layout))
    }
}
