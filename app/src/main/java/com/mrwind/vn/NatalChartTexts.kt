package com.mrwind.vn

/** Nội dung luận giải bản đồ sao (tiếng Việt). Mang tính tham khảo, giải trí. */
object NatalTexts {

    const val DISCLAIMER =
        "Chiêm tinh mang tính tham khảo và giải trí, không thay thế lời khuyên chuyên môn. " +
            "Cung Mọc và các nhà phụ thuộc rất nhiều vào giờ sinh chính xác."

    val ELEMENT_NAMES = listOf("Lửa", "Đất", "Khí", "Nước")
    val MODALITY_NAMES = listOf("Tiên phong", "Kiên định", "Biến đổi")

    private val ELEMENT_TEXT = listOf(
        "Lửa trội: bạn nhiều nhiệt huyết, thích hành động và truyền cảm hứng.",
        "Đất trội: bạn thực tế, đáng tin và coi trọng sự ổn định, kết quả cụ thể.",
        "Khí trội: bạn thiên về tư duy, giao tiếp và kết nối ý tưởng.",
        "Nước trội: bạn giàu cảm xúc, trực giác và sự đồng cảm."
    )

    private val MODALITY_TEXT = listOf(
        "Tính Tiên phong trội: bạn giỏi khởi đầu và dẫn dắt việc mới.",
        "Tính Kiên định trội: bạn bền bỉ, trung thành nhưng đôi khi khó thay đổi.",
        "Tính Biến đổi trội: bạn linh hoạt, thích nghi nhanh nhưng dễ phân tán."
    )

    private val PLANET_ROLE = mapOf(
        NatalPlanet.SUN to "bản ngã, ý chí và cách bạn tỏa sáng",
        NatalPlanet.MOON to "cảm xúc, nhu cầu an toàn và thói quen nội tâm",
        NatalPlanet.MERCURY to "tư duy, lời nói và cách bạn học hỏi",
        NatalPlanet.VENUS to "tình cảm, thẩm mỹ và cách bạn yêu – được yêu",
        NatalPlanet.MARS to "năng lượng hành động, ham muốn và cách bạn tranh đấu",
        NatalPlanet.JUPITER to "sự phát triển, may mắn và niềm tin",
        NatalPlanet.SATURN to "kỷ luật, trách nhiệm và những bài học dài hạn",
        NatalPlanet.URANUS to "sự khác biệt, đổi mới và khao khát tự do",
        NatalPlanet.NEPTUNE to "trực giác, mơ mộng và sự nhạy cảm tinh thần",
        NatalPlanet.PLUTO to "sự chuyển hóa sâu sắc, quyền lực và tái sinh",
        NatalPlanet.NODE to "định hướng phát triển và bài học của linh hồn"
    )

    /** Từ khóa ngắn dùng ghép câu cho góc chiếu. */
    private val PLANET_KEY = mapOf(
        NatalPlanet.SUN to "bản ngã",
        NatalPlanet.MOON to "cảm xúc",
        NatalPlanet.MERCURY to "tư duy",
        NatalPlanet.VENUS to "tình cảm",
        NatalPlanet.MARS to "hành động",
        NatalPlanet.JUPITER to "may mắn và niềm tin",
        NatalPlanet.SATURN to "kỷ luật",
        NatalPlanet.URANUS to "khao khát tự do",
        NatalPlanet.NEPTUNE to "trực giác",
        NatalPlanet.PLUTO to "sự chuyển hóa",
        NatalPlanet.NODE to "định hướng"
    )

    /** Cách mỗi cung thể hiện năng lượng của hành tinh đứng trong nó. */
    private val SIGN_STYLE = listOf(
        "trực diện, nhanh nhẹn và thích dẫn đầu",
        "chậm rãi, bền bỉ, coi trọng sự ổn định và cảm giác thực",
        "linh hoạt, tò mò và thích trao đổi",
        "nhạy cảm, bao bọc và gắn bó với gia đình",
        "tự tin, hào phóng và muốn được ghi nhận",
        "tỉ mỉ, thực tế, chú trọng chi tiết và sự hữu ích",
        "hài hòa, khéo léo, coi trọng công bằng và các mối quan hệ",
        "sâu sắc, mãnh liệt và kín đáo",
        "phóng khoáng, lạc quan và khao khát khám phá",
        "nghiêm túc, kỷ luật và hướng tới thành tựu",
        "độc lập, sáng tạo và nghĩ khác số đông",
        "mơ mộng, giàu lòng trắc ẩn và rất nhạy cảm"
    )

