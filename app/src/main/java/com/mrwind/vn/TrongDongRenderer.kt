package com.mrwind.vn

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Trống đồng" (khung 4x3).
// - Nền: kính liquid y hệt Việt Nam 2/3 (bg_w_vietnam2_card). Nút "Nền" / "Trong suốt" dưới khung xem trước:
//   chọn Trong suốt thì chỉ bỏ nền kính, trống đồng và bản đồ vẫn giữ.
// - Mặt trống đồng (ic_w_trongdong) nằm DƯỚI bản đồ và chữ, nhuộm theo màu chủ đề và luôn NHẠT
//   (chỉnh độ đậm ở DRUM_ALPHA / DRUM_ALPHA_DARK) để không lấn át giờ, bản đồ, thời tiết.
// - Dưới ngày âm là một câu châm ngôn ngắn (<= 4 từ) in nghiêng, random mỗi lần widget cập nhật.
// - Bản đồ đặt trong ảnh vuông cùng cỡ với trống nên luôn nằm đúng tâm trống ở mọi kích thước widget.
// =====================================================================================
object TrongDongRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_trongdong

    /** Độ đậm của trống đồng (0-255). Muốn nhạt hơn/đậm hơn chỉ sửa hai số này. */
    private const val DRUM_ALPHA = 130
    private const val DRUM_ALPHA_DARK = 96

    /** Bản đồ giữ nguyên cỡ (1.0) và đẩy sang phải 15% cạnh trống cho khỏi sát chữ bên trái. Chỉnh hai số này nếu muốn. */
    private const val MAP_SCALE = 1.0f
    private const val MAP_SHIFT_X = 0.15f

    /** Chiều cao (dp) dưới mức này = 4x2; bề ngang dưới mức này = 2x2 (chỉ bản đồ). Đổi cỡ chưa đúng thì chỉnh hai số này. */
    private const val COMPACT_BELOW_DP = 200
    private const val MAP_ONLY_BELOW_DP = 200

    /** Layout hợp với cỡ hiện tại của một widget đang đặt trên màn hình. */
    private fun layoutFor(context: Context, manager: AppWidgetManager, id: Int): Int {
        val o = try { manager.getAppWidgetOptions(id) } catch (_: Exception) { return layoutRes }
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val h = o.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val w = o.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        return when {
            w in 1 until MAP_ONLY_BELOW_DP -> R.layout.widget_trongdong_map
            h in 1 until COMPACT_BELOW_DP -> R.layout.widget_trongdong_compact
            else -> layoutRes
        }
    }

    /** RemoteViews đúng cỡ của một widget (4x3 / 4x2 / 2x2). */
    fun buildFor(context: Context, manager: AppWidgetManager, id: Int): RemoteViews =
        build(context, layoutFor(context, manager, id))

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()
    private const val DARK_DRUM = 0xFF3A2A24.toInt()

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
    private fun centeredSquare(map: Bitmap, shiftX: Float): Bitmap {
        val s = maxOf(map.width, map.height)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val w = map.width * MAP_SCALE
        val h = map.height * MAP_SCALE
        val left = (s - w) / 2f + s * shiftX
        val top = (s - h) / 2f
        Canvas(out).drawBitmap(map, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Pha màu chủ đề với trắng 30% cho dịu, giữ alpha đầy (độ nhạt do setImageAlpha lo). */
    private fun softAccent(accent: Int): Int {
        fun mix(a: Int, b: Int) = (a * 0.7f + b * 0.3f).toInt().coerceIn(0, 255)
        val r = mix((accent shr 16) and 0xFF, 255)
        val g = mix((accent shr 8) and 0xFF, 255)
        val b = mix(accent and 0xFF, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getWidgetAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.TRONG_DONG, R.drawable.bg_w_vietnam2_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.TRONG_DONG)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.TRONG_DONG) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.TRONG_DONG)
        val primary = if (dark) DARK_PRIMARY else WHITE
        val secondary = if (dark) DARK_SECONDARY else WHITE

        // Trống đồng: nhuộm màu chủ đề, luôn nhạt (đặt rõ mọi trường hợp vì launcher giữ view cũ)
        views.setInt(R.id.w_td_drum, "setColorFilter", if (dark) DARK_DRUM else softAccent(accent))
        views.setInt(R.id.w_td_drum, "setImageAlpha", if (dark) DRUM_ALPHA_DARK else DRUM_ALPHA)
        views.setInt(R.id.w_vn_divider, "setBackgroundColor", if (dark) 0x33000000 else 0x33FFFFFF)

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

        // Bản đồ (chấm định vị theo lat/lon hiện tại) đặt giữa ảnh vuông để trùng tâm trống đồng
        // Bản 2x2: bản đồ nằm chính giữa trống (không đẩy sang phải), nhãn phóng to cho dễ đọc
        val mapOnly = views.layoutId == GlassLayouts.pick(
            R.layout.widget_trongdong_map, WidgetBgPrefs.getGlassLevel(context, WidgetStyle.TRONG_DONG)
        )
        val map = VietnamMap.render(context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark,
            if (mapOnly) 1.5f else 1f)
        views.setImageViewBitmap(R.id.w_td_map, centeredSquare(map, if (mapOnly) 0f else MAP_SHIFT_X))
        attachMapClick(context, views, R.id.w_td_hit, lat, lon, 7014)
    }
}

/** Widget "Trống đồng": kéo đổi cỡ thì tự chuyển bố cục 4x3 / 4x2 / 2x2. */
class TrongDongWidget : StyleWidgetProvider(WidgetStyle.TRONG_DONG) {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) WidgetLock.update(context, manager, TrongDongWidget::class.java, intArrayOf(id)) { TrongDongRenderer.buildFor(context, manager, id) }
        BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        WidgetLock.update(context, manager, TrongDongWidget::class.java, intArrayOf(appWidgetId)) { TrongDongRenderer.buildFor(context, manager, appWidgetId) }
    }
}
