package com.mrwind.vn

import java.util.Calendar
import kotlin.random.Random

/**
 * Đổi quán, đổi món cho widget Đi cày. Mỗi ngày bốc một quán ăn sáng và một quán ăn trưa,
 * cả bữa giữ nguyên. Sáng ngày nghỉ vừa ngủ dậy thì trên bàn chỉ có cốc cà phê.
 */
internal object DiCayQuan {

    private class Sang(val bien: String, val mon: String, val mai: String, val tuong: String, val co: String = "12.0")
    private class Trua(val bien: String, val mon: String, val mai: String, val tuong: String, val menu: List<String>)

    private val SANG = listOf(
        Sang("PHỞ BÒ", "pho", "#2F7A5A", "#F7E3B5"),
        Sang("BÚN BÒ HUẾ", "bunbo", "#B8322A", "#FBE0C4", "11.0"),
        Sang("BÁNH MÌ", "banhmi", "#D9822B", "#FFF0CC"),
        Sang("XÔI GÀ", "xoi", "#7A5A9A", "#EFE3F5")
    )

    private val TRUA = listOf(
        Trua("CƠM TẤM", "com", "#C9302C", "#F3D9A4", listOf("SƯỜN", "BÌ CHẢ", "TRÀ ĐÁ")),
        Trua("BÚN CHẢ", "buncha", "#2F7A5A", "#E8F0D0", listOf("BÚN CHẢ", "NEM RÁN", "TRÀ ĐÁ")),
        Trua("BÚN ĐẬU", "bundau", "#7A5A9A", "#F3E2C8", listOf("BÚN ĐẬU", "CHẢ CỐM", "TRÀ TẮC")),
        Trua("MÌ QUẢNG", "miquang", "#2B6CA3", "#FBE8B8", listOf("MÌ GÀ", "MÌ TÔM", "TRÀ ĐÁ"))
    )

    // Vị trí các nét mái hiên của quán trưa (để chỉ đổi màu mái, không đụng màu áo)
    private val MAI_TRUA = Regex("^#C9302C\\|0\\|M (76|102|128|154|180|206|232|258|284) (68|79) .*")

    private fun <T> boc(list: List<T>, day: Calendar, salt: Int): T {
        val key = day.get(Calendar.YEAR) * 1000L + day.get(Calendar.DAY_OF_YEAR)
        return list[Random(key * 31L + salt).nextInt(list.size)]
    }

    /** Trả về bộ nét vẽ đã đổi theo ngày; bộ gốc giữ nguyên. */
    fun thay(goc: Map<String, List<String>>, day: Calendar, g: String): Map<String, List<String>> {
        val map = HashMap(goc)
        if (DiCayDip.isDayOff(day)) map["day_$g"] = chiCaPhe(goc["day_$g"].orEmpty())
        map["ansang_$g"] = anSang(goc["ansang_$g"].orEmpty(), boc(SANG, day, 11))
        map["com_$g"] = anTrua(goc["com_$g"].orEmpty(), boc(TRUA, day, 12))
        map["cafe_$g"] = themGhe(goc["cafe_$g"].orEmpty())
        return map
    }

    /** Thêm ghế cho quán cà phê; ghế bên phải chỉ hiện cùng vợ / chồng. */
    private fun themGhe(rows: List<String>): List<String> {
        val out = ArrayList<String>()
        for (row in rows) {
            // Ghế vẽ trước người để người ngồi đè lên ghế
            if (row.startsWith("#E3A67F|0|M 132 100")) out.addAll(ghe(111f, 117f, 146f))
            if (row.startsWith("#E3A67F|0|M 230 100")) out.addAll(ghe(251f, 245f, 216f))
            out.add(row)
        }
        return out
    }

    /** [ngoai], [trong]: hai mép lưng ghế; [truoc]: mép trước của mặt ghế. */
    private fun ghe(ngoai: Float, trong: Float, truoc: Float): List<String> {
        val huong = if (truoc > ngoai) 1f else -1f
        fun khoi(a: Float, t: Float, b: Float, d: Float, mau: String) = o(minOf(a, b), t, maxOf(a, b), d, mau)
        return listOf(
            khoi(ngoai, 111f, trong, 157f, "#8A5A3C"),
            khoi(ngoai - huong * 2f, 108f, trong + huong * 2f, 114f, "#A8714A"),
            khoi(truoc - huong * 5f, 142f, truoc - huong * 1f, 157f, "#6B4030"),
            khoi(ngoai, 137f, truoc, 143f, "#A8714A")
        )
    }

