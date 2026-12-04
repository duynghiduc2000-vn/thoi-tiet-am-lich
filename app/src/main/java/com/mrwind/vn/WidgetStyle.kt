package com.mrwind.vn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * DANH MỤC KIỂU WIDGET — nơi DUY NHẤT cần sửa khi thêm kiểu mới.
 *
 * Thêm kiểu mới = 1 dòng ở đây + 1 renderer + 1 layout + 1 xml info + 1 <receiver> trong Manifest.
 *
 * GLASS là widget cũ (WeatherLunarWidget): có tùy chỉnh trong app, tự vẽ bằng code cũ.
 * Các kiểu còn lại là "kiểu cố định": chỉ chọn và ghim, không có tùy chỉnh.
 */
enum class WidgetStyle(
    val title: String,
    val subtitle: String,
    val providerClass: Class<out AppWidgetProvider>,
    val customizable: Boolean,
    /** Chiều cao khung xem trước trong app (dp). Chiều rộng luôn là full chiều ngang khung. */
    val previewHeightDp: Int
) {
    GLASS("Mr.Wind", "Tùy chỉnh chữ, nền, hiệu ứng", WeatherLunarWidget::class.java, true, 150),
    LUNAR_HERO("Âm lịch", "Ngày âm lớn làm tâm điểm", LunarHeroWidget::class.java, false, 172),
    CLOCK("Đồng hồ", "Đồng hồ dọc làm tâm điểm", ClockHeroWidget::class.java, false, 172),
    CLOCK2("Đồng hồ 2", "Giờ lớn, thẻ thời tiết kính, 7 ngày", Clock2Widget::class.java, false, 250),
    CALENDAR("Lịch tờ", "Tờ lịch ngày lớn, giờ và thời tiết", CalendarPageWidget::class.java, false, 172),
    CALENDAR2("Lịch tờ 2", "Tờ lịch kính nổi khối, câu châm ngôn, 7 ngày", CalendarPage2Widget::class.java, false, 250),
    MINIMAL("Tối giản", "Chỉ giờ, ngày và thời tiết", MinimalWidget::class.java, false, 176),
    MINIMAL2("Tối giản 2", "Giờ cỡ rất lớn, nhiệt độ ở góc phải", Minimal2Widget::class.java, false, 176),
    CLASSIC("Cổ điển", "Hai thẻ giờ phút kiểu đồng hồ lật", ClassicWidget::class.java, false, 176),
    AURORA("Aurora", "Kính mờ Aurora, giờ serif và 7 ngày", AuroraWidget::class.java, false, 250),
    LUNAR_BG("Nền âm", "Số ngày âm cỡ lớn mờ phía sau, thông tin xếp chồng", LunarBgWidget::class.java, false, 172),
    BENTO("Bento", "Ô ghép: ngày dương, giờ, ngày âm, thời tiết", BentoWidget::class.java, false, 250),
    MONTH_CAL("Lịch tháng", "Lưới lịch tháng, giờ, âm lịch, thời tiết, câu châm ngôn", MonthCalendarWidget::class.java, false, 250);

    /** Bộ vẽ của kiểu cố định. GLASS = null vì đã có code riêng trong WeatherLunarWidget. */
    val renderer: StyleRenderer?
        get() = when (this) {
            GLASS -> null
            LUNAR_HERO -> LunarHeroRenderer
            CLOCK -> ClockHeroRenderer
            CLOCK2 -> Clock2Renderer
            CALENDAR -> CalendarPageRenderer
            CALENDAR2 -> CalendarPage2Renderer
            MINIMAL -> MinimalRenderer
            MINIMAL2 -> Minimal2Renderer
            CLASSIC -> ClassicRenderer
            AURORA -> AuroraRenderer
            LUNAR_BG -> LunarBgRenderer
            BENTO -> BentoRenderer
            MONTH_CAL -> MonthCalendarRenderer
        }
}

object WidgetStyles {

    fun fromName(name: String?): WidgetStyle =
        WidgetStyle.values().firstOrNull { it.name == name } ?: WidgetStyle.GLASS

    /** Ghim đúng kiểu được chọn ra màn hình chính. Trả về false nếu launcher không hỗ trợ. */
    fun requestPin(context: Context, style: WidgetStyle): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false

        val component = ComponentName(context, style.providerClass)
        val callbackIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val successCallback = PendingIntent.getActivity(
            context,
            3030 + style.ordinal,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return manager.requestPinAppWidget(component, null, successCallback)
    }

    /**
     * Cập nhật mọi widget kiểu cố định đang có trên màn hình.
     * Được gọi từ WeatherLunarWidget.updateAllWidgets() nên các chỗ cũ
     * (WeatherService, MainActivity...) KHÔNG phải sửa gì.
     */
    fun updateAllFixedStyles(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for (style in WidgetStyle.values()) {
            val renderer = style.renderer ?: continue
            val ids = manager.getAppWidgetIds(ComponentName(context, style.providerClass))
            if (ids.isEmpty()) continue
            manager.updateAppWidget(ids, renderer.build(context))
        }
    }
}

/**
 * Lớp cha mỏng cho mọi provider của kiểu cố định.
 * Mỗi kiểu chỉ cần: class LunarHeroWidget : StyleWidgetProvider(WidgetStyle.LUNAR_HERO)
 */
open class StyleWidgetProvider(private val style: WidgetStyle) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val renderer = style.renderer ?: return
        manager.updateAppWidget(appWidgetIds, renderer.build(context))
    }
}

class LunarHeroWidget : StyleWidgetProvider(WidgetStyle.LUNAR_HERO)
class ClockHeroWidget : StyleWidgetProvider(WidgetStyle.CLOCK)
class Clock2Widget : StyleWidgetProvider(WidgetStyle.CLOCK2)
class CalendarPageWidget : StyleWidgetProvider(WidgetStyle.CALENDAR)
class CalendarPage2Widget : StyleWidgetProvider(WidgetStyle.CALENDAR2)
class MinimalWidget : StyleWidgetProvider(WidgetStyle.MINIMAL)
class Minimal2Widget : StyleWidgetProvider(WidgetStyle.MINIMAL2)
class ClassicWidget : StyleWidgetProvider(WidgetStyle.CLASSIC)
class AuroraWidget : StyleWidgetProvider(WidgetStyle.AURORA)
class LunarBgWidget : StyleWidgetProvider(WidgetStyle.LUNAR_BG)
class BentoWidget : StyleWidgetProvider(WidgetStyle.BENTO)
class MonthCalendarWidget : StyleWidgetProvider(WidgetStyle.MONTH_CAL)
