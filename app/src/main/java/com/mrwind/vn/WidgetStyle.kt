package com.mrwind.vn

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast

/**
 * DANH MỤC KIỂU WIDGET — nơi DUY NHẤT cần sửa khi thêm kiểu mới.
 *
 * Thêm kiểu mới = 1 dòng ở đây + 1 renderer + 1 layout + 1 xml info + 1 <receiver> trong Manifest.
 *
 * Mọi kiểu đều là "kiểu cố định": chỉ chọn và ghim (widget Mr.Wind có tùy chỉnh riêng đã được xóa).
 */
enum class WidgetStyle(
    val title: String,
    val subtitle: String,
    val providerClass: Class<out AppWidgetProvider>,
    /** Chiều cao khung xem trước trong app (dp). Chiều rộng luôn là full chiều ngang khung. */
    val previewHeightDp: Int
) {
    VIETNAM4("Việt Nam", "Kính 4x4: bản đồ Việt Nam định vị, giờ bold, chip âm lịch kính, thời tiết, dự báo 7 ngày từ hôm nay (% mưa), câu châm ngôn", Vietnam4Widget::class.java, 330),
    VIETNAM2("Việt Nam 2", "Hải đồ đêm: bản đồ cát chuyển san hô, sóng đồng mức, chấm GPS, giờ serif đậm", Vietnam2Widget::class.java, 250),
    VIETNAM3("Việt Nam 3", "Bản đồ nhiệt độ cả nước: vùng màu loang theo nhiệt độ thật, ghim vị trí, chú giải 15°–35°", Vietnam3Widget::class.java, 250),
    TRONG_DONG("Trống đồng", "Mặt trống đồng nhạt theo màu chủ đề sau bản đồ, giờ serif đậm, âm lịch, câu châm ngôn nghiêng, nền kính", TrongDongWidget::class.java, 250),
    TRONG_DONG2("Trống Đồng 2", "Bản đồ có chip địa danh, mặt trống đồng làm đồng hồ kim, ngày lớn, chip âm lịch theo màu chủ đề, dự báo 3 ngày, nền kính", TrongDong2Widget::class.java, 250),
    SON_MAI("Sơn mài", "Tranh sơn mài vàng son, bản đồ Việt Nam, giờ bold, âm lịch, câu châm ngôn, thời tiết; toàn bộ chữ theo màu chủ đề", SonMaiWidget::class.java, 290),
    CHIM_LAC("Chim Lạc", "Kính 4x2: lời chào theo buổi, giờ serif, chim Lạc theo màu chủ đề, tục ngữ", ChimLacWidget::class.java, 176),
    RONG_VIET("Rồng", "Kính 4x2: lời chào theo buổi, giờ, rồng Việt sơn mài, tục ngữ", RongVietWidget::class.java, 176),
    LUNAR_HERO("Âm lịch", "Ngày âm lớn làm tâm điểm", LunarHeroWidget::class.java, 172),
    CLOCK("Đồng hồ", "Đồng hồ dọc làm tâm điểm", ClockHeroWidget::class.java, 172),
    CLOCK2("Đồng hồ 2", "Giờ lớn, thẻ thời tiết kính, 7 ngày", Clock2Widget::class.java, 250),
    CALENDAR2("Lịch xé", "Tờ lịch kính nổi khối, câu châm ngôn, 7 ngày. Kéo đổi cỡ: 4x3 / 4x2 / 2x2", CalendarPage2Widget::class.java, 250),
    MINIMAL("Tối giản", "Chỉ giờ, ngày và thời tiết", MinimalWidget::class.java, 176),
    MINIMAL2("Tối giản 2", "Giờ cỡ rất lớn, nhiệt độ ở góc phải", Minimal2Widget::class.java, 176),
    CLASSIC("Cổ điển", "Hai thẻ giờ phút kiểu đồng hồ lật", ClassicWidget::class.java, 176),
    HTC_FLIP("HTC lật", "Hai thẻ giờ phút nổi khối tự lật xuống đúng lúc đổi phút (như HTC cũ), chip dương + âm lịch, icon thời tiết lớn, chip nhiệt độ + vị trí", HtcFlipWidget::class.java, 250),
    AURORA("Aurora", "Kính mờ Aurora, giờ serif và 7 ngày", AuroraWidget::class.java, 250),
    LUNAR_BG("Nền âm", "Số ngày âm cỡ lớn mờ phía sau, thông tin xếp chồng", LunarBgWidget::class.java, 172),
    BENTO("Bento", "Ô ghép: ngày dương, giờ, ngày âm, thời tiết", BentoWidget::class.java, 250),
    MONTH_CAL("Lịch tháng", "Lưới lịch tháng, giờ, âm lịch, thời tiết, câu châm ngôn", MonthCalendarWidget::class.java, 250),
    MONTH_CAL2("Lịch tháng 2", "Lịch xé bên trái, lưới tháng dương + âm bên phải, nút đổi tháng, hôm nay khoanh màu chủ đề", MonthCalendar2Widget::class.java, 190),
    WINDOW("Cửa sổ", "Ô cửa sổ vòm nhìn ra trời theo giờ và thời tiết", WindowWidget::class.java, 176),
    ARCH("Ô vòm", "Ba ô cửa vòm Sáng · Trưa · Chiều, buổi hiện tại viền màu chủ đề, giờ serif đậm, âm lịch, thời tiết", ArchWidget::class.java, 230),
    WEATHER("Thời tiết", "Nhiệt độ lớn, 7 ngày, ngày dông icon vàng", WeatherForecastWidget::class.java, 262),
    PAINTING("Tranh", "Tranh núi non đổi theo giờ và thời tiết, chữ tự đổi màu", PaintingWidget::class.java, 250),
    NEON("Neon", "Thành phố neon về đêm, giờ phát sáng, trời đổi theo giờ và thời tiết", NeonWidget::class.java, 176),
    EVENT("Sự kiện", "Giờ serif, ngày âm, thời tiết và 3 sự kiện gần nhất còn bao nhiêu ngày", EventWidget::class.java, 230),
    EVENT2("Sự kiện 2", "Sự kiện 2 (2x2): 2 sự kiện trong 30 ngày tới, mỗi mục 2 dòng, chấm màu theo nhóm; nút Việc cần làm", Event2Widget::class.java, 164),
    XMAS("Giáng sinh", "Đồng hồ kim 12 bóng đèn, ngày âm, thời tiết, đếm ngày Giáng sinh", XmasWidget::class.java, 250),
    XMAS2("Giáng sinh 2", "Đêm đèn lấp lánh: dây đèn nhấp nháy, giờ lớn, ngày âm, thời tiết", Xmas2Widget::class.java, 172),
    TET("Tết", "Vườn đào ngày xuân: giờ bold, đèn lồng, bánh chưng, lì xì; miền Bắc hoa đào, miền Trung / Nam hoa mai; đếm ngược Tết", TetWidget::class.java, 272),
    TET2("Tết 2", "Cành đào / mai 30 nụ nở dần từ 60 ngày trước Tết, rụng dần trong tháng Giêng; giờ bold, chữ theo màu chủ đề", Tet2Widget::class.java, 182),
    CHO_HOA("Chợ hoa", "Phố hoa ngày Tết đổi theo giờ và thời tiết, chậu đào mai nở dần, rụng sau Tết; giờ bold, chip kính", ChoHoaWidget::class.java, 272),
    SUM_VAY("Sum vầy", "Cả nhà chuẩn bị Tết, cảnh đổi theo giờ, thời tiết, ngày; chậu đào / mai nở dần; giờ bold", SumVayWidget::class.java, 182),
    TRANG_TET("Trăng Tết", "Tranh cắt giấy: gia đình trong vầng trăng, cành đào / mai nở dần, đổi theo giờ, thời tiết, ngày; giờ bold", TrangTetWidget::class.java, 182),
    CAY_NEU("Cây nêu", "Cây nêu ngày Tết: dựng 23 tháng Chạp, hạ mùng 7; đào / mai nở dần; nền đổi theo giờ, thời tiết; đếm ngược Tết; giờ bold", CayNeuWidget::class.java, 272),
    CAY_NEU2("Cây nêu 2", "Cây nêu trên nền kính: đào / mai nở dần, pháo hoa, múa lân, đếm ngược Tết; giờ bold, chữ theo màu chủ đề", CayNeu2Widget::class.java, 272),
    PHAO_HOA("Pháo hoa", "Nền đổi theo giờ, thời tiết và tỉnh đang ở (63 cảnh); pháo hoa ban đêm; đếm ngược Tết; giờ bold", PhaoHoaWidget::class.java, 180),
    DUONG_VE("Đường về quê", "Chạy xe về quê ăn Tết: quán ăn, nhà nghỉ theo giờ, 26 Chạp về đến nhà; mở 60 ngày trước Tết đến Mùng 10; giờ bold", DuongVeWidget::class.java, 182),
    DI_CAY("Đi cày", "Một ngày dân văn phòng: đi làm, cơm trưa, tan ca, về nhà; cảnh đổi theo giờ, thời tiết, cuối tuần; giờ bold", DiCayWidget::class.java, 182),
    PINE("Rừng thông", "Nền xanh thông, cây thông sao vàng và đèn, hạt tuyết, câu châm ngôn ngắn", PineWidget::class.java, 250),
    SNOWMAN("Người tuyết", "Người tuyết và chồng quà, tuyết rơi, vầng đèn tỏa, kính nhấn màu chủ đề", SnowmanWidget::class.java, 176),
    QR_CODE("Mã QR", "Mã QR ngân hàng và thông tin tài khoản lấy từ Thông tin cá nhân", QrCodeWidget::class.java, 176),
    MR_WIND("Mr.Wind", "Kính trong 4x2: giờ serif đậm, chip âm lịch và nhiệt độ theo màu chủ đề, 7 ngày", MrWindWidget::class.java, 176),
    HPBD("HPBD", "Kính 4x2: ngày sinh nhật chúc mừng theo Thông tin cá nhân, ngày thường là câu Daily Quote, đếm ngược sinh nhật", HpbdWidget::class.java, 176),
    CAL_4X1("4x1", "Lịch 4x1: 7 chip kính CN → T.7, chip hôm nay đậm hơn, thứ, ngày dương, ngày âm (mùng 1 / rằm màu vàng)", Cal4x1Widget::class.java, 76),
    CAL_4X1_TT("4x1 TT", "4x1 TT: dự báo thời tiết 7 ngày từ hôm nay: thứ, icon, nhiệt độ cao / thấp, % mưa; chip hôm nay đậm hơn", Cal4x1TtWidget::class.java, 76),
    QUOTE_4X1("Quote 4x1", "Quote 4x1: chip kính câu Daily Quote của ngày, kèm dòng ngày dương + âm", Quote4x1Widget::class.java, 76),
    CLOCK_2X1("Đồng hồ 2x1", "Đồng hồ 2x1: chỉ có giờ trên nền kính", Clock2x1Widget::class.java, 76),
    CLOCK_2X2("Clock 2x2", "Clock 2x2: kính, giờ bold, ngày dương, chip âm lịch kính (chữ màu chủ đề), thời tiết hiện tại", Clock2x2Widget::class.java, 164),
    LOCATION_2X1("Địa điểm 2x1", "Địa điểm 2x1: dòng \"Bạn đang ở\" và địa điểm màu chủ đề bên dưới", Location2x1Widget::class.java, 76),
    DATE_2X1("Ngày tháng 2x1", "Ngày tháng 2x1: ngày dương ở trên, ngày âm màu chủ đề ở dưới", Date2x1Widget::class.java, 76),
    CLOCK_1X2("Clock 1x2", "Clock 1x2: kính, giờ và phút xếp dọc, thứ + ngày dương, ngày âm; toàn bộ chữ bold theo màu chủ đề", Clock1x2Widget::class.java, 164),
    WEATHER_1X2("Thời tiết 1x2", "Thời tiết 1x2: kính, địa điểm, nhiệt độ lớn, icon, mô tả; nút Dự báo đổi sang 4 mốc giờ; toàn bộ chữ bold theo màu chủ đề", Weather1x2Widget::class.java, 164),
    SUN_1X2("Sun 1x2", "Sun 1x2: kính, cung đường đi của mặt trời, giờ mọc / lặn tự tính theo vị trí, độ dài ngày; toàn bộ chữ bold theo màu chủ đề", Sun1x2Widget::class.java, 164);

    /** Bộ vẽ của từng kiểu. */
    val renderer: StyleRenderer
        get() = when (this) {
            LUNAR_HERO -> LunarHeroRenderer
            CLOCK -> ClockHeroRenderer
            CLOCK2 -> Clock2Renderer
            CALENDAR2 -> CalendarPage2Renderer
            MINIMAL -> MinimalRenderer
            MINIMAL2 -> Minimal2Renderer
            CLASSIC -> ClassicRenderer
            HTC_FLIP -> HtcFlipRenderer
            AURORA -> AuroraRenderer
            LUNAR_BG -> LunarBgRenderer
            BENTO -> BentoRenderer
            MONTH_CAL -> MonthCalendarRenderer
            MONTH_CAL2 -> MonthCalendar2Renderer
            WINDOW -> WindowRenderer
            ARCH -> ArchRenderer
            VIETNAM2 -> Vietnam2Renderer
            VIETNAM3 -> Vietnam3Renderer
            VIETNAM4 -> Vietnam4Renderer
            TRONG_DONG -> TrongDongRenderer
            TRONG_DONG2 -> TrongDong2Renderer
            SON_MAI -> SonMaiRenderer
            CHIM_LAC -> ChimLacRenderer
            RONG_VIET -> RongVietRenderer
            WEATHER -> WeatherRenderer
            PAINTING -> PaintingRenderer
            NEON -> NeonRenderer
            EVENT -> EventRenderer
            EVENT2 -> Event2Renderer
            XMAS -> XmasRenderer
            XMAS2 -> Xmas2Renderer
            TET -> TetRenderer
            TET2 -> Tet2Renderer
            CHO_HOA -> ChoHoaRenderer
            SUM_VAY -> SumVayRenderer
            TRANG_TET -> TrangTetRenderer
            CAY_NEU -> CayNeuRenderer
            CAY_NEU2 -> CayNeu2Renderer
            PHAO_HOA -> PhaoHoaRenderer
            DUONG_VE -> DuongVeRenderer
            DI_CAY -> DiCayRenderer
            PINE -> PineRenderer
            SNOWMAN -> SnowmanRenderer
            QR_CODE -> QrCodeRenderer
            MR_WIND -> MrWindRenderer
            HPBD -> HpbdRenderer
            CAL_4X1 -> Cal4x1Renderer
            CAL_4X1_TT -> Cal4x1TtRenderer
            QUOTE_4X1 -> Quote4x1Renderer
            CLOCK_2X1 -> Clock2x1Renderer
            CLOCK_2X2 -> Clock2x2Renderer
            LOCATION_2X1 -> Location2x1Renderer
            DATE_2X1 -> Date2x1Renderer
            CLOCK_1X2 -> Clock1x2Renderer
            WEATHER_1X2 -> Weather1x2Renderer
            SUN_1X2 -> Sun1x2Renderer
        }
}

