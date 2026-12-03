package com.mrwind.vn

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import androidx.annotation.LayoutRes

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
        bind(context, views, WidgetSnapshot.load(context))
        attachClicks(context, views)
        return views
    }

    /**
     * Quy ước id dùng chung cho mọi layout kiểu cố định:
     *   w_root          -> mở app
     *   w_weather_block -> chạm để cập nhật thời tiết
     *   w_clock         -> mở app đồng hồ
     */
    private fun attachClicks(context: Context, views: RemoteViews) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val open = Intent(context, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        views.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(context, 7001, open, flags))

        // Tái dùng luôn cơ chế làm mới của widget cũ (WeatherLunarWidget.onReceive)
        val refresh = Intent(context, WeatherLunarWidget::class.java).apply {
            action = WeatherLunarWidget.ACTION_REFRESH_WEATHER
        }
        views.setOnClickPendingIntent(R.id.w_weather_block, PendingIntent.getBroadcast(context, 7002, refresh, flags))

        // Cần đổi `private fun buildClockLaunchIntent` trong WeatherLunarWidget thành `internal fun`
        views.setOnClickPendingIntent(
            R.id.w_clock,
            PendingIntent.getActivity(context, 7003, WeatherLunarWidget.buildClockLaunchIntent(context), flags)
        )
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
// Kiểu "Tối giản": tất cả căn giữa, đồng hồ mảnh lớn, hai dòng thông tin
// =====================================================================================
object MinimalRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_minimal

    // Lưu riêng lựa chọn Nền / Trong suốt của kiểu Tối giản (không cần sửa AppPrefs.kt)
    private const val PREFS_NAME = "widget_minimal_style"
    private const val KEY_TRANSPARENT = "transparent_bg"

    /** true = widget Tối giản không có nền. Mặc định false = có nền như hiện tại. */
    fun isTransparent(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_TRANSPARENT, false)

    fun setTransparent(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_TRANSPARENT, value).apply()
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        // Nền / Trong suốt. Phải đặt rõ cả hai trường hợp: khi widget trên màn hình chính được cập nhật,
        // launcher giữ lại view cũ nên nếu chỉ "bỏ nền" mà không "trả nền" thì đổi ngược lại sẽ không có nền.
        if (isTransparent(context)) {
            views.setInt(R.id.w_root, "setBackgroundColor", Color.TRANSPARENT)
        } else {
            views.setInt(R.id.w_root, "setBackgroundResource", R.drawable.bg_w_card_dark)
        }
        views.setTextViewText(R.id.w_greeting, d.greeting.uppercase())
        views.setTextColor(R.id.w_greeting, accent)
        views.setTextViewText(R.id.w_line_date, "${d.solarLine}  ·  ${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_line_weather, "${d.temp}  ·  ${d.desc}  ·  ${d.location}")
        views.setInt(R.id.w_accent_bar, "setBackgroundColor", accent)
    }
}
