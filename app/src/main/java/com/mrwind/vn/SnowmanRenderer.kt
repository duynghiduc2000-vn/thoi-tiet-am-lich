package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
// Kiểu "Người tuyết" (khung 4x2): kính khói tối; giờ serif đậm; địa điểm + chip âm lịch + vòng nhiệt độ đều là kính
// nhấn màu chủ đề (loang màu bằng setColorFilter, giống ô ngày dương của Bento); người tuyết + chồng quà, hạt tuyết rơi
// và vầng đèn tỏa sau người tuyết vẽ bằng code (màu mũ / khăn / mũi / vầng đèn theo màu chủ đề).
// Trong suốt: chỉ bỏ nền kính w_root, mọi hình vẽ (ImageView riêng) vẫn giữ nguyên.
// =====================================================================================
object SnowmanRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_snowman

    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()
    private const val LIGHT_PRIMARY = 0xFFF6F0E2.toInt()
    private const val LIGHT_SECONDARY = 0xFFB8B0A0.toInt()

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val style = WidgetStyle.SNOWMAN
        val accent = AppPrefs.getWidgetAccentColor(context)
        // Nền kính chỉ ở w_root: Trong suốt bỏ nền này, các ImageView hình vẽ bên dưới không bị ảnh hưởng
        applyWidgetBackground(context, views, style, R.drawable.bg_w_snowman_card)

        val transparent = WidgetBgPrefs.isTransparent(context, style)
        val dark = WidgetBgPrefs.isToneTouched(context, style) && transparent && WidgetBgPrefs.isDarkText(context, style)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY

        // Hình vẽ: vầng đèn + tuyết (phía sau), người tuyết + quà, vòng nét đứt quanh nhiệt độ
        views.setImageViewBitmap(R.id.w_snow_back, SnowmanArt.backdrop(accent, dark))
        views.setImageViewBitmap(R.id.w_snow_art, SnowmanArt.scene(accent, dark))
        views.setImageViewBitmap(R.id.w_snow_ring, SnowmanArt.ring(accent))

        // Địa điểm: ghim + tên màu chủ đề
        views.setInt(R.id.w_snow_pin, "setColorFilter", accent)
        views.setTextViewText(R.id.w_loc, d.location)
        views.setTextColor(R.id.w_loc, accent)

        // Giờ (TextClock tự chạy, serif đậm) + ngày dương
        views.setTextColor(R.id.w_clock, primary)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth} tháng ${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)

        // Chip âm lịch: kính + loang màu chủ đề
        views.setInt(R.id.w_snow_chip_tint, "setColorFilter", accent)
        views.setInt(R.id.w_snow_chip_tint, "setImageAlpha", 120)
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth} Âm lịch")
        views.setTextColor(R.id.w_lunar_line, primary)

        // Vòng nhiệt độ: kính + loang màu chủ đề
        views.setInt(R.id.w_snow_orb_tint, "setColorFilter", accent)
        views.setInt(R.id.w_snow_orb_tint, "setImageAlpha", 215)
        views.setTextViewText(R.id.w_temp, d.temp)
        views.setTextColor(R.id.w_temp, primary)
    }
}

/**
 * Toàn bộ hình vẽ của "Người tuyết". Mọi bitmap đều tối ưu để RemoteViews không vượt giới hạn bộ nhớ (< ~1,5 MB mỗi ảnh).
 * Tọa độ trong [scene] lấy theo ảnh mẫu (vùng bên phải 528x522 bắt đầu tại (600,118)) rồi tự co theo kích thước bitmap.
 */
internal object SnowmanArt {

