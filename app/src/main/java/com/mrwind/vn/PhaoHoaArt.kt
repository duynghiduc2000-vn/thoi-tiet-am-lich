package com.mrwind.vn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tranh nền widget "Pháo hoa" (4x2): hệ tọa độ 360 x 180, xuất bitmap gấp đôi.
 * Các lớp: trời theo buổi -> mặt trời / sao -> mây -> pháo hoa (chỉ ban đêm) -> cảnh tỉnh -> mưa / sương.
 * Cảnh nằm bên PHẢI (x 182..356, mặt đất y = 160); bên trái để trống cho chữ.
 */
internal object PhaoHoaArt {

    class Scene(
        val provinceId: String?,   // null = làng quê có cây nêu
        val period: Int,           // theo SkyTime: 0 sáng, 1 trưa, 2 hoàng hôn, 3 tối
        val wx: SkyWeather,
        val seed: Int
    )

    private const val GOLD = 0xFFF2B33D.toInt()
    private const val RED = 0xFFD8402F.toInt()
    private const val PINK = 0xFFF27A9E.toInt()
    private const val GREEN = 0xFF4E9A5A.toInt()
    private const val LEAF = 0xFF79B85F.toInt()
    private const val YELLOW = 0xFFFFD04A.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Màu của lần vẽ hiện tại
    private lateinit var cv: Canvas
    private var land = 0      // màu khối chính của cảnh
    private var far = 0       // núi xa
    private var light = 0     // ô cửa (sáng đèn khi tối)
    private var water = 0
    private var softLeft = false
    private val WATER_SCENES = setOf(
        "HN", "HP", "QNI", "NB", "HNA", "HB", "BK", "CB", "NA", "QB", "QT", "DN", "QNA", "QNG", "GL", "PY", "KH", "LD", "DNO", "BTH", "VT", "DNA", "LA", "DT", "VL", "BT", "TV", "CT", "AG", "KG", "CM", "BL"
    )
    private var dark = false   // đang vẽ cảnh đêm

