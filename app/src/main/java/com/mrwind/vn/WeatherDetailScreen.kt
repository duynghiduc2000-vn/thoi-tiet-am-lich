package com.mrwind.vn

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

private data class City(val name: String, val lat: Double, val lon: Double)
private class Detail(val forecast: JSONObject, val aqi: Int?)

private fun prefs(c: Context) = c.getSharedPreferences("weather_cities", Context.MODE_PRIVATE)

private fun loadCities(c: Context): List<City> = try {
    val a = JSONArray(prefs(c).getString("list", "[]"))
    List(a.length()) { a.getJSONObject(it).let { o -> City(o.getString("n"), o.getDouble("a"), o.getDouble("o")) } }
} catch (_: Exception) { emptyList() }

private fun saveCities(c: Context, list: List<City>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("n", it.name).put("a", it.lat).put("o", it.lon)) }
    prefs(c).edit().putString("list", a.toString()).apply()
}

private fun getJson(url: String): JSONObject {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10000
    conn.readTimeout = 10000
    return try { JSONObject(conn.inputStream.bufferedReader().use { it.readText() }) } finally { conn.disconnect() }
}

private fun fetchDetail(city: City, model: String): Detail {
    val at = "latitude=${city.lat}&longitude=${city.lon}&timezone=auto"
    val f = getJson(
        "https://api.open-meteo.com/v1/forecast?$at&forecast_days=5" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,surface_pressure" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,uv_index" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
            (if (model.isNotEmpty()) "&models=$model" else "")
    )
    if (model.isNotEmpty()) try {
        val auto = getJson("https://api.open-meteo.com/v1/forecast?$at&forecast_days=5&hourly=precipitation_probability")
        f.getJSONObject("hourly").put("precipitation_probability", auto.getJSONObject("hourly").getJSONArray("precipitation_probability"))
    } catch (_: Exception) { }
    val aqi = try {
        getJson("https://air-quality-api.open-meteo.com/v1/air-quality?$at&current=us_aqi")
            .getJSONObject("current").optDouble("us_aqi").takeIf { !it.isNaN() }?.roundToInt()
    } catch (_: Exception) { null }
    return Detail(f, aqi)
}

private fun JSONObject.num(key: String): String = optDouble(key).let { if (it.isNaN()) "--" else it.roundToInt().toString() }
private fun JSONArray.num(i: Int): String = optDouble(i).let { if (it.isNaN()) "--" else it.roundToInt().toString() }
private fun icon(code: Int) = when (code) {
    0 -> "☀️"; 1, 2 -> "⛅"; 3 -> "☁️"; 45, 48 -> "🌫️"
    in 51..67, in 80..82 -> "🌧️"; in 95..99 -> "⛈️"; else -> "❄️"
}
private fun windName(deg: Double) =
    listOf("Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc")[((deg + 22.5) / 45).toInt() % 8]

private class Look(val palette: AdaptivePalette, val accent: Color)
private val LocalLook = staticCompositionLocalOf<Look> { error("no look") }

/** Vẽ ngay trong lớp gốc của app (không dùng Dialog) nên tràn kín cả thanh trạng thái và thanh điều hướng. */
@Composable
internal fun WeatherDetailScreen(
    weather: WeatherCache,
    hereName: String,
    palette: AdaptivePalette,
    accentColor: Color,
    background: @Composable () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val here = City(hereName, weather.latitude, weather.longitude)
    var city by remember { mutableStateOf(here) }
    var managing by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var failed by remember { mutableStateOf(false) }

    BackHandler { if (managing) managing = false else onDismiss() }
    LaunchedEffect(city, reload) {
        detail = null
        failed = false
        detail = withContext(Dispatchers.IO) {
            try { fetchDetail(city, AppPrefs.getWeatherModel(context)) } catch (_: Exception) { null }
        }
        failed = detail == null
    }

    Box(
        Modifier.fillMaxSize().background(palette.screenBg).background(palette.screenBrush)
            .pointerInput(Unit) { detectTapGestures { } } // không cho chạm xuyên xuống trang dưới
    ) {
        background()
        CompositionLocalProvider(LocalContentColor provides palette.textPrimary, LocalLook provides Look(palette, accentColor)) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 14.dp)) {
                if (managing) {
                    CityManager(here, onClose = { managing = false }) { city = it; managing = false }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        // Tiêu đề đứng yên, chỉ nội dung bên dưới cuộn
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(city.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, color = palette.accentText(accentColor), modifier = Modifier.weight(1f).padding(end = 10.dp))
                            RoundButton("✕", onDismiss)
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val d = detail
                            if (d != null) DetailBody(d)
                            else if (failed) TextButton(onClick = { reload++ }) { Text("Không tải được. Chạm để thử lại", color = palette.textPrimary) }
                            else CircularProgressIndicator(color = accentColor, modifier = Modifier.align(Alignment.CenterHorizontally))
                            Spacer(Modifier.height(4.dp))
                        }
                        // Hai nút nằm thành hàng riêng ở đáy, không đè lên nội dung
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            RoundButton("☰") { managing = true }
                            RoundButton("+") { managing = true }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundButton(label: String, onClick: () -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier.size(48.dp).glassSurface(look.palette, look.accent, 16.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 22.sp, color = look.palette.accentText(look.accent)) }
}

