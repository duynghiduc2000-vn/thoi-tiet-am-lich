package com.mrwind.vn

import android.Manifest
import android.accounts.Account
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// ============================================================
// ĐỒNG BỘ LỊCH NGOÀI (Google / Xiaomi / file .ics)
// ------------------------------------------------------------
// - Google + Mi : đọc từ Lịch của hệ thống (CalendarContract). Khi người dùng đã đăng nhập tài khoản
//                 và bật đồng bộ Lịch trong Cài đặt máy, sự kiện của tài khoản đó nằm sẵn trong
//                 CalendarProvider => app chỉ cần quyền READ_CALENDAR, KHÔNG cần OAuth / API key.
// - File .ics   : chọn file bằng bộ chọn file hệ thống (không cần quyền), chép vào bộ nhớ riêng của app
//                 rồi tự phân tích (có hỗ trợ sự kiện lặp RRULE cơ bản).
// - Mỗi loại chỉ gắn được 1 nguồn. Muốn đổi nguồn phải Xóa nguồn cũ trước.
// - Sự kiện đồng bộ được vẽ bằng chấm màu MC_SYNC (khai báo trong MonthCalendar.kt).
// ============================================================

enum class SyncSource(val label: String) {
    GOOGLE("Tài khoản Google"),
    MI("Tài khoản Xiaomi"),
    ICS("File .ics")
}

/** Một sự kiện đồng bộ đã được "trải" ra từng ngày để hiển thị. */
data class SyncOcc(
    val title: String,
    val timeLabel: String,
    val location: String?,
    val source: SyncSource,
    val sortKey: Int
)

data class SyncAccountRef(val name: String, val type: String)

// ---------------------------------------------------------------- Prefs

internal object CalendarSyncPrefs {
    private const val NAME = "calendar_sync_prefs"
    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun account(c: Context, s: SyncSource): SyncAccountRef? {
        val n = sp(c).getString("acc_name_${s.name}", null) ?: return null
        val t = sp(c).getString("acc_type_${s.name}", null) ?: return null
        return SyncAccountRef(n, t)
    }

    fun setAccount(c: Context, s: SyncSource, ref: SyncAccountRef?) {
        sp(c).edit().apply {
            if (ref == null) {
                remove("acc_name_${s.name}")
                remove("acc_type_${s.name}")
            } else {
                putString("acc_name_${s.name}", ref.name)
                putString("acc_type_${s.name}", ref.type)
            }
        }.apply()
    }

    fun icsName(c: Context): String? = sp(c).getString("ics_name", null)

    fun setIcsName(c: Context, name: String?) {
        sp(c).edit().apply { if (name == null) remove("ics_name") else putString("ics_name", name) }.apply()
    }

    fun isLinked(c: Context, s: SyncSource): Boolean =
        if (s == SyncSource.ICS) icsName(c) != null else account(c, s) != null

    fun anyLinked(c: Context): Boolean = SyncSource.entries.any { isLinked(c, it) }
}

// ---------------------------------------------------------------- Helper (đọc sự kiện)

internal object CalendarSyncHelper {
    private val TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private const val ICS_FILE = "synced_calendar.ics"
    private const val MAX_ICS_BYTES = 8 * 1024 * 1024

    @Volatile
    private var icsCache: Pair<String, List<IcsEvent>>? = null

    fun hasPermission(c: Context): Boolean =
        ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun typeMatches(source: SyncSource, type: String): Boolean = when (source) {
        SyncSource.GOOGLE -> type == "com.google"
        SyncSource.MI -> type.contains("xiaomi", true) || type.contains("miui", true)
        SyncSource.ICS -> false
    }

