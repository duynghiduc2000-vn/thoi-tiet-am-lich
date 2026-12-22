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
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Kiểu "HTC lật" (4x3): hai thẻ GIỜ | PHÚT nổi khối kiểu đồng hồ HTC cũ, nửa trên tự lật xuống đúng lúc đổi phút / giờ.
 *
 * CÁCH LẬT (không vẽ bitmap, không dịch vụ nền). Mỗi thẻ có hai nhóm lớp:
 *  - LỚP NGHỈ (resttop / restbot): TextClock tự cập nhật nên lúc nghỉ giờ luôn đúng giờ thật.
 *  - LỚP LẬT (animtop, flaptop, animbot, botflap): chữ TĨNH, nằm trong các ViewFlipper. Lúc nghỉ chúng ở thẻ 0 (trống).
 *  Báo thức chính xác kêu TRƯỚC giây 00 một chút (LEAD_MS). Lúc đó ta gửi MỘT cập nhật nhỏ (partiallyUpdateAppWidget):
 *  đặt chữ số cũ / mới (biết trước vì biết phút kế tiếp) vào các chữ tĩnh rồi đổi thẻ hiển thị của ViewFlipper =>
 *  launcher chạy htc_flip_fold (nửa trên số cũ gập xuống, lộ nửa trên số mới) rồi htc_flip_unfold (nửa dưới số mới mở ra).
 *  Lớp lật phủ kín lớp nghỉ suốt thời gian lật nên việc TextClock tự đổi số ở giây 00 không bao giờ lộ ra (lỗi "57 nháy rồi 56").
 *  Sau khi lật xong và đã qua giây 00, một cập nhật nhỏ nữa đưa lớp lật về trống và đổi thẻ của lớp nghỉ để TextClock vẽ lại
 *  ngay với giờ đúng (đổi thẻ hiển thị => TextClock tự làm tươi). Không dựa vào fillAfter của anim.
 *  - Báo thức trễ quá MAX_LATE_MS (máy ngủ, bị hoãn...) thì BỎ hiệu ứng, số vẫn đúng nhờ lớp nghỉ.
 *  - Thẻ giờ chỉ lật khi phút = 00.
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

    private class CardIds(
        val key: String,
        val restTop: Int, val restBot: Int,
        val animTop: Int, val flapTop: Int, val animBot: Int, val botFlap: Int,
        val sNewTop: Int, val sOld1: Int, val sOld2: Int, val sOldBot: Int, val sNewBot1: Int, val sNewBot2: Int
    )

    private val HOUR = CardIds(
        "h", R.id.w_htc_h_resttop, R.id.w_htc_h_restbot,
        R.id.w_htc_h_animtop, R.id.w_htc_h_flaptop, R.id.w_htc_h_animbot, R.id.w_htc_h_botflap,
        R.id.w_htc_h_s_newtop, R.id.w_htc_h_s_old1, R.id.w_htc_h_s_old2, R.id.w_htc_h_s_oldbot,
        R.id.w_htc_h_s_newbot1, R.id.w_htc_h_s_newbot2
    )
    private val MINUTE = CardIds(
        "m", R.id.w_htc_m_resttop, R.id.w_htc_m_restbot,
        R.id.w_htc_m_animtop, R.id.w_htc_m_flaptop, R.id.w_htc_m_animbot, R.id.w_htc_m_botflap,
        R.id.w_htc_m_s_newtop, R.id.w_htc_m_s_old1, R.id.w_htc_m_s_old2, R.id.w_htc_m_s_oldbot,
        R.id.w_htc_m_s_newbot1, R.id.w_htc_m_s_newbot2
    )

    private const val STATE_PREFS = "htc_flip_state"

    /** Layout đang dùng theo mức độ trong của nền (bí danh, xem GlassLayouts). Cập nhật nhỏ (lật thẻ) phải dùng ĐÚNG id này cho khớp bản đầy đủ. */
    private fun currentLayout(context: Context): Int =
        GlassLayouts.pick(layoutRes, WidgetBgPrefs.getGlassLevel(context, WidgetStyle.HTC_FLIP))

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val style = WidgetStyle.HTC_FLIP
        val accent = AppPrefs.getWidgetAccentColor(context)

        // Nền / Trong suốt chỉ áp dụng cho TẤM KÍNH phía dưới (nền duy nhất của widget). Đặt rõ cả hai chiều vì launcher giữ view cũ.
        if (WidgetBgPrefs.isTransparent(context, style)) {
            views.setInt(R.id.w_htc_panel, "setBackgroundColor", Color.TRANSPARENT)
        } else {
            views.setInt(R.id.w_htc_panel, "setBackgroundColor", Color.TRANSPARENT)
            views.setInt(
                R.id.w_htc_panel, "setBackgroundResource",
                WidgetGlass.variant(R.drawable.bg_w_htc_card, WidgetBgPrefs.getGlassLevel(context, style))
            )
        }

        // Chữ Sáng / Tối: chỉ tối khi người dùng đã bật công tắc và đang Trong suốt (đặt rõ cả hai chiều vì launcher giữ view cũ)
        val dark = WidgetBgPrefs.isToneTouched(context, style) &&
            WidgetBgPrefs.isTransparent(context, style) && WidgetBgPrefs.isDarkText(context, style)
        val primary = if (dark) DARK else CREAM
        val secondary = if (dark) DARK_SOFT else CREAM_SOFT

        // 4 chip không còn loang màu chủ đề: ẩn lớp tint (đặt GONE rõ ràng vì launcher giữ view cũ khi cập nhật)
        for (id in TINT_IDS) views.setViewVisibility(id, View.GONE)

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

        // Trạng thái nghỉ: mọi lớp lật về thẻ trống (đặt rõ vì launcher giữ view cũ)
        resetFlipLayers(views, HOUR)
        resetFlipLayers(views, MINUTE)

        HtcFlipWidget.scheduleNext(context)
    }

    private fun resetFlipLayers(v: RemoteViews, c: CardIds) {
        v.setDisplayedChild(c.animTop, 0)
        v.setDisplayedChild(c.flapTop, 0)
        v.setDisplayedChild(c.animBot, 0)
        v.setDisplayedChild(c.botFlap, 0)
    }

    private fun two(n: Int) = String.format(Locale.US, "%02d", n)

    /**
     * Cập nhật NHỎ để BẮT ĐẦU lật: đặt chữ số cũ / mới vào lớp lật rồi đổi thẻ hiển thị để chạy anim.
     * [boundary] = mốc phút mới (giây 00). [hourChanged] = true khi vừa sang giờ mới (phút 00) thì thẻ giờ cũng lật.
     */
    internal fun buildStart(context: Context, boundary: Long, hourChanged: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, currentLayout(context))
        val newCal = Calendar.getInstance().apply { timeInMillis = boundary }
        val oldCal = Calendar.getInstance().apply { timeInMillis = boundary - 1 }
        if (hourChanged) {
            startCard(context, v, HOUR, two(oldCal.get(Calendar.HOUR_OF_DAY)), two(newCal.get(Calendar.HOUR_OF_DAY)))
        }
        startCard(context, v, MINUTE, two(oldCal.get(Calendar.MINUTE)), two(newCal.get(Calendar.MINUTE)))
        return v
    }

    private fun startCard(context: Context, v: RemoteViews, c: CardIds, old: String, new: String) {
        val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        // Luân phiên 0 / 1 để mỗi lần lật luôn là một thẻ KHÁC thẻ trước (đảm bảo anim chạy lại)
        val idx = (prefs.getInt(c.key, 0) + 1) % 2
        prefs.edit().putInt(c.key, idx).apply()
        v.setTextViewText(c.sNewTop, new)
        v.setTextViewText(c.sOld1, old)
        v.setTextViewText(c.sOld2, old)
        v.setTextViewText(c.sOldBot, old)
        v.setTextViewText(c.sNewBot1, new)
        v.setTextViewText(c.sNewBot2, new)
        v.setDisplayedChild(c.animTop, 1)      // nửa trên số mới (nằm dưới cánh gập)
        v.setDisplayedChild(c.animBot, 1)      // nửa dưới số cũ (nằm dưới cánh mở)
        v.setDisplayedChild(c.botFlap, 1 + idx) // cánh mở: bắt đầu đóng, mở sau khi nửa trên gập xong
        v.setDisplayedChild(c.flapTop, 1 + idx) // cánh gập: nửa trên số cũ gập xuống
    }

    /**
     * Cập nhật NHỎ để KẾT THÚC lật (gọi sau khi anim xong VÀ đã qua giây 00): đưa lớp lật về trống và đổi thẻ của lớp nghỉ
     * để TextClock vẽ lại ngay với giờ đúng. Số trên lớp lật và lớp nghỉ giống nhau nên không thấy chuyển.
     */
    internal fun buildEnd(context: Context, hourChanged: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, currentLayout(context))
        val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        for (c in if (hourChanged) listOf(HOUR, MINUTE) else listOf(MINUTE)) {
            val idx = prefs.getInt(c.key, 0)
            v.setDisplayedChild(c.restTop, idx)
            v.setDisplayedChild(c.restBot, idx)
            resetFlipLayers(v, c)
        }
        return v
    }

    private fun isDaytime(): Boolean =
        Calendar.getInstance(AppTz.local()).get(Calendar.HOUR_OF_DAY) in 6..17

    /** Emoji thời tiết của WidgetSnapshot -> ảnh icon HTC (htc_w_*.png). Ban đêm: trời quang hiện trăng, ít mây hiện trăng + mây, sương mù hiện bản đêm. */
    @DrawableRes
    internal fun iconFor(emoji: String, daytime: Boolean): Int = when {
        emoji.contains("⛈") || emoji.contains("🌩") || emoji.contains("⚡") -> R.drawable.htc_w_thunder
        emoji.contains("🌦") || emoji.contains("🌧") || emoji.contains("☔") -> R.drawable.htc_w_pouring
        emoji.contains("❄") || emoji.contains("🌨") -> R.drawable.htc_w_snowy
        emoji.contains("🌫") -> if (daytime) R.drawable.htc_w_fog else R.drawable.htc_w_night_fog
        emoji.contains("⛅") || emoji.contains("🌤") || emoji.contains("🌥") ->
            if (daytime) R.drawable.htc_w_partly else R.drawable.htc_w_moon_cloud
        emoji.contains("☁") -> R.drawable.htc_w_cloudy
        emoji.contains("🌙") -> R.drawable.htc_w_night
        emoji.contains("☀") || emoji.contains("🌞") -> if (daytime) R.drawable.htc_w_sunny else R.drawable.htc_w_night
        else -> R.drawable.htc_w_cloudy
    }
}

