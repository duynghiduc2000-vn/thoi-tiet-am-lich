package com.mrwind.vn

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
// Kiểu "Việt Nam 4" (4x4): nền kính trong; giờ BOLD, ngày dương, chip âm lịch kính (chữ màu chủ đề), thời tiết hiện tại,
// bản đồ Việt Nam (VietnamMap.render, cùng logic widget Việt Nam), dự báo 7 ngày từ hôm nay (thứ, icon, cao, % mưa),
// câu châm ngôn của ngày (DailyAphorism). Nền / Trong suốt / độ trong / Chữ tối như các kiểu kính khác.
// =====================================================================================
object Vietnam4Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_vietnam4

    private val VN_TZ: TimeZone get() = AppTz.local()
    private val WEEKDAYS = listOf("CN", "T.2", "T.3", "T.4", "T.5", "T.6", "T.7")

    private val colIds = listOf(R.id.w_v4_col_1, R.id.w_v4_col_2, R.id.w_v4_col_3, R.id.w_v4_col_4, R.id.w_v4_col_5, R.id.w_v4_col_6, R.id.w_v4_col_7)
    private val topIds = listOf(R.id.w_v4_top_1, R.id.w_v4_top_2, R.id.w_v4_top_3, R.id.w_v4_top_4, R.id.w_v4_top_5, R.id.w_v4_top_6, R.id.w_v4_top_7)
    private val imgIds = listOf(R.id.w_v4_img_1, R.id.w_v4_img_2, R.id.w_v4_img_3, R.id.w_v4_img_4, R.id.w_v4_img_5, R.id.w_v4_img_6, R.id.w_v4_img_7)
    private val hiIds = listOf(R.id.w_v4_hi_1, R.id.w_v4_hi_2, R.id.w_v4_hi_3, R.id.w_v4_hi_4, R.id.w_v4_hi_5, R.id.w_v4_hi_6, R.id.w_v4_hi_7)
    private val rainIds = listOf(R.id.w_v4_rain_1, R.id.w_v4_rain_2, R.id.w_v4_rain_3, R.id.w_v4_rain_4, R.id.w_v4_rain_5, R.id.w_v4_rain_6, R.id.w_v4_rain_7)

    /** Chiều cao widget (dp): dưới COMPACT = ~4x2 (bản thu gọn), dưới MEDIUM = ~4x3 (bỏ % mưa + câu châm ngôn), còn lại = 4x4 đầy đủ. */
    private const val COMPACT_BELOW_DP = 240
    private const val MEDIUM_BELOW_DP = 325
    /** Bề ngang (dp) dưới mức này = ~2x2 => chỉ còn bản đồ. */
    private const val MAP_ONLY_BELOW_DP = 200

    /** Layout hợp với cỡ hiện tại của một widget đang đặt trên màn hình. */
    fun layoutFor(context: Context, manager: AppWidgetManager, id: Int): Int {
        val o = try { manager.getAppWidgetOptions(id) } catch (_: Exception) { return layoutRes }
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val h = o.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val w = o.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        return when {
            w in 1 until MAP_ONLY_BELOW_DP -> R.layout.widget_vietnam4_map
            h <= 0 -> layoutRes
            h < COMPACT_BELOW_DP -> R.layout.widget_vietnam4_compact
            h < MEDIUM_BELOW_DP -> R.layout.widget_vietnam4_medium
            else -> layoutRes
        }
    }

    /** RemoteViews đúng cỡ của một widget đang đặt trên màn hình (4x4 đầy đủ / 4x3 vừa / 4x2 thu gọn / 2x2 chỉ bản đồ). */
    fun buildFor(context: Context, manager: AppWidgetManager, id: Int): RemoteViews =
        build(context, layoutFor(context, manager, id))

    /**
     * Android 12+: gửi cùng lúc cả 4 bố cục kèm cỡ tối thiểu của từng bố cục (RemoteViews theo kích thước).
     * Launcher tự chọn bản vừa với cỡ thật đang hiển thị nên không phụ thuộc vào số đo mà launcher báo qua
     * getAppWidgetOptions (một số launcher như Nubia báo sai, khiến bản thu gọn không bao giờ được chọn).
     * Android thấp hơn 12: dùng cách cũ (buildFor).
     */
    fun buildResponsive(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return buildFor(context, manager, id)
        return try {
            RemoteViews(
                mapOf(
                    SizeF(1f, 1f) to build(context, R.layout.widget_vietnam4_map),
                    SizeF(MAP_ONLY_BELOW_DP.toFloat(), 1f) to build(context, R.layout.widget_vietnam4_compact),
                    SizeF(MAP_ONLY_BELOW_DP.toFloat(), COMPACT_BELOW_DP.toFloat()) to build(context, R.layout.widget_vietnam4_medium),
                    SizeF(MAP_ONLY_BELOW_DP.toFloat(), MEDIUM_BELOW_DP.toFloat()) to build(context, layoutRes)
                )
            )
        } catch (_: Exception) {
            buildFor(context, manager, id)
        }
    }

    private const val CREAM = 0xFFFFF6EA.toInt()
    private const val GREY = 0xFFC3C7D1.toInt()
    private const val RAIN_BLUE = 0xFF6FA8F0.toInt()
    private const val RAIN_BLUE_DARK = 0xFF1F5FA8.toInt()

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getWidgetAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.VIETNAM4, R.drawable.bg_w_glass_soft)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.VIETNAM4)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.VIETNAM4) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.VIETNAM4)
        val primary = if (dark) 0xFF1C1B1F.toInt() else CREAM
        val secondary = if (dark) 0xFF4B4A52.toInt() else GREY

        // Địa điểm
        views.setInt(R.id.w_v4_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextColor(R.id.w_loc, accent) // địa điểm: đậm + màu chủ đề

        // Giờ (TextClock tự chạy, bold trong layout): dấu hai chấm màu chủ đề
        views.setTextColor(R.id.w_clock_hour, primary)
        views.setTextColor(R.id.w_colon, accent)
        views.setTextColor(R.id.w_clock_min, primary)

        // Ngày dương + chip âm lịch (kính, chữ màu chủ đề). Đặt rõ cả hai chiều vì launcher giữ view cũ.
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, if (dark) primary else 0xFFFFFFFF.toInt()) // ngày tháng: trắng
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)
        views.setInt(R.id.w_lunar_line, "setBackgroundResource", if (dark) R.drawable.bg_w_vn2_pill_dark else R.drawable.bg_w_mrwind_chip)

        // Thời tiết hiện tại
        views.setTextViewText(R.id.w_v4_icon, d.emoji) // icon hệ thống (emoji)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, secondary)
        views.setTextViewText(R.id.w_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setTextColor(R.id.w_hilo, secondary)

        // Dự báo 7 ngày từ hôm nay (đã lưu dạng "dd/MM|icon|cao|thấp|%mưa")
        val today = trueCalendar(VN_TZ)
        val saved = try { AppPrefs.getNextSevenDaysForecast(context) } catch (_: Exception) { emptyList() }
        val byDate = HashMap<Int, List<String>>()
        for (entry in saved) {
            val p = entry.split("|")
            val dm = p.getOrNull(0)?.trim()?.split("/")
            val dd = dm?.getOrNull(0)?.trim()?.toIntOrNull()
            val mm = dm?.getOrNull(1)?.trim()?.toIntOrNull()
            if (dd != null && mm != null) byDate[mm * 100 + dd] = p
        }
        for (i in 0..6) {
            val c = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
            val dow = c.get(Calendar.DAY_OF_WEEK) - 1
            val parts = if (i == 0) null else byDate[(c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)]

            // Chỉ cột hôm nay có chip kính (đặt rõ cả hai chiều)
            views.setInt(colIds[i], "setBackgroundResource", if (i == 0) R.drawable.bg_w_cal4x1_today else 0)

            views.setTextViewText(topIds[i], WEEKDAYS[dow])
            views.setTextColor(topIds[i], secondary)

            val emoji = if (i == 0) d.emoji else parts?.getOrNull(1)?.trim().orEmpty()
            views.setTextViewText(imgIds[i], emoji.ifEmpty { "–" })

            val hiRaw = if (i == 0) d.maxTemp.trim() else parts?.getOrNull(2)?.trim().orEmpty()
            val hiOk = hiRaw.isNotEmpty() && !hiRaw.contains("--")
            views.setTextViewText(hiIds[i], if (hiOk) hiRaw.removeSuffix("°") + "°" else "–")
            views.setTextColor(hiIds[i], primary)

            val rain = if (i == 0) AppPrefs.getTodayRainChance(context) else parts?.getOrNull(4)?.trim()?.toIntOrNull() ?: -1
            views.setViewVisibility(rainIds[i], if (rain >= 0) View.VISIBLE else View.INVISIBLE)
            if (rain >= 0) {
                views.setTextViewText(rainIds[i], "$rain%")
                views.setTextColor(rainIds[i], if (dark) RAIN_BLUE_DARK else RAIN_BLUE)
            }
        }

        // Đường kẻ + câu châm ngôn của ngày
        views.setInt(R.id.w_v4_divider, "setBackgroundColor", if (dark) 0x33000000 else 0x33FFFFFF)
        views.setTextViewText(R.id.w_quote, "“${DailyAphorism.today().trim()}”")
        views.setTextColor(R.id.w_quote, primary)

        // Bản đồ: cùng logic widget Việt Nam (chấm định vị theo lat/lon của địa điểm hiện tại)
        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)
        views.setImageViewBitmap(
            R.id.w_vn4_map,
            VietnamMap.render(context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark, 1.25f)
        )
        attachMapClick(context, views, R.id.w_vn4_map, lat, lon, 7041)

        // Hiệu ứng thời tiết động (mưa / nắng / mây...), phủ lên toàn widget
        WeatherFx.attach(context, views)
    }
}
