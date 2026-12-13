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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class EventRepeat(val key: String, val label: String) {
    NEVER("never", "Không bao giờ"),
    DAILY("daily", "Hàng ngày"),
    MONTHLY("monthly", "Hàng tháng"),
    YEARLY("yearly", "Hàng năm");

    companion object {
        fun fromKey(key: String?): EventRepeat = values().firstOrNull { it.key == key } ?: NEVER
    }
}

/**
 * Sự kiện thêm thủ công.
 * - allDay = true: startMillis = 00:00 ngày bắt đầu, endMillis = 23:59:59.999 ngày kết thúc.
 * - reminderMinutes: 0 = ngay lúc sự kiện, 5/10/30/60 hoặc số phút tùy chọn.
 *   Sự kiện cả ngày được nhắc theo mốc 08:00 sáng của ngày diễn ra.
 */
data class ManualEvent(
    val id: String,
    val title: String,
    val description: String,
    val allDay: Boolean,
    val startMillis: Long,
    val endMillis: Long,
    val reminderMinutes: Int,
    val repeat: EventRepeat,
    /**
     * "event" = sự kiện thường; "anniversary" = kỷ niệm dương lịch (lặp hằng năm);
     * "birthday" / "lunar" = sự kiện ảo sinh ra từ danh sách sinh nhật / kỷ niệm Âm lịch (không lưu ở đây).
     */
    val kind: String = "event",
    /** Giờ nhắc (phút kể từ 00:00) cho sự kiện cả ngày; -1 = mặc định 08:00. */
    val remindAtMin: Int = -1,
    /** Với sự kiện ảo: id gốc trong danh sách sinh nhật / kỷ niệm Âm lịch. */
    val srcId: String? = null,
    /** Với sự kiện ảo: thông tin để hiển thị / sửa (ngày, tháng; tháng nhuận). */
    val srcDay: Int = 0,
    val srcMonth: Int = 0,
    val srcLeap: Boolean = false
)

/** Một lần diễn ra cụ thể của sự kiện (sự kiện lặp lại sinh ra nhiều occurrence). */
data class EventOccurrence(
    val event: ManualEvent,
    val startMillis: Long,
    val endMillis: Long
)

object ManualEventHelper {
    // Lưu chung file prefs của AppPrefs (AppPrefs.backupPrefs) để BackupHelper sao lưu / khôi phục cùng dữ liệu app
    private const val KEY_EVENTS = "manual_events_json"
    private const val CHANNEL_ID = "mrwind_manual_event_channel"
    private const val ALL_DAY_REMINDER_HOUR = 8
    private const val DAY_MS = 24L * 60 * 60 * 1000

    const val ACTION_EVENT_TRIGGER = "com.mrwind.vn.ACTION_MANUAL_EVENT_TRIGGER"
    const val ACTION_EVENT_EXPIRE = "com.mrwind.vn.ACTION_MANUAL_EVENT_EXPIRE"
    const val EXTRA_EVENT_ID = "extra_manual_event_id"
    const val EXTRA_OCCURRENCE_START = "extra_manual_event_occ_start"

    /** Các mức nhắc có sẵn (phút). Ngoài ra người dùng có thể nhập tùy chọn. */
    val REMINDER_PRESETS = listOf(0, 5, 10, 30, 60)
    const val DEFAULT_REMINDER_MINUTES = 10

    private fun tz(): TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private fun cal(millis: Long): Calendar =
        Calendar.getInstance(tz()).apply { timeInMillis = millis }

