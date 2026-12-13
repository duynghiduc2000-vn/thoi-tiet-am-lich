package com.mrwind.vn

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// =====================================================================================
//  HÓA ĐƠN
//  - Mỗi hóa đơn có: tên, số tiền, ngày đến hạn của KỲ HIỆN TẠI, chu kỳ lặp (0 / 1 / 3 / 12 tháng),
//    nhắc trước mấy ngày, giờ nhắc, và có ghi vào Sổ thu chi khi thanh toán hay không.
//  - Lưu trong cùng file prefs của AppPrefs (AppPrefs.backupPrefs), khóa "bills_json", BackupHelper sao lưu cùng.
//  - Lịch nhắc (mỗi hóa đơn 1 báo thức, nổ xong tự đặt lần kế tiếp):
//      1) trước hạn [remindDays] ngày, đúng giờ nhắc (nếu remindDays > 0)
//      2) đúng ngày đến hạn, đúng giờ nhắc
//      3) từ ngày hôm sau trở đi: MỖI NGÀY đúng giờ nhắc, cho tới khi bấm "Đã thanh toán"
//  - "Đã thanh toán": hóa đơn lặp thì dời sang kỳ kế tiếp; hóa đơn không lặp thì đánh dấu đã trả và ngừng nhắc.
//    Nếu bật "Ghi vào Sổ thu chi" và sổ đang mở thì ghi 1 khoản chi (danh mục "Hóa đơn") vào ngày thanh toán.
// =====================================================================================

data class BillItem(
    val id: String,
    val name: String,
    /** Số đồng. 0 = chưa nhập số tiền. */
    val amount: Long,
    /** Ngày đến hạn của kỳ hiện tại, dạng yyyy-MM-dd. */
    val dueDate: String,
    /** Ngày trong tháng gốc (1..31), để hóa đơn ngày 31 gặp tháng ngắn thì lùi về cuối tháng rồi tháng sau lại trở về ngày 31. */
    val baseDay: Int,
    /** 0 = không lặp, 1 = hàng tháng, 3 = 3 tháng một lần, 12 = hàng năm. */
    val repeatMonths: Int,
    val remindDays: Int,
    /** Giờ nhắc, tính bằng phút kể từ 00:00. */
    val remindAtMin: Int,
    val logToLedger: Boolean = true,
    /** Chỉ dùng cho hóa đơn không lặp: đã thanh toán. */
    val paid: Boolean = false,
    /** Lần thanh toán gần nhất (millis), 0 = chưa từng. */
    val paidAt: Long = 0L,
    /** Ngày đến hạn của kỳ đã thanh toán gần nhất (yyyy-MM-dd), rỗng = chưa có. Dùng để hiện "Đã thanh toán kỳ ..." và hoàn tác. */
    val lastPaidDue: String = "",
    val createdAt: Long = 0L
) {
    val repeats: Boolean get() = repeatMonths > 0
    val isSettled: Boolean get() = !repeats && paid
}

enum class BillStatus { PAID, OVERDUE, TODAY, UPCOMING }

data class BillPayResult(val ok: Boolean, val ledgerLogged: Boolean, val ledgerNote: String?)

object BillHelper {
    private const val KEY_BILLS = "bills_json"
    private const val CHANNEL_ID = "mrwind_bill_channel"
    private const val DAY_MS = 24L * 60 * 60 * 1000
    const val MAX_BILLS = 200
    const val MAX_NAME_LEN = 40

    const val ACTION_BILL_TRIGGER = "com.mrwind.vn.ACTION_BILL_TRIGGER"
    const val ACTION_BILL_PAID = "com.mrwind.vn.ACTION_BILL_PAID"
    const val EXTRA_BILL_ID = "extra_bill_id"
    const val EXTRA_BILL_DUE = "extra_bill_due"

