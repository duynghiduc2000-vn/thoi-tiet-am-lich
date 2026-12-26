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
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,pressure_msl" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,uv_index" +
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
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 14.dp)) {
                if (managing) {
                    CityManager(here, onClose = { managing = false }) { city = it; managing = false }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        // Tiêu đề đứng yên, chỉ nội dung bên dưới cuộn
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(city.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, color = palette.accentText(accentColor))
                                status?.let { Text(it, fontSize = 11.sp, color = palette.textSecondary) }
                            }
                            RoundButton("✕", onDismiss)
                        }
                        Column(Modifier.weight(1f).nestedScroll(connection).verticalScroll(rememberScrollState()).graphicsLayer { translationY = pull }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val d = detail
                            if (d != null) DetailBody(d)
                            else if (failed) TextButton(onClick = { reload++ }) { Text("Không tải được. Chạm để thử lại", color = palette.textPrimary) }
                            else CircularProgressIndicator(color = accentColor, modifier = Modifier.align(Alignment.CenterHorizontally))
                            Spacer(Modifier.height(72.dp)) // cuộn hết vẫn không bị nút che
                        }
                    }
                    // Nút danh sách lơ lửng trên nội dung
                    Box(Modifier.align(Alignment.BottomStart).padding(bottom = 10.dp)) {
                        RoundButton("☰") { managing = true }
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
        val low = (0 until dates.length()).minOf { min.optDouble(it, 0.0) }
        val span = ((0 until dates.length()).maxOf { max.optDouble(it, 0.0) } - low).coerceAtLeast(1.0)
        for (i in 0 until dates.length()) {
            val date = dates.getString(i)
            val label = when (i) { 0 -> "Hôm nay"; 1 -> "Ngày mai"; else -> "${date.substring(8, 10)}/${date.substring(5, 7)}" }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(86.dp))
                Text(icon(daily.getJSONArray("weather_code").optInt(i)), Modifier.weight(1f))
                Text("${min.num(i)}°")
                val from = ((min.optDouble(i, low) - low) / span).toFloat()
                val to = ((max.optDouble(i, low) - low) / span).toFloat()
                Canvas(Modifier.padding(horizontal = 10.dp).width(80.dp).height(6.dp)) {
                    val y = size.height / 2
                    drawLine(Color(0x33888888), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                    drawLine(
                        Brush.horizontalGradient(listOf(Color(0xFFF1D66B), Color(0xFFEF8657))),
                        Offset(size.width * from, y), Offset(size.width * to, y), size.height, StrokeCap.Round
                    )
                }
                Text("${max.num(i)}°", fontWeight = FontWeight.Bold)
            }
        }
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
                        Text(icon(hourly.getJSONArray("weather_code").optInt(i)), fontSize = 22.sp)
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
            Spacer(Modifier.weight(1f))
            LevelBar(uv.optDouble(start, 0.0).toFloat() / 11f, listOf(Color(0xFF6EE08A), Color(0xFFF2D84B), Color(0xFFEF6A5B), Color(0xFFB06CF0)))
        }
        InfoCard("Độ ẩm", TileModifier.weight(1f)) {
            Text("${now.num("relative_humidity_2m")}%", fontSize = 34.sp)
            Spacer(Modifier.weight(1f))
            LevelBar(humidity / 100f, listOf(Color(0xFF8AD8FF), Color(0xFF4FB8F5)))
        }
    }
    Row(horizontalArrangement = gap) {
        InfoCard("Cảm giác như", TileModifier.weight(1f)) {
            Text("${now.num("apparent_temperature")}°", fontSize = 34.sp)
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(114.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                for (deg in 0 until 360 step 6) {
                    drawLine(ink.copy(alpha = if (deg % 90 == 0) 0.9f else 0.3f), polar(center, r, deg.toFloat()), polar(center, r - 6.dp.toPx(), deg.toFloat()), 1.5.dp.toPx())
                }
                // Đuôi tròn ở hướng gió đến, mũi tên chỉ hướng gió thổi đi
                val tail = polar(center, r - 6.dp.toPx(), fromDegrees)
                val tip = polar(center, r, fromDegrees + 180)
                drawLine(ink, tail, polar(center, r * 0.45f, fromDegrees), 3.dp.toPx())
                drawCircle(ink, 4.dp.toPx(), tail, style = Stroke(2.dp.toPx()))
                drawLine(ink, polar(center, r * 0.45f, fromDegrees + 180), tip, 3.dp.toPx())
                drawPath(Path().apply {
                    moveTo(tip.x, tip.y)
                    val left = polar(center, r - 12.dp.toPx(), fromDegrees + 171)
                    val right = polar(center, r - 12.dp.toPx(), fromDegrees + 189)
                    lineTo(left.x, left.y)
                    lineTo(right.x, right.y)
                    close()
                }, ink)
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
        Text("Thấp      Cao", Modifier.align(Alignment.BottomCenter), fontSize = 11.sp)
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton("✕", onClose)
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
                Modifier.padding(start = 8.dp).glassSurface(look.palette, look.accent, 50.dp)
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
