package com.mrwind.vn

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

// =====================================================================================
//  BÁT TỰ (TỨ TRỤ) — bộ tính thuần Kotlin, không phụ thuộc giao diện Android.
//
//  Quy ước (xem ghi chú trong từng hàm):
//  - Trụ NĂM đổi tại Lập Xuân (kinh độ Mặt Trời 315°), không phải Tết.
//  - Trụ THÁNG đổi theo 12 Tiết khí (mỗi 30° kinh độ Mặt Trời, bắt đầu từ Lập Xuân), tính đến phút.
//  - Trụ NGÀY lấy từ số ngày Julian (cùng công thức với can chi ngày đang dùng trong app).
//  - Trụ GIỜ theo quy tắc Ngũ Thử Độn từ can ngày.
//  - Giờ Tý muộn (23:00–24:00): mặc định tính sang ngày hôm sau (có thể tắt).
//  Nội dung luận giải chỉ mang tính tham khảo.
// =====================================================================================

/** Dữ liệu đầu vào: ngày giờ DƯƠNG LỊCH theo đồng hồ lúc sinh. */
data class BatTuInput(
    val day: Int,
    val month: Int,
    val year: Int,
    /** 0..23; -1 = không rõ giờ sinh (chỉ lập 3 trụ). */
    val hour: Int = -1,
    val minute: Int = 0,
    val isMale: Boolean = true,
    /** Múi giờ của đồng hồ lúc sinh (Việt Nam hiện nay: 7.0; miền Nam 1960–1975 từng là 8.0). */
    val tzOffsetHours: Double = 7.0,
    /** true = hiệu chỉnh sang giờ Mặt Trời thật (theo kinh độ nơi sinh + phương trình thời gian). */
    val trueSolarTime: Boolean = false,
    val longitudeDeg: Double = 105.0,
    /** true = giờ Tý muộn (23h–24h) tính sang ngày hôm sau. */
    val lateTyNextDay: Boolean = true
)

data class BatTuPillar(
    val label: String,
    val stem: Int,
    val branch: Int,
    /** Thập thần của Thiên can ("Nhật chủ" cho trụ ngày). */
    val stemGod: String,
    val hiddenStems: List<Int>,
    val hiddenGods: List<String>,
    val napAm: String
) {
    val stemName: String get() = BatTuEngine.STEM_VI[stem]
    val branchName: String get() = BatTuEngine.BRANCH_VI[branch]
    val stemHan: String get() = BatTuEngine.STEM_HAN[stem].toString()
    val branchHan: String get() = BatTuEngine.BRANCH_HAN[branch].toString()
    val canChi: String get() = "$stemName $branchName"
    val hiddenText: String
        get() = hiddenStems.indices.joinToString(" • ") { i ->
            "${BatTuEngine.STEM_VI[hiddenStems[i]]} (${hiddenGods[i]})"
        }
}

data class BatTuChart(
    val input: BatTuInput,
    /** Thứ tự: Giờ, Ngày, Tháng, Năm đọc từ phải sang trái ở sách cổ; ở đây dùng Năm, Tháng, Ngày, Giờ (3 hoặc 4 trụ). */
    val pillars: List<BatTuPillar>,
    val hasHour: Boolean,
    val dayMaster: Int,
    /** Điểm ngũ hành theo thứ tự Mộc, Hỏa, Thổ, Kim, Thủy. */
    val elementScores: List<Double>,
    val elementPercent: List<Int>,
    /** Tỷ lệ lực đỡ Nhật chủ (cùng hành + hành sinh ra Nhật chủ) trên tổng, 0..1. */
    val strengthRatio: Double,
    val strengthLabel: String,
    val dacLenh: Boolean,
    val favorable: List<Int>,
    val unfavorable: List<Int>,
    val missing: List<Int>,
    /** Ví dụ "Lập Xuân 04/02/2024 16:27" (giờ Việt Nam UTC+7): Tiết khí mở đầu tháng hiện tại. */
    val monthTermLabel: String,
    val monthBranchLabel: String,
    val effectiveTimeLabel: String,
    val notes: List<String>
) {
    val dayMasterName: String get() = BatTuEngine.STEM_VI[dayMaster]
    val dayMasterElement: Int get() = dayMaster / 2
    val dayMasterElementName: String get() = BatTuEngine.ELEMENT_VI[dayMaster / 2]
    val dayMasterYang: Boolean get() = dayMaster % 2 == 0
    val zodiac: String get() = BatTuEngine.ZODIAC_VI[pillars[0].branch]
}

