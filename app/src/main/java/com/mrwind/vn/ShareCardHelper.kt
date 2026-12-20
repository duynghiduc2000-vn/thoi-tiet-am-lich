package com.mrwind.vn

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.net.Uri
import android.media.ExifInterface
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Thông số ngẫu nhiên của một thẻ ảnh: nền + câu chúc + vị trí hoa văn. */
data class ShareCardSpec(
    val themeIndex: Int,
    val greeting: String,
    val decorSeed: Int,
    val styleIndex: Int = 0
)

/** Nội dung thẻ "Hôm nay cần biết" (dùng cho cả thẻ trên Trang chủ và ảnh chia sẻ). */
data class TodayCardData(
    val solarLabel: String,
    val location: String,
    val weatherLine: String,
    val lunarLine: String,
    val dayLine: String,
    val hoursLine: String,
    val todoLine: String,
    val birthdayLine: String? = null,
    val tipLine: String? = null,
    /** Dòng "Ngày kỵ" (hôm nay / ngày mai). null = không phải ngày kỵ nên không vẽ. */
    val kyLine: String? = null
)

/** Nội dung thẻ "Bản tin sáng". [rows] = (nhãn kèm emoji, nội dung). */
data class MorningBriefCardData(
    val solarLabel: String,
    val location: String,
    val summaryLine: String,
    val rows: List<Pair<String, String>>
)

/** Nội dung thẻ ảnh "Kiểm tra Vận hạn" (Kim Lâu, Hoang Ốc, Tam Tai). */
data class VanHanCardData(
    val subtitle: String,
    val summaryLine: String,
    val rows: List<Pair<String, String>>
)

/**
 * Nội dung thẻ "Tử vi / Can chi hằng ngày". Cố ý KHÔNG chứa ngày sinh đầy đủ
 * để người dùng yên tâm khi chia sẻ ảnh.
 */
data class TuViCardData(
    val dateLabel: String,
    val lunarLabel: String,
    val ownerLine: String,
    val stars: Int,
    val verdict: String,
    val verdictColor: Int,
    val advice: String,
    val rows: List<Pair<String, String>>
)

/** Một trụ trên thẻ ảnh Bát Tự. stemElement / branchElement: 0 Mộc, 1 Hỏa, 2 Thổ, 3 Kim, 4 Thủy. */
data class BatTuCardPillar(
    val label: String,
    val stemHan: String,
    val stemName: String,
    val branchHan: String,
    val branchName: String,
    val stemElement: Int,
    val branchElement: Int,
    val napAm: String,
    val god: String
)

/**
 * Nội dung thẻ "Bát Tự (Tứ Trụ)". Cố ý KHÔNG chứa ngày giờ sinh đầy đủ
 * để người dùng yên tâm khi chia sẻ ảnh.
 */
data class BatTuCardData(
    val ownerLine: String,
    val monthLine: String,
    val pillars: List<BatTuCardPillar>,
    val rows: List<Pair<String, String>>
)

/** Một ô hướng trên la bàn của thẻ Cung phi. good: sao tốt (xanh) hay xấu (đỏ). */
data class CungPhiCardCell(val direction: String, val star: String, val good: Boolean)

/**
 * Nội dung thẻ "Cung phi Bát trạch". cells gồm 8 ô theo thứ tự hàng: Tây Bắc, Bắc, Đông Bắc, Tây, Đông, Tây Nam, Nam, Đông Nam
 * (ô giữa là cung phi). Cố ý KHÔNG chứa ngày sinh đầy đủ.
 */
data class CungPhiCardData(
    val ownerLine: String,
    val yearLine: String,
    val trigramHan: String,
    val trigramLine: String,
    val cells: List<CungPhiCardCell>,
    val rows: List<Pair<String, String>>,
    /** true: vẽ la bàn hình tròn; false: la bàn dạng lưới 3x3. */
    val round: Boolean = false
)

/** Nội dung thẻ ảnh "Thần số học". */
data class NumerologyCardData(
    val ownerLine: String,
    val dateLine: String,
    val lifePath: Int,
    val lifePathTitle: String,
    /** 4 con số cốt lõi: (nhãn, số). */
    val core: List<Pair<String, String>>,
    /** Năm / tháng / ngày cá nhân: (nhãn, số). */
    val cycles: List<Pair<String, String>>,
    /** Số lần xuất hiện của từng chữ số trong biểu đồ ngày sinh, theo thứ tự 3 6 9 / 2 5 8 / 1 4 7. */
    val gridCounts: List<Int>,
    val gridDigits: List<Int>,
    val rows: List<Pair<String, String>>
)

/** Nội dung thẻ ảnh "Tarot hôm nay" (một lá, lời giải chung cho tình cảm / tiền tài / công việc). */
data class TarotShareData(
    val dateLabel: String,
    val cardId: Int,
    val reversed: Boolean,
    val cardName: String,
    val orientation: String,
    val keyword: String,
    val overview: String,
    val rows: List<Pair<String, String>>,
    val advice: String
)

/**
 * Tạo thẻ ảnh chia sẻ (thời tiết + ngày âm + câu chúc) bằng Canvas, không cần thư viện ngoài.
 * Kích thước 1080x1350 (tỉ lệ 4:5) - hiển thị đẹp trên Zalo / Messenger.
 */
object ShareCardHelper {
    private const val W = 1080
    private const val H = 1350

    private class Theme(val top: Int, val bottom: Int, val glow: Int)

    // Mọi nền đều đủ tối/đậm để chữ trắng luôn dễ đọc
    private val THEMES = listOf(
        Theme(0xFF1E3C72.toInt(), 0xFF2A5298.toInt(), 0xFF7FB3FF.toInt()), // xanh biển đêm
        Theme(0xFF0F2027.toInt(), 0xFF2C7A8C.toInt(), 0xFF6FE3E1.toInt()), // xanh ngọc sâu
        Theme(0xFF3A1C71.toInt(), 0xFFD76D77.toInt(), 0xFFFFC3A0.toInt()), // tím - hồng hoàng hôn
        Theme(0xFF134E5E.toInt(), 0xFF2E8B57.toInt(), 0xFFA8F0B5.toInt()), // xanh rừng
        Theme(0xFFB24592.toInt(), 0xFFF15F79.toInt(), 0xFFFFD1DC.toInt()), // hồng cánh sen
        Theme(0xFF283E51.toInt(), 0xFF4B79A1.toInt(), 0xFFBFD7FF.toInt()), // xám xanh mưa
        Theme(0xFFCC5333.toInt(), 0xFFE8913A.toInt(), 0xFFFFE29A.toInt()), // cam nắng ấm
        Theme(0xFF41295A.toInt(), 0xFF2F0743.toInt(), 0xFFC9A7FF.toInt()), // tím đêm
        Theme(0xFF0B486B.toInt(), 0xFF3B8686.toInt(), 0xFFCFF09E.toInt()), // xanh lam - bạc hà
        Theme(0xFF8E2DE2.toInt(), 0xFF4A00E0.toInt(), 0xFFE0C3FC.toInt()), // tím điện
        Theme(0xFF232526.toInt(), 0xFF414345.toInt(), 0xFFB0BEC5.toInt()), // than chì
        Theme(0xFF0F0C29.toInt(), 0xFF302B63.toInt(), 0xFF8E9EFF.toInt()), // chàm nửa đêm
        Theme(0xFF1D4350.toInt(), 0xFFA43931.toInt(), 0xFFFFB199.toInt()), // ngọc - đỏ gạch
        Theme(0xFF16222A.toInt(), 0xFF3A6073.toInt(), 0xFF9FD3E8.toInt()), // xám bão
        Theme(0xFF642B73.toInt(), 0xFFC6426E.toInt(), 0xFFFFC0D9.toInt()), // mận hồng
        Theme(0xFF004E92.toInt(), 0xFF000428.toInt(), 0xFF5DA9FF.toInt()), // đại dương sâu
        Theme(0xFF0B6E4F.toInt(), 0xFF093028.toInt(), 0xFF8DF5C8.toInt()), // lục bảo
        Theme(0xFFB3541E.toInt(), 0xFF5B1F0F.toInt(), 0xFFFFC38A.toInt()), // than hồng
        Theme(0xFF4A1942.toInt(), 0xFFC2185B.toInt(), 0xFFFFA7C7.toInt()), // quả mọng
        Theme(0xFF8A2387.toInt(), 0xFFE94057.toInt(), 0xFFFFD0A6.toInt()), // tím - đỏ rực
        Theme(0xFF0A2342.toInt(), 0xFF2CA58D.toInt(), 0xFFB8F2E6.toInt()), // đêm - bạc hà
        Theme(0xFF3D348B.toInt(), 0xFF7678ED.toInt(), 0xFFD6D3FF.toInt())  // tím phiên
    )

    /** Số kiểu hiệu ứng nền (xem [drawDecor]). */
    private const val STYLE_COUNT = 15

    private val GREETINGS_MORNING = listOf(
        "Chào buổi sáng! Chúc bạn một ngày mới thật nhiều năng lượng và niềm vui.",
        "Sáng nay nắng đẹp, mong mọi điều tốt lành sẽ đến với bạn.",
        "Một ngày mới bắt đầu rồi, cười thật tươi và cùng cố gắng nhé!",
        "Chúc bạn buổi sáng bình yên, làm việc hiệu quả và gặp nhiều may mắn.",
        "Thức dậy với tâm trạng tốt, hôm nay sẽ là một ngày tuyệt vời!",
        "Chúc bạn khởi đầu ngày mới thật nhẹ nhàng và đầy hứng khởi."
    )
    private val GREETINGS_NOON = listOf(
        "Trưa rồi, nhớ ăn uống đầy đủ và nghỉ ngơi một chút nhé!",
        "Chúc bạn buổi trưa vui vẻ, nạp đầy năng lượng cho buổi chiều.",
        "Dù bận rộn đến đâu cũng nhớ dành thời gian chăm sóc bản thân nhé.",
        "Buổi trưa an lành, chúc bạn bữa cơm ngon miệng và giấc ngủ ngắn thật ngon."
    )
    private val GREETINGS_AFTERNOON = listOf(
        "Chúc bạn buổi chiều thật dễ chịu và mọi việc đều suôn sẻ.",
        "Chiều rồi, cố thêm chút nữa là hoàn thành một ngày tuyệt vời!",
        "Chúc bạn một buổi chiều thảnh thơi, nhẹ nhàng như làn gió.",
        "Mệt thì nghỉ một chút, uống ly nước rồi lại tiếp tục nhé!"
    )
    private val GREETINGS_EVENING = listOf(
        "Chúc bạn buổi tối ấm áp bên gia đình và những người thân yêu.",
        "Một ngày dài đã qua, chúc bạn buổi tối thật thư giãn.",
        "Tối rồi, gác lại lo toan và tận hưởng chút bình yên nhé!",
        "Chúc bạn buổi tối vui vẻ, bình an và nhiều niềm vui."
    )
    private val GREETINGS_NIGHT = listOf(
        "Khuya rồi, ngủ sớm để mai thức dậy thật tươi nhé. Ngủ ngon!",
        "Chúc bạn đêm an lành và những giấc mơ thật đẹp.",
        "Bỏ lại mọi lo âu, đi ngủ thôi. Hẹn gặp lại bạn vào sáng mai!",
        "Đêm yên tĩnh, chúc bạn một giấc ngủ thật sâu và bình yên."
    )
    private val GREETINGS_RAIN = listOf(
        "Trời có mưa, nhớ mang áo mưa và giữ ấm nhé!",
        "Mưa rơi nhẹ nhàng, chúc bạn một ngày bình yên dù ngoài trời ẩm ướt.",
        "Ngày mưa thật hợp để uống ly trà nóng. Đi đường cẩn thận nhé!"
    )
    private val GREETINGS_HOT = listOf(
        "Trời nóng lắm, nhớ uống đủ nước và tránh nắng nhé!",
        "Nắng gắt thế này, bạn nhớ che chắn kỹ khi ra đường nha."
    )

    // ----- Câu chúc vui theo thời tiết / nhiệt độ (phong cách "meme" nhẹ nhàng) -----
    private val FUNNY_COLD = listOf(
        "Lạnh thế này, chăn ấm đệm êm mới là chân ái 🥶",
        "Trời rét như đang ở trong tủ lạnh. Nhớ mặc ấm nha!",
        "Lạnh đến mức chỉ muốn dính chặt với cái chăn. Ai cứu tui với!",
        "Hôm nay lạnh, ly trà nóng là người bạn tốt nhất."
    )
    private val FUNNY_COOL = listOf(
        "Trời se se lạnh, hợp để cuộn mình trong chăn thêm 5 phút nữa.",
        "Thời tiết mát mẻ, làm gì cũng thấy dễ chịu và vui hơn.",
        "Gió mát thế này, không đi cà phê thì phí cả một ngày."
    )
    private val FUNNY_WARM = listOf(
        "Trời nóng nóng, nhớ uống nước kẻo cạn pin giữa ngày.",
        "Nóng nhẹ thôi mà mồ hôi cứ chảy như chạy marathon.",
        "Hôm nay trời nóng, quạt máy đang làm việc hết công suất."
    )
    private val FUNNY_SCORCH = listOf(
        "Nóng như rang, ở nhà bật điều hòa là chân ái 🥵",
        "Trời nóng thế này, ra đường là tự động có thêm chức năng nướng.",
        "Nắng gắt đến mức mặt trời cũng muốn xin nghỉ phép.",
        "Nóng chảy cả người. Kem và nước mát mau tới giúp!"
    )
    private val FUNNY_RAIN = listOf(
        "Mưa rồi, nằm chăn ăn mì tôm là hết ý 🌧️",
        "Trời mưa, đi làm thì khổ, ở nhà thì sướng. Chọn đi!",
        "Mưa thế này, nhớ mang áo mưa kẻo thành chuột lột nha.",
        "Mưa rơi tí tách, cà phê nóng và nhạc chill là đủ.",
        "Ngày mưa dễ buồn ngủ, nhưng deadline thì không buồn đâu nhé."
    )
    private val FUNNY_THUNDER = listOf(
        "Có sấm chớp, tránh đứng dưới gốc cây và đi đường cẩn thận nha ⚡",
        "Trời nổi giông, cứ ở trong nhà cho an toàn nhé ⛈️"
    )
    private val FUNNY_FOG = listOf(
        "Sương mù dày đặc, đi đường chậm lại, đừng vội nha 🌫️",
        "Trời mù mịt như phim kinh dị, nhớ bật đèn khi đi đường."
    )
    private val FUNNY_CLOUDY = listOf(
        "Trời âm u, tâm trạng đừng u theo nha ☁️",
        "Mây kéo đầy trời, hợp để ngủ nướng hơn là chạy deadline.",
        "Trời nhiều mây, uống ly trà sữa cho tươi lại nào."
    )
    private val FUNNY_SUNNY = listOf(
        "Nắng đẹp thế này, không chụp tấm hình thì phí lắm ☀️",
        "Trời đẹp rực rỡ, mặc kệ deadline, ra ngoài hít thở tí đã.",
        "Nắng lên rồi, nhớ chống nắng kẻo thành cục than nha.",
        "Hôm nay nắng đẹp, tâm trạng cũng phải đẹp theo!"
    )
    private val FUNNY_CLEAR_NIGHT = listOf(
        "Trời quang sao sáng, ngắm một chút rồi đi ngủ nhé 🌙",
        "Đêm đẹp thế này, nhưng ngủ sớm vẫn là đẳng cấp."
    )

