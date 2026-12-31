package com.mrwind.vn

import android.Manifest
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.IntrinsicSize
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

private fun lentColor(p: AdaptivePalette) = if (p.isDark) Color(0xFF4ADBB5) else Color(0xFF0B7A5A)
private fun oweColor(p: AdaptivePalette) = if (p.isDark) Color(0xFFFF8E80) else Color(0xFFC62828)

// ================================================================= SỔ NỢ

@Composable
internal fun DebtCardContent(accent: Color, palette: AdaptivePalette) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var debts by remember { mutableStateOf(DebtShopStore.debts(app)) }
    var filter by remember { mutableStateOf<Boolean?>(null) } // null = cả hai
    var showDone by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Debt?>(null) }
    var paying by remember { mutableStateOf<Debt?>(null) }
    val askNotify = rememberNotifyPermission()

    fun save(list: List<Debt>) {
        debts = list
        DebtShopStore.saveDebts(app, list)
        LockCalendar.refreshForHealth(app)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        // Hai số tổng trên một dòng: chạm để chỉ xem một phía, chạm lại để xem cả hai
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(true, false).forEach { lent ->
                val total = debts.filter { it.lent == lent }.sumOf { it.remaining }
                Column(Modifier.weight(1f).heightIn(min = 44.dp).clickable { filter = if (filter == lent) null else lent }) {
                    Text(
                        if (lent) "Nợ mình" else "Mình nợ", fontSize = 13.sp,
                        fontWeight = if (filter == lent) FontWeight.ExtraBold else FontWeight.Normal,
                        textDecoration = if (filter == lent) TextDecoration.Underline else TextDecoration.None,
                        color = palette.textPrimary
                    )
                    Text(LedgerStore.formatMoney(total), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = if (lent) lentColor(palette) else oweColor(palette))
                }
            }
        }
        Text("Chạm một con số để chỉ xem phía đó", fontSize = 12.sp, color = palette.textSecondary)

        listOf(true, false).filter { filter == null || filter == it }.forEach { lent ->
            val color = if (lent) lentColor(palette) else oweColor(palette)
            val rows = debts.filter { it.lent == lent && !it.done }.sortedBy { it.due.ifEmpty { "9999" } }
            Text(
                if (lent) "Người khác nợ mình · ${rows.size}" else "Mình đang nợ · ${rows.size}",
                fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color
            )
            if (rows.isEmpty()) Text("Chưa có khoản nào", fontSize = 12.5.sp, color = palette.textSecondary)
            rows.forEach { d -> DebtRow(d, color, palette) { paying = d } }
        }

        val done = debts.filter { it.done && (filter == null || it.lent == filter) }
        if (done.isNotEmpty()) {
            DsLink(if (showDone) "Ẩn khoản đã trả" else "Đã trả xong (${done.size})", palette.textSecondary, Modifier.fillMaxWidth()) {
                showDone = !showDone
            }
            if (showDone) done.forEach { d ->
                DebtRow(d, if (d.lent) lentColor(palette) else oweColor(palette), palette) { paying = d }
            }
        }
        DsButton("+ Thêm khoản nợ", accent, palette, Modifier.fillMaxWidth(), solid = true) {
            editing = Debt("", "", 0L, 0L, filter ?: true, "", "")
        }
    }

    editing?.let { d ->
        DebtEditor(d, accent, palette, onCancel = { editing = null }) { saved ->
            save(if (d.id.isEmpty()) debts + saved else debts.map { if (it.id == saved.id) saved else it })
            editing = null
            if (saved.due.isNotEmpty()) askNotify()
        }
    }
    paying?.let { d ->
        DebtPayDialog(
            d, accent, palette,
            onClose = { paying = null },
            onEdit = { paying = null; editing = d },
            onDelete = { save(debts.filterNot { it.id == d.id }); paying = null }
        ) { money, toLedger ->
            save(debts.map { if (it.id == d.id) it.copy(paid = it.paid + money) else it })
            paying = null
            if (toLedger) {
                scope.launch {
                    addToLedger(app, money, d.lent, (if (d.lent) "Thu nợ " else "Trả nợ ") + d.name)
                }
            }
        }
    }
}