    /** Các tài khoản (đã đăng nhập trên máy, có lịch) thuộc loại [source]. */
    fun listAccounts(c: Context, source: SyncSource): List<SyncAccountRef> {
        if (!hasPermission(c)) return emptyList()
        val out = LinkedHashSet<SyncAccountRef>()
        try {
            c.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.ACCOUNT_TYPE),
                null, null, null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val n = cur.getString(0) ?: continue
                    val t = cur.getString(1) ?: continue
                    if (typeMatches(source, t)) out.add(SyncAccountRef(n, t))
                }
            }
        } catch (_: Exception) {
        }
        return out.toList()
    }

    /** Nhờ hệ thống đồng bộ lại tài khoản với máy chủ (không đảm bảo, tùy hãng máy). */
    fun requestSync(c: Context, ref: SyncAccountRef) {
        try {
            val extras = Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
            }
            ContentResolver.requestSync(Account(ref.name, ref.type), CalendarContract.AUTHORITY, extras)
        } catch (_: Exception) {
        }
    }

    // ---- tiện ích ngày giờ

    private fun dateOf(ms: Long, tz: TimeZone): McDate {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = ms
        return McDate(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    private fun midnight(d: McDate, tz: TimeZone): Long {
        val c = Calendar.getInstance(tz)
        c.clear()
        c.set(d.year, d.month - 1, d.day, 0, 0, 0)
        return c.timeInMillis
    }

    private fun minutesOfDay(ms: Long): Int {
        val c = Calendar.getInstance(TZ)
        c.timeInMillis = ms
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun hm(ms: Long): String {
        val c = Calendar.getInstance(TZ)
        c.timeInMillis = ms
        return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    /** Trải 1 sự kiện kéo dài từ [startDate] đến [endDate] ra từng ngày nằm trong [from]..[to]. */
    private fun spread(
        out: MutableMap<String, MutableList<SyncOcc>>,
        source: SyncSource,
        title: String,
        location: String?,
        startDate: McDate,
        endDate: McDate,
        allDay: Boolean,
        startMs: Long,
        endMs: Long,
        from: McDate,
        to: McDate
    ) {
        var d = startDate
        var n = 0
        while (!endDate.isBefore(d) && n < 62) {
            if (!d.isBefore(from) && !to.isBefore(d)) {
                val label: String
                val sort: Int
                when {
                    allDay -> { label = "Cả ngày"; sort = -1 }
                    startDate == endDate -> {
                        label = hm(startMs) + (if (endMs > startMs) "–" + hm(endMs) else "")
                        sort = minutesOfDay(startMs)
                    }
                    d == startDate -> { label = "Từ " + hm(startMs); sort = minutesOfDay(startMs) }
                    d == endDate -> { label = "Đến " + hm(endMs); sort = minutesOfDay(endMs) }
                    else -> { label = "Cả ngày"; sort = -1 }
                }
                out.getOrPut(d.key()) { ArrayList() }.add(SyncOcc(title, label, location, source, sort))
            }
            d = d.plusDays(1)
            n++
        }
    }

    // ---- Google / Mi qua CalendarProvider

    private fun providerRange(
        c: Context,
        ref: SyncAccountRef,
        source: SyncSource,
        from: McDate,
        to: McDate,
        out: MutableMap<String, MutableList<SyncOcc>>
    ) {
        if (!hasPermission(c)) return
        val cr = c.contentResolver
        val ids = HashSet<Long>()
        cr.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.VISIBLE),
            "${CalendarContract.Calendars.ACCOUNT_NAME}=? AND ${CalendarContract.Calendars.ACCOUNT_TYPE}=?",
            arrayOf(ref.name, ref.type),
            null
        )?.use { cur ->
            // Chỉ lấy lịch đang được hiện trong app Lịch của máy (người dùng ẩn lịch nào thì ở đây cũng ẩn)
            while (cur.moveToNext()) if (cur.getInt(1) != 0) ids.add(cur.getLong(0))
        }
        if (ids.isEmpty()) return

        // Đệm 1 ngày hai đầu vì sự kiện cả ngày của provider tính theo giờ UTC
        val startMs = midnight(from, TZ) - 86_400_000L
        val endMs = midnight(to.plusDays(1), TZ) + 86_400_000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMs)
        ContentUris.appendId(builder, endMs)

        cr.query(
            builder.build(),
            arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.STATUS
            ),
            null, null,
            CalendarContract.Instances.BEGIN + " ASC"
        )?.use { cur ->
            while (cur.moveToNext()) {
                if (cur.getLong(5) !in ids) continue
                if (cur.getInt(6) == CalendarContract.Events.STATUS_CANCELED) continue
                val title = cur.getString(0)?.trim().orEmpty().ifEmpty { "(Không có tiêu đề)" }
                val begin = cur.getLong(1)
                val end = cur.getLong(2)
                val allDay = cur.getInt(3) == 1
                val loc = cur.getString(4)?.trim()?.ifEmpty { null }
                if (allDay) {
                    // BEGIN/END của sự kiện cả ngày là 0h UTC; END không tính (hết ngày cuối)
                    val sd = dateOf(begin, UTC)
                    var ed = dateOf(maxOf(begin, end - 1), UTC)
                    if (ed.isBefore(sd)) ed = sd
                    spread(out, source, title, loc, sd, ed, true, begin, end, from, to)
                } else {
                    val sd = dateOf(begin, TZ)
                    val ed = if (end > begin) dateOf(end - 1, TZ) else sd
                    spread(out, source, title, loc, sd, ed, false, begin, end, from, to)
                }
            }
        }
    }

    // ---- File .ics

    private fun icsFile(c: Context) = File(c.filesDir, ICS_FILE)

    private fun loadIcs(c: Context): List<IcsEvent>? {
        val f = icsFile(c)
        if (!f.exists()) return null
        val sig = "${f.lastModified()}:${f.length()}"
        icsCache?.let { if (it.first == sig) return it.second }
        val events = IcsParser.parse(f.readText(Charsets.UTF_8))
        icsCache = sig to events
        return events
    }

    private fun icsRange(
        c: Context,
        from: McDate,
        to: McDate,
        out: MutableMap<String, MutableList<SyncOcc>>
    ) {
        val events = loadIcs(c) ?: return
        val rs = midnight(from, TZ)
        val re = midnight(to.plusDays(1), TZ)
        for (ev in events) {
            for (s in IcsParser.expand(ev, rs, re)) {
                val e = s + ev.durMs
                val sd = dateOf(s, TZ)
                val ed = if (ev.durMs > 0) dateOf(e - 1, TZ) else sd
                spread(out, SyncSource.ICS, ev.title, ev.location, sd, ed, ev.allDay, s, e, from, to)
            }
        }
    }

    /** Nhập file .ics: đọc, kiểm tra, chép vào bộ nhớ riêng. Trả về số sự kiện đọc được. */
    fun importIcs(c: Context, uri: Uri): Result<Int> = runCatching {
        val bytes = c.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Không mở được file.")
        if (bytes.size > MAX_ICS_BYTES) error("File quá lớn (tối đa 8 MB).")
        val text = String(bytes, Charsets.UTF_8)
        if (!text.contains("BEGIN:VCALENDAR", ignoreCase = true)) error("Đây không phải file lịch .ics hợp lệ.")
        val events = IcsParser.parse(text)
        if (events.isEmpty()) error("File không có sự kiện nào đọc được.")
        icsFile(c).writeBytes(bytes)
        icsCache = null
        var name: String? = null
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
            if (cur.moveToFirst()) name = cur.getString(0)
        }
        CalendarSyncPrefs.setIcsName(c, name ?: "calendar.ics")
        events.size
    }

    fun removeSource(c: Context, s: SyncSource) {
        if (s == SyncSource.ICS) {
            icsFile(c).delete()
            icsCache = null
            CalendarSyncPrefs.setIcsName(c, null)
        } else {
            CalendarSyncPrefs.setAccount(c, s, null)
        }
    }

    /** Sự kiện đồng bộ của mọi nguồn đang gắn, trong khoảng [from]..[to], gom theo khóa ngày yyyy-MM-dd. */
    fun loadRange(c: Context, from: McDate, to: McDate): Map<String, List<SyncOcc>> {
        val out = HashMap<String, MutableList<SyncOcc>>()
        for (src in listOf(SyncSource.GOOGLE, SyncSource.MI)) {
            val ref = CalendarSyncPrefs.account(c, src) ?: continue
            try {
                providerRange(c, ref, src, from, to, out)
            } catch (_: Exception) {
            }
        }
        if (CalendarSyncPrefs.icsName(c) != null) {
            try {
                icsRange(c, from, to, out)
            } catch (_: Exception) {
            }
        }
        out.values.forEach { l -> l.sortBy { it.sortKey } }
        return out
    }
}

