package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Trăng Tết" (4x2): tranh cắt giấy, giờ bên trái, bóng gia đình trong vầng trăng, cành đào / mai phía trên.
// Màu KHÓA CỨNG. Tranh tĩnh, cập nhật cố định 30 phút.
// =====================================================================================
object TrangTetRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_trang_tet

    /** CHỈ ĐỂ TEST: cộng thêm số ngày (44 = Mùng 1 Tết 2027 nếu hôm nay 24/12/2026). Xong đặt lại 0. */
    private const val TEST_DAY_OFFSET = 0

    /** CHỈ ĐỂ TEST: ép giờ (vd 20 = 20h). -1 = dùng giờ máy. */
    private const val TEST_HOUR = -1

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    // Cùng logic với widget Chợ hoa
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

    // Cùng logic với widget Tết 2: chưa có vị trí thì dùng đào
    private fun isMai(context: Context): Boolean =
        AppPrefs.backupPrefs(context).contains("w_lat") &&
            tetTreeKindForLatitude(AppPrefs.getWeather(context).latitude) == TetTreeKind.MAI

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val c = trueCalendar(AppTz.local())
        val day = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        val now = Calendar.getInstance() // theo giờ máy, khớp TextClock
        val hour = if (TEST_HOUR >= 0) TEST_HOUR else now.get(Calendar.HOUR_OF_DAY)
        val minute = hour * 60 + now.get(Calendar.MINUTE)
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }

        views.setImageViewBitmap(R.id.w_tt_scene, TrangTetArt.render(day, minute, code, isMai(context), SkyTime.of(context, minute)))
        views.setTextViewText(R.id.w_tt_weather, "${d.location.substringBefore(",")} · ${d.temp}")
        views.setTextViewText(
            R.id.w_tt_date,
            "${d.weekdayFull}, ${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)}"
        )
        views.setTextViewText(R.id.w_tt_lunar, "Âm ${d.lunarDay}/${d.lunarMonth} ${d.lunarYear}")
        views.setTextViewText(R.id.w_tt_countdown, countdownText(context, day))

        for (id in intArrayOf(R.id.w_clock, R.id.w_tt_weather, R.id.w_tt_date, R.id.w_tt_lunar, R.id.w_tt_countdown)) {
            views.setTextColor(id, 0xFFFFE3A3.toInt())
        }
        views.setTextColor(R.id.w_tt_countdown, 0xFFFFFFFF.toInt())
    }
}
