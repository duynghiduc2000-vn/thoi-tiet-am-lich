package com.mrwind.vn

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

data class WeekDay(val label: String, val dayNum: String, val icon: String)

/**
 * Ảnh chụp dữ liệu hiển thị, dùng chung cho MỌI kiểu widget mới.
 * Gom việc đọc AppPrefs / lịch âm / pin vào một chỗ để mỗi renderer chỉ lo bố cục.
 */
data class WidgetSnapshot(
    val greeting: String,
    val solarLine: String,       // "Thứ Năm, 03 Thg 12"
    val lunarDay: String,        // "25"
    val lunarMonth: String,      // "10"
    val lunarYear: String,       // "Bính Ngọ"
    val solarShort: String,      // "Thứ 5, 3/12" (gọn, dùng cho widget Đồng hồ 2)
    val lunarShort: String,      // "Âm lịch 25/10" (không kèm can chi)
    val emoji: String,
    val temp: String,            // "30°"
    val desc: String,            // "Mây rải rác"
    val humidity: String,        // "69%"
    val location: String,        // "Nghị Đức"
    val maxTemp: String,         // "31°"
    val minTemp: String,         // "23°"
    val week: List<WeekDay>      // 7 phần tử: hôm nay + 6 ngày tới
) {
    companion object {
        private val VN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

        fun load(context: Context): WidgetSnapshot {
            val cal = trueCalendar(VN_TZ)
            val weather = AppPrefs.getWeather(context)
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val isDay = hour in 6..17
            val lunar = lunarParts()

            return WidgetSnapshot(
                greeting = greetingFor(hour),
                solarLine = "${weekdayFull(cal)}, ${cal.get(Calendar.DAY_OF_MONTH)} Thg ${cal.get(Calendar.MONTH) + 1}",
                lunarDay = lunar.first,
                lunarMonth = lunar.second,
                lunarYear = lunar.third,
                solarShort = "${weekdayNumber(cal)}, ${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}",
                lunarShort = "Âm lịch ${lunar.first}/${lunar.second}",
                emoji = emojiFor(weather.weatherCode, isDay),
                temp = weather.currentTemp.replace("C", ""),
                desc = weather.description,
                humidity = weather.humidity,
                location = shortLocation(weather.locationName),
                maxTemp = weather.maxTemp,
                minTemp = weather.minTemp,
                week = buildWeek(context, cal, weather.weatherCode)
            )
        }

        // ---------- Lịch âm: lấy thẳng từ LunarCalendar.todayLunar() ----------
        private fun lunarParts(): Triple<String, String, String> {
            return try {
                val l = LunarCalendar.todayLunar()
                Triple(l.day.toString(), l.month.toString() + if (l.isLeap) " nhuận" else "", l.yearCanChi)
            } catch (_: Exception) {
                Triple("--", "--", "")
            }
        }

        private fun greetingFor(h: Int) = when (h) {
            in 5..10 -> "Chào buổi sáng"
            in 11..12 -> "Chào buổi trưa"
            in 13..17 -> "Chào buổi chiều"
            in 18..21 -> "Chào buổi tối"
            else -> "Khuya rồi, ngủ sớm nhé"
        }

        private fun weekdayFull(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            else -> "Chủ Nhật"
        }

        private fun weekdayNumber(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ 2"
            Calendar.TUESDAY -> "Thứ 3"
            Calendar.WEDNESDAY -> "Thứ 4"
            Calendar.THURSDAY -> "Thứ 5"
            Calendar.FRIDAY -> "Thứ 6"
            Calendar.SATURDAY -> "Thứ 7"
            else -> "Chủ Nhật"
        }

        private fun weekdayShort(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "T2"
            Calendar.TUESDAY -> "T3"
            Calendar.WEDNESDAY -> "T4"
            Calendar.THURSDAY -> "T5"
            Calendar.FRIDAY -> "T6"
            Calendar.SATURDAY -> "T7"
            else -> "CN"
        }

        private fun shortLocation(raw: String): String =
            raw.trim().substringBefore(",").trim().ifEmpty { "Chưa có vị trí" }

        // Trùng với WeatherLunarWidget.weatherEmojiForCode (bản đó đang private)
        private fun emojiFor(code: Int, isDay: Boolean = true) = when (code) {
            0 -> if (isDay) "☀️" else "🌙"
            1, 2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 56, 57 -> "🌦️"
            61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌤️"
        }

        /** Hôm nay (icon theo thời tiết hiện tại) + 6 ngày tới (icon lấy từ dự báo đã lưu "dd/MM|icon"). */
        private fun buildWeek(context: Context, base: Calendar, todayCode: Int): List<WeekDay> {
            val saved = try { AppPrefs.getNextSevenDaysForecast(context) } catch (_: Exception) { emptyList() }
            return (0..6).map { i ->
                val c = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                val icon = if (i == 0) {
                    emojiFor(todayCode)
                } else {
                    saved.getOrNull(i - 1)?.toString()?.split("|")?.getOrNull(1)?.trim()
                        ?.takeIf { it.isNotEmpty() } ?: emojiFor(todayCode)
                }
                WeekDay(weekdayShort(c), c.get(Calendar.DAY_OF_MONTH).toString(), icon)
            }
        }
    }
}
