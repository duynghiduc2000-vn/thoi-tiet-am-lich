package com.mrwind.vn

import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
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
 * Xem trước kiểu cố định bằng CHÍNH RemoteViews của widget thật (không vẽ lại bằng Compose).
 * Chặn chạm để bấm vào bản xem trước không mở app đồng hồ / làm mới thời tiết.
 */
@Composable
fun WidgetStyleRemotePreview(style: WidgetStyle, modifier: Modifier = Modifier) {
    val renderer = style.renderer ?: return
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(style.previewHeightDp.dp)
            .clip(RoundedCornerShape(28.dp)),
        factory = { ctx ->
            object : FrameLayout(ctx) {
                override fun onInterceptTouchEvent(ev: MotionEvent?) = true
            }
        },
        update = { frame ->
            frame.removeAllViews()
            frame.addView(renderer.build(frame.context).apply(frame.context, frame))
        }
    )
}
