package com.mrwind.vn

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/**
 * Sương mù dùng chung cho mọi widget: lớp mù dâng từ dưới lên và các dải sương mềm uốn lượn,
 * không có cạnh cứng. Vẽ trong khung (left, top, width, height) của hệ tọa độ đang dùng.
 */
internal object FogArt {
    /** Mỗi dải: cao độ, mép trái, chiều dài (tỉ lệ khung), độ dày (tỉ lệ cao), độ đậm, pha lượn. */
    private val BANDS = arrayOf(
        floatArrayOf(.30f, .30f, .80f, .075f, .085f, 0.4f),
        floatArrayOf(.52f, -.14f, .78f, .095f, .11f, 2.1f),
        floatArrayOf(.68f, .36f, .82f, .10f, .12f, 4.0f),
        floatArrayOf(.86f, -.08f, 1.12f, .13f, .15f, 1.2f)
    )

    fun draw(c: Canvas, left: Float, top: Float, width: Float, height: Float, color: Int = -0x1, strength: Float = 1f) {
        if (width <= 0f || height <= 0f || strength <= 0f) return
        val rgb = color and 0x00FFFFFF
        fun argb(a: Float) = rgb or ((a.coerceIn(0f, 1f) * 255f).toInt() shl 24)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = -0x1

        // Lớp mù nền, đậm dần về phía chân trời
        p.shader = LinearGradient(
            0f, top + height * .25f, 0f, top + height,
            argb(0f), argb(.26f * strength), Shader.TileMode.CLAMP
        )
        c.drawRect(left, top + height * .25f, left + width, top + height, p)

        // Một đốm mềm hình elip dùng lại cho mọi cụm sương
        fun puff(cx: Float, cy: Float, rx: Float, ry: Float, a: Float) {
            p.shader = RadialGradient(
                0f, 0f, 1f, intArrayOf(argb(a), argb(a * .55f), argb(0f)),
                floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP
            )
            c.save()
            c.translate(cx, cy)
            c.scale(rx, ry)
            c.drawCircle(0f, 0f, 1f, p)
            c.restore()
        }

        for (b in BANDS) {
            val n = 9
            val thick = height * b[3]
            val step = width * b[2] / n
            for (i in 0 until n) {
                val swell = sin(PI * (i + .5) / n).toFloat() // hai đầu dải mỏng và nhạt dần
                val wave = sin(i * .9f + b[5])
                puff(
                    left + width * b[1] + step * (i + .5f),
                    top + height * b[0] + wave * thick * .45f,
                    step * 1.9f,
                    thick * (.55f + .6f * swell + .15f * sin(i * 2.3f + b[5])),
                    b[4] * (.45f + .55f * swell) * strength
                )
            }
        }
        p.shader = null
    }
}