object WidgetStyles {

    fun fromName(name: String?): WidgetStyle =
        WidgetStyle.values().firstOrNull { it.name == name } ?: WidgetStyle.VIETNAM4

    private const val PREF_FILE = "ui_prefs"
    private const val KEY_LAST_PINNED = "last_pinned_widget_style"

    /** Kiểu widget được ghim gần nhất (chưa từng ghim thì trả về kiểu mặc định). */
    fun getLastPinned(context: Context): WidgetStyle =
        fromName(context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).getString(KEY_LAST_PINNED, null))

    fun setLastPinned(context: Context, style: WidgetStyle) {
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_PINNED, style.name).apply()
    }

    /** Ghim đúng kiểu được chọn ra màn hình chính. Trả về false nếu launcher không hỗ trợ. */
    fun requestPin(context: Context, style: WidgetStyle, compact: Boolean = false): Boolean {
        // Đường về quê ngoài mùa: không cho ghim. Trả về true để app không báo "launcher không hỗ trợ".
        if (style == WidgetStyle.DUONG_VE && DuongVeRenderer.isSeasonLocked()) {
            Toast.makeText(context, DuongVeRenderer.lockedMessage(), Toast.LENGTH_LONG).show()
            return true
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false

        // Mã QR bản 2x2 có widget riêng (ô 2x2 mặc định)
        val component = if (compact && style == WidgetStyle.QR_CODE)
            ComponentName(context, QrCode2x2Widget::class.java)
        else
            ComponentName(context, style.providerClass)
        val callbackIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val successCallback = PendingIntent.getActivity(
            context,
            3030 + style.ordinal,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val requested = manager.requestPinAppWidget(component, null, successCallback)
        if (requested) setLastPinned(context, style)
        return requested
    }

    /**
     * Cập nhật mọi widget đang có trên màn hình (only != null: chỉ các kiểu thỏa điều kiện; Mã QR 2x2 luôn được vẽ lại).
     * Được gọi từ WidgetHub.updateAllWidgets() (WeatherService, MainActivity...).
     */
    fun updateAllFixedStyles(context: Context, only: ((WidgetStyle) -> Boolean)? = null) {
        val manager = AppWidgetManager.getInstance(context)
        for (style in WidgetStyle.values()) {
            // only != null: chỉ vẽ lại các kiểu thỏa điều kiện (dùng cho chu kỳ người dùng chọn, xem WidgetRefresh)
            if (only != null && !only(style)) continue
            val renderer = style.renderer
            val ids = manager.getAppWidgetIds(ComponentName(context, style.providerClass))
            if (ids.isEmpty()) continue
            // Việt Nam 4: mỗi widget một cỡ (4x4 / 4x3 / 4x2) nên vẽ riêng từng cái
            if (style == WidgetStyle.VIETNAM4) {
                for (id in ids) manager.gatedUpdate(id, Vietnam4Renderer.buildFor(context, manager, id))
                continue
            }
            // Lịch xé cũng vậy (4x3 / 4x2 / 2x2)
            if (style == WidgetStyle.CALENDAR2) {
                for (id in ids) manager.gatedUpdate(id, CalendarPage2Renderer.buildFor(context, manager, id))
                continue
            }
            // Trống đồng cũng vậy (4x3 / 4x2 / 2x2)
            if (style == WidgetStyle.TRONG_DONG) {
                for (id in ids) manager.gatedUpdate(id, TrongDongRenderer.buildFor(context, manager, id))
                continue
            }
            manager.gatedUpdate(ids, renderer.build(context))
        }
        // Mã QR bản 2x2 là widget riêng nên cập nhật riêng
        val qrIds = manager.getAppWidgetIds(ComponentName(context, QrCode2x2Widget::class.java))
        if (qrIds.isNotEmpty()) manager.gatedUpdate(qrIds, QrCodeRenderer.buildCompact(context))
    }
}

/**
 * Lớp cha mỏng cho mọi provider của kiểu cố định.
 * Mỗi kiểu chỉ cần: class LunarHeroWidget : StyleWidgetProvider(WidgetStyle.LUNAR_HERO)
 */
open class StyleWidgetProvider(private val style: WidgetStyle) : AppWidgetProvider() {

    /** Nội dung widget; provider có bản layout khác (vd Mã QR 2x2) ghi đè hàm này. */
    protected open fun buildViews(context: Context) = style.renderer.build(context)

    override fun onReceive(context: Context, intent: Intent) {
        // Tới mốc đổi lời chào (Việt Nam 2 / 3 / 4): vẽ lại widget của kiểu này
        if (intent.action == WidgetGreeting.ACTION_TICK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, style.providerClass))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        manager.gatedUpdate(appWidgetIds, buildViews(context))
        // Giữ nguyên hành vi cũ: mỗi lần widget cập nhật thì kiểm tra thông báo sinh nhật (mỗi ngày chỉ gửi 1 lần)
        BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
    }
}

