package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews
import java.util.Locale
import java.util.TimeZone

// =====================================================================================
// Kiểu "Mr.Wind" (khung 4x2): nền kính trong như ảnh mẫu.
//   - Chip âm lịch "30/10 ÂL · Bính Thìn": kính + nhuộm / viền / chữ theo màu chủ đề.
//   - Chip nhiệt độ "32°C": kính, chữ nhiệt độ theo màu chủ đề (cao / thấp cũng theo màu chủ đề).
//   - Địa điểm chỉ lấy phần trước dấu phẩy đầu tiên.
//   - Giờ dùng font serif đậm (TextClock "HH:mm" trong layout).
//   - Chip kính dự báo 7 ngày (dd/MM + icon + nhiệt độ cao màu chủ đề), bắt đầu từ ngày mai như ảnh mẫu.
// Nền / Trong suốt: chỉ đổi nền thẻ ngoài (bg_w_glass_soft); các chip kính vẫn giữ.
// Chỉ dùng dữ liệu có sẵn (WidgetSnapshot + AppPrefs.getWeather cho tốc độ gió) nên không cần sửa WidgetSnapshot.
// =====================================================================================
object MrWindRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_mrwind

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private val labelIds = listOf(
        R.id.w_day_1_label, R.id.w_day_2_label, R.id.w_day_3_label, R.id.w_day_4_label,
        R.id.w_day_5_label, R.id.w_day_6_label, R.id.w_day_7_label
    )
    private val iconIds = listOf(
        R.id.w_day_1_icon, R.id.w_day_2_icon, R.id.w_day_3_icon, R.id.w_day_4_icon,
        R.id.w_day_5_icon, R.id.w_day_6_icon, R.id.w_day_7_icon
    )

    private val tempIds = listOf(
        R.id.w_day_1_temp, R.id.w_day_2_temp, R.id.w_day_3_temp, R.id.w_day_4_temp,
        R.id.w_day_5_temp, R.id.w_day_6_temp, R.id.w_day_7_temp
    )

    /** Viền chip âm lịch vẽ sẵn bằng Bitmap (tránh setColorFilter làm launcher tô kín hình chỉ có stroke). Độ đậm viền: sửa alpha 0x80. */
    private fun pillOutline(color: Int, w: Int = 360, h: Int = 60, stroke: Float = 2f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = Color.argb(0x80, Color.red(color), Color.green(color), Color.blue(color))
        }
        val r = h / 2f
        Canvas(bmp).drawRoundRect(RectF(stroke, stroke, w - stroke, h - stroke), r, r, paint)
        return bmp
    }

    /** "32°" -> "32°C" (WidgetSnapshot đã bỏ chữ C). */
    private fun tempWithUnit(t: String): String {
        val s = t.trim()
        return if (s.endsWith("°")) s + "C" else s
    }

    /** "7km/h" -> "7 km/h". */
    private fun windText(raw: String): String =
        raw.trim().replace(Regex("\\s*km/h", RegexOption.IGNORE_CASE), " km/h").ifBlank { "-- km/h" }

    /** Ngày hiển thị "dd/MM" từ dự báo đã lưu ("dd/MM|icon"); không đọc được thì tự tính từ ngày mai. */
    private fun dayLabel(saved: List<String>, i: Int, base: java.util.Calendar): String {
        val raw = saved.getOrNull(i)?.split("|")?.getOrNull(0)?.trim().orEmpty()
        val m = Regex("^(\\d{1,2})/(\\d{1,2})$").find(raw)
        if (m != null) {
            return String.format(Locale.US, "%02d/%02d", m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        val c = (base.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, i + 1) }
        return String.format(Locale.US, "%02d/%02d", c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.MONTH) + 1)
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.MR_WIND, R.drawable.bg_w_glass_soft)

        // Chip âm lịch: nhuộm + viền + chữ theo màu chủ đề
        views.setInt(R.id.w_mw_lunar_tint, "setColorFilter", accent)
        views.setImageViewBitmap(R.id.w_mw_lunar_outline, pillOutline(accent))
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)

        // "Thứ Ba · 08/12/2026"
        val cal = trueCalendar(VN_TZ)
        val dateText = String.format(
            Locale.US, "%02d/%02d/%04d",
            cal.get(java.util.Calendar.DAY_OF_MONTH), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.YEAR)
        )
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull} · $dateText")

        // Chip nhiệt độ
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, tempWithUnit(d.temp))
        views.setTextColor(R.id.w_temp, accent)

        // Địa điểm: chỉ phần trước dấu phẩy đầu tiên
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextViewText(R.id.w_desc, d.desc)

        val wind = try { AppPrefs.getWeather(context).windSpeed } catch (_: Exception) { "" }
        views.setTextViewText(
            R.id.w_line_weather,
            "💧 ${d.humidity.ifBlank { "--" }} · 💨 ${windText(wind)}"
        )
        views.setTextViewText(R.id.w_hilo, "▲${d.maxTemp.ifBlank { "--" }}  ▼${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_hilo, accent)

        // Dự báo 7 ngày tới (bắt đầu từ ngày mai)
        val saved = try { AppPrefs.getNextSevenDaysForecast(context) } catch (_: Exception) { emptyList() }
        for (i in 0..6) {
            val icon = saved.getOrNull(i)?.split("|")?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: d.emoji
            views.setTextViewText(labelIds[i], dayLabel(saved, i, cal))
            views.setTextViewText(iconIds[i], icon)

            // Nhiệt độ cao (màu chủ đề). Dữ liệu cũ chưa có (trước lần cập nhật thời tiết kế tiếp) hoặc "--°" thì để trống
            // nhưng vẫn giữ chỗ (INVISIBLE) để chip không co lại; đặt rõ cả hai chiều vì launcher giữ view cũ.
            val hi = saved.getOrNull(i)?.split("|")?.getOrNull(2)?.trim().orEmpty()
            val ok = hi.isNotEmpty() && !hi.contains("--")
            views.setTextViewText(tempIds[i], if (ok) hi else "")
            views.setTextColor(tempIds[i], accent)
            views.setViewVisibility(tempIds[i], if (ok) View.VISIBLE else View.INVISIBLE)
        }
    }
}