object BatTuEngine {
    val STEM_VI = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    const val STEM_HAN = "甲乙丙丁戊己庚辛壬癸"
    val BRANCH_VI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    const val BRANCH_HAN = "子丑寅卯辰巳午未申酉戌亥"
    val ELEMENT_VI = arrayOf("Mộc", "Hỏa", "Thổ", "Kim", "Thủy")
    val ZODIAC_VI = arrayOf("Chuột", "Trâu", "Hổ", "Mèo", "Rồng", "Rắn", "Ngựa", "Dê", "Khỉ", "Gà", "Chó", "Heo")

    /** 12 Tiết khí đầu tháng, bắt đầu từ Lập Xuân (tháng Dần). */
    val TERM_VI = arrayOf(
        "Lập Xuân", "Kinh Trập", "Thanh Minh", "Lập Hạ", "Mang Chủng", "Tiểu Thử",
        "Lập Thu", "Bạch Lộ", "Hàn Lộ", "Lập Đông", "Đại Tuyết", "Tiểu Hàn"
    )

    val GOD_VI = arrayOf(
        "Tỷ Kiên", "Kiếp Tài", "Thực Thần", "Thương Quan", "Thiên Tài",
        "Chính Tài", "Thất Sát", "Chính Quan", "Thiên Ấn", "Chính Ấn"
    )

    /** Hành của địa chi (Mộc 0, Hỏa 1, Thổ 2, Kim 3, Thủy 4). */
    private val BRANCH_ELEMENT = intArrayOf(4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4)

    /** Tàng can: chính khí, trung khí, dư khí. */
    private val HIDDEN_STEMS = arrayOf(
        intArrayOf(9),
        intArrayOf(5, 9, 7),
        intArrayOf(0, 2, 4),
        intArrayOf(1),
        intArrayOf(4, 1, 9),
        intArrayOf(2, 6, 4),
        intArrayOf(3, 5),
        intArrayOf(5, 3, 1),
        intArrayOf(6, 8, 4),
        intArrayOf(7),
        intArrayOf(4, 7, 3),
        intArrayOf(8, 0)
    )

    private val NAP_AM_NAMES = arrayOf(
        "Hải Trung Kim", "Lư Trung Hỏa", "Đại Lâm Mộc", "Lộ Bàng Thổ", "Kiếm Phong Kim",
        "Sơn Đầu Hỏa", "Giản Hạ Thủy", "Thành Đầu Thổ", "Bạch Lạp Kim", "Dương Liễu Mộc",
        "Tuyền Trung Thủy", "Ốc Thượng Thổ", "Tích Lịch Hỏa", "Tùng Bách Mộc", "Trường Lưu Thủy",
        "Sa Trung Kim", "Sơn Hạ Hỏa", "Bình Địa Mộc", "Bích Thượng Thổ", "Kim Bạch Kim",
        "Phúc Đăng Hỏa", "Thiên Hà Thủy", "Đại Dịch Thổ", "Thoa Xuyến Kim", "Tang Đố Mộc",
        "Đại Khê Thủy", "Sa Trung Thổ", "Thiên Thượng Hỏa", "Thạch Lựu Mộc", "Đại Hải Thủy"
    )

    private val DAY_MASTER_TEXT = arrayOf(
        "Giáp Mộc (cây đại thụ): thẳng thắn, có chí tiến thủ, thích dẫn dắt; đôi lúc cứng nhắc, khó cúi mình.",
        "Ất Mộc (hoa cỏ, dây leo): mềm mại, khéo thích nghi, tinh tế trong giao tiếp; dễ lo nghĩ và nhạy cảm.",
        "Bính Hỏa (mặt trời): nhiệt tình, cởi mở, hào phóng, thích được ghi nhận; đôi lúc nóng vội.",
        "Đinh Hỏa (ngọn nến): ấm áp, tinh tế, giàu cảm xúc và suy tư; kiên trì âm thầm.",
        "Mậu Thổ (núi đất): vững chãi, đáng tin cậy, trọng chữ tín; chậm thay đổi, hơi bảo thủ.",
        "Kỷ Thổ (đất ruộng vườn): khiêm nhường, chu đáo, biết vun vén; hay cân nhắc và suy xét nhiều.",
        "Canh Kim (gươm sắt): quyết đoán, nghĩa khí, thẳng tính, thích hành động; đôi lúc cứng và hơi nóng.",
        "Tân Kim (ngọc trang sức): tinh tế, yêu cái đẹp, tự trọng cao; nhạy cảm với đánh giá của người khác.",
        "Nhâm Thủy (sông lớn, biển cả): phóng khoáng, thông minh, linh hoạt, thích tự do; khó ổn định lâu một chỗ.",
        "Quý Thủy (mưa, sương): nhạy bén, giàu trực giác, kín đáo, nhiều ý tưởng; dễ nghĩ ngợi."
    )

    private val ELEMENT_COLORS = arrayOf(
        "xanh lá", "đỏ, cam, hồng, tím", "vàng, nâu", "trắng, xám, ánh kim", "xanh dương, đen"
    )

