package com.mrwind.vn

import android.graphics.*

/** Mây dùng chung: một khối liền nên mây trong suốt không bị chồng đậm; đỉnh sáng, đáy êm. */
internal object CloudArt {
    /** (cx, cy) là giữa đám mây; [k] = 1 thì rộng khoảng 70 đơn vị. */
    fun draw(cv: Canvas, cx: Float, cy: Float, k: Float, color: Int) {
        fun x(v: Float) = cx + v * k
        fun y(v: Float) = cy + v * k
        val path = Path().apply {
            moveTo(x(-27f), y(10f))
            cubicTo(x(-38f), y(10f), x(-37f), y(-3f), x(-25f), y(-2f))
            cubicTo(x(-25f), y(-12f), x(-13f), y(-15f), x(-8f), y(-8f))
            cubicTo(x(-5f), y(-22f), x(17f), y(-21f), x(19f), y(-7f))
            cubicTo(x(27f), y(-11f), x(34f), y(-5f), x(31f), y(1f))
            cubicTo(x(41f), y(2f), x(39f), y(10f), x(29f), y(10f))
            close()
        }
        val top = Color.argb(
            Color.alpha(color), (Color.red(color) + 255) / 2,
            (Color.green(color) + 255) / 2, (Color.blue(color) + 255) / 2
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = -0x1
        p.shader = LinearGradient(0f, y(-18f), 0f, y(10f), top, color, Shader.TileMode.CLAMP)
        cv.drawPath(path, p)
    }
}
