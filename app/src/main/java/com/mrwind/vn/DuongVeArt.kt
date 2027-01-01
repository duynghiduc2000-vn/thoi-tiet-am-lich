package com.mrwind.vn

import android.content.Context
import android.graphics.*
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tranh widget "Đường về quê", hệ tọa độ 360x180 (vẽ gấp đôi).
 * Góc trên trái / phải để trống cho chữ, dải 160..180 là thanh đếm ngược.
 * Dùng lại art có sẵn: MoonPainter (trăng theo ngày âm), CloudArt, FlowerArt (đào / mai), SkyTime (mặt trời).
 * Cảnh ở nhà KHÔNG vẽ ở đây, lấy nguyên từ SumVayArt.
 */
internal object DuongVeArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private const val GOLD = 0xFFF4C04E.toInt()
    private const val CREAM = 0xFFFFF0C8.toInt()
    private const val RED = 0xFFC9302C.toInt()
    private const val DARK_RED = 0xFF8F1D1A.toInt()
    private const val INK = 0xFF25202B.toInt()
    private const val SKIN = 0xFFF2C29A.toInt()
    private const val WOOD = 0xFF6B4030.toInt()
    private const val LEAF = 0xFF3F7D3A.toInt()

    // ---------- Cảnh chính ----------

    /** Đang chạy trên đường (6h-11h, 13h-22h). */
    @Synchronized
    fun road(context: Context, today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
             daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        val rain = isRain(wx)
        val night = sky.period == 3
        background(cv, today, minute, wx, sky, hills = false)
        // Cảnh, số cây: random lại mỗi 30 phút
        val slot = System.currentTimeMillis() / 1_800_000L
        fun pick(n: Long) = kotlin.random.Random(n).nextInt(ROAD_SCENES.size)
        var index = pick(slot)
        if (index == pick(slot - 1)) index = (index + 1) % ROAD_SCENES.size
        scene(context, cv, ROAD_SCENES[index], sky.period)
        highway(cv, night)
        val rnd = kotlin.random.Random(slot * 31 + 7)
        val spots = listOf(28f to .7f, 108f to .42f, 255f to .5f, 292f to .6f, 334f to .95f)
        for ((x, s) in spots.shuffled(rnd).take(rnd.nextInt(2, 6))) tree(cv, x, 141f, s, mai, daysToTet)
        decorate(cv, daysToTet, mai)
        milestone(cv, daysToTet)
        if (night) poly(cv, 0x66FFE58A, 225f, 107f, 330f, 126f, 330f, 157f, 225f, 114f)
        // vệt gió phía sau xe
        val wind = if (night) 0x66FFF0C8 else 0x553A1F14
        stroke(cv, 92f, 118f, 128f, 118f, 1.5f, wind)
        stroke(cv, 80f, 130f, 122f, 130f, 1.5f, wind)
        stroke(cv, 100f, 142f, 130f, 142f, 1.5f, wind)
        bike(cv, 140f, 152f, 1.08f, rider = true, raincoat = rain, lamp = night, mai = mai)
        rain(cv, wx)
        progressBar(cv, progress)
    }

    /** Ghé quán ăn (11h-13h): không có xe chạy trên đường. */
    @Synchronized
    fun eatery(context: Context, today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
               daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        background(cv, today, minute, wx, sky)
        rect(cv, 0f, 148f, 360f, 180f, 0xFFB99A73.toInt())
        scene(context, cv, "quan", sky.period)
        tree(cv, 108f, 150f, .6f, mai, daysToTet)
        bike(cv, 52f, 158f, .72f, rider = false, raincoat = false, lamp = false, mai = mai)
        rain(cv, wx)
        progressBar(cv, progress)
    }

    /** Ngủ nhà nghỉ (22h-6h). */
    @Synchronized
    fun lodge(context: Context, today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
              daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        background(cv, today, minute, wx, sky)
        rect(cv, 0f, 148f, 360f, 180f, 0xFF2B2740.toInt())
        scene(context, cv, "nhanghi", sky.period)
        tree(cv, 112f, 150f, .6f, mai, daysToTet)
        bike(cv, 52f, 158f, .72f, rider = false, raincoat = false, lamp = false, mai = mai)
        rain(cv, wx)
        progressBar(cv, progress)
    }

    /** Ngoài mùa: cảnh đường đêm mờ + ổ khóa, chữ do layout hiện. */
    @Synchronized
    fun locked(): Bitmap = frame { cv ->
        shade(cv, 0f, 0f, 0f, 180f, 0xFF101638.toInt(), 0xFF33407A.toInt()) { cv.drawRect(0f, 0f, 360f, 180f, it) }
        highway(cv, true)
        bike(cv, 140f, 152f, 1.08f, rider = false, raincoat = false, lamp = false)
        rect(cv, 0f, 0f, 360f, 180f, 0xCC140E1E.toInt())
        line.color = GOLD
        line.strokeWidth = 4f
        cv.drawArc(169f, 34f, 191f, 62f, 180f, 180f, false, line)
        stroke(cv, 169f, 48f, 169f, 56f, 4f, GOLD)
        stroke(cv, 191f, 48f, 191f, 56f, 4f, GOLD)
        rect(cv, 163f, 54f, 197f, 78f, GOLD, 5f)
        circle(cv, 180f, 63f, 4f, INK)
        rect(cv, 178.4f, 64f, 181.6f, 72f, INK, 1.5f)
    }

    // ---------- Khung chung ----------
    private fun frame(draw: (Canvas) -> Unit): Bitmap {
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(2f, 2f)
        cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 20f, 20f, Path.Direction.CW) })
        draw(cv)
        return bmp
    }

    private fun isRain(wx: SkyWeather) =
        wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM

    private fun background(cv: Canvas, today: Calendar, minute: Int, wx: SkyWeather, sky: SkyTime.Sky, hills: Boolean = true) {
        val period = sky.period
        val rain = isRain(wx)
        var top = intArrayOf(0xFF7FC4EC.toInt(), 0xFF4FA3E0.toInt(), 0xFF7A4A8C.toInt(), 0xFF101638.toInt())[period]
        var bottom = intArrayOf(0xFFFFE2B8.toInt(), 0xFFD2ECFA.toInt(), 0xFFFFA878.toInt(), 0xFF33407A.toInt())[period]
        if (rain && period != 3) {
            top = 0xFF7D93A8.toInt()
            bottom = 0xFFC3CFD8.toInt()
        }
        shade(cv, 0f, 0f, 0f, 140f, top, bottom) { cv.drawRect(0f, 0f, 360f, 180f, it) }

        if (period == 3) {
            val rnd = Random(11)
            repeat(26) { circle(cv, 130f + rnd.nextFloat() * 220f, rnd.nextFloat() * 70f, .4f + rnd.nextFloat(), 0xCCFFF3C4.toInt()) }
        }
        if (wx.overcast < 0.45f) {
            if (period == 3) {
                circle(cv, 192f, 32f, 20f, 0x18FFF0C0)
                circle(cv, 192f, 32f, 15f, 0x22FFF0C0)
                MoonPainter.draw(cv, 192f, 32f, 11f, MoonPainter.lunarDayOf(today), 0xFFF6F0D4.toInt())
            } else {
                // Mặt trời đi theo cung từ lúc mọc đến lúc lặn (chừa hai góc chữ)
                val t = sky.sunProgress(minute)
                val x = 156f + 116f * t
                val y = 76f - 50f * sin(t * PI).toFloat()
                circle(cv, x, y, 20f, 0x33FFD860)
                circle(cv, x, y, 11f, if (period == 2) 0xFFFF6A3D.toInt() else 0xFFFFD23C.toInt())
            }
        }
        val cloud = if (period == 3) 0x557880A8 else if (wx.overcast >= 0.6f) 0xEE93A0B4.toInt() else 0xD9FFFFFF.toInt()
        CloudArt.draw(cv, 150f, 58f, .55f, cloud)
        if (wx != SkyWeather.CLEAR) CloudArt.draw(cv, 250f, 56f, .8f, cloud)

        if (!hills) return
        // Đồi xa, đồi gần
        val far = intArrayOf(0xFF9CC78C.toInt(), 0xFFA9CF94.toInt(), 0xFFB9786A.toInt(), 0xFF27365C.toInt())[period]
        val near = intArrayOf(0xFF76A862.toInt(), 0xFF86B96F.toInt(), 0xFF8E6050.toInt(), 0xFF1D2B47.toInt())[period]
        hill(cv, far, 112f, 82f, 108f, 96f)
        hill(cv, near, 132f, 108f, 130f, 116f)
        rect(cv, 0f, 136f, 360f, 180f, intArrayOf(0xFF5F9A52.toInt(), 0xFF67A457.toInt(), 0xFF6F5A3E.toInt(), 0xFF162136.toInt())[period])
    }

    private fun hill(cv: Canvas, color: Int, left: Float, peak: Float, dip: Float, right: Float) {
        fill.color = color
        cv.drawPath(Path().apply {
            moveTo(0f, left)
            cubicTo(40f, peak, 90f, peak, 140f, dip)
            cubicTo(200f, dip + 12f, 250f, peak, 360f, right)
            lineTo(360f, 180f)
            lineTo(0f, 180f)
            close()
        }, fill)
    }

    private fun highway(cv: Canvas, night: Boolean) {
        rect(cv, 0f, 139f, 360f, 159f, if (night) 0xFF3B3A4A.toInt() else 0xFF7E6C60.toInt())
        rect(cv, 0f, 139f, 360f, 140.5f, 0x55FFFFFF)
        var x = 6f
        while (x < 360f) {
            rect(cv, x, 148.2f, x + 13f, 150f, 0xCCFFF6DC.toInt())
            x += 24f
        }
    }

    private fun tree(cv: Canvas, x: Float, base: Float, s: Float, mai: Boolean, daysToTet: Int) {
        val branches = arrayOf(
            floatArrayOf(-2f, -22f, -30f, -44f), floatArrayOf(0f, -30f, 18f, -52f),
            floatArrayOf(-1f, -36f, -10f, -60f), floatArrayOf(1f, -18f, 24f, -30f)
        )
        FlowerArt.limb(cv, x, base, x - 4f * s, base - 20f * s, x, base - 38f * s, 5f * s, 2.5f * s, WOOD)
        for (b in branches) FlowerArt.limb(
            cv, x + b[0] * s, base + b[1] * s,
            x + (b[0] + b[2]) / 2 * s, base + ((b[1] + b[3]) / 2 - 4f) * s,
            x + b[2] * s, base + b[3] * s, 2.6f * s, 1f * s, WOOD
        )
        // 60 ngày: toàn nụ; còn 1 ngày: nở hết
        val opened = (26 * (DuongVeSeason.OPEN_DAYS - daysToTet) / (DuongVeSeason.OPEN_DAYS - 1f)).roundToInt()
        val order = (0 until 26).shuffled(kotlin.random.Random(9))
        val place = Random(5)
        for (i in 0 until 26) {
            val b = branches[i % branches.size]
            val t = .4f + .6f * place.nextFloat()
            val fx = x + (b[0] + (b[2] - b[0]) * t + place.nextFloat() * 10f - 5f) * s
            val fy = base + (b[1] + (b[3] - b[1]) * t + place.nextFloat() * 10f - 5f) * s
            if (order[i] < opened) FlowerArt.flower(cv, fx, fy, 4.4f * s, mai, i * 23f)
            else FlowerArt.bud(cv, fx, fy, 1.4f * s, mai)
        }
    }

    // ---------- Xe máy và người ----------
    /** (x, ground): đuôi xe và mặt đất; xe hướng sang phải, ở tỉ lệ 1 dài khoảng 90. */
    private fun bike(cv: Canvas, x: Float, ground: Float, s: Float, rider: Boolean, raincoat: Boolean, lamp: Boolean, mai: Boolean = false) {
        cv.save()
        cv.translate(x, ground)
        cv.scale(s, s)
        oval(cv, 2f, -3f, 90f, 3f, 0x44000000)

        cargo(cv, mai)

        // bánh: lốp, vành, căm, đùm
        for (wx in floatArrayOf(18f, 74f)) {
            circle(cv, wx, -11f, 11.5f, INK)
            circle(cv, wx, -11f, 8f, 0xFFC7CCD4.toInt())
            circle(cv, wx, -11f, 6.6f, 0xFF4A4652.toInt())
            for (k in 0 until 8) {
                val a = k * PI / 4
                stroke(cv, wx, -11f, wx + 6.8f * cos(a).toFloat(), -11f + 6.8f * sin(a).toFloat(), .7f, 0xFFC7CCD4.toInt())
            }
            circle(cv, wx, -11f, 2.4f, 0xFFE8EBF0.toInt())
        }
        // ống xả, gắp sau
        stroke(cv, 8f, -8f, 38f, -11f, 4f, 0xFFAEB5BF.toInt())
        stroke(cv, 8f, -8f, 15f, -8.6f, 5f, 0xFF6E757F.toInt())
        stroke(cv, 18f, -11f, 44f, -17f, 3f, INK)
        // máy
        rect(cv, 39f, -20f, 55f, -8f, 0xFF6E757F.toInt(), 4f)
        circle(cv, 47f, -13f, 4f, 0xFFB9C0CA.toInt())
        // thân xe, yếm, dè
        fill.color = RED
        cv.drawPath(Path().apply {
            moveTo(6f, -27f)
            cubicTo(16f, -34f, 40f, -31f, 47f, -28f)
            cubicTo(52f, -20f, 58f, -20f, 63f, -30f)
            lineTo(68f, -39f)
            lineTo(74f, -36f)
            cubicTo(72f, -26f, 66f, -14f, 58f, -14f)
            lineTo(38f, -17f)
            cubicTo(34f, -26f, 16f, -28f, 6f, -22f)
            close()
        }, fill)
        stroke(cv, 12f, -27f, 40f, -26f, 1.4f, 0xFFFF8A75.toInt())
        stroke(cv, 60f, -20f, 70f, -35f, 1.4f, CREAM)
        line.color = RED
        line.strokeWidth = 3.4f
        cv.drawArc(5f, -25f, 31f, 1f, 205f, 100f, false, line)
        cv.drawArc(61f, -25f, 87f, 1f, 232f, 90f, false, line)
        // yên, đèn hậu
        stroke(cv, 21f, -31f, 46f, -31f, 5f, INK)
        rect(cv, 4f, -29f, 9f, -23f, 0xFFFF5040.toInt(), 2f)
        // phuộc trước, ghi đông, đèn pha, gương
        stroke(cv, 74f, -11f, 68f, -38f, 3.2f, 0xFFB9C0CA.toInt())
        stroke(cv, 68f, -38f, 64f, -45f, 2.6f, INK)
        stroke(cv, 59f, -44f, 66f, -46f, 2.6f, INK)
        oval(cv, 67f, -44f, 79f, -33f, RED)
        if (lamp) circle(cv, 76f, -38.5f, 10f, 0x66FFE58A)
        circle(cv, 76f, -38.5f, 5.6f, INK)
        circle(cv, 76f, -38.5f, 4.3f, if (lamp) 0xFFFFF3A0.toInt() else 0xFFAEB9C6.toInt())
        circle(cv, 74.6f, -39.9f, 1.3f, 0xFFFFFFFF.toInt())
        stroke(cv, 66f, -45f, 69f, -53f, 1.2f, INK)
        oval(cv, 66f, -57f, 73f, -52f, 0xFFB9C0CA.toInt())

        if (rider) rider(cv, raincoat)
        cv.restore()
    }

    /** Quà Tết cột sau xe: hộp bánh chưng, túi quà, cành đào. */
    private fun cargo(cv: Canvas, mai: Boolean) {
        stroke(cv, 2f, -30f, 20f, -30f, 2.5f, INK)
        line.color = WOOD
        line.strokeWidth = 1.6f
        cv.drawPath(Path().apply { moveTo(8f, -42f); quadTo(2f, -66f, -12f, -68f) }, line)
        cv.drawPath(Path().apply { moveTo(5f, -52f); quadTo(-6f, -50f, -12f, -54f) }, line)
        for ((fx, fy) in listOf(-12f to -68f, -4f to -64f, -12f to -54f, 1f to -57f, -2f to -49f)) {
            FlowerArt.flower(cv, fx, fy, 3.6f, mai, fx * 7f)
        }
        rect(cv, 1f, -45f, 19f, -30f, LEAF, 2f)
        stroke(cv, 10f, -45f, 10f, -30f, 1.4f, CREAM)
        stroke(cv, 1f, -37.5f, 19f, -37.5f, 1.4f, CREAM)
        rect(cv, 4f, -55f, 17f, -45f, GOLD, 2f)
        stroke(cv, 10.5f, -55f, 10.5f, -45f, 1.6f, RED)
        circle(cv, 10.5f, -55.5f, 2.2f, RED)
        // túi treo bên hông
        rect(cv, 10f, -26f, 22f, -14f, 0xFFD7261E.toInt(), 2.5f)
        circle(cv, 16f, -20f, 2.6f, GOLD)
        line.color = GOLD
        line.strokeWidth = 1f
        cv.drawArc(12f, -30f, 20f, -22f, 180f, 180f, false, line)
    }

    private fun rider(cv: Canvas, raincoat: Boolean) {
        val jeans = 0xFF2C4470.toInt()
        val jacket = 0xFF2F7A7E.toInt()
        val sleeve = 0xFF3E9498.toInt()
        // chân: đùi, cẳng, giày
        stroke(cv, 36f, -36f, 53f, -34f, 8.5f, jeans)
        stroke(cv, 53f, -34f, 55f, -19f, 7f, jeans)
        stroke(cv, 55f, -17f, 62f, -17f, 5f, 0xFF5A3322.toInt())
        // ba lô
        cv.save()
        cv.rotate(18f, 30f, -50f)
        rect(cv, 22f, -60f, 34f, -40f, 0xFFB5662F.toInt(), 5f)
        rect(cv, 23f, -50f, 31f, -43f, 0xFF8E4A20.toInt(), 2f)
        cv.restore()
        // thân, tay
        stroke(cv, 36f, -38f, 44f, -56f, 14f, jacket)
        stroke(cv, 40f, -42f, 45f, -54f, 1.2f, CREAM)
        stroke(cv, 44f, -54f, 52f, -44f, 6f, sleeve)
        stroke(cv, 52f, -44f, 62f, -45f, 5f, sleeve)
        circle(cv, 63f, -45f, 2.8f, SKIN)
        // cổ, khăn bay
        fill.color = RED
        cv.drawPath(Path().apply {
            moveTo(46f, -61f)
            cubicTo(38f, -62f, 34f, -56f, 26f, -60f)
            cubicTo(32f, -53f, 40f, -54f, 46f, -56f)
            close()
        }, fill)
        stroke(cv, 43f, -61f, 51f, -59f, 4f, RED)
        // đầu, mũ bảo hiểm
        circle(cv, 49f, -68f, 7.5f, SKIN)
        fill.color = GOLD
        cv.drawPath(Path().apply {
            moveTo(39.5f, -66f)
            cubicTo(38f, -84f, 60f, -85f, 59f, -70f)
            lineTo(49f, -71f)
            lineTo(45f, -63f)
            close()
        }, fill)
        stroke(cv, 43f, -76f, 55f, -78f, 2f, RED)
        stroke(cv, 52f, -71f, 60f, -70f, 2.4f, 0xFF6FB6D8.toInt())
        stroke(cv, 45f, -66f, 51f, -61f, 1f, INK)
        circle(cv, 53.5f, -67f, 1f, INK)
        line.color = 0xFF9A4A30.toInt()
        line.strokeWidth = .9f
        cv.drawArc(50f, -67f, 56f, -63f, 20f, 110f, false, line)
        if (raincoat) {
            fill.color = 0xD95FBCE6.toInt()
            cv.drawPath(Path().apply {
                moveTo(46f, -61f)
                cubicTo(30f, -60f, 22f, -40f, 12f, -28f)
                lineTo(60f, -28f)
                cubicTo(66f, -36f, 68f, -40f, 68f, -46f)
                cubicTo(62f, -52f, 56f, -58f, 46f, -61f)
                close()
            }, fill)
            stroke(cv, 46f, -60f, 40f, -30f, 1f, 0x99FFFFFF.toInt())
        }
    }

    // ---------- Cảnh vẽ sẵn (res/raw/duong_ve_canh.txt) ----------
    private val ROAD_SCENES = listOf("pho", "ruong", "bien", "doi", "cau", "lang")

    /** Dòng: màu|độ dày (0 = tô)|đường vẽ|cờ ('l' luôn sáng, 'n' chỉ hiện ban đêm). */
    private fun scene(context: Context, cv: Canvas, id: String, period: Int) {
        var inside = false
        context.resources.openRawResource(R.raw.duong_ve_canh).bufferedReader().useLines { lines ->
            for (row in lines) {
                if (row.startsWith("@")) {
                    if (inside) break
                    inside = row.substring(1) == id
                    continue
                }
                if (!inside || row.isEmpty()) continue
                val f = row.split('|')
                if (f[0] == "T") {
                    label(cv, f[5], f[3].toFloat(), f[4].toFloat(), f[2].toFloat(), tint(f[1], period, true))
                    continue
                }
                val flag = f[3]
                if (flag == "n" && period != 3) continue
                val color = tint(f[0], period, flag.isNotEmpty())
                val width = f[1].toFloat()
                if (width == 0f) {
                    fill.color = color
                    cv.drawPath(parse(f[2]), fill)
                } else {
                    line.color = color
                    line.strokeWidth = width
                    cv.drawPath(parse(f[2]), line)
                }
            }
        }
    }

    private fun tint(hex: String, period: Int, keep: Boolean): Int {
        val raw = hex.substring(1).toLong(16)
        val c = (if (hex.length == 7) raw or 0xFF000000L else raw).toInt()
        if (keep || period < 2) return c
        val (r, g, b) = if (period == 3) Triple(.42f, .48f, .72f) else Triple(1f, .82f, .78f)
        return android.graphics.Color.argb(
            c ushr 24, ((c shr 16 and 255) * r).toInt(), ((c shr 8 and 255) * g).toInt(), ((c and 255) * b).toInt()
        )
    }

    private fun parse(d: String): Path {
        val path = Path()
        val t = d.split(' ')
        var i = 0
        fun n() = t[++i].toFloat()
        while (i < t.size) {
            when (t[i]) {
                "M" -> path.moveTo(n(), n())
                "L" -> path.lineTo(n(), n())
                "Q" -> path.quadTo(n(), n(), n(), n())
                "C" -> path.cubicTo(n(), n(), n(), n(), n(), n())
                "Z" -> path.close()
            }
            i++
        }
        return path
    }

    // ---------- Không khí Tết, cột mốc ----------
    private fun decorate(cv: Canvas, daysToTet: Int, mai: Boolean) {
        if (daysToTet <= 30) { // cờ đuôi nheo
            line.color = 0xFF8A5A30.toInt()
            line.strokeWidth = 1f
            cv.drawPath(Path().apply { moveTo(0f, 58f); quadTo(180f, 82f, 360f, 58f) }, line)
            for (i in 1 until 18) {
                val x = i * 20f
                val y = 58f + 48f * (x / 360f) * (1f - x / 360f)
                val color = intArrayOf(RED, GOLD, 0xFF2E8B57.toInt())[i % 3]
                poly(cv, color, x - 5f, y, x + 5f, y, x, y + 11f)
            }
        }
        if (daysToTet <= 20) for (x in floatArrayOf(30f, 120f, 240f, 330f)) { // đèn lồng
            val y = 70f + 12f * (1f - abs(x - 180f) / 180f)
            stroke(cv, x, y - 8f, x, y - 3f, 1f, WOOD)
            oval(cv, x - 7f, y - 4f, x + 7f, y + 12f, 0xFFE8402C.toInt())
            rect(cv, x - 4f, y - 5f, x + 4f, y - 2f, GOLD)
            rect(cv, x - 4f, y + 10f, x + 4f, y + 13f, GOLD)
        }
        if (daysToTet <= 10) { // chợ hoa
            rect(cv, 262f, 112f, 264f, 140f, WOOD)
            rect(cv, 334f, 112f, 336f, 140f, WOOD)
            poly(cv, RED, 254f, 116f, 264f, 102f, 334f, 102f, 344f, 116f)
            label(cv, "CHỢ HOA", 299f, 113f, 8f, CREAM)
            for (x in floatArrayOf(272f, 299f, 324f)) {
                rect(cv, x - 7f, 130f, x + 7f, 140f, 0xFF2F5F9E.toInt(), 2f)
                for ((dx, dy) in listOf(-6f to -6f, 4f to -9f, 0f to -1f, 7f to -3f, -2f to -13f)) {
                    FlowerArt.flower(cv, x + dx, 126f + dy, 3f, mai, x + dx * 9f)
                }
            }
        }
    }

    private fun milestone(cv: Canvas, daysToTet: Int) {
        rect(cv, 52f, 119f, 78f, 140f, 0xFFF4EFE4.toInt(), 3f)
        rect(cv, 52f, 119f, 78f, 127f, RED, 3f)
        label(cv, "QUÊ", 65f, 125.5f, 5.5f, 0xFFFFFFFF.toInt())
        label(cv, "${((daysToTet - 4) * 8).coerceAtLeast(5)}km", 65f, 137f, 7f, INK)
    }

    // ---------- Mưa, thanh tiến độ ----------
    private fun rain(cv: Canvas, wx: SkyWeather) {
        if (!isRain(wx)) return
        val heavy = wx != SkyWeather.DRIZZLE
        val rnd = Random(3)
        repeat(60) {
            val x = rnd.nextFloat() * 370f
            val y = rnd.nextFloat() * 160f
            stroke(cv, x, y, x - if (heavy) 3f else 1f, y + if (heavy) 11f else 4f, .8f, 0xAADBEAFF.toInt())
        }
    }

    private fun progressBar(cv: Canvas, progress: Float) {
        rect(cv, 0f, 160f, 360f, 180f, DARK_RED)
        rect(cv, 206f, 168f, 328f, 172f, 0x66FFF0C8, 2f)
        val end = 206f + 122f * progress
        rect(cv, 206f, 168f, end, 172f, GOLD, 2f)
        circle(cv, end, 170f, 3.6f, CREAM)
        // ngôi nhà ở cuối đường
        poly(cv, GOLD, 335f, 170f, 343f, 163f, 351f, 170f)
        rect(cv, 338f, 169f, 348f, 176f, GOLD)
        rect(cv, 341.5f, 171.5f, 344.5f, 176f, DARK_RED)
    }

    // ---------- Hình cơ bản ----------
    private fun circle(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        cv.drawCircle(x, y, r, fill)
    }

    private fun rect(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, radius: Float = 0f) {
        fill.color = color
        cv.drawRoundRect(l, t, r, b, radius, radius, fill)
    }

    private fun oval(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color
        cv.drawOval(l, t, r, b, fill)
    }

    private fun poly(cv: Canvas, color: Int, vararg p: Float) {
        val path = Path().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
            close()
        }
        fill.color = color
        cv.drawPath(path, fill)
    }

    private fun stroke(cv: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        line.color = color
        line.strokeWidth = width
        cv.drawLine(x1, y1, x2, y2, line)
    }

    private fun label(cv: Canvas, s: String, x: Float, baseline: Float, size: Float, color: Int) {
        text.color = color
        text.textSize = size
        cv.drawText(s, x, baseline, text)
    }

    private fun shade(cv: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, from: Int, to: Int, draw: (Paint) -> Unit) {
        fill.color = -0x1 // độ đục của màu trước đó sẽ làm mờ dải chuyển màu
        fill.shader = LinearGradient(x0, y0, x1, y1, from, to, Shader.TileMode.CLAMP)
        draw(fill)
        fill.shader = null
    }
}
