package com.mrwind.vn

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.SystemClock
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val DiaryToolbarBg = Color(0xF21B1C22)

// =====================================================================
//  THANH TAB CÔNG CỤ Ở HÀNG TRÊN (khung viên thuốc dài: bấm chọn hoặc kéo qua kéo lại giữa các nút)
// =====================================================================

private class DiaryToolItem(
    val icon: ImageVector,
    val label: String,
    val filled: Boolean = false,
    /** Kiểu hiệu ứng động của biểu tượng: 1 xoay, 2 phóng, 3 nhún xuống, 4 nghiêng + phóng, khác = trượt trái. */
    val effect: Int = 0,
    val onClick: () -> Unit
)

/**
 * Khung dài kiểu kính giống thanh tab của app. Cách dùng:
 * - Chạm vào nút: chạy hiệu ứng rồi thực hiện.
 * - Đặt ngón tay rồi kéo qua lại: viên kính trượt theo ngón tay; thả ở nút nào thì chọn nút đó.
 * - Ấn giữ: hiện tên nút.
 */
@Composable
private fun DiaryToolTabBar(
    items: List<DiaryToolItem>,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val n = items.size
    val capsule = RoundedCornerShape(50)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val latestItems by rememberUpdatedState(items)

    val pos = remember { Animatable(0f) }
    val pillAlpha = remember { Animatable(0f) }
    val scales = remember(n) { List(n) { Animatable(1f) } }
    val progresses = remember(n) { List(n) { Animatable(0f) } }
    var labelIndex by remember { mutableStateOf<Int?>(null) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val itemW = if (widthPx > 0f) widthPx / n else 1f

    LaunchedEffect(labelIndex) {
        if (labelIndex != null) {
            delay(1500)
            labelIndex = null
        }
    }

    // Hiệu ứng động của từng nút: chỉ chạy khi chọn, xong trở về trạng thái tĩnh
    fun playEffect(i: Int) {
        scope.launch {
            scales[i].snapTo(0.82f)
            scales[i].animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
        scope.launch {
            progresses[i].snapTo(0f)
            progresses[i].animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            progresses[i].snapTo(0f)
        }
    }

    val sheenTop = if (palette.isDark) 0.07f else 0.35f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(capsule)
            .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.60f else 0.40f))
            .background(palette.liquidGlassBrush)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = sheenTop), Color.Transparent)
                )
            )
            .border(1.dp, palette.liquidGlassBorder, capsule)
            .padding(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .pointerInput(n, itemW) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun posFromX(x: Float) = (x / itemW - 0.5f).coerceIn(0f, (n - 1).toFloat())
                        val startIdx = (down.position.x / itemW).toInt().coerceIn(0, n - 1)
                        var dragged = false
                        var labelShown = false
                        scope.launch {
                            pos.snapTo(startIdx.toFloat())
                            pillAlpha.animateTo(1f, tween(120))
                        }
                        val longJob = scope.launch {
                            delay(viewConfiguration.longPressTimeoutMillis)
                            if (!dragged) {
                                labelShown = true
                                labelIndex = startIdx
                            }
                        }
                        var finished = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (ch.changedToUp()) {
                                finished = true
                                break
                            }
                            if (!dragged && kotlin.math.abs(ch.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                dragged = true
                                longJob.cancel()
                                labelIndex = null
                            }
                            if (dragged) {
                                ch.consume()
                                val p = posFromX(ch.position.x)
                                scope.launch { pos.snapTo(p) }
                            }
                        }
                        longJob.cancel()
                        val idx = if (dragged) pos.value.roundToInt().coerceIn(0, n - 1) else startIdx
                        scope.launch {
                            pos.animateTo(idx.toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                            pillAlpha.animateTo(0f, tween(220))
                        }
                        if (finished && !labelShown) {
                            labelIndex = null
                            playEffect(idx)
                            latestItems[idx].onClick()
                        }
                    }
                }
        ) {
            // Viên kính trượt theo ngón tay (chỉ hiện khi đang chạm / kéo)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((pos.value * itemW).roundToInt(), 0) }
                    .width(with(density) { itemW.toDp() })
                    .fillMaxHeight()
                    .graphicsLayer { alpha = pillAlpha.value }
                    .padding(horizontal = 2.dp)
                    .clip(capsule)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.55f),
                                accent.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(0.8.dp, Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.55f), capsule)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        DiaryToolItemView(
                            item = item,
                            scale = scales[i].value,
                            progress = progresses[i].value,
                            showLabel = labelIndex == i,
                            palette = palette,
                            accent = accent
                        )
                    }
                }
            }
        }
    }
}

/** Một nút trong thanh tab (chỉ vẽ; cử chỉ do [DiaryToolTabBar] xử lý). */
@Composable
private fun DiaryToolItemView(
    item: DiaryToolItem,
    scale: Float,
    progress: Float,
    showLabel: Boolean,
    palette: AdaptivePalette,
    accent: Color
) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(50)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .height(40.dp)
            .clip(shape)
            .background(if (item.filled) accent else Color.Transparent)
            .drawBehind {
                if (progress > 0f) {
                    // Vòng sáng lan ra từ tâm nút rồi tan dần
                    drawCircle(
                        color = (if (item.filled) Color.White else accent).copy(alpha = (1f - progress) * 0.40f),
                        radius = size.maxDimension * 0.75f * progress,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
            }
    ) {
        Icon(
            item.icon,
            contentDescription = item.label,
            tint = if (item.filled) palette.onAccentText else palette.textPrimary,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    val wave = sin(progress * PI.toFloat())
                    when (item.effect) {
                        1 -> rotationZ = 360f * progress                                  // xúc xắc: xoay 1 vòng
                        2 -> { scaleX = 1f + 0.3f * wave; scaleY = 1f + 0.3f * wave }     // ảnh: phóng nhẹ
                        3 -> translationY = 7.dp.toPx() * wave                            // tải về: nhún xuống
                        4 -> { scaleX = 1f + 0.25f * wave; scaleY = 1f + 0.25f * wave; rotationZ = -12f * wave } // lưu
                        else -> translationX = -7.dp.toPx() * wave                        // trở về: trượt sang trái
                    }
                }
        )
        if (showLabel) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, with(density) { 52.dp.roundToPx() }),
                properties = PopupProperties(focusable = false)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardBg.copy(alpha = 0.96f))
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        item.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// =====================================================================
//  THANH ĐỊNH DẠNG CHỮ (nút T): B / I / U / căn lề / font / màu chữ / nền chữ / cỡ chữ / X
// =====================================================================

/** Kích thước chung của mọi biểu tượng trên thanh định dạng: ô biểu tượng + dải nhỏ ở đáy nút. */
private val DiaryGlyphBox = 24.dp
private val DiaryBarWidth = 18.dp
private val DiaryBarHeight = 3.dp

/** Chiều cao thanh chữ T (thanh tab mỏng nằm trên bàn phím) và khoảng cách từ đáy khung nhập tới đáy thanh. */
private val DiaryTextBarHeight = 44.dp
private val DiaryTextBarBottomGap = 8.dp

/** Nút trên thanh chữ T (mỏng hơn nút ở bảng căn lề). */
private val DiaryTextBarButton = 36.dp

/**
 * Kích thước biểu tượng trên thanh tab dưới, chọn để cả 3 biểu tượng (micro, ảnh, chữ T) cao bằng nhau (~21dp nhìn thấy).
 * Biểu tượng micro của Material chỉ chiếm ~20/24 ô và hẹp nên cần ô lớn hơn một chút; chữ T serif nhỏ hơn hẳn nên tăng cỡ chữ.
 */
private val DiaryIconMic = 26.dp
private val DiaryIconPhoto = 24.dp
private val DiaryIconTextSp = 25.sp

/**
 * Nền nổi khối dùng chung cho cả thanh chữ T và thanh định dạng (sổ ra từ chữ T). Màu lấy từ chính bảng màu của
 * khung nhập ([AdaptivePalette.cardBg] / [AdaptivePalette.border]) nên luôn cùng tông với khung, cả nền sáng lẫn tối:
 * nền sáng hơn khung một chút ở trên rồi về đúng màu khung ở dưới, một đường sáng mảnh ở cạnh trên và bóng đổ nhẹ.
 * Nổi khối nguyên cả thanh, các nút bên trong để phẳng nên nhìn liền một khối.
 */
private fun Modifier.diaryRaisedBar(palette: AdaptivePalette, shape: Shape = RoundedCornerShape(50)): Modifier {
    val base = palette.cardBg.copy(alpha = 1f)
    val top = androidx.compose.ui.graphics.lerp(base, Color.White, if (palette.isDark) 0.10f else 0.60f)
    return this
        .shadow(
            elevation = 4.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.9f else 0.35f),
            spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.9f else 0.35f)
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, base)))
        .border(
            1.dp,
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.85f), palette.border)
            ),
            shape
        )
}

/**
 * Một nút của thanh định dạng. Biểu tượng luôn nằm chính giữa nút (cùng một ô 24dp) nên tất cả
 * các nút thẳng hàng với nhau. [bar] != null thì vẽ thêm dải màu ở đáy nút (cùng kích thước ở mọi nút).
 * Nút để phẳng (khối nổi do cả thanh đảm nhiệm, xem [diaryRaisedBar]); bấm xuống thì nhún nhẹ.
 */
