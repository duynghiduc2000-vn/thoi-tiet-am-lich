package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.max

/*
 * Màn hình khóa: vẽ ảnh có lịch dương + âm và 1 trong 3 nội dung, đặt làm hình nền khóa,
 * tự vẽ lại sau 0 giờ, sau khi khởi động máy và khi rời app.
 */
object LockCalendar {
    const val MODE_BRIEF = 0
    const val MODE_TODAY = 1
    const val MODE_EVENTS = 2
    private const val ACTION_DAILY = "com.mrwind.vn.LOCK_CALENDAR_DAILY"

    private fun prefs(c: Context) = c.getSharedPreferences("lock_calendar", Context.MODE_PRIVATE)
    fun isEnabled(c: Context) = prefs(c).getBoolean("enabled", false)
    fun mode(c: Context) = prefs(c).getInt("mode", MODE_BRIEF)
    fun setMode(c: Context, v: Int) = prefs(c).edit().putInt("mode", v).apply()
    fun dim(c: Context) = prefs(c).getFloat("dim", 0.3f)
    fun setDim(c: Context, v: Float) = prefs(c).edit().putFloat("dim", v).apply()
    fun photoFile(c: Context) = File(c.filesDir, "lock_photo.jpg")

    fun savePhoto(c: Context, bitmap: Bitmap): Boolean = try {
        val tmp = File(c.filesDir, "lock_photo.tmp")
        val ok = tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        ok && tmp.renameTo(photoFile(c))
    } catch (_: Exception) {
        false
    }

