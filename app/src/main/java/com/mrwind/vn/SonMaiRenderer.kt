package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuffXfermode
import android.graphics.PorterDuff
import android.graphics.LinearGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews

// Kiểu "Sơn mài" (4x3): luôn có nền kính + tranh sơn mài, chữ bên trái, bản đồ bên phải.
// Thanh "Độ trong" đổi cả nền kính lẫn độ đậm của tranh.
object SonMaiRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_sonmai

    /** Độ đậm của tranh theo 5 mức độ trong (0 = rất trong ... 4 = rất đục). */
    private val ART_ALPHA = intArrayOf(60, 90, 125, 170, 220)

    private fun mix(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
    )

    /** Cắt tranh về khung 6:5 và bo góc sẵn trong Bitmap (chạy được trên mọi launcher). */
    private fun art(context: Context, topAlpha: Int): Bitmap? {
        val src = BitmapFactory.decodeResource(context.resources, R.drawable.sonmai_bg) ?: return null
        val outW = 720
        val outH = 600
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = outW.toFloat() / src.width
        shader.setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate(0f, (outH - src.height * scale) / 2f)
        })
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
        Canvas(out).drawRoundRect(RectF(0f, 0f, outW.toFloat(), outH.toFloat()), 60f, 60f, paint)
        src.recycle()
        // Phần trên đậm nhẹ, phần dưới (sen, sóng) đậm dần
        val fade = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            this.shader = LinearGradient(
                0f, outH * 0.48f, 0f, outH * 0.70f,
                Color.argb(topAlpha, 0, 0, 0), Color.BLACK, Shader.TileMode.CLAMP
            )
        }
        Canvas(out).drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), fade)
        return out
    }

    private fun provinceOf(locationName: String): String {
        val parts = locationName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val trimmed = if (parts.size >= 3 && parts.last().lowercase().replace(" ", "") in setOf("việtnam", "vietnam")) {
            parts.dropLast(1)
        } else parts
        return VietnamMap.normalizeHcm(trimmed.getOrNull(1).orEmpty())
    }

    private fun Any?.asDouble(): Double? = when (this) {
        is Number -> this.toDouble()
        is String -> this.trim().toDoubleOrNull()
        else -> null
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val style = WidgetStyle.SON_MAI
        applyWidgetBackground(context, views, style, R.drawable.bg_w_vietnam2_card)

        val accent = AppPrefs.getWidgetAccentColor(context)
        // Mọi chữ theo màu chủ đề, pha sáng cho dễ đọc trên tranh
        val dark = false
        val color = mix(accent, Color.WHITE, 0.3f)

        val baseAlpha = ART_ALPHA[WidgetBgPrefs.getGlassLevel(context, style).coerceIn(0, 4)]
        val bottomAlpha = (baseAlpha * 4 / 3).coerceAtMost(255)
        // Phần trên (núi) đậm thêm ít hơn phần dưới (sen)
        val topAlpha = (baseAlpha * 23 / 20).coerceAtMost(bottomAlpha)
        val bg = art(context, topAlpha * 255 / bottomAlpha)
        if (bg != null) {
            views.setImageViewBitmap(R.id.w_sm_bg, bg)
            views.setInt(R.id.w_sm_bg, "setImageAlpha", bottomAlpha)
        }

        val weather = try { AppPrefs.getWeather(context) } catch (_: Exception) { null }
        val lat = weather?.latitude.asDouble()
        val lon = weather?.longitude.asDouble()
        val onMap = VietnamMap.isOnMap(lat, lon)
        val map = VietnamMap.render(
            context, accent, if (onMap) lat else null, if (onMap) lon else null, d.location, dark, 1.4f, color
        )
        views.setImageViewBitmap(R.id.w_sm_map, map)
        attachMapClick(context, views, R.id.w_sm_map, lat, lon, 7016)

        fun text(id: Int, value: String) {
            views.setTextViewText(id, value)
            views.setTextColor(id, color)
        }
        text(R.id.w_loc, VietnamMap.shortenPlace(d.location).uppercase())
        text(R.id.w_vn_province, provinceOf(weather?.locationName.orEmpty()))
        views.setTextColor(R.id.w_clock, color)
        val wd = d.solarShort.substringBefore(",").replace("Chủ Nhật", "CN").replace("Thứ ", "T.")
        text(R.id.w_sm_date, "$wd, ${d.dayOfMonth} tháng ${d.monthNum}")
        text(R.id.w_lunar_line, "Âm lịch: ${d.lunarDay} tháng ${d.lunarMonth}")
        text(R.id.w_sm_canchi, d.lunarYear)
        text(R.id.w_sm_quote, DailyAphorism.randomTiny(context))
        text(R.id.w_temp, d.temp)
        text(R.id.w_desc, d.desc)
        text(R.id.w_sm_hilo, "${d.maxTemp.ifBlank { "--" }} / ${d.minTemp.ifBlank { "--" }}")
        views.setInt(R.id.w_sm_div, "setBackgroundColor", (color and 0x00FFFFFF) or (0x55 shl 24))

        // Icon thời tiết hệ thống (emoji), giống các widget khác
        views.setTextViewText(R.id.w_emoji, d.emoji)
    }
}

class SonMaiWidget : StyleWidgetProvider(WidgetStyle.SON_MAI)
