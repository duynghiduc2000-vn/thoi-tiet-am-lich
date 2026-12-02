package com.mrwind.vn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/**
 * Dữ liệu Tarot: 22 lá Ẩn chính + 56 lá Ẩn phụ (78 lá). Không dùng ảnh, mặt bài được vẽ bằng Canvas (TarotArt.kt).
 * Mỗi lá có ý nghĩa xuôi / ngược và lời giải chung cho 3 chủ đề: tình cảm, tiền tài, công việc.
 * Chỉ mang tính giải trí.
 */
internal class TarotDual(val up: String, val rev: String) {
    fun pick(reversed: Boolean): String = if (reversed) rev else up
}

internal class TarotCard(
    val id: Int,
    /** 0 = Ẩn chính, 1 = Gậy, 2 = Cốc, 3 = Kiếm, 4 = Tiền */
    val suit: Int,
    /** Ẩn chính: 0..21. Ẩn phụ: 1..14 (Át..Mười, Thị Đồng, Hiệp Sĩ, Nữ Hoàng, Vua) */
    val rank: Int,
    val name: String,
    val enName: String,
    val keyword: TarotDual,
    val overview: TarotDual,
    val love: TarotDual,
    val money: TarotDual,
    val work: TarotDual,
    val advice: TarotDual
) {
    val isMajor: Boolean get() = suit == 0
}

internal data class TarotDraw(val cardId: Int, val reversed: Boolean)

internal data class TarotHistoryEntry(val dayKey: Int, val cardId: Int, val reversed: Boolean, val at: Long)

internal object TarotDeck {
    const val SIZE = 78
    const val REVERSED_CHANCE = 0.4f

    val cards: List<TarotCard> by lazy { buildMajors() + buildMinors() }

    fun card(id: Int): TarotCard = cards[id.coerceIn(0, SIZE - 1)]

    /** Rút theo ngày: cùng ngày + cùng máy luôn ra cùng một lá (dùng fxRand có sẵn). */
    fun drawForDay(dayKey: Int, salt: Int): TarotDraw {
        val seed = dayKey + salt
        val idx = (fxRand(seed, 11) * SIZE).toInt().coerceIn(0, SIZE - 1)
        val rev = fxRand(seed, 23) < REVERSED_CHANCE
        return TarotDraw(idx, rev)
    }

