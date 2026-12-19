package com.mrwind.vn

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Múi giờ dùng chung cho cả app.
 *
 * - local(): múi giờ nơi người dùng đang ở (theo máy). Giờ vẫn lấy ONLINE (TrueTime),
 *   múi giờ này chỉ quyết định cách đổi thời điểm online đó thành "mấy giờ, ngày nào" để hiển thị.
 *   Người ở Việt Nam: máy là +7 nên không có gì thay đổi.
 * - weather(context): múi giờ của ĐỊA ĐIỂM đang xem thời tiết (nguồn dự báo trả về cùng dữ liệu).
 *   Giờ trong dự báo theo giờ, cảnh báo mưa, bản tin sáng đều theo múi giờ này.
 *   Địa điểm ở Việt Nam thì vẫn là +7 như cũ. Chưa có dữ liệu thì mặc định +7.
 * - vn(): giờ Việt Nam (UTC+7). Dùng cho điểm danh và huy hiệu (chống đổi múi giờ để lách).
 */
object AppTz {

    private const val PREFS = "app_tz_prefs"
    private const val KEY_WEATHER_TZ = "weather_tz_id"
    private const val DEFAULT_WEATHER_TZ = "Asia/Ho_Chi_Minh"

    private val validIds: Set<String> by lazy { TimeZone.getAvailableIDs().toSet() }

    /** Múi giờ hiện tại của máy (tự cập nhật khi người dùng đổi múi giờ / di chuyển). */
    fun local(): TimeZone = TimeZone.getDefault()

    /** Giờ Việt Nam (UTC+7, không có giờ mùa hè). */
    fun vn(): TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    /** TimeZone.getTimeZone() trả về GMT khi gặp id lạ, nên kiểm tra id trước. Id lạ -> null. */
    fun fromIdOrNull(id: String?): TimeZone? =
        if (!id.isNullOrBlank() && id in validIds) TimeZone.getTimeZone(id) else null

    /** Id hợp lệ thì giữ nguyên, không thì dùng giờ Việt Nam. */
    fun normalizeId(id: String?): String =
        if (!id.isNullOrBlank() && id in validIds) id else DEFAULT_WEATHER_TZ

    /** Lưu múi giờ của địa điểm thời tiết (lưu cùng lúc với dự báo theo giờ). */
    fun saveWeatherTz(context: Context, id: String?) {
        try {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_WEATHER_TZ, normalizeId(id)).apply()
        } catch (_: Exception) {
        }
    }

    /** Múi giờ của địa điểm đang xem thời tiết. Chưa có thì +7. */
    fun weather(context: Context): TimeZone {
        val id = try {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_WEATHER_TZ, null)
        } catch (_: Exception) {
            null
        }
        return fromIdOrNull(id) ?: vn()
    }

    /** Khóa ngày yyyy-MM-dd tại địa điểm thời tiết, khớp với nhãn ngày của dự báo theo giờ. */
    fun weatherTodayKey(context: Context): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = weather(context) }
            .format(Date(TrueTime.now()))

    /** Mốc giờ hiện tại tại địa điểm thời tiết, dạng yyyy-MM-dd'T'HH:00 (so sánh được với nhãn giờ của dự báo). */
    fun weatherNowSlot(context: Context): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US).apply { timeZone = weather(context) }
            .format(Date())
}