/**
 * Provider của widget "HTC lật": ngoài cập nhật như các kiểu khác còn hẹn báo thức NGAY TRƯỚC giây 00 của mỗi phút
 * để lật thẻ (xem HtcFlipRenderer). Hết widget thì hủy báo thức.
 */
class HtcFlipWidget : StyleWidgetProvider(WidgetStyle.HTC_FLIP) {

    companion object {
        private const val ACTION_FLIP = "com.mrwind.vn.ACTION_HTC_FLIP_TICK"
        private const val EXTRA_BOUNDARY = "boundary"
        private const val REQUEST_CODE = 7140

        /**
         * Báo thức kêu SỚM hơn giây 00 chừng này. Anim gập dài 240ms rồi mở 260ms nên lật xong chừng LEAD_MS + 350ms sau
         * mốc phút; chọn nhỏ để số mới hiện đúng lúc đồng hồ đổi phút.
         */
        private const val LEAD_MS = 150L

        /** Trễ quá ngưỡng này (so với giờ hẹn) thì bỏ hiệu ứng lật để không lật lệch giờ. */
        private const val MAX_LATE_MS = 1200L

        /** Thời gian tối thiểu từ lúc bắt đầu lật tới lúc dọn (anim 500ms + dư cho launcher chậm). */
        private const val MIN_RUN_MS = 560L

        /** Dọn muộn nhất ít nhất chừng này sau giây 00, để TextClock chắc chắn đã sang phút mới khi được làm tươi. */
        private const val AFTER_BOUNDARY_MS = 250L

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

        /**
         * Hẹn lần lật kế tiếp: mốc phút gần nhất mà giờ hẹn (mốc - LEAD_MS) còn ở tương lai.
         * Gọi lại nhiều lần vẫn chỉ có MỘT báo thức (cùng PendingIntent).
         */
        fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                if (widgetIds(context).isEmpty()) {
                    cancelTick(context)
                    return
                }
                val now = System.currentTimeMillis()
                var boundary = (now / 60_000L + 1) * 60_000L
                if (boundary - LEAD_MS <= now + 20L) boundary += 60_000L
                val pending = tickIntent(context, boundary)
                val at = boundary - LEAD_MS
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
                val ids = WidgetLock.openIds(context, HtcFlipWidget::class.java, widgetIds(context))
                if (ids.isEmpty()) {
                    if (widgetIds(context).isEmpty()) cancelTick(context) else scheduleNext(context)
                    return
                }
                val boundary = intent.getLongExtra(EXTRA_BOUNDARY, 0L)
                val startedAt = System.currentTimeMillis()
                val late = startedAt - (boundary - LEAD_MS)
                // Hẹn ngay phút sau TRƯỚC (giờ hẹn kế tiếp luôn sau mốc phút này nên không lặp lại chính nó)
                scheduleNext(context)
                if (boundary <= 0L || late !in 0..MAX_LATE_MS) return

                val hourChanged = Calendar.getInstance().apply { timeInMillis = boundary }.get(Calendar.MINUTE) == 0
                val manager = AppWidgetManager.getInstance(context)
                try {
                    manager.partiallyUpdateAppWidget(ids, HtcFlipRenderer.buildStart(context, boundary, hourChanged))
                } catch (_: Exception) {
                    return
                }
                // Giữ receiver sống tới lúc dọn: sau anim VÀ sau giây 00
                val pending = goAsync()
                val appContext = context.applicationContext
                val delay = maxOf(MIN_RUN_MS, boundary + AFTER_BOUNDARY_MS - startedAt)
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        manager.partiallyUpdateAppWidget(ids, HtcFlipRenderer.buildEnd(appContext, hourChanged))
                    } catch (_: Exception) {
                    } finally {
                        pending.finish()
                    }
                }, delay)
            }
            // Đổi giờ / múi giờ: vẽ lại và hẹn lại báo thức
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = widgetIds(context)
                WidgetLock.update(context, manager, HtcFlipWidget::class.java, ids) {
                    WidgetStyle.HTC_FLIP.renderer.build(context)
                }
            }
            else -> super.onReceive(context, intent)
        }
    }
}
