package com.mrwind.vn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Vẽ cành hoa 30 nụ và cánh hoa rụng của widget "Tết 2" (khung 1090x545, phần trái để trong suốt cho chữ).
 * Màu khóa cứng. mai = true: hoa mai vàng; false: hoa đào.
 */
internal object Tet2Art {
    private const val W = 1090
    private const val H = 545
    private const val BARK = 0xFFC49A6C.toInt()
    private const val HEART = 0xFFC2410C.toInt()

    /** Mỗi đoạn cành: đầu, điểm điều khiển, cuối, độ dày. */
    private val BRANCHES = arrayOf(
        floatArrayOf(505f, 108f, 640f, 230f, 780f, 365f, 15f),
        floatArrayOf(780f, 365f, 880f, 470f, 1062f, 452f, 13f),
        floatArrayOf(650f, 240f, 775f, 185f, 792f, 62f, 10f),
        floatArrayOf(795f, 380f, 900f, 275f, 1055f, 268f, 10f),
        floatArrayOf(612f, 200f, 590f, 285f, 640f, 335f, 7f),
        floatArrayOf(735f, 315f, 690f, 400f, 735f, 438f, 7f),
        floatArrayOf(778f, 160f, 860f, 175f, 945f, 92f, 7f),
        floatArrayOf(930f, 300f, 985f, 215f, 1045f, 165f, 7f)
    )

    /** 30 vị trí nụ (x, y), xếp theo thứ tự nở để hoa rải đều khắp cành. */
    private val SPOTS = floatArrayOf(
        1040f, 269f, 508f, 110f, 700f, 436f, 817f, 65f, 931f, 472f,
        681f, 225f, 854f, 302f, 962f, 110f, 609f, 338f, 1049f, 428f,
        799f, 187f, 819f, 429f, 741f, 327f, 572f, 203f, 940f, 242f,
        1045f, 165f, 889f, 165f, 750f, 119f, 930f, 319f, 890f, 409f,
        674f, 298f, 807f, 357f, 606f, 267f, 571f, 134f, 983f, 190f,
        981f, 429f, 689f, 370f, 898f, 100f, 733f, 185f, 833f, 133f
    )

    fun render(branch: TetCountdown.Branch, mai: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = BARK
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        for (b in BRANCHES) {
            path.reset()
            path.moveTo(b[0], b[1])
            path.quadTo(b[2], b[3], b[4], b[5])
            line.strokeWidth = b[6]
            cv.drawPath(path, line)
        }
        // Cuống ngắn nối từng nụ vào cành gần nhất
        line.strokeWidth = 5f
        for (i in 0 until TetCountdown.BUDS) {
            val x = SPOTS[i * 2]
            val y = SPOTS[i * 2 + 1]
            var bx = x
            var by = y
            var best = Float.MAX_VALUE
            for (b in BRANCHES) {
                for (s in 0..40) {
                    val t = s / 40f
                    val u = 1f - t
                    val px = u * u * b[0] + 2f * u * t * b[2] + t * t * b[4]
                    val py = u * u * b[1] + 2f * u * t * b[3] + t * t * b[5]
                    val d = hypot(px - x, py - y)
                    if (d < best) { best = d; bx = px; by = py }
                }
            }
            cv.drawLine(bx, by, x, y, line)
        }

        val petal = if (mai) 0xFFFFD02E.toInt() else 0xFFFF9DB5.toInt()
        val bud = if (mai) 0xFFEDBB47.toInt() else 0xFFF4799A.toInt()
        val onTree = TetCountdown.BUDS - branch.fallen
        for (i in 0 until TetCountdown.BUDS) {
            val x = SPOTS[i * 2]
            val y = SPOTS[i * 2 + 1]
            when {
                i >= onTree -> { // đã rụng: còn lại đài hoa
                    fill.color = HEART
                    cv.drawCircle(x, y, 6f, fill)
                }
                i < branch.bloomed -> {
                    fill.color = petal
                    for (k in 0..4) {
                        val a = Math.toRadians(-90.0 + 72 * k)
                        cv.drawCircle(x + 15f * cos(a).toFloat(), y + 15f * sin(a).toFloat(), 18f, fill)
                    }
                    cv.drawCircle(x, y, 14f, fill)
                    fill.color = HEART
                    cv.drawCircle(x, y, 9f, fill)
                }
                else -> {
                    fill.color = bud
                    cv.drawCircle(x, y, 12f, fill)
                }
            }
        }

        // Cánh hoa rụng ở cạnh dưới: rụng càng nhiều, cánh càng dày và chồng càng cao
        val band = 6f + 22f * branch.fallen / TetCountdown.BUDS
        for (i in 0 until branch.fallen * 4) {
            val x = 80f + (i * 0.618034f % 1f) * 930f
            val y = 533f - (i * 0.754878f % 1f) * band
            cv.save()
            cv.rotate((i * 47 % 360).toFloat(), x, y)
            fill.color = if (i % 3 == 0) bud else petal
            cv.drawOval(x - 7f, y - 12f, x + 7f, y + 12f, fill)
            cv.restore()
        }
        return bmp
    }
}
