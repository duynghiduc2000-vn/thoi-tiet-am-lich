package com.mrwind.vn

import android.content.Context
import android.graphics.Paint as NativePaint
import android.graphics.Rect as NativeRect
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/*
 * HIỆU ỨNG SINH NHẬT (nền ứng dụng)
 *  - Cờ đuôi nheo treo ở mép trên, dòng chữ "Happy Birthday to [Tên]" (mờ dần khi cuộn xuống)
 *  - Bóng bay bay lên, pháo giấy rơi, sao lấp lánh
 *  - Bánh kem với NẾN SỐ TUỔI (mỗi chữ số là một cây nến có lửa cháy), hộp quà lắc lư nhẹ ở hai bên
 *
 * Hiện đúng 1 ngày: ngày sinh nhật lấy từ Thông tin cá nhân. Ngày đó thay thế hiệu ứng Tết / Giáng sinh,
 * hết ngày thì các hiệu ứng ấy tự hiện lại (xem khối "festive" trong MainActivity).
 * Nhạc nền cũng đổi sang bài chúc mừng sinh nhật (res/raw/happy_birthday.mp3).
 *
 * Chạy trên Canvas, một vòng lặp 120s (mọi chuyển động dùng p * số nguyên nên lặp liền mạch).
 * Bố cục vẽ theo khung 250 đơn vị ngang rồi phóng theo chiều rộng màn hình.
 * Bánh kem đặt chính giữa đáy màn hình, thân bánh cao vừa đủ để nút "+" của tab Nhật kí nằm lọt bên trong
 * (nút nằm đè lên bánh). Hai bên bánh là các chồng hộp quà.
 */

/*
 * ===== BẢN TEST =====
 * BD_TEST_FORCE = false : ĐÃ KHÓA, hiệu ứng + nhạc chỉ hiện đúng ngày sinh nhật (lấy từ Thông tin cá nhân).
 * BD_TEST_FORCE = true  : bản test, luôn hiện bất kể hôm nay là ngày nào
 *                         (chưa nhập Thông tin cá nhân thì dùng tên "Bạn", tuổi 25 để xem thử).
 */
private const val BD_TEST_FORCE = false
private const val BD_TEST_NAME = "Bạn"
private const val BD_TEST_AGE = 25

private const val BD_LOOP_MS = 120_000L
private const val BD_TWO_PI = (2.0 * PI).toFloat()

/** Thông tin để vẽ: tên gọi và số tuổi (năm hiện tại - năm sinh). */
data class BirthdayFxInfo(val name: String, val age: Int)

object BirthdayFx {
    /** Hôm nay là sinh nhật (hoặc đang bật bản test) -> thông tin để vẽ; không phải -> null. */
    fun today(context: Context): BirthdayFxInfo? {
        val info = try {
            PersonalInfoStore.load(context)
        } catch (_: Exception) {
            null
        }
        val year = trueCalendar(AppTz.local()).get(Calendar.YEAR)
        val age = if (info != null) (year - info.year).coerceIn(1, 120) else BD_TEST_AGE
        val name = info?.firstName?.trim().orEmpty()
        if (info != null && PersonalInfoHelper.isBirthdayToday(info)) return BirthdayFxInfo(name, age)
        if (BD_TEST_FORCE) return BirthdayFxInfo(name.ifEmpty { BD_TEST_NAME }, age)
        return null
    }
}

private val BD_PAL = listOf(
    Color(0xFFED93B1), Color(0xFFFAC775), Color(0xFF5DCAA5),
    Color(0xFFAFA9EC), Color(0xFF85B7EB), Color(0xFFF0997B)
)
private val BD_PAL_LT = listOf(
    Color(0xFFD4537E), Color(0xFFBA7517), Color(0xFF0F6E56),
    Color(0xFF534AB7), Color(0xFF185FA5), Color(0xFF993C1D)
)
private val BD_CANDLE = listOf(Color(0xFF85B7EB), Color(0xFF5DCAA5), Color(0xFFAFA9EC))
private val BD_SPARK_DARK = listOf(Color(0xFFFFF3C4), Color(0xFFFFFFFF), Color(0xFFFAC775))
private val BD_SPARK_LIGHT = listOf(Color(0xFFE0A21B), Color(0xFFD4537E), Color(0xFF7F77DD))
private val BD_BALLOON_X = floatArrayOf(24f, 62f, 102f, 142f, 186f, 226f, 42f, 206f, 122f)

