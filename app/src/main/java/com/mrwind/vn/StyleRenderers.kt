package com.mrwind.vn

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Một "renderer" = một kiểu widget: biết layout nào và đổ dữ liệu vào ra sao.
 * Dùng cho CẢ HAI nơi:
 *   1) widget thật trên màn hình chính  (StyleWidgetProvider.onUpdate)
 *   2) khung xem trước trong app        (WidgetStyleRemotePreview)
 * => xem trước luôn giống hệt widget thật, không phải viết bố cục hai lần.
 */
interface StyleRenderer {
    @get:LayoutRes
    val layoutRes: Int

    fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot)

    fun build(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        // Màu chữ Sáng / Tối dùng chung cho mọi kiểu: đặt TRƯỚC bind() để các setTextColor(..., accent) trong từng
        // renderer ghi đè lên sau (RemoteViews áp dụng theo thứ tự), nên chữ màu chủ đề vẫn giữ màu chủ đề.
        WidgetStyle.values().firstOrNull { it.renderer === this }?.let { applyTextTone(context, views, it) }
        bind(context, views, WidgetSnapshot.load(context))
        attachClicks(context, views)
        return views
    }

    /**
     * Quy ước id dùng chung cho mọi layout kiểu cố định:
     *   w_root          -> mở app
     *   w_weather_block -> chạm để cập nhật thời tiết
     *   w_weather_block_2 -> (tùy chọn, layout nào có thì có) cùng tác dụng với w_weather_block
     *   w_clock         -> mở app đồng hồ
     */
    private fun attachClicks(context: Context, views: RemoteViews) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val open = Intent(context, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        views.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(context, 7001, open, flags))

        // Bấm vào khối thời tiết: gửi lệnh làm mới cho WeatherRefreshReceiver
        val refresh = Intent(context, WeatherRefreshReceiver::class.java).apply {
            action = WidgetHub.ACTION_REFRESH_WEATHER
        }
        val refreshPending = PendingIntent.getBroadcast(context, 7002, refresh, flags)
        views.setOnClickPendingIntent(R.id.w_weather_block, refreshPending)
        // Vùng thời tiết thứ hai (chỉ kiểu Cổ điển có): RemoteViews tự bỏ qua nếu layout không có id này
        views.setOnClickPendingIntent(R.id.w_weather_block_2, refreshPending)

        views.setOnClickPendingIntent(
            R.id.w_clock,
            PendingIntent.getActivity(context, 7003, WidgetHub.buildClockLaunchIntent(context), flags)
        )
    }
}

/**
 * Lưu lựa chọn "Trong suốt" của từng kiểu widget cố định (mỗi kiểu một khóa riêng).
 * Mặc định false = có nền như cũ. Lưu riêng, không cần sửa AppPrefs.kt.
 */
object WidgetBgPrefs {
    // Giữ nguyên tên file + khóa cũ của kiểu Tối giản để không mất lựa chọn đã lưu.
    private const val PREFS_NAME = "widget_minimal_style"

    private fun key(style: WidgetStyle) =
        if (style == WidgetStyle.MINIMAL) "transparent_bg" else "transparent_bg_${style.name}"

    fun isTransparent(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(key(style), false)

    fun setTransparent(context: Context, style: WidgetStyle, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(key(style), value).apply()
    }

    // ---- Đồng hồ 12h (AM/PM). Hiện chỉ kiểu Cổ điển dùng (xem supportsTwelveHour). ----
    fun isTwelveHour(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean("twelve_hour_${style.name}", false)

    fun setTwelveHour(context: Context, style: WidgetStyle, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("twelve_hour_${style.name}", value).apply()
    }

    // ---- Chip dưới widget: false = Sự kiện (mặc định), true = Việc cần làm. Dùng cho Việt Nam 2, Việt Nam 3, Sự kiện. ----
    fun isTodoMode(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean("todo_mode_${style.name}", false)

    fun setTodoMode(context: Context, style: WidgetStyle, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("todo_mode_${style.name}", value).apply()
    }

    // ---- Chữ tối (cho hình nền sáng). Chỉ có tác dụng khi widget đang ở chế độ Trong suốt. ----
    private fun darkKey(style: WidgetStyle) = "dark_text_${style.name}"
    private fun touchedKey(style: WidgetStyle) = "dark_text_touched_${style.name}"

    fun isDarkText(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(darkKey(style), false)

    /** true = người dùng đã từng bật/tắt công tắc ở kiểu này (từ đó mới đặt màu chữ rõ ràng cả hai chiều). */
    fun isToneTouched(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(touchedKey(style), false)

    private fun manualKey(style: WidgetStyle) = "dark_text_manual_${style.name}"

    /** true = người dùng đã tự gạt công tắc ở kiểu này: từ đó không còn tự theo giao diện sáng/tối của app nữa. */
    fun isToneManual(context: Context, style: WidgetStyle): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(manualKey(style), false)

    /** Người dùng tự gạt công tắc. */
    fun setDarkText(context: Context, style: WidgetStyle, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(darkKey(style), value)
            .putBoolean(touchedKey(style), true)
            .putBoolean(manualKey(style), true)
            .apply()
    }

    /**
     * Tự đặt theo giao diện app (app sáng -> chữ tối, app tối -> chữ sáng). Chỉ đánh dấu "đã đụng tới" khi cần
     * (chữ tối, hoặc đang quay về chữ sáng từ chữ tối) để người dùng app tối không bị đổi diện mạo widget.
     */
    fun setDarkTextAuto(context: Context, style: WidgetStyle, value: Boolean) {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val touched = value || p.getBoolean(touchedKey(style), false)
        p.edit().putBoolean(darkKey(style), value).putBoolean(touchedKey(style), touched).apply()
    }
}

/**
 * Đặt nền cho w_root theo lựa chọn Nền / Trong suốt. Phải đặt rõ CẢ HAI trường hợp: khi widget trên
 * màn hình chính được cập nhật, launcher giữ lại view cũ, nên nếu chỉ "bỏ nền" mà không "trả nền"
 * thì đổi ngược lại sẽ không có nền.
 */
internal fun applyWidgetBackground(
    context: Context,
    views: RemoteViews,
    style: WidgetStyle,
    @DrawableRes solidBackground: Int
) {
    if (WidgetBgPrefs.isTransparent(context, style)) {
        views.setInt(R.id.w_root, "setBackgroundColor", Color.TRANSPARENT)
    } else {
        views.setInt(R.id.w_root, "setBackgroundResource", solidBackground)
    }
}

// ---- Màu chữ Sáng / Tối dùng chung cho mọi kiểu widget cố định ----
// Chữ chính / chữ phụ: các id dùng chung giữa các layout (id nào layout không có thì RemoteViews tự bỏ qua).
// KHÔNG đưa vào đây: chữ màu chủ đề (w_temp, w_colon, w_term...), w_cal_month (nằm trên dải đỏ), w_bg_num (watermark).
// Chữ nào renderer tự tô màu chủ đề trong bind() thì vẫn giữ màu chủ đề vì bind() chạy sau.
// Kiểu nào thấy chưa ổn: thêm/bớt id ở hai danh sách này.
private val TONE_PRIMARY_IDS = listOf(
    R.id.w_clock_hour, R.id.w_clock_min,
    R.id.w_cal_day, R.id.w_cal_weekday,
    R.id.w_solar, R.id.w_lunar_line, R.id.w_lunar, R.id.w_lunar_month, R.id.w_line_date, R.id.w_quote,
    R.id.w_max, R.id.w_min, R.id.w_humidity,
    R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label,
    R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label,
    R.id.w_ev_1_title, R.id.w_ev_2_title, R.id.w_ev_3_title
)
private val TONE_SECONDARY_IDS = listOf(
    R.id.w_loc, R.id.w_location, R.id.w_desc, R.id.w_hilo, R.id.w_lunar_year, R.id.w_line_weather,
    R.id.w_day_1_num, R.id.w_day_2_num, R.id.w_day_3_num, R.id.w_day_4_num,
    R.id.w_day_5_num, R.id.w_day_6_num, R.id.w_day_7_num,
    R.id.w_ev_1_date, R.id.w_ev_2_date, R.id.w_ev_3_date,
    R.id.w_ev_1_pre, R.id.w_ev_2_pre, R.id.w_ev_3_pre,
    R.id.w_ev_1_suf, R.id.w_ev_2_suf, R.id.w_ev_3_suf
)
private const val TONE_DARK_PRIMARY = 0xFF1C1B1F.toInt()
private const val TONE_DARK_SECONDARY = 0xFF4B4A52.toInt()
private const val TONE_LIGHT_PRIMARY = 0xFFF6F0E2.toInt()
private const val TONE_LIGHT_SECONDARY = 0xFFB8B0A0.toInt()

/**
 * Đặt màu chữ Sáng / Tối cho w_root và các chữ chung. Chỉ chạy với kiểu mà người dùng ĐÃ từng đụng tới công tắc
 * (isToneTouched) để không đổi diện mạo widget của người chưa dùng tính năng này. Đã chạm rồi thì đặt rõ CẢ HAI chiều
 * (launcher giữ view cũ khi cập nhật). Chữ tối chỉ có hiệu lực khi đang Trong suốt: về lại Nền là chữ tự sáng lại.
 */
internal fun applyTextTone(context: Context, views: RemoteViews, style: WidgetStyle) {
    if (!WidgetBgPrefs.isToneTouched(context, style)) return
    val dark = WidgetBgPrefs.isTransparent(context, style) && WidgetBgPrefs.isDarkText(context, style)
    val primary = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
    val secondary = if (dark) TONE_DARK_SECONDARY else TONE_LIGHT_SECONDARY
    TONE_PRIMARY_IDS.forEach { views.setTextColor(it, primary) }
    TONE_SECONDARY_IDS.forEach { views.setTextColor(it, secondary) }
}

/**
 * Chạm vào bản đồ => mở Google Maps (dùng cho ba kiểu Việt Nam, Việt Nam 2, Việt Nam 3).
 * Có vị trí hợp lệ trong bản đồ thì mở đúng điểm đó, không thì mở toàn cảnh Việt Nam.
 * Dùng liên kết https của Google Maps (không gắn cứng package): máy có app Google Maps thì mở app, không thì mở trình duyệt.
 * Phải gọi SAU khi đặt click cho w_root (view con luôn ăn chạm trước view cha nên không xung đột).
 */
internal fun attachMapClick(context: Context, views: RemoteViews, viewId: Int, lat: Double?, lon: Double?, requestCode: Int) {
    val uri = if (VietnamMap.isOnMap(lat, lon)) {
        "https://www.google.com/maps/search/?api=1&query=" +
            String.format(Locale.US, "%.6f,%.6f", lat, lon)
    } else {
        "https://www.google.com/maps/@16.0,106.0,5z"
    }
    val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(uri)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    views.setOnClickPendingIntent(
        viewId,
        PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    )
}

/**
 * Chip 3 dòng của Việt Nam 2 / Việt Nam 3 (id w_vn2_events, w_vn2_ev1..3): Sự kiện sắp tới HOẶC Việc cần làm trong ngày
 * tùy nút "Việc cần làm" dưới khung xem trước. Việc cần làm: không có việc nào thì chip để trống (giữ nguyên kích thước).
 * Phải đặt rõ cả hai chiều (hiện / ẩn) vì launcher giữ lại view cũ khi cập nhật.
 */
internal fun bindEventChip(context: Context, views: RemoteViews, style: WidgetStyle, pillRes: Int, primary: Int, dayColor: Int) {
    val rows = arrayOf(
        intArrayOf(R.id.w_vn2_ev1, R.id.w_vn2_ev1_dot, R.id.w_vn2_ev1_t, R.id.w_vn2_ev1_d),
        intArrayOf(R.id.w_vn2_ev2, R.id.w_vn2_ev2_dot, R.id.w_vn2_ev2_t, R.id.w_vn2_ev2_d),
        intArrayOf(R.id.w_vn2_ev3, R.id.w_vn2_ev3_dot, R.id.w_vn2_ev3_t, R.id.w_vn2_ev3_d)
    )
    val todo = WidgetBgPrefs.isTodoMode(context, style)
    // Mỗi dòng: (tiêu đề, chữ bên phải)
    val items: List<Pair<String, String>> = if (todo) {
        try { TodoWidgetData.next(context, 3).map { it.title to it.timeFormatted } } catch (_: Exception) { emptyList() }
    } else {
        try {
            UpcomingEvents.next(context, 3).map {
                // bỏ ngày dính cuối tên ("... 22/12") cho khỏi lặp; "06/01/2027 · 29/11 ÂL" -> "06/01"
                it.title.replace(Regex("\\s+\\d{1,2}/\\d{1,2}$"), "") to it.dateText.take(5)
            }
        } catch (_: Exception) { emptyList() }
    }
    views.setInt(R.id.w_vn2_events, "setBackgroundResource", pillRes)
    views.setViewVisibility(R.id.w_vn2_events, if (!todo && items.isEmpty()) View.GONE else View.VISIBLE)
    for (i in rows.indices) {
        val item = items.getOrNull(i)
        val (box, dotId, titleId, rightId) = rows[i].toList()
        if (item == null) {
            // Việc cần làm trống: giữ chip nguyên cỡ, các dòng ẩn đi (INVISIBLE giữ chỗ)
            views.setViewVisibility(box, if (todo && items.isEmpty()) View.INVISIBLE else View.GONE)
            continue
        }
        views.setViewVisibility(box, View.VISIBLE)
        views.setInt(dotId, "setColorFilter", dayColor)
        views.setTextViewText(titleId, item.first)
        views.setTextColor(titleId, primary)
        views.setTextViewText(rightId, item.second)
        views.setTextColor(rightId, dayColor)
    }
}

// =====================================================================================
// Kiểu "Âm lịch": ngày âm là tâm điểm (số lớn màu chủ đề), đồng hồ và thời tiết bên phải
// =====================================================================================
object LunarHeroRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_lunar_hero

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val iconIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.LUNAR_HERO, R.drawable.bg_w_glass_soft)

        views.setTextViewText(R.id.w_lunar_day, d.lunarDay)
        views.setTextColor(R.id.w_lunar_day, accent)
        views.setTextViewText(R.id.w_lunar_month, "THÁNG ${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_lunar_year, d.lunarYear)
        views.setInt(R.id.w_divider, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x66000000)

        views.setTextViewText(R.id.w_solar, d.solarLine)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.location}")

        for (i in 0..6) {
            views.setTextViewText(labelIds[i], d.week[i].label)
            views.setTextViewText(iconIds[i], d.week[i].icon)
        }
        views.setTextColor(labelIds[0], accent) // hôm nay: chữ màu chủ đề
    }
}

// =====================================================================================
// Kiểu "Đồng hồ": đồng hồ dọc (giờ trên, phút dưới) là tâm điểm; ngày âm + ngày dương + thời tiết bên phải
// Dùng lại các id của kiểu Âm lịch (w_lunar_day, w_lunar_month, w_lunar_year, w_solar, w_emoji, w_temp,
// w_desc, w_weather_block, w_divider, w_day_N_label/icon) nên không cần thêm gì vào WidgetSnapshot.
// =====================================================================================
object ClockHeroRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock_hero

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val iconIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CLOCK, R.drawable.bg_w_glass_soft)