    /** Bỏ đĩa bánh trên bàn. */
    private fun chiCaPhe(rows: List<String>) = rows.filterNot {
        it.startsWith("#FFFFFF|0|M 327 126") || it.startsWith("#E0A052|0|M 325 123")
    }

    private fun anSang(rows: List<String>, q: Sang): List<String> {
        val out = ArrayList<String>()
        val nuoc = q.mon == "pho" || q.mon == "bunbo"
        for (row in rows) {
            // Ba chỗ ngồi: x = vị trí bát của người lớn, bé và vợ / chồng
            val bat = listOf(108 to 120f, 152 to 164f, 194 to 206f)
                .firstOrNull { row.startsWith("#FFFFFF|0|M ${it.first} 123") }
            val nhan = listOf(132 to 120f, 176 to 164f, 218 to 206f)
                .firstOrNull { row.startsWith("#E0A052|0|M ${it.first} 123") }
            val khoiBat = listOf(117, 161, 203).any { row.startsWith("#FFFFFFBB|1.40|M $it 118") }
            val dua = listOf(126, 170, 212).any { row.startsWith("#6B4030|1.20|M $it 123") }
            val noi = row.startsWith("#8D95A3|0|M 235") ||
                listOf("244 106", "254 104", "264 106").any { row.startsWith("#FFFFFFBB|1.40|M $it") }
            when {
                row.startsWith("#F7E3B5|0|M 80 70") -> out.add(o(80f, 70f, 280f, 146f, q.tuong))
                row.startsWith("#2F7A5A|0|") -> out.add(row.replace("#2F7A5A", q.mai))
                row.startsWith("T|") && row.contains("|180.0|58.0|") ->
                    out.add("T|#C9302C|${q.co}|180.0|58.0|${q.bien}")
                // Bánh mì: tủ kính; xôi: thúng xôi; phở, bún giữ nồi nước dùng
                !nuoc && row.startsWith("#B9C0CA|0|M 242") -> out.addAll(if (q.mon == "banhmi") tuBanhMi() else thungXoi())
                !nuoc && noi -> {}
                !nuoc && bat != null -> out.add(bau(bat.second, 129f, 15f, 3.4f, "#FFFFFF"))
                !nuoc && nhan != null -> out.addAll(mon(q.mon, nhan.second))
                !nuoc && (khoiBat || dua) -> {}
                nuoc && nhan != null -> out.addAll(mon(q.mon, nhan.second))
                else -> out.add(row)
            }
        }
        return out
    }

    private fun anTrua(rows: List<String>, q: Trua): List<String> {
        // Hai đĩa cơm cũ, bỏ đi rồi bày món mới lên trên cùng (để tay không che món)
        val diaCu = listOf(
            "#FFFFFF|0|M 170 129", "#FFF8E8|0|M 143", "#C9702C|0|M 161 124", "#57A04C|0|M 151.5",
            "#FFFFFF|0|M 224 129", "#FFF8E8|0|M 197", "#C9702C|0|M 215 124", "#57A04C|0|M 205.5"
        )
        val out = ArrayList<String>()
        for (row in rows) {
            when {
                diaCu.any { row.startsWith(it) } -> {}
                row.startsWith("#A8432F|0|") -> out.add(row.replace("#A8432F", q.mai))
                MAI_TRUA.matches(row) -> out.add(row.replace("#C9302C", q.mai))
                row.startsWith("#F3D9A4|0|") -> out.add(row.replace("#F3D9A4", q.tuong))
                row.startsWith("T|") && row.contains("|180.0|53.0|") -> out.add("T|#FFE08A|11.5|180.0|53.0|${q.bien}")
                row.startsWith("T|") && row.contains("|111.0|101.0|") -> out.add("T|#FFF3D6|7.0|111.0|101.0|${q.menu[0]}")
                row.startsWith("T|") && row.contains("|111.0|111.0|") -> out.add("T|#FFF3D6|7.0|111.0|111.0|${q.menu[1]}")
                row.startsWith("T|") && row.contains("|111.0|120.0|") -> out.add("T|#FFE08A|7.0|111.0|120.0|${q.menu[2]}")
                else -> out.add(row)
            }
        }
        for (x in listOf(154f, 208f)) {
            out.add(bau(x, 129f, 15f, 3.4f, "#FFFFFF"))
            out.addAll(mon(q.mon, x))
        }
        return out
    }

    // ---------- Nét vẽ ----------
    private fun bau(x: Float, y: Float, rx: Float, ry: Float, mau: String): String {
        val kx = rx * .55f
        val ky = ry * .55f
        return "$mau|0|M ${x - rx} $y C ${x - rx} ${y - ky} ${x - kx} ${y - ry} $x ${y - ry} " +
            "C ${x + kx} ${y - ry} ${x + rx} ${y - ky} ${x + rx} $y " +
            "C ${x + rx} ${y + ky} ${x + kx} ${y + ry} $x ${y + ry} " +
            "C ${x - kx} ${y + ry} ${x - rx} ${y + ky} ${x - rx} $y Z|"
    }

