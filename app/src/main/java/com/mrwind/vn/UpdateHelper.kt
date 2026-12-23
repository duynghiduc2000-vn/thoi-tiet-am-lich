package com.mrwind.vn

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

/** FileProvider riêng để mở file APK cập nhật (tách khỏi FileProvider chia sẻ ảnh sẵn có). */
class UpdateFileProvider : FileProvider()

// =====================================================================================
//  TỰ ĐỘNG CẬP NHẬT TỪ GITHUB RELEASES
//  - Mỗi lần mở app mới (kể cả khi vuốt xóa đa nhiệm rồi mở lại): hỏi GitHub API bản release mới nhất.
//  - So số phiên bản của tag (vd "v10", "10.1") với versionName đang cài.
//  - Có bản mới -> pop-up hỏi; đồng ý thì tải file .apk về bộ nhớ đệm rồi mở trình cài đặt của Android.
// =====================================================================================
object UpdateHelper {
    private const val PREFS = "update_prefs"
    /** Đã kiểm tra thành công trong lần chạy (process) này chưa. Biến tĩnh nên reset khi app bị xóa khỏi đa nhiệm. */
    @Volatile
    private var checkedThisLaunch = false
    private const val KEY_LAST_ANNOUNCED = "last_announced_version"
    private const val RELEASES_API =
        "https://api.github.com/repos/duynghiduc2000-vn/thoi-tiet-updates/releases?per_page=30"
    private const val LATEST_API =
        "https://api.github.com/repos/duynghiduc2000-vn/thoi-tiet-updates/releases/latest"
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L
    private const val APK_MIME = "application/vnd.android.package-archive"

    class UpdateInfo(
        val versionName: String,
        val apkUrl: String,
        val sizeBytes: Long,
        val notes: String
    )

    fun installedVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (_: Exception) {
        ""
    }

    /**
     * Có cần kiểm tra cập nhật không: mỗi lần mở app mới kiểm tra 1 lần (không còn giới hạn 1 lần/ngày).
     * Giữ tên cũ để MainActivity không phải sửa. Xoay màn hình / tạo lại Activity trong cùng lần chạy
     * thì không hỏi lại GitHub; kiểm tra lỗi mạng thì được thử lại.
     */
    fun shouldCheckToday(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = !checkedThisLaunch

    // ---------- Pop-up "Đã cập nhật lên phiên bản mới" (hiện đúng 1 lần sau mỗi lần cập nhật) ----------

    /**
     * Trả về tên phiên bản đang cài nếu đây là lần mở app đầu tiên sau khi cập nhật lên phiên bản này;
     * ngược lại trả về null (đã báo rồi, hoặc vừa cài mới hoàn toàn).
     * App cũ chưa lưu mốc nào: nếu thời điểm cập nhật cách thời điểm cài lần đầu hơn 1 phút thì coi là
     * "đã cập nhật" (để người đang dùng bản cũ vẫn thấy pop-up ở lần cập nhật đầu tiên).
     */
    fun versionToAnnounce(context: Context): String? {
        val installed = installedVersionName(context)
        if (installed.isBlank()) return null
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = sp.getString(KEY_LAST_ANNOUNCED, "") ?: ""
        if (last == installed) return null
        if (last.isEmpty()) {
            val wasUpdated = try {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                pi.lastUpdateTime - pi.firstInstallTime > 60_000L
            } catch (_: Exception) {
                false
            }
            if (!wasUpdated) {
                sp.edit().putString(KEY_LAST_ANNOUNCED, installed).apply()
                return null
            }
        }
        return installed
    }

    /** Ghi nhớ đã báo phiên bản đang cài, các lần mở sau sẽ không hiện lại. */
    fun markVersionAnnounced(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_ANNOUNCED, installedVersionName(context)).apply()
    }

    /** Tải changelogs của đúng phiên bản đang cài từ GitHub Releases. Lỗi mạng / không thấy -> null. */
    suspend fun fetchNotesForInstalled(context: Context): String? = withContext(Dispatchers.IO) {
        val installed = installedVersionName(context)
        var conn: HttpURLConnection? = null
        try {
            conn = open(RELEASES_API)
            if (conn.responseCode != 200) return@withContext null
            val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                if (r.optBoolean("draft")) continue
                val tag = r.optString("tag_name", "")
                if (!isNewer(tag, installed) && !isNewer(installed, tag)) {
                    val body = r.optString("body", "").trim()
                    return@withContext body.ifEmpty { null }
                }
            }
            null
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Làm gọn Markdown của GitHub cho dễ đọc trong pop-up: bỏ #, **, đổi gạch đầu dòng thành •. */
    fun prettyNotes(raw: String): String =
        raw.replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                line.replace(Regex("^\\s{0,3}#{1,6}\\s*"), "")
                    .replace(Regex("^(\\s*)[-*+]\\s+"), "$1• ")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
            }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