    // ---------------------------------------------------------------------------------
    //  Thiên văn: kinh độ biểu kiến của Mặt Trời (VSOP87 rút gọn + chương động + quang sai)
    // ---------------------------------------------------------------------------------

    private val L0 = arrayOf(
        doubleArrayOf(175347046.0, 0.0, 0.0), doubleArrayOf(3341656.0, 4.6692568, 6283.07585),
        doubleArrayOf(34894.0, 4.6261, 12566.1517), doubleArrayOf(3497.0, 2.7441, 5753.3849),
        doubleArrayOf(3418.0, 2.8289, 3.5231), doubleArrayOf(3136.0, 3.6277, 77713.7715),
        doubleArrayOf(2676.0, 4.4181, 7860.4194), doubleArrayOf(2343.0, 6.1352, 3930.2097),
        doubleArrayOf(1324.0, 0.7425, 11506.7698), doubleArrayOf(1273.0, 2.0371, 529.691),
        doubleArrayOf(1199.0, 1.1096, 1577.3435), doubleArrayOf(990.0, 5.233, 5884.927),
        doubleArrayOf(902.0, 2.045, 26.298), doubleArrayOf(857.0, 3.508, 398.149),
        doubleArrayOf(780.0, 1.179, 5223.694), doubleArrayOf(753.0, 2.533, 5507.553),
        doubleArrayOf(505.0, 4.583, 18849.228), doubleArrayOf(492.0, 4.205, 775.523),
        doubleArrayOf(357.0, 2.92, 0.067), doubleArrayOf(317.0, 5.849, 11790.629),
        doubleArrayOf(284.0, 1.899, 796.298), doubleArrayOf(271.0, 0.315, 10977.079),
        doubleArrayOf(243.0, 0.345, 5486.778), doubleArrayOf(206.0, 4.806, 2544.314),
        doubleArrayOf(205.0, 1.869, 5573.143), doubleArrayOf(202.0, 2.458, 6069.777),
        doubleArrayOf(156.0, 0.833, 213.299), doubleArrayOf(132.0, 3.411, 2942.463),
        doubleArrayOf(126.0, 1.083, 20.775), doubleArrayOf(115.0, 0.645, 0.98),
        doubleArrayOf(103.0, 0.636, 4694.003), doubleArrayOf(102.0, 0.976, 15720.839),
        doubleArrayOf(102.0, 4.267, 7.114), doubleArrayOf(99.0, 6.21, 2146.17),
        doubleArrayOf(98.0, 0.68, 155.42), doubleArrayOf(86.0, 5.98, 161000.69),
        doubleArrayOf(85.0, 1.3, 6275.96), doubleArrayOf(85.0, 3.67, 71430.7),
        doubleArrayOf(80.0, 1.81, 17260.15)
    )
    private val L1 = arrayOf(
        doubleArrayOf(628331966747.0, 0.0, 0.0), doubleArrayOf(206059.0, 2.678235, 6283.07585),
        doubleArrayOf(4303.0, 2.6351, 12566.1517), doubleArrayOf(425.0, 1.59, 3.523),
        doubleArrayOf(119.0, 5.796, 26.298), doubleArrayOf(109.0, 2.966, 1577.344),
        doubleArrayOf(93.0, 2.59, 18849.23), doubleArrayOf(72.0, 1.14, 529.69),
        doubleArrayOf(68.0, 1.87, 398.15), doubleArrayOf(67.0, 4.41, 5507.55),
        doubleArrayOf(59.0, 2.89, 5223.69), doubleArrayOf(56.0, 2.17, 155.42),
        doubleArrayOf(45.0, 0.4, 796.3), doubleArrayOf(36.0, 0.47, 775.52),
        doubleArrayOf(29.0, 2.65, 7.11), doubleArrayOf(21.0, 5.34, 0.98),
        doubleArrayOf(19.0, 1.85, 5486.78), doubleArrayOf(19.0, 4.97, 213.3),
        doubleArrayOf(17.0, 2.99, 6275.96), doubleArrayOf(16.0, 0.03, 2544.31)
    )
    private val L2 = arrayOf(
        doubleArrayOf(52919.0, 0.0, 0.0), doubleArrayOf(8720.0, 1.0721, 6283.0758),
        doubleArrayOf(309.0, 0.867, 12566.152), doubleArrayOf(27.0, 0.05, 3.52),
        doubleArrayOf(16.0, 5.19, 26.3), doubleArrayOf(16.0, 3.68, 155.42),
        doubleArrayOf(10.0, 0.76, 18849.23), doubleArrayOf(9.0, 2.06, 77713.77),
        doubleArrayOf(7.0, 0.83, 775.52), doubleArrayOf(5.0, 4.66, 1577.34)
    )
    private val L3 = arrayOf(
        doubleArrayOf(289.0, 5.844, 6283.076), doubleArrayOf(35.0, 0.0, 0.0),
        doubleArrayOf(17.0, 5.49, 12566.15), doubleArrayOf(3.0, 5.2, 155.42), doubleArrayOf(1.0, 4.72, 3.52)
    )
    private val L4 = arrayOf(
        doubleArrayOf(114.0, 3.142, 0.0), doubleArrayOf(8.0, 4.13, 6283.08), doubleArrayOf(1.0, 3.84, 12566.15)
    )
    private val L5 = arrayOf(doubleArrayOf(1.0, 3.14, 0.0))
    private val R0 = arrayOf(
        doubleArrayOf(100013989.0, 0.0, 0.0), doubleArrayOf(1670700.0, 3.0984635, 6283.07585),
        doubleArrayOf(13956.0, 3.05525, 12566.1517), doubleArrayOf(3084.0, 5.1985, 77713.7715),
        doubleArrayOf(1628.0, 1.1739, 5753.3849), doubleArrayOf(1576.0, 2.8469, 7860.4194),
        doubleArrayOf(925.0, 5.453, 11506.77), doubleArrayOf(542.0, 4.564, 3930.21),
        doubleArrayOf(472.0, 3.661, 5884.927), doubleArrayOf(346.0, 0.964, 5507.553),
        doubleArrayOf(329.0, 5.9, 5223.694), doubleArrayOf(307.0, 0.299, 5573.143),
        doubleArrayOf(243.0, 4.273, 11790.629), doubleArrayOf(212.0, 5.847, 1577.344),
        doubleArrayOf(186.0, 5.022, 10977.079), doubleArrayOf(175.0, 3.012, 18849.228),
        doubleArrayOf(110.0, 5.055, 5486.778), doubleArrayOf(98.0, 0.89, 6069.78),
        doubleArrayOf(86.0, 5.69, 15720.84), doubleArrayOf(86.0, 1.27, 161000.69),
        doubleArrayOf(65.0, 0.27, 17260.15), doubleArrayOf(63.0, 0.92, 529.69),
        doubleArrayOf(57.0, 2.01, 83996.85), doubleArrayOf(56.0, 5.24, 71430.7),
        doubleArrayOf(49.0, 3.25, 2544.31), doubleArrayOf(47.0, 2.58, 775.52),
        doubleArrayOf(45.0, 5.54, 9437.76), doubleArrayOf(43.0, 6.01, 6275.96),
        doubleArrayOf(39.0, 5.36, 4694.0), doubleArrayOf(38.0, 2.39, 8827.39),
        doubleArrayOf(37.0, 0.83, 19651.05), doubleArrayOf(37.0, 4.9, 12139.55),
        doubleArrayOf(36.0, 1.67, 12036.46), doubleArrayOf(35.0, 1.84, 2942.46),
        doubleArrayOf(33.0, 0.24, 7084.9), doubleArrayOf(32.0, 0.18, 5088.63),
        doubleArrayOf(32.0, 1.78, 398.15), doubleArrayOf(28.0, 1.21, 6286.6),
        doubleArrayOf(28.0, 1.9, 6279.55), doubleArrayOf(26.0, 4.59, 10447.39)
    )
    private val R1 = arrayOf(
        doubleArrayOf(103019.0, 1.10749, 6283.07585), doubleArrayOf(1721.0, 1.0644, 12566.1517),
        doubleArrayOf(702.0, 3.142, 0.0)
    )

