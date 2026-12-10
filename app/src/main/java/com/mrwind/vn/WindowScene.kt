package com.mrwind.vn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.Random
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Cảnh nhìn qua ô cửa sổ vòm của widget kiểu "Cửa sổ".
 *
 * Widget không vẽ được bằng View thường, nên cảnh được vẽ bằng Canvas thành MỘT ảnh (Bitmap) rồi đưa vào
 * ImageView của layout (WindowRenderer lo việc đó). Không cần file ảnh nào.
 *
 * Cảnh đổi theo 2 thứ:
 *   1) GIỜ trong ngày (liên tục, không giật): đêm -> rạng sáng -> bình minh -> sáng -> trưa -> chiều -> hoàng hôn -> chạng vạng -> đêm.
 *      Mặt trời / mặt trăng đi theo một vòng cung trên bầu trời.
 *   2) THỜI TIẾT (mã thời tiết lưu trong app): quang đãng, ít mây, nhiều mây, sương mù, mưa phùn, mưa, dông, tuyết.
 *
 * Dùng chung cho 2 kiểu: "Cửa sổ" (mặc định: ô 3:4, có thanh chia ô) và "Ô vòm" (ArchRenderer: ô thấp hơn, không thanh,
 * viền / độ mờ tùy ô) nhờ các tham số tùy chọn của render(). Gọi như cũ thì kết quả y hệt trước đây.
 *
 * Muốn chỉnh màu trời theo giờ: sửa bảng KEYS bên dưới (mỗi dòng = một mốc giờ).
 * Muốn đổi giờ mặt trời mọc / lặn: sửa SUN_RISE / SUN_SET.
 */
object WindowScene {

    // Kích thước ảnh (tỉ lệ 3:4, khớp ô cửa sổ 108x144dp). Tăng = nét hơn nhưng nặng hơn.
    private const val W = 324
    private const val H = 432

    // Giờ mặt trời mọc / lặn (giờ thập phân: 5.75 = 5h45). Mặt trăng mọc lúc mặt trời lặn và lặn lúc mặt trời mọc.
    private const val SUN_RISE = 5.75f
    private const val SUN_SET = 18.0f

    private val MOON_COLOR = 0xFFFFE9CA.toInt()

    /** Một mốc màu trời tại một giờ nhất định. Giữa hai mốc màu được trộn mượt. */
    private class Key(
        val hour: Float,
        val top: Int,       // màu đỉnh trời
        val mid: Int,       // màu giữa trời
        val bot: Int,       // màu sát chân trời
        val far: Int,       // đồi xa
        val near: Int,      // đồi gần
        val stars: Float,   // độ hiện của sao (0..1)
        val light: Float    // 0 = đêm, 1 = ban ngày (dùng cho màu mây, mưa)
    )

    private val KEYS = listOf(
        // đêm khuya
        Key(0.0f, 0xFF1E2A5E.toInt(), 0xFF4A3B78.toInt(), 0xFF74527F.toInt(), 0xFF3C3466.toInt(), 0xFF191530.toInt(), 1.00f, 0.00f),
        // gần sáng
        Key(4.5f, 0xFF232F66.toInt(), 0xFF55437F.toInt(), 0xFF85597F.toInt(), 0xFF40376A.toInt(), 0xFF1C1834.toInt(), 0.90f, 0.05f),
        // bình minh
        Key(5.75f, 0xFF4B5C9E.toInt(), 0xFFC97FA0.toInt(), 0xFFFFB27D.toInt(), 0xFF7C5B88.toInt(), 0xFF3B2E5A.toInt(), 0.10f, 0.45f),
        // sáng
        Key(7.0f, 0xFF5C9FE0.toInt(), 0xFF96C8F0.toInt(), 0xFFF3E3C8.toInt(), 0xFF78A890.toInt(), 0xFF4A7B66.toInt(), 0.00f, 0.95f),
        // trưa
        Key(12.0f, 0xFF3F8EE0.toInt(), 0xFF73B6F2.toInt(), 0xFFC2E4FA.toInt(), 0xFF6BA58A.toInt(), 0xFF3E7A62.toInt(), 0.00f, 1.00f),
        // chiều
        Key(16.0f, 0xFF4C93DE.toInt(), 0xFF86BCEC.toInt(), 0xFFF0E2C4.toInt(), 0xFF74A38A.toInt(), 0xFF47775F.toInt(), 0.00f, 1.00f),
        // hoàng hôn
        Key(17.5f, 0xFF3E4C92.toInt(), 0xFFCB6F8C.toInt(), 0xFFFF9A58.toInt(), 0xFF6F4F7D.toInt(), 0xFF35294F.toInt(), 0.05f, 0.50f),
        // chạng vạng
        Key(18.5f, 0xFF242D68.toInt(), 0xFF5B3F80.toInt(), 0xFFB5627C.toInt(), 0xFF463A6B.toInt(), 0xFF1F1A3A.toInt(), 0.55f, 0.15f),
        // đêm
        Key(19.5f, 0xFF1E2A5E.toInt(), 0xFF4A3B78.toInt(), 0xFF74527F.toInt(), 0xFF3C3466.toInt(), 0xFF191530.toInt(), 1.00f, 0.00f),
        // hết ngày (giống 0h để nối vòng)
        Key(24.0f, 0xFF1E2A5E.toInt(), 0xFF4A3B78.toInt(), 0xFF74527F.toInt(), 0xFF3C3466.toInt(), 0xFF191530.toInt(), 1.00f, 0.00f)
    )