// ---------------------------------------------------------------- Phân tích .ics

internal class IcsRule(
    val freq: String,
    val interval: Int,
    val count: Int?,
    val untilMs: Long?,
    /** (thứ tự trong tháng, thứ) — thứ tự 0 = mọi tuần; thứ theo Calendar.SUNDAY..SATURDAY */
    val byDay: List<Pair<Int, Int>>,
    val byMonthDay: List<Int>
)

internal class IcsEvent(
    val uid: String,
    val title: String,
    val location: String?,
    val tz: TimeZone,
    val startMs: Long,
    val durMs: Long,
    val allDay: Boolean,
    val rule: IcsRule?,
    val exDays: MutableSet<String>
)

internal object IcsParser {
    private val TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private const val GUARD = 20000

    private class Dt(val ms: Long, val allDay: Boolean, val tz: TimeZone)

    private class Builder {
        var summary = ""
        var location: String? = null
        var uid = ""
        var dtStart: Dt? = null
        var dtEnd: Dt? = null
        var durationMs: Long? = null
        var rrule: String? = null
        val exdates = ArrayList<Pair<String, Map<String, String>>>()
        var recId: Dt? = null
        var cancelled = false
    }

    private fun tzFrom(id: String?): TimeZone {
        if (id.isNullOrBlank()) return TZ
        val t = TimeZone.getTimeZone(id)
        // TimeZone.getTimeZone trả về GMT khi không nhận ra tên (vd tên múi giờ kiểu Windows)
        return if (t.id == "GMT" && !id.equals("GMT", true) && !id.equals("UTC", true)) TZ else t
    }

