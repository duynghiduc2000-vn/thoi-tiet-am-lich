package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tạo ảnh "Chia sẻ thành tựu" cho một huy hiệu (1080x1350, tỉ lệ 4:5 giống thẻ thời tiết).
 * Ảnh được lưu bằng [ShareCardHelper.saveToGalleryAsync] vào Pictures/ThoiTietAmLich.
 */
object BadgeShareCard {
    private const val W = 1080
    private const val H = 1350

    private class Look(
        val bgTop: Int,
        val bgBottom: Int,
        val ring: IntArray,
        val faceTop: Int,
        val faceBottom: Int,
        val glyph: Int,
        val glow: Int,
        val ribbon: Int
    )

    private fun c(v: Long): Int = v.toInt()

    // Cùng bảng màu với huy hiệu trong app: Đồng, Bạc, Vàng, Đỏ, Siêu cấp, Huyền thoại, rồi 5 hạng Mùng 1 Tết (6..10)
    private val LOOKS = listOf(
        Look(
            c(0xFF3B2314), c(0xFF9A5B26),
            intArrayOf(c(0xFFF2B27A), c(0xFFB8702F), c(0xFF8A4F1D)),
            c(0xFFFFF3E4), c(0xFFFFD9B0), c(0xFFA85F25), c(0xFFFFB074), c(0xFFB8702F)
        ),
        Look(
            c(0xFF1F2733), c(0xFF667284),
            intArrayOf(c(0xFFF4F6FA), c(0xFFA9B2BF), c(0xFF6F7885)),
            c(0xFFFFFFFF), c(0xFFE3E8EF), c(0xFF5E6877), c(0xFFD6E4FF), c(0xFF8A94A3)
        ),
        Look(
            c(0xFF3A2A05), c(0xFFB07A00),
            intArrayOf(c(0xFFFFEC8F), c(0xFFFFC107), c(0xFFC78500)),
            c(0xFFFFFBE6), c(0xFFFFEDA6), c(0xFFB87800), c(0xFFFFD54F), c(0xFFD99A00)
        ),
        Look(
            c(0xFF4A0B0F), c(0xFFB3262B),
            intArrayOf(c(0xFFFF8A80), c(0xFFE53935), c(0xFF8E0F14)),
            c(0xFFFFF1F0), c(0xFFFFC4BF), c(0xFFC62828), c(0xFFFF5252), c(0xFFD32F2F)
        ),
        Look(
            c(0xFF1B1146), c(0xFF6A1B9A),
            intArrayOf(
                c(0xFFFF4DA6), c(0xFFFFB300), c(0xFF69F0AE),
                c(0xFF40C4FF), c(0xFFB388FF), c(0xFFFF4DA6)
            ),
            c(0xFFFFFFFF), c(0xFFF3E5FF), c(0xFF7B1FA2), c(0xFFE040FB), c(0xFF8E24AA)
        ),
        Look(
            c(0xFF0B0A24), c(0xFF3A2C8A),
            intArrayOf(
                c(0xFFFFF59D), c(0xFF4DD0E1), c(0xFFB388FF),
                c(0xFFFF80AB), c(0xFFFFF59D)
            ),
            c(0xFF4A3A9A), c(0xFF150E38), c(0xFFFFE082), c(0xFF7C4DFF), c(0xFF5E35B1)
        ),
        // 6..10 - Mùng 1 Tết (đỏ + vàng kim, rực dần theo mốc)
        Look(
            c(0xFF4A0000), c(0xFFB71C1C),
            intArrayOf(c(0xFFFFE082), c(0xFFFF5252), c(0xFFFFD740), c(0xFFFF5252), c(0xFFFFE082)),
            c(0xFFFFF8E1), c(0xFFFFCDD2), c(0xFFC62828), c(0xFFFFC400), c(0xFFC62828)
        ),
        Look(
            c(0xFF3F0000), c(0xFFC62828),
            intArrayOf(c(0xFFFFF176), c(0xFFE53935), c(0xFFFFC107), c(0xFFFF1744), c(0xFFFFF176)),
            c(0xFFFFF3E0), c(0xFFFFAB91), c(0xFFC62828), c(0xFFFFCA28), c(0xFFB71C1C)
        ),
        Look(
            c(0xFF350000), c(0xFFD32F2F),
            intArrayOf(c(0xFFFFF59D), c(0xFFFF1744), c(0xFFFFD600), c(0xFFD50000), c(0xFFFFF59D)),
            c(0xFFFF8A65), c(0xFFD32F2F), c(0xFFFFD54F), c(0xFFFFD600), c(0xFFB71C1C)
        ),
        Look(
            c(0xFF2A0000), c(0xFFE53935),
            intArrayOf(c(0xFFFFFFFF), c(0xFFFFD600), c(0xFFFF1744), c(0xFFFFAB00), c(0xFFFFFFFF)),
            c(0xFFE53935), c(0xFF8E0F14), c(0xFFFFE082), c(0xFFFFD600), c(0xFF9B0000)
        ),
        Look(
            c(0xFF1F0000), c(0xFFD50000),
            intArrayOf(c(0xFFFFF59D), c(0xFFFFD600), c(0xFFFFFFFF), c(0xFFFF1744), c(0xFFFFAB00), c(0xFFFFF59D)),
            c(0xFFD50000), c(0xFF4A0000), c(0xFFFFF176), c(0xFFFFEA00), c(0xFF8E0F14)
        )
    )