    private val HOUSE_THEME = listOf(
        "bản thân, ngoại hình và cách bạn bước vào đời",
        "tiền bạc, tài sản và giá trị cá nhân",
        "giao tiếp, học tập và anh chị em",
        "gia đình, nhà cửa và gốc rễ",
        "tình yêu, sáng tạo, con cái và niềm vui",
        "công việc hằng ngày, sức khỏe và thói quen",
        "hôn nhân, đối tác và các mối quan hệ thân thiết",
        "sự chuyển hóa, tài chính chung và những điều sâu kín",
        "học vấn cao, du lịch và triết lý sống",
        "sự nghiệp, danh tiếng và vị trí trong xã hội",
        "bạn bè, cộng đồng và ước vọng",
        "vô thức, sự tĩnh lặng, tâm linh và những điều ẩn giấu"
    )

    fun houseTheme(house: Int): String = HOUSE_THEME[(house - 1).coerceIn(0, 11)]

    private val SUN_IN_SIGN = listOf(
        "Bạn mang năng lượng tiên phong: thẳng thắn, dũng cảm và thích bắt đầu việc mới. Điều cần học là kiên nhẫn và nhìn tới hậu quả.",
        "Bạn vững vàng, kiên trì và trân trọng những điều bền lâu. Khi đã quyết, bạn rất khó lay chuyển; hãy cẩn thận với sự cố chấp.",
        "Bạn nhanh trí, tò mò và giao tiếp khéo. Sức mạnh của bạn là sự linh hoạt; thử thách là giữ tập trung đến cùng.",
        "Bạn nhạy cảm, giàu tình thương và gắn bó với gia đình. Bạn mạnh nhất khi thấy an toàn; đừng để cảm xúc nhất thời dẫn dắt.",
        "Bạn tự tin, hào phóng và có sức hút tự nhiên. Bạn cần được ghi nhận; hãy giữ lòng khiêm tốn để sự tỏa sáng luôn được yêu mến.",
        "Bạn cẩn thận, thực tế và muốn làm mọi thứ cho đúng. Hãy bớt khắt khe với bản thân và người khác.",
        "Bạn hòa nhã, có óc thẩm mỹ và coi trọng công bằng. Khó khăn lớn nhất là phân vân; hãy học cách quyết định.",
        "Bạn sâu sắc, mạnh mẽ và có trực giác nhạy bén. Yêu hay ghét bạn đều hết mình; hãy học cách buông và tin tưởng.",
        "Bạn lạc quan, yêu tự do và khao khát khám phá. Hãy chú ý đến lời nói quá thẳng và việc giữ cam kết.",
        "Bạn nghiêm túc, kỷ luật và có tham vọng bền bỉ. Hãy cho phép mình nghỉ ngơi và đón nhận niềm vui.",
        "Bạn độc lập, sáng tạo và nghĩ khác số đông. Hãy kết nối nhiều hơn với cảm xúc của những người thân.",
        "Bạn giàu trực giác, thương người và nhiều mơ mộng. Hãy giữ ranh giới rõ ràng để không bị cảm xúc người khác cuốn đi."
    )

    private val MOON_IN_SIGN = listOf(
        "Cảm xúc đến nhanh và bộc phát; bạn cần hành động và sự độc lập để thấy an toàn.",
        "Bạn tìm sự bình yên ở những điều quen thuộc: bữa ăn ngon, nhà ấm và nhịp sống ổn định.",
        "Bạn xử lý cảm xúc bằng cách nói ra và tìm hiểu; thay đổi liên tục giúp bạn đỡ chán.",
        "Rất nhạy cảm và gắn bó; bạn cần một mái ấm và những người thân tin cậy để thấy yên lòng.",
        "Bạn cần được yêu thương, khen ngợi và quan tâm; trái tim rộng lượng nhưng lòng tự trọng dễ tổn thương.",
        "Bạn tự trấn an bằng việc sắp xếp và làm điều hữu ích; hay lo xa và tự phê bình.",
        "Bạn cần sự hài hòa và có người đồng hành; xung đột làm bạn mất cân bằng.",
        "Cảm xúc sâu, mạnh và kín đáo; bạn cần sự chân thật tuyệt đối để mở lòng.",
        "Bạn cần tự do, không gian và niềm tin; cảm xúc thường tìm lối thoát qua lạc quan và những chuyến đi.",
        "Bạn kiểm soát cảm xúc chặt chẽ và trưởng thành sớm; hãy cho phép mình được yếu mềm.",
        "Bạn giữ khoảng cách cảm xúc để thấy thoải mái; cần không gian riêng và những ý tưởng mới.",
        "Rất nhạy, dễ đồng cảm và thấm cảm xúc xung quanh; cần thời gian một mình để nạp lại năng lượng."
    )

