package com.mrwind.vn

import android.graphics.Bitmap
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
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lớp hiệu ứng thời tiết TĨNH (không animation, không timer => không tốn pin).
 * Dùng chung cho widget (Bitmap nhỏ) và khung xem trước trong app.
 *
 * Tiết kiệm pin:
 *  - Mỗi cảnh chỉ được vẽ MỘT lần vào Bitmap rồi lưu đệm (cache). Lần sau nếu không có gì đổi
 *    (cùng kích thước, thời tiết, ngày/đêm, nền sáng/tối) thì dùng lại luôn, không vẽ lại.
 *  - Không dùng saveLayer (mỗi lần saveLayer tốn thêm 1 vùng nhớ đệm cỡ bằng cả widget).
 *  - Bitmap widget vẫn giới hạn ~110k pixel.
 *
 * Tất cả kích thước tính theo dp, nhân với `u` (số px trên 1 dp).
 */
object WeatherEffectPainter {

    /** soft = true: vẽ các lớp mờ (vầng sáng, mây, sương) – sẽ được làm mờ dần về 0 ở mép widget.
     *  soft = false: vẽ các chi tiết rõ nét (đĩa trăng, tia nắng, sao, mưa, tuyết, tia sét). */
    private class Ctx(val c: Canvas, val p: Paint, val soft: Boolean)

    private enum class Kind { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM }

    private fun kindFor(code: Int): Kind = when (code) {
        0 -> Kind.CLEAR
        1, 2 -> Kind.PARTLY
        3 -> Kind.CLOUDY
        45, 48 -> Kind.FOG
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Kind.RAIN
        71, 73, 75, 77, 85, 86 -> Kind.SNOW
        95, 96, 99 -> Kind.STORM
        else -> Kind.PARTLY
    }

