package com.mrwind.vn

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Phần DÙNG CHUNG cho mọi kiểu widget, tách ra từ WeatherLunarWidget cũ (widget Mr.Wind đã bị xóa).
 * Giữ nguyên tên hàm updateAllWidgets nên các chỗ gọi cũ chỉ đổi tên lớp.
 */
object WidgetHub {

    const val ACTION_REFRESH_WEATHER = "com.mrwind.vn.ACTION_REFRESH_WEATHER"
    private const val TARGET_CLOCK_PACKAGE = "com.android.deskclock"

    /** Cập nhật mọi widget đang có trên màn hình. */
    fun updateAllWidgets(context: Context) {
        WidgetStyles.updateAllFixedStyles(context)
    }

    /** Intent mở app đồng hồ của máy khi bấm vào giờ trên widget. */
    internal fun buildClockLaunchIntent(context: Context): Intent {
        val pm = context.packageManager
        val pkgs = listOf(
            TARGET_CLOCK_PACKAGE,
            "com.google.android.deskclock",
            "com.miui.clock",
            "com.sec.android.app.clockpackage",
            "com.coloros.alarmclock",
            "com.oneplus.deskclock",
            "com.vivo.clock",
            "com.android.BBKClock", // Đồng hồ của vivo / iQOO (Funtouch OS, OriginOS)
            "com.huawei.deskclock"
        )
        for (pkg in pkgs) {
            pm.getLaunchIntentForPackage(pkg)?.let {
                return it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/** Nhận lệnh "làm mới thời tiết" khi bấm vào khối thời tiết trên widget (trước đây do WeatherLunarWidget nhận). */
class WeatherRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetHub.ACTION_REFRESH_WEATHER) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WeatherService.syncWeather(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
