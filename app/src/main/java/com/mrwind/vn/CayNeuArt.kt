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

    enum class Pole { GROUND, UP, TILT, LOWERING }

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
        val glass: Boolean = false // nền kính: không vẽ trời, đồi, nhà, mưa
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
        if (!s.glass) land(cv, s)
        branch(cv, s)
        if (s.pole == Pole.GROUND) stalks(cv) else pole(cv, s)
        if (s.lion) lionDance(cv, s.seed)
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
            if (s.wx.overcast < 0.6f) {
                // Trăng đi theo cùng đường cung với mặt trời
                val t = s.moonProgress.coerceIn(0f, 1f)
                val mx = 170f + 140f * t
                val my = 150f - 118f * kotlin.math.sin(t * Math.PI).toFloat()
                dot(cv, mx, my, 24f, 0x22FFE3A1)
                MoonPainter.draw(cv, mx, my, 14f, s.lunarDay, 0xFFFFE3A1.toInt())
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

    private fun cloud(cv: Canvas, x: Float, y: Float, k: Float, color: Int) {
        val p = Path().apply {
            addCircle(x, y, 13f * k, Path.Direction.CW)
            addCircle(x + 17f * k, y - 5f * k, 16f * k, Path.Direction.CW)
            addRoundRect(x - 27f * k, y - 1f * k, x + 45f * k, y + 14f * k, 8f * k, 8f * k, Path.Direction.CW)
        }
        fill.color = color
        cv.drawPath(p, fill)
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
            dot(cv, x, y, r, (c and 0x00FFFFFF) or 0x18000000)
            for (k in 0 until 14) {
                val a = Math.PI * 2 * k / 14
                val dx = Math.cos(a).toFloat()
                val dy = Math.sin(a).toFloat()
                stroke(cv, x + dx * r * .35f, y + dy * r * .35f, x + dx * r * .85f, y + dy * r * .85f, 1.4f, c)
                dot(cv, x + dx * r * 1.1f, y + dy * r * 1.1f, 1.2f, c)
            }
        }
    }

    // ---------- Đồi, nhà, sân ----------
    private fun land(cv: Canvas, s: Scene) {
        fill.color = 0x1F000000
        cv.drawPath(Path().apply {
            moveTo(0f, 214f); quadTo(60f, 176f, 130f, 208f); quadTo(215f, 170f, 285f, 207f)
            quadTo(315f, 190f, 340f, 200f); lineTo(340f, 260f); lineTo(0f, 260f); close()
        }, fill)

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

        fill.color = 0x40000000
        cv.drawPath(Path().apply {
            moveTo(0f, 238f); quadTo(80f, 222f, 180f, 240f); quadTo(260f, 252f, 340f, 232f)
            lineTo(340f, 260f); lineTo(0f, 260f); close()
        }, fill)
    }

    // ---------- Cành đào / mai ----------
    private fun branch(cv: Canvas, s: Scene) {
        val wood = 0xFF5A3416.toInt()
        fun limb(w: Float, vararg p: Float) {
            line.color = wood
            line.strokeWidth = w
            cv.drawPath(Path().apply { moveTo(p[0], p[1]); quadTo(p[2], p[3], p[4], p[5]) }, line)
        }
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
            if (s.bloom[i]) flower(cv, x, y, if (i % 3 == 0) 1.15f else 0.9f, s.mai) else {
                dot(cv, x, y, 3f, if (s.mai) 0xFFC9C23A.toInt() else 0xFFE8607F.toInt())
                dot(cv, x - 1f, y + 2f, 1.8f, 0xFF6E8B2F.toInt())
            }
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

    private fun flower(cv: Canvas, x: Float, y: Float, k: Float, mai: Boolean) {
        val petal = if (mai) 0xFFFFD23F.toInt() else 0xFFFF8FAB.toInt()
        for (j in 0 until 5) {
            val a = Math.toRadians(-90.0 + 72 * j)
            dot(cv, x + 5f * k * Math.cos(a).toFloat(), y + 5f * k * Math.sin(a).toFloat(), 4.3f * k, petal)
        }
        dot(cv, x, y, 2.6f * k, if (mai) 0xFFC9571C.toInt() else 0xFFC2244F.toInt())
        dot(cv, x, y, 1f * k, 0xFFFFF3B0.toInt())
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
        val tilt = when (s.pole) {
            Pole.TILT -> 10f
            Pole.LOWERING -> 24f
            else -> 0f
        }
        fill.color = 0xFF8A5A22.toInt()
        cv.drawOval(257f, 236f, 305f, 247f, fill)

        cv.save()
        cv.rotate(tilt, 281f, 240f)
        line.color = 0xFF7FA83A.toInt()
        line.strokeWidth = 7f
        cv.drawPath(Path().apply { moveTo(281f, 240f); cubicTo(287f, 180f, 286f, 110f, 275f, 66f) }, line)
        line.color = 0xFF8DB945.toInt()
        line.strokeWidth = 4f
        cv.drawPath(Path().apply { moveTo(275f, 66f); cubicTo(268f, 34f, 252f, 22f, 232f, 36f) }, line)
        line.color = 0xFFC5DD83.toInt()
        line.strokeWidth = 1.5f
        cv.drawPath(Path().apply { moveTo(279f, 238f); cubicTo(284f, 180f, 283f, 110f, 273f, 68f) }, line)
        for (y in floatArrayOf(210f, 180f, 150f, 120f, 93f)) {
            val x = if (y < 100f) 280f else 283f
            stroke(cv, x - 5f, y, x + 4f, y, 2f, 0xFF3F6418.toInt())
        }
        leaves(cv, 265f, 34f, floatArrayOf(-95f, -62f, -42f, -22f, 2f, 18f, 52f), 1f)
        cv.restore()

        // Mùng 10 đã tháo đồ treo để hạ nêu
        if (s.pole == Pole.LOWERING) return

        // Đồ treo luôn rủ thẳng xuống từ ngọn, kể cả khi cây nghiêng
        val tip = floatArrayOf(232f, 36f)
        Matrix().apply { setRotate(tilt, 281f, 240f) }.mapPoints(tip)
        cv.save()
        cv.translate(tip[0] - 232f, tip[1] - 36f)
        hanging(cv, s.lampsOn)
        cv.restore()

        // Cung tên vẽ vôi dưới gốc nêu
        val w = 0xFFFFF8E7.toInt()
        stroke(cv, 206f, 251f, 242f, 251f, 1.5f, w)
        stroke(cv, 206f, 251f, 214f, 247f, 1.5f, w); stroke(cv, 206f, 251f, 214f, 255f, 1.5f, w)
        stroke(cv, 234f, 251f, 240f, 247f, 1.5f, w); stroke(cv, 234f, 251f, 240f, 255f, 1.5f, w)
    }

    private fun hanging(cv: Canvas, lampsOn: Boolean) {
        val cord = 0xFFFFE3A1.toInt()
        val gold = 0xFFE9A93A.toInt()
        stroke(cv, 232f, 36f, 232f, 56f, .8f, cord)
        stroke(cv, 232f, 36f, 209f, 60f, .8f, cord)
        stroke(cv, 232f, 36f, 255f, 60f, .8f, cord)
        line.color = gold
        line.strokeWidth = 3f
        cv.drawOval(207f, 54f, 257f, 68f, line)
        stroke(cv, 209f, 63f, 209f, 85f, .8f, cord)
        stroke(cv, 255f, 63f, 255f, 80f, .8f, cord)
        stroke(cv, 232f, 68f, 232f, 82f, .8f, cord)

        // Khánh đất + chuông gió
        fill.color = gold
        cv.drawPath(Path().apply {
            moveTo(196f, 97f); quadTo(198f, 85f, 209f, 84f); quadTo(220f, 85f, 222f, 97f)
            quadTo(216f, 93f, 214f, 100f); lineTo(204f, 100f); quadTo(202f, 93f, 196f, 97f); close()
        }, fill)
        for (x in floatArrayOf(205f, 209f, 213f)) stroke(cv, x, 101f, x, if (x == 209f) 117f else 113f, 1.2f, cord)

        // Cá chép
        fill.color = 0xFFFF8A3D.toInt()
        cv.drawPath(Path().apply {
            moveTo(255f, 80f); quadTo(267f, 90f, 262f, 104f); quadTo(260f, 110f, 255f, 112f)
            quadTo(245f, 100f, 248f, 90f); quadTo(250f, 83f, 255f, 80f); close()
            moveTo(255f, 111f); lineTo(246f, 123f); quadTo(255f, 119f, 264f, 123f); close()
        }, fill)
        dot(cv, 255f, 88f, 1.8f, 0xFF501313.toInt())
        for (y in floatArrayOf(96f, 102f)) stroke(cv, 251f, y, 259f, y, .9f, cord)

        // Đèn lồng: chỉ sáng khi trời tối
        if (lampsOn) {
            dot(cv, 232f, 100f, 32f, 0x22FFD76A)
            dot(cv, 232f, 100f, 23f, 0x44FFC94D)
        }
        fill.color = if (lampsOn) 0xFFF4492F.toInt() else 0xFF9E2A20.toInt()
        cv.drawOval(217f, 85f, 247f, 115f, fill)
        if (lampsOn) dot(cv, 232f, 100f, 9f, 0x88FFD76A.toInt())
        val rib = if (lampsOn) 0xFFFFC94D.toInt() else 0xFFC79A45.toInt()
        line.color = rib
        line.strokeWidth = 1.2f
        cv.drawOval(217f, 85f, 247f, 115f, line)
        cv.drawOval(224f, 85f, 240f, 115f, line)
        stroke(cv, 232f, 85f, 232f, 115f, 1.2f, rib)
        fill.color = 0xFFFFC94D.toInt()
        cv.drawRoundRect(225f, 82f, 239f, 86f, 2f, 2f, fill)
        cv.drawRoundRect(225f, 114f, 239f, 118f, 2f, 2f, fill)

        // Phướn
        fill.color = 0xFFFFD76A.toInt()
        cv.drawPath(Path().apply {
            moveTo(224f, 120f); lineTo(240f, 120f); quadTo(236f, 142f, 242f, 162f); quadTo(244f, 176f, 240f, 190f)
            lineTo(232f, 180f); lineTo(224f, 190f); quadTo(228f, 170f, 224f, 154f); quadTo(220f, 138f, 224f, 120f); close()
        }, fill)
        var y = 127f
        while (y < 172f) {
            stroke(cv, 232f, y, 232f, y + 5f, 3.5f, 0xFFA3211B.toInt())
            y += 12f
        }
    }

    // ---------- Đoàn múa lân: đổi chỗ đứng và hướng quay mỗi 30 phút ----------
    private fun lionDance(cv: Canvas, seed: Int) {
        val rnd = Random(seed * 7 + 11)
        cv.save()
        cv.translate(floatArrayOf(244f, 252f, 262f, 270f)[rnd.nextInt(4)], 254f)
        if (rnd.nextBoolean()) cv.scale(-1f, 1f)
        for (row in LION.trim().lines()) {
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