    /** Đọc ảnh đã thu nhỏ (cạnh dài khoảng 2400 px), xoay đúng chiều trên Android 9+. */
    fun decode(c: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / 2400))
            }
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            o.inSampleSize = max(1, max(o.outWidth, o.outHeight) / 2400)
            o.inJustDecodeBounds = false
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        }
    } catch (_: Exception) {
        null
    }

    private class Section(val title: String, val lines: List<String>)

    private fun sections(c: Context): List<Section> = try {
        when (mode(c)) {
            MODE_BRIEF -> {
                val rows = MorningBriefHelper.rows(MorningBriefHelper.build(c)).filter { !it.empty }
                listOf(Section("Bản tin sáng", rows.map { "${it.emoji} ${it.label}: ${it.text}" }))
            }
            MODE_TODAY -> {
                val i = BirthdayHelper.getLunarUsefulInsightForToday(c)
                listOf(
                    Section(
                        "Hôm nay cần biết",
                        listOf("Ngày ${i.dayCanChi} · ${i.auspiciousStatus}", i.auspiciousDetail, "Giờ tốt: ${i.auspiciousHours}")
                    )
                )
            }
            else -> {
                val events = UpcomingEvents.next(c, 3, false).map {
                    "${it.title} · " + if (it.daysLeft == 0) "hôm nay" else "còn ${it.daysLeft} ngày"
                }
                val todos = TodoHelper.ensureCurrentDayOrReset(c).filter { !it.isDone }.take(3)
                    .map { "${it.timeFormatted} ${it.title}" }
                listOf(Section("Sự kiện sắp tới", events), Section("Việc cần làm", todos))
            }
        }.filter { it.lines.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }

    /** Vẽ ảnh khóa. [photo] null thì dùng nền chuyển màu. */
    fun render(c: Context, photo: Bitmap?, width: Int, height: Int): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val u = width / 390f
        if (photo != null) {
            val s = max(width.toFloat() / photo.width, height.toFloat() / photo.height)
            val w = photo.width * s
            val h = photo.height * s
            canvas.drawBitmap(photo, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), paint)
        } else {
            paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF262A3A.toInt(), 0xFF4A3A2E.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        }
        canvas.drawColor((dim(c) * 255).toInt() shl 24)

        val gold = 0xFFFFD75A.toInt()
        val white = 0xFFFFFFFF.toInt()
        fun card(top: Float, h: Float) {
            paint.color = 0xB8191412.toInt()
            canvas.drawRoundRect(RectF(16 * u, top, width - 16 * u, top + h), 20 * u, 20 * u, paint)
        }
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun center(s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
            text.textSize = size * u
            text.color = color
            text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            text.textAlign = Paint.Align.CENTER
            canvas.drawText(s, x, y, text)
        }

        val now = Calendar.getInstance(AppTz.local())
        val d = now.get(Calendar.DAY_OF_MONTH)
        val m = now.get(Calendar.MONTH) + 1
        val y = now.get(Calendar.YEAR)
        val weekday = now.get(Calendar.DAY_OF_WEEK).let {
            if (it == Calendar.SUNDAY) "Chủ Nhật" else listOf("Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy")[it - 2].let { n -> "Thứ $n" }
        }
        val lunar = LunarCalendar.convertSolarToLunar(d, m, y)

        // Chừa khoảng 27% phía trên cho đồng hồ của máy
        var top = height * 0.27f
        card(top, 120 * u)
        val left = width * 0.29f
        val right = width * 0.71f
        center(weekday, left, top + 28 * u, 14f, white)
        center("$d", left, top + 82 * u, 52f, white, true)
        center("Tháng $m, $y", left, top + 106 * u, 13f, white)
        center("Âm lịch", right, top + 28 * u, 14f, gold)
        center("${lunar.day}", right, top + 82 * u, 52f, gold, true)
        center("Tháng ${lunar.month}${if (lunar.isLeap) " nhuận" else ""}, ${lunar.yearCanChi}", right, top + 106 * u, 13f, white)
        top += 130 * u

        val limit = height * 0.83f // phần dưới dành cho thông báo và mở khóa
        val textWidth = (width - 64 * u).toInt()
        for (section in sections(c)) {
            text.textAlign = Paint.Align.LEFT
            text.typeface = Typeface.DEFAULT
            text.textSize = 14 * u
            text.color = white
            val layouts = mutableListOf<StaticLayout>()
            var h = 40 * u
            for (line in section.lines) {
                val l = StaticLayout.Builder.obtain(line, 0, line.length, text, textWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
                if (top + h + l.height + 10 * u > limit) break
                layouts += l
                h += l.height + 4 * u
            }
            if (layouts.isEmpty()) break
            h += 8 * u
            card(top, h)
            // TextPaint dùng chung cho các StaticLayout nên vẽ nội dung trước, tiêu đề sau
            var ly = top + 36 * u
            for (l in layouts) {
                canvas.save()
                canvas.translate(32 * u, ly)
                l.draw(canvas)
                canvas.restore()
                ly += l.height + 4 * u
            }
            text.color = gold
            text.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(section.title, 32 * u, top + 26 * u, text)
            top += h + 10 * u
        }
        return out
    }

    fun screenSize(c: Context): Pair<Int, Int> {
        val dm = c.resources.displayMetrics
        if (Build.VERSION.SDK_INT >= 30) {
            val b = (c.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).maximumWindowMetrics.bounds
            return minOf(b.width(), b.height()) to max(b.width(), b.height())
        }
        return minOf(dm.widthPixels, dm.heightPixels) to max(dm.widthPixels, dm.heightPixels)
    }

    private fun currentPhoto(c: Context): Bitmap? =
        photoFile(c).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Vẽ và đặt làm hình khóa. Gọi trên luồng nền. */
    @Synchronized
    fun apply(c: Context): Boolean = try {
        val (w, h) = screenSize(c)
        val bitmap = render(c, currentPhoto(c), w, h)
        // Ảnh không đổi thì không ghi lại hình nền
        val pixels = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        val signature = pixels.contentHashCode()
        if (prefs(c).getInt("signature", 0) == signature) {
            true
        } else {
            val ok = WallpaperManager.getInstance(c).setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK) != 0
            if (ok) prefs(c).edit().putInt("signature", signature).apply()
            ok
        }
    } catch (_: Exception) {
        false
    }

    fun enable(c: Context): Boolean {
        prefs(c).edit().putBoolean("enabled", true).remove("signature").apply()
        val ok = apply(c)
        if (ok) schedule(c) else prefs(c).edit().putBoolean("enabled", false).apply()
        return ok
    }

    /** Tắt: màn hình khóa quay về dùng chung hình nền màn hình chính. */
    fun disable(c: Context) {
        prefs(c).edit().putBoolean("enabled", false).remove("signature").apply()
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarmIntent(c))
        try {
            WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_LOCK)
        } catch (_: Exception) {
        }
    }

    fun refreshAsync(c: Context, onDone: () -> Unit = {}) {
        val app = c.applicationContext
        if (!isEnabled(app)) return onDone()
        Thread {
            try {
                apply(app)
                schedule(app)
            } finally {
                onDone()
            }
        }.start()
    }

    private fun alarmIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 7301, Intent(c, LockCalendarReceiver::class.java).setAction(ACTION_DAILY),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun schedule(c: Context) {
        val next = Calendar.getInstance(AppTz.local()).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 1); set(Calendar.SECOND, 0)
        }
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, alarmIntent(c))
    }
}

class LockCalendarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        LockCalendar.refreshAsync(context) { pending.finish() }
    }
}

