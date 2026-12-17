package com.makmirza.addon.engines

import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.CityPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

data class WeatherSnapshot(
    val tempC: Int = 29,
    val feelsLikeC: Int = 30,
    val highC: Int = 33,
    val lowC: Int = 23,
    val humidity: Int = 48,
    val pressureHpa: Int = 1013,
    val windKmh: Int = 14,
    val windDirDeg: Int = 320,
    val cloudCover: Int = 10,
    val rainProb: Int = 0,
    val precipMm: Double = 0.0,
    val uvIndex: Double = 5.0,
    val sunrise: String = "06:35",
    val sunset: String = "17:42",
    val aqi: Int = -1,
    val wmoCode: Int = 0,
    val isDay: Boolean = true,
    val loaded: Boolean = false
) {
    fun conditionText(isArabic: Boolean): String = wmoDescription(wmoCode, isArabic)
    fun conditionEmoji(): String = wmoEmoji(wmoCode, isDay)

    fun aqiLabel(isArabic: Boolean): String = when {
        aqi < 0 -> "--"
        aqi <= 50 -> if (isArabic) "جيد ($aqi)" else "Good ($aqi)"
        aqi <= 100 -> if (isArabic) "متوسط ($aqi)" else "Moderate ($aqi)"
        aqi <= 150 -> if (isArabic) "متأثر ($aqi)" else "Sensitive ($aqi)"
        else -> if (isArabic) "غير صحي ($aqi)" else "Poor ($aqi)"
    }

    fun aqiColorInt(): Int = when {
        aqi < 0 -> 0xFF94A3B8.toInt()
        aqi <= 50 -> 0xFF34D399.toInt()
        aqi <= 100 -> 0xFFFBBF24.toInt()
        aqi <= 150 -> 0xFFF97316.toInt()
        else -> 0xFFEF4444.toInt()
    }

    fun uvLabel(isArabic: Boolean): String = when {
        uvIndex < 3.0 -> if (isArabic) "منخفض" else "Low"
        uvIndex < 6.0 -> if (isArabic) "متوسط" else "Moderate"
        uvIndex < 8.0 -> if (isArabic) "مرتفع" else "High"
        uvIndex < 11.0 -> if (isArabic) "مرتفع جداً" else "Very High"
        else -> if (isArabic) "شديد" else "Extreme"
    }

    fun windCompass(isArabic: Boolean): String {
        val idx = (((windDirDeg + 22.5) / 45.0).toInt()) % 8
        val ar = listOf("ش", "ش.ق", "ق", "ج.ق", "ج", "ج.غ", "غ", "ش.غ")
        val en = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return if (isArabic) ar[idx] else en[idx]
    }

    val isRainy: Boolean get() = wmoCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 80, 81, 82, 95, 96, 99)
    val isCloudy: Boolean get() = cloudCover >= 25 || wmoCode in listOf(1, 2, 3, 45, 48) || isRainy
    val isHazy: Boolean get() = wmoCode == 45 || wmoCode == 48

    companion object {
        fun fromSettings(s: AddonSettings) = WeatherSnapshot(
            tempC = s.cachedTempC,
            feelsLikeC = s.cachedFeelsLikeC,
            highC = s.cachedHighC,
            lowC = s.cachedLowC,
            humidity = s.cachedHumidity,
            pressureHpa = s.cachedPressure,
            windKmh = s.cachedWind,
            windDirDeg = s.cachedWindDir,
            cloudCover = s.cachedCloud,
            rainProb = s.cachedRainProb,
            precipMm = s.cachedPrecipMm,
            uvIndex = s.cachedUvIndex,
            sunrise = s.cachedSunrise,
            sunset = s.cachedSunset,
            aqi = s.cachedAqi,
            wmoCode = s.cachedWmo,
            isDay = s.cachedIsDay,
            loaded = true
        )
    }
}

