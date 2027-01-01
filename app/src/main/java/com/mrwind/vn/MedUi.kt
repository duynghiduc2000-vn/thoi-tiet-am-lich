package com.mrwind.vn

import android.widget.Toast
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================================
//  GIAO DIỆN THUỐC VÀ THÓI QUEN
//  - MedHabitCardContent: nội dung thẻ gập trong tab Nhắc nhở (3 tab: Hôm nay / Thuốc / Thói quen).
//  - MedDialog, HabitDialog: thêm / sửa. MedStatsDialog: thống kê 7 ngày.
// =====================================================================================

// Nền tối: giữ màu pastel sáng. Nền sáng: dùng bản xanh/đỏ ĐẬM hơn (tương phản ~4,5:1 trở lên) để chữ dễ đọc.
private val MedDangerDark = Color(0xFFFF8A7A)
private val MedDangerLight = Color(0xFFC62F1F)
private val MedGoodDark = Color(0xFF7FE3C0)
private val MedGoodLight = Color(0xFF0B7A55)

private fun AdaptivePalette.medDanger(): Color = if (isDark) MedDangerDark else MedDangerLight
private fun AdaptivePalette.medGood(): Color = if (isDark) MedGoodDark else MedGoodLight

private val LOW_DAY_OPTIONS = listOf(0, 1, 2, 3, 5, 7)

private fun fmtTimes(times: List<Int>): String =
    if (times.isEmpty()) "không đặt giờ" else times.joinToString(", ") { BillHelper.timeLabel(it) }

// --------------------------------------------------------------------------- thẻ chính

