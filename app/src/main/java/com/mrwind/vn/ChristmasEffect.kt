package com.mrwind.vn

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
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/*
 * HIỆU ỨNG GIÁNG SINH (nền ứng dụng)
 *  - Dây đèn nhấp nháy treo ở mép trên màn hình
 *  - Cây thông có đèn và ngôi sao, người tuyết, chồng hộp quà lắc lư đứng phía trên thanh điều hướng
 *  - Tuyết rơi
 *
 * Chạy trên Canvas, một vòng lặp 60s (mọi chuyển động dùng t * số nguyên nên lặp liền mạch).
 * Hiệu ứng lặp lại mỗi năm vì chỉ phụ thuộc ngày dương lịch: 20/12 -> 25/12.
 */

private const val XM_TWO_PI = (2.0 * PI).toFloat()
private const val XM_DEG_TO_RAD = (PI / 180.0).toFloat()

/** Dùng sau khi test xong: true khi hôm nay nằm trong 20/12 -> 25/12 dương lịch (month: 1..12). */
fun christmasIsSeason(month: Int, day: Int): Boolean = month == 12 && day in 20..25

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

    val layerAlpha = intensity.coerceIn(0f, 1f)
    // Đồ vật đứng trên thanh điều hướng sáng hơn dây đèn và tuyết một chút để không bị xám trên nền tối
    val objectAlpha = min(1f, layerAlpha * 1.35f)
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
            xmGarland(t, isDark)
            xmSnow(t, snowColor, 70)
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
        }
    }
}