data class HourlyForecastItem(
    val hourLabel: String,
    val tempC: Int,
    val precipProb: Int,
    val precipMm: Double,
    val wmoCode: Int,
    val isDay: Boolean,
    val uvIndex: Double
)

data class DailyForecastItem(
    val dateIso: String,
    val dayLabelEn: String,
    val dayLabelAr: String,
    val wmoCode: Int,
    val maxC: Int,
    val minC: Int,
    val precipProbMax: Int,
    val precipSumMm: Double,
    val uvMax: Double,
    val sunrise: String,
    val sunset: String
)

data class FullWeatherReport(
    val current: WeatherSnapshot,
    val hourly: List<HourlyForecastItem>,
    val daily: List<DailyForecastItem>
)

fun wmoDescription(code: Int, isArabic: Boolean): String = when (code) {
    0 -> if (isArabic) "سماء صافية" else "Clear Sky"
    1, 2 -> if (isArabic) "غائم جزئياً" else "Partly Cloudy"
    3 -> if (isArabic) "غائم كلياً" else "Overcast"
    45, 48 -> if (isArabic) "ضباب / عوالق" else "Fog / Haze"
    51, 53, 55, 56, 57 -> if (isArabic) "رذاذ خفيف" else "Drizzle"
    61, 63, 65, 80, 81, 82 -> if (isArabic) "أمطار" else "Rain"
    71, 73, 75, 77 -> if (isArabic) "ثلوج" else "Snow"
    95, 96, 99 -> if (isArabic) "عاصفة رعدية" else "Thunderstorm"
    else -> if (isArabic) "طقس معتدل" else "Fair"
}

fun wmoEmoji(code: Int, isDay: Boolean = true): String = when (code) {
    0 -> if (isDay) "☀️" else "🌙"
    1, 2 -> if (isDay) "⛅" else "☁️"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55, 56, 57 -> "🌦️"
    61, 63, 65, 80, 81, 82 -> "🌧️"
    71, 73, 75, 77 -> "❄️"
    95, 96, 99 -> "⛈️"
    else -> if (isDay) "🌤️" else "🌙"
}

object MoonPhaseMath {
    private const val REF_NEW_MOON_MS = 947182440000.0
    private const val SYNODIC_MONTH_DAYS = 29.53058867

    fun phaseFraction(nowMs: Long = System.currentTimeMillis()): Double {
        val synodicMonthMs = SYNODIC_MONTH_DAYS * 86_400_000.0
        return (((nowMs - REF_NEW_MOON_MS) / synodicMonthMs) % 1.0 + 1.0) % 1.0
    }

    fun lunarAgeDays(nowMs: Long = System.currentTimeMillis()): Double =
        phaseFraction(nowMs) * SYNODIC_MONTH_DAYS

    fun illuminationPercent(nowMs: Long = System.currentTimeMillis()): Int {
        val f = phaseFraction(nowMs)
        return (((1.0 - cos(f * 2.0 * PI)) * 0.5) * 100.0).roundToInt().coerceIn(0, 100)
    }

    fun phaseName(isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        val f = phaseFraction(nowMs)
        return when {
            f < 0.04 || f > 0.96 -> if (isArabic) "محاق" else "New Moon"
            f < 0.22 -> if (isArabic) "هلال متزايد" else "Waxing Crescent"
            f < 0.28 -> if (isArabic) "تربيع أول" else "First Quarter"
            f < 0.47 -> if (isArabic) "أحدب متزايد" else "Waxing Gibbous"
            f < 0.53 -> if (isArabic) "بدر مكتمل" else "Full Moon"
            f < 0.72 -> if (isArabic) "أحدب متناقص" else "Waning Gibbous"
            f < 0.78 -> if (isArabic) "تربيع أخير" else "Last Quarter"
            else -> if (isArabic) "هلال متناقص" else "Waning Crescent"
        }
    }
}

object WeatherEngine {
    suspend fun fetch(lat: Double, lon: Double): WeatherSnapshot? = fetchFull(lat, lon)?.current

