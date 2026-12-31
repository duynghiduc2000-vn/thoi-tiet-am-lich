package com.mrwind.vn

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// Sổ nợ và Danh sách đi chợ: dữ liệu nằm trong SharedPreferences "debt_shop", đi theo file sao lưu (ExtraBackup).

/** [lent] = true: người khác nợ mình; false: mình đang nợ. [due] = "yyyy-MM-dd" hoặc rỗng. */
internal data class Debt(
    val id: String,
    val name: String,
    val amount: Long,
    val paid: Long,
    val lent: Boolean,
    val due: String,
    val note: String
) {
    val remaining: Long get() = (amount - paid).coerceAtLeast(0L)
    val done: Boolean get() = remaining == 0L
}

internal data class ShopItem(val name: String, val qty: String, val done: Boolean)

internal data class ShopList(
    val id: String,
    val name: String,
    val date: String,
    val items: List<ShopItem>,
    /** Một trong các giá trị của [ShopRepeat]. */
    val repeat: String = ShopRepeat.NONE,
    val lunar: Boolean = false,
    /** Ngày / tháng gốc (âm hoặc dương theo [lunar]) để tính kỳ kế tiếp. */
    val anchorDay: Int = 0,
    val anchorMonth: Int = 0
)

/** Lặp lại ngày đi chợ. */
internal object ShopRepeat {
    const val NONE = ""
    const val DAY = "day"
    const val MONTH = "month"
    const val YEAR = "year"

    private fun calendarOf(date: String): Calendar? {
        val p = date.split('-').mapNotNull { it.toIntOrNull() }
        if (p.size != 3) return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(p[0], p[1] - 1, p[2], 12, 0)
        }
    }

    private fun key(c: Calendar) = "%04d-%02d-%02d".format(
        java.util.Locale.US, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
    )

    private fun lunarOf(c: Calendar) = LunarCalendar.convertSolarToLunar(
        c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
    )

    fun dayAfter(date: String): String = calendarOf(date)?.let { it.add(Calendar.DAY_OF_MONTH, 1); key(it) } ?: date

    /** Gán ngày và kiểu lặp mới, ghi lại ngày gốc. */
    fun apply(l: ShopList, date: String, repeat: String, lunar: Boolean): ShopList {
        val c = calendarOf(date) ?: return l.copy(date = "", repeat = NONE, lunar = false, anchorDay = 0, anchorMonth = 0)
        val useLunar = lunar && (repeat == MONTH || repeat == YEAR)
        val (day, month) = if (useLunar) {
            lunarOf(c).let { it.day to it.month }
        } else {
            c.get(Calendar.DAY_OF_MONTH) to c.get(Calendar.MONTH) + 1
        }
        return l.copy(date = date, repeat = repeat, lunar = useLunar, anchorDay = day, anchorMonth = month)
    }

    /** Ngày đầu tiên từ [from] trở đi khớp kiểu lặp của [l]; rỗng nếu không lặp. */
    fun next(l: ShopList, from: String): String {
        if (l.repeat == NONE) return ""
        if (l.repeat == DAY) return from
        val c = calendarOf(from) ?: return ""
        repeat(800) {
            val match = if (l.lunar) {
                val today = lunarOf(c)
                // Tháng âm thiếu (29 ngày) thì ngày 30 dời về ngày 29
                val dayOk = today.day == l.anchorDay || (l.anchorDay == 30 && today.day == 29 &&
                    lunarOf((c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }).day == 1)
                dayOk && (l.repeat == MONTH || (today.month == l.anchorMonth && !today.isLeap))
            } else {
                // Ngày 29-31 ở tháng ngắn hơn thì lấy ngày cuối tháng
                c.get(Calendar.DAY_OF_MONTH) == minOf(l.anchorDay, c.getActualMaximum(Calendar.DAY_OF_MONTH)) &&
                    (l.repeat == MONTH || c.get(Calendar.MONTH) + 1 == l.anchorMonth)
            }
            if (match) return key(c)
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        return ""
    }

    /** Đã qua ngày đi chợ của danh sách có lặp: chuyển sang kỳ kế tiếp và bỏ tích các món. */
    fun roll(l: ShopList, today: String): ShopList {
        if (l.repeat == NONE || l.date.isEmpty() || l.date >= today) return l
        val date = next(l, today)
        return if (date.isEmpty()) l else l.copy(date = date, items = l.items.map { it.copy(done = false) })
    }
}

