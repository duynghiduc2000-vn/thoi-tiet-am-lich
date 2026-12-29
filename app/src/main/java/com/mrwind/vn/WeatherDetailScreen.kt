package com.mrwind.vn

import android.content.Context
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import java.util.TimeZone
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,pressure_msl" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,uv_index,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
            (if (model.isNotEmpty()) "&models=$model" else "")
    )
    if (model.isNotEmpty()) try {
        val auto = getJson("https://api.open-meteo.com/v1/forecast?$at&forecast_days=5&hourly=precipitation_probability,uv_index")
        listOf("precipitation_probability", "uv_index").forEach { key ->
            f.getJSONObject("hourly").put(key, auto.getJSONObject("hourly").getJSONArray(key))
        }
    } catch (_: Exception) { }
    val aqi = try {
        getJson("https://air-quality-api.open-meteo.com/v1/air-quality?$at&current=us_aqi")
            .getJSONObject("current").optDouble("us_aqi").takeIf { !it.isNaN() }?.roundToInt()
    } catch (_: Exception) { null }
    return Detail(f, aqi)
}

private fun JSONObject.num(key: String): String = optDouble(key).let { if (it.isNaN()) "--" else it.roundToInt().toString() }
private fun JSONArray.num(i: Int): String = optDouble(i).let { if (it.isNaN()) "--" else it.roundToInt().toString() }
private fun icon(code: Int, day: Boolean = true) = when (code) {
    0 -> if (day) "☀️" else "🌙"; 1, 2 -> if (day) "⛅" else "☁️"; 3 -> "☁️"; 45, 48 -> "🌫️"
    in 51..67, in 80..82 -> "🌧️"; in 95..99 -> "⛈️"; else -> "❄️"
}
private fun windName(deg: Double) =
    listOf("Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc")[((deg + 22.5) / 45).toInt() % 8]

/** % mưa cao nhất trong các giờ của một ngày; null nếu không có số liệu. */
private fun rainMax(hourly: JSONObject, date: String): Int? {
    val t = hourly.getJSONArray("time")
    val p = hourly.getJSONArray("precipitation_probability")
    return (0 until t.length()).filter { t.getString(it).startsWith(date) }
        .map { p.optDouble(it) }.filter { !it.isNaN() }.maxOrNull()?.roundToInt()
}

private fun rainSummary(hourly: JSONObject, start: Int, dates: JSONArray): String? {
    val t = hourly.getJSONArray("time")
    val p = hourly.getJSONArray("precipitation_probability")
    val rest = (start until t.length())
        .filter { t.getString(it).startsWith(dates.getString(0)) && !p.optDouble(it).isNaN() }
    val wet = rest.firstOrNull { p.optDouble(it) >= 50 }
    val today = when {
        rest.isEmpty() -> null
        wet == start -> "Lúc này dễ có mưa, nhớ mang áo mưa."
        wet != null -> "Khoảng ${t.getString(wet).substring(11, 16)} hôm nay dễ có mưa, nhớ mang áo mưa."
        rest.any { p.optDouble(it) >= 30 } -> "Hôm nay có thể mưa rải rác."
        else -> "Từ giờ đến hết ngày ít khả năng mưa."
    }
    val tomorrow = if (dates.length() > 1) rainMax(hourly, dates.getString(1))?.let {
        when { it >= 50 -> "Ngày mai dễ có mưa."; it >= 30 -> "Ngày mai có thể mưa rải rác."; else -> "Ngày mai ít khả năng mưa." }
    } else null
    return listOfNotNull(today, tomorrow).joinToString(" ").ifEmpty { null }
}

