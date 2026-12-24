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
    fun render(today: Calendar, minute: Int, weatherCode: Int, mai: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(2f, 2f)
        cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 20f, 20f, Path.Direction.CW) })

        val wx = SkyWeather.of(weatherCode)
        val rainy = wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM
        val season = seasonOf(today)
        val daytime = minute in 360 until 1080

        drawBackground(cv, minute, wx)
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
    private fun drawBackground(cv: Canvas, minute: Int, wx: SkyWeather) {
        val period = when (minute) {
            in 300 until 600 -> 0
            in 600 until 960 -> 1
            in 960 until 1110 -> 2
            else -> 3
        }
        val sky = arrayOf(
            intArrayOf(0xFF7FB6E8.toInt(), 0xFFFFD9B0.toInt()),
            intArrayOf(0xFF2F86D6.toInt(), 0xFFA9D8F5.toInt()),
            intArrayOf(0xFF48286E.toInt(), 0xFFF79A5E.toInt()),
            intArrayOf(0xFF3A1220.toInt(), 0xFF6E1F27.toInt())
        )[period]
        fill.color = Color.BLACK
        fill.shader = LinearGradient(0f, 0f, 0f, 150f, sky[0], sky[1], Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 360f, 180f, fill)
        fill.shader = null

        if (wx.overcast < 0.45f) {
            circle(cv, 205f, 40f, 11f, if (period == 3) 0xFFF4F1D8.toInt() else 0xFFFFE9A0.toInt())
        }
        if (wx != SkyWeather.CLEAR) {
            val color = if (period == 3) 0x668890B0 else if (wx.overcast >= 0.6f) 0xDD9AA3B8.toInt() else 0xCCFFFFFF.toInt()
            for ((x, y) in listOf(172f to 44f, 300f to 36f)) {
                circle(cv, x - 14f, y, 11f, color)
                circle(cv, x, y - 5f, 15f, color)
                circle(cv, x + 16f, y + 1f, 10f, color)
            }
        }

        // Mái nhà và cửa sổ
        val lit = period >= 2
        for ((x, top) in listOf(146f to 98f, 182f to 112f, 232f to 84f, 280f to 108f, 328f to 94f)) {
            rect(cv, x - 24f, top, x + 24f, 150f, 0xFF4A1822.toInt())
            poly(cv, 0xFF2A0D14.toInt(), x - 34f, top + 3f, x - 18f, top - 13f, x + 18f, top - 13f, x + 34f, top + 3f)
            for (dx in listOf(-12f, 8f)) rect(cv, x + dx, top + 12f, x + dx + 6f, top + 22f, if (lit) 0xFFF6B85C.toInt() else 0xFF7A4A50.toInt(), 3f)
        }
        rect(cv, 0f, 148f, 360f, 180f, 0xFF35131A.toInt())

        // Dây đèn lồng
        line.color = GOLD
        line.strokeWidth = 1f
        cv.drawPath(Path().apply { moveTo(170f, 0f); quadTo(260f, 18f, 360f, 2f) }, line)
        for (x in listOf(250f, 288f)) {
            if (lit) circle(cv, x, 24f, 15f, 0x40FFB347)
            stroke(cv, x, 9f, x, 40f, 1.4f, GOLD)
            oval(cv, x - 10f, 15f, x + 10f, 33f, RED)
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
        stroke(cv, x, mouth, x, mouth - 36f * s, 5f * s, wood)
        for (b in branches) stroke(cv, x + b[0] * s, mouth + b[1] * s, x + b[2] * s, mouth + b[3] * s, 2.6f * s, wood)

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
                open -> {
                    for (k in 0..4) {
                        val a = Math.toRadians(72.0 * k + i * 23)
                        circle(cv, fx + 3f * s * Math.cos(a).toFloat(), fy + 3f * s * Math.sin(a).toFloat(), 2.8f * s, petal)
                    }
                    circle(cv, fx, fy, 1.6f * s, heart)
                }
                fallen -> {
                    circle(cv, fx, fy, 1.1f * s, 0xFF8A4A30.toInt())
                    val px = x + (place.nextFloat() - 0.5f) * 76f * s
                    oval(cv, px - 3f * s, base - 2f * s, px + 3f * s, base + 2f * s, petal)
                }
                else -> circle(cv, fx, fy, 2f * s, bud)
            }
        }
        poly(cv, 0xFFB83E30.toInt(), x - 20f * s, mouth, x + 20f * s, mouth, x + 14f * s, base, x - 14f * s, base)
        rect(cv, x - 23f * s, mouth - 4f * s, x + 23f * s, mouth + 3f * s, GOLD, 2f * s)
    }

    // ---------- Người và đồ vật ----------
    /** Người: (x, y) là chân. [reach] = tay đưa sang trái (-1) / phải (1) / giơ cao (2). */
    private fun person(cv: Canvas, x: Float, y: Float, s: Float, color: Int, reach: Int = 0, old: Boolean = false) {
        val skin = 0xFFF1C29B.toInt()
        poly(cv, color, x - 15f * s, y, x - 10f * s, y - 26f * s, x, y - 31f * s, x + 10f * s, y - 26f * s, x + 15f * s, y)
        val (hx, hy) = when (reach) {
            -1 -> (x - 23f * s) to (y - 12f * s)
            1 -> (x + 23f * s) to (y - 12f * s)
            2 -> (x + 18f * s) to (y - 40f * s)
            else -> x to (y - 10f * s)
        }
        stroke(cv, x, y - 22f * s, hx, hy, 5f * s, color)
        circle(cv, hx, hy, 3f * s, skin)
        circle(cv, x, y - 41f * s, 11f * s, if (old) 0xFFE6E2DC.toInt() else 0xFF241713.toInt())
        circle(cv, x, y - 38.5f * s, 8.5f * s, skin)
        for (dx in listOf(-3f, 3f)) circle(cv, x + dx * s, y - 40f * s, 1.1f * s, 0xFF241713.toInt())
        stroke(cv, x - 2.5f * s, y - 35f * s, x + 2.5f * s, y - 35f * s, 1.1f * s, 0xFF7A2A20.toInt())
    }

    private fun banhChung(cv: Canvas, x: Float, y: Float) {
        rect(cv, x - 8f, y - 6f, x + 8f, y + 6f, GREEN, 2f)
        stroke(cv, x, y - 6f, x, y + 6f, 1.3f, 0xFFF1E3B0.toInt())
        stroke(cv, x - 8f, y, x + 8f, y, 1.3f, 0xFFF1E3B0.toInt())
    }

    private fun mat(cv: Canvas) = oval(cv, 150f, 148f, 292f, 176f, 0xFFB08A52.toInt())

    private fun porch(cv: Canvas) {
        for (x in listOf(152f, 290f)) rect(cv, x - 2f, 72f, x + 2f, 160f, 0xFF6B3A24.toInt())
        poly(cv, 0xFF8A3324.toInt(), 138f, 78f, 160f, 58f, 282f, 58f, 304f, 78f)
    }

    // ---------- Cảnh trước Tết ----------
    private fun wrapCakes(cv: Canvas) {
        person(cv, 175f, 158f, 1f, PURPLE, 1, old = true)
        person(cv, 262f, 158f, 1f, TEAL, -1)
        mat(cv)
        person(cv, 216f, 164f, 0.82f, ORANGE)
        for ((x, y) in listOf(187f to 164f, 245f to 163f, 245f to 151f)) banhChung(cv, x, y)
    }

    private fun washLeaves(cv: Canvas) {
        person(cv, 185f, 160f, 1f, TEAL, 1)
        person(cv, 254f, 160f, 1f, PURPLE, -1, old = true)
        oval(cv, 195f, 147f, 245f, 169f, 0xFF9AA3AE.toInt())
        oval(cv, 199f, 149f, 241f, 160f, 0xFF7FC4E8.toInt())
        for (dx in listOf(-12f, 0f, 12f)) oval(cv, 215f + dx, 150f, 225f + dx, 158f, GREEN)
    }

    private fun teaTime(cv: Canvas) {
        person(cv, 180f, 160f, 1f, PURPLE, 1, old = true)
        person(cv, 262f, 160f, 1f, TEAL, -1)
        mat(cv)
        person(cv, 221f, 156f, 0.72f, ORANGE)
        rect(cv, 198f, 152f, 244f, 164f, 0xFF6B3A24.toInt(), 3f) // bàn trà
        oval(cv, 213f, 141f, 229f, 154f, 0xFFF5F0E6.toInt())     // ấm trà
        stroke(cv, 228f, 147f, 234f, 143f, 2f, 0xFFF5F0E6.toInt())
        for (x in listOf(204f, 238f)) rect(cv, x - 3f, 148f, x + 3f, 153f, 0xFFF5F0E6.toInt(), 1.5f)
    }

    private fun kidsPlaying(cv: Canvas) {
        person(cv, 178f, 166f, 0.75f, RED, 2)
        person(cv, 222f, 162f, 0.7f, ORANGE, -1)
        person(cv, 262f, 167f, 0.75f, TEAL, 1)
        // diều
        stroke(cv, 191f, 136f, 214f, 66f, 0.6f, Color.WHITE)
        poly(cv, GOLD, 214f, 50f, 226f, 64f, 214f, 80f, 202f, 64f)
        circle(cv, 244f, 160f, 6f, RED) // quả bóng
    }

    private fun cookCakes(cv: Canvas, fire: Boolean, people: Boolean) {
        if (fire) circle(cv, 220f, 142f, 36f, if (people) 0x55FF9A3C else 0x30FF7A2C)
        if (people) person(cv, 172f, 160f, 1f, PURPLE, 1, old = true)
        rect(cv, 196f, 98f, 244f, 150f, 0xFF9AA3AE.toInt(), 8f)
        rect(cv, 192f, 93f, 248f, 101f, 0xFFD5DADF.toInt(), 4f)
        rect(cv, 196f, 115f, 244f, 120f, 0xFF707883.toInt())
        stroke(cv, 192f, 153f, 246f, 165f, 7f, 0xFF5A3322.toInt())
        stroke(cv, 194f, 165f, 248f, 153f, 7f, 0xFF5A3322.toInt())
        if (fire && people) {
            poly(cv, 0xFFF07F2E.toInt(), 201f, 156f, 208f, 132f, 215f, 143f, 225f, 124f, 230f, 141f, 239f, 133f, 240f, 156f)
            poly(cv, 0xFFFFE27A.toInt(), 211f, 157f, 221f, 138f, 231f, 157f)
        } else if (fire) {
            for (x in listOf(207f, 219f, 231f)) circle(cv, x, 157f, 3f, 0xFFF0622E.toInt()) // than hồng
        }
        if (people) {
            person(cv, 270f, 160f, 1f, TEAL, -1)
            person(cv, 186f, 171f, 0.75f, ORANGE, 1)
        }
    }

    // ---------- Cảnh Mùng 1..10 ----------
    private fun greeting(cv: Canvas) {
        person(cv, 178f, 164f, 1f, PURPLE, 0, old = true)
        person(cv, 212f, 164f, 1f, TEAL, 1)
        person(cv, 262f, 164f, 1f, RED, -1)
        person(cv, 237f, 170f, 0.7f, ORANGE, 0)
    }

    private fun luckyMoney(cv: Canvas) {
        person(cv, 188f, 164f, 1f, PURPLE, 1, old = true)
        person(cv, 236f, 167f, 0.72f, ORANGE, -1)
        person(cv, 266f, 168f, 0.68f, TEAL, 2)
        for ((x, y) in listOf(212f to 150f, 278f to 134f)) {
            rect(cv, x - 4f, y - 7f, x + 4f, y + 7f, 0xFFE02B20.toInt(), 1.5f)
            circle(cv, x, y, 2.2f, GOLD)
        }
    }

    private fun lionDance(cv: Canvas) {
        // thân lân + chân người múa
        for (x in listOf(198f, 214f, 242f, 258f)) stroke(cv, x, 146f, x, 168f, 6f, 0xFF3A2320.toInt())
        oval(cv, 188f, 122f, 266f, 154f, RED)
        for (x in listOf(208f, 224f, 240f)) circle(cv, x, 147f, 7f, GOLD)
        // đầu lân
        circle(cv, 192f, 122f, 24f, RED)
        circle(cv, 192f, 99f, 6f, GOLD)
        for (x in listOf(182f, 202f)) {
            circle(cv, x, 116f, 8f, Color.WHITE)
            circle(cv, x, 117f, 4f, 0xFF1A1010.toInt())
        }
        rect(cv, 174f, 130f, 210f, 140f, GOLD, 4f)
        person(cv, 282f, 168f, 0.75f, ORANGE, 2)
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
