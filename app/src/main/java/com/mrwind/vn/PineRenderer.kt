package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Rừng thông" (khung 4x3): nền xanh thông, giờ lớn + lời chào + câu châm ngôn NGẮN (1 dòng, lấy từ
// DailyAphorism.todayShort()), cây thông có sao vàng + đèn + hạt tuyết (Bitmap), hai ô kính Dương lịch / Âm lịch
// (cùng bộ drawable bg_w_bento_tile + bg_w_bento_tint như Bento).
// Trong suốt: bỏ nền xanh (nằm trong bg_w_pine_card); cây thông, sao, đèn, tuyết là ImageView riêng nên vẫn còn.
// Chữ Sáng / Tối: chỉ có hiệu lực khi Trong suốt (đổi cả màu chữ lẫn màu cây cho đọc được trên hình nền sáng).
// =====================================================================================
object PineRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_pine

    private val GOLD = Color.parseColor("#F2CF63")
    private val GOLD_DARK = Color.parseColor("#B7791F")
    private val MINT = Color.parseColor("#BFE3D0")
    private val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private val DARK_SECONDARY = 0xFF3B4A43.toInt()

    /** Màu loang nhấn trên hai ô kính (drawable trắng có alpha, nhuộm bằng màu này). Tăng/giảm độ đậm: sửa TILE_ALPHA (0-255). */
    private val TILE_TINT = Color.parseColor("#7FD8A8")
    private const val TILE_ALPHA = 90

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        // Nền xanh + Trong suốt: chỉ đổi nền thẻ ngoài. Ô kính, cây thông vẫn giữ.
        applyWidgetBackground(context, views, WidgetStyle.PINE, R.drawable.bg_w_pine_card)

        val transparent = WidgetBgPrefs.isTransparent(context, WidgetStyle.PINE)
        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.PINE) && transparent &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.PINE)
        val primary = if (dark) DARK_PRIMARY else Color.WHITE
        val secondary = if (dark) DARK_SECONDARY else MINT
        val gold = if (dark) GOLD_DARK else GOLD

        // Cây thông (đặt rõ cả hai chiều sáng/tối vì launcher giữ view cũ khi cập nhật)
        views.setImageViewBitmap(R.id.w_pine_trees, PineTree.render(dark))

        // Hàng trên: vị trí | thời tiết
        views.setTextViewText(R.id.w_loc, "📍 ${d.location}")
        views.setTextColor(R.id.w_loc, gold)
        views.setTextViewText(R.id.w_emoji, d.emoji)
        views.setTextViewText(R.id.w_temp, "${d.temp} · ${d.desc}")
        views.setTextColor(R.id.w_temp, primary)

        // Giờ (TextClock tự chạy) + lời chào + câu châm ngôn ngắn của ngày
        views.setTextColor(R.id.w_pine_time, primary)
        views.setTextViewText(R.id.w_pine_greeting, d.greeting)
        views.setTextColor(R.id.w_pine_greeting, primary)
        views.setTextViewText(R.id.w_quote, DailyAphorism.todayShort())
        views.setTextColor(R.id.w_quote, secondary)

        // Hai ô kính
        views.setInt(R.id.w_pine_tint_1, "setColorFilter", TILE_TINT)
        views.setInt(R.id.w_pine_tint_1, "setImageAlpha", TILE_ALPHA)
        views.setInt(R.id.w_pine_tint_2, "setColorFilter", TILE_TINT)
        views.setInt(R.id.w_pine_tint_2, "setImageAlpha", TILE_ALPHA)

        views.setTextColor(R.id.w_pine_lbl_solar, gold)
        views.setTextViewText(R.id.w_solar, "${d.weekdayFull}, ${d.dayOfMonth}/${d.monthNum}")
        views.setTextColor(R.id.w_solar, primary)

        views.setTextColor(R.id.w_pine_lbl_lunar, gold)
        val lunarYear = if (d.lunarYear.isBlank()) "" else " · ${d.lunarYear}"
        views.setTextViewText(R.id.w_lunar_line, "${d.lunarDay}/${d.lunarMonth}$lunarYear")
        views.setTextColor(R.id.w_lunar_line, primary)
    }
}

/**
 * Cây thông của "Rừng thông": thân viền xanh bạc hà 3 tầng + gốc, sao vàng 5 cánh trên đỉnh, 8 bóng đèn màu có quầng
 * sáng nằm trong các tầng, 3 hạt tuyết hai bên. Bitmap 360x420 (tỉ lệ khớp ImageView 104dp, fitCenter).
 * Đổi màu bóng đèn: sửa BULBS. Thêm/bớt/dời đèn: sửa LIGHTS (x, y, chỉ số màu). Dời hạt tuyết: sửa SNOW (x, y, bán kính).
 */
