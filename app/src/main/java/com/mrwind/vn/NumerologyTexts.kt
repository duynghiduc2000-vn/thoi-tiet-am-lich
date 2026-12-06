package com.mrwind.vn

/** Lời diễn giải Thần số học. Nội dung mang tính tham khảo, giải trí. */
object NumerologyTexts {

    class Info(
        val title: String,
        val summary: String,
        val strengths: String,
        val challenges: String,
        val talent: String,
        val soul: String,
        val persona: String
    )

    private val INFO: Map<Int, Info> = mapOf(
        1 to Info(
            "Người tiên phong",
            "Độc lập, thích dẫn đầu và tự mở đường cho mình. Bạn có sức mạnh ý chí và dám bắt đầu những điều mới.",
            "Quyết đoán, tự tin, sáng tạo, dám chịu trách nhiệm.",
            "Dễ cứng đầu, nóng vội hoặc ngại nhờ người khác giúp.",
            "Bạn hợp với vai trò dẫn dắt, khởi nghiệp, những việc cần người dám đi trước.",
            "Sâu thẳm, bạn muốn được tự chủ và khẳng định dấu ấn riêng.",
            "Người ngoài thấy bạn mạnh mẽ, tự tin và có chính kiến."
        ),
        2 to Info(
            "Người hòa giải",
            "Nhạy cảm, khéo léo và coi trọng sự hòa hợp. Bạn giỏi lắng nghe và kết nối mọi người.",
            "Tinh tế, biết hợp tác, kiên nhẫn, có trực giác tốt.",
            "Dễ lệ thuộc ý kiến người khác, hay nhạy cảm và ngại xung đột.",
            "Bạn hợp với công việc cần hợp tác, hỗ trợ, tư vấn và chăm sóc người khác.",
            "Sâu thẳm, bạn khao khát sự gần gũi, yên bình và được thấu hiểu.",
            "Người ngoài thấy bạn dịu dàng, dễ gần và đáng tin."
        ),
        3 to Info(
            "Người truyền cảm hứng",
            "Vui vẻ, giàu trí tưởng tượng và có khiếu giao tiếp. Bạn mang năng lượng tích cực đến cho người xung quanh.",
            "Sáng tạo, hài hước, lạc quan, diễn đạt tốt.",
            "Dễ phân tán, thiếu kiên trì hoặc né tránh chuyện nghiêm túc.",
            "Bạn hợp với viết lách, nghệ thuật, truyền thông, giảng dạy và những việc cần sáng tạo.",
            "Sâu thẳm, bạn muốn được bày tỏ bản thân và sống vui vẻ, tự do.",
            "Người ngoài thấy bạn duyên dáng, cuốn hút và dễ khiến người khác mỉm cười."
        ),
        4 to Info(
            "Người xây nền",
            "Thực tế, kỷ luật và đáng tin cậy. Bạn thích làm từng bước chắc chắn và có hệ thống.",
            "Chăm chỉ, ngăn nắp, kiên trì, có trách nhiệm.",
            "Dễ cứng nhắc, ngại thay đổi hoặc quá khắt khe với bản thân.",
            "Bạn hợp với công việc cần quy trình, kỹ thuật, quản lý, tài chính và xây dựng nền tảng.",
            "Sâu thẳm, bạn khao khát sự ổn định, an toàn và trật tự.",
            "Người ngoài thấy bạn chững chạc, nghiêm túc và đáng nương tựa."
        ),
        5 to Info(
            "Người tự do",
            "Ham trải nghiệm, linh hoạt và thích sự thay đổi. Bạn thích khám phá và thích nghi nhanh.",
            "Nhanh nhẹn, đa tài, dám thử, giao tiếp tốt.",
            "Dễ chán, thiếu ổn định hoặc bốc đồng.",
            "Bạn hợp với công việc cần di chuyển, giao tiếp, kinh doanh và nhiều thử thách mới.",
            "Sâu thẳm, bạn khao khát tự do, trải nghiệm và không bị ràng buộc.",
            "Người ngoài thấy bạn năng động, thú vị và khó đoán."
        ),
        6 to Info(
            "Người chăm sóc",
            "Yêu thương, trách nhiệm và coi trọng gia đình. Bạn luôn muốn nâng đỡ và làm cho mọi thứ tốt đẹp hơn.",
            "Ấm áp, tận tâm, công bằng, có óc thẩm mỹ.",
            "Dễ ôm đồm việc của người khác, cầu toàn hoặc hay lo lắng.",
            "Bạn hợp với giáo dục, y tế, chăm sóc, thiết kế và những việc cần sự tận tâm.",
            "Sâu thẳm, bạn khao khát một tổ ấm hạnh phúc và được yêu thương.",
            "Người ngoài thấy bạn đáng tin, ân cần và luôn sẵn lòng giúp đỡ."
        ),
        7 to Info(
            "Người tìm kiếm chân lý",
            "Thích suy ngẫm, phân tích và tìm hiểu điều sâu xa. Bạn cần thời gian riêng để nạp lại năng lượng.",
            "Sâu sắc, tinh tế, ham học hỏi, trực giác tốt.",
            "Dễ khép kín, đa nghi hoặc khó chia sẻ cảm xúc.",
            "Bạn hợp với nghiên cứu, phân tích, công nghệ, tâm lý và những việc cần chuyên môn sâu.",
            "Sâu thẳm, bạn khao khát hiểu bản chất của mọi việc và sự bình yên nội tâm.",
            "Người ngoài thấy bạn điềm tĩnh, bí ẩn và thông minh."
        ),
        8 to Info(
            "Người kiến tạo thành tựu",
            "Có tham vọng, tầm nhìn và khả năng quản lý. Bạn quan tâm đến thành công, tiền bạc và quyền ảnh hưởng.",
            "Quyết liệt, tổ chức tốt, nhạy bén kinh doanh, bền bỉ.",
            "Dễ quá coi trọng vật chất, thích kiểm soát hoặc làm việc quá sức.",
            "Bạn hợp với quản lý, kinh doanh, tài chính và những vai trò cần tầm nhìn lớn.",
            "Sâu thẳm, bạn muốn đạt thành tựu và được công nhận.",
            "Người ngoài thấy bạn có uy, tự tin và đầy năng lực."
        ),
        9 to Info(
            "Người nhân văn",
            "Rộng lượng, giàu lòng trắc ẩn và nhìn xa. Bạn muốn đóng góp điều gì đó có ý nghĩa cho cộng đồng.",
            "Độ lượng, sáng tạo, có lý tưởng, biết cho đi.",
            "Dễ hy sinh quá mức, khó buông quá khứ hoặc thất vọng khi kỳ vọng cao.",
            "Bạn hợp với công việc thiện nguyện, giáo dục, nghệ thuật, tư vấn và những việc vì cộng đồng.",
            "Sâu thẳm, bạn khao khát sống có ý nghĩa và giúp đời tốt đẹp hơn.",
            "Người ngoài thấy bạn rộng lượng, cuốn hút và có chiều sâu."
        ),
        11 to Info(
            "Bậc thầy trực giác",
            "Số bậc thầy với trực giác mạnh và khả năng truyền cảm hứng. Bạn nhạy cảm với năng lượng xung quanh.",
            "Trực giác sắc, giàu cảm hứng, có lý tưởng cao.",
            "Dễ căng thẳng thần kinh, lo âu hoặc kỳ vọng quá cao vào bản thân.",
            "Bạn hợp với vai trò truyền cảm hứng, cố vấn, nghệ thuật và những việc cần sự tinh tế.",
            "Sâu thẳm, bạn khao khát một ý nghĩa tinh thần và sự kết nối sâu sắc.",
            "Người ngoài thấy bạn đặc biệt, nhạy cảm và có sức hút khó giải thích."
        ),
        22 to Info(
            "Bậc thầy kiến tạo",
            "Số bậc thầy kết hợp tầm nhìn lớn với khả năng biến ý tưởng thành hiện thực. Bạn có thể làm nên việc lớn.",
            "Tầm nhìn xa, thực tế, tổ chức giỏi, bền bỉ.",
            "Dễ chịu áp lực lớn, tự đòi hỏi quá cao hoặc ôm trách nhiệm nặng.",
            "Bạn hợp với những dự án lớn, xây dựng tổ chức, quản lý và đóng góp lâu dài.",
            "Sâu thẳm, bạn khao khát tạo nên một di sản có ích cho nhiều người.",
            "Người ngoài thấy bạn đáng tin, vững vàng và có năng lực lớn."
        ),
        33 to Info(
            "Bậc thầy yêu thương",
            "Số bậc thầy của sự yêu thương và phụng sự. Bạn có khả năng chữa lành và nâng đỡ người khác.",
            "Giàu lòng nhân ái, tận tụy, ấm áp, truyền cảm hứng.",
            "Dễ kiệt sức vì lo cho người khác hoặc quên chăm sóc bản thân.",
            "Bạn hợp với chăm sóc, giáo dục, trị liệu và những việc phục vụ cộng đồng.",
            "Sâu thẳm, bạn khao khát yêu thương không điều kiện và giúp đỡ mọi người.",
            "Người ngoài thấy bạn dịu dàng, bao dung và đầy sức an ủi."
        )
    )

