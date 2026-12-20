package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Ba kiểu widget 2x1 (nền kính của thẻ ngoài, KHÔNG có chip bên trong):
//   - Đồng hồ 2x1  : chỉ có giờ (TextClock tự chạy, 24h HH:mm).
//   - Địa điểm 2x1 : dòng nhỏ "Bạn đang ở", dòng to bên dưới là địa điểm (màu chủ đề).
//   - Ngày tháng 2x1: dòng trên ngày dương, dòng dưới ngày âm (màu chủ đề).
// Toàn bộ chữ trong 3 widget này đều dùng MÀU CHỦ ĐỀ của widget (AppPrefs.getWidgetAccentColor: màu riêng nếu đang bật, không thì màu chủ đề app).
// Nền / Trong suốt: chỉ đổi nền thẻ ngoài. Công tắc "Chữ tối" không còn tác dụng với 3 kiểu này vì chữ luôn theo màu chủ đề.
// =====================================================================================
object Clock2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_clock2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.CLOCK_2X1, R.drawable.bg_w_glass_soft)
        views.setTextColor(R.id.w_clock, AppPrefs.getWidgetAccentColor(context))
    }
}

object Location2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_location2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.LOCATION_2X1, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)
        views.setTextViewText(R.id.w_l2_label, "Bạn đang ở")
        views.setTextColor(R.id.w_l2_label, accent)
        views.setTextViewText(R.id.w_l2_place, d.location.trim().ifEmpty { "Chưa có vị trí" })
        views.setTextColor(R.id.w_l2_place, accent)
    }
}

object Date2x1Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_date2x1

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.DATE_2X1, R.drawable.bg_w_glass_soft)
        val accent = AppPrefs.getWidgetAccentColor(context)
        // "Chủ Nhật" viết tắt thành "CN" (chỉ ở widget này; các thứ khác giữ nguyên "Thứ 2 ... Thứ 7")
        views.setTextViewText(R.id.w_d2_solar, d.solarShort.replace("Chủ Nhật", "CN"))
        views.setTextColor(R.id.w_d2_solar, accent)
        views.setTextViewText(R.id.w_d2_lunar, d.lunarShort)
        views.setTextColor(R.id.w_d2_lunar, accent)
    }
}
