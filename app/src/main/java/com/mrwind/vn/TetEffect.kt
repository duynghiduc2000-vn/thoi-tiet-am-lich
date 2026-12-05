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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
 *
 * Tất cả chạy trên Canvas, một vòng lặp 60s (mọi chuyển động dùng t * số nguyên nên lặp liền mạch,
 * giống TopWeatherCanvasEffect). Đọc State ngay trong khối vẽ -> chỉ vẽ lại Canvas, không recompose.
 */

/** Vĩ độ từ ngưỡng này trở lên (khoảng đèo Ngang) dùng cây đào, thấp hơn dùng cây mai. */
private const val TET_NORTH_LAT_THRESHOLD = 18.0

private const val TET_TWO_PI = (2.0 * PI).toFloat()
private const val TET_DEG_TO_RAD = (PI / 180.0).toFloat()

enum class TetTreeKind { MAI, DAO }

fun tetTreeKindForLatitude(latitude: Double): TetTreeKind =
    if (latitude >= TET_NORTH_LAT_THRESHOLD) TetTreeKind.DAO else TetTreeKind.MAI

/**
 * Dùng sau khi test xong: truyền ngày âm lịch hôm nay (lấy từ solarToLunarParts) để biết có đang trong
 * dịp Tết không: 26 tháng Chạp -> mùng 5 tháng Giêng.
 */
fun tetIsTetSeason(lunarDay: Int, lunarMonth: Int, isLeap: Boolean): Boolean =
    !isLeap && ((lunarMonth == 12 && lunarDay >= 26) || (lunarMonth == 1 && lunarDay <= 5))

// ---------------------------------------------------------------------------------------------
// Màu
// ---------------------------------------------------------------------------------------------

