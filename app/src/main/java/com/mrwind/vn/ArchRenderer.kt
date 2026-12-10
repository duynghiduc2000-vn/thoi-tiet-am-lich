package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Ô vòm" (khung 4x3): ba ô cửa vòm = ba thời điểm trong ngày (Sáng · Trưa · Chiều). Ô của buổi ĐANG DIỄN RA
// viền màu chủ đề, sáng rõ, vẽ đúng bầu trời hiện tại kèm thời tiết lúc đó; hai ô còn lại mờ đi (cảnh mẫu của buổi đó).
//   - Ảnh các ô dùng lại WindowScene của kiểu "Cửa sổ" (cùng cảnh trời theo giờ + thời tiết), chỉ bỏ thanh chia ô.
//   - Nhãn dưới ô đang diễn ra: "Trưa · bây giờ" (đậm, màu chủ đề). Ban đêm: 18h-24h ô thứ 3 thành "Tối",
//     0h-4h ô thứ 1 thành "Khuya" => luôn có đúng một ô sáng và cảnh trong ô là trời thật lúc này.
//   - Hàng dưới: giờ SERIF ĐẬM (dấu hai chấm màu chủ đề) bên trái; âm lịch · can chi, icon + nhiệt độ + cao/thấp bên phải.
//   - Nền thẻ = kính (bg_w_arch_card) + loang màu chủ đề (w_arch_tint). Trong suốt thì chỉ bỏ nền, ba ô cửa vẫn giữ.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot + mã thời tiết đã lưu trong app.
// =====================================================================================
object ArchRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_arch

    /** Chiều cao ảnh mỗi ô (px, rộng 324): tỉ lệ rộng : cao ≈ 0,85 giống mẫu. */
    private const val SCENE_H = 380

    /** Phút của cảnh mẫu cho ô KHÔNG phải "bây giờ": Sáng 6h12 (mặt trời vừa lên), Trưa 12h, Chiều 17h36 (sắp hoàng hôn). */
    private val SAMPLE_MINUTES = intArrayOf(6 * 60 + 12, 12 * 60, 17 * 60 + 36)

    /** Độ rõ của ô không phải "bây giờ" (1 = rõ hẳn). */
    private const val DIM_ALPHA = 0.5f

    private const val PRIMARY_LIGHT = 0xFFF6F0E2.toInt()
    private const val SECONDARY_LIGHT = 0xFFB8B0A0.toInt()
    private const val PRIMARY_DARK = 0xFF1C1B1F.toInt()
    private const val SECONDARY_DARK = 0xFF4B4A52.toInt()

    private val SCENE_IDS = intArrayOf(R.id.w_arch_1, R.id.w_arch_2, R.id.w_arch_3)
    private val LABEL_IDS = intArrayOf(R.id.w_arch_l1, R.id.w_arch_l2, R.id.w_arch_l3)
    private val DEFAULT_LABELS = arrayOf("Sáng", "Trưa", "Chiều")

    /** Buổi hiện tại -> (ô nào sáng: 0 / 1 / 2, tên buổi). */
    private fun periodOf(hour: Int): Pair<Int, String> = when {
        hour < 4 -> 0 to "Khuya"
        hour < 11 -> 0 to "Sáng"
        hour < 14 -> 1 to "Trưa"
        hour < 18 -> 2 to "Chiều"
        else -> 2 to "Tối"
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.ARCH, R.drawable.bg_w_arch_card)

        // Loang màu chủ đề chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.ARCH)
        views.setViewVisibility(R.id.w_arch_tint, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_arch_tint, "setColorFilter", accent)

        // Chữ tối chỉ khi người dùng đã bật lúc Trong suốt (giống các kiểu khác)
        val darkText = WidgetBgPrefs.isToneTouched(context, WidgetStyle.ARCH) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.ARCH)
        val primary = if (darkText) PRIMARY_DARK else PRIMARY_LIGHT
        val secondary = if (darkText) SECONDARY_DARK else SECONDARY_LIGHT

        // ---- Ba ô cửa vòm ----
        val now = Calendar.getInstance()
        val nowMinute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val weatherCode = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val (active, period) = periodOf(now.get(Calendar.HOUR_OF_DAY))
        val dimFrame = if (darkText) 0x66000000 else 0x66FFFFFF
        for (i in 0..2) {
            val isActive = i == active
            val bmp = WindowScene.render(
                accent = accent,
                minuteOfDay = if (isActive) nowMinute else SAMPLE_MINUTES[i], // ô sáng = trời thật lúc này
                weatherCode = weatherCode,
                height = SCENE_H,
                bars = false,
                frameColor = if (isActive) accent else dimFrame,
                frameWidth = if (isActive) 8f else 3f,
                alpha = if (isActive) 1f else DIM_ALPHA
            )
            views.setImageViewBitmap(SCENE_IDS[i], bmp)

            // Nhãn: ô sáng "Trưa · bây giờ" đậm màu chủ đề, ô mờ chỉ tên buổi (màu phụ)
            val text = if (isActive) "$period · bây giờ" else DEFAULT_LABELS[i]
            val label = SpannableString(text)
            if (isActive) label.setSpan(StyleSpan(Typeface.BOLD), 0, text.length, 0)
            views.setTextViewText(LABEL_IDS[i], label)
            views.setTextColor(LABEL_IDS[i], if (isActive) accent else secondary)
        }

        // ---- Hàng trên: vị trí (trái) + ngày dương (phải) ----
        views.setInt(R.id.w_arch_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, d.location.uppercase())
        views.setTextColor(R.id.w_loc, accent)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth}/${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)

        // ---- Hàng dưới: giờ serif đậm (TextClock tự chạy), dấu hai chấm màu chủ đề ----
        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_clock_min, primary)
        views.setTextColor(R.id.w_colon, accent)

        // Âm lịch · can chi (màu chủ đề)
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)

        // Thời tiết: icon vector nhuộm màu chủ đề nếu nhận ra, không thì emoji (đặt rõ cả hai chiều hiện / ẩn)
        val kind = WeatherRenderer.kindOf(d.emoji)
        if (kind != null) {
            views.setImageViewResource(R.id.w_arch_wicon, WeatherRenderer.drawableOf(kind))
            views.setInt(R.id.w_arch_wicon, "setColorFilter", accent)
            views.setViewVisibility(R.id.w_arch_wicon, View.VISIBLE)
            views.setViewVisibility(R.id.w_emoji, View.GONE)
        } else {
            views.setTextViewText(R.id.w_emoji, d.emoji)
            views.setViewVisibility(R.id.w_emoji, View.VISIBLE)
            views.setViewVisibility(R.id.w_arch_wicon, View.GONE)
        }
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(
            R.id.w_hilo,
            "${d.maxTemp.replace("°", "").ifBlank { "--" }}/${d.minTemp.replace("°", "").ifBlank { "--" }}"
        )
        views.setTextColor(R.id.w_hilo, secondary)
    }
}

/**
 * Widget kiểu "Ô vòm": như WindowWidget, tự làm mới mỗi ~10 phút (ô đang sáng và cảnh trời đổi theo giờ, nhanh hơn mức
 * 30 phút của updatePeriodMillis). Báo thức KHÔNG chính xác (không cần thêm quyền, không tốn pin); hết widget thì tự hủy.
 */
class ArchWidget : StyleWidgetProvider(WidgetStyle.ARCH) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_ARCH_TICK"
        private const val TICK_MS = 10 * 60 * 1000L

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, ArchWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7140, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.set(AlarmManager.RTC, System.currentTimeMillis() + TICK_MS, tickIntent(context))
            } catch (_: Exception) {
            }
        }

        private fun cancelTick(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.cancel(tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelTick(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        scheduleNext(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ArchWidget::class.java))
            if (ids.isEmpty()) {
                cancelTick(context)
            } else {
                onUpdate(context, manager, ids) // vẽ lại + hẹn lần kế tiếp
            }
        } else {
            super.onReceive(context, intent)
        }
    }
}
