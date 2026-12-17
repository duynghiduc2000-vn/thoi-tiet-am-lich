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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
//  GIAO DIỆN HÓA ĐƠN + DANH SÁCH "XEM CÁC MỤC ĐÃ THÊM" (sinh nhật / kỷ niệm / hóa đơn)
//  - BillDialog: thêm / sửa một hóa đơn (chip "Hóa đơn" trong pop-up thêm sự kiện).
//  - AddedItemsDialog: danh sách các mục đã thêm của một loại, bấm dòng để sửa nhanh, nút thùng rác để xóa;
//    riêng hóa đơn có thêm nút "Đã thanh toán" (và "Chưa thanh toán" để hoàn tác hóa đơn không lặp).
// =====================================================================================

private val BillDanger = Color(0xFFFF6B6B)
private val BillWarn = Color(0xFFFFB84D)
private val BillOk = Color(0xFF6FD98B)

// --------------------------------------------------------------------------- thêm / sửa hóa đơn

/** Một dòng chữ không xuống dòng, dài quá thì tự chạy chữ (không cắt "..."), giống dòng sự kiện ở tab Lịch. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.marqueeLine(): Modifier = this
    .fillMaxWidth()
    .clipToBounds()
    .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 1200, velocity = 24.dp)


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BillDialog(
    palette: AdaptivePalette,
    accent: Color,
    initialDateMillis: Long,
    initialTitle: String,
    /** null = thêm hóa đơn mới; khác null = sửa hóa đơn này. */
    editing: BillItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDataChanged: () -> Unit,
    /** Bấm chip loại khác (0 = Sự kiện, 1 = Sinh nhật, 2 = Kỷ niệm) -> trả về loại và tên đã gõ. null = ẩn hàng chip. */
    onPickKind: ((Int, String) -> Unit)? = null
) {
    val ctx = LocalContext.current

    var name by remember { mutableStateOf(editing?.name ?: initialTitle) }
    var amountText by remember { mutableStateOf(editing?.amount?.takeIf { it > 0L }?.toString() ?: "") }
    var dueKey by remember { mutableStateOf(editing?.dueDate ?: BillHelper.keyOfMillis(initialDateMillis)) }
    var remindDays by remember { mutableStateOf(editing?.remindDays ?: 3) }
    var remindAt by remember { mutableStateOf(editing?.remindAtMin ?: 480) }
    var repeatMonths by remember { mutableStateOf(editing?.repeatMonths ?: 1) }
    var logLedger by remember { mutableStateOf(editing?.logToLedger ?: true) }

    var showDatePick by remember { mutableStateOf(false) }
    var showDaysPick by remember { mutableStateOf(false) }
    var showTimePick by remember { mutableStateOf(false) }
    var showRepeatPick by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) {
            toast("Hãy chọn hoặc nhập tên hóa đơn"); return
        }
        val amount = BillHelper.parseAmount(amountText)
        if (amount == null) {
            toast("Số tiền không hợp lệ"); return
        }
        if (!BillHelper.isValidDateKey(dueKey)) {
            toast("Hãy chọn ngày đến hạn"); return
        }
        val day = dueKey.substring(8, 10).toInt()
        // Tên tự nhập sẽ được nhớ vào danh sách thả xuống
        if (n !in BillHelper.NAME_SUGGESTIONS) MedHelper.addSaved(ctx, MedHelper.LIST_BILL_NAMES, n)
        if (editing == null) {
            val bill = BillItem(
                id = BillHelper.newId(),
                name = n.take(BillHelper.MAX_NAME_LEN),
                amount = amount,
                dueDate = dueKey,
                baseDay = day,
                repeatMonths = repeatMonths,
                remindDays = remindDays,
                remindAtMin = remindAt,
                logToLedger = logLedger,
                createdAt = System.currentTimeMillis()
            )
            if (!BillHelper.add(ctx, bill)) {
                toast("Đã đạt tối đa ${BillHelper.MAX_BILLS} hóa đơn"); return
            }
        } else {
            val dueChanged = dueKey != editing.dueDate || repeatMonths != editing.repeatMonths
            BillHelper.update(
                ctx,
                editing.copy(
                    name = n.take(BillHelper.MAX_NAME_LEN),
                    amount = amount,
                    dueDate = dueKey,
                    baseDay = if (dueKey != editing.dueDate) day else editing.baseDay,
                    repeatMonths = repeatMonths,
                    remindDays = remindDays,
                    remindAtMin = remindAt,
                    logToLedger = logLedger,
                    // Đổi ngày / chu kỳ: coi như kỳ mới, nhắc lại từ đầu
                    paid = if (dueChanged) false else editing.paid,
                    paidAt = if (dueChanged) 0L else editing.paidAt,
                    lastPaidDue = if (dueChanged) "" else editing.lastPaidDue
                )
            )
        }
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = palette.popupTextPrimary)
                }
                Text(
                    if (editing != null) "Sửa hóa đơn" else "Thêm hóa đơn",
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

            if (editing == null && onPickKind != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Sự kiện", "Sinh nhật", "Kỷ niệm", "Hóa đơn").forEachIndexed { i, label ->
                        KindChip(label, i == 3, palette, accent, compact = true) {
                            if (i != 3) onPickKind(i, name)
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
                // 1) Tên hóa đơn: chọn gợi ý hoặc tự nhập
                Text("Tên hóa đơn", color = palette.popupTextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
                ComboField(
                    value = name,
                    onValueChange = { name = it.take(BillHelper.MAX_NAME_LEN) },
                    placeholder = "Chọn hoặc nhập tên hóa đơn",
                    pickerTitle = "Chọn tên hóa đơn",
                    defaults = BillHelper.NAME_SUGGESTIONS, listKey = MedHelper.LIST_BILL_NAMES,
                    palette = palette, accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )

                // 2) Số tiền
                GlassInputField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(12) },
                    accentColor = accent,
                    palette = palette,
                    inPopup = true,
                    cornerRadius = 18.dp,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("Số tiền (đồng), có thể để trống", color = palette.popupTextSecondary) },
                    modifier = Modifier.fillMaxWidth()
                )
                val amountPreview = BillHelper.parseAmount(amountText)
                if (amountPreview == null) {
                    Text("Số tiền quá lớn", color = BillDanger, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                } else if (amountPreview > 0L) {
                    Text(
                        "= ${LedgerStore.formatMoney(amountPreview)}",
                        color = palette.popupTextSecondary, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                // 3) Ngày đến hạn, nhắc trước, giờ nhắc, lặp lại
                SelectRow("Ngày đến hạn", BillHelper.displayDate(dueKey), palette, accent) { showDatePick = true }
                SelectRow("Nhắc trước", BillHelper.remindDaysLabel(remindDays), palette, accent) { showDaysPick = true }
                SelectRow("Giờ nhắc", BillHelper.timeLabel(remindAt), palette, accent) { showTimePick = true }
                SelectRow("Lặp lại", BillHelper.repeatLabel(repeatMonths), palette, accent) { showRepeatPick = true }

                // 4) Nối Sổ thu chi
                GlassInputCard(
                    palette = palette,
                    accentColor = accent,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Ghi vào Sổ thu chi", color = palette.popupTextPrimary, fontSize = 16.sp)
                            Text(
                                "Khi bấm Đã thanh toán, tự ghi 1 khoản chi (danh mục Hóa đơn).",
                                color = palette.popupTextSecondary, fontSize = 12.sp
                            )
                        }
                        Switch(checked = logLedger, onCheckedChange = { logLedger = it })
                    }
                }

                Text(
                    "Quá hạn mà chưa thanh toán: app nhắc mỗi ngày vào giờ nhắc cho tới khi bạn bấm Đã thanh toán." +
                        if (repeatMonths > 0) " Bấm Đã thanh toán, hóa đơn tự chuyển sang kỳ kế tiếp." else "",
                    color = palette.popupTextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                if (editing == null) {
                    GlassPopupButton(
                        "Xem các hóa đơn đã thêm", { showList = true },
                        palette, accent, Modifier.fillMaxWidth(), filled = false
                    )
                }
                Spacer(Modifier.size(4.dp))
            }
        }
    }

    if (showDatePick) {
        val y = dueKey.substring(0, 4).toIntOrNull() ?: 2026
        val m = dueKey.substring(5, 7).toIntOrNull() ?: 1
        val d = dueKey.substring(8, 10).toIntOrNull() ?: 1
        LiquidGlassDialog(palette = palette, onDismissRequest = { showDatePick = false }) {
            GlassDateInputContent(
                palette = palette,
                accent = accent,
                year = y,
                month = m,
                day = d,
                title = "📅 Ngày đến hạn",
                onCancel = { showDatePick = false },
                onConfirm = { yy, mm, dd ->
                    dueKey = BillHelper.dateKey(yy, mm, dd)
                    showDatePick = false
                }
            )
        }
    }

    if (showDaysPick) {
        val opts = BillHelper.REMIND_DAY_OPTIONS
        OptionPickerDialog(
            title = "Nhắc trước",
            options = opts.map { BillHelper.remindDaysLabel(it) to (it == remindDays) },
            palette = palette,
            accent = accent,
            onPick = { i ->
                remindDays = opts[i]
                showDaysPick = false
            },
            onDismiss = { showDaysPick = false }
        )
    }

    if (showTimePick) {
        LiquidGlassDialog(palette = palette, onDismissRequest = { showTimePick = false }) {
            GlassTimePickerContent(
                palette = palette,
                accent = accent,
                hour = remindAt / 60,
                minute = remindAt % 60,
                title = "⏰ Giờ nhắc",
                onCancel = { showTimePick = false },
                onConfirm = { h, mi ->
                    remindAt = h * 60 + mi
                    showTimePick = false
                }
            )
        }
    }

    if (showRepeatPick) {
        val opts = BillHelper.REPEAT_OPTIONS
        OptionPickerDialog(
            title = "Lặp lại",
            options = opts.map { BillHelper.repeatLabel(it) to (it == repeatMonths) },
            palette = palette,
            accent = accent,
            onPick = { i ->
                repeatMonths = opts[i]
                showRepeatPick = false
            },
            onDismiss = { showRepeatPick = false }
        )
    }

    if (showList) {
        AddedItemsDialog(
            kind = 3,
            palette = palette,
            accent = accent,
            onDismiss = { showList = false },
            onChanged = onDataChanged
        )
    }
}

