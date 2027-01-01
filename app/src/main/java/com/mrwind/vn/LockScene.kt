package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import java.util.Calendar

/**
 * Nền cho thẻ màn hình khóa, lấy từ cảnh của các widget (không kèm đồng hồ, chip chữ).
 * Lớp phủ tối và màu chữ do LockCalendar xử lý chung cho mọi nền.
 */
internal object LockScene {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Vẽ vào [rect]; nơi gọi đã cắt bo góc sẵn. */
    fun draw(c: Context, canvas: Canvas, rect: RectF, kind: Int) {
        if (kind == LockCalendar.SCENE_TET) return tet(c, canvas, rect)

        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val day = trueCalendar(AppTz.local())
        val code = try { AppPrefs.getWeather(c).weatherCode } catch (_: Exception) { 0 }

        when (kind) {
            LockCalendar.SCENE_TRANG_TET ->
                cover(canvas, rect, TrangTetArt.render(day, minute, code, isMai(c), SkyTime.of(c, minute), rounded = false))
            LockCalendar.SCENE_CHO_HOA ->
                cover(canvas, rect, ChoHoaArt.render(day, minute, code, SkyTime.of(c, minute), rounded = false))
            // Cây nêu cao: chỉ được bớt ít trời, nếu không sẽ mất ngọn nêu
            LockCalendar.SCENE_CAY_NEU ->
                keepTall(canvas, rect, CayNeuArt.render(CayNeuRenderer.sceneNow(c), rounded = false), 0.93f)
            // Chỉ lấy tranh: vòng tròn giờ và đếm ngược nằm ở layout widget nên không có ở đây
            LockCalendar.SCENE_SUM_VAY ->
                cover(canvas, rect, SumVayArt.render(day, minute, code, isMai(c), SkyTime.of(c, minute), rounded = false))
            LockCalendar.SCENE_DI_CAY -> {
                val today = Calendar.getInstance()
                val female = PersonalInfoStore.load(c)?.isMale == false
                cover(canvas, rect, DiCayArt.render(c, DiCayRenderer.sceneNow(c, today, minute, code), today, minute,
                    code, female, SkyTime.of(c, minute), card = true))
            }
            else -> {
                val image = PhaoHoaArt.renderCard(c, PhaoHoaRenderer.sceneNow(c, halfHourSeed = false), rect.width(), rect.height())
                cover(canvas, rect, image)
            }
        }
    }

    // Cùng logic với các widget Tết: chưa có vị trí thì dùng đào
    private fun isMai(c: Context): Boolean =
        AppPrefs.backupPrefs(c).contains("w_lat") &&
            tetTreeKindForLatitude(AppPrefs.getWeather(c).latitude) == TetTreeKind.MAI

    /** Vừa bề ngang, neo đáy: cao quá thì cắt bớt trời, thấp quá thì nối màu trời lên trên. */
    private fun cover(canvas: Canvas, rect: RectF, image: Bitmap) {
        val height = rect.width() * image.height / image.width
        if (height < rect.height()) canvas.drawColor(topColor(image))
        canvas.drawBitmap(image, null, RectF(rect.left, rect.bottom - height, rect.right, rect.bottom), paint)
    }

