package com.mrwind.vn

import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role

/**
 * Hàng chọn kiểu widget: Âm lịch | Đồng hồ | Tối giản | ...
 * Tự dài ra khi thêm kiểu mới vào enum WidgetStyle.
 * Mọi ô đều phủ liquid glass (GlassPillButton, cùng phong cách các nút khác):
 * ô đang chọn = kính pha màu nhấn + viền nhấn (SOFT), ô còn lại = kính trong (GLASS).
 */
@Composable
internal fun WidgetStyleChips(
    selected: WidgetStyle,
    accent: Color,
    palette: AdaptivePalette,
    onSelect: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier,
    /** Tăng giá trị này để buộc hàng chip cuộn tới chip đang chọn (dùng khi nhảy từ kết quả tìm kiếm). */
    revealKey: Int = 0
) {
    val listState = rememberLazyListState()
    // Khi đổi kiểu bằng cách vuốt khung xem trước, tự cuộn hàng chip để chip đang chọn luôn nằm giữa, thấy được.
    LaunchedEffect(selected, revealKey) {
        val index = selected.ordinal
        fun visibleItem() = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        if (visibleItem() == null) listState.animateScrollToItem(index)
        visibleItem()?.let { item ->
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            listState.animateScrollBy(item.offset + item.size / 2f - viewportCenter)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        items(WidgetStyle.values().toList()) { style ->
            val isSel = style == selected
            GlassPillButton(
                onClick = { onSelect(style) },
                accentColor = accent,
                palette = palette,
                style = if (isSel) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                labelTextStyle = false
            ) {
                Text(
                    style.title,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSel) accent else palette.textPrimary
                )
            }
        }
    }
}

/**
 * Khung xem trước widget có VUỐT ngang để đổi kiểu + hiệu ứng chuyển cảnh.
 *   - Vuốt sang trái  -> kiểu kế tiếp trong enum WidgetStyle; vuốt sang phải -> kiểu trước đó (đến đầu/cuối thì dừng).
 *   - Thứ tự và số lượng kiểu lấy thẳng từ WidgetStyle.values() (cùng nguồn với hàng chip), nên thêm kiểu mới
 *     vào enum là tự vuốt được, không phải sửa gì ở đây.
 *   - Đổi kiểu bằng chip hay bằng vuốt đều dùng chung một hiệu ứng: kiểu mới trượt vào theo hướng vuốt, kiểu cũ
 *     trượt ra, mờ + thu nhỏ nhẹ, chiều cao khung đổi mượt (các kiểu cao thấp khác nhau).
 *
 * Cử chỉ bắt ở pha Initial và chỉ "nuốt" khi vuốt NGANG vượt ngưỡng, nên cuộn dọc của trang và bản xem trước
 * bên trong không bị ảnh hưởng. [content] nhận kiểu cần vẽ (KHÔNG dùng kiểu đang chọn bên ngoài, vì lúc chuyển cảnh
 * cả kiểu cũ lẫn kiểu mới cùng được vẽ).
 */
@Composable
internal fun WidgetStyleSwipePreview(
    selected: WidgetStyle,
    onSelect: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier,
    /** Chừa lề quanh widget để bóng đổ không bị cắt (AnimatedContent cắt theo khung của nó khi chuyển cảnh). */
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable (WidgetStyle) -> Unit
) {
    val styles = remember { WidgetStyle.values().toList() }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    AnimatedContent(
        targetState = selected,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                val commitDistance = 56.dp.toPx() // vuốt quá ngưỡng này là đổi kiểu
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val slop = viewConfiguration.touchSlop
                    var dx = 0f
                    var dy = 0f
                    var horizontal = false
                    var committed = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y
                        if (!horizontal) {
                            if (abs(dy) > slop && abs(dy) > abs(dx)) break // cuộn dọc: nhường cho trang
                            if (abs(dx) > slop && abs(dx) > abs(dy)) horizontal = true
                        }
                        if (horizontal) {
                            change.consume()
                            if (!committed && abs(dx) > commitDistance) {
                                committed = true // mỗi lần vuốt chỉ đổi một kiểu
                                val next = styles.indexOf(currentSelected) + if (dx < 0) 1 else -1
                                styles.getOrNull(next)?.let { currentOnSelect(it) }
                            }
                        }
                    }
                }
            },
        transitionSpec = {
            val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
            (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { dir * it / 3 } +
                fadeIn(tween(280, delayMillis = 50)) +
                scaleIn(tween(340, easing = FastOutSlowInEasing), initialScale = 0.92f))
                .togetherWith(
                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it / 3 } +
                        fadeOut(tween(160)) +
                        scaleOut(tween(280, easing = FastOutSlowInEasing), targetScale = 0.92f)
                )
                .using(SizeTransform(clip = true) { _, _ -> tween(340, easing = FastOutSlowInEasing) })
        },
        label = "widgetStyleSwipe"
    ) { style ->
        Box(Modifier.padding(contentPadding)) { content(style) }
    }
}