/**
 * Hộp xác nhận "Đã thanh toán" dùng chung (danh sách hóa đơn đã thêm và thẻ Đếm ngược ở trang chủ).
 * Xác nhận xong gọi [BillHelper.markPaid] trên luồng nền (có ghi Sổ thu chi nếu bật), báo kết quả bằng Toast rồi gọi [onPaid].
 */
@Composable
internal fun BillPayDialog(
    bill: BillItem,
    palette: AdaptivePalette,
    accent: Color,
    onDismiss: () -> Unit,
    onPaid: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val b = bill
    val next = if (b.repeats) BillHelper.nextDueDate(b.dueDate, b.baseDay, b.repeatMonths) else null
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(BillOk.copy(alpha = 0.18f))
                    .border(1.5.dp, BillOk.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = BillOk, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Đã thanh toán?",
                color = palette.popupTextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            val lines = buildList {
                add("Hóa đơn ${b.name} • ${BillHelper.amountText(b)}")
                add("Hạn ${BillHelper.displayDate(b.dueDate)}")
                if (b.logToLedger && b.amount > 0L) add("Sẽ ghi 1 khoản chi vào Sổ thu chi.")
                if (next != null) add("Hóa đơn chuyển sang kỳ ${BillHelper.displayDate(next)}.")
            }
            val warn = if (BillHelper.paidRecently(b)) BillHelper.paidNote(b) else null
            Text(
                lines.joinToString("\n"),
                color = palette.popupTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            if (warn != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "⚠️ $warn\nBạn chắc chắn muốn thanh toán tiếp kỳ ${BillHelper.displayDate(b.dueDate)}?",
                    color = BillWarn,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupButton("Hủy", onDismiss, palette, accent, Modifier.weight(1f), filled = false)
                GlassPopupButton(
                    "Xác nhận",
                    {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { BillHelper.markPaid(ctx, b.id, b.dueDate) }
                            val msg = when {
                                !r.ok -> "Hóa đơn đã được cập nhật trước đó"
                                r.ledgerLogged -> "Đã thanh toán và ghi vào Sổ thu chi"
                                r.ledgerNote != null -> "Đã thanh toán. ${r.ledgerNote}"
                                else -> "Đã thanh toán"
                            }
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            onPaid()
                        }
                    },
                    palette, BillOk, Modifier.weight(1f)
                )
            }
        }
    }
}

