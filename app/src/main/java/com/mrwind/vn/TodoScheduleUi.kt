package com.mrwind.vn

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Thứ trong tuần hiển thị Thứ 2 ... Chủ nhật, giá trị theo Calendar.DAY_OF_WEEK (CN = 1)
private val WEEK_DAY_CHIPS = listOf(2 to "T2", 3 to "T3", 4 to "T4", 5 to "T5", 6 to "T6", 7 to "T7", 1 to "CN")

private fun fmtDateKey(key: String): String =
    if (key.length >= 10) "${key.substring(8, 10)}/${key.substring(5, 7)}/${key.substring(0, 4)}" else key

private fun weekDaysText(days: Collection<Int>): String =
    WEEK_DAY_CHIPS.filter { it.first in days }.joinToString(", ") { it.second }

/** Dòng tóm tắt dưới nút "Lặp lại / chọn ngày", ví dụ "Ngày mai · lặp hằng tuần: T2, T5". */
internal fun todoScheduleSummary(startKey: String, repeat: String, weekDays: Set<Int>): String {
    val dayText = when (startKey) {
        TodoHelper.todayKey() -> "Hôm nay"
        TodoHelper.dateKeyPlusDays(1) -> "Ngày mai"
        else -> fmtDateKey(startKey)
    }
    val rep = when (repeat) {
        TodoHelper.REPEAT_DAILY -> "lặp hằng ngày"
        TodoHelper.REPEAT_WEEKLY -> {
            val days = weekDays.ifEmpty { setOf(TodoHelper.dayOfWeekOf(startKey)) }
            "lặp hằng tuần: ${weekDaysText(days)}"
        }
        TodoHelper.REPEAT_MONTHLY -> "lặp hằng tháng"
        else -> "không lặp"
    }
    return "$dayText · $rep"
}

/** Dòng phụ cho từng việc trong danh sách "Việc đã lên lịch". */
internal fun todoScheduledItemText(s: TodoScheduledItem): String {
    val from = fmtDateKey(s.startDate)
    return when (s.repeat) {
        TodoHelper.REPEAT_DAILY -> "Hằng ngày · từ $from"
        TodoHelper.REPEAT_WEEKLY -> {
            val days = s.weekDays.ifEmpty { listOf(TodoHelper.dayOfWeekOf(s.startDate)) }
            "Hằng tuần: ${weekDaysText(days)} · từ $from"
        }
        TodoHelper.REPEAT_MONTHLY -> {
            val d = s.startDate.substring(8, 10).trimStart('0')
            "Hằng tháng, ngày $d · từ $from"
        }
        else -> "Ngày $from"
    }
}

