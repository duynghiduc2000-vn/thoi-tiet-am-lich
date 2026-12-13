package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Quote 4x1" (khung 4x1): một chip kính (bg_w_cal4x1_chip) chứa câu Daily Quote của ngày
// (DailyQuote.today(): mỗi ngày một câu, sang 0h đổi câu), phía dưới là dòng ngày nhỏ.
// Nền / Trong suốt: chỉ đổi nền thẻ ngoài; chip kính vẫn giữ. Trong suốt + "Chữ tối" thì chữ đổi sang tối.
// =====================================================================================
object Quote4x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_quote4x1

    private const val LIGHT_PRIMARY = 0xFFFBF3EE.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF2E2D33.toInt()

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.QUOTE_4X1, R.drawable.bg_w_glass_soft)

        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.QUOTE_4X1) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.QUOTE_4X1) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.QUOTE_4X1)

        views.setTextViewText(R.id.w_q4_quote, DailyQuote.today())
        views.setTextColor(R.id.w_q4_quote, if (dark) DARK_PRIMARY else LIGHT_PRIMARY)

        val dd = d.dayOfMonth.padStart(2, '0')
        val mm = d.monthNum.padStart(2, '0')
        views.setTextViewText(R.id.w_q4_date, "${d.weekdayFull} · $dd/$mm · ${d.lunarDay}/${d.lunarMonth} ÂL")
        // Dòng ngày: màu chủ đề; khi bật "Chữ tối" (nền sáng) thì dùng chữ tối cho dễ đọc
        views.setTextColor(R.id.w_q4_date, if (dark) DARK_SECONDARY else AppPrefs.getAccentColor(context))
    }
}