// --------------------------------------------------------------------------- danh sách đã thêm

private data class AddedRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val detail: String? = null,
    val badge: String? = null,
    val badgeColor: Color = Color.Unspecified,
    /** Dòng "Đã thanh toán kỳ ..." (hóa đơn). */
    val paidNote: String? = null,
    /** Sinh nhật / kỷ niệm: sửa bằng pop-up sự kiện. */
    val event: ManualEvent? = null,
    /** Hóa đơn. */
    val bill: BillItem? = null,
    /** Xóa: 1 = sinh nhật (id gốc), 2 = kỷ niệm dương (id sự kiện), 3 = kỷ niệm âm (id gốc), 4 = hóa đơn (id), 5 = sự kiện thường (id). */
    val deleteType: Int = 0,
    val deleteId: String = ""
)

private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

private fun remindText(days: Int, minuteOfDay: Int): String =
    "Nhắc: ${ManualEventHelper.remindDaysLabel(days)} lúc ${ManualEventHelper.timeLabel(minuteOfDay)}"

/** Sinh nhật (lưu riêng trong AppPrefs) được "bọc" thành ManualEvent để mở lại đúng pop-up sửa. */
private fun birthdayAsEvent(b: BirthdayItem): ManualEvent = ManualEvent(
    id = "bday:${b.id}:0", title = b.name, description = "", allDay = true,
    startMillis = 0L, endMillis = 0L, reminderMinutes = b.remindDays * 1440,
    repeat = EventRepeat.NEVER, kind = "birthday", remindAtMin = b.remindHour * 60 + b.remindMinute,
    srcId = b.id, srcDay = b.day, srcMonth = b.month
)

