package com.mrwind.vn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Một điểm đo: kinh độ, vĩ độ, nhiệt độ hiện tại (°C) và lượng mưa hiện tại (mm, cho bản đồ mưa; mặc định 0).
 * [name] chỉ để chọn nhãn Hà Nội / Đà Nẵng / TP.HCM.
 */
data class TempPoint(val name: String, val lat: Double, val lon: Double, val temp: Double, val rain: Double = 0.0)

/**
 * Nhiệt độ + lượng mưa hiện tại ở ~14 điểm rải đều cả nước, phục vụ bản đồ nhiệt / bản đồ mưa của kiểu "Việt Nam 3".
 *
 * Nguồn: Open-Meteo (chính là nguồn WeatherService đang dùng), MỘT request cho cả 14 điểm, dùng đúng mô hình
 * thời tiết người dùng đã chọn (lỗi / không có dữ liệu thì quay về Tự động, giống fetchCombinedForecast).
 * Cập nhật mỗi lần WeatherService.syncWeather() chạy. Lỗi mạng => KHÔNG ghi đè, giữ dữ liệu lần trước.
 * Chưa từng có dữ liệu => load() trả về rỗng và widget chỉ vẽ hình bản đồ trắng mờ.
 * Lưu riêng trong file prefs "national_temps" nên không phải sửa AppPrefs.kt.
 */
object NationalTemps {

    const val NAME_HANOI = "Hà Nội"
    const val NAME_DANANG = "Đà Nẵng"
    const val NAME_HCM = "TP.HCM"

    private const val PREFS = "national_temps"
    private const val KEY_POINTS = "points_json"
    private const val KEY_UPDATED = "updated_at"

    private class Station(val name: String, val lat: Double, val lon: Double)

    // Bắc -> Nam. Muốn thêm / bớt điểm: sửa danh sách này (nên giữ 12-15 điểm).
    private val STATIONS = listOf(
        Station("Điện Biên", 21.386, 103.016),
        Station("Lạng Sơn", 21.853, 106.761),
        Station("Việt Trì", 21.322, 105.402),
        Station(NAME_HANOI, 21.028, 105.854),
        Station("Vinh", 18.679, 105.692),
        Station("Huế", 16.463, 107.585),
        Station(NAME_DANANG, 16.054, 108.202),
        Station("Kon Tum", 14.350, 108.000),
        Station("Nha Trang", 12.239, 109.197),
        Station("Buôn Ma Thuột", 12.668, 108.038),
        Station("Đà Lạt", 11.940, 108.458),
        Station(NAME_HCM, 10.823, 106.630),
        Station("Cần Thơ", 10.045, 105.747),
        Station("Cà Mau", 9.177, 105.150)
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Dữ liệu đã lưu lần gần nhất (rỗng nếu chưa từng đồng bộ). */
    fun load(context: Context): List<TempPoint> {
        val raw = prefs(context).getString(KEY_POINTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val t = o.optDouble("t", Double.NaN)
                // Dữ liệu lưu từ bản cũ chưa có "r" (mưa) => coi là 0 cho tới lần đồng bộ kế tiếp
                val r = o.optDouble("r", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it }
                if (t.isNaN()) null else TempPoint(o.optString("n"), o.optDouble("lat"), o.optDouble("lon"), t, r)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun lastUpdated(context: Context): Long = prefs(context).getLong(KEY_UPDATED, 0L)

    /**
     * Gọi từ luồng nền (WeatherService.syncWeather chạy trên Dispatchers.IO).
     * @return true nếu lấy được dữ liệu mới và đã lưu; false nếu lỗi (dữ liệu cũ được giữ nguyên).
     */
    fun sync(context: Context, modelId: String): Boolean {
        val fresh = (if (modelId.isNotEmpty()) fetch(modelId) else null) ?: fetch("") ?: return false
        // Điểm nào lần này thiếu thì giữ giá trị cũ của điểm đó
        val old = load(context).associateBy { it.name }
        val merged = STATIONS.mapNotNull { s -> fresh.firstOrNull { it.name == s.name } ?: old[s.name] }
        val arr = JSONArray()
        merged.forEach { p ->
            arr.put(JSONObject().put("n", p.name).put("lat", p.lat).put("lon", p.lon).put("t", p.temp).put("r", p.rain))
        }
        prefs(context).edit()
            .putString(KEY_POINTS, arr.toString())
            .putLong(KEY_UPDATED, System.currentTimeMillis())
            .apply()
        return true
    }

    private fun fetch(modelId: String): List<TempPoint>? {
        return try {
            val lats = STATIONS.joinToString(",") { String.format(Locale.US, "%.3f", it.lat) }
            val lons = STATIONS.joinToString(",") { String.format(Locale.US, "%.3f", it.lon) }
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lats&longitude=$lons" +
                "&current=temperature_2m,precipitation&timezone=Asia%2FBangkok" +
                (if (modelId.isNotEmpty()) "&models=$modelId" else "")
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            conn.disconnect()

            // Nhiều điểm => mảng; Open-Meteo giữ đúng thứ tự tọa độ đã gửi
            val items: List<JSONObject> = if (body.startsWith("[")) {
                val a = JSONArray(body)
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            } else listOf(JSONObject(body))

            val out = ArrayList<TempPoint>()
            for ((i, s) in STATIONS.withIndex()) {
                val cur = items.getOrNull(i)?.optJSONObject("current") ?: continue
                if (cur.isNull("temperature_2m")) continue
                val t = cur.optDouble("temperature_2m", Double.NaN)
                // Lượng mưa hiện tại (mm): mô hình nào không có thì null => coi là 0
                val r = if (cur.isNull("precipitation")) 0.0 else cur.optDouble("precipitation", 0.0)
                if (!t.isNaN()) out.add(TempPoint(s.name, s.lat, s.lon, t, if (r.isNaN() || r < 0.0) 0.0 else r))
            }
            if (out.size >= 3) out else null
        } catch (_: Exception) {
            null
        }
    }
}