    fun todayKey(): Int {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    fun dayLabel(dayKey: Int, withYear: Boolean = true): String {
        val d = dayKey % 100
        val m = (dayKey / 100) % 100
        val y = dayKey / 10000
        return if (withYear) "%02d/%02d/%d".format(d, m, y) else "%02d/%02d".format(d, m)
    }

    fun toRoman(n: Int): String {
        if (n <= 0) return "0"
        val v = intArrayOf(10, 9, 5, 4, 1)
        val s = arrayOf("X", "IX", "V", "IV", "I")
        var x = n
        val sb = StringBuilder()
        for (i in v.indices) while (x >= v[i]) { sb.append(s[i]); x -= v[i] }
        return sb.toString()
    }

    // ------------------------------------------------------------------
    //  ẨN CHÍNH (22 lá) - viết tay đầy đủ
    // ------------------------------------------------------------------

    private fun m(
        id: Int, name: String, en: String, kwUp: String, kwRev: String,
        ovUp: String, ovRev: String, loveUp: String, loveRev: String,
        moneyUp: String, moneyRev: String, workUp: String, workRev: String,
        advUp: String, advRev: String
    ) = TarotCard(
        id, 0, id, name, en,
        TarotDual(kwUp, kwRev), TarotDual(ovUp, ovRev), TarotDual(loveUp, loveRev),
        TarotDual(moneyUp, moneyRev), TarotDual(workUp, workRev), TarotDual(advUp, advRev)
    )

    private fun buildMajors(): List<TarotCard> = listOf(
        m(0, "Người Khờ", "The Fool", "Khởi đầu, tự do", "Liều lĩnh, thiếu chuẩn bị",
            "Bạn đứng trước một khởi đầu mới đầy tự do và hứng khởi. Hãy tin vào bước đầu tiên.",
            "Có thể bạn đang hấp tấp hoặc thiếu chuẩn bị. Dừng lại kiểm tra trước khi nhảy.",
            "Cơ hội gặp gỡ mới hoặc làm mới mối quan hệ bằng sự chân thành và vui vẻ.",
            "Đừng lao vào cảm xúc quá nhanh, cần hiểu rõ đối phương hơn.",
            "Dám thử hướng kiếm tiền mới, nhưng hãy bắt đầu với số vốn nhỏ.",
            "Dễ liều lĩnh hoặc chi tiêu thiếu tính toán.",
            "Thời điểm tốt để thử vai trò hoặc dự án mới, tinh thần học hỏi sẽ giúp bạn.",
            "Thiếu kế hoạch dễ gây sai sót, cần lập kế hoạch kỹ hơn.",
            "Tin vào bước đầu, giữ tâm thế nhẹ nhàng.", "Nhìn kỹ trước khi bước."),
        m(1, "Nhà Ảo Thuật", "The Magician", "Ý chí, khả năng", "Thiếu tập trung, thủ đoạn",
            "Bạn có đủ công cụ và khả năng để biến ý định thành hiện thực.",
            "Tài năng chưa được dùng đúng cách, hoặc có sự thiếu minh bạch.",
            "Bạn có sức hút và khả năng thể hiện cảm xúc, hãy chủ động bày tỏ.",
            "Coi chừng lời nói đẹp mà thiếu thật lòng, từ cả hai phía.",
            "Kỹ năng và ý tưởng của bạn có thể sinh ra thu nhập, hãy hành động.",
            "Cẩn thận lời mời gọi quá hấp dẫn hoặc đầu tư thiếu kiểm chứng.",
            "Giai đoạn tốt để thể hiện năng lực và khởi động dự án.",
            "Phân tán năng lượng, cần tập trung vào mục tiêu chính.",
            "Hãy tập trung ý chí và hành động.", "Tập trung, và làm điều gì cũng minh bạch."),
        m(2, "Nữ Tư Tế", "The High Priestess", "Trực giác, bí ẩn", "Che giấu, bỏ qua trực giác",
            "Hãy lắng nghe trực giác, câu trả lời nằm sâu bên trong và cần sự yên tĩnh.",
            "Bạn đang phớt lờ tiếng nói bên trong hoặc có điều chưa được nói ra.",
            "Tình cảm cần sự thấu hiểu thầm lặng, đừng vội đòi câu trả lời.",
            "Có điều giấu kín giữa hai người, nên nói chuyện chân thành.",
            "Chưa phải lúc quyết vội, hãy quan sát và thu thập thêm thông tin.",
            "Thiếu thông tin hoặc có điều chưa rõ về tiền bạc.",
            "Dựa vào quan sát và kiến thức nền tảng sẽ tốt hơn hành động vội.",
            "Thông tin còn thiếu, tránh quyết định khi chưa đủ dữ kiện.",
            "Yên lặng một chút và lắng nghe bên trong.", "Đừng bỏ qua linh cảm của mình."),
        m(3, "Hoàng Hậu", "The Empress", "Nuôi dưỡng, sung túc", "Phụ thuộc, bỏ bê bản thân",
            "Năng lượng sinh sôi, sự dịu dàng và đủ đầy đang nở rộ quanh bạn.",
            "Bạn có thể quên chăm sóc bản thân hoặc quá lo cho người khác.",
            "Mối quan hệ ấm áp, yêu thương và đầy cảm giác được chăm sóc.",
            "Dễ bám víu hoặc ghen tuông, cần giữ cân bằng và tin tưởng.",
            "Tài chính có khuynh hướng sung túc, đầu tư vào thứ lâu dài sẽ tốt.",
            "Dễ tiêu xài để làm mình vui, cần kiểm soát.",
            "Sáng tạo và chăm chút giúp công việc nở rộ.",
            "Công việc trì trệ vì thiếu cảm hứng, hãy làm mới bản thân.",
            "Nuôi dưỡng điều bạn yêu, kể cả chính mình.", "Dành thời gian cho bản thân trước."),
        m(4, "Hoàng Đế", "The Emperor", "Quyền lực, kỷ luật", "Độc đoán, thiếu kiểm soát",
            "Cấu trúc, kỷ luật và sự lãnh đạo vững vàng giúp bạn làm chủ tình huống.",
            "Cứng nhắc, kiểm soát quá mức, hoặc thiếu kỷ luật cần thiết.",
            "Bạn tìm sự ổn định, đáng tin; hợp để nói rõ cam kết.",
            "Quan hệ dễ rơi vào kiểm soát, hãy tôn trọng không gian của nhau.",
            "Quản lý tài chính chặt chẽ, lập kế hoạch dài hạn là hướng tốt.",
            "Quá khắt khe hoặc quản lý lỏng lẻo, cần cân bằng.",
            "Vị trí lãnh đạo hoặc sự sắp xếp có hệ thống giúp bạn tiến xa.",
            "Độc đoán hoặc xung đột với cấp trên, nên linh hoạt hơn.",
            "Đặt khuôn khổ rõ ràng và giữ vững.", "Mềm dẻo hơn, cầm quyền không phải là kiểm soát."),
        m(5, "Giáo Hoàng", "The Hierophant", "Truyền thống, hướng dẫn", "Phá lệ, cởi trói",
            "Giá trị truyền thống, người thầy hoặc lời khuyên đáng tin đang giúp bạn.",
            "Bạn muốn thoát khỏi khuôn mẫu, hoặc quy tắc cũ không còn hợp.",
            "Mối quan hệ nghiêm túc, cam kết, được gia đình hoặc xã hội ủng hộ.",
            "Bạn muốn một mối quan hệ theo cách riêng, không chạy theo kỳ vọng.",
            "Đi theo cách làm đã được kiểm chứng sẽ an toàn hơn.",
            "Cách làm cũ chưa hẳn phù hợp, thử cách mới có tính toán.",
            "Học hỏi từ người đi trước hoặc tuân thủ quy trình sẽ có lợi.",
            "Quy trình cứng nhắc đang cản bạn, hãy đề xuất cải tiến.",
            "Học từ người có kinh nghiệm.", "Tin vào cách riêng của mình."),
        m(6, "Người Yêu", "The Lovers", "Lựa chọn, kết nối", "Lệch giá trị, do dự",
            "Sự kết nối sâu sắc và một lựa chọn quan trọng theo giá trị của bạn.",
            "Mất hòa hợp hoặc chọn lựa chưa theo đúng giá trị bản thân.",
            "Mối quan hệ hài hòa, hấp dẫn; cơ hội yêu chân thành và rõ ràng.",
            "Bất đồng giá trị hoặc do dự cảm xúc, cần nói thật với nhau.",
            "Cần chọn giữa hai hướng, hãy chọn theo giá trị lâu dài.",
            "Quyết định tiền bạc theo cảm xúc dễ thiếu tính toán.",
            "Hợp tác ăn ý hoặc lựa chọn nghề nghiệp đúng đam mê.",
            "Bất đồng với đồng nghiệp hoặc phân vân hướng đi.",
            "Chọn theo điều bạn thật sự coi trọng.", "Hãy thành thật với chính mình trước."),
        m(7, "Cỗ Xe", "The Chariot", "Quyết tâm, chiến thắng", "Mất hướng, hấp tấp",
            "Ý chí mạnh giúp bạn vượt qua trở ngại và tiến lên.",
            "Mất kiểm soát hướng đi, cố gắng nhưng thiếu định hướng rõ ràng.",
            "Cảm xúc tiến triển tích cực, hãy chủ động và kiên định.",
            "Hai bên chưa cùng hướng, đừng ép tiến độ.",
            "Kiên định theo kế hoạch sẽ giúp tài chính tăng.",
            "Chi tiêu hoặc đầu tư hấp tấp có thể mất kiểm soát.",
            "Đà tiến tốt, bạn dễ đạt mục tiêu nếu giữ tập trung.",
            "Phân tán hoặc căng thẳng, cần xác định lại hướng.",
            "Giữ hướng đi và kỷ luật.", "Dừng lại để chọn đúng hướng."),
        m(8, "Sức Mạnh", "Strength", "Can đảm, dịu dàng", "Nghi ngờ bản thân, nóng nảy",
            "Sức mạnh thật sự đến từ sự kiên nhẫn, dịu dàng và lòng can đảm.",
            "Bạn đang nghi ngờ bản thân hoặc để cảm xúc lấn át.",
            "Kiên nhẫn và bao dung giúp mối quan hệ gần nhau hơn.",
            "Cảm xúc bất ổn hoặc tự ti, hãy tự trấn an trước.",
            "Kiên nhẫn và kiểm soát cảm xúc giúp bạn vững vàng với tiền.",
            "Dễ chi tiêu để giải tỏa hoặc lo lắng quá mức.",
            "Bạn xử lý áp lực tốt bằng sự điềm tĩnh và bền bỉ.",
            "Mất tự tin hoặc căng thẳng, hãy nghỉ lấy lại sức.",
            "Mềm mỏng mà vững vàng.", "Tin bản thân thêm một chút."),
        m(9, "Ẩn Sĩ", "The Hermit", "Chiêm nghiệm, tìm lời giải", "Cô lập, trốn tránh",
            "Bạn cần thời gian riêng để suy ngẫm và tìm câu trả lời bên trong.",
            "Cô lập quá mức hoặc né tránh việc phải đối diện.",
            "Hãy hiểu bản thân trước; một mối quan hệ chậm mà sâu.",
            "Cô đơn hoặc tự thu mình, hãy mở lòng với người đáng tin.",
            "Cần xem xét lại tài chính kỹ lưỡng, tránh quyết vội.",
            "Né tránh việc kiểm tra sổ sách, nên đối diện sớm.",
            "Làm việc độc lập, nghiên cứu và định hướng lại lộ trình.",
            "Làm một mình quá nhiều, nên hỏi ý kiến người khác.",
            "Tạm lùi một chút để nhìn rõ hơn.", "Đừng cô lập, hãy trò chuyện."),
        m(10, "Bánh Xe Số Phận", "Wheel of Fortune", "Vận may, chu kỳ", "Xui rủi tạm thời, chống đổi",
            "Vòng quay đang chuyển, một thay đổi có lợi hoặc cơ hội đang đến.",
            "Một chặng khó khăn tạm thời, mọi thứ rồi sẽ xoay.",
            "Duyên đến bất ngờ hoặc mối quan hệ bước sang giai đoạn mới.",
            "Nhịp tình cảm trục trặc, hãy kiên nhẫn đợi vòng quay.",
            "Có thể có may mắn tài chính, nên nắm cơ hội đúng lúc.",
            "Biến động hoặc chậm trễ, nên giữ quỹ dự phòng.",
            "Cơ hội thăng tiến hoặc thay đổi tích cực xuất hiện.",
            "Kế hoạch có thể bị xáo trộn, hãy linh hoạt.",
            "Nắm lấy cơ hội đang đến.", "Kiên nhẫn, mọi chu kỳ đều xoay."),
        m(11, "Công Lý", "Justice", "Công bằng, sự thật", "Thiên vị, né trách nhiệm",
            "Sự thật và hệ quả của hành động đang rõ ràng, hãy công bằng với chính mình.",
            "Có sự bất công hoặc bạn đang né trách nhiệm.",
            "Mối quan hệ cần trung thực và công bằng cho cả hai.",
            "Có sự thiên lệch hoặc thiếu trung thực, cần nói thẳng.",
            "Chú ý hợp đồng, giấy tờ và trả đúng điều phải trả.",
            "Cẩn thận tranh chấp hoặc sai sót giấy tờ.",
            "Quyết định công bằng và hợp lý sẽ được ghi nhận.",
            "Cảm giác bị đánh giá chưa công bằng, hãy thu thập bằng chứng.",
            "Sống ngay thẳng và rõ ràng.", "Nhận trách nhiệm của mình."),
        m(12, "Người Treo Ngược", "The Hanged Man", "Tạm dừng, góc nhìn mới", "Trì hoãn, hy sinh vô ích",
            "Hãy tạm dừng, đổi góc nhìn; buông kiểm soát sẽ có câu trả lời.",
            "Bạn đang trì hoãn hoặc hy sinh mà không được gì.",
            "Tình cảm cần chờ đợi và nhìn từ góc nhìn khác.",
            "Bế tắc vì ai cũng chờ đối phương, hãy chủ động một chút.",
            "Chưa phải lúc hành động lớn, hãy quan sát và chờ thời cơ.",
            "Chần chừ làm lỡ cơ hội hoặc hy sinh không xứng.",
            "Tiến độ chậm lại, tận dụng để xem xét lại cách làm.",
            "Cảm giác bị kẹt, nên quyết định buông điều không hiệu quả.",
            "Dừng lại và nhìn từ góc khác.", "Đã đến lúc hành động hoặc buông."),
        m(13, "Thần Chết", "Death", "Kết thúc, chuyển hóa", "Níu kéo, chống đổi",
            "Một chương kết thúc để chương mới mở ra, không phải điều gì đáng sợ.",
            "Bạn đang níu giữ điều đã hết, làm chậm sự đổi mới.",
            "Một giai đoạn cảm xúc khép lại, mở đường cho sự tái sinh.",
            "Níu kéo mối quan hệ không còn hợp, cần can đảm buông.",
            "Cần thay đổi cách chi tiêu hoặc kết thúc nguồn không hiệu quả.",
            "Giữ khoản đầu tư hay thói quen cũ sẽ khiến bạn tụt lại.",
            "Thay đổi lớn trong công việc, kết thúc để chuyển sang hướng tốt hơn.",
            "Sợ đổi thay khiến bạn đứng yên, hãy thử bước nhỏ.",
            "Buông cái cũ để đón cái mới.", "Chấp nhận thay đổi sẽ nhẹ hơn."),
        m(14, "Sự Điều Độ", "Temperance", "Cân bằng, kiên nhẫn", "Quá đà, mất cân bằng",
            "Hòa trộn và điều chỉnh đúng mức giúp mọi thứ ổn thỏa.",
            "Có sự quá đà hoặc lệch nhịp, cần cân bằng lại.",
            "Mối quan hệ cần nhẫn nại, hòa hợp và nhịp độ vừa phải.",
            "Hai người lệch nhịp hoặc quá cực đoan, hãy điều chỉnh.",
            "Chi tiêu và tiết kiệm cân đối, kiên nhẫn là chìa khóa.",
            "Chi tiêu mất cân bằng, nên lập ngân sách rõ.",
            "Phối hợp điều độ, kiên nhẫn sẽ đem lại kết quả tốt.",
            "Làm quá sức hoặc dàn trải, cần đặt lại nhịp.",
            "Từ từ, vừa đủ, đều đặn.", "Điều chỉnh lại nhịp sống."),
        m(15, "Ác Quỷ", "The Devil", "Ràng buộc, cám dỗ", "Giải thoát, tỉnh ngộ",
            "Bạn có thể đang bị ràng buộc bởi thói quen, nỗi sợ hoặc cám dỗ.",
            "Bạn bắt đầu nhận ra và tháo gỡ sợi dây trói buộc.",
            "Sức hút mạnh nhưng dễ lệ thuộc, hãy nhìn rõ mối quan hệ.",
            "Thoát khỏi mối quan hệ độc hại hoặc thói quen ràng buộc.",
            "Cẩn thận chi tiêu bốc đồng, nợ hoặc cám dỗ tài chính.",
            "Bạn đang lấy lại quyền kiểm soát tiền bạc.",
            "Dễ bị cuốn vào áp lực hoặc công việc làm bạn mất tự do.",
            "Bạn nhận ra điều cần thay đổi và bước ra khỏi vòng lặp.",
            "Nhìn rõ điều đang trói buộc mình.", "Bạn có quyền chọn buông."),
        m(16, "Tòa Tháp", "The Tower", "Đảo lộn, sự thật", "Né biến cố, hậu chấn",
            "Một thay đổi bất ngờ phá vỡ điều thiếu vững chắc, mở ra nền móng mới.",
            "Bạn né tránh một thay đổi cần thiết hoặc đang vượt qua hậu quả.",
            "Một sự thật bất ngờ có thể làm rung chuyển mối quan hệ, nhưng giúp rõ ràng hơn.",
            "Mâu thuẫn bị dồn nén, nên đối diện sớm thay vì chờ.",
            "Biến động tài chính bất ngờ, hãy chuẩn bị quỹ dự phòng.",
            "Cố tránh khó khăn tài chính, nên chủ động xử lý.",
            "Thay đổi đột ngột về công việc, nhưng mở ra hướng mới.",
            "Rủi ro âm ỉ trong công việc, đừng làm ngơ.",
            "Giữ bình tĩnh và xây lại vững hơn.", "Đừng né tránh điều cần đổi."),
        m(17, "Ngôi Sao", "The Star", "Hy vọng, chữa lành", "Mất niềm tin, chán nản",
            "Sau giông bão là bầu trời trong, hãy giữ hy vọng và chữa lành.",
            "Bạn thấy mất phương hướng hoặc niềm tin, nhưng ánh sáng vẫn ở đó.",
            "Tình cảm dịu dàng, chữa lành, mở lòng với hy vọng mới.",
            "Thiếu tự tin trong tình cảm, hãy yêu thương bản thân trước.",
            "Tài chính dần khởi sắc, giữ kế hoạch dài hạn.",
            "Lo lắng về tương lai tài chính, nên chia nhỏ mục tiêu.",
            "Cảm hứng và định hướng rõ ràng, thời điểm tốt để theo đuổi mục tiêu.",
            "Mất động lực, hãy nhớ lý do bạn bắt đầu.",
            "Giữ hy vọng và tiếp tục.", "Hãy chăm sóc tinh thần của bạn."),
        m(18, "Mặt Trăng", "The Moon", "Mơ hồ, trực giác", "Sáng tỏ, bớt lo âu",
            "Mọi thứ chưa rõ ràng, cảm xúc dễ lẫn lộn; hãy cẩn thận khi kết luận.",
            "Sương mù dần tan và bạn nhìn rõ sự thật hơn.",
            "Cảm xúc phức tạp, dễ hiểu lầm; hãy hỏi thẳng thay vì đoán.",
            "Điều chưa rõ đang sáng tỏ, nỗi lo giảm dần.",
            "Thông tin tài chính còn mơ hồ, tránh quyết định lớn.",
            "Sự thật về tài chính dần rõ, có thể điều chỉnh.",
            "Tình hình chưa rõ, hãy thu thập thêm thông tin.",
            "Mọi thứ trở nên rõ ràng, bạn đã có thể hành động.",
            "Đừng quyết khi chưa rõ.", "Ánh sáng đang dần đến."),
        m(19, "Mặt Trời", "The Sun", "Niềm vui, thành công", "Niềm vui chậm, tự ti",
            "Năng lượng tích cực, niềm vui và thành công đang chiếu sáng bạn.",
            "Niềm vui tạm bị che mờ hoặc bạn khó tin vào điều tốt.",
            "Tình cảm rạng rỡ, chân thành và hạnh phúc.",
            "Mối quan hệ tốt nhưng bạn còn lo xa hoặc thiếu tự tin.",
            "Tài chính khởi sắc, thành quả tương xứng với nỗ lực.",
            "Lợi nhuận chậm hơn dự tính, đừng vội.",
            "Thành công và được công nhận, năng lượng dồi dào.",
            "Hơi thiếu động lực hoặc lạc quan quá mức.",
            "Tận hưởng và lan tỏa niềm vui.", "Tin vào điều tốt sẽ đến."),
        m(20, "Phán Xét", "Judgement", "Thức tỉnh, tổng kết", "Tự trách, ngần ngại",
            "Bạn đang nhìn lại, rút kinh nghiệm và nghe tiếng gọi đổi mới.",
            "Tự trách hoặc ngại bước sang trang mới.",
            "Bạn nhìn lại mối quan hệ một cách trung thực, có thể làm hòa hoặc tái khởi đầu.",
            "Tự trách hoặc khó tha thứ, hãy dịu với bản thân.",
            "Tổng kết lại tài chính và thay đổi cách quản lý.",
            "Né tránh việc nhìn lại sổ sách, nên đối diện.",
            "Một bước chuyển nghề nghiệp hoặc đánh giá đang đến, hãy sẵn sàng.",
            "Sợ đánh giá hoặc do dự bước sang giai đoạn mới.",
            "Học bài học cũ rồi bước tiếp.", "Tha thứ cho mình và tiến lên."),
        m(21, "Thế Giới", "The World", "Hoàn thành, trọn vẹn", "Gần xong, còn dang dở",
            "Một chu kỳ khép lại viên mãn, bạn đạt thành quả sau hành trình dài.",
            "Sắp xong rồi nhưng còn thiếu một chút; đừng bỏ dở.",
            "Cảm giác trọn vẹn, hài hòa; mối quan hệ đạt sự trưởng thành.",
            "Còn thiếu một chút kết nối hoặc cam kết để đủ đầy.",
            "Mục tiêu tài chính được hoàn thành, thành quả xứng đáng.",
            "Gần đạt mục tiêu, cần kiên trì thêm chút nữa.",
            "Hoàn thành dự án lớn hoặc đạt cột mốc quan trọng.",
            "Còn vài việc dang dở, hãy chốt nốt phần cuối.",
            "Ăn mừng và chuẩn bị chu kỳ mới.", "Hoàn thiện nốt phần còn lại.")
    )

    // ------------------------------------------------------------------
    //  ẨN PHỤ (56 lá): tổng quan viết riêng từng lá; phần tình cảm / tiền tài / công việc
    //  ghép từ "năng lượng của số" + "tính chất của bộ" nên vẫn khác nhau theo từng lá.
    // ------------------------------------------------------------------

    private val RANK_NAME = arrayOf(
        "Át", "Hai", "Ba", "Bốn", "Năm", "Sáu", "Bảy", "Tám", "Chín", "Mười",
        "Thị Đồng", "Hiệp Sĩ", "Nữ Hoàng", "Vua"
    )
    private val RANK_EN = arrayOf(
        "Ace", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
        "Page", "Knight", "Queen", "King"
    )
    private val SUIT_NAME = arrayOf("", "Gậy", "Cốc", "Kiếm", "Tiền")
    private val SUIT_EN = arrayOf("", "Wands", "Cups", "Swords", "Pentacles")

    private fun d(s: String): TarotDual {
        val p = s.split("|")
        return TarotDual(p[0].trim(), p[1].trim())
    }

    // [số-1] -> "xuôi|ngược"
    private val RANK_KW = arrayOf(
        "Khởi đầu, cơ hội|Cơ hội chậm, chưa rõ", "Lựa chọn, cân bằng|Phân vân, mất cân bằng",
        "Phát triển, hợp tác|Chậm tiến độ, bất đồng", "Ổn định, nền tảng|Trì trệ, bảo thủ",
        "Thử thách, xung đột|Hòa giải, vượt qua", "Hòa hợp, giúp đỡ|Níu kéo, chưa cân bằng",
        "Đánh giá, kiên trì|Nản chí, phân tán", "Hành động, nỗ lực|Kẹt, quá tải",
        "Gần đích, tự lập|Kiệt sức, lo âu", "Hoàn tất, trọn vẹn|Gánh nặng, kết thúc dở",
        "Tin tức, học hỏi|Thiếu chín chắn, tin chậm", "Hành động, tiến tới|Nóng vội, thất thường",
        "Trưởng thành, chăm sóc|Nhạy cảm, thiếu cân bằng", "Làm chủ, quyết đoán|Độc đoán, mất kiểm soát"
    )
    private val RANK_LOVE = arrayOf(
        "Một khởi đầu mới trong cảm xúc: cơ hội làm quen hoặc làm mới mối quan hệ đang có.|Cơ hội chưa chín hoặc bạn còn ngần ngại mở lòng, đừng ép mọi thứ đến sớm.",
        "Hai bên cần cân bằng, lắng nghe và cùng đưa ra lựa chọn chung.|Có sự lưỡng lự hoặc lệch nhịp, nên nói rõ mong muốn của mình.",
        "Mối quan hệ có thêm niềm vui, sự ủng hộ hoặc dịp gặp gỡ vui vẻ.|Dễ hiểu lầm hoặc có người thứ ba chen vào cảm xúc, cần minh bạch.",
        "Cảm giác an toàn và ổn định, hợp để củng cố mối quan hệ.|Quan hệ hơi nhàm hoặc bạn giữ khoảng cách vì sợ thay đổi.",
        "Có thể có va chạm hoặc cảm giác bị bỏ rơi, hãy bình tĩnh trước khi phản ứng.|Mâu thuẫn dần lắng xuống, đây là lúc thích hợp để làm hòa.",
        "Cảm xúc dịu lại, có sự sẻ chia hoặc nhớ lại kỷ niệm đẹp.|Bạn có thể đang bám vào quá khứ, hãy nhìn về phía trước.",
        "Cần thời gian quan sát và xem điều mình thật sự muốn trong tình cảm.|Bạn có thể đang chạy theo ảo tưởng hoặc dễ mất kiên nhẫn.",
        "Chủ động dành thời gian và hành động cụ thể cho mối quan hệ.|Cảm giác bị kẹt, hoặc bận quá nên bỏ bê cảm xúc.",
        "Bạn khá độc lập, tình cảm đến trong sự trưởng thành và an yên.|Lo lắng hoặc mệt mỏi khiến bạn khó mở lòng.",
        "Một chặng cảm xúc đi đến trọn vẹn, có người thân ủng hộ.|Gánh nặng cảm xúc hoặc kỳ vọng quá lớn đang đè lên bạn.",
        "Có tin vui hoặc người mới đến với tâm thế chân thành, tò mò.|Hơi non nớt hoặc thiếu cam kết, cần rõ ràng hơn.",
        "Có người hoặc chính bạn chủ động tiến tới, cần giữ sự chân thành.|Dễ nóng vội hoặc thất thường, quan hệ cần ổn định hơn.",
        "Bạn dịu dàng, thấu hiểu, mối quan hệ nở rộ nhờ sự quan tâm.|Dễ ghen hoặc quá nhạy cảm, nên chăm sóc cả bản thân.",
        "Bạn ổn định và đáng tin, mối quan hệ cần sự cam kết rõ ràng.|Dễ kiểm soát hoặc cứng nhắc, hãy lắng nghe nhiều hơn."
    )
    private val RANK_MONEY = arrayOf(
        "Có cơ hội hoặc ý tưởng mới về tiền bạc, hãy thử bằng bước nhỏ.|Cơ hội tài chính chưa rõ hoặc dễ tuột mất, cần cân nhắc kỹ.",
        "Cân đối thu chi và chọn giữa hai hướng đi một cách bình tĩnh.|Chi tiêu hoặc kế hoạch đang mất cân đối, cần rà soát lại.",
        "Kế hoạch bắt đầu cho kết quả đầu tiên, làm nhóm hoặc hợp tác có lợi.|Kết quả chậm hơn dự tính hoặc bất đồng về chia sẻ lợi ích.",
        "Tài chính ổn định, tiết kiệm đều đặn sẽ cho kết quả tốt.|Quá giữ chặt hoặc đứng yên có thể bỏ lỡ cơ hội.",
        "Dễ thiếu hụt hoặc lo lắng về tiền, cần kiểm soát chi tiêu và tìm trợ giúp.|Khó khăn tài chính bắt đầu nhẹ bớt, hãy giữ kỷ luật chi tiêu.",
        "Có thể nhận hoặc cho đi sự giúp đỡ, tài chính dần cải thiện.|Chuyện cho – nhận chưa cân bằng, tránh vay mượn thiếu rõ ràng.",
        "Hãy đánh giá lại các khoản đầu tư, kiên nhẫn chờ kết quả.|Dễ nóng vội hoặc dàn trải, cần chọn trọng tâm.",
        "Nỗ lực đều đặn mang lại thu nhập, hợp để học kỹ năng mới.|Làm nhiều nhưng chưa hiệu quả, cần xem lại cách làm.",
        "Gần đạt mục tiêu tài chính, thành quả xứng đáng với nỗ lực.|Áp lực tiền bạc hoặc lo xa khiến bạn căng thẳng.",
        "Một giai đoạn tài chính khép lại tốt, kết quả khá đầy đặn.|Gánh nặng nợ nần hoặc trách nhiệm cần được chia lại.",
        "Có thông tin hoặc cơ hội nhỏ để học hỏi về tiền bạc.|Dễ tiêu xài bốc đồng hoặc thông tin chưa đáng tin.",
        "Bạn mạnh dạn hành động với kế hoạch tiền bạc, giữ bước đi đều.|Dễ quyết nhanh rồi hối hận, đừng đầu tư vì cảm xúc.",
        "Quản lý tiền khéo léo, biết chăm lo cho cả mình lẫn người thân.|Dễ chi tiêu theo cảm xúc hoặc lo quá nhiều cho người khác.",
        "Tài chính được quản lý chắc tay, hợp để lập kế hoạch dài hạn.|Dễ độc đoán trong quyết định tiền bạc, nên nghe thêm ý kiến."
    )
    private val RANK_WORK = arrayOf(
        "Dự án hoặc hướng đi mới xuất hiện, thời điểm tốt để bắt đầu.|Kế hoạch mới bị trì hoãn hoặc thiếu định hướng, cần làm rõ mục tiêu.",
        "Bạn đang cân nhắc giữa hai lựa chọn, hợp tác hoặc chia việc sẽ giúp ích.|Khó quyết định hoặc quá tải vì đa nhiệm, hãy ưu tiên việc chính.",
        "Công việc tiến triển tốt nhờ phối hợp và kế hoạch rõ ràng.|Làm việc nhóm thiếu ăn ý, tiến độ có thể bị chậm.",
        "Công việc vững vàng, hợp để xây nền tảng và làm đúng quy trình.|Bạn thấy trì trệ hoặc cứng nhắc, nên thử đổi cách làm.",
        "Cạnh tranh hoặc áp lực tăng, đừng để cái tôi làm hỏng việc chung.|Căng thẳng giảm dần, cơ hội thương lượng và hàn gắn xuất hiện.",
        "Công việc suôn sẻ hơn, có người hỗ trợ hoặc kết quả dần ổn.|Tiến triển chậm hoặc bạn khó rời cách làm cũ.",
        "Công sức đang dần có kết quả, cần kiên trì và xem lại chiến lược.|Dễ nản hoặc phân tán, hãy tập trung vào vài việc chính.",
        "Giai đoạn tập trung làm việc, tiến bộ rõ nếu bạn chăm chỉ.|Dễ quá tải hoặc lặp lại việc cũ, hãy sắp xếp lại ưu tiên.",
        "Bạn sắp hoàn thành việc lớn, hãy giữ sức đến đoạn cuối.|Dễ kiệt sức hoặc nghi ngờ bản thân, cần nghỉ hợp lý.",
        "Dự án đến hồi hoàn tất, thành quả được ghi nhận.|Ôm quá nhiều việc, nên học cách ủy thác và buông bớt.",
        "Cơ hội học hỏi, nhận nhiệm vụ mới hoặc tin tốt về công việc.|Thiếu kinh nghiệm hoặc lơ là chi tiết, cần cẩn thận.",
        "Công việc đẩy nhanh, bạn có động lực và quyết tâm.|Làm vội hoặc bỏ dở giữa chừng, nên giữ kế hoạch.",
        "Bạn làm việc chín chắn, biết hỗ trợ và dẫn dắt nhẹ nhàng.|Cảm xúc ảnh hưởng công việc, nên giữ ranh giới rõ ràng.",
        "Bạn có tầm nhìn và khả năng lãnh đạo, quyết định có trách nhiệm.|Quá cứng rắn hoặc lạm quyền sẽ gây phản tác dụng."
    )
    private val RANK_ADVICE = arrayOf(
        "Hãy bắt đầu, dù chỉ một bước nhỏ.|Chưa vội, hãy chuẩn bị kỹ hơn rồi bắt đầu.",
        "Cân nhắc kỹ rồi chọn, đừng sợ chọn.|Đừng trì hoãn mãi, hãy chốt một hướng.",
        "Hãy hợp tác và chia sẻ.|Hãy trao đổi thẳng để gỡ bất đồng.",
        "Giữ nhịp ổn định và xây nền chắc.|Hãy mở lòng với một chút thay đổi.",
        "Chọn trận cần đánh, đừng tranh hơn thua.|Hãy buông bớt giận hờn, đi tiếp.",
        "Chấp nhận giúp đỡ và biết ơn.|Hãy để quá khứ lại phía sau.",
        "Kiên trì, nhưng nhớ kiểm tra hướng đi.|Đừng bỏ cuộc, hãy chọn trọng tâm.",
        "Hành động đều đặn sẽ có kết quả.|Nghỉ một chút rồi chỉnh lại hướng đi.",
        "Gần tới đích, giữ vững tinh thần.|Hãy nghỉ ngơi và nhờ người hỗ trợ.",
        "Đón nhận thành quả và khép lại gọn gàng.|Hãy đặt bớt gánh nặng xuống.",
        "Giữ sự tò mò và sẵn sàng học.|Kiểm tra lại thông tin trước khi hành động.",
        "Tiến tới, nhưng đừng bỏ quên kế hoạch.|Chậm lại một nhịp rồi hãy hành động.",
        "Chăm sóc người khác nhưng nhớ chăm sóc mình.|Cân bằng cảm xúc và lý trí.",
        "Quyết đoán nhưng công bằng.|Mềm hơn một chút để người khác đi cùng."
    )

    // [bộ 1..4][chủ đề: tình cảm, tiền, công việc]
    private val SUIT_NOTE = arrayOf(
        arrayOf(
            "Bộ Gậy mang lửa nhiệt huyết: hãy chủ động nhưng đừng nóng vội.",
            "Bộ Gậy nghiêng về hành động: tiền đến khi bạn dám thử và giữ được động lực.",
            "Bộ Gậy là năng lượng sáng tạo: hãy dồn lửa vào một mục tiêu rõ ràng."
        ),
        arrayOf(
            "Bộ Cốc thuộc về cảm xúc: hãy lắng nghe trái tim và nói ra điều mình cảm nhận.",
            "Bộ Cốc nhắc đừng để cảm xúc quyết định chuyện chi tiêu.",
            "Bộ Cốc nhấn mạnh sự thấu hiểu: quan hệ đồng nghiệp ảnh hưởng nhiều đến kết quả."
        ),
        arrayOf(
            "Bộ Kiếm nói về lời nói và suy nghĩ: giao tiếp rõ ràng sẽ tránh hiểu lầm.",
            "Bộ Kiếm cần sự tỉnh táo: đọc kỹ điều khoản và tính toán cẩn thận.",
            "Bộ Kiếm thiên về trí tuệ: tư duy rõ ràng và quyết định logic sẽ có lợi."
        ),
        arrayOf(
            "Bộ Tiền nhắc sự thực tế: tình cảm bền khi được vun đắp bằng hành động hằng ngày.",
            "Bộ Tiền là lĩnh vực của bạn: kế hoạch thực tế và kiên nhẫn sẽ sinh lời.",
            "Bộ Tiền đề cao sự bền bỉ: tay nghề và kỷ luật sẽ được đền đáp."
        )
    )

    // [bộ][số-1] -> "xuôi|ngược"
    private val MINOR_OVERVIEW = arrayOf(
        arrayOf( // Gậy
            "Tia lửa sáng tạo và động lực mới, hãy bắt tay vào ý tưởng.|Ý tưởng chưa thành hình, năng lượng bị chững lại.",
            "Bạn đang lên kế hoạch cho tương lai và cân nhắc mở rộng tầm nhìn.|Sợ bước ra khỏi vùng an toàn, kế hoạch bị trì hoãn.",
            "Kế hoạch bắt đầu đơm hoa, đang chờ kết quả từ xa.|Chờ đợi lâu hoặc kế hoạch lệch hướng, cần điều chỉnh.",
            "Một dịp ăn mừng, thành quả bước đầu và sự an vui.|Bất ổn trong nhà hoặc nhóm, buổi ăn mừng bị lùi lại.",
            "Va chạm ý kiến và cạnh tranh nhẹ, cần biết phối hợp.|Xung đột lắng xuống, hoặc bạn né tránh va chạm cần thiết.",
            "Chiến thắng và được công nhận sau nỗ lực.|Thiếu công nhận hoặc tự tin quá mức.",
            "Bạn đứng vững để bảo vệ quan điểm của mình.|Cảm thấy bị áp đảo, cần chọn trận để giữ sức.",
            "Mọi thứ chuyển động nhanh, tin tức và hành động dồn dập.|Chậm trễ, nhầm lẫn hoặc kế hoạch bị gián đoạn.",
            "Bạn mệt nhưng vẫn kiên cường, đã gần về đích.|Kiệt sức hoặc phòng thủ quá mức, cần nghỉ ngơi.",
            "Gánh nhiều trách nhiệm, sắp về đích nhưng cần chia bớt việc.|Quá tải đến mức phải buông bớt, hoặc đã gỡ được gánh nặng.",
            "Tin tức hoặc ý tưởng đầy hứng khởi, tinh thần khám phá.|Thiếu kiên nhẫn hoặc ý tưởng chưa thực tế.",
            "Bạn đầy năng lượng, lao tới mục tiêu với sự nhiệt huyết.|Hấp tấp, nóng nảy hoặc bỏ dở giữa chừng.",
            "Tự tin, ấm áp và truyền cảm hứng cho người khác.|Dễ nóng tính hoặc mất tự tin, cần lấy lại lửa bên trong.",
            "Nhà lãnh đạo có tầm nhìn, biến ý tưởng thành hiện thực.|Độc đoán hoặc thiếu kiên nhẫn với người khác."
        ),
        arrayOf( // Cốc
            "Cảm xúc mới tràn về: yêu thương, lòng tốt, cảm hứng.|Cảm xúc bị nén lại, khó mở lòng.",
            "Sự kết nối chân thành và hòa hợp giữa hai người.|Mất cân bằng hoặc hiểu lầm trong mối quan hệ.",
            "Niềm vui bên bạn bè, tiệc tùng và sẻ chia.|Quá đà trong vui chơi hoặc rạn nứt trong nhóm.",
            "Bạn thấy chán hoặc lơ đãng, dễ bỏ lỡ cơ hội trước mắt.|Tỉnh ra và sẵn sàng đón nhận điều mới.",
            "Tiếc nuối về điều đã mất, nhưng vẫn còn điều ở lại.|Bắt đầu chữa lành và nhìn về phía trước.",
            "Hoài niệm, kỷ niệm đẹp và sự dịu dàng.|Mắc kẹt trong quá khứ, cần mạnh dạn tiến lên.",
            "Nhiều lựa chọn và mộng mơ, cần phân biệt thực và ảo.|Bạn dần nhìn rõ hơn và biết mình thật sự muốn gì.",
            "Rời bỏ điều không còn phù hợp để tìm ý nghĩa sâu hơn.|Do dự khi ra đi hoặc muốn quay lại điều cũ.",
            "Điều ước thành hiện thực, cảm giác hài lòng.|Hài lòng giả tạo hoặc mong muốn chưa đúng điều cần.",
            "Hạnh phúc trọn vẹn, gia đình và sự bình yên.|Căng thẳng trong gia đình hoặc kỳ vọng lệch nhau.",
            "Tin vui, cảm hứng sáng tạo hoặc lời tỏ tình nhẹ nhàng.|Quá nhạy cảm hoặc cảm xúc chưa trưởng thành.",
            "Lãng mạn, một đề nghị đẹp hoặc lời mời chân thành.|Hứa hẹn chưa đi đôi với hành động, dễ mơ mộng.",
            "Đồng cảm, trực giác và sự dịu dàng sâu sắc.|Lệ thuộc cảm xúc hoặc mất ranh giới.",
            "Chín chắn về cảm xúc, bình tĩnh và biết cho đi.|Cảm xúc bị kìm nén hoặc thao túng nhẹ."
        ),
        arrayOf( // Kiếm
            "Sự sáng suốt và chân lý bừng lên, quyết định rõ ràng.|Suy nghĩ rối hoặc thông tin chưa rõ ràng.",
            "Bế tắc giữa hai lựa chọn, bạn đang né tránh quyết định.|Chọn xong hoặc bị rối thông tin, cần nhìn thẳng sự thật.",
            "Nỗi đau hoặc lời nói làm tổn thương, cần thời gian chữa lành.|Dần hồi phục, buông bỏ nỗi đau cũ.",
            "Cần nghỉ ngơi và hồi phục sau căng thẳng.|Nghỉ chưa đủ, hoặc đã sẵn sàng quay lại.",
            "Thắng thua gây tổn thương, hãy cân nhắc có đáng không.|Hối hận hoặc muốn hòa giải sau xung đột.",
            "Rời khỏi giai đoạn khó khăn, tiến đến vùng yên bình hơn.|Kẹt lại vì chưa buông được, chuyển đổi chậm.",
            "Cẩn thận chiến lược, đừng giấu việc hay tin vội.|Sự thật lộ ra hoặc bạn muốn thành thật hơn.",
            "Bạn thấy bị trói buộc, thực ra lối ra nằm trong suy nghĩ.|Dần thoát khỏi nỗi sợ và lấy lại quyền chủ động.",
            "Lo âu và mất ngủ, nỗi sợ thường lớn hơn thực tế.|Lo lắng giảm dần, bạn bắt đầu tìm được sự giúp đỡ.",
            "Một kết thúc đau nhưng cần thiết, sau đó sẽ nhẹ hơn.|Điều tồi tệ nhất đã qua, bạn đang hồi phục.",
            "Tò mò, nhanh trí, thích hỏi và tìm hiểu.|Nói nhiều hơn làm hoặc dễ buông lời gay gắt.",
            "Quyết đoán, nhanh nhẹn nhưng dễ thẳng thừng.|Hấp tấp hoặc lời nói gây tổn thương.",
            "Sắc sảo, độc lập và nói thẳng một cách công bằng.|Lạnh lùng hoặc quá khắt khe khi phán xét.",
            "Tư duy logic, quyết định công bằng và có nguyên tắc.|Lạm dụng quyền hoặc quá lạnh lùng."
        ),
        arrayOf( // Tiền
            "Cơ hội vật chất hoặc công việc mới trên nền tảng chắc chắn.|Cơ hội bị bỏ lỡ hoặc kế hoạch thiếu thực tế.",
            "Xoay xở linh hoạt giữa nhiều việc và khoản chi.|Quá tải hoặc mất cân đối thu chi.",
            "Hợp tác và tay nghề được công nhận.|Thiếu phối hợp hoặc chất lượng chưa đạt.",
            "Giữ chặt tài sản và sự an toàn, nhưng đừng quá khắt khe.|Buông bớt sự kiểm soát hoặc chi tiêu quá tay.",
            "Khó khăn tạm thời về tiền hoặc sức khỏe, hãy tìm giúp đỡ.|Dần thoát khó khăn, nhận được hỗ trợ.",
            "Cho và nhận cân bằng, tài chính có sự hỗ trợ.|Chuyện cho nhận chưa công bằng, cẩn thận nợ nần.",
            "Kiên nhẫn chờ thành quả, đánh giá lại công sức.|Nôn nóng hoặc công sức chưa đúng hướng.",
            "Chăm chỉ rèn nghề, kỷ luật dẫn đến tiến bộ.|Làm qua loa hoặc kiệt sức vì quá cầu toàn.",
            "Thành quả tự lập, thoải mái và an nhàn.|Phụ thuộc hoặc chi tiêu quá đà để chứng tỏ.",
            "Sự thịnh vượng bền vững và gia đình vững chãi.|Bất ổn tài sản hoặc bất đồng chuyện gia sản.",
            "Cơ hội học nghề, kế hoạch mới đầy hứa hẹn.|Thiếu tập trung hoặc ý tưởng chưa được thực thi.",
            "Kiên trì, đáng tin và làm đâu chắc đó.|Trì trệ hoặc quá cứng nhắc.",
            "Thực tế, ấm áp và biết chăm lo nhà cửa, tài chính.|Quá lo toan hoặc xao nhãng bản thân.",
            "Thành công vững chắc, đáng tin và biết quản lý.|Quá coi trọng vật chất hoặc bảo thủ."
        )
    )

    private fun buildMinors(): List<TarotCard> {
        val out = ArrayList<TarotCard>(56)
        for (suit in 1..4) {
            for (rank in 1..14) {
                val i = rank - 1
                val note = SUIT_NOTE[suit - 1]
                fun mix(base: String, topic: Int): TarotDual {
                    val x = d(base)
                    return TarotDual("${x.up} ${note[topic]}", "${x.rev} ${note[topic]}")
                }
                out += TarotCard(
                    id = 22 + (suit - 1) * 14 + i,
                    suit = suit,
                    rank = rank,
                    name = "${RANK_NAME[i]} ${SUIT_NAME[suit]}",
                    enName = "${RANK_EN[i]} of ${SUIT_EN[suit]}",
                    keyword = d(RANK_KW[i]),
                    overview = d(MINOR_OVERVIEW[suit - 1][i]),
                    love = mix(RANK_LOVE[i], 0),
                    money = mix(RANK_MONEY[i], 1),
                    work = mix(RANK_WORK[i], 2),
                    advice = d(RANK_ADVICE[i])
                )
            }
        }
        return out
    }
}

/** Lịch sử rút bài (SharedPreferences "tarot_prefs"). BackupHelper đọc/ghi cùng khoá này. */
internal object TarotStore {
    const val PREFS = "tarot_prefs"
    const val KEY_HISTORY = "history"
    private const val KEY_SALT = "device_salt"
    private const val KEY_PROMPT_DAY = "prompt_day"
    const val MAX_HISTORY = 60