/**
 * Tên nút "có nền" của từng kiểu widget. null = kiểu đó không có lựa chọn nền. Thêm kiểu mới có lựa chọn nền = thêm một dòng ở đây.
 */
internal fun WidgetStyle.backgroundOptionLabel(): String? = when (this) {
    WidgetStyle.MINIMAL -> "Nền"
    WidgetStyle.MINIMAL2 -> "Nền"
    WidgetStyle.CLASSIC -> "Nền"
    WidgetStyle.HTC_FLIP -> "Nền"
    WidgetStyle.LUNAR_HERO -> "Liquid Glass"
    WidgetStyle.CLOCK -> "Nền"
    WidgetStyle.CLOCK2 -> "Nền"
    WidgetStyle.CALENDAR -> "Nền"
    WidgetStyle.CALENDAR2 -> "Nền"
    WidgetStyle.AURORA -> "Nền"
    WidgetStyle.LUNAR_BG -> "Nền"
    WidgetStyle.BENTO -> "Nền"
    WidgetStyle.MONTH_CAL -> "Nền"
    WidgetStyle.MONTH_CAL2 -> "Nền"
    WidgetStyle.WINDOW -> "Nền"
    WidgetStyle.ARCH -> "Nền"
    WidgetStyle.VIETNAM -> "Nền"
    WidgetStyle.VIETNAM2 -> "Nền"
    WidgetStyle.VIETNAM3 -> "Nền"
    WidgetStyle.TRONG_DONG -> "Nền"
    WidgetStyle.TRONG_DONG2 -> "Nền"
    WidgetStyle.CHIM_LAC -> "Nền"
    WidgetStyle.WEATHER -> "Nền"
    WidgetStyle.EVENT -> "Nền"
    WidgetStyle.XMAS -> "Nền"
    WidgetStyle.XMAS2 -> "Nền"
    WidgetStyle.PINE -> "Nền"
    WidgetStyle.SNOWMAN -> "Nền"
    WidgetStyle.QR_CODE -> "Nền"
    WidgetStyle.MR_WIND -> "Nền"
    WidgetStyle.HPBD -> "Nền"
    WidgetStyle.CAL_4X1 -> "Nền"
    WidgetStyle.QUOTE_4X1 -> "Nền"
    WidgetStyle.EVENT2 -> "Nền"
    WidgetStyle.CLOCK_2X1 -> "Nền"
    WidgetStyle.LOCATION_2X1 -> "Nền"
    WidgetStyle.DATE_2X1 -> "Nền"
    else -> null
}

/**
 * Tên nút bật / tắt THỨ BA cạnh Nền | Trong suốt. null = không có nút.
 * Cổ điển: "12h AM/PM". Lịch 4x1: "Thời tiết", Quote 4x1: "Cá nhân" (dùng chung ô lưu của nút thứ ba, xem Cal4x1Renderer.isWeatherMode / Quote4x1Prefs.isPersonal).
 */
internal fun WidgetStyle.toggleOptionLabel(): String? = when (this) {
    WidgetStyle.CLASSIC -> "12h AM/PM"
    WidgetStyle.CAL_4X1 -> "Thời tiết"
    WidgetStyle.QUOTE_4X1 -> "Cá nhân"
    WidgetStyle.QR_CODE -> "2x2"
    else -> null
}

/** Kiểu có nút "12h AM/PM" cạnh Nền / Trong suốt. Hiện chỉ Cổ điển. Thêm kiểu = thêm vào đây + xử lý trong renderer. */
internal fun WidgetStyle.supportsTwelveHour(): Boolean = this == WidgetStyle.CLASSIC

