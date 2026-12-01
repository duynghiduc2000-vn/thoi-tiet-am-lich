package com.mrwind.vn

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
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
    /** Nền mặt bài tối hay sáng (suy ra từ màu nền) để chọn độ đậm các lớp hiệu ứng. */
    val isDark: Boolean get() = ((faceTop shr 16) and 0xFF) < 0x80

    companion object {
        val DARK = TarotArtTheme(0xFF1B1740.toInt(), 0xFF2D2466.toInt(), 0xFFF3E9C8.toInt(), 0xFFE8C26A.toInt())
        val LIGHT = TarotArtTheme(0xFFFFF6E0.toInt(), 0xFFF1DDAE.toInt(), 0xFF3A2A6B.toInt(), 0xFFB8862B.toInt())
    }
}

/**
 * Vẽ lá bài Tarot bằng Canvas (không cần ảnh): dùng chung cho màn hình (Compose, qua nativeCanvas)
 * và cho ảnh chia sẻ. Mỗi nơi tạo một đối tượng riêng (không chia sẻ giữa các luồng).
 *
 * Mặt trước: khung vàng kép + góc đá quý, ô tranh vòm có tia nắng, ánh sáng nền, sao, đồi,
 * vòng thiên văn (Ẩn chính / Át / lá hình người), biểu tượng bộ có đổ gradient, bảng tên.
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
    private val windowPath = Path()
    private val innerPath = Path()
    private val matrix = Matrix()
    private val rect = RectF()

    private val suitColors = intArrayOf(0xFFE8C26A.toInt(), 0xFFE2582D.toInt(), 0xFF3A86D8.toInt(), 0xFF8FA3C0.toInt(), 0xFF3E9B5A.toInt())

    /** Mỗi lá Ẩn chính một sắc riêng (thứ tự trùng majorEmoji). */
    private val majorAccent = intArrayOf(
        0xFFF2C94C.toInt(), // 0 Người Khờ
        0xFFE2582D.toInt(), // 1 Nhà Ảo Thuật
        0xFF5B7DD8.toInt(), // 2 Nữ Tư Tế
        0xFFE57399.toInt(), // 3 Hoàng Hậu
        0xFFD9472B.toInt(), // 4 Hoàng Đế
        0xFFB8862B.toInt(), // 5 Giáo Hoàng
        0xFFEC6FA0.toInt(), // 6 Tình Nhân
        0xFF4FA3D1.toInt(), // 7 Cỗ Xe
        0xFFF2A33A.toInt(), // 8 Sức Mạnh
        0xFF8FA3C0.toInt(), // 9 Ẩn Sĩ
        0xFF9B6BE0.toInt(), // 10 Bánh Xe
        0xFF58B6A0.toInt(), // 11 Công Lý
        0xFF3E9B9B.toInt(), // 12 Người Treo Ngược
        0xFF7A5A8C.toInt(), // 13 Thần Chết
        0xFF5FB4E8.toInt(), // 14 Điều Độ
        0xFFB0302A.toInt(), // 15 Ác Quỷ
        0xFFF08A24.toInt(), // 16 Tòa Tháp
        0xFF6FA8F0.toInt(), // 17 Ngôi Sao
        0xFF8D9BE8.toInt(), // 18 Mặt Trăng
        0xFFFFC233.toInt(), // 19 Mặt Trời
        0xFFE9B04A.toInt(), // 20 Phán Xét
        0xFF3E9B5A.toInt()  // 21 Thế Giới
    )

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

    /** Trộn hai màu (t = 0 -> a, t = 1 -> b), kết quả đục hoàn toàn. */
    private fun mix(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xFF
        val ag = (a shr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b shr 16) and 0xFF
        val bg = (b shr 8) and 0xFF
        val bb = b and 0xFF
        val rr = (ar + (br - ar) * t).toInt().coerceIn(0, 255)
        val gg = (ag + (bg - ag) * t).toInt().coerceIn(0, 255)
        val b2 = (ab + (bb - ab) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or b2
    }

    /** Số giả ngẫu nhiên ổn định trong [0, 1) (cùng lá bài luôn ra cùng bầu trời sao). */
    private fun hash01(i: Int, salt: Int): Float {
        var x = i * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFF) / 8388608f
    }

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

    /** Vẽ chữ co vừa chiều rộng; trả về bề rộng chữ sau khi co. */
    private fun fitText(canvas: Canvas, s: String, cx: Float, baseline: Float, maxW: Float, size: Float, bold: Boolean, color: Int): Float {
        text.typeface = Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        text.color = color
        var sz = size
        text.textSize = sz
        while (text.measureText(s) > maxW && sz > 6f) {
            sz -= 1f
            text.textSize = sz
        }
        canvas.drawText(s, cx, baseline, text)
        return text.measureText(s)
    }

    /** Hai đường viền vàng (dùng chung cho mặt trước và mặt sau). */
    private fun borders(canvas: Canvas, r: RectF, gold: Int) {
        val w = r.width()
        val radius = w * 0.07f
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

    private fun frame(canvas: Canvas, r: RectF, top: Int, bottom: Int, gold: Int) {
        val w = r.width()
        val radius = w * 0.07f
        fill.shader = LinearGradient(r.left, r.top, r.right, r.bottom, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        borders(canvas, r, gold)
    }

    /** Nền mặt trước: gradient 3 điểm + tối dần ở mép + vệt sáng chéo như giấy ép kim. */
    private fun faceFrame(canvas: Canvas, r: RectF, theme: TarotArtTheme) {
        val w = r.width()
        val radius = w * 0.07f
        val mid = mix(theme.faceTop, theme.faceBottom, 0.5f)
        fill.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(theme.faceTop, mid, theme.faceBottom), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        val vig = if (theme.isDark) 0xFF05031A.toInt() else 0xFF8A5A1E.toInt()
        fill.shader = RadialGradient(
            r.centerX(), r.centerY(), r.height() * 0.62f,
            withAlpha(vig, 0), withAlpha(vig, if (theme.isDark) 150 else 70), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = LinearGradient(
            r.left, r.top, r.right, r.top + r.height() * 0.55f,
            withAlpha(0xFFFFFFFF.toInt(), if (theme.isDark) 34 else 70), 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        borders(canvas, r, theme.gold)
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

    /** Đường viền ô tranh dạng vòm (nửa trên là bán nguyệt). */
    private fun archPath(p: Path, l: Float, t: Float, rt: Float, b: Float) {
        val aw = rt - l
        val cr = aw * 0.07f
        p.reset()
        p.moveTo(l, b - cr)
        p.lineTo(l, t + aw / 2f)
        rect.set(l, t, rt, t + aw)
        p.arcTo(rect, 180f, 180f, false)
        p.lineTo(rt, b - cr)
        p.quadTo(rt, b, rt - cr, b)
        p.lineTo(l + cr, b)
        p.quadTo(l, b, l, b - cr)
        p.close()
    }

    /** Vòng thiên văn: đĩa nền, vạch chia, 8 tia sáng. rad = bán kính vòng ngoài. */
    private fun ornateRing(canvas: Canvas, cx: Float, cy: Float, rad: Float, w: Float, theme: TarotArtTheme) {
        val gold = theme.gold
        fill.shader = null
        fill.color = if (theme.isDark) withAlpha(0xFF0A0722.toInt(), 120) else withAlpha(0xFFFFFFFF.toInt(), 110)
        canvas.drawCircle(cx, cy, rad * 0.76f, fill)
        stroke.color = withAlpha(gold, 200)
        stroke.strokeWidth = w * 0.009f
        canvas.drawCircle(cx, cy, rad * 0.76f, stroke)
        stroke.color = withAlpha(gold, 150)
        stroke.strokeWidth = w * 0.005f
        canvas.drawCircle(cx, cy, rad * 0.98f, stroke)
        stroke.color = withAlpha(gold, 170)
        for (k in 0 until 48) {
            val a = (k * 2 * PI / 48).toFloat()
            val r0 = rad * (if (k % 4 == 0) 0.82f else 0.88f)
            val r1 = rad * 0.94f
            canvas.drawLine(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, stroke)
        }
        for (k in 0 until 8) {
            val a = (k * PI / 4).toFloat()
            val big = k % 2 == 0
            sparkle(canvas, cx + cos(a) * rad, cy + sin(a) * rad, w * (if (big) 0.04f else 0.026f), withAlpha(gold, 230))
        }
    }

    /** Mặt trước lá bài. Lá ngược được xoay cả lá 180 độ như bài thật. */
    fun drawFace(canvas: Canvas, r: RectF, card: TarotCard, reversed: Boolean, theme: TarotArtTheme) {
        canvas.save()
        if (reversed) canvas.rotate(180f, r.centerX(), r.centerY())
        faceFrame(canvas, r, theme)

        val w = r.width()
        val h = r.height()
        val gold = theme.gold
        val dark = theme.isDark
        val accent = if (card.isMajor) majorAccent[card.rank.coerceIn(0, 21)] else suitColors[card.suit.coerceIn(0, 4)]
        val cx = r.centerX()

        // Đá quý ở 4 góc khung
        val ins = w * 0.065f
        sparkle(canvas, r.left + ins, r.top + ins, w * 0.038f, withAlpha(gold, 235))
        sparkle(canvas, r.right - ins, r.top + ins, w * 0.038f, withAlpha(gold, 235))
        sparkle(canvas, r.left + ins, r.bottom - ins, w * 0.038f, withAlpha(gold, 235))
        sparkle(canvas, r.right - ins, r.bottom - ins, w * 0.038f, withAlpha(gold, 235))

        // Số La Mã / số của lá, hai bên có đường kẻ + đá quý nhỏ
        val label = if (card.isMajor) TarotDeck.toRoman(card.rank) else when (card.rank) {
            1 -> "A"; 11 -> "Pg"; 12 -> "Kn"; 13 -> "Q"; 14 -> "K"; else -> card.rank.toString()
        }
        val labelBase = r.top + h * 0.112f
        val tw = fitText(canvas, label, cx, labelBase, w * 0.5f, w * 0.12f, true, gold)
        val lineY = labelBase - w * 0.04f
        val gap = tw / 2f + w * 0.045f
        val lineLen = min(w * 0.15f, w * 0.38f - gap)
        if (lineLen > w * 0.03f) {
            stroke.shader = null
            stroke.color = withAlpha(gold, 170)
            stroke.strokeWidth = w * 0.007f
            canvas.drawLine(cx - gap - lineLen, lineY, cx - gap, lineY, stroke)
            canvas.drawLine(cx + gap, lineY, cx + gap + lineLen, lineY, stroke)
            sparkle(canvas, cx - gap - lineLen, lineY, w * 0.022f, withAlpha(gold, 230))
            sparkle(canvas, cx + gap + lineLen, lineY, w * 0.022f, withAlpha(gold, 230))
        }

        // ----- Ô tranh dạng vòm -----
        val winTop = r.top + h * 0.145f
        val winBot = r.bottom - h * 0.225f
        val winW = w * 0.74f
        val wl = cx - winW / 2f
        val wr = cx + winW / 2f
        val winH = winBot - winTop
        val acx = cx
        val acy = winTop + winH * 0.52f
        archPath(windowPath, wl, winTop, wr, winBot)

        canvas.save()
        canvas.clipPath(windowPath)

        // Bầu trời: gradient pha màu của lá
        val skyTop = if (dark) mix(0xFF0B0824.toInt(), accent, 0.18f) else mix(0xFFFFFBEF.toInt(), accent, 0.22f)
        val skyBot = if (dark) mix(0xFF1A1450.toInt(), accent, 0.38f) else mix(0xFFF6E2B5.toInt(), accent, 0.45f)
        fill.shader = LinearGradient(0f, winTop, 0f, winBot, skyTop, skyBot, Shader.TileMode.CLAMP)
        canvas.drawRect(wl, winTop, wr, winBot, fill)

        // Tia nắng toả từ tâm
        fill.shader = null
        fill.color = withAlpha(mix(gold, accent, 0.4f), if (dark) 38 else 34)
        val n = 16
        for (k in 0 until n step 2) {
            val a0 = (k * 2 * PI / n).toFloat()
            val a1 = ((k + 1) * 2 * PI / n).toFloat()
            path.reset()
            path.moveTo(acx, acy)
            path.lineTo(acx + cos(a0) * winH, acy + sin(a0) * winH)
            path.lineTo(acx + cos(a1) * winH, acy + sin(a1) * winH)
            path.close()
            canvas.drawPath(path, fill)
        }

        // Quầng sáng ở tâm
        val glowR = min(winW, winH) * 0.56f
        fill.shader = RadialGradient(acx, acy, glowR, withAlpha(accent, 150), withAlpha(accent, 0), Shader.TileMode.CLAMP)
        canvas.drawCircle(acx, acy, glowR, fill)
        fill.shader = null

        // Sao trên nền trời (cố định theo từng lá)
        for (i in 0 until 14) {
            val sx = wl + hash01(card.id * 31 + i, 1) * winW
            val sy = winTop + hash01(card.id * 31 + i, 2) * winH * 0.7f
            val sz = w * (0.008f + hash01(card.id * 31 + i, 3) * 0.012f)
            val al = 110 + (hash01(card.id * 31 + i, 4) * 120f).toInt()
            sparkle(canvas, sx, sy, sz * 1.8f, withAlpha(if (dark) 0xFFFFF3C4.toInt() else gold, al))
        }

        // Hai lớp đồi phía dưới tạo chiều sâu
        fill.color = if (dark) withAlpha(0xFF050316.toInt(), 95) else withAlpha(0xFF6B4A1E.toInt(), 40)
        path.reset()
        path.moveTo(wl, winBot - winH * 0.16f)
        path.cubicTo(wl + winW * 0.3f, winBot - winH * 0.25f, wl + winW * 0.6f, winBot - winH * 0.08f, wr, winBot - winH * 0.18f)
        path.lineTo(wr, winBot)
        path.lineTo(wl, winBot)
        path.close()
        canvas.drawPath(path, fill)
        fill.color = if (dark) withAlpha(0xFF050316.toInt(), 130) else withAlpha(0xFF6B4A1E.toInt(), 60)
        path.reset()
        path.moveTo(wl, winBot - winH * 0.07f)
        path.cubicTo(wl + winW * 0.35f, winBot - winH * 0.02f, wl + winW * 0.65f, winBot - winH * 0.13f, wr, winBot - winH * 0.06f)
        path.lineTo(wr, winBot)
        path.lineTo(wl, winBot)
        path.close()
        canvas.drawPath(path, fill)

        // Chủ thể của lá
        if (card.isMajor) {
            val rad = min(winW, winH) * 0.40f
            ornateRing(canvas, acx, acy, rad, w, theme)
            text.typeface = Typeface.DEFAULT
            text.textSize = rad * 0.9f
            text.color = theme.ink
            text.setShadowLayer(rad * 0.08f, 0f, rad * 0.04f, 0x66000000)
            val fm = text.fontMetrics
            canvas.drawText(majorEmoji[card.rank.coerceIn(0, 21)], acx, acy - (fm.ascent + fm.descent) / 2f, text)
            text.clearShadowLayer()
        } else if (card.rank == 1) {
            val rad = min(winW, winH) * 0.36f
            ornateRing(canvas, acx, acy, rad, w, theme)
            glyph(canvas, card.suit, acx, acy, rad * 0.6f, accent, theme)
        } else if (card.rank <= 10) {
            val areaW = w * 0.62f
            val areaH = winH * 0.9f
            val layout = pips[card.rank - 1]
            val pipSize = min(areaW * 0.2f, areaH * 0.105f)
            var i = 0
            while (i < layout.size) {
                glyph(canvas, card.suit, acx + layout[i] * areaW * 0.5f, acy + layout[i + 1] * areaH * 0.45f, pipSize, accent, theme)
                i += 2
            }
        } else {
            // Lá hình người: vòng thiên văn + biểu tượng bộ + huy hiệu (vương miện / khiên / sao) trên đỉnh vòng
            val rad = min(winW, winH) * 0.40f
            ornateRing(canvas, acx, acy, rad, w, theme)
            glyph(canvas, card.suit, acx, acy, rad * 0.58f, accent, theme)
            courtEmblem(canvas, card.rank, acx, acy - rad, w * 0.07f, theme)
        }
        canvas.restore() // hết vùng cắt ô tranh

        // Viền kép ô tranh
        fill.shader = null
        stroke.color = gold
        stroke.strokeWidth = w * 0.016f
        canvas.drawPath(windowPath, stroke)
        matrix.setScale(0.95f, 0.965f, acx, (winTop + winBot) / 2f)
        windowPath.transform(matrix, innerPath)
        stroke.color = withAlpha(gold, 120)
        stroke.strokeWidth = w * 0.006f
        canvas.drawPath(innerPath, stroke)

        // Bảng tên
        rect.set(r.left + w * 0.1f, r.bottom - h * 0.21f, r.right - w * 0.1f, r.bottom - h * 0.06f)
        fill.color = withAlpha(gold, if (dark) 26 else 40)
        canvas.drawRoundRect(rect, w * 0.04f, w * 0.04f, fill)
        stroke.color = withAlpha(gold, 130)
        stroke.strokeWidth = w * 0.006f
        canvas.drawRoundRect(rect, w * 0.04f, w * 0.04f, stroke)
        fitText(canvas, card.name, cx, r.bottom - h * 0.125f, w * 0.76f, w * 0.1f, true, theme.ink)
        fitText(canvas, card.enName, cx, r.bottom - h * 0.078f, w * 0.76f, w * 0.058f, false, withAlpha(theme.ink, 200))
        canvas.restore()
    }

    /** Huy hiệu lá hình người: Vua = vương miện 5 mũi, Nữ Hoàng = 3 mũi + ngọc, Hiệp Sĩ = khiên, Thị Đồng = sao. */
    private fun courtEmblem(canvas: Canvas, rank: Int, cx: Float, cy: Float, s: Float, theme: TarotArtTheme) {
        val gold = theme.gold
        val backing = if (theme.isDark) 0xFF1B1740.toInt() else 0xFFFFF6E0.toInt()
        fill.shader = null
        fill.color = backing
        canvas.drawCircle(cx, cy, s * 1.35f, fill)
        stroke.color = gold
        stroke.strokeWidth = s * 0.12f
        canvas.drawCircle(cx, cy, s * 1.35f, stroke)
        fill.color = gold
        when (rank) {
            14, 13 -> {
                val pts = if (rank == 14) 5 else 3
                val bl = cx - s * 0.85f
                val br = cx + s * 0.85f
                val by = cy + s * 0.6f
                val ty = cy - s * 0.65f
                val vy = cy - s * 0.05f
                path.reset()
                path.moveTo(bl, by)
                for (k in 0 until pts) {
                    val x = bl + (br - bl) * k / (pts - 1)
                    path.lineTo(x, ty)
                    if (k < pts - 1) {
                        val x2 = bl + (br - bl) * (k + 1) / (pts - 1)
                        path.lineTo((x + x2) / 2f, vy)
                    }
                }
                path.lineTo(br, by)
                path.close()
                canvas.drawPath(path, fill)
                rect.set(bl, by - s * 0.05f, br, by + s * 0.25f)
                canvas.drawRoundRect(rect, s * 0.08f, s * 0.08f, fill)
                if (rank == 13) {
                    fill.color = 0xFFFFFFFF.toInt()
                    for (k in 0 until pts) {
                        canvas.drawCircle(bl + (br - bl) * k / (pts - 1), ty, s * 0.11f, fill)
                    }
                }
            }
            12 -> {
                path.reset()
                path.moveTo(cx - s * 0.7f, cy - s * 0.7f)
                path.lineTo(cx + s * 0.7f, cy - s * 0.7f)
                path.lineTo(cx + s * 0.7f, cy + s * 0.1f)
                path.quadTo(cx + s * 0.7f, cy + s * 0.7f, cx, cy + s * 0.95f)
                path.quadTo(cx - s * 0.7f, cy + s * 0.7f, cx - s * 0.7f, cy + s * 0.1f)
                path.close()
                canvas.drawPath(path, fill)
                stroke.color = backing
                stroke.strokeWidth = s * 0.12f
                canvas.drawLine(cx, cy - s * 0.55f, cx, cy + s * 0.7f, stroke)
                canvas.drawLine(cx - s * 0.5f, cy - s * 0.1f, cx + s * 0.5f, cy - s * 0.1f, stroke)
            }
            else -> sparkle(canvas, cx, cy, s * 1.0f, gold)
        }
    }

    // ----- Biểu tượng 4 bộ (s = nửa chiều cao biểu tượng) -----
    private fun glyph(canvas: Canvas, suit: Int, cx: Float, cy: Float, s: Float, accent: Int, theme: TarotArtTheme) {
        fill.shader = null
        val light = mix(accent, 0xFFFFFFFF.toInt(), 0.45f)
        when (suit) {
            1 -> { // Gậy
                stroke.color = 0xFF6E431D.toInt()
                stroke.strokeWidth = s * 0.3f
                canvas.drawLine(cx - s * 0.35f, cy + s, cx + s * 0.35f, cy - s * 0.85f, stroke)
                stroke.color = 0xFFB07A3E.toInt()
                stroke.strokeWidth = s * 0.09f
                canvas.drawLine(cx - s * 0.42f, cy + s, cx + s * 0.28f, cy - s * 0.85f, stroke)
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
                sparkle(canvas, cx + s * 0.35f, cy - s * 0.95f, s * 0.3f, withAlpha(theme.gold, 235))
            }
            2 -> { // Cốc
                path.reset()
                path.moveTo(cx - s * 0.7f, cy - s * 0.6f)
                path.lineTo(cx + s * 0.7f, cy - s * 0.6f)
                path.cubicTo(cx + s * 0.7f, cy + s * 0.2f, cx + s * 0.3f, cy + s * 0.25f, cx, cy + s * 0.25f)
                path.cubicTo(cx - s * 0.3f, cy + s * 0.25f, cx - s * 0.7f, cy + s * 0.2f, cx - s * 0.7f, cy - s * 0.6f)
                path.close()
                fill.shader = LinearGradient(cx, cy - s * 0.6f, cx, cy + s * 0.25f, light, accent, Shader.TileMode.CLAMP)
                canvas.drawPath(path, fill)
                fill.shader = null
                stroke.color = theme.gold
                stroke.strokeWidth = s * 0.08f
                canvas.drawPath(path, stroke)
                fill.color = withAlpha(light, 235)
                rect.set(cx - s * 0.62f, cy - s * 0.68f, cx + s * 0.62f, cy - s * 0.5f)
                canvas.drawOval(rect, fill)
                fill.color = withAlpha(0xFFFFFFFF.toInt(), 90)
                rect.set(cx - s * 0.5f, cy - s * 0.35f, cx - s * 0.3f, cy + s * 0.02f)
                canvas.drawOval(rect, fill)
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
                fill.shader = LinearGradient(cx - s * 0.14f, cy, cx + s * 0.14f, cy, light, accent, Shader.TileMode.CLAMP)
                canvas.drawPath(path, fill)
                fill.shader = null
                stroke.color = withAlpha(0xFFFFFFFF.toInt(), 130)
                stroke.strokeWidth = s * 0.03f
                canvas.drawLine(cx, cy - s * 0.8f, cx, cy + s * 0.28f, stroke)
                fill.color = theme.gold
                rect.set(cx - s * 0.5f, cy + s * 0.35f, cx + s * 0.5f, cy + s * 0.47f)
                canvas.drawRoundRect(rect, s * 0.05f, s * 0.05f, fill)
                canvas.drawRect(cx - s * 0.07f, cy + s * 0.47f, cx + s * 0.07f, cy + s * 0.85f, fill)
                canvas.drawCircle(cx, cy + s * 0.93f, s * 0.11f, fill)
                fill.color = accent
                canvas.drawCircle(cx, cy + s * 0.41f, s * 0.06f, fill)
            }
            else -> { // Tiền (đồng xu + ngôi sao năm cánh)
                fill.shader = RadialGradient(cx - s * 0.25f, cy - s * 0.25f, s * 1.1f, light, withAlpha(accent, 235), Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, s * 0.85f, fill)
                fill.shader = null
                stroke.color = theme.gold
                stroke.strokeWidth = s * 0.09f
                canvas.drawCircle(cx, cy, s * 0.85f, stroke)
                stroke.color = withAlpha(theme.gold, 170)
                stroke.strokeWidth = s * 0.04f
                canvas.drawCircle(cx, cy, s * 0.7f, stroke)
                path.reset()
                val rr = s * 0.58f
                for (k in 0 until 5) {
                    val a = (-PI / 2 + k * 2 * PI * 2 / 5).toFloat()
                    val px = cx + cos(a) * rr
                    val py = cy + sin(a) * rr
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                stroke.color = theme.gold
                stroke.strokeWidth = s * 0.07f
                canvas.drawPath(path, stroke)
            }
        }
    }
}
