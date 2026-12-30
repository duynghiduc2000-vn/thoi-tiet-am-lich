package com.mrwind.vn

import android.app.AlarmManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// =====================================================================================
//  THÓI QUEN
//  - Hai kiểu: 0 = xong / chưa xong trong ngày, 1 = đếm số lượng (ví dụ 8 ly nước).
//  - Chọn các ngày thực hiện trong tuần, tối đa vài giờ nhắc mỗi ngày.
//  - "Nhắc mềm": đã đạt mục tiêu hôm nay thì các giờ nhắc còn lại tự im.
//  - Chuỗi ngày: số ngày liên tiếp (chỉ tính các ngày có lịch) đã đạt mục tiêu; hôm nay chưa đạt thì chưa làm đứt chuỗi.
//  - Lưu trong AppPrefs.backupPrefs, khóa "habits_json" và "habit_logs_json", sao lưu cùng BackupHelper.
// =====================================================================================

data class HabitItem(
    val id: String,
    val name: String,
    /** 0 = xong / chưa xong, 1 = đếm số lượng. */
    val kind: Int,
    /** Mục tiêu mỗi ngày (chỉ dùng khi kind = 1). */
    val target: Int,
    val unit: String,
    /** Bit 0 = Thứ 2 ... bit 6 = Chủ nhật. */
    val daysMask: Int,
    /** Các giờ nhắc (phút trong ngày), có thể rỗng = không nhắc. */
    val times: List<Int>,
    val softRemind: Boolean,
    val alarm: Boolean,
    val createdAt: Long
)

object HabitHelper {
    private const val KEY_HABITS = "habits_json"
    private const val KEY_LOGS = "habit_logs_json"

    const val MAX_ITEMS = 30
    const val MAX_NAME_LEN = 40
    const val MAX_UNIT_LEN = 12
    const val MAX_TARGET = 999
    const val MAX_TIMES = 8

    val NAME_SUGGESTIONS = listOf("Uống đủ nước", "Đi bộ 30 phút", "Đọc sách 15 phút", "Ngủ trước 23:00", "Thiền", "Tập thể dục")

    private fun prefs(context: Context) = AppPrefs.backupPrefs(context)

    fun targetOf(h: HabitItem): Int = if (h.kind == 1) h.target.coerceIn(1, MAX_TARGET) else 1

    fun isScheduledOn(h: HabitItem, date: String): Boolean {
        if (h.createdAt > 0L && date < BillHelper.keyOfMillis(h.createdAt)) return false
        return (h.daysMask shr MedHelper.weekdayIndex(date)) and 1 == 1
    }

    // ------------------------------------------------------------------ lưu trữ

    private fun toJson(h: HabitItem): JSONObject = JSONObject()
        .put("id", h.id).put("name", h.name).put("kind", h.kind).put("target", h.target)
        .put("unit", h.unit).put("mask", h.daysMask).put("times", JSONArray(h.times))
        .put("soft", h.softRemind).put("alarm", h.alarm).put("createdAt", h.createdAt)

    private fun fromJson(o: JSONObject?): HabitItem? {
        if (o == null) return null
        val id = o.optString("id").take(64).trim()
        val name = o.optString("name").trim().take(MAX_NAME_LEN)
        if (id.isEmpty() || name.isEmpty()) return null
        val times = ArrayList<Int>()
        o.optJSONArray("times")?.let { a ->
            for (i in 0 until a.length()) {
                if (times.size >= MAX_TIMES) break
                val t = a.optInt(i, -1)
                if (t in 0..1439 && t !in times) times.add(t)
            }
        }
        times.sort()
        val kind = o.optInt("kind", 0).coerceIn(0, 1)
        return HabitItem(
            id = id,
            name = name,
            kind = kind,
            target = o.optInt("target", 1).coerceIn(1, MAX_TARGET),
            unit = o.optString("unit", "").trim().take(MAX_UNIT_LEN),
            daysMask = o.optInt("mask", 0x7F).and(0x7F).let { if (it == 0) 0x7F else it },
            times = times,
            softRemind = o.optBoolean("soft", true),
            alarm = o.optBoolean("alarm", false),
            createdAt = o.optLong("createdAt", 0L).coerceAtLeast(0L)
        )
    }

    fun toJsonArray(list: List<HabitItem>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        return arr
    }

