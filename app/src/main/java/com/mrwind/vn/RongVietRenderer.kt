package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object RongVietRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_rongviet

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.RONG_VIET, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)
        // Tô rồng theo màu chủ đề, để mờ vừa phải cho chữ phía trên vẫn đọc được
        views.setInt(R.id.w_rv_dragon, "setColorFilter", accent)
        views.setInt(R.id.w_rv_dragon, "setImageAlpha", 150)

        val cal = trueCalendar(AppTz.local())
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        views.setImageViewResource(R.id.w_cl_sky, if (hour in 5..17) R.drawable.ic_w_sun else R.drawable.ic_w_cl_moon)
        // Lời chào dùng chung với các widget Việt Nam: có tên, in nghiêng, màu chủ đề, tự đổi theo buổi
        WidgetGreeting.bind(context, views, WidgetStyle.RONG_VIET, R.id.w_cl_greet, 13f, true, accent)
        views.setInt(R.id.w_cl_sky, "setColorFilter", accent)
        val date = String.format(Locale.US, "%02d/%02d/%04d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, $date")
        val year = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "Âm lịch: ${d.lunarDay}/${d.lunarMonth}$year")
        // Tên địa điểm và tình trạng thời tiết: dùng màu chữ chính (đậm, rõ) thay vì màu phụ xám nhạt của applyTextTone.
        // Chữ tối chỉ khi người dùng đã bật "Chữ tối" lúc Trong suốt (cùng quy tắc với applyTextTone).
        val darkText = WidgetBgPrefs.isToneTouched(context, WidgetStyle.RONG_VIET) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.RONG_VIET) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.RONG_VIET)
        val strongText = if (darkText) 0xFF1C1B1F.toInt() else 0xFFFBF3EE.toInt()
        views.setTextColor(R.id.w_loc, strongText)
        views.setTextColor(R.id.w_desc, strongText)
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(R.id.w_cl_quote, DailyQuote.today())
    }
}

class RongVietWidget : StyleWidgetProvider(WidgetStyle.RONG_VIET)