/** Nút "Lặp lại / chọn ngày" + dòng tóm tắt (bấm nút để mở / đóng bảng chọn). */
@Composable
internal fun TodoRepeatButtonRow(
    palette: AdaptivePalette,
    accent: Color,
    summary: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        GlassPillButton(
            onClick = onClick,
            accentColor = accent,
            palette = palette,
            style = if (highlighted) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
            cornerRadius = 12.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Lặp lại / chọn ngày", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            summary,
            fontSize = 12.sp,
            color = if (highlighted) accent else palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Bảng chọn: ngày làm (Hôm nay / Ngày mai / Tuần sau / Chọn ngày...), kiểu lặp, và các thứ trong tuần khi lặp hằng tuần.
 * Mọi thay đổi gọi [onChange] ngay; nút Xong chỉ đóng bảng.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodoRepeatPanel(
    palette: AdaptivePalette,
    accent: Color,
    startKey: String,
    repeat: String,
    weekDays: Set<Int>,
    onChange: (startKey: String, repeat: String, weekDays: Set<Int>) -> Unit,
    onClose: () -> Unit
) {
    val todayKey = TodoHelper.todayKey()
    val tomorrowKey = TodoHelper.dateKeyPlusDays(1)
    val nextWeekKey = TodoHelper.dateKeyPlusDays(7)
    val isCustomDate = startKey != todayKey && startKey != tomorrowKey && startKey != nextWeekKey
    var showDateInput by remember { mutableStateOf(isCustomDate) }
    var dayText by remember { mutableStateOf(if (startKey.length >= 10) startKey.substring(8, 10) else "") }
    var monthText by remember { mutableStateOf(if (startKey.length >= 10) startKey.substring(5, 7) else "") }
    var yearText by remember { mutableStateOf(if (startKey.length >= 10) startKey.substring(0, 4) else "") }
    var dateError by remember { mutableStateOf<String?>(null) }

    // Nhập tay ngày/tháng/năm: hợp lệ và không ở quá khứ thì áp dụng ngay
    fun applyTypedDate(d: String, m: String, y: String) {
        val di = d.toIntOrNull()
        val mi = m.toIntOrNull()
        val yi = y.toIntOrNull()
        if (di == null || mi == null || yi == null || y.length != 4) {
            dateError = null
            return
        }
        val cal = java.util.Calendar.getInstance().apply {
            clear()
            isLenient = false
            try {
                set(yi, mi - 1, di)
                timeInMillis
            } catch (_: Exception) {
                dateError = "Ngày không hợp lệ."
                return
            }
        }
        val key = String.format(java.util.Locale.US, "%04d-%02d-%02d",
            cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
        if (key < todayKey) {
            dateError = "Ngày này đã qua, hãy nhập ngày từ hôm nay trở đi."
            return
        }
        dateError = null
        onChange(key, repeat, weekDays)
    }

    @Composable
    fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
        GlassPillButton(
            onClick = onClick,
            accentColor = accent,
            palette = palette,
            modifier = modifier,
            style = if (selected) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
            cornerRadius = 12.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
        }
    }

    GlassInputCard(
        palette = palette,
        accentColor = accent,
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Ngày làm", fontSize = 12.sp, color = palette.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Chip("Hôm nay", startKey == todayKey) {
                    showDateInput = false; dateError = null
                    onChange(todayKey, repeat, weekDays)
                }
                Chip("Ngày mai", startKey == tomorrowKey) {
                    showDateInput = false; dateError = null
                    onChange(tomorrowKey, repeat, weekDays)
                }
                Chip("Tuần sau", startKey == nextWeekKey) {
                    showDateInput = false; dateError = null
                    onChange(nextWeekKey, repeat, weekDays)
                }
                Chip(if (isCustomDate) fmtDateKey(startKey) else "Nhập ngày...", isCustomDate || showDateInput) {
                    if (!showDateInput) {
                        dayText = startKey.substring(8, 10)
                        monthText = startKey.substring(5, 7)
                        yearText = startKey.substring(0, 4)
                    }
                    showDateInput = !showDateInput
                    dateError = null
                }
            }

            if (showDateInput) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ModernTextField(
                        value = dayText,
                        onValueChange = {
                            dayText = it.filter { ch -> ch.isDigit() }.take(2)
                            applyTypedDate(dayText, monthText, yearText)
                        },
                        label = "Ngày",
                        accentColor = accent,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = monthText,
                        onValueChange = {
                            monthText = it.filter { ch -> ch.isDigit() }.take(2)
                            applyTypedDate(dayText, monthText, yearText)
                        },
                        label = "Tháng",
                        accentColor = accent,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = yearText,
                        onValueChange = {
                            yearText = it.filter { ch -> ch.isDigit() }.take(4)
                            applyTypedDate(dayText, monthText, yearText)
                        },
                        label = "Năm",
                        accentColor = accent,
                        palette = palette,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                if (dateError != null) {
                    Text(
                        dateError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Lặp lại", fontSize = 12.sp, color = palette.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Chip("Không", repeat == TodoHelper.REPEAT_NONE) {
                    onChange(startKey, TodoHelper.REPEAT_NONE, weekDays)
                }
                Chip("Hằng ngày", repeat == TodoHelper.REPEAT_DAILY) {
                    onChange(startKey, TodoHelper.REPEAT_DAILY, weekDays)
                }
                Chip("Hằng tuần", repeat == TodoHelper.REPEAT_WEEKLY) {
                    // Chọn hằng tuần mà chưa chọn thứ nào thì mặc định thứ của ngày bắt đầu
                    val days = weekDays.ifEmpty { setOf(TodoHelper.dayOfWeekOf(startKey)) }
                    onChange(startKey, TodoHelper.REPEAT_WEEKLY, days)
                }
                Chip("Hằng tháng", repeat == TodoHelper.REPEAT_MONTHLY) {
                    onChange(startKey, TodoHelper.REPEAT_MONTHLY, weekDays)
                }
            }

            if (repeat == TodoHelper.REPEAT_WEEKLY) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Các thứ trong tuần (chọn nhiều được)", fontSize = 12.sp, color = palette.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WEEK_DAY_CHIPS.forEach { (dow, label) ->
                        val selected = dow in weekDays
                        GlassPillButton(
                            onClick = {
                                val next = if (selected) weekDays - dow else weekDays + dow
                                // Luôn giữ ít nhất 1 thứ
                                if (next.isNotEmpty()) onChange(startKey, repeat, next)
                            },
                            accentColor = accent,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            style = if (selected) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 7.dp)
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GlassPillButton(
                onClick = onClose,
                accentColor = accent,
                palette = palette,
                style = GlassPillStyle.SOLID,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Xong", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Thanh xổ xuống "Việc đã lên lịch": các việc có chọn ngày hoặc lặp lại. */
@Composable
internal fun TodoScheduledList(
    palette: AdaptivePalette,
    accent: Color,
    items: List<TodoScheduledItem>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: (TodoScheduledItem) -> Unit
) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "todoScheduledChevron")
    GlassInputCard(
        palette = palette,
        accentColor = accent,
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    "Việc đã lên lịch",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (expanded) accent.copy(alpha = 0.22f) else palette.subtleBg
                ) {
                    Text(
                        items.size.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded) accent else palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = if (expanded) accent else palette.textSecondary,
                    modifier = Modifier.rotate(angle)
                )
            }
            if (expanded) {
                if (items.isEmpty()) {
                    Text(
                        "Chưa có việc nào được lên lịch. Chọn ngày hoặc lặp lại khi thêm việc để việc hiện ở đây.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                } else {
                    items.sortedWith(compareBy({ it.startDate }, { it.hour }, { it.minute })).forEach { s ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                s.timeFormatted,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    s.title,
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    todoScheduledItemText(s),
                                    fontSize = 11.5.sp,
                                    color = palette.textSecondary
                                )
                            }
                            IconButton(onClick = { onDelete(s) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Xóa việc đã lên lịch",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
