package com.mrwind.vn

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 *         palette = palette, accent = accentCompose,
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
 * ManualEventsList(manual, palette, accent) { eventRefresh++ }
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

/**
 * Pop-up thêm / sửa sự kiện. Thêm mới có 4 chip loại: Sự kiện, Sinh nhật, Kỷ niệm, Hóa đơn.
 * Chip "Hóa đơn" chuyển sang pop-up riêng [BillDialog] (hóa đơn có số tiền, nhắc quá hạn hằng ngày, nút Đã thanh toán...),
 * chọn lại chip khác thì quay về form sự kiện (giữ lại phần tên đã gõ).
 * [onDataChanged]: gọi mỗi khi bấm "Xem ... đã thêm" rồi sửa / xóa / thanh toán (để màn hình chính tải lại dữ liệu).
 */
@Composable
internal fun ManualEventDialog(
    palette: AdaptivePalette,
    accent: Color,
    initialDateMillis: Long = System.currentTimeMillis(),
    /** null = thêm sự kiện mới; khác null = sửa sự kiện này (điền sẵn thông tin cũ, lưu đè lên cùng id). */
    editing: ManualEvent? = null,
    /** Loại mở sẵn khi thêm mới: 0 = Sự kiện, 1 = Sinh nhật, 2 = Kỷ niệm, 3 = Hóa đơn (dùng cho tìm kiếm tính năng). */
    initialKind: Int = 0,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDataChanged: () -> Unit = {}
) {
    var billMode by remember { mutableStateOf(editing == null && initialKind == 3) }
    var carryTitle by remember { mutableStateOf("") }
    var carryKind by remember { mutableStateOf(if (initialKind in 0..2) initialKind else 0) }
    if (billMode && editing == null) {
        BillDialog(
            palette = palette,
            accent = accent,
            initialDateMillis = initialDateMillis,
            initialTitle = carryTitle,
            editing = null,
            onDismiss = onDismiss,
            onSaved = onSaved,
            onDataChanged = onDataChanged,
            onPickKind = { kind, typed ->
                carryTitle = typed
                carryKind = kind
                billMode = false
            }
        )
    } else {
        ManualEventDialogBody(
            palette = palette,
            accent = accent,
            initialDateMillis = initialDateMillis,
            editing = editing,
            initialKind = carryKind,
            initialTitle = carryTitle,
            onPickBill = { typed ->
                carryTitle = typed
                billMode = true
            },
            onDismiss = onDismiss,
            onSaved = onSaved,
            onDataChanged = onDataChanged
        )
    }
}

