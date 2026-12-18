package com.mrwind.vn

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Dữ liệu bài kiểm tra MBTI rút gọn (20 câu, thang 5 mức). Tự soạn, chỉ mang tính tham khảo và giải trí. */
internal object MbtiEngine {
    class Question(val axis: Int, val dir: Int, val text: String)

    /** axis: 0 = E/I, 1 = S/N, 2 = T/F, 3 = J/P. dir = +1: đồng ý thì nghiêng về chữ đầu (E, S, T, J). */
    val QUESTIONS_20 = listOf(
        Question(0, 1, "Ở những buổi tụ tập đông người, mình thấy tràn đầy năng lượng."),
        Question(1, 1, "Mình tin vào những điều đã được kiểm chứng và kinh nghiệm thực tế hơn là linh cảm."),
        Question(2, 1, "Khi ra quyết định, mình ưu tiên lẽ phải và logic hơn cảm xúc của mọi người."),
        Question(3, 1, "Mình thích lên kế hoạch rõ ràng và làm theo đúng kế hoạch."),
        Question(0, -1, "Sau một ngày giao tiếp nhiều, mình cần ở một mình để nạp lại năng lượng."),
        Question(1, -1, "Mình hay mải nghĩ về những khả năng và ý tưởng chưa xảy ra."),
        Question(2, -1, "Mình dễ cảm nhận được tâm trạng của người khác, dù họ không nói ra."),
        Question(3, -1, "Mình thích để mọi thứ mở, tùy hứng xử lý khi có chuyện xảy ra."),
        Question(0, 1, "Mình dễ bắt chuyện và kết bạn với người lạ."),
        Question(1, 1, "Mình chú ý đến chi tiết cụ thể hơn là bức tranh toàn cảnh."),
        Question(2, 1, "Mình thẳng thắn góp ý dù có thể làm người khác mếch lòng."),
        Question(3, 1, "Mình thường xong việc từ sớm, không để dồn đến sát hạn."),
        Question(0, -1, "Mình thích suy nghĩ kỹ trong đầu rồi mới nói ra."),
        Question(1, -1, "Mình thích những ý tưởng mới lạ, khác thường hơn là cách làm quen thuộc."),
        Question(2, -1, "Giữ hòa khí trong nhóm quan trọng với mình hơn việc ai đúng ai sai."),
        Question(3, -1, "Mình làm việc hiệu quả nhất khi có áp lực phút chót."),
        Question(0, 1, "Mình thường là người chủ động rủ rê, khuấy động không khí."),
        Question(1, 1, "Mình thích hướng dẫn từng bước rõ ràng hơn là tự mày mò."),
        Question(2, 1, "Mình đánh giá một tình huống bằng lý trí hơn là bằng trái tim."),
        Question(3, 1, "Phòng ốc, giấy tờ của mình thường gọn gàng, có chỗ để riêng.")
    )

    /** Gói 40 câu = 20 câu của gói đơn giản + 20 câu bổ sung (mỗi cặp thêm 5 câu). */
    val QUESTIONS_40 = QUESTIONS_20 + listOf(
        Question(0, 1, "Mình thích làm việc nhóm hơn là làm một mình."),
        Question(1, 1, "Mình thích những công việc có kết quả cụ thể, nhìn thấy được."),
        Question(2, 1, "Mình sẵn sàng đưa ra quyết định khó dù biết sẽ làm ai đó buồn."),
        Question(3, 1, "Mình thấy yên tâm khi mọi việc đã được chốt rõ ràng."),
        Question(0, -1, "Mình có ít bạn thân hơn là nhiều người quen."),
        Question(1, -1, "Mình thường tìm ý nghĩa sâu xa đằng sau mọi chuyện."),
        Question(2, -1, "Mình dễ bị ảnh hưởng bởi cảm xúc khi quyết định."),
        Question(3, -1, "Mình thích giữ nhiều lựa chọn mở hơn là quyết định sớm."),
        Question(0, 1, "Mình thường nói ra suy nghĩ ngay khi nó xuất hiện trong đầu."),
        Question(1, 1, "Mình nhớ rõ những sự kiện đã xảy ra hơn là cảm nhận về chúng."),
        Question(2, 1, "Mình thích tranh luận để tìm ra điều đúng hơn là giữ êm chuyện."),
        Question(3, 1, "Mình thường chuẩn bị mọi thứ từ trước chuyến đi hay sự kiện."),
        Question(0, -1, "Mình thấy các buổi tiệc đông người khiến mình nhanh mệt."),
        Question(1, -1, "Mình dễ bị cuốn vào những viễn cảnh tưởng tượng về tương lai."),
        Question(2, -1, "Mình thấy nặng lòng khi thấy người khác bị tổn thương."),
        Question(3, -1, "Mình thấy kế hoạch chi tiết làm mình bị gò bó."),
        Question(0, -1, "Mình có thể ở nhà một mình nhiều ngày mà vẫn thấy thoải mái."),
        Question(1, -1, "Mình thường nhìn ra mối liên hệ giữa những chuyện tưởng như không liên quan."),
        Question(2, -1, "Mình thường cân nhắc cảm xúc của mọi người trước khi nói ra ý kiến."),
        Question(3, -1, "Mình hay làm nhiều việc cùng lúc và chuyển qua lại giữa chúng.")
    )

