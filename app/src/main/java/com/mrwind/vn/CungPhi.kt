package com.mrwind.vn

/**
 * Cung phi Bát trạch: từ năm sinh (tính theo Lập Xuân) và giới tính suy ra cung phi, nhóm Đông / Tây tứ mệnh
 * và 8 hướng tốt xấu. Thuần Kotlin, không phụ thuộc Android.
 *
 * Quy ước quái số: 1 Khảm, 2 Khôn, 3 Chấn, 4 Tốn, 5 (trung cung), 6 Càn, 7 Đoài, 8 Cấn, 9 Ly.
 * Trong code, mỗi quái được đánh chỉ số theo thứ tự QUAI_* bên dưới (0..7).
 */
data class CungPhiResult(
    /** Năm dùng để tính (đã trừ 1 nếu sinh trước Lập Xuân). */
    val effectiveYear: Int,
    val isMale: Boolean,
    /** Số quái 1..9 trước khi đổi trung cung (5). */
    val kuaNumber: Int,
    /** Chỉ số quái 0..7 theo thứ tự Khảm, Khôn, Chấn, Tốn, Càn, Đoài, Cấn, Ly. */
    val trigram: Int,
    val eastGroup: Boolean,
    /** 8 hướng: chỉ số 0..7 theo thứ tự Bắc, Đông Bắc, Đông, Đông Nam, Nam, Tây Nam, Tây, Tây Bắc. Giá trị là chỉ số sao 0..7 (CungPhiEngine.STAR_NAME). */
    val starByDirection: IntArray
) {
    val trigramName: String get() = CungPhiEngine.TRIGRAM_NAME[trigram]
    val trigramHan: String get() = CungPhiEngine.TRIGRAM_HAN[trigram].toString()
    val trigramSymbol: String get() = CungPhiEngine.TRIGRAM_SYMBOL[trigram].toString()
    val elementName: String get() = CungPhiEngine.TRIGRAM_ELEMENT[trigram]
    val groupName: String get() = if (eastGroup) "Đông tứ mệnh" else "Tây tứ mệnh"
}

object CungPhiEngine {
    val TRIGRAM_NAME = listOf("Khảm", "Khôn", "Chấn", "Tốn", "Càn", "Đoài", "Cấn", "Ly")
    const val TRIGRAM_HAN = "坎坤震巽乾兌艮離"
    const val TRIGRAM_SYMBOL = "☵☷☳☴☰☱☶☲"
    val TRIGRAM_ELEMENT = listOf("Thủy", "Thổ", "Mộc", "Mộc", "Kim", "Kim", "Thổ", "Hỏa")

    /** Hướng của từng quái (Khảm Bắc, Khôn Tây Nam, ...) dưới dạng chỉ số hướng 0..7. */
    private val TRIGRAM_DIRECTION = intArrayOf(0, 5, 2, 3, 7, 6, 1, 4)

    val DIRECTION_NAME = listOf("Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc")

    /** 0..3 là sao tốt, 4..7 là sao xấu. */
    val STAR_NAME = listOf(
        "Sinh Khí", "Thiên Y", "Diên Niên", "Phục Vị",
        "Họa Hại", "Ngũ Quỷ", "Lục Sát", "Tuyệt Mệnh"
    )

    val STAR_MEANING = listOf(
        "Tài lộc, sức sống, công việc hanh thông. Hướng tốt nhất.",
        "Sức khỏe, được quý nhân giúp, ít bệnh tật.",
        "Hòa thuận, bền vững các mối quan hệ, gia đạo êm ấm.",
        "Bình yên, ổn định, tinh thần thư thái, hợp để nghỉ ngơi.",
        "Dễ gặp thị phi, hao tài nhẹ, bất hòa.",
        "Dễ gặp trắc trở, tai họa nhỏ, thất thoát.",
        "Dễ mệt mỏi, tranh chấp, quan hệ căng thẳng.",
        "Hướng xấu nhất, nên tránh đặt cửa chính, giường, bếp."
    )