@Composable
private fun DiaryFormatButton(
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    bar: Color? = null,
    size: Dp = 42.dp,
    fill: Color? = null,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState().value
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val sc = if (pressed) 0.90f else 1f
                scaleX = sc
                scaleY = sc
            }
            .clip(CircleShape)
            .background(fill ?: if (active) accent.copy(alpha = 0.32f) else Color.Transparent)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(DiaryGlyphBox)) {
            content()
        }
        if (bar != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // Dải màu nằm ngay dưới ô biểu tượng (nút 42dp -> cách đáy 6dp, nút 36dp -> 3dp)
                    .padding(bottom = (size - DiaryGlyphBox) / 2 - DiaryBarHeight)
                    .width(DiaryBarWidth)
                    .height(DiaryBarHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(bar)
            )
        }
    }
}

/**
 * Biểu tượng màu chữ / màu nền chữ. Biểu tượng gốc của Material tự có sẵn một dải ở đáy
 * (hiện màu trắng) nên cắt bỏ phần đó đi; dải màu đang chọn do [DiaryFormatButton] vẽ (cùng cỡ với
 * dải của nút font / cỡ chữ). [dy] dịch phần chữ xuống để tâm của nó trùng với tâm các biểu tượng khác.
 */
@Composable
private fun DiaryColorGlyph(icon: ImageVector, description: String, tint: Color, dy: Dp) {
    Box(
        modifier = Modifier
            .offset(y = dy)
            .size(width = DiaryGlyphBox, height = 18.dp)
            .clipToBounds()
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.requiredSize(DiaryGlyphBox)
        )
    }
}

/** Dải màu dưới nút màu chữ / màu nền: màu đang chọn, hoặc xám nhạt khi để mặc định. */
private fun diaryBarColor(color: Int, default: Color): Color =
    if (color != 0) Color(color).copy(alpha = 1f) else default

private fun diaryAlignIcon(a: Int): ImageVector = when (a) {
    1 -> Icons.Default.FormatAlignCenter
    2 -> Icons.Default.FormatAlignRight
    3 -> Icons.Default.FormatAlignJustify
    else -> Icons.Default.FormatAlignLeft
}

// =====================================================================
//  CHÈN THỜI TIẾT + ÂM LỊCH Ở ĐẦU BÀI (nút bên trái nút ghi âm)
// =====================================================================

private fun diaryWeatherEmoji(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55, 56, 57 -> "🌦️"
    61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
    71, 73, 75, 77, 85, 86 -> "❄️"
    95, 96, 99 -> "⛈️"
    else -> "🌤️"
}

/** Một dòng thời tiết hiện tại (dùng đúng dữ liệu đã lưu của app, không tự bịa). Không kèm âm lịch. */
private fun diaryWeatherHeader(w: WeatherCache): String =
    "${diaryWeatherEmoji(w.weatherCode)} ${w.currentTemp} • ${w.minTemp}–${w.maxTemp} • ${w.description}"

/**
 * Khối thời tiết ở đầu khung nhập: khối riêng biệt, nổi khối giống thanh tab bên dưới (dùng chung [diaryRaisedBar]),
 * nằm ngoài chữ của bài. Chữ 1 dòng, căn giữa khối. Chữ ngắn thì giữ nguyên cỡ 12sp; chữ quá dài thì tự giảm cỡ
 * cho vừa khối (tối thiểu 8sp). Nếu giảm tới mức tối thiểu mà vẫn dài hơn khối thì mới chạy ngang.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiaryWeatherBlock(header: String, palette: AdaptivePalette, modifier: Modifier = Modifier) {
    val capsule = RoundedCornerShape(50)
    val text = header.replace('\n', ' ')
    var fontSize by remember(text) { mutableStateOf(12.sp) }
    var tooLong by remember(text) { mutableStateOf(false) }
    // Chỉ vẽ chữ khi đã chốt xong cỡ chữ, để không thấy chữ nhảy to nhỏ
    var ready by remember(text) { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            // Chừa chỗ quanh khối để bóng đổ không bị khung cuộn cắt mất
            .padding(start = 4.dp, end = 4.dp, top = 3.dp, bottom = 10.dp)
            .fillMaxWidth()
            .diaryRaisedBar(palette, capsule)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            color = palette.textPrimary,
            fontSize = fontSize,
            lineHeight = 16.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            onTextLayout = { r ->
                if (r.didOverflowWidth) {
                    if (fontSize.value > 8f) fontSize = (fontSize.value - 0.5f).sp
                    else {
                        tooLong = true
                        ready = true
                    }
                } else {
                    ready = true
                }
            },
            modifier = Modifier
                .drawWithContent { if (ready) drawContent() }
                .then(if (tooLong) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier)
        )
    }
}

/**
 * Thanh tab mỏng chứa nút chữ T, chỉ hiện khi bàn phím đang mở. Gồm 4 ô đều nhau trải kín thanh: thời tiết, ghi âm,
 * chèn ảnh và chữ T ở ô cuối. Bấm T thì [DiaryFormatToolbar] sổ ra che kín thanh này.
 * Muốn thêm tính năng: thêm một `Box(Modifier.weight(1f))` chứa [DiaryFormatButton] (các ô tự chia đều lại).
 * Nếu muốn thu các nút lại gần nhau: bỏ `weight` và dùng `Arrangement.spacedBy(...)` / `Arrangement.End` cho Row.
 */
@Composable
private fun DiaryTextTabBar(
    palette: AdaptivePalette,
    accent: Color,
    recording: Boolean,
    recElapsedMs: Long,
    onToggleRecord: () -> Unit,
    onPickImage: () -> Unit,
    onOpenFormat: () -> Unit,
    weatherActive: Boolean,
    weatherLoading: Boolean,
    onToggleWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val capsule = RoundedCornerShape(50)
    // Đang ghi âm: biểu tượng micro nháy đỏ <-> trắng liên tục (cùng nhịp với chấm đỏ trên thanh ghi âm)
    val micTint = if (recording && (recElapsedMs / 500L) % 2L == 0L) Color(0xFFE53935) else palette.textPrimary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(DiaryTextBarHeight)
            .diaryRaisedBar(palette, capsule)
            .padding(horizontal = 8.dp)
    ) {
        // Ô 1: chèn khối thời tiết ở đầu bài. Đang chèn thì biểu tượng đổi sang màu chủ đề (nền nút giữ nguyên); bấm lần nữa để bỏ khối
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            DiaryFormatButton(
                active = false,
                accent = accent,
                size = DiaryTextBarButton,
                onClick = { if (!weatherLoading) onToggleWeather() }
            ) {
                if (weatherLoading) {
                    CircularProgressIndicator(
                        color = palette.textPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        Icons.Default.WbSunny,
                        contentDescription = if (weatherActive) "Bỏ khối thời tiết" else "Chèn thời tiết",
                        tint = if (weatherActive) accent else palette.textPrimary,
                        modifier = Modifier.requiredSize(DiaryIconPhoto)
                    )
                }
            }
        }
        // Ô 2: ghi âm. Bấm để bắt đầu; trong lúc ghi âm biểu tượng nháy đỏ <-> trắng và nút này không còn dừng được nữa
        // (chỉ dừng bằng nút ở thanh ghi âm phía trên khung nhập)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            DiaryFormatButton(
                active = false,
                accent = accent,
                size = DiaryTextBarButton,
                onClick = { if (!recording) onToggleRecord() }
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Ghi âm",
                    tint = micTint,
                    modifier = Modifier.requiredSize(DiaryIconMic)
                )
            }
        }
        // Ô 3: chèn ảnh vào khung nhập (kế bên chữ T)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            DiaryFormatButton(active = false, accent = accent, size = DiaryTextBarButton,
                onClick = onPickImage) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "Chèn ảnh vào nhật kí", tint = palette.textPrimary, modifier = Modifier.requiredSize(DiaryIconPhoto))
            }
        }
        // Ô 4: chữ T (luôn ở cuối thanh)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            DiaryFormatButton(active = false, accent = accent, size = DiaryTextBarButton,
                onClick = onOpenFormat) {
                Text("T", color = palette.textPrimary, fontSize = DiaryIconTextSp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            }
        }
    }
}

private val DiaryAudioChipHeight = 44.dp

/** Giữ bộ ghi âm đang chạy (không phải state: chỉ để dừng / dọn khi thoát màn hình). */
private class DiaryRecHolder {
    var recorder: MediaRecorder? = null
    var file: File? = null
}

private fun diaryFmtMs(ms: Long): String {
    val t = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(t / 60L, t % 60L)
}

/**
 * Thẻ đoạn ghi âm nằm ghim ở đầu khung nhập: đang ghi thì hiện đồng hồ + nút dừng; đã có đoạn ghi âm thì
 * bấm nút tròn để phát / tạm dừng, thanh tiến trình và nút ✕ để xóa. Nền tối cố định nên đọc được trên mọi nền nhật kí.
 */
