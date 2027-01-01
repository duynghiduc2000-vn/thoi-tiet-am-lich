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
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import java.util.Calendar
import kotlinx.coroutines.delay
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
private const val TET_FORCE_ON_FOR_TEST = false

/** CHỈ ĐỂ TEST: đặt TetTreeKind.DAO hoặc TetTreeKind.MAI để ép loại cây; null = chọn theo vị trí. */
private val TET_TEST_TREE: TetTreeKind? = null

/**
 * CHỈ ĐỂ TEST: số ngày còn lại đến Mùng 1. 0 = Mùng 1 (nở hết, pháo hoa dày, có lời chúc),
 * 5 = khoảng 26 Tết (còn nhiều nụ); null = theo lịch thật.
 */
private val TET_TEST_DAYS_LEFT: Int? = null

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
// Giai đoạn Tết
// ---------------------------------------------------------------------------------------------

/** [open] = tỉ lệ hoa đã nở (0..1); [festive] = đêm Giao Thừa (từ 23h) và Mùng 1. */
private class TetStage(val open: Float, val festive: Boolean, val yearName: String)

private fun tetStageNow(): TetStage {
    val today = trueCalendar(AppTz.local())
    val inTet = TetCountdown.stateOf(today) as? TetCountdown.State.InTet
    val realLeft = if (inTet != null) 0 else TetCountdown.daysToTet(today, 400) ?: 5
    val left = TET_TEST_DAYS_LEFT ?: realLeft
    val open = if (left <= 0) 1f else (0.9f - (left - 1) * 0.15f).coerceIn(0.3f, 0.9f)
    val festive = when {
        TET_TEST_DAYS_LEFT != null -> left == 0
        inTet != null -> inTet.day == 1
        else -> left == 1 && today.get(Calendar.HOUR_OF_DAY) >= 23
    }
    // Năm dương lịch của cái Tết đang đón
    val year = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, realLeft) }.get(Calendar.YEAR)
    val can = listOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")[(year + 6) % 10]
    val chi = TetCountdown.CHI[(year + 8) % 12]
    return TetStage(open, festive, "Xuân $can $chi $year")
}

// ---------------------------------------------------------------------------------------------
// Màu
// ---------------------------------------------------------------------------------------------

