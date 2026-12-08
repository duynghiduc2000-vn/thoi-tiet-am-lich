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
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// =====================================================================================
//  SỔ THU CHI - NHẮC NGÀY NHẬN LƯƠNG
//  - Mỗi ngày lúc 09:00 (giờ Việt Nam) worker chạy một lần. Nếu hôm nay đúng ngày nhận lương
//    và sổ đang mở (chưa đóng) thì gửi thông báo nhắc ghi nguồn thu.
//  - Ngày nhận lương 29/30/31 gặp tháng ngắn hơn thì nhắc vào ngày cuối tháng.
//  - Mỗi ngày chỉ nhắc 1 lần. Cách làm giống CheckInReminder (WorkManager, tự đặt lịch lại).
// =====================================================================================

internal object LedgerPayday {
    private const val WORK_NAME = "ledger_payday_work"
    private const val CHANNEL_ID = "ledger_payday_channel"
    private const val NOTIFY_ID = 1141
    private const val REQUEST_CODE = 2041
    private const val NOTIFY_HOUR = 9
    private const val TZ_ID = "Asia/Ho_Chi_Minh"

    private const val PREFS = "ledger_prefs"
    private const val KEY_LAST_NOTIFIED = "last_payday_notified"

    private fun isActive(context: Context): Boolean =
        !LedgerStore.isClosed(context) && LedgerStore.payday(context) > 0

    /** Gọi khi đổi ngày lương / đóng / mở sổ: đặt lại lịch hoặc hủy lịch cho đúng trạng thái. */
    fun refresh(context: Context) {
        if (isActive(context)) enqueue(context, ExistingWorkPolicy.REPLACE) else cancel(context)
    }

    /** Gọi khi mở app: đang cần nhắc mà chưa có lịch thì đặt lịch (đã có thì giữ nguyên). */
    fun ensureScheduled(context: Context) {
        if (isActive(context)) enqueue(context, ExistingWorkPolicy.KEEP)
    }

    private fun cancel(context: Context) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        } catch (_: Exception) {
        }
    }

    /** Ngày nhận lương thực tế của tháng [ym] (yyyy-MM): ngày 31 gặp tháng 30 ngày thì lấy ngày cuối tháng. */
    fun effectivePayday(payday: Int, ym: String): Int = payday.coerceAtMost(LedgerStore.daysInMonth(ym))

    /** Hôm nay có đúng là ngày nhận lương đã đặt không (dùng cho banner trong thẻ Sổ thu chi). */
    fun isPaydayToday(context: Context): Boolean {
        val p = LedgerStore.payday(context)
        if (p <= 0) return false
        val today = LedgerStore.todayKey()
        return today.substring(8, 10).toInt() == effectivePayday(p, today.take(7))
    }

    private fun delayUntilNext(): Long {
        val tz = TimeZone.getTimeZone(TZ_ID)
        val now = Calendar.getInstance(tz)
        val target = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, NOTIFY_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 1_000L) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }

    internal fun enqueue(context: Context, policy: ExistingWorkPolicy) {
        try {
            val request = OneTimeWorkRequestBuilder<LedgerPaydayWorker>()
                .setInitialDelay(delayUntilNext(), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        } catch (_: Exception) {
        }
    }

    /** Gửi thông báo nếu sổ đang mở, hôm nay là ngày lương, chưa nhắc hôm nay và đã có quyền thông báo. */
    internal fun notifyIfNeeded(context: Context) {
        if (!isActive(context) || !isPaydayToday(context)) return

        val today = LedgerStore.todayKey()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED, "") == today) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val title = "💰 Hôm nay là ngày nhận lương"
        val text = "Mở Sổ thu chi để ghi lại nguồn thu của bạn nhé."

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFY_ID, notification)
            prefs.edit().putString(KEY_LAST_NOTIFIED, today).apply()
        } catch (_: SecurityException) {
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nhắc ngày nhận lương",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Nhắc ghi nguồn thu vào Sổ thu chi đúng ngày nhận lương"
            }
            manager.createNotificationChannel(channel)
        }
    }
}

/** Chạy 09:00 mỗi ngày: nhắc nếu đúng ngày lương, rồi tự đặt lịch cho ngày kế tiếp. */
class LedgerPaydayWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    override fun doWork(): Result {
        val c = applicationContext
        try {
            LedgerPayday.notifyIfNeeded(c)
        } catch (_: Exception) {
        }
        // Còn cần nhắc thì nối lượt kế tiếp; sổ đã đóng hoặc đã tắt nhắc lương thì dừng hẳn.
        if (LedgerStore.payday(c) > 0 && !LedgerStore.isClosed(c)) {
            LedgerPayday.enqueue(c, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
        return Result.success()
    }
}
