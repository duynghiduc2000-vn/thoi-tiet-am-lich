package com.mrwind.vn

import androidx.annotation.LayoutRes

/**
 * Chọn layout theo mức độ trong của nền. Mức 2 (mặc định) dùng layout gốc; các mức khác dùng bí danh cùng nội dung (res/values/layout_aliases.xml).
 * Lý do: trên Android 17 launcher không vẽ lại widget đã ghim nếu chỉ đổi id drawable nền; đổi id layout thì chắc chắn dựng lại.
 * Layout không có trong bảng giữ nguyên.
 */
object GlassLayouts {
    @LayoutRes
    fun pick(@LayoutRes base: Int, level: Int): Int {
        val l = level.coerceIn(WidgetGlass.LEVEL_MIN, WidgetGlass.LEVEL_MAX)
        if (l == WidgetGlass.LEVEL_DEFAULT) return base
        val set = TABLE[base] ?: return base
        return set[if (l > WidgetGlass.LEVEL_DEFAULT) l - 1 else l]
    }

    // Mỗi mảng: [g0, g1, g3, g4]
    private val TABLE: Map<Int, IntArray> by lazy {
        mapOf(
            R.layout.widget_arch to intArrayOf(R.layout.widget_arch_g0, R.layout.widget_arch_g1, R.layout.widget_arch_g3, R.layout.widget_arch_g4),
            R.layout.widget_cal4x1 to intArrayOf(R.layout.widget_cal4x1_g0, R.layout.widget_cal4x1_g1, R.layout.widget_cal4x1_g3, R.layout.widget_cal4x1_g4),
            R.layout.widget_cal4x1_tt to intArrayOf(R.layout.widget_cal4x1_tt_g0, R.layout.widget_cal4x1_tt_g1, R.layout.widget_cal4x1_tt_g3, R.layout.widget_cal4x1_tt_g4),
            R.layout.widget_chimlac to intArrayOf(R.layout.widget_chimlac_g0, R.layout.widget_chimlac_g1, R.layout.widget_chimlac_g3, R.layout.widget_chimlac_g4),
            R.layout.widget_rongviet to intArrayOf(R.layout.widget_rongviet_g0, R.layout.widget_rongviet_g1, R.layout.widget_rongviet_g3, R.layout.widget_rongviet_g4),
            R.layout.widget_event2 to intArrayOf(R.layout.widget_event2_g0, R.layout.widget_event2_g1, R.layout.widget_event2_g3, R.layout.widget_event2_g4),
            R.layout.widget_hpbd to intArrayOf(R.layout.widget_hpbd_g0, R.layout.widget_hpbd_g1, R.layout.widget_hpbd_g3, R.layout.widget_hpbd_g4),
            R.layout.widget_monthcal2 to intArrayOf(R.layout.widget_monthcal2_g0, R.layout.widget_monthcal2_g1, R.layout.widget_monthcal2_g3, R.layout.widget_monthcal2_g4),
            R.layout.widget_mrwind to intArrayOf(R.layout.widget_mrwind_g0, R.layout.widget_mrwind_g1, R.layout.widget_mrwind_g3, R.layout.widget_mrwind_g4),
            R.layout.widget_pine to intArrayOf(R.layout.widget_pine_g0, R.layout.widget_pine_g1, R.layout.widget_pine_g3, R.layout.widget_pine_g4),
            R.layout.widget_qrcode to intArrayOf(R.layout.widget_qrcode_g0, R.layout.widget_qrcode_g1, R.layout.widget_qrcode_g3, R.layout.widget_qrcode_g4),
            R.layout.widget_qrcode_2x2 to intArrayOf(R.layout.widget_qrcode_2x2_g0, R.layout.widget_qrcode_2x2_g1, R.layout.widget_qrcode_2x2_g3, R.layout.widget_qrcode_2x2_g4),
            R.layout.widget_quote4x1 to intArrayOf(R.layout.widget_quote4x1_g0, R.layout.widget_quote4x1_g1, R.layout.widget_quote4x1_g3, R.layout.widget_quote4x1_g4),
            R.layout.widget_clock2x1 to intArrayOf(R.layout.widget_clock2x1_g0, R.layout.widget_clock2x1_g1, R.layout.widget_clock2x1_g3, R.layout.widget_clock2x1_g4),
            R.layout.widget_location2x1 to intArrayOf(R.layout.widget_location2x1_g0, R.layout.widget_location2x1_g1, R.layout.widget_location2x1_g3, R.layout.widget_location2x1_g4),
            R.layout.widget_date2x1 to intArrayOf(R.layout.widget_date2x1_g0, R.layout.widget_date2x1_g1, R.layout.widget_date2x1_g3, R.layout.widget_date2x1_g4),
            R.layout.widget_snowman to intArrayOf(R.layout.widget_snowman_g0, R.layout.widget_snowman_g1, R.layout.widget_snowman_g3, R.layout.widget_snowman_g4),
            R.layout.widget_lunar_hero to intArrayOf(R.layout.widget_lunar_hero_g0, R.layout.widget_lunar_hero_g1, R.layout.widget_lunar_hero_g3, R.layout.widget_lunar_hero_g4),
            R.layout.widget_clock_hero to intArrayOf(R.layout.widget_clock_hero_g0, R.layout.widget_clock_hero_g1, R.layout.widget_clock_hero_g3, R.layout.widget_clock_hero_g4),
            R.layout.widget_clock2 to intArrayOf(R.layout.widget_clock2_g0, R.layout.widget_clock2_g1, R.layout.widget_clock2_g3, R.layout.widget_clock2_g4),
            R.layout.widget_calendar2 to intArrayOf(R.layout.widget_calendar2_g0, R.layout.widget_calendar2_g1, R.layout.widget_calendar2_g3, R.layout.widget_calendar2_g4),
            R.layout.widget_calendar2_medium to intArrayOf(R.layout.widget_calendar2_medium_g0, R.layout.widget_calendar2_medium_g1, R.layout.widget_calendar2_medium_g3, R.layout.widget_calendar2_medium_g4),
            R.layout.widget_calendar2_small to intArrayOf(R.layout.widget_calendar2_small_g0, R.layout.widget_calendar2_small_g1, R.layout.widget_calendar2_small_g3, R.layout.widget_calendar2_small_g4),
            R.layout.widget_calendar2_3x2 to intArrayOf(R.layout.widget_calendar2_3x2_g0, R.layout.widget_calendar2_3x2_g1, R.layout.widget_calendar2_3x2_g3, R.layout.widget_calendar2_3x2_g4),
            R.layout.widget_minimal to intArrayOf(R.layout.widget_minimal_g0, R.layout.widget_minimal_g1, R.layout.widget_minimal_g3, R.layout.widget_minimal_g4),
            R.layout.widget_minimal2 to intArrayOf(R.layout.widget_minimal2_g0, R.layout.widget_minimal2_g1, R.layout.widget_minimal2_g3, R.layout.widget_minimal2_g4),
            R.layout.widget_classic to intArrayOf(R.layout.widget_classic_g0, R.layout.widget_classic_g1, R.layout.widget_classic_g3, R.layout.widget_classic_g4),
            R.layout.widget_lunar_bg to intArrayOf(R.layout.widget_lunar_bg_g0, R.layout.widget_lunar_bg_g1, R.layout.widget_lunar_bg_g3, R.layout.widget_lunar_bg_g4),
            R.layout.widget_bento to intArrayOf(R.layout.widget_bento_g0, R.layout.widget_bento_g1, R.layout.widget_bento_g3, R.layout.widget_bento_g4),
            R.layout.widget_aurora to intArrayOf(R.layout.widget_aurora_g0, R.layout.widget_aurora_g1, R.layout.widget_aurora_g3, R.layout.widget_aurora_g4),
            R.layout.widget_monthcal to intArrayOf(R.layout.widget_monthcal_g0, R.layout.widget_monthcal_g1, R.layout.widget_monthcal_g3, R.layout.widget_monthcal_g4),
            R.layout.widget_window to intArrayOf(R.layout.widget_window_g0, R.layout.widget_window_g1, R.layout.widget_window_g3, R.layout.widget_window_g4),
            R.layout.widget_vietnam2 to intArrayOf(R.layout.widget_vietnam2_g0, R.layout.widget_vietnam2_g1, R.layout.widget_vietnam2_g3, R.layout.widget_vietnam2_g4),
            R.layout.widget_vietnam3 to intArrayOf(R.layout.widget_vietnam3_g0, R.layout.widget_vietnam3_g1, R.layout.widget_vietnam3_g3, R.layout.widget_vietnam3_g4),
            R.layout.widget_vietnam4 to intArrayOf(R.layout.widget_vietnam4_g0, R.layout.widget_vietnam4_g1, R.layout.widget_vietnam4_g3, R.layout.widget_vietnam4_g4),
            R.layout.widget_vietnam4_medium to intArrayOf(R.layout.widget_vietnam4_medium_g0, R.layout.widget_vietnam4_medium_g1, R.layout.widget_vietnam4_medium_g3, R.layout.widget_vietnam4_medium_g4),
            R.layout.widget_vietnam4_map to intArrayOf(R.layout.widget_vietnam4_map_g0, R.layout.widget_vietnam4_map_g1, R.layout.widget_vietnam4_map_g3, R.layout.widget_vietnam4_map_g4),
            R.layout.widget_vietnam4_compact to intArrayOf(R.layout.widget_vietnam4_compact_g0, R.layout.widget_vietnam4_compact_g1, R.layout.widget_vietnam4_compact_g3, R.layout.widget_vietnam4_compact_g4),
            R.layout.widget_clock2x2 to intArrayOf(R.layout.widget_clock2x2_g0, R.layout.widget_clock2x2_g1, R.layout.widget_clock2x2_g3, R.layout.widget_clock2x2_g4),
            R.layout.widget_clock1x2 to intArrayOf(R.layout.widget_clock1x2_g0, R.layout.widget_clock1x2_g1, R.layout.widget_clock1x2_g3, R.layout.widget_clock1x2_g4),
            R.layout.widget_weather1x2 to intArrayOf(R.layout.widget_weather1x2_g0, R.layout.widget_weather1x2_g1, R.layout.widget_weather1x2_g3, R.layout.widget_weather1x2_g4),
            R.layout.widget_sun1x2 to intArrayOf(R.layout.widget_sun1x2_g0, R.layout.widget_sun1x2_g1, R.layout.widget_sun1x2_g3, R.layout.widget_sun1x2_g4),
            R.layout.widget_weather to intArrayOf(R.layout.widget_weather_g0, R.layout.widget_weather_g1, R.layout.widget_weather_g3, R.layout.widget_weather_g4),
            R.layout.widget_event to intArrayOf(R.layout.widget_event_g0, R.layout.widget_event_g1, R.layout.widget_event_g3, R.layout.widget_event_g4),
            R.layout.widget_xmas to intArrayOf(R.layout.widget_xmas_g0, R.layout.widget_xmas_g1, R.layout.widget_xmas_g3, R.layout.widget_xmas_g4),
            R.layout.widget_tet2 to intArrayOf(R.layout.widget_tet2_g0, R.layout.widget_tet2_g1, R.layout.widget_tet2_g3, R.layout.widget_tet2_g4),
            R.layout.widget_cay_neu2 to intArrayOf(R.layout.widget_cay_neu2_g0, R.layout.widget_cay_neu2_g1, R.layout.widget_cay_neu2_g3, R.layout.widget_cay_neu2_g4),
            R.layout.widget_xmas2 to intArrayOf(R.layout.widget_xmas2_g0, R.layout.widget_xmas2_g1, R.layout.widget_xmas2_g3, R.layout.widget_xmas2_g4),
            R.layout.widget_trongdong to intArrayOf(R.layout.widget_trongdong_g0, R.layout.widget_trongdong_g1, R.layout.widget_trongdong_g3, R.layout.widget_trongdong_g4),
            R.layout.widget_trongdong_compact to intArrayOf(R.layout.widget_trongdong_compact_g0, R.layout.widget_trongdong_compact_g1, R.layout.widget_trongdong_compact_g3, R.layout.widget_trongdong_compact_g4),
            R.layout.widget_trongdong_map to intArrayOf(R.layout.widget_trongdong_map_g0, R.layout.widget_trongdong_map_g1, R.layout.widget_trongdong_map_g3, R.layout.widget_trongdong_map_g4),
            R.layout.widget_trongdong2 to intArrayOf(R.layout.widget_trongdong2_g0, R.layout.widget_trongdong2_g1, R.layout.widget_trongdong2_g3, R.layout.widget_trongdong2_g4),
            R.layout.widget_sonmai to intArrayOf(R.layout.widget_sonmai_g0, R.layout.widget_sonmai_g1, R.layout.widget_sonmai_g3, R.layout.widget_sonmai_g4),
            R.layout.widget_htc_flip to intArrayOf(R.layout.widget_htc_flip_g0, R.layout.widget_htc_flip_g1, R.layout.widget_htc_flip_g3, R.layout.widget_htc_flip_g4)
        )
    }
}
