package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Chợ hoa" (4x3): phố cổ + chậu đào / mai theo phối cảnh, nền đổi theo giờ và thời tiết.
// Màu KHÓA CỨNG: không Nền / Trong suốt, không theo màu chủ đề. Cập nhật cố định 30 phút.
// =====================================================================================
object ChoHoaRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_cho_hoa

    /** CHỈ ĐỂ TEST hoa: cộng thêm số ngày vào hôm nay (vd 44 = Mùng 1 Tết 2027 nếu hôm nay 24/12/2026). Xong đặt lại 0. */
    private const val TEST_DAY_OFFSET = 0

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    // Đếm ngược từ 60 ngày trước Tết (lúc hoa bắt đầu nở) -> Đêm Giao Thừa -> Mùng 1..10 -> sự kiện gần nhất
    private fun countdownText(context: Context, today: Calendar): String {
        val state = TetCountdown.stateOf(today)
        if (state is TetCountdown.State.InTet) return "Hôm nay là Mùng ${state.day} Tết"
        val days = TetCountdown.daysToTet(today, TetCountdown.BLOOM_DAYS)
        if (days != null) return if (days == 1) "Đêm Giao Thừa" else "$days ngày nữa là Tết"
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
        val c = trueCalendar(AppTz.local())
        val day = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        val now = Calendar.getInstance() // theo giờ máy, khớp TextClock
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }

        views.setImageViewBitmap(R.id.w_ch_scene, ChoHoaArt.render(day, minute, code, SkyTime.of(context, minute)))
        views.setTextViewText(
            R.id.w_ch_date,
            "${d.weekdayFull}, ${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)} · Âm ${d.lunarDay}/${d.lunarMonth}"
        )
        views.setTextViewText(R.id.w_ch_weather, "${d.temp} ${d.desc} · ${d.location.substringBefore(",")}")
        views.setTextViewText(R.id.w_ch_countdown, countdownText(context, day))

        // Khóa màu (đặt sau applyTextTone nên công tắc "Chữ tối" không đổi được)
        for (id in intArrayOf(R.id.w_clock, R.id.w_ch_weather)) views.setTextColor(id, 0xFFFFFFFF.toInt())
        views.setTextColor(R.id.w_ch_date, 0xFFFFE9C2.toInt())
        views.setTextColor(R.id.w_ch_countdown, 0xFFFFD36B.toInt())
    }
}
