package com.mrwind.vn

import android.graphics.*
import kotlin.math.cos
import kotlin.math.sin

/** Nét vẽ đào / mai dùng chung: hoa 2 lớp có nhị, nụ có đài, cành thuôn có viền sáng. */
internal object FlowerArt {
    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG)

    /**
     * [r] = cỡ hoa (hoa rộng khoảng 2.7r). [turn] tính bằng độ.
     * Đào: cánh thon hơi nhọn, hồng phớt đậm dần vào tim, nhị tơ dài, kèm lá non.
     * Mai: cánh bầu tròn xòe rộng, đầu khía nhẹ, vàng tươi, tim cam nhị ngắn.
     * [petals] = cánh nào đã mở (mặc định cả 5).
     */
    fun flower(cv: Canvas, x: Float, y: Float, r: Float, mai: Boolean, turn: Float = 0f, petals: BooleanArray? = null) {
        val p = paint()
        cv.save()
        cv.translate(x, y)
        cv.rotate(turn)
        // Lá non của đào ló ra sau vài bông
        if (!mai && r >= 4.5f && (turn.toInt() % 3 == 0)) {
            leaf(cv, 0f, 0f, r * 2f, 36f, 0xFF7E9E3E.toInt())
        }
        val outer = if (mai) maiPetal(r) else daoPetal(r)
        for (k in 0..4) {
            if (petals != null && !petals[k]) continue
            cv.save()
            cv.rotate(72f * k)
            p.color = if (mai) 0xFFE89A00.toInt() else 0xFFD94C7E.toInt() // viền
            cv.drawPath(outer, p)
            cv.save()
            cv.translate(0f, -r * .08f)
            cv.scale(.84f, .87f)
            p.color = if (mai) 0xFFFFD21A.toInt() else 0xFFFF9EBB.toInt()
            cv.drawPath(outer, p)
            cv.restore()
            if (mai) { // gân gấp giữa cánh, loang sáng
                p.color = 0xFFFFEC66.toInt()
                cv.drawCircle(0f, -r * .82f, r * .27f, p)
            } else { // đầu cánh phớt trắng hồng
                p.color = 0xFFFFD6E2.toInt()
                cv.drawCircle(0f, -r * .86f, r * .2f, p)
                p.color = 0xFFF0668F.toInt()
                cv.drawCircle(0f, -r * .34f, r * .2f, p)
            }
            cv.restore()
        }
        // Nhị
        val line = paint().apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = maxOf(r * .07f, .4f) }
        val count = if (mai) 10 else 7
        val reach = if (mai) .46f else .78f
        for (k in 0 until count) {
            val a = Math.toRadians(18.0 + 360.0 / count * k)
            val len = r * reach * (if (k % 2 == 0) 1f else .76f)
            val ex = len * cos(a).toFloat()
            val ey = len * sin(a).toFloat()
            line.color = if (mai) 0xFFD97706.toInt() else 0xFFC81E5A.toInt()
            cv.drawLine(0f, 0f, ex, ey, line)
            p.color = if (mai) 0xFF9A4A0A.toInt() else 0xFFFFE45C.toInt()
            cv.drawCircle(ex, ey, r * (if (mai) .09f else .11f), p)
        }
        p.color = if (mai) 0xFFE8730C.toInt() else 0xFFA8124A.toInt()
        cv.drawCircle(0f, 0f, r * (if (mai) .25f else .18f), p)
        if (mai) {
            p.color = 0xFFA7C13A.toInt()
            cv.drawCircle(0f, 0f, r * .11f, p)
        }
        cv.restore()
    }

    /** Cánh đào: thon ở gốc, phình giữa, đầu hơi nhọn. Trục cánh hướng lên. */
    private fun daoPetal(r: Float) = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-r * .3f, -r * .28f, -r * .66f, -r * .66f, -r * .42f, -r * 1.08f)
        quadTo(-r * .22f, -r * 1.36f, 0f, -r * 1.42f)
        quadTo(r * .22f, -r * 1.36f, r * .42f, -r * 1.08f)
        cubicTo(r * .66f, -r * .66f, r * .3f, -r * .28f, 0f, 0f)
        close()
    }

    /** Cánh mai: rộng, bầu tròn, đầu khía nhẹ. */
    private fun maiPetal(r: Float) = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-r * .42f, -r * .2f, -r * .98f, -r * .7f, -r * .66f, -r * 1.14f)
        cubicTo(-r * .46f, -r * 1.42f, -r * .14f, -r * 1.34f, 0f, -r * 1.2f)
        cubicTo(r * .14f, -r * 1.34f, r * .46f, -r * 1.42f, r * .66f, -r * 1.14f)
        cubicTo(r * .98f, -r * .7f, r * .42f, -r * .2f, 0f, 0f)
        close()
    }

    /** Nụ đào tròn mập ôm đài nâu đỏ; nụ mai hình giọt nhọn xanh vàng, có cuống. */
    fun bud(cv: Canvas, x: Float, y: Float, r: Float, mai: Boolean) {
        val p = paint()
        fun dot(dx: Float, dy: Float, rad: Float, color: Int) { p.color = color; cv.drawCircle(x + dx, y + dy, rad, p) }
        fun shape(color: Int, build: Path.() -> Unit) { p.color = color; cv.drawPath(Path().apply(build), p) }
        if (mai) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = r * .34f
            p.color = 0xFF7C9430.toInt()
            cv.drawLine(x, y + r * .5f, x - r * .5f, y + r * 1.7f, p)
            p.style = Paint.Style.FILL
            shape(0xFF9DB52E.toInt()) {
                moveTo(x, y - r * 1.55f)
                cubicTo(x + r * 1.15f, y - r * .4f, x + r * .9f, y + r * .9f, x, y + r * .85f)
                cubicTo(x - r * .9f, y + r * .9f, x - r * 1.15f, y - r * .4f, x, y - r * 1.55f)
                close()
            }
            shape(0xFFFFD83A.toInt()) { // khe hé màu vàng ở đầu nụ
                moveTo(x, y - r * 1.55f)
                quadTo(x + r * .55f, y - r * .7f, x, y - r * .1f)
                quadTo(x - r * .55f, y - r * .7f, x, y - r * 1.55f)
                close()
            }
            dot(-r * .34f, r * .05f, r * .2f, 0xFFD5E27A.toInt())
        } else {
            dot(0f, -r * .1f, r * 1.08f, 0xFFD6336C.toInt())
            dot(-r * .28f, -r * .38f, r * .5f, 0xFFFF8FB0.toInt())
            dot(-r * .38f, -r * .52f, r * .18f, 0xFFFFD6E2.toInt())
            shape(0xFF8A2F2A.toInt()) { // đài ba thùy ôm gốc nụ
                moveTo(x - r * 1.05f, y)
                quadTo(x - r * .5f, y + r * .2f, x - r * .35f, y + r * .6f)
                quadTo(x, y - r * .05f, x + r * .35f, y + r * .6f)
                quadTo(x + r * .5f, y + r * .2f, x + r * 1.05f, y)
                quadTo(x + r * .8f, y + r * 1.25f, x, y + r * 1.3f)
                quadTo(x - r * .8f, y + r * 1.25f, x - r * 1.05f, y)
                close()
            }
        }
    }

    fun leaf(cv: Canvas, x: Float, y: Float, len: Float, turn: Float, color: Int = 0xFF6FA84A.toInt()) {
        val p = paint().apply { this.color = color }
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
