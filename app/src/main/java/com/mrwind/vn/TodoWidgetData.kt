package com.mrwind.vn

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.TimeZone

/** Kiểu widget có nút "Việc cần làm" dưới khung xem trước (chip sự kiện <-> chip việc cần làm). */
internal fun WidgetStyle.supportsTodoMode(): Boolean =
    this == WidgetStyle.VIETNAM2 || this == WidgetStyle.VIETNAM3 || this == WidgetStyle.EVENT || this == WidgetStyle.EVENT2

/**
 * Kiểu có nút "Dự báo" dưới khung xem trước (Thời tiết 1x2: mặc định <-> 4 mốc giờ dự báo).
 * Dùng chung cờ WidgetBgPrefs.isTodoMode / setTodoMode với nút "Việc cần làm" (mỗi kiểu một khóa riêng), nhưng KHÔNG
 * thuộc supportsTodoMode() nên TodoWidgetData.refreshWidgets không vẽ lại kiểu này mỗi khi danh sách việc đổi.
 */
internal fun WidgetStyle.supportsForecastMode(): Boolean = this == WidgetStyle.WEATHER_1X2

/** Tên nút chế độ dưới khung xem trước: "Dự báo" cho kiểu thời tiết, còn lại là "Việc cần làm". */
internal fun WidgetStyle.modeChipLabel(): String = if (supportsForecastMode()) "Dự báo" else "Việc cần làm"

/**
 * Việc cần làm trong ngày cho widget.
 * Danh sách = việc CHƯA xong, CHƯA tới giờ (giờ:phút > bây giờ), chưa bị bỏ qua, xếp theo giờ, lấy 3 việc đầu.
 * Xong việc hoặc qua giờ việc nào thì việc đó rơi khỏi danh sách => hai việc dưới tự được đẩy lên, việc kế tiếp vào chỗ trống.
 */
object TodoWidgetData {
    private val VN: TimeZone get() = AppTz.local()

    fun next(context: Context, limit: Int = 3): List<TodoTaskItem> {
        val now = trueCalendar(VN)
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return TodoHelper.peekTodayTasks(context)
            .filter { !it.isDone && !it.triggeredToday && it.hour * 60 + it.minute > nowMin }
            .sortedBy { it.hour * 60 + it.minute }
            .take(limit)
    }

    /**
     * Vẽ lại các widget đang ở chế độ Việc cần làm. Gọi mỗi khi danh sách việc đổi (thêm / sửa / xong / bỏ qua / tới giờ / nửa đêm).
     * Nhẹ: không có widget nào dùng chế độ này thì không làm gì.
     */
    fun refreshWidgets(context: Context) {
        try {
            val app = context.applicationContext
            val mgr = AppWidgetManager.getInstance(app)
            for (style in WidgetStyle.values()) {
                if (!style.supportsTodoMode() || !WidgetBgPrefs.isTodoMode(app, style)) continue
                val ids = mgr.getAppWidgetIds(ComponentName(app, style.providerClass))
                if (ids.isEmpty()) continue
                WidgetLock.update(app, mgr, style.providerClass, ids) { style.renderer.build(app) }
            }
        } catch (_: Throwable) {
        }
    }
}

/**
 * Nút "Việc cần làm" dưới khung xem trước: bật = chip dưới widget hiện 3 việc gần nhất trong ngày,
 * tắt = chip sự kiện như cũ. Cùng phong cách các nút Nền / Trong suốt.
 */
@Composable
internal fun WidgetTodoModeChip(
    active: Boolean,
    accent: Color,
    palette: AdaptivePalette,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Chữ trên nút chính ("Việc cần làm"; kiểu thời tiết dùng "Dự báo", xem WidgetStyle.modeChipLabel). */
    label: String = "Việc cần làm",
    /** Nút phụ cạnh "Việc cần làm" (Việt Nam 3: "B.đồ mưa"). null = không có. */
    extraLabel: String? = null,
    extraActive: Boolean = false,
    onExtraChange: (Boolean) -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassPillButton(
            onClick = { onChange(!active) },
            accentColor = accent,
            palette = palette,
            style = if (active) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
            cornerRadius = 50.dp,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp),
            labelTextStyle = false
        ) {
            Text(
                label,
                fontSize = 12.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) accent else palette.textPrimary
            )
        }
        if (extraLabel != null) {
            GlassPillButton(
                onClick = { onExtraChange(!extraActive) },
                accentColor = accent,
                palette = palette,
                style = if (extraActive) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp),
                labelTextStyle = false
            ) {
                Text(
                    extraLabel,
                    fontSize = 12.5.sp,
                    fontWeight = if (extraActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (extraActive) accent else palette.textPrimary
                )
            }
        }
    }
}
