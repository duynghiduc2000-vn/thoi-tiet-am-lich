package com.mrwind.vn

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// =====================================================================================
//  THUỐC (MedHelper) - dùng chung hạ tầng nhắc với THÓI QUEN (HabitHelper)
//  - Lưu trong AppPrefs.backupPrefs (khóa "meds_json", "med_logs_json"), BackupHelper sao lưu cùng.
//  - Mỗi thuốc có 1 báo thức: đặt vào lần uống kế tiếp, nổ xong tự đặt lần kế tiếp (giống BillHelper).
//  - Thông báo có nút Đã uống / Báo lại 10 phút / Bỏ qua. Không bấm gì: nhắc lần 1 sau 30 phút, lần 2 sau 50 phút, đủ 60 phút thì ghi "Bỏ lỡ".
//  - Thuốc đã uống hoặc đã bỏ lỡ thì khóa, không bấm hoàn thành / hoàn tác được nữa.
//  - Ghi nhật ký từng liều (đã uống / uống trễ / bỏ qua / bỏ lỡ), tự trừ số thuốc còn lại, nhắc sắp hết.
//  - Ứng dụng chỉ nhắc theo thông tin người dùng nhập, không tư vấn liều dùng.
// =====================================================================================

data class MedItem(
    val id: String,
    val name: String,
    /** Số đơn vị uống mỗi lần (1 viên, 2 viên...). */
    val perDose: Int,
    /** Đơn vị: viên, gói, ml... */
    val unit: String,
    /** 0 = lúc nào cũng được, 1 = trước ăn, 2 = sau ăn, 3 = cùng bữa ăn. */
    val timing: Int,
    /** Các giờ uống, tính bằng phút kể từ 00:00, đã sắp xếp. */
    val times: List<Int>,
    /** 0 = hằng ngày, 1 = cách ngày (tính từ ngày bắt đầu), 2 = theo các thứ trong [daysMask]. */
    val repeat: Int,
    /** Bit 0 = Thứ 2 ... bit 6 = Chủ nhật. */
    val daysMask: Int,
    /** yyyy-MM-dd. */
    val startDate: String,
    /** yyyy-MM-dd, rỗng = dùng liên tục. */
    val endDate: String,
    /** Số đơn vị thuốc còn lại, -1 = không theo dõi. */
    val stock: Int,
    /** Báo khi số thuốc còn đủ dùng ít hơn hoặc bằng bấy nhiêu ngày (0 = không báo). */
    val lowStockDays: Int,
    /** true = báo thức kêu như Việc cần làm. */
    val alarm: Boolean,
    val createdAt: Long
) {
    val doseText: String get() = "$perDose $unit"
}

data class DoseLog(
    val date: String,
    val id: String,
    val minute: Int,
    /** [MedHelper.STATUS_TAKEN] ... [MedHelper.STATUS_MISSED]. */
    val status: Int,
    val at: Long
)

/** Một dòng trong danh sách "Hôm nay" (thuốc hoặc thói quen). */
data class TodayEntry(
    /** 0 = thuốc, 1 = thói quen. */
    val kind: Int,
    val id: String,
    val title: String,
    val sub: String,
    /** Phút trong ngày dùng để sắp xếp; 1440 = cả ngày. */
    val minute: Int,
    val done: Boolean,
    val statusText: String,
    /** Thuốc đã uống hoặc đã bỏ lỡ: thẻ mờ đi và không bấm hoàn thành / hoàn tác được nữa. */
    val locked: Boolean = false
)

data class DayStat(val label: String, val taken: Int, val total: Int)
data class WeekStats(val days: List<DayStat>, val taken: Int, val total: Int, val late: Int, val missed: Int)

/** Dữ liệu trong file sao lưu. */
data class MedBackup(
    val meds: List<MedItem>,
    val habits: List<HabitItem>,
    val doseLogs: List<DoseLog>,
    val habitLogs: Map<String, Int>,
    /** Danh sách tên thuốc / đơn vị / tên thói quen người dùng tự thêm. null = file sao lưu cũ không có mục này. */
    val savedLists: Map<String, List<String>>? = null
)

object MedHelper {
    private const val KEY_MEDS = "meds_json"
    private const val KEY_LOGS = "med_logs_json"
    private const val KEY_LOW_PREFIX = "med_low_notified_"
    private const val CH_NORMAL = "mrwind_med_channel"
    private const val CH_ALARM = "mrwind_med_alarm_channel"

    const val MAX_ITEMS = 50
    const val MAX_NAME_LEN = 40
    const val MAX_UNIT_LEN = 12
    const val MAX_TIMES = 8
    const val MAX_PER_DOSE = 99
    const val MAX_STOCK = 9999
    const val KEEP_DAYS = 120

    const val STATUS_TAKEN = 1
    const val STATUS_LATE = 2
    const val STATUS_SKIPPED = 3
    const val STATUS_MISSED = 4

