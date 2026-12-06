package com.mrwind.vn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class BirthdayItem(
    val id: String,
    val name: String,
    val day: Int,
    val month: Int
)

data class LunarCustomEventItem(
    val id: String,
    val title: String,
    val lunarDay: Int,
    val lunarMonth: Int,
    val isLeapMonth: Boolean = false
)


data class LunarLookupHistoryItem(
    val id: String,
    val solarDay: Int,
    val solarMonth: Int,
    val solarYear: Int,
    val lunarSummary: String,
    val searchedAt: Long = System.currentTimeMillis()
)

data class AgeHistoryItem(
    val id: String,
    val birthDay: Int,
    val birthMonth: Int,
    val birthYear: Int,
    val ageSummary: String,
    val calculatedAt: Long = System.currentTimeMillis()
)

/** Một lần lập lá số Bát Tự đã lưu (ngày giờ dương lịch theo đồng hồ lúc sinh). hour = -1: không rõ giờ sinh. */
data class BatTuProfile(
    val id: String,
    val name: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val hour: Int,
    val minute: Int,
    val isMale: Boolean,
    val tzOffsetHours: Double = 7.0,
    val trueSolarTime: Boolean = false,
    val longitudeDeg: Double = 105.0,
    val lateTyNextDay: Boolean = true,
    val savedAt: Long = System.currentTimeMillis()
)

/** Một lần xem Cung phi Bát trạch đã lưu (ngày sinh dương lịch + giới tính). */
data class CungPhiProfile(
    val id: String,
    val name: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val isMale: Boolean,
    /** Người thứ hai (tùy chọn) để xem hợp hướng chung. partnerYear = 0: không có. */
    val partnerDay: Int = 0,
    val partnerMonth: Int = 0,
    val partnerYear: Int = 0,
    val partnerIsMale: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
) {
    val hasPartner: Boolean get() = partnerYear != 0
}

data class WeatherCache(
    val locationName: String = "Chưa có vị trí",
    val latitude: Double = 11.15,
    val longitude: Double = 107.75,
    val currentTemp: String = "--°C",
    val maxTemp: String = "--°",
    val minTemp: String = "--°",
    val description: String = "Chạm nhiệt độ để cập nhật",
    val humidity: String = "--%",
    val windSpeed: String = "--km/h",
    val weatherCode: Int = 0,
    val hour1: String = "--:-- --°",
    val hour2: String = "--:-- --°",
    val hour3: String = "--:-- --°",
    val hour4: String = "--:-- --°",
    val lastUpdated: Long = 0L
)

object AppPrefs {
    private const val PREF_NAME = "thoi_tiet_am_lich_prefs"
    private const val KEY_NEXT_SEVEN_DAYS = "widget_next_seven_days_json"
    private const val KEY_SHOW_SEVEN_DAYS = "show_seven_day_forecast"
    private const val KEY_TOP_WEATHER_BG = "top_weather_bg_enabled"

    private fun writeBoolean(context: Context, key: String, value: Boolean, commitNow: Boolean = false) {
        val editor = prefs(context).edit().putBoolean(key, value)
        if (commitNow) editor.commit() else editor.apply()
    }

    private fun writeString(context: Context, key: String, value: String, commitNow: Boolean = false) {
        val editor = prefs(context).edit().putString(key, value)
        if (commitNow) editor.commit() else editor.apply()
    }

    // Giao diện App: 0 = Theo hệ thống, 1 = Sáng, 2 = Tối
    fun getAppThemeMode(context: Context): Int =
        prefs(context).getInt("app_theme_mode", 0)