@Composable
private fun InfoCard(title: String, modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    Column(modifier.glassSurface(look.palette, look.accent, 24.dp).padding(16.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = look.palette.accentText(look.accent))
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun DetailBody(d: Detail) {
    val now = d.forecast.getJSONObject("current")
    val daily = d.forecast.getJSONObject("daily")
    val hourly = d.forecast.getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val hourKey = now.getString("time").take(13)
    val start = (0 until times.length()).firstOrNull { times.getString(it).startsWith(hourKey) } ?: 0
    val max = daily.getJSONArray("temperature_2m_max")
    val min = daily.getJSONArray("temperature_2m_min")

    Column(Modifier.padding(12.dp)) {
        Text("${now.num("temperature_2m")}°", fontSize = 72.sp, lineHeight = 80.sp, fontWeight = FontWeight.ExtraBold)
        Text("${WeatherService.describeWeatherCode(now.optInt("weather_code"))}  ${max.num(0)}°/${min.num(0)}°", fontSize = 17.sp)
        d.aqi?.let { Text("AQI $it", Modifier.padding(top = 8.dp).clip(CircleShape).background(LocalLook.current.palette.subtleBg).padding(14.dp, 6.dp), fontSize = 13.sp) }
    }
    InfoCard("Dự báo 5 ngày") {
        val dates = daily.getJSONArray("time")
        for (i in 0 until dates.length()) {
            val date = dates.getString(i)
            val label = when (i) { 0 -> "Hôm nay"; 1 -> "Ngày mai"; else -> "${date.substring(8, 10)}/${date.substring(5, 7)}" }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(label, Modifier.weight(1f))
                Text(icon(daily.getJSONArray("weather_code").optInt(i)), Modifier.weight(1f))
                Text("${min.num(i)}°  /  ${max.num(i)}°", fontWeight = FontWeight.Bold)
            }
        }
    }
    InfoCard("Dự báo 24 giờ") {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (i in start until minOf(start + 24, times.length())) {
                Column(Modifier.width(66.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (i == start) "Bây giờ" else times.getString(i).substring(11, 16), fontSize = 12.sp)
                    Text("${hourly.getJSONArray("temperature_2m").num(i)}°", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(icon(hourly.getJSONArray("weather_code").optInt(i)), fontSize = 22.sp)
                    Text("💧${hourly.getJSONArray("precipitation_probability").num(i)}%", fontSize = 11.sp)
                    Text("${hourly.getJSONArray("wind_speed_10m").num(i)} km/h", fontSize = 11.sp)
                }
            }
        }
    }
    val tiles = listOf(
        "UV" to hourly.getJSONArray("uv_index").num(start),
        "Độ ẩm" to "${now.num("relative_humidity_2m")}%",
        "Cảm giác như" to "${now.num("apparent_temperature")}°",
        "Gió ${windName(now.optDouble("wind_direction_10m", 0.0))}" to "${now.num("wind_speed_10m")} km/h",
        "Bình minh" to daily.getJSONArray("sunrise").optString(0).takeLast(5),
        "Hoàng hôn" to daily.getJSONArray("sunset").optString(0).takeLast(5),
        "Áp suất" to "${now.num("surface_pressure")} hPa"
    )
    tiles.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (t, v) -> InfoCard(t, Modifier.weight(1f)) { Text(v, fontSize = 26.sp) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CityManager(here: City, onClose: () -> Unit, onPick: (City) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cities by remember { mutableStateOf(loadCities(context)) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>?>(null) }

    fun search() = scope.launch {
        results = WeatherService.searchLocationsByName(query).map { City(it.displayName, it.lat, it.lon) }
    }
    fun update(list: List<City>) { cities = list; saveCities(context, list) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton("✕", onClose)
            Text("Quản lý thành phố", Modifier.padding(start = 16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; results = null },
                placeholder = { Text("Nhập vị trí") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LocalContentColor.current, unfocusedTextColor = LocalContentColor.current),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { search() }) { Text("Tìm", color = LocalContentColor.current) }
        }
        results?.let { found ->
            if (found.isEmpty()) Text("Không tìm thấy. Thử tên khác hoặc kiểm tra mạng.")
            found.forEach { c ->
                CityRow("＋ ${c.name}", { update((cities + c).distinct()); onPick(c) })
            }
        }
        Text("Vị trí hiện tại", fontSize = 13.sp)
        CityRow(here.name, { onPick(here) })
        if (cities.isNotEmpty()) Text("Đã thêm", fontSize = 13.sp)
        cities.forEach { c -> CityRow(c.name, { onPick(c) }) { update(cities - c) } }
    }
}

@Composable
private fun CityRow(name: String, onClick: () -> Unit, onDelete: (() -> Unit)? = null) {
    val look = LocalLook.current
    Row(
        Modifier.fillMaxWidth().glassSurface(look.palette, look.accent, 20.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
        if (onDelete != null) Text("🗑", Modifier.clickable(onClick = onDelete).padding(8.dp))
    }
}