    /** Chọn bộ câu hỏi theo số câu: 20 (đơn giản) hoặc 40 (kỹ càng). */
    fun questionsFor(count: Int): List<Question> = if (count >= 40) QUESTIONS_40 else QUESTIONS_20

    class Axis(val first: String, val second: String, val firstName: String, val secondName: String)

    val AXES = listOf(
        Axis("E", "I", "Hướng ngoại", "Hướng nội"),
        Axis("S", "N", "Giác quan", "Trực giác"),
        Axis("T", "F", "Lý trí", "Cảm xúc"),
        Axis("J", "P", "Nguyên tắc", "Linh hoạt")
    )

    /** firstPct: phần trăm nghiêng về chữ đầu của từng cặp (E, S, T, J). */
    class Result(val type: String, val firstPct: IntArray, val count: Int)

    class Info(val name: String, val desc: String, val strengths: String, val watch: String, val careers: String)

    /** answers: mỗi câu 0..4 (0 = hoàn toàn không đồng ý, 4 = hoàn toàn đồng ý). */
    fun calculate(answers: List<Int>): Result {
        val sums = IntArray(4)
        val counts = IntArray(4)
        val qs = questionsFor(answers.size)
        qs.forEachIndexed { i, q ->
            sums[q.axis] += (answers[i] - 2) * q.dir
            counts[q.axis] += 1
        }
        val pct = IntArray(4)
        val sb = StringBuilder()
        for (a in 0 until 4) {
            val maxAbs = (counts[a] * 2).coerceAtLeast(1)
            pct[a] = (50 + sums[a] * 50 / maxAbs).coerceIn(0, 100)
            // Hòa 50/50 thì lấy chữ thứ hai (I, N, F, P)
            sb.append(if (sums[a] > 0) AXES[a].first else AXES[a].second)
        }
        return Result(sb.toString(), pct, qs.size)
    }