@Composable
internal fun MedHabitCardContent(accent: Color, palette: AdaptivePalette, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val appCtx = remember(ctx) { ctx.applicationContext }

    var tab by rememberSaveable { mutableStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var medDialog by remember { mutableStateOf(false) }
    var editingMed by remember { mutableStateOf<MedItem?>(null) }
    var habitDialog by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var showStats by remember { mutableStateOf(false) }

    val entries = remember(reload) { MedHelper.todayEntries(appCtx) }
    val meds = remember(reload) { MedHelper.loadAll(appCtx) }
    val habits = remember(reload) { HabitHelper.loadAll(appCtx) }

    fun refresh() {
        reload++
        onChanged()
    }

    fun toggle(e: TodayEntry) {
        val today = MedHelper.today()
        if (e.kind == MedHelper.KIND_MED) {
            if (e.locked) return
            MedHelper.setDose(appCtx, e.id, today, e.minute, if (e.done) null else MedHelper.STATUS_TAKEN)
        } else {
            val h = habits.firstOrNull { it.id == e.id } ?: return
            if (e.done) HabitHelper.setCount(appCtx, h.id, today, 0)
            else if (h.kind == 1) HabitHelper.addCount(appCtx, h.id, today, 1)
            else HabitHelper.setCount(appCtx, h.id, today, 1)
        }
        refresh()
    }

    val doneCount = entries.count { it.done }
    val total = entries.size
    val next = entries.firstOrNull { !it.done && !it.missed }
    val needExact = (meds.isNotEmpty() || habits.any { it.times.isNotEmpty() }) && !TodoHelper.canScheduleExactAlarms(appCtx)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        // Tiến độ hôm nay
        Column {
            Text(
                if (total == 0) "Hôm nay chưa có gì cần nhắc" else "Hôm nay $doneCount/$total",
                color = palette.textPrimary, fontSize = if (total == 0) 15.sp else 22.sp, fontWeight = FontWeight.ExtraBold
            )
            if (total > 0) Text(
                if (next == null) (if (doneCount == total) "Bạn đã hoàn thành hết hôm nay." else "Không còn mục nào chờ hôm nay.") else
                    "Tiếp theo: ${next.title}" + if (next.minute < 1440) " lúc ${BillHelper.timeLabel(next.minute)}" else "",
                color = palette.textSecondary, fontSize = 13.sp
            )
        }

        if (needExact) {
            Text(
                "Chưa cấp quyền báo thức chính xác nên giờ nhắc có thể trễ vài phút. Bấm vào đây để cấp quyền.",
                color = palette.medDanger(), fontSize = 12.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { TodoHelper.openExactAlarmSettings(appCtx) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            listOf("Hôm nay", "Thuốc", "Thói quen").forEachIndexed { i, label ->
                Column(Modifier.width(IntrinsicSize.Max).clickable { tab = i }) {
                    Text(
                        label, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        color = if (tab == i) palette.accentText(accent) else palette.textSecondary,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (tab == i) accent else Color.Transparent))
                }
            }
        }

        when (tab) {
            0 -> {
                if (entries.isEmpty()) {
                    Text(
                        "Chưa có thuốc hoặc thói quen nào cho hôm nay. Bấm + Thêm thuốc hoặc + Thêm thói quen bên dưới.",
                        color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    // Mục đã xong và thuốc bỏ lỡ dồn xuống cuối, trong mỗi nhóm vẫn theo giờ
                    Column {
                        entries.sortedBy { it.done || it.missed }.forEach { e ->
                            val habit = if (e.kind == MedHelper.KIND_MED) null else habits.firstOrNull { it.id == e.id }
                            val counting = habit?.kind == 1
                            TodayRow(
                                e = e, counting = counting, palette = palette, accent = accent,
                                onToggle = {
                                    // Thói quen đếm lần: ô tròn chỉ báo đủ chỉ tiêu; đủ rồi bấm thì trừ 1
                                    if (counting) {
                                        HabitHelper.addCount(appCtx, e.id, MedHelper.today(), -1); refresh()
                                    } else toggle(e)
                                },
                                onPlus = { HabitHelper.addCount(appCtx, e.id, MedHelper.today(), 1); refresh() }
                            )
                        }
                    }
                }
            }
            1 -> {
                if (meds.isEmpty()) {
                    Text(
                        "Chưa có thuốc nào. Bấm + Thêm thuốc bên dưới.",
                        color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    Column {
                        meds.forEach { m ->
                            val low = MedHelper.isLowStock(m)
                            val finished = MedHelper.isFinished(m)
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { editingMed = m; medDialog = true }
                                    .padding(top = 10.dp)
                            ) {
                                Text(m.name, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                val timing = MedHelper.timingLabel(m.timing)
                                Text(
                                    "${m.doseText} · ${fmtTimes(m.times)} · ${MedHelper.repeatLabel(m)}" +
                                        if (timing.isEmpty()) "" else " · $timing",
                                    color = palette.textSecondary, fontSize = 12.5.sp
                                )
                                val extra = when {
                                    finished -> "Đã kết thúc liệu trình"
                                    m.endDate.isNotEmpty() -> "Liệu trình đến ${BillHelper.displayDate(m.endDate)}"
                                    else -> "Dùng liên tục"
                                }
                                Text(extra, color = palette.textSecondary, fontSize = 12.5.sp)
                                MedHelper.stockText(m)?.let {
                                    Text(it, color = if (low) palette.medDanger() else palette.medGood(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                RowDivider(palette)
                            }
                        }
                    }
                }
            }
            else -> {
                if (habits.isEmpty()) {
                    Text(
                        "Chưa có thói quen nào. Bấm + Thêm thói quen bên dưới.",
                        color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    val today = MedHelper.today()
                    Column {
                        habits.forEach { h ->
                            val streak = HabitHelper.streak(appCtx, h)
                            val week = HabitHelper.lastSevenDays(appCtx, h)
                            val n = HabitHelper.count(appCtx, h.id, today)
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { editingHabit = h; habitDialog = true }
                                    .padding(top = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        h.name, color = palette.textPrimary, fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        if (streak > 0) "Chuỗi $streak ngày" else "Chưa có chuỗi",
                                        color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    HabitSummary.line(h),
                                    color = palette.textSecondary, fontSize = 12.5.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val labels = (6 downTo 0).map { MedHelper.DAY_LABELS[MedHelper.weekdayIndex(BillHelper.addDays(today, -it))] }
                                    week.forEachIndexed { i, st ->
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(30.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (st == 1) accent else accent.copy(alpha = if (st == 0) 0.04f else 0.12f))
                                                .then(if (st == 2) Modifier.border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(9.dp)) else Modifier),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                labels[i], fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                                color = if (st == 1) palette.onAccentText else palette.textSecondary
                                            )
                                        }
                                    }
                                }
                                if (h.kind == 1) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        StepButton("−", palette, accent) {
                                            HabitHelper.addCount(appCtx, h.id, today, -1); refresh()
                                        }
                                        Text(
                                            "Hôm nay: $n/${HabitHelper.targetOf(h)} ${h.unit}",
                                            color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                        )
                                        StepButton("+", palette, accent) {
                                            HabitHelper.addCount(appCtx, h.id, today, 1); refresh()
                                        }
                                    }
                                }
                                RowDivider(palette)
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            AddLink("+ Thêm thuốc", palette, accent) { editingMed = null; medDialog = true }
            AddLink("+ Thêm thói quen", palette, accent) { editingHabit = null; habitDialog = true }
        }
        GlassPopupButton("Thống kê 7 ngày", { showStats = true }, palette, accent, Modifier.fillMaxWidth(), filled = false)
        Text(
            "Ứng dụng chỉ nhắc theo thông tin bạn nhập, không thay thế chỉ định của bác sĩ hay dược sĩ.",
            color = palette.textSecondary, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }

    if (medDialog) {
        MedDialog(
            palette = palette, accent = accent, editing = editingMed,
            onDismiss = { medDialog = false },
            onSaved = { medDialog = false; refresh() }
        )
    }
    if (habitDialog) {
        HabitDialog(
            palette = palette, accent = accent, editing = editingHabit,
            onDismiss = { habitDialog = false },
            onSaved = { habitDialog = false; refresh() }
        )
    }
    if (showStats) {
        MedStatsDialog(palette = palette, accent = accent, onDismiss = { showStats = false })
    }
}

private object HabitSummary {
    fun line(h: HabitItem): String {
        val goal = if (h.kind == 1) "Mục tiêu ${h.target} ${h.unit}".trim() else "Xong / chưa xong"
        val days = MedHelper.daysMaskLabel(h.daysMask)
        val rem = if (h.times.isEmpty()) "không nhắc" else "nhắc ${fmtTimes(h.times)}"
        return "$goal · $days · $rem"
    }
}

@Composable
private fun StepButton(text: String, palette: AdaptivePalette, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** Thuốc đã quá giờ và bị tính là bỏ lỡ: mờ và xuống cuối như mục đã xong, nhưng không có dấu tích. */
private val TodayEntry.missed: Boolean get() = statusText == "Bỏ lỡ"

@Composable
private fun RowDivider(palette: AdaptivePalette) {
    Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(palette.textSecondary.copy(alpha = 0.25f)))
}

@Composable
private fun AddLink(text: String, palette: AdaptivePalette, accent: Color, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.accentText(accent))
    }
}

@Composable
private fun TodayRow(
    e: TodayEntry,
    counting: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onToggle: () -> Unit,
    onPlus: () -> Unit
) {
    // Thuốc đã uống hoặc đã bỏ lỡ thì khóa. Thói quen đã xong vẫn bỏ tích được.
    // Dòng này không mở màn sửa: muốn sửa thì vào tab Thuốc / Thói quen.
    val rowAlpha by animateFloatAsState(if (e.done || e.missed) 0.5f else 1f)
    Column(Modifier.fillMaxWidth()) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(rowAlpha)
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(enabled = !e.locked && (!counting || e.done), onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (e.done) accent else Color.Transparent)
                    .border(2.dp, if (e.done) accent else palette.textSecondary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (e.done) Icon(Icons.Default.Check, contentDescription = "Đã xong", tint = palette.onAccentText, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.title,
                color = palette.textPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                textDecoration = if (e.done) TextDecoration.LineThrough else TextDecoration.None
            )
            Text(e.sub, color = palette.textSecondary, fontSize = 12.sp, maxLines = 2)
            if (e.statusText.isNotEmpty()) {
                val bad = e.statusText == "Chưa uống" || e.statusText == "Bỏ lỡ"
                Text(
                    e.statusText,
                    color = if (bad) palette.medDanger() else if (e.done) palette.medGood() else palette.textSecondary,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (counting && !e.done) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)).clickable(onClick = onPlus),
                contentAlignment = Alignment.Center
            ) {
                Text("+1", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Text(
                if (e.minute < 1440) BillHelper.timeLabel(e.minute) else "Cả ngày",
                color = palette.textSecondary, fontSize = 13.sp
            )
        }
    }
    RowDivider(palette)
    }
}

// --------------------------------------------------------------------------- hộp thoại chung

@Composable
private fun DialogTopBar(
    title: String, palette: AdaptivePalette, accent: Color, onDismiss: () -> Unit, onSave: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Đóng", tint = palette.popupTextPrimary)
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = palette.popupTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onSave) {
            Icon(Icons.Default.Check, contentDescription = "Lưu", tint = accent)
        }
    }
}

@Composable
private fun FieldLabel(text: String, palette: AdaptivePalette) {
    Text(text, color = palette.popupTextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp))
}

@Composable
private fun SwitchRow(
    title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit,
    palette: AdaptivePalette, accent: Color
) {
    GlassInputCard(palette = palette, accentColor = accent, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = palette.popupTextPrimary, fontSize = 16.sp)
                Text(subtitle, color = palette.popupTextSecondary, fontSize = 12.sp)
            }
            Switch(checked = checked, onCheckedChange = onChecked)
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    text: String, palette: AdaptivePalette, accent: Color, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text, color = palette.popupTextPrimary, fontSize = 16.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupButton("Hủy", onDismiss, palette, accent, Modifier.weight(1f), filled = false)
                GlassPopupButton("Xóa", onConfirm, palette, accent, Modifier.weight(1f))
            }
        }
    }
}