@Composable
private fun DebtRow(d: Debt, color: Color, palette: AdaptivePalette, onClick: () -> Unit) {
    val days = DebtShopStore.daysUntil(d.due)
    val overdue = !d.done && days != null && days < 0
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 4.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(d.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, modifier = Modifier.weight(1f))
            Text(
                (if (d.lent) "+" else "−") + LedgerStore.formatMoney(if (d.done) d.amount else d.remaining),
                fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = color
            )
        }
        val due = when {
            d.done -> "Đã trả xong"
            days == null -> "Không hẹn ngày"
            overdue -> "⚠ Quá hạn ${-days} ngày"
            days == 0L -> "Đến hạn hôm nay"
            else -> "Hẹn trả ${LedgerStore.displayDate(d.due)}"
        }
        Text(due, fontSize = 12.sp, color = if (overdue) oweColor(palette) else palette.textSecondary)
        if (d.paid > 0L && !d.done) {
            Text("Đã trả ${LedgerStore.formatMoney(d.paid)} / ${LedgerStore.formatMoney(d.amount)}", fontSize = 12.sp, color = palette.textSecondary)
        }
        if (d.note.isNotEmpty()) Text(d.note, fontSize = 12.sp, color = palette.textSecondary)
        Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(1.dp).background(palette.textSecondary.copy(alpha = 0.25f)))
    }
}

@Composable
private fun DebtEditor(d: Debt, accent: Color, palette: AdaptivePalette, onCancel: () -> Unit, onSave: (Debt) -> Unit) {
    var lent by remember { mutableStateOf(d.lent) }
    var name by remember { mutableStateOf(d.name) }
    var amount by remember { mutableStateOf(if (d.amount > 0L) d.amount.toString() else "") }
    var due by remember { mutableStateOf(d.due) }
    var note by remember { mutableStateOf(d.note) }

    DsDialog(palette, if (d.id.isEmpty()) "Thêm khoản nợ" else "Sửa khoản nợ", onCancel, showClose = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            listOf(true, false).forEach { side ->
                val c = if (side) lentColor(palette) else oweColor(palette)
                Column(Modifier.width(IntrinsicSize.Max).clickable { lent = side }) {
                    Text(
                        if (side) "Người ta nợ mình" else "Mình nợ", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        color = if (lent == side) c else palette.popupTextSecondary,
                        maxLines = 1, modifier = Modifier.padding(vertical = 10.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (lent == side) c else Color.Transparent))
                }
            }
        }
        DsField(name, { name = it.take(40) }, "Tên người", accent, palette)
        DsField(amount, { v -> amount = v.filter { it.isDigit() }.take(11) }, "Số tiền (đ)", accent, palette, number = true)
        amount.toLongOrNull()?.let { Text(LedgerStore.formatMoney(it), fontSize = 12.sp, color = palette.popupTextSecondary) }
        DsDateRow(due, "Hẹn trả", accent, palette) { due = it }
        DsField(note, { note = it.take(80) }, "Ghi chú", accent, palette)
        DsButton("Lưu", accent, palette, Modifier.fillMaxWidth(), solid = true) {
            val money = amount.toLongOrNull() ?: 0L
            if (name.isNotBlank() && money > 0L) {
                onSave(Debt(d.id.ifEmpty { UUID.randomUUID().toString() }, name.trim(), money, d.paid.coerceAtMost(money), lent, due, note.trim()))
            }
        }
    }
}

