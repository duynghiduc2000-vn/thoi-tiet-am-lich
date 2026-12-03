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

/**
 * Hàng chọn kiểu widget: Mr.Wind | Âm lịch | Tối giản | ...
 * Tự dài ra khi thêm kiểu mới vào enum WidgetStyle.
 * Cả ba ô đều phủ liquid glass (GlassPillButton, cùng phong cách các nút khác):
 * ô đang chọn = kính pha màu nhấn + viền nhấn (SOFT), ô còn lại = kính trong (GLASS).
 */
@Composable
internal fun WidgetStyleChips(
    selected: WidgetStyle,
    accent: Color,
    palette: AdaptivePalette,
    onSelect: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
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
 * Tên nút "có nền" của từng kiểu widget. null = kiểu đó không có lựa chọn nền
 * (Mr.Wind đã có tùy chỉnh nền riêng). Thêm kiểu mới có lựa chọn nền = thêm một dòng ở đây.
 */
internal fun WidgetStyle.backgroundOptionLabel(): String? = when (this) {
    WidgetStyle.MINIMAL -> "Nền"
    WidgetStyle.MINIMAL2 -> "Nền"
    WidgetStyle.CLASSIC -> "Nền"
    WidgetStyle.LUNAR_HERO -> "Liquid Glass"
    WidgetStyle.CLOCK -> "Nền"
    WidgetStyle.CLOCK2 -> "Nền"
    WidgetStyle.CALENDAR -> "Nền"
    WidgetStyle.CALENDAR2 -> "Nền"
    WidgetStyle.AURORA -> "Nền"
    WidgetStyle.LUNAR_BG -> "Nền"
    WidgetStyle.BENTO -> "Nền"
    else -> null
}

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
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(false to solidLabel, true to "Trong suốt").forEach { (value, label) ->
            val isSel = transparent == value
            GlassPillButton(
                onClick = { onChange(value) },
                accentColor = accent,
                palette = palette,
                style = if (isSel) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp),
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
    }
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
    transparent: Boolean = false
) {
    val renderer = style.renderer ?: return
    var error by remember(style) { mutableStateOf<String?>(null) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(style.previewHeightDp.dp)
            .clip(RoundedCornerShape(28.dp))
            .then(
                if (transparent) Modifier.background(
                    Brush.verticalGradient(listOf(Color(0xFF3F4F6B), Color(0xFF161C2B)))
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
                frame.tag = transparent // chỉ để khối này "thấy" giá trị mới => vẽ lại khi đổi Nền / Trong suốt
                frame.removeAllViews()
                try {
                    frame.addView(renderer.build(frame.context).apply(frame.context, frame))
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