@Composable
internal fun LockCalendarPage(accentColor: Color, palette: AdaptivePalette, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(LockCalendar.isEnabled(app)) }
    var mode by remember { mutableIntStateOf(LockCalendar.mode(app)) }
    var dim by remember { mutableFloatStateOf(LockCalendar.dim(app)) }
    var version by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var themes by remember { mutableStateOf<List<WallpaperTheme>?>(null) }
    var showStore by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    val (screenW, screenH) = remember { LockCalendar.screenSize(context) }
    val aspect = screenW.toFloat() / screenH
    val accent = palette.accentText(accentColor)

    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()

    BackHandler {
        when {
            cropSource != null -> cropSource = null
            showStore -> showStore = false
            else -> onClose()
        }
    }

    LaunchedEffect(mode, dim, version) {
        delay(150)
        preview = withContext(Dispatchers.IO) {
            val photo = LockCalendar.photoFile(app).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            LockCalendar.render(app, photo, 540, (540 / aspect).toInt())
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            cropSource = withContext(Dispatchers.IO) { LockCalendar.decode(app, uri) }
            if (cropSource == null) toast("Không đọc được ảnh")
        }
    }

    Box(
        Modifier.fillMaxSize().background(palette.screenBg).background(palette.screenBrush)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            @Composable
            fun pill(label: String, onClick: () -> Unit) {
                GlassPillButton(
                    onClick = onClick, accentColor = accentColor, palette = palette,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold) }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Màn hình khóa", Modifier.weight(1f), color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onClose) { Text("✕", color = accent, fontSize = 22.sp) }
            }

            val crop = cropSource
            val store = themes
            when {
                crop != null -> {
                    val state = rememberPhotoCropState(crop)
                    LaunchedEffect(state.frame) { state.fillFrame() }
                    Text("Kéo và chụm để căn ảnh", color = palette.textPrimary)
                    PhotoCropFrame(state, Modifier.fillMaxWidth(0.72f), aspect)
                    pill("Dùng ảnh này") {
                        val result = state.toBitmap(screenW)
                        if (result != null && LockCalendar.savePhoto(app, result)) {
                            version++
                            cropSource = null
                        } else toast("Không lưu được ảnh")
                    }
                    pill("Hủy") { cropSource = null }
                }
                showStore -> {
                    pill("‹ Quay lại") { showStore = false }
                    if (store == null) Text(if (busy) "Đang tải kho ảnh…" else "Không tải được kho ảnh", color = palette.textPrimary)
                    store?.forEach { theme ->
                        Text(theme.name, color = accent, fontWeight = FontWeight.Bold)
                        theme.items.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { item ->
                                    val image by produceState(WallpaperStore.cachedPreview(item, false), item) {
                                        value = WallpaperStore.loadPreview(app, item)
                                    }
                                    Box(
                                        Modifier.weight(1f).aspectRatio(0.6f).clip(RoundedCornerShape(12.dp))
                                            .background(palette.cardBg)
                                            .clickable(enabled = !busy) {
                                                busy = true
                                                scope.launch {
                                                    val file = WallpaperStore.fetchImage(app, item)
                                                    cropSource = file?.let {
                                                        withContext(Dispatchers.IO) { LockCalendar.decode(app, Uri.fromFile(it)) }
                                                    }
                                                    busy = false
                                                    if (cropSource == null) toast("Không tải được ảnh") else showStore = false
                                                }
                                            }
                                    ) {
                                        image?.let {
                                            Image(it, item.name, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                else -> {
                    preview?.let {
                        Image(it.asImageBitmap(), "Xem trước", Modifier.fillMaxWidth(0.55f).aspectRatio(aspect).clip(RoundedCornerShape(20.dp)))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Bật màn hình khóa", Modifier.weight(1f), color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Switch(checked = enabled, enabled = !busy, onCheckedChange = { on ->
                            busy = true
                            scope.launch {
                                withContext(Dispatchers.IO) { if (on) LockCalendar.enable(app) else LockCalendar.disable(app) }
                                enabled = LockCalendar.isEnabled(app)
                                if (on && !enabled) toast("Máy không cho đặt hình khóa")
                                busy = false
                            }
                        })
                    }
                    Text("Hiện cùng lịch (chọn 1)", Modifier.fillMaxWidth(), color = accent, fontWeight = FontWeight.Bold)
                    listOf("Bản tin sáng", "Hôm nay cần biết", "Sự kiện và việc cần làm").forEachIndexed { i, label ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                mode = i
                                LockCalendar.setMode(app, i)
                                LockCalendar.refreshAsync(app)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = mode == i, onClick = null, modifier = Modifier.padding(8.dp))
                            Text(label, color = palette.textPrimary)
                        }
                    }
                    Text("Độ tối ảnh", Modifier.fillMaxWidth(), color = palette.textPrimary)
                    Slider(
                        value = dim, valueRange = 0f..0.7f,
                        onValueChange = { dim = it },
                        onValueChangeFinished = {
                            LockCalendar.setDim(app, dim)
                            LockCalendar.refreshAsync(app)
                        }
                    )
                    // Lưu độ tối ngay để khung xem trước vẽ đúng
                    SideEffect { LockCalendar.setDim(app, dim) }
                    pill("Chọn ảnh") { choosing = true }
                }
            }
        }

        if (choosing) {
            AlertDialog(
                onDismissRequest = { choosing = false },
                title = { Text("Chọn ảnh") },
                text = {
                    Column {
                        TextButton(onClick = {
                            choosing = false
                            showStore = true
                            busy = true
                            scope.launch {
                                themes = WallpaperStore.loadThemes(app)
                                busy = false
                            }
                        }) { Text("🎨 Kho ảnh có sẵn") }
                        TextButton(onClick = {
                            choosing = false
                            picker.launch("image/*")
                        }) { Text("📱 Ảnh trên máy") }
                    }
                },
                confirmButton = { TextButton(onClick = { choosing = false }) { Text("Hủy") } }
            )
        }
    }

    // Đổi ảnh xong thì cập nhật luôn hình khóa đang bật
    LaunchedEffect(version) { if (version > 0) LockCalendar.refreshAsync(app) }
}