/** Tối đa 3 câu, ưu tiên: dông, mưa, UV, nóng, không khí, so với ngày mai. Bình thường thì không nhắc. */
private fun daySummary(f: JSONObject, aqi: Int?, start: Int): String? {
    val now = f.getJSONObject("current")
    val daily = f.getJSONObject("daily")
    val hourly = f.getJSONObject("hourly")
    val t = hourly.getJSONArray("time")
    val dates = daily.getJSONArray("time")
    val rest = (start until t.length()).filter { t.getString(it).startsWith(dates.getString(0)) }
    fun hour(i: Int) = t.getString(i).substring(11, 16)
    val lines = mutableListOf<String>()

    val codes = hourly.getJSONArray("weather_code")
    rest.firstOrNull { codes.optInt(it) >= 95 }?.let {
        lines += if (it == start) "Đang có dông, hạn chế ở ngoài trời." else "Khoảng ${hour(it)} có thể có dông, hạn chế ở ngoài trời."
    }
    rainSummary(hourly, start, dates)?.let { lines += it }

    val uv = hourly.getJSONArray("uv_index")
    rest.firstOrNull { uv.optDouble(it, 0.0) >= 6 }?.let {
        lines += if (it == start) "UV đang cao, ra ngoài nhớ che chắn." else "Từ ${hour(it)} UV cao, ra ngoài nhớ che chắn."
    }
    val feels = now.optDouble("apparent_temperature")
    if (feels >= 35) lines += "Trời oi, cảm giác như ${feels.roundToInt()}°, nhớ uống đủ nước."
    if (aqi != null && aqi > 100) lines += "Không khí ${aqiLevel(aqi).lowercase()}, nên đeo khẩu trang."

    val max = daily.getJSONArray("temperature_2m_max")
    val diff = max.optDouble(1) - max.optDouble(0)
    if (!diff.isNaN() && kotlin.math.abs(diff) >= 3) {
        lines += "Mai ${if (diff > 0) "nóng" else "mát"} hơn hôm nay khoảng ${kotlin.math.abs(diff).roundToInt()}°."
    }
    return lines.take(3).joinToString("\n").ifEmpty { null }
}

private fun aqiLevel(v: Int) = when {
    v <= 50 -> "Tốt"; v <= 100 -> "Trung bình"; v <= 150 -> "Kém cho người nhạy cảm"
    v <= 200 -> "Xấu"; v <= 300 -> "Rất xấu"; else -> "Nguy hại"
}

/** Kính có lót nền mờ để chữ dễ đọc trên tranh nền. */
@Composable
private fun Modifier.glassChip(radius: Dp, dim: Float = 0.38f): Modifier {
    val look = LocalLook.current
    return clip(RoundedCornerShape(radius))
        .background(look.palette.cardBg.copy(alpha = dim))
        .glassSurface(look.palette, look.accent, radius)
}

private class Look(val palette: AdaptivePalette, val accent: Color)
private val LocalLook = staticCompositionLocalOf<Look> { error("no look") }