    private const val LATE_AFTER_MS = 30L * 60 * 1000
    /** Nhắc lần 1 sau 30 phút, lần 2 sau 50 phút (cách lần 1 là 20 phút), hết 60 phút thì ghi bỏ lỡ. */
    private const val NUDGE1_MS = 30L * 60 * 1000
    private const val NUDGE2_MS = 50L * 60 * 1000
    private const val MISS_AFTER_MS = 60L * 60 * 1000
    private const val SNOOZE_MS = 10L * 60 * 1000
    private const val HABIT_LATER_MS = 60L * 60 * 1000
    private const val RING_TIMEOUT_MS = 2L * 60 * 1000

    const val KIND_MED = 0
    const val KIND_HABIT = 1

    const val ACTION_TRIGGER = "com.mrwind.vn.ACTION_MED_TRIGGER"
    const val ACTION_REMIND = "com.mrwind.vn.ACTION_MED_REMIND"
    const val ACTION_TAKEN = "com.mrwind.vn.ACTION_MED_TAKEN"
    const val ACTION_SKIP = "com.mrwind.vn.ACTION_MED_SKIP"
    const val ACTION_SNOOZE = "com.mrwind.vn.ACTION_MED_SNOOZE"
    const val ACTION_MISS = "com.mrwind.vn.ACTION_MED_MISS"
    const val ACTION_HABIT_DONE = "com.mrwind.vn.ACTION_HABIT_DONE"
    const val ACTION_HABIT_LATER = "com.mrwind.vn.ACTION_HABIT_LATER"
    const val ACTION_DISMISS = "com.mrwind.vn.ACTION_MED_DISMISS"
    const val EXTRA_KIND = "extra_med_kind"
    const val EXTRA_ID = "extra_med_id"
    const val EXTRA_DATE = "extra_med_date"
    const val EXTRA_MIN = "extra_med_min"
    const val ACTION_NUDGE = "com.mrwind.vn.ACTION_MED_NUDGE"
    const val EXTRA_STEP = "extra_med_step"

    val UNIT_SUGGESTIONS = listOf("viên", "gói", "ml", "giọt", "ống")
    val NAME_SUGGESTIONS = listOf("Vitamin D3", "Paracetamol", "Omega-3", "Canxi", "Vitamin C", "Men tiêu hóa")
    val COURSE_OPTIONS = listOf(0, 3, 5, 7, 10, 14, 30)
    val DAY_LABELS = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    // ------------------------------------------------------------------ ngày giờ

    private fun tz(): TimeZone = AppTz.local()