    val INFO: Map<String, Info> = mapOf(
        "INTJ" to Info("Nhà chiến lược", "Độc lập, nhìn xa và có chính kiến. Thích biến ý tưởng lớn thành kế hoạch cụ thể.", "Tư duy chiến lược, kỷ luật, quyết đoán.", "Dễ cứng nhắc, ít bộc lộ cảm xúc, đôi khi đòi hỏi quá cao.", "Phân tích, kỹ sư, quản lý dự án, nghiên cứu."),
        "INTP" to Info("Nhà tư duy", "Tò mò, thích phân tích và tìm hiểu bản chất của vấn đề.", "Logic sắc bén, sáng tạo, linh hoạt trong ý tưởng.", "Hay trì hoãn, ngại giao tiếp, dễ sa vào suy nghĩ mà ít hành động.", "Lập trình, nghiên cứu, phân tích dữ liệu, học thuật."),
        "ENTJ" to Info("Nhà lãnh đạo", "Quyết đoán, tổ chức tốt, thích dẫn dắt người khác đạt mục tiêu.", "Tầm nhìn, hiệu quả, tự tin.", "Có thể áp đặt, thiếu kiên nhẫn với người chậm hơn.", "Quản lý, khởi nghiệp, tư vấn, kinh doanh."),
        "ENTP" to Info("Người tranh biện", "Nhanh trí, thích thử thách và những ý tưởng mới.", "Sáng tạo, thuyết phục, thích nghi nhanh.", "Dễ chán, khó theo đến cùng, thích cãi cho vui.", "Marketing, khởi nghiệp, truyền thông, tư vấn."),
        "INFJ" to Info("Người che chở", "Sâu sắc, giàu lý tưởng, quan tâm đến người khác một cách lặng lẽ.", "Thấu cảm, có định hướng, kiên trì.", "Dễ kiệt sức vì gánh cho người khác, khó mở lòng.", "Tư vấn, giáo dục, viết lách, công tác xã hội."),
        "INFP" to Info("Người hòa giải", "Nhẹ nhàng, giàu trí tưởng tượng, sống theo giá trị của bản thân.", "Đồng cảm, sáng tạo, chân thành.", "Hay lý tưởng hóa, nhạy cảm với chỉ trích, khó quyết định.", "Viết lách, thiết kế, nghệ thuật, tâm lý."),
        "ENFJ" to Info("Người dẫn dắt", "Ấm áp, truyền cảm hứng, giỏi kết nối và động viên mọi người.", "Giao tiếp tốt, thấu cảm, biết tổ chức.", "Dễ ôm việc của người khác, quá để tâm đến sự công nhận.", "Giáo viên, nhân sự, truyền thông, huấn luyện."),
        "ENFP" to Info("Người truyền cảm hứng", "Nhiệt tình, giàu ý tưởng, thích khám phá và kết nối.", "Sáng tạo, lạc quan, dễ gần.", "Dễ phân tán, bỏ dở giữa chừng, hay thay đổi.", "Sáng tạo nội dung, marketing, đào tạo, nghệ thuật."),
        "ISTJ" to Info("Người trách nhiệm", "Chín chắn, đáng tin cậy, làm việc có nguyên tắc.", "Cẩn thận, kỷ luật, kiên định.", "Ngại thay đổi, đôi khi quá khuôn mẫu.", "Kế toán, hành chính, pháp lý, kỹ thuật."),
        "ISFJ" to Info("Người bảo vệ", "Tận tâm, chu đáo, luôn sẵn sàng giúp đỡ người thân.", "Tỉ mỉ, kiên nhẫn, trung thành.", "Khó từ chối, dễ ôm đồm, ngại nói điều mình cần.", "Y tế, giáo dục, chăm sóc khách hàng, hành chính."),
        "ESTJ" to Info("Người điều hành", "Thực tế, tổ chức giỏi, thích trật tự và kết quả rõ ràng.", "Quyết đoán, có tổ chức, đáng tin.", "Dễ cứng nhắc, ít để ý cảm xúc người khác.", "Quản lý, vận hành, tài chính, quân đội."),
        "ESFJ" to Info("Người chăm sóc", "Thân thiện, chu đáo, thích giữ hòa khí và chăm lo cho mọi người.", "Hòa đồng, biết quan tâm, có trách nhiệm.", "Dễ bị ảnh hưởng bởi lời khen chê, khó nói lời từ chối.", "Điều dưỡng, giáo viên, tổ chức sự kiện, dịch vụ khách hàng."),
        "ISTP" to Info("Nhà kỹ thuật", "Điềm tĩnh, thực tế, thích tự tay tìm hiểu và sửa chữa mọi thứ.", "Bình tĩnh, linh hoạt, khéo tay.", "Ít chia sẻ, dễ chán việc lặp lại.", "Kỹ thuật, cơ khí, an ninh mạng, thủ công."),
        "ISFP" to Info("Người nghệ sĩ", "Dịu dàng, nhạy cảm với cái đẹp, sống tự do theo cách riêng.", "Tinh tế, chân thành, linh hoạt.", "Ngại xung đột, khó lập kế hoạch dài hạn.", "Thiết kế, nhiếp ảnh, nấu ăn, chăm sóc sức khỏe."),
        "ESTP" to Info("Người năng động", "Hoạt bát, thực tế, thích hành động và phản ứng nhanh.", "Quyết đoán, ứng biến tốt, giao tiếp dễ.", "Dễ bốc đồng, thiếu kiên nhẫn với kế hoạch dài.", "Bán hàng, kinh doanh, thể thao, tổ chức sự kiện."),
        "ESFP" to Info("Người trình diễn", "Vui vẻ, hào hứng, thích sống trọn từng khoảnh khắc cùng mọi người.", "Hòa đồng, lạc quan, tạo không khí.", "Dễ xao nhãng, ngại việc khô khan và lên kế hoạch.", "Biểu diễn, du lịch, truyền thông, chăm sóc khách hàng.")
    )

