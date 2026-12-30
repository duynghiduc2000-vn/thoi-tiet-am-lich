package com.mrwind.vn

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Sao lưu & chuyển máy: xuất / nhập cài đặt, thông tin cá nhân, lịch sử, ghi chú ngày Âm lịch,
 * sinh nhật, ngày kỷ niệm Âm lịch, điểm danh và huy hiệu ra một file JSON.
 *
 * - File chỉ chứa dữ liệu của người dùng, KHÔNG chứa mật khẩu hay khoá nào.
 * - Khi nhập, mọi giá trị đều được kiểm tra (kiểu, phạm vi, độ dài) và chỉ những khoá
 *   nằm trong danh sách cho phép mới được ghi, nên file lạ/hỏng không làm hỏng app.
 */
object BackupHelper {
    private const val APP_ID = "thoi_tiet_am_lich"
    private const val FORMAT_VERSION = 1
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024

    private const val NOTE_PREFIX = "lunar_day_note_"
    private val NOTE_KEY_REGEX = Regex("[A-Za-z0-9_.:+\\-]{1,48}")
    private const val MAX_NOTE_LEN = 2000
    private const val MAX_NOTES = 1000

    private const val GBD_PREFS = "good_bad_day_history_prefs"
    private const val GBD_KEY = "entries"

    // Lịch sử rút bài Tarot (TarotData.kt: TarotStore)
    private const val TAROT_PREFS = "tarot_prefs"
    private const val TAROT_KEY = "history"
    private const val MAX_TAROT = 60

    // Ngày sinh + giới tính của thẻ Tử vi / Can chi (MainActivity: TuViCanChiStore)
    private const val TUVI_PREFS = "tuvi_canchi_prefs"
    private const val TUVI_DAY = "birth_day"
    private const val TUVI_MONTH = "birth_month"
    private const val TUVI_YEAR = "birth_year"
    private const val TUVI_MALE = "birth_is_male"

    private const val MAX_LUNAR_EVENTS = 40
    private const val MAX_MANUAL_EVENTS = 300
    private const val MAX_MANUAL_REMINDER_MIN = 43_200
    private const val MAX_HISTORY = 20

    private enum class Kind { BOOL, INT, FLOAT, STRING, STRING_ARRAY }

    /**
     * @param onlyWhenManualLocation chỉ xuất khi đang dùng vị trí thủ công (không dùng GPS).
     * @param keepIfAbsent khi file không có khoá này thì giữ nguyên giá trị hiện tại trên máy.
     */
    private class Spec(
        val key: String,
        val kind: Kind,
        val min: Double = Double.NEGATIVE_INFINITY,
        val max: Double = Double.POSITIVE_INFINITY,
        val maxLen: Int = 200,
        val keepIfAbsent: Boolean = false
    )

    // Danh sách cài đặt được phép sao lưu (khoá trong AppPrefs)
    private val SETTINGS = listOf(
        Spec("app_theme_mode", Kind.INT, 0.0, 2.0),
        Spec("top_weather_bg_enabled", Kind.BOOL, keepIfAbsent = true),
        Spec("bg_music_enabled", Kind.BOOL),
        Spec("bg_music_volume_v2", Kind.FLOAT, 0.0, 1.0),
        Spec("widget_bg_mode", Kind.INT, 0.0, 4.0),
        Spec("accent_color", Kind.INT),
        Spec("widget_own_color_on", Kind.BOOL),
        Spec("widget_own_color", Kind.INT),
        Spec("show_seconds", Kind.BOOL),
        Spec("show_weather_effect", Kind.BOOL),
        Spec("show_lunar_date", Kind.BOOL),
        Spec("show_solar_date", Kind.BOOL),
        Spec("show_location_name", Kind.BOOL),
        Spec("show_seven_day_forecast", Kind.BOOL),
        Spec("show_signature", Kind.BOOL),
        Spec("signature", Kind.STRING, maxLen = 100),
        Spec("scale_clock", Kind.INT, 1.0, 20.0),
        Spec("scale_lunar", Kind.INT, 1.0, 20.0),
        Spec("scale_solar", Kind.INT, 1.0, 20.0),
        Spec("scale_sig", Kind.INT, 1.0, 20.0),
        Spec("auto_location", Kind.BOOL),
        Spec("holiday_reminder_enabled", Kind.BOOL),
        Spec("enabled_holiday_ids_json", Kind.STRING_ARRAY),
        Spec("lunar_useful_notify_enabled", Kind.BOOL),
        Spec("ky_notify_enabled", Kind.BOOL),
        Spec("morning_brief_notify_enabled", Kind.BOOL),
        Spec("ram_mung1_reminder_v2", Kind.BOOL),
        Spec("weather_alert_enabled", Kind.BOOL),
        // Vị trí thủ công (chỉ có trong file khi không dùng GPS)
        Spec("w_loc", Kind.STRING, maxLen = 120, keepIfAbsent = true),
        Spec("w_lat", Kind.FLOAT, -90.0, 90.0, keepIfAbsent = true),
        Spec("w_lon", Kind.FLOAT, -180.0, 180.0, keepIfAbsent = true)
    )

    private val LOCATION_KEYS = setOf("w_loc", "w_lat", "w_lon")