@Composable
private fun DiaryAudioChip(
    recording: Boolean,
    recElapsedMs: Long,
    file: File?,
    durationMs: Long,
    accent: Color,
    onStopRecording: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    val lifecycleOwner = LocalLifecycleOwner.current
    val holder = remember(file) { arrayOfNulls<MediaPlayer>(1) }
    var playing by remember(file) { mutableStateOf(false) }
    var posMs by remember(file) { mutableStateOf(0L) }

    DisposableEffect(file) {
        onDispose {
            try { holder[0]?.release() } catch (_: Exception) { }
            holder[0] = null
        }
    }
    // Ra khỏi app thì tạm dừng phát
    DisposableEffect(lifecycleOwner, file) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) {
                try { holder[0]?.let { if (it.isPlaying) it.pause() } } catch (_: Exception) { }
                playing = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(playing, file) {
        while (playing) {
            posMs = try { holder[0]?.currentPosition?.toLong() ?: 0L } catch (_: Exception) { 0L }
            delay(150)
        }
    }

    fun togglePlay() {
        val f = file ?: return
        try {
            val existing = holder[0]
            val p = existing ?: MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(f.absolutePath)
                prepare()
                setOnCompletionListener {
                    playing = false
                    posMs = 0L
                }
            }
            holder[0] = p
            if (p.isPlaying) {
                p.pause()
                playing = false
            } else {
                p.start()
                playing = true
            }
        } catch (_: Exception) {
            try { holder[0]?.release() } catch (_: Exception) { }
            holder[0] = null
            playing = false
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(DiaryAudioChipHeight)
            .clip(shape)
            .background(DiaryToolbarBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(start = 6.dp, end = 6.dp)
    ) {
        if (recording) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935).copy(alpha = if ((recElapsedMs / 500L) % 2L == 0L) 1f else 0.35f))
            )
            Text(
                "Đang ghi âm  ${diaryFmtMs(recElapsedMs)} / ${diaryFmtMs(DiaryStore.MAX_AUDIO_MS.toLong())}",
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .clickable(onClick = onStopRecording)
            ) {
                Icon(Icons.Default.Stop, contentDescription = "Dừng ghi âm", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        } else if (file != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable { togglePlay() }
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "Tạm dừng" else "Phát đoạn ghi âm",
                    tint = Color(0xFF1B1C22),
                    modifier = Modifier.size(20.dp)
                )
            }
            val fraction = if (durationMs > 0L) (posMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(accent)
                )
            }
            Text(
                "${diaryFmtMs(if (playing || posMs > 0L) posMs else 0L)} / ${diaryFmtMs(durationMs)}",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Xóa đoạn ghi âm", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Hiệu ứng "vén" từ bên phải sang trái: nội dung luôn được bố cục ở kích thước đầy đủ, chỉ phần nhìn thấy
 * (từ mép phải tới một đường dọc) là mở rộng dần theo [progress] 0..1. Vùng cắt chừa dư ra ngoài để bóng đổ
 * của thanh không bị cắt, nhờ đó lúc cuối hiệu ứng không bị "bật" bóng.
 */
private fun Modifier.diaryRevealFromEnd(progress: Float): Modifier = this.drawWithContent {
    val pad = 24.dp.toPx()
    val left = (size.width + pad) * (1f - progress) - pad
    clipRect(left = left, top = -pad, right = size.width + pad, bottom = size.height + pad) {
        this@drawWithContent.drawContent()
    }
}

/**
 * Thanh định dạng (mở ra khi bấm chữ T): B / I / U / căn lề / font / màu chữ / nền chữ / cỡ chữ ... và X.
 * Cùng kích thước, cùng vị trí với [DiaryTextTabBar] nên khi sổ ra sẽ che kín thanh đó.
 * Các nút định dạng vuốt ngang qua lại được; nút X nằm ngoài vùng vuốt nên luôn đứng yên ở cuối bên phải.
 */
@Composable
private fun DiaryFormatToolbar(
    palette: AdaptivePalette,
    buf: RichBuffer,
    accent: Color,
    pickerMode: Int,
    onPickerMode: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bold = buf.isActive { it.bold }
    val italic = buf.isActive { it.italic }
    val underline = buf.isActive { it.underline }
    val fg = buf.currentFg()
    val bg = buf.currentBg()
    val size = buf.currentSize()
    val font = buf.currentFont()
    val align = buf.currentAlign()
    val capsule = RoundedCornerShape(50)
    val dim = palette.textPrimary.copy(alpha = 0.35f)
    val bs = DiaryTextBarButton
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(DiaryTextBarHeight)
            .diaryRaisedBar(palette, capsule)
    ) {
        // Vùng các nút định dạng: vuốt ngang để xem thêm
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(start = 8.dp, end = 4.dp)
        ) {
            DiaryFormatButton(active = bold, accent = accent, size = bs, onClick = {
                buf.toggle({ it.bold }, { c, v -> c.copy(bold = v) })
            }) {
                Icon(Icons.Default.FormatBold, contentDescription = "In đậm", tint = if (bold) accent else palette.textPrimary, modifier = Modifier.size(DiaryGlyphBox))
            }
            DiaryFormatButton(active = italic, accent = accent, size = bs, onClick = {
                buf.toggle({ it.italic }, { c, v -> c.copy(italic = v) })
            }) {
                Icon(Icons.Default.FormatItalic, contentDescription = "In nghiêng", tint = if (italic) accent else palette.textPrimary, modifier = Modifier.size(DiaryGlyphBox))
            }
            DiaryFormatButton(active = underline, accent = accent, size = bs, onClick = {
                buf.toggle({ it.underline }, { c, v -> c.copy(underline = v) })
            }) {
                Icon(Icons.Default.FormatUnderlined, contentDescription = "Gạch chân", tint = if (underline) accent else palette.textPrimary, modifier = Modifier.size(DiaryGlyphBox))
            }
            // Căn lề: biểu tượng đổi theo căn lề hiện tại
            DiaryFormatButton(active = pickerMode == 5, accent = accent, size = bs, onClick = {
                onPickerMode(if (pickerMode == 5) 0 else 5)
            }) {
                Icon(diaryAlignIcon(align), contentDescription = "Căn lề", tint = if (pickerMode == 5) accent else palette.textPrimary, modifier = Modifier.size(DiaryGlyphBox))
            }
            DiaryFormatButton(
                active = pickerMode == 4, accent = accent, size = bs,
                bar = if (font.isNotEmpty()) accent else dim,
                onClick = { onPickerMode(if (pickerMode == 4) 0 else 4) }
            ) {
                Text(
                    "f",
                    color = if (font.isNotEmpty()) accent else palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            }
            DiaryFormatButton(
                active = pickerMode == 1, accent = accent, size = bs,
                bar = diaryBarColor(fg, dim),
                onClick = { onPickerMode(if (pickerMode == 1) 0 else 1) }
            ) {
                DiaryColorGlyph(Icons.Default.FormatColorText, "Màu chữ", palette.textPrimary, dy = 1.dp)
            }
            DiaryFormatButton(
                active = pickerMode == 2, accent = accent, size = bs,
                bar = diaryBarColor(bg, dim),
                onClick = { onPickerMode(if (pickerMode == 2) 0 else 2) }
            ) {
                DiaryColorGlyph(Icons.Default.FormatColorFill, "Màu nền chữ", palette.textPrimary, dy = 3.dp)
            }
            DiaryFormatButton(
                active = pickerMode == 3, accent = accent, size = bs,
                bar = if (size != 0) accent else dim,
                onClick = { onPickerMode(if (pickerMode == 3) 0 else 3) }
            ) {
                Icon(Icons.Default.FormatSize, contentDescription = "Cỡ chữ", tint = if (size != 0) accent else palette.textPrimary, modifier = Modifier.size(DiaryGlyphBox))
            }
        }
        // Nút X cố định: nằm ngoài vùng vuốt nên không bị đẩy đi khi vuốt các nút định dạng
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(palette.textPrimary.copy(alpha = 0.14f))
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            DiaryFormatButton(active = false, accent = accent, size = bs, onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Đóng thanh định dạng", tint = accent, modifier = Modifier.size(DiaryGlyphBox))
            }
        }
    }
}

