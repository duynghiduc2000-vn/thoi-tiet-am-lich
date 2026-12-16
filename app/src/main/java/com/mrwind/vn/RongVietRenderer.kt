package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews

// Kiểu "Rồng Việt" (4x3): logic như Trống đồng, thay mặt trống bằng rồng căn giữa.
object RongVietRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_rongviet

    /** Độ đậm của rồng (0-255), để chữ và bản đồ vẫn dễ đọc. */
    private const val DRAGON_ALPHA = 130

    /** Bản đồ giữ nguyên cỡ (1.0) và đẩy sang phải 15% cạnh trống cho khỏi sát chữ bên trái. Chỉnh hai số này nếu muốn. */
    private const val MAP_SCALE = 1.0f
    private const val MAP_SHIFT_X = 0.15f

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    /** "Đức Linh, Lâm Đồng" -> "Lâm Đồng". Bỏ phần tên nước ở cuối nếu có. */
    private fun provinceOf(locationName: String): String {
        val parts = locationName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val trimmed = if (parts.size >= 3 && parts.last().lowercase().replace(" ", "") in setOf("việtnam", "vietnam")) {
            parts.dropLast(1)
        } else parts
        return VietnamMap.normalizeHcm(trimmed.getOrNull(1).orEmpty())
    }

    /**
     * Đặt bản đồ vào ảnh vuông cùng cỡ với mặt trống. Cỡ bản đồ chỉnh bằng [MAP_SCALE] (1.0 = giữ nguyên) và đẩy sang phải
     * ([MAP_SHIFT_X], tính theo tỉ lệ cạnh ảnh) để không sát chữ ở cột trái, vẫn nằm gọn trong lòng trống.
     */
    private fun centeredSquare(map: Bitmap): Bitmap {
        val s = maxOf(map.width, map.height)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val w = map.width * MAP_SCALE
        val h = map.height * MAP_SCALE
        val left = (s - w) / 2f + s * MAP_SHIFT_X
        val top = (s - h) / 2f
        Canvas(out).drawBitmap(map, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.RONG_VIET, R.drawable.bg_w_vietnam2_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.RONG_VIET)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.RONG_VIET) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.RONG_VIET)
        val primary = if (dark) DARK_PRIMARY else WHITE
        val secondary = if (dark) DARK_SECONDARY else WHITE

        // Nhuộm theo màu chủ đề (ảnh trắng, nét vảy nằm ở kênh alpha); chữ tối thì dùng màu nâu đậm
        views.setInt(R.id.w_rv_dragon, "setColorFilter", if (dark) 0xFF3A2A24.toInt() else accent)
        views.setInt(R.id.w_rv_dragon, "setImageAlpha", DRAGON_ALPHA)
        views.setInt(R.id.w_vn_divider, "setBackgroundColor", if (dark) 0x33000000 else 0x33FFFFFF)

        // Credit Hoa Văn Đại Việt: chữ tối + bỏ bóng khi nền sáng, chữ trắng mờ khi nền tối
        views.setTextColor(R.id.w_rv_credit, if (dark) 0xCC3A2A24.toInt() else 0xCCFFFFFF.toInt())

        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)

        // Địa điểm
        views.setInt(R.id.w_vn_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, VietnamMap.shortenPlace(d.location).uppercase())
        views.setTextColor(R.id.w_loc, accent)
        views.setTextViewText(R.id.w_vn_province, provinceOf(weather?.locationName.orEmpty()))
        views.setTextColor(R.id.w_vn_province, secondary)

        // Giờ (TextClock tự chạy): dấu hai chấm màu chủ đề
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_clock_min, primary)

        // Ngày dương + ngày âm kèm can chi
        val wd = d.solarShort.substringBefore(",").replace("Chủ Nhật", "CN").replace("Thứ ", "T.")
        views.setTextViewText(R.id.w_solar, "$wd, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)
        views.setTextViewText(R.id.w_lunar_line, "Âm lịch: ${d.lunarDay} tháng ${d.lunarMonth}")
        views.setTextColor(R.id.w_lunar_line, accent)
        views.setTextViewText(R.id.w_td_canchi, d.lunarYear)
        views.setTextColor(R.id.w_td_canchi, accent)
        views.setViewVisibility(R.id.w_td_canchi, if (d.lunarYear.isBlank()) View.GONE else View.VISIBLE)

        // Câu châm ngôn ngắn (<= 4 từ) lấy từ DailyAphorism, random mỗi lần widget vẽ lại (không lặp câu vừa hiện)
        views.setTextViewText(R.id.w_td_quote, DailyAphorism.randomTiny(context))
        views.setTextColor(R.id.w_td_quote, secondary)

        // Thời tiết
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, secondary)
        views.setTextViewText(R.id.w_td_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_td_hilo, secondary)

        // Bản đồ (chấm định vị theo lat/lon hiện tại) đặt giữa ảnh vuông để trùng tâm widget như Trống đồng
        val map = VietnamMap.render(context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark)
        views.setImageViewBitmap(R.id.w_td_map, centeredSquare(map))
        attachMapClick(context, views, R.id.w_td_hit, lat, lon, 7016)
    }
}

class RongVietWidget : StyleWidgetProvider(WidgetStyle.RONG_VIET)