        // Đồng hồ dọc: giờ trắng, phút màu chủ đề (giờ/phút là hai TextClock tự chạy, không cần cập nhật)
        views.setTextColor(R.id.w_clock_m, accent)
        views.setInt(R.id.w_divider, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x66000000)

        // Lịch âm (dời sang vị trí đồng hồ cũ): "25" + THÁNG 10 ÂL + Bính Ngọ
        views.setTextViewText(R.id.w_lunar_day, d.lunarDay)
        views.setTextViewText(R.id.w_lunar_month, "THÁNG ${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_lunar_year, d.lunarYear)

        views.setTextViewText(R.id.w_solar, d.solarLine)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.location}")

        for (i in 0..6) {
            views.setTextViewText(labelIds[i], d.week[i].label)
            views.setTextViewText(iconIds[i], d.week[i].icon)
        }
        views.setTextColor(labelIds[0], accent) // hôm nay: chữ màu chủ đề
    }
}

// =====================================================================================
// Kiểu "Đồng hồ 2" (khung 4x3): giờ lớn (dấu hai chấm màu chủ đề) + ngày dương/âm bên dưới; bên phải là vị trí
// và một thẻ kính thời tiết; hàng dưới là 7 ngày (thứ, số ngày, icon), hôm nay nổi bật trên nền kính.
// Phía trên cùng là một câu tục ngữ / thành ngữ 4 chữ (DailyQuote.kt) đổi mỗi ngày, căn giữa.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot nên không cần sửa gì ở đó.
// =====================================================================================
object Clock2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock2

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val numIds = listOf(R.id.w_day_1_num, R.id.w_day_2_num, R.id.w_day_3_num, R.id.w_day_4_num, R.id.w_day_5_num, R.id.w_day_6_num, R.id.w_day_7_num)
    private val iconIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CLOCK2, R.drawable.bg_w_glass_soft)

        views.setTextColor(R.id.w_colon, accent)

        // Câu tục ngữ / thành ngữ 4 chữ của ngày (mỗi ngày một câu, đổi lúc 0h giờ VN)
        views.setTextViewText(R.id.w_quote, DailyQuote.today())

        // Ngày dương + ngày âm
        // Gọn cho vừa ô: "Thứ 5, 3/12" và "Âm lịch 25/10" (bỏ can chi)
        views.setTextViewText(R.id.w_solar, d.solarShort)
        views.setTextViewText(R.id.w_lunar_line, d.lunarShort)

        // Vị trí + thẻ thời tiết
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(
            R.id.w_hilo,
            "↑ ${d.maxTemp.ifBlank { "--" }}  ↓ ${d.minTemp.ifBlank { "--" }}  ·  💧 ${d.humidity.ifBlank { "--" }}"
        )

        // 7 ngày
        for (i in 0..6) {
            views.setTextViewText(labelIds[i], d.week[i].label)
            views.setTextViewText(numIds[i], d.week[i].dayNum)
            views.setTextViewText(iconIds[i], d.week[i].icon)
        }
        views.setTextColor(labelIds[0], accent) // hôm nay: chữ màu chủ đề
    }
}

// =====================================================================================
// Kiểu "Lịch tờ" (khung 4x2): bên trái là tờ lịch kính (THÁNG, số ngày lớn, thứ, tiết khí);
// bên phải là vị trí, giờ lớn (dấu hai chấm màu chủ đề), ngày âm và một hàng thời tiết.
// Nền widget = kính như Đồng hồ 2 (bg_w_glass_soft); tờ lịch = kính sáng hơn, nổi khối hơn nền.
// =====================================================================================
object CalendarPageRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_calendar

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CALENDAR, R.drawable.bg_w_glass_soft)

        // Loang màu chủ đề trên nền tờ lịch (drawable trắng trong suốt, nhuộm bằng màu chủ đề)
        views.setInt(R.id.w_cal_tint, "setColorFilter", accent)

        views.setTextViewText(R.id.w_cal_month, "THÁNG ${d.monthNum}")
        views.setTextViewText(R.id.w_cal_day, d.dayOfMonth)
        views.setTextViewText(R.id.w_cal_weekday, d.weekdayFull)
        views.setTextViewText(R.id.w_cal_term, d.solarTerm)

        views.setTextColor(R.id.w_colon, accent)
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay} tháng ${d.lunarMonth} ÂL$lunarYear")

        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(
            R.id.w_desc,
            "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}"
        )
    }
}

// =====================================================================================
// Kiểu "Lịch tờ 2" (khung 4x3): bên trái là tờ lịch liquid nổi khối loang màu chủ đề, có dải THÁNG liquid nổi khối
// loang màu đỏ; bên phải là vị trí, giờ lớn (dấu hai chấm màu chủ đề), ngày âm, thời tiết. Phía dưới là câu châm ngôn
// của ngày (DailyAphorism.kt, mỗi ngày một câu) và dải 7 ngày liquid nổi khối loang màu chủ đề.
// Nền thẻ = liquid đơn giản. Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object CalendarPage2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_calendar2

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val iconIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        // Nền / Trong suốt: chỉ đổi nền thẻ ngoài, tờ lịch và dải 7 ngày vẫn giữ nguyên
        applyWidgetBackground(context, views, WidgetStyle.CALENDAR2, R.drawable.bg_w_calpage2_card)

        // Loang màu chủ đề trên tờ lịch và dải 7 ngày (dải THÁNG luôn đỏ, không nhuộm)
        views.setInt(R.id.w_cp2_sheet_tint, "setColorFilter", accent)
        views.setInt(R.id.w_cp2_strip_tint, "setColorFilter", accent)

        // Tờ lịch
        views.setTextViewText(R.id.w_cal_month, "THÁNG ${d.monthNum}")
        views.setTextViewText(R.id.w_cal_day, d.dayOfMonth)
        views.setTextViewText(R.id.w_cal_weekday, d.weekdayFull)
        views.setTextViewText(R.id.w_cal_term, d.solarTerm)
        views.setTextColor(R.id.w_cal_term, accent)

        // Cột phải: vị trí, giờ, ngày âm, thời tiết
        views.setTextColor(R.id.w_colon, accent)
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay} tháng ${d.lunarMonth} ÂL$lunarYear")

        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")

        // Câu châm ngôn của ngày
        views.setTextViewText(R.id.w_quote, DailyAphorism.today())

        // Dải 7 ngày
        for (i in 0..6) {
            views.setTextViewText(labelIds[i], d.week[i].label)
            views.setTextViewText(iconIds[i], d.week[i].icon)
        }
        views.setTextColor(labelIds[0], accent) // hôm nay: chữ màu chủ đề
    }
}

// =====================================================================================
// Kiểu "Tối giản": tất cả căn giữa, đồng hồ mảnh lớn, hai dòng thông tin
// =====================================================================================
object MinimalRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_minimal

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.MINIMAL, R.drawable.bg_w_card_dark)
        views.setTextViewText(R.id.w_greeting, d.greeting.uppercase())
        views.setTextColor(R.id.w_greeting, accent)
        views.setTextViewText(R.id.w_line_date, "${d.solarLine}  ·  ${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_line_weather, "${d.temp}  ·  ${d.desc}  ·  ${d.location}")
        views.setInt(R.id.w_accent_bar, "setBackgroundColor", accent)
    }
}

