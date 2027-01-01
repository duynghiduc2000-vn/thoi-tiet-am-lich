package com.mrwind.vn

import android.graphics.*
import java.util.Calendar
import kotlin.random.Random

/**
 * Tranh widget "Chợ hoa", hệ tọa độ 360x270 (vẽ gấp đôi = 720x540).
 * Hoa: trước Tết hơn 60 ngày chỉ có nụ; 60 ngày cuối nở dần ngẫu nhiên; Mùng 1 nở hết;
 * sau Mùng 1 rụng dần, đến ngày thứ 29 rụng hết; từ ngày thứ 30 dọn sạch sàn và trở lại nụ.
 * "Ngẫu nhiên" dùng seed cố định theo năm nên vẽ lại mỗi 30 phút hoa không nhảy chỗ.
 */
internal object ChoHoaArt {
    private const val SCALE = 2f

    /** Mỗi chậu: x, y đáy, tỉ lệ, 1 = mai / 0 = đào. Xếp từ XA tới GẦN để chậu gần đè lên chậu xa. */
    private val POTS = arrayOf(
        floatArrayOf(132f, 196f, 0.26f, 0f), floatArrayOf(228f, 196f, 0.26f, 1f),
        floatArrayOf(108f, 208f, 0.40f, 0f), floatArrayOf(252f, 208f, 0.40f, 1f),
        floatArrayOf(76f, 228f, 0.62f, 0f), floatArrayOf(284f, 228f, 0.62f, 1f),
        floatArrayOf(36f, 263f, 1.00f, 0f), floatArrayOf(324f, 263f, 1.00f, 1f)
    )

    /** Cành (chậu tỉ lệ 1, gốc ở miệng chậu 0,0): đầu, điểm điều khiển, cuối. */
    private val BRANCHES = arrayOf(
        floatArrayOf(0f, 0f, -6f, -40f, 2f, -88f),
        floatArrayOf(0f, -20f, -22f, -34f, -30f, -66f),
        floatArrayOf(0f, -30f, 24f, -40f, 30f, -74f),
        floatArrayOf(-2f, -48f, -26f, -66f, -14f, -90f),
        floatArrayOf(0f, -56f, 20f, -68f, 20f, -96f),
        floatArrayOf(0f, -10f, 20f, -18f, 34f, -40f)
    )
    private const val FLOWERS = 56

    // Người đi chợ hoa: chỉ có mặt trong khoảng giờ [PEOPLE_FROM, PEOPLE_UNTIL)
    private const val PEOPLE_FROM = 6 * 60    // 6h sáng
    private const val PEOPLE_UNTIL = 23 * 60  // 11h đêm
    private const val PEOPLE_MIN = 3
    private const val PEOPLE_MAX = 10

