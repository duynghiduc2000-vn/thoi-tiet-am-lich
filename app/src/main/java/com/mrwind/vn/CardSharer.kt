package com.mrwind.vn

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Chia sẻ nhanh thẻ ảnh qua bảng chia sẻ của Android (Facebook, X, Messenger, Zalo...) mà không cần tải về. */
object CardSharer {
    private fun buildChooser(context: Context, bmp: Bitmap, prefix: String): Intent? = try {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { if (now - it.lastModified() > 3_600_000L) it.delete() }
        val file = File(dir, "${prefix}_$now.png")
        FileOutputStream(file).use { if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) return null }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Thẻ ảnh", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(send, "Chia sẻ thẻ ảnh").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    } catch (e: Exception) {
        null
    }

    suspend fun share(context: Context, bmp: Bitmap, prefix: String = "TheChiaSe"): Boolean {
        val chooser = withContext(Dispatchers.IO) { buildChooser(context, bmp, prefix) } ?: return false
        return try {
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            false
        }
    }
}