/**
 * Kiểu có nền RIÊNG, cố định (không có hai nút Nền / Trong suốt) nhưng VẪN có công tắc "Chữ tối".
 * Hiện chưa có kiểu nào (Gradient đã bị xóa). Thêm kiểu tương tự = thêm điều kiện ở đây, vd `this == WidgetStyle.TEN_KIEU`.
 */
internal fun WidgetStyle.hasFixedBackground(): Boolean = false

/**
 * Hai nút chọn nền của widget (Tối giản, Âm lịch): [solidLabel] | Trong suốt.
 * Cùng phong cách với hàng chip kiểu widget: ô đang chọn = SOFT + màu nhấn, ô còn lại = GLASS.
 */
@Composable
internal fun WidgetBackgroundChips(
    transparent: Boolean,
    solidLabel: String,
    accent: Color,
    palette: AdaptivePalette,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Nút bật / tắt thứ ba (vd "12h AM/PM"). null = không có. */
    toggleLabel: String? = null,
    toggleChecked: Boolean = false,
    onToggleChange: (Boolean) -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Có nút thứ ba thì thu hẹp lề chữ một chút để cả ba nút vừa một hàng
        val hPad = if (toggleLabel != null) 14.dp else 18.dp
        listOf(false to solidLabel, true to "Trong suốt").forEach { (value, label) ->
            val isSel = transparent == value
            GlassPillButton(
                onClick = { onChange(value) },
                accentColor = accent,
                palette = palette,
                style = if (isSel) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                contentPadding = PaddingValues(horizontal = hPad, vertical = 7.dp),
                labelTextStyle = false
            ) {
                Text(
                    label,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSel) accent else palette.textPrimary
                )
            }
        }
        if (toggleLabel != null) {
            GlassPillButton(
                onClick = { onToggleChange(!toggleChecked) },
                accentColor = accent,
                palette = palette,
                style = if (toggleChecked) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                contentPadding = PaddingValues(horizontal = hPad, vertical = 7.dp),
                labelTextStyle = false
            ) {
                Text(
                    toggleLabel,
                    fontSize = 12.5.sp,
                    fontWeight = if (toggleChecked) FontWeight.Bold else FontWeight.Medium,
                    color = if (toggleChecked) accent else palette.textPrimary
                )
            }
        }
    }
}

/**
 * Hàng công tắc "Chữ tối" (dưới hàng Nền / Trong suốt). Chỉ hiện (trượt xuống) khi đang Trong suốt, vì chữ tối chỉ
 * có nghĩa khi widget nằm trực tiếp trên hình nền. Tắt = chữ sáng như cũ, bật = chữ tối cho hình nền sáng.
 */
@Composable
internal fun WidgetTextToneRow(
    visible: Boolean,
    dark: Boolean,
    accent: Color,
    palette: AdaptivePalette,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "Dùng khi hình nền sáng"
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
        exit = shrinkVertically(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(160))
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Chữ tối", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                Text(subtitle, fontSize = 11.sp, color = palette.textSecondary)
            }
            // Cùng GlassSwitch với các công tắc khác trong app; chỉ bấm vào công tắc mới đổi, bấm chữ thì không
            GlassSwitch(checked = dark, onCheckedChange = onChange, accentColor = accent, palette = palette)
        }
    }
}

/**
 * Hàng thanh kéo "Độ trong" của nền kính (dưới hàng Nền / Trong suốt). Chỉ hiện (trượt xuống) khi đang chọn Nền.
 * Cùng kiểu với thanh Âm lượng nhạc nền (khung kính + thanh mảnh + nút tròn), nhưng nhảy theo 5 nấc.
 * [onChange] gọi liên tục khi kéo (để xem trước đổi ngay), [onFinished] gọi khi thả tay (để cập nhật widget thật).
 */
