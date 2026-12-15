package com.mrwind.vn

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

// =====================================================================================
//  NHẬP NHANH VIỆC CẦN LÀM BẰNG CÂU TỰ NHIÊN (parse bằng quy tắc, không dùng AI, không cần mạng)
//  Ví dụ: "họp 3h chiều mai", "uống thuốc 7h30 sáng mỗi ngày", "đá bóng 18h thứ 6", "nộp báo cáo ngày 20/12 9h".
//  Hiểu: giờ (3h, 3h30, 3 giờ rưỡi, 15:30 + sáng/trưa/chiều/tối/đêm), ngày (hôm nay, mai, mốt, tuần sau,
//  thứ 2..CN, ngày 20/12, ngày 5), lặp (mỗi ngày / tuần / tháng, mỗi thứ 2). Phần còn lại là nội dung.
// =====================================================================================

data class TodoQuick(
    /** null = câu nhập không có giờ (để người dùng tự nhập). */
    val hour: Int?,
    val minute: Int,
    val title: String,
    /** Ngày bắt đầu dạng yyyy-MM-dd (cùng định dạng TodoHelper.todayKey). */
    val startKey: String,
    /** TodoHelper.REPEAT_*. */
    val repeat: String,
    /** Calendar.DAY_OF_WEEK (CN = 1 ... T7 = 7), chỉ có khi lặp hằng tuần. */
    val weekDays: Set<Int>
)

object TodoQuickParse {
    private val WEEKDAY = mapOf(
        "hai" to 2, "ba" to 3, "tư" to 4, "bốn" to 4, "năm" to 5, "sáu" to 6, "bảy" to 7,
        "2" to 2, "3" to 3, "4" to 4, "5" to 5, "6" to 6, "7" to 7
    )

    private val RE_DAILY = Regex("\\s(mỗi|hằng|hàng)\\s+ngày\\s")
    private val RE_MONTHLY = Regex("\\s(mỗi|hằng|hàng)\\s+tháng\\s")
    private val RE_WEEKLY = Regex("\\s(mỗi|hằng|hàng)\\s+tuần\\s")
    private val RE_EVERY = Regex("\\s(mỗi|hằng|hàng)\\s+(thứ\\s*(hai|ba|tư|bốn|năm|sáu|bảy|[2-7])|chủ nhật)\\s")
    private val RE_DATE_DM = Regex("\\sngày\\s+(\\d{1,2})\\s*[/\\-]\\s*(\\d{1,2})\\s")
    private val RE_DATE_D = Regex("\\sngày\\s+(\\d{1,2})\\s")
    private val RE_REL = Regex("\\s(ngày\\s)?(mai|mốt|kia)\\s")
    private val RE_NEXT_WEEK = Regex("\\stuần sau\\s")
    private val RE_WEEKDAY = Regex("\\s(thứ\\s*(hai|ba|tư|bốn|năm|sáu|bảy|[2-7])|chủ nhật)\\s")
    private val RE_TODAY = Regex("\\shôm nay\\s")
    private val RE_HALF = Regex("\\s(\\d{1,2})\\s*(?:h|giờ|:)\\s*rưỡi\\s")
    private val RE_TIME = Regex("\\s(\\d{1,2})\\s*(?:h|giờ|:)\\s*(\\d{1,2})?\\s*(?:phút)?\\s")
    private val RE_PERIOD_AFTER = Regex("^\\s(sáng|trưa|chiều|tối|đêm)\\s")
    private val RE_PERIOD_BEFORE = Regex("\\s(sáng|trưa|chiều|tối|đêm)\\s*$")
    private val RE_STOP = Regex("\\s(vào lúc|vào|lúc|nhắc tôi|nhắc|giúp tôi|nhé|nha)\\s", RegexOption.IGNORE_CASE)

    private fun key(c: Calendar): String = String.format(
        Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
    )

