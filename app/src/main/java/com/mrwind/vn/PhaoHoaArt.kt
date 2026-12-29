package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tranh nền widget "Pháo hoa" (4x2): hệ tọa độ 360 x 180, xuất bitmap gấp đôi.
 * Các lớp: trời theo buổi -> mặt trời / sao, trăng -> mây -> pháo hoa (đêm Giao thừa đến mùng 10) -> cảnh tỉnh -> mưa / sương.
 * Nét vẽ 63 cảnh + làng quê nằm trong res/raw/phao_hoa_canh.txt:
 *   @ID            bắt đầu một cảnh (LQ = làng quê)
 *   d| / n|        chỉ vẽ ban ngày / chỉ vẽ khi lên đèn (hoàng hôn, tối)
 *   R/E/P|màu|độ mờ|tọa độ            chữ nhật, elip, đa giác
 *   D|màu|độ mờ|màu nét|bề rộng|đường  đường cong
 *   U|từ|số dòng|a b c d e f   vẽ lại các dòng trước đó của cảnh, biến đổi x' = ax+by+c, y' = dx+ey+f
 *   màu "-" = không tô; "~c1,a1,c2,a2,h|v" = chuyển màu; đuôi "!" = đèn, không bị tối đi
 */
internal object PhaoHoaArt {

    class Scene(
        val provinceId: String?,   // null = làng quê có cây nêu
        val period: Int,           // theo SkyTime: 0 sáng, 1 trưa, 2 hoàng hôn, 3 tối
        val wx: SkyWeather,
        val seed: Int,
        val hour: Int,             // giờ hiện tại, cho đồng hồ chợ Bến Thành
        val fireworks: Boolean   // đêm Giao thừa đến hết đêm mùng 10
    )

    private const val YELLOW = 0xFFFFD04A.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private lateinit var cv: Canvas
    private var tintScale = 1f   // công trình phía trước ít bị phủ tối hơn lớp núi

    // Màu phủ lên cảnh theo buổi: sáng, trưa, hoàng hôn, tối
    private val TINT = intArrayOf(0x7A6AA0, 0x000000, 0x3A1A4A, 0x141240)
    private val TINT_AMOUNT = floatArrayOf(0.12f, 0f, 0.34f, 0.56f)

    private val SKY_BOTTOM = intArrayOf(0xFFFFD2B0.toInt(), 0xFFD8F1FF.toInt(), 0xFFD9703F.toInt(), 0xFF33205E.toInt())

    // Phần nối thêm phía trên / dưới khung 360 x 180 (widget = 0)
    private var up = 0
    private var down = 0

    @Synchronized
    fun render(context: Context, s: Scene): Bitmap = draw(context, s, 0, 0, 2f, true)

    /**
     * Tranh cho thẻ màn hình khóa: cảnh nằm giữa, trời nối lên trên, phía dưới soi bóng.
     * Không bo góc (thẻ tự cắt).
     */
    @Synchronized
    fun renderCard(context: Context, s: Scene, width: Float, height: Float): Bitmap {
        val scale = width / 360f
        val extra = kotlin.math.ceil(height / scale - 180f).toInt().coerceAtLeast(0)
        val below = (extra / 2).coerceAtMost(180)
        return draw(context, s, extra - below, below, scale, false)
    }

