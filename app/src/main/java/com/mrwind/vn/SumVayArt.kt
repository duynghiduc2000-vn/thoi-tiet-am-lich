package com.mrwind.vn

import android.graphics.*
import java.util.Calendar
import kotlin.random.Random

/**
 * Tranh tĩnh widget "Sum vầy", hệ tọa độ 360x180 (vẽ gấp đôi). Nửa trái để trống cho vòng tròn giờ.
 * 60 ngày trước Tết: ban ngày gói bánh / rửa lá / trẻ chơi; 18h-23h nấu bánh (mưa thì tắt lửa);
 * 23h-6h không người (trừ Giao Thừa). Mùng 1..10: chúc Tết / múa lân / lì xì, tối có pháo hoa. Còn lại: chậu hoa, uống trà / thả diều.
 */
internal object SumVayArt {
    private const val FLOWERS = 44
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private const val GOLD = 0xFFF4C04E.toInt()
    private const val RED = 0xFFC93A2A.toInt()
    private const val GREEN = 0xFF4F7D3A.toInt()
    private const val PURPLE = 0xFF5A3D8A.toInt()
    private const val TEAL = 0xFF3F8A70.toInt()
    private const val ORANGE = 0xFFE5A23F.toInt()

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
        if (rounded) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 20f, 20f, Path.Direction.CW) })

        val wx = SkyWeather.of(weatherCode)
        val rainy = wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM
        val season = seasonOf(today)
        val daytime = minute in 360 until 1080

        drawBackground(cv, sky, wx, today, sky.sunProgress(minute))
        // Pháo hoa: tối Đêm Giao Thừa (kéo sang 1h sáng Mùng 1) và tối Mùng 1..10 (18h-23h), mưa vẫn bắn
        val evening = minute in 1080 until 1380
        val newYearsEve = (season.daysLeft == 1 && minute >= 1080) || (season.since == 0 && minute < 60)
        if (newYearsEve || (evening && season.since != null && season.since < 10)) fireworks(cv)

        drawTree(cv, 322f, 170f, 1f, season, mai, 0)

        val daySeed = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
        val rnd = Random(daySeed * 48 + minute / 30) // đổi cảnh mỗi 30 phút
        val since = season.since
        val awake = minute in 360 until 1380

        when {
            since != null && since < 10 -> {
                if (awake || (since == 0 && minute < 60)) {
                    if (rainy) porch(cv)
                    // mưa thì không múa lân ngoài sân
                    when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                        0 -> greeting(cv)
                        1 -> luckyMoney(cv)
                        else -> lionDance(cv)
                    }
                } else {
                    drawTree(cv, 205f, 172f, 0.5f, season, mai, 1)
                }
            }
            season.daysLeft != null -> {
                val people = awake || season.daysLeft == 1
                if (rainy && people) porch(cv)
                if (daytime) {
                    when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                        0 -> wrapCakes(cv)
                        1 -> washLeaves(cv)
                        else -> kidsPlaying(cv)
                    }
                } else {
                    cookCakes(cv, fire = !rainy, people = people)
                }
            }
            else -> {
                // Ngoài mùa Tết: chậu hoa phía sau, 6h-23h có người uống trà / trẻ thả diều
                drawTree(cv, 162f, 160f, 0.45f, season, mai, 1)
                drawTree(cv, 282f, 160f, 0.4f, season, mai, 2)
                if (awake) {
                    if (rainy) porch(cv)
                    // thả diều chỉ khi ban ngày, không mưa
                    if (daytime && !rainy && rnd.nextBoolean()) kidsPlaying(cv) else teaTime(cv)
                } else {
                    drawTree(cv, 222f, 174f, 0.6f, season, mai, 3)
                }
            }
        }
        drawRain(cv, wx)
        return bmp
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

    // ---------- Nền ----------
    private fun drawBackground(cv: Canvas, time: SkyTime.Sky, wx: SkyWeather, today: Calendar, sunT: Float) {
        val period = time.period
        val sky = arrayOf(
            intArrayOf(0xFF7FB6E8.toInt(), 0xFFFFD9B0.toInt()),
            intArrayOf(0xFF2F86D6.toInt(), 0xFFA9D8F5.toInt()),
            intArrayOf(0xFF48286E.toInt(), 0xFFF79A5E.toInt()),
            intArrayOf(0xFF3A1220.toInt(), 0xFF6E1F27.toInt())
        )[period]
        fill.color = Color.BLACK
        fill.color = -0x1 // độ đục của màu trước đó làm mờ cả dải chuyển màu
        fill.shader = LinearGradient(0f, 0f, 0f, 150f, sky[0], sky[1], Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 360f, 180f, fill)
        fill.shader = null

        if (wx.overcast < 0.45f) {
            if (period == 3) {
                circle(cv, 206f, 38f, 22f, 0x18FFF0C0)
                circle(cv, 206f, 38f, 16f, 0x22FFF0C0)
                MoonPainter.draw(cv, 206f, 38f, 11f, MoonPainter.lunarDayOf(today), 0xFFF6F0D4.toInt())
            } else {
                // Mặt trời đi theo cung từ lúc mọc đến lúc lặn
                val x = 175f + 145f * sunT
                val y = 80f - 48f * kotlin.math.sin(sunT * Math.PI).toFloat()
                circle(cv, x, y, 20f, 0x33FFE9A0)
                circle(cv, x, y, 11f, 0xFFFFF0A8.toInt())
            }
        }
        val cloudColor = if (period == 3) 0x668890B0 else if (wx.overcast >= 0.6f) 0xDD9AA3B8.toInt() else 0xD9FFFFFF.toInt()
        CloudArt.draw(cv, 164f, 50f, .8f, cloudColor)
        if (wx != SkyWeather.CLEAR) CloudArt.draw(cv, 322f, 40f, .9f, cloudColor)

        // Mái ngói cong, cửa sổ và câu đối
        val lit = time.lampsOn
        // Tường vàng đất, mái xanh đậm khi tối (ngói đỏ ban ngày) để nhà nổi trên trời đỏ sẫm
        val dusk = period >= 2
        val wall = if (dusk) 0xFFB9824A.toInt() else 0xFFE0A860.toInt()
        val roof = if (dusk) 0xFF223C52.toInt() else 0xFF8A3A28.toInt()
        val tile = if (dusk) 0xFF41627A.toInt() else 0xFFB8583A.toInt()
        val rim = if (dusk) 0xFFF0C274.toInt() else 0xFF5A2418.toInt()
        for ((x, top) in listOf(146f to 108f, 196f to 118f, 248f to 96f, 308f to 112f)) {
            rect(cv, x - 23f, top, x + 23f, 150f, wall)
            rect(cv, x - 23f, top, x + 23f, top + 7f, 0x33000000) // bóng mái
            rect(cv, x - 23f, 143f, x + 23f, 150f, 0xFF8A5A3A.toInt()) // chân tường
            fill.color = roof
            cv.drawPath(Path().apply {
                moveTo(x - 32f, top + 4f)
                cubicTo(x - 21f, top - 3f, x - 19f, top - 9f, x - 13f, top - 14f)
                lineTo(x + 13f, top - 14f)
                cubicTo(x + 19f, top - 9f, x + 21f, top - 3f, x + 32f, top + 4f)
                close()
            }, fill)
            var tx = x - 17f
            while (tx <= x + 17f) { stroke(cv, tx, top - 11f, tx - 2f, top + 2f, 1f, tile); tx += 5f }
            stroke(cv, x - 13f, top - 14f, x + 13f, top - 14f, 2.2f, rim) // bờ nóc
            stroke(cv, x - 31f, top + 4f, x + 31f, top + 4f, 1.2f, rim)   // diềm mái
            if (lit) circle(cv, x, top + 20f, 13f, 0x33FFB050)
            rect(cv, x - 6f, top + 10f, x + 6f, top + 29f, if (lit) 0xFFFFE6A0.toInt() else 0xFF5A3428.toInt(), 5f)
            stroke(cv, x, top + 11f, x, top + 28f, .8f, 0xFF7A3A20.toInt())
            for (dx in floatArrayOf(-11f, 8f)) rect(cv, x + dx, top + 9f, x + dx + 3f, top + 32f, 0xFFC9261E.toInt())
        }
        rect(cv, 0f, 148f, 360f, 180f, 0xFF35131A.toInt())

        // Dây đèn lồng
        line.color = GOLD
        line.strokeWidth = 1f
        cv.drawPath(Path().apply { moveTo(170f, 0f); quadTo(260f, 18f, 360f, 2f) }, line)
        for (x in listOf(250f, 288f)) {
            if (lit) circle(cv, x, 24f, 15f, 0x40FFB347)
            stroke(cv, x, 9f, x, 40f, 1.4f, GOLD)
            oval(cv, x - 10f, 15f, x + 10f, 33f, if (lit) RED else 0xFFA3201A.toInt())
            if (lit) {
                oval(cv, x - 6f, 18f, x + 6f, 30f, 0xFFFF7A28.toInt())
                circle(cv, x, 24f, 3f, 0xFFFFE9A0.toInt())
            }
            rect(cv, x - 5f, 13f, x + 5f, 16f, GOLD)
            rect(cv, x - 5f, 32f, x + 5f, 35f, GOLD)
        }
    }

    // ---------- Chậu đào / mai ----------
    private fun drawTree(cv: Canvas, x: Float, base: Float, s: Float, season: Season, mai: Boolean, index: Int) {
        val mouth = base - 24f * s
        val wood = 0xFF2A1210.toInt()
        val branches = arrayOf(
            floatArrayOf(0f, -34f, -34f, -76f), floatArrayOf(0f, -34f, 24f, -84f),
            floatArrayOf(0f, -48f, -6f, -100f), floatArrayOf(-18f, -56f, -46f, -54f),
            floatArrayOf(12f, -58f, 32f, -52f)
        )
        FlowerArt.limb(cv, x, mouth, x - 4f * s, mouth - 18f * s, x, mouth - 36f * s, 7f * s, 3.5f * s, wood)
        for (b in branches) FlowerArt.limb(
            cv, x + b[0] * s, mouth + b[1] * s,
            x + (b[0] + b[2]) / 2 * s, mouth + ((b[1] + b[3]) / 2 - 6f) * s,
            x + b[2] * s, mouth + b[3] * s, 3.6f * s, 1.2f * s, wood
        )

        val petal = if (mai) 0xFFFFD33D.toInt() else 0xFFF58AAE.toInt()
        val heart = if (mai) 0xFFC2410C.toInt() else 0xFFFFD54A.toInt()
        val bud = if (mai) 0xFF9BAA3C.toInt() else 0xFFB8405F.toInt()
        val place = Random(2000 + index)
        val timing = Random(season.year * 31 + index)
        for (i in 0 until FLOWERS) {
            val b = branches[i % branches.size]
            val t = 0.35f + 0.65f * place.nextFloat()
            val fx = x + (b[0] + (b[2] - b[0]) * t + place.nextFloat() * 14f - 7f) * s
            val fy = mouth + (b[1] + (b[3] - b[1]) * t + place.nextFloat() * 14f - 7f) * s
            val bloomAt = 1 + timing.nextInt(TetCountdown.BLOOM_DAYS) // Mùng 1 là nở hết
            val fallAt = 1 + timing.nextInt(29)                       // ngày thứ 29 sau Mùng 1 là rụng hết
            val fallen = season.since != null && fallAt <= season.since
            val open = !fallen && (season.since != null || (season.daysLeft != null && season.daysLeft <= bloomAt))
            when {
                open -> FlowerArt.flower(cv, fx, fy, 4.6f * s, mai, i * 23f)
                fallen -> {
                    circle(cv, fx, fy, 1.1f * s, 0xFF8A4A30.toInt())
                    val px = x + (place.nextFloat() - 0.5f) * 76f * s
                    oval(cv, px - 3f * s, base - 2f * s, px + 3f * s, base + 2f * s, petal)
                }
                else -> FlowerArt.bud(cv, fx, fy, 2f * s, mai)
            }
        }
        fill.color = -0x1
        fill.shader = LinearGradient(x - 20f * s, 0f, x + 20f * s, 0f,
            intArrayOf(0xFF12305C.toInt(), 0xFF4F8AD0.toInt(), 0xFF12305C.toInt()),
            floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(Path().apply {
            moveTo(x - 19f * s, mouth)
            cubicTo(x - 24f * s, mouth + 12f * s, x - 14f * s, base, x - 13f * s, base)
            lineTo(x + 13f * s, base)
            cubicTo(x + 14f * s, base, x + 24f * s, mouth + 12f * s, x + 19f * s, mouth)
            close()
        }, fill)
        fill.shader = null
        rect(cv, x - 22f * s, mouth - 4f * s, x + 22f * s, mouth + 3f * s, GOLD, 2f * s)
        FlowerArt.flower(cv, x, mouth + 12f * s, 5f * s, true)
    }

    // ---------- Người và đồ vật ----------
    private const val ONG = 0
    private const val BA = 1
    private const val BO = 2
    private const val ME = 3
    private const val TRAI = 4
    private const val GAI = 5

    /** (x, y) là chân. (hx, hy) = bàn tay đang đưa ra, tính từ chân ở tỉ lệ 1. */
    private fun person(cv: Canvas, x: Float, y: Float, s: Float, dress: Int, kind: Int, hx: Float = 0f, hy: Float = 0f) {
        val skin = 0xFFF5C9A0.toInt()
        val dark = 0xFF261712.toInt()
        val hair = if (kind == ONG || kind == BA) 0xFFD9D5D0.toInt() else dark
        cv.save()
        cv.translate(x, y)
        cv.scale(s, s)
        oval(cv, -19f, -4f, 19f, 4f, 0x5912060A)
        fill.color = dress
        cv.drawPath(Path().apply {
            moveTo(-9f, -32f)
            cubicTo(-17f, -24f, -15f, -8f, -18f, -1f)
            cubicTo(-6f, 4f, 8f, 4f, 18f, -1f)
            cubicTo(15f, -8f, 17f, -24f, 9f, -32f)
            cubicTo(4f, -35f, -4f, -35f, -9f, -32f)
            close()
        }, fill)
        stroke(cv, 0f, -33f, 4f, -28f, 1.1f, GOLD)
        stroke(cv, 4f, -28f, 6f, -12f, 1.1f, GOLD)
        for (side in floatArrayOf(-1f, 1f)) {
            val reach = hx * side > 0f
            val tx = if (reach) hx else side * 7f
            val ty = if (reach) hy else -9f
            stroke(cv, side * 9f, -28f, side * 14f, -18f, 6f, dress)
            stroke(cv, side * 14f, -18f, tx, ty, 6f, dress)
            circle(cv, tx, ty, 3f, skin)
        }
        if (kind == ME || kind == GAI) rect(cv, -13.5f, -52f, 13.5f, -29f, hair, 10f)
        circle(cv, 0f, -47f, 12.5f, hair)
        if (kind == BA) circle(cv, 0f, -60f, 5f, hair)
        oval(cv, -10f, -54f, 10f, -35f, skin)
        fill.color = hair
        cv.drawPath(Path().apply {
            moveTo(-10.5f, -47f)
            cubicTo(-9f, -58f, 9f, -58f, 10.5f, -47f)
            cubicTo(5f, -52f, -2f, -49f, -10.5f, -47f)
            close()
        }, fill)
        line.color = dark
        line.strokeWidth = 1.2f
        for (side in floatArrayOf(-1f, 1f)) {
            cv.drawArc(side * 4f - 2f, -46f, side * 4f + 2f, -42f, 195f, 150f, false, line) // mắt cười
            oval(cv, side * 6.5f - 2.4f, -42f, side * 6.5f + 2.4f, -39f, 0x8CF07A6A.toInt())
        }
        line.color = 0xFF9A2A20.toInt()
        cv.drawArc(-3.2f, -44.5f, 3.2f, -38.5f, 25f, 130f, false, line)
        if (kind == GAI) for (dx in floatArrayOf(-10f, 10f)) circle(cv, dx, -54f, 3.5f, RED)
        if (kind == ONG) {
            stroke(cv, -4f, -37f, 0f, -34f, 2f, 0xFFE8E4DE.toInt())
            stroke(cv, 0f, -34f, 4f, -37f, 2f, 0xFFE8E4DE.toInt())
        }
        cv.restore()
    }

    /** Lá dong: bản dài nhọn đầu, có cuống, gân giữa và gân xiên. */
    private fun laDong(cv: Canvas, x: Float, y: Float, len: Float, turn: Float) {
        cv.save()
        cv.translate(x, y)
        cv.rotate(turn)
        val w = len * .23f
        fill.color = 0xFF2F6B2A.toInt()
        cv.drawPath(Path().apply {
            moveTo(0f, 0f)
            cubicTo(len * .15f, -w * 1.3f, len * .7f, -w * 1.2f, len, 0f)
            cubicTo(len * .7f, w * 1.2f, len * .15f, w * 1.3f, 0f, 0f)
            close()
        }, fill)
        fill.color = 0xFF4C8F36.toInt()
        cv.drawPath(Path().apply {
            moveTo(0f, 0f)
            cubicTo(len * .15f, -w * 1.3f, len * .7f, -w * 1.2f, len, 0f)
            close()
        }, fill)
        stroke(cv, -len * .1f, 0f, len * .94f, 0f, 1f, 0xFFC4DD8A.toInt())
        for (i in 2..7) {
            val a = len * i / 10f
            for (side in floatArrayOf(-1f, 1f)) stroke(cv, a, 0f, a + len * .09f, side * w * .65f, .45f, 0x99C4DD8A.toInt())
        }
        cv.restore()
    }

    private fun banhChung(cv: Canvas, x: Float, y: Float) {
        rect(cv, x - 8f, y - 6f, x + 8f, y + 7f, GREEN, 2f)
        stroke(cv, x, y - 6f, x, y + 7f, 1.3f, 0xFFF1E3B0.toInt())
        stroke(cv, x - 8f, y, x + 8f, y, 1.3f, 0xFFF1E3B0.toInt())
    }

    private fun mat(cv: Canvas) {
        oval(cv, 143f, 153f, 295f, 179f, 0xFF8A5A30.toInt())
        oval(cv, 149f, 153f, 289f, 175f, 0xFFD0A868.toInt())
    }

    private fun porch(cv: Canvas) {
        for (x in floatArrayOf(156f, 286f)) rect(cv, x - 2f, 66f, x + 2f, 162f, 0xFF6B3A24.toInt())
        fill.color = 0xFF8A3324.toInt()
        cv.drawPath(Path().apply {
            moveTo(140f, 74f)
            cubicTo(158f, 62f, 160f, 56f, 166f, 52f)
            lineTo(276f, 52f)
            cubicTo(282f, 56f, 284f, 62f, 302f, 74f)
            close()
        }, fill)
    }

    // ---------- Cảnh trước Tết ----------
    private fun wrapCakes(cv: Canvas) {
        person(cv, 175f, 157f, 1f, PURPLE, BA, 19f, -10f)
        person(cv, 264f, 157f, 1f, TEAL, ME, -19f, -10f)
        mat(cv)
        person(cv, 220f, 160f, .8f, ORANGE, GAI, 10f, -6f)
        for (i in 0..3) laDong(cv, 203f + i * 5f, 174f - i, 34f, -12f + i * 8f)
        banhChung(cv, 192f, 165f)
        banhChung(cv, 249f, 165f)
        banhChung(cv, 249f, 152f)
    }

    private fun washLeaves(cv: Canvas) {
        person(cv, 182f, 160f, 1f, TEAL, ME, 20f, -20f)
        person(cv, 262f, 160f, 1f, PURPLE, BA, -20f, -16f)
        // chậu nước
        fill.color = 0xFF737C88.toInt()
        cv.drawPath(Path().apply {
            moveTo(190f, 153f); lineTo(254f, 153f)
            cubicTo(251f, 176f, 193f, 176f, 190f, 153f); close()
        }, fill)
        oval(cv, 190f, 145f, 254f, 161f, 0xFFC5CCD6.toInt())
        oval(cv, 194f, 147f, 250f, 159f, 0xFF7FC4E8.toInt())
        laDong(cv, 200f, 154f, 36f, -6f)
        laDong(cv, 246f, 152f, 34f, 172f)
        // hai lá đang rửa trên tay
        laDong(cv, 202f, 141f, 42f, -38f)
        laDong(cv, 242f, 145f, 34f, -118f)
        // giọt nước
        for ((x, y) in listOf(214f to 142f, 222f to 147f, 232f to 139f)) oval(cv, x, y, x + 2.4f, y + 4f, 0xFFBDE6FA.toInt())
        // chồng lá đã rửa
        for (i in 0..3) laDong(cv, 142f, 172f - i * 2.5f, 46f, -4f + i * 2f)
    }

    private fun teaTime(cv: Canvas) {
        person(cv, 178f, 160f, 1f, PURPLE, ONG, 20f, -12f)
        person(cv, 264f, 160f, 1f, TEAL, ME, -20f, -12f)
        mat(cv)
        person(cv, 221f, 148f, .68f, ORANGE, GAI)
        rect(cv, 196f, 153f, 246f, 164f, 0xFF6B3A24.toInt(), 3f)
        oval(cv, 212f, 141f, 230f, 155f, 0xFFF5F0E6.toInt())
        stroke(cv, 228f, 147f, 235f, 142f, 2.5f, 0xFFF5F0E6.toInt())
        circle(cv, 221f, 140f, 2f, 0xFF2E6BAF.toInt())
        for (x in floatArrayOf(205f, 238f)) rect(cv, x - 3f, 148f, x + 3f, 154f, 0xFFF5F0E6.toInt(), 2f)
    }

    private fun kidsPlaying(cv: Canvas) {
        person(cv, 180f, 166f, .82f, RED, TRAI, 20f, -44f)
        person(cv, 225f, 162f, .76f, ORANGE, GAI, -14f, -20f)
        person(cv, 268f, 167f, .82f, TEAL, TRAI, 16f, -22f)
        stroke(cv, 196f, 130f, 214f, 76f, .7f, Color.WHITE)
        poly(cv, GOLD, 214f, 54f, 228f, 68f, 214f, 86f, 200f, 68f)
        stroke(cv, 214f, 54f, 214f, 86f, 1f, RED)
        stroke(cv, 200f, 68f, 228f, 68f, 1f, RED)
        stroke(cv, 214f, 86f, 222f, 96f, 1.2f, RED)
        stroke(cv, 222f, 96f, 216f, 106f, 1.2f, RED)
        circle(cv, 247f, 164f, 7f, RED)
        circle(cv, 245f, 161f, 2.5f, 0xFFFFB0A0.toInt())
    }

    private fun cookCakes(cv: Canvas, fire: Boolean, people: Boolean) {
        if (fire) {
            circle(cv, 220f, 145f, 46f, if (people) 0x30FF9030 else 0x20FF7A2C)
            circle(cv, 220f, 145f, 32f, if (people) 0x45FF9030 else 0x28FF7A2C)
        }
        if (people) person(cv, 170f, 160f, 1f, PURPLE, BA, 18f, -14f)
        fill.color = -0x1
        fill.shader = LinearGradient(196f, 0f, 244f, 0f,
            intArrayOf(0xFF6A727E.toInt(), 0xFFC5CCD6.toInt(), 0xFF565E68.toInt()),
            floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
        cv.drawRoundRect(196f, 96f, 244f, 148f, 8f, 8f, fill)
        fill.shader = null
        rect(cv, 192f, 92f, 248f, 100f, 0xFFDDE2E8.toInt(), 4f)
        rect(cv, 196f, 114f, 244f, 118f, 0xFF596170.toInt())
        if (fire) for (dx in floatArrayOf(-12f, 4f, 16f)) {
            line.color = 0x40FFFFFF
            line.strokeWidth = 3f
            cv.drawPath(Path().apply { moveTo(220f + dx, 90f); cubicTo(208f + dx, 80f, 230f + dx, 74f, 218f + dx, 62f) }, line)
        }
        stroke(cv, 192f, 153f, 246f, 166f, 7f, 0xFF5A3322.toInt())
        stroke(cv, 194f, 166f, 248f, 153f, 7f, 0xFF5A3322.toInt())
        if (fire && people) {
            val colors = intArrayOf(0xFFE8501E.toInt(), 0xFFFF8A2A.toInt(), 0xFFFFE27A.toInt())
            val heights = floatArrayOf(38f, 28f, 17f)
            val widths = floatArrayOf(22f, 16f, 9f)
            for (i in 0..2) {
                val w = widths[i]
                val h = heights[i]
                fill.color = colors[i]
                cv.drawPath(Path().apply {
                    moveTo(220f - w, 157f)
                    cubicTo(218f - w, 157f - h * .5f, 220f - w * .4f, 157f - h * .4f, 220f - w * .3f, 157f - h * .8f)
                    cubicTo(220f - w * .1f, 157f - h * .5f, 220f + w * .1f, 157f - h * .9f, 220f + w * .2f, 157f - h)
                    cubicTo(220f + w * .4f, 157f - h * .6f, 220f + w * 1.3f, 157f - h * .5f, 220f + w, 157f)
                    close()
                }, fill)
            }
        }
        if (fire) for ((x, y) in listOf(204f to 162f, 218f to 166f, 235f to 161f)) circle(cv, x, y, 2f, 0xFFFF8A30.toInt())
        if (people) {
            person(cv, 272f, 160f, 1f, TEAL, ME, -20f, -10f)
            person(cv, 186f, 173f, .75f, ORANGE, GAI, 18f, -12f)
        }
    }

    // ---------- Cảnh Mùng 1..10 ----------
    private fun greeting(cv: Canvas) {
        person(cv, 174f, 163f, 1f, PURPLE, ONG)
        person(cv, 208f, 164f, 1f, RED, BA)
        person(cv, 266f, 164f, 1f, TEAL, ME, -18f, -26f)
        person(cv, 239f, 170f, .72f, ORANGE, TRAI, -8f, -22f)
    }

    private fun luckyMoney(cv: Canvas) {
        person(cv, 188f, 163f, 1f, PURPLE, ONG, 22f, -20f)
        person(cv, 236f, 167f, .75f, ORANGE, GAI, -20f, -24f)
        person(cv, 270f, 168f, .7f, TEAL, TRAI, 14f, -42f)
        for ((x, y) in listOf(210f to 143f, 280f to 138f)) {
            rect(cv, x - 4f, y - 7f, x + 4f, y + 7f, 0xFFE02B20.toInt(), 1.5f)
            circle(cv, x, y, 2.2f, GOLD)
        }
    }

    private fun lionDance(cv: Canvas) {
        val red = 0xFFD7261E.toInt()
        val yellow = 0xFFF7C644.toInt()
        val white = 0xFFFFF6E6.toInt()
        val dark = 0xFF2A0E0A.toInt()
        fun shape(color: Int, path: Path) { fill.color = color; cv.drawPath(path, fill) }
        for ((x, y) in listOf(184f to 168f, 204f to 166f, 244f to 168f, 264f to 165f)) {
            stroke(cv, x + 2f, 142f, x - 2f, 154f, 9f, red)
            stroke(cv, x - 2f, 154f, x, y - 3f, 9f, red)
            for (dx in floatArrayOf(-3f, 1f, 4f)) circle(cv, x + dx, y - 5f, 3f, white)
            oval(cv, x - 8f, y - 3.5f, x + 6f, y + 3.5f, yellow)
        }
        val body = Path().apply {
            moveTo(204f, 126f)
            cubicTo(222f, 104f, 242f, 136f, 262f, 120f)
            cubicTo(276f, 110f, 286f, 124f, 282f, 140f)
            cubicTo(272f, 154f, 256f, 142f, 240f, 150f)
            cubicTo(224f, 158f, 212f, 146f, 204f, 150f)
            close()
        }
        shape(red, body)
        cv.save()
        cv.clipPath(body)
        line.color = yellow
        line.strokeWidth = 1.4f
        for (row in 0..4) for (i in 0..8) {
            val ax = 206f + i * 11f + (row % 2) * 5f
            val ay = 116f + row * 9f
            cv.drawArc(ax - 5.5f, ay - 5.5f, ax + 5.5f, ay + 5.5f, 6f, 166f, false, line)
        }
        cv.restore()
        for (i in 0..13) {
            val t = i / 13f
            circle(cv, 208f + 72f * t, 150f - 7f * t - 4f * kotlin.math.sin(t * 7f), 3.6f, white)
        }
        for ((dx, dy) in listOf(10f to -6f, 12f to 2f, 8f to 9f)) {
            stroke(cv, 280f, 128f, 282f + dx, 128f + dy, 3f, yellow)
            circle(cv, 282f + dx, 128f + dy, 3f, white)
        }
        // đầu lân
        cv.save()
        cv.translate(192f, 120f)
        cv.rotate(-6f)
        for (i in 0..15) {
            val a = i / 16.0 * 2 * Math.PI
            circle(cv, (Math.cos(a) * 27).toFloat(), (Math.sin(a) * 24).toFloat(), 7f, white)
        }
        for (s in floatArrayOf(-1f, 1f)) {
            shape(red, Path().apply {
                moveTo(s * 18f, -18f)
                cubicTo(s * 34f, -34f, s * 40f, -20f, s * 31f, -6f)
                cubicTo(s * 27f, -10f, s * 23f, -14f, s * 18f, -18f)
                close()
            })
            circle(cv, s * 30f, -19f, 4f, yellow)
        }
        oval(cv, -27f, -27f, 27f, 23f, red)
        shape(yellow, Path().apply {
            moveTo(-22f, -14f); cubicTo(-12f, -32f, 12f, -32f, 22f, -14f); cubicTo(10f, -19f, -10f, -19f, -22f, -14f); close()
        })
        shape(yellow, Path().apply {
            moveTo(-5f, -25f); cubicTo(-3f, -36f, 2f, -40f, 7f, -42f); cubicTo(5f, -36f, 6f, -30f, 5f, -25f); close()
        })
        circle(cv, 7f, -42f, 3f, red)
        circle(cv, 0f, -18f, 5f, yellow)
        circle(cv, 0f, -18f, 3.4f, 0xFFCFEFFF.toInt())
        for (s in floatArrayOf(-1f, 1f)) {
            circle(cv, s * 11.5f, -4f, 10f, yellow)
            circle(cv, s * 11.5f, -4f, 8f, Color.WHITE)
            circle(cv, s * 10f, -3f, 4.8f, dark)
            circle(cv, s * 10f - 2f, -5f, 1.8f, Color.WHITE)
            for ((x, y, r) in listOf(Triple(4f, -13f, 3.2f), Triple(9f, -16f, 4f), Triple(15f, -16f, 4f), Triple(20f, -13f, 3.2f), Triple(23f, -9f, 2.4f)))
                circle(cv, s * x, y, r, white)
        }
        shape(dark, Path().apply {
            moveTo(-21f, 9f); cubicTo(-10f, 14f, 10f, 14f, 21f, 9f); cubicTo(17f, 30f, -17f, 30f, -21f, 9f); close()
        })
        oval(cv, -9f, 18.5f, 9f, 27.5f, 0xFFF06A7A.toInt())
        for (i in -3..3) poly(cv, Color.WHITE, i * 5f - 2.4f, 11.5f, i * 5f, 16f, i * 5f + 2.4f, 11.5f)
        oval(cv, -9f, 1f, 9f, 13f, yellow)
        circle(cv, -3.5f, 6f, 1.8f, dark)
        circle(cv, 3.5f, 6f, 1.8f, dark)
        shape(red, Path().apply {
            moveTo(-23f, 10f); cubicTo(-12f, 3f, -8f, 14f, 0f, 11f); cubicTo(8f, 14f, 12f, 3f, 23f, 10f)
            cubicTo(20f, 16f, 8f, 15f, 0f, 14f); cubicTo(-8f, 15f, -20f, 16f, -23f, 10f); close()
        })
        for (x in floatArrayOf(-15f, -9f, -3f, 3f, 9f, 15f)) circle(cv, x, 35f - x * x / 60f, 4f, white)
        for (x in floatArrayOf(-8f, 0f, 8f)) stroke(cv, x, 35f, x * 1.3f, 45f, 2.6f, white)
        cv.restore()
        person(cv, 292f, 169f, .7f, ORANGE, TRAI, 14f, -40f)
    }

    private fun fireworks(cv: Canvas) {
        for ((c, color) in listOf((180f to 62f) to 0xFFFFE08A.toInt(), (226f to 46f) to 0xFFF5A3B8.toInt())) {
            val (x, y) = c
            for (k in 0 until 12) {
                val a = Math.toRadians(30.0 * k)
                val dx = Math.cos(a).toFloat()
                val dy = Math.sin(a).toFloat()
                stroke(cv, x + 6f * dx, y + 6f * dy, x + 17f * dx, y + 17f * dy, 1.6f, color)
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
