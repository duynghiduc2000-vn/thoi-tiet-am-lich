package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.widget.RemoteViews
import java.util.Calendar

/**
 * Lời chào theo buổi ("Chào buổi sáng, An!") ở góc trên trái của Việt Nam (4), Việt Nam 2, Việt Nam 3.
 * Tên lấy từ ô Tên trong Cài đặt > Thông tin cá nhân.
 */
object WidgetGreeting {
    const val ACTION_TICK = "com.mrwind.vn.ACTION_GREETING_TICK"

    /** Các mốc giờ đổi lời chào. */
    private val BOUNDARIES = intArrayOf(5, 11, 13, 18, 22)
    private val STYLES = listOf(WidgetStyle.VIETNAM4, WidgetStyle.VIETNAM2, WidgetStyle.VIETNAM3,
        WidgetStyle.CHIM_LAC, WidgetStyle.RONG_VIET)
    private const val WINDOW_MS = 10 * 60 * 1000L

    private fun greeting(context: Context): String {
        val hour = trueCalendar(AppTz.local()).get(Calendar.HOUR_OF_DAY)
        val hello = when (hour) {
            in 5..10 -> "Chào buổi sáng"
            in 11..12 -> "Chào buổi trưa"
            in 13..17 -> "Chào buổi chiều"
            in 18..21 -> "Chào buổi tối"
            else -> "Chúc ngủ ngon"
        }
        val name = PersonalInfoStore.load(context)?.firstName?.trim().orEmpty()
        return if (name.isEmpty()) "$hello!" else "$hello, $name!"
    }

    /** Đổ lời chào vào [viewId]: in nghiêng, màu chủ đề. [bold] = đậm hơn (kiểu không có chip). */
    fun bind(
        context: Context, views: RemoteViews, style: WidgetStyle, viewId: Int,
        sizeDp: Float, bold: Boolean, color: Int
    ) {
        val text = SpannableString(greeting(context))
        val face = if (bold) Typeface.BOLD_ITALIC else Typeface.ITALIC
        text.setSpan(StyleSpan(face), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        views.setTextViewText(viewId, text)
        views.setTextColor(viewId, color)
        views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        scheduleNext(context, style)
    }

    /** Hẹn vẽ lại đúng mốc đổi lời chào kế tiếp (báo thức không chính xác, không cần thêm quyền). */
    private fun scheduleNext(context: Context, style: WidgetStyle) {
        try {
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, style.providerClass))
            if (ids.isEmpty()) return
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

            val now = trueCalendar(AppTz.local())
            val next = (now.clone() as Calendar).apply {
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
                val hour = get(Calendar.HOUR_OF_DAY)
                val target = BOUNDARIES.firstOrNull { it > hour }
                if (target == null) add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, target ?: BOUNDARIES.first())
            }
            val at = System.currentTimeMillis() + (next.timeInMillis - now.timeInMillis)
            am.setWindow(AlarmManager.RTC, at, WINDOW_MS, tickIntent(context, style))
        } catch (_: Exception) {
        }
    }

    private fun tickIntent(context: Context, style: WidgetStyle): PendingIntent =
        PendingIntent.getBroadcast(
            context, 7400 + style.ordinal,
            Intent(context, style.providerClass).apply { action = ACTION_TICK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Vẽ lại ngay các widget có lời chào (gọi khi lưu / xóa Thông tin cá nhân để tên đổi liền). */
    fun refresh(context: Context) {
        try {
            val app = context.applicationContext
            WidgetStyles.updateAllFixedStyles(app, only = { it in STYLES })
        } catch (_: Exception) {
        }
    }
}
