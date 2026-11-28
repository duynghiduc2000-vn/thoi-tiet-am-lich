package com.mrwind.vn

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/*
 * ============== CÁCH GẮN VÀO MÀN HÌNH LỊCH (MainActivity) ==============
 *
 * var showAddEvent by remember { mutableStateOf(false) }
 * var eventRefresh by remember { mutableStateOf(0) }
 *
 * // 1) Cạnh nút "Hôm nay":
 * Row(verticalAlignment = Alignment.CenterVertically) {
 *     // ... nút Hôm nay cũ ...
 *     Spacer(Modifier.width(8.dp))
 *     AddEventButton { showAddEvent = true }
 * }
 *
 * // 2) Popup thêm sự kiện:
 * if (showAddEvent) {
 *     ManualEventDialog(
 *         initialDateMillis = <millis ngày đang chọn trên lịch, hoặc System.currentTimeMillis()>,
 *         onDismiss = { showAddEvent = false },
 *         onSaved = { showAddEvent = false; eventRefresh++ }
 *     )
 * }
 *
 * // 3) Mục "sự kiện trong tháng" (year, month = 1..12 của tháng đang xem):
 * val manual = remember(year, month, eventRefresh) {
 *     ManualEventHelper.eventsInMonth(context, year, month)
 * }
 * ManualEventsList(manual) { eventRefresh++ }
 *
 * // 4) Chấm tím trên lưới lịch:
 * val eventDays = remember(year, month, eventRefresh) {
 *     ManualEventHelper.daysWithEvents(context, year, month)
 * }
 * // ... if (day in eventDays) vẽ chấm tím "Giờ / Sự kiện"
 *
 * // 5) Trong onCreate / onResume:
 * ManualEventHelper.ensureChannel(this)
 * ManualEventHelper.rescheduleAll(this)
 * ========================================================================
 */

private val EvBg = Color(0xFF1C2029)
private val EvField = Color(0xFF2B303C)
private val EvAccent = Color(0xFFA8D878)
private val EvText = Color(0xFFF2F2F2)
private val EvSub = Color(0xFF9AA0AE)
private val EvDanger = Color(0xFFFF6B6B)
private val EvPurple = Color(0xFFB36BFF)

private val VN: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

@Composable
private fun EventTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = EvAccent,
            onPrimary = Color(0xFF14210A),
            surface = EvBg,
            onSurface = EvText,
            background = EvBg,
            onBackground = EvText,
            surfaceVariant = EvField,
            onSurfaceVariant = EvSub,
            outline = Color(0xFF454B5A),
            outlineVariant = Color(0xFF454B5A)
        ),
        content = content
    )
}

// ------------------------------------------------------------------ date utils

private fun calOf(ms: Long): Calendar = Calendar.getInstance(VN).apply { timeInMillis = ms }

private fun withDate(ms: Long, y: Int, m: Int, d: Int): Long =
    calOf(ms).apply { set(y, m, d) }.timeInMillis

