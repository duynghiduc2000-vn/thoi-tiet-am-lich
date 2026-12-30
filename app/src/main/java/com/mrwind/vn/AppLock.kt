package com.mrwind.vn

import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaDrm
import android.net.Uri
import android.os.SystemClock
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.provider.Settings
import android.util.Base64
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.launch

class LockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLock.app = this
    }
}

object AppLock {
    lateinit var app: Context

    private const val PUBLIC_KEY =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtkS2FuPYYZ2Un84RZv9spb5j2lHLb9amwAR2qEtfkjoO01cTZv+npuYcijbhzXCxNHUXndlM+r346l1GLHdFfg=="
    private const val PREFS = "app_lock"
    private const val KEY = "code"
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    // Gói cơ bản ban đầu: 24 giờ không cần mã, không có widget và thông tin màn hình khóa
    private const val BASIC_KEY = "basic_start"
    private const val BASIC_DURATION = 24L * 60 * 60 * 1000
    // 30/12/2026 00:00 giờ Việt Nam: máy cài trước mốc này tính 24 giờ từ lần đầu mở bản mới
    private const val BASIC_SINCE = 1_798_563_600_000L

    @Volatile private var until = 0L

    // Giờ mạng trừ đi thời gian máy đã chạy; null khi chưa lấy được giờ mạng
    @Volatile private var netBase: Long? = null

    // Có giờ mạng thì dùng giờ mạng, không thì lấy mốc lớn nhất từng thấy để chặn chỉnh lùi giờ
    private fun now(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seen = prefs.getLong("seen", 0L)
        val time = TrueTime.now().takeIf { TrueTime.synced }
            ?: netBase?.let { it + SystemClock.elapsedRealtime() }
            ?: maxOf(System.currentTimeMillis(), seen)
        if (kotlin.math.abs(time - seen) > 60_000) prefs.edit().putLong("seen", time).apply()
        return time
    }

    /** Gọi ở luồng nền. */
    fun syncTime() {
        if (netBase != null) return
        try {
            val http = URL("https://www.google.com").openConnection() as HttpURLConnection
            http.requestMethod = "HEAD"
            http.connectTimeout = 8_000
            http.readTimeout = 8_000
            http.useCaches = false
            http.connect()
            if (http.date > 0) netBase = http.date - SystemClock.elapsedRealtime()
            http.disconnect()
        } catch (_: Exception) {
        }
    }

    fun isLimited(context: Context) = '.' in savedCode(context)

