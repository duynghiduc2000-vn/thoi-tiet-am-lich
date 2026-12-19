package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================================
// Kiểu "Neon" (khung 4x2): thành phố neon về đêm.
//  - Nền = ảnh thành phố do NeonScene vẽ bằng Canvas: bầu trời đổi theo GIỜ THẬT (đêm, rạng đông, trưa nắng,
//    chiều, hoàng hôn) và THỜI TIẾT THẬT (mây, mưa, dông, sương mù, tuyết); mặt trăng đúng pha theo ngày âm.
//  - Ban đêm: thành phố đen với vài ánh đèn cửa sổ (hồng / xanh ngọc), giờ phát sáng neon hồng.
//    Ban ngày: thành phố bình thường (có lưới cửa sổ), giờ chuyển sang CHỮ NỔI KHỐI cho dễ đọc trên nền trời sáng.
//  - Chip dài ở dưới (ngày dương | ngày âm | thời tiết) phủ liquid glass (bg_w_neon_chip).
//  - KHÔNG có Nền / Trong suốt và KHÔNG có công tắc Chữ tối: kiểu này tự đổi màu chữ theo giờ.
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================

/**
 * Widget kiểu "Neon": ngoài việc cập nhật như các kiểu khác, còn tự làm mới cảnh mỗi ~10 phút
 * (trời đổi theo giờ nên cần vẽ lại thường hơn mức 30 phút của updatePeriodMillis).
 * Dùng báo thức KHÔNG chính xác (không cần thêm quyền, không tốn pin); hết widget thì tự hủy báo thức.
 */
class NeonWidget : StyleWidgetProvider(WidgetStyle.NEON) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_NEON_TICK"
        private const val TICK_MS = 10 * 60 * 1000L

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, NeonWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7110, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.set(AlarmManager.RTC, System.currentTimeMillis() + TICK_MS, tickIntent(context))
            } catch (_: Exception) {
            }
        }

        private fun cancelTick(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.cancel(tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelTick(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        scheduleNext(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NeonWidget::class.java))
            if (ids.isEmpty()) {
                cancelTick(context)
            } else {
                onUpdate(context, manager, ids) // vẽ lại + hẹn lần kế tiếp
            }
        } else {
            super.onReceive(context, intent)
        }
    }
}

object NeonRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_neon

    // Icon thời tiết xanh ngọc (neon). Vị trí lấy màu chủ đề của app; tiết khí trắng trong chip kính loang màu chủ đề.
    private const val CYAN = 0xFF5CE6FF.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val STORM_YELLOW = 0xFFF4C95D.toInt()

    // Giờ: đêm = lớp phát sáng + mặt chữ; ngày = hai lớp "thành" chữ + mặt chữ (tạo khối). Phải đặt rõ CẢ HAI chiều hiện/ẩn.
    private val NIGHT_TIME_IDS = listOf(
        R.id.w_neon_t_glow,
        R.id.w_neon_t_h1, R.id.w_neon_t_h2, R.id.w_neon_t_h3, R.id.w_neon_t_h4, R.id.w_neon_t_h5, R.id.w_neon_t_h6,
        R.id.w_neon_t_h7, R.id.w_neon_t_h8, R.id.w_neon_t_h9, R.id.w_neon_t_h10, R.id.w_neon_t_h11, R.id.w_neon_t_h12,
        R.id.w_neon_t_night
    )
    private val DAY_TIME_IDS = listOf(R.id.w_neon_t_ex2, R.id.w_neon_t_ex1, R.id.w_neon_t_day)

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        // Cảnh: theo giờ của máy (khớp đồng hồ đang hiện) + mã thời tiết đã lưu + ngày âm (để vẽ đúng pha trăng)
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val weatherCode = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val lunarDay = d.lunarDay.toIntOrNull() ?: 15
        views.setImageViewBitmap(R.id.w_neon_scene, NeonScene.render(minute, weatherCode, lunarDay))

        // Ban đêm: giờ phát sáng + chữ neon. Ban ngày: giờ nổi khối + chữ trắng.
        val night = NeonScene.isNightStyle(minute)
        val nightVis = if (night) View.VISIBLE else View.GONE
        val dayVis = if (night) View.GONE else View.VISIBLE
        NIGHT_TIME_IDS.forEach { views.setViewVisibility(it, nightVis) }
        DAY_TIME_IDS.forEach { views.setViewVisibility(it, dayVis) }

        // Hàng trên: vị trí (ghim + tên, KHÔNG chip, màu chủ đề app) | tiết khí (trong chip kính loang màu chủ đề).
        // Đặt màu rõ ràng vì applyTextTone() có thể đã tô màu các id dùng chung.
        val accent = AppPrefs.getWidgetAccentColor(context)
        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextColor(R.id.w_loc, accent)
        views.setInt(R.id.w_neon_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_neon_term, d.solarTerm)
        views.setTextColor(R.id.w_neon_term, WHITE)
        views.setInt(R.id.w_neon_term_tint, "setColorFilter", accent)

        // Chip kính: "T5, 3/12" | "25/10 ÂL" | icon + nhiệt độ
        val weekday = d.week.firstOrNull()?.label.orEmpty()
        views.setTextViewText(R.id.w_solar, "$weekday, ${d.dayOfMonth}/${d.monthNum}")
        views.setTextColor(R.id.w_solar, WHITE)
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} ÂL")
        views.setTextColor(R.id.w_lunar_line, WHITE)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, WHITE)

        // Icon thời tiết (vector nhuộm xanh ngọc; dông = vàng). Emoji lạ (vd 🌙) thì hiện emoji dự phòng.
        val kind = WeatherRenderer.kindOf(d.emoji)
        if (kind != null) {
            views.setImageViewResource(R.id.w_neon_icon, WeatherRenderer.drawableOf(kind))
            views.setInt(
                R.id.w_neon_icon, "setColorFilter",
                if (kind == WeatherRenderer.Kind.THUNDER) STORM_YELLOW else CYAN
            )
            views.setViewVisibility(R.id.w_neon_icon, View.VISIBLE)
            views.setViewVisibility(R.id.w_emoji, View.GONE)
        } else {
            views.setTextViewText(R.id.w_emoji, d.emoji)
            views.setViewVisibility(R.id.w_emoji, View.VISIBLE)
            views.setViewVisibility(R.id.w_neon_icon, View.GONE)
        }
    }
}

/**
 * Bộ vẽ cảnh thành phố cho kiểu Neon. Toàn bộ là hàm thuần (cùng đầu vào => cùng ảnh), không đọc dữ liệu ngoài.
 *   render(phút trong ngày, mã thời tiết WMO, ngày âm) -> Bitmap đã bo góc.
 * Muốn chỉnh: màu trời theo giờ = SKY_KEYS; hình dáng thành phố = NEAR / FAR; ánh đèn cửa sổ ban đêm = LIGHTS.
 */
internal object NeonScene {
    // Tỉ lệ ~ 4x2 (1,86:1), ~0,9 MB. ImageView kéo giãn (fitXY). Bo góc (px trong ảnh) ~ 28dp khi kéo ra widget.
    private const val W = 640
    private const val H = 344
    private const val CORNER_PX = 56f

    private class Sky(val top: Int, val mid: Int, val hor: Int)
    private class Wx(val cover: Float, val rain: Float, val fog: Float, val snow: Float, val storm: Boolean)
    private class Bld(val x0: Float, val x1: Float, val top: Float, val antenna: Float = 0f)
    private class Light(val x: Float, val y: Float, val color: Int)

    private fun sky(top: Long, mid: Long, hor: Long) = Sky(top.toInt(), mid.toInt(), hor.toInt())

