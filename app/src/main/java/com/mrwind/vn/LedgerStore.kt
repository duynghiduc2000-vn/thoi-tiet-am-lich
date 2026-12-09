package com.mrwind.vn

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/** Một ngân sách theo mục đích: hạn mức mỗi tháng + các danh mục chi được tính vào. */
internal data class LedgerBudget(
    val id: String,
    val name: String,
    val limit: Long,
    val categories: Set<String>
)

/** Cảnh báo sau khi ghi một khoản chi: [over] = đã vượt hạn mức, ngược lại = vừa chạm 80%. */
internal data class LedgerBudgetAlert(
    val name: String,
    val limit: Long,
    val spent: Long,
    val over: Boolean
)

/** Tổng chi của một ngân sách trong danh sách giao dịch của một tháng. */
internal fun ledgerBudgetSpent(budget: LedgerBudget, monthEntries: List<LedgerEntry>): Long =
    monthEntries.filter { !it.isIncome && it.category in budget.categories }.sumOf { it.amount }

/**
 * Kiểm tra khoản chi [entry] vừa lưu (đã nằm trong [monthEntries]) có làm ngân sách của danh mục đó
 * vượt hạn mức, hoặc vừa chạm 80%, hay không. [previous] là bản cũ khi sửa (null khi thêm mới).
 * Chỉ báo đúng lúc vượt qua ngưỡng, các khoản chi sau đó không báo lại.
 */
internal fun ledgerBudgetAlert(
    budgets: List<LedgerBudget>,
    monthEntries: List<LedgerEntry>,
    entry: LedgerEntry,
    previous: LedgerEntry?
): LedgerBudgetAlert? {
    if (entry.isIncome) return null
    val b = budgets.firstOrNull { entry.category in it.categories } ?: return null
    if (b.limit <= 0L) return null
    val after = ledgerBudgetSpent(b, monthEntries)
    val prevPart = previous
        ?.takeIf { !it.isIncome && it.category in b.categories && it.date.take(7) == entry.date.take(7) }
        ?.amount ?: 0L
    val before = after - entry.amount + prevPart
    return when {
        before <= b.limit && after > b.limit -> LedgerBudgetAlert(b.name, b.limit, after, true)
        before * 100 < b.limit * 80 && after * 100 >= b.limit * 80 && after <= b.limit ->
            LedgerBudgetAlert(b.name, b.limit, after, false)
        else -> null
    }
}

/** Dữ liệu sổ thu chi đã kiểm tra hợp lệ trong file sao lưu. */
internal data class LedgerBackup(
    val entries: List<LedgerEntry>,
    val budgets: List<LedgerBudget>,
    val payday: Int,
    val closed: Boolean,
    /** null = file sao lưu cũ không có mục này -> giữ nguyên danh mục hiện có trên máy. */
    val customCats: List<String>? = null,
    val hiddenCats: Set<String>? = null
)

internal object LedgerCategories {
    /** Danh mục chi mặc định (trừ "Khác"). Người dùng có thể xóa; "Khác" thì không. */
    private val BASE_EXPENSE = listOf(
        LedgerCategory("food", "Ăn uống"),
        LedgerCategory("move", "Đi lại"),
        LedgerCategory("shop", "Mua sắm"),
        LedgerCategory("bill", "Hóa đơn"),
        LedgerCategory("home", "Nhà cửa"),
        LedgerCategory("health", "Sức khỏe"),
        LedgerCategory("fun", "Giải trí"),
        LedgerCategory("lixi", "Lì xì / quà")
    )
    private val OTHER = LedgerCategory("other", "Khác")

    /** Tổng số chip danh mục chi tối đa (đã tính cả chip "Khác"). */
    const val MAX_EXPENSE_CHIPS = 21
    const val MAX_CUSTOM_LEN = 10
    private const val CUSTOM_PREFIX = "u_"

    /** Tên các danh mục chi người dùng tự thêm (id = "u_" + tên). Là state để giao diện tự cập nhật. */
    internal var custom by mutableStateOf<List<String>>(emptyList())

    /** Id các danh mục mặc định mà người dùng đã xóa. */
    internal var hidden by mutableStateOf<Set<String>>(emptySet())

    @Volatile
    internal var loaded = false

