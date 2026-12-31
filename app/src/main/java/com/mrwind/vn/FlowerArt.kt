package com.mrwind.vn

import android.graphics.*
import kotlin.math.cos
import kotlin.math.sin

/** Nét vẽ đào / mai dùng chung: hoa 2 lớp có nhị, nụ có đài, cành thuôn có viền sáng. */
internal object FlowerArt {
    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [r] = bán kính tâm cánh quy ước (hoa rộng khoảng 1.28r). [turn] tính bằng độ. */
    fun flower(cv: Canvas, x: Float, y: Float, r: Float, mai: Boolean, turn: Float = 0f) {
        val p = paint()
        fun dot(dx: Float, dy: Float, rad: Float, color: Int) { p.color = color; cv.drawCircle(dx, dy, rad, p) }
        fun ring(dist: Float, rad: Float, color: Int) {
            for (k in 0..4) {
                val a = Math.toRadians(turn + 72.0 * k)
                dot(x + dist * cos(a).toFloat(), y + dist * sin(a).toFloat(), rad, color)
            }
        }
        ring(r * .7f, r * .58f, if (mai) 0xFFF2A900.toInt() else 0xFFE8558A.toInt())
        ring(r * .6f, r * .38f, if (mai) 0xFFFFE23A.toInt() else 0xFFFFB3CB.toInt())
        dot(x, y, r * .3f, if (mai) 0xFFC2410C.toInt() else 0xFFC81E5A.toInt())
        for (k in 0..3) {
            val a = Math.toRadians(turn + 36.0 + 97.0 * k)
            dot(x + r * .45f * cos(a).toFloat(), y + r * .45f * sin(a).toFloat(), r * .09f, 0xFFFFF2A0.toInt())
        }
    }

    fun bud(cv: Canvas, x: Float, y: Float, r: Float, mai: Boolean) {
        val p = paint()
        p.color = 0xFF6E8B2F.toInt()
        cv.drawCircle(x - r * .3f, y + r * .55f, r * .7f, p)
        p.color = if (mai) 0xFFB9B52E.toInt() else 0xFFC83A68.toInt()
        cv.drawCircle(x, y, r, p)
        p.color = if (mai) 0xFFFFE872.toInt() else 0xFFFF9DB8.toInt()
        cv.drawCircle(x - r * .25f, y - r * .3f, r * .45f, p)
    }

    fun leaf(cv: Canvas, x: Float, y: Float, len: Float, turn: Float) {
        val p = paint().apply { color = 0xFF6FA84A.toInt() }
        cv.save()
        cv.rotate(turn, x, y)
        cv.drawPath(Path().apply {
            moveTo(x, y)
            quadTo(x + len * .5f, y - len * .4f, x + len, y)
            quadTo(x + len * .5f, y + len * .3f, x, y)
        }, p)
        cv.restore()
    }

    /** Cành cong thuôn dần từ độ dày [w1] tới [w2]. */
    fun limb(
        cv: Canvas, x1: Float, y1: Float, qx: Float, qy: Float, x2: Float, y2: Float,
        w1: Float, w2: Float, color: Int = 0xFF4A2618.toInt()
    ) {
        val p = paint().apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        var ax = x1
        var ay = y1
        for (i in 1..12) {
            val t = i / 12f
            val u = 1f - t
            val bx = u * u * x1 + 2 * u * t * qx + t * t * x2
            val by = u * u * y1 + 2 * u * t * qy + t * t * y2
            val w = w1 + (w2 - w1) * t
            p.color = color; p.strokeWidth = w
            cv.drawLine(ax, ay, bx, by, p)
            p.color = 0x99D08A58.toInt(); p.strokeWidth = w * .22f
            cv.drawLine(ax - w * .24f, ay, bx - w * .24f, by, p)
            ax = bx
            ay = by
        }
    }
}
