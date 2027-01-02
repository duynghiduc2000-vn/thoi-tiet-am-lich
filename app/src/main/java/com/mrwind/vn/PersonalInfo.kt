package com.mrwind.vn

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.TimeZone

/**
 * Thông tin cá nhân của người dùng (Cài đặt > Thông tin cá nhân).
 * Lưu trong SharedPreferences riêng, được sao lưu cùng file sao lưu chính (xem BackupHelper).
 */
data class PersonalInfo(
    val lastName: String,
    val middleName: String,
    val firstName: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val isMale: Boolean,
    val hobbies: String,
    val bio: String,
    /** Mã QR ngân hàng (VietQR): mã BIN, số tài khoản, tên chủ tài khoản. Trống cả ba = không có QR. */
    val bankBin: String = "",
    val bankAccount: String = "",
    val bankHolder: String = "",
    /** Đã kết hôn (false = độc thân). */
    val married: Boolean = false,
    /** Số con: 0 (chưa có con), 1 hoặc 2. */
    val children: Int = 0,
    /** Giới tính con. 1 con: 0 = Nam, 1 = Nữ. 2 con: 0 = 2 Nam, 1 = 2 Nữ, 2 = 1 Nam 1 Nữ. */
    val childGender: Int = 0
) {
    /** Họ tên đầy đủ: Họ + Tên đệm + Tên (bỏ phần trống). */
    val fullName: String
        get() = listOf(lastName, middleName, firstName).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
}

object PersonalInfoStore {
    private const val PREFS = "personal_info_prefs"
    private const val K_SAVED = "saved"
    private const val K_LAST = "last_name"
    private const val K_MIDDLE = "middle_name"
    private const val K_FIRST = "first_name"
    private const val K_DAY = "birth_day"
    private const val K_MONTH = "birth_month"
    private const val K_YEAR = "birth_year"
    private const val K_MALE = "is_male"
    private const val K_HOBBIES = "hobbies"
    private const val K_BIO = "bio"
    private const val K_BANK_BIN = "bank_bin"
    private const val K_BANK_ACC = "bank_account"
    private const val K_BANK_HOLDER = "bank_holder"

    // Mốc chống lặp (pop-up / thông báo chỉ 1 lần trong ngày sinh nhật). Không đưa vào file sao lưu.
    private const val K_POPUP_DATE = "last_popup_date"
    private const val K_NOTIFY_DATE = "last_notify_date"

    private const val K_MARRIED = "married"
    private const val K_CHILDREN = "children"
    private const val K_CHILD_GENDER = "child_gender"

    const val MAX_CHILDREN = 2
    const val MAX_NAME = 30
    const val MAX_HOBBIES = 100
    const val MAX_BIO = 300

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Kiểm tra + làm sạch dữ liệu. Trả về null nếu không hợp lệ (thiếu tên, ngày sinh sai...). */
    fun sanitize(
        lastName: String,
        middleName: String,
        firstName: String,
        day: Int,
        month: Int,
        year: Int,
        isMale: Boolean,
        hobbies: String,
        bio: String,
        bankBin: String = "",
        bankAccount: String = "",
        bankHolder: String = "",
        married: Boolean = false,
        children: Int = 0,
        childGender: Int = 0
    ): PersonalInfo? {
        val first = firstName.trim().take(MAX_NAME)
        if (first.isEmpty()) return null
        if (year !in 1900..2200 || month !in 1..12 || day !in 1..31) return null
        try {
            Calendar.getInstance().apply {
                clear()
                isLenient = false
                set(year, month - 1, day)
                timeInMillis // ném lỗi nếu ngày không tồn tại (vd 31/02)
            }
        } catch (_: Exception) {
            return null
        }
        // QR ngân hàng: chỉ giữ khi đủ + hợp lệ cả ba, ngược lại bỏ hết
        val bank = BankQr.sanitize(bankBin, bankAccount, bankHolder)
        val kids = children.coerceIn(0, MAX_CHILDREN)
        return PersonalInfo(
            lastName = lastName.trim().take(MAX_NAME),
            middleName = middleName.trim().take(MAX_NAME),
            firstName = first,
            day = day,
            month = month,
            year = year,
            isMale = isMale,
            hobbies = hobbies.trim().take(MAX_HOBBIES),
            bio = bio.trim().take(MAX_BIO),
            bankBin = bank?.first ?: "",
            bankAccount = bank?.second ?: "",
            bankHolder = bank?.third ?: "",
            married = married,
            children = kids,
            childGender = if (kids == 0) 0 else childGender.coerceIn(0, childGenderLabels(kids).lastIndex)
        )
    }