// =====================================================================================
// Kiểu "Tối giản 2" (khung 4x2): giờ serif cỡ rất lớn, nhiệt độ + icon ở góc phải,
// dòng nhỏ bên dưới: ngày dương · ngày âm (màu chủ đề) ... địa điểm.
// Nền liquid glass nhẹ + loang màu chủ đề.
// =====================================================================================
object Minimal2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_minimal2

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.MINIMAL2, R.drawable.bg_w_minimal2_card)

        // Loang màu chủ đề chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.MINIMAL2)
        views.setViewVisibility(R.id.w_min2_tint, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_min2_tint, "setColorFilter", accent)

        // Màu chủ đề: dấu hai chấm, nhiệt độ, ngày âm
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextColor(R.id.w_lunar_line, accent)

        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_solar, d.solarShort)
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
    }
}

// =====================================================================================
// Kiểu "Cổ điển": hai thẻ giờ | phút (lật khi đổi số) + hàng ba cột (ngày | cao-thấp-ẩm | thời tiết)
// =====================================================================================
/** Đặt chữ cho 2 mặt của một ViewFlipper số và chọn mặt hiện theo [showIdx]; đổi mặt => launcher chạy anim lật. */
private fun bindFlipDigit(views: RemoteViews, flipperId: Int, faces: IntArray, showIdx: Int, current: String, previous: String) {
    views.setTextViewText(faces[showIdx], current)
    views.setTextViewText(faces[1 - showIdx], previous)
    views.setDisplayedChild(flipperId, showIdx)
}

object ClassicRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_classic

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        // Nền / Trong suốt: chỉ đổi nền thẻ ngoài, hai thẻ giờ - phút vẫn giữ nguyên
        applyWidgetBackground(context, views, WidgetStyle.CLASSIC, R.drawable.bg_w_classic_card)
        val line = (accent and 0x00FFFFFF) or 0x66000000

        // Đồng hồ 12h (AM/PM): đặt rõ CẢ HAI chiều vì launcher giữ view cũ.
        val twelve = WidgetBgPrefs.isTwelveHour(context, WidgetStyle.CLASSIC)
        views.setViewVisibility(R.id.w_ampm, if (twelve) View.VISIBLE else View.GONE)
        if (twelve) {
            views.setTextViewText(R.id.w_ampm, ClassicWidget.currentAmPm())
            views.setTextColor(R.id.w_ampm, accent)
        }

        // Số giờ / phút: mỗi thẻ là một ViewFlipper 2 mặt. Mặt đang hiện được chọn theo ĐỘ CHẴN LẺ của giờ (phút),
        // mà giờ (phút) liên tiếp luôn khác chẵn lẻ => mỗi lần đổi số, launcher tự chạy hiệu ứng lật từ mặt cũ sang mặt mới.
        // Không cần nhớ trạng thái: vẽ lại bất kỳ lúc nào (đổi thời tiết, đổi màu...) cũng không lật nhầm vì mặt hiện không đổi.
        val now = Calendar.getInstance()
        val prev = (now.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }
        fun hourText(c: Calendar): String {
            val h = c.get(Calendar.HOUR_OF_DAY)
            val shown = if (twelve) (if (h % 12 == 0) 12 else h % 12) else h
            return String.format(Locale.US, "%02d", shown)
        }
        fun minText(c: Calendar) = String.format(Locale.US, "%02d", c.get(Calendar.MINUTE))
        bindFlipDigit(
            views, R.id.w_flip_hour, intArrayOf(R.id.w_cl_h0, R.id.w_cl_h1),
            now.get(Calendar.HOUR_OF_DAY) % 2, hourText(now), hourText(prev)
        )
        bindFlipDigit(
            views, R.id.w_flip_min, intArrayOf(R.id.w_cl_m0, R.id.w_cl_m1),
            now.get(Calendar.MINUTE) % 2, minText(now), minText(prev)
        )
        // Màu chữ Sáng / Tối cho 4 mặt số (chung id w_clock_hour / w_clock_min không còn trong layout này)
        if (WidgetBgPrefs.isToneTouched(context, WidgetStyle.CLASSIC)) {
            val dark = WidgetBgPrefs.isTransparent(context, WidgetStyle.CLASSIC) &&
                WidgetBgPrefs.isDarkText(context, WidgetStyle.CLASSIC)
            val c = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
            intArrayOf(R.id.w_cl_h0, R.id.w_cl_h1, R.id.w_cl_m0, R.id.w_cl_m1)
                .forEach { views.setTextColor(it, c) }
        }
        // Hẹn lần vẽ lại ở phút kế tiếp để số lật đúng lúc
        ClassicWidget.syncTickAlarm(context)

        // Màu chủ đề: dấu hai chấm, nhiệt độ, hai đường kẻ
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_temp, accent)
        // Loang màu chủ đề trên hai thẻ giờ / phút (giống w_cal_tint của Lịch tờ)
        views.setInt(R.id.w_tile_tint_h, "setColorFilter", accent)
        views.setInt(R.id.w_tile_tint_m, "setColorFilter", accent)
        views.setInt(R.id.w_div_1, "setBackgroundColor", line)
        views.setInt(R.id.w_div_2, "setBackgroundColor", line)

        // Cột 1: ngày dương, ngày âm, vị trí
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_solar, d.solarLine)
        views.setTextViewText(R.id.w_lunar, "${d.lunarDay}/${d.lunarMonth} ÂL$lunarYear")
        views.setTextViewText(R.id.w_location, "📍 ${d.location}")

        // Cột 2: cao nhất, thấp nhất, độ ẩm
        views.setTextViewText(R.id.w_max, "↑ ${d.maxTemp.ifBlank { "--" }}")
        views.setTextViewText(R.id.w_min, "↓ ${d.minTemp.ifBlank { "--" }}")
        views.setTextViewText(R.id.w_humidity, "💧 ${d.humidity.ifBlank { "--" }}")

        // Cột 3: thời tiết hiện tại
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_desc, d.desc)
    }
}

// =====================================================================================
// Kiểu "Nền âm" (khung 4x2): số ngày âm cỡ rất lớn, mờ, màu chủ đề, nằm sau như watermark;
// lớp kính nhẹ phủ lên; vị trí / giờ / ngày dương / ngày âm / thời tiết xếp chồng phía trên.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object LunarBgRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_lunar_bg

    // Độ đậm của số âm: đủ mờ để không át chữ, đủ rõ để nhìn thấy (0x00..0xFF). Tăng = rõ hơn.
    private const val WATERMARK_ALPHA = 0x4D

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.LUNAR_BG, R.drawable.bg_w_lunar_bg_card)

        // Lớp kính phủ chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.LUNAR_BG)
        views.setViewVisibility(R.id.w_bg_sheen, if (transparent) View.GONE else View.VISIBLE)

        // Số âm khổng lồ: màu chủ đề, alpha thấp
        views.setTextViewText(R.id.w_bg_num, d.lunarDay)
        views.setTextColor(R.id.w_bg_num, (accent and 0x00FFFFFF) or (WATERMARK_ALPHA shl 24))

        // Màu chủ đề: dấu hai chấm, ngày âm, nhiệt độ
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_lunar_line, accent)
        views.setTextColor(R.id.w_temp, accent)

        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay} tháng ${d.lunarMonth} ÂL$lunarYear")

        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(
            R.id.w_desc,
            "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}"
        )
    }
}

// =====================================================================================
// Kiểu "Bento" (khung 4x3): lưới ô ghép. Nền thẻ = liquid glass; mỗi ô (ngày dương, giờ, âm lịch, thời tiết)
// là một ô kính nổi khối. Ô ngày dương lớn bên trái có loang màu chủ đề.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object BentoRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_bento

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        // Nền / Trong suốt: chỉ đổi nền thẻ ngoài, các ô kính bên trong vẫn giữ nguyên
        applyWidgetBackground(context, views, WidgetStyle.BENTO, R.drawable.bg_w_bento_card)

        // Ô lớn: loang màu chủ đề (nhuộm bằng code)
        views.setInt(R.id.w_bento_tint, "setColorFilter", accent)
        views.setTextViewText(R.id.w_cal_month, "THÁNG ${d.monthNum}")
        views.setTextViewText(R.id.w_cal_day, d.dayOfMonth)
        views.setTextViewText(R.id.w_cal_weekday, d.weekdayFull)
        views.setTextViewText(R.id.w_cal_term, "Tiết ${d.solarTerm}")

        // Ô giờ (giờ/phút là TextClock tự chạy)
        views.setTextColor(R.id.w_colon, accent)
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")

        // Ô âm lịch
        views.setTextViewText(R.id.w_lunar_big, "${d.lunarDay}/${d.lunarMonth}")
        views.setTextColor(R.id.w_lunar_big, accent)
        views.setTextViewText(R.id.w_lunar_year, d.lunarYear)

        // Ô thời tiết
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextViewText(R.id.w_humidity, "Ẩm ${d.humidity.ifBlank { "--" }}")
    }
}

// =====================================================================================
// Kiểu "Aurora" (khung 4x3): kính mờ tối; giờ serif lớn (dấu : màu chủ đề), chip tiết khí (kính pha màu chủ đề),
// chip âm lịch (kính + viền màu chủ đề), thời tiết ở góc phải, dải 7 ngày liquid glass nổi khối.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object AuroraRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_aurora

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val iconIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    /** Viền chip âm lịch vẽ sẵn bằng Bitmap (tránh setColorFilter làm launcher tô kín hình chỉ có stroke). */
    private fun pillOutline(color: Int, w: Int = 360, h: Int = 60, stroke: Float = 2f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = Color.argb(0xB3, Color.red(color), Color.green(color), Color.blue(color))
        }
        val r = h / 2f
        Canvas(bmp).drawRoundRect(RectF(stroke, stroke, w - stroke, h - stroke), r, r, paint)
        return bmp
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.AURORA, R.drawable.bg_w_aurora_card)

        // Loang màu chủ đề ở góc nền: chỉ hiện khi có nền (Trong suốt thì ẩn, phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.AURORA)
        views.setViewVisibility(R.id.w_aurora_glow, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_aurora_glow, "setColorFilter", accent)

        // Các lớp nhuộm màu chủ đề: chip tiết khí, viền chip âm lịch, dải 7 ngày
        views.setInt(R.id.w_term_tint, "setColorFilter", accent)
        // Đã bỏ viền vàng quanh chip âm lịch: ẩn ImageView viền (đặt rõ GONE vì launcher giữ view cũ)
        views.setViewVisibility(R.id.w_lunar_outline, View.GONE)
        views.setInt(R.id.w_strip_tint, "setColorFilter", accent)

        // Chữ màu chủ đề
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextColor(R.id.w_term, accent)
        views.setTextColor(R.id.w_lunar_line, accent)

        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
        views.setTextViewText(R.id.w_term, d.solarTerm)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")

        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(
            R.id.w_hilo,
            "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }} · ${d.humidity.ifBlank { "--" }}"
        )

        for (i in 0..6) {
            views.setTextViewText(labelIds[i], d.week[i].label)
            views.setTextViewText(iconIds[i], d.week[i].icon)
        }
        views.setTextColor(labelIds[0], accent) // hôm nay: chữ màu chủ đề
    }
}