    private fun series(t: Double, s: Array<DoubleArray>): Double {
        var sum = 0.0
        for (term in s) sum += term[0] * cos(term[1] + term[2] * t)
        return sum
    }

    /** ΔT (giây) = TT − UT theo công thức của Espenak & Meeus, đủ chính xác cho 1900–2100. */
    private fun deltaT(y: Double): Double = when {
        y < 1920 -> { val t = y - 1900; -2.79 + 1.494119 * t - 0.0598939 * t * t + 0.0061966 * t * t * t - 0.000197 * t * t * t * t }
        y < 1941 -> { val t = y - 1920; 21.20 + 0.84493 * t - 0.076100 * t * t + 0.0020936 * t * t * t }
        y < 1961 -> { val t = y - 1950; 29.07 + 0.407 * t - t * t / 233.0 + t * t * t / 2547.0 }
        y < 1986 -> { val t = y - 1975; 45.45 + 1.067 * t - t * t / 260.0 - t * t * t / 718.0 }
        y < 2005 -> {
            val t = y - 2000
            63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t * t * t +
                0.000651814 * t * t * t * t + 0.00002373599 * t * t * t * t * t
        }
        y < 2050 -> { val t = y - 2000; 62.92 + 0.32217 * t + 0.005589 * t * t }
        else -> -20.0 + 32.0 * ((y - 1820.0) / 100.0) * ((y - 1820.0) / 100.0) - 0.5628 * (2150.0 - y)
    }