    fun parseJsonArray(arr: JSONArray?): List<HabitItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<HabitItem>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_ITEMS) break
            val h = fromJson(arr.optJSONObject(i)) ?: continue
            if (seen.add(h.id)) out.add(h)
        }
        return out
    }

    fun loadAll(context: Context): List<HabitItem> {
        val raw = prefs(context).getString(KEY_HABITS, "[]") ?: "[]"
        return try {
            parseJsonArray(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, list: List<HabitItem>) {
        prefs(context).edit().putString(KEY_HABITS, toJsonArray(list).toString()).apply()
        LockCalendar.refreshForHealth(context) // chỉ vẽ khi thẻ đang chọn có Thuốc / Thói quen
    }

    // Nhật ký: khóa "yyyy-MM-dd|id" -> số lượng đã làm trong ngày

    fun logsToJson(map: Map<String, Int>): JSONObject {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        return o
    }

    fun parseLogs(o: JSONObject?): Map<String, Int> {
        if (o == null) return emptyMap()
        val cutoff = BillHelper.addDays(MedHelper.today(), -MedHelper.KEEP_DAYS)
        val out = HashMap<String, Int>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (out.size >= 20000) break
            if (k.length < 12 || k[10] != '|') continue
            val d = k.substring(0, 10)
            if (!BillHelper.isValidDateKey(d) || d < cutoff) continue
            val v = o.optInt(k, 0)
            if (v > 0) out[k] = v.coerceAtMost(MAX_TARGET)
        }
        return out
    }

    fun loadLogs(context: Context): Map<String, Int> {
        val raw = prefs(context).getString(KEY_LOGS, "{}") ?: "{}"
        return try {
            parseLogs(JSONObject(raw))
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveLogs(context: Context, map: Map<String, Int>) {
        val cutoff = BillHelper.addDays(MedHelper.today(), -MedHelper.KEEP_DAYS)
        val kept = map.filterKeys { it.length >= 10 && it.substring(0, 10) >= cutoff }
        prefs(context).edit().putString(KEY_LOGS, logsToJson(kept).toString()).apply()
        LockCalendar.refreshForHealth(context) // chỉ vẽ khi thẻ đang chọn có Thuốc / Thói quen
    }

    @Synchronized
    fun replaceData(context: Context, habits: List<HabitItem>, logs: Map<String, Int>) {
        saveAll(context, habits)
        saveLogs(context, logs)
    }

    @Synchronized
    fun add(context: Context, h: HabitItem): Boolean {
        val all = loadAll(context)
        if (all.size >= MAX_ITEMS) return false
        saveAll(context, all + h)
        schedule(context, h)
        return true
    }

    @Synchronized
    fun update(context: Context, h: HabitItem) {
        val all = loadAll(context)
        if (all.none { it.id == h.id }) {
            add(context, h)
            return
        }
        saveAll(context, all.map { if (it.id == h.id) h else it })
        MedHelper.cancelNotification(context, h.id)
        schedule(context, h)
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val all = loadAll(context)
        if (all.none { it.id == id }) return
        saveAll(context, all.filter { it.id != id })
        saveLogs(context, loadLogs(context).filterKeys { !it.endsWith("|$id") })
        cancelAlarms(context, id)
        MedHelper.cancelNotification(context, id)
    }

    // ------------------------------------------------------------------ đếm / chuỗi

    private fun key(date: String, id: String) = "$date|$id"

    fun count(context: Context, id: String, date: String): Int = loadLogs(context)[key(date, id)] ?: 0

    @Synchronized
    fun setCount(context: Context, id: String, date: String, n: Int) {
        val logs = loadLogs(context).toMutableMap()
        val v = n.coerceIn(0, MAX_TARGET)
        if (v == 0) logs.remove(key(date, id)) else logs[key(date, id)] = v
        saveLogs(context, logs)
        if (date == MedHelper.today()) {
            val h = loadAll(context).firstOrNull { it.id == id }
            if (h != null && v >= targetOf(h)) MedHelper.cancelNotification(context, id)
        }
    }

    fun addCount(context: Context, id: String, date: String, delta: Int) =
        setCount(context, id, date, count(context, id, date) + delta)

    fun isDone(context: Context, h: HabitItem, date: String): Boolean = count(context, h.id, date) >= targetOf(h)

    /** Chuỗi ngày liên tiếp đang có (chỉ tính các ngày có lịch). */
    fun streak(context: Context, h: HabitItem): Int {
        val logs = loadLogs(context)
        val target = targetOf(h)
        val today = MedHelper.today()
        var s = 0
        for (i in 0 until MedHelper.KEEP_DAYS) {
            val d = BillHelper.addDays(today, -i)
            if (!((h.daysMask shr MedHelper.weekdayIndex(d)) and 1 == 1)) continue
            val done = (logs[key(d, h.id)] ?: 0) >= target
            if (done) s++
            else if (i == 0) continue // hôm nay chưa đạt: chưa đứt chuỗi
            else break
        }
        return s
    }

    /** 7 ngày gần nhất (cũ -> mới): 0 = không có lịch, 1 = đã đạt, 2 = chưa đạt. */
    fun lastSevenDays(context: Context, h: HabitItem): List<Int> {
        val logs = loadLogs(context)
        val target = targetOf(h)
        val today = MedHelper.today()
        return (6 downTo 0).map { i ->
            val d = BillHelper.addDays(today, -i)
            if (!((h.daysMask shr MedHelper.weekdayIndex(d)) and 1 == 1)) 0
            else if ((logs[key(d, h.id)] ?: 0) >= target) 1 else 2
        }
    }

    // ------------------------------------------------------------------ báo thức

    /** Lần nhắc kế tiếp sau [now]: (ngày, giờ-phút); null nếu không đặt giờ nhắc. */
    fun nextOccurrence(h: HabitItem, now: Long): Pair<String, Int>? {
        if (h.times.isEmpty()) return null
        val today = BillHelper.keyOfMillis(now)
        for (i in 0..14) {
            val d = BillHelper.addDays(today, i)
            if (!((h.daysMask shr MedHelper.weekdayIndex(d)) and 1 == 1)) continue
            for (t in h.times) if (MedHelper.millisAt(d, t) > now) return d to t
        }
        return null
    }

    fun schedule(context: Context, h: HabitItem) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val next = nextOccurrence(h, System.currentTimeMillis())
        if (next == null) {
            am.cancel(MedHelper.trigger(context, MedHelper.KIND_HABIT, h.id, "", 0))
        } else {
            MedHelper.scheduleAt(
                context, MedHelper.millisAt(next.first, next.second),
                MedHelper.trigger(context, MedHelper.KIND_HABIT, h.id, next.first, next.second)
            )
        }
    }

    fun cancelAlarms(context: Context, id: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(MedHelper.trigger(context, MedHelper.KIND_HABIT, id, "", 0))
        am.cancel(MedHelper.alarmPi(context, MedHelper.ACTION_REMIND, MedHelper.KIND_HABIT, id, "", 0, "hab_snz_$id"))
    }

    fun rescheduleAll(context: Context) {
        loadAll(context).forEach { schedule(context, it) }
    }

    // ------------------------------------------------------------------ thông báo

    internal fun onTrigger(context: Context, id: String, date: String, minute: Int, reschedule: Boolean) {
        val h = loadAll(context).firstOrNull { it.id == id } ?: return
        val today = MedHelper.today()
        // Nhắc trễ (báo lại) hoặc lệch ngày: chỉ nhắc nếu hôm nay có lịch
        if (isScheduledOn(h, today)) {
            val n = count(context, id, today)
            val target = targetOf(h)
            val skip = h.softRemind && n >= target
            if (!skip) {
                val text = if (h.kind == 1) {
                    "Mới $n/$target ${h.unit}".trim() + (streakLine(context, h))
                } else {
                    "Hôm nay bạn chưa làm." + streakLine(context, h)
                }
                MedHelper.postReminder(
                    context, MedHelper.KIND_HABIT, id, date, minute,
                    title = h.name,
                    text = text,
                    ringing = h.alarm,
                    positiveLabel = if (h.kind == 1) "+1 ${h.unit}".trim() else "Đã xong",
                    positiveAction = MedHelper.ACTION_HABIT_DONE,
                    laterLabel = "Nhắc lại sau 1 giờ", laterAction = MedHelper.ACTION_HABIT_LATER,
                    skipLabel = null, skipAction = null
                )
            }
        }
        if (reschedule) schedule(context, h)
    }

    private fun streakLine(context: Context, h: HabitItem): String {
        val s = streak(context, h)
        return if (s > 0) " Chuỗi hiện tại $s ngày." else ""
    }

    /** Bấm nút trên thông báo: kiểu xong / chưa thì đánh dấu xong, kiểu đếm thì cộng 1. */
    fun markFromNotification(context: Context, id: String) {
        val h = loadAll(context).firstOrNull { it.id == id } ?: return
        val today = MedHelper.today()
        if (h.kind == 1) addCount(context, id, today, 1) else setCount(context, id, today, 1)
        MedHelper.cancelNotification(context, id)
    }
}
