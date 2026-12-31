package com.mrwind.vn

import android.content.Context
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/**
 * Câu châm ngôn ngắn của ngày cho widget "Lịch tờ 2".
 *
 * Mỗi ngày (đổi lúc 0h giờ VN) "random" ra đúng một câu: dùng ngày làm hạt giống nên trong cùng một ngày
 * widget vẽ lại bao nhiêu lần cũng ra cùng một câu (không bị nháy). Câu hôm nay luôn khác câu hôm qua.
 * Thêm/bớt câu: sửa danh sách [QUOTES] (nên giữ dưới ~60 chữ để vừa 2 dòng).
 */
object DailyAphorism {

    private val QUOTES = listOf(
        "Mỗi ngày là một trang giấy trắng, hãy viết điều đẹp.",
        "Có công mài sắt, có ngày nên kim.",
        "Nước chảy đá mòn.",
        "Kiến tha lâu cũng đầy tổ.",
        "Thất bại là mẹ của thành công.",
        "Đi một ngày đàng, học một sàng khôn.",
        "Lá lành đùm lá rách.",
        "Uống nước nhớ nguồn.",
        "Ăn quả nhớ kẻ trồng cây.",
        "Gần mực thì đen, gần đèn thì sáng.",
        "Có chí thì nên.",
        "Chậm mà chắc.",
        "Tốt gỗ hơn tốt nước sơn.",
        "Học ăn, học nói, học gói, học mở.",
        "Một điều nhịn, chín điều lành.",
        "Cái nết đánh chết cái đẹp.",
        "Thương người như thể thương thân.",
        "Đoàn kết là sức mạnh.",
        "Hôm nay tốt hơn hôm qua một chút là đủ.",
        "Bình yên bắt đầu từ một nụ cười.",
        "Đừng chờ đủ điều kiện, hãy bắt đầu đi.",
        "Chậm lại một nhịp, thở thật sâu.",
        "Điều nhỏ bé làm nên điều lớn lao.",
        "Làm việc bằng tâm, kết quả sẽ tự đến.",
        "Hạnh phúc nằm ở những điều giản dị.",
        "Biết đủ là đủ.",
        "Mỗi bước nhỏ đều đưa bạn đi xa hơn.",
        "Sau cơn mưa trời lại sáng.",
        "Hãy tử tế, vì ai cũng đang có một cuộc chiến riêng.",
        "Hôm nay là ngày để bắt đầu.",
        "Giữ lòng thanh thản, đường sẽ rộng mở.",
        "Kiên nhẫn là chìa khóa của mọi cánh cửa.",
        "Sống chậm lại để thấy nhiều điều đẹp hơn.",
        "Biết ơn là cách giàu có nhất.",
        "Bạn mạnh mẽ hơn bạn nghĩ.",
        "Đừng so sánh, hãy tiến bộ theo nhịp của mình.",
        "Một ý nghĩ tốt có thể thay đổi cả ngày.",
        "Làm điều đúng, dù không ai nhìn thấy.",
        "Mọi hành trình đều bắt đầu từ bước đầu tiên.",
        "Sai thì sửa, ngã thì đứng dậy.",
        "Tĩnh lặng cũng là một loại sức mạnh.",
        "Nụ cười là ngôn ngữ ai cũng hiểu.",
        "Cho đi là còn mãi.",
        "Đời là những chuyến đi, hãy đi bằng trái tim.",
        "Thời gian là thứ quý nhất, hãy dành cho điều đáng giá.",
        "Hãy yêu thương khi còn có thể.",
        "Gieo hạt hôm nay, gặt hái ngày mai.",
        "Bình tĩnh trước sóng gió mới là người vững vàng.",
        "Lời hay ý đẹp là món quà không tốn tiền.",
        "Việc hôm nay chớ để ngày mai.",
        "Chăm chỉ là nền, may mắn là hoa.",
        "Ngày mới, hy vọng mới.",
        "Thong thả mà đi, đường nào cũng tới.",
        "Trân trọng hiện tại, đó là món quà.",
        "Khó khăn rồi cũng sẽ qua, chỉ còn lại bạn mạnh mẽ hơn.",
        "Trái tim ấm làm cả căn nhà ấm.",
        "Cười lên nào, mai lại là một ngày mới.",
        // ---- Câu ngắn (<= 4 từ) cho widget Trống đồng ----
        "Tay làm hàm nhai.",
        "Ở hiền gặp lành.",
        "Gieo gió gặt bão.",
        "Tích tiểu thành đại.",
        "Lời nói gió bay.",
        "Tre già măng mọc.",
        "Mưa dầm thấm lâu.",
        "Đồng tâm hiệp lực.",
        "Nhập gia tùy tục.",
        "Cẩn tắc vô ưu.",
        "Khiêm tốn là vàng.",
        "Bình an là phúc.",
        "Sống tử tế nhé.",
        "Cứ thong thả thôi.",
        "Thở sâu, bước tiếp.",
        "Tin vào chính mình.",
        "Hôm nay thật tuyệt.",
        "Vui là được rồi.",
        "Mỉm cười với đời.",
        "Chậm lại một chút.",
        "Biết ơn mỗi ngày.",
        "Giản dị là đẹp.",
        "Hạnh phúc rất gần.",
        "Kiên trì sẽ thắng.",
        "Đừng bỏ cuộc nhé.",
        "Rồi sẽ ổn thôi.",
        "Cứ đi rồi tới.",
        "Lòng thanh thản.",
        "Yêu thương trọn vẹn.",
        "Tĩnh tâm, an nhiên."
    )