@Composable
private fun DebtPayDialog(
    d: Debt,
    accent: Color,
    palette: AdaptivePalette,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPay: (Long, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ledgerOpen = remember { !LedgerStore.isClosed(context.applicationContext) }
    var amount by remember { mutableStateOf(d.remaining.toString()) }
    var toLedger by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    DsDialog(palette, d.name, onClose, showClose = true) {
        Text(
            (if (d.lent) "Còn nợ bạn " else "Bạn còn nợ ") + LedgerStore.formatMoney(d.remaining),
            fontSize = 14.sp, fontWeight = FontWeight.Bold,
            color = if (d.lent) lentColor(palette) else oweColor(palette)
        )
        if (!d.done) {
            DsField(amount, { v -> amount = v.filter { it.isDigit() }.take(11) }, "Số tiền trả lần này", accent, palette, number = true)
            if (ledgerOpen) DsSwitchRow("Ghi vào Sổ thu chi", toLedger, accent, palette) { toLedger = it }
            DsButton("Ghi đã trả", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                val money = (amount.toLongOrNull() ?: 0L).coerceAtMost(d.remaining)
                if (money > 0L) onPay(money, toLedger && ledgerOpen)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (d.lent && !d.done) DsButton("Gửi tin nhắc", accent, palette, Modifier.weight(1f).height(48.dp), inPopup = true) {
                val due = if (d.due.isEmpty()) "" else " (hẹn ngày ${LedgerStore.displayDate(d.due)})"
                shareText(context, "${d.name} ơi, mình nhắc nhẹ khoản ${LedgerStore.formatMoney(d.remaining)}$due nhé. Cảm ơn nhiều!")
            }
            DsButton("Sửa", accent, palette, Modifier.weight(1f).height(48.dp), inPopup = true, onClick = onEdit)
            DsButton(if (confirmDelete) "Xóa thật?" else "Xóa", oweColor(palette), palette, Modifier.weight(1f).height(48.dp), inPopup = true) {
                if (confirmDelete) {
                    onDelete()
                } else {
                    confirmDelete = true
                }
            }
        }
    }
}

// ================================================================= ĐI CHỢ

private val SHOP_TEMPLATES: List<Pair<String, List<Pair<String, String>>>> = listOf(
    "Mâm cúng Rằm" to listOf("Hoa cúc" to "1 bó", "Trái cây ngũ quả" to "1 mâm", "Nhang, đèn cầy" to "1 bộ", "Xôi" to "1 đĩa", "Chè" to "5 chén", "Trầu cau" to "1 phần", "Gạo, muối" to "1 đĩa"),
    "Cúng Mùng 1" to listOf("Hoa tươi" to "1 bó", "Trái cây" to "1 đĩa", "Nhang" to "1 bó", "Trà, nước" to "3 chén"),
    "Mâm giỗ" to listOf("Gà luộc" to "1 con", "Thịt heo" to "1 kg", "Xôi" to "1 đĩa", "Canh, món xào" to "", "Hoa, trái cây" to "", "Nhang, đèn" to "", "Rượu, trà" to ""),
    "Sắm Tết" to listOf("Bánh chưng / bánh tét" to "2 cái", "Mứt, hạt" to "", "Giò chả" to "1 kg", "Gà" to "1 con", "Hoa đào / hoa mai" to "", "Mâm ngũ quả" to "1 mâm", "Phong bao lì xì" to "1 xấp"),
    "Đi chợ hằng ngày" to emptyList()
)

private val SHOP_UNITS = listOf("kg", "g", "lạng", "lít", "cái", "con", "bó", "hộp", "gói", "chai", "quả", "phần")

private val PARSE_UNITS = SHOP_UNITS + listOf("ký", "cân", "xấp", "mâm", "đĩa", "chén", "bộ", "túi", "lon", "vỉ", "ổ", "miếng")

/** Tách "Gà 1 con", "2 kg gạo", "Thịt 500g" thành (tên, số lượng kèm đơn vị). Không tách được thì giữ nguyên làm tên. */
private fun parseShopItem(text: String): Pair<String, String> {
    val t = text.trim()
    val number = "(\\d+(?:[.,/]\\d+)?)"
    fun known(unit: String) = unit.lowercase() in PARSE_UNITS
    Regex("^(.+?)\\s+$number\\s*(\\p{L}*)$").find(t)?.destructured?.let { (name, n, unit) ->
        if (known(unit) || (unit.isEmpty() && n.length <= 2)) return name to "$n $unit".trim()
    }
    Regex("^$number\\s*(\\p{L}+)\\s+(.+)$").find(t)?.destructured?.let { (n, unit, name) ->
        if (known(unit)) return name to "$n $unit"
    }
    return t to ""
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ShopCardContent(accent: Color, palette: AdaptivePalette) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf(DebtShopStore.lists(app)) }
    // Ưu tiên mở danh sách cần đi chợ hôm nay
    var selectedId by remember {
        mutableStateOf((lists.firstOrNull { it.date == LedgerStore.todayKey() } ?: lists.lastOrNull())?.id ?: "")
    }
    var choosing by remember { mutableStateOf(false) }
    var pickingUnit by remember { mutableStateOf(false) }
    var newUnit by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var pickDateFor by remember { mutableStateOf<String?>(null) } // danh sách vừa tạo, cần hỏi ngày đi chợ
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmRebuy by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newQty by remember { mutableStateOf("") }
    var quick by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf<Int?>(null) } // món đang sửa (nhấn giữ)
    var scheduling by remember { mutableStateOf(false) }
    val askNotify = rememberNotifyPermission()
    val current = lists.firstOrNull { it.id == selectedId }

    LaunchedEffect(selectedId) { confirmDelete = false; confirmRebuy = false }

    fun save(all: List<ShopList>) {
        lists = all
        DebtShopStore.saveLists(app, all)
        LockCalendar.refreshForHealth(app)
    }
    fun update(l: ShopList) = save(lists.map { if (it.id == l.id) l else it })

    fun addItem(name: String, qty: String) {
        val l = current ?: return
        update(l.copy(items = l.items + ShopItem(name.take(40), qty, false)))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (current == null) {
            DsButton("+ Tạo danh sách", accent, palette, Modifier.fillMaxWidth(), solid = true) { creating = true }
            Text(
                "Chọn mẫu Rằm, Mùng 1, giỗ, Tết hoặc tự tạo danh sách.",
                fontSize = 13.sp, color = palette.textSecondary, modifier = Modifier.padding(top = 10.dp)
            )
        } else {
            val link = palette.accentText(accent)
            Text(
                "${current.name}  ▾", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary,
                modifier = Modifier.fillMaxWidth().clickable { choosing = true }.padding(vertical = 6.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                val date = if (current.date.isEmpty()) "Chưa chọn ngày" else LedgerStore.displayDate(current.date)
                val repeatText = repeatLabel(current).ifEmpty { if (current.date.isEmpty()) "" else "không lặp" }
                Text(
                    listOf(date, repeatText, "còn ${current.items.count { !it.done }} món").filter { it.isNotEmpty() }.joinToString(" · "),
                    fontSize = 12.5.sp, color = palette.textSecondary, modifier = Modifier.weight(1f)
                )
                ShopLink(if (current.date.isEmpty()) "Chọn ngày" else "Đổi ngày", link) { scheduling = true }
            }

            if (current.items.isNotEmpty()) {
                Text(
                    "Ấn giữ vào tên món để sửa · Ấn nhanh 2 lần để hoàn tác", fontSize = 12.sp, color = palette.textSecondary,
                    maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth().clipToBounds().basicMarquee(iterations = Int.MAX_VALUE)
                )
            }

            if (current.items.isEmpty()) {
                Text("Chưa có món nào.", fontSize = 13.sp, color = palette.textSecondary, modifier = Modifier.padding(vertical = 14.dp))
            }
            // Món đã mua dồn xuống cuối, vẫn sửa đúng vị trí gốc
            current.items.withIndex().sortedBy { it.value.done }.forEach { (i, item) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .combinedClickable(
                            // Chạm một lần chỉ đánh dấu đã mua; món đã mua phải chạm nhanh 2 lần mới hoàn tác (tránh bấm nhầm)
                            onClick = {
                                if (!item.done) update(current.copy(items = current.items.mapIndexed { j, x -> if (j == i) x.copy(done = true) else x }))
                            },
                            onDoubleClick = if (!item.done) null else ({
                                update(current.copy(items = current.items.mapIndexed { j, x -> if (j == i) x.copy(done = false) else x }))
                            }),
                            onLongClickLabel = "Sửa món",
                            onLongClick = { editIndex = i }
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp))
                            .background(if (item.done) accent else Color.Transparent)
                            .border(2.dp, if (item.done) accent else palette.textSecondary, RoundedCornerShape(11.dp))
                    ) {
                        if (item.done) Text("✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.onAccentText)
                    }
                    Text(
                        item.name,
                        fontSize = 15.sp,
                        color = if (item.done) palette.textSecondary else palette.textPrimary,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Text(item.qty, fontSize = 12.5.sp, color = palette.textSecondary)
                    Text(
                        "×", fontSize = 18.sp, color = palette.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clickable { update(current.copy(items = current.items.filterIndexed { j, _ -> j != i })) }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.subtleBg))
            }

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                ShopLink("Chia sẻ", link) {
                    val body = current.items.filter { !it.done }.joinToString("\n") { "- ${it.name} ${it.qty}".trim() }
                    shareText(context, "${current.name}\n$body")
                }
                ShopLink(if (confirmRebuy) "Chạm để mua lại" else "Mua lại", link) {
                    if (confirmRebuy) {
                        update(current.copy(items = current.items.map { it.copy(done = false) }))
                        confirmRebuy = false
                    } else {
                        confirmRebuy = true
                    }
                }
                if (!LedgerStore.isClosed(app)) ShopLink("Ghi chi phí", link) { finishing = true }
                ShopLink(if (confirmDelete) "Chạm để xóa" else "Xóa", oweColor(palette)) {
                    if (confirmDelete) {
                        val rest = lists.filterNot { it.id == current.id }
                        save(rest)
                        selectedId = rest.lastOrNull()?.id ?: ""
                    } else {
                        confirmDelete = true
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                DsField(quick, { quick = it.take(60) }, "Thêm món, vd: Gà 1 con", accent, palette, inPopup = false, modifier = Modifier.weight(1f))
                // Canh theo phần viền của ô nhập (chừa 8dp cho nhãn, cao 56dp)
                DsButton("+", accent, palette, Modifier.padding(top = 8.dp).width(56.dp).height(56.dp), solid = true) {
                    if (quick.isBlank()) {
                        adding = true
                    } else {
                        val (name, qty) = parseShopItem(quick)
                        addItem(name, qty)
                        quick = ""
                    }
                }
            }
        }
    }

    if (scheduling && current != null) {
        DsDialog(palette, "Ngày đi chợ", { scheduling = false }) {
            DsDateRow(
                current.date, "Ngày đi chợ", accent, palette,
                autoOpen = pickDateFor == current.id, onAutoOpened = { pickDateFor = null }
            ) {
                update(ShopRepeat.apply(current, it, current.repeat, current.lunar))
                if (it.isNotEmpty()) askNotify()
            }
            if (current.date.isEmpty()) {
                Text("Chọn ngày đi chợ để được nhắc.", fontSize = 12.sp, color = palette.popupTextSecondary)
            } else {
                Text("Lặp lại", fontSize = 12.sp, color = palette.popupTextSecondary)
                listOf(
                    ShopRepeat.NONE to "Không lặp", ShopRepeat.DAY to "Hằng ngày",
                    ShopRepeat.MONTH to "Hằng tháng", ShopRepeat.YEAR to "Hằng năm"
                ).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (value, label) ->
                            DsButton(label, accent, palette, Modifier.weight(1f), solid = current.repeat == value, inPopup = true) {
                                update(ShopRepeat.apply(current, current.date, value, current.lunar))
                            }
                        }
                    }
                }
                if (current.repeat == ShopRepeat.MONTH || current.repeat == ShopRepeat.YEAR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(false to "Dương lịch", true to "Âm lịch").forEach { (value, label) ->
                            DsButton(label, accent, palette, Modifier.weight(1f), solid = current.lunar == value, inPopup = true) {
                                update(ShopRepeat.apply(current, current.date, current.repeat, value))
                            }
                        }
                    }
                }
                if (current.repeat != ShopRepeat.NONE) {
                    val after = remember(current.date, current.repeat, current.lunar) {
                        ShopRepeat.next(current, ShopRepeat.dayAfter(current.date))
                    }
                    if (after.isNotEmpty()) {
                        Text("Lần sau: ${LedgerStore.displayDate(after)}", fontSize = 12.sp, color = palette.popupTextSecondary)
                    }
                }
            }
            DsButton("Xong", accent, palette, Modifier.fillMaxWidth(), solid = true) { scheduling = false }
        }
    }

    if (adding && current != null) {
        DsDialog(palette, "Thêm món", { adding = false }) {
            DsField(newName, { newName = it.take(40) }, "Tên món", accent, palette)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                DsField(newQty, { newQty = it.take(10) }, "Số lượng", accent, palette, modifier = Modifier.weight(1f))
                DsButton(
                    "${newUnit.ifEmpty { "Đơn vị" }}  ▾", accent, palette,
                    Modifier.weight(1f).padding(top = 8.dp).height(56.dp), inPopup = true
                ) { pickingUnit = true }
            }
            DsButton("Thêm", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                if (newName.isNotBlank()) {
                    addItem(newName.trim(), "${newQty.trim()} ${newUnit.trim()}".trim())
                    newName = ""
                    newQty = ""
                    newUnit = ""
                    adding = false
                }
            }
        }
    }

    val editAt = editIndex
    val editItem = editAt?.let { current?.items?.getOrNull(it) }
    if (editAt != null && editItem != null && current != null) {
        var name by remember(editAt) { mutableStateOf(editItem.name) }
        var qty by remember(editAt) { mutableStateOf(editItem.qty) }
        DsDialog(palette, "Sửa món", { editIndex = null }, showClose = true) {
            DsField(name, { name = it.take(40) }, "Tên món", accent, palette)
            DsField(qty, { qty = it.take(20) }, "Số lượng, vd: 1 con", accent, palette)
            DsButton("Lưu", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                if (name.isNotBlank()) {
                    update(current.copy(items = current.items.mapIndexed { j, x -> if (j == editAt) x.copy(name = name.trim(), qty = qty.trim()) else x }))
                    editIndex = null
                }
            }
        }
    }

    if (creating) {
        var custom by remember { mutableStateOf("") }
        fun create(name: String, items: List<Pair<String, String>>) {
            // Mẫu cúng lặp hằng tháng theo âm lịch, mẫu hằng ngày lặp mỗi ngày; còn lại mở lịch để chọn
            val base = ShopList(UUID.randomUUID().toString(), name, "", items.map { ShopItem(it.first, it.second, false) })
            val l = when (name) {
                "Mâm cúng Rằm" -> ShopRepeat.apply(base, nextLunarDay(15), ShopRepeat.MONTH, true)
                "Cúng Mùng 1" -> ShopRepeat.apply(base, nextLunarDay(1), ShopRepeat.MONTH, true)
                "Đi chợ hằng ngày" -> ShopRepeat.apply(base, LedgerStore.todayKey(), ShopRepeat.DAY, false)
                else -> base
            }
            save(lists + l)
            selectedId = l.id
            creating = false
            if (l.date.isEmpty()) {
                pickDateFor = l.id
                scheduling = true
            } else {
                askNotify()
            }
        }
        DsDialog(palette, "Tạo danh sách", { creating = false }) {
            SHOP_TEMPLATES.forEach { (name, items) ->
                DsButton(name, accent, palette, Modifier.fillMaxWidth(), inPopup = true) { create(name, items) }
            }
            DsField(custom, { custom = it.take(30) }, "Hoặc tên tự đặt", accent, palette)
            DsButton("Tạo", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                if (custom.isNotBlank()) create(custom.trim(), emptyList())
            }
        }
    }

    if (choosing) {
        DsDialog(palette, "Danh sách của bạn", { choosing = false }) {
            lists.forEach { l ->
                val repeatText = repeatLabel(l)
                val info = listOf(
                    if (l.date.isEmpty()) "" else LedgerStore.displayDate(l.date),
                    repeatText,
                    if (l.items.isEmpty()) "chưa có món" else "còn ${l.items.count { !it.done }} món"
                ).filter { it.isNotEmpty() }.joinToString(" · ")
                DsButton("${l.name}\n$info", accent, palette, Modifier.fillMaxWidth(), solid = l.id == selectedId, inPopup = true) {
                    selectedId = l.id
                    choosing = false
                }
            }
            DsButton("+ Tạo danh sách", accent, palette, Modifier.fillMaxWidth(), inPopup = true) {
                choosing = false
                creating = true
            }
        }
    }

    if (pickingUnit) {
        var custom by remember { mutableStateOf("") }
        DsDialog(palette, "Chọn đơn vị", { pickingUnit = false }) {
            SHOP_UNITS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { unit ->
                        DsButton(unit, accent, palette, Modifier.weight(1f), solid = unit == newUnit, inPopup = true) {
                            newUnit = unit
                            pickingUnit = false
                        }
                    }
                }
            }
            DsField(custom, { custom = it.take(10) }, "Hoặc nhập đơn vị khác", accent, palette)
            DsButton("Dùng đơn vị này", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                if (custom.isNotBlank()) {
                    newUnit = custom.trim()
                    pickingUnit = false
                }
            }
        }
    }

    if (finishing && current != null) {
        var cost by remember { mutableStateOf("") }
        DsDialog(palette, "Tổng tiền đã mua", { finishing = false }) {
            DsField(cost, { v -> cost = v.filter { it.isDigit() }.take(11) }, "Số tiền (đ)", accent, palette, number = true)
            DsButton("Lưu vào Sổ thu chi", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                val money = cost.toLongOrNull() ?: 0L
                if (money > 0L) {
                    val note = current.name
                    finishing = false
                    scope.launch { addToLedger(app, money, false, note, "shop") }
                }
            }
            DsButton("Hủy", accent, palette, Modifier.fillMaxWidth(), inPopup = true) { finishing = false }
        }
    }
}

