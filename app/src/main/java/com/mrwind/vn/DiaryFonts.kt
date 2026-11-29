package com.mrwind.vn

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Một font người dùng đã tải lên. */
data class DiaryFontInfo(val id: String, val name: String, val addedAt: Long)

sealed class FontImportResult {
    data class Ok(val info: DiaryFontInfo, val hasVietnamese: Boolean) : FontImportResult()
    object Full : FontImportResult()
    object TooBig : FontImportResult()
    object Invalid : FontImportResult()
    object Failed : FontImportResult()
}

/**
 * Font do người dùng tải lên cho Nhật kí (tối đa [MAX_FONTS] font).
 * File font nằm trong bộ nhớ riêng của app: filesDir/diary_fonts/<id>.font, danh sách ở index.json.
 */
object DiaryFonts {
    const val MAX_FONTS = 5
    private const val MAX_BYTES = 10L * 1024 * 1024
    private val ID_REGEX = Regex("^[a-z0-9]{1,20}$")
    private val lock = Any()
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val familyCache = ConcurrentHashMap<String, FontFamily>()

    fun isValidId(id: String): Boolean = ID_REGEX.matches(id)

    private fun dir(context: Context): File =
        File(context.applicationContext.filesDir, "diary_fonts").apply { mkdirs() }

    private fun fileOf(context: Context, id: String) = File(dir(context), "$id.font")

    /** Danh sách font đã tải lên, cũ nhất ở đầu. */
    fun list(context: Context): List<DiaryFontInfo> = synchronized(lock) { readIndex(context) }

    private fun readIndex(context: Context): List<DiaryFontInfo> {
        val idx = File(dir(context), "index.json")
        if (!idx.exists()) return emptyList()
        return try {
            val arr = JSONArray(idx.readText())
            val out = ArrayList<DiaryFontInfo>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (!isValidId(id) || !fileOf(context, id).exists()) continue
                out.add(DiaryFontInfo(id, o.optString("name", "Font"), o.optLong("t", 0L)))
            }
            out.sortedBy { it.addedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeIndex(context: Context, items: List<DiaryFontInfo>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("t", it.addedAt)) }
        val d = dir(context)
        val tmp = File(d, "index.tmp")
        tmp.writeText(arr.toString())
        val idx = File(d, "index.json")
        if (!tmp.renameTo(idx)) {
            idx.writeText(arr.toString())
            tmp.delete()
        }
    }

    fun typeface(context: Context, id: String): Typeface? {
        if (id.isEmpty() || !isValidId(id)) return null
        typefaceCache[id]?.let { return it }
        val f = fileOf(context, id)
        if (!f.exists()) return null
        return try {
            Typeface.createFromFile(f).also { typefaceCache[id] = it }
        } catch (_: Exception) {
            null
        }
    }

    fun family(context: Context, id: String): FontFamily? {
        if (id.isEmpty()) return null
        familyCache[id]?.let { return it }
        val tf = typeface(context, id) ?: return null
        return FontFamily(tf).also { familyCache[id] = it }
    }

    fun remove(context: Context, id: String) = synchronized(lock) {
        if (!isValidId(id)) return@synchronized
        fileOf(context, id).delete()
        typefaceCache.remove(id)
        familyCache.remove(id)
        writeIndex(context, readIndex(context).filter { it.id != id })
    }

    private fun removeOldestLocked(context: Context) {
        val oldest = readIndex(context).firstOrNull() ?: return
        fileOf(context, oldest.id).delete()
        typefaceCache.remove(oldest.id)
        familyCache.remove(oldest.id)
        writeIndex(context, readIndex(context).filter { it.id != oldest.id })
    }

    private fun looksLikeFont(f: File): Boolean {
        val head = ByteArray(4)
        val n = f.inputStream().use { it.read(head) }
        if (n < 4) return false
        val s = String(head, Charsets.ISO_8859_1)
        return (head[0].toInt() == 0 && head[1].toInt() == 1 && head[2].toInt() == 0 && head[3].toInt() == 0) ||
            s == "OTTO" || s == "true" || s == "ttcf"
    }

    private fun displayName(context: Context, uri: Uri): String {
        var name: String? = null
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0)
            }
        } catch (_: Exception) {
        }
        val base = (name ?: "Font").substringBeforeLast('.').trim().ifEmpty { "Font" }
        return if (base.length > 24) base.substring(0, 24) else base
    }

    /**
     * Nhập một font từ [uri]. Nếu đã đủ [MAX_FONTS] font: khi [evictIfFull] = true thì xóa font cũ nhất
     * (chỉ xóa sau khi font mới đã hợp lệ), ngược lại trả về [FontImportResult.Full].
     */
    suspend fun import(context: Context, uri: Uri, evictIfFull: Boolean): FontImportResult =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val id = System.currentTimeMillis().toString(36)
            val tmp = File(dir(app), "$id.tmp")
            try {
                var total = 0L
                val input = app.contentResolver.openInputStream(uri) ?: return@withContext FontImportResult.Failed
                input.use { ins ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = ins.read(buf)
                            if (r < 0) break
                            total += r
                            if (total > MAX_BYTES) {
                                tmp.delete()
                                return@withContext FontImportResult.TooBig
                            }
                            out.write(buf, 0, r)
                        }
                    }
                }
                if (!looksLikeFont(tmp)) {
                    tmp.delete()
                    return@withContext FontImportResult.Invalid
                }
                val tf = try {
                    Typeface.createFromFile(tmp)
                } catch (_: Exception) {
                    tmp.delete()
                    return@withContext FontImportResult.Invalid
                }
                val hasVi = if (Build.VERSION.SDK_INT >= 23) {
                    val p = Paint().apply { typeface = tf }
                    listOf("ệ", "ư", "ơ", "ắ", "ỗ", "đ").all { p.hasGlyph(it) }
                } else true

                synchronized(lock) {
                    var items = readIndex(app)
                    if (items.size >= MAX_FONTS) {
                        if (!evictIfFull) {
                            tmp.delete()
                            return@withContext FontImportResult.Full
                        }
                        removeOldestLocked(app)
                        items = readIndex(app)
                    }
                    val final = fileOf(app, id)
                    if (!tmp.renameTo(final)) {
                        tmp.copyTo(final, overwrite = true)
                        tmp.delete()
                    }
                    val info = DiaryFontInfo(id, displayName(app, uri), System.currentTimeMillis())
                    writeIndex(app, items + info)
                    FontImportResult.Ok(info, hasVi)
                }
            } catch (_: Exception) {
                tmp.delete()
                FontImportResult.Failed
            }
        }
}