// =====================================================================================
// Kiểu "Lịch tháng" (khung 4x3): lưới lịch tháng bên trái, ngày hôm nay khoanh tròn kính loang màu chủ đề;
// bên phải là giờ, ngày âm (+ năm can chi) và thời tiết; hàng dưới là câu châm ngôn của ngày (DailyAphorism.kt).
// Tuần bắt đầu từ T2. Lưới 6 hàng x 7 ô đổ bằng code theo lịch của máy; hàng 6 ẩn khi tháng chỉ cần 5 hàng.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot (lưới tự tính từ Calendar nên không cần sửa WidgetSnapshot).
// =====================================================================================
object MonthCalendarRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_monthcal

    // 42 ô số (6 hàng x 7 cột, đọc từ trái sang phải, từ trên xuống) và 42 vòng tròn "hôm nay" tương ứng
    private val cellIds = listOf(
        R.id.w_mc_c0, R.id.w_mc_c1, R.id.w_mc_c2, R.id.w_mc_c3, R.id.w_mc_c4, R.id.w_mc_c5, R.id.w_mc_c6,
        R.id.w_mc_c7, R.id.w_mc_c8, R.id.w_mc_c9, R.id.w_mc_c10, R.id.w_mc_c11, R.id.w_mc_c12, R.id.w_mc_c13,
        R.id.w_mc_c14, R.id.w_mc_c15, R.id.w_mc_c16, R.id.w_mc_c17, R.id.w_mc_c18, R.id.w_mc_c19, R.id.w_mc_c20,
        R.id.w_mc_c21, R.id.w_mc_c22, R.id.w_mc_c23, R.id.w_mc_c24, R.id.w_mc_c25, R.id.w_mc_c26, R.id.w_mc_c27,
        R.id.w_mc_c28, R.id.w_mc_c29, R.id.w_mc_c30, R.id.w_mc_c31, R.id.w_mc_c32, R.id.w_mc_c33, R.id.w_mc_c34,
        R.id.w_mc_c35, R.id.w_mc_c36, R.id.w_mc_c37, R.id.w_mc_c38, R.id.w_mc_c39, R.id.w_mc_c40, R.id.w_mc_c41
    )
    private val todayIds = listOf(
        R.id.w_mc_t0, R.id.w_mc_t1, R.id.w_mc_t2, R.id.w_mc_t3, R.id.w_mc_t4, R.id.w_mc_t5, R.id.w_mc_t6,
        R.id.w_mc_t7, R.id.w_mc_t8, R.id.w_mc_t9, R.id.w_mc_t10, R.id.w_mc_t11, R.id.w_mc_t12, R.id.w_mc_t13,
        R.id.w_mc_t14, R.id.w_mc_t15, R.id.w_mc_t16, R.id.w_mc_t17, R.id.w_mc_t18, R.id.w_mc_t19, R.id.w_mc_t20,
        R.id.w_mc_t21, R.id.w_mc_t22, R.id.w_mc_t23, R.id.w_mc_t24, R.id.w_mc_t25, R.id.w_mc_t26, R.id.w_mc_t27,
        R.id.w_mc_t28, R.id.w_mc_t29, R.id.w_mc_t30, R.id.w_mc_t31, R.id.w_mc_t32, R.id.w_mc_t33, R.id.w_mc_t34,
        R.id.w_mc_t35, R.id.w_mc_t36, R.id.w_mc_t37, R.id.w_mc_t38, R.id.w_mc_t39, R.id.w_mc_t40, R.id.w_mc_t41
    )
    private val weekdayIds = listOf(
        R.id.w_mc_wd0, R.id.w_mc_wd1, R.id.w_mc_wd2, R.id.w_mc_wd3, R.id.w_mc_wd4, R.id.w_mc_wd5, R.id.w_mc_wd6
    )
    private val rowIds = listOf(
        R.id.w_mc_row0, R.id.w_mc_row1, R.id.w_mc_row2, R.id.w_mc_row3, R.id.w_mc_row4, R.id.w_mc_row5
    )

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.MONTH_CAL, R.drawable.bg_w_monthcal_card)

        // Loang màu chủ đề chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.MONTH_CAL)
        views.setViewVisibility(R.id.w_mc_tint, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_mc_tint, "setColorFilter", accent)

        // Màu chữ Sáng / Tối cho phần chữ riêng của kiểu này (các id dùng chung đã được applyTextTone lo).
        // Cùng quy tắc với applyTextTone: chỉ đổi khi người dùng đã đụng tới công tắc và đang Trong suốt.
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.MONTH_CAL) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.MONTH_CAL)
        val primary = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
        val secondary = if (dark) TONE_DARK_SECONDARY else TONE_LIGHT_SECONDARY

        // Lịch của máy: tháng hiện tại, ngày hôm nay, T2 là cột đầu
        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH) + 1
        val today = now.get(Calendar.DAY_OF_MONTH)
        val first = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // T2 = 0 ... CN = 6
        val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val weeks = (offset + daysInMonth + 6) / 7

        // Tiêu đề
        views.setTextViewText(R.id.w_mc_title, "Tháng $month")
        views.setTextColor(R.id.w_mc_title, primary)
        views.setTextViewText(R.id.w_mc_year, year.toString())
        views.setTextColor(R.id.w_mc_year, accent)
        for (id in weekdayIds) views.setTextColor(id, secondary)

        // Lưới ngày. Đặt rõ cả hai chiều cho mọi ô (launcher giữ view cũ khi cập nhật, sang tháng khác phải xóa ô thừa).
        for (i in 0 until 42) {
            val day = i - offset + 1
            val inMonth = day in 1..daysInMonth
            val isToday = inMonth && day == today
            views.setTextViewText(cellIds[i], if (inMonth) day.toString() else "")
            views.setTextColor(cellIds[i], if (isToday) TONE_DARK_PRIMARY else primary)
            views.setViewVisibility(todayIds[i], if (isToday) View.VISIBLE else View.GONE)
            views.setInt(todayIds[i], "setColorFilter", accent)
        }
        for (r in 0..5) views.setViewVisibility(rowIds[r], if (r < weeks) View.VISIBLE else View.GONE)

        // Cột phải: giờ (TextClock tự chạy), âm lịch, thời tiết
        views.setTextColor(R.id.w_colon, accent)
        views.setTextViewText(R.id.w_lunar, "${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_lunar_year, d.lunarYear)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")

        // Câu châm ngôn của ngày
        views.setTextViewText(R.id.w_quote, DailyAphorism.today())
    }
}

// =====================================================================================
// Kiểu "Cửa sổ" (khung 4x2): bên trái là ô cửa sổ vòm nhìn ra bầu trời THẬT theo giờ + thời tiết
// (WindowScene vẽ: bình minh, trưa nắng, hoàng hôn, đêm trăng sao, mây, mưa...). Viền cửa và thanh chia ô theo màu chủ đề.
// Bên phải: vị trí, giờ lớn (dấu hai chấm màu chủ đề), ngày dương, ngày âm, thời tiết.
// Nền thẻ = liquid glass nhẹ + loang màu chủ đề (giống Lịch tháng). Trong suốt thì chỉ bỏ nền, ô cửa sổ vẫn giữ.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object WindowRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_window

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.WINDOW, R.drawable.bg_w_window_card)

        // Loang màu chủ đề chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.WINDOW)
        views.setViewVisibility(R.id.w_win_tint, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_win_tint, "setColorFilter", accent)

        // Ô cửa sổ: vẽ cảnh theo giờ của máy (khớp đồng hồ đang hiện) và mã thời tiết đã lưu
        val now = Calendar.getInstance()
        val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val weatherCode = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        views.setImageViewBitmap(R.id.w_win_scene, WindowScene.render(accent, minuteOfDay, weatherCode))

        // Vị trí: ghim + chữ hoa giãn chữ, màu chủ đề
        views.setInt(R.id.w_win_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, d.location.uppercase())
        views.setTextColor(R.id.w_loc, accent)

        // Giờ (TextClock tự chạy): dấu hai chấm màu chủ đề
        views.setTextColor(R.id.w_colon, accent)

        // Ngày dương + ngày âm (màu chủ đề)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)

        // Thời tiết
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
    }
}

// =====================================================================================
// Kiểu "Việt Nam" (khung 4x3): cột trái = địa điểm (hoa, giãn chữ, màu chủ đề), tỉnh, giờ lớn (dấu hai chấm màu chủ đề),
// ngày dương, ngày âm + can chi (màu chủ đề), tọa độ, nhiệt độ, thời tiết + cao/thấp. Cột phải = bản đồ Việt Nam
// (VietnamMap vẽ bằng Canvas thành ảnh): đất liền + đảo lớn, Hoàng Sa và Trường Sa (chấm đảo, khung nét đứt, nhãn),
// chấm định vị theo lat/lon của địa điểm đang chọn (GPS hoặc người dùng chọn) + vòng sáng + nhãn tên.
// Nền thẻ = kính tối khói + loang màu chủ đề (ánh ấm góc trên phải và dưới trái). Trong suốt thì chỉ bỏ nền, bản đồ vẫn giữ.
// Mọi dữ liệu lấy từ cache (AppPrefs.getWeather) và assets/bảng dự phòng nên mất mạng vẫn hiển thị bình thường.
// =====================================================================================
object VietnamRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_vietnam

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    /** "Nghị Đức, Lâm Đồng" -> "Lâm Đồng". Bỏ phần tên nước ở cuối nếu có. */
    private fun provinceOf(locationName: String): String {
        val parts = locationName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val trimmed = if (parts.size >= 3 && parts.last().lowercase().replace(" ", "") in setOf("việtnam", "vietnam")) {
            parts.dropLast(1)
        } else parts
        return trimmed.getOrNull(1).orEmpty()
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.VIETNAM, R.drawable.bg_w_vietnam_card)

        // Loang màu chủ đề chỉ hiện khi có nền (Trong suốt thì ẩn; phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.VIETNAM)
        views.setViewVisibility(R.id.w_vn_tint, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_vn_tint, "setColorFilter", accent)

        // Màu chữ Sáng / Tối cho phần chữ riêng của kiểu này (id dùng chung đã được applyTextTone lo).
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.VIETNAM) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.VIETNAM)
        val primary = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
        val secondary = if (dark) TONE_DARK_SECONDARY else 0xFFFFFFFF.toInt() // chữ phụ: trắng
        val clockColor = if (dark) TONE_DARK_PRIMARY else 0xFFFFFFFF.toInt()
        views.setInt(R.id.w_vn_divider, "setBackgroundColor", if (dark) 0x33000000 else 0x33FFFFFF)

        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)

        // Địa điểm: ghim + chữ hoa giãn chữ (màu chủ đề), tỉnh bên dưới
        views.setInt(R.id.w_vn_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, VietnamMap.shortenPlace(d.location).uppercase())
        views.setTextColor(R.id.w_loc, accent)
        views.setTextViewText(R.id.w_vn_province, provinceOf(weather?.locationName.orEmpty()))
        views.setTextColor(R.id.w_vn_province, secondary)

        // Giờ (TextClock tự chạy): dấu hai chấm màu chủ đề
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_clock_hour, clockColor)
        views.setTextColor(R.id.w_clock_min, clockColor)

        // Ngày dương + ngày âm kèm can chi (màu chủ đề)
        val wd = d.solarShort.substringBefore(",").replace("Chủ Nhật", "CN").replace("Thứ ", "T.") // "T.3" / "CN"
        views.setTextViewText(R.id.w_solar, "$wd, ${d.dayOfMonth} tháng ${d.monthNum}") // "T.3, 8 tháng 12"
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)

        // Tọa độ: "≈ 11,1°B · 107,7°Đ" (chỉ hiện khi biết vị trí)
        if (lat != null && lon != null && !(lat == 0.0 && lon == 0.0)) {
            val vi = Locale("vi", "VN")
            views.setTextViewText(
                R.id.w_vn_coords,
                "≈ ${String.format(vi, "%.1f", Math.abs(lat))}°${if (lat >= 0) "B" else "N"} · " +
                    "${String.format(vi, "%.1f", Math.abs(lon))}°${if (lon >= 0) "Đ" else "T"}"
            )
            views.setViewVisibility(R.id.w_vn_coords, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.w_vn_coords, View.GONE)
        }
        views.setTextColor(R.id.w_vn_coords, secondary)

        // Thời tiết
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_desc, secondary)

        // Bản đồ: chấm định vị theo lat/lon của địa điểm hiện tại (đổi địa điểm => cập nhật widget => vẽ lại)
        views.setImageViewBitmap(
            R.id.w_vn_map,
            VietnamMap.render(context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark)
        )
        attachMapClick(context, views, R.id.w_vn_map, lat, lon, 7011)
    }
}