    fun infoOf(type: String): Info = INFO[type] ?: Info(type, "", "", "", "")
}

/** Lưu đáp án lần làm gần nhất và lịch sử các lần làm (tối đa 10). */
internal object MbtiStore {
    private fun prefs(context: Context) = context.getSharedPreferences("mbti_store", Context.MODE_PRIVATE)

    fun loadAnswers(context: Context): List<Int>? {
        val s = prefs(context).getString("answers", "").orEmpty()
        if (s.length != 20 && s.length != 40) return null
        val list = s.map { it - '0' }
        return if (list.all { it in 0..4 }) list else null
    }

    fun saveAnswers(context: Context, answers: List<Int>) {
        prefs(context).edit().putString("answers", answers.joinToString("")).apply()
    }

    /** Mỗi dòng: "dd/MM/yyyy|LOẠI|SỐ CÂU" (các dòng cũ chỉ có 2 phần). */
    fun loadHistory(context: Context): List<String> =
        prefs(context).getString("history", "").orEmpty().split('\n').filter { it.contains('|') }

    fun addHistory(context: Context, type: String, count: Int): List<String> {
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }
        val entry = fmt.format(Date(TrueTime.now())) + "|" + type + "|" + count
        val list = (listOf(entry) + loadHistory(context)).take(10)
        prefs(context).edit().putString("history", list.joinToString("\n")).apply()
        return list
    }
}

private enum class MbtiStage { INTRO, QUIZ, LOADING, RESULT }

private fun mbtiTint(palette: AdaptivePalette, accent: Color): Color =
    if (palette.isMono) palette.textPrimary else palette.accentText(accent)