    /** Chỗ đứng: x, y chân, tỉ lệ (càng xa phố càng nhỏ), tránh 2 chip. */
    private val PEOPLE_SPOTS = arrayOf(
        floatArrayOf(137f, 212f, 0.60f), floatArrayOf(155f, 204f, 0.50f),
        floatArrayOf(172f, 212f, 0.58f), floatArrayOf(181f, 196f, 0.40f),
        floatArrayOf(195f, 205f, 0.50f), floatArrayOf(210f, 212f, 0.60f),
        floatArrayOf(224f, 202f, 0.47f), floatArrayOf(96f, 213f, 0.62f),
        floatArrayOf(264f, 213f, 0.62f), floatArrayOf(58f, 240f, 0.80f),
        floatArrayOf(302f, 240f, 0.80f), floatArrayOf(72f, 264f, 1.00f),
        floatArrayOf(288f, 264f, 1.00f)
    )
    private val MEN_DRESS = intArrayOf(
        0xFF1F3A6E.toInt(), 0xFF2E6B4F.toInt(), 0xFF7A1F2B.toInt(), 0xFF5A4632.toInt(), 0xFF23232B.toInt()
    )
    private val DRESS = intArrayOf(
        0xFFD7263D.toInt(), 0xFFF2B705.toInt(), 0xFF12998E.toInt(), 0xFF7B4BB7.toInt(),
        0xFFF26A9B.toInt(), 0xFF2F6FD0.toInt(), 0xFFF5F0E6.toInt()
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private class Season(val daysLeft: Int?, val since: Int?, val year: Int)

    private fun seasonOf(today: Calendar): Season {
        // since = số ngày kể từ Mùng 1 (0..29)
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
    fun render(today: Calendar, minute: Int, weatherCode: Int, sky: SkyTime.Sky, rounded: Boolean = true): Bitmap {
        val bmp = Bitmap.createBitmap(720, 540, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(SCALE, SCALE)
        if (rounded) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 270f, 24f, 24f, Path.Direction.CW) })

        val period = sky.period
        val wx = SkyWeather.of(weatherCode)
        val lampsOn = sky.lampsOn

        drawSky(cv, period, wx, sky.sunProgress(minute))
        if (period == 3 && wx.overcast < 0.45f) drawMoon(cv, today, minute, sky)
        drawStreet(cv)

        // Phủ tối / u ám lên trời + phố TRƯỚC, rồi mới vẽ cửa sổ để đèn không bị tối theo
        val dim = intArrayOf(0x08, 0x00, 0x10, 0x2E)[period] // độ tối của trời + phố
        val dimColor = Color.argb(dim, 5, 10, 40)
        val itemDimColor = Color.argb(dim / 3, 5, 10, 40) // hoa và người tối rất nhẹ để giữ màu
        val grayColor = if (wx.overcast >= 0.5f) Color.argb((wx.overcast * 70).toInt(), 60, 72, 100) else 0
        cv.drawColor(dimColor)
        cv.drawColor(grayColor)
        // Khuya (23h - 6h): nhà tắt đèn, đèn lồng vẫn sáng, chậu cây lên dây đèn
        val lateNight = minute >= PEOPLE_UNTIL || minute < PEOPLE_FROM
        drawWindows(cv, lampsOn && !lateNight)

        if (lampsOn) drawStreetGlow(cv)

        val season = seasonOf(today)
        // Đang mùa chợ hoa: từ lúc hoa bắt đầu nở tới trước khi rụng hết
        val flowering = season.daysLeft != null || (season.since != null && season.since < 29)
        if (flowering) drawStringLanterns(cv, lampsOn && !lateNight)
        // Pháo hoa: đêm Giao Thừa và các đêm Mùng 1..10, từ khi trời tối đến 6h sáng.
        // Sau 0h vẫn tính là đêm hôm trước, nên rạng sáng Mùng 11 (since = 10) còn pháo hoa.
        val since = season.since
        val fireworks = if (minute < PEOPLE_FROM) {
            since != null && since <= 10
        } else {
            minute >= 12 * 60 && period == 3 && (season.daysLeft == 1 || (since != null && since <= 9))
        }
        if (fireworks) {
            val day = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
            drawFireworks(cv, Random(day * 48 + minute / 30))
        }
        // Vẽ chậu và người theo thứ tự xa -> gần để che nhau đúng phối cảnh
        val items = mutableListOf<Pair<Float, () -> Unit>>()
        for ((i, p) in POTS.withIndex()) items.add(p[1] to { drawPot(cv, i, p, season) })

        if (flowering && minute >= PEOPLE_FROM && minute < PEOPLE_UNTIL) {
            val rainy = wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM
            // Seed theo khung 30 phút: mỗi lần cập nhật đổi số người / chỗ đứng / động tác / màu áo.
            // Vẽ lại trong cùng khung (vd vừa lấy thời tiết mới) thì giữ nguyên.
            val daySeed = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
            val rnd = Random(daySeed * 48 + minute / 30)
            val count = PEOPLE_MIN + rnd.nextInt(PEOPLE_MAX - PEOPLE_MIN + 1)
            for ((n, spot) in PEOPLE_SPOTS.toList().shuffled(rnd).take(count).withIndex()) {
                val seed = rnd.nextInt()
                val woman = n % 5 != 1 && n % 5 != 3 // cứ 5 người có 2 nam, nhóm nào cũng có nam
                items.add(spot[1] to { drawPerson(cv, spot, seed, rainy, woman) })
            }
            // Trẻ em (0..2), người bán hoa, người dắt xe đạp chở đào: cùng giờ và luật mưa như mọi người
            val kids = arrayOf(floatArrayOf(122f, 222f, .45f), floatArrayOf(246f, 219f, .42f))
            for (kid in kids.take(rnd.nextInt(3))) {
                val seed = rnd.nextInt()
                val girl = rnd.nextBoolean()
                items.add(kid[1] to { drawPerson(cv, kid, seed, rainy, girl) })
            }
            items.add(229f to { drawSeller(cv, 106f, 229f, rainy) })
            if (rnd.nextBoolean()) items.add(228f to { drawBike(cv, 238f, 228f, rainy) })
        }
        // Chậu và người vẽ trên lớp riêng, phủ tối riêng (chỉ ăn vào nét vẽ, không đè lên cửa sổ)
        val grayLayer = cv.saveLayer(null, tintPaint(grayColor))
        val dimLayer = cv.saveLayer(null, tintPaint(itemDimColor))
        items.sortedBy { it.first }.forEach { it.second() }
        cv.restoreToCount(dimLayer)
        cv.restoreToCount(grayLayer)

        // Vẽ sau lớp phủ tối để đèn sáng rõ; hoa rụng hết thì cất dây đèn
        if (lateNight && flowering) for (p in POTS) drawFairyLights(cv, p)

        drawLantern(cv, 24f, lampsOn)
        drawLantern(cv, 336f, lampsOn)
        drawFalling(cv, wx)
        return bmp
    }

    private fun circle(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        cv.drawCircle(x, y, r, fill)
    }

    private fun rect(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, radius: Float = 0f) {
        fill.color = color
        cv.drawRoundRect(l, t, r, b, radius, radius, fill)
    }