private val BD_FLAG: Path = Path().apply {
    moveTo(-8f, 0f)
    lineTo(8f, 0f)
    lineTo(0f, 19f)
    close()
}

// Ngôi sao 4 cánh bán kính 1, phóng to bằng scale khi vẽ
private val BD_STAR: Path = Path().apply {
    for (i in 0 until 8) {
        val g = i * (PI / 4.0).toFloat() - (PI / 2.0).toFloat()
        val q = if (i % 2 == 1) 0.22f else 1f
        val px = cos(g) * q
        val py = sin(g) * q
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun bdSin(p: Float, freq: Int, phase: Float): Float = sin(BD_TWO_PI * (p * freq + phase))

private fun bdFract(v: Float): Float = v - floor(v)

/** Đường cong bậc hai (đổi sang cubic cho chắc chắn dùng được ở mọi phiên bản Compose). */
private fun Path.bdQuad(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
    cubicTo(
        x0 + (cx - x0) * 2f / 3f, y0 + (cy - y0) * 2f / 3f,
        x1 + (cx - x1) * 2f / 3f, y1 + (cy - y1) * 2f / 3f,
        x1, y1
    )
}

private fun DrawScope.bdStar(x: Float, y: Float, r: Float, color: Color) {
    withTransform({
        translate(x, y)
        scale(r, r, Offset.Zero)
    }) {
        drawPath(BD_STAR, color)
    }
}

// ---------------------------------------------------------------------------------------------
// Chữ
// ---------------------------------------------------------------------------------------------

private fun DrawScope.bdText(
    str: String, x: Float, baseline: Float, size: Float,
    fill: Color, outline: Color, outW: Float,
    fp: NativePaint, sp: NativePaint
) {
    fp.textSize = size
    fp.color = fill.toArgb()
    sp.textSize = size
    sp.color = outline.toArgb()
    sp.strokeWidth = outW
    drawIntoCanvas { c ->
        c.nativeCanvas.drawText(str, x, baseline, sp)
        c.nativeCanvas.drawText(str, x, baseline, fp)
    }
}

/** Một dòng chữ căn giữa, từng chữ nhún nhẹ và đổi màu; tự thu nhỏ nếu quá rộng. */
private fun DrawScope.bdTextLine(
    str: String, base: Float, cy: Float, p: Float, shift: Int, width: Float,
    isDark: Boolean, alpha: Float, fp: NativePaint, sp: NativePaint
) {
    fp.textSize = base
    val maxW = width - 30f
    val tw = fp.measureText(str)
    val fs = if (tw > maxW) base * maxW / tw else base
    fp.textSize = fs
    val n = str.length
    val ws = FloatArray(n) { fp.measureText(str, it, it + 1) }
    var total = 0f
    for (v in ws) total += v
    var x = (width - total) / 2f
    val cols = if (isDark) BD_PAL else BD_PAL_LT
    // 240 bước mỗi vòng (đổi màu mỗi 0,5 giây); 240 chia hết cho 6 nên khớp vòng lặp
    val step = floor(p * 240f).toInt()
    val outline = if (isDark) Color(0xFF0C122D).copy(alpha = 0.7f * alpha) else Color.White.copy(alpha = 0.9f * alpha)
    for (i in 0 until n) {
        val y = cy + 2f * bdSin(p, 57, i * 0.0796f + shift * 0.1f)
        val fill = cols[(i + step + shift) % 6].copy(alpha = alpha)
        bdText(str.substring(i, i + 1), x, y + fs * 0.35f, fs, fill, outline, 3f, fp, sp)
        x += ws[i]
    }
}

// ---------------------------------------------------------------------------------------------
// Cờ, bóng bay, pháo giấy, lấp lánh
// ---------------------------------------------------------------------------------------------

private fun DrawScope.bdBunting(p: Float, isDark: Boolean) {
    val y0 = 6f
    val sag = 24f
    val w = 250f
    fun yAt(x: Float): Float {
        val d = (x - w / 2f) / (w / 2f + 8f)
        return y0 + sag * (1f - d * d)
    }
    val line = Path()
    var x = -8f
    line.moveTo(x, yAt(x))
    while (x < w + 8f) {
        x += 6f
        line.lineTo(x, yAt(x))
    }
    drawPath(
        line,
        if (isDark) Color.White.copy(alpha = 0.4f) else Color(0xFF1E2846).copy(alpha = 0.4f),
        style = Stroke(width = 1f)
    )
    for (i in 0 until 11) {
        val fx = 10f + i * (w - 20f) / 10f
        val fy = yAt(fx)
        val sw = 5.2f * bdSin(p, 30, i * 0.127f)
        withTransform({
            translate(fx, fy)
            rotate(sw, Offset.Zero)
        }) {
            drawPath(BD_FLAG, BD_PAL[i % 6])
        }
    }
}

private fun DrawScope.bdBalloon(p: Float, i: Int, hd: Float, isDark: Boolean) {
    val r = 16f + fxRand(i, 11) * 6f
    val cycles = 3 + i % 3
    val ph = fxRand(i, 13)
    val amp = 6f + fxRand(i, 14) * 8f
    val y = hd + 80f - bdFract(p * cycles + fxRand(i, 12)) * (hd + 190f)
    val x = BD_BALLOON_X[i] + amp * bdSin(p, 13, ph)
    val by = y + r * 1.2f
    val color = BD_PAL[i % 6].copy(alpha = 0.92f)

    val string = Path()
    string.moveTo(x, by + 4f)
    string.bdQuad(x, by + 4f, x + 6f * bdSin(p, 22, ph), by + 22f, x + 3f * bdSin(p, 15, ph), by + 44f)
    drawPath(
        string,
        if (isDark) Color.White.copy(alpha = 0.35f) else Color(0xFF1E2846).copy(alpha = 0.35f),
        style = Stroke(width = 0.8f)
    )
    drawOval(color, Offset(x - r, y - r * 1.2f), Size(2f * r, 2.4f * r))
    val knot = Path()
    knot.moveTo(x, by - 1f)
    knot.lineTo(x - 3f, by + 4f)
    knot.lineTo(x + 3f, by + 4f)
    knot.close()
    drawPath(knot, color)
    val hx = x - r * 0.4f
    val hy = y - r * 0.55f
    withTransform({ rotate(-28.6f, Offset(hx, hy)) }) {
        drawOval(Color.White.copy(alpha = 0.35f), Offset(hx - r * 0.16f, hy - r * 0.3f), Size(r * 0.32f, r * 0.6f))
    }
}

private fun DrawScope.bdConfetti(p: Float, hd: Float) {
    for (i in 0 until 44) {
        val x0 = fxRand(i, 21) * 250f
        val cycles = 5 + i % 5
        val sway = 20 + i % 7
        val ph = fxRand(i, 23)
        val s = 4f + fxRand(i, 24) * 3f
        val rotN = (if (i % 2 == 0) 1 else -1) * (10 + i % 14)
        val flipN = 40 + i % 30
        val color = BD_PAL[(fxRand(i, 25) * 6f).toInt().coerceIn(0, 5)]
        val y = bdFract(fxRand(i, 22) + p * cycles) * (hd + 20f) - 10f
        val x = x0 + 10f * bdSin(p, sway, ph)
        val flip = abs(cos(BD_TWO_PI * (p * flipN + ph))) * 0.9f + 0.1f
        withTransform({
            translate(x, y)
            rotate(360f * (p * rotN + ph), Offset.Zero)
            scale(1f, flip, Offset.Zero)
        }) {
            if (i % 10 < 3) {
                drawCircle(color, s / 2f, Offset.Zero)
            } else {
                drawRect(color, Offset(-s / 2f, -s / 4f), Size(s, s / 2f))
            }
        }
    }
}

private fun DrawScope.bdSparkles(p: Float, hd: Float, isDark: Boolean) {
    val cols = if (isDark) BD_SPARK_DARK else BD_SPARK_LIGHT
    for (i in 0 until 14) {
        val x = 10f + fxRand(i, 31) * 230f
        val y = 50f + fxRand(i, 32) * (hd - 150f)
        val a = max(0f, bdSin(p, 80 + (i * 7) % 60, fxRand(i, 33)))
        val r = (4f + fxRand(i, 34) * 4f) * (0.5f + a * 0.6f)
        bdStar(x, y, r, cols[i % 3].copy(alpha = a * a))
    }
}

// ---------------------------------------------------------------------------------------------
// Hộp quà (lắc lư nhẹ)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.bdGiftBox(cx: Float, bottom: Float, w: Float, h: Float, body: Color, rib: Color) {
    drawRect(body, Offset(cx - w / 2f, bottom - h), Size(w, h))
    drawRect(Color.Black.copy(alpha = 0.12f), Offset(cx - w / 2f, bottom - h * 0.28f), Size(w, h * 0.28f))
    drawRect(body, Offset(cx - w / 2f - 2f, bottom - h * 1.18f), Size(w + 4f, h * 0.22f))
    drawRect(rib, Offset(cx - w * 0.09f, bottom - h * 1.18f), Size(w * 0.18f, h * 1.18f))
    val bowY = bottom - h * 1.3f
    withTransform({ rotate(-28f, Offset(cx - w * 0.16f, bowY)) }) {
        drawOval(rib, Offset(cx - w * 0.31f, bowY - h * 0.14f), Size(w * 0.30f, h * 0.28f))
    }
    withTransform({ rotate(28f, Offset(cx + w * 0.16f, bowY)) }) {
        drawOval(rib, Offset(cx + w * 0.01f, bowY - h * 0.14f), Size(w * 0.30f, h * 0.28f))
    }
    drawCircle(rib, w * 0.07f, Offset(cx, bottom - h * 1.2f))
}

/** Chồng hộp quà: cả chồng lắc quanh chân, hộp nhỏ trên cùng lắc thêm một chút. w2 = 0 -> chỉ một hộp. */
private fun DrawScope.bdGiftStack(
    p: Float, cx: Float, gy: Float,
    w1: Float, h1: Float, c1: Color, r1: Color,
    w2: Float, h2: Float, c2: Color, r2: Color,
    dx: Float, freq: Int, phase: Float
) {
    withTransform({ rotate(1.2f * bdSin(p, freq, phase), Offset(cx, gy)) }) {
        bdGiftBox(cx, gy, w1, h1, c1, r1)
        if (w2 > 0f) {
            val top = gy - h1 * 1.16f
            withTransform({ rotate(2.2f * bdSin(p, freq + 6, phase + 0.2f), Offset(cx + dx, top)) }) {
                bdGiftBox(cx + dx, top, w2, h2, c2, r2)
            }
        }
    }
}

private fun DrawScope.bdGifts(p: Float, gy: Float, isDark: Boolean) {
    val white = Color.White
    // Bên trái bánh kem: hai chồng hộp quà
    bdGiftStack(
        p, 14f, gy, 22f, 18f, Color(0xFFF0997B), Color(0xFFFAC775),
        15f, 12f, Color(0xFF85B7EB), white, -1f, 12, 0f
    )
    bdGiftStack(
        p, 38f, gy, 26f, 21f, Color(0xFFAFA9EC), Color(0xFFED93B1),
        17f, 13f, Color(0xFF5DCAA5), white, 1.5f, 13, 0.35f
    )
    // Bên phải bánh kem: hai chồng hộp quà
    bdGiftStack(
        p, 203f, gy, 20f, 16f, Color(0xFFED93B1), Color(0xFFFAC775),
        13f, 10f, Color(0xFF85B7EB), white, 1f, 14, 0.6f
    )
    bdGiftStack(
        p, 226f, gy, 30f, 24f, Color(0xFFFAC775), Color(0xFFAFA9EC),
        19f, 15f, Color(0xFFED93B1), white, -2f, 12, 0.15f
    )
    // Sao lấp lánh phía trên các chồng quà
    val spark = if (isDark) Color(0xFFFFF3C4) else Color(0xFFE0A21B)
    val sx = floatArrayOf(14f, 38f, 203f, 226f)
    val sy = floatArrayOf(gy - 40f, gy - 62f, gy - 46f, gy - 62f)
    for (i in 0 until 4) {
        val a = max(0f, bdSin(p, 40 + i * 5, i * 0.3f))
        bdStar(sx[i], sy[i], 5f + a * 4f, spark.copy(alpha = a))
    }
}

// ---------------------------------------------------------------------------------------------
// Bánh kem + nến số tuổi
// ---------------------------------------------------------------------------------------------

private fun DrawScope.bdFlame(x: Float, y: Float, p: Float, ph: Float, isDark: Boolean) {
    val f = 1f + 0.15f * bdSin(p, 190, ph) + 0.08f * bdSin(p, 320, ph * 2f)
    val sw = 1.2f * bdSin(p, 100, ph)
    val glow = Color(0xFFFFD278)
    val gc = Offset(x, y - 4f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to glow.copy(alpha = if (isDark) 0.55f else 0.4f),
            1f to glow.copy(alpha = 0f),
            center = gc,
            radius = 24f
        ),
        radius = 24f,
        center = gc
    )
    val tipX = x + sw * 0.5f
    val tipY = y - 10f * f
    val body = Path()
    body.moveTo(tipX, tipY)
    body.bdQuad(tipX, tipY, x + 4f + sw, y - 3f, x, y + 1f)
    body.bdQuad(x, y + 1f, x - 4f + sw, y - 3f, tipX, tipY)
    body.close()
    drawPath(body, Color(0xFFFAC775))
    drawOval(Color(0xFFFFF7D6), Offset(x - 1.4f, y - 2f - 3f * f), Size(2.8f, 6f * f))
}

