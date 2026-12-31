package com.mrwind.vn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import java.util.Calendar
import kotlin.random.Random

/** Tranh nền widget "Cây nêu" (4x3), hệ tọa độ 340 x 260, xuất bitmap gấp đôi. */
internal object CayNeuArt {

    enum class Pole { GROUND, UP, LOWERING }

    class Scene(
        val pole: Pole,
        val mai: Boolean,
        val bloom: BooleanArray,   // true = bông đang nở, false = còn là nụ
        val petals: Boolean,       // cánh hoa rơi dưới đất
        val fireworks: Boolean,
        val lion: Boolean,         // có đoàn múa lân
        val wx: SkyWeather,
        val period: Int,           // theo SkyTime: 0 sáng, 1 trưa, 2 hoàng hôn, 3 tối
        val lampsOn: Boolean,
        val sunProgress: Float,    // 0 = vừa mọc, 1 = lặn
        val lunarDay: Int = 15,
        val moonProgress: Float = 0.5f,   // 0 = chập tối, 1 = rạng sáng
        val seed: Int,
        val glass: Boolean = false, // nền kính: không vẽ trời, đồi, nhà, mưa
        val wind: Float = 0f,          // độ nghiêng do gió (0..17 độ)
        val couplets: Boolean = false, // câu đối đỏ: 23 tháng Chạp đến mùng 10
        val tray: Boolean = false,     // mâm cúng ông Táo + cá chép: 23 tháng Chạp
        val pot: Boolean = false,      // nồi bánh chưng: 28 đến 30 Tết
        val urn: Boolean = false,      // lò hóa vàng: mùng 3
        val bigFireworks: Boolean = false, // đêm giao thừa
        val hedge: Boolean = false,    // lũy tre xa sau nhà (ngày thường)
        val fireflies: Boolean = false
    )

