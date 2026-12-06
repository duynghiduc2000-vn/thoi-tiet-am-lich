package com.mrwind.vn

import java.text.Normalizer
import kotlin.math.abs

/** Một giai đoạn (đỉnh cao hoặc thách thức) trong đời. toAge = null nghĩa là kéo dài đến hết đời. */
data class NumerologyPeriod(val number: Int, val fromAge: Int, val toAge: Int?)

/** Kết quả Thần số học theo hệ Pythagoras. Các số có thể là số bậc thầy 11, 22, 33. */
data class NumerologyResult(
    val displayName: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val lifePath: Int,
    val expression: Int,
    val soul: Int,
    val personality: Int,
    val birthDay: Int,
    val attitude: Int,
    val maturity: Int,
    val cycleYear: Int,
    val personalYear: Int,
    val personalMonth: Int,
    val personalDay: Int,
    val pinnacles: List<NumerologyPeriod>,
    val challenges: List<NumerologyPeriod>,
    /** Số lần xuất hiện của chữ số 1..9 trong ngày sinh (chỉ số 0 không dùng). */
    val digitCounts: IntArray,
    val missingDigits: List<Int>,
    val strongArrows: List<String>,
    val weakArrows: List<String>
)

object NumerologyEngine {

    /** Thứ tự các ô trong biểu đồ ngày sinh (từ trên xuống, trái sang phải). */
    val GRID_ORDER = intArrayOf(3, 6, 9, 2, 5, 8, 1, 4, 7)

    private val ARROWS = listOf(
        Triple(intArrayOf(1, 2, 3), "Kế hoạch", "Hay làm việc có tổ chức, nhưng lúc cần cũng khó lên kế hoạch."),
        Triple(intArrayOf(4, 5, 6), "Ý chí", "Ý chí và sức bền tốt."),
        Triple(intArrayOf(7, 8, 9), "Hành động", "Nhiều năng lượng và dám bắt tay vào làm."),
        Triple(intArrayOf(1, 4, 7), "Thực tế", "Làm việc thực tế, chắc chắn."),
        Triple(intArrayOf(2, 5, 8), "Cảm xúc", "Nhạy cảm và hiểu cảm xúc của người khác."),
        Triple(intArrayOf(3, 6, 9), "Trí tuệ", "Tư duy tốt, tiếp thu nhanh."),
        Triple(intArrayOf(1, 5, 9), "Quyết tâm", "Quyết tâm theo đuổi đến cùng."),
        Triple(intArrayOf(3, 5, 7), "Tâm linh", "Có chiều sâu nội tâm và trực giác.")
    )

    private val MASTER = setOf(11, 22, 33)

    fun reduce(n: Int, keepMaster: Boolean = true): Int {
        var v = abs(n)
        while (v > 9 && !(keepMaster && v in MASTER)) {
            var s = 0
            while (v > 0) { s += v % 10; v /= 10 }
            v = s
        }
        return v
    }

    private fun digitSum(n: Int): Int {
        var v = abs(n)
        var s = 0
        while (v > 0) { s += v % 10; v /= 10 }
        return s
    }

    /** Bỏ dấu tiếng Việt, Đ -> D, viết hoa, chỉ giữ A-Z và khoảng trắng. */
    fun normalizeName(raw: String): String {
        val d = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd').replace('Đ', 'D')
            .uppercase()
        return d.filter { it in 'A'..'Z' || it == ' ' }
            .replace(Regex("\\s+"), " ").trim()
    }

    private fun letterValue(c: Char): Int = ((c - 'A') % 9) + 1

    private fun isVowelAt(word: String, i: Int): Boolean {
        val c = word[i]
        if (c in "AEIOU") return true
        if (c != 'Y') return false
        // Y là nguyên âm khi hai bên nó đều không phải nguyên âm
        val prevVowel = i > 0 && word[i - 1] in "AEIOU"
        val nextVowel = i < word.length - 1 && word[i + 1] in "AEIOU"
        return !prevVowel && !nextVowel
    }