private class TetPalette(
    val petal: Color,
    val core: Color,
    val bud: Color,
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
            petal = if (isDark) Color(0xFFFFCA28) else Color(0xFFF9A825),
            core = Color(0xFFE65100),
            bud = if (isDark) Color(0xFFFFB74D) else Color(0xFFEF8A00),
            branch = if (isDark) Color(0xFF8D6E4A) else Color(0xFF5D4037),
            fallingPetal = if (isDark) Color(0xFFFFD54F) else Color(0xFFF9A825),
            sparks = sparks
        )
    } else {
        TetPalette(
            petal = if (isDark) Color(0xFFF8BBD0) else Color(0xFFEC6FA0),
            core = Color(0xFFC2185B),
            bud = if (isDark) Color(0xFFF06292) else Color(0xFFD81B60),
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

private class TetFlower(val pos: Offset, val r: Float, val rotDeg: Float, val bud: Boolean)

private class TetLimb(
    val path: Path,
    val start: Offset,
    val widthDp: Float,
    val phase: Float,
    val freq: Int,
    val depth: Int
) {
    val children = ArrayList<TetLimb>()
    val flowers = ArrayList<TetFlower>()
}

private class TetTreeCache {
    var w = 0f
    var h = 0f
    var kind: TetTreeKind? = null
    var root: TetLimb? = null
}

/** Dựng cây (tọa độ px tuyệt đối khi đứng yên). Chỉ chạy lại khi đổi kích thước hoặc đổi loại cây. */
private fun tetBuildTree(w: Float, h: Float, kind: TetTreeKind): TetLimb {
    val s = w
    val dao = kind == TetTreeKind.DAO
    val seed = if (dao) 70 else 10
    val base = Offset(w * 1.03f, h * 0.955f)

    val pm = PathMeasure()

    fun newLimb(p0: Offset, c1: Offset, c2: Offset, p3: Offset, width: Float, depth: Int, idx: Int): TetLimb {
        val path = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
        }
        return TetLimb(path, p0, width, fxRand(idx, 7), if (depth % 2 == 0) 6 else 9, depth)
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

    fun addFlowers(limb: TetLimb, count: Int, idxBase: Int, rBase: Float) {
        for (k in 0 until count) {
            val t = if (k == count - 1) 1f else 0.30f + 0.70f * (k.toFloat() / count)
            val (p, tan) = sample(limb, t)
            val nx = -tan.y
            val ny = tan.x
            val off = (fxRand(idxBase + k, 41) - 0.5f) * rBase * 2.2f
            val pos = Offset(p.x + nx * off, p.y + ny * off)
            val r = rBase * (0.75f + 0.5f * fxRand(idxBase + k, 42))
            val bud = fxRand(idxBase + k, 43) < (if (dao) 0.30f else 0.18f)
            limb.flowers.add(
                TetFlower(pos, if (bud) r * 0.55f else r, fxRand(idxBase + k, 44) * 72f, bud)
            )
        }
    }

    // Thân chính: đào đứng hơn, mai xòe ngang hơn
    val root = if (dao) {
        newLimb(
            base, base + Offset(-0.05f * s, -0.17f * s), base + Offset(-0.20f * s, -0.28f * s),
            base + Offset(-0.44f * s, -0.42f * s), 5f, 0, seed
        )
    } else {
        newLimb(
            base, base + Offset(-0.07f * s, -0.15f * s), base + Offset(-0.24f * s, -0.22f * s),
            base + Offset(-0.52f * s, -0.34f * s), 5f, 0, seed
        )
    }

    val rBase = 0.024f * s
    val subT = floatArrayOf(0.22f, 0.42f, 0.62f, 0.82f)
    for (i in subT.indices) {
        val side = if (i % 2 == 0) 1f else -1f
        val len = s * (0.20f - 0.025f * i)
        val sub = addChild(root, subT[i], side, 38f + 8f * fxRand(i, 31), len, 3.2f, 1, seed + 10 + i)
        for (j in 0..1) {
            val twSide = if (j == 0) -side else side
            val twig = addChild(
                sub, 0.45f + 0.35f * j, twSide, 32f + 10f * fxRand(i * 3 + j, 32),
                len * 0.45f, 2f, 2, seed + 30 + i * 2 + j
            )
            addFlowers(twig, if (dao) 4 else 3, seed + 100 + (i * 2 + j) * 8, rBase)
        }
        addFlowers(sub, if (dao) 5 else 4, seed + 200 + i * 8, rBase)
    }
    addFlowers(root, if (dao) 4 else 3, seed + 300, rBase)
    return root
}

private val TET_SWAY_AMP_DEG = floatArrayOf(1.3f, 2.2f, 3.2f)

private fun DrawScope.tetDrawFlower(f: TetFlower, pal: TetPalette) {
    if (f.bud) {
        drawCircle(color = pal.bud, radius = f.r, center = f.pos)
        return
    }
    val petalR = f.r * 0.52f
    val ring = f.r * 0.58f
    for (i in 0 until 5) {
        val ang = (f.rotDeg + i * 72f) * TET_DEG_TO_RAD
        val c = Offset(f.pos.x + cos(ang) * ring, f.pos.y + sin(ang) * ring)
        drawCircle(color = pal.petal, radius = petalR, center = c)
    }
    drawCircle(color = pal.core, radius = f.r * 0.22f, center = f.pos)
}

private fun DrawScope.tetDrawLimb(limb: TetLimb, t: Float, gust: Float, pal: TetPalette) {
    val deg = TET_SWAY_AMP_DEG[limb.depth.coerceIn(0, 2)] * gust *
        sin(TET_TWO_PI * (t * limb.freq + limb.phase))
    withTransform({ rotate(deg, limb.start) }) {
        drawPath(
            path = limb.path,
            color = pal.branch,
            style = Stroke(width = limb.widthDp.dp.toPx(), cap = StrokeCap.Round)
        )
        for (f in limb.flowers) tetDrawFlower(f, pal)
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
// Pháo hoa
// ---------------------------------------------------------------------------------------------

private val TET_FIREWORK_LAPS = intArrayOf(10, 8, 12, 9) // số lần nổ trong 60s của từng "ổ" pháo

private fun DrawScope.tetFireworks(t: Float, pal: TetPalette) {
    val w = size.width
    val h = size.height
    val reach = w * 0.28f
    val particles = 22

    for (i in TET_FIREWORK_LAPS.indices) {
        val n = TET_FIREWORK_LAPS[i]
        val raw = t * n + fxRand(i, 101)
        val local = tetFract(raw)
        // mod n để vị trí khớp khi vòng 60s lặp lại -> không bị nhảy
        val cycle = ((floor(raw).toInt() % n) + n) % n
        val seed = cycle + i * 20

        val cx = w * (0.14f + 0.72f * fxRand(seed, 102))
        val cy = h * (0.10f + 0.34f * fxRand(seed, 103))
        val color = pal.sparks[(cycle + i) % pal.sparks.size]

        if (local < 0.10f) {
            // Quả pháo bay lên
            val p = local / 0.10f
            val ease = 1f - (1f - p) * (1f - p)
            val ry = h + (cy - h) * ease
            drawLine(
                color = color.copy(alpha = 0.55f),
                start = Offset(cx, ry + 26.dp.toPx()),
                end = Offset(cx, ry),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = color, radius = 1.8.dp.toPx(), center = Offset(cx, ry))
        } else if (local < 0.62f) {
            val p = (local - 0.10f) / 0.52f
            val fade = (1f - p).pow(1.6f)

            if (p < 0.25f) {
                val flash = 1f - p / 0.25f
                val gr = 60.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to color.copy(alpha = 0.45f * flash),
                        1f to color.copy(alpha = 0f),
                        center = Offset(cx, cy),
                        radius = gr
                    ),
                    radius = gr,
                    center = Offset(cx, cy)
                )
            }

            val e = tetEaseOut(p)
            val ePrev = tetEaseOut((p - 0.06f).coerceAtLeast(0f))
            val g = reach * 0.35f
            for (j in 0 until particles) {
                val ang = TET_TWO_PI * j / particles + (fxRand(j, 111 + cycle) - 0.5f) * 0.25f
                val spd = reach * (0.75f + 0.25f * fxRand(j, 112 + i))
                val dx = cos(ang)
                val dy = sin(ang)
                val pPrev = (p - 0.06f).coerceAtLeast(0f)
                val head = Offset(cx + dx * spd * e, cy + dy * spd * e + g * p * p)
                val tail = Offset(cx + dx * spd * ePrev, cy + dy * spd * ePrev + g * pPrev * pPrev)
                drawLine(
                    color = color.copy(alpha = 0.8f * fade),
                    start = tail,
                    end = head,
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = color.copy(alpha = fade),
                    radius = 1.6.dp.toPx() * (1f - 0.5f * p),
                    center = head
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
 */
@Composable
fun TetCanvasEffect(
    latitude: Double,
    isDark: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    intensity: Float = 0.45f,
    treeOverride: TetTreeKind? = null
) {
    val idleProgress = remember { mutableStateOf(0.25f) }
    val progressState = if (isActive) {
        val transition = rememberInfiniteTransition(label = "tet_fx")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tet_progress"
        )
    } else {
        idleProgress
    }

    val kind = treeOverride ?: tetTreeKindForLatitude(latitude)
    val palette = remember(kind, isDark) { tetPalette(kind, isDark) }
    val cache = remember { TetTreeCache() }
    val layerAlpha = intensity.coerceIn(0f, 1f)

    Box(modifier = modifier) {
        // Lớp 1: pháo hoa (nằm sau cùng)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = layerAlpha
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
    }
}