/** Nút tròn nhỏ Hoàn tác / Làm lại ở hàng ngày tháng. Mờ đi khi không còn bước nào để hoàn tác / làm lại. */
@Composable
private fun DiaryHistoryButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = tint.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Thẻ nhỏ chọn căn lề: trái / giữa / phải / đều hai lề (xếp ngang). */
@Composable
private fun DiaryAlignPanel(
    buf: RichBuffer,
    accent: Color,
    onPicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    val current = buf.currentAlign()
    val options = listOf(
        0 to "Căn trái",
        1 to "Căn giữa",
        2 to "Căn phải",
        3 to "Căn đều hai lề"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(shape)
            .background(DiaryToolbarBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        options.forEach { (code, label) ->
            val selected = code == current
            DiaryFormatButton(active = selected, accent = accent, onClick = {
                buf.setAlign(code)
                onPicked()
            }) {
                Icon(
                    diaryAlignIcon(code),
                    contentDescription = label,
                    tint = if (selected) accent else Color.White,
                    modifier = Modifier.size(DiaryGlyphBox)
                )
            }
        }
    }
}

/** Thẻ chọn font: font mặc định, các font đã tải lên (tối đa 5) và nút tải font mới. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiaryFontPanel(
    buf: RichBuffer,
    fonts: List<DiaryFontInfo>,
    accent: Color,
    onUpload: () -> Unit,
    onLongPressFont: (DiaryFontInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    val current = buf.currentFont()

    @Composable
    fun FontRow(label: String, family: FontFamily?, selected: Boolean, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) accent.copy(alpha = 0.28f) else Color.Transparent)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            Text(
                label,
                fontSize = 16.sp,
                fontFamily = family,
                color = if (selected) accent else Color.White,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .widthIn(min = 230.dp, max = 300.dp)
            .heightIn(max = 340.dp)
            .clip(shape)
            .background(DiaryToolbarBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .verticalScroll(rememberScrollState())
            .padding(8.dp)
    ) {
        FontRow("Font mặc định", null, current.isEmpty()) { buf.setFont("") }
        fonts.forEach { f ->
            FontRow(f.name, DiaryFonts.family(context, f.id), current == f.id, onLongClick = { onLongPressFont(f) }) { buf.setFont(f.id) }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.12f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onUpload)
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Tải lên font của bạn",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${fonts.size}/${DiaryFonts.MAX_FONTS}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
        if (fonts.isNotEmpty()) {
            Text(
                "Ấn giữ tên font để xóa",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 4.dp)
            )
        }
    }
}

/** Bảng chọn cỡ chữ: nhỏ / mặc định / lớn / rất lớn / cực lớn. */
@Composable
private fun DiarySizeRow(buf: RichBuffer, accent: Color, modifier: Modifier = Modifier) {
    val capsule = RoundedCornerShape(50)
    val current = buf.currentSize()
    val levels = listOf(-1 to 13, 0 to 16, 1 to 20, 2 to 24, 3 to 28)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .fillMaxWidth()
            .clip(capsule)
            .background(DiaryToolbarBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), capsule)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        levels.forEach { (level, previewSp) ->
            val selected = level == current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent.copy(alpha = 0.32f) else Color.Transparent)
                    .clickable { buf.setSize(level) }
            ) {
                Text(
                    "A",
                    fontSize = previewSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accent else Color.White
                )
            }
        }
    }
}

/** Bảng chọn màu: màu mặc định, đen/trắng/xám và toàn bộ màu chủ đề của ứng dụng. */
@Composable
private fun DiarySwatchRow(mode: Int, buf: RichBuffer, modifier: Modifier = Modifier) {
    val colors = remember {
        listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF616161.toInt()) + ACCENT_OPTIONS.map { it.colorInt }
    }
    val capsule = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(capsule)
            .background(DiaryToolbarBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), capsule)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // Mặc định (bỏ màu đã chọn)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                .clickable { if (mode == 1) buf.setFg(0) else buf.setBg(0) }
        ) {
            Icon(Icons.Default.Block, contentDescription = "Mặc định", tint = Color.White, modifier = Modifier.size(18.dp))
        }
        colors.forEach { c ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    .clickable {
                        if (mode == 1) buf.setFg(c)
                        else buf.setBg((c and 0x00FFFFFF) or (0x99 shl 24)) // nền chữ hơi trong để chữ vẫn dễ đọc
                    }
            )
        }
    }
}

// =====================================================================
//  CẮT ẢNH NỀN (kéo để di chuyển, chụm hai ngón để phóng to)
// =====================================================================

