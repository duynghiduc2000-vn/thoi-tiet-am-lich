package com.mrwind.vn

import androidx.annotation.DrawableRes

/**
 * Độ trong của nền kính widget (thanh kéo dưới hàng Nền / Trong suốt). 5 mức: 0 = trong nhất ... 4 = đục nhất (đục theo hướng tối để chữ và họa tiết vẫn rõ), 2 = mặc định (bản gốc).
 * Mỗi nền có sẵn 4 bản phụ <tên>_t0, _t1, _t3, _t4 trong res/drawable (sinh từ bản gốc bằng cách đổi alpha các lớp).
 * Dùng bảng tra tường minh (không dùng getIdentifier) để trình rút gọn tài nguyên không xóa nhầm các file này.
 * Thêm nền mới = thêm 4 bản phụ + thêm một dòng vào bảng bên dưới.
 */
object WidgetGlass {
    const val LEVEL_MIN = 0
    const val LEVEL_MAX = 4
    const val LEVEL_DEFAULT = 2

    @DrawableRes
    fun variant(@DrawableRes base: Int, level: Int): Int {
        val l = level.coerceIn(LEVEL_MIN, LEVEL_MAX)
        if (l == LEVEL_DEFAULT) return base
        val set = TABLE[base] ?: return base
        return set[if (l > LEVEL_DEFAULT) l - 1 else l]
    }

    /** Nhãn hiển thị theo mức. */
    fun label(level: Int): String = when (level.coerceIn(LEVEL_MIN, LEVEL_MAX)) {
        0 -> "Rất trong"
        1 -> "Trong"
        2 -> "Mặc định"
        3 -> "Đục"
        else -> "Rất đục"
    }

    // Mỗi mảng: [t0, t1, t3, t4]
    private val TABLE: Map<Int, IntArray> by lazy {
        mapOf(
            R.drawable.bg_w_glass_soft to intArrayOf(R.drawable.bg_w_glass_soft_t0, R.drawable.bg_w_glass_soft_t1, R.drawable.bg_w_glass_soft_t3, R.drawable.bg_w_glass_soft_t4),
            R.drawable.bg_w_aurora_card to intArrayOf(R.drawable.bg_w_aurora_card_t0, R.drawable.bg_w_aurora_card_t1, R.drawable.bg_w_aurora_card_t3, R.drawable.bg_w_aurora_card_t4),
            R.drawable.bg_w_bento_card to intArrayOf(R.drawable.bg_w_bento_card_t0, R.drawable.bg_w_bento_card_t1, R.drawable.bg_w_bento_card_t3, R.drawable.bg_w_bento_card_t4),
            R.drawable.bg_w_calpage2_card to intArrayOf(R.drawable.bg_w_calpage2_card_t0, R.drawable.bg_w_calpage2_card_t1, R.drawable.bg_w_calpage2_card_t3, R.drawable.bg_w_calpage2_card_t4),
            R.drawable.bg_w_card_dark to intArrayOf(R.drawable.bg_w_card_dark_t0, R.drawable.bg_w_card_dark_t1, R.drawable.bg_w_card_dark_t3, R.drawable.bg_w_card_dark_t4),
            R.drawable.bg_w_classic_card to intArrayOf(R.drawable.bg_w_classic_card_t0, R.drawable.bg_w_classic_card_t1, R.drawable.bg_w_classic_card_t3, R.drawable.bg_w_classic_card_t4),
            R.drawable.bg_w_lunar_bg_card to intArrayOf(R.drawable.bg_w_lunar_bg_card_t0, R.drawable.bg_w_lunar_bg_card_t1, R.drawable.bg_w_lunar_bg_card_t3, R.drawable.bg_w_lunar_bg_card_t4),
            R.drawable.bg_w_minimal2_card to intArrayOf(R.drawable.bg_w_minimal2_card_t0, R.drawable.bg_w_minimal2_card_t1, R.drawable.bg_w_minimal2_card_t3, R.drawable.bg_w_minimal2_card_t4),
            R.drawable.bg_w_monthcal_card to intArrayOf(R.drawable.bg_w_monthcal_card_t0, R.drawable.bg_w_monthcal_card_t1, R.drawable.bg_w_monthcal_card_t3, R.drawable.bg_w_monthcal_card_t4),
            R.drawable.bg_w_pine_card to intArrayOf(R.drawable.bg_w_pine_card_t0, R.drawable.bg_w_pine_card_t1, R.drawable.bg_w_pine_card_t3, R.drawable.bg_w_pine_card_t4),
            R.drawable.bg_w_vietnam2_card to intArrayOf(R.drawable.bg_w_vietnam2_card_t0, R.drawable.bg_w_vietnam2_card_t1, R.drawable.bg_w_vietnam2_card_t3, R.drawable.bg_w_vietnam2_card_t4),
            R.drawable.bg_w_vietnam_card to intArrayOf(R.drawable.bg_w_vietnam_card_t0, R.drawable.bg_w_vietnam_card_t1, R.drawable.bg_w_vietnam_card_t3, R.drawable.bg_w_vietnam_card_t4),
            R.drawable.bg_w_window_card to intArrayOf(R.drawable.bg_w_window_card_t0, R.drawable.bg_w_window_card_t1, R.drawable.bg_w_window_card_t3, R.drawable.bg_w_window_card_t4),
            R.drawable.bg_w_xmas2_card to intArrayOf(R.drawable.bg_w_xmas2_card_t0, R.drawable.bg_w_xmas2_card_t1, R.drawable.bg_w_xmas2_card_t3, R.drawable.bg_w_xmas2_card_t4),
            R.drawable.bg_w_snowman_card to intArrayOf(R.drawable.bg_w_snowman_card_t0, R.drawable.bg_w_snowman_card_t1, R.drawable.bg_w_snowman_card_t3, R.drawable.bg_w_snowman_card_t4),
            R.drawable.bg_w_htc_card to intArrayOf(R.drawable.bg_w_htc_card_t0, R.drawable.bg_w_htc_card_t1, R.drawable.bg_w_htc_card_t3, R.drawable.bg_w_htc_card_t4)
        )
    }
}
