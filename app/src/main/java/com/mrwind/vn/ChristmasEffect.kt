package com.mrwind.vn

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * HIỆU ỨNG GIÁNG SINH (nền ứng dụng)
 *  - Dây đèn nhấp nháy treo ở mép trên màn hình
 *  - Cây thông có đèn và ngôi sao, người tuyết, chồng hộp quà lắc lư đứng phía trên thanh điều hướng
 *  - Tuyết rơi
 *
 * Chạy trên Canvas, một vòng lặp 60s (mọi chuyển động dùng t * số nguyên nên lặp liền mạch).
 * Hiệu ứng lặp lại mỗi năm vì chỉ phụ thuộc ngày dương lịch: 15/12 -> 25/12.
 *
 * Chế độ "✨ HD" (công tắc Thường / HD ở Cài đặt) thêm: dây đèn phát sáng, tuyết nhiều lớp, tia lấp lánh,
 * ông già Noel cưỡi tuần lộc bay ngang; riêng 24-25/12 thêm sao băng và Noel bay 2 lượt.
 */

private const val XM_TWO_PI = (2.0 * PI).toFloat()
private const val XM_DEG_TO_RAD = (PI / 180.0).toFloat()

/*
 * ===== BẢN TEST =====
 * XM_TEST_FORCE_SEASON = true : hiệu ứng luôn hiện, bất kể hôm nay là ngày nào.
 * XM_TEST_FORCE_EVE    = true : luôn ở chế độ "đêm Giáng sinh 24-25/12" để xem hết mọi thứ.
 * Test xong: đổi CẢ HAI dòng dưới thành false để khóa lại đúng 15/12 -> 25/12 (đêm đặc biệt chỉ 24-25/12).
 */
private const val XM_TEST_FORCE_SEASON = false
private const val XM_TEST_FORCE_EVE = false

/** true khi hôm nay nằm trong 15/12 -> 25/12 dương lịch (month: 1..12). */
fun christmasIsSeason(month: Int, day: Int): Boolean =
    XM_TEST_FORCE_SEASON || (month == 12 && day in 15..25)

/** true khi hôm nay là 24/12 hoặc 25/12: đêm Giáng sinh, hiệu ứng HD rực rỡ hơn. */
fun christmasIsEve(month: Int, day: Int): Boolean =
    XM_TEST_FORCE_EVE || (month == 12 && day in 24..25)

private val XM_LIGHT_COLORS = listOf(
    Color(0xFFFF5252), Color(0xFFFFD740), Color(0xFF40C4FF), Color(0xFF69F0AE), Color(0xFFFF80AB)
)

private fun xmFract(v: Float): Float = v - floor(v)

private fun xmSin(t: Float, freq: Int, phase: Float): Float = sin(XM_TWO_PI * (t * freq + phase))

