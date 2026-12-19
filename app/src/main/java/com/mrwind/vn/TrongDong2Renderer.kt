package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
// Kiểu "Trống Đồng 2" (khung 4x3).
// - Nền: kính liquid y hệt Trống đồng / Việt Nam 2 (bg_w_vietnam2_card). Nút "Nền" / "Trong suốt" dưới khung xem trước:
//   chọn Trong suốt thì chỉ bỏ nền kính, bản đồ, mặt trống và các chip vẫn giữ. Chip dự báo dùng nền kính bg_w_vn2_pill.
// - Bên trái: bản đồ Việt Nam (VietnamMap.render, dùng lại ảnh bản đồ có sẵn). Chip địa danh vẽ CHUNG kiểu với widget
//   Trống đồng: nhãn kính có viền màu chủ đề + đường nối + chấm định vị, tên qua VietnamMap.shortenPlace(d.location).
//   Bản đồ hiển thị nhỏ hơn bên Trống đồng nên nhãn được phóng [MAP_LABEL_SCALE] lần cho dễ đọc.
// - Bên phải: mặt trống đồng làm ĐỒNG HỒ KIM (ảnh trống ic_w_trongdong có sẵn + 12 vạch giờ vẽ bằng code, kim là AnalogClock
//   nên tự chạy theo phút, không cần báo thức). Dưới mặt trống: ngày lớn "10", "T5 / Th12" và chip "1/11 âm" nền đặc theo màu chủ đề.
// - Dưới cùng: dải dự báo 3 ngày (hôm nay + 2 ngày tới), chỉ gồm icon thời tiết (bộ ic_w_* của app, nhuộm màu chủ đề) và nhiệt độ cao.
// - Hai dải răng cưa trên / dưới nhuộm màu chủ đề.
// - Chữ tối (công tắc "Chữ tối" khi Trong suốt): mặt trống, kim, chữ đổi sang tông tối.
// =====================================================================================
object TrongDong2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_trongdong2

    /** Phóng nhãn địa danh + chấm định vị trên bản đồ (1.0 = cỡ ở widget Trống đồng). Nhãn bé / to quá thì chỉnh số này. */
    private const val MAP_LABEL_SCALE = 1.5f

    /** Cạnh ảnh mặt trống (px). Độ đậm hoa văn trống: DRUM_ALPHA (0-255). */
    private const val DIAL_SIZE = 512
    private const val DRUM_ALPHA = 235

    private const val CREAM = 0xFFFFF0DC.toInt()
    private const val CREAM_SOFT = 0xFFE9D8BF.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()
    private const val DARK_DRUM = 0xFF3A2A24.toInt()
    private const val DARK_INK = 0xFF2A1E18.toInt()

    private val labelIds = listOf(R.id.w_td2_f0_label, R.id.w_td2_f1_label, R.id.w_td2_f2_label)
    private val iconIds = listOf(R.id.w_td2_f0_icon, R.id.w_td2_f1_icon, R.id.w_td2_f2_icon)
    private val tempIds = listOf(R.id.w_td2_f0_temp, R.id.w_td2_f1_temp, R.id.w_td2_f2_temp)

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    /** Pha màu chủ đề với trắng 30% cho dịu (giống Trống đồng). */
    private fun softAccent(accent: Int): Int {
        fun mix(a: Int, b: Int) = (a * 0.7f + b * 0.3f).toInt().coerceIn(0, 255)
        val r = mix((accent shr 16) and 0xFF, 255)
        val g = mix((accent shr 8) and 0xFF, 255)
        val b = mix(accent and 0xFF, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** Chữ trên chip màu chủ đề: màu chủ đề sáng thì dùng chữ tối, còn lại chữ trắng. */
    private fun onAccent(accent: Int): Int {
        val lum = (0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent)) / 255.0
        return if (lum > 0.68) DARK_PRIMARY else Color.WHITE
    }

    /**
     * Mặt trống đồng làm mặt đồng hồ: đĩa nền bán trong suốt + ảnh trống (nhuộm màu chủ đề) + 12 vạch giờ.
     * Kim và chấm tâm KHÔNG vẽ ở đây (kim là AnalogClock, chấm tâm là [centerCap]).
     */
    private fun dial(context: Context, accent: Int, dark: Boolean): Bitmap {
        val s = DIAL_SIZE
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = s / 2f

        // 1. Đĩa nền: tối bán trong (chữ sáng) hoặc sáng bán trong (chữ tối) để hoa văn và kim nổi lên
        c.drawCircle(r, r, r - 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) 0x80FFFFFF.toInt() else 0x73000000
        })

        // 2. Mặt trống đồng (ảnh trắng nền trong suốt) nhuộm màu chủ đề
        val drum = try { BitmapFactory.decodeResource(context.resources, R.drawable.ic_w_trongdong) } catch (_: Throwable) { null }
        if (drum != null) {
            val tint = withAlpha(if (dark) DARK_DRUM else softAccent(accent), DRUM_ALPHA)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
            }
            c.drawBitmap(drum, null, RectF(0f, 0f, s.toFloat(), s.toFloat()), p)
            drum.recycle()
        }

        // 3. 12 vạch giờ (viền tối + lõi kem) nằm ở dải hoa văn ngoài cùng; vạch 12 / 3 / 6 / 9 dài và dày hơn
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = if (dark) 0xCCFFFFFF.toInt() else 0xB3140C08.toInt()
        }
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = if (dark) DARK_INK else CREAM
        }
        for (i in 0 until 12) {
            val major = i % 3 == 0
            val ang = Math.toRadians(i * 30.0 - 90.0)
            val r0 = r * (if (major) 0.74f else 0.79f)
            val r1 = r * 0.92f
            val x0 = r + cos(ang).toFloat() * r0
            val y0 = r + sin(ang).toFloat() * r0
            val x1 = r + cos(ang).toFloat() * r1
            val y1 = r + sin(ang).toFloat() * r1
            outline.strokeWidth = if (major) 18f else 14f
            core.strokeWidth = if (major) 10f else 7f
            c.drawLine(x0, y0, x1, y1, outline)
            c.drawLine(x0, y0, x1, y1, core)
        }
        return bmp
    }

    /** Chấm tâm kim: viền trắng + lõi màu chủ đề (nằm TRÊN kim nên là ImageView riêng). */
    private fun centerCap(accent: Int, dark: Boolean): Bitmap {
        val s = 64
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val m = s / 2f
        c.drawCircle(m, m, m - 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) 0xFF2A1E18.toInt() else Color.WHITE
        })
        c.drawCircle(m, m, m * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        return bmp
    }

    /**
     * Số ngày lớn vẽ thành Bitmap cao 96px (hiển thị cao 32dp), nét số nằm chính giữa chiều cao.
     * Dùng Bitmap thay TextView vì chiều cao dòng của font thay đổi theo máy làm số bị lệch / cắt.
     */
    private fun dayBitmap(text: String, color: Int): Bitmap {
        val h = 96
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            textSize = 100f
        }
        val b = android.graphics.Rect()
        paint.getTextBounds(text, 0, text.length, b)
        if (b.height() > 0) paint.textSize = 100f * 78f / b.height() // nét số cao 78/96 chiều cao ảnh
        paint.getTextBounds(text, 0, text.length, b)
        val bmp = Bitmap.createBitmap(b.width() + 6, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawText(text, 3f - b.left, (h - b.height()) / 2f - b.top, paint)
        return bmp
    }

    /** Nền chip âm lịch: viên thuốc đặc màu chủ đề vẽ sẵn bằng Bitmap (nhuộm drawable bằng setColorFilter không chắc hiện trên mọi launcher). */
    private fun chipFill(accent: Int): Bitmap {
        val w = 240
        val h = 136 // cùng tỉ lệ với chip 2 hàng để bo góc không bị méo khi kéo giãn
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawRoundRect(
            RectF(0f, 0f, w.toFloat(), h.toFloat()), 56f, 56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0xEB) }
        )
        return bmp
    }

    /** Gán icon thời tiết hệ thống (ic_w_*) nhuộm màu; emoji lạ (sương mù, tuyết, đêm...) dùng icon mây. */
    private fun bindIcon(views: RemoteViews, imgId: Int, emoji: String, tint: Int) {
        val kind = WeatherRenderer.kindOf(emoji)
        val res = if (kind != null) WeatherRenderer.drawableOf(kind) else R.drawable.ic_w_cloud
        views.setImageViewResource(imgId, res)
        views.setInt(imgId, "setColorFilter", tint)
    }

    /** Nhiệt độ cao từ "dd/MM|icon|27°". Thiếu hoặc "--°" thì trả về null. */
    private fun forecastHigh(saved: List<String>, i: Int): String? {
        val hi = saved.getOrNull(i)?.split("|")?.getOrNull(2)?.trim().orEmpty()
        return hi.takeIf { it.isNotEmpty() && !it.contains("--") }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getWidgetAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.TRONG_DONG2, R.drawable.bg_w_vietnam2_card)

        // Chữ Sáng / Tối: chỉ tối khi người dùng đã bật công tắc và đang Trong suốt (đặt rõ cả hai chiều vì launcher giữ view cũ)
        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.TRONG_DONG2)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.TRONG_DONG2) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.TRONG_DONG2)
        val primary = if (dark) DARK_PRIMARY else CREAM
        val secondary = if (dark) DARK_SECONDARY else CREAM_SOFT

        // Dải răng cưa trên / dưới: màu chủ đề
        for (id in intArrayOf(R.id.w_td2_zig_top, R.id.w_td2_zig_bot)) {
            views.setInt(id, "setColorFilter", accent)
            views.setInt(id, "setImageAlpha", 210)
        }

        // Bản đồ + chip địa danh (cách hiển thị y hệt Trống đồng: VietnamMap vẽ nhãn kính theo shortenPlace(d.location))
        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)
        val map = VietnamMap.render(
            context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark, MAP_LABEL_SCALE
        )
        views.setImageViewBitmap(R.id.w_td2_map, map)
        attachMapClick(context, views, R.id.w_td2_map, lat, lon, 7015)

        // Đồng hồ: mặt trống (Bitmap) + kim AnalogClock sáng / tối + chấm tâm
        views.setImageViewBitmap(R.id.w_td2_dial, dial(context, accent, dark))
        views.setViewVisibility(R.id.w_td2_hands, if (dark) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.w_td2_hands_dark, if (dark) View.VISIBLE else View.GONE)
        views.setImageViewBitmap(R.id.w_td2_cap, centerCap(accent, dark))

        // Ngày: "10"  T5 / Th12
        views.setImageViewBitmap(R.id.w_td2_day, dayBitmap(d.dayOfMonth, primary))
        views.setTextViewText(R.id.w_td2_wd, d.week.firstOrNull()?.label ?: "")
        views.setTextColor(R.id.w_td2_wd, secondary)
        views.setTextViewText(R.id.w_td2_mon, "Th${d.monthNum}")
        views.setTextColor(R.id.w_td2_mon, secondary)

        // Chip âm lịch "1/11 âm": nền đặc theo màu chủ đề, chữ tự chọn sáng / tối cho dễ đọc
        views.setImageViewBitmap(R.id.w_td2_chip_tint, chipFill(accent))
        val onChip = onAccent(accent)
        views.setTextViewText(R.id.w_lunar_line, "Âm: ${d.lunarDay}/${d.lunarMonth}")
        views.setTextColor(R.id.w_lunar_line, onChip)
        views.setTextViewText(R.id.w_td2_canchi, d.lunarYear)
        views.setTextColor(R.id.w_td2_canchi, onChip)
        views.setViewVisibility(R.id.w_td2_canchi, if (d.lunarYear.isBlank()) View.GONE else View.VISIBLE)

        // Dự báo 3 ngày: hôm nay + 2 ngày tới. Chỉ icon (màu chủ đề) và nhiệt độ cao
        views.setInt(R.id.w_td2_div1, "setBackgroundColor", if (dark) 0x33000000 else 0x26FFFFFF)
        views.setInt(R.id.w_td2_div2, "setBackgroundColor", if (dark) 0x33000000 else 0x26FFFFFF)
        val saved = try { AppPrefs.getNextSevenDaysForecast(context) } catch (_: Exception) { emptyList() }
        for (i in 0..2) {
            val day = d.week.getOrNull(i)
            views.setTextViewText(labelIds[i], day?.label ?: "")
            views.setTextColor(labelIds[i], secondary)
            bindIcon(views, iconIds[i], day?.icon ?: d.emoji, accent)
            // Hôm nay lấy cao nhất trong ngày (thiếu thì dùng nhiệt độ hiện tại); ngày kế tiếp lấy từ dự báo đã lưu
            val temp = if (i == 0) {
                d.maxTemp.takeIf { it.isNotBlank() && !it.contains("--") } ?: d.temp
            } else {
                forecastHigh(saved, i - 1) ?: "--°"
            }
            views.setTextViewText(tempIds[i], temp)
            views.setTextColor(tempIds[i], primary)
        }
    }
}

class TrongDong2Widget : StyleWidgetProvider(WidgetStyle.TRONG_DONG2)
