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
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// =====================================================================================
//  NHẮC ĐIỂM DANH MỖI NGÀY
//  - Mặc định lúc 20:00 (giờ Việt Nam), người dùng bật/tắt và chọn giờ trong Cài đặt.
//  - Chỉ nhắc khi hôm nay CHƯA mở app (chưa điểm danh). Có chuỗi thì nhắc giữ chuỗi.
//  - Dùng WorkManager: tự khôi phục sau khi khởi động lại máy, không cần quyền báo thức chính xác.
//    Giờ nhắc có thể trễ vài phút khi máy ở chế độ tiết kiệm pin (Doze).
//  - Cài đặt lưu trong SharedPreferences riêng "checkin_reminder_prefs".
// =====================================================================================

object CheckInReminder {
    const val DEFAULT_HOUR = 20
    const val DEFAULT_MINUTE = 0

    /** Đổi thành true nếu muốn nhắc điểm danh được bật sẵn cho người dùng mới. */
    private const val DEFAULT_ENABLED = false

    private const val PREFS = "checkin_reminder_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val TZ_ID = "Asia/Ho_Chi_Minh"

    private const val WORK_NAME = "checkin_reminder_work"
    private const val CHANNEL_ID = "checkin_reminder_channel"
    private const val NOTIFY_ID = 1101
    private const val REQUEST_CODE = 2027

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, DEFAULT_ENABLED)

    fun hour(context: Context): Int = prefs(context).getInt(KEY_HOUR, DEFAULT_HOUR).coerceIn(0, 23)

    fun minute(context: Context): Int = prefs(context).getInt(KEY_MINUTE, DEFAULT_MINUTE).coerceIn(0, 59)

    fun timeLabel(hour: Int, minute: Int): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    /** Bật / tắt nhắc. Bật thì đặt lịch ngay, tắt thì hủy lịch. */
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) enqueue(context, ExistingWorkPolicy.REPLACE) else cancel(context)
    }

    /** Đổi giờ nhắc; nếu đang bật thì đặt lại lịch theo giờ mới. */
    fun setTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit()
            .putInt(KEY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_MINUTE, minute.coerceIn(0, 59))
            .apply()
        if (isEnabled(context)) enqueue(context, ExistingWorkPolicy.REPLACE)
    }

    /** Gọi khi mở app: nếu đang bật mà chưa có lịch thì đặt lịch (đang có lịch thì giữ nguyên). */
    fun ensureScheduled(context: Context) {
        if (isEnabled(context)) enqueue(context, ExistingWorkPolicy.KEEP)
    }

    private fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** Số mili-giây từ bây giờ đến lần nhắc kế tiếp (hôm nay nếu chưa qua giờ, không thì ngày mai). */
    private fun delayUntilNext(hour: Int, minute: Int): Long {
        val tz = TimeZone.getTimeZone(TZ_ID)
        val now = Calendar.getInstance(tz)
        val target = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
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
            val request = OneTimeWorkRequestBuilder<CheckInReminderWorker>()
                .setInitialDelay(delayUntilNext(hour(context), minute(context)), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        } catch (_: Exception) {
        }
    }

    /** Gửi thông báo nếu hôm nay chưa điểm danh và đã được cấp quyền thông báo. */
    internal fun notifyIfNeeded(context: Context) {
        val today = BadgeHelper.todayKey()
        val state = BadgeHelper.load(context)
        if (state.track(BadgeTrack.CHECKIN).last >= today) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val streak = state.currentStreak(BadgeTrack.CHECKIN, today)
        val title = if (streak > 0) "🔥 Giữ chuỗi $streak ngày nhé!" else "📅 Đừng quên điểm danh hôm nay"
        val text = if (streak > 0) {
            "Hôm nay bạn chưa mở app. Mở ngay để chuỗi điểm danh $streak ngày không bị đứt."
        } else {
            "Mở app một lần là tự động điểm danh và bắt đầu chuỗi mới."
        }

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
        } catch (_: SecurityException) {
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nhắc điểm danh",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Nhắc mở ứng dụng để điểm danh và giữ chuỗi mỗi ngày"
            }
            manager.createNotificationChannel(channel)
        }
    }
}

/** Chạy đúng giờ nhắc: gửi thông báo (nếu cần) rồi tự đặt lịch cho ngày hôm sau. */
class CheckInReminderWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    override fun doWork(): Result {
        val c = applicationContext
        if (!CheckInReminder.isEnabled(c)) return Result.success()
        try {
            CheckInReminder.notifyIfNeeded(c)
        } catch (_: Exception) {
        }
        // APPEND_OR_REPLACE: nối thêm lượt kế tiếp, không hủy lượt đang chạy
        CheckInReminder.enqueue(c, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