    /** Số ngôi sao lấp lánh vẽ quanh huy hiệu, tăng dần theo hạng (đồng = không có). */
    private val STAR_COUNT = listOf(0, 5, 8, 11, 16, 22, 30, 38, 46, 56, 70)

    private fun withAlpha(color: Int, a: Int): Int = (color and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    private fun fill(color: Int, a: Int = 255): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = a.coerceIn(0, 255)
        style = Paint.Style.FILL
    }

    private fun stroke(color: Int, a: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = a.coerceIn(0, 255)
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun text(size: Float, bold: Boolean = false, color: Int = Color.WHITE, alpha: Int = 255): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha
            textSize = size
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 2f, 0x80000000.toInt())
        }

    /** Vẽ chữ căn giữa theo trục ngang, tự thu nhỏ nếu dài hơn [maxWidth]. */
    private fun drawFitted(canvas: Canvas, s: String, cx: Float, baseline: Float, p: TextPaint, maxWidth: Float = 940f) {
        while (p.measureText(s) > maxWidth && p.textSize > 18f) {
            p.textSize -= 2f
        }
        canvas.drawText(s, cx, baseline, p)
    }

    private fun sparkle(canvas: Canvas, cx: Float, cy: Float, s: Float, paint: Paint) {
        val path = Path()
        path.moveTo(cx, cy - s)
        path.quadTo(cx, cy, cx + s, cy)
        path.quadTo(cx, cy, cx, cy + s)
        path.quadTo(cx, cy, cx - s, cy)
        path.quadTo(cx, cy, cx, cy - s)
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawMedal(canvas: Canvas, badge: BadgeDef, cx: Float, cy: Float, r: Float, rnd: Random) {
        val tier = badge.tier.coerceIn(0, LOOKS.lastIndex)
        val look = LOOKS[tier]

        // Tia sáng phía sau (từ hạng Vàng)
        if (tier >= 2) {
            val rays = Path()
            val n = if (tier >= TET_FIRST_TIER) 24 else 12
            val len = r * 1.95f
            for (i in 0 until n) {
                val a0 = (i * 2.0 * PI / n).toFloat()
                val a1 = a0 + (PI / n * 0.85).toFloat()
                rays.moveTo(cx, cy)
                rays.lineTo(cx + cos(a0) * len, cy + sin(a0) * len)
                rays.lineTo(cx + cos(a1) * len, cy + sin(a1) * len)
                rays.close()
            }
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, len,
                    intArrayOf(withAlpha(look.glow, 120), withAlpha(look.glow, 0)),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(rays, rayPaint)
        }

        // Vầng sáng
        val glowAlpha = 70 + tier * 28
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.45f,
                intArrayOf(withAlpha(look.glow, glowAlpha), withAlpha(look.glow, 0)),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r * 1.45f, glowPaint)

        // Viền
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (tier >= 4) {
                SweepGradient(cx, cy, look.ring, null)
            } else {
                LinearGradient(cx - r, cy - r, cx + r, cy + r, look.ring, null, Shader.TileMode.CLAMP)
            }
        }
        canvas.drawCircle(cx, cy, r, ringPaint)
        canvas.drawCircle(cx, cy, r, stroke(Color.BLACK, 40, r * 0.02f))

        // Mặt
        val rf = r * 0.78f
        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - rf, cx, cy + rf, look.faceTop, look.faceBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, rf, facePaint)
        canvas.drawCircle(cx, cy, rf, stroke(Color.WHITE, 140, r * 0.03f))
        canvas.drawArc(
            RectF(cx - r * 0.92f, cy - r * 0.92f, cx + r * 0.92f, cy + r * 0.92f),
            200f, 55f, false, stroke(Color.WHITE, 100, r * 0.05f)
        )

        if (badge.track == BadgeTrack.CHECKIN) {
            // Tờ lịch + số ngày
            val cw = r * 0.92f
            val ch = r * 0.86f
            val left = cx - cw / 2f
            val top = cy - ch / 2f + r * 0.06f
            val sw = r * 0.07f
            val line = stroke(look.glyph, 255, sw)
            canvas.drawRoundRect(RectF(left, top, left + cw, top + ch), r * 0.12f, r * 0.12f, line)
            canvas.drawLine(left + cw * 0.28f, top - r * 0.10f, left + cw * 0.28f, top + r * 0.10f, line)
            canvas.drawLine(left + cw * 0.72f, top - r * 0.10f, left + cw * 0.72f, top + r * 0.10f, line)
            canvas.drawLine(left, top + ch * 0.22f, left + cw, top + ch * 0.22f, stroke(look.glyph, 255, sw * 0.7f))

            val label = badge.days.toString()
            val num = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = look.glyph
                textSize = if (label.length >= 3) r * 0.42f else r * 0.56f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = num.fontMetrics
            val ty = top + ch * 0.62f
            canvas.drawText(label, cx, ty - (fm.ascent + fm.descent) / 2f, num)
        } else {
            // Emoji + dải số ngày
            val emoji = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = r * 0.78f
                textAlign = Paint.Align.CENTER
            }
            val fm = emoji.fontMetrics
            val ey = cy - r * 0.10f
            canvas.drawText(badge.glyph, cx, ey - (fm.ascent + fm.descent) / 2f, emoji)

            val label = badge.ribbonLabel
            val rp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = r * 0.26f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val tw = rp.measureText(label)
            val rh = r * 0.34f
            val ry = cy + r * 0.74f
            val rect = RectF(cx - tw / 2f - r * 0.22f, ry - rh / 2f, cx + tw / 2f + r * 0.22f, ry + rh / 2f)
            canvas.drawRoundRect(rect, rh / 2f, rh / 2f, fill(look.ribbon))
            canvas.drawRoundRect(rect, rh / 2f, rh / 2f, stroke(Color.WHITE, 160, r * 0.02f))
            val rfm = rp.fontMetrics
            canvas.drawText(label, cx, ry - (rfm.ascent + rfm.descent) / 2f, rp)
        }

        // Pháo hoa Mùng 1 Tết: tia vàng bắn tỏa quanh huy hiệu, càng nhiều năm càng nhiều tia
        if (tier >= TET_FIRST_TIER) {
            val n = 14 + (tier - TET_FIRST_TIER) * 4
            val lineP = stroke(look.glow, 220, r * 0.025f)
            val whiteP = fill(Color.WHITE, 235)
            val goldP = fill(look.glow, 240)
            for (i in 0 until n) {
                val ang = (i * 2.0 * PI / n).toFloat() + rnd.nextFloat() * 0.15f
                val d0 = r * (1.08f + rnd.nextFloat() * 0.08f)
                val d1 = d0 + r * (0.18f + rnd.nextFloat() * 0.30f)
                val x1 = cx + cos(ang) * d1
                val y1 = cy + sin(ang) * d1
                canvas.drawLine(cx + cos(ang) * d0, cy + sin(ang) * d0, x1, y1, lineP)
                sparkle(canvas, x1, y1, r * (0.05f + rnd.nextFloat() * 0.07f), if (i % 2 == 0) whiteP else goldP)
            }
        }

        // Mùng 1 Tết: bụi vàng + hoa mai / hoa đào bay quanh huy hiệu, càng nhiều năm càng dày
        if (tier >= TET_FIRST_TIER) {
            val lvl = tier - TET_FIRST_TIER + 1
            val dust = fill(look.glow, 230)
            val white = fill(Color.WHITE, 230)
            repeat(30 + lvl * 20) { i ->
                val ang = rnd.nextFloat() * (2f * PI.toFloat())
                val dist = r * (0.3f + rnd.nextFloat() * 1.35f)
                canvas.drawCircle(cx + cos(ang) * dist, cy + sin(ang) * dist, 2f + rnd.nextFloat() * 5f, if (i % 2 == 0) dust else white)
            }
            repeat(3 + lvl * 2) { i ->
                val ang = rnd.nextFloat() * (2f * PI.toFloat())
                val dist = r * (0.9f + rnd.nextFloat() * 0.6f)
                val fx = cx + cos(ang) * dist
                val fy = cy + sin(ang) * dist
                val fr = r * (0.06f + rnd.nextFloat() * 0.05f)
                val petal = fill(if (i % 2 == 0) c(0xFFFFD600) else c(0xFFFF80AB), 240)
                val rot = rnd.nextFloat() * (2f * PI.toFloat())
                for (k in 0 until 5) {
                    val a = rot + k * (2f * PI.toFloat()) / 5f
                    canvas.drawCircle(fx + cos(a) * fr * 0.55f, fy + sin(a) * fr * 0.55f, fr * 0.46f, petal)
                }
                canvas.drawCircle(fx, fy, fr * 0.26f, fill(c(0xFFFF6F00), 240))
            }
        }

        // Ngôi sao lấp lánh quanh huy hiệu (đồng: không có; càng cao hạng càng nhiều)
        val stars = STAR_COUNT[tier]
        val starPaint = fill(Color.WHITE, 235)
        for (i in 0 until stars) {
            val ang = rnd.nextFloat() * (2f * PI.toFloat())
            val dist = r * (0.45f + rnd.nextFloat() * 1.05f)
            val s = r * (0.07f + rnd.nextFloat() * 0.12f)
            sparkle(canvas, cx + cos(ang) * dist, cy + sin(ang) * dist, s, starPaint)
        }
    }

    /**
     * Vẽ thẻ ảnh thành tựu. Nên gọi ở luồng nền.
     * @param achievedDate ngày đạt huy hiệu dạng yyyy-MM-dd
     * @param currentStreak chuỗi hiện tại của nhóm huy hiệu này
     * @param bestStreak chuỗi dài nhất của nhóm huy hiệu này
     */
    fun render(
        context: Context,
        badge: BadgeDef,
        achievedDate: String,
        currentStreak: Int,
        bestStreak: Int,
        seed: Int = Random.nextInt()
    ): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed)
        val tier = badge.tier.coerceIn(0, LOOKS.lastIndex)
        val look = LOOKS[tier]

        // Nền
        canvas.drawRect(
            0f, 0f, W.toFloat(), H.toFloat(),
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, H.toFloat(), look.bgTop, look.bgBottom, Shader.TileMode.CLAMP)
            }
        )
        // Ánh sáng nền sau huy hiệu
        canvas.drawCircle(
            W / 2f, 560f, 620f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    W / 2f, 560f, 620f,
                    intArrayOf(withAlpha(look.glow, 90), withAlpha(look.glow, 0)),
                    null, Shader.TileMode.CLAMP
                )
            }
        )
        // Sao nhỏ rải trên nền (từ hạng Bạc)
        if (tier >= 1) {
            val bg = fill(Color.WHITE, 120)
            repeat(10 + tier * 5) {
                sparkle(canvas, rnd.nextFloat() * W, rnd.nextFloat() * H, 8f + rnd.nextFloat() * 16f, bg)
            }
        }

        // Tiêu đề
        canvas.drawText("THÀNH TỰU MỚI", W / 2f, 150f, text(44f, bold = true, alpha = 215).apply { letterSpacing = 0.12f })
        canvas.drawText(
            "${badge.track.emoji} ${badge.track.title}",
            W / 2f, 215f, text(34f, alpha = 190)
        )

        // Huy hiệu
        drawMedal(canvas, badge, W / 2f, 590f, 270f, rnd)

        // Tên + hạng + mô tả
        drawFitted(canvas, badge.name, W / 2f, 985f, text(78f, bold = true))

        val chipText = "Hạng ${badge.tierName}"
        val chipPaint = text(34f, bold = true)
        val chipW = chipPaint.measureText(chipText) + 80f
        val chipRect = RectF(W / 2f - chipW / 2f, 1020f, W / 2f + chipW / 2f, 1082f)
        canvas.drawRoundRect(chipRect, 31f, 31f, fill(look.glow, 70))
        canvas.drawRoundRect(chipRect, 31f, 31f, stroke(Color.WHITE, 150, 2f))
        canvas.drawText(chipText, W / 2f, 1063f, chipPaint)

        drawFitted(canvas, badge.description, W / 2f, 1150f, text(34f, alpha = 225), maxWidth = 640f)
        drawFitted(
            canvas,
            "Đạt ngày ${BadgeHelper.displayDate(achievedDate)}",
            W / 2f, 1210f, text(36f, bold = true), maxWidth = 640f
        )
        val streakLine = if (badge.track == BadgeTrack.TET) {
            "🧧 Đã mở app đúng Mùng 1 Tết liên tiếp ${badge.days} năm"
        } else if (badge.track == BadgeTrack.CARE) {
            "🎂 Đã lưu sinh nhật của ${badge.days} người thân quen"
        } else if (badge.track == BadgeTrack.DIARY) {
            "📓 Đã viết nhật kí tổng cộng ${badge.milestoneLabel}"
        } else if (badge.track.cumulative) {
            "🔮 Đã xem tử vi tổng cộng ${badge.days} ngày"
        } else if (currentStreak > 0) {
            "🔥 Chuỗi hiện tại $currentStreak ngày • Dài nhất $bestStreak ngày"
        } else {
            "Chuỗi dài nhất $bestStreak ngày"
        }
        drawFitted(canvas, streakLine, W / 2f, 1262f, text(30f, alpha = 200), maxWidth = 640f)

        val appName = try {
            context.getString(R.string.app_name)
        } catch (_: Exception) {
            "Thời tiết và Âm lịch"
        }
        canvas.drawText(appName, W / 2f, 1302f, text(28f, alpha = 160))
        canvas.drawText("by Mr.Wind", W / 2f, 1334f, text(22f, alpha = 130))
        // Mã QR tải app ở góc dưới bên phải
        QrCodeGen.drawDownloadQr(canvas, W, H)
        return bmp
    }

    suspend fun renderAsync(
        context: Context,
        badge: BadgeDef,
        achievedDate: String,
        currentStreak: Int,
        bestStreak: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        render(context, badge, achievedDate, currentStreak, bestStreak)
    }
}
