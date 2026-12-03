package com.mrwind.vn

import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
 * Hàng chọn kiểu widget: Kính | Sáng | Số lớn | ...
 * Tự dài ra khi thêm kiểu mới vào enum WidgetStyle.
 */
@Composable
fun WidgetStyleChips(
    selected: WidgetStyle,
    accent: Color,
    textColor: Color,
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
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSel) accent.copy(alpha = 0.22f) else Color.Transparent)
                    .border(1.dp, if (isSel) accent else textColor.copy(alpha = 0.25f), shape)
                    .clickable { onSelect(style) }
            ) {
                Text(
                    style.title,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSel) accent else textColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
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