    /** Câu "ngắn" cho widget chỉ có 1 dòng (Rừng thông): chỉ lấy câu có tối đa chừng này ký tự. Muốn nhiều/ít câu hơn: đổi số. */
    private const val SHORT_MAX_LEN = 26
    private val SHORT_QUOTES: List<String> by lazy { QUOTES.filter { it.length <= SHORT_MAX_LEN }.ifEmpty { QUOTES } }

    /** Câu "rất ngắn" (tối đa chừng này TỪ) cho widget Trống đồng. Muốn nhiều câu hơn: tăng số (5 từ sẽ thêm vài câu). */
    private const val TINY_MAX_WORDS = 4
    private val TINY_QUOTES: List<String> by lazy {
        QUOTES.filter { it.trim().split(Regex("\\s+")).size <= TINY_MAX_WORDS }.ifEmpty { QUOTES }
    }

    /**
     * Câu ngắn (<= [TINY_MAX_WORDS] từ) cho widget Trống đồng: MỖI NGÀY ĐỔI 1 CÂU (giờ VN), không đổi theo
     * lần cập nhật thời tiết hay lần kéo widget ra. Chọn ngẫu nhiên theo ngày, tránh trùng câu hôm qua.
     * (Tham số context giữ lại cho khỏi phải sửa nơi gọi.)
     */
    @Suppress("UNUSED_PARAMETER")
    fun randomTiny(context: Context): String = pick(TINY_QUOTES, Calendar.getInstance(VN_TZ))

    private val VN_TZ: TimeZone get() = AppTz.local()

    /** Câu châm ngôn của hôm nay (giờ VN). */
    fun today(): String {
        val cal = Calendar.getInstance(VN_TZ)
        return pick(QUOTES, cal)
    }

    /** Câu của hôm nay cho Màn hình khóa: chỉ lấy câu tối đa [maxLen] ký tự. */
    fun todayUpTo(maxLen: Int): String =
        pick(QUOTES.filter { it.length <= maxLen }.ifEmpty { QUOTES }, Calendar.getInstance(VN_TZ))

    /** Câu châm ngôn NGẮN của hôm nay (giờ VN), lấy từ [QUOTES] nhưng chỉ những câu <= [SHORT_MAX_LEN] ký tự. */
    fun todayShort(): String = pick(SHORT_QUOTES, Calendar.getInstance(VN_TZ))

    private fun pick(list: List<String>, cal: Calendar): String {
        val idx = indexFor(cal, list.size)
        val yesterday = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yIdx = indexFor(yesterday, list.size)
        // Tránh trùng câu hôm qua
        return list[if (idx == yIdx) (idx + 1) % list.size else idx]
    }

    private fun indexFor(cal: Calendar, size: Int): Int {
        val seed = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        return Random(seed).nextInt(size)
    }
}