    private fun norm360(x: Double): Double = ((x % 360.0) + 360.0) % 360.0

    /** Kinh độ biểu kiến của Mặt Trời (độ, 0..360) tại thời điểm JD (UT). */
    internal fun sunLongitude(jdUt: Double): Double {
        val y = 2000.0 + (jdUt - 2451545.0) / 365.25
        val jde = jdUt + deltaT(y) / 86400.0
        val t = (jde - 2451545.0) / 365250.0
        val l = (series(t, L0) + series(t, L1) * t + series(t, L2) * t * t + series(t, L3) * t * t * t +
            series(t, L4) * t * t * t * t + series(t, L5) * t * t * t * t * t) / 1e8
        val r = (series(t, R0) + series(t, R1) * t) / 1e8
        var lon = Math.toDegrees(l) + 180.0
        val tc = t * 10.0
        val om = 125.04452 - 1934.136261 * tc
        val lm = 280.4665 + 36000.7698 * tc
        val lp = 218.3165 + 481267.8813 * tc
        val dpsi = (-17.20 * sin(Math.toRadians(om)) - 1.32 * sin(Math.toRadians(2 * lm)) -
            0.23 * sin(Math.toRadians(2 * lp)) + 0.21 * sin(Math.toRadians(2 * om))) / 3600.0
        lon += dpsi - 20.4898 / 3600.0 / r
        return norm360(lon)
    }

    /** Tìm thời điểm (JD UT) Mặt Trời đạt kinh độ [target], bắt đầu dò từ [guessJd]. */
    internal fun timeOfLongitude(target: Double, guessJd: Double): Double {
        var jd = guessJd
        for (i in 0 until 40) {
            val diff = ((target - sunLongitude(jd) + 540.0) % 360.0 + 360.0) % 360.0 - 180.0
            jd += diff / 0.9856
            if (abs(diff) < 1e-7) break
        }
        return jd
    }

    // ---------------------------------------------------------------------------------
    //  Lịch
    // ---------------------------------------------------------------------------------

    /** Số ngày Julian (nguyên) của ngày dương lịch Gregorian, khớp với jdFromDate() của app. */
    internal fun jdn(d: Int, m: Int, y: Int): Int {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
    }

    private fun civilFromJdn(j: Int): IntArray {
        val a = j + 32044
        val b = (4 * a + 3) / 146097
        val c = a - 146097 * b / 4
        val d = (4 * c + 3) / 1461
        val e = c - 1461 * d / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = 100 * b + d - 4800 + m / 10
        return intArrayOf(day, month, year)
    }

    private fun fdiv(a: Long, b: Long): Long {
        val q = a / b
        return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q
    }

    private fun fmod(a: Long, b: Long): Long = a - fdiv(a, b) * b

    private fun pmod(a: Int, b: Int): Int = ((a % b) + b) % b

    private fun two(n: Int): String = n.toString().padStart(2, '0')

    /** Định dạng thời điểm JD (UT) theo giờ Việt Nam (UTC+7): dd/MM/yyyy HH:mm. */
    private fun formatVn(jdUt: Double): String {
        val totalMin = ((jdUt + 0.5) * 1440.0 + 7 * 60).roundToLong()
        val dayNo = fdiv(totalMin, 1440L)
        val minOfDay = fmod(totalMin, 1440L).toInt()
        val c = civilFromJdn(dayNo.toInt())
        return "${two(c[0])}/${two(c[1])}/${c[2]} ${two(minOfDay / 60)}:${two(minOfDay % 60)}"
    }

    // ---------------------------------------------------------------------------------
    //  Can chi, thập thần
    // ---------------------------------------------------------------------------------

    fun stemElement(stem: Int): Int = stem / 2

    fun branchElement(branch: Int): Int = BRANCH_ELEMENT[branch]

    /** Chỉ số thập thần (0..9, xem [GOD_VI]) của can [x] so với Nhật chủ [dm]. */
    internal fun godIndex(dm: Int, x: Int): Int {
        val rel = (stemElement(x) - stemElement(dm) + 5) % 5
        val same = (x % 2) == (dm % 2)
        return when (rel) {
            0 -> if (same) 0 else 1
            1 -> if (same) 2 else 3
            2 -> if (same) 4 else 5
            3 -> if (same) 6 else 7
            else -> if (same) 8 else 9
        }
    }

    private fun napAmOf(stem: Int, branch: Int): String {
        for (n in 0 until 60) {
            if (n % 10 == stem && n % 12 == branch) return NAP_AM_NAMES[n / 2]
        }
        return ""
    }

