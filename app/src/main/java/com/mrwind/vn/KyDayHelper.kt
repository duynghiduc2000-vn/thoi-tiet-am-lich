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
import java.util.Calendar

/** Các loại ngày kỵ theo quan niệm dân gian (tính theo ngày Âm lịch). */
enum class KyKind(
    /** Tên ngắn, dùng trong thẻ "Hôm nay cần biết". */
    val short: String,
    /** Cụm dùng trong câu thông báo: "... là ngày Tam Nương". */
    val inline: String,
    /** Việc nên tránh. */
    val avoid: String
) {
    TAM_NUONG("Tam Nương", "ngày Tam Nương", "khởi sự việc lớn"),
    NGUYET_KY("Nguyệt kỵ", "ngày Nguyệt kỵ", "đi xa, xuất hành"),
    DUONG_CONG("Dương công kỵ nhật", "Dương công kỵ nhật", "việc trọng đại");

    /** Dòng hiện trong danh sách sự kiện của tab Lịch. */
    val eventText: String
        get() = if (this == DUONG_CONG) "Dương công kỵ nhật" else "Ngày $short"
}

/** Một ngày kỵ: ngày/tháng Âm và các loại kỵ rơi vào ngày đó. */
data class KyDay(val lunarDay: Int, val lunarMonth: Int, val kinds: List<KyKind>)

/** Tình trạng kỵ của hôm nay và ngày mai (null = không phải ngày kỵ). */
data class KyToday(val today: KyDay?, val tomorrow: KyDay?) {
    val isEmpty: Boolean get() = today == null && tomorrow == null
}

object KyDayHelper {
    private const val CHANNEL_ID = "ky_day_channel"
    private const val NOTIFICATION_ID = 1301
    private const val REQUEST_CODE = 2050

    /** Tam Nương: 6 ngày mỗi tháng Âm. */
    private val TAM_NUONG_DAYS = setOf(3, 7, 13, 18, 22, 27)

    /** Nguyệt kỵ: mùng 5, 14, 23 mỗi tháng Âm. */
    private val NGUYET_KY_DAYS = setOf(5, 14, 23)

    /** Dương công kỵ nhật: 13 ngày trong năm (tháng Âm -> các ngày). */
    private val DUONG_CONG_DAYS: Map<Int, Set<Int>> = mapOf(
        1 to setOf(13),
        2 to setOf(11),
        3 to setOf(9),
        4 to setOf(7),
        5 to setOf(5),
        6 to setOf(3),
        7 to setOf(8, 29),
        8 to setOf(27),
        9 to setOf(25),
        10 to setOf(23),
        11 to setOf(21),
        12 to setOf(19)
    )

    /** Các loại kỵ của một ngày Âm (tháng nhuận tính như tháng thường cùng số). */
    fun kindsOf(lunarDay: Int, lunarMonth: Int): List<KyKind> {
        val out = ArrayList<KyKind>(2)
        if (lunarDay in TAM_NUONG_DAYS) out.add(KyKind.TAM_NUONG)
        if (lunarDay in NGUYET_KY_DAYS) out.add(KyKind.NGUYET_KY)
        if (DUONG_CONG_DAYS[lunarMonth]?.contains(lunarDay) == true) out.add(KyKind.DUONG_CONG)
        return out
    }

    private fun kyOf(cal: Calendar): KyDay? {
        val l = LunarCalendar.convertSolarToLunar(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
        val kinds = kindsOf(l.day, l.month)
        return if (kinds.isEmpty()) null else KyDay(l.day, l.month, kinds)
    }

    /** Hôm nay và ngày mai có phải ngày kỵ không. */
    fun forToday(): KyToday {
        val cal = trueCalendar(AppTz.local())
        val today = kyOf(cal)
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return KyToday(today, kyOf(cal))
    }

    private fun joinInline(kinds: List<KyKind>) = kinds.joinToString(" và ") { it.inline }

    /** Nội dung dòng "Ngày kỵ" trong thẻ Hôm nay cần biết (null nếu không có gì để hiện). */
    fun cardText(info: KyToday): String? {
        if (info.isEmpty) return null
        val lines = ArrayList<String>(2)
        info.today?.let { lines.add(cardLine("Hôm nay", it)) }
        info.tomorrow?.let { lines.add(cardLine("Ngày mai", it)) }
        return lines.joinToString("\n")
    }

    private fun cardLine(label: String, d: KyDay): String {
        val names = d.kinds.joinToString(", ") { it.short }
        val avoid = d.kinds.map { it.avoid }.distinct().joinToString(", ")
        return "$label: $names. Nên tránh $avoid."
    }

    /** Nội dung thông báo, vd: "Hôm nay (13/11) là ngày Tam Nương. Ngày mai (14/11) là ngày Nguyệt kỵ." */
    fun notificationText(info: KyToday): String {
        val parts = ArrayList<String>(2)
        info.today?.let { parts.add("Hôm nay (${it.lunarDay}/${it.lunarMonth}) là ${joinInline(it.kinds)}.") }
        info.tomorrow?.let { parts.add("Ngày mai (${it.lunarDay}/${it.lunarMonth}) là ${joinInline(it.kinds)}.") }
        return parts.joinToString(" ")
    }

    /**
     * Thông báo "Nhắc ngày kỵ": tối đa 1 lần/ngày, chỉ gửi khi hôm nay hoặc ngày mai là ngày kỵ.
     * Công tắc riêng (mặc định TẮT), không ảnh hưởng thông báo "Hôm nay cần biết".
     */
    fun notifyOncePerDay(context: Context) {
        // Theo chuông của thẻ "Hôm nay cần biết" và chip "Ngày kỵ" ở tab Lịch
        if (!AppPrefs.isLunarUsefulNotifyEnabled(context) || !mcKyChipOn(context)) return

        val key = BirthdayHelper.todayDateKey()
        if (AppPrefs.getLastKyNotifyDate(context) == key) return

        val info = forToday()
        if (info.isEmpty) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        createChannelIfNeeded(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = notificationText(info)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Ngày kỵ")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            AppPrefs.setLastKyNotifyDate(context, key)
        } catch (_: SecurityException) {
        }
    }

    private fun createChannelIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Ngày kỵ",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Mỗi sáng, báo nếu hôm nay hoặc ngày mai là ngày kỵ (Tam Nương, Nguyệt kỵ, Dương công kỵ nhật)"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
