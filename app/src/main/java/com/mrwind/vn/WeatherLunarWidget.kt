package com.mrwind.vn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

class WeatherLunarWidget : AppWidgetProvider() {

    private data class DayChipData(
        val dayLabel: String,
        val icon: String
    )

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
        BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WEATHER -> {
                val pendingResult = goAsync()
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                scope.launch {
                    try {
                        WeatherService.syncWeather(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WEATHER = "com.mrwind.vn.ACTION_REFRESH_WEATHER"
        private const val TARGET_CLOCK_PACKAGE = "com.android.deskclock"

        private fun formatShortLocationName(rawLocation: String): String {
            val trimmed = rawLocation.trim()
            if (trimmed.isEmpty()) return ""
            val beforeComma = trimmed.substringBefore(",").trim()
            return beforeComma.ifEmpty { trimmed }
        }

        // Hệ số chiều cao dòng chữ dùng để ước lượng (font hệ thống tiếng Việt thường cao hơn cỡ chữ).
        // Nếu widget vẫn bị cắt trên máy nào đó thì tăng số này; nếu chữ bị co quá sớm thì giảm số này.
        private const val LINE_FACTOR = 1.4f

        private fun availableHeightDp(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ): Float {
            val options = manager.getAppWidgetOptions(appWidgetId)
            val portrait = context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            val h = if (portrait) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            }
            return h.toFloat()
        }

        private fun availableWidthDp(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ): Float {
            val options = manager.getAppWidgetOptions(appWidgetId)
            val portrait = context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            val w = if (portrait) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            }
            return w.toFloat()
        }

        // Ước lượng chiều cao nội dung widget (dp) khi các cỡ chữ lớn nhỏ được nhân với factor
        private fun estimateContentHeightDp(
            factor: Float,
            clockSp: Float,
            lunarSp: Float,
            solarSp: Float,
            sigSp: Float,
            showLunar: Boolean,
            showSolarOrLocation: Boolean,
            showForecast: Boolean,
            showSignature: Boolean
        ): Float {
            val l = LINE_FACTOR
            val padding = 20f
            val pill = 6f + 26f * l
            val lunar = if (showLunar) lunarSp * factor * l * 2f + 1f else 0f
            val header = max(pill, lunar)
            val dateRow = if (showSolarOrLocation) solarSp * factor * l + 1f else 0f
            val middle = max(clockSp * factor * l, 34f * l + 4f)
            val bottom = max(
                if (showForecast) 26f else 0f,
                if (showSignature) sigSp * factor * l else 0f
            ) + 2f
            return padding + header + dateRow + middle + bottom
        }

        private fun lockedSpToPx(context: Context, spValue: Float): Float {
            return spValue * context.resources.displayMetrics.density
        }

        internal fun buildClockLaunchIntent(context: Context): Intent {
            val pm = context.packageManager
            val pkgs = listOf(
                TARGET_CLOCK_PACKAGE,
                "com.google.android.deskclock",
                "com.miui.clock",
                "com.sec.android.app.clockpackage",
                "com.coloros.alarmclock",
                "com.oneplus.deskclock",
                "com.vivo.clock",
                "com.huawei.deskclock"
            )
            for (pkg in pkgs) {
                pm.getLaunchIntentForPackage(pkg)?.let {
                    return it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            return Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false

            val component = ComponentName(context, WeatherLunarWidget::class.java)
            val callbackIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val successCallback = PendingIntent.getActivity(
                context,
                3030,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return manager.requestPinAppWidget(component, null, successCallback)
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WeatherLunarWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateSingleWidget(context, manager, id)
                }
            }
            // Cập nhật luôn các kiểu widget cố định (Âm lịch, Tối giản, ...)
            WidgetStyles.updateAllFixedStyles(context)
        }

        private fun weatherEmojiForCode(code: Int, isDay: Boolean = true): String = when (code) {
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

        private fun shortWeekdayLabel(calendar: Calendar): String = when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "T2"
            Calendar.TUESDAY -> "T3"
            Calendar.WEDNESDAY -> "T4"
            Calendar.THURSDAY -> "T5"
            Calendar.FRIDAY -> "T6"
            Calendar.SATURDAY -> "T7"
            Calendar.SUNDAY -> "CN"
            else -> ""
        }

        private fun buildFallbackSevenDayChips(baseCal: Calendar, fallbackCode: Int): List<DayChipData> {
            val icon = weatherEmojiForCode(fallbackCode)
            return (1..7).map { offset ->
                val c = (baseCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, offset)
                }
                DayChipData(
                    dayLabel = shortWeekdayLabel(c),
                    icon = icon
                )
            }
        }

        private fun parseChipString(raw: String, fallback: DayChipData): DayChipData {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return fallback
            val parts = trimmed.split("|")
            if (parts.size >= 2) {
                return DayChipData(
                    dayLabel = parts[0].trim().ifEmpty { fallback.dayLabel },
                    icon = parts[1].trim().ifEmpty { fallback.icon }
                )
            }
            val tokens = trimmed.split(" ").filter { it.isNotBlank() }
            if (tokens.size >= 2) {
                return DayChipData(
                    dayLabel = tokens[0],
                    icon = tokens[1]
                )
            }
            return fallback
        }

        private fun resolveSevenDayForecastChips(
            context: Context,
            weather: WeatherCache,
            baseCal: Calendar
        ): List<DayChipData> {
            val fallback = buildFallbackSevenDayChips(baseCal, weather.weatherCode)
            val rawList = AppPrefs.getNextSevenDaysForecast(context)
            if (rawList.isEmpty()) return fallback
            return (0..6).map { idx ->
                val raw = rawList.getOrNull(idx) ?: return@map fallback[idx]
                parseChipString(raw, fallback[idx])
            }
        }

        // Cùng khung giờ với app (isDaytimeWindow trong MainActivity): 6h–17h59 là ban ngày
        private fun isDaytimeHour(hourOfDay: Int): Boolean = hourOfDay in 6..17

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_weather_lunar)
            val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
            val isDay = isDaytimeHour(cal.get(Calendar.HOUR_OF_DAY))
            val lunar = LunarCalendar.todayLunar()
            val weather = AppPrefs.getWeather(context)
            val accentColor = AppPrefs.getAccentColor(context)
            val showSeconds = AppPrefs.isShowSeconds(context)
            val showWeatherEffect = AppPrefs.isShowWeatherEffect(context)
            val showLunarDate = AppPrefs.isShowLunarDate(context)
            val showSolarDate = AppPrefs.isShowSolarDate(context)
            val showLocationName = AppPrefs.isShowLocationName(context)
            val showSevenDayForecast = AppPrefs.isShowSevenDayForecast(context)
            val showSignature = AppPrefs.isShowSignature(context)

            val clockSp = AppPrefs.clockSp(AppPrefs.getClockScale(context), showSeconds)
            val lunarSp = AppPrefs.lunarSp(AppPrefs.getLunarScale(context))
            val solarSp = AppPrefs.solarSp(AppPrefs.getSolarScale(context))
            val sigSp = AppPrefs.sigSp(AppPrefs.getSigScale(context))

            // Tự co cỡ chữ nếu widget (tùy máy/launcher) không đủ cao cho cỡ chữ đã chọn
            var fitFactor = 1f
            val availableDp = availableHeightDp(context, appWidgetManager, appWidgetId)
            if (availableDp > 0f) {
                while (fitFactor > 0.55f &&
                    estimateContentHeightDp(
                        fitFactor, clockSp, lunarSp, solarSp, sigSp,
                        showLunarDate, showSolarDate || showLocationName,
                        showSevenDayForecast, showSignature
                    ) > availableDp - 2f
                ) {
                    fitFactor -= 0.02f
                }
            }

            val clockPx = lockedSpToPx(context, clockSp * fitFactor)
            val lunarPx = lockedSpToPx(context, lunarSp * fitFactor)
            val solarPx = lockedSpToPx(context, solarSp * fitFactor)
            val sigPx = lockedSpToPx(context, sigSp * fitFactor)

            val bgMode = AppPrefs.getWidgetBgMode(context)
            when (bgMode) {
                0 -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_glass_dark)
                1 -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_glass_light)
                2 -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_transparent)
                3 -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_theme)
                4 -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_liquid_glass)
                else -> views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_glass_dark)
            }

            // Lớp hiệu ứng thời tiết tĩnh (vẽ 1 lần mỗi lần cập nhật, không animation)
            var effectBitmap: android.graphics.Bitmap? = null
            // Nền "theo chủ đề app" (mode 3) cũng được vẽ trong bitmap này để lấy màu chủ đề người dùng chọn
            if (showWeatherEffect || bgMode == 3) {
                val wDp = availableWidthDp(context, appWidgetManager, appWidgetId).takeIf { it > 0f } ?: 300f
                val hDp = availableDp.takeIf { it > 0f } ?: 130f
                effectBitmap = WeatherEffectPainter.createBitmap(
                    widthDp = wDp,
                    heightDp = hDp,
                    density = context.resources.displayMetrics.density,
                    cornerDp = if (bgMode == 2) 26f else 28f,
                    weatherCode = weather.weatherCode,
                    isDay = isDay,
                    lightBg = (bgMode == 1),
                    ambientWash = (bgMode != 2),
                    bodyColor = if (bgMode == 3) accentColor else null,
                    effects = showWeatherEffect
                )
            }
            if (effectBitmap != null) {
                views.setImageViewBitmap(R.id.iv_weather_effect, effectBitmap)
                views.setViewVisibility(R.id.iv_weather_effect, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.iv_weather_effect, View.GONE)
            }

            val isLightGlass = (bgMode == 1)
            val primaryTextColor = if (isLightGlass) Color.parseColor("#111827") else Color.WHITE
            val secondaryTextColor = if (isLightGlass) Color.parseColor("#374151") else Color.parseColor("#E5E7EB")

            views.setInt(
                R.id.btn_refresh_weather,
                "setBackgroundResource",
                if (isLightGlass) R.drawable.bg_widget_temp_pill_light else R.drawable.bg_widget_temp_pill
            )

            views.setViewVisibility(R.id.tv_lunar_date, if (showLunarDate) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.tv_lunar_date, lunar.shortSummary().replace(" - ", "\n").replace("Ngày ", "N. ").replace("Âm:", "Âm lịch:"))
            views.setTextColor(R.id.tv_lunar_date, accentColor)
            views.setTextViewTextSize(R.id.tv_lunar_date, TypedValue.COMPLEX_UNIT_PX, lunarPx)

            views.setViewVisibility(R.id.tv_solar_date, if (showSolarDate) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.tv_solar_date, LunarCalendar.formatVietnameseSolarDate(cal))
            views.setTextColor(R.id.tv_solar_date, primaryTextColor)
            views.setTextViewTextSize(R.id.tv_solar_date, TypedValue.COMPLEX_UNIT_PX, solarPx)

            val clockFormat = if (showSeconds) "HH:mm:ss" else "HH:mm"
            views.setCharSequence(R.id.tv_clock, "setFormat12Hour", clockFormat)
            views.setCharSequence(R.id.tv_clock, "setFormat24Hour", clockFormat)
            views.setTextColor(R.id.tv_clock, primaryTextColor)
            views.setTextViewTextSize(R.id.tv_clock, TypedValue.COMPLEX_UNIT_PX, clockPx)

            views.setTextViewText(R.id.tv_min_max_temp, "▲ ${weather.maxTemp}  ▼${weather.minTemp}")
            views.setTextColor(R.id.tv_min_max_temp, accentColor)

            val sevenDayVisibility = if (showSevenDayForecast) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.forecast_7days_row, sevenDayVisibility)

            val cardIds = listOf(
                R.id.card_forecast_day_1,
                R.id.card_forecast_day_2,
                R.id.card_forecast_day_3,
                R.id.card_forecast_day_4,
                R.id.card_forecast_day_5,
                R.id.card_forecast_day_6,
                R.id.card_forecast_day_7
            )
            val labelIds = listOf(
                R.id.tv_forecast_day_1_label,
                R.id.tv_forecast_day_2_label,
                R.id.tv_forecast_day_3_label,
                R.id.tv_forecast_day_4_label,
                R.id.tv_forecast_day_5_label,
                R.id.tv_forecast_day_6_label,
                R.id.tv_forecast_day_7_label
            )
            val iconIds = listOf(
                R.id.tv_forecast_day_1_icon,
                R.id.tv_forecast_day_2_icon,
                R.id.tv_forecast_day_3_icon,
                R.id.tv_forecast_day_4_icon,
                R.id.tv_forecast_day_5_icon,
                R.id.tv_forecast_day_6_icon,
                R.id.tv_forecast_day_7_icon
            )

            if (showSevenDayForecast) {
                val sevenDayChips = resolveSevenDayForecastChips(context, weather, cal)
                for (i in 0..6) {
                    val chip = sevenDayChips[i]
                    views.setViewVisibility(cardIds[i], View.VISIBLE)
                    // Ô ngày mai (ô đầu tiên) sáng hơn các ô còn lại; chỉ đổi hình nền, không đổi kích thước
                    if (i == 0) views.setInt(cardIds[i], "setBackgroundResource", R.drawable.bg_widget_forecast_chip_next)
                    views.setViewVisibility(labelIds[i], View.VISIBLE)
                    views.setViewVisibility(iconIds[i], View.VISIBLE)
                    views.setTextViewText(labelIds[i], chip.dayLabel)
                    views.setTextColor(labelIds[i], secondaryTextColor)
                    views.setTextViewText(iconIds[i], chip.icon)
                }
            } else {
                for (i in 0..6) {
                    views.setViewVisibility(cardIds[i], View.GONE)
                    views.setViewVisibility(labelIds[i], View.GONE)
                    views.setViewVisibility(iconIds[i], View.GONE)
                }
            }

            views.setViewVisibility(R.id.btn_refresh_weather, View.VISIBLE)
            views.setViewVisibility(R.id.right_column, View.VISIBLE)
            views.setTextViewText(R.id.tv_weather_emoji, weatherEmojiForCode(weather.weatherCode, isDay))
            views.setTextViewText(R.id.tv_current_temp, weather.currentTemp)
            views.setTextColor(R.id.tv_current_temp, accentColor)

            views.setViewVisibility(R.id.tv_location_name, if (showLocationName) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.tv_location_name, formatShortLocationName(weather.locationName))
            views.setTextColor(R.id.tv_location_name, primaryTextColor)
            views.setTextViewTextSize(R.id.tv_location_name, TypedValue.COMPLEX_UNIT_PX, solarPx)

            views.setTextViewText(R.id.tv_weather_desc, weather.description)
            views.setTextColor(R.id.tv_weather_desc, secondaryTextColor)

            views.setTextViewText(
                R.id.tv_humidity_wind,
                "💧 ${weather.humidity} • 💨 ${weather.windSpeed}"
            )
            views.setTextColor(R.id.tv_humidity_wind, secondaryTextColor)

            val signature = AppPrefs.getSignature(context).ifBlank { "Gió Độc" }
            views.setViewVisibility(R.id.tv_signature, if (showSignature) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.tv_signature, signature)
            views.setTextColor(R.id.tv_signature, accentColor)
            views.setTextViewTextSize(R.id.tv_signature, TypedValue.COMPLEX_UNIT_PX, sigPx)

            val clockPending = PendingIntent.getActivity(
                context,
                appWidgetId + 50,
                buildClockLaunchIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tv_clock, clockPending)

            val refreshIntent = Intent(context, WeatherLunarWidget::class.java).apply {
                action = ACTION_REFRESH_WEATHER
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 100,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh_weather, refreshPending)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                appWidgetId + 200,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