    private fun makePillar(label: String, stem: Int, branch: Int, dm: Int, isDay: Boolean): BatTuPillar {
        val hidden = HIDDEN_STEMS[branch].toList()
        return BatTuPillar(
            label = label,
            stem = stem,
            branch = branch,
            stemGod = if (isDay) "Nhật chủ" else GOD_VI[godIndex(dm, stem)],
            hiddenStems = hidden,
            hiddenGods = hidden.map { GOD_VI[godIndex(dm, it)] },
            napAm = napAmOf(stem, branch)
        )
    }

    // ---------------------------------------------------------------------------------
    //  Lập lá số
    // ---------------------------------------------------------------------------------

    fun calculate(inp: BatTuInput): BatTuChart {
        val hasHour = inp.hour in 0..23
        val hh = if (hasHour) inp.hour else 12
        val mi = if (hasHour) inp.minute.coerceIn(0, 59) else 0
        val notes = mutableListOf<String>()

        val jdnCivil = jdn(inp.day, inp.month, inp.year)
        // Thời điểm tuyệt đối (JD, UT): dùng cho trụ Năm và trụ Tháng (Mặt Trời không phụ thuộc múi giờ)
        val jdUt = (jdnCivil - 0.5) + (hh * 60 + mi) / 1440.0 - inp.tzOffsetHours / 24.0

        // Giờ dùng cho trụ Ngày và trụ Giờ: quy về giờ chuẩn UTC+7, hoặc giờ Mặt Trời thật nếu được bật
        var effMin = jdnCivil.toLong() * 1440L + hh * 60 + mi - (inp.tzOffsetHours * 60.0).roundToLong() + 420L
        if (inp.trueSolarTime) {
            val doy = jdnCivil - jdn(1, 1, inp.year) + 1
            val b = 2.0 * PI * (doy - 81) / 364.0
            val eot = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)
            effMin += ((inp.longitudeDeg - 105.0) * 4.0 + eot).roundToLong()
        }
        val effJdn = fdiv(effMin, 1440L).toInt()
        val minOfDay = fmod(effMin, 1440L).toInt()
        val effHour = minOfDay / 60

        // --- Trụ Năm (đổi tại Lập Xuân) ---
        val liChun = timeOfLongitude(315.0, jdn(4, 2, inp.year) - 0.5 + 0.3)
        val baziYear = if (jdUt < liChun) inp.year - 1 else inp.year
        val yearStem = pmod(baziYear - 4, 10)
        val yearBranch = pmod(baziYear - 4, 12)

        // --- Trụ Tháng (theo Tiết khí) ---
        val lam = sunLongitude(jdUt)
        val monthIdx = floor(norm360(lam - 315.0) / 30.0).toInt().coerceIn(0, 11)
        val monthBranch = (2 + monthIdx) % 12
        val monthStem = ((yearStem % 5) * 2 + 2 + monthIdx) % 10

        // --- Trụ Ngày ---
        val lateTyShift = hasHour && inp.lateTyNextDay && effHour == 23
        val dayJdn = effJdn + if (lateTyShift) 1 else 0
        val dayStem = (dayJdn + 9) % 10
        val dayBranch = (dayJdn + 1) % 12

        // --- Trụ Giờ (Ngũ Thử Độn). Giờ Tý muộn luôn lấy can của ngày hôm sau để khởi can giờ ---
        var hourStem = -1
        var hourBranch = -1
        if (hasHour) {
            hourBranch = ((effHour + 1) / 2) % 12
            val baseJdn = if (effHour == 23) effJdn + 1 else effJdn
            val baseStem = (baseJdn + 9) % 10
            hourStem = ((baseStem % 5) * 2 + hourBranch) % 10
        }

        val dm = dayStem
        val pillars = mutableListOf(
            makePillar("Năm", yearStem, yearBranch, dm, false),
            makePillar("Tháng", monthStem, monthBranch, dm, false),
            makePillar("Ngày", dayStem, dayBranch, dm, true)
        )
        if (hasHour) pillars.add(makePillar("Giờ", hourStem, hourBranch, dm, false))

        // --- Tiết khí mở đầu tháng + cảnh báo gần ranh giới ---
        val termTarget = norm360(315.0 + 30.0 * monthIdx)
        val back = norm360(lam - termTarget)
        val startJd = timeOfLongitude(termTarget, jdUt - back / 0.9856)
        val nextTarget = norm360(315.0 + 30.0 * (monthIdx + 1))
        val forward = norm360(nextTarget - lam)
        val nextJd = timeOfLongitude(nextTarget, jdUt + forward / 0.9856)
        val monthTermLabel = "${TERM_VI[monthIdx]} ${formatVn(startJd)}"
        val nextTermName = TERM_VI[(monthIdx + 1) % 12]

