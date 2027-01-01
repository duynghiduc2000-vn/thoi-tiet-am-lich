package com.mrwind.vn

import android.graphics.*
import java.util.Calendar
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
    fun road(today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
             daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        val rain = isRain(wx)
        val night = sky.period == 3
        background(cv, today, minute, wx, sky)
        highway(cv, night)
        tree(cv, 326f, 141f, 1f, mai, daysToTet)
        tree(cv, 118f, 140f, .42f, mai, daysToTet)
        if (night || rain) {
            poly(cv, 0x55FFE58A, 233f, 116f, 318f, 132f, 318f, 157f, 233f, 123f)
        }
        // vệt gió phía sau xe
        val wind = if (night) 0x66FFF0C8 else 0x553A1F14
        stroke(cv, 92f, 118f, 128f, 118f, 1.5f, wind)
        stroke(cv, 80f, 130f, 122f, 130f, 1.5f, wind)
        stroke(cv, 100f, 142f, 130f, 142f, 1.5f, wind)
        bike(cv, 140f, 152f, 1.08f, rider = true, raincoat = rain, lamp = night || rain)
        rain(cv, wx)
        progressBar(cv, progress)
    }

    /** Ghé quán ăn (11h-13h): không có xe chạy trên đường. */
    @Synchronized
    fun eatery(today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
               daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        background(cv, today, minute, wx, sky)
        rect(cv, 0f, 148f, 360f, 180f, 0xFFB99A73.toInt())
        tree(cv, 138f, 150f, .6f, mai, daysToTet)
        restaurant(cv)
        bike(cv, 52f, 158f, .72f, rider = false, raincoat = false, lamp = false)
        rain(cv, wx)
        progressBar(cv, progress)
    }

    /** Ngủ nhà nghỉ (22h-6h). */
    @Synchronized
    fun lodge(today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky,
              daysToTet: Int, progress: Float): Bitmap = frame { cv ->
        val wx = SkyWeather.of(weatherCode)
        background(cv, today, minute, wx, sky)
        rect(cv, 0f, 148f, 360f, 180f, 0xFF2B2740.toInt())
        tree(cv, 142f, 150f, .6f, mai, daysToTet)
        motel(cv, dawn = sky.period != 3)
        bike(cv, 52f, 158f, .72f, rider = false, raincoat = false, lamp = false)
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

    private fun background(cv: Canvas, today: Calendar, minute: Int, wx: SkyWeather, sky: SkyTime.Sky) {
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
        // cột cây số
        rect(cv, 58f, 124f, 70f, 140f, 0xFFF4EFE4.toInt(), 2f)
        rect(cv, 58f, 124f, 70f, 129f, RED, 2f)
        label(cv, "QUÊ", 64f, 137f, 6f, INK)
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
        // Càng gần Tết nụ càng nở nhiều
        val place = Random(5)
        for (i in 0 until 26) {
            val b = branches[i % branches.size]
            val t = .4f + .6f * place.nextFloat()
            val fx = x + (b[0] + (b[2] - b[0]) * t + place.nextFloat() * 10f - 5f) * s
            val fy = base + (b[1] + (b[3] - b[1]) * t + place.nextFloat() * 10f - 5f) * s
            val bloomAt = 1 + (i * 37) % DuongVeSeason.OPEN_DAYS
            if (daysToTet <= bloomAt) FlowerArt.flower(cv, fx, fy, 4.4f * s, mai, i * 23f)
            else FlowerArt.bud(cv, fx, fy, 1.9f * s, mai)
        }
    }

    // ---------- Xe máy và người ----------
    /** (x, ground): đuôi xe và mặt đất; xe hướng sang phải, ở tỉ lệ 1 dài khoảng 90. */
    private fun bike(cv: Canvas, x: Float, ground: Float, s: Float, rider: Boolean, raincoat: Boolean, lamp: Boolean) {
        cv.save()
        cv.translate(x, ground)
        cv.scale(s, s)
        oval(cv, 2f, -3f, 90f, 3f, 0x44000000)

        cargo(cv)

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
        circle(cv, 76f, -38.5f, 3.6f, if (lamp) 0xFFFFF3A0.toInt() else 0xFFE6EEF5.toInt())
        stroke(cv, 66f, -45f, 69f, -53f, 1.2f, INK)
        oval(cv, 66f, -57f, 73f, -52f, 0xFFB9C0CA.toInt())

        if (rider) rider(cv, raincoat)
        cv.restore()
    }

    /** Quà Tết cột sau xe: hộp bánh chưng, túi quà, cành đào. */
    private fun cargo(cv: Canvas) {
        stroke(cv, 2f, -30f, 20f, -30f, 2.5f, INK)
        line.color = WOOD
        line.strokeWidth = 1.6f
        cv.drawPath(Path().apply { moveTo(8f, -42f); quadTo(2f, -66f, -12f, -68f) }, line)
        cv.drawPath(Path().apply { moveTo(5f, -52f); quadTo(-6f, -50f, -12f, -54f) }, line)
        for ((fx, fy) in listOf(-12f to -68f, -4f to -64f, -12f to -54f, 1f to -57f, -2f to -49f)) {
            FlowerArt.flower(cv, fx, fy, 3.6f, false, fx * 7f)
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

    // ---------- Quán ăn ----------
    private fun restaurant(cv: Canvas) {
        // tường, cột
        rect(cv, 170f, 78f, 348f, 156f, 0xFFF3D9A4.toInt())
        rect(cv, 170f, 132f, 348f, 156f, 0xFFD9AE6E.toInt())
        for (x in floatArrayOf(170f, 343f)) rect(cv, x, 78f, x + 5f, 156f, WOOD)
        // mái ngói
        poly(cv, 0xFF9E3A28.toInt(), 160f, 80f, 182f, 56f, 336f, 56f, 358f, 80f)
        var x = 188f
        while (x < 336f) {
            stroke(cv, x, 59f, x + (x - 259f) * .14f, 78f, 1.2f, 0xFFC0573C.toInt())
            x += 10f
        }
        stroke(cv, 182f, 56f, 336f, 56f, 3f, 0xFF5A2418.toInt())
        // mái hiên sọc lượn
        var i = 0
        var ax = 166f
        while (ax < 352f) {
            val c = if (i % 2 == 0) RED else CREAM
            rect(cv, ax, 80f, ax + 15.5f, 90f, c)
            oval(cv, ax, 85f, ax + 15.5f, 95f, c)
            ax += 15.5f
            i++
        }
        // bảng hiệu
        rect(cv, 206f, 60f, 312f, 77f, DARK_RED, 3f)
        rect(cv, 208f, 62f, 310f, 75f, 0xFF7A2A1C.toInt(), 2f)
        label(cv, "QUÁN CƠM PHỞ", 259f, 72.5f, 9.5f, 0xFFFFE08A.toInt())
        // đèn lồng
        for (lx in floatArrayOf(181f, 336f)) lantern(cv, lx, 104f, 95f)
        // bảng thực đơn
        rect(cv, 189f, 98f, 210f, 120f, 0xFF2F4A3A.toInt(), 2f)
        label(cv, "PHỞ", 199.5f, 107f, 7f, CREAM)
        label(cv, "CƠM", 199.5f, 117f, 7f, CREAM)
        // quầy, nồi phở bốc khói
        rect(cv, 280f, 128f, 343f, 156f, 0xFF8A5230.toInt(), 2f)
        rect(cv, 277f, 125f, 346f, 130f, 0xFF6B3A24.toInt(), 2f)
        rect(cv, 318f, 108f, 340f, 125f, 0xFFB9C0CA.toInt(), 3f)
        rect(cv, 316f, 105f, 342f, 110f, 0xFFDDE2E8.toInt(), 2f)
        steam(cv, 324f, 102f)
        steam(cv, 334f, 101f)
        // cô chủ quán
        sitter(cv, 298f, 126f, 0xFF8A3F6B.toInt(), bun = true)
        stroke(cv, 305f, 118f, 318f, 114f, 4f, 0xFF8A3F6B.toInt())
        circle(cv, 319f, 113.5f, 2.4f, SKIN)
        // khách: ghế đẩu, bàn, tô phở
        rect(cv, 207f, 144f, 229f, 148f, 0xFF2E6BAF.toInt(), 1.5f)
        stroke(cv, 209f, 147f, 207f, 156f, 2.5f, 0xFF2E6BAF.toInt())
        stroke(cv, 227f, 147f, 229f, 156f, 2.5f, 0xFF2E6BAF.toInt())
        stroke(cv, 220f, 143f, 236f, 145f, 7f, 0xFF2C4470.toInt())
        stroke(cv, 236f, 145f, 237f, 156f, 6f, 0xFF2C4470.toInt())
        sitter(cv, 218f, 144f, 0xFF2F7A7E.toInt(), bun = false)
        stroke(cv, 225f, 128f, 242f, 132f, 4.5f, 0xFF3E9498.toInt())
        circle(cv, 243f, 132f, 2.5f, SKIN)
        stroke(cv, 241f, 131f, 257f, 126f, 1f, WOOD)
        stroke(cv, 242f, 133f, 258f, 128f, 1f, WOOD)
        rect(cv, 238f, 140f, 276f, 144f, WOOD, 1.5f)
        stroke(cv, 243f, 144f, 241f, 156f, 2.5f, WOOD)
        stroke(cv, 271f, 144f, 273f, 156f, 2.5f, WOOD)
        fill.color = 0xFFF8F6F0.toInt()
        cv.drawArc(244f, 123f, 268f, 141f, 0f, 180f, true, fill)
        stroke(cv, 245f, 132.5f, 267f, 132.5f, 1.4f, 0xFF2E6BAF.toInt())
        steam(cv, 251f, 129f)
        steam(cv, 261f, 128f)
        circle(cv, 272f, 138f, 2.5f, 0xFFD7261E.toInt())
        // mũ bảo hiểm để trên ghế
        fill.color = GOLD
        cv.drawArc(186f, 139f, 202f, 155f, 180f, 180f, true, fill)
        rect(cv, 185f, 147f, 203f, 149f, WOOD)
        stroke(cv, 188f, 149f, 187f, 156f, 2f, WOOD)
        stroke(cv, 200f, 149f, 201f, 156f, 2f, WOOD)
    }

    /** Người ngồi, (x, y) = hông. */
    private fun sitter(cv: Canvas, x: Float, y: Float, dress: Int, bun: Boolean) {
        fill.color = dress
        cv.drawPath(Path().apply {
            moveTo(x - 9f, y + 2f)
            cubicTo(x - 11f, y - 22f, x + 11f, y - 22f, x + 10f, y + 2f)
            close()
        }, fill)
        circle(cv, x + 1f, y - 24f, 8f, INK)
        circle(cv, x + 2.5f, y - 22.5f, 6.6f, SKIN)
        if (bun) circle(cv, x - 6f, y - 27f, 3.6f, INK)
        circle(cv, x + 5f, y - 23.5f, .9f, INK)
        line.color = 0xFF9A3A28.toInt()
        line.strokeWidth = .9f
        cv.drawArc(x + 1f, y - 23f, x + 7f, y - 19f, 20f, 120f, false, line)
    }

    private fun steam(cv: Canvas, x: Float, y: Float) {
        line.color = 0xB3FFFFFF.toInt()
        line.strokeWidth = 1.5f
        cv.drawPath(Path().apply { moveTo(x, y); cubicTo(x - 5f, y - 5f, x + 5f, y - 8f, x, y - 14f) }, line)
    }

    private fun lantern(cv: Canvas, x: Float, y: Float, from: Float) {
        circle(cv, x, y, 12f, 0x33FFB347)
        stroke(cv, x, from, x, y + 13f, 1f, GOLD)
        oval(cv, x - 7f, y - 7f, x + 7f, y + 7f, 0xFFE8432F.toInt())
        rect(cv, x - 3.5f, y - 8.5f, x + 3.5f, y - 6f, GOLD)
        rect(cv, x - 3.5f, y + 6f, x + 3.5f, y + 8.5f, GOLD)
    }

    // ---------- Nhà nghỉ ----------
    private fun motel(cv: Canvas, dawn: Boolean) {
        val wall = if (dawn) 0xFF9A86A8.toInt() else 0xFF6D5A80.toInt()
        // khối nhà 2 tầng, mái
        rect(cv, 180f, 66f, 336f, 156f, wall)
        rect(cv, 180f, 106f, 336f, 111f, 0xFF4A3A5C.toInt())
        poly(cv, 0xFF4A2438.toInt(), 170f, 68f, 192f, 50f, 324f, 50f, 346f, 68f)
        stroke(cv, 192f, 50f, 324f, 50f, 3f, 0xFF2E1424.toInt())
        // bảng neon
        rect(cv, 214f, 53f, 302f, 71f, 0x33FF5A7A, 6f)
        rect(cv, 217f, 55f, 299f, 69f, DARK_RED, 4f)
        line.color = 0xFFFF7A9C.toInt()
        line.strokeWidth = 1.2f
        cv.drawRoundRect(219f, 57f, 297f, 67f, 3f, 3f, line)
        label(cv, "NHÀ NGHỈ", 258f, 65.5f, 9.5f, 0xFFFFE08A.toInt())
        // cửa sổ tầng trên: một phòng có người ngủ, đèn ngủ vàng
        window(cv, 190f, 76f, lit = true)
        rect(cv, 192f, 93f, 226f, 100f, 0xFF3E9498.toInt(), 3f)
        rect(cv, 192f, 90f, 202f, 95f, 0xFFF8F6F0.toInt(), 2f)
        circle(cv, 199f, 89f, 4.5f, SKIN)
        circle(cv, 198f, 87.5f, 4f, INK)
        circle(cv, 199.5f, 90f, 3.4f, SKIN)
        label(cv, "z z Z", 214f, 86f, 7f, 0xFF7A2A1C.toInt())
        window(cv, 240f, 76f, lit = false)
        window(cv, 290f, 76f, lit = dawn)
        // lan can
        rect(cv, 184f, 101f, 332f, 103f, 0xFFCFC3DA.toInt())
        var x = 188f
        while (x < 332f) {
            stroke(cv, x, 102f, x, 109f, 1f, 0xFFCFC3DA.toInt())
            x += 8f
        }
        // tầng trệt: mái che, cửa kính, quầy lễ tân
        poly(cv, RED, 232f, 120f, 240f, 112f, 280f, 112f, 288f, 120f)
        rect(cv, 240f, 120f, 280f, 156f, 0xFF3A2432.toInt())
        rect(cv, 243f, 123f, 277f, 156f, 0xFFFFD88A.toInt())
        stroke(cv, 260f, 123f, 260f, 156f, 2f, 0xFF3A2432.toInt())
        rect(cv, 246f, 140f, 257f, 156f, 0xFF8A5230.toInt())
        circle(cv, 251.5f, 134f, 3.6f, INK)
        circle(cv, 256f, 140f, 0.1f, INK)
        window(cv, 190f, 120f, lit = false)
        window(cv, 292f, 120f, lit = true)
        label(cv, "PHÒNG TRỐNG", 314.5f, 152f, 5.6f, CREAM)
        lantern(cv, 230f, 128f, 120f)
        // chậu cây, đèn đường
        for (px in floatArrayOf(232f, 288f)) {
            circle(cv, px, 147f, 6f, LEAF)
            circle(cv, px - 3f, 144f, 3.5f, 0xFF4F9A48.toInt())
            poly(cv, 0xFFB5662F.toInt(), px - 5f, 149f, px + 5f, 149f, px + 3.5f, 156f, px - 3.5f, 156f)
        }
        stroke(cv, 348f, 156f, 348f, 88f, 2.4f, INK)
        stroke(cv, 348f, 88f, 340f, 86f, 2f, INK)
        poly(cv, 0x33FFE58A, 340f, 88f, 318f, 156f, 356f, 156f)
        circle(cv, 340f, 88f, 4f, 0xFFFFE9A0.toInt())
    }

    private fun window(cv: Canvas, x: Float, y: Float, lit: Boolean) {
        rect(cv, x - 2f, y - 2f, x + 40f, y + 28f, 0xFF3A2432.toInt(), 3f)
        rect(cv, x, y, x + 38f, y + 26f, if (lit) 0xFFFFD66B.toInt() else 0xFF2B2A4A.toInt(), 2f)
        if (lit) {
            poly(cv, 0xFFD9624A.toInt(), x, y, x + 9f, y, x, y + 18f)
            poly(cv, 0xFFD9624A.toInt(), x + 38f, y, x + 29f, y, x + 38f, y + 18f)
        } else {
            stroke(cv, x + 19f, y, x + 19f, y + 26f, 1.2f, 0xFF6A6A92.toInt())
            stroke(cv, x + 5f, y + 16f, x + 14f, y + 5f, 1f, 0x558890C0)
        }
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