    /** Muối riêng của máy: để mỗi người một lá khác nhau trong cùng ngày (vẫn cố định trong ngày). */
    fun salt(context: Context): Int {
        return try {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!p.contains(KEY_SALT)) p.edit().putInt(KEY_SALT, Random.nextInt()).apply()
            p.getInt(KEY_SALT, 0)
        } catch (_: Exception) {
            0
        }
    }

    /** Ngày (dayKey) mà pop-up "Hãy thành tâm..." đã hiện gần nhất. */
    fun promptShownToday(context: Context, dayKey: Int): Boolean {
        return try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_PROMPT_DAY, 0) == dayKey
        } catch (_: Exception) {
            true // lỗi đọc thì bỏ qua pop-up, không chặn người dùng
        }
    }

    fun markPromptShown(context: Context, dayKey: Int) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_PROMPT_DAY, dayKey).apply()
        } catch (_: Exception) {
        }
    }

    /** Mới nhất đứng đầu. */
    fun load(context: Context): List<TarotHistoryEntry> {
        return try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HISTORY, null)
            if (raw.isNullOrBlank()) return emptyList()
            val arr = JSONArray(raw)
            val list = ArrayList<TarotHistoryEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val c = o.optInt("c", -1)
                val day = o.optInt("d", 0)
                if (c !in 0 until TarotDeck.SIZE || day < 19000101) continue
                list += TarotHistoryEntry(day, c, o.optBoolean("r", false), o.optLong("t", 0L))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Ghi lá của một ngày (thay thế nếu ngày đó đã có), giữ tối đa [MAX_HISTORY] lần gần nhất. */
    fun record(context: Context, entry: TarotHistoryEntry): List<TarotHistoryEntry> {
        val list = (listOf(entry) + load(context).filter { it.dayKey != entry.dayKey }).take(MAX_HISTORY)
        try {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().put("d", it.dayKey).put("c", it.cardId).put("r", it.reversed).put("t", it.at))
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_HISTORY, arr.toString()).apply()
        } catch (_: Exception) {
        }
        return list
    }

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_HISTORY).apply()
        } catch (_: Exception) {
        }
    }
}
