package com.mrwind.vn

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date

/**
 * Ghi lại lỗi làm app văng để đọc được ngay trên điện thoại (không cần máy tính / Logcat).
 *  - install(): đặt bộ bắt lỗi toàn app, khi văng thì lưu nội dung lỗi vào file nội bộ rồi để app văng như bình thường.
 *  - showPending(): lần mở app kế tiếp, nếu có lỗi đã lưu thì hiện hộp thoại với nút Sao chép / Xoá.
 * Gọi cả hai trong MainActivity.onCreate, ngay sau super.onCreate.
 */
object CrashLogger {
    private const val FILE_NAME = "last_crash.txt"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                File(appContext.filesDir, FILE_NAME)
                    .writeText("Thời điểm: ${Date()}\nLuồng: ${thread.name}\n\n$sw")
            } catch (_: Throwable) {
                // Không để việc ghi log làm hỏng luồng xử lý lỗi gốc
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun showPending(activity: Activity) {
        val file = File(activity.filesDir, FILE_NAME)
        if (!file.exists()) return
        val full = try {
            file.readText()
        } catch (_: Throwable) {
            return
        }
        val shown = if (full.length > 4000) {
            full.take(4000) + "\n…(đã cắt bớt, bấm Sao chép để lấy đủ)"
        } else {
            full
        }

        Handler(Looper.getMainLooper()).post {
            if (activity.isFinishing) return@post
            val pad = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 16f, activity.resources.displayMetrics
            ).toInt()
            val tv = TextView(activity).apply {
                text = shown
                setTextIsSelectable(true)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setTextColor(Color.WHITE)
                setPadding(pad, pad, pad, pad)
            }
            val scroll = ScrollView(activity).apply {
                addView(
                    tv,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("App đã văng lần trước")
                .setView(scroll)
                .setPositiveButton("Sao chép") { _, _ ->
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("crash", full))
                    Toast.makeText(activity, "Đã sao chép", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Xoá") { _, _ -> file.delete() }
                .setNeutralButton("Đóng", null)
                .show()
        }
    }
}