// =====================================================================================
// Kiểu "Việt Nam 2" — "Hải đồ đêm" (khung 4x3): nền kính khói (cùng bg_w_vietnam_card), Việt Nam màu cát chuyển san hô, vòng sóng lan ra biển
// như bản đồ độ sâu, bản đồ lớn nằm sát mép phải. Bên trái: chip địa điểm, giờ SERIF ĐẬM trắng, ngày dương, ngày âm
// (màu cát), viên thuốc kính thời tiết. Chấm GPS lấy từ lat/lon của địa điểm đang chọn (cache thời tiết).
// Nền kính = drawable của w_root; chọn "Trong suốt" thì chỉ bỏ nền, bản đồ (ảnh VietnamMap.renderNight) vẫn giữ.
// Ba chip (địa điểm, thời tiết, tên trên bản đồ) dùng kiểu ô lõm của Bento (bg_w_vn2_pill / vẽ trong VietnamMap).
// =====================================================================================
object Vietnam2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_vietnam2

    private val WHITE = 0xFFFFFFFF.toInt()
    private val WHITE_SOFT = 0xFFD5E3EA.toInt()   // chữ phụ trên nền xanh đêm
    private val SAND = 0xFFEBCFA0.toInt()         // dòng âm lịch (đúng màu mẫu)
    private val SAND_DARK = 0xFF8A4B1F.toInt()    // dòng âm lịch khi Trong suốt + Chữ tối

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    /** "Nghị Đức, Lâm Đồng" -> "Lâm Đồng". Bỏ phần tên nước ở cuối nếu có. */
    private fun provinceOf(locationName: String): String {
        val parts = locationName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val trimmed = if (parts.size >= 3 && parts.last().lowercase().replace(" ", "") in setOf("việtnam", "vietnam")) {
            parts.dropLast(1)
        } else parts
        return trimmed.getOrNull(1).orEmpty()
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.VIETNAM2, R.drawable.bg_w_vietnam2_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.VIETNAM2)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.VIETNAM2) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.VIETNAM2)
        val primary = if (dark) TONE_DARK_PRIMARY else WHITE
        val secondary = if (dark) TONE_DARK_SECONDARY else WHITE_SOFT

        // Hai viên thuốc kính (chip địa điểm + thời tiết): đặt rõ cả hai chiều vì launcher giữ view cũ
        val pillRes = if (dark) R.drawable.bg_w_vn2_pill_dark else R.drawable.bg_w_vn2_pill
        views.setInt(R.id.w_vn2_chip, "setBackgroundResource", pillRes)
        views.setInt(R.id.w_weather_block, "setBackgroundResource", pillRes)

        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)

        // Chip địa điểm: chấm màu chủ đề + "Nghị Đức, Lâm Đồng"
        views.setInt(R.id.w_vn2_dot, "setColorFilter", accent)
        val province = provinceOf(weather?.locationName.orEmpty())
        // TP.HCM: chip chỉ hiện "Phường X" (không kèm TP. HCM)
        val isHcm = province.replace(" ", "").lowercase() in setOf("tp.hcm", "tphcm", "tp.hồchíminh", "thànhphốhồchíminh")
        views.setTextViewText(R.id.w_loc, if (province.isBlank() || isHcm) d.location else "${d.location}, $province")
        views.setTextColor(R.id.w_loc, primary)

        // Giờ (TextClock tự chạy, serif đậm đặt trong layout): hai chữ số + dấu hai chấm cùng màu
        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_colon, primary)
        views.setTextColor(R.id.w_clock_min, primary)

        // Ngày dương + ngày âm (màu cát)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")
        views.setTextColor(R.id.w_lunar_line, if (dark) SAND_DARK else SAND)

        // Thời tiết trong viên thuốc kính
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_desc, secondary)

        // Chip dưới: Sự kiện sắp tới hoặc Việc cần làm (nút dưới khung xem trước)
        bindEventChip(context, views, WidgetStyle.VIETNAM2, pillRes, primary, if (dark) SAND_DARK else accent)

        // Bản đồ hải đồ: chấm GPS theo lat/lon hiện tại (đổi địa điểm => cập nhật widget => vẽ lại)
        views.setImageViewBitmap(
            R.id.w_vn2_map,
            VietnamMap.renderNight(context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark)
        )
        attachMapClick(context, views, R.id.w_map_hit, lat, lon, 7012)
    }
}

// =====================================================================================
// Kiểu "Việt Nam 3" — Bản đồ nhiệt độ cả nước (khung 4x3): nền kính + chip kính y hệt Việt Nam 2.
// Trái trên: chip vị trí, giờ serif lớn, ngày dương, âm lịch (vàng kem). Trái dưới: thẻ thời tiết.
// Nửa phải: bản đồ nhiệt (VietnamMap.renderTemperature) từ dữ liệu NationalTemps (cập nhật mỗi lần đồng bộ,
// lỗi mạng thì giữ lần trước, chưa có thì chỉ hình bản đồ trắng mờ) + ghim vị trí + chú giải 15°-35°.
// Chọn "Trong suốt" thì chỉ bỏ nền, bản đồ vẫn giữ.
// =====================================================================================
object Vietnam3Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_vietnam3

    private val WHITE = 0xFFFFFFFF.toInt()
    private val WHITE_SOFT = 0xFFD5E3EA.toInt()
    private val CREAM = 0xFFEBCFA0.toInt()        // dòng âm lịch vàng kem
    private val CREAM_DARK = 0xFF8A4B1F.toInt()   // khi Trong suốt + Chữ tối

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    /** "32°C" -> 32.0; "--°C" -> null. */
    private fun parseTemp(s: String?): Double? =
        Regex("-?\\d+(?:[.,]\\d+)?").find(s.orEmpty())?.value?.replace(',', '.')?.toDoubleOrNull()

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.VIETNAM3, R.drawable.bg_w_vietnam2_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.VIETNAM3)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.VIETNAM3) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.VIETNAM3)
        val primary = if (dark) TONE_DARK_PRIMARY else WHITE
        val secondary = if (dark) TONE_DARK_SECONDARY else WHITE_SOFT

        // Chip địa điểm + thẻ thời tiết: kính y hệt Việt Nam 2 (đặt rõ cả hai chiều vì launcher giữ view cũ)
        val pillRes = if (dark) R.drawable.bg_w_vn2_pill_dark else R.drawable.bg_w_vn2_pill
        views.setInt(R.id.w_vn3_chip, "setBackgroundResource", pillRes)
        views.setInt(R.id.w_weather_block, "setBackgroundResource", pillRes)

        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)

        views.setInt(R.id.w_vn3_dot, "setColorFilter", accent)
        // Chip chỉ lấy phần trước dấu phẩy đầu tiên (d.location đã được cắt sẵn: "Nghị Đức, Lâm Đồng" -> "Nghị Đức")
        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextColor(R.id.w_loc, primary)

        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_colon, primary)
        views.setTextColor(R.id.w_clock_min, primary)

        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")
        views.setTextColor(R.id.w_lunar_line, if (dark) CREAM_DARK else CREAM)

        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_desc, secondary)

        // Chip dưới: Sự kiện sắp tới hoặc Việc cần làm (nút dưới khung xem trước)
        bindEventChip(context, views, WidgetStyle.VIETNAM3, pillRes, primary, if (dark) CREAM_DARK else accent)

        // Bản đồ nhiệt: dữ liệu cả nước đọc từ cache (không cần mạng)
        val points = try { NationalTemps.load(context) } catch (_: Exception) { emptyList() }
        views.setImageViewBitmap(
            R.id.w_vn3_map,
            VietnamMap.renderTemperature(
                context, accent, points,
                if (onMap) lat else null, if (onMap) lon else null,
                parseTemp(weather?.currentTemp), d.location, dark
            )
        )
        attachMapClick(context, views, R.id.w_map_hit, lat, lon, 7013)
    }
}