@Composable
internal fun WidgetGlassLevelRow(
    visible: Boolean,
    level: Int,
    accent: Color,
    palette: AdaptivePalette,
    onChange: (Int) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
        exit = shrinkVertically(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(160))
    ) {
        val density = LocalDensity.current
        val currentOnChange by rememberUpdatedState(onChange)
        val currentOnFinished by rememberUpdatedState(onFinished)
        val maxLevel = WidgetGlass.LEVEL_MAX - WidgetGlass.LEVEL_MIN
        val clamped = level.coerceIn(WidgetGlass.LEVEL_MIN, WidgetGlass.LEVEL_MAX)

        val glassFill = remember(palette.isDark, palette.isMono, accent) {
            if (palette.isMono) {
                SolidColor(Color.Black)
            } else if (palette.isDark) {
                Brush.linearGradient(
                    listOf(
                        Color(0xFF283244).copy(alpha = 0.72f),
                        Color(0xFF171C26).copy(alpha = 0.62f),
                        accent.copy(alpha = 0.18f),
                        Color(0xFF11151D).copy(alpha = 0.75f)
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.92f),
                        accent.copy(alpha = 0.14f),
                        Color(0xFFEFF4FA).copy(alpha = 0.82f)
                    )
                )
            }
        }
        val glassBorder = remember(palette.isDark, palette.isMono, accent) {
            if (palette.isMono) SolidColor(Color.White) else Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.95f),
                    accent.copy(alpha = 0.48f),
                    Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.65f)
                )
            )
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(glassFill)
                .border(1.2.dp, glassBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Độ trong của nền", fontSize = 12.5.sp, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.18f),
                        modifier = Modifier.border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            WidgetGlass.label(clamped),
                            fontSize = 11.5.sp, color = accent, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val thumbSize = 20.dp
                val trackHeight = 6.dp

                // Vị trí chạm -> nấc gần nhất
                fun levelAt(x: Float, widthPx: Float): Int {
                    val thumbPx = with(density) { thumbSize.toPx() }
                    val usable = (widthPx - thumbPx).coerceAtLeast(1f)
                    val ratio = ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
                    return WidgetGlass.LEVEL_MIN + (ratio * maxLevel).roundToInt()
                }

                BoxWithConstraints(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                currentOnChange(levelAt(offset.x, size.width.toFloat()))
                                currentOnFinished()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { currentOnFinished() },
                                onDragCancel = { currentOnFinished() }
                            ) { change, _ ->
                                change.consume()
                                currentOnChange(levelAt(change.position.x, size.width.toFloat()))
                            }
                        }
                ) {
                    val maxWidthPx = with(density) { maxWidth.toPx() }
                    val thumbPx = with(density) { thumbSize.toPx() }
                    val usableWidthPx = (maxWidthPx - thumbPx).coerceAtLeast(1f)
                    val fraction = (clamped - WidgetGlass.LEVEL_MIN).toFloat() / maxLevel
                    val thumbOffsetPx = (fraction * usableWidthPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(trackHeight)
                            .clip(CircleShape)
                            .background(if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f))
                    )
                    Box(
                        modifier = Modifier
                            .width(with(density) { (thumbOffsetPx + thumbPx / 2f).toDp() })
                            .height(trackHeight)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.72f), accent)))
                    )
                    // Chấm nhỏ đánh dấu từng nấc (nấc đã qua thì chìm vào phần màu)
                    for (i in 0..maxLevel) {
                        val cx = ((i.toFloat() / maxLevel) * usableWidthPx + thumbPx / 2f).roundToInt()
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(cx - 2.dp.roundToPx(), 0) }
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i <= clamped - WidgetGlass.LEVEL_MIN) Color.White.copy(alpha = 0.55f)
                                    else (if (palette.isDark) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.25f))
                                )
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(thumbOffsetPx, 0) }
                            .size(thumbSize)
                            .shadow(elevation = 4.dp, shape = CircleShape)
                            .clip(CircleShape)
                            .background(accent)
                            .border(2.2.dp, Color.White, CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.90f))
                        )
                    }
                }
            }
        }
    }
}

/** Bề ngang khung xem trước (dp) cho kiểu hẹp 2x1; null = full bề ngang như các kiểu khác. */
internal fun WidgetStyle.previewWidthDp(compact: Boolean = false): Int? = when (this) {
    WidgetStyle.CLOCK_2X1, WidgetStyle.LOCATION_2X1, WidgetStyle.DATE_2X1, WidgetStyle.EVENT2 -> 164
    WidgetStyle.QR_CODE -> if (compact) 164 else null // bản 2x2 của Mã QR
    else -> null
}

