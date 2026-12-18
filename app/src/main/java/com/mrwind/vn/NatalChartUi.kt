package com.mrwind.vn

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.core.content.ContextCompat
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import android.os.Build
import android.graphics.Shader
import android.graphics.LinearGradient
import android.graphics.Bitmap
import android.content.pm.PackageManager
import android.Manifest
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Hồ sơ bản đồ sao (lưu tối đa 5 người)
// ---------------------------------------------------------------------------------------------

private data class NatalProfile(
    val name: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val hour: Int,
    val minute: Int,
    val timeKnown: Boolean,
    val placeName: String,
    val lat: Double,
    val lon: Double,
    val utc: Double
) {
    fun toBirth(): NatalBirth = NatalBirth(year, month, day, hour, minute, utc, lat, lon, timeKnown)

    fun displayName(index: Int): String = name.ifBlank { "Hồ sơ ${index + 1}" }
}

private object NatalProfileStore {
    private const val PREFS = "natal_chart_prefs"
    private const val KEY_PROFILES = "profiles"
    private const val KEY_ACTIVE = "active"
    const val MAX_PROFILES = 5

    fun load(context: Context): List<NatalProfile> {
        return try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PROFILES, null)
                ?: return emptyList()
            val arr = JSONArray(raw)
            val out = ArrayList<NatalProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    NatalProfile(
                        name = o.optString("name", ""),
                        day = o.getInt("day"),
                        month = o.getInt("month"),
                        year = o.getInt("year"),
                        hour = o.optInt("hour", 12),
                        minute = o.optInt("minute", 0),
                        timeKnown = o.optBoolean("timeKnown", true),
                        placeName = o.optString("place", ""),
                        lat = o.getDouble("lat"),
                        lon = o.getDouble("lon"),
                        utc = o.optDouble("utc", 7.0)
                    )
                )
            }
            out.take(MAX_PROFILES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, profiles: List<NatalProfile>, active: Int) {
        try {
            val arr = JSONArray()
            profiles.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("name", p.name)
                        .put("day", p.day)
                        .put("month", p.month)
                        .put("year", p.year)
                        .put("hour", p.hour)
                        .put("minute", p.minute)
                        .put("timeKnown", p.timeKnown)
                        .put("place", p.placeName)
                        .put("lat", p.lat)
                        .put("lon", p.lon)
                        .put("utc", p.utc)
                )
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PROFILES, arr.toString())
                .putInt(KEY_ACTIVE, active)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadActive(context: Context): Int =
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_ACTIVE, 0)
        } catch (_: Exception) {
            0
        }
}

private enum class NatalMode { VIEW, EDIT, NEW }

// ---------------------------------------------------------------------------------------------
// Mục "Giải mã bản đồ sao"
// ---------------------------------------------------------------------------------------------