    private fun alpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)

    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
    )

    /** Người tuyết + chồng quà. Bitmap ~1:1 (khớp nửa phải widget), neo góc dưới phải bằng scaleType fitEnd. */
    fun scene(accent: Int, dark: Boolean, w: Int = 560): Bitmap {
        val k = w / 528f
        val h = (522f * k).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        fun x(v: Float) = (v - 600f) * k
        fun y(v: Float) = (v - 118f) * k
        fun s(v: Float) = v * k
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val hatBand = mix(accent, Color.WHITE, 0.72f)   // vành mũ + cục bông
        val scarfLight = mix(accent, Color.WHITE, 0.55f) // sọc khăn
        val ink = 0xFF1A1D26.toInt()

        fun oval(l: Float, t: Float, r: Float, b: Float, color: Int) {
            p.shader = null; p.style = Paint.Style.FILL; p.color = color
            cv.drawOval(RectF(x(l), y(t), x(r), y(b)), p)
        }
        fun disc(cx: Float, cy: Float, r: Float, color: Int) {
            p.shader = null; p.style = Paint.Style.FILL; p.color = color
            cv.drawCircle(x(cx), y(cy), s(r), p)
        }
        fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
            p.shader = null; p.style = Paint.Style.FILL; p.color = color
            cv.drawRoundRect(RectF(x(l), y(t), x(r), y(b)), s(rad), s(rad), p)
        }
        fun sphere(cx: Float, cy: Float, r: Float, hx: Float, hy: Float) {
            p.style = Paint.Style.FILL
            // Đặt lại alpha 255: Paint còn giữ alpha của bóng đổ vẽ trước đó (0x66) và alpha này nhân vào cả shader => thân/đầu bị mờ
            p.color = Color.WHITE
            p.shader = RadialGradient(
                x(hx), y(hy), s(r * 1.9f),
                intArrayOf(0xFFFFFFFF.toInt(), 0xFFE6ECF5.toInt(), 0xFFB4C2D8.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            cv.drawCircle(x(cx), y(cy), s(r), p)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = s(1.6f)
            p.color = if (dark) 0x66506080 else 0x26000000
            cv.drawCircle(x(cx), y(cy), s(r), p)
            p.style = Paint.Style.FILL
        }

        // Bóng dưới chân
        oval(818f, 586f, 1057f, 619f, if (dark) 0x33000000 else 0x38FFFFFF)
        oval(634f, 598f, 768f, 612f, 0x66000000)

        // Hai tay cành cây (vẽ trước thân để thân đè lên gốc tay)
        val arm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s(7f); strokeCap = Paint.Cap.ROUND; color = 0xFF8A5A3B.toInt()
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = cv.drawLine(x(x1), y(y1), x(x2), y(y2), arm)
        line(868f, 500f, 810f, 466f); line(810f, 466f, 806f, 440f); line(810f, 466f, 796f, 469f)
        line(1006f, 500f, 1062f, 464f); line(1062f, 464f, 1067f, 440f); line(1062f, 464f, 1077f, 468f)

        // Thân + đầu
        sphere(937f, 517f, 87f, 905f, 470f)
        sphere(937f, 380f, 62f, 915f, 350f)

        // Cúc áo
        disc(938f, 500f, 8f, ink); disc(938f, 541f, 8f, ink)

        // Mặt: mắt, má hồng, mũi cà rốt, miệng
        disc(913f, 380f, 8f, ink); disc(961f, 380f, 8f, ink)
        disc(895f, 404f, 11f, 0xB3F4A9A0.toInt()); disc(979f, 404f, 11f, 0xB3F4A9A0.toInt())
        val nose = Path().apply {
            moveTo(x(934f), y(395f)); lineTo(x(992f), y(407f)); lineTo(x(934f), y(416f)); close()
        }
        p.shader = null; p.color = accent; cv.drawPath(nose, p)
        for (i in 0..4) disc(917f + i * 10f, 426f + if (i == 0 || i == 4) -1f else 1f, 2.6f, ink)

        // Mũ: chỏm + vành + cục bông
        val hat = Path().apply {
            moveTo(x(884f), y(331f)); cubicTo(x(884f), y(286f), x(990f), y(286f), x(990f), y(331f)); close()
        }
        p.color = accent; cv.drawPath(hat, p)
        rrect(872f, 325f, 1002f, 351f, 13f, hatBand)
        disc(937f, 270f, 19f, hatBand)

        // Khăn: băng quanh cổ (2 sọc sáng) + đuôi khăn
        rrect(878f, 428f, 997f, 458f, 15f, accent)
        p.color = scarfLight
        cv.drawRect(x(884f), y(436f), x(991f), y(441f), p)
        cv.drawRect(x(884f), y(447f), x(991f), y(452f), p)
        rrect(962f, 444f, 996f, 530f, 7f, accent)

        // Chồng quà: hộp đỏ, nắp xanh, dây ruy băng + nơ
        rrect(635f, 533f, 768f, 600f, 8f, 0xFFC23B3B.toInt())
        rrect(656f, 490f, 745f, 534f, 6f, 0xFF2FA26B.toInt())
        val ribbon = 0xFFFFD9B5.toInt()
        cv.drawRect(x(693f), y(490f), x(708f), y(600f), p.apply { color = ribbon })
        cv.save(); cv.rotate(-18f, x(684f), y(481f))
        p.color = ribbon; cv.drawOval(RectF(x(666f), y(469f), x(702f), y(491f)), p)
        cv.restore()
        cv.save(); cv.rotate(18f, x(718f), y(481f))
        p.color = ribbon; cv.drawOval(RectF(x(700f), y(469f), x(736f), y(491f)), p)
        cv.restore()
        disc(701f, 485f, 8f, accent)
        return bmp
    }

    /**
     * Vầng đèn tỏa (elip màu chủ đề, mờ dần ra mép, KHÔNG bị cắt thẳng khi Trong suốt) + hạt tuyết rơi.
     * Bitmap tỉ lệ ~ 2:1 như widget 4x2, dùng scaleType centerCrop. Vầng đèn nằm sau người tuyết (~ 81% chiều ngang).
     */
    fun backdrop(accent: Int, dark: Boolean, w: Int = 800): Bitmap {
        val h = (w * 522f / 1036f).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)

        // Vầng đèn: RadialGradient đơn vị rồi co giãn thành elip
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(alpha(accent, 0x78), alpha(accent, 0x3C), alpha(accent, 0x14), alpha(accent, 0)),
                floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP
            )
        }
        cv.save()
        cv.translate(0.815f * w, 0.64f * h)
        cv.scale(0.36f * w, 0.62f * h)
        cv.drawCircle(0f, 0f, 1f, glow)
        cv.restore()
        // Làm mờ viền bitmap để vầng đèn không để lại mép thẳng
        val f = w * 0.07f
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            maskFilter = BlurMaskFilter(f, BlurMaskFilter.Blur.NORMAL)
            color = Color.BLACK
        }
        cv.drawRoundRect(RectF(f, f, w - f, h - f), f, f, mask)

        // Hạt tuyết: tọa độ lấy theo ảnh mẫu (vùng widget 1036x522 bắt đầu tại (92,118))
        val k = w / 1036f
        val snow = if (dark) 0xFF8FA3BF.toInt() else Color.WHITE
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(snow, 0xCC) }
        val dots = arrayOf(
            floatArrayOf(485f, 163f, 8f), floatArrayOf(775f, 157f, 5f), floatArrayOf(950f, 216f, 6f),
            floatArrayOf(1085f, 177f, 6f), floatArrayOf(837f, 391f, 8f), floatArrayOf(578f, 431f, 5f),
            floatArrayOf(1033f, 346f, 5f), floatArrayOf(700f, 420f, 4f), floatArrayOf(880f, 215f, 4f),
            floatArrayOf(1062f, 468f, 5f)
        )
        for (d in dots) cv.drawCircle((d[0] - 92f) * k, (d[1] - 118f) * k, d[2] * k, dot)

        val fl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.6f * k; color = alpha(snow, 0xB3)
        }
        flake(cv, (629f - 92f) * k, (209f - 118f) * k, 19f * k, fl)
        flake(cv, (1019f - 92f) * k, (297f - 118f) * k, 17f * k, fl)
        return bmp
    }

    /** Bông tuyết 6 cánh, mỗi cánh có 2 nhánh nhỏ. */
    internal fun flake(cv: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        for (i in 0 until 6) {
            val a = Math.toRadians(i * 60.0 - 90.0)
            cv.drawLine(cx, cy, cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(), p)
            val bx = cx + (r * 0.6 * cos(a)).toFloat()
            val by = cy + (r * 0.6 * sin(a)).toFloat()
            for (sgn in intArrayOf(-1, 1)) {
                val a2 = a + sgn * Math.toRadians(50.0)
                cv.drawLine(bx, by, bx + (r * 0.38 * cos(a2)).toFloat(), by + (r * 0.38 * sin(a2)).toFloat(), p)
            }
        }
    }

    /** Vòng nét đứt quanh vòng nhiệt độ (màu chủ đề). Vẽ bằng bitmap vì setColorFilter sẽ tô kín drawable chỉ có stroke. */
    fun ring(accent: Int, size: Int = 240): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            color = alpha(accent, 0xCC)
            pathEffect = DashPathEffect(floatArrayOf(11f, 10f), 0f)
        }
        Canvas(bmp).drawCircle(size / 2f, size / 2f, size / 2f - 6f, p)
        return bmp
    }
}