private class TetPalette(
    val branch: Color,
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
            sparks = sparks
        )
    } else {
        TetPalette(
            branch = if (isDark) Color(0xFF8A5A4A) else Color(0xFF5A3A2E),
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
    var open = -1f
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
private fun tetBuildTree(w: Float, h: Float, kind: TetTreeKind, open: Float): TetLimb {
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
        // Mỗi bông có ngưỡng nở riêng: ngày càng gần Tết càng nhiều bông mở, Mùng 1 nở hết
        val bud = fxRand(idx, 43) >= open
        val size = if (bud) r * 0.5f else r * 0.92f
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
// Cánh hoa rơi (đúng dáng cánh đào / mai của FlowerArt)
// ---------------------------------------------------------------------------------------------

/** Vẽ sẵn một cánh hoa, trục cánh hướng lên, [r] tính bằng px. */
private fun tetRenderPetal(r: Float, mai: Boolean): ImageBitmap {
    val path = android.graphics.Path().apply {
        moveTo(0f, 0f)
        if (mai) {
            cubicTo(-r * .42f, -r * .2f, -r * .98f, -r * .7f, -r * .66f, -r * 1.14f)
            cubicTo(-r * .46f, -r * 1.42f, -r * .14f, -r * 1.34f, 0f, -r * 1.2f)
            cubicTo(r * .14f, -r * 1.34f, r * .46f, -r * 1.42f, r * .66f, -r * 1.14f)
            cubicTo(r * .98f, -r * .7f, r * .42f, -r * .2f, 0f, 0f)
        } else {
            cubicTo(-r * .3f, -r * .28f, -r * .66f, -r * .66f, -r * .42f, -r * 1.08f)
            quadTo(-r * .22f, -r * 1.36f, 0f, -r * 1.42f)
            quadTo(r * .22f, -r * 1.36f, r * .42f, -r * 1.08f)
            cubicTo(r * .66f, -r * .66f, r * .3f, -r * .28f, 0f, 0f)
        }
        close()
    }
    val bw = ceil(r * 2f).toInt() + 2
    val bh = ceil(r * 1.5f).toInt() + 2
    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    cv.translate(bw / 2f, bh - 1f)
    paint.color = if (mai) 0xFFE89A00.toInt() else 0xFFD94C7E.toInt()
    cv.drawPath(path, paint)
    cv.translate(0f, -r * .08f)
    cv.scale(.82f, .85f)
    paint.color = if (mai) 0xFFFFD21A.toInt() else 0xFFFFA9C2.toInt()
    cv.drawPath(path, paint)
    return bmp.asImageBitmap()
}

/** 3/4 số cánh rụng từ tán cây, số còn lại bay từ trên cùng xuống. */
private fun DrawScope.tetPetals(t: Float, petal: ImageBitmap, count: Int) {
    val w = size.width
    val h = size.height
    val margin = 24.dp.toPx()
    for (i in 0 until count) {
        val fromTree = i % 4 != 0
        val laps = if (fromTree) 4 + (i % 3) else 3 + (i % 2)
        val prog = tetFract(t * laps + fxRand(i, 201))
        val startY = if (fromTree) h - w * (0.22f + 0.36f * fxRand(i, 207)) else -margin
        val y = startY + prog * (h + margin - startY)
        val sway = sin(TET_TWO_PI * (t * (6 + i % 4) + fxRand(i, 202))) * w * 0.035f
        val x = if (fromTree) {
            w * (0.38f + 0.60f * fxRand(i, 203) - 0.22f * prog) + sway
        } else {
            w * (0.10f + 0.90f * fxRand(i, 203) - 0.15f * prog) + sway
        }
        val fade = min(1f, min(prog * 8f, (1f - prog) * 8f)).coerceIn(0f, 1f)
        if (fade <= 0.01f) continue

        val zoom = 0.75f + 0.35f * fxRand(i, 204)
        val spin = 360f * (t * (4 + i % 5)) + fxRand(i, 205) * 360f
        val flip = 0.35f + 0.65f * abs(cos(TET_TWO_PI * (t * (5 + i % 3) + fxRand(i, 206))))
        val pivot = Offset(x, y)
        withTransform({
            rotate(spin, pivot)
            scale(zoom, zoom * flip, pivot)
        }) {
            drawImage(petal, topLeft = Offset(x - petal.width / 2f, y - petal.height / 2f), alpha = fade)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Đèn lồng ở hai góc trên
// ---------------------------------------------------------------------------------------------

/** Mỗi đèn: x (theo bề ngang), độ dài dây, bán kính (đơn vị 1/1280 bề ngang), lệch pha. */
private val TET_LANTERNS = arrayOf(
    floatArrayOf(70f, 390f, 58f, 0f),
    floatArrayOf(175f, 250f, 40f, 0.35f),
    floatArrayOf(-65f, 440f, 58f, 0.6f),  // số âm = tính từ mép phải
    floatArrayOf(-175f, 130f, 36f, 0.15f)
)

private fun DrawScope.tetLanterns(t: Float) {
    val unit = min(size.width, 480.dp.toPx()) / 1280f
    val gold = Color(0xFFF2B53C)
    for (l in TET_LANTERNS) {
        val x = if (l[0] >= 0f) l[0] * unit else size.width + l[0] * unit
        val y = l[1] * unit
        val r = l[2] * unit
        val deg = 3f * sin(TET_TWO_PI * (t * 14f + l[3]))
        withTransform({ rotate(deg, Offset(x, 0f)) }) {
            val center = Offset(x, y)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0x66FF5A28), 1f to Color(0x00FF5A28), center = center, radius = r * 2f
                ),
                radius = r * 2f,
                center = center
            )
            drawLine(Color(0xFFC9962E), Offset(x, 0f), Offset(x, y - r), strokeWidth = 1.2f.dp.toPx())
            // Thân đèn: 3 lớp đỏ lồng nhau + 2 đường gân vàng
            for ((k, color) in listOf(1f to Color(0xFFC4161C), 0.72f to Color(0xFFE0262B), 0.38f to Color(0xFFF4503A))) {
                val oval = Size(r * 2f * k, r * 1.72f)
                val topLeft = Offset(x - r * k, y - r * 0.86f)
                drawOval(color, topLeft, oval)
                if (k < 1f) drawOval(gold, topLeft, oval, style = Stroke(width = 0.8f.dp.toPx()))
            }
            for (cy in floatArrayOf(y - r * 0.9f, y + r * 0.9f)) {
                drawRoundRect(
                    color = gold,
                    topLeft = Offset(x - r * 0.46f, cy - r * 0.13f),
                    size = Size(r * 0.92f, r * 0.26f),
                    cornerRadius = CornerRadius(r * 0.08f)
                )
            }
            for (k in -4..4) {
                drawLine(
                    gold,
                    Offset(x + k * r * 0.07f, y + r * 1.02f),
                    Offset(x + k * r * 0.09f, y + r * 1.75f),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Lời chúc đêm Giao Thừa / Mùng 1: hiện khoảng 5 giây rồi mờ đi, chạm để tắt ngay
// ---------------------------------------------------------------------------------------------

@Composable
private fun TetGreetingPopup(yearName: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val name = remember { PersonalInfoStore.load(context)?.firstName?.trim().orEmpty() }
    val fadeAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fadeAnim.animateTo(1f, tween(600))
        delay(5000)
        fadeAnim.animateTo(0f, tween(900))
        onDone()
    }
    val red = Shadow(color = Color(0xFF78140F), offset = Offset(0f, 4f), blurRadius = 12f)
    val title = TextStyle(
        color = Color(0xFFFFD54F), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, shadow = red
    )
    Popup(alignment = Alignment.Center, properties = PopupProperties(focusable = false)) {
        Column(
            modifier = Modifier
                .graphicsLayer { alpha = fadeAnim.value }
                .background(Color(0xCC140A08), RoundedCornerShape(28.dp))
                .clickable { onDone() }
                .padding(horizontal = 26.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (name.isEmpty()) "Chúc Mừng Năm Mới!" else "Chúc Mừng Năm Mới,", style = title.copy(fontSize = 25.sp))
            if (name.isNotEmpty()) Text("$name!", style = title.copy(fontSize = 34.sp))
            Text(
                yearName,
                style = title.copy(color = Color(0xFFFFF3C4), fontSize = 16.sp, fontWeight = FontWeight.Normal)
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
private val TET_FIREWORK_LAPS_FESTIVE = intArrayOf(10, 8, 12, 9, 11, 13, 7, 14) // Giao Thừa / Mùng 1: gấp đôi

private fun DrawScope.tetFireworks(t: Float, pal: TetPalette, laps: IntArray) {
    val w = size.width
    val h = size.height
    val reach = w * 0.40f
    val outerCount = 28
    val innerCount = 14

    for (i in laps.indices) {
        val n = laps[i]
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

    // Tính lại khi sang giờ mới (đủ cho mốc 23h Giao Thừa và sang ngày)
    val hourKey = trueCalendar(AppTz.local()).let { it.get(Calendar.DAY_OF_YEAR) * 24 + it.get(Calendar.HOUR_OF_DAY) }
    val stage = remember(hourKey) { tetStageNow() }
    val petalPx = with(androidx.compose.ui.platform.LocalDensity.current) { 9.dp.toPx() }
    val petal = remember(kind, petalPx) { tetRenderPetal(petalPx, kind == TetTreeKind.MAI) }
    // Lời chúc chỉ hiện một lần mỗi lần mở app (rời app rồi quay lại không hiện lại)
    var greeted by remember { mutableStateOf(false) }
    val fireworkLaps = if (stage.festive) TET_FIREWORK_LAPS_FESTIVE else TET_FIREWORK_LAPS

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
            tetFireworks(progressState.value, palette, fireworkLaps)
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

            if (cache.root == null || cache.w != size.width || cache.h != size.height || cache.kind != kind || cache.open != stage.open) {
                cache.root = tetBuildTree(size.width, size.height, kind, stage.open)
                cache.w = size.width
                cache.h = size.height
                cache.kind = kind
                cache.open = stage.open
            }

            // Gió thổi theo từng đợt: biên độ dao động lúc mạnh lúc nhẹ
            val gust = 0.8f + 0.2f * sin(TET_TWO_PI * (t * 2f))
            cache.root?.let { tetDrawLimb(it, t, gust, palette) }
        }

        // Lớp 3: cánh hoa rơi, đèn lồng, bao lì xì / đồng xu, nồi bánh chưng (đậm hơn lớp cây để nổi bật)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = min(1f, layerAlpha * 1.5f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val t = progressState.value
            tetPetals(t, petal, if (stage.open >= 1f) 36 else 22)
            tetLanterns(t)
            if (showLiXi) tetLiXi(t, isDark, envelopes = 9, coins = 7)
            if (showPot) tetBanhChungPot(t, isDark)
        }
    }

    if (stage.festive && isActive && !greeted) TetGreetingPopup(stage.yearName) { greeted = true }
}
