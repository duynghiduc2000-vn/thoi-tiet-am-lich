package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.util.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.HashMap
import java.util.Locale
import java.util.UUID

/** Định dạng của một đoạn chữ trong nhật kí. [fg]/[bg] = 0 nghĩa là dùng màu mặc định / không tô nền. */
data class DiaryRun(
    val start: Int,
    val end: Int,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val fg: Int,
    val bg: Int,
    /** Cỡ chữ theo bậc: -1 nhỏ, 0 mặc định, 1 lớn, 2 rất lớn, 3 cực lớn. */
    val sz: Int = 0,
    /** Mã font người dùng tải lên ("" = font mặc định của máy). */
    val font: String = "",
    /** Căn lề của đoạn: 0 trái, 1 giữa, 2 phải, 3 đều hai lề. */
    val align: Int = 0
)

/**
 * Nền của trang nhật kí.
 * [kind]: 0 = nền tối ngẫu nhiên, 1 = nền sáng ngẫu nhiên, 2 = ảnh của người dùng, 3 = không nền (nền cơ bản của app).
 */
data class DiaryBgSpec(
    val kind: Int = 0,
    val seed: Int = 1,
    val themeIndex: Int = 0,
    val styleIndex: Int = 0
)

data class DiaryEntry(
    val id: String,
    val date: String, // yyyy-MM-dd
    val createdAt: Long,
    val updatedAt: Long,
    val text: String,
    val runs: List<DiaryRun>,
    val bg: DiaryBgSpec,
    /** Tên tiêu đề do người dùng đặt; rỗng = "Nhật kí N" theo thứ tự trong ngày. */
    val title: String = ""
)

class DiarySearchHit(
    val entry: DiaryEntry,
    val snippet: String,
    val hlStart: Int,
    val hlEnd: Int,
    /** Vị trí từ khóa trong tiêu đề (-1 = tiêu đề không khớp). */
    val titleHlStart: Int = -1,
    val titleHlEnd: Int = -1
)

class DiaryParsedEntry(
    val entry: DiaryEntry,
    val photoBytes: ByteArray?,
    val inlineBytes: ByteArray? = null,
    val audioBytes: ByteArray? = null,
    /** Khối thời tiết gắn với bài (null = bài không có). */
    val weather: String? = null
)

object DiaryStore {
    /** Độ dài tối đa của tiêu đề nhật kí do người dùng đặt. */
    const val MAX_TITLE = 40

    /** Mỗi bài nhật kí tối đa 1000 ký tự. */
    const val MAX_CHARS = 1000

    /** Đoạn ghi âm đính kèm: tối đa 1 đoạn / nhật kí, dài tối đa 5 phút. */
    const val MAX_AUDIO_MS = 5 * 60 * 1000

    /** Tạo được thẻ khi nhiều hơn 20 ký tự và không vượt quá 500 ký tự. */
    const val CARD_MIN_EXCLUSIVE = 20
    const val CARD_MAX = 500

    private const val DIR = "diary"
    private const val PREFS = "diary_prefs"
    private const val MAX_BACKUP_ENTRIES = 20000
    private val ID_REGEX = Regex("[A-Za-z0-9_-]{8,64}")
    private val KEY_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val WEEKDAYS = arrayOf("Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy")

    // ---------------------------------------------------------------------
    //  NGÀY THÁNG
    // ---------------------------------------------------------------------

