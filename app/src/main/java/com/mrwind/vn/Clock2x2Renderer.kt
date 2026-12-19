package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Clock 2x2" (2x2): nền kính trong; địa điểm, giờ BOLD (dấu hai chấm màu chủ đề), ngày dương,
// chip âm lịch kính (chữ màu chủ đề), hàng thời tiết (icon, nhiệt độ, mô tả, cao / thấp).
// Nền / Trong suốt / độ trong / Chữ tối như các kiểu kính khác. Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================
object Clock2x2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock2x2

    private const val CREAM = 0xFFFFF6EA.toInt()
    private const val GREY = 0xFFC3C7D1.toInt()

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getWidgetAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CLOCK_2X2, R.drawable.bg_w_glass_soft)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.CLOCK_2X2)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.CLOCK_2X2) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.CLOCK_2X2)
        val primary = if (dark) 0xFF1C1B1F.toInt() else CREAM
        val secondary = if (dark) 0xFF4B4A52.toInt() else GREY

        views.setInt(R.id.w_c22_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextColor(R.id.w_loc, accent) // địa điểm: đậm + màu chủ đề

        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_clock_min, primary)

        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, if (dark) primary else 0xFFFFFFFF.toInt()) // ngày tháng: trắng

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)
        views.setInt(R.id.w_lunar_line, "setBackgroundResource", if (dark) R.drawable.bg_w_vn2_pill_dark else R.drawable.bg_w_mrwind_chip)

        views.setTextViewText(R.id.w_c22_icon, d.emoji) // icon hệ thống (emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, secondary)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_hilo, secondary)
    }
}