    /** Các lựa chọn giới tính con theo số con. */
    fun childGenderLabels(children: Int): List<String> = when (children) {
        1 -> listOf("1 Nam", "1 Nữ")
        2 -> listOf("2 Nam", "2 Nữ", "1 Nam, 1 Nữ")
        else -> emptyList()
    }

    /** Thông tin đã LƯU (khóa). null = chưa lưu lần nào. */
    fun load(context: Context): PersonalInfo? {
        return try {
            val p = prefs(context)
            if (!p.getBoolean(K_SAVED, false)) return null
            sanitize(
                lastName = p.getString(K_LAST, "") ?: "",
                middleName = p.getString(K_MIDDLE, "") ?: "",
                firstName = p.getString(K_FIRST, "") ?: "",
                day = p.getInt(K_DAY, 0),
                month = p.getInt(K_MONTH, 0),
                year = p.getInt(K_YEAR, 0),
                isMale = p.getBoolean(K_MALE, true),
                hobbies = p.getString(K_HOBBIES, "") ?: "",
                bio = p.getString(K_BIO, "") ?: "",
                bankBin = p.getString(K_BANK_BIN, "") ?: "",
                bankAccount = p.getString(K_BANK_ACC, "") ?: "",
                bankHolder = p.getString(K_BANK_HOLDER, "") ?: "",
                married = p.getBoolean(K_MARRIED, false),
                children = p.getInt(K_CHILDREN, 0),
                childGender = p.getInt(K_CHILD_GENDER, 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, info: PersonalInfo) {
        try {
            prefs(context).edit()
                .putBoolean(K_SAVED, true)
                .putString(K_LAST, info.lastName)
                .putString(K_MIDDLE, info.middleName)
                .putString(K_FIRST, info.firstName)
                .putInt(K_DAY, info.day)
                .putInt(K_MONTH, info.month)
                .putInt(K_YEAR, info.year)
                .putBoolean(K_MALE, info.isMale)
                .putString(K_HOBBIES, info.hobbies)
                .putString(K_BIO, info.bio)
                .putString(K_BANK_BIN, info.bankBin)
                .putString(K_BANK_ACC, info.bankAccount)
                .putString(K_BANK_HOLDER, info.bankHolder)
                .putBoolean(K_MARRIED, info.married)
                .putInt(K_CHILDREN, info.children)
                .putInt(K_CHILD_GENDER, info.childGender)
                .commit()
            refreshQrWidgets(context)
            WidgetGreeting.refresh(context)
        } catch (_: Exception) {
        }
    }

    /** Xóa thông tin (giữ nguyên mốc chống lặp). Dùng khi khôi phục từ file không có mục này. */
    fun clear(context: Context) {
        try {
            prefs(context).edit()
                .remove(K_SAVED).remove(K_LAST).remove(K_MIDDLE).remove(K_FIRST)
                .remove(K_DAY).remove(K_MONTH).remove(K_YEAR).remove(K_MALE)
                .remove(K_HOBBIES).remove(K_BIO)
                .remove(K_BANK_BIN).remove(K_BANK_ACC).remove(K_BANK_HOLDER)
                .remove(K_MARRIED).remove(K_CHILDREN).remove(K_CHILD_GENDER)
                .commit()
            refreshQrWidgets(context)
            WidgetGreeting.refresh(context)
        } catch (_: Exception) {
        }
    }

    /** Vẽ lại widget Mã QR (nếu có trên màn hình) để mã và thông tin ngân hàng khớp dữ liệu vừa lưu / xóa. */
    private fun refreshQrWidgets(context: Context) {
        try {
            val app = context.applicationContext
            val ids = android.appwidget.AppWidgetManager.getInstance(app)
                .getAppWidgetIds(android.content.ComponentName(app, WidgetStyle.QR_CODE.providerClass))
            if (ids.isNotEmpty()) {
                android.appwidget.AppWidgetManager.getInstance(app)
                    .gatedUpdate(ids, WidgetStyle.QR_CODE.renderer.build(app))
            }
            val ids2 = android.appwidget.AppWidgetManager.getInstance(app)
                .getAppWidgetIds(android.content.ComponentName(app, QrCode2x2Widget::class.java))
            if (ids2.isNotEmpty()) {
                android.appwidget.AppWidgetManager.getInstance(app)
                    .gatedUpdate(ids2, QrCodeRenderer.buildCompact(app))
            }
            // Widget Đi cày: người nhà trong tranh theo thông tin vừa lưu / xóa
            val ids3 = android.appwidget.AppWidgetManager.getInstance(app)
                .getAppWidgetIds(android.content.ComponentName(app, WidgetStyle.DI_CAY.providerClass))
            if (ids3.isNotEmpty()) {
                android.appwidget.AppWidgetManager.getInstance(app)
                    .gatedUpdate(ids3, WidgetStyle.DI_CAY.renderer.build(app))
            }
        } catch (_: Throwable) {
        }
    }

    fun getLastPopupDate(context: Context): String = prefs(context).getString(K_POPUP_DATE, "") ?: ""
    fun setLastPopupDate(context: Context, value: String) {
        prefs(context).edit().putString(K_POPUP_DATE, value).commit()
    }

    fun getLastNotifyDate(context: Context): String = prefs(context).getString(K_NOTIFY_DATE, "") ?: ""
    fun setLastNotifyDate(context: Context, value: String) {
        prefs(context).edit().putString(K_NOTIFY_DATE, value).commit()
    }
}

/** Pop-up + thông báo chúc mừng sinh nhật của CHÍNH người dùng (mỗi thứ chỉ 1 lần trong ngày sinh nhật). */
object PersonalInfoHelper {
    private const val CHANNEL_ID = "personal_birthday_channel"
    private const val NOTIFICATION_ID = 1201
    private const val REQUEST_CODE = 2040
    private val VN_TZ: TimeZone get() = AppTz.local()

    fun isBirthdayToday(info: PersonalInfo): Boolean {
        val cal = trueCalendar(VN_TZ)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        val y = cal.get(Calendar.YEAR)
        if (info.day == d && info.month == m) return true
        // Sinh ngày 29/2: năm không nhuận thì chúc vào 28/2
        val leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
        return info.day == 29 && info.month == 2 && !leap && d == 28 && m == 2
    }

    fun greetingTitle(info: PersonalInfo) = "Chúc mừng sinh nhật ${info.firstName}!"
    fun greetingBody(info: PersonalInfo) = "Chúc ${info.firstName} tuổi mới tràn đầy niềm vui!"

    /** Hôm nay là sinh nhật người dùng và pop-up hôm nay chưa được hiện. */
    fun shouldShowPopupToday(context: Context): Boolean {
        val info = PersonalInfoStore.load(context) ?: return false
        return isBirthdayToday(info) &&
            PersonalInfoStore.getLastPopupDate(context) != BirthdayHelper.todayDateKey()
    }

    /** Ghi nhận pop-up đã hiện hôm nay (để không hiện lại dù mở app nhiều lần). */
    fun markPopupShownToday(context: Context) {
        PersonalInfoStore.setLastPopupDate(context, BirthdayHelper.todayDateKey())
    }

    fun cancelNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun notifyBirthdayOncePerDay(context: Context) {
        val info = PersonalInfoStore.load(context) ?: return
        if (!isBirthdayToday(info)) return
        val today = BirthdayHelper.todayDateKey()
        if (PersonalInfoStore.getLastNotifyDate(context) == today) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Chúc mừng sinh nhật bạn",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Lời chúc mừng sinh nhật gửi đến bạn (1 lần trong ngày sinh nhật)" }
            )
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
        val body = greetingBody(info)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(greetingTitle(info))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            PersonalInfoStore.setLastNotifyDate(context, today)
        } catch (_: SecurityException) {
        }
    }
}