    // Mốc bắt đầu gói cơ bản: theo ngày cài (xóa dữ liệu app vẫn giữ nguyên)
    private fun basicStart(context: Context, now: Long): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var start = prefs.getLong(BASIC_KEY, 0L)
        if (start == 0L) {
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            start = if (installed >= BASIC_SINCE && installed <= now) installed else now
            prefs.edit().putLong(BASIC_KEY, start).apply()
        } else if (start > now + 5 * 60_000L) {
            // Giờ máy lúc cài bị chỉnh tới tương lai
            start = now
            prefs.edit().putLong(BASIC_KEY, start).apply()
        }
        return start
    }

    /** Đang trong gói cơ bản ban đầu: máy chưa nhập mã nào và chưa quá 24 giờ. */
    fun isBasic(context: Context): Boolean {
        if (savedCode(context).isNotEmpty()) return false
        val now = now(context)
        return now - basicStart(context, now) < BASIC_DURATION
    }

    private const val WELCOME_KEY = "basic_welcome_shown"

    /** Pop-up chào gói cơ bản, chỉ hiện đến khi người dùng đóng lần đầu. */
    fun shouldWelcome(context: Context) = isBasic(context) &&
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(WELCOME_KEY, false)

    fun markWelcomed(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(WELCOME_KEY, true).apply()

    /** Được vào app. Widget và màn hình khóa vẫn chỉ dựa vào [isUnlocked]. */
    fun canEnter(context: Context) = isUnlocked(context) || isBasic(context)

    @Volatile private var cachedId: String? = null

    // Mã Widevine thường giữ nguyên sau khi khôi phục cài đặt gốc
    private fun widevineId(): ByteArray? = try {
        val drm = MediaDrm(UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L))
        try {
            drm.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID)
        } finally {
            @Suppress("DEPRECATION")
            drm.release()
        }
    } catch (_: Exception) {
        null
    }

    private fun machineId(context: Context): String = cachedId ?: run {
        // Máy không có Widevine thì dùng ANDROID_ID
        val raw = widevineId() ?: Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ANDROID_ID
        ).orEmpty().toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(raw)
        return (0 until 12).map { ALPHABET[(hash[it].toInt() and 0xFF) % ALPHABET.length] }.joinToString("").also { cachedId = it }
    }

    fun displayId(context: Context) = machineId(context).chunked(4).joinToString("-")

    // Trả về thời điểm hết hạn (ms) của mã; 0 nếu mã sai
    private fun expiryOf(context: Context, code: String): Long = try {
        val clean = code.filterNot { it.isWhitespace() }
        val expiry = if ('.' in clean) clean.substringBefore('.').toLong() else null
        val message = if (expiry == null) "TTAL1:${machineId(context)}" else "TTAL2:${machineId(context)}:$expiry"
        val key = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(message.toByteArray())
            if (!verify(Base64.decode(clean.substringAfter('.'), Base64.DEFAULT))) 0L
            else expiry?.times(1000) ?: Long.MAX_VALUE
        }
    } catch (_: Exception) {
        0L
    }

    fun savedCode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun isUnlocked(context: Context): Boolean {
        if (until == 0L) until = expiryOf(context, savedCode(context))
        return until == Long.MAX_VALUE || now(context) < until
    }

    fun unlock(context: Context, code: String): Boolean {
        val expiry = expiryOf(context, code)
        if (expiry == 0L || (expiry != Long.MAX_VALUE && now(context) >= expiry)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, code.filterNot { it.isWhitespace() }).apply()
        until = expiry
        return true
    }

    fun codeFromBackup(context: Context, uri: Uri): String = try {
        context.contentResolver.openInputStream(uri)!!.use { input ->
            val bytes = ByteArray(2 * 1024 * 1024)
            var n = 0
            while (n < bytes.size) {
                val r = input.read(bytes, n, bytes.size - n)
                if (r < 0) break
                n += r
            }
            JSONObject(String(bytes, 0, n, Charsets.UTF_8)).optString("unlockCode")
        }
    } catch (_: Exception) {
        ""
    }

    fun lockedViews(): RemoteViews = RemoteViews(app.packageName, R.layout.widget_locked).apply {
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        setOnClickPendingIntent(R.id.widget_locked_root, open)
    }
}

// Mọi cập nhật widget đi qua đây: chưa mở khóa thì chỉ hiện ô "chạm để mở khóa"
fun AppWidgetManager.gatedUpdate(id: Int, views: RemoteViews) =
    updateAppWidget(id, if (AppLock.isUnlocked(AppLock.app)) views else AppLock.lockedViews())

fun AppWidgetManager.gatedUpdate(ids: IntArray, views: RemoteViews) =
    updateAppWidget(ids, if (AppLock.isUnlocked(AppLock.app)) views else AppLock.lockedViews())

fun AppWidgetManager.gatedPartial(ids: IntArray, views: RemoteViews) {
    if (AppLock.isUnlocked(AppLock.app)) partiallyUpdateAppWidget(ids, views)
}

