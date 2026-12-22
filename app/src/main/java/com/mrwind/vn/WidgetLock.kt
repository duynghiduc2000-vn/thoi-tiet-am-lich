package com.mrwind.vn

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast

/** Khóa widget theo số huy hiệu. Đã mở khóa thì không bị khóa lại. */
object WidgetLock {
    private const val PREFS = "widget_lock"
    private const val KEY_BEST = "best_badge_count"
    private const val KEY_KEPT = "kept_ids"
    private const val KEY_MIGRATED = "migrated"

    /** Widget bị khóa -> số huy hiệu cần có. Muốn khóa thêm thì sửa ở đây (và thêm android:configure). */
    private val REQUIRED: Map<Class<*>, Int> = mapOf(
        Clock1x2Widget::class.java to 1,
        Weather1x2Widget::class.java to 1,
        Sun1x2Widget::class.java to 1,
        Clock2x2Widget::class.java to 2,
        Event2Widget::class.java to 2,
        QrCode2x2Widget::class.java to 2,
        SonMaiWidget::class.java to 4
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Số huy hiệu cao nhất từng có. */
    private fun badgeCount(context: Context): Int {
        val saved = prefs(context).getInt(KEY_BEST, 0)
        val now = BadgeHelper.load(context).unlocked.size
        if (now > saved) prefs(context).edit().putInt(KEY_BEST, now).apply()
        return maxOf(saved, now)
    }

    /** Widget đã đặt sẵn từ bản cũ được dùng tiếp đến khi bị gỡ (ghi theo từng ID). Chỉ chạy một lần. */
    @Synchronized
    fun migrate(context: Context, excludeId: Int = AppWidgetManager.INVALID_APPWIDGET_ID) {
        val p = prefs(context)
        if (p.getBoolean(KEY_MIGRATED, false)) return
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val manager = AppWidgetManager.getInstance(context)
        val kept = if (info.firstInstallTime == info.lastUpdateTime) emptySet() else REQUIRED.keys
            .flatMap { c -> manager.getAppWidgetIds(ComponentName(context, c)).toList() }
            .filter { it != excludeId }
            .map { it.toString() }.toSet()
        p.edit().putStringSet(KEY_KEPT, kept).putBoolean(KEY_MIGRATED, true).commit()
    }

    fun isLocked(context: Context, provider: Class<*>): Boolean {
        val need = REQUIRED[provider] ?: return false
        return badgeCount(context) < need
    }

    fun message(context: Context, provider: Class<*>): String =
        "Cần ${REQUIRED[provider]} huy hiệu để mở khóa (bạn đang có ${badgeCount(context)})."

    /** Vẽ widget: ID được giữ quyền hoặc đã đủ huy hiệu thì vẽ bình thường, còn lại vẽ giao diện khóa. */
    fun update(context: Context, manager: AppWidgetManager, provider: Class<*>, ids: IntArray, views: () -> RemoteViews) {
        if (!isLocked(context, provider)) {
            manager.updateAppWidget(ids, views())
            return
        }
        migrate(context)
        val kept = prefs(context).getStringSet(KEY_KEPT, emptySet()).orEmpty()
        val (open, locked) = ids.toList().partition { it.toString() in kept }
        if (open.isNotEmpty()) manager.updateAppWidget(open.toIntArray(), views())
        if (locked.isNotEmpty()) manager.updateAppWidget(locked.toIntArray(), lockedViews(context, provider))
    }

    private fun lockedViews(context: Context, provider: Class<*>): RemoteViews {
        val open = PendingIntent.getActivity(
            context, 4040, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteViews(context.packageName, R.layout.widget_locked).apply {
            setTextViewText(R.id.locked_text, "Cần ${REQUIRED[provider]} huy hiệu")
            setOnClickPendingIntent(R.id.locked_root, open)
        }
    }

    /** Gọi khi dữ liệu huy hiệu đổi: nếu số cao nhất tăng thì vẽ lại widget. */
    fun onBadgesChanged(context: Context) {
        val before = prefs(context).getInt(KEY_BEST, 0)
        if (badgeCount(context) > before) WidgetStyles.updateAllFixedStyles(context)
    }
}

/** Hiện khi người dùng thêm widget từ trình chọn của hệ thống: chưa đủ huy hiệu thì hủy. */
class WidgetLockConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)

        val manager = AppWidgetManager.getInstance(this)
        val provider = manager.getAppWidgetInfo(id)?.provider?.className?.let { Class.forName(it) }
        if (provider != null) {
            WidgetLock.migrate(this, excludeId = id)
            if (WidgetLock.isLocked(this, provider)) {
                Toast.makeText(this, WidgetLock.message(this, provider), Toast.LENGTH_LONG).show()
            } else {
                // Có màn hình cấu hình thì app phải tự vẽ widget lần đầu
                sendBroadcast(Intent(this, provider)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id)))
                setResult(RESULT_OK, result)
            }
        }
        finish()
    }
}

/** Chạy ngay sau khi cập nhật app để ghi nhận widget đang dùng. */
class WidgetLockMigrationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        WidgetLock.migrate(context)
        WidgetStyles.updateAllFixedStyles(context)
    }
}