    private fun isRainCode(code: Int) = code in 51..67 || code in 80..82 || code in 95..99

    private fun parseTemp(text: String): Int? =
        Regex("-?\\d+").find(text)?.value?.toIntOrNull()

    private fun vnHour(): Int =
        Calendar.getInstance(AppTz.local()).get(Calendar.HOUR_OF_DAY)

    private fun greetingPool(weather: WeatherCache): List<String> {
        val minutes = Calendar.getInstance(AppTz.local()).let {
            it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
        }
        val timePool = when {
            minutes in (6 * 60) until (11 * 60) -> GREETINGS_MORNING
            minutes in (11 * 60) until (14 * 60) -> GREETINGS_NOON
            minutes in (14 * 60) until (18 * 60) -> GREETINGS_AFTERNOON
            minutes in (18 * 60) until (21 * 60 + 30) -> GREETINGS_EVENING
            else -> GREETINGS_NIGHT
        }
        val pool = timePool.toMutableList()
        val code = weather.weatherCode
        val isDay = minutes in (6 * 60) until (18 * 60)

        // Theo kiểu thời tiết
        if (isRainCode(code)) {
            pool += GREETINGS_RAIN
            pool += FUNNY_RAIN
        }
        if (code in 95..99) pool += FUNNY_THUNDER
        if (code == 45 || code == 48) pool += FUNNY_FOG
        if (code == 2 || code == 3) pool += FUNNY_CLOUDY
        if (code == 0 || code == 1) pool += if (isDay) FUNNY_SUNNY else FUNNY_CLEAR_NIGHT

        // Theo nhiệt độ hiện tại (khoảng 24-30 độ là dễ chịu nên không thêm câu riêng)
        val temp = parseTemp(weather.currentTemp)
        if (temp != null) {
            when {
                temp <= 17 -> pool += FUNNY_COLD
                temp in 18..23 -> pool += FUNNY_COOL
                temp in 31..34 -> pool += FUNNY_WARM
                temp >= 35 -> {
                    pool += GREETINGS_HOT
                    pool += FUNNY_SCORCH
                }
            }
        }
        return pool
    }

    private fun pickGreeting(weather: WeatherCache, previousGreeting: String?): String {
        val pool = greetingPool(weather)
        var greeting: String
        var tries = 0
        do {
            greeting = pool.random()
            tries++
        } while (previousGreeting != null && greeting == previousGreeting && pool.size > 1 && tries < 10)
        return greeting
    }

    /** Chọn ngẫu nhiên nền (màu + hiệu ứng) + câu chúc. [previous] dùng để tránh trùng với lần trước. */
    fun randomSpec(weather: WeatherCache, previous: ShareCardSpec? = null): ShareCardSpec {
        var theme: Int
        do {
            theme = Random.nextInt(THEMES.size)
        } while (previous != null && theme == previous.themeIndex && THEMES.size > 1)

        var style: Int
        do {
            style = Random.nextInt(STYLE_COUNT)
        } while (previous != null && style == previous.styleIndex && STYLE_COUNT > 1)

        return ShareCardSpec(theme, pickGreeting(weather, previous?.greeting), Random.nextInt(), style)
    }

    /** Chỉ đổi câu chúc, GIỮ NGUYÊN nền (màu, hiệu ứng, vị trí hoa văn). */
    fun refreshGreeting(weather: WeatherCache, previous: ShareCardSpec?): ShareCardSpec =
        if (previous == null) randomSpec(weather, null)
        else previous.copy(greeting = pickGreeting(weather, previous.greeting))

    private fun weatherEmoji(code: Int): String {
        val hour = vnHour()
        val isNight = hour < 6 || hour >= 18
        return when (code) {
            0 -> if (isNight) "🌙" else "☀️"
            1, 2 -> if (isNight) "☁️" else "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 56, 57 -> "🌦️"
            61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌤️"
        }
    }