    fun info(n: Int): Info = INFO[n] ?: INFO.getValue(NumerologyEngine.reduce(n, false).coerceIn(1, 9))

    fun isMaster(n: Int) = n == 11 || n == 22 || n == 33

    private val YEAR_THEME = mapOf(
        1 to "Năm khởi đầu: hợp để bắt đầu việc mới, đặt mục tiêu và chủ động hành động.",
        2 to "Năm kiên nhẫn: hợp để hợp tác, vun đắp các mối quan hệ và chờ thời điểm chín muồi.",
        3 to "Năm sáng tạo: hợp để giao lưu, thể hiện bản thân và mở rộng các mối quan hệ.",
        4 to "Năm xây nền: hợp để làm việc chăm chỉ, sắp xếp lại tài chính và củng cố nền tảng.",
        5 to "Năm thay đổi: nhiều cơ hội mới, hợp để đi xa, thử cái mới nhưng nên tránh bốc đồng.",
        6 to "Năm gia đình: hợp để chăm lo gia đình, các mối quan hệ và những trách nhiệm thân thiết.",
        7 to "Năm chiêm nghiệm: hợp để học hỏi, nghỉ ngơi, nhìn lại và chăm sóc đời sống nội tâm.",
        8 to "Năm thành quả: hợp để đẩy mạnh sự nghiệp, tài chính và gặt hái những gì đã gieo.",
        9 to "Năm khép lại: hợp để buông bỏ cái cũ, hoàn thành việc dang dở và chuẩn bị chu kỳ mới."
    )