    private fun parseDt(value: String, params: Map<String, String>): Dt? {
        val v = value.trim()
        return try {
            val isDate = params["VALUE"].equals("DATE", true) || (v.length == 8 && !v.contains('T'))
            if (isDate) {
                val c = Calendar.getInstance(TZ)
                c.clear()
                c.set(v.substring(0, 4).toInt(), v.substring(4, 6).toInt() - 1, v.substring(6, 8).toInt(), 0, 0, 0)
                Dt(c.timeInMillis, true, TZ)
            } else {
                val utc = v.endsWith("Z", true)
                val core = v.removeSuffix("Z").removeSuffix("z")
                val tz = if (utc) UTC else tzFrom(params["TZID"])
                val c = Calendar.getInstance(tz)
                c.clear()
                c.set(
                    core.substring(0, 4).toInt(), core.substring(4, 6).toInt() - 1, core.substring(6, 8).toInt(),
                    core.substring(9, 11).toInt(), core.substring(11, 13).toInt(),
                    if (core.length >= 15) core.substring(13, 15).toInt() else 0
                )
                Dt(c.timeInMillis, false, tz)
            }
        } catch (_: Exception) {
            null
        }
    }

    private val DURATION_RE = Regex("^([+-])?P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?$")

    private fun parseDuration(v: String): Long? {
        val m = DURATION_RE.matchEntire(v.trim().uppercase(Locale.US)) ?: return null
        fun g(i: Int) = m.groupValues[i].toLongOrNull() ?: 0L
        val ms = (g(2) * 7 * 86_400_000L) + (g(3) * 86_400_000L) + (g(4) * 3_600_000L) +
            (g(5) * 60_000L) + (g(6) * 1000L)
        return if (m.groupValues[1] == "-") -ms else ms
    }

    private fun unescape(s: String): String =
        s.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim()

    private fun unfold(text: String): List<String> {
        val lines = ArrayList<String>()
        for (raw in text.split("\n")) {
            val line = raw.trimEnd('\r')
            if ((line.startsWith(" ") || line.startsWith("\t")) && lines.isNotEmpty()) {
                lines[lines.size - 1] = lines.last() + line.substring(1)
            } else {
                lines.add(line)
            }
        }
        return lines
    }

    private fun splitProp(line: String): Triple<String, Map<String, String>, String>? {
        var inQuote = false
        var colon = -1
        for (i in line.indices) {
            val ch = line[i]
            if (ch == '"') inQuote = !inQuote else if (ch == ':' && !inQuote) { colon = i; break }
        }
        if (colon <= 0) return null
        val head = line.substring(0, colon)
        val value = line.substring(colon + 1)
        val parts = head.split(';')
        val params = HashMap<String, String>()
        for (i in 1 until parts.size) {
            val kv = parts[i].split('=', limit = 2)
            if (kv.size == 2) params[kv[0].uppercase(Locale.US)] = kv[1].trim('"')
        }
        return Triple(parts[0].uppercase(Locale.US), params, value)
    }

    private val BYDAY_RE = Regex("^([+-]?\\d+)?(SU|MO|TU|WE|TH|FR|SA)$")
    private val DOW = mapOf("SU" to 1, "MO" to 2, "TU" to 3, "WE" to 4, "TH" to 5, "FR" to 6, "SA" to 7)

