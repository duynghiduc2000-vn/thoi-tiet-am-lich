package com.mrwind.vn

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
//  BẢN TIN SÁNG
//  Gom dữ liệu có sẵn của app thành một bản tin: việc cần làm hôm nay, hóa đơn đến hạn / quá hạn,
//  sự kiện hôm nay, mưa hôm nay, thuốc và thói quen hôm nay. Dùng cho: mục "Hôm nay cần biết và Bản tin sáng" (Trang chủ),
//  thông báo buổi sáng, và thẻ ảnh (lưu / chia sẻ).
// =====================================================================================

/** Một dòng của bản tin: [emoji] + [label] + nội dung [text]. */
data class MorningBriefRow(
    val emoji: String,
    val label: String,
    val text: String,
    /** true = dòng chỉ là câu "không có gì" (chưa có việc, không có hóa đơn...). Trang chủ giao diện gọn sẽ ẩn dòng này. */
    val empty: Boolean = false
)

data class MorningBrief(
    val todoTotal: Int,
    val todoPending: Int,
    val todoPreview: List<String>,
    val billsToday: List<BillItem>,
    val billsOverdue: List<BillItem>,
    /** Sự kiện hôm nay đã xếp theo giờ, ví dụ "09:00 Họp" hoặc "Cả ngày: Kỷ niệm". */
    val events: List<String>,
    val hasWeather: Boolean,
    /** Giờ bắt đầu có mưa (từ giờ hiện tại tới 22h), null = không mưa. */
    val rainHour: Int?,
    val rainMaxProb: Int,
    val rainThunder: Boolean,
    /** Tổng số liều thuốc hôm nay (mỗi giờ uống tính 1 liều). */
    val medTotal: Int = 0,
    /** Các liều chưa uống (chưa bỏ lỡ / bỏ qua), dạng "08:00 Tên thuốc", đã xếp theo giờ. */
    val medPending: List<String> = emptyList(),
    /** Tổng số thói quen có lịch hôm nay. */
    val habitTotal: Int = 0,
    /** Tên các thói quen hôm nay chưa xong. */
    val habitPending: List<String> = emptyList(),
    /** Số khoản chưa trả xong: người khác nợ mình / mình nợ. */
    val debtCollect: Int = 0,
    val debtPay: Int = 0,
    /** Câu chi tiết cho khoản đến hạn / quá hạn, chỉ hiện trong app (có tên và số tiền). */
    val debtDue: List<String> = emptyList(),
    /** Tên các danh sách cần đi chợ hôm nay và tổng số món còn lại của chúng. */
    val shopToday: List<String> = emptyList(),
    val shopLeft: Int = 0
) {
    /** true khi không có gì đáng báo: không việc chưa xong, không hóa đơn, không sự kiện, không mưa, không thuốc / thói quen chưa xong. */
    val isEmpty: Boolean
        get() = todoPending == 0 && billsToday.isEmpty() && billsOverdue.isEmpty() && events.isEmpty() && rainHour == null &&
            medPending.isEmpty() && habitPending.isEmpty() && debtDue.isEmpty() && shopToday.isEmpty()
}

object MorningBriefHelper {
    private const val KEY_ENABLED = "morning_brief_notify_enabled"
    private const val KEY_LAST_DATE = "morning_brief_last_date"
    private const val CHANNEL_ID = "morning_brief_channel"
    private const val NOTIFICATION_ID = 1006
    private const val PENDING_INTENT_CODE = 2052

    // Chỉ gửi trong khung buổi sáng (giờ Việt Nam): 05:00 - 11:59
    private const val MORNING_START_HOUR = 5
    private const val MORNING_END_HOUR = 12

    private const val RAIN_PROB_THRESHOLD = 60
    private const val RAIN_MM_THRESHOLD = 0.5

    private val VN: TimeZone get() = AppTz.local()

    private fun prefs(context: Context) = AppPrefs.backupPrefs(context)

