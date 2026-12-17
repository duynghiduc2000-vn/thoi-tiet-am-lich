package com.mrwind.vn

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Thẻ "Quyền" trong tab Cài đặt: xem nhanh quyền nào đã/chưa cho phép và bấm để cấp lại
 * nếu lúc đầu người dùng bỏ qua. Không có quyền nào bắt buộc.
 */
internal object AppPermissionHelper {

    fun hasLocation(c: Context): Boolean =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasNotifications(c: Context): Boolean = NotificationManagerCompat.from(c).areNotificationsEnabled()

    fun isBatteryUnrestricted(c: Context): Boolean {
        val pm = c.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(c.packageName)
    }

    private fun isXiaomiFamily(): Boolean {
        val brand = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return listOf("xiaomi", "redmi", "poco").any { brand.contains(it) }
    }

    /** Mã AppOps của quyền "Lối tắt trên màn hình chính" (MIUI / HyperOS). */
    private const val MIUI_OP_SHORTCUT = 10017

    /**
     * Quyền "Lối tắt trên màn hình chính" (cần để ghim widget). Android gốc không có quyền này nên
     * chỉ đọc được trên Xiaomi / Redmi / POCO. Trả về null nếu máy khác hãng hoặc không đọc được.
     */
    fun hasHomeShortcut(c: Context): Boolean? {
        if (!isXiaomiFamily()) return null
        return try {
            val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val m = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val mode = m.invoke(ops, MIUI_OP_SHORTCUT, Process.myUid(), c.packageName) as Int
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            null
        }
    }

    /** Mở trang quyền của app trong Bảo mật Xiaomi; máy khác hoặc không mở được thì mở thông tin ứng dụng. */
    fun openHomeShortcutSettings(c: Context) {
        if (isXiaomiFamily()) {
            for (cls in listOf(
                "com.miui.permcenter.permissions.PermissionsEditorActivity",
                "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
            )) {
                val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
                    .setClassName("com.miui.securitycenter", cls)
                    .putExtra("extra_pkgname", c.packageName)
                if (start(c, intent)) {
                    Toast.makeText(c, "Bật \"Lối tắt trên màn hình chính\" rồi quay lại app", Toast.LENGTH_LONG).show()
                    return
                }
            }
        }
        Toast.makeText(
            c,
            "Vào Quyền khác và bật \"Lối tắt trên màn hình chính\" (nếu máy có mục này)",
            Toast.LENGTH_LONG
        ).show()
        openAppDetails(c)
    }

