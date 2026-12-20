package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Clock 1x2" (1 ô ngang x 2 ô dọc): nền kính chuẩn (bg_w_glass_soft, kéo được độ trong).
// Giờ và phút xếp dọc, đường kẻ, thứ + ngày dương, ngày âm. TOÀN BỘ chữ BOLD và theo MÀU CHỦ ĐỀ
// (AppPrefs.getWidgetAccentColor: màu riêng nếu đang bật, không thì màu chủ đề app).
// Nền / Trong suốt / độ trong: giống các kiểu kính khác. Công tắc "Chữ tối" không có tác dụng
// vì chữ luôn theo màu chủ đề (xem WidgetStyle.textAlwaysAccent).
// =====================================================================================
object Clock1x2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock1x2

    /** "Thứ Hai" -> "T2" ... "Chủ Nhật" -> "CN". */
    private fun weekdayShort(full: String): String = when (full) {
        "Thứ Hai" -> "T2"
        "Thứ Ba" -> "T3"
        "Thứ Tư" -> "T4"
        "Thứ Năm" -> "T5"
        "Thứ Sáu" -> "T6"
        "Thứ Bảy" -> "T7"
        "Chủ Nhật" -> "CN"
        else -> full
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.CLOCK_1X2, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)

        views.setTextColor(R.id.w_clock_hour, accent)
        views.setTextColor(R.id.w_clock_min, accent)
        // Đường kẻ: màu chủ đề, mờ
        views.setInt(R.id.w_c12_line, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x66000000)

        views.setTextViewText(R.id.w_c12_date, "${weekdayShort(d.weekdayFull)} · ${d.dayOfMonth}/${d.monthNum}")
        views.setTextColor(R.id.w_c12_date, accent)
        views.setTextViewText(R.id.w_c12_lunar, "${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextColor(R.id.w_c12_lunar, accent)
    }
}
