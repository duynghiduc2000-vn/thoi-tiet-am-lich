package com.mrwind.vn

import android.Manifest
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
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
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        // Hai ô tổng: chạm để chỉ xem một phía, chạm lại để xem cả hai
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(true, false).forEach { lent ->
                val color = if (lent) lentColor(palette) else oweColor(palette)
                val total = debts.filter { it.lent == lent }.sumOf { it.remaining }
                val shape = RoundedCornerShape(18.dp)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(color.copy(alpha = if (filter == lent) 0.30f else 0.14f))
                        .border(if (filter == lent) 2.dp else 1.dp, color, shape)
                        .clickable { filter = if (filter == lent) null else lent }
                        .padding(12.dp)
                ) {
                    Text(if (lent) "⬇ NỢ MÌNH" else "⬆ MÌNH NỢ", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = color)
                    Text(LedgerStore.formatMoney(total), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                    Text(if (lent) "sẽ thu về" else "phải trả", fontSize = 12.sp, color = palette.textSecondary)
                }
            }
        }
        DsButton("+ Thêm khoản nợ", accent, palette, Modifier.fillMaxWidth(), solid = true) {
            editing = Debt("", "", 0L, 0L, filter ?: true, "", "")
        }

        listOf(true, false).filter { filter == null || filter == it }.forEach { lent ->
            val color = if (lent) lentColor(palette) else oweColor(palette)
            val rows = debts.filter { it.lent == lent && !it.done }.sortedBy { it.due.ifEmpty { "9999" } }
            Text(
                if (lent) "Người khác nợ mình (${rows.size})" else "Mình đang nợ (${rows.size})",
                fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color
            )
            if (rows.isEmpty()) Text("Chưa có khoản nào", fontSize = 12.5.sp, color = palette.textSecondary)
            rows.forEach { d -> DebtRow(d, color, palette) { paying = d } }
        }

        val done = debts.filter { it.done && (filter == null || it.lent == filter) }
        if (done.isNotEmpty()) {
            DsButton(if (showDone) "Ẩn khoản đã trả" else "Đã trả xong (${done.size})", accent, palette, Modifier.fillMaxWidth()) {
                showDone = !showDone
            }
            if (showDone) done.forEach { d ->
                DebtRow(d, if (d.lent) lentColor(palette) else oweColor(palette), palette) { paying = d }
            }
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
    val shape = RoundedCornerShape(16.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp)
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
    }
}

