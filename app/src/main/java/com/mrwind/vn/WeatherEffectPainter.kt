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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lớp hiệu ứng thời tiết TĨNH (vẽ 1 lần, không animation => không tốn pin).
 * Dùng chung cho widget (vẽ ra Bitmap nhỏ) và cho khung xem trước trong app (vẽ thẳng lên Canvas).
 *
 * Tất cả kích thước tính theo dp, nhân với `u` (số px trên 1 dp).
 * Chỉ dùng gradient/đường/hình tròn => chạy tốt cả canvas phần cứng lẫn phần mềm.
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
        lightBg: Boolean
    ): Bitmap? {
        if (widthDp <= 0f || heightDp <= 0f) return null
        val maxPixels = 110_000f
        val k = min(min(density, 2f), sqrt(maxPixels / (widthDp * heightDp)))
        val w = (widthDp * k).roundToInt().coerceAtLeast(8)
        val h = (heightDp * k).roundToInt().coerceAtLeast(8)
        return try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val layer = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
            draw(canvas, w.toFloat(), h.toFloat(), k, weatherCode, isDay, lightBg)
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
            canvas.restoreToCount(layer)
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    // ---------------------------------------------------------------------------------------------

    private fun argb(alpha: Float, rgb: Int): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), Color.red(rgb), Color.green(rgb), Color.blue(rgb))

    private class Pal(light: Boolean) {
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
    }

    /**
     * Vẽ hiệu ứng lên canvas kích thước w x h (px). u = số px / 1dp.
     * Không clip bo góc ở đây (nơi gọi tự clip).
     */
    fun draw(
        c: Canvas,
        w: Float,
        h: Float,
        u: Float,
        weatherCode: Int,
        isDay: Boolean,
        lightBg: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Lượt 1: lớp mờ (vầng sáng, mây, sương) -> làm mờ dần về 0 ở 4 mép để không lộ viền khung
        val layer = c.saveLayer(0f, 0f, w, h, null)
        scene(Ctx(c, paint, true), w, h, u, weatherCode, isDay, lightBg)
        featherEdges(c, paint, w, h, 40f * u)
        c.restoreToCount(layer)

        // Lượt 2: chi tiết rõ nét (đĩa trăng, tia nắng, sao, mưa, tuyết, tia sét)
        scene(Ctx(c, paint, false), w, h, u, weatherCode, isDay, lightBg)
        paint.shader = null
        paint.xfermode = null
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
        lightBg: Boolean
    ) {
        val pal = Pal(lightBg)
        val kind = kindFor(weatherCode)
        val rnd = Random(weatherCode * 31 + if (isDay) 1 else 2)
        val areaDp = (w / u) * (h / u)

        when (kind) {
            Kind.CLEAR -> {
                if (isDay) sun(x, w, w * 0.77f, h * 0.25f, h, u, pal, 1f)
                else {
                    moon(x, w, w * 0.77f, h * 0.25f, h, u, pal, 1f)
                    stars(x, w, h, u, pal, rnd, 16)
                }
            }
            Kind.PARTLY -> {
                if (isDay) sun(x, w, w * 0.80f, h * 0.23f, h, u, pal, 0.8f)
                else {
                    moon(x, w, w * 0.80f, h * 0.23f, h, u, pal, 0.85f)
                    stars(x, w, h, u, pal, rnd, 8)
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
            }
            Kind.STORM -> {
                skyTint(x, w, h, pal, 0.34f)
                rainClouds(x, w, h, pal)
                rainStreaks(x, w, h, u, pal, rnd, (areaDp / 1100f).toInt())
                lightning(x, w * 0.52f, h * 0.06f, h * 0.52f, pal)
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

    /** Đám mây mềm gồm 5 đốm chồng nhau; s ≈ nửa chiều cao đám mây. */
    private fun cloud(x: Ctx, cx: Float, cy: Float, s: Float, rgb: Int, alpha: Float) {
        val c = x.c
        val p = x.p
        puff(x, cx - 0.9f * s, cy + 0.15f * s, 0.65f * s, rgb, alpha)
        puff(x, cx - 0.35f * s, cy - 0.15f * s, 0.85f * s, rgb, alpha)
        puff(x, cx + 0.30f * s, cy - 0.25f * s, 0.95f * s, rgb, alpha)
        puff(x, cx + 0.95f * s, cy + 0.05f * s, 0.70f * s, rgb, alpha)
        puff(x, cx + 0.05f * s, cy + 0.25f * s, 0.80f * s, rgb, alpha)
    }

    private fun rainClouds(x: Ctx, w: Float, h: Float, pal: Pal) {
        val c = x.c
        val p = x.p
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
        // Tia nắng
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.6f * u
        val r1 = h * 0.26f
        val r2 = h * 0.40f
        val fade = 28f * u
        for (i in 0 until 14) {
            val a = (2.0 * PI * i / 14.0).toFloat()
            val tx = cx + cos(a) * r2
            val ty = cy + sin(a) * r2
            // Tia nào gần mép widget thì mờ dần, tia ra ngoài khung thì bỏ -> không bị cắt cụt
            val edge = min(min(tx, w - tx), min(ty, h - ty))
            val k = (edge / fade).coerceIn(0f, 1f)
            if (k <= 0f) continue
            p.color = argb(0.20f * strength * k, pal.sun)
            c.drawLine(cx + cos(a) * r1, cy + sin(a) * r1, tx, ty, p)
        }
        p.style = Paint.Style.FILL
        // Lõi mặt trời
        p.color = argb(0.55f * strength, pal.sun)
        c.drawCircle(cx, cy, h * 0.12f, p)
    }

    private fun moon(x: Ctx, w: Float, cx: Float, cy: Float, h: Float, u: Float, pal: Pal, strength: Float) {
        val c = x.c
        val p = x.p
        val reach = min(min(cx, w - cx), min(cy, h - cy)) * 1.3f
        puff(x, cx, cy, min(h * 0.80f, reach), pal.moon, 0.20f * strength)
        if (x.soft) return
        val r = h * 0.15f
        val outer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val inner = Path().apply { addCircle(cx + r * 0.55f, cy - r * 0.25f, r * 0.88f, Path.Direction.CW) }
        val crescent = Path()
        crescent.op(outer, inner, Path.Op.DIFFERENCE)
        p.style = Paint.Style.FILL
        p.color = argb(0.60f * strength, pal.moon)
        c.drawPath(crescent, p)
    }

    private fun stars(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        val c = x.c
        if (x.soft) return
        val p = x.p
        p.style = Paint.Style.FILL
        repeat(n) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h * 0.7f
            val r = (0.6f + rnd.nextFloat() * 0.9f) * u
            p.color = argb(0.25f + rnd.nextFloat() * 0.5f, pal.star)
            c.drawCircle(x, y, r, p)
        }
    }

    private fun rainStreaks(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        val c = x.c
        if (x.soft) return
        val p = x.p
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1.1f * u
        repeat(n.coerceAtLeast(8)) {
            val x = rnd.nextFloat() * w * 1.1f
            val y = rnd.nextFloat() * h
            val len = (8f + rnd.nextFloat() * 8f) * u
            p.color = argb(0.12f + rnd.nextFloat() * 0.26f, pal.rain)
            c.drawLine(x, y, x - len * 0.25f, y + len, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun snowFlakes(x: Ctx, w: Float, h: Float, u: Float, pal: Pal, rnd: Random, n: Int) {
        val c = x.c
        if (x.soft) return
        val p = x.p
        p.style = Paint.Style.FILL
        repeat(n.coerceAtLeast(10)) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val r = (0.9f + rnd.nextFloat() * 1.6f) * u
            p.color = argb(0.35f + rnd.nextFloat() * 0.45f, pal.snow)
            c.drawCircle(x, y, r, p)
        }
    }

    private fun lightning(x: Ctx, bx: Float, y: Float, size: Float, pal: Pal) {
        val c = x.c
        val p = x.p
        puff(x, bx, y + size * 0.4f, size * 0.7f, pal.bolt, 0.14f)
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
        p.style = Paint.Style.FILL
        p.color = argb(0.38f, pal.bolt)
        c.drawPath(bolt, p)
    }
}
