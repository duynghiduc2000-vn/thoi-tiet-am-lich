package com.mrwind.vn

import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
//  THẺ "ĐẾM NGƯỢC" (Trang chủ)
//  Gom các mục sắp diễn ra trong [CountdownHelper.WINDOW_DAYS] ngày tới, chia thành các THẺ RIÊNG theo thứ tự:
//    Sự kiện (tab Lịch tháng) > Sinh nhật > Kỷ niệm (Dương + Âm lịch) > Hóa đơn chưa thanh toán > Mùng 1 & Rằm > Ngày lễ / kỷ niệm mặc định của app (chỉ khi bật "Hiện trong đếm ngược").
//  Mục NGƯỜI DÙNG TỰ THÊM đứng trên ngày lễ mặc định; trong thẻ Sinh nhật thì "Sinh nhật của bạn" (Thông tin cá nhân) đứng đầu.
//  Thẻ nào không có mục nào thì không hiện. Ngày lễ mặc định chỉ hiện khi bật công tắc "Hiện trong đếm ngược" (và ngày lễ đó đang bật). Nhấn đúp vào một mục để mở trang sửa của nó (giống tab Lịch); riêng "Sinh nhật của bạn"
//  lấy từ Thông tin cá nhân nên không sửa ở đây. Hóa đơn có thêm nút "Đã thanh toán".
//  Hóa đơn quá hạn chưa thanh toán luôn hiện (đứng đầu danh sách) cho tới khi thanh toán.
// =====================================================================================

/** [kind]: 0 = sự kiện, 1 = sinh nhật, 2 = kỷ niệm, 3 = hóa đơn, 4 = Mùng 1 & Rằm hằng tháng, 5 = ngày lễ / kỷ niệm mặc định của app. [daysLeft] âm = hóa đơn quá hạn. */
data class CountdownItem(
    val key: String,
    val kind: Int,
    val emoji: String,
    val title: String,
    val subtitle: String,
    val daysLeft: Int,
    val bill: BillItem? = null,
    /** Dòng "Đã thanh toán kỳ ..." của hóa đơn (nếu có). */
    val note: String? = null
)

object CountdownHelper {
    /** Chỉ hiện các mục diễn ra trong vòng số ngày này. */
    const val WINDOW_DAYS = 30

    private val VN: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun startOfToday(): Calendar = Calendar.getInstance(VN).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun pad(n: Int) = n.toString().padStart(2, '0')
    private fun fmt(d: Int, m: Int, y: Int) = "${pad(d)}/${pad(m)}/$y"