    fun isNotifyEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setNotifyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).commit()
    }

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    // ------------------------------------------------------------------ dữ liệu

    fun build(context: Context): MorningBrief {
        // Việc hôm nay (đã gồm các việc lên lịch / lặp lại khớp hôm nay)
        val tasks = TodoHelper.ensureCurrentDayOrReset(context)
        val pending = tasks.filter { !it.isDone }
        val preview = pending.take(2).map { "${it.timeFormatted} ${it.title}" }

        // Hóa đơn chưa thanh toán: đến hạn hôm nay + quá hạn
        val todayKey = BillHelper.todayKey()
        val bills = BillHelper.loadAll(context).filter { !it.isSettled }
        val billsToday = bills.filter { BillHelper.daysBetween(todayKey, it.dueDate) == 0 }
        val billsOverdue = bills.filter { BillHelper.daysBetween(todayKey, it.dueDate) < 0 }

        // Sự kiện hôm nay
        val dayStart = Calendar.getInstance(VN).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayEnd = dayStart + 24L * 60 * 60 * 1000 - 1
        val occs = ManualEventHelper.loadAll(context)
            .flatMap { ManualEventHelper.occurrencesInRange(it, dayStart, dayEnd) }
            .sortedBy { if (it.event.allDay) Long.MIN_VALUE else it.startMillis }
        val events = occs.map { o ->
            val title = o.event.title.trim().ifEmpty { "Sự kiện" }
            if (o.event.allDay) {
                if (o.event.kind == "anniversary") "Kỷ niệm: $title" else "Cả ngày: $title"
            } else {
                val c = Calendar.getInstance(VN).apply { timeInMillis = o.startMillis }
                "${pad(c.get(Calendar.HOUR_OF_DAY))}:${pad(c.get(Calendar.MINUTE))} $title"
            }
        }

        // Mưa hôm nay (dự báo theo giờ đã lưu): từ giờ hiện tại (tối thiểu 5h) đến 22h
        val nowHour = Calendar.getInstance(AppTz.weather(context)).get(Calendar.HOUR_OF_DAY) // giờ tại địa điểm thời tiết
        val points = WeatherAlertHelper.parseHourly(context).filter { it.dateKey == AppTz.weatherTodayKey(context) }
        val rainFrom = maxOf(nowHour, 5)
        val rainy = points.filter {
            it.hour in rainFrom..22 &&
                (it.rainProb >= RAIN_PROB_THRESHOLD || it.precipMm >= RAIN_MM_THRESHOLD || it.weatherCode in 95..99)
        }

        // Thuốc và thói quen hôm nay (lấy từ cùng nguồn với tab "Thuốc và thói quen")
        val entries = try {
            MedHelper.todayEntries(context)
        } catch (_: Exception) {
            emptyList()
        }
        val meds = entries.filter { it.kind == MedHelper.KIND_MED }
        val medPending = meds
            .filter { !it.done && it.statusText != "Bỏ lỡ" && it.statusText != "Đã bỏ qua" }
            .map { "${pad(it.minute / 60)}:${pad(it.minute % 60)} ${it.title}" }
        val habits = entries.filter { it.kind == MedHelper.KIND_HABIT }
        val habitPending = habits.filter { !it.done }.map { it.title }

        // Sổ nợ và đi chợ
        val debts = DebtShopStore.debts(context).filter { !it.done }
        val debtDue = debts.mapNotNull { d ->
            val days = DebtShopStore.daysUntil(d.due) ?: return@mapNotNull null
            val money = LedgerStore.formatMoney(d.remaining)
            when {
                days == 0L && d.lent -> "Hôm nay ${d.name} đến hạn trả bạn $money"
                days == 0L -> "Hôm nay bạn đến hạn trả ${d.name} $money"
                days < 0L && d.lent -> "${d.name} quá hạn trả bạn ${-days} ngày: $money"
                days < 0L -> "Bạn quá hạn trả ${d.name} ${-days} ngày: $money"
                else -> null
            }
        }
        val todayShop = DebtShopStore.lists(context).filter { l ->
            l.date == LedgerStore.todayKey() && (l.items.isEmpty() || l.items.any { !it.done })
        }

        return MorningBrief(
            todoTotal = tasks.size,
            todoPending = pending.size,
            todoPreview = preview,
            billsToday = billsToday,
            billsOverdue = billsOverdue,
            events = events,
            hasWeather = points.isNotEmpty(),
            rainHour = rainy.firstOrNull()?.hour,
            rainMaxProb = rainy.maxOfOrNull { it.rainProb } ?: 0,
            rainThunder = rainy.any { it.weatherCode in 95..99 },
            medTotal = meds.size,
            medPending = medPending,
            habitTotal = habits.size,
            habitPending = habitPending,
            debtCollect = debts.count { it.lent },
            debtPay = debts.count { !it.lent },
            debtDue = debtDue,
            shopToday = todayShop.map { it.name },
            shopLeft = todayShop.sumOf { l -> l.items.count { !it.done } }
        )
    }

    // ------------------------------------------------------------------ chữ hiển thị

    private fun billText(b: MorningBrief): String {
        val parts = mutableListOf<String>()
        b.billsToday.forEach { parts += "${it.name} đến hạn hôm nay" }
        val todayKey = BillHelper.todayKey()
        b.billsOverdue.forEach { parts += "${it.name} quá hạn ${-BillHelper.daysBetween(todayKey, it.dueDate)} ngày" }
        return if (parts.isEmpty()) "Không có hóa đơn đến hạn" else parts.joinToString("; ")
    }

    private fun rainText(b: MorningBrief): String = when {
        !b.hasWeather -> "Chưa có dữ liệu dự báo"
        b.rainHour != null -> {
            val prob = if (b.rainMaxProb > 0) ", khả năng cao nhất khoảng ${b.rainMaxProb}%" else ""
            val thunder = if (b.rainThunder) ", có thể kèm dông" else ""
            "Có mưa từ ${b.rainHour}h$prob$thunder"
        }
        else -> "Hôm nay ít khả năng mưa"
    }

    private fun medText(b: MorningBrief): String = when {
        b.medTotal == 0 -> "Hôm nay không có lịch uống thuốc"
        b.medPending.isEmpty() -> "Đã xử lý hết ${b.medTotal} liều thuốc hôm nay"
        else -> "Còn ${b.medPending.size}/${b.medTotal} liều: " + b.medPending.take(3).joinToString("; ") +
            if (b.medPending.size > 3) " và ${b.medPending.size - 3} liều khác" else ""
    }

    private fun habitText(b: MorningBrief): String = when {
        b.habitTotal == 0 -> "Hôm nay chưa có thói quen nào"
        b.habitPending.isEmpty() -> "Đã hoàn thành hết ${b.habitTotal} thói quen"
        else -> "Còn ${b.habitPending.size}/${b.habitTotal}: " + b.habitPending.take(3).joinToString("; ") +
            if (b.habitPending.size > 3) " và ${b.habitPending.size - 3} thói quen khác" else ""
    }

    const val LABEL_DEBT = "Sổ nợ"
    const val LABEL_SHOP = "Đi chợ"

    /** Dòng Sổ nợ và Đi chợ, chỉ có khi có việc. Không ghi tên người, số tiền vì còn hiện ở màn hình khóa và thẻ ảnh. */
    private fun extraRows(b: MorningBrief): List<MorningBriefRow> {
        val out = mutableListOf<MorningBriefRow>()
        val debt = listOfNotNull(
            if (b.debtCollect > 0) "${b.debtCollect} khoản vay cần thu hồi" else null,
            if (b.debtPay > 0) "${b.debtPay} khoản vay cần trả" else null
        )
        if (debt.isNotEmpty()) out += MorningBriefRow("📒", LABEL_DEBT, "Bạn có " + debt.joinToString(" và "))
        if (b.shopToday.isNotEmpty()) {
            val more = if (b.shopToday.size > 1) " và ${b.shopToday.size - 1} danh sách khác" else ""
            out += MorningBriefRow("🛒", LABEL_SHOP, "Hôm nay bạn cần ${b.shopToday.first()}$more")
        }
        return out
    }

    /** Các dòng hiển thị trên Trang chủ, màn hình khóa và thẻ ảnh: 6 dòng cố định, thêm Sổ nợ / Đi chợ khi có. */
    fun rows(b: MorningBrief): List<MorningBriefRow> {
        val todo = when {
            b.todoTotal == 0 -> "Hôm nay chưa có việc nào trong danh sách"
            b.todoPending == 0 -> "Đã hoàn thành hết ${b.todoTotal} việc"
            else -> "Còn ${b.todoPending}/${b.todoTotal} việc: " + b.todoPreview.joinToString("; ")
        }
        val events = if (b.events.isEmpty()) "Hôm nay không có sự kiện" else b.events.take(3).joinToString("; ") +
            if (b.events.size > 3) " và ${b.events.size - 3} sự kiện khác" else ""
        return listOf(
            MorningBriefRow("✅", "Việc cần làm", todo, empty = b.todoTotal == 0),
            MorningBriefRow("🧾", "Hóa đơn", billText(b), empty = b.billsToday.isEmpty() && b.billsOverdue.isEmpty()),
            MorningBriefRow("📌", "Sự kiện", events, empty = b.events.isEmpty()),
            MorningBriefRow("☔", "Mưa hôm nay", rainText(b), empty = !b.hasWeather || b.rainHour == null),
            MorningBriefRow("💊", "Thuốc", medText(b), empty = b.medTotal == 0),
            MorningBriefRow("🌱", "Thói quen", habitText(b), empty = b.habitTotal == 0)
        ) + extraRows(b)
    }

    /** Dòng ngắn cho thông báo, ví dụ "Hôm nay 3 việc, 1 hóa đơn đến hạn, 15h có mưa". Null nếu không có gì để báo. */
    fun summary(b: MorningBrief): String? {
        val parts = mutableListOf<String>()
        if (b.todoPending > 0) parts += "${b.todoPending} việc"
        if (b.billsToday.isNotEmpty()) parts += "${b.billsToday.size} hóa đơn đến hạn"
        if (b.billsOverdue.isNotEmpty()) parts += "${b.billsOverdue.size} hóa đơn quá hạn"
        if (b.events.isNotEmpty()) parts += "${b.events.size} sự kiện"
        if (b.rainHour != null) parts += "${b.rainHour}h có mưa"
        if (b.medPending.isNotEmpty()) parts += "${b.medPending.size} liều thuốc"
        if (b.habitPending.isNotEmpty()) parts += "${b.habitPending.size} thói quen"
        return if (parts.isEmpty()) null else "Hôm nay " + parts.joinToString(", ")
    }

    /** Dữ liệu thẻ ảnh "Bản tin sáng". */
    fun toCardData(brief: MorningBrief, solarLabel: String, location: String): MorningBriefCardData =
        MorningBriefCardData(
            solarLabel = solarLabel,
            location = location,
            summaryLine = summary(brief)
                ?: if (extraRows(brief).isEmpty()) "Hôm nay chưa có gì cần nhắc" else "Đừng quên các mục dưới đây",
            rows = rows(brief).map { "${it.emoji} ${it.label}" to it.text }
        )

    // ------------------------------------------------------------------ thông báo

    private fun createChannelIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, "Bản tin sáng", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Thông báo buổi sáng: việc cần làm, hóa đơn đến hạn, sự kiện, mưa, thuốc và thói quen hôm nay"
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Gửi bản tin sáng, tối đa 1 lần/ngày, chỉ trong khung 05:00 - 11:59. Không có gì để báo thì không gửi
     * (và không đánh dấu đã gửi, nên nếu sau đó có thêm việc trong buổi sáng thì vẫn gửi được).
     */
    fun notifyOncePerDay(context: Context) {
        if (!isNotifyEnabled(context)) return
        val hour = Calendar.getInstance(VN).get(Calendar.HOUR_OF_DAY)
        if (hour < MORNING_START_HOUR || hour >= MORNING_END_HOUR) return

        val key = BirthdayHelper.todayDateKey()
        if (prefs(context).getString(KEY_LAST_DATE, "") == key) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val brief = build(context)
        val text = summary(brief) ?: return

        createChannelIfNeeded(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            PENDING_INTENT_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Sổ nợ và đi chợ có lời nhắc 08:00 riêng nên không lặp lại trong thông báo này
        val details = rows(brief).take(6).joinToString("\n") { "${it.emoji} ${it.label}: ${it.text}" }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("Bản tin sáng")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n\n$details"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            prefs(context).edit().putString(KEY_LAST_DATE, key).commit()
        } catch (_: SecurityException) {
        }
    }
}

/** Hộp chọn loại thẻ khi bấm "Lưu thẻ" / "Chia sẻ thẻ": 0 = Hôm nay cần biết, 1 = Bản tin sáng. */
@Composable
internal fun TodayCardKindDialog(
    palette: AdaptivePalette,
    accent: Color,
    title: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassDialog(palette = palette, onDismissRequest = onDismiss) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = palette.popupTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Chọn loại thẻ",
                fontSize = 13.sp,
                color = palette.popupTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPillButton(
                    onClick = { onPick(0) },
                    accentColor = accent,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Hôm nay cần biết", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                GlassPillButton(
                    onClick = { onPick(1) },
                    accentColor = accent,
                    palette = palette,
                    style = GlassPillStyle.SOFT,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Bản tin sáng", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                GlassPillButton(
                    onClick = onDismiss,
                    accentColor = accent,
                    palette = palette,
                    style = GlassPillStyle.GLASS,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Text("Hủy", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
