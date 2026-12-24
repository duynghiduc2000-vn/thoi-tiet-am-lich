package com.mrwind.vn

import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.widget.RemoteViews
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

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

    @Volatile private var unlocked = false

    private fun machineId(context: Context): String {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return (0 until 12).map { ALPHABET[(hash[it].toInt() and 0xFF) % ALPHABET.length] }.joinToString("")
    }

    fun displayId(context: Context) = machineId(context).chunked(4).joinToString("-")

    private fun verify(context: Context, code: String): Boolean = try {
        val key = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update("TTAL1:${machineId(context)}".toByteArray())
            verify(Base64.decode(code.filterNot { it.isWhitespace() }, Base64.DEFAULT))
        }
    } catch (_: Exception) {
        false
    }

    fun savedCode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun isUnlocked(context: Context): Boolean {
        if (!unlocked) unlocked = verify(context, savedCode(context))
        return unlocked
    }

    fun unlock(context: Context, code: String): Boolean {
        if (!verify(context, code)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, code.filterNot { it.isWhitespace() }).apply()
        unlocked = true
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

@Composable
fun LockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(AppLock.isUnlocked(context)) }
    if (open) {
        content()
        return
    }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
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
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFC857), onPrimary = Color(0xFF14100A))) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0F1B33), contentColor = Color(0xFFF4F6FB)) {
            Column(
                Modifier.fillMaxSize().background(Color(0xFF0F1B33)).systemBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Mở khóa ứng dụng", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Bạn chỉ phải nhập mã một lần.", textAlign = TextAlign.Center)
                Text("Mã máy của bạn")
                Text(id, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Mã máy", id))
                }) { Text("Sao chép") }
                OutlinedTextField(
                    value = code, onValueChange = { code = it; error = "" },
                    label = { Text("Mã mở khóa") }, modifier = Modifier.fillMaxWidth(), maxLines = 4
                )
                Button(
                    onClick = { tryUnlock(code, "Mã không đúng với máy này.") },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Mở khóa") }
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Chọn file sao lưu") }
                if (error.isNotEmpty()) Text(error, color = Color(0xFFFF8A80))
                Text("Chưa có mã? Gửi mã máy cho tác giả để nhận mã.", textAlign = TextAlign.Center)
            }
        }
    }
}