// ================================================================= dùng chung

private fun repeatLabel(l: ShopList): String = when (l.repeat) {
    ShopRepeat.DAY -> "hằng ngày"
    ShopRepeat.MONTH -> if (l.lunar) "hằng tháng (âm)" else "hằng tháng"
    ShopRepeat.YEAR -> if (l.lunar) "hằng năm (âm)" else "hằng năm"
    else -> ""
}

@Composable
private fun ShopLink(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 10.dp)
    )
}

/** Ngày dương (yyyy-MM-dd) gần nhất, tính cả hôm nay, rơi vào ngày âm [lunarDay]. */
private fun nextLunarDay(lunarDay: Int): String {
    val p = LedgerStore.todayKey().split('-').map { it.toInt() }
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(p[0], p[1] - 1, p[2], 12, 0)
    repeat(62) {
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        val y = cal.get(Calendar.YEAR)
        if (LunarCalendar.convertSolarToLunar(d, m, y).day == lunarDay) {
            return "%04d-%02d-%02d".format(java.util.Locale.US, y, m, d)
        }
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return ""
}

private suspend fun addToLedger(context: Context, amount: Long, income: Boolean, note: String, category: String = "other") {
    val ok = LedgerStore.upsert(
        context,
        LedgerEntry(UUID.randomUUID().toString(), LedgerStore.todayKey(), amount, income, category, note, System.currentTimeMillis())
    )
    Toast.makeText(context, if (ok) "Đã ghi vào Sổ thu chi" else "Không ghi được vào Sổ thu chi", Toast.LENGTH_SHORT).show()
}

private fun shareText(context: Context, text: String) {
    try {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, "Chia sẻ"))
    } catch (_: Exception) {
    }
}

