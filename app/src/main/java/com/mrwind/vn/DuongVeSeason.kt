package com.mrwind.vn

import java.util.Calendar

// =====================================================================================
// Mùa của widget "Đường về quê" (chỉ dùng LunarCalendar, không phụ thuộc Android).
//   - Mở 60 ngày trước Tết đến hết Mùng 10, ngoài khoảng đó khóa.
//   - Trước 26 tháng Chạp: đang trên đường (quán ăn / nhà nghỉ theo giờ).
//   - Từ 26 tháng Chạp đến hết Mùng 10: đã về nhà (cảnh Sum vầy).
// =====================================================================================
internal object DuongVeSeason {

    const val OPEN_DAYS = 60
    private const val ARRIVE_LUNAR_DAY = 26

    sealed class Phase {
        /** [daysToTet] còn bao nhiêu ngày đến Mùng 1; [progress] 0 = vừa lên đường, 1 = về tới nhà. */
        data class OnRoad(val daysToTet: Int, val progress: Float) : Phase()
        /** Từ 26 Chạp tới Giao Thừa. */
        data class Home(val daysToTet: Int) : Phase()
        /** Mùng 1 đến Mùng 10. */
        data class Tet(val day: Int) : Phase()
        /** Ngoài mùa: [reopen] là ngày mở lại (null nếu không tính được). */
        data class Locked(val reopen: Calendar?) : Phase()
    }

    private fun lunarOf(c: Calendar) = LunarCalendar.convertSolarToLunar(
        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
    )

    private fun plusDays(c: Calendar, days: Int) = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 12)
        add(Calendar.DAY_OF_MONTH, days)
    }

    fun phaseOf(today: Calendar): Phase {
        val l = lunarOf(today)
        if (!l.isLeap && l.month == 1 && l.day <= 10) return Phase.Tet(l.day)

        val left = TetCountdown.daysToTet(today, 420) ?: return Phase.Locked(null)
        if (left > OPEN_DAYS) return Phase.Locked(plusDays(today, left - OPEN_DAYS))
        if (l.month == 12 && l.day >= ARRIVE_LUNAR_DAY) return Phase.Home(left)

        // Tháng Chạp có 29 hoặc 30 ngày nên 26 Chạp cách Tết 4 hoặc 5 ngày
        val lastDay = lunarOf(plusDays(today, left - 1)).day
        val arriveLeft = lastDay - ARRIVE_LUNAR_DAY + 1
        val progress = (OPEN_DAYS - left).toFloat() / (OPEN_DAYS - arriveLeft)
        return Phase.OnRoad(left, progress.coerceIn(0f, 1f))
    }

    /** Chỗ đang ở trong ngày khi chưa về tới nhà. */
    enum class Stop { ROAD, EATERY, LODGE }

    fun stopAt(hour: Int): Stop = when (hour) {
        in 6..10 -> Stop.ROAD      // 6h - 11h chạy xe
        in 11..12 -> Stop.EATERY   // 11h - 13h ghé quán ăn
        in 13..21 -> Stop.ROAD     // 13h - 22h chạy tiếp
        else -> Stop.LODGE         // 22h - 6h ngủ nhà nghỉ
    }

    /** Các giờ cảnh đổi, dùng để hẹn vẽ lại. */
    val SWITCH_HOURS = intArrayOf(0, 6, 11, 13, 22)
}