    /** Tóm tắt nội dung file sao lưu để hiện cho người dùng xác nhận. */
    data class Summary(
        val settings: Int,
        val birthdays: Int,
        val lunarEvents: Int,
        val lunarHistory: Int,
        val ageHistory: Int,
        val goodBadHistory: Int,
        val notes: Int,
        val manualEvents: Int = 0,
        /** Số huy hiệu đã đạt trong file (chỉ có nghĩa khi [hasBadges] = true). */
        val badges: Int = 0,
        val hasBadges: Boolean = false,
        /** Có ngày sinh xem Tử vi / Can chi trong file (chỉ có nghĩa khi file có mục này). */
        val hasTuVi: Boolean = false,
        /** Số lần rút bài Tarot trong file (0 nếu file cũ không có mục này). */
        val tarotHistory: Int = 0,
        /** Có Thông tin cá nhân trong file. */
        val hasPersonalInfo: Boolean = false
    ) {
        val historyTotal: Int get() = lunarHistory + ageHistory + goodBadHistory + tarotHistory
    }

    /** Ngày sinh + giới tính dùng cho thẻ Tử vi / Can chi. */
    class TuViData internal constructor(
        val day: Int,
        val month: Int,
        val year: Int,
        val isMale: Boolean
    )

    /** Dữ liệu đã kiểm tra hợp lệ, sẵn sàng ghi vào máy. */
    class ParsedBackup internal constructor(
        val exportedAt: Long,
        val summary: Summary,
        internal val settingsPut: Map<String, Any>,
        internal val settingsRemove: List<String>,
        internal val birthdays: List<BirthdayItem>,
        internal val lunarEvents: List<LunarCustomEventItem>,
        internal val lunarHistory: List<LunarLookupHistoryItem>,
        internal val ageHistory: List<AgeHistoryItem>,
        internal val goodBadHistory: JSONArray,
        internal val notes: Map<String, String>,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên sự kiện hiện có trên máy. */
        internal val manualEvents: List<ManualEvent>? = null,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên hóa đơn hiện có trên máy. */
        internal val bills: List<BillItem>? = null,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên thuốc và thói quen hiện có trên máy. */
        internal val medHabit: MedBackup? = null,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên điểm danh / huy hiệu hiện có trên máy. */
        internal val badges: BadgeState? = null,
        /** false = file sao lưu cũ không có mục này -> giữ nguyên ngày sinh Tử vi hiện có trên máy. */
        internal val tuViProvided: Boolean = false,
        /** Khi [tuViProvided] = true: null nghĩa là file không có ngày sinh (xóa ngày sinh trên máy). */
        internal val tuVi: TuViData? = null,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên lịch sử Tarot hiện có trên máy. */
        internal val tarotHistory: JSONArray? = null,
        /** false = file sao lưu cũ không có mục này -> giữ nguyên Thông tin cá nhân hiện có trên máy. */
        internal val personalInfoProvided: Boolean = false,
        /** Khi [personalInfoProvided] = true: null nghĩa là file không có thông tin (xóa thông tin trên máy). */
        internal val personalInfo: PersonalInfo? = null,
        /** null = file sao lưu cũ không có mục này -> giữ nguyên Sổ thu chi hiện có trên máy. */
        internal val ledger: LedgerBackup? = null,
        /** null = file sao lưu cũ -> giữ nguyên tùy chọn hình khóa, tâm trạng, MBTI trên máy. */
        internal val extras: JSONObject? = null
    )

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "ThoiTietAmLich_SaoLuu_$stamp.json"
    }

    // ------------------------------------------------------------------
    //  XUẤT
    // ------------------------------------------------------------------

    fun buildBackupJson(context: Context): String {
        val prefs = AppPrefs.backupPrefs(context)
        val all = prefs.all
        val autoLocation = (all["auto_location"] as? Boolean) ?: true

        val root = JSONObject()
        root.put("app", APP_ID)
        root.put("format", FORMAT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            root.put("appVersion", info.versionName ?: "")
        } catch (_: Exception) {
        }

        // Cài đặt
        val settings = JSONObject()
        for (spec in SETTINGS) {
            if (spec.key in LOCATION_KEYS && autoLocation) continue
            val v = all[spec.key] ?: continue
            when (spec.kind) {
                Kind.BOOL -> (v as? Boolean)?.let { settings.put(spec.key, it) }
                Kind.INT -> (v as? Int)?.let { settings.put(spec.key, it) }
                Kind.FLOAT -> (v as? Float)?.toDouble()?.takeIf { it.isFinite() }?.let { settings.put(spec.key, it) }
                Kind.STRING -> (v as? String)?.let { settings.put(spec.key, it) }
                Kind.STRING_ARRAY -> (v as? String)?.let {
                    try {
                        settings.put(spec.key, JSONArray(it))
                    } catch (_: Exception) {
                    }
                }
            }
        }
        root.put("settings", settings)

        // Sinh nhật
        val birthdays = JSONArray()
        AppPrefs.getBirthdays(context).forEach {
            birthdays.put(
                JSONObject().put("id", it.id).put("name", it.name).put("day", it.day).put("month", it.month)
                    .put("remindDays", it.remindDays).put("remindHour", it.remindHour).put("remindMinute", it.remindMinute)
            )
        }
        root.put("birthdays", birthdays)

        // Ngày kỷ niệm Âm lịch đã thêm
        val events = JSONArray()
        AppPrefs.getLunarCustomEvents(context).forEach {
            events.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("lunarDay", it.lunarDay)
                    .put("lunarMonth", it.lunarMonth)
                    .put("isLeapMonth", it.isLeapMonth)
                    .put("remindDays", it.remindDays)
                    .put("remindHour", it.remindHour)
                    .put("remindMinute", it.remindMinute)
            )
        }
        root.put("lunarEvents", events)

        // Sự kiện thêm thủ công (có giờ, nhắc nhở, lặp lại)
        val manual = JSONArray()
        ManualEventHelper.loadAll(context).forEach {
            manual.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("description", it.description)
                    .put("allDay", it.allDay)
                    .put("start", it.startMillis)
                    .put("end", it.endMillis)
                    .put("reminder", it.reminderMinutes)
                    .put("repeat", it.repeat.key)
                    .put("kind", it.kind)
                    .put("remindAt", it.remindAtMin)
            )
        }
        root.put("manualEvents", manual)

        // Hóa đơn (tên, số tiền, ngày đến hạn, nhắc, lặp lại, trạng thái đã thanh toán)
        root.put("bills", BillHelper.toJsonArray(BillHelper.loadAll(context)))

        // Thuốc và thói quen (thuốc, thói quen, nhật ký uống thuốc, nhật ký thói quen)
        root.put("medHabit", MedHelper.exportBackup(context))

        // Lịch sử
        val history = JSONObject()
        val lunarHistory = JSONArray()
        AppPrefs.getLunarHistory(context).forEach {
            lunarHistory.put(
                JSONObject()
                    .put("id", it.id)
                    .put("solarDay", it.solarDay)
                    .put("solarMonth", it.solarMonth)
                    .put("solarYear", it.solarYear)
                    .put("lunarSummary", it.lunarSummary)
                    .put("searchedAt", it.searchedAt)
            )
        }
        history.put("lunarLookup", lunarHistory)
        val ageHistory = JSONArray()
        AppPrefs.getAgeHistory(context).forEach {
            ageHistory.put(
                JSONObject()
                    .put("id", it.id)
                    .put("birthDay", it.birthDay)
                    .put("birthMonth", it.birthMonth)
                    .put("birthYear", it.birthYear)
                    .put("ageSummary", it.ageSummary)
                    .put("calculatedAt", it.calculatedAt)
            )
        }
        history.put("age", ageHistory)
        history.put("goodBadDay", readGoodBadDayRaw(context))
        history.put("tarot", readTarotRaw(context))
        root.put("history", history)

        // Ghi chú theo ngày Âm lịch
        val notes = JSONObject()
        for ((k, v) in all) {
            if (!k.startsWith(NOTE_PREFIX)) continue
            val text = (v as? String)?.trim().orEmpty()
            if (text.isEmpty()) continue
            val noteKey = k.removePrefix(NOTE_PREFIX)
            if (NOTE_KEY_REGEX.matches(noteKey)) notes.put(noteKey, text.take(MAX_NOTE_LEN))
        }
        root.put("notes", notes)

        // Điểm danh & huy hiệu
        root.put("badges", BadgeHelper.exportJson(context))

        // Ngày sinh Tử vi / Can chi (object rỗng = chưa nhập)
        root.put("tuvi", readTuViJson(context))

        // Thông tin cá nhân (object rỗng = chưa lưu)
        root.put("personalInfo", readPersonalInfoJson(context))

        // Sổ thu chi
        root.put("ledger", LedgerStore.exportBackup(context))

        // Tùy chọn Màn hình khóa, nhật ký tâm trạng, MBTI
        root.put("extras", ExtraBackup.export(context))

        return root.toString(2)
    }

    private fun readPersonalInfoJson(context: Context): JSONObject {
        val o = JSONObject()
        val p = PersonalInfoStore.load(context) ?: return o
        o.put("lastName", p.lastName)
            .put("middleName", p.middleName)
            .put("firstName", p.firstName)
            .put("day", p.day)
            .put("month", p.month)
            .put("year", p.year)
            .put("male", p.isMale)
            .put("hobbies", p.hobbies)
            .put("bio", p.bio)
            .put("bankBin", p.bankBin)
            .put("bankAccount", p.bankAccount)
            .put("bankHolder", p.bankHolder)
        return o
    }

    private fun readTuViJson(context: Context): JSONObject {
        val o = JSONObject()
        try {
            val p = context.getSharedPreferences(TUVI_PREFS, Context.MODE_PRIVATE)
            val d = p.getInt(TUVI_DAY, 0)
            val m = p.getInt(TUVI_MONTH, 0)
            val y = p.getInt(TUVI_YEAR, 0)
            if (d in 1..31 && m in 1..12 && y in 1900..2200) {
                o.put("day", d).put("month", m).put("year", y).put("male", p.getBoolean(TUVI_MALE, true))
            }
        } catch (_: Exception) {
        }
        return o
    }

    private fun readTarotRaw(context: Context): JSONArray {
        return try {
            val raw = context.getSharedPreferences(TAROT_PREFS, Context.MODE_PRIVATE).getString(TAROT_KEY, null)
            if (raw.isNullOrBlank()) JSONArray() else JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun readGoodBadDayRaw(context: Context): JSONArray {
        return try {
            val raw = context.getSharedPreferences(GBD_PREFS, Context.MODE_PRIVATE).getString(GBD_KEY, null)
            if (raw.isNullOrBlank()) JSONArray() else JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    /** Ghi file sao lưu vào [uri] (do người dùng chọn qua hộp thoại lưu file). */
    suspend fun exportToUri(context: Context, uri: android.net.Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bytes = buildBackupJson(context).toByteArray(Charsets.UTF_8)
            val resolver = context.contentResolver
            var stream: java.io.OutputStream? = null
            try {
                stream = resolver.openOutputStream(uri, "wt")
            } catch (_: Exception) {
            }
            if (stream == null) stream = resolver.openOutputStream(uri)
            val out = stream ?: return@withContext false
            out.use { it.write(bytes) }
            true
        } catch (_: Exception) {
            false
        }
    }

    // ------------------------------------------------------------------
    //  NHẬP
    // ------------------------------------------------------------------

    /** Đọc + kiểm tra file. Ném [IllegalArgumentException] với thông báo tiếng Việt nếu file không hợp lệ. */
    suspend fun readAndParse(context: Context, uri: android.net.Uri): ParsedBackup = withContext(Dispatchers.IO) {
        val text = readText(context, uri)
        parse(text)
    }

    private fun readText(context: Context, uri: android.net.Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Không mở được file đã chọn")
        input.use {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = it.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_FILE_BYTES) throw IllegalArgumentException("File quá lớn, không phải file sao lưu của ứng dụng")
                out.write(buf, 0, n)
            }
            return out.toString("UTF-8").trimStart('\uFEFF')
        }
    }

    fun parse(text: String): ParsedBackup {
        val root = try {
            JSONObject(text)
        } catch (_: Exception) {
            throw IllegalArgumentException("File không đúng định dạng sao lưu")
        }
        if (root.optString("app") != APP_ID) {
            throw IllegalArgumentException("Đây không phải file sao lưu của ứng dụng Thời tiết & Âm lịch")
        }
        if (root.optInt("format", 0) !in 1..FORMAT_VERSION) {
            throw IllegalArgumentException("File sao lưu tạo bởi phiên bản mới hơn, hãy cập nhật ứng dụng rồi thử lại")
        }

        // ----- Cài đặt -----
        val settingsJson = root.optJSONObject("settings") ?: JSONObject()
        val put = LinkedHashMap<String, Any>()
        val remove = ArrayList<String>()
        for (spec in SETTINGS) {
            val value = if (settingsJson.has(spec.key)) settingsJson.opt(spec.key) else null
            val parsed = if (value == null) null else parseSetting(spec, value)
            when {
                parsed != null -> put[spec.key] = parsed
                spec.keepIfAbsent -> Unit
                else -> remove.add(spec.key)
            }
        }
        // Chỉ ghi vị trí khi đủ cả 3 trường; thiếu thì bỏ hết để tránh lệch dữ liệu
        if (LOCATION_KEYS.any { it !in put }) LOCATION_KEYS.forEach { put.remove(it) }

        // ----- Sinh nhật -----
        val birthdays = ArrayList<BirthdayItem>()
        val usedIds = HashSet<String>()
        root.optJSONArray("birthdays")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = str(o, "name", 80).trim()
                val day = intIn(o, "day", 1, 31) ?: continue
                val month = intIn(o, "month", 1, 12) ?: continue
                if (name.isEmpty()) continue
                birthdays.add(
                    BirthdayItem(
                        uniqueId(o, usedIds), name, day, month,
                        remindDays = intIn(o, "remindDays", 0, 30) ?: 0,
                        remindHour = intIn(o, "remindHour", 0, 23) ?: 8,
                        remindMinute = intIn(o, "remindMinute", 0, 59) ?: 0
                    )
                )
            }
        }

        // ----- Ngày kỷ niệm Âm lịch -----
        val events = ArrayList<LunarCustomEventItem>()
        usedIds.clear()
        root.optJSONArray("lunarEvents")?.let { arr ->
            for (i in 0 until arr.length()) {
                if (events.size >= MAX_LUNAR_EVENTS) break
                val o = arr.optJSONObject(i) ?: continue
                val title = str(o, "title", 120).trim()
                val day = intIn(o, "lunarDay", 1, 30) ?: continue
                val month = intIn(o, "lunarMonth", 1, 12) ?: continue
                if (title.isEmpty()) continue
                events.add(
                    LunarCustomEventItem(
                        id = uniqueId(o, usedIds),
                        title = title,
                        lunarDay = day,
                        lunarMonth = month,
                        isLeapMonth = o.optBoolean("isLeapMonth", false),
                        remindDays = intIn(o, "remindDays", 0, 30) ?: 0,
                        remindHour = intIn(o, "remindHour", 0, 23) ?: 8,
                        remindMinute = intIn(o, "remindMinute", 0, 59) ?: 0
                    )
                )
            }
        }

        // ----- Sự kiện thêm thủ công -----
        var manualEvents: List<ManualEvent>? = null
        root.optJSONArray("manualEvents")?.let { arr ->
            val list = ArrayList<ManualEvent>()
            usedIds.clear()
            for (i in 0 until arr.length()) {
                if (list.size >= MAX_MANUAL_EVENTS) break
                val o = arr.optJSONObject(i) ?: continue
                val start = (o.opt("start") as? Number)?.toLong() ?: continue
                val end = (o.opt("end") as? Number)?.toLong() ?: continue
                if (start <= 0L || end < start) continue
                val repeat = EventRepeat.fromKey(o.optString("repeat", "never"))
                val reminder = intIn(o, "reminder", 0, MAX_MANUAL_REMINDER_MIN)
                    ?: ManualEventHelper.DEFAULT_REMINDER_MINUTES
                list.add(
                    ManualEvent(
                        id = uniqueId(o, usedIds),
                        title = str(o, "title", 120).trim(),
                        description = str(o, "description", 1000).trim(),
                        allDay = o.optBoolean("allDay", false),
                        startMillis = start,
                        endMillis = end,
                        reminderMinutes = reminder,
                        repeat = repeat,
                        kind = o.optString("kind", "event").takeIf { it == "anniversary" } ?: "event",
                        remindAtMin = intIn(o, "remindAt", -1, 1439) ?: -1
                    )
                )
            }
            manualEvents = list
        }

        // ----- Hóa đơn (null = file sao lưu cũ không có mục này -> giữ nguyên hóa đơn hiện có trên máy) -----
        val bills: List<BillItem>? = root.optJSONArray("bills")?.let { BillHelper.parseJsonArray(it) }

        // ----- Thuốc và thói quen (null = file sao lưu cũ không có mục này -> giữ nguyên dữ liệu hiện có trên máy) -----
        val medHabit: MedBackup? = MedHelper.parseBackup(root.optJSONObject("medHabit"))

        // ----- Lịch sử -----
        val historyJson = root.optJSONObject("history") ?: JSONObject()

        val lunarHistory = ArrayList<LunarLookupHistoryItem>()
        usedIds.clear()
        historyJson.optJSONArray("lunarLookup")?.let { arr ->
            for (i in 0 until arr.length()) {
                if (lunarHistory.size >= MAX_HISTORY) break
                val o = arr.optJSONObject(i) ?: continue
                val d = intIn(o, "solarDay", 1, 31) ?: continue
                val m = intIn(o, "solarMonth", 1, 12) ?: continue
                val y = intIn(o, "solarYear", 1, 9999) ?: continue
                lunarHistory.add(
                    LunarLookupHistoryItem(
                        id = uniqueId(o, usedIds),
                        solarDay = d,
                        solarMonth = m,
                        solarYear = y,
                        lunarSummary = str(o, "lunarSummary", 300),
                        searchedAt = longOr(o, "searchedAt")
                    )
                )
            }
        }

        val ageHistory = ArrayList<AgeHistoryItem>()
        usedIds.clear()
        historyJson.optJSONArray("age")?.let { arr ->
            for (i in 0 until arr.length()) {
                if (ageHistory.size >= MAX_HISTORY) break
                val o = arr.optJSONObject(i) ?: continue
                val d = intIn(o, "birthDay", 1, 31) ?: continue
                val m = intIn(o, "birthMonth", 1, 12) ?: continue
                val y = intIn(o, "birthYear", 1, 9999) ?: continue
                ageHistory.add(
                    AgeHistoryItem(
                        id = uniqueId(o, usedIds),
                        birthDay = d,
                        birthMonth = m,
                        birthYear = y,
                        ageSummary = str(o, "ageSummary", 300),
                        calculatedAt = longOr(o, "calculatedAt")
                    )
                )
            }
        }

        val goodBad = JSONArray()
        historyJson.optJSONArray("goodBadDay")?.let { arr ->
            for (i in 0 until arr.length()) {
                if (goodBad.length() >= MAX_HISTORY) break
                val o = arr.optJSONObject(i) ?: continue
                val d = intIn(o, "d", 1, 31) ?: continue
                val m = intIn(o, "m", 1, 12) ?: continue
                val y = intIn(o, "y", 1, 9999) ?: continue
                goodBad.put(
                    JSONObject()
                        .put("d", d)
                        .put("m", m)
                        .put("y", y)
                        .put("male", o.optBoolean("male", true))
                        .put("a", str(o, "a", 120))
                        .put("t", longOr(o, "t"))
                )
            }
        }

        // ----- Lịch sử Tarot -----
        var tarot: JSONArray? = null
        if (historyJson.has("tarot")) {
            val out = JSONArray()
            val seenDays = HashSet<Int>()
            historyJson.optJSONArray("tarot")?.let { arr ->
                for (i in 0 until arr.length()) {
                    if (out.length() >= MAX_TAROT) break
                    val o = arr.optJSONObject(i) ?: continue
                    val day = intIn(o, "d", 19000101, 22001231) ?: continue
                    if ((day / 100) % 100 !in 1..12 || day % 100 !in 1..31) continue
                    val c = intIn(o, "c", 0, 77) ?: continue
                    if (!seenDays.add(day)) continue
                    out.put(
                        JSONObject()
                            .put("d", day)
                            .put("c", c)
                            .put("r", o.optBoolean("r", false))
                            .put("t", longOr(o, "t"))
                    )
                }
            }
            tarot = out
        }

        // ----- Ghi chú -----
        val notes = LinkedHashMap<String, String>()
        root.optJSONObject("notes")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext() && notes.size < MAX_NOTES) {
                val k = keys.next()
                if (!NOTE_KEY_REGEX.matches(k)) continue
                if (obj.isNull(k)) continue
                val text = obj.optString(k, "").trim().take(MAX_NOTE_LEN)
                if (text.isNotEmpty()) notes[k] = text
            }
        }

        // ----- Điểm danh & huy hiệu -----
        val badges = BadgeHelper.fromJson(root.optJSONObject("badges"))?.let { BadgeHelper.sanitizeRestored(it) }

        // ----- Ngày sinh Tử vi / Can chi -----
        val tuViProvided = root.has("tuvi")
        var tuVi: TuViData? = null
        root.optJSONObject("tuvi")?.let { o ->
            val d = intIn(o, "day", 1, 31)
            val m = intIn(o, "month", 1, 12)
            val y = intIn(o, "year", 1900, 2200)
            if (d != null && m != null && y != null) {
                tuVi = TuViData(d, m, y, o.optBoolean("male", true))
            }
        }

        // ----- Thông tin cá nhân -----
        val personalProvided = root.has("personalInfo")
        var personal: PersonalInfo? = null
        root.optJSONObject("personalInfo")?.let { o ->
            val d = intIn(o, "day", 1, 31)
            val m = intIn(o, "month", 1, 12)
            val y = intIn(o, "year", 1900, 2200)
            if (d != null && m != null && y != null) {
                personal = PersonalInfoStore.sanitize(
                    lastName = str(o, "lastName", PersonalInfoStore.MAX_NAME),
                    middleName = str(o, "middleName", PersonalInfoStore.MAX_NAME),
                    firstName = str(o, "firstName", PersonalInfoStore.MAX_NAME),
                    day = d,
                    month = m,
                    year = y,
                    isMale = o.optBoolean("male", true),
                    hobbies = str(o, "hobbies", PersonalInfoStore.MAX_HOBBIES),
                    bio = str(o, "bio", PersonalInfoStore.MAX_BIO),
                    bankBin = str(o, "bankBin", 6),
                    bankAccount = str(o, "bankAccount", BankQr.MAX_ACCOUNT),
                    bankHolder = str(o, "bankHolder", BankQr.MAX_HOLDER)
                )
            }
        }

        val settingsCount = put.keys.count { it !in LOCATION_KEYS } + if (LOCATION_KEYS.all { it in put }) 1 else 0
        val summary = Summary(
            settings = settingsCount,
            birthdays = birthdays.size,
            lunarEvents = events.size,
            lunarHistory = lunarHistory.size,
            ageHistory = ageHistory.size,
            goodBadHistory = goodBad.length(),
            notes = notes.size,
            manualEvents = manualEvents?.size ?: 0,
            badges = badges?.unlocked?.size ?: 0,
            hasBadges = badges != null,
            hasTuVi = tuVi != null,
            tarotHistory = tarot?.length() ?: 0,
            hasPersonalInfo = personal != null
        )
        return ParsedBackup(
            exportedAt = root.optLong("exportedAt", 0L),
            summary = summary,
            settingsPut = put,
            settingsRemove = remove,
            birthdays = birthdays,
            lunarEvents = events,
            lunarHistory = lunarHistory,
            ageHistory = ageHistory,
            goodBadHistory = goodBad,
            notes = notes,
            manualEvents = manualEvents,
            bills = bills,
            medHabit = medHabit,
            badges = badges,
            tuViProvided = tuViProvided,
            tuVi = tuVi,
            tarotHistory = tarot,
            personalInfoProvided = personalProvided,
            personalInfo = personal,
            ledger = LedgerStore.parseBackup(root.optJSONObject("ledger")),
            extras = root.optJSONObject("extras")
        )
    }

    private fun parseSetting(spec: Spec, v: Any): Any? {
        return when (spec.kind) {
            Kind.BOOL -> v as? Boolean
            Kind.INT -> {
                val n = v as? Number ?: return null
                val d = n.toDouble()
                if (!d.isFinite() || d != Math.floor(d)) return null
                d.coerceIn(spec.min.coerceAtLeast(Int.MIN_VALUE.toDouble()), spec.max.coerceAtMost(Int.MAX_VALUE.toDouble())).toInt()
            }
            Kind.FLOAT -> {
                val n = v as? Number ?: return null
                val d = n.toDouble()
                if (!d.isFinite()) return null
                d.coerceIn(spec.min, spec.max).toFloat()
            }
            Kind.STRING -> {
                val s = v as? String ?: return null
                s.take(spec.maxLen)
            }
            Kind.STRING_ARRAY -> {
                val arr = v as? JSONArray ?: return null
                val out = JSONArray()
                for (i in 0 until minOf(arr.length(), 500)) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotEmpty() && s.length <= 80) out.put(s)
                }
                out.toString()
            }
        }
    }

    private fun str(o: JSONObject, key: String, max: Int): String =
        if (o.isNull(key)) "" else o.optString(key, "").take(max)

    private fun intIn(o: JSONObject, key: String, min: Int, max: Int): Int? {
        val n = o.opt(key) as? Number ?: return null
        val d = n.toDouble()
        if (!d.isFinite() || d != Math.floor(d)) return null
        val i = d.toInt()
        return if (i in min..max) i else null
    }

    private fun longOr(o: JSONObject, key: String): Long = (o.opt(key) as? Number)?.toLong() ?: 0L

    private fun uniqueId(o: JSONObject, used: MutableSet<String>): String {
        var id = str(o, "id", 64).trim()
        if (id.isEmpty() || !used.add(id)) {
            id = UUID.randomUUID().toString()
            used.add(id)
        }
        return id
    }

    /**
     * Ghi dữ liệu đã kiểm tra vào máy. Các mục có trong file sẽ THAY THẾ dữ liệu hiện tại
     * (sinh nhật, ngày kỷ niệm, lịch sử, ghi chú, cài đặt).
     */
    suspend fun restore(context: Context, data: ParsedBackup) = withContext(Dispatchers.IO) {
        val prefs = AppPrefs.backupPrefs(context)
        val editor = prefs.edit()

        for ((key, value) in data.settingsPut) {
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Float -> editor.putFloat(key, value)
                is String -> editor.putString(key, value)
            }
        }
        data.settingsRemove.forEach { editor.remove(it) }

        // Ghi chú: thay toàn bộ ghi chú cũ bằng ghi chú trong file
        prefs.all.keys.filter { it.startsWith(NOTE_PREFIX) }.forEach { editor.remove(it) }
        data.notes.forEach { (k, v) -> editor.putString(NOTE_PREFIX + k, v) }
        editor.commit()

        AppPrefs.saveBirthdays(context, data.birthdays)
        AppPrefs.saveLunarCustomEvents(context, data.lunarEvents)
        data.manualEvents?.let { ManualEventHelper.replaceAll(context, it) }
        data.bills?.let { BillHelper.replaceAll(context, it) }
        data.medHabit?.let { MedHelper.restore(context, it) }
        data.badges?.let { BadgeHelper.restore(context, BadgeHelper.mergeUsageLogs(BadgeHelper.load(context), it)) }
        if (data.tuViProvided) {
            val tp = context.getSharedPreferences(TUVI_PREFS, Context.MODE_PRIVATE).edit()
            val t = data.tuVi
            if (t != null) {
                tp.putInt(TUVI_DAY, t.day)
                    .putInt(TUVI_MONTH, t.month)
                    .putInt(TUVI_YEAR, t.year)
                    .putBoolean(TUVI_MALE, t.isMale)
            } else {
                tp.clear()
            }
            tp.commit()
        }
        if (data.personalInfoProvided) {
            val pi = data.personalInfo
            if (pi != null) PersonalInfoStore.save(context, pi) else PersonalInfoStore.clear(context)
        }
        AppPrefs.saveLunarHistory(context, data.lunarHistory)
        AppPrefs.saveAgeHistory(context, data.ageHistory)
        context.getSharedPreferences(GBD_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(GBD_KEY, data.goodBadHistory.toString())
            .commit()
        data.ledger?.let { LedgerStore.restore(context, it) }
        ExtraBackup.restore(context, data.extras)
        data.tarotHistory?.let {
            context.getSharedPreferences(TAROT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(TAROT_KEY, it.toString())
                .commit()
        }

        // Đảm bảo các thao tác apply() ở trên đã được ghi xuống đĩa
        prefs.edit().commit()
    }
}


