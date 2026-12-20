package com.mrwind.vn

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import kotlin.math.roundToInt

// =====================================================================================
// Kiểu "Thời tiết 1x2" (1 ô ngang x 2 ô dọc): nền kính chuẩn (bg_w_glass_soft, kéo được độ trong).
//   - Mặc định: địa điểm, nhiệt độ lớn, icon thời tiết của máy (emoji hệ thống), mô tả.
//   - Nút "Dự báo" dưới khung xem trước (dùng chung cờ WidgetBgPrefs.isTodoMode của kiểu này):
//     đổi sang địa điểm, icon + nhiệt độ hiện tại, đường kẻ, 4 mốc giờ (cách nhau 3 giờ) kèm icon + nhiệt độ.
// TOÀN BỘ chữ BOLD và theo MÀU CHỦ ĐỀ. Nền / Trong suốt / độ trong như các kiểu kính khác.
// Không hỗ trợ hiệu ứng Fx (xem WidgetStyle.FX_UNSUPPORTED).
// =====================================================================================
object Weather1x2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_weather1x2

    private const val ROWS = 4
    private const val HOUR_STEP = 3

    private class Row(val hour: String, val icon: String, val temp: String)

    private val HOUR_IDS = intArrayOf(R.id.w_w12_h1, R.id.w_w12_h2, R.id.w_w12_h3, R.id.w_w12_h4)
    private val ICON_IDS = intArrayOf(R.id.w_w12_i1, R.id.w_w12_i2, R.id.w_w12_i3, R.id.w_w12_i4)
    private val TEMP_IDS = intArrayOf(R.id.w_w12_t1, R.id.w_w12_t2, R.id.w_w12_t3, R.id.w_w12_t4)
    private val ROW_IDS = intArrayOf(R.id.w_w12_r1, R.id.w_w12_r2, R.id.w_w12_r3, R.id.w_w12_r4)

    /** Icon theo mã thời tiết (emoji của máy). Ban đêm trời quang / ít mây đổi sang trăng / mây. */
    private fun iconFor(code: Int, hour: Int): String {
        val night = hour >= 18 || hour < 5
        return when {
            night && code == 0 -> "🌙"
            night && (code == 1 || code == 2) -> "☁️"
            else -> when (code) {
                0 -> "☀️"
                1, 2 -> "⛅"
                3 -> "☁️"
                45, 48 -> "🌫️"
                51, 53, 55, 56, 57 -> "🌦️"
                61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
                71, 73, 75, 77, 85, 86 -> "❄️"
                95, 96, 99 -> "⛈️"
                else -> "🌤️"
            }
        }
    }

    /** 4 mốc giờ kế tiếp, cách nhau 3 giờ (vd 10h, 13h, 16h, 19h), lấy từ dự báo theo giờ đã lưu. */
    private fun hourlyRows(context: Context): List<Row> {
        val out = mutableListOf<Row>()
        val weather = AppPrefs.getWeather(context)
        try {
            val nowSlot = AppTz.weatherNowSlot(context)
            val arr = JSONArray(AppPrefs.getHourlyForecastJson(context))
            var seen = 0
            for (i in 0 until arr.length()) {
                if (out.size >= ROWS) break
                val o = arr.optJSONObject(i) ?: continue
                val t = o.optString("t", "")
                if (t.length < 13 || t <= nowSlot) continue
                if (seen++ % HOUR_STEP != 0) continue
                val hour = t.substring(11, 13).toIntOrNull() ?: continue
                val temp = o.optDouble("temp", Double.NaN)
                out.add(
                    Row(
                        "${hour}h",
                        iconFor(o.optInt("code", weather.weatherCode), hour),
                        if (temp.isNaN()) "--°" else "${temp.roundToInt()}°"
                    )
                )
            }
        } catch (_: Exception) {
        }
        if (out.isEmpty()) {
            // Chưa có dự báo theo giờ đã lưu: dùng tạm 4 mốc cũ (dạng "HH:mm 31°", cách nhau 2 giờ)
            listOf(weather.hour1, weather.hour2, weather.hour3, weather.hour4).forEach { raw ->
                val t = raw.trim()
                val sp = t.indexOf(' ')
                if (t.isNotEmpty() && !t.startsWith("--") && sp > 0) {
                    val hour = t.substring(0, sp).substringBefore(':').toIntOrNull() ?: return@forEach
                    out.add(Row("${hour}h", iconFor(weather.weatherCode, hour), t.substring(sp + 1).trim()))
                }
            }
        }
        return out
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.WEATHER_1X2, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)
        val forecast = WidgetBgPrefs.isTodoMode(context, WidgetStyle.WEATHER_1X2)
        val place = d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" }

        // Đặt rõ cả hai chiều (hiện / ẩn) vì launcher giữ lại view cũ khi cập nhật
        views.setViewVisibility(R.id.w_w12_now, if (forecast) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.w_w12_fc, if (forecast) View.VISIBLE else View.GONE)

        // ---- Bản mặc định ----
        views.setTextViewText(R.id.w_loc, place)
        views.setTextColor(R.id.w_loc, accent)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_w12_icon, d.emoji)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, accent)

        // ---- Bản Dự báo ----
        views.setTextViewText(R.id.w_w12_fc_loc, place)
        views.setTextColor(R.id.w_w12_fc_loc, accent)
        views.setTextViewText(R.id.w_w12_fc_icon, d.emoji)
        views.setTextViewText(R.id.w_w12_fc_temp, d.temp)
        views.setTextColor(R.id.w_w12_fc_temp, accent)
        views.setInt(R.id.w_w12_line, "setBackgroundColor", (accent and 0x00FFFFFF) or 0x66000000)

        val rows = if (forecast) hourlyRows(context) else emptyList()
        for (i in 0 until ROWS) {
            val r = rows.getOrNull(i)
            if (r == null) {
                // Chưa có dự báo nào: hàng đầu báo "Chưa có dự báo", các hàng còn lại ẩn
                if (i == 0 && forecast) {
                    views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                    views.setTextViewText(HOUR_IDS[i], "Chưa có dự báo")
                    views.setTextColor(HOUR_IDS[i], accent)
                    views.setTextViewText(ICON_IDS[i], "")
                    views.setTextViewText(TEMP_IDS[i], "")
                } else {
                    views.setViewVisibility(ROW_IDS[i], View.GONE)
                }
                continue
            }
            views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
            views.setTextViewText(HOUR_IDS[i], r.hour)
            views.setTextColor(HOUR_IDS[i], accent)
            views.setTextViewText(ICON_IDS[i], r.icon)
            views.setTextViewText(TEMP_IDS[i], r.temp)
            views.setTextColor(TEMP_IDS[i], accent)
        }
    }
}