class LunarHeroWidget : StyleWidgetProvider(WidgetStyle.LUNAR_HERO)
class ClockHeroWidget : StyleWidgetProvider(WidgetStyle.CLOCK)
class Clock2Widget : StyleWidgetProvider(WidgetStyle.CLOCK2)

/** Widget "Lịch xé": kéo đổi cỡ thì tự chuyển bố cục 4x3 / 4x2 / 2x2 (xem CalendarPage2Renderer.layoutFor). */
class CalendarPage2Widget : StyleWidgetProvider(WidgetStyle.CALENDAR2) {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) manager.gatedUpdate(id, CalendarPage2Renderer.buildFor(context, manager, id))
        BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        manager.gatedUpdate(appWidgetId, CalendarPage2Renderer.buildFor(context, manager, appWidgetId))
    }
}
class MinimalWidget : StyleWidgetProvider(WidgetStyle.MINIMAL)
class Minimal2Widget : StyleWidgetProvider(WidgetStyle.MINIMAL2)
class AuroraWidget : StyleWidgetProvider(WidgetStyle.AURORA)
class LunarBgWidget : StyleWidgetProvider(WidgetStyle.LUNAR_BG)
class BentoWidget : StyleWidgetProvider(WidgetStyle.BENTO)
class MonthCalendarWidget : StyleWidgetProvider(WidgetStyle.MONTH_CAL)

