package com.mrwind.vn

import android.graphics.*
import java.util.Calendar
import kotlin.random.Random

/**
 * Cành đào / mai 9 bông của widget "Tết" (hệ tọa độ 420x385, giống ảnh ic_w_tet_dao / mai).
 * Trước Tết hơn 60 ngày và từ Mùng 11: chỉ có nụ. 60 ngày cuối: nở ngẫu nhiên từng cánh, Mùng 1 nở hết.
 * Mùng 2..10: mỗi ngày rụng 1 bông, Mùng 10 hết hoa.
 */
internal object TetBranchArt {
    /** Mỗi bông 7 hình tròn (x, y, bán kính): 5 cánh, nhụy, tâm nhụy. */
    private val FLOWERS = arrayOf(
        floatArrayOf(66f, 84f, 23f, 83.1f, 96.4f, 23f, 76.6f, 116.6f, 23f, 55.4f, 116.6f, 23f, 48.9f, 96.4f, 23f, 66f, 102f, 11f, 66f, 102f, 4.5f),
        floatArrayOf(145f, 109f, 23f, 162.1f, 121.4f, 23f, 155.6f, 141.6f, 23f, 134.4f, 141.6f, 23f, 127.9f, 121.4f, 23f, 145f, 127f, 11f, 145f, 127f, 4.5f),
        floatArrayOf(236f, 48f, 23f, 253.1f, 60.4f, 23f, 246.6f, 80.6f, 23f, 225.4f, 80.6f, 23f, 218.9f, 60.4f, 23f, 236f, 66f, 11f, 236f, 66f, 4.5f),
        floatArrayOf(321f, 54f, 23f, 338.1f, 66.4f, 23f, 331.6f, 86.6f, 23f, 310.4f, 86.6f, 23f, 303.9f, 66.4f, 23f, 321f, 72f, 11f, 321f, 72f, 4.5f),
        floatArrayOf(199f, 193f, 23f, 216.1f, 205.4f, 23f, 209.6f, 225.6f, 23f, 188.4f, 225.6f, 23f, 181.9f, 205.4f, 23f, 199f, 211f, 11f, 199f, 211f, 4.5f),
        floatArrayOf(290f, 181f, 23f, 307.1f, 193.4f, 23f, 300.6f, 213.6f, 23f, 279.4f, 213.6f, 23f, 272.9f, 193.4f, 23f, 290f, 199f, 11f, 290f, 199f, 4.5f),
        floatArrayOf(375f, 157f, 23f, 392.1f, 169.4f, 23f, 385.6f, 189.6f, 23f, 364.4f, 189.6f, 23f, 357.9f, 169.4f, 23f, 375f, 175f, 11f, 375f, 175f, 4.5f),
        floatArrayOf(163f, 272f, 23f, 180.1f, 284.4f, 23f, 173.6f, 304.6f, 23f, 152.4f, 304.6f, 23f, 145.9f, 284.4f, 23f, 163f, 290f, 11f, 163f, 290f, 4.5f),
        floatArrayOf(103f, 333f, 23f, 120.1f, 345.4f, 23f, 113.6f, 365.6f, 23f, 92.4f, 365.6f, 23f, 85.9f, 345.4f, 23f, 103f, 351f, 11f, 103f, 351f, 4.5f)
    )
    private val DAO = arrayOf(
        intArrayOf(0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFFFC4D3.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt()),
        intArrayOf(0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFFF9DB5.toInt(), 0xFFC2410C.toInt(), 0xFFFFD36B.toInt())
    )
    private val MAI = arrayOf(
        intArrayOf(0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFFFE14D.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt()),
        intArrayOf(0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFFFCB05.toInt(), 0xFFD97706.toInt(), 0xFFFFF6C2.toInt())
    )

    private val FALL_ORDER = intArrayOf(4, 1, 7, 2, 8, 0, 5, 3, 6)

    fun render(today: Calendar, mai: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(420, 385, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = 0xFF4A1F14.toInt()
        }
        fun branch(x1: Float, y1: Float, qx: Float, qy: Float, x2: Float, y2: Float, width: Float) {
            FlowerArt.limb(cv, x1, y1, qx, qy, x2, y2, width * 1.3f, width * .6f)
        }
        branch(0f, 90f, 105f, 115f, 185f, 185f, 16f)
        branch(185f, 185f, 280f, 285f, 375f, 180f, 16f)
        branch(125f, 108f, 195f, 55f, 325f, 70f, 12f)
        branch(197f, 210f, 175f, 290f, 100f, 352f, 10f)

        val state = TetCountdown.stateOf(today)
        val tetDay = (state as? TetCountdown.State.InTet)?.day
        val daysLeft = TetCountdown.daysToTet(today, TetCountdown.BLOOM_DAYS)
        val tetYear = (today.clone() as Calendar)
            .apply { add(Calendar.DAY_OF_MONTH, daysLeft ?: 0) }.get(Calendar.YEAR)
        // Seed theo năm Tết: cánh nào nở hôm nào là ngẫu nhiên nhưng vẽ lại không bị đổi
        val timing = Random(tetYear * 31)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fun circle(x: Float, y: Float, r: Float, color: Int) {
            fill.color = color
            cv.drawCircle(x, y, r, fill)
        }

        val colors = if (mai) MAI else DAO
        for ((i, f) in FLOWERS.withIndex()) {
            val col = colors[i]
            // Cánh mở khi số ngày còn lại <= ngày nở của nó (1..60)
            val open = BooleanArray(5) {
                val bloomAt = 1 + timing.nextInt(TetCountdown.BLOOM_DAYS)
                tetDay != null || (daysLeft != null && daysLeft <= bloomAt)
            }
            val cx = f[15]
            val cy = f[16]
            if (tetDay != null && FALL_ORDER.indexOf(i) < tetDay - 1) {
                circle(cx, cy, 6f, col[5]) // đã rụng: còn đài hoa
                continue
            }
            val count = open.count { it }
            // Chưa nở đủ: nụ nằm giữa, to nhất khi chưa bung cánh nào
            if (count < 5) circle(cx, cy, if (count == 0) 15f else 12f, if (mai) 0xFFEDBB47.toInt() else 0xFFF4799A.toInt())
            // cánh 2 lớp: viền đậm, lòng sáng lệch về phía nhụy
            for (k in 0..4) if (open[k]) {
                val px = f[k * 3]
                val py = f[k * 3 + 1]
                val r = f[k * 3 + 2]
                circle(px, py, r, if (mai) 0xFFF2A900.toInt() else 0xFFE8558A.toInt())
                circle(px + (cx - px) * .2f, py + (cy - py) * .2f, r * .72f, col[k])
            }
            if (count >= 3) {
                circle(f[15], f[16], f[17], col[5])
                circle(f[18], f[19], f[20], col[6])
                for (k in 0..4) circle(cx + (f[k * 3] - cx) * .72f, cy + (f[k * 3 + 1] - cy) * .72f, 2.6f, col[6])
            }
        }
        return bmp
    }
}
