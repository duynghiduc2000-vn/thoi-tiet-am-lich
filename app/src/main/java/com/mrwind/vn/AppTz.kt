package com.mrwind.vn

import java.util.Locale
import java.util.TimeZone

/**
 * Múi giờ dùng chung cho cả app.
 *
 * - local(): múi giờ nơi người dùng đang ở (theo máy). Giờ vẫn lấy ONLINE (TrueTime),
 *   múi giờ này chỉ quyết định cách đổi thời điểm online đó thành "mấy giờ, ngày nào" để hiển thị.
 *   Người ở Việt Nam: máy là +7 nên không có gì thay đổi.
 * - vn(): giờ Việt Nam (UTC+7). CHỈ dùng ở những chỗ bắt buộc theo giờ VN:
 *   dữ liệu thời tiết nguồn trả về theo giờ Bangkok/VN, điểm danh và huy hiệu (chống đổi múi giờ để lách).
 */
object AppTz {

    /** Múi giờ hiện tại của máy (tự cập nhật khi người dùng đổi múi giờ / di chuyển). */
    fun local(): TimeZone = TimeZone.getDefault()

    /** Giờ Việt Nam (UTC+7, không có giờ mùa hè). */
    fun vn(): TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    /** Khóa ngày yyyy-MM-dd theo giờ Việt Nam, khớp với nhãn ngày của dữ liệu thời tiết. */
    fun vnTodayKey(): String {
        val c = trueCalendar(vn())
        return String.format(
            Locale.US, "%04d-%02d-%02d",
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            c.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }
}