@Composable
private fun ManualEventDialogBody(
    palette: AdaptivePalette,
    accent: Color,
    initialDateMillis: Long,
    editing: ManualEvent?,
    initialKind: Int,
    initialTitle: String,
    onPickBill: (String) -> Unit,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDataChanged: () -> Unit
) {
    val ctx = LocalContext.current
    val initialStart = remember { editing?.startMillis ?: defaultStart(initialDateMillis) }

    var title by remember { mutableStateOf(editing?.title ?: initialTitle) }
    var desc by remember { mutableStateOf(editing?.description ?: "") }
    var allDay by remember { mutableStateOf(editing?.allDay ?: false) }
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(editing?.endMillis ?: (initialStart + 3_600_000L)) }
    var reminder by remember {
        mutableStateOf(editing?.reminderMinutes ?: ManualEventHelper.DEFAULT_REMINDER_MINUTES)
    }
    var repeat by remember { mutableStateOf(editing?.repeat ?: EventRepeat.NEVER) }

    // Loại: 0 = Sự kiện, 1 = Sinh nhật, 2 = Kỷ niệm (sinh nhật / kỷ niệm mặc định lặp hằng năm nên ẩn dòng "Lặp lại")
    var kindSel by remember {
        mutableStateOf(
            when (editing?.kind) {
                "birthday" -> 1
                "anniversary", "lunar" -> 2
                else -> if (editing == null) initialKind.coerceIn(0, 2) else 0
            }
        )
    }
    // Đang mở danh sách "Xem ... đã thêm" của loại nào (1 = sinh nhật, 2 = kỷ niệm), null = không mở
    var listKind by remember { mutableStateOf<Int?>(null) }
    var lunarMode by remember { mutableStateOf(editing?.kind == "lunar") }
    var leapMonth by remember { mutableStateOf(editing?.srcLeap ?: false) }
    val initCal = remember { calOf(initialDateMillis) }
    var dayText by remember {
        mutableStateOf(
            when (editing?.kind) {
                "birthday", "lunar" -> (editing?.srcDay ?: 1).toString()
                "anniversary" -> calOf(editing?.startMillis ?: initialDateMillis).get(Calendar.DAY_OF_MONTH).toString()
                else -> initCal.get(Calendar.DAY_OF_MONTH).toString()
            }
        )
    }
    var monthText by remember {
        mutableStateOf(
            when (editing?.kind) {
                "birthday", "lunar" -> (editing?.srcMonth ?: 1).toString()
                "anniversary" -> (calOf(editing?.startMillis ?: initialDateMillis).get(Calendar.MONTH) + 1).toString()
                else -> (initCal.get(Calendar.MONTH) + 1).toString()
            }
        )
    }
    var remindDays by remember {
        mutableStateOf(if (editing != null && editing.kind != "event") editing.reminderMinutes / 1440 else 0)
    }
    var remindAt by remember { mutableStateOf(editing?.remindAtMin?.takeIf { it >= 0 } ?: 480) }
    var showDaysPicker by remember { mutableStateOf(false) }
    var showRemindTime by remember { mutableStateOf(false) }

    var showReminderPicker by remember { mutableStateOf(false) }
    var showCustomReminder by remember { mutableStateOf(false) }
    var showRepeatPicker by remember { mutableStateOf(false) }
    // 0 = bắt đầu, 1 = kết thúc (null = không mở)
    var datePick by remember { mutableStateOf<Int?>(null) }
    var timePick by remember { mutableStateOf<Int?>(null) }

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

    fun saveDerived() {
        if (title.isBlank()) {
            toast(if (kindSel == 1) "Hãy nhập tên người sinh nhật" else "Hãy nhập tên kỷ niệm"); return
        }
        val d = dayText.toIntOrNull() ?: 0
        val m = monthText.toIntOrNull() ?: 0
        val maxDay = if (kindSel == 2 && lunarMode) 30 else {
            if (m in 1..12) Calendar.getInstance(VN).apply { clear(); set(2000, m - 1, 1) }
                .getActualMaximum(Calendar.DAY_OF_MONTH) else 31
        }
        if (m !in 1..12 || d !in 1..maxDay) {
            toast("Ngày từ 1–$maxDay và tháng từ 1–12"); return
        }
        val name = title.trim()
        val h = remindAt / 60
        val mi = remindAt % 60
        when {
            kindSel == 1 -> ManualEventHelper.saveBirthday(
                ctx,
                BirthdayItem(editing?.srcId ?: ManualEventHelper.newId(), name, d, m, remindDays, h, mi)
            )
            lunarMode -> ManualEventHelper.saveLunarAnniversary(
                ctx,
                LunarCustomEventItem(editing?.srcId ?: ManualEventHelper.newId(), name, d, m, leapMonth, remindDays, h, mi)
            )
            else -> {
                val s0 = startOfDay(withDate(0L, 2000, m - 1, d))
                val ev = ManualEvent(
                    id = editing?.id ?: ManualEventHelper.newId(),
                    title = name,
                    description = "",
                    allDay = true,
                    startMillis = s0,
                    endMillis = endOfDay(s0),
                    reminderMinutes = remindDays * 1440,
                    repeat = EventRepeat.YEARLY,
                    kind = "anniversary",
                    remindAtMin = remindAt
                )
                if (editing != null) ManualEventHelper.update(ctx, ev) else ManualEventHelper.add(ctx, ev)
            }
        }
        onSaved()
    }

    fun save() {
        if (kindSel != 0) { saveDerived(); return }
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
        val saved = ManualEvent(
            id = editing?.id ?: ManualEventHelper.newId(),
            title = title.trim(),
            description = desc.trim(),
            allDay = allDay,
            startMillis = s,
            endMillis = e,
            reminderMinutes = reminder,
            repeat = repeat
        )
        // Sửa: cập nhật đúng sự kiện cũ (cùng id, hủy & đặt lại báo thức); thêm mới: thêm vào danh sách
        if (editing != null) ManualEventHelper.update(ctx, saved) else ManualEventHelper.add(ctx, saved)
        onSaved()
    }

    LiquidGlassDialog(
        palette = palette,
        onDismissRequest = onDismiss,
        backdropBlur = false,
        shadowElevation = 8.dp,
        moreOpaque = true
    ) {
        Column(Modifier.padding(16.dp)) {
            // Thanh tiêu đề: X – Thêm sự kiện – ✓
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = palette.popupTextPrimary)
                }
                val noun = when (kindSel) { 1 -> "sinh nhật"; 2 -> "kỷ niệm"; else -> "sự kiện" }
                Text(
                    if (editing != null) "Sửa $noun" else "Thêm $noun",
                    modifier = Modifier.weight(1f),
                    color = palette.popupTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = { save() }) {
                    Icon(Icons.Default.Check, contentDescription = "Lưu", tint = accent)
                }
            }

            // Bốn chip chọn loại (chỉ khi thêm mới; khi sửa thì giữ nguyên loại). "Hóa đơn" chuyển sang pop-up hóa đơn.
            if (editing == null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Sự kiện", "Sinh nhật", "Kỷ niệm", "Hóa đơn").forEachIndexed { i, label ->
                        KindChip(label, kindSel == i, palette, accent, compact = true) {
                            if (i == 3) onPickBill(title) else kindSel = i
                        }
                    }
                }
            }

            Column(
                Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1) Tên sự kiện (ô kính dùng chung, các khối trong pop-up lần lượt "bật lên")
                GlassInputField(
                    value = title,
                    onValueChange = { title = it },
                    accentColor = accent,
                    palette = palette,
                    inPopup = true,
                    cornerRadius = 18.dp,
                    singleLine = true,
                    placeholder = {
                        Text(
                            when (kindSel) { 1 -> "Nhập tên"; 2 -> "Nhập tên kỷ niệm"; else -> "Nhập tiêu đề sự kiện" },
                            color = palette.popupTextSecondary
                        )
                    },
                    modifier = Modifier.fillMaxWidth().popInEffect(0)
                )

                if (kindSel != 0) {
                    // ---- Sinh nhật / Kỷ niệm: chỉ ngày, tháng + nhắc nhở (có giờ)
                    if (kindSel == 2 && editing == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KindChip("Dương lịch", !lunarMode, palette, accent) {
                                if (lunarMode) { lunarMode = false; leapMonth = false }
                            }
                            KindChip("Âm lịch", lunarMode, palette, accent) {
                                if (!lunarMode) {
                                    lunarMode = true
                                    // Điền sẵn ngày Âm của ngày đang chọn trên lịch
                                    try {
                                        val l = LunarCalendar.convertSolarToLunar(
                                            initCal.get(Calendar.DAY_OF_MONTH),
                                            initCal.get(Calendar.MONTH) + 1,
                                            initCal.get(Calendar.YEAR)
                                        )
                                        dayText = l.day.toString()
                                        monthText = l.month.toString()
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassInputField(
                            value = dayText,
                            onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                            accentColor = accent,
                            palette = palette,
                            inPopup = true,
                            cornerRadius = 18.dp,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            placeholder = { Text(if (lunarMode) "Ngày (Âm)" else "Ngày (1-31)", color = palette.popupTextSecondary) },
                            modifier = Modifier.weight(1f).popInEffect(70)
                        )
                        GlassInputField(
                            value = monthText,
                            onValueChange = { monthText = it.filter { c -> c.isDigit() }.take(2) },
                            accentColor = accent,
                            palette = palette,
                            inPopup = true,
                            cornerRadius = 18.dp,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            placeholder = { Text(if (lunarMode) "Tháng (Âm)" else "Tháng (1-12)", color = palette.popupTextSecondary) },
                            modifier = Modifier.weight(1f).popInEffect(70)
                        )
                    }
                    if (kindSel == 2 && lunarMode) {
                        GlassInputCard(
                            palette = palette,
                            accentColor = accent,
                            cornerRadius = 18.dp,
                            modifier = Modifier.fillMaxWidth().popInEffect(100)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tháng nhuận", color = palette.popupTextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                Switch(checked = leapMonth, onCheckedChange = { leapMonth = it })
                            }
                        }
                    }
                    SelectRow(
                        "Nhắc nhở", ManualEventHelper.remindDaysLabel(remindDays), palette, accent,
                        Modifier.popInEffect(140)
                    ) { showDaysPicker = true }
                    SelectRow(
                        "Giờ nhắc", ManualEventHelper.timeLabel(remindAt), palette, accent,
                        Modifier.popInEffect(210)
                    ) { showRemindTime = true }
                    Text(
                        if (kindSel == 1) "Sinh nhật tự lặp lại hằng năm."
                        else if (lunarMode) "Kỷ niệm Âm lịch tự lặp lại hằng năm theo ngày Âm."
                        else "Kỷ niệm tự lặp lại hằng năm.",
                        color = palette.popupTextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp).popInEffect(260)
                    )
                    // Xem / sửa nhanh / xóa các mục đã thêm (chỉ khi đang thêm mới)
                    if (editing == null) {
                        GlassPopupButton(
                            if (kindSel == 1) "Xem các sinh nhật đã thêm" else "Xem các kỷ niệm đã thêm",
                            { listKind = kindSel },
                            palette, accent, Modifier.fillMaxWidth().popInEffect(300), filled = false
                        )
                    }
                    Spacer(Modifier.size(4.dp))
                } else {

                // 2) Thời gian
                GlassInputCard(
                    palette = palette,
                    accentColor = accent,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth().popInEffect(70)
                ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cả ngày", color = palette.popupTextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Switch(checked = allDay, onCheckedChange = { allDay = it })
                    }
                    DateTimeRow(
                        label = "Bắt đầu",
                        millis = start,
                        showTime = !allDay,
                        palette = palette,
                        accent = accent,
                        onDate = { datePick = 0 },
                        onTime = { timePick = 0 }
                    )
                    DateTimeRow(
                        label = "Kết thúc",
                        millis = end,
                        showTime = !allDay,
                        palette = palette,
                        accent = accent,
                        onDate = { datePick = 1 },
                        onTime = { timePick = 1 }
                    )
                }
                }

                // 3) Nội dung sự kiện
                GlassInputField(
                    value = desc,
                    onValueChange = { desc = it },
                    accentColor = accent,
                    palette = palette,
                    inPopup = true,
                    cornerRadius = 18.dp,
                    placeholder = { Text("Nội dung sự kiện", color = palette.popupTextSecondary) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().popInEffect(140)
                )

                // 4) Nhắc nhở
                SelectRow(
                    "Nhắc nhở", ManualEventHelper.reminderLabel(reminder), palette, accent,
                    Modifier.popInEffect(210)
                ) {
                    showReminderPicker = true
                }

                // 5) Lặp lại
                SelectRow("Lặp lại", repeat.label, palette, accent, Modifier.popInEffect(280)) {
                    showRepeatPicker = true
                }
                if (repeat == EventRepeat.NEVER) {
                    Text(
                        "Sự kiện không lặp lại sẽ tự xóa sau khi kết thúc.",
                        color = palette.popupTextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp).popInEffect(340)
                    )
                }
                // Xem / sửa nhanh / xóa các sự kiện đã thêm (chỉ khi đang thêm mới)
                if (editing == null) {
                    GlassPopupButton(
                        "Xem các sự kiện đã thêm",
                        { listKind = 0 },
                        palette, accent, Modifier.fillMaxWidth().popInEffect(380), filled = false
                    )
                }
                Spacer(Modifier.size(4.dp))
                }
            }
        }
    }

    listKind?.let { k ->
        AddedItemsDialog(
            kind = k,
            palette = palette,
            accent = accent,
            onDismiss = { listKind = null },
            onChanged = onDataChanged
        )
    }

    // Nhập ngày bằng 3 ô Ngày / Tháng / Năm (giống ô nhập ngày sinh), thay cho lịch chọn ngày
    datePick?.let { which ->
        val c = calOf(if (which == 0) start else end)
        LiquidGlassDialog(palette = palette, onDismissRequest = { datePick = null }) {
            GlassDateInputContent(
                palette = palette,
                accent = accent,
                year = c.get(Calendar.YEAR),
                month = c.get(Calendar.MONTH) + 1,
                day = c.get(Calendar.DAY_OF_MONTH),
                title = if (which == 0) "📅 Ngày bắt đầu" else "📅 Ngày kết thúc",
                onCancel = { datePick = null },
                onConfirm = { y, m, d ->
                    datePick = null
                    if (which == 0) shiftStart(withDate(start, y, m - 1, d))
                    else tryEnd(withDate(end, y, m - 1, d))
                }
            )
        }
    }

    // Chọn giờ (kiểu kính, thay cho TimePickerDialog của hệ thống)
    timePick?.let { which ->
        val c = calOf(if (which == 0) start else end)
        LiquidGlassDialog(palette = palette, onDismissRequest = { timePick = null }) {
            GlassTimePickerContent(
                palette = palette,
                accent = accent,
                hour = c.get(Calendar.HOUR_OF_DAY),
                minute = c.get(Calendar.MINUTE),
                title = if (which == 0) "⏰ Giờ bắt đầu" else "⏰ Giờ kết thúc",
                onCancel = { timePick = null },
                onConfirm = { h, mi ->
                    timePick = null
                    if (which == 0) shiftStart(withTime(start, h, mi))
                    else tryEnd(withTime(end, h, mi))
                }
            )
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
            palette = palette,
            accent = accent,
            onPick = { i ->
                showReminderPicker = false
                if (i < presets.size) reminder = presets[i] else showCustomReminder = true
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    if (showCustomReminder) {
        CustomReminderDialog(
            palette = palette,
            accent = accent,
            onDismiss = { showCustomReminder = false },
            onConfirm = { minutes ->
                reminder = minutes
                showCustomReminder = false
            }
        )
    }

    if (showDaysPicker) {
        val opts = ManualEventHelper.REMIND_DAY_OPTIONS
        OptionPickerDialog(
            title = "Nhắc nhở",
            options = opts.map { ManualEventHelper.remindDaysLabel(it) to (it == remindDays) },
            palette = palette,
            accent = accent,
            onPick = { i ->
                remindDays = opts[i]
                showDaysPicker = false
            },
            onDismiss = { showDaysPicker = false }
        )
    }

    if (showRemindTime) {
        LiquidGlassDialog(palette = palette, onDismissRequest = { showRemindTime = false }) {
            GlassTimePickerContent(
                palette = palette,
                accent = accent,
                hour = remindAt / 60,
                minute = remindAt % 60,
                title = "⏰ Giờ nhắc",
                onCancel = { showRemindTime = false },
                onConfirm = { h, mi ->
                    remindAt = h * 60 + mi
                    showRemindTime = false
                }
            )
        }
    }

    if (showRepeatPicker) {
        val all = EventRepeat.values().toList()
        OptionPickerDialog(
            title = "Lặp lại",
            options = all.map { it.label to (it == repeat) },
            palette = palette,
            accent = accent,
            onPick = { i ->
                repeat = all[i]
                showRepeatPicker = false
            },
            onDismiss = { showRepeatPicker = false }
        )
    }
}

@Composable
private fun DateTimeRow(
    label: String,
    millis: Long,
    showTime: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onDate: () -> Unit,
    onTime: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.popupTextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Pill(fmtDate(millis), palette, accent, onDate)
        if (showTime) {
            Spacer(Modifier.size(8.dp))
            Pill(fmtTime(millis), palette, accent, onTime)
        }
    }
}

/** Chip nhỏ chọn loại (Sự kiện / Sinh nhật / Kỷ niệm, Dương lịch / Âm lịch). */
@Composable
internal fun KindChip(
    text: String,
    selected: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .popPressClickable(onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (selected) 0.28f else 0.08f))
            .border(1.dp, accent.copy(alpha = if (selected) 0.9f else 0.35f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            color = if (selected) accent else palette.popupTextSecondary,
            fontSize = if (compact) 13.sp else 13.5.sp,
            maxLines = 1,
            softWrap = false,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun Pill(text: String, palette: AdaptivePalette, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .popPressClickable(onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = palette.popupTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SelectRow(
    label: String,
    value: String,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassInputCard(
        palette = palette,
        accentColor = accent,
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = palette.popupTextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(value, color = palette.popupTextSecondary, fontSize = 14.sp)
            Text("  ›", color = palette.popupTextSecondary, fontSize = 18.sp)
        }
    }
}

@Composable
internal fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    palette: AdaptivePalette,
    accent: Color,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
            Text(
                title,
                color = palette.popupTextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { i, (label, selected) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { onPick(i) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            color = if (selected) accent else palette.popupTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = accent)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassPopupButton("Đóng", onDismiss, palette, accent, Modifier.fillMaxWidth(), filled = false)
        }
    }
}

@Composable
private fun CustomReminderDialog(
    palette: AdaptivePalette,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(0) } // 0 = phút, 1 = giờ, 2 = ngày
    val units = listOf("phút" to 1, "giờ" to 60, "ngày" to 1440)

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
            Text(
                "Nhắc trước sự kiện",
                color = palette.popupTextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            GlassInputField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(4) },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                cornerRadius = 16.dp,
                singleLine = true,
                placeholder = { Text("Nhập số", color = palette.popupTextSecondary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                units.forEachIndexed { i, (name, _) ->
                    val sel = i == unit
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) accent else palette.popupBoxBg)
                            .clickable { unit = i }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            name,
                            color = if (sel) palette.onAccentText else palette.popupTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupButton("Hủy", onDismiss, palette, accent, Modifier.weight(1f), filled = false)
                GlassPopupButton(
                    "Xong",
                    {
                        val n = text.toIntOrNull()
                        val minutes = if (n == null) 0 else n * units[unit].second
                        if (minutes in 1..43_200) {
                            onConfirm(minutes)
                        } else {
                            Toast.makeText(ctx, "Nhập từ 1 phút đến tối đa 30 ngày", Toast.LENGTH_SHORT).show()
                        }
                    },
                    palette, accent, Modifier.weight(1f)
                )
            }
        }
    }
}