    const val FLOWERS = 16
    private val FLOWER_XY = floatArrayOf(
        310f, 186f, 325f, 164f, 334f, 141f, 307f, 151f, 297f, 130f, 318f, 119f, 331f, 196f, 298f, 205f,
        315f, 137f, 335f, 178f, 302f, 170f, 322f, 209f, 296f, 188f, 329f, 109f, 309f, 107f, 318f, 152f
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    @Synchronized
    fun render(s: Scene, rounded: Boolean = true): Bitmap {
        val bmp = Bitmap.createBitmap(680, 520, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(2f, 2f)
        if (rounded) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 340f, 260f, 26f, 26f, Path.Direction.CW) })
        if (!s.glass) sky(cv, s)
        if (s.fireworks) fireworks(cv, s.seed)
        if (s.bigFireworks) bigFireworks(cv)
        if (!s.glass) land(cv, s)
        branch(cv, s)
        if (s.pole == Pole.GROUND) stalks(cv) else pole(cv, s)
        if (!s.glass) moon(cv, s) // vẽ sau cây nêu để trăng không bị lá che
        if (s.tray) { art(cv, TRAY, 228f, 232f); carp(cv, 207f, 187f, 0.85f); carp(cv, 197f, 162f, 0.7f); carp(cv, 206f, 138f, 0.56f) }
        if (s.pot) art(cv, POT, 219f, 234f)
        if (s.urn) art(cv, URN, 214f, 236f)
        if (s.fireflies) fireflies(cv, s.seed)
        // Có bày đồ bên trái thì lân đứng nép sang phải cho khỏi che
        if (s.lion) lionDance(cv, s.seed, s.pot || s.urn || s.tray)
        if (!s.glass) weather(cv, s.wx)
        return bmp
    }

    // ---------- Trời ----------
    private fun sky(cv: Canvas, s: Scene) {
        val dull = s.wx.overcast >= 0.45f
        val (top, bottom) = when (s.period) {
            0 -> if (dull) 0xFF6E4652 to 0xFFA8706A else 0xFFB02A2C to 0xFFEE8246
            1 -> if (dull) 0xFF774450 to 0xFF9E5C60 else 0xFFB3241D to 0xFFD9502C
            2 -> if (dull) 0xFF46314A to 0xFF8A5258 else 0xFF52265C to 0xFFD9603A
            else -> if (dull) 0xFF1B2236 to 0xFF333C52 else 0xFF10203F to 0xFF21396A
        }
        fill.color = -0x1 // độ đục của màu trước đó làm mờ cả dải chuyển màu
        fill.shader = LinearGradient(0f, 0f, 0f, 260f, top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 340f, 260f, fill)
        fill.shader = null

        val clear = !dull
        if (s.period == 3) {
            if (clear) {
                val rnd = Random(7)
                repeat(34) { dot(cv, rnd.nextFloat() * 340f, rnd.nextFloat() * 190f, 0.5f + rnd.nextFloat(), 0xCCFFF3DC.toInt()) }
            }
        } else if (s.wx.overcast < 0.6f) {
            // Mặt trời đi theo cung từ lúc mọc đến lúc lặn
            val p = s.sunProgress.coerceIn(0f, 1f)
            val x = 170f + 140f * p
            val y = 150f - 118f * kotlin.math.sin(p * Math.PI).toFloat()
            val c = if (s.period == 2) 0xFFFF9A3C.toInt() else 0xFFFFD76A.toInt()
            dot(cv, x, y, 30f, (c and 0x00FFFFFF) or 0x2A000000)
            dot(cv, x, y, 20f, (c and 0x00FFFFFF) or 0x55000000)
            dot(cv, x, y, 13f, c)
        }
        if (s.wx != SkyWeather.CLEAR) {
            val c = if (s.period == 3 || dull) 0x30FFFFFF else 0x55FFF3DC
            cloud(cv, 205f, 62f, 1f, c)
            cloud(cv, 318f, 40f, 0.7f, c)
            if (dull) { cloud(cv, 40f, 12f, 1.2f, c); cloud(cv, 150f, 8f, 0.9f, c) }
        }
    }

    /** Trăng đi một cung thấp sát mép trên, chỗ thoáng nhất của tranh. */
    private fun moon(cv: Canvas, s: Scene) {
        if (s.period != 3 || s.wx.overcast >= 0.6f) return
        val t = s.moonProgress.coerceIn(0f, 1f)
        val x = 196f + 132f * t
        val y = 34f - 18f * kotlin.math.sin(t * Math.PI).toFloat()
        dot(cv, x, y, 21f, 0x22FFE3A1)
        MoonPainter.draw(cv, x, y, 12f, s.lunarDay, 0xFFFFE3A1.toInt())
    }

    private fun bigFireworks(cv: Canvas) {
        burst(cv, 215f, 100f, 44f, 0xFFFFD76A.toInt())
        burst(cv, 282f, 150f, 34f, 0xFFFF8FB0.toInt())
        burst(cv, 170f, 135f, 28f, 0xFF8FE3FF.toInt())
    }

    private fun burst(cv: Canvas, x: Float, y: Float, r: Float, c: Int) {
        dot(cv, x, y, r, (c and 0x00FFFFFF) or 0x18000000)
        for (k in 0 until 14) {
            val a = Math.PI * 2 * k / 14
            val dx = Math.cos(a).toFloat()
            val dy = Math.sin(a).toFloat()
            stroke(cv, x + dx * r * .35f, y + dy * r * .35f, x + dx * r * .85f, y + dy * r * .85f, 1.4f, c)
            dot(cv, x + dx * r * 1.1f, y + dy * r * 1.1f, 1.2f, c)
        }
    }

    private fun cloud(cv: Canvas, x: Float, y: Float, k: Float, color: Int) {
        CloudArt.draw(cv, x + 9f * k, y, 1f * k, color)
    }

    private fun fireworks(cv: Canvas, seed: Int) {
        val rnd = Random(seed)
        val colors = intArrayOf(0xFFFFD76A.toInt(), 0xFFFF8FB0.toInt(), 0xFF8FE3FF.toInt(), 0xFFB6F58A.toInt())
        val spots = floatArrayOf(186f, 70f, 312f, 66f, 160f, 30f, 318f, 20f, 196f, 160f)
        for (i in 0 until 5) {
            val x = spots[i * 2] + rnd.nextInt(-6, 7)
            val y = spots[i * 2 + 1] + rnd.nextInt(-6, 7)
            val r = 14f + rnd.nextInt(10)
            val c = colors[rnd.nextInt(colors.size)]
            burst(cv, x, y, r, c)
        }
    }

    // ---------- Đồi, nhà, sân ----------
    private fun land(cv: Canvas, s: Scene) {
        fill.color = 0x1F000000
        cv.drawPath(Path().apply {
            moveTo(0f, 214f); quadTo(60f, 176f, 130f, 208f); quadTo(215f, 170f, 285f, 207f)
            quadTo(315f, 190f, 340f, 200f); lineTo(340f, 260f); lineTo(0f, 260f); close()
        }, fill)

        if (s.hedge) hedge(cv)

        // Nhà mái ngói cong
        fill.color = 0x66200C0C
        cv.drawRect(203f, 218f, 259f, 242f, fill)
        cv.drawPath(Path().apply {
            moveTo(188f, 220f); quadTo(204f, 214f, 210f, 202f); lineTo(252f, 202f)
            quadTo(258f, 214f, 274f, 220f); close()
        }, fill)
        stroke(cv, 208f, 201f, 254f, 201f, 2.5f, 0x88200C0C.toInt())
        val window = if (s.lampsOn) 0xFFFFC65C.toInt() else 0x55200C0C
        fill.color = window
        cv.drawRect(209f, 224f, 219f, 234f, fill)
        cv.drawRect(243f, 224f, 253f, 234f, fill)
        cv.drawRect(225f, 223f, 237f, 242f, fill)

        if (s.couplets) art(cv, COUPLETS, 0f, 0f)

        fill.color = 0x40000000
        cv.drawPath(Path().apply {
            moveTo(0f, 238f); quadTo(80f, 222f, 180f, 240f); quadTo(260f, 252f, 340f, 232f)
            lineTo(340f, 260f); lineTo(0f, 260f); close()
        }, fill)
    }

    // ---------- Lũy tre phía xa: thấp, nhạt màu, nằm sau nhà ----------
    private fun hedge(cv: Canvas) {
        val rnd = Random(21)
        val leaf = Path().apply { moveTo(0f, 0f); quadTo(5f, -2.6f, 12f, 0f); quadTo(5f, 1.6f, 0f, 0f) }
        var x = 164f
        while (x < 312f) {
            val base = 224f
            val top = base - 30f - rnd.nextFloat() * 24f
            val lean = rnd.nextFloat() * 18f - 9f
            line.color = 0xFF3A6A5C.toInt()
            line.strokeWidth = 1.3f
            cv.drawPath(Path().apply { moveTo(x, base); quadTo(x, (base + top) / 2, x + lean, top) }, line)
            for (i in 0 until 7) {
                val k = i / 7f
                cv.save()
                cv.translate(x + lean * (1f - k * .8f), top + k * 24f)
                cv.rotate((if (i % 2 == 0) 25f else 155f) + rnd.nextFloat() * 30f - 15f)
                fill.color = if (i % 3 == 0) 0xFF4F8068.toInt() else 0xFF3F705F.toInt()
                cv.drawPath(leaf, fill)
                cv.restore()
            }
            x += 11f + rnd.nextFloat() * 7f
        }
    }

    private fun fireflies(cv: Canvas, seed: Int) {
        val rnd = Random(seed)
        repeat(16) {
            val x = 196f + rnd.nextFloat() * 124f
            val y = 140f + rnd.nextFloat() * 90f
            dot(cv, x, y, 4.5f, 0x33E8FF7A)
            dot(cv, x, y, 1.5f, 0xFFF4FF9A.toInt())
        }
    }

    // ---------- Cành đào / mai ----------
    private fun branch(cv: Canvas, s: Scene) {
        val wood = 0xFF5A3416.toInt()
        fun limb(w: Float, vararg p: Float) =
            FlowerArt.limb(cv, p[0], p[1], p[2], p[3], p[4], p[5], w * 1.3f, w * .5f, wood)
        limb(5f, 346f, 226f, 312f, 205f, 318f, 160f)
        limb(3.5f, 318f, 162f, 322f, 130f, 309f, 107f)
        limb(3f, 320f, 190f, 300f, 184f, 297f, 130f)
        limb(2.5f, 319f, 165f, 336f, 156f, 334f, 141f)
        limb(2f, 330f, 214f, 306f, 222f, 298f, 205f)
        limb(2f, 316f, 137f, 326f, 120f, 329f, 109f)
        limb(2f, 321f, 180f, 334f, 186f, 336f, 196f)

        for (i in 0 until FLOWERS) {
            val x = FLOWER_XY[i * 2]
            val y = FLOWER_XY[i * 2 + 1]
            if (s.bloom[i]) FlowerArt.flower(cv, x, y, if (i % 3 == 0) 8.6f else 7f, s.mai, i * 23f)
            else FlowerArt.bud(cv, x, y, 3f, s.mai)
        }
        if (s.petals) {
            val rnd = Random(s.seed / 48)
            repeat(16) {
                val x = 288f + rnd.nextFloat() * 48f
                val y = 232f + rnd.nextFloat() * 22f
                fill.color = if (s.mai) 0xFFFFD23F.toInt() else 0xFFFF9DB5.toInt()
                cv.drawOval(x, y, x + 5f, y + 2.8f, fill)
            }
        }
    }

    // ---------- Tre dưới đất (chưa dựng / đã hạ nêu) ----------
    private fun stalks(cv: Canvas) {
        fun cane(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
            stroke(cv, x1, y1 + 2f, x2, y2 + 2f, w, 0xFF4F741F.toInt())
            stroke(cv, x1, y1, x2, y2, w - 1.5f, 0xFF86AE3C.toInt())
            stroke(cv, x1, y1 - w * .2f, x2, y2 - w * .2f, 1.2f, 0xFFD2E690.toInt())
            for (i in 1..4) {
                val x = x1 + (x2 - x1) * i / 5f
                val y = y1 + (y2 - y1) * i / 5f
                stroke(cv, x, y - w / 2, x, y + w / 2, 2f, 0xFF3F6418.toInt())
            }
        }
        cane(194f, 231f, 320f, 222f, 7f)
        cane(186f, 242f, 326f, 238f, 8f)
        cane(204f, 252f, 318f, 247f, 6f)
        leaves(cv, 320f, 222f, floatArrayOf(-55f, -20f, 15f, -90f), 0.75f)
        leaves(cv, 196f, 231f, floatArrayOf(-150f, -175f, -120f), 0.7f)
        stroke(cv, 262f, 222f, 258f, 252f, 3f, 0xFFD93B2B.toInt())   // dây lạt đỏ buộc bó tre
    }

    private fun leaves(cv: Canvas, x: Float, y: Float, angles: FloatArray, k: Float) {
        angles.forEachIndexed { i, a ->
            val p = Path().apply {
                moveTo(0f, 0f); quadTo(14f, -8f, 36f, 3f); quadTo(15f, 7f, 0f, 0f)
            }
            p.transform(Matrix().apply { setScale(k, k); postRotate(a); postTranslate(x, y) })
            fill.color = if (i % 2 == 0) 0xFFA9CC55.toInt() else 0xFF6FA233.toInt()
            cv.drawPath(p, fill)
        }
    }

    // ---------- Cây nêu ----------
    private fun pole(cv: Canvas, s: Scene) {
        val tilt = if (s.pole == Pole.LOWERING) -16f else 0f // ngả sang trái để ngọn không tràn khung
        // Ụ đất gốc nêu, viền gạch và cỏ
        art(cv, MOUND, 281f, 241f)

        cv.save()
        cv.rotate(tilt, 281f, 240f)
        // Thân tre: từng đốt thon dần, có khối sáng tối và mắt tre
        trunk(cv, 281f, 240f, 287f, 180f, 286f, 110f, 275f, 66f, 9.5f, 6f, 7)
        trunk(cv, 275f, 66f, 268f, 34f, 252f, 22f, 232f, 36f, 5.5f, 2.2f, 4)
        // Chùm lá ngọn hai lớp
        leaves(cv, 265f, 33f, floatArrayOf(-112f, -78f, -50f, -30f, -8f, 14f, 36f, 64f).map { it - s.wind * 1.4f }.toFloatArray(), 1.05f)
        leaves(cv, 267f, 31f, floatArrayOf(-92f, -62f, -20f, 4f, 48f).map { it - s.wind * 1.8f }.toFloatArray(), 0.72f)
        // Dải vải đỏ buộc gần ngọn, bay theo gió
        sway(cv, 273f, 56f, s.wind * 1.5f) { art(cv, RIBBON, 273f, 56f) }
        cv.restore()

        // Mùng 7 đã tháo đồ treo để hạ nêu
        if (s.pole == Pole.LOWERING) return

        hanging(cv, s.lampsOn, s.wind)
        // Cung tên vẽ vôi dưới gốc nêu
        art(cv, BOW, 196f, 251f)
    }

    /** Một đoạn thân tre theo đường cong Bézier, chia [n] đốt, bề rộng từ [w0] đến [w1]. */
    private fun trunk(
        cv: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float,
        w0: Float, w1: Float, n: Int
    ) {
        fun at(t: Float, a: Float, b: Float, c: Float, d: Float): Float {
            val u = 1f - t
            return u * u * u * a + 3f * u * u * t * b + 3f * u * t * t * c + t * t * t * d
        }
        val steps = n * 8
        for (layer in 0..2) {
            for (i in 0 until steps) {
                val t = i / steps.toFloat()
                val t2 = (i + 1) / steps.toFloat()
                val w = w0 + (w1 - w0) * t
                val shift = if (layer == 2) -w * .22f else 0f
                stroke(
                    cv, at(t, x0, x1, x2, x3) + shift, at(t, y0, y1, y2, y3), at(t2, x0, x1, x2, x3) + shift, at(t2, y0, y1, y2, y3),
                    if (layer == 0) w else if (layer == 1) w * .72f else w * .22f,
                    if (layer == 0) 0xFF4F7A22.toInt() else if (layer == 1) 0xFF86B23E.toInt() else 0xFFD2E890.toInt()
                )
            }
        }
        for (k in 1 until n) {
            val t = k / n.toFloat()
            val x = at(t, x0, x1, x2, x3)
            val y = at(t, y0, y1, y2, y3)
            val dx = at(t + .01f, x0, x1, x2, x3) - x
            val dy = at(t + .01f, y0, y1, y2, y3) - y
            val len = kotlin.math.hypot(dx, dy)
            val h = (w0 + (w1 - w0) * t) * .65f
            val nx = -dy / len * h
            val ny = dx / len * h
            stroke(cv, x - nx, y - ny, x + nx, y + ny, 2.2f, 0xFF3F6418.toInt())
            stroke(cv, x - nx, y - ny - 1.6f, x + nx, y + ny - 1.6f, 1f, 0xFFD2E890.toInt())
        }
    }

    /** Xoay quanh điểm treo (x, y) để đồ vật bay theo gió. */
    private fun sway(cv: Canvas, x: Float, y: Float, deg: Float, block: () -> Unit) {
        cv.save()
        cv.rotate(deg, x, y)
        block()
        cv.restore()
    }

    /** Đồ treo luôn rủ xuống từ ngọn nêu (232, 36). */
    private fun hanging(cv: Canvas, lampsOn: Boolean, wind: Float) {
        art(cv, HOOP, 0f, 0f)
        sway(cv, 209f, 63f, wind * .8f) { art(cv, CHIME, 0f, 0f) }
        sway(cv, 255f, 63f, wind) { art(cv, FISH, 0f, 0f) }
        sway(cv, 232f, 68f, wind * .6f) {
            sway(cv, 232f, 118f, wind * .7f) {
                cv.save()
                cv.scale(1f, .76f, 232f, 124f) // thu ngắn để không che đồ bày dưới gốc
                art(cv, BANNER, 0f, 0f)
                cv.restore()
            }
            art(cv, if (lampsOn) LANTERN_ON else LANTERN_OFF, 0f, 0f)
        }
    }

    // ---------- Đoàn múa lân: đổi chỗ đứng và hướng quay mỗi 30 phút ----------
    private fun lionDance(cv: Canvas, seed: Int, aside: Boolean) {
        val rnd = Random(seed * 7 + 11)
        cv.save()
        val x = floatArrayOf(244f, 252f, 262f, 270f)[rnd.nextInt(4)]
        cv.translate(if (aside) 278f else x, 254f)
        if (rnd.nextBoolean() && !aside) cv.scale(-1f, 1f)
        art(cv, LION, 0f, 0f)
        cv.restore()
    }

    private fun carp(cv: Canvas, x: Float, y: Float, k: Float) {
        cv.save()
        cv.translate(x, y)
        cv.scale(k, k)
        cv.rotate(-24f) // đang vượt lên trời
        art(cv, CARP, 0f, 0f)
        cv.restore()
    }

    /** Vẽ một hình khai báo bằng chữ: C = tròn, F = tô, S = nét. */
    private fun art(cv: Canvas, rows: String, x: Float, y: Float) {
        cv.save()
        cv.translate(x, y)
        for (row in rows.trim().lines()) {
            val t = row.trim().split(" ")
            val color = android.graphics.Color.parseColor(t[1])
            when (t[0]) {
                "C" -> dot(cv, t[2].toFloat(), t[3].toFloat(), t[4].toFloat(), color)
                "F" -> { fill.color = color; cv.drawPath(pathOf(t.drop(2)), fill) }
                else -> {
                    line.color = color
                    line.strokeWidth = t[2].toFloat()
                    cv.drawPath(pathOf(t.drop(3)), line)
                }
            }
        }
        cv.restore()
    }

    /** Đọc đường vẽ dạng SVG rút gọn, chỉ gồm M, L, Q, C, Z. */
    private fun pathOf(parts: List<String>): Path {
        val tokens = Regex("[MLQCZ]|-?[0-9.]+").findAll(parts.joinToString(" ")).map { it.value }.toList()
        val path = Path()
        var i = 0
        fun n() = tokens[i++].toFloat()
        while (i < tokens.size) {
            when (tokens[i++]) {
                "M" -> path.moveTo(n(), n())
                "L" -> path.lineTo(n(), n())
                "Q" -> path.quadTo(n(), n(), n(), n())
                "C" -> path.cubicTo(n(), n(), n(), n(), n(), n())
                "Z" -> path.close()
            }
        }
        return path
    }

    private val LION = """
C #33000000 -8 -2 7
C #33000000 6 -2 8
C #33000000 20 -2 8
C #33000000 50 -2 8
S #FFC93C 8 M-22 -14L-23 -5
S #FFC93C 8 M-8 -12L-7 -5
S #FFC93C 9 M6 -14L4 -5
S #FFC93C 9 M22 -14L24 -5
S #5A1008 6 M-25 -2L-22 -2
S #5A1008 6 M-7 -2L-4 -2
S #5A1008 6 M1 -2L5 -2
S #5A1008 6 M23 -2L27 -2
F #E8321F M-30 -16C-34 -38 -14 -42 2 -30L4 -10Q-14 -4 -30 -16Z
S #5A1008 1.4 M-30 -16C-34 -38 -14 -42 2 -30L4 -10Q-14 -4 -30 -16Z
S #FFC93C 2 M-27 -28Q-22 -21 -17 -28
S #FFC93C 2 M-19 -22Q-14 -15 -9 -22
S #FFC93C 2 M-17 -33Q-12 -26 -7 -33
C #FFF8E7 -28 -16 3.5
C #FFF8E7 -22 -12 3.5
C #FFF8E7 -16 -10 3.5
C #FFF8E7 -10 -9 3.5
C #FFF8E7 -31 -34 5
C #FFC93C -33 -39 3
C #FFC93C -12 -56 8
C #FF7A8A -12 -56 4
C #FFC93C 40 -56 8
C #FF7A8A 40 -56 4
F #FFC93C M9 -62Q8 -76 19 -77Q15 -70 20 -62Z
F #E8321F M-12 -38C-13 -58 0 -65 14 -65C28 -65 41 -58 40 -38C43 -20 31 -11 14 -11C-3 -11 -15 -20 -12 -38Z
S #5A1008 1.6 M-12 -38C-13 -58 0 -65 14 -65C28 -65 41 -58 40 -38C43 -20 31 -11 14 -11C-3 -11 -15 -20 -12 -38Z
C #FFF8E7 -10 -25 4.5
C #FFF8E7 -5 -17 5
C #FFF8E7 3 -12 5
C #FFF8E7 14 -10 5.5
C #FFF8E7 25 -12 5
C #FFF8E7 33 -17 5
C #FFF8E7 38 -25 4.5
C #FFC93C 14 -56 5
C #BDEBFF 14 -56 3
C #FFC93C 2 -41 11
C #FFC93C 26 -41 11
C #FFFFFF 2 -41 9
C #FFFFFF 26 -41 9
C #2A0A0A 3.5 -40 6.5
C #2A0A0A 24.5 -40 6.5
C #FFFFFF 5.5 -43 2.4
C #FFFFFF 26.5 -43 2.4
C #FFFFFF 1.5 -37 1.1
C #FFFFFF 22.5 -37 1.1
C #FFF8E7 -5 -52 3
C #FFF8E7 0 -54 3.6
C #FFF8E7 6 -52 3
C #FFF8E7 22 -52 3
C #FFF8E7 28 -54 3.6
C #FFF8E7 33 -52 3
C #FF9D9D -6 -28 3.5
C #FF9D9D 34 -28 3.5
F #FFC93C M10 -31Q14 -35 18 -31Q14 -27 10 -31Z
F #2A0A0A M4 -26Q14 -24 24 -26Q22 -15 14 -15Q6 -15 4 -26Z
F #FF7A8A M9 -18Q14 -23 19 -18Q14 -14 9 -18Z
F #FFFFFF M7 -25L11 -24.5L9 -21Z
F #FFFFFF M17 -24.5L21 -25L19 -21Z
S #5A1008 5 M46 -6L45 -2
S #5A1008 5 M54 -6L55 -2
C #2E8B62 50 -13 10
S #FFC93C 2 M42 -13Q50 -10 58 -13
C #FFD2B0 50 -30 11
S #5A1008 1.4 M43 -32Q45.5 -35 48 -32
S #5A1008 1.4 M52 -32Q54.5 -35 57 -32
F #C2342B M45 -27Q50 -19 55 -27Z
C #FF9D9D 42 -27 2.2
C #FF9D9D 58 -27 2.2
S #FFD2B0 4 M58 -16L62 -22
F #FFC93C M62 -22Q54 -32 62 -37Q71 -32 62 -22Z
""" 

    // ---------- Hình vẽ khai báo: C = tròn, F = tô, S = nét ----------
    // Câu đối đỏ hai bên cửa
    private val COUPLETS = """
F #D7261E M200 219L206 219L206 242L200 242Z
S #FFD76A 0.6 M200 219L206 219M200 242L206 242
F #FFD76A M201.5 222.0L204.5 222.0L204.5 225.5L201.5 225.5Z
F #FFD76A M201.5 228.5L204.5 228.5L204.5 232.0L201.5 232.0Z
F #FFD76A M201.5 235.0L204.5 235.0L204.5 238.5L201.5 238.5Z
F #D7261E M260 219L266 219L266 242L260 242Z
S #FFD76A 0.6 M260 219L266 219M260 242L266 242
F #FFD76A M261.5 222.0L264.5 222.0L264.5 225.5L261.5 225.5Z
F #FFD76A M261.5 228.5L264.5 228.5L264.5 232.0L261.5 232.0Z
F #FFD76A M261.5 235.0L264.5 235.0L264.5 238.5L261.5 238.5Z
F #D7261E M221 214L241 214L241 220L221 220Z
F #FFD76A M224 216L228 216L228 218L224 218Z
F #FFD76A M230 216L234 216L234 218L230 218Z
F #FFD76A M236 216L238 216L238 218L236 218Z
""" 
    // Mâm cúng ông Táo: mũ, hương, nến, xôi gấc, gà, ngũ quả
    private val TRAY = """
F #33000000 M-34 17C-34 13.0 34 13.0 34 17C34 21.0 -34 21.0 -34 17Z
S #5A1008 3 M-27 4Q-30 10 -28 17M27 4Q30 10 28 17
F #8A2A12 M-32 0L32 0L32 5L-32 5Z
F #C2342B M-28 4L28 4L28 10L-28 10Z
S #FFC93C 1 M-28 10L28 10M-22 10L-22 13M-11 10L-11 13M0 10L0 13M11 10L11 13M22 10L22 13
F #C2342B M-26 -22L-24 -32Q-21 -36 -18 -32L-16 -22Z
S #FFC93C 1.6 M-26 -23L-16 -23M-25 -28L-30 -30M-17 -28L-12 -30
C #FFC93C -21 -29 1.6
F #E8485A M-11 -23L-9 -36Q-5 -41 -1 -36L1 -23Z
S #FFC93C 1.6 M-11 -24L1 -24
C #FFC93C -5 -32 2
F #C2342B M4 -22L6 -32Q9 -36 12 -32L14 -22Z
S #FFC93C 1.6 M4 -23L14 -23M5 -28L0 -30M13 -28L18 -30
C #FFC93C 9 -29 1.6
S #C98A3A 0.8 M-7 -12L-9 -28M-5 -12L-5 -31M-3 -12L-1 -28
C #FF5A2A -9 -28 1.2
C #FF5A2A -5 -31 1.2
C #FF5A2A -1 -28 1.2
S #55FFFFFF 1.2 M-5 -34Q-10 -40 -5 -45Q0 -50 -4 -56
F #E8E2D2 M-11 -13L1 -13Q0 -5 -5 -5Q-10 -5 -11 -13Z
S #2F6DB0 1 M-10 -10L0 -10
F #D7261E M-31 -13L-28 -13L-28 0L-31 0Z
F #FFD23F M-29.5 -20Q-26.5 -15 -29.5 -13Q-32.5 -15 -29.5 -20Z
F #D7261E M28 -13L31 -13L31 0L28 0Z
F #FFD23F M29.5 -20Q32.5 -15 29.5 -13Q26.5 -15 29.5 -20Z
F #F4EFE0 M-28 -1C-28 -3.7 -10 -3.7 -10 -1C-10 1.7 -28 1.7 -28 -1Z
F #E8481E M-27 -2Q-26 -13 -19 -13Q-12 -13 -11 -2Z
C #FF8A3D -21 -9 1.3
C #FF8A3D -16 -6 1.3
F #F4EFE0 M-10 -1C-10 -3.7 12 -3.7 12 -1C12 1.7 -10 1.7 -10 -1Z
F #F2B844 M-8 -5C-8 -11.0 10 -11.0 10 -5C10 1.0 -8 1.0 -8 -5Z
F #F2B844 M6 -7Q7 -14 11 -14Q14 -12 10 -5Z
F #D7261E M9 -14Q11 -18 13 -13Z
F #E0701E M13 -12L17 -11L13 -10Z
C #2A0A0A 11 -12 0.8
S #C98A2A 1 M-4 -5Q0 -2 4 -5
F #F6D23C M12 -4Q17 -14 27 -12Q22 -9 18 -3Z
C #8DB945 24 -9 5.5
C #FF9B21 18 -4 4.2
C #FF9B21 27 -3 4
C #E8321F 22 -2 2.8
S #4F741F 1.2 M24 -14L27 -17
""" 
    // Cá chép đưa ông Táo
    private val CARP = """
F #2255C8FF M-17 3C-17 -7.6 21 -7.6 21 3C21 13.6 -17 13.6 -17 3Z
F #FFB03A M9 -1Q16 -14 23 -12Q18 -4 19 0Q18 5 23 11Q15 12 9 2Z
S #E8601E 0.8 M11 -1L20 -9M12 0L18 0M11 2L20 8
F #FFB03A M-4 -7Q2 -15 9 -5Z
F #FFB03A M-3 6Q2 14 6 5Z
F #FF6A1F M-16 0Q-10 -10 2 -8Q10 -5 12 0Q10 6 2 8Q-10 10 -16 0Z
F #FFD9A0 M-14 3Q-4 11 8 4Q-2 7 -14 3Z
S #FFD76A 0.9 M-4 -6Q-1 -4 -4 -1M0 -5Q3 -3 0 0M4 -4Q7 -2 4 1M-2 0Q1 2 -2 5M2 1Q5 3 2 6
S #C2340E 0.9 M-8 -7Q-4 0 -8 7
C #FFFFFF -11 -2 2.4
C #2A0A0A -11.5 -2 1.3
S #FFD76A 0.8 M-15 2Q-21 3 -22 8M-15 0Q-21 -2 -23 1
C #99BDEBFF -18 9 1.6
C #99BDEBFF -23 14 1.1
C #77BDEBFF 21 15 1.4
""" 
    // Nồi bánh chưng trên bếp củi
    private val POT = """
C #20FF9A1E 0 6 30
F #33000000 M-32 13C-32 7.7 32 7.7 32 13C32 18.3 -32 18.3 -32 13Z
S #4A2810 4.5 M-27 8L16 14M-18 15L26 7
S #7A4A20 2 M-26 7L15 13M-17 14L25 6
C #C98A4A -27 8 2
C #C98A4A 26 7 2
F #9A4A2E M-22 1L-13 1L-13 12L-22 12Z
F #9A4A2E M13 1L22 1L22 12L13 12Z
S #6B2E1C 0.8 M-22 6L-13 6M13 6L22 6
F #FF5A1E M-13 13Q-18 3 -9 -4Q-9 3 -4 4Q-5 -5 2 -9Q2 0 7 2Q11 -1 10 -5Q18 4 13 13Z
F #FF9A1E M-9 13Q-12 6 -6 1Q-4 6 0 6Q-1 1 4 -2Q5 5 9 7Q11 10 8 13Z
F #FFE35A M-5 13Q-5 8 0 5Q5 9 4 13Z
F #46545C M-19 -28L19 -28L18 -2Q0 5 -18 -2Z
F #66767F M-15 -26L-9 -26L-9 0L-14 -1Z
F #2F3A40 M11 -26L19 -28L18 -2L11 1Z
S #8A979E 1.2 M-19 -20Q0 -16 19 -20M-18 -9Q0 -5 18 -9
S #2F3A40 1.6 M-19 -23Q-25 -20 -19 -16M19 -23Q25 -20 19 -16
F #8A979E M-21 -28C-21 -32.7 21 -32.7 21 -28C21 -23.3 -21 -23.3 -21 -28Z
F #24302E M-17 -28C-17 -31.2 17 -31.2 17 -28C17 -24.8 -17 -24.8 -17 -28Z
F #4E8A3A M-13 -36L-3 -36L-3 -27L-13 -27Z
S #2F6128 0.8 M-13 -36L-3 -36L-3 -27
S #F2E2A0 0.9 M-10 -36L-10 -27M-6 -36L-6 -27M-13 -31.5L-3 -31.5
F #4E8A3A M-2 -38L8 -38L8 -29L-2 -29Z
S #2F6128 0.8 M-2 -38L8 -38L8 -29
S #F2E2A0 0.9 M1 -38L1 -29M5 -38L5 -29M-2 -33.5L8 -33.5
F #4E8A3A M9 -35L19 -35L19 -26L9 -26Z
S #2F6128 0.8 M9 -35L19 -35L19 -26
S #F2E2A0 0.9 M12 -35L12 -26M16 -35L16 -26M9 -30.5L19 -30.5
S #66FFFFFF 2.4 M-8 -42Q-15 -49 -8 -55Q-2 -61 -8 -68
S #4DFFFFFF 3 M6 -41Q13 -48 7 -55Q1 -62 9 -70
C #33FFFFFF -10 -66 4
C #2AFFFFFF 11 -72 5
C #FFD23F -20 -6 1
C #FF9A1E 21 -12 1.2
C #FFD23F -25 -14 0.8
""" 
    // Lò hóa vàng, cây mía, vàng mã
    private val URN = """
C #24FF9A1E 0 -16 34
F #33000000 M-28 2C-28 -2.7 32 -2.7 32 2C32 6.7 -28 6.7 -28 2Z
S #7A3E6A 2.6 M-21 1L-25 -48M-16 1L-18 -52
S #E8C4DA 0.8 M-24 -34L-22 -34M-23 -18L-21 -18M-19 -36L-16 -36M-18 -19L-15 -19
F #8DB945 M-25 -48Q-34 -58 -36 -46Q-31 -54 -25 -48Z
F #6FA233 M-18 -52Q-12 -66 -4 -60Q-13 -61 -18 -52Z
F #A9CC55 M-18 -52Q-24 -66 -31 -63Q-22 -61 -18 -52Z
F #FF5A1E M-13 -21Q-18 -33 -7 -42Q-8 -33 -3 -32Q-7 -46 4 -55Q2 -43 9 -38Q10 -42 13 -44Q18 -30 13 -21Z
F #FF9A1E M-9 -21Q-11 -30 -4 -35Q-3 -29 1 -30Q-1 -38 5 -43Q5 -34 9 -30Q12 -26 9 -21Z
F #FFE35A M-4 -21Q-5 -27 1 -31Q6 -26 5 -21Z
F #FFD76A M8 -54L18 -58L20 -50L11 -47Z
F #FF7A1E M8 -54L11 -47L14 -51Z
F #F4EFE0 M-12 -60L-5 -63L-3 -56L-10 -53Z
C #FFD23F -9 -48 1.1
C #FF9A1E 12 -66 1.2
C #FFD23F 2 -62 0.9
C #FF9A1E 21 -41 1
S #40FFFFFF 3 M0 -60Q-7 -68 0 -75Q7 -82 1 -90
S #3A1E14 3 M-12 -5L-15 1M12 -5L15 1M0 -3L0 1
F #8E4A32 M-17 -21L17 -21Q18 -3 0 -3Q-18 -3 -17 -21Z
F #A8603F M-13 -18Q-13 -8 -6 -5Q-10 -11 -9 -18Z
F #B8704A M-19 -21C-19 -25.0 19 -25.0 19 -21C19 -17.0 -19 -17.0 -19 -21Z
F #3A1E14 M-14 -21C-14 -23.4 14 -23.4 14 -21C14 -18.6 -14 -18.6 -14 -21Z
S #FFC93C 1 M-16 -15Q0 -11 16 -15
C #FFB03A -7 -9 1.7
C #FFD23F 0 -8 1.9
C #FFB03A 7 -9 1.7
F #E8A93A M20 -3.0L37 -3.0L37 0.0L20 0.0Z
F #D7261E M26 -3.0L30 -3.0L30 0.0L26 0.0Z
F #FFD76A M20 -6.4L37 -6.4L37 -3.4000000000000004L20 -3.4000000000000004Z
F #D7261E M26 -6.4L30 -6.4L30 -3.4000000000000004L26 -3.4000000000000004Z
F #E8E2D2 M20 -9.8L37 -9.8L37 -6.800000000000001L20 -6.800000000000001Z
F #D7261E M26 -9.8L30 -9.8L30 -6.800000000000001L26 -6.800000000000001Z
F #FFD76A M20 -13.2L37 -13.2L37 -10.2L20 -10.2Z
F #D7261E M26 -13.2L30 -13.2L30 -10.2L26 -10.2Z
F #FFC93C M11 -1Q18 4 25 -1Q24 6 18 6Q12 6 11 -1Z
F #FFE9A0 M15 1C15 -1.7 21 -1.7 21 1C21 3.7 15 3.7 15 1Z
F #FFC93C M23 0Q30 5 37 0Q36 7 30 7Q24 7 23 0Z
F #FFE9A0 M27 2C27 -0.7 33 -0.7 33 2C33 4.7 27 4.7 27 2Z
""" 
    // Cung tên vôi
    private val BOW = """
S #FFF8E7 1.8 M16 -12Q-6 0 16 8
S #FFF8E7 0.8 M16 -12L22 -2L16 8
S #FFF8E7 1.5 M2 -2L40 -2
S #FFF8E7 1.3 M9 -6L2 -2L9 2M34 -6L40 -2L34 2M38 -6L44 -2L38 2
""" 

    // Vòng tre treo đồ
    private val HOOP = """
S #FFE3A1 0.8 M232 36L232 54M232 36L208 60M232 36L256 60M232 36L220 55M232 36L244 55
S #8A5A14 4.6 M206 61C206 51.7 258 51.7 258 61C258 70.3 206 70.3 206 61Z
S #F0B73E 3 M206 61C206 51.7 258 51.7 258 61C258 70.3 206 70.3 206 61Z
S #D7261E 3.4 M207 60L208 63M218 55L220 57M231 53L233 55M245 55L243 57M257 61L255 63M245 67L243 68M231 68L233 69M218 66L220 68
S #FFF0B8 0.8 M210 58Q232 50 254 58
C #D7261E 232 36 3.2
C #FFD76A 232 36 1.4
""" 
    // Khánh đất và chuông gió
    private val CHIME = """
S #FFE3A1 0.8 M209 63L209 80
C #E8321F 209 72 2.2
C #FFD76A 209 76 1.4
F #A85A24 M194 98Q195 84 209 80Q223 84 224 98Q218 92 214 100L209 96L204 100Q200 92 194 98Z
F #D9893A M197 94Q199 85 209 82Q219 85 221 94Q216 90 213 95L209 92L205 95Q202 90 197 94Z
S #FFD76A 0.9 M201 90Q205 86 209 90Q213 86 217 90
C #FFF0B8 209 86 1.8
C #5A2A0A 209 82.5 1
S #FFE3A1 0.6 M202 99L202 104M209 97L209 104M216 99L216 104
S #B8862A 3.2 M202 105L202 118M209 105L209 124M216 105L216 115
S #FFE9A0 1 M201.4 106L201.4 117M208.4 106L208.4 123M215.4 106L215.4 114
C #FFD76A 209 127 1.8
F #E8321F M207.5 128L210.5 128L212.5 139L205.5 139Z
S #8A1A10 0.5 M208 131L207.2 139M210 131L210.8 139
""" 
    // Cá chép giấy
    private val FISH = """
S #FFE3A1 0.8 M255 63L255 79
C #E8321F 255 71 2.2
F #FFB03A M255 110Q248 116 244 126Q251 121 255 122Q259 121 266 126Q262 116 255 110Z
S #E8601E 0.8 M254 112L248 122M256 112L262 122M255 113L255 120
F #FFB03A M248 92Q239 94 242 104Q247 101 250 99ZM262 92Q271 94 268 104Q263 101 260 99Z
F #FF6A1F M255 79Q266 86 264 99Q261 108 255 112Q249 108 246 99Q244 86 255 79Z
F #FFD9A0 M255 84Q250 92 251 102Q253 108 255 111Q250 108 248 101Q247 91 255 84Z
S #FFD76A 0.9 M250 93Q253 97 256 93M256 93Q259 97 262 93M253 99Q256 103 259 99M250 99Q251 102 253 101M254 105Q256 108 258 105
C #FFFFFF 251.5 87 2.3
C #2A0A0A 251.5 86.6 1.3
C #FFFFFF 259 87 2.3
C #2A0A0A 259 86.6 1.3
S #C2340E 0.9 M253 80Q255 83 257 80
C #FFD76A 255 123 1.8
F #FFC93C M253.5 124L256.5 124L258.5 134L251.5 134Z
S #8A1A10 0.5 M254 127L253.2 134M256 127L256.8 134
""" 
    // Đèn lồng sáng
    private val LANTERN_ON = """
S #FFE3A1 0.8 M232 68L232 81
C #1EFFD76A 232 100 34
C #3CFFC94D 232 100 24
F #E8321F M215 100C215 80.0 249 80.0 249 100C249 120.0 215 120.0 215 100Z
F #FF5A2A M220 100C220 81.4 244 81.4 244 100C244 118.6 220 118.6 220 100Z
F #FFB03A M226 100C226 85.4 238 85.4 238 100C238 114.6 226 114.6 226 100Z
S #FFC94D 1 M215 100C215 80.0 249 80.0 249 100C249 120.0 215 120.0 215 100Z
S #FFC94D 0.8 M220.5 100C220.5 80.0 243.5 80.0 243.5 100C243.5 120.0 220.5 120.0 220.5 100Z
S #FFC94D 0.8 M226 100C226 80.0 238 80.0 238 100C238 120.0 226 120.0 226 100Z
S #66FFFFFF 1.6 M220 95Q221 90 226 88
F #B8862A M223 82L241 82L239 87L225 87Z
F #B8862A M225 113L239 113L241 118L223 118Z
S #FFE9A0 1 M224 83L240 83M224 117L240 117
""" 
    // Đèn lồng tắt
    private val LANTERN_OFF = """
S #FFE3A1 0.8 M232 68L232 81
F #8E241C M215 100C215 80.0 249 80.0 249 100C249 120.0 215 120.0 215 100Z
F #A33224 M220 100C220 81.4 244 81.4 244 100C244 118.6 220 118.6 220 100Z
F #B8503A M226 100C226 85.4 238 85.4 238 100C238 114.6 226 114.6 226 100Z
S #C79A45 1 M215 100C215 80.0 249 80.0 249 100C249 120.0 215 120.0 215 100Z
S #C79A45 0.8 M220.5 100C220.5 80.0 243.5 80.0 243.5 100C243.5 120.0 220.5 120.0 220.5 100Z
S #C79A45 0.8 M226 100C226 80.0 238 80.0 238 100C238 120.0 226 120.0 226 100Z
S #66FFFFFF 1.6 M220 95Q221 90 226 88
F #B8862A M223 82L241 82L239 87L225 87Z
F #B8862A M225 113L239 113L241 118L223 118Z
S #FFE9A0 1 M224 83L240 83M224 117L240 117
""" 
    // Phướn
    private val BANNER = """
S #FFE3A1 0.8 M232 118L232 124
S #8A5A14 2.6 M220 124L244 124
C #FFD76A 220 124 2
C #FFD76A 244 124 2
F #D7261E M222 125L242 125Q238 144 244 164Q246 178 242 194L232 184L222 194Q226 174 222 156Q218 141 222 125Z
F #FFD76A M225 127L239 127Q235 145 241 165Q242 176 240 187L232 179L225 187Q229 172 225 156Q221 142 225 127Z
S #A3211B 1.2 M232 130L237 135L232 140L227 135Z
C #A3211B 232 135 1.6
S #A3211B 2.6 M230 144L236 144M233 144L232 151M229 148L236 151
S #A3211B 2.6 M231 156L237 156M234 154L233 164M230 161L237 163
C #A3211B 234 171 2.4
C #FFD76A 234 171 1
C #FFD76A 223 193 1.8
F #E8321F M221.5 194L224.5 194L226.5 203L219.5 203Z
S #8A1A10 0.5 M222 197L221.2 203M224 197L224.8 203
C #FFD76A 241 193 1.8
F #E8321F M239.5 194L242.5 194L244.5 203L237.5 203Z
S #8A1A10 0.5 M240 197L239.2 203M242 197L242.8 203
""" 
    // Ụ đất gốc nêu
    private val MOUND = """
F #33000000 M-30 4C-30 -4.0 30 -4.0 30 4C30 12.0 -30 12.0 -30 4Z
F #8A5A22 M-27 3Q-20 -8 0 -9Q20 -8 27 3Z
F #A8702E M-20 0Q-12 -7 0 -7Q8 -7 14 -4Q-4 -4 -20 0Z
S #B8503A 3.4 M-26 4L-18 4M-14 5L-6 5M-2 5L6 5M10 5L18 5M22 4L27 4
S #7FA83A 1.2 M-24 1L-28 -7M-23 1L-23 -9M-22 1L-18 -6M22 1L19 -7M23 1L24 -9M24 1L29 -6
""" 
    // Dải vải đỏ
    private val RIBBON = """
F #D7261E M0 0Q10 2 14 12Q17 22 26 26L19 27L21 33Q10 26 8 16Q6 8 0 4Z
F #FF5A3A M0 1Q6 6 7 14Q9 23 16 30L11 29L10 35Q2 24 2 14Q2 6 -2 3Z
S #FFD76A 1 M2 4Q10 10 12 18
C #FFD76A 0 1 2.6
""" 

    // ---------- Mưa, sương, tuyết ----------
    private fun weather(cv: Canvas, wx: SkyWeather) {
        val rnd = Random(3)
        when (wx) {
            SkyWeather.DRIZZLE, SkyWeather.RAIN, SkyWeather.STORM -> {
                val drizzle = wx == SkyWeather.DRIZZLE
                repeat(if (drizzle) 60 else 90) {
                    val x = rnd.nextFloat() * 350f
                    val y = rnd.nextFloat() * 255f
                    stroke(cv, x, y, x - if (drizzle) 1f else 3f, y + if (drizzle) 4f else 11f, .8f, 0x88DBEAFF.toInt())
                }
            }
            SkyWeather.SNOW -> repeat(45) { dot(cv, rnd.nextFloat() * 340f, rnd.nextFloat() * 255f, 1.5f, 0xBBFFFFFF.toInt()) }
            SkyWeather.FOG -> for (y in floatArrayOf(130f, 180f, 220f)) {
                fill.color = 0x22FFFFFF
                cv.drawRoundRect(-20f, y, 360f, y + 22f, 11f, 11f, fill)
            }
            else -> Unit
        }
    }

    private fun dot(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        cv.drawCircle(x, y, r, fill)
    }

    private fun stroke(cv: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        line.color = color
        line.strokeWidth = width
        cv.drawLine(x1, y1, x2, y2, line)
    }

    /** Ngưỡng nở (số ngày còn lại tới Mùng 1) của từng bông, đổi theo từng năm; cố ý có ngày không bông nào nở. */
    fun bloomThresholds(year: Int): IntArray {
        val rnd = Random(year * 31)
        val pool = intArrayOf(7, 6, 5, 3, 2, 1)
        return IntArray(FLOWERS) { if (it == 0) 8 else pool[rnd.nextInt(pool.size)] }.also { it[FLOWERS - 1] = 0 }
    }

    /** Ngày mùng mà từng bông rụng (4..10). */
    fun fallDays(year: Int): IntArray {
        val rnd = Random(year * 17 + 5)
        return IntArray(FLOWERS) { 4 + rnd.nextInt(7) }
    }

    fun yearOf(c: Calendar) = c.get(Calendar.YEAR)
}
