package com.mrwind.vn

import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Tết 2" (khung 4x2): cành đào / mai 30 nụ nở dần từ 60 ngày trước Tết, rụng dần trong tháng Giêng.
// Có Nền / Trong suốt + thanh độ trong. Giờ và chữ theo màu chủ đề; hoa, cành, chip chữ vàng khóa cứng.
// =====================================================================================
object Tet2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_tet2

    private val CARD = Color.parseColor("#0F4D45")

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun luminance(c: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(Color.red(c)) + 0.7152 * channel(Color.green(c)) + 0.0722 * channel(Color.blue(c))
    }

    /** Pha dần màu chủ đề với trắng cho tới khi đủ tương phản (4,5:1) trên nền xanh. */
    private fun readableOnCard(accent: Int): Int {
        var c = accent or 0xFF000000.toInt()
        val bg = luminance(CARD)
        var step = 0
        while ((luminance(c) + 0.05) / (bg + 0.05) < 4.5 && step < 12) {
            fun mix(v: Int) = v + ((255 - v) * 0.2).toInt()
            c = Color.rgb(mix(Color.red(c)), mix(Color.green(c)), mix(Color.blue(c)))
            step++
        }
        return c
    }

    private fun weekday(c: Calendar) = c.get(Calendar.DAY_OF_WEEK).let { if (it == Calendar.SUNDAY) "CN" else "T$it" }

    private fun isMai(context: Context): Boolean =
        AppPrefs.backupPrefs(context).contains("w_lat") &&
            tetTreeKindForLatitude(AppPrefs.getWeather(context).latitude) == TetTreeKind.MAI

    private fun chipText(context: Context, today: Calendar): String {
        val state = TetCountdown.stateOf(today)
        if (state is TetCountdown.State.InTet) return "Hôm nay là Mùng ${state.day} Tết"
        TetCountdown.daysToTet(today, TetCountdown.BLOOM_DAYS)?.let { return "$it ngày nữa là Tết" }
        val e = try {
            UpcomingEvents.next(context, 1, includeMonthly = false).firstOrNull()
        } catch (_: Exception) { null }
        return when {
            e == null -> "Chưa có sự kiện sắp tới"
            e.daysLeft <= 0 -> "Hôm nay: ${e.title}"
            else -> "Còn ${e.daysLeft} ngày đến ${e.title}"
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.TET2, R.drawable.bg_w_tet2_card)

        val accent = AppPrefs.getWidgetAccentColor(context)
        // Trong suốt: giữ đúng màu chủ đề vì không biết hình nền phía sau
        val textColor = if (WidgetBgPrefs.isTransparent(context, WidgetStyle.TET2)) accent else readableOnCard(accent)

        val c = trueCalendar(AppTz.local())
        views.setTextViewText(R.id.w_tet2_loc, "${d.location} · ${d.temp}")
        views.setTextViewText(
            R.id.w_tet2_date,
            "${weekday(c)}, ${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)} · Âm ${d.lunarDay}/${d.lunarMonth}"
        )
        for (id in intArrayOf(R.id.w_tet2_loc, R.id.w_clock, R.id.w_tet2_date)) views.setTextColor(id, textColor)
        views.setTextViewText(R.id.w_tet2_chip, chipText(context, c))
        views.setImageViewBitmap(R.id.w_tet2_branch, Tet2Art.render(TetCountdown.branchOf(c), isMai(context)))
    }
}
