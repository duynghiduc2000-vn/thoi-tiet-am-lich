package com.mrwind.vn

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// =====================================================================================
//  SỔ THU CHI - DỮ LIỆU
//  - Mỗi tháng một file JSON: filesDir/ledger/yyyy-MM.json (ghi qua file tạm rồi đổi tên,
//    mất điện giữa chừng cũng không hỏng file cũ).
//  - Số tiền lưu bằng Long (đồng), không dùng Double để tránh sai số.
//  - Cài đặt (đã xem hướng dẫn chưa, ngày nhận lương, ngân sách, đóng sổ) lưu ở
//    SharedPreferences riêng "ledger_prefs".
// =====================================================================================

internal data class LedgerEntry(
    val id: String,
    /** yyyy-MM-dd */
    val date: String,
    /** Số đồng, luôn > 0. Thu hay chi do [isIncome] quyết định. */
    val amount: Long,
    val isIncome: Boolean,
    val category: String,
    val note: String,
    val createdAt: Long
)

internal data class LedgerCategory(val id: String, val label: String)

/** Dữ liệu sổ thu chi đã kiểm tra hợp lệ trong file sao lưu. */
internal data class LedgerBackup(
    val entries: List<LedgerEntry>,
    val budget: Long,
    val payday: Int,
    val closed: Boolean
)

internal object LedgerCategories {
    val EXPENSE = listOf(
        LedgerCategory("food", "Ăn uống"),
        LedgerCategory("move", "Đi lại"),
        LedgerCategory("shop", "Mua sắm"),
        LedgerCategory("bill", "Hóa đơn"),
        LedgerCategory("home", "Nhà cửa"),
        LedgerCategory("health", "Sức khỏe"),
        LedgerCategory("fun", "Giải trí"),
        LedgerCategory("lixi", "Lì xì / quà"),
        LedgerCategory("other", "Khác")
    )

    val INCOME = listOf(
        LedgerCategory("salary", "Lương"),
        LedgerCategory("bonus", "Thưởng"),
        LedgerCategory("lixi", "Lì xì"),
        LedgerCategory("side", "Thu nhập thêm"),
        LedgerCategory("other", "Khác")
    )

    fun list(isIncome: Boolean): List<LedgerCategory> = if (isIncome) INCOME else EXPENSE

    fun label(id: String, isIncome: Boolean): String =
        list(isIncome).firstOrNull { it.id == id }?.label ?: "Khác"

    fun normalize(id: String, isIncome: Boolean): String =
        if (list(isIncome).any { it.id == id }) id else "other"
}

internal object LedgerStore {
    const val MAX_NOTE_LEN = 60
    const val MAX_AMOUNT = 100_000_000_000L

    /** Giới hạn số giao dịch mỗi tháng (đủ rộng cho dùng bình thường). */
    private const val MAX_PER_MONTH = 3000

    /** Số giao dịch mới nhất được đưa vào file sao lưu (giữ file sao lưu dưới giới hạn dung lượng). */
    private const val MAX_EXPORT = 6000

    private const val DIR = "ledger"
    private const val PREFS = "ledger_prefs"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_CLOSED = "closed"
    private const val KEY_PAYDAY = "payday"
    private const val KEY_BUDGET = "budget"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_BIO = "bio_on"
    private const val TZ_ID = "Asia/Ho_Chi_Minh"

    private val MONTH_RE = Regex("""\d{4}-(0[1-9]|1[0-2])""")
    private val DATE_RE = Regex("""\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])""")

    /** Khóa dùng chung cho mọi thao tác đọc/ghi file. */
    private val lock = Any()

    // ---------------------------------------------------------------- ngày tháng