    private fun o(l: Float, t: Float, r: Float, b: Float, mau: String) = "$mau|0|M $l $t L $r $t L $r $b L $l $b Z|"

    private fun mon(ten: String, x: Float): List<String> = when (ten) {
        "pho" -> listOf(
            bau(x, 123f, 12f, 2.5f, "#E0A052"), bau(x - 5, 122.4f, 4f, 1.4f, "#A8543C"),
            bau(x + 3, 122.6f, 4f, 1.2f, "#F4F0E0"), bau(x + 7, 123f, 1.6f, .9f, "#3E8E45"),
            bau(x - 1, 123.6f, 1.4f, .8f, "#3E8E45"))
        "bunbo" -> listOf(
            bau(x, 123f, 12f, 2.5f, "#D9481F"), bau(x - 5, 122f, 4f, 1.8f, "#8A3A2A"),
            bau(x + 3, 122f, 3f, 2f, "#E8B8A0"), bau(x + 7, 123f, 2f, 1f, "#3E8E45"),
            bau(x, 123.6f, 2f, .8f, "#FFD23C"))
        "banhmi" -> listOf(
            bau(x, 125f, 12f, 4.6f, "#D99A4A"),
            "#F2C47A|1.4|M ${x - 7} 123 L ${x - 4} 126 M ${x - 1} 122 L ${x + 2} 125 M ${x + 5} 123 L ${x + 8} 126|",
            "#3E8E45|1.2|M ${x - 9} 127.5 Q $x 129.5 ${x + 9} 127.5|")
        "xoi" -> listOf(
            bau(x, 126f, 10f, 4.5f, "#F5C63A"), bau(x - 3, 123.5f, 4f, 2f, "#C9853E"),
            bau(x + 3, 124f, 3.5f, 1.8f, "#E0A862"), bau(x + 1, 122.5f, 2f, 1f, "#3E8E45"),
            bau(x + 7, 127f, 2f, 1f, "#C8323C"))
        "com" -> listOf(
            bau(x - 4, 126f, 7f, 4f, "#FFF8E8"), o(x + 2, 123f, x + 12, 127f, "#A8532C"),
            bau(x + 6, 122f, 3f, 1.6f, "#FFD23C"), bau(x - 12, 128f, 2.4f, 1.3f, "#3E8E45"))
        "buncha" -> listOf(
            bau(x - 6, 126f, 7f, 3.5f, "#FFFFFF"), bau(x - 6, 125f, 5f, 2f, "#EDE6D6"),
            bau(x + 5, 125f, 3.5f, 2.4f, "#8A4A28"), bau(x + 9, 127f, 3f, 2f, "#A8602E"),
            bau(x + 2, 128f, 3f, 1.4f, "#3E8E45"))
        "bundau" -> listOf(
            bau(x, 128f, 14f, 3f, "#9DBB6A"), o(x - 11, 122f, x - 5, 127f, "#F2C14E"),
            o(x - 4, 123f, x + 2, 128f, "#E8B040"), bau(x + 7, 125f, 4f, 2.8f, "#F6F2E8"),
            bau(x + 13, 127f, 2.6f, 1.8f, "#7A5A8A"))
        else -> listOf( // mì Quảng
            bau(x, 127f, 11f, 3.4f, "#F2C230"), bau(x - 4, 125f, 3f, 1.6f, "#E8703A"),
            bau(x + 2, 124.5f, 3f, 1.5f, "#F6E0C0"), bau(x + 6, 126f, 3f, 1.4f, "#3E8E45"),
            bau(x - 1, 124f, 2f, 1f, "#C89A60"))
    }

    private fun tuBanhMi() = listOf(
        o(228f, 120f, 274f, 140f, "#C9E6F2"), o(228f, 116f, 274f, 121f, "#8A5A3C"),
        bau(238f, 131f, 9f, 3.6f, "#D99A4A"), bau(258f, 131f, 9f, 3.6f, "#D99A4A"),
        bau(249f, 126f, 9f, 3.6f, "#E8AE5C"))

    private fun thungXoi() = listOf(
        o(232f, 122f, 272f, 140f, "#B5773C"), bau(252f, 122f, 22f, 5f, "#8A5A3C"),
        bau(252f, 119f, 18f, 7f, "#3E8E45"), bau(252f, 117f, 14f, 5f, "#F5C63A"))
}