/**
 * Xem trước kiểu cố định bằng CHÍNH RemoteViews của widget thật (không vẽ lại bằng Compose).
 * Chặn chạm để bấm vào bản xem trước không mở app đồng hồ / làm mới thời tiết.
 *
 * Nếu dựng layout bị lỗi (inflate/bind), KHÔNG làm văng app mà hiện nội dung lỗi ngay trong khung
 * xem trước để chụp màn hình gửi lại cho dễ tìm nguyên nhân.
 */
@Composable
fun WidgetStyleRemotePreview(
    style: WidgetStyle,
    modifier: Modifier = Modifier,
    /** true = widget không có nền: vẽ thêm một "hình nền giả" phía sau để thấy được độ trong suốt. */
    transparent: Boolean = false,
    /**
     * true = vẽ "hình nền giả" tối phía sau. Mặc định chỉ vẽ khi [transparent]. Giao diện app tối thì truyền false
     * để thấy luôn nền khung xem trước; giao diện sáng thì để true để chữ sáng của widget vẫn đọc được.
     */
    backdrop: Boolean = transparent,
    /** true = widget đang dùng chữ tối: nền giả đổi sang tông sáng để thấy được chữ tối. Chỉ phục vụ xem trước. */
    darkText: Boolean = false,
    /** Chỉ để bản xem trước vẽ lại khi bật / tắt 12h (renderer tự đọc giá trị từ WidgetBgPrefs). */
    twelveHour: Boolean = false,
    /** true = bản 2x2 của Mã QR (chỉ chip Mã QR, khung vuông 2 ô). Các kiểu khác bỏ qua. */
    compact: Boolean = false,
    /** Mức độ trong của nền kính (chỉ để bản xem trước vẽ lại khi kéo thanh; renderer tự đọc giá trị từ WidgetBgPrefs). */
    glassLevel: Int = WidgetGlass.LEVEL_DEFAULT
) {
    val renderer = style.renderer
    val isQrCompact = compact && style == WidgetStyle.QR_CODE
    var error by remember(style) { mutableStateOf<String?>(null) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Kiểu 2x1: xem trước đúng bề ngang 2 ô (căn giữa), không kéo giãn ra full khung
            .then(
                style.previewWidthDp(isQrCompact)?.let { Modifier.wrapContentWidth(Alignment.CenterHorizontally).width(it.dp) }
                    ?: Modifier
            )
            .height(if (isQrCompact) 164.dp else style.previewHeightDp.dp)
            .clip(RoundedCornerShape(28.dp))
            .then(
                if (backdrop) Modifier.background(
                    Brush.verticalGradient(
                        if (darkText) listOf(Color(0xFFEAF0F8), Color(0xFFBFCADB))
                        else listOf(Color(0xFF3F4F6B), Color(0xFF161C2B))
                    )
                ) else Modifier
            )
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                object : FrameLayout(ctx) {
                    override fun onInterceptTouchEvent(ev: MotionEvent?) = true
                }
            },
            update = { frame ->
                frame.tag = listOf(transparent, darkText, twelveHour, isQrCompact, glassLevel) // chỉ để khối này "thấy" giá trị mới => vẽ lại khi đổi Nền / Trong suốt
                frame.removeAllViews()
                try {
                    val rv = if (isQrCompact) QrCodeRenderer.buildCompact(frame.context) else renderer.build(frame.context)
                    frame.addView(rv.apply(frame.context, frame))
                    error = null
                } catch (t: Throwable) {
                    error = describeError(t)
                }
            }
        )
        error?.let { msg ->
            Text(
                text = msg,
                fontSize = 10.sp,
                color = Color(0xFFFF8A80),
                maxLines = 14,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6101319))
                    .padding(10.dp)
            )
        }
    }
}

/** Gom chuỗi nguyên nhân (cause) của lỗi thành vài dòng ngắn: tên lỗi, thông điệp, dòng code đầu tiên của app. */
private fun describeError(t: Throwable): String {
    val sb = StringBuilder()
    var cur: Throwable? = t
    var depth = 0
    while (cur != null && depth < 5) {
        sb.append(cur.javaClass.simpleName).append(": ").append(cur.message ?: "(không có thông điệp)").append('\n')
        val mine = cur.stackTrace.firstOrNull { it.className.startsWith("com.mrwind") }
        if (mine != null) sb.append("  tại ").append(mine.fileName).append(':').append(mine.lineNumber).append('\n')
        cur = cur.cause
        depth++
    }
    return sb.toString().trim()
}
