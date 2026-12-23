package com.mrwind.vn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** [remindDays]: nhắc trước mấy ngày (0 = đúng ngày); [remindHour]:[remindMinute] = giờ nhắc. */
data class BirthdayItem(
    val id: String,
    val name: String,
    val day: Int,
    val month: Int,
    val remindDays: Int = 0,
    val remindHour: Int = 8,
    val remindMinute: Int = 0
)

data class LunarCustomEventItem(
    val id: String,
    val title: String,
    val lunarDay: Int,
    val lunarMonth: Int,
    val isLeapMonth: Boolean = false,
    val remindDays: Int = 0,
    val remindHour: Int = 8,
    val remindMinute: Int = 0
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

    // Hiệu ứng thời tiết trong nền ứng dụng (mặc định tắt)
    fun isTopWeatherBgEnabled(context: Context): Boolean {
        // Bản cũ lưu công tắc này ở "ui_prefs" nên sao lưu không thấy: chuyển sang đây một lần
        val legacy = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
        if (legacy.contains("top_weather_bg")) {
            setTopWeatherBgEnabled(context, legacy.getBoolean("top_weather_bg", false))
            legacy.edit().remove("top_weather_bg").apply()
        }
        return prefs(context).getBoolean(KEY_TOP_WEATHER_BG, false)
    }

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

    // Màu chủ đề App & Widget (lưu dạng Int ARGB)
    fun getAccentColor(context: Context): Int =
        prefs(context).getInt("accent_color", 0xFF4FC3F7.toInt())

    fun setAccentColor(context: Context, color: Int) {
        prefs(context).edit().putInt("accent_color", color).apply()
    }

    // "Màu riêng" cho WIDGET: bật thì mọi widget dùng màu này thay cho màu chủ đề (giao diện app không đổi).
    fun isWidgetOwnColorOn(context: Context): Boolean =
        prefs(context).getBoolean("widget_own_color_on", false)

    fun setWidgetOwnColorOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("widget_own_color_on", on).apply()
    }

    /** Màu riêng đã chọn (còn nhớ khi tắt). Chưa chọn lần nào thì lấy màu chủ đề hiện tại. */
    fun getWidgetOwnColor(context: Context): Int =
        prefs(context).getInt("widget_own_color", getAccentColor(context))

    fun setWidgetOwnColor(context: Context, color: Int) {
        prefs(context).edit().putInt("widget_own_color", color).apply()
    }

    /** Màu chủ đề dành cho WIDGET: màu riêng nếu đang bật, không thì màu chủ đề của app. Renderer widget gọi hàm này. */
    fun getWidgetAccentColor(context: Context): Int =
        if (isWidgetOwnColorOn(context)) getWidgetOwnColor(context) else getAccentColor(context)

    // Thần số học: nhớ lần nhập gần nhất để điền sẵn vào form (họ tên, ngày, tháng, năm)
    fun getNumerologyInput(context: Context): List<String> {
        val p = prefs(context)
        return listOf(
            p.getString("numerology_name", "") ?: "",
            p.getString("numerology_day", "") ?: "",
            p.getString("numerology_month", "") ?: "",
            p.getString("numerology_year", "") ?: ""
        )
    }

    fun saveNumerologyInput(context: Context, name: String, day: String, month: String, year: String) {
        writeString(context, "numerology_name", name)
        writeString(context, "numerology_day", day)
        writeString(context, "numerology_month", month)
        writeString(context, "numerology_year", year)
    }

    // Nguồn (mô hình) dự báo thời tiết: "" = tự động, còn lại là id mô hình của Open-Meteo (xem WeatherModel)
    fun getWeatherModel(context: Context): String =
        prefs(context).getString("weather_model", "") ?: ""

    fun setWeatherModel(context: Context, id: String) {
        writeString(context, "weather_model", id)
    }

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

    /** Xác suất mưa (%) của hôm nay; -1 = chưa có. */
    fun saveTodayRainChance(context: Context, percent: Int) {
        prefs(context).edit().putInt("widget_today_rain_chance", percent).apply()
    }

    fun getTodayRainChance(context: Context): Int =
        prefs(context).getInt("widget_today_rain_chance", -1)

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

    /** Địa chỉ chi tiết (thôn, xã/phường...) cho phần "Xem trước widget". Gắn với tên vị trí lúc lưu để không bị cũ khi đổi vị trí. */
    fun setLocationDetail(context: Context, forLocationName: String, detail: String) {
        prefs(context).edit()
            .putString("w_loc_detail", detail)
            .putString("w_loc_detail_for", forLocationName)
            .apply()
    }

    fun getLocationDetail(context: Context, currentLocationName: String): String {
        val p = prefs(context)
        val forName = p.getString("w_loc_detail_for", "") ?: ""
        val detail = p.getString("w_loc_detail", "") ?: ""
        return if (forName == currentLocationName && detail.isNotBlank()) detail else currentLocationName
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
                        month = obj.optInt("month", 1),
                        remindDays = obj.optInt("remindDays", 0),
                        remindHour = obj.optInt("remindHour", 8),
                        remindMinute = obj.optInt("remindMinute", 0)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveBirthdays(context: Context, list: List<BirthdayItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("day", item.day)
            obj.put("month", item.month)
            obj.put("remindDays", item.remindDays)
            obj.put("remindHour", item.remindHour)
            obj.put("remindMinute", item.remindMinute)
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

    /** Công tắc "Hiện trong đếm ngược": bật thì ngày lễ / kỷ niệm mặc định (trừ Rằm & Mùng 1) mới hiện ở tab Đếm ngược. Mặc định tắt. */
    fun isCountdownShowHolidays(context: Context): Boolean =
        prefs(context).getBoolean("countdown_show_holidays", false)

    fun setCountdownShowHolidays(context: Context, enabled: Boolean) {
        writeBoolean(context, "countdown_show_holidays", enabled)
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

    // Kiểm tra Vận hạn: lần nhập gần nhất (việc | năm sinh chủ | năm sinh cô dâu | năm sinh chú rể | năm dự định)
    fun getVanHanInput(context: Context): List<String> {
        val parts = (prefs(context).getString("van_han_input", "") ?: "").split("|")
        return List(5) { parts.getOrElse(it) { "" } }
    }

    fun saveVanHanInput(context: Context, purposeIdx: Int, owner: String, bride: String, groom: String, target: String) {
        writeString(context, "van_han_input", "$purposeIdx|$owner|$bride|$groom|$target")
    }

    // Nhắc ngày kỵ (Tam Nương, Nguyệt kỵ, Dương công kỵ nhật): công tắc riêng, mặc định TẮT
    fun isKyNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ky_notify_enabled", false)

    fun setKyNotifyEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "ky_notify_enabled", enabled)
    }

    fun getLastKyNotifyDate(context: Context): String =
        prefs(context).getString("last_ky_notify_date", "") ?: ""

    fun setLastKyNotifyDate(context: Context, dateStr: String, commitNow: Boolean = true) {
        writeString(context, "last_ky_notify_date", dateStr, commitNow = commitNow)
    }

    fun getLunarDayNote(context: Context, lunarDateKey: String): String =
        prefs(context).getString("lunar_day_note_$lunarDateKey", "") ?: ""

    fun setLunarDayNote(context: Context, lunarDateKey: String, note: String) {
        writeString(context, "lunar_day_note_$lunarDateKey", note)
    }

    // Nhắc ngày Rằm (15) & Mùng 1 Âm lịch (trước 1 ngày & đúng ngày). Công tắc riêng, mặc định BẬT.
    // Dùng key mới (_v2) để mọi người dùng cũ cũng mặc định bật.
    fun isRamMung1ReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ram_mung1_reminder_v2", true)

    fun setRamMung1ReminderEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, "ram_mung1_reminder_v2", enabled)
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
                    out.add(
                        LunarCustomEventItem(
                            id, title, day, month, leap,
                            remindDays = obj.optInt("remindDays", 0),
                            remindHour = obj.optInt("remindHour", 8),
                            remindMinute = obj.optInt("remindMinute", 0)
                        )
                    )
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
            obj.put("remindDays", item.remindDays)
            obj.put("remindHour", item.remindHour)
            obj.put("remindMinute", item.remindMinute)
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
