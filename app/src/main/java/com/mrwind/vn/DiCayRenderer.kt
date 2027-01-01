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
        TEA, HOTPOT, BOARD_GAME
    }

    /** Cuối tuần và ngày lễ cố định thì nghỉ. Lịch nghỉ bù / nghỉ Tết dài của từng công ty không tính. */
    private fun isDayOff(c: Calendar): Boolean {
        val w = c.get(Calendar.DAY_OF_WEEK)
        if (w == Calendar.SATURDAY || w == Calendar.SUNDAY) return true
        val d = c.get(Calendar.DAY_OF_MONTH)
        val m = c.get(Calendar.MONTH) + 1
        if ((d == 1 && m == 1) || (d == 30 && m == 4) || (d == 1 && m == 5) || (d == 2 && m == 9)) return true
        val l = LunarCalendar.convertSolarToLunar(d, m, c.get(Calendar.YEAR))
        return !l.isLeap && ((l.month == 1 && l.day <= 3) || (l.month == 3 && l.day == 10))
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
    private fun labels(scene: Scene, min: Int, off: Boolean, tomorrowOff: Boolean, rain: Boolean): Pair<String, String> {
        fun left(target: Int): String {
            val m = target - min
            return if (m >= 60) "${m / 60}g${pad(m % 60)}" else "$m phút"
        }
        return when (scene) {
            Scene.WAKE -> if (off) "Ngủ đã quá!" to "Hôm nay được nghỉ" else "Dậy thôi nào!" to "Xuất phát 06:00"
            Scene.COMMUTE_AM -> (if (rain) "Mưa rồi, mặc áo mưa!" else "Đang đến công ty") to "Vào làm 07:00"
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
            Scene.OUTING -> "Cả nhà đi chơi" to ""
            Scene.BREAKFAST -> "Cả nhà đi ăn sáng" to ""
            Scene.MARKET -> "Đi chợ cuối tuần" to ""
            Scene.PARK -> "Đạp xe công viên" to ""
            Scene.GARDEN -> "Chăm vườn hoa" to ""
            Scene.COOK -> "Cùng nhau vào bếp" to ""
            Scene.MOVIE -> "Xem phim cả nhà" to ""
            Scene.TEA -> "Mưa rồi, uống trà gừng" to ""
            Scene.HOTPOT -> "Trời mưa ăn lẩu" to ""
            Scene.BOARD_GAME -> "Cả nhà chơi cờ" to ""
            Scene.SLEEP -> {
                // Sau 12h trưa thì "sáng mai" là ngày hôm sau, qua nửa đêm thì chính là hôm nay
                val restNext = if (min >= 720) tomorrowOff else off
                "Chúc ngủ ngon" to if (restNext) "Mai ngủ tới 8:00" else "Báo thức 05:30"
            }
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        // Theo giờ máy, khớp với TextClock
        val now = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        val min = if (TEST_MINUTE >= 0) TEST_MINUTE
            else now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val off = isDayOff(now)
        val tomorrowOff = isDayOff((now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) })
        val dateKey = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR)
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val scene = sceneAt(min, off, dateKey, DiCayArt.isRain(code))
        val female = PersonalInfoStore.load(context)?.isMale == false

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
        val (a, b) = labels(scene, min, off, tomorrowOff, DiCayArt.isRain(code))
        views.setTextViewText(R.id.w_dc_label, a)
        views.setTextViewText(R.id.w_dc_next, b)
        views.setTextColor(R.id.w_clock, 0xFFFFFFFF.toInt())
    }
}