/** Trả về hàm xin quyền thông báo (chỉ hỏi trên Android 13+ khi chưa được cấp). */
@Composable
private fun rememberNotifyPermission(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) DebtShopReminder.catchUp(context.applicationContext)
    }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DebtShopReminder.ensureScheduled(context.applicationContext)
        DebtShopReminder.catchUp(context.applicationContext)
    }
}

@Composable
private fun DsButton(
    text: String,
    accent: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    inPopup: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        modifier = modifier.heightIn(min = 44.dp),
        style = if (solid) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
        cornerRadius = 14.dp
    ) {
        val textColor = when {
            solid -> palette.onAccentText
            inPopup -> palette.popupTextPrimary
            else -> palette.textPrimary
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, color = textColor)
        }
    }
}

@Composable
private fun DsLink(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun DsDialog(palette: AdaptivePalette, title: String, onDismiss: () -> Unit, showClose: Boolean = false, content: @Composable () -> Unit) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.popupTextPrimary, modifier = Modifier.weight(1f))
                if (showClose) IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = palette.popupTextPrimary)
                }
            }
            content()
        }
    }
}

@Composable
private fun DsField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    accent: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier.fillMaxWidth(),
    number: Boolean = false,
    inPopup: Boolean = true
) {
    GlassInputField(
        value = value,
        onValueChange = onChange,
        accentColor = accent,
        palette = palette,
        modifier = modifier,
        inPopup = inPopup,
        singleLine = true,
        label = { Text(label, color = if (inPopup) palette.popupTextSecondary else palette.textSecondary) },
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default
    )
}

