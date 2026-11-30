package com.mrwind.vn

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Màu mặt bài (đổi theo giao diện sáng / tối). */
internal class TarotArtTheme(val faceTop: Int, val faceBottom: Int, val ink: Int, val gold: Int) {
    companion object {
        val DARK = TarotArtTheme(0xFF1B1740.toInt(), 0xFF2D2466.toInt(), 0xFFF3E9C8.toInt(), 0xFFE8C26A.toInt())
        val LIGHT = TarotArtTheme(0xFFFFF6E0.toInt(), 0xFFF1DDAE.toInt(), 0xFF3A2A6B.toInt(), 0xFFB8862B.toInt())
    }
}

/**
 * Vẽ lá bài Tarot bằng Canvas (không cần ảnh): dùng chung cho màn hình (Compose, qua nativeCanvas)
 * và cho ảnh chia sẻ. Mỗi nơi tạo một đối tượng riêng (không chia sẻ giữa các luồng).
 */
internal class TarotArtPainter {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rect = RectF()

    private val suitColors = intArrayOf(0xFFE8C26A.toInt(), 0xFFE2582D.toInt(), 0xFF3A86D8.toInt(), 0xFF8FA3C0.toInt(), 0xFF3E9B5A.toInt())

    private val majorEmoji = arrayOf(
        "🌱", "✨", "🌙", "🌹", "👑", "🗝️", "💞", "🐎", "🦁", "🏮", "☸️",
        "⚖️", "🙃", "🥀", "🏺", "⛓️", "⚡", "⭐", "🌕", "☀️", "🎺", "🌍"
    )

    private val pips = arrayOf(
        floatArrayOf(0f, 0f),
        floatArrayOf(0f, -.6f, 0f, .6f),
        floatArrayOf(0f, -.7f, 0f, 0f, 0f, .7f),
        floatArrayOf(-.5f, -.55f, .5f, -.55f, -.5f, .55f, .5f, .55f),
        floatArrayOf(-.5f, -.55f, .5f, -.55f, -.5f, .55f, .5f, .55f, 0f, 0f),
        floatArrayOf(-.5f, -.7f, .5f, -.7f, -.5f, 0f, .5f, 0f, -.5f, .7f, .5f, .7f),
        floatArrayOf(-.5f, -.7f, .5f, -.7f, -.5f, 0f, .5f, 0f, -.5f, .7f, .5f, .7f, 0f, -.35f),
        floatArrayOf(-.5f, -.7f, .5f, -.7f, -.5f, 0f, .5f, 0f, -.5f, .7f, .5f, .7f, 0f, -.35f, 0f, .35f),
        floatArrayOf(-.5f, -.75f, .5f, -.75f, -.5f, -.25f, .5f, -.25f, -.5f, .25f, .5f, .25f, -.5f, .75f, .5f, .75f, 0f, 0f),
        floatArrayOf(-.5f, -.75f, .5f, -.75f, -.5f, -.25f, .5f, -.25f, -.5f, .25f, .5f, .25f, -.5f, .75f, .5f, .75f, 0f, -.5f, 0f, .5f)
    )

    private fun withAlpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    private fun sparkle(canvas: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        path.reset()
        path.moveTo(cx, cy - s)
        path.quadTo(cx, cy, cx + s, cy)
        path.quadTo(cx, cy, cx, cy + s)
        path.quadTo(cx, cy, cx - s, cy)
        path.quadTo(cx, cy, cx, cy - s)
        path.close()
        fill.shader = null
        fill.color = color
        canvas.drawPath(path, fill)
    }

    private fun fitText(canvas: Canvas, s: String, cx: Float, baseline: Float, maxW: Float, size: Float, bold: Boolean, color: Int) {
        text.typeface = Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        text.color = color
        var sz = size
        text.textSize = sz
        while (text.measureText(s) > maxW && sz > 6f) {
            sz -= 1f
            text.textSize = sz
        }
        canvas.drawText(s, cx, baseline, text)
    }

