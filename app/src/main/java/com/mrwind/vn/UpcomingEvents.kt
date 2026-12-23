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
    val daysLeft: Int,
    /** Loại mục do người dùng tự thêm (cùng nhóm màu chip ở tab Lịch tháng): 0 = sự kiện, 1 = sinh nhật, 2 = kỷ niệm / giỗ. -1 = lễ mặc định của app (không có chấm). */
    val kind: Int = -1
)

/**
 * Gom sự kiện rồi chọn [limit] sự kiện gần nhất (kể cả hôm nay):
 *   1) Sinh nhật + sự kiện riêng / nhắc giỗ (âm lịch)  -> AppPrefs
 *   2) Sự kiện nhập ở tab Lịch tháng                   -> ManualEventHelper
 *   3) TẤT CẢ lễ mặc định của app (Tết, Giáng sinh, 22/12...) + Mùng 1 & Rằm hằng tháng, luôn hiện, không phụ thuộc công tắc nhắc lễ
 * Bỏ qua sự kiện nhập tay lặp HÀNG NGÀY (lúc nào cũng "hôm nay", chiếm chỗ vô ích).
 * ƯU TIÊN: sự kiện tự thêm (1, 2) trong vòng PRIORITY_DAYS (30) ngày tới luôn đứng trước lễ (3);
 * phần còn lại (sự kiện tự thêm xa hơn 30 ngày + lễ) xếp chung theo ngày gần nhất.
 */
object UpcomingEvents {
    private val VN: TimeZone get() = AppTz.local()
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Sự kiện tự thêm còn trong vòng số ngày này thì luôn đứng trước lễ. Đổi số này nếu muốn ưu tiên xa / gần hơn. */
    private const val PRIORITY_DAYS = 30

    /**
     * Tên NGẮN hiển thị cho các lễ mặc định (id lấy từ BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS),
     * để tên dài không bị cắt "..." trên ô. Lễ nào không có ở đây thì dùng nguyên tên của app.
     */
    private val SHORT_NAMES: Map<String, String> = mapOf(
        "solar_01_01" to "Tết Dương lịch",
        "solar_14_02" to "Lễ Tình nhân (Valentine)",
        "solar_08_03" to "Quốc tế Phụ nữ 8/3",
        "solar_26_03" to "Thành lập Đoàn 26/3",
        "solar_30_04" to "Giải phóng miền Nam 30/4",
        "solar_01_05" to "Quốc tế Lao động",
        "solar_01_06" to "Quốc tế Thiếu nhi",
        "solar_19_08" to "Cách mạng Tháng Tám 19/8",
        "solar_02_09" to "Quốc khánh 2/9",
        "solar_10_10" to "Giải phóng Thủ đô 10/10",
        "solar_20_10" to "Phụ nữ Việt Nam 20/10",
        "solar_31_10" to "Halloween",
        "solar_19_11" to "Quốc tế Đàn ông",
        "solar_20_11" to "Nhà giáo Việt Nam 20/11",
        "solar_22_12" to "Thành lập Quân đội 22/12",
        "solar_24_12" to "Đêm Giáng sinh",
        "solar_25_12" to "Lễ Giáng sinh",
        "lunar_15_04" to "Lễ Phật Đản",
        "lunar_15_07" to "Lễ Vu Lan",
        "lunar_23_12" to "Ông Công Ông Táo"
    )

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

    /**
     * Lần diễn ra kế tiếp (>= hôm nay) của ngày âm lịch trong [h], trả về ngày dương tương ứng.
     * Duyệt MỌI ngày dương của năm nay và năm sau rồi lấy ngày gần nhất (một ngày âm có thể rơi vào cả
     * đầu lẫn cuối cùng một năm dương, nên không được dừng ở kết quả đầu tiên).
     */
    private fun nextLunar(h: HolidayDefinition, today: Calendar): Triple<Int, Int, Int>? {
        val y0 = today.get(Calendar.YEAR)
        var best: Triple<Int, Int, Int>? = null
        var bestLeft = Int.MAX_VALUE
        for (y in y0..y0 + 1) {
            for (s in BirthdayHelper.resolveAllSolarDatesForHoliday(h, y)) {
                val left = daysUntil(s.first, s.second, s.third, today.timeInMillis) ?: continue
                if (left in 0 until bestLeft) { best = s; bestLeft = left }
            }
        }
        return best
    }