    fun yearTheme(n: Int): String = YEAR_THEME[n.coerceIn(1, 9)] ?: ""

    private val SHORT_THEME = mapOf(
        1 to "khởi đầu và chủ động", 2 to "hợp tác và kiên nhẫn", 3 to "giao tiếp và sáng tạo",
        4 to "làm việc chắc chắn", 5 to "thay đổi và linh hoạt", 6 to "chăm sóc và trách nhiệm",
        7 to "chiêm nghiệm và học hỏi", 8 to "thành quả và tài chính", 9 to "hoàn thành và buông bỏ"
    )

    fun shortTheme(n: Int): String = SHORT_THEME[n.coerceIn(1, 9)] ?: ""

    fun challengeLine(n: Int): String = when (n) {
        0 -> "Không có thách thức nổi bật, bạn cần tự chọn hướng đi của mình."
        1 -> "Học cách tự tin và độc lập, không để người khác quyết định thay mình."
        2 -> "Học cách bớt nhạy cảm và tự tin vào cảm nhận của chính mình."
        3 -> "Học cách bày tỏ suy nghĩ và tập trung vào việc đang làm."
        4 -> "Học cách kiên nhẫn, có kỷ luật và làm việc đều đặn."
        5 -> "Học cách dùng sự tự do một cách có trách nhiệm và biết dừng đúng lúc."
        6 -> "Học cách giúp người khác mà không ôm hết trách nhiệm vào mình."
        7 -> "Học cách tin người và chia sẻ cảm xúc thay vì tự thu mình."
        else -> "Học cách cân bằng giữa công việc, tiền bạc và các giá trị tinh thần."
    }

    fun pinnacleLine(n: Int): String = when (n) {
        1 -> "Giai đoạn bứt phá, tự lập và khẳng định bản thân."
        2 -> "Giai đoạn hợp tác, xây dựng các mối quan hệ gắn bó."
        3 -> "Giai đoạn sáng tạo, giao tiếp và thể hiện bản thân."
        4 -> "Giai đoạn xây nền tảng, làm việc chắc chắn và có kỷ luật."
        5 -> "Giai đoạn thay đổi, mở rộng trải nghiệm và tự do."
        6 -> "Giai đoạn gia đình, trách nhiệm và chăm sóc người thân."
        7 -> "Giai đoạn học hỏi, chiêm nghiệm và phát triển chuyên môn."
        8 -> "Giai đoạn thành tựu, quyền lực và tài chính."
        9 -> "Giai đoạn cống hiến, độ lượng và hoàn thiện bản thân."
        11 -> "Giai đoạn trực giác nở rộ, dễ truyền cảm hứng cho người khác."
        22 -> "Giai đoạn kiến tạo những điều lớn lao và bền vững."
        33 -> "Giai đoạn yêu thương, nâng đỡ và phụng sự."
        else -> ""
    }

    fun missingLine(n: Int): String = when (n) {
        1 -> "Số 1: cần rèn tính tự tin và độc lập."
        2 -> "Số 2: cần rèn sự nhạy cảm và biết hợp tác."
        3 -> "Số 3: cần rèn khả năng bày tỏ và sáng tạo."
        4 -> "Số 4: cần rèn kỷ luật và tính ngăn nắp."
        5 -> "Số 5: cần rèn sự linh hoạt, dám trải nghiệm."
        6 -> "Số 6: cần rèn trách nhiệm và sự quan tâm người thân."
        7 -> "Số 7: cần rèn tư duy sâu và niềm tin."
        8 -> "Số 8: cần rèn tư duy quản lý, tiền bạc."
        else -> "Số 9: cần rèn lòng độ lượng và tầm nhìn rộng."
    }

    const val DISCLAIMER =
        "Thần số học (hệ Pythagoras) mang tính tham khảo và giải trí, không thay thế lời khuyên chuyên môn."
}
