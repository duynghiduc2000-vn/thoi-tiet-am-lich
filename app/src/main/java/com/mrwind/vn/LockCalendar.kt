package com.mrwind.vn

import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.conflate
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import android.graphics.Rect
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
    fun atTop(c: Context) = prefs(c).getBoolean("top", false)
    /** Chọn Trên / Giữa / Dưới (không bật cái nào là Giữa). */
    fun setAnchor(c: Context, top: Boolean, bottom: Boolean) =
        prefs(c).edit().putBoolean("top", top).putBoolean("bottom", bottom).putBoolean("custom_pos", false).apply()
    fun blur(c: Context) = prefs(c).getBoolean("blur", true)
    fun setBlur(c: Context, v: Boolean) = prefs(c).edit().putBoolean("blur", v).apply()
    // Vị trí tùy chỉnh. Các số là tỉ lệ so với chiều cao màn hình; last/min/max do lần vẽ gần nhất ghi lại
    fun customPos(c: Context) = prefs(c).getBoolean("custom_pos", false)
    fun clearCustomPos(c: Context) = prefs(c).edit().putBoolean("custom_pos", false).apply()
    /** [direction]: -1 lên, +1 xuống. Đang ở Trên / Giữa / Dưới thì bắt đầu từ đúng chỗ thẻ đang đứng. */
    fun nudge(c: Context, direction: Int) {
        val p = prefs(c)
        val lo = p.getFloat("pos_min", 0f)
        val hi = max(lo, p.getFloat("pos_max", 0.6f))
        val base = if (customPos(c)) p.getFloat("pos", 0.4f) else p.getFloat("pos_last", 0.4f)
        val next = (base.coerceIn(lo, hi) + direction * 0.02f).coerceIn(lo, hi)
        p.edit().putFloat("pos", next).putBoolean("custom_pos", true).apply()
    }
    /** "Làm mờ ảnh": làm mờ toàn bộ ảnh nền đã chọn. */
    fun photoBlur(c: Context) = prefs(c).getBoolean("photo_blur", false)
    fun setPhotoBlur(c: Context, v: Boolean) = prefs(c).edit().putBoolean("photo_blur", v).apply()
    /** "Độ mờ ảnh": 0..1, mặc định ở giữa. */
    fun photoBlurAmount(c: Context) = prefs(c).getFloat("photo_blur_amount", 0.5f)
    fun setPhotoBlurAmount(c: Context, v: Float) = prefs(c).edit().putFloat("photo_blur_amount", v).apply()
    /** "Hiện khung" của thẻ lịch. */
    fun cardFrame(c: Context) = prefs(c).getBoolean("card_frame", true)
    fun setCardFrame(c: Context, v: Boolean) = prefs(c).edit().putBoolean("card_frame", v).apply()
    /** Làm nhòe của khung trên (QR / quote / thời tiết) được giữ lại khi thẻ lịch tắt khung. */
    fun topBlur(c: Context) = prefs(c).getBoolean("top_blur", false)
    fun setTopBlur(c: Context, v: Boolean) = prefs(c).edit().putBoolean("top_blur", v).apply()
    // Nền thẻ là tranh theo vị trí. Không ghi đè màu thẻ, làm nhòe, bản đồ, họa tiết để tắt đi là trở lại như cũ
    const val SCENE_NONE = 0
    const val SCENE_PHAO_HOA = 1
    const val SCENE_TRANG_TET = 2
    const val SCENE_CAY_NEU = 3
    const val SCENE_CHO_HOA = 4
    const val SCENE_TET = 5
    const val SCENE_DI_CAY = 6
    const val SCENE_SUM_VAY = 7
    val SCENE_NAMES = listOf("Không", "Địa danh", "Trăng Tết", "Cây nêu", "Chợ hoa", "Tết", "Đi cày", "Sum vầy")

    // Bản cũ chỉ có công tắc "place_scene": đang bật thì chuyển thành nền Pháo hoa
    fun sceneKind(c: Context) = prefs(c).getInt("scene_kind", if (prefs(c).getBoolean("place_scene", false)) SCENE_PHAO_HOA else SCENE_NONE)
    fun setSceneKind(c: Context, v: Int) = prefs(c).edit().putInt("scene_kind", v).apply()
    fun placeScene(c: Context) = sceneKind(c) != SCENE_NONE
    fun birthdayOn(c: Context) = prefs(c).getBoolean("birthday_deco", false)
    fun setBirthdayOn(c: Context, v: Boolean) = prefs(c).edit().putBoolean("birthday_deco", v).apply()

    /** Đã bật "Mừng sinh nhật" và hôm nay đúng ngày sinh trong Thông tin cá nhân. */
    private fun birthdayToday(c: Context): Boolean = birthdayOn(c) && try {
        PersonalInfoStore.load(c)?.let { PersonalInfoHelper.isBirthdayToday(it) } == true
    } catch (_: Exception) {
        false
    }

    /** Màu thẻ lúc vẽ: ngày sinh nhật mà đang chọn nền thì tạm về kính gốc. */
    private fun drawColor(c: Context) = if (birthdayToday(c) && placeScene(c)) 0 else cardColor(c)
    fun showQr(c: Context) = prefs(c).getBoolean("qr", false)
    // Mã QR và Câu Quote dùng chung một chỗ: bật cái này thì tắt cái kia
    fun setShowQr(c: Context, v: Boolean) {
        val edit = prefs(c).edit().putBoolean("qr", v)
        if (v) edit.putBoolean("quote", false).putBoolean("weather", false)
        edit.apply()
    }
    fun qrFrame(c: Context) = prefs(c).getBoolean("qr_frame", true)
    fun setQrFrame(c: Context, v: Boolean) = prefs(c).edit().putBoolean("qr_frame", v).apply()

    // Thẻ Thời tiết và vị trí dùng chung chỗ với mã QR và Câu Quote
    fun showWeather(c: Context) = prefs(c).getBoolean("weather", false)
    fun setShowWeather(c: Context, v: Boolean) {
        val edit = prefs(c).edit().putBoolean("weather", v)
        if (v) edit.putBoolean("qr", false).putBoolean("quote", false)
        edit.apply()
    }

    fun weatherPlace(c: Context) = prefs(c).getBoolean("weather_place", true)
    fun setWeatherPlace(c: Context, v: Boolean) = prefs(c).edit().putBoolean("weather_place", v).apply()
    fun weatherFrame(c: Context) = prefs(c).getBoolean("weather_frame", true)
    fun setWeatherFrame(c: Context, v: Boolean) = prefs(c).edit().putBoolean("weather_frame", v).apply()

    /** "Hiển thị lịch": thẻ lịch âm. Luôn phải còn ít nhất lịch hoặc 1 trong 3 thẻ thời tiết / mã QR / quote. */
    fun showCalendar(c: Context) = prefs(c).getBoolean("calendar", true)
    private fun hasTop(c: Context) =
        (showQr(c) && QrCodeRenderer.bankCard(c) != null) || showWeather(c) || showQuote(c)

    fun setShowCalendar(c: Context, v: Boolean) {
        prefs(c).edit().putBoolean("calendar", v).apply()
        if (v) return
        if (!hasTop(c)) setShowWeather(c, true) else fillEmptyQuote(c)
    }

    /** Gọi sau khi tắt thời tiết / QR / quote: tắt hết cả ba thì bật lại lịch. */
    fun keepSomething(c: Context) {
        if (!showCalendar(c) && !hasTop(c)) prefs(c).edit().putBoolean("calendar", true).apply()
    }

    /** Lịch đang tắt mà quote chưa có chữ thì bật "Quote theo ngày" để màn hình khóa không trống. */
    fun fillEmptyQuote(c: Context) {
        if (!showCalendar(c) && showQuote(c) && !quoteDaily(c) && quoteText(c).isBlank()) setQuoteDaily(c, true)
    }

    const val QUOTE_MAX = 50
    fun showQuote(c: Context) = prefs(c).getBoolean("quote", false)
    fun setShowQuote(c: Context, v: Boolean) {
        val edit = prefs(c).edit().putBoolean("quote", v)
        if (v) edit.putBoolean("qr", false).putBoolean("weather", false)
        edit.apply()
    }
    fun quoteText(c: Context) = prefs(c).getString("quote_text", "") ?: ""
    fun setQuoteText(c: Context, v: String) = prefs(c).edit().putString("quote_text", v).apply()
    fun quoteDaily(c: Context) = prefs(c).getBoolean("quote_daily", false)
    fun setQuoteDaily(c: Context, v: Boolean) = prefs(c).edit().putBoolean("quote_daily", v).apply()
    /** Đưa các tùy chọn hiển thị về mặc định. Giữ công tắc bật hình khóa, ảnh nền và câu quote đã nhập. */
    fun resetOptions(c: Context) {
        val edit = prefs(c).edit()
        listOf(
            "mode", "top", "bottom", "custom_pos", "pos", "pos_last", "pos_min", "pos_max", "pos_end", "blur", "dim", "card_color",
            "map", "art", "scene_kind", "place_scene", "birthday_deco", "qr", "qr_mask", "qr_frame", "weather", "weather_place", "weather_frame",
            "quote", "quote_daily", "quote_frame", "quote_bold", "quote_italic", "quote_underline", "quote_color",
            "photo_blur", "photo_blur_amount", "card_frame", "top_blur", "calendar"
        ).forEach { edit.remove(it) }
        // Đặt lại: Họa tiết = Không (bản đồ mặc định bật khi cài mới nên phải ghi tắt), hiệu ứng đều tắt
        edit.putBoolean("map", false).putBoolean("blur", false)
        edit.apply()
    }
    fun quoteFrame(c: Context) = prefs(c).getBoolean("quote_frame", false)
    fun setQuoteFrame(c: Context, v: Boolean) = prefs(c).edit().putBoolean("quote_frame", v).apply()
    fun quoteBold(c: Context) = prefs(c).getBoolean("quote_bold", false)
    fun setQuoteBold(c: Context, v: Boolean) = prefs(c).edit().putBoolean("quote_bold", v).apply()
    fun quoteItalic(c: Context) = prefs(c).getBoolean("quote_italic", false)
    fun setQuoteItalic(c: Context, v: Boolean) = prefs(c).edit().putBoolean("quote_italic", v).apply()
    fun quoteUnderline(c: Context) = prefs(c).getBoolean("quote_underline", false)
    fun setQuoteUnderline(c: Context, v: Boolean) = prefs(c).edit().putBoolean("quote_underline", v).apply()
    /** 0 = màu mặc định. */
    fun quoteColor(c: Context) = prefs(c).getInt("quote_color", 0)
    fun setQuoteColor(c: Context, v: Int) = prefs(c).edit().putInt("quote_color", v).apply()

    /** Câu quote cỡ lớn nhất mà vẫn gọn trong 2 hàng và không bẻ đôi chữ. */
    private fun quoteLayout(c: Context, value: String, color: Int, width: Int, u: Float): StaticLayout {
        val style = (if (quoteBold(c)) Typeface.BOLD else 0) or (if (quoteItalic(c)) Typeface.ITALIC else 0)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = Typeface.create(Typeface.DEFAULT, style)
            isUnderlineText = quoteUnderline(c)
        }
        fun build(size: Float, lines: Int): StaticLayout {
            p.textSize = size * u
            return StaticLayout.Builder.obtain(value, 0, value.length, p, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }
        val words = value.split(' ')
        var size = 34f
        while (size > 14f) {
            p.textSize = size * u
            if (words.all { p.measureText(it) <= width } && build(size, Int.MAX_VALUE).lineCount <= 2) break
            size -= 1f
        }
        return build(size, 2)
    }
    fun maskQr(c: Context) = prefs(c).getBoolean("qr_mask", false)
    fun setMaskQr(c: Context, v: Boolean) = prefs(c).edit().putBoolean("qr_mask", v).apply()
    fun cardColor(c: Context) = prefs(c).getInt("card_color", 0)
    fun setCardColor(c: Context, v: Int) = prefs(c).edit().putInt("card_color", v).apply()
    val CARD_NAMES = listOf("Kính gốc", "Xanh chàm", "Đỏ đô", "Xanh rêu", "Hồng phấn", "Tím", "Xanh biển", "Nâu cam")
    val CARD_RGB = intArrayOf(0x14100E, 0x141E46, 0x551218, 0x143728, 0xF8CDDA, 0x3D2466, 0x0F4A5C, 0x6B3A14)
    fun showMap(c: Context) = prefs(c).getBoolean("map", true)
    fun setShowMap(c: Context, v: Boolean) {
        val edit = prefs(c).edit().putBoolean("map", v)
        if (v) edit.putInt("art", ART_NONE) // bật bản đồ thì tắt họa tiết
        edit.apply()
    }

    const val ART_NONE = 0
    const val ART_DRUM = 1
    const val ART_DRAGON = 2
    const val ART_BIRD = 3
    const val ART_SNOWMAN = 4
    const val ART_FLOWER = 5
    const val ART_PINE = 6
    const val ART_RANDOM = 7

    /**
     * Họa tiết ngẫu nhiên của hôm nay: 0 = bản đồ, 1..6 = ART_DRUM..ART_PINE.
     * Mỗi ngày loại 3 ngày liền trước nên 4 ngày liên tiếp không trùng.
     * Hạt giống cố định: cùng một ngày luôn ra cùng kết quả, không cần lưu lịch sử.
     */
    private fun randomPick(): Int {
        val now = Calendar.getInstance(AppTz.local())
        val offset = now.get(Calendar.ZONE_OFFSET) + now.get(Calendar.DST_OFFSET)
        val today = Math.floorDiv(now.timeInMillis + offset, 86_400_000L)
        val start = 20_454L // 01/01/2026
        val random = kotlin.random.Random(start)
        val recent = ArrayDeque<Int>()
        repeat((today - start).coerceAtLeast(0L).toInt() + 1) {
            recent.addLast((ART_NONE..ART_PINE).filter { it !in recent }.random(random))
            if (recent.size > 3) recent.removeFirst()
        }
        return recent.last()
    }

    /** Họa tiết thật sự được vẽ (đã đổi "Ngẫu nhiên" thành họa tiết của hôm nay). */
    private fun drawnArt(c: Context) = art(c).let { if (it == ART_RANDOM) randomPick() else it }
    fun art(c: Context) = prefs(c).getInt("art", ART_NONE)
    fun setArt(c: Context, v: Int) {
        val edit = prefs(c).edit().putInt("art", v)
        if (v != ART_NONE) edit.putBoolean("map", false) // bật họa tiết thì tắt bản đồ
        edit.apply()
    }
    fun storeId(c: Context): String? = prefs(c).getString("store_id", null)
    fun setStoreId(c: Context, v: String?) = prefs(c).edit().putString("store_id", v).apply()
    fun photoFile(c: Context) = File(c.filesDir, "lock_photo.jpg")

    fun savePhoto(c: Context, bitmap: Bitmap): Boolean = try {
        val tmp = File(c.filesDir, "lock_photo.tmp")
        // PNG không mất chi tiết. Giữ tên file cũ vì decodeFile tự nhận định dạng
        val ok = tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        ok && tmp.renameTo(photoFile(c))
    } catch (_: Exception) {
        false
    }

    /** Chỉ thu nhỏ khi ảnh vẫn đủ phủ kín màn hình; chặn ở khoảng 20 triệu điểm ảnh để đỡ tốn bộ nhớ. */
    private fun sampleSize(c: Context, w: Int, h: Int): Int {
        val (screenW, screenH) = screenSize(c)
        var sample = max(1, minOf(w / screenW, h / screenH))
        while ((w / sample).toLong() * (h / sample) > 20_000_000L) sample++
        return sample
    }

    /** Đọc ảnh cho màn hình khóa, xoay đúng chiều trên Android 9+. */
    fun decode(c: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize(sampleSize(c, info.size.width, info.size.height))
            }
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            o.inSampleSize = sampleSize(c, o.outWidth, o.outHeight)
            o.inJustDecodeBounds = false
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        }
    } catch (_: Exception) {
        null
    }

    private fun nowMinutes(): Int {
        val now = Calendar.getInstance(AppTz.local())
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    }

    /** [total]: số mục thật, kể cả mục không nằm trong [lines]. */
    private class Section(val title: String, val lines: List<String>, val total: Int = lines.size)

    private fun sections(c: Context): List<Section> = try {
        when (mode(c)) {
            MODE_BRIEF -> {
                val brief = MorningBriefHelper.build(c)
                // Giống Trang chủ: Sổ nợ chỉ hiện khi có khoản đến hạn / quá hạn. Không ghi tên, số tiền trên màn hình khóa
                val lines = MorningBriefHelper.rows(brief)
                    .filter { !it.empty && (it.label != MorningBriefHelper.LABEL_DEBT || brief.debtDue.isNotEmpty()) }
                    // Sổ nợ, Đi chợ lên đầu để không bị cắt khi thẻ hết chỗ
                    .sortedByDescending { it.label == MorningBriefHelper.LABEL_DEBT || it.label == MorningBriefHelper.LABEL_SHOP }
                    .map {
                        val text = if (it.label == MorningBriefHelper.LABEL_DEBT) "${brief.debtDue.size} khoản đến hạn" else it.text
                        "${it.emoji} ${it.label}: $text"
                    }
                listOf(Section("Bản tin sáng", lines.ifEmpty { listOf("🌿 Bản tin: Hôm nay thảnh thơi") }))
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
                val now = nowMinutes()
                // Việc sắp tới lên đầu, việc quá giờ xuống dưới
                val pendingTodos = TodoHelper.ensureCurrentDayOrReset(c).filter { !it.isDone }
                    .sortedWith(compareBy({ it.hour * 60 + it.minute <= now }, { it.hour * 60 + it.minute }))
                var todos = pendingTodos.take(3).map {
                    val late = if (it.hour * 60 + it.minute <= now) " · quá giờ" else ""
                    "${it.timeFormatted} ${it.title}$late"
                }
                if (pendingTodos.size > 3) {
                    val hiddenLate = pendingTodos.drop(3).count { it.hour * 60 + it.minute <= now }
                    val note = if (hiddenLate > 0) " ($hiddenLate quá giờ)" else ""
                    todos = todos + "+ còn ${pendingTodos.size - 3} việc nữa$note"
                }
                listOf(Section("Việc cần làm", todos, pendingTodos.size))
            }
        }.filter { it.lines.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }

    private fun weatherIcon(c: Context, code: Int): String {
        val hour = Calendar.getInstance(AppTz.weather(c)).get(Calendar.HOUR_OF_DAY)
        val night = hour < 6 || hour >= 18
        return when (code) {
            0 -> if (night) "🌙" else "☀️"
            1, 2 -> if (night) "☁️" else "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 56, 57 -> "🌦️"
            61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌤️"
        }
    }

    /** UV của giờ hiện tại, lấy từ dự báo theo giờ đã lưu. */
    private fun currentUv(c: Context): String = try {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:00", java.util.Locale.US)
            .apply { timeZone = AppTz.weather(c) }.format(java.util.Date())
        val hours = org.json.JSONArray(AppPrefs.getHourlyForecastJson(c))
        (0 until hours.length()).map { hours.getJSONObject(it) }
            .firstOrNull { it.optString("t") == now }
            ?.optDouble("uv", Double.NaN)?.takeUnless { it.isNaN() }
            ?.roundToInt()?.toString() ?: "--"
    } catch (_: Exception) {
        "--"
    }

    private val CITIES = listOf("Hà Nội", "Hải Phòng", "Đà Nẵng", "Huế", "Cần Thơ", "Đồng Nai", "Hồ Chí Minh")
    private val PROVINCES = listOf(
        "An Giang", "Bắc Ninh", "Cà Mau", "Cao Bằng", "Đắk Lắk", "Điện Biên", "Đồng Tháp", "Gia Lai", "Hà Tĩnh",
        "Hưng Yên", "Khánh Hòa", "Lai Châu", "Lâm Đồng", "Lạng Sơn", "Lào Cai", "Nghệ An", "Ninh Bình", "Phú Thọ",
        "Quảng Ngãi", "Quảng Ninh", "Quảng Trị", "Sơn La", "Tây Ninh", "Thái Nguyên", "Thanh Hóa", "Tuyên Quang", "Vĩnh Long"
    )
    private val WARD_PREFIX = Regex("^(xã|phường|đặc khu|p\\.)\\s*", RegexOption.IGNORE_CASE)

    /** "Xã X, Tỉnh Y" hoặc "Phường X, TP. Z". Nơi không nhận ra được thì giữ nguyên tên. */
    private fun placeLabel(name: String, detail: String): String {
        fun split(v: String) = v.split(",").map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("Việt Nam", true) && !it.equals("Vietnam", true) }

        fun province(raw: String): String? {
            val bare = raw.replace(Regex("^(tỉnh|thành phố|tp\\.|tp )\\s*", RegexOption.IGNORE_CASE), "")
                .replace("oà", "òa").replace("oá", "óa")
            if (bare.equals("HCM", true)) return "TP. Hồ Chí Minh"
            CITIES.firstOrNull { it.equals(bare, true) }?.let { return "TP. $it" }
            return PROVINCES.firstOrNull { it.equals(bare, true) }?.let { "Tỉnh $it" }
        }

        val parts = split(name)
        if (parts.isEmpty()) return name
        val all = parts + split(detail)
        // Tên ngắn đôi khi thiếu tỉnh (còn tên huyện cũ): tìm tỉnh/thành trong địa chỉ chi tiết
        val city = province(parts.last()) ?: split(detail).asReversed().firstNotNullOfOrNull { province(it) }
        if (parts.size == 1) return city ?: name
        if (city == null) return name
        val key = parts.first().replace(WARD_PREFIX, "")
        val ward = all.firstOrNull { WARD_PREFIX.containsMatchIn(it) && it.replace(WARD_PREFIX, "").equals(key, true) }
            ?: parts.first()
        return ward.replace(Regex("^p\\.\\s*", RegexOption.IGNORE_CASE), "Phường ") + ", " + city
    }

    /** Vẽ ảnh khóa. [photo] null thì dùng nền chuyển màu. */
    fun render(c: Context, photo: Bitmap?, width: Int, height: Int, showCard: Boolean = true): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val u = width / 390f
        if (photo != null) {
            val s = max(width.toFloat() / photo.width, height.toFloat() / photo.height)
            val w = photo.width * s
            val h = photo.height * s
            canvas.drawBitmap(photo, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), paint)
            // Ảnh đã đúng cỡ màn hình (lệch vài px): vẽ đè 1:1 đúng điểm ảnh để không bị nhòe do co giãn
            if (s > 0.995f && s < 1.005f) {
                canvas.drawBitmap(photo, ((width - photo.width) / 2).toFloat(), ((height - photo.height) / 2).toFloat(), null)
            }
            if (photoBlur(c)) blurPhoto(canvas, out, photoBlurAmount(c))
        } else {
            paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF262A3A.toInt(), 0xFF4A3A2E.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        }
        canvas.drawColor((dim(c) * 255).toInt() shl 24)

        if (showCard) drawCard(c, canvas, out, width, height, u)
        return out
    }

    private class Block(val height: Float, val gap: Float, val draw: (Float) -> Unit)

    /** Một thẻ gộp: ngày âm ở trên, nội dung đã chọn ở dưới. */
    private fun drawCard(c: Context, canvas: Canvas, image: Bitmap, width: Int, height: Int, u: Float) {
        // Chữ nổi bật theo màu chủ đề; màu quá tối thì pha thêm trắng cho dễ đọc trên thẻ
        var gold = AppPrefs.getAccentColor(c) or (0xFF shl 24)
        val r = (gold shr 16) and 0xFF
        val g = (gold shr 8) and 0xFF
        val b = gold and 0xFF
        if (r * 299 + g * 587 + b * 114 < 140_000) {
            gold = (0xFF shl 24) or (((r + 255) / 2) shl 16) or (((g + 255) / 2) shl 8) or ((b + 255) / 2)
        }
        val brightGold = gold // dùng cho chữ nằm thẳng trên ảnh (không khung)
        // Ngày sinh nhật: tạm ẩn nền, bản đồ và họa tiết đang chọn
        val birthday = birthdayToday(c)
        val calendar = showCalendar(c) || !hasTop(c)
        val scene = calendar && !birthday && placeScene(c)
        val withMap = calendar && !birthday && !scene && (showMap(c) || (art(c) == ART_RANDOM && randomPick() == 0))
        // Đang chọn nền thì luôn có khung (kể cả ngày sinh nhật tạm ẩn nền)
        val savedFrame = placeScene(c) || cardFrame(c)
        // Tắt lịch thì cài đặt khung của thẻ lịch không còn ảnh hưởng tới chữ ở thẻ trên
        val framedCard = !calendar || savedFrame
        val colorIndex = (if (calendar) drawColor(c) else cardColor(c)).coerceIn(0, CARD_RGB.lastIndex)
        // Thẻ màu nhạt (hồng phấn) thì dùng chữ đậm cho dễ đọc
        val lightCard = framedCard && !scene && CARD_RGB[colorIndex] == 0xF8CDDA
        if (lightCard) {
            // Màu chủ đề được làm sẫm lại
            gold = (0xFF shl 24) or ((((gold shr 16) and 0xFF) * 2 / 5) shl 16) or
                ((((gold shr 8) and 0xFF) * 2 / 5) shl 8) or ((gold and 0xFF) * 2 / 5)
        }
        val white = if (lightCard) 0xFF3A1F2B.toInt() else 0xFFFFFFFF.toInt()
        val soft = if (lightCard) 0xCC3A1F2B.toInt() else 0xCCFFFFFF.toInt()
        val left = 32 * u
        val full = width - 64 * u
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun layout(value: String, size: Float, color: Int, bold: Boolean = false, lines: Int = 1, w: Float = full, shadow: Boolean = true): StaticLayout {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size * u
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                // Không khung thì chữ nằm thẳng trên ảnh: thêm bóng tối cho dễ đọc
                if (!framedCard && shadow) setShadowLayer(4 * u, 0f, u, 0xFF000000.toInt())
                else if (shadow && (withMap || scene)) setShadowLayer(3 * u, 0f, u, if (lightCard) 0xFFFFFFFF.toInt() else 0xE6000000.toInt())
            }
            return StaticLayout.Builder.obtain(value, 0, value.length, p, w.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }
        // Vùng tối mềm chỉ nằm sau chữ, để tranh phía sau không lấn chữ
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x52000000
            maskFilter = android.graphics.BlurMaskFilter(7 * u, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        fun put(t: StaticLayout, x: Float, y: Float, shaded: Boolean = scene) {
            canvas.save()
            canvas.translate(x, y)
            if (shaded) for (i in 0 until t.lineCount) {
                canvas.drawRoundRect(
                    t.getLineLeft(i) - 4 * u, t.getLineTop(i).toFloat(), t.getLineRight(i) + 4 * u,
                    t.getLineBottom(i).toFloat(), 8 * u, 8 * u, shade
                )
            }
            t.draw(canvas)
            canvas.restore()
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false, gap: Float = 0f, lines: Int = 1): Block {
            val t = layout(value, size, color, bold, lines)
            return Block(t.height.toFloat(), gap) { y -> put(t, left, y) }
        }

        val now = Calendar.getInstance(AppTz.local())
        val lunar = LunarCalendar.convertSolarToLunar(
            now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR)
        )
        val status = try {
            BirthdayHelper.getLunarUsefulInsightForToday(c).auspiciousStatus.removePrefix("Ngày ")
        } catch (_: Exception) {
            ""
        }
        val leap = if (lunar.isLeap) " nhuận" else ""

        val date = layout("${lunar.day} tháng ${lunar.month}$leap", 25f, gold, true, w = full * 0.62f)
        val dayName = layout("Ngày ${lunar.dayCanChi}", 13f, soft, w = full * 0.38f)
        val blocks = mutableListOf(
            Block(date.height.toFloat(), 0f) { y ->
                put(date, left, y)
                put(dayName, width - left - dayName.getLineWidth(0), y + 10 * u)
            },
            text("Năm ${lunar.yearCanChi}" + if (status.isEmpty()) "" else " · $status", 13f, white, gap = 2 * u)
        )
        var used = blocks.sumOf { (it.height + it.gap).toDouble() }.toFloat()

        // Mã QR hoặc Câu Quote nằm riêng phía trên thẻ; chưa nhập ngân hàng thì không vẽ QR
        val bank = if (showQr(c)) QrCodeRenderer.bankCard(c) else null
        val qrChip = bank?.let { QrCodeRenderer.chip(it, AppPrefs.getAccentColor(c)) }
        val qrHeight = 136 * u
        val quoteValue = if (qrChip != null || showWeather(c) || !showQuote(c)) "" else if (quoteDaily(c) || (!calendar && quoteText(c).isBlank())) DailyAphorism.todayUpTo(QUOTE_MAX) else quoteText(c).trim()
        val quoteFramed = quoteFrame(c)
        val pinkCard = CARD_RGB[colorIndex] == 0xF8CDDA
        val quote = if (quoteValue.isEmpty()) null else {
            val picked = quoteColor(c)
            val color = when {
                picked != 0 -> picked
                quoteFramed && pinkCard -> 0xFF3A1F2B.toInt()
                else -> 0xFFFFFFFF.toInt()
            }
            quoteLayout(c, quoteValue, color, full.toInt(), u).also {
                // Bóng ngược tông với màu chữ để chữ không chìm vào nền
                val luma = (((color shr 16) and 0xFF) * 299 + ((color shr 8) and 0xFF) * 587 + (color and 0xFF) * 114) / 1000
                val dark = luma < 110
                if (!quoteFramed || (dark && !pinkCard)) {
                    it.paint.setShadowLayer(4 * u, 0f, u, if (dark) 0xE6FFFFFF.toInt() else 0xE6000000.toInt())
                }
            }
        }
        val topHeight = when {
            qrChip != null || showWeather(c) -> qrHeight
            quote != null -> quote.height + (if (quoteFramed) 28 else 8) * u
            else -> 0f
        }
        val topSpace = if (topHeight > 0f) topHeight + 10 * u else 0f

        // Chừa phía trên cho đồng hồ, phía dưới cho thông báo và mở khóa. Có mã QR thì chừa đồng hồ rộng hơn
        val minTop = height * (if (topSpace > 0f) 0.40f else 0.33f)
        val maxBottom = height * 0.85f
        val room = maxBottom - minTop - topSpace - 32 * u
        var divided = false
        fun divider() = Block(0f, 20 * u) { y ->
            paint.style = Paint.Style.FILL
            paint.color = if (lightCard) 0x403A1F2B else 0x40FFFFFF
            canvas.drawRect(left, y - 10 * u, width - left, y - 9 * u, paint)
        }

        val events = if (mode(c) == MODE_EVENTS) {
            try { UpcomingEvents.next(c, 3, false) } catch (_: Exception) { emptyList() }
        } else emptyList()
        val extraSections = sections(c)
        // Chỉ đặt tiêu đề "Sự kiện" khi bên dưới còn mục "Việc cần làm"
        val eventTitle = extraSections.any { it.title == "Việc cần làm" }
        // Xếp nội dung vào giới hạn [limit]; trả về số sự kiện và số việc / mục không còn chỗ
        // Có việc cần làm thì giữ sẵn chỗ cho tiêu đề và ít nhất 1 dòng việc; thiếu chỗ thì bớt sự kiện trước
        val firstTodo = extraSections.firstOrNull { it.title == "Việc cần làm" }?.lines?.firstOrNull()
        val todoReserve = if (firstTodo == null) 0f else {
            val title = text("Việc cần làm", 13f, gold, true, 10 * u)
            val line = text(firstTodo, 14f, white, gap = 4 * u, lines = 2)
            title.height + title.gap + line.height + line.gap
        }
        fun fill(limit: Float): Pair<Int, Int> {
        var shownEvents = 0
        var hiddenItems = 0
        events.forEach { e ->
            // Tên sự kiện ở đầu hàng, đếm ngược ở cuối hàng
            val days = layout(if (e.daysLeft == 0) "Hôm nay" else "${e.daysLeft} ngày", 14f, gold, true, w = 80 * u)
            val daysWidth = days.getLineWidth(0)
            val title = layout(e.title, 14f, white, lines = 2, w = full - daysWidth - 12 * u)
            val block = Block(title.height.toFloat(), if (shownEvents == 0) 0f else 6 * u) { y ->
                put(title, left, y)
                put(days, width - left - daysWidth, y)
            }
            val head = if (shownEvents == 0) {
                listOfNotNull(divider(), if (eventTitle) text("Sự kiện", 13f, gold, true, gap = 0f) else null)
            } else emptyList()
            val extra = head.sumOf { (it.height + it.gap).toDouble() }.toFloat() + block.height + block.gap
            if (used + extra <= limit - todoReserve) {
                shownEvents++
                blocks += head
                blocks += block
                used += extra
                divided = true
            }
        }

        var full0 = false
        for (section in extraSections) {
            if (full0) { hiddenItems += section.total; continue }
            val pending = mutableListOf<Block>()
            if (!divided) pending += divider()
            if (section.title.isNotEmpty()) pending += text(section.title, 13f, gold, true, if (divided) 10 * u else 0f)
            var extra = pending.sumOf { (it.height + it.gap).toDouble() }.toFloat()
            var lines = 0
            for (line in section.lines) {
                val block = text(line, 14f, white, gap = 4 * u, lines = 2)
                val h = block.height + block.gap
                if (used + extra + h > limit) break
                pending += block
                extra += h
                lines++
            }
            // Đã hiện cả dòng "+ còn ... việc nữa" thì không đếm lại
            if (lines < section.lines.size) {
                // Việc cần làm chỉ có tối đa 3 dòng việc thật, dòng sau đó là ghi chú
                hiddenItems += section.total - if (section.title == "Việc cần làm") minOf(lines, 3) else lines
            }
            if (lines == 0) { full0 = true; continue }
            if (lines < section.lines.size) full0 = true
            blocks += pending
            used += extra
            divided = true
        }
        return (events.size - shownEvents) to hiddenItems
        }

        val headerCount = blocks.size
        val headerUsed = used
        var hidden = fill(room)
        // Có mã QR / quote mà thiếu chỗ thì xếp lại, chừa một dòng ghi còn bao nhiêu
        if (topSpace > 0f && (hidden.first > 0 || hidden.second > 0)) {
            while (blocks.size > headerCount) blocks.removeAt(blocks.lastIndex)
            used = headerUsed
            divided = false
            hidden = fill(room - 22 * u)
            val parts = listOfNotNull(
                if (hidden.first > 0) "${hidden.first} sự kiện" else null,
                if (hidden.second > 0) "${hidden.second} ${if (mode(c) == MODE_EVENTS) "việc" else "mục"}" else null
            )
            if (parts.isNotEmpty()) blocks += text("+ còn ${parts.joinToString(", ")} nữa", 13f, gold, gap = 4 * u)
            used = blocks.sumOf { (it.height + it.gap).toDouble() }.toFloat()
        }

        // Có bản đồ thì thẻ đủ cao để bản đồ không bị tí hon
        // Nền theo vị trí: thẻ cao tối thiểu bằng nửa bề ngang để thấy trọn cảnh
        val cardHeight = when {
            scene -> maxOf(used + 32 * u, (width - 28 * u) / 2f)
            withMap -> maxOf(used + 32 * u, 190 * u)
            else -> used + 32 * u
        }
        val group = if (calendar) topSpace + cardHeight else topHeight
        // Tùy chỉnh đi được từ mép trên tới mép dưới, chỉ chặn để thẻ không ra ngoài màn hình
        val customMax = max(0f, height - group)
        val groupTop = when {
            customPos(c) -> (height * prefs(c).getFloat("pos", 0.4f)).coerceIn(0f, customMax)
            atTop(c) -> height * 0.055f // chừa thanh trạng thái
            atBottom(c) -> height * 0.95f - group
            else -> (height - group) / 2
        }.coerceIn(0f, customMax)
        prefs(c).edit().putFloat("pos_last", groupTop / height).putFloat("pos_end", (groupTop + group) / height)
            .putFloat("pos_min", 0f).putFloat("pos_max", customMax / height).apply()
        val top = groupTop + topSpace
        val rect = RectF(14 * u, top, width - 14 * u, top + cardHeight)
        val radius = 24 * u
        val blurred = calendar && framedCard && !scene && blur(c)
        if (blurred) drawBlur(canvas, image, rect, radius)
        val color = colorIndex
        val alpha = if (lightCard) 0xB3 else if (color == 0) (if (blurred) 0x6B else 0x9E) else (if (blurred) 0xAA else 0xD0)
        paint.style = Paint.Style.FILL
        paint.color = (alpha shl 24) or CARD_RGB[color]
        if (calendar && framedCard) {
            if (scene) drawScene(c, canvas, rect, radius)
            else canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = u
            paint.color = 0x38FFFFFF
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        // Khung phía trên (QR / quote) luôn theo màu thẻ và làm nhòe đã chọn, kể cả khi thẻ thông tin dùng nền theo vị trí
        fun drawTopFrame(box: RectF) {
            val frameBlur = if (savedFrame) blur(c) else topBlur(c)
            val frameAlpha = if (pinkCard) 0xB3 else if (color == 0) (if (frameBlur) 0x6B else 0x9E) else (if (frameBlur) 0xAA else 0xD0)
            if (frameBlur) drawBlur(canvas, image, box, radius)
            paint.style = Paint.Style.FILL
            paint.color = (frameAlpha shl 24) or CARD_RGB[color]
            canvas.drawRoundRect(box, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = u
            paint.color = 0x38FFFFFF
            canvas.drawRoundRect(box, radius, radius, paint)
        }

        if (quote != null) {
            if (quoteFramed) drawTopFrame(RectF(14 * u, groupTop, width - 14 * u, groupTop + topHeight))
            put(quote, left, groupTop + (topHeight - quote.height) / 2, shaded = false)
        }

        if (bank != null && qrChip != null) {
            val box = RectF(14 * u, groupTop, width - 14 * u, groupTop + qrHeight)
            val framed = qrFrame(c)
            // Lúc bật nền theo vị trí, chữ chung đang là chữ sáng: thẻ hồng phấn cần chữ đậm
            val darken = pinkCard && !lightCard
            val qrWhite = if (!framed) 0xFFFFFFFF.toInt() else if (pinkCard) 0xFF3A1F2B.toInt() else white
            val qrSoft = if (!framed) 0xE6FFFFFF.toInt() else if (pinkCard) 0xCC3A1F2B.toInt() else soft
            val qrGold = if (!framed) brightGold else if (!darken) gold else
                (0xFF shl 24) or ((((gold shr 16) and 0xFF) * 2 / 5) shl 16) or
                    ((((gold shr 8) and 0xFF) * 2 / 5) shl 8) or ((gold and 0xFF) * 2 / 5)
            if (framed) drawTopFrame(box)

            val side = 116 * u
            val chipLeft = box.left + 10 * u
            val chipTop = box.top + 10 * u
            canvas.drawBitmap(
                qrChip, null, RectF(chipLeft, chipTop, chipLeft + side, chipTop + side),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )

            val textLeft = chipLeft + side + 16 * u
            val textWidth = box.right - 14 * u - textLeft
            val number = if (maskQr(c)) "•••• " + bank.account.takeLast(4) else bank.account
            // Số tài khoản dài thì thu nhỏ chữ cho vừa một dòng
            val measure = Paint().apply { typeface = Typeface.DEFAULT_BOLD }
            var size = 26f
            measure.textSize = size * u
            while (size > 13f && measure.measureText(number) > textWidth) {
                size -= 1f
                measure.textSize = size * u
            }
            val name = layout(bank.bank, 14f, qrWhite, true, w = textWidth, shadow = !scene && withMap)
            val account = layout(number, size, qrGold, true, w = textWidth, shadow = !scene && withMap)
            val holder = layout(bank.holder, 13f, qrSoft, w = textWidth, shadow = !scene && withMap)
            // Không khung thì chữ nằm thẳng trên ảnh: thêm bóng tối cho dễ đọc
            if (!framed) listOf(name, account, holder).forEach { it.paint.setShadowLayer(3 * u, 0f, u, 0xE6000000.toInt()) }
            var textTop = box.centerY() - (name.height + account.height + holder.height + 8 * u) / 2
            put(name, textLeft, textTop, shaded = false)
            textTop += name.height + 4 * u
            put(account, textLeft, textTop, shaded = false)
            textTop += account.height + 4 * u
            put(holder, textLeft, textTop, shaded = false)
        }

        if (showWeather(c)) {
            val box = RectF(14 * u, groupTop, width - 14 * u, groupTop + qrHeight)
            val framed = weatherFrame(c)
            if (framed) drawTopFrame(box)
            val pink = framed && pinkCard
            // Không khung thì chữ nằm thẳng trên ảnh: thêm bóng tối cho dễ đọc
            fun draw(t: StaticLayout, x: Float, y: Float) {
                if (!framed) t.paint.setShadowLayer(3 * u, 0f, u, 0xE6000000.toInt())
                put(t, x, y, shaded = false)
            }
            val main = if (pink) 0xFF3A1F2B.toInt() else 0xFFFFFFFF.toInt()
            val sub = if (pink) 0xCC3A1F2B.toInt() else 0xE6FFFFFF.toInt()
            val title = if (pink) 0xFF3A1F2B.toInt() else brightGold
            val start = box.left + 16 * u
            val end = box.right - 16 * u
            val inner = end - start

            val weather = AppPrefs.getWeather(c)
            val place = "📍 " + placeLabel(weather.locationName, AppPrefs.getLocationDetail(c, weather.locationName))
            // Tên địa điểm dài thì thu nhỏ chữ cho đủ một dòng, không cắt "..." và không xuống hàng
            val measure = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
            var placeSize = 14f
            measure.textSize = placeSize * u
            while (placeSize > 4f && Layout.getDesiredWidth(place, measure) > inner - 2 * u) {
                placeSize -= 0.25f
                measure.textSize = placeSize * u
            }
            if (weatherPlace(c)) draw(layout(place, placeSize, title, true, w = inner, shadow = false), start, box.top + 12 * u)

            val icon = layout(weatherIcon(c, weather.weatherCode), 36f, main, w = 60 * u, shadow = false)
            val temp = layout(weather.currentTemp.removeSuffix("C"), 44f, main, w = 110 * u, shadow = false)
            val middle = box.top + (if (weatherPlace(c)) 68 else 58) * u // ẩn vị trí thì canh lại cho cân
            draw(icon, start, middle - icon.height / 2f)
            val tempLeft = start + icon.getLineWidth(0) + 10 * u
            draw(temp, tempLeft, middle - temp.height / 2f)

            // Khối chữ sát lề phải, hai dòng cùng bắt đầu tại một vị trí
            val columnMax = end - (tempLeft + temp.getLineWidth(0) + 10 * u)
            val desc = layout(weather.description, 16f, main, true, w = columnMax, shadow = false)
            val range = layout("Cao ${weather.maxTemp} · Thấp ${weather.minTemp}", 13f, sub, w = columnMax, shadow = false)
            val columnLeft = end - max(desc.getLineWidth(0), range.getLineWidth(0))
            var textTop = middle - (desc.height + range.height + 2 * u) / 2
            draw(desc, columnLeft, textTop)
            textTop += desc.height + 2 * u
            draw(range, columnLeft, textTop)

            val rain = AppPrefs.getTodayRainChance(c)
            val updated = if (weather.lastUpdated <= 0L) "--:--" else
                java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
                    .apply { timeZone = AppTz.local() }.format(java.util.Date(weather.lastUpdated))
            val items = listOf(
                "💧 " + if (rain < 0) "--%" else "$rain%",
                "☀️ UV " + currentUv(c),
                "🌬️ " + weather.windSpeed,
                "Cập nhật $updated"
            ).map { layout(it, 12f, sub, w = inner, shadow = false) }
            val gap = (inner - items.sumOf { it.getLineWidth(0).toDouble() }.toFloat()) / (items.size - 1)
            var x = start
            items.forEach {
                draw(it, x, box.bottom - 12 * u - it.height)
                x += it.getLineWidth(0) + gap
            }
        }

        // Chip địa điểm nằm ngay dưới dòng "Ngày ..." (canh phải)
        if (!calendar) return

        if (withMap) drawMap(c, canvas, rect, gold, lightCard, u, rect.top + 28 * u + dayName.height)
        else if (!scene) drawArt(c, canvas, rect, gold, u)

        var y = top + 16 * u
        for (block in blocks) {
            y += block.gap
            block.draw(y)
            y += block.height
        }
    }

    /** Tranh theo tỉnh, giờ, thời tiết, phủ kính tối 25% kín thẻ. */
    private fun drawScene(c: Context, canvas: Canvas, rect: RectF, radius: Float) {
        val path = android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        try {
            LockScene.draw(c, canvas, rect, sceneKind(c))
        } catch (_: Exception) {
            canvas.drawColor(0xFF1B2440.toInt())
        }
        canvas.drawColor(0x400C101C)
        // Ánh sáng mép trên của lớp kính
        canvas.drawRect(rect, Paint().apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.top + radius * 1.6f, 0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        canvas.restore()
    }

    /** Trống đồng / rồng / chim lạc nằm mờ sau chữ, theo màu chủ đề, co giãn theo cỡ thẻ (giữ tỉ lệ). */
    private fun drawArt(c: Context, canvas: Canvas, card: RectF, accent: Int, u: Float) {
        if (birthdayToday(c)) return drawBirthday(c, canvas, card, u)
        val kind = drawnArt(c)
        if (kind == ART_SNOWMAN) return drawSnowman(canvas, card, accent, u)
        if (kind == ART_FLOWER) return drawFlower(c, canvas, card, u)
        if (kind == ART_PINE) return drawPine(canvas, card, u)
        val res = when (kind) {
            ART_DRUM -> R.drawable.ic_w_trongdong
            ART_DRAGON -> R.drawable.w_rong_viet
            ART_BIRD -> R.drawable.w_chimlac_bird
            else -> return
        }
        try {
            val image = BitmapFactory.decodeResource(c.resources, res) ?: return
            val maxW = card.width() * (if (kind == ART_DRUM) 0.55f else 0.65f)
            val maxH = minOf(card.height() - 16 * u, 200 * u)
            val scale = minOf(maxW / image.width, maxH / image.height)
            val w = image.width * scale
            val h = image.height * scale
            val right = card.right - 6 * u
            // Chim lạc hạ xuống nửa dưới cho đỡ vướng chữ
            val top = if (kind == ART_BIRD) card.bottom - 28 * u - h else card.centerY() - h / 2
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.PorterDuffColorFilter(accent, android.graphics.PorterDuff.Mode.SRC_IN)
                alpha = if (kind == ART_BIRD) 65 else 80
            }
            canvas.drawBitmap(image, null, RectF(right - w, top, right, top + h), paint)
        } catch (_: Exception) {
        }
    }

    /** Cành đào / mai của widget "Tết 2" theo vùng, nở và rụng đúng quy tắc của widget đó; giữ màu gốc, vẽ mờ bên phải thẻ. */
    private fun drawFlower(c: Context, canvas: Canvas, card: RectF, u: Float) {
        try {
            val mai = AppPrefs.backupPrefs(c).contains("w_lat") &&
                tetTreeKindForLatitude(AppPrefs.getWeather(c).latitude) == TetTreeKind.MAI
            val image = Tet2Art.render(TetCountdown.branchOf(trueCalendar(AppTz.local())), mai)
            // Ảnh gốc chừa phần trái cho chữ của widget: chỉ lấy phần có cành
            val src = android.graphics.Rect(480, 30, image.width, image.height)
            val scale = minOf(card.width() * 0.62f / src.width(), minOf(card.height() - 8 * u, 200 * u) / src.height())
            val w = src.width() * scale
            val h = src.height() * scale
            val right = card.right - 4 * u
            val top = card.centerY() - h / 2
            canvas.drawBitmap(image, src, RectF(right - w, top, right, top + h),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 110 })
        } catch (_: Exception) {
        }
    }

    /** Cây thông của widget "Rừng thông", vẽ mờ bên phải thẻ. */
    private fun drawPine(canvas: Canvas, card: RectF, u: Float) {
        try {
            val image = PineTree.render(false)
            val h = minOf(card.height() - 16 * u, 180 * u)
            val w = h * image.width / image.height
            val right = card.right - 10 * u
            val top = card.centerY() - h / 2
            canvas.drawBitmap(image, null, RectF(right - w, top, right, top + h),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 105 })
        } catch (_: Exception) {
        }
    }

    /** Một mảnh trang trí: cạnh [size], neo [at] (T/C/B = trên/giữa/dưới, S/E = trái/phải), lề, góc xoay, độ đậm. */
    private class Bit(
        val res: Int, val size: Int, val at: String, val start: Int, val end: Int,
        val top: Int, val bottom: Int, val rotate: Int, val alpha: Float
    )

    /** Trang trí sinh nhật của widget HPBD: bánh kem nến số tuổi (mờ, ở giữa) + hoa giấy, sao, ruy băng. */
    private fun drawBirthday(c: Context, canvas: Canvas, card: RectF, u: Float) {
        try {
            val info = PersonalInfoStore.load(c) ?: return
            val age = (trueCalendar(AppTz.local()).get(Calendar.YEAR) - info.year).takeIf { info.year > 0 && it in 1..130 }
            val cake = HpbdRenderer.cakeBitmap(age, AppPrefs.getAccentColor(c))
            val scale = minOf(card.width() * 0.45f / cake.width, (card.height() - 16 * u) / cake.height)
            val w = cake.width * scale
            val h = cake.height * scale
            val x = card.left + card.width() * 0.6f - w / 2
            val bottom = card.bottom - 8 * u
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 115 }
            canvas.drawBitmap(cake, null, RectF(x, bottom - h, x + w, bottom), paint)
        } catch (_: Exception) {
        }
        val bits = listOf(
            Bit(R.drawable.bg_w_hpbd_dot_amber, 10, "TE", 0, 116, 14, 0, 0, 1.0f),
            Bit(R.drawable.bg_w_hpbd_sq_pink, 11, "TE", 0, 86, 40, 0, 20, 1.0f),
            Bit(R.drawable.bg_w_hpbd_dot_teal, 8, "TE", 0, 72, 66, 0, 0, 1.0f),
            Bit(R.drawable.ic_w_hpbd_star_amber, 14, "TE", 0, 150, 8, 0, 12, 1.0f),
            Bit(R.drawable.ic_w_hpbd_star_white, 10, "TE", 0, 60, 56, 0, 0, 0.8f),
            Bit(R.drawable.ic_w_hpbd_tri_teal, 12, "TE", 0, 104, 58, 0, -15, 1.0f),
            Bit(R.drawable.ic_w_hpbd_ribbon_pink, 22, "TE", 0, 8, 52, 0, 70, 1.0f),
            Bit(R.drawable.bg_w_hpbd_dot_blue, 7, "TE", 0, 186, 26, 0, 0, 1.0f),
            Bit(R.drawable.ic_w_hpbd_star_white, 12, "CS", 4, 0, 14, 0, 0, 0.7f),
            Bit(R.drawable.ic_w_hpbd_ribbon_blue, 20, "CE", 0, 6, 0, 34, -20, 1.0f),
            Bit(R.drawable.bg_w_hpbd_sq_pink, 9, "CE", 0, 150, 40, 0, 35, 0.9f),
            Bit(R.drawable.bg_w_hpbd_dot_amber, 8, "CS", 170, 0, 0, 44, 0, 0.9f),
            Bit(R.drawable.ic_w_hpbd_star_amber, 14, "BE", 0, 18, 0, 34, -10, 1.0f),
            Bit(R.drawable.ic_w_hpbd_tri_pink, 12, "BE", 0, 70, 0, 8, 25, 1.0f),
            Bit(R.drawable.bg_w_hpbd_dot_teal, 8, "BS", 150, 0, 0, 10, 0, 1.0f)
        )
        for (bit in bits) {
            val d = c.getDrawable(bit.res)?.mutate() ?: continue
            val size = bit.size * u
            val x = if (bit.at[1] == 'S') card.left + bit.start * u else card.right - bit.end * u - size
            val y = when (bit.at[0]) {
                'T' -> card.top + bit.top * u
                'B' -> card.bottom - bit.bottom * u - size
                else -> card.centerY() - size / 2 + (bit.top - bit.bottom) * u / 2
            }
            d.alpha = (bit.alpha * 200).toInt()
            d.setBounds(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
            canvas.save()
            canvas.rotate(bit.rotate.toFloat(), x + size / 2, y + size / 2)
            d.draw(canvas)
            canvas.restore()
        }
    }

    /** Người tuyết + hộp quà ở góc dưới phải và bông tuyết rải trên thẻ; vẽ mờ để chữ đè lên vẫn rõ. */
    private fun drawSnowman(canvas: Canvas, card: RectF, accent: Int, u: Float) {
        try {
            val image = SnowmanArt.scene(accent, dark = false)
            val scale = minOf(card.width() * 0.5f / image.width, minOf(card.height() - 16 * u, 160 * u) / image.height)
            val right = card.right - 8 * u
            val bottom = card.bottom - 6 * u
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 120 }
            canvas.drawBitmap(image, null, RectF(right - image.width * scale, bottom - image.height * scale, right, bottom), paint)

            val snow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x66FFFFFF
                strokeWidth = 1.2f * u
                strokeCap = Paint.Cap.ROUND
            }
            fun x(f: Float) = card.left + card.width() * f
            fun y(f: Float) = card.top + card.height() * f
            // Bông tuyết: vị trí theo tỉ lệ thẻ, bán kính theo u
            for ((fx, fy, r) in listOf(Triple(0.54f, 0.13f, 8f), Triple(0.93f, 0.42f, 7f), Triple(0.62f, 0.66f, 5f))) {
                SnowmanArt.flake(canvas, x(fx), y(fy), r * u, snow)
            }
            for ((fx, fy, r) in listOf(
                Triple(0.40f, 0.08f, 2.5f), Triple(0.72f, 0.22f, 1.8f), Triple(0.88f, 0.10f, 2f),
                Triple(0.96f, 0.64f, 2f), Triple(0.50f, 0.45f, 1.5f), Triple(0.78f, 0.52f, 2.2f),
                Triple(0.30f, 0.72f, 1.5f), Triple(0.12f, 0.90f, 2f)
            )) canvas.drawCircle(x(fx), y(fy), r * u, snow)
        } catch (_: Exception) {
        }
    }

    /** Bản đồ Việt Nam; chip địa điểm vẽ riêng trên thẻ, nối về chấm định vị. */
    private fun drawMap(
        c: Context, canvas: Canvas, card: RectF, accent: Int, darkText: Boolean, u: Float, chipTop: Float
    ) {
        try {
            val weather = AppPrefs.getWeather(c)
            val lat = weather?.latitude?.toString()?.toDoubleOrNull()
            val lon = weather?.longitude?.toString()?.toDoubleOrNull()
            val onMap = VietnamMap.isOnMap(lat, lon)
            val name = VietnamMap.shortenPlace(weather?.locationName?.substringBefore(",").orEmpty())
            val map = VietnamMap.render(
                c, accent, if (onMap) lat else null, if (onMap) lon else null, "", darkText, 1.7f
            )
            val h = minOf(card.height() - 16 * u, 200 * u)
            val w = h * map.width / map.height
            val left = card.left + card.width() * 0.48f
            val top = card.bottom - 8 * u - h
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 110 }
            canvas.drawBitmap(map, null, RectF(left, top, left + w, top + h), paint)
            if (onMap && name.isNotBlank()) {
                val f = VietnamMap.markerFraction(lat!!, lon!!)
                val hs = VietnamMap.hoangSaLabelFraction()
                drawPlaceChip(
                    canvas, name.trim(), left + f.x * w, top + f.y * h,
                    left + hs.right * w, top + hs.bottom * h,
                    card.right - 18 * u, chipTop, accent, darkText, u
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun drawPlaceChip(
        canvas: Canvas, rawName: String, dotX: Float, dotY: Float, labelRight: Float, labelBottom: Float,
        right: Float, top: Float, accent: Int, darkText: Boolean, u: Float
    ) {
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkText) 0xFF1C1B1F.toInt() else 0xFFFFFFFF.toInt()
            textSize = 11 * u
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val maxText = 100 * u
        while (text.textSize > 9 * u && text.measureText(rawName) > maxText) text.textSize -= 0.5f * u
        var name = rawName
        while (name.length > 3 && text.measureText(name) > maxText) name = name.dropLast(2).trimEnd() + "…"
        val chip = RectF(right - text.measureText(name) - 18 * u, top, right, top + 20 * u)

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f * u; strokeCap = Paint.Cap.ROUND
            color = (accent and 0x00FFFFFF) or 0x70000000 // thanh nối mờ để không lấn chữ
        }
        // Đi từ mép chấm, không đè lên chấm
        fun leg(toX: Float, toY: Float) {
            val dx = toX - dotX
            val dy = toY - dotY
            val len = kotlin.math.hypot(dx, dy)
            val r = 7 * u
            if (len > r) canvas.drawLine(dotX + dx / len * r, dotY + dy / len * r, toX, toY, line)
        }
        val bendY = labelBottom + 2 * u
        if (dotY > bendY) {
            // Gấp khúc: chéo lên bên phải nhãn Hoàng Sa rồi đi thẳng vào đáy chip
            val bendX = (labelRight + 5 * u).coerceIn(chip.left + 8 * u, chip.right - 8 * u)
            leg(bendX, bendY)
            canvas.drawLine(bendX, bendY, bendX, chip.bottom, line)
        } else {
            // Chấm ở cao (miền Bắc): nối thẳng vào cạnh trái chip
            leg(chip.left, chip.centerY())
        }

        // Bản đồ mờ đi nên vẽ lại chấm định vị cho rõ
        canvas.drawCircle(dotX, dotY, 4 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        canvas.drawCircle(dotX, dotY, 4 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f * u; color = 0xFFFFFFFF.toInt()
        })

        // Kính như chip cũ: nền trong, loang màu chủ đề, vạch sáng mép trên, viền mảnh
        val radius = chip.height() / 2f
        fun glass(r: RectF, from: Int, to: Int) {
            canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(r.left, r.top, r.left, r.bottom, from, to, Shader.TileMode.CLAMP)
            })
        }
        glass(
            chip,
            if (darkText) 0xB8FFFFFF.toInt() else 0x8C0E161D.toInt(),
            if (darkText) 0x99FFFFFF.toInt() else 0xB3080D12.toInt()
        )
        glass(chip, accent and 0x00FFFFFF, (accent and 0x00FFFFFF) or 0x44000000)
        glass(RectF(chip.left + 4 * u, chip.top + u, chip.right - 4 * u, chip.top + chip.height() * 0.45f), 0x4DFFFFFF, 0x00FFFFFF)
        canvas.drawRoundRect(chip, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = u; color = if (darkText) 0x40000000 else 0x4DFFFFFF
        })
        text.setShadowLayer(2 * u, 0f, u, if (darkText) 0x66FFFFFF else 0xB3000000.toInt())
        val fm = text.fontMetrics
        canvas.drawText(name, chip.left + 9 * u, chip.centerY() - (fm.ascent + fm.descent) / 2f, text)
    }

    /** Đồng hồ giả, chỉ vẽ trên khung xem trước để biết thẻ có bị che không. */
    fun drawFakeClock(c: Context, bitmap: Bitmap, showCard: Boolean) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        // Thẻ nằm sát phía trên thì đẩy đồng hồ xuống dưới thẻ
        val start = prefs(c).getFloat("pos_last", 0.4f)
        val end = prefs(c).getFloat("pos_end", 0.6f)
        val shift = if (showCard && start < 0.15f) (h * (end - 0.07f)).coerceIn(0f, h * 0.60f) else 0f
        val now = Calendar.getInstance(AppTz.local())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCE6EAF8.toInt()
            textAlign = Paint.Align.CENTER
            textSize = w * 0.05f
        }
        canvas.drawText("${now.get(Calendar.DAY_OF_MONTH)} Thg ${now.get(Calendar.MONTH) + 1}", w / 2, h * 0.12f + shift, p)
        p.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        p.textSize = h * 0.30f
        val time = "%02d%02d".format(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        p.textScaleX = minOf(1f, w * 0.82f / p.measureText(time))
        canvas.drawText(time, w / 2, h * 0.38f + shift, p)
    }

    /** Làm mờ cả ảnh nền: [amount] 0..1 ứng với thu nhỏ 2..32 lần rồi phóng lại từng nấc cho mịn. */
    private fun blurPhoto(canvas: Canvas, image: Bitmap, amount: Float) {
        val factor = Math.pow(2.0, 1.0 + 4.0 * amount.coerceIn(0f, 1f)).toFloat()
        val targetW = max(1, (image.width / factor).roundToInt())
        val targetH = max(1, (image.height / factor).roundToInt())
        var small = image
        while (small.width / 2 > targetW) {
            small = Bitmap.createScaledBitmap(small, small.width / 2, max(1, small.height / 2), true)
        }
        small = Bitmap.createScaledBitmap(small, targetW, targetH, true)
        while (small.width * 2 < image.width) {
            small = Bitmap.createScaledBitmap(small, small.width * 2, small.height * 2, true)
        }
        canvas.drawBitmap(small, null, Rect(0, 0, image.width, image.height), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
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
        if (!AppLock.isUnlocked(c)) {
            // Chưa có mã hoặc mã hết hạn: gỡ hình đã đặt, giữ nguyên tùy chọn để mở khóa là có lại
            if (prefs(c).contains("signature")) {
                WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_LOCK)
                prefs(c).edit().remove("signature").apply()
            }
            true
        } else {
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
        }
    } catch (_: Exception) {
        false
    }

    fun enable(c: Context): Boolean {
        // Vừa bật tính năng thì lịch bật theo; đang bật sẵn (đổi ảnh nền) thì giữ lựa chọn
        if (!isEnabled(c)) prefs(c).edit().putBoolean("calendar", true).apply()
        prefs(c).edit().putBoolean("enabled", true).remove("signature").apply()
        val ok = apply(c)
        if (ok) schedule(c) else prefs(c).edit().putBoolean("enabled", false).apply()
        return ok
    }

    /** Tắt: màn hình khóa quay về dùng chung hình nền màn hình chính. */
    fun disable(c: Context) {
        prefs(c).edit().putBoolean("enabled", false).remove("signature").apply()
        val alarms = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(alarmIntent(c))
        alarms.cancel(sceneIntent(c))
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

    /** Việc cần làm đổi: chỉ thẻ "Bản tin sáng" và "Sự kiện" có mục này. */
    fun refreshForTodo(c: Context) {
        if (mode(c) != MODE_TODAY) refreshAsync(c)
    }

    /** Thuốc, thói quen đổi: chỉ thẻ "Bản tin sáng" có mục này. */
    fun refreshForHealth(c: Context) {
        if (mode(c) == MODE_BRIEF) refreshAsync(c)
    }

    /** Hẹn vẽ lại đúng lúc việc chưa xong tiếp theo đến giờ, để chuyển nó sang "quá giờ". */
    private fun scheduleNextTodo(c: Context) {
        val now = nowMinutes()
        val next = TodoHelper.ensureCurrentDayOrReset(c)
            .filter { !it.isDone && it.hour * 60 + it.minute > now }
            .minOfOrNull { it.hour * 60 + it.minute } ?: return
        val time = Calendar.getInstance(AppTz.local()).apply {
            set(Calendar.HOUR_OF_DAY, next / 60); set(Calendar.MINUTE, next % 60); set(Calendar.SECOND, 5)
        }
        val intent = PendingIntent.getBroadcast(
            c, 7302, Intent(c, LockCalendarReceiver::class.java).setAction(ACTION_DAILY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, intent)
    }

    private fun alarmIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 7301, Intent(c, LockCalendarReceiver::class.java).setAction(ACTION_DAILY),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun sceneIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 7303, Intent(c, LockCalendarReceiver::class.java).setAction(ACTION_HALF_HOUR),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Đến mốc 30 phút: có thẻ thời tiết thì tải dữ liệu rồi mới vẽ, không thì chỉ vẽ lại nền. */
    fun onHalfHour(c: Context, onDone: () -> Unit) {
        if (!isEnabled(c) || !showWeather(c)) return refreshAsync(c, onDone)
        scheduleScene(c) // hẹn mốc kế tiếp ngay, phòng khi việc tải bị hệ thống dừng
        androidx.work.WorkManager.getInstance(c.applicationContext).enqueueUniqueWork(
            "lock_weather_refresh",
            androidx.work.ExistingWorkPolicy.KEEP,
            androidx.work.OneTimeWorkRequestBuilder<LockWeatherWorker>().build()
        )
        onDone()
    }

    /** Vẽ lại ngay trên luồng hiện tại (dùng cho việc chạy nền). */
    fun redraw(c: Context) {
        if (!isEnabled(c)) return
        apply(c)
        schedule(c)
    }

    /** Hẹn vẽ lại: có nền theo vị trí thì 30 phút, chỉ có thẻ thời tiết thì theo chu kỳ widget người dùng chọn. RTC thường nên không đánh thức máy đang ngủ. */
    private fun scheduleScene(c: Context) {
        val alarms = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val scene = showCalendar(c) && placeScene(c)
        if (!scene && !showWeather(c)) return alarms.cancel(sceneIntent(c))
        val minutes = if (scene) WidgetRefresh.MIN_30 else WidgetRefresh.getMinutes(c)
        val step = minutes * 60_000L
        val next = (System.currentTimeMillis() / step + 1) * step + 5_000L
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, next, sceneIntent(c))
    }

    private fun schedule(c: Context) {
        scheduleScene(c)
        if (mode(c) == MODE_EVENTS) scheduleNextTodo(c) // chỉ thẻ "Sự kiện" có chữ "quá giờ"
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
        if (intent.action == ACTION_HALF_HOUR) LockCalendar.onHalfHour(context) { pending.finish() }
        else LockCalendar.refreshAsync(context) { pending.finish() }
    }
}