    private fun poly(cv: Canvas, color: Int, vararg p: Float) {
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
        path.close()
        fill.color = color
        cv.drawPath(path, fill)
    }

    /** Trăng đi một cung bên phải khối đồng hồ, phía trên mái nhà, pha theo ngày âm. */
    private fun drawMoon(cv: Canvas, today: Calendar, minute: Int, sky: SkyTime.Sky) {
        val t = MoonPainter.nightProgress(minute, sky.riseMin, sky.setMin)
        val x = 286f + 36f * t
        val y = 74f - 26f * kotlin.math.sin(t * Math.PI).toFloat()
        MoonPainter.draw(cv, x, y, 14f, MoonPainter.lunarDayOf(today), 0xFFF4F1D8.toInt())
    }

    private fun drawSky(cv: Canvas, period: Int, wx: SkyWeather, sunT: Float) {
        val sky = arrayOf(
            intArrayOf(0xFF7FB6E8.toInt(), 0xFFFFD9B0.toInt()),
            intArrayOf(0xFF2F86D6.toInt(), 0xFFA9D8F5.toInt()),
            intArrayOf(0xFF48286E.toInt(), 0xFFF79A5E.toInt()),
            intArrayOf(0xFF1B2A6B.toInt(), 0xFF5560B0.toInt())
        )[period]
        fill.color = Color.BLACK
        fill.color = -0x1 // độ đục của màu trước đó làm mờ cả dải chuyển màu
        fill.shader = LinearGradient(0f, 0f, 0f, 190f, sky[0], sky[1], Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 360f, 270f, fill)
        fill.shader = null

        if (period == 3) {
            val rnd = Random(7)
            repeat(50) { circle(cv, rnd.nextFloat() * 360f, rnd.nextFloat() * 120f, 0.4f + rnd.nextFloat(), 0x99FFFFFF.toInt()) }
        }
        if (wx.overcast < 0.45f) {
            if (period != 3) drawSun(cv, period, sunT) // ban đêm: trăng vẽ riêng ở drawMoon
        }
        if (wx != SkyWeather.CLEAR) {
            val color = when {
                period == 3 -> 0xCC465082.toInt()
                wx.overcast >= 0.6f -> 0xEE9AA3B8.toInt()
                else -> 0xCCFFFFFF.toInt()
            }
            CloudArt.draw(cv, 48f, 112f, 1.05f, color)
            CloudArt.draw(cv, 300f, 72f, 1f, color)
        }
    }

    /**
     * Buổi sáng mặt trời lên dần bên trái khối đồng hồ, buổi chiều hạ dần bên phải
     * (giữa trưa chuyển sang bên phải để không bị khối đồng hồ che).
     */
    private fun drawSun(cv: Canvas, period: Int, t: Float) {
        val morning = t < 0.5f
        val k = if (morning) t * 2f else (1f - t) * 2f // 0 = chân trời, 1 = cao nhất
        val x = if (morning) 38f + 28f * k else 322f - 28f * k
        val y = 88f - 42f * k
        val color = intArrayOf(0xFFFFE08A.toInt(), 0xFFFFF3B0.toInt(), 0xFFFFD58A.toInt())[period]
        circle(cv, x, y, 15f, color)
    }

