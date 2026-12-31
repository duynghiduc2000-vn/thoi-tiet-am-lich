package com.mrwind.vn

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.State
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
private const val DLG_BUDGET_TOTAL = 5
private const val DLG_LOCK = 6
private const val DLG_PIN_SET = 7
private const val DLG_FORGOT = 8

/** Số giao dịch hiện sẵn trước khi bấm "Xem thêm". */
private const val LIST_PREVIEW = 8

private data class LedgerBudgetEditorRequest(
    val existing: LedgerBudget?,
    /** Bản đang soạn dở (khi bấm "Chỉnh lại" sau cảnh báo tổng ngân sách). */
    val draft: LedgerBudget?
)

private fun money(v: Long): String = LedgerStore.formatMoney(v)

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
    var budgets by remember { mutableStateOf(LedgerStore.budgets(appContext)) }
    var month by rememberSaveable { mutableStateOf(LedgerStore.currentMonthKey()) }
    var entries by remember { mutableStateOf<List<LedgerEntry>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<LedgerEditorRequest?>(null) }
    var budgetEditor by remember { mutableStateOf<LedgerBudgetEditorRequest?>(null) }
    var pendingBudget by remember { mutableStateOf<LedgerBudget?>(null) }
    var alert by remember { mutableStateOf<LedgerBudgetAlert?>(null) }
    var budgetOpen by rememberSaveable { mutableStateOf(false) }
    var statsOpen by rememberSaveable { mutableStateOf(false) }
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

    // Tóm tắt hiện ngay cả khi mục đang thu gọn, để không bỏ sót ngân sách sắp hết / đã vượt.
    val overCount = budgets.count { ledgerBudgetSpent(it, entries) > it.limit }
    val nearCount = budgets.count {
        val sp = ledgerBudgetSpent(it, entries)
        sp <= it.limit && sp * 100 >= it.limit * 80
    }
    val budgetSummary = when {
        budgets.isEmpty() -> "Chưa đặt ngân sách"
        overCount > 0 || nearCount > 0 -> listOfNotNull(
            if (overCount > 0) "$overCount vượt" else null,
            if (nearCount > 0) "$nearCount sắp hết" else null
        ).joinToString(", ")
        else -> "${budgets.size} mục, ổn"
    }
    val budgetDot: Color? = when {
        overCount > 0 -> expenseColor
        nearCount > 0 -> warnColor
        budgets.isNotEmpty() -> incomeColor
        else -> null
    }
    val topCategory = entries.filter { !it.isIncome }
        .groupBy { it.category }
        .map { (cat, list) -> cat to list.sumOf { it.amount } }
        .maxByOrNull { it.second }
    val statsSummary = if (topCategory == null || expenseTotal <= 0L) {
        "Chưa có khoản chi"
    } else {
        "Chi nhiều nhất: ${LedgerCategories.label(topCategory.first, false)} ${(topCategory.second * 100 / expenseTotal).toInt()}%"
    }

    fun commitBudget(b: LedgerBudget) {
        LedgerStore.upsertBudget(appContext, b)
        budgets = LedgerStore.budgets(appContext)
        budgetEditor = null
        pendingBudget = null
        dialog = DLG_NONE
    }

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
                    .glassPanelSurface(palette, accent, RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                Text("Số dư tháng", fontSize = 12.sp, color = palette.textSecondary)
                Text(
                    money(balance),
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
                            money(incomeTotal),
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
                            money(expenseTotal),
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

            // ----- Ngân sách (thu gọn, chạm để mở) -----
            LedgerSectionHeader(
                title = "Ngân sách",
                summary = budgetSummary,
                dot = budgetDot,
                open = budgetOpen,
                palette = palette,
                accent = accent
            ) { budgetOpen = !budgetOpen }
            AnimatedVisibility(visible = budgetOpen) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                ) {
                    if (budgets.isNotEmpty()) {
                        val totalLimit = budgets.sumOf { it.limit }
                        Text(
                            if (incomeTotal > 0) "Tổng ngân sách ${money(totalLimit)} · thu tháng này ${money(incomeTotal)}"
                            else "Tổng ngân sách ${money(totalLimit)}",
                            fontSize = 12.sp,
                            color = if (incomeTotal > 0 && totalLimit > incomeTotal) warnColor else palette.textSecondary
                        )
                    }
                    budgets.forEach { b ->
                        val spent = ledgerBudgetSpent(b, entries)
                        val frac = (spent.toDouble() / b.limit.toDouble()).toFloat()
                        val barColor = when {
                            spent > b.limit -> expenseColor
                            frac >= 0.8f -> warnColor
                            else -> accent
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { budgetEditor = LedgerBudgetEditorRequest(b, null) }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    b.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    if (spent > b.limit) "Vượt" else "${(frac * 100).toInt()}%",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            LedgerBar(frac, barColor, palette)
                            Text(
                                if (spent <= b.limit) {
                                    "Đã chi ${money(spent)} / ${money(b.limit)} · còn ${money(b.limit - spent)}"
                                } else {
                                    "Đã chi ${money(spent)} / ${money(b.limit)} · vượt ${money(spent - b.limit)}"
                                },
                                fontSize = 12.sp,
                                color = if (spent > b.limit) expenseColor else palette.textSecondary
                            )
                        }
                    }
                    if (budgets.isEmpty()) {
                        Text(
                            "Tạo ngân sách cho từng mục đích như Ăn uống, Du lịch... Mỗi ngân sách có hạn mức riêng và tính theo các danh mục chi bạn chọn.",
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    } else {
                        Text("Chạm vào một ngân sách để sửa.", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    if (budgets.size < LedgerStore.MAX_BUDGETS) {
                        LPill("+ Thêm ngân sách", accent, palette, Modifier.fillMaxWidth(), solid = true) {
                            budgetEditor = LedgerBudgetEditorRequest(null, null)
                        }
                    }
                }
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
                            (if (dayNet > 0) "+" else if (dayNet < 0) "-" else "") + money(abs(dayNet)),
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
                                (if (e.isIncome) "+" else "-") + money(e.amount),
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

            // ----- Thống kê (thu gọn, chạm để mở) -----
            LedgerSectionHeader(
                title = "Thống kê",
                summary = statsSummary,
                dot = null,
                open = statsOpen,
                palette = palette,
                accent = accent
            ) { statsOpen = !statsOpen }
            AnimatedVisibility(visible = statsOpen) {
                LedgerStats(
                    entries = entries,
                    expenseTotal = expenseTotal,
                    month = month,
                    monthExpenses = monthExpenses,
                    accent = accent,
                    palette = palette
                )
            }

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
            text = "Để mở lại sổ, app sẽ xóa toàn bộ giao dịch, ngân sách và mã PIN trên máy này. " +
                "Bạn vẫn có thể khôi phục từ file sao lưu nếu đã sao lưu trước đó.",
            confirmLabel = "Xóa và mở lại",
            onConfirm = {
                LedgerStore.wipe(appContext)
                hasPin = false
                bioOn = false
                budgets = emptyList()
                unlocked = true
                reload++
                dialog = DLG_NONE
            },
            onCancel = { dialog = DLG_NONE }
        )

        DLG_BUDGET_TOTAL -> pendingBudget?.let { p ->
            val total = (budgets.filter { it.id != p.id } + p).sumOf { it.limit }
            val backToEditor = {
                budgetEditor = LedgerBudgetEditorRequest(budgets.firstOrNull { it.id == p.id }, p)
                dialog = DLG_NONE
            }
            LedgerNoticeDialog(
                palette = palette,
                accent = accent,
                title = "Tổng ngân sách vượt thu nhập",
                text = "Tổng các ngân sách sau khi lưu là ${money(total)}, cao hơn thu nhập " +
                    "${LedgerStore.monthLabel(month).lowercase(Locale.ROOT)} (${money(incomeTotal)}) là " +
                    "${money(total - incomeTotal)}. Bạn nên giảm bớt hạn mức hoặc ghi thêm khoản thu.",
                primaryLabel = "Chỉnh lại",
                onPrimary = backToEditor,
                secondaryLabel = "Vẫn lưu",
                onSecondary = { commitBudget(p) },
                onDismiss = backToEditor
            )
        }
    }

    budgetEditor?.let { req ->
        LedgerBudgetEditorDialog(
            palette = palette,
            accent = accent,
            request = req,
            others = budgets,
            onSave = { b ->
                val total = (budgets.filter { it.id != b.id } + b).sumOf { it.limit }
                if (incomeTotal > 0 && total > incomeTotal) {
                    pendingBudget = b
                    budgetEditor = null
                    dialog = DLG_BUDGET_TOTAL
                } else {
                    commitBudget(b)
                }
            },
            onDelete = { id ->
                LedgerStore.deleteBudget(appContext, id)
                budgets = LedgerStore.budgets(appContext)
                budgetEditor = null
            },
            onCategoriesChanged = { budgets = LedgerStore.budgets(appContext) },
            onCancel = { budgetEditor = null }
        )
    }

    alert?.let { a ->
        LedgerNoticeDialog(
            palette = palette,
            accent = accent,
            title = "Đã vượt ngân sách ${a.name}",
            text = "Tổng chi của ngân sách ${a.name} tháng này là ${money(a.spent)}, vượt hạn mức " +
                "${money(a.limit)} là ${money(a.spent - a.limit)}.",
            primaryLabel = "Đã hiểu",
            onPrimary = { alert = null },
            secondaryLabel = null,
            onSecondary = null,
            onDismiss = { alert = null }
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
                    // Khoản chi vừa ghi có làm vượt (hoặc chạm 80%) ngân sách nào không?
                    if (!entry.isIncome) {
                        val monthEntries = LedgerStore.loadMonth(appContext, entry.date.take(7))
                        val a = ledgerBudgetAlert(budgets, monthEntries, entry, req.entry)
                        if (a != null) {
                            if (a.over) {
                                alert = a
                            } else {
                                Toast.makeText(
                                    appContext,
                                    "Ngân sách ${a.name} đã dùng ${(a.spent * 100 / a.limit).toInt()}%",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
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
            onCategoriesChanged = { budgets = LedgerStore.budgets(appContext) },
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

/** Chip danh mục: chạm để chọn, ấn giữ để bật chế độ xóa. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LCatChip(
    text: String,
    accent: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    GlassPillButton(
        onClick = {},
        accentColor = accent,
        palette = palette,
        modifier = modifier
            .heightIn(min = 44.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        style = if (solid) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
        cornerRadius = 14.dp,
        interactive = false
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            color = if (solid) palette.onAccentText else palette.popupTextPrimary
        )
    }
}

/**
 * Ô chip có chế độ xóa: khi [editing] và [deletable] thì rung nhẹ liên tục và hiện nút × ở góc;
 * bấm × thì chip tan biến rồi mới gọi [onRemoved]. [content] nhận cờ "đang tan biến" để chặn thao tác.
 */
@Composable
private fun RowScope.LEditableChip(
    editing: Boolean,
    deletable: Boolean,
    seed: Int,
    dimmed: Boolean = false,
    onRemoved: () -> Unit,
    content: @Composable (vanishing: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var vanishing by remember { mutableStateOf(false) }
    val vanish by animateFloatAsState(
        targetValue = if (vanishing) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = FastOutLinearInEasing),
        label = "chipVanish",
        finishedListener = { if (vanishing) onRemoved() }
    )
    // Rung nhẹ liên tục (mỗi chip lệch pha một chút cho tự nhiên).
    val wiggle: State<Float> = if (editing && deletable && !vanishing) {
        val sd = seed and 0x7fffffff
        rememberInfiniteTransition(label = "chipWiggle").animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 120 + sd % 40, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(sd % 240, StartOffsetType.FastForward)
            ),
            label = "chipWiggleAngle"
        )
    } else {
        rememberUpdatedState(0f)
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .alpha(if (dimmed) 0.4f else 1f)
            .graphicsLayer {
                val sc = 1f - 0.4f * vanish
                rotationZ = wiggle.value + 12f * vanish
                scaleX = sc
                scaleY = sc
                alpha = 1f - vanish
            }
    ) {
        content(vanishing)
        if (editing && deletable) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5484D))
                    .clickable(enabled = !vanishing) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vanishing = true
                    }
            ) {
                Text("×", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        }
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
                "Đặt ngân sách cho từng mục đích (Ăn uống, Du lịch...). App báo khi tổng ngân sách vượt thu nhập hoặc một khoản chi làm vượt hạn mức.",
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

// ---------------------------------------------------------------- mục thu gọn / mở ra

@Composable
private fun LedgerSectionHeader(
    title: String,
    summary: String,
    dot: Color?,
    open: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onToggle: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .glassHeaderSurface(palette, accent, open, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable { onToggle() }
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        if (dot != null) {
            Text("●", fontSize = 12.sp, color = dot)
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text(
                summary,
                fontSize = 12.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(if (open) "▴" else "▾", fontSize = 16.sp, color = palette.textSecondary)
    }
}

// ---------------------------------------------------------------- pop-up thông báo (cảnh báo ngân sách)

@Composable
private fun LedgerNoticeDialog(
    palette: AdaptivePalette,
    accent: Color,
    title: String,
    text: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String?,
    onSecondary: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.popupTextPrimary)
            Text(text, fontSize = 13.sp, color = palette.popupTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (secondaryLabel != null && onSecondary != null) {
                    GlassPopupOutlinedButton(
                        onClick = onSecondary,
                        palette = palette,
                        accentColor = accent,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(secondaryLabel, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                GlassPopupFilledButton(
                    onClick = onPrimary,
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- pop-up thêm / sửa ngân sách

@Composable
private fun LedgerBudgetEditorDialog(
    palette: AdaptivePalette,
    accent: Color,
    request: LedgerBudgetEditorRequest,
    others: List<LedgerBudget>,
    onSave: (LedgerBudget) -> Unit,
    onDelete: (String) -> Unit,
    onCategoriesChanged: () -> Unit,
    onCancel: () -> Unit
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var editChips by remember { mutableStateOf(false) }
    var showAddCat by remember { mutableStateOf(false) }
    // Chip "Khác": mốc lần chạm trước (để nhận chạm 2 lần) và lựa chọn trước đó (để trả lại)
    var otherTapAt by remember { mutableLongStateOf(0L) }
    var catsBeforeOther by remember { mutableStateOf(emptySet<String>()) }
    val base = request.draft ?: request.existing
    val newId = remember { UUID.randomUUID().toString() }
    val id = base?.id ?: newId
    var name by remember { mutableStateOf(base?.name ?: "") }
    var limitText by remember { mutableStateOf(base?.limit?.toString() ?: "") }
    var cats by remember { mutableStateOf(base?.categories ?: emptySet<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val limit = limitText.toLongOrNull() ?: 0L
    val taken = others.filter { it.id != id }.flatMap { it.categories }.toSet()

    // Vuốt back / chạm ra ngoài pop-up: đang ở chế độ xóa thì chỉ thoát chế độ xóa, chưa đóng pop-up.
    LiquidGlassDialog(
        palette = palette,
        onDismissRequest = { if (editChips) editChips = false else onCancel() }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 620.dp)
                // Chạm vào chỗ trống trong pop-up (không trúng nút nào) cũng thoát chế độ xóa.
                .pointerInput(editChips) {
                    detectTapGestures { if (editChips) editChips = false }
                }
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(
                if (request.existing != null) "Sửa ngân sách" else "Thêm ngân sách",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            GlassInputField(
                value = name,
                onValueChange = {
                    name = it.take(LedgerStore.MAX_BUDGET_NAME)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Tên ngân sách (ví dụ: Du lịch)", color = palette.popupTextSecondary) },
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) editChips = false }
            )
            GlassInputField(
                value = limitText,
                onValueChange = {
                    limitText = it.filter { ch -> ch.isDigit() }.take(12)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Hạn mức mỗi tháng (đồng)", color = palette.popupTextSecondary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) editChips = false }
            )
            if (limit > 0) {
                Text("= ${money(limit)} mỗi tháng", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
            }

            Text(
                if (taken.isEmpty()) "Danh mục chi được tính vào ngân sách này:"
                else "Danh mục chi được tính vào ngân sách này (danh mục mờ đã thuộc ngân sách khác):",
                fontSize = 12.sp,
                color = palette.popupTextSecondary
            )
            Text("Chạm 2 lần vào Khác để thêm mục mới.", fontSize = 12.sp, color = palette.popupTextSecondary)
            if (editChips) {
                Text(
                    "Chạm dấu × để xóa danh mục. Chạm chỗ khác hoặc vuốt back để thoát.",
                    fontSize = 11.sp,
                    color = palette.popupTextSecondary
                )
            }
            // Khu vực chip: nhiều chip thì kéo lên/xuống trong khung này.
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 232.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                LedgerCategories.EXPENSE.chunked(3).forEach { rowCats ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowCats.forEach { cat ->
                            key(cat.id) {
                                val isTaken = cat.id in taken
                                val selected = cat.id in cats
                                val isOther = cat.id == "other"
                                LEditableChip(
                                    editing = editChips,
                                    deletable = !isOther,
                                    seed = cat.id.hashCode(),
                                    dimmed = isTaken && !editChips,
                                    onRemoved = {
                                        LedgerStore.removeExpenseCategory(ctx, cat.id)
                                        cats = cats - cat.id
                                        onCategoriesChanged()
                                    }
                                ) { vanishing ->
                                    LCatChip(
                                        cat.label, accent, palette, Modifier.fillMaxWidth(),
                                        solid = selected && !editChips,
                                        onClick = {
                                            when {
                                                vanishing -> Unit
                                                editChips -> editChips = false
                                                isOther -> {
                                                    // Chạm 1 lần = bật / tắt "Khác"; chạm nhanh 2 lần = thêm danh mục mới
                                                    val now = SystemClock.elapsedRealtime()
                                                    if (now - otherTapAt <= ViewConfiguration.getDoubleTapTimeout()) {
                                                        otherTapAt = 0L
                                                        cats = catsBeforeOther
                                                        if (LedgerCategories.EXPENSE.size >= LedgerCategories.MAX_EXPENSE_CHIPS) {
                                                            error = "Đã đủ ${LedgerCategories.MAX_EXPENSE_CHIPS} danh mục, hãy xóa bớt"
                                                        } else {
                                                            showAddCat = true
                                                        }
                                                    } else {
                                                        otherTapAt = now
                                                        catsBeforeOther = cats
                                                        if (!isTaken) {
                                                            cats = if (selected) cats - cat.id else cats + cat.id
                                                            error = null
                                                        }
                                                    }
                                                }
                                                isTaken -> Unit
                                                else -> {
                                                    cats = if (selected) cats - cat.id else cats + cat.id
                                                    error = null
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            editChips = true
                                        }
                                    )
                                }
                            }
                        }
                        repeat(3 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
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
                        when {
                            name.isBlank() -> error = "Nhập tên ngân sách"
                            limit !in 1..LedgerStore.MAX_AMOUNT -> error = "Nhập hạn mức lớn hơn 0"
                            cats.isEmpty() -> error = "Chọn ít nhất 1 danh mục"
                            else -> onSave(LedgerBudget(id, name.trim(), limit, cats))
                        }
                    },
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }

            if (request.existing != null) {
                GlassPopupOutlinedButton(
                    onClick = {
                        if (!confirmDelete) confirmDelete = true else onDelete(id)
                    },
                    palette = palette,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(
                        if (confirmDelete) "Chạm lần nữa để xóa" else "Xóa ngân sách",
                        color = if (confirmDelete) Color(0xFFE5484D) else palette.popupTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showAddCat) {
        LedgerAddCategoryDialog(
            palette = palette,
            accent = accent,
            onSave = { label ->
                val err = LedgerStore.addExpenseCategory(ctx, label)
                if (err == null) {
                    showAddCat = false
                    onCategoriesChanged()
                }
                err
            },
            onCancel = { showAddCat = false }
        )
    }
}

// ---------------------------------------------------------------- pop-up nhập tên danh mục chi mới

@Composable
private fun LedgerAddCategoryDialog(
    palette: AdaptivePalette,
    accent: Color,
    onSave: (String) -> String?,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    LiquidGlassDialog(palette = palette, onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                "Nhập tên Danh mục chi mới",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.popupTextPrimary
            )
            GlassInputField(
                value = name,
                onValueChange = {
                    name = it.take(LedgerCategories.MAX_CUSTOM_LEN)
                    error = null
                },
                accentColor = accent,
                palette = palette,
                inPopup = true,
                singleLine = true,
                label = { Text("Tên danh mục (tối đa ${LedgerCategories.MAX_CUSTOM_LEN} ký tự)", color = palette.popupTextSecondary) },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${name.length}/${LedgerCategories.MAX_CUSTOM_LEN}",
                fontSize = 11.sp,
                color = palette.popupTextSecondary,
                modifier = Modifier.align(Alignment.End)
            )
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
                    onClick = { error = onSave(name) },
                    palette = palette,
                    containerColor = accent,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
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
    onCategoriesChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val editing = request.entry
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var editChips by remember { mutableStateOf(false) }
    var showAddCat by remember { mutableStateOf(false) }
    // Chip "Khác": mốc lần chạm trước (để nhận chạm 2 lần) và danh mục đang chọn trước đó (để trả lại)
    var otherTapAt by remember { mutableLongStateOf(0L) }
    var categoryBeforeOther by remember { mutableStateOf("") }

    var isIncome by remember { mutableStateOf(editing?.isIncome ?: request.income) }
    var amountText by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var category by remember {
        mutableStateOf(
            // Giao dịch mới không chọn sẵn chip ("" = chưa chọn), trừ nút tắt như "Ghi lương"
            editing?.category ?: request.category ?: ""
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
        // Đổi qua lại Chi / Thu thì bỏ chọn chip, không tự chọn chip nào
        if (income != isIncome) category = ""
        isIncome = income
        editChips = false
        otherTapAt = 0L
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
            category = category.ifEmpty { "other" }, // chưa chọn chip thì tính là "Khác"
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

    // Vuốt back / chạm ra ngoài pop-up: đang ở chế độ xóa thì chỉ thoát chế độ xóa, chưa đóng pop-up.
    LiquidGlassDialog(
        palette = palette,
        onDismissRequest = { if (editChips) editChips = false else onDismiss() }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = 620.dp)
                // Chạm vào chỗ trống trong pop-up (không trúng nút nào) cũng thoát chế độ xóa.
                .pointerInput(editChips) {
                    detectTapGestures { if (editChips) editChips = false }
                }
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
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) editChips = false }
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

            Text(
                if (isIncome) "Danh mục" else "Danh mục (chạm 2 lần vào Khác để thêm mục mới, ấn giữ để xóa)",
                fontSize = 12.sp,
                color = palette.popupTextSecondary
            )
            if (editChips && !isIncome) {
                Text(
                    "Chạm dấu × để xóa danh mục. Chạm chỗ khác hoặc vuốt back để thoát.",
                    fontSize = 11.sp,
                    color = palette.popupTextSecondary
                )
            }
            // Danh mục chi có thể nhiều: kéo lên/xuống trong khung này.
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 232.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                LedgerCategories.list(isIncome).chunked(3).forEach { rowCats ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowCats.forEach { cat ->
                            key(cat.id) {
                                if (isIncome) {
                                    LPill(cat.label, accent, palette, Modifier.weight(1f), solid = cat.id == category, inPopup = true) {
                                        category = cat.id
                                    }
                                } else {
                                    val isOther = cat.id == "other"
                                    LEditableChip(
                                        editing = editChips,
                                        deletable = !isOther,
                                        seed = cat.id.hashCode(),
                                        onRemoved = {
                                            LedgerStore.removeExpenseCategory(ctx, cat.id)
                                            if (category == cat.id) category = "other"
                                            onCategoriesChanged()
                                        }
                                    ) { vanishing ->
                                        LCatChip(
                                            cat.label, accent, palette, Modifier.fillMaxWidth(),
                                            solid = cat.id == category && !editChips,
                                            onClick = {
                                                when {
                                                    vanishing -> Unit
                                                    editChips -> editChips = false
                                                    isOther -> {
                                                        // Chạm 1 lần = chọn "Khác"; chạm nhanh 2 lần = thêm danh mục mới
                                                        val now = SystemClock.elapsedRealtime()
                                                        if (now - otherTapAt <= ViewConfiguration.getDoubleTapTimeout()) {
                                                            otherTapAt = 0L
                                                            category = categoryBeforeOther
                                                            if (LedgerCategories.EXPENSE.size >= LedgerCategories.MAX_EXPENSE_CHIPS) {
                                                                category = cat.id
                                                                error = "Đã đủ ${LedgerCategories.MAX_EXPENSE_CHIPS} danh mục, hãy xóa bớt"
                                                            } else {
                                                                showAddCat = true
                                                            }
                                                        } else {
                                                            otherTapAt = now
                                                            categoryBeforeOther = category
                                                            category = cat.id
                                                        }
                                                    }
                                                    else -> category = cat.id
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                editChips = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                    }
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
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) editChips = false }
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

    if (showAddCat) {
        LedgerAddCategoryDialog(
            palette = palette,
            accent = accent,
            onSave = { label ->
                val err = LedgerStore.addExpenseCategory(ctx, label)
                if (err == null) {
                    showAddCat = false
                    onCategoriesChanged()
                }
                err
            },
            onCancel = { showAddCat = false }
        )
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

/** Sắc độ vàng nâu hợp với giao diện app: mục chi lớn nhất đậm/sáng nhất. */
private fun donutColors(dark: Boolean): List<Color> =
    if (dark) listOf(Color(0xFFFCD34D), Color(0xFFE0AE3F), Color(0xFFB98A32), Color(0xFF8F6A2A))
    else listOf(Color(0xFF7A4E00), Color(0xFFA8700F), Color(0xFFD09A2A), Color(0xFFE8C04A))

private fun donutOther(dark: Boolean): Color = if (dark) Color(0xFF6B5A3A) else Color(0xFFC9B98A)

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
    val colors = donutColors(palette.isDark)
    val otherColor = donutOther(palette.isDark)
    val hasMonths = monthExpenses.size == 4 && monthExpenses.any { it > 0 }
    if (sums.isEmpty() && !hasMonths) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (sums.isNotEmpty() && expenseTotal > 0) {
            val slices = ArrayList<LedgerSlice>()
            sums.take(4).forEachIndexed { i, (cat, sum) ->
                slices.add(LedgerSlice(LedgerCategories.label(cat, false), sum, colors[i]))
            }
            val rest = sums.drop(4).sumOf { it.second }
            if (rest > 0) slices.add(LedgerSlice("Khác", rest, otherColor))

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