private fun withTime(ms: Long, h: Int, min: Int): Long = calOf(ms).apply {
    set(Calendar.HOUR_OF_DAY, h)
    set(Calendar.MINUTE, min)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun startOfDay(ms: Long): Long = calOf(ms).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun endOfDay(ms: Long): Long = calOf(ms).apply {
    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
}.timeInMillis

private fun fmtDate(ms: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { timeZone = VN }.format(Date(ms))

private fun fmtTime(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = VN }.format(Date(ms))

private fun defaultStart(initial: Long): Long {
    val now = Calendar.getInstance(VN)
    val c = calOf(initial)
    val sameDay = c.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    if (sameDay) {
        c.timeInMillis = now.timeInMillis
        c.add(Calendar.HOUR_OF_DAY, 1)
    } else {
        c.set(Calendar.HOUR_OF_DAY, 8)
    }
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

private fun pickDate(ctx: Context, ms: Long, onPicked: (Int, Int, Int) -> Unit) {
    val c = calOf(ms)
    DatePickerDialog(
        ctx,
        { _, y, m, d -> onPicked(y, m, d) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun pickTime(ctx: Context, ms: Long, onPicked: (Int, Int) -> Unit) {
    val c = calOf(ms)
    TimePickerDialog(
        ctx,
        { _, h, m -> onPicked(h, m) },
        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true
    ).show()
}

// ----------------------------------------------------------------- add button

/** Nút dấu cộng – đặt cạnh nút "Hôm nay". */
@Composable
fun AddEventButton(
    modifier: Modifier = Modifier,
    size: Int = 44,
    accent: Color = EvAccent,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Add, contentDescription = "Thêm sự kiện", tint = accent)
    }
}

// --------------------------------------------------------------------- dialog

@Composable
fun ManualEventDialog(
    initialDateMillis: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val ctx = LocalContext.current
    val initialStart = remember { defaultStart(initialDateMillis) }

    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var allDay by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialStart + 3_600_000L) }
    var reminder by remember { mutableStateOf(ManualEventHelper.DEFAULT_REMINDER_MINUTES) }
    var repeat by remember { mutableStateOf(EventRepeat.NEVER) }

    var showReminderPicker by remember { mutableStateOf(false) }
    var showCustomReminder by remember { mutableStateOf(false) }
    var showRepeatPicker by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    // Đổi giờ bắt đầu -> dời giờ kết thúc theo, giữ nguyên độ dài sự kiện.
    fun shiftStart(newStart: Long) {
        var dur = (end - start).coerceAtLeast(0L)
        if (dur == 0L && !allDay) dur = 3_600_000L
        start = newStart
        end = newStart + dur
    }

    fun tryEnd(newEnd: Long) {
        val ok = if (allDay) startOfDay(newEnd) >= startOfDay(start) else newEnd > start
        if (ok) end = newEnd else toast("Thời gian kết thúc phải sau thời gian bắt đầu")
    }

    fun save() {
        if (title.isBlank()) {
            toast("Hãy nhập tiêu đề sự kiện"); return
        }
        val s = if (allDay) startOfDay(start) else start
        val e = if (allDay) endOfDay(maxOf(end, start)) else end
        if (!allDay && e <= s) {
            toast("Thời gian kết thúc phải sau thời gian bắt đầu"); return
        }
        if (repeat == EventRepeat.NEVER && e < System.currentTimeMillis()) {
            toast("Sự kiện không lặp lại phải kết thúc trong tương lai (qua sự kiện sẽ tự xóa)"); return
        }
        ManualEventHelper.add(
            ctx,
            ManualEvent(
                id = ManualEventHelper.newId(),
                title = title.trim(),
                description = desc.trim(),
                allDay = allDay,
                startMillis = s,
                endMillis = e,
                reminderMinutes = reminder,
                repeat = repeat
            )
        )
        onSaved()
    }

    EventTheme {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(28.dp),
                color = EvBg
            ) {
                Column(Modifier.padding(16.dp)) {
                    // Thanh tiêu đề: X – Thêm sự kiện – ✓
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Đóng", tint = EvText)
                        }
                        Text(
                            "Thêm sự kiện",
                            modifier = Modifier.weight(1f),
                            color = EvText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        IconButton(onClick = { save() }) {
                            Icon(Icons.Default.Check, contentDescription = "Lưu", tint = EvAccent)
                        }
                    }

                    Column(
                        Modifier
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1) Tên sự kiện
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Nhập tiêu đề sự kiện") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp)
                        )

                        // 2) Thời gian
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(EvField)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cả ngày", color = EvText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                Switch(checked = allDay, onCheckedChange = { allDay = it })
                            }
                            DateTimeRow(
                                label = "Bắt đầu",
                                millis = start,
                                showTime = !allDay,
                                onDate = { pickDate(ctx, start) { y, m, d -> shiftStart(withDate(start, y, m, d)) } },
                                onTime = { pickTime(ctx, start) { h, mi -> shiftStart(withTime(start, h, mi)) } }
                            )
                            DateTimeRow(
                                label = "Kết thúc",
                                millis = end,
                                showTime = !allDay,
                                onDate = { pickDate(ctx, end) { y, m, d -> tryEnd(withDate(end, y, m, d)) } },
                                onTime = { pickTime(ctx, end) { h, mi -> tryEnd(withTime(end, h, mi)) } }
                            )
                        }

                        // 3) Nội dung sự kiện
                        OutlinedTextField(
                            value = desc,
                            onValueChange = { desc = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Nội dung sự kiện") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(18.dp)
                        )

                        // 4) Nhắc nhở
                        SelectRow("Nhắc nhở", ManualEventHelper.reminderLabel(reminder)) {
                            showReminderPicker = true
                        }

                        // 5) Lặp lại
                        SelectRow("Lặp lại", repeat.label) { showRepeatPicker = true }
                        if (repeat == EventRepeat.NEVER) {
                            Text(
                                "Sự kiện không lặp lại sẽ tự xóa sau khi kết thúc.",
                                color = EvSub,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        Spacer(Modifier.size(4.dp))
                    }
                }
            }
        }

        if (showReminderPicker) {
            val presets = ManualEventHelper.REMINDER_PRESETS
            val isCustom = reminder !in presets
            OptionPickerDialog(
                title = "Nhắc nhở",
                options = presets.map { it to (it == reminder) }
                    .map { ManualEventHelper.reminderLabel(it.first) to it.second } +
                    ("Tùy chọn…" to isCustom),
                onPick = { i ->
                    showReminderPicker = false
                    if (i < presets.size) reminder = presets[i] else showCustomReminder = true
                },
                onDismiss = { showReminderPicker = false }
            )
        }

        if (showCustomReminder) {
            CustomReminderDialog(
                onDismiss = { showCustomReminder = false },
                onConfirm = { minutes ->
                    reminder = minutes
                    showCustomReminder = false
                }
            )
        }

        if (showRepeatPicker) {
            val all = EventRepeat.values().toList()
            OptionPickerDialog(
                title = "Lặp lại",
                options = all.map { it.label to (it == repeat) },
                onPick = { i ->
                    repeat = all[i]
                    showRepeatPicker = false
                },
                onDismiss = { showRepeatPicker = false }
            )
        }
    }
}