// ------------------------------------------------------------------- list UI

/**
 * Một dòng sự kiện thủ công (có nút xóa) – dùng trong mục sự kiện của tháng.
 * Nền kính giống pop-up ([LiquidGlassPopupSurface]), dạng "viên thuốc" gọn: mỗi dòng chữ chỉ chiếm 1 hàng,
 * dòng nào dài quá thì tự chạy chữ (không xuống dòng, không dấu "...").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ManualEventRow(
    occ: EventOccurrence,
    palette: AdaptivePalette,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val e = occ.event
    EventTheme {
        LiquidGlassPopupSurface(
            palette = palette,
            cornerRadius = 30.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit) // bấm vào dòng sự kiện -> mở pop-up sửa
                    .padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(EvPurple)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    val marquee = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 1200,
                            velocity = 24.dp
                        )
                    Text(
                        ManualEventHelper.displayTitle(e),
                        color = palette.popupTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = marquee
                    )
                    Text(
                        ManualEventHelper.describeWhen(occ.startMillis, occ.endMillis, e.allDay),
                        color = palette.popupTextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = marquee
                    )
                    if (e.description.isNotBlank()) {
                        Text(
                            e.description,
                            color = palette.popupTextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = marquee
                        )
                    }
                    Text(
                        ManualEventHelper.reminderSummary(e),
                        color = palette.popupTextSecondary.copy(alpha = 0.8f),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = marquee
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Xóa sự kiện",
                        tint = EvDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Danh sách sự kiện thủ công của tháng, kèm hộp thoại xác nhận xóa. */