    /** Hiệu ứng theo thời tiết. */
    private class Wx(
        val gray: Float,    // bầu trời xám đi bao nhiêu (0..1)
        val dark: Float,    // tối đi bao nhiêu (0..1)
        val clouds: Int,    // số đám mây (0..5)
        val disc: Float,    // độ rõ của đĩa mặt trời / trăng (0 = bị mây che hẳn)
        val glow: Float,    // độ rõ của vầng sáng quanh mặt trời / trăng
        val rain: Int,      // số hạt mưa
        val snow: Int,      // số bông tuyết
        val fog: Float,     // độ dày sương mù (0..1)
        val bolt: Boolean   // có tia chớp
    )

    private fun wxFor(code: Int): Wx = when (code) {
        0 -> Wx(0f, 0f, 0, 1f, 1f, 0, 0, 0f, false)
        1 -> Wx(0.05f, 0f, 1, 1f, 1f, 0, 0, 0f, false)
        2 -> Wx(0.12f, 0f, 3, 0.9f, 0.9f, 0, 0, 0f, false)
        3 -> Wx(0.50f, 0.06f, 5, 0.25f, 0.5f, 0, 0, 0f, false)
        45, 48 -> Wx(0.45f, 0f, 2, 0.4f, 0.6f, 0, 0, 0.75f, false)
        51, 53, 55, 56, 57 -> Wx(0.55f, 0.08f, 5, 0f, 0.35f, 12, 0, 0f, false)
        61, 63, 65, 66, 67, 80, 81, 82 -> Wx(0.65f, 0.14f, 5, 0f, 0.25f, 30, 0, 0f, false)
        71, 73, 75, 77, 85, 86 -> Wx(0.45f, 0f, 4, 0.2f, 0.4f, 0, 26, 0f, false)
        95, 96, 99 -> Wx(0.78f, 0.30f, 5, 0f, 0.10f, 34, 0, 0f, true)
        else -> Wx(0f, 0f, 0, 1f, 1f, 0, 0, 0f, false)
    }

    // Vị trí sao (tỉ lệ theo ảnh) — cố định, đều nằm trong vòm cửa
    private val STARS = listOf(
        floatArrayOf(0.20f, 0.22f, 2.4f), floatArrayOf(0.30f, 0.12f, 1.8f), floatArrayOf(0.38f, 0.42f, 2.0f),
        floatArrayOf(0.78f, 0.45f, 2.2f), floatArrayOf(0.66f, 0.14f, 1.8f), floatArrayOf(0.12f, 0.40f, 1.6f),
        floatArrayOf(0.86f, 0.27f, 2.0f), floatArrayOf(0.52f, 0.08f, 1.6f), floatArrayOf(0.26f, 0.56f, 1.6f)
    )

