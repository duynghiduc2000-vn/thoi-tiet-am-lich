package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews

// =====================================================================================
// Kiểu "Mã QR" (khung 4x2): 2 chip. Có thêm bản 2x2 (nút "2x2" dưới khung xem trước) chỉ còn chip Mã QR.
//  - Chip Mã QR (trái, nền trắng, KHÔNG phủ kính): mã VietQR vẽ bằng code, màu mã theo màu chủ đề (được làm đậm
//    nếu màu chủ đề quá sáng để vẫn quét được trên nền trắng).
//  - Chip thông tin (phải trên, kính): tên ngân hàng / số tài khoản / tên chủ tài khoản.
// Dữ liệu lấy từ mục "Tạo mã QR ngân hàng" trong Thông tin cá nhân (PersonalInfoStore). Chưa nhập thì chip Mã QR bị ẩn
// (INVISIBLE: giữ nguyên chỗ) và chip thông tin hiện dòng hướng dẫn.
// Nền Nền / Trong suốt: chỉ đổi nền thẻ ngoài w_root, các chip vẫn giữ nguyên.
// =====================================================================================
object QrCodeRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_qrcode

    /** Bản 2x2: chỉ chip Mã QR (layout không có chip thông tin; id nào layout không có thì RemoteViews tự bỏ qua). */
    private val compactLayoutRes = R.layout.widget_qrcode_2x2

    fun buildCompact(context: Context): RemoteViews = build(context, compactLayoutRes)

    /** Đang chọn nút 2x2 trong app (dùng chung ô lưu của nút thứ ba, như Lịch 4x1 / Quote 4x1). Chỉ ảnh hưởng xem trước và ghim mới. */
    fun isCompact(context: Context): Boolean = WidgetBgPrefs.isTwelveHour(context, WidgetStyle.QR_CODE)

    private const val DARK_PRIMARY = 0xFF1C1B1F.toInt()
    private const val DARK_SECONDARY = 0xFF4B4A52.toInt()
    private const val LIGHT_PRIMARY = 0xFFF6F0E2.toInt()
    private const val LIGHT_SECONDARY = 0xFFB8B0A0.toInt()

    /** Bộ nhớ đệm ma trận QR theo chuỗi VietQR (mã hóa 8 mặt nạ khá tốn, widget được vẽ lại thường xuyên). */
    @Volatile private var cachedPayload: String? = null
    @Volatile private var cachedMatrix: Array<BooleanArray>? = null

    private fun matrixFor(bin: String, account: String): Array<BooleanArray>? {
        return try {
            val payload = BankQr.payload(bin, account)
            if (payload == cachedPayload) return cachedMatrix
            val m = QrCodeGen.encode(payload)
            cachedMatrix = m
            cachedPayload = payload
            m
        } catch (_: Throwable) {
            null
        }
    }

    /** Làm đậm màu chủ đề cho tới khi đủ tương phản trên nền trắng (độ sáng tương đối <= 0,28). */
    private fun qrInk(accent: Int): Int {
        var c = accent or 0xFF000000.toInt()
        var guard = 0
        while (luminance(c) > 0.28f && guard++ < 20) {
            c = Color.rgb(
                (Color.red(c) * 0.88f).toInt(),
                (Color.green(c) * 0.88f).toInt(),
                (Color.blue(c) * 0.88f).toInt()
            )
        }
        return c
    }

    private fun luminance(c: Int): Float {
        fun lin(v: Int): Float {
            val x = v / 255f
            return if (x <= 0.03928f) x / 12.92f else Math.pow(((x + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        }
        return 0.2126f * lin(Color.red(c)) + 0.7152f * lin(Color.green(c)) + 0.0722f * lin(Color.blue(c))
    }

    /**
     * Chip Mã QR hoàn chỉnh: ô vuông nền trắng bo góc + mã nhuộm [ink], lề trắng mỏng đều bốn phía (~1,3 ô mã; thấy khó quét thì tăng 0.04f lên 0.06f).
     * ImageView bên layout cao hết khung và rộng theo tỉ lệ ảnh nên ô luôn vuông, không thừa trên / dưới.
     */
    private fun chipBitmap(m: Array<BooleanArray>, ink: Int): Bitmap {
        val n = m.size
        val module = maxOf(4, 420 / n)
        val qr = n * module
        val pad = (qr * 0.06f).toInt()
        val size = qr + pad * 2
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val radius = size * 0.17f
        cv.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, bg)
        val p = Paint().apply { color = ink; style = Paint.Style.FILL; isAntiAlias = false }
        for (r in 0 until n) for (c in 0 until n) {
            if (m[r][c]) cv.drawRect(
                (pad + c * module).toFloat(), (pad + r * module).toFloat(),
                (pad + (c + 1) * module).toFloat(), (pad + (r + 1) * module).toFloat(), p
            )
        }
        return bmp
    }

    class BankCard(val bank: String, val account: String, val holder: String, val bin: String)

    /** Thông tin ngân hàng trong Thông tin cá nhân; null nếu chưa nhập đủ. */
    fun bankCard(context: Context): BankCard? {
        val info = try { PersonalInfoStore.load(context) } catch (_: Throwable) { null }
        val bin = info?.bankBin.orEmpty()
        val account = info?.bankAccount.orEmpty()
        val holder = info?.bankHolder.orEmpty()
        val bank = BankQr.find(bin)?.name ?: return null
        return if (account.isEmpty() || holder.isEmpty()) null else BankCard(bank, account, holder, bin)
    }

    /** Ô mã QR (nền trắng, màu mã theo [accent]) cho màn hình khóa. */
    fun chip(card: BankCard, accent: Int): Bitmap? = matrixFor(card.bin, card.account)?.let { chipBitmap(it, qrInk(accent)) }

    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) {
        val style = WidgetStyle.QR_CODE
        val accent = AppPrefs.getWidgetAccentColor(context)
        applyWidgetBackground(context, views, style, R.drawable.bg_w_bento_card)

        val transparent = WidgetBgPrefs.isTransparent(context, style)
        val dark = WidgetBgPrefs.isToneTouched(context, style) && transparent && WidgetBgPrefs.isDarkText(context, style)
        val primary = if (dark) DARK_PRIMARY else LIGHT_PRIMARY
        val secondary = if (dark) DARK_SECONDARY else LIGHT_SECONDARY

        // Đồng hồ (TextClock tự chạy) + ngày dương ở cạnh dưới chip thông tin
        views.setTextColor(R.id.w_clock, primary)
        views.setTextViewText(R.id.w_solar, d.solarShort)
        views.setTextColor(R.id.w_solar, primary)

        // Thông tin ngân hàng từ mục Thông tin cá nhân. Phải đặt rõ cả hai chiều hiện / ẩn (launcher giữ view cũ khi cập nhật).
        val info = try { PersonalInfoStore.load(context) } catch (_: Throwable) { null }
        val bin = info?.bankBin.orEmpty()
        val account = info?.bankAccount.orEmpty()
        val holder = info?.bankHolder.orEmpty()
        val bankName = BankQr.find(bin)?.name
        val matrix = if (bankName != null && account.isNotEmpty() && holder.isNotEmpty()) matrixFor(bin, account) else null

        if (matrix == null) {
            // Chưa có thông tin ngân hàng: để trống ô mã, chip thông tin chỉ hiện hướng dẫn
            // Ảnh trong suốt vuông (không phải ảnh rỗng) để ô vẫn giữ nguyên chỗ, chip thông tin không bị giãn ra
            views.setImageViewBitmap(R.id.w_qr_img, Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888))
            views.setViewVisibility(R.id.w_qr_img, View.INVISIBLE)
            views.setViewVisibility(R.id.w_qr_hint, View.VISIBLE) // chỉ có ở bản 2x2
            views.setViewVisibility(R.id.w_qr_name, View.GONE) // chỉ có ở bản 2x2
            views.setTextViewText(R.id.w_qr_bank, "Chưa có mã QR")
            views.setTextColor(R.id.w_qr_bank, primary)
            views.setTextViewText(R.id.w_qr_acc, "Mã QR")
            views.setTextColor(R.id.w_qr_acc, accent)
            views.setTextViewText(R.id.w_qr_holder, "Cài đặt › Thông tin cá nhân")
            views.setTextColor(R.id.w_qr_holder, secondary)
            views.setTextColor(R.id.w_qr_hint, primary)
            return
        }
        views.setViewVisibility(R.id.w_qr_img, View.VISIBLE)
        views.setViewVisibility(R.id.w_qr_hint, View.GONE)
        // Bản 2x2: tên chủ tài khoản phía trên mã QR (bản 4x2 không có id này nên tự bỏ qua)
        views.setViewVisibility(R.id.w_qr_name, View.VISIBLE)
        views.setTextViewText(R.id.w_qr_name, holder)
        views.setTextColor(R.id.w_qr_name, primary)

        // Chip Mã QR: ô trắng vuông + màu mã theo màu chủ đề
        views.setImageViewBitmap(R.id.w_qr_img, chipBitmap(matrix, qrInk(accent)))

        // Chip thông tin: 3 hàng
        views.setTextViewText(R.id.w_qr_bank, bankName)
        views.setTextColor(R.id.w_qr_bank, primary)
        views.setTextViewText(R.id.w_qr_acc, account)
        views.setTextColor(R.id.w_qr_acc, accent) // STK to nhất, màu chủ đề
        views.setTextViewText(R.id.w_qr_holder, holder)
        views.setTextColor(R.id.w_qr_holder, secondary)
    }
}