    private fun markCheckedToday(@Suppress("UNUSED_PARAMETER") context: Context) {
        checkedThisLaunch = true
    }

    private fun numbers(s: String): List<Int> =
        Regex("\\d+").findAll(s).mapNotNull { it.value.toIntOrNull() }.toList()

    /** So từng số: "10" > "9.1", "10.1" > "10", "10.0" == "10". */
    fun isNewer(remote: String, local: String): Boolean {
        val r = numbers(remote)
        val l = numbers(local)
        if (r.isEmpty()) return false
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "ThoiTietAmLich-Android")
        }

    /** Kết quả kiểm tra cập nhật. */
    sealed class UpdateCheck {
        class Available(val info: UpdateInfo) : UpdateCheck()
        class UpToDate(val notes: String) : UpdateCheck() // notes = changelogs của bản release hiện tại
        object Failed : UpdateCheck()
    }

    /**
     * Hỏi GitHub bản release mới nhất. Chỉ đánh dấu "đã kiểm tra lần mở này" khi hỏi GitHub thành công;
     * lỗi mạng thì lần mở app sau (hoặc lần dựng lại giao diện) sẽ thử lại.
     */
    suspend fun checkLatest(context: Context): UpdateCheck = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = open(LATEST_API)
            if (conn.responseCode != 200) return@withContext UpdateCheck.Failed
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            markCheckedToday(context)
            if (json.optBoolean("draft") || json.optBoolean("prerelease")) return@withContext UpdateCheck.UpToDate("")
            val tag = json.optString("tag_name", "")
            if (!isNewer(tag, installedVersionName(context))) {
                File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() }
                return@withContext UpdateCheck.UpToDate(json.optString("body", "").trim())
            }
            val assets = json.optJSONArray("assets") ?: return@withContext UpdateCheck.Failed
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "")
                val url = a.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                    return@withContext UpdateCheck.Available(
                        UpdateInfo(
                            versionName = tag,
                            apkUrl = url,
                            sizeBytes = a.optLong("size", 0L),
                            notes = json.optString("body", "").trim()
                        )
                    )
                }
            }
            UpdateCheck.Failed // có bản mới nhưng release không đính kèm file .apk
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            UpdateCheck.Failed
        } finally {
            conn?.disconnect()
        }
    }

    /** Tải APK về cacheDir/updates. Trả về file đã tải xong và kiểm tra hợp lệ, hoặc null nếu lỗi. */
    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val part = File(dir, "update.apk.part")
            val out = File(dir, "update.apk")
            var conn: HttpURLConnection? = null
            try {
                conn = open(info.apkUrl)
                if (conn.responseCode != 200) return@withContext null
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
                if (total > MAX_APK_BYTES) return@withContext null
                conn.inputStream.use { input ->
                    FileOutputStream(part).use { fos ->
                        val buf = ByteArray(32 * 1024)
                        var done = 0L
                        var lastPct = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            fos.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                    }
                }
                if (info.sizeBytes > 0 && part.length() != info.sizeBytes) {
                    part.delete()
                    return@withContext null
                }
                // Chỉ chấp nhận APK đọc được và đúng package của app này
                val pkg = context.packageManager.getPackageArchiveInfo(part.absolutePath, 0)
                if (pkg == null || pkg.packageName != context.packageName) {
                    part.delete()
                    return@withContext null
                }
                if (!part.renameTo(out)) return@withContext null
                out
            } catch (c: CancellationException) {
                part.delete()
                throw c
            } catch (_: Exception) {
                part.delete()
                null
            } finally {
                conn?.disconnect()
            }
        }

    /** Android 8+ bắt người dùng cấp quyền "Cài ứng dụng không rõ nguồn gốc" cho app một lần. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * Cài APK bằng PackageInstaller (session). Android 12+ và app là installer của lần cài trước thì
     * hệ thống có thể cài thẳng không hỏi lại (USER_ACTION_NOT_REQUIRED); nếu không thì hiện hộp thoại như cũ.
     * Nếu session lỗi ngay từ đầu thì quay về cách cũ (ACTION_VIEW).
     */
    fun installApk(context: Context, file: File): Boolean {
        val installer = context.packageManager.packageInstaller
        var id = -1
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            id = installer.createSession(params)
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("update.apk", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val pending = PendingIntent.getBroadcast(
                    context, id,
                    Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
            }
            true
        } catch (_: Exception) {
            if (id >= 0) try { installer.abandonSession(id) } catch (_: Exception) {}
            installApkLegacy(context, file)
        }
    }

    /** Cách cũ: mở trình cài đặt của hệ thống bằng ACTION_VIEW (dự phòng). */
    fun installApkLegacy(context: Context, file: File): Boolean = try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updateprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Exception) {
        false
    }
}

