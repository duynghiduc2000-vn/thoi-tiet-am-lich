package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import java.util.Calendar
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

// =====================================================================================
// Kiểu "Tranh" (khung 4x3): tranh phong cảnh núi non. Bầu trời, mặt trời / trăng khuyết, sao, mây, mưa... đổi theo
// GIỜ của máy (khớp đồng hồ đang hiện) và MÃ THỜI TIẾT đã lưu: bình minh, trưa nắng, chiều vàng, hoàng hôn, đêm, mưa.
// Giờ lớn ở trên, ngày âm + thời tiết nằm ở phần núi phía dưới.
//
// KHÔNG có hai nút Nền / Trong suốt và KHÔNG có công tắc "Chữ tối". Chữ luôn TRẮNG, đậm, đổ bóng nổi khối (shadow trong
// layout); để ban ngày vẫn đọc được, bức tranh có lớp phủ tối nhẹ ở phần trên và phần dưới (bước 6b trong compose).
// Bức tranh được vẽ thành Bitmap (đã bo góc sẵn), vì vậy không cần nền riêng cho w_root.
// Cảnh chỉ đổi khi widget được vẽ lại: PaintingWidget hẹn báo thức ~10 phút một lần (giống widget Cửa sổ).
// Chỉ dùng dữ liệu có sẵn trong WidgetSnapshot.
// =====================================================================================

/** Phân loại mã thời tiết (WMO / Open-Meteo, cùng bảng với WidgetSnapshot.emojiFor) thành các kiểu cảnh. */
internal enum class SkyWeather(val overcast: Float) {
    CLEAR(0f), PARTLY(0.12f), CLOUDY(0.45f), FOG(0.5f), DRIZZLE(0.5f), RAIN(0.62f), SNOW(0.42f), STORM(0.78f);

    companion object {
        fun of(code: Int): SkyWeather = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> STORM
            else -> PARTLY
        }
    }
}

/** Bức tranh đã vẽ + màu chữ phù hợp với từng vùng. "Top" = vùng bầu trời, "bot" = vùng núi gần phía dưới. */
internal class PaintingFrame(
    val bitmap: Bitmap,
    val topText: Int, val topSub: Int, val topAccent: Int,
    val botText: Int, val botSub: Int, val botAccent: Int
)

internal object PaintingScene {
    // Kích thước ảnh: tỉ lệ 4:3 giống widget 4x3, ImageView kéo giãn (fitXY). ~0,7 MB.
    private const val W = 480
    private const val H = 360
    // Bo góc (px trong ảnh) ~ 28dp khi kéo giãn ra widget 4x3 (cùng số với nền Gradient).
    private const val CORNER_PX = 44f

    private const val CREAM = 0xFFF6F0E2.toInt()
    private const val INK = 0xFF14202E.toInt()

    // ---------------------------------------------------------------- bảng màu theo giờ ----------
    private class Pal(
        val top: Int, val mid: Int, val hor: Int,   // bầu trời: đỉnh, giữa, chân trời
        val far: Int, val mtn: Int, val near: Int,  // núi xa, núi giữa, núi gần
        val stars: Float                            // độ sáng của sao 0..1
    )

    private fun pal(top: Long, mid: Long, hor: Long, far: Long, mtn: Long, near: Long, stars: Float) =
        Pal(top.toInt(), mid.toInt(), hor.toInt(), far.toInt(), mtn.toInt(), near.toInt(), stars)

    private fun mix(a: Pal, b: Pal, t: Float) = Pal(
        ColorUtils.blendARGB(a.top, b.top, t), ColorUtils.blendARGB(a.mid, b.mid, t),
        ColorUtils.blendARGB(a.hor, b.hor, t), ColorUtils.blendARGB(a.far, b.far, t),
        ColorUtils.blendARGB(a.mtn, b.mtn, t), ColorUtils.blendARGB(a.near, b.near, t),
        a.stars + (b.stars - a.stars) * t
    )

    private val NIGHT = pal(0xFF111838, 0xFF2A2352, 0xFF6B4468, 0xFF35295A, 0xFF2E2650, 0xFF16132B, 1f)