    internal fun millisAt(key: String, minuteOfDay: Int): Long =
        Calendar.getInstance(tz()).apply {
            clear()
            set(
                key.substring(0, 4).toInt(), key.substring(5, 7).toInt() - 1, key.substring(8, 10).toInt(),
                (minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59), 0
            )
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /** 0 = Thứ 2 ... 6 = Chủ nhật. */
    internal fun weekdayIndex(key: String): Int {
        val c = Calendar.getInstance(tz()).apply { timeInMillis = millisAt(key, 0) }
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    fun today(): String = BillHelper.todayKey()

    fun hhmm(millis: Long): String {
        val c = Calendar.getInstance(tz()).apply { timeInMillis = millis }
        return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    fun timingLabel(t: Int): String = when (t) {
        1 -> "trước ăn"
        2 -> "sau ăn"
        3 -> "cùng bữa ăn"
        else -> ""
    }

    fun repeatLabel(m: MedItem): String = when (m.repeat) {
        1 -> "cách ngày"
        2 -> if (m.daysMask == 0b1111111) "hằng ngày" else daysMaskLabel(m.daysMask)
        else -> "hằng ngày"
    }

    fun daysMaskLabel(mask: Int): String =
        if (mask and 0x7F == 0x7F) "hằng ngày"
        else DAY_LABELS.filterIndexed { i, _ -> (mask shr i) and 1 == 1 }.joinToString(", ")

    fun courseLabel(days: Int): String = if (days <= 0) "Liên tục" else "$days ngày"

    fun newId(): String = UUID.randomUUID().toString()

    // ------------------------------------------------------------------ danh sách tên / đơn vị người dùng tự thêm

    const val LIST_MED_NAMES = "med_saved_names_json"
    const val LIST_UNITS = "med_saved_units_json"
    const val LIST_HABIT_NAMES = "habit_saved_names_json"
    const val LIST_BILL_NAMES = "bill_saved_names_json"
    private const val MAX_SAVED = 40
    private val SAVED_KEYS = listOf(LIST_MED_NAMES, LIST_UNITS, LIST_HABIT_NAMES, LIST_BILL_NAMES)

    fun loadSaved(context: Context, listKey: String): List<String> = try {
        val a = JSONArray(prefs(context).getString(listKey, "[]") ?: "[]")
        (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }

    private fun writeSaved(context: Context, listKey: String, list: List<String>) {
        prefs(context).edit().putString(listKey, JSONArray(list).toString()).apply()
    }

    /** Tên / đơn vị mới người dùng nhập sẽ được nhớ để chọn lại lần sau. */
    fun addSaved(context: Context, listKey: String, value: String) {
        val v = value.trim().take(MAX_NAME_LEN)
        if (v.isEmpty()) return
        val cur = loadSaved(context, listKey)
        if (cur.any { it.equals(v, ignoreCase = true) }) return
        writeSaved(context, listKey, (cur + v).takeLast(MAX_SAVED))
    }

    fun removeSaved(context: Context, listKey: String, value: String) {
        writeSaved(context, listKey, loadSaved(context, listKey).filter { it != value })
    }

    // ------------------------------------------------------------------ lịch uống

    fun isActiveOn(m: MedItem, date: String): Boolean {
        if (date < m.startDate) return false
        if (m.endDate.isNotEmpty() && date > m.endDate) return false
        return when (m.repeat) {
            1 -> BillHelper.daysBetween(m.startDate, date) % 2 == 0
            2 -> (m.daysMask shr weekdayIndex(date)) and 1 == 1
            else -> true
        }
    }

    /** Liệu trình đã kết thúc (có ngày kết thúc và đã qua). */
    fun isFinished(m: MedItem, todayKey: String = today()): Boolean = m.endDate.isNotEmpty() && todayKey > m.endDate

    /** Lần uống kế tiếp sau [now]: (ngày, giờ-phút). null nếu hết liệu trình. */
    fun nextOccurrence(m: MedItem, now: Long): Pair<String, Int>? {
        if (m.times.isEmpty()) return null
        val today = BillHelper.keyOfMillis(now)
        for (i in 0..400) {
            val d = BillHelper.addDays(today, i)
            if (m.endDate.isNotEmpty() && d > m.endDate) return null
            if (!isActiveOn(m, d)) continue
            for (t in m.times) if (millisAt(d, t) > now) return d to t
        }
        return null
    }

    // ------------------------------------------------------------------ lưu trữ

    private fun prefs(context: Context) = AppPrefs.backupPrefs(context)

    private fun medToJson(m: MedItem): JSONObject = JSONObject()
        .put("id", m.id).put("name", m.name).put("perDose", m.perDose).put("unit", m.unit)
        .put("timing", m.timing).put("times", JSONArray(m.times)).put("repeat", m.repeat)
        .put("mask", m.daysMask).put("start", m.startDate).put("end", m.endDate)
        .put("stock", m.stock).put("lowDays", m.lowStockDays).put("alarm", m.alarm)
        .put("createdAt", m.createdAt)

    private fun medFromJson(o: JSONObject?): MedItem? {
        if (o == null) return null
        val id = o.optString("id").take(64).trim()
        val name = o.optString("name").trim().take(MAX_NAME_LEN)
        val start = o.optString("start")
        if (id.isEmpty() || name.isEmpty() || !BillHelper.isValidDateKey(start)) return null
        val end = o.optString("end").takeIf { BillHelper.isValidDateKey(it) && it >= start } ?: ""
        val times = ArrayList<Int>()
        o.optJSONArray("times")?.let { a ->
            for (i in 0 until a.length()) {
                if (times.size >= MAX_TIMES) break
                val t = a.optInt(i, -1)
                if (t in 0..1439 && t !in times) times.add(t)
            }
        }
        if (times.isEmpty()) return null
        times.sort()
        return MedItem(
            id = id,
            name = name,
            perDose = o.optInt("perDose", 1).coerceIn(1, MAX_PER_DOSE),
            unit = o.optString("unit", "viên").trim().take(MAX_UNIT_LEN).ifEmpty { "viên" },
            timing = o.optInt("timing", 0).coerceIn(0, 3),
            times = times,
            repeat = o.optInt("repeat", 0).coerceIn(0, 2),
            daysMask = o.optInt("mask", 0x7F).and(0x7F),
            startDate = start,
            endDate = end,
            stock = o.optInt("stock", -1).let { if (it < 0) -1 else it.coerceAtMost(MAX_STOCK) },
            lowStockDays = o.optInt("lowDays", 3).coerceIn(0, 30),
            alarm = o.optBoolean("alarm", true),
            createdAt = o.optLong("createdAt", 0L).coerceAtLeast(0L)
        )
    }

    fun toJsonArray(list: List<MedItem>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(medToJson(it)) }
        return arr
    }

    fun parseJsonArray(arr: JSONArray?): List<MedItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<MedItem>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_ITEMS) break
            val m = medFromJson(arr.optJSONObject(i)) ?: continue
            if (seen.add(m.id)) out.add(m)
        }
        return out
    }

    fun loadAll(context: Context): List<MedItem> {
        val raw = prefs(context).getString(KEY_MEDS, "[]") ?: "[]"
        return try {
            parseJsonArray(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, list: List<MedItem>) {
        prefs(context).edit().putString(KEY_MEDS, toJsonArray(list).toString()).apply()
        LockCalendar.refreshForHealth(context) // chỉ vẽ khi thẻ đang chọn có Thuốc / Thói quen
    }

    fun doseLogsToJson(list: List<DoseLog>): JSONArray {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("d", it.date).put("id", it.id).put("m", it.minute).put("s", it.status).put("at", it.at))
        }
        return arr
    }

