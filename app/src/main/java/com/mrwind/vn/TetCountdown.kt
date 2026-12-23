package com.mrwind.vn

import java.util.Calendar

/** Tính toán Tết Âm lịch cho widget "Tết" (chỉ dùng LunarCalendar, không phụ thuộc Android). */
object TetCountdown {

    sealed class State {
        /** Tháng 11 và tháng Chạp Âm lịch: còn [days] ngày đến Mùng 1 Tết. */
        data class Countdown(val days: Int) : State()
        /** Mùng 1 đến hết Mùng 10. */
        data class InTet(val day: Int) : State()
        /** Thời gian còn lại trong năm: widget hiện sự kiện gần nhất. */
        object Other : State()
    }

    private fun lunarOf(c: Calendar) = LunarCalendar.convertSolarToLunar(
        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
    )

    /** Thứ tự con giáp theo năm, trùng tên chi trong LunarCalendar. */
    val CHI = listOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")

    /** "Đinh Mùi" -> 7; không nhận ra thì -1. */
    fun chiIndex(yearCanChi: String): Int = CHI.indexOf(yearCanChi.trim().substringAfterLast(' '))

    fun stateOf(today: Calendar): State {
        val l = lunarOf(today)
        if (!l.isLeap && l.month == 1 && l.day <= 10) return State.InTet(l.day)
        if (l.month != 11 && l.month != 12) return State.Other

        // Đếm từng ngày tới Mùng 1 tháng Giêng (tối đa khoảng 3 tháng nếu gặp tháng nhuận).
        // Đặt giờ 12h trưa để cộng ngày không bị lệch.
        val c = (today.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12) }
        for (days in 1..100) {
            c.add(Calendar.DAY_OF_MONTH, 1)
            val next = lunarOf(c)
            if (!next.isLeap && next.month == 1 && next.day == 1) return State.Countdown(days)
        }
        return State.Other
    }
}
