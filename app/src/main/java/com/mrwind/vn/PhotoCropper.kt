package com.mrwind.vn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Trạng thái cắt ảnh nền cho thẻ (tỉ lệ 4:5 = 1080x1350).
 *
 * Khác bản cũ: ban đầu hiển thị TOÀN BỘ ảnh gốc (vừa khung, không bị cắt sẵn).
 * Người dùng chụm để phóng to / kéo để chọn vùng. Phần khung không có ảnh
 * (khi ảnh chưa lấp đầy khung) được lấp bằng bản mờ của chính ảnh đó.
 *
 * zoom = 1  -> thấy trọn ảnh (contain)
 * zoom lớn  -> phóng to, tối đa 5 lần mức phủ kín khung (cover)
 */
@Stable
class PhotoCropState(val src: Bitmap) {
    var frame by mutableStateOf(IntSize.Zero)
        private set
    var zoom by mutableStateOf(1f)
        private set
    var offX by mutableStateOf(0f)
        private set
    var offY by mutableStateOf(0f)
        private set

    /** Bản mờ rất nhỏ của ảnh, dùng làm nền cho phần khung trống. */
    val backdrop: Bitmap by lazy {
        val w = 32
        val h = (w.toFloat() * src.height / src.width).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun fitScale(): Float =
        if (frame.width == 0) 1f
        else min(frame.width.toFloat() / src.width, frame.height.toFloat() / src.height)

    private fun coverScale(): Float =
        if (frame.width == 0) 1f
        else max(frame.width.toFloat() / src.width, frame.height.toFloat() / src.height)

    private fun maxZoom(): Float = max(1f, coverScale() * 5f / fitScale())

    /** Hệ số phóng thực tế: pixel ảnh gốc -> pixel khung. */
    private fun scale(): Float = fitScale() * zoom

    private fun limit(imgSize: Float, frameSize: Float): Float = abs(imgSize - frameSize) / 2f

    private fun clampOffsets() {
        val s = scale()
        val lx = limit(src.width * s, frame.width.toFloat())
        val ly = limit(src.height * s, frame.height.toFloat())
        offX = offX.coerceIn(-lx, lx)
        offY = offY.coerceIn(-ly, ly)
    }

    fun onFrameSize(size: IntSize) {
        frame = size
        clampOffsets()
    }

    /** Phóng tới mức ảnh phủ kín khung (dùng cho ảnh nền ứng dụng). */
    fun fillFrame(pan: Offset = Offset.Zero) {
        if (frame.width == 0) return
        val center = Offset(frame.width / 2f, frame.height / 2f)
        transform(center, pan, coverScale() / fitScale() / zoom)
    }

    fun reset() {
        zoom = 1f
        offX = 0f
        offY = 0f
    }

    /** Phóng quanh điểm chụm (centroid) + kéo. Toạ độ tính theo khung. */
    fun transform(centroid: Offset, pan: Offset, gestureZoom: Float) {
        if (frame.width == 0) return
        val newZoom = (zoom * gestureZoom).coerceIn(1f, maxZoom())
        val g = newZoom / zoom
        val px = centroid.x - frame.width / 2f
        val py = centroid.y - frame.height / 2f
        offX = px + pan.x - (px - offX) * g
        offY = py + pan.y - (py - offY) * g
        zoom = newZoom
        clampOffsets()
    }

    /**
     * Chạm đúp: đang xem toàn ảnh -> phóng tới mức phủ kín khung (tại điểm chạm);
     * đang phóng to -> quay về xem toàn ảnh.
     */
    fun toggleZoom(tap: Offset) {
        if (frame.width == 0) return
        if (zoom > 1.05f) {
            reset()
        } else {
            val cover = coverScale() / fitScale()
            val target = if (cover > 1.05f) cover else 2f
            transform(tap, Offset.Zero, target / zoom)
        }
    }

    /** Xuất vùng đang thấy trong khung thành bitmap tỉ lệ khung (tối đa [maxWidth] px). */
    fun toBitmap(maxWidth: Int = 1080): Bitmap? {
        if (frame.width == 0 || frame.height == 0) return null
        val fw = frame.width.toFloat()
        val fh = frame.height.toFloat()
        val s = scale()
        if (s <= 0f) return null
        val outW = (fw / s).roundToInt().coerceIn(1, maxWidth)
        val outH = (outW * fh / fw).roundToInt().coerceAtLeast(1)
        val r = outW / fw
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val letterboxed = src.width * s < fw - 0.5f || src.height * s < fh - 0.5f
        if (letterboxed) {
            val bd = backdrop
            val sc = max(outW.toFloat() / bd.width, outH.toFloat() / bd.height)
            val m = Matrix().apply {
                setScale(sc, sc)
                postTranslate((outW - bd.width * sc) / 2f, (outH - bd.height * sc) / 2f)
            }
            canvas.drawBitmap(bd, m, paint)
            canvas.drawColor(0x66000000) // khớp lớp tối 40% ở bản xem trước
        }

        canvas.save()
        canvas.scale(r, r)
        canvas.translate(fw / 2f + offX, fh / 2f + offY)
        canvas.scale(s, s)
        canvas.translate(-src.width / 2f, -src.height / 2f)
        canvas.drawBitmap(src, 0f, 0f, paint)
        canvas.restore()
        return out
    }
}

@Composable
fun rememberPhotoCropState(src: Bitmap): PhotoCropState = remember(src) { PhotoCropState(src) }

/** Khung hiển thị ảnh (mặc định 4:5), kéo để di chuyển, chụm để phóng to / thu nhỏ. */
@Composable
fun PhotoCropFrame(state: PhotoCropState, modifier: Modifier = Modifier, aspect: Float = 0.8f) {
    val image = remember(state.src) { state.src.asImageBitmap() }
    val backdrop = remember(state.src) { state.backdrop.asImageBitmap() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .onSizeChanged { state.onFrameSize(it) }
            .pointerInput(state) {
                detectTapGestures(onDoubleTap = { state.toggleZoom(it) })
            }
            .pointerInput(state) {
                detectTransformGestures { centroid, pan, gestureZoom, _ ->
                    state.transform(centroid, pan, gestureZoom)
                }
            }
    ) {
        Image(
            bitmap = backdrop,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
        Image(
            bitmap = image,
            contentDescription = "Ảnh cần cắt",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = state.zoom
                    scaleY = state.zoom
                    translationX = state.offX
                    translationY = state.offY
                }
        )
    }
}
