package com.mrwind.vn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
// Kiểu "Lịch tháng 2" (khung 4x2):
//   - Bên trái: tờ lịch xé (dải THÁNG đỏ, thứ, số ngày lớn, chip âm lịch loang màu chủ đề, năm can chi).
//     Tờ lịch luôn là HÔM NAY.
//   - Bên phải: chip lịch tháng. Mỗi ô có ngày dương (trên) + ngày âm (dưới); mùng 1 hiện "1/tháng" và rằm màu vàng.
//     Hai nút ‹ › trên đầu để đổi tháng; chạm vào tiêu đề "Tháng .. năm" để quay về tháng hiện tại.
//     Ngày hôm nay khoanh tròn màu chủ đề, chữ trắng. Chủ nhật: số màu đỏ đậm (nếu hôm nay là CN thì vẫn chữ trắng).
//   - Nền thẻ / tờ lịch / chip lịch tháng dùng lại drawable mẫu có sẵn (bg_w_calpage2_*), chip âm dùng bg_w_mrwind_chip*.
// Nền / Trong suốt: chỉ đổi nền thẻ ngoài; tờ lịch và chip lịch tháng vẫn giữ.
// Tháng đang xem lưu ở MonthCal2Nav; sang ngày mới thì tự quay về tháng hiện tại.
// =====================================================================================
object MonthCalendar2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_monthcal2

    const val ACTION_PREV = "com.mrwind.vn.ACTION_MC2_PREV"
    const val ACTION_NEXT = "com.mrwind.vn.ACTION_MC2_NEXT"
    const val ACTION_TODAY = "com.mrwind.vn.ACTION_MC2_TODAY"

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    // Màu chữ (giống bảng màu chung của các widget kiểu cố định)
    private const val LIGHT_PRIMARY = 0xFFF6F0E2.toInt()
    private const val LIGHT_SECONDARY = 0xFFB8B0A0.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()

    /** Đỏ đậm cho Chủ nhật (chữ sáng / chữ tối). */
    private const val SUNDAY_RED_LIGHT = 0xFFF03A3A.toInt()
    private const val SUNDAY_RED_DARK = 0xFFC62828.toInt()

    /** Vàng cho mùng 1, rằm và ngày âm trên chip. */
    private const val GOLD = 0xFFF5C451.toInt()
    private const val GOLD_DARK = 0xFFB7791F.toInt()

    // 42 ô (6 hàng x 7 cột, đọc trái sang phải, trên xuống) và 42 vòng tròn "hôm nay" tương ứng
    private val cellIds = listOf(
        R.id.w_m2_c0, R.id.w_m2_c1, R.id.w_m2_c2, R.id.w_m2_c3, R.id.w_m2_c4, R.id.w_m2_c5, R.id.w_m2_c6,
        R.id.w_m2_c7, R.id.w_m2_c8, R.id.w_m2_c9, R.id.w_m2_c10, R.id.w_m2_c11, R.id.w_m2_c12, R.id.w_m2_c13,
        R.id.w_m2_c14, R.id.w_m2_c15, R.id.w_m2_c16, R.id.w_m2_c17, R.id.w_m2_c18, R.id.w_m2_c19, R.id.w_m2_c20,
        R.id.w_m2_c21, R.id.w_m2_c22, R.id.w_m2_c23, R.id.w_m2_c24, R.id.w_m2_c25, R.id.w_m2_c26, R.id.w_m2_c27,
        R.id.w_m2_c28, R.id.w_m2_c29, R.id.w_m2_c30, R.id.w_m2_c31, R.id.w_m2_c32, R.id.w_m2_c33, R.id.w_m2_c34,
        R.id.w_m2_c35, R.id.w_m2_c36, R.id.w_m2_c37, R.id.w_m2_c38, R.id.w_m2_c39, R.id.w_m2_c40, R.id.w_m2_c41
    )
    private val todayIds = listOf(
        R.id.w_m2_t0, R.id.w_m2_t1, R.id.w_m2_t2, R.id.w_m2_t3, R.id.w_m2_t4, R.id.w_m2_t5, R.id.w_m2_t6,
        R.id.w_m2_t7, R.id.w_m2_t8, R.id.w_m2_t9, R.id.w_m2_t10, R.id.w_m2_t11, R.id.w_m2_t12, R.id.w_m2_t13,
        R.id.w_m2_t14, R.id.w_m2_t15, R.id.w_m2_t16, R.id.w_m2_t17, R.id.w_m2_t18, R.id.w_m2_t19, R.id.w_m2_t20,
        R.id.w_m2_t21, R.id.w_m2_t22, R.id.w_m2_t23, R.id.w_m2_t24, R.id.w_m2_t25, R.id.w_m2_t26, R.id.w_m2_t27,
        R.id.w_m2_t28, R.id.w_m2_t29, R.id.w_m2_t30, R.id.w_m2_t31, R.id.w_m2_t32, R.id.w_m2_t33, R.id.w_m2_t34,
        R.id.w_m2_t35, R.id.w_m2_t36, R.id.w_m2_t37, R.id.w_m2_t38, R.id.w_m2_t39, R.id.w_m2_t40, R.id.w_m2_t41
    )
    private val weekdayIds = listOf(
        R.id.w_m2_wd0, R.id.w_m2_wd1, R.id.w_m2_wd2, R.id.w_m2_wd3, R.id.w_m2_wd4, R.id.w_m2_wd5, R.id.w_m2_wd6
    )
    private val rowIds = listOf(
        R.id.w_m2_row0, R.id.w_m2_row1, R.id.w_m2_row2, R.id.w_m2_row3, R.id.w_m2_row4, R.id.w_m2_row5
    )

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getAccentColor(context)
        val style = WidgetStyle.MONTH_CAL2
        applyWidgetBackground(context, views, style, R.drawable.bg_w_calpage2_card)

        // Loang màu chủ đề trên tờ lịch, chip lịch tháng và chip âm lịch (nền thẻ không loang)
        views.setInt(R.id.w_m2_sheet_tint, "setColorFilter", accent)
        views.setInt(R.id.w_m2_grid_tint, "setColorFilter", accent)
        views.setInt(R.id.w_m2_chip_tint, "setColorFilter", accent)

        // Chữ Sáng / Tối: cùng quy tắc applyTextTone (chỉ chữ tối khi đã đụng công tắc + đang Trong suốt)
        val transparent = WidgetBgPrefs.isTransparent(context, style)
        val dark = WidgetBgPrefs.isToneTouched(context, style) && transparent && WidgetBgPrefs.isDarkText(context, style)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY
        val red = if (dark) SUNDAY_RED_DARK else SUNDAY_RED_LIGHT
        val gold = if (dark) GOLD_DARK else GOLD
        // Chữ phụ của chip lịch tháng (năm, hàng thứ, ngày âm): chữ sáng dùng màu chính hơi trong để đọc được trên
        // hình nền sáng (màu xám be cũ bị chìm); chữ tối giữ nguyên.
        val soft = if (dark) secondary else (LIGHT_PRIMARY and 0x00FFFFFF) or 0xD9000000.toInt()

        // ---------- Tờ lịch xé (luôn là hôm nay) ----------
        views.setTextViewText(R.id.w_m2_month, "THÁNG ${d.monthNum}")
        views.setTextViewText(R.id.w_m2_weekday, d.weekdayFull.uppercase())
        views.setTextColor(R.id.w_m2_weekday, primary)
        views.setTextViewText(R.id.w_m2_day, d.dayOfMonth)
        views.setTextColor(R.id.w_m2_day, if (dark) DARK_PRIMARY else Color.WHITE)
        views.setTextViewText(R.id.w_m2_lunar, "${d.lunarDay}/${d.lunarMonth}")
        views.setTextColor(R.id.w_m2_lunar, gold)
        views.setTextColor(R.id.w_m2_lunar_label, primary)
        views.setTextViewText(R.id.w_m2_lunar_year, if (d.lunarYear.isBlank()) "" else "Năm ${d.lunarYear}")
        views.setTextColor(R.id.w_m2_lunar_year, primary)

        // ---------- Chip lịch tháng ----------
        val now = trueCalendar(VN_TZ)
        val todayY = now.get(Calendar.YEAR)
        val todayM = now.get(Calendar.MONTH)
        val todayD = now.get(Calendar.DAY_OF_MONTH)
        val todayYm = todayY * 12 + todayM
        val shownYm = MonthCal2Nav.shownYm(context, todayYm, todayY * 10000 + (todayM + 1) * 100 + todayD)
        val year = shownYm / 12
        val month0 = shownYm % 12
        val isCurrentMonth = shownYm == todayYm

        // Tiêu đề: đang xem tháng khác thì tô màu chủ đề để biết "chạm để về tháng này"
        views.setTextViewText(R.id.w_m2_title, "Tháng ${month0 + 1}")
        views.setTextColor(R.id.w_m2_title, if (isCurrentMonth) primary else accent)
        views.setTextViewText(R.id.w_m2_year, year.toString())
        views.setTextColor(R.id.w_m2_year, soft)

        // Nút đổi tháng nhuộm theo màu chữ
        views.setInt(R.id.w_m2_prev, "setColorFilter", primary)
        views.setInt(R.id.w_m2_next, "setColorFilter", primary)
        views.setInt(R.id.w_m2_nav_div, "setBackgroundColor", (primary and 0x00FFFFFF) or 0x40000000)

        for (i in 0..6) views.setTextColor(weekdayIds[i], if (i == 6) red else soft)

        val first = Calendar.getInstance(VN_TZ).apply {
            clear()
            set(year, month0, 1)
        }
        val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // T2 = 0 ... CN = 6
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        val weeks = (offset + daysInMonth + 6) / 7
        for (r in 0..5) views.setViewVisibility(rowIds[r], if (r < weeks) View.VISIBLE else View.GONE)

        val todayCircle = todayCircle(accent)
        val cell = first.clone() as Calendar
        cell.add(Calendar.DAY_OF_MONTH, -offset)

        // Đặt rõ cả hai chiều cho mọi ô (launcher giữ view cũ khi cập nhật)
        for (i in 0 until 42) {
            val row = i / 7
            if (row >= weeks) {
                views.setTextViewText(cellIds[i], "")
                views.setViewVisibility(todayIds[i], View.GONE)
                cell.add(Calendar.DAY_OF_MONTH, 1)
                continue
            }
            val dd = cell.get(Calendar.DAY_OF_MONTH)
            val mm = cell.get(Calendar.MONTH)
            val yy = cell.get(Calendar.YEAR)
            val inMonth = mm == month0 && yy == year
            val isToday = yy == todayY && mm == todayM && dd == todayD
            val isSunday = i % 7 == 6

            val lunar = try { LunarCalendar.convertSolarToLunar(dd, mm + 1, yy) } catch (_: Exception) { null }
            val special = lunar != null && (lunar.day == 1 || lunar.day == 15)
            val lunarText = when {
                lunar == null -> ""
                lunar.day == 1 -> "1/${lunar.month}"
                else -> lunar.day.toString()
            }

            val solarColor = when {
                isToday -> Color.WHITE
                !inMonth -> dim(if (isSunday) red else primary)
                isSunday -> red
                else -> primary
            }
            val lunarColor = when {
                isToday -> Color.WHITE
                !inMonth -> dim(primary)
                special -> gold
                isSunday -> (red and 0x00FFFFFF) or 0xE6000000.toInt()
                else -> soft
            }

            views.setTextViewText(cellIds[i], cellText(dd.toString(), lunarText, solarColor, lunarColor, isToday || (special && inMonth)))

            if (isToday) {
                views.setImageViewBitmap(todayIds[i], todayCircle)
                views.setViewVisibility(todayIds[i], View.VISIBLE)
            } else {
                views.setViewVisibility(todayIds[i], View.GONE)
            }
            cell.add(Calendar.DAY_OF_MONTH, 1)
        }

        attachNavClicks(context, views)
    }

    /** Ô 2 dòng: số dương đậm + số âm nhỏ hơn. Dùng span parcelable nên chạy được trong RemoteViews. */
    private fun cellText(solar: String, lunar: String, solarColor: Int, lunarColor: Int, lunarBold: Boolean): CharSequence {
        if (lunar.isEmpty()) {
            return SpannableString(solar).apply {
                setSpan(ForegroundColorSpan(solarColor), 0, solar.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), 0, solar.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val text = "$solar\n$lunar"
        val ls = solar.length + 1
        return SpannableString(text).apply {
            setSpan(ForegroundColorSpan(solarColor), 0, solar.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(StyleSpan(Typeface.BOLD), 0, solar.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(lunarColor), ls, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(RelativeSizeSpan(0.66f), ls, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (lunarBold) setSpan(StyleSpan(Typeface.BOLD), ls, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /** Làm mờ ngày ngoài tháng (giữ sắc, hạ alpha). */
    private fun dim(c: Int): Int = (c and 0x00FFFFFF) or 0x66000000

    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )

    /**
     * Vòng tròn "hôm nay" màu chủ đề vẽ sẵn thành ảnh, bản NHẠT: thân màu chủ đề hơi trong (alpha ~62%), đậm dần
     * xuống dưới (không pha trắng ở trên nữa để số trắng + ngày âm bên trong vẫn đọc được), quầng sáng rất mỏng,
     * viền trắng mảnh, bóng tỏa nhẹ. ImageView fitCenter nên luôn tròn dù ô là hình chữ nhật.
     * Đậm / nhạt hơn: sửa BODY_ALPHA (0..255).
     */
    private const val BODY_ALPHA = 158

    private fun todayCircle(accent: Int): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = size * 0.40f

        fun withAlpha(col: Int, a: Int) = (col and 0x00FFFFFF) or (a shl 24)

        // Bóng tỏa màu chủ đề, nhẹ
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accent, 0x40)
            setShadowLayer(size * 0.05f, 0f, size * 0.015f, withAlpha(accent, 0x4D))
        }
        c.drawCircle(cx, cy, r, glow)

        // Thân: màu chủ đề hơi trong, đậm dần xuống dưới
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, cy - r, 0f, cy + r,
                withAlpha(accent, BODY_ALPHA), withAlpha(mix(accent, Color.BLACK, 0.22f), BODY_ALPHA),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r, body)

        // Quầng sáng mỏng ở mép trên
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, cy - r, 0f, cy - r * 0.35f,
                0x26FFFFFF, 0x00FFFFFF,
                Shader.TileMode.CLAMP
            )
        }
        c.drawOval(RectF(cx - r * 0.7f, cy - r * 0.95f, cx + r * 0.7f, cy - r * 0.2f), shine)

        // Viền trắng mảnh
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = 0x59FFFFFF
        }
        c.drawCircle(cx, cy, r - 0.8f, rim)
        return bmp
    }

    /** Nút ‹ › đổi tháng, chạm tiêu đề = về tháng hiện tại. Gửi thẳng cho MonthCalendar2Widget. */
    private fun attachNavClicks(context: Context, views: RemoteViews) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun pending(action: String, code: Int): PendingIntent {
            val intent = Intent(context, MonthCalendar2Widget::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(context, code, intent, flags)
        }
        views.setOnClickPendingIntent(R.id.w_m2_prev, pending(ACTION_PREV, 7311))
        views.setOnClickPendingIntent(R.id.w_m2_next, pending(ACTION_NEXT, 7312))
        views.setOnClickPendingIntent(R.id.w_m2_title_box, pending(ACTION_TODAY, 7313))
    }

    /** Gọi từ MonthCalendar2Widget.onReceive: đổi tháng rồi vẽ lại mọi widget Lịch tháng 2. */
    fun handleNav(context: Context, action: String?) {
        val now = trueCalendar(VN_TZ)
        val todayYm = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)
        val todayKey = now.get(Calendar.YEAR) * 10000 + (now.get(Calendar.MONTH) + 1) * 100 + now.get(Calendar.DAY_OF_MONTH)
        when (action) {
            ACTION_PREV -> MonthCal2Nav.shift(context, todayYm, todayKey, -1)
            ACTION_NEXT -> MonthCal2Nav.shift(context, todayYm, todayKey, 1)
            ACTION_TODAY -> MonthCal2Nav.reset(context)
            else -> return
        }
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, MonthCalendar2Widget::class.java))
        if (ids.isNotEmpty()) manager.updateAppWidget(ids, build(context))
    }
}

/**
 * Tháng đang xem của widget Lịch tháng 2 (lưu riêng, không cần sửa AppPrefs.kt).
 * Lưu dạng năm*12+tháng(0-11) kèm ngày đặt; sang ngày khác thì tự quay về tháng hiện tại.
 */
object MonthCal2Nav {
    private const val PREFS = "widget_mc2_nav"
    private const val KEY_YM = "ym"
    private const val KEY_DAY = "set_day"

    fun shownYm(context: Context, todayYm: Int, todayKey: Int): Int {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.getInt(KEY_DAY, -1) != todayKey) return todayYm
        return p.getInt(KEY_YM, todayYm)
    }

    fun shift(context: Context, todayYm: Int, todayKey: Int, delta: Int) {
        val next = shownYm(context, todayYm, todayKey) + delta
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_YM, next)
            .putInt(KEY_DAY, todayKey)
            .apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