/** Kỷ niệm Âm lịch được "bọc" thành ManualEvent để mở lại đúng pop-up sửa. */
private fun lunarAsEvent(l: LunarCustomEventItem): ManualEvent = ManualEvent(
    id = "lunar:${l.id}:0", title = l.title, description = "", allDay = true,
    startMillis = 0L, endMillis = 0L, reminderMinutes = l.remindDays * 1440,
    repeat = EventRepeat.NEVER, kind = "lunar", remindAtMin = l.remindHour * 60 + l.remindMinute,
    srcId = l.id, srcDay = l.lunarDay, srcMonth = l.lunarMonth, srcLeap = l.isLeapMonth
)

/** Trang sửa tương ứng với một dòng Đếm ngược: [event] mở ManualEventDialog, [bill] mở BillDialog. */
internal data class CountdownEditTarget(val event: ManualEvent? = null, val bill: BillItem? = null)

/**
 * Tìm trang sửa cho một dòng Đếm ngược. Trả null nếu dòng không được sửa
 * (sinh nhật của chính người dùng lấy từ Thông tin cá nhân) hoặc dữ liệu gốc đã bị xóa.
 */
internal fun countdownEditTarget(ctx: Context, item: CountdownItem): CountdownEditTarget? {
    val key = item.key
    return when {
        key == "me_bday" -> null
        key.startsWith("bill_") -> item.bill?.let { CountdownEditTarget(bill = it) }
        key.startsWith("bday_") -> {
            val id = key.removePrefix("bday_")
            AppPrefs.getBirthdays(ctx).firstOrNull { it.id == id }?.let { CountdownEditTarget(event = birthdayAsEvent(it)) }
        }
        key.startsWith("lunar_") -> {
            val id = key.removePrefix("lunar_")
            AppPrefs.getLunarCustomEvents(ctx).firstOrNull { it.id == id }?.let { CountdownEditTarget(event = lunarAsEvent(it)) }
        }
        key.startsWith("ann_") || key.startsWith("ev_") -> {
            val id = key.substringAfter('_')
            ManualEventHelper.loadAll(ctx).firstOrNull { it.id == id }?.let { CountdownEditTarget(event = it) }
        }
        else -> null
    }
}