    private fun parseRule(value: String): IcsRule? {
        val m = HashMap<String, String>()
        value.split(';').forEach { kv ->
            val p = kv.split('=', limit = 2)
            if (p.size == 2) m[p[0].uppercase(Locale.US)] = p[1]
        }
        val freq = m["FREQ"]?.uppercase(Locale.US) ?: return null
        val until = m["UNTIL"]?.let { u ->
            parseDt(u, emptyMap())?.let { d -> if (d.allDay) d.ms + 86_399_999L else d.ms }
        }
        val byDay = m["BYDAY"]?.split(',')?.mapNotNull { tok ->
            val r = BYDAY_RE.matchEntire(tok.trim().uppercase(Locale.US)) ?: return@mapNotNull null
            (r.groupValues[1].toIntOrNull() ?: 0) to (DOW[r.groupValues[2]] ?: return@mapNotNull null)
        }.orEmpty()
        val byMonthDay = m["BYMONTHDAY"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()
        return IcsRule(
            freq = freq,
            interval = m["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            count = m["COUNT"]?.toIntOrNull(),
            untilMs = until,
            byDay = byDay,
            byMonthDay = byMonthDay
        )
    }

    private fun dayKeyIn(tz: TimeZone, ms: Long): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = ms
        return String.format(
            Locale.US, "%04d-%02d-%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun parse(text0: String): List<IcsEvent> {
        val lines = unfold(text0.removePrefix("\uFEFF"))
        val events = ArrayList<IcsEvent>()
        val overrides = ArrayList<Pair<String, String>>() // (uid, ngày bị thay thế)
        var b: Builder? = null
        var nested = 0

        fun finish(bd: Builder) {
            val st = bd.dtStart ?: return
            if (bd.recId != null) overrides.add(bd.uid to dayKeyIn(st.tz, bd.recId!!.ms))
            if (bd.cancelled) return
            val dur = when {
                bd.dtEnd != null -> maxOf(0L, bd.dtEnd!!.ms - st.ms)
                bd.durationMs != null -> maxOf(0L, bd.durationMs!!)
                st.allDay -> 86_400_000L
                else -> 0L
            }
            val ex = HashSet<String>()
            for ((v, p) in bd.exdates) {
                v.split(',').forEach { one -> parseDt(one, p)?.let { ex.add(dayKeyIn(st.tz, it.ms)) } }
            }
            events.add(
                IcsEvent(
                    uid = bd.uid,
                    title = bd.summary.ifBlank { "(Không có tiêu đề)" },
                    location = bd.location,
                    tz = st.tz,
                    startMs = st.ms,
                    durMs = dur,
                    allDay = st.allDay,
                    rule = bd.rrule?.let { parseRule(it) },
                    exDays = ex
                )
            )
        }

        for (line in lines) {
            if (line.equals("BEGIN:VEVENT", true)) { b = Builder(); nested = 0; continue }
            if (line.equals("END:VEVENT", true)) { b?.let { finish(it) }; b = null; continue }
            val bd = b ?: continue
            if (line.startsWith("BEGIN:", true)) { nested++; continue } // VALARM...
            if (line.startsWith("END:", true)) { if (nested > 0) nested--; continue }
            if (nested > 0) continue
            val (name, params, value) = splitProp(line) ?: continue
            when (name) {
                "SUMMARY" -> bd.summary = unescape(value)
                "LOCATION" -> bd.location = unescape(value).ifBlank { null }
                "UID" -> bd.uid = value.trim()
                "DTSTART" -> bd.dtStart = parseDt(value, params)
                "DTEND" -> bd.dtEnd = parseDt(value, params)
                "DURATION" -> bd.durationMs = parseDuration(value)
                "RRULE" -> bd.rrule = value
                "EXDATE" -> bd.exdates.add(value to params)
                "RECURRENCE-ID" -> bd.recId = parseDt(value, params)
                "STATUS" -> bd.cancelled = value.trim().equals("CANCELLED", true)
            }
        }
        // Lần xuất hiện bị sửa/hủy riêng: bỏ lần gốc của chuỗi lặp để không bị hiện đôi
        for ((uid, day) in overrides) {
            events.firstOrNull { it.uid == uid && it.rule != null }?.exDays?.add(day)
        }
        return events
    }

    private fun daysIn(y: Int, m0: Int, tz: TimeZone): Int {
        val c = Calendar.getInstance(tz)
        c.clear()
        c.set(y, m0, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Thời điểm bắt đầu của các lần xảy ra của [ev] mà có chạm khoảng [rangeStart, rangeEnd). */
    fun expand(ev: IcsEvent, rangeStart: Long, rangeEnd: Long): List<Long> {
        val len = maxOf(ev.durMs, 1L)
        val rule = ev.rule
        if (rule == null) {
            return if (ev.startMs < rangeEnd && ev.startMs + len > rangeStart) listOf(ev.startMs) else emptyList()
        }
        val res = ArrayList<Long>()
        val base = Calendar.getInstance(ev.tz)
        base.timeInMillis = ev.startMs
        val by = base.get(Calendar.YEAR)
        val bm = base.get(Calendar.MONTH)
        val bd = base.get(Calendar.DAY_OF_MONTH)
        val hh = base.get(Calendar.HOUR_OF_DAY)
        val mi = base.get(Calendar.MINUTE)
        val ss = base.get(Calendar.SECOND)
        val cal = Calendar.getInstance(ev.tz)

        fun at(y: Int, m0: Int, d: Int): Long {
            cal.clear()
            cal.set(y, m0, d, hh, mi, ss)
            return cal.timeInMillis
        }

        var count = 0
        // true = tiếp tục sinh; false = dừng hẳn
        fun accept(ms: Long): Boolean {
            if (ms < ev.startMs) return true
            if (rule.untilMs != null && ms > rule.untilMs) return false
            count++
            if (rule.count != null && count > rule.count) return false
            if (ms >= rangeEnd) return false
            if (ms + len > rangeStart && dayKeyIn(ev.tz, ms) !in ev.exDays) res.add(ms)
            return true
        }

        when (rule.freq) {
            "DAILY" -> {
                for (i in 0 until GUARD) {
                    cal.timeInMillis = ev.startMs
                    cal.add(Calendar.DAY_OF_MONTH, i * rule.interval)
                    if (!accept(cal.timeInMillis)) break
                }
            }
            "WEEKLY" -> {
                val offsets = (rule.byDay.map { it.second }.ifEmpty { listOf(base.get(Calendar.DAY_OF_WEEK)) })
                    .map { (it + 5) % 7 } // 0 = thứ Hai
                    .distinct().sorted()
                val mondayShift = (base.get(Calendar.DAY_OF_WEEK) + 5) % 7
                outer@ for (k in 0 until GUARD) {
                    for (off in offsets) {
                        cal.clear()
                        cal.set(by, bm, bd, hh, mi, ss)
                        cal.add(Calendar.DAY_OF_MONTH, -mondayShift + k * rule.interval * 7 + off)
                        if (!accept(cal.timeInMillis)) break@outer
                    }
                }
            }
            "MONTHLY" -> {
                for (i in 0 until GUARD) {
                    val idx = bm + i * rule.interval
                    val y = by + idx / 12
                    val m0 = idx % 12
                    val dim = daysIn(y, m0, ev.tz)
                    val days = ArrayList<Int>()
                    if (rule.byMonthDay.isNotEmpty()) {
                        rule.byMonthDay.forEach { d ->
                            val dd = if (d > 0) d else dim + d + 1
                            if (dd in 1..dim) days.add(dd)
                        }
                    } else if (rule.byDay.isNotEmpty()) {
                        for ((ord, dow) in rule.byDay) {
                            val firstDow = Calendar.getInstance(ev.tz).apply {
                                clear(); set(y, m0, 1)
                            }.get(Calendar.DAY_OF_WEEK)
                            val first = 1 + ((dow - firstDow + 7) % 7)
                            val all = generateSequence(first) { it + 7 }.takeWhile { it <= dim }.toList()
                            when {
                                ord == 0 -> days.addAll(all)
                                ord > 0 -> all.getOrNull(ord - 1)?.let { days.add(it) }
                                else -> all.getOrNull(all.size + ord)?.let { days.add(it) }
                            }
                        }
                    } else if (bd <= dim) {
                        days.add(bd)
                    }
                    var stop = false
                    for (d in days.distinct().sorted()) {
                        if (!accept(at(y, m0, d))) { stop = true; break }
                    }
                    if (stop) break
                }
            }
            "YEARLY" -> {
                for (i in 0 until 2000) {
                    val y = by + i * rule.interval
                    if (bd > daysIn(y, bm, ev.tz)) continue // vd 29/2 năm không nhuận
                    if (!accept(at(y, bm, bd))) break
                }
            }
            else -> { // HOURLY/MINUTELY...: không hỗ trợ, chỉ lấy lần đầu
                if (ev.startMs < rangeEnd && ev.startMs + len > rangeStart) res.add(ev.startMs)
            }
        }
        return res
    }
}

// ============================================================
//  POP-UP ĐỒNG BỘ (đặt trong AnimatedPopupOverlay ở MainActivity)
// ============================================================

/** Màu chấm riêng của từng nguồn đồng bộ (lưới lịch, chip lọc, pop-up) — đổi màu ở đây nếu muốn. */
internal fun syncColor(s: SyncSource): Color = when (s) {
    SyncSource.GOOGLE -> Color(0xFF2979FF)
    SyncSource.MI -> Color(0xFFFF6700)
    SyncSource.ICS -> Color(0xFF90A4AE)
}
private val SYNC_RED = Color(0xFFE53935)

@Composable
internal fun McSyncSheet(
    palette: AdaptivePalette,
    accent: Color,
    onChanged: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Có nhiều tài khoản cùng loại => cho chọn 1
    var choiceSource by remember { mutableStateOf<SyncSource?>(null) }
    var choices by remember { mutableStateOf<List<SyncAccountRef>>(emptyList()) }
    var pendingSource by remember { mutableStateOf<SyncSource?>(null) }

    // Back: đang mở danh sách chọn tài khoản thì thu danh sách lại trước; nếu không, Back đóng pop-up
    // (do BackHandler của AnimatedPopupOverlay ở MainActivity xử lý, giống mọi pop-up khác trong app)
    BackHandler(enabled = choiceSource != null) {
        choiceSource = null
        choices = emptyList()
    }

    fun changed() {
        tick++
        onChanged()
    }

    fun link(src: SyncSource, ref: SyncAccountRef) {
        CalendarSyncPrefs.setAccount(context, src, ref)
        CalendarSyncHelper.requestSync(context, ref)
        choiceSource = null
        choices = emptyList()
        message = "Đã kết nối ${ref.name}."
        changed()
    }

    fun beginAccount(src: SyncSource) {
        busy = true
        scope.launch {
            val accs = withContext(Dispatchers.IO) { CalendarSyncHelper.listAccounts(context, src) }
            busy = false
            when {
                accs.isEmpty() -> message = if (src == SyncSource.GOOGLE) {
                    "Chưa thấy tài khoản Google nào có lịch trên máy. Vào Cài đặt > Tài khoản > Google, " +
                        "đăng nhập và bật đồng bộ \"Lịch\", rồi thử lại."
                } else {
                    "Chưa thấy tài khoản Xiaomi nào có lịch trên máy. Vào Cài đặt > Tài khoản Xiaomi, " +
                        "đăng nhập và bật đồng bộ \"Lịch\", rồi thử lại."
                }
                accs.size == 1 -> link(src, accs[0])
                else -> {
                    choiceSource = src
                    choices = accs
                    message = null
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val src = pendingSource
        pendingSource = null
        if (granted && src != null) {
            beginAccount(src)
        } else if (!granted) {
            message = "Cần cho phép app đọc Lịch để đồng bộ. Bạn có thể cấp lại trong Cài đặt > Ứng dụng > Quyền."
        }
    }

    val icsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) { CalendarSyncHelper.importIcs(context, uri) }
                busy = false
                r.onSuccess { n ->
                    message = "Đã nhập $n sự kiện từ file."
                    changed()
                }.onFailure { e ->
                    message = e.message ?: "Không nhập được file."
                }
            }
        }
    }

    fun connect(src: SyncSource) {
        message = null
        choiceSource = null
        if (src == SyncSource.ICS) {
            icsLauncher.launch(arrayOf("*/*"))
        } else if (!CalendarSyncHelper.hasPermission(context)) {
            pendingSource = src
            permLauncher.launch(Manifest.permission.READ_CALENDAR)
        } else {
            beginAccount(src)
        }
    }

    fun remove(src: SyncSource) {
        CalendarSyncHelper.removeSource(context, src)
        if (choiceSource == src) {
            choiceSource = null
            choices = emptyList()
        }
        message = "Đã xóa ${src.label}. Bạn có thể thêm nguồn mới."
        changed()
    }

    val maxH = (LocalConfiguration.current.screenHeightDp * 0.82f).dp

    LiquidGlassPopupSurface(
        palette = palette,
        modifier = Modifier.widthIn(max = 380.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(max = maxH)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "ĐỒNG BỘ LỊCH",
                    color = accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f)
                )
                GlassPillButton(
                    onClick = onClose,
                    accentColor = accent,
                    palette = palette,
                    modifier = Modifier.size(30.dp),
                    style = GlassPillStyle.GLASS,
                    cornerRadius = 15.dp,
                    contentPadding = PaddingValues(0.dp),
                    labelTextStyle = false
                ) {
                    Text("✕", color = palette.popupTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                "Sự kiện đồng bộ hiển thị bằng các chấm trên lưới lịch. " +
                    "Mỗi loại chỉ gắn được một nguồn, muốn đổi, hãy xóa nguồn cũ trước.",
                color = palette.popupTextSecondary,
                fontSize = 11.5.sp
            )

            // tick đọc ở đây để Compose vẽ lại các hàng sau khi thêm / xóa
            val version = tick
            SyncSource.entries.forEach { src ->
                key(src, version) {
                    val linked = CalendarSyncPrefs.isLinked(context, src)
                    val detail = when {
                        src == SyncSource.ICS -> CalendarSyncPrefs.icsName(context)
                        else -> CalendarSyncPrefs.account(context, src)?.name
                    }
                    McSyncRow(
                        source = src,
                        detail = detail,
                        linked = linked,
                        busy = busy,
                        palette = palette,
                        accent = accent,
                        onConnect = { connect(src) },
                        onRemove = { remove(src) },
                        onRefresh = {
                            CalendarSyncPrefs.account(context, src)?.let {
                                CalendarSyncHelper.requestSync(context, it)
                                message = "Đã yêu cầu máy đồng bộ lại. Sự kiện mới có thể cần vài giây đến vài phút."
                            }
                            changed()
                        }
                    )
                    if (choiceSource == src && choices.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            Text(
                                "Chọn tài khoản:",
                                color = palette.popupTextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            choices.forEach { ref ->
                                SyncPill(
                                    text = ref.name,
                                    color = syncColor(src),
                                    palette = palette,
                                    onClick = { link(src, ref) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            message?.let {
                Text(it, color = palette.popupTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Text(
                "• Google / Xiaomi: đọc từ Lịch của máy (cần quyền Lịch, chỉ đọc, không sửa gì). " +
                    "Lịch nào bạn ẩn trong app Lịch của máy thì ở đây cũng ẩn.\n" +
                    "• File .ics: là bản chụp tại lúc chọn file; muốn cập nhật hãy xóa rồi chọn lại.",
                color = palette.popupTextSecondary.copy(alpha = 0.85f),
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
private fun McSyncRow(
    source: SyncSource,
    detail: String?,
    linked: Boolean,
    busy: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onConnect: () -> Unit,
    onRemove: () -> Unit,
    onRefresh: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val col = syncColor(source)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.60f else 0.40f))
            .background(palette.liquidGlassBrush)
            .background(if (linked) col.copy(alpha = 0.14f) else Color.Transparent)
            // Vệt sáng phía trên kiểu kính
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (palette.isDark) 0.07f else 0.30f), Color.Transparent)
                )
            )
            .then(
                if (linked) Modifier.border(1.2.dp, SolidColor(col.copy(alpha = 0.60f)), shape)
                else Modifier.border(1.dp, palette.liquidGlassBorder, shape)
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(col))
            Spacer(Modifier.width(7.dp))
            Text(source.label, color = palette.popupTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            if (linked) "Đang đồng bộ: ${detail.orEmpty()}" else "Chưa kết nối",
            color = if (linked) col else palette.popupTextSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (linked) {
                if (source != SyncSource.ICS) {
                    SyncPill("Làm mới", accent, palette, onRefresh, enabled = !busy)
                }
                SyncPill("Xóa", SYNC_RED, palette, onRemove, enabled = !busy)
            } else {
                SyncPill(
                    if (source == SyncSource.ICS) "Chọn file" else "Kết nối",
                    accent, palette, onConnect, enabled = !busy, filled = true
                )
            }
        }
    }
}

@Composable
private fun SyncPill(
    text: String,
    color: Color,
    palette: AdaptivePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = color,
        palette = palette,
        modifier = modifier,
        // Nút chính cũng là kính (pha màu nhấn), không dùng nền đặc
        style = if (filled) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
        enabled = enabled,
        cornerRadius = 50.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
        labelTextStyle = false
    ) {
        Text(
            text,
            color = if (filled) palette.popupTextPrimary else color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}