// =====================================================================================
// Kiểu "Thời tiết" (khung 4x3): tập trung thời tiết. Nhiệt độ lớn + icon lớn; dải 7 ngày với ô "hôm nay"
// tô khối màu chủ đề, ngày có dông dùng icon VÀNG; ba chip liquid nổi khối (vị trí + giờ, ngày dương, âm lịch)
// có loang màu chủ đề. Icon vẽ bằng vector (ic_w_*) nhuộm màu bằng code; gặp emoji lạ thì hiện emoji dự phòng.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object WeatherRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_weather

    private val labelIds = listOf(R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label, R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label)
    private val numIds = listOf(R.id.w_day_1_num, R.id.w_day_2_num, R.id.w_day_3_num, R.id.w_day_4_num, R.id.w_day_5_num, R.id.w_day_6_num, R.id.w_day_7_num)
    private val imgIds = listOf(R.id.w_day_1_img, R.id.w_day_2_img, R.id.w_day_3_img, R.id.w_day_4_img, R.id.w_day_5_img, R.id.w_day_6_img, R.id.w_day_7_img)
    private val emojiIds = listOf(R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon, R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon)

    private val STORM_YELLOW = Color.parseColor("#F4C95D")
    private val STORM_YELLOW_ON_ACCENT = Color.parseColor("#9A6A00") // dông rơi đúng ô hôm nay (nền màu chủ đề): vàng đậm cho dễ đọc
    private val ICON_LIGHT = Color.parseColor("#F2F4F5")
    private val INK_ON_ACCENT = Color.parseColor("#0B1620")
    private val LABEL_GREY = Color.parseColor("#AAB4BA")
    private val TEMP_CREAM = Color.parseColor("#F4EEE4")

    internal enum class Kind { THUNDER, RAIN, CLOUD, PARTLY, SUN }

    /** Emoji của WidgetSnapshot -> loại icon vector. null = không nhận ra, hiện emoji dự phòng. */
    internal fun kindOf(emoji: String): Kind? = when {
        emoji.contains("⛈") || emoji.contains("🌩") || emoji.contains("⚡") -> Kind.THUNDER
        emoji.contains("🌧") || emoji.contains("🌦") || emoji.contains("☔") -> Kind.RAIN
        emoji.contains("⛅") || emoji.contains("🌤") || emoji.contains("🌥") -> Kind.PARTLY
        emoji.contains("☁") -> Kind.CLOUD
        emoji.contains("☀") || emoji.contains("🌞") -> Kind.SUN
        else -> null
    }

    @DrawableRes
    internal fun drawableOf(kind: Kind): Int = when (kind) {
        Kind.THUNDER -> R.drawable.ic_w_thunder
        Kind.RAIN -> R.drawable.ic_w_rain
        Kind.CLOUD -> R.drawable.ic_w_cloud
        Kind.PARTLY -> R.drawable.ic_w_partly
        Kind.SUN -> R.drawable.ic_w_sun
    }

    /** Gán icon cho một ô: vector nhuộm màu nếu nhận ra, ngược lại emoji. Đặt rõ cả hai chiều hiện/ẩn. */
    private fun bindIcon(views: RemoteViews, imgId: Int, emojiId: Int?, emoji: String, tint: Int) {
        val kind = kindOf(emoji)
        if (kind != null) {
            views.setImageViewResource(imgId, drawableOf(kind))
            views.setInt(imgId, "setColorFilter", tint)
            views.setViewVisibility(imgId, View.VISIBLE)
            if (emojiId != null) views.setViewVisibility(emojiId, View.GONE)
        } else if (emojiId != null) {
            views.setTextViewText(emojiId, emoji)
            views.setViewVisibility(emojiId, View.VISIBLE)
            views.setViewVisibility(imgId, View.GONE)
        } else {
            views.setImageViewResource(imgId, R.drawable.ic_w_cloud)
            views.setInt(imgId, "setColorFilter", tint)
            views.setViewVisibility(imgId, View.VISIBLE)
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.WEATHER, R.drawable.bg_w_glass_soft)

        // Loang màu chủ đề ở góc nền: chỉ hiện khi có nền (Trong suốt thì ẩn, phải đặt rõ cả hai chiều)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.WEATHER)
        views.setViewVisibility(R.id.w_wx_glow, if (transparent) View.GONE else View.VISIBLE)
        views.setInt(R.id.w_wx_glow, "setColorFilter", accent)

        // Chữ Sáng / Tối (cùng quy tắc applyTextTone): chỉ tối khi người dùng đã bật công tắc và đang Trong suốt.
        // Các id dùng chung (w_loc, w_solar, w_lunar_line, w_desc, w_hilo, nhãn/số ngày) đã được applyTextTone lo,
        // đoạn dưới chỉ lo phần riêng của kiểu này (nhiệt độ, giờ, số ngày hôm nay, icon).
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.WEATHER) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.WEATHER)
        val primary = if (dark) TONE_DARK_PRIMARY else ICON_LIGHT
        val secondary = if (dark) TONE_DARK_SECONDARY else LABEL_GREY

        // Loang màu chủ đề trong ba chip liquid + ô hôm nay + đường kẻ
        views.setInt(R.id.w_loc_tint, "setColorFilter", accent)
        views.setInt(R.id.w_solar_tint, "setColorFilter", accent)
        views.setInt(R.id.w_lunar_tint, "setColorFilter", accent)
        views.setInt(R.id.w_day_1_pill, "setColorFilter", accent)
        views.setInt(R.id.w_divider, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x55000000)
        views.setTextColor(R.id.w_clock_time, primary)

        // Chip 1: vị trí (giờ là TextClock tự chạy)
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")

        // Hiện tại: nhiệt độ lớn + mô tả + cao/thấp/ẩm + icon lớn (dông = vàng, còn lại = màu chủ đề)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, if (dark) TONE_DARK_PRIMARY else TEMP_CREAM)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(
            R.id.w_hilo,
            "↑ ${d.maxTemp.ifBlank { "--" }}  ↓ ${d.minTemp.ifBlank { "--" }} · ${d.humidity.ifBlank { "--" }}"
        )
        val nowTint = if (kindOf(d.emoji) == Kind.THUNDER) STORM_YELLOW else accent
        bindIcon(views, R.id.w_wx_icon, null, d.emoji, nowTint)

        // Chip 2 + 3: ngày dương, âm lịch (+ can chi nếu có)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth}/${d.monthNum}")
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "Âm lịch ${d.lunarDay}/${d.lunarMonth}$lunarYear")

        // 7 ngày: ô đầu = hôm nay (nền màu chủ đề, chữ tối); ngày dông = icon vàng
        for (i in 0..6) {
            val today = i == 0
            val day = d.week[i]
            views.setTextViewText(labelIds[i], day.label)
            views.setTextViewText(numIds[i], day.dayNum)
            views.setTextColor(labelIds[i], if (today) INK_ON_ACCENT else secondary)
            views.setTextColor(numIds[i], if (today) INK_ON_ACCENT else primary)

            val tint = when {
                kindOf(day.icon) == Kind.THUNDER -> if (today) STORM_YELLOW_ON_ACCENT else STORM_YELLOW
                today -> INK_ON_ACCENT
                else -> primary
            }
            bindIcon(views, imgIds[i], emojiIds[i], day.icon, tint)
        }
    }
}

// =====================================================================================
// Kiểu "Gradient" (khung 4x3): nền gradient chéo 3 màu được PHỐI LẠI từ màu chủ đề của app (kiểu hoàng hôn:
// đầu ấm / giữa = màu chủ đề / cuối lạnh), giờ cỡ lớn nét mảnh, chỉ có một vòng tròn mờ ở góc làm hình minh họa.
// Bên dưới giờ: ngày dương, chip ngày âm (kính trắng mờ), hàng thời tiết (icon vector + nhiệt độ + mô tả).
// KHÔNG có lựa chọn Nền / Trong suốt (nền gradient là bản sắc của kiểu này) nhưng vẫn có công tắc "Chữ tối"
// (WidgetBgPrefs.isDarkText): tắt = chữ trắng, bật = chữ tối cho gradient sáng. Khác các kiểu khác, công tắc này
// có tác dụng ngay cả khi không Trong suốt, và không tự đổi theo giao diện sáng/tối của app (xem MainActivity).
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
internal object GradientBackground {
    // Kích thước ảnh nền: tỉ lệ 4:3, đủ mịn cho gradient, nhẹ (~0,7 MB). ImageView kéo giãn (fitXY) cho vừa widget.
    private const val W = 480
    private const val H = 360
    // Bo góc (px trong ảnh) ~ 28dp khi kéo giãn ra widget 4x3. Muốn bo nhiều hơn: tăng số này.
    private const val CORNER_PX = 44f

    /** 3 màu [đầu, giữa, cuối] phối từ màu chủ đề. Chỉnh độ lệch sắc / độ đậm ở đây nếu muốn đổi cảm giác. */
    fun palette(accent: Int): IntArray {
        val hsv = FloatArray(3)
        Color.colorToHSV(accent, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        fun mix(hueShift: Float, s: Float, v: Float): Int {
            val h = (((hue + hueShift) % 360f) + 360f) % 360f
            return Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
        }
        return intArrayOf(
            mix(-28f, (sat * 0.50f).coerceIn(0.32f, 0.50f), 0.98f), // đầu: sáng, lệch ấm
            mix(0f, (sat * 0.60f).coerceIn(0.38f, 0.58f), 0.90f),   // giữa: màu chủ đề, pastel
            mix(38f, (sat * 0.70f).coerceIn(0.45f, 0.68f), 0.86f)   // cuối: lệch lạnh, đậm hơn một chút
        )
    }

    fun render(accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            shader = LinearGradient(
                0f, 0f, W.toFloat(), H.toFloat(),
                palette(accent), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        }
        Canvas(bmp).drawRoundRect(RectF(0f, 0f, W.toFloat(), H.toFloat()), CORNER_PX, CORNER_PX, paint)
        return bmp
    }
}

object GradientRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_gradient

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val WHITE_SOFT = 0xCCFFFFFF.toInt() // chữ phụ: trắng 80%

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)

        // Nền gradient phối từ màu chủ đề
        views.setImageViewBitmap(R.id.w_gr_bg, GradientBackground.render(accent))

        // Chữ Sáng / Tối: chỉ phụ thuộc công tắc (không cần Trong suốt). Đặt rõ cả hai chiều cho MỌI chữ,
        // vì applyTextTone() chạy trước và có thể đã tô màu kem cho các id dùng chung.
        val dark = WidgetBgPrefs.isDarkText(context, WidgetStyle.GRADIENT)
        val primary = if (dark) TONE_DARK_PRIMARY else WHITE
        val secondary = if (dark) TONE_DARK_SECONDARY else WHITE_SOFT

        // Lời chào + vị trí
        views.setTextViewText(R.id.w_greeting, d.greeting)
        views.setTextColor(R.id.w_greeting, primary)
        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextColor(R.id.w_loc, secondary)

        // Giờ (TextClock tự chạy) chỉ cần đổi màu
        views.setTextColor(R.id.w_clock_hour, primary)

        // Ngày dương + chip ngày âm
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay} tháng ${d.lunarMonth} Âm lịch")
        views.setTextColor(R.id.w_lunar_line, primary)

        // Thời tiết: icon vector (emoji lạ thì hiện emoji dự phòng), nhiệt độ, mô tả + cao/thấp
        val kind = WeatherRenderer.kindOf(d.emoji)
        if (kind != null) {
            views.setImageViewResource(R.id.w_gr_icon, WeatherRenderer.drawableOf(kind))
            views.setInt(R.id.w_gr_icon, "setColorFilter", primary)
            views.setViewVisibility(R.id.w_gr_icon, View.VISIBLE)
            views.setViewVisibility(R.id.w_emoji, View.GONE)
        } else {
            views.setTextViewText(R.id.w_emoji, d.emoji)
            views.setViewVisibility(R.id.w_emoji, View.VISIBLE)
            views.setViewVisibility(R.id.w_gr_icon, View.GONE)
        }
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_desc, secondary)
    }
}

