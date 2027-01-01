package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Pháo hoa" (4x2): nền tự vẽ đổi theo giờ, thời tiết và tỉnh (cảnh theo 63 tỉnh cũ, phân theo 34 tỉnh mới).
// Pháo hoa chỉ hiện các đêm từ Giao thừa đến mùng 10. Cập nhật 30 phút; đồng hồ là TextClock nên luôn đúng phút.
// =====================================================================================
object PhaoHoaRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_phao_hoa

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val scene = sceneNow(context)
        val period = scene.period
        val today = trueCalendar(AppTz.local())

        views.setImageViewBitmap(R.id.w_ph_scene, PhaoHoaArt.render(context, scene))

        // Chỉ ghi tên phường / xã như các widget Tết khác; tỉnh chỉ dùng để chọn cảnh
        views.setTextViewText(R.id.w_ph_weather, "${d.location.substringBefore(",")} · ${d.temp} · ${d.desc}")
        views.setTextViewText(
            R.id.w_ph_date,
            "${d.weekdayFull}, ${today.get(Calendar.DAY_OF_MONTH)}/${today.get(Calendar.MONTH) + 1}"
        )
        views.setTextViewText(R.id.w_ph_lunar, "${d.lunarDay}/${d.lunarMonth} âm · ${d.lunarYear}")
        views.setTextViewText(R.id.w_ph_countdown, countdown(context, today))

        // Trời sáng (sáng, trưa) dùng chữ đậm màu; hoàng hôn, tối dùng chữ sáng
        val bright = period <= 1
        val ink = if (bright) 0xFF0F2244.toInt() else 0xFFFFFFFF.toInt()
        for (id in intArrayOf(R.id.w_clock, R.id.w_ph_date, R.id.w_ph_lunar)) views.setTextColor(id, ink)
        // Dòng địa điểm nằm trên chip kính tối nên luôn là chữ trắng
        views.setTextColor(R.id.w_ph_weather, 0xFFFFFFFF.toInt())
        // Đếm ngược nằm trên chip kính tối nên luôn là chữ vàng
        views.setTextColor(R.id.w_ph_countdown, 0xFFFFD04A.toInt())
    }

    /** Cảnh ngay lúc này theo giờ, thời tiết và tỉnh; widget và thẻ màn hình khóa dùng chung. */
    internal fun sceneNow(context: Context, halfHourSeed: Boolean = true): PhaoHoaArt.Scene {
        val now = Calendar.getInstance() // theo giờ máy, khớp TextClock
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val weather = AppPrefs.getWeather(context)
        val today = trueCalendar(AppTz.local())

        // Chưa từng có vị trí thì không đoán tỉnh từ tọa độ mặc định
        val province = if (AppPrefs.backupPrefs(context).contains("w_lat"))
            PhaoHoaProvinces.find(weather.latitude, weather.longitude, weather.locationName)
        else null

        return PhaoHoaArt.Scene(
            provinceId = province?.id,
            period = SkyTime.of(context, minute).period,
            wx = SkyWeather.of(weather.weatherCode),
            seed = today.get(Calendar.DAY_OF_YEAR) * 48 + if (halfHourSeed) minute / 30 else 0,
            fireworks = fireworksNight(today, minute),
            hour = minute / 60,
            lunarDay = MoonPainter.lunarDayOf(today),
            moonProgress = MoonPainter.nightProgress(context, minute),
            sunProgress = SkyTime.of(context, minute).sunProgress(minute)
        )
    }

    // Đêm Giao thừa đến hết đêm mùng 10; sau nửa đêm vẫn tính là đêm của ngày hôm trước
    private fun fireworksNight(today: Calendar, minute: Int): Boolean {
        val night = (today.clone() as Calendar).apply { if (minute < 720) add(Calendar.DAY_OF_MONTH, -1) }
        return TetCountdown.stateOf(night) is TetCountdown.State.InTet || TetCountdown.daysToTet(night, 1) == 1
    }

    // Cùng logic đếm ngược với các widget Tết: trong Tết ghi Mùng; còn tối đa 60 ngày thì đếm tới Tết;
    // ngoài khoảng đó hiện sự kiện gần nhất
    private fun countdown(context: Context, today: Calendar): String {
        val state = TetCountdown.stateOf(today)
        val days = TetCountdown.daysToTet(today, TetCountdown.BLOOM_DAYS)
        val tetYear = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, days ?: 0) }.get(Calendar.YEAR)
        val can = listOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
        val title = "Tết ${can[(tetYear + 6) % 10]} ${TetCountdown.CHI[(tetYear + 8) % 12]}"
        if (state is TetCountdown.State.InTet) return "$title: Mùng ${state.day} Tết"
        if (days == 1) return "Đêm nay Giao thừa"
        if (days != null) return "$title: còn $days ngày"
        val e = try {
            UpcomingEvents.next(context, 1, includeMonthly = false).firstOrNull()
        } catch (_: Exception) { null }
        return when {
            e == null -> "Sự kiện: chưa có"
            e.daysLeft <= 0 -> "${e.title}: hôm nay"
            else -> "${e.title}: còn ${e.daysLeft} ngày"
        }
    }
}