/** Thẻ "Kiểm tra MBTI": 20 câu, màn chờ chấm điểm 2-4 giây, kết quả có tải ảnh, chia sẻ và lịch sử. */
@Composable
internal fun MbtiSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tint = mbtiTint(palette, accentColor)
    val savedAnswers = remember { MbtiStore.loadAnswers(context) }
    var packSize by remember { mutableStateOf(savedAnswers?.size ?: 20) }
    val total = packSize
    val questions = remember(packSize) { MbtiEngine.questionsFor(packSize) }
    var answers by remember { mutableStateOf(savedAnswers ?: List(20) { -1 }) }
    var result by remember { mutableStateOf(savedAnswers?.let { MbtiEngine.calculate(it) }) }
    var stage by remember { mutableStateOf(if (savedAnswers != null) MbtiStage.RESULT else MbtiStage.INTRO) }
    var qIndex by remember { mutableStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var loadingMs by remember { mutableStateOf(3000L) }
    var history by remember { mutableStateOf(MbtiStore.loadHistory(context)) }
    var isSavingCard by remember { mutableStateOf(false) }

    val effectiveStage = if ((stage == MbtiStage.LOADING || stage == MbtiStage.RESULT) && result == null) MbtiStage.INTRO else stage

    fun renderBitmap(r: MbtiEngine.Result): Bitmap =
        MbtiCardRenderer.render(context, r, accentColor.toArgb(), palette.isMono)

    fun renderAndSaveCard() {
        val r = result ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { renderBitmap(r) }
                ShareCardHelper.saveToGalleryAsync(context, bmp, "MBTI")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ MBTI vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) renderAndSaveCard()
        else Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
    }

    fun saveCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveCard()
        }
    }

    fun shareCard() {
        val r = result ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { renderBitmap(r) }
                CardSharer.share(context, bmp, "MBTI")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    fun startQuiz(size: Int) {
        packSize = size
        answers = List(size) { -1 }
        qIndex = 0
        locked = false
        stage = MbtiStage.QUIZ
    }

    fun finishQuiz() {
        val res = MbtiEngine.calculate(answers)
        result = res
        MbtiStore.saveAnswers(context, answers)
        history = MbtiStore.addHistory(context, res.type, res.count)
        loadingMs = kotlin.random.Random.nextLong(2000L, 4001L)
        stage = MbtiStage.LOADING
    }

    fun answer(level: Int) {
        if (locked) return
        locked = true
        val list = answers.toMutableList()
        list[qIndex] = level
        answers = list
        scope.launch {
            delay(180)
            if (qIndex < total - 1) qIndex += 1 else finishQuiz()
            locked = false
        }
    }

    CollapsibleSectionCard(
        title = "Kiểm tra MBTI",
        badgeText = result?.type ?: "Chưa làm",
        accentColor = accentColor,
        darkAccentText = true,
        palette = palette,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        when (effectiveStage) {
            MbtiStage.INTRO -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Trả lời theo cảm giác đầu tiên của bạn, không có đáp án đúng hay sai. " +
                        "Kết quả cho biết bạn nghiêng về bên nào ở bốn cặp: Hướng ngoại hay Hướng nội, " +
                        "Giác quan hay Trực giác, Lý trí hay Cảm xúc, Nguyên tắc hay Linh hoạt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                MbtiPackCard(
                    title = "Gói 20 câu · Đơn giản",
                    subtitle = "Khoảng 3 phút, mỗi cặp 5 câu. Phù hợp để xem nhanh xu hướng của bạn.",
                    solid = true,
                    accentColor = accentColor,
                    palette = palette,
                    onClick = { startQuiz(20) }
                )
                MbtiPackCard(
                    title = "Gói 40 câu · Kỹ càng",
                    subtitle = "Khoảng 6 phút, mỗi cặp 10 câu. Kết quả ổn định hơn, ít bị lệch bởi vài câu trả lời.",
                    solid = false,
                    accentColor = accentColor,
                    palette = palette,
                    onClick = { startQuiz(40) }
                )
                Text(
                    "Bài test tự soạn, chỉ mang tính tham khảo và giải trí, không phải bài MBTI chính thức.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            MbtiStage.QUIZ -> {
                val q = questions[qIndex.coerceIn(0, total - 1)]
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Câu ${qIndex + 1}/$total", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (qIndex > 0) {
                            Text(
                                "Quay lại",
                                color = tint,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { if (!locked) qIndex -= 1 }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(palette.subtleBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(qIndex.toFloat() / total)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(tint)
                        )
                    }
                    Text(
                        q.text,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp)
                            .padding(top = 8.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (level in 0 until 5) {
                            MbtiScaleButton(
                                level = level,
                                selected = answers[qIndex] == level,
                                tint = tint,
                                palette = palette,
                                onClick = { answer(level) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Không đồng ý", color = palette.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("Tạm tạm", color = palette.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        Text("Đồng ý", color = palette.textSecondary, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                }
            }

            MbtiStage.LOADING -> MbtiLoadingPanel(
                finalType = result?.type ?: "INFP",
                durationMs = loadingMs,
                accentColor = accentColor,
                palette = palette,
                onDone = { stage = MbtiStage.RESULT }
            )

            MbtiStage.RESULT -> {
                val r = result
                if (r != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MbtiResultContent(r, accentColor, palette)

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GlassPillButton(
                                onClick = { saveCard() },
                                accentColor = accentColor,
                                palette = palette,
                                style = GlassPillStyle.SOLID,
                                enabled = !isSavingCard,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isSavingCard) "Đang tạo..." else "Tải ảnh",
                                        fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1
                                    )
                                }
                            }
                            GlassPillButton(
                                onClick = { shareCard() },
                                accentColor = accentColor,
                                palette = palette,
                                style = GlassPillStyle.GLASS,
                                enabled = !isSavingCard,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chia sẻ", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                                }
                            }
                        }
                        GlassPillButton(
                            onClick = { stage = MbtiStage.INTRO },
                            accentColor = accentColor,
                            palette = palette,
                            style = GlassPillStyle.GLASS,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Làm lại / đổi gói câu hỏi", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tint)
                        }
                        if (history.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Các lần làm gần đây", color = palette.textPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                history.take(5).forEach { line ->
                                    val parts = line.split('|')
                                    Text(
                                        "• ${parts.getOrElse(0) { "" }} — ${parts.getOrElse(1) { "" }}" +
                                            (parts.getOrNull(2)?.let { " ($it câu)" } ?: ""),
                                        color = palette.textSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MbtiPackCard(
    title: String,
    subtitle: String,
    solid: Boolean,
    accentColor: Color,
    palette: AdaptivePalette,
    onClick: () -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accentColor,
        palette = palette,
        style = if (solid) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(subtitle, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun MbtiScaleButton(
    level: Int,
    selected: Boolean,
    tint: Color,
    palette: AdaptivePalette,
    onClick: () -> Unit
) {
    val dot = when (level) {
        0, 4 -> 30.dp
        1, 3 -> 24.dp
        else -> 18.dp
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(dot)
                .clip(CircleShape)
                .background(if (selected) tint else Color.Transparent)
                .border(1.5.dp, if (selected) tint else palette.textSecondary.copy(alpha = 0.6f), CircleShape)
        )
    }
}

@Composable
private fun MbtiLoadingPanel(
    finalType: String,
    durationMs: Long,
    accentColor: Color,
    palette: AdaptivePalette,
    onDone: () -> Unit
) {
    val tint = mbtiTint(palette, accentColor)
    val border = if (palette.isMono) Color.White.copy(alpha = 0.35f) else accentColor.copy(alpha = 0.35f)
    val infinite = rememberInfiniteTransition(label = "mbti_loading")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "mbti_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mbti_pulse"
    )
    var elapsed by remember { mutableStateOf(0L) }
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(durationMs) {
        val start = System.currentTimeMillis()
        while (true) {
            val e = System.currentTimeMillis() - start
            elapsed = e
            if (e >= durationMs) break
            delay(60)
        }
        currentOnDone()
    }
    val frame = (elapsed / 90L).toInt()
    val frac = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val message = when {
        frac < 0.25f -> "Đang tổng hợp câu trả lời"
        frac < 0.50f -> "Đang cân nhắc bốn cặp E/I, S/N, T/F, J/P"
        frac < 0.75f -> "Đang xác định loại tính cách"
        else -> "Đang chuẩn bị kết quả"
    }
    val dots = ".".repeat((elapsed / 360L).toInt() % 3 + 1).padEnd(3, ' ')

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .padding(vertical = 8.dp)
    ) {
        Text(
            "🧩",
            fontSize = 40.sp,
            modifier = Modifier
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .rotate(spin)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 4) {
                val locked = frac >= 0.22f * (i + 1)
                val ax = MbtiEngine.AXES[i]
                val letter = if (locked) {
                    finalType.getOrElse(i) { '?' }.toString()
                } else if (kotlin.random.Random(frame * 31 + i * 7).nextBoolean()) ax.first else ax.second
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.subtleBg)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                ) {
                    Text(letter, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = tint)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            message + dots,
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(6.dp)
                .clip(CircleShape)
                .background(palette.subtleBg)
                .border(0.5.dp, border, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}

@Composable
private fun MbtiResultContent(r: MbtiEngine.Result, accentColor: Color, palette: AdaptivePalette) {
    val tint = mbtiTint(palette, accentColor)
    val info = MbtiEngine.infoOf(r.type)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("Kết quả của bạn · Gói ${r.count} câu", color = palette.textSecondary, fontSize = 13.sp)
            Text(
                r.type,
                color = tint,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            )
            Text(info.name, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text(info.desc, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)

        for (a in 0 until 4) {
            MbtiAxisBar(a, r.firstPct[a], tint, palette)
        }

        MbtiTextBlock("Điểm mạnh", info.strengths, palette)
        MbtiTextBlock("Cần lưu ý", info.watch, palette)
        MbtiTextBlock("Nghề nghiệp gợi ý", info.careers, palette)

        Text(
            "Bài test tự soạn, chỉ mang tính tham khảo và giải trí, không phải bài MBTI chính thức.",
            color = palette.textSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun MbtiAxisBar(axis: Int, firstPct: Int, tint: Color, palette: AdaptivePalette) {
    val ax = MbtiEngine.AXES[axis]
    val firstWins = firstPct > 50
    val secondWins = !firstWins
    val share = if (firstWins) firstPct else 100 - firstPct
    Column {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                "${ax.first} · ${ax.firstName}",
                fontSize = 13.sp,
                fontWeight = if (firstWins) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (firstWins) tint else palette.textSecondary
            )
            Text(
                "${ax.second} · ${ax.secondName}",
                fontSize = 13.sp,
                fontWeight = if (secondWins) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (secondWins) tint else palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(palette.subtleBg)
        ) {
            // Phần tô màu nằm về phía bên đang thắng
            Box(
                modifier = Modifier
                    .align(if (firstWins) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxWidth(share / 100f)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("$firstPct%", fontSize = 12.sp, color = palette.textSecondary)
            Text("${100 - firstPct}%", fontSize = 12.sp, color = palette.textSecondary)
        }
    }
}

@Composable
private fun MbtiTextBlock(title: String, body: String, palette: AdaptivePalette) {
    Column {
        Text(title, color = palette.textPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
        Text(body, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Vẽ thẻ ảnh kết quả MBTI (1080x1350) để tải về hoặc chia sẻ. */
internal object MbtiCardRenderer {
    private const val W = 1080
    private const val H = 1350

    fun render(context: Context, r: MbtiEngine.Result, accent: Int, mono: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val info = MbtiEngine.infoOf(r.type)
        val white = android.graphics.Color.WHITE
        val black = android.graphics.Color.BLACK
        val ink = if (mono) white else 0xFF2B2B2B.toInt()
        val sub = if (mono) 0xFFA1A1AA.toInt() else 0xFF666666.toInt()
        val bar = if (mono) white else ColorUtils.blendARGB(accent, black, 0.22f)
        val track = if (mono) 0x33FFFFFF else ColorUtils.blendARGB(white, accent, 0.18f)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        if (mono) {
            c.drawColor(black)
        } else {
            bg.shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                ColorUtils.blendARGB(white, accent, 0.30f),
                ColorUtils.blendARGB(white, accent, 0.07f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)
        }

        fun text(s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean, align: Paint.Align, spacing: Float = 0f) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.textSize = size
            p.color = color
            p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            p.textAlign = align
            p.letterSpacing = spacing
            c.drawText(s, x, y, p)
        }

        text("KIỂM TRA MBTI", W / 2f, 130f, 40f, sub, true, Paint.Align.CENTER, 0.15f)
        text(r.type, W / 2f, 320f, 190f, bar, true, Paint.Align.CENTER, 0.08f)
        text(info.name, W / 2f, 400f, 56f, ink, true, Paint.Align.CENTER)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.textSize = 36f
        tp.color = sub
        val layout = StaticLayout.Builder.obtain(info.desc, 0, info.desc.length, tp, 880)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1.1f)
            .build()
        c.save()
        c.translate(100f, 440f)
        layout.draw(c)
        c.restore()

        // Các thanh phần trăm: nội dung phải kết thúc trước y ≈ 1100 để chừa chỗ cho mã QR ở góc dưới bên phải
        var y = 440f + layout.height + 60f
        val step = ((1090f - y - 72f) / 3f).coerceIn(112f, 140f)
        val left = 100f
        val right = 980f
        for (a in 0 until 4) {
            val ax = MbtiEngine.AXES[a]
            val pct = r.firstPct[a]
            val firstWins = pct > 50
            val secondWins = !firstWins // hòa 50/50 thì lấy chữ thứ hai, giống cách chọn chữ cái của loại
            text("${ax.first} · ${ax.firstName}", left, y, 34f, if (firstWins) bar else sub, firstWins, Paint.Align.LEFT)
            text("${ax.second} · ${ax.secondName}", right, y, 34f, if (secondWins) bar else sub, secondWins, Paint.Align.RIGHT)
            val top = y + 16f
            val rr = 14f
            val tr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = track }
            c.drawRoundRect(RectF(left, top, right, top + 28f), rr, rr, tr)
            // Phần tô màu nằm về phía bên đang thắng
            val share = if (firstWins) pct else 100 - pct
            if (share > 0) {
                val fr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bar }
                val w = (right - left) * share / 100f
                val rect = if (firstWins) RectF(left, top, left + w, top + 28f) else RectF(right - w, top, right, top + 28f)
                c.drawRoundRect(rect, rr, rr, fr)
            }
            text("$pct%", left, top + 28f + 38f, 30f, sub, false, Paint.Align.LEFT)
            text("${100 - pct}%", right, top + 28f + 38f, 30f, sub, false, Paint.Align.RIGHT)
            y += step
        }

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        val noteP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 28f; color = sub; textAlign = Paint.Align.CENTER }
        val note = TextUtils.ellipsize("Gói ${r.count} câu · Chỉ mang tính giải trí", noteP, 620f, TextUtils.TruncateAt.END).toString()
        c.drawText(note, W / 2f, 1235f, noteP)
        // Chân trang giống các thẻ khác: tên app, "by Mr.Wind" và mã QR tải app ở góc dưới bên phải
        val nameP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 30f; color = sub; textAlign = Paint.Align.CENTER }
        val byP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f; color = sub; textAlign = Paint.Align.CENTER }
        c.drawText(TextUtils.ellipsize(appName, nameP, 620f, TextUtils.TruncateAt.END).toString(), W / 2f, 1292f, nameP)
        c.drawText("by Mr.Wind", W / 2f, 1328f, byP)
        QrCodeGen.drawDownloadQr(c, W, H, 0.75f)
        return bmp
    }
}