/** Nhận kết quả của PackageInstaller: mở hộp thoại xác nhận khi hệ thống yêu cầu, báo lỗi khi cài thất bại. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                try {
                    confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
                } catch (_: Exception) {
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            // Người dùng tự bấm Hủy: không hiện lại hộp thoại
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            // Cách mới bị hệ thống từ chối: thử lại bằng trình cài đặt kiểu cũ với APK còn trong cache
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                val apk = File(File(context.cacheDir, "updates"), "update.apk")
                if (!apk.exists() || !UpdateHelper.installApkLegacy(context, apk)) {
                    Toast.makeText(
                        context,
                        "Cập nhật không thành công, hãy thử lại hoặc tải bản mới từ GitHub",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            else -> Toast.makeText(
                context,
                "Cập nhật không thành công, hãy thử lại hoặc tải bản mới từ GitHub",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

/**
 * Nội dung pop-up cập nhật (bọc trong LiquidGlassPopupSurface ở MainActivity).
 * stage: 0 = hỏi có tải không, 1 = đang tải, 2 = đã tải xong (cài đặt), 3 = lỗi.
 */
@Composable
internal fun UpdatePopupContent(
    palette: AdaptivePalette,
    accent: Color,
    info: UpdateHelper.UpdateInfo,
    localVersion: String,
    stage: Int,
    progress: Float,
    needPermission: Boolean,
    onConfirm: () -> Unit,
    onLater: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(22.dp)
    ) {
        Text("🚀", fontSize = 40.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Có phiên bản mới",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        val sizeText = if (info.sizeBytes > 0) {
            " • " + String.format(Locale.US, "%.1f MB", info.sizeBytes / 1048576.0)
        } else {
            ""
        }
        Text(
            text = "${info.versionName}$sizeText\n(đang dùng: $localVersion)",
            fontSize = 14.sp,
            color = palette.popupTextPrimary,
            textAlign = TextAlign.Center
        )
        if (stage == 0 && info.notes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            // Khung changelog giữ chiều cao cố định (tối đa ~6 dòng), nội dung dài thì cuộn dọc
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 100.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = info.notes,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        when (stage) {
            0 -> {
                Text(
                    text = "Bạn có muốn tải về và cài đặt bây giờ không?",
                    fontSize = 13.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    GlassPopupOutlinedButton(
                        palette = palette,
                        accentColor = accent,
                        onClick = onLater,
                        cornerRadius = 16.dp,
                        contentColor = palette.popupTextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Để sau", fontWeight = FontWeight.Bold) }
                    GlassPopupFilledButton(
                        palette = palette,
                        onClick = onConfirm,
                        cornerRadius = 16.dp,
                        containerColor = accent,
                        contentColor = palette.onAccentText,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Tải về", fontWeight = FontWeight.Bold) }
                }
            }
            1 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.15f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Đang tải… ${(progress * 100).toInt()}%",
                    fontSize = 13.sp,
                    color = palette.popupTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassPopupOutlinedButton(
                    palette = palette,
                    accentColor = accent,
                    onClick = onCancelDownload,
                    cornerRadius = 16.dp,
                    contentColor = palette.popupTextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) { Text("Hủy", fontWeight = FontWeight.Bold) }
            }
            2 -> {
                Text(
                    text = if (needPermission) {
                        "Hãy bật \"Cho phép từ nguồn này\" trong màn hình vừa mở, rồi quay lại app và bấm Cài đặt."
                    } else {
                        "Đã tải xong. Hãy bấm Cài đặt rồi làm theo hướng dẫn của Android."
                    },
                    fontSize = 13.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    GlassPopupOutlinedButton(
                        palette = palette,
                        accentColor = accent,
                        onClick = onLater,
                        cornerRadius = 16.dp,
                        contentColor = palette.popupTextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Đóng", fontWeight = FontWeight.Bold) }
                    GlassPopupFilledButton(
                        palette = palette,
                        onClick = onInstall,
                        cornerRadius = 16.dp,
                        containerColor = accent,
                        contentColor = palette.onAccentText,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Cài đặt", fontWeight = FontWeight.Bold) }
                }
            }
            else -> {
                Text(
                    text = "Tải thất bại. Hãy kiểm tra mạng rồi thử lại.",
                    fontSize = 13.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    GlassPopupOutlinedButton(
                        palette = palette,
                        accentColor = accent,
                        onClick = onLater,
                        cornerRadius = 16.dp,
                        contentColor = palette.popupTextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Đóng", fontWeight = FontWeight.Bold) }
                    GlassPopupFilledButton(
                        palette = palette,
                        onClick = onConfirm,
                        cornerRadius = 16.dp,
                        containerColor = accent,
                        contentColor = palette.onAccentText,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("Thử lại", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