    // Mốc (phút trong ngày) -> bảng màu. Giữa hai mốc màu được trộn mượt. Muốn đổi cảm giác một buổi: sửa dòng của buổi đó.
    private val KEYS: List<Pair<Int, Pal>> = listOf(
        0 to NIGHT,
        300 to NIGHT,                                                                                                  // 05:00 đêm
        350 to pal(0xFF1F2B5E, 0xFF5B4B86, 0xFFE08A7A, 0xFF5A4C86, 0xFF473B70, 0xFF2A2448, 0.45f),                   // 05:50 tờ mờ sáng
        380 to pal(0xFF34508F, 0xFFE59A9A, 0xFFFFB86B, 0xFF8A7BA6, 0xFF6D6190, 0xFF40375F, 0.12f),                   // 06:20 bình minh
        480 to pal(0xFF5C9CDB, 0xFFA6D2EE, 0xFFFFE8C2, 0xFFA7BED6, 0xFF86AFB9, 0xFF74AA94, 0f),                      // 08:00 sáng
        720 to pal(0xFF3A86DD, 0xFF86C4F0, 0xFFD8F0FF, 0xFFA0C0DF, 0xFF7FB2B6, 0xFF69AA8C, 0f),                      // 12:00 trưa
        900 to pal(0xFF4A8FD8, 0xFF98C8EA, 0xFFFBE7C6, 0xFFA3BAD3, 0xFF82AAB2, 0xFF6EA68C, 0f),                      // 15:00 chiều
        1020 to pal(0xFF5C86C8, 0xFFF2B98A, 0xFFFFC77A, 0xFF9A8FB0, 0xFF7F7698, 0xFF55507A, 0f),                     // 17:00 nắng vàng
        1065 to pal(0xFF2F3A7A, 0xFFC95F7E, 0xFFFF9A4A, 0xFF6B4F80, 0xFF533F6C, 0xFF2D2247, 0.1f),                   // 17:45 hoàng hôn
        1110 to pal(0xFF182050, 0xFF48306E, 0xFFA9526F, 0xFF3B2F62, 0xFF30284F, 0xFF1A1530, 0.7f),                   // 18:30 chạng vạng
        1170 to NIGHT,                                                                                                 // 19:30 đêm
        1440 to NIGHT
    )

    private fun paletteAt(minute: Int): Pal {
        val m = minute.coerceIn(0, 1439)
        var i = 0
        while (i < KEYS.size - 2 && m >= KEYS[i + 1].first) i++
        val (m0, a) = KEYS[i]
        val (m1, b) = KEYS[i + 1]
        return mix(a, b, ((m - m0).toFloat() / (m1 - m0)).coerceIn(0f, 1f))
    }

    /** Trời âm u: trộn màu về xám (g = mức âm u 0..1) và tối đi một chút. */
    private fun overcast(c: Int, g: Float, dim: Float): Int {
        if (g <= 0f) return c
        val avg = (Color.red(c) + Color.green(c) + Color.blue(c)) / 3f
        val gray = (avg * (1f - dim)).toInt().coerceIn(0, 255)
        return ColorUtils.blendARGB(c, Color.rgb(gray, gray, gray), g)
    }

    // ---------------------------------------------------------------- màu chữ tự động ----------
    /** blendARGB làm tròn alpha thành 0xFE, còn calculateContrast ném lỗi nếu nền không đục hẳn: luôn ép về đục trước khi đo. */
    private fun opaque(c: Int) = c or 0xFF000000.toInt()

    /** Chọn kem hay tối, tùy màu nào tương phản tốt hơn với TẤT CẢ các màu nền mẫu của vùng chữ. */
    private fun bestText(vararg bgs: Int): Int {
        fun score(fg: Int) = bgs.minOf { ColorUtils.calculateContrast(opaque(fg), opaque(it)) }
        return if (score(CREAM) >= score(INK)) CREAM else INK
    }