// Tự lưu mã mở khóa. Android 9 trở xuống cần xin quyền ghi bộ nhớ trước.
@Composable
private fun SaveUnlockCode() {
    val context = LocalContext.current
    var canWrite by remember { mutableStateOf(AutoBackupHelper.canWriteSilently(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canWrite = it }
    LaunchedEffect(canWrite) {
        if (!canWrite) {
            permission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else if (AutoBackupHelper.saveUnlockCodeIfNeeded(context)) {
            Toast.makeText(context, "Đã tự động sao lưu mã mở khóa", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun LockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(AppLock.canEnter(context)) }
    // Gỡ thông tin trên màn hình khóa nếu không còn quyền dùng
    LaunchedEffect(Unit) { LockCalendar.refreshAsync(context) }
    // Mã có hạn hoặc gói cơ bản: lấy giờ mạng rồi kiểm tra mỗi phút
    LaunchedEffect(open) {
        while (AppLock.isLimited(context) || !AppLock.isUnlocked(context)) {
            withContext(Dispatchers.IO) { AppLock.syncTime() }
            val valid = AppLock.canEnter(context)
            if (valid != open) {
                open = valid
                WidgetHub.updateAllWidgets(context)
                LockCalendar.refreshAsync(context)
            }
            delay(60_000)
        }
    }
    if (open) {
        if (AppLock.savedCode(context).isNotEmpty()) SaveUnlockCode()
        content()
        return
    }
    var code by remember { mutableStateOf("") }
    var error by remember {
        mutableStateOf(
            when {
                AppLock.savedCode(context).isEmpty() -> "Gói cơ bản ban đầu đã hết hạn. Hãy liên hệ tác giả để nhận mã mở khóa."
                AppLock.isLimited(context) -> "Mã đã hết hạn. Hãy liên hệ tác giả để nhận mã mới."
                else -> ""
            }
        )
    }
    fun tryUnlock(value: String, failMessage: String) {
        if (AppLock.unlock(context, value)) {
            WidgetHub.updateAllWidgets(context)
            open = true
        } else error = failMessage
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) tryUnlock(
            AppLock.codeFromBackup(context, uri),
            "File này không có mã dùng được cho máy này."
        )
    }
    val id = AppLock.displayId(context)
    val accent = Color(AppPrefs.getAccentColor(context))
    val soft = Color(0xFFB7C0CE)
    val field = RoundedCornerShape(16.dp)
    val panel = RoundedCornerShape(28.dp)
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, onPrimary = Color(0xFF061118))) {
        CompositionLocalProvider(LocalContentColor provides Color(0xFFF7F4EC)) {
            Column(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF0E171E), Color(0xFF09090B), Color(0xFF050507))))
                    .systemBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(32.dp))
                Image(painterResource(R.drawable.app_icon), "Logo ứng dụng", Modifier.size(128.dp))
                Spacer(Modifier.height(20.dp))
                Text("Mở khóa ứng dụng", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(32.dp))
                Column(
                    Modifier.fillMaxWidth().clip(panel)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xC7232B3A), Color(0xAD14171F),
                                    accent.copy(alpha = 0.14f), Color(0xCC0D0F14)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    accent.copy(alpha = 0.26f),
                                    Color.White.copy(alpha = 0.08f)
                                )
                            ),
                            panel
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Mã máy của bạn", fontSize = 13.sp, color = soft)
                            Text(id, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        FilledTonalButton(
                            onClick = {
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("Mã máy", id))
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.10f), contentColor = accent
                            )
                        ) { Text("Sao chép") }
                    }
                    Text(
                        "Gửi mã này cho tác giả để nhận mã mở khóa. Mã có thời hạn sẽ cần nhập mã mới khi hết hạn.",
                        fontSize = 13.sp, color = soft
                    )
                    Text(
                        "Nếu sau khi khôi phục cài đặt gốc mà không thể mở khóa app bằng file mã mở khóa, " +
                            "hãy liên hệ tác giả để nhận mã mới.",
                        fontSize = 11.sp, lineHeight = 16.sp, color = soft
                    )
                    OutlinedTextField(
                        value = code, onValueChange = { code = it; error = "" },
                        placeholder = { Text("Dán mã mở khóa", color = soft) },
                        modifier = Modifier.fillMaxWidth(), shape = field, maxLines = 4
                    )
                    if (error.isNotEmpty()) Text(error, color = Color(0xFFFF8A80), fontSize = 13.sp)
                    Button(
                        onClick = { tryUnlock(code, "Mã không đúng với máy này hoặc đã hết hạn.") },
                        modifier = Modifier.fillMaxWidth().height(56.dp), shape = field
                    ) { Text("Mở khóa", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                    Text(
                        "Chọn file mã trong Download/mrwind-app/unlock-code",
                        color = Color(0xFFF7F4EC), textDecoration = TextDecoration.Underline
                    )
                }
            }
        }
    }
}

// Nút vương miện "Gói sử dụng" ở cuối tab Cài đặt
@Composable
internal fun BottomPlanCircleButton(palette: AdaptivePalette, accentColor: Color, onClick: () -> Unit) {
    CircleActionTooltipWrapper(
        tooltipText = "Gói sử dụng",
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = Modifier.size(36.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().glassSurface(
                opaqueBase = true,
                palette = palette,
                accentColor = accentColor,
                cornerRadius = 12.dp,
                borderColor = accentColor.copy(alpha = 0.45f)
            )
        ) {
            val tint = palette.accentText(accentColor)
            Canvas(Modifier.size(19.dp)) {
                val w = size.width
                val h = size.height
                drawPath(Path().apply {
                    moveTo(w * 0.12f, h * 0.82f)
                    lineTo(0f, h * 0.2f)
                    lineTo(w * 0.3f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.7f, h * 0.48f)
                    lineTo(w, h * 0.2f)
                    lineTo(w * 0.88f, h * 0.82f)
                    close()
                }, tint)
            }
        }
    }
}

