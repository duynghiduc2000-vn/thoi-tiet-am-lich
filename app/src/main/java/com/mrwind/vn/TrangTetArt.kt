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

        drawSky(cv, sky.period, awake, wx)
        if (newYearsEve || (tetDays && minute in 1080 until 1380)) fireworks(cv)

        fill.color = 0xFF6B0D14.toInt()
        cv.drawPath(Path().apply {
            moveTo(150f, 154f); quadTo(195f, 134f, 240f, 146f); quadTo(300f, 158f, 370f, 140f)
            lineTo(370f, 180f); lineTo(150f, 180f); close()
        }, fill)

        val daySeed = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
        val rnd = Random(daySeed * 48 + minute / 30)
        if (rainy && people) porch(cv)
        when {
            tetDays -> if (!people) teaSet(cv) else when (if (rainy) rnd.nextInt(2) else rnd.nextInt(3)) {
                0 -> greeting(cv)
                1 -> luckyMoney(cv)
                else -> lionDance(cv)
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
        drawBranch(cv, season, mai)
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

    /** Ngày: mặt trời có tia + mây. Hoàng hôn: mặt trời cam hạ thấp sau đồi. Tối: trăng, quầng, sao. */
    private fun drawSky(cv: Canvas, period: Int, awake: Boolean, wx: SkyWeather) {
        val clear = wx.overcast < 0.45f
        when (period) {
            0, 1 -> {
                cv.drawColor(if (clear) 0xFFC92A20.toInt() else 0xFFA83A34.toInt())
                for (k in 0 until 16) {
                    val a = Math.toRadians(22.5 * k)
                    val dx = Math.cos(a).toFloat()
                    val dy = Math.sin(a).toFloat()
                    stroke(cv, 262f + 70f * dx, 96f + 70f * dy, 262f + 86f * dx, 96f + 86f * dy, 5f, GOLD)
                }
                circle(cv, 262f, 96f, 62f, 0xFFFFE066.toInt())
                for ((x, y) in listOf(178f to 58f, 340f to 108f)) {
                    val c = if (clear) 0xFFFFF4DA.toInt() else 0xFFD8CFCB.toInt()
                    circle(cv, x - 11f, y, 8f, c)
                    circle(cv, x, y - 5f, 11f, c)
                    circle(cv, x + 12f, y + 1f, 7f, c)
                }
            }
            2 -> {
                cv.drawColor(0xFFA52A22.toInt())
                circle(cv, 262f, 132f, 104f, 0xFFC4472A.toInt())
                circle(cv, 262f, 132f, 82f, 0xFFE4662C.toInt())
                circle(cv, 262f, 132f, 62f, 0xFFFFA53A.toInt())
            }
            else -> {
                cv.drawColor(if (awake) 0xFF5A0F18.toInt() else 0xFF33081A.toInt())
                circle(cv, 262f, 96f, 82f, if (awake) 0xFF6E1620.toInt() else 0xFF440C1E.toInt())
                circle(cv, 262f, 96f, 70f, if (awake) 0xFF8A2A2A.toInt() else 0xFF5A1526.toInt())
                circle(cv, 262f, 96f, 62f, if (awake) CREAM else 0xFFE8CF9A.toInt())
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
        line.color = DARK
        line.strokeWidth = 5f
        cv.drawPath(Path().apply { moveTo(368f, 6f); quadTo(318f, 40f, 270f, 30f); quadTo(232f, 22f, 196f, 14f) }, line)
        stroke(cv, 322f, 30f, 300f, 66f, 3f, DARK)
        stroke(cv, 262f, 29f, 254f, 6f, 3f, DARK)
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
                open -> {
                    for (p in 0..4) {
                        val a = Math.toRadians(72.0 * p - 90)
                        circle(cv, x + 4f * Math.cos(a).toFloat(), y + 4f * Math.sin(a).toFloat(), 3.8f, petal)
                    }
                    circle(cv, x, y, 2f, 0xFFB5380F.toInt())
                }
                fallen -> circle(cv, 190f + place.nextFloat() * 160f, 166f + place.nextFloat() * 10f, 2.4f, petal)
                else -> circle(cv, x, y, 2.4f, bud)
            }
        }
    }

    // ---------- Bóng cắt giấy ----------
    /** (x, y) là chân. [dir] = tay đưa trái (-1) / phải (1) / giơ cao (2). [bun] = búi tóc. */
    private fun figure(cv: Canvas, x: Float, y: Float, s: Float, dir: Int = 0, bun: Boolean = false) {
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
            figure(cv, 314f, 160f, 1.05f, -1)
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
        figure(cv, 222f, 162f, 1f, 1)
        figure(cv, 302f, 162f, 1f, -1, bun = true)
        oval(cv, 236f, 144f, 288f, 168f, DARK)
        oval(cv, 241f, 147f, 283f, 158f, 0xFF7FC4E8.toInt())
        for (dx in listOf(-13f, 0f, 13f)) oval(cv, 257f + dx, 147f, 267f + dx, 156f, 0xFF4F7D3A.toInt())
    }

    private fun kite(cv: Canvas) {
        figure(cv, 228f, 160f, 0.8f, 2)
        figure(cv, 274f, 160f, 0.7f, -1)
        figure(cv, 310f, 160f, 0.65f, 2)
        stroke(cv, 246f, 118f, 284f, 80f, 0.8f, INK)
        poly(cv, 0xFFC92A20.toInt(), 286f, 54f, 302f, 72f, 286f, 94f, 270f, 72f)
        stroke(cv, 286f, 94f, 298f, 108f, 1.2f, 0xFFC92A20.toInt())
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
        figure(cv, 310f, 162f, 1.05f, -1)
        teaSet(cv)
    }

    private fun greeting(cv: Canvas) {
        figure(cv, 218f, 162f, 1f, bun = true)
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