    private fun calendarVn(): Calendar = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID))

    fun todayKey(): String {
        val c = calendarVn()
        return String.format(
            Locale.US, "%04d-%02d-%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMonthKey(): String = todayKey().take(7)

    fun shiftMonth(ym: String, delta: Int): String {
        val y = ym.substring(0, 4).toInt()
        val m = ym.substring(5, 7).toInt()
        val idx = y * 12 + (m - 1) + delta
        return String.format(Locale.US, "%04d-%02d", idx / 12, idx % 12 + 1)
    }

    fun monthLabel(ym: String): String = "Tháng ${ym.substring(5, 7)}/${ym.substring(0, 4)}"

    fun daysInMonth(ym: String): Int {
        val c = Calendar.getInstance()
        c.clear()
        c.set(ym.substring(0, 4).toInt(), ym.substring(5, 7).toInt() - 1, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** "dd/MM/yyyy" từ "yyyy-MM-dd". */
    fun displayDate(date: String): String =
        if (DATE_RE.matches(date)) "${date.substring(8, 10)}/${date.substring(5, 7)}/${date.substring(0, 4)}" else date

    /** "Hôm nay" / "Hôm qua" / "dd/MM". */
    fun dayHeader(date: String): String {
        val today = todayKey()
        if (date == today) return "Hôm nay · ${date.substring(8, 10)}/${date.substring(5, 7)}"
        val c = calendarVn()
        c.add(Calendar.DAY_OF_MONTH, -1)
        val yesterday = String.format(
            Locale.US, "%04d-%02d-%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )
        val short = "${date.substring(8, 10)}/${date.substring(5, 7)}"
        return if (date == yesterday) "Hôm qua · $short" else short
    }

    // ---------------------------------------------------------------- định dạng tiền

    /** 1234567 -> "1.234.567" */
    fun formatVnd(amount: Long): String {
        val s = Math.abs(amount).toString().reversed().chunked(3).joinToString(".").reversed()
        return if (amount < 0) "-$s" else s
    }

    /** 1234567 -> "1.234.567đ" (cùng kiểu với số tiền lì xì). */
    fun formatMoney(amount: Long): String = formatVnd(amount) + "đ"

    // ---------------------------------------------------------------- file theo tháng

    private fun dir(context: Context): File = File(context.filesDir, DIR).also { it.mkdirs() }

    private fun monthFile(context: Context, ym: String): File = File(dir(context), "$ym.json")

    private fun entryToJson(e: LedgerEntry): JSONObject = JSONObject()
        .put("i", e.id)
        .put("d", e.date)
        .put("a", e.amount)
        .put("t", if (e.isIncome) 1 else 0)
        .put("c", e.category)
        .put("n", e.note)
        .put("u", e.createdAt)

    private fun entryFromJson(o: JSONObject?): LedgerEntry? {
        if (o == null) return null
        val date = o.optString("d")
        if (!DATE_RE.matches(date)) return null
        val amount = o.optLong("a", 0L)
        if (amount !in 1..MAX_AMOUNT) return null
        val income = o.optInt("t", 0) == 1
        val id = o.optString("i").take(64).ifBlank { UUID.randomUUID().toString() }
        return LedgerEntry(
            id = id,
            date = date,
            amount = amount,
            isIncome = income,
            category = LedgerCategories.normalize(o.optString("c"), income),
            note = o.optString("n").trim().take(MAX_NOTE_LEN),
            createdAt = o.optLong("u", 0L)
        )
    }

    private fun parseEntries(arr: JSONArray?, limit: Int): List<LedgerEntry> {
        if (arr == null) return emptyList()
        val out = ArrayList<LedgerEntry>()
        for (i in 0 until arr.length()) {
            if (out.size >= limit) break
            entryFromJson(arr.optJSONObject(i))?.let { out.add(it) }
        }
        return out
    }

    /** Đọc 1 tháng. File hỏng thì đổi tên thành .bad (không ghi đè mất) và coi như tháng trống. */
    private fun readMonthLocked(context: Context, ym: String): MutableList<LedgerEntry> {
        val f = monthFile(context, ym)
        if (!f.exists()) return mutableListOf()
        return try {
            val arr = JSONObject(f.readText(Charsets.UTF_8)).getJSONArray("e")
            parseEntries(arr, MAX_PER_MONTH).toMutableList()
        } catch (_: Exception) {
            try {
                f.renameTo(File(dir(context), "$ym.json.bad"))
            } catch (_: Exception) {
            }
            mutableListOf()
        }
    }

    private fun writeMonthLocked(context: Context, ym: String, list: List<LedgerEntry>) {
        val f = monthFile(context, ym)
        if (list.isEmpty()) {
            f.delete()
            return
        }
        val arr = JSONArray()
        list.forEach { arr.put(entryToJson(it)) }
        val text = JSONObject().put("v", 1).put("e", arr).toString()
        val tmp = File(dir(context), "$ym.json.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(f)) {
            f.delete()
            if (!tmp.renameTo(f)) throw IOException("Không ghi được sổ thu chi")
        }
    }

    private fun monthFilesLocked(context: Context): List<File> =
        dir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") && MONTH_RE.matches(it.name.removeSuffix(".json")) }
            ?: emptyList()

    // ---------------------------------------------------------------- thao tác dữ liệu

    /** Giao dịch của một tháng, mới nhất ở trên. */
    suspend fun loadMonth(context: Context, ym: String): List<LedgerEntry> = withContext(Dispatchers.IO) {
        val list = synchronized(lock) { readMonthLocked(context, ym) }
        list.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.createdAt })
    }

    /**
     * Thêm mới hoặc cập nhật (cùng id). Khi sửa mà đổi sang tháng khác, truyền [previousDate]
     * để xóa bản ghi ở tháng cũ. Trả về false nếu dữ liệu không hợp lệ hoặc ghi lỗi.
     */
    suspend fun upsert(context: Context, entry: LedgerEntry, previousDate: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            if (!DATE_RE.matches(entry.date) || entry.amount !in 1..MAX_AMOUNT) return@withContext false
            val clean = entry.copy(
                category = LedgerCategories.normalize(entry.category, entry.isIncome),
                note = entry.note.trim().take(MAX_NOTE_LEN)
            )
            try {
                synchronized(lock) {
                    val ym = clean.date.take(7)
                    val list = readMonthLocked(context, ym)
                    val idx = list.indexOfFirst { it.id == clean.id }
                    if (idx >= 0) {
                        list[idx] = clean
                    } else {
                        if (list.size >= MAX_PER_MONTH) return@withContext false
                        list.add(clean)
                    }
                    writeMonthLocked(context, ym, list)

                    if (previousDate != null && DATE_RE.matches(previousDate) && previousDate.take(7) != ym) {
                        val oldYm = previousDate.take(7)
                        val oldList = readMonthLocked(context, oldYm)
                        if (oldList.removeAll { it.id == clean.id }) writeMonthLocked(context, oldYm, oldList)
                    }
                }
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun delete(context: Context, entry: LedgerEntry): Boolean = withContext(Dispatchers.IO) {
        try {
            synchronized(lock) {
                val ym = entry.date.take(7)
                if (!MONTH_RE.matches(ym)) return@withContext false
                val list = readMonthLocked(context, ym)
                if (list.removeAll { it.id == entry.id }) writeMonthLocked(context, ym, list)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Ghi nhanh một khoản vào hôm nay (dùng cho lắc lì xì). */
    suspend fun addQuick(
        context: Context,
        amount: Long,
        isIncome: Boolean,
        category: String,
        note: String
    ): Boolean = upsert(
        context,
        LedgerEntry(
            id = UUID.randomUUID().toString(),
            date = todayKey(),
            amount = amount,
            isIncome = isIncome,
            category = category,
            note = note,
            createdAt = System.currentTimeMillis()
        )
    )

    // ---------------------------------------------------------------- cài đặt

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Đã xem hướng dẫn + trả lời câu hỏi ngày lương lần đầu chưa. */
    fun isOnboarded(context: Context): Boolean = prefs(context).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(context: Context) {
        prefs(context).edit().putBoolean(KEY_ONBOARDED, true).apply()
    }

    fun isClosed(context: Context): Boolean = prefs(context).getBoolean(KEY_CLOSED, false)

    /** Đóng sổ: ngừng nhắc lương, dữ liệu giữ nguyên. Mở lại thì nhắc lương hoạt động trở lại. */
    fun setClosed(context: Context, closed: Boolean) {
        prefs(context).edit().putBoolean(KEY_CLOSED, closed).apply()
        LedgerPayday.refresh(context)
    }

    /** Ngày nhận lương hằng tháng (1..31); 0 = chưa đặt / không nhắc. */
    fun payday(context: Context): Int = prefs(context).getInt(KEY_PAYDAY, 0).coerceIn(0, 31)

    fun setPayday(context: Context, day: Int) {
        prefs(context).edit().putInt(KEY_PAYDAY, day.coerceIn(0, 31)).apply()
        LedgerPayday.refresh(context)
    }

    /** Ngân sách chi mỗi tháng (đồng); 0 = chưa đặt. */
    fun budget(context: Context): Long = prefs(context).getLong(KEY_BUDGET, 0L).coerceIn(0L, MAX_AMOUNT)

    fun setBudget(context: Context, value: Long) {
        prefs(context).edit().putLong(KEY_BUDGET, value.coerceIn(0L, MAX_AMOUNT)).apply()
    }

    // ---------------------------------------------------------------- khóa sổ (PIN 4 số + vân tay)
    // Mã PIN chỉ lưu dạng băm có muối trên máy này, KHÔNG đưa vào file sao lưu.

    private var pinFailCount = 0
    private var pinLockUntil = 0L

    private fun hashPin(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun hasPin(context: Context): Boolean = prefs(context).contains(KEY_PIN_HASH)

    fun setPin(context: Context, pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = saltBytes.joinToString("") { "%02x".format(it) }
        prefs(context).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hashPin(salt, pin))
            .apply()
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_PIN_SALT).remove(KEY_PIN_HASH).remove(KEY_BIO).apply()
    }

    private fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val salt = p.getString(KEY_PIN_SALT, null) ?: return false
        val saved = p.getString(KEY_PIN_HASH, null) ?: return false
        return MessageDigest.isEqual(
            hashPin(salt, pin).toByteArray(Charsets.UTF_8),
            saved.toByteArray(Charsets.UTF_8)
        )
    }

    /** Kiểm tra PIN, sai 5 lần thì chờ 30 giây. Trả về thông báo lỗi, hoặc null nếu đúng. */
    fun verifyPinWithLimit(context: Context, pin: String): String? {
        val now = SystemClock.elapsedRealtime()
        if (now < pinLockUntil) return "Thử lại sau ${(pinLockUntil - now + 999) / 1000} giây"
        if (verifyPin(context, pin)) {
            pinFailCount = 0
            return null
        }
        pinFailCount++
        if (pinFailCount >= 5) {
            pinFailCount = 0
            pinLockUntil = now + 30_000L
            return "Sai mã PIN 5 lần, thử lại sau 30 giây"
        }
        return "Mã PIN không đúng"
    }

    fun isBioOn(context: Context): Boolean = prefs(context).getBoolean(KEY_BIO, false)

    fun setBioOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIO, on).apply()
    }

    /** Quên PIN: xóa toàn bộ giao dịch, ngân sách và mã PIN (có thể khôi phục từ file sao lưu). */
    fun wipe(context: Context) {
        synchronized(lock) { monthFilesLocked(context).forEach { it.delete() } }
        clearPin(context)
        setBudget(context, 0L)
    }

    /** Tổng chi của từng tháng trong [months] (yyyy-MM), theo đúng thứ tự. */
    suspend fun monthExpenseTotals(context: Context, months: List<String>): List<Long> =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                months.map { ym -> readMonthLocked(context, ym).filter { !it.isIncome }.sumOf { it.amount } }
            }
        }

    // ---------------------------------------------------------------- sao lưu / khôi phục

    /** Đưa sổ thu chi vào file sao lưu (tối đa [MAX_EXPORT] giao dịch mới nhất). */
    fun exportBackup(context: Context): JSONObject {
        val all = ArrayList<LedgerEntry>()
        synchronized(lock) {
            val files = monthFilesLocked(context).sortedByDescending { it.name }
            for (f in files) {
                val list = readMonthLocked(context, f.name.removeSuffix(".json"))
                all.addAll(list.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.createdAt }))
                if (all.size >= MAX_EXPORT) break
            }
        }
        val arr = JSONArray()
        all.take(MAX_EXPORT).forEach { arr.put(entryToJson(it)) }
        return JSONObject()
            .put("entries", arr)
            .put("budget", budget(context))
            .put("payday", payday(context))
            .put("closed", isClosed(context))
    }

    /** null = file sao lưu cũ không có mục này -> giữ nguyên sổ hiện có trên máy. */
    fun parseBackup(obj: JSONObject?): LedgerBackup? {
        if (obj == null) return null
        return LedgerBackup(
            entries = parseEntries(obj.optJSONArray("entries"), MAX_EXPORT),
            budget = obj.optLong("budget", 0L).coerceIn(0L, MAX_AMOUNT),
            payday = obj.optInt("payday", 0).coerceIn(0, 31),
            closed = obj.optBoolean("closed", false)
        )
    }

    /** Thay toàn bộ sổ thu chi trên máy bằng dữ liệu trong file sao lưu. */
    fun restore(context: Context, data: LedgerBackup) {
        synchronized(lock) {
            monthFilesLocked(context).forEach { it.delete() }
            data.entries.groupBy { it.date.take(7) }.forEach { (ym, list) ->
                writeMonthLocked(context, ym, list.take(MAX_PER_MONTH))
            }
        }
        val editor = prefs(context).edit()
            .putLong(KEY_BUDGET, data.budget)
            .putInt(KEY_PAYDAY, data.payday)
            .putBoolean(KEY_CLOSED, data.closed)
        if (data.payday > 0 || data.entries.isNotEmpty()) editor.putBoolean(KEY_ONBOARDED, true)
        editor.apply()
        LedgerPayday.refresh(context)
    }
}
