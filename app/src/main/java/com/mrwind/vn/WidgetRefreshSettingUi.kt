package com.mrwind.vn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Dòng cài đặt "Widget tự động cập nhật sau": 3 nút 30 phút / 1 giờ / 2 giờ (mặc định 1 giờ).
 * Nút dùng chung GlassPillButton như các nút khác (đã xử lý Amoled qua palette). Chọn nút nào là lưu + hẹn lại ngay.
 * Chỉ áp dụng cho widget thường, xem WidgetRefresh.
 */
@Composable
internal fun WidgetRefreshSetting(accent: Color, palette: AdaptivePalette) {
    val context = LocalContext.current
    var minutes by remember { mutableIntStateOf(WidgetRefresh.getMinutes(context)) }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            "Widget tự động cập nhật sau",
            fontSize = 13.5.sp,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(
                WidgetRefresh.MIN_30 to "30 phút",
                WidgetRefresh.MIN_60 to "1 giờ",
                WidgetRefresh.MIN_120 to "2 giờ"
            ).forEach { (value, label) ->
                val selected = minutes == value
                GlassPillButton(
                    onClick = {
                        minutes = value
                        WidgetRefresh.setMinutes(context, value)
                    },
                    accentColor = accent,
                    palette = palette,
                    style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Áp dụng cho hầu hết widget. Cửa sổ, Ô vòm, Neon, Tranh, Chim lạc và Sun 1x2 có hiệu ứng theo giờ nên luôn tự cập nhật mỗi 30 phút. Chu kỳ ngắn tốn pin hơn một chút; hệ thống có thể trễ vài phút khi máy ở chế độ tiết kiệm pin.",
            fontSize = 11.5.sp,
            color = palette.textSecondary
        )
    }
}