    fun next(context: Context, limit: Int = 2, includeMonthly: Boolean = true): List<UpcomingEvent> {
        val today = startOfToday()
        val todayMs = today.timeInMillis
        val out = mutableListOf<UpcomingEvent>()

        fun addSolar(title: String, d: Int, m: Int, kind: Int = -1) {
            val s = nextSolar(d, m, today) ?: return
            out.add(UpcomingEvent(title, fmt(s.first, s.second, s.third), daysUntil(s.first, s.second, s.third, todayMs) ?: return, kind))
        }

        fun addLunar(title: String, h: HolidayDefinition, kind: Int = -1) {
            val s = nextLunar(h, today) ?: return
            val leap = if (h.isLunarLeapMonth) " nhuận" else ""
            out.add(
                UpcomingEvent(
                    title,
                    "${fmt(s.first, s.second, s.third)} · ${h.day}/${h.month}$leap ÂL",
                    daysUntil(s.first, s.second, s.third, todayMs) ?: return,
                    kind
                )
            )
        }

        // 1a) Giỗ / sự kiện âm lịch người dùng tự thêm
        for (e in AppPrefs.getLunarCustomEvents(context)) {
            addLunar(
                e.title,
                HolidayDefinition("custom_lunar_${e.id}", e.title, e.lunarDay, e.lunarMonth, HolidayCalendarType.LUNAR, e.isLeapMonth),
                2 // giỗ / kỷ niệm Âm lịch: cùng nhóm "Kỷ niệm" ở tab Lịch tháng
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
            addSolar(title, b.day, b.month, 1)
        }

        // 2) Sự kiện nhập ở tab Lịch tháng (các lần diễn ra trong 366 ngày tới)
        val to = todayMs + 366L * DAY_MS
        for (ev in ManualEventHelper.loadAll(context)) {
            if (ev.repeat == EventRepeat.DAILY) continue
            val occ = ManualEventHelper.occurrencesInRange(ev, todayMs, to)
                .filter { it.startMillis >= todayMs }
                .minByOrNull { it.startMillis } ?: continue
            val c = Calendar.getInstance(VN).apply { timeInMillis = occ.startMillis }
            val d = c.get(Calendar.DAY_OF_MONTH); val m = c.get(Calendar.MONTH) + 1; val y = c.get(Calendar.YEAR)
            val left = daysUntil(d, m, y, todayMs) ?: continue
            out.add(UpcomingEvent(ev.title.trim().ifEmpty { "Sự kiện" }, fmt(d, m, y), left, if (ev.kind == "anniversary") 2 else 0))
        }

        // Sự kiện tự thêm (1 + 2) trong vòng PRIORITY_DAYS ngày tới được ưu tiên: sắp theo ngày, đứng TRƯỚC mọi lễ.
        // Sự kiện tự thêm xa hơn thì xếp chung với lễ theo ngày gần nhất.
        val userNear = out.filter { it.daysLeft <= PRIORITY_DAYS }.sortedBy { it.daysLeft }
        val rest = out.filter { it.daysLeft > PRIORITY_DAYS }.toMutableList()
        out.clear()
        out.addAll(rest)

        // 3) Toàn bộ lễ mặc định của app, luôn hiện, không phụ thuộc công tắc nhắc lễ.
        //    Chỉ lấp vào chỗ còn trống sau các sự kiện tự thêm.
        for (h in BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS) {
            val name = SHORT_NAMES[h.id]
                ?: if (h.calendarType == HolidayCalendarType.LUNAR) h.title.replace(Regex("\\s*\\(.*\\)\\s*$"), "") else h.title
            if (h.calendarType == HolidayCalendarType.LUNAR) addLunar(name, h) else addSolar(name, h.day, h.month)
        }

        // 3b) Mùng 1 & Rằm hằng tháng (Âm lịch): luôn hiện như lễ mặc định, không phụ thuộc công tắc nhắc lễ
        val monthly = if (includeMonthly) listOf(1 to "Mùng 1 Âm lịch", 15 to "Rằm Âm lịch") else emptyList()
        for ((lunarDay, title) in monthly) {
            val c = today.clone() as Calendar
            for (i in 0..31) {
                val l = try {
                    LunarCalendar.convertSolarToLunar(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
                } catch (_: Exception) { null }
                if (l != null && l.day == lunarDay) {
                    out.add(
                        UpcomingEvent(
                            title,
                            "${fmt(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))} · $lunarDay/${l.month} ÂL",
                            i
                        )
                    )
                    break
                }
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        return (userNear + out.sortedBy { it.daysLeft }).take(limit)
    }
}
