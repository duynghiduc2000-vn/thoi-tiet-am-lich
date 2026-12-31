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

internal data class ShopList(val id: String, val name: String, val date: String, val items: List<ShopItem>)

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

    fun lists(c: Context): List<ShopList> = array(c, KEY_LISTS).objects().map { o ->
        val items = (o.optJSONArray("items") ?: JSONArray()).objects()
            .map { ShopItem(it.optString("n"), it.optString("q"), it.optBoolean("d")) }
        ShopList(o.optString("id"), o.optString("name"), o.optString("date"), items)
    }.filter { it.id.isNotEmpty() }

    fun saveLists(c: Context, list: List<ShopList>) {
        val a = JSONArray()
        list.forEach { l ->
            val items = JSONArray()
            l.items.forEach { items.put(JSONObject().put("n", it.name).put("q", it.qty).put("d", it.done)) }
            a.put(JSONObject().put("id", l.id).put("name", l.name).put("date", l.date).put("items", items))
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
    private const val CHANNEL_ID = "debt_shop_channel"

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

    fun notifyDue(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val lines = mutableListOf<String>()
        DebtShopStore.debts(context).filter { !it.done }.forEach { d ->
            val days = DebtShopStore.daysUntil(d.due) ?: return@forEach
            val whenText = when {
                days == 1L -> "đến hạn ngày mai"
                days == 0L -> "đến hạn hôm nay"
                days < 0L && (-days) % 7L == 1L -> "quá hạn ${-days} ngày"
                else -> return@forEach
            }
            val who = if (d.lent) "${d.name} nợ bạn" else "Bạn nợ ${d.name}"
            lines.add("$who ${LedgerStore.formatMoney(d.remaining)}: $whenText")
        }
        DebtShopStore.lists(context).forEach { l ->
            val days = DebtShopStore.daysUntil(l.date) ?: return@forEach
            val left = l.items.count { !it.done }
            if (left > 0 && (days == 0L || days == 1L)) {
                lines.add("Đi chợ \"${l.name}\" ${if (days == 0L) "hôm nay" else "ngày mai"}: còn $left món")
            }
        }
        if (lines.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Nhắc nợ và đi chợ", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, 2051,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = lines.joinToString("\n")
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("🔔 Nhắc nợ và đi chợ")
            .setContentText(lines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1151, notification)
        } catch (_: SecurityException) {
        }
    }
}

class DebtShopReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        try {
            DebtShopReminder.notifyDue(applicationContext)
        } catch (_: Exception) {
        }
        DebtShopReminder.enqueue(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