internal object DebtShopStore {
    private const val PREFS = "debt_shop"
    private const val KEY_DEBTS = "debts"
    private const val KEY_LISTS = "lists"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun array(c: Context, key: String): JSONArray = try {
        JSONArray(prefs(c).getString(key, "[]") ?: "[]")
    } catch (_: Exception) {
        JSONArray()
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

    fun debts(c: Context): List<Debt> = array(c, KEY_DEBTS).objects().map {
        Debt(
            it.optString("id"), it.optString("name"), it.optLong("amount"), it.optLong("paid"),
            it.optBoolean("lent", true), it.optString("due"), it.optString("note")
        )
    }.filter { it.id.isNotEmpty() && it.amount > 0L }

    fun saveDebts(c: Context, list: List<Debt>) {
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount)
                    .put("paid", it.paid).put("lent", it.lent).put("due", it.due).put("note", it.note)
            )
        }
        prefs(c).edit().putString(KEY_DEBTS, a.toString()).apply()
    }

    fun lists(c: Context): List<ShopList> {
        val stored = storedLists(c)
        val today = LedgerStore.todayKey()
        val rolled = stored.map { ShopRepeat.roll(it, today) }
        if (rolled != stored) saveLists(c, rolled)
        return rolled
    }

    private fun storedLists(c: Context): List<ShopList> = array(c, KEY_LISTS).objects().map { o ->
        val items = (o.optJSONArray("items") ?: JSONArray()).objects()
            .map { ShopItem(it.optString("n"), it.optString("q"), it.optBoolean("d")) }
        ShopList(
            o.optString("id"), o.optString("name"), o.optString("date"), items,
            o.optString("r"), o.optBoolean("lu"), o.optInt("ad"), o.optInt("am")
        )
    }.filter { it.id.isNotEmpty() }

    fun saveLists(c: Context, list: List<ShopList>) {
        val a = JSONArray()
        list.forEach { l ->
            val items = JSONArray()
            l.items.forEach { items.put(JSONObject().put("n", it.name).put("q", it.qty).put("d", it.done)) }
            a.put(JSONObject().put("id", l.id).put("name", l.name).put("date", l.date).put("items", items)
                    .put("r", l.repeat).put("lu", l.lunar).put("ad", l.anchorDay).put("am", l.anchorMonth)
            )
        }
        prefs(c).edit().putString(KEY_LISTS, a.toString()).apply()
    }

    fun export(c: Context): JSONObject =
        JSONObject().put(KEY_DEBTS, array(c, KEY_DEBTS)).put(KEY_LISTS, array(c, KEY_LISTS))

    /** File sao lưu cũ không có mục này thì giữ nguyên dữ liệu trên máy. */
    fun restore(c: Context, data: JSONObject?) {
        if (data == null) return
        val e = prefs(c).edit()
        data.optJSONArray(KEY_DEBTS)?.let { e.putString(KEY_DEBTS, it.toString()) }
        data.optJSONArray(KEY_LISTS)?.let { e.putString(KEY_LISTS, it.toString()) }
        e.commit()
        DebtShopReminder.ensureScheduled(c)
    }

    /** Số khoản nợ chưa trả xong đã tới hạn hoặc quá hạn. */
    fun dueDebtCount(c: Context): Int =
        debts(c).count { d -> !d.done && daysUntil(d.due)?.let { it <= 0L } == true }

    /** Tổng số món chưa mua của mọi danh sách. */
    fun itemsLeft(c: Context): Int = lists(c).sumOf { l -> l.items.count { !it.done } }

    /** Các mục đã nhắc trong ngày [today], để không nhắc lặp. */
    fun notified(c: Context, today: String): Set<String> =
        prefs(c).getStringSet("notified", emptySet()).orEmpty().filter { it.startsWith("$today|") }.toSet()

    fun setNotified(c: Context, keys: Set<String>) {
        prefs(c).edit().putStringSet("notified", keys).apply()
    }

    /** Số ngày từ hôm nay đến [date]; âm = đã qua; null = không có ngày. */
    fun daysUntil(date: String): Long? {
        fun millis(s: String): Long? {
            val p = s.split('-').mapNotNull { it.toIntOrNull() }
            if (p.size != 3) return null
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.clear()
            cal.set(p[0], p[1] - 1, p[2])
            return cal.timeInMillis
        }
        val target = millis(date) ?: return null
        val today = millis(LedgerStore.todayKey()) ?: return null
        return (target - today) / 86_400_000L
    }
}