/**
 * Widget "Lịch tháng 2": ngoài cập nhật như các kiểu khác còn nhận 3 lệnh từ chính nó
 * (nút ‹ / › đổi tháng, chạm tiêu đề về tháng hiện tại). Hết widget thì xóa tháng đang xem.
 */
class MonthCalendar2Widget : StyleWidgetProvider(WidgetStyle.MONTH_CAL2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            MonthCalendar2Renderer.ACTION_PREV,
            MonthCalendar2Renderer.ACTION_NEXT,
            MonthCalendar2Renderer.ACTION_TODAY -> MonthCalendar2Renderer.handleNav(context, intent.action)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        MonthCal2Nav.reset(context)
    }
}
class Vietnam2Widget : StyleWidgetProvider(WidgetStyle.VIETNAM2)
class Vietnam3Widget : StyleWidgetProvider(WidgetStyle.VIETNAM3)

/**
 * Widget "Việt Nam 4": kéo thủ công về ~4x2 thì tự đổi sang bản thu gọn (bỏ dự báo 7 ngày + câu châm ngôn, xem
 * widget_vietnam4_compact.xml). Chọn layout theo chiều cao từng widget; cũng tự vẽ lại khi đổi ngày / giờ / múi giờ.
 */
class Vietnam4Widget : StyleWidgetProvider(WidgetStyle.VIETNAM4) {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) manager.gatedUpdate(id, Vietnam4Renderer.buildFor(context, manager, id))
        BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
    }

    /** Người dùng kéo đổi cỡ => dựng lại đúng layout (4x4 / 4x3 / 4x2). */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        manager.gatedUpdate(appWidgetId, Vietnam4Renderer.buildFor(context, manager, appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Vietnam4Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
class WeatherForecastWidget : StyleWidgetProvider(WidgetStyle.WEATHER)
class EventWidget : StyleWidgetProvider(WidgetStyle.EVENT)

/** Widget "Sự kiện 2": tự vẽ lại khi đổi ngày / giờ / múi giờ để danh sách sự kiện đổi đúng lúc 0h. */
class Event2Widget : StyleWidgetProvider(WidgetStyle.EVENT2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Event2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
class XmasWidget : StyleWidgetProvider(WidgetStyle.XMAS)

/** Widget "Tết": tự vẽ lại khi đổi ngày / giờ / múi giờ để ngày âm và đếm ngược Tết đổi đúng ngày. */
class TetWidget : StyleWidgetProvider(WidgetStyle.TET) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, TetWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Tết 2": tự vẽ lại khi đổi ngày / giờ / múi giờ để hoa nở / rụng đúng ngày. */
class Tet2Widget : StyleWidgetProvider(WidgetStyle.TET2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Tet2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Chợ hoa": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class ChoHoaWidget : StyleWidgetProvider(WidgetStyle.CHO_HOA) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, ChoHoaWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/** Widget "Sum vầy": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class SumVayWidget : StyleWidgetProvider(WidgetStyle.SUM_VAY) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, SumVayWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/** Widget "Trăng Tết": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class TrangTetWidget : StyleWidgetProvider(WidgetStyle.TRANG_TET) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, TrangTetWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/** Widget "Cây nêu": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class CayNeuWidget : StyleWidgetProvider(WidgetStyle.CAY_NEU) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, CayNeuWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/** Widget "Cây nêu 2": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class CayNeu2Widget : StyleWidgetProvider(WidgetStyle.CAY_NEU2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, CayNeu2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/** Widget "Pháo hoa": cập nhật 30 phút, thêm vẽ lại khi đổi ngày / giờ / múi giờ. */
class PhaoHoaWidget : StyleWidgetProvider(WidgetStyle.PHAO_HOA) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, PhaoHoaWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/**
 * Widget "Đường về quê": cập nhật 30 phút, vẽ lại khi đổi ngày / giờ / múi giờ, và hẹn báo thức KHÔNG chính xác
 * đúng các mốc đổi cảnh (6h, 11h, 13h, 22h, 0h). Mọi lần vẽ đều qua gatedUpdate nên khóa theo AppLock.
 */
class DuongVeWidget : StyleWidgetProvider(WidgetStyle.DUONG_VE) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_DUONG_VE_TICK"

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, DuongVeWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7130, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                // Vẽ lại đúng mốc 30 phút kế tiếp để đổi cảnh
                val next = (System.currentTimeMillis() / 1_800_000L + 1) * 1_800_000L + 1000L
                am.set(AlarmManager.RTC, next, tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(tickIntent(context))
        } catch (_: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK,
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, DuongVeWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
/**
 * Widget "Đi cày": cập nhật 30 phút, vẽ lại khi đổi ngày / giờ / múi giờ, và hẹn báo thức KHÔNG chính xác
 * ở mỗi mốc 30 phút (các giờ đổi cảnh đều rơi vào mốc này). Mọi lần vẽ đều qua gatedUpdate nên khóa theo AppLock.
 */
class DiCayWidget : StyleWidgetProvider(WidgetStyle.DI_CAY) {

    companion object {
        private const val ACTION_TICK = "com.mrwind.vn.ACTION_DI_CAY_TICK"

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, DiCayWidget::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context, 7131, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNext(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                // Vẽ lại đúng mốc 30 phút kế tiếp để đổi cảnh
                val next = (System.currentTimeMillis() / 1_800_000L + 1) * 1_800_000L + 1000L
                am.set(AlarmManager.RTC, next, tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(tickIntent(context))
        } catch (_: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK,
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, DiCayWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
class Xmas2Widget : StyleWidgetProvider(WidgetStyle.XMAS2)
class PineWidget : StyleWidgetProvider(WidgetStyle.PINE)
class SnowmanWidget : StyleWidgetProvider(WidgetStyle.SNOWMAN)
class QrCodeWidget : StyleWidgetProvider(WidgetStyle.QR_CODE)

/** Widget "Mã QR 2x2": cùng dữ liệu / nền với Mã QR nhưng chỉ còn chip Mã QR. */
class QrCode2x2Widget : StyleWidgetProvider(WidgetStyle.QR_CODE) {
    override fun buildViews(context: Context) = QrCodeRenderer.buildCompact(context)
}
class MrWindWidget : StyleWidgetProvider(WidgetStyle.MR_WIND)
class HpbdWidget : StyleWidgetProvider(WidgetStyle.HPBD)

/**
 * Widget "Lịch 4x1": ngoài cập nhật như các kiểu khác còn tự vẽ lại khi đổi ngày / giờ / múi giờ,
 * để chip "hôm nay" dời sang ngày mới đúng lúc qua nửa đêm (không phải chờ chu kỳ 2 giờ).
 */
class Cal4x1Widget : StyleWidgetProvider(WidgetStyle.CAL_4X1) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Cal4x1Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "4x1 TT" (dự báo 7 ngày): tự vẽ lại khi đổi ngày / giờ / múi giờ để chip hôm nay dời đúng lúc 0h. */
class Cal4x1TtWidget : StyleWidgetProvider(WidgetStyle.CAL_4X1_TT) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Cal4x1TtWidget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

class Clock2x1Widget : StyleWidgetProvider(WidgetStyle.CLOCK_2X1)

/** Widget "Clock2x2": tự vẽ lại khi đổi ngày / giờ / múi giờ để thứ, ngày, âm lịch (và dự báo) đổi đúng lúc 0h. */
class Clock2x2Widget : StyleWidgetProvider(WidgetStyle.CLOCK_2X2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Clock2x2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}
class Location2x1Widget : StyleWidgetProvider(WidgetStyle.LOCATION_2X1)

/** Widget "Ngày tháng 2x1": tự vẽ lại khi đổi ngày / giờ / múi giờ để ngày dương + ngày âm đổi đúng lúc 0h. */
class Date2x1Widget : StyleWidgetProvider(WidgetStyle.DATE_2X1) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Date2x1Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Clock 1x2": tự vẽ lại khi đổi ngày / giờ / múi giờ để thứ, ngày dương, ngày âm đổi đúng lúc 0h. */
class Clock1x2Widget : StyleWidgetProvider(WidgetStyle.CLOCK_1X2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Clock1x2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Sun 1x2": tự vẽ lại khi đổi ngày / giờ / múi giờ để giờ mọc / lặn và chấm mặt trời đổi đúng. */
class Sun1x2Widget : StyleWidgetProvider(WidgetStyle.SUN_1X2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Sun1x2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Thời tiết 1x2": tự vẽ lại khi đổi ngày / giờ / múi giờ để các mốc giờ dự báo dời đúng. */
class Weather1x2Widget : StyleWidgetProvider(WidgetStyle.WEATHER_1X2) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Weather1x2Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/** Widget "Quote 4x1": tự vẽ lại khi đổi ngày / giờ / múi giờ để câu Daily Quote đổi đúng lúc 0h. */
class Quote4x1Widget : StyleWidgetProvider(WidgetStyle.QUOTE_4X1) {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, Quote4x1Widget::class.java))
                if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }
}

/**
 * Widget "Cổ điển". Chữ AM/PM là TextView tĩnh (không dùng TextClock vì TextClock hiện "SA/CH" theo ngôn ngữ máy),
 * nên cần vẽ lại đúng lúc 12:00 và 00:00. Báo thức KHÔNG chính xác, chỉ hẹn khi đang bật 12h và còn widget trên màn hình.
 */
class ClassicWidget : StyleWidgetProvider(WidgetStyle.CLASSIC) {

    companion object {
        private const val ACTION_AMPM_TICK = "com.mrwind.vn.ACTION_CLASSIC_AMPM_TICK"

        fun currentAmPm(): String =
            if (java.util.Calendar.getInstance().get(java.util.Calendar.AM_PM) == java.util.Calendar.AM) "SA" else "CH"

        private fun tickIntent(context: Context): PendingIntent {
            val intent = Intent(context, ClassicWidget::class.java).apply { action = ACTION_AMPM_TICK }
            return PendingIntent.getBroadcast(
                context, 7120, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** Hẹn lần vẽ lại kế tiếp (12:00 hoặc 00:00) nếu đang bật 12h và có widget; ngược lại hủy báo thức. */
        fun syncAmPmAlarm(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                val hasWidget = AppWidgetManager.getInstance(context)
                    .getAppWidgetIds(ComponentName(context, ClassicWidget::class.java)).isNotEmpty()
                if (!hasWidget || !WidgetBgPrefs.isTwelveHour(context, WidgetStyle.CLASSIC)) {
                    am.cancel(tickIntent(context))
                    return
                }
                val c = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 1)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                if (c.get(java.util.Calendar.HOUR_OF_DAY) < 12) {
                    c.set(java.util.Calendar.HOUR_OF_DAY, 12)
                } else {
                    c.set(java.util.Calendar.HOUR_OF_DAY, 0)
                    c.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                am.set(AlarmManager.RTC, c.timeInMillis, tickIntent(context))
            } catch (_: Exception) {
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(tickIntent(context))
        } catch (_: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // Tới 12:00 / 00:00, hoặc người dùng đổi giờ / múi giờ: vẽ lại để AM/PM đúng (bind sẽ hẹn lần kế tiếp)
            ACTION_AMPM_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, ClassicWidget::class.java))
                if (ids.isNotEmpty()) manager.gatedUpdate(ids, WidgetStyle.CLASSIC.renderer.build(context))
            }
            else -> super.onReceive(context, intent)
        }
    }
}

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
