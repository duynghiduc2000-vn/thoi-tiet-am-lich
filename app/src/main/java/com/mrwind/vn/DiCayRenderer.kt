package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Đi cày" (4x2): một ngày của dân văn phòng, cảnh đổi theo giờ, thứ, ngày lễ.
// Nhân vật chính theo giới tính trong Thông tin cá nhân (chưa có thì là nam).
// Màu chữ KHÓA CỨNG. Khóa AppLock do gatedUpdate lo, không xử lý ở đây.
// =====================================================================================
object DiCayRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_di_cay

    /** CHỈ ĐỂ TEST: ép phút trong ngày (vd 375 = 06:15). -1 = dùng giờ máy. Xong đặt lại -1. */
    private const val TEST_MINUTE = -1

    /** CHỈ ĐỂ TEST: cộng thêm số ngày (để thử cuối tuần, trăng tròn / khuyết). Xong đặt lại 0. */
    private const val TEST_DAY_OFFSET = 0

    internal enum class Scene {
        SLEEP, WAKE, COMMUTE_AM, OFFICE_AM, LUNCH, NAP, OFFICE_PM, COMMUTE_PM, ARRIVE, FAMILY, RELAX,
        CAFE, HOME_LUNCH, HOME_REST, OUTING,
        BREAKFAST, MARKET, PARK, GARDEN, COOK, MOVIE,
        TEA, HOTPOT, BOARD_GAME,
        TET_MARKET, TET_CAKE, TET_VISIT, FIREWORKS, BIRTHDAY, MID_AUTUMN, XMAS,
        JAM, MEETING, MILK_TEA, OVERTIME
    }

    /** Ngày nghỉ: cứ 30 phút bốc ngẫu nhiên một cảnh trong khung giờ; cùng 30 phút thì giữ nguyên cảnh. */
    private fun weekendScene(min: Int, dateKey: Int, rain: Boolean): Scene {
        val pool = if (rain) when (min) {                                                       // trời mưa
            in 510 until 570 -> listOf(Scene.BREAKFAST, Scene.CAFE, Scene.TEA)                   // 08:30
            in 570 until 690 -> listOf(Scene.CAFE, Scene.MARKET, Scene.TEA, Scene.BOARD_GAME)    // 09:30
            in 690 until 780 -> listOf(Scene.HOME_LUNCH, Scene.COOK, Scene.HOTPOT)               // 11:30
            in 780 until 900 -> listOf(Scene.HOME_REST, Scene.MOVIE, Scene.TEA, Scene.BOARD_GAME) // 13:00
            else -> listOf(Scene.MOVIE, Scene.COOK, Scene.TEA, Scene.HOTPOT, Scene.BOARD_GAME)   // 15:00
        } else when (min) {
            in 510 until 570 -> listOf(Scene.BREAKFAST, Scene.CAFE)                              // 08:30
            in 570 until 690 -> listOf(Scene.CAFE, Scene.MARKET, Scene.PARK, Scene.GARDEN)       // 09:30
            in 690 until 780 -> listOf(Scene.HOME_LUNCH, Scene.COOK)                             // 11:30
            in 780 until 900 -> listOf(Scene.HOME_REST, Scene.MOVIE)                             // 13:00
            else -> listOf(Scene.OUTING, Scene.PARK, Scene.GARDEN, Scene.MARKET)                 // 15:00
        }
        return pool[kotlin.random.Random(dateKey * 100L + min / 30).nextInt(pool.size)]
    }

    private fun sceneAt(min: Int, off: Boolean, dateKey: Int, rain: Boolean): Scene = if (off) when (min) {
        in 480 until 510 -> Scene.WAKE          // 08:00
        in 510 until 1080 -> weekendScene(min, dateKey, rain)
        in 1080 until 1260 -> Scene.FAMILY      // 18:00
        in 1260 until 1320 -> Scene.RELAX
        else -> Scene.SLEEP
    } else when (min) {
        in 330 until 360 -> Scene.WAKE          // 05:30
        in 360 until 420 -> Scene.COMMUTE_AM    // 06:00
        in 420 until 660 -> Scene.OFFICE_AM     // 07:00
        in 660 until 720 -> Scene.LUNCH         // 11:00
        in 720 until 810 -> Scene.NAP           // 12:00
        in 810 until 1020 -> Scene.OFFICE_PM    // 13:30
        in 1020 until 1080 -> Scene.COMMUTE_PM  // 17:00
        in 1080 until 1140 -> Scene.ARRIVE      // 18:00
        in 1140 until 1260 -> Scene.FAMILY      // 19:00
        in 1260 until 1320 -> Scene.RELAX       // 21:00
        else -> Scene.SLEEP                     // 22:00
    }

    /** Cảnh đang diễn ra; widget và nền màn hình khóa dùng chung. */
    internal fun sceneNow(context: Context, now: Calendar, min: Int, code: Int): Scene {
        val off = DiCayDip.isDayOff(now)
        val dateKey = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR)
        val base = sceneAt(min, off, dateKey, DiCayArt.isRain(code))
        return DiCayDip.special(context, now, min, off)
            ?: if (off) base else DiCayDip.variety(base, min, dateKey)
    }

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun weekday(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "Chủ Nhật"
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        else -> "Thứ Bảy"
    }

    /** (dòng trái, dòng phải) ở thanh dưới. */
    private fun labels(scene: Scene, min: Int, off: Boolean, tomorrowOff: Boolean, rain: Boolean,
                       alone: Boolean, hasKids: Boolean): Pair<String, String> {
        fun left(target: Int): String {
            val m = target - min
            return if (m >= 60) "${m / 60}g${pad(m % 60)}" else "$m phút"
        }
        return when (scene) {
            Scene.WAKE -> if (off) "Ngủ đã quá!" to "Hôm nay được nghỉ" else "Dậy thôi nào!" to "Xuất phát 06:00"
            Scene.COMMUTE_AM -> (if (rain) "Mưa rồi, mặc áo mưa!" else if (hasKids) "Chở con đi học" else "Đang đến công ty") to "Vào làm 07:00"
            Scene.OFFICE_AM -> "Đang làm ca sáng" to "Nghỉ trưa sau ${left(660)}"
            Scene.LUNCH -> "Giờ cơm trưa" to "Làm lại 13:30"
            Scene.NAP -> "Suỵt, đang ngủ trưa" to "Làm lại 13:30"
            Scene.OFFICE_PM -> "Đang làm ca chiều" to "Tan ca sau ${left(1020)}"
            Scene.COMMUTE_PM -> (if (rain) "Tan ca, đội mưa về nhà" else "Tan ca rồi, về thôi!") to
                (if (tomorrowOff) "Mai được nghỉ!" else "Về tới 18:00")
            Scene.ARRIVE -> "Về đến nhà rồi!" to "Tắm rửa, cơm nước"
            Scene.FAMILY -> "Quây quần bên gia đình" to "Đến 21:00"
            Scene.RELAX -> "Thư giãn một chút" to "Đi ngủ 22:00"
            Scene.CAFE -> "Ngày nghỉ, cà phê thong thả" to "Khỏi đi làm"
            Scene.HOME_LUNCH -> "Cơm nhà ngày nghỉ" to ""
            Scene.HOME_REST -> "Nghỉ ngơi ở nhà" to ""
            Scene.OUTING -> (if (alone) "Đi chơi cuối tuần" else "Cả nhà đi chơi") to ""
            Scene.BREAKFAST -> (if (alone) "Đi ăn sáng" else "Cả nhà đi ăn sáng") to ""
            Scene.MARKET -> "Đi chợ cuối tuần" to ""
            Scene.PARK -> "Đạp xe công viên" to ""
            Scene.GARDEN -> "Chăm vườn hoa" to ""
            Scene.COOK -> (if (alone) "Vào bếp trổ tài" else "Cùng nhau vào bếp") to ""
            Scene.MOVIE -> (if (alone) "Xem phim thư giãn" else "Xem phim cả nhà") to ""
            Scene.TEA -> "Mưa rồi, uống trà gừng" to ""
            Scene.HOTPOT -> "Trời mưa ăn lẩu" to ""
            Scene.BOARD_GAME -> (if (alone) "Chơi cờ giải trí" else "Cả nhà chơi cờ") to ""
            Scene.TET_MARKET -> "Sắm Tết, đi chợ hoa" to ""
            Scene.TET_CAKE -> "Cả nhà gói bánh chưng" to "Sắp giao thừa"
            Scene.TET_VISIT -> "Chúc Tết, lì xì" to "Vạn sự như ý"
            Scene.FIREWORKS -> "Đón giao thừa" to "Chúc mừng năm mới!"
            Scene.BIRTHDAY -> "Chúc mừng sinh nhật!" to "Thêm tuổi mới"
            Scene.MID_AUTUMN -> "Rước đèn Trung thu" to "Phá cỗ trông trăng"
            Scene.XMAS -> "Đêm Giáng sinh" to "An lành nhé"
            Scene.JAM -> "Kẹt xe rồi!" to (if (min < 720) "Vào làm 07:00" else "Về tới 18:00")
            Scene.MEETING -> "Đang họp" to "Nghỉ trưa sau ${left(660)}"
            Scene.MILK_TEA -> "Trà sữa xế chiều" to "Tan ca sau ${left(1020)}"
            Scene.OVERTIME -> "Tăng ca chút xíu" to "Về lúc 19:00"
            Scene.SLEEP -> {
                // Sau 12h trưa thì "sáng mai" là ngày hôm sau, qua nửa đêm thì chính là hôm nay
                val restNext = if (min >= 720) tomorrowOff else off
                "Chúc ngủ ngon" to if (restNext) "${if (min >= 720) "Mai" else "Hôm nay"} ngủ tới 8:00" else "Báo thức 05:30"
            }
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        // Theo giờ máy, khớp với TextClock
        val now = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        val min = if (TEST_MINUTE >= 0) TEST_MINUTE
            else now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val off = DiCayDip.isDayOff(now)
        val tomorrowOff = DiCayDip.isDayOff((now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) })
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val scene = sceneNow(context, now, min, code)
        val info = PersonalInfoStore.load(context)
        val female = info?.isMale == false
        val alone = info == null || (!info.married && info.children == 0)

        views.setImageViewBitmap(
            R.id.w_dc_scene,
            DiCayArt.render(context, scene, now, min, code, female, SkyTime.of(context, min))
        )

        val lunar = LunarCalendar.convertSolarToLunar(
            now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR)
        )
        views.setTextViewText(
            R.id.w_dc_date,
            "${weekday(now)}, ${pad(now.get(Calendar.DAY_OF_MONTH))}/${pad(now.get(Calendar.MONTH) + 1)}"
        )
        views.setTextViewText(
            R.id.w_dc_lunar,
            "Âm ${lunar.day}/${lunar.month}${if (lunar.isLeap) " nhuận" else ""} ${d.lunarYear}"
        )
        views.setTextViewText(R.id.w_dc_temp, d.temp)
        views.setTextViewText(R.id.w_dc_place, d.location)
        var (a, b) = labels(scene, min, off, tomorrowOff, DiCayArt.isRain(code), alone, (info?.children ?: 0) > 0)
        if (scene == Scene.ARRIVE || scene == Scene.FAMILY) DiCayDip.daysToTet(now)?.let { b = "Còn $it ngày tới Tết" }
        views.setTextViewText(R.id.w_dc_label, a)
        views.setTextViewText(R.id.w_dc_next, b)
        views.setTextColor(R.id.w_clock, 0xFFFFFFFF.toInt())
    }
}
