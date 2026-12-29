package com.mrwind.vn

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors

data class TodoTaskItem(
    val id: String,
    val hour: Int,
    val minute: Int,
    val title: String,
    val isDone: Boolean = false,
    val triggeredToday: Boolean = false
) {
    val timeFormatted: String
        get() = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
}

/**
 * Việc có chọn ngày hoặc lặp lại. Không nằm trong danh sách "hôm nay" mà được lưu riêng;
 * tới ngày khớp thì app tự đổ vào danh sách hôm nay (lúc 00:00, lúc mở máy, lúc mở app).
 * [weekDays] dùng giá trị Calendar.DAY_OF_WEEK (Chủ nhật = 1 ... Thứ bảy = 7), chỉ dùng khi lặp hằng tuần.
 */
data class TodoScheduledItem(
    val id: String,
    val hour: Int,
    val minute: Int,
    val title: String,
    val startDate: String,
    val repeat: String = TodoHelper.REPEAT_NONE,
    val weekDays: List<Int> = emptyList(),
    val lastApplied: String = ""
) {
    val timeFormatted: String
        get() = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
}

object TodoHelper {
    private const val PREF_TODO = "mrwind_todo_prefs"
    private const val KEY_DATE = "todo_date_key"
    private const val KEY_TASKS = "todo_tasks_json"
    private const val KEY_PENDING_POPUP_ID = "todo_pending_popup_id"
    private const val CHANNEL_ID = "mrwind_todo_alarm_channel"
    private const val RESET_REQUEST_CODE = 8800
    private const val KEY_ALARM_MODE = "todo_alarm_mode"
    private const val ALARM_CHANNEL_ID = "mrwind_todo_alarm_ring_channel"
    private const val ALARM_RING_TIMEOUT_MS = 2 * 60 * 1000L   // tự ngừng kêu sau 2 phút nếu không ai bấm
    private const val SNOOZE_MS = 5 * 60 * 1000L               // "Báo lại" sau 5 phút

    private const val KEY_SCHEDULED = "todo_scheduled_json"
    const val REPEAT_NONE = "NONE"
    const val REPEAT_DAILY = "DAILY"
    const val REPEAT_WEEKLY = "WEEKLY"
    const val REPEAT_MONTHLY = "MONTHLY"
    const val ACTION_TRIGGER_TASK = "com.mrwind.vn.ACTION_TRIGGER_TASK"
    const val ACTION_DAILY_RESET = "com.mrwind.vn.ACTION_DAILY_RESET"
    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_SNOOZED = "extra_snoozed"
    const val ACTION_ALARM_SNOOZE = "com.mrwind.vn.ACTION_TODO_ALARM_SNOOZE"
    const val ACTION_ALARM_STOP = "com.mrwind.vn.ACTION_TODO_ALARM_STOP"

    internal val receiverExecutor = Executors.newSingleThreadExecutor()

    private fun tz(): TimeZone = AppTz.local()