// =====================================================================================
// Kiểu "Sự kiện" (khung 4x3): kính khói như Bento/Aurora. Hàng 1: vị trí | chip tiết khí. Hàng 2: giờ serif lớn,
// ngày dương, chip âm lịch | thời tiết. Hàng 3: 3 ô lõm gọn (sự kiện gần nhất: giỗ, sinh nhật,
// lễ Tết, sự kiện thêm tay) với "còn N ngày" số vàng. Dữ liệu sự kiện lấy từ UpcomingEvents.kt.
// =====================================================================================
object EventRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_event

    private class Tile(
        val box: Int, val tint: Int, val title: Int, val date: Int,
        val daysBox: Int, val pre: Int, val num: Int, val suf: Int
    )

    private val tiles = listOf(
        Tile(R.id.w_ev_1_tile, R.id.w_ev_1_tint, R.id.w_ev_1_title, R.id.w_ev_1_date,
            R.id.w_ev_1_days, R.id.w_ev_1_pre, R.id.w_ev_1_num, R.id.w_ev_1_suf),
        Tile(R.id.w_ev_2_tile, R.id.w_ev_2_tint, R.id.w_ev_2_title, R.id.w_ev_2_date,
            R.id.w_ev_2_days, R.id.w_ev_2_pre, R.id.w_ev_2_num, R.id.w_ev_2_suf),
        Tile(R.id.w_ev_3_tile, R.id.w_ev_3_tint, R.id.w_ev_3_title, R.id.w_ev_3_date,
            R.id.w_ev_3_days, R.id.w_ev_3_pre, R.id.w_ev_3_num, R.id.w_ev_3_suf)
    )

    /** Viền chip âm lịch vẽ sẵn bằng Bitmap (giống AuroraRenderer; tránh setColorFilter tô kín hình chỉ có stroke). */
    private fun pillOutline(color: Int, w: Int = 360, h: Int = 60, stroke: Float = 2f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = Color.argb(0xB3, Color.red(color), Color.green(color), Color.blue(color))
        }
        val r = h / 2f
        Canvas(bmp).drawRoundRect(RectF(stroke, stroke, w - stroke, h - stroke), r, r, paint)
        return bmp
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.EVENT, R.drawable.bg_w_bento_card)

        // Chip tiết khí (kính pha màu chủ đề) + viền chip âm lịch
        views.setInt(R.id.w_term_tint, "setColorFilter", accent)
        // Đã bỏ viền vàng quanh chip âm lịch: ẩn ImageView viền (đặt rõ GONE vì launcher giữ view cũ)
        views.setViewVisibility(R.id.w_lunar_outline, View.GONE)

        // Chữ màu chủ đề
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextColor(R.id.w_term, accent)
        views.setTextColor(R.id.w_lunar_line, accent)

        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextViewText(R.id.w_term, d.solarTerm)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")

        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")

        // Ba sự kiện gần nhất. Phải đặt rõ cả hai chiều (hiện / ẩn) vì launcher giữ lại view cũ khi cập nhật.
        if (WidgetBgPrefs.isTodoMode(context, WidgetStyle.EVENT)) {
            // Nút "Việc cần làm": 3 việc gần nhất còn lại trong ngày (xong / qua giờ thì việc dưới được đẩy lên)
            val tasks = try { TodoWidgetData.next(context, tiles.size) } catch (_: Exception) { emptyList() }
            for (i in tiles.indices) bindTodoTile(views, tiles[i], tasks.getOrNull(i), accent, blank = i == 0 && tasks.isEmpty())
        } else {
            val events = try { UpcomingEvents.next(context, tiles.size) } catch (_: Exception) { emptyList() }
            for (i in tiles.indices) bindTile(views, tiles[i], events.getOrNull(i), accent, showEmptyHint = i == 0 && events.isEmpty())
        }

        // Vị trí, dòng ngày dưới tên sự kiện, chữ "còn" / "ngày": TRẮNG + ĐẬM (đậm đã đặt trong widget_event.xml).
        // Đặt rõ màu ở đây vì applyTextTone() chạy trước và có thể đã tô màu xám kem cho các id dùng chung.
        // Chỉ khi người dùng đã bật "Chữ tối" lúc Trong suốt thì mới dùng chữ tối để còn đọc được trên hình nền sáng.
        val darkText = WidgetBgPrefs.isToneTouched(context, WidgetStyle.EVENT) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.EVENT) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.EVENT)
        val infoColor = if (darkText) TONE_DARK_PRIMARY else Color.WHITE
        views.setTextColor(R.id.w_loc, infoColor)
        for (t in tiles) {
            views.setTextColor(t.date, infoColor)
            views.setTextColor(t.pre, infoColor)
            views.setTextColor(t.suf, infoColor)
        }
    }

    /** Ô việc cần làm: tên việc, "Hôm nay", giờ to bên phải. Không có việc nào thì ô đầu để trống (INVISIBLE giữ chỗ), hai ô sau ẩn. */
    private fun bindTodoTile(views: RemoteViews, t: Tile, task: TodoTaskItem?, accent: Int, blank: Boolean) {
        views.setInt(t.tint, "setColorFilter", accent)
        views.setInt(t.tint, "setImageAlpha", 96)
        views.setTextColor(t.num, accent)
        if (task == null) {
            views.setViewVisibility(t.box, if (blank) View.INVISIBLE else View.GONE)
            views.setTextViewText(t.title, "")
            views.setTextViewText(t.date, "")
            views.setViewVisibility(t.daysBox, View.GONE)
            return
        }
        views.setViewVisibility(t.box, View.VISIBLE)
        views.setViewVisibility(t.daysBox, View.VISIBLE)
        views.setTextViewText(t.title, task.title)
        views.setTextViewText(t.date, "Hôm nay")
        views.setViewVisibility(t.pre, View.GONE)
        views.setViewVisibility(t.suf, View.GONE)
        views.setTextViewText(t.num, task.timeFormatted)
        views.setTextViewTextSize(t.num, TypedValue.COMPLEX_UNIT_DIP, 18f)
    }

    private fun bindTile(views: RemoteViews, t: Tile, e: UpcomingEvent?, accent: Int, showEmptyHint: Boolean) {
        // Loang màu chủ đề trên ô lõm: nhẹ hơn ô lớn của Bento (tăng/giảm số 96, tối đa 255)
        views.setInt(t.tint, "setColorFilter", accent)
        views.setInt(t.tint, "setImageAlpha", 96)
        views.setTextColor(t.num, accent)

        if (e == null) {
            views.setViewVisibility(t.box, if (showEmptyHint) View.VISIBLE else View.GONE)
            views.setTextViewText(t.title, "Chưa có sự kiện sắp tới")
            views.setTextViewText(t.date, "Thêm sự kiện trong mục Lịch")
            views.setViewVisibility(t.daysBox, View.GONE)
            return
        }
        views.setViewVisibility(t.box, View.VISIBLE)
        views.setViewVisibility(t.daysBox, View.VISIBLE)
        views.setTextViewText(t.title, e.title)
        views.setTextViewText(t.date, e.dateText)
        if (e.daysLeft <= 0) {
            views.setViewVisibility(t.pre, View.GONE)
            views.setViewVisibility(t.suf, View.GONE)
            views.setTextViewText(t.num, "Hôm nay")
            views.setTextViewTextSize(t.num, TypedValue.COMPLEX_UNIT_DIP, 15f)
        } else {
            views.setViewVisibility(t.pre, View.VISIBLE)
            views.setViewVisibility(t.suf, View.VISIBLE)
            views.setTextViewText(t.num, e.daysLeft.toString())
            views.setTextViewTextSize(t.num, TypedValue.COMPLEX_UNIT_DIP, 22f)
        }
    }
}

// =====================================================================================
// Kiểu "Giáng sinh" (khung 4x3): đồng hồ kim có 12 bóng đèn quanh mặt, ngôi sao ở đỉnh (12 giờ); bên phải 4 chip
// (ngày dương, âm lịch, thời tiết, vị trí); chip dưới cùng đếm ngày Giáng sinh trong tháng 12 (1/12..25/12); các ngày còn lại của năm thì chip này
// chuyển sang sự kiện sắp tới gần nhất (UpcomingEvents: sự kiện người dùng thêm đứng trước, không có mới đến lễ hằng năm).
// Nền thẻ = kính, đồng hồ + các chip = ô lõm (cùng bộ drawable bg_w_bento_*). Mặt đồng hồ vẽ bằng Bitmap (XmasDial),
// kim là AnalogClock nên tự chạy theo phút. Chữ Sáng / Tối: bật kim + chữ tối khi Trong suốt.
// =====================================================================================
object XmasRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_xmas

    /** Ngày đếm ngược tới: 25/12. Muốn đếm tới đêm Giáng sinh thì đổi XMAS_DAY thành 24. */
    private const val XMAS_MONTH = Calendar.DECEMBER
    private const val XMAS_DAY = 25

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private val GOLD = Color.parseColor("#FFC247")
    private val GOLD_DARK = Color.parseColor("#B7791F")

    private class BottomChip(val text: String, val whenText: String)

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun bottomChip(context: Context): BottomChip {
        val now = trueCalendar(VN_TZ)
        val m = now.get(Calendar.MONTH)
        val d = now.get(Calendar.DAY_OF_MONTH)
        val xmasText = "${pad(XMAS_DAY)}/${pad(XMAS_MONTH + 1)}"

        // Từ 1/12 đến hết 25/12: đếm ngược Giáng sinh. Các ngày còn lại trong năm: sự kiện sắp tới gần nhất.
        if (m == XMAS_MONTH && d <= XMAS_DAY) {
            val left = XMAS_DAY - d
            return if (left <= 0) BottomChip("Hôm nay là Giáng sinh", xmasText)
            else BottomChip("Còn $left ngày đến Giáng sinh", xmasText)
        }

        val e = (try { UpcomingEvents.next(context, 1).firstOrNull() } catch (_: Exception) { null })
            ?: return BottomChip("Chưa có sự kiện sắp tới", "")
        val text = if (e.daysLeft <= 0) "Hôm nay: ${e.title}" else "Còn ${e.daysLeft} ngày đến ${e.title}"
        return BottomChip(text, e.dateText.take(5)) // "06/01/2027 · 29/11 ÂL" -> "06/01"
    }

    /** Viền chip âm lịch vẽ sẵn bằng Bitmap (setColorFilter tô kín hình chỉ có stroke nên không dùng drawable). */
    private fun pillOutline(color: Int, w: Int = 360, h: Int = 70, stroke: Float = 2.5f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = Color.argb(0xB3, Color.red(color), Color.green(color), Color.blue(color))
        }
        val r = h / 2f
        Canvas(bmp).drawRoundRect(RectF(stroke, stroke, w - stroke, h - stroke), r, r, paint)
        return bmp
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.XMAS, R.drawable.bg_w_bento_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.XMAS)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.XMAS) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.XMAS)
        val primary = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
        val secondary = if (dark) TONE_DARK_SECONDARY else TONE_LIGHT_SECONDARY
        val gold = if (dark) GOLD_DARK else GOLD

        // Đồng hồ: mặt số (Bitmap) + kim (AnalogClock sáng / tối; đặt rõ cả hai chiều vì launcher giữ view cũ)
        views.setImageViewBitmap(R.id.w_xmas_dial, XmasDial.render(dark))
        views.setViewVisibility(R.id.w_xmas_hands, if (dark) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.w_xmas_hands_dark, if (dark) View.VISIBLE else View.GONE)
        views.setTextColor(R.id.w_xmas_time, secondary)

        // Chip ngày dương (loang màu chủ đề) + chip dưới
        views.setInt(R.id.w_xmas_date_tint, "setColorFilter", accent)
        views.setInt(R.id.w_xmas_date_tint, "setImageAlpha", 140)
        views.setInt(R.id.w_xmas_chip_tint, "setColorFilter", accent)
        views.setInt(R.id.w_xmas_chip_tint, "setImageAlpha", 80)
        val c = trueCalendar(VN_TZ)
        views.setTextViewText(R.id.w_xmas_weekday, d.weekdayFull)
        views.setTextColor(R.id.w_xmas_weekday, secondary)
        views.setTextViewText(
            R.id.w_xmas_date,
            "${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)}/${c.get(Calendar.YEAR)}"
        )
        views.setTextColor(R.id.w_xmas_date, primary)

        // Chip âm lịch: viền + chữ màu chủ đề
        views.setImageViewBitmap(R.id.w_lunar_outline, pillOutline(accent))
        views.setTextViewText(R.id.w_lunar_line, d.lunarShort)
        views.setTextColor(R.id.w_lunar_line, accent)

        // Chip thời tiết: dùng emoji thời tiết của máy (d.emoji)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, secondary)

        // Chip vị trí
        // Chỉ lấy phần địa danh trước dấu phẩy đầu tiên (d.location đã được cắt sẵn như vậy)
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
        views.setTextColor(R.id.w_loc, primary)

        // Chip dưới cùng
        val chip = bottomChip(context)
        views.setTextViewText(R.id.w_xmas_text, chip.text)
        views.setTextColor(R.id.w_xmas_text, primary)
        views.setTextViewText(R.id.w_xmas_when, chip.whenText)
        views.setTextColor(R.id.w_xmas_when, gold)
    }
}

