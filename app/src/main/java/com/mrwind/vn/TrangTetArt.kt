package com.mrwind.vn

import android.graphics.*
import java.util.Calendar
import kotlin.random.Random

/** Tranh cắt giấy widget "Trăng Tết", hệ tọa độ 360x180 (vẽ gấp đôi). Nửa trái để trống cho chữ. */
internal object TrangTetArt {
    private const val FLOWERS = 26
    private const val INK = 0xFF4A0810.toInt()
    private const val DARK = 0xFF3A060C.toInt()
    private const val CREAM = 0xFFFFE3A3.toInt()
    private const val GOLD = 0xFFFFC93C.toInt()
    private const val RIM = 0xE6FFC96B.toInt()
    private const val RED = 0xFFC92A20.toInt()
    private const val STRAW = 0xFFE8B45A.toInt()
    private const val NON = 1   // nón lá
    private const val KHAN = 2  // khăn đóng
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private class Season(val daysLeft: Int?, val since: Int?, val year: Int)

    private fun seasonOf(today: Calendar): Season {
        val c = (today.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12) }
        for (i in 0..29) {
            val l = LunarCalendar.convertSolarToLunar(
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
            )
            if (!l.isLeap && l.month == 1 && l.day == 1) return Season(null, i, c.get(Calendar.YEAR))
            c.add(Calendar.DAY_OF_MONTH, -1)
        }
        val left = TetCountdown.daysToTet(today, TetCountdown.BLOOM_DAYS)
        val tet = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, left ?: 0) }
        return Season(left, null, tet.get(Calendar.YEAR))
    }

    @Synchronized
    fun render(today: Calendar, minute: Int, weatherCode: Int, mai: Boolean, sky: SkyTime.Sky, rounded: Boolean = true): Bitmap {
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(2f, 2f)
        if (rounded) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 22f, 22f, Path.Direction.CW) })

        val wx = SkyWeather.of(weatherCode)
        val rainy = wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM
        val season = seasonOf(today)
        val since = season.since
        val daytime = minute in 360 until 1080
        val awake = minute in 360 until 1380
        val tetDays = since != null && since < 10
        val newYearsEve = (season.daysLeft == 1 && minute >= 1080) || (since == 0 && minute < 60)
        val people = awake || newYearsEve

        val lunar = LunarCalendar.convertSolarToLunar(
            today.get(Calendar.DAY_OF_MONTH), today.get(Calendar.MONTH) + 1, today.get(Calendar.YEAR)
        )
        val month = if (lunar.isLeap) 0 else lunar.month
        val evening = minute in 1080 until 1380
        val night = sky.period == 3
        drawSky(cv, sky.period, awake, wx, lunar.day, sky.sunProgress(minute))
        if (newYearsEve || (tetDays && minute in 1080 until 1380)) fireworks(cv)

        // Đồi thoải suốt bề ngang, bên trái hạ thấp để không đè chữ; ban đêm sáng hơn cho bóng người nổi lên
        val ridge = Path().apply {
            moveTo(-10f, 173f); quadTo(80f, 170f, 150f, 154f); quadTo(195f, 134f, 240f, 146f); quadTo(300f, 158f, 370f, 140f)
        }
        if (night) { line.color = 0xFFC4472A.toInt(); line.strokeWidth = 1.2f; cv.drawPath(ridge, line) }
        fill.color = if (night) 0xFF8E1C22.toInt() else 0xFF6B0D14.toInt()
        cv.drawPath(Path(ridge).apply { lineTo(370f, 190f); lineTo(-10f, 190f); close() }, fill)

        val daySeed = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
        val rnd = Random(daySeed * 48 + minute / 30)
        withRim(cv, night) { cv ->
        // Tiễn ông Táo vẽ trên trời nên không cần mái hiên
        if (rainy && people && !(month == 12 && lunar.day == 23)) porch(cv)
        when {
            newYearsEve -> offering(cv)
            tetDays -> if (!people) teaSet(cv) else when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                0 -> greeting(cv)
                1 -> luckyMoney(cv)
                else -> lionDance(cv)
            }
            month == 12 && lunar.day == 23 && awake -> kitchenGods(cv)
            month == 8 && lunar.day in 14..15 && evening -> lanterns(cv)
            lunar.day == 15 && evening -> moonViewing(cv)
            month == 12 && lunar.day >= 27 && daytime -> when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                0 -> couplets(cv)
                1 -> sweep(cv)
                else -> flowerMarket(cv, mai)
            }
            season.daysLeft != null -> if (daytime) when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                0 -> wrapCakes(cv)
                1 -> washLeaves(cv)
                else -> kite(cv)
            } else cook(cv, fire = !rainy, people = people)
            else -> when {
                !people -> teaSet(cv)
                daytime && !rainy && rnd.nextBoolean() -> kite(cv)
                else -> tea(cv)
            }
        }
        }
        drawBranch(cv, season, mai)
        drawRain(cv, wx)
        return bmp
    }

    /** Buổi tối: viền vàng mảnh quanh người và đồ vật cho tách khỏi nền. */
    private fun withRim(cv: Canvas, night: Boolean, draw: (Canvas) -> Unit) {
        if (!night) {
            draw(cv)
            return
        }
        val layer = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        draw(Canvas(layer).apply { scale(2f, 2f) })
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = PorterDuffColorFilter(RIM, PorterDuff.Mode.SRC_IN) }
        cv.save()
        cv.scale(.5f, .5f) // tính theo điểm ảnh thật
        for (k in 0 until 8) {
            val a = Math.PI / 4 * k
            cv.drawBitmap(layer, 1.5f * Math.cos(a).toFloat(), 1.5f * Math.sin(a).toFloat(), rim)
        }
        cv.drawBitmap(layer, 0f, 0f, null)
        cv.restore()
        layer.recycle()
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

    /** Bình minh: mặt trời thấp, tia hướng lên. Ngày: mặt trời có tia + mây. Hoàng hôn: mặt trời cam hạ thấp sau đồi. Tối: trăng, quầng, sao. */
    private fun drawSky(cv: Canvas, period: Int, awake: Boolean, wx: SkyWeather, lunarDay: Int, sunT: Float) {
        val clear = wx.overcast < 0.45f
        // Mặt trời đi theo cung: mọc bên trái nửa phải của tranh, lên cao lúc trưa, lặn về phía phải
        val sx = 200f + 124f * sunT
        val sy = 136f - 44f * kotlin.math.sin(sunT * Math.PI).toFloat()
        when (period) {
            0 -> {
                cv.drawColor(if (clear) 0xFFD4472E.toInt() else 0xFFA8483E.toInt())
                circle(cv, sx, sy, 96f, 0xFFE0603A.toInt())
                circle(cv, sx, sy, 74f, 0xFFF08A52.toInt())
                for (k in 9..15) {
                    val a = Math.toRadians(22.5 * k)
                    val dx = Math.cos(a).toFloat()
                    val dy = Math.sin(a).toFloat()
                    stroke(cv, sx + 66f * dx, sy + 66f * dy, sx + 88f * dx, sy + 88f * dy, 4f, GOLD)
                }
                circle(cv, sx, sy, 56f, 0xFFFFD0A0.toInt())
                CloudArt.draw(cv, 178f, 70f, .6f, 0xFFFFC9B8.toInt())
                CloudArt.draw(cv, 340f, 104f, .65f, 0xFFFFC9B8.toInt())
            }
            1 -> {
                cv.drawColor(if (clear) 0xFFC92A20.toInt() else 0xFFA83A34.toInt())
                for (k in 0 until 16) {
                    val a = Math.toRadians(22.5 * k)
                    val dx = Math.cos(a).toFloat()
                    val dy = Math.sin(a).toFloat()
                    stroke(cv, sx + 70f * dx, sy + 70f * dy, sx + 86f * dx, sy + 86f * dy, 5f, GOLD)
                }
                circle(cv, sx, sy, 62f, 0xFFFFE066.toInt())
                for ((x, y) in listOf(178f to 58f, 340f to 108f)) {
                    val c = if (clear) 0xFFFFF4DA.toInt() else 0xFFD8CFCB.toInt()
                    CloudArt.draw(cv, x, y, .65f, c)
                }
            }
            2 -> {
                cv.drawColor(0xFFA52A22.toInt())
                circle(cv, sx, sy, 104f, 0xFFC4472A.toInt())
                circle(cv, sx, sy, 82f, 0xFFE4662C.toInt())
                circle(cv, sx, sy, 62f, 0xFFFFA53A.toInt())
            }
            else -> {
                cv.drawColor(if (awake) 0xFF5A0F18.toInt() else 0xFF33081A.toInt())
                circle(cv, 262f, 96f, 82f, if (awake) 0xFF6E1620.toInt() else 0xFF440C1E.toInt())
                circle(cv, 262f, 96f, 70f, if (awake) 0xFF8A2A2A.toInt() else 0xFF5A1526.toInt())
                // Trăng đúng pha theo ngày âm
                MoonPainter.draw(cv, 262f, 96f, 62f, lunarDay, if (awake) CREAM else 0xFFE8CF9A.toInt())
                if (clear) {
                    val star = Random(9)
                    repeat(40) {
                        val x = 150f + star.nextFloat() * 205f
                        val y = 6f + star.nextFloat() * 100f
                        val dx = x - 262f
                        val dy = y - 96f
                        if (dx * dx + dy * dy > 86f * 86f) circle(cv, x, y, 0.7f + star.nextFloat(), CREAM)
                    }
                }
            }
        }
    }

    private fun drawBranch(cv: Canvas, season: Season, mai: Boolean) {
        FlowerArt.limb(cv, 368f, 6f, 318f, 40f, 270f, 30f, 7.5f, 4f, DARK)
        FlowerArt.limb(cv, 270f, 30f, 232f, 22f, 196f, 14f, 4f, 1.5f, DARK)
        FlowerArt.limb(cv, 322f, 30f, 305f, 45f, 300f, 66f, 3.6f, 1.2f, DARK)
        FlowerArt.limb(cv, 262f, 29f, 262f, 16f, 254f, 6f, 3f, 1f, DARK)
        val spots = floatArrayOf(202f, 16f, 222f, 22f, 244f, 30f, 256f, 9f, 272f, 32f, 290f, 34f, 312f, 30f, 334f, 22f, 350f, 14f, 316f, 46f, 306f, 58f, 300f, 67f, 260f, 20f)
        val petal = if (mai) GOLD else 0xFFFF8FB0.toInt()
        val bud = if (mai) 0xFF9DB33A.toInt() else 0xFFE0607F.toInt()
        val place = Random(5)
        val timing = Random(season.year * 31)
        for (i in 0 until FLOWERS) {
            val k = (i % (spots.size / 2)) * 2
            val x = spots[k] + place.nextFloat() * 14f - 7f
            val y = spots[k + 1] + place.nextFloat() * 12f - 5f
            val bloomAt = 1 + timing.nextInt(TetCountdown.BLOOM_DAYS)
            val fallAt = 1 + timing.nextInt(29)
            val fallen = season.since != null && fallAt <= season.since
            val open = !fallen && (season.since != null || (season.daysLeft != null && season.daysLeft <= bloomAt))
            when {
                open -> FlowerArt.flower(cv, x, y, 6.2f, mai, i * 23f)
                fallen -> circle(cv, 190f + place.nextFloat() * 160f, 166f + place.nextFloat() * 10f, 2.4f, petal)
                else -> FlowerArt.bud(cv, x, y, 2.4f, mai)
            }
        }
    }

    // ---------- Bóng cắt giấy ----------
    /** (x, y) là chân. [dir] = tay đưa trái (-1) / phải (1) / giơ cao (2). [bun] = búi tóc, [hat] = NON / KHAN. */
    private fun figure(cv: Canvas, x: Float, y: Float, s: Float, dir: Int = 0, bun: Boolean = false, hat: Int = 0) {
        fill.color = INK
        cv.drawPath(Path().apply {
            moveTo(x - 17f * s, y); cubicTo(x - 16f * s, y - 50f * s, x + 16f * s, y - 50f * s, x + 17f * s, y); close()
        }, fill)
        circle(cv, x, y - 46f * s, 11f * s, INK)
        if (bun) circle(cv, x - 9f * s, y - 52f * s, 5.5f * s, INK)
        if (dir != 0) {
            val hx = x + (if (dir == -1) -28f else if (dir == 1) 28f else 22f) * s
            val hy = y - (if (dir == 2) 52f else 16f) * s
            stroke(cv, x, y - 28f * s, hx, hy, 6f * s, INK)
        }
        if (s >= 0.9f) { // cổ áo và tà áo dài
            stroke(cv, x - 5f * s, y - 35f * s, x, y - 31f * s, 1f, GOLD)
            stroke(cv, x, y - 31f * s, x + 6f * s, y - 2f, 0.9f, 0xFF9A2A34.toInt())
        }
        if (hat == NON) poly(cv, STRAW, x - 18f * s, y - 49f * s, x, y - 68f * s, x + 18f * s, y - 49f * s)
        if (hat == KHAN) rect(cv, x - 12f * s, y - 59f * s, x + 12f * s, y - 51f * s, 0xFFC4472A.toInt(), 3f)
    }

    private fun cake(cv: Canvas, x: Float, y: Float) {
        rect(cv, x - 8f, y - 6f, x + 8f, y + 6f, DARK, 2f)
        stroke(cv, x, y - 6f, x, y + 6f, 1.3f, CREAM)
        stroke(cv, x - 8f, y, x + 8f, y, 1.3f, CREAM)
    }

    private fun porch(cv: Canvas) {
        for (x in listOf(190f, 334f)) rect(cv, x - 2f, 68f, x + 2f, 160f, DARK)
        poly(cv, DARK, 176f, 76f, 200f, 54f, 324f, 54f, 348f, 76f)
    }

    private fun cook(cv: Canvas, fire: Boolean, people: Boolean) {
        if (people) {
            figure(cv, 212f, 160f, 1f, 1, bun = true)
            figure(cv, 314f, 160f, 1.05f, -1, hat = KHAN)
        }
        rect(cv, 244f, 110f, 280f, 148f, INK, 5f)
        rect(cv, 241f, 105f, 283f, 113f, INK, 3f)
        for (y in listOf(124f, 136f)) stroke(cv, 244f, y, 280f, y, 1.5f, CREAM)
        stroke(cv, 240f, 163f, 284f, 157f, 5f, DARK)
        stroke(cv, 240f, 157f, 284f, 163f, 5f, DARK)
        if (fire && people) {
            poly(cv, 0xFFFF8A24.toInt(), 245f, 160f, 244f, 143f, 252f, 151f, 260f, 132f, 268f, 147f, 275f, 141f, 278f, 160f)
            poly(cv, 0xFFFFD84D.toInt(), 253f, 160f, 263f, 143f, 270f, 160f)
        } else if (fire) {
            for (x in listOf(252f, 262f, 272f)) circle(cv, x, 159f, 2.8f, 0xFFFF6A24.toInt())
        }
        if (people) figure(cv, 293f, 166f, 0.65f)
    }

    private fun wrapCakes(cv: Canvas) {
        figure(cv, 215f, 160f, 1f, 1, bun = true)
        figure(cv, 309f, 160f, 1.05f, -1)
        figure(cv, 262f, 154f, 0.7f)
        oval(cv, 206f, 148f, 318f, 170f, DARK)
        for ((x, y) in listOf(240f to 154f, 284f to 156f, 284f to 144f)) cake(cv, x, y)
    }

    private fun washLeaves(cv: Canvas) {
        figure(cv, 222f, 162f, 1f, 1, hat = NON)
        figure(cv, 302f, 162f, 1f, -1, bun = true)
        oval(cv, 236f, 144f, 288f, 168f, DARK)
        oval(cv, 241f, 147f, 283f, 158f, 0xFF7FC4E8.toInt())
        for (dx in listOf(-13f, 0f, 13f)) oval(cv, 257f + dx, 147f, 267f + dx, 156f, 0xFF4F7D3A.toInt())
    }

    private fun kite(cv: Canvas) {
        figure(cv, 228f, 160f, 0.8f, 2, hat = NON)
        figure(cv, 274f, 160f, 0.7f, -1)
        figure(cv, 312f, 160f, 0.65f, 2)
        stroke(cv, 246f, 118f, 200f, 64f, 0.8f, INK)
        poly(cv, 0xFFFFF4DA.toInt(), 200f, 42f, 215f, 59f, 200f, 82f, 185f, 59f)
        stroke(cv, 200f, 82f, 192f, 100f, 1.4f, CREAM)
    }

    // ---------- Cảnh theo ngày âm ----------
    /** 23 tháng Chạp: ông Táo cưỡi cá chép về trời, cả nhà tiễn. */
    private fun kitchenGods(cv: Canvas) {
        for ((x, y) in listOf(190f to 78f, 262f to 122f, 332f to 68f)) CloudArt.draw(cv, x, y, .6f, 0xFFFFF4DA.toInt())
        cv.save()
        cv.translate(0f, 8f)
        fill.color = 0xFFE23A1E.toInt()
        cv.drawPath(Path().apply {
            moveTo(228f, 88f); cubicTo(242f, 62f, 288f, 62f, 302f, 84f); lineTo(326f, 68f); lineTo(320f, 90f)
            lineTo(328f, 108f); lineTo(302f, 96f); cubicTo(284f, 116f, 244f, 114f, 228f, 88f); close()
        }, fill)
        circle(cv, 242f, 84f, 4f, CREAM)
        circle(cv, 243f, 84f, 2f, DARK)
        for (x in listOf(262f, 274f)) stroke(cv, x, 82f, x + 5f, 96f, 1.6f, GOLD)
        figure(cv, 268f, 78f, 0.55f, 2, hat = KHAN)
        cv.restore()
        figure(cv, 214f, 166f, 0.8f, 2, bun = true)
        figure(cv, 320f, 166f, 0.8f, -1, hat = KHAN)
    }

    /** Đêm Giao thừa: mâm cúng ngoài sân. */
    private fun offering(cv: Canvas) {
        rect(cv, 226f, 128f, 302f, 136f, RED, 2f)
        for (x in listOf(234f, 293f)) rect(cv, x - 2.5f, 134f, x + 2.5f, 164f, RED)
        poly(cv, STRAW, 240f, 128f, 246f, 117f, 254f, 114f, 262f, 117f, 268f, 128f) // xôi
        rect(cv, 271f, 114f, 286f, 128f, 0xFF6FA04A.toInt()) // bánh chưng
        stroke(cv, 271f, 121f, 286f, 121f, 1f, CREAM)
        stroke(cv, 279f, 114f, 279f, 128f, 1f, CREAM)
        rect(cv, 292f, 116f, 298f, 128f, 0xFFE23A1E.toInt(), 2f)
        for (x in listOf(245f, 254f, 263f)) { // nhang
            stroke(cv, x, 114f, x, 96f, 1f, GOLD)
            circle(cv, x, 95f, 1.8f, 0xFFFF8A24.toInt())
        }
        figure(cv, 200f, 166f, 1f, 1, hat = KHAN)
        figure(cv, 328f, 166f, 0.95f, -1, bun = true)
    }

    private fun couplets(cv: Canvas) {
        rect(cv, 238f, 92f, 294f, 164f, DARK)
        rect(cv, 245f, 82f, 287f, 91f, RED, 2f)
        for (x in listOf(228f, 296f)) {
            rect(cv, x, 94f, x + 8f, 142f, RED, 1f)
            for (y in listOf(102f, 112f, 122f, 132f)) circle(cv, x + 4f, y, 2f, GOLD)
        }
        figure(cv, 206f, 164f, 1f, 1, bun = true)
        figure(cv, 326f, 164f, 1f, -1, hat = KHAN)
        figure(cv, 268f, 166f, 0.65f)
    }

    private fun sweep(cv: Canvas) {
        figure(cv, 220f, 162f, 1f, 1, hat = NON)
        stroke(cv, 248f, 146f, 262f, 161f, 2.5f, STRAW)
        poly(cv, STRAW, 260f, 156f, 278f, 163f, 258f, 170f)
        figure(cv, 308f, 162f, 1f, -1, bun = true)
        rect(cv, 274f, 130f, 282f, 142f, CREAM, 3f) // khăn lau
        figure(cv, 342f, 166f, 0.65f, 2)
    }

    private fun flowerMarket(cv: Canvas, mai: Boolean) {
        for ((x, s) in listOf(262f to 1f, 338f to 0.75f)) {
            poly(cv, DARK, x - 14f * s, 164f - 20f * s, x + 14f * s, 164f - 20f * s, x + 9f * s, 164f, x - 9f * s, 164f)
            stroke(cv, x, 164f - 20f * s, x, 164f - 58f * s, 2.5f, DARK)
            for ((dx, dy) in listOf(-13f to 40f, 12f to 44f, 0f to 60f)) {
                stroke(cv, x, 164f - 30f * s, x + dx * s, 164f - dy * s, 1.5f, DARK)
                FlowerArt.flower(cv, x + dx * s, 164f - dy * s, 5.5f * s, mai, dx * 7f)
            }
        }
        figure(cv, 208f, 164f, 1f, 1, hat = NON)
        figure(cv, 306f, 164f, 0.9f, -1, bun = true)
    }

    /** Trung thu: rước đèn ông sao. */
    private fun lanterns(cv: Canvas) {
        for ((x, s) in listOf(205f to 0.75f, 257f to 0.65f, 308f to 0.75f)) {
            figure(cv, x, 164f, s, 2)
            val lx = x + 22f * s
            val ly = 164f - 66f * s
            stroke(cv, lx, 164f - 50f * s, lx, ly, 1.5f, STRAW)
            circle(cv, lx, ly, 13f, 0x55FFC93C)
            val star = FloatArray(20)
            for (k in 0 until 10) {
                val a = Math.toRadians(36.0 * k - 90)
                val r = if (k % 2 == 0) 11f else 4.5f
                star[k * 2] = lx + r * Math.cos(a).toFloat()
                star[k * 2 + 1] = ly + r * Math.sin(a).toFloat()
            }
            poly(cv, 0xFFFF5A36.toInt(), *star)
            circle(cv, lx, ly, 3f, GOLD)
        }
    }

    /** Rằm: ngắm trăng, bày bánh trái. */
    private fun moonViewing(cv: Canvas) {
        figure(cv, 212f, 163f, 1f, 2, bun = true)
        figure(cv, 312f, 163f, 1.05f, -1, hat = KHAN)
        figure(cv, 288f, 166f, 0.65f, 2)
        rect(cv, 234f, 150f, 272f, 157f, DARK, 3f)
        for (x in listOf(244f, 253f, 262f)) circle(cv, x, 147f, 4.5f, STRAW)
    }

    private fun teaSet(cv: Canvas) {
        rect(cv, 232f, 147f, 292f, 156f, DARK, 3f)
        for (x in listOf(238f, 286f)) rect(cv, x - 2f, 154f, x + 2f, 164f, DARK)
        oval(cv, 251f, 131f, 273f, 149f, INK)
        stroke(cv, 271f, 139f, 280f, 133f, 3f, INK)
        for (x in listOf(241f, 283f)) rect(cv, x - 4f, 141f, x + 4f, 148f, INK, 2f)
    }

    private fun tea(cv: Canvas) {
        figure(cv, 214f, 162f, 1f, 1, bun = true)
        figure(cv, 310f, 162f, 1.05f, -1, hat = KHAN)
        teaSet(cv)
    }

    private fun greeting(cv: Canvas) {
        figure(cv, 218f, 162f, 1f, bun = true, hat = KHAN)
        figure(cv, 258f, 162f, 1.05f, 1)
        figure(cv, 310f, 162f, 1f, -1)
        figure(cv, 285f, 166f, 0.65f)
    }

    private fun luckyMoney(cv: Canvas) {
        figure(cv, 225f, 162f, 1.05f, 1, bun = true)
        figure(cv, 281f, 164f, 0.72f, -1)
        figure(cv, 317f, 164f, 0.65f, 2)
        for ((x, y) in listOf(256f to 145f, 331f to 126f)) {
            rect(cv, x - 4f, y - 7f, x + 4f, y + 7f, 0xFFC92A20.toInt(), 1.5f)
            circle(cv, x, y, 2.2f, GOLD)
        }
    }

    private fun lionDance(cv: Canvas) {
        for (x in listOf(250f, 265f, 292f, 308f)) stroke(cv, x, 140f, x, 162f, 7f, INK)
        oval(cv, 242f, 112f, 318f, 148f, INK)
        for (x in listOf(262f, 280f, 298f)) circle(cv, x, 141f, 7f, GOLD)
        circle(cv, 238f, 112f, 24f, INK)
        circle(cv, 238f, 88f, 6f, GOLD)
        for (x in listOf(228f, 248f)) {
            circle(cv, x, 107f, 7f, CREAM)
            circle(cv, x, 108f, 3.5f, DARK)
        }
        rect(cv, 220f, 120f, 256f, 129f, GOLD, 4f)
        figure(cv, 330f, 164f, 0.7f, 2)
    }

    private fun fireworks(cv: Canvas) {
        for ((c, color) in listOf((176f to 46f) to GOLD, (342f to 72f) to 0xFFFF8FB0.toInt())) {
            val (x, y) = c
            for (k in 0 until 12) {
                val a = Math.toRadians(30.0 * k)
                val dx = Math.cos(a).toFloat()
                val dy = Math.sin(a).toFloat()
                stroke(cv, x + 6f * dx, y + 6f * dy, x + 17f * dx, y + 17f * dy, 1.8f, color)
            }
        }
    }

    private fun drawRain(cv: Canvas, wx: SkyWeather) {
        val (count, dx, dy) = when (wx) {
            SkyWeather.DRIZZLE -> Triple(60, -1f, 4f)
            SkyWeather.RAIN, SkyWeather.STORM -> Triple(60, -3f, 11f)
            SkyWeather.SNOW -> Triple(40, 0f, 0.5f)
            else -> return
        }
        val rnd = Random(3)
        repeat(count) {
            val x = rnd.nextFloat() * 370f
            val y = rnd.nextFloat() * 175f
            stroke(cv, x, y, x + dx, y + dy, if (wx == SkyWeather.SNOW) 2f else 0.8f, 0x99DBEAFF.toInt())
        }
    }
}
