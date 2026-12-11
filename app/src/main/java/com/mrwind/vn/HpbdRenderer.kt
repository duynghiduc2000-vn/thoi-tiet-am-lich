package com.mrwind.vn

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// =====================================================================================
// Kiểu "HPBD" (khung 4x2, trước là 4x3): nền kính, hai chip Dương lịch / Âm lịch phủ kính.
//   - Tiêu đề: đúng ngày sinh nhật (Thông tin cá nhân) = "Happy Birthday" + "Chúc [tên] tuổi mới rực rỡ".
//     Ngày thường = câu trong DailyQuote (mỗi ngày một câu), tự xuống 2 dòng nếu dài, không cắt "...".
//   - Giờ serif đậm, mọi chữ còn lại đậm. Nhiệt độ + giá trị Âm lịch theo màu chủ đề. Icon thời tiết = emoji của máy.
//   - Địa điểm chỉ lấy phần trước dấu phẩy đầu tiên.
//   - "Còn X ngày nữa là sinh nhật": chỉ hiện khi còn 1..30 ngày, xa hơn thì bỏ trống.
//   - Ngày sinh nhật: hiện hoa giấy / ruy băng + bánh kem mờ ở giữa, nến là số tuổi (năm nay - năm sinh).
//     Chưa có năm sinh hợp lệ thì cắm 1 cây nến thường.
// =====================================================================================
object HpbdRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_hpbd

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    /** Hiện đếm ngược khi sinh nhật còn cách không quá số ngày này. */
    private const val COUNTDOWN_DAYS = 30

    private const val TEXT_LIGHT_PRIMARY = 0xFFFBF3EE.toInt()
    private const val TEXT_LIGHT_SECONDARY = 0xFFD9D2C4.toInt()
    private const val TEXT_DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val TEXT_DARK_SECONDARY = 0xFF4B4A52.toInt()

    private fun weekdayShort(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "T2"
        Calendar.TUESDAY -> "T3"
        Calendar.WEDNESDAY -> "T4"
        Calendar.THURSDAY -> "T5"
        Calendar.FRIDAY -> "T6"
        Calendar.SATURDAY -> "T7"
        else -> "CN"
    }

    private fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

    /** Số ngày từ hôm nay đến sinh nhật kế tiếp (0 = hôm nay). Sinh 29/2 năm không nhuận thì tính vào 28/2. */
    private fun daysUntilBirthday(info: PersonalInfo, today: Calendar): Int {
        val y = today.get(Calendar.YEAR)
        fun target(year: Int): Calendar {
            val d = if (info.day == 29 && info.month == 2 && !isLeap(year)) 28 else info.day
            return Calendar.getInstance(VN_TZ).apply {
                clear()
                set(year, info.month - 1, d, 12, 0, 0)
            }
        }
        val now = Calendar.getInstance(VN_TZ).apply {
            clear()
            set(y, today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
        }
        var t = target(y)
        if (t.before(now)) t = target(y + 1)
        return Math.round((t.timeInMillis - now.timeInMillis) / 86_400_000.0).toInt()
    }

    // ---------- Bánh kem sinh nhật (vẽ bằng Canvas, ImageView trong layout làm mờ bằng alpha) ----------

    private fun mixColor(a: Int, b: Int, t: Float): Int = android.graphics.Color.rgb(
        (android.graphics.Color.red(a) + (android.graphics.Color.red(b) - android.graphics.Color.red(a)) * t).toInt(),
        (android.graphics.Color.green(a) + (android.graphics.Color.green(b) - android.graphics.Color.green(a)) * t).toInt(),
        (android.graphics.Color.blue(a) + (android.graphics.Color.blue(b) - android.graphics.Color.blue(a)) * t).toInt()
    )

    /** Một tầng bánh: thân kem vàng nhạt + lớp kem hồng chảy giọt ở mép trên + vài hạt cốm. */
    private fun drawTier(c: android.graphics.Canvas, r: android.graphics.RectF, seed: Int) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(
            0f, r.top, 0f, r.bottom, 0xFFFFEBD6.toInt(), 0xFFF2C29E.toInt(), android.graphics.Shader.TileMode.CLAMP
        )
        c.drawRoundRect(r, 16f, 16f, p)
        p.shader = null

        // Kem hồng: dải trên + giọt chảy dài ngắn khác nhau
        p.color = 0xFFF48FB1.toInt()
        val band = 20f
        c.drawRoundRect(android.graphics.RectF(r.left, r.top, r.right, r.top + band), 14f, 14f, p)
        val drops = 7
        val step = r.width() / drops
        for (i in 0 until drops) {
            val cx = r.left + step * (i + 0.5f)
            val len = 10f + ((i * 7 + seed) % 4) * 7f
            c.drawRect(cx - 8f, r.top + band - 4f, cx + 8f, r.top + band + len, p)
            c.drawCircle(cx, r.top + band + len, 8f, p)
        }

        // Hạt cốm
        val colors = intArrayOf(0xFF81D4FA.toInt(), 0xFFFFF59D.toInt(), 0xFFA5D6A7.toInt(), 0xFFFFFFFF.toInt())
        for (i in 0 until 9) {
            p.color = colors[(i + seed) % colors.size]
            val x = r.left + 18f + ((i * 53 + seed * 17) % (r.width() - 36f).toInt())
            val y = r.top + band + 30f + ((i * 29 + seed * 11) % (r.height() - band - 40f).coerceAtLeast(1f).toInt())
            if (y < r.bottom - 8f) c.drawCircle(x, y, 4f, p)
        }
    }

    /** Ngọn lửa hình giọt nước (cam ngoài, vàng trong) đặt trên đầu bấc tại (cx, baseY). */
    private fun drawFlame(c: android.graphics.Canvas, cx: Float, baseY: Float) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF5D4037.toInt()
        p.strokeWidth = 3f
        c.drawLine(cx, baseY, cx, baseY - 9f, p)
        fun drop(h: Float, w: Float, color: Int) {
            val top = baseY - 9f - h
            val path = android.graphics.Path().apply {
                moveTo(cx, top)
                quadTo(cx + w, top + h * 0.6f, cx, baseY - 7f)
                quadTo(cx - w, top + h * 0.6f, cx, top)
                close()
            }
            p.color = color
            c.drawPath(path, p)
        }
        drop(28f, 13f, 0xFFFF9800.toInt())
        drop(17f, 7f, 0xFFFFEB3B.toInt())
    }

    /**
     * Bánh kem 2 tầng trên đĩa, nến là số tuổi ([age], vd "27" = 2 cây nến số 2 và 7) màu chủ đề, mỗi số có bấc + lửa.
     * [age] null (chưa có năm sinh) thì cắm 1 cây nến sọc thường.
     */
    private fun cakeBitmap(age: Int?, accent: Int): android.graphics.Bitmap {
        val w = 420
        val h = 320
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

        // Đĩa
        p.color = 0xE6FFFFFF.toInt()
        c.drawOval(android.graphics.RectF(36f, 280f, 384f, 312f), p)

        // Hai tầng bánh
        drawTier(c, android.graphics.RectF(70f, 196f, 350f, 292f), 1)
        drawTier(c, android.graphics.RectF(112f, 128f, 308f, 200f), 3)

        val baseY = 132f // mặt trên tầng bánh trên: nến đứng ở đây
        if (age == null) {
            // Nến sọc thường
            val r = android.graphics.RectF(200f, 62f, 220f, baseY)
            p.color = accent
            c.drawRoundRect(r, 5f, 5f, p)
            p.color = 0x99FFFFFF.toInt()
            var y = r.top + 6f
            while (y < r.bottom) {
                c.drawRect(r.left, y, r.right, y + 6f, p)
                y += 16f
            }
            drawFlame(c, r.centerX(), r.top)
            return bmp
        }

        // Nến số
        val text = age.toString()
        val size = when (text.length) {
            1 -> 118f
            2 -> 108f
            else -> 88f
        }
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
            textSize = size
        }
        val gap = 6f
        val widths = text.map { fill.measureText(it.toString()) }
        var x = w / 2f - (widths.sum() + gap * (text.length - 1)) / 2f
        val bounds = android.graphics.Rect()
        for ((i, ch) in text.withIndex()) {
            val s = ch.toString()
            fill.getTextBounds(s, 0, 1, bounds)
            val top = baseY - bounds.height()
            fill.style = android.graphics.Paint.Style.FILL
            fill.shader = android.graphics.LinearGradient(
                0f, top, 0f, baseY,
                mixColor(accent, android.graphics.Color.WHITE, 0.35f), accent,
                android.graphics.Shader.TileMode.CLAMP
            )
            c.drawText(s, x, baseY, fill)
            fill.shader = null
            fill.style = android.graphics.Paint.Style.STROKE
            fill.strokeWidth = 3f
            fill.color = 0xCCFFFFFF.toInt()
            c.drawText(s, x, baseY, fill)
            drawFlame(c, x + bounds.left + bounds.width() / 2f, top)
            x += widths[i] + gap
        }
        return bmp
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        applyWidgetBackground(context, views, WidgetStyle.HPBD, R.drawable.bg_w_glass_soft)

        // Màu chữ: chỉ dùng chữ tối khi người dùng đã bật "Chữ tối" lúc Trong suốt (giống các kiểu khác)
        val darkText = WidgetBgPrefs.isToneTouched(context, WidgetStyle.HPBD) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.HPBD) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.HPBD)
        val primary = if (darkText) TEXT_DARK_PRIMARY else TEXT_LIGHT_PRIMARY
        val secondary = if (darkText) TEXT_DARK_SECONDARY else TEXT_LIGHT_SECONDARY

        val cal = trueCalendar(VN_TZ)
        val info = try { PersonalInfoStore.load(context) } catch (_: Exception) { null }
        val isBirthday = info != null && (try { PersonalInfoHelper.isBirthdayToday(info) } catch (_: Exception) { false })

        // ---- Tiêu đề: sinh nhật hoặc câu Daily Quote. Đặt rõ cả hai chiều vì launcher giữ view cũ khi cập nhật. ----
        if (isBirthday && info != null) {
            views.setViewVisibility(R.id.w_hp_title, View.VISIBLE)
            views.setTextViewText(R.id.w_hp_title, "Happy Birthday")
            views.setViewVisibility(R.id.w_hp_quote, View.GONE)
            views.setTextViewText(R.id.w_hp_quote, "")
            views.setViewVisibility(R.id.w_hp_sub, View.VISIBLE)
            val name = info.firstName.trim()
            views.setTextViewText(
                R.id.w_hp_sub,
                if (name.isEmpty()) "Chúc bạn tuổi mới rực rỡ" else "Chúc $name tuổi mới rực rỡ"
            )
            views.setViewVisibility(R.id.w_hp_confetti, View.VISIBLE)
            val age = (cal.get(Calendar.YEAR) - info.year).takeIf { info.year > 0 && it in 1..130 }
            try {
                views.setImageViewBitmap(R.id.w_hp_cake, cakeBitmap(age, accent))
            } catch (_: Exception) {
            }
        } else {
            views.setViewVisibility(R.id.w_hp_title, View.GONE)
            views.setTextViewText(R.id.w_hp_title, "")
            views.setViewVisibility(R.id.w_hp_quote, View.VISIBLE)
            views.setTextViewText(R.id.w_hp_quote, DailyQuote.today())
            views.setViewVisibility(R.id.w_hp_sub, View.GONE)
            views.setTextViewText(R.id.w_hp_sub, "")
            views.setViewVisibility(R.id.w_hp_confetti, View.GONE)
        }
        views.setTextColor(R.id.w_hp_title, primary)
        views.setTextColor(R.id.w_hp_quote, primary)
        views.setTextColor(R.id.w_hp_sub, secondary)

        // ---- Giờ (serif đậm đặt trong layout) ----
        views.setTextColor(R.id.w_clock_hour, primary)

        // ---- Thời tiết: icon emoji của máy, nhiệt độ màu chủ đề ----
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, d.temp.trim().let { if (it.endsWith("°")) it + "C" else it })
        views.setTextColor(R.id.w_temp, accent)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, secondary)

        // ---- Chip Dương lịch / Âm lịch ----
        val solar = String.format(
            Locale.US, "%s, %02d/%02d/%04d",
            weekdayShort(cal), cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR)
        )
        views.setTextViewText(R.id.w_solar, solar)
        views.setTextColor(R.id.w_solar, primary)
        views.setTextColor(R.id.w_hp_solar_label, secondary)

        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth}$lunarYear")
        views.setTextColor(R.id.w_lunar_line, accent)
        views.setTextColor(R.id.w_hp_lunar_label, accent)

        // ---- Địa điểm: chỉ phần trước dấu phẩy đầu tiên ----
        views.setTextViewText(R.id.w_loc, d.location.substringBefore(",").trim().ifEmpty { "Chưa có vị trí" })
        views.setTextColor(R.id.w_loc, secondary)
        views.setInt(R.id.w_hp_pin, "setColorFilter", secondary)

        // ---- Đếm ngược: chỉ khi còn 1..30 ngày, ngoài ra bỏ trống (GONE để địa điểm rộng hết cỡ) ----
        val daysLeft = if (info != null && !isBirthday) {
            try { daysUntilBirthday(info, cal) } catch (_: Exception) { -1 }
        } else -1
        if (daysLeft in 1..COUNTDOWN_DAYS) {
            views.setTextViewText(R.id.w_hp_countdown, "Còn $daysLeft ngày nữa là sinh nhật")
            views.setTextColor(R.id.w_hp_countdown, secondary)
            views.setViewVisibility(R.id.w_hp_countdown, View.VISIBLE)
        } else {
            views.setTextViewText(R.id.w_hp_countdown, "")
            views.setViewVisibility(R.id.w_hp_countdown, View.GONE)
        }
    }
}
