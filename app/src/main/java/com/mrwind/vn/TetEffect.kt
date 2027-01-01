package com.mrwind.vn

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * HIỆU ỨNG TẾT (nền ứng dụng)
 *  - Pháo hoa nổ nhẹ phía sau nội dung
 *  - Cây mai (miền Trung / Nam) hoặc cây đào (miền Bắc) đung đưa trong gió ở góc dưới bên phải
 *  - Cánh hoa rơi chậm
 *  - Nồi bánh chưng đang nấu ở góc dưới bên trái (lửa, hơi nước, tàn lửa)
 *  - Bao lì xì + đồng xu vàng rơi xoay khắp màn hình
 *
 * Tất cả chạy trên Canvas, một vòng lặp 60s (mọi chuyển động dùng t * số nguyên nên lặp liền mạch,
 * giống TopWeatherCanvasEffect). Đọc State ngay trong khối vẽ -> chỉ vẽ lại Canvas, không recompose.
 */

/** Vĩ độ từ ngưỡng này trở lên (khoảng đèo Ngang) dùng cây đào, thấp hơn dùng cây mai. */
private const val TET_NORTH_LAT_THRESHOLD = 18.0

private const val TET_TWO_PI = (2.0 * PI).toFloat()
private const val TET_DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * CHỈ ĐỂ TEST: true -> hiệu ứng Tết hiện mọi ngày. Test xong đặt lại false để hiệu ứng
 * tự bật đúng dịp (26 tháng Chạp -> mùng 5 tháng Giêng).
 */
private const val TET_FORCE_ON_FOR_TEST = true

/** CHỈ ĐỂ TEST: đặt TetTreeKind.DAO hoặc TetTreeKind.MAI để ép loại cây; null = chọn theo vị trí. */
private val TET_TEST_TREE: TetTreeKind? = null

enum class TetTreeKind { MAI, DAO }

fun tetTreeKindForLatitude(latitude: Double): TetTreeKind =
    if (latitude >= TET_NORTH_LAT_THRESHOLD) TetTreeKind.DAO else TetTreeKind.MAI

/**
 * Dùng sau khi test xong: truyền ngày âm lịch hôm nay (lấy từ solarToLunarParts) để biết có đang trong
 * dịp Tết không: 26 tháng Chạp -> mùng 5 tháng Giêng.
 */
fun tetIsTetSeason(lunarDay: Int, lunarMonth: Int, isLeap: Boolean): Boolean =
    TET_FORCE_ON_FOR_TEST ||
        (!isLeap && ((lunarMonth == 12 && lunarDay >= 26) || (lunarMonth == 1 && lunarDay <= 5)))

// ---------------------------------------------------------------------------------------------
// Màu
// ---------------------------------------------------------------------------------------------

private class TetPalette(
    val branch: Color,
    val fallingPetal: Color,
    val sparks: List<Color>
)