private fun buildRows(ctx: Context, kind: Int): List<AddedRow> = when (kind) {
    0 -> {
        val now = System.currentTimeMillis()
        val to = now + 366L * 24 * 60 * 60 * 1000
        ManualEventHelper.loadAll(ctx).filter { it.kind == "event" }.map { e ->
            // Lần diễn ra kế tiếp (sự kiện lặp), không có thì dùng thời gian gốc
            val occ = ManualEventHelper.occurrencesInRange(e, now, to).minByOrNull { it.startMillis }
            val st = occ?.startMillis ?: e.startMillis
            val en = occ?.endMillis ?: e.endMillis
            Triple(st, e, ManualEventHelper.describeWhen(st, en, e.allDay))
        }.sortedBy { it.first }.map { (_, e, whenText) ->
            AddedRow(
                key = "e_${e.id}",
                title = "📌 ${e.title.trim().ifEmpty { "Sự kiện" }}",
                subtitle = whenText,
                detail = ManualEventHelper.reminderSummary(e),
                event = e, deleteType = 5, deleteId = e.id
            )
        }
    }

    1 -> AppPrefs.getBirthdays(ctx).sortedWith(compareBy<BirthdayItem>({ it.month }, { it.day })).map { b ->
        val ev = birthdayAsEvent(b)
        AddedRow(
            key = "b_${b.id}",
            title = "🎂 ${b.name}",
            subtitle = "${b.day}/${b.month} hằng năm (Dương lịch)",
            detail = remindText(b.remindDays, b.remindHour * 60 + b.remindMinute),
            event = ev, deleteType = 1, deleteId = b.id
        )
    }

    2 -> {
        val solar = ManualEventHelper.loadAll(ctx).filter { it.kind == "anniversary" }.map { e ->
            val c = Calendar.getInstance(VN_TZ).apply { timeInMillis = e.startMillis }
            Triple(c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), e)
        }.sortedWith(compareBy<Triple<Int, Int, ManualEvent>>({ it.first }, { it.second })).map { (m, d, e) ->
            val at = if (e.remindAtMin >= 0) e.remindAtMin else 480
            AddedRow(
                key = "a_${e.id}",
                title = "🎉 ${e.title}",
                subtitle = "$d/$m hằng năm (Dương lịch)",
                detail = remindText(e.reminderMinutes / 1440, at),
                event = e, deleteType = 2, deleteId = e.id
            )
        }
        val lunar = AppPrefs.getLunarCustomEvents(ctx).sortedWith(compareBy<LunarCustomEventItem>({ it.lunarMonth }, { it.lunarDay })).map { l ->
            val ev = lunarAsEvent(l)
            AddedRow(
                key = "l_${l.id}",
                title = "🎉 ${l.title}",
                subtitle = "${l.lunarDay}/${l.lunarMonth}${if (l.isLeapMonth) " nhuận" else ""} hằng năm (Âm lịch)",
                detail = remindText(l.remindDays, l.remindHour * 60 + l.remindMinute),
                event = ev, deleteType = 3, deleteId = l.id
            )
        }
        solar + lunar
    }

    else -> {
        val today = BillHelper.todayKey()
        BillHelper.sorted(BillHelper.loadAll(ctx)).map { b ->
            val st = BillHelper.statusOf(b, today)
            AddedRow(
                key = "bill_${b.id}",
                title = "🧾 ${b.name}",
                subtitle = "${BillHelper.amountText(b)} • Hạn ${BillHelper.displayDate(b.dueDate)}",
                detail = BillHelper.reminderSummary(b),
                badge = BillHelper.statusText(b, today),
                paidNote = BillHelper.paidNote(b),
                badgeColor = when (st) {
                    BillStatus.OVERDUE -> BillDanger
                    BillStatus.TODAY -> BillWarn
                    BillStatus.PAID -> BillOk
                    BillStatus.UPCOMING -> Color.Unspecified
                },
                bill = b, deleteType = 4, deleteId = b.id
            )
        }
    }
}

