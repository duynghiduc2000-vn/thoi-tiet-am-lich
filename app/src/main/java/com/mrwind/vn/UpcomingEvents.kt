package com.mrwind.vn

import android.content.Context
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Một sự kiện sắp tới để vẽ lên ô của widget kiểu "Sự kiện". */
data class UpcomingEvent(
    val title: String,
    /** "06/01/2027 · 29/11 ÂL" (có phần âm lịch nếu là giỗ / Tết...) hoặc "01/02/2027" */
    val dateText: String,
    /** Số ngày còn lại tính từ hôm nay (0 = hôm nay) */
    val daysLeft: Int
)

/**
 * Gom sự kiện từ 3 nguồn rồi lấy [limit] sự kiện gần nhất (kể cả hôm nay):
 *   1) Sinh nhật + sự kiện âm lịch người dùng tự thêm (giỗ...)  -> AppPrefs
 *   2) Lễ / Tết mặc định đang bật nhắc                          -> BirthdayHelper.enabledBaseHolidays
 *   3) Sự kiện thêm tay (nút "Thêm sự kiện")                    -> ManualEventHelper
 * Bỏ qua sự kiện thêm tay lặp HÀNG NGÀY (lúc nào cũng "hôm nay", chiếm chỗ vô ích).
 * Cùng một ngày thì nguồn của người dùng (1) đứng trước lễ mặc định (2).
 */
object UpcomingEvents {
    private val VN: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun startOfToday(): Calendar = Calendar.getInstance(VN).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun pad(n: Int) = n.toString().padStart(2, '0')
    private fun fmt(d: Int, m: Int, y: Int) = "${pad(d)}/${pad(m)}/$y"

    /** Số ngày từ hôm nay đến ngày d/m/y (null nếu ngày không hợp lệ, vd 29/2 năm thường). */
    private fun daysUntil(d: Int, m: Int, y: Int, todayMs: Long): Int? {
        val c = Calendar.getInstance(VN).apply {
            isLenient = false
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        val t = try { c.timeInMillis } catch (_: Exception) { return null }
        return Math.round((t - todayMs).toDouble() / DAY_MS).toInt()
    }

    /** Lần diễn ra kế tiếp (>= hôm nay) của ngày dương lịch d/m hằng năm. */
    private fun nextSolar(d: Int, m: Int, today: Calendar): Triple<Int, Int, Int>? {
        val y0 = today.get(Calendar.YEAR)
        for (y in y0..y0 + 4) { // đến 4 năm sau để gặp năm nhuận với 29/2
            val left = daysUntil(d, m, y, today.timeInMillis) ?: continue
            if (left >= 0) return Triple(d, m, y)
        }
        return null
    }

    /** Lần diễn ra kế tiếp (>= hôm nay) của ngày âm lịch trong [h], trả về ngày dương tương ứng. */
    private fun nextLunar(h: HolidayDefinition, today: Calendar): Triple<Int, Int, Int>? {
        val y0 = today.get(Calendar.YEAR)
        for (y in y0..y0 + 1) {
            val s = BirthdayHelper.resolveSolarDateForHoliday(h, y) ?: continue
            val left = daysUntil(s.first, s.second, s.third, today.timeInMillis) ?: continue
            if (left >= 0) return s
        }
        return null
    }

    fun next(context: Context, limit: Int = 2): List<UpcomingEvent> {
        val today = startOfToday()
        val todayMs = today.timeInMillis
        val out = mutableListOf<UpcomingEvent>()

        fun addSolar(title: String, d: Int, m: Int) {
            val s = nextSolar(d, m, today) ?: return
            out.add(UpcomingEvent(title, fmt(s.first, s.second, s.third), daysUntil(s.first, s.second, s.third, todayMs) ?: return))
        }

        fun addLunar(title: String, h: HolidayDefinition) {
            val s = nextLunar(h, today) ?: return
            val leap = if (h.isLunarLeapMonth) " nhuận" else ""
            out.add(
                UpcomingEvent(
                    title,
                    "${fmt(s.first, s.second, s.third)} · ${h.day}/${h.month}$leap ÂL",
                    daysUntil(s.first, s.second, s.third, todayMs) ?: return
                )
            )
        }

        // 1a) Giỗ / sự kiện âm lịch người dùng tự thêm
        for (e in AppPrefs.getLunarCustomEvents(context)) {
            addLunar(
                e.title,
                HolidayDefinition("custom_lunar_${e.id}", e.title, e.lunarDay, e.lunarMonth, HolidayCalendarType.LUNAR, e.isLeapMonth)
            )
        }

        // 1b) Sinh nhật
        for (b in AppPrefs.getBirthdays(context)) {
            val name = b.name.trim()
            val title = when {
                name.isEmpty() -> "Sinh nhật"
                name.startsWith("sinh nhật", ignoreCase = true) -> name
                else -> "Sinh nhật $name"
            }
            addSolar(title, b.day, b.month)
        }

        // 3) Sự kiện thêm tay (các lần diễn ra trong 366 ngày tới)
        val to = todayMs + 366L * DAY_MS
        for (ev in ManualEventHelper.loadAll(context)) {
            if (ev.repeat == EventRepeat.DAILY) continue
            val occ = ManualEventHelper.occurrencesInRange(ev, todayMs, to)
                .filter { it.startMillis >= todayMs }
                .minByOrNull { it.startMillis } ?: continue
            val c = Calendar.getInstance(VN).apply { timeInMillis = occ.startMillis }
            val d = c.get(Calendar.DAY_OF_MONTH); val m = c.get(Calendar.MONTH) + 1; val y = c.get(Calendar.YEAR)
            val left = daysUntil(d, m, y, todayMs) ?: continue
            out.add(UpcomingEvent(ev.title.trim().ifEmpty { "Sự kiện" }, fmt(d, m, y), left))
        }

        // 2) Lễ / Tết mặc định đang bật (nguồn của người dùng ở trên đứng trước khi cùng ngày: sortedBy là sắp xếp ổn định)
        for (h in BirthdayHelper.enabledBaseHolidays(context)) {
            if (h.calendarType == HolidayCalendarType.LUNAR) {
                // Bỏ phần "(10/3 Âm lịch)" ở cuối tên vì ngày âm đã hiện ở dòng ngày
                addLunar(h.title.replace(Regex("\\s*\\(.*\\)\\s*$"), ""), h)
            } else {
                addSolar(h.title, h.day, h.month)
            }
        }

        return out.sortedBy { it.daysLeft }.take(limit)
    }
}