/** Chọn danh sách giờ: chạm giờ để xóa, "+ Thêm giờ" để thêm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimesEditor(
    times: List<Int>, maxTimes: Int, minCount: Int,
    palette: AdaptivePalette, accent: Color,
    onChange: (List<Int>) -> Unit
) {
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    // Giờ đang được sửa (null = không sửa giờ nào)
    var editingTime by remember { mutableStateOf<Int?>(null) }
    val canDelete = times.size > minCount
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        times.forEach { t ->
            TimeChip(
                t = t, canDelete = canDelete, palette = palette, accent = accent,
                onEdit = { editingTime = t },
                onDelete = { onChange(times.filter { it != t }) }
            )
        }
        if (times.size < maxTimes) {
            KindChip("+ Thêm giờ", false, palette, accent, compact = true) { picking = true }
        }
    }
    if (times.isNotEmpty()) {
        Text(
            if (canDelete) "Chạm vào giờ để sửa, chạm ✕ để xóa giờ đó." else "Chạm vào giờ để sửa.",
            color = palette.popupTextSecondary, fontSize = 11.5.sp, modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
    if (picking) {
        val base = times.maxOrNull()?.let { (it + 240).coerceAtMost(1380) } ?: 480
        LiquidGlassDialog(palette = palette, onDismissRequest = { picking = false }) {
            GlassTimePickerContent(
                palette = palette, accent = accent, hour = base / 60, minute = base % 60,
                title = "⏰ Thêm giờ",
                onCancel = { picking = false },
                onConfirm = { h, mi ->
                    val v = h * 60 + mi
                    if (v !in times) onChange((times + v).sorted())
                    picking = false
                }
            )
        }
    }
    editingTime?.let { old ->
        LiquidGlassDialog(palette = palette, onDismissRequest = { editingTime = null }) {
            GlassTimePickerContent(
                palette = palette, accent = accent, hour = old / 60, minute = old % 60,
                title = "⏰ Sửa giờ",
                onCancel = { editingTime = null },
                onConfirm = { h, mi ->
                    val v = h * 60 + mi
                    if (v != old) {
                        if (v in times) {
                            Toast.makeText(ctx, "Giờ này đã có rồi", Toast.LENGTH_SHORT).show()
                        } else {
                            onChange(times.map { if (it == old) v else it }.sorted())
                        }
                    }
                    editingTime = null
                }
            )
        }
    }
}

/** Chip một giờ đã thêm: chạm vào giờ để sửa, chạm dấu ✕ để xóa (✕ chỉ hiện khi được phép xóa). */
@Composable
private fun TimeChip(
    t: Int, canDelete: Boolean,
    palette: AdaptivePalette, accent: Color,
    onEdit: () -> Unit, onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.28f))
            .border(1.dp, accent.copy(alpha = 0.9f), shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            BillHelper.timeLabel(t),
            color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false,
            modifier = Modifier
                .clickable(onClick = onEdit)
                .padding(start = 12.dp, end = if (canDelete) 6.dp else 12.dp, top = 7.dp, bottom = 7.dp)
        )
        if (canDelete) {
            Text(
                "✕",
                color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false,
                modifier = Modifier
                    .clickable(onClick = onDelete)
                    .padding(start = 6.dp, end = 12.dp, top = 7.dp, bottom = 7.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekdayChips(mask: Int, palette: AdaptivePalette, accent: Color, onChange: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        MedHelper.DAY_LABELS.forEachIndexed { i, label ->
            KindChip(label, (mask shr i) and 1 == 1, palette, accent, compact = true) {
                onChange(mask xor (1 shl i))
            }
        }
    }
}

// --------------------------------------------------------------------------- thêm / sửa thuốc

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MedDialog(
    palette: AdaptivePalette,
    accent: Color,
    /** null = thêm thuốc mới. */
    editing: MedItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val ctx = LocalContext.current

    var name by remember { mutableStateOf(editing?.name ?: "") }
    var perDoseText by remember { mutableStateOf((editing?.perDose ?: 1).toString()) }
    var unit by remember { mutableStateOf(editing?.unit ?: "viên") }
    var timing by remember { mutableStateOf(editing?.timing ?: 2) }
    var times by remember { mutableStateOf(editing?.times ?: listOf(480)) }
    var repeat by remember { mutableStateOf(editing?.repeat ?: 0) }
    var mask by remember { mutableStateOf(editing?.daysMask ?: 0x7F) }
    var startKey by remember { mutableStateOf(editing?.startDate ?: MedHelper.today()) }
    var courseDays by remember {
        mutableStateOf(editing?.let { if (it.endDate.isEmpty()) 0 else BillHelper.daysBetween(it.startDate, it.endDate) + 1 } ?: 0)
    }
    var stockText by remember { mutableStateOf(editing?.stock?.takeIf { it >= 0 }?.toString() ?: "") }
    var lowDays by remember { mutableStateOf(editing?.lowStockDays ?: 3) }
    var alarm by remember { mutableStateOf(editing?.alarm ?: true) }

    var showStartPick by remember { mutableStateOf(false) }
    var showLowPick by remember { mutableStateOf(false) }
    var showTimingPick by remember { mutableStateOf(false) }
    var showCoursePick by remember { mutableStateOf(false) }
    var showCourseCustom by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { toast("Hãy nhập tên thuốc"); return }
        val perDose = perDoseText.trim().toIntOrNull()
        if (perDose == null || perDose < 1 || perDose > MedHelper.MAX_PER_DOSE) { toast("Liều mỗi lần phải từ 1 đến ${MedHelper.MAX_PER_DOSE}"); return }
        if (times.isEmpty()) { toast("Hãy thêm ít nhất một giờ uống"); return }
        val stock = stockText.trim().let { if (it.isEmpty()) -1 else (it.toIntOrNull()?.coerceIn(0, MedHelper.MAX_STOCK) ?: -1) }
        val end = if (courseDays <= 0) "" else BillHelper.addDays(startKey, courseDays - 1)
        val mk = if (repeat == 2 && mask and 0x7F == 0) 0x7F else mask and 0x7F
        val item = MedItem(
            id = editing?.id ?: MedHelper.newId(),
            name = n.take(MedHelper.MAX_NAME_LEN),
            perDose = perDose,
            unit = unit.trim().take(MedHelper.MAX_UNIT_LEN).ifEmpty { "viên" },
            timing = timing,
            times = times.sorted(),
            repeat = repeat,
            daysMask = mk,
            startDate = startKey,
            endDate = end,
            stock = stock,
            lowStockDays = lowDays,
            alarm = alarm,
            createdAt = editing?.createdAt ?: System.currentTimeMillis()
        )
        if (item.name !in MedHelper.NAME_SUGGESTIONS) MedHelper.addSaved(ctx, MedHelper.LIST_MED_NAMES, item.name)
        if (item.unit !in MedHelper.UNIT_SUGGESTIONS) MedHelper.addSaved(ctx, MedHelper.LIST_UNITS, item.unit)
        if (editing == null) {
            if (!MedHelper.add(ctx, item)) { toast("Đã đạt tối đa ${MedHelper.MAX_ITEMS} loại thuốc"); return }
        } else {
            MedHelper.update(ctx, item)
        }
        onSaved()
    }

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            DialogTopBar(if (editing != null) "Sửa thuốc" else "Thêm thuốc", palette, accent, onDismiss) { save() }
            Column(
                Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Tên thuốc", palette)
                ComboField(
                    value = name, onValueChange = { name = it.take(MedHelper.MAX_NAME_LEN) },
                    placeholder = "Chọn hoặc nhập tên thuốc", pickerTitle = "Chọn tên thuốc",
                    defaults = MedHelper.NAME_SUGGESTIONS, listKey = MedHelper.LIST_MED_NAMES,
                    palette = palette, accent = accent, modifier = Modifier.fillMaxWidth()
                )

                FieldLabel("Liều mỗi lần uống", palette)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassInputField(
                        value = perDoseText,
                        onValueChange = { perDoseText = it.filter { c -> c.isDigit() }.take(2) },
                        accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    ComboField(
                        value = unit, onValueChange = { unit = it.take(MedHelper.MAX_UNIT_LEN) },
                        placeholder = "Đơn vị", pickerTitle = "Chọn đơn vị",
                        defaults = MedHelper.UNIT_SUGGESTIONS, listKey = MedHelper.LIST_UNITS,
                        palette = palette, accent = accent, modifier = Modifier.weight(1f)
                    )
                }

                SelectRow("Cách dùng", timingFull(timing), palette, accent) { showTimingPick = true }

                FieldLabel("Giờ uống", palette)
                TimesEditor(times, MedHelper.MAX_TIMES, 1, palette, accent) { times = it }

                FieldLabel("Lặp lại", palette)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Hằng ngày", 1 to "Cách ngày", 2 to "Chọn thứ").forEach { (v, label) ->
                        KindChip(label, repeat == v, palette, accent, compact = true) { repeat = v }
                    }
                }
                if (repeat == 2) WeekdayChips(mask, palette, accent) { mask = it }

                SelectRow("Ngày bắt đầu", BillHelper.displayDate(startKey), palette, accent) { showStartPick = true }

                SelectRow("Thời gian dùng", MedHelper.courseLabel(courseDays), palette, accent) { showCoursePick = true }
                if (courseDays > 0) {
                    Text(
                        "Kết thúc ${BillHelper.displayDate(BillHelper.addDays(startKey, courseDays - 1))}. Hết liệu trình app tự ngừng nhắc.",
                        color = palette.popupTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                FieldLabel("Số ${unit.trim().ifEmpty { "viên" }} còn lại (tùy chọn)", palette)
                GlassInputField(
                    value = stockText,
                    onValueChange = { stockText = it.filter { c -> c.isDigit() }.take(4) },
                    accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("Ví dụ 14", color = palette.popupTextSecondary) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (stockText.isBlank()) {
                    Text(
                        "Nhập để app tự trừ mỗi lần uống và nhắc mua thêm khi sắp hết. Để trống nếu không cần theo dõi.",
                        color = palette.popupTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
                if (stockText.isNotBlank()) {
                    SelectRow(
                        "Báo khi sắp hết", if (lowDays <= 0) "Không báo" else "còn đủ $lowDays ngày",
                        palette, accent
                    ) { showLowPick = true }
                    Text(
                        "Mỗi lần bấm Đã uống, app tự trừ số thuốc. Bấm hoàn tác thì cộng lại.",
                        color = palette.popupTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                SwitchRow(
                    "Báo thức kêu", "Chuông và rung như báo thức, hiện trên màn hình khóa. Tự tắt sau 2 phút.",
                    alarm, { alarm = it }, palette, accent
                )
                Text(
                    "Không bấm gì sau 60 phút thì liều đó được ghi là Bỏ lỡ. Ứng dụng chỉ nhắc theo thông tin bạn nhập, hãy dùng thuốc theo chỉ định của bác sĩ.",
                    color = palette.popupTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp)
                )

                if (editing != null) {
                    GlassPopupButton("Xóa thuốc này", { showDelete = true }, palette, accent, Modifier.fillMaxWidth(), filled = false)
                }
                Spacer(Modifier.size(4.dp))
            }
        }
    }

    if (showStartPick) {
        val y = startKey.substring(0, 4).toIntOrNull() ?: 2026
        val m = startKey.substring(5, 7).toIntOrNull() ?: 1
        val d = startKey.substring(8, 10).toIntOrNull() ?: 1
        LiquidGlassDialog(palette = palette, onDismissRequest = { showStartPick = false }) {
            GlassDateInputContent(
                palette = palette, accent = accent, year = y, month = m, day = d,
                title = "📅 Ngày bắt đầu",
                onCancel = { showStartPick = false },
                onConfirm = { yy, mm, dd ->
                    startKey = BillHelper.dateKey(yy, mm, dd)
                    showStartPick = false
                }
            )
        }
    }
    if (showTimingPick) {
        OptionPickerDialog(
            title = "Cách dùng",
            options = (0..3).map { timingFull(it) to (it == timing) },
            palette = palette, accent = accent,
            onPick = { i -> timing = i; showTimingPick = false },
            onDismiss = { showTimingPick = false }
        )
    }
    if (showCoursePick) {
        val courseOptions = (MedHelper.COURSE_OPTIONS + courseDays).distinct().sorted()
        OptionPickerDialog(
            title = "Thời gian dùng",
            options = courseOptions.map { MedHelper.courseLabel(it) to (it == courseDays) } + ("Số ngày khác…" to false),
            palette = palette, accent = accent,
            onPick = { i ->
                showCoursePick = false
                if (i < courseOptions.size) courseDays = courseOptions[i] else showCourseCustom = true
            },
            onDismiss = { showCoursePick = false }
        )
    }
    if (showCourseCustom) {
        NumberInputDialog(
            title = "Số ngày dùng", hint = "Ví dụ 21", initial = if (courseDays > 0) courseDays.toString() else "",
            maxDigits = 3, max = 365, palette = palette, accent = accent,
            onConfirm = { courseDays = it; showCourseCustom = false },
            onDismiss = { showCourseCustom = false }
        )
    }
    if (showLowPick) {
        OptionPickerDialog(
            title = "Báo khi sắp hết",
            options = LOW_DAY_OPTIONS.map { (if (it <= 0) "Không báo" else "Còn đủ $it ngày") to (it == lowDays) },
            palette = palette, accent = accent,
            onPick = { i -> lowDays = LOW_DAY_OPTIONS[i]; showLowPick = false },
            onDismiss = { showLowPick = false }
        )
    }
    if (showDelete && editing != null) {
        ConfirmDeleteDialog(
            "Xóa thuốc ${editing.name}? Nhật ký uống thuốc của thuốc này cũng bị xóa.",
            palette, accent,
            onConfirm = { MedHelper.delete(ctx, editing.id); showDelete = false; onSaved() },
            onDismiss = { showDelete = false }
        )
    }
}

// --------------------------------------------------------------------------- thêm / sửa thói quen

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitDialog(
    palette: AdaptivePalette,
    accent: Color,
    editing: HabitItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val ctx = LocalContext.current

    var name by remember { mutableStateOf(editing?.name ?: "") }
    var kind by remember { mutableStateOf(editing?.kind ?: 0) }
    var targetText by remember { mutableStateOf((editing?.target ?: 8).toString()) }
    var unit by remember { mutableStateOf(editing?.unit ?: "lần") }
    var mask by remember { mutableStateOf(editing?.daysMask ?: 0x7F) }
    var times by remember { mutableStateOf(editing?.times ?: emptyList()) }
    var soft by remember { mutableStateOf(editing?.softRemind ?: true) }
    var alarm by remember { mutableStateOf(editing?.alarm ?: false) }
    var showDelete by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { toast("Hãy nhập tên thói quen"); return }
        val target = if (kind == 1) targetText.trim().toIntOrNull() else 1
        if (target == null || target < 1 || target > HabitHelper.MAX_TARGET) { toast("Mục tiêu phải từ 1 đến ${HabitHelper.MAX_TARGET}"); return }
        val item = HabitItem(
            id = editing?.id ?: MedHelper.newId(),
            name = n.take(HabitHelper.MAX_NAME_LEN),
            kind = kind,
            target = target,
            unit = if (kind == 1) unit.trim().take(HabitHelper.MAX_UNIT_LEN) else "",
            daysMask = (mask and 0x7F).let { if (it == 0) 0x7F else it },
            times = times.sorted(),
            softRemind = soft,
            alarm = alarm,
            createdAt = editing?.createdAt ?: System.currentTimeMillis()
        )
        if (item.name !in HabitHelper.NAME_SUGGESTIONS) MedHelper.addSaved(ctx, MedHelper.LIST_HABIT_NAMES, item.name)
        if (editing == null) {
            if (!HabitHelper.add(ctx, item)) { toast("Đã đạt tối đa ${HabitHelper.MAX_ITEMS} thói quen"); return }
        } else {
            HabitHelper.update(ctx, item)
        }
        onSaved()
    }

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            DialogTopBar(if (editing != null) "Sửa thói quen" else "Thêm thói quen", palette, accent, onDismiss) { save() }
            Column(
                Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Tên thói quen", palette)
                ComboField(
                    value = name, onValueChange = { name = it.take(HabitHelper.MAX_NAME_LEN) },
                    placeholder = "Chọn hoặc nhập tên thói quen", pickerTitle = "Chọn thói quen",
                    defaults = HabitHelper.NAME_SUGGESTIONS, listKey = MedHelper.LIST_HABIT_NAMES,
                    palette = palette, accent = accent, modifier = Modifier.fillMaxWidth()
                )

                FieldLabel("Cách tính", palette)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KindChip("Xong / chưa xong", kind == 0, palette, accent, compact = true) { kind = 0 }
                    KindChip("Đếm số lượng", kind == 1, palette, accent, compact = true) { kind = 1 }
                }
                if (kind == 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            FieldLabel("Mục tiêu mỗi ngày", palette)
                            GlassInputField(
                                value = targetText,
                                onValueChange = { targetText = it.filter { c -> c.isDigit() }.take(3) },
                                accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            FieldLabel("Đơn vị", palette)
                            GlassInputField(
                                value = unit,
                                onValueChange = { unit = it.take(HabitHelper.MAX_UNIT_LEN) },
                                accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                FieldLabel("Ngày thực hiện", palette)
                WeekdayChips(mask, palette, accent) { mask = it }

                FieldLabel("Giờ nhắc (có thể bỏ trống)", palette)
                TimesEditor(times, HabitHelper.MAX_TIMES, 0, palette, accent) { times = it }

                if (times.isNotEmpty()) {
                    SwitchRow(
                        "Chỉ nhắc nếu chưa đạt", "Đã đạt mục tiêu hôm nay thì các giờ nhắc còn lại tự im.",
                        soft, { soft = it }, palette, accent
                    )
                    SwitchRow(
                        "Báo thức kêu", "Mặc định tắt: thói quen thường chỉ cần thông báo nhẹ.",
                        alarm, { alarm = it }, palette, accent
                    )
                }

                if (editing != null) {
                    GlassPopupButton("Xóa thói quen này", { showDelete = true }, palette, accent, Modifier.fillMaxWidth(), filled = false)
                }
                Spacer(Modifier.size(4.dp))
            }
        }
    }

    if (showDelete && editing != null) {
        ConfirmDeleteDialog(
            "Xóa thói quen ${editing.name}? Chuỗi ngày và lịch sử của thói quen này cũng bị xóa.",
            palette, accent,
            onConfirm = { HabitHelper.delete(ctx, editing.id); showDelete = false; onSaved() },
            onDismiss = { showDelete = false }
        )
    }
}

// --------------------------------------------------------------------------- thống kê

@Composable
internal fun MedStatsDialog(palette: AdaptivePalette, accent: Color, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val stats = remember { MedHelper.weekStats(ctx) }
    val meds = remember { MedHelper.loadAll(ctx) }
    val habits = remember { HabitHelper.loadAll(ctx) }
    val logs = remember { MedHelper.loadLogs(ctx) }
    val streaks = remember { habits.map { it to HabitHelper.streak(ctx, it) } }
    val nameOf = remember(meds) { meds.associate { it.id to it.name } }
    val recent = remember(logs) {
        val from = BillHelper.addDays(MedHelper.today(), -6)
        logs.filter { it.date >= from }.sortedByDescending { it.at }
    }
    val lows = remember(meds) { meds.filter { MedHelper.isLowStock(it) } }
    val pct = if (stats.total > 0) stats.taken * 100 / stats.total else -1

    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Thống kê 7 ngày qua", color = palette.popupTextPrimary, fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Uống đúng giờ
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = 0.1f)).padding(14.dp)
                ) {
                    Text("Uống thuốc đúng liều", color = palette.popupTextSecondary, fontSize = 12.5.sp)
                    Text(
                        if (pct >= 0) "$pct%" else "Chưa có dữ liệu",
                        color = palette.popupTextPrimary, fontSize = if (pct >= 0) 34.sp else 18.sp, fontWeight = FontWeight.Bold
                    )
                    if (stats.total > 0) {
                        Text(
                            "${stats.taken}/${stats.total} liều đã uống" +
                                (if (stats.late > 0) ", ${stats.late} liều uống trễ" else "") +
                                (if (stats.missed > 0) ", ${stats.missed} liều chưa uống hoặc bỏ lỡ" else ""),
                            color = palette.popupTextSecondary, fontSize = 12.5.sp
                        )
                    }
                }

                // Cột 7 ngày
                if (stats.total > 0) {
                    val maxT = stats.days.maxOf { it.total }.coerceAtLeast(1)
                    // Mỗi cột có vùng biểu đồ CAO CỐ ĐỊNH (số liều + thanh nằm sát đáy vùng này),
                    // nhãn thứ nằm ngoài vùng đó => cột đầy 100% không còn đẩy lệch nhãn thứ.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                        stats.days.forEach { d ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(
                                    Modifier.fillMaxWidth().height(96.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text("${d.taken}/${d.total}", color = palette.popupTextSecondary, fontSize = 10.sp, maxLines = 1, softWrap = false)
                                    Spacer(Modifier.height(2.dp))
                                    val h = (64f * d.total / maxT).dp
                                    val f = if (d.total == 0) 0f else d.taken.toFloat() / d.total
                                    Box(
                                        Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(Modifier.fillMaxWidth().fillMaxHeight(f).background(accent))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(d.label, color = palette.popupTextSecondary, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }

                if (streaks.isNotEmpty()) {
                    Text("Chuỗi thói quen", color = palette.popupTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    streaks.forEach { (h, s) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(h.name, color = palette.popupTextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(if (s > 0) "$s ngày" else "chưa có", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (lows.isNotEmpty()) {
                    Text("Sắp hết thuốc", color = palette.medDanger(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    lows.forEach { m ->
                        Text("${m.name}: ${MedHelper.stockText(m) ?: ""}", color = palette.popupTextPrimary, fontSize = 13.5.sp)
                    }
                }

                if (recent.isNotEmpty()) {
                    Text("Nhật ký 7 ngày qua", color = palette.popupTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    // Khung cao cố định ~6 dòng, kéo lên xuống bên trong để xem hết 7 ngày
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    recent.forEach { l ->
                        val st = when (l.status) {
                            MedHelper.STATUS_TAKEN -> "Đã uống"
                            MedHelper.STATUS_LATE -> "Uống trễ"
                            MedHelper.STATUS_SKIPPED -> "Bỏ qua"
                            else -> "Bỏ lỡ"
                        }
                        val col = when (l.status) {
                            MedHelper.STATUS_TAKEN -> palette.medGood()
                            MedHelper.STATUS_LATE -> accent
                            else -> palette.medDanger()
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${l.date.substring(8, 10)}/${l.date.substring(5, 7)} ${BillHelper.timeLabel(l.minute)}",
                                color = palette.popupTextSecondary, fontSize = 12.5.sp, modifier = Modifier.width(84.dp)
                            )
                            Text(nameOf[l.id] ?: "(đã xóa)", color = palette.popupTextPrimary, fontSize = 13.5.sp, modifier = Modifier.weight(1f), maxLines = 1)
                            Text(st, color = col, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    }
                }
                Spacer(Modifier.size(2.dp))
            }
            Spacer(Modifier.height(12.dp))
            GlassPopupButton("Đóng", onDismiss, palette, accent, Modifier.fillMaxWidth(), filled = false)
        }
    }
}

// --------------------------------------------------------------------------- ô nhập kèm danh sách xổ

private fun timingFull(t: Int): String = when (t) {
    1 -> "Trước ăn"
    2 -> "Sau ăn"
    3 -> "Cùng bữa ăn"
    else -> "Lúc nào cũng được"
}

/**
 * Ô nhập có mũi tên ▾: bấm mũi tên mở danh sách (gợi ý có sẵn + các mục bạn từng nhập), chọn để điền vào ô.
 * Mục tự thêm có nút ✕ để xóa khỏi danh sách. Tên mới nhập sẽ được nhớ khi lưu (xem hàm save của hộp thoại).
 */
@Composable
internal fun ComboField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    pickerTitle: String,
    defaults: List<String>,
    listKey: String,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(MedHelper.loadSaved(ctx, listKey)) }

    GlassInputField(
        value = value,
        onValueChange = onValueChange,
        accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
        placeholder = { Text(placeholder, color = palette.popupTextSecondary, maxLines = 1) },
        trailingIcon = {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable {
                    saved = MedHelper.loadSaved(ctx, listKey)
                    open = true
                },
                contentAlignment = Alignment.Center
            ) {
                Text("▾", color = palette.popupTextPrimary, fontSize = 18.sp)
            }
        },
        modifier = modifier
    )

    if (open) {
        val all = defaults + saved.filter { it !in defaults }
        LiquidGlassDialog(palette = palette, onDismissRequest = { open = false }) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                Text(
                    pickerTitle, color = palette.popupTextPrimary, fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    all.forEach { item ->
                        val selected = item.equals(value.trim(), ignoreCase = true)
                        val removable = item in saved && item !in defaults
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { onValueChange(item); open = false }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item,
                                color = if (selected) accent else palette.popupTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (removable) {
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape).clickable {
                                        MedHelper.removeSaved(ctx, listKey, item)
                                        saved = MedHelper.loadSaved(ctx, listKey)
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✕", color = palette.popupTextSecondary, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Gõ tên mới vào ô rồi lưu, tên đó sẽ tự có trong danh sách này.",
                    color = palette.popupTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(12.dp))
                GlassPopupButton("Đóng", { open = false }, palette, accent, Modifier.fillMaxWidth(), filled = false)
            }
        }
    }
}

@Composable
private fun NumberInputDialog(
    title: String,
    hint: String,
    initial: String,
    maxDigits: Int,
    max: Int,
    palette: AdaptivePalette,
    accent: Color,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(
                title, color = palette.popupTextPrimary, fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            GlassInputField(
                value = text,
                onValueChange = { text = it.filter { c -> c.isDigit() }.take(maxDigits) },
                accentColor = accent, palette = palette, inPopup = true, cornerRadius = 18.dp, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                placeholder = { Text(hint, color = palette.popupTextSecondary) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPopupButton("Hủy", onDismiss, palette, accent, Modifier.weight(1f), filled = false)
                GlassPopupButton(
                    "Chọn",
                    { val n = text.toIntOrNull(); if (n != null && n in 1..max) onConfirm(n) },
                    palette, accent, Modifier.weight(1f)
                )
            }
        }
    }
}