    fun hasEnoughLetters(rawName: String): Boolean = normalizeName(rawName).count { it != ' ' } >= 2

    /**
     * @param todayYear/todayMonth/todayDay ngày hiện tại (dùng cho năm, tháng, ngày cá nhân)
     */
    fun calculate(
        rawName: String,
        day: Int,
        month: Int,
        year: Int,
        todayYear: Int,
        todayMonth: Int,
        todayDay: Int
    ): NumerologyResult {
        val norm = normalizeName(rawName)
        var all = 0
        var vowels = 0
        var consonants = 0
        for (word in norm.split(' ')) {
            for (i in word.indices) {
                val v = letterValue(word[i])
                all += v
                if (isVowelAt(word, i)) vowels += v else consonants += v
            }
        }

        val dR = reduce(day)
        val mR = reduce(month)
        val yR = reduce(digitSum(year))
        val lifePath = reduce(dR + mR + yR)
        val expression = reduce(all)
        val soul = reduce(vowels)
        val personality = reduce(consonants)
        val birthDay = reduce(day)
        val attitude = reduce(day + month)
        val maturity = reduce(lifePath + expression)

        // Chu kỳ cá nhân luôn rút gọn về 1..9
        val d1 = reduce(day, false)
        val m1 = reduce(month, false)
        val y1 = reduce(digitSum(year), false)
        val personalYear = reduce(d1 + m1 + reduce(digitSum(todayYear), false), false)
        val personalMonth = reduce(personalYear + reduce(todayMonth, false), false)
        val personalDay = reduce(personalMonth + reduce(todayDay, false), false)

        // Bốn đỉnh cao và bốn thách thức
        val lpSingle = reduce(lifePath, false)
        val end1 = 36 - lpSingle
        val p1 = reduce(m1 + d1)
        val p2 = reduce(d1 + y1)
        val p3 = reduce(p1 + p2)
        val p4 = reduce(m1 + y1)
        val pinnacles = listOf(
            NumerologyPeriod(p1, 0, end1),
            NumerologyPeriod(p2, end1 + 1, end1 + 9),
            NumerologyPeriod(p3, end1 + 10, end1 + 18),
            NumerologyPeriod(p4, end1 + 19, null)
        )
        val c1 = abs(m1 - d1)
        val c2 = abs(d1 - y1)
        val c3 = abs(c1 - c2)
        val c4 = abs(m1 - y1)
        val challenges = listOf(
            NumerologyPeriod(c1, 0, end1),
            NumerologyPeriod(c2, end1 + 1, end1 + 9),
            NumerologyPeriod(c3, end1 + 10, end1 + 18),
            NumerologyPeriod(c4, end1 + 19, null)
        )

        // Biểu đồ ngày sinh
        val counts = IntArray(10)
        "%02d%02d%04d".format(day, month, year).forEach { ch ->
            val dgt = ch - '0'
            if (dgt in 1..9) counts[dgt]++
        }
        val missing = (1..9).filter { counts[it] == 0 }
        val strong = ARROWS.filter { a -> a.first.all { counts[it] > 0 } }.map { it.second }
        val weak = ARROWS.filter { a -> a.first.all { counts[it] == 0 } }.map { it.second }

        return NumerologyResult(
            displayName = rawName.trim(),
            day = day, month = month, year = year,
            lifePath = lifePath, expression = expression, soul = soul, personality = personality,
            birthDay = birthDay, attitude = attitude, maturity = maturity,
            cycleYear = todayYear,
            personalYear = personalYear, personalMonth = personalMonth, personalDay = personalDay,
            pinnacles = pinnacles, challenges = challenges,
            digitCounts = counts, missingDigits = missing,
            strongArrows = strong, weakArrows = weak
        )
    }
}