internal object PineTree {
    private val BULBS = intArrayOf(
        0xFFFF5252.toInt(), // đỏ
        0xFFFFD740.toInt(), // vàng
        0xFF40C4FF.toInt(), // xanh dương
        0xFF69F0AE.toInt(), // xanh lá
        0xFFFF80AB.toInt()  // hồng
    )

    // x, y, chỉ số màu trong BULBS (tọa độ trên bitmap 360x420)
    private val LIGHTS = arrayOf(
        floatArrayOf(172f, 140f, 0f),
        floatArrayOf(200f, 170f, 1f),
        floatArrayOf(150f, 232f, 2f),
        floatArrayOf(210f, 245f, 4f),
        floatArrayOf(140f, 318f, 3f),
        floatArrayOf(190f, 300f, 0f),
        floatArrayOf(228f, 330f, 1f),
        floatArrayOf(165f, 338f, 2f)
    )

    // x, y, bán kính
    private val SNOW = arrayOf(
        floatArrayOf(40f, 120f, 22f),
        floatArrayOf(322f, 235f, 24f),
        floatArrayOf(300f, 70f, 14f)
    )

    fun render(dark: Boolean, w: Int = 360, h: Int = 420): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val treeColor = if (dark) 0xFF2E8B63.toInt() else 0xFF7FD8A8.toInt()
        val snowColor = if (dark) 0xCC4F7F6B.toInt() else 0xCCDFF3EA.toInt()
        val starFill = if (dark) 0xFFE0A100.toInt() else 0xFFFFC857.toInt()
        val starEdge = if (dark) 0xFFB57F00.toInt() else 0xFFFFE9A8.toInt()

        // ---- Hạt tuyết ----
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 4f
        p.color = snowColor
        for (s in SNOW) snowflake(cv, p, s[0], s[1], s[2])

        // ---- Thân cây: viền 3 tầng + gốc (đối xứng qua x = 180) ----
        val tree = Path().apply {
            moveTo(180f, 92f)
            lineTo(118f, 190f); lineTo(142f, 190f)
            lineTo(92f, 276f); lineTo(120f, 276f)
            lineTo(60f, 358f); lineTo(150f, 358f)
            lineTo(150f, 402f); lineTo(210f, 402f)
            lineTo(210f, 358f); lineTo(300f, 358f)
            lineTo(240f, 276f); lineTo(268f, 276f)
            lineTo(218f, 190f); lineTo(242f, 190f)
            close()
        }
        p.strokeWidth = 22f
        p.strokeJoin = Paint.Join.ROUND
        p.color = treeColor
        cv.drawPath(tree, p)

        // ---- Bóng đèn: quầng sáng + lõi + chấm phản sáng ----
        p.style = Paint.Style.FILL
        for (l in LIGHTS) {
            val color = BULBS[l[2].toInt() % BULBS.size]
            val rgb = color and 0x00FFFFFF
            p.shader = RadialGradient(
                l[0], l[1], 18f,
                intArrayOf(rgb or (0xCC shl 24), rgb or (0x55 shl 24), rgb),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            cv.drawCircle(l[0], l[1], 18f, p)
            p.shader = null
            p.color = color
            cv.drawCircle(l[0], l[1], 7f, p)
            p.color = 0xB3FFFFFF.toInt()
            cv.drawCircle(l[0] - 2f, l[1] - 2.5f, 2.4f, p)
        }

        // ---- Sao vàng trên đỉnh ----
        val sx = 180f
        val sy = 46f
        val outer = 36f
        val inner = 16f
        val star = Path()
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) outer else inner
            val a = Math.toRadians(-90.0 + k * 36.0)
            val px = sx + Math.cos(a).toFloat() * r
            val py = sy + Math.sin(a).toFloat() * r
            if (k == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        // Quầng sáng sau sao
        p.shader = RadialGradient(
            sx, sy, outer * 1.7f,
            intArrayOf(0x66FFC857, 0x00FFC857), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        cv.drawCircle(sx, sy, outer * 1.7f, p)
        p.shader = null
        p.color = starFill
        cv.drawPath(star, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.strokeJoin = Paint.Join.ROUND
        p.color = starEdge
        cv.drawPath(star, p)
        return bmp
    }

    /** Hạt tuyết 6 cánh, mỗi cánh có hai nhánh nhỏ. */
    private fun snowflake(cv: Canvas, p: Paint, cx: Float, cy: Float, r: Float) {
        for (i in 0 until 6) {
            val a = Math.toRadians(i * 60.0 - 90.0)
            val ca = Math.cos(a).toFloat()
            val sa = Math.sin(a).toFloat()
            cv.drawLine(cx, cy, cx + ca * r, cy + sa * r, p)
            val bx = cx + ca * r * 0.6f
            val by = cy + sa * r * 0.6f
            for (side in intArrayOf(-1, 1)) {
                val b = a + side * Math.toRadians(50.0)
                cv.drawLine(bx, by, bx + Math.cos(b).toFloat() * r * 0.35f, by + Math.sin(b).toFloat() * r * 0.35f, p)
            }
        }
    }
}