/** Vẽ ngay trong lớp gốc của app (không dùng Dialog) nên tràn kín cả thanh trạng thái và thanh điều hướng. */
@Composable
internal fun WeatherDetailScreen(
    weather: WeatherCache,
    hereName: String,
    palette: AdaptivePalette,
    accentColor: Color,
    background: @Composable (weatherCode: Int) -> Unit,
    onRefreshHere: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val here = City(hereName, weather.latitude, weather.longitude)
    var city by remember { mutableStateOf(here) }
    var managing by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var failed by remember { mutableStateOf(false) }
    var updatedAt by remember { mutableStateOf(0L) }

    BackHandler { if (managing) managing = false else onDismiss() }
    var showDays by remember { mutableStateOf(false) }
    LaunchedEffect(city, reload) {
        detail = null
        failed = false
        detail = withContext(Dispatchers.IO) {
            try { fetchDetail(city, AppPrefs.getWeatherModel(context)) } catch (_: Exception) { null }
        }
        failed = detail == null
        if (!failed) updatedAt = System.currentTimeMillis()
    }

    // Kéo xuống và giữ khoảng nửa giây thì tải lại, số cũ vẫn hiện trong lúc tải
    val scope = rememberCoroutineScope()
    var pull by remember { mutableStateOf(0f) }
    var refreshing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -pull)
                pull += used
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag || available.y <= 0f) return Offset.Zero
                pull = minOf(pull + available.y * 0.5f, threshold * 1.5f)
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                val wasPulled = pull > 0f
                pull = 0f // nhả tay
                return if (wasPulled) available else Velocity.Zero
            }
        }
    }
    val armed = pull >= threshold
    LaunchedEffect(armed) {
        if (!armed || refreshing) return@LaunchedEffect
        delay(500)
        val target = city
        refreshing = true
        // Chạy ở scope riêng để nhả tay không hủy việc tải
        scope.launch {
            if (target == here) onRefreshHere() // đồng bộ luôn thẻ Trang chủ và widget
            val fresh = withContext(Dispatchers.IO) {
                try { fetchDetail(target, AppPrefs.getWeatherModel(context)) } catch (_: Exception) { null }
            }
            if (fresh != null && city == target) {
                detail = fresh
                failed = false
                updatedAt = System.currentTimeMillis()
            }
            result = if (fresh != null) "Đã cập nhật thành công" else "Cập nhật thất bại"
            refreshing = false
            delay(1500)
            result = null
        }
    }
    val status = when {
        refreshing -> "Đang cập nhật…"
        result != null -> result
        pull <= 0f -> null
        System.currentTimeMillis() - updatedAt < 60_000 -> "Vừa cập nhật"
        else -> "Cập nhật lúc " + SimpleDateFormat("HH:mm", Locale.US).format(Date(updatedAt))
    }

    Box(
        Modifier.fillMaxSize().background(palette.screenBg).background(palette.screenBrush)
            .pointerInput(Unit) { detectTapGestures { } } // không cho chạm xuyên xuống trang dưới
    ) {
        background(detail?.forecast?.optJSONObject("current")?.optInt("weather_code") ?: weather.weatherCode)
        CompositionLocalProvider(LocalContentColor provides palette.textPrimary, LocalLook provides Look(palette, accentColor)) {
            Box(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 14.dp)) {
                if (managing) {
                    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                        CityManager(here, onClose = { managing = false }) { city = it; managing = false }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        // Tiêu đề đứng yên, chỉ nội dung bên dưới cuộn
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(city.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, color = palette.accentText(accentColor))
                                status?.let { Text(it, fontSize = 11.sp, color = palette.textSecondary) }
                            }
                            RoundButton("✕", onClick = onDismiss)
                        }
                        Column(Modifier.weight(1f).nestedScroll(connection).verticalScroll(rememberScrollState()).graphicsLayer { translationY = pull }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val d = detail
                            if (d != null) DetailBody(d) { showDays = true }
                            else if (failed) TextButton(onClick = { reload++ }) { Text("Không tải được. Chạm để thử lại", color = palette.textPrimary) }
                            else CircularProgressIndicator(color = accentColor, modifier = Modifier.align(Alignment.CenterHorizontally))
                            Spacer(Modifier.navigationBarsPadding().height(72.dp)) // cuộn hết vẫn không bị nút và thanh ngang che
                        }
                    }
                    // Nút danh sách lơ lửng trên nội dung
                    Box(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(bottom = 10.dp)) {
                        RoundButton("☰", dim = 0.65f) { managing = true }
                    }
                }
            }
        }
        if (showDays) {
            val code = detail?.forecast?.optJSONObject("current")?.optInt("weather_code") ?: weather.weatherCode
            CompositionLocalProvider(LocalContentColor provides palette.textPrimary, LocalLook provides Look(palette, accentColor)) {
                DaysPage(city, { background(code) }) { showDays = false }
            }
        }
    }
}

private class Days(val main: JSONObject, val extra: JSONObject)

private fun fetchDays(city: City, model: String): Days {
    val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
        "&timezone=auto&past_days=1&forecast_days=5"
    val main = getJson(url + "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
        (if (model.isNotEmpty()) "&models=$model" else ""))
    val extra = getJson(url + "&hourly=weather_code,precipitation_probability" +
        "&daily=wind_speed_10m_max,wind_direction_10m_dominant")
    return Days(main, extra)
}

private fun weekday(date: String): String {
    val c = java.util.Calendar.getInstance()
    c.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) ?: return ""
    val d = c.get(java.util.Calendar.DAY_OF_WEEK)
    return if (d == 1) "CN" else "Th $d"
}

