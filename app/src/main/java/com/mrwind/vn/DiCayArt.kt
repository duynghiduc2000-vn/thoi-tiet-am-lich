package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Calendar
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tranh của widget "Đi cày". Nét vẽ nằm trong res/raw/di_cay_canh.txt (khung 360x180);
 * bầu trời, mặt trời, trăng, mưa vẽ ở đây để đổi theo giờ, ngày âm và thời tiết.
 */
internal object DiCayArt {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val BANNER_FIRST = setOf("dd_tet", "dd_banh", "dd_sn", "dd_tt", "dd_gs", "dd_tangca")
    private val BANNER_LAST = setOf("dd_hoa", "dd_phao")

    fun isRain(code: Int): Boolean = SkyWeather.of(code).let {
        it == SkyWeather.DRIZZLE || it == SkyWeather.RAIN || it == SkyWeather.STORM
    }

    @Synchronized
    fun render(context: Context, scene: DiCayRenderer.Scene, day: Calendar, minute: Int, code: Int,
               female: Boolean, sky: SkyTime.Sky, card: Boolean = false): Bitmap {
        val bmp = Bitmap.createBitmap(720, 360, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(2f, 2f)
        if (!card) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 20f, 20f, Path.Direction.CW) })

        val wx = SkyWeather.of(code)
        val rain = isRain(code)
        val g = if (female) "f" else "m"
        val sprites = load(context)
        // Làm nền thẻ màn hình khóa thì bỏ bảng chữ (3 dòng đầu hoặc cuối của lớp trang trí)
        fun draw(id: String, period: Int = 0) {
            var rows: List<String> = sprites[id].orEmpty()
            if (card && id in BANNER_FIRST) rows = rows.drop(3)
            if (card && id in BANNER_LAST) rows = rows.dropLast(3)
            paint(cv, rows, period, sky.lampsOn)
        }

        fun outdoor(vararg ids: String) {
            outdoorSky(context, cv, day, minute, wx, sky)
            for (id in ids) draw(id, sky.period)
            if (rain) rain(cv, wx, 0f, 0f, 360f, 160f, 70)
        }

        fun indoor(bg: String, window: String, people: String) {
            draw(bg)
            cv.save()
            cv.clipRect(122f, 30f, 238f, 92f)
            windowSky(context, cv, day, minute, wx, sky)
            cv.restore()
            draw(window)
            draw("${people}_$g")
        }

        when (scene) {
            DiCayRenderer.Scene.COMMUTE_AM, DiCayRenderer.Scene.COMMUTE_PM -> {
                outdoor("pho")
                if (sky.lampsOn || rain) shape(cv, "M 222 97 L 336 122 L 336 158 L 222 104 Z", 0x66FFE58A)
                draw((if (rain) "xemua_" else "xe_") + g, sky.period)
                if (rain) rain(cv, wx, 0f, 0f, 360f, 160f, 25)
            }
            DiCayRenderer.Scene.ARRIVE -> outdoor("nha", (if (rain) "venhamua_" else "venha_") + g)
            DiCayRenderer.Scene.LUNCH -> outdoor("com_$g")
            DiCayRenderer.Scene.CAFE -> outdoor("cafe_$g")
            DiCayRenderer.Scene.BREAKFAST -> outdoor("ansang_$g")
            DiCayRenderer.Scene.MARKET -> outdoor("cho_$g")
            DiCayRenderer.Scene.PARK -> outdoor("vien_$g")
            DiCayRenderer.Scene.GARDEN -> outdoor("cay_$g")
            DiCayRenderer.Scene.COOK -> indoor("an_bg", "an_cua", "bep")
            DiCayRenderer.Scene.MOVIE -> indoor("an_bg", "an_cua", "phim")
            DiCayRenderer.Scene.TEA -> indoor("an_bg", "an_cua", "tra")
            DiCayRenderer.Scene.HOTPOT -> indoor("an_bg", "an_cua", "lau")
            DiCayRenderer.Scene.BOARD_GAME -> indoor("an_bg", "an_cua", "co")
            DiCayRenderer.Scene.OUTING -> outdoor((if (rain) "choimua_" else "choi_") + g)
            DiCayRenderer.Scene.OFFICE_AM, DiCayRenderer.Scene.OFFICE_PM -> indoor("vp_bg", "vp_cua", "lam")
            DiCayRenderer.Scene.NAP -> indoor("vp_bg", "vp_cua", "trua")
            DiCayRenderer.Scene.FAMILY, DiCayRenderer.Scene.HOME_LUNCH -> indoor("an_bg", "an_cua", "toi")
            DiCayRenderer.Scene.RELAX, DiCayRenderer.Scene.HOME_REST -> indoor("an_bg", "an_cua", "nghi")
            DiCayRenderer.Scene.WAKE -> indoor("an_bg", "an_cua", "day")
            DiCayRenderer.Scene.SLEEP -> indoor("ngu_bg", "ngu_cua", "ngu")
            DiCayRenderer.Scene.TET_MARKET -> outdoor("cho_$g", "dd_hoa")
            DiCayRenderer.Scene.TET_CAKE -> { indoor("an_bg", "an_cua", "toi"); draw("dd_banh") }
            DiCayRenderer.Scene.TET_VISIT -> { indoor("an_bg", "an_cua", "toi"); draw("dd_tet"); draw("dd_lixi") }
            DiCayRenderer.Scene.FIREWORKS -> outdoor("nha", "venha_$g", "dd_phao")
            DiCayRenderer.Scene.BIRTHDAY -> { indoor("an_bg", "an_cua", "toi"); draw("dd_sn"); ageCandles(context, cv, day) }
            DiCayRenderer.Scene.MID_AUTUMN -> outdoor("nha", "venha_$g", "dd_tt")
            DiCayRenderer.Scene.XMAS -> { indoor("an_bg", "an_cua", "toi"); draw("dd_gs") }
            DiCayRenderer.Scene.JAM -> outdoor("pho", "dd_ket", (if (rain) "xemua_" else "xe_") + g)
            DiCayRenderer.Scene.MEETING -> { indoor("vp_bg", "vp_cua", "lam"); draw("dd_hop") }
            DiCayRenderer.Scene.MILK_TEA -> { indoor("vp_bg", "vp_cua", "lam"); draw("dd_tra") }
            DiCayRenderer.Scene.OVERTIME -> { indoor("vp_bg", "vp_cua", "lam"); draw("dd_tangca") }
        }
        if (!card) {
            textScrim(cv)
            bottomBar(cv, minute, scene)
        }
        // Nền thẻ: cắt dải 20 đơn vị dưới cùng (chỗ của thanh chữ trên widget)
        return if (card) Bitmap.createBitmap(bmp, 0, 0, 720, 320) else bmp
    }

    // ---------- Nến sinh nhật ----------
    private val digits = arrayOf(
        "M 0 0 L 8 0 L 8 14 L 0 14 Z", "M 1 3 L 4 0 L 4 14", "M 0 0 L 8 0 L 8 7 L 0 7 L 0 14 L 8 14",
        "M 0 0 L 8 0 L 8 14 L 0 14 M 0 7 L 8 7", "M 0 0 L 0 7 L 8 7 M 8 0 L 8 14",
        "M 8 0 L 0 0 L 0 7 L 8 7 L 8 14 L 0 14", "M 8 0 L 0 0 L 0 14 L 8 14 L 8 7 L 0 7",
        "M 0 0 L 8 0 L 3 14", "M 0 0 L 8 0 L 8 14 L 0 14 Z M 0 7 L 8 7", "M 8 7 L 0 7 L 0 0 L 8 0 L 8 14 L 0 14"
    )

    /** Nến hình số = số tuổi tròn trong ngày sinh nhật. Chưa có năm sinh hợp lệ thì cắm 1 cây nến thường. */
    private fun ageCandles(context: Context, cv: Canvas, day: Calendar) {
        val born = PersonalInfoStore.load(context)?.year ?: 0
        val age = day.get(Calendar.YEAR) - born
        val s = if (born > 0 && age in 1..120) age.toString() else ""
        val n = maxOf(s.length, 1)
        var x = 182f - (n * 12f - 4f) / 2f
        for (i in 0 until n) {
            cv.save()
            cv.translate(x, 99f)
            val d = if (s.isEmpty()) "M 4 0 L 4 14" else digits[s[i] - '0']
            for ((color, width) in listOf(0xFFFFFFFF.toInt() to 5f, 0xFF2F80C9.toInt() to 3f)) {
                line.color = color
                line.strokeWidth = width
                cv.drawPath(parse(d), line)
            }
            circle(cv, 4f, -6f, 2.8f, 0xFFFFB300.toInt())
            circle(cv, 4f, -5f, 1.3f, 0xFFFFF2A0.toInt())
            cv.restore()
            x += 12f
        }
    }

    // ---------- Bầu trời ----------
    private fun colors(period: Int, rain: Boolean): Pair<Int, Int> {
        if (rain && period != 3) return 0xFF7D93A8.toInt() to 0xFFC3CFD8.toInt()
        val top = intArrayOf(0xFF7FC4EC.toInt(), 0xFF4FA3E0.toInt(), 0xFF7A4A8C.toInt(), 0xFF101638.toInt())[period]
        val bottom = intArrayOf(0xFFFFE2B8.toInt(), 0xFFD2ECFA.toInt(), 0xFFFFA878.toInt(), 0xFF33407A.toInt())[period]
        return top to bottom
    }

    /** Mặt trời / trăng đi theo vòng cung từ (x0) đến (x0 + width), đỉnh cao hơn chân cung [rise]. */
    private fun celestial(context: Context, cv: Canvas, day: Calendar, minute: Int, wx: SkyWeather, sky: SkyTime.Sky,
                          x0: Float, width: Float, base: Float, rise: Float, r: Float) {
        if (wx.overcast >= 0.45f) return
        val night = sky.period == 3
        val t = if (night) MoonPainter.nightProgress(context, minute) else sky.sunProgress(minute)
        val x = x0 + width * t
        val y = base - rise * sin(t * PI).toFloat()
        if (night) {
            circle(cv, x, y, r * 1.8f, 0x18FFF0C0)
            MoonPainter.draw(cv, x, y, r, MoonPainter.lunarDayOf(day), 0xFFF6F0D4.toInt())
        } else {
            circle(cv, x, y, r * 1.8f, 0x33FFD860)
            circle(cv, x, y, r, if (sky.period == 2) 0xFFFF6A3D.toInt() else 0xFFFFD23C.toInt())
        }
    }

    private fun gradient(cv: Canvas, h: Float, c: Pair<Int, Int>) {
        fill.color = -0x1
        fill.shader = LinearGradient(0f, 0f, 0f, h, c.first, c.second, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 360f, 180f, fill)
        fill.shader = null
    }

    private fun stars(cv: Canvas, x0: Float, w: Float, h: Float, n: Int) {
        val rnd = Random(11)
        repeat(n) { circle(cv, x0 + rnd.nextFloat() * w, rnd.nextFloat() * h, .4f + rnd.nextFloat(), 0xCCFFF3C4.toInt()) }
    }

    private fun cloudColor(wx: SkyWeather, night: Boolean) =
        if (night) 0x557880A8 else if (wx.overcast >= 0.6f) 0xEE93A0B4.toInt() else 0xD9FFFFFF.toInt()

    private fun outdoorSky(context: Context, cv: Canvas, day: Calendar, minute: Int, wx: SkyWeather, sky: SkyTime.Sky) {
        val night = sky.period == 3
        gradient(cv, 140f, colors(sky.period, wx.overcast >= 0.5f && wx != SkyWeather.FOG))
        if (night && wx.overcast < 0.45f) stars(cv, 120f, 230f, 70f, 26)
        celestial(context, cv, day, minute, wx, sky, 156f, 116f, 76f, 50f, 11f)
        CloudArt.draw(cv, 150f, 58f, .55f, cloudColor(wx, night))
        if (wx != SkyWeather.CLEAR) CloudArt.draw(cv, 250f, 56f, .8f, cloudColor(wx, night))
        // Đồi xa
        val hill = intArrayOf(0xFF9CC78C.toInt(), 0xFFA9CF94.toInt(), 0xFFB9786A.toInt(), 0xFF27365C.toInt())[sky.period]
        shape(cv, "M 0 118 Q 55 80 125 112 Q 190 134 260 104 Q 310 92 360 98 L 360 180 L 0 180 Z", hill)
        if (wx == SkyWeather.FOG) rect(cv, 0f, 60f, 360f, 160f, 0x66E6ECF0)
    }

    private fun windowSky(context: Context, cv: Canvas, day: Calendar, minute: Int, wx: SkyWeather, sky: SkyTime.Sky) {
        val night = sky.period == 3
        gradient(cv, 95f, colors(sky.period, wx.overcast >= 0.5f && wx != SkyWeather.FOG))
        if (night && wx.overcast < 0.45f) stars(cv, 122f, 116f, 70f, 14)
        celestial(context, cv, day, minute, wx, sky, 132f, 96f, 70f, 31f, 7f)
        if (wx != SkyWeather.CLEAR) CloudArt.draw(cv, 205f, 52f, .45f, cloudColor(wx, night))
        val city = intArrayOf(0xFF8FA9C4.toInt(), 0xFF7F9FBE.toInt(), 0xFF5B4A74.toInt(), 0xFF1D2547.toInt())[sky.period]
        shape(cv, "M 122 92 L 122 70 L 140 70 L 140 56 L 160 56 L 160 78 L 176 78 L 176 50 L 198 50 L 198 80 " +
            "L 216 80 L 216 64 L 238 64 L 238 92 Z", city)
        if (sky.lampsOn) for ((x, y) in listOf(128f to 76f, 145f to 62f, 152f to 72f, 182f to 57f, 189f to 68f,
            221f to 70f, 229f to 78f)) rect(cv, x, y, x + 4f, y + 5f, 0xFFFFD66B.toInt())
        if (wx == SkyWeather.FOG) rect(cv, 122f, 30f, 238f, 92f, 0x66E6ECF0)
        if (wx == SkyWeather.STORM) shape(cv, "M 150 30 L 142 50 L 150 49 L 144 68 L 160 43 L 151 45 L 158 30 Z",
            0xFFFFF2A0.toInt())
        if (wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM) rain(cv, wx, 122f, 30f, 116f, 62f, 28)
    }

    private fun rain(cv: Canvas, wx: SkyWeather, x0: Float, y0: Float, w: Float, h: Float, n: Int) {
        val heavy = wx != SkyWeather.DRIZZLE
        val rnd = Random(3)
        line.color = 0xAADBEAFF.toInt()
        line.strokeWidth = .8f
        repeat(n) {
            val x = x0 + rnd.nextFloat() * (w + 4f)
            val y = y0 + rnd.nextFloat() * h
            cv.drawLine(x, y, x - if (heavy) 3f else 1f, y + if (heavy) 11f else 4f, line)
        }
    }

    // ---------- Lớp phủ ----------
    private fun textScrim(cv: Canvas) {
        fill.color = -0x1
        fill.shader = RadialGradient(
            20f, 35f, 150f, intArrayOf(0x88140A28.toInt(), 0x55140A28, 0x00140A28),
            floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP
        )
        cv.drawRect(0f, 0f, 200f, 120f, fill)
        fill.shader = RadialGradient(345f, 25f, 85f, 0x77140A28, 0x00140A28, Shader.TileMode.CLAMP)
        cv.drawRect(250f, 0f, 360f, 120f, fill)
        fill.shader = null
    }

    /** Thanh dưới; vạch vàng là tiến độ ngày làm từ 06:00 đến 18:00. */
    private fun bottomBar(cv: Canvas, minute: Int, scene: DiCayRenderer.Scene) {
        rect(cv, 0f, 160f, 360f, 180f, 0xFF8F1D1A.toInt())
        val work = (scene >= DiCayRenderer.Scene.COMMUTE_AM && scene <= DiCayRenderer.Scene.COMMUTE_PM) ||
            scene >= DiCayRenderer.Scene.JAM
        if (work) rect(cv, 0f, 160f, 360f * ((minute - 360) / 720f).coerceIn(0f, 1f), 163f, 0xFFF4C04E.toInt())
    }

    // ---------- Đọc và vẽ file cảnh ----------
    private var cache: Map<String, List<String>>? = null

    private fun load(context: Context): Map<String, List<String>> = cache ?: run {
        val map = HashMap<String, MutableList<String>>()
        var current: MutableList<String>? = null
        val rows = ArrayList<String>() // các dòng gốc; dòng "=N" dùng lại dòng thứ N
        context.resources.openRawResource(R.raw.di_cay_canh).bufferedReader().forEachLine { row ->
            if (row.startsWith("@")) current = ArrayList<String>().also { map[row.substring(1)] = it }
            else if (row.startsWith("=")) current?.add(rows[row.substring(1).toInt()])
            else if (row.isNotEmpty()) { rows.add(row); current?.add(row) }
        }
        map.also { cache = it }
    }

    /** Dòng: màu|độ dày (0 = tô)|đường vẽ|cờ ('l' luôn sáng, 'n' chỉ hiện khi lên đèn). */
    private fun paint(cv: Canvas, rows: List<String>, period: Int, lampsOn: Boolean) {
        for (row in rows) {
            val f = row.split('|')
            if (f[0] == "T") {
                text.color = color(f[1], 0)
                text.textSize = f[2].toFloat()
                cv.drawText(f[5], f[3].toFloat(), f[4].toFloat(), text)
                continue
            }
            val flag = f[3]
            if (flag == "n" && !lampsOn) continue
            val c = color(f[0], if (flag.isEmpty()) period else 0)
            val width = f[1].toFloat()
            if (width == 0f) {
                fill.color = c
                cv.drawPath(parse(f[2]), fill)
            } else {
                line.color = c
                line.strokeWidth = width
                cv.drawPath(parse(f[2]), line)
            }
        }
    }

    /** "#RRGGBB" hoặc "#RRGGBBAA"; hoàng hôn ngả ấm, ban đêm ngả xanh tối. */
    private fun color(hex: String, period: Int): Int {
        val v = hex.substring(1).toLong(16)
        val a = if (hex.length == 9) (v and 255).toInt() else 255
        val rgb = (if (hex.length == 9) v shr 8 else v).toInt()
        var r = rgb shr 16 and 255
        var g = rgb shr 8 and 255
        var b = rgb and 255
        if (period == 2) { g = (g * .82f).toInt(); b = (b * .78f).toInt() }
        if (period == 3) { r = (r * .48f).toInt(); g = (g * .54f).toInt(); b = (b * .76f).toInt() }
        return Color.argb(a, r, g, b)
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

    private fun shape(cv: Canvas, d: String, color: Int) {
        fill.color = color
        cv.drawPath(parse(d), fill)
    }

    private fun circle(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        cv.drawCircle(x, y, r, fill)
    }

    private fun rect(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color
        cv.drawRect(l, t, r, b, fill)
    }
}