@Composable
private fun DateTimeRow(
    label: String,
    millis: Long,
    showTime: Boolean,
    onDate: () -> Unit,
    onTime: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = EvText, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Pill(fmtDate(millis), onDate)
        if (showTime) {
            Spacer(Modifier.size(8.dp))
            Pill(fmtTime(millis), onTime)
        }
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF3A404E))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = EvText, fontSize = 15.sp)
    }
}

@Composable
private fun SelectRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(EvField)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = EvText, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = EvSub, fontSize = 14.sp)
        Text("  ›", color = EvSub, fontSize = 18.sp)
    }
}

@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EvBg,
        title = { Text(title, color = EvText) },
        text = {
            Column {
                options.forEachIndexed { i, (label, selected) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(i) }
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            color = if (selected) EvAccent else EvText,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = EvAccent)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng", color = EvAccent) } }
    )
}

@Composable
private fun CustomReminderDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(0) } // 0 = phút, 1 = giờ, 2 = ngày
    val units = listOf("phút" to 1, "giờ" to 60, "ngày" to 1440)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EvBg,
        title = { Text("Nhắc trước sự kiện", color = EvText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(4) },
                    singleLine = true,
                    placeholder = { Text("Nhập số") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    units.forEachIndexed { i, (name, _) ->
                        val sel = i == unit
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) EvAccent else Color(0xFF3A404E))
                                .clickable { unit = i }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                name,
                                color = if (sel) Color(0xFF14210A) else EvText,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = text.toIntOrNull()
                val minutes = if (n == null) 0 else n * units[unit].second
                if (minutes in 1..43_200) {
                    onConfirm(minutes)
                } else {
                    Toast.makeText(ctx, "Nhập từ 1 phút đến tối đa 30 ngày", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Xong", color = EvAccent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = EvSub) } }
    )
}

// ------------------------------------------------------------------- list UI

/** Một dòng sự kiện thủ công (có nút xóa) – dùng trong mục sự kiện của tháng. */
@Composable
fun ManualEventRow(occ: EventOccurrence, onDelete: () -> Unit) {
    val e = occ.event
    EventTheme {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(EvField)
                .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(EvPurple)
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    e.title.ifBlank { "Sự kiện" },
                    color = EvText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    ManualEventHelper.describeWhen(occ.startMillis, occ.endMillis, e.allDay),
                    color = EvSub,
                    fontSize = 13.sp
                )
                if (e.description.isNotBlank()) {
                    Text(e.description, color = EvSub, fontSize = 13.sp, maxLines = 2)
                }
                Text(
                    "Nhắc: ${ManualEventHelper.reminderLabel(e.reminderMinutes)} • Lặp: ${e.repeat.label}",
                    color = EvSub.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Xóa sự kiện", tint = EvDanger)
            }
        }
    }
}

/** Danh sách sự kiện thủ công của tháng, kèm hộp thoại xác nhận xóa. */
@Composable
fun ManualEventsList(occurrences: List<EventOccurrence>, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<ManualEvent?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        occurrences.forEach { occ ->
            key(occ.event.id, occ.startMillis) {
                ManualEventRow(occ) { pending = occ.event }
            }
        }
    }

    pending?.let { ev ->
        EventTheme {
            AlertDialog(
                onDismissRequest = { pending = null },
                containerColor = EvBg,
                title = { Text("Xóa sự kiện?", color = EvText) },
                text = {
                    Text(
                        if (ev.repeat == EventRepeat.NEVER) "“${ev.title}” sẽ bị xóa."
                        else "“${ev.title}” là sự kiện lặp lại, tất cả các lần lặp sẽ bị xóa.",
                        color = EvSub
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ManualEventHelper.delete(ctx, ev.id)
                        pending = null
                        onChanged()
                    }) { Text("Xóa", color = EvDanger) }
                },
                dismissButton = {
                    TextButton(onClick = { pending = null }) { Text("Hủy", color = EvSub) }
                }
            )
        }
    }
}