@Composable
internal fun PlanPopupContent(
    palette: AdaptivePalette,
    accentColor: Color,
    onOpenDonate: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var limited by remember { mutableStateOf(AppLock.isLimited(context)) }
    var basic by remember { mutableStateOf(AppLock.isBasic(context)) }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    fun enterCode(value: String, failMessage: String) {
        if (AppLock.unlock(context, value)) {
            limited = AppLock.isLimited(context)
            basic = false
            code = ""
            error = ""
            WidgetHub.updateAllWidgets(context)
            LockCalendar.refreshAsync(context)
            scope.launch { AutoBackupHelper.saveUnlockCodeIfNeeded(context) }
            Toast.makeText(context, "Đã nhập mã thành công", Toast.LENGTH_SHORT).show()
        } else error = failMessage
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) enterCode(
            AppLock.codeFromBackup(context, uri),
            "File này không có mã dùng được cho máy này."
        )
    }
    Column(
        modifier = Modifier.imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Gói sử dụng",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold
        )
        if (!limited && !basic) {
            Text(
                "Bạn đang sử dụng gói vĩnh viễn. Cám ơn bạn đã ủng hộ app",
                color = palette.popupTextPrimary,
                textAlign = TextAlign.Center
            )
        } else {
            val highlight = SpanStyle(color = palette.accentText(accentColor), fontWeight = FontWeight.Bold)
            val message = buildAnnotatedString {
                append("Bạn đang sử dụng ")
                withStyle(highlight) { append(if (basic) "gói cơ bản ban đầu" else "gói trải nghiệm") }
                append(". Liên hệ admin hoặc donate ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("11997đ") }
                append(" qua ")
                pushStringAnnotation("contact", "")
                withStyle(highlight.copy(textDecoration = TextDecoration.Underline)) { append("Thông tin liên hệ") }
                pop()
                append(" để nhận mã vĩnh viễn.")
            }
            ClickableText(
                text = message,
                style = TextStyle(
                    color = palette.popupTextPrimary, fontSize = 15.sp,
                    lineHeight = 23.sp, textAlign = TextAlign.Center
                )
            ) { at ->
                if (message.getStringAnnotations("contact", at, at).isNotEmpty()) onOpenDonate()
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Mã máy của bạn", fontSize = 13.sp, color = palette.popupTextSecondary)
                    Text(
                        AppLock.displayId(context), fontSize = 16.sp,
                        fontWeight = FontWeight.Bold, color = palette.popupTextPrimary, maxLines = 1
                    )
                }
                GlassPopupButton(
                    text = "Sao chép",
                    palette = palette,
                    accent = accentColor,
                    filled = false,
                    onClick = {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("Mã máy", AppLock.displayId(context)))
                        Toast.makeText(context, "Đã sao chép mã máy", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            OutlinedTextField(
                value = code,
                onValueChange = { code = it; error = "" },
                placeholder = { Text("Dán mã mở khóa", color = palette.popupTextSecondary) },
                textStyle = TextStyle(color = palette.popupTextPrimary),
                shape = RoundedCornerShape(16.dp),
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotEmpty()) Text(error, color = Color(0xFFE5534B), fontSize = 13.sp)
            GlassPopupButton(
                text = "OK",
                palette = palette,
                accent = accentColor,
                modifier = Modifier.fillMaxWidth(),
                onClick = { enterCode(code, "Mã không đúng với máy này hoặc đã hết hạn.") }
            )
            GlassPopupButton(
                text = "Chọn file mã",
                palette = palette,
                accent = accentColor,
                filled = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = { picker.launch(arrayOf("*/*")) }
            )
        }
        GlassPopupButton(
            text = "Đóng",
            palette = palette,
            accent = accentColor,
            filled = false,
            modifier = Modifier.fillMaxWidth(),
            onClick = onClose
        )
    }
}