private const val ACTION_HALF_HOUR = "com.mrwind.vn.LOCK_HALF_HOUR"

class LockWeatherWorker(context: Context, params: androidx.work.WorkerParameters) :
    androidx.work.CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext
        if (LockCalendar.isEnabled(app) && LockCalendar.showWeather(app)) {
            try {
                // Đi cùng hiệu ứng nền (30 phút) thì chỉ vẽ màn hình khóa; theo chu kỳ widget thì vẽ widget chung
                WeatherService.syncWeather(app, refreshLocation = false, updateWidgets = !(LockCalendar.showCalendar(app) && LockCalendar.placeScene(app)))
            } catch (_: Exception) {
                // Mất mạng: vẽ lại bằng dữ liệu cũ, giờ cập nhật trên thẻ cho biết độ mới
            }
        }
        LockCalendar.redraw(app)
        Result.success()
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
    var atTop by remember { mutableStateOf(LockCalendar.atTop(app)) }
    var customPos by remember { mutableStateOf(LockCalendar.customPos(app)) }
    var moves by remember { mutableIntStateOf(0) }
    var blur by remember { mutableStateOf(LockCalendar.blur(app)) }
    var sceneKind by remember { mutableStateOf(LockCalendar.sceneKind(app)) }
    val placeScene = sceneKind != LockCalendar.SCENE_NONE
    var showQr by remember { mutableStateOf(LockCalendar.showQr(app)) }
    var maskQr by remember { mutableStateOf(LockCalendar.maskQr(app)) }
    val hasBank = remember { QrCodeRenderer.bankCard(app) != null }
    var qrFrame by remember { mutableStateOf(LockCalendar.qrFrame(app)) }
    var showQuote by remember { mutableStateOf(LockCalendar.showQuote(app)) }
    var quoteText by remember { mutableStateOf(LockCalendar.quoteText(app)) }
    val firstQuoteText = remember { quoteText }
    var quoteFrame by remember { mutableStateOf(LockCalendar.quoteFrame(app)) }
    var quoteBold by remember { mutableStateOf(LockCalendar.quoteBold(app)) }
    var quoteItalic by remember { mutableStateOf(LockCalendar.quoteItalic(app)) }
    var quoteUnderline by remember { mutableStateOf(LockCalendar.quoteUnderline(app)) }
    var quoteColor by remember { mutableIntStateOf(LockCalendar.quoteColor(app)) }
    var quoteDaily by remember { mutableStateOf(LockCalendar.quoteDaily(app)) }
    var showWeather by remember { mutableStateOf(LockCalendar.showWeather(app)) }
    var weatherPlace by remember { mutableStateOf(LockCalendar.weatherPlace(app)) }
    var weatherFrame by remember { mutableStateOf(LockCalendar.weatherFrame(app)) }
    var confirmReset by remember { mutableStateOf(false) }
    var showCalendar by remember {
        LockCalendar.keepSomething(app)
        mutableStateOf(LockCalendar.showCalendar(app))
    }
    var showMap by remember { mutableStateOf(LockCalendar.showMap(app)) }
    var art by remember { mutableStateOf(LockCalendar.art(app)) }
    var cardColor by remember { mutableIntStateOf(LockCalendar.cardColor(app)) }
    var birthdayDeco by remember { mutableStateOf(LockCalendar.birthdayOn(app)) }
    var cardFrame by remember { mutableStateOf(LockCalendar.cardFrame(app)) }
    var photoBlur by remember { mutableStateOf(LockCalendar.photoBlur(app)) }
    var blurAmount by remember { mutableFloatStateOf(LockCalendar.photoBlurAmount(app)) }
    var dim by remember { mutableFloatStateOf(LockCalendar.dim(app)) }
    var version by remember { mutableIntStateOf(0) }
    // Lưu ảnh mới xong thì version tăng, kiểm tra lại
    val hasPhoto = remember(version) { LockCalendar.photoFile(app).exists() }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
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

    // Bấm làm nhòe, hiện khung, bản đồ hoặc họa tiết thì tự tắt nền theo vị trí
    fun turnOffPlaceScene() {
        sceneKind = LockCalendar.SCENE_NONE
        LockCalendar.setSceneKind(app, sceneKind)
    }

    // Các công tắc tự bật / tắt theo nhau: đọc lại đúng giá trị đã lưu
    fun syncToggles() {
        showCalendar = LockCalendar.showCalendar(app)
        showWeather = LockCalendar.showWeather(app)
        showQr = LockCalendar.showQr(app)
        showQuote = LockCalendar.showQuote(app)
        quoteDaily = LockCalendar.quoteDaily(app)
    }

    // Vừa có thẻ thời tiết: tải dữ liệu mới rồi vẽ lại cả bản xem trước
    fun loadWeather() {
        scope.launch {
            WeatherService.syncWeather(app)
            version++
            LockCalendar.refreshAsync(app)
        }
    }

    fun resetAll() {
        LockCalendar.resetOptions(app)
        showCalendar = LockCalendar.showCalendar(app)
        mode = LockCalendar.mode(app)
        atTop = LockCalendar.atTop(app)
        atBottom = LockCalendar.atBottom(app)
        customPos = LockCalendar.customPos(app)
        blur = LockCalendar.blur(app)
        dim = LockCalendar.dim(app)
        cardColor = LockCalendar.cardColor(app)
        showMap = LockCalendar.showMap(app)
        art = LockCalendar.art(app)
        sceneKind = LockCalendar.sceneKind(app)
        birthdayDeco = LockCalendar.birthdayOn(app)
        cardFrame = LockCalendar.cardFrame(app)
        photoBlur = LockCalendar.photoBlur(app)
        blurAmount = LockCalendar.photoBlurAmount(app)
        showQr = LockCalendar.showQr(app)
        maskQr = LockCalendar.maskQr(app)
        qrFrame = LockCalendar.qrFrame(app)
        showQuote = LockCalendar.showQuote(app)
        quoteDaily = LockCalendar.quoteDaily(app)
        quoteFrame = LockCalendar.quoteFrame(app)
        quoteBold = LockCalendar.quoteBold(app)
        quoteItalic = LockCalendar.quoteItalic(app)
        quoteUnderline = LockCalendar.quoteUnderline(app)
        quoteColor = LockCalendar.quoteColor(app)
        showWeather = LockCalendar.showWeather(app)
        weatherPlace = LockCalendar.weatherPlace(app)
        weatherFrame = LockCalendar.weatherFrame(app)
        LockCalendar.refreshAsync(app)
    }

    BackHandler { onClose() }

    suspend fun renderPreview() {
        preview = withContext(Dispatchers.IO) {
            val photo = LockCalendar.photoFile(app).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            val card = enabled
            LockCalendar.render(app, photo, 540, (540 / aspect).toInt(), showCard = card)
                .also { LockCalendar.drawFakeClock(app, it, card) }
        }
    }

    LaunchedEffect(mode, dim, version, atBottom, blur, cardColor, showMap, art, sceneKind, showQr, maskQr, enabled, customPos, atTop, birthdayDeco, cardFrame, photoBlur, blurAmount,
        qrFrame, showCalendar, showQuote, quoteText, quoteFrame, quoteBold, quoteItalic, quoteUnderline, quoteColor, quoteDaily, showWeather, weatherPlace, weatherFrame) {
        delay(150)
        renderPreview()
    }
    // Nhấn giữ ↑ ↓: vẽ xong khung này mới lấy vị trí mới nhất, để khung xem trước chạy theo tay
    LaunchedEffect(Unit) {
        snapshotFlow { moves }.drop(1).conflate().collect { renderPreview() }
    }
    // Ngừng bấm một lúc mới đặt lại hình khóa. Đóng trang sớm thì cập nhật ngay
    LaunchedEffect(moves) {
        if (moves > 0) {
            delay(600)
            LockCalendar.refreshAsync(app)
        }
    }
    DisposableEffect(Unit) {
        onDispose { if (moves > 0) LockCalendar.refreshAsync(app) }
    }

    // Gõ xong một lúc mới đặt lại hình khóa, tránh vẽ lại sau từng phím. Đóng trang sớm thì cập nhật ngay
    LaunchedEffect(quoteText) {
        if (quoteText != firstQuoteText) {
            delay(1200)
            LockCalendar.refreshAsync(app)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            LockCalendar.fillEmptyQuote(app)
            if (LockCalendar.quoteText(app) != firstQuoteText) LockCalendar.refreshAsync(app)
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
        // Phủ tối để pháo hoa, đốm sáng phía sau không làm rối trang
        Box(Modifier.fillMaxSize().background(palette.screenBg.copy(alpha = 0.6f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Thông tin trên màn hình khóa",
                    Modifier.weight(1f).padding(end = 12.dp).basicMarquee(iterations = Int.MAX_VALUE),
                    color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
                Box(
                    Modifier.size(48.dp).glassSurface(palette, accentColor, 16.dp)
                        .clip(RoundedCornerShape(16.dp)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
            // Khung xem trước ghim phía trên, không cuộn theo các ô chỉnh. Giữ sẵn chỗ để ảnh vẽ xong không đẩy bên dưới
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).height(290.dp)
                    .aspectRatio(aspect, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(22.dp))
            ) {
                preview?.let {
                    Image(it.asImageBitmap(), "Xem trước", Modifier.fillMaxSize())
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LockCard(accentColor, palette) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Bật tính năng", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = enabled, enabled = !busy, onCheckedChange = { on ->
                            busy = true
                            scope.launch {
                                withContext(Dispatchers.IO) { if (on) LockCalendar.enable(app) else LockCalendar.disable(app) }
                                enabled = LockCalendar.isEnabled(app)
                                syncToggles()
                                if (on && !enabled) toast("Máy không cho đặt hình khóa")
                                busy = false
                            }
                        })
                    }
                    if (!enabled) {
                        Text("Bật để tùy chỉnh. Hình nền khóa hiện tại sẽ được thay.", color = palette.textPrimary.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }
                // Chưa bật thì ẩn hết các thẻ tùy chỉnh
                if (enabled) {
                LockCard(accentColor, palette) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hiển thị lịch", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = showCalendar, onCheckedChange = {
                            val hadWeather = showWeather
                            LockCalendar.setShowCalendar(app, it)
                            syncToggles()
                            LockCalendar.refreshAsync(app)
                            if (showWeather && !hadWeather) loadWeather()
                        })
                    }
                }
                // Ảnh nền: chọn ảnh và chỉnh độ tối chung một thẻ
                LockCard(accentColor, palette) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassPillButton(
                            onClick = { store.showStore = true },
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) { Text("🖼️ Kho ảnh chủ đề", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                        GlassPillButton(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) { Text("📷 Đổi ảnh", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.height(4.dp))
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
                        },
                        framed = false
                    )
                    if (hasPhoto) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Làm mờ ảnh", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = photoBlur, onCheckedChange = {
                                photoBlur = it
                                LockCalendar.setPhotoBlur(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                        if (photoBlur) {
                            LiquidGlassVolumeSlider(
                                volume = blurAmount,
                                accentColor = accentColor,
                                palette = palette,
                                onVolumeChange = { blurAmount = it },
                                title = "Độ mờ ảnh",
                                valueText = "${(blurAmount * 100).roundToInt()}%",
                                onChangeFinished = {
                                    LockCalendar.setPhotoBlurAmount(app, blurAmount)
                                    LockCalendar.refreshAsync(app)
                                },
                                framed = false
                            )
                        }
                    }
                }
                // Lưu độ tối ngay để khung xem trước vẽ đúng
                SideEffect {
                    LockCalendar.setDim(app, dim)
                    LockCalendar.setPhotoBlurAmount(app, blurAmount)
                }
                LockCard(accentColor, palette) {
                    Text("Thời tiết và vị trí", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hiển thị thẻ thời tiết", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = showWeather, onCheckedChange = {
                            LockCalendar.setShowWeather(app, it)
                            LockCalendar.keepSomething(app)
                            syncToggles()
                            LockCalendar.refreshAsync(app)
                            if (it) loadWeather()
                        })
                    }
                    if (showWeather) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Hiện vị trí", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = weatherPlace, onCheckedChange = {
                                weatherPlace = it
                                LockCalendar.setWeatherPlace(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Hiện khung", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = weatherFrame, onCheckedChange = {
                                weatherFrame = it
                                LockCalendar.setWeatherFrame(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                    }
                }
                LockCard(accentColor, palette) {
                    Text("Mã QR ngân hàng", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hiển thị mã QR", Modifier.weight(1f).alpha(if (hasBank) 1f else 0.4f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = showQr && hasBank, enabled = hasBank, onCheckedChange = {
                            LockCalendar.setShowQr(app, it)
                            LockCalendar.keepSomething(app)
                            syncToggles()
                            LockCalendar.refreshAsync(app)
                        })
                    }
                    if (!hasBank) {
                        Text("Nhập ở Cài đặt › Thông tin cá nhân", color = accent, fontSize = 12.sp)
                    } else if (showQr) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Hiện khung", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = qrFrame, onCheckedChange = {
                                qrFrame = it
                                LockCalendar.setQrFrame(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Che bớt số tài khoản", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = maskQr, onCheckedChange = {
                                maskQr = it
                                LockCalendar.setMaskQr(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                    }
                }
                LockCard(accentColor, palette) {
                    Text("Câu Quote của bạn", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hiển thị câu quote", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = showQuote, onCheckedChange = {
                            LockCalendar.setShowQuote(app, it)
                            LockCalendar.fillEmptyQuote(app)
                            LockCalendar.keepSomething(app)
                            syncToggles()
                            LockCalendar.refreshAsync(app)
                        })
                    }
                    if (showQuote) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Quote theo ngày", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = quoteDaily, onCheckedChange = {
                                LockCalendar.setQuoteDaily(app, it)
                                LockCalendar.fillEmptyQuote(app)
                                syncToggles()
                                LockCalendar.refreshAsync(app)
                            })
                        }
                        if (!quoteDaily) {
                            OutlinedTextField(
                                value = quoteText,
                                onValueChange = { input ->
                                    var v = input.replace('\n', ' ').take(LockCalendar.QUOTE_MAX)
                                    if (v.isNotEmpty() && v.last().isHighSurrogate()) v = v.dropLast(1) // không cắt đôi emoji
                                    quoteText = v
                                    LockCalendar.setQuoteText(app, v)
                                },
                                maxLines = 2,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Nhập câu quote của bạn", color = palette.textSecondary) },
                                supportingText = { Text("${quoteText.length}/${LockCalendar.QUOTE_MAX}", color = palette.textSecondary) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedBorderColor = accent,
                                    cursorColor = accent
                                )
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            @Composable
                            fun RowScope.StyleButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
                                GlassPillButton(
                                    onClick = onClick,
                                    accentColor = accentColor,
                                    palette = palette,
                                    style = if (active) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) { Icon(icon, contentDescription = label) }
                            }
                            StyleButton(Icons.Default.FormatBold, "In đậm", quoteBold) {
                                quoteBold = !quoteBold
                                LockCalendar.setQuoteBold(app, quoteBold)
                                LockCalendar.refreshAsync(app)
                            }
                            StyleButton(Icons.Default.FormatItalic, "In nghiêng", quoteItalic) {
                                quoteItalic = !quoteItalic
                                LockCalendar.setQuoteItalic(app, quoteItalic)
                                LockCalendar.refreshAsync(app)
                            }
                            StyleButton(Icons.Default.FormatUnderlined, "Gạch chân", quoteUnderline) {
                                quoteUnderline = !quoteUnderline
                                LockCalendar.setQuoteUnderline(app, quoteUnderline)
                                LockCalendar.refreshAsync(app)
                            }
                        }
                        Text("Màu chữ", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        // Cùng dãy màu với Nhật kí; 0 = mặc định
                        val colors = remember {
                            listOf(0, 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF616161.toInt()) + ACCENT_OPTIONS.map { it.colorInt }
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            colors.forEach { value ->
                                Box(
                                    Modifier.size(32.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (value == 0) Color.Transparent else Color(value))
                                        .border(
                                            if (quoteColor == value) 3.dp else 1.dp,
                                            if (quoteColor == value) accent else palette.textSecondary,
                                            androidx.compose.foundation.shape.CircleShape
                                        )
                                        .clickable {
                                            quoteColor = value
                                            LockCalendar.setQuoteColor(app, value)
                                            LockCalendar.refreshAsync(app)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (value == 0) Icon(Icons.Default.Block, contentDescription = "Mặc định", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Hiện khung", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Switch(checked = quoteFrame, onCheckedChange = {
                                quoteFrame = it
                                LockCalendar.setQuoteFrame(app, it)
                                LockCalendar.refreshAsync(app)
                            })
                        }
                    }
                }
                Box(Modifier.alpha(if (showCalendar) 1f else 0.4f)) {
                LockCard(accentColor, palette) {
                    Text("Hiện cùng lịch", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    listOf("Bản tin sáng", "Hôm nay cần biết", "Sự kiện và việc cần làm").forEachIndexed { i, label ->
                        Row(
                            Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = showCalendar) {
                                mode = i
                                LockCalendar.setMode(app, i)
                                LockCalendar.refreshAsync(app)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, Modifier.weight(1f), color = if (mode == i) accent else palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            if (mode == i) Text("✓", color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                }
                Box(Modifier.alpha(if (showCalendar) 1f else 0.4f)) {
                LockCard(accentColor, palette) {
                    Text("Hiển thị nền", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    LockCalendar.SCENE_NAMES.withIndex().chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (i, label) ->
                                GlassPillButton(
                                    onClick = {
                                        sceneKind = i
                                        LockCalendar.setSceneKind(app, i)
                                        // Chọn nền thì tắt bản đồ và họa tiết
                                        if (i != LockCalendar.SCENE_NONE) {
                                            showMap = false
                                            art = LockCalendar.ART_NONE
                                            LockCalendar.setShowMap(app, false)
                                            LockCalendar.setArt(app, art)
                                        }
                                        LockCalendar.refreshAsync(app)
                                    },
                                    accentColor = accentColor,
                                    palette = palette,
                                    enabled = showCalendar,
                                    style = if (sceneKind == i) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                            // Hàng cuối thiếu nút thì chừa trống để các nút rộng bằng nhau
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                }
                // Tắt khung thẻ lịch thì màu thẻ chỉ còn dùng cho khung trên (nếu đang hiện)
                val topFramed = (showQr && hasBank && qrFrame) || (showWeather && weatherFrame) ||
                    (showQuote && quoteFrame && !(showQr && hasBank) && !showWeather)
                val colorEnabled = if (showCalendar) !placeScene && (cardFrame || topFramed) else topFramed
                Box(Modifier.alpha(if (colorEnabled) 1f else 0.4f)) {
                LockCard(accentColor, palette) {
                    Text("Màu thẻ", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        LockCalendar.CARD_NAMES.forEachIndexed { i, name ->
                            Column(
                                Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = colorEnabled) {
                                    cardColor = i
                                    LockCalendar.setCardColor(app, i)
                                    LockCalendar.refreshAsync(app)
                                },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(44.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(Color(0xFF000000.toInt() or LockCalendar.CARD_RGB[i]))
                                        .border(
                                            if (cardColor == i) 3.dp else 1.dp,
                                            if (cardColor == i) accent else palette.textSecondary,
                                            androidx.compose.foundation.shape.CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) { if (cardColor == i) Text("✓", color = if (LockCalendar.CARD_RGB[i] == 0xF8CDDA) Color.Black else Color.White, fontWeight = FontWeight.Bold) }
                                Text(name, color = palette.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
                }
                LockCard(accentColor, palette) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Vị trí", Modifier.weight(1f), color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        listOf("↑" to -1, "↓" to 1).forEach { (label, direction) ->
                            GlassPillButton(
                                onClick = {
                                    LockCalendar.nudge(app, direction)
                                    customPos = true
                                    moves++
                                },
                                accentColor = accentColor,
                                palette = palette,
                                repeatWhilePressed = true,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.width(56.dp).height(40.dp)
                            ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Trên", "Giữa", "Dưới").forEachIndexed { i, label ->
                            val top = i == 0
                            val bottom = i == 2
                            GlassPillButton(
                                onClick = {
                                    atTop = top
                                    atBottom = bottom
                                    customPos = false
                                    LockCalendar.setAnchor(app, top, bottom)
                                    LockCalendar.refreshAsync(app)
                                },
                                accentColor = accentColor,
                                palette = palette,
                                style = if (!customPos && atTop == top && atBottom == bottom) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                }
                Box(Modifier.alpha(if (showCalendar) 1f else 0.4f)) {
                LockCard(accentColor, palette) {
                    Text("Họa tiết", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    // Mỗi hàng 3 ô bằng nhau; hàng thiếu thì chừa ô trống để chip không bị giãn
                    val selected = when {
                        placeScene -> 0
                        showMap -> 1
                        art == LockCalendar.ART_DRUM -> 2
                        art == LockCalendar.ART_DRAGON -> 3
                        art == LockCalendar.ART_BIRD -> 4
                        art == LockCalendar.ART_SNOWMAN -> 5
                        art == LockCalendar.ART_FLOWER -> 6
                        art == LockCalendar.ART_PINE -> 7
                        art == LockCalendar.ART_RANDOM -> 8
                        else -> 0
                    }
                    listOf("Không", "Bản đồ", "Trống đồng", "Rồng", "Chim lạc", "Người tuyết", "Hoa", "Cây thông", "Ngẫu nhiên").withIndex().chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (i, label) ->
                                GlassPillButton(
                                    onClick = {
                                        // Chọn họa tiết thì tắt nền theo vị trí; bấm "Không" thì giữ nguyên
                                        if (i != 0) turnOffPlaceScene()
                                        showMap = i == 1
                                        art = when (i) {
                                            2 -> LockCalendar.ART_DRUM
                                            3 -> LockCalendar.ART_DRAGON
                                            4 -> LockCalendar.ART_BIRD
                                            5 -> LockCalendar.ART_SNOWMAN
                                            6 -> LockCalendar.ART_FLOWER
                                            7 -> LockCalendar.ART_PINE
                                            8 -> LockCalendar.ART_RANDOM
                                            else -> LockCalendar.ART_NONE
                                        }
                                        LockCalendar.setShowMap(app, showMap)
                                        LockCalendar.setArt(app, art)
                                        LockCalendar.refreshAsync(app)
                                    },
                                    accentColor = accentColor,
                                    palette = palette,
                                    enabled = showCalendar,
                                    style = if (selected == i) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                }
                LockCard(accentColor, palette) {
                    Text("Hiệu ứng", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().alpha(if (showCalendar) 1f else 0.4f), verticalAlignment = Alignment.CenterVertically) {
                        Text("Mừng sinh nhật", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = birthdayDeco, enabled = showCalendar, onCheckedChange = {
                            birthdayDeco = it
                            LockCalendar.setBirthdayOn(app, it)
                            LockCalendar.refreshAsync(app)
                        })
                    }
                    Row(Modifier.fillMaxWidth().alpha(if (showCalendar) 1f else 0.4f), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hiện khung", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = cardFrame && !placeScene, enabled = showCalendar, onCheckedChange = {
                            if (!it) {
                                // Tắt khung thì tắt làm nhòe; khung trên vẫn giữ lựa chọn nhòe cũ
                                LockCalendar.setTopBlur(app, blur)
                                blur = false
                                LockCalendar.setBlur(app, false)
                            } else if (placeScene) {
                                turnOffPlaceScene()
                                blur = false
                                LockCalendar.setBlur(app, false)
                            }
                            cardFrame = it
                            LockCalendar.setCardFrame(app, it)
                            LockCalendar.refreshAsync(app)
                        })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Làm nhòe sau thẻ", Modifier.weight(1f), color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        // Tắt lịch: công tắc này chỉnh làm nhòe của thẻ trên, không đụng cài đặt của thẻ lịch
                        val savedFrame = cardFrame || placeScene
                        val blurOn = if (showCalendar) blur && cardFrame && !placeScene
                            else if (savedFrame) blur else LockCalendar.topBlur(app)
                        Switch(checked = blurOn, onCheckedChange = {
                            if (showCalendar) {
                                turnOffPlaceScene()
                                if (it) {
                                    cardFrame = true
                                    LockCalendar.setCardFrame(app, true)
                                }
                                blur = it
                                LockCalendar.setBlur(app, it)
                            } else if (savedFrame) {
                                blur = it
                                LockCalendar.setBlur(app, it)
                            } else {
                                LockCalendar.setTopBlur(app, it)
                                version++
                            }
                            LockCalendar.refreshAsync(app)
                        })
                    }
                }
                GlassPillButton(
                    onClick = { confirmReset = true },
                    accentColor = accentColor,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) { Text("Đặt lại mặc định", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        AnimatedPopupOverlay(visible = confirmReset, onDismiss = { confirmReset = false }) {
            LiquidGlassPopupSurface(palette = palette) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Đặt lại mặc định?", style = MaterialTheme.typography.titleMedium, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                    Text("Các tùy chọn hiển thị trở về ban đầu. Ảnh nền và câu quote đã nhập được giữ lại.", color = palette.popupTextPrimary, fontSize = 13.sp)
                    GlassPillButton(
                        onClick = { confirmReset = false; resetAll() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Đặt lại", fontWeight = FontWeight.Bold) }
                    GlassPopupOutlinedButton(
                        palette = palette,
                        accentColor = accentColor,
                        onClick = { confirmReset = false },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Hủy", color = palette.popupTextPrimary) }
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
                        // Số điểm ảnh gốc theo chiều ngang đang nằm trong khung
                        val fw = crop.frame.width.toFloat()
                        val visibleW = if (fw > 0f) {
                            fw / (minOf(fw / source.width, crop.frame.height.toFloat() / source.height) * crop.zoom)
                        } else 0f
                        if (visibleW > 0f && visibleW < screenW * 0.85f) {
                            Text("Ảnh hơi nhỏ hoặc phóng to nhiều, hình khóa có thể bị mờ", color = palette.popupTextPrimary, fontSize = 13.sp)
                        }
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