@Composable
internal fun ManualEventsList(
    occurrences: List<EventOccurrence>,
    palette: AdaptivePalette,
    accent: Color,
    onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<ManualEvent?>(null) }
    var editing by remember { mutableStateOf<ManualEvent?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        occurrences.forEach { occ ->
            key(occ.event.id, occ.startMillis) {
                ManualEventRow(
                    occ = occ,
                    palette = palette,
                    onEdit = { editing = occ.event },
                    onDelete = { pending = occ.event }
                )
            }
        }
    }

    // Pop-up sửa sự kiện: dùng chung LiquidGlassDialog với pop-up thêm -> cùng nền kính,
    // Back / bấm ra ngoài chỉ đóng lớp trên cùng (bộ chọn ngày/giờ/nhắc nhở -> pop-up sửa -> mới tới màn hình chính).
    editing?.let { ev ->
        ManualEventDialog(
            palette = palette,
            accent = accent,
            editing = ev,
            onDismiss = { editing = null },
            onSaved = {
                editing = null
                onChanged()
            }
        )
    }

    pending?.let { ev ->
        LiquidGlassDialog(palette = palette, onDismissRequest = { pending = null }) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(EvDanger.copy(alpha = 0.18f))
                        .border(1.5.dp, EvDanger.copy(alpha = 0.7f), CircleShape)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = EvDanger, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Xóa sự kiện?",
                    color = palette.popupTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (ev.kind != "event") "“${ev.title}” sẽ bị xóa khỏi danh sách (mọi năm)."
                    else if (ev.repeat == EventRepeat.NEVER) "“${ev.title}” sẽ bị xóa."
                    else "“${ev.title}” là sự kiện lặp lại, tất cả các lần lặp sẽ bị xóa.",
                    color = palette.popupTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPopupButton("Hủy", { pending = null }, palette, accent, Modifier.weight(1f), filled = false)
                    GlassPopupButton(
                        "Xóa",
                        {
                            ManualEventHelper.delete(ctx, ev.id)
                            pending = null
                            onChanged()
                        },
                        palette, EvDanger, Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Pop-up nhập ngày bằng 3 ô Ngày / Tháng / Năm (cùng kiểu ô nhập ngày sinh ở Thông tin cá nhân),
 * thay cho lịch chọn ngày. Điền sẵn ngày đang chọn; bàn phím số, bấm "Tiếp" để sang ô kế.
 * Ok chỉ nhận ngày hợp lệ (tháng 1-12, năm 1900-2100, ngày không quá số ngày của tháng), sai thì báo ngay trong pop-up.
 * [month] tính từ 1..12; [onConfirm] trả (năm, tháng 1..12, ngày).
 */
@Composable
internal fun GlassDateInputContent(
    palette: AdaptivePalette,
    accent: Color,
    year: Int,
    month: Int,
    day: Int,
    title: String,
    onCancel: () -> Unit,
    onConfirm: (Int, Int, Int) -> Unit
) {
    var dText by remember(year, month, day) { mutableStateOf(day.toString()) }
    var mText by remember(year, month, day) { mutableStateOf(month.toString()) }
    var yText by remember(year, month, day) { mutableStateOf(year.toString()) }
    var error by remember(year, month, day) { mutableStateOf<String?>(null) }

    val nextKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
    val doneKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)

    fun validate(): Triple<Int, Int, Int>? {
        val d = dText.toIntOrNull()
        val m = mText.toIntOrNull()
        val y = yText.toIntOrNull()
        if (d == null || m == null || y == null) { error = "Hãy nhập đủ ngày, tháng, năm"; return null }
        if (m !in 1..12) { error = "Tháng phải từ 1 đến 12"; return null }
        if (y !in 1900..2100) { error = "Năm phải từ 1900 đến 2100"; return null }
        val max = Calendar.getInstance().apply { clear(); set(y, m - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
        if (d !in 1..max) { error = "Tháng $m/$y chỉ có $max ngày"; return null }
        return Triple(y, m, d)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp)
    ) {
        Text(
            title,
            color = palette.popupTextPrimary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassInputField(
                value = dText,
                onValueChange = { dText = it.filter { ch -> ch.isDigit() }.take(2); error = null },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                keyboardOptions = nextKeyboard,
                label = { Text("Ngày", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
            GlassInputField(
                value = mText,
                onValueChange = { mText = it.filter { ch -> ch.isDigit() }.take(2); error = null },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                keyboardOptions = nextKeyboard,
                label = { Text("Tháng", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
            GlassInputField(
                value = yText,
                onValueChange = { yText = it.filter { ch -> ch.isDigit() }.take(4); error = null },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                keyboardOptions = doneKeyboard,
                label = { Text("Năm", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1.4f)
            )
        }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Color(0xFFFF8A80), fontSize = 12.5.sp, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassPopupButton("Hủy", onCancel, palette, accent, Modifier.weight(1f), filled = false)
            GlassPopupButton("Ok", { validate()?.let { (y, m, d) -> onConfirm(y, m, d) } }, palette, accent, Modifier.weight(1f))
        }
    }
}