    /** Màu trời (đỉnh / giữa / chân trời) theo phút trong ngày; nội suy tuyến tính giữa hai mốc. */
    private val SKY_KEYS: List<Pair<Int, Sky>> = listOf(
        0 to sky(0xFF070114, 0xFF1C0638, 0xFF55147A),     // 00:00 đêm
        300 to sky(0xFF080216, 0xFF200840, 0xFF5E1980),   // 05:00 đêm sắp tàn
        345 to sky(0xFF191248, 0xFF6A3190, 0xFFF0788A),   // 05:45 rạng đông
        390 to sky(0xFF3C6AB8, 0xFFE99AA6, 0xFFFFC987),   // 06:30 bình minh
        480 to sky(0xFF3E86D6, 0xFF86BDEB, 0xFFD6EAF6),   // 08:00 sáng
        720 to sky(0xFF2C7BE0, 0xFF62AEF0, 0xFFBEE2FA),   // 12:00 trưa nắng
        960 to sky(0xFF3A80D2, 0xFF86B8E6, 0xFFEEDDBB),   // 16:00 chiều
        1050 to sky(0xFF3C4A9E, 0xFFC86A92, 0xFFFFA55E),  // 17:30 hoàng hôn
        1110 to sky(0xFF1F1A5A, 0xFF702A84, 0xFFE24E70),  // 18:30 chạng vạng
        1170 to sky(0xFF0C0522, 0xFF2A0C4C, 0xFF6A1C80),  // 19:30 đêm
        1260 to sky(0xFF070114, 0xFF1C0638, 0xFF55147A),  // 21:00 đêm
        1440 to sky(0xFF070114, 0xFF1C0638, 0xFF55147A)   // 24:00
    )

    // Dãy nhà gần (x0, x1, đỉnh tính theo tỉ lệ chiều cao, ăng-ten) lấy theo hình mẫu. Dãy nhà xa nằm lệch phía sau.
    private val NEAR = listOf(
        Bld(0.000f, 0.083f, 0.67f), Bld(0.094f, 0.183f, 0.56f), Bld(0.195f, 0.315f, 0.72f),
        Bld(0.333f, 0.440f, 0.50f, 0.07f), Bld(0.459f, 0.548f, 0.69f), Bld(0.566f, 0.685f, 0.60f),
        Bld(0.703f, 0.804f, 0.71f), Bld(0.822f, 0.912f, 0.53f, 0.05f), Bld(0.924f, 1.000f, 0.65f)
    )
    private val FAR = listOf(
        Bld(0.07f, 0.17f, 0.46f), Bld(0.17f, 0.30f, 0.58f), Bld(0.30f, 0.38f, 0.47f), Bld(0.43f, 0.56f, 0.55f),
        Bld(0.55f, 0.66f, 0.48f), Bld(0.66f, 0.76f, 0.59f), Bld(0.78f, 0.90f, 0.50f), Bld(0.88f, 1.02f, 0.57f)
    )

    private const val L_PINK = 0xFFFF4DA6.toInt()
    private const val L_CYAN = 0xFF4DE8FF.toInt()
    private const val L_LAV = 0xFF9DB4F5.toInt()

    /** Ánh đèn cửa sổ ban đêm (x, y theo tỉ lệ ảnh): chỉ "vài ánh", đúng như hình mẫu. */
    private val LIGHTS = listOf(
        Light(0.016f, 0.74f, L_PINK), Light(0.128f, 0.74f, L_PINK), Light(0.147f, 0.67f, L_CYAN),
        Light(0.117f, 0.605f, L_LAV), Light(0.373f, 0.73f, L_PINK), Light(0.397f, 0.65f, L_LAV),
        Light(0.500f, 0.72f, L_PINK), Light(0.594f, 0.66f, L_CYAN), Light(0.624f, 0.74f, L_PINK),
        Light(0.755f, 0.72f, L_CYAN), Light(0.844f, 0.605f, L_CYAN), Light(0.874f, 0.69f, L_PINK)
    )

    // ---------------------------------------------------------------- giờ

    /** 1 = đêm hẳn, 0 = ngày hẳn. Rạng đông 05:00-06:30, hoàng hôn 17:30-19:00. */
    private fun nightFactor(minute: Int): Float = when {
        minute <= 300 -> 1f
        minute < 390 -> 1f - (minute - 300) / 90f
        minute <= 1050 -> 0f
        minute < 1140 -> (minute - 1050) / 90f
        else -> 1f
    }

    /** true = dùng kiểu chữ ĐÊM (giờ phát sáng, chữ neon). Khoảng 18:15 -> 05:45. */
    fun isNightStyle(minute: Int): Boolean = minute < 345 || minute >= 1095