/**
 * Danh sách các mục đã thêm của một loại: [kind] 0 = sự kiện, 1 = sinh nhật, 2 = kỷ niệm (Dương + Âm lịch), 3 = hóa đơn.
 * Bấm vào dòng để sửa nhanh (mở lại đúng pop-up sửa), thùng rác để xóa (có hỏi lại).
 * [onChanged] gọi sau mỗi lần sửa / xóa / thanh toán để màn hình chính tải lại dữ liệu.
 */
@Composable
internal fun AddedItemsDialog(
    kind: Int,
    palette: AdaptivePalette,
    accent: Color,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var editingEvent by remember { mutableStateOf<ManualEvent?>(null) }
    var editingBill by remember { mutableStateOf<BillItem?>(null) }
    var deleting by remember { mutableStateOf<AddedRow?>(null) }
    var paying by remember { mutableStateOf<BillItem?>(null) }

    val rows = remember(kind, tick) { buildRows(ctx, kind) }
    val heading = when (kind) {
        0 -> "📌 Sự kiện đã thêm"
        1 -> "🎂 Sinh nhật đã thêm"
        2 -> "🎉 Kỷ niệm đã thêm"
        else -> "🧾 Hóa đơn đã thêm"
    }
    val emptyText = when (kind) {
        0 -> "Chưa có sự kiện nào."
        1 -> "Chưa có sinh nhật nào."
        2 -> "Chưa có kỷ niệm nào."
        else -> "Chưa có hóa đơn nào."
    }

    fun refresh() {
        tick++
        onChanged()
    }

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    heading,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    color = palette.popupTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = palette.popupTextPrimary)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (rows.isEmpty()) {
                Text(
                    emptyText,
                    color = palette.popupTextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                )
            } else {
                Column(
                    Modifier
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rows.forEach { row ->
                        AddedRowCard(
                            row = row,
                            palette = palette,
                            accent = accent,
                            onEdit = {
                                row.bill?.let { editingBill = it }
                                row.event?.let { editingEvent = it }
                            },
                            onDelete = { deleting = row },
                            onPay = { row.bill?.let { paying = it } },
                            onUnpay = {
                                row.bill?.let { b ->
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { BillHelper.markUnpaid(ctx, b.id) }
                                        if (ok) Toast.makeText(ctx, "Đã hoàn tác thanh toán kỳ ${BillHelper.displayDate(b.lastPaidDue.ifEmpty { b.dueDate })}", Toast.LENGTH_SHORT).show()
                                        refresh()
                                    }
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassPopupButton("Đóng", onDismiss, palette, accent, Modifier.fillMaxWidth(), filled = false)
        }
    }

    editingEvent?.let { ev ->
        ManualEventDialog(
            palette = palette,
            accent = accent,
            editing = ev,
            onDismiss = { editingEvent = null },
            onSaved = {
                editingEvent = null
                refresh()
            }
        )
    }

    editingBill?.let { b ->
        BillDialog(
            palette = palette,
            accent = accent,
            initialDateMillis = System.currentTimeMillis(),
            initialTitle = "",
            editing = b,
            onDismiss = { editingBill = null },
            onSaved = {
                editingBill = null
                refresh()
            },
            onDataChanged = {}
        )
    }

    // Xác nhận "Đã thanh toán"
    paying?.let { b ->
        BillPayDialog(
            bill = b,
            palette = palette,
            accent = accent,
            onDismiss = { paying = null },
            onPaid = {
                paying = null
                refresh()
            }
        )
    }

    // Xác nhận xóa
    deleting?.let { row ->
        LiquidGlassDialog(palette = palette, onDismissRequest = { deleting = null }) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(BillDanger.copy(alpha = 0.18f))
                        .border(1.5.dp, BillDanger.copy(alpha = 0.7f), CircleShape)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = BillDanger, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Xóa mục này?",
                    color = palette.popupTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "${row.title} sẽ bị xóa" + if (row.deleteType == 4) " (khoản chi đã ghi trong Sổ thu chi được giữ nguyên)."
                    else if (row.deleteType == 5) { if (row.event?.repeat != EventRepeat.NEVER) " (tất cả các lần lặp)." else "." }
                    else " (mọi năm).",
                    color = palette.popupTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPopupButton("Hủy", { deleting = null }, palette, accent, Modifier.weight(1f), filled = false)
                    GlassPopupButton(
                        "Xóa",
                        {
                            when (row.deleteType) {
                                1 -> ManualEventHelper.deleteBirthdayById(ctx, row.deleteId)
                                2, 5 -> ManualEventHelper.delete(ctx, row.deleteId)
                                3 -> ManualEventHelper.deleteLunarById(ctx, row.deleteId)
                                4 -> BillHelper.delete(ctx, row.deleteId)
                            }
                            deleting = null
                            refresh()
                        },
                        palette, BillDanger, Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddedRowCard(
    row: AddedRow,
    palette: AdaptivePalette,
    accent: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPay: () -> Unit,
    onUnpay: () -> Unit
) {
    LiquidGlassPopupSurface(palette = palette, cornerRadius = 24.dp, shadowElevation = 4.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    row.title,
                    color = palette.popupTextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.marqueeLine()
                )
                Text(
                    row.subtitle,
                    color = palette.popupTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.marqueeLine()
                )
                if (row.badge != null) {
                    Text(
                        row.badge,
                        color = if (row.badgeColor == Color.Unspecified) accent else row.badgeColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.marqueeLine()
                    )
                }
                if (row.paidNote != null) {
                    Text(
                        row.paidNote,
                        color = BillOk,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.marqueeLine()
                    )
                }
                if (row.detail != null) {
                    Text(
                        row.detail,
                        color = palette.popupTextSecondary.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.marqueeLine()
                    )
                }
            }
            val bill = row.bill
            if (bill != null) {
                // Hoàn tác lần thanh toán gần nhất (bấm nhầm): hóa đơn lặp lùi về kỳ vừa trả, Sổ thu chi xóa khoản đã ghi
                if (bill.lastPaidDue.isNotEmpty() || bill.isSettled) {
                    IconButton(onClick = onUnpay, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Hoàn tác thanh toán", tint = BillWarn, modifier = Modifier.size(21.dp))
                    }
                }
                if (!bill.isSettled) {
                    IconButton(onClick = onPay, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.Check, contentDescription = "Đã thanh toán", tint = BillOk, modifier = Modifier.size(23.dp))
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = BillDanger, modifier = Modifier.size(20.dp))
            }
        }
    }
}