    private fun tintPaint(color: Int) = Paint().apply {
        colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP)
    }

    /** x, y mái, bề ngang, màu tường. */
    private val HOUSES = arrayOf(
            House(0, 100, 66, 0xFFF0B35A.toInt()), House(66, 118, 48, 0xFFD98A4E.toInt()),
            House(114, 138, 34, 0xFFB96A50.toInt()), House(148, 152, 32, 0xFFC98660.toInt()),
            House(180, 152, 32, 0xFFB47458.toInt()), House(212, 138, 34, 0xFFB96A50.toInt()),
            House(246, 118, 48, 0xFFE0A052.toInt()), House(294, 100, 66, 0xFFD9824A.toInt())
    )

    private fun mix(from: Int, to: Int, t: Float) = Color.rgb(
        (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt(),
        (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt(),
        (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
    )

    private fun drawStreet(cv: Canvas) {
        for ((i, h) in HOUSES.withIndex()) {
            val x = h.x.toFloat()
            val y = h.y.toFloat()
            val w = h.width.toFloat()
            // Phố xa mờ dần: pha màu sương thẳng vào từng nét vẽ (phủ hình chữ nhật sẽ lộ ô vuông quanh mái)
            val far = when (i) { 3, 4 -> 0x66; 2, 5 -> 0x40; 1, 6 -> 0x14; else -> 0 }
            fun haze(color: Int) = mix(color, 0xFF7A68A8.toInt(), far / 255f)
            fill.color = -0x1
            fill.shader = LinearGradient(0f, y, 0f, 195f, haze(h.color), haze(0xFF8A4A38.toInt()), Shader.TileMode.CLAMP)
            cv.drawRect(x, y, x + w, 195f, fill)
            fill.shader = null
            // mái ngói
            poly(cv, haze(0xFF4E2028.toInt()), x - 5f, y + 6f, x + 6f, y - 12f, x + w - 6f, y - 12f, x + w + 5f, y + 6f)
            var tx = x - 2f
            line.strokeWidth = 1.5f
            while (tx < x + w + 3f) {
                line.color = haze(0xFF8A3B38.toInt())
                cv.drawLine(tx + 2f, y - 10f, tx, y + 4f, line)
                circle(cv, tx, y + 5f, 1.3f, haze(0xFFB5563F.toInt()))
                tx += 4f
            }
            rect(cv, x + 5f, y - 13f, x + w - 5f, y - 11f, haze(0xFFB5563F.toInt()))
            // ban công gỗ
            val by = y + 36f
            if (by < 165f) {
                val wood = haze(0xFF4A2620.toInt())
                rect(cv, x + 2f, by, x + w - 2f, by + 2f, wood)
                rect(cv, x + 2f, by - 7f, x + w - 2f, by - 6f, wood)
                var bx = x + 3f
                while (bx < x + w - 2f) { rect(cv, bx, by - 7f, bx + .9f, by, wood); bx += 5f }
            }
            // cửa và câu đối đỏ
            val mid = x + w / 2
            rect(cv, mid - 7f, 172f, mid + 7f, 195f, haze(0xFF3A1A18.toInt()))
            for (dx in floatArrayOf(-11f, 8f)) rect(cv, mid + dx, 171f, mid + dx + 3f, 190f, haze(0xFFC9261E.toInt()))
        }
        rect(cv, 0f, 190f, 360f, 270f, 0xFF6D4258.toInt())
        poly(cv, 0xFF9A6272.toInt(), 148f, 190f, 212f, 190f, 300f, 270f, 60f, 270f)
        for (y in floatArrayOf(199f, 207f, 217f, 230f, 246f, 265f)) {
            val half = 34f + (y - 193f) * 1.15f
            rect(cv, 180f - half, y, 180f + half, y + .7f, 0x666A3C52)
        }
    }

    /** Hai dây đèn lồng ngang phố; tắt cùng giờ phố ngủ. */
    private fun drawStringLanterns(cv: Canvas, on: Boolean) {
        // cao giữa dây, độ võng, x đầu, x cuối, số khoảng, cỡ đèn
        for (r in arrayOf(floatArrayOf(62f, 30f, 0f, 360f, 9f, 4.5f), floatArrayOf(128f, 14f, 100f, 260f, 7f, 2.6f))) {
            val (y0, sag, x0, x1, n) = r
            val size = r[5]
            line.color = 0xFF2A1830.toInt()
            line.strokeWidth = .6f
            cv.drawPath(Path().apply { moveTo(x0, y0); quadTo((x0 + x1) / 2, y0 + sag * 2, x1, y0) }, line)
            for (i in 1 until n.toInt()) {
                val t = i / n
                if (y0 < 100f && t > .25f && t < .75f) continue // chừa khối đồng hồ
                val x = x0 + (x1 - x0) * t
                val y = y0 + 4f * sag * t * (1 - t) + size
                if (on) circle(cv, x, y, size * 2.6f, 0x33FFB040)
                circle(cv, x, y, size, if (on) 0xFFF0441F.toInt() else 0xFF8C1C18.toInt())
                if (on) circle(cv, x, y, size * .45f, 0xFFFFC96A.toInt())
                rect(cv, x - size * .45f, y - size * 1.15f, x + size * .45f, y - size * .85f, 0xFFF4C04E.toInt())
                rect(cv, x - size * .45f, y + size * .85f, x + size * .45f, y + size * 1.15f, 0xFFF4C04E.toInt())
            }
        }
    }

    private data class House(val x: Int, val y: Int, val width: Int, val color: Int)

    private fun drawWindows(cv: Canvas, lit: Boolean) {
        for ((x, y, width, _) in HOUSES) {
            var wy = y + 14f
            while (wy < 172f) {
                var wX = x + 7f
                while (wX < x + width - 10f) {
                    if (lit) {
                        rect(cv, wX - 2.5f, wy - 2.5f, wX + 12.5f, wy + 16.5f, 0x55FFC04A, 6f) // quầng sáng
                        rect(cv, wX, wy, wX + 10f, wy + 14f, 0xFFFFE27A.toInt(), 4f)
                    } else {
                        rect(cv, wX, wy, wX + 10f, wy + 14f, 0x66200A10, 4f)
                    }
                    for (sx in floatArrayOf(wX - 3.5f, wX + 10.5f)) rect(cv, sx, wy, sx + 3f, wy + 14f, 0xFF2F6B62.toInt())
                    rect(cv, wX + 4.6f, wy, wX + 5.4f, wy + 14f, 0x998A4A28.toInt())
                    wX += 18f
                }
                wy += 24f
            }
        }
    }

    /** Quầng sáng ấm hắt xuống đường và hai dãy chậu hoa khi đèn bật. */
    private fun drawStreetGlow(cv: Canvas) {
        fun glow(x: Float, y: Float, r: Float, color: Int) {
            fill.color = Color.BLACK
            fill.color = -0x1 // độ đục của màu trước đó làm mờ cả dải chuyển màu
            fill.shader = RadialGradient(x, y, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            cv.drawCircle(x, y, r, fill)
            fill.shader = null
        }
        glow(180f, 222f, 110f, 0x80FFC56A.toInt())
        glow(40f, 215f, 95f, 0x66FFB45A)
        glow(320f, 215f, 95f, 0x66FFB45A)
    }

    private fun drawPot(cv: Canvas, index: Int, p: FloatArray, season: Season) {
        val (x, base, s, kind) = p
        val mai = kind > 0.5f
        val mouth = base - 30f * s
        val petal = if (mai) 0xFFFFD21F.toInt() else 0xFFFF7FA2.toInt()
        val bud = if (mai) 0xFFC9A53A.toInt() else 0xFFD94F77.toInt()

        fill.color = 0x55100610
        cv.drawOval(x - 27f * s, base - 5f * s, x + 27f * s, base + 5f * s, fill)
        for ((n, b) in BRANCHES.withIndex()) {
            val ax = x + b[0] * s
            val ay = mouth + b[1] * s
            val ex = x + b[4] * s
            val ey = mouth + b[5] * s
            val w = (if (n == 0) 7f else 4f) * s
            FlowerArt.limb(cv, ax, ay, x + b[2] * s, mouth + b[3] * s, ex, ey, w, 1.6f * s)
            // nhánh con ở đầu cành
            val side = if (b[4] < b[0]) -1f else 1f
            FlowerArt.limb(cv, ex, ey, ex + 6f * side * s, ey - 2f * s, ex + 11f * side * s, ey - 11f * s, 1.6f * s, .7f * s)
        }

        val place = Random(1000 + index)                  // vị trí cố định
        val timing = Random(season.year * 31 + index)     // ngày nở / rụng đổi theo năm
        for (i in 0 until FLOWERS) {
            val b = BRANCHES[i % BRANCHES.size]
            val t = 0.3f + 0.7f * place.nextFloat()
            val u = 1f - t
            val fx = x + (u * u * b[0] + 2 * u * t * b[2] + t * t * b[4] + place.nextFloat() * 14f - 7f) * s
            val fy = mouth + (u * u * b[1] + 2 * u * t * b[3] + t * t * b[5] + place.nextFloat() * 14f - 7f) * s
            val bloomAt = 1 + timing.nextInt(TetCountdown.BLOOM_DAYS) // nở khi số ngày còn lại <= bloomAt
            val fallAt = 1 + timing.nextInt(29)                       // rụng vào ngày thứ 1..29 sau Mùng 1
            val litter = 2 + timing.nextInt(3)

            val fallen = season.since != null && fallAt <= season.since
            val open = !fallen && (season.since != null || (season.daysLeft != null && season.daysLeft <= bloomAt))
            when {
                fallen -> {
                    circle(cv, fx, fy, 1.3f * s, 0xFF8A4A30.toInt())
                    val floor = Random(index * 100 + i)
                    repeat(litter) {
                        val px = x + (floor.nextFloat() - 0.5f) * 84f * s
                        val py = base - 4f * s + floor.nextFloat() * 10f * s
                        fill.color = petal
                        cv.save()
                        cv.rotate(floor.nextFloat() * 180f, px, py)
                        cv.drawOval(px - 3.4f * s, py - 1.8f * s, px + 3.4f * s, py + 1.8f * s, fill)
                        cv.restore()
                    }
                }
                open -> FlowerArt.flower(cv, fx, fy, (3.9f + (i % 4) * .35f) * s, mai, i * 23f)
                else -> FlowerArt.bud(cv, fx, fy, 2.2f * s, mai)
            }
            if (!fallen && i % 7 == 0) FlowerArt.leaf(cv, fx, fy, 8f * s, -30f - i * 9f)
        }

        // Chậu vẽ sau cùng phần gốc: thân chậu + vành vàng
        // Chậu men xanh bóng
        fill.color = -0x1
        fill.shader = LinearGradient(x - 19f * s, 0f, x + 19f * s, 0f,
            intArrayOf(0xFF12305C.toInt(), 0xFF4F8AD0.toInt(), 0xFF12305C.toInt()),
            floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(Path().apply {
            moveTo(x - 18f * s, mouth)
            cubicTo(x - 23f * s, mouth + 14f * s, x - 13f * s, base, x - 12f * s, base)
            lineTo(x + 12f * s, base)
            cubicTo(x + 13f * s, base, x + 23f * s, mouth + 14f * s, x + 18f * s, mouth)
            close()
        }, fill)
        fill.shader = null
        rect(cv, x - 21f * s, mouth - 3f * s, x + 21f * s, mouth + 3f * s, 0xFFF4C04E.toInt(), 2f * s)
        rect(cv, x - 7f * s, mouth + 8f * s, x + 7f * s, mouth + 22f * s, 0xFFC9261E.toInt(), 2f * s)
        FlowerArt.flower(cv, x, mouth + 15f * s, 5f * s, true)
    }

    /** Nón lá, hoặc áo mưa trùm kín kèm nón khi trời mưa. */
    private fun drawCapeAndHat(cv: Canvas, x: Float, headY: Float, rainy: Boolean) {
        if (rainy) poly(cv, 0xCC5FB4E8.toInt(), x - 5f, headY + 2f, x + 5f, headY + 2f, x + 13f, headY + 27f, x - 13f, headY + 27f)
        poly(cv, 0xFFEBD7A0.toInt(), x - 9f, headY - 1f, x, headY - 10f, x + 9f, headY - 1f)
    }

    private fun drawSeller(cv: Canvas, x: Float, base: Float, rainy: Boolean) {
        rect(cv, x - 8f, base - 30f, x + 8f, base, 0xFF6B4A8A.toInt(), 6f)
        circle(cv, x, base - 35f, 5f, 0xFF241713.toInt())
        drawCapeAndHat(cv, x, base - 37f, rainy)
        // thúng hoa bên cạnh
        for (i in 0..6) FlowerArt.flower(cv, x + 9f + (i % 4) * 4f, base - 10f - (i % 3) * 3f, 2.6f, i % 2 == 0, i * 31f)
        poly(cv, 0xFFB08A52.toInt(), x + 7f, base - 8f, x + 25f, base - 8f, x + 22f, base, x + 10f, base)
    }

    private fun drawBike(cv: Canvas, x: Float, base: Float, rainy: Boolean) {
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
            line.color = color
            line.strokeWidth = w
            cv.drawLine(x1, y1, x2, y2, line)
        }
        // người dắt xe
        seg(x + 12f, base - 2f, x + 14f, base - 18f, 0xFF23232B.toInt(), 4f)
        rect(cv, x + 8f, base - 40f, x + 20f, base - 16f, 0xFF2E6B4F.toInt(), 5f)
        circle(cv, x + 14f, base - 45f, 5f, 0xFF241713.toInt())
        drawCapeAndHat(cv, x + 14f, base - 47f, rainy)
        for (wx in floatArrayOf(x - 13f, x + 13f)) {
            line.color = 0xFF20141C.toInt()
            line.strokeWidth = 1.6f
            cv.drawCircle(wx, base - 8f, 8f, line)
        }
        val teal = 0xFF12998E.toInt()
        seg(x - 13f, base - 8f, x - 3f, base - 20f, teal, 1.5f)
        seg(x - 3f, base - 20f, x + 9f, base - 19f, teal, 1.5f)
        seg(x + 9f, base - 19f, x + 1f, base - 8f, teal, 1.5f)
        seg(x + 1f, base - 8f, x - 13f, base - 8f, teal, 1.5f)
        seg(x + 13f, base - 8f, x + 8f, base - 25f, teal, 1.5f)
        // cành đào buộc sau xe
        for ((ex, ey) in listOf(-26f to -34f, -18f to -41f, -9f to -40f)) {
            FlowerArt.limb(cv, x - 11f, base - 20f, x - 14f, base - 30f, x + ex, base + ey, 2f, .8f)
            FlowerArt.flower(cv, x + ex, base + ey, 3.4f, false, ex)
            FlowerArt.flower(cv, x + (ex - 11f) / 2, base + (ey - 20f) / 2, 2.8f, false, ey)
        }
    }

    /** Người mặc áo dài nhìn từ sau lưng (cao khoảng 62 đơn vị ở tỉ lệ 1), đứng xem hoặc đưa tay lựa hoa; mưa thì che ô. */
    private fun drawPerson(cv: Canvas, spot: FloatArray, seed: Int, rainy: Boolean, woman: Boolean) {
        val (x, base, s) = spot
        val rnd = Random(seed)
        val colors = if (woman) DRESS else MEN_DRESS
        val dress = colors[rnd.nextInt(colors.size)]
        val bun = rnd.nextInt(3) == 0 // nữ: búi tóc thay vì xõa dài
        val pose = rnd.nextInt(4) // 0 đứng ngắm, 1 lựa hoa, 2 chỉ lên cành, 3 cầm cành hoa vừa mua
        val hat = woman && rnd.nextBoolean()
        // Đứng sát hàng hoa thì quay ra phía hoa, đứng giữa đường thì quay ngẫu nhiên
        val dir = when {
            x < 110f -> -1f
            x > 250f -> 1f
            else -> if (rnd.nextBoolean()) 1f else -1f
        }
        val skin = 0xFFF1C29B.toInt()
        val hair = 0xFF241713.toInt()
        val trousers = if (woman) 0xFFF7F3EC.toInt() else 0xFFD9CDB8.toInt()

        fun px(dx: Float) = x + dx * s
        fun py(dy: Float) = base - dy * s
        fun shape(color: Int, vararg p: Float) =
            poly(cv, color, *FloatArray(p.size) { if (it % 2 == 0) px(p[it]) else py(p[it]) })
        fun stroke(color: Int, width: Float, x1: Float, y1: Float, x2: Float, y2: Float) {
            line.color = color
            line.strokeWidth = width * s
            cv.drawLine(px(x1), py(y1), px(x2), py(y2), line)
        }

        // Bóng dưới chân
        fill.color = 0x40000000
        cv.drawOval(px(-12f), py(2.5f), px(12f), py(-2.5f), fill)
        // Quần
        stroke(trousers, 5f, -3.5f, 18f, -3.5f, 2f)
        stroke(trousers, 5f, 3.5f, 18f, 3.5f, 2f)
        val body = Path().apply {
            if (woman) {
                moveTo(px(-6f), py(43f))
                cubicTo(px(-7f), py(36f), px(-3f), py(33f), px(-4.5f), py(29f))
                cubicTo(px(-6f), py(22f), px(-10f), py(15f), px(-10f), py(9f))
                cubicTo(px(-3f), py(13f), px(4f), py(7f), px(10f), py(10f))
                cubicTo(px(9f), py(18f), px(5f), py(24f), px(4.5f), py(29f))
                cubicTo(px(3f), py(33f), px(7f), py(36f), px(6f), py(43f))
            } else {
                moveTo(px(-8.5f), py(43f))
                quadTo(px(-6f), py(28f), px(-8f), py(14f))
                quadTo(px(0f), py(12f), px(8f), py(14f))
                quadTo(px(6f), py(28f), px(8.5f), py(43f))
            }
            close()
        }
        fill.color = dress
        cv.drawPath(body, fill)
        cv.save()
        cv.clipPath(body)
        rect(cv, px(-12f), py(46f), px(-3f), py(5f), 0x33000000)
        rect(cv, px(3.5f), py(46f), px(12f), py(5f), 0x44FFD08A)
        cv.restore()
        // Đường xẻ tà hai bên
        stroke(trousers, 1.1f, -4.5f, 27f, -6.5f, if (woman) 10f else 14f)
        stroke(trousers, 1.1f, 4.5f, 27f, 6.5f, if (woman) 10f else 14f)
        // Tay phía sau
        stroke(dress, 3.2f, -5f * dir, 41f, -8f * dir, 27f)
        // Tay phía trước theo động tác; trời mưa thì tay này cầm ô
        val handX = dir * if (rainy) 4f else floatArrayOf(8f, 17f, 15f, 11f)[pose]
        val handY = if (rainy) 34f else floatArrayOf(27f, 39f, 55f, 32f)[pose]
        stroke(dress, 3.2f, 5f * dir, 41f, handX, handY)
        circle(cv, px(handX), py(handY), 1.9f * s, skin)
        if (!rainy && pose == 3) {
            stroke(0xFF5A3322.toInt(), 1.3f, handX, handY - 4f, handX + 7f * dir, handY + 24f)
            val petal = if (x < 180f) 0xFFFF7FA2.toInt() else 0xFFFFD21F.toInt()
            for (k in 1..4) {
                val side = if (k % 2 == 0) 2.5f else -2.5f
                circle(cv, px(handX + 1.7f * k * dir + side), py(handY + 6f * k), 2.6f * s, petal)
            }
        }
        // Đầu nhìn từ sau: cổ + tóc, không thấy mặt
        stroke(skin, 3f, 0f, 45f, 0f, 42.5f)
        circle(cv, px(0f), py(50f), 6f * s, hair)
        if (woman) {
            if (bun) circle(cv, px(0f), py(45.5f), 3.6f * s, hair)
            else shape(hair, -6f, 50f, 6f, 50f, 4.5f, 32f, 0f, 29f, -4.5f, 32f)
        } else {
            // Tai + khăn đóng
            circle(cv, px(-6f), py(49f), 1.5f * s, skin)
            circle(cv, px(6f), py(49f), 1.5f * s, skin)
            stroke(dress, 3.6f, -5f, 53.5f, 5f, 53.5f)
        }

        if (rainy) {
            // Cán ô + tán ô
            val ux = 4f * dir
            stroke(0xFF4A3A34.toInt(), 1.4f, ux, 34f, ux, 70f)
            fill.color = DRESS[(DRESS.indexOf(dress) + 3) % DRESS.size]
            cv.drawArc(px(ux - 18f), py(76f), px(ux + 18f), py(52f), 180f, 180f, true, fill)
            stroke(0x66000000, 0.8f, ux, 76f, ux - 9f, 64f)
            stroke(0x66000000, 0.8f, ux, 76f, ux + 9f, 64f)
        } else if (hat) {
            shape(0xFFEBD7A0.toInt(), -11f, 53f, 0f, 63f, 11f, 53f)
        }
    }

    /** Dây đèn quấn zic-zac quanh cây, từ miệng chậu lên ngọn, hẹp dần. */
    private fun drawFairyLights(cv: Canvas, p: FloatArray) {
        val (x, base, s) = p
        val mouth = base - 30f * s
        // x, độ cao so với miệng chậu (ở tỉ lệ 1)
        val turns = floatArrayOf(-21f, 0f, 30f, 16f, -34f, 34f, 32f, 52f, -26f, 68f, 24f, 82f, -10f, 94f, 2f, 102f)
        val colors = intArrayOf(0xFFFFE27A.toInt(), 0xFFFF5A4A.toInt(), 0xFF6CF0A0.toInt(), 0xFF6FC3FF.toInt())
        var n = 0
        for (i in 0 until turns.size - 2 step 2) {
            val x1 = x + turns[i] * s
            val y1 = mouth - turns[i + 1] * s
            val x2 = x + turns[i + 2] * s
            val y2 = mouth - turns[i + 3] * s
            line.color = 0xAA1E3A2A.toInt()
            line.strokeWidth = 1.1f * s
            cv.drawLine(x1, y1, x2, y2, line)
            for (k in 0..4) {
                val t = k / 5f
                val bx = x1 + (x2 - x1) * t
                val by = y1 + (y2 - y1) * t
                val color = colors[n++ % colors.size]
                circle(cv, bx, by, 4.2f * s, (color and 0x00FFFFFF) or 0x55000000) // quầng
                circle(cv, bx, by, 1.8f * s, color)
            }
        }
    }

    /** Pháo hoa tĩnh trên khoảng trời trống (tránh chip và mái nhà). Mỗi 30 phút đổi vị trí, màu. */
    private fun drawFireworks(cv: Canvas, rnd: Random) {
        // x, y, bán kính tối đa
        val spots = listOf(
            floatArrayOf(60f, 68f, 22f), floatArrayOf(300f, 66f, 22f),
            floatArrayOf(92f, 93f, 14f), floatArrayOf(270f, 93f, 14f),
            floatArrayOf(124f, 114f, 15f), floatArrayOf(236f, 114f, 15f),
            floatArrayOf(180f, 122f, 21f)
        )
        val colors = intArrayOf(
            0xFFFFD04D.toInt(), 0xFFFF5F8F.toInt(), 0xFF62E0D0.toInt(),
            0xFFB98CFF.toInt(), 0xFF8CFF6A.toInt(), 0xFFFF8A3D.toInt()
        )
        for ((x, y, r) in spots.shuffled(rnd).take(4 + rnd.nextInt(3))) {
            val color = colors[rnd.nextInt(colors.size)]
            val radius = r * (0.75f + rnd.nextFloat() * 0.25f)
            val rays = 14 + rnd.nextInt(5)
            circle(cv, x, y, radius * 0.7f, (color and 0x00FFFFFF) or 0x26000000) // quầng
            line.color = color
            line.strokeWidth = 1.3f
            for (i in 0 until rays) {
                val a = 2.0 * Math.PI * i / rays
                val cos = Math.cos(a).toFloat()
                val sin = Math.sin(a).toFloat()
                cv.drawLine(x + cos * radius * 0.3f, y + sin * radius * 0.3f,
                    x + cos * radius * 0.78f, y + sin * radius * 0.78f, line)
                circle(cv, x + cos * radius, y + sin * radius, 1.6f, color)
            }
            circle(cv, x, y, 2f, 0xFFFFF4C2.toInt())
        }
    }

    private fun drawLantern(cv: Canvas, x: Float, on: Boolean) {
        line.color = 0xFFE9B95A.toInt()
        line.strokeWidth = 1f
        cv.drawLine(x, 0f, x, 14f, line)
        cv.drawLine(x, 42f, x, 54f, line)
        if (on) {
            circle(cv, x, 27f, 30f, 0x33FFC04A)
            circle(cv, x, 27f, 21f, 0x66FFB347)
            circle(cv, x, 27f, 13f, 0xFFFF4A24.toInt())
            circle(cv, x, 27f, 8f, 0xFFFF9A2E.toInt())
            circle(cv, x, 27f, 4f, 0xFFFFE9A0.toInt()) // lõi đèn
        } else {
            circle(cv, x, 27f, 13f, 0xFFB01E16.toInt())
        }
        rect(cv, x - 6f, 13f, x + 6f, 16f, 0xFFF4C04E.toInt())
        rect(cv, x - 6f, 39f, x + 6f, 42f, 0xFFF4C04E.toInt())
    }

    private fun drawFalling(cv: Canvas, wx: SkyWeather) {
        val (count, dx, dy) = when (wx) {
            SkyWeather.DRIZZLE -> Triple(110, -1f, 4f)
            SkyWeather.RAIN, SkyWeather.STORM -> Triple(90, -4f, 15f)
            SkyWeather.SNOW -> Triple(70, 0f, 0.5f)
            else -> return
        }
        line.color = 0xA6DBEAFF.toInt()
        line.strokeWidth = if (wx == SkyWeather.SNOW) 2.4f else 1f
        val rnd = Random(3)
        repeat(count) {
            val x = rnd.nextFloat() * 370f
            val y = rnd.nextFloat() * 260f
            cv.drawLine(x, y, x + dx, y + dy, line)
        }
    }
}