    private fun skyAt(minute: Int): Sky {
        val m = minute.coerceIn(0, 1439)
        var i = 0
        while (i < SKY_KEYS.size - 2 && m >= SKY_KEYS[i + 1].first) i++
        val (m0, s0) = SKY_KEYS[i]
        val (m1, s1) = SKY_KEYS[i + 1]
        val t = (m - m0).toFloat() / (m1 - m0)
        return Sky(mix(s0.top, s1.top, t), mix(s0.mid, s1.mid, t), mix(s0.hor, s1.hor, t))
    }

    // ---------------------------------------------------------------- thời tiết (mã WMO của Open-Meteo)

    private fun wxOf(code: Int): Wx = when (code) {
        0 -> Wx(0.00f, 0f, 0f, 0f, false)
        1 -> Wx(0.25f, 0f, 0f, 0f, false)
        2 -> Wx(0.55f, 0f, 0f, 0f, false)
        3 -> Wx(0.90f, 0f, 0f, 0f, false)
        45, 48 -> Wx(0.60f, 0f, 0.85f, 0f, false)
        51, 53, 55, 56, 57 -> Wx(0.80f, 0.35f, 0f, 0f, false)
        61, 63, 65, 66, 67, 80, 81, 82 -> Wx(0.95f, 0.85f, 0f, 0f, false)
        71, 73, 75, 77, 85, 86 -> Wx(0.90f, 0f, 0.15f, 0.85f, false)
        95, 96, 99 -> Wx(1.00f, 0.90f, 0f, 0f, true)
        else -> Wx(0.30f, 0f, 0f, 0f, false)
    }

    // ---------------------------------------------------------------- tiện ích màu