/** Nội dung pop-up chúc mừng sinh nhật (đặt bên trong AnimatedPopupOverlay). */
@Composable
internal fun PersonalBirthdayPopupContent(
    info: PersonalInfo,
    solarToday: String,
    palette: AdaptivePalette,
    accent: Color,
    onOk: () -> Unit
) {
    LiquidGlassPopupSurface(palette = palette) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(22.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.5.dp, accent.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(
                    Icons.Default.Cake,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                PersonalInfoHelper.greetingTitle(info),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                color = accent.copy(alpha = 0.18f)
            ) {
                Text(
                    solarToday,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            GlassInputCard(
                palette = palette,
                accentColor = accent,
                cornerRadius = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    PersonalInfoHelper.greetingBody(info),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.popupTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            GlassPopupFilledButton(
                palette = palette,
                onClick = onOk,
                cornerRadius = 16.dp,
                containerColor = accent,
                contentColor = palette.onAccentText,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Thẻ "Thông tin cá nhân" trong tab Cài đặt (nằm trên "Màu chủ đề"). */
@Composable
internal fun PersonalInfoSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    /** Gọi sau khi lưu thành công (để hiện pop-up / thông báo ngay nếu hôm nay là sinh nhật). */
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var saved by remember { mutableStateOf(PersonalInfoStore.load(context)) }
    // Chưa lưu lần nào -> đang nhập; đã lưu -> khóa cho tới khi bấm "Sửa"
    var editing by remember { mutableStateOf(saved == null) }
    val locked = !editing

    var lastName by remember { mutableStateOf(saved?.lastName ?: "") }
    var middleName by remember { mutableStateOf(saved?.middleName ?: "") }
    var firstName by remember { mutableStateOf(saved?.firstName ?: "") }
    var day by remember { mutableStateOf(saved?.day ?: 0) }
    var month by remember { mutableStateOf(saved?.month ?: 0) }
    var year by remember { mutableStateOf(saved?.year ?: 0) }
    var gender by remember { mutableStateOf<AuspiciousGender?>(saved?.let { if (it.isMale) AuspiciousGender.MALE else AuspiciousGender.FEMALE }) }
    var hobbies by remember { mutableStateOf(saved?.hobbies ?: "") }
    var bio by remember { mutableStateOf(saved?.bio ?: "") }
    var bankBin by remember { mutableStateOf(saved?.bankBin ?: "") }
    var bankAccount by remember { mutableStateOf(saved?.bankAccount ?: "") }
    var bankHolder by remember { mutableStateOf(saved?.bankHolder ?: "") }
    var married by remember { mutableStateOf(saved?.married ?: false) }
    var children by remember { mutableStateOf(saved?.children ?: 0) }
    var childGender by remember { mutableStateOf(saved?.childGender ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }
    // Ngày sinh nhập bằng 3 ô: ngày / tháng / năm (giữ chuỗi để gõ dở không bị mất số 0)
    var dayText by remember { mutableStateOf(if (saved != null && (saved?.day ?: 0) > 0) saved!!.day.toString() else "") }
    var monthText by remember { mutableStateOf(if (saved != null && (saved?.month ?: 0) > 0) saved!!.month.toString() else "") }
    var yearText by remember { mutableStateOf(if (saved != null && (saved?.year ?: 0) > 0) saved!!.year.toString() else "") }
    val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val hasDate = day in 1..31 && month in 1..12 && year in 1900..2200
    val nameKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

    CollapsibleSectionCard(
        title = "Thông tin cá nhân",
        badgeText = saved?.firstName?.takeIf { it.isNotBlank() } ?: "Chưa nhập",
        accentColor = accentColor,
        palette = palette,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (locked) "Thông tin đã được lưu. Bấm \"Sửa\" nếu bạn muốn thay đổi."
                else "Nhập thông tin của bạn một lần. Đến ngày sinh nhật, ứng dụng sẽ gửi lời chúc mừng.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            // ----- Họ và tên -----
            Text("Họ và tên", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassInputField(
                    value = lastName,
                    onValueChange = { lastName = it.take(PersonalInfoStore.MAX_NAME); error = null },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = nameKeyboard,
                    label = { Text("Họ", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f)
                )
                GlassInputField(
                    value = middleName,
                    onValueChange = { middleName = it.take(PersonalInfoStore.MAX_NAME); error = null },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = nameKeyboard,
                    label = { Text("Tên đệm", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1.1f)
                )
                GlassInputField(
                    value = firstName,
                    onValueChange = { firstName = it.take(PersonalInfoStore.MAX_NAME); error = null },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = nameKeyboard,
                    label = { Text("Tên", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f)
                )
            }

            // ----- Ngày tháng năm sinh -----
            Text("Ngày tháng năm sinh", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassInputField(
                    value = dayText,
                    onValueChange = {
                        dayText = it.filter { c -> c.isDigit() }.take(2)
                        day = dayText.toIntOrNull() ?: 0
                        error = null
                    },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = numberKeyboard,
                    label = { Text("Ngày", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f)
                )
                GlassInputField(
                    value = monthText,
                    onValueChange = {
                        monthText = it.filter { c -> c.isDigit() }.take(2)
                        month = monthText.toIntOrNull() ?: 0
                        error = null
                    },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = numberKeyboard,
                    label = { Text("Tháng", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f)
                )
                GlassInputField(
                    value = yearText,
                    onValueChange = {
                        yearText = it.filter { c -> c.isDigit() }.take(4)
                        year = yearText.toIntOrNull() ?: 0
                        error = null
                    },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !locked,
                    singleLine = true,
                    keyboardOptions = numberKeyboard,
                    label = { Text("Năm", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1.4f)
                )
            }

            // ----- Giới tính -----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Giới tính", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(AuspiciousGender.MALE, AuspiciousGender.FEMALE).forEach { g ->
                        val isSel = gender == g
                        val iconTint = if (isSel) palette.onAccentText else accentColor
                        GlassPillButton(
                            onClick = {
                                if (!locked) {
                                    gender = g
                                    error = null
                                }
                            },
                            accentColor = accentColor,
                            palette = palette,
                            style = if (isSel) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(0.dp),
                            labelTextStyle = false,
                            modifier = Modifier.size(46.dp)
                        ) {
                            GenderSymbolIcon(
                                gender = g,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // ----- Tình trạng hôn nhân, con cái: bấm để đổi -----
            CycleRow(
                title = "Tình trạng hôn nhân",
                value = if (married) "Đã kết hôn" else "Độc thân",
                accentColor = accentColor,
                palette = palette,
                onClick = { if (!locked) { married = !married; error = null } }
            )
            CycleRow(
                title = "Con cái",
                value = if (children == 0) "Chưa có con" else "$children con",
                accentColor = accentColor,
                palette = palette,
                onClick = {
                    if (!locked) {
                        children = (children + 1) % (PersonalInfoStore.MAX_CHILDREN + 1)
                        childGender = 0
                        error = null
                    }
                }
            )
            if (children > 0) {
                val labels = PersonalInfoStore.childGenderLabels(children)
                CycleRow(
                    title = "Giới tính con",
                    value = labels[childGender.coerceIn(0, labels.lastIndex)],
                    accentColor = accentColor,
                    palette = palette,
                    onClick = {
                        if (!locked) {
                            childGender = (childGender + 1) % labels.size
                            error = null
                        }
                    }
                )
            }

            // ----- Sở thích -----
            GlassInputField(
                value = hobbies,
                onValueChange = { hobbies = it.take(PersonalInfoStore.MAX_HOBBIES); error = null },
                accentColor = accentColor,
                palette = palette,
                enabled = !locked,
                minLines = 2,
                maxLines = 4,
                label = { Text("Sở thích") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${hobbies.length}/${PersonalInfoStore.MAX_HOBBIES}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            // ----- Mô tả ngắn về bạn -----
            GlassInputField(
                value = bio,
                onValueChange = { bio = it.take(PersonalInfoStore.MAX_BIO); error = null },
                accentColor = accentColor,
                palette = palette,
                enabled = !locked,
                minLines = 4,
                maxLines = 8,
                label = { Text("Mô tả ngắn về bạn") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${bio.length}/${PersonalInfoStore.MAX_BIO}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            // ----- Tạo mã QR ngân hàng: đang sửa -> 3 ô nhập; đã lưu -> mã QR + tên ngân hàng, STK, tên chủ tài khoản -----
            if (!locked) {
                Text("Tạo mã QR ngân hàng", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    "Không bắt buộc. Để trống cả ba ô thì sẽ không có mã QR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                BankQrEditor(
                    bankBin = bankBin,
                    onBankBin = { bankBin = it; error = null },
                    account = bankAccount,
                    onAccount = { bankAccount = it; error = null },
                    holder = bankHolder,
                    onHolder = { bankHolder = it; error = null },
                    accentColor = accentColor,
                    palette = palette
                )
            } else if (saved != null && saved!!.bankBin.isNotEmpty()) {
                Text("Mã QR ngân hàng", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                BankQrDisplay(
                    bankBin = saved!!.bankBin,
                    account = saved!!.bankAccount,
                    holder = saved!!.bankHolder,
                    accentColor = accentColor,
                    palette = palette
                )
            }

            if (error != null) {
                Text(
                    error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // ----- Nút Lưu / Sửa -----
            if (locked) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassPillButton(
                        onClick = {
                            editing = true
                            error = null
                        },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.GLASS,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Sửa", fontWeight = FontWeight.Bold)
                    }
                    GlassPillButton(
                        onClick = { showDeleteConfirm = true },
                        accentColor = MaterialTheme.colorScheme.error,
                        palette = palette,
                        style = GlassPillStyle.GLASS,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Xóa", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                GlassPillButton(
                    onClick = {
                        val g = gender
                        when {
                            firstName.isBlank() -> error = "Vui lòng nhập tên của bạn."
                            !hasDate -> error = "Vui lòng nhập đủ ngày, tháng, năm sinh (năm gồm 4 chữ số)."
                            isFutureBirth(day, month, year) -> error = "Ngày sinh không được ở tương lai."
                            g == null -> error = "Vui lòng chọn giới tính."
                            // QR ngân hàng: để trống cả ba hoặc điền đủ và hợp lệ
                            (bankBin.isNotEmpty() || bankAccount.isNotEmpty() || bankHolder.isNotBlank()) &&
                                BankQr.sanitize(bankBin, bankAccount, bankHolder) == null ->
                                error = "Mã QR ngân hàng: hãy chọn ngân hàng, nhập số tài khoản (6-19 số) và tên chủ tài khoản, hoặc để trống cả ba ô."
                            else -> {
                                val info = PersonalInfoStore.sanitize(
                                    lastName, middleName, firstName, day, month, year,
                                    g == AuspiciousGender.MALE, hobbies, bio,
                                    bankBin, bankAccount, bankHolder,
                                    married, children, childGender
                                )
                                if (info == null) {
                                    error = "Ngày tháng năm sinh không hợp lệ."
                                } else {
                                    PersonalInfoStore.save(context, info)
                                    saved = info
                                    lastName = info.lastName
                                    middleName = info.middleName
                                    firstName = info.firstName
                                    hobbies = info.hobbies
                                    bio = info.bio
                                    bankBin = info.bankBin
                                    bankAccount = info.bankAccount
                                    bankHolder = info.bankHolder
                                    error = null
                                    editing = false
                                    focusManager.clearFocus()
                                    onSaved()
                                }
                            }
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold)
                }
            }

            Text(
                "Thông tin chỉ lưu trữ trên máy và trong file sao lưu. Hãy giữ thông tin cá nhân cẩn thận nhé!",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassDialog(palette = palette, onDismissRequest = { showDeleteConfirm = false }) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(22.dp)
            ) {
                Text(
                    "Xóa thông tin cá nhân?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.popupTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Toàn bộ thông tin trong mục này sẽ bị xóa khỏi máy và không thể hoàn tác. Bạn sẽ không nhận lời chúc sinh nhật nữa. File sao lưu đã tạo trước đó (nếu có) không bị ảnh hưởng.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.popupTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassPillButton(
                        onClick = { showDeleteConfirm = false },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.GLASS,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Hủy", fontWeight = FontWeight.Bold)
                    }
                    GlassPillButton(
                        onClick = {
                            PersonalInfoStore.clear(context)
                            PersonalInfoHelper.cancelNotification(context)
                            saved = null
                            lastName = ""
                            middleName = ""
                            firstName = ""
                            day = 0
                            month = 0
                            year = 0
                            dayText = ""
                            monthText = ""
                            yearText = ""
                            gender = null
                            hobbies = ""
                            bio = ""
                            bankBin = ""
                            bankAccount = ""
                            bankHolder = ""
                            married = false
                            children = 0
                            childGender = 0
                            error = null
                            editing = true
                            showDeleteConfirm = false
                        },
                        accentColor = MaterialTheme.colorScheme.error,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Xóa", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Một dòng: tên mục bên trái, nút bên phải; bấm nút để chuyển sang lựa chọn kế tiếp. */
@Composable
private fun CycleRow(
    title: String,
    value: String,
    accentColor: Color,
    palette: AdaptivePalette,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        GlassPillButton(
            onClick = onClick,
            accentColor = accentColor,
            palette = palette,
            style = GlassPillStyle.GLASS,
            cornerRadius = 14.dp,
            modifier = Modifier
                .width(150.dp)
                .height(46.dp)
        ) {
            Text("$value ⇄", fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** true nếu ngày sinh nằm sau hôm nay (giờ Việt Nam). */
private fun isFutureBirth(day: Int, month: Int, year: Int): Boolean {
    val t = trueCalendar(AppTz.local())
    val key = year * 10000 + month * 100 + day
    val todayKey = t.get(Calendar.YEAR) * 10000 + (t.get(Calendar.MONTH) + 1) * 100 + t.get(Calendar.DAY_OF_MONTH)
    return key > todayKey
}
