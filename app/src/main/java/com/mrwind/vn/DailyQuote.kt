package com.mrwind.vn

import java.util.Random

/**
 * Câu tục ngữ / thành ngữ 4 chữ của ngày, dùng cho widget "Đồng hồ 2".
 *
 * - Mỗi ngày (theo múi giờ của máy) đúng một câu, cả ngày không đổi; sang 0h mới đổi câu khác.
 * - Thứ tự đã xáo trộn cố định (hạt giống 1230) nên nhìn như ngẫu nhiên, nhưng đi hết cả danh sách
 *   rồi mới lặp lại => không bị trùng câu hai ngày liền.
 * - Muốn thêm câu: chỉ cần thêm vào danh sách QUOTES (mỗi câu đúng 4 chữ).
 */
object DailyQuote {

    /** Độ lệch múi giờ của máy so với UTC (ms) tại thời điểm [nowMs]. */
    private fun localOffsetMs(nowMs: Long): Long = AppTz.local().getOffset(nowMs).toLong()
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private val QUOTES = listOf(
        "Uống nước nhớ nguồn",
        "Tay làm hàm nhai",
        "Học một biết mười",
        "Có chí thì nên",
        "Nước chảy đá mòn",
        "Mưa dầm thấm lâu",
        "Tối lửa tắt đèn",
        "Chín bỏ làm mười",
        "Môi hở răng lạnh",
        "Nhập gia tùy tục",
        "Tích tiểu thành đại",
        "Một nắng hai sương",
        "Chân cứng đá mềm",
        "Đồng cam cộng khổ",
        "Đồng tâm hiệp lực",
        "Cơm no áo ấm",
        "Ăn ngay nói thật",
        "Đầu xuôi đuôi lọt",
        "Mưa thuận gió hòa",
        "Quốc thái dân an",
        "An cư lạc nghiệp",
        "Tình sâu nghĩa nặng",
        "Cầu được ước thấy",
        "Thuận buồm xuôi gió",
        "Vạn sự như ý",
        "Tâm đầu ý hợp",
        "Mẹ tròn con vuông",
        "Ơn sâu nghĩa nặng",
        "Yêu nước thương nòi",
        "Trọng nghĩa khinh tài",
        "Tôn sư trọng đạo",
        "Kính trên nhường dưới",
        "Nhường cơm sẻ áo",
        "Chia ngọt sẻ bùi",
        "Lấy thân làm gương",
        "Cần cù chịu khó",
        "Chịu thương chịu khó",
        "Thức khuya dậy sớm",
        "Nói được làm được",
        "Biết người biết ta",
        "Có qua có lại",
        "Gieo gió gặt bão",
        "Ở hiền gặp lành",
        "Cây nhà lá vườn",
        "Dĩ hòa vi quý",
        "Cầm tay chỉ việc",
        "Cẩn tắc vô ưu",
        "Tùy cơ ứng biến",
        "Đức tài vẹn toàn",
        "Tình làng nghĩa xóm",
        "Giấy rách giữ lề",
        "Nói ít làm nhiều",
        "Nhìn xa trông rộng",
        "Ngọt bùi cay đắng",
        "Khổ tận cam lai",
        "Thiên thời địa lợi",
        "Gạo trắng nước trong",
        "Non xanh nước biếc",
        "Bình an vô sự",
        "Giàu sang phú quý",
        "Năm hết Tết đến",
        "Lời hay ý đẹp",
        "Đẹp người đẹp nết",
        "Tài sắc vẹn toàn",
        "Kiên trì nhẫn nại",
        "Thủy chung như nhất",
        "Vui như mở hội"
    )

    // Thứ tự xáo cố định: cùng một dãy trên mọi lần mở app / mọi máy
    private val ORDER: List<Int> by lazy { QUOTES.indices.shuffled(Random(1230L)) }

    fun today(): String {
        val nowMs = TrueTime.now()
        val dayNumber = Math.floorDiv(nowMs + localOffsetMs(nowMs), DAY_MS)   // số ngày kể từ 1/1/1970 (giờ máy)
        return QUOTES[ORDER[(dayNumber % QUOTES.size).toInt()]]
    }
}