private fun xmRot(v: Offset, deg: Float): Offset {
    val r = deg * XM_DEG_TO_RAD
    val c = cos(r)
    val s = sin(r)
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

// ---------------------------------------------------------------------------------------------
// Dây đèn trên cùng
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmGarland(t: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    val y0 = h * 0.020f
    val sag = h * 0.020f
    val wire = if (isDark) Color(0xFF90A4AE) else Color(0xFF455A64)
    val segs = 3
    var idx = 0
    for (sIdx in 0 until segs) {
        val x0 = w * sIdx / segs
        val x1 = w * (sIdx + 1) / segs
        val p0 = Offset(x0, y0)
        val p1 = Offset(x1, y0)
        val c = Offset((x0 + x1) / 2f, y0 + sag * 2f)
        // Bezier bậc 2 -> bậc 3
        val c1 = Offset(p0.x + (c.x - p0.x) * 2f / 3f, p0.y + (c.y - p0.y) * 2f / 3f)
        val c2 = Offset(p1.x + (c.x - p1.x) * 2f / 3f, p1.y + (c.y - p1.y) * 2f / 3f)
        val path = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p1.x, p1.y)
        }
        drawPath(path, wire.copy(alpha = 0.7f), style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round))

        for (k in 1..5) {
            val u = k / 6f
            val v = 1f - u
            val bx = v * v * p0.x + 2f * v * u * c.x + u * u * p1.x
            val by = v * v * p0.y + 2f * v * u * c.y + u * u * p1.y
            val color = XM_LIGHT_COLORS[idx % XM_LIGHT_COLORS.size]
            val tw = 0.55f + 0.45f * (0.5f + 0.5f * xmSin(t, 10 + (idx % 3) * 2, fxRand(idx, 301)))
            val bulb = Offset(bx, by + 9.dp.toPx())
            drawLine(wire.copy(alpha = 0.7f), Offset(bx, by), Offset(bx, by + 5.dp.toPx()), 1.dp.toPx())
            drawCircle(color = color.copy(alpha = 0.28f * tw), radius = 11.dp.toPx(), center = bulb)
            drawCircle(color = color.copy(alpha = tw), radius = 4.dp.toPx(), center = bulb)
            idx++
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Nền tuyết dưới chân
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmMounds(gy: Float, u: Float, isDark: Boolean) {
    val c = if (isDark) Color.White.copy(alpha = 0.22f) else Color(0xFFB3C7E6).copy(alpha = 0.55f)
    drawOval(c, Offset(-0.10f * u, gy - 0.012f * u), Size(0.75f * u, 0.05f * u))
    drawOval(c, Offset(0.35f * u, gy - 0.010f * u), Size(0.80f * u, 0.045f * u))
}

// ---------------------------------------------------------------------------------------------
// Cây thông
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmTree(t: Float, cx: Float, gy: Float, u: Float) {
    val pivot = Offset(cx, gy)
    withTransform({ rotate(0.8f * xmSin(t, 6, 0.15f), pivot) }) {
        val trunkH = 0.035f * u
        drawRect(Color(0xFF6D4C41), Offset(cx - 0.022f * u, gy - trunkH), Size(0.044f * u, trunkH))

        for (i in 0..3) {
            val baseY = gy - trunkH - i * 0.105f * u
            val tierH = 0.17f * u
            val apexY = baseY - tierH
            val hw = (0.17f - 0.032f * i) * u
            val tier = Path().apply {
                moveTo(cx, apexY)
                lineTo(cx + hw, baseY)
                lineTo(cx - hw, baseY)
                close()
            }
            drawPath(tier, if (i % 2 == 0) Color(0xFF2E7D32) else Color(0xFF388E3C))

            // Tuyết đọng ở mép dưới mỗi tầng: các bầu dục dẹt chồng nhau thành dải tuyết
            for (k in -2..2) {
                val capW = hw * 0.50f
                drawOval(
                    Color.White.copy(alpha = 0.9f),
                    Offset(cx + k * hw * 0.36f - capW / 2f, baseY - 0.008f * u),
                    Size(capW, 0.017f * u)
                )
            }

            // Đèn nhấp nháy
            val fr = when (i) {
                0 -> floatArrayOf(-0.8f, -0.4f, 0f, 0.4f, 0.8f)
                1 -> floatArrayOf(-0.7f, -0.25f, 0.25f, 0.7f)
                2 -> floatArrayOf(-0.6f, 0f, 0.6f)
                else -> floatArrayOf(-0.35f, 0.35f)
            }
            for (k in fr.indices) {
                val f = fr[k]
                val lx = cx + f * hw
                val ly = baseY - tierH * (1f - abs(f)) * 0.5f
                val color = XM_LIGHT_COLORS[(i * 4 + k) % XM_LIGHT_COLORS.size]
                val tw = 0.45f + 0.55f * (0.5f + 0.5f * xmSin(t, 10 + ((i + k) % 3) * 2, fxRand(i * 10 + k, 311)))
                drawCircle(color.copy(alpha = 0.30f * tw), 8.dp.toPx(), Offset(lx, ly))
                drawCircle(color.copy(alpha = tw), 3.dp.toPx(), Offset(lx, ly))
            }
        }

        // Ngôi sao trên đỉnh, phát sáng nhịp nhàng
        val topY = gy - trunkH - 3 * 0.105f * u - 0.17f * u
        val sc = Offset(cx, topY - 0.008f * u)
        val pulse = 0.22f + 0.12f * xmSin(t, 12, 0f)
        drawCircle(Color(0xFFFFE082).copy(alpha = pulse), 0.06f * u, sc)
        val bigR = 0.035f * u
        val star = Path()
        for (j in 0 until 10) {
            val r = if (j % 2 == 0) bigR else bigR * 0.45f
            val ang = (-90f + j * 36f) * XM_DEG_TO_RAD
            val px = sc.x + r * cos(ang)
            val py = sc.y + r * sin(ang)
            if (j == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        drawPath(star, Color(0xFFFFD54F))
    }
}

// ---------------------------------------------------------------------------------------------
// Chồng hộp quà lắc lư
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmGift(x: Float, bottom: Float, wd: Float, ht: Float, body: Color, ribbon: Color) {
    drawRoundRect(body, Offset(x - wd / 2f, bottom - ht), Size(wd, ht), CornerRadius(2.dp.toPx()))
    drawRect(ribbon, Offset(x - wd * 0.09f, bottom - ht), Size(wd * 0.18f, ht))
    drawRect(ribbon, Offset(x - wd / 2f, bottom - ht * 0.58f), Size(wd, ht * 0.16f))
}

private fun DrawScope.xmGiftStack(t: Float, cx: Float, gy: Float, u: Float) {
    val w1 = 0.17f * u
    val h1 = 0.13f * u
    val w2 = 0.13f * u
    val h2 = 0.10f * u
    val w3 = 0.09f * u
    val h3 = 0.075f * u
    val x2 = cx + 0.012f * u
    val x3 = cx - 0.008f * u
    val top1 = gy - h1
    val top2 = top1 - h2
    val top3 = top2 - h3
    val gold = Color(0xFFFFC107)

    // Mỗi hộp lắc thêm so với hộp bên dưới -> hộp trên cùng lắc nhiều nhất
    withTransform({ rotate(1.2f * xmSin(t, 6, 0f), Offset(cx, gy)) }) {
        xmGift(cx, gy, w1, h1, Color(0xFFD32F2F), gold)
        withTransform({ rotate(2.2f * xmSin(t, 9, 0.2f), Offset(x2, top1)) }) {
            xmGift(x2, top1, w2, h2, Color(0xFF2E7D32), Color(0xFFF5F5F5))
            withTransform({ rotate(3.2f * xmSin(t, 9, 0.45f), Offset(x3, top2)) }) {
                xmGift(x3, top2, w3, h3, Color(0xFF1976D2), Color(0xFFFF8A65))
                // Nơ trên cùng
                val bow = Color(0xFFFF8A65)
                drawOval(bow, Offset(x3 - 0.034f * u, top3 - 0.022f * u), Size(0.034f * u, 0.024f * u))
                drawOval(bow, Offset(x3, top3 - 0.022f * u), Size(0.034f * u, 0.024f * u))
                drawCircle(Color(0xFFE64A19), 0.007f * u, Offset(x3, top3 - 0.010f * u))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Người tuyết
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmSnowman(t: Float, cx: Float, gy: Float, u: Float) {
    val r1 = 0.07f * u
    val r2 = 0.052f * u
    val r3 = 0.038f * u
    val c1 = Offset(cx, gy - r1)
    val c2 = Offset(cx, c1.y - (r1 + r2) * 0.82f)
    val c3 = Offset(cx, c2.y - (r2 + r3) * 0.82f)
    val body = Color(0xFFF5F9FF)
    val outline = Color(0xFF90A4AE).copy(alpha = 0.7f)
    val red = Color(0xFFE53935)

    withTransform({ rotate(1.2f * xmSin(t, 6, 0.3f), Offset(cx, gy)) }) {
        // Tay (vẽ trước thân để nằm phía sau), tay phải vẫy nhẹ
        val armPaint = Color(0xFF6D4C41)
        val armW = 2.dp.toPx()
        val shoulderY = c2.y - r2 * 0.1f
        val wave = 10f * xmSin(t, 9, 0.1f)
        val leftS = Offset(cx - r2 * 0.85f, shoulderY)
        val rightS = Offset(cx + r2 * 0.85f, shoulderY)
        drawLine(armPaint, leftS, leftS + xmRot(Offset(-0.07f * u, -0.04f * u), -wave * 0.4f), armW, StrokeCap.Round)
        drawLine(armPaint, rightS, rightS + xmRot(Offset(0.07f * u, -0.05f * u), wave), armW, StrokeCap.Round)

        // Ba quả cầu
        for ((c, r) in listOf(c1 to r1, c2 to r2, c3 to r3)) {
            drawCircle(body, r, c)
            drawCircle(outline, r, c, style = Stroke(width = 1.dp.toPx()))
        }

        // Cúc áo
        for (k in -1..1) {
            drawCircle(Color(0xFF37474F), 0.005f * u, Offset(cx, c2.y + k * r2 * 0.4f))
        }

        // Mắt và mũi cà rốt
        drawCircle(Color(0xFF37474F), 0.006f * u, Offset(c3.x - r3 * 0.35f, c3.y - r3 * 0.2f))
        drawCircle(Color(0xFF37474F), 0.006f * u, Offset(c3.x + r3 * 0.35f, c3.y - r3 * 0.2f))
        val nose = Path().apply {
            moveTo(c3.x, c3.y)
            lineTo(c3.x + 0.038f * u, c3.y + 0.006f * u)
            lineTo(c3.x, c3.y + 0.012f * u)
            close()
        }
        drawPath(nose, Color(0xFFFF7043))

        // Khăn quàng, đuôi khăn bay phấp phới
        val neckY = c3.y + r3 * 0.9f
        drawLine(red, Offset(cx - r3 * 0.85f, neckY), Offset(cx + r3 * 0.85f, neckY), 0.016f * u, StrokeCap.Round)
        val flutter = 0.012f * u * xmSin(t, 9, 0.6f)
        val tx = cx + r3 * 0.6f
        val tail = Path().apply {
            moveTo(tx, neckY)
            cubicTo(tx + 0.010f * u, neckY + 0.020f * u, tx + 0.030f * u + flutter, neckY + 0.030f * u, tx + 0.035f * u + flutter * 1.5f, neckY + 0.060f * u)
        }
        drawPath(tail, red, style = Stroke(width = 0.014f * u, cap = StrokeCap.Round))

        // Mũ
        val brimY = c3.y - r3 * 0.8f
        val hat = Color(0xFF546E7A)
        drawRect(hat, Offset(cx - 0.045f * u, brimY - 0.008f * u), Size(0.09f * u, 0.011f * u))
        drawRect(hat, Offset(cx - 0.030f * u, brimY - 0.050f * u), Size(0.06f * u, 0.044f * u))
        drawRect(red, Offset(cx - 0.030f * u, brimY - 0.016f * u), Size(0.06f * u, 0.008f * u))
    }
}

// ---------------------------------------------------------------------------------------------
// Tuyết rơi
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmSnow(t: Float, color: Color, count: Int) {
    val w = size.width
    val h = size.height
    val margin = 16.dp.toPx()
    for (i in 0 until count) {
        val laps = 2 + (i % 4) // 30s / 20s / 15s / 12s mỗi lượt rơi
        val y = xmFract(t * laps + fxRand(i, 401)) * (h + margin * 2f) - margin
        val prog = (y + margin) / (h + margin * 2f)
        val sway = xmSin(t, 5 + (i % 5), fxRand(i, 402)) * w * 0.03f
        val x = w * (fxRand(i, 403) * 1.15f - 0.05f - 0.10f * prog) + sway
        val big = fxRand(i, 404)
        val r = (1.4f + 2.2f * big * big).dp.toPx()
        val fade = minOf(1f, minOf(prog * 10f, (1f - prog) * 10f)).coerceIn(0f, 1f)
        drawCircle(
            color = color.copy(alpha = (0.5f + 0.5f * fxRand(i, 405)) * fade),
            radius = r,
            center = Offset(x, y)
        )
    }
}

// =============================================================================================
// NÂNG CẤP ✨ HD  (chỉ chạy khi bật "✨ HD" ở Cài đặt -> Hiệu ứng thời tiết trong nền ứng dụng)
//  - Dây đèn phát sáng nhiều lớp, sóng sáng chạy dọc dây
//  - Tuyết 3 lớp (xa / giữa / gần) + vài bông tuyết 6 cánh xoay chậm
//  - Tia lấp lánh trên cây thông, ngôi sao đỉnh và đồi tuyết
//  - Đêm Giáng sinh 24-25/12: đèn rực hơn, sao băng, ông già Noel bay 2 lượt
//  - Ông già Noel cưỡi tuần lộc bay ngang màn hình (1 lượt mỗi vòng 60s)
// Chế độ "Thường" giữ nguyên hiệu ứng cũ.
// =============================================================================================

private val XM_GLINT_DARK = Color(0xFFFFF4C8)
private val XM_GLINT_LIGHT = Color(0xFFFFB300)

/** Mốc bắt đầu (0..1 của vòng 60s) mỗi lượt bay của ông già Noel; mỗi lượt kéo dài XM_SANTA_SPAN. */
private val XM_SANTA_STARTS = floatArrayOf(0.30f)
private val XM_SANTA_STARTS_EVE = floatArrayOf(0.12f, 0.62f)
private const val XM_SANTA_SPAN = 0.14f

/** Đặt độ trong suốt an toàn: luôn kẹp trong 0..1 (Color.copy sẽ báo lỗi nếu alpha ngoài khoảng này). */
private fun Color.xmA(a: Float): Color = copy(alpha = a.coerceIn(0f, 1f))

/** Nháy sáng ngắn: phần lớn thời gian bằng 0, thỉnh thoảng bật lên rồi tắt (dùng cho tia lấp lánh). */
private fun xmTwinkle(t: Float, freq: Int, phase: Float): Float {
    val s = xmSin(t, freq, phase)
    if (s <= 0f) return 0f
    val s2 = s * s
    return s2 * s2
}

/** Tia lấp lánh 4 cánh (kèm 4 cánh phụ chéo) có quầng sáng. [a] = độ sáng 0..1. */
private fun DrawScope.xmGlint(c: Offset, r: Float, color: Color, a: Float) {
    if (a <= 0.03f) return
    val sw = max(1f, r * 0.16f)
    drawCircle(color.xmA(0.22f * a), r * 1.1f, c)
    drawLine(color.xmA(a), Offset(c.x - r, c.y), Offset(c.x + r, c.y), sw, StrokeCap.Round)
    drawLine(color.xmA(a), Offset(c.x, c.y - r), Offset(c.x, c.y + r), sw, StrokeCap.Round)
    val d = r * 0.55f
    drawLine(color.xmA(a * 0.7f), Offset(c.x - d, c.y - d), Offset(c.x + d, c.y + d), sw * 0.7f, StrokeCap.Round)
    drawLine(color.xmA(a * 0.7f), Offset(c.x - d, c.y + d), Offset(c.x + d, c.y - d), sw * 0.7f, StrokeCap.Round)
    drawCircle(Color.White.xmA(a), sw * 0.9f, c)
}

// ---------------------------------------------------------------------------------------------
// HD: dây đèn phát sáng
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmGarlandHd(t: Float, isDark: Boolean, eve: Boolean) {
    val w = size.width
    val h = size.height
    val y0 = h * 0.020f
    val sag = h * 0.020f
    val wire = if (isDark) Color(0xFF90A4AE) else Color(0xFF455A64)
    val segs = 3
    val chaseFreq = if (eve) 18 else 12 // số lần sóng sáng chạy hết dây mỗi phút
    val boost = if (eve) 1.3f else 1f
    var idx = 0
    for (sIdx in 0 until segs) {
        val x0 = w * sIdx / segs
        val x1 = w * (sIdx + 1) / segs
        val p0 = Offset(x0, y0)
        val p1 = Offset(x1, y0)
        val c = Offset((x0 + x1) / 2f, y0 + sag * 2f)
        val c1 = Offset(p0.x + (c.x - p0.x) * 2f / 3f, p0.y + (c.y - p0.y) * 2f / 3f)
        val c2 = Offset(p1.x + (c.x - p1.x) * 2f / 3f, p1.y + (c.y - p1.y) * 2f / 3f)
        val path = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p1.x, p1.y)
        }
        drawPath(path, wire.xmA(0.7f), style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round))

        for (k in 1..5) {
            val u = k / 6f
            val v = 1f - u
            val bx = v * v * p0.x + 2f * v * u * c.x + u * u * p1.x
            val by = v * v * p0.y + 2f * v * u * c.y + u * u * p1.y
            val color = XM_LIGHT_COLORS[idx % XM_LIGHT_COLORS.size]
            // Sóng sáng chạy dọc dây: bóng nào sóng đi qua thì rực lên
            val wave = 0.5f + 0.5f * xmSin(t, chaseFreq, -idx / 15f)
            val base = 0.40f + 0.20f * (0.5f + 0.5f * xmSin(t, 10 + (idx % 3) * 2, fxRand(idx, 301)))
            val b = (base + 0.60f * wave * wave).coerceIn(0f, 1f)
            val bulb = Offset(bx, by + 9.dp.toPx())
            drawLine(wire.xmA(0.7f), Offset(bx, by), Offset(bx, by + 5.dp.toPx()), 1.dp.toPx())
            drawCircle(color.xmA(0.07f * b * boost), 26.dp.toPx(), bulb)
            drawCircle(color.xmA(0.15f * b * boost), 16.dp.toPx(), bulb)
            drawCircle(color.xmA(0.30f * b), 9.dp.toPx(), bulb)
            drawCircle(color.xmA(0.55f + 0.45f * b), 4.dp.toPx(), bulb)
            drawCircle(Color.White.xmA(0.7f * b), 1.5.dp.toPx(), Offset(bulb.x - 1.dp.toPx(), bulb.y - 1.2.dp.toPx()))
            idx++
        }
    }
}

// ---------------------------------------------------------------------------------------------
// HD: tuyết nhiều lớp
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmSnowHd(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val margin = 16.dp.toPx()
    val span = h + margin * 2f

    // Lớp xa: nhỏ, mờ, rơi chậm
    for (i in 0 until 34) {
        val laps = 1 + (i % 2) // 60s / 30s mỗi lượt rơi
        val y = xmFract(t * laps + fxRand(i, 501)) * span - margin
        val prog = (y + margin) / span
        val sway = xmSin(t, 3 + (i % 3), fxRand(i, 502)) * w * 0.015f
        val x = w * (fxRand(i, 503) * 1.1f - 0.05f) + sway
        val fade = minOf(1f, minOf(prog * 10f, (1f - prog) * 10f)).coerceIn(0f, 1f)
        val r = (0.8f + 0.7f * fxRand(i, 504)).dp.toPx()
        drawCircle(color.xmA((0.22f + 0.22f * fxRand(i, 505)) * fade), r, Offset(x, y))
    }

    // Lớp giữa
    for (i in 0 until 24) {
        val laps = 2 + (i % 3) // 30s / 20s / 15s
        val y = xmFract(t * laps + fxRand(i, 511)) * span - margin
        val prog = (y + margin) / span
        val sway = xmSin(t, 4 + (i % 4), fxRand(i, 512)) * w * 0.025f
        val x = w * (fxRand(i, 513) * 1.15f - 0.05f - 0.08f * prog) + sway
        val fade = minOf(1f, minOf(prog * 10f, (1f - prog) * 10f)).coerceIn(0f, 1f)
        val r = (1.6f + 1.8f * fxRand(i, 514)).dp.toPx()
        drawCircle(color.xmA((0.45f + 0.40f * fxRand(i, 515)) * fade), r, Offset(x, y))
    }

    // Lớp gần: to, rõ, rơi nhanh, có quầng mờ
    for (i in 0 until 9) {
        val laps = 4 + (i % 2) // 15s / 12s
        val y = xmFract(t * laps + fxRand(i, 521)) * span - margin
        val prog = (y + margin) / span
        val sway = xmSin(t, 5 + (i % 4), fxRand(i, 522)) * w * 0.04f
        val x = w * (fxRand(i, 523) * 1.15f - 0.05f - 0.10f * prog) + sway
        val fade = minOf(1f, minOf(prog * 10f, (1f - prog) * 10f)).coerceIn(0f, 1f)
        val r = (3.0f + 1.6f * fxRand(i, 524)).dp.toPx()
        val c = Offset(x, y)
        drawCircle(color.xmA(0.16f * fade), r * 1.9f, c)
        drawCircle(color.xmA(0.80f * fade), r, c)
    }

    // Vài bông tuyết 6 cánh xoay chậm
    for (i in 0 until 7) {
        val laps = 3 + (i % 2) // 20s / 15s
        val spanF = h + margin * 4f
        val y = xmFract(t * laps + fxRand(i, 601)) * spanF - margin * 2f
        val prog = (y + margin * 2f) / spanF
        val sway = xmSin(t, 4 + (i % 3), fxRand(i, 602)) * w * 0.04f
        val x = w * fxRand(i, 603) + sway
        val fade = minOf(1f, minOf(prog * 10f, (1f - prog) * 10f)).coerceIn(0f, 1f)
        val r = (4.5f + 3f * fxRand(i, 604)).dp.toPx()
        val rot = 360f * (t * (2 + i % 3)) + fxRand(i, 605) * 360f
        val a = (0.55f + 0.35f * fxRand(i, 606)) * fade
        val sw = 1.1.dp.toPx()
        for (arm in 0 until 3) {
            val ang = (rot + arm * 60f) * XM_DEG_TO_RAD
            val dx = r * cos(ang)
            val dy = r * sin(ang)
            drawLine(color.xmA(a), Offset(x - dx, y - dy), Offset(x + dx, y + dy), sw, StrokeCap.Round)
        }
        drawCircle(color.xmA(a), 1.3.dp.toPx(), Offset(x, y))
    }
}

// ---------------------------------------------------------------------------------------------
// HD: tia lấp lánh trên cây thông + đồi tuyết
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmTreeSparkles(t: Float, cx: Float, gy: Float, u: Float, glint: Color, eve: Boolean) {
    val trunkH = 0.035f * u
    // Ngôi sao đỉnh: tia sáng lớn nhịp nhàng
    val topY = gy - trunkH - 3 * 0.105f * u - 0.17f * u
    val sc = Offset(cx, topY - 0.008f * u)
    val pulse = 0.5f + 0.5f * xmSin(t, 12, 0.1f)
    xmGlint(sc, 0.075f * u * (0.8f + 0.2f * pulse), glint, 0.55f + 0.4f * pulse)

    // Tia lấp lánh rải trên các tầng lá
    val n = if (eve) 14 else 9
    for (i in 0 until n) {
        val tier = i % 4
        val baseY = gy - trunkH - tier * 0.105f * u
        val tierH = 0.17f * u
        val apexY = baseY - tierH
        val hw = (0.17f - 0.032f * tier) * u
        val f = 0.25f + 0.65f * fxRand(i, 701)
        val x = cx + (fxRand(i, 702) * 2f - 1f) * hw * f * 0.85f
        val y = apexY + tierH * f
        val a = xmTwinkle(t, 10 + (i % 6) * 2, fxRand(i, 703))
        xmGlint(Offset(x, y), (0.014f + 0.012f * fxRand(i, 704)) * u, glint, a)
    }
}

private fun DrawScope.xmSnowGlitter(t: Float, gy: Float, u: Float, glint: Color) {
    for (i in 0 until 10) {
        val x = u * (0.02f + 0.96f * fxRand(i, 711))
        val y = gy + u * (-0.004f + 0.028f * fxRand(i, 712))
        val a = xmTwinkle(t, 12 + (i % 5) * 2, fxRand(i, 713)) * 0.9f
        xmGlint(Offset(x, y), (0.008f + 0.008f * fxRand(i, 714)) * u, glint, a)
    }
}

// ---------------------------------------------------------------------------------------------
// HD (đêm 24-25/12): sao băng
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmShootingStars(t: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    val col = if (isDark) Color.White else Color(0xFFFFB300)
    for (s in 0 until 3) {
        // Mỗi sao băng xuất hiện 1 lần / 60s, vụt qua trong khoảng 1,5s, ba sao lệch nhau 20s
        val q = xmFract(t + s / 3f)
        if (q >= 0.025f) continue
        val p = q / 0.025f
        val a = sin(XM_TWO_PI * 0.5f * p)
        val x0 = w * (0.45f + 0.5f * fxRand(s, 801))
        val y0 = h * (0.05f + 0.22f * fxRand(s, 802))
        val dist = w * 0.45f
        val hx = x0 - 0.848f * dist * p
        val hy = y0 + 0.530f * dist * p
        val len = w * 0.22f * minOf(1f, p * 4f)
        for (j in 0 until 4) {
            val f0 = j / 4f
            val f1 = (j + 1) / 4f
            drawLine(
                col.xmA(a * (1f - f0) * 0.9f),
                Offset(hx + 0.848f * len * f0, hy - 0.530f * len * f0),
                Offset(hx + 0.848f * len * f1, hy - 0.530f * len * f1),
                (2.4f - 1.4f * f0).dp.toPx(),
                StrokeCap.Round
            )
        }
        xmGlint(Offset(hx, hy), 7.dp.toPx(), col, a)
    }
}

// ---------------------------------------------------------------------------------------------
// HD: ông già Noel cưỡi tuần lộc
//  Toàn bộ vẽ trong hệ toạ độ riêng (đơn vị k = bề rộng màn hình / 800), gốc (0,0) ở giữa xe trượt,
//  đầu đoàn quay sang phải (+x). Xe ở phía sau, 3 con tuần lộc phía trước, con dẫn đầu có mũi đỏ phát sáng.
// ---------------------------------------------------------------------------------------------

private fun DrawScope.xmReindeer(cx: Float, k: Float, ph: Float, lead: Boolean, glow: Float) {
    val brown = Color(0xFF8D5A3B)
    val dark = Color(0xFF5D3A24)
    val antler = Color(0xFFE0CBA8)
    val y = -5f * k * sin(XM_TWO_PI * ph) // nhấp nhô theo nhịp phi

    // 4 chân phi nước đại
    for (j in 0 until 4) {
        val front = j < 2
        val hx = cx + (if (front) 22f else -22f) * k + (if (j % 2 == 1) 7f * k else 0f)
        val phase = ph + (if (front) 0f else 0.25f) + (if (j % 2 == 1) 0.12f else 0f)
        val swing = 15f * k * sin(XM_TWO_PI * phase)
        drawLine(dark, Offset(hx, y + 10f * k), Offset(hx + swing, y + 34f * k), 4f * k, StrokeCap.Round)
    }
    // thân + đuôi
    drawOval(brown, Offset(cx - 34f * k, y - 16f * k), Size(68f * k, 31f * k))
    drawCircle(Color.White, 4f * k, Offset(cx - 35f * k, y - 8f * k))
    // cổ, đầu, mõm, tai
    drawLine(brown, Offset(cx + 24f * k, y - 8f * k), Offset(cx + 38f * k, y - 24f * k), 11f * k, StrokeCap.Round)
    drawCircle(brown, 10f * k, Offset(cx + 40f * k, y - 26f * k))
    drawOval(brown, Offset(cx + 42f * k, y - 27f * k), Size(18f * k, 12f * k))
    drawOval(dark, Offset(cx + 30f * k, y - 38f * k), Size(6f * k, 11f * k))
    // sừng
    val ax = cx + 40f * k
    val ay = y - 34f * k
    drawLine(antler, Offset(ax, ay), Offset(ax - 6f * k, ay - 18f * k), 2.5f * k, StrokeCap.Round)
    drawLine(antler, Offset(ax - 3f * k, ay - 9f * k), Offset(ax + 5f * k, ay - 15f * k), 2.5f * k, StrokeCap.Round)
    drawLine(antler, Offset(ax - 6f * k, ay - 18f * k), Offset(ax - 13f * k, ay - 22f * k), 2.5f * k, StrokeCap.Round)
    // mắt
    drawCircle(Color(0xFF263238), 1.8f * k, Offset(cx + 43f * k, y - 29f * k))
    // yên cương
    drawLine(Color(0xFFC62828), Offset(cx + 18f * k, y - 14f * k), Offset(cx + 18f * k, y + 10f * k), 3f * k, StrokeCap.Round)
    // mũi
    val nose = Offset(cx + 59f * k, y - 22f * k)
    if (lead) {
        drawCircle(Color(0xFFFF1744).xmA(0.22f * glow), 17f * k, nose)
        drawCircle(Color(0xFFFF1744).xmA(0.50f * glow), 9f * k, nose)
        drawCircle(Color(0xFFFF1744), 3.8f * k, nose)
    } else {
        drawCircle(dark, 3.4f * k, nose)
    }
}

private fun DrawScope.xmSleigh(k: Float) {
    val red = Color(0xFFC62828)
    val suit = Color(0xFFE53935)
    val gold = Color(0xFFFFC107)
    val white = Color(0xFFFAFAFA)
    val skin = Color(0xFFFFCCBC)

    // Bao quà phía sau
    drawCircle(Color(0xFF8D6E63), 17f * k, Offset(-46f * k, -20f * k))
    drawCircle(gold, 3f * k, Offset(-46f * k, -36f * k))

    // Ông già Noel: thân, tay cầm dây cương, đầu, râu, mũi, mắt
    drawCircle(suit, 17f * k, Offset(-4f * k, -14f * k))
    drawLine(suit, Offset(6f * k, -18f * k), Offset(44f * k, -6f * k), 7f * k, StrokeCap.Round)
    drawCircle(white, 4.2f * k, Offset(45f * k, -6f * k))
    drawCircle(skin, 10f * k, Offset(-2f * k, -38f * k))
    drawOval(white, Offset(-9f * k, -37f * k), Size(21f * k, 17f * k))
    drawCircle(skin, 2.6f * k, Offset(8f * k, -39f * k))
    drawCircle(Color(0xFF263238), 1.6f * k, Offset(4f * k, -43f * k))
    // Mũ: đuôi mũ rủ về phía sau, có bông trắng
    val hat = Path().apply {
        moveTo(-13f * k, -44f * k)
        lineTo(9f * k, -44f * k)
        lineTo(-24f * k, -66f * k)
        close()
    }
    drawPath(hat, suit)
    drawRoundRect(white, Offset(-14f * k, -49f * k), Size(24f * k, 7f * k), CornerRadius(3f * k))
    drawCircle(white, 4.5f * k, Offset(-24f * k, -66f * k))

    // Thân xe (che nửa dưới của ông già), viền vàng, thanh trượt cong ở đầu
    val body = Path().apply {
        moveTo(-64f * k, -10f * k)
        lineTo(-54f * k, 24f * k)
        lineTo(54f * k, 24f * k)
        cubicTo(74f * k, 22f * k, 86f * k, 6f * k, 82f * k, -16f * k)
        lineTo(64f * k, -8f * k)
        close()
    }
    drawPath(body, red)
    drawLine(gold, Offset(-64f * k, -10f * k), Offset(64f * k, -8f * k), 3.5f * k, StrokeCap.Round)
    val runner = Path().apply {
        moveTo(-70f * k, 36f * k)
        lineTo(56f * k, 36f * k)
        cubicTo(80f * k, 36f * k, 92f * k, 28f * k, 88f * k, 14f * k)
    }
    drawPath(runner, gold, style = Stroke(width = 3.2f * k, cap = StrokeCap.Round))
    drawLine(gold, Offset(-34f * k, 24f * k), Offset(-34f * k, 36f * k), 3f * k, StrokeCap.Round)
    drawLine(gold, Offset(30f * k, 24f * k), Offset(30f * k, 36f * k), 3f * k, StrokeCap.Round)
}

/** [p] = tiến độ lượt bay 0..1 (0 = vừa chạm mép trái, 1 = vừa ra khỏi mép phải). */
private fun DrawScope.xmSantaTrain(p: Float, eve: Boolean, glint: Color) {
    val w = size.width
    val h = size.height
    val k = w / 800f
    val ph = p * 16f // nhịp phi của tuần lộc
    val ox = -445f * k + p * (w + 545f * k)
    val oy = h * 0.14f + h * 0.012f * sin(XM_TWO_PI * p * 2f)
    val noseGlow = 0.6f + 0.4f * sin(XM_TWO_PI * p * 6f)

    withTransform({
        translate(ox, oy)
        rotate(-5f, Offset.Zero) // hơi chúc đầu lên như đang bay lên cao
    }) {
        // Vệt lấp lánh kéo dài phía sau xe
        val n = if (eve) 16 else 11
        for (j in 0 until n) {
            val f = j / n.toFloat()
            val gx = (-100f - 34f * j) * k
            val gy = (22f + 12f * sin(XM_TWO_PI * (ph * 0.5f + j * 0.17f))) * k
            val tw = 0.5f + 0.5f * sin(XM_TWO_PI * (ph * 0.8f + fxRand(j, 901)))
            xmGlint(Offset(gx, gy), (9f - 5f * f) * k, glint, (1f - f) * (0.35f + 0.65f * tw))
        }
        // Dây cương từ tay ông già tới con dẫn đầu
        drawLine(Color(0xFFFFC107).xmA(0.9f), Offset(46f * k, -6f * k), Offset(400f * k, -10f * k), 1.8f * k, StrokeCap.Round)
        // 3 con tuần lộc, con ngoài cùng là con dẫn đầu mũi đỏ
        for (i in 0 until 3) {
            xmReindeer(135f * k + i * 120f * k, k, ph + i * 0.2f, i == 2, noseGlow)
        }
        xmSleigh(k)
    }
}

// ---------------------------------------------------------------------------------------------
// Composable
// ---------------------------------------------------------------------------------------------

/**
 * Lớp hiệu ứng Giáng sinh, đặt cùng chỗ với TetCanvasEffect (trước Scaffold) để nằm dưới nội dung.
 *
 * @param isActive   false -> đứng hình (tiết kiệm pin khi app ở nền / có pop-up che)
 * @param intensity  0..1, độ đậm tổng thể. Mặc định 0.5 (đồ vật sáng hơn 1,35 lần), giảm xuống nếu muốn nhạt hơn
 */
@Composable
fun ChristmasCanvasEffect(
    isDark: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    intensity: Float = 0.5f
) {
    // Công tắc "Thường / ✨ HD" của hiệu ứng thời tiết nền (cùng khóa lưu với màn Cài đặt), tự cập nhật khi người dùng bật/tắt
    val context = LocalContext.current
    val hdState = remember {
        mutableStateOf(
            context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE).getBoolean("top_weather_fx_hd", false)
        )
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == "top_weather_fx_hd") hdState.value = sp.getBoolean("top_weather_fx_hd", false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val hd = hdState.value
    val cal = trueCalendar()
    val eve = christmasIsEve(cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    val glint = if (isDark) XM_GLINT_DARK else XM_GLINT_LIGHT

    val idleProgress = remember { mutableStateOf(0.25f) }
    val progressState = if (isActive) {
        val transition = rememberInfiniteTransition(label = "xmas_fx")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "xmas_progress"
        )
    } else {
        idleProgress
    }

    val baseAlpha = intensity.coerceIn(0f, 1f)
    // HD: lớp dây đèn + tuyết đậm hơn 25% để ánh sáng nổi bật
    val layerAlpha = if (hd) min(1f, baseAlpha * 1.25f) else baseAlpha
    // Đồ vật đứng trên thanh điều hướng sáng hơn dây đèn và tuyết một chút để không bị xám trên nền tối
    val objectAlpha = min(1f, baseAlpha * 1.35f)
    val snowColor = if (isDark) Color.White else Color(0xFF7FB2E5)

    Box(modifier = modifier) {
        // Lớp 1: dây đèn + tuyết rơi
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = layerAlpha
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val t = progressState.value
            if (hd) {
                xmGarlandHd(t, isDark, eve)
                xmSnowHd(t, snowColor)
                if (eve) xmShootingStars(t, isDark)
            } else {
                xmGarland(t, isDark)
                xmSnow(t, snowColor, 70)
            }
        }

        // Lớp 2: cây thông, hộp quà, người tuyết đứng trên thanh điều hướng
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = objectAlpha
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val t = progressState.value
            val w = size.width
            val gy = size.height * 0.885f

            xmMounds(gy, w, isDark)
            // Khoảng giữa màn hình để trống vì nút "+" ở tab Nhật kí nằm ở đó
            xmTree(t, w * 0.15f, gy, w * 0.85f)
            xmGiftStack(t, w * 0.36f, gy, w * 0.90f)
            xmSnowman(t, w * 0.81f, gy, w * 0.95f)

            if (hd) {
                xmTreeSparkles(t, w * 0.15f, gy, w * 0.85f, glint, eve)
                xmSnowGlitter(t, gy, w, glint)
                // Ông già Noel cưỡi tuần lộc: mỗi lượt bay ngang màn hình trong khoảng 8 giây
                val starts = if (eve) XM_SANTA_STARTS_EVE else XM_SANTA_STARTS
                for (s0 in starts) {
                    val p = (t - s0) / XM_SANTA_SPAN
                    if (p in 0f..1f) xmSantaTrain(p, eve, glint)
                }
            }
        }
    }
}
