package com.mrwind.vn

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================================
//  HƯỚNG DẪN SỬ DỤNG
//  - Nút "?" nhỏ nằm cạnh nút Tải xuống / Thông tin liên hệ ở cuối tab Cài đặt.
//  - Bấm vào mở pop-up gồm 7 thẻ tiêu đề kéo ngang được: Trang chủ, Lịch, Tính năng, Nhắc nhở,
//    Nhật kí, Cài đặt, Khác. Nội dung mỗi thẻ kéo lên xuống; vuốt ngang để đổi thẻ.
//  - Bấm vào mục có chữ "Đi tới ›" để đóng pop-up và nhảy tới đúng tính năng đó
//    (jumpLabel = nhãn của FeatureSearchTarget trong MainActivity.kt, phải khớp từng chữ).
//  - Lần đầu mở app sau khi CÀI MỚI: hỏi "Đọc hướng dẫn sử dụng app chứ?" (xem GuidePromptHelper).
//  Muốn sửa chữ hướng dẫn: chỉ cần sửa danh sách USER_GUIDE_TABS bên dưới.
// =====================================================================================

internal data class GuideEntry(
    val title: String,
    val body: String,
    val steps: List<String> = emptyList(),
    /** Nhãn của FeatureSearchTarget để nhảy tới; null = mục này không có nút "Đi tới". */
    val jumpLabel: String? = null
)

internal data class GuideTab(
    val title: String,
    val intro: String,
    val entries: List<GuideEntry>
)