private fun DrawScope.bdCake(
    p: Float, cx: Float, gy: Float, s: Float, age: String, isDark: Boolean,
    fp: NativePaint, sp: NativePaint, rect: NativeRect
) {
    withTransform({
        translate(cx, gy)
        scale(s, s, Offset.Zero)
    }) {
        // Đĩa + bóng đổ
        drawOval(
            if (isDark) Color.Black.copy(alpha = 0.25f) else Color(0xFF1E2846).copy(alpha = 0.12f),
            Offset(-58f, -4f), Size(116f, 10f)
        )
        drawOval(Color(0xFFE8E4F0), Offset(-54f, -5f), Size(108f, 8f))
        // Hai tầng bánh: tầng dưới (thân bánh) cao để nút "+" của tab Nhật kí nằm lọt bên trong
        drawRect(Color(0xFFED93B1), Offset(-42f, -36f), Size(84f, 35f))
        drawRect(Color(0xFFFAC775), Offset(-30f, -56f), Size(60f, 20f))
        // Viền ngọc trai ở chân bánh
        for (i in 0 until 8) {
            drawCircle(Color.White.copy(alpha = 0.7f), 1.8f, Offset(-36.5f + i * 10.4f, -6f))
        }
        // Lớp kem chảy
        val drip1 = Path()
        drip1.moveTo(-42f, -36f)
        for (i in 0 until 7) {
            val x = -42f + i * 12f
            drip1.bdQuad(x, -36f, x + 6f, -27f + (if (i % 2 == 1) 3f else 0f), x + 12f, -36f)
        }
        drip1.lineTo(42f, -40f)
        drip1.lineTo(-42f, -40f)
        drip1.close()
        drawPath(drip1, Color.White)
        val drip2 = Path()
        drip2.moveTo(-30f, -56f)
        for (i in 0 until 5) {
            val x = -30f + i * 12f
            drip2.bdQuad(x, -56f, x + 6f, -48f + (if (i % 2 == 1) 2f else 0f), x + 12f, -56f)
        }
        drip2.lineTo(30f, -60f)
        drip2.lineTo(-30f, -60f)
        drip2.close()
        drawPath(drip2, Color.White)

        // Nến số tuổi: mỗi chữ số là một cây nến, có bấc và ngọn lửa cháy
        val n = age.length
        val digitSize = if (n >= 3) 26f else 34f
        fp.textSize = digitSize
        val gap = 1.5f
        val widths = FloatArray(n) { fp.measureText(age, it, it + 1) }
        var total = gap * (n - 1)
        for (v in widths) total += v
        var x = -total / 2f
        val baseline = -57f
        val outline = Color(0xFF2A2350).copy(alpha = 0.65f)
        for (i in 0 until n) {
            val ch = age.substring(i, i + 1)
            fp.getTextBounds(ch, 0, 1, rect)
            bdText(ch, x, baseline, digitSize, BD_CANDLE[i % 3], outline, 1.6f, fp, sp)
            val gx = x + (rect.left + rect.right) / 2f
            val topY = baseline + rect.top
            drawLine(Color(0xFF3A3340), Offset(gx, topY), Offset(gx, topY - 3.5f), 1.2f)
            bdFlame(gx, topY - 4f, p, i * 0.31f, isDark)
            x += widths[i] + gap
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Composable
// ---------------------------------------------------------------------------------------------

/**
 * Lớp hiệu ứng sinh nhật, đặt cùng chỗ với TetCanvasEffect / ChristmasCanvasEffect (trước Scaffold) để nằm dưới nội dung.
 *
 * @param isActive   false -> đứng hình (tiết kiệm pin khi app ở nền / có pop-up che)
 * @param isScrolling true -> tạm dừng chuyển động khi đang cuộn
 * @param textAlpha  0..1, độ đậm dòng chữ "Happy Birthday to ..." (MainActivity cho mờ dần khi cuộn xuống)
 */
@Composable
fun BirthdayCanvasEffect(
    info: BirthdayFxInfo,
    isDark: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    intensity: Float = 0.9f,
    isScrolling: () -> Boolean = { false },
    textAlpha: () -> Float = { 1f }
) {
    val progressState = rememberFxLoopProgress(isActive, isScrolling, BD_LOOP_MS)
    val fillPaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val strokePaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            style = NativePaint.Style.STROKE
            strokeJoin = NativePaint.Join.ROUND
        }
    }
    val bounds = remember { NativeRect() }
    val age = info.age.toString()

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = intensity.coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val p = progressState.value
            val u = size.width / 250f
            val hd = size.height / u
            withTransform({ scale(u, u, Offset.Zero) }) {
                val gy = hd * 0.885f
                bdSparkles(p, hd, isDark)
                for (i in BD_BALLOON_X.indices) bdBalloon(p, i, hd, isDark)
                bdConfetti(p, hd)
                bdGifts(p, gy, isDark)
                bdCake(p, 125f, gy, 1.3f, age, isDark, fillPaint, strokePaint, bounds)
                bdBunting(p, isDark)
                val fade = textAlpha().coerceIn(0f, 1f)
                if (fade > 0.01f) {
                    bdTextLine("Happy Birthday", 27f, 76f, p, 0, 250f, isDark, fade, fillPaint, strokePaint)
                    if (info.name.isNotEmpty()) {
                        bdTextLine("to " + info.name, 23f, 104f, p, 2, 250f, isDark, fade, fillPaint, strokePaint)
                    }
                }
            }
        }
    }
}
