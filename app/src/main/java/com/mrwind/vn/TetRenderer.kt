package com.mrwind.vn

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

// =====================================================================================
// Kiểu "Tết" (khung 4x3) "Vườn đào ngày xuân": nền đỏ, đèn lồng, bánh chưng, lì xì, giờ bold.
// Cành hoa đổi theo vị trí: miền Bắc = đào, miền Trung / Nam = mai vàng.
// Màu KHÓA CỨNG: không có Nền / Trong suốt, không theo màu chủ đề (không khai báo trong backgroundOptionLabel()).
// Chip dưới: đếm ngược Tết -> Đêm Giao Thừa -> Mùng 1..10 -> sự kiện gần nhất.
// Trang trí riêng: "Chúc Mừng Năm Mới" + con giáp của năm Mùng 1..10; hoa rơi Mùng 1..10; pháo hoa đêm Giao Thừa + Mùng 1..10. Cành nở / rụng: TetBranchArt.
// =====================================================================================
object TetRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_tet

    /** CHỈ ĐỂ TEST: true -> luôn hiện đủ trang trí Tết (chữ chúc mừng, hoa rơi, pháo hoa, con giáp). Test xong đặt lại false. */
    private const val DECOR_FORCE_ON_FOR_TEST = false

    /** Cánh hoa rơi hiện từ Mùng 1 đến hết ngày này. */
    private const val PETALS_LAST_DAY = 10

    /** CHỈ ĐỂ TEST cành hoa: cộng thêm số ngày (44 = Mùng 1 nếu hôm nay 24/12/2026). Xong đặt lại 0. */
    private const val TEST_DAY_OFFSET = 0

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    /** Chưa từng lấy được vị trí thì dùng đào; có vị trí thì theo cùng ngưỡng vĩ độ với hiệu ứng Tết. */
    private fun treeRes(context: Context): Int {
        if (!AppPrefs.backupPrefs(context).contains("w_lat")) return R.drawable.ic_w_tet_dao
        return when (tetTreeKindForLatitude(AppPrefs.getWeather(context).latitude)) {
            TetTreeKind.DAO -> R.drawable.ic_w_tet_dao
            TetTreeKind.MAI -> R.drawable.ic_w_tet_mai
        }
    }

    /** Cùng thứ tự với TetCountdown.CHI. */
    internal val MASCOTS = intArrayOf(
        R.drawable.ic_w_tet_giap_ty,
        R.drawable.ic_w_tet_giap_suu,
        R.drawable.ic_w_tet_giap_dan,
        R.drawable.ic_w_tet_giap_mao,
        R.drawable.ic_w_tet_giap_thin,
        R.drawable.ic_w_tet_giap_ti,
        R.drawable.ic_w_tet_giap_ngo,
        R.drawable.ic_w_tet_giap_mui,
        R.drawable.ic_w_tet_giap_than,
        R.drawable.ic_w_tet_giap_dau,
        R.drawable.ic_w_tet_giap_tuat,
        R.drawable.ic_w_tet_giap_hoi,
    )

    private fun chipText(context: Context, state: TetCountdown.State): String {
        return when (state) {
            is TetCountdown.State.Countdown ->
                // Còn 1 ngày = hôm nay là ngày cuối tháng Chạp (29 hoặc 30 Tết)
                if (state.days == 1) "Đêm Giao Thừa" else "Còn ${state.days} ngày đến Tết"
            is TetCountdown.State.InTet -> "Hôm nay là Mùng ${state.day} Tết"
            TetCountdown.State.Other -> {
                // Bỏ Mùng 1 / Rằm hằng tháng; sự kiện tự thêm trong 30 ngày tới vẫn được ưu tiên
                val e = try {
                    UpcomingEvents.next(context, 1, includeMonthly = false).firstOrNull()
                } catch (_: Exception) { null }
                when {
                    e == null -> "Chưa có sự kiện sắp tới"
                    e.daysLeft <= 0 -> "Hôm nay: ${e.title}"
                    else -> "Còn ${e.daysLeft} ngày đến ${e.title}"
                }
            }
        }
    }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val tree = treeRes(context)

        val c = trueCalendar(AppTz.local())
        val day = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, TEST_DAY_OFFSET) }
        views.setImageViewBitmap(R.id.w_tet_tree, TetBranchArt.render(day, tree == R.drawable.ic_w_tet_mai))
        views.setTextViewText(
            R.id.w_tet_solar,
            "${d.weekdayFull}, ${pad(c.get(Calendar.DAY_OF_MONTH))}/${pad(c.get(Calendar.MONTH) + 1)}/${c.get(Calendar.YEAR)}"
        )
        views.setTextViewText(R.id.w_tet_lunar, "${d.lunarDay}/${d.lunarMonth} ${d.lunarYear}".trim())
        views.setTextViewText(R.id.w_tet_weather, "${d.location} · ${d.temp} ${d.desc}")
        val state = try { TetCountdown.stateOf(day) } catch (_: Exception) { TetCountdown.State.Other }
        views.setTextViewText(R.id.w_tet_chip, chipText(context, state))

        val force = DECOR_FORCE_ON_FOR_TEST
        val tetDay = (state as? TetCountdown.State.InTet)?.day
        val giaoThua = state is TetCountdown.State.Countdown && state.days == 1
        fun show(id: Int, visible: Boolean) = views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

        val showPetals = force || (tetDay != null && tetDay <= PETALS_LAST_DAY)
        // Con giáp của năm âm lịch hiện tại cầm lì xì, thay cho hai bao lì xì
        val mascot = MASCOTS.getOrNull(TetCountdown.chiIndex(d.lunarYear))
        val showMascot = mascot != null && (force || tetDay != null)
        if (mascot != null) views.setImageViewResource(R.id.w_tet_mascot, mascot)
        show(R.id.w_tet_title, force || tetDay != null)
        show(R.id.w_tet_fireworks, force || giaoThua || tetDay != null)
        show(R.id.w_tet_mascot, showMascot)
        show(R.id.w_tet_lixi, !showMascot)

        views.setImageViewResource(
            R.id.w_tet_petals,
            if (tree == R.drawable.ic_w_tet_mai) R.drawable.ic_w_tet_petals_mai else R.drawable.ic_w_tet_petals_dao
        )
        show(R.id.w_tet_petals, showPetals)
    }
}
