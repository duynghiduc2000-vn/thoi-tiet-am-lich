package com.mrwind.vn

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/*
 * Ảnh nền do người dùng chọn. Dùng chung được với "Hiệu ứng thời tiết trong nền ứng dụng";
 * khi kết hợp, độ mờ lớp phủ tự tăng lên mức cao nhất (người dùng vẫn chỉnh lại được).
 * Ảnh được chép vào bộ nhớ riêng của app, KHÔNG nằm trong file sao lưu.
 */

private const val PREFS = "ui_prefs"
private const val KEY_ENABLED = "app_bg_photo_enabled"
private const val KEY_DIM = "app_bg_photo_dim"
private const val KEY_STORE_ID = "app_bg_store_id"
private const val FILE_NAME = "app_background.jpg"
private const val DEFAULT_DIM = 0.45f
private const val MAX_DIM = 0.8f

private fun backgroundFile(context: Context) = File(context.filesDir, FILE_NAME)

/** Ghi ra file tạm rồi mới đổi tên, để ghi lỗi giữa chừng không làm hỏng ảnh cũ. */
private fun saveBackground(context: Context, bitmap: Bitmap): Boolean = try {
    val tmp = File(context.filesDir, "$FILE_NAME.tmp")
    // PNG không mất chi tiết. Giữ tên file cũ vì decodeFile tự nhận định dạng
    val written = tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    written && tmp.renameTo(backgroundFile(context))
} catch (_: Exception) {
    false
}

/** Đặt [bitmap] làm hình nền máy. [target]: FLAG_SYSTEM, FLAG_LOCK hoặc cả hai. */
private fun setDeviceWallpaper(context: Context, bitmap: Bitmap, target: Int): Boolean = try {
    val app = context.applicationContext
    val manager = WallpaperManager.getInstance(app)
    if (target and WallpaperManager.FLAG_LOCK != 0 && LockCalendar.isEnabled(app)) {
        // Đang bật lịch trên màn hình khóa: đổi ảnh nền của thẻ rồi vẽ lại, không ghi đè mất thẻ
        val homeOk = target and WallpaperManager.FLAG_SYSTEM == 0 ||
            manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM) != 0
        val lockOk = LockCalendar.savePhoto(app, bitmap) && run {
            LockCalendar.setStoreId(app, null)
            LockCalendar.enable(app)
        }
        homeOk && lockOk
    } else {
        manager.setBitmap(bitmap, null, true, target) != 0
    }
} catch (_: Exception) {
    false
}

@Stable
internal class AppBackgroundState(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, false))
        private set
    var image by mutableStateOf<ImageBitmap?>(null)
    var dim by mutableFloatStateOf(prefs.getFloat(KEY_DIM, DEFAULT_DIM).coerceIn(0f, MAX_DIM))

    var cropSource by mutableStateOf<Bitmap?>(null)
    /** Id trong kho của ảnh đang căn chỉnh (null = ảnh chọn từ máy). */
    var cropStoreId: String? = null
    var showStore by mutableStateOf(false)
    /** Pop-up chọn nơi đặt hình nền máy; [applyWallpaper] do khung căn ảnh gán. */
    var showWallpaperChooser by mutableStateOf(false)
    var applyWallpaper: (Int) -> Unit = {}

    /** Id ảnh trong kho đang dùng làm nền (null = ảnh người dùng tự chọn). */
    var storeId by mutableStateOf(prefs.getString(KEY_STORE_ID, null))
        private set
    var downloadingId by mutableStateOf<String?>(null)

    /** Gán từ màn hình chính. */
    var launchPicker: () -> Unit = {}
    var useStoreImage: (WallpaperItem) -> Unit = {}

    fun markSource(id: String?) {
        storeId = id
        prefs.edit().putString(KEY_STORE_ID, id).apply()
    }

    val hasPopup: Boolean get() = cropSource != null || showStore

    fun enable() {
        if (AppPrefs.isTopWeatherBgEnabled(appContext)) maximizeDim()
        enabled = true
        prefs.edit().putBoolean(KEY_ENABLED, true).apply()
    }

    fun disable() {
        enabled = false
        prefs.edit().putBoolean(KEY_ENABLED, false).apply()
    }

    fun maximizeDim() {
        dim = MAX_DIM
        saveDim()
    }

    fun saveDim() {
        prefs.edit().putFloat(KEY_DIM, dim).apply()
    }
}