    /** Giữ ít nhất [keep] chiều cao cảnh; thiếu bề ngang thì lật gương mép trái cho kín. */
    private fun keepTall(canvas: Canvas, rect: RectF, image: Bitmap, keep: Float) {
        val scale = minOf(rect.width() / image.width, rect.height() / (image.height * keep))
        val width = image.width * scale
        if (width >= rect.width() - 1f) return cover(canvas, rect, image)
        canvas.drawColor(topColor(image))
        val left = rect.right - width
        val top = rect.bottom - image.height * scale
        val mirror = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(image, Shader.TileMode.MIRROR, Shader.TileMode.CLAMP).also {
                it.setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(left, top) })
            }
        }
        canvas.drawRect(rect.left, maxOf(rect.top, top), rect.right, rect.bottom, mirror)
    }

    /** Màu trời ở mép trên (lấy giá trị giữa để tránh trúng mây, cành, hạt mưa). */
    private fun topColor(image: Bitmap): Int {
        val colors = (1..9).map { image.getPixel(image.width * it / 10, 0) }
        return colors.sortedBy { Color.red(it) + Color.green(it) + Color.blue(it) }[4]
    }

    /** Widget "Tết" ghép từ nhiều lớp; dựng lại theo bề ngang chuẩn 320 đơn vị. */
    private fun tet(c: Context, canvas: Canvas, rect: RectF) {
        val u = rect.width() / 320f
        val day = trueCalendar(AppTz.local())
        val mai = isMai(c)
        val state = try { TetCountdown.stateOf(day) } catch (_: Exception) { TetCountdown.State.Other }
        val tetDay = (state as? TetCountdown.State.InTet)?.day
        val newYearsEve = state is TetCountdown.State.Countdown && state.days == 1

        // align: 0 = sát trái/trên, 0.5 = giữa, 1 = sát phải/dưới
        fun put(res: Int, box: RectF, ax: Float = 0.5f, ay: Float = 0.5f, fill: Boolean = false) {
            val d = c.getDrawable(res) ?: return
            val w = d.intrinsicWidth.toFloat()
            val h = d.intrinsicHeight.toFloat()
            if (w <= 0 || h <= 0) return
            val s = if (fill) maxOf(box.width() / w, box.height() / h) else minOf(box.width() / w, box.height() / h)
            val x = box.left + (box.width() - w * s) * ax
            val y = box.top + (box.height() - h * s) * ay
            d.setBounds(x.toInt(), y.toInt(), (x + w * s).toInt(), (y + h * s).toInt())
            d.draw(canvas)
        }
        fun corner(right: Boolean, bottom: Boolean, w: Float, h: Float, mx: Float = 0f, my: Float = 0f): RectF {
            val x = if (right) rect.right - (mx + w) * u else rect.left + mx * u
            val y = if (bottom) rect.bottom - (my + h) * u else rect.top + my * u
            return RectF(x, y, x + w * u, y + h * u)
        }

        canvas.drawColor(0xFFB3131B.toInt())
        put(R.drawable.ic_w_tet_sun, rect)
        c.getDrawable(R.drawable.ic_w_tet_hill)?.apply {
            setBounds(rect.left.toInt(), (rect.bottom - 51 * u).toInt(), rect.right.toInt(), rect.bottom.toInt())
            draw(canvas)
        }
        val tree = TetBranchArt.render(day, mai)
        val treeBox = corner(right = false, bottom = false, w = 140f, h = 128f)
        val ts = minOf(treeBox.width() / tree.width, treeBox.height() / tree.height)
        canvas.drawBitmap(tree, null, RectF(treeBox.left, treeBox.top, treeBox.left + tree.width * ts, treeBox.top + tree.height * ts), paint)
        put(R.drawable.ic_w_tet_lantern, corner(right = true, bottom = false, w = 90f, h = 117f))
        put(R.drawable.ic_w_tet_banh_chung, corner(right = false, bottom = true, w = 63f, h = 45f, mx = 20f, my = 12f))

        if (newYearsEve || tetDay != null) put(R.drawable.ic_w_tet_fireworks, rect, fill = true)

        val lunarYear = LunarCalendar.convertSolarToLunar(
            day.get(Calendar.DAY_OF_MONTH), day.get(Calendar.MONTH) + 1, day.get(Calendar.YEAR)
        ).year
        val mascot = TetRenderer.MASCOTS.getOrNull((lunarYear + 8) % 12)
        if (tetDay != null && mascot != null) put(mascot, corner(right = true, bottom = true, w = 64f, h = 69f, mx = 12f, my = 10f))
        else put(R.drawable.ic_w_tet_lixi, corner(right = true, bottom = true, w = 47f, h = 50f, mx = 17f, my = 18f))

        if (tetDay != null && tetDay <= 10) {
            put(if (mai) R.drawable.ic_w_tet_petals_mai else R.drawable.ic_w_tet_petals_dao, rect, fill = true)
        }
    }
}