    /** Danh mục chi đang hiển thị để chọn: mặc định còn lại + tự thêm + "Khác" (luôn ở cuối). */
    val EXPENSE: List<LedgerCategory>
        get() = BASE_EXPENSE.filter { it.id !in hidden } +
            custom.map { LedgerCategory(CUSTOM_PREFIX + it, it) } + OTHER

    val INCOME = listOf(
        LedgerCategory("salary", "Lương"),
        LedgerCategory("bonus", "Thưởng"),
        LedgerCategory("lixi", "Lì xì"),
        LedgerCategory("side", "Thu nhập thêm"),
        LedgerCategory("other", "Khác")
    )

    fun list(isIncome: Boolean): List<LedgerCategory> = if (isIncome) INCOME else EXPENSE

    fun isCustomId(id: String): Boolean =
        id.startsWith(CUSTOM_PREFIX) && id.length in (CUSTOM_PREFIX.length + 1)..(CUSTOM_PREFIX.length + MAX_CUSTOM_LEN)

    fun isBaseExpense(id: String): Boolean = BASE_EXPENSE.any { it.id == id }

    fun baseLabels(): List<LedgerCategory> = BASE_EXPENSE

    fun customId(label: String): String = CUSTOM_PREFIX + label

    /** Id hợp lệ (kể cả danh mục đã bị xóa khỏi danh sách chọn: giao dịch cũ vẫn giữ nhãn cũ). */
    fun isKnown(id: String, isIncome: Boolean): Boolean =
        list(isIncome).any { it.id == id } || (!isIncome && (isBaseExpense(id) || isCustomId(id)))

    fun label(id: String, isIncome: Boolean): String {
        list(isIncome).firstOrNull { it.id == id }?.let { return it.label }
        if (!isIncome) {
            BASE_EXPENSE.firstOrNull { it.id == id }?.let { return it.label }
            if (isCustomId(id)) return id.removePrefix(CUSTOM_PREFIX)
        }
        return "Khác"
    }

    fun normalize(id: String, isIncome: Boolean): String =
        if (isKnown(id, isIncome)) id else "other"
}

internal object LedgerStore {
    const val MAX_NOTE_LEN = 60
    const val MAX_BUDGETS = 20
    const val MAX_BUDGET_NAME = 30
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
    private const val KEY_BUDGET = "budget" // bản cũ: một ngân sách chung, tự chuyển thành ngân sách "Chung"
    private const val KEY_BUDGETS = "budgets"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_BIO = "bio_on"
    private const val KEY_CUSTOM_CATS = "custom_cats"
    private const val KEY_HIDDEN_CATS = "hidden_cats"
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

    private fun dir(context: Context): File {
        prefs(context) // nạp danh mục chi tự thêm trước khi đọc giao dịch
        return File(context.filesDir, DIR).also { it.mkdirs() }
    }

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

