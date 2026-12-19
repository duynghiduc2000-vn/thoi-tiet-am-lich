package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Ba kiểu widget 2x1 (nền kính của thẻ ngoài, KHÔNG có chip bên trong):
//   - Đồng hồ 2x1  : chỉ có giờ (TextClock tự chạy, 24h HH:mm).
//   - Địa điểm 2x1 : dòng nhỏ "Bạn đang ở", dòng to bên dưới là địa điểm (màu chủ đề).
//   - Ngày tháng 2x1: dòng trên ngày dương, dòng dưới ngày âm (màu chủ đề).
// Nền / Trong suốt: đổi nền thẻ ngoài; Trong suốt + "Chữ tối" thì chữ chính đổi sang tối (màu chủ đề giữ nguyên).
// =====================================================================================
private const val S2_LIGHT_PRIMARY = 0xFFFBF3EE.toInt()
private const val S2_LIGHT_SECONDARY = 0xFFE8DDD9.toInt()
private const val S2_DARK_PRIMARY = 0xFF1C1B1F.toInt()
private const val S2_DARK_SECONDARY = 0xFF2E2D33.toInt()

private fun isDarkText2x1(context: Context, style: WidgetStyle): Boolean =
    WidgetBgPrefs.isToneTouched(context, style) &&
        WidgetBgPrefs.isTransparent(context, style) &&
        WidgetBgPrefs.isDarkText(context, style)

object Clock2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.CLOCK_2X1, R.drawable.bg_w_glass_soft)
        val dark = isDarkText2x1(context, WidgetStyle.CLOCK_2X1)
        views.setTextColor(R.id.w_clock, if (dark) S2_DARK_PRIMARY else S2_LIGHT_PRIMARY)
    }
}

object Location2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_location2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.LOCATION_2X1, R.drawable.bg_w_glass_soft)
        val dark = isDarkText2x1(context, WidgetStyle.LOCATION_2X1)
        views.setTextViewText(R.id.w_l2_label, "Bạn đang ở")
        views.setTextColor(R.id.w_l2_label, if (dark) S2_DARK_SECONDARY else S2_LIGHT_SECONDARY)
        views.setTextViewText(R.id.w_l2_place, d.location.trim().ifEmpty { "Chưa có vị trí" })
        views.setTextColor(R.id.w_l2_place, AppPrefs.getWidgetAccentColor(context))
    }
}

object Date2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_date2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.DATE_2X1, R.drawable.bg_w_glass_soft)
        val dark = isDarkText2x1(context, WidgetStyle.DATE_2X1)
        views.setTextViewText(R.id.w_d2_solar, d.solarShort)
        views.setTextColor(R.id.w_d2_solar, if (dark) S2_DARK_PRIMARY else S2_LIGHT_PRIMARY)
        views.setTextViewText(R.id.w_d2_lunar, d.lunarShort)
        views.setTextColor(R.id.w_d2_lunar, AppPrefs.getWidgetAccentColor(context))
    }
}