    /** Cùng khung giờ với widget/app: 6h–17h59 là ban ngày (giờ Việt Nam). */
    fun isDaytimeNow(): Boolean {
        val h = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.HOUR_OF_DAY)
        return h in 6..17
    }

    // ---- Bộ nhớ đệm -----------------------------------------------------------------------------

    private const val WIDGET_MAX_PIXELS = 110_000f
    private const val PREVIEW_MAX_PIXELS = 600_000f
    private const val CACHE_MAX_ENTRIES = 4
    private const val CACHE_MAX_TOTAL_PIXELS = 1_100_000L

    private val cache = LinkedHashMap<String, Bitmap>(8, 0.75f, true)
    private val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private fun cacheGetOrBuild(key: String, build: () -> Bitmap?): Bitmap? = synchronized(cache) {
        val hit = cache[key]
        if (hit != null && !hit.isRecycled) {
            hit
        } else {
            val bmp = build()
            if (bmp != null) {
                cache[key] = bmp
                trimCache()
            }
            bmp
        }
    }

    /** Giữ tối đa vài Bitmap và tổng dung lượng nhỏ; bỏ cái lâu không dùng nhất. */
    private fun trimCache() {
        var total = 0L
        for (b in cache.values) total += b.width.toLong() * b.height.toLong()
        val iter = cache.entries.iterator()
        while ((cache.size > CACHE_MAX_ENTRIES || total > CACHE_MAX_TOTAL_PIXELS) && cache.size > 1 && iter.hasNext()) {
            val e = iter.next()
            total -= e.value.width.toLong() * e.value.height.toLong()
            iter.remove() // không recycle: Bitmap có thể còn đang được RemoteViews/GPU dùng
        }
    }

    // ---- API công khai (giữ nguyên chữ ký cũ) -----------------------------------------------------

    /**
     * Tạo Bitmap cho widget (đã bo góc, nền trong suốt). Bitmap được giới hạn ~110k pixel
     * để RemoteViews không bị quá tải (TransactionTooLarge).
     */
    fun createBitmap(
        widthDp: Float,
        heightDp: Float,
        density: Float,
        cornerDp: Float,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean,
        ambientWash: Boolean = true,
        bodyColor: Int? = null,
        effects: Boolean = true
    ): Bitmap? {
        if (widthDp <= 0f || heightDp <= 0f) return null
        val k = min(min(density, 2f), sqrt(WIDGET_MAX_PIXELS / (widthDp * heightDp)))
        val w = (widthDp * k).roundToInt().coerceAtLeast(8)
        val h = (heightDp * k).roundToInt().coerceAtLeast(8)
        val key = "w|$w|$h|${(k * 100f).roundToInt()}|$cornerDp|$weatherCode|$isDay|$lightBg|$ambientWash|$bodyColor|$effects"
        return cacheGetOrBuild(key) {
            renderBitmap(w, h, k, cornerDp, weatherCode, isDay, lightBg, ambientWash, bodyColor, effects)
        }
    }

    /**
     * Vẽ hiệu ứng lên canvas kích thước w x h (px) – dùng cho khung xem trước trong app.
     * u = số px / 1dp. Không clip bo góc ở đây (nơi gọi tự clip).
     * Cảnh được vẽ vào Bitmap đệm 1 lần rồi chỉ "dán" lại ở các lần vẽ sau => rất nhẹ.
     */
    fun draw(
        c: Canvas,
        w: Float,
        h: Float,
        u: Float,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean,
        ambientWash: Boolean = true
    ) {
        if (w <= 0f || h <= 0f || u <= 0f) return
        val wDp = w / u
        val hDp = h / u
        val k = min(u, sqrt(PREVIEW_MAX_PIXELS / (wDp * hDp)))
        val bw = (wDp * k).roundToInt().coerceAtLeast(8)
        val bh = (hDp * k).roundToInt().coerceAtLeast(8)
        val key = "p|$bw|$bh|${(k * 100f).roundToInt()}|$weatherCode|$isDay|$lightBg|$ambientWash"
        val bmp = cacheGetOrBuild(key) {
            renderBitmap(bw, bh, k, null, weatherCode, isDay, lightBg, ambientWash, null, true)
        } ?: return
        c.drawBitmap(bmp, null, RectF(0f, 0f, w, h), blitPaint)
    }

    // ---------------------------------------------------------------------------------------------

    /** Vẽ cảnh vào một Bitmap trong suốt mới. cornerDp != null => xoá phần ngoài góc bo (widget). */
    private fun renderBitmap(
        w: Int,
        h: Int,
        k: Float,
        cornerDp: Float?,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean,
        ambientWash: Boolean,
        bodyColor: Int?,
        effects: Boolean
    ): Bitmap? {
        return try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            render(canvas, w.toFloat(), h.toFloat(), k, weatherCode, isDay, lightBg, ambientWash, bodyColor, effects)
            if (cornerDp != null) {
                // Xoá phần nằm ngoài góc bo (DST_OUT với vùng bên ngoài hình chữ nhật bo góc), có khử răng cưa
                val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                    color = Color.BLACK
                }
                val outside = Path().apply {
                    addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerDp * k, cornerDp * k, Path.Direction.CW)
                    fillType = Path.FillType.INVERSE_WINDING
                }
                canvas.drawPath(outside, mask)
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    /** Chỉ gọi với Bitmap trong suốt mới tinh (nên không cần saveLayer). */
    private fun render(
        c: Canvas,
        w: Float,
        h: Float,
        u: Float,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean,
        ambientWash: Boolean,
        bodyColor: Int?,
        effects: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        if (effects) {
            // Lượt 1: lớp mờ (vầng sáng, mây, sương) -> làm mờ dần về 0 ở 4 mép để không lộ viền khung
            scene(Ctx(c, paint, true), w, h, u, weatherCode, isDay, lightBg, ambientWash)
            featherEdges(c, paint, w, h, 40f * u)
        }

        // Nền "theo màu chủ đề": vẽ xuống DƯỚI mọi thứ đã vẽ (không bị làm mờ ở mép)
        if (bodyColor != null) drawThemeBody(c, paint, w, h, bodyColor)

        if (effects) {
            // Lượt 2: chi tiết rõ nét (đĩa trăng, tia nắng, sao, mưa, tuyết, tia sét)
            scene(Ctx(c, paint, false), w, h, u, weatherCode, isDay, lightBg, ambientWash)
        }
        paint.shader = null
        paint.xfermode = null
    }

    /**
     * Lớp phủ màu chủ đề cho nền widget: màu chủ đề đã làm tối, đổ chéo từ trên-trái xuống dưới-phải.
     * Nằm trên nền kính tối của drawable nên vẫn giữ độ trong; chữ trắng luôn đọc được.
     */
    private fun drawThemeBody(c: Canvas, p: Paint, w: Float, h: Float, accent: Int) {
        p.style = Paint.Style.FILL
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER)
        p.shader = LinearGradient(
            0f, 0f, w, h,
            argb(0.40f, shade(accent, -0.20f)),
            argb(0.36f, shade(accent, -0.55f)),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.xfermode = null
    }

    // ---------------------------------------------------------------------------------------------

    private fun argb(alpha: Float, rgb: Int): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), Color.red(rgb), Color.green(rgb), Color.blue(rgb))

    /** f > 0: pha thêm trắng (sáng hơn); f < 0: pha thêm đen (tối hơn). */
    private fun shade(rgb: Int, f: Float): Int {
        val target = if (f >= 0f) 255 else 0
        val m = abs(f).coerceIn(0f, 1f)
        val r = (Color.red(rgb) + (target - Color.red(rgb)) * m).toInt()
        val g = (Color.green(rgb) + (target - Color.green(rgb)) * m).toInt()
        val b = (Color.blue(rgb) + (target - Color.blue(rgb)) * m).toInt()
        return Color.rgb(r, g, b)
    }

    private class Pal(val light: Boolean) {
        val sun = if (light) 0xFFFFA000.toInt() else 0xFFFFC83D.toInt()
        val moon = if (light) 0xFF6366F1.toInt() else 0xFFDCE8FF.toInt()
        val star = if (light) 0xFF6366F1.toInt() else 0xFFFFFFFF.toInt()
        val cloud = if (light) 0xFF64748B.toInt() else 0xFFE2E8F0.toInt()
        val darkCloud = if (light) 0xFF475569.toInt() else 0xFF9FB3C8.toInt()
        val rain = if (light) 0xFF2563EB.toInt() else 0xFFBFE3FF.toInt()
        val snow = if (light) 0xFF60A5FA.toInt() else 0xFFFFFFFF.toInt()
        val fog = if (light) 0xFF94A3B8.toInt() else 0xFFFFFFFF.toInt()
        val tint = if (light) 0xFF64748B.toInt() else 0xFF0B1220.toInt()
        val bolt = if (light) 0xFFF59E0B.toInt() else 0xFFFFE680.toInt()

        // Màu "không khí" quanh góc widget, đổi theo thời tiết
        val skyBlue = if (light) 0xFF3B82F6.toInt() else 0xFF4FA3FF.toInt()
        val amber = if (light) 0xFFF59E0B.toInt() else 0xFFFFB347.toInt()
        val nightBlue = if (light) 0xFF6366F1.toInt() else 0xFF4F8CFF.toInt()
        val nightViolet = 0xFF8B5CF6.toInt()
        val steel = if (light) 0xFF3B82F6.toInt() else 0xFF5B8DEF.toInt()
        val deepBlue = if (light) 0xFF1D4ED8.toInt() else 0xFF3B5BDB.toInt()
        val storm = if (light) 0xFF6D28D9.toInt() else 0xFF7C5CFF.toInt()
        val ice = if (light) 0xFF38BDF8.toInt() else 0xFFBFE9FF.toInt()
    }

    /** Làm trong suốt dần về mép: alpha lớp hiện tại giảm tới 0 trong khoảng f px tính từ mép. */
    private fun featherEdges(c: Canvas, p: Paint, w: Float, h: Float, f: Float) {
        val colors = intArrayOf(0xFF000000.toInt(), 0x73000000, 0x00000000)
        val stops = floatArrayOf(0f, 0.5f, 1f)
        p.style = Paint.Style.FILL
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        p.shader = LinearGradient(0f, 0f, f, 0f, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f, h, p)
        p.shader = LinearGradient(w, 0f, w - f, 0f, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(w - f, 0f, w, h, p)
        p.shader = LinearGradient(0f, 0f, 0f, f, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, f, p)
        p.shader = LinearGradient(0f, h, 0f, h - f, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, h - f, w, h, p)
        p.shader = null
        p.xfermode = null
    }

    private fun scene(
        x: Ctx,
        w: Float,
        h: Float,
        u: Float,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean,
        ambientWash: Boolean
    ) {
        val pal = Pal(lightBg)
        val kind = kindFor(weatherCode)
        val rnd = Random(weatherCode * 31 + if (isDay) 1 else 2)
        val areaDp = (w / u) * (h / u)

        // Nền trong suốt thì không phủ màu "không khí" (tránh lộ khung widget trên hình nền)
        if (ambientWash) ambient(x, w, h, kind, isDay, pal)

        when (kind) {
            Kind.CLEAR -> {
                if (isDay) sun(x, w, w * 0.77f, h * 0.25f, h, u, pal, 1f)
                else {
                    moon(x, w, w * 0.77f, h * 0.25f, h, u, pal, 1f)
                    stars(x, w, h, u, pal, rnd, 16)
                    glints(x, w, h, u, pal.star, rnd, 3, 0.60f)
                }
            }
            Kind.PARTLY -> {
                if (isDay) sun(x, w, w * 0.80f, h * 0.23f, h, u, pal, 0.8f)
                else {
                    moon(x, w, w * 0.80f, h * 0.23f, h, u, pal, 0.85f)
                    stars(x, w, h, u, pal, rnd, 8)
                    glints(x, w, h, u, pal.star, rnd, 2, 0.50f)
                }
                cloud(x, w * 0.72f, h * 0.30f, h * 0.20f, pal.cloud, 0.20f)
                cloud(x, w * 0.30f, h * 0.10f, h * 0.14f, pal.cloud, 0.12f)
            }
            Kind.CLOUDY -> {
                skyTint(x, w, h, pal, 0.20f)
                cloud(x, w * 0.20f, h * 0.10f, h * 0.20f, pal.cloud, 0.20f)
                cloud(x, w * 0.55f, h * 0.04f, h * 0.24f, pal.cloud, 0.22f)
                cloud(x, w * 0.86f, h * 0.18f, h * 0.20f, pal.cloud, 0.20f)
                cloud(x, w * 0.42f, h * 0.30f, h * 0.15f, pal.cloud, 0.12f)
            }
            Kind.FOG -> {
                val ys = floatArrayOf(0.22f, 0.42f, 0.62f, 0.82f)
                val xs = floatArrayOf(0.30f, 0.72f, 0.40f, 0.78f)
                for (i in ys.indices) {
                    puff(x, w * xs[i], h * ys[i], h * 0.28f, pal.fog, 0.15f, 3.6f)
                }
                // Hai dải sương mỏng, rộng, tạo cảm giác lớp sương trôi ngang
                puff(x, w * 0.50f, h * 0.34f, h * 0.20f, pal.fog, 0.10f, 8f)
                puff(x, w * 0.45f, h * 0.70f, h * 0.20f, pal.fog, 0.10f, 8f)
            }
            Kind.RAIN -> {
                skyTint(x, w, h, pal, 0.26f)
                rainClouds(x, w, h, pal)
                val n = when (weatherCode) {
                    51, 53, 55, 56, 57 -> areaDp / 1700f
                    65, 67, 82 -> areaDp / 650f
                    else -> areaDp / 1000f
                }
                rainStreaks(x, w, h, u, pal, rnd, n.toInt())
            }
            Kind.SNOW -> {
                skyTint(x, w, h, pal, 0.14f)
                cloud(x, w * 0.25f, h * 0.06f, h * 0.20f, pal.cloud, 0.16f)
                cloud(x, w * 0.70f, h * 0.04f, h * 0.22f, pal.cloud, 0.16f)
                snowFlakes(x, w, h, u, pal, rnd, (areaDp / 1100f).toInt())
                glints(x, w, h, u, pal.snow, rnd, 2, 0.55f)
            }
            Kind.STORM -> {
                skyTint(x, w, h, pal, 0.34f)
                rainClouds(x, w, h, pal)
                rainStreaks(x, w, h, u, pal, rnd, (areaDp / 1100f).toInt())
                lightning(x, w * 0.52f, h * 0.06f, h * 0.52f, pal, u)
            }
        }
    }

    // ---- Các khối vẽ cơ bản ---------------------------------------------------------------------

    /** Một đốm mềm (gradient tròn mờ dần), sx > 1 để kéo giãn thành elip ngang. */
    private fun puff(
        x: Ctx, cx: Float, cy: Float, r: Float,
        rgb: Int, alpha: Float, sx: Float = 1f
    ) {
        if (!x.soft) return
        val c = x.c
        val p = x.p
        p.shader = RadialGradient(
            0f, 0f, r,
            intArrayOf(argb(alpha, rgb), argb(alpha * 0.6f, rgb), argb(0f, rgb)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.translate(cx, cy)
        c.scale(sx, 1f)
        c.drawCircle(0f, 0f, r, p)
        c.restore()
        p.shader = null
    }

    /**
     * "Không khí" của cảnh: 2 vầng màu rất nhẹ ở góc trên-trái và dưới-phải, đổi màu theo thời tiết
     * (đêm quang: xanh tím; mưa: xanh thép; giông: tím đậm; nắng: xanh trời + hổ phách...).
     */
    private fun ambient(x: Ctx, w: Float, h: Float, kind: Kind, isDay: Boolean, pal: Pal) {
        if (!x.soft) return
        var tl = pal.skyBlue
        var br = pal.amber
        var aTl = 0.10f
        var aBr = 0.08f
        when (kind) {
            Kind.CLEAR, Kind.PARTLY -> {
                val k = if (kind == Kind.CLEAR) 1f else 0.8f
                if (isDay) {
                    tl = pal.skyBlue; br = pal.amber
                    aTl = 0.10f * k; aBr = 0.08f * k
                } else {
                    tl = pal.nightBlue; br = pal.nightViolet
                    aTl = 0.10f * k; aBr = 0.18f * k
                }
            }
            Kind.CLOUDY -> { tl = pal.cloud; br = pal.darkCloud; aTl = 0.10f; aBr = 0.08f }
            Kind.FOG -> { tl = pal.fog; br = pal.fog; aTl = 0.07f; aBr = 0.05f }
            Kind.RAIN -> { tl = pal.steel; br = pal.deepBlue; aTl = 0.12f; aBr = 0.12f }
            Kind.SNOW -> { tl = pal.ice; br = pal.ice; aTl = 0.12f; aBr = 0.08f }
            Kind.STORM -> { tl = pal.storm; br = pal.deepBlue; aTl = 0.14f; aBr = 0.16f }
        }
        puff(x, w * 0.20f, h * 0.18f, h * 0.95f, tl, aTl, 1.8f)
        puff(x, w * 0.82f, h * 0.88f, h * 0.90f, br, aBr, 1.8f)
    }

    /**
     * Đám mây mềm gồm 5 đốm chồng nhau + bụng mây hơi tối ở dưới + đỉnh mây hơi sáng ở trên
     * để có cảm giác khối. s ≈ nửa chiều cao đám mây.
     */
    private fun cloud(x: Ctx, cx: Float, cy: Float, s: Float, rgb: Int, alpha: Float) {
        if (!x.soft) return
        // Bụng mây
        puff(x, cx - 0.10f * s, cy + 0.55f * s, 0.80f * s, shade(rgb, -0.35f), alpha * 0.55f, 1.7f)
        // Thân mây
        puff(x, cx - 0.9f * s, cy + 0.15f * s, 0.65f * s, rgb, alpha)
        puff(x, cx - 0.35f * s, cy - 0.15f * s, 0.85f * s, rgb, alpha)
        puff(x, cx + 0.30f * s, cy - 0.25f * s, 0.95f * s, rgb, alpha)
        puff(x, cx + 0.95f * s, cy + 0.05f * s, 0.70f * s, rgb, alpha)
        puff(x, cx + 0.05f * s, cy + 0.25f * s, 0.80f * s, rgb, alpha)
        // Đỉnh mây sáng
        puff(x, cx + 0.20f * s, cy - 0.50f * s, 0.62f * s, shade(rgb, 0.5f), alpha * 0.70f, 1.3f)
    }

    private fun rainClouds(x: Ctx, w: Float, h: Float, pal: Pal) {
        cloud(x, w * 0.16f, h * 0.06f, h * 0.20f, pal.darkCloud, 0.22f)
        cloud(x, w * 0.50f, h * 0.00f, h * 0.24f, pal.darkCloud, 0.24f)
        cloud(x, w * 0.84f, h * 0.07f, h * 0.21f, pal.darkCloud, 0.22f)
    }

    /** Lớp phủ mờ từ trên xuống để tạo cảm giác trời âm u. */
    private fun skyTint(x: Ctx, w: Float, h: Float, pal: Pal, alpha: Float) {
        if (!x.soft) return
        val c = x.c
        val p = x.p
        p.shader = LinearGradient(
            0f, 0f, 0f, h * 0.9f,
            argb(alpha, pal.tint), argb(0f, pal.tint),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
    }

    private fun sun(x: Ctx, w: Float, cx: Float, cy: Float, h: Float, u: Float, pal: Pal, strength: Float) {
        val c = x.c
        val p = x.p
        val reach = min(min(cx, w - cx), min(cy, h - cy)) * 1.3f
        puff(x, cx, cy, min(h * 0.95f, reach), pal.sun, 0.26f * strength)
        puff(x, cx, cy, min(h * 0.42f, reach), pal.sun, 0.42f * strength)
        if (x.soft) return

        // Tia nắng: xen kẽ tia dài (rõ) và tia ngắn (mờ)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.5f * u
        val r1 = h * 0.26f
        val rLong = h * 0.42f
        val rShort = h * 0.35f
        val fade = 28f * u
        for (i in 0 until 16) {
            val a = (2.0 * PI * i / 16.0).toFloat()
            val isLong = i % 2 == 0
            val r2 = if (isLong) rLong else rShort
            val tx = cx + cos(a) * r2
            val ty = cy + sin(a) * r2
            // Tia nào gần mép widget thì mờ dần, tia ra ngoài khung thì bỏ -> không bị cắt cụt
            val edge = min(min(tx, w - tx), min(ty, h - ty))
            val k = (edge / fade).coerceIn(0f, 1f)
            if (k <= 0f) continue
            p.color = argb((if (isLong) 0.22f else 0.13f) * strength * k, pal.sun)
            c.drawLine(cx + cos(a) * r1, cy + sin(a) * r1, tx, ty, p)
        }
        // Vòng sáng mảnh quanh mặt trời
        p.strokeWidth = 1f * u
        p.color = argb(0.10f * strength, pal.sun)
        c.drawCircle(cx, cy, h * 0.205f, p)
        p.style = Paint.Style.FILL

        // Lõi mặt trời: tâm sáng trắng ấm, mờ dần ra rìa
        val coreR = h * 0.15f
        p.shader = RadialGradient(
            cx, cy, coreR,
            intArrayOf(
                argb(0.80f * strength, shade(pal.sun, 0.55f)),
                argb(0.58f * strength, pal.sun),
                argb(0f, pal.sun)
            ),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, coreR, p)
        p.shader = null
    }

    private fun moon(x: Ctx, w: Float, cx: Float, cy: Float, h: Float, u: Float, pal: Pal, strength: Float) {
        val c = x.c
        val p = x.p
        val reach = min(min(cx, w - cx), min(cy, h - cy)) * 1.3f
        puff(x, cx, cy, min(h * 0.80f, reach), pal.moon, 0.20f * strength)
        puff(x, cx, cy, min(h * 0.34f, reach), pal.moon, 0.14f * strength)
        if (x.soft) return
        val r = h * 0.15f
        p.style = Paint.Style.FILL

        // Phần tối của mặt trăng (ánh đất) – chỉ thấy mờ mờ
        p.color = argb(0.07f * strength, pal.moon)
        c.drawCircle(cx, cy, r, p)

        // Lưỡi liềm: sáng nhất ở phần dày (dưới-trái), nhạt dần về hai đầu nhọn
        val outer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val inner = Path().apply { addCircle(cx + r * 0.55f, cy - r * 0.25f, r * 0.88f, Path.Direction.CW) }
        val crescent = Path()
        crescent.op(outer, inner, Path.Op.DIFFERENCE)
        p.shader = LinearGradient(
            cx - r * 0.9f, cy + r * 0.6f, cx + r * 0.6f, cy - r * 0.9f,
            argb(0.80f * strength, shade(pal.moon, 0.35f)),
            argb(0.34f * strength, pal.moon),
            Shader.TileMode.CLAMP
        )
        c.drawPath(crescent, p)
        p.shader = null
    }

    private fun stars(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        if (x.soft) return
        val c = x.c
        val p = x.p
        p.style = Paint.Style.FILL

        // Sao nhỏ li ti
        repeat(n) {
            val sx = rnd.nextFloat() * w
            val sy = rnd.nextFloat() * h * 0.7f
            val r = (0.6f + rnd.nextFloat() * 0.9f) * u
            p.color = argb(0.22f + rnd.nextFloat() * 0.45f, pal.star)
            c.drawCircle(sx, sy, r, p)
        }

        // Vài ngôi sao sáng hơn, có quầng mềm
        repeat((n / 5).coerceIn(1, 3)) {
            val sx = rnd.nextFloat() * w
            val sy = rnd.nextFloat() * h * 0.6f
            val r = (1.2f + rnd.nextFloat() * 0.8f) * u
            p.shader = RadialGradient(
                sx, sy, r * 4.5f,
                argb(0.30f, pal.star), argb(0f, pal.star),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sy, r * 4.5f, p)
            p.shader = null
            p.color = argb(0.85f, pal.star)
            c.drawCircle(sx, sy, r, p)
        }
    }

    /** Ngôi sao lấp lánh 4 cánh (hình thoi lõm). */
    private fun sparkle(c: Canvas, p: Paint, cx: Float, cy: Float, r: Float, rgb: Int, alpha: Float) {
        val k = r * 0.18f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + k, cy - k, cx + r, cy)
            quadTo(cx + k, cy + k, cx, cy + r)
            quadTo(cx - k, cy + k, cx - r, cy)
            quadTo(cx - k, cy - k, cx, cy - r)
            close()
        }
        p.style = Paint.Style.FILL
        p.shader = null
        p.color = argb(alpha, rgb)
        c.drawPath(path, p)
    }

    /**
     * Vài điểm lấp lánh đặt ở khoảng trống giữa widget (tránh khu vực chữ). count tối đa 3.
     */
    private fun glints(x: Ctx, w: Float, h: Float, u: Float, rgb: Int, rnd: Random, count: Int, alpha: Float) {
        if (x.soft) return
        val c = x.c
        val p = x.p
        val ax = floatArrayOf(0.47f, 0.57f, 0.41f)
        val ay = floatArrayOf(0.16f, 0.47f, 0.60f)
        for (i in 0 until count.coerceIn(0, 3)) {
            val gx = (ax[i] + (rnd.nextFloat() - 0.5f) * 0.06f) * w
            val gy = (ay[i] + (rnd.nextFloat() - 0.5f) * 0.06f) * h
            val r = (3.2f + rnd.nextFloat() * 2.2f) * u
            p.style = Paint.Style.FILL
            p.shader = RadialGradient(
                gx, gy, r * 2.2f,
                argb(alpha * 0.35f, rgb), argb(0f, rgb),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(gx, gy, r * 2.2f, p)
            p.shader = null
            sparkle(c, p, gx, gy, r, rgb, alpha)
        }
    }

    /** Mưa: hạt xa (mảnh, ngắn, mờ) + hạt gần (dài, sáng hơn); mỗi hạt sáng dần về phía đầu. */
    private fun rainStreaks(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        if (x.soft) return
        val c = x.c
        val p = x.p
        p.style = Paint.Style.STROKE
        repeat(n.coerceAtLeast(8)) { i ->
            val near = i % 4 == 0
            val px = rnd.nextFloat() * w * 1.1f
            val py = rnd.nextFloat() * h
            val len = (if (near) 12f + rnd.nextFloat() * 8f else 6f + rnd.nextFloat() * 6f) * u
            val a = if (near) 0.22f + rnd.nextFloat() * 0.30f else 0.08f + rnd.nextFloat() * 0.16f
            p.strokeWidth = (if (near) 1.3f else 0.9f) * u
            val dx = -len * 0.25f
            val dy = len
            val mx = px + dx * 0.55f
            val my = py + dy * 0.55f
            // Đuôi mờ
            p.strokeCap = Paint.Cap.BUTT
            p.color = argb(a * 0.30f, pal.rain)
            c.drawLine(px, py, mx, my, p)
            // Đầu sáng
            p.strokeCap = Paint.Cap.ROUND
            p.color = argb(a, pal.rain)
            c.drawLine(mx, my, px + dx, py + dy, p)
        }
        p.style = Paint.Style.FILL
    }

    /** Tuyết: hạt xa nhỏ mờ + hạt gần lớn hơn, có quầng sáng mềm. */
    private fun snowFlakes(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        if (x.soft) return
        val c = x.c
        val p = x.p
        p.style = Paint.Style.FILL
        repeat(n.coerceAtLeast(10)) { i ->
            val near = i % 5 == 0
            val px = rnd.nextFloat() * w
            val py = rnd.nextFloat() * h
            val r = (if (near) 1.6f + rnd.nextFloat() * 1.2f else 0.7f + rnd.nextFloat() * 0.9f) * u
            val a = if (near) 0.55f + rnd.nextFloat() * 0.35f else 0.25f + rnd.nextFloat() * 0.35f
            if (near) {
                p.shader = RadialGradient(
                    px, py, r * 2.6f,
                    argb(a * 0.35f, pal.snow), argb(0f, pal.snow),
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(px, py, r * 2.6f, p)
                p.shader = null
            }
            p.color = argb(a, pal.snow)
            c.drawCircle(px, py, r, p)
        }
    }

    private fun lightning(x: Ctx, bx: Float, y: Float, size: Float, pal: Pal, u: Float) {
        val c = x.c
        val p = x.p
        puff(x, bx, y + size * 0.4f, size * 0.7f, pal.bolt, 0.14f)
        puff(x, bx, y + size * 0.3f, size * 0.35f, pal.bolt, 0.10f)
        if (x.soft) return
        val bolt = Path().apply {
            moveTo(bx + size * 0.18f, y)
            lineTo(bx - size * 0.10f, y + size * 0.28f)
            lineTo(bx + size * 0.02f, y + size * 0.28f)
            lineTo(bx - size * 0.12f, y + size * 0.62f)
            lineTo(bx + size * 0.20f, y + size * 0.22f)
            lineTo(bx + size * 0.08f, y + size * 0.22f)
            close()
        }
        // Quầng sáng viền ngoài
        p.style = Paint.Style.STROKE
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = 2.5f * u
        p.color = argb(0.10f, pal.bolt)
        c.drawPath(bolt, p)
        // Thân tia sét: sáng ở đầu, nhạt dần xuống đuôi
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            bx, y, bx, y + size * 0.62f,
            argb(0.65f, shade(pal.bolt, 0.4f)), argb(0.25f, pal.bolt),
            Shader.TileMode.CLAMP
        )
        c.drawPath(bolt, p)
        p.shader = null
    }
}