/** Trang dự báo 5 ngày, phủ kín trang thời tiết và có nút Back riêng. */
@Composable
private fun DaysPage(city: City, backdrop: @Composable BoxScope.() -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    var days by remember { mutableStateOf<Days?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    BackHandler(onBack = onClose)
    LaunchedEffect(city, retry) {
        failed = false
        days = withContext(Dispatchers.IO) {
            try { fetchDays(city, AppPrefs.getWeatherModel(context)) } catch (_: Exception) { null }
        }
        failed = days == null
    }
    Box(
        Modifier.fillMaxSize().background(look.palette.screenBg).background(look.palette.screenBrush)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(start = 14.dp, top = 14.dp, end = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Dự báo 5 ngày", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    color = look.palette.accentText(look.accent))
                RoundButton("✕", onClick = onClose)
            }
            val d = days
            when {
                d != null -> DaysChart(d)
                failed -> Text("Không tải được. Chạm để thử lại.", Modifier.padding(top = 24.dp).clickable { retry++ })
                else -> Text("Đang tải…", Modifier.padding(top = 24.dp))
            }
        }
    }
}

@Composable
private fun DaysChart(d: Days) {
    val daily = d.main.getJSONObject("daily")
    val wind = d.extra.getJSONObject("daily")
    val hourly = d.extra.getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val dates = daily.getJSONArray("time")
    val max = daily.getJSONArray("temperature_2m_max")
    val min = daily.getJSONArray("temperature_2m_min")
    val count = dates.length()
    val top = (0 until count).map { max.optDouble(it) }.filter { !it.isNaN() }.maxOrNull() ?: 40.0
    val bottom = (0 until count).map { min.optDouble(it) }.filter { !it.isNaN() }.minOrNull() ?: 10.0
    fun y(t: Double) = (28 + (top - t) / (top - bottom).coerceAtLeast(1.0) * 72).toFloat()
    val column = 74.dp
    val header = 112.dp
    Box(
        Modifier.padding(top = 16.dp).fillMaxWidth().glassChip(22.dp, 0.55f)
            .horizontalScroll(rememberScrollState())
    ) {
        Row {
            for (i in 0 until count) {
                val date = dates.getString(i)
                // Cột 0 là hôm qua vì gọi với past_days=1
                val name = when (i) { 0 -> "Hôm qua"; 1 -> "Hôm nay"; 2 -> "Ngày mai"; else -> weekday(date) }
                val night = (0 until times.length()).firstOrNull { times.getString(it) == "${date}T22:00" }
                Column(
                    Modifier.width(column)
                        .background(if (i == 1) Color(0x26FFFFFF) else Color.Transparent, RoundedCornerShape(18.dp))
                        .alpha(if (i == 0) 0.5f else 1f).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(Modifier.height(header), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${date.substring(8, 10)}/${date.substring(5, 7)}", fontSize = 11.sp)
                        Text(icon(daily.getJSONArray("weather_code").optInt(i)), Modifier.padding(top = 6.dp), fontSize = 22.sp)
                        rainMax(hourly, date)?.let { Text("$it%", fontSize = 11.sp) }
                    }
                    Box(Modifier.fillMaxWidth().height(128.dp), contentAlignment = Alignment.TopCenter) {
                        if (!max.optDouble(i).isNaN()) Text("${max.num(i)}°", Modifier.offset(y = y(max.optDouble(i)).dp - 24.dp), fontWeight = FontWeight.Bold)
                        if (!min.optDouble(i).isNaN()) Text("${min.num(i)}°", Modifier.offset(y = y(min.optDouble(i)).dp + 5.dp), fontWeight = FontWeight.Bold)
                    }
                    Text(night?.let { icon(hourly.getJSONArray("weather_code").optInt(it), false) } ?: "", fontSize = 22.sp)
                    val speed = wind.getJSONArray("wind_speed_10m_max")
                    val from = wind.getJSONArray("wind_direction_10m_dominant").optDouble(i, 0.0).toFloat()
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("➤", Modifier.rotate(from + 90f), fontSize = 9.sp)
                        Text(" ${speed.num(i)} km/h", fontSize = 11.sp)
                    }
                }
            }
        }
        Canvas(Modifier.padding(top = header + 10.dp).width(column * count).height(128.dp)) {
            val step = column.toPx()
            fun line(values: JSONArray, color: Color) {
                val points = (0 until count).filter { !values.optDouble(it).isNaN() }
                    .map { Offset(step * it + step / 2, y(values.optDouble(it)).dp.toPx()) }
                if (points.isEmpty()) return
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    points.zipWithNext { a, b ->
                        val mid = (a.x + b.x) / 2
                        cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                    }
                }
                drawPath(path, color, style = Stroke(2.5.dp.toPx()))
                points.forEach { drawCircle(color, 3.5.dp.toPx(), it) }
            }
            line(max, Color(0xFFEF8657))
            line(min, Color(0xFFF1D66B))
        }
    }
}

