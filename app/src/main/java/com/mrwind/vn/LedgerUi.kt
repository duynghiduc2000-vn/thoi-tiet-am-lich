package com.mrwind.vn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

// =====================================================================================
//  SỔ THU CHI - GIAO DIỆN
//  Một thẻ trong tab Nhắc nhở. Chỉ cần gọi LedgerCardContent(...) bên trong
//  CollapsibleSectionCard (xem ledger-changes.patch). Thẻ tự quản lý toàn bộ trạng thái.
// =====================================================================================

private const val DLG_NONE = 0
private const val DLG_GUIDE = 1
private const val DLG_PAYDAY_FIRST = 2
private const val DLG_PAYDAY_EDIT = 3
private const val DLG_CLOSE = 4
private const val DLG_BUDGET = 5
private const val DLG_LOCK = 6
private const val DLG_PIN_SET = 7
private const val DLG_FORGOT = 8

/** Số giao dịch hiện sẵn trước khi bấm "Xem thêm". */
private const val LIST_PREVIEW = 8

private data class LedgerEditorRequest(
    val entry: LedgerEntry?,
    val income: Boolean,
    val category: String?
)

@Composable
internal fun LedgerCardContent(accent: Color, palette: AdaptivePalette) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val scope = rememberCoroutineScope()

    var closed by remember { mutableStateOf(LedgerStore.isClosed(appContext)) }
    var payday by remember { mutableIntStateOf(LedgerStore.payday(appContext)) }
    var budget by remember { mutableLongStateOf(LedgerStore.budget(appContext)) }
    var month by rememberSaveable { mutableStateOf(LedgerStore.currentMonthKey()) }
    var entries by remember { mutableStateOf<List<LedgerEntry>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<LedgerEditorRequest?>(null) }
    var hasPin by remember { mutableStateOf(LedgerStore.hasPin(appContext)) }
    var bioOn by remember { mutableStateOf(LedgerStore.isBioOn(appContext)) }
    // Mở khóa chỉ có hiệu lực khi thẻ còn mở: thu gọn thẻ là khóa lại.
    var unlocked by remember { mutableStateOf(false) }
    var monthExpenses by remember { mutableStateOf<List<Long>>(emptyList()) }
    val bioReady = remember { DiaryBiometric.isAvailable(appContext) }

    // Lần đầu mở sổ: hướng dẫn -> hỏi ngày nhận lương
    var dialog by remember {
        mutableIntStateOf(
            if (!LedgerStore.isOnboarded(appContext) && !LedgerStore.isClosed(appContext)) DLG_GUIDE else DLG_NONE
        )
    }

    LaunchedEffect(month, reload) {
        entries = LedgerStore.loadMonth(appContext, month)
        monthExpenses = LedgerStore.monthExpenseTotals(
            appContext, (-3..0).map { LedgerStore.shiftMonth(month, it) }
        )
    }

    val currentMonth = LedgerStore.currentMonthKey()
    val incomeTotal = entries.filter { it.isIncome }.sumOf { it.amount }
    val expenseTotal = entries.filter { !it.isIncome }.sumOf { it.amount }
    val balance = incomeTotal - expenseTotal

    val incomeColor = if (palette.isDark) Color(0xFF4ADBB5) else Color(0xFF0B7A5A)
    val expenseColor = if (palette.isDark) Color(0xFFFF8E80) else Color(0xFFC62828)
    val warnColor = if (palette.isDark) Color(0xFFF2B84B) else Color(0xFFB26A00)

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (closed) {
            Text(
                "Sổ thu chi đang đóng. Dữ liệu vẫn được giữ nguyên, app tạm ngừng nhắc ngày nhận lương.",
                fontSize = 13.sp,
                color = palette.textSecondary
            )
            LPill(
                text = "Mở lại sổ",
                accent = accent,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                solid = true
            ) {
                LedgerStore.setClosed(appContext, false)
                closed = false
                if (!LedgerStore.isOnboarded(appContext)) dialog = DLG_GUIDE
            }
        } else if (hasPin && !unlocked) {
            LedgerLockScreen(
                palette = palette,
                accent = accent,
                canUseBio = bioReady && bioOn,
                onUnlocked = { unlocked = true },
                onForgot = { dialog = DLG_FORGOT }
            )
        } else {
            // ----- Nhắc ngày lương ngay trong thẻ -----
            val paydayBanner = month == currentMonth &&
                LedgerPayday.isPaydayToday(appContext) &&
                entries.none { it.isIncome && it.category == "salary" }
            if (paydayBanner) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(12.dp)
                ) {
                    Text(
                        "💰 Hôm nay là ngày nhận lương. Ghi nguồn thu nhé!",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    LPill("Ghi lương", accent, palette, solid = true) {
                        editor = LedgerEditorRequest(null, true, "salary")
                    }
                }
            }

            // ----- Chọn tháng -----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LPill("‹", accent, palette, Modifier.width(52.dp)) {
                    month = LedgerStore.shiftMonth(month, -1)
                    showAll = false
                }
                Text(
                    LedgerStore.monthLabel(month),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                LPill("›", accent, palette, Modifier.width(52.dp), enabled = month < currentMonth) {
                    month = LedgerStore.shiftMonth(month, 1)
                    showAll = false
                }
            }

            // ----- Tổng kết tháng -----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.subtleBg)
                    .padding(14.dp)
            ) {
                Text("Số dư tháng", fontSize = 12.sp, color = palette.textSecondary)
                Text(
                    LedgerStore.formatMoney(balance),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (balance < 0) expenseColor else palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Thu", fontSize = 12.sp, color = palette.textSecondary)
                        Text(
                            LedgerStore.formatMoney(incomeTotal),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = incomeColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Chi", fontSize = 12.sp, color = palette.textSecondary)
                        Text(
                            LedgerStore.formatMoney(expenseTotal),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = expenseColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // ----- Nút thêm -----
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LPill("+ Thu", accent, palette, Modifier.weight(1f), solid = true) {
                    editor = LedgerEditorRequest(null, true, null)
                }
                LPill("+ Chi", accent, palette, Modifier.weight(1f), solid = true) {
                    editor = LedgerEditorRequest(null, false, null)
                }
            }

            // ----- Ngân sách -----
            if (budget > 0) {
                val frac = (expenseTotal.toDouble() / budget.toDouble()).toFloat()
                val barColor = when {
                    frac >= 1f -> expenseColor
                    frac >= 0.8f -> warnColor
                    else -> accent
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Ngân sách tháng · ${(frac * 100).toInt()}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = barColor,
                            modifier = Modifier.weight(1f)
                        )
                        LPill("Sửa", accent, palette, Modifier.width(64.dp)) { dialog = DLG_BUDGET }
                    }
                    LedgerBar(frac, barColor, palette)
                    Text(
                        if (expenseTotal <= budget) {
                            "Đã chi ${LedgerStore.formatMoney(expenseTotal)} / ${LedgerStore.formatMoney(budget)} · còn ${LedgerStore.formatMoney(budget - expenseTotal)}"
                        } else {
                            "Đã chi ${LedgerStore.formatMoney(expenseTotal)} / ${LedgerStore.formatMoney(budget)} · vượt ${LedgerStore.formatMoney(expenseTotal - budget)}"
                        },
                        fontSize = 12.sp,
                        color = if (expenseTotal > budget) expenseColor else palette.textSecondary
                    )
                }
            } else {
                LPill("Đặt ngân sách tháng", accent, palette, Modifier.fillMaxWidth()) { dialog = DLG_BUDGET }
            }

            // ----- Danh sách giao dịch -----
            if (entries.isEmpty()) {
                Text(
                    "Chưa có giao dịch nào trong ${LedgerStore.monthLabel(month).lowercase(Locale.ROOT)}.",
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
            } else {
                val visible = if (showAll) entries else entries.take(LIST_PREVIEW)
                visible.groupBy { it.date }.forEach { (date, list) ->
                    val dayNet = list.sumOf { if (it.isIncome) it.amount else -it.amount }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(
                            LedgerStore.dayHeader(date),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            (if (dayNet > 0) "+" else if (dayNet < 0) "-" else "") + LedgerStore.formatMoney(abs(dayNet)),
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }
                    list.forEach { e ->
                        val label = LedgerCategories.label(e.category, e.isIncome)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { editor = LedgerEditorRequest(e, e.isIncome, null) }
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (e.note.isNotBlank()) e.note else label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (e.note.isNotBlank()) {
                                    Text(label, fontSize = 12.sp, color = palette.textSecondary)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                (if (e.isIncome) "+" else "-") + LedgerStore.formatMoney(e.amount),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (e.isIncome) incomeColor else expenseColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (entries.size > LIST_PREVIEW) {
                    LPill(
                        if (showAll) "Thu gọn" else "Xem thêm (${entries.size - LIST_PREVIEW})",
                        accent, palette, Modifier.fillMaxWidth()
                    ) { showAll = !showAll }
                }
            }

            // ----- Thống kê -----
            LedgerStats(
                entries = entries,
                expenseTotal = expenseTotal,
                month = month,
                monthExpenses = monthExpenses,
                accent = accent,
                palette = palette
            )

            // ----- Cài đặt sổ -----
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                Text(
                    if (payday > 0) "Ngày nhận lương: ngày $payday hằng tháng (nhắc lúc 09:00)" else "Chưa đặt ngày nhận lương",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LPill("Ngày lương", accent, palette, Modifier.weight(1f)) { dialog = DLG_PAYDAY_EDIT }
                    LPill(
                        if (hasPin) "🔒 Khóa: bật" else "Khóa sổ",
                        accent, palette, Modifier.weight(1f)
                    ) { dialog = if (hasPin) DLG_LOCK else DLG_PIN_SET }
                    LPill("Đóng sổ", accent, palette, Modifier.weight(1f)) { dialog = DLG_CLOSE }
                }
            }
        }
    }

    // ================= Các pop-up =================

    when (dialog) {
        DLG_GUIDE -> LedgerGuideDialog(palette, accent) { dialog = DLG_PAYDAY_FIRST }

        DLG_PAYDAY_FIRST -> LedgerPaydayDialog(
            palette = palette,
            accent = accent,
            initial = payday,
            first = true,
            onSave = { d ->
                LedgerStore.setPayday(appContext, d)
                payday = d
                LedgerStore.setOnboarded(appContext)
                dialog = DLG_NONE
            },
            onCancel = {
                LedgerStore.setOnboarded(appContext)
                dialog = DLG_NONE
            },
            onClear = null
        )

        DLG_PAYDAY_EDIT -> LedgerPaydayDialog(
            palette = palette,
            accent = accent,
            initial = payday,
            first = false,
            onSave = { d ->
                LedgerStore.setPayday(appContext, d)
                payday = d
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE },
            onClear = if (payday > 0) {
                {
                    LedgerStore.setPayday(appContext, 0)
                    payday = 0
                    dialog = DLG_NONE
                }
            } else null
        )

        DLG_CLOSE -> LedgerCloseDialog(
            palette = palette,
            accent = accent,
            onConfirm = {
                LedgerStore.setClosed(appContext, true)
                closed = true
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE }
        )

        DLG_LOCK -> LedgerLockMenuDialog(
            palette = palette,
            accent = accent,
            bioReady = bioReady,
            bioOn = bioOn,
            onChangePin = { dialog = DLG_PIN_SET },
            onToggleBio = {
                bioOn = !bioOn
                LedgerStore.setBioOn(appContext, bioOn)
            },
            onRemove = {
                LedgerStore.clearPin(appContext)
                hasPin = false
                bioOn = false
                dialog = DLG_NONE
            },
            onClose = { dialog = DLG_NONE }
        )

        DLG_PIN_SET -> LedgerPinSetDialog(
            palette = palette,
            accent = accent,
            onDone = { pin ->
                LedgerStore.setPin(appContext, pin)
                hasPin = true
                unlocked = true
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE }
        )

        DLG_FORGOT -> LedgerConfirmDialog(
            palette = palette,
            accent = accent,
            title = "Quên mã PIN?",
            text = "Để mở lại sổ, app sẽ xóa toàn bộ giao dịch và mã PIN trên máy này. " +
                "Bạn vẫn có thể khôi phục từ file sao lưu nếu đã sao lưu trước đó.",
            confirmLabel = "Xóa và mở lại",
            onConfirm = {
                LedgerStore.wipe(appContext)
                hasPin = false
                bioOn = false
                budget = 0L
                unlocked = true
                reload++
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE }
        )

        DLG_BUDGET -> LedgerBudgetDialog(
            palette = palette,
            accent = accent,
            initial = budget,
            onSave = { v ->
                LedgerStore.setBudget(appContext, v)
                budget = v
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE }
        )
    }

    editor?.let { req ->
        LedgerEntryDialog(
            palette = palette,
            accent = accent,
            request = req,
            onSave = { entry, previousDate ->
                val ok = LedgerStore.upsert(appContext, entry, previousDate)
                if (ok) {
                    month = entry.date.take(7)
                    reload++
                    editor = null
                }
                ok
            },
            onDelete = { entry ->
                LedgerStore.delete(appContext, entry)
                reload++
                editor = null
            },
            onDismiss = { editor = null }
        )
    }
}

// ---------------------------------------------------------------- thành phần nhỏ

@Composable
private fun LPill(
    text: String,
    accent: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    enabled: Boolean = true,
    inPopup: Boolean = false,
    onClick: () -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        modifier = modifier.heightIn(min = 44.dp),
        style = if (solid) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
        enabled = enabled,
        cornerRadius = 14.dp
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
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
private fun LedgerBar(fraction: Float, color: Color, palette: AdaptivePalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.subtleBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                .fillMaxHeight()
                .background(color)
        )
    }
}