    /** Giữ màu chủ đề nhưng nếu khó đọc trên nền thì tối đi (nền sáng) hoặc sáng lên (nền tối) cho đủ tương phản. */
    private fun readableAccent(accent: Int, vararg bgs: Int): Int {
        fun ok(x: Int) = bgs.minOf { ColorUtils.calculateContrast(opaque(x), opaque(it)) } >= 3.0
        val base = ColorUtils.setAlphaComponent(accent, 0xFF)
        if (ok(base)) return base
        val light = bgs.map { ColorUtils.calculateLuminance(opaque(it)) }.average() > 0.35
        val hsv = FloatArray(3)
        Color.colorToHSV(base, hsv)
        repeat(14) {
            if (light) {
                hsv[2] *= 0.86f
            } else {
                hsv[1] *= 0.92f
                hsv[2] = (hsv[2] * 1.1f + 0.03f).coerceAtMost(1f)
            }
            val c = Color.HSVToColor(hsv)
            if (ok(c)) return c
        }
        return bestText(*bgs)
    }

    // ---------------------------------------------------------------- dựng tranh ----------
    // Đường sườn núi: cặp (x, y) theo tỉ lệ 0..1 của ảnh.
    private val FAR = floatArrayOf(0f, 0.60f, 0.20f, 0.45f, 0.37f, 0.58f, 0.52f, 0.38f, 0.73f, 0.60f, 0.87f, 0.49f, 1f, 0.58f)
    private val MTN = floatArrayOf(0f, 0.74f, 0.12f, 0.66f, 0.28f, 0.76f, 0.46f, 0.60f, 0.66f, 0.78f, 0.82f, 0.66f, 1f, 0.76f)
    private val NEAR = floatArrayOf(0f, 0.82f, 0.13f, 0.72f, 0.30f, 0.80f, 0.50f, 0.72f, 0.68f, 0.80f, 0.86f, 0.70f, 1f, 0.80f)

    // Mây: (tâm x, tâm y, cỡ). Số mây dùng = đầu danh sách theo thời tiết.
    private val CLOUDS = arrayOf(
        floatArrayOf(0.64f, 0.40f, 1.0f), floatArrayOf(0.18f, 0.46f, 0.8f), floatArrayOf(0.86f, 0.30f, 0.7f),
        floatArrayOf(0.40f, 0.29f, 0.6f), floatArrayOf(0.76f, 0.51f, 0.9f), floatArrayOf(0.08f, 0.26f, 0.6f),
        floatArrayOf(0.52f, 0.53f, 0.7f)
    )

    private fun cloudCount(w: SkyWeather) = when (w) {
        SkyWeather.CLEAR -> 1; SkyWeather.PARTLY -> 3; SkyWeather.CLOUDY -> 6; SkyWeather.FOG -> 3
        SkyWeather.DRIZZLE -> 6; SkyWeather.RAIN -> 7; SkyWeather.SNOW -> 5; SkyWeather.STORM -> 7
    }

    private fun cloudAlpha(w: SkyWeather) = when (w) {
        SkyWeather.CLEAR -> 0.16f; SkyWeather.PARTLY -> 0.30f; SkyWeather.CLOUDY -> 0.50f; SkyWeather.FOG -> 0.30f
        SkyWeather.DRIZZLE -> 0.50f; SkyWeather.RAIN -> 0.58f; SkyWeather.SNOW -> 0.45f; SkyWeather.STORM -> 0.65f
    }

    private fun a(color: Int, alpha: Float) = ColorUtils.setAlphaComponent(color, (255f * alpha).toInt().coerceIn(0, 255))

    private fun drawRidge(cv: Canvas, paint: Paint, pts: FloatArray, color: Int) {
        val path = Path()
        path.moveTo(0f, H.toFloat())
        var minY = H.toFloat()
        var i = 0
        while (i < pts.size) {
            val x = pts[i] * W
            val y = pts[i + 1] * H
            path.lineTo(x, y)
            if (y < minY) minY = y
            i += 2
        }
        path.lineTo(W.toFloat(), H.toFloat())
        path.close()
        paint.shader = LinearGradient(
            0f, minY, 0f, H.toFloat(), color, ColorUtils.blendARGB(color, Color.BLACK, 0.18f), Shader.TileMode.CLAMP
        )
        cv.drawPath(path, paint)
        paint.shader = null
    }

