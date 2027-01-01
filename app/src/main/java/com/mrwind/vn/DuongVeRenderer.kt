package com.mrwind.vn

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Đường về quê" (4x2): hành trình về quê ăn Tết.
// Trên đường (đổi quán ăn / nhà nghỉ theo giờ) -> 26 Chạp về tới nhà (cảnh Sum vầy) -> hết Mùng 10 thì khóa.
// Màu chữ KHÓA CỨNG. Khóa AppLock do gatedUpdate lo, không xử lý ở đây.
// =====================================================================================
object DuongVeRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_duong_ve

    /** CHỈ ĐỂ TEST: cộng thêm số ngày (32 = 26 Chạp nếu hôm nay 01/01/2027). Xong đặt lại 0. */
    private const val TEST_DAY_OFFSET = 0

    /** CHỈ ĐỂ TEST: ép giờ cảnh (vd 11 = quán ăn, 23 = nhà nghỉ). -1 = dùng giờ máy. */
    private const val TEST_HOUR = -1

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun today(): Calendar = trueCalendar(AppTz.local()).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }

    /** true = đang ngoài mùa (dùng cả cho nút ghim trong app). */
    fun isSeasonLocked(): Boolean = DuongVeSeason.phaseOf(today()) is DuongVeSeason.Phase.Locked

    fun lockedMessage(): String {
        val reopen = (DuongVeSeason.phaseOf(today()) as? DuongVeSeason.Phase.Locked)?.reopen
            ?: return "Đường về quê mở lại 60 ngày trước Tết"
        return "Đường về quê mở lại từ ${pad(reopen.get(Calendar.DAY_OF_MONTH))}/" +
            "${pad(reopen.get(Calendar.MONTH) + 1)}/${reopen.get(Calendar.YEAR)}"
    }

    // Miền Bắc hoa đào, miền Trung / Nam hoa mai (cùng cách chia với widget Sum vầy, chưa có vị trí thì dùng đào)
    private fun isMai(context: Context): Boolean =
        AppPrefs.backupPrefs(context).contains("w_lat") &&
            tetTreeKindForLatitude(AppPrefs.getWeather(context).latitude) == TetTreeKind.MAI

    private fun weekday(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "Chủ Nhật"
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        else -> "Thứ Bảy"
    }

    private val CONTENT_IDS = intArrayOf(
        R.id.w_clock, R.id.w_dv_date, R.id.w_dv_lunar, R.id.w_weather_block, R.id.w_dv_label
    )

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val day = today()
        val phase = DuongVeSeason.phaseOf(day)

        if (phase is DuongVeSeason.Phase.Locked) {
            views.setImageViewBitmap(R.id.w_dv_scene, DuongVeArt.locked())
            for (id in CONTENT_IDS) views.setViewVisibility(id, View.GONE)
            views.setViewVisibility(R.id.w_dv_lock, View.VISIBLE)
            views.setTextViewText(R.id.w_dv_lock, "Hẹn gặp lại mùa Tết sau\n${lockedMessage()}")
            return
        }
        for (id in CONTENT_IDS) views.setViewVisibility(id, View.VISIBLE)
        views.setViewVisibility(R.id.w_dv_lock, View.GONE)

        val now = Calendar.getInstance() // theo giờ máy, khớp TextClock
        val hour = if (TEST_HOUR >= 0) TEST_HOUR else now.get(Calendar.HOUR_OF_DAY)
        val minute = hour * 60 + now.get(Calendar.MINUTE)
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val sky = SkyTime.of(context, minute)
        val mai = isMai(context)
        // Chưa lưu thông tin cá nhân thì mặc định là nam
        val female = PersonalInfoStore.load(context)?.isMale == false

        val bitmap = when (phase) {
            is DuongVeSeason.Phase.OnRoad -> when (DuongVeSeason.stopAt(hour)) {
                DuongVeSeason.Stop.ROAD -> DuongVeArt.road(context, day, minute, code, mai, sky, phase.daysToTet, phase.progress, female)
                DuongVeSeason.Stop.EATERY -> DuongVeArt.eatery(context, day, minute, code, mai, sky, phase.daysToTet, phase.progress, female)
                DuongVeSeason.Stop.LODGE -> DuongVeArt.lodge(context, day, minute, code, mai, sky, phase.daysToTet, phase.progress, female)
            }
            // Về đến nhà: dùng nguyên cảnh của Sum vầy (cảnh ngẫu nhiên, đổi mỗi 30 phút)
            else -> SumVayArt.render(day, minute, code, mai, sky)
        }
        views.setImageViewBitmap(R.id.w_dv_scene, bitmap)

        val lunar = LunarCalendar.convertSolarToLunar(
            day.get(Calendar.DAY_OF_MONTH), day.get(Calendar.MONTH) + 1, day.get(Calendar.YEAR)
        )
        views.setTextViewText(
            R.id.w_dv_date,
            "${weekday(day)}, ${pad(day.get(Calendar.DAY_OF_MONTH))}/${pad(day.get(Calendar.MONTH) + 1)}"
        )
        views.setTextViewText(
            R.id.w_dv_lunar,
            "Âm ${lunar.day}/${lunar.month}${if (lunar.isLeap) " nhuận" else ""} ${d.lunarYear}"
        )
        views.setTextViewText(R.id.w_dv_temp, d.temp)
        views.setTextViewText(R.id.w_dv_place, d.location)
        views.setTextViewText(
            R.id.w_dv_label,
            when (phase) {
                is DuongVeSeason.Phase.OnRoad -> "Còn ${phase.daysToTet} ngày đến Tết"
                is DuongVeSeason.Phase.Home ->
                    if (phase.daysToTet == 1) "Đêm Giao Thừa" else "Về đến nhà rồi! Còn ${phase.daysToTet} ngày đến Tết"
                is DuongVeSeason.Phase.Tet -> "Hôm nay là Mùng ${phase.day} Tết"
                else -> ""
            }
        )
    }
}