/** Nhắc lúc 08:00: trước 1 ngày, đúng ngày, và khoản nợ quá hạn thì nhắc lại mỗi 7 ngày. */
internal object DebtShopReminder {
    private const val WORK_NAME = "debt_shop_work"
    // Kênh nợ giữ mã cũ để không mất cài đặt âm báo của người dùng; đi chợ có kênh riêng
    private const val DEBT_CHANNEL_ID = "debt_shop_channel"
    private const val SHOP_CHANNEL_ID = "shop_list_channel"
    private const val DEBT_NOTIFICATION_ID = 1151
    private const val SHOP_NOTIFICATION_ID = 1152

    fun ensureScheduled(context: Context) = enqueue(context, ExistingWorkPolicy.KEEP)

    fun enqueue(context: Context, policy: ExistingWorkPolicy) {
        try {
            val now = Calendar.getInstance(AppTz.local())
            val target = Calendar.getInstance(AppTz.local()).apply {
                set(Calendar.HOUR_OF_DAY, 8)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (target.timeInMillis <= now.timeInMillis + 1_000L) target.add(Calendar.DAY_OF_MONTH, 1)
            val request = OneTimeWorkRequestBuilder<DebtShopReminderWorker>()
                .setInitialDelay(target.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        } catch (_: Exception) {
        }
    }

    /** Nhắc bù: mục đến hạn được thêm (hoặc app được mở) sau 08:00 thì báo ngay, không đợi tới hôm sau. */
    fun catchUp(context: Context) {
        if (Calendar.getInstance(AppTz.local()).get(Calendar.HOUR_OF_DAY) >= 8) notifyDue(context)
    }

    fun notifyDue(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val today = LedgerStore.todayKey()
        val debtKeys = mutableSetOf<String>()
        val debtLines = mutableListOf<String>()
        val shopKeys = mutableSetOf<String>()
        val shopLines = mutableListOf<String>()
        DebtShopStore.debts(context).filter { !it.done }.forEach { d ->
            val days = DebtShopStore.daysUntil(d.due) ?: return@forEach
            val whenText = when {
                days == 1L -> "đến hạn ngày mai"
                days == 0L -> "đến hạn hôm nay"
                days < 0L && (-days) % 7L == 1L -> "quá hạn ${-days} ngày"
                else -> return@forEach
            }
            val who = if (d.lent) "${d.name} nợ bạn" else "Bạn nợ ${d.name}"
            debtKeys.add("$today|${d.id}|${d.due}")
            debtLines.add("$who ${LedgerStore.formatMoney(d.remaining)}: $whenText")
        }
        DebtShopStore.lists(context).forEach { l ->
            val days = DebtShopStore.daysUntil(l.date) ?: return@forEach
            val left = l.items.count { !it.done }
            if (left > 0 && (days == 0L || days == 1L)) {
                shopKeys.add("$today|${l.id}|${l.date}")
                shopLines.add("Đi chợ \"${l.name}\" ${if (days == 0L) "hôm nay" else "ngày mai"}: còn $left món")
            }
        }
        val sent = DebtShopStore.notified(context, today)
        var done = sent
        // Mỗi loại chỉ báo lại khi có mục mới so với lần nhắc trước trong ngày
        if (debtLines.isNotEmpty() && !sent.containsAll(debtKeys) &&
            post(context, DEBT_CHANNEL_ID, "Nhắc nợ", DEBT_NOTIFICATION_ID, debtLines)
        ) done = done + debtKeys
        if (shopLines.isNotEmpty() && !sent.containsAll(shopKeys) &&
            post(context, SHOP_CHANNEL_ID, "Nhắc đi chợ", SHOP_NOTIFICATION_ID, shopLines)
        ) done = done + shopKeys
        if (done != sent) DebtShopStore.setNotified(context, done)
    }

    private fun post(context: Context, channelId: String, title: String, id: Int, lines: List<String>): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(channelId, title, NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, 2051,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("${if (id == SHOP_NOTIFICATION_ID) "🛒" else "🔔"} $title")
            .setContentText(lines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class DebtShopReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        try {
            DebtShopReminder.notifyDue(applicationContext)
            LockCalendar.refreshForHealth(applicationContext)
        } catch (_: Exception) {
        }
        DebtShopReminder.enqueue(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