        if (hasHour) {
            val toStart = (jdUt - startJd) * 1440.0
            val toNext = (nextJd - jdUt) * 1440.0
            if (toStart < 90.0) {
                notes.add(
                    "Giờ sinh chỉ cách Tiết ${TERM_VI[monthIdx]} (${formatVn(startJd)}) khoảng ${toStart.roundToInt()} phút. " +
                        "Chỉ cần giờ sinh hoặc đồng hồ lệch một chút là trụ tháng (và trụ năm nếu là Lập Xuân) sẽ khác, nên kiểm tra lại giờ sinh."
                )
            } else if (toNext < 90.0) {
                notes.add(
                    "Giờ sinh chỉ cách Tiết $nextTermName (${formatVn(nextJd)}) khoảng ${toNext.roundToInt()} phút. " +
                        "Chỉ cần giờ sinh hoặc đồng hồ lệch một chút là trụ tháng (và trụ năm nếu là Lập Xuân) sẽ khác, nên kiểm tra lại giờ sinh."
                )
            }
        } else {
            val dayStartJd = jdnCivil - 0.5 - inp.tzOffsetHours / 24.0
            val dayEndJd = dayStartJd + 1.0
            if (startJd in dayStartJd..dayEndJd) {
                notes.add("Không rõ giờ sinh và Tiết ${TERM_VI[monthIdx]} rơi đúng ngày này (${formatVn(startJd)}): trụ tháng có thể khác tùy giờ sinh thật.")
            } else if (nextJd in dayStartJd..dayEndJd) {
                notes.add("Không rõ giờ sinh và Tiết $nextTermName rơi đúng ngày này (${formatVn(nextJd)}): trụ tháng có thể khác tùy giờ sinh thật.")
            }
            notes.add("Không rõ giờ sinh nên chỉ lập 3 trụ (Năm, Tháng, Ngày); phần phân tích mang tính tương đối.")
        }
        if (hasHour && effHour == 23) {
            notes.add(
                if (inp.lateTyNextDay) "Sinh giờ Tý muộn (23h–24h): đang tính sang ngày hôm sau. Có thể đổi trong Tùy chọn nâng cao."
                else "Sinh giờ Tý muộn (23h–24h): đang giữ nguyên ngày sinh (can giờ vẫn tính theo ngày hôm sau)."
            )
        }
        if (inp.year <= 1975) {
            notes.add(
                "Trước năm 1976 Việt Nam từng dùng nhiều múi giờ khác nhau (miền Nam UTC+8 giai đoạn 1960–1975, " +
                    "thời Nhật và Pháp thuộc cũng khác). Hãy chọn đúng múi giờ lúc sinh trong Tùy chọn nâng cao."
            )
        }

        // --- Ngũ hành ---
        val dmElement = stemElement(dm)
        val score = DoubleArray(5)
        // Thiên can
        score[stemElement(yearStem)] += 1.0
        score[stemElement(monthStem)] += 1.2
        score[dmElement] += 1.5
        if (hasHour) score[stemElement(hourStem)] += 1.0
        // Địa chi (tàng can theo tỉ trọng, tháng sinh có trọng số lớn nhất)
        fun addBranch(branch: Int, weight: Double) {
            val hs = HIDDEN_STEMS[branch]
            val shares = when (hs.size) {
                1 -> doubleArrayOf(1.0)
                2 -> doubleArrayOf(0.7, 0.3)
                else -> doubleArrayOf(0.6, 0.3, 0.1)
            }
            for (i in hs.indices) score[stemElement(hs[i])] += weight * shares[i]
        }
        addBranch(yearBranch, 1.0)
        addBranch(monthBranch, 3.0)
        addBranch(dayBranch, 1.8)
        if (hasHour) addBranch(hourBranch, 1.0)

        val total = score.sum()
        val percent = MutableList(5) { (score[it] / total * 100.0).roundToInt() }
        // Chỉnh để tổng đúng 100
        val diff = 100 - percent.sum()
        if (diff != 0) {
            val big = (0 until 5).maxByOrNull { score[it] } ?: 0
            percent[big] = percent[big] + diff
        }

        val supportElement = (dmElement + 4) % 5 // hành sinh ra Nhật chủ (Ấn)
        val ratio = (score[dmElement] + score[supportElement]) / total
        val label = when {
            ratio >= 0.70 -> "Rất vượng"
            ratio >= 0.55 -> "Vượng"
            ratio >= 0.45 -> "Cân bằng"
            ratio >= 0.30 -> "Nhược"
            else -> "Rất nhược"
        }
        val monthMainElement = stemElement(HIDDEN_STEMS[monthBranch][0])
        val dacLenh = monthMainElement == dmElement || monthMainElement == supportElement

