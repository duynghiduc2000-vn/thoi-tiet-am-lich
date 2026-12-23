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
    private const val KEY_SEEN = "migrated_providers"

    /** Widget bị khóa -> số huy hiệu cần có. Muốn khóa thêm thì sửa ở đây (và thêm android:configure). */
    private val REQUIRED: Map<Class<*>, Int> = mapOf(
        Clock1x2Widget::class.java to 1,
        Weather1x2Widget::class.java to 1,
        Sun1x2Widget::class.java to 1,
        Clock2x1Widget::class.java to 1,
        Date2x1Widget::class.java to 1,
        Location2x1Widget::class.java to 1,
        HtcFlipWidget::class.java to 3,
        SonMaiWidget::class.java to 4,
        RongVietWidget::class.java to 4,
        Vietnam4Widget::class.java to 5, // "Việt Nam"
        Vietnam2Widget::class.java to 5,
        Vietnam3Widget::class.java to 5,
        TrongDongWidget::class.java to 6
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Số huy hiệu cao nhất từng có. */
    fun badgeCount(context: Context): Int {
        val saved = prefs(context).getInt(KEY_BEST, 0)
        val now = BadgeHelper.load(context).unlocked.size
        if (now > saved) prefs(context).edit().putInt(KEY_BEST, now).apply()
        return maxOf(saved, now)
    }

    /** Widget đã đặt sẵn từ bản cũ được dùng tiếp đến khi bị gỡ (ghi theo từng ID). Chỉ chạy một lần. */
    @Synchronized
    fun migrate(context: Context, excludeId: Int = AppWidgetManager.INVALID_APPWIDGET_ID) {
        val p = prefs(context)
        val seen = p.getStringSet(KEY_SEEN, emptySet()).orEmpty()
        val added = REQUIRED.keys.filter { it.name !in seen }
        if (added.isEmpty()) return
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val manager = AppWidgetManager.getInstance(context)
        val found = if (info.firstInstallTime == info.lastUpdateTime) emptyList() else added
            .flatMap { c -> manager.getAppWidgetIds(ComponentName(context, c)).toList() }
            .filter { it != excludeId }
            .map { it.toString() }
        p.edit()
            .putStringSet(KEY_KEPT, p.getStringSet(KEY_KEPT, emptySet()).orEmpty() + found)
            .putStringSet(KEY_SEEN, seen + added.map { it.name })
            .commit()
    }

    fun isLocked(context: Context, provider: Class<*>): Boolean {
        val need = REQUIRED[provider] ?: return false
        return badgeCount(context) < need
    }

    /** Số huy hiệu cần có nếu kiểu này đang khóa, ngược lại null (dùng cho giao diện trong app). */
    fun requiredIfLocked(context: Context, provider: Class<*>): Int? =
        if (isLocked(context, provider)) REQUIRED[provider] else null

    fun message(context: Context, provider: Class<*>): String =
        "Cần ${REQUIRED[provider]} huy hiệu để mở khóa (bạn đang có ${badgeCount(context)})."

    /** Các ID được dùng bình thường: đã đủ huy hiệu, hoặc được giữ quyền từ bản cũ. */
    fun openIds(context: Context, provider: Class<*>, ids: IntArray): IntArray {
        if (!isLocked(context, provider)) return ids
        migrate(context)
        val kept = prefs(context).getStringSet(KEY_KEPT, emptySet()).orEmpty()
        return ids.filter { it.toString() in kept }.toIntArray()
    }

    /** Vẽ widget: ID được dùng thì vẽ bình thường, còn lại vẽ giao diện khóa. */
    fun update(context: Context, manager: AppWidgetManager, provider: Class<*>, ids: IntArray, views: () -> RemoteViews) {
        val open = openIds(context, provider, ids)
        if (open.isNotEmpty()) manager.updateAppWidget(open, views())
        val locked = ids.filter { it !in open }.toIntArray()
        if (locked.isNotEmpty()) manager.updateAppWidget(locked, lockedViews(context, provider))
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