    fun keyOf(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun todayKey(): String {
        val c = trueCalendar(AppTz.local())
        return keyOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun parseKey(key: String): Triple<Int, Int, Int>? {
        if (!KEY_REGEX.matches(key)) return null
        val y = key.substring(0, 4).toIntOrNull() ?: return null
        val m = key.substring(5, 7).toIntOrNull() ?: return null
        val d = key.substring(8, 10).toIntOrNull() ?: return null
        return Triple(y, m, d)
    }

    fun isValidKey(key: String): Boolean {
        val (y, m, d) = parseKey(key) ?: return false
        if (y !in 2000..2200) return false
        return try {
            val c = Calendar.getInstance()
            c.isLenient = false
            c.clear()
            c.set(y, m - 1, d)
            c.timeInMillis
            true
        } catch (_: Exception) {
            false
        }
    }

    /** yyyy-MM-dd -> dd/MM/yyyy */
    fun displayDate(key: String): String {
        val (y, m, d) = parseKey(key) ?: return key
        return String.format(Locale.US, "%02d/%02d/%04d", d, m, y)
    }

    fun weekdayName(key: String): String {
        val (y, m, d) = parseKey(key) ?: return ""
        val c = Calendar.getInstance()
        c.clear()
        c.set(y, m - 1, d)
        return WEEKDAYS[(c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
    }

    fun fullDateLabel(key: String): String = "${weekdayName(key)}, ${displayDate(key)}"

    fun timeLabel(millis: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))

    fun newId(): String = UUID.randomUUID().toString().replace("-", "")

    // ---------------------------------------------------------------------
    //  LƯU TRỮ: mỗi bài là 1 file JSON trong bộ nhớ riêng của app (+ 1 file ảnh nền nếu có)
    // ---------------------------------------------------------------------

    private fun dir(context: Context): File {
        val d = File(context.filesDir, DIR)
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun entryFile(context: Context, id: String) = File(dir(context), "$id.json")
    fun photoFile(context: Context, id: String) = File(dir(context), "$id.jpg")

    /** Ảnh chèn trong bài (khác ảnh nền): mỗi bài tối đa 1 ảnh. */
    fun inlineFile(context: Context, id: String) = File(dir(context), "${id}_in.jpg")

    /** Đoạn ghi âm đính kèm bài (AAC trong m4a, mono 16kHz 32kbps ~ 1,2MB cho 5 phút). */
    fun audioFile(context: Context, id: String) = File(dir(context), "${id}_au.m4a")

    /** Khối thời tiết gắn với bài: 1 dòng chữ, hiện thành khung riêng ở đầu bài (không nằm trong chữ của bài, không vào thẻ). */
    fun weatherFile(context: Context, id: String) = File(dir(context), "${id}_wx.txt")

    /**
     * Màn soạn thảo đặt giá trị này ngay trước khi lưu: null = không đổi khối thời tiết, "" = xóa khối,
     * còn lại = nội dung khối. [save] đọc rồi xóa giá trị này.
     */
    @Volatile
    var weatherToSave: String? = null

    suspend fun loadWeather(context: Context, id: String): String? = withContext(Dispatchers.IO) {
        try {
            if (!ID_REGEX.matches(id)) return@withContext null
            val f = weatherFile(context, id)
            if (f.exists()) f.readText(Charsets.UTF_8).trim().take(200).takeIf { it.isNotEmpty() } else null
        } catch (_: Exception) {
            null
        }
    }

    /** Chữ hiện ở thẻ trong danh sách: bỏ ký tự ảnh, thay bằng nhãn [Ảnh]. */
    fun previewText(text: String): String {
        if (text.indexOf(DIARY_IMG_CHAR) < 0) return text.replace('\n', ' ')
        val rest = text.replace(DIARY_IMG_CHAR.toString(), "").replace('\n', ' ').trim()
        return if (rest.isEmpty()) "[Ảnh]" else "[Ảnh] $rest"
    }

    /** Đọc ảnh người dùng chọn: giảm cỡ (cạnh dài tối đa [maxSide]px) và xoay đúng chiều theo EXIF. */
    suspend fun loadInlineFromUri(context: Context, uri: Uri, maxSide: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@withContext null
                val orientation = try {
                    resolver.openInputStream(uri)?.use {
                        android.media.ExifInterface(it).getAttributeInt(
                            android.media.ExifInterface.TAG_ORIENTATION,
                            android.media.ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: android.media.ExifInterface.ORIENTATION_NORMAL
                } catch (_: Exception) {
                    android.media.ExifInterface.ORIENTATION_NORMAL
                }
                val degrees = when (orientation) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                val longest = maxOf(bmp.width, bmp.height)
                val scale = if (longest > maxSide) maxSide.toFloat() / longest else 1f
                if (degrees != 0f || scale < 1f) {
                    val m = Matrix()
                    if (scale < 1f) m.postScale(scale, scale)
                    if (degrees != 0f) m.postRotate(degrees)
                    val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    if (out !== bmp) bmp.recycle()
                    bmp = out
                }
                bmp
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
        }

    suspend fun loadInline(context: Context, id: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val f = inlineFile(context, id)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) {
                file.writeBytes(bytes)
                tmp.delete()
            }
        }
    }

    private fun encode(e: DiaryEntry): JSONObject {
        val o = JSONObject()
        o.put("id", e.id)
        o.put("date", e.date)
        o.put("created", e.createdAt)
        o.put("updated", e.updatedAt)
        o.put("text", e.text)
        if (e.title.isNotEmpty()) o.put("title", e.title)
        val runs = JSONArray()
        for (r in e.runs) {
            runs.put(
                JSONObject()
                    .put("s", r.start)
                    .put("e", r.end)
                    .put("b", r.bold)
                    .put("i", r.italic)
                    .put("u", r.underline)
                    .put("fg", r.fg)
                    .put("bg", r.bg)
                    .put("sz", r.sz)
                    .put("f", r.font)
                    .apply { if (r.align != 0) put("a", r.align) }
            )
        }
        o.put("runs", runs)
        o.put(
            "bg",
            JSONObject()
                .put("k", e.bg.kind)
                .put("seed", e.bg.seed)
                .put("t", e.bg.themeIndex)
                .put("st", e.bg.styleIndex)
        )
        return o
    }

    private fun decode(o: JSONObject): DiaryEntry? {
        val id = o.optString("id")
        if (!ID_REGEX.matches(id)) return null
        val date = o.optString("date")
        if (!isValidKey(date)) return null
        var text = o.optString("text", "")
        if (text.length > MAX_CHARS) text = text.substring(0, MAX_CHARS)
        val runs = ArrayList<DiaryRun>()
        val arr = o.optJSONArray("runs")
        if (arr != null) {
            for (i in 0 until minOf(arr.length(), 500)) {
                val r = arr.optJSONObject(i) ?: continue
                val s = r.optInt("s", 0).coerceIn(0, text.length)
                val e = r.optInt("e", 0).coerceIn(s, text.length)
                if (e > s) {
                    runs.add(
                        DiaryRun(
                            s, e,
                            r.optBoolean("b"), r.optBoolean("i"), r.optBoolean("u"),
                            r.optInt("fg", 0), r.optInt("bg", 0),
                            r.optInt("sz", 0).coerceIn(-1, 3),
                            r.optString("f", "").takeIf { DiaryFonts.isValidId(it) } ?: "",
                            r.optInt("a", 0).coerceIn(0, 3)
                        )
                    )
                }
            }
        }
        val b = o.optJSONObject("bg")
        val bg = if (b != null) {
            DiaryBgSpec(
                kind = b.optInt("k", 0).coerceIn(0, 3),
                seed = b.optInt("seed", 1),
                themeIndex = b.optInt("t", 0).coerceAtLeast(0),
                styleIndex = b.optInt("st", 0).coerceAtLeast(0)
            )
        } else {
            DiaryBgSpec()
        }
        val created = o.optLong("created", TrueTime.now())
        val updated = o.optLong("updated", created)
        return DiaryEntry(id, date, created, updated, text, runs, bg, o.optString("title", "").take(MAX_TITLE))
    }

    /** Đọc toàn bộ nhật kí (đã sắp theo ngày rồi giờ tạo, cũ trước). */
    suspend fun loadAll(context: Context): List<DiaryEntry> = withContext(Dispatchers.IO) {
        val files = dir(context).listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?: return@withContext emptyList<DiaryEntry>()
        val out = ArrayList<DiaryEntry>()
        for (f in files) {
            try {
                val e = decode(JSONObject(f.readText(Charsets.UTF_8)))
                if (e != null) out.add(e)
            } catch (_: Exception) {
            }
        }
        out.sortedWith(compareBy<DiaryEntry>({ it.date }, { it.createdAt }))
    }

    /**
     * Lưu 1 bài. [photo] chỉ cần truyền khi nền là ảnh và ảnh mới được chọn/cắt.
     * Ảnh chèn trong bài: [inlineKeep] = true thì giữ nguyên file cũ; false thì ghi [inlineBitmap] (hoặc xóa file nếu null).
     */
    suspend fun save(
        context: Context,
        entry: DiaryEntry,
        photo: Bitmap?,
        inlineBitmap: Bitmap? = null,
        inlineKeep: Boolean = true,
        audioKeep: Boolean = true,
        audioSource: File? = null
    ): Boolean =
        withContext(Dispatchers.IO) {
            val wx = weatherToSave
            weatherToSave = null
            try {
                if (entry.bg.kind == 2) {
                    if (photo != null) {
                        val bos = ByteArrayOutputStream()
                        photo.compress(Bitmap.CompressFormat.JPEG, 88, bos)
                        writeAtomic(photoFile(context, entry.id), bos.toByteArray())
                    }
                } else {
                    photoFile(context, entry.id).delete()
                }
                if (!inlineKeep) {
                    if (inlineBitmap != null) {
                        val bos = ByteArrayOutputStream()
                        inlineBitmap.compress(Bitmap.CompressFormat.JPEG, 85, bos)
                        writeAtomic(inlineFile(context, entry.id), bos.toByteArray())
                    } else {
                        inlineFile(context, entry.id).delete()
                    }
                }
                // Ghi âm: audioKeep = true giữ nguyên file cũ; false thì chép [audioSource] vào (hoặc xóa file nếu null)
                if (!audioKeep) {
                    val dst = audioFile(context, entry.id)
                    if (audioSource != null && audioSource.exists() && audioSource.absolutePath != dst.absolutePath) {
                        writeAtomic(dst, audioSource.readBytes())
                    } else if (audioSource == null) {
                        dst.delete()
                    }
                }
                // Khối thời tiết: null = giữ nguyên, rỗng = xóa, có chữ = ghi lại
                if (wx != null) {
                    val wf = weatherFile(context, entry.id)
                    if (wx.isBlank()) wf.delete()
                    else writeAtomic(wf, wx.trim().take(200).toByteArray(Charsets.UTF_8))
                }
                writeAtomic(entryFile(context, entry.id), encode(entry).toString().toByteArray(Charsets.UTF_8))
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun loadPhoto(context: Context, id: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val f = photoFile(context, id)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun delete(context: Context, id: String) = withContext(Dispatchers.IO) {
        if (!ID_REGEX.matches(id)) return@withContext
        entryFile(context, id).delete()
        photoFile(context, id).delete()
        inlineFile(context, id).delete()
        audioFile(context, id).delete()
        weatherFile(context, id).delete()
    }

    suspend fun deleteAll(context: Context) = withContext(Dispatchers.IO) {
        dir(context).listFiles()?.forEach { it.delete() }
        Unit
    }

    // ---------------------------------------------------------------------
    //  TÌM KIẾM: gõ đúng cụm ký tự có trong tiêu đề hoặc nội dung nhật kí (không phân biệt hoa/thường).
    //  Gõ càng chính xác thì kết quả càng đúng.
    // ---------------------------------------------------------------------

    fun search(entries: List<DiaryEntry>, rawQuery: String, limit: Int = 60): List<DiarySearchHit> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val hits = ArrayList<DiarySearchHit>()
        val ordered = entries.sortedWith(
            compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.createdAt }
        )
        for (e in ordered) {
            // Bỏ ký tự ảnh chèn để không tìm / hiện nhầm
            val txt = e.text.replace(DIARY_IMG_CHAR.toString(), "")
            val idx = txt.indexOf(q, ignoreCase = true)
            val tIdx = if (e.title.isEmpty()) -1 else e.title.indexOf(q, ignoreCase = true)
            if (idx < 0 && tIdx < 0) continue
            val tEnd = if (tIdx >= 0) tIdx + q.length else -1
            if (idx < 0) {
                // Chỉ khớp tiêu đề: hiện phần đầu nội dung, không tô sáng trong nội dung
                val head = txt.take(120).replace('\n', ' ') + if (txt.length > 120) "…" else ""
                hits.add(DiarySearchHit(e, head, 0, 0, tIdx, tEnd))
            } else {
                val from = (idx - 40).coerceAtLeast(0)
                val to = (idx + q.length + 80).coerceAtMost(txt.length)
                val pre = if (from > 0) "…" else ""
                val post = if (to < txt.length) "…" else ""
                val snip = pre + txt.substring(from, to).replace('\n', ' ') + post
                val hs = pre.length + (idx - from)
                hits.add(DiarySearchHit(e, snip, hs, (hs + q.length).coerceAtMost(snip.length), tIdx, tEnd))
            }
            if (hits.size >= limit) break
        }
        return hits
    }

    // ---------------------------------------------------------------------
    //  MÃ PIN 4 SỐ (+ vân tay do DiaryBiometric xử lý)
    // ---------------------------------------------------------------------

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun hashPin(salt: String, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(("$salt:$pin").toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hasPin(context: Context): Boolean = !prefs(context).getString("pin_hash", null).isNullOrEmpty()

    fun setPin(context: Context, pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = saltBytes.joinToString("") { "%02x".format(it) }
        prefs(context).edit()
            .putString("pin_salt", salt)
            .putString("pin_hash", hashPin(salt, pin))
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val salt = p.getString("pin_salt", null) ?: return false
        val hash = p.getString("pin_hash", null) ?: return false
        return MessageDigest.isEqual(hash.toByteArray(Charsets.UTF_8), hashPin(salt, pin).toByteArray(Charsets.UTF_8))
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove("pin_salt").remove("pin_hash").remove("bio").apply()
    }

    /** Vân tay chỉ có tác dụng khi đã có mã PIN. */
    fun biometricEnabled(context: Context): Boolean =
        hasPin(context) && prefs(context).getBoolean("bio", false)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("bio", enabled && hasPin(context)).apply()
    }

    // ---------------------------------------------------------------------
    //  SAO LƯU / KHÔI PHỤC: 1 file JSON riêng cho nhật kí (kèm ảnh nền nếu có)
    // ---------------------------------------------------------------------

    fun suggestedBackupFileName(): String =
        "nhat_ky_" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(TrueTime.now())) + ".json"

    suspend fun exportAllToUri(context: Context, uri: Uri): Boolean {
        val all = loadAll(context)
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
                stream.use { out ->
                    val w = BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8), 64 * 1024)
                    w.write("{\"app\":\"thoi_tiet_am_lich\",\"type\":\"diary\",\"version\":1,\"entries\":[")
                    var first = true
                    for (e in all) {
                        val o = encode(e)
                        if (e.bg.kind == 2) {
                            val pf = photoFile(context, e.id)
                            if (pf.exists() && pf.length() < 2_000_000L) {
                                o.put("photoB64", Base64.encodeToString(pf.readBytes(), Base64.NO_WRAP))
                            }
                        }
                        val inf = inlineFile(context, e.id)
                        if (inf.exists() && inf.length() < 2_000_000L) {
                            o.put("inlineB64", Base64.encodeToString(inf.readBytes(), Base64.NO_WRAP))
                        }
                        val auf = audioFile(context, e.id)
                        if (auf.exists() && auf.length() < 2_200_000L) {
                            o.put("audioB64", Base64.encodeToString(auf.readBytes(), Base64.NO_WRAP))
                        }
                        val wxf = weatherFile(context, e.id)
                        if (wxf.exists() && wxf.length() < 2_000L) {
                            o.put("weather", wxf.readText(Charsets.UTF_8).trim())
                        }
                        if (!first) w.write(",")
                        first = false
                        w.write(o.toString())
                    }
                    w.write("]}")
                    w.flush()
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Khôi phục kiểu "từng bài một": đọc 1 bài (kèm ảnh, ghi âm), ghi xuống máy rồi mới đọc bài kế,
     * nên bộ nhớ không tăng theo số bài. Lượt đầu chỉ kiểm tra file và đếm bài, chưa ghi gì.
     * [onProgress] (đã xong, tổng) được gọi trên luồng nền. Trả về số bài đã khôi phục.
     */
    suspend fun importBackup(context: Context, uri: Uri, onProgress: (Int, Int) -> Unit): Int =
        withContext(Dispatchers.IO) {
            var total = 0
            var type: String? = null
            readEntries(context, uri, onType = { type = it }) { r ->
                r.skipValue()
                total++
            }
            if (type != "diary") throw IOException("Đây không phải file sao lưu nhật kí")
            total = minOf(total, MAX_BACKUP_ENTRIES)

            val existing = existingEntries(context)
            var done = 0
            var count = 0
            try {
                readEntries(context, uri, onType = {}) { r ->
                    if (done >= MAX_BACKUP_ENTRIES) {
                        r.skipValue()
                    } else {
                        val p = parseEntry(r)
                        if (p != null && restoreOne(context, p, existing)) count++
                        done++
                        onProgress(done, total)
                    }
                }
            } catch (e: Exception) {
                throw IOException("Khôi phục bị dừng sau $count bài. Hãy kiểm tra bộ nhớ trống rồi thử lại.")
            }
            count
        }

    /** Duyệt file sao lưu; [onEntry] phải đọc hoặc bỏ qua đúng 1 phần tử của "entries". */
    private fun readEntries(
        context: Context,
        uri: Uri,
        onType: (String) -> Unit,
        onEntry: (JsonReader) -> Unit
    ) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Không mở được file đã chọn")
        try {
            JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { r ->
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "type" -> onType(r.nextString())
                        "entries" -> {
                            r.beginArray()
                            while (r.hasNext()) onEntry(r)
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("File không đúng định dạng sao lưu nhật kí")
        } finally {
            input.close()
        }
    }

    private fun parseEntry(r: JsonReader): DiaryParsedEntry? {
        var id = ""
        var date = ""
        var created = 0L
        var updated = 0L
        var text = ""
        val runs = ArrayList<DiaryRun>()
        var bg = DiaryBgSpec()
        var title = ""
        var photo: ByteArray? = null
        var inline: ByteArray? = null
        var audio: ByteArray? = null
        var weather: String? = null
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "id" -> id = r.nextString()
                "date" -> date = r.nextString()
                "created" -> created = r.nextLong()
                "updated" -> updated = r.nextLong()
                "text" -> text = r.nextString()
                "title" -> title = if (r.peek() == android.util.JsonToken.STRING) r.nextString().take(MAX_TITLE) else { r.skipValue(); "" }
                "runs" -> {
                    r.beginArray()
                    while (r.hasNext()) {
                        if (runs.size < 500) runs.add(parseRun(r)) else r.skipValue()
                    }
                    r.endArray()
                }
                "bg" -> bg = parseBg(r)
                "weather" -> weather = if (r.peek() == android.util.JsonToken.STRING) r.nextString().trim().take(200) else { r.skipValue(); null }
                "inlineB64" -> {
                    val s = r.nextString()
                    if (s.length < 3_000_000) {
                        inline = try {
                            Base64.decode(s, Base64.NO_WRAP)
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                "audioB64" -> {
                    val s = r.nextString()
                    if (s.length < 3_200_000) {
                        audio = try {
                            Base64.decode(s, Base64.NO_WRAP)
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                "photoB64" -> {
                    val s = r.nextString()
                    if (s.length < 3_000_000) {
                        photo = try {
                            Base64.decode(s, Base64.NO_WRAP)
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        if (!ID_REGEX.matches(id) || !isValidKey(date)) return null
        if (text.length > MAX_CHARS) text = text.substring(0, MAX_CHARS)
        val clamped = runs.mapNotNull { run ->
            val s = run.start.coerceIn(0, text.length)
            val e = run.end.coerceIn(s, text.length)
            if (e > s) run.copy(start = s, end = e) else null
        }
        if (created <= 0L) created = TrueTime.now()
        if (updated <= 0L) updated = created
        val safeBg = bg.copy(
            kind = bg.kind.coerceIn(0, 3),
            themeIndex = bg.themeIndex.coerceAtLeast(0),
            styleIndex = bg.styleIndex.coerceAtLeast(0)
        )
        return DiaryParsedEntry(DiaryEntry(id, date, created, updated, text, clamped, safeBg, title), photo, inline, audio, weather)
    }

    private fun parseRun(r: JsonReader): DiaryRun {
        var s = 0
        var e = 0
        var b = false
        var i = false
        var u = false
        var fg = 0
        var bg = 0
        var sz = 0
        var font = ""
        var align = 0
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "s" -> s = r.nextInt()
                "e" -> e = r.nextInt()
                "b" -> b = r.nextBoolean()
                "i" -> i = r.nextBoolean()
                "u" -> u = r.nextBoolean()
                "fg" -> fg = r.nextInt()
                "bg" -> bg = r.nextInt()
                "sz" -> sz = r.nextInt().coerceIn(-1, 3)
                "f" -> font = if (r.peek() == android.util.JsonToken.STRING) r.nextString().takeIf { DiaryFonts.isValidId(it) } ?: "" else { r.skipValue(); "" }
                "a" -> align = r.nextInt().coerceIn(0, 3)
                else -> r.skipValue()
            }
        }
        r.endObject()
        return DiaryRun(s, e, b, i, u, fg, bg, sz, font, align)
    }

    private fun parseBg(r: JsonReader): DiaryBgSpec {
        var k = 0
        var seed = 1
        var t = 0
        var st = 0
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "k" -> k = r.nextInt()
                "seed" -> seed = r.nextInt()
                "t" -> t = r.nextInt()
                "st" -> st = r.nextInt()
                else -> r.skipValue()
            }
        }
        r.endObject()
        return DiaryBgSpec(k, seed, t, st)
    }

    /** id -> thời điểm sửa của các bài đang có trong máy. */
    private fun existingEntries(context: Context): HashMap<String, Long> {
        val existing = HashMap<String, Long>()
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".json") }?.forEach { f ->
            try {
                val e = decode(JSONObject(f.readText(Charsets.UTF_8)))
                if (e != null) existing[e.id] = e.updatedAt
            } catch (_: Exception) {
            }
        }
        return existing
    }

    /** Ghi 1 bài từ file sao lưu; bỏ qua (false) nếu bản trong máy mới bằng hoặc mới hơn. */
    private fun restoreOne(context: Context, p: DiaryParsedEntry, existing: HashMap<String, Long>): Boolean {
        val e = p.entry
        val cur = existing[e.id]
        if (cur != null && e.updatedAt <= cur) return false
        var entry = e
        if (e.bg.kind == 2) {
            val bytes = p.photoBytes
            val ok = bytes != null && try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                opts.outWidth > 0 && opts.outHeight > 0
            } catch (_: Exception) {
                false
            }
            if (ok && bytes != null) {
                writeAtomic(photoFile(context, e.id), bytes)
            } else {
                // Mất ảnh nền: dùng nền ngẫu nhiên thay thế
                entry = e.copy(bg = DiaryBgSpec(0, e.bg.seed, 0, 0))
            }
        } else {
            photoFile(context, e.id).delete()
        }
        // Ảnh chèn trong bài
        val inBytes = p.inlineBytes
        if (entry.text.indexOf(DIARY_IMG_CHAR) >= 0 && inBytes != null) {
            val okIn = try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(inBytes, 0, inBytes.size, opts)
                opts.outWidth > 0 && opts.outHeight > 0
            } catch (_: Exception) {
                false
            }
            if (okIn) writeAtomic(inlineFile(context, e.id), inBytes)
        } else if (entry.text.indexOf(DIARY_IMG_CHAR) < 0) {
            inlineFile(context, e.id).delete()
        }
        // Ghi âm đính kèm: có dữ liệu thì ghi lại, không có thì xóa file cũ (tránh lẫn với bài trùng id)
        val auBytes = p.audioBytes
        if (auBytes != null && auBytes.isNotEmpty()) writeAtomic(audioFile(context, e.id), auBytes)
        else audioFile(context, e.id).delete()
        // Khối thời tiết của bài
        val wxText = p.weather
        if (!wxText.isNullOrBlank()) writeAtomic(weatherFile(context, e.id), wxText.trim().toByteArray(Charsets.UTF_8))
        else weatherFile(context, e.id).delete()
        writeAtomic(entryFile(context, e.id), encode(entry).toString().toByteArray(Charsets.UTF_8))
        existing[e.id] = e.updatedAt
        return true
    }
}