        val byScoreAsc = (0 until 5).sortedBy { score[it] }
        val favorable: List<Int>
        val unfavorable: List<Int>
        when {
            ratio >= 0.55 -> {
                // Thân vượng: cần tiết bớt / chế bớt (Thực Thương, Tài, Quan Sát)
                val drains = listOf((dmElement + 1) % 5, (dmElement + 2) % 5, (dmElement + 3) % 5)
                favorable = drains.sortedBy { score[it] }.take(2)
                unfavorable = listOf(dmElement, supportElement)
            }
            ratio < 0.45 -> {
                // Thân nhược: cần được trợ giúp (Ấn, Tỷ Kiếp)
                favorable = listOf(supportElement, dmElement)
                unfavorable = listOf((dmElement + 1) % 5, (dmElement + 2) % 5, (dmElement + 3) % 5)
                    .sortedByDescending { score[it] }.take(2)
            }
            else -> {
                favorable = byScoreAsc.take(2)
                unfavorable = listOf(byScoreAsc.last())
            }
        }
        val missing = (0 until 5).filter { percent[it] < 5 }

        val effCivil = civilFromJdn(effJdn)
        val effLabel = (if (hasHour) "${two(minOfDay / 60)}:${two(minOfDay % 60)} " else "") +
            "${two(effCivil[0])}/${two(effCivil[1])}/${effCivil[2]} " +
            (if (inp.trueSolarTime) "(giờ Mặt Trời thật)" else "(giờ chuẩn UTC+7)")

        return BatTuChart(
            input = inp,
            pillars = pillars,
            hasHour = hasHour,
            dayMaster = dm,
            elementScores = score.toList(),
            elementPercent = percent,
            strengthRatio = ratio,
            strengthLabel = label,
            dacLenh = dacLenh,
            favorable = favorable,
            unfavorable = unfavorable,
            missing = missing,
            monthTermLabel = monthTermLabel,
            monthBranchLabel = "Tháng ${BRANCH_VI[monthBranch]}",
            effectiveTimeLabel = effLabel,
            notes = notes
        )
    }

    // ---------------------------------------------------------------------------------
    //  Văn bản diễn giải (dùng chung cho màn hình và thẻ chia sẻ)
    // ---------------------------------------------------------------------------------

    fun elementList(list: List<Int>): String = list.joinToString(", ") { ELEMENT_VI[it] }

    fun colorsOf(list: List<Int>): String = list.joinToString("; ") { ELEMENT_COLORS[it] }

    fun elementBarText(chart: BatTuChart): String =
        (0 until 5).joinToString("  •  ") { "${ELEMENT_VI[it]} ${chart.elementPercent[it]}%" }

    fun strengthText(chart: BatTuChart): String {
        val pct = (chart.strengthRatio * 100).roundToInt()
        val lenh = if (chart.dacLenh) "đắc lệnh (sinh đúng tháng hợp hành Nhật chủ)" else "không đắc lệnh"
        val meaning = when (chart.strengthLabel) {
            "Rất vượng", "Vượng" -> "Nội lực mạnh, hợp với việc dùng sức: sáng tạo, kinh doanh, gánh trách nhiệm. Cần có nơi 'xả' năng lượng."
            "Cân bằng" -> "Các lực khá cân bằng, ít thiên lệch; linh hoạt theo từng giai đoạn."
            else -> "Nội lực mỏng hơn, hợp với môi trường có người nâng đỡ, học hỏi và tích lũy dần; tránh ôm quá nhiều việc cùng lúc."
        }
        return "${chart.strengthLabel} ($pct% lực đỡ Nhật chủ), $lenh. $meaning"
    }

    fun favorableText(chart: BatTuChart): String {
        val fav = chart.favorable
        val unf = chart.unfavorable
        return "Hợp: ${elementList(fav)} (màu ${colorsOf(fav)}). " +
            "Nên hạn chế thiên về: ${elementList(unf)}."
    }

    fun dayMasterText(chart: BatTuChart): String =
        "${DAY_MASTER_TEXT[chart.dayMaster]}"

    fun missingText(chart: BatTuChart): String =
        if (chart.missing.isEmpty()) "Không thiếu hành nào đáng kể."
        else "Thiếu / rất ít: ${elementList(chart.missing)}."

    /** Các dòng tóm tắt dạng (tiêu đề, nội dung) dùng cho thẻ ảnh chia sẻ. */
    fun summaryRows(chart: BatTuChart): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows.add("Nhật chủ" to "${chart.dayMasterName} ${chart.dayMasterElementName} (${if (chart.dayMasterYang) "dương" else "âm"}). ${dayMasterText(chart).substringAfter(": ")}")
        rows.add("Ngũ hành" to "${elementBarText(chart)}. ${missingText(chart)}")
        rows.add("Sức mạnh Nhật chủ" to strengthText(chart))
        rows.add("Dụng thần gợi ý" to favorableText(chart))
        return rows
    }
}
