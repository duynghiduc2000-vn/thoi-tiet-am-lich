package com.mrwind.vn

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class DailyForecastItem(
    val dayLabel: String,
    val dateLabel: String,
    val weatherCode: Int,
    val maxTemp: String,
    val minTemp: String,
    val description: String,
    /** Xác suất mưa cao nhất trong ngày (%), -1 nếu nguồn dữ liệu không có. */
    val rainChance: Int = -1
)

object WeatherService {

    data class SearchLocationResult(
        val displayName: String,
        val lat: Double,
        val lon: Double
    )

    private data class CombinedForecastPayload(
        val cache: WeatherCache,
        val dailyItems: List<DailyForecastItem>,
        val hourlyJson: String,
        val tzId: String
    )

    private fun weatherEmojiForWidgetCode(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌤️"
    }

    private fun saveSevenDaysToPrefs(context: Context, dailyItems: List<DailyForecastItem>) {
        // % mưa của hôm nay (hôm nay không nằm trong danh sách 7 ngày tới) cho widget Lịch 4x1 chế độ thời tiết
        dailyItems.firstOrNull()?.let { AppPrefs.saveTodayRainChance(context, it.rainChance) }
        if (dailyItems.size <= 1) return
        val sevenNext = dailyItems.drop(1).take(7).map { day ->
            val icon = weatherEmojiForWidgetCode(day.weatherCode)
            // "dd/MM|icon|cao|thấp|%mưa". Phần 3 (cao) là Mr.Wind dùng; các chỗ đọc cũ chỉ lấy tối đa 3 phần đầu nên không ảnh hưởng.
            "${day.dateLabel}|$icon|${day.maxTemp}|${day.minTemp}|${day.rainChance}"
        }
        if (sevenNext.isNotEmpty()) {
            AppPrefs.saveNextSevenDaysForecast(context, sevenNext)
        }
    }