    fun todayKey(cal: Calendar = trueCalendar(tz())): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_TODO, Context.MODE_PRIVATE)

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    @Synchronized
    fun ensureCurrentDayOrReset(context: Context): List<TodoTaskItem> {
        val currentKey = todayKey()
        val savedKey = prefs(context).getString(KEY_DATE, "") ?: ""
        if (savedKey != currentKey) {
            // Sang ngày mới: xóa việc cũ, rồi tự thêm các việc đã lên lịch / lặp lại khớp với hôm nay
            val fresh = applyScheduledToToday(context, emptyList())
            prefs(context).edit()
                .putString(KEY_DATE, currentKey)
                .putString(KEY_TASKS, tasksToJson(fresh))
                .remove(KEY_PENDING_POPUP_ID)
                .apply()
            scheduleMidnightReset(context)
            if (fresh.isNotEmpty()) {
                scheduleAllTodayAlarms(context, fresh)
                TodoWidgetData.refreshWidgets(context)
            }
            return fresh
        }
        return loadRawTasks(context)
    }

    // ---------- Việc có chọn ngày / lặp lại ----------

    fun dateKeyPlusDays(days: Int): String {
        val cal = trueCalendar(tz())
        cal.add(Calendar.DAY_OF_MONTH, days)
        return todayKey(cal)
    }

    private fun calOfKey(key: String): Calendar {
        val y = key.substring(0, 4).toIntOrNull() ?: 1970
        val m = key.substring(5, 7).toIntOrNull() ?: 1
        val d = key.substring(8, 10).toIntOrNull() ?: 1
        return Calendar.getInstance(tz()).apply { clear(); set(y, m - 1, d) }
    }

    /** Thứ của một ngày dạng Calendar.DAY_OF_WEEK (Chủ nhật = 1). */
    fun dayOfWeekOf(key: String): Int = calOfKey(key).get(Calendar.DAY_OF_WEEK)

    fun matchesDate(item: TodoScheduledItem, key: String): Boolean {
        if (key < item.startDate) return false
        return when (item.repeat) {
            REPEAT_DAILY -> true
            REPEAT_WEEKLY -> {
                val days = item.weekDays.ifEmpty { listOf(dayOfWeekOf(item.startDate)) }
                dayOfWeekOf(key) in days
            }
            REPEAT_MONTHLY -> {
                val startDay = calOfKey(item.startDate).get(Calendar.DAY_OF_MONTH)
                val c = calOfKey(key)
                val dom = c.get(Calendar.DAY_OF_MONTH)
                val last = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                dom == startDay || (startDay > last && dom == last)
            }
            else -> key == item.startDate
        }
    }

    fun loadScheduled(context: Context): List<TodoScheduledItem> {
        val raw = prefs(context).getString(KEY_SCHEDULED, "[]") ?: "[]"
        val out = mutableListOf<TodoScheduledItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val wd = mutableListOf<Int>()
                o.optJSONArray("weekDays")?.let { a -> for (j in 0 until a.length()) wd.add(a.optInt(j)) }
                out.add(
                    TodoScheduledItem(
                        id = o.optString("id"),
                        hour = o.optInt("hour", 8),
                        minute = o.optInt("minute", 0),
                        title = o.optString("title", ""),
                        startDate = o.optString("startDate", todayKey()),
                        repeat = o.optString("repeat", REPEAT_NONE),
                        weekDays = wd,
                        lastApplied = o.optString("lastApplied", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun saveScheduled(context: Context, items: List<TodoScheduledItem>) {
        val arr = JSONArray()
        items.forEach { s ->
            val o = JSONObject()
            o.put("id", s.id)
            o.put("hour", s.hour)
            o.put("minute", s.minute)
            o.put("title", s.title)
            o.put("startDate", s.startDate)
            o.put("repeat", s.repeat)
            o.put("weekDays", JSONArray(s.weekDays))
            o.put("lastApplied", s.lastApplied)
            arr.put(o)
        }
        prefs(context).edit().putString(KEY_SCHEDULED, arr.toString()).commit()
    }

    /**
     * Thêm các việc đã lên lịch khớp với hôm nay vào [base]. Mỗi việc chỉ được thêm 1 lần/ngày
     * (nhờ lastApplied và id cố định theo ngày), nên xóa việc hôm nay đi thì không bị thêm lại.
     * Việc không lặp: thêm xong là xóa khỏi danh sách lên lịch. Việc không lặp đã quá ngày thì bỏ.
     */
    private fun applyScheduledToToday(context: Context, base: List<TodoTaskItem>): List<TodoTaskItem> {
        val scheduled = loadScheduled(context)
        if (scheduled.isEmpty()) return base
        val today = todayKey()
        val out = base.toMutableList()
        val keep = mutableListOf<TodoScheduledItem>()
        var changed = false
        for (s in scheduled) {
            if (matchesDate(s, today) && s.lastApplied != today) {
                val tid = "sch_${s.id}_$today"
                if (out.none { it.id == tid }) {
                    out.add(TodoTaskItem(id = tid, hour = s.hour, minute = s.minute, title = s.title))
                }
                changed = true
                if (s.repeat != REPEAT_NONE) keep.add(s.copy(lastApplied = today))
            } else if (s.repeat == REPEAT_NONE && s.startDate < today) {
                changed = true
            } else {
                keep.add(s)
            }
        }
        if (changed) saveScheduled(context, keep)
        return out.sortedWith(compareBy({ it.hour }, { it.minute }))
    }

    /** Thêm một việc có chọn ngày / lặp lại. Nếu khớp hôm nay thì vào luôn danh sách hôm nay. Trả về danh sách hôm nay. */
    @Synchronized
    fun addScheduledItem(context: Context, item: TodoScheduledItem): List<TodoTaskItem> {
        saveScheduled(context, loadScheduled(context) + item)
        val today = ensureCurrentDayOrReset(context)
        val merged = applyScheduledToToday(context, today)
        if (merged != today) {
            saveTasks(context, merged, commitNow = true)
            scheduleAllTodayAlarms(context, merged)
        }
        return merged
    }

    @Synchronized
    fun deleteScheduledItem(context: Context, id: String) {
        saveScheduled(context, loadScheduled(context).filterNot { it.id == id })
    }

    /** Việc của HÔM NAY, chỉ đọc (không reset, không ghi gì): dùng cho widget. Sang ngày mới mà chưa reset thì trả về rỗng. */
    fun peekTodayTasks(context: Context): List<TodoTaskItem> =
        if ((prefs(context).getString(KEY_DATE, "") ?: "") == todayKey()) loadRawTasks(context) else emptyList()

    private fun loadRawTasks(context: Context): List<TodoTaskItem> {
        val raw = prefs(context).getString(KEY_TASKS, "[]") ?: "[]"
        val out = mutableListOf<TodoTaskItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(
                    TodoTaskItem(
                        id = obj.optString("id"),
                        hour = obj.optInt("hour", 8),
                        minute = obj.optInt("minute", 0),
                        title = obj.optString("title", ""),
                        isDone = obj.optBoolean("isDone", false),
                        triggeredToday = obj.optBoolean("triggeredToday", false)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun tasksToJson(tasks: List<TodoTaskItem>): String {
        val arr = JSONArray()
        tasks.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("hour", item.hour)
            obj.put("minute", item.minute)
            obj.put("title", item.title)
            obj.put("isDone", item.isDone)
            obj.put("triggeredToday", item.triggeredToday)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun saveTasks(context: Context, tasks: List<TodoTaskItem>, commitNow: Boolean = false) {
        val editor = prefs(context).edit()
            .putString(KEY_DATE, todayKey())
            .putString(KEY_TASKS, tasksToJson(tasks))
        if (commitNow) editor.commit() else editor.apply()
        TodoWidgetData.refreshWidgets(context) // widget đang ở chế độ Việc cần làm: thêm / sửa / xong / bỏ qua / tới giờ đều vẽ lại
        LockCalendar.refreshAsync(context) // hình khóa cũng vẽ lại (bỏ qua nếu đang tắt)
    }

    fun scheduleAllTodayAlarms(context: Context, tasks: List<TodoTaskItem>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nowMillis = System.currentTimeMillis()
        val cal = Calendar.getInstance(tz())

        tasks.forEach { task ->
            val intent = Intent(context, TodoAlarmReceiver::class.java).apply {
                action = ACTION_TRIGGER_TASK
                putExtra(EXTRA_TASK_ID, task.id)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                task.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val target = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, task.hour)
                set(Calendar.MINUTE, task.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (target.timeInMillis > nowMillis && !task.triggeredToday && !task.isDone) {
                setAlarmClockSafe(context, alarmManager, target.timeInMillis, pi)
            } else {
                alarmManager.cancel(pi)
            }
        }
        scheduleMidnightReset(context)
    }

    fun scheduleMidnightReset(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val midnight = Calendar.getInstance(tz()).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val intent = Intent(context, TodoAlarmReceiver::class.java).apply {
            action = ACTION_DAILY_RESET
        }
        val pi = PendingIntent.getBroadcast(
            context,
            RESET_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactSafe(alarmManager, midnight.timeInMillis, pi)
    }

    private fun setAlarmClockSafe(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent
    ) {
        val showAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showAppPi = PendingIntent.getActivity(
            context,
            "show_alarm_ui".hashCode(),
            showAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms(context)) {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showAppPi)
                alarmManager.setAlarmClock(info, operation)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } catch (_: SecurityException) {
            setExactSafe(alarmManager, triggerAtMillis, operation)
        }
    }

    private fun setExactSafe(alarmManager: AlarmManager, triggerAtMillis: Long, operation: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        }
    }

    fun setPendingPopupTaskId(context: Context, taskId: String?, commitNow: Boolean = false) {
        val editor = prefs(context).edit().putString(KEY_PENDING_POPUP_ID, taskId)
        if (commitNow) editor.commit() else editor.apply()
    }

    fun getPendingPopupTaskId(context: Context): String? =
        prefs(context).getString(KEY_PENDING_POPUP_ID, null)

    fun markTaskDone(context: Context, taskId: String): List<TodoTaskItem> {
        val updated = ensureCurrentDayOrReset(context).map {
            if (it.id == taskId) it.copy(isDone = true, triggeredToday = true) else it
        }
        saveTasks(context, updated)
        if (getPendingPopupTaskId(context) == taskId) {
            setPendingPopupTaskId(context, null)
        }
        cancelTaskNotification(context, taskId)
        return updated
    }

    /** Xóa thông báo hệ thống của việc này (khi đã làm / bỏ qua trong app). */
    private fun cancelTaskNotification(context: Context, taskId: String) {
        try {
            NotificationManagerCompat.from(context).cancel(taskId.hashCode())
        } catch (_: Exception) {
        }
    }

    fun markTaskSkipped(context: Context, taskId: String): List<TodoTaskItem> {
        val updated = ensureCurrentDayOrReset(context).map {
            if (it.id == taskId) it.copy(triggeredToday = true) else it
        }
        saveTasks(context, updated)
        if (getPendingPopupTaskId(context) == taskId) {
            setPendingPopupTaskId(context, null)
        }
        cancelTaskNotification(context, taskId)
        return updated
    }

    fun clearAllTasksForToday(context: Context) {
        prefs(context).edit()
            .putString(KEY_DATE, todayKey())
            .putString(KEY_TASKS, "[]")
            .remove(KEY_PENDING_POPUP_ID)
            .apply()
        TodoWidgetData.refreshWidgets(context)
    }

    // ---------- Chế độ "Báo như báo thức" (công tắc trong mục Việc cần làm) ----------
    fun isAlarmMode(context: Context): Boolean = prefs(context).getBoolean(KEY_ALARM_MODE, false)

    fun setAlarmMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALARM_MODE, enabled).apply()
    }

    fun canUseFullScreenIntent(context: Context): Boolean = canUseFullScreenIntentSafe(context)

    /** Android 14+: quyền "Thông báo toàn màn hình" do người dùng tự cấp trong Cài đặt. */
    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    private fun alarmSoundUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    private fun ensureAlarmChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                ALARM_CHANNEL_ID,
                "Báo thức việc cần làm",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Chuông + rung như báo thức khi tới giờ việc cần làm"
                setSound(
                    alarmSoundUri(),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 600, 800, 600, 800)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun receiverPi(context: Context, action: String, taskId: String, code: Int): PendingIntent {
        val i = Intent(context, TodoAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Thông báo kiểu báo thức: chuông luồng báo thức, rung, kêu lặp tới khi bấm (tối đa 2 phút), mở màn hình báo thức. */
    fun showAlarmNotification(context: Context, task: TodoTaskItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureAlarmChannel(context)

        val ringIntent = Intent(context, TodoAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, task.id)
        }
        val ringPi = PendingIntent.getActivity(
            context, task.id.hashCode(), ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ Việc cần làm (${task.timeFormatted})")
            .setContentText(task.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${task.timeFormatted} — ${task.title}"))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(ringPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(ALARM_RING_TIMEOUT_MS)
            .addAction(0, "Báo lại 5 phút", receiverPi(context, ACTION_ALARM_SNOOZE, task.id, task.id.hashCode() + 1))
            .addAction(0, "Tắt", receiverPi(context, ACTION_ALARM_STOP, task.id, task.id.hashCode() + 2))

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(alarmSoundUri(), AudioManager.STREAM_ALARM)
                .setVibrate(longArrayOf(0, 800, 600, 800, 600, 800))
        }
        if (canUseFullScreenIntentSafe(context)) {
            builder.setFullScreenIntent(ringPi, true)
        }

        val notification = builder.build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT // lặp chuông + rung như báo thức
        try {
            NotificationManagerCompat.from(context).notify(task.id.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    /** Tắt chuông (xóa thông báo báo thức), không đổi trạng thái việc. */
    fun stopAlarm(context: Context, taskId: String) = cancelTaskNotification(context, taskId)

    /** Báo lại sau 5 phút: tắt chuông hiện tại và đặt báo thức mới cho đúng việc này. */
    fun snoozeAlarm(context: Context, taskId: String) {
        cancelTaskNotification(context, taskId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TodoAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_TASK
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_SNOOZED, true)
        }
        val pi = PendingIntent.getBroadcast(
            context, taskId.hashCode() + 7, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmClockSafe(context, alarmManager, System.currentTimeMillis() + SNOOZE_MS, pi)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nhắc việc cần làm",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo pop-up khi tới giờ việc cần làm"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun canUseFullScreenIntentSafe(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.canUseFullScreenIntent()
    }

    fun showSystemPopupNotification(context: Context, task: TodoTaskItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, task.id)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            task.id.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Việc cần làm (${task.timeFormatted})")
            .setContentText(task.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${task.timeFormatted} — ${task.title}"))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        if (canUseFullScreenIntentSafe(context)) {
            builder.setFullScreenIntent(contentPi, true)
        }

        try {
            NotificationManagerCompat.from(context).notify(task.id.hashCode(), builder.build())
        } catch (_: SecurityException) {
        }
    }

    internal fun handleReceiverIntent(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        when (intent.action) {
            ACTION_DAILY_RESET -> {
                // Qua 00:00: xóa việc cũ, tự thêm việc lên lịch / lặp lại của hôm nay và đặt báo thức cho chúng
                val tasks = ensureCurrentDayOrReset(appCtx)
                scheduleAllTodayAlarms(appCtx, tasks)
                TodoWidgetData.refreshWidgets(appCtx)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.intent.action.TIME_SET" -> {
                val tasks = ensureCurrentDayOrReset(appCtx)
                scheduleAllTodayAlarms(appCtx, tasks)
            }
            ACTION_TRIGGER_TASK -> {
                val tasks = ensureCurrentDayOrReset(appCtx)
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val matched = tasks.find { it.id == taskId } ?: return
                // Báo lại mà việc đã làm xong trong lúc chờ thì thôi
                if (intent.getBooleanExtra(EXTRA_SNOOZED, false) && matched.isDone) return
                val triggeredTask = matched.copy(triggeredToday = true)
                val updated = tasks.map {
                    if (it.id == taskId) triggeredTask else it
                }
                saveTasks(appCtx, updated, commitNow = true)
                setPendingPopupTaskId(appCtx, taskId, commitNow = true)
                if (isAlarmMode(appCtx)) {
                    showAlarmNotification(appCtx, triggeredTask)
                } else {
                    showSystemPopupNotification(appCtx, triggeredTask)
                }
                scheduleMidnightReset(appCtx)
            }
            ACTION_ALARM_SNOOZE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                snoozeAlarm(appCtx, taskId)
            }
            ACTION_ALARM_STOP -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                stopAlarm(appCtx, taskId)
            }
        }
    }
}

class TodoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        TodoHelper.receiverExecutor.execute {
            try {
                TodoHelper.handleReceiverIntent(context, intent)
            } finally {
                try {
                    pendingResult.finish()
                } catch (_: Exception) {
                }
            }
        }
    }
}