    fun parseDoseLogs(arr: JSONArray?): List<DoseLog> {
        if (arr == null) return emptyList()
        val out = ArrayList<DoseLog>()
        val cutoff = BillHelper.addDays(today(), -KEEP_DAYS)
        for (i in 0 until arr.length()) {
            if (out.size >= 20000) break
            val o = arr.optJSONObject(i) ?: continue
            val d = o.optString("d")
            val id = o.optString("id").take(64)
            val s = o.optInt("s", 0)
            if (!BillHelper.isValidDateKey(d) || d < cutoff || id.isEmpty() || s !in 1..4) continue
            out.add(DoseLog(d, id, o.optInt("m", 0).coerceIn(0, 1439), s, o.optLong("at", 0L).coerceAtLeast(0L)))
        }
        return out
    }

    fun loadLogs(context: Context): List<DoseLog> {
        val raw = prefs(context).getString(KEY_LOGS, "[]") ?: "[]"
        return try {
            parseDoseLogs(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLogs(context: Context, list: List<DoseLog>) {
        val cutoff = BillHelper.addDays(today(), -KEEP_DAYS)
        val kept = list.filter { it.date >= cutoff }
        prefs(context).edit().putString(KEY_LOGS, doseLogsToJson(kept).toString()).apply()
        LockCalendar.refreshForHealth(context) // chỉ vẽ khi thẻ đang chọn có Thuốc / Thói quen
    }

    @Synchronized
    fun add(context: Context, m: MedItem): Boolean {
        val all = loadAll(context)
        if (all.size >= MAX_ITEMS) return false
        saveAll(context, all + m)
        schedule(context, m)
        return true
    }

    @Synchronized
    fun update(context: Context, m: MedItem) {
        val all = loadAll(context)
        if (all.none { it.id == m.id }) {
            add(context, m)
            return
        }
        saveAll(context, all.map { if (it.id == m.id) m else it })
        cancelNotification(context, m.id)
        schedule(context, m)
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val all = loadAll(context)
        if (all.none { it.id == id }) return
        saveAll(context, all.filter { it.id != id })
        saveLogs(context, loadLogs(context).filter { it.id != id })
        cancelAlarms(context, id)
        cancelNotification(context, id)
    }

    // ------------------------------------------------------------------ sao lưu

    fun exportBackup(context: Context): JSONObject = JSONObject()
        .put("meds", toJsonArray(loadAll(context)))
        .put("doseLogs", doseLogsToJson(loadLogs(context)))
        .put("habits", HabitHelper.toJsonArray(HabitHelper.loadAll(context)))
        .put("habitLogs", HabitHelper.logsToJson(HabitHelper.loadLogs(context)))
        .put("savedLists", JSONObject().also { o ->
            SAVED_KEYS.forEach { k -> o.put(k, JSONArray(loadSaved(context, k))) }
        })

    /** null = file sao lưu cũ không có mục này (giữ nguyên dữ liệu trên máy). */
    fun parseBackup(o: JSONObject?): MedBackup? {
        if (o == null) return null
        return MedBackup(
            meds = parseJsonArray(o.optJSONArray("meds")),
            habits = HabitHelper.parseJsonArray(o.optJSONArray("habits")),
            doseLogs = parseDoseLogs(o.optJSONArray("doseLogs")),
            habitLogs = HabitHelper.parseLogs(o.optJSONObject("habitLogs")),
            savedLists = o.optJSONObject("savedLists")?.let { sl ->
                SAVED_KEYS.associateWith { k ->
                    val a = sl.optJSONArray(k)
                    val out = ArrayList<String>()
                    if (a != null) {
                        for (i in 0 until a.length()) {
                            if (out.size >= MAX_SAVED) break
                            val v = a.optString(i).trim().take(MAX_NAME_LEN)
                            if (v.isNotEmpty() && out.none { it.equals(v, ignoreCase = true) }) out.add(v)
                        }
                    }
                    out as List<String>
                }
            }
        )
    }

    @Synchronized
    fun restore(context: Context, b: MedBackup) {
        loadAll(context).forEach { cancelAlarms(context, it.id); cancelNotification(context, it.id) }
        HabitHelper.loadAll(context).forEach { HabitHelper.cancelAlarms(context, it.id); cancelNotification(context, it.id) }
        saveAll(context, b.meds)
        saveLogs(context, b.doseLogs)
        HabitHelper.replaceData(context, b.habits, b.habitLogs)
        b.savedLists?.forEach { (k, v) -> writeSaved(context, k, v) }
        prefs(context).edit().commit()
        rescheduleAll(context)
    }

    // ------------------------------------------------------------------ ghi nhật ký liều

    fun logOf(logs: List<DoseLog>, id: String, date: String, minute: Int): DoseLog? =
        logs.firstOrNull { it.id == id && it.date == date && it.minute == minute }

    /**
     * Ghi / đổi / xóa trạng thái một liều. [status] null = xóa ghi nhận (hoàn tác).
     * [onlyIfNone] = chỉ ghi khi chưa có ghi nhận nào (dùng cho "Bỏ lỡ" tự động).
     * Tự trừ / hoàn lại số thuốc còn lại. Trả về true nếu có thay đổi.
     */
    @Synchronized
    fun setDose(context: Context, id: String, date: String, minute: Int, status: Int?, onlyIfNone: Boolean = false): Boolean {
        val all = loadAll(context)
        val m = all.firstOrNull { it.id == id } ?: return false
        val logs = loadLogs(context).toMutableList()
        val existing = logOf(logs, id, date, minute)
        if (onlyIfNone && existing != null) return false
        // Đã bỏ lỡ thì khóa: không hoàn tác, không đổi sang đã uống nữa
        if (existing?.status == STATUS_MISSED && !onlyIfNone) return false
        val now = System.currentTimeMillis()
        var st = status
        if (st == STATUS_TAKEN && now - millisAt(date, minute) > LATE_AFTER_MS) st = STATUS_LATE
        val wasUsed = existing != null && (existing.status == STATUS_TAKEN || existing.status == STATUS_LATE)
        val willUse = st == STATUS_TAKEN || st == STATUS_LATE
        if (existing != null) logs.remove(existing)
        if (st != null) logs.add(DoseLog(date, id, minute, st, now))
        saveLogs(context, logs)

        if (m.stock >= 0 && wasUsed != willUse) {
            val newStock = if (willUse) (m.stock - m.perDose).coerceAtLeast(0) else (m.stock + m.perDose).coerceAtMost(MAX_STOCK)
            saveAll(context, all.map { if (it.id == id) m.copy(stock = newStock) else it })
            if (willUse) maybeNotifyLowStock(context, m.copy(stock = newStock))
        }
        cancelNotification(context, id)
        cancelAlarmOf(context, miss(context, id))
        if (st != null) {
            cancelAlarmOf(context, nudge(context, id, date, minute, 1))
            cancelAlarmOf(context, nudge(context, id, date, minute, 2))
            cancelAlarmOf(context, nudge(context, id, date, minute, 3))
        }
        return true
    }

    // ------------------------------------------------------------------ tồn kho

    /** Số ngày còn đủ dùng (làm tròn xuống), null nếu không theo dõi. */
    fun daysOfStock(m: MedItem): Int? {
        if (m.stock < 0) return null
        val perDay = (m.perDose * m.times.size).coerceAtLeast(1)
        return m.stock / perDay
    }

    fun isLowStock(m: MedItem): Boolean {
        if (isFinished(m)) return false
        val d = daysOfStock(m) ?: return false
        return m.lowStockDays > 0 && d <= m.lowStockDays
    }

    fun stockText(m: MedItem): String? {
        if (m.stock < 0) return null
        val d = daysOfStock(m) ?: 0
        return if (m.stock == 0) "Đã hết thuốc" else "Còn ${m.stock} ${m.unit}, đủ ${d} ngày"
    }

    private fun maybeNotifyLowStock(context: Context, m: MedItem) {
        if (!isLowStock(m)) return
        val today = today()
        if (prefs(context).getString(KEY_LOW_PREFIX + m.id, "") == today) return
        prefs(context).edit().putString(KEY_LOW_PREFIX + m.id, today).apply()
        if (!canNotify(context)) return
        ensureChannels(context)
        val text = if (m.stock == 0) "Đã hết thuốc. Nhớ mua thêm hoặc đi tái khám."
        else "Còn ${m.stock} ${m.unit}, đủ dùng khoảng ${daysOfStock(m) ?: 0} ngày. Nhớ mua thêm hoặc đi tái khám."
        val n = NotificationCompat.Builder(context, CH_NORMAL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Sắp hết thuốc ${m.name}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPi(context, "med_low_open_${m.id}"))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(("med_low_" + m.id).hashCode(), n)
        } catch (_: SecurityException) {
        }
    }

    // ------------------------------------------------------------------ dữ liệu cho giao diện

    /** Danh sách "Hôm nay" gộp thuốc và thói quen, xếp theo giờ. */
    fun todayEntries(context: Context): List<TodayEntry> {
        val today = today()
        val now = System.currentTimeMillis()
        val logs = loadLogs(context).filter { it.date == today }
        val out = ArrayList<TodayEntry>()
        loadAll(context).forEach { m ->
            if (!isActiveOn(m, today)) return@forEach
            m.times.forEach { t ->
                val log = logOf(logs, m.id, today, t)
                val st = log?.status
                val missedByTime = st == null && now > millisAt(today, t) + MISS_AFTER_MS
                val status = when (st) {
                    STATUS_TAKEN -> "Đã uống lúc ${hhmm(log?.at ?: 0L)}"
                    STATUS_LATE -> "Uống trễ lúc ${hhmm(log?.at ?: 0L)}"
                    STATUS_SKIPPED -> "Đã bỏ qua"
                    STATUS_MISSED -> "Bỏ lỡ"
                    else -> if (missedByTime) "Bỏ lỡ" else if (now > millisAt(today, t) + LATE_AFTER_MS) "Chưa uống" else ""
                }
                val timing = timingLabel(m.timing)
                out.add(
                    TodayEntry(
                        kind = KIND_MED, id = m.id, title = m.name,
                        sub = if (timing.isEmpty()) m.doseText else "${m.doseText} · $timing",
                        minute = t,
                        done = st == STATUS_TAKEN || st == STATUS_LATE,
                        statusText = status,
                        locked = st == STATUS_TAKEN || st == STATUS_LATE || st == STATUS_MISSED || missedByTime
                    )
                )
            }
        }
        HabitHelper.loadAll(context).forEach { h ->
            if (!HabitHelper.isScheduledOn(h, today)) return@forEach
            val n = HabitHelper.count(context, h.id, today)
            val target = HabitHelper.targetOf(h)
            val streak = HabitHelper.streak(context, h)
            val progress = if (h.kind == 1) "$n/$target ${h.unit}" else ""
            val streakText = if (streak > 0) "Chuỗi $streak ngày" else "Chưa có chuỗi"
            out.add(
                TodayEntry(
                    kind = KIND_HABIT, id = h.id, title = h.name,
                    sub = if (progress.isEmpty()) streakText else "$progress · $streakText",
                    minute = h.times.minOrNull() ?: 1440,
                    done = n >= target,
                    statusText = ""
                )
            )
        }
        return out.sortedWith(compareBy<TodayEntry> { it.minute }.thenBy { it.kind }.thenBy { it.title.lowercase() })
    }

    fun todaySummary(context: Context): String {
        val e = todayEntries(context)
        return "${e.count { it.done }}/${e.size}"
    }

    fun weekStats(context: Context): WeekStats {
        val now = System.currentTimeMillis()
        val today = today()
        val meds = loadAll(context)
        val logs = loadLogs(context)
        val days = ArrayList<DayStat>()
        var taken = 0
        var total = 0
        var late = 0
        var missed = 0
        for (i in 6 downTo 0) {
            val d = BillHelper.addDays(today, -i)
            var dt = 0
            var dn = 0
            meds.forEach { m ->
                if (!isActiveOn(m, d)) return@forEach
                m.times.forEach { t ->
                    val at = millisAt(d, t)
                    if (at > now || at < m.createdAt) return@forEach
                    dn++
                    val st = logOf(logs, m.id, d, t)?.status
                    if (st == STATUS_TAKEN || st == STATUS_LATE) {
                        dt++
                        if (st == STATUS_LATE) late++
                    } else if (st == STATUS_MISSED || st == null) {
                        missed++
                    }
                }
            }
            taken += dt
            total += dn
            val label = DAY_LABELS[weekdayIndex(d)]
            days.add(DayStat(label, dt, dn))
        }
        return WeekStats(days, taken, total, late, missed)
    }

    // ------------------------------------------------------------------ báo thức

    private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    internal fun alarmPi(
        context: Context, action: String, kind: Int, id: String, date: String, minute: Int, code: String, step: Int = 0
    ): PendingIntent {
        val intent = Intent(context, MedReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_STEP, step)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_DATE, date)
            putExtra(EXTRA_MIN, minute)
        }
        return PendingIntent.getBroadcast(
            context, code.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun trigger(context: Context, kind: Int, id: String, date: String, minute: Int) =
        alarmPi(context, ACTION_TRIGGER, kind, id, date, minute, (if (kind == KIND_MED) "med_trg_" else "hab_trg_") + id)

    private fun snooze(context: Context, kind: Int, id: String, date: String, minute: Int) =
        alarmPi(context, ACTION_REMIND, kind, id, date, minute, (if (kind == KIND_MED) "med_snz_" else "hab_snz_") + id)

    private fun miss(context: Context, id: String) =
        alarmPi(context, ACTION_MISS, KIND_MED, id, "", 0, "med_mis_$id")

    /** Mốc [step] (1 = nhắc lần 1, 2 = nhắc lần 2, 3 = ghi bỏ lỡ) cho một liều cụ thể. */
    private fun nudge(context: Context, id: String, date: String, minute: Int, step: Int) =
        alarmPi(context, ACTION_NUDGE, KIND_MED, id, date, minute, "med_nud${step}_${id}_${date}_$minute", step)

    private fun cancelAlarmOf(context: Context, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pi)
    }

    fun schedule(context: Context, m: MedItem) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val next = nextOccurrence(m, System.currentTimeMillis())
        if (next == null) {
            am.cancel(trigger(context, KIND_MED, m.id, "", 0))
        } else {
            setAlarm(am, millisAt(next.first, next.second), trigger(context, KIND_MED, m.id, next.first, next.second))
        }
    }