    /**
     * Với mỗi quái (theo thứ tự Khảm, Khôn, Chấn, Tốn, Càn, Đoài, Cấn, Ly): chỉ số quái ở hướng
     * Sinh Khí, Thiên Y, Diên Niên, Phục Vị, Họa Hại, Ngũ Quỷ, Lục Sát, Tuyệt Mệnh.
     */
    private val STAR_TRIGRAM_TABLE = arrayOf(
        intArrayOf(3, 2, 7, 0, 5, 6, 4, 1), // Khảm
        intArrayOf(6, 5, 4, 1, 3, 2, 7, 0), // Khôn
        intArrayOf(7, 0, 3, 2, 6, 4, 1, 5), // Chấn
        intArrayOf(0, 7, 2, 3, 4, 1, 5, 6), // Tốn
        intArrayOf(5, 6, 1, 4, 2, 3, 0, 7), // Càn
        intArrayOf(4, 1, 6, 5, 0, 7, 3, 2), // Đoài
        intArrayOf(1, 4, 5, 6, 7, 0, 2, 3), // Cấn
        intArrayOf(2, 3, 0, 7, 1, 5, 6, 4)  // Ly
    )

    private fun norm(v: Int, m: Int) = ((v % m) + m) % m

    /** Năm dùng để tính: năm Bát Tự (đổi tại Lập Xuân), không phải năm âm lịch theo Tết. */
    fun effectiveYear(day: Int, month: Int, year: Int): Int {
        val chart = BatTuEngine.calculate(
            BatTuInput(day = day, month = month, year = year, hour = -1, minute = 0, isMale = true)
        )
        val stem = chart.pillars[0].stem
        for (y in intArrayOf(year, year - 1)) {
            if (norm(y - 4, 10) == stem) return y
        }
        return year
    }

    /** Tính số quái 1..9 (đã đổi trung cung 5 về Khôn cho nam, Cấn cho nữ). */
    fun kuaNumber(effectiveYear: Int, isMale: Boolean): Int {
        val n = effectiveYear % 100
        var d = n
        while (d > 9) d = d / 10 + d % 10
        if (d == 0) d = 9
        var k: Int
        if (effectiveYear < 2000) {
            k = if (isMale) 10 - d else d + 5
        } else {
            k = if (isMale) 9 - d else d + 6
        }
        while (k > 9) k -= 9
        while (k < 1) k += 9
        if (k == 5) k = if (isMale) 2 else 8
        return k
    }

    private fun kuaToTrigram(k: Int): Int = when (k) {
        1 -> 0
        2 -> 1
        3 -> 2
        4 -> 3
        6 -> 4
        7 -> 5
        8 -> 6
        else -> 7 // 9
    }

    fun calculate(day: Int, month: Int, year: Int, isMale: Boolean): CungPhiResult {
        val ey = effectiveYear(day, month, year)
        val k = kuaNumber(ey, isMale)
        val tri = kuaToTrigram(k)
        val east = tri == 0 || tri == 2 || tri == 3 || tri == 7
        val byDir = IntArray(8) { -1 }
        for (star in 0 until 8) {
            val targetTrigram = STAR_TRIGRAM_TABLE[tri][star]
            // Phục Vị nằm ở hướng của chính quái; các sao khác theo bảng
            byDir[TRIGRAM_DIRECTION[targetTrigram]] = star
        }
        return CungPhiResult(ey, isMale, k, tri, east, byDir)
    }

    fun goodDirections(r: CungPhiResult): List<String> =
        (0 until 4).map { star -> dirOfStar(r, star) }.map { DIRECTION_NAME[it] }

    fun badDirections(r: CungPhiResult): List<String> =
        (4 until 8).map { star -> dirOfStar(r, star) }.map { DIRECTION_NAME[it] }

    fun dirOfStar(r: CungPhiResult, star: Int): Int = r.starByDirection.indexOf(star)

    fun starLine(r: CungPhiResult, star: Int): String =
        "${STAR_NAME[star]}: ${DIRECTION_NAME[dirOfStar(r, star)]}"

    /** Đánh giá một hướng (cửa chính, giường, bếp...) với cung phi này. */
    fun directionVerdict(r: CungPhiResult, dir: Int): String {
        val star = r.starByDirection[dir]
        val kind = if (star < 4) "Hướng tốt" else "Hướng xấu"
        return "$kind (${STAR_NAME[star]}): ${STAR_MEANING[star]}"
    }

    /** Gợi ý ngắn cho nhà ở, giường, bếp, bàn làm việc. */
    fun adviceRows(r: CungPhiResult): List<Pair<String, String>> {
        val sk = DIRECTION_NAME[dirOfStar(r, 0)]
        val ty = DIRECTION_NAME[dirOfStar(r, 1)]
        val dn = DIRECTION_NAME[dirOfStar(r, 2)]
        val pv = DIRECTION_NAME[dirOfStar(r, 3)]
        val tm = DIRECTION_NAME[dirOfStar(r, 7)]
        val nq = DIRECTION_NAME[dirOfStar(r, 5)]
        return listOf(
            "Cửa chính, hướng nhà" to "Ưu tiên hướng $sk (Sinh Khí), kế đến $ty, $dn.",
            "Hướng đầu giường" to "Nên đặt đầu giường về $dn hoặc $pv để ngủ yên, về $ty để giữ sức khỏe.",
            "Bàn làm việc" to "Ngồi quay mặt về $sk để thuận công việc, tài lộc.",
            "Bếp" to "Cửa bếp nên quay về hướng tốt, lưng bếp hướng xấu như $nq hoặc $tm.",
            "Nên tránh" to "Hướng ${tm} (Tuyệt Mệnh) và ${nq} (Ngũ Quỷ) cho cửa chính, giường, bếp."
        )
    }

