package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object ChimLacRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_chimlac

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.CHIM_LAC, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getAccentColor(context)
        views.setInt(R.id.w_cl_bird, "setColorFilter", accent)
        views.setInt(R.id.w_cl_bird, "setImageAlpha", 115)

        val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val greet = when (hour) {
            in 5..10 -> "Chào buổi sáng"
            in 11..12 -> "Chào buổi trưa"
            in 13..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
        views.setImageViewResource(R.id.w_cl_sky, if (hour in 5..17) R.drawable.ic_w_sun else R.drawable.ic_w_cl_moon)
        views.setTextViewText(R.id.w_cl_greet, greet)
        views.setTextColor(R.id.w_cl_greet, accent)
        views.setInt(R.id.w_cl_sky, "setColorFilter", accent)
        val date = String.format(Locale.US, "%02d/%02d/%04d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, $date")
        val year = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "Âm lịch: ${d.lunarDay}/${d.lunarMonth}$year")
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextViewText(R.id.w_cl_quote, DailyQuote.today())
    }
}

class ChimLacWidget : StyleWidgetProvider(WidgetStyle.CHIM_LAC)