    suspend fun searchLocationsByName(query: String): List<SearchLocationResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val urlStr =
                    "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=vi&format=json"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    return@withContext emptyList()
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val root = JSONObject(body)
                val arr = root.optJSONArray("results") ?: return@withContext emptyList()
                val out = mutableListOf<SearchLocationResult>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val name = item.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val admin2 = item.optString("admin2", "").trim().takeIf { it.isNotEmpty() }
                    val admin1 = item.optString("admin1", "").trim().takeIf { it.isNotEmpty() }
                    val country = item.optString("country", "").trim().takeIf { it.isNotEmpty() }
                    val parts = listOfNotNull(
                        name,
                        admin2?.takeIf { it != name },
                        admin1?.takeIf { it != name && it != admin2 },
                        country?.takeIf { it != "Việt Nam" && it != "Vietnam" }
                    )
                    val lat = item.optDouble("latitude", Double.NaN)
                    val lon = item.optDouble("longitude", Double.NaN)
                    if (!lat.isNaN() && !lon.isNaN()) {
                        out.add(
                            SearchLocationResult(
                                displayName = parts.joinToString(", "),
                                lat = lat,
                                lon = lon
                            )
                        )
                    }
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }

    suspend fun syncWeather(
        context: Context,
        refreshLocation: Boolean = false,
        updateWidgets: Boolean = true // false: chỉ lưu dữ liệu mới, widget tự vẽ theo chu kỳ của nó
    ): WeatherCache = withContext(Dispatchers.IO) {
        val currentCache = AppPrefs.getWeather(context)
        var lat = currentCache.latitude
        var lon = currentCache.longitude
        var locName = currentCache.locationName
        var locDetail = ""
        var locDetailChanged = false

        // Chỉ lấy vị trí thiết bị khi người dùng yêu cầu cập nhật vị trí (ví dụ bấm nút Cập nhật)
        if (refreshLocation && AppPrefs.isAutoLocation(context)) {
            val deviceLoc = getBestDeviceLocation(context)
            if (deviceLoc != null) {
                lat = deviceLoc.latitude
                lon = deviceLoc.longitude
                val resolved = resolveLocationName(context, lat, lon)
                locName = resolved?.name ?: "%.2f, %.2f".format(Locale.US, lat, lon)
                locDetail = resolved?.detail.orEmpty()
                // Geocoder của máy thường chỉ tới cấp xã: bổ sung thôn/ấp/khu phố từ OpenStreetMap
                val osm = if (resolved != null) {
                    lookupOsm(context, lat, lon, locDetail.ifBlank { locName }, locName.substringBefore(",").trim())
                } else null
                // Có tên đầy đủ "Xã X" / "Phường X" từ OpenStreetMap thì thay vào để hiện đúng loại đơn vị
                osm?.wardFull?.let { w ->
                    val key = normalizeAreaName(w)
                    locDetail = locDetail.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .joinToString(", ") { if (normalizeAreaName(it) == key) w else it }
                }
                osm?.sub?.let { sub ->
                    locDetail = if (locDetail.isBlank()) "$sub, $locName" else "$sub, $locDetail"
                }
                locDetailChanged = true
            }
        }

        // Tên đang là tọa độ (lần trước tra tên thất bại): thử lại, không cần chờ người dùng bấm cập nhật vị trí
        if (!(refreshLocation && AppPrefs.isAutoLocation(context)) &&
            Regex("^-?\\d+\\.\\d+, ?-?\\d+\\.\\d+$").matches(locName.trim())
        ) {
            val resolved = resolveLocationName(context, lat, lon)
            if (resolved != null) {
                locName = resolved.name
                locDetail = resolved.detail
                locDetailChanged = true
            }
        }

        val payload = fetchCombinedForecast(
            lat = lat,
            lon = lon,
            locationName = locName,
            forecastDays = 8,
            modelId = AppPrefs.getWeatherModel(context)
        )

        // Nhiệt độ cả nước cho bản đồ nhiệt (kiểu Việt Nam 3): cập nhật mỗi lần đồng bộ, lỗi mạng thì giữ dữ liệu lần trước
        // Chỉ widget bản đồ cần dữ liệu này: không vẽ widget thì bỏ qua cho đỡ tốn pin và mạng
        val nationalUpdated = try {
            updateWidgets && NationalTemps.sync(context, AppPrefs.getWeatherModel(context))
        } catch (_: Throwable) {
            false
        }

        if (payload != null) {
            if (locDetailChanged) AppPrefs.setLocationDetail(context, payload.cache.locationName, locDetail)
            AppPrefs.saveWeather(context, payload.cache)
            saveSevenDaysToPrefs(context, payload.dailyItems)
            if (payload.hourlyJson != "[]") {
                AppTz.saveWeatherTz(context, payload.tzId)
                AppPrefs.saveHourlyForecastJson(context, payload.hourlyJson)
            }
            if (updateWidgets) WidgetHub.updateAllWidgets(context)
            payload.cache
        } else {
            if (nationalUpdated) WidgetHub.updateAllWidgets(context)
            currentCache
        }
    }

    suspend fun fetchForecastDays(context: Context, days: Int = 8): List<DailyForecastItem> =
        withContext(Dispatchers.IO) {
            val cached = AppPrefs.getWeather(context)
            val safeDays = days.coerceIn(1, 14)
            fetchCombinedForecast(
                lat = cached.latitude,
                lon = cached.longitude,
                locationName = cached.locationName,
                forecastDays = safeDays,
                modelId = AppPrefs.getWeatherModel(context)
            )?.dailyItems ?: emptyList()
        }

    @SuppressLint("MissingPermission")
    private suspend fun getBestDeviceLocation(context: Context): Location? {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return null

        val client = LocationServices.getFusedLocationProviderClient(context)

        val currentLoc = withTimeoutOrNull(8000L) {
            val cts = CancellationTokenSource()
            suspendCancellableCoroutine<Location?> { cont ->
                cont.invokeOnCancellation { cts.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        }
        if (currentLoc != null) return currentLoc

        return suspendCancellableCoroutine<Location?> { cont ->
            client.lastLocation
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }

    /**
     * Geocoder của máy (cần Google backend) hay trả rỗng/lỗi trên máy thiếu dịch vụ Google hoặc mạng chập chờn
     * -> trước đây ra tên là tọa độ. Giờ thử Geocoder trước, không được thì hỏi OpenStreetMap.
     */
    private fun resolveLocationName(context: Context, lat: Double, lon: Double): ResolvedLocation? =
        resolveViaGeocoder(context, lat, lon) ?: resolveViaOsm(lat, lon)

    private fun resolveViaOsm(lat: Double, lon: Double): ResolvedLocation? {
        return try {
            val root = requestNominatim(lat, lon) ?: return null
            val addr = root.optJSONObject("address") ?: return null
            val cands = mutableListOf<String>()
            val keys = addr.keys()
            while (keys.hasNext()) {
                addr.optString(keys.next(), "").trim().takeIf { it.isNotEmpty() }?.let { cands.add(it) }
            }
            root.optString("display_name", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                .let { cands.addAll(it) }
            val ward = cands.firstNotNullOfOrNull { c ->
                val m = WARD_REGEX.matchEntire(c) ?: return@firstNotNullOfOrNull null
                val prefix = when (m.groupValues[1].lowercase()) {
                    "phường", "p." -> "Phường"
                    "xã", "x." -> "Xã"
                    else -> "Đặc khu"
                }
                "$prefix ${m.groupValues[2].trim()}"
            }
            val area = ward ?: listOf("village", "suburb", "town", "city_district", "municipality", "county")
                .mapNotNull { addr.optString(it, "").trim().takeIf { v -> v.isNotEmpty() } }
                .firstOrNull()
            val province = listOf("city", "state", "province")
                .mapNotNull { addr.optString(it, "").trim().takeIf { v -> v.isNotEmpty() } }
                .firstOrNull()
                ?.replace(Regex("^(Tỉnh|Thành phố)\\s+", RegexOption.IGNORE_CASE), "")
            val short = listOfNotNull(area, province).distinct().joinToString(", ")
            if (short.isBlank()) null else ResolvedLocation(short, short)
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveViaGeocoder(context: Context, lat: Double, lon: Double): ResolvedLocation? {
        return try {
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val addresses = geocoder.getFromLocation(lat, lon, 5)
            val addr = addresses?.firstOrNull() ?: return null

            // TP.HCM: hiển thị theo phường/xã (đơn vị hành chính mới) -> "Phường Bến Nghé, TP. HCM"
            val hcm = addresses.any { isHcmAddress(it) }
            if (hcm) {
                // Tên ngắn (widget, chip) của TP.HCM luôn là "Phường/Xã X, TP. HCM", không bao giờ là khu phố hay đường.
                // Geocoder không có phường/xã thì hỏi thêm OpenStreetMap.
                // Geocoder của máy có thể còn trả phường cũ đánh số (đã bỏ từ 1/7/2025):
                // hỏi OpenStreetMap trước, Geocoder chỉ để dự phòng, và không nhận phường đánh số.
                val ward = fetchOsmPlace(lat, lon, "", "")?.wardFull?.takeUnless { isOldHcmWard(it) }
                    ?: addresses.firstNotNullOfOrNull { a -> hcmWardOf(a)?.takeUnless { isOldHcmWard(it) } }
                if (ward != null) {
                    val short = "$ward, TP. HCM"
                    val detail = withoutOldHcmWard(buildDetail(addr))
                    return ResolvedLocation(short, ensureWard(detail, short))
                }
                return ResolvedLocation("TP. HCM", "TP. HCM")
            }

            val subAdmin = addr.subAdminArea
            val admin = addr.adminArea
            val locality = addr.locality
            val short = listOfNotNull(
                locality?.takeIf { it.isNotBlank() },
                subAdmin?.takeIf { it.isNotBlank() && it != locality },
                admin?.takeIf { it.isNotBlank() }
            ).take(2).joinToString(", ").ifBlank { addr.featureName }
            if (short.isNullOrBlank()) null
            else ResolvedLocation(short, ensureWard(buildDetail(addr), short))
        } catch (_: Exception) {
            null
        }
    }

    /** Phường đánh số ("Phường 13", "P.5") của TP.HCM trước ngày 1/7/2025. */
    private fun isOldHcmWard(name: String): Boolean =
        Regex("^(phường|p\\.)\\s*\\d+$", RegexOption.IGNORE_CASE).matches(name.trim())

    private fun withoutOldHcmWard(detail: String): String =
        detail.split(",").map { it.trim() }
            .filter { it.isNotEmpty() && !isOldHcmWard(it) }
            .joinToString(", ")

    private fun normalizeAreaName(raw: String): String =
        raw.trim().lowercase()
            .replace(Regex("^(xã|phường|thị trấn|đặc khu|thôn|ấp|bản|buôn|khu phố|tổ dân phố|khóm)\\s+"), "")

    /**
     * Hỏi OpenStreetMap (Nominatim) tên thôn/ấp/bản/khu phố tại tọa độ. Trả về null nếu không có
     * hoặc trùng với các phần đã có trong [existing] (ví dụ trùng tên xã).
     */
    private class OsmPlace(val sub: String?, val wardFull: String?)

    private val HAMLET_REGEX =
        Regex("^(thôn|ấp|bản|buôn|làng|xóm|khu phố|tổ dân phố|khóm|kp\\.?|tổ)\\s+.+$", RegexOption.IGNORE_CASE)

    /** Gọi Nominatim, thử tối đa 2 lần (máy chủ công cộng thỉnh thoảng chậm hoặc từ chối). null = lỗi mạng/máy chủ. */
    private fun requestNominatim(lat: Double, lon: Double): JSONObject? {
        val urlStr = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&addressdetails=1" +
            "&accept-language=vi&lat=${"%.6f".format(Locale.US, lat)}&lon=${"%.6f".format(Locale.US, lon)}"
        repeat(2) { attempt ->
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", "ThoiTietAmLich/1.0 (Android)")
                }
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    return JSONObject(body)
                }
                conn.disconnect()
            } catch (_: Exception) {
            }
            if (attempt == 0) try { Thread.sleep(900) } catch (_: InterruptedException) { }
        }
        return null
    }

    /**
     * Hỏi OpenStreetMap tên thôn/ấp/khu phố và tên đầy đủ "Xã X" / "Phường X".
     * Trả về null nếu lỗi mạng; trả về OsmPlace(null, null) nếu máy chủ trả lời nhưng không có dữ liệu.
     */
    private fun fetchOsmPlace(lat: Double, lon: Double, existing: String, wardShort: String): OsmPlace? {
        return try {
            val root = requestNominatim(lat, lon) ?: return null
            val addr = root.optJSONObject("address") ?: return OsmPlace(null, null)

            val have = existing.split(",").map { normalizeAreaName(it) }.toSet()

            // Mọi chuỗi tên trong kết quả: các trường địa chỉ + display_name
            val candidates = mutableListOf<String>()
            val keys = addr.keys()
            while (keys.hasNext()) {
                addr.optString(keys.next(), "").trim().takeIf { it.isNotEmpty() }?.let { candidates.add(it) }
            }
            root.optString("display_name", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                .let { candidates.addAll(it) }

            // Thôn / ấp / khu phố: ưu tiên các trường chuẩn, sau đó tìm tên bắt đầu bằng Thôn/Ấp/Bản/Khu phố... ở bất kỳ đâu
            val sub = listOf("hamlet", "isolated_dwelling", "neighbourhood", "quarter", "village")
                .mapNotNull { addr.optString(it, "").trim().takeIf { v -> v.isNotEmpty() } }
                .firstOrNull { normalizeAreaName(it) !in have }
                ?: candidates.firstOrNull { HAMLET_REGEX.matches(it) && normalizeAreaName(it) !in have }

            val wardKey = normalizeAreaName(wardShort)
            val wardFull = candidates.firstNotNullOfOrNull { c ->
                val m = WARD_REGEX.matchEntire(c) ?: return@firstNotNullOfOrNull null
                if (wardKey.isNotEmpty() && normalizeAreaName(c) != wardKey) return@firstNotNullOfOrNull null
                val prefix = when (m.groupValues[1].lowercase()) {
                    "phường", "p." -> "Phường"
                    "xã", "x." -> "Xã"
                    else -> "Đặc khu"
                }
                "$prefix ${m.groupValues[2].trim()}"
            }
            OsmPlace(sub, wardFull)
        } catch (_: Exception) {
            null
        }
    }

    // ---- Bộ nhớ đệm thôn/ấp theo vị trí: GPS nhích vài chục mét hoặc mạng chập chờn thì vẫn giữ tên thôn cũ ----
    private fun osmCache(context: Context) = context.getSharedPreferences("osm_subarea_cache_v2", Context.MODE_PRIVATE)

    private fun cacheNear(context: Context, lat: Double, lon: Double, maxMeters: Float, maxAgeMs: Long): OsmPlace? {
        val p = osmCache(context)
        if (!p.contains("lat")) return null
        val res = FloatArray(1)
        Location.distanceBetween(lat, lon, p.getString("lat", "0")!!.toDouble(), p.getString("lon", "0")!!.toDouble(), res)
        if (res[0] > maxMeters) return null
        if (System.currentTimeMillis() - p.getLong("ts", 0L) > maxAgeMs) return null
        val sub = p.getString("sub", "")?.takeIf { it.isNotEmpty() }
        val ward = p.getString("ward", "")?.takeIf { it.isNotEmpty() }
        return if (sub == null && ward == null) null else OsmPlace(sub, ward)
    }

    private fun cacheSave(context: Context, lat: Double, lon: Double, place: OsmPlace) {
        osmCache(context).edit()
            .putString("lat", lat.toString())
            .putString("lon", lon.toString())
            .putString("sub", place.sub.orEmpty())
            .putString("ward", place.wardFull.orEmpty())
            .putLong("ts", System.currentTimeMillis())
            .apply()
    }

    private fun lookupOsm(context: Context, lat: Double, lon: Double, existing: String, wardShort: String): OsmPlace? {
        // Cùng chỗ (trong 150 m, dưới 7 ngày) và ĐÃ có tên thôn: dùng luôn, đỡ gọi mạng.
        // Kết quả chưa có thôn thì không dùng để bỏ qua mạng (vẫn hỏi lại).
        cacheNear(context, lat, lon, 150f, 7L * 24 * 3600 * 1000)?.takeIf { it.sub != null }?.let { return it }
        val fresh = fetchOsmPlace(lat, lon, existing, wardShort)
        // Lỗi mạng: dùng kết quả cũ nếu còn gần (1 km)
        if (fresh == null) return cacheNear(context, lat, lon, 1000f, Long.MAX_VALUE)?.takeIf { it.sub != null }
        if (fresh.sub != null) {
            cacheSave(context, lat, lon, fresh)
            return fresh
        }
        // Máy chủ trả lời nhưng không có thôn: nếu đang rất gần chỗ đã biết thôn (250 m) thì giữ kết quả cũ
        val old = cacheNear(context, lat, lon, 250f, Long.MAX_VALUE)?.takeIf { it.sub != null }
        return if (old != null) OsmPlace(old.sub, fresh.wardFull ?: old.wardFull) else fresh
    }

    /**
     * Đảm bảo địa chỉ chi tiết luôn có phường/xã (phần đầu của tên ngắn, ví dụ "Phường Bến Nghé").
     * Geocoder đôi khi bỏ mất phường/xã hoặc trả tên không có chữ "Phường"/"Xã": khi đó thay bằng tên đầy đủ.
     */
    private fun ensureWard(detail: String, shortName: String): String {
        val ward = shortName.substringBefore(",").trim()
        if (detail.isBlank()) return shortName
        if (ward.isEmpty()) return detail
        val parts = detail.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val key = normalizeAreaName(ward)
        val at = parts.indexOfFirst { normalizeAreaName(it) == key }
        if (at >= 0) {
            parts[at] = ward
        } else {
            // chèn ngay trước tên tỉnh/thành (phần cuối) nếu có nhiều hơn 1 phần
            parts.add(if (parts.size >= 2) parts.size - 1 else parts.size, ward)
        }
        return parts.joinToString(", ")
    }

    private class ResolvedLocation(val name: String, val detail: String)

    /**
     * Địa chỉ chi tiết cho khung "Xem trước widget", ví dụ "Thôn 1, Nghị Đức, Lâm Đồng".
     * Bỏ tên nước, mã bưu điện, plus code và tên quận/huyện/thị xã cũ (đã bỏ từ 1/7/2025).
     */
    private fun buildDetail(addr: android.location.Address): String {
        val line = addr.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: return ""
        val raw = line.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val plusCode = Regex("^[A-Z0-9]{4,}\\+[A-Z0-9]*.*$")
        val kept = raw.filterIndexed { i, part ->
            val n = part.lowercase().replace(" ", "")
            when {
                n == "việtnam" || n == "vietnam" -> false
                part.all { it.isDigit() } -> false
                plusCode.matches(part) -> false
                Regex("^(quận|huyện|thịxã|tx\\.)", RegexOption.IGNORE_CASE).containsMatchIn(n) -> false
                // "Thành phố X" cấp huyện đã bỏ; chỉ giữ khi là cấp tỉnh (thành phần cuối trước tên nước)
                n.startsWith("thànhphố") && i < raw.size - 2 -> false
                else -> true
            }
        }.map {
            if (it.lowercase().replace(" ", "").let { n -> n == "thànhphốhồchíminh" || n == "hồchíminh" }) "TP. HCM" else it
        }
        val deduped = mutableListOf<String>()
        for (k in kept) if (deduped.lastOrNull() != k) deduped.add(k)
        return deduped.joinToString(", ")
    }

    private val WARD_REGEX = Regex("^(phường|p\\.|xã|x\\.|đặc khu)\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val OLD_DISTRICT_REGEX =
        Regex("^(quận|q\\.|huyện|h\\.|thị xã|tx\\.|thành phố|tp\\.?)\\s*", RegexOption.IGNORE_CASE)

    private fun addressParts(addr: android.location.Address): List<String> {
        val out = mutableListOf<String>()
        listOf(addr.subLocality, addr.locality, addr.subAdminArea, addr.adminArea).forEach {
            if (!it.isNullOrBlank()) out.add(it.trim())
        }
        for (i in 0..addr.maxAddressLineIndex) {
            addr.getAddressLine(i)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.let { out.addAll(it) }
        }
        return out
    }

    private fun isHcmAddress(addr: android.location.Address): Boolean =
        addressParts(addr).any {
            val n = it.lowercase()
            n.contains("hồ chí minh") || n.contains("ho chi minh") || n.contains("sài gòn") || n.contains("saigon")
        }

    /** Tìm tên phường/xã trong kết quả geocoder; trả về dạng chuẩn "Phường X" / "Xã X". */
    private fun hcmWardOf(addr: android.location.Address): String? {
        val parts = addressParts(addr)
        // Ưu tiên thành phần có tiền tố Phường / Xã / Đặc khu
        for (p in parts) {
            val m = WARD_REGEX.matchEntire(p) ?: continue
            val name = m.groupValues[2].trim()
            if (name.isEmpty()) continue
            val prefix = when (m.groupValues[1].lowercase()) {
                "phường", "p." -> "Phường"
                "xã", "x." -> "Xã"
                else -> "Đặc khu"
            }
            return "$prefix $name"
        }
        // Dự phòng: subLocality không có tiền tố (và không phải tên quận/huyện cũ) -> coi là phường
        val sub = addr.subLocality?.trim().orEmpty()
        val notWard = Regex("^(khu phố|kp\\.?|khu vực|khu|tổ|ấp|thôn|khóm|đường|hẻm|ngõ|phố)\\b", RegexOption.IGNORE_CASE)
        if (sub.isNotEmpty() && !OLD_DISTRICT_REGEX.containsMatchIn(sub) && !notWard.containsMatchIn(sub) &&
            !sub.lowercase().contains("hồ chí minh")
        ) {
            return "Phường $sub"
        }
        return null
    }

    /** % mưa cao nhất mỗi ngày, tính từ hourly.precipitation_probability (theo thứ tự ngày của daily.time). -1 = không có. */
    private fun rainMaxFromHourly(daily: JSONObject?, hourly: JSONObject?): List<Int> {
        val days = daily?.optJSONArray("time") ?: return emptyList()
        val hTimes = hourly?.optJSONArray("time")
        val hPops = hourly?.optJSONArray("precipitation_probability")
        val out = MutableList(days.length()) { -1 }
        if (hTimes == null || hPops == null) return out
        val dayIndex = HashMap<String, Int>()
        for (i in 0 until days.length()) dayIndex[days.optString(i, "")] = i
        for (h in 0 until minOf(hTimes.length(), hPops.length())) {
            if (hPops.isNull(h)) continue
            val idx = dayIndex[hTimes.optString(h, "").take(10)] ?: continue
            out[idx] = maxOf(out[idx], hPops.optInt(h, -1))
        }
        return out
    }

    /** Chỉ xin % mưa theo ngày ở chế độ Tự động (không chọn mô hình). Lỗi / không có -> danh sách toàn -1. */
    private fun fetchAutoDailyRain(lat: Double, lon: Double, days: Int): List<Int> {
        return try {
            val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&daily=precipitation_probability_max&timezone=auto&forecast_days=$days"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return emptyList()
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONObject("daily")?.optJSONArray("precipitation_probability_max")
                ?: return emptyList()
            List(arr.length()) { if (arr.isNull(it)) -1 else arr.optInt(it, -1) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDailyForecastItems(daily: JSONObject?): List<DailyForecastItem> {
        if (daily == null) return emptyList()
        val times = daily.optJSONArray("time") ?: return emptyList()
        val codes = daily.optJSONArray("weather_code")
        val maxArr = daily.optJSONArray("temperature_2m_max")
        val minArr = daily.optJSONArray("temperature_2m_min")
        val rainArr = daily.optJSONArray("precipitation_probability_max")

        val vnTz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = vnTz }
        val dayFmt = SimpleDateFormat("EEE", Locale("vi", "VN")).apply { timeZone = vnTz }
        val dateFmt = SimpleDateFormat("dd/MM", Locale.US).apply { timeZone = vnTz }

        val out = mutableListOf<DailyForecastItem>()
        for (i in 0 until times.length()) {
            val dateStr = times.optString(i, "")
            if (dateStr.isEmpty()) continue
            val dateObj = parser.parse(dateStr)
            val code = codes?.optInt(i, 0) ?: 0
            val maxVal = maxArr?.optDouble(i, Double.NaN) ?: Double.NaN
            val minVal = minArr?.optDouble(i, Double.NaN) ?: Double.NaN
            val maxStr = if (maxVal.isNaN()) "--°" else "${maxVal.roundToInt()}°"
            val minStr = if (minVal.isNaN()) "--°" else "${minVal.roundToInt()}°"
            val dayLbl = if (i == 0) {
                "Hôm nay"
            } else {
                dateObj?.let { dayFmt.format(it) } ?: "Ngày ${i + 1}"
            }
            val dateLbl = dateObj?.let { dateFmt.format(it) } ?: dateStr
            out.add(
                DailyForecastItem(
                    dayLabel = dayLbl,
                    dateLabel = dateLbl,
                    weatherCode = code,
                    maxTemp = maxStr,
                    minTemp = minStr,
                    description = describeWeatherCode(code),
                    rainChance = rainArr?.let { if (it.isNull(i)) -1 else it.optInt(i, -1) } ?: -1
                )
            )
        }
        return out
    }

    /**
     * Lấy dự báo theo nguồn người dùng chọn. Nếu nguồn đó lỗi hoặc không có dữ liệu cho vị trí này
     * thì tự quay về chế độ Tự động để app không bị trống thời tiết.
     */
    private fun fetchCombinedForecast(
        lat: Double,
        lon: Double,
        locationName: String,
        forecastDays: Int,
        modelId: String = ""
    ): CombinedForecastPayload? {
        if (modelId.isNotEmpty()) {
            fetchForecastOnce(lat, lon, locationName, forecastDays, modelId)?.let { return it }
        }
        return fetchForecastOnce(lat, lon, locationName, forecastDays, "")
    }

    private fun fetchForecastOnce(
        lat: Double,
        lon: Double,
        locationName: String,
        forecastDays: Int,
        modelId: String
    ): CombinedForecastPayload? {
        return try {
            val safeDays = forecastDays.coerceIn(2, 14)
            val urlStr =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                    "&hourly=temperature_2m,weather_code,precipitation_probability,precipitation,uv_index" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&timezone=auto&forecast_days=$safeDays" +
                    (if (modelId.isNotEmpty()) "&models=$modelId" else "")

            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
            }

            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return null
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val current = root.optJSONObject("current") ?: return null
            // Mô hình được chọn không có dữ liệu hiện tại cho vị trí này -> trả null để quay về Tự động
            if (modelId.isNotEmpty() &&
                (current.isNull("temperature_2m") || current.isNull("weather_code"))
            ) return null
            val daily = root.optJSONObject("daily")
            val hourly = root.optJSONObject("hourly")

            val tempNow = current.optDouble("temperature_2m", Double.NaN)
            val humidityNow = current.optInt("relative_humidity_2m", -1)
            val windNow = current.optDouble("wind_speed_10m", Double.NaN)
            val wCode = current.optInt("weather_code", 0)

            var dailyItems = parseDailyForecastItems(daily)
            // Một số nguồn/mô hình không có "xác suất mưa theo ngày" (trả về null). Khi đó thử lấy từ hourly cùng nguồn,
            // vẫn không có thì hỏi thêm chế độ Tự động chỉ riêng % mưa. Không có thì để -1 (widget tự ẩn dòng mưa).
            if (dailyItems.isNotEmpty() && dailyItems.all { it.rainChance < 0 }) {
                var rains = rainMaxFromHourly(daily, hourly)
                if (rains.all { it < 0 }) rains = fetchAutoDailyRain(lat, lon, safeDays)
                if (rains.any { it >= 0 }) {
                    dailyItems = dailyItems.mapIndexed { idx, it -> it.copy(rainChance = rains.getOrElse(idx) { -1 }) }
                }
            }
            val maxToday = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, Double.NaN) ?: Double.NaN
            val minToday = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, Double.NaN) ?: Double.NaN

            // Múi giờ của địa điểm (nguồn dự báo trả về khi xin timezone=auto). Địa điểm ở VN -> +7 như cũ.
            val tzId = AppTz.normalizeId(root.optString("timezone", ""))
            val slots = extractNextFourHours(hourly, AppTz.fromIdOrNull(tzId) ?: AppTz.vn())

            val cache = WeatherCache(
                locationName = locationName,
                latitude = lat,
                longitude = lon,
                currentTemp = if (tempNow.isNaN()) "--°C" else "${tempNow.roundToInt()}°C",
                maxTemp = if (maxToday.isNaN()) "--°" else "${maxToday.roundToInt()}°",
                minTemp = if (minToday.isNaN()) "--°" else "${minToday.roundToInt()}°",
                description = describeWeatherCode(wCode),
                humidity = if (humidityNow >= 0) "$humidityNow%" else "--%",
                windSpeed = if (windNow.isNaN()) "--km/h" else "${windNow.roundToInt()}km/h",
                weatherCode = wCode,
                hour1 = slots.getOrElse(0) { "--:-- --°" },
                hour2 = slots.getOrElse(1) { "--:-- --°" },
                hour3 = slots.getOrElse(2) { "--:-- --°" },
                hour4 = slots.getOrElse(3) { "--:-- --°" },
                lastUpdated = System.currentTimeMillis()
            )

            CombinedForecastPayload(
                cache = cache,
                dailyItems = dailyItems,
                hourlyJson = buildHourlyJson(hourly),
                tzId = tzId
            )
        } catch (_: Exception) {
            null
        }
    }

    /** Rút gọn dự báo theo giờ (48 giờ đầu) thành JSON để tính cảnh báo thời tiết. */
    private fun buildHourlyJson(hourly: JSONObject?): String {
        if (hourly == null) return "[]"
        val times = hourly.optJSONArray("time") ?: return "[]"
        val temps = hourly.optJSONArray("temperature_2m")
        val codes = hourly.optJSONArray("weather_code")
        val pops = hourly.optJSONArray("precipitation_probability")
        val precs = hourly.optJSONArray("precipitation")
        val uvs = hourly.optJSONArray("uv_index")
        val out = JSONArray()
        for (i in 0 until minOf(times.length(), 48)) {
            val o = JSONObject()
            o.put("t", times.optString(i, ""))
            val temp = temps?.optDouble(i, Double.NaN) ?: Double.NaN
            if (!temp.isNaN()) o.put("temp", temp)
            o.put("code", codes?.optInt(i, 0) ?: 0)
            o.put("pop", pops?.optInt(i, 0) ?: 0)
            val pr = precs?.optDouble(i, 0.0) ?: 0.0
            o.put("pr", if (pr.isNaN()) 0.0 else pr)
            val uv = uvs?.optDouble(i, 0.0) ?: 0.0
            o.put("uv", if (uv.isNaN()) 0.0 else uv)
            out.put(o)
        }
        return out.toString()
    }

    private fun extractNextFourHours(hourly: JSONObject?, tz: TimeZone): List<String> {
        if (hourly == null) return emptyList()
        val times: JSONArray = hourly.optJSONArray("time") ?: return emptyList()
        val temps: JSONArray = hourly.optJSONArray("temperature_2m") ?: return emptyList()

        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US).apply {
            timeZone = tz
        }
        val nowSlot = fmt.format(Date())

        var startIndex = 0
        for (i in 0 until times.length()) {
            val t = times.optString(i, "")
            if (t >= nowSlot) {
                startIndex = i
                break
            }
        }

        val result = mutableListOf<String>()
        var idx = startIndex
        while (idx < times.length() && result.size < 4) {
            val tStr = times.optString(idx, "")
            val tempVal = temps.optDouble(idx, Double.NaN)
            val hhMm = if (tStr.length >= 16) tStr.substring(11, 16) else "--:--"
            val tempText = if (tempVal.isNaN()) "--°" else "${tempVal.roundToInt()}°"
            result.add("$hhMm $tempText")
            idx += 2
        }
        return result
    }

    fun describeWeatherCode(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Ít mây"
        2 -> "Mây rải rác"
        3 -> "Nhiều mây"
        45, 48 -> "Có sương mù"
        51, 53, 55 -> "Mưa phùn"
        56, 57 -> "Mưa phùn lạnh"
        61, 63, 65 -> "Có mưa"
        66, 67 -> "Mưa lạnh"
        71, 73, 75, 77 -> "Tuyết / Mưa đá"
        80, 81, 82 -> "Mưa rào"
        85, 86 -> "Mưa rào tuyết"
        95 -> "Có dông"
        96, 99 -> "Dông kèm mưa đá"
        else -> "Thời tiết ổn định"
    }

    fun scheduleTwoHourlySync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(1, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "weather_two_hourly_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class WeatherSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        WeatherService.syncWeather(applicationContext, refreshLocation = false)
        BirthdayHelper.runDailyBackgroundReminders(applicationContext)
        // Dữ liệu vừa được làm mới -> gửi cảnh báo thời tiết buổi sáng (nếu đang bật)
        WeatherAlertHelper.notifyAlertsOncePerDay(applicationContext)
        // Tự động sao lưu 7 ngày/lần (nếu người dùng đã tích chọn)
        try {
            AutoBackupHelper.runIfDue(applicationContext)
        } catch (_: Exception) {
        }
        return Result.success()
    }
}
