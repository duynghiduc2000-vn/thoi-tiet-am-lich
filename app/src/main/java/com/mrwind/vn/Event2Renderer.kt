package com.mrwind.vn

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.TimeZone

// =====================================================================================
// Kiểu "Sự kiện 2" (khung 2x2, chip xếp sau chip "Sự kiện"): 3 mục, mỗi mục 2 dòng, nền kính, không có chip bên trong.
//
// Chế độ SỰ KIỆN (mặc định): 3 sự kiện gần nhất theo UpcomingEvents (cùng logic widget "Sự kiện"): sự kiện / sinh nhật / kỷ niệm
//   người dùng tự thêm trong vòng 30 ngày tới đứng TRƯỚC; thiếu thì lấp bằng ngày lễ / kỷ niệm mặc định của app (không giới hạn 30 ngày).
//   Dòng 1: [chấm] + tên (to hơn). Dòng 2 (màu chủ đề): ngày diễn ra (dd/MM, thêm /yyyy nếu khác năm nay; kèm ngày âm nếu có).
//   Chấm màu trùng chip nhóm ở tab Lịch tháng:
//     Sự kiện = tím (MC_PURPLE), Sinh nhật = hồng (MC_PINK), Kỷ niệm / giỗ = xanh chanh (MC_ANNIV) cho mục người dùng tự thêm;
//     Lễ / kỷ niệm mặc định của app = đỏ (MC_RED). Việc cần làm = vàng. Năm màu không trùng nhau.
// Chế độ VIỆC CẦN LÀM (nút "Việc cần làm", cùng logic widget Sự kiện): 3 việc gần nhất còn lại trong ngày.
//   Dòng 1: [chấm VÀNG] + tên việc. Dòng 2 (màu chủ đề): giờ.
// =====================================================================================
object Event2Renderer : StyleRenderer {
    override val layoutRes = R.layout.widget_event2

    // Màu chấm (đồng bộ MonthCalendar.kt: MC_PURPLE / MC_PINK / MC_ANNIV)
    private const val DOT_EVENT = 0xFFAB47BC.toInt()
    private const val DOT_BIRTHDAY = 0xFFEC407A.toInt()
    private const val DOT_ANNIV = 0xFFC0CA33.toInt()
    private const val DOT_TODO = 0xFFFFC107.toInt()
    /** Lễ / kỷ niệm mặc định của app: đỏ như chip "Ngày lễ" ở tab Lịch tháng (MC_RED), khác hẳn 4 màu trên. */
    private const val DOT_HOLIDAY = 0xFFE53935.toInt()

    private const val LIGHT_PRIMARY = 0xFFFFFFFF.toInt()
    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF2E2D33.toInt()

    private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private class Row(val row: Int, val dot: Int, val title: Int, val date: Int)

    private val rows = listOf(
        Row(R.id.w_e2_1_row, R.id.w_e2_1_dot, R.id.w_e2_1_title, R.id.w_e2_1_date),
        Row(R.id.w_e2_2_row, R.id.w_e2_2_dot, R.id.w_e2_2_title, R.id.w_e2_2_date),
        Row(R.id.w_e2_3_row, R.id.w_e2_3_dot, R.id.w_e2_3_title, R.id.w_e2_3_date)
    )

    /** Một mục để vẽ: dotColor = 0 nghĩa là không có chấm. */
    private class Item(val title: String, val line2: String, val dotColor: Int)

    private fun dotColorOf(kind: Int): Int = when (kind) {
        0 -> DOT_EVENT
        1 -> DOT_BIRTHDAY
        2 -> DOT_ANNIV
        else -> DOT_HOLIDAY
    }

    /** "06/01/2027 · 29/11 ÂL" -> "06/01 · 29/11 ÂL" (bỏ năm nếu là năm nay cho gọn). */
    private fun shortDate(dateText: String, thisYear: Int): String {
        val parts = dateText.split(" · ", limit = 2)
        val dmy = parts[0].split("/")
        val solar = if (dmy.size == 3 && dmy[2] == thisYear.toString()) "${dmy[0]}/${dmy[1]}" else parts[0]
        return if (parts.size > 1) "$solar · ${parts[1]}" else solar
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        applyWidgetBackground(context, views, WidgetStyle.EVENT2, R.drawable.bg_w_glass_soft)

        val dark = WidgetBgPrefs.isToneTouched(context, WidgetStyle.EVENT2) &&
            WidgetBgPrefs.isTransparent(context, WidgetStyle.EVENT2) &&
            WidgetBgPrefs.isDarkText(context, WidgetStyle.EVENT2)
        val accent = AppPrefs.getAccentColor(context)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = DARK_SECONDARY

        val todoMode = WidgetBgPrefs.isTodoMode(context, WidgetStyle.EVENT2)
        val thisYear = trueCalendar(VN_TZ).get(Calendar.YEAR)

        val items: List<Item> = if (todoMode) {
            val tasks = try { TodoWidgetData.next(context, rows.size) } catch (_: Exception) { emptyList() }
            if (tasks.isEmpty()) listOf(Item("Hết việc hôm nay", "Không còn việc nào", 0))
            else tasks.map { Item(it.title, it.timeFormatted, DOT_TODO) }
        } else {
            val events = try {
                UpcomingEvents.next(context, rows.size)
            } catch (_: Exception) { emptyList() }
            if (events.isEmpty()) listOf(Item("Chưa có sự kiện", "Thêm sự kiện trong mục Lịch", 0))
            else events.map { Item(it.title, shortDate(it.dateText, thisYear), dotColorOf(it.kind)) }
        }

        val density = context.resources.displayMetrics.density
        val indentPx = (15 * density).toInt()
        // Đặt rõ cả hai chiều (hiện / ẩn) vì launcher giữ lại view cũ khi cập nhật
        for (i in rows.indices) {
            val r = rows[i]
            val item = items.getOrNull(i)
            if (item == null) {
                views.setViewVisibility(r.row, View.GONE)
                continue
            }
            views.setViewVisibility(r.row, View.VISIBLE)
            views.setTextViewText(r.title, item.title)
            views.setTextColor(r.title, primary)
            views.setTextViewText(r.date, item.line2)
            views.setTextColor(r.date, if (dark) secondary else accent) // ngày / giờ: màu chủ đề (chữ tối khi bật "Chữ tối")
            if (item.dotColor != 0) {
                views.setViewVisibility(r.dot, View.VISIBLE)
                views.setTextColor(r.dot, item.dotColor)
                views.setViewPadding(r.date, indentPx, 0, 0, 0)
            } else {
                views.setViewVisibility(r.dot, View.GONE)
                views.setViewPadding(r.date, 0, 0, 0, 0)
            }
        }
        val lineColor = if (dark) 0x22000000 else 0x26FFFFFF
        views.setViewVisibility(R.id.w_e2_divider, if (items.size >= 2) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.w_e2_divider2, if (items.size >= 3) View.VISIBLE else View.GONE)
        views.setInt(R.id.w_e2_divider, "setBackgroundColor", lineColor)
        views.setInt(R.id.w_e2_divider2, "setBackgroundColor", lineColor)
    }
}