/**
 * Sao lưu thẳng vào thư mục cố định trên máy, không hiện hộp thoại chọn nơi lưu:
 *  - Dữ liệu chung  -> Download/mrwind-app/main
 *  - Nhật kí        -> Download/mrwind-app/diary
 *  - Mã mở khóa     -> Download/mrwind-app/unlock-code
 * Mỗi thư mục chỉ giữ 1 file mới nhất: sao lưu xong thành công thì bản cũ bị xóa.
 * Nếu người dùng tích chọn "Tự động sao lưu", [WeatherSyncWorker] (chạy nền mỗi giờ) sẽ gọi [runIfDue]
 * và sao lưu khi đã đủ [INTERVAL_DAYS] ngày. Dùng SharedPreferences riêng nên không lẫn vào file sao lưu.
 */
object AutoBackupHelper {
    const val INTERVAL_DAYS = 7
    private const val PREF = "auto_backup_prefs"

    enum class Kind(
        val folder: String,
        val filePrefix: String,
        val keyEnabled: String,
        val keyLast: String,
        /** Thư mục của bản cũ (trước khi gom vào mrwind-app), dọn sau khi lưu được bản mới. */
        val oldFolder: String? = null
    ) {
        MAIN("mrwind-app/main", "ThoiTietAmLich_SaoLuu_", "enabled", "last_success", "backup_weather"),
        DIARY("mrwind-app/diary", "ThoiTietAmLich_NhatKi_", "diary_enabled", "diary_last_success", "diary"),
        UNLOCK("mrwind-app/unlock-code", "ThoiTietAmLich_MaMoKhoa_", "unlock_enabled", "unlock_last_success")
    }