@Composable
private fun RoundButton(label: String, dim: Float = 0.38f, onClick: () -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier.size(48.dp).glassChip(16.dp, dim).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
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
private fun DetailBody(d: Detail, onMore: () -> Unit) {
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
        d.aqi?.let { Text("AQI $it · ${aqiLevel(it)}", Modifier.padding(top = 8.dp).glassChip(50.dp).padding(14.dp, 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    }
    daySummary(d.forecast, d.aqi, start)?.let { summary ->
        InfoCard("Tóm tắt") {
            // Mỗi ý một dấu •, chữ xuống dòng thẳng hàng với chữ phía trên
            summary.split("\n").forEach { line ->
                Row {
                    Text("•", Modifier.width(14.dp), fontSize = 15.sp, lineHeight = 22.sp)
                    Text(line, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
        }
    }
    InfoCard("Dự báo 3 ngày") {
        Text("Thấp nhất – Cao nhất", Modifier.align(Alignment.End).width(156.dp), fontSize = 11.sp, textAlign = TextAlign.Center)
        val dates = daily.getJSONArray("time")
        val shown = minOf(3, dates.length())
        val low = (0 until shown).minOf { min.optDouble(it, 0.0) }
        val span = ((0 until shown).maxOf { max.optDouble(it, 0.0) } - low).coerceAtLeast(1.0)
        for (i in 0 until shown) {
            val date = dates.getString(i)
            val label = when (i) { 0 -> "Hôm nay"; 1 -> "Ngày mai"; else -> "${date.substring(8, 10)}/${date.substring(5, 7)}" }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(76.dp))
                Row(Modifier.width(62.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(icon(daily.getJSONArray("weather_code").optInt(i)))
                    rainMax(hourly, date)?.let { Text("$it%", fontSize = 11.sp) }
                }
                Spacer(Modifier.weight(1f))
                Text("${min.num(i)}°", Modifier.width(36.dp), textAlign = TextAlign.End)
                val from = ((min.optDouble(i, low) - low) / span).toFloat()
                val to = ((max.optDouble(i, low) - low) / span).toFloat()
                Canvas(Modifier.padding(horizontal = 10.dp).width(64.dp).height(6.dp)) {
                    val y = size.height / 2
                    drawLine(Color(0x33888888), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                    drawLine(
                        Brush.horizontalGradient(listOf(Color(0xFFF1D66B), Color(0xFFEF8657))),
                        Offset(size.width * from, y), Offset(size.width * to, y), size.height, StrokeCap.Round
                    )
                }
                Text("${max.num(i)}°", Modifier.width(36.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 8.dp).glassChip(14.dp).clickable(onClick = onMore).padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) { Text("Xem thêm ›", fontWeight = FontWeight.Bold) }
    }
    InfoCard("Dự báo 24 giờ") {
        val end = minOf(start + 24, times.length())
        val temps = (start until end).map { hourly.getJSONArray("temperature_2m").optDouble(it, 0.0).toFloat() }
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row {
                for (i in start until end) {
                    Column(Modifier.width(66.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (i == start) "Bây giờ" else times.getString(i).substring(11, 16), fontSize = 12.sp)
                        Text("${hourly.getJSONArray("temperature_2m").num(i)}°", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Canvas(Modifier.width(66.dp * temps.size).height(46.dp)) {
                if (temps.isEmpty()) return@Canvas
                val lo = temps.minOf { it }
                val range = (temps.maxOf { it } - lo).coerceAtLeast(1f)
                val step = size.width / temps.size
                val pad = 8.dp.toPx()
                val points = temps.mapIndexed { i, t -> Offset(step * (i + 0.5f), size.height - pad - (t - lo) / range * (size.height - pad * 2)) }
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1 until points.size) {
                        val p = points[i - 1]
                        val q = points[i]
                        val mid = (p.x + q.x) / 2
                        cubicTo(mid, p.y, mid, q.y, q.x, q.y)
                    }
                }
                drawPath(path, Color(0xFFF0915A), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(Color.White, 4.dp.toPx(), points[0])
            }
            Row {
                for (i in start until end) {
                    Column(Modifier.width(66.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(icon(hourly.getJSONArray("weather_code").optInt(i), hourly.optJSONArray("is_day")?.optInt(i, 1) != 0), fontSize = 22.sp)
                        Text("💧${hourly.getJSONArray("precipitation_probability").num(i)}%", fontSize = 11.sp)
                        Text("${hourly.getJSONArray("wind_speed_10m").num(i)} km/h", fontSize = 11.sp)
                    }
                }
            }
        }
    }
    GaugeTiles(d.forecast, start)
}

private val TileModifier = Modifier.height(200.dp)

@Composable
private fun GaugeTiles(f: JSONObject, start: Int) {
    val now = f.getJSONObject("current")
    val daily = f.getJSONObject("daily")
    val uv = f.getJSONObject("hourly").getJSONArray("uv_index")
    val humidity = now.optDouble("relative_humidity_2m", 0.0).toFloat()
    val feels = now.optDouble("apparent_temperature", 25.0).toFloat()
    val gap = Arrangement.spacedBy(10.dp)

    Row(horizontalArrangement = gap) {
        InfoCard("UV", TileModifier.weight(1f)) {
            Text(uv.num(start), fontSize = 34.sp)
            val level = uv.optDouble(start).takeIf { !it.isNaN() }?.roundToInt()
            if (level != null) Text(when {
                level < 3 -> "Thấp"; level < 6 -> "Trung bình · nên che nắng"
                level < 8 -> "Cao · nên che nắng"; level < 11 -> "Rất cao · hạn chế ra nắng"
                else -> "Cực cao · tránh ra nắng"
            }, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            LevelBar(uv.optDouble(start, 0.0).toFloat() / 11f, listOf(Color(0xFF6EE08A), Color(0xFFF2D84B), Color(0xFFEF6A5B), Color(0xFFB06CF0)))
        }
        InfoCard("Độ ẩm", TileModifier.weight(1f)) {
            Text("${now.num("relative_humidity_2m")}%", fontSize = 34.sp)
            Text(when { humidity < 40f -> "Khô"; humidity <= 70f -> "Dễ chịu"; else -> "Ẩm" }, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            LevelBar(humidity / 100f, listOf(Color(0xFF8AD8FF), Color(0xFF4FB8F5)))
        }
    }
    Row(horizontalArrangement = gap) {
        InfoCard("Cảm giác như", TileModifier.weight(1f)) {
            Text("${now.num("apparent_temperature")}°", fontSize = 34.sp)
            val diff = feels.roundToInt() - now.optDouble("temperature_2m", feels.toDouble()).roundToInt()
            Text(when {
                diff >= 2 -> "Nóng hơn thực tế $diff°"
                diff <= -2 -> "Mát hơn thực tế ${-diff}°"
                else -> "Gần với nhiệt độ thực"
            }, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            LevelBar((feels - 10f) / 35f, listOf(Color(0xFF64C3F5), Color(0xFF80EFC0), Color(0xFFA8DC80), Color(0xFFEC6B35)))
        }
        val from = now.optDouble("wind_direction_10m", 0.0)
        InfoCard("Gió ${windName(from)}", TileModifier.weight(1f)) {
            Compass(from.toFloat(), now.num("wind_speed_10m"))
        }
    }
    Row(horizontalArrangement = gap) {
        // Giờ tại thành phố đang xem (không phải giờ của máy)
        val local = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(System.currentTimeMillis() + f.optInt("utc_offset_seconds") * 1000L))
        val rises = daily.getJSONArray("sunrise")
        val rise = rises.getString(0)
        val set = daily.getJSONArray("sunset").getString(0)
        // Trước bình minh: bình minh. Ban ngày: hoàng hôn. Sau hoàng hôn: bình minh ngày mai.
        val day = local >= rise && local < set
        val title = if (day) "Hoàng hôn" else "Bình minh"
        val shown = when { day -> set; local < rise -> rise; else -> rises.optString(1, rise) }
        InfoCard(title, TileModifier.weight(1f)) {
            Text(shown.takeLast(5), fontSize = 34.sp)
            SunCurve(minutes(local), minutes(rise), minutes(set), Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("↑ ${rise.takeLast(5)}", fontSize = 12.sp, maxLines = 1)
                Text("↓ ${set.takeLast(5)}", fontSize = 12.sp, maxLines = 1)
            }
        }
        InfoCard("Áp suất", TileModifier.weight(1f)) {
            PressureDial(now.optDouble("pressure_msl", 1013.0).toFloat(), now.num("pressure_msl"))
        }
    }
}

private fun minutes(iso: String): Int = iso.takeLast(5).let { it.take(2).toInt() * 60 + it.takeLast(2).toInt() }

@Composable
private fun LevelBar(fraction: Float, colors: List<Color>) {
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        val r = size.height / 2
        val x = r + (size.width - r * 2) * fraction.coerceIn(0f, 1f)
        drawLine(Color(0x33888888), Offset(r, y), Offset(size.width - r, y), 8.dp.toPx(), StrokeCap.Round)
        // Thanh 2 màu (độ ẩm) tô đến đúng mức; thanh nhiều màu tô hết, chấm trắng chỉ mức
        val end = if (colors.size == 2) x else size.width - r
        drawLine(Brush.horizontalGradient(colors, 0f, size.width), Offset(r, y), Offset(end, y), 8.dp.toPx(), StrokeCap.Round)
        if (colors.size > 2) drawCircle(Color.White, r * 0.8f, Offset(x, y))
    }
}

private fun polar(center: Offset, radius: Float, degrees: Float): Offset {
    val a = Math.toRadians(degrees - 90.0)
    return Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
}

@Composable
private fun Compass(fromDegrees: Float, speed: String) {
    val ink = LocalContentColor.current
    val accent = LocalLook.current.palette.accentText(LocalLook.current.accent)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(114.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                for (deg in 0 until 360 step 6) {
                    drawLine(ink.copy(alpha = if (deg % 90 == 0) 0.9f else 0.3f), polar(center, r, deg.toFloat()), polar(center, r - 6.dp.toPx(), deg.toFloat()), 1.5.dp.toPx())
                }
                // Kim nằm gọn giữa số ở tâm và chữ B, N, T, Đ
                val outer = r * 0.62f
                val tail = polar(center, outer, fromDegrees)
                val tip = polar(center, outer, fromDegrees + 180)
                drawLine(accent, tail, polar(center, r * 0.42f, fromDegrees), 3.dp.toPx())
                drawCircle(accent, 3.5.dp.toPx(), tail)
                drawPath(Path().apply {
                    moveTo(tip.x, tip.y)
                    val left = polar(center, r * 0.42f, fromDegrees + 166)
                    val right = polar(center, r * 0.42f, fromDegrees + 194)
                    lineTo(left.x, left.y)
                    lineTo(right.x, right.y)
                    close()
                }, accent)
            }
            Text("B", Modifier.align(Alignment.TopCenter).padding(top = 8.dp), fontSize = 10.sp)
            Text("N", Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), fontSize = 10.sp)
            Text("T", Modifier.align(Alignment.CenterStart).padding(start = 10.dp), fontSize = 10.sp)
            Text("Đ", Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), fontSize = 10.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(speed, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("km/h", fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun PressureDial(value: Float, label: String) {
    val ink = LocalContentColor.current
    val accent = LocalLook.current.accent
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(114.dp)) {
            val r = size.minDimension / 2
            for (step in 0..45) {
                drawLine(ink.copy(alpha = 0.3f), polar(center, r, -135f + step * 6), polar(center, r - 8.dp.toPx(), -135f + step * 6), 1.5.dp.toPx())
            }
            val mark = -135f + 270f * ((value - 980f) / 60f).coerceIn(0f, 1f)
            drawLine(accent, polar(center, r + 2.dp.toPx(), mark), polar(center, r - 12.dp.toPx(), mark), 4.dp.toPx(), StrokeCap.Round)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("hPa", fontSize = 11.sp)
        }
        Text(when { value < 1009f -> "Thấp"; value > 1018f -> "Cao"; else -> "Bình thường" }, Modifier.align(Alignment.BottomCenter), fontSize = 12.sp)
    }
}

@Composable
private fun SunCurve(now: Int, rise: Int, set: Int, modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier) {
        val noon = (rise + set) / 2f
        fun height(minute: Float) = cos((minute - noon) / 1440f * 2 * PI).toFloat()
        val horizonValue = height(rise.toFloat())
        fun point(minute: Float) = Offset(size.width * minute / 1440f, size.height * (0.5f - 0.42f * height(minute)))
        val horizon = size.height * (0.5f - 0.42f * horizonValue)
        val path = Path().apply {
            moveTo(point(0f).x, point(0f).y)
            for (m in 30..1440 step 30) lineTo(point(m.toFloat()).x, point(m.toFloat()).y)
        }
        drawPath(path, ink.copy(alpha = 0.45f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawLine(ink.copy(alpha = 0.3f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
        // Đoạn sáng: phần ban ngày còn lại, từ mặt trời đến hoàng hôn
        if (now in rise until set) {
            val rest = Path().apply {
                moveTo(point(now.toFloat()).x, point(now.toFloat()).y)
                for (m in now..set step 10) lineTo(point(m.toFloat()).x, point(m.toFloat()).y)
                lineTo(point(set.toFloat()).x, point(set.toFloat()).y)
            }
            drawPath(rest, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        val sun = point(now.toFloat())
        val color = if (now in rise until set) Color(0xFFFFD45A) else Color(0xFF9AA4B8)
        drawCircle(color.copy(alpha = 0.3f), 10.dp.toPx(), sun)
        drawCircle(color, 5.dp.toPx(), sun)
    }
}

@Composable
private fun CityManager(here: City, onClose: () -> Unit, onPick: (City) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cities by remember { mutableStateOf(loadCities(context)) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>?>(null) }

    // Gợi ý ngay khi đang gõ, giống ô tìm vị trí trong Cài đặt
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) { results = null; return@LaunchedEffect }
        delay(450)
        results = WeatherService.searchLocationsByName(q).map { City(it.displayName, it.lat, it.lon) }
    }
    fun search() = scope.launch {
        results = WeatherService.searchLocationsByName(query).map { City(it.displayName, it.lat, it.lon) }
    }
    fun update(list: List<City>) { cities = list; saveCities(context, list) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton("✕", onClick = onClose)
            Text("Quản lý thành phố", Modifier.padding(start = 16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                shape = RoundedCornerShape(20.dp),
                placeholder = { Text("Nhập vị trí") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = LocalContentColor.current, unfocusedTextColor = LocalContentColor.current),
                modifier = Modifier.weight(1f)
            )
            val look = LocalLook.current
            Box(
                Modifier.padding(start = 8.dp).glassChip(50.dp)
                    .clip(CircleShape).clickable { search() }.padding(horizontal = 18.dp, vertical = 12.dp)
            ) { Text("Tìm", fontWeight = FontWeight.Bold, color = look.palette.accentText(look.accent)) }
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