    private val ASC_IN_SIGN = listOf(
        "Bạn gây ấn tượng năng động, thẳng thắn và đầy nhiệt huyết.",
        "Bạn toát lên vẻ điềm tĩnh, đáng tin và có phong thái nhẹ nhàng.",
        "Bạn lanh lợi, hoạt bát, dễ bắt chuyện và luôn tò mò.",
        "Bạn gần gũi, dịu dàng nhưng thận trọng khi mới gặp.",
        "Bạn nổi bật, ấm áp và có phong thái tự tin.",
        "Bạn gọn gàng, khiêm tốn và cẩn thận trong cách ứng xử.",
        "Bạn duyên dáng, lịch thiệp và dễ tạo thiện cảm.",
        "Bạn có sức hút bí ẩn, ánh nhìn sâu và thường kín đáo.",
        "Bạn cởi mở, lạc quan và thích những câu chuyện lớn lao.",
        "Bạn nghiêm trang, chững chạc và đáng tin cậy ngay từ đầu.",
        "Bạn khác biệt, thân thiện nhưng hơi giữ khoảng cách.",
        "Bạn dịu dàng, mơ màng và dễ khiến người khác muốn che chở."
    )

    fun sunInSign(sign: Int): String = SUN_IN_SIGN[sign.coerceIn(0, 11)]
    fun moonInSign(sign: Int): String = MOON_IN_SIGN[sign.coerceIn(0, 11)]
    fun ascInSign(sign: Int): String = ASC_IN_SIGN[sign.coerceIn(0, 11)]

    /** Hành tinh đứng trong cung (Mặt Trời / Mặt Trăng có lời riêng, còn lại ghép từ vai trò + phong cách cung). */
    fun planetInSign(planet: NatalPlanet, sign: Int): String {
        return when (planet) {
            NatalPlanet.SUN -> sunInSign(sign)
            NatalPlanet.MOON -> moonInSign(sign)
            else -> {
                val role = PLANET_ROLE.getValue(planet)
                "Về $role, bạn thể hiện theo kiểu ${SIGN_STYLE[sign.coerceIn(0, 11)]}."
            }
        }
    }

    fun planetInHouse(planet: NatalPlanet, house: Int): String {
        val role = PLANET_KEY.getValue(planet)
        return "Năng lượng $role của bạn được dồn nhiều vào lĩnh vực: ${houseTheme(house)}."
    }

    fun retrogradeNote(): String =
        "Nghịch hành (℞): năng lượng này hướng nội nhiều hơn, bạn xử lý chậm và sâu hơn."

    fun aspectText(a: NatalPlanet, b: NatalPlanet, type: NatalAspectType): String {
        val ka = PLANET_KEY.getValue(a)
        val kb = PLANET_KEY.getValue(b)
        return when (type) {
            NatalAspectType.CONJUNCTION -> "$ka và $kb hòa làm một, rất mạnh và khó tách rời."
            NatalAspectType.SEXTILE -> "$ka và $kb hỗ trợ nhau nhẹ nhàng; cơ hội đến nếu bạn chủ động."
            NatalAspectType.SQUARE -> "$ka và $kb căng thẳng với nhau, buộc bạn nỗ lực và trưởng thành."
            NatalAspectType.TRINE -> "$ka và $kb thuận lợi cho nhau, là tài năng tự nhiên dễ phát huy."
            NatalAspectType.OPPOSITION -> "$ka và $kb giằng co hai đầu, cần học cách cân bằng."
        }
    }

    fun elementText(counts: IntArray): String {
        val top = counts.indices.maxByOrNull { counts[it] } ?: 0
        return ELEMENT_TEXT[top]
    }

    fun modalityText(counts: IntArray): String {
        val top = counts.indices.maxByOrNull { counts[it] } ?: 0
        return MODALITY_TEXT[top]
    }
}