internal val USER_GUIDE_TABS: List<GuideTab> = listOf(
    // ------------------------------------------------------------------ TRANG CHỦ
    GuideTab(
        title = "Trang chủ",
        intro = "Màn hình chính của app: xem trước và ghim widget, cập nhật thời tiết, xem tóm tắt trong ngày.",
        entries = listOf(
            GuideEntry(
                title = "Hai mục Hôm nay và Widget",
                body = "Đầu Trang chủ có hai mục: “Hôm nay” để xem thời tiết, Bản tin sáng, Hôm nay cần biết; “Widget” để xem trước và ghim widget."
            ),
            GuideEntry(
                title = "Chi tiết thời tiết",
                body = "Chạm vào thẻ thời tiết để mở màn hình chi tiết: dự báo 24 giờ, dự báo 3 ngày, bình minh, hoàng hôn, áp suất và các chỉ số khác."
            ),
            GuideEntry(
                title = "Xem trước widget và chọn kiểu",
                body = "Khung “Xem trước widget” cho bạn xem thử các kiểu widget trước khi ghim ra màn hình chính.",
                steps = listOf(
                    "Chạm vào một chip kiểu, hoặc vuốt ngang khung xem trước để đổi kiểu.",
                    "Dùng ô lọc “Kích thước” và “Chủ đề” để thu hẹp danh sách. Bấm “Xóa lọc” để hiện lại tất cả.",
                    "Nhiều kiểu có tùy chọn ngay dưới khung: Nền hoặc Trong suốt, độ kính, Chữ tối, nút Việc cần làm (kiểu Sự kiện), nút B.đồ mưa (kiểu Việt Nam 3)."
                ),
                jumpLabel = "Ghim Widget"
            ),
            GuideEntry(
                title = "Màu riêng cho widget",
                body = "Chip “Màu riêng” nằm góc phải, cùng hàng với chữ “Xem trước widget”. Dùng để đổi màu nhấn của tất cả widget cùng lúc mà không đổi màu giao diện app.",
                steps = listOf(
                    "Bấm chip “Màu riêng”, chọn một màu trong bảng (cùng bảng màu với Màu chủ đề). Những phần của widget đang dùng màu chủ đề sẽ đổi sang màu bạn chọn, cả ở khung xem trước lẫn widget ngoài màn hình chính.",
                    "Bấm chip lần nữa để tắt và quay lại dùng màu chủ đề.",
                    "Muốn đổi sang màu riêng khác: ấn giữ chip để mở lại bảng màu.",
                    "Áp dụng cho mọi widget, không cần chỉnh từng widget. Màu riêng đã chọn được nhớ lại cho lần bật sau."
                ),
                jumpLabel = "Ghim Widget"
            ),
            GuideEntry(
                title = "Cập nhật thời tiết",
                body = "Bấm thẻ “Cập nhật” để đồng bộ thời tiết mới nhất. Thẻ ghi giờ của lần cập nhật thành công gần nhất. Dữ liệu lấy từ Open-Meteo, bạn có thể đổi nguồn dự báo ở tab Cài đặt.",
                jumpLabel = "Cập nhật thời tiết"
            ),
            GuideEntry(
                title = "Ghim Widget",
                body = "Đưa kiểu widget đang chọn ra màn hình chính điện thoại.",
                steps = listOf(
                    "Chọn kiểu ở khung xem trước.",
                    "Bấm “Ghim Widget”, rồi xác nhận trên màn hình của launcher.",
                    "Nếu launcher không hỗ trợ ghim tự động: nhấn giữ màn hình chính, chọn Tiện ích và tìm app."
                ),
                jumpLabel = "Ghim Widget"
            ),
            GuideEntry(
                title = "Hôm nay cần biết",
                body = "Thẻ tóm tắt trong ngày: Âm lịch, ngày tốt xấu, giờ Hoàng đạo, ngày kỵ (chỉ hiện khi hôm nay hoặc ngày mai là ngày kỵ), sinh nhật hôm nay hoặc sắp tới (trong 30 ngày) và gợi ý theo thời tiết (mưa, dông, nóng, lạnh). Chạm vào một dòng để sang tab liên quan.",
                steps = listOf(
                    "Nút chuông trên thẻ Hôm nay cần biết (sáng là đang bật): gửi 1 lần mỗi ngày về ngày Âm lịch và ngày Hoàng đạo.",
                    "Khi chuông bật và chip “Ngày kỵ” ở tab Lịch bật: mỗi sáng báo nếu hôm nay hoặc ngày mai là ngày Tam Nương, Nguyệt kỵ hoặc Dương công kỵ nhật.",
                    "Biểu tượng chia sẻ ở góc thẻ: chọn “Chia sẻ thẻ” hoặc “Lưu thẻ vào ảnh”."
                ),
                jumpLabel = "Hôm nay cần biết"
            ),
            GuideEntry(
                title = "Bản tin sáng",
                body = "Thẻ riêng nằm phía trên “Hôm nay cần biết”, gom việc cần làm, hóa đơn, sự kiện, mưa, thuốc và thói quen của hôm nay vào một chỗ.",
                steps = listOf(
                    "Việc cần làm hiện hai việc đầu và số việc còn lại. Thuốc cùng tên gộp một dòng, chỉ hiện giờ chưa uống.",
                    "Giờ đã qua có màu cam vàng, giờ sắp tới gần nhất theo màu chủ đề. Chạm vào Việc cần làm hoặc Thuốc để mở đúng mục.",
                    "Nút chuông trên thẻ Bản tin sáng (sáng là đang bật): gửi 1 lần mỗi sáng (5h đến 12h), không có gì cần nhắc thì không gửi.",
                    "Biểu tượng chia sẻ ở góc thẻ: chọn “Chia sẻ thẻ” hoặc “Lưu thẻ vào ảnh” để gửi hoặc lưu thẻ Bản tin sáng."
                ),
                jumpLabel = "Bản tin sáng"
            ),
            GuideEntry(
                title = "Đếm ngược",
                body = "Liệt kê sự kiện, sinh nhật, kỷ niệm và hóa đơn trong 30 ngày tới, kèm số ngày còn lại. Hóa đơn có nút “Đã thanh toán”.",
                jumpLabel = "Đếm ngược"
            )
        )
    ),

    // ------------------------------------------------------------------ LỊCH
    GuideTab(
        title = "Lịch",
        intro = "Lịch tháng dạng lưới có Âm lịch, ngày lễ, ngày tốt và sự kiện của bạn.",
        entries = listOf(
            GuideEntry(
                title = "Lưới lịch tháng",
                body = "Vuốt trái hoặc phải để đổi tháng, bấm “Hôm nay” để quay về ngày hiện tại. Mỗi ô có ngày Dương và ngày Âm (mùng 1 ghi cả tháng). Các chấm màu cho biết Sự kiện, Sinh nhật, Kỷ niệm, Ngày lễ, Hoàng đạo, Tiết khí, Ngày kỵ (Tam Nương, Nguyệt kỵ, Dương công kỵ nhật).",
                steps = listOf(
                    "Chạm vào từng mục ở dưới lưới để ẩn hoặc hiện loại chấm đó. Tắt “Ngày kỵ” thì các dòng kỵ trong “Sự kiện trong tháng” và mục “Ngày kỵ” ở thẻ Hôm nay cần biết cũng ẩn theo.",
                    "Bên dưới lưới có mục “Sự kiện của bạn” (những gì bạn đã thêm) và mục “Sự kiện trong tháng” (ngày lễ, tiết khí, ngày giỗ, Rằm, Mùng 1)."
                ),
                jumpLabel = "Lịch tháng"
            ),
            GuideEntry(
                title = "Tờ lịch xé",
                body = "Chạm vào một ngày để mở tờ lịch của ngày đó: số ngày to, thứ, ngày Âm, ngày Hoàng đạo hay Hắc đạo, giờ Hoàng đạo, ngày lễ, sự kiện và ghi chú.",
                steps = listOf(
                    "Vuốt lên (hoặc bấm “Xé tờ”) để sang ngày sau.",
                    "Vuốt xuống (hoặc bấm “Ngày trước”) để xem ngày trước.",
                    "Nút loa trên tờ lịch bật hoặc tắt âm thanh xé. Chạm vào bông hoa để đổi giữa tự động, hoa đào, hoa mai."
                ),
                jumpLabel = "Lịch tháng"
            ),
            GuideEntry(
                title = "Thêm sự kiện",
                body = "Bấm nút “+” cạnh “Hôm nay”, chọn Sự kiện. Nhập tiêu đề, chọn cả ngày hoặc giờ bắt đầu và kết thúc, chọn lặp lại và thời gian nhắc trước (từ 1 phút đến 30 ngày). Sự kiện không lặp lại sẽ tự xóa sau khi kết thúc.",
                jumpLabel = "Thêm sự kiện"
            ),
            GuideEntry(
                title = "Thêm sinh nhật và kỷ niệm",
                body = "Bấm “+”, chọn Sinh nhật hoặc Kỷ niệm. Nhập tên, chọn ngày theo Dương lịch hoặc Âm lịch (có chọn tháng nhuận) và giờ nhắc. Cả hai tự lặp lại hằng năm; kỷ niệm Âm lịch lặp theo ngày Âm. Bấm “Xem các sinh nhật đã thêm” để sửa hoặc xóa.",
                jumpLabel = "Thêm sinh nhật"
            ),
            GuideEntry(
                title = "Thêm hóa đơn",
                body = "Bấm “+”, chọn Hóa đơn: nhập tên, số tiền (có thể để trống), ngày đến hạn, nhắc trước và giờ nhắc. Quá hạn mà chưa thanh toán, app nhắc mỗi ngày cho đến khi bạn bấm “Đã thanh toán”. Khi đó hóa đơn tự chuyển sang kỳ kế tiếp và có thể tự ghi một khoản chi vào Sổ thu chi.",
                jumpLabel = "Thêm hóa đơn"
            ),
            GuideEntry(
                title = "Tìm ngày tốt",
                body = "Chọn một việc cần làm, nhập ngày sinh và giới tính của người thực hiện, lưới lịch sẽ tô sáng các ngày phù hợp trong tháng (Tốt, Rất tốt) và gợi ý những ngày điểm cao nhất. Bấm “Xóa” để bỏ kết quả. Điểm chỉ mang tính tham khảo, tính theo ngày Hoàng đạo hay Hắc đạo, ngày Âm và tuổi.",
                jumpLabel = "Lịch tháng"
            ),
            GuideEntry(
                title = "Đồng bộ lịch",
                body = "Nút hai mũi tên cạnh “+” cho phép hiện sự kiện từ lịch Google, lịch Xiaomi trên máy hoặc từ file .ics (tối đa 8 MB) thành các chấm trên lưới. App chỉ đọc, không sửa lịch của bạn. Mỗi loại chỉ gắn được một nguồn; muốn đổi thì xóa nguồn cũ trước.",
                jumpLabel = "Lịch tháng"
            )
        )
    ),

    // ------------------------------------------------------------------ TÍNH NĂNG
    GuideTab(
        title = "Tính năng",
        intro = "Nằm trong Tiện ích ở thanh dưới, cùng Nhắc nhở và Nhật kí. Các công cụ tra cứu Âm lịch, tuổi, tử vi, tarot, chiêm tinh, phong thủy và thần số học. Nội dung mang tính tham khảo, giải trí.",
        entries = listOf(
            GuideEntry(
                title = "Tra cứu ngày",
                body = "Đổi qua lại giữa Dương lịch và Âm lịch (năm 1900 đến 2100). Chọn “Dương sang Âm” hoặc “Âm sang Dương”, nhập ngày, tháng, năm (chọn tháng nhuận nếu có) rồi bấm “Tìm kiếm”. Các lần tra được lưu lại, bấm “Xóa lịch sử” để dọn.",
                jumpLabel = "Tra cứu ngày"
            ),
            GuideEntry(
                title = "Tính tuổi",
                body = "Nhập ngày, tháng, năm sinh để biết số tuổi kèm số tháng tính đến hôm nay. Có lịch sử các lần tính.",
                jumpLabel = "Tính tuổi"
            ),
            GuideEntry(
                title = "Tử vi hôm nay",
                body = "Nhập ngày sinh (Dương lịch) và giới tính một lần, từ đó mỗi ngày chỉ cần mở thẻ này. Thẻ cho biết điểm sao hôm nay (trên 5), tuổi và mệnh của bạn, can chi của ngày, quan hệ với ngày, sao chiếu mệnh, giờ hợp tuổi, giờ nên tránh, màu và con số hợp mệnh. Có nút “Tải ảnh” và “Chia sẻ”; bấm “Xóa ngày sinh để nhập lại” khi cần đổi.",
                jumpLabel = "Tử vi hôm nay"
            ),
            GuideEntry(
                title = "Tarot hôm nay",
                body = "Bấm “Rút bài hôm nay” hoặc lắc điện thoại để rút một lá, rồi chạm vào lá bài để lật. Mỗi ngày một lá, mở lại trong ngày vẫn ra đúng lá đó. Kết quả gồm ý nghĩa chung, tình cảm, tiền tài, công việc và lời khuyên (có lá xuôi, lá ngược). Có lịch sử rút bài, tải ảnh và chia sẻ.",
                jumpLabel = "Tarot hôm nay"
            ),
            GuideEntry(
                title = "Giải mã bản đồ sao",
                body = "Dựng bản đồ sao (chiêm tinh) từ lúc bạn sinh.",
                steps = listOf(
                    "Nhập tên (không bắt buộc), ngày sinh, giờ sinh và nơi sinh (gõ tên tỉnh hoặc thành phố; sinh ở nước ngoài thì nhập tọa độ và múi giờ).",
                    "Không nhớ giờ sinh thì chọn “Không rõ giờ sinh”: app bỏ Cung Mọc và 12 nhà.",
                    "Kết quả gồm bộ ba chính, cân bằng nguyên tố, vị trí các hành tinh, 12 nhà, góc chiếu và luận giải chi tiết. Có thể lưu nhiều hồ sơ, tải thẻ ảnh hoặc chia sẻ."
                ),
                jumpLabel = "Giải mã bản đồ sao"
            ),
            GuideEntry(
                title = "Bát Tự (Tứ Trụ)",
                body = "Nhập ngày giờ sinh (Dương hoặc Âm lịch) và giới tính, bấm “Xem Bát Tự” để lập lá số: 4 trụ Năm, Tháng, Ngày, Giờ, tàng can, thập thần, cân bằng Ngũ hành, sức mạnh Nhật chủ và Dụng thần gợi ý. Có thể xem thêm hợp, xung, hình, hại, Đại vận, Lưu niên và Thần sát. Mục “Tùy chọn nâng cao” chỉnh giờ Tý muộn, múi giờ lúc sinh và giờ Mặt Trời thật. App lưu 10 lá số tra gần đây.",
                jumpLabel = "Bát Tự (Tứ Trụ)"
            ),
            GuideEntry(
                title = "Cung phi Bát trạch",
                body = "Nhập ngày sinh và giới tính để biết cung phi, thuộc Đông hay Tây tứ mệnh, 4 hướng tốt, 4 hướng xấu cho cửa chính, giường, bếp, bàn làm việc, cùng màu hợp mệnh.",
                steps = listOf(
                    "Chạm vào một hướng trên la bàn để đọc ý nghĩa.",
                    "“Mở la bàn thật” dùng cảm biến điện thoại: đặt máy nằm ngang, đầu máy hướng ra cửa. Bấm “Giữ hướng” để đóng băng la bàn rồi đặt máy xuống đọc.",
                    "“Thêm người thứ hai” để xem hướng hợp chung của hai người."
                ),
                jumpLabel = "Cung phi Bát trạch"
            ),
            GuideEntry(
                title = "Thần số học",
                body = "Nhập họ tên khai sinh (có dấu cũng được) và ngày sinh Dương lịch, bấm “Xem Thần số học” để biết số đường đời, sứ mệnh, linh hồn, nhân cách, trưởng thành, năm, tháng, ngày cá nhân, 4 đỉnh cao, 4 thách thức và biểu đồ ngày sinh (hệ Pythagoras).",
                jumpLabel = "Thần số học"
            ),
            GuideEntry(
                title = "Kiểm tra MBTI",
                body = "Bài trắc nghiệm tính cách rút gọn 20 câu, trả lời theo thang 5 mức. Kết quả chỉ mang tính tham khảo, giải trí.",
                steps = listOf(
                    "Trả lời hết các câu để xem nhóm tính cách của bạn.",
                    "Bấm “Tải ảnh” hoặc “Chia sẻ” để lưu hoặc gửi kết quả.",
                    "“Làm lại / đổi gói câu hỏi” để làm bài khác."
                ),
                jumpLabel = "Kiểm tra MBTI"
            ),
            GuideEntry(
                title = "Kiểm tra Vận hạn",
                body = "Xem việc dự định có phạm Kim Lâu, Hoang Ốc, Tam Tai hay không, và năm gần nhất không phạm. Tuổi mụ tính theo năm sinh. Nội dung theo quan niệm dân gian, chỉ mang tính tham khảo.",
                steps = listOf(
                    "Chọn việc: Xây nhà (cả 3 hạn theo tuổi chủ nhà), Cưới (Kim Lâu theo tuổi cô dâu, Tam Tai xét cả cô dâu và chú rể) hoặc Làm ăn (Tam Tai).",
                    "Nhập năm sinh (cưới thì nhập hai năm sinh: cô dâu và chú rể) và năm dự định, rồi bấm “Kiểm tra vận hạn”.",
                    "Kết quả hiện từng hạn là Phạm hay Không phạm, kèm cách tính. Dải 6 năm liên tiếp cho biết năm nào ổn.",
                    "Nếu năm đã chọn phạm hạn, app gợi ý năm gần nhất không phạm. Bấm “Tải ảnh” hoặc “Chia sẻ” để lưu hoặc gửi thẻ kết quả."
                ),
                jumpLabel = "Kiểm tra Vận hạn"
            )
        )
    ),

    // ------------------------------------------------------------------ NHẮC NHỞ
    GuideTab(
        title = "Nhắc nhở",
        intro = "Việc cần làm, thu chi, thuốc, thói quen, ngày lễ và cảnh báo thời tiết.",
        entries = listOf(
            GuideEntry(
                title = "Việc cần làm",
                body = "Thêm việc có giờ nhắc. Đúng giờ app hiện pop-up. Việc của hôm nay tự xóa lúc 00:00 ngày hôm sau.",
                steps = listOf(
                    "Ô “Nhập nhanh” hiểu câu tự nhiên, ví dụ “họp 3h chiều mai”, “uống thuốc 7h30 sáng mỗi ngày”, “nộp báo cáo ngày 20/12 9h”.",
                    "Hoặc nhập giờ (0 đến 23), phút và nội dung rồi bấm “Thêm việc cần làm”.",
                    "Nút “Lặp lại / chọn ngày” cho phép chọn ngày khác hoặc lặp hằng ngày, hằng tuần, hằng tháng. Mục “Việc đã lên lịch” liệt kê các việc này.",
                    "Công tắc “Báo như báo thức”: bật thì tới giờ máy sáng màn hình, đổ chuông và rung (kể cả khi để im lặng), có nút Đã xong, Báo lại 5 phút, Tắt."
                ),
                jumpLabel = "Việc cần làm hôm nay"
            ),
            GuideEntry(
                title = "Sổ thu chi",
                body = "Sổ ghi thu chi cá nhân, dữ liệu nằm trên máy và đi theo file sao lưu.",
                steps = listOf(
                    "Bấm “+ Thu” hoặc “+ Chi”: nhập số tiền, chọn danh mục, ngày, ghi chú. Chạm vào một khoản để sửa hoặc xóa.",
                    "Đặt ngân sách cho từng mục đích (Ăn uống, Du lịch...). App báo khi tổng ngân sách vượt thu nhập hoặc khi một khoản chi vượt hạn mức.",
                    "Cuối thẻ có Thống kê, Ngày lương (nhắc lúc 09:00), Khóa sổ (mã PIN 4 số hoặc vân tay) và Đóng sổ (tạm ngừng nhắc lương, dữ liệu vẫn giữ).",
                    "Lắc lì xì dịp Tết xong có thể ghi thẳng vào sổ."
                ),
                jumpLabel = "Sổ thu chi"
            ),
            GuideEntry(
                title = "Thuốc và thói quen",
                body = "Nhắc uống thuốc đúng giờ và theo dõi thói quen hằng ngày. App chỉ nhắc theo thông tin bạn nhập, không thay thế chỉ định của bác sĩ hay dược sĩ.",
                steps = listOf(
                    "“+ Thuốc”: nhập tên thuốc, liều mỗi lần, đơn vị, cách dùng (trước ăn, sau ăn...), các giờ uống, lặp lại (hằng ngày, cách ngày, chọn thứ) và thời gian dùng. Có thể nhập số thuốc còn lại để app tự trừ và báo sắp hết. Bật “Báo thức kêu” để chuông và rung như báo thức.",
                    "Tới giờ bấm “Đã uống”. Không bấm gì sau 60 phút thì liều đó được ghi là Bỏ lỡ.",
                    "“+ Thói quen”: chọn cách tính (đếm số lượng hoặc xong, chưa xong), mục tiêu mỗi ngày, ngày thực hiện và giờ nhắc. App tính chuỗi ngày liên tiếp.",
                    "Mục “Thống kê 7 ngày” cho biết số liều uống đúng, trễ, bỏ lỡ và chuỗi thói quen."
                ),
                jumpLabel = "Thuốc và thói quen"
            ),
            GuideEntry(
                title = "Nhắc ngày lễ và kỷ niệm",
                body = "Có hai công tắc riêng: một cho Rằm và Mùng 1 Âm lịch (mặc định bật), một cho tất cả ngày lễ và kỷ niệm mặc định. Mỗi ngày lễ trong danh sách có thể bật hoặc tắt riêng. App nhắc trước 1 ngày và đúng ngày bằng thông báo và pop-up.",
                jumpLabel = "Nhắc ngày lễ & kỷ niệm"
            ),
            GuideEntry(
                title = "Cảnh báo thời tiết thông minh",
                body = "Gạt công tắc để nhận thông báo buổi sáng và pop-up khi hôm nay có mưa, nắng nóng hoặc chỉ số UV cao. Dòng nhỏ bên dưới tiêu đề cho biết hôm nay đang có cảnh báo nào.",
                jumpLabel = "Cảnh báo thời tiết thông minh"
            )
        )
    ),

    // ------------------------------------------------------------------ NHẬT KÍ
    GuideTab(
        title = "Nhật kí",
        intro = "Nơi viết nhật kí hằng ngày, có thể khóa bằng mã PIN hoặc vân tay.",
        entries = listOf(
            GuideEntry(
                title = "Xem và tìm nhật kí",
                body = "Chọn ngày ở trên cùng (hoặc bấm “Hôm nay”) để xem các nhật kí của ngày đó. Mỗi ngày viết được nhiều nhật kí.",
                steps = listOf(
                    "Bấm dấu “+” để viết nhật kí mới.",
                    "Ấn giữ một thẻ để đổi tên, kéo thẻ sang trái để xóa.",
                    "Dùng ô “Tìm trong nhật kí” để tìm theo tiêu đề hoặc nội dung, bấm kết quả để mở."
                ),
                jumpLabel = "Nhật kí"
            ),
            GuideEntry(
                title = "Viết nhật kí",
                body = "Mỗi nhật kí tối đa 1000 ký tự. Thanh công cụ cho phép:",
                steps = listOf(
                    "Định dạng chữ: in đậm, nghiêng, gạch chân, căn lề, màu chữ, màu nền chữ, cỡ chữ.",
                    "Đổi font, hoặc tải font của bạn lên (.ttf hoặc .otf, tối đa 10 MB, giữ tối đa 5 font).",
                    "Chèn 1 ảnh, chèn 1 khối thời tiết, ghi âm 1 đoạn (tối đa 5 phút).",
                    "Đổi nền: ngẫu nhiên hoặc ảnh của bạn (có thể cắt, căn lại).",
                    "Hoàn tác, Làm lại, rồi bấm “Lưu nhật kí”."
                ),
                jumpLabel = "Nhật kí"
            ),
            GuideEntry(
                title = "Thẻ nhật kí",
                body = "Biến một nhật kí thành ảnh thẻ để tải về hoặc chia sẻ. Nội dung cần dài hơn 20 và không quá 500 ký tự.",
                jumpLabel = "Nhật kí"
            ),
            GuideEntry(
                title = "Khóa nhật kí",
                body = "Tạo mã PIN 4 số cho nhật kí, có thể thêm mở bằng vân tay. Nhập sai 5 lần phải chờ 30 giây. Rời tab Nhật kí là nhật kí tự khóa lại. Quên mã PIN thì chỉ còn cách xóa toàn bộ nhật kí và mã PIN, sau đó khôi phục từ file sao lưu (Cài đặt, Sao lưu và khôi phục).",
                jumpLabel = "Nhật kí"
            )
        )
    ),

    // ------------------------------------------------------------------ CÀI ĐẶT
    GuideTab(
        title = "Cài đặt",
        intro = "Thiết lập thông tin cá nhân, giao diện, vị trí, quyền và sao lưu dữ liệu.",
        entries = listOf(
            GuideEntry(
                title = "Thông tin cá nhân",
                body = "Nhập một lần: họ và tên, ngày sinh, giới tính, sở thích, mô tả ngắn. Đến sinh nhật, app gửi lời chúc mừng. Mục “Tạo mã QR ngân hàng” (chọn ngân hàng, số tài khoản, tên chủ tài khoản) dùng cho widget Mã QR. Thông tin chỉ lưu trên máy và trong file sao lưu.",
                jumpLabel = "Thông tin cá nhân"
            ),
            GuideEntry(
                title = "Màu chủ đề",
                body = "Chọn màu nhấn, áp dụng cho cả app và widget. Muốn widget dùng màu khác với app thì dùng chip “Màu riêng” ở khung Xem trước widget (tab Trang chủ).",
                jumpLabel = "Màu chủ đề"
            ),
            GuideEntry(
                title = "Giao diện, Hiệu ứng và Nhạc nền",
                body = "Tùy chỉnh cách app hiển thị và âm thanh.",
                steps = listOf(
                    "Nền ứng dụng: Hệ thống, Sáng, Tối hoặc Amoled.",
                    "Bật hoặc tắt hiệu ứng thời tiết trong nền app. Hiệu ứng có 2 mức: Thường và HD (đẹp hơn nhưng tốn pin hơn).",
                    "Nhạc nền trong ứng dụng: bật tắt và chỉnh âm lượng.",
                    "Nhắc điểm danh mỗi ngày: chọn giờ nhắc, app chỉ nhắc khi hôm đó bạn chưa mở app.",
                    "Widget tự động cập nhật sau: 30 phút, 1 giờ (mặc định) hoặc 2 giờ. Các kiểu có hiệu ứng theo giờ luôn tự cập nhật riêng."
                ),
                jumpLabel = "Giao diện, Hiệu ứng & Nhạc nền ứng dụng"
            ),
            GuideEntry(
                title = "Hình nền và màn hình khóa",
                body = "Đổi nền trong app và đưa thông tin lên hình nền khóa của máy.",
                steps = listOf(
                    "Ảnh nền của bạn: chọn ảnh từ máy hoặc từ “Kho ảnh theo chủ đề”, chỉnh được độ mờ. Muốn bật lại hiệu ứng thời tiết thì tắt ảnh nền trước.",
                    "“Thông tin trên màn hình khóa”: bật để tạo hình nền khóa có lịch Dương và Âm. Hình nền khóa hiện tại sẽ được thay.",
                    "Có thể chọn hiện thời tiết và vị trí, mã QR ngân hàng, câu quote, đổi ảnh, màu thẻ, vị trí và hiệu ứng."
                )
            ),
            GuideEntry(
                title = "Vị trí cập nhật thời tiết",
                body = "Mặc định app lấy thời tiết theo GPS. Tắt “Tự động theo vị trí hiện tại (GPS)” để tự nhập tên một địa điểm bất kỳ (ví dụ Đà Lạt) rồi bấm “Tìm” và chọn kết quả. “Tự động cập nhật GPS khi mở app” tắt thì chỉ cập nhật khi bạn bấm làm mới.",
                jumpLabel = "Vị trí cập nhật thời tiết"
            ),
            GuideEntry(
                title = "Nguồn thời tiết",
                body = "Chọn mô hình dự báo: Tự động (khuyên dùng), ECMWF (Châu Âu), GFS (Mỹ), ICON (Đức), JMA (Nhật Bản), GEM (Canada) hoặc CMA (Trung Quốc). Chọn xong app tự tải lại thời tiết. Nguồn đã chọn không có dữ liệu cho vị trí của bạn thì app tự dùng chế độ Tự động.",
                jumpLabel = "Nguồn thời tiết"
            ),
            GuideEntry(
                title = "Quyền",
                body = "Nơi bật lại các quyền nếu lúc đầu bạn bỏ qua: Thông báo (nhắc việc, sinh nhật, cảnh báo thời tiết), Vị trí, Không hạn chế pin và Tự khởi chạy (máy Xiaomi, Oppo, Vivo... cần bật thủ công). Các quyền này giúp thời tiết và nhắc việc không bị hệ thống tắt ngầm.",
                jumpLabel = "Quyền"
            ),
            GuideEntry(
                title = "Sao lưu và khôi phục",
                body = "Lưu cài đặt, thông tin cá nhân, lịch sử, sinh nhật, kỷ niệm, điểm danh, huy hiệu... ra một file để không mất dữ liệu khi đổi điện thoại.",
                steps = listOf(
                    "“Sao lưu” tạo file, “Khôi phục” nạp lại từ file.",
                    "“Tự động sao lưu 7 ngày/lần” lưu vào thư mục Download, chỉ giữ 1 file mới nhất.",
                    "Nhật kí có phần sao lưu riêng (kèm ảnh nền). Cần mở khóa tab Nhật kí trước khi sao lưu.",
                    "Chuyển máy: cài app trên điện thoại mới, vào thẻ này và bấm “Khôi phục”. File có thông tin cá nhân nên hãy giữ cẩn thận."
                ),
                jumpLabel = "Sao lưu và khôi phục"
            ),
            GuideEntry(
                title = "Báo cáo lỗi và đề xuất",
                body = "Chọn “Báo cáo lỗi” hoặc “Đề xuất”, nhập nội dung rồi bấm “Gửi qua Email”. App mở trình gửi mail kèm thông tin phiên bản và thiết bị.",
                jumpLabel = "Báo cáo lỗi và đề xuất"
            )
        )
    ),

    // ------------------------------------------------------------------ KHÁC
    GuideTab(
        title = "Khác",
        intro = "Các nút trên thanh đầu màn hình và các nút nhỏ ở cuối tab Cài đặt.",
        entries = listOf(
            GuideEntry(
                title = "🔍 Tìm tính năng",
                body = "Bấm nút kính lúp rồi gõ tên hoặc từ khóa của tính năng (không cần gõ dấu). Chạm vào kết quả để nhảy tới đúng tab và đúng thẻ. Chỉ có một kết quả thì bấm tìm là nhảy luôn."
            ),
            GuideEntry(
                title = "≡ Menu công cụ",
                body = "Nút ba gạch mở bảng các công cụ nhanh: Gợi ý món ăn, Số may mắn, Tung đồng xu, Tối ưu hóa ứng dụng, Chia sẻ thẻ thời tiết, Điểm danh và huy hiệu. Từ mùng 1 đến mùng 5 Tết có thêm Lắc lì xì và Rút xăm đầu năm. Từng công cụ được mô tả ngay bên dưới."
            ),
            GuideEntry(
                title = "Gợi ý món ăn",
                body = "Chưa biết ăn hay uống gì? Bấm nút, app quay vài giây rồi chọn ngẫu nhiên một món ăn hoặc thức uống kèm lời chúc. Dùng mỗi ngày để tích huy hiệu Ăn uống.",
                jumpLabel = "Gợi ý món ăn"
            ),
            GuideEntry(
                title = "Số may mắn",
                body = "Mỗi ngày một lần: app quay ra con số may mắn (01 đến 99), màu may mắn và 1 đến 2 việc nên làm. Mở lại trong ngày vẫn hiện đúng kết quả đó. Bấm mỗi ngày liên tục để tích huy hiệu Thần số may mắn.",
                jumpLabel = "Số may mắn"
            ),
            GuideEntry(
                title = "Tung đồng xu",
                body = "Cần quyết định “có hay không”? Bấm nút để tung đồng xu, kết quả là “Có” hoặc “Không” kèm một câu nhắn vui.",
                jumpLabel = "Tung đồng xu"
            ),
            GuideEntry(
                title = "Tối ưu hóa ứng dụng",
                body = "Bấm để app rà soát và đồng bộ lại báo thức việc cần làm, nhắc nhở ngày mới và lịch Âm, cùng trạng thái widget. Dùng khi thấy nhắc việc hoặc widget cập nhật chậm.",
                jumpLabel = "Tối ưu hóa ứng dụng"
            ),
            GuideEntry(
                title = "Chia sẻ thẻ thời tiết",
                body = "Tạo ảnh thẻ thời tiết để gửi bạn bè (cần có dữ liệu thời tiết trước, hãy bấm Cập nhật nếu chưa có).",
                steps = listOf(
                    "“Đổi nền” và “Đổi câu chúc” để đổi ngẫu nhiên từng phần.",
                    "“Ảnh của bạn” để dùng ảnh riêng làm nền (có thể cắt, căn lại), “Nhập câu chúc” để tự viết lời chúc.",
                    "Bấm “Tải về” hoặc “Chia sẻ”."
                ),
                jumpLabel = "Chia sẻ thẻ thời tiết"
            ),
            GuideEntry(
                title = "Điểm danh và Huy hiệu",
                body = "App tự điểm danh khi bạn mở lần đầu trong ngày. Có 9 nhóm huy hiệu (Điểm danh, Cảm xúc, Ăn uống, Dậy sớm, Quan tâm người khác, Tử vi, Nhật kí, Số may mắn, Mùng 1 Tết), tổng cộng 47 huy hiệu.",
                steps = listOf(
                    "Quên đúng 1 ngày thì dùng “Điểm danh bù”: 3 lượt mỗi tháng, tăng dần khi đạt các mốc điểm danh lớn.",
                    "Các nhóm tính chuỗi khác có “Nối chuỗi” riêng, 3 lượt mỗi tháng, mỗi mốc đạt được thêm 1 lượt.",
                    "Huy hiệu đã đạt được giữ vĩnh viễn, chỉ mất khi bấm “Reset chuỗi”. Riêng huy hiệu Quan tâm người khác bị thu hồi nếu bạn xóa bớt sinh nhật.",
                    "Ấn giữ một huy hiệu để xem trước hiệu ứng, bấm “Chia sẻ thành tích” để gửi bạn bè."
                ),
                jumpLabel = "Điểm danh & Huy hiệu"
            ),
            GuideEntry(
                title = "🧧 Lắc lì xì và 🎋 Rút xăm đầu năm",
                body = "Chỉ xuất hiện trong menu từ mùng 1 đến mùng 5 Tết. Lắc điện thoại (hoặc bấm nút) để nhận lì xì ngẫu nhiên hoặc rút một quẻ xăm vui đầu năm. Quẻ xăm có thể chia sẻ. Số tiền lì xì có thể ghi vào Sổ thu chi."
            ),
            GuideEntry(
                title = "😊 Cảm xúc hiện tại",
                body = "Chọn cảm xúc của bạn lúc này trong 12 trạng thái (Vui, Buồn, Muốn khóc, Bệnh, Đang yêu, Tức giận, Thản nhiên, Lo lắng, Mệt mỏi, Ngạc nhiên, Vỡ òa, Căng thẳng). Có thể đổi lại trong ngày. App lưu thành nhật ký tâm trạng, vẽ biểu đồ, đánh giá theo tháng và so sánh tâm trạng của bạn lúc trời mưa với lúc không mưa. Ghi mỗi ngày để tích huy hiệu Cảm xúc.",
                jumpLabel = "Cảm xúc hiện tại"
            ),
            GuideEntry(
                title = "Hiệu ứng dịp đặc biệt",
                body = "Nền app tự đổi hiệu ứng vào dịp lễ: Tết, Giáng sinh (15/12 đến 25/12) và sinh nhật của bạn.",
                steps = listOf(
                    "Hiệu ứng sinh nhật lấy ngày sinh từ Thông tin cá nhân, hiện đúng một ngày."
                )
            ),
            GuideEntry(
                title = "Nút Tải xuống",
                body = "Nút mũi tên xuống ở cuối tab Cài đặt dùng để kiểm tra phiên bản mới. Có bản mới thì app hiện pop-up cập nhật để tải và cài; chưa có thì báo bạn đang dùng bản mới nhất.",
                jumpLabel = "Tải xuống phiên bản mới"
            ),
            GuideEntry(
                title = "Nút Thông tin liên hệ",
                body = "Nút hình người ở cuối tab Cài đặt: mở thông tin tác giả Mr.Wind với liên kết Facebook, Xiaomi Community và mục ủng hộ qua mã QR.",
                jumpLabel = "Thông tin liên hệ"
            ),
            GuideEntry(
                title = "Nút Hướng dẫn sử dụng",
                body = "Chính là nút dấu “?” nhỏ ở cuối tab Cài đặt, cạnh hai nút trên. Bấm vào để mở lại bảng hướng dẫn này bất cứ lúc nào."
            )
        )
    )
)