    private fun frame(canvas: Canvas, r: RectF, top: Int, bottom: Int, gold: Int) {
        val w = r.width()
        val radius = w * 0.07f
        fill.shader = LinearGradient(r.left, r.top, r.right, r.bottom, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        stroke.shader = null
        stroke.color = gold
        stroke.strokeWidth = w * 0.022f
        rect.set(r.left + w * 0.035f, r.top + w * 0.035f, r.right - w * 0.035f, r.bottom - w * 0.035f)
        canvas.drawRoundRect(rect, radius * 0.7f, radius * 0.7f, stroke)
        stroke.color = withAlpha(gold, 140)
        stroke.strokeWidth = w * 0.008f
        rect.set(r.left + w * 0.065f, r.top + w * 0.065f, r.right - w * 0.065f, r.bottom - w * 0.065f)
        canvas.drawRoundRect(rect, radius * 0.5f, radius * 0.5f, stroke)
    }

    /** Mặt sau lá bài (hoạ tiết sao tám cánh). */
    fun drawBack(canvas: Canvas, r: RectF) {
        val gold = 0xFFE8C26A.toInt()
        frame(canvas, r, 0xFF2B2370.toInt(), 0xFF120E36.toInt(), gold)
        val cx = r.centerX()
        val cy = r.centerY()
        val w = r.width()
        stroke.color = withAlpha(gold, 200)
        stroke.strokeWidth = w * 0.012f
        canvas.drawCircle(cx, cy, w * 0.30f, stroke)
        canvas.drawCircle(cx, cy, w * 0.20f, stroke)
        for (k in 0 until 8) {
            val a = (k * PI / 4).toFloat()
            val r0 = w * 0.20f
            val r1 = if (k % 2 == 0) w * 0.40f else w * 0.33f
            canvas.drawLine(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, stroke)
        }
        fill.shader = RadialGradient(cx, cy, w * 0.14f, withAlpha(gold, 230), withAlpha(gold, 40), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, w * 0.12f, fill)
        fill.shader = null
        sparkle(canvas, r.left + w * 0.2f, r.top + w * 0.2f, w * 0.05f, withAlpha(gold, 220))
        sparkle(canvas, r.right - w * 0.2f, r.top + w * 0.2f, w * 0.05f, withAlpha(gold, 220))
        sparkle(canvas, r.left + w * 0.2f, r.bottom - w * 0.2f, w * 0.05f, withAlpha(gold, 220))
        sparkle(canvas, r.right - w * 0.2f, r.bottom - w * 0.2f, w * 0.05f, withAlpha(gold, 220))
    }

    /** Mặt trước lá bài. Lá ngược được xoay cả lá 180 độ như bài thật. */
    fun drawFace(canvas: Canvas, r: RectF, card: TarotCard, reversed: Boolean, theme: TarotArtTheme) {
        canvas.save()
        if (reversed) canvas.rotate(180f, r.centerX(), r.centerY())
        frame(canvas, r, theme.faceTop, theme.faceBottom, theme.gold)

        val w = r.width()
        val h = r.height()
        val accent = suitColors[card.suit]

        // Số La Mã / số của lá
        val label = if (card.isMajor) TarotDeck.toRoman(card.rank) else when (card.rank) {
            1 -> "A"; 11 -> "Pg"; 12 -> "Kn"; 13 -> "Q"; 14 -> "K"; else -> card.rank.toString()
        }
        fitText(canvas, label, r.centerX(), r.top + h * 0.115f, w * 0.5f, w * 0.12f, true, theme.gold)

        // Vùng biểu tượng ở giữa
        val areaTop = r.top + h * 0.15f
        val areaBottom = r.bottom - h * 0.19f
        val acx = r.centerX()
        val acy = (areaTop + areaBottom) / 2f
        val areaW = w * 0.66f
        val areaH = areaBottom - areaTop

        if (card.isMajor) {
            val rad = min(areaW, areaH) * 0.5f
            fill.shader = RadialGradient(acx, acy, rad, withAlpha(accent, 120), withAlpha(accent, 0), Shader.TileMode.CLAMP)
            canvas.drawCircle(acx, acy, rad, fill)
            fill.shader = null
            stroke.color = withAlpha(theme.gold, 170)
            stroke.strokeWidth = w * 0.01f
            canvas.drawCircle(acx, acy, rad * 0.82f, stroke)
            for (k in 0 until 8) {
                val a = (k * PI / 4 + PI / 8).toFloat()
                sparkle(canvas, acx + cos(a) * rad * 0.98f, acy + sin(a) * rad * 0.98f, w * 0.025f, withAlpha(theme.gold, 210))
            }
            text.typeface = Typeface.DEFAULT
            text.textSize = rad * 1.0f
            text.color = theme.ink
            val fm = text.fontMetrics
            canvas.drawText(majorEmoji[card.rank.coerceIn(0, 21)], acx, acy - (fm.ascent + fm.descent) / 2f, text)
        } else if (card.rank <= 10) {
            val layout = pips[card.rank - 1]
            val pipSize = if (card.rank == 1) min(areaW, areaH) * 0.42f else min(areaW * 0.2f, areaH * 0.115f)
            var i = 0
            while (i < layout.size) {
                glyph(canvas, card.suit, acx + layout[i] * areaW * 0.5f, acy + layout[i + 1] * areaH * 0.46f, pipSize, accent, theme)
                i += 2
            }
        } else {
            // Lá hình người: biểu tượng lớn trong vòng tròn
            val rad = min(areaW, areaH) * 0.46f
            stroke.color = withAlpha(theme.gold, 200)
            stroke.strokeWidth = w * 0.014f
            canvas.drawCircle(acx, acy, rad, stroke)
            fill.shader = RadialGradient(acx, acy, rad, withAlpha(accent, 90), withAlpha(accent, 0), Shader.TileMode.CLAMP)
            canvas.drawCircle(acx, acy, rad, fill)
            fill.shader = null
            glyph(canvas, card.suit, acx, acy, rad * 0.62f, accent, theme)
        }

        // Tên lá
        fitText(canvas, card.name, r.centerX(), r.bottom - h * 0.095f, w * 0.80f, w * 0.1f, true, theme.ink)
        fitText(canvas, card.enName, r.centerX(), r.bottom - h * 0.045f, w * 0.80f, w * 0.062f, false, withAlpha(theme.ink, 190))
        canvas.restore()
    }

    // ----- Biểu tượng 4 bộ (s = nửa chiều cao biểu tượng) -----
    private fun glyph(canvas: Canvas, suit: Int, cx: Float, cy: Float, s: Float, accent: Int, theme: TarotArtTheme) {
        fill.shader = null
        when (suit) {
            1 -> { // Gậy
                stroke.color = 0xFF8B5A2B.toInt()
                stroke.strokeWidth = s * 0.3f
                canvas.drawLine(cx - s * 0.35f, cy + s, cx + s * 0.35f, cy - s * 0.85f, stroke)
                fill.color = 0xFF4CAF50.toInt()
                for (k in 0 until 3) {
                    val t = 0.45f + k * 0.2f
                    val px = cx - s * 0.35f + s * 0.7f * t
                    val py = cy + s - s * 1.85f * t
                    canvas.save()
                    canvas.rotate(if (k % 2 == 0) -40f else 40f, px, py)
                    rect.set(px - s * 0.28f, py - s * 0.1f, px + s * 0.28f, py + s * 0.1f)
                    canvas.drawOval(rect, fill)
                    canvas.restore()
                }
            }
            2 -> { // Cốc
                path.reset()
                path.moveTo(cx - s * 0.7f, cy - s * 0.6f)
                path.lineTo(cx + s * 0.7f, cy - s * 0.6f)
                path.cubicTo(cx + s * 0.7f, cy + s * 0.2f, cx + s * 0.3f, cy + s * 0.25f, cx, cy + s * 0.25f)
                path.cubicTo(cx - s * 0.3f, cy + s * 0.25f, cx - s * 0.7f, cy + s * 0.2f, cx - s * 0.7f, cy - s * 0.6f)
                path.close()
                fill.color = accent
                canvas.drawPath(path, fill)
                stroke.color = theme.gold
                stroke.strokeWidth = s * 0.08f
                canvas.drawPath(path, stroke)
                fill.color = theme.gold
                canvas.drawRect(cx - s * 0.08f, cy + s * 0.25f, cx + s * 0.08f, cy + s * 0.75f, fill)
                rect.set(cx - s * 0.4f, cy + s * 0.75f, cx + s * 0.4f, cy + s * 0.9f)
                canvas.drawRoundRect(rect, s * 0.07f, s * 0.07f, fill)
            }
            3 -> { // Kiếm
                path.reset()
                path.moveTo(cx, cy - s)
                path.lineTo(cx + s * 0.14f, cy - s * 0.7f)
                path.lineTo(cx + s * 0.14f, cy + s * 0.35f)
                path.lineTo(cx - s * 0.14f, cy + s * 0.35f)
                path.lineTo(cx - s * 0.14f, cy - s * 0.7f)
                path.close()
                fill.color = accent
                canvas.drawPath(path, fill)
                fill.color = theme.gold
                rect.set(cx - s * 0.5f, cy + s * 0.35f, cx + s * 0.5f, cy + s * 0.47f)
                canvas.drawRoundRect(rect, s * 0.05f, s * 0.05f, fill)
                canvas.drawRect(cx - s * 0.07f, cy + s * 0.47f, cx + s * 0.07f, cy + s * 0.85f, fill)
                canvas.drawCircle(cx, cy + s * 0.93f, s * 0.11f, fill)
            }
            else -> { // Tiền (đồng xu + ngôi sao năm cánh)
                fill.color = withAlpha(accent, 200)
                canvas.drawCircle(cx, cy, s * 0.85f, fill)
                stroke.color = theme.gold
                stroke.strokeWidth = s * 0.09f
                canvas.drawCircle(cx, cy, s * 0.85f, stroke)
                path.reset()
                val rr = s * 0.58f
                for (k in 0 until 5) {
                    val a = (-PI / 2 + k * 2 * PI * 2 / 5).toFloat()
                    val px = cx + cos(a) * rr
                    val py = cy + sin(a) * rr
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                stroke.strokeWidth = s * 0.07f
                canvas.drawPath(path, stroke)
            }
        }
    }
}