// ---------------------------------------------------------------- pop-up hướng dẫn (lần đầu)

@Composable
private fun LedgerGuideDialog(palette: AdaptivePalette, accent: Color, onOk: () -> Unit) {
    LiquidGlassDialog(
        palette = palette,
        onDismissRequest = {},
        dismissOnBackPress = false,
        dismissOnClickOutside = false
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                "📒 Sổ thu chi",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            Text(
                "Cách dùng nhanh:",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.popupTextPrimary
            )
            listOf(
                "Bấm + Thu hoặc + Chi để ghi một khoản: nhập số tiền, chọn danh mục, ngày và ghi chú.",
                "Chạm vào một khoản trong danh sách để sửa hoặc xóa.",
                "Đặt ngân sách tháng để theo dõi mức chi, app đổi màu khi gần hết hoặc vượt hạn mức.",
                "Lắc lì xì dịp Tết xong có thể ghi thẳng vào sổ: nhận thì ghi thu, tặng người khác thì ghi chi.",
                "Cuối thẻ có Ngày lương, Khóa sổ (PIN 4 số hoặc vân tay) và Đóng sổ (tạm ngừng nhắc lương, dữ liệu vẫn được giữ).",
                "Dữ liệu chỉ nằm trên máy này và được đưa vào file sao lưu của app."
            ).forEach {
                Text("• $it", fontSize = 13.sp, color = palette.popupTextSecondary)
            }
            Spacer(Modifier.height(4.dp))
            GlassPopupFilledButton(
                onClick = onOk,
                palette = palette,
                containerColor = accent,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ---------------------------------------------------------------- pop-up ngày nhận lương

@Composable
private fun LedgerPaydayDialog(
    palette: AdaptivePalette,
    accent: Color,
    initial: Int,
    first: Boolean,
    onSave: (Int) -> Unit,
    onCancel: () -> Unit,
    onClear: (() -> Unit)?
) {
    var text by remember { mutableStateOf(if (initial > 0) initial.toString() else "") }
    var error by remember { mutableStateOf<String?>(null) }

    LiquidGlassDialog(
        palette = palette,
        onDismissRequest = if (first) ({}) else onCancel,
        dismissOnBackPress = !first,
        dismissOnClickOutside = !first
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                "💰 Bạn nhận lương vào ngày mấy hằng tháng?",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            Text(
                "Nhập số ngày (1 đến 31). Tới ngày đó, nếu sổ thu chi đang mở, app sẽ gửi thông báo lúc 09:00 " +
                    "nhắc bạn ghi nguồn thu. Tháng nào không có ngày đó thì nhắc vào ngày cuối tháng.",
                fontSize = 13.sp,
                color = palette.popupTextSecondary
            )
            GlassInputField(
                value = text,
                onValueChange = {
                    text = it.filter { ch -> ch.isDigit() }.take(2)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Ngày nhận lương", color = palette.popupTextSecondary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFE5484D)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupOutlinedButton(
                    onClick = onCancel,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(if (first) "Để sau" else "Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
                GlassPopupFilledButton(
                    onClick = {
                        val d = text.toIntOrNull()
                        if (d == null || d !in 1..31) error = "Nhập số từ 1 đến 31" else onSave(d)
                    },
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }
            if (onClear != null) {
                GlassPopupOutlinedButton(
                    onClick = onClear,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text("Không nhắc lương nữa", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- pop-up đóng sổ

@Composable
private fun LedgerCloseDialog(
    palette: AdaptivePalette,
    accent: Color,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                "Đóng sổ thu chi?",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            Text(
                "Dữ liệu vẫn được giữ nguyên. App sẽ ngừng nhắc ngày nhận lương và ẩn nút ghi lì xì vào sổ. " +
                    "Bạn có thể mở lại sổ bất cứ lúc nào.",
                fontSize = 13.sp,
                color = palette.popupTextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupOutlinedButton(
                    onClick = onCancel,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
                GlassPopupFilledButton(
                    onClick = onConfirm,
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Đóng sổ", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- pop-up ngân sách

@Composable
private fun LedgerBudgetDialog(
    palette: AdaptivePalette,
    accent: Color,
    initial: Long,
    onSave: (Long) -> Unit,
    onCancel: () -> Unit
) {
    var text by remember { mutableStateOf(if (initial > 0) initial.toString() else "") }
    var error by remember { mutableStateOf<String?>(null) }
    val value = text.toLongOrNull() ?: 0L

    LiquidGlassDialog(palette = palette, onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                "Ngân sách chi mỗi tháng",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            GlassInputField(
                value = text,
                onValueChange = {
                    text = it.filter { ch -> ch.isDigit() }.take(12)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Số tiền (đồng)", color = palette.popupTextSecondary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (value > 0) {
                Text("= ${LedgerStore.formatMoney(value)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
            }
            error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFE5484D)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupOutlinedButton(
                    onClick = onCancel,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
                GlassPopupFilledButton(
                    onClick = {
                        if (value !in 1..LedgerStore.MAX_AMOUNT) error = "Nhập số tiền lớn hơn 0" else onSave(value)
                    },
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }
            if (initial > 0) {
                GlassPopupOutlinedButton(
                    onClick = { onSave(0L) },
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text("Bỏ ngân sách", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- pop-up thêm / sửa giao dịch

@Composable
private fun LedgerEntryDialog(
    palette: AdaptivePalette,
    accent: Color,
    request: LedgerEditorRequest,
    onSave: suspend (LedgerEntry, String?) -> Boolean,
    onDelete: suspend (LedgerEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val editing = request.entry
    val scope = rememberCoroutineScope()

    var isIncome by remember { mutableStateOf(editing?.isIncome ?: request.income) }
    var amountText by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var category by remember {
        mutableStateOf(
            editing?.category ?: request.category ?: if (request.income) "salary" else "food"
        )
    }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var date by remember { mutableStateOf(editing?.date ?: LedgerStore.todayKey()) }
    var showDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val amount = amountText.toLongOrNull() ?: 0L

    fun setType(income: Boolean) {
        isIncome = income
        if (LedgerCategories.list(income).none { it.id == category }) {
            category = if (income) "salary" else "food"
        }
    }

    fun save() {
        if (busy) return
        if (amount !in 1..LedgerStore.MAX_AMOUNT) {
            error = "Nhập số tiền lớn hơn 0"
            return
        }
        busy = true
        val entry = LedgerEntry(
            id = editing?.id ?: UUID.randomUUID().toString(),
            date = date,
            amount = amount,
            isIncome = isIncome,
            category = category,
            note = note.trim(),
            createdAt = editing?.createdAt ?: System.currentTimeMillis()
        )
        scope.launch {
            val ok = onSave(entry, editing?.date)
            if (!ok) {
                busy = false
                error = "Không lưu được, hãy thử lại"
            }
        }
    }

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(
                if (editing != null) "Sửa giao dịch" else "Thêm giao dịch",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LPill("Chi", accent, palette, Modifier.weight(1f), solid = !isIncome, inPopup = true) { setType(false) }
                LPill("Thu", accent, palette, Modifier.weight(1f), solid = isIncome, inPopup = true) { setType(true) }
            }

            GlassInputField(
                value = amountText,
                onValueChange = {
                    amountText = it.filter { ch -> ch.isDigit() }.take(12)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Số tiền (đồng)", color = palette.popupTextSecondary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (amount > 0) {
                Text("= ${LedgerStore.formatMoney(amount)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(10_000L to "+10k", 50_000L to "+50k", 100_000L to "+100k", 500_000L to "+500k").forEach { (v, l) ->
                    LPill(l, accent, palette, Modifier.weight(1f), inPopup = true) {
                        amountText = (amount + v).coerceAtMost(LedgerStore.MAX_AMOUNT).toString()
                        error = null
                    }
                }
            }

            Text("Danh mục", fontSize = 12.sp, color = palette.popupTextSecondary)
            LedgerCategories.list(isIncome).chunked(3).forEach { rowCats ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    rowCats.forEach { cat ->
                        LPill(cat.label, accent, palette, Modifier.weight(1f), solid = cat.id == category, inPopup = true) {
                            category = cat.id
                        }
                    }
                    repeat(3 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            LPill("📅 ${LedgerStore.displayDate(date)}", accent, palette, Modifier.fillMaxWidth(), inPopup = true) {
                showDate = true
            }

            GlassInputField(
                value = note,
                onValueChange = { note = it.take(LedgerStore.MAX_NOTE_LEN) },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Ghi chú (không bắt buộc)", color = palette.popupTextSecondary) },
                modifier = Modifier.fillMaxWidth()
            )

            error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFE5484D)) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupOutlinedButton(
                    onClick = onDismiss,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
                GlassPopupFilledButton(
                    onClick = { save() },
                    palette = palette,
                    containerColor = accent,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }

            if (editing != null) {
                GlassPopupOutlinedButton(
                    onClick = {
                        if (!confirmDelete) {
                            confirmDelete = true
                        } else if (!busy) {
                            busy = true
                            scope.launch { onDelete(editing) }
                        }
                    },
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(
                        if (confirmDelete) "Chạm lần nữa để xóa" else "Xóa giao dịch",
                        color = if (confirmDelete) Color(0xFFE5484D) else palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDate) {
        LiquidGlassDialog(palette = palette, onDismissRequest = { showDate = false }) {
            GlassDatePickerContent(
                palette = palette,
                accent = accent,
                year = date.substring(0, 4).toInt(),
                month = date.substring(5, 7).toInt(),
                day = date.substring(8, 10).toInt(),
                title = "📅 Ngày giao dịch",
                onCancel = { showDate = false },
                onConfirm = { y, m, d ->
                    date = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
                    showDate = false
                }
            )
        }
    }
}

// ---------------------------------------------------------------- thống kê (biểu đồ tròn + 4 tháng)

private val DONUT_COLORS = listOf(
    Color(0xFFF2B84B), Color(0xFF4ADBB5), Color(0xFF6FA8FF), Color(0xFFC39BFF)
)
private val DONUT_OTHER = Color(0xFF8B97A5)

private data class LedgerSlice(val label: String, val sum: Long, val color: Color)

private fun compactMoney(v: Long): String = when {
    v >= 1_000_000L -> {
        val tr = v / 1_000_000.0
        val t = if (tr >= 10) String.format(Locale.US, "%.0f", tr) else String.format(Locale.US, "%.1f", tr)
        t.replace('.', ',').removeSuffix(",0") + "tr"
    }
    v >= 1_000L -> "${v / 1000}k"
    else -> v.toString()
}

@Composable
private fun LedgerStats(
    entries: List<LedgerEntry>,
    expenseTotal: Long,
    month: String,
    monthExpenses: List<Long>,
    accent: Color,
    palette: AdaptivePalette
) {
    val sums = entries.filter { !it.isIncome }
        .groupBy { it.category }
        .map { (cat, list) -> cat to list.sumOf { it.amount } }
        .sortedByDescending { it.second }
    val hasMonths = monthExpenses.size == 4 && monthExpenses.any { it > 0 }
    if (sums.isEmpty() && !hasMonths) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (sums.isNotEmpty() && expenseTotal > 0) {
            val slices = ArrayList<LedgerSlice>()
            sums.take(4).forEachIndexed { i, (cat, sum) ->
                slices.add(LedgerSlice(LedgerCategories.label(cat, false), sum, DONUT_COLORS[i]))
            }
            val rest = sums.drop(4).sumOf { it.second }
            if (rest > 0) slices.add(LedgerSlice("Khác", rest, DONUT_OTHER))

            Text("Chi theo danh mục", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(112.dp)) {
                    Canvas(modifier = Modifier.size(112.dp)) {
                        val stroke = 20.dp.toPx()
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        var start = -90f
                        slices.forEach { sl ->
                            val sweep = 360f * sl.sum.toFloat() / expenseTotal.toFloat()
                            drawArc(
                                color = sl.color,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(stroke / 2f, stroke / 2f),
                                size = arcSize,
                                style = Stroke(width = stroke)
                            )
                            start += sweep
                        }
                    }
                    Text(
                        compactMoney(expenseTotal),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    slices.forEach { sl ->
                        val pct = (sl.sum * 100 / expenseTotal).toInt()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("●", fontSize = 12.sp, color = sl.color)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${sl.label} · $pct%",
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                compactMoney(sl.sum),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (hasMonths) {
            val maxV = (monthExpenses.maxOrNull() ?: 1L).coerceAtLeast(1L)
            Text(
                "Chi 4 tháng gần nhất",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                monthExpenses.forEachIndexed { i, v ->
                    val ym = LedgerStore.shiftMonth(month, i - 3)
                    val barH = (72f * v.toFloat() / maxV.toFloat()).coerceAtLeast(2f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            compactMoney(v),
                            fontSize = 11.sp,
                            color = if (i == 3) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(barH.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (i == 3) accent else accent.copy(alpha = 0.4f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("T${ym.substring(5, 7)}", fontSize = 11.sp, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- khóa sổ

@Composable
private fun LedgerPinPad(
    palette: AdaptivePalette,
    accent: Color,
    value: String,
    inPopup: Boolean,
    onChange: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            (0 until 4).joinToString("   ") { if (it < value.length) "●" else "○" },
            fontSize = 26.sp,
            color = if (inPopup) palette.popupTextPrimary else palette.textPrimary
        )
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "⌫")
        ).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                keys.forEach { k ->
                    if (k.isEmpty()) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        LPill(k, accent, palette, Modifier.weight(1f), inPopup = inPopup) {
                            onChange(if (k == "⌫") value.dropLast(1) else (value + k).take(4))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerLockScreen(
    palette: AdaptivePalette,
    accent: Color,
    canUseBio: Boolean,
    onUnlocked: () -> Unit,
    onForgot: () -> Unit
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun promptBio() {
        DiaryBiometric.authenticate(
            context = context,
            title = "Mở khóa sổ thu chi",
            subtitle = "Dùng vân tay để mở sổ thu chi",
            onSuccess = { onUnlocked() },
            onFailOrCancel = { }
        )
    }

    LaunchedEffect(Unit) { if (canUseBio) promptBio() }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            val err = LedgerStore.verifyPinWithLimit(appContext, pin)
            pin = ""
            if (err == null) onUnlocked() else error = err
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("🔒 Sổ thu chi đang khóa", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        Text("Nhập mã PIN 4 số để mở", fontSize = 13.sp, color = palette.textSecondary)
        LedgerPinPad(palette, accent, pin, inPopup = false) {
            pin = it
            error = null
        }
        error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFE5484D), textAlign = TextAlign.Center) }
        if (canUseBio) {
            LPill("Dùng vân tay", accent, palette, Modifier.fillMaxWidth()) { promptBio() }
        }
        LPill("Quên mã PIN", accent, palette, Modifier.fillMaxWidth()) { onForgot() }
    }
}

@Composable
private fun LedgerPinSetDialog(
    palette: AdaptivePalette,
    accent: Color,
    onDone: (String) -> Unit,
    onCancel: () -> Unit
) {
    var first by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val confirming = first.isNotEmpty()

    LaunchedEffect(pin) {
        if (pin.length == 4) {
            if (!confirming) {
                first = pin
                pin = ""
                error = null
            } else if (pin == first) {
                onDone(pin)
            } else {
                error = "Hai lần nhập chưa khớp, hãy nhập lại từ đầu"
                first = ""
                pin = ""
            }
        }
    }

    LiquidGlassDialog(palette = palette, onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                if (confirming) "Nhập lại mã PIN để xác nhận" else "Đặt mã PIN 4 số cho sổ thu chi",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            if (!confirming) {
                Text(
                    "Mỗi lần mở thẻ Sổ thu chi sẽ phải nhập mã PIN. Mã chỉ lưu trên máy này, không nằm trong file sao lưu.",
                    fontSize = 13.sp,
                    color = palette.popupTextSecondary
                )
            }
            LedgerPinPad(palette, accent, pin, inPopup = true) {
                pin = it
                error = null
            }
            error?.let { Text(it, fontSize = 12.sp, color = Color(0xFFE5484D)) }
            GlassPopupOutlinedButton(
                onClick = onCancel,
                palette = palette,
                accentColor = accent,
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LedgerLockMenuDialog(
    palette: AdaptivePalette,
    accent: Color,
    bioReady: Boolean,
    bioOn: Boolean,
    onChangePin: () -> Unit,
    onToggleBio: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onClose) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                "🔒 Khóa sổ thu chi",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            Text(
                "Sổ đang được khóa bằng mã PIN. Thu gọn thẻ là sổ tự khóa lại.",
                fontSize = 13.sp,
                color = palette.popupTextSecondary
            )
            LPill("Đổi mã PIN", accent, palette, Modifier.fillMaxWidth(), inPopup = true) { onChangePin() }
            if (bioReady) {
                LPill(
                    if (bioOn) "Mở bằng vân tay: Bật" else "Mở bằng vân tay: Tắt",
                    accent, palette, Modifier.fillMaxWidth(), solid = bioOn, inPopup = true
                ) { onToggleBio() }
            }
            LPill("Tắt khóa sổ", accent, palette, Modifier.fillMaxWidth(), inPopup = true) { onRemove() }
            GlassPopupFilledButton(
                onClick = onClose,
                palette = palette,
                containerColor = accent,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Xong", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LedgerConfirmDialog(
    palette: AdaptivePalette,
    accent: Color,
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.popupTextPrimary)
            Text(text, fontSize = 13.sp, color = palette.popupTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupOutlinedButton(
                    onClick = onCancel,
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                }
                GlassPopupFilledButton(
                    onClick = onConfirm,
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