    private fun drawCloud(cv: Canvas, paint: Paint, cx: Float, cy: Float, s: Float) {
        val w = W.toFloat()
        val h = H.toFloat()
        cv.drawOval(RectF(cx - 0.13f * w * s, cy - 0.032f * h * s, cx + 0.13f * w * s, cy + 0.032f * h * s), paint)
        cv.drawOval(RectF(cx - 0.05f * w * s, cy - 0.060f * h * s, cx + 0.12f * w * s, cy + 0.006f * h * s), paint)
    }

    fun compose(accent: Int, minute: Int, weatherCode: Int): PaintingFrame {
        val wx = SkyWeather.of(weatherCode)
        val g = wx.overcast
        val p = paletteAt(minute)

        val top = overcast(p.top, g, 0.18f * g)
        val mid = overcast(p.mid, g, 0.18f * g)
        val hor = overcast(p.hor, g, 0.18f * g)
        val far = overcast(p.far, g * 0.5f, 0.10f * g)
        val mtn = overcast(p.mtn, g * 0.5f, 0.10f * g)
        val near = overcast(p.near, g * 0.5f, 0.10f * g)

        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val w = W.toFloat()
        val h = H.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }

        // 1. Bầu trời
        paint.shader = LinearGradient(0f, 0f, 0f, h * 0.74f, intArrayOf(top, mid, hor), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // 2. Sao (chỉ lúc tối, mờ đi khi nhiều mây)
        val starA = p.stars * (1f - 1.3f * g).coerceIn(0f, 1f)
        if (starA > 0.02f) {
            val rnd = Random(11)
            repeat(40) {
                val x = rnd.nextFloat() * w
                val y = rnd.nextFloat() * h * 0.55f
                val r = 0.8f + rnd.nextFloat() * 1.4f
                val tw = 0.4f + 0.6f * rnd.nextFloat()
                paint.color = a(Color.WHITE, starA * tw)
                cv.drawCircle(x, y, r, paint)
            }
        }

        // 3. Mặt trời (06:00 - 18:00) hoặc trăng khuyết (còn lại), đi theo một cung bên phải, mọc / lặn sau núi xa
        val vis = (1f - 1.25f * g).coerceIn(0f, 1f)
        if (vis > 0.02f) {
            val isDay = minute in 360 until 1080
            val t = if (isDay) (minute - 360) / 720f
            else (if (minute >= 1080) (minute - 1080) else (minute + 360)) / 720f
            val cx = w * (0.60f + 0.30f * t)
            val cy = h * (0.60f - 0.46f * sin(PI * t).toFloat())
            if (isDay) {
                val r = 0.07f * h
                val height = sin(PI * t).toFloat().coerceIn(0f, 1f)
                val sun = ColorUtils.blendARGB(0xFFFF9A4A.toInt(), 0xFFFFF2C4.toInt(), height)
                paint.shader = RadialGradient(cx, cy, r * 3.6f, intArrayOf(a(sun, 0.5f * vis), a(sun, 0f)), null, Shader.TileMode.CLAMP)
                cv.drawCircle(cx, cy, r * 3.6f, paint)
                paint.shader = null
                paint.color = a(sun, vis)
                cv.drawCircle(cx, cy, r, paint)
            } else {
                val r = 0.075f * h
                val moon = 0xFFFFE9C2.toInt()
                paint.shader = RadialGradient(cx, cy, r * 2.8f, intArrayOf(a(moon, 0.26f * vis), a(moon, 0f)), null, Shader.TileMode.CLAMP)
                cv.drawCircle(cx, cy, r * 2.8f, paint)
                paint.shader = null
                val crescent = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
                val cut = Path().apply { addCircle(cx + r * 0.5f, cy - r * 0.2f, r * 0.86f, Path.Direction.CW) }
                crescent.op(cut, Path.Op.DIFFERENCE)
                paint.color = a(moon, vis)
                cv.drawPath(crescent, paint)
            }
        }

        // 4. Mây
        val cloudColor = ColorUtils.blendARGB(mid, Color.WHITE, 0.55f)
        paint.color = a(cloudColor, cloudAlpha(wx))
        for (i in 0 until cloudCount(wx)) drawCloud(cv, paint, CLOUDS[i][0] * w, CLOUDS[i][1] * h, CLOUDS[i][2])

        // 5. Sét (chỉ khi giông): nằm sau núi nên chân tia sét bị che
        if (wx == SkyWeather.STORM) {
            val bolt = Path().apply {
                moveTo(0.74f * w, 0.05f * h); lineTo(0.70f * w, 0.24f * h); lineTo(0.745f * w, 0.24f * h)
                lineTo(0.71f * w, 0.43f * h); lineTo(0.80f * w, 0.20f * h); lineTo(0.755f * w, 0.20f * h)
                lineTo(0.79f * w, 0.05f * h); close()
            }
            paint.color = a(0xFFFFE680.toInt(), 0.35f)
            paint.maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
            cv.drawPath(bolt, paint)
            paint.maskFilter = null
            paint.color = a(0xFFFFE680.toInt(), 0.9f)
            cv.drawPath(bolt, paint)
        }

        // 6. Núi: xa -> giữa -> gần (sương mù chen giữa núi giữa và núi gần)
        drawRidge(cv, paint, FAR, far)
        drawRidge(cv, paint, MTN, mtn)
        if (wx == SkyWeather.FOG) {
            val fog = ColorUtils.blendARGB(hor, Color.WHITE, 0.5f)
            paint.shader = LinearGradient(
                0f, h * 0.35f, 0f, h * 0.88f, intArrayOf(a(fog, 0f), a(fog, 0.6f), a(fog, 0f)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            cv.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }
        drawRidge(cv, paint, NEAR, near)

        // 6b. Hai lớp phủ tối nhẹ (trên + dưới) để chữ TRẮNG luôn đọc được kể cả ban ngày sáng
        paint.shader = LinearGradient(0f, 0f, 0f, h * 0.5f, a(Color.BLACK, 0.26f), a(Color.BLACK, 0f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h * 0.5f, paint)
        paint.shader = LinearGradient(0f, h * 0.6f, 0f, h, a(Color.BLACK, 0f), a(Color.BLACK, 0.36f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, h * 0.6f, w, h, paint)
        paint.shader = null

        // 7. Mưa / tuyết phủ lên trên cùng
        val rainN = when (wx) { SkyWeather.DRIZZLE -> 34; SkyWeather.RAIN -> 70; SkyWeather.STORM -> 95; else -> 0 }
        if (rainN > 0) {
            val lightSky = ColorUtils.calculateLuminance(opaque(mid)) > 0.4
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.8f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = a(if (lightSky) 0xFF5E7088.toInt() else 0xFFDDE8FF.toInt(), 0.5f)
            val rnd = Random(5)
            repeat(rainN) {
                val x = rnd.nextFloat() * (w + 60f)
                val y = rnd.nextFloat() * h
                val len = 14f + rnd.nextFloat() * 14f
                cv.drawLine(x, y, x - len * 0.3f, y + len, paint)
            }
            paint.style = Paint.Style.FILL
        }
        if (wx == SkyWeather.SNOW) {
            val rnd = Random(9)
            paint.color = a(Color.WHITE, 0.85f)
            repeat(55) { cv.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, 1.8f + rnd.nextFloat() * 1.6f, paint) }
        }

        // 8. Bo góc: xóa phần ngoài hình chữ nhật bo (đường viền khử răng cưa)
        val mask = Path().apply {
            addRoundRect(RectF(0f, 0f, w, h), CORNER_PX, CORNER_PX, Path.Direction.CW)
            fillType = Path.FillType.INVERSE_WINDING
        }
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        cv.drawPath(mask, paint)
        paint.xfermode = null

        // ---- Màu chữ: vùng trên = bầu trời (đỉnh -> giữa -> gần chân trời), vùng dưới = núi gần (kể cả phần đổ bóng)
        // Chữ luôn TRẮNG (không còn tự đổi sang tối); chỉ màu chủ đề (ghim, số ngày âm) được chỉnh cho đủ tương phản,
        // đo trên nền ĐÃ tính cả lớp phủ tối ở bước 6b.
        fun dim(c: Int, f: Float) = ColorUtils.blendARGB(c, Color.BLACK, f)
        val topSamples = intArrayOf(dim(ColorUtils.blendARGB(top, mid, 0.3f), 0.2f), dim(mid, 0.1f), dim(ColorUtils.blendARGB(mid, hor, 0.25f), 0.05f))
        val botSamples = intArrayOf(dim(near, 0.3f), dim(mtn, 0.25f))
        return PaintingFrame(
            bitmap = bmp,
            topText = Color.WHITE, topSub = a(Color.WHITE, 0.94f), topAccent = readableAccent(accent, *topSamples),
            botText = Color.WHITE, botSub = a(Color.WHITE, 0.94f), botAccent = readableAccent(accent, *botSamples)
        )
    }
}

object PaintingRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_painting

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val accent = AppPrefs.getWidgetAccentColor(context)

        // Cảnh theo giờ của máy (khớp TextClock đang hiện) và mã thời tiết đã lưu
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val code = try { AppPrefs.getWeather(context).weatherCode } catch (_: Exception) { 0 }
        val f = PaintingScene.compose(accent, minute, code)
        views.setImageViewBitmap(R.id.w_pt_scene, f.bitmap)

        // Vùng trên (bầu trời): vị trí + lời chào, giờ, ngày dương. Đặt rõ màu cho MỌI chữ vì applyTextTone() chạy trước.
        views.setInt(R.id.w_pt_pin, "setColorFilter", f.topAccent)
        views.setTextViewText(R.id.w_loc, "${d.location} · ${d.greeting}")
        views.setTextColor(R.id.w_loc, f.topSub)
        views.setTextColor(R.id.w_pt_time, f.topText)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, f.topText)

        // Vùng dưới (núi gần): ngày âm bên trái, thời tiết bên phải
        views.setTextViewText(R.id.w_lunar_day, d.lunarDay)
        views.setTextColor(R.id.w_lunar_day, f.botAccent)
        views.setTextViewText(R.id.w_pt_lunar_sfx, " / ${d.lunarMonth} ÂL")
        views.setTextColor(R.id.w_pt_lunar_sfx, f.botText)
        views.setTextViewText(R.id.w_lunar_year, d.lunarYear)
        views.setTextColor(R.id.w_lunar_year, f.botSub)

        // Icon thời tiết dạng vector (emoji lạ thì hiện emoji dự phòng)
        val kind = WeatherRenderer.kindOf(d.emoji)
        if (kind != null) {
            views.setImageViewResource(R.id.w_pt_icon, WeatherRenderer.drawableOf(kind))
            views.setInt(R.id.w_pt_icon, "setColorFilter", f.botText)
            views.setViewVisibility(R.id.w_pt_icon, View.VISIBLE)
            views.setViewVisibility(R.id.w_emoji, View.GONE)
        } else {
            views.setTextViewText(R.id.w_emoji, d.emoji)
            views.setViewVisibility(R.id.w_emoji, View.VISIBLE)
            views.setViewVisibility(R.id.w_pt_icon, View.GONE)
        }
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, f.botText)
        views.setTextViewText(R.id.w_desc, d.desc)
        views.setTextColor(R.id.w_desc, f.botSub)
    }
}

/**
 * Widget kiểu "Tranh": ngoài việc cập nhật như các kiểu khác, còn tự vẽ lại bức tranh mỗi ~10 phút để cảnh đổi
 * theo giờ (bình minh -> trưa -> hoàng hôn -> đêm). Báo thức KHÔNG chính xác (không cần thêm quyền, không tốn pin);
 * hết widget thì tự hủy báo thức. Cùng cách làm với WindowWidget.
 */
class PaintingWidget : StyleWidgetProvider(WidgetStyle.PAINTING) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_PAINTING_TICK"
        private const val TICK_MS = 10 * 60 * 1000L

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, PaintingWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7102, intent,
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
            val ids = manager.getAppWidgetIds(ComponentName(context, PaintingWidget::class.java))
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
