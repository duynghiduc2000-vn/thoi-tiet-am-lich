package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

/**
 * Kiểu "HTC lật" (4x3): hai thẻ GIỜ | PHÚT nổi khối kiểu đồng hồ HTC cũ, nửa trên tự lật xuống đúng lúc đổi phút / giờ.
 *
 * CÁCH LẬT (không vẽ bitmap, không dùng dịch vụ nền):
 *  - Mỗi thẻ có 4 ViewFlipper: newtop (số MỚI nửa trên), flaptop (cánh gập: số CŨ nửa trên), oldbot (số CŨ nửa dưới),
 *    botflap (cánh mở: số MỚI nửa dưới). Tất cả là TextClock nên số hiển thị luôn lấy từ đồng hồ hệ thống.
 *  - "Số cũ" = TextClock đặt múi giờ lệch -1 phút (setTimeZone "GMT+6:59" nếu máy đang GMT+7), nên luôn là giờ trước đó, không bao giờ sai.
 *  - Đúng giây 00 của mỗi phút, báo thức chính xác (HtcFlipWidget) gửi MỘT cập nhật nhỏ (partiallyUpdateAppWidget) đổi thẻ
 *    hiển thị của các ViewFlipper => launcher tự chạy anim htc_flip_fold rồi htc_flip_unfold. Đổi thẻ cũng ép TextClock vẽ lại
 *    ngay nên số mới hiện đúng khoảnh khắc lật, không trễ tới 1 giây như TextClock tự cập nhật.
 *  - Báo thức trễ quá MAX_LATE_MS (máy ngủ, bị hoãn...) thì BỎ hiệu ứng, số vẫn đúng vì TextClock tự cập nhật.
 *  - Thẻ giờ chỉ lật khi phút = 00.
 *  - Sau khi gập xong (~450ms) một cập nhật nhỏ nữa đưa cánh gập về thẻ trống (buildRest), không dựa vào fillAfter.
 *
 * Báo thức dùng setExactAndAllowWhileIdle (loại RTC, không đánh thức máy) khi app được cấp quyền "Báo thức & lời nhắc",
 * không có quyền thì rơi về báo thức không chính xác: số vẫn đúng nhưng hiệu ứng lật hay bị bỏ vì trễ.
 */
object HtcFlipRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_htc_flip

    private const val CREAM = 0xFFF6F0E2.toInt()
    private const val CREAM_SOFT = 0xFFD3CCBC.toInt()
    private const val DARK = 0xFF1C1B1F.toInt()
    private const val DARK_SOFT = 0xFF4B4A52.toInt()

    private val TINT_IDS = intArrayOf(R.id.w_htc_tint_1, R.id.w_htc_tint_2, R.id.w_htc_tint_3, R.id.w_htc_tint_4)

    /** TextClock "số cũ" (nhận múi giờ lệch -1 phút): 4 cái mỗi thẻ. */
    private val OLD_CLOCK_IDS = intArrayOf(
        R.id.w_htc_h_o1, R.id.w_htc_h_o2, R.id.w_htc_h_o3, R.id.w_htc_h_o4,
        R.id.w_htc_m_o1, R.id.w_htc_m_o2, R.id.w_htc_m_o3, R.id.w_htc_m_o4
    )

    private class CardIds(val key: String, val newTop: Int, val flapTop: Int, val oldBot: Int, val botFlap: Int)

    private val HOUR = CardIds("h", R.id.w_htc_h_newtop, R.id.w_htc_h_flaptop, R.id.w_htc_h_oldbot, R.id.w_htc_h_botflap)
    private val MINUTE = CardIds("m", R.id.w_htc_m_newtop, R.id.w_htc_m_flaptop, R.id.w_htc_m_oldbot, R.id.w_htc_m_botflap)

    private const val STATE_PREFS = "htc_flip_state"

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val style = WidgetStyle.HTC_FLIP
        val accent = AppPrefs.getAccentColor(context)
        // Nền / Trong suốt chỉ áp dụng cho TẤM KÍNH phía dưới (nền duy nhất của widget). Đặt rõ cả hai chiều vì launcher giữ view cũ.
        if (WidgetBgPrefs.isTransparent(context, style)) {
            views.setInt(R.id.w_htc_panel, "setBackgroundColor", Color.TRANSPARENT)
        } else {
            views.setInt(R.id.w_htc_panel, "setBackgroundResource", R.drawable.bg_w_htc_card)
        }

        // Chữ Sáng / Tối: chỉ tối khi người dùng đã bật công tắc và đang Trong suốt (đặt rõ cả hai chiều vì launcher giữ view cũ)
        val dark = WidgetBgPrefs.isToneTouched(context, style) &&
            WidgetBgPrefs.isTransparent(context, style) && WidgetBgPrefs.isDarkText(context, style)
        val primary = if (dark) DARK else CREAM
        val secondary = if (dark) DARK_SOFT else CREAM_SOFT

        // Loang màu chủ đề trên 4 chip
        for (id in TINT_IDS) views.setInt(id, "setColorFilter", accent)

        // Chip dương lịch / âm lịch (cột trái)
        views.setTextViewText(R.id.w_htc_solar, d.solarShort)
        views.setTextColor(R.id.w_htc_solar, primary)
        views.setTextColor(R.id.w_htc_lbl_solar, secondary)
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_htc_lunar, "${d.lunarDay}/${d.lunarMonth}$lunarYear")
        views.setTextColor(R.id.w_htc_lunar, primary)
        views.setTextColor(R.id.w_htc_lbl_lunar, secondary)

        // Chip nhiệt độ / vị trí (cột phải): số nhiệt độ và địa điểm dùng màu chủ đề của app
        views.setTextViewText(R.id.w_htc_temp, d.temp)
        views.setTextColor(R.id.w_htc_temp, accent)
        views.setTextViewText(R.id.w_htc_desc, d.desc)
        views.setTextColor(R.id.w_htc_desc, primary)
        views.setTextViewText(R.id.w_htc_hilo, "↓${d.minTemp.ifBlank { "--" }} ↑${d.maxTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_htc_hilo, secondary)
        views.setTextViewText(R.id.w_htc_loc, d.location)
        views.setTextColor(R.id.w_htc_loc, accent)
        views.setTextColor(R.id.w_htc_lbl_loc, secondary)

        // Icon thời tiết lớn ở giữa
        views.setImageViewResource(R.id.w_htc_icon, iconFor(d.emoji, isDaytime()))

        // Số cũ: múi giờ lệch -1 phút (cập nhật lại mỗi phút trong buildFlip, nên đổi múi giờ / giờ mùa hè vẫn đúng)
        val zone = oldClockZoneId()
        for (id in OLD_CLOCK_IDS) views.setString(id, "setTimeZone", zone)

        // Trạng thái nghỉ: cánh gập trống (đặt rõ vì launcher giữ view cũ)
        views.setDisplayedChild(HOUR.flapTop, 0)
        views.setDisplayedChild(MINUTE.flapTop, 0)

        HtcFlipWidget.scheduleNext(context)
    }

    /**
     * Cập nhật NHỎ cho đúng giây 00: chỉ chứa lệnh đổi thẻ của các ViewFlipper (khớp layout widget_htc_flip).
     * [hourChanged] = true khi vừa sang giờ mới (phút 00) thì thẻ giờ cũng lật.
     */
    internal fun buildFlip(context: Context, hourChanged: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, layoutRes)
        val zone = oldClockZoneId()
        for (id in OLD_CLOCK_IDS) v.setString(id, "setTimeZone", zone)
        if (hourChanged) flipCard(context, v, HOUR)
        flipCard(context, v, MINUTE)
        return v
    }

    /**
     * Dọn SAU khi lật: đưa cánh gập (số cũ nửa trên) về thẻ trống. Không dựa vào fillAfter của anim vì nhiều launcher
     * không giữ trạng thái cuối của anim => hết anim cánh gập bật lại kích thước đầy đủ và đè số cũ lên số mới (lỗi "38" nửa 3 nửa 8).
     */
    internal fun buildRest(context: Context, hourChanged: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, layoutRes)
        if (hourChanged) v.setDisplayedChild(HOUR.flapTop, 0)
        v.setDisplayedChild(MINUTE.flapTop, 0)
        return v
    }

    private fun flipCard(context: Context, v: RemoteViews, c: CardIds) {
        val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        // Luân phiên 0 / 1 để mỗi lần lật luôn là một thẻ KHÁC thẻ đang hiện (đảm bảo anim chạy và TextClock được làm tươi)
        val idx = (prefs.getInt(c.key, 0) + 1) % 2
        prefs.edit().putInt(c.key, idx).apply()
        v.setDisplayedChild(c.oldBot, idx)      // số cũ nửa dưới hiện ra (đang nằm dưới cánh mở)
        v.setDisplayedChild(c.newTop, idx)      // số mới nửa trên (làm tươi ngay)
        v.setDisplayedChild(c.botFlap, idx)     // cánh mở: bắt đầu ở trạng thái đóng, mở sau khi nửa trên gập xong
        v.setDisplayedChild(c.flapTop, 1 + idx) // cánh gập: nửa trên số cũ gập xuống (thẻ 0 là thẻ trống)
    }

    /** Id múi giờ của máy nhưng lệch -1 phút, vd máy GMT+7 -> "GMT+6:59". TextClock hiển thị giờ của phút TRƯỚC. */
    private fun oldClockZoneId(): String {
        val offsetMin = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000 - 1
        val sign = if (offsetMin < 0) "-" else "+"
        val a = abs(offsetMin)
        return "GMT$sign${a / 60}:${(a % 60).toString().padStart(2, '0')}"
    }

    private fun isDaytime(): Boolean =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.HOUR_OF_DAY) in 6..17

    /** Emoji thời tiết của WidgetSnapshot -> icon HTC vẽ riêng (ic_htc_*). Ban đêm: trời quang / ít mây hiện trăng. */
    @DrawableRes
    internal fun iconFor(emoji: String, daytime: Boolean): Int = when {
        emoji.contains("⛈") || emoji.contains("🌩") || emoji.contains("⚡") -> R.drawable.ic_htc_thunder
        emoji.contains("🌦") -> R.drawable.ic_htc_drizzle
        emoji.contains("🌧") || emoji.contains("☔") -> R.drawable.ic_htc_rain
        emoji.contains("❄") || emoji.contains("🌨") -> R.drawable.ic_htc_snow
        emoji.contains("🌫") -> R.drawable.ic_htc_fog
        emoji.contains("⛅") || emoji.contains("🌤") || emoji.contains("🌥") ->
            if (daytime) R.drawable.ic_htc_partly else R.drawable.ic_htc_moon_cloud
        emoji.contains("☁") -> R.drawable.ic_htc_cloud
        emoji.contains("🌙") -> R.drawable.ic_htc_moon
        emoji.contains("☀") || emoji.contains("🌞") -> if (daytime) R.drawable.ic_htc_sun else R.drawable.ic_htc_moon
        else -> R.drawable.ic_htc_cloud
    }
}