    // Vị trí mây (cx, cy, cỡ) — cố định
    private val CLOUDS = listOf(
        floatArrayOf(0.30f, 0.30f, 1.00f), floatArrayOf(0.74f, 0.20f, 0.80f), floatArrayOf(0.56f, 0.45f, 1.15f),
        floatArrayOf(0.18f, 0.52f, 0.70f), floatArrayOf(0.86f, 0.50f, 0.90f)
    )

    // Hạt mưa / bông tuyết: tạo sẵn một lần bằng bộ số ngẫu nhiên cố định (cảnh không "nhảy" mỗi lần vẽ lại)
    private val DROPS: List<FloatArray> = Random(11).let { r ->
        List(34) { floatArrayOf(r.nextFloat(), r.nextFloat() * 0.9f, 15f + r.nextFloat() * 14f) }
    }
    private val FLAKES: List<FloatArray> = Random(29).let { r ->
        List(26) { floatArrayOf(r.nextFloat(), r.nextFloat() * 0.92f, 2f + r.nextFloat() * 2.2f) }
    }

    /**
     * Vẽ cảnh.
     * @param accent        màu chủ đề của app (dùng cho khung cửa và thanh chia ô)
     * @param minuteOfDay   số phút từ 0h (giờ của máy, khớp với đồng hồ hiển thị)
     * @param weatherCode   mã thời tiết đã lưu trong app (Open-Meteo: 0 quang, 1-3 mây, 45/48 sương, 5x-6x mưa, 71-86 tuyết/mưa rào, 95-99 dông)
     */
    fun render(
        accent: Int,
        minuteOfDay: Int,
        weatherCode: Int,
        /** Chiều cao ảnh (px). Mặc định 432 = ô cửa sổ 3:4; kiểu "Ô vòm" dùng ô thấp hơn (rộng : cao ≈ 0,85). */
        height: Int = H,
        /** false = bỏ thanh chia ô (kiểu "Ô vòm" không có thanh). */
        bars: Boolean = true,
        /** Màu viền khung. null = màu chủ đề (như cũ). */
        frameColor: Int? = null,
        /** Độ dày nét viền khung (px). Mặc định như cũ. */
        frameWidth: Float = W * 0.014f,
        /** 1 = rõ hẳn; nhỏ hơn = ô mờ đi (kiểu "Ô vòm" làm mờ các ô không phải "bây giờ"). */
        alpha: Float = 1f
    ): Bitmap {
        val bmp = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val hour = (minuteOfDay.coerceIn(0, 1439)) / 60f
        val sky = skyAt(hour)
        val wx = wxFor(weatherCode)

        // Màu sau khi bị thời tiết làm xám / tối
        val top = mute(sky.top, wx)
        val mid = mute(sky.mid, wx)
        val bot = mute(sky.bot, wx)
        val far = mute(sky.far, wx)
        val near = mute(sky.near, wx)

        // Khung vòm: chừa 5px quanh ảnh cho nét viền
        val inset = 5f
        val l = inset
        val t = inset
        val r = W - inset
        val b = height - inset
        val h = b - t
        val w = r - l
        val arch = archPath(l, t, r, b)

        // paint = tô màu phẳng; fill = chỉ để tô bằng gradient (không bao giờ đổi alpha) => tránh lẫn alpha giữa các lớp
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        c.save()
        c.clipPath(arch)

        // 1) Bầu trời
        fill.shader = LinearGradient(
            0f, t, 0f, t + h * 0.78f,
            intArrayOf(top, mid, bot), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(l, t, r, b, fill)

        // 2) Sao (ẩn khi trời nhiều mây)
        val starK = sky.stars * (1f - wx.gray * 1.5f).coerceIn(0f, 1f)
        if (starK > 0.02f) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            starPaint.color = Color.argb((255 * starK * 0.9f).roundToInt(), 255, 255, 255)
            for (s in STARS) {
                c.drawCircle(l + w * s[0], t + h * s[1], s[2], starPaint)
            }
        }

        // 3) Mặt trời / mặt trăng đi theo vòng cung
        val horizonY = t + h * 0.76f
        val sunT = (hour - SUN_RISE) / (SUN_SET - SUN_RISE)
        val moonHour = if (hour >= 12f) hour else hour + 24f
        val moonT = (moonHour - SUN_SET) / (SUN_RISE + 24f - SUN_SET)
        if (sunT in -0.02f..1.02f) {
            val tt = sunT.coerceIn(0f, 1f)
            val p = arcPos(tt, l, w, horizonY, t + h * 0.20f)
            val altitude = 4f * tt * (1f - tt)
            val sunColor = lerpColor(0xFFFF8A3D.toInt(), 0xFFFFF1B8.toInt(), smooth((altitude * 1.7f).coerceIn(0f, 1f)))
            drawBody(c, paint, p, W * 0.082f, sunColor, wx, false)
        } else if (moonT in -0.02f..1.02f) {
            val tt = moonT.coerceIn(0f, 1f)
            val p = arcPos(tt, l, w, horizonY, t + h * 0.23f)
            drawBody(c, paint, p, W * 0.075f, MOON_COLOR, wx, true)
        }

        // 4) Mây
        if (wx.clouds > 0) {
            val base = lerpColor(0xFF6A5C96.toInt(), 0xFFFFFFFF.toInt(), sky.light)
            val storm = lerpColor(0xFF3B3E56.toInt(), 0xFF9AA0AE.toInt(), sky.light)
            var cloud = lerpColor(base, storm, (wx.gray * 1.2f).coerceAtMost(1f))
            // Gần bình minh / hoàng hôn mây ánh màu chân trời
            val warm = (1f - abs(sky.light - 0.5f) * 2f).coerceIn(0f, 1f)
            cloud = lerpColor(cloud, bot, 0.45f * warm)
            val layerAlpha = if (wx.gray < 0.3f) 205 else 238
            val layer = c.saveLayerAlpha(l, t, r, b, layerAlpha)
            paint.color = cloud
            for (i in 0 until wx.clouds.coerceAtMost(CLOUDS.size)) {
                val cl = CLOUDS[i]
                drawCloud(c, paint, l + w * cl[0], t + h * cl[1], cl[2])
            }
            c.restoreToCount(layer)
        }

        // 5) Tia chớp (dông)
        if (wx.bolt) drawBolt(c, paint, l + w * 0.64f, t + h * 0.16f)

        // 6) Hai lớp đồi (đồi xa sáng hơn, đồi gần tối hơn)
        val farHill = Path().apply {
            moveTo(l, t + h * 0.74f)
            cubicTo(l + w * 0.30f, t + h * 0.62f, l + w * 0.62f, t + h * 0.80f, r, t + h * 0.66f)
            lineTo(r, b); lineTo(l, b); close()
        }
        fill.shader = LinearGradient(0f, t + h * 0.60f, 0f, b, lerpColor(far, Color.WHITE, 0.10f), far, Shader.TileMode.CLAMP)
        c.drawPath(farHill, fill)

        val nearHill = Path().apply {
            moveTo(l, t + h * 0.84f)
            cubicTo(l + w * 0.35f, t + h * 0.74f, l + w * 0.65f, t + h * 0.92f, r, t + h * 0.80f)
            lineTo(r, b); lineTo(l, b); close()
        }
        fill.shader = LinearGradient(0f, t + h * 0.72f, 0f, b, lerpColor(near, Color.WHITE, 0.06f), near, Shader.TileMode.CLAMP)
        c.drawPath(nearHill, fill)

        // 7) Sương mù: phủ mờ dần về phía chân trời
        if (wx.fog > 0f) {
            val fogColor = lerpColor(0xFF8F8CA6.toInt(), 0xFFE8EDF2.toInt(), sky.light)
            fill.shader = LinearGradient(
                0f, t + h * 0.30f, 0f, t + h * 0.92f,
                Color.argb(0, Color.red(fogColor), Color.green(fogColor), Color.blue(fogColor)),
                Color.argb((200 * wx.fog).roundToInt(), Color.red(fogColor), Color.green(fogColor), Color.blue(fogColor)),
                Shader.TileMode.CLAMP
            )
            c.drawRect(l, t, r, b, fill)
            paint.color = Color.argb((46 * wx.fog).roundToInt(), Color.red(fogColor), Color.green(fogColor), Color.blue(fogColor))
            c.drawRect(l, t, r, b, paint)
        }

        // 8) Mưa
        if (wx.rain > 0) {
            val a = lerp(0x78.toFloat(), 0xA8.toFloat(), sky.light).roundToInt()
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 2.2f
            paint.color = Color.argb(a, 0xD6, 0xE4, 0xFF)
            for (i in 0 until wx.rain.coerceAtMost(DROPS.size)) {
                val d = DROPS[i]
                val x = l + w * d[0]
                val y = t + h * d[1]
                c.drawLine(x, y, x - d[2] * 0.28f, y + d[2], paint)
            }
            paint.style = Paint.Style.FILL
        }

        // 9) Tuyết
        if (wx.snow > 0) {
            paint.color = Color.argb(225, 255, 255, 255)
            for (i in 0 until wx.snow.coerceAtMost(FLAKES.size)) {
                val f = FLAKES[i]
                c.drawCircle(l + w * f[0], t + h * f[1], f[2], paint)
            }
        }

        // 10) Ánh phản chiếu mờ trên mặt kính (chéo từ góc trên trái)
        fill.shader = LinearGradient(
            l, t, l + w * 0.95f, t + h * 0.55f,
            0x26FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        c.drawRect(l, t, r, b, fill)

        // 11) Thanh chia ô cửa: một thanh dọc giữa + một thanh ngang (kiểu "Ô vòm" bỏ qua)
        if (bars) {
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = W * 0.011f
                color = Color.argb(0xC4, Color.red(accent), Color.green(accent), Color.blue(accent))
            }
            val cx = (l + r) / 2f
            val hy = t + h * 0.585f
            c.drawLine(cx, t, cx, b, bar)
            c.drawLine(l, hy, r, hy, bar)
        }

        c.restore()

        // 12) Khung cửa viền màu chủ đề (nét viền che luôn mép cắt của vòm)
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = frameWidth
            strokeJoin = Paint.Join.ROUND
            color = frameColor ?: Color.argb(0xE6, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        c.drawPath(arch, frame)

        // 13) Làm mờ cả ô (kể cả viền) nếu alpha < 1: vẽ ảnh vừa xong lên ảnh mới với độ trong suốt
        if (alpha >= 0.999f) return bmp
        val out = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val fadeA = (255 * alpha.coerceIn(0f, 1f)).roundToInt()
        val fade = Paint(Paint.FILTER_BITMAP_FLAG)
        fade.alpha = fadeA
        Canvas(out).drawBitmap(bmp, 0f, 0f, fade)
        bmp.recycle()
        return out
    }

    // ---------------------------------------------------------------------------------

    /** Vẽ mặt trời hoặc mặt trăng (lưỡi liềm) kèm vầng sáng. Mặt trời/trăng mờ đi theo thời tiết. */
    private fun drawBody(c: Canvas, p: Paint, pos: PointF, radius: Float, color: Int, wx: Wx, moon: Boolean) {
        // Vầng sáng
        if (wx.glow > 0.02f) {
            val glowAlpha = ((if (moon) 0x55 else 0x80) * wx.glow).roundToInt()
            val gp = Paint(Paint.ANTI_ALIAS_FLAG)
            gp.shader = RadialGradient(
                pos.x, pos.y, radius * 3.3f,
                Color.argb(glowAlpha, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(pos.x, pos.y, radius * 3.3f, gp)
        }
        if (wx.disc <= 0.02f) return
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = Color.argb((255 * wx.disc).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
        if (moon) {
            val outer = Path().apply { addCircle(pos.x, pos.y, radius, Path.Direction.CW) }
            val cut = Path().apply { addCircle(pos.x + radius * 0.52f, pos.y - radius * 0.16f, radius * 0.9f, Path.Direction.CW) }
            outer.op(cut, Path.Op.DIFFERENCE)
            c.drawPath(outer, p)
        } else {
            c.drawCircle(pos.x, pos.y, radius, p)
        }
    }

    /** Vị trí trên vòng cung: t = 0 (mọc, ở chân trời) -> 0,5 (cao nhất) -> 1 (lặn). */
    private fun arcPos(t: Float, left: Float, width: Float, horizonY: Float, topY: Float): PointF {
        val x = left + width * (0.18f + 0.64f * t)
        val y = horizonY - (horizonY - topY) * 4f * t * (1f - t)
        return PointF(x, y)
    }

    /** Một đám mây: ba hình tròn + một thanh bo tròn ở đáy. Gọi trong lớp có alpha để chỗ chồng không bị đậm lên. */
    private fun drawCloud(c: Canvas, p: Paint, cx: Float, cy: Float, s: Float) {
        val u = W * 0.055f * s
        c.drawCircle(cx - u * 1.1f, cy, u * 0.9f, p)
        c.drawCircle(cx, cy - u * 0.55f, u * 1.25f, p)
        c.drawCircle(cx + u * 1.2f, cy - u * 0.05f, u, p)
        c.drawRoundRect(RectF(cx - u * 2.0f, cy - u * 0.1f, cx + u * 2.2f, cy + u * 0.9f), u * 0.8f, u * 0.8f, p)
    }

    /** Tia chớp (đường gấp khúc) cho trời dông. */
    private fun drawBolt(c: Canvas, p: Paint, x: Float, y: Float) {
        val u = W * 0.012f
        val bolt = Path().apply {
            moveTo(x, y)
            lineTo(x - u * 3f, y + u * 6f)
            lineTo(x + u * 0.5f, y + u * 6.5f)
            lineTo(x - u * 3.5f, y + u * 14f)
            lineTo(x + u * 3f, y + u * 5f)
            lineTo(x - u * 0.8f, y + u * 4.6f)
            lineTo(x + u * 2.5f, y)
            close()
        }
        p.color = Color.argb(235, 0xFF, 0xF3, 0xB0)
        c.drawPath(bolt, p)
    }

    /** Cửa vòm: nửa trên là bán nguyên, hai góc dưới bo nhẹ. */
    private fun archPath(l: Float, t: Float, r: Float, b: Float): Path {
        val w = r - l
        val rad = w / 2f
        val cr = w * 0.09f
        return Path().apply {
            moveTo(l, b - cr)
            lineTo(l, t + rad)
            arcTo(RectF(l, t, r, t + 2f * rad), 180f, 180f, false)
            lineTo(r, b - cr)
            quadTo(r, b, r - cr, b)
            lineTo(l + cr, b)
            quadTo(l, b, l, b - cr)
            close()
        }
    }

    // ---------------------------------------------------------------------------------
    // Màu & nội suy

    private class Sky(
        val top: Int, val mid: Int, val bot: Int, val far: Int, val near: Int,
        val stars: Float, val light: Float
    )

    private fun skyAt(hour: Float): Sky {
        var a = KEYS.first()
        var b = KEYS.last()
        for (i in 0 until KEYS.size - 1) {
            if (hour >= KEYS[i].hour && hour <= KEYS[i + 1].hour) {
                a = KEYS[i]
                b = KEYS[i + 1]
                break
            }
        }
        val span = (b.hour - a.hour).coerceAtLeast(0.0001f)
        val k = smooth(((hour - a.hour) / span).coerceIn(0f, 1f))
        return Sky(
            lerpColor(a.top, b.top, k), lerpColor(a.mid, b.mid, k), lerpColor(a.bot, b.bot, k),
            lerpColor(a.far, b.far, k), lerpColor(a.near, b.near, k),
            lerp(a.stars, b.stars, k), lerp(a.light, b.light, k)
        )
    }

    /** Làm màu xám đi và tối đi theo thời tiết. */
    private fun mute(color: Int, wx: Wx): Int {
        if (wx.gray <= 0f && wx.dark <= 0f) return color
        val lum = (0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)).roundToInt()
        val grey = Color.rgb(lum, lum, lum)
        val g = lerpColor(color, grey, wx.gray)
        return lerpColor(g, Color.BLACK, wx.dark)
    }

    private fun smooth(x: Float) = x * x * (3f - 2f * x)

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb(
            lerp(Color.alpha(a).toFloat(), Color.alpha(b).toFloat(), k).roundToInt(),
            lerp(Color.red(a).toFloat(), Color.red(b).toFloat(), k).roundToInt(),
            lerp(Color.green(a).toFloat(), Color.green(b).toFloat(), k).roundToInt(),
            lerp(Color.blue(a).toFloat(), Color.blue(b).toFloat(), k).roundToInt()
        )
    }
}