@Composable
private fun DiaryCropOverlay(
    src: Bitmap?,
    palette: AdaptivePalette,
    accent: Color,
    onCancel: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    AnimatedPopupOverlay(handleBack = false,visible = src != null, onDismiss = {}, dismissOnBackdropClick = false) {
        if (src != null) {
            var zoom by remember(src) { mutableStateOf(1f) }
            var offX by remember(src) { mutableStateOf(0f) }
            var offY by remember(src) { mutableStateOf(0f) }
            var frame by remember(src) { mutableStateOf(IntSize.Zero) }
            val image = remember(src) { src.asImageBitmap() }

            fun baseScale(): Float =
                if (frame.width == 0) 1f
                else maxOf(frame.width.toFloat() / src.width, frame.height.toFloat() / src.height)

            fun maxOffX(z: Float): Float = ((src.width * baseScale() * z - frame.width) / 2f).coerceAtLeast(0f)
            fun maxOffY(z: Float): Float = ((src.height * baseScale() * z - frame.height) / 2f).coerceAtLeast(0f)

            LiquidGlassPopupSurface(palette = palette) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Cắt ảnh nền",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Kéo để di chuyển • Chụm hai ngón để phóng to",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.popupTextSecondary,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.8f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black)
                            .onSizeChanged { frame = it }
                            .pointerInput(src) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val newZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                    zoom = newZoom
                                    offX = (offX + pan.x).coerceIn(-maxOffX(newZoom), maxOffX(newZoom))
                                    offY = (offY + pan.y).coerceIn(-maxOffY(newZoom), maxOffY(newZoom))
                                }
                            }
                    ) {
                        Image(
                            bitmap = image,
                            contentDescription = "Ảnh cần cắt",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offX
                                    translationY = offY
                                }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Hủy", fontWeight = FontWeight.Bold, maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                zoom = 1f
                                offX = 0f
                                offY = 0f
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Đặt lại", fontWeight = FontWeight.Bold, maxLines = 1) }
                        Button(
                            onClick = {
                                val sc = baseScale() * zoom
                                if (sc > 0f && frame.width > 0) {
                                    val visW = frame.width / sc
                                    val visH = frame.height / sc
                                    val cx = src.width / 2f - offX / sc
                                    val cy = src.height / 2f - offY / sc
                                    val w = visW.toInt().coerceIn(1, src.width)
                                    val h = visH.toInt().coerceIn(1, src.height)
                                    val l = (cx - visW / 2f).toInt().coerceIn(0, src.width - w)
                                    val t = (cy - visH / 2f).toInt().coerceIn(0, src.height - h)
                                    var out = Bitmap.createBitmap(src, l, t, w, h)
                                    if (out.width > 1080) {
                                        out = Bitmap.createScaledBitmap(
                                            out,
                                            1080,
                                            (out.height * 1080f / out.width).toInt().coerceAtLeast(1),
                                            true
                                        )
                                    }
                                    onDone(out)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Xong", fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }
    }
}

// =====================================================================
//  POP-UP VIẾT / SỬA NHẬT KÍ
// =====================================================================

@Composable
internal fun DiaryEditorOverlay(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val session = state.editor
    var last by remember { mutableStateOf<DiaryEditorSession?>(null) }
    LaunchedEffect(session) { if (session != null) last = session }
    val shown = session ?: last
    AnimatedVisibility(
        visible = session != null,
        enter = fadeIn(tween(200)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 8 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 8 },
        modifier = Modifier.fillMaxSize()
    ) {
        if (shown != null) DiaryEditorScreen(state, shown, palette, accent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiaryEditorScreen(
    state: DiaryUiState,
    s: DiaryEditorSession,
    palette: AdaptivePalette,
    accent: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val buf = s.buffer
    buf.fontResolver = { id -> DiaryFonts.family(context, id) }
    var toolbarOpen by remember { mutableStateOf(false) }
    var pickerMode by remember { mutableIntStateOf(0) }
    // Nút "Xóa nền" chỉ hiện sau khi đã bấm nền ngẫu nhiên. bgDirtyBeforeRandom: lúc chưa random, nền đã bị sửa chưa
    // (để xóa nền xong mà nội dung y như lúc mở thì không bị tính là "chưa lưu")
    var bgRandomUsed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var bgDirtyBeforeRandom by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // Pop-up chọn Tải ảnh / Chia sẻ khi bấm nút tải thẻ nhật kí
    var showDownloadPopup by remember { mutableStateOf(false) }
    // Khối thời tiết: hiện thành một khung riêng ở đầu khung nhập giống ảnh chèn, KHÔNG nằm trong chữ của bài
    // (không sửa được, không vào thẻ chia sẻ, không tính vào giới hạn ký tự). Được lưu kèm bài và hiện lại khi mở bài.
    var weatherHeader by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherBlockHeightPx by remember { mutableIntStateOf(0) }
    // Khối thời tiết đã lưu trong bài (để biết khi nào có thay đổi chưa lưu) và cờ đã nạp từ bộ nhớ
    var weatherSaved by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var weatherLoaded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val weatherChanged = weatherHeader != weatherSaved
    LaunchedEffect(s.entryId, s.savedId) {
        if (weatherLoaded) return@LaunchedEffect
        val id = (s.entryId ?: s.savedId)?.toString() ?: return@LaunchedEffect
        weatherLoaded = true
        val saved = DiaryStore.loadWeather(context, id)
        if (saved != null && weatherHeader == null && weatherSaved == null) {
            weatherHeader = saved
            weatherSaved = saved
        }
    }

    // Thanh chữ T chỉ hiện khi bàn phím đang mở. Riêng lúc đang mở hộp chọn file font (bàn phím tạm ẩn) thì giữ thanh lại.
    val imeVisible = WindowInsets.isImeVisible
    var keepBar by remember { mutableStateOf(false) }
    val barVisible = imeVisible || keepBar
    LaunchedEffect(barVisible) {
        if (!barVisible) {
            toolbarOpen = false
            pickerMode = 0
        }
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    // ----- Ghi âm (tối đa 1 đoạn / nhật kí, dài tối đa 5 phút) -----
    val rec = remember { DiaryRecHolder() }
    var recording by remember { mutableStateOf(false) }
    var recElapsedMs by remember { mutableStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    /** Dừng ghi âm và đưa đoạn vừa ghi vào khung nhập. */
    fun stopRecording(auto: Boolean = false) {
        val r = rec.recorder ?: return
        val f = rec.file
        rec.recorder = null
        rec.file = null
        recording = false
        var ok = true
        try { r.stop() } catch (_: RuntimeException) { ok = false }   // ghi quá ngắn thì stop() báo lỗi
        try { r.release() } catch (_: Exception) { }
        if (ok && f != null && f.exists() && f.length() > 0L) {
            s.audioFile = f
            s.audioChanged = true
            if (auto) toast("Đã đủ 5 phút, đã tự dừng ghi âm")
        } else {
            try { f?.delete() } catch (_: Exception) { }
            toast("Đoạn ghi âm quá ngắn, hãy thử lại")
        }
    }

    fun doStartRecording() {
        if (rec.recorder != null || s.audioFile != null) return
        val f = File(context.cacheDir, "diary_rec_${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(16000)
            r.setAudioEncodingBitRate(32000)
            r.setMaxDuration(DiaryStore.MAX_AUDIO_MS)
            r.setOutputFile(f.absolutePath)
            r.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopRecording(auto = true)
            }
            r.prepare()
            r.start()
            rec.recorder = r
            rec.file = f
            recElapsedMs = 0L
            recording = true
        } catch (_: Exception) {
            try { r.release() } catch (_: Exception) { }
            try { f.delete() } catch (_: Exception) { }
            toast("Không bắt đầu ghi âm được, micro có thể đang được ứng dụng khác dùng")
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doStartRecording() else toast("Cần cấp quyền micro để ghi âm nhật kí")
    }

    fun toggleRecording() {
        if (rec.recorder != null) {
            stopRecording()
            return
        }
        if (s.audioFile != null) {
            toast("Mỗi nhật kí chỉ ghi âm được 1 đoạn. Hãy xóa đoạn hiện tại (nút ✕) trước")
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            doStartRecording()
        } else {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Đồng hồ ghi âm; tự dừng khi đủ 5 phút (phòng khi bộ ghi không báo)
    LaunchedEffect(recording) {
        if (!recording) return@LaunchedEffect
        val t0 = SystemClock.elapsedRealtime()
        while (rec.recorder != null) {
            recElapsedMs = SystemClock.elapsedRealtime() - t0
            if (recElapsedMs >= DiaryStore.MAX_AUDIO_MS) {
                stopRecording(auto = true)
                break
            }
            delay(250)
        }
    }

    // Ra khỏi app thì dừng ghi (Android không cho ghi âm nền); thoát màn hình thì bỏ đoạn đang ghi dở và dọn file tạm
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) stopRecording() }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            rec.recorder?.let { r ->
                try { r.stop() } catch (_: Exception) { }
                try { r.release() } catch (_: Exception) { }
            }
            rec.recorder = null
            try {
                context.cacheDir.listFiles { f -> f.name.startsWith("diary_rec_") }?.forEach { it.delete() }
            } catch (_: Exception) { }
        }
    }

    // Độ dài đoạn ghi âm (đọc từ file)
    LaunchedEffect(s.audioFile) {
        val f = s.audioFile
        s.audioDurationMs = if (f == null) 0L else withContext(Dispatchers.IO) {
            try {
                val m = MediaMetadataRetriever()
                try {
                    m.setDataSource(f.absolutePath)
                    m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally {
                    m.release()
                }
            } catch (_: Exception) {
                0L
            }
        }
    }

    // Vẽ nền xem trước mỗi khi đổi nền / ảnh (nền trong khung = nền của thẻ tải về)
    LaunchedEffect(s.bg, s.photo, palette.isDark) {
        if (s.bg.kind == 3) {
            // Không nền: dùng nền cơ bản của app, chữ theo sáng/tối của app
            s.bgPreview = null
            s.bgIsDark = palette.isDark
            return@LaunchedEffect
        }
        val (small, dark) = withContext(Dispatchers.Default) {
            val res = ShareCardHelper.renderDiaryBackground(s.bg, s.photo)
            val sm = Bitmap.createScaledBitmap(res.bitmap, 540, 675, true)
            if (sm !== res.bitmap) res.bitmap.recycle()
            Pair(sm, res.isDark)
        }
        s.bgPreview = small
        s.bgIsDark = dark
    }

    LaunchedEffect(Unit) {
        if (s.entryId == null) {
            delay(320)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun closeEditor() {
        focusManager.clearFocus()
        state.editor = null
    }

    fun requestClose() {
        if (rec.recorder != null) stopRecording()   // đưa đoạn đang ghi vào bài để hỏi lưu như bình thường
        if (s.dirty || weatherHeader != weatherSaved) s.showUnsaved = true else closeEditor()
    }

    fun doSave(thenClose: Boolean, askContinue: Boolean = false) {
        if (rec.recorder != null) stopRecording()   // đang ghi dở thì dừng và lưu cùng bài
        if (buf.text.isBlank()) {
            toast("Hãy viết nội dung trước khi lưu nhật kí")
            return
        }
        if (s.busy) return
        // Khối thời tiết được lưu kèm bài và vẫn là một khối riêng (nút chèn vẫn sáng). Chỉ ghi lại khi có thay đổi.
        val wxNow = weatherHeader
        val wxChanged = wxNow != weatherSaved
        s.busy = true
        scope.launch {
            DiaryStore.weatherToSave = if (wxChanged) (wxNow ?: "") else null
            val ok = state.save(s)
            DiaryStore.weatherToSave = null
            s.busy = false
            if (ok) {
                weatherSaved = wxNow
                if (askContinue) {
                    focusManager.clearFocus()
                    s.showSavedAsk = true
                } else {
                    toast("Đã lưu nhật kí ✓")
                    if (thenClose) closeEditor()
                }
            } else {
                toast("Không lưu được nhật kí, hãy thử lại")
            }
        }
    }

    suspend fun renderCardBitmap(): Bitmap = ShareCardHelper.renderDiaryAsync(
        context,
        DiaryStore.fullDateLabel(s.date),
        // Thẻ chỉ giữ phần chữ: ảnh chèn thủ công trong khung nhập bị loại bỏ
        buf.plainText(),
        buf.plainRuns(),
        s.bg,
        s.photo
    )

    fun renderAndSaveCard() {
        if (s.busy) return
        s.busy = true
        scope.launch {
            try {
                val bmp = renderCardBitmap()
                val ok = ShareCardHelper.saveToGalleryAsync(context, bmp, "NhatKi")
                toast(if (ok) "Đã tải thẻ nhật kí về máy ✓" else "Không lưu được thẻ, hãy thử lại")
            } catch (_: Exception) {
                toast("Không tạo được thẻ nhật kí")
            } finally {
                s.busy = false
            }
        }
    }

    fun renderAndShareCard() {
        if (s.busy) return
        s.busy = true
        scope.launch {
            try {
                val bmp = renderCardBitmap()
                val ok = CardSharer.share(context, bmp, "NhatKi")
                if (!ok) toast("Không mở được bảng chia sẻ, vui lòng thử lại")
            } catch (_: Exception) {
                toast("Không tạo được thẻ nhật kí")
            } finally {
                s.busy = false
            }
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) renderAndSaveCard() else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    // Tải thẻ về máy (có xin quyền lưu ảnh trên Android cũ)
    fun saveCardToGallery() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveCard()
        }
    }

    // Bấm nút tải thẻ: kiểm tra độ dài rồi mở pop-up Tải ảnh / Chia sẻ
    fun downloadCard() {
        val len = buf.plainText().length
        if (len <= DiaryStore.CARD_MIN_EXCLUSIVE) {
            toast("Cần nhiều hơn ${DiaryStore.CARD_MIN_EXCLUSIVE} ký tự mới tạo được thẻ (hiện có $len)")
            return
        }
        if (len > DiaryStore.CARD_MAX) {
            toast("Nhật kí dài quá ${DiaryStore.CARD_MAX} ký tự nên chưa tạo được thẻ (hiện có $len)")
            return
        }
        focusManager.clearFocus()
        showDownloadPopup = true
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val photo = ShareCardHelper.loadPhotoAsync(context, uri)
                if (photo == null) toast("Không mở được ảnh này, hãy chọn ảnh khác") else s.cropSource = photo
            }
        }
    }

    // ----- Ảnh chèn vào khung nhập (tối đa 1 ảnh / nhật kí) -----
    val inlinePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        scope.launch {
            delay(900)
            keepBar = false
        }
        if (uri != null) {
            scope.launch {
                val bmp = DiaryStore.loadInlineFromUri(context, uri)
                if (bmp == null) {
                    toast("Không mở được ảnh này, hãy chọn ảnh khác")
                } else {
                    val old = s.inlinePhoto
                    s.inlinePhoto = bmp
                    if (buf.insertImageAtCursor()) {
                        s.inlineChanged = true
                        try {
                            focusRequester.requestFocus()
                        } catch (_: Exception) {
                        }
                    } else {
                        s.inlinePhoto = old
                        toast("Không chèn được ảnh (đã có ảnh hoặc đã đủ ${DiaryStore.MAX_CHARS} ký tự)")
                    }
                }
            }
        }
    }

    fun startInlinePhoto() {
        if (buf.hasImage) {
            toast("Mỗi nhật kí chỉ chèn được 1 ảnh. Hãy xóa ảnh hiện tại (nút ✕ trên ảnh) trước")
            return
        }
        keepBar = true
        inlinePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // ----- Font tải lên -----
    var showFontFull by remember { mutableStateOf(false) }
    var evictOnImport by remember { mutableStateOf(false) }
    var fontToDelete by remember { mutableStateOf<DiaryFontInfo?>(null) }

    LaunchedEffect(Unit) {
        state.fonts = withContext(Dispatchers.IO) { DiaryFonts.list(context) }
    }

    val fontPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val evict = evictOnImport
        evictOnImport = false
        scope.launch {
            delay(900)
            keepBar = false
        }
        if (uri != null) {
            scope.launch {
                when (val res = DiaryFonts.import(context, uri, evict)) {
                    is FontImportResult.Ok -> {
                        state.fonts = DiaryFonts.list(context)
                        buf.setFont(res.info.id)
                        toast(
                            if (res.hasVietnamese) "Đã thêm font ${res.info.name} ✓"
                            else "Đã thêm font ${res.info.name}, nhưng font này có thể thiếu dấu tiếng Việt"
                        )
                    }
                    FontImportResult.Full -> showFontFull = true
                    FontImportResult.TooBig -> toast("Font quá lớn (tối đa 10 MB)")
                    FontImportResult.Invalid -> toast("File này không phải font hợp lệ (.ttf / .otf)")
                    FontImportResult.Failed -> toast("Không tải được font, hãy thử lại")
                }
                // Font cũ nhất có thể vừa bị xóa: cập nhật danh sách và vẽ lại chữ
                state.fonts = DiaryFonts.list(context)
                buf.refreshStyles()
            }
        }
    }

    fun startFontUpload() {
        if (state.fonts.size >= DiaryFonts.MAX_FONTS) showFontFull = true
        else {
            keepBar = true
            fontPicker.launch(arrayOf("*/*"))
        }
    }

    // Nút Back của hệ thống: giống nút Trở về (đóng bảng màu trước nếu đang mở)
    BackHandler(enabled = true) {
        if (fontToDelete != null) {
            fontToDelete = null
        } else if (showFontFull) {
            showFontFull = false
        } else if (s.showSavedAsk) {
            s.showSavedAsk = false
            closeEditor()
        } else if (showDownloadPopup) {
            showDownloadPopup = false
        } else if (s.cropSource != null) s.cropSource = null
        else if (s.showUnsaved) s.showUnsaved = false
        else if (pickerMode != 0) pickerMode = 0
        else requestClose()
    }

    val ink = if (s.bgIsDark) Color.White else Color(0xFF1F2430)
    // Khung chữ tự cuộn (để ảnh chèn cuộn cùng chữ): đo vùng nhìn thấy, tính chiều cao ảnh rồi kéo cao dòng chứa ảnh
    val textScroll = rememberScrollState()

    // Nút thời tiết: bấm lần đầu hiện khối ở đầu khung nhập (nút đổi màu), bấm lần nữa thì bỏ khối. Lưu bài thì khối được lưu theo.
    val weatherActive = weatherHeader != null
    fun toggleWeatherHeader() {
        if (weatherHeader != null) {
            weatherHeader = null
            return
        }
        if (weatherLoading) return
        scope.launch {
            weatherLoading = true
            try {
                var w = AppPrefs.getWeather(context)
                val stale = w.currentTemp.startsWith("--") ||
                    System.currentTimeMillis() - w.lastUpdated > 3L * 60L * 60L * 1000L
                // Dữ liệu cũ / chưa có thì thử cập nhật (tối đa 6 giây), không được thì dùng bản đang có
                if (stale) w = withTimeoutOrNull(6000L) { WeatherService.syncWeather(context) } ?: w
                if (w.currentTemp.startsWith("--")) {
                    toast("Chưa có dữ liệu thời tiết, kiểm tra mạng rồi thử lại")
                    return@launch
                }
                weatherHeader = diaryWeatherHeader(w)
                textScroll.animateScrollTo(0)
            } finally {
                weatherLoading = false
            }
        }
    }
    var viewportWpx by remember { mutableIntStateOf(0) }
    var viewportHpx by remember { mutableIntStateOf(0) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Vị trí (top, cao) hợp lệ gần nhất của khung ảnh chèn, không phải state
    val imgGeo = remember(s.inlinePhoto) { IntArray(2) }
    run {
        val bmp = s.inlinePhoto
        val lineGap = with(LocalDensity.current) { 16.dp.toPx() }
        // Ảnh rộng hết khung, cao theo đúng tỉ lệ gốc (không giới hạn chiều cao); ảnh dài thì cuộn khung xuống để xem tiếp
        val imgH = if (bmp != null && viewportWpx > 0 && bmp.width > 0 && bmp.height > 0) {
            viewportWpx * bmp.height / bmp.width.toFloat()
        } else 0f
        buf.imageLineSp = if (imgH > 0f && buf.hasImage) with(LocalDensity.current) { (imgH + lineGap).toSp().value } else 0f
    }
    val visual = remember(buf.version, buf.tfv.text, buf.imageLineSp) { buf.visualTransformation() }

    // Chừa chỗ phía dưới ô chữ cho thanh định dạng / nút T / bảng màu - font - cỡ chữ.
    // Tay cầm bôi đen (giọt vàng) là cửa sổ nổi nằm TRÊN mọi thứ nên nếu nó rơi vào vùng nút thì chặn mất cú chạm.
    // Vì vậy vùng chữ luôn kết thúc cách các nút một khoảng bằng chiều cao tay cầm (~28dp):
    // chữ ở ngoài vùng này thì tay cầm bị ẩn, còn dòng cuối của vùng thì tay cầm chỉ thò xuống khoảng đệm.
    val density = LocalDensity.current
    var pickerPanelHeightPx by remember { mutableIntStateOf(0) }
    var editorFrameHeightPx by remember { mutableIntStateOf(0) }
    val reserveTarget: Dp = run {
        // Thanh chữ T (cao 44dp + cách đáy 8dp) + 32dp khoảng đệm cho tay cầm. Không có bàn phím thì không có thanh nên chừa ít.
        val base = if (barVisible) DiaryTextBarHeight + DiaryTextBarBottomGap + 32.dp else 14.dp
        if (barVisible && toolbarOpen && pickerMode != 0 && pickerPanelHeightPx > 0) {
            // bảng nằm ngay trên thanh, cao h; cộng 28dp đệm phía trên bảng
            val withPanel = DiaryTextBarHeight + DiaryTextBarBottomGap + 2.dp + 28.dp + with(density) { pickerPanelHeightPx.toDp() }
            // luôn giữ lại ít nhất ~90dp cho chữ (máy nhỏ + bàn phím đang mở)
            val frameDp = with(density) { editorFrameHeightPx.toDp() }
            val cap = (frameDp - 18.dp - 90.dp).coerceAtLeast(base)
            if (withPanel < cap) withPanel else cap
        } else base
    }
    val textBottomReserve by animateDpAsState(
        targetValue = reserveTarget,
        animationSpec = tween(180),
        label = "diaryTextBottomReserve"
    )

    // Tự cuộn để con trỏ luôn nằm trong vùng nhìn thấy (phía trên thanh tab / bảng chọn): chạy khi bấm vào khung,
    // khi bàn phím mở làm khung co lại, khi gõ chữ hoặc đổi vị trí con trỏ.
    var fieldFocused by remember { mutableStateOf(false) }
    val caret = buf.tfv.selection.end
    LaunchedEffect(fieldFocused, caret, textLayout, viewportHpx, reserveTarget, weatherHeader, weatherBlockHeightPx) {
        val layout = textLayout ?: return@LaunchedEffect
        if (!fieldFocused || viewportHpx <= 0) return@LaunchedEffect
        val len = layout.layoutInput.text.length
        val rect = layout.getCursorRect(caret.coerceIn(0, len))
        val margin = with(density) { 12.dp.toPx() }
        val reservePx = with(density) { reserveTarget.toPx() }
        val visibleH = (viewportHpx - reservePx).coerceAtLeast(with(density) { 48.dp.toPx() })
        val top = textScroll.value.toFloat()
        val bottom = top + visibleH
        // Khối thời tiết nằm phía trên ô chữ nên toạ độ con trỏ phải cộng thêm chiều cao của nó
        val blockPx = if (weatherHeader != null) weatherBlockHeightPx.toFloat() else 0f
        val rectTop = rect.top + blockPx
        val rectBottom = rect.bottom + blockPx
        when {
            rectBottom + margin > bottom ->
                textScroll.animateScrollTo((rectBottom + margin - visibleH).roundToInt().coerceAtLeast(0))
            rectTop - margin < top ->
                textScroll.animateScrollTo((rectTop - margin).roundToInt().coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.screenBg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Thanh tab 5 nút: Trở về | Nền ngẫu nhiên | Ảnh nền | Tải về | Lưu (bấm hoặc kéo qua lại để chọn)
            DiaryToolTabBar(
                palette = palette,
                accent = accent,
                items = listOf(
                    DiaryToolItem(Icons.Default.ArrowBack, "Trở về") { requestClose() },
                    DiaryToolItem(Icons.Default.Casino, "Nền ngẫu nhiên", effect = 1) {
                        if (!bgRandomUsed) {
                            bgDirtyBeforeRandom = s.bgDirty
                            bgRandomUsed = true
                        }
                        s.bg = ShareCardHelper.randomDiaryBg()
                        s.bgDirty = true
                    },
                    DiaryToolItem(Icons.Default.AddPhotoAlternate, "Ảnh nền của bạn", effect = 2) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    DiaryToolItem(Icons.Default.Download, "Tải thẻ nhật kí", effect = 3) { downloadCard() },
                    DiaryToolItem(Icons.Default.Save, "Lưu nhật kí", filled = true, effect = 4) { doSave(false, askContinue = true) }
                )
            )

            // Hàng: ngày tháng | Hoàn tác - Làm lại (ở giữa phần trống) | số ký tự
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    DiaryStore.fullDateLabel(s.date) + if (s.savedId == null) " • Nhật kí mới" else "",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))
                DiaryHistoryButton(Icons.Default.Undo, "Hoàn tác", buf.canUndo, palette.textPrimary) { buf.undo() }
                DiaryHistoryButton(Icons.Default.Redo, "Làm lại", buf.canRedo, palette.textPrimary) { buf.redo() }
                Spacer(Modifier.weight(1f))
                val len = buf.text.length
                Text(
                    "$len/${DiaryStore.MAX_CHARS}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (len >= DiaryStore.MAX_CHARS) Color(0xFFE53935) else palette.textSecondary,
                    maxLines = 1
                )
                if (s.dirty || weatherChanged) {
                    Text("  • chưa lưu", fontSize = 12.sp, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            // Khung nhập nhật kí: nền (ngẫu nhiên / ảnh của bạn) + chữ tự đổi sáng/tối
            val frameShape = RoundedCornerShape(24.dp)
            // Hộp ngoài không cắt: để nút "Xóa nền" gác lên mép trên của khung mà không bị khung cắt mất
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { editorFrameHeightPx = it.height }
                    .clip(frameShape)
                    .background(palette.cardBg)
                    .border(1.dp, palette.border, frameShape)
            ) {
                val preview = s.bgPreview
                if (preview != null) {
                    val img = remember(preview) { preview.asImageBitmap() }
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Chạm nhanh vào khung nhập (không kéo, không ấn giữ) thì đóng thanh chữ T.
                        // Không chặn sự kiện nên con trỏ vẫn đặt bình thường; ấn giữ / kéo để bôi đen chữ thì giữ nguyên thanh.
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                }
                                if (up != null && (up.position - down.position).getDistance() < viewConfiguration.touchSlop) {
                                    if (toolbarOpen) {
                                        toolbarOpen = false
                                        pickerMode = 0
                                    }
                                }
                            }
                        }
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp)
                ) {
                    val viewportDp = with(density) { viewportHpx.toDp() }
                    // Thẻ ghi âm ghim ở đầu khung; vùng chữ cuộn nằm ngay dưới nó
                    val showAudioChip = recording || s.audioFile != null
                    val audioTop by animateDpAsState(
                        targetValue = if (showAudioChip) DiaryAudioChipHeight + 8.dp else 0.dp,
                        animationSpec = tween(150),
                        label = "diaryAudioTop"
                    )
                    if (showAudioChip) {
                        DiaryAudioChip(
                            recording = recording,
                            recElapsedMs = recElapsedMs,
                            file = s.audioFile,
                            durationMs = s.audioDurationMs,
                            accent = accent,
                            onStopRecording = { stopRecording() },
                            onDelete = {
                                // File tạm vừa ghi (chưa lưu) thì xóa luôn; file đã lưu sẽ bị xóa khi lưu bài
                                s.audioFile?.let { f ->
                                    if (f.parentFile?.absolutePath == context.cacheDir.absolutePath) {
                                        try { f.delete() } catch (_: Exception) { }
                                    }
                                }
                                s.audioFile = null
                                s.audioChanged = true
                            },
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = audioTop)
                            .onSizeChanged {
                                viewportWpx = it.width
                                viewportHpx = it.height
                            }
                            .verticalScroll(textScroll)
                            // Khoảng chừa nằm trong nội dung cuộn: cuối bài cuộn lên được trên thanh tab nổi, còn chữ vẫn chạy phía sau thanh
                            .padding(bottom = textBottomReserve)
                    ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    // Khối thời tiết: khung riêng ở đầu, cuộn cùng chữ
                    weatherHeader?.let { wh ->
                        DiaryWeatherBlock(
                            header = wh,
                            palette = palette,
                            modifier = Modifier.onSizeChanged { weatherBlockHeightPx = it.height }
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                    BasicTextField(
                        value = buf.tfv,
                        onValueChange = { nv -> buf.onValueChange(nv) },
                        textStyle = TextStyle(
                            color = ink,
                            fontSize = BASE_FONT_SP.sp,
                            // Có chữ đổi cỡ thì để dòng tự co giãn, tránh bị cắt/đè dòng
                            lineHeight = if (buf.hasSized) androidx.compose.ui.unit.TextUnit.Unspecified else 25.sp,
                            fontFamily = FontFamily.SansSerif
                        ),
                        cursorBrush = SolidColor(ink),
                        visualTransformation = visual,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        onTextLayout = { textLayout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = (viewportDp - textBottomReserve - (if (weatherHeader != null) with(density) { weatherBlockHeightPx.toDp() } else 0.dp)).coerceAtLeast(0.dp))
                            .focusRequester(focusRequester)
                            .onFocusChanged { fieldFocused = it.isFocused },
                        decorationBox = { inner ->
                            // propagateMinConstraints: ép vùng chữ luôn rộng bằng cả khung nhập. Nếu không,
                            // chữ chỉ rộng vừa nội dung nên căn giữa / căn phải bị lệch so với khung.
                            Box(modifier = Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                                if (buf.text.isEmpty()) {
                                    Text(
                                        "Hôm nay của bạn thế nào…",
                                        color = ink.copy(alpha = 0.5f),
                                        fontSize = 17.sp,
                                        textAlign = diaryTextAlign(buf.currentAlign()),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                inner()
                            }
                        }
                    )

                    // Ảnh chèn: vẽ đè lên dòng đã được kéo cao, bo góc tự động; cuộn cùng chữ
                    val imgBmp = s.inlinePhoto
                    val imgIdx = buf.imageIndex
                    val layout = textLayout
                    if (imgBmp != null && buf.imageLineSp > 0f && imgIdx >= 0 && layout != null &&
                        imgIdx < layout.layoutInput.text.length
                    ) {
                        val line = layout.getLineForOffset(imgIdx)
                        val lineTop = layout.getLineTop(line)
                        val gap = with(density) { 8.dp.roundToPx() }
                        val lineH = layout.getLineBottom(line) - lineTop
                        // onTextLayout chậm hơn nội dung 1 khung hình: lúc xóa chữ, layout cũ có thể chưa phải dòng ảnh (cao ~25sp)
                        // -> ảnh bị vẽ nhỏ xíu / biến mất 1 nhịp. Chỉ nhận layout khi dòng đó đủ cao như dòng ảnh,
                        // còn không thì giữ vị trí hợp lệ gần nhất.
                        val expectedLineH = with(density) { buf.imageLineSp.sp.toPx() }
                        if (lineH >= expectedLineH * 0.9f) {
                            imgGeo[0] = lineTop.roundToInt()
                            imgGeo[1] = lineH.roundToInt() - 2 * gap
                        }
                        val top = imgGeo[0]
                        val hPx = imgGeo[1]
                        if (hPx > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .offset { IntOffset(0, top + gap) }
                                    .fillMaxWidth()
                                    .height(with(density) { hPx.toDp() })
                            ) {
                              // Khung ảnh theo đúng tỉ lệ ảnh gốc: không cắt, không méo
                              Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(imgBmp.width / imgBmp.height.toFloat(), matchHeightConstraintsFirst = true)
                                    .clip(RoundedCornerShape(16.dp))
                              ) {
                                val img = remember(imgBmp) { imgBmp.asImageBitmap() }
                                Image(
                                    bitmap = img,
                                    contentDescription = "Ảnh trong nhật kí",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x99000000))
                                        .clickable { buf.removeImage() }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Xóa ảnh", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                              }
                            }
                        }
                    }
                    }
                    }
                    }
                }

                if (buf.hitLimit) {
                    Text(
                        "Đã đủ ${DiaryStore.MAX_CHARS} ký tự",
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xCCE53935))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Bảng chọn màu (nằm phía trên thanh định dạng)
                androidx.compose.animation.AnimatedVisibility(
                    visible = toolbarOpen && pickerMode != 0,
                    enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 10.dp, end = 10.dp, bottom = DiaryTextBarHeight + DiaryTextBarBottomGap + 2.dp)
                ) {
                    // Đo chiều cao bảng để vùng chữ tự co lại, không bị bảng / tay cầm bôi đen đè lên nhau
                    Box(modifier = Modifier.onSizeChanged { pickerPanelHeightPx = it.height }) {
                        if (pickerMode == 5) DiaryAlignPanel(buf = buf, accent = accent, onPicked = { pickerMode = 0 })
                        else if (pickerMode == 4) DiaryFontPanel(buf = buf, fonts = state.fonts, accent = accent, onUpload = { startFontUpload() }, onLongPressFont = { fontToDelete = it })
                        else if (pickerMode == 3) DiarySizeRow(buf = buf, accent = accent)
                        else DiarySwatchRow(mode = if (pickerMode == 0) 1 else pickerMode, buf = buf)
                    }
                }

                // Thanh chữ T + thanh định dạng dùng CHUNG một khung (cùng vị trí, cùng kích thước). Bàn phím mở thì cả khung
                // hiện lên; bấm T / X thì thanh định dạng được "vén" ra / vào từ bên phải ngay trên thanh chữ T.
                // Không đổi kích thước hay dựng lại bố cục trong lúc chuyển nên các nút không bị nhảy.
                androidx.compose.animation.AnimatedVisibility(
                    visible = barVisible,
                    enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                    exit = fadeOut(tween(100)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 10.dp, end = 10.dp, bottom = DiaryTextBarBottomGap)
                ) {
                    val reveal by animateFloatAsState(
                        targetValue = if (toolbarOpen) 1f else 0f,
                        animationSpec = tween(if (toolbarOpen) 240 else 200, easing = FastOutSlowInEasing),
                        label = "diaryFormatReveal"
                    )
                    Box {
                        // Thanh chữ T nằm dưới; khi thanh định dạng đã che kín hẳn thì bỏ hẳn để không nhận chạm xuyên qua
                        if (reveal < 1f) {
                            DiaryTextTabBar(
                                palette = palette,
                                accent = accent,
                                recording = recording,
                                recElapsedMs = recElapsedMs,
                                onToggleRecord = { toggleRecording() },
                                onPickImage = { startInlinePhoto() },
                                onOpenFormat = { toolbarOpen = true },
                                weatherActive = weatherActive,
                                weatherLoading = weatherLoading,
                                onToggleWeather = { toggleWeatherHeader() }
                            )
                        }
                        if (reveal > 0f) {
                            DiaryFormatToolbar(
                                palette = palette,
                                buf = buf,
                                accent = accent,
                                pickerMode = pickerMode,
                                onPickerMode = { pickerMode = it },
                                onClose = {
                                    toolbarOpen = false
                                    pickerMode = 0
                                },
                                modifier = Modifier.diaryRevealFromEnd(reveal)
                            )
                        }
                    }
                }

                if (s.busy) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f))
                    ) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }

            // Nút "Xóa nền": chỉ hiện sau khi bấm nền ngẫu nhiên. Gác ngang mép trên của khung, lệch về bên phải:
            // nửa trên nằm ở khoảng trống giữa hàng ngày tháng và khung, nửa dưới chỉ lấn vào vùng đệm 18dp của khung
            // (chữ và ảnh bắt đầu sau vùng đệm này) nên không che nội dung.
            androidx.compose.animation.AnimatedVisibility(
                visible = bgRandomUsed && s.bg.kind != 3,
                enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.8f),
                exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.8f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 36.dp)
                    .offset(y = (-14).dp)
            ) {
                val pillShape = RoundedCornerShape(50)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(28.dp)
                        .shadow(4.dp, pillShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(pillShape)
                        .background(palette.cardBg.copy(alpha = 1f))
                        .border(1.dp, accent.copy(alpha = 0.7f), pillShape)
                        .clickable {
                            s.bg = DiaryBgSpec(3, 0, 0, 0)
                            s.bgDirty = s.savedId != null || s.photoChanged || bgDirtyBeforeRandom
                            bgRandomUsed = false
                        }
                        .padding(start = 8.dp, end = 12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Xóa nền", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1)
                }
            }
            }
        }

        // Pop-up khi bấm nút tải thẻ nhật kí: Tải ảnh | Chia sẻ | Đóng
        AnimatedPopupOverlay(handleBack = false,
            visible = showDownloadPopup,
            onDismiss = { showDownloadPopup = false },
            dismissOnBackdropClick = true
        ) {
            LiquidGlassPopupSurface(palette = palette) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Thẻ nhật kí",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Bạn muốn tải thẻ về máy hay chia sẻ trực tiếp?",
                        fontSize = 14.sp,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                showDownloadPopup = false
                                saveCardToGallery()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tải thẻ", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                showDownloadPopup = false
                                renderAndShareCard()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Chia sẻ", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDownloadPopup = false },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Đóng", fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }

        // Cảnh báo chưa lưu khi bấm Trở về
        AnimatedPopupOverlay(handleBack = false,
            visible = s.showUnsaved,
            onDismiss = { s.showUnsaved = false },
            dismissOnBackdropClick = true
        ) {
            LiquidGlassPopupSurface(palette = palette) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Bạn chưa lưu nhật kí",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Lưu ngay để không mất nội dung vừa viết?",
                        fontSize = 14.sp,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                s.showUnsaved = false
                                closeEditor()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Không lưu", fontWeight = FontWeight.Bold, maxLines = 1) }
                        Button(
                            onClick = {
                                s.showUnsaved = false
                                doSave(true)
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Lưu ngay", fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }

        // Xác nhận xóa font (ấn giữ tên font)
        run {
            val target = fontToDelete
            var lastTarget by remember { mutableStateOf<DiaryFontInfo?>(null) }
            if (target != null) lastTarget = target
            val shown = target ?: lastTarget
            AnimatedPopupOverlay(handleBack = false,
                visible = target != null,
                onDismiss = { fontToDelete = null },
                dismissOnBackdropClick = false
            ) {
                LiquidGlassPopupSurface(palette = palette) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                        Text(
                            "Xóa font?",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.popupTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Font \"${shown?.name ?: ""}\" sẽ bị xóa khỏi máy. Chữ đang dùng font này sẽ trở về font mặc định.",
                            fontSize = 14.sp,
                            color = palette.popupTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { fontToDelete = null },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Không", fontWeight = FontWeight.Bold, maxLines = 1) }
                            Button(
                                onClick = {
                                    val f = fontToDelete
                                    fontToDelete = null
                                    if (f != null) {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { DiaryFonts.remove(context, f.id) }
                                            buf.clearFont(f.id)
                                            state.fonts = DiaryFonts.list(context)
                                            toast("Đã xóa font ${f.name}")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Xóa", fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                }
            }
        }

        // Quá 5 font: hỏi có xóa font cũ nhất không
        AnimatedPopupOverlay(handleBack = false,
            visible = showFontFull,
            onDismiss = { showFontFull = false },
            dismissOnBackdropClick = false
        ) {
            LiquidGlassPopupSurface(palette = palette) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Đã vượt quá ${DiaryFonts.MAX_FONTS} font",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Sẽ xóa font cũ nhất. Đồng ý chứ?",
                        fontSize = 14.sp,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showFontFull = false },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Không", fontWeight = FontWeight.Bold, maxLines = 1) }
                        Button(
                            onClick = {
                                showFontFull = false
                                // Font cũ nhất chỉ bị xóa sau khi font mới được chọn và hợp lệ
                                evictOnImport = true
                                keepBar = true
                                fontPicker.launch(arrayOf("*/*"))
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Đồng ý", fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }

        // Sau khi lưu: hỏi có muốn nhập tiếp không
        AnimatedPopupOverlay(handleBack = false,
            visible = s.showSavedAsk,
            onDismiss = { },
            dismissOnBackdropClick = false
        ) {
            LiquidGlassPopupSurface(palette = palette) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Nhật kí đã được lưu",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Bạn muốn nhập tiếp?",
                        fontSize = 14.sp,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                s.showSavedAsk = false
                                closeEditor()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Không", fontWeight = FontWeight.Bold, maxLines = 1) }
                        Button(
                            onClick = {
                                s.showSavedAsk = false
                                try {
                                    focusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("OK", fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }

        // Cắt ảnh nền rồi áp dụng
        DiaryCropOverlay(
            src = s.cropSource,
            palette = palette,
            accent = accent,
            onCancel = { s.cropSource = null },
            onDone = { cropped ->
                // Chọn ảnh làm nền cũng hiện nút "Xóa nền" giống nền ngẫu nhiên
                if (!bgRandomUsed) {
                    bgDirtyBeforeRandom = s.bgDirty
                    bgRandomUsed = true
                }
                s.photo = cropped
                s.photoChanged = true
                s.bg = DiaryBgSpec(2, Random.nextInt(), 0, 0)
                s.bgDirty = true
                s.cropSource = null
            }
        )
    }
}
