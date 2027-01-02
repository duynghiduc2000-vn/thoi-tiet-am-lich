package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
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
        val bmp = Bitmap.createBitmap(1080, 540, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(3f, 3f)
        if (!card) cv.clipPath(Path().apply { addRoundRect(0f, 0f, 360f, 180f, 20f, 20f, Path.Direction.CW) })

        val wx = SkyWeather.of(code)
        val rain = isRain(code)
        val g = if (female) "f" else "m"
        // Quán ăn, món ăn đổi theo ngày
        val sprites = DiCayQuan.thay(load(context), day, g)
        // Người nhà trong tranh theo Thông tin cá nhân; chưa lưu = độc thân, chưa có con
        val family = PersonalInfoStore.load(context)
        // Buổi sáng đi làm (kể cả kẹt xe) thì chở con đi học
        val school = scene == DiCayRenderer.Scene.COMMUTE_AM || (scene == DiCayRenderer.Scene.JAM && minute < 720)
        // Làm nền thẻ màn hình khóa thì bỏ bảng chữ (3 dòng đầu hoặc cuối của lớp trang trí)
        val alone = family == null || (!family.married && family.children == 0)
        val lunarMonth = LunarCalendar.convertSolarToLunar(day.get(Calendar.DAY_OF_MONTH),
            day.get(Calendar.MONTH) + 1, day.get(Calendar.YEAR)).month
        val festive = (lunarMonth == 12 || lunarMonth == 1) && scene != DiCayRenderer.Scene.BIRTHDAY
        var target = cv
        fun draw(id: String, period: Int = 0) {
            var rows: List<String> = sprites[id].orEmpty()
            if (card && id in BANNER_FIRST) rows = rows.drop(3)
            if (card && id in BANNER_LAST) rows = rows.dropLast(3)
            // Đèn lồng chỉ treo dịp Tết (chợ giữ nguyên); dd_tet không treo thêm đèn thứ hai
            if (id == "dd_tet" || (!festive && (!id.startsWith("cho_") || scene == DiCayRenderer.Scene.BIRTHDAY)))
                rows = noLanterns(rows)
            paint(target, rows, period, sky.lampsOn, family, sprites, school, female) { c, row -> tune(c, id, row, alone, family, scene, period) }
            // Độc thân, chưa có con: mẹ chơi cờ, vào bếp cùng
            if (alone && (id.startsWith("co_") || id.startsWith("bep_")))
                paint(target, sprites[id.substringBefore('_') + "_me"].orEmpty(), period, sky.lampsOn, family, sprites, false, female)
        }

        /** Lớp tiền cảnh: tô khối nhẹ và đổ bóng, dùng chung cho mọi cảnh. */
        fun lit(id: String, period: Int = 0) {
            val layer = Bitmap.createBitmap(1080, 540, Bitmap.Config.ARGB_8888)
            target = Canvas(layer).apply { scale(3f, 3f) }
            draw(id, period)
            fill.color = -0x1
            fill.shader = LinearGradient(0f, 50f, 0f, 160f, 0x00301E46, 0x38301E46, Shader.TileMode.CLAMP)
            fill.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            target.drawRect(0f, 0f, 360f, 180f, fill)
            fill.xfermode = null
            fill.shader = null
            target = cv
            val alpha = layer.extractAlpha()
            fill.color = 0x38201020
            cv.drawBitmap(alpha, null, RectF(2f, 1.5f, 362f, 181.5f), fill)
            cv.drawBitmap(layer, null, RectF(0f, 0f, 360f, 180f), null)
            alpha.recycle()
            layer.recycle()
        }

        fun outdoor(vararg ids: String) {
            outdoorSky(context, cv, day, minute, wx, sky)
            if (TOWN.any { ids[0].startsWith(it) }) town(cv, sky)
            if (ids[0].startsWith("cho_")) {
                for ((x, r) in listOf(36f to 30f, 305f to 46f, (if (alone) 192f else 176f) to 30f))
                    oval(cv, x - r, 146f, x + r, 155f, 0x30321E14)
            }
            if (ids[0].startsWith("choi")) {
                cv.save()
                cv.translate(-48f, 0f)
                cart(cv)
                cv.restore()
            }
            for (id in ids) {
                // Ban đêm người trước cửa được đèn nhà hắt sáng, không bị ám xám
                val p = if (id.startsWith("venha") && sky.period == 3) 2 else sky.period
                if (id == "pho" || id == "nha") draw(id, p) else lit(id, p)
            }
            if (rain) rain(cv, wx, 0f, 0f, 360f, 160f, 70)
        }

        fun indoor(bg: String, window: String, people: String?) {
            draw(bg)
            cv.save()
            cv.clipRect(122f, 30f, 238f, 92f)
            windowSky(context, cv, day, minute, wx, sky)
            cv.restore()
            draw(window)
            if (people != null) lit("${people}_$g")
            if (scene == DiCayRenderer.Scene.OVERTIME) {
                rect(cv, 0f, 0f, 360f, 160f, 0x73101535)
                glow(cv, 107f, 102f, 48f, 0x66BFEFE0)
                glow(cv, 245f, 102f, 48f, 0x66BFEFE0)
            } else if (sky.lampsOn && scene != DiCayRenderer.Scene.SLEEP) {
                glow(cv, 180f, 60f, 170f, 0x40FFC45A)
            }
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
            DiCayRenderer.Scene.MID_AUTUMN -> {
                outdoor("nha", "venha_$g", "dd_tt")
                // Có con thì giơ đèn cao hơn để không che đầu bé
                handLantern(cv, if ((family?.children ?: 0) > 0) 90f else 120f)
            }
            DiCayRenderer.Scene.XMAS -> { indoor("an_bg", "an_cua", "toi"); draw("dd_gs") }
            DiCayRenderer.Scene.JAM -> outdoor("pho", "dd_ket", (if (rain) "xemua_" else "xe_") + g)
            DiCayRenderer.Scene.MEETING -> {
                indoor("vp_bg", "vp_cua", null)
                draw("dd_hop")
                val other = if (female) "m" else "f"
                cv.save()
                cv.translate(-20f, 0f)
                cv.scale(.8f, .8f, 135f, 158f)
                for (r in standing(sprites["choi_$g"].orEmpty())) stroke(cv, r, 0, false)
                cv.restore()
                cv.save()
                cv.translate(390f, 0f)
                cv.scale(-1f, 1f)
                cv.scale(.8f, .8f, 135f, 158f)
                for (r in standing(sprites["choi_$other"].orEmpty())) stroke(cv, r, 0, false)
                cv.restore()
            }
            DiCayRenderer.Scene.MILK_TEA -> { indoor("vp_bg", "vp_cua", "lam"); draw("dd_tra") }
            DiCayRenderer.Scene.OVERTIME -> { indoor("vp_bg", "vp_cua", "lam"); draw("dd_tangca") }
        }
        if (!card) {
            bottomBar(cv, minute, scene)
        }
        // Nền thẻ: cắt dải 20 đơn vị dưới cùng (chỗ của thanh chữ trên widget)
        return if (card) Bitmap.createBitmap(bmp, 0, 0, 1080, 480) else bmp
    }

    // ---------- Chỉnh bố cục và đồ dùng chung ----------
    private val TOWN = listOf("cho_", "choi", "com_", "cafe_", "ansang_", "vien_")

    private fun bounds(row: String): RectF? {
        val f = row.split('|')
        if (f.size < 4 || f[0] == "T" || !f[0].startsWith("#")) return null
        return RectF().also { parse(f[2]).computeBounds(it, true) }
    }

    /** Bỏ đèn lồng: dây treo bắt đầu từ mép trên, cùng mọi nét nằm quanh dây đó. */
    private fun noLanterns(rows: List<String>): List<String> {
        val cords = rows.mapNotNull { bounds(it) }.filter { it.top <= 0.5f && it.width() < 1f && it.bottom < 70f }
        return rows.filterNot { row ->
            val b = bounds(row)
            b != null && cords.any { b.left >= it.left - 10f && b.right <= it.left + 10f && b.bottom <= it.bottom + 28f }
        }
    }

    /** Dời / thu nhỏ vài nhóm nét để tranh không che nhau và chừa chỗ cho chữ. */
    private fun tune(cv: Canvas, id: String, row: String, alone: Boolean, family: PersonalInfo?,
                     scene: DiCayRenderer.Scene, period: Int): Boolean {
        val b = bounds(row) ?: return true
        // Cây ven đường: thay nét cũ trong file cảnh bằng một hàm cây dùng chung
        if (TREES.any { id.startsWith(it) }) {
            val f = row.split('|')
            if (f[0] == "#7A5138" && b.height() >= 25f) {
                tree(cv, b.centerX(), b.bottom, b.width() * .9f, b.top, period)
                return false
            }
            if (f[0] in LEAVES && f[1] == "0" && b.width() >= 14f && b.height() >= 14f) return false
        }
        // Cả nhà 5 người: nới chỗ ngồi quanh bàn
        val crowded = id.startsWith("toi_") && family?.married == true && family.children >= 2
        // Giao thừa: ngước đầu xem pháo hoa
        if (id.startsWith("venha_") && scene == DiCayRenderer.Scene.FIREWORKS && b.left >= 175f &&
            b.right <= 210f && b.bottom <= 122f && b.height() < 34f && b.centerY() < 104f) cv.rotate(-14f, 191f, 104f)
        when {
            // Vào bếp với mẹ: dời người nấu, nồi canh, đĩa quả cho khỏi khung âm lịch che và chừa chỗ cho mẹ
            id.startsWith("bep_") && alone && b.left >= 105f && b.right <= 152f && b.top >= 68f &&
                b.top < 130f && b.bottom <= 142f -> cv.translate(50f, 0f)
            id.startsWith("bep_") && alone && b.left >= 158f && b.right <= 208f && b.top >= 72f &&
                b.bottom <= 123f -> cv.translate(44f, 0f)
            id.startsWith("bep_") && alone && b.left >= 255f && b.right <= 296f && b.top >= 108f &&
                b.bottom <= 126f -> cv.translate(-150f, 0f)
            // Xúc xắc đặt lên bàn cờ để chân mẹ không che
            id.startsWith("co_") && alone && b.left >= 225f && b.right <= 236f && b.top >= 147f -> cv.translate(-57f, -5f)
            // Chơi cờ với mẹ: mèo dời sang phải, nhường chỗ cho mẹ
            id.startsWith("co_") && alone && b.left >= 230f && b.right <= 270f && b.top >= 125f -> cv.translate(44f, 0f)
            // Cánh tay và bàn tay của người ngồi bên trái đi cùng thân
            crowded && b.top >= 117f && b.bottom <= 131f && b.left >= 100f && b.right <= 137f -> cv.translate(-16f, 0f)
            crowded && b.top >= 65f && b.bottom <= 143f && b.left >= 70f && b.right <= 116f -> cv.translate(-16f, 0f)
            crowded && b.top >= 65f && b.bottom <= 143f && b.left >= 128f && b.right <= 168f -> cv.translate(14f, 0f)
            crowded && b.top >= 65f && b.bottom <= 143f && b.left >= 248f && b.right <= 288f -> cv.translate(8f, 0f)
            // Đồng hồ treo tường không bị cây che
            (id == "vp_bg" || id.startsWith("trua_")) && b.left >= 294f && b.right <= 326f &&
                b.top >= 62f && b.bottom <= 98f -> cv.translate(-20f, -14f)
            id.startsWith("cho_") && b.right <= 118f -> cv.scale(.72f, .72f, 8f, 156f)
            id.startsWith("cho_") && alone && b.left > 118f && b.right < 240f && b.top >= 55f -> cv.translate(16f, 0f)
            id == "dd_hoa" && b.right <= 60f -> cv.scale(.65f, .65f, 2f, 158f)
            id == "dd_hoa" && b.left >= 300f -> cv.scale(.65f, .65f, 358f, 158f)
            id.startsWith("com_") && b.left >= 122f && b.right <= 172f && b.top >= 70f && b.bottom <= 142f -> cv.translate(9f, 0f)
            id.startsWith("trua_") && b.left >= 52f && b.right <= 94f && b.top >= 78f -> cv.translate(24f, 0f)
        }
        return true
    }

    /** Người đứng một mình trong cảnh đi chơi (bỏ vợ/chồng, con, thú cưng). */
    private fun standing(rows: List<String>): List<String> {
        var inBlock = false
        return rows.filter { row ->
            if (row.startsWith("{")) {
                if (!row.startsWith("{h") && !row.startsWith("{anh")) inBlock = true
                false
            } else if (row == "}") {
                inBlock = false
                false
            } else {
                val b = bounds(row)
                !inBlock && b != null && b.left >= 112f && b.right <= 160f && b.top >= 60f
            }
        }
    }

    /** Lồng đèn ông sao cầm tay, cán nối từ bàn tay nhân vật. */
    private fun handLantern(cv: Canvas, y: Float) {
        line.color = 0xFF8A5A2B.toInt()
        line.strokeWidth = 1.6f
        cv.drawLine(214f, 109f, 229f, y - 16f, line)
        line.strokeWidth = .7f
        cv.drawLine(229f, y - 16f, 229f, y - 9f, line)
        glow(cv, 229f, y, 22f, 0x88FFD23C.toInt())
        val star = Path()
        for (i in 0 until 10) {
            val a = -PI / 2 + i * PI / 5
            val r = if (i % 2 == 0) 11f else 4.6f
            val px = 229f + r * kotlin.math.cos(a).toFloat()
            val py = y + r * sin(a).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        fill.color = 0xFFE8412E.toInt()
        cv.drawPath(star, fill)
        circle(cv, 229f, y, 3.2f, 0xFFFFD23C.toInt())
    }

    private fun oval(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color
        cv.drawOval(l, t, r, b, fill)
    }

    private fun glow(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = -0x1
        fill.shader = RadialGradient(x, y, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, r, fill)
        fill.shader = null
    }

    /** Phố xa và cây: vẽ bằng một vòng lặp, không thêm dữ liệu vào file cảnh. */
    private fun town(cv: Canvas, sky: SkyTime.Sky) {
        val dim = sky.period == 3
        val walls = intArrayOf(0x99D69678.toInt(), 0x99E8C482.toInt(), 0x9996B4C4.toInt())
        listOf(0f, 30f, 56f, 88f, 236f, 268f, 300f, 330f).forEachIndexed { i, x ->
            val top = 124f - intArrayOf(24, 36, 22, 32)[i % 4]
            rect(cv, x, top, x + 28f, 140f, if (dim) 0xAA323C64.toInt() else walls[i % 3])
            shape(cv, "M ${x - 2} $top L ${x + 14} ${top - 10} L ${x + 30} $top Z", if (dim) 0xAA4A3040.toInt() else 0x99AA5A46.toInt())
            for (w in 0..1) rect(cv, x + 5f + w * 12f, top + 6f, x + 11f + w * 12f, top + 13f,
                if (sky.lampsOn) 0xDDFFD66B.toInt() else 0xAAFFF4D6.toInt())
        }
        for (x in listOf(118f, 262f)) tree(cv, x, 140f, 11f, 128f, sky.period)
    }

    private val TREES = listOf("pho", "com_", "cafe_", "choi", "ansang_", "vien_", "cay_")
    private val LEAVES = setOf("#4F9447", "#57A04C", "#74B65C")

    // Tán cây: mỗi bộ ba là (lệch ngang, lệch dọc, bán kính), tính theo bề rộng gốc
    private val CROWN = floatArrayOf(-.72f, .22f, .56f, .72f, .22f, .56f, 0f, .32f, .66f,
        -.48f, -.26f, .62f, .5f, -.22f, .6f, 0f, -.52f, .66f)

    private fun tree(cv: Canvas, x: Float, base: Float, u: Float, top: Float, period: Int) {
        oval(cv, x - u * .8f, base - 2.5f, x + u * .8f, base + 2.5f, 0x33301E10)
        shape(cv, "M ${x - u * .22f} $base Q ${x - u * .08f} ${base - u * .4f} ${x - u * .09f} ${top - u * .2f} " +
            "L ${x + u * .09f} ${top - u * .2f} Q ${x + u * .08f} ${base - u * .4f} ${x + u * .24f} $base Z",
            color("#7A5138", period))
        line.color = color("#7A5138", period)
        line.strokeWidth = u * .09f
        cv.drawLine(x, top + u * .35f, x - u * .45f, top - u * .15f, line)
        cv.drawLine(x, top + u * .15f, x + u * .45f, top - u * .3f, line)
        val y = top - u * .45f
        // 3 lớp: viền tối, thân lá, mảng nắng
        for ((hex, shift, scale) in listOf(Triple("#3F7D45", 0f, 1f), Triple("#57A04C", -.07f, .84f),
                Triple("#7CC062", -.17f, .48f))) {
            val c = color(hex, period)
            for (i in CROWN.indices step 3)
                circle(cv, x + (CROWN[i] + shift) * u, y + (CROWN[i + 1] + shift) * u, CROWN[i + 2] * u * scale, c)
        }
    }

    /** Xe kem và bóng bay cho cảnh đi chơi. */
    private fun cart(cv: Canvas) {
        rect(cv, 268f, 122f, 302f, 142f, 0xFFF07BA0.toInt())
        shape(cv, "M 264 108 Q 285 92 306 108 Z", 0xFFF4C04E.toInt())
        rect(cv, 284f, 108f, 286f, 122f, 0xFF8A5A3A.toInt())
        for (x in listOf(274f, 296f)) circle(cv, x, 144f, 5f, 0xFF2A2230.toInt())
        listOf(0xFFE8412E, 0xFF4EA5E0, 0xFF5BC8A0).forEachIndexed { i, c ->
            rect(cv, 309f + i * 7f, 96f + i % 2 * 6f, 309.6f + i * 7f, 122f, 0x99FFFFFF.toInt())
            circle(cv, 309f + i * 7f, 92f + i % 2 * 6f, 5f, c.toInt())
        }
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
            else if (row.startsWith("{") || row.startsWith("}")) current?.add(row) // mốc lớp người nhà
            else if (row.startsWith("=")) current?.add(rows[row.substring(1).toInt()])
            else if (row.isNotEmpty()) { rows.add(row); current?.add(row) }
        }
        map.also { cache = it }
    }

    /**
     * Dòng: màu|độ dày (0 = tô)|đường vẽ|cờ ('l' luôn sáng, 'n' chỉ hiện khi lên đèn).
     * Các khối lớp người nhà, đóng bằng "}":
     *  "{s" vợ / chồng; "{k" đồ của con (diều, bóng bay); "{a" khi chỉ có một mình (thú cưng, tai nghe);
     *  "{nk" ba lô trên xe, cất đi khi chở con.
     *  Dòng đơn (không cần "}"): "{h" chỗ vẽ con ngồi sau xe; "{anh" khung ảnh gia đình.
     *  "{c|dịch ngang khi 1 con|khi 2 con: bé đầu|bé sau|trục lật bé sau": một bé, vẽ lặp theo số con.
     *  Trong khối bé: sau "{g" là đầu bé gái; "{b|x|y|cỡ|hướng" = đầu bé trai (thu nhỏ từ @dau_nam).
     */
    private fun paint(cv: Canvas, rows: List<String>, period: Int, lampsOn: Boolean, family: PersonalInfo?,
                      sprites: Map<String, List<String>>, school: Boolean, female: Boolean,
                      tune: (Canvas, String) -> Boolean = { _, _ -> true }) {
        val takeKids = school && (family?.children ?: 0) > 0
        var show = true
        var i = 0
        while (i < rows.size) {
            val row = rows[i++]
            when {
                row.startsWith("{c") -> {
                    var end = i
                    while (rows[end] != "}") end++
                    kids(cv, row, rows.subList(i, end), period, lampsOn, family, sprites["dau_nam"].orEmpty())
                    i = end + 1
                }
                row == "{s" -> show = family?.married == true
                row == "{k" -> show = (family?.children ?: 0) > 0
                row == "{a" -> show = family == null || (!family.married && family.children == 0)
                row == "{nk" -> show = !takeKids
                row == "}" -> show = true
                row == "{h" -> if (takeKids) {
                    val raining = rows.any { it.startsWith("#5FBCE6") } // người lái đang mặc áo mưa
                    val seat = sprites[if (raining) "hocmua" else "hoc"].orEmpty()
                        .map { it.replace("{c|0|-22|0|", "{c|0|-27|1|") }
                    paint(cv, seat, period, lampsOn, family,
                        sprites, false, female)
                }
                row == "{anh" -> photo(cv, period, family, female)
                show -> {
                    cv.save()
                    if (tune(cv, row)) stroke(cv, row, period, lampsOn)
                    cv.restore()
                }
            }
        }
    }

    /** Ảnh trong khung trên tường (x 296..334): đúng số người đang có trong nhà. */
    private fun photo(cv: Canvas, period: Int, family: PersonalInfo?, female: Boolean) {
        // (là trẻ con, là nam, màu áo, màu tóc theo giới)
        val people = ArrayList<Triple<Boolean, Boolean, String>>()
        fun adult(male: Boolean) = people.add(Triple(false, male, if (male) "#4E7CC4" else "#D4537E"))
        adult(!female)
        if (family?.married == true) adult(female)
        val children = family?.children ?: 0
        val childGender = family?.childGender ?: 0
        for (slot in 0 until children) {
            val boy = if (children == 1) childGender == 0
                else childGender == 0 || (childGender == 2 && slot == 0)
            val shirt = if (boy) listOf("#4A90D9", "#57A04C")[slot] else listOf("#F4C04E", "#F07BA0")[slot]
            people.add(Triple(true, boy, shirt))
        }
        val step = minOf(38f / people.size, 16f)
        var x = 315f - step * (people.size - 1) / 2f
        fun oval(cx: Float, cy: Float, rx: Float, ry: Float, hex: String) {
            fill.color = color(hex, period)
            cv.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill)
        }
        for ((child, male, shirt) in people) {
            val r = if (child) 3.1f else 4.2f
            val y = if (child) 73f - r * .2f else 68f
            val hair = if (male) "#2E2430" else "#3B2723"
            if (male) oval(x, y - r * .3f, r * 1.08f, r * .95f, hair)
            else oval(x, y + r * .35f, r * 1.22f, r * 1.35f, hair)
            oval(x, y + r * .15f, r * .88f, r * .9f, "#F6C7A0")
            val top = y + r * 1.05f
            val w = minOf(r * 1.55f, step * .52f)
            fill.color = color(shirt, period)
            cv.drawPath(Path().apply {
                moveTo(x - w, 83f)
                cubicTo(x - w, top + 1f, x - w * .6f, top, x, top)
                cubicTo(x + w * .6f, top, x + w, top + 1f, x + w, 83f)
                close()
            }, fill)
            x += step
        }
    }

    private fun kids(cv: Canvas, mark: String, block: List<String>, period: Int, lampsOn: Boolean,
                     family: PersonalInfo?, boyHead: List<String>) {
        val children = family?.children ?: 0
        val childGender = family?.childGender ?: 0
        val m = mark.split('|')
        for (slot in 0 until children) {
            // 1 con: 0 = Nam, 1 = Nữ. 2 con: 0 = 2 Nam, 1 = 2 Nữ, 2 = bé đầu Nam, bé sau Nữ
            val boy = if (children == 1) childGender == 0
                else childGender == 0 || (childGender == 2 && slot == 0)
            val swap = shirt(boy, slot)
            cv.save()
            cv.translate(m[if (children == 1) 1 else 2 + slot].toFloat(), 0f)
            if (slot == 1 && m[4].isNotEmpty()) { // bé sau quay mặt vào trong
                cv.translate(2f * m[4].toFloat(), 0f)
                cv.scale(-1f, 1f)
            }
            var girlHead = false
            for (row in block) {
                if (row == "{g") {
                    girlHead = true
                } else if (row.startsWith("{b|")) {
                    girlHead = false
                    if (!boy) continue
                    val h = row.split('|')
                    val size = h[3].toFloat()
                    cv.save()
                    cv.translate(h[1].toFloat(), h[2].toFloat())
                    cv.scale(size * h[4].toFloat(), size)
                    cv.translate(-97f, -71f) // tâm ngang, đỉnh đầu của @dau_nam
                    for (r in boyHead) stroke(cv, r, period, lampsOn)
                    cv.restore()
                } else if (!(girlHead && boy)) {
                    stroke(cv, row, period, lampsOn, swap)
                }
            }
            cv.restore()
        }
    }

    /** Màu đồ của bé: trai mặc xanh, bé thứ hai khác màu áo để dễ phân biệt. */
    private fun shirt(boy: Boolean, slot: Int): Map<String, String> = when {
        boy && slot == 0 -> mapOf("#F4C04E" to "#4A90D9", "#D9A42E" to "#3576B8", "#C9302C" to "#33456E")
        boy -> mapOf("#F4C04E" to "#57A04C", "#D9A42E" to "#3F7D4A", "#C9302C" to "#33456E")
        slot == 1 -> mapOf("#F4C04E" to "#F07BA0", "#D9A42E" to "#CC5C82")
        else -> emptyMap()
    }

    private fun stroke(cv: Canvas, row: String, period: Int, lampsOn: Boolean,
                       swap: Map<String, String> = emptyMap()) {
        val f = row.split('|')
        if (f[0] == "T") {
            text.color = color(f[1], 0)
            text.textSize = f[2].toFloat()
            cv.drawText(f[5], f[3].toFloat(), f[4].toFloat(), text)
            return
        }
        val flag = f[3]
        if (flag == "n" && !lampsOn) return
        // Con mèo: tô thành mèo tam thể cho nổi trên tường
        if (f[0] == "#D89A5A") return calico(cv, parse(f[2]), f[1].toFloat(), period)
        // Tai mèo (hình tam giác; màu này ở món ăn là hình bầu dục, giữ nguyên)
        if (f[0] == "#B5773C" && " C " !in f[2]) {
            fill.color = color("#3A3036", period)
            cv.drawPath(parse(f[2]), fill)
            return
        }
        val c = color(swap[f[0]] ?: f[0], if (flag.isEmpty()) period else 0)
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

    /** Lông trắng, mảng cam và đen; đuôi cam, chân trắng, viền nâu mảnh. */
    private fun calico(cv: Canvas, path: Path, width: Float, period: Int) {
        val edge = color("#6E4B3A", period)
        val white = color("#FFF8EE", period)
        val orange = color("#E8872E", period)
        val black = color("#3A3036", period)
        if (width > 0f) {
            line.color = edge
            line.strokeWidth = width + 1f
            cv.drawPath(path, line)
            // Nét 2.6 là đuôi, nét 3 là chân
            line.color = if (width < 2.8f) orange else white
            line.strokeWidth = width
            cv.drawPath(path, line)
            return
        }
        fill.color = white
        cv.drawPath(path, fill)
        val b = RectF()
        path.computeBounds(b, true)
        fun patch(x: Float, y: Float, rx: Float, ry: Float, c: Int) {
            fill.color = c
            cv.drawOval(b.left + b.width() * (x - rx), b.top + b.height() * (y - ry),
                b.left + b.width() * (x + rx), b.top + b.height() * (y + ry), fill)
        }
        cv.save()
        cv.clipPath(path)
        if (b.width() > b.height() * 1.3f) { // thân
            patch(.48f, .12f, .24f, .5f, orange)
            patch(.9f, .4f, .22f, .42f, black)
        } else { // đầu
            patch(.18f, .05f, .34f, .3f, orange)
            patch(.85f, .22f, .36f, .42f, black)
        }
        cv.restore()
        line.color = edge
        line.strokeWidth = .7f
        cv.drawPath(path, line)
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