    private fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).roundToInt(),
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).roundToInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).roundToInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).roundToInt()
        )
    }

    private fun withAlpha(c: Int, a: Float): Int =
        (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255f).roundToInt() shl 24)

    private fun fade(c: Int): Int = c and 0x00FFFFFF

    private fun shade(c: Int, f: Float): Int = Color.argb(
        Color.alpha(c),
        (Color.red(c) * f).roundToInt().coerceIn(0, 255),
        (Color.green(c) * f).roundToInt().coerceIn(0, 255),
        (Color.blue(c) * f).roundToInt().coerceIn(0, 255)
    )

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** Thời tiết xấu: bầu trời xám đi và tối đi (đêm giữ sắc tím nhiều hơn). */
    private fun grade(c: Int, wx: Wx, nf: Float): Int {
        val grayK = ((wx.cover * 0.55f + if (wx.storm) 0.2f else 0f) * (1f - 0.55f * nf)).coerceIn(0f, 0.85f)
        val g = (0.30f * Color.red(c) + 0.59f * Color.green(c) + 0.11f * Color.blue(c)).roundToInt()
        val desat = mix(c, Color.rgb(g, g, g), grayK)
        val darken = ((0.10f + 0.16f * (1f - nf)) * wx.cover + if (wx.storm) 0.10f else 0f).coerceAtMost(0.45f)
        return shade(desat, 1f - darken)
    }

    // ---------------------------------------------------------------- vẽ cảnh

    fun render(minute: Int, weatherCode: Int, lunarDay: Int): Bitmap {
        val raw = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(raw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = W.toFloat()
        val hf = H.toFloat()
        val nf = nightFactor(minute)
        val day = 1f - nf
        val wx = wxOf(weatherCode)

        val base = skyAt(minute)
        val top = grade(base.top, wx, nf)
        val mid = grade(base.mid, wx, nf)
        val hor = grade(base.hor, wx, nf)

        // 1. Bầu trời
        p.shader = LinearGradient(
            0f, 0f, 0f, hf, intArrayOf(top, mid, hor, hor), floatArrayOf(0f, 0.5f, 0.82f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)
        p.shader = null

        // 2. Quầng sáng tím sau chữ giờ (ban đêm)
        if (nf > 0.02f) {
            val glow = 0xFF7A3FE0.toInt()
            p.shader = RadialGradient(
                0.28f * wf, 0.56f * hf, 0.55f * wf,
                intArrayOf(withAlpha(glow, 0.38f * nf), fade(glow)), null, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, wf, hf, p)
            p.shader = null
        }

        // 2b. Quầng neon hồng quanh chữ giờ, vẽ thẳng vào ảnh nền. Không phụ thuộc android:shadowRadius của TextClock
        //     (một số launcher / bản Android mới không vẽ bóng chữ của RemoteViews trên màn hình chính).
        drawClockGlow(c, nf)

        // 3. Sao (mất dần khi nhiều mây)
        drawStars(c, p, nf * (1f - wx.cover * 0.9f))

        // 4. Mặt trăng (đúng pha) ban đêm, mặt trời ban ngày
        val bodyX = 0.835f * wf
        val bodyR = 0.092f * hf
        drawMoon(c, p, bodyX, 0.31f * hf, bodyR, lunarDay, nf * (1f - 0.95f * wx.cover))
        val sunE = sin(PI * (minute - 350) / 720.0).toFloat()
        if (minute in 350..1070 && sunE > 0f) {
            drawSun(c, p, bodyX, lerp(0.72f, 0.28f, sunE) * hf, bodyR, sunE, (1f - 1.05f * wx.cover).coerceAtLeast(0f))
        }

        // 5. Mây
        drawClouds(c, p, wx, nf)

        // 6. Thành phố xa (nhạt hơn, lùi về phía sau)
        val farTop = mix(mix(0xFF98AAC6.toInt(), hor, 0.20f), 0xFF22123F.toInt(), nf)
        val farBot = mix(mix(0xFF8196B8.toInt(), hor, 0.20f), 0xFF150A2A.toInt(), nf)
        drawLayer(c, p, FAR, shade(farTop, 1f - 0.10f * wx.cover * day), shade(farBot, 1f - 0.10f * wx.cover * day))

        // 7. Sương mù (che phần nhà xa)
        if (wx.fog > 0.02f) {
            val fogCol = mix(0xFFE6EEF5.toInt(), 0xFF7A4A9E.toInt(), nf)
            p.shader = LinearGradient(
                0f, 0.35f * hf, 0f, hf,
                intArrayOf(fade(fogCol), withAlpha(fogCol, lerp(0.55f, 0.35f, nf) * wx.fog)), null, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0.35f * hf, wf, hf, p)
            p.shader = null
        }

        // 8. Thành phố gần: đêm = đen, ngày = xám xanh có lưới cửa sổ
        val nearTop = mix(mix(0xFF6A7FA2.toInt(), hor, 0.18f), 0xFF1A0E30.toInt(), nf)
        val nearBot = mix(mix(0xFF475B7E.toInt(), hor, 0.18f), 0xFF0C0620.toInt(), nf)
        drawLayer(c, p, NEAR, shade(nearTop, 1f - 0.12f * wx.cover * day), shade(nearBot, 1f - 0.12f * wx.cover * day))
        drawDayWindows(c, p, day)
        drawNightLights(c, p, nf * (1f - 0.25f * wx.cover))
        drawNeonStrips(c, p, nf)

        // 9. Mưa / tuyết / sét
        drawPrecipitation(c, p, wx, nf)

        // 10. Ban ngày phủ nhẹ một lớp tối ở phía trên để chữ trắng dễ đọc trên nền trời sáng
        if (day > 0.02f) {
            p.shader = LinearGradient(
                0f, 0f, 0f, 0.5f * hf, withAlpha(0xFF0A1630.toInt(), 0.22f * day), fade(0xFF0A1630.toInt()), Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, wf, 0.5f * hf, p)
            p.shader = null
        }

        // 11. Bo góc (khử răng cưa bằng BitmapShader)
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(raw, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(out).drawRoundRect(RectF(0f, 0f, wf, hf), CORNER_PX, CORNER_PX, mask)
        raw.recycle()
        return out
    }

    /**
     * Quầng neon quanh giờ ban đêm: một khối chữ nhật bo tròn làm mờ phủ đúng vùng đồng hồ (KHÔNG vẽ chữ số, vì ảnh chỉ
     * được vẽ lại ~10 phút/lần còn giờ nhảy mỗi phút => quầng hình số sẽ lệch với giờ thật). Chữ giờ (TextClock) nằm đè lên.
     * Tỉ lệ đo từ màn hình chính: rộng 0,056..0,477 chiều ngang, cao 0,346..0,606 chiều dọc.
     * Chỉnh: vị trí/cỡ => 4 số trong RectF; quầng to nhỏ => bán kính blur; đậm nhạt => alpha.
     */
    private fun drawClockGlow(c: Canvas, alpha: Float) {
        if (alpha < 0.03f) return
        val wf = W.toFloat()
        val hf = H.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        val box = RectF(0.056f * wf, 0.346f * hf, 0.477f * wf, 0.606f * hf)

        // quầng rộng hồng đậm
        val outer = RectF(box).apply { inset(0.02f * wf, 0.02f * hf) }
        p.color = withAlpha(0xFFFF2D95.toInt(), 0.45f * alpha)
        p.maskFilter = BlurMaskFilter(0.10f * hf, BlurMaskFilter.Blur.NORMAL)
        c.drawRoundRect(outer, 0.08f * hf, 0.08f * hf, p)

        // lõi sáng hồng nhạt, nhỏ hơn
        val inner = RectF(box).apply { inset(0.05f * wf, 0.05f * hf) }
        p.color = withAlpha(0xFFFF6EC7.toInt(), 0.30f * alpha)
        p.maskFilter = BlurMaskFilter(0.06f * hf, BlurMaskFilter.Blur.NORMAL)
        c.drawRoundRect(inner, 0.06f * hf, 0.06f * hf, p)
        p.maskFilter = null
    }

    private fun drawStars(c: Canvas, p: Paint, alpha: Float) {
        if (alpha <= 0.02f) return
        val rnd = Random(5)
        p.strokeWidth = 1f
        repeat(46) {
            val x = rnd.nextFloat() * W
            val y = rnd.nextFloat() * H * 0.52f
            val r = 0.8f + rnd.nextFloat() * 1.5f
            val tint = if (rnd.nextInt(5) == 0) 0xFFFFC2E6.toInt() else 0xFFFFFFFF.toInt()
            val a = alpha * (0.35f + rnd.nextFloat() * 0.65f)
            p.style = Paint.Style.FILL
            p.color = withAlpha(tint, a)
            c.drawCircle(x, y, r, p)
            if (r > 1.9f) { // ngôi sao lớn có tia lấp lánh
                p.color = withAlpha(tint, a * 0.5f)
                c.drawLine(x - 3.2f * r, y, x + 3.2f * r, y, p)
                c.drawLine(x, y - 3.2f * r, x, y + 3.2f * r, p)
            }
        }
    }

    /** Mặt trăng: quầng sáng + đĩa tối + phần sáng đúng pha theo ngày âm (mùng 1 = trăng non, 15 = trăng tròn). */
    private fun drawMoon(c: Canvas, p: Paint, cx: Float, cy: Float, r: Float, lunarDay: Int, alpha: Float) {
        if (alpha <= 0.02f) return
        val halo = 0xFFFFB8E6.toInt()
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, r * 3.2f, intArrayOf(withAlpha(halo, 0.26f * alpha), fade(halo)), null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 3.2f, p)
        p.shader = null

        p.color = withAlpha(0xFF3A1B66.toInt(), 0.92f * alpha) // phần không sáng của đĩa trăng
        c.drawCircle(cx, cy, r, p)

        val age = (lunarDay - 1).coerceIn(0, 29) + 0.5f
        val phase = age / 29.53f                       // 0..1: 0 = non, 0,5 = tròn
        val waxing = phase < 0.5f                      // đầu tháng: sáng bên phải; cuối tháng: sáng bên trái
        val cosv = cos(2.0 * PI * phase).toFloat()
        val rx = max(r * abs(cosv), 0.01f)
        val path = Path()
        path.arcTo(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 180f, true)            // nửa đĩa bên phải
        path.arcTo(RectF(cx - rx, cy - r, cx + rx, cy + r), 90f, if (cosv > 0f) -180f else 180f, false) // đường phân sáng tối
        path.close()
        c.save()
        if (!waxing) c.scale(-1f, 1f, cx, cy)
        p.color = withAlpha(0xFFFFE9F4.toInt(), alpha)
        c.drawPath(path, p)
        c.restore()
    }

    private fun drawSun(c: Canvas, p: Paint, cx: Float, cy: Float, r: Float, elevation: Float, alpha: Float) {
        if (alpha <= 0.02f) return
        val warm = mix(0xFFFF9B4A.toInt(), 0xFFFFF4C8.toInt(), elevation) // thấp = cam, cao = vàng nhạt
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, r * 4.2f, intArrayOf(withAlpha(warm, 0.50f * alpha), fade(warm)), null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 4.2f, p)
        p.shader = null
        p.color = withAlpha(warm, alpha)
        c.drawCircle(cx, cy, r * 0.9f, p)
    }

    private fun cloudPath(cx: Float, cy: Float, s: Float): Path = Path().apply {
        addCircle(cx - 0.55f * s, cy + 0.10f * s, 0.34f * s, Path.Direction.CW)
        addCircle(cx - 0.12f * s, cy - 0.10f * s, 0.46f * s, Path.Direction.CW)
        addCircle(cx + 0.38f * s, cy + 0.02f * s, 0.38f * s, Path.Direction.CW)
        addRoundRect(RectF(cx - 0.85f * s, cy + 0.10f * s, cx + 0.72f * s, cy + 0.44f * s), 0.17f * s, 0.17f * s, Path.Direction.CW)
    }

    private fun drawClouds(c: Canvas, p: Paint, wx: Wx, nf: Float) {
        if (wx.cover < 0.15f) return
        val wf = W.toFloat()
        val hf = H.toFloat()
        // Tấm mây phủ kín khi u ám
        if (wx.cover > 0.5f) {
            val blanket = mix(mix(0xFF8795A8.toInt(), 0xFF5C6678.toInt(), wx.rain), 0xFF1A0F2E.toInt(), nf)
            p.style = Paint.Style.FILL
            p.shader = LinearGradient(
                0f, 0f, 0f, 0.65f * hf,
                intArrayOf(withAlpha(blanket, lerp(0.45f, 0.40f, nf) * wx.cover), fade(blanket)), null, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, wf, 0.65f * hf, p)
            p.shader = null
        }
        val bodyCol = mix(mix(0xFFFFFFFF.toInt(), 0xFF8D97A8.toInt(), wx.rain), 0xFF3A1F5C.toInt(), nf)
        val rimCol = mix(0xFFFFFFFF.toInt(), 0xFFFF4FA3.toInt(), nf)
        val count = (2 + wx.cover * 6f).toInt()
        val rnd = Random(11)
        p.style = Paint.Style.FILL
        repeat(count) {
            val s = (0.07f + rnd.nextFloat() * 0.07f) * wf
            val cx = rnd.nextFloat() * wf
            val cy = hf * (0.10f + rnd.nextFloat() * 0.40f)
            // viền sáng mỏng phía trên (đêm = viền hồng neon), rồi thân mây đè lên
            p.color = withAlpha(rimCol, lerp(0.30f, 0.28f, nf))
            c.drawPath(cloudPath(cx, cy - 1.6f, s), p)
            p.color = withAlpha(bodyCol, 0.55f + 0.40f * wx.cover)
            c.drawPath(cloudPath(cx, cy, s), p)
        }
    }

    private fun drawLayer(c: Canvas, p: Paint, list: List<Bld>, topCol: Int, botCol: Int) {
        val hf = H.toFloat()
        p.style = Paint.Style.FILL
        for (b in list) {
            val l = b.x0 * W
            val r = b.x1 * W
            val t = b.top * hf
            p.shader = LinearGradient(0f, t, 0f, hf, topCol, botCol, Shader.TileMode.CLAMP)
            c.drawRect(l, t, r, hf, p)
            if (b.antenna > 0f) {
                val mx = (l + r) / 2f
                c.drawRect(mx - 1.2f, t - b.antenna * hf, mx + 1.2f, t + 1f, p)
            }
        }
        p.shader = null
    }

    /** Ban ngày: lưới cửa sổ (một phần sáng đèn) trên dãy nhà gần. Mờ dần khi trời tối. */
    private fun drawDayWindows(c: Canvas, p: Paint, alpha: Float) {
        if (alpha < 0.03f) return
        val rnd = Random(23)
        val ww = 6f
        val wh = 9f
        p.style = Paint.Style.FILL
        for (b in NEAR) {
            val l = b.x0 * W + 7f
            val r = b.x1 * W - 7f
            var y = b.top * H + 12f
            while (y < H - 14f) {
                var x = l
                while (x + ww <= r) {
                    val lit = rnd.nextInt(100) < 38
                    p.color = withAlpha(
                        if (lit) 0xFFEAF4FF.toInt() else 0xFF2C3F63.toInt(),
                        (if (lit) 0.62f else 0.28f) * alpha
                    )
                    c.drawRect(x, y, x + ww, y + wh, p)
                    x += ww + 6f
                }
                y += wh + 8f
            }
        }
    }

    /** Ban đêm: vài ô cửa sổ sáng đèn (hồng / xanh ngọc / tím nhạt), mỗi ô có quầng sáng nhỏ. */
    private fun drawNightLights(c: Canvas, p: Paint, alpha: Float) {
        if (alpha < 0.03f) return
        p.style = Paint.Style.FILL
        for (l in LIGHTS) {
            val x = l.x * W
            val y = l.y * H
            p.shader = RadialGradient(x, y, 12f, intArrayOf(withAlpha(l.color, 0.32f * alpha), fade(l.color)), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, 12f, p)
            p.shader = null
            p.color = withAlpha(l.color, alpha)
            c.drawRect(x - 3.5f, y - 3.5f, x + 3.5f, y + 3.5f, p)
        }
    }

    /** Ban đêm: dải đèn neon hồng ở chân các khe giữa nhà (nằm dưới chip kính). */
    private fun drawNeonStrips(c: Canvas, p: Paint, alpha: Float) {
        if (alpha < 0.03f) return
        val hf = H.toFloat()
        val y0 = 0.80f * hf
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, y0, 0f, hf,
            intArrayOf(withAlpha(0xFFFF3D9A.toInt(), 0f), withAlpha(0xFFD81B7C.toInt(), 0.95f * alpha), withAlpha(0xFFA0155F.toInt(), alpha)),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )
        for (i in 0 until NEAR.size - 1) {
            c.drawRect(NEAR[i].x1 * W, y0, NEAR[i + 1].x0 * W, hf, p)
        }
        p.shader = null
    }

    private fun drawPrecipitation(c: Canvas, p: Paint, wx: Wx, nf: Float) {
        val wf = W.toFloat()
        val hf = H.toFloat()
        if (wx.rain > 0.02f) {
            val rnd = Random(19)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.5f
            p.color = withAlpha(mix(0xFFDCE8F5.toInt(), 0xFFC9B8FF.toInt(), nf), 0.50f)
            repeat((14 + 36 * wx.rain).toInt()) {
                val x = rnd.nextFloat() * (wf + 40f)
                val y = rnd.nextFloat() * hf
                val len = 18f + rnd.nextFloat() * 14f
                c.drawLine(x, y, x - 0.25f * len, y + len, p)
            }
            p.style = Paint.Style.FILL
        }
        if (wx.snow > 0.02f) {
            val rnd = Random(29)
            p.style = Paint.Style.FILL
            p.color = withAlpha(0xFFFFFFFF.toInt(), 0.80f)
            repeat(40) { c.drawCircle(rnd.nextFloat() * wf, rnd.nextFloat() * hf, 1.5f + rnd.nextFloat() * 1.6f, p) }
        }
        if (wx.storm) { // tia sét mờ
            val bolt = Path().apply {
                moveTo(0.58f * wf, 0f); lineTo(0.55f * wf, 0.18f * hf); lineTo(0.60f * wf, 0.20f * hf); lineTo(0.54f * wf, 0.42f * hf)
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = 7f
            p.color = withAlpha(0xFFFFF3B0.toInt(), 0.18f)
            c.drawPath(bolt, p)
            p.strokeWidth = 2.5f
            p.color = withAlpha(0xFFFFF3B0.toInt(), 0.60f)
            c.drawPath(bolt, p)
            p.style = Paint.Style.FILL
        }
    }
}