    /** Tên gợi ý khi thêm hóa đơn (người dùng vẫn có thể tự nhập tên khác). */
    val NAME_SUGGESTIONS = listOf(
        "Điện", "Nước", "Internet", "Điện thoại", "Truyền hình", "Tiền nhà",
        "Gas", "Thẻ tín dụng", "Bảo hiểm", "Học phí", "Vay trả góp"
    )

    /** Số ngày nhắc trước có thể chọn. */
    val REMIND_DAY_OPTIONS = listOf(0, 1, 2, 3, 5, 7, 14)

    /** Chu kỳ lặp (số tháng) có thể chọn. */
    val REPEAT_OPTIONS = listOf(0, 1, 3, 12)

    private val DATE_RE = Regex("""\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])""")

    fun repeatLabel(months: Int): String = when (months) {
        1 -> "Hàng tháng"
        3 -> "3 tháng một lần"
        12 -> "Hàng năm"
        else -> "Không lặp lại"
    }

    // ------------------------------------------------------------------ ngày tháng

    private fun tz(): TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    fun dateKey(y: Int, m1: Int, d: Int): String = String.format(Locale.US, "%04d-%02d-%02d", y, m1, d)

    fun todayKey(): String {
        val c = Calendar.getInstance(tz())
        return dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun keyOfMillis(ms: Long): String {
        val c = Calendar.getInstance(tz()).apply { timeInMillis = ms }
        return dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun isValidDateKey(key: String): Boolean = DATE_RE.matches(key)

    /** Thời điểm [minuteOfDay] của ngày [key] (giờ Việt Nam). */
    private fun millisAt(key: String, minuteOfDay: Int): Long =
        Calendar.getInstance(tz()).apply {
            clear()
            set(
                key.substring(0, 4).toInt(), key.substring(5, 7).toInt() - 1, key.substring(8, 10).toInt(),
                (minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59), 0
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun addDays(key: String, days: Int): String {
        val c = Calendar.getInstance(tz()).apply { timeInMillis = millisAt(key, 0) }
        c.add(Calendar.DAY_OF_MONTH, days)
        return dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Số ngày từ [fromKey] đến [toKey] (âm nếu [toKey] ở trước). */
    fun daysBetween(fromKey: String, toKey: String): Int =
        Math.round((millisAt(toKey, 0) - millisAt(fromKey, 0)).toDouble() / DAY_MS).toInt()

    /** Kỳ kế tiếp sau [due], cộng [months] tháng, giữ ngày [baseDay] (lùi về cuối tháng nếu tháng ngắn). */
    fun nextDueDate(due: String, baseDay: Int, months: Int): String {
        val y = due.substring(0, 4).toInt()
        val m0 = due.substring(5, 7).toInt() - 1
        val idx = y * 12 + m0 + months
        val ny = idx / 12
        val nm = idx % 12
        val maxDay = Calendar.getInstance(tz()).apply { clear(); set(ny, nm, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
        return dateKey(ny, nm + 1, minOf(baseDay.coerceIn(1, 31), maxDay))
    }

    fun displayDate(key: String): String =
        if (isValidDateKey(key)) "${key.substring(8, 10)}/${key.substring(5, 7)}/${key.substring(0, 4)}" else key

    fun timeLabel(minuteOfDay: Int): String =
        String.format(Locale.US, "%02d:%02d", (minuteOfDay / 60).coerceIn(0, 23), minuteOfDay % 60)

    fun remindDaysLabel(days: Int): String = if (days <= 0) "Vào ngày đến hạn" else "$days ngày trước"

    // ------------------------------------------------------------------ trạng thái / chữ hiển thị

    fun statusOf(b: BillItem, today: String = todayKey()): BillStatus {
        if (b.isSettled) return BillStatus.PAID
        val d = daysBetween(today, b.dueDate)
        return when {
            d < 0 -> BillStatus.OVERDUE
            d == 0 -> BillStatus.TODAY
            else -> BillStatus.UPCOMING
        }
    }

    fun statusText(b: BillItem, today: String = todayKey()): String {
        if (b.isSettled) return "Đã thanh toán"
        val d = daysBetween(today, b.dueDate)
        return when {
            d < 0 -> "Quá hạn ${-d} ngày"
            d == 0 -> "Hôm nay đến hạn"
            else -> "Còn $d ngày"
        }
    }

    fun amountText(b: BillItem): String =
        if (b.amount > 0) LedgerStore.formatMoney(b.amount) else "Chưa nhập số tiền"

    fun reminderSummary(b: BillItem): String =
        "Nhắc: ${remindDaysLabel(b.remindDays)} lúc ${timeLabel(b.remindAtMin)} • ${repeatLabel(b.repeatMonths)}"

    /** Chuỗi số (chỉ gồm chữ số) -> số đồng; rỗng = 0; quá lớn hoặc sai = null. */
    fun parseAmount(digits: String): Long? {
        val t = digits.filter { it.isDigit() }
        if (t.isEmpty()) return 0L
        if (t.length > 12) return null
        val v = t.toLongOrNull() ?: return null
        return if (v in 0..LedgerStore.MAX_AMOUNT) v else null
    }

    fun newId(): String = UUID.randomUUID().toString()

    // ------------------------------------------------------------------ lưu trữ

    private fun prefs(context: Context) = AppPrefs.backupPrefs(context)

    private fun toJson(b: BillItem): JSONObject = JSONObject()
        .put("id", b.id)
        .put("name", b.name)
        .put("amount", b.amount)
        .put("due", b.dueDate)
        .put("baseDay", b.baseDay)
        .put("repeat", b.repeatMonths)
        .put("remindDays", b.remindDays)
        .put("remindAt", b.remindAtMin)
        .put("ledger", b.logToLedger)
        .put("paid", b.paid)
        .put("paidAt", b.paidAt)
        .put("lastPaidDue", b.lastPaidDue)
        .put("createdAt", b.createdAt)

    private fun fromJson(o: JSONObject?): BillItem? {
        if (o == null) return null
        val id = o.optString("id").take(64).trim()
        val name = o.optString("name").trim().take(MAX_NAME_LEN)
        val due = o.optString("due")
        if (id.isEmpty() || name.isEmpty() || !isValidDateKey(due)) return null
        val amount = o.optLong("amount", 0L).let { if (it in 0..LedgerStore.MAX_AMOUNT) it else 0L }
        val baseDay = o.optInt("baseDay", due.substring(8, 10).toInt()).let { if (it in 1..31) it else due.substring(8, 10).toInt() }
        val repeat = o.optInt("repeat", 0).let { if (it in REPEAT_OPTIONS) it else 0 }
        return BillItem(
            id = id,
            name = name,
            amount = amount,
            dueDate = due,
            baseDay = baseDay,
            repeatMonths = repeat,
            remindDays = o.optInt("remindDays", 0).coerceIn(0, 30),
            remindAtMin = o.optInt("remindAt", 480).coerceIn(0, 1439),
            logToLedger = o.optBoolean("ledger", true),
            paid = o.optBoolean("paid", false),
            paidAt = o.optLong("paidAt", 0L).coerceAtLeast(0L),
            lastPaidDue = o.optString("lastPaidDue").takeIf { isValidDateKey(it) } ?: "",
            createdAt = o.optLong("createdAt", 0L).coerceAtLeast(0L)
        )
    }

    fun toJsonArray(list: List<BillItem>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        return arr
    }

    /** Đọc danh sách hóa đơn từ JSON (dùng cho cả bộ nhớ và file sao lưu): bỏ mục hỏng, trùng id, vượt giới hạn. */
    fun parseJsonArray(arr: JSONArray?): List<BillItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<BillItem>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_BILLS) break
            val b = fromJson(arr.optJSONObject(i)) ?: continue
            if (seen.add(b.id)) out.add(b)
        }
        return out
    }

    fun loadAll(context: Context): List<BillItem> {
        val raw = prefs(context).getString(KEY_BILLS, "[]") ?: "[]"
        return try {
            parseJsonArray(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, list: List<BillItem>) {
        prefs(context).edit().putString(KEY_BILLS, toJsonArray(list).toString()).apply()
    }

    /** Danh sách để hiển thị: chưa thanh toán xếp theo ngày đến hạn (quá hạn lên đầu), đã thanh toán xuống cuối. */
    fun sorted(list: List<BillItem>): List<BillItem> =
        list.sortedWith(compareBy<BillItem> { it.isSettled }.thenBy { it.dueDate }.thenBy { it.name.lowercase() })

    /** Số hóa đơn chưa thanh toán và đã đến hạn hoặc quá hạn (để hiện huy hiệu nếu cần). */
    fun overdueCount(context: Context): Int {
        val today = todayKey()
        return loadAll(context).count { !it.isSettled && it.dueDate <= today }
    }

    @Synchronized
    fun add(context: Context, bill: BillItem): Boolean {
        val all = loadAll(context)
        if (all.size >= MAX_BILLS) return false
        saveAll(context, all + bill)
        schedule(context, bill)
        return true
    }

    /** Sửa hóa đơn theo id (hủy báo thức cũ, đặt báo thức mới). Không còn bản cũ thì thêm mới. */
    @Synchronized
    fun update(context: Context, bill: BillItem) {
        val all = loadAll(context)
        if (all.none { it.id == bill.id }) {
            add(context, bill)
            return
        }
        saveAll(context, all.map { if (it.id == bill.id) bill else it })
        cancelNotification(context, bill.id)
        schedule(context, bill)
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val all = loadAll(context)
        val target = all.firstOrNull { it.id == id } ?: return
        saveAll(context, all.filter { it.id != id })
        cancelAlarm(context, target.id)
        cancelNotification(context, target.id)
    }

    /** Thay toàn bộ hóa đơn (khôi phục từ file sao lưu) và đặt lại báo thức. */
    @Synchronized
    fun replaceAll(context: Context, list: List<BillItem>) {
        loadAll(context).forEach { cancelAlarm(context, it.id); cancelNotification(context, it.id) }
        saveAll(context, list)
        prefs(context).edit().commit()
        rescheduleAll(context)
    }

    // ------------------------------------------------------------------ thanh toán

    private fun ledgerEntryId(b: BillItem, due: String) = "bill_${b.id}_$due".take(64)

    /**
     * Đánh dấu "Đã thanh toán" cho kỳ hiện tại. [expectedDue] (nếu có) phải trùng ngày đến hạn đang lưu,
     * nhờ vậy bấm nút trên thông báo cũ hai lần không trả nhầm sang kỳ sau.
     * Gọi trên luồng nền (có ghi file Sổ thu chi).
     */
    @Synchronized
    fun markPaid(context: Context, id: String, expectedDue: String? = null): BillPayResult {
        val all = loadAll(context)
        val b = all.firstOrNull { it.id == id } ?: return BillPayResult(false, false, null)
        if (b.isSettled) return BillPayResult(false, false, null)
        if (expectedDue != null && expectedDue != b.dueDate) return BillPayResult(false, false, null)

        var logged = false
        var note: String? = null
        if (b.logToLedger && b.amount > 0) {
            if (LedgerStore.isClosed(context)) {
                note = "Sổ thu chi đang đóng nên chưa ghi khoản chi này"
            } else {
                val entry = LedgerEntry(
                    id = ledgerEntryId(b, b.dueDate),
                    date = todayKey(),
                    amount = b.amount,
                    isIncome = false,
                    category = "bill",
                    note = "Hóa đơn ${b.name}".take(LedgerStore.MAX_NOTE_LEN),
                    createdAt = System.currentTimeMillis()
                )
                logged = try {
                    runBlocking { LedgerStore.upsert(context, entry) }
                } catch (_: Exception) {
                    false
                }
                if (!logged) note = "Chưa ghi được vào Sổ thu chi"
            }
        }

        val now = System.currentTimeMillis()
        val updated = if (b.repeats) {
            b.copy(
                dueDate = nextDueDate(b.dueDate, b.baseDay, b.repeatMonths),
                paid = false, paidAt = now, lastPaidDue = b.dueDate
            )
        } else {
            b.copy(paid = true, paidAt = now, lastPaidDue = b.dueDate)
        }
        saveAll(context, all.map { if (it.id == id) updated else it })
        cancelNotification(context, id)
        schedule(context, updated)
        return BillPayResult(true, logged, note)
    }

    /** Hoàn tác lần "Đã thanh toán" gần nhất (hóa đơn lặp: lùi về kỳ vừa trả). Xóa luôn khoản chi đã ghi trong Sổ thu chi nếu có. */
    @Synchronized
    fun markUnpaid(context: Context, id: String): Boolean {
        val all = loadAll(context)
        val b = all.firstOrNull { it.id == id } ?: return false
        val period = b.lastPaidDue.ifEmpty { if (b.isSettled) b.dueDate else return false }
        if (b.logToLedger && b.amount > 0L && b.paidAt > 0L) {
            try {
                val entry = LedgerEntry(
                    id = ledgerEntryId(b, period),
                    date = keyOfMillis(b.paidAt),
                    amount = b.amount,
                    isIncome = false,
                    category = "bill",
                    note = "",
                    createdAt = 0L
                )
                runBlocking { LedgerStore.delete(context, entry) }
            } catch (_: Exception) {
            }
        }
        val updated = b.copy(dueDate = period, paid = false, paidAt = 0L, lastPaidDue = "")
        saveAll(context, all.map { if (it.id == id) updated else it })
        cancelNotification(context, id)
        schedule(context, updated)
        return true
    }

    /** Dòng "Đã thanh toán kỳ ..." (null nếu chưa thanh toán lần nào): giúp nhận ra đã bấm rồi, tránh bấm nhầm hai lần. */
    fun paidNote(b: BillItem): String? {
        if (b.lastPaidDue.isEmpty() || b.paidAt <= 0L) return null
        val c = Calendar.getInstance(tz()).apply { timeInMillis = b.paidAt }
        val at = String.format(
            Locale.US, "%02d:%02d %02d/%02d",
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1
        )
        return "✓ Đã thanh toán kỳ ${displayDate(b.lastPaidDue)} (lúc $at)"
    }

    /** Vừa thanh toán trong vòng [hours] giờ gần đây (để cảnh báo khi bấm thanh toán tiếp). */
    fun paidRecently(b: BillItem, hours: Int = 72): Boolean =
        b.paidAt > 0L && b.lastPaidDue.isNotEmpty() && System.currentTimeMillis() - b.paidAt < hours * 3_600_000L

    // ------------------------------------------------------------------ báo thức

    /** Thời điểm nhắc kế tiếp sau [now]; null nếu không còn gì để nhắc (hóa đơn không lặp đã trả). */
    fun nextTrigger(b: BillItem, now: Long): Long? {
        if (b.isSettled) return null
        if (b.remindDays > 0) {
            val pre = millisAt(addDays(b.dueDate, -b.remindDays), b.remindAtMin)
            if (now < pre) return pre
        }
        val dueAt = millisAt(b.dueDate, b.remindAtMin)
        if (now < dueAt) return dueAt
        // Đã đến / quá hạn: nhắc mỗi ngày đúng giờ nhắc cho tới khi thanh toán
        val c = Calendar.getInstance(tz()).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, b.remindAtMin / 60)
            set(Calendar.MINUTE, b.remindAtMin % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_MONTH, 1)
        return c.timeInMillis
    }

    private fun triggerIntent(context: Context, id: String, due: String): PendingIntent {
        val intent = Intent(context, BillReceiver::class.java).apply {
            action = ACTION_BILL_TRIGGER
            putExtra(EXTRA_BILL_ID, id)
            putExtra(EXTRA_BILL_DUE, due)
        }
        return PendingIntent.getBroadcast(
            context, ("bill_trg_$id").hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun schedule(context: Context, b: BillItem) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val next = nextTrigger(b, System.currentTimeMillis())
        if (next == null) {
            am.cancel(triggerIntent(context, b.id, b.dueDate))
        } else {
            setAlarm(am, next, triggerIntent(context, b.id, b.dueDate))
        }
    }

    private fun cancelAlarm(context: Context, id: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(triggerIntent(context, id, ""))
    }

    private fun cancelNotification(context: Context, id: String) {
        try {
            NotificationManagerCompat.from(context).cancel(("bill_$id").hashCode())
        } catch (_: SecurityException) {
        }
    }

    /** Gọi khi mở app, sau khởi động lại máy, đổi giờ / múi giờ, cập nhật app. */
    fun rescheduleAll(context: Context) {
        loadAll(context).forEach { schedule(context, it) }
    }

    // ------------------------------------------------------------------ thông báo

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val ch = NotificationChannel(CHANNEL_ID, "Nhắc hóa đơn", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Nhắc thanh toán hóa đơn, báo hằng ngày khi quá hạn cho tới khi bạn bấm Đã thanh toán"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun showNotification(context: Context, b: BillItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)

        val status = statusText(b)
        val overdue = statusOf(b) == BillStatus.OVERDUE
        val title = (if (overdue) "⚠️ " else "🧾 ") + "Hóa đơn ${b.name}"
        val line1 = "${amountText(b)} • Hạn ${displayDate(b.dueDate)}"
        val big = "$line1\n$status" + if (overdue) "\nBạn sẽ được nhắc mỗi ngày cho tới khi bấm Đã thanh toán." else ""

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context, ("bill_open_" + b.id).hashCode(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val payIntent = Intent(context, BillReceiver::class.java).apply {
            action = ACTION_BILL_PAID
            putExtra(EXTRA_BILL_ID, b.id)
            putExtra(EXTRA_BILL_DUE, b.dueDate)
        }
        val payPi = PendingIntent.getBroadcast(
            context, ("bill_pay_" + b.id).hashCode(), payIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText("$line1 • $status")
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentPi)
            .addAction(0, "Đã thanh toán", payPi)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(("bill_" + b.id).hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    // ------------------------------------------------------------------ receiver

    internal fun handleIntent(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_BILL_TRIGGER -> {
                val id = intent.getStringExtra(EXTRA_BILL_ID) ?: return
                val due = intent.getStringExtra(EXTRA_BILL_DUE).orEmpty()
                val b = loadAll(context).firstOrNull { it.id == id } ?: return
                // Báo thức của kỳ cũ (đã thanh toán / đã sửa ngày) thì bỏ qua, chỉ đặt lại lịch đúng
                if (due == b.dueDate && !b.isSettled) showNotification(context, b)
                schedule(context, b)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> rescheduleAll(context)
        }
    }

    internal fun handlePaidAction(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_BILL_ID) ?: return
        val due = intent.getStringExtra(EXTRA_BILL_DUE)
        markPaid(context, id, due)
        cancelNotification(context, id)
    }
}

class BillReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (intent.action == BillHelper.ACTION_BILL_PAID) {
            // Có ghi file Sổ thu chi nên làm trên luồng nền, giữ receiver sống bằng goAsync()
            val pending = goAsync()
            Thread {
                try {
                    BillHelper.handlePaidAction(app, intent)
                } catch (_: Exception) {
                } finally {
                    pending.finish()
                }
            }.start()
        } else {
            BillHelper.handleIntent(app, intent)
        }
    }
}