/**
 * Mặt đồng hồ Giáng sinh: 11 bóng đèn màu + ngôi sao ở 12 giờ, mặt kính lõm, vạch giờ, số 12/3/6/9.
 * Bitmap vuông; tâm mặt = tâm ảnh, bán kính mặt = 0,4225 cạnh (khớp với kim vẽ trong xmas_hand_*.xml, khung 400x400).
 * Muốn đổi màu bóng đèn: sửa BULBS. Giờ số nhỏ dưới tâm là TextClock trong layout.
 */
internal object XmasDial {
    private val BULBS = intArrayOf(
        0xFFFF5252.toInt(), // đỏ
        0xFFFFD740.toInt(), // vàng
        0xFF40C4FF.toInt(), // xanh dương
        0xFF69F0AE.toInt(), // xanh lá
        0xFFFF80AB.toInt()  // hồng
    )

    fun render(dark: Boolean, size: Int = 520): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val s = size.toFloat()
        val c = s / 2f
        val faceR = s * 0.4225f
        val ringR = s * 0.4425f
        val bulbR = s * 0.058f
        val dotR = s * 0.026f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // ---- Mặt kính lõm: nền tối, thân sáng chéo, vệt sáng mép trên, bóng đáy, viền ----
        p.style = Paint.Style.FILL
        p.color = 0x33000000
        cv.drawCircle(c, c, faceR, p)
        p.shader = LinearGradient(c - faceR, c - faceR, c + faceR, c + faceR, 0x38FFFFFF, 0x0AFFFFFF, Shader.TileMode.CLAMP)
        cv.drawCircle(c, c, faceR, p)
        p.shader = LinearGradient(
            0f, c - faceR, 0f, c + faceR,
            intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x00000000, 0x40000000),
            floatArrayOf(0f, 0.16f, 0.78f, 1f), Shader.TileMode.CLAMP
        )
        cv.drawCircle(c, c, faceR, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.009f
        p.color = 0x8CFFFFFF.toInt()
        cv.drawCircle(c, c, faceR, p)

        val ink = if (dark) 0xFF1C1B1F.toInt() else 0xFFFFFFFF.toInt()
        fun inkA(a: Int) = (ink and 0x00FFFFFF) or (a shl 24)

        // ---- Cung sáng trang trí ở góc trên trái ----
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.017f
        p.color = inkA(0x80)
        val arcR = faceR * 0.87f
        cv.drawArc(RectF(c - arcR, c - arcR, c + arcR, c + arcR), 218f, 41f, false, p)

        // ---- 12 vạch giờ ----
        p.strokeWidth = s * 0.011f
        p.color = inkA(0xB0)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val sin = Math.sin(a).toFloat(); val cos = Math.cos(a).toFloat()
            cv.drawLine(c + sin * faceR * 0.68f, c - cos * faceR * 0.68f, c + sin * faceR * 0.79f, c - cos * faceR * 0.79f, p)
        }

        // ---- Số 12 / 3 / 6 / 9 ----
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkA(0xE6)
            textSize = s * 0.072f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val fm = tp.fontMetrics
        val numR = faceR * 0.48f
        val numbers = listOf(0 to "12", 3 to "3", 6 to "6", 9 to "9")
        for ((h, label) in numbers) {
            val a = Math.toRadians(h * 30.0)
            cv.drawText(label, c + Math.sin(a).toFloat() * numR, c - Math.cos(a).toFloat() * numR - (fm.ascent + fm.descent) / 2f, tp)
        }

        // ---- 11 bóng đèn (giờ 1..11) + ngôi sao ở 12 giờ ----
        p.style = Paint.Style.FILL
        for (i in 1 until 12) {
            val a = Math.toRadians(i * 30.0)
            val x = c + Math.sin(a).toFloat() * ringR
            val y = c - Math.cos(a).toFloat() * ringR
            val color = BULBS[(i - 1) % BULBS.size]
            p.color = (color and 0x00FFFFFF) or (0x55 shl 24) // quầng mờ
            cv.drawCircle(x, y, bulbR, p)
            p.color = color
            cv.drawCircle(x, y, dotR, p)
        }
        // Ngôi sao: đĩa sáng lớn hơn bóng một chút, sao vàng 5 cánh
        val sx = c
        val sy = c - ringR
        val discR = bulbR * 1.25f
        p.color = 0x70FFFFFF
        cv.drawCircle(sx, sy, discR, p)
        val star = Path()
        val outer = discR * 0.78f
        val inner = outer * 0.45f
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) outer else inner
            val a = Math.toRadians(-90.0 + k * 36.0)
            val px = sx + Math.cos(a).toFloat() * r
            val py = sy + Math.sin(a).toFloat() * r
            if (k == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        p.color = 0xFFFFC857.toInt()
        cv.drawPath(star, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.006f
        p.strokeJoin = Paint.Join.ROUND
        p.color = 0xFFFFE9A8.toInt()
        cv.drawPath(star, p)
        return bmp
    }
}

// =====================================================================================
// Kiểu "Giáng sinh 2" (khung 4x2) "Đêm đèn lấp lánh": nền đỏ đen + viền vàng, dây đèn phát sáng (ảnh tĩnh) ở mép trên, giờ lớn, ngày dương, chip âm lịch (ô kính lõm + viền vàng), thời tiết (emoji của máy),
// địa điểm (chỉ lấy phần trước dấu phẩy đầu tiên), cây thông. Trong suốt: bỏ nền + viền vàng, vẫn giữ dây đèn.
// =====================================================================================
object Xmas2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_xmas2

    private val GOLD = Color.parseColor("#F5B80F")
    private val GOLD_DARK = Color.parseColor("#B7791F")

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun pillOutline(color: Int, w: Int = 360, h: Int = 64, stroke: Float = 2.5f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = Color.argb(0xE6, Color.red(color), Color.green(color), Color.blue(color))
        }
        val r = h / 2f
        Canvas(bmp).drawRoundRect(RectF(stroke, stroke, w - stroke, h - stroke), r, r, paint)
        return bmp
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        // Nền đỏ đen + viền vàng cùng nằm trong bg_w_xmas2_card nên Trong suốt bỏ cả hai
        applyWidgetBackground(context, views, WidgetStyle.XMAS2, R.drawable.bg_w_xmas2_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.XMAS2)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.XMAS2) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.XMAS2)
        val primary = if (dark) TONE_DARK_PRIMARY else TONE_LIGHT_PRIMARY
        val secondary = if (dark) TONE_DARK_SECONDARY else TONE_LIGHT_SECONDARY
        val gold = if (dark) GOLD_DARK else GOLD

        // Dây đèn: ảnh tĩnh phát sáng
        views.setImageViewBitmap(R.id.w_xmas2_lights, Xmas2Lights.render(dark))

        // Giờ (TextClock tự chạy) + ngày dương
        val c = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        views.setTextColor(R.id.w_x2_time, primary)
        views.setTextViewText(
            R.id.w_solar,
            "${d.weekdayFull}, ${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)}/${c.get(Calendar.YEAR)}"
        )
        views.setTextColor(R.id.w_solar, secondary)

        // Chip âm lịch: viền + chữ vàng
        val lunarYear = if (d.lunarYear.isBlank()) "" else " • ${d.lunarYear}"
        views.setImageViewBitmap(R.id.w_lunar_outline, pillOutline(gold))
        views.setTextViewText(R.id.w_lunar_line, "ÂL: ${d.lunarDay}/${d.lunarMonth}$lunarYear")
        views.setTextColor(R.id.w_lunar_line, gold)

        // Thời tiết: emoji của máy + nhiệt độ vàng
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, "${d.temp}C")
        views.setTextColor(R.id.w_temp, gold)
        views.setTextViewText(R.id.w_desc, "${d.desc} · ${d.humidity.ifBlank { "--" }}")
        views.setTextColor(R.id.w_desc, secondary)

        // Địa điểm: d.location đã là phần trước dấu phẩy đầu tiên
        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextColor(R.id.w_loc, primary)
        views.setTextColor(R.id.w_x2_dot, gold)
    }
}

/**
 * Dây đèn mép trên của "Giáng sinh 2": dây võng 3 nhịp, 9 bóng màu treo bên dưới, mỗi bóng có quầng sáng tỏa (RadialGradient).
 * Ảnh tĩnh (không nhấp nháy). Bitmap tỉ lệ ~ 7,4:1 (khớp khung 46dp x ~340dp).
 * Sáng hơn / tỏa rộng hơn: tăng 0xCC (độ đậm quầng) hoặc 0.20f (bán kính quầng).
 */
internal object Xmas2Lights {
    private val COLORS = intArrayOf(
        0xFFFF5252.toInt(), 0xFFFFD740.toInt(), 0xFF40C4FF.toInt(),
        0xFF69F0AE.toInt(), 0xFFFF80AB.toInt()
    )

    fun render(dark: Boolean, w: Int = 1000, h: Int = 135): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val wf = w.toFloat(); val hf = h.toFloat()
        val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = hf * 0.022f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = if (dark) 0xCC546E7A.toInt() else 0xCC90A4AE.toInt()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Mỗi nhịp: điểm đầu, điểm điều khiển (võng xuống), điểm cuối
        val segs = arrayOf(
            floatArrayOf(0.02f, 0.20f, 0.205f, 0.80f, 0.39f, 0.20f),
            floatArrayOf(0.39f, 0.20f, 0.565f, 0.80f, 0.74f, 0.20f),
            floatArrayOf(0.74f, 0.20f, 0.87f, 0.72f, 0.98f, 0.20f)
        )
        val path = Path()
        path.moveTo(segs[0][0] * wf, segs[0][1] * hf)
        for (sg in segs) path.quadTo(sg[2] * wf, sg[3] * hf, sg[4] * wf, sg[5] * hf)
        cv.drawPath(path, wire)

        var n = 0
        for (sg in segs) {
            for (t in floatArrayOf(0.2f, 0.5f, 0.8f)) {
                val u = 1f - t
                val x = (u * u * sg[0] + 2f * u * t * sg[2] + t * t * sg[4]) * wf
                val y = (u * u * sg[1] + 2f * u * t * sg[3] + t * t * sg[5]) * hf
                val by = y + hf * 0.10f // bóng treo dưới dây
                val color = COLORS[n % COLORS.size]
                val rgb = color and 0x00FFFFFF
                cv.drawLine(x, y, x, by, wire)
                // Quầng sáng tỏa mềm
                val glowR = hf * 0.20f
                fill.shader = RadialGradient(
                    x, by, glowR,
                    intArrayOf(rgb or (0xCC shl 24), rgb or (0x55 shl 24), rgb),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                )
                cv.drawCircle(x, by, glowR, fill)
                fill.shader = null
                // Vỏ bóng + lõi sáng
                fill.color = color
                cv.drawCircle(x, by, hf * 0.062f, fill)
                fill.color = 0xB3FFFFFF.toInt()
                cv.drawCircle(x - hf * 0.015f, by - hf * 0.018f, hf * 0.02f, fill)
                n++
            }
        }
        return bmp
    }
}