    /** Dùng cho thẻ ảnh: các dòng tóm tắt. */
    fun summaryRows(r: CungPhiResult): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows += "Cung phi" to "${r.trigramName} (${r.elementName}), thuộc ${r.groupName}"
        rows += "Hướng tốt" to (0 until 4).joinToString(" • ") { starLine(r, it) }
        rows += "Hướng xấu" to (4 until 8).joinToString(" • ") { starLine(r, it) }
        rows += "Gợi ý" to "Cửa chính và bàn làm việc ưu tiên hướng ${DIRECTION_NAME[dirOfStar(r, 0)]} (Sinh Khí). " +
            "Tránh hướng ${DIRECTION_NAME[dirOfStar(r, 7)]} (Tuyệt Mệnh) cho cửa chính, giường, bếp."
        return rows
    }

    /** Màu hợp (bản mệnh và hành sinh ra mình) và màu nên hạn chế (hành khắc mình) theo hành của cung. */
    fun colorAdvice(r: CungPhiResult): Pair<String, String> = when (r.elementName) {
        "Kim" -> "Trắng, xám, ghi, ánh kim; thêm vàng, nâu" to "Đỏ, hồng, cam, tím"
        "Mộc" -> "Xanh lá; thêm xanh dương, đen" to "Trắng, xám, ánh kim"
        "Thủy" -> "Xanh dương, đen; thêm trắng, xám" to "Vàng, nâu"
        "Hỏa" -> "Đỏ, hồng, cam, tím; thêm xanh lá" to "Xanh dương, đen"
        else -> "Vàng, nâu; thêm đỏ, hồng, cam, tím" to "Xanh lá"
    }

    /** Các hướng tốt cho cả hai người, sắp theo độ tốt (Sinh Khí cao nhất). Khác nhóm Đông/Tây thì rỗng. */
    fun sharedGoodDirections(a: CungPhiResult, b: CungPhiResult): List<Int> =
        (0 until 8).filter { a.starByDirection[it] < 4 && b.starByDirection[it] < 4 }
            .sortedBy { a.starByDirection[it] + b.starByDirection[it] }

    /** Các dòng kết quả hợp hướng cho hai người: (tiêu đề, nội dung). */
    fun compatibilityRows(a: CungPhiResult, b: CungPhiResult): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows += "Cung của hai người" to
            "${a.trigramName} (${a.groupName}) và ${b.trigramName} (${b.groupName})"
        rows += "Đánh giá" to compatibilityText(a, b)
        val shared = sharedGoodDirections(a, b)
        if (shared.isNotEmpty()) {
            val best = DIRECTION_NAME[shared.first()]
            rows += "Hướng tốt chung" to shared.joinToString(", ") { DIRECTION_NAME[it] } +
                ". Nên ưu tiên hướng $best cho cửa chính, phòng khách và bếp chung."
        } else {
            rows += "Hướng tốt chung" to "Không có hướng nào tốt cho cả hai. " +
                "Cửa chính nên theo người chủ gia đình (${DIRECTION_NAME[dirOfStar(a, 0)]} nếu theo người thứ nhất, " +
                "${DIRECTION_NAME[dirOfStar(b, 0)]} nếu theo người thứ hai); " +
                "phòng ngủ và bàn làm việc mỗi người dùng hướng hợp mệnh của mình."
        }
        return rows
    }

    /** Hai người cùng nhóm Đông hoặc cùng nhóm Tây thì hợp hướng nhà chung. */
    fun compatibilityText(a: CungPhiResult, b: CungPhiResult): String =
        if (a.eastGroup == b.eastGroup) {
            "Cùng ${a.groupName}: chung hướng nhà, giường, bếp đều thuận cho cả hai."
        } else {
            "Khác nhóm (${a.groupName} và ${b.groupName}): nên chọn hướng tốt cho người chủ gia đình, " +
                "các phòng riêng thì mỗi người dùng hướng hợp mệnh của mình."
        }
}
