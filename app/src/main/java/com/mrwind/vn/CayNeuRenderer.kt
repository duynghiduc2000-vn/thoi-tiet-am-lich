package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Cây nêu" (4x3). Màu chữ KHÓA CỨNG, nền đổi theo giờ và thời tiết. Cập nhật 30 phút.
// =====================================================================================
object CayNeuRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_cay_neu

    /** CHỈ ĐỂ TEST: cộng thêm số ngày. Nếu hôm nay 26/12/2026: 35 = dựng nêu, 42 = Mùng 1, 51 = Mùng 10. */
    private const val TEST_DAY_OFFSET = 0

    /** CHỈ ĐỂ TEST: ép giờ (0..23). -1 = giờ máy. */
    private const val TEST_HOUR = -1

    private val QUOTES = listOf(
        "Đèn nêu sáng, đợi người về", "Nêu cao trước ngõ, Tết về", "Tết là để trở về nhà",
        "Xuân sang, phúc đến đầy nhà", "Bánh chưng xanh, lòng ấm áp", "Về nhà thôi, Tết rồi",
        "Một năm bình an là đủ", "Cành xuân nở, lòng cũng vui", "Sum vầy là lộc lớn nhất",
        "Tết này mong mẹ cười nhiều", "Gói bánh, gói cả yêu thương", "Đón xuân mới, gác lo cũ",
        "Vạn sự như ý, an khang", "Nhà đủ người là Tết đủ đầy", "Khói bếp thơm mùi Tết",
        "Năm mới, khởi đầu mới", "Lộc xuân gõ cửa mọi nhà", "Giữ nếp xưa, vui xuân nay",
        "Đi đâu cũng nhớ Tết quê", "Chúc nhau một chữ bình an", "Xuân về trên mái ngói quen",
        "Lì xì nhỏ, niềm vui to", "Quét nhà đón lộc đầu năm", "Tết vui vì có nhau",
        "Mâm cơm ấm, năm mới lành", "Hoa nở báo tin xuân", "Phúc lộc đầy sân, an đầy nhà",
        "Gió xuân đưa chuông khánh reo", "Thương nhau thì về ăn Tết", "Năm cũ qua, điều lành tới"
    )

    /** Mỗi ngày một câu, không lặp cho đến khi hết danh sách (xáo lại theo năm). */
    private fun quoteOf(day: Calendar): String =
        QUOTES.shuffled(kotlin.random.Random(day.get(Calendar.YEAR)))[day.get(Calendar.DAY_OF_YEAR) % QUOTES.size]

    private fun lunarOf(c: Calendar) = LunarCalendar.convertSolarToLunar(
        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
    )

    // Cùng logic với widget Tết 2: chưa có vị trí thì dùng đào
    private fun isMai(context: Context): Boolean =
        AppPrefs.backupPrefs(context).contains("w_lat") &&
            tetTreeKindForLatitude(AppPrefs.getWeather(context).latitude) == TetTreeKind.MAI

    private class Box(val title: String, val value: String, val unit: String)

    // Cùng logic đếm ngược với các widget Tết
    private fun boxOf(context: Context, day: Calendar): Box {
        val state = TetCountdown.stateOf(day)
        val days = TetCountdown.daysToTet(day, TetCountdown.BLOOM_DAYS)
        val tetYear = (day.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, days ?: 0) }.get(Calendar.YEAR)
        val can = listOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
        val title = "Tết ${can[(tetYear + 6) % 10]} ${TetCountdown.CHI[(tetYear + 8) % 12]}"
        if (state is TetCountdown.State.InTet) return Box(title, "Mùng ${state.day}", "Tết")
        if (days == 1) return Box("Đêm nay", "Giao thừa", "")
        if (days != null) return Box(title, "$days", "ngày nữa")
        val e = try {
            UpcomingEvents.next(context, 1, includeMonthly = false).firstOrNull()
        } catch (_: Exception) { null }
        return when {
            e == null -> Box("Sự kiện", "Chưa có", "")
            e.daysLeft <= 0 -> Box(e.title, "Hôm nay", "")
            else -> Box(e.title, "${e.daysLeft}", "ngày nữa")
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) = bindScene(context, views, d, glass = false)

    /** Cảnh ở thời điểm hiện tại, dùng cho widget và nền màn hình khóa. */
    internal fun sceneNow(context: Context, glass: Boolean = false): CayNeuArt.Scene {
        val today = trueCalendar(AppTz.local())
        val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        val now = Calendar.getInstance() // theo giờ máy, khớp TextClock
        val hour = if (TEST_HOUR >= 0) TEST_HOUR else now.get(Calendar.HOUR_OF_DAY)
        val minute = hour * 60 + now.get(Calendar.MINUTE)

        val lunar = lunarOf(day)
        val chap = !lunar.isLeap && lunar.month == 12
        val gieng = !lunar.isLeap && lunar.month == 1
        val daysToTet = TetCountdown.daysToTet(day, TetCountdown.BLOOM_DAYS)
        val lastDayOfYear = daysToTet == 1

        val pole = when {
            chap && lunar.day >= 23 -> CayNeuArt.Pole.UP
            gieng && lunar.day <= 6 -> CayNeuArt.Pole.UP
            gieng && lunar.day == 7 -> CayNeuArt.Pole.LOWERING
            else -> CayNeuArt.Pole.GROUND
        }

        val year = CayNeuArt.yearOf(day)
        val open = CayNeuArt.bloomThresholds(year)
        val fall = CayNeuArt.fallDays(year)
        val bloom = BooleanArray(CayNeuArt.FLOWERS) { i ->
            when {
                chap && lunar.day >= 23 -> daysToTet != null && daysToTet <= open[i]
                gieng && lunar.day <= 9 -> lunar.day < fall[i]
                else -> false
            }
        }

        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val sun = try {
            val w = AppPrefs.getWeather(context)
            SunTimes.compute(w.latitude, w.longitude, AppTz.weather(context), TrueTime.now())
        } catch (_: Exception) { null }
        val rise = sun?.sunriseMin ?: 360
        val set = sun?.sunsetMin ?: 1080
        val sky = SkyTime.of(context, minute)

        // Múa lân: giao thừa đến mùng 10, nghỉ khi mưa và từ 23h đến 6h (riêng đêm giao thừa múa cả đêm)
        val wx = SkyWeather.of(code)
        val rainy = wx == SkyWeather.DRIZZLE || wx == SkyWeather.RAIN || wx == SkyWeather.STORM
        val newYearNight = (lastDayOfYear && minute >= 1080) || (gieng && lunar.day == 1 && minute < 360)
        val tetTime = (gieng && lunar.day <= 10) || (lastDayOfYear && minute >= 1080)
        val lion = tetTime && !rainy && (newYearNight || minute in 360 until 1380)

        // Gió từ 8 km/h trở lên mới thấy nghiêng, tối đa 17 độ
        val kmh = try { AppPrefs.getWeather(context).windSpeed.filter { it.isDigit() }.toIntOrNull() ?: 0 } catch (_: Exception) { 0 }
        val hedge = pole == CayNeuArt.Pole.GROUND && !tetTime
        val midnight = (lastDayOfYear && minute >= 1380) || (gieng && lunar.day == 1 && minute < 60)

        val scene = CayNeuArt.Scene(
            pole = pole,
            mai = isMai(context),
            bloom = bloom,
            petals = gieng && lunar.day in 4..10,
            fireworks = tetTime,
            lion = lion,
            wx = wx,
            period = sky.period,
            lampsOn = sky.lampsOn,
            sunProgress = (minute - rise).toFloat() / (set - rise).coerceAtLeast(1),
            lunarDay = lunar.day,
            moonProgress = MoonPainter.nightProgress(minute, rise, set),
            seed = day.get(Calendar.DAY_OF_YEAR) * 48 + minute / 30,
            glass = glass,
            wind = ((kmh - 8) / 2f).coerceIn(0f, 17f),
            couplets = (chap && lunar.day >= 23) || (gieng && lunar.day <= 10),
            tray = chap && lunar.day == 23,
            pot = chap && lunar.day >= 28,
            urn = gieng && lunar.day == 3,
            bigFireworks = midnight && !rainy,
            hedge = hedge,
            fireflies = hedge && sky.period == 3 && !rainy
        )
        return scene
    }

    /** Dùng chung cho "Cây nêu" và "Cây nêu 2" (nền kính). */
    fun bindScene(context: Context, views: RemoteViews, d: WidgetSnapshot, glass: Boolean) {
        val today = trueCalendar(AppTz.local())
        val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        views.setImageViewBitmap(R.id.w_cn_scene, CayNeuArt.render(sceneNow(context, glass)))

        val box = boxOf(context, day)
        views.setTextViewText(R.id.w_cn_weather, "${d.location.substringBefore(",")} · ${d.temp} · ${d.desc}")
        views.setTextViewText(
            R.id.w_cn_date,
            "${d.weekdayFull}, ${today.get(Calendar.DAY_OF_MONTH)} tháng ${today.get(Calendar.MONTH) + 1}"
        )
        views.setTextViewText(R.id.w_cn_lunar, "${d.lunarDay}/${d.lunarMonth} âm · ${d.lunarYear}")
        views.setTextViewText(R.id.w_cn_box_title, box.title)
        views.setTextViewText(R.id.w_cn_box_value, box.value)
        views.setTextViewText(R.id.w_cn_box_unit, box.unit)
        views.setTextViewText(R.id.w_cn_quote, quoteOf(day))

        // Chip đếm ngược luôn giữ màu cố định; chữ còn lại: bản tranh khóa cứng, bản kính theo màu chủ đề
        val cream = 0xFFFFF3DC.toInt()
        val gold = 0xFFFFD76A.toInt()
        val accent = if (glass) AppPrefs.getWidgetAccentColor(context) else null
        for (id in intArrayOf(R.id.w_clock, R.id.w_cn_date, R.id.w_cn_quote)) views.setTextColor(id, accent ?: cream)
        for (id in intArrayOf(R.id.w_cn_weather, R.id.w_cn_lunar)) views.setTextColor(id, accent ?: gold)
        views.setTextColor(R.id.w_cn_box_title, cream)
        for (id in intArrayOf(R.id.w_cn_box_value, R.id.w_cn_box_unit)) views.setTextColor(id, gold)
    }
}