    suspend fun fetchFull(lat: Double, lon: Double): FullWeatherReport? = withContext(Dispatchers.IO) {
        try {
            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,uv_index" +
                    "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,uv_index,is_day" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max" +
                    "&timezone=auto&forecast_days=7",
                lat, lon
            )
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val cur = root.getJSONObject("current")
            val dailyObj = root.optJSONObject("daily")
            val hourlyObj = root.optJSONObject("hourly")

            val hi = dailyObj?.optJSONArray("temperature_2m_max")?.optDouble(0, cur.optDouble("temperature_2m", 29.0))
                ?: cur.optDouble("temperature_2m", 29.0)
            val lo = dailyObj?.optJSONArray("temperature_2m_min")?.optDouble(0, cur.optDouble("temperature_2m", 23.0))
                ?: cur.optDouble("temperature_2m", 23.0)
            val rainPct = dailyObj?.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0
            val sunriseRaw = dailyObj?.optJSONArray("sunrise")?.optString(0, "") ?: ""
            val sunsetRaw = dailyObj?.optJSONArray("sunset")?.optString(0, "") ?: ""
            val aqiVal = fetchUsAqi(lat, lon)

            val snap = WeatherSnapshot(
                tempC = cur.optDouble("temperature_2m", 29.0).roundToInt(),
                feelsLikeC = cur.optDouble("apparent_temperature", 29.0).roundToInt(),
                highC = hi.roundToInt(),
                lowC = lo.roundToInt(),
                humidity = cur.optInt("relative_humidity_2m", 48),
                pressureHpa = cur.optDouble("pressure_msl", 1013.0).roundToInt(),
                windKmh = cur.optDouble("wind_speed_10m", 14.0).roundToInt(),
                windDirDeg = cur.optInt("wind_direction_10m", 0),
                cloudCover = cur.optInt("cloud_cover", 10),
                rainProb = rainPct.coerceIn(0, 100),
                precipMm = cur.optDouble("precipitation", 0.0),
                uvIndex = cur.optDouble("uv_index", 0.0),
                sunrise = extractHm(sunriseRaw, "06:35"),
                sunset = extractHm(sunsetRaw, "17:42"),
                aqi = aqiVal,
                wmoCode = cur.optInt("weather_code", 0),
                isDay = cur.optInt("is_day", 1) == 1,
                loaded = true
            )

            // Parse next 24 hours starting from current local hour
            val hourlyList = ArrayList<HourlyForecastItem>()
            if (hourlyObj != null) {
                val times = hourlyObj.optJSONArray("time")
                val temps = hourlyObj.optJSONArray("temperature_2m")
                val probs = hourlyObj.optJSONArray("precipitation_probability")
                val precs = hourlyObj.optJSONArray("precipitation")
                val codes = hourlyObj.optJSONArray("weather_code")
                val uvs = hourlyObj.optJSONArray("uv_index")
                val days = hourlyObj.optJSONArray("is_day")

                val currentIsoPrefix = cur.optString("time", "").take(13)
                var startIdx = 0
                if (times != null && currentIsoPrefix.length == 13) {
                    for (i in 0 until times.length()) {
                        if (times.optString(i, "").startsWith(currentIsoPrefix)) {
                            startIdx = i
                            break
                        }
                    }
                }
                val total = times?.length() ?: 0
                val endIdx = minOf(total, startIdx + 24)
                for (i in startIdx until endIdx) {
                    val tStr = times?.optString(i, "") ?: ""
                    hourlyList.add(
                        HourlyForecastItem(
                            hourLabel = extractHm(tStr, "--:--"),
                            tempC = temps?.optDouble(i, 25.0)?.roundToInt() ?: 25,
                            precipProb = probs?.optInt(i, 0) ?: 0,
                            precipMm = precs?.optDouble(i, 0.0) ?: 0.0,
                            wmoCode = codes?.optInt(i, 0) ?: 0,
                            isDay = (days?.optInt(i, 1) ?: 1) == 1,
                            uvIndex = uvs?.optDouble(i, 0.0) ?: 0.0
                        )
                    )
                }
            }

            // Parse 7-day daily forecast
            val dailyList = ArrayList<DailyForecastItem>()
            if (dailyObj != null) {
                val dTimes = dailyObj.optJSONArray("time")
                val dCodes = dailyObj.optJSONArray("weather_code")
                val dMax = dailyObj.optJSONArray("temperature_2m_max")
                val dMin = dailyObj.optJSONArray("temperature_2m_min")
                val dProb = dailyObj.optJSONArray("precipitation_probability_max")
                val dSum = dailyObj.optJSONArray("precipitation_sum")
                val dUv = dailyObj.optJSONArray("uv_index_max")
                val dSr = dailyObj.optJSONArray("sunrise")
                val dSs = dailyObj.optJSONArray("sunset")
                val count = dTimes?.length() ?: 0
                for (i in 0 until count) {
                    val iso = dTimes?.optString(i, "") ?: ""
                    val ld = try { LocalDate.parse(iso) } catch (_: Throwable) { LocalDate.now().plusDays(i.toLong()) }
                    dailyList.add(
                        DailyForecastItem(
                            dateIso = iso,
                            dayLabelEn = if (i == 0) "Today" else HijriDateEngine.dayNameEn(ld.dayOfWeek).take(3),
                            dayLabelAr = if (i == 0) "اليوم" else HijriDateEngine.dayNameAr(ld.dayOfWeek),
                            wmoCode = dCodes?.optInt(i, 0) ?: 0,
                            maxC = dMax?.optDouble(i, 30.0)?.roundToInt() ?: 30,
                            minC = dMin?.optDouble(i, 20.0)?.roundToInt() ?: 20,
                            precipProbMax = dProb?.optInt(i, 0) ?: 0,
                            precipSumMm = dSum?.optDouble(i, 0.0) ?: 0.0,
                            uvMax = dUv?.optDouble(i, 0.0) ?: 0.0,
                            sunrise = extractHm(dSr?.optString(i, "") ?: "", "--:--"),
                            sunset = extractHm(dSs?.optString(i, "") ?: "", "--:--")
                        )
                    )
                }
            }

            FullWeatherReport(snap, hourlyList, dailyList)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun searchCities(query: String, isArabic: Boolean): List<CityPreset> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val lang = if (isArabic) "ar" else "en"
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=$lang&format=json"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext emptyList()
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            val list = ArrayList<CityPreset>(results.length())
            for (i in 0 until results.length()) {
                val o = results.getJSONObject(i)
                val name = o.optString("name", "")
                val country = o.optString("country", "")
                val admin = o.optString("admin1", "")
                val subtitle = if (admin.isNotBlank() && !admin.equals(name, true)) "$admin, $country" else country
                if (name.isNotBlank()) {
                    list.add(
                        CityPreset(
                            nameEn = name,
                            nameAr = name,
                            lat = o.optDouble("latitude", 0.0),
                            lon = o.optDouble("longitude", 0.0),
                            country = subtitle
                        )
                    )
                }
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun extractHm(iso: String, fallback: String): String {
        return try {
            if (iso.contains("T") && iso.length >= 16) {
                val ldt = LocalDateTime.parse(iso.take(16))
                ldt.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
            } else fallback
        } catch (_: Throwable) {
            fallback
        }
    }

    private fun fetchUsAqi(lat: Double, lon: Double): Int {
        return try {
            val aqUrl = String.format(
                Locale.US,
                "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.4f&longitude=%.4f&current=us_aqi",
                lat, lon
            )
            val conn = (URL(aqUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) { conn.disconnect(); return -1 }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val cur = JSONObject(body).optJSONObject("current") ?: return -1
            if (cur.isNull("us_aqi")) -1 else cur.optInt("us_aqi", -1)
        } catch (_: Throwable) {
            -1
        }
    }
}