    private fun draw(context: Context, s: Scene, above: Int, below: Int, scale: Float, rounded: Boolean): Bitmap {
        up = above
        down = below
        val bmp = Bitmap.createBitmap(
            kotlin.math.ceil(360 * scale).toInt(),
            kotlin.math.ceil((180 + up + down) * scale).toInt(),
            Bitmap.Config.ARGB_8888
        )
        cv = Canvas(bmp)
        cv.scale(scale, scale)
        cv.translate(0f, up.toFloat())
        if (rounded) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 24f, 24f, Path.Direction.CW) })
        val p = s.period.coerceIn(0, 3)

        sky(s)
        if (p == 3 && s.fireworks) fireworks(s)
        scene(context, s.provinceId ?: "LQ", p, s.hour)
        if (down > 0) reflect(bmp, scale)
        weather(s.wx)
        return bmp
    }

    /** Lật dải đáy của cảnh xuống phần nối thêm như mặt nước, rồi tối dần. */
    private fun reflect(bmp: Bitmap, scale: Float) {
        val top = ((up + 180 - down) * scale).toInt()
        val height = (down * scale).toInt().coerceIn(1, bmp.height - top)
        val strip = Bitmap.createBitmap(bmp, 0, top, bmp.width, height)
        cv.save()
        cv.translate(0f, 180f + down)
        cv.scale(1f, -1f)
        cv.drawBitmap(strip, null, RectF(0f, 0f, 360f, down.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        cv.restore()
        fill.color = WHITE
        fill.shader = LinearGradient(0f, 180f, 0f, 180f + down, 0x000A0C18, 0x990A0C18.toInt(), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 180f, 360f, 180f + down, fill)
        fill.shader = null
    }

    // ================= Cảnh tỉnh =================
    private fun scene(context: Context, id: String, period: Int, hour: Int) {
        var inside = false
        var ground = false
        tintScale = 1f
        val done = ArrayList<String>()   // các dòng đã đọc của cảnh, để dòng U dùng lại
        context.resources.openRawResource(R.raw.phao_hoa_canh).bufferedReader().useLines { lines ->
            for (raw in lines) {
                if (raw.startsWith("@")) {
                    if (inside) break
                    inside = raw.substring(1) == id
                    continue
                }
                if (!inside || raw.isEmpty()) continue
                done.add(raw)
                var text = raw
                if (text.startsWith("d|")) { if (period >= 2) continue; text = text.substring(2) }
                else if (text.startsWith("n|")) { if (period < 2) continue; text = text.substring(2) }
                // Dải nước góc trái: tô nhạt cho hòa vào trời
                if (text.startsWith("D|#2f5d62|1|-|1|M 0 166")) { shore(period); continue }
                val f = text.split('|')
                if (f[0] == "U") {
                    val v = floats(f[3])
                    val m = Matrix().apply { setValues(floatArrayOf(v[0], v[1], v[2], v[3], v[4], v[5], 0f, 0f, 1f)) }
                    val from = f[1].toInt()
                    for (k in from until from + f[2].toInt()) {
                        shape(done[k].removePrefix("d|").removePrefix("n|").split('|'), period, m)
                    }
                    continue
                }
                if (!ground && !isMountain(f)) {
                    ground = true
                    // Sương giữa núi và cảnh, quầng đèn ấm khi lên đèn
                    glow(250f, 150f, 170f, 20f, WHITE, if (period < 3) 0.3f else 0.14f)
                    if (period >= 2) {
                        glow(270f, 128f, 105f, 70f, 0xFFFFC46B.toInt(), 0.42f)
                        tintScale = 0.55f
                    }
                }
                shape(f, period)
                // Ánh phản chiếu trên mặt nước
                if (f[1].startsWith("~#5aa79a")) glow(268f, 166f, 60f, 9f, 0xFFFFD98A.toInt(), if (period >= 2) 0.5f else 0.15f)
            }
        }
        if (id == "HCM") clockHands(period, hour)
        tintScale = 1f
    }

    /** Đồng hồ chợ Bến Thành: kim giờ theo giờ hiện tại, kim phút cố định ở số 12. */
    private fun clockHands(period: Int, hour: Int) {
        val ang = (hour % 12) * Math.PI / 6
        val x = 259f + 5.5f * sin(ang).toFloat()
        val y = 106f - 5.5f * cos(ang).toFloat()
        shape("D|-|1|#2f5d62|1.2|M 259 106 L 259 97.5".split('|'), period)
        shape("D|-|1|#2f5d62|2.2|M 259 106 L $x $y".split('|'), period)
    }

    private fun isMountain(f: List<String>) =
        f[0] == "D" && (f[2] == "0.35" || (f[1].startsWith("~") && f[5].contains(" C ") && f[5].endsWith("160 Z")))

    private fun shore(period: Int) {
        val path = Path()
        parse("M 0 168 Q 90 158 190 174 L 190 180 L 0 180 Z", path)
        fill.color = alpha(SKY_BOTTOM[period], 46)
        cv.drawPath(path, fill)
    }

    private fun glow(x: Float, y: Float, rx: Float, ry: Float, color: Int, strength: Float) {
        cv.save()
        cv.translate(x, y)
        cv.scale(1f, ry / rx)
        fill.color = WHITE
        fill.shader = RadialGradient(0f, 0f, rx, alpha(color, (strength * 255).toInt()), alpha(color, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(0f, 0f, rx, fill)
        fill.shader = null
        cv.restore()
    }

    private fun floats(s: String) = s.split(' ').map { it.toFloat() }.toFloatArray()

    private fun color(s: String, opacity: Float, period: Int): Int {
        val glow = s.endsWith("!")
        var c = s.substring(1, 7).toInt(16)
        if (!glow && TINT_AMOUNT[period] > 0f) {
            val t = TINT_AMOUNT[period] * tintScale
            fun mix(shift: Int): Int {
                val a = (c shr shift) and 255
                val b = (TINT[period] shr shift) and 255
                return (a + (b - a) * t).toInt()
            }
            c = (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }
        return alpha(c, (opacity * 255).toInt())
    }

    private fun shape(f: List<String>, period: Int, matrix: Matrix? = null) {
        val kind = f[0]
        val paint = f[1]
        val opacity = f[2].toFloat()
        val path = Path()
        when (kind) {
            "R" -> {
                val v = floats(f[3])
                path.addRoundRect(v[0], v[1], v[0] + v[2], v[1] + v[3], v[4], v[4], Path.Direction.CW)
            }
            "E" -> {
                val v = floats(f[3])
                path.addOval(v[0] - v[2], v[1] - v[3], v[0] + v[2], v[1] + v[3], Path.Direction.CW)
            }
            "P" -> {
                val v = floats(f[3])
                path.moveTo(v[0], v[1])
                var i = 2
                while (i + 1 < v.size) { path.lineTo(v[i], v[i + 1]); i += 2 }
                path.close()
            }
            "D" -> parse(f[5], path)
        }

        if (matrix != null) path.transform(matrix)

        if (paint != "-") {
            if (paint.startsWith("~")) {
                val g = paint.substring(1).split(',')
                val box = RectF()
                path.computeBounds(box, true)
                val across = g[4] == "h"
                fill.color = WHITE
                fill.shader = LinearGradient(
                    box.left, box.top,
                    if (across) box.right else box.left, if (across) box.top else box.bottom,
                    color(g[0], g[1].toFloat() * opacity, period), color(g[2], g[3].toFloat() * opacity, period),
                    Shader.TileMode.CLAMP
                )
            } else {
                fill.color = color(paint, opacity, period)
            }
            cv.drawPath(path, fill)
            fill.shader = null
        }
        if (kind == "D" && f[3] != "-") {
            line.color = color(f[3], opacity, period)
            line.strokeWidth = f[4].toFloat()
            cv.drawPath(path, line)
        }
    }

    /** Đọc đường vẽ: M, L, Q, C, Z và A (nửa vòng cung phía trên, cho cổng vòm). */
    private fun parse(d: String, path: Path) {
        val t = d.split(' ')
        var i = 0
        fun n() = t[++i].toFloat()
        while (i < t.size) {
            when (t[i]) {
                "M" -> path.moveTo(n(), n())
                "L" -> path.lineTo(n(), n())
                "Q" -> path.quadTo(n(), n(), n(), n())
                "C" -> path.cubicTo(n(), n(), n(), n(), n(), n())
                "A" -> path.arcTo(RectF(n(), n(), n(), n()), 180f, 180f)
                "Z" -> path.close()
            }
            i++
        }
    }

    // ================= Trời =================
    private fun sky(s: Scene) {
        val top = intArrayOf(0xFF9DB6EA.toInt(), 0xFF5BB4F0.toInt(), 0xFF432463.toInt(), 0xFF090720.toInt())[s.period.coerceIn(0, 3)]
        val bottom = SKY_BOTTOM[s.period.coerceIn(0, 3)]
        fill.shader = LinearGradient(0f, 0f, 0f, 180f, top, bottom, Shader.TileMode.CLAMP)
        cv.drawRect(0f, -up.toFloat(), 360f, 180f + down, fill)
        fill.shader = null
        if (s.wx.overcast >= 0.4f) box(0f, -up.toFloat(), 360f, 180f + up + down, alpha(0xFF8A93A6.toInt(), if (s.period >= 2) 70 else 90))

        if (s.wx.overcast < 0.4f) {
            if (s.period == 3) {
                val r = Random(11)
                repeat(36) { dot(4f + r.nextFloat() * 352f, 4f + r.nextFloat() * 118f, 0.5f + r.nextFloat() * 0.8f, 0xCCFFF3C9.toInt()) }
                // Phần trời nối thêm cũng có sao
                repeat(up / 3) { dot(4f + r.nextFloat() * 352f, -r.nextFloat() * up, 0.5f + r.nextFloat() * 0.8f, 0xCCFFF3C9.toInt()) }
                // Đêm thường có trăng; đêm pháo hoa nhường trời cho pháo
                if (!s.fireworks) {
                    glow(178f, 30f, 30f, 30f, 0xFFFFF3C9.toInt(), 0.45f)
                    dot(178f, 30f, 12f, 0xFFFFF3C9.toInt())
                    dot(174f, 27f, 2.5f, 0xFFE8D9A8.toInt())
                    dot(182f, 34f, 1.8f, 0xFFE8D9A8.toInt())
                }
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
        burst(270f + r.nextInt(-6, 7), 48f + r.nextInt(-4, 5), 42f, colors[0], 28, dim)
        willow(330f + r.nextInt(-4, 5), 62f + r.nextInt(-5, 6), 27f, colors[1], dim)
        ring(205f + r.nextInt(-6, 7), 44f + r.nextInt(-4, 5), 25f, colors[2], dim)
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

    /** Pháo kiểu liễu rủ. */
    private fun willow(x: Float, y: Float, radius: Float, color: Int, a: Int) {
        glow(x, y, radius * 1.3f, radius * 1.3f, color, a * 0.4f / 255f)
        for (i in 0 until 16) {
            val ang = i * 2.0 * Math.PI / 16
            val ex = x + cos(ang).toFloat() * radius
            val rise = sin(ang).toFloat() * radius
            val ey = y + rise + radius * 0.6f
            curve(alpha(color, a), 1.1f, x, y, ex, y + rise - radius * 0.2f, ex, ey)
            dot(ex, ey, 1.3f, alpha(0xFFFFF4D6.toInt(), a))
        }
        dot(x, y, 2.4f, alpha(WHITE, a))
    }

    /** Pháo kiểu hai vòng chấm. */
    private fun ring(x: Float, y: Float, radius: Float, color: Int, a: Int) {
        glow(x, y, radius * 1.3f, radius * 1.3f, color, a * 0.4f / 255f)
        for (i in 0 until 24) {
            val ang = i * 2.0 * Math.PI / 24
            val k = if (i % 2 == 0) 1f else 0.6f
            dot(x + cos(ang).toFloat() * radius * k, y + sin(ang).toFloat() * radius * k, 1.8f, alpha(color, a))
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
        val tall = 180f + up + down
        repeat((drops * tall / 180f).toInt()) {
            val x = r.nextFloat() * 370f; val y = r.nextFloat() * (tall - 10f) - up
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
}