@Composable
internal fun NatalChartSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var profiles by remember { mutableStateOf(NatalProfileStore.load(context)) }
    var active by remember {
        mutableStateOf(NatalProfileStore.loadActive(context).coerceIn(0, max(0, profiles.size - 1)))
    }
    var mode by remember { mutableStateOf(if (profiles.isEmpty()) NatalMode.NEW else NatalMode.VIEW) }
    // Back của hệ thống: đang sửa / thêm lá số (mà đã có lá số) thì quay về màn xem, giống nút Hủy
    BackHandler(enabled = mode != NatalMode.VIEW && profiles.isNotEmpty()) { mode = NatalMode.VIEW }

    val profile = profiles.getOrNull(active)
    val chart = remember(profile) {
        profile?.let {
            try {
                NatalAstro.compute(it.toBirth())
            } catch (_: Exception) {
                null
            }
        }
    }

    val scope = rememberCoroutineScope()
    var savingCard by remember { mutableStateOf(false) }

    // Hiệu ứng "Đang giải mã bản đồ sao..." ~2 giây sau khi bấm Xem bản đồ sao, rồi mới lộ kết quả
    var decoding by remember { mutableStateOf(false) }
    LaunchedEffect(decoding) {
        if (decoding) {
            delay(2000)
            decoding = false
        }
    }

    // Vẽ thẻ ảnh bản đồ sao rồi lưu vào thư viện ảnh (dùng chung ShareCardHelper với các thẻ khác)
    fun renderAndSaveCard() {
        val p = profile ?: return
        val ch = chart ?: return
        if (savingCard) return
        scope.launch {
            savingCard = true
            val ok = try {
                val bmp = withContext(Dispatchers.Default) { renderNatalCardBitmap(ch, p) }
                ShareCardHelper.saveToGalleryAsync(context, bmp, "BanDoSao")
            } catch (e: Exception) {
                false
            }
            savingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ bản đồ sao vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderAndSaveCard()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    // Chia sẻ thẻ bản đồ sao qua các ứng dụng khác (Zalo, Messenger...) bằng bảng chia sẻ của hệ thống
    fun shareCard() {
        val p = profile ?: return
        val ch = chart ?: return
        if (savingCard) return
        scope.launch {
            savingCard = true
            val ok = try {
                val bmp = withContext(Dispatchers.Default) { renderNatalCardBitmap(ch, p) }
                CardSharer.share(context, bmp, "BanDoSao")
            } catch (e: Exception) {
                false
            }
            savingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveCard()
        }
    }

    CollapsibleSectionCard(
        title = "Giải mã bản đồ sao",
        badgeText = if (profile == null) "Chưa nhập" else "Bản đồ sao",
        accentColor = accentColor,
        darkAccentText = true,
        palette = palette,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (decoding && profile != null) {
                NatalLoadingPanel(accentColor = accentColor, palette = palette)
            } else if (mode != NatalMode.VIEW || profile == null || chart == null) {
                val editing = if (mode == NatalMode.EDIT) profile else null
                NatalProfileForm(
                    initial = editing,
                    accentColor = accentColor,
                    palette = palette,
                    canCancel = profile != null,
                    onCancel = { mode = NatalMode.VIEW },
                    onSave = { saved ->
                        val list = profiles.toMutableList()
                        val newActive: Int
                        if (mode == NatalMode.EDIT && profile != null) {
                            list[active] = saved
                            newActive = active
                        } else {
                            list.add(saved)
                            newActive = list.size - 1
                        }
                        profiles = list
                        active = newActive
                        NatalProfileStore.save(context, list, newActive)
                        mode = NatalMode.VIEW
                        decoding = true
                    }
                )
            } else {
                NatalProfileChips(
                    profiles = profiles,
                    active = active,
                    accentColor = accentColor,
                    palette = palette,
                    canAdd = profiles.size < NatalProfileStore.MAX_PROFILES,
                    onSelect = {
                        active = it
                        NatalProfileStore.save(context, profiles, it)
                    },
                    onAdd = { mode = NatalMode.NEW }
                )
                NatalChartResult(
                    profile = profile,
                    chart = chart,
                    accentColor = accentColor,
                    palette = palette
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassPillButton(
                        onClick = { saveCard() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        enabled = !savingCard,
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (savingCard) "Đang tạo..." else "Tải ảnh",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    GlassPillButton(
                        onClick = { shareCard() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        enabled = !savingCard,
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chia sẻ", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = { mode = NatalMode.EDIT }) {
                        Text("Sửa thông tin", color = palette.accentText(accentColor), fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = {
                        val list = profiles.toMutableList()
                        list.removeAt(active)
                        val newActive = if (list.isEmpty()) 0 else active.coerceIn(0, list.size - 1)
                        profiles = list
                        active = newActive
                        NatalProfileStore.save(context, list, newActive)
                        mode = if (list.isEmpty()) NatalMode.NEW else NatalMode.VIEW
                    }) {
                        Text("Xóa hồ sơ này", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/** Màn chờ "Đang giải mã bản đồ sao..." với vòng 12 cung quay chậm, vòng chấm quay ngược và các ngôi sao nhấp nháy. */
@Composable
private fun NatalLoadingPanel(accentColor: Color, palette: AdaptivePalette) {
    val infinite = rememberInfiniteTransition(label = "natal_loading")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "natal_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "natal_pulse"
    )
    val dotsPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "natal_dots"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "natal_twinkle"
    )
    val dots = ".".repeat(dotsPhase.toInt().coerceIn(0, 2) + 1).padEnd(3, '\u2007')
    val accentArgb = accentColor.toArgb()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp)
            .padding(vertical = 12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val d = abs(twinkle - i).let { if (it > 1.5f) 3f - it else it }
                val a = (1f - d).coerceIn(0.25f, 1f)
                Text(
                    "★",
                    fontSize = 14.sp,
                    color = accentColor.copy(alpha = a),
                    modifier = Modifier.graphicsLayer {
                        scaleX = 0.8f + 0.4f * a
                        scaleY = 0.8f + 0.4f * a
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
            // vòng 12 cung hoàng đạo quay chậm
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = spin }
            ) {
                val nc = drawContext.canvas.nativeCanvas
                val r = size.minDimension / 2f - 16.dp.toPx()
                drawCircle(accentColor.copy(alpha = 0.55f), r + 12.dp.toPx(), style = Stroke(1.dp.toPx()))
                drawCircle(accentColor.copy(alpha = 0.25f), r - 14.dp.toPx(), style = Stroke(1.dp.toPx()))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentArgb
                    textSize = 17.sp.toPx()
                    textAlign = Paint.Align.CENTER
                }
                val fm = paint.fontMetrics
                for (i in 0 until 12) {
                    val ang = Math.toRadians(i * 30.0)
                    val x = center.x + r * cos(ang).toFloat()
                    val y = center.y + r * sin(ang).toFloat()
                    nc.drawText(NATAL_SIGNS[i].glyph, x, y - (fm.ascent + fm.descent) / 2f, paint)
                }
            }
            // vòng chấm nhỏ quay ngược chiều
            Canvas(
                modifier = Modifier
                    .size(78.dp)
                    .graphicsLayer { rotationZ = -spin * 1.6f }
            ) {
                val r = size.minDimension / 2f - 3.dp.toPx()
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    drawCircle(
                        color = accentColor.copy(alpha = if (i % 2 == 0) 0.9f else 0.45f),
                        radius = (if (i % 2 == 0) 3.2f else 2.2f).dp.toPx(),
                        center = Offset(center.x + r * cos(ang).toFloat(), center.y + r * sin(ang).toFloat())
                    )
                }
            }
            Text(
                "✦",
                fontSize = 30.sp,
                color = accentColor,
                modifier = Modifier.graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            "Đang giải mã bản đồ sao$dots",
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Tính vị trí Mặt Trời, Mặt Trăng và các hành tinh lúc bạn sinh",
            color = palette.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NatalProfileChips(
    profiles: List<NatalProfile>,
    active: Int,
    accentColor: Color,
    palette: AdaptivePalette,
    canAdd: Boolean,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        profiles.forEachIndexed { i, p ->
            val sel = i == active
            // Hồ sơ đang chọn: nền màu nhấn (kính); hồ sơ khác: kính trong mờ
            GlassPillButton(
                onClick = { onSelect(i) },
                accentColor = accentColor,
                palette = palette,
                style = if (sel) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    p.displayName(i),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        if (canAdd) {
            // Nút "+ Thêm": kính trong mờ, giữ viền + chữ màu nhấn như cũ
            GlassPillButton(
                onClick = onAdd,
                accentColor = accentColor,
                palette = palette,
                style = GlassPillStyle.GLASS,
                cornerRadius = 20.dp,
                borderColor = accentColor,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("+ Thêm", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.accentText(accentColor))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Form nhập thông tin sinh
// ---------------------------------------------------------------------------------------------

private fun foldVi(s: String): String {
    val n = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    return n.replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
}

@Composable
private fun NatalField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Number,
    enabled: Boolean = true
) {
    // Ô nhập kiểu kính dùng chung của app (GlassInputField trong MainActivity.kt)
    GlassInputField(
        value = value,
        onValueChange = onValueChange,
        accentColor = accentColor,
        palette = palette,
        modifier = modifier,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        label = {
            Text(label, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    )
}

@Composable
private fun NatalProfileForm(
    initial: NatalProfile?,
    accentColor: Color,
    palette: AdaptivePalette,
    canCancel: Boolean,
    onCancel: () -> Unit,
    onSave: (NatalProfile) -> Unit
) {
    val sharedCtx = LocalContext.current
    val sharedBirth = remember { SharedBirthStore.load(sharedCtx) }
    var name by remember(initial) { mutableStateOf(initial?.name ?: sharedBirth?.firstName?.take(20) ?: "") }
    var dayText by remember(initial) { mutableStateOf(initial?.day?.toString() ?: sharedBirth?.day?.toString() ?: "") }
    var monthText by remember(initial) { mutableStateOf(initial?.month?.toString() ?: sharedBirth?.month?.toString() ?: "") }
    var yearText by remember(initial) { mutableStateOf(initial?.year?.toString() ?: sharedBirth?.year?.toString() ?: "") }
    var timeKnown by remember(initial) { mutableStateOf(initial?.timeKnown ?: true) }
    var hourText by remember(initial) {
        mutableStateOf(if (initial != null && initial.timeKnown) initial.hour.toString() else "")
    }
    var minuteText by remember(initial) {
        mutableStateOf(if (initial != null && initial.timeKnown) initial.minute.toString() else "")
    }
    var manual by remember(initial) {
        mutableStateOf(initial != null && NATAL_PLACES_VN.none { it.name == initial.placeName })
    }
    var placeQuery by remember(initial) { mutableStateOf(initial?.placeName ?: "") }
    var picked by remember(initial) {
        mutableStateOf<NatalPlace?>(
            if (initial != null && !NATAL_PLACES_VN.none { it.name == initial.placeName })
                NatalPlace(initial.placeName, initial.lat, initial.lon) else null
        )
    }
    var latText by remember(initial) { mutableStateOf(if (manual) initial?.lat?.toString() ?: "" else "") }
    var lonText by remember(initial) { mutableStateOf(if (manual) initial?.lon?.toString() ?: "" else "") }
    var utcText by remember(initial) {
        mutableStateOf(initial?.utc?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "7")
    }
    var error by remember(initial) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Nhập thông tin lúc sinh để dựng bản đồ sao: vị trí Mặt Trời, Mặt Trăng, các hành tinh, Cung Mọc và 12 nhà. " +
                "Dữ liệu chỉ lưu trên máy bạn.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        NatalField(
            value = name,
            onValueChange = { name = it.take(20) },
            label = "Tên (không bắt buộc)",
            accentColor = accentColor,
            palette = palette,
            keyboardType = KeyboardType.Text,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Ngày sinh (dương lịch)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NatalField(
                dayText, { dayText = it.filter { c -> c.isDigit() }.take(2); error = null },
                "Ngày", accentColor, palette, Modifier.weight(1f)
            )
            NatalField(
                monthText, { monthText = it.filter { c -> c.isDigit() }.take(2); error = null },
                "Tháng", accentColor, palette, Modifier.weight(1f)
            )
            NatalField(
                yearText, { yearText = it.filter { c -> c.isDigit() }.take(4); error = null },
                "Năm", accentColor, palette, Modifier.weight(1.2f)
            )
        }

        Text("Giờ sinh (24 giờ)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NatalField(
                hourText, { hourText = it.filter { c -> c.isDigit() }.take(2); error = null },
                "Giờ", accentColor, palette, Modifier.weight(1f), enabled = timeKnown
            )
            NatalField(
                minuteText, { minuteText = it.filter { c -> c.isDigit() }.take(2); error = null },
                "Phút", accentColor, palette, Modifier.weight(1f), enabled = timeKnown
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { timeKnown = !timeKnown; error = null }
        ) {
            Checkbox(
                checked = !timeKnown,
                onCheckedChange = { timeKnown = !it; error = null },
                colors = CheckboxDefaults.colors(checkedColor = accentColor)
            )
            Text("Không rõ giờ sinh (bỏ Cung Mọc và 12 nhà)", fontSize = 13.sp, color = palette.textPrimary)
        }

        Text("Nơi sinh", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        if (!manual) {
            NatalField(
                value = placeQuery,
                onValueChange = {
                    placeQuery = it
                    picked = null
                    error = null
                },
                label = "Gõ tên tỉnh / thành phố",
                accentColor = accentColor,
                palette = palette,
                keyboardType = KeyboardType.Text,
                modifier = Modifier.fillMaxWidth()
            )
            val suggestions = if (picked == null && placeQuery.isNotBlank()) {
                val q = foldVi(placeQuery.trim())
                NATAL_PLACES_VN.filter { foldVi(it.name).contains(q) }.take(5)
            } else emptyList()
            suggestions.forEach { place ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.subtleBg)
                        .clickable {
                            picked = place
                            placeQuery = place.name
                            error = null
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(place.name, fontSize = 14.sp, color = palette.textPrimary)
                }
            }
            if (picked != null) {
                Text(
                    "Đã chọn: ${picked!!.name}",
                    fontSize = 12.sp,
                    color = palette.accentText(accentColor)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NatalField(
                    latText, { latText = it.take(10); error = null }, "Vĩ độ (Bắc +)",
                    accentColor, palette, Modifier.weight(1f), KeyboardType.Text
                )
                NatalField(
                    lonText, { lonText = it.take(11); error = null }, "Kinh độ (Đông +)",
                    accentColor, palette, Modifier.weight(1f), KeyboardType.Text
                )
            }
        }
        TextButton(onClick = {
            manual = !manual
            error = null
        }) {
            Text(
                if (manual) "Chọn tỉnh / thành trong danh sách" else "Nơi sinh ở nước ngoài: nhập tọa độ",
                color = palette.accentText(accentColor),
                fontSize = 13.sp
            )
        }

        NatalField(
            value = utcText,
            onValueChange = { utcText = it.take(5); error = null },
            label = "Múi giờ nơi sinh (UTC+, Việt Nam = 7)",
            accentColor = accentColor,
            palette = palette,
            keyboardType = KeyboardType.Text,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Lưu ý: trước 1975 một số nơi ở miền Nam dùng múi giờ UTC+8; hãy đổi số này nếu giấy khai sinh ghi theo giờ đó.",
            fontSize = 11.5.sp,
            color = palette.textSecondary
        )

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (canCancel) {
                TextButton(onClick = onCancel) { Text("Hủy", color = palette.textSecondary) }
            }
            GlassPillButton(
                onClick = {
                    val d = dayText.toIntOrNull() ?: 0
                    val m = monthText.toIntOrNull() ?: 0
                    val y = yearText.toIntOrNull() ?: 0
                    val curYear = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.YEAR)
                    if (y !in 1900..curYear || m !in 1..12 || d !in 1..31) {
                        error = "Vui lòng nhập ngày sinh hợp lệ (1900–$curYear)."
                        return@GlassPillButton
                    }
                    try {
                        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
                            isLenient = false
                            clear()
                            set(y, m - 1, d)
                        }
                        if (cal.timeInMillis > TrueTime.now()) {
                            error = "Ngày sinh không thể ở tương lai."
                            return@GlassPillButton
                        }
                    } catch (_: Exception) {
                        error = "Ngày ${d}/${m}/${y} không tồn tại."
                        return@GlassPillButton
                    }
                    var hour = 12
                    var minute = 0
                    if (timeKnown) {
                        hour = hourText.toIntOrNull() ?: -1
                        // Chỉ nhập giờ, bỏ trống phút -> mặc định phút = 00
                        minute = if (minuteText.isBlank()) 0 else (minuteText.toIntOrNull() ?: -1)
                        if (hour !in 0..23 || minute !in 0..59) {
                            error = "Giờ sinh không hợp lệ (giờ 0–23, phút 0–59)."
                            return@GlassPillButton
                        }
                    }
                    val lat: Double
                    val lon: Double
                    val placeName: String
                    if (manual) {
                        lat = latText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
                        lon = lonText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
                        if (lat.isNaN() || lon.isNaN() || abs(lat) > 90.0 || abs(lon) > 180.0) {
                            error = "Tọa độ không hợp lệ (vĩ độ -90..90, kinh độ -180..180)."
                            return@GlassPillButton
                        }
                        placeName = String.format(Locale.US, "%.2f, %.2f", lat, lon)
                    } else {
                        val p = picked
                        if (p == null) {
                            error = "Vui lòng chọn nơi sinh trong danh sách gợi ý."
                            return@GlassPillButton
                        }
                        lat = p.lat
                        lon = p.lon
                        placeName = p.name
                    }
                    val utc = utcText.trim().replace(',', '.').toDoubleOrNull()
                    if (utc == null || utc < -12.0 || utc > 14.0) {
                        error = "Múi giờ không hợp lệ (từ -12 đến 14)."
                        return@GlassPillButton
                    }
                    onSave(
                        NatalProfile(
                            name = name.trim(),
                            day = d, month = m, year = y,
                            hour = hour, minute = minute, timeKnown = timeKnown,
                            placeName = placeName, lat = lat, lon = lon, utc = utc
                        )
                    )
                },
                accentColor = accentColor,
                palette = palette,
                style = GlassPillStyle.SOLID,
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Text("Xem bản đồ sao", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Kết quả
// ---------------------------------------------------------------------------------------------

@Composable
private fun NatalBlock(
    title: String,
    accentColor: Color,
    palette: AdaptivePalette,
    content: @Composable () -> Unit
) {
    // Không còn khung nền riêng: các phần ngăn cách nhau bằng thanh ngang mờ (giống Bát Tự)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        HorizontalDivider(color = palette.border)
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.accentText(accentColor))
        content()
    }
}

private fun natalPosText(lon: Double): String {
    val s = NATAL_SIGNS[NatalAstro.signIndexOf(lon)]
    return "${s.glyph} ${s.vi} ${NatalAstro.formatInSign(lon)}"
}

@Composable
private fun NatalChartResult(
    profile: NatalProfile,
    chart: NatalChart,
    accentColor: Color,
    palette: AdaptivePalette
) {
    val dateText = String.format(
        Locale.US, "%02d/%02d/%04d%s", profile.day, profile.month, profile.year,
        if (profile.timeKnown) String.format(Locale.US, " lúc %02d:%02d", profile.hour, profile.minute) else " (không rõ giờ)"
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(
                profile.name.ifBlank { "Bản đồ sao" },
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                "$dateText · ${profile.placeName}",
                fontSize = 12.5.sp,
                color = palette.textSecondary
            )
        }

        NatalWheel(chart = chart, accent = accentColor, palette = palette)

        if (!chart.hasHouses) {
            Text(
                "Vì không rõ giờ sinh nên chưa tính được Cung Mọc và 12 nhà. Vị trí Mặt Trăng tính tại 12:00 và có thể lệch tới ±6°.",
                fontSize = 12.sp,
                color = palette.textSecondary
            )
        }

        // Bộ ba chính
        NatalBlock("Bộ ba chính", accentColor, palette) {
            val sun = chart.pos(NatalPlanet.SUN)
            val moon = chart.pos(NatalPlanet.MOON)
            NatalReading(
                title = "${NatalPlanet.SUN.glyph} Mặt Trời ở ${NATAL_SIGNS[sun.signIndex].vi}",
                body = NatalTexts.sunInSign(sun.signIndex),
                palette = palette
            )
            NatalReading(
                title = "${NatalPlanet.MOON.glyph} Mặt Trăng ở ${NATAL_SIGNS[moon.signIndex].vi}",
                body = NatalTexts.moonInSign(moon.signIndex),
                palette = palette
            )
            if (chart.hasHouses) {
                val ascSign = NatalAstro.signIndexOf(chart.ascendant)
                NatalReading(
                    title = "Cung Mọc (ASC) ở ${NATAL_SIGNS[ascSign].vi}",
                    body = NatalTexts.ascInSign(ascSign),
                    palette = palette
                )
            }
        }

        // Cân bằng nguyên tố
        NatalBlock("Cân bằng nguyên tố", accentColor, palette) {
            val core = chart.planets.filter { it.planet != NatalPlanet.NODE }
            val el = IntArray(4)
            val mo = IntArray(3)
            core.forEach {
                el[natalSignElement(it.signIndex)]++
                mo[natalSignModality(it.signIndex)]++
            }
            Text(
                NatalTexts.ELEMENT_NAMES.indices.joinToString("  ·  ") { "${NatalTexts.ELEMENT_NAMES[it]} ${el[it]}" },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(NatalTexts.elementText(el), fontSize = 13.sp, color = palette.textSecondary)
            Text(
                NatalTexts.MODALITY_NAMES.indices.joinToString("  ·  ") { "${NatalTexts.MODALITY_NAMES[it]} ${mo[it]}" },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(NatalTexts.modalityText(mo), fontSize = 13.sp, color = palette.textSecondary)
        }

        // Vị trí các hành tinh
        NatalBlock("Vị trí các hành tinh", accentColor, palette) {
            chart.planets.forEach { p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(p.planet.glyph, fontSize = 17.sp, color = palette.textPrimary, modifier = Modifier.width(28.dp))
                    Text(
                        p.planet.vi + if (p.retrograde) " ℞" else "",
                        fontSize = 13.sp,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        natalPosText(p.longitude) + if (chart.hasHouses) " · Nhà ${p.house}" else "",
                        fontSize = 12.5.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.End
                    )
                }
            }
            if (chart.hasHouses) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "ASC (Cung Mọc): ${natalPosText(chart.ascendant)}   ·   MC (Thiên Đỉnh): ${natalPosText(chart.midheaven)}",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }
        }

        // 12 nhà
        if (chart.hasHouses) {
            NatalBlock(
                if (chart.placidus) "12 nhà (hệ Placidus)" else "12 nhà (hệ Nguyên cung)",
                accentColor,
                palette
            ) {
                for (i in 0 until 6) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Nhà ${i + 1}: ${natalPosText(chart.cusps[i])}",
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Nhà ${i + 7}: ${natalPosText(chart.cusps[i + 6])}",
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Góc chiếu
        NatalBlock("Góc chiếu chính", accentColor, palette) {
            if (chart.aspects.isEmpty()) {
                Text("Không có góc chiếu đáng kể.", fontSize = 13.sp, color = palette.textSecondary)
            }
            chart.aspects.take(10).forEach { a ->
                NatalReading(
                    title = "${a.a.glyph} ${a.a.vi}  ${a.type.vi}  ${a.b.glyph} ${a.b.vi}  (lệch ${String.format(Locale.US, "%.1f", a.orb)}°)",
                    body = NatalTexts.aspectText(a.a, a.b, a.type),
                    palette = palette
                )
            }
        }

        // Luận giải từng hành tinh
        NatalBlock("Luận giải chi tiết", accentColor, palette) {
            chart.planets.forEach { p ->
                val sign = NATAL_SIGNS[p.signIndex].vi
                val title = "${p.planet.glyph} ${p.planet.vi} ở $sign" +
                    if (chart.hasHouses) ", nhà ${p.house}" else ""
                val body = buildString {
                    append(NatalTexts.planetInSign(p.planet, p.signIndex))
                    if (chart.hasHouses) append(" ").append(NatalTexts.planetInHouse(p.planet, p.house))
                    if (p.retrograde) append(" ").append(NatalTexts.retrogradeNote())
                }
                NatalReading(title = title, body = body, palette = palette)
            }
        }

        Text(NatalTexts.DISCLAIMER, fontSize = 11.5.sp, color = palette.textSecondary)
    }
}

@Composable
private fun NatalReading(title: String, body: String, palette: AdaptivePalette) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
        Text(body, fontSize = 12.5.sp, color = palette.textSecondary)
    }
}

// ---------------------------------------------------------------------------------------------
// Bánh xe bản đồ sao
// ---------------------------------------------------------------------------------------------

private val ELEMENT_COLORS_INT = intArrayOf(
    0xFFE57373.toInt(), // Lửa
    0xFF81C784.toInt(), // Đất
    0xFF64B5F6.toInt(), // Khí
    0xFFB39DDB.toInt()  // Nước
)

private class NatalWheelColors(val line: Int, val text: Int, val sub: Int, val accent: Int)

private fun withAlpha(color: Int, alpha: Float): Int =
    ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24) or (color and 0x00FFFFFF)

/**
 * Vẽ bánh xe bản đồ sao lên một Canvas gốc của Android (dùng chung cho màn hình và thẻ ảnh).
 * [dp] = số pixel cho 1dp để mọi kích thước tỉ lệ theo [rOuter].
 */
private fun drawNatalWheel(
    nc: android.graphics.Canvas,
    cx: Float,
    cy: Float,
    rOuter: Float,
    chart: NatalChart,
    col: NatalWheelColors,
    dp: Float
) {
    val rBand = rOuter * 0.85f
    val rPlanet = rOuter * 0.69f
    val rHouseNum = rOuter * 0.50f
    val rAspect = rOuter * 0.42f
    val ref = if (chart.hasHouses) chart.ascendant else 0.0

    fun px(lon: Double, r: Float): Float = cx + r * cos(Math.toRadians(180.0 + (lon - ref))).toFloat()
    fun py(lon: Double, r: Float): Float = cy - r * sin(Math.toRadians(180.0 + (lon - ref))).toFloat()

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    fun line(color: Int, lonA: Double, rA: Float, lonB: Double, rB: Float, w: Float) {
        stroke.color = color
        stroke.strokeWidth = w
        nc.drawLine(px(lonA, rA), py(lonA, rA), px(lonB, rB), py(lonB, rB), stroke)
    }
    fun ring(color: Int, r: Float, w: Float) {
        stroke.color = color
        stroke.strokeWidth = w
        nc.drawCircle(cx, cy, r, stroke)
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    fun label(s: String, x: Float, y: Float, sizeDp: Float, color: Int, bold: Boolean = false) {
        textPaint.color = color
        textPaint.textSize = sizeDp * dp
        textPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val fm = textPaint.fontMetrics
        nc.drawText(s, x, y - (fm.ascent + fm.descent) / 2f, textPaint)
    }

    // vành ngoài, vành trong dải cung hoàng đạo và vòng góc chiếu
    ring(col.line, rOuter, 1.5f * dp)
    ring(col.line, rBand, 1f * dp)
    ring(withAlpha(col.line, 0.6f), rAspect, 1f * dp)

    // 12 cung: vạch chia + ký hiệu
    for (i in 0 until 12) {
        line(col.line, i * 30.0, rBand, i * 30.0, rOuter, 1f * dp)
        val mid = i * 30.0 + 15.0
        val rm = (rBand + rOuter) / 2f
        label(NATAL_SIGNS[i].glyph, px(mid, rm), py(mid, rm), 15f, ELEMENT_COLORS_INT[natalSignElement(i)])
    }

    // đỉnh các nhà, ASC và MC
    if (chart.hasHouses) {
        for (i in 0 until 12) {
            val cusp = chart.cusps[i]
            val isAngle = i == 0 || i == 3 || i == 6 || i == 9
            line(
                if (isAngle) col.accent else col.line,
                cusp, rAspect, cusp, rBand,
                (if (isAngle) 2f else 1f) * dp
            )
            val next = chart.cusps[(i + 1) % 12]
            val mid = cusp + NatalAstro.norm360(next - cusp) / 2.0
            label((i + 1).toString(), px(mid, rHouseNum), py(mid, rHouseNum), 10f, col.sub)
        }
        val ra = rBand * 0.93f
        label("ASC", px(chart.ascendant, ra), py(chart.ascendant, ra), 10.5f, col.accent, bold = true)
        label("MC", px(chart.midheaven, ra), py(chart.midheaven, ra), 10.5f, col.accent, bold = true)
    }

    // đường góc chiếu
    chart.aspects.forEach { a ->
        val color = when (a.type) {
            NatalAspectType.CONJUNCTION -> col.sub
            NatalAspectType.SEXTILE -> 0xFF4FC3F7.toInt()
            NatalAspectType.TRINE -> 0xFF66BB6A.toInt()
            NatalAspectType.SQUARE, NatalAspectType.OPPOSITION -> 0xFFEF5350.toInt()
        }
        line(
            withAlpha(color, 0.75f),
            chart.pos(a.a).longitude, rAspect,
            chart.pos(a.b).longitude, rAspect,
            1f * dp
        )
    }

    // hành tinh: dãn nhẹ góc hiển thị để không chồng lên nhau
    val items = chart.planets.sortedBy { NatalAstro.norm360(it.longitude - ref) }
    val disp = DoubleArray(items.size)
    val minGap = 8.5
    for (i in items.indices) {
        val base = NatalAstro.norm360(items[i].longitude - ref)
        disp[i] = if (i == 0) base else max(base, disp[i - 1] + minGap)
    }
    items.forEachIndexed { i, p ->
        val trueLon = p.longitude
        val showLon = ref + disp[i]
        line(withAlpha(col.text, 0.7f), trueLon, rBand, trueLon, rBand - 5f * dp, 1.2f * dp)
        if (abs(disp[i] - NatalAstro.norm360(trueLon - ref)) > 0.5) {
            line(withAlpha(col.text, 0.25f), trueLon, rBand - 5f * dp, showLon, rPlanet + 9f * dp, 0.8f * dp)
        }
        label(p.planet.glyph, px(showLon, rPlanet), py(showLon, rPlanet), 16f, col.text)
    }
}

@Composable
private fun NatalWheel(
    chart: NatalChart,
    accent: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    val col = NatalWheelColors(
        line = palette.border.toArgb(),
        text = palette.textPrimary.toArgb(),
        sub = palette.textSecondary.toArgb(),
        accent = accent.toArgb()
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val rOuter = size.width / 2f - 4.dp.toPx()
        drawNatalWheel(
            drawContext.canvas.nativeCanvas,
            size.width / 2f, size.height / 2f, rOuter, chart, col, 1.dp.toPx()
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Thẻ ảnh để tải về máy
// ---------------------------------------------------------------------------------------------

private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
    val lines = ArrayList<String>()
    var cur = ""
    for (word in text.split(" ")) {
        val trial = if (cur.isEmpty()) word else "$cur $word"
        if (paint.measureText(trial) <= maxWidth || cur.isEmpty()) {
            cur = trial
        } else {
            lines.add(cur)
            cur = word
        }
    }
    if (cur.isNotEmpty()) lines.add(cur)
    return lines
}

/** Câu đầu tiên của đoạn luận giải (cho vừa thẻ ảnh). */
private fun firstSentence(s: String): String {
    val i = s.indexOf(". ")
    return if (i > 0) s.substring(0, i + 1) else s
}

private fun renderNatalCardBitmap(chart: NatalChart, profile: NatalProfile): Bitmap {
    val w = 1080
    // Cao 2000 để chừa chỗ cho mã QR "Quét để tải app" ở góc dưới phải, bên dưới phần luận giải
    val h = 2000
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)

    // nền: dải màu xanh đêm + sao li ti (cố định theo hạt giống để thẻ nào cũng đẹp như nhau)
    val bg = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF0B1026.toInt(), 0xFF1B1842.toInt(), 0xFF0B1026.toInt()),
            null, Shader.TileMode.CLAMP
        )
    }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
    val rnd = java.util.Random(7L)
    val star = Paint(Paint.ANTI_ALIAS_FLAG)
    repeat(110) {
        star.color = withAlpha(0xFFFFFFFF.toInt(), 0.15f + rnd.nextFloat() * 0.5f)
        c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, 1.2f + rnd.nextFloat() * 2.6f, star)
    }

    val gold = 0xFFFFD54F.toInt()
    val white = 0xFFFFFFFF.toInt()
    val soft = 0xFFB8BCD6.toInt()
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    fun center(text: String, y: Float, size: Float, color: Int, bold: Boolean) {
        p.textAlign = Paint.Align.CENTER
        p.color = color
        p.textSize = size
        p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        c.drawText(text, w / 2f, y, p)
    }

    center("GIẢI MÃ BẢN ĐỒ SAO", 120f, 56f, gold, true)
    center(profile.name.ifBlank { "Bản đồ sao" }, 200f, 46f, white, true)
    val dateText = String.format(
        Locale.US, "%02d/%02d/%04d", profile.day, profile.month, profile.year
    ) + if (profile.timeKnown) String.format(Locale.US, " · %02d:%02d", profile.hour, profile.minute) else ""
    var sub = "$dateText · ${profile.placeName}"
    p.textSize = 30f
    while (sub.length > 8 && p.measureText(sub) > w - 120f) sub = sub.dropLast(2)
    center(sub, 250f, 30f, soft, false)

    // bánh xe
    val rOuter = 470f
    drawNatalWheel(
        c, w / 2f, 790f, rOuter, chart,
        NatalWheelColors(withAlpha(0xFFFFFFFF.toInt(), 0.35f), white, soft, gold),
        rOuter / 160f
    )

    // bộ ba chính
    val rows = ArrayList<Pair<String, String>>()
    val sun = chart.pos(NatalPlanet.SUN)
    val moon = chart.pos(NatalPlanet.MOON)
    rows.add(
        "${NatalPlanet.SUN.glyph} Mặt Trời ở ${NATAL_SIGNS[sun.signIndex].vi}" to
            firstSentence(NatalTexts.sunInSign(sun.signIndex))
    )
    rows.add(
        "${NatalPlanet.MOON.glyph} Mặt Trăng ở ${NATAL_SIGNS[moon.signIndex].vi}" to
            firstSentence(NatalTexts.moonInSign(moon.signIndex))
    )
    if (chart.hasHouses) {
        val a = NatalAstro.signIndexOf(chart.ascendant)
        rows.add("Cung Mọc ở ${NATAL_SIGNS[a].vi}" to firstSentence(NatalTexts.ascInSign(a)))
    }
    var y = 1345f
    rows.forEach { (title, body) ->
        p.textAlign = Paint.Align.LEFT
        p.color = gold
        p.textSize = 42f
        p.typeface = Typeface.DEFAULT_BOLD
        c.drawText(title, 80f, y, p)
        p.color = white
        p.textSize = 32f
        p.typeface = Typeface.DEFAULT
        wrapText(body, p, w - 160f).take(2).forEachIndexed { i, line ->
            c.drawText(line, 80f, y + 46f + i * 40f, p)
        }
        y += 140f
    }

    center("Thời tiết và Âm lịch · by Mr.Wind", h - 50f, 28f, soft, false)
    QrCodeGen.drawDownloadQr(c, w, h)
    return bmp
}