    internal fun scheduleAt(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        setAlarm(am, at, pi)
    }

    fun cancelAlarms(context: Context, id: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(trigger(context, KIND_MED, id, "", 0))
        am.cancel(snooze(context, KIND_MED, id, "", 0))
        am.cancel(miss(context, id))
    }

    fun rescheduleAll(context: Context) {
        loadAll(context).forEach { schedule(context, it) }
        reschedulePendingNudges(context)
        HabitHelper.rescheduleAll(context)
    }

    // ------------------------------------------------------------------ thông báo

    internal fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmSoundUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_NORMAL, "Nhắc thuốc và thói quen", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Nhắc uống thuốc, nhắc thói quen, báo sắp hết thuốc"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Báo thức thuốc và thói quen", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Chuông và rung như báo thức khi tới giờ uống thuốc"
                setSound(
                    alarmSoundUri(),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 600, 800, 600, 800)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    internal fun openAppPi(context: Context, code: String): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, code.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.canUseFullScreenIntent()
    }

    private fun actionPi(context: Context, action: String, kind: Int, id: String, date: String, minute: Int) =
        alarmPi(context, action, kind, id, date, minute, "act_${kind}_${action}_$id")

    /**
     * Hiện thông báo cho một liều thuốc hoặc một lần nhắc thói quen.
     * [ringing] = kiểu báo thức (chuông luồng báo thức, kêu lặp, mở màn hình báo thức).
     */
    internal fun postReminder(
        context: Context, kind: Int, id: String, date: String, minute: Int,
        title: String, text: String, ringing: Boolean,
        positiveLabel: String, positiveAction: String, laterLabel: String, laterAction: String,
        skipLabel: String?, skipAction: String?
    ) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val notifId = ((if (kind == KIND_MED) "med_" else "hab_") + id).hashCode()

        val builder = NotificationCompat.Builder(context, if (ringing) CH_ALARM else CH_NORMAL)
            .setSmallIcon(if (ringing) android.R.drawable.ic_lock_idle_alarm else android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(if (ringing) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (ringing) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, positiveLabel, actionPi(context, positiveAction, kind, id, date, minute))
            .addAction(0, laterLabel, actionPi(context, laterAction, kind, id, date, minute))
        if (skipLabel != null && skipAction != null) {
            builder.addAction(0, skipLabel, actionPi(context, skipAction, kind, id, date, minute))
        }

        if (ringing) {
            val ringIntent = Intent(context, MedAlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_DATE, date)
                putExtra(EXTRA_MIN, minute)
            }
            val ringPi = PendingIntent.getActivity(
                context, ("ring_${kind}_$id").hashCode(), ringIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setContentIntent(ringPi)
                .setOngoing(true)
                .setAutoCancel(false)
                .setTimeoutAfter(RING_TIMEOUT_MS)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                builder.setSound(alarmSoundUri(), AudioManager.STREAM_ALARM)
                    .setVibrate(longArrayOf(0, 800, 600, 800, 600, 800))
            }
            if (canUseFullScreenIntent(context)) builder.setFullScreenIntent(ringPi, true)
        } else {
            builder.setContentIntent(openAppPi(context, "med_open_$id"))
                .setAutoCancel(true)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        val n = builder.build()
        if (ringing) n.flags = n.flags or Notification.FLAG_INSISTENT
        try {
            NotificationManagerCompat.from(context).notify(notifId, n)
        } catch (_: SecurityException) {
        }
    }

    internal fun cancelNotification(context: Context, id: String) {
        try {
            val nm = NotificationManagerCompat.from(context)
            nm.cancel(("med_$id").hashCode())
            nm.cancel(("hab_$id").hashCode())
        } catch (_: SecurityException) {
        }
    }

    private fun showMedReminder(context: Context, m: MedItem, date: String, minute: Int, scheduleNudge: Boolean = true) {
        val timing = timingLabel(m.timing)
        val sb = StringBuilder("${m.doseText}")
        if (timing.isNotEmpty()) sb.append(" · ").append(timing)
        stockText(m)?.let { sb.append("\n").append(it) }
        postReminder(
            context, KIND_MED, m.id, date, minute,
            title = "Đến giờ uống ${m.name} (${BillHelper.timeLabel(minute)})",
            text = sb.toString(),
            ringing = m.alarm,
            positiveLabel = "Đã uống", positiveAction = ACTION_TAKEN,
            laterLabel = "Báo lại 10 phút", laterAction = ACTION_SNOOZE,
            skipLabel = "Bỏ qua", skipAction = ACTION_SKIP
        )
        // Không phản hồi: 30 phút sau nhắc lần 1, 60 phút sau nhắc lần 2 và ghi "Bỏ lỡ"
        if (scheduleNudge) scheduleNudgeStep(context, m.id, date, minute, 1)
    }

    private fun stepOffset(step: Int): Long = when (step) {
        1 -> NUDGE1_MS
        2 -> NUDGE2_MS
        else -> MISS_AFTER_MS
    }

    /** Đặt mốc [step] vào giờ uống + 30 / 50 / 60 phút (nếu đã quá giờ thì chạy sau 1 giây). */
    private fun scheduleNudgeStep(context: Context, id: String, date: String, minute: Int, step: Int) {
        val at = maxOf(millisAt(date, minute) + stepOffset(step), System.currentTimeMillis() + 1000L)
        scheduleAt(context, at, nudge(context, id, date, minute, step))
    }

    private fun missedText(m: MedItem, minute: Int) = "Bạn đã bỏ lỡ cữ ${m.name} vào lúc ${BillHelper.timeLabel(minute)}! Uống ngay nhé!"

    /** Nhắc lần 1 và lần 2: vẫn có nút Đã uống / Báo lại / Bỏ qua. Nếu đã bật báo thức thì kêu như báo thức. */
    private fun showNudge(context: Context, m: MedItem, date: String, minute: Int) {
        postReminder(
            context, KIND_MED, m.id, date, minute,
            title = "Bỏ lỡ cữ ${m.name}",
            text = missedText(m, minute),
            ringing = m.alarm,
            positiveLabel = "Đã uống", positiveAction = ACTION_TAKEN,
            laterLabel = "Báo lại 10 phút", laterAction = ACTION_SNOOZE,
            skipLabel = "Bỏ qua", skipAction = ACTION_SKIP
        )
    }

    /** Sau khởi động lại máy: đặt lại lần nhắc còn dang dở của các liều hôm nay chưa uống. */
    private fun reschedulePendingNudges(context: Context) {
        val today = today()
        val now = System.currentTimeMillis()
        val logs = loadLogs(context).filter { it.date == today }
        loadAll(context).forEach { m ->
            if (!isActiveOn(m, today)) return@forEach
            m.times.forEach { t ->
                val at = millisAt(today, t)
                if (now < at || now >= at + MISS_AFTER_MS || logOf(logs, m.id, today, t) != null) return@forEach
                scheduleNudgeStep(context, m.id, today, t, if (now < at + NUDGE1_MS) 1 else if (now < at + NUDGE2_MS) 2 else 3)
            }
        }
    }

    // ------------------------------------------------------------------ receiver

    internal fun handleIntent(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val kind = intent.getIntExtra(EXTRA_KIND, KIND_MED)
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val date = intent.getStringExtra(EXTRA_DATE).orEmpty()
        val minute = intent.getIntExtra(EXTRA_MIN, 0)

        when (action) {
            ACTION_TRIGGER, ACTION_REMIND -> {
                if (id.isEmpty()) return
                if (kind == KIND_MED) {
                    val m = loadAll(context).firstOrNull { it.id == id } ?: return
                    if (date.isNotEmpty() && BillHelper.isValidDateKey(date) &&
                        isActiveOn(m, date) && minute in m.times &&
                        logOf(loadLogs(context), id, date, minute) == null
                    ) {
                        showMedReminder(context, m, date, minute, scheduleNudge = action == ACTION_TRIGGER)
                    }
                    if (action == ACTION_TRIGGER) schedule(context, m)
                } else {
                    HabitHelper.onTrigger(context, id, date, minute, reschedule = action == ACTION_TRIGGER)
                }
            }
            ACTION_TAKEN -> setDose(context, id, date, minute, STATUS_TAKEN)
            ACTION_SKIP -> setDose(context, id, date, minute, STATUS_SKIPPED)
            ACTION_SNOOZE -> {
                cancelNotification(context, id)
                scheduleAt(context, System.currentTimeMillis() + SNOOZE_MS, snooze(context, KIND_MED, id, date, minute))
            }
            ACTION_NUDGE -> {
                if (kind != KIND_MED || id.isEmpty() || !BillHelper.isValidDateKey(date)) return
                val m = loadAll(context).firstOrNull { it.id == id } ?: return
                if (!isActiveOn(m, date) || minute !in m.times) return
                if (logOf(loadLogs(context), id, date, minute) != null) return
                when (intent.getIntExtra(EXTRA_STEP, 1)) {
                    1 -> {
                        showNudge(context, m, date, minute)
                        scheduleNudgeStep(context, id, date, minute, 2)
                    }
                    2 -> {
                        showNudge(context, m, date, minute)
                        scheduleNudgeStep(context, id, date, minute, 3)
                    }
                    else -> {
                        // Đủ 2 lần nhắc mà vẫn chưa bấm: ghi "Bỏ lỡ", tắt thông báo, không nhắc nữa
                        setDose(context, id, date, minute, STATUS_MISSED, onlyIfNone = true)
                        cancelNotification(context, id)
                    }
                }
            }
            ACTION_MISS -> {
                if (date.isNotEmpty() && BillHelper.isValidDateKey(date)) {
                    setDose(context, id, date, minute, STATUS_MISSED, onlyIfNone = true)
                }
                cancelNotification(context, id)
            }
            ACTION_HABIT_DONE -> HabitHelper.markFromNotification(context, id)
            ACTION_HABIT_LATER -> {
                cancelNotification(context, id)
                scheduleAt(
                    context, System.currentTimeMillis() + HABIT_LATER_MS,
                    alarmPi(context, ACTION_REMIND, KIND_HABIT, id, date, minute, "hab_snz_$id")
                )
            }
            ACTION_DISMISS -> cancelNotification(context, id)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> rescheduleAll(context)
        }
    }

    internal fun laterMillis(kind: Int): Long = if (kind == KIND_MED) SNOOZE_MS else HABIT_LATER_MS
}

class MedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                MedHelper.handleIntent(app, intent)
            } catch (_: Exception) {
            } finally {
                // Vẽ hình khóa xong mới kết thúc receiver (không đổi gì thì không ghi lại hình nền)
                if (LockCalendar.mode(app) == LockCalendar.MODE_BRIEF) {
                    LockCalendar.refreshAsync(app) { pending.finish() }
                } else {
                    pending.finish()
                }
            }
        }.start()
    }
}