@Composable
private fun DebtEditor(d: Debt, accent: Color, palette: AdaptivePalette, onCancel: () -> Unit, onSave: (Debt) -> Unit) {
    var lent by remember { mutableStateOf(d.lent) }
    var name by remember { mutableStateOf(d.name) }
    var amount by remember { mutableStateOf(if (d.amount > 0L) d.amount.toString() else "") }
    var due by remember { mutableStateOf(d.due) }
    var note by remember { mutableStateOf(d.note) }

    DsDialog(palette, if (d.id.isEmpty()) "Thêm khoản nợ" else "Sửa khoản nợ", onCancel) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DsButton("Người ta nợ mình", lentColor(palette), palette, Modifier.weight(1f), solid = lent, inPopup = true) { lent = true }
            DsButton("Mình nợ", oweColor(palette), palette, Modifier.weight(1f), solid = !lent, inPopup = true) { lent = false }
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
        DsButton("Hủy", accent, palette, Modifier.fillMaxWidth(), inPopup = true, onClick = onCancel)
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

    DsDialog(palette, d.name, onClose) {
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
            if (d.lent) DsButton("Gửi tin nhắc nợ", accent, palette, Modifier.fillMaxWidth(), inPopup = true) {
                val due = if (d.due.isEmpty()) "" else " (hẹn ngày ${LedgerStore.displayDate(d.due)})"
                shareText(context, "${d.name} ơi, mình nhắc nhẹ khoản ${LedgerStore.formatMoney(d.remaining)}$due nhé. Cảm ơn nhiều!")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DsButton("Sửa", accent, palette, Modifier.weight(1f), inPopup = true, onClick = onEdit)
            DsButton(if (confirmDelete) "Chắc chắn xóa?" else "Xóa", oweColor(palette), palette, Modifier.weight(1f), inPopup = true) {
                if (confirmDelete) {
                    onDelete()
                } else {
                    confirmDelete = true
                }
            }
        }
        DsButton("Đóng", accent, palette, Modifier.fillMaxWidth(), inPopup = true, onClick = onClose)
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

@Composable
internal fun ShopCardContent(accent: Color, palette: AdaptivePalette) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf(DebtShopStore.lists(app)) }
    var selectedId by remember { mutableStateOf(lists.lastOrNull()?.id ?: "") }
    var creating by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newQty by remember { mutableStateOf("") }
    val askNotify = rememberNotifyPermission()
    val current = lists.firstOrNull { it.id == selectedId }

    LaunchedEffect(selectedId) { confirmDelete = false }

    fun save(all: List<ShopList>) {
        lists = all
        DebtShopStore.saveLists(app, all)
    }
    fun update(l: ShopList) = save(lists.map { if (it.id == l.id) l else it })

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        DsButton("+ Tạo danh sách", accent, palette, Modifier.fillMaxWidth(), solid = true) { creating = true }
        lists.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { l ->
                    DsButton(l.name, accent, palette, Modifier.weight(1f), solid = l.id == selectedId) { selectedId = l.id }
                }
            }
        }

        if (current == null) {
            Text("Chọn mẫu Rằm, Mùng 1, giỗ, Tết hoặc tự tạo danh sách.", fontSize = 13.sp, color = palette.textSecondary)
        } else {
            val bought = current.items.count { it.done }
            val total = current.items.size
            Text("Đã mua $bought/$total món", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
            Box(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.subtleBg)
            ) {
                if (bought > 0) Box(Modifier.fillMaxWidth(bought.toFloat() / total).height(6.dp).background(accent))
            }
            DsDateRow(current.date, "Ngày đi chợ", accent, palette, inPopup = false) {
                update(current.copy(date = it))
                if (it.isNotEmpty()) askNotify()
            }

            current.items.forEachIndexed { i, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable {
                            update(current.copy(items = current.items.mapIndexed { j, x -> if (j == i) x.copy(done = !x.done) else x }))
                        }
                ) {
                    val box = RoundedCornerShape(7.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(24.dp).clip(box)
                            .background(if (item.done) accent else Color.Transparent)
                            .border(2.dp, if (item.done) accent else palette.textSecondary, box)
                    ) {
                        if (item.done) Text("✓", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.onAccentText)
                    }
                    Text(
                        item.name,
                        fontSize = 14.sp,
                        color = if (item.done) palette.textSecondary else palette.textPrimary,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Text(item.qty, fontSize = 12.sp, color = palette.textSecondary)
                    Text(
                        "×", fontSize = 20.sp, color = palette.textSecondary,
                        modifier = Modifier
                            .clickable { update(current.copy(items = current.items.filterIndexed { j, _ -> j != i })) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            DsField(newName, { newName = it.take(40) }, "Thêm món", accent, palette, inPopup = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                DsField(newQty, { newQty = it.take(20) }, "Số lượng", accent, palette, inPopup = false, modifier = Modifier.weight(1f))
                DsButton("Thêm", accent, palette, solid = true) {
                    if (newName.isNotBlank()) {
                        update(current.copy(items = current.items + ShopItem(newName.trim(), newQty.trim(), false)))
                        newName = ""
                        newQty = ""
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DsButton("Chia sẻ", accent, palette, Modifier.weight(1f)) {
                    val body = current.items.filter { !it.done }.joinToString("\n") { "- ${it.name} ${it.qty}".trim() }
                    shareText(context, "${current.name}\n$body")
                }
                DsButton("Mua lại từ đầu", accent, palette, Modifier.weight(1f)) {
                    update(current.copy(items = current.items.map { it.copy(done = false) }))
                }
            }
            if (!LedgerStore.isClosed(app)) {
                DsButton("Lưu chi phí vào Sổ thu chi", accent, palette, Modifier.fillMaxWidth()) { finishing = true }
            }
            DsButton(if (confirmDelete) "Chạm lần nữa để xóa" else "Xóa danh sách", oweColor(palette), palette, Modifier.fillMaxWidth()) {
                if (confirmDelete) {
                    val rest = lists.filterNot { it.id == current.id }
                    save(rest)
                    selectedId = rest.lastOrNull()?.id ?: ""
                } else {
                    confirmDelete = true
                }
            }
        }
    }

    if (creating) {
        var custom by remember { mutableStateOf("") }
        fun create(name: String, items: List<Pair<String, String>>) {
            val l = ShopList(UUID.randomUUID().toString(), name, "", items.map { ShopItem(it.first, it.second, false) })
            save(lists + l)
            selectedId = l.id
            creating = false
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
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DebtShopReminder.ensureScheduled(context.applicationContext)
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
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            color = when {
                solid -> palette.onAccentText
                inPopup -> palette.popupTextPrimary
                else -> palette.textPrimary
            }
        )
    }
}

@Composable
private fun DsDialog(palette: AdaptivePalette, title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.popupTextPrimary)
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
    onChange: (String) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        val shown = if (date.isEmpty()) "📅 $label: chưa chọn" else "📅 $label: ${LedgerStore.displayDate(date)}"
        DsButton(shown, accent, palette, Modifier.weight(1f), inPopup = inPopup) { picking = true }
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