    private val unlockMutex = Mutex()

    /**
     * Lưu mã mở khóa khi vừa nhập mã hoặc vừa lên phiên bản mới.
     * Trả về true nếu lần gọi này có ghi file.
     */
    suspend fun saveUnlockCodeIfNeeded(context: Context): Boolean = unlockMutex.withLock {
        val code = AppLock.savedCode(context)
        if (code.isBlank()) return@withLock false
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        val stamp = "${info.versionCode}:$code"
        // noBackupFilesDir không bị Android khôi phục lại khi cài lại app
        val marker = java.io.File(context.noBackupFilesDir, "unlock_code_saved")
        if (marker.exists() && marker.readText() == stamp) return@withLock false
        val ok = runNow(context, Kind.UNLOCK)
        if (ok) marker.writeText(stamp)
        ok
    }

    private fun writeUnlockCode(context: Context, uri: android.net.Uri): Boolean {
        val json = JSONObject().put("unlockCode", AppLock.savedCode(context)).toString()
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: return false
        out.use { it.write(json.toByteArray()) }
        return true
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(context: Context, kind: Kind): Boolean = prefs(context).getBoolean(kind.keyEnabled, false)

    fun setEnabled(context: Context, kind: Kind, enabled: Boolean) {
        prefs(context).edit().putBoolean(kind.keyEnabled, enabled).apply()
    }

    /** Thời điểm (ms) của lần sao lưu thành công gần nhất vào thư mục này; 0 nếu chưa có. */
    fun lastSuccess(context: Context, kind: Kind): Long = prefs(context).getLong(kind.keyLast, 0L)

    /** Android 10+ ghi thẳng được; Android 9 trở xuống cần quyền ghi bộ nhớ (nếu chưa có thì dùng hộp thoại chọn nơi lưu). */
    fun canWriteSilently(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun isDue(context: Context, kind: Kind): Boolean {
        if (!isEnabled(context, kind)) return false
        val last = lastSuccess(context, kind)
        val now = System.currentTimeMillis()
        // last > now: người dùng chỉnh giờ máy lùi -> vẫn cho sao lưu lại
        return last == 0L || last > now || now - last >= INTERVAL_DAYS * 24L * 60 * 60 * 1000
    }

    /** Gọi từ worker nền: sao lưu từng mục đã tích chọn và đã đủ hạn. */
    suspend fun runIfDue(context: Context): Boolean {
        var any = false
        for (kind in Kind.values()) {
            if (isDue(context, kind) && runNow(context, kind)) any = true
        }
        return any
    }

    /** Sao lưu ngay vào thư mục của [kind], thay bản cũ. Trả về true nếu thành công (nếu lỗi thì bản cũ vẫn còn). */
    suspend fun runNow(context: Context, kind: Kind): Boolean = withContext(Dispatchers.IO) {
        try {
            val name = kind.filePrefix + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".json"
            val ok = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                writeViaMediaStore(context, kind, name)
            } else {
                writeLegacy(context, kind, name)
            }
            if (ok) prefs(context).edit().putLong(kind.keyLast, System.currentTimeMillis()).apply()
            ok
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun exportInto(context: Context, kind: Kind, uri: android.net.Uri): Boolean =
        when (kind) {
            Kind.MAIN -> BackupHelper.exportToUri(context, uri)
            Kind.DIARY -> DiaryStore.exportAllToUri(context, uri)
            Kind.UNLOCK -> writeUnlockCode(context, uri)
        }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.Q)
    private suspend fun writeViaMediaStore(context: Context, kind: Kind, name: String): Boolean {
        val resolver = context.contentResolver
        val collection = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relPath = android.os.Environment.DIRECTORY_DOWNLOADS + "/" + kind.folder
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json")
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, relPath)
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return false
        val ok = try {
            exportInto(context, kind, uri)
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            return false
        }
        try {
            values.clear()
            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (_: Exception) {
        }
        // Ghi xong bản mới thành công -> xóa các bản cũ (chỉ xóa được file do chính app tạo)
        try {
            val newId = android.content.ContentUris.parseId(uri)
            val oldIds = ArrayList<Long>()
            resolver.query(
                collection,
                arrayOf(android.provider.MediaStore.Downloads._ID),
                "${android.provider.MediaStore.Downloads.RELATIVE_PATH} = ? AND " +
                    "${android.provider.MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                arrayOf("$relPath/", "${kind.filePrefix}%"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (id != newId) oldIds.add(id)
                }
            }
            for (id in oldIds) {
                try {
                    resolver.delete(android.content.ContentUris.withAppendedId(collection, id), null, null)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        kind.oldFolder?.let { deleteOld(context, kind, it) }
        return true
    }

    /** Xóa bản sao lưu ở thư mục cũ (chỉ xóa được file do chính app tạo). */
    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.Q)
    private fun deleteOld(context: Context, kind: Kind, folder: String) {
        try {
            context.contentResolver.delete(
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${android.provider.MediaStore.Downloads.RELATIVE_PATH} = ? AND " +
                    "${android.provider.MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                arrayOf(android.os.Environment.DIRECTORY_DOWNLOADS + "/" + folder + "/", "${kind.filePrefix}%")
            )
        } catch (_: Exception) {
        }
    }

    /** Android 9 trở xuống: ghi thẳng vào Download/<thư mục>, cần quyền ghi bộ nhớ đã được cấp. */
    private suspend fun writeLegacy(context: Context, kind: Kind, name: String): Boolean {
        if (!canWriteSilently(context)) return false
        val dir = java.io.File(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
            kind.folder
        )
        if (!dir.exists() && !dir.mkdirs()) return false
        val file = java.io.File(dir, name)
        val ok = try {
            exportInto(context, kind, android.net.Uri.fromFile(file))
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            file.delete()
            return false
        }
        dir.listFiles { f -> f.name.startsWith(kind.filePrefix) && f.name != name }?.forEach { it.delete() }
        kind.oldFolder?.let { old ->
            java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                old
            ).listFiles { f -> f.name.startsWith(kind.filePrefix) }?.forEach { it.delete() }
        }
        return true
    }
}