    private fun fmt(pattern: String) =
        SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = tz() }

    fun newId(): String = UUID.randomUUID().toString()

    fun reminderLabel(min: Int): String = when {
        min <= 0 -> "Ngay lúc sự kiện diễn ra"
        min % 1440 == 0 -> "Trước ${min / 1440} ngày"
        min % 60 == 0 -> "Trước ${min / 60} tiếng"
        else -> "Trước $min phút"
    }

    // ------------------------------------------------------------------ storage

    private fun prefs(context: Context) = AppPrefs.backupPrefs(context)

    fun loadAll(context: Context): List<ManualEvent> {
        val raw = prefs(context).getString(KEY_EVENTS, "[]") ?: "[]"
        val out = mutableListOf<ManualEvent>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                if (id.isBlank()) continue
                out.add(
                    ManualEvent(
                        id = id,
                        title = o.optString("title", ""),
                        description = o.optString("description", ""),
                        allDay = o.optBoolean("allDay", false),
                        startMillis = o.optLong("start", 0L),
                        endMillis = o.optLong("end", 0L),
                        reminderMinutes = o.optInt("reminder", DEFAULT_REMINDER_MINUTES),
                        repeat = EventRepeat.fromKey(o.optString("repeat")),
                        kind = o.optString("kind", "event").takeIf { it == "anniversary" } ?: "event",
                        remindAtMin = o.optInt("remindAt", -1)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun saveAll(context: Context, events: List<ManualEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("description", e.description)
                    put("allDay", e.allDay)
                    put("start", e.startMillis)
                    put("end", e.endMillis)
                    put("reminder", e.reminderMinutes)
                    put("repeat", e.repeat.key)
                    put("kind", e.kind)
                    put("remindAt", e.remindAtMin)
                }
            )
        }
        prefs(context).edit().putString(KEY_EVENTS, arr.toString()).apply()
    }

    /** Vẽ lại widget kiểu "Sự kiện" ngay khi danh sách sự kiện đổi (không đợi chu kỳ cập nhật của launcher). */
    private fun refreshWidgets(context: Context) {
        try {
            WidgetStyles.updateAllFixedStyles(context)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun add(context: Context, event: ManualEvent) {
        saveAll(context, loadAll(context) + event)
        scheduleEvent(context, event)
        refreshWidgets(context)
    }

    /** Thay toàn bộ sự kiện (dùng khi khôi phục từ file sao lưu) và đặt lại báo thức. */
    @Synchronized
    fun replaceAll(context: Context, events: List<ManualEvent>) {
        loadAll(context).forEach { cancelEvent(context, it) }
        saveAll(context, events)
        prefs(context).edit().commit()
        rescheduleAll(context)
        refreshWidgets(context)
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        if (id.startsWith("bday:") || id.startsWith("lunar:")) {
            deleteDerived(context, id)
            return
        }
        val all = loadAll(context)
        val target = all.firstOrNull { it.id == id } ?: return
        saveAll(context, all.filter { it.id != id })
        cancelEvent(context, target)
        try {
            NotificationManagerCompat.from(context).cancel(id.hashCode())
        } catch (_: SecurityException) {
        }
        refreshWidgets(context)
    }

    /**
     * Sửa một sự kiện đã có (khớp theo id): giữ nguyên vị trí trong danh sách, hủy báo thức cũ
     * (kể cả báo thức tự xóa nếu trước đây là sự kiện không lặp) rồi đặt báo thức mới theo thông tin mới.
     * Nếu không còn bản cũ (ví dụ đã tự xóa) thì thêm như sự kiện mới.
     */
    @Synchronized
    fun update(context: Context, event: ManualEvent) {
        val all = loadAll(context)
        val old = all.firstOrNull { it.id == event.id }
        if (old == null) {
            add(context, event)
            return
        }
        saveAll(context, all.map { if (it.id == event.id) event else it })
        cancelEvent(context, old)
        try {
            NotificationManagerCompat.from(context).cancel(event.id.hashCode())
        } catch (_: SecurityException) {
        }
        scheduleEvent(context, event)
        refreshWidgets(context)
    }

    /** Sự kiện "không lặp lại" đã kết thúc thì tự xóa. Trả về true nếu có xóa. */
    @Synchronized
    fun purgeExpired(context: Context): Boolean {
        val now = System.currentTimeMillis()
        val all = loadAll(context)
        val expired = all.filter { it.repeat == EventRepeat.NEVER && it.endMillis < now }
        if (expired.isEmpty()) return false
        saveAll(context, all - expired.toSet())
        expired.forEach { cancelEvent(context, it) }
        return true
    }

    // ---------------------------------------------------------------- recurrence

    private fun startAt(e: ManualEvent, k: Int): Long {
        if (k == 0 || e.repeat == EventRepeat.NEVER) return e.startMillis
        val c = cal(e.startMillis)
        when (e.repeat) {
            EventRepeat.DAILY -> c.add(Calendar.DAY_OF_YEAR, k)
            // Calendar.add tự lùi về ngày cuối tháng (31 -> 30/28), và 29/2 -> 28/2 khi năm không nhuận
            EventRepeat.MONTHLY -> c.add(Calendar.MONTH, k)
            EventRepeat.YEARLY -> c.add(Calendar.YEAR, k)
            EventRepeat.NEVER -> Unit
        }
        return c.timeInMillis
    }

    /** Ước lượng THẤP chỉ số lần lặp gần [millis]; vòng lặp phía sau sẽ tiến dần lên. */
    private fun indexEstimate(e: ManualEvent, millis: Long): Int {
        if (millis <= e.startMillis) return 0
        val diff = millis - e.startMillis
        val est = when (e.repeat) {
            EventRepeat.DAILY -> diff / DAY_MS
            EventRepeat.MONTHLY -> diff / (31 * DAY_MS)
            EventRepeat.YEARLY -> diff / (366 * DAY_MS)
            EventRepeat.NEVER -> 0L
        }
        return (est - 1).coerceAtLeast(0L).toInt()
    }

    /** Các lần diễn ra giao với khoảng [from, to]. */
    fun occurrencesInRange(e: ManualEvent, from: Long, to: Long): List<EventOccurrence> {
        val dur = (e.endMillis - e.startMillis).coerceAtLeast(0L)
        if (e.repeat == EventRepeat.NEVER) {
            return if (e.startMillis <= to && e.endMillis >= from)
                listOf(EventOccurrence(e, e.startMillis, e.endMillis)) else emptyList()
        }
        val out = mutableListOf<EventOccurrence>()
        var k = indexEstimate(e, from - dur)
        var guard = 0
        while (guard++ < 100_000) {
            val s = startAt(e, k)
            if (s > to) break
            if (s + dur >= from) out.add(EventOccurrence(e, s, s + dur))
            k++
        }
        return out
    }

    private fun reminderAnchor(e: ManualEvent, occStart: Long): Long =
        if (e.allDay) {
            val at = if (e.remindAtMin in 0..1439) e.remindAtMin * 60_000L else ALL_DAY_REMINDER_HOUR * 3_600_000L
            occStart + at
        } else occStart

    /** (thời điểm nhắc, thời điểm bắt đầu lần diễn ra đó) của lần nhắc kế tiếp sau [after]. */
    fun nextTrigger(e: ManualEvent, after: Long): Pair<Long, Long>? {
        val offset = e.reminderMinutes.coerceAtLeast(0) * 60_000L
        if (e.repeat == EventRepeat.NEVER) {
            val t = reminderAnchor(e, e.startMillis) - offset
            return if (t > after) t to e.startMillis else null
        }
        var k = indexEstimate(e, after - DAY_MS)
        var guard = 0
        while (guard++ < 100_000) {
            val s = startAt(e, k)
            val t = reminderAnchor(e, s) - offset
            if (t > after) return t to s
            k++
        }
        return null
    }

    // -------------------------------------------------------------- month queries

    private fun monthRange(year: Int, month1: Int): Pair<Long, Long> {
        val c = Calendar.getInstance(tz()).apply {
            clear()
            set(year, month1 - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val from = c.timeInMillis
        c.add(Calendar.MONTH, 1)
        return from to (c.timeInMillis - 1)
    }

    /** Sự kiện thủ công trong tháng [month1] (1-12), sắp theo thời gian. */
    fun eventsInMonth(context: Context, year: Int, month1: Int): List<EventOccurrence> {
        purgeExpired(context)
        val (from, to) = monthRange(year, month1)
        return (loadAll(context) + virtualEvents(context, listOf(year)))
            .flatMap { occurrencesInRange(it, from, to) }
            .sortedBy { it.startMillis }
    }

    /** Các ngày (1-31) trong tháng có sự kiện thủ công – dùng để vẽ chấm trên lưới lịch. */
    fun daysWithEvents(context: Context, year: Int, month1: Int): Set<Int> {
        val (from, to) = monthRange(year, month1)
        val days = mutableSetOf<Int>()
        eventsInMonth(context, year, month1).filter { it.event.srcId == null }.forEach { occ ->
            val endIncl = if (occ.endMillis > occ.startMillis) occ.endMillis - 1 else occ.endMillis
            val c = cal(maxOf(occ.startMillis, from))
            val last = minOf(endIncl, to)
            var guard = 0
            while (c.timeInMillis <= last && guard++ < 62) {
                days.add(c.get(Calendar.DAY_OF_MONTH))
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return days
    }

    /** Các ngày (khóa yyyy-MM-dd) có sự kiện thủ công trong khoảng [fromKey, toKey] – vẽ chấm trên lưới lịch. */
    fun dayKeysBetween(context: Context, fromKey: String, toKey: String, anniversary: Boolean = false): Set<String> {
        fun parse(k: String, endOfDay: Boolean): Long? {
            val p = k.split("-")
            if (p.size != 3) return null
            return try {
                Calendar.getInstance(tz()).apply {
                    clear()
                    if (endOfDay) {
                        set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt(), 23, 59, 59)
                        set(Calendar.MILLISECOND, 999)
                    } else {
                        set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt(), 0, 0, 0)
                    }
                }.timeInMillis
            } catch (_: Exception) {
                null
            }
        }
        val from = parse(fromKey, false) ?: return emptySet()
        val to = parse(toKey, true) ?: return emptySet()
        purgeExpired(context)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz() }
        val keys = mutableSetOf<String>()
        loadAll(context)
            .filter { (it.kind == "anniversary") == anniversary }
            .flatMap { occurrencesInRange(it, from, to) }.forEach { occ ->
            val endIncl = if (occ.endMillis > occ.startMillis) occ.endMillis - 1 else occ.endMillis
            val c = cal(maxOf(occ.startMillis, from))
            val last = minOf(endIncl, to)
            var guard = 0
            while (c.timeInMillis <= last && guard++ < 62) {
                keys.add(keyFmt.format(c.time))
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return keys
    }

    fun describeWhen(startMillis: Long, endMillis: Long, allDay: Boolean): String {
        val d = fmt("dd/MM")
        val t = fmt("HH:mm")
        val endIncl = if (endMillis > startMillis) endMillis - 1 else endMillis
        val sameDay = d.format(Date(startMillis)) == d.format(Date(endIncl))
        val ds = d.format(Date(startMillis))
        val de = d.format(Date(endIncl))
        return when {
            allDay && sameDay -> "$ds • Cả ngày"
            allDay -> "$ds – $de • Cả ngày"
            sameDay -> "$ds • ${t.format(Date(startMillis))} – ${t.format(Date(endMillis))}"
            else -> "$ds ${t.format(Date(startMillis))} – $de ${t.format(Date(endMillis))}"
        }
    }

    // ------------------------------------------------------------------- alarms

    private fun pendingIntent(
        context: Context,
        action: String,
        id: String,
        occStart: Long = 0L
    ): PendingIntent {
        val intent = Intent(context, ManualEventReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_EVENT_ID, id)
            putExtra(EXTRA_OCCURRENCE_START, occStart)
        }
        val prefix = if (action == ACTION_EVENT_TRIGGER) "mev_" else "mex_"
        return PendingIntent.getBroadcast(
            context,
            (prefix + id).hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent, exact: Boolean = true) {
        try {
            val canExact = exact && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms())
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Đặt báo thức cho lần nhắc kế tiếp (và báo thức tự xóa nếu sự kiện không lặp). */
    fun scheduleEvent(context: Context, e: ManualEvent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()

        val next = nextTrigger(e, now)
        if (next != null) {
            setAlarm(am, next.first, pendingIntent(context, ACTION_EVENT_TRIGGER, e.id, next.second))
        } else {
            am.cancel(pendingIntent(context, ACTION_EVENT_TRIGGER, e.id))
        }

        if (e.repeat == EventRepeat.NEVER && e.srcId == null) {
            val expireAt = e.endMillis + 1_000L
            if (expireAt > now) {
                setAlarm(am, expireAt, pendingIntent(context, ACTION_EVENT_EXPIRE, e.id), exact = false)
            }
        }
    }

    fun cancelEvent(context: Context, e: ManualEvent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pendingIntent(context, ACTION_EVENT_TRIGGER, e.id))
        am.cancel(pendingIntent(context, ACTION_EVENT_EXPIRE, e.id))
    }

    /** Gọi khi mở app, sau khởi động lại máy, đổi giờ/múi giờ, cập nhật app. */
    fun rescheduleAll(context: Context) {
        purgeExpired(context)
        loadAll(context).forEach { scheduleEvent(context, it) }
        scheduleDerived(context)
    }

    // ------------------------------------------------- sinh nhật & kỷ niệm (gộp vào sự kiện)

    val REMIND_DAY_OPTIONS = listOf(0, 1, 2, 3, 7)

    fun remindDaysLabel(days: Int): String = if (days <= 0) "Vào ngày đó" else "$days ngày trước"

    fun timeLabel(minuteOfDay: Int): String =
        "%02d:%02d".format(Locale.US, (minuteOfDay / 60).coerceIn(0, 23), minuteOfDay % 60)

    /** Tên hiển thị kèm biểu tượng theo loại. */
    fun displayTitle(e: ManualEvent): String {
        val t = e.title.ifBlank { "Sự kiện" }
        return when (e.kind) {
            "birthday" -> "🎂 Sinh nhật $t"
            "anniversary" -> "🎉 $t"
            "lunar" -> "🎉 $t (${e.srcDay}/${e.srcMonth}${if (e.srcLeap) " nhuận" else ""} Âm lịch)"
            else -> t
        }
    }

    /** Dòng tóm tắt nhắc nhở / lặp lại dưới mỗi sự kiện. */
    fun reminderSummary(e: ManualEvent): String =
        if (e.kind == "event") "Nhắc: ${reminderLabel(e.reminderMinutes)} • Lặp: ${e.repeat.label}"
        else "Nhắc: ${remindDaysLabel(e.reminderMinutes / 1440)} lúc ${timeLabel(if (e.remindAtMin >= 0) e.remindAtMin else ALL_DAY_REMINDER_HOUR * 60)} • Lặp: Hàng năm"

    private fun dayStart(year: Int, month1: Int, day: Int): Long {
        val c = Calendar.getInstance(tz()).apply {
            clear()
            set(year, month1 - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        c.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
        return c.timeInMillis
    }

    /**
     * Sự kiện "ảo" sinh ra từ danh sách sinh nhật và kỷ niệm Âm lịch cho các năm [years].
     * Không lưu xuống bộ nhớ: dữ liệu gốc vẫn nằm ở AppPrefs nên widget, huy hiệu, lịch tháng... hoạt động như cũ.
     */
    fun virtualEvents(context: Context, years: List<Int>): List<ManualEvent> {
        val out = mutableListOf<ManualEvent>()
        val births = AppPrefs.getBirthdays(context)
        val lunars = AppPrefs.getLunarCustomEvents(context)
        for (y in years) {
            for (b in births) {
                val s = dayStart(y, b.month, b.day)
                out.add(
                    ManualEvent(
                        id = "bday:${b.id}:$y", title = b.name, description = "", allDay = true,
                        startMillis = s, endMillis = s + DAY_MS - 1, reminderMinutes = b.remindDays * 1440,
                        repeat = EventRepeat.NEVER, kind = "birthday",
                        remindAtMin = b.remindHour * 60 + b.remindMinute,
                        srcId = b.id, srcDay = b.day, srcMonth = b.month
                    )
                )
            }
            for (l in lunars) {
                val def = HolidayDefinition(
                    id = "custom_lunar_${l.id}", title = l.title, day = l.lunarDay, month = l.lunarMonth,
                    calendarType = HolidayCalendarType.LUNAR, isLunarLeapMonth = l.isLeapMonth
                )
                BirthdayHelper.resolveAllSolarDatesForHoliday(def, y).forEach { (d, m, yy) ->
                    val s = dayStart(yy, m, d)
                    out.add(
                        ManualEvent(
                            id = "lunar:${l.id}:$yy-$m-$d", title = l.title, description = "", allDay = true,
                            startMillis = s, endMillis = s + DAY_MS - 1, reminderMinutes = l.remindDays * 1440,
                            repeat = EventRepeat.NEVER, kind = "lunar",
                            remindAtMin = l.remindHour * 60 + l.remindMinute,
                            srcId = l.id, srcDay = l.lunarDay, srcMonth = l.lunarMonth, srcLeap = l.isLeapMonth
                        )
                    )
                }
            }
        }
        return out
    }

    private fun derivedYears(): List<Int> {
        val y = cal(System.currentTimeMillis()).get(Calendar.YEAR)
        return listOf(y, y + 1)
    }

    /** Sự kiện thường hoặc sự kiện ảo theo id (dùng khi báo thức nổ). */
    private fun findAny(context: Context, id: String): ManualEvent? {
        loadAll(context).firstOrNull { it.id == id }?.let { return it }
        if (id.startsWith("bday:") || id.startsWith("lunar:")) {
            val year = id.substringAfterLast(":").substringBefore("-").toIntOrNull()
            val years = if (year != null) listOf(year) else derivedYears()
            return virtualEvents(context, years).firstOrNull { it.id == id }
        }
        return null
    }

    /** Đặt báo thức cho mọi sinh nhật / kỷ niệm Âm lịch (năm nay và năm sau). */
    fun scheduleDerived(context: Context) {
        virtualEvents(context, derivedYears()).forEach { scheduleEvent(context, it) }
    }

    private fun cancelDerivedFor(context: Context, srcId: String) {
        virtualEvents(context, derivedYears()).filter { it.srcId == srcId }.forEach {
            cancelEvent(context, it)
            try {
                NotificationManagerCompat.from(context).cancel(it.id.hashCode())
            } catch (_: SecurityException) {
            }
        }
    }

    /** Thêm / sửa một sinh nhật (cùng id thì ghi đè), hủy báo thức cũ rồi đặt lại. */
    @Synchronized
    fun saveBirthday(context: Context, item: BirthdayItem) {
        cancelDerivedFor(context, item.id)
        val all = AppPrefs.getBirthdays(context)
        val updated = if (all.any { it.id == item.id }) all.map { if (it.id == item.id) item else it } else all + item
        AppPrefs.saveBirthdays(context, updated)
        scheduleDerived(context)
    }

    /** Thêm / sửa một kỷ niệm Âm lịch. */
    @Synchronized
    fun saveLunarAnniversary(context: Context, item: LunarCustomEventItem) {
        cancelDerivedFor(context, item.id)
        val all = AppPrefs.getLunarCustomEvents(context)
        val updated = if (all.any { it.id == item.id }) all.map { if (it.id == item.id) item else it } else all + item
        AppPrefs.saveLunarCustomEvents(context, updated)
        scheduleDerived(context)
    }

    /** Xóa một sinh nhật theo id gốc trong danh sách sinh nhật (dùng cho danh sách "Xem sinh nhật đã thêm"). */
    @Synchronized
    fun deleteBirthdayById(context: Context, srcId: String) {
        cancelDerivedFor(context, srcId)
        AppPrefs.saveBirthdays(context, AppPrefs.getBirthdays(context).filterNot { it.id == srcId })
        scheduleDerived(context)
    }

    /** Xóa một kỷ niệm Âm lịch theo id gốc. */
    @Synchronized
    fun deleteLunarById(context: Context, srcId: String) {
        cancelDerivedFor(context, srcId)
        AppPrefs.saveLunarCustomEvents(context, AppPrefs.getLunarCustomEvents(context).filterNot { it.id == srcId })
        scheduleDerived(context)
    }

    @Synchronized
    private fun deleteDerived(context: Context, virtualId: String) {
        val srcId = virtualId.split(":").getOrNull(1) ?: return
        cancelDerivedFor(context, srcId)
        if (virtualId.startsWith("bday:")) {
            AppPrefs.saveBirthdays(context, AppPrefs.getBirthdays(context).filterNot { it.id == srcId })
        } else {
            AppPrefs.saveLunarCustomEvents(context, AppPrefs.getLunarCustomEvents(context).filterNot { it.id == srcId })
        }
        scheduleDerived(context)
    }

    // ------------------------------------------------------------- notification

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Nhắc sự kiện",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo cho sự kiện bạn tự thêm vào lịch"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun showEventNotification(context: Context, e: ManualEvent, occStart: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)

        val occEnd = occStart + (e.endMillis - e.startMillis).coerceAtLeast(0L)
        val whenText = describeWhen(occStart, occEnd, e.allDay)
        val bigText = if (e.description.isBlank()) whenText else "$whenText\n${e.description}"

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            ("mev_open_" + e.id).hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(displayTitle(e))
            .setContentText(whenText)
            .setSubText(
                when {
                    e.kind != "event" && e.reminderMinutes <= 0 -> "Hôm nay"
                    e.reminderMinutes <= 0 -> "Đang diễn ra"
                    else -> reminderLabel(e.reminderMinutes)
                }
            )
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(e.id.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    // ----------------------------------------------------------------- receiver

    internal fun handleIntent(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_EVENT_TRIGGER -> {
                val id = intent.getStringExtra(EXTRA_EVENT_ID) ?: return
                val e = findAny(context, id) ?: return
                val occStart = intent.getLongExtra(EXTRA_OCCURRENCE_START, e.startMillis)
                showEventNotification(context, e, occStart)
                if (e.srcId != null) scheduleDerived(context) // đặt lần nhắc của năm kế tiếp
                else scheduleEvent(context, e) // đặt lần nhắc kế tiếp nếu sự kiện lặp lại
            }
            ACTION_EVENT_EXPIRE -> {
                val id = intent.getStringExtra(EXTRA_EVENT_ID) ?: return
                val e = loadAll(context).firstOrNull { it.id == id } ?: return
                if (e.repeat == EventRepeat.NEVER && e.endMillis < System.currentTimeMillis()) {
                    delete(context, id)
                }
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> rescheduleAll(context)
        }
    }
}

class ManualEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ManualEventHelper.handleIntent(context.applicationContext, intent)
    }
}