private fun tetPalette(kind: TetTreeKind, isDark: Boolean): TetPalette {
    val sparks = if (isDark) {
        listOf(Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFFF8A80), Color(0xFFFFF3C4))
    } else {
        listOf(Color(0xFFFFA000), Color(0xFFE64A19), Color(0xFFD81B60), Color(0xFFC62828))
    }
    return if (kind == TetTreeKind.MAI) {
        TetPalette(
            branch = if (isDark) Color(0xFF8D6E4A) else Color(0xFF5D4037),
            fallingPetal = if (isDark) Color(0xFFFFD54F) else Color(0xFFF9A825),
            sparks = sparks
        )
    } else {
        TetPalette(
            branch = if (isDark) Color(0xFF8A5A4A) else Color(0xFF5A3A2E),
            fallingPetal = if (isDark) Color(0xFFF8BBD0) else Color(0xFFEC6FA0),
            sparks = sparks
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Tiện ích
// ---------------------------------------------------------------------------------------------

private fun tetFract(v: Float): Float = v - floor(v)

private fun tetEaseOut(p: Float): Float {
    val q = 1f - p
    return 1f - q * q * q
}

private fun tetRotate(v: Offset, deg: Float): Offset {
    val r = deg * TET_DEG_TO_RAD
    val c = cos(r)
    val s = sin(r)
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

// ---------------------------------------------------------------------------------------------
// Cây mai / đào
// ---------------------------------------------------------------------------------------------

/** [image] = hoa / nụ đã vẽ sẵn một lần bằng FlowerArt (cùng nét với widget), mỗi khung hình chỉ dán lại. */
private class TetFlower(val topLeft: Offset, val image: ImageBitmap)

private class TetLimb(
    val path: Path,
    val start: Offset,
    val widthDp: Float,
    val phase: Float,
    val freq: Int,
    val depth: Int
) {
    /** Các điểm dọc cành (chia đều) để vẽ cành thuôn dần. */
    var points: List<Offset> = emptyList()
    val children = ArrayList<TetLimb>()
    val flowers = ArrayList<TetFlower>()
}

private class TetTreeCache {
    var w = 0f
    var h = 0f
    var kind: TetTreeKind? = null
    var root: TetLimb? = null
}

/** Vẽ sẵn một bông hoa / nụ vào ảnh nhỏ, tâm ảnh nằm đúng [pos]. */
private fun tetRenderFlower(pos: Offset, r: Float, turn: Float, bud: Boolean, mai: Boolean): TetFlower {
    val half = ceil(r * 2.3f).toInt() + 2 // đủ chỗ cho cánh, cuống nụ và lá non
    val bmp = Bitmap.createBitmap(half * 2, half * 2, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    if (bud) FlowerArt.bud(cv, half.toFloat(), half.toFloat(), r, mai)
    else FlowerArt.flower(cv, half.toFloat(), half.toFloat(), r, mai, turn)
    return TetFlower(Offset(pos.x - half, pos.y - half), bmp.asImageBitmap())
}

/** Dựng cây (tọa độ px tuyệt đối khi đứng yên). Chỉ chạy lại khi đổi kích thước hoặc đổi loại cây. */
private fun tetBuildTree(w: Float, h: Float, kind: TetTreeKind): TetLimb {
    val s = w
    val dao = kind == TetTreeKind.DAO
    val seed = if (dao) 70 else 10
    // Gốc nằm trong màn hình (phía sau thanh điều hướng) để thấy rõ thân và cành vươn lên
    val base = Offset(w * 0.96f, h * 0.955f)
    val rBase = 0.021f * s
    val minDist = rBase * 2.4f // khoảng cách tối thiểu giữa 2 bông -> không chồng thành mảng

    val pm = PathMeasure()
    val placed = ArrayList<Offset>()

    fun newLimb(p0: Offset, c1: Offset, c2: Offset, p3: Offset, width: Float, depth: Int, idx: Int): TetLimb {
        val path = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
        }
        return TetLimb(path, p0, width, fxRand(idx, 7), if (depth % 2 == 0) 6 else 9, depth).also { limb ->
            pm.setPath(path, false)
            limb.points = List(TET_LIMB_SEGMENTS + 1) { pm.getPosition(pm.length * it / TET_LIMB_SEGMENTS) }
        }
    }

    fun sample(limb: TetLimb, t: Float): Pair<Offset, Offset> {
        pm.setPath(limb.path, false)
        val d = pm.length * t
        return pm.getPosition(d) to pm.getTangent(d)
    }

    fun addChild(
        parent: TetLimb, t: Float, side: Float, angle: Float, len: Float,
        width: Float, depth: Int, idx: Int
    ): TetLimb {
        val (p, tan) = sample(parent, t)
        val dir = tetRotate(tan, side * angle)
        val end = p + dir * len
        val c1 = p + tan * (len * 0.45f)
        val c2 = end - dir * (len * 0.30f) + Offset(0f, -len * 0.10f)
        val child = newLimb(p, c1, c2, end, width, depth, idx)
        parent.children.add(child)
        return child
    }

    fun tryAddFlower(limb: TetLimb, t: Float, off: Float, idx: Int): Boolean {
        val (p, tan) = sample(limb, t)
        val pos = Offset(p.x - tan.y * off, p.y + tan.x * off)
        for (q in placed) {
            val dx = q.x - pos.x
            val dy = q.y - pos.y
            if (dx * dx + dy * dy < minDist * minDist) return false
        }
        placed.add(pos)
        val r = rBase * (0.8f + 0.5f * fxRand(idx, 42))
        val bud = fxRand(idx, 43) < (if (dao) 0.30f else 0.18f)
        val size = if (bud) r * 0.55f * 0.9f else r * 0.92f
        limb.flowers.add(tetRenderFlower(pos, size, fxRand(idx, 44) * 72f, bud, !dao))
        return true
    }

    fun addFlowers(limb: TetLimb, count: Int, idxBase: Int) {
        // Luôn thử đặt một bông ở đầu cành, các bông còn lại rải ngẫu nhiên dọc cành
        var added = if (tryAddFlower(limb, 1f, 0f, idxBase)) 1 else 0
        var k = 1
        while (added < count && k < count * 6) {
            val t = 0.35f + 0.65f * fxRand(idxBase + k, 45)
            val off = (fxRand(idxBase + k, 41) - 0.5f) * rBase * 2.6f
            if (tryAddFlower(limb, t, off, idxBase + k)) added++
            k++
        }
    }

    // Thân chính: vươn cao và xòe ra, đào đứng hơn, mai xòe ngang hơn
    val root = if (dao) {
        newLimb(
            base, base + Offset(-0.03f * s, -0.22f * s), base + Offset(-0.10f * s, -0.40f * s),
            base + Offset(-0.28f * s, -0.62f * s), 5.5f, 0, seed
        )
    } else {
        newLimb(
            base, base + Offset(-0.04f * s, -0.20f * s), base + Offset(-0.14f * s, -0.38f * s),
            base + Offset(-0.38f * s, -0.58f * s), 5.5f, 0, seed
        )
    }

    // Cành con dài hơn để hoa có chỗ trải ra
    val subT = floatArrayOf(0.30f, 0.48f, 0.66f, 0.84f)
    for (i in subT.indices) {
        val side = if (i % 2 == 0) 1f else -1f
        val len = s * (0.26f - 0.03f * i)
        val sub = addChild(root, subT[i], side, 38f + 8f * fxRand(i, 31), len, 3.4f, 1, seed + 10 + i)
        for (j in 0..1) {
            val twSide = if (j == 0) -side else side
            val twig = addChild(
                sub, 0.45f + 0.35f * j, twSide, 32f + 10f * fxRand(i * 3 + j, 32),
                len * 0.5f, 2.2f, 2, seed + 30 + i * 2 + j
            )
            addFlowers(twig, if (dao) 3 else 2, seed + 100 + (i * 2 + j) * 8)
        }
        addFlowers(sub, if (dao) 4 else 3, seed + 200 + i * 8)
    }
    addFlowers(root, if (dao) 3 else 2, seed + 300)
    return root
}

private const val TET_LIMB_SEGMENTS = 16
private val TET_BARK_LIGHT = Color(0x99D08A58)

private val TET_SWAY_AMP_DEG = floatArrayOf(1.3f, 2.2f, 3.2f)

private fun DrawScope.tetDrawLimb(limb: TetLimb, t: Float, gust: Float, pal: TetPalette) {
    val deg = TET_SWAY_AMP_DEG[limb.depth.coerceIn(0, 2)] * gust *
        sin(TET_TWO_PI * (t * limb.freq + limb.phase))
    withTransform({ rotate(deg, limb.start) }) {
        // Cành thuôn dần từ gốc tới ngọn, có viền sáng bên trái như cành trên widget
        val base = limb.widthDp.dp.toPx()
        for (i in 0 until TET_LIMB_SEGMENTS) {
            val a = limb.points[i]
            val b = limb.points[i + 1]
            val w = base * (1.35f - 0.75f * (i + 1) / TET_LIMB_SEGMENTS)
            drawLine(pal.branch, a, b, strokeWidth = w, cap = StrokeCap.Round)
            val shift = Offset(-w * 0.24f, 0f)
            drawLine(TET_BARK_LIGHT, a + shift, b + shift, strokeWidth = w * 0.22f, cap = StrokeCap.Round)
        }
        for (f in limb.flowers) drawImage(f.image, topLeft = f.topLeft)
        for (c in limb.children) tetDrawLimb(c, t, gust, pal)
    }
}

// ---------------------------------------------------------------------------------------------
// Cánh hoa rơi
// ---------------------------------------------------------------------------------------------

private fun DrawScope.tetPetals(t: Float, pal: TetPalette, count: Int) {
    val w = size.width
    val h = size.height
    val margin = 24.dp.toPx()
    for (i in 0 until count) {
        val laps = 3 + (i % 3) // 20s / 15s / 12s mỗi lượt rơi
        val y = tetFract(t * laps + fxRand(i, 201)) * (h + margin * 2f) - margin
        val prog = (y + margin) / (h + margin * 2f)
        val sway = sin(TET_TWO_PI * (t * (6 + i % 4) + fxRand(i, 202))) * w * 0.035f
        val x = w * (0.30f + 0.90f * fxRand(i, 203) - 0.22f * prog) + sway
        val fade = min(1f, min(prog * 8f, (1f - prog) * 8f)).coerceIn(0f, 1f)
        if (fade <= 0.01f) continue

        val r = (3.2f + 2.4f * fxRand(i, 204)).dp.toPx()
        val spin = 360f * (t * (4 + i % 5)) + fxRand(i, 205) * 360f
        val flip = 0.35f + 0.65f * abs(cos(TET_TWO_PI * (t * (5 + i % 3) + fxRand(i, 206))))
        val pivot = Offset(x, y)
        withTransform({
            rotate(spin, pivot)
            scale(1f, flip, pivot)
        }) {
            drawOval(
                color = pal.fallingPetal.copy(alpha = fade),
                topLeft = Offset(x - r, y - r * 0.6f),
                size = Size(r * 2f, r * 1.2f)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Nồi bánh chưng đang nấu (góc dưới bên trái)
// ---------------------------------------------------------------------------------------------

/** Khoảng cách từ đáy màn hình lên mặt đất của bếp củi (để nồi nằm trên thanh điều hướng). */
private const val TET_POT_BOTTOM_MARGIN_DP = 104f

private fun DrawScope.tetBanhChungPot(t: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    val pw = min(w * 0.30f, 130.dp.toPx())
    val ph = pw * 0.62f
    val cx = 22.dp.toPx() + pw / 2f
    val groundY = h - TET_POT_BOTTOM_MARGIN_DP.dp.toPx()
    val potBottom = groundY - 12.dp.toPx()
    val top = potBottom - ph
    val left = cx - pw / 2f
    val right = cx + pw / 2f

    // 1) Củi + than hồng
    val logColor = if (isDark) Color(0xFF8D6E63) else Color(0xFF5D4037)
    for (k in 0..1) {
        val c = Offset(cx, groundY - (2f + 3f * k).dp.toPx())
        withTransform({ rotate(if (k == 0) 8f else -8f, c) }) {
            drawRoundRect(
                color = logColor,
                topLeft = Offset(c.x - pw * 0.46f, c.y - 3.5f.dp.toPx()),
                size = Size(pw * 0.92f, 7.dp.toPx()),
                cornerRadius = CornerRadius(3.5f.dp.toPx())
            )
        }
    }
    val glow = 0.65f + 0.35f * sin(TET_TWO_PI * (t * 24f))
    drawOval(
        color = Color(0xFFFF7043).copy(alpha = 0.55f * glow),
        topLeft = Offset(cx - pw * 0.34f, groundY - 6.dp.toPx()),
        size = Size(pw * 0.68f, 6.dp.toPx())
    )

    // 2) Lửa: 5 ngọn nhấp nháy, 2 ngọn ngoài cùng liếm lên hai bên thân nồi
    val baseY = groundY - 3.dp.toPx()
    for (i in 0 until 5) {
        val fx = cx + (i - 2) * pw * 0.20f
        val centerBoost = 1f - abs(i - 2) / 2f
        val flick = 0.75f + 0.25f * sin(TET_TWO_PI * (t * (18 + i * 5) + fxRand(i, 311)))
        val fh = (18f + 12f * centerBoost).dp.toPx() * flick
        val fw = 9.dp.toPx()
        val tipX = fx + sin(TET_TWO_PI * (t * (12 + i * 3) + fxRand(i, 312))) * 3.dp.toPx()
        val tipY = baseY - fh
        val flame = Path().apply {
            moveTo(tipX, tipY)
            cubicTo(fx + fw * 0.15f, tipY + fh * 0.35f, fx + fw * 0.6f, baseY, fx, baseY)
            cubicTo(fx - fw * 0.6f, baseY, fx - fw * 0.15f, tipY + fh * 0.35f, tipX, tipY)
            close()
        }
        drawPath(flame, Color(0xFFFF6F00).copy(alpha = 0.9f))
        val inner = Path().apply {
            val ih = fh * 0.6f
            val itop = baseY - ih
            moveTo(fx + (tipX - fx) * 0.5f, itop)
            cubicTo(fx + fw * 0.1f, itop + ih * 0.35f, fx + fw * 0.35f, baseY, fx, baseY)
            cubicTo(fx - fw * 0.35f, baseY, fx - fw * 0.1f, itop + ih * 0.35f, fx + (tipX - fx) * 0.5f, itop)
            close()
        }
        drawPath(inner, Color(0xFFFFD54F).copy(alpha = 0.95f))
    }

    // 3) Hai chiếc bánh chưng nhô lên khỏi miệng nồi (thân nồi vẽ sau sẽ che nửa dưới)
    val s = pw * 0.27f
    val banhGreen = if (isDark) Color(0xFF66BB6A) else Color(0xFF388E3C)
    val lat = Color(0xFFDCE775)
    val banh = arrayOf(
        Triple(cx - pw * 0.20f, -12f, 0f),
        Triple(cx + pw * 0.18f, 10f, 1f)
    )
    for ((bx, ang, _) in banh) {
        val c = Offset(bx, top - s * 0.05f)
        withTransform({ rotate(ang, c) }) {
            drawRoundRect(
                color = banhGreen,
                topLeft = Offset(c.x - s / 2f, c.y - s / 2f),
                size = Size(s, s),
                cornerRadius = CornerRadius(s * 0.14f)
            )
            val sw = 1.2f.dp.toPx()
            for (k in 1..2) {
                val o = -s / 2f + s * k / 3f
                drawLine(lat, Offset(c.x + o, c.y - s / 2f), Offset(c.x + o, c.y + s / 2f), strokeWidth = sw)
                drawLine(lat, Offset(c.x - s / 2f, c.y + o), Offset(c.x + s / 2f, c.y + o), strokeWidth = sw)
            }
        }
    }

    // 4) Thân nồi + miệng nồi + quai
    val potColor = if (isDark) Color(0xFF607D8B) else Color(0xFF37474F)
    val rimColor = if (isDark) Color(0xFF78909C) else Color(0xFF263238)
    val body = Path().apply {
        moveTo(left, top)
        cubicTo(left, top + ph * 0.55f, left + pw * 0.08f, potBottom, left + pw * 0.22f, potBottom)
        lineTo(right - pw * 0.22f, potBottom)
        cubicTo(right - pw * 0.08f, potBottom, right, top + ph * 0.55f, right, top)
        close()
    }
    drawPath(body, potColor)
    drawOval(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = Offset(left + pw * 0.12f, top + ph * 0.18f),
        size = Size(pw * 0.09f, ph * 0.45f)
    )
    drawRoundRect(
        color = rimColor,
        topLeft = Offset(left - pw * 0.03f, top - 3.dp.toPx()),
        size = Size(pw * 1.06f, 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    for (side in 0..1) {
        val hx = if (side == 0) left - 5.dp.toPx() else right - 5.dp.toPx()
        drawOval(
            color = rimColor,
            topLeft = Offset(hx, top + ph * 0.16f),
            size = Size(10.dp.toPx(), 8.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
    }

    // 5) Tàn lửa bay lên
    for (i in 0 until 4) {
        val p = tetFract(t * (6 + i) + fxRand(i, 321))
        val ex = cx + (fxRand(i, 322) - 0.5f) * pw * 0.9f +
            sin(TET_TWO_PI * (t * (4 + i) + fxRand(i, 323))) * 4.dp.toPx()
        val ey = groundY - p * ph * 1.4f
        drawCircle(
            color = Color(0xFFFFB74D).copy(alpha = (1f - p) * 0.9f),
            radius = 1.5f.dp.toPx(),
            center = Offset(ex, ey)
        )
    }

    // 6) Hơi nước bốc lên từ miệng nồi
    val steamColor = if (isDark) Color.White else Color(0xFFB0BEC5)
    for (i in 0 until 5) {
        val p = tetFract(t * (6 + i % 3) + fxRand(i, 331))
        val y = top - s * 0.6f - p * ph * 1.5f
        val x = cx + (i - 2) * pw * 0.11f +
            sin(TET_TWO_PI * (t * (3 + i % 3) + fxRand(i, 332))) * pw * 0.10f * (0.3f + p)
        val a = min(1f, p * 6f) * (1f - p) * 0.7f
        drawCircle(
            color = steamColor.copy(alpha = a),
            radius = (4f + 11f * p).dp.toPx(),
            center = Offset(x, y)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Bao lì xì và đồng xu vàng bay (rơi từ trên xuống toàn màn hình)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.tetLiXi(t: Float, isDark: Boolean, envelopes: Int, coins: Int) {
    val w = size.width
    val h = size.height
    val margin = 28.dp.toPx()
    val red = if (isDark) Color(0xFFE53935) else Color(0xFFD32F2F)
    val flapRed = if (isDark) Color(0xFFC62828) else Color(0xFFB71C1C)
    val gold = Color(0xFFFFC107)

    for (i in 0 until envelopes) {
        val laps = 2 + (i % 3) // 30s / 20s / 15s mỗi lượt rơi
        val prog = tetFract(t * laps + fxRand(i, 301))
        val y = prog * (h + margin * 2f) - margin
        val sway = sin(TET_TWO_PI * (t * (3 + i % 4) + fxRand(i, 302))) * w * 0.04f
        val x = w * (0.06f + 0.88f * fxRand(i, 303)) + sway
        val fade = min(prog * 8f, (1f - prog) * 8f).coerceIn(0f, 1f)
        if (fade <= 0.01f) continue

        val bw = (9f + 5f * fxRand(i, 304)).dp.toPx()
        val bh = bw * 1.55f
        val tilt = sin(TET_TWO_PI * (t * (2 + i % 3) + fxRand(i, 305))) * 38f +
            (fxRand(i, 306) - 0.5f) * 30f
        val flip = 0.55f + 0.45f * abs(cos(TET_TWO_PI * (t * (3 + i % 3) + fxRand(i, 307))))
        val pivot = Offset(x, y)
        withTransform({
            rotate(tilt, pivot)
            scale(flip, 1f, pivot)
        }) {
            val tl = Offset(x - bw / 2f, y - bh / 2f)
            drawRoundRect(
                color = red.copy(alpha = fade),
                topLeft = tl,
                size = Size(bw, bh),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            val flap = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tl.x + bw, tl.y)
                lineTo(x, tl.y + bh * 0.34f)
                close()
            }
            drawPath(flap, flapRed.copy(alpha = fade))
            drawPath(flap, gold.copy(alpha = fade * 0.9f), style = Stroke(width = 0.8f.dp.toPx()))
            drawRoundRect(
                color = gold.copy(alpha = fade),
                topLeft = tl,
                size = Size(bw, bh),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(gold.copy(alpha = fade), radius = bw * 0.17f, center = Offset(x, y + bh * 0.12f))
        }
    }

    for (i in 0 until coins) {
        val laps = 5 + (i % 3) // rơi nhanh hơn bao lì xì
        val prog = tetFract(t * laps + fxRand(i, 341))
        val y = prog * (h + margin * 2f) - margin
        val x = w * (0.05f + 0.90f * fxRand(i, 342)) +
            sin(TET_TWO_PI * (t * (4 + i % 3) + fxRand(i, 343))) * w * 0.03f
        val fade = min(prog * 8f, (1f - prog) * 8f).coerceIn(0f, 1f)
        if (fade <= 0.01f) continue
        val r = (3f + 1.6f * fxRand(i, 344)).dp.toPx()
        val flip = 0.2f + 0.8f * abs(cos(TET_TWO_PI * (t * (6 + i % 4) + fxRand(i, 345))))
        val twinkle = 0.75f + 0.25f * sin(TET_TWO_PI * (t * 12f + fxRand(i, 346)))
        val pivot = Offset(x, y)
        withTransform({ scale(flip, 1f, pivot) }) {
            drawCircle(gold.copy(alpha = fade * twinkle), radius = r, center = pivot)
            drawCircle(
                color = Color(0xFFFF8F00).copy(alpha = fade),
                radius = r,
                center = pivot,
                style = Stroke(width = 0.9f.dp.toPx())
            )
            drawCircle(Color(0xFFFFF8E1).copy(alpha = fade * 0.8f), radius = r * 0.35f, center = pivot)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Pháo hoa
// ---------------------------------------------------------------------------------------------

private val TET_FIREWORK_LAPS = intArrayOf(10, 8, 12, 9) // số lần nổ trong 60s của từng "ổ" pháo

private fun DrawScope.tetFireworks(t: Float, pal: TetPalette) {
    val w = size.width
    val h = size.height
    val reach = w * 0.40f
    val outerCount = 28
    val innerCount = 14

    for (i in TET_FIREWORK_LAPS.indices) {
        val n = TET_FIREWORK_LAPS[i]
        val raw = t * n + fxRand(i, 101)
        val local = tetFract(raw)
        // mod n để vị trí khớp khi vòng 60s lặp lại -> không bị nhảy
        val cycle = ((floor(raw).toInt() % n) + n) % n
        val seed = cycle + i * 20

        val cx = w * (0.16f + 0.68f * fxRand(seed, 102))
        // Ổ chẵn nổ ở vùng trên cùng, ổ lẻ nổ ở vùng giữa-dưới (thường là chỗ trống)
        val cy = if (i % 2 == 0) h * (0.07f + 0.13f * fxRand(seed, 103))
        else h * (0.50f + 0.22f * fxRand(seed, 103))
        val color = pal.sparks[(cycle + i) % pal.sparks.size]
        val light = pal.sparks[3]

        if (local < 0.10f) {
            // Quả pháo bay lên
            val p = local / 0.10f
            val ease = 1f - (1f - p) * (1f - p)
            val ry = h + (cy - h) * ease
            drawLine(
                color = color.copy(alpha = 0.7f),
                start = Offset(cx, ry + 34.dp.toPx()),
                end = Offset(cx, ry),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = light, radius = 2.4.dp.toPx(), center = Offset(cx, ry))
        } else if (local < 0.70f) {
            val p = (local - 0.10f) / 0.60f
            val fade = (1f - p).pow(1.3f)

            if (p < 0.30f) {
                val flash = 1f - p / 0.30f
                val gr = 90.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to color.copy(alpha = 0.6f * flash),
                        1f to color.copy(alpha = 0f),
                        center = Offset(cx, cy),
                        radius = gr
                    ),
                    radius = gr,
                    center = Offset(cx, cy)
                )
            }

            val e = tetEaseOut(p)
            val pPrev = (p - 0.06f).coerceAtLeast(0f)
            val ePrev = tetEaseOut(pPrev)
            val g = reach * 0.35f

            // Vòng ngoài: tia dài có đuôi
            for (j in 0 until outerCount) {
                val ang = TET_TWO_PI * j / outerCount + (fxRand(j, 111 + cycle) - 0.5f) * 0.20f
                val spd = reach * (0.80f + 0.20f * fxRand(j, 112 + i))
                val dx = cos(ang)
                val dy = sin(ang)
                val twinkle = 0.8f + 0.2f * sin(TET_TWO_PI * (p * 6f + j * 0.37f))
                val head = Offset(cx + dx * spd * e, cy + dy * spd * e + g * p * p)
                val tail = Offset(cx + dx * spd * ePrev, cy + dy * spd * ePrev + g * pPrev * pPrev)
                drawLine(
                    color = color.copy(alpha = 0.9f * fade * twinkle),
                    start = tail,
                    end = head,
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = color.copy(alpha = fade * twinkle),
                    radius = 2.2.dp.toPx() * (1f - 0.5f * p),
                    center = head
                )
            }

            // Vòng trong: chấm sáng nhỏ, màu nhạt, lấp lánh
            for (j in 0 until innerCount) {
                val ang = TET_TWO_PI * j / innerCount + 0.2f + (fxRand(j, 121 + cycle) - 0.5f) * 0.3f
                val spd = reach * (0.40f + 0.15f * fxRand(j, 122 + i))
                val twinkle = 0.7f + 0.3f * sin(TET_TWO_PI * (p * 8f + j * 0.53f))
                val pos = Offset(cx + cos(ang) * spd * e, cy + sin(ang) * spd * e + g * 0.6f * p * p)
                drawCircle(
                    color = light.copy(alpha = fade * twinkle),
                    radius = 1.6.dp.toPx(),
                    center = pos
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Composable
// ---------------------------------------------------------------------------------------------

/**
 * Lớp hiệu ứng Tết, đặt NGAY SAU TopWeatherCanvasEffect và TRƯỚC Scaffold để nằm dưới nội dung.
 *
 * @param latitude   vĩ độ đang định vị (weather.latitude) -> chọn cây mai hay đào
 * @param isActive   false -> đứng hình (tiết kiệm pin khi app ở nền / có pop-up che)
 * @param intensity  0..1, độ đậm tổng thể. Mặc định 0.45 để nhạt, vẫn đọc rõ chữ phía trên
 * @param treeOverride  chỉ để test: ép hiện MAI hoặc DAO bất kể vị trí
 * @param showPot    bật/tắt nồi bánh chưng
 * @param showLiXi   bật/tắt bao lì xì + đồng xu bay
 */
@Composable
fun TetCanvasEffect(
    latitude: Double,
    isDark: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    intensity: Float = 0.45f,
    treeOverride: TetTreeKind? = null,
    showPot: Boolean = true,
    showLiXi: Boolean = true,
    /** true -> tạm dừng hiệu ứng (vd. đang cuộn danh sách) để nhường tài nguyên cho việc vuốt */
    isScrolling: () -> Boolean = { false }
) {
    val progressState = rememberFxLoopProgress(isActive, isScrolling)

    val kind = treeOverride ?: TET_TEST_TREE ?: tetTreeKindForLatitude(latitude)
    val palette = remember(kind, isDark) { tetPalette(kind, isDark) }
    val cache = remember { TetTreeCache() }
    val layerAlpha = intensity.coerceIn(0f, 1f)

    Box(modifier = modifier) {
        // Lớp 1: pháo hoa (nằm sau cùng), sáng hơn lớp cây một chút để vẫn thấy rõ khi nằm sau các thẻ
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = min(1f, layerAlpha * 1.7f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            tetFireworks(progressState.value, palette)
        }

        // Lớp 2: cây mai/đào đung đưa + cánh hoa rơi
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = layerAlpha
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val t = progressState.value

            if (cache.root == null || cache.w != size.width || cache.h != size.height || cache.kind != kind) {
                cache.root = tetBuildTree(size.width, size.height, kind)
                cache.w = size.width
                cache.h = size.height
                cache.kind = kind
            }

            tetPetals(t, palette, 18)

            // Gió thổi theo từng đợt: biên độ dao động lúc mạnh lúc nhẹ
            val gust = 0.8f + 0.2f * sin(TET_TWO_PI * (t * 2f))
            cache.root?.let { tetDrawLimb(it, t, gust, palette) }
        }

        // Lớp 3: nồi bánh chưng + bao lì xì/đồng xu (đậm hơn lớp cây một chút để nổi bật)
        if (showPot || showLiXi) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = min(1f, layerAlpha * 1.5f)
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                val t = progressState.value
                if (showLiXi) tetLiXi(t, isDark, envelopes = 9, coins = 7)
                if (showPot) tetBanhChungPot(t, isDark)
            }
        }
    }
}