@Composable
internal fun rememberAppBackgroundState(): AppBackgroundState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AppBackgroundState(context) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                // Android 9+: giữ đủ điểm ảnh để phủ màn hình. Máy cũ hơn dùng cách cũ vì cần tự xoay ảnh theo EXIF
                val photo = if (android.os.Build.VERSION.SDK_INT >= 28) {
                    withContext(Dispatchers.IO) { LockCalendar.decode(context, uri) }
                } else ShareCardHelper.loadPhotoAsync(context, uri)
                if (photo == null) {
                    Toast.makeText(context, "Không mở được ảnh này, hãy chọn ảnh khác", Toast.LENGTH_SHORT).show()
                } else {
                    state.cropStoreId = null
                    state.cropSource = photo
                }
            }
        }
    }
    state.launchPicker = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    state.useStoreImage = { item ->
        if (state.downloadingId == null) {
            state.downloadingId = item.id
            scope.launch {
                val bitmap = WallpaperStore.fetchImage(context, item)?.let { file ->
                    withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.absolutePath) }
                }
                if (bitmap != null) {
                    // Chưa áp dụng ngay: mở khung căn chỉnh, bấm "Xong" mới đặt làm nền
                    if (state.showStore) {
                        state.cropStoreId = item.id
                        state.cropSource = bitmap
                    }
                } else {
                    Toast.makeText(context, "Không tải được ảnh, hãy kiểm tra mạng", Toast.LENGTH_SHORT).show()
                }
                state.downloadingId = null
            }
        }
    }

    // Nạp ảnh đã lưu khi mở app
    LaunchedEffect(state.enabled) {
        if (state.enabled && state.image == null) {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(backgroundFile(context).absolutePath)
            }
            // Chưa chọn ảnh lần nào: công tắc vẫn bật, nền giữ như cũ
            if (bitmap != null) state.image = bitmap.asImageBitmap()
        }
    }
    return state
}

/** Lớp ảnh nền + lớp phủ để chữ vẫn đọc được. */
@Composable
internal fun AppBackgroundLayer(state: AppBackgroundState, isDark: Boolean) {
    val image = state.image
    if (!state.enabled || image == null) return
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background((if (isDark) Color.Black else Color.White).copy(alpha = state.dim))
        )
    }
}

