package com.mrwind.vn

import android.app.AlarmManager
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
    MONTH_CAL("Lịch tháng", "Lưới lịch tháng, giờ, âm lịch, thời tiết, câu châm ngôn", MonthCalendarWidget::class.java, false, 250),
    WINDOW("Cửa sổ", "Ô cửa sổ vòm nhìn ra trời theo giờ và thời tiết", WindowWidget::class.java, false, 176),
    VIETNAM("Việt Nam", "Bản đồ Việt Nam định vị theo địa điểm, giờ, âm lịch, thời tiết", VietnamWidget::class.java, false, 250),
    VIETNAM2("Việt Nam 2", "Hải đồ đêm: bản đồ cát chuyển san hô, sóng đồng mức, chấm GPS, giờ serif đậm", Vietnam2Widget::class.java, false, 250),
    WEATHER("Thời tiết", "Nhiệt độ lớn, 7 ngày, ngày dông icon vàng", WeatherForecastWidget::class.java, false, 262),
    GRADIENT("Gradient", "Nền gradient phối từ màu chủ đề, giờ lớn nét mảnh", GradientWidget::class.java, false, 250),
    PAINTING("Tranh", "Tranh núi non đổi theo giờ và thời tiết, chữ tự đổi màu", PaintingWidget::class.java, false, 250),
    NEON("Neon", "Thành phố neon về đêm, giờ phát sáng, trời đổi theo giờ và thời tiết", NeonWidget::class.java, false, 176),
    EVENT("Sự kiện", "Giờ serif, ngày âm, thời tiết và 3 sự kiện gần nhất còn bao nhiêu ngày", EventWidget::class.java, false, 230),
    XMAS("Giáng sinh", "Đồng hồ kim 12 bóng đèn, ngày âm, thời tiết, đếm ngày Giáng sinh", XmasWidget::class.java, false, 250),
    XMAS2("Giáng sinh 2", "Đêm đèn lấp lánh: dây đèn nhấp nháy, giờ lớn, ngày âm, thời tiết", Xmas2Widget::class.java, false, 172),
    PINE("Rừng thông", "Nền xanh thông, cây thông sao vàng và đèn, hạt tuyết, câu châm ngôn ngắn", PineWidget::class.java, false, 250),
    SNOWMAN("Người tuyết", "Người tuyết và chồng quà, tuyết rơi, vầng đèn tỏa, kính nhấn màu chủ đề", SnowmanWidget::class.java, false, 176);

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
            WINDOW -> WindowRenderer
            VIETNAM -> VietnamRenderer
            VIETNAM2 -> Vietnam2Renderer
            WEATHER -> WeatherRenderer
            GRADIENT -> GradientRenderer
            PAINTING -> PaintingRenderer
            NEON -> NeonRenderer
            EVENT -> EventRenderer
            XMAS -> XmasRenderer
            XMAS2 -> Xmas2Renderer
            PINE -> PineRenderer
            SNOWMAN -> SnowmanRenderer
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
class VietnamWidget : StyleWidgetProvider(WidgetStyle.VIETNAM)
class Vietnam2Widget : StyleWidgetProvider(WidgetStyle.VIETNAM2)
class WeatherForecastWidget : StyleWidgetProvider(WidgetStyle.WEATHER)
class GradientWidget : StyleWidgetProvider(WidgetStyle.GRADIENT)
class EventWidget : StyleWidgetProvider(WidgetStyle.EVENT)
class XmasWidget : StyleWidgetProvider(WidgetStyle.XMAS)
class Xmas2Widget : StyleWidgetProvider(WidgetStyle.XMAS2)
class PineWidget : StyleWidgetProvider(WidgetStyle.PINE)
class SnowmanWidget : StyleWidgetProvider(WidgetStyle.SNOWMAN)

/**
 * Widget kiểu "Cửa sổ": ngoài việc cập nhật như các kiểu khác, còn tự làm mới cảnh ngoài cửa sổ mỗi ~10 phút
 * (cảnh đổi theo giờ nên cần vẽ lại thường hơn mức 30 phút của updatePeriodMillis).
 * Dùng báo thức KHÔNG chính xác (không cần thêm quyền, không tốn pin); hết widget thì tự hủy báo thức.
 */
class WindowWidget : StyleWidgetProvider(WidgetStyle.WINDOW) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_WINDOW_TICK"
        private const val TICK_MS = 10 * 60 * 1000L

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, WindowWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7101, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.set(AlarmManager.RTC, System.currentTimeMillis() + TICK_MS, tickIntent(context))
            } catch (_: Exception) {
            }
        }

        private fun cancelTick(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                am.cancel(tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelTick(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        scheduleNext(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WindowWidget::class.java))
            if (ids.isEmpty()) {
                cancelTick(context)
            } else {
                onUpdate(context, manager, ids) // vẽ lại + hẹn lần kế tiếp
            }
        } else {
            super.onReceive(context, intent)
        }
    }
}
