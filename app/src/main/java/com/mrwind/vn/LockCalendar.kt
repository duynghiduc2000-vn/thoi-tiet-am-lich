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
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.result.PickVisualMediaRequest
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
    fun atBottom(c: Context) = prefs(c).getBoolean("bottom", false)
    fun setAtBottom(c: Context, v: Boolean) = prefs(c).edit().putBoolean("bottom", v).apply()
    fun blur(c: Context) = prefs(c).getBoolean("blur", true)
    fun setBlur(c: Context, v: Boolean) = prefs(c).edit().putBoolean("blur", v).apply()
    fun storeId(c: Context): String? = prefs(c).getString("store_id", null)
    fun setStoreId(c: Context, v: String?) = prefs(c).edit().putString("store_id", v).apply()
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
                // "Dần (3h-5h) • Mão (5h-7h)" -> "3–5h · 5–7h"
                val hours = Regex("\\((\\d+)h-(\\d+)h\\)").findAll(i.auspiciousHours)
                    .joinToString(" · ") { "${it.groupValues[1]}–${it.groupValues[2]}h" }
                listOf(
                    Section("", listOf(i.auspiciousDetail)),
                    Section("Giờ tốt", listOf(hours.ifEmpty { i.auspiciousHours }))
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

        drawCard(c, canvas, out, width, height, u)
        return out
    }

    private class Block(val layout: StaticLayout?, val gap: Float)

    /** Một thẻ gộp: ngày âm ở trên, nội dung đã chọn ở dưới. */
    private fun drawCard(c: Context, canvas: Canvas, image: Bitmap, width: Int, height: Int, u: Float) {
        val gold = 0xFFFFD75A.toInt()
        val white = 0xFFFFFFFF.toInt()
        val textWidth = (width - 64 * u).toInt()
        fun layout(value: String, size: Float, color: Int, bold: Boolean = false, lines: Int = 1): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            return StaticLayout.Builder.obtain(value, 0, value.length, paint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }

        val now = Calendar.getInstance(AppTz.local())
        val lunar = LunarCalendar.convertSolarToLunar(
            now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR)
        )
        val status = if (mode(c) == MODE_TODAY) {
            try {
                " · " + BirthdayHelper.getLunarUsefulInsightForToday(c).auspiciousStatus.removePrefix("Ngày ")
            } catch (_: Exception) {
                ""
            }
        } else ""
        val leap = if (lunar.isLeap) " nhuận" else ""
        val blocks = mutableListOf(
            Block(layout("${lunar.day} tháng ${lunar.month}$leap · ${lunar.yearCanChi}", 24f, gold, true), 0f),
            Block(layout("Âm lịch · Ngày ${lunar.dayCanChi}$status", 13f, white), 2 * u)
        )
        var used = blocks.sumOf { (it.layout!!.height + it.gap).toDouble() }.toFloat()

        // Chừa phía trên cho đồng hồ, phía dưới cho thông báo và mở khóa
        val minTop = height * 0.33f
        val maxBottom = height * 0.85f
        val room = maxBottom - minTop - 32 * u
        var divided = false
        for (section in sections(c)) {
            val pending = mutableListOf<Block>()
            if (!divided) pending += Block(null, 24 * u) // đường kẻ ngăn phần lịch và nội dung
            if (section.title.isNotEmpty()) pending += Block(layout(section.title, 13f, gold, true), if (divided) 10 * u else 0f)
            var extra = pending.sumOf { ((it.layout?.height ?: 0) + it.gap).toDouble() }.toFloat()
            var lines = 0
            for (line in section.lines) {
                val block = Block(layout(line, 14f, white, lines = 2), 4 * u)
                val h = block.layout!!.height + block.gap
                if (used + extra + h > room) break
                pending += block
                extra += h
                lines++
            }
            if (lines == 0) break
            blocks += pending
            used += extra
            divided = true
        }

        val cardHeight = used + 32 * u
        val top = if (atBottom(c)) maxBottom - cardHeight
        else (height * 0.40f).coerceAtMost(maxBottom - cardHeight).coerceAtLeast(minTop)
        val rect = RectF(14 * u, top, width - 14 * u, top + cardHeight)
        val radius = 24 * u
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val blurred = blur(c)
        if (blurred) drawBlur(canvas, image, rect, radius)
        paint.color = if (blurred) 0x6B14100E else 0x9E14100E.toInt()
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = u
        paint.color = 0x38FFFFFF
        canvas.drawRoundRect(rect, radius, radius, paint)

        var y = top + 16 * u
        for (block in blocks) {
            val text = block.layout
            if (text == null) {
                paint.style = Paint.Style.FILL
                paint.color = 0x40FFFFFF
                canvas.drawRect(32 * u, y + block.gap / 2, width - 32 * u, y + block.gap / 2 + u, paint)
                y += block.gap
                continue
            }
            y += block.gap
            canvas.save()
            canvas.translate(32 * u, y)
            text.draw(canvas)
            canvas.restore()
            y += text.height
        }
    }

    /** Làm nhòe vùng ảnh sau thẻ: thu nhỏ dần rồi phóng lại (chạy được trên mọi phiên bản Android). */
    private fun drawBlur(canvas: Canvas, image: Bitmap, rect: RectF, radius: Float) {
        val left = rect.left.toInt().coerceAtLeast(0)
        val top = rect.top.toInt().coerceAtLeast(0)
        val w = (rect.right.toInt() - left).coerceAtMost(image.width - left)
        val h = (rect.bottom.toInt() - top).coerceAtMost(image.height - top)
        if (w <= 0 || h <= 0) return
        var small = Bitmap.createBitmap(image, left, top, w, h)
        repeat(4) {
            small = Bitmap.createScaledBitmap(small, max(1, small.width / 2), max(1, small.height / 2), true)
        }
        repeat(2) {
            small = Bitmap.createScaledBitmap(small, small.width * 2, small.height * 2, true)
        }
        val path = android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(small, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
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

/** Thẻ kính giống các thẻ khác trong app. */
@Composable
private fun LockCard(accentColor: Color, palette: AdaptivePalette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.cardBg.copy(alpha = 0.45f))
            .glassSurface(palette, accentColor, 24.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
internal fun LockCalendarPage(
    accentColor: Color,
    palette: AdaptivePalette,
    backdrop: @Composable () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(LockCalendar.isEnabled(app)) }
    var mode by remember { mutableIntStateOf(LockCalendar.mode(app)) }
    var atBottom by remember { mutableStateOf(LockCalendar.atBottom(app)) }
    var blur by remember { mutableStateOf(LockCalendar.blur(app)) }
    var dim by remember { mutableFloatStateOf(LockCalendar.dim(app)) }
    var version by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var cropStoreId by remember { mutableStateOf<String?>(null) }
    var storeId by remember { mutableStateOf(LockCalendar.storeId(app)) }
    // Trạng thái riêng cho pop-up kho ảnh, không đụng tới ảnh nền trong app
    val store = remember { AppBackgroundState(context) }
    val (screenW, screenH) = remember { LockCalendar.screenSize(context) }
    val aspect = screenW.toFloat() / screenH
    val accent = palette.accentText(accentColor)

    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()

    store.useStoreImage = { item ->
        if (store.downloadingId == null) {
            store.downloadingId = item.id
            scope.launch {
                val bitmap = WallpaperStore.fetchImage(app, item)?.let {
                    withContext(Dispatchers.IO) { LockCalendar.decode(app, Uri.fromFile(it)) }
                }
                if (bitmap == null) toast("Không tải được ảnh, hãy kiểm tra mạng")
                else if (store.showStore) {
                    cropStoreId = item.id
                    cropSource = bitmap
                }
                store.downloadingId = null
            }
        }
    }

    BackHandler { onClose() }

    LaunchedEffect(mode, dim, version, atBottom, blur) {
        delay(150)
        preview = withContext(Dispatchers.IO) {
            val photo = LockCalendar.photoFile(app).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            LockCalendar.render(app, photo, 540, (540 / aspect).toInt())
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val bitmap = withContext(Dispatchers.IO) { LockCalendar.decode(app, uri) }
            if (bitmap == null) toast("Không mở được ảnh này, hãy chọn ảnh khác")
            cropStoreId = null
            cropSource = bitmap
        }
    }

    Box(
        Modifier.fillMaxSize().background(palette.screenBg).background(palette.screenBrush)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Màn hình khóa", Modifier.weight(1f), color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier.size(48.dp).glassSurface(palette, accentColor, 16.dp)
                        .clip(RoundedCornerShape(16.dp)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                preview?.let {
                    Image(
                        it.asImageBitmap(), "Xem trước",
                        Modifier.fillMaxWidth(0.55f).aspectRatio(aspect).clip(RoundedCornerShape(22.dp))
                    )
                }
                LockCard(accentColor, palette) {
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
                }
                LockCard(accentColor, palette) {
                    Text("Hiện cùng lịch", color = accent, fontWeight = FontWeight.Bold)
                    listOf("Bản tin sáng", "Hôm nay cần biết", "Sự kiện và việc cần làm").forEachIndexed { i, label ->
                        GlassPillButton(
                            onClick = {
                                mode = i
                                LockCalendar.setMode(app, i)
                                LockCalendar.refreshAsync(app)
                            },
                            accentColor = accentColor,
                            palette = palette,
                            style = if (mode == i) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) { Text(label, fontWeight = FontWeight.Bold) }
                    }
                }
                LockCard(accentColor, palette) {
                    Text("Vị trí thẻ", color = accent, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("Giữa" to false, "Dưới" to true).forEach { (label, bottom) ->
                            GlassPillButton(
                                onClick = {
                                    atBottom = bottom
                                    LockCalendar.setAtBottom(app, bottom)
                                    LockCalendar.refreshAsync(app)
                                },
                                accentColor = accentColor,
                                palette = palette,
                                style = if (atBottom == bottom) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) { Text(label, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Làm nhòe sau thẻ", Modifier.weight(1f), color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Switch(checked = blur, onCheckedChange = {
                            blur = it
                            LockCalendar.setBlur(app, it)
                            LockCalendar.refreshAsync(app)
                        })
                    }
                }
                LiquidGlassVolumeSlider(
                    volume = dim / 0.7f,
                    accentColor = accentColor,
                    palette = palette,
                    onVolumeChange = { dim = it * 0.7f },
                    title = "Độ tối ảnh",
                    valueText = "${(dim * 100).roundToInt()}%",
                    onChangeFinished = {
                        LockCalendar.setDim(app, dim)
                        LockCalendar.refreshAsync(app)
                    }
                )
                // Lưu độ tối ngay để khung xem trước vẽ đúng
                SideEffect { LockCalendar.setDim(app, dim) }
                LockCard(accentColor, palette) {
                    GlassPillButton(
                        onClick = { store.showStore = true },
                        accentColor = accentColor,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("🖼️ Kho ảnh theo chủ đề", color = palette.textPrimary, fontWeight = FontWeight.Bold) }
                    GlassPillButton(
                        onClick = { choosing = true },
                        accentColor = accentColor,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("📷 Đổi ảnh", color = palette.textPrimary, fontWeight = FontWeight.Bold) }
                }
            }
        }

        AnimatedPopupOverlay(visible = choosing, onDismiss = { choosing = false }, dismissOnBackdropClick = true) {
            LiquidGlassPopupSurface(palette = palette, moreOpaque = true) {
                Column(
                    Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Chọn ảnh", style = MaterialTheme.typography.titleMedium, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                    listOf("🖼️ Kho ảnh theo chủ đề", "📱 Ảnh trên máy").forEachIndexed { i, label ->
                        GlassPillButton(
                            onClick = {
                                choosing = false
                                if (i == 0) store.showStore = true
                                else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text(label, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold) }
                    }
                    GlassPopupOutlinedButton(
                        palette = palette,
                        accentColor = accentColor,
                        onClick = { choosing = false },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        AnimatedPopupOverlay(visible = store.showStore, onDismiss = { store.showStore = false }) {
            WallpaperStoreCard(store, accentColor, palette, inUseId = storeId)
        }

        // Đặt sau kho ảnh để khung căn ảnh hiện đè lên trên
        AnimatedPopupOverlay(visible = cropSource != null, onDismiss = {}, onBack = { cropSource = null }) {
            val source = cropSource
            if (source != null) {
                val crop = rememberPhotoCropState(source)
                LaunchedEffect(crop.frame) { crop.fillFrame() }
                val frameHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
                LiquidGlassPopupSurface(palette = palette) {
                    Column(
                        Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Căn ảnh nền", style = MaterialTheme.typography.titleMedium, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                        PhotoCropFrame(crop, Modifier.width(frameHeight * aspect), aspect)
                        GlassPillButton(
                            onClick = {
                                val result = crop.toBitmap(screenW)
                                if (result != null && LockCalendar.savePhoto(app, result)) {
                                    storeId = cropStoreId
                                    LockCalendar.setStoreId(app, storeId)
                                    version++
                                    cropSource = null
                                    store.showStore = false
                                } else toast("Không lưu được ảnh")
                            },
                            accentColor = accentColor,
                            palette = palette,
                            style = GlassPillStyle.SOLID,
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) { Text("Xong", fontWeight = FontWeight.Bold) }
                        GlassPopupOutlinedButton(
                            palette = palette,
                            accentColor = accentColor,
                            onClick = { cropSource = null },
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) { Text("Hủy", color = palette.popupTextPrimary) }
                    }
                }
            }
        }
    }

    // Đổi ảnh xong thì cập nhật luôn hình khóa đang bật
    LaunchedEffect(version) { if (version > 0) LockCalendar.refreshAsync(app) }
}