// ---------------------------------------------------------------------------------------
//  POP-UP HƯỚNG DẪN
// ---------------------------------------------------------------------------------------

/**
 * Nội dung pop-up hướng dẫn (đặt bên trong LiquidGlassPopupSurface).
 * - Hàng 7 thẻ tiêu đề ở trên cùng kéo ngang được; chạm một thẻ hoặc vuốt ngang nội dung để đổi thẻ.
 * - Nội dung mỗi thẻ kéo lên xuống. Nút OK ở dưới cùng để đóng.
 * - [onJump] nhận nhãn của FeatureSearchTarget (mục có chữ "Đi tới ›").
 */
@Composable
internal fun UserGuidePopupContent(
    palette: AdaptivePalette,
    accent: Color,
    onClose: () -> Unit,
    onJump: (String) -> Unit
) {
    val tabs = USER_GUIDE_TABS
    var selectedPage by remember { mutableStateOf(0) }
    val tabListState = rememberLazyListState()
    // Pop-up cao khoảng 60% màn hình, phần nội dung ở giữa cuộn được
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val pagerHeight = (screenHeightDp * 0.58f).dp

    // Vuốt nội dung sang thẻ khác thì cuộn hàng tiêu đề để thẻ đang chọn luôn nằm trong tầm nhìn
    LaunchedEffect(selectedPage) {
        tabListState.animateScrollToItem((selectedPage - 1).coerceAtLeast(0))
    }

    Column(modifier = Modifier.padding(top = 18.dp, bottom = 16.dp)) {
        Text(
            text = "Hướng dẫn sử dụng",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            state = tabListState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(tabs.size) { index ->
                val selected = selectedPage == index
                GlassPillButton(
                    onClick = { selectedPage = index },
                    accentColor = accent,
                    palette = palette,
                    style = if (selected) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    labelTextStyle = false
                ) {
                    Text(
                        text = tabs[index].title,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accent else palette.popupTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Vuốt ngang trên nội dung để sang thẻ kế bên (trái = thẻ sau, phải = thẻ trước)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pagerHeight)
                .pointerInput(tabs.size) {
                    var dragSum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragSum = 0f },
                        onDragEnd = {
                            if (dragSum < -90f) selectedPage = (selectedPage + 1).coerceAtMost(tabs.size - 1)
                            else if (dragSum > 90f) selectedPage = (selectedPage - 1).coerceAtLeast(0)
                            dragSum = 0f
                        },
                        onDragCancel = { dragSum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragSum += dragAmount }
                    )
                }
        ) {
            // key: mỗi thẻ có vị trí cuộn riêng, đổi thẻ thì bắt đầu từ đầu
            androidx.compose.runtime.key(selectedPage) {
                GuidePage(
                    tab = tabs[selectedPage],
                    palette = palette,
                    accent = accent,
                    onJump = onJump
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        GlassPopupFilledButton(
            palette = palette,
            onClick = onClose,
            cornerRadius = 16.dp,
            containerColor = accent,
            contentColor = palette.onAccentText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
        ) {
            Text(text = "OK", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GuidePage(
    tab: GuideTab,
    palette: AdaptivePalette,
    accent: Color,
    onJump: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 6.dp)
    ) {
        item {
            Text(
                text = tab.intro,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = palette.popupTextSecondary
            )
            if (tab.entries.any { it.jumpLabel != null }) {
                Text(
                    text = "Chạm vào mục có chữ “Đi tới ›” để nhảy tới tính năng đó.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        items(tab.entries) { entry ->
            GuideEntryCard(
                entry = entry,
                palette = palette,
                accent = accent,
                onJump = onJump
            )
        }
    }
}

@Composable
private fun GuideEntryCard(
    entry: GuideEntry,
    palette: AdaptivePalette,
    accent: Color,
    onJump: (String) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val jump = entry.jumpLabel
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.liquidGlassBrush)
            .border(1.1.dp, palette.liquidGlassBorder, shape)
            .then(if (jump != null) Modifier.clickable { onJump(jump) } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.title,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.popupTextPrimary
            )
            if (jump != null) {
                Text(
                    text = "Đi tới ›",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.body,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.popupTextSecondary
        )
        entry.steps.forEach { step ->
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "•  " + step,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = palette.popupTextSecondary
            )
        }
    }
}

// ---------------------------------------------------------------------------------------
//  NÚT "?" Ở CUỐI TAB CÀI ĐẶT (cùng kiểu với nút Tải xuống / Thông tin liên hệ)
// ---------------------------------------------------------------------------------------

@Composable
internal fun BottomGuideCircleButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Hướng dẫn sử dụng",
    modifier: Modifier = Modifier
) {
    val pulse: State<Float> = if (isActive) {
        val transition = rememberInfiniteTransition(label = "bottom_guide_icon_anim")
        transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "guide_icon_pulse"
        )
    } else {
        FLOAT_ONE
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(36.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "?",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.accentText(accentColor),
                    modifier = Modifier.graphicsLayer {
                        scaleX = pulse.value
                        scaleY = pulse.value
                    }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
//  HỎI ĐỌC HƯỚNG DẪN LẦN ĐẦU MỞ APP SAU KHI CÀI
// ---------------------------------------------------------------------------------------

internal object GuidePromptHelper {
    private const val PREFS = "guide_prefs"
    private const val KEY_PROMPT_SHOWN = "first_run_prompt_shown"

    /**
     * true  = chỉ hỏi khi CÀI MỚI (cập nhật đè lên bản cũ thì không hỏi).
     * false = hỏi cả người đang dùng bản cũ, đúng 1 lần sau khi cập nhật lên bản có hướng dẫn.
     * Khi thử máy của bạn: cài đè bản cũ sẽ KHÔNG thấy hỏi, hãy gỡ app rồi cài lại (hoặc tạm đặt false).
     */
    private const val ONLY_FRESH_INSTALL = true

    fun shouldPrompt(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_PROMPT_SHOWN, false)) return false
        if (!ONLY_FRESH_INSTALL) return true
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            // Cài mới: thời điểm cài và thời điểm cập nhật gần như trùng nhau
            info.lastUpdateTime - info.firstInstallTime < 60_000L
        } catch (e: Exception) {
            false
        }
    }

    fun markShown(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PROMPT_SHOWN, true).apply()
    }
}
