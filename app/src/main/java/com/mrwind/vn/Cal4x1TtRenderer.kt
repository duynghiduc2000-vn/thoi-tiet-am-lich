package com.mrwind.vn

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
// Kiểu "4x1 TT" (khung 4x1): dự báo thời tiết của tuần hiện tại CN..T.7, chỉ chip hôm nay có nền kính.
// Mỗi cột: thứ / icon / nhiệt độ cao (màu chủ đề) / thấp / % mưa. Ngày đã qua trong tuần hiện dấu "–".
// Nền / Trong suốt / độ trong nền: như các kiểu kính khác. Trong suốt + "Chữ tối" thì chữ đổi sang tối.
// Chỉ dùng dữ liệu có sẵn (WidgetSnapshot + AppPrefs.getNextSevenDaysForecast).
// =====================================================================================
object Cal4x1TtRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_cal4x1_tt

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
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF2E2D33.toInt()

    private fun setMidSize(views: RemoteViews, id: Int, dp: Float) {
        views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, dp)
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.CAL_4X1_TT, R.drawable.bg_w_glass_soft)

        // Chữ tối: chỉ khi người dùng đã bật "Chữ tối" lúc Trong suốt (giống các kiểu khác)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.CAL_4X1_TT) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.CAL_4X1_TT) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.CAL_4X1_TT)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY

        val today = trueCalendar(VN_TZ)

        // Hiển thị tuần CN..T.7 chứa hôm nay (CN là ngày đầu tuần).
        // Các ngày đã qua trong tuần không có dự báo nên chỉ hiện dấu "–".
        val todayDow = today.get(Calendar.DAY_OF_WEEK) - 1 // 0 = CN
        val first = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -todayDow) }
        val todayIdx = todayDow

        // Dự báo đã lưu dạng "dd/MM|icon|cao", tra theo ngày để khớp đúng cột trong tuần
        val saved = try { AppPrefs.getNextSevenDaysForecast(context) } catch (_: Exception) { emptyList() }
        val forecastByDate = HashMap<Int, List<String>>()
        for (entry in saved) {
            val p = entry.split("|")
            val dm = p.getOrNull(0)?.trim()?.split("/")
            val dd = dm?.getOrNull(0)?.trim()?.toIntOrNull()
            val mm = dm?.getOrNull(1)?.trim()?.toIntOrNull()
            if (dd != null && mm != null) forecastByDate[mm * 100 + dd] = p
        }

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

            // Giữa: icon thời tiết (hôm nay theo thời tiết hiện tại, các ngày sau theo dự báo đã lưu)
            val isPast = i < todayIdx
            val parts = if (i <= todayIdx) null
            else forecastByDate[(c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)]
            val icon = if (isPast) "–"
            else parts?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: d.emoji
            // Thu nhỏ thứ / icon / nhiệt độ một chút để thêm dòng % mưa
            views.setTextViewTextSize(topIds[i], TypedValue.COMPLEX_UNIT_DIP, 8f)
            views.setTextViewTextSize(botIds[i], TypedValue.COMPLEX_UNIT_DIP, 9.5f)
            setMidSize(views, midIds[i], 14.5f)
            views.setTextViewText(midIds[i], icon)
            views.setTextColor(midIds[i], if (isPast) secondary else primary)

            // Dưới: nhiệt độ "cao/thấp" kiểu 33°/21° (cao màu chủ đề, thấp màu phụ). Ngày đã qua / chưa có dữ liệu thì để trống nhưng vẫn giữ chỗ.
            val hiRaw = when {
                isPast -> ""
                i == todayIdx -> d.maxTemp.trim()
                else -> parts?.getOrNull(2)?.trim().orEmpty()
            }
            val loRaw = when {
                isPast -> ""
                i == todayIdx -> d.minTemp.trim()
                else -> parts?.getOrNull(3)?.trim().orEmpty()
            }
            val hiOk = hiRaw.isNotEmpty() && !hiRaw.contains("--")
            val loOk = loRaw.isNotEmpty() && !loRaw.contains("--")
            // Giữ ký tự độ cho cả hai số (dữ liệu thiếu "°" thì tự thêm)
            val hiNum = hiRaw.removeSuffix("°") + "°"
            val loNum = loRaw.removeSuffix("°") + "°"
            val tempText = SpannableStringBuilder().apply {
                when {
                    hiOk && loOk -> {
                        append(hiNum)
                        setSpan(ForegroundColorSpan(accent), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        val start = length
                        append("/$loNum")
                        setSpan(ForegroundColorSpan(secondary), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    hiOk -> {
                        append(hiNum)
                        setSpan(ForegroundColorSpan(accent), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
            views.setTextViewText(botIds[i], tempText)

            // Dòng cuối: xác suất mưa. Không có dữ liệu thì ẩn (INVISIBLE) nhưng vẫn giữ chỗ để chip không co lại.
            val rain = when {
                isPast -> -1
                i == todayIdx -> AppPrefs.getTodayRainChance(context)
                else -> parts?.getOrNull(4)?.trim()?.toIntOrNull() ?: -1
            }
            views.setViewVisibility(rainIds[i], if (rain >= 0) View.VISIBLE else View.INVISIBLE)
            if (rain >= 0) {
                views.setTextViewText(rainIds[i], "💧$rain%")
                views.setTextColor(rainIds[i], secondary)
            }
        }
    }
}
