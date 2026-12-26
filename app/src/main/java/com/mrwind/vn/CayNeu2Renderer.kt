package com.mrwind.vn

import android.content.Context
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Cây nêu 2" (4x3): cùng nội dung "Cây nêu" nhưng nền kính (Nền / Trong suốt + thanh độ trong).
// Chữ theo màu chủ đề, riêng chip đếm ngược giữ nền đỏ và màu chữ cố định.
// =====================================================================================
object CayNeu2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_cay_neu2

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.CAY_NEU2, R.drawable.bg_w_glass_soft)
        CayNeuRenderer.bindScene(context, views, d, glass = true)
    }
}
