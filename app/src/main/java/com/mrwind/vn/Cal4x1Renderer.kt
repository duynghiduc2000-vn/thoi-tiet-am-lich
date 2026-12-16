package com.mrwind.vn

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
// Kiểu "Lịch 4x1" (khung 4x1, chip tên "4x1"): 7 cột ngày, CHỈ ngày hôm nay có chip kính, các ngày khác không có chip.
//
// 7 chip CỐ ĐỊNH CN, T.2 ... T.7 của tuần hiện tại. Chip "hôm nay" là chip kính ĐẬM HƠN
//   (bg_w_cal4x1_today, trắng có alpha, KHÔNG nhuộm màu chủ đề) và di chuyển theo ngày; riêng chip hôm nay có loang NHẸ màu chủ đề (bg_w_cal4x1_today_tint).
//   - Trên cùng : thứ viết tắt "T.2" ... "CN", cỡ chữ nhỏ.
//   - Ở giữa    : ngày dương.
//   - Dưới cùng : ngày âm. Mùng 1 và rằm (15) số màu vàng; mùng 1 và Chủ nhật ghi kèm tháng ("1/11", "5/11") như lịch giấy.
//   - Chủ nhật  : thứ và số dương màu chủ đề.
//
// Dự báo 7 ngày là widget riêng "4x1 TT" (xem Cal4x1TtRenderer).
//
// Nền / Trong suốt: chỉ đổi nền thẻ ngoài (bg_w_glass_soft); các chip kính vẫn giữ. Trong suốt + "Chữ tối" thì chữ đổi sang tối.
// =====================================================================================
object Cal4x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_cal4x1

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    /** Thứ viết tắt, chỉ số = Calendar.DAY_OF_WEEK - 1 (CN = 0). */
    private val WEEKDAYS = listOf("CN", "T.2", "T.3", "T.4", "T.5", "T.6", "T.7")

    private val colIds = listOf(
        R.id.w_c4_col_1, R.id.w_c4_col_2, R.id.w_c4_col_3, R.id.w_c4_col_4,
        R.id.w_c4_col_5, R.id.w_c4_col_6, R.id.w_c4_col_7
    )
    private val tintIds = listOf(
        R.id.w_c4_tint_1, R.id.w_c4_tint_2, R.id.w_c4_tint_3, R.id.w_c4_tint_4,
        R.id.w_c4_tint_5, R.id.w_c4_tint_6, R.id.w_c4_tint_7
    )
    private val topIds = listOf(
        R.id.w_c4_1_top, R.id.w_c4_2_top, R.id.w_c4_3_top, R.id.w_c4_4_top,
        R.id.w_c4_5_top, R.id.w_c4_6_top, R.id.w_c4_7_top
    )
    private val midIds = listOf(
        R.id.w_c4_1_mid, R.id.w_c4_2_mid, R.id.w_c4_3_mid, R.id.w_c4_4_mid,
        R.id.w_c4_5_mid, R.id.w_c4_6_mid, R.id.w_c4_7_mid
    )
    private val rainIds = listOf(
        R.id.w_c4_1_rain, R.id.w_c4_2_rain, R.id.w_c4_3_rain, R.id.w_c4_4_rain,
        R.id.w_c4_5_rain, R.id.w_c4_6_rain, R.id.w_c4_7_rain
    )
    private val botIds = listOf(
        R.id.w_c4_1_bot, R.id.w_c4_2_bot, R.id.w_c4_3_bot, R.id.w_c4_4_bot,
        R.id.w_c4_5_bot, R.id.w_c4_6_bot, R.id.w_c4_7_bot
    )

    // Màu chữ (sáng = như các kiểu kính khác; tối = khi Trong suốt + Chữ tối)
    private const val LIGHT_PRIMARY = 0xFFFBF3EE.toInt()
    private const val LIGHT_SECONDARY = 0xFFE8DDD9.toInt()
    private const val LIGHT_GOLD = 0xFFF4C95D.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF2E2D33.toInt()
    private const val DARK_GOLD = 0xFFB77900.toInt()

    private fun setMidSize(views: RemoteViews, id: Int, dp: Float) {
        views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, dp)
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CAL_4X1, R.drawable.bg_w_glass_soft)

        // Chữ tối: chỉ khi người dùng đã bật "Chữ tối" lúc Trong suốt (giống các kiểu khác)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.CAL_4X1) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.CAL_4X1) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.CAL_4X1)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY
        val gold = if (dark) DARK_GOLD else LIGHT_GOLD

        val today = trueCalendar(VN_TZ)

        // Tuần CN..T.7 chứa hôm nay (CN là ngày đầu tuần)
        val todayDow = today.get(Calendar.DAY_OF_WEEK) - 1 // 0 = CN
        val first = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -todayDow) }
        val todayIdx = todayDow

        for (i in 0..6) {
            val c = (first.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
            val dow = c.get(Calendar.DAY_OF_WEEK) - 1
            val isSunday = dow == 0

            // Chỉ chip hôm nay có nền kính; các ngày còn lại KHÔNG có chip (nền = 0, trong suốt).
            // Đặt rõ CẢ HAI chiều vì launcher giữ view cũ khi cập nhật
            views.setInt(
                colIds[i], "setBackgroundResource",
                if (i == todayIdx) R.drawable.bg_w_cal4x1_today else 0
            )

            // Loang nhẹ màu chủ đề chỉ ở chip hôm nay; đặt rõ cả hai chiều vì launcher giữ view cũ khi cập nhật
            views.setViewVisibility(tintIds[i], if (i == todayIdx) View.VISIBLE else View.GONE)
            if (i == todayIdx) views.setInt(tintIds[i], "setColorFilter", accent)

            // Trên cùng: thứ (Chủ nhật màu chủ đề)
            views.setTextViewText(topIds[i], WEEKDAYS[dow])
            views.setTextColor(topIds[i], if (isSunday) accent else primary)

            // Cỡ chữ chế độ lịch + ẩn dòng mưa (đặt rõ cả hai chiều vì launcher giữ view cũ)
            views.setTextViewTextSize(topIds[i], TypedValue.COMPLEX_UNIT_DIP, 9f)
            views.setTextViewTextSize(botIds[i], TypedValue.COMPLEX_UNIT_DIP, 11f)
            views.setViewVisibility(rainIds[i], View.GONE)
            // Giữa: ngày dương (Chủ nhật màu chủ đề)
            setMidSize(views, midIds[i], 19f)
            views.setTextViewText(midIds[i], c.get(Calendar.DAY_OF_MONTH).toString())
            views.setTextColor(midIds[i], if (isSunday) accent else primary)

            // Dưới: ngày âm (mùng 1 và rằm màu vàng)
            val lunar = try {
                LunarCalendar.convertSolarToLunar(
                    c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
                )
            } catch (_: Exception) { null }
            if (lunar == null) {
                views.setTextViewText(botIds[i], "--")
                views.setTextColor(botIds[i], secondary)
            } else {
                val special = lunar.day == 1 || lunar.day == 15
                views.setTextViewText(botIds[i], if (lunar.day == 1 || isSunday) "${lunar.day}/${lunar.month}" else lunar.day.toString())
                views.setTextColor(botIds[i], if (special) gold else secondary)
            }
        }
    }
}