    private fun start(c: Context, intent: Intent): Boolean = try {
        if (c !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openAppDetails(c: Context) {
        start(
            c,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
        )
    }

    fun openNotificationSettings(c: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
        if (!start(c, intent)) openAppDetails(c)
    }

    /** Hộp thoại hệ thống "Cho phép app chạy nền không hạn chế pin". */
    fun requestBatteryUnrestricted(c: Context) {
        if (isBatteryUnrestricted(c)) {
            if (!start(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) openAppDetails(c)
            return
        }
        val direct = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${c.packageName}")
        )
        if (start(c, direct)) return
        if (start(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return
        openAppDetails(c)
    }

    private val autostartTargets: List<Pair<List<String>, List<Pair<String, String>>>> = listOf(
        listOf("xiaomi", "redmi", "poco") to listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity"
        ),
        listOf("oppo", "realme", "oneplus") to listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
        ),
        listOf("vivo", "iqoo") to listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
        ),
        listOf("huawei", "honor") to listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity"
        ),
        listOf("samsung") to listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity"
        )
    )

    /**
     * Android không có API "tự khởi chạy" chung; mỗi hãng một màn hình riêng. Thử lần lượt các màn hình
     * của hãng máy; không mở được thì mở trang thông tin ứng dụng.
     */
    fun openAutostartSettings(c: Context) {
        val brand = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        val targets = autostartTargets.filter { (names, _) -> names.any { brand.contains(it) } }
            .flatMap { it.second }
        for ((pkg, cls) in targets) {
            if (start(c, Intent().setComponent(ComponentName(pkg, cls)))) {
                Toast.makeText(
                    c,
                    "Tìm \"Thời tiết và Âm lịch\" rồi bật Tự khởi chạy",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }
        Toast.makeText(
            c,
            "Vào Quyền khác (hoặc Pin) và bật Tự khởi chạy cho app",
            Toast.LENGTH_LONG
        ).show()
        openAppDetails(c)
    }
}

@Composable
internal fun PermissionsSectionContent(
    accentColor: Color,
    palette: AdaptivePalette
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }

    // Quay lại app từ Cài đặt hệ thống -> đọc lại trạng thái quyền
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun deniedForGood(perms: List<String>): Boolean {
        val act = context as? Activity ?: return true
        return perms.none { act.shouldShowRequestPermissionRationale(it) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        tick++
        if (!granted && deniedForGood(listOf(Manifest.permission.POST_NOTIFICATIONS))) {
            AppPermissionHelper.openNotificationSettings(context)
        }
    }
    val locationPerms = listOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        tick++
        if (results.values.none { it } && deniedForGood(locationPerms)) {
            AppPermissionHelper.openAppDetails(context)
        }
    }

    // tick chỉ để buộc đọc lại trạng thái
    val notifOn = tick.let { AppPermissionHelper.hasNotifications(context) }
    val locationOn = tick.let { AppPermissionHelper.hasLocation(context) }
    val batteryOn = tick.let { AppPermissionHelper.isBatteryUnrestricted(context) }
    val shortcutOn = tick.let { AppPermissionHelper.hasHomeShortcut(context) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Các quyền này không bắt buộc. Nếu lúc đầu bạn bỏ qua, có thể bật lại tại đây để app nhắc việc và cập nhật thời tiết đúng giờ.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        PermissionRow(
            title = "Thông báo",
            hint = "Nhắc việc, sinh nhật, cảnh báo thời tiết",
            state = if (notifOn) PermState.ON else PermState.OFF,
            actionLabel = if (notifOn) "Cài đặt" else "Cho phép",
            accentColor = accentColor,
            palette = palette
        ) {
            if (!notifOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                AppPermissionHelper.openNotificationSettings(context)
            }
        }

        PermissionRow(
            title = "Vị trí",
            hint = "Lấy thời tiết theo nơi bạn đang ở",
            state = if (locationOn) PermState.ON else PermState.OFF,
            actionLabel = if (locationOn) "Cài đặt" else "Cho phép",
            accentColor = accentColor,
            palette = palette
        ) {
            if (!locationOn) locationLauncher.launch(locationPerms.toTypedArray())
            else AppPermissionHelper.openAppDetails(context)
        }

        PermissionRow(
            title = "Không hạn chế pin",
            hint = "Giúp thời tiết và nhắc việc không bị hệ thống tắt ngầm",
            state = if (batteryOn) PermState.ON else PermState.OFF,
            actionLabel = if (batteryOn) "Cài đặt" else "Cho phép",
            accentColor = accentColor,
            palette = palette
        ) { AppPermissionHelper.requestBatteryUnrestricted(context) }

        PermissionRow(
            title = "Lối tắt màn hình chính",
            hint = "Cần để ghim widget ra màn hình chính (máy Xiaomi, Redmi, POCO thường tắt sẵn)",
            state = when (shortcutOn) {
                true -> PermState.ON
                false -> PermState.OFF
                null -> PermState.UNKNOWN
            },
            actionLabel = when (shortcutOn) {
                true -> "Cài đặt"
                false -> "Cho phép"
                null -> "Mở cài đặt"
            },
            accentColor = accentColor,
            palette = palette
        ) { AppPermissionHelper.openHomeShortcutSettings(context) }

        PermissionRow(
            title = "Tự khởi chạy",
            hint = "Máy Xiaomi, Oppo, Vivo... cần bật thủ công để app chạy lại sau khi bị tắt",
            state = PermState.UNKNOWN,
            actionLabel = "Mở cài đặt",
            accentColor = accentColor,
            palette = palette
        ) { AppPermissionHelper.openAutostartSettings(context) }
    }
}

private enum class PermState { ON, OFF, UNKNOWN }

@Composable
private fun PermissionRow(
    title: String,
    hint: String,
    state: PermState,
    actionLabel: String,
    accentColor: Color,
    palette: AdaptivePalette,
    onClick: () -> Unit
) {
    val (statusText, statusColor) = when (state) {
        PermState.ON -> "Đã cho phép" to Color(0xFF2E9E5B)
        PermState.OFF -> "Chưa cho phép" to Color(0xFFE08A00)
        PermState.UNKNOWN -> "Kiểm tra trong cài đặt" to palette.textSecondary
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                statusText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = statusColor,
                modifier = Modifier.padding(top = 1.dp)
            )
            Text(
                hint,
                fontSize = 11.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        GlassPillButton(
            onClick = onClick,
            accentColor = accentColor,
            palette = palette,
            style = if (state == PermState.OFF) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.height(38.dp)
        ) {
            Text(actionLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