@Composable
private fun DsSwitchRow(label: String, checked: Boolean, accent: Color, palette: AdaptivePalette, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 13.sp, color = palette.popupTextPrimary, modifier = Modifier.weight(1f))
        GlassSwitch(checked = checked, accentColor = accent, palette = palette, onCheckedChange = onChange)
    }
}

@Composable
private fun DsDateRow(
    date: String,
    label: String,
    accent: Color,
    palette: AdaptivePalette,
    inPopup: Boolean = true,
    autoOpen: Boolean = false,
    onAutoOpened: () -> Unit = {},
    onChange: (String) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(autoOpen) {
        if (autoOpen) {
            picking = true
            onAutoOpened()
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        val shown = if (date.isEmpty()) "$label: chưa chọn" else "$label: ${LedgerStore.displayDate(date)}"
        DsButton(shown, accent, palette, Modifier.weight(1f), inPopup = inPopup, icon = Icons.Default.DateRange) { picking = true }
        if (date.isNotEmpty()) DsButton("×", accent, palette, inPopup = inPopup) { onChange("") }
    }
    if (picking) {
        val parts = date.ifEmpty { LedgerStore.todayKey() }.split('-').map { it.toIntOrNull() ?: 1 }
        LiquidGlassDialog(palette = palette, onDismissRequest = { picking = false }) {
            GlassDatePickerContent(
                palette = palette,
                accent = accent,
                year = parts[0],
                month = parts[1],
                day = parts[2],
                title = label,
                onCancel = { picking = false },
                onConfirm = { y, m, d ->
                    onChange("%04d-%02d-%02d".format(java.util.Locale.US, y, m, d))
                    picking = false
                }
            )
        }
    }
}