    private fun paint(size: Float, bold: Boolean = false, alpha: Int = 255): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            textSize = size
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 2f, 0x80000000.toInt())
        }

    private fun drawCentered(canvas: Canvas, text: String, cy: Float, p: TextPaint, maxWidth: Float = 940f) {
        val fitted = TextUtils.ellipsize(text, p, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, W / 2f, cy, p)
    }

    /**
     * Chân trang chung của mọi thẻ chia sẻ: tên app + dòng "by Mr.Wind" căn giữa,
     * và mã QR tải app ở góc dưới bên phải (khung ~172x190px, nội dung thẻ phải kết thúc trước y ≈ 1110).
     */
    private fun drawFooter(canvas: Canvas, appName: String, qrScale: Float = 1f) {
        drawCentered(canvas, appName, 1292f, paint(30f, alpha = 170), maxWidth = 620f)
        drawCentered(canvas, "by Mr.Wind", 1328f, paint(24f, alpha = 140), maxWidth = 620f)
        QrCodeGen.drawDownloadQr(canvas, W, H, qrScale)
    }

    // ---------------------------------------------------------------------
    //  NỀN NGẪU NHIÊN: 15 kiểu hiệu ứng, tất cả đều nhẹ để chữ trắng vẫn dễ đọc
    // ---------------------------------------------------------------------

    private fun withAlpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0, 255)) shl 24)

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), bl.coerceIn(0, 255))
    }

    private fun fillPaint(c: Int, a: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = c
        alpha = a.coerceIn(0, 255)
        style = Paint.Style.FILL
    }

    private fun strokePaint(c: Int, a: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = c
        alpha = a.coerceIn(0, 255)
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun sparkle(canvas: Canvas, cx: Float, cy: Float, s: Float, paint: Paint) {
        val path = Path()
        path.moveTo(cx, cy - s)
        path.quadTo(cx, cy, cx + s, cy)
        path.quadTo(cx, cy, cx, cy + s)
        path.quadTo(cx, cy, cx - s, cy)
        path.quadTo(cx, cy, cx, cy - s)
        path.close()
        canvas.drawPath(path, paint)
    }

    /** Nền gradient (4 kiểu hướng chuyển màu khác nhau). */
    private fun drawBackgroundGradient(canvas: Canvas, theme: Theme, rnd: Random) {
        val w = W.toFloat()
        val h = H.toFloat()
        val shader: Shader = when (rnd.nextInt(4)) {
            0 -> LinearGradient(0f, 0f, w, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
            1 -> LinearGradient(0f, 0f, 0f, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
            2 -> LinearGradient(w, 0f, 0f, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
            else -> RadialGradient(
                w * (0.25f + 0.5f * rnd.nextFloat()),
                h * (0.2f + 0.3f * rnd.nextFloat()),
                h * 0.95f,
                mix(theme.bottom, theme.top, 0.35f),
                theme.top,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    }

    private fun drawDecor(canvas: Canvas, style: Int, rnd: Random, theme: Theme) {
        when (style) {
            0 -> decorBokeh(canvas, rnd, theme)
            1 -> decorWaves(canvas, rnd, theme)
            2 -> decorStars(canvas, rnd, theme)
            3 -> decorStripes(canvas, rnd, theme)
            4 -> decorRays(canvas, rnd, theme)
            5 -> decorRipples(canvas, rnd, theme)
            6 -> decorRain(canvas, rnd, theme)
            7 -> decorDots(canvas, rnd, theme)
            8 -> decorAurora(canvas, rnd, theme)
            9 -> decorMountains(canvas, rnd, theme)
            10 -> decorLowPoly(canvas, rnd, theme)
            11 -> decorBubbles(canvas, rnd, theme)
            12 -> decorFireflies(canvas, rnd, theme)
            13 -> decorClouds(canvas, rnd, theme)
            else -> decorContours(canvas, rnd, theme)
        }
        // Lớp tối nhẹ về phía dưới giúp chữ luôn dễ đọc
        val vignette = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x00000000, 0x33000000, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), vignette)
    }

    /** 0. Vòng sáng mờ (bokeh) */
    private fun decorBokeh(canvas: Canvas, rnd: Random, theme: Theme) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(9) {
            val r = 90f + rnd.nextFloat() * 260f
            glow.color = theme.glow
            glow.alpha = 18 + rnd.nextInt(30)
            canvas.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, r, glow)
        }
    }

    /** 1. Sóng nhiều lớp */
    private fun decorWaves(canvas: Canvas, rnd: Random, theme: Theme) {
        val twoPi = (2.0 * PI).toFloat()
        for (i in 0 until 5) {
            val baseY = H * 0.42f + i * H * 0.12f + rnd.nextFloat() * 40f
            val amp = 36f + rnd.nextFloat() * 60f
            val len = 360f + rnd.nextFloat() * 440f
            val phase = rnd.nextFloat() * twoPi
            val path = Path()
            path.moveTo(0f, H.toFloat())
            var x = 0f
            while (x <= W) {
                path.lineTo(x, baseY + sin(x / len * twoPi + phase) * amp)
                x += 8f
            }
            path.lineTo(W.toFloat(), H.toFloat())
            path.close()
            canvas.drawPath(path, fillPaint(theme.glow, 14 + i * 8))
        }
    }

    /** 2. Bầu trời sao + lấp lánh */
    private fun decorStars(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(80) {
            val r = 1.5f + rnd.nextFloat() * 4f
            canvas.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, r, fillPaint(Color.WHITE, 50 + rnd.nextInt(100)))
        }
        repeat(8) {
            val s = 18f + rnd.nextFloat() * 30f
            sparkle(canvas, rnd.nextFloat() * W, rnd.nextFloat() * H, s, fillPaint(theme.glow, 110 + rnd.nextInt(40)))
        }
        // Vầng trăng/mặt trời mờ
        val cx = if (rnd.nextBoolean()) 150f + rnd.nextFloat() * 120f else W - 270f + rnd.nextFloat() * 120f
        canvas.drawCircle(cx, 330f, 150f, fillPaint(theme.glow, 22))
        canvas.drawCircle(cx, 330f, 84f, fillPaint(theme.glow, 50))
    }

    /** 3. Sọc chéo */
    private fun decorStripes(canvas: Canvas, rnd: Random, theme: Theme) {
        canvas.save()
        canvas.rotate(-25f + rnd.nextFloat() * 10f, W / 2f, H / 2f)
        var x = -W.toFloat()
        while (x < W * 2f) {
            val w = 40f + rnd.nextFloat() * 120f
            canvas.drawRect(x, -H.toFloat(), x + w, H * 2f, fillPaint(theme.glow, 10 + rnd.nextInt(22)))
            x += w + 30f + rnd.nextFloat() * 140f
        }
        canvas.restore()
    }

    /** 4. Tia sáng toả từ trên xuống */
    private fun decorRays(canvas: Canvas, rnd: Random, theme: Theme) {
        val cx = W * (0.2f + 0.6f * rnd.nextFloat())
        val cy = -80f - rnd.nextFloat() * 120f
        val n = 12
        val start = Math.toRadians(30.0)
        val step = Math.toRadians(120.0) / n
        val radius = 2300f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy, cx, cy + 1700f,
                withAlpha(theme.glow, 95), withAlpha(theme.glow, 0), Shader.TileMode.CLAMP
            )
        }
        var i = 0
        while (i < n) {
            val a0 = start + i * step
            val a1 = a0 + step * (0.5 + 0.4 * rnd.nextDouble())
            val path = Path()
            path.moveTo(cx, cy)
            path.lineTo(cx + (radius * cos(a0)).toFloat(), cy + (radius * sin(a0)).toFloat())
            path.lineTo(cx + (radius * cos(a1)).toFloat(), cy + (radius * sin(a1)).toFloat())
            path.close()
            canvas.drawPath(path, paint)
            i += 2
        }
        canvas.drawCircle(cx, 0f, 170f, fillPaint(theme.glow, 40))
    }

    /** 5. Gợn sóng lan toả (như giọt mưa rơi xuống nước) */
    private fun decorRipples(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(2) { k ->
            val cx = W * (0.15f + 0.7f * rnd.nextFloat())
            val cy = H * (0.15f + 0.7f * rnd.nextFloat())
            val gap = 70f + rnd.nextFloat() * 40f
            val rings = if (k == 0) 9 else 6
            for (i in 1..rings) {
                canvas.drawCircle(cx, cy, i * gap, strokePaint(theme.glow, (70 - i * 6).coerceAtLeast(10), 3.5f))
            }
        }
    }

    /** 6. Mưa rơi */
    private fun decorRain(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(110) {
            val x = -100f + rnd.nextFloat() * (W + 200f)
            val y = rnd.nextFloat() * H
            val len = 50f + rnd.nextFloat() * 90f
            val width = 2.5f + rnd.nextFloat() * 2f
            canvas.drawLine(x, y, x - len * 0.35f, y + len, strokePaint(theme.glow, 25 + rnd.nextInt(45), width))
        }
    }

    /** 7. Lưới chấm to dần theo đường chéo */
    private fun decorDots(canvas: Canvas, rnd: Random, theme: Theme) {
        val flip = rnd.nextBoolean()
        val gap = 54f
        var y = 30f
        while (y < H) {
            var x = 30f
            while (x < W) {
                var t = (x / W + y / H) / 2f
                if (flip) t = 1f - t
                canvas.drawCircle(x, y, 1.5f + 5f * t, fillPaint(theme.glow, (25 + 60 * t).toInt()))
                x += gap
            }
            y += gap
        }
    }

    /** 8. Cực quang (dải sáng mềm) */
    private fun decorAurora(canvas: Canvas, rnd: Random, theme: Theme) {
        val second = mix(theme.glow, Color.WHITE, 0.4f)
        for (i in 0 until 4) {
            val y0 = H * (0.1f + 0.2f * i) + rnd.nextFloat() * 80f
            val path = Path()
            path.moveTo(-50f, y0)
            path.cubicTo(
                W * 0.3f, y0 - 200f - rnd.nextFloat() * 200f,
                W * 0.6f, y0 + 200f + rnd.nextFloat() * 200f,
                W + 50f, y0 + rnd.nextFloat() * 100f - 50f
            )
            val paint = strokePaint(if (i % 2 == 0) theme.glow else second, 46, 120f + rnd.nextFloat() * 90f).apply {
                maskFilter = BlurMaskFilter(60f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, paint)
        }
    }

    /** 9. Núi nhiều lớp + mặt trăng/mặt trời */
    private fun decorMountains(canvas: Canvas, rnd: Random, theme: Theme) {
        val cx = if (rnd.nextBoolean()) 150f + rnd.nextFloat() * 110f else W - 260f + rnd.nextFloat() * 110f
        canvas.drawCircle(cx, 340f, 130f, fillPaint(theme.glow, 28))
        canvas.drawCircle(cx, 340f, 78f, fillPaint(theme.glow, 70))
        for (layer in 0 until 4) {
            val baseY = H * 0.64f + layer * H * 0.08f
            val path = Path()
            path.moveTo(0f, H.toFloat())
            path.lineTo(0f, baseY)
            var x = 0f
            while (x < W) {
                x += 90f + rnd.nextFloat() * 140f
                path.lineTo(x.coerceAtMost(W.toFloat()), baseY - rnd.nextFloat() * (170f - layer * 25f))
            }
            path.lineTo(W.toFloat(), H.toFloat())
            path.close()
            canvas.drawPath(path, fillPaint(mix(theme.bottom, Color.BLACK, 0.2f + layer * 0.14f), 110 + layer * 25))
        }
    }

    /** 10. Mảnh tam giác (low-poly) */
    private fun decorLowPoly(canvas: Canvas, rnd: Random, theme: Theme) {
        val cols = 6
        val rows = 8
        val cw = W / cols.toFloat()
        val ch = H / rows.toFloat()
        val pts = Array(rows + 1) { r ->
            Array(cols + 1) { c ->
                val jx = if (c == 0 || c == cols) 0f else (rnd.nextFloat() - 0.5f) * cw * 0.7f
                val jy = if (r == 0 || r == rows) 0f else (rnd.nextFloat() - 0.5f) * ch * 0.7f
                floatArrayOf(c * cw + jx, r * ch + jy)
            }
        }
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray) {
            val path = Path()
            path.moveTo(a[0], a[1])
            path.lineTo(b[0], b[1])
            path.lineTo(c[0], c[1])
            path.close()
            val light = rnd.nextBoolean()
            canvas.drawPath(
                path,
                fillPaint(if (light) theme.glow else Color.BLACK, if (light) 4 + rnd.nextInt(24) else 6 + rnd.nextInt(30))
            )
        }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                tri(pts[r][c], pts[r][c + 1], pts[r + 1][c])
                tri(pts[r][c + 1], pts[r + 1][c + 1], pts[r + 1][c])
            }
        }
    }

    /** 11. Bong bóng */
    private fun decorBubbles(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(16) {
            val k = rnd.nextFloat()
            val r = 20f + k * k * 110f
            val cx = rnd.nextFloat() * W
            val cy = rnd.nextFloat() * H
            canvas.drawCircle(cx, cy, r, fillPaint(theme.glow, 14))
            canvas.drawCircle(cx, cy, r, strokePaint(Color.WHITE, 70, 3f))
            canvas.drawCircle(cx - r * 0.35f, cy - r * 0.35f, r * 0.16f, fillPaint(Color.WHITE, 90))
        }
    }

    /** 12. Đom đóm / hạt sáng mờ */
    private fun decorFireflies(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(26) {
            val r = 6f + rnd.nextFloat() * 22f
            val paint = fillPaint(if (rnd.nextBoolean()) theme.glow else Color.WHITE, 90 + rnd.nextInt(90)).apply {
                maskFilter = BlurMaskFilter(r * 0.9f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, r, paint)
        }
    }

    /** 13. Mây trôi */
    private fun decorClouds(canvas: Canvas, rnd: Random, theme: Theme) {
        repeat(5) {
            val s = 60f + rnd.nextFloat() * 70f
            val x = rnd.nextFloat() * W
            val y = H * (0.08f + 0.8f * rnd.nextFloat())
            val paint = fillPaint(Color.WHITE, 16 + rnd.nextInt(14))
            canvas.drawCircle(x, y, s, paint)
            canvas.drawCircle(x + s * 0.9f, y + s * 0.2f, s * 0.75f, paint)
            canvas.drawCircle(x - s * 0.9f, y + s * 0.25f, s * 0.7f, paint)
            canvas.drawCircle(x + s * 0.3f, y - s * 0.4f, s * 0.7f, paint)
            canvas.drawRoundRect(RectF(x - s * 1.6f, y + s * 0.1f, x + s * 1.7f, y + s * 0.95f), s * 0.4f, s * 0.4f, paint)
        }
    }

    /** 14. Đường đồng mức uốn lượn */
    private fun decorContours(canvas: Canvas, rnd: Random, theme: Theme) {
        val twoPi = (2.0 * PI).toFloat()
        val len1 = 300f + rnd.nextFloat() * 300f
        val len2 = 140f + rnd.nextFloat() * 120f
        val amp1 = 40f + rnd.nextFloat() * 50f
        val amp2 = 12f + rnd.nextFloat() * 18f
        val ph1 = rnd.nextFloat() * twoPi
        val ph2 = rnd.nextFloat() * twoPi
        val paint = strokePaint(theme.glow, 34, 2.5f)
        for (i in 0 until 26) {
            val y0 = i * H / 25f - 100f
            val path = Path()
            var x = -10f
            path.moveTo(x, y0 + sin(x / len1 * twoPi + ph1 + i * 0.3f) * amp1)
            while (x <= W + 10f) {
                x += 10f
                path.lineTo(x, y0 + sin(x / len1 * twoPi + ph1 + i * 0.3f) * amp1 + sin(x / len2 * twoPi + ph2) * amp2)
            }
            canvas.drawPath(path, paint)
        }
    }

    /** Ảnh người dùng: phủ kín (center-crop) + lớp tối nhẹ để chữ trắng luôn dễ đọc. */
    private fun drawPhotoBackground(canvas: Canvas, photo: Bitmap) {
        val scale = maxOf(W.toFloat() / photo.width, H.toFloat() / photo.height)
        val cropW = (W / scale).toInt().coerceAtMost(photo.width)
        val cropH = (H / scale).toInt().coerceAtMost(photo.height)
        val left = (photo.width - cropW) / 2
        val top = (photo.height - cropH) / 2
        val src = Rect(left, top, left + cropW, top + cropH)
        val dst = Rect(0, 0, W, H)
        canvas.drawBitmap(photo, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        val overlay = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x59000000, 0xB3000000.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), overlay)
    }

    /** Đọc ảnh từ thư viện, thu nhỏ nếu quá lớn và xoay đúng chiều theo EXIF. */
    fun loadPhoto(context: Context, uri: Uri): Bitmap? {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            val orientation = try {
                resolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                else -> return raw
            }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun loadPhotoAsync(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) { loadPhoto(context, uri) }

    /** Vẽ thẻ ảnh. Nên gọi ở luồng nền (Dispatchers.Default). */
    fun render(
        context: Context,
        weather: WeatherCache,
        solarLabel: String,
        lunarLabel: String,
        spec: ShareCardSpec,
        photo: Bitmap? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val theme = THEMES[spec.themeIndex.coerceIn(0, THEMES.size - 1)]
        val rnd = Random(spec.decorSeed)

        // Nền gradient (hướng ngẫu nhiên) + hiệu ứng ngẫu nhiên, hoặc ảnh người dùng
        drawBackgroundGradient(canvas, theme, rnd)
        if (photo != null) {
            drawPhotoBackground(canvas, photo)
        } else {
            drawDecor(canvas, spec.styleIndex.coerceIn(0, STYLE_COUNT - 1), rnd, theme)
        }

        // Vị trí + ngày dương lịch
        drawCentered(canvas, "📍 ${weather.locationName}", 110f, paint(46f, bold = true))
        drawCentered(canvas, solarLabel, 170f, paint(38f, alpha = 225))

        // Biểu tượng thời tiết + nhiệt độ
        val emojiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 250f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(weatherEmoji(weather.weatherCode), W / 2f, 440f, emojiPaint)
        drawCentered(canvas, weather.currentTemp, 640f, paint(190f, bold = true))
        drawCentered(canvas, weather.description, 715f, paint(54f, bold = true, alpha = 240))
        drawCentered(
            canvas,
            "Cao ${weather.maxTemp}  •  Thấp ${weather.minTemp}",
            785f,
            paint(42f, alpha = 230)
        )
        drawCentered(
            canvas,
            "Độ ẩm ${weather.humidity}  •  Gió ${weather.windSpeed}",
            840f,
            paint(38f, alpha = 210)
        )

        // Thẻ kính mờ: ngày âm + câu chúc
        val card = RectF(70f, 870f, W - 70f, 1100f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 40
        }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 90
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(card, 56f, 56f, cardFill)
        canvas.drawRoundRect(card, 56f, 56f, cardStroke)

        val lunarLine = if (lunarLabel.contains("âm", ignoreCase = true)) lunarLabel else "Âm lịch: $lunarLabel"
        drawCentered(canvas, lunarLine, 928f, paint(36f, bold = true), maxWidth = 880f)

        // Câu chúc tự co cỡ chữ để vừa khung
        val textWidth = (card.width() - 90f).toInt()
        val maxTextHeight = 120
        var size = 44f
        var layout: StaticLayout
        while (true) {
            val tp = paint(size, bold = true).apply { textAlign = Paint.Align.LEFT }
            layout = StaticLayout.Builder
                .obtain(spec.greeting, 0, spec.greeting.length, tp, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.12f)
                .build()
            if (layout.height <= maxTextHeight || size <= 28f) break
            size -= 2f
        }
        val top = 960f + (maxTextHeight - layout.height).coerceAtLeast(0) / 2f
        canvas.save()
        canvas.translate(card.left + 45f, top)
        layout.draw(canvas)
        canvas.restore()

        // Chân trang
        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)

        return bmp
    }

    /** Lưu ảnh vào Pictures/ThoiTietAmLich. Trả về true nếu thành công. */
    fun saveToGallery(context: Context, bitmap: Bitmap, filePrefix: String = "TheThoiTiet"): Boolean {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${filePrefix}_$stamp.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ThoiTietAmLich")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                try {
                    val stream = resolver.openOutputStream(uri) ?: throw IOException("Không mở được luồng ghi")
                    stream.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            throw IOException("Không ghi được ảnh")
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    return false
                }
            } else {
                // Android 9 trở xuống: ghi thẳng vào Pictures (cần quyền WRITE_EXTERNAL_STORAGE)
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "ThoiTietAmLich"
                )
                if (!dir.exists() && !dir.mkdirs()) return false
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return false
                }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun renderAsync(
        context: Context,
        weather: WeatherCache,
        solarLabel: String,
        lunarLabel: String,
        spec: ShareCardSpec,
        photo: Bitmap? = null
    ): Bitmap = withContext(Dispatchers.Default) {
        render(context, weather, solarLabel, lunarLabel, spec, photo)
    }

    suspend fun saveToGalleryAsync(
        context: Context,
        bitmap: Bitmap,
        filePrefix: String = "TheThoiTiet"
    ): Boolean = withContext(Dispatchers.IO) { saveToGallery(context, bitmap, filePrefix) }

    // ---------------------------------------------------------------------
    //  NỀN VÀ THẺ ẢNH NHẬT KÍ
    //  Cùng một hàm vẽ nền được dùng cho khung viết nhật kí (xem trước) và cho thẻ tải về,
    //  nên nền trong khung và nền trên thẻ luôn giống hệt nhau.
    // ---------------------------------------------------------------------

    /** Kết quả vẽ nền: ảnh nền (1080x1350) + nền tối hay sáng (để chọn màu chữ cho dễ đọc). */
    class DiaryBgResult(val bitmap: Bitmap, val isDark: Boolean)

    // Nền sáng (pastel): chữ tối sẽ dễ đọc
    private val DIARY_LIGHT_THEMES = listOf(
        Theme(0xFFFFF4DB.toInt(), 0xFFFFD9A0.toInt(), 0xFFFFA726.toInt()), // kem mật ong
        Theme(0xFFFFE3EC.toInt(), 0xFFFFB8CC.toInt(), 0xFFF06292.toInt()), // hồng phấn
        Theme(0xFFE0F7EF.toInt(), 0xFFA8E6CF.toInt(), 0xFF26A69A.toInt()), // bạc hà
        Theme(0xFFE3F2FD.toInt(), 0xFFB3D4FC.toInt(), 0xFF42A5F5.toInt()), // xanh trời
        Theme(0xFFEDE7F6.toInt(), 0xFFD1C4F5.toInt(), 0xFF7E57C2.toInt()), // tím nhạt
        Theme(0xFFFFF0E6.toInt(), 0xFFFFCDB2.toInt(), 0xFFFF7043.toInt()), // đào
        Theme(0xFFFFFBD6.toInt(), 0xFFF5EA8A.toInt(), 0xFFFBC02D.toInt()), // chanh
        Theme(0xFFF3F4F6.toInt(), 0xFFD8DEE6.toInt(), 0xFF78909C.toInt()), // xám bạc
        Theme(0xFFE8F5E9.toInt(), 0xFFC5E1A5.toInt(), 0xFF66BB6A.toInt())  // xanh lá non
    )

    /** Chọn ngẫu nhiên một nền mới (khoảng 40% nền sáng, 60% nền tối). */
    fun randomDiaryBg(): DiaryBgSpec {
        val rnd = Random(System.nanoTime())
        return if (rnd.nextInt(100) < 40) {
            DiaryBgSpec(1, rnd.nextInt(), rnd.nextInt(DIARY_LIGHT_THEMES.size), rnd.nextInt(4))
        } else {
            DiaryBgSpec(0, rnd.nextInt(), rnd.nextInt(THEMES.size), rnd.nextInt(STYLE_COUNT))
        }
    }

    private fun drawLightDecor(canvas: Canvas, style: Int, rnd: Random, theme: Theme) {
        val w = W.toFloat()
        val h = H.toFloat()
        when (style) {
            0 -> {
                // Vòng sáng mềm
                repeat(14) {
                    val r = 60f + rnd.nextFloat() * 200f
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val c = if (rnd.nextBoolean()) Color.WHITE else theme.glow
                    canvas.drawCircle(x, y, r, fillPaint(c, 40 + rnd.nextInt(50)))
                }
            }
            1 -> {
                // Sóng mềm
                for (k in 0 until 4) {
                    val path = Path()
                    val baseY = h * (0.45f + 0.14f * k)
                    val amp = 28f + rnd.nextFloat() * 40f
                    val len = 380f + rnd.nextFloat() * 240f
                    path.moveTo(0f, baseY)
                    var x = 0f
                    while (x <= w + len) {
                        path.quadTo(x + len / 4f, baseY - amp, x + len / 2f, baseY)
                        path.quadTo(x + len * 3f / 4f, baseY + amp, x + len, baseY)
                        x += len
                    }
                    path.lineTo(x, h)
                    path.lineTo(0f, h)
                    path.close()
                    canvas.drawPath(path, fillPaint(if (k % 2 == 0) Color.WHITE else theme.glow, 45 + rnd.nextInt(30)))
                }
            }
            2 -> {
                // Sọc chéo mềm
                canvas.save()
                canvas.rotate(-18f, w / 2f, h / 2f)
                var x = -w
                while (x < w * 2f) {
                    val bw = 60f + rnd.nextFloat() * 80f
                    canvas.drawRect(x, -h, x + bw, h * 2f, fillPaint(Color.WHITE, 36 + rnd.nextInt(30)))
                    x += bw + 90f + rnd.nextFloat() * 110f
                }
                canvas.restore()
            }
            else -> {
                // Chấm tròn đều
                val step = 90f
                var y = 40f
                var row = 0
                while (y < h) {
                    var x = if (row % 2 == 0) 40f else 40f + step / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, 7f, fillPaint(theme.glow, 70))
                        x += step
                    }
                    y += step * 0.9f
                    row++
                }
            }
        }
    }

    private fun photoLuminance(photo: Bitmap): Float {
        val small = Bitmap.createScaledBitmap(photo, 16, 20, true)
        var sum = 0.0
        for (y in 0 until 20) {
            for (x in 0 until 16) {
                val c = small.getPixel(x, y)
                sum += 0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)
            }
        }
        if (small !== photo) small.recycle()
        return (sum / (16 * 20) / 255.0).toFloat()
    }

    private fun drawPhotoCover(canvas: Canvas, photo: Bitmap) {
        val scale = maxOf(W.toFloat() / photo.width, H.toFloat() / photo.height)
        val cropW = (W / scale).toInt().coerceIn(1, photo.width)
        val cropH = (H / scale).toInt().coerceIn(1, photo.height)
        val left = (photo.width - cropW) / 2
        val top = (photo.height - cropH) / 2
        canvas.drawBitmap(
            photo,
            Rect(left, top, left + cropW, top + cropH),
            Rect(0, 0, W, H),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
    }

    /** Vẽ nền nhật kí (1080x1350). Nên gọi ở luồng nền. */
    fun renderDiaryBackground(spec: DiaryBgSpec, photo: Bitmap?): DiaryBgResult {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (spec.kind == 2 && photo != null) {
            val dark = photoLuminance(photo) < 0.55f
            drawPhotoCover(canvas, photo)
            // Lớp phủ nhẹ giúp chữ dễ đọc: ảnh tối phủ đen nhẹ, ảnh sáng phủ trắng nhẹ
            canvas.drawRect(
                0f, 0f, W.toFloat(), H.toFloat(),
                Paint().apply { color = if (dark) 0x55000000 else 0x4DFFFFFF }
            )
            return DiaryBgResult(bmp, dark)
        }
        if (spec.kind == 3) {
            // Không nền: thẻ tải về dùng nền tối trơn (gradient đầu tiên, không hoạ tiết)
            drawBackgroundGradient(canvas, THEMES[0], Random(1))
            return DiaryBgResult(bmp, true)
        }
        val rnd = Random(spec.seed)
        return if (spec.kind == 1) {
            val theme = DIARY_LIGHT_THEMES[spec.themeIndex.coerceIn(0, DIARY_LIGHT_THEMES.size - 1)]
            drawBackgroundGradient(canvas, theme, rnd)
            drawLightDecor(canvas, spec.styleIndex.coerceIn(0, 3), rnd, theme)
            DiaryBgResult(bmp, false)
        } else {
            val theme = THEMES[spec.themeIndex.coerceIn(0, THEMES.size - 1)]
            drawBackgroundGradient(canvas, theme, rnd)
            drawDecor(canvas, spec.styleIndex.coerceIn(0, STYLE_COUNT - 1), rnd, theme)
            DiaryBgResult(bmp, true)
        }
    }

    suspend fun renderDiaryBackgroundAsync(spec: DiaryBgSpec, photo: Bitmap?): DiaryBgResult =
        withContext(Dispatchers.Default) { renderDiaryBackground(spec, photo) }

    private fun diaryPaint(size: Float, bold: Boolean, alpha: Int, ink: Int, shadow: Boolean): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            this.alpha = alpha
            textSize = size
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            if (shadow) setShadowLayer(8f, 0f, 2f, 0x80000000.toInt())
        }

    private fun buildDiarySpannable(context: Context, text: String, runs: List<DiaryRun>): SpannableStringBuilder {
        val sb = SpannableStringBuilder(text)
        for (r in runs) {
            val s = r.start.coerceIn(0, text.length)
            val e = r.end.coerceIn(s, text.length)
            if (e <= s) continue
            val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            // Font tải lên phải được gắn trước để đậm / nghiêng áp lên đúng font đó
            if (r.font.isNotEmpty()) {
                DiaryFonts.typeface(context, r.font)?.let { sb.setSpan(DiaryTypefaceSpan(it), s, e, flags) }
            }
            if (r.bold && r.italic) sb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, flags)
            else if (r.bold) sb.setSpan(StyleSpan(Typeface.BOLD), s, e, flags)
            else if (r.italic) sb.setSpan(StyleSpan(Typeface.ITALIC), s, e, flags)
            if (r.underline) sb.setSpan(UnderlineSpan(), s, e, flags)
            if (r.fg != 0) sb.setSpan(ForegroundColorSpan(r.fg), s, e, flags)
            if (r.bg != 0) sb.setSpan(BackgroundColorSpan(r.bg), s, e, flags)
            if (r.sz != 0) sb.setSpan(RelativeSizeSpan(DiaryTextSize.scale(r.sz)), s, e, flags)
        }
        return sb
    }

    /**
     * Dàn chữ nhật kí theo từng đoạn (đoạn = các dòng ngăn cách bởi xuống dòng) để mỗi đoạn có căn lề
     * riêng: trái / giữa / phải / đều hai lề. Căn lề của đoạn = căn lề của ký tự đầu đoạn.
     */
    private fun buildDiaryLayouts(
        spannable: SpannableStringBuilder,
        runs: List<DiaryRun>,
        paint: TextPaint,
        width: Int
    ): List<StaticLayout> {
        fun alignAt(pos: Int): Int {
            for (r in runs) if (pos >= r.start && pos < r.end) return r.align
            return 0
        }
        val out = ArrayList<StaticLayout>()
        var ps = 0
        while (true) {
            val nl = spannable.indexOf('\n', ps)
            val pe = if (nl < 0) spannable.length else nl
            val a = alignAt(ps)
            val part = spannable.subSequence(ps, pe)
            val builder = StaticLayout.Builder
                .obtain(part, 0, part.length, paint, width)
                .setAlignment(
                    when (a) {
                        1 -> Layout.Alignment.ALIGN_CENTER
                        2 -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                )
                .setLineSpacing(0f, 1.15f)
            if (a == 3 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
            }
            out.add(builder.build())
            if (nl < 0) break
            ps = nl + 1
        }
        return out
    }

    /**
     * Thẻ nhật kí: nền (ngẫu nhiên hoặc ảnh người dùng) + ngày + nội dung (giữ nguyên định dạng
     * đậm / nghiêng / gạch chân / màu chữ / màu nền chữ). Nên gọi ở luồng nền.
     */
    fun renderDiary(
        context: Context,
        dateLabel: String,
        text: String,
        runs: List<DiaryRun>,
        spec: DiaryBgSpec,
        photo: Bitmap?
    ): Bitmap {
        val bgResult = renderDiaryBackground(spec, photo)
        val bmp = bgResult.bitmap
        val canvas = Canvas(bmp)
        val dark = bgResult.isDark
        val ink = if (dark) Color.WHITE else 0xFF1F2430.toInt()

        drawCentered(canvas, "📖 Nhật kí", 112f, diaryPaint(40f, true, 225, ink, dark))
        drawCentered(canvas, dateLabel, 176f, diaryPaint(50f, true, 255, ink, dark))

        val panel = RectF(70f, 220f, W - 70f, 1095f)
        canvas.drawRoundRect(panel, 48f, 48f, fillPaint(Color.WHITE, if (dark) 38 else 115))
        canvas.drawRoundRect(panel, 48f, 48f, strokePaint(if (dark) Color.WHITE else ink, if (dark) 90 else 50, 2.5f))

        val pad = 44f
        val textWidth = (panel.width() - pad * 2).toInt()
        val maxH = (panel.height() - pad * 2).toInt()
        val spannable = buildDiarySpannable(context, text, runs)
        var size = 54f
        var layouts: List<StaticLayout>
        var totalH: Int
        while (true) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = size
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                if (dark) setShadowLayer(6f, 0f, 2f, 0x66000000)
            }
            layouts = buildDiaryLayouts(spannable, runs, tp, textWidth)
            totalH = layouts.sumOf { it.height }
            if (totalH <= maxH || size <= 26f) break
            size -= 2f
        }
        var y = panel.top + pad + (maxH - totalH).coerceAtLeast(0) / 2f
        for (l in layouts) {
            drawLayoutAt(canvas, l, panel.left + pad, y)
            y += l.height
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawCentered(canvas, appName, 1292f, diaryPaint(30f, false, 170, ink, dark), maxWidth = 620f)
        drawCentered(canvas, "by Mr.Wind", 1328f, diaryPaint(24f, false, 140, ink, dark), maxWidth = 620f)
        QrCodeGen.drawDownloadQr(canvas, W, H, 1f)
        return bmp
    }

    suspend fun renderDiaryAsync(
        context: Context,
        dateLabel: String,
        text: String,
        runs: List<DiaryRun>,
        spec: DiaryBgSpec,
        photo: Bitmap?
    ): Bitmap = withContext(Dispatchers.Default) {
        renderDiary(context, dateLabel, text, runs, spec, photo)
    }

    // ---------------------------------------------------------------------
    //  THẺ ẢNH KẾT QUẢ RÚT XĂM
    // ---------------------------------------------------------------------

    // Các tông đỏ Tết (đủ đậm để chữ trắng dễ đọc), mỗi lần vẽ chọn ngẫu nhiên một tông
    private val XAM_THEMES = listOf(
        Theme(0xFF7A1414.toInt(), 0xFFB5381F.toInt(), 0xFFFFD27A.toInt()), // đỏ gạch
        Theme(0xFF8B0000.toInt(), 0xFFC62828.toInt(), 0xFFFFE08A.toInt()), // đỏ tươi
        Theme(0xFF5C0A0A.toInt(), 0xFFA4161A.toInt(), 0xFFFFC857.toInt()), // đỏ rượu vang
        Theme(0xFF9B1B30.toInt(), 0xFFC8102E.toInt(), 0xFFFFE29A.toInt()), // đỏ cờ
        Theme(0xFF6A040F.toInt(), 0xFFB71C1C.toInt(), 0xFFFFBA08.toInt()), // đỏ thẫm - vàng kim
        Theme(0xFF7F1D1D.toInt(), 0xFFC0392B.toInt(), 0xFFFFD6A5.toInt()), // đỏ san hô đậm
        Theme(0xFF8E2412.toInt(), 0xFFD9541E.toInt(), 0xFFFFE8A0.toInt()), // đỏ cam
        Theme(0xFF640D14.toInt(), 0xFFA8323E.toInt(), 0xFFFFD9A0.toInt())  // đỏ mận
    )
    private val XAM_GOLD = 0xFFFFE29A.toInt()

    private class XamBlock(val height: Float, val gapAfter: Float, val draw: (Canvas, Float) -> Unit)

    private fun xamLayout(
        text: String,
        size: Float,
        width: Int,
        bold: Boolean = false,
        italic: Boolean = false,
        alpha: Int = 255,
        color: Int = Color.WHITE,
        align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER
    ): StaticLayout {
        val tp = paint(size, bold, alpha).apply {
            textAlign = Paint.Align.LEFT
            this.color = color
            this.alpha = alpha
            if (italic) {
                typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD_ITALIC else Typeface.ITALIC)
            }
        }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, tp, width)
            .setAlignment(align)
            .setLineSpacing(0f, 1.1f)
            .build()
    }

    private fun drawLayoutAt(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    /** Dựng các khối nội dung với hệ số co [s]; trả về danh sách khối. */
    private fun buildXamBlocks(
        s: Float,
        number: Int,
        gradeName: String,
        gradeColor: Int,
        line1: String,
        line2: String,
        overview: String,
        readings: List<Pair<String, String>>,
        advice: String,
        direction: String,
        luckyColor: String,
        glow: Int
    ): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("🎋", 84f * s, contentW), 6f * s)
        centered(xamLayout("Xăm số $number", 78f * s, contentW, bold = true, color = XAM_GOLD), 14f * s)

        // Nhãn mức xăm dạng viên thuốc
        val pillLayout = xamLayout(gradeName, 34f * s, contentW, bold = true)
        val pillTextW = (0 until pillLayout.lineCount).maxOf { pillLayout.getLineWidth(it) }
        val pillW = pillTextW + 80f * s
        val pillH = 64f * s
        blocks += XamBlock(pillH, 30f * s) { c, y ->
            val r = RectF((W - pillW) / 2f, y, (W + pillW) / 2f, y + pillH)
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, fillPaint(gradeColor, 150))
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, strokePaint(Color.WHITE, 210, 3f))
            // pillLayout rộng bằng contentW và đã căn giữa, nên chỉ cần đặt tại mép trái của vùng nội dung
            drawLayoutAt(c, pillLayout, left, y + (pillH - pillLayout.height) / 2f)
        }

        centered(xamLayout("$line1\n$line2", 44f * s, contentW, bold = true, italic = true), 26f * s)
        centered(xamLayout(overview, 31f * s, contentW, alpha = 235), 26f * s)

        // Khung luận giải theo lĩnh vực
        val pad = 30f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = readings.map { (label, text) ->
            xamLayout(label, 28f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 30f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 14f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 26f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("Lời khuyên: $advice", 32f * s, contentW, bold = true, color = XAM_GOLD), 14f * s)
        centered(xamLayout("Hướng tốt: $direction  •  Màu hợp: $luckyColor", 28f * s, contentW, alpha = 220), 8f * s)
        centered(xamLayout("Xăm vui đầu năm, chỉ mang tính giải trí", 24f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /** Vẽ thẻ ảnh kết quả rút xăm (1080x1350). Nên gọi ở luồng nền. */
    fun renderXam(
        context: Context,
        number: Int,
        gradeName: String,
        gradeColor: Int,
        line1: String,
        line2: String,
        overview: String,
        readings: List<Pair<String, String>>,
        advice: String,
        direction: String,
        luckyColor: String,
        seed: Int = Random.nextInt()
    ): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = XAM_THEMES[rnd.nextInt(XAM_THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 2, 4, 12).random(rnd), rnd, theme)

        val areaTop = 60f
        // Vùng nội dung kết thúc ở y=1100, chừa chỗ cho chân trang (tên app + by Mr.Wind) và mã QR
        val areaH = 1040f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildXamBlocks(s, number, gradeName, gradeColor, line1, line2, overview, readings, advice, direction, luckyColor, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }

        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)
        return bmp
    }

    suspend fun renderXamAsync(
        context: Context,
        number: Int,
        gradeName: String,
        gradeColor: Int,
        line1: String,
        line2: String,
        overview: String,
        readings: List<Pair<String, String>>,
        advice: String,
        direction: String,
        luckyColor: String
    ): Bitmap = withContext(Dispatchers.Default) {
        renderXam(context, number, gradeName, gradeColor, line1, line2, overview, readings, advice, direction, luckyColor)
    }

    // ---------------------------------------------------------------------
    //  THẺ "HÔM NAY CẦN BIẾT"
    // ---------------------------------------------------------------------

    private fun buildTodayBlocks(s: Float, d: TodayCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("📍 ${d.location}", 44f * s, contentW, bold = true), 6f * s)
        centered(xamLayout(d.solarLabel, 34f * s, contentW, alpha = 225), 20f * s)
        centered(xamLayout("HÔM NAY CẦN BIẾT", 54f * s, contentW, bold = true, color = XAM_GOLD), 10f * s)
        centered(xamLayout(d.weatherLine, 38f * s, contentW, bold = true), 26f * s)

        val rows = mutableListOf(
            "🌙 Âm lịch" to d.lunarLine,
            "☯️ Ngày tốt xấu" to d.dayLine
        )
        d.kyLine?.let { rows += "⚠️ Ngày kỵ" to it }
        rows += "🕐 Giờ hoàng đạo" to d.hoursLine
        d.birthdayLine?.let { rows += "🎂 Sinh nhật" to it }
        d.tipLine?.let { rows += "💡 Gợi ý hôm nay" to it }

        val pad = 30f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = rows.map { (label, text) ->
            xamLayout(label, 27f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 30f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 16f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 0f) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }
        return blocks
    }

    /** Vẽ thẻ ảnh "Hôm nay cần biết" (1080x1350). Nên gọi ở luồng nền. */
    fun renderToday(context: Context, data: TodayCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1040f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildTodayBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)
        return bmp
    }

    suspend fun renderTodayAsync(context: Context, data: TodayCardData): Bitmap =
        withContext(Dispatchers.Default) { renderToday(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "BẢN TIN SÁNG"
    // ---------------------------------------------------------------------

    private fun buildBriefBlocks(s: Float, d: MorningBriefCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("📍 ${d.location}", 44f * s, contentW, bold = true), 6f * s)
        centered(xamLayout(d.solarLabel, 34f * s, contentW, alpha = 225), 20f * s)
        centered(xamLayout("BẢN TIN SÁNG", 54f * s, contentW, bold = true, color = XAM_GOLD), 10f * s)
        centered(xamLayout(d.summaryLine, 36f * s, contentW, bold = true), 26f * s)

        val pad = 30f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 27f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 30f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 16f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 0f) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }
        return blocks
    }

    /** Vẽ thẻ ảnh "Bản tin sáng" (1080x1350). Nên gọi ở luồng nền. */
    fun renderBrief(context: Context, data: MorningBriefCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1040f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildBriefBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)
        return bmp
    }

    suspend fun renderBriefAsync(context: Context, data: MorningBriefCardData): Bitmap =
        withContext(Dispatchers.Default) { renderBrief(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "KIỂM TRA VẬN HẠN"
    // ---------------------------------------------------------------------

    private fun buildVanHanBlocks(s: Float, d: VanHanCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("KIỂM TRA VẬN HẠN", 54f * s, contentW, bold = true, color = XAM_GOLD), 10f * s)
        centered(xamLayout(d.subtitle, 34f * s, contentW, alpha = 225), 14f * s)
        centered(xamLayout(d.summaryLine, 44f * s, contentW, bold = true), 26f * s)

        val pad = 30f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 27f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 30f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 16f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 0f) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }
        return blocks
    }

    /** Vẽ thẻ ảnh "Kiểm tra Vận hạn" (1080x1350). Nên gọi ở luồng nền. */
    fun renderVanHan(context: Context, data: VanHanCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1040f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildVanHanBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)
        return bmp
    }

    suspend fun renderVanHanAsync(context: Context, data: VanHanCardData): Bitmap =
        withContext(Dispatchers.Default) { renderVanHan(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "TỬ VI / CAN CHI HẰNG NGÀY"
    // ---------------------------------------------------------------------

    private fun buildTuViBlocks(s: Float, d: TuViCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("🔮 TỬ VI HÔM NAY", 50f * s, contentW, bold = true, color = XAM_GOLD), 8f * s)
        centered(xamLayout(d.dateLabel, 32f * s, contentW, alpha = 230), 2f * s)
        centered(xamLayout(d.lunarLabel, 30f * s, contentW, alpha = 205), 16f * s)
        centered(xamLayout(d.ownerLine, 34f * s, contentW, bold = true), 8f * s)

        val starText = "★".repeat(d.stars.coerceIn(0, 5)) + "☆".repeat(5 - d.stars.coerceIn(0, 5))
        centered(xamLayout(starText, 80f * s, contentW, color = XAM_GOLD), 2f * s)

        // Nhãn mức độ dạng viên thuốc
        val pillLayout = xamLayout(d.verdict, 34f * s, contentW, bold = true)
        val pillTextW = (0 until pillLayout.lineCount).maxOf { pillLayout.getLineWidth(it) }
        val pillW = pillTextW + 80f * s
        val pillH = 60f * s
        blocks += XamBlock(pillH, 20f * s) { c, y ->
            val r = RectF((W - pillW) / 2f, y, (W + pillW) / 2f, y + pillH)
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, fillPaint(d.verdictColor, 150))
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, strokePaint(Color.WHITE, 210, 3f))
            drawLayoutAt(c, pillLayout, left, y + (pillH - pillLayout.height) / 2f)
        }

        centered(xamLayout(d.advice, 33f * s, contentW, italic = true, alpha = 245), 22f * s)

        // Khung kính mờ: các mục chi tiết
        val pad = 28f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 26f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 28f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 12f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 16f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("Dựa trên can chi và ngũ hành, chỉ mang tính tham khảo", 23f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /**
     * Vẽ thẻ ảnh Tử vi / Can chi (1080x1350). Nền (màu + hiệu ứng) do app tự chọn theo [seed].
     * Thẻ nhiều nội dung nên mã QR được thu nhỏ (0.75) để chừa chỗ; nội dung kết thúc trước y ≈ 1160.
     * Nên gọi ở luồng nền.
     */
    fun renderTuVi(context: Context, data: TuViCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1100f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildTuViBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName, qrScale = 0.75f)
        return bmp
    }

    suspend fun renderTuViAsync(context: Context, data: TuViCardData): Bitmap =
        withContext(Dispatchers.Default) { renderTuVi(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "BÁT TỰ (TỨ TRỤ)"
    // ---------------------------------------------------------------------

    // Màu chữ Hán theo ngũ hành (Mộc, Hỏa, Thổ, Kim, Thủy), đủ sáng để nổi trên nền tối
    private val BAT_TU_ELEMENT_COLORS = intArrayOf(
        0xFF7CE08A.toInt(), 0xFFFF8A80.toInt(), 0xFFFFD54F.toInt(), 0xFFE0E6EA.toInt(), 0xFF81D4FA.toInt()
    )

    private fun buildBatTuBlocks(s: Float, d: BatTuCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("☯ BÁT TỰ (TỨ TRỤ)", 50f * s, contentW, bold = true, color = XAM_GOLD), 8f * s)
        centered(xamLayout(d.ownerLine, 34f * s, contentW, bold = true), 4f * s)
        centered(xamLayout(d.monthLine, 26f * s, contentW, alpha = 210), 18f * s)

        // Hàng các trụ: mỗi trụ một khung kính, trên là Thiên can, dưới là Địa chi
        val n = d.pillars.size.coerceAtLeast(1)
        val gap = 16f * s
        val colW = (contentW - gap * (n - 1)) / n
        // Mỗi dòng trong khung trụ: (cỡ chữ, đậm, độ mờ, khoảng cách sau). Chiều cao khung đo theo font thật
        // (chữ Hán có dòng cao hơn chữ Latin) nên không bao giờ bị tràn xuống mép khung.
        val lineSizes = floatArrayOf(26f, 88f, 28f, 88f, 28f, 24f, 21f)
        val lineGaps = floatArrayOf(6f, 0f, 6f, 0f, 8f, 2f, 0f)
        val padTop = 20f * s
        val padBottom = 24f * s
        var contentH = 0f
        for (k in lineSizes.indices) {
            val fm = paint(lineSizes[k] * s, true, 255).fontMetrics
            contentH += (fm.descent - fm.ascent) + lineGaps[k] * s
        }
        val boxH = padTop + contentH + padBottom
        blocks += XamBlock(boxH, 22f * s) { c, y ->
            d.pillars.forEachIndexed { i, p ->
                val x0 = left + i * (colW + gap)
                val r = RectF(x0, y, x0 + colW, y + boxH)
                c.drawRoundRect(r, 30f * s, 30f * s, fillPaint(Color.WHITE, 40))
                c.drawRoundRect(r, 30f * s, 30f * s, strokePaint(Color.WHITE, 90, 2.5f))
                val cx = x0 + colW / 2f
                var cy = y + padTop
                fun line(text: String, size: Float, bold: Boolean, color: Int, alpha: Int, gapAfter: Float) {
                    val tp = paint(size * s, bold, alpha)
                    tp.color = color
                    tp.alpha = alpha
                    val fm = tp.fontMetrics
                    val fitted = TextUtils.ellipsize(text, tp, colW - 12f, TextUtils.TruncateAt.END).toString()
                    c.drawText(fitted, cx, cy - fm.ascent, tp)
                    cy += (fm.descent - fm.ascent) + gapAfter * s
                }
                line(p.label, 26f, true, Color.WHITE, 200, 6f)
                line(p.stemHan, 88f, true, BAT_TU_ELEMENT_COLORS[p.stemElement.coerceIn(0, 4)], 255, 0f)
                line(p.stemName, 28f, true, Color.WHITE, 255, 6f)
                line(p.branchHan, 88f, true, BAT_TU_ELEMENT_COLORS[p.branchElement.coerceIn(0, 4)], 255, 0f)
                line(p.branchName, 28f, true, Color.WHITE, 255, 8f)
                line(p.god, 24f, true, glow, 255, 2f)
                line(p.napAm, 21f, false, Color.WHITE, 200, 0f)
            }
        }

        // Khung kính mờ: các mục phân tích
        val pad = 28f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 26f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 27f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 12f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 16f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("Dựa trên Tiết khí và Ngũ hành, chỉ mang tính tham khảo", 23f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /** Vẽ thẻ ảnh Bát Tự (1080x1350). Nên gọi ở luồng nền. */
    fun renderBatTu(context: Context, data: BatTuCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1100f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildBatTuBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName, qrScale = 0.75f)
        return bmp
    }

    suspend fun renderBatTuAsync(context: Context, data: BatTuCardData): Bitmap =
        withContext(Dispatchers.Default) { renderBatTu(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "CUNG PHI BÁT TRẠCH"
    // ---------------------------------------------------------------------

    private fun buildCungPhiBlocks(s: Float, d: CungPhiCardData, glow: Int): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("🧭 CUNG PHI BÁT TRẠCH", 50f * s, contentW, bold = true, color = XAM_GOLD), 8f * s)
        centered(xamLayout(d.ownerLine, 34f * s, contentW, bold = true), 4f * s)
        centered(xamLayout(d.yearLine, 26f * s, contentW, alpha = 210), 18f * s)

        if (d.round) {
            // La bàn hình tròn: 8 cung quanh, Bắc ở trên. cells theo thứ tự lưới (TB, B, ĐB, T, Đ, TN, N, ĐN).
            val diameter = minOf(contentW.toFloat(), 700f * s)
            val cellByBearing = mapOf(
                0 to d.cells[1], 45 to d.cells[2], 90 to d.cells[4], 135 to d.cells[7],
                180 to d.cells[6], 225 to d.cells[5], 270 to d.cells[3], 315 to d.cells[0]
            )
            val goodC = 0xFF7CE08A.toInt()
            val badC = 0xFFFF8A80.toInt()
            blocks += XamBlock(diameter, 22f * s) { c, y ->
                val cx = left + contentW / 2f
                val cy = y + diameter / 2f
                val rad = diameter / 2f - 4f * s
                val rect = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
                val innerR = rad * 0.34f
                val innerRect = RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
                for (k in 0 until 8) {
                    val bearing = k * 45
                    val cell = cellByBearing[bearing] ?: continue
                    val tint = if (cell.good) goodC else badC
                    val start = bearing - 22.5f - 90f
                    // Mỗi cung là một dải hình vành khuyên (không chạm tới tâm) để không có đường nào chạy xuyên ô giữa
                    val ringPath = android.graphics.Path().apply {
                        arcTo(rect, start + 0.8f, 43.4f, true)
                        arcTo(innerRect, start + 0.8f + 43.4f, -43.4f, false)
                        close()
                    }
                    c.drawPath(ringPath, fillPaint(tint, 70))
                    c.drawPath(ringPath, strokePaint(tint, 200, 2.5f))
                    val a = Math.toRadians(bearing.toDouble())
                    val tr = rad * 0.70f
                    val tx = cx + (tr * Math.sin(a)).toFloat()
                    val ty = cy - (tr * Math.cos(a)).toFloat()
                    val p1 = paint(27f * s, true, 255)
                    p1.color = Color.WHITE
                    val f1 = p1.fontMetrics
                    val h1 = f1.descent - f1.ascent
                    val p2 = paint(23f * s, true, 255)
                    p2.color = tint
                    val f2 = p2.fontMetrics
                    val h2 = f2.descent - f2.ascent
                    val top = ty - (h1 + 4f * s + h2) / 2f
                    c.drawText(cell.direction, tx, top - f1.ascent, p1)
                    c.drawText(cell.star, tx, top + h1 + 4f * s - f2.ascent, p2)
                }
                val cr = rad * 0.34f
                c.drawCircle(cx, cy, cr, fillPaint(Color.BLACK, 90))
                c.drawCircle(cx, cy, cr, fillPaint(Color.WHITE, 40))
                c.drawCircle(cx, cy, cr, strokePaint(glow, 230, 3f))
                val ph = paint(66f * s, true, 255)
                ph.color = glow
                val fh = ph.fontMetrics
                val hh = fh.descent - fh.ascent
                val pt = paint(24f * s, true, 255)
                pt.color = Color.WHITE
                val ft = pt.fontMetrics
                val ht = ft.descent - ft.ascent
                val topC = cy - (hh + ht) / 2f
                c.drawText(d.trigramHan, cx, topC - fh.ascent, ph)
                val fitted = TextUtils.ellipsize(d.trigramLine, pt, cr * 2f - 12f, TextUtils.TruncateAt.END).toString()
                c.drawText(fitted, cx, topC + hh - ft.ascent, pt)
            }
        } else {
        // La bàn 3x3: 8 hướng quanh ô cung phi ở giữa. Chiều cao ô đo theo font thật.
        val gap = 14f * s
        val colW = (contentW - gap * 2) / 3f
        val sizeDir = 28f
        val sizeStar = 25f
        val sizeHan = 76f
        val sizeTri = 26f
        fun lineH(size: Float): Float {
            val fm = paint(size * s, true, 255).fontMetrics
            return fm.descent - fm.ascent
        }
        val padV = 18f * s
        val cellH = padV * 2 + maxOf(lineH(sizeDir) + 6f * s + lineH(sizeStar), lineH(sizeHan) + lineH(sizeTri))
        val goodColor = 0xFF7CE08A.toInt()
        val badColor = 0xFFFF8A80.toInt()
        // Thứ tự vẽ theo hàng; chỉ số 4 là ô giữa
        val idxOfCell = intArrayOf(0, 1, 2, 3, -1, 4, 5, 6, 7)
        blocks += XamBlock(cellH * 3 + gap * 2, 22f * s) { c, y ->
            for (row in 0 until 3) {
                for (col in 0 until 3) {
                    val x0 = left + col * (colW + gap)
                    val y0 = y + row * (cellH + gap)
                    val r = RectF(x0, y0, x0 + colW, y0 + cellH)
                    val cx = x0 + colW / 2f
                    val ci = idxOfCell[row * 3 + col]
                    if (ci < 0) {
                        c.drawRoundRect(r, 30f * s, 30f * s, fillPaint(Color.WHITE, 70))
                        c.drawRoundRect(r, 30f * s, 30f * s, strokePaint(glow, 230, 3f))
                        val p1 = paint(sizeHan * s, true, 255)
                        p1.color = glow
                        val f1 = p1.fontMetrics
                        val total = lineH(sizeHan) + lineH(sizeTri)
                        var cy = y0 + (cellH - total) / 2f
                        c.drawText(d.trigramHan, cx, cy - f1.ascent, p1)
                        cy += lineH(sizeHan)
                        val p2 = paint(sizeTri * s, true, 255)
                        p2.color = Color.WHITE
                        val f2 = p2.fontMetrics
                        val fitted = TextUtils.ellipsize(d.trigramLine, p2, colW - 12f, TextUtils.TruncateAt.END).toString()
                        c.drawText(fitted, cx, cy - f2.ascent, p2)
                    } else {
                        val cell = d.cells[ci]
                        val tint = if (cell.good) goodColor else badColor
                        c.drawRoundRect(r, 30f * s, 30f * s, fillPaint(Color.WHITE, 40))
                        c.drawRoundRect(r, 30f * s, 30f * s, strokePaint(tint, 170, 2.5f))
                        val total = lineH(sizeDir) + 6f * s + lineH(sizeStar)
                        var cy = y0 + (cellH - total) / 2f
                        val p1 = paint(sizeDir * s, true, 255)
                        p1.color = Color.WHITE
                        val f1 = p1.fontMetrics
                        c.drawText(
                            TextUtils.ellipsize(cell.direction, p1, colW - 12f, TextUtils.TruncateAt.END).toString(),
                            cx, cy - f1.ascent, p1
                        )
                        cy += lineH(sizeDir) + 6f * s
                        val p2 = paint(sizeStar * s, true, 255)
                        p2.color = tint
                        val f2 = p2.fontMetrics
                        c.drawText(
                            TextUtils.ellipsize(cell.star, p2, colW - 12f, TextUtils.TruncateAt.END).toString(),
                            cx, cy - f2.ascent, p2
                        )
                    }
                }
            }
        }

        }

        // Khung kính mờ: cung phi và gợi ý
        val pad = 28f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 26f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 27f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 12f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 16f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("Dựa trên năm sinh theo Lập Xuân, chỉ mang tính tham khảo", 23f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /** Vẽ thẻ ảnh Cung phi Bát trạch (1080x1350). Nên gọi ở luồng nền. */
    fun renderCungPhi(context: Context, data: CungPhiCardData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)

        val areaTop = 60f
        val areaH = 1100f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildCungPhiBlocks(s, data, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName, qrScale = 0.75f)
        return bmp
    }

    suspend fun renderCungPhiAsync(context: Context, data: CungPhiCardData): Bitmap =
        withContext(Dispatchers.Default) { renderCungPhi(context, data) }

    // ---------------------------------------------------------------------
    //  THẺ "THẦN SỐ HỌC"
    // ---------------------------------------------------------------------

    private fun buildNumerologyBlocks(s: Float, d: NumerologyCardData, glow: Int, mono: Boolean): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()
        val frameAlpha = if (mono) 0 else 40
        val lineColor = if (mono) Color.WHITE else Color.WHITE

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("🔢 THẦN SỐ HỌC", 50f * s, contentW, bold = true, color = if (mono) Color.WHITE else XAM_GOLD), 8f * s)
        centered(xamLayout(d.ownerLine, 34f * s, contentW, bold = true), 4f * s)
        centered(xamLayout(d.dateLine, 26f * s, contentW, alpha = 210), 16f * s)

        // Số đường đời: vòng tròn lớn ở giữa
        val circleR = 92f * s
        val lpTitle = xamLayout(d.lifePathTitle, 30f * s, contentW, bold = true, color = glow)
        val lpLabel = xamLayout("SỐ ĐƯỜNG ĐỜI", 24f * s, contentW, alpha = 200)
        val lpH = circleR * 2 + 10f * s + lpLabel.height + lpTitle.height
        blocks += XamBlock(lpH, 18f * s) { c, y ->
            val cx = left + contentW / 2f
            val cy = y + circleR
            c.drawCircle(cx, cy, circleR, fillPaint(Color.WHITE, frameAlpha))
            c.drawCircle(cx, cy, circleR, strokePaint(lineColor, 200, 4f))
            val np = paint(112f * s, true, 255)
            val fm = np.fontMetrics
            c.drawText(d.lifePath.toString(), cx, cy - (fm.ascent + fm.descent) / 2f, np)
            var ty = y + circleR * 2 + 10f * s
            drawLayoutAt(c, lpLabel, left, ty); ty += lpLabel.height
            drawLayoutAt(c, lpTitle, left, ty)
        }

        // Hàng các con số cốt lõi
        fun numberRow(items: List<Pair<String, String>>, numSize: Float, labelSize: Float, boxH: Float, gapAfter: Float) {
            val n = items.size.coerceAtLeast(1)
            val gap = 14f * s
            val colW = (contentW - gap * (n - 1)) / n
            blocks += XamBlock(boxH, gapAfter) { c, y ->
                items.forEachIndexed { i, (label, num) ->
                    val x0 = left + i * (colW + gap)
                    val r = RectF(x0, y, x0 + colW, y + boxH)
                    c.drawRoundRect(r, 26f * s, 26f * s, fillPaint(Color.WHITE, frameAlpha))
                    c.drawRoundRect(r, 26f * s, 26f * s, strokePaint(lineColor, 90, 2.5f))
                    val cx = x0 + colW / 2f
                    val lp = paint(labelSize * s, false, 210)
                    val lfm = lp.fontMetrics
                    c.drawText(TextUtils.ellipsize(label, lp, colW - 12f, TextUtils.TruncateAt.END).toString(), cx, y + 12f * s - lfm.ascent, lp)
                    val np = paint(numSize * s, true, 255).apply { color = glow }
                    val nfm = np.fontMetrics
                    c.drawText(num, cx, y + boxH - 12f * s - nfm.descent, np)
                }
            }
        }
        numberRow(d.core, 64f, 24f, 128f * s, 12f * s)
        numberRow(d.cycles, 48f, 22f, 104f * s, 18f * s)

        // Biểu đồ ngày sinh 3x3
        val cell = 74f * s
        val cg = 10f * s
        val gridW = cell * 3 + cg * 2
        blocks += XamBlock(cell * 3 + cg * 2, 18f * s) { c, y ->
            val gx = left + (contentW - gridW) / 2f
            for (row in 0 until 3) for (col in 0 until 3) {
                val idx = row * 3 + col
                val count = d.gridCounts.getOrElse(idx) { 0 }
                val digit = d.gridDigits.getOrElse(idx) { 0 }
                val x0 = gx + col * (cell + cg)
                val y0 = y + row * (cell + cg)
                val r = RectF(x0, y0, x0 + cell, y0 + cell)
                c.drawRoundRect(r, 18f * s, 18f * s, fillPaint(Color.WHITE, if (count > 0) (if (mono) 0 else 55) else (if (mono) 0 else 15)))
                c.drawRoundRect(r, 18f * s, 18f * s, strokePaint(lineColor, if (count > 0) 230 else 70, if (count > 0) 3f else 2f))
                val tp = paint((if (count > 0) 36f else 28f) * s, true, if (count > 0) 255 else 90)
                if (count > 0) tp.color = glow
                val fm = tp.fontMetrics
                c.drawText(if (count > 0) digit.toString().repeat(count) else digit.toString(), x0 + cell / 2f, y0 + cell / 2f - (fm.ascent + fm.descent) / 2f, tp)
            }
        }

        // Khung kính: các mục diễn giải ngắn
        val pad = 28f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 25f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 26f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 10f * s
        val cardH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardH, 14f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 44f * s, 44f * s, fillPaint(Color.WHITE, frameAlpha))
            c.drawRoundRect(r, 44f * s, 44f * s, strokePaint(lineColor, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("Thần số học hệ Pythagoras, chỉ mang tính tham khảo", 22f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /** Vẽ thẻ ảnh Thần số học (1080x1350). [mono] = true: nền đen thuần, viền trắng (giao diện Amoled). */
    fun renderNumerology(context: Context, data: NumerologyCardData, mono: Boolean = false, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = THEMES[rnd.nextInt(THEMES.size)]
        if (mono) {
            canvas.drawColor(Color.BLACK)
        } else {
            drawBackgroundGradient(canvas, theme, rnd)
            drawDecor(canvas, listOf(0, 1, 2, 8, 12, 13).random(rnd), rnd, theme)
        }
        val glow = if (mono) Color.WHITE else theme.glow

        val areaTop = 60f
        val areaH = 1100f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildNumerologyBlocks(s, data, glow, mono)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName, qrScale = 0.75f)
        return bmp
    }

    suspend fun renderNumerologyAsync(context: Context, data: NumerologyCardData, mono: Boolean = false): Bitmap =
        withContext(Dispatchers.Default) { renderNumerology(context, data, mono) }

    // ---------------------------------------------------------------------
    //  THẺ CHÚC MỪNG SINH NHẬT
    // ---------------------------------------------------------------------

    // Bảng màu tiệc sinh nhật: tươi vui nhưng vẫn đủ đậm để chữ trắng dễ đọc
    private val BDAY_THEMES = listOf(
        Theme(0xFFC2185B.toInt(), 0xFFFF6F91.toInt(), 0xFFFFE0EC.toInt()), // hồng kẹo
        Theme(0xFF6A1B9A.toInt(), 0xFFE0559E.toInt(), 0xFFFFD6F0.toInt()), // tím - hồng mộng mơ
        Theme(0xFFD9480F.toInt(), 0xFFFFA94D.toInt(), 0xFFFFF0C2.toInt()), // cam đào rực rỡ
        Theme(0xFF00796B.toInt(), 0xFF4DD0B8.toInt(), 0xFFE0FFF6.toInt()), // xanh ngọc tiệc
        Theme(0xFF3949AB.toInt(), 0xFF9575CD.toInt(), 0xFFE6DEFF.toInt()), // chàm - tím phiên
        Theme(0xFFB71C4A.toInt(), 0xFFFF8A65.toInt(), 0xFFFFE3D2.toInt()), // hoàng hôn dâu tây
        Theme(0xFF1565C0.toInt(), 0xFF26C6DA.toInt(), 0xFFD7F6FF.toInt()), // xanh biển - ngọc
        Theme(0xFF7B1FA2.toInt(), 0xFFFF7043.toInt(), 0xFFFFE0B2.toInt())  // tím - cam pháo hoa
    )

    /** Số kiểu nền sinh nhật (xem [drawBirthdayDecor]). */
    private const val BDAY_STYLE_COUNT = 8

    private val PARTY_COLORS = intArrayOf(
        0xFFFF5C8A.toInt(), 0xFFFFC93C.toInt(), 0xFF4DD0E1.toInt(), 0xFF9B7BFF.toInt(),
        0xFF6EE7A6.toInt(), 0xFFFF8A4C.toInt(), 0xFFFFFFFF.toInt()
    )

    /** Chọn seed mới sao cho nền (màu + kiểu hiệu ứng) khác nền của [previousSeed]. */
    fun nextBirthdaySeed(previousSeed: Int? = null): Int {
        val prev = previousSeed?.let { bdayBackgroundOf(it) }
        var seed: Int
        var tries = 0
        do {
            seed = Random.nextInt()
            tries++
        } while (prev != null && tries < 50 && bdayBackgroundOf(seed).let { it.first == prev.first || it.second == prev.second })
        return seed
    }

    /** (chỉ số màu, chỉ số kiểu hiệu ứng) được suy ra từ seed; renderBirthday dùng đúng hai giá trị này. */
    private fun bdayBackgroundOf(seed: Int): Pair<Int, Int> {
        val r = Random(seed)
        return r.nextInt(BDAY_THEMES.size) to r.nextInt(BDAY_STYLE_COUNT)
    }

    private fun partyColor(rnd: Random): Int = PARTY_COLORS[rnd.nextInt(PARTY_COLORS.size)]

    private fun heartPath(cx: Float, cy: Float, s: Float): Path = Path().apply {
        moveTo(cx, cy + s * 0.9f)
        cubicTo(cx - s * 1.4f, cy + s * 0.1f, cx - s * 0.8f, cy - s * 0.9f, cx, cy - s * 0.3f)
        cubicTo(cx + s * 0.8f, cy - s * 0.9f, cx + s * 1.4f, cy + s * 0.1f, cx, cy + s * 0.9f)
        close()
    }

    /** Kiểu 0: hoa giấy rải khắp nền */
    private fun bdayConfetti(canvas: Canvas, rnd: Random) {
        repeat(90) {
            val x = rnd.nextFloat() * W
            val y = rnd.nextFloat() * H
            val p = fillPaint(partyColor(rnd), 120 + rnd.nextInt(90))
            canvas.save()
            canvas.rotate(rnd.nextFloat() * 360f, x, y)
            if (rnd.nextInt(3) == 0) {
                canvas.drawCircle(x, y, 6f + rnd.nextFloat() * 6f, p)
            } else {
                val w = 14f + rnd.nextFloat() * 20f
                canvas.drawRoundRect(RectF(x, y, x + w, y + w * 0.45f), 3f, 3f, p)
            }
            canvas.restore()
        }
    }

    /** Kiểu 1: bóng bay bay lên */
    private fun bdayBalloons(canvas: Canvas, rnd: Random) {
        repeat(11) {
            val rw = 46f + rnd.nextFloat() * 36f
            val rh = rw * 1.22f
            val cx = rnd.nextFloat() * W
            val cy = H * (0.1f + 0.85f * rnd.nextFloat())
            val color = partyColor(rnd).let { if (it == Color.WHITE) PARTY_COLORS[0] else it }
            val a = 110 + rnd.nextInt(50)
            // dây bóng
            val string = Path().apply {
                moveTo(cx, cy + rh)
                quadTo(cx + 26f, cy + rh + 60f, cx - 10f, cy + rh + 130f)
            }
            canvas.drawPath(string, strokePaint(Color.WHITE, 110, 3f))
            // nút thắt
            val knot = Path().apply {
                moveTo(cx, cy + rh - 4f)
                lineTo(cx - 9f, cy + rh + 12f)
                lineTo(cx + 9f, cy + rh + 12f)
                close()
            }
            canvas.drawPath(knot, fillPaint(color, a))
            canvas.drawOval(RectF(cx - rw, cy - rh, cx + rw, cy + rh), fillPaint(color, a))
            // vệt sáng
            canvas.drawOval(
                RectF(cx - rw * 0.55f, cy - rh * 0.65f, cx - rw * 0.2f, cy - rh * 0.25f),
                fillPaint(Color.WHITE, 90)
            )
        }
    }

    /** Kiểu 2: dây cờ tam giác treo phía trên + hoa giấy nhỏ */
    private fun bdayBunting(canvas: Canvas, rnd: Random) {
        val rows = listOf(150f to 70f, 330f to 55f)
        for ((rowIndex, row) in rows.withIndex()) {
            val (baseY, sag) = row
            val flags = 9
            val line = Path()
            for (i in 0..60) {
                val t = i / 60f
                val x = -20f + t * (W + 40f)
                val y = baseY + sin(t * PI.toFloat()) * sag
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            canvas.drawPath(line, strokePaint(Color.WHITE, 150, 4f))
            for (i in 0 until flags) {
                val t = (i + 0.5f) / flags
                val x = -20f + t * (W + 40f)
                val y = baseY + sin(t * PI.toFloat()) * sag
                val half = 38f
                val tri = Path().apply {
                    moveTo(x - half, y)
                    lineTo(x + half, y)
                    lineTo(x, y + 88f)
                    close()
                }
                canvas.drawPath(tri, fillPaint(PARTY_COLORS[(i + rowIndex * 3) % (PARTY_COLORS.size - 1)], 175))
            }
        }
        repeat(36) {
            val x = rnd.nextFloat() * W
            val y = 420f + rnd.nextFloat() * (H - 420f)
            canvas.drawCircle(x, y, 4f + rnd.nextFloat() * 5f, fillPaint(partyColor(rnd), 120 + rnd.nextInt(80)))
        }
    }

    /** Kiểu 3: pháo hoa */
    private fun bdayFireworks(canvas: Canvas, rnd: Random, theme: Theme) {
        val bursts = 4
        for (b in 0 until bursts) {
            val cx = W * (0.12f + 0.76f * rnd.nextFloat())
            val cy = H * (0.08f + 0.5f * rnd.nextFloat())
            val color = if (b % 2 == 0) theme.glow else partyColor(rnd)
            val n = 14
            val r0 = 30f
            val r1 = 120f + rnd.nextFloat() * 80f
            for (i in 0 until n) {
                val a = (i * 2.0 * PI / n).toFloat()
                val x0 = cx + cos(a) * r0
                val y0 = cy + sin(a) * r0
                val x1 = cx + cos(a) * r1
                val y1 = cy + sin(a) * r1
                canvas.drawLine(x0, y0, x1, y1, strokePaint(color, 140, 5f))
                canvas.drawCircle(cx + cos(a) * (r1 + 22f), cy + sin(a) * (r1 + 22f), 5f, fillPaint(color, 190))
            }
            canvas.drawCircle(cx, cy, 10f, fillPaint(Color.WHITE, 200))
        }
        repeat(30) {
            sparkle(canvas, rnd.nextFloat() * W, rnd.nextFloat() * H, 8f + rnd.nextFloat() * 14f, fillPaint(Color.WHITE, 150))
        }
    }

    /** Kiểu 4: trái tim */
    private fun bdayHearts(canvas: Canvas, rnd: Random) {
        repeat(26) {
            val s = 18f + rnd.nextFloat() * 46f
            val p = fillPaint(if (rnd.nextBoolean()) Color.WHITE else partyColor(rnd), 45 + rnd.nextInt(75))
            val x = rnd.nextFloat() * W
            val y = rnd.nextFloat() * H
            canvas.save()
            canvas.rotate(-25f + rnd.nextFloat() * 50f, x, y)
            canvas.drawPath(heartPath(x, y, s), p)
            canvas.restore()
        }
    }

    /** Kiểu 5: dải ruy băng (streamer) rủ từ trên xuống */
    private fun bdayStreamers(canvas: Canvas, rnd: Random) {
        val twoPi = (2.0 * PI).toFloat()
        repeat(8) { i ->
            val x0 = (i + 0.3f + 0.4f * rnd.nextFloat()) * (W / 8f)
            val len = 260f + rnd.nextFloat() * 360f
            val amp = 26f + rnd.nextFloat() * 26f
            val waveLen = 130f + rnd.nextFloat() * 90f
            val phase = rnd.nextFloat() * twoPi
            val path = Path()
            var y = -20f
            path.moveTo(x0, y)
            while (y < len) {
                y += 8f
                path.lineTo(x0 + sin(y / waveLen * twoPi + phase) * amp, y)
            }
            canvas.drawPath(path, strokePaint(partyColor(rnd), 150, 14f))
        }
        repeat(44) {
            val x = rnd.nextFloat() * W
            val y = 450f + rnd.nextFloat() * (H - 450f)
            val p = fillPaint(partyColor(rnd), 110 + rnd.nextInt(80))
            canvas.save()
            canvas.rotate(rnd.nextFloat() * 360f, x, y)
            canvas.drawRoundRect(RectF(x, y, x + 20f, y + 9f), 3f, 3f, p)
            canvas.restore()
        }
    }

    /** Kiểu 6: ánh nến ấm áp (bokeh vàng cam + lấp lánh) */
    private fun bdayCandleGlow(canvas: Canvas, rnd: Random, theme: Theme) {
        val warm = 0xFFFFD27A.toInt()
        repeat(14) {
            val r = 50f + rnd.nextFloat() * 170f
            val c = if (rnd.nextInt(3) == 0) theme.glow else warm
            canvas.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, r, fillPaint(c, 20 + rnd.nextInt(30)))
        }
        repeat(18) {
            val r = 5f + rnd.nextFloat() * 14f
            val paint = fillPaint(warm, 120 + rnd.nextInt(100)).apply {
                maskFilter = BlurMaskFilter(r * 0.8f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, r, paint)
        }
        repeat(26) {
            sparkle(canvas, rnd.nextFloat() * W, rnd.nextFloat() * H, 8f + rnd.nextFloat() * 16f, fillPaint(Color.WHITE, 170))
        }
    }

    /** Kiểu 7: những hộp quà nhỏ */
    private fun bdayGifts(canvas: Canvas, rnd: Random) {
        repeat(14) {
            val s = 44f + rnd.nextFloat() * 50f
            val x = rnd.nextFloat() * W
            val y = rnd.nextFloat() * H
            val box = partyColor(rnd).let { if (it == Color.WHITE) PARTY_COLORS[1] else it }
            canvas.save()
            canvas.rotate(-30f + rnd.nextFloat() * 60f, x, y)
            canvas.drawRoundRect(RectF(x - s / 2f, y - s / 2f, x + s / 2f, y + s / 2f), s * 0.1f, s * 0.1f, fillPaint(box, 105))
            val ribbon = fillPaint(Color.WHITE, 150)
            canvas.drawRect(x - s * 0.07f, y - s / 2f, x + s * 0.07f, y + s / 2f, ribbon)
            canvas.drawRect(x - s / 2f, y - s * 0.07f, x + s / 2f, y + s * 0.07f, ribbon)
            canvas.drawCircle(x - s * 0.14f, y - s * 0.58f, s * 0.14f, strokePaint(Color.WHITE, 150, 3f))
            canvas.drawCircle(x + s * 0.14f, y - s * 0.58f, s * 0.14f, strokePaint(Color.WHITE, 150, 3f))
            canvas.restore()
        }
    }

    private fun drawBirthdayDecor(canvas: Canvas, style: Int, rnd: Random, theme: Theme) {
        when (style) {
            0 -> bdayConfetti(canvas, rnd)
            1 -> bdayBalloons(canvas, rnd)
            2 -> bdayBunting(canvas, rnd)
            3 -> bdayFireworks(canvas, rnd, theme)
            4 -> bdayHearts(canvas, rnd)
            5 -> bdayStreamers(canvas, rnd)
            6 -> bdayCandleGlow(canvas, rnd, theme)
            else -> bdayGifts(canvas, rnd)
        }
        // Lớp tối nhẹ về phía dưới giúp chữ luôn dễ đọc
        val vignette = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x00000000, 0x33000000, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), vignette)
    }

    private val BIRTHDAY_WISHES = listOf(
        "Chúc mừng sinh nhật! Chúc bạn tuổi mới thật nhiều sức khỏe, bình an và niềm vui ngập tràn.",
        "Sinh nhật vui vẻ nhé! Mong mọi điều tốt đẹp nhất sẽ đến với bạn trong năm mới này.",
        "Thêm một tuổi mới, thêm thật nhiều hạnh phúc, thành công và những điều bạn mong ước!",
        "Chúc bạn luôn mạnh khỏe, rạng rỡ và được bao quanh bởi những người yêu thương.",
        "Chúc mừng ngày đặc biệt của bạn! Hy vọng hôm nay thật ấm áp và tràn ngập tiếng cười.",
        "Tuổi mới bình an, công việc thuận lợi, gia đình êm ấm và mọi dự định đều thành hiện thực nhé!",
        "Cảm ơn bạn đã xuất hiện trong cuộc sống của mình. Chúc bạn sinh nhật thật trọn vẹn!",
        "Chúc bạn một năm mới nhiều may mắn, luôn tươi trẻ và giữ mãi nụ cười trên môi.",
        "Sinh nhật là dịp để yêu thương bản thân hơn. Chúc bạn có một ngày thật đáng nhớ!",
        "Gửi bạn ngàn lời chúc tốt đẹp nhất: sức khỏe dồi dào, tài lộc đầy nhà, vạn sự như ý!"
    )

    /** Chọn ngẫu nhiên một lời chúc sinh nhật, tránh trùng với lời vừa dùng. */
    fun randomBirthdayWish(previous: String? = null): String {
        val pool = BIRTHDAY_WISHES.filter { it != previous }
        return pool.random()
    }

    private fun buildBirthdayBlocks(
        s: Float,
        name: String,
        wish: String,
        dateLabel: String,
        glow: Int
    ): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        centered(xamLayout("🎂", 150f * s, contentW), 10f * s)
        centered(xamLayout("CHÚC MỪNG SINH NHẬT", 48f * s, contentW, bold = true, color = XAM_GOLD), 18f * s)
        centered(xamLayout(name, 104f * s, contentW, bold = true), 20f * s)

        val pillLayout = xamLayout(dateLabel, 34f * s, contentW, bold = true)
        val pillTextW = (0 until pillLayout.lineCount).maxOf { pillLayout.getLineWidth(it) }
        val pillW = pillTextW + 80f * s
        val pillH = 64f * s
        blocks += XamBlock(pillH, 40f * s) { c, y ->
            val r = RectF((W - pillW) / 2f, y, (W + pillW) / 2f, y + pillH)
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, fillPaint(Color.WHITE, 45))
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, strokePaint(Color.WHITE, 210, 3f))
            // pillLayout rộng bằng contentW và đã căn giữa, nên chỉ cần đặt tại mép trái của vùng nội dung
            drawLayoutAt(c, pillLayout, left, y + (pillH - pillLayout.height) / 2f)
        }

        val pad = 40f * s
        val innerW = (contentW - 2 * pad).toInt()
        val wishLayout = xamLayout(wish, 42f * s, innerW, italic = true, alpha = 245)
        val cardH = pad * 2 + wishLayout.height
        blocks += XamBlock(cardH, 36f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardH)
            c.drawRoundRect(r, 48f * s, 48f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 48f * s, 48f * s, strokePaint(glow, 150, 3f))
            drawLayoutAt(c, wishLayout, left + pad, y + pad)
        }

        centered(xamLayout("🎉  🎈  🎁  🎈  🎉", 56f * s, contentW), 0f)
        return blocks
    }

    /** Vẽ thẻ chúc mừng sinh nhật (1080x1350). Nên gọi ở luồng nền. */
    fun renderBirthday(
        context: Context,
        name: String,
        wish: String,
        dateLabel: String,
        seed: Int = Random.nextInt()
    ): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        // Hai giá trị đầu của rnd luôn là (màu, kiểu nền) - xem bdayBackgroundOf()
        val theme = BDAY_THEMES[rnd.nextInt(BDAY_THEMES.size)]
        val styleIndex = rnd.nextInt(BDAY_STYLE_COUNT)
        drawBackgroundGradient(canvas, theme, rnd)
        drawBirthdayDecor(canvas, styleIndex, rnd, theme)

        // Hoa giấy lấp lánh
        val confetti = fillPaint(Color.WHITE, 190)
        repeat(26) {
            sparkle(canvas, rnd.nextFloat() * W, rnd.nextFloat() * H * 0.92f, 8f + rnd.nextFloat() * 18f, confetti)
        }

        val safeName = name.trim().take(40)
        val safeWish = wish.trim().ifEmpty { BIRTHDAY_WISHES.first() }
        val areaTop = 70f
        val areaH = 1030f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildBirthdayBlocks(s, safeName, safeWish, dateLabel, theme.glow)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.4f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName)
        return bmp
    }

    suspend fun renderBirthdayAsync(
        context: Context,
        name: String,
        wish: String,
        dateLabel: String,
        seed: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        renderBirthday(context, name, wish, dateLabel, seed)
    }

    // ---------------------------------------------------------------------
    //  THẺ ẢNH TAROT HÔM NAY
    // ---------------------------------------------------------------------

    private val TAROT_THEMES = listOf(
        Theme(0xFF1B1340.toInt(), 0xFF4A2C8A.toInt(), 0xFFE0C3FC.toInt()), // tím huyền bí
        Theme(0xFF0F0C29.toInt(), 0xFF302B63.toInt(), 0xFF8E9EFF.toInt()), // chàm nửa đêm
        Theme(0xFF2B0F4A.toInt(), 0xFF7B2D8E.toInt(), 0xFFFFC3E8.toInt()), // tím - hồng
        Theme(0xFF0B1F3A.toInt(), 0xFF2A4D8F.toInt(), 0xFFBFD7FF.toInt())  // xanh đêm
    )

    private fun buildTarotBlocks(s: Float, d: TarotShareData, glow: Int, painter: TarotArtPainter): List<XamBlock> {
        val left = 90f
        val contentW = W - 2 * left.toInt()
        val blocks = mutableListOf<XamBlock>()

        fun centered(layout: StaticLayout, gap: Float) {
            blocks += XamBlock(layout.height.toFloat(), gap) { c, y -> drawLayoutAt(c, layout, left, y) }
        }

        // Tiêu đề: biểu tượng là mặt sau lá bài (vẽ bằng Canvas) + chữ
        val titleLayout = xamLayout(
            "TAROT HÔM NAY", 50f * s, contentW, bold = true, color = XAM_GOLD, align = Layout.Alignment.ALIGN_NORMAL
        )
        val titleTextW = (0 until titleLayout.lineCount).maxOf { titleLayout.getLineWidth(it) }
        val iconH = 68f * s
        val iconW = iconH * 0.59f
        val iconGap = 18f * s
        val titleH = maxOf(titleLayout.height.toFloat(), iconH)
        blocks += XamBlock(titleH, 4f * s) { c, y ->
            val startX = (W - (iconW + iconGap + titleTextW)) / 2f
            painter.drawBack(c, RectF(startX, y + (titleH - iconH) / 2f, startX + iconW, y + (titleH + iconH) / 2f))
            drawLayoutAt(c, titleLayout, startX + iconW + iconGap, y + (titleH - titleLayout.height) / 2f)
        }
        centered(xamLayout(d.dateLabel, 30f * s, contentW, alpha = 225), 12f * s)

        // Lá bài vẽ bằng Canvas (cùng bộ vẽ với màn hình app)
        val card = TarotDeck.card(d.cardId)
        val cardH = 390f * s
        val cardW = cardH * 0.59f
        blocks += XamBlock(cardH, 16f * s) { c, y ->
            val cx = W / 2f
            val cy = y + cardH / 2f
            val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, cardH * 0.7f, withAlpha(glow, 110), withAlpha(glow, 0), Shader.TileMode.CLAMP)
            }
            c.drawCircle(cx, cy, cardH * 0.7f, halo)
            painter.drawFace(c, RectF(cx - cardW / 2f, y, cx + cardW / 2f, y + cardH), card, d.reversed, TarotArtTheme.DARK)
        }

        // Nhãn tên lá + xuôi/ngược
        val pillLayout = xamLayout("${d.cardName} • Lá ${d.orientation.lowercase()}", 34f * s, contentW, bold = true)
        val pillTextW = (0 until pillLayout.lineCount).maxOf { pillLayout.getLineWidth(it) }
        val pillW = pillTextW + 80f * s
        val pillH = 60f * s
        val pillColor = if (d.reversed) 0xFFC0392B.toInt() else 0xFF2E9E5B.toInt()
        blocks += XamBlock(pillH, 12f * s) { c, y ->
            val r = RectF((W - pillW) / 2f, y, (W + pillW) / 2f, y + pillH)
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, fillPaint(pillColor, 150))
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, strokePaint(Color.WHITE, 210, 3f))
            drawLayoutAt(c, pillLayout, left, y + (pillH - pillLayout.height) / 2f)
        }

        centered(xamLayout(d.keyword, 28f * s, contentW, bold = true, color = glow), 8f * s)
        centered(xamLayout(d.overview, 29f * s, contentW, italic = true, alpha = 240), 14f * s)

        val pad = 26f * s
        val innerW = (contentW - 2 * pad).toInt()
        val items = d.rows.map { (label, text) ->
            xamLayout(label, 26f * s, innerW, bold = true, color = glow, align = Layout.Alignment.ALIGN_NORMAL) to
                xamLayout(text, 27f * s, innerW, alpha = 240, align = Layout.Alignment.ALIGN_NORMAL)
        }
        val itemGap = 10f * s
        val cardBoxH = pad * 2 + items.sumOf { (a, b) -> (a.height + b.height).toDouble() }.toFloat() +
            itemGap * (items.size - 1).coerceAtLeast(0)
        blocks += XamBlock(cardBoxH, 12f * s) { c, y ->
            val r = RectF(left, y, left + contentW, y + cardBoxH)
            c.drawRoundRect(r, 40f * s, 40f * s, fillPaint(Color.WHITE, 40))
            c.drawRoundRect(r, 40f * s, 40f * s, strokePaint(Color.WHITE, 90, 2.5f))
            var cy = y + pad
            items.forEach { (a, b) ->
                drawLayoutAt(c, a, left + pad, cy); cy += a.height
                drawLayoutAt(c, b, left + pad, cy); cy += b.height + itemGap
            }
        }

        centered(xamLayout("✨ ${d.advice}", 30f * s, contentW, bold = true, color = XAM_GOLD), 8f * s)
        centered(xamLayout("Tarot chỉ mang tính giải trí", 23f * s, contentW, alpha = 170), 0f)
        return blocks
    }

    /** Vẽ thẻ ảnh Tarot hôm nay (1080x1350). Mã QR thu nhỏ (0.75) vì thẻ nhiều nội dung. Nên gọi ở luồng nền. */
    fun renderTarot(context: Context, data: TarotShareData, seed: Int = Random.nextInt()): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val theme = TAROT_THEMES[rnd.nextInt(TAROT_THEMES.size)]
        drawBackgroundGradient(canvas, theme, rnd)
        drawDecor(canvas, listOf(2, 8, 12).random(rnd), rnd, theme)

        val painter = TarotArtPainter()
        val areaTop = 50f
        val areaH = 1110f
        var s = 1f
        var blocks: List<XamBlock>
        var total: Float
        while (true) {
            blocks = buildTarotBlocks(s, data, theme.glow, painter)
            total = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat() - (blocks.lastOrNull()?.gapAfter ?: 0f)
            if (total <= areaH || s <= 0.5f) break
            s -= 0.04f
        }
        var y = areaTop + (areaH - total).coerceAtLeast(0f) / 2f
        blocks.forEach { b ->
            b.draw(canvas, y)
            y += b.height + b.gapAfter
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        drawFooter(canvas, appName, qrScale = 0.75f)
        return bmp
    }

    suspend fun renderTarotAsync(context: Context, data: TarotShareData): Bitmap =
        withContext(Dispatchers.Default) { renderTarot(context, data) }

}

/** Áp một Typeface tùy ý (font người dùng tải lên) lên đoạn chữ của thẻ nhật kí. */
private class DiaryTypefaceSpan(private val tf: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(p: TextPaint) {
        p.typeface = tf
    }

    override fun updateMeasureState(p: TextPaint) {
        p.typeface = tf
    }
}
