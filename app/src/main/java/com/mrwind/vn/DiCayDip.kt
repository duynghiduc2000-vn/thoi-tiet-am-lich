package com.mrwind.vn

import android.content.Context
import java.util.Calendar
import kotlin.random.Random
import com.mrwind.vn.DiCayRenderer.Scene

/** Ngày lễ, Tết, dịp đặc biệt và "đổi gió" ngày thường của widget Đi cày. */
internal object DiCayDip {
    private fun plus(c: Calendar, n: Int) = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, n) }

    private fun lunar(c: Calendar) = LunarCalendar.convertSolarToLunar(
        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))

    private fun isMung1(c: Calendar) = lunar(c).let { !it.isLeap && it.month == 1 && it.day == 1 }

    private fun holiday(c: Calendar): Boolean {
        val d = c.get(Calendar.DAY_OF_MONTH)
        val m = c.get(Calendar.MONTH) + 1
        val y = c.get(Calendar.YEAR)
        if ((d == 1 && m == 1) || (d == 30 && m == 4) || (d == 1 && m == 5) || (d == 2 && m == 9)) return true
        if (d == 27 && m == 7 && y >= 2027) return true
        if (d == 24 && m == 11 && y >= 2026) return true
        // Ngày nghỉ kèm Quốc khánh do Chính phủ chọn từng năm: thêm năm mới vào đây
        if (m == 9 && d == (if (y == 2026) 1 else 3)) return true
        val l = lunar(c)
        return !l.isLeap && l.month == 3 && l.day == 10
    }

    /** Tết: 2 ngày cuối năm âm + mùng 1..5 (7 ngày). Công ty tư nhân có thể chọn khác. */
    private fun tetOff(c: Calendar): Boolean {
        val l = lunar(c)
        return (!l.isLeap && l.month == 1 && l.day <= 5) || isMung1(plus(c, 1)) || isMung1(plus(c, 2))
    }

    fun isDayOff(c: Calendar): Boolean {
        val w = c.get(Calendar.DAY_OF_WEEK)
        if (w == Calendar.SATURDAY || w == Calendar.SUNDAY || holiday(c) || tetOff(c)) return true
        // Nghỉ bù khi lễ trùng cuối tuần
        return when (w) {
            Calendar.MONDAY -> holiday(plus(c, -1)) || holiday(plus(c, -2))
            Calendar.TUESDAY -> (holiday(plus(c, -2)) && holiday(plus(c, -3))) ||
                (holiday(plus(c, -1)) && holiday(plus(c, -2)))
            else -> false
        }
    }

    fun daysToTet(c: Calendar): Int? = (1..45).firstOrNull { isMung1(plus(c, it)) }

    private fun isBirthday(context: Context, c: Calendar): Boolean {
        val p = PersonalInfoStore.load(context) ?: return false
        var d = p.day
        if (p.month == 2 && d == 29 && c.getActualMaximum(Calendar.DAY_OF_YEAR) == 365) d = 28
        return c.get(Calendar.DAY_OF_MONTH) == d && c.get(Calendar.MONTH) + 1 == p.month
    }

    /** null = không có dịp gì, dùng cảnh thường. */
    fun special(context: Context, c: Calendar, min: Int, off: Boolean): Scene? {
        val l = lunar(c)
        val normal = !l.isLeap
        val eve = isMung1(plus(c, 1))
        val evening = min in 1080 until 1320
        if ((eve && min >= 1320) || (isMung1(c) && min < 30)) return Scene.FIREWORKS
        if (isBirthday(context, c) && (min in 1140 until 1320 || (off && min in 690 until 780))) return Scene.BIRTHDAY
        if (normal && l.month == 1 && l.day <= 3 && min in 510 until 1260) return Scene.TET_VISIT
        if ((eve || isMung1(plus(c, 2))) && min in 540 until 1320) return Scene.TET_CAKE
        if (normal && l.month == 12 && l.day in 23..28 &&
            min in (if (off) 900 else 1140) until 1260) return Scene.TET_MARKET
        if (normal && l.month == 8 && l.day == 15 && evening) return Scene.MID_AUTUMN
        if (c.get(Calendar.MONTH) == Calendar.DECEMBER && c.get(Calendar.DAY_OF_MONTH) == 24 && evening) return Scene.XMAS
        return null
    }

    /** Ngày đi làm: mỗi ngày bốc một lần, cả khung giờ giữ nguyên cảnh. */
    fun variety(base: Scene, min: Int, dateKey: Int): Scene {
        fun hit(salt: Int, oneIn: Int) = Random(dateKey * 31L + salt).nextInt(oneIn) == 0
        return when {
            min in 1020 until 1140 && hit(4, 7) -> Scene.OVERTIME
            base == Scene.COMMUTE_AM && hit(1, 5) -> Scene.JAM
            base == Scene.COMMUTE_PM && hit(5, 4) -> Scene.JAM
            min in 540 until 600 && hit(2, 3) -> Scene.MEETING
            min in 900 until 960 && hit(3, 3) -> Scene.MILK_TEA
            else -> base
        }
    }
}
