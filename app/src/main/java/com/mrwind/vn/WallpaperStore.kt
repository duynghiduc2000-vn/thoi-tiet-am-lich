package com.mrwind.vn

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/*
 * Kho ảnh nền theo chủ đề, tải từ repo GitHub công khai "hinh-nen".
 * Thêm ảnh / chủ đề mới chỉ cần sửa repo (ảnh + danh-sach.json), không phải phát hành app.
 */

internal data class WallpaperItem(
    val id: String,
    val name: String,
    val imagePath: String,
    val previewPath: String,
    val bytes: Long
)

internal data class WallpaperTheme(val id: String, val name: String, val items: List<WallpaperItem>)

internal object WallpaperStore {
    private const val BASE = "https://raw.githubusercontent.com/duynghiduc2000-vn/hinh-nen/main/"
    private const val INDEX = "danh-sach.json"
    private const val MAX_BYTES = 8 * 1024 * 1024

    // Chỉ nhận tên đơn giản: id và đường dẫn được dùng làm tên file / ghép vào địa chỉ tải
    private val SAFE_ID = Regex("[A-Za-z0-9_-]+")
    private val SAFE_PATH = Regex("([A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.(jpg|jpeg|png|webp)")

    private fun download(path: String): ByteArray? {
        return try {
            val connection = URL(BASE + path).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    null
                } else {
                    connection.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            if (out.size() > MAX_BYTES) return null
                        }
                        out.toByteArray()
                    }
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun write(file: File, data: ByteArray) {
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeBytes(data)
            tmp.renameTo(file)
        } catch (_: Exception) {
        }
    }

    private fun parse(json: String): List<WallpaperTheme>? = try {
        val themes = JSONObject(json).getJSONArray("chuDe")
        (0 until themes.length()).map { t ->
            val theme = themes.getJSONObject(t)
            val images = theme.getJSONArray("anh")
            val items = (0 until images.length()).mapNotNull { i ->
                val o = images.getJSONObject(i)
                val item = WallpaperItem(
                    id = o.optString("id"),
                    name = o.optString("ten"),
                    imagePath = o.optString("anh"),
                    previewPath = o.optString("xemTruoc"),
                    bytes = o.optLong("dungLuong")
                )
                item.takeIf {
                    SAFE_ID.matches(it.id) && SAFE_PATH.matches(it.imagePath) && SAFE_PATH.matches(it.previewPath)
                }
            }
            WallpaperTheme(theme.optString("id"), theme.optString("ten"), items)
        }.filter { it.items.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

    /** Lấy danh sách mới nhất; mất mạng thì dùng bản đã lưu. null = chưa có gì để hiện. */
    suspend fun loadThemes(context: Context): List<WallpaperTheme>? = withContext(Dispatchers.IO) {
        val cache = File(context.filesDir, "wallpapers/$INDEX")
        val data = download(INDEX)
        val fresh = data?.let { parse(it.toString(Charsets.UTF_8)) }
        if (data != null && fresh != null) {
            write(cache, data)
            fresh
        } else if (cache.exists()) {
            parse(cache.readText())
        } else {
            null
        }
    }

    /** Giữ ảnh xem trước đã giải mã (tối đa 1/8 bộ nhớ app được cấp) để cuộn lại không phải đọc file. */
    private val previewCache = object : android.util.LruCache<String, ImageBitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount / 1024
    }

    private fun previewKey(item: WallpaperItem, sharp: Boolean) = "${item.id}_${item.bytes}_$sharp"

    /** Ảnh đã có sẵn trong bộ nhớ (null = chưa có), gọi được ngay trên luồng giao diện. */
    fun cachedPreview(item: WallpaperItem, downloaded: Boolean): ImageBitmap? =
        previewCache.get(previewKey(item, downloaded))

    /** Ảnh đã tải thì xem trước bằng ảnh rõ trong máy, chưa tải thì dùng ảnh mờ. */
    suspend fun loadPreview(context: Context, item: WallpaperItem): ImageBitmap? = withContext(Dispatchers.IO) {
        if (isDownloaded(context, item)) {
            previewCache.get(previewKey(item, true))?.let { return@withContext it }
            val sharp = decodeThumbnail(imageFile(context, item))
            if (sharp != null) {
                previewCache.put(previewKey(item, true), sharp)
                return@withContext sharp
            }
        }
        previewCache.get(previewKey(item, false))?.let { return@withContext it }
        val cache = File(context.cacheDir, "wallpaper_previews/${item.id}_${item.bytes}")
        val data = if (cache.exists()) cache.readBytes() else download(item.previewPath)?.also { write(cache, it) }
        data?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
            ?.also { previewCache.put(previewKey(item, false), it) }
    }

    /** Đọc ảnh ở cỡ nhỏ (rộng khoảng 360px trở lên) cho nhẹ bộ nhớ. */
    private fun decodeThumbnail(file: File): ImageBitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        var sample = 1
        while (options.outWidth / (sample * 2) >= 360) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }

    private fun imageFile(context: Context, item: WallpaperItem) =
        File(context.filesDir, "wallpapers/${item.id}.jpg")

    fun isDownloaded(context: Context, item: WallpaperItem): Boolean {
        val file = imageFile(context, item)
        return file.exists() && (item.bytes <= 0L || file.length() == item.bytes)
    }

    /** Trả về file ảnh đầy đủ (tải nếu chưa có). null = tải lỗi. */
    suspend fun fetchImage(context: Context, item: WallpaperItem): File? = withContext(Dispatchers.IO) {
        val file = imageFile(context, item)
        if (!isDownloaded(context, item)) {
            val data = download(item.imagePath) ?: return@withContext null
            // Kiểm tra đúng là ảnh trước khi lưu
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            write(file, data)
        }
        file.takeIf { it.exists() }
    }
}