/** Dòng cài đặt: công tắc, nút đổi ảnh và thanh chỉnh độ mờ. */
@Composable
internal fun AppBackgroundSettings(
    state: AppBackgroundState,
    accentColor: Color,
    palette: AdaptivePalette
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                "Ảnh nền của bạn",
                fontSize = 13.5.sp,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            GlassSwitch(
                checked = state.enabled,
                accentColor = accentColor,
                palette = palette,
                onCheckedChange = { checked ->
                    when {
                        !checked -> state.disable()
                        else -> state.enable()
                    }
                }
            )
        }

        if (state.enabled) {
            GlassPillButton(
                onClick = { state.showStore = true },
                accentColor = accentColor,
                palette = palette,
                cornerRadius = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Text("🖼️ Kho ảnh theo chủ đề", fontSize = 13.sp, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))

            GlassPillButton(
                onClick = { state.launchPicker() },
                accentColor = accentColor,
                palette = palette,
                cornerRadius = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Text(if (state.image == null) "📷 Chọn ảnh từ máy" else "📷 Đổi ảnh", fontSize = 13.sp, maxLines = 1)
            }
            // Thanh chỉnh độ mờ chỉ cần khi đã có ảnh
            if (state.image != null) {
                Spacer(Modifier.height(8.dp))
                LiquidGlassVolumeSlider(
                    volume = state.dim / MAX_DIM,
                    accentColor = accentColor,
                    palette = palette,
                    onVolumeChange = { state.dim = it * MAX_DIM },
                    title = "Độ mờ lớp phủ",
                    valueText = "${(state.dim * 100).roundToInt()}%",
                    onChangeFinished = { state.saveDim() }
                )
                Spacer(Modifier.height(4.dp))
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Các pop-up: kho ảnh, cắt ảnh và chọn nơi đặt hình nền. Đặt ở lớp pop-up của màn hình chính. */
@Composable
internal fun AppBackgroundPopups(
    state: AppBackgroundState,
    accentColor: Color,
    palette: AdaptivePalette
) {
    AnimatedPopupOverlay(
        visible = state.showStore,
        onDismiss = { state.showStore = false },
        dismissOnBackdropClick = false
    ) {
        WallpaperStoreCard(state, accentColor, palette)
    }

    AnimatedPopupOverlay(
        visible = state.cropSource != null,
        onDismiss = {},
        onBack = { state.cropSource = null },
        dismissOnBackdropClick = false
    ) {
        val source = state.cropSource
        if (source != null) CropCard(state, source, accentColor, palette)
    }

    // Đặt sau khung căn ảnh để hiện đè lên trên
    AnimatedPopupOverlay(
        visible = state.showWallpaperChooser && state.cropSource != null,
        onDismiss = { state.showWallpaperChooser = false },
        dismissOnBackdropClick = true
    ) {
        WallpaperTargetCard(state, accentColor, palette)
    }
}

@Composable
private fun WallpaperTargetCard(state: AppBackgroundState, accentColor: Color, palette: AdaptivePalette) {
    LiquidGlassPopupSurface(palette = palette, moreOpaque = true) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(22.dp)
        ) {
            Text(
                "Đặt hình này làm ảnh nền cho:",
                style = MaterialTheme.typography.titleMedium,
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            listOf(
                "Màn hình khóa" to WallpaperManager.FLAG_LOCK,
                "Màn hình chính" to WallpaperManager.FLAG_SYSTEM,
                "Cả hai" to (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            ).forEach { (label, target) ->
                GlassPillButton(
                    onClick = {
                        state.showWallpaperChooser = false
                        state.applyWallpaper(target)
                    },
                    accentColor = accentColor,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(label, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold) }
            }
            GlassPopupOutlinedButton(
                palette = palette,
                accentColor = accentColor,
                onClick = { state.showWallpaperChooser = false },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun CropCard(
    state: AppBackgroundState,
    source: Bitmap,
    accentColor: Color,
    palette: AdaptivePalette
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val root = LocalView.current.rootView
    // Khung cắt đúng tỉ lệ màn hình để "thấy sao được vậy"
    val aspect = if (root.width > 0 && root.height > 0) root.width.toFloat() / root.height else 0.46f
    val frameHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    val crop = rememberPhotoCropState(source)
    var saving by remember(source) { mutableStateOf(false) }

    // Chỉ đổi hình nền máy, không đổi nền trong app
    fun applyToDevice(target: Int) {
        val cropped = crop.toBitmap(maxOf(root.width, 1080)) ?: return
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { setDeviceWallpaper(context, cropped, target) }
            Toast.makeText(
                context,
                if (ok) "Đã đặt hình nền máy" else "Không đặt được hình nền máy",
                Toast.LENGTH_SHORT
            ).show()
            saving = false
        }
    }

    state.applyWallpaper = ::applyToDevice

    // Mở ra là ảnh đã phủ kín khung
    LaunchedEffect(crop.frame) { crop.fillFrame() }

    LiquidGlassPopupSurface(palette = palette) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(18.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    "Căn ảnh nền",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.popupTextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
                GlassPillButton(
                    onClick = { state.showWallpaperChooser = true },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !saving,
                    modifier = Modifier.align(Alignment.CenterEnd).width(52.dp).height(36.dp)
                ) { Text("🖼️", fontSize = 16.sp, maxLines = 1) }
            }
            Text(
                "Kéo để di chuyển • Chụm hai ngón để phóng to",
                style = MaterialTheme.typography.bodySmall,
                color = palette.popupTextSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            PhotoCropFrame(crop, Modifier.width(frameHeight * aspect), aspect)
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassPillButton(
                    onClick = { state.cropSource = null },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1) }
                GlassPillButton(
                    onClick = {
                        crop.reset()
                        crop.fillFrame(Offset.Zero)
                    },
                    accentColor = accentColor,
                    palette = palette,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Đặt lại", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1) }
                GlassPillButton(
                    onClick = {
                        val cropped = crop.toBitmap(maxOf(root.width, 1080))
                        if (cropped != null) {
                            saving = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { saveBackground(context, cropped) }
                                if (ok) {
                                    state.image = cropped.asImageBitmap()
                                    state.markSource(state.cropStoreId)
                                    state.enable()
                                } else {
                                    Toast.makeText(context, "Không lưu được ảnh nền", Toast.LENGTH_SHORT).show()
                                }
                                state.cropSource = null
                            }
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Xong", fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    }
}