    /** [now]: giờ hiện tại theo múi giờ Việt Nam (truyền trueCalendar(...)). */
    fun parse(raw: String, now: Calendar): TodoQuick {
        val text = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
        var orig = " $text "
        var low = orig.lowercase(Locale("vi", "VN"))
        // Giữ 2 chuỗi cùng độ dài để cắt song song (giữ nguyên hoa/thường của nội dung)
        if (low.length != orig.length) orig = low

        fun cut(re: Regex): MatchResult? {
            val m = re.find(low) ?: return null
            low = low.replaceRange(m.range, " ")
            orig = orig.replaceRange(m.range, " ")
            return m
        }

        val today = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        var date = today.clone() as Calendar
        var repeat = TodoHelper.REPEAT_NONE
        var weekDays = emptySet<Int>()
        var hasDate = false

        /** Ngày gần nhất có thứ [dow] (Calendar.DAY_OF_WEEK). [inclusive] = cho phép là hôm nay. */
        fun nextDow(dow: Int, inclusive: Boolean): Calendar {
            val c = today.clone() as Calendar
            var k = (dow - today.get(Calendar.DAY_OF_WEEK) + 7) % 7
            if (k == 0 && !inclusive) k = 7
            c.add(Calendar.DAY_OF_MONTH, k)
            return c
        }

        // ---- lặp lại ----
        if (cut(RE_DAILY) != null) repeat = TodoHelper.REPEAT_DAILY
        if (cut(RE_MONTHLY) != null) repeat = TodoHelper.REPEAT_MONTHLY
        val weekly = cut(RE_WEEKLY)
        val every = cut(RE_EVERY)
        if (every != null) {
            repeat = TodoHelper.REPEAT_WEEKLY
            val dow = every.groupValues[3].takeIf { it.isNotEmpty() }?.let { WEEKDAY[it] } ?: Calendar.SUNDAY
            weekDays = setOf(dow)
            date = nextDow(dow, true)
            hasDate = true
        } else if (weekly != null) {
            repeat = TodoHelper.REPEAT_WEEKLY
        }

        // ---- ngày ----
        val dm = cut(RE_DATE_DM)
        if (dm != null) {
            val d = dm.groupValues[1].toInt()
            val mo = dm.groupValues[2].toInt()
            val c = validDate(today, today.get(Calendar.YEAR), mo, d)
            if (c != null) {
                date = if (c.before(today)) validDate(today, today.get(Calendar.YEAR) + 1, mo, d) ?: c else c
                hasDate = true
            }
        } else {
            val dd = cut(RE_DATE_D)
            if (dd != null) {
                val d = dd.groupValues[1].toInt()
                var c = validDate(today, today.get(Calendar.YEAR), today.get(Calendar.MONTH) + 1, d)
                if (c != null && c.before(today)) {
                    val nm = today.clone() as Calendar
                    nm.add(Calendar.MONTH, 1)
                    c = validDate(today, nm.get(Calendar.YEAR), nm.get(Calendar.MONTH) + 1, d)
                }
                if (c != null) { date = c; hasDate = true }
            }
        }
        if (!hasDate) {
            val rel = cut(RE_REL)
            if (rel != null) {
                date = today.clone() as Calendar
                date.add(Calendar.DAY_OF_MONTH, if (rel.groupValues[2] == "mai") 1 else 2)
                hasDate = true
            } else if (cut(RE_NEXT_WEEK) != null) {
                date = today.clone() as Calendar
                date.add(Calendar.DAY_OF_MONTH, 7)
                hasDate = true
            } else {
                val wd = cut(RE_WEEKDAY)
                if (wd != null) {
                    val dow = wd.groupValues[2].takeIf { it.isNotEmpty() }?.let { WEEKDAY[it] } ?: Calendar.SUNDAY
                    date = nextDow(dow, false)
                    hasDate = true
                } else {
                    cut(RE_TODAY)
                }
            }
        }
        if (repeat == TodoHelper.REPEAT_WEEKLY && weekDays.isEmpty()) weekDays = setOf(date.get(Calendar.DAY_OF_WEEK))

        // ---- giờ (+ sáng/trưa/chiều/tối/đêm) ----
        var hour: Int? = null
        var minute = 0
        val half = cut(RE_HALF)
        var timeMatchStart = -1
        if (half != null) {
            hour = half.groupValues[1].toInt(); minute = 30; timeMatchStart = half.range.first
        } else {
            val t = cut(RE_TIME)
            if (t != null) {
                hour = t.groupValues[1].toInt()
                minute = t.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
                timeMatchStart = t.range.first
            }
        }
        if (hour != null && (hour > 23 || minute > 59)) hour = null
        if (hour != null && timeMatchStart >= 0) {
            // "3h chiều": từ chỉ buổi đứng ngay sau giờ -> đổi giờ và bỏ khỏi nội dung.
            // "chiều 3h" / "ăn tối 7h": đứng ngay trước giờ -> đổi giờ nhưng giữ trong nội dung (có thể là tên việc).
            var period: String? = null
            val after = RE_PERIOD_AFTER.find(low.substring(timeMatchStart))
            if (after != null) {
                period = after.groupValues[1]
                val r = (timeMatchStart + after.range.first)..(timeMatchStart + after.range.last)
                low = low.replaceRange(r, " "); orig = orig.replaceRange(r, " ")
            } else {
                period = RE_PERIOD_BEFORE.find(low.substring(0, timeMatchStart))?.groupValues?.get(1)
            }
            val h = hour
            hour = when {
                (period == "chiều" || period == "tối") && h < 12 -> h + 12
                period == "trưa" && h < 11 -> h + 12
                period == "đêm" && h == 12 -> 0
                else -> h
            }
        }

        // ---- nội dung ----
        var title = orig
        var prev: String
        do {
            prev = title
            title = RE_STOP.replace(title, " ")
        } while (title != prev)
        title = title.replace(Regex("\\s+"), " ").trim().trim(',', '.', ';', '-', ':').trim()
        if (title.isNotEmpty()) title = title.substring(0, 1).uppercase(Locale("vi", "VN")) + title.substring(1)

        return TodoQuick(hour, minute, title, key(date), repeat, weekDays)
    }

    private fun validDate(ref: Calendar, y: Int, month: Int, day: Int): Calendar? = try {
        Calendar.getInstance(ref.timeZone).apply {
            isLenient = false
            clear()
            set(y, month - 1, day)
            timeInMillis // ép kiểm tra ngày hợp lệ
        }
    } catch (_: Exception) {
        null
    }
}