    @Synchronized
    fun render(s: Scene): Bitmap {
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        cv = Canvas(bmp)
        cv.scale(2f, 2f)
        cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 24f, 24f, Path.Direction.CW) })
        val p = s.period.coerceIn(0, 3)
        dark = p == 3
        land = intArrayOf(0xFF4A3F68.toInt(), 0xFF2F5D62.toInt(), 0xFF2A1236.toInt(), 0xFF07051A.toInt())[p]
        far = intArrayOf(0xFF8D86B4.toInt(), 0xFF86B7B0.toInt(), 0xFF6B3A66.toInt(), 0xFF3D3478.toInt())[p]
        light = if (p >= 2) 0xFFFFD98A.toInt() else 0xFFF4E9CF.toInt()
        water = intArrayOf(0xFF7F8FC4.toInt(), 0xFF4F9DB8.toInt(), 0xFF5A3560.toInt(), 0xFF121A44.toInt())[p]

        sky(s)
        if (p == 3) fireworks(s)
        box(0f, 160f, 360f, 20f, land)
        scene(s.provinceId, p == 3)
        weather(s.wx)
        return bmp
    }

    // ================= Trời =================
    private fun sky(s: Scene) {
        val top = intArrayOf(0xFF9DB6EA.toInt(), 0xFF5BB4F0.toInt(), 0xFF432463.toInt(), 0xFF090720.toInt())[s.period.coerceIn(0, 3)]
        val bottom = intArrayOf(0xFFFFD2B0.toInt(), 0xFFD8F1FF.toInt(), 0xFFD9703F.toInt(), 0xFF33205E.toInt())[s.period.coerceIn(0, 3)]
        fill.shader = LinearGradient(0f, 0f, 0f, 180f, top, bottom, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 360f, 180f, fill)
        fill.shader = null
        if (s.wx.overcast >= 0.4f) box(0f, 0f, 360f, 180f, alpha(0xFF8A93A6.toInt(), if (s.period >= 2) 70 else 90))

        if (s.wx.overcast < 0.4f) {
            if (s.period == 3) {
                val r = Random(11)
                repeat(36) { dot(4f + r.nextFloat() * 352f, 4f + r.nextFloat() * 118f, 0.5f + r.nextFloat() * 0.8f, 0xCCFFF3C9.toInt()) }
            } else {
                val y = if (s.period == 1) 32f else 74f
                val c = if (s.period == 2) 0xFFFFB347.toInt() else 0xFFFFD84D.toInt()
                dot(196f, y, 30f, alpha(c, 60)); dot(196f, y, 17f, c)
            }
        }
        if (s.wx != SkyWeather.CLEAR) {
            val c = when {
                s.period == 3 -> 0xAA4B4B70.toInt()
                s.wx.overcast >= 0.45f -> 0xCCC3CBDA.toInt()
                else -> 0xCCFFFFFF.toInt()
            }
            cloud(198f, 30f, 1f, c); cloud(306f, 20f, 1.15f, c)
            if (s.wx.overcast >= 0.4f) cloud(130f, 12f, 0.8f, c)
        }
    }

    private fun cloud(x: Float, y: Float, k: Float, c: Int) {
        val p = Path().apply {
            addRoundRect(x - 32 * k, y - 4 * k, x + 34 * k, y + 11 * k, 8 * k, 8 * k, Path.Direction.CW)
            addCircle(x - 10 * k, y - 4 * k, 12 * k, Path.Direction.CW)
            addCircle(x + 10 * k, y - 7 * k, 15 * k, Path.Direction.CW)
        }
        fill.color = c
        cv.drawPath(p, fill)
    }

    // ================= Pháo hoa =================
    private fun fireworks(s: Scene) {
        val dim = when {
            s.wx == SkyWeather.CLEAR || s.wx == SkyWeather.PARTLY -> 255
            s.wx == SkyWeather.FOG -> 140
            else -> 190
        }
        val r = Random(s.seed)
        val colors = intArrayOf(YELLOW, 0xFFFF5F8F.toInt(), 0xFF55E0CF.toInt(), 0xFFB58CFF.toInt(), 0xFF8FE36A.toInt()).toMutableList()
        colors.shuffle(r)
        burst(266f + r.nextInt(-6, 7), 52f + r.nextInt(-4, 5), 42f, colors[0], 28, dim)
        burst(326f + r.nextInt(-4, 5), 92f + r.nextInt(-5, 6), 28f, colors[1], 22, dim)
        burst(208f + r.nextInt(-6, 7), 40f + r.nextInt(-4, 5), 24f, colors[2], 20, dim)
        // Vệt pháo đang bay lên
        for (x in floatArrayOf(238f, 310f)) {
            var y = 146f
            while (y > 100f) { dot(x + (146f - y) * 0.06f, y, 1f, alpha(0xFFFFE9A8.toInt(), dim)); y -= 7f }
        }
    }

    private fun burst(x: Float, y: Float, radius: Float, color: Int, rays: Int, a: Int) {
        fill.shader = RadialGradient(x, y, radius * 1.3f, alpha(color, a * 2 / 5), alpha(color, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, radius * 1.3f, fill)
        fill.shader = null
        for (i in 0 until rays) {
            val ang = i * 2.0 * Math.PI / rays
            val k = if (i % 2 == 0) 1f else 0.76f
            val c = cos(ang).toFloat(); val sn = sin(ang).toFloat()
            val ex = x + c * radius * k
            val ey = y + sn * radius * k + radius * 0.16f   // rũ xuống nhẹ
            curve(alpha(color, a), 1.3f, x + c * radius * .26f, y + sn * radius * .26f, x + c * radius * k * .64f, y + sn * radius * k * .64f, ex, ey)
            dot(ex, ey, 1.6f, alpha(0xFFFFF4D6.toInt(), a))
            if (i % 2 == 0) dot(x + cos(ang + 0.2).toFloat() * radius * .46f, y + sin(ang + 0.2).toFloat() * radius * .46f, 1.1f, alpha(color, a))
        }
        dot(x, y, 2.4f, alpha(WHITE, a))
    }

    // ================= Thời tiết phủ lên cảnh =================
    private fun weather(w: SkyWeather) {
        val drops = when (w) {
            SkyWeather.DRIZZLE -> 40
            SkyWeather.RAIN -> 70
            SkyWeather.STORM -> 90
            else -> 0
        }
        val r = Random(5)
        repeat(drops) {
            val x = r.nextFloat() * 370f; val y = r.nextFloat() * 170f
            stroke(x, y, x - 3.5f, y + 10f, 0.9f, 0x88E6F0FF.toInt())
        }
        if (w == SkyWeather.SNOW) repeat(45) { dot(r.nextFloat() * 360f, r.nextFloat() * 170f, 1.4f, 0xCCFFFFFF.toInt()) }
        if (w == SkyWeather.STORM) poly(0x99FFF3A0.toInt(), 232f, 36f, 224f, 58f, 231f, 58f, 225f, 78f, 241f, 52f, 233f, 52f, 240f, 36f)
        if (w == SkyWeather.FOG) {
            box(-20f, 56f, 300f, 16f, 0x33FFFFFF, 8f)
            box(70f, 98f, 320f, 18f, 0x33FFFFFF, 9f)
            box(-20f, 138f, 320f, 18f, 0x3DFFFFFF, 9f)
        }
    }

    // ================= Công cụ vẽ =================
    private fun alpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    private fun dot(x: Float, y: Float, r: Float, c: Int) { fill.color = c; cv.drawCircle(x, y, r, fill) }

    private fun box(x: Float, y: Float, w: Float, h: Float, c: Int, r: Float = 0f) {
        fill.color = c
        cv.drawRoundRect(x, y, x + w, y + h, r, r, fill)
    }

    private fun oval(cx: Float, cy: Float, rx: Float, ry: Float, c: Int) {
        fill.color = c
        cv.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill)
    }

    private fun poly(c: Int, vararg v: Float) {
        val p = Path()
        p.moveTo(v[0], v[1])
        var i = 2
        while (i + 1 < v.size) { p.lineTo(v[i], v[i + 1]); i += 2 }
        p.close()
        fill.color = c
        cv.drawPath(p, fill)
    }

    private fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Int) {
        line.strokeWidth = w; line.color = c
        cv.drawLine(x1, y1, x2, y2, line)
    }

    private fun curve(c: Int, w: Float, x1: Float, y1: Float, qx: Float, qy: Float, x2: Float, y2: Float) {
        line.strokeWidth = w; line.color = c
        cv.drawPath(Path().apply { moveTo(x1, y1); quadTo(qx, qy, x2, y2) }, line)
    }

    /** Khối nền cong: mép trên đi qua các đỉnh (mỗi đỉnh một đường cong), đáy ở y = 160. */
    private fun hills(c: Int, x1: Float, x2: Float, y: Float, peak: Float, n: Int) {
        val p = Path().apply { moveTo(x1, 160f); lineTo(x1, y) }
        val step = (x2 - x1) / n
        for (i in 0 until n) p.quadTo(x1 + step * (i + .5f), peak + (i % 2) * 12f, x1 + step * (i + 1), y)
        p.lineTo(x2, 160f); p.close()
        fill.color = c
        // Cảnh có nước: đồi sát mép trái cũng mờ dần, nếu không vẫn lộ một cạnh thẳng trên mặt nước
        if (softLeft && x1 <= 184f) fill.shader = LinearGradient(x1, 0f, x1 + 55f, 0f, alpha(c, 0), c, Shader.TileMode.CLAMP)
        cv.drawPath(p, fill)
        fill.shader = null
    }

    /** Mặt nước dưới chân cảnh, có vài gợn sáng. */
    private fun lake(top: Float = 148f) {
        waterArea(top)
        for ((x, y) in listOf(196f to top + 8, 262f to top + 12, 322f to top + 7, 226f to top + 19, 292f to top + 22)) {
            stroke(x, y, x + 24f, y, 1.6f, 0x66FFE7B0)
        }
    }

    /** Mặt nước, mép trái mờ dần vào nền để không lộ cạnh thẳng. */
    private fun waterArea(top: Float) {
        fill.color = 0xFF000000.toInt()
        fill.shader = LinearGradient(178f, 0f, 238f, 0f, alpha(water, 0), water, Shader.TileMode.CLAMP)
        cv.drawRect(178f, top, 360f, 180f, fill)
        fill.shader = null
    }

    private fun windows(y: Float, h: Float, vararg xs: Float) { for (x in xs) box(x, y, 6f, h, light, 3f) }

    /** Mái ngói cong hai đầu đao, rộng [w], mép mái ở [y]. */
    private fun roof(cx: Float, y: Float, w: Float, h: Float, c: Int = land) {
        val p = Path().apply {
            moveTo(cx - w / 2 - 7, y - 6)
            quadTo(cx - w / 2 + 4, y + 1, cx - w / 2 + 12, y)
            lineTo(cx + w / 2 - 12, y)
            quadTo(cx + w / 2 - 4, y + 1, cx + w / 2 + 7, y - 6)
            quadTo(cx + w / 4, y - 7, cx + w / 5, y - h)
            lineTo(cx - w / 5, y - h)
            quadTo(cx - w / 4, y - 7, cx - w / 2 - 7, y - 6)
            close()
        }
        fill.color = c
        cv.drawPath(p, fill)
    }

    /** Đình / chùa một tầng. */
    private fun temple(cx: Float, w: Float, base: Float = 160f, wall: Int = land, roofColor: Int = land) {
        box(cx - w / 2 + 6, base - 24, w - 12, 24f, wall)
        roof(cx, base - 22, w, 20f, roofColor)
        var x = cx - w / 2 + 13
        while (x < cx + w / 2 - 14) { box(x, base - 15, 6f, 15f, light, 3f); x += 14f }
    }

    /** Tháp nhiều tầng thu nhỏ dần. */
    private fun tower(cx: Float, tiers: Int, w: Float, h: Float, c: Int = land, base: Float = 160f) {
        var y = base; var width = w
        repeat(tiers) {
            box(cx - width / 2 + 3, y - h, width - 6, h, c)
            box(cx - width / 2, y - h - 2, width, 4f, c, 2f)
            box(cx - 2.5f, y - h + 3, 5f, h - 6, light, 2.5f)
            y -= h; width *= 0.86f
        }
        poly(c, cx - width / 2, y - 1, cx, y - 16, cx + width / 2, y - 1)
    }

    /** Tháp Chăm: thân vuông, đỉnh nhiều nấc. */
    private fun cham(cx: Float, k: Float) {
        val c = 0xFFB5623F.toInt()
        box(cx - 15 * k, 160 - 36 * k, 30 * k, 36 * k, c)
        for (i in 0..3) box(cx - (19 - i * 4) * k, 160 - (40 + i * 9) * k, (38 - i * 8) * k, 8 * k, c, 3 * k)
        poly(c, cx - 4 * k, 160 - 68 * k, cx, 160 - 80 * k, cx + 4 * k, 160 - 68 * k)
        box(cx - 5 * k, 160 - 22 * k, 10 * k, 22 * k, light, 5 * k)
    }

    private fun pine(x: Float, base: Float, h: Float, c: Int = land) {
        box(x - 1.5f, base - h * .2f, 3f, h * .2f, c)
        for (i in 0..2) {
            val y = base - h * .15f - i * h * .24f
            val w = h * (.30f - i * .06f)
            poly(c, x - w, y, x, y - h * .38f, x + w, y)
        }
    }

    /** Cây dừa: thân cong thuôn dần có đốt, tàu lá xẻ rủ xuống, chùm trái dưới ngọn. */
    private fun coconut(x: Float, base: Float, h: Float, lean: Float) {
        val tx = x + lean; val ty = base - h
        val cx = x - lean * .25f; val cy = base - h * .55f   // điểm uốn của thân
        fun bx(t: Float) = (1 - t) * (1 - t) * x + 2 * (1 - t) * t * cx + t * t * tx
        fun by(t: Float) = (1 - t) * (1 - t) * base + 2 * (1 - t) * t * cy + t * t * ty
        val trunk = shade(0xFF8A6239.toInt(), dark)
        val ring = shade(0xFF5C3F24.toInt(), dark)
        val wide = (h * .085f).coerceIn(3.4f, 6f)
        val n = (h / 4.5f).toInt().coerceAtLeast(8)
        for (i in 0 until n) {
            val t = i / n.toFloat()
            val w = wide * (1f - t * .45f)
            stroke(bx(t), by(t), bx((i + 1f) / n), by((i + 1f) / n), w, trunk)
            stroke(bx(t) - w * .45f, by(t), bx(t) + w * .45f, by(t) - .6f, .8f, ring)
        }
        val len = (h * .46f).coerceIn(17f, 32f)
        val deep = shade(0xFF2E7D45.toInt(), dark)
        val fresh = shade(0xFF57A94B.toInt(), dark)
        // Lá sau đậm, lá trước sáng: (độ vươn ngang, độ cao đầu lá) theo tỉ lệ chiều dài lá
        frond(tx, ty, -len * .55f, -len * .62f, deep)
        frond(tx, ty, len * .5f, -len * .66f, deep)
        frond(tx, ty, -len, len * .34f, deep)
        frond(tx, ty, len, len * .38f, deep)
        frond(tx, ty, -len * .98f, -len * .2f, fresh)
        frond(tx, ty, len * .98f, -len * .16f, fresh)
        frond(tx, ty, len * .06f, -len * .82f, fresh)
        val nut = shade(0xFF9C7A2E.toInt(), dark)
        val nutLight = shade(0xFFC9A94A.toInt(), dark)
        for ((dx, dy) in listOf(-3.4f to 3.4f, 3.4f to 3.6f, 0f to 6f)) {
            dot(tx + dx, ty + dy, 3.1f, nut)
            dot(tx + dx - .9f, ty + dy - .9f, 1.1f, nutLight)
        }
    }

    /** Một tàu lá dừa: sống lá cong, hai hàng lá con xuôi về phía đầu lá và rủ xuống. */
    private fun frond(x: Float, y: Float, dx: Float, dy: Float, c: Int) {
        val qx = x + dx * .52f
        val qy = y + minOf(dy, 0f) - kotlin.math.abs(dx) * .34f - 3f
        val ex = x + dx; val ey = y + dy
        val len = kotlin.math.hypot(dx, dy)
        var t = .14f
        while (t < .97f) {
            val u = 1 - t
            val px = u * u * x + 2 * u * t * qx + t * t * ex
            val py = u * u * y + 2 * u * t * qy + t * t * ey
            var gx = u * (qx - x) + t * (ex - qx)
            var gy = u * (qy - y) + t * (ey - qy)
            val g = kotlin.math.hypot(gx, gy).coerceAtLeast(.01f)
            gx /= g; gy /= g
            val leaf = len * .3f * (1f - t * .55f)
            for (side in intArrayOf(-1, 1)) {
                val lx = px + (gx * .7f - gy * side * .6f) * leaf
                val ly = py + (gy * .7f + gx * side * .6f) * leaf + leaf * .38f
                stroke(px, py, lx, ly, 1.7f * (1f - t * .4f), c)
            }
            t += .075f
        }
        curve(c, 1.6f, x, y, qx, qy, ex, ey)
    }

    /** Bụi tre: nhiều thân có đốt, ngọn cong, lá nhọn mọc thành chùm. */
    private fun bamboo(x: Float, base: Float) {
        val stem = shade(0xFF8DA63A.toInt(), dark)
        val node = shade(0xFF54661F.toInt(), dark)
        // (lệch gốc, chiều cao, độ ngả ngọn)
        for ((off, h, bend) in listOf(Triple(-9f, 66f, -20f), Triple(-3f, 86f, -10f), Triple(3f, 76f, 16f), Triple(9f, 92f, 24f), Triple(13f, 54f, 22f))) {
            val sx = x + off
            val qx = sx; val qy = base - h * .8f
            val ex = sx + bend; val ey = base - h
            fun px(t: Float) = (1 - t) * (1 - t) * sx + 2 * (1 - t) * t * qx + t * t * ex
            fun py(t: Float) = (1 - t) * (1 - t) * base + 2 * (1 - t) * t * qy + t * t * ey
            for (i in 0 until 10) {
                val t = i / 10f
                stroke(px(t), py(t), px(t + .1f), py(t + .1f), 2.8f * (1f - t * .55f), stem)
                if (i in 1..7) stroke(px(t) - 1.8f, py(t), px(t) + 1.8f, py(t), 1f, node)
            }
            for (t in floatArrayOf(.55f, .72f, .86f, 1f)) {
                val side = if (bend < 0) -1f else 1f
                leafCluster(px(t), py(t), if (t > .8f) side else -side)
            }
        }
    }

    private fun leafCluster(x: Float, y: Float, side: Float) {
        val colors = intArrayOf(0xFF4E9A45.toInt(), 0xFF78B84E.toInt(), 0xFF3C8040.toInt())
        for ((i, v) in listOf(13f to 1f, 11f to 7f, 6f to 11f).withIndex()) {
            val ex = x + v.first * side; val ey = y + v.second
            val mx = (x + ex) / 2; val my = (y + ey) / 2
            val p = Path().apply {
                moveTo(x, y); quadTo(mx + 1.5f * side, my - 3.2f, ex, ey); quadTo(mx - 1.5f * side, my + 1.6f, x, y); close()
            }
            fill.color = shade(colors[i], dark); cv.drawPath(p, fill)
        }
    }

    /** Cây tán tròn có chấm hoa / quả. */
    private fun tree(x: Float, base: Float, r: Float, leaves: Int, dots: Int) {
        box(x - 3, base - r * 1.2f, 6f, r * 1.2f, land)
        dot(x, base - r * 1.7f, r, leaves)
        dot(x - r * .7f, base - r * 1.3f, r * .65f, leaves)
        dot(x + r * .7f, base - r * 1.35f, r * .65f, leaves)
        if (dots != 0) {
            val rnd = Random((x * 7).toInt())
            repeat(14) { dot(x - r + rnd.nextFloat() * r * 2, base - r * 2.4f + rnd.nextFloat() * r * 1.4f, 2.4f, dots) }
        }
    }

    private fun flag(x: Float, base: Float, h: Float, w: Float = 26f) {
        stroke(x, base, x, base - h, 2.4f, land)
        poly(RED, x, base - h, x + w, base - h + 2, x + w - 3, base - h + 9, x + w, base - h + 16, x, base - h + 16)
        star(x + w * .45f, base - h + 8.5f, 5f, YELLOW)
    }

    private fun star(cx: Float, cy: Float, r: Float, c: Int) {
        val v = FloatArray(20)
        for (i in 0 until 10) {
            val a = -Math.PI / 2 + i * Math.PI / 5
            val k = if (i % 2 == 0) r else r * .42f
            v[i * 2] = cx + cos(a).toFloat() * k
            v[i * 2 + 1] = cy + sin(a).toFloat() * k
        }
        poly(c, *v)
    }

    private fun boat(x: Float, y: Float, w: Float, sail: Int = 0) {
        poly(land, x - w / 2, y - 6, x + w / 2, y - 6, x + w / 3, y + 3, x - w / 3, y + 3)
        if (sail != 0) {
            stroke(x, y - 6, x, y - 34, 1.6f, land)
            poly(sail, x + 2, y - 33, x + 17, y - 11, x + 2, y - 9)
            poly(sail, x - 2, y - 27, x - 13, y - 11, x - 2, y - 9)
        }
    }

    private fun lotus(x: Float, y: Float, k: Float) {
        oval(x, y + 4 * k, 15 * k, 4.5f * k, GREEN)
        for (dx in floatArrayOf(-8f, 8f, -4f, 4f, 0f)) {
            poly(if (dx == 0f) 0xFFFFA9C2.toInt() else PINK, x, y + 3 * k, x + (dx - 4) * k, y - 4 * k, x + dx * k * 1.2f, y - (14 - kotlin.math.abs(dx) * .6f) * k, x + (dx + 4) * k, y - 4 * k)
        }
    }

    private fun deck(y: Float) {
        box(180f, y - 3, 180f, 6f, land)
        for (x in floatArrayOf(196f, 238f, 280f, 322f)) box(x, y + 3, 6f, 160f - y + 4, land)
    }

    /** Cầu dây văng hai trụ. */
    private fun cableBridge(towerColor: Int) {
        lake()
        deck(140f)
        for (tx in floatArrayOf(232f, 308f)) {
            for (i in 1..4) {
                stroke(tx, 74f + i * 4, tx - i * 10f, 138f, .9f, light)
                stroke(tx, 74f + i * 4, tx + i * 10f, 138f, .9f, light)
            }
            poly(towerColor, tx - 7, 150f, tx - 2, 68f, tx + 2, 68f, tx + 7, 150f, tx + 3, 150f, tx, 92f, tx - 3, 150f)
        }
    }

    private fun house(cx: Float, w: Float, h: Float, roofColor: Int = land, base: Float = 160f) {
        box(cx - w / 2, base - h, w, h, land)
        poly(roofColor, cx - w / 2 - 6, base - h, cx, base - h - w * .42f, cx + w / 2 + 6, base - h)
        box(cx - 4, base - 12, 8f, 12f, light, 2f)
    }

    private fun person(x: Float, base: Float, k: Float, c: Int = land) {
        dot(x, base - 19 * k, 3.6f * k, c)
        poly(c, x - 6 * k, base, x - 3 * k, base - 16 * k, x + 3 * k, base - 16 * k, x + 6 * k, base)
    }

    // ================= Cảnh từng tỉnh cũ =================
    private fun scene(id: String?, night: Boolean) {
        softLeft = id in WATER_SCENES
        when (id) {
            "HN" -> { // Tháp Rùa giữa hồ
                lake()
                oval(276f, 156f, 62f, 9f, land)
                box(246f, 130f, 60f, 26f, land); box(254f, 110f, 44f, 20f, land); box(263f, 94f, 26f, 16f, land)
                roof(276f, 95f, 30f, 14f)
                windows(141f, 15f, 253f, 270f, 290f); windows(115f, 12f, 261f, 285f); dot(276f, 102f, 4f, light)
            }
            "HP" -> { // Cầu Hoàng Văn Thụ (vòm) và hoa phượng
                lake(); deck(142f)
                curve(GOLD, 5f, 198f, 142f, 262f, 54f, 326f, 142f)
                for (x in floatArrayOf(216f, 234f, 252f, 270f, 288f, 306f)) {
                    val t = (x - 198f) / 128f
                    stroke(x, 142f - 176f * t * (1 - t), x, 142f, 1.2f, light)
                }
                tree(342f, 160f, 15f, GREEN, RED)
            }
            "HD" -> { // Côn Sơn: đền trên đồi thông
                hills(far, 180f, 360f, 138f, 84f, 2)
                temple(268f, 76f, 148f, roofColor = 0xFF9E3B2C.toInt())
                box(244f, 148f, 48f, 6f, land); box(234f, 154f, 68f, 6f, land)
                for ((x, h) in listOf(196f to 52f, 214f to 40f, 324f to 46f, 344f to 58f)) pine(x, 160f, h)
            }
            "QNI" -> { // Vịnh Hạ Long
                lake(140f)
                hills(far, 186f, 232f, 142f, 90f, 1)
                hills(land, 204f, 246f, 148f, 70f, 1)
                hills(far, 292f, 344f, 142f, 76f, 1)
                hills(land, 318f, 360f, 150f, 96f, 1)
                boat(272f, 154f, 42f, 0xFFE9852F.toInt())
            }
            "BN" -> { // Chùa Dâu: tháp Hòa Phong
                tower(262f, 3, 46f, 24f, 0xFF9E4B33.toInt())
                temple(320f, 68f); temple(206f, 46f)
            }
            "BG" -> { // Chùa Vĩnh Nghiêm: tam quan và tháp mộ
                temple(268f, 96f); box(250f, 104f, 36f, 34f, land); roof(268f, 108f, 56f, 18f); windows(117f, 14f, 258f, 272f)
                tower(336f, 3, 22f, 16f); tower(200f, 2, 22f, 16f)
            }
            "HY" -> { // Văn miếu Xích Đằng: cổng tam quan
                box(218f, 118f, 104f, 42f, 0xFF9E4B33.toInt())
                roof(270f, 120f, 60f, 18f); box(252f, 90f, 36f, 14f, 0xFF9E4B33.toInt()); roof(270f, 92f, 46f, 16f)
                roof(226f, 122f, 28f, 13f); roof(314f, 122f, 28f, 13f)
                for ((x, w) in listOf(228f to 14f, 260f to 20f, 298f to 14f)) box(x, 134f, w, 26f, light, 7f)
                tree(345f, 160f, 13f, GREEN, 0)
            }
            "TB" -> { // Gác chuông chùa Keo
                box(244f, 130f, 52f, 30f, land); roof(270f, 132f, 82f, 18f)
                box(250f, 104f, 40f, 16f, land); roof(270f, 108f, 68f, 16f)
                box(254f, 82f, 32f, 14f, land); roof(270f, 85f, 58f, 22f)
                windows(138f, 22f, 252f, 267f, 282f); windows(111f, 9f, 256f, 278f)
                temple(332f, 44f); tree(202f, 160f, 14f, GREEN, 0)
            }
            "NB" -> { // Tràng An: núi đá vôi, thuyền nan
                lake(144f)
                hills(far, 184f, 240f, 146f, 68f, 1); hills(land, 220f, 262f, 150f, 92f, 1); hills(far, 300f, 360f, 146f, 62f, 1)
                box(316f, 142f, 30f, 6f, land); temple(330f, 34f, 144f)
                boat(272f, 160f, 40f); person(268f, 154f, .7f); dot(268f, 137f, 1f, light)
                poly(0xFFE8D49A.toInt(), 259f, 141f, 268f, 134f, 277f, 141f)
            }
            "ND" -> { // Tháp Phổ Minh
                tower(262f, 7, 38f, 12f, 0xFF9E4B33.toInt())
                temple(326f, 62f); tree(204f, 160f, 15f, GREEN, 0)
            }
            "HNA" -> { // Chùa Tam Chúc bên hồ
                hills(far, 180f, 360f, 132f, 82f, 3)
                lake(146f); box(212f, 138f, 116f, 8f, land)
                temple(270f, 96f, 138f); box(252f, 98f, 36f, 20f, land); roof(270f, 101f, 62f, 20f)
                tower(340f, 3, 16f, 14f, base = 146f)
            }
            "PT" -> { // Đền Hùng
                hills(far, 180f, 360f, 140f, 74f, 2)
                temple(272f, 76f, 130f, roofColor = 0xFF9E3B2C.toInt())
                for (i in 0..4) box(252f - i * 6, 130f + i * 6, 40f + i * 12, 6f, if (i % 2 == 0) land else light)
                tree(206f, 160f, 18f, GREEN, 0); tree(340f, 160f, 16f, GREEN, 0)
            }
            "VP" -> { // Tam Đảo: nhà thờ đá trên núi
                hills(far, 180f, 360f, 120f, 58f, 3)
                hills(land, 180f, 360f, 148f, 112f, 2)
                box(248f, 104f, 46f, 30f, 0xFF9A9DA8.toInt()); box(286f, 82f, 20f, 52f, 0xFF9A9DA8.toInt())
                poly(land, 244f, 106f, 270f, 88f, 297f, 106f); poly(land, 283f, 84f, 296f, 62f, 309f, 84f)
                stroke(296f, 62f, 296f, 52f, 2f, land); stroke(292f, 56f, 300f, 56f, 2f, land)
                windows(116f, 14f, 255f, 267f, 279f, 293f)
                pine(214f, 150f, 40f); pine(336f, 148f, 44f)
            }
            "HB" -> { // Đập thủy điện Hòa Bình
                hills(far, 180f, 360f, 118f, 62f, 3)
                box(206f, 106f, 132f, 54f, 0xFF8B909C.toInt()); box(202f, 100f, 140f, 8f, land)
                for (x in floatArrayOf(222f, 248f, 274f, 300f)) {
                    box(x, 108f, 12f, 8f, land)
                    poly(0xE6EAF6FF.toInt(), x + 1, 116f, x + 11, 116f, x + 17, 152f, x - 5, 152f)
                }
                lake(150f)
            }
            "TNG" -> teaHills(night) // Đồi chè Tân Cương
            "BK" -> { // Hồ Ba Bể
                hills(far, 180f, 290f, 134f, 68f, 2); hills(land, 268f, 360f, 138f, 74f, 2); hills(land, 180f, 222f, 142f, 100f, 1)
                lake(138f); oval(312f, 140f, 20f, 5f, land); pine(312f, 140f, 22f)
                boat(250f, 158f, 46f); person(244f, 152f, .7f); person(260f, 152f, .7f)
            }
            "TQ" -> { // Cây đa Tân Trào và đình
                for ((dx, dy, r) in listOf(Triple(0f, 0f, 30f), Triple(-30f, 12f, 21f), Triple(30f, 10f, 23f), Triple(2f, -20f, 20f))) dot(250f + dx, 90f + dy, r, GREEN)
                for (x in floatArrayOf(240f, 250f, 261f)) box(x, 104f, 7f, 56f, land)
                for (x in floatArrayOf(224f, 230f, 273f, 279f)) stroke(x, 112f, x, 148f, 1.2f, land)
                temple(326f, 60f)
            }
            "HG" -> { // Cột cờ Lũng Cú
                hills(far, 180f, 360f, 132f, 86f, 3)
                hills(land, 204f, 340f, 160f, 84f, 1)
                box(264f, 104f, 16f, 22f, 0xFFB9AA90.toInt()); box(260f, 100f, 24f, 6f, land); box(269f, 108f, 6f, 10f, light, 2f)
                flag(272f, 100f, 52f, 36f)
                tree(342f, 160f, 11f, 0xFF7A5A6A.toInt(), 0xFFFFC7DA.toInt())
            }
            "LCA" -> { // Fansipan: đỉnh chóp và cáp treo
                poly(far, 180f, 160f, 230f, 88f, 270f, 160f)
                poly(land, 216f, 160f, 290f, 62f, 360f, 160f)
                poly(0xFFEFF4FF.toInt(), 276f, 81f, 290f, 62f, 304f, 82f, 296f, 78f, 290f, 86f, 283f, 77f)
                flag(290f, 62f, 24f, 18f)
                stroke(186f, 140f, 280f, 80f, 1f, light)
                for ((x, y) in listOf(214f to 122f, 248f to 100f)) { stroke(x, y, x, y + 4, 1f, light); box(x - 6, y + 4, 12f, 9f, RED, 2f) }
            }
            "YB" -> terraces(night) // Ruộng bậc thang Mù Cang Chải
            "CB" -> { // Thác Bản Giốc
                hills(far, 180f, 360f, 110f, 56f, 3)
                box(196f, 96f, 150f, 56f, land)
                for ((x, w) in listOf(206f to 24f, 240f to 40f, 290f to 16f, 316f to 20f)) {
                    box(x, 100f, w, 26f, 0xFFEAF6FF.toInt(), 5f); box(x - 4, 130f, w + 8, 24f, 0xE6CFE8F8.toInt(), 6f)
                }
                for (x in floatArrayOf(200f, 234f, 283f, 342f)) dot(x, 98f, 11f, GREEN)
                lake(150f)
            }
            "LS" -> { // Núi Tô Thị
                hills(far, 180f, 360f, 134f, 86f, 2)
                poly(land, 222f, 160f, 244f, 118f, 262f, 108f, 298f, 112f, 322f, 160f)
                poly(far, 262f, 110f, 266f, 82f, 272f, 74f, 278f, 76f, 280f, 90f, 288f, 96f, 286f, 111f)
                dot(272f, 70f, 7f, far); dot(283f, 93f, 5f, far)
                temple(206f, 44f); tree(342f, 160f, 14f, GREEN, PINK)
            }
            "LCH" -> { // Pu Ta Leng: núi cao và đỗ quyên
                poly(far, 184f, 160f, 240f, 70f, 296f, 160f); poly(land, 244f, 160f, 306f, 58f, 360f, 148f, 360f, 160f)
                box(196f, 118f, 110f, 8f, 0x66FFFFFF, 4f); box(268f, 104f, 90f, 7f, 0x55FFFFFF, 4f)
                tree(208f, 160f, 14f, GREEN, RED); tree(338f, 160f, 16f, GREEN, PINK)
                house(268f, 26f, 14f)
            }
            "DB" -> { // Tượng đài Chiến thắng Điện Biên Phủ
                hills(far, 180f, 360f, 136f, 82f, 3)
                box(240f, 138f, 66f, 22f, land); box(248f, 130f, 50f, 8f, land)
                val bronze = 0xFFB98A4A.toInt()
                person(258f, 130f, 1.6f, bronze); person(276f, 130f, 2f, bronze); person(292f, 130f, 1.5f, bronze)
                flag(280f, 96f, 42f, 30f)
                tree(342f, 160f, 14f, GREEN, WHITE); tree(206f, 160f, 14f, GREEN, WHITE)
            }
            "SL" -> { // Hoa mận Mộc Châu
                hills(far, 180f, 360f, 132f, 84f, 2); hills(GREEN, 180f, 360f, 152f, 122f, 2)
                tree(214f, 160f, 19f, 0xFFF6F1F4.toInt(), 0xFFFFC7DA.toInt())
                tree(318f, 160f, 24f, 0xFFF6F1F4.toInt(), 0xFFFFC7DA.toInt())
                house(268f, 34f, 18f, 0xFF8A5A2B.toInt())
            }
            "TH" -> { // Thành nhà Hồ: cổng đá ba vòm
                val stone = 0xFF8E8A84.toInt()
                box(204f, 108f, 136f, 52f, stone); box(198f, 102f, 148f, 8f, land)
                for (y in floatArrayOf(122f, 136f, 150f)) stroke(204f, y, 340f, y, 1f, land)
                box(220f, 130f, 22f, 30f, light, 11f); box(258f, 118f, 30f, 42f, light, 15f); box(304f, 130f, 22f, 30f, light, 11f)
                tree(190f, 160f, 10f, GREEN, 0)
            }
            "NA" -> { // Làng Sen: nhà tranh, tre, đầm sen
                house(268f, 66f, 26f, 0xFFB08A4E.toInt(), 148f)
                box(248f, 134f, 8f, 10f, light); box(282f, 134f, 8f, 10f, light)
                bamboo(207f, 150f)
                lake(148f)
                for ((x, k) in listOf(228f to 1f, 306f to 1.1f, 342f to .8f)) lotus(x, 160f, k)
            }
            "HT" -> { // Ngã ba Đồng Lộc: đài tưởng niệm giữa rừng thông
                hills(far, 180f, 360f, 138f, 96f, 3)
                box(232f, 152f, 80f, 8f, 0xFFB9BEC9.toInt())
                poly(0xFFD7DBE3.toInt(), 262f, 152f, 268f, 70f, 272f, 62f, 276f, 70f, 282f, 152f)
                star(272f, 82f, 7f, RED)
                for (x in floatArrayOf(240f, 249f, 295f, 304f)) box(x, 142f, 6f, 10f, WHITE, 2f)
                for ((x, h) in listOf(196f to 48f, 214f to 60f, 328f to 56f, 346f to 42f)) pine(x, 160f, h)
            }
            "QB" -> { // Động Phong Nha
                hills(land, 184f, 360f, 92f, 48f, 2)
                lake(146f)
                oval(272f, 146f, 52f, 36f, 0xFF10262E.toInt())
                for ((x, h) in listOf(236f to 14f, 250f to 24f, 268f to 17f, 288f to 27f, 306f to 13f)) poly(far, x - 6, 112f, x + 6, 112f, x, 112f + h)
                waterArea(146f)
                boat(266f, 156f, 40f); person(262f, 150f, .7f); dot(278f, 146f, 2.5f, YELLOW)
            }
            "QT" -> { // Cầu Hiền Lương và cột cờ
                lake(); deck(138f)
                for (i in 0..5) {
                    val x = 190f + i * 24
                    stroke(x, 138f, x + 12, 116f, 2f, if (i < 3) 0xFF3E7CB8.toInt() else GOLD)
                    stroke(x + 12, 116f, x + 24, 138f, 2f, if (i < 3) 0xFF3E7CB8.toInt() else GOLD)
                    if (i < 5) stroke(x + 12, 116f, x + 36, 116f, 2f, if (i < 2) 0xFF3E7CB8.toInt() else GOLD)
                }
                flag(338f, 138f, 76f, 20f)
            }
            "TTH" -> { // Ngọ Môn
                box(188f, 128f, 154f, 32f, land)
                box(214f, 114f, 102f, 14f, land); roof(265f, 116f, 108f, 18f, 0xFFC99A35.toInt())
                box(234f, 92f, 62f, 8f, land); roof(265f, 95f, 70f, 17f, 0xFFC99A35.toInt())
                box(258f, 142f, 16f, 18f, light, 8f); windows(147f, 13f, 226f, 300f); windows(118f, 10f, 232f, 248f, 278f, 294f)
            }
            "DN" -> { // Cầu Rồng, tối thì phun lửa
                lake(); deck(150f)
                val body = Path().apply {
                    moveTo(192f, 146f); cubicTo(202f, 112f, 224f, 112f, 234f, 146f); cubicTo(244f, 112f, 266f, 112f, 276f, 146f)
                    cubicTo(282f, 128f, 288f, 122f, 296f, 122f); cubicTo(305f, 122f, 306f, 116f, 307f, 106f)
                }
                for ((x, y) in listOf(197f to 128f, 209f to 121f, 224f to 124f, 239f to 128f, 251f to 121f, 266f to 124f, 283f to 127f, 295f to 119f)) {
                    poly(0xFFE8590C.toInt(), x - 2, y + 3, x + 2, y - 9, x + 9, y + 2)
                }
                line.strokeWidth = 12f; line.color = 0xFFD98A0B.toInt(); cv.drawPath(body, line)
                line.strokeWidth = 8f; line.color = 0xFFFFCB3D.toInt(); cv.drawPath(body, line)
                poly(0xFFF4A623.toInt(), 194f, 147f, 176f, 136f, 178f, 118f, 187f, 130f, 192f, 130f, 190f, 114f, 201f, 108f, 199f, 122f, 207f, 134f)
                poly(0xFFE8590C.toInt(), 300f, 96f, 282f, 92f, 294f, 101f, 278f, 104f, 293f, 109f, 283f, 117f, 303f, 111f)
                poly(0xFFFFCB3D.toInt(), 296f, 100f, 298f, 86f, 312f, 82f, 324f, 84f, 328f, 89f, 343f, 91f, 344f, 97f, 330f, 99f, 342f, 108f, 338f, 114f, 318f, 115f, 310f, 108f, 298f, 111f)
                curve(0xFFFFCB3D.toInt(), 2.6f, 309f, 85f, 304f, 72f, 290f, 71f)
                curve(0xFFFFCB3D.toInt(), 2.6f, 319f, 84f, 317f, 70f, 306f, 65f)
                curve(0xFFFFE08A.toInt(), 1.3f, 340f, 92f, 350f, 88f, 348f, 77f)
                dot(317f, 93f, 4f, WHITE); dot(318f, 93f, 2f, 0xFF1D1440.toInt())
                if (night) {
                    poly(0xFFFF6B1A.toInt(), 341f, 101f, 352f, 90f, 364f, 94f, 355f, 100f, 364f, 106f, 353f, 106f, 358f, 116f, 347f, 110f)
                    poly(0xFFFFE05A.toInt(), 343f, 102f, 355f, 99f, 351f, 103f, 355f, 108f)
                }
            }
            "QNA" -> { // Chùa Cầu Hội An
                lake(148f)
                val brick = 0xFF9E4B33.toInt()
                box(196f, 134f, 160f, 8f, brick)
                for (x in floatArrayOf(210f, 250f, 290f, 328f)) box(x, 140f, 14f, 16f, brick)
                for (x in floatArrayOf(230f, 270f, 310f)) box(x, 142f, 16f, 12f, land, 7f)
                box(212f, 114f, 128f, 20f, brick); roof(276f, 116f, 132f, 17f); roof(276f, 101f, 54f, 13f)
                for (x in floatArrayOf(220f, 244f, 270f, 296f, 320f)) box(x, 120f, 12f, 14f, light, 2f)
                for ((x, c) in listOf(200f to RED, 348f to GOLD)) { stroke(x, 92f, x, 106f, 1f, land); oval(x, 114f, 7f, 9f, c) }
            }
            "QNG" -> { // Đảo Lý Sơn
                lake(146f)
                poly(GREEN, 188f, 148f, 214f, 110f, 248f, 96f, 262f, 106f, 278f, 148f)
                poly(land, 188f, 148f, 214f, 112f, 220f, 148f)
                box(322f, 92f, 14f, 56f, 0xFFF4F1E8.toInt()); box(322f, 108f, 14f, 9f, RED); box(322f, 128f, 14f, 9f, RED)
                box(319f, 82f, 20f, 10f, land); box(324f, 84f, 10f, 7f, YELLOW); poly(RED, 319f, 82f, 329f, 72f, 339f, 82f)
                if (night) poly(0x55FFF3A0, 324f, 87f, 260f, 70f, 260f, 92f)
                boat(290f, 160f, 34f, 0xFFF4F1E8.toInt())
            }
            "KT" -> { // Nhà rông
                hills(far, 180f, 360f, 140f, 98f, 3)
                for (x in floatArrayOf(246f, 264f, 282f, 298f)) box(x, 134f, 5f, 26f, land)
                box(236f, 120f, 76f, 18f, land); windows(125f, 11f, 252f, 271f, 290f)
                val straw = 0xFFA8763E.toInt()
                val p = Path().apply { moveTo(228f, 122f); quadTo(256f, 100f, 262f, 48f); quadTo(274f, 58f, 286f, 48f); quadTo(292f, 100f, 320f, 122f); close() }
                fill.color = straw; cv.drawPath(p, fill)
                stroke(274f, 56f, 274f, 120f, 1.2f, land); stroke(250f, 100f, 298f, 100f, 1.2f, land)
                stroke(274f, 160f, 252f, 138f, 3f, straw); pine(204f, 160f, 42f); tree(340f, 160f, 14f, GREEN, 0)
            }
            "GL" -> { // Biển Hồ T'Nưng giữa đồi thông
                hills(far, 180f, 360f, 128f, 82f, 3)
                hills(land, 180f, 232f, 156f, 112f, 1); hills(land, 312f, 360f, 156f, 108f, 1)
                lake(134f)
                for ((x, h) in listOf(188f to 52f, 204f to 64f, 220f to 42f, 326f to 44f, 340f to 66f, 355f to 50f)) pine(x, 152f, h)
                boat(268f, 154f, 34f); person(268f, 149f, .7f)
            }
            "BD" -> { // Tháp Đôi Quy Nhơn
                hills(far, 180f, 360f, 144f, 112f, 3)
                cham(250f, 1.15f); cham(298f, .95f)
                coconut(198f, 160f, 62f, -4f); tree(340f, 160f, 13f, GREEN, 0)
            }
            "PY" -> { // Gành Đá Đĩa
                lake(140f)
                val rock = intArrayOf(0xFF4A4552.toInt(), 0xFF5E5866.toInt(), 0xFF3A3642.toInt())
                val tops = floatArrayOf(146f, 138f, 128f, 134f, 116f, 122f, 106f, 114f, 100f, 110f, 120f, 132f, 126f, 142f, 150f)
                for ((i, top) in tops.withIndex()) {
                    val x = 196f + i * 10
                    box(x, top, 9.4f, 168f - top, rock[i % 3], 1.5f)
                    box(x, top, 9.4f, 4f, 0xFFA29AA8.toInt(), 2f)
                }
                stroke(190f, 170f, 350f, 170f, 3f, 0xAAEAF6FF.toInt())
            }
            "DL" -> { // Voi Tây Nguyên
                hills(far, 180f, 360f, 140f, 102f, 3)
                val gray = 0xFF8C8793.toInt()
                oval(268f, 126f, 38f, 24f, gray); dot(306f, 112f, 18f, gray); oval(298f, 116f, 11f, 16f, 0xFF77727F.toInt())
                for (x in floatArrayOf(238f, 256f, 278f, 292f)) box(x, 136f, 11f, 24f, gray, 3f)
                curve(gray, 8f, 318f, 118f, 336f, 132f, 326f, 154f)
                curve(0xFFFFF4DC.toInt(), 3f, 312f, 124f, 320f, 136f, 334f, 134f)
                curve(gray, 2.5f, 232f, 118f, 222f, 128f, 224f, 142f)
                dot(312f, 108f, 2f, land)
                box(248f, 100f, 40f, 10f, RED, 3f); person(268f, 101f, .9f)
                tree(200f, 160f, 15f, GREEN, WHITE)
            }
            "KH" -> { // Tháp Trầm Hương bên biển
                lake(146f)
                box(244f, 140f, 56f, 8f, land)
                for ((dx, h) in listOf(-18f to 46f, 18f to 46f, -9f to 62f, 9f to 62f, 0f to 80f)) {
                    poly(if (dx == 0f) 0xFFFFA9C2.toInt() else PINK, 272f + dx - 9, 140f, 272f + dx - 6, 140f - h * .6f, 272f + dx * 1.3f, 140f - h, 272f + dx + 6, 140f - h * .6f, 272f + dx + 9, 140f)
                }
                windows(128f, 12f, 260f, 278f)
                coconut(202f, 156f, 64f, 8f); coconut(340f, 156f, 54f, -10f)
            }
            "NT" -> { // Tháp Po Klong Garai, giàn nho
                hills(far, 180f, 360f, 148f, 108f, 3)
                hills(0xFFA9804F.toInt(), 220f, 324f, 160f, 108f, 1)
                box(246f, 130f, 52f, 6f, land); cham(272f, .9f)
                for (x0 in floatArrayOf(184f, 312f)) {
                    stroke(x0, 134f, x0 + 44, 134f, 2f, land)
                    for (i in 0..2) {
                        val x = x0 + 6 + i * 16
                        stroke(x, 134f, x, 160f, 2f, land); dot(x, 132f, 6f, GREEN)
                        for ((dx, dy) in listOf(-3f to 140f, 3f to 140f, 0f to 145f)) dot(x + dx, dy, 3f, 0xFF7B4FA0.toInt())
                    }
                }
            }
            "LD" -> { // Đà Lạt: đồi thông, nụ atisô, hoa dã quỳ, mai anh đào
                hills(far, 180f, 360f, 136f, 100f, 3)
                pine(186f, 156f, 54f); pine(332f, 150f, 60f); pine(350f, 156f, 44f)
                lake(148f)
                for ((dx, c) in listOf(-14f to LEAF, 14f to LEAF, 0f to GREEN)) {
                    val p = Path().apply { moveTo(218f, 148f); quadTo(218f + dx * 2.6f - 12, 126f, 218f + dx * 1.4f, if (dx == 0f) 90f else 108f); quadTo(218f + dx * 2.6f + 12, 126f, 218f, 148f); close() }
                    fill.color = c; cv.drawPath(p, fill)
                }
                for (i in 0 until 12) {
                    val a = i * Math.PI / 6
                    stroke(278f, 116f, 278f + cos(a).toFloat() * 30, 116f + sin(a).toFloat() * 30, 9f, 0xFFFFC21A.toInt())
                }
                dot(278f, 116f, 14f, 0xFF8A4B12.toInt()); box(274f, 146f, 8f, 4f, land)
                curve(0xFF5A3A2A.toInt(), 3f, 364f, 40f, 330f, 52f, 312f, 74f)
                for ((x, y) in listOf(312f to 74f, 326f to 60f, 342f to 52f, 334f to 72f, 356f to 40f)) { dot(x, y, 5f, PINK); dot(x, y, 1.8f, 0xFFB8275A.toInt()) }
            }
            "DNO" -> { // Hồ Tà Đùng: nhiều đảo nhỏ
                hills(far, 180f, 360f, 126f, 82f, 3)
                lake(122f)
                for ((x, y, w) in listOf(Triple(208f, 136f, 40f), Triple(268f, 130f, 30f), Triple(326f, 138f, 46f), Triple(240f, 156f, 52f), Triple(304f, 160f, 36f))) {
                    val p = Path().apply { moveTo(x - w / 2, y); quadTo(x, y - w * .7f, x + w / 2, y); close() }
                    fill.color = GREEN; cv.drawPath(p, fill)
                    pine(x + w / 8, y - w * .22f, 16f)
                }
                boat(280f, 148f, 22f)
            }
            "BTH" -> { // Đồi cát Mũi Né
                lake(132f)
                val sand = 0xFFE4A45A.toInt()
                val a = Path().apply { moveTo(178f, 160f); quadTo(230f, 92f, 292f, 150f); lineTo(292f, 180f); lineTo(178f, 180f); close() }
                fill.color = sand
                fill.shader = LinearGradient(178f, 0f, 228f, 0f, alpha(sand, 0), sand, Shader.TileMode.CLAMP)
                cv.drawPath(a, fill)
                fill.shader = null
                val b = Path().apply { moveTo(236f, 180f); quadTo(304f, 100f, 360f, 138f); lineTo(360f, 180f); close() }
                fill.color = 0xFFC9823F.toInt(); cv.drawPath(b, fill)
                coconut(336f, 134f, 56f, -12f); coconut(354f, 140f, 42f, 2f)
                for (x in floatArrayOf(214f, 226f, 240f)) dot(x, 134f + (x - 214) * .1f, 1.6f, land)
                boat(300f, 134f, 26f, 0xFFF4F1E8.toInt())
            }
            "HCM" -> { // Chợ Bến Thành và Landmark 81
                for ((x, y) in listOf(318f to 100f, 323f to 84f, 328f to 70f, 332f to 54f, 334f to 70f, 338f to 84f, 343f to 100f)) box(x, y, 5.4f, 160f - y, land)
                box(330f, 92f, 3f, 62f, light)
                box(190f, 132f, 116f, 28f, land); box(228f, 104f, 40f, 30f, land); poly(land, 228f, 106f, 236f, 90f, 260f, 90f, 268f, 106f)
                dot(248f, 113f, 9f, light); stroke(248f, 113f, 248f, 108f, 1.4f, land); stroke(248f, 113f, 253f, 115f, 1.4f, land)
                box(240f, 140f, 16f, 20f, light, 8f); windows(142f, 9f, 198f, 212f, 280f, 294f)
            }
            "BDU" -> { // Chợ Thủ Dầu Một: tháp đồng hồ
                box(196f, 134f, 144f, 26f, land); roof(214f, 136f, 36f, 14f, 0xFF9E4B33.toInt()); roof(322f, 136f, 36f, 14f, 0xFF9E4B33.toInt())
                box(254f, 82f, 28f, 78f, land); box(250f, 80f, 36f, 6f, land); poly(0xFF9E4B33.toInt(), 250f, 80f, 268f, 58f, 286f, 80f)
                dot(268f, 98f, 9f, light); stroke(268f, 98f, 268f, 93f, 1.4f, land); stroke(268f, 98f, 272f, 101f, 1.4f, land)
                box(261f, 142f, 14f, 18f, light, 7f); windows(143f, 10f, 204f, 220f, 236f, 292f, 308f, 324f)
            }
            "VT" -> { // Tượng Chúa trên núi Nhỏ
                lake(146f)
                hills(GREEN, 196f, 350f, 156f, 76f, 1)
                val white = 0xFFF4F1E8.toInt()
                poly(white, 268f, 116f, 271f, 72f, 276f, 68f, 281f, 72f, 284f, 116f)
                box(250f, 74f, 52f, 6f, white, 3f); dot(276f, 62f, 6f, white); box(264f, 114f, 24f, 6f, land)
                coconut(196f, 158f, 46f, -6f); boat(334f, 164f, 30f, white)
            }
            "DNA" -> { // Hồ Trị An
                hills(far, 180f, 360f, 122f, 84f, 3)
                hills(GREEN, 180f, 236f, 140f, 102f, 1); hills(GREEN, 314f, 360f, 140f, 98f, 1)
                lake(132f); oval(306f, 144f, 24f, 5f, land); tree(306f, 144f, 9f, GREEN, 0)
                boat(246f, 158f, 40f); person(238f, 152f, .7f)
                stroke(240f, 140f, 260f, 128f, 1f, land); curve(light, .8f, 260f, 128f, 272f, 134f, 272f, 156f)
            }
            "BP" -> { // Rừng cao su
                for (i in 0..6) {
                    val x = 192f + i * 26
                    box(x, 92f, 6f, 68f, 0xFFB9A78E.toInt())
                    for (y in floatArrayOf(106f, 128f, 146f)) stroke(x, y, x + 6, y - 4, 1.2f, land)
                    box(x - 1, 134f, 8f, 6f, land, 3f); dot(x + 3, 143f, 2.2f, WHITE)
                }
                for (i in 0..8) dot(190f + i * 22, 86f + (i % 2) * 10, 19f, if (i % 2 == 0) GREEN else 0xFF3C7A48.toInt())
            }
            "TNI" -> { // Núi Bà Đen
                poly(far, 184f, 156f, 250f, 82f, 272f, 66f, 292f, 78f, 360f, 156f)
                dot(272f, 60f, 5f, light); box(269f, 63f, 6f, 8f, light)
                stroke(206f, 146f, 264f, 78f, .9f, light)
                for ((x, y) in listOf(224f to 125f, 246f to 99f)) box(x - 4, y, 9f, 7f, YELLOW, 2f)
                box(180f, 146f, 180f, 14f, GREEN)
                temple(318f, 56f); coconut(196f, 156f, 40f, -5f)
            }
            "LA" -> { // Làng nổi Tân Lập: cầu gỗ giữa rừng tràm
                lake(140f)
                for (i in 0..5) {
                    val x = 190f + i * 32
                    box(x, 84f + (i % 2) * 10, 3f, 66f, land)
                    oval(x + 1, 86f + (i % 2) * 10, 17f, 26f, if (i % 2 == 0) GREEN else 0xFF3C7A48.toInt())
                }
                val wood = 0xFFA8763E.toInt()
                curve(wood, 6f, 180f, 154f, 260f, 136f, 362f, 162f)
                for (x in floatArrayOf(200f, 236f, 272f, 308f, 342f)) stroke(x, 148f, x, 164f, 2.4f, wood)
                person(262f, 146f, .8f)
            }
            "DT" -> { // Đồng sen Tháp Mười
                hills(far, 180f, 360f, 138f, 126f, 6)
                lake(134f)
                for ((x, y, k) in listOf(Triple(204f, 146f, .8f), Triple(248f, 142f, .7f), Triple(300f, 146f, .8f), Triple(342f, 142f, .7f), Triple(224f, 164f, 1.3f), Triple(282f, 162f, 1.6f), Triple(334f, 166f, 1.2f))) lotus(x, y, k)
                boat(262f, 140f, 30f); person(262f, 135f, .8f); poly(0xFFE8D49A.toInt(), 253f, 118f, 262f, 111f, 271f, 118f)
            }
            "TG" -> { // Chùa Vĩnh Tràng
                val wall = 0xFFD9B66A.toInt()
                box(208f, 126f, 124f, 34f, wall)
                for (x in floatArrayOf(216f, 238f, 260f, 282f, 304f)) box(x, 138f, 14f, 22f, land, 7f)
                box(202f, 122f, 136f, 6f, land)
                for ((x, h) in listOf(232f to 24f, 270f to 36f, 308f to 24f)) {
                    box(x - 10, 122f - h, 20f, h, wall); roof(x, 122f - h + 2, 24f, 13f, 0xFF9E4B33.toInt())
                    box(x - 3, 122f - h + 8, 6f, 9f, light, 3f)
                }
                coconut(190f, 160f, 58f, -6f); tree(348f, 160f, 12f, GREEN, 0)
            }
            "VL" -> { // Cầu Mỹ Thuận
                cableBridge(0xFFE6E2D8.toInt()); boat(270f, 166f, 30f)
            }
            "BT" -> { // Rừng dừa
                lake(148f)
                coconut(200f, 152f, 68f, 6f); coconut(232f, 150f, 50f, -8f); coconut(300f, 150f, 56f, 8f)
                coconut(340f, 152f, 76f, -10f); coconut(322f, 154f, 36f, 4f)
                boat(266f, 162f, 42f); person(260f, 156f, .7f); poly(0xFFE8D49A.toInt(), 252f, 139f, 260f, 133f, 268f, 139f)
            }
            "TV" -> { // Chùa Khmer và ao Bà Om
                val gold = 0xFFD9A441.toInt()
                box(234f, 118f, 72f, 26f, land); box(228f, 144f, 84f, 6f, land)
                windows(124f, 20f, 246f, 267f, 288f)
                poly(gold, 224f, 120f, 270f, 92f, 316f, 120f); poly(land, 238f, 111f, 270f, 92f, 302f, 111f)
                poly(gold, 244f, 100f, 270f, 76f, 296f, 100f); poly(gold, 265f, 80f, 270f, 48f, 275f, 80f)
                tree(198f, 150f, 18f, GREEN, 0); tree(342f, 150f, 18f, GREEN, 0)
                lake(150f); lotus(230f, 164f, .7f); lotus(316f, 166f, .7f)
            }
            "CT" -> { // Chợ nổi Cái Răng
                coconut(192f, 146f, 46f, -4f); coconut(346f, 146f, 52f, -8f)
                lake(140f)
                for ((x, y, w) in listOf(Triple(216f, 152f, 40f), Triple(314f, 150f, 44f), Triple(264f, 166f, 56f))) {
                    boat(x, y, w)
                    box(x - w / 4, y - 14, w / 3, 8f, far, 2f)
                    stroke(x + w / 4, y - 6, x + w / 4, y - 30, 1.4f, land)
                    dot(x + w / 4, y - 32, 4f, 0xFFF08A1D.toInt())
                    for (i in 0..2) dot(x - 2 + i * 6, y - 8, 3f, intArrayOf(LEAF, YELLOW, RED)[i])
                }
            }
            "ST" -> { // Chùa Dơi
                val gold = 0xFFD9A441.toInt()
                box(232f, 126f, 76f, 34f, land); windows(136f, 24f, 244f, 267f, 290f)
                poly(gold, 222f, 128f, 270f, 100f, 318f, 128f); poly(gold, 240f, 110f, 270f, 82f, 300f, 110f); poly(gold, 266f, 86f, 270f, 62f, 274f, 86f)
                tree(198f, 160f, 17f, GREEN, 0); tree(344f, 160f, 17f, GREEN, 0)
                for ((x, y) in listOf(206f to 76f, 232f to 56f, 312f to 60f, 340f to 84f, 320f to 98f)) {
                    curve(land, 2.4f, x - 11, y - 1, x - 5, y - 8, x, y)
                    curve(land, 2.4f, x, y, x + 5, y - 8, x + 11, y - 1)
                    dot(x, y, 2.4f, land)
                }
            }
            "HGI" -> { // Ruộng khóm Cầu Đúc
                hills(far, 180f, 360f, 138f, 122f, 6)
                box(180f, 134f, 180f, 26f, 0xFF8A6A3E.toInt())
                coconut(346f, 136f, 58f, -10f); house(214f, 28f, 16f, base = 136f)
                for ((x, y) in listOf(244f to 136f, 288f to 134f, 326f to 140f, 206f to 156f, 260f to 158f, 310f to 158f)) {
                    for (dx in floatArrayOf(-12f, -6f, 6f, 12f)) curve(GREEN, 2.6f, x, y, x + dx * .5f, y - 14, x + dx, y - 9)
                    oval(x, y - 12, 6f, 9f, 0xFFF2A11D.toInt())
                    poly(LEAF, x - 4, y - 19, x - 1, y - 27, x, y - 21, x + 3, y - 28, x + 4, y - 19)
                }
            }
            "AG" -> { // Rừng tràm Trà Sư
                hills(far, 180f, 360f, 128f, 92f, 2)
                lake(134f)
                for (x in floatArrayOf(188f, 210f, 322f, 346f)) { box(x, 78f, 4f, 68f, land); oval(x + 2, 82f, 17f, 30f, GREEN) }
                val r = Random(3)
                repeat(60) { dot(184f + r.nextFloat() * 172f, 138f + r.nextFloat() * 32f, 2.6f, if (it % 2 == 0) LEAF else 0xFF9DCE5A.toInt()) }
                boat(268f, 156f, 44f); person(258f, 150f, .7f); person(278f, 150f, .8f); poly(0xFFE8D49A.toInt(), 270f, 132f, 278f, 126f, 286f, 132f)
                for ((x, y) in listOf(248f to 74f, 268f to 62f, 292f to 80f)) { curve(WHITE, 2f, x - 8, y, x - 3, y - 6, x, y); curve(WHITE, 2f, x, y, x + 3, y - 6, x + 8, y) }
            }
            "KG" -> { // Hòn Phụ Tử
                lake(142f)
                val rock = land
                poly(rock, 238f, 152f, 246f, 108f, 240f, 88f, 252f, 66f, 268f, 70f, 272f, 92f, 264f, 112f, 270f, 152f)
                poly(rock, 282f, 152f, 288f, 124f, 284f, 106f, 294f, 96f, 306f, 102f, 308f, 120f, 302f, 134f, 310f, 152f)
                dot(254f, 68f, 8f, GREEN); dot(264f, 72f, 7f, GREEN); dot(297f, 98f, 7f, GREEN)
                boat(204f, 162f, 30f, 0xFFF4F1E8.toInt()); coconut(346f, 154f, 56f, -10f)
            }
            "CM" -> { // Mũi Cà Mau: biểu tượng con tàu
                lake(146f)
                box(226f, 142f, 96f, 8f, land)
                val white = 0xFFF4F1E8.toInt()
                poly(white, 236f, 142f, 312f, 142f, 326f, 124f, 244f, 128f)
                poly(white, 262f, 126f, 272f, 68f, 278f, 126f)
                poly(RED, 276f, 72f, 312f, 112f, 278f, 122f)
                star(289f, 104f, 6f, YELLOW)
                for (x in floatArrayOf(188f, 204f, 340f, 354f)) { dot(x, 134f, 12f, GREEN); stroke(x, 144f, x - 6, 158f, 2f, land); stroke(x, 144f, x + 6, 158f, 2f, land) }
            }
            "BL" -> { // Cánh đồng quạt gió
                lake(146f)
                for ((x, h) in listOf(212f to 68f, 270f to 92f, 330f to 76f)) {
                    val top = 150f - h
                    poly(0xFFF4F1E8.toInt(), x - 3.5f, 150f, x - 1.2f, top, x + 1.2f, top, x + 3.5f, 150f)
                    for (i in 0..2) {
                        val a = -Math.PI / 2 + i * 2 * Math.PI / 3 + 0.3
                        stroke(x, top, x + cos(a).toFloat() * h * .42f, top + sin(a).toFloat() * h * .42f, 3f, 0xFFF4F1E8.toInt())
                    }
                    dot(x, top, 3.5f, RED)
                    box(x - 9, 148f, 18f, 5f, land)
                }
            }
            else -> village()
        }
    }

    // ================= Đồi chè và ruộng bậc thang =================
    /** Ban đêm pha màu về xanh đen để cảnh không chói trên nền trời tối. */
    private fun shade(c: Int, night: Boolean): Int {
        if (!night) return c
        fun mix(shift: Int, to: Int) = (((c ushr shift) and 255) * 62 + to * 38) / 100
        return (0xFF shl 24) or (mix(16, 16) shl 16) or (mix(8, 14) shl 8) or mix(0, 48)
    }

    /** Gò đồi tròn từ [x1] đến [x2], đỉnh cao khoảng [top]. */
    private fun mound(x1: Float, x2: Float, top: Float): Path {
        val w = x2 - x1
        val ctrl = 160f - (160f - top) * 1.33f
        return Path().apply { moveTo(x1, 160f); cubicTo(x1 + w * .22f, ctrl, x1 + w * .72f, ctrl, x2, 160f); close() }
    }

    /** Một đồi chè: các luống bụi tròn chạy vòng theo sườn đồi. */
    private fun teaMound(x1: Float, x2: Float, top: Float, night: Boolean) {
        val hill = mound(x1, x2, top)
        fill.color = shade(0xFF2F6E3F.toInt(), night); cv.drawPath(hill, fill)
        cv.save(); cv.clipPath(hill)
        val mid = (x1 + x2) / 2
        val half = (x2 - x1) / 2
        var y = top + 5
        var row = 0
        while (y < 166f) {
            var x = x1 + (row % 2) * 3.5f
            while (x < x2) {
                val t = (x - mid) / half
                val yy = y + t * t * 20f
                dot(x, yy, 4.3f, shade(if (row % 2 == 0) 0xFF5FA84A.toInt() else 0xFF86C25A.toInt(), night))
                dot(x - 1.2f, yy - 1.5f, 1.5f, shade(0xFFC2E58A.toInt(), night))
                x += 7f
            }
            y += 10f; row++
        }
        cv.restore()
    }

    /** Người đội nón lá, đeo gùi. */
    private fun picker(x: Float, base: Float, k: Float, shirt: Int, night: Boolean) {
        oval(x - 6 * k, base - 9 * k, 4.5f * k, 6 * k, shade(0xFF9A6A35.toInt(), night))
        poly(shade(shirt, night), x - 6 * k, base, x - 3 * k, base - 15 * k, x + 4 * k, base - 15 * k, x + 6 * k, base)
        dot(x, base - 17 * k, 3.4f * k, shade(0xFFF1C7A0.toInt(), night))
        poly(shade(0xFFF3DFA4.toInt(), night), x - 10 * k, base - 17 * k, x, base - 26 * k, x + 10 * k, base - 17 * k)
    }

    /** Cây cọ trung du. */
    private fun fanPalm(x: Float, base: Float, h: Float, night: Boolean) {
        stroke(x, base, x, base - h, 2.6f, shade(0xFF6B4A2E.toInt(), night))
        for (i in 0 until 9) {
            val a = -Math.PI + i * Math.PI / 8
            val ex = x + cos(a).toFloat() * 15
            val ey = base - h + sin(a).toFloat() * 13 + 3
            stroke(x, base - h, ex, ey, 2.6f, shade(if (i % 2 == 0) 0xFF3C8A4A.toInt() else 0xFF5FA84A.toInt(), night))
        }
    }

    private fun teaHills(night: Boolean) {
        hills(far, 178f, 360f, 138f, 86f, 3)
        fanPalm(222f, 122f, 34f, night); fanPalm(236f, 126f, 24f, night)
        teaMound(262f, 392f, 92f, night)
        teaMound(172f, 300f, 106f, night)
        teaMound(228f, 368f, 130f, night)
        picker(262f, 146f, 1f, 0xFFD8402F.toInt(), night)
        picker(318f, 150f, 1.1f, 0xFF3E7CB8.toInt(), night)
        picker(214f, 140f, .8f, 0xFF8A4FA0.toInt(), night)
    }

    /** Một quả đồi phủ ruộng bậc thang: mỗi bậc một dải cong, mép bờ sáng và bóng đổ phía dưới. */
    private fun terraceMound(x1: Float, x2: Float, top: Float, phase: Float, night: Boolean) {
        val hill = mound(x1, x2, top)
        val tones = intArrayOf(0xFFF4CB4A.toInt(), 0xFFD9A52F.toInt(), 0xFFEBC043.toInt(), 0xFFB9BC4E.toInt())
        fill.color = shade(tones[0], night); cv.drawPath(hill, fill)
        cv.save(); cv.clipPath(hill)
        var y = top + 6
        var i = 0
        while (y < 162f) {
            val w = x2 - x1
            fun edge(dy: Float) = Path().apply {
                moveTo(x1 - 10, y + 9 + dy)
                cubicTo(x1 + w * .25f, y - 8 + phase + dy, x1 + w * .45f, y + 9 - phase + dy, x1 + w * .65f, y + dy)
                cubicTo(x1 + w * .8f, y - 7 + dy, x1 + w * .9f, y + 6 + dy, x2 + 10, y - 2 + dy)
            }
            val band = edge(0f).apply { lineTo(x2 + 10, 185f); lineTo(x1 - 10, 185f); close() }
            fill.color = shade(tones[(i + 1) % tones.size], night); cv.drawPath(band, fill)
            line.strokeWidth = 2.6f; line.color = shade(0xFF8A6A24.toInt(), night); cv.drawPath(edge(1.6f), line)
            line.strokeWidth = 1.3f; line.color = shade(0xFFFFF0B8.toInt(), night); cv.drawPath(edge(0f), line)
            y += 8.5f; i++
        }
        cv.restore()
    }

    private fun terraces(night: Boolean) {
        hills(far, 178f, 360f, 116f, 58f, 2)
        hills(shade(0xFF3F7A58.toInt(), night), 190f, 360f, 138f, 84f, 3)
        terraceMound(232f, 390f, 90f, 4f, night)
        terraceMound(170f, 306f, 114f, -5f, night)
        // Nhà sàn trên lưng đồi
        for (x in floatArrayOf(306f, 318f, 330f)) box(x, 98f, 2.5f, 10f, land)
        box(302f, 88f, 34f, 12f, shade(0xFF7A4E2E.toInt(), night))
        poly(shade(0xFF5A3524.toInt(), night), 295f, 90f, 308f, 74f, 330f, 74f, 343f, 90f)
        box(315f, 91f, 7f, 9f, light, 2f)
        // Người gặt và đụn lúa
        picker(262f, 150f, .95f, 0xFFD8402F.toInt(), night)
        picker(330f, 146f, .85f, 0xFF3E7CB8.toInt(), night)
        for (x in floatArrayOf(232f, 244f, 300f)) {
            poly(shade(0xFFC98F1F.toInt(), night), x - 7, 160f, x, 144f, x + 7, 160f)
            stroke(x - 4, 153f, x + 4, 153f, 1.4f, shade(0xFF8A5A14.toInt(), night))
        }
    }

    /** Cảnh dự phòng (ngoài Việt Nam / chưa rõ tỉnh): làng quê dựng cây nêu. */
    private fun village() {
        hills(far, 180f, 360f, 142f, 112f, 3)
        house(232f, 46f, 22f, 0xFF9E4B33.toInt()); house(288f, 34f, 18f)
        curve(GREEN, 4.5f, 332f, 160f, 336f, 70f, 318f, 46f); curve(GREEN, 4.5f, 318f, 46f, 306f, 34f, 292f, 42f)
        oval(326f, 62f, 17f, 4.5f, GOLD)
        stroke(312f, 63f, 312f, 78f, 1f, GOLD); oval(312f, 85f, 6f, 8f, RED)
        poly(RED, 336f, 66f, 348f, 66f, 348f, 106f, 342f, 99f, 336f, 106f)
        for ((x, y) in listOf(286f to 38f, 290f to 50f, 298f to 30f)) oval(x, y, 9f, 3.5f, LEAF)
        tree(194f, 160f, 14f, GREEN, PINK)
    }
}