    /** Số ngày từ hôm nay đến ngày d/m/y (null nếu ngày không hợp lệ, vd 29/2 năm thường). */
    private fun daysUntil(d: Int, m: Int, y: Int, todayMs: Long): Int? {
        val c = Calendar.getInstance(VN).apply {
            isLenient = false
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        val t = try { c.timeInMillis } catch (_: Exception) { return null }
        return Math.round((t - todayMs).toDouble() / DAY_MS).toInt()
    }

    /** Lần diễn ra kế tiếp (>= hôm nay) của ngày dương lịch d/m hằng năm (gặp cả 29/2 ở năm nhuận). */
    private fun nextSolar(d: Int, m: Int, today: Calendar): Triple<Int, Int, Int>? {
        val y0 = today.get(Calendar.YEAR)
        for (y in y0..y0 + 4) {
            val left = daysUntil(d, m, y, today.timeInMillis) ?: continue
            if (left >= 0) return Triple(d, m, y)
        }
        return null
    }

    /** Lần diễn ra kế tiếp (>= hôm nay) của ngày âm lịch [h], trả về ngày dương tương ứng (gần nhất trong năm nay và năm sau). */
    private fun nextLunar(h: HolidayDefinition, today: Calendar): Triple<Int, Int, Int>? {
        val y0 = today.get(Calendar.YEAR)
        var best: Triple<Int, Int, Int>? = null
        var bestLeft = Int.MAX_VALUE
        for (y in y0..y0 + 1) {
            for (s in BirthdayHelper.resolveAllSolarDatesForHoliday(h, y)) {
                val left = daysUntil(s.first, s.second, s.third, today.timeInMillis) ?: continue
                if (left in 0 until bestLeft) { best = s; bestLeft = left }
            }
        }
        return best
    }

    fun items(context: Context): List<CountdownItem> {
        val today = startOfToday()
        val todayMs = today.timeInMillis
        val now = System.currentTimeMillis()
        val out = mutableListOf<CountdownItem>()

        // 1) Sinh nhật
        for (b in AppPrefs.getBirthdays(context)) {
            val s = nextSolar(b.day, b.month, today) ?: continue
            val left = daysUntil(s.first, s.second, s.third, todayMs) ?: continue
            if (left > WINDOW_DAYS) continue
            val name = b.name.trim()
            val title = when {
                name.isEmpty() -> "Sinh nhật"
                name.startsWith("sinh nhật", ignoreCase = true) -> name
                else -> "Sinh nhật $name"
            }
            out.add(CountdownItem("bday_${b.id}", 1, "🎂", title, fmt(s.first, s.second, s.third), left))
        }

        // 1b) Sinh nhật của chính người dùng (Cài đặt > Thông tin cá nhân), kèm tuổi sắp tròn nếu có năm sinh
        val me = try { PersonalInfoStore.load(context) } catch (_: Exception) { null }
        if (me != null && me.day in 1..31 && me.month in 1..12) {
            val s = nextSolar(me.day, me.month, today)
            val left = s?.let { daysUntil(it.first, it.second, it.third, todayMs) }
            if (s != null && left != null && left <= WINDOW_DAYS) {
                val age = s.third - me.year
                val ageText = if (me.year in 1900..s.third && age > 0) " · tròn $age tuổi" else ""
                out.add(
                    CountdownItem(
                        "me_bday", 1, "🎂", "Sinh nhật của bạn",
                        fmt(s.first, s.second, s.third) + ageText, left
                    )
                )
            }
        }

        // 2a) Kỷ niệm Âm lịch
        for (e in AppPrefs.getLunarCustomEvents(context)) {
            val def = HolidayDefinition(
                "custom_lunar_${e.id}", e.title, e.lunarDay, e.lunarMonth, HolidayCalendarType.LUNAR, e.isLeapMonth
            )
            val s = nextLunar(def, today) ?: continue
            val left = daysUntil(s.first, s.second, s.third, todayMs) ?: continue
            if (left > WINDOW_DAYS) continue
            val leap = if (e.isLeapMonth) " nhuận" else ""
            out.add(
                CountdownItem(
                    "lunar_${e.id}", 2, "🎉", e.title.trim().ifEmpty { "Kỷ niệm" },
                    "${fmt(s.first, s.second, s.third)} · ${e.lunarDay}/${e.lunarMonth}$leap ÂL", left
                )
            )
        }

        // 2b) Kỷ niệm Dương lịch + sự kiện thường (tab Lịch tháng)
        val to = todayMs + (WINDOW_DAYS + 1) * DAY_MS
        for (ev in ManualEventHelper.loadAll(context)) {
            if (ev.kind == "anniversary") {
                val c = Calendar.getInstance(VN).apply { timeInMillis = ev.startMillis }
                val d = c.get(Calendar.DAY_OF_MONTH)
                val m = c.get(Calendar.MONTH) + 1
                val s = nextSolar(d, m, today) ?: continue
                val left = daysUntil(s.first, s.second, s.third, todayMs) ?: continue
                if (left > WINDOW_DAYS) continue
                out.add(CountdownItem("ann_${ev.id}", 2, "🎉", ev.title.trim().ifEmpty { "Kỷ niệm" }, fmt(s.first, s.second, s.third), left))
            } else {
                if (ev.repeat == EventRepeat.DAILY) continue // lặp hằng ngày thì lúc nào cũng "hôm nay", không đếm ngược
                val occ = ManualEventHelper.occurrencesInRange(ev, now, to).minByOrNull { it.startMillis } ?: continue
                val c = Calendar.getInstance(VN).apply { timeInMillis = occ.startMillis }
                val d = c.get(Calendar.DAY_OF_MONTH)
                val m = c.get(Calendar.MONTH) + 1
                val y = c.get(Calendar.YEAR)
                // Sự kiện nhiều ngày đang diễn ra: tính là hôm nay
                val left = (daysUntil(d, m, y, todayMs) ?: continue).coerceAtLeast(0)
                if (left > WINDOW_DAYS) continue
                val time = if (ev.allDay) "" else " • ${pad(c.get(Calendar.HOUR_OF_DAY))}:${pad(c.get(Calendar.MINUTE))}"
                out.add(CountdownItem("ev_${ev.id}", 0, "📌", ev.title.trim().ifEmpty { "Sự kiện" }, fmt(d, m, y) + time, left))
            }
        }

        // 3) Hóa đơn chưa thanh toán: quá hạn luôn hiện, còn hạn thì trong vòng WINDOW_DAYS ngày
        val todayKey = BillHelper.todayKey()
        for (b in BillHelper.loadAll(context)) {
            if (b.isSettled) continue
            val left = BillHelper.daysBetween(todayKey, b.dueDate)
            if (left > WINDOW_DAYS) continue
            out.add(
                CountdownItem(
                    "bill_${b.id}", 3, "🧾", "Hóa đơn ${b.name}",
                    "${BillHelper.amountText(b)} • Hạn ${BillHelper.displayDate(b.dueDate)}", left, b,
                    BillHelper.paidNote(b)
                )
            )
        }

        // 4) Rằm & Mùng 1 hằng tháng (Âm lịch): luôn hiện, thẻ riêng
        for ((lunarDay, title, emoji) in listOf(Triple(1, "Mùng 1 Âm lịch", "🌙"), Triple(15, "Rằm Âm lịch", "🌕"))) {
            val c = (today.clone() as Calendar)
            for (i in 0..WINDOW_DAYS) {
                val l = try {
                    LunarCalendar.convertSolarToLunar(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
                } catch (_: Exception) { null }
                if (l != null && l.day == lunarDay) {
                    out.add(
                        CountdownItem(
                            "rm_lunar_day_$lunarDay", 4, emoji, title,
                            fmt(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)) + " · $lunarDay/${l.month} ÂL", i
                        )
                    )
                    break
                }
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        // 5) Ngày lễ / kỷ niệm mặc định của app: chỉ khi bật công tắc "Hiện trong đếm ngược" (Tiện ích > Nhắc ngày lễ & kỷ niệm)
        if (AppPrefs.isCountdownShowHolidays(context)) {
            val enabledIds = AppPrefs.getEnabledHolidayIds(context) // null = tất cả đang bật
            for (h in BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS) {
                if (enabledIds != null && h.id !in enabledIds) continue
                val s = nextLunar(h, today) ?: continue // dùng được cho cả lễ Dương lẫn Âm
                val left = daysUntil(s.first, s.second, s.third, todayMs) ?: continue
                if (left > WINDOW_DAYS) continue
                val tag = if (h.calendarType == HolidayCalendarType.LUNAR) " · ${h.day}/${h.month} ÂL" else ""
                out.add(CountdownItem("hol_${h.id}", 5, "🎊", h.title, fmt(s.first, s.second, s.third) + tag, left))
            }
        }

        // Thứ tự thẻ: kind 0..5. Trong thẻ: sinh nhật của bạn đứng đầu; còn lại quá hạn (số âm) lên đầu, rồi gần nhất trước
        return out.sortedWith(
            compareBy<CountdownItem>(
                { it.kind },
                { if (it.key == "me_bday") 0 else 1 },
                { it.daysLeft },
                { it.title.lowercase() }
            )
        )
    }

    /** Tên thẻ theo [CountdownItem.kind]. */
    fun groupTitle(kind: Int): String = when (kind) {
        0 -> "Sự kiện"
        1 -> "Sinh nhật"
        2 -> "Kỷ niệm"
        3 -> "Hóa đơn"
        4 -> "Mùng 1 & Rằm hằng tháng"
        else -> "Ngày lễ & kỷ niệm mặc định"
    }

    fun overdueCount(items: List<CountdownItem>): Int = items.count { it.daysLeft < 0 }

    /** Chữ nhỏ cạnh tiêu đề thẻ khi thẻ đang thu gọn. */
    fun badgeText(items: List<CountdownItem>): String {
        val overdue = overdueCount(items)
        return when {
            overdue > 0 -> "⚠️ $overdue quá hạn"
            items.isEmpty() -> "Trống"
            else -> "${items.size} mục"
        }
    }

    fun daysLabel(daysLeft: Int): String = when {
        daysLeft < 0 -> "Quá hạn ${-daysLeft} ngày"
        daysLeft == 0 -> "Hôm nay"
        else -> "Còn $daysLeft ngày"
    }
}

private val CdDanger = Color(0xFFFF6B6B)
private val CdWarn = Color(0xFFFFB84D)
private val CdOk = Color(0xFF6FD98B)

/** Mức pha đậm (0..1) cho chữ / dấu tích ở CHẾ ĐỘ SÁNG. Muốn đậm hơn thì tăng số này, nhạt bớt thì giảm. */
private const val CD_LIGHT_DARKEN = 0.30f

/** Chế độ tối giữ nguyên màu; chế độ sáng pha đậm thêm chút để dễ đọc trên nền sáng. */
private fun cdReadable(palette: AdaptivePalette, c: Color, amount: Float = CD_LIGHT_DARKEN): Color =
    if (palette.isDark) c else androidx.compose.ui.graphics.lerp(c, Color.Black, amount)

/**
 * Nội dung thẻ Đếm ngược (đặt trong [CollapsibleSectionCard]). Nhấn đúp vào dòng để mở trang sửa
 * (sự kiện, sinh nhật, kỷ niệm, hóa đơn); "Sinh nhật của bạn" không sửa được.
 * Hóa đơn có nút ✓ mở hộp xác nhận "Đã thanh toán". Sau khi sửa / thanh toán gọi [onChanged] để thẻ tải lại.
 */
@Composable
internal fun CountdownCardContent(
    items: List<CountdownItem>,
    palette: AdaptivePalette,
    accent: Color,
    onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    var paying by remember { mutableStateOf<BillItem?>(null) }
    var editTarget by remember { mutableStateOf<CountdownEditTarget?>(null) }

    val panelShape = RoundedCornerShape(24.dp)
    if (items.isEmpty()) {
        Surface(
            shape = panelShape,
            color = Color.Transparent,
            contentColor = palette.textPrimary,
            modifier = Modifier.fillMaxWidth().glassPanelSurface(palette, accent, panelShape)
        ) {
            Text(
                "Không có mục nào trong ${CountdownHelper.WINDOW_DAYS} ngày tới.\nThêm sự kiện, sinh nhật, kỷ niệm hoặc hóa đơn ở tab Lịch.",
                color = palette.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
        }
    } else {
        // Mỗi loại một thẻ riêng (thứ tự kind 0..5 do CountdownHelper.items sắp sẵn); loại nào trống thì không có thẻ
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            items.groupBy { it.kind }.toSortedMap().forEach { (kind, group) ->
                Surface(
                    shape = panelShape,
                    color = Color.Transparent,
                    contentColor = palette.textPrimary,
                    modifier = Modifier.fillMaxWidth().glassPanelSurface(palette, accent, panelShape)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            CountdownHelper.groupTitle(kind),
                            color = cdReadable(palette, accent),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        group.forEachIndexed { index, entry ->
                            if (index > 0) HorizontalDivider(thickness = 1.dp, color = palette.border)
                            CountdownRow(
                                item = entry,
                                palette = palette,
                                accent = accent,
                                onPay = { b -> paying = b },
                                onEdit = { editTarget = countdownEditTarget(ctx, entry) }
                            )
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { target ->
        val done = { editTarget = null; onChanged() }
        if (target.bill != null) {
            BillDialog(
                palette = palette,
                accent = accent,
                initialDateMillis = System.currentTimeMillis(),
                initialTitle = "",
                editing = target.bill,
                onDismiss = { editTarget = null },
                onSaved = done,
                onDataChanged = {}
            )
        } else if (target.event != null) {
            ManualEventDialog(
                palette = palette,
                accent = accent,
                editing = target.event,
                onDismiss = { editTarget = null },
                onSaved = done
            )
        }
    }

    paying?.let { b ->
        BillPayDialog(
            bill = b,
            palette = palette,
            accent = accent,
            onDismiss = { paying = null },
            onPaid = {
                paying = null
                onChanged()
            }
        )
    }
}

@Composable
private fun CountdownRow(
    item: CountdownItem,
    palette: AdaptivePalette,
    accent: Color,
    onPay: (BillItem) -> Unit,
    onEdit: () -> Unit
) {
    val labelColor = cdReadable(
        palette,
        when {
            item.daysLeft < 0 -> CdDanger
            item.daysLeft <= 3 -> CdWarn
            else -> accent
        }
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            // Nhấn nhanh 2 lần mới mở trang sửa (nhấn 1 lần không làm gì, tránh chạm nhầm)
            .pointerInput(item.key) { detectTapGestures(onDoubleTap = { onEdit() }) }
            .padding(vertical = 8.dp)
    ) {
        Text(item.emoji, fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                color = palette.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.marqueeLine()
            )
            Text(
                item.subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.marqueeLine()
            )
            if (item.note != null) {
                Text(
                    item.note,
                    color = cdReadable(palette, CdOk),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.marqueeLine()
                )
            }
        }
        // Nút "Đã thanh toán" đứng TRƯỚC nhãn ngày, để nhãn (Hôm nay / Còn N ngày) luôn nằm sát mép phải, thẳng hàng giữa các dòng
        val bill = item.bill
        if (bill != null) {
            IconButton(onClick = { onPay(bill) }, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Đã thanh toán",
                    tint = cdReadable(palette, CdOk),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Text(
            CountdownHelper.daysLabel(item.daysLeft),
            color = labelColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