    private fun prefs(context: Context): SharedPreferences {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!LedgerCategories.loaded) {
            synchronized(lock) {
                if (!LedgerCategories.loaded) {
                    LedgerCategories.custom = parseCustomCats(readJsonArray(p.getString(KEY_CUSTOM_CATS, null)))
                    LedgerCategories.hidden = parseHiddenCats(readJsonArray(p.getString(KEY_HIDDEN_CATS, null)))
                    LedgerCategories.loaded = true
                }
            }
        }
        return p
    }

    // ---------------------------------------------------------------- danh mục chi tự thêm / xóa

    private fun readJsonArray(raw: String?): JSONArray? =
        try {
            if (raw == null) null else JSONArray(raw)
        } catch (_: Exception) {
            null
        }

    private fun cleanCatLabel(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(LedgerCategories.MAX_CUSTOM_LEN).trim()

    /** Danh sách tên hợp lệ: không rỗng, không trùng nhau / trùng danh mục mặc định / "Khác". */
    private fun parseCustomCats(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val reserved = LedgerCategories.baseLabels().map { it.label.lowercase() }.toMutableSet()
        reserved.add("khác")
        val out = ArrayList<String>()
        val maxCustom = LedgerCategories.MAX_EXPENSE_CHIPS - 1
        for (i in 0 until arr.length()) {
            if (out.size >= maxCustom) break
            val label = cleanCatLabel(arr.optString(i))
            if (label.isEmpty()) continue
            if (reserved.add(label.lowercase())) out.add(label)
        }
        return out
    }

    private fun parseHiddenCats(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val id = arr.optString(i)
            if (LedgerCategories.isBaseExpense(id)) out.add(id)
        }
        return out
    }

    private fun saveCategories(context: Context) {
        prefs(context).edit()
            .putString(KEY_CUSTOM_CATS, JSONArray(LedgerCategories.custom).toString())
            .putString(KEY_HIDDEN_CATS, JSONArray(LedgerCategories.hidden.toList()).toString())
            .apply()
    }

    /**
     * Thêm một danh mục chi mới (chip nằm trước "Khác"). Trả về null nếu thành công,
     * ngược lại là thông báo lỗi để hiện cho người dùng.
     */
    fun addExpenseCategory(context: Context, raw: String): String? {
        prefs(context)
        val label = cleanCatLabel(raw)
        if (label.isEmpty()) return "Nhập tên danh mục"
        if (label.equals("Khác", ignoreCase = true)) return "Danh mục này đã có"
        // Gõ lại tên một danh mục mặc định đã xóa thì khôi phục lại danh mục đó.
        val restored = LedgerCategories.baseLabels()
            .firstOrNull { it.id in LedgerCategories.hidden && it.label.equals(label, ignoreCase = true) }
        val visible = LedgerCategories.EXPENSE
        if (visible.size >= LedgerCategories.MAX_EXPENSE_CHIPS) {
            return "Đã đủ ${LedgerCategories.MAX_EXPENSE_CHIPS} danh mục, hãy xóa bớt"
        }
        if (restored != null) {
            LedgerCategories.hidden = LedgerCategories.hidden - restored.id
            saveCategories(context)
            return null
        }
        if (visible.any { it.label.equals(label, ignoreCase = true) }) return "Danh mục này đã có"
        LedgerCategories.custom = LedgerCategories.custom + label
        saveCategories(context)
        return null
    }

    /**
     * Xóa một danh mục chi ("Khác" không xóa được). Giao dịch cũ vẫn giữ nguyên nhãn cũ;
     * danh mục được rút khỏi mọi ngân sách.
     */
    fun removeExpenseCategory(context: Context, id: String) {
        prefs(context)
        if (id == "other") return
        if (LedgerCategories.isCustomId(id)) {
            val label = id.removePrefix("u_")
            LedgerCategories.custom = LedgerCategories.custom.filter { it != label }
        } else if (LedgerCategories.isBaseExpense(id)) {
            LedgerCategories.hidden = LedgerCategories.hidden + id
        } else {
            return
        }
        saveCategories(context)
        val list = budgets(context)
        if (list.any { id in it.categories }) {
            saveBudgets(context, list.map { it.copy(categories = it.categories - id) })
        }
    }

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

    // ---------------------------------------------------------------- ngân sách theo mục đích

    private fun budgetToJson(b: LedgerBudget): JSONObject = JSONObject()
        .put("i", b.id)
        .put("n", b.name)
        .put("l", b.limit)
        .put("c", JSONArray(b.categories.toList()))

    private fun budgetsToJson(list: List<LedgerBudget>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(budgetToJson(it)) }
        return arr
    }

    /** Đọc danh sách ngân sách; mỗi danh mục chỉ thuộc một ngân sách (cái đứng trước được giữ). */
    private fun parseBudgets(arr: JSONArray?): List<LedgerBudget> {
        if (arr == null) return emptyList()
        val used = HashSet<String>()
        val out = ArrayList<LedgerBudget>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_BUDGETS) break
            val o = arr.optJSONObject(i) ?: continue
            val limit = o.optLong("l", 0L)
            val name = o.optString("n").trim().take(MAX_BUDGET_NAME)
            if (limit !in 1..MAX_AMOUNT || name.isEmpty()) continue
            val cats = LinkedHashSet<String>()
            val ca = o.optJSONArray("c")
            if (ca != null) {
                for (k in 0 until ca.length()) {
                    val c = ca.optString(k)
                    if (LedgerCategories.isKnown(c, false) && used.add(c)) cats.add(c)
                }
            }
            val id = o.optString("i").take(64).ifBlank { UUID.randomUUID().toString() }
            out.add(LedgerBudget(id, name, limit, cats))
        }
        return out
    }

    private fun legacyBudget(limit: Long): List<LedgerBudget> =
        if (limit > 0L) {
            listOf(
                LedgerBudget(
                    UUID.randomUUID().toString(), "Chung", limit.coerceIn(1L, MAX_AMOUNT),
                    LedgerCategories.EXPENSE.map { it.id }.toSet()
                )
            )
        } else emptyList()

    private fun saveBudgets(context: Context, list: List<LedgerBudget>) {
        prefs(context).edit()
            .putString(KEY_BUDGETS, budgetsToJson(list).toString())
            .remove(KEY_BUDGET)
            .apply()
    }

    fun budgets(context: Context): List<LedgerBudget> {
        val p = prefs(context)
        val raw = p.getString(KEY_BUDGETS, null)
        if (raw != null) {
            return try {
                parseBudgets(JSONArray(raw))
            } catch (_: Exception) {
                emptyList()
            }
        }
        // Người dùng bản cũ: chuyển ngân sách đơn thành ngân sách "Chung" (tính mọi khoản chi).
        val migrated = legacyBudget(p.getLong(KEY_BUDGET, 0L))
        if (migrated.isNotEmpty()) saveBudgets(context, migrated)
        return migrated
    }

    /** Thêm hoặc sửa một ngân sách. Danh mục của nó được rút khỏi ngân sách khác để không tính đôi. */
    fun upsertBudget(context: Context, budget: LedgerBudget): Boolean {
        val name = budget.name.trim().take(MAX_BUDGET_NAME)
        if (name.isEmpty() || budget.limit !in 1..MAX_AMOUNT) return false
        val clean = budget.copy(name = name)
        val list = budgets(context)
        if (list.none { it.id == clean.id } && list.size >= MAX_BUDGETS) return false
        val result = list
            .map { if (it.id == clean.id) it else it.copy(categories = it.categories - clean.categories) }
            .toMutableList()
        val idx = result.indexOfFirst { it.id == clean.id }
        if (idx >= 0) result[idx] = clean else result.add(clean)
        saveBudgets(context, result)
        return true
    }

    fun deleteBudget(context: Context, id: String) {
        saveBudgets(context, budgets(context).filter { it.id != id })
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
        saveBudgets(context, emptyList())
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
            .put("budgets", budgetsToJson(budgets(context)))
            .put("payday", payday(context))
            .put("closed", isClosed(context))
            .put("cc", JSONArray(LedgerCategories.custom))
            .put("hc", JSONArray(LedgerCategories.hidden.toList()))
    }

    /** null = file sao lưu cũ không có mục này -> giữ nguyên sổ hiện có trên máy. */
    fun parseBackup(obj: JSONObject?): LedgerBackup? {
        if (obj == null) return null
        return LedgerBackup(
            entries = parseEntries(obj.optJSONArray("entries"), MAX_EXPORT),
            budgets = if (obj.has("budgets")) {
                parseBudgets(obj.optJSONArray("budgets"))
            } else {
                legacyBudget(obj.optLong("budget", 0L).coerceIn(0L, MAX_AMOUNT))
            },
            payday = obj.optInt("payday", 0).coerceIn(0, 31),
            closed = obj.optBoolean("closed", false),
            customCats = if (obj.has("cc")) parseCustomCats(obj.optJSONArray("cc")) else null,
            hiddenCats = if (obj.has("hc")) parseHiddenCats(obj.optJSONArray("hc")) else null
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
            .putString(KEY_BUDGETS, budgetsToJson(data.budgets).toString())
            .remove(KEY_BUDGET)
            .putInt(KEY_PAYDAY, data.payday)
            .putBoolean(KEY_CLOSED, data.closed)
        if (data.payday > 0 || data.entries.isNotEmpty()) editor.putBoolean(KEY_ONBOARDED, true)
        editor.apply()
        if (data.customCats != null || data.hiddenCats != null) {
            prefs(context)
            data.customCats?.let { LedgerCategories.custom = it }
            data.hiddenCats?.let { LedgerCategories.hidden = it }
            saveCategories(context)
        }
        LedgerPayday.refresh(context)
    }
}
