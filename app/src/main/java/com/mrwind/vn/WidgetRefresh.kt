package com.mrwind.vn

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

// =====================================================================================
// Chu kỳ tự cập nhật widget do NGƯỜI DÙNG chọn (Cài đặt > Giao diện, Hiệu ứng & Nhạc nền ứng dụng):
// 30 phút / 1 giờ / 2 giờ, mặc định 1 giờ.
//
// updatePeriodMillis trong res/xml/widget_*_info.xml là hằng số lúc build, không đổi được khi chạy, nên chu kỳ này
// do WorkManager đảm nhiệm (WidgetRefreshWorker). Các file info 2 giờ cũ giữ nguyên làm lưới an toàn của hệ thống.
//
// CHỈ áp dụng cho các widget "thường" (37 kiểu trong enum + Mã QR 2x2). 6 widget có hiệu ứng theo giờ luôn cập nhật
// mỗi 30 phút theo updatePeriodMillis riêng, KHÔNG đổi theo tùy chọn này: xem FIXED_30_MIN. Thêm widget mới
// có updatePeriodMillis = 1800000 thì thêm kiểu đó vào FIXED_30_MIN.
// =====================================================================================
object WidgetRefresh {

    const val MIN_30 = 30
    const val MIN_60 = 60
    const val MIN_120 = 120
    val OPTIONS = listOf(MIN_30, MIN_60, MIN_120)

    private const val PREF_FILE = "ui_prefs"
    private const val KEY_MINUTES = "widget_refresh_minutes"
    private const val WORK_NAME = "widget_refresh_interval"

    /** Các kiểu luôn cập nhật mỗi 30 phút theo updatePeriodMillis của riêng chúng (không theo tùy chọn của người dùng). */
    private val FIXED_30_MIN = setOf(
        WidgetStyle.CHIM_LAC,
        WidgetStyle.RONG_VIET,
        WidgetStyle.WINDOW,
        WidgetStyle.ARCH,
        WidgetStyle.PAINTING,
        WidgetStyle.CHO_HOA,
        WidgetStyle.SUM_VAY,
        WidgetStyle.TRANG_TET,
        WidgetStyle.CAY_NEU,
        WidgetStyle.CAY_NEU2,
        WidgetStyle.PHAO_HOA,
        WidgetStyle.DUONG_VE,
        WidgetStyle.DI_CAY,
        WidgetStyle.NEON,
        WidgetStyle.SUN_1X2
    )

    /** true = kiểu này cập nhật theo chu kỳ người dùng chọn. */
    fun follows(style: WidgetStyle): Boolean = style !in FIXED_30_MIN

    fun getMinutes(context: Context): Int {
        val v = try {
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).getInt(KEY_MINUTES, MIN_60)
        } catch (_: Exception) {
            MIN_60
        }
        return if (v in OPTIONS) v else MIN_60
    }

    /** Người dùng chọn chu kỳ mới: lưu rồi hẹn lại ngay với chu kỳ đó. */
    fun setMinutes(context: Context, minutes: Int) {
        val m = if (minutes in OPTIONS) minutes else MIN_60
        try {
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit().putInt(KEY_MINUTES, m).apply()
        } catch (_: Exception) {
        }
        schedule(context, ExistingPeriodicWorkPolicy.UPDATE)
    }

    /** Gọi khi mở app: chưa có lịch thì tạo, đã có thì giữ nguyên (không làm lệch nhịp mỗi lần mở app). */
    fun scheduleIfNeeded(context: Context) = schedule(context, ExistingPeriodicWorkPolicy.KEEP)

    private fun schedule(context: Context, policy: ExistingPeriodicWorkPolicy) {
        try {
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(getMinutes(context).toLong(), TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        } catch (_: Exception) {
        }
    }

    /** Vẽ lại các widget theo chu kỳ người dùng (bỏ qua 6 widget cập nhật 30 phút riêng). */
    fun refreshFollowingWidgets(context: Context) {
        WidgetStyles.updateAllFixedStyles(context, only = { follows(it) })
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        try {
            WidgetRefresh.refreshFollowingWidgets(applicationContext)
        } catch (_: Exception) {
        }
        return Result.success()
    }
}