/**
 * Provider của widget "HTC lật": ngoài cập nhật như các kiểu khác còn hẹn báo thức vào ĐÚNG giây 00 của mỗi phút
 * để lật thẻ (xem HtcFlipRenderer). Hết widget thì hủy báo thức.
 */
class HtcFlipWidget : StyleWidgetProvider(WidgetStyle.HTC_FLIP) {

    companion object {
        private const val ACTION_FLIP = "com.mrwind.vn.ACTION_HTC_FLIP_TICK"
        private const val EXTRA_BOUNDARY = "boundary"
        private const val REQUEST_CODE = 7140

        /** Báo thức đặt chậm hơn mốc phút một chút để chắc chắn đồng hồ hệ thống đã sang phút mới. */
        private const val ALARM_DELAY_MS = 120L

        /** Trễ quá ngưỡng này (so với mốc phút) thì bỏ hiệu ứng lật để không lật lệch giờ. */
        private const val MAX_LATE_MS = 2500L

        /** Sau chừng này (ms) thì dọn cánh gập: anim gập dài 240ms + dư cho launcher chậm. */
        private const val REST_DELAY_MS = 450L

        private fun tickIntent(context: Context, boundary: Long): PendingIntent {
            val intent = Intent(context, HtcFlipWidget::class.java).apply {
                action = ACTION_FLIP
                putExtra(EXTRA_BOUNDARY, boundary)
            }
            return PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun widgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, HtcFlipWidget::class.java))

        private fun cancelTick(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.cancel(tickIntent(context, 0L))
            } catch (_: Exception) {
            }
        }

        /** Hẹn lần lật kế tiếp (đầu phút sau). Gọi lại nhiều lần vẫn chỉ có MỘT báo thức (cùng PendingIntent). */
        fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                if (widgetIds(context).isEmpty()) {
                    cancelTick(context)
                    return
                }
                val boundary = (System.currentTimeMillis() / 60_000L + 1) * 60_000L
                val pending = tickIntent(context, boundary)
                val at = boundary + ALARM_DELAY_MS
                if (TodoHelper.canScheduleExactAlarms(context)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC, at, pending)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC, at, pending)
                }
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

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FLIP -> {
                val ids = widgetIds(context)
                if (ids.isEmpty()) {
                    cancelTick(context)
                    return
                }
                val boundary = intent.getLongExtra(EXTRA_BOUNDARY, 0L)
                val late = System.currentTimeMillis() - boundary
                if (boundary > 0L && late in 0..MAX_LATE_MS) {
                    val minute = Calendar.getInstance().apply { timeInMillis = boundary }.get(Calendar.MINUTE)
                    val hourChanged = minute == 0
                    val manager = AppWidgetManager.getInstance(context)
                    try {
                        manager.partiallyUpdateAppWidget(ids, HtcFlipRenderer.buildFlip(context, hourChanged))
                    } catch (_: Exception) {
                    }
                    // Hẹn lại ngay phút sau TRƯỚC khi chờ dọn, rồi giữ receiver sống tới lúc dọn xong
                    scheduleNext(context)
                    val pending = goAsync()
                    val appContext = context.applicationContext
                    Handler(Looper.getMainLooper()).postDelayed({
                        try {
                            manager.partiallyUpdateAppWidget(ids, HtcFlipRenderer.buildRest(appContext, hourChanged))
                        } catch (_: Exception) {
                        } finally {
                            pending.finish()
                        }
                    }, REST_DELAY_MS)
                    return
                }
                scheduleNext(context)
            }
            // Đổi giờ / múi giờ: vẽ lại (số cũ cần múi giờ lệch mới) và hẹn lại báo thức
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = widgetIds(context)
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, WidgetStyle.HTC_FLIP.renderer.build(context))
            }
            else -> super.onReceive(context, intent)
        }
    }
}