    fun setAppThemeMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("app_theme_mode", mode).apply()
    }

    // Hiệu ứng nảy khi bấm vào các thẻ (mặc định tắt)
    fun isCardBounceEnabled(context: Context): Boolean =
        prefs(context).getBoolean("card_bounce_enabled", false)

    fun setCardBounceEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "card_bounce_enabled", enabled)
    }

    // Hiệu ứng thời tiết trong nền ứng dụng (mặc định tắt)
    fun isTopWeatherBgEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TOP_WEATHER_BG, false)

    fun setTopWeatherBgEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, KEY_TOP_WEATHER_BG, enabled)
    }

    // Nhạc nền trong ứng dụng (mặc định tắt, âm lượng nhỏ vừa phải 0.15f)
    fun isBgMusicEnabled(context: Context): Boolean =
        prefs(context).getBoolean("bg_music_enabled", false)

    fun setBgMusicEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "bg_music_enabled", enabled)
    }

    fun getBgMusicVolume(context: Context): Float =
        prefs(context).getFloat("bg_music_volume_v2", 0.15f).coerceIn(0f, 1f)

    fun setBgMusicVolume(context: Context, volume: Float) {
        prefs(context).edit().putFloat("bg_music_volume_v2", volume.coerceIn(0f, 1f)).apply()
    }

    // Nền Widget: 0 = Kính lỏng tối, 1 = Kính lỏng sáng, 2 = Trong suốt, 3 = Theo chủ đề app, 4 = Liquid Glass
    fun getWidgetBgMode(context: Context): Int =
        prefs(context).getInt("widget_bg_mode", 0).coerceIn(0, 4)

    fun setWidgetBgMode(context: Context, mode: Int) {
        prefs(context).edit().putInt("widget_bg_mode", mode.coerceIn(0, 4)).apply()
    }

    // Màu chủ đề App & Widget (lưu dạng Int ARGB)
    fun getAccentColor(context: Context): Int =
        prefs(context).getInt("accent_color", 0xFF4FC3F7.toInt())

    fun setAccentColor(context: Context, color: Int) {
        prefs(context).edit().putInt("accent_color", color).apply()
    }

    // Hiển thị giây chạy liên tục trên đồng hồ Widget
    fun isShowSeconds(context: Context): Boolean =
        prefs(context).getBoolean("show_seconds", false)

    fun setShowSeconds(context: Context, show: Boolean) {
        writeBoolean(context, "show_seconds", show)
    }

    // Hiển thị lớp hiệu ứng thời tiết trên Widget
    fun isShowWeatherEffect(context: Context): Boolean =
        prefs(context).getBoolean("show_weather_effect", true)

    fun setShowWeatherEffect(context: Context, show: Boolean) {
        writeBoolean(context, "show_weather_effect", show)
    }

    // Hiển thị lịch âm trên Widget (mặc định bật)
    fun isShowLunarDate(context: Context): Boolean =
        prefs(context).getBoolean("show_lunar_date", true)

    fun setShowLunarDate(context: Context, show: Boolean) {
        writeBoolean(context, "show_lunar_date", show)
    }

    // Hiển thị dương lịch trên Widget (mặc định bật)
    fun isShowSolarDate(context: Context): Boolean =
        prefs(context).getBoolean("show_solar_date", true)

    fun setShowSolarDate(context: Context, show: Boolean) {
        writeBoolean(context, "show_solar_date", show)
    }

    // Hiển thị địa điểm trên Widget (mặc định bật)
    fun isShowLocationName(context: Context): Boolean =
        prefs(context).getBoolean("show_location_name", true)

    fun setShowLocationName(context: Context, show: Boolean) {
        writeBoolean(context, "show_location_name", show)
    }

    // Hiển thị dự báo 7 ngày trên Widget
    fun isShowSevenDayForecast(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_SEVEN_DAYS, true)

    fun setShowSevenDayForecast(context: Context, show: Boolean) {
        writeBoolean(context, KEY_SHOW_SEVEN_DAYS, show)
    }

    // Hiển thị chữ ký trên Widget
    fun isShowSignature(context: Context): Boolean =
        prefs(context).getBoolean("show_signature", false)

    fun setShowSignature(context: Context, show: Boolean) {
        writeBoolean(context, "show_signature", show)
    }

    // Chữ ký cá nhân
    fun getSignature(context: Context): String =
        prefs(context).getString("signature", "Gió Độc") ?: "Gió Độc"

    fun setSignature(context: Context, sig: String) {
        writeString(context, "signature", sig)
    }

    // Thanh trượt cỡ chữ từ 1 đến 20
    fun getClockScale(context: Context): Int = prefs(context).getInt("scale_clock", 10)
    fun setClockScale(context: Context, v: Int) = prefs(context).edit().putInt("scale_clock", v.coerceIn(1, 20)).apply()

    fun getLunarScale(context: Context): Int = prefs(context).getInt("scale_lunar", 10)
    fun setLunarScale(context: Context, v: Int) = prefs(context).edit().putInt("scale_lunar", v.coerceIn(1, 20)).apply()

    // Dương lịch & Chữ ký: tối đa 10 (giá trị cũ > 10 đã lưu sẽ tự bị cắt về 10 khi đọc)
    const val SOLAR_SIG_SCALE_MAX = 10
    fun getSolarScale(context: Context): Int = prefs(context).getInt("scale_solar", 10).coerceIn(1, SOLAR_SIG_SCALE_MAX)
    fun setSolarScale(context: Context, v: Int) = prefs(context).edit().putInt("scale_solar", v.coerceIn(1, SOLAR_SIG_SCALE_MAX)).apply()

    fun getSigScale(context: Context): Int = prefs(context).getInt("scale_sig", 10).coerceIn(1, SOLAR_SIG_SCALE_MAX)
    fun setSigScale(context: Context, v: Int) = prefs(context).edit().putInt("scale_sig", v.coerceIn(1, SOLAR_SIG_SCALE_MAX)).apply()

    // Quy đổi mức 1..20 sang cỡ chữ sp thực tế trên Widget
    fun clockSp(scale: Int, showSeconds: Boolean = false): Float {
        val base = if (showSeconds) 23.5f else 26f
        val step = if (showSeconds) 1.05f else 1.3f
        return base + (scale - 1) * step
    }

    fun lunarSp(scale: Int): Float = 8.5f + (scale - 1) * 0.35f
    fun solarSp(scale: Int): Float = 11f + (scale - 1) * 0.5f
    fun sigSp(scale: Int): Float = 10f + (scale - 1) * 0.45f

    // Chế độ vị trí: true = tự động GPS, false = chọn địa điểm thủ công
    fun isAutoLocation(context: Context): Boolean =
        prefs(context).getBoolean("auto_location", true)

    fun setAutoLocation(context: Context, auto: Boolean) {
        writeBoolean(context, "auto_location", auto)
    }

    // Tự động cập nhật GPS mỗi khi mở app (mặc định tắt). Chỉ có tác dụng khi đang bật chế độ GPS tự động.
    fun isAutoGpsOnOpen(context: Context): Boolean =
        prefs(context).getBoolean("auto_gps_on_open", false)

    fun setAutoGpsOnOpen(context: Context, enabled: Boolean) {
        writeBoolean(context, "auto_gps_on_open", enabled)
    }

    fun saveNextSevenDaysForecast(context: Context, items: List<String>) {
        val arr = JSONArray()
        items.take(7).forEach { arr.put(it) }
        writeString(context, KEY_NEXT_SEVEN_DAYS, arr.toString())
    }

    fun getNextSevenDaysForecast(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_NEXT_SEVEN_DAYS, "[]") ?: "[]"
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "").trim()
                if (s.isNotEmpty()) out.add(s)
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun saveWeather(context: Context, w: WeatherCache) {
        prefs(context).edit()
            .putString("w_loc", w.locationName)
            .putFloat("w_lat", w.latitude.toFloat())
            .putFloat("w_lon", w.longitude.toFloat())
            .putString("w_temp", w.currentTemp)
            .putString("w_max", w.maxTemp)
            .putString("w_min", w.minTemp)
            .putString("w_desc", w.description)
            .putString("w_hum", w.humidity)
            .putString("w_wind", w.windSpeed)
            .putInt("w_code", w.weatherCode)
            .putString("w_h1", w.hour1)
            .putString("w_h2", w.hour2)
            .putString("w_h3", w.hour3)
            .putString("w_h4", w.hour4)
            .putLong("w_updated", w.lastUpdated)
            .apply()
    }

    fun getWeather(context: Context): WeatherCache {
        val p = prefs(context)
        return WeatherCache(
            locationName = p.getString("w_loc", "Chưa có vị trí") ?: "Chưa có vị trí",
            latitude = p.getFloat("w_lat", 11.15f).toDouble(),
            longitude = p.getFloat("w_lon", 107.75f).toDouble(),
            currentTemp = p.getString("w_temp", "--°C") ?: "--°C",
            maxTemp = p.getString("w_max", "--°") ?: "--°",
            minTemp = p.getString("w_min", "--°") ?: "--°",
            description = p.getString("w_desc", "Chạm nhiệt độ để cập nhật") ?: "",
            humidity = p.getString("w_hum", "--%") ?: "--%",
            windSpeed = p.getString("w_wind", "--km/h") ?: "--km/h",
            weatherCode = p.getInt("w_code", 0),
            hour1 = p.getString("w_h1", "--:-- --°") ?: "--:-- --°",
            hour2 = p.getString("w_h2", "--:-- --°") ?: "--:-- --°",
            hour3 = p.getString("w_h3", "--:-- --°") ?: "--:-- --°",
            hour4 = p.getString("w_h4", "--:-- --°") ?: "--:-- --°",
            lastUpdated = p.getLong("w_updated", 0L)
        )
    }

    fun getLunarHistory(context: Context): List<LunarLookupHistoryItem> {
        val raw = prefs(context).getString("lunar_lookup_history_json", "[]") ?: "[]"
        val list = mutableListOf<LunarLookupHistoryItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    LunarLookupHistoryItem(
                        id = obj.optString("id"),
                        solarDay = obj.optInt("solarDay", 1),
                        solarMonth = obj.optInt("solarMonth", 1),
                        solarYear = obj.optInt("solarYear", 2026),
                        lunarSummary = obj.optString("lunarSummary", ""),
                        searchedAt = obj.optLong("searchedAt", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveLunarHistory(context: Context, list: List<LunarLookupHistoryItem>) {
        val arr = JSONArray()
        list.take(20).forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("solarDay", item.solarDay)
            obj.put("solarMonth", item.solarMonth)
            obj.put("solarYear", item.solarYear)
            obj.put("lunarSummary", item.lunarSummary)
            obj.put("searchedAt", item.searchedAt)
            arr.put(obj)
        }
        writeString(context, "lunar_lookup_history_json", arr.toString())
    }

    fun clearLunarHistory(context: Context) {
        prefs(context).edit().remove("lunar_lookup_history_json").apply()
    }

    fun getAgeHistory(context: Context): List<AgeHistoryItem> {
        val raw = prefs(context).getString("age_history_json", "[]") ?: "[]"
        val list = mutableListOf<AgeHistoryItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AgeHistoryItem(
                        id = obj.optString("id"),
                        birthDay = obj.optInt("birthDay", 1),
                        birthMonth = obj.optInt("birthMonth", 1),
                        birthYear = obj.optInt("birthYear", 2000),
                        ageSummary = obj.optString("ageSummary", ""),
                        calculatedAt = obj.optLong("calculatedAt", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveAgeHistory(context: Context, list: List<AgeHistoryItem>) {
        val arr = JSONArray()
        list.take(20).forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("birthDay", item.birthDay)
            obj.put("birthMonth", item.birthMonth)
            obj.put("birthYear", item.birthYear)
            obj.put("ageSummary", item.ageSummary)
            obj.put("calculatedAt", item.calculatedAt)
            arr.put(obj)
        }
        writeString(context, "age_history_json", arr.toString())
    }

    fun clearAgeHistory(context: Context) {
        prefs(context).edit().remove("age_history_json").apply()
    }

    fun getBirthdays(context: Context): List<BirthdayItem> {
        val raw = prefs(context).getString("birthdays_json", "[]") ?: "[]"
        val list = mutableListOf<BirthdayItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    BirthdayItem(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        day = obj.optInt("day", 1),
                        month = obj.optInt("month", 1)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveBirthdays(context: Context, list: List<BirthdayItem>) {
        val arr = JSONArray()
        list.take(10).forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("day", item.day)
            obj.put("month", item.month)
            arr.put(obj)
        }
        writeString(context, "birthdays_json", arr.toString(), commitNow = true)
        refreshEventWidgets(context)
    }

    fun getLastPopupDate(context: Context): String =
        prefs(context).getString("last_popup_date", "") ?: ""

    fun setLastPopupDate(context: Context, dateStr: String, commitNow: Boolean = true) {
        writeString(context, "last_popup_date", dateStr, commitNow = commitNow)
    }

    fun getLastAdminPopupDate(context: Context): String =
        prefs(context).getString("last_admin_popup_date", "") ?: ""

    fun setLastAdminPopupDate(context: Context, dateStr: String, commitNow: Boolean = true) {
        writeString(context, "last_admin_popup_date", dateStr, commitNow = commitNow)
    }

    fun getLastNotifyDate(context: Context): String =
        prefs(context).getString("last_notify_date", "") ?: ""

    fun setLastNotifyDate(context: Context, dateStr: String, commitNow: Boolean = true) {
        writeString(context, "last_notify_date", dateStr, commitNow = commitNow)
    }

    // Nhắc ngày lễ / kỷ niệm Việt Nam & quốc tế tại Việt Nam
    fun isHolidayReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean("holiday_reminder_enabled", true)

    fun setHolidayReminderEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "holiday_reminder_enabled", enabled)
    }

    fun getEnabledHolidayIds(context: Context): Set<String>? {
        if (!prefs(context).contains("enabled_holiday_ids_json")) return null
        val raw = prefs(context).getString("enabled_holiday_ids_json", "[]") ?: "[]"
        val set = mutableSetOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "")
                if (id.isNotBlank()) set.add(id)
            }
        } catch (_: Exception) {
            return null
        }
        return set
    }

    fun setEnabledHolidayIds(context: Context, ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        writeString(context, "enabled_holiday_ids_json", arr.toString())
    }

    fun getLastHolidayAlertKey(context: Context): String =
        prefs(context).getString("last_holiday_alert_key", "") ?: ""

    fun setLastHolidayAlertKey(context: Context, key: String, commitNow: Boolean = true) {
        writeString(context, "last_holiday_alert_key", key, commitNow = commitNow)
    }

    // Thông tin hữu ích theo ngày Âm lịch: thông báo 1 lần/ngày & ghi chú nhanh theo ngày Âm lịch
    fun isLunarUsefulNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean("lunar_useful_notify_enabled", true)

    fun setLunarUsefulNotifyEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "lunar_useful_notify_enabled", enabled)
    }

    fun getLastLunarUsefulNotifyDate(context: Context): String =
        prefs(context).getString("last_lunar_useful_notify_date", "") ?: ""

    fun setLastLunarUsefulNotifyDate(context: Context, dateStr: String, commitNow: Boolean = true) {
        writeString(context, "last_lunar_useful_notify_date", dateStr, commitNow = commitNow)
    }

    fun getLunarDayNote(context: Context, lunarDateKey: String): String =
        prefs(context).getString("lunar_day_note_$lunarDateKey", "") ?: ""

    fun setLunarDayNote(context: Context, lunarDateKey: String, note: String) {
        writeString(context, "lunar_day_note_$lunarDateKey", note)
    }

    // Nhắc ngày Rằm (15) & Mùng 1 Âm lịch (trước 1 ngày & đúng ngày)
    fun isRamMung1ReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ram_mung1_reminder_enabled", false)

    fun setRamMung1ReminderEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "ram_mung1_reminder_enabled", enabled)
    }

    fun getLastRamMung1AlertKey(context: Context): String =
        prefs(context).getString("last_ram_mung1_alert_key", "") ?: ""

    fun setLastRamMung1AlertKey(context: Context, key: String, commitNow: Boolean = true) {
        writeString(context, "last_ram_mung1_alert_key", key, commitNow = commitNow)
    }


    private const val KEY_LUNAR_CUSTOM_EVENTS = "lunar_custom_events_json"

    fun getLunarCustomEvents(context: Context): List<LunarCustomEventItem> {
        val raw = prefs(context).getString(KEY_LUNAR_CUSTOM_EVENTS, "[]") ?: "[]"
        val out = mutableListOf<LunarCustomEventItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                val day = obj.optInt("lunarDay", 0)
                val month = obj.optInt("lunarMonth", 0)
                val leap = obj.optBoolean("isLeapMonth", false)
                if (id.isNotEmpty() && title.isNotEmpty() && day in 1..30 && month in 1..12) {
                    out.add(LunarCustomEventItem(id, title, day, month, leap))
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun saveLunarCustomEvents(context: Context, list: List<LunarCustomEventItem>) {
        val arr = JSONArray()
        list.take(40).forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("lunarDay", item.lunarDay)
            obj.put("lunarMonth", item.lunarMonth)
            obj.put("isLeapMonth", item.isLeapMonth)
            arr.put(obj)
        }
        writeString(context, KEY_LUNAR_CUSTOM_EVENTS, arr.toString(), commitNow = true)
        refreshEventWidgets(context)
    }

    /** Vẽ lại widget kiểu "Sự kiện" ngay khi sinh nhật / giỗ đổi (không đợi chu kỳ cập nhật của launcher). */
    private fun refreshEventWidgets(context: Context) {
        try {
            WidgetStyles.updateAllFixedStyles(context)
        } catch (_: Exception) {
        }
    }

    // Cảnh báo thời tiết thông minh: mưa theo giờ, nắng nóng, UV cao (mặc định tắt)
    fun isWeatherAlertEnabled(context: Context): Boolean =
        prefs(context).getBoolean("weather_alert_enabled", false)

    fun setWeatherAlertEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "weather_alert_enabled", enabled)
    }

    fun getLastWeatherAlertNotifyKey(context: Context): String =
        prefs(context).getString("last_weather_alert_notify_key", "") ?: ""

    fun setLastWeatherAlertNotifyKey(context: Context, key: String, commitNow: Boolean = true) {
        writeString(context, "last_weather_alert_notify_key", key, commitNow = commitNow)
    }

    fun getLastWeatherAlertPopupKey(context: Context): String =
        prefs(context).getString("last_weather_alert_popup_key", "") ?: ""

    fun setLastWeatherAlertPopupKey(context: Context, key: String, commitNow: Boolean = true) {
        writeString(context, "last_weather_alert_popup_key", key, commitNow = commitNow)
    }

    // Dự báo theo giờ (JSON, 48 giờ tới) để tính cảnh báo mưa / nóng / UV
    fun saveHourlyForecastJson(context: Context, json: String) {
        writeString(context, "weather_hourly_json", json)
    }

    fun getHourlyForecastJson(context: Context): String =
        prefs(context).getString("weather_hourly_json", "[]") ?: "[]"

    // Lịch sử lá số Bát Tự (tối đa 10, mới nhất ở đầu danh sách)
    private const val KEY_BAT_TU_HISTORY = "bat_tu_history_json"

    fun getBatTuHistory(context: Context): List<BatTuProfile> {
        val raw = prefs(context).getString(KEY_BAT_TU_HISTORY, "[]") ?: "[]"
        val out = mutableListOf<BatTuProfile>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id", "")
                val d = o.optInt("day", 0)
                val m = o.optInt("month", 0)
                val y = o.optInt("year", 0)
                if (id.isEmpty() || d !in 1..31 || m !in 1..12 || y !in 1900..2200) continue
                out.add(
                    BatTuProfile(
                        id = id,
                        name = o.optString("name", ""),
                        day = d,
                        month = m,
                        year = y,
                        hour = o.optInt("hour", -1),
                        minute = o.optInt("minute", 0),
                        isMale = o.optBoolean("isMale", true),
                        tzOffsetHours = o.optDouble("tz", 7.0),
                        trueSolarTime = o.optBoolean("trueSolar", false),
                        longitudeDeg = o.optDouble("lon", 105.0),
                        lateTyNextDay = o.optBoolean("lateTy", true),
                        savedAt = o.optLong("savedAt", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun saveBatTuHistory(context: Context, list: List<BatTuProfile>) {
        val arr = JSONArray()
        list.take(10).forEach { p ->
            val o = JSONObject()
            o.put("id", p.id)
            o.put("name", p.name)
            o.put("day", p.day)
            o.put("month", p.month)
            o.put("year", p.year)
            o.put("hour", p.hour)
            o.put("minute", p.minute)
            o.put("isMale", p.isMale)
            o.put("tz", p.tzOffsetHours)
            o.put("trueSolar", p.trueSolarTime)
            o.put("lon", p.longitudeDeg)
            o.put("lateTy", p.lateTyNextDay)
            o.put("savedAt", p.savedAt)
            arr.put(o)
        }
        writeString(context, KEY_BAT_TU_HISTORY, arr.toString(), commitNow = true)
    }

    // Lịch sử Cung phi Bát trạch (tối đa 10, mới nhất ở đầu danh sách)
    private const val KEY_CUNG_PHI_HISTORY = "cung_phi_history_json"

    /** Kiểu la bàn Cung phi: true = hình tròn, false = dạng lưới (mặc định). */
    fun isCungPhiRound(context: Context): Boolean =
        prefs(context).getBoolean("cung_phi_round", false)

    fun setCungPhiRound(context: Context, round: Boolean) {
        writeBoolean(context, "cung_phi_round", round)
    }

    fun getCungPhiHistory(context: Context): List<CungPhiProfile> {
        val raw = prefs(context).getString(KEY_CUNG_PHI_HISTORY, "[]") ?: "[]"
        val out = mutableListOf<CungPhiProfile>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id", "")
                val d = o.optInt("day", 0)
                val m = o.optInt("month", 0)
                val y = o.optInt("year", 0)
                if (id.isEmpty() || d !in 1..31 || m !in 1..12 || y !in 1900..2200) continue
                out.add(
                    CungPhiProfile(
                        id = id,
                        name = o.optString("name", ""),
                        day = d,
                        month = m,
                        year = y,
                        isMale = o.optBoolean("isMale", true),
                        partnerDay = o.optInt("pDay", 0),
                        partnerMonth = o.optInt("pMonth", 0),
                        partnerYear = o.optInt("pYear", 0),
                        partnerIsMale = o.optBoolean("pIsMale", false),
                        savedAt = o.optLong("savedAt", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun saveCungPhiHistory(context: Context, list: List<CungPhiProfile>) {
        val arr = JSONArray()
        list.take(10).forEach { p ->
            val o = JSONObject()
            o.put("id", p.id)
            o.put("name", p.name)
            o.put("day", p.day)
            o.put("month", p.month)
            o.put("year", p.year)
            o.put("isMale", p.isMale)
            o.put("pDay", p.partnerDay)
            o.put("pMonth", p.partnerMonth)
            o.put("pYear", p.partnerYear)
            o.put("pIsMale", p.partnerIsMale)
            o.put("savedAt", p.savedAt)
            arr.put(o)
        }
        writeString(context, KEY_CUNG_PHI_HISTORY, arr.toString(), commitNow = true)
    }

    /** Dùng cho sao lưu / khôi phục dữ liệu (xem BackupHelper). */
    fun backupPrefs(context: Context): android.content.SharedPreferences = prefs(context)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
}
