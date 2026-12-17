package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.addonDataStore by preferencesDataStore(name = "makmirza_addon_prefs")

data class CityPreset(
    val nameEn: String,
    val nameAr: String,
    val lat: Double,
    val lon: Double,
    val country: String = ""
)

data class CustomCountdownEvent(
    val id: String,
    val title: String,
    val dateIso: String, // YYYY-MM-DD
    val targetPod: Int = -1 // -1 = list only, 0 = Saudi/School pod, 1 = Islamic pod
)

val DEFAULT_SAVED_CITIES = listOf(
    CityPreset("Jeddah", "جدة", 21.5433, 39.1728, "Saudi Arabia"),
    CityPreset("Makkah", "مكة المكرمة", 21.4225, 39.8262, "Saudi Arabia"),
    CityPreset("Madinah", "المدينة المنورة", 24.4672, 39.6111, "Saudi Arabia"),
    CityPreset("Riyadh", "الرياض", 24.7136, 46.6753, "Saudi Arabia"),
    CityPreset("Bukhara", "بخارى", 39.7747, 64.4286, "Uzbekistan"),
    CityPreset("Interlaken", "إنترلاكن", 46.6863, 7.8632, "Switzerland")
)

data class AddonSettings(
    val isArabic: Boolean = false,
    val watchAccentColor: Int = 0xFFD93829.toInt(),
    val watchBezelStyle: Int = 0,
    val watchDialStyle: Int = 0,
    val watchShowHijriWindow: Boolean = true,
    val watchShowBottomDatePill: Boolean = false,
    val watchLiveSecondsEnabled: Boolean = true,
    val glassLevel: Int = 1,
    val otaManifestUrl: String = "https://raw.githubusercontent.com/makmirza/MakmirzaAddon/main/ota.json",
    val cityNameEn: String = "Jeddah",
    val cityNameAr: String = "جدة",
    val lat: Double = 21.5433,
    val lon: Double = 39.1728,
    val savedCitiesJson: String = "",
    val prayerMethodId: String = "UMM_AL_QURA",
    val hanafiAsr: Boolean = false,
    val highLatRuleId: String = "ANGLE_BASED",
    val offsetFajr: Int = 0,
    val offsetDhuhr: Int = 0,
    val offsetAsr: Int = 0,
    val offsetMaghrib: Int = 0,
    val offsetIsha: Int = 0,
    val voiceAlertsEnabled: Boolean = false,
    val hijriDayOffset: Int = 0,
    val moeWesternRegion: Boolean = true,
    val includeGovHolidays: Boolean = true,
    val moeCalendarUrl: String = "https://raw.githubusercontent.com/makmirza/MakmirzaAddon/main/school_calendar.json",
    val cachedSchoolEventsJson: String = "",
    val schoolCalendarSource: String = "",
    val schoolCalendarLastSyncMs: Long = 0L,
    val customEventsJson: String = "",
    val pod0CustomEnabled: Boolean = false,
    val pod0CustomTitle: String = "",
    val pod0CustomTargetMs: Long = 0L,
    val pod1CustomEnabled: Boolean = false,
    val pod1CustomTitle: String = "",
    val pod1CustomTargetMs: Long = 0L,
    val cachedTempC: Int = 29,
    val cachedFeelsLikeC: Int = 30,
    val cachedHighC: Int = 33,
    val cachedLowC: Int = 23,
    val cachedHumidity: Int = 48,
    val cachedPressure: Int = 1013,
    val cachedWind: Int = 14,
    val cachedWindDir: Int = 320,
    val cachedCloud: Int = 10,
    val cachedRainProb: Int = 0,
    val cachedPrecipMm: Double = 0.0,
    val cachedUvIndex: Double = 5.0,
    val cachedSunrise: String = "06:35",
    val cachedSunset: String = "17:42",
    val cachedAqi: Int = 38,
    val cachedWmo: Int = 0,
    val cachedIsDay: Boolean = true
) {
    fun offsetsList(): List<Int> = listOf(offsetFajr, offsetDhuhr, offsetAsr, offsetMaghrib, offsetIsha)
    fun activeCityName(): String = if (isArabic) cityNameAr else cityNameEn
    fun glassOpacity(): Float = when (glassLevel) { 0 -> 0.50f; 2 -> 0.80f; else -> 0.66f }

    fun savedCities(): List<CityPreset> {
        if (savedCitiesJson.isBlank()) return DEFAULT_SAVED_CITIES
        return try {
            val arr = JSONArray(savedCitiesJson)
            val list = ArrayList<CityPreset>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    CityPreset(
                        nameEn = o.optString("en", "Jeddah"),
                        nameAr = o.optString("ar", o.optString("en", "جدة")),
                        lat = o.optDouble("lat", 21.5433),
                        lon = o.optDouble("lon", 39.1728),
                        country = o.optString("country", "")
                    )
                )
            }
            if (list.isEmpty()) DEFAULT_SAVED_CITIES else list
        } catch (_: Throwable) {
            DEFAULT_SAVED_CITIES
        }
    }

    fun customEvents(): List<CustomCountdownEvent> {
        if (customEventsJson.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(customEventsJson)
            val list = ArrayList<CustomCountdownEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    CustomCountdownEvent(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        title = o.optString("title", ""),
                        dateIso = o.optString("dateIso", ""),
                        targetPod = o.optInt("targetPod", -1)
                    )
                )
            }
            list.filter { it.title.isNotBlank() && it.dateIso.length == 10 }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

object AddonPrefsRepository {
    private val KEY_IS_ARABIC = booleanPreferencesKey("is_arabic")
    private val KEY_WATCH_ACCENT = intPreferencesKey("watch_accent")
    private val KEY_WATCH_BEZEL = intPreferencesKey("watch_bezel")
    private val KEY_WATCH_DIAL = intPreferencesKey("watch_dial")
    private val KEY_WATCH_HIJRI_WIN = booleanPreferencesKey("watch_hijri_win")
    private val KEY_WATCH_BOTTOM_PILL = booleanPreferencesKey("watch_bottom_pill")
    private val KEY_WATCH_LIVE_SEC = booleanPreferencesKey("watch_live_sec")
    private val KEY_GLASS_LEVEL = intPreferencesKey("glass_level")
    private val KEY_OTA_URL = stringPreferencesKey("ota_manifest_url")
    private val KEY_CITY_EN = stringPreferencesKey("city_en")
    private val KEY_CITY_AR = stringPreferencesKey("city_ar")
    private val KEY_LAT = doublePreferencesKey("lat")
    private val KEY_LON = doublePreferencesKey("lon")
    private val KEY_SAVED_CITIES = stringPreferencesKey("saved_cities_json")
    private val KEY_PRAYER_METHOD = stringPreferencesKey("prayer_method")
    private val KEY_HANAFI_ASR = booleanPreferencesKey("hanafi_asr")
    private val KEY_HIGH_LAT_RULE = stringPreferencesKey("high_lat_rule")
    private val KEY_OFF_FAJR = intPreferencesKey("off_fajr")
    private val KEY_OFF_DHUHR = intPreferencesKey("off_dhuhr")
    private val KEY_OFF_ASR = intPreferencesKey("off_asr")
    private val KEY_OFF_MAGHRIB = intPreferencesKey("off_maghrib")
    private val KEY_OFF_ISHA = intPreferencesKey("off_isha")
    private val KEY_VOICE_ALERTS = booleanPreferencesKey("voice_alerts")
    private val KEY_HIJRI_OFFSET = intPreferencesKey("hijri_offset")
    private val KEY_MOE_WESTERN = booleanPreferencesKey("moe_western")
    private val KEY_INCLUDE_GOV = booleanPreferencesKey("include_gov_holidays")
    private val KEY_MOE_CAL_URL = stringPreferencesKey("moe_calendar_url")
    private val KEY_SCHOOL_CACHE_JSON = stringPreferencesKey("cached_school_events_json")
    private val KEY_SCHOOL_SYNC_SRC = stringPreferencesKey("school_calendar_source")
    private val KEY_SCHOOL_SYNC_MS = longPreferencesKey("school_calendar_last_sync_ms")
    private val KEY_CUSTOM_EVENTS = stringPreferencesKey("custom_events_json")
    private val KEY_POD0_ON = booleanPreferencesKey("pod0_on")
    private val KEY_POD0_TITLE = stringPreferencesKey("pod0_title")
    private val KEY_POD0_MS = longPreferencesKey("pod0_ms")
    private val KEY_POD1_ON = booleanPreferencesKey("pod1_on")
    private val KEY_POD1_TITLE = stringPreferencesKey("pod1_title")
    private val KEY_POD1_MS = longPreferencesKey("pod1_ms")

    private val KEY_WX_TEMP = intPreferencesKey("wx_temp")
    private val KEY_WX_FEELS = intPreferencesKey("wx_feels")
    private val KEY_WX_HIGH = intPreferencesKey("wx_high")
    private val KEY_WX_LOW = intPreferencesKey("wx_low")
    private val KEY_WX_HUM = intPreferencesKey("wx_hum")
    private val KEY_WX_PRESS = intPreferencesKey("wx_press")
    private val KEY_WX_WIND = intPreferencesKey("wx_wind")
    private val KEY_WX_WIND_DIR = intPreferencesKey("wx_wind_dir")
    private val KEY_WX_CLOUD = intPreferencesKey("wx_cloud")
    private val KEY_WX_RAIN = intPreferencesKey("wx_rain")
    private val KEY_WX_PRECIP = doublePreferencesKey("wx_precip")
    private val KEY_WX_UV = doublePreferencesKey("wx_uv")
    private val KEY_WX_SUNRISE = stringPreferencesKey("wx_sunrise")
    private val KEY_WX_SUNSET = stringPreferencesKey("wx_sunset")
    private val KEY_WX_AQI = intPreferencesKey("wx_aqi")
    private val KEY_WX_WMO = intPreferencesKey("wx_wmo")
    private val KEY_WX_IS_DAY = booleanPreferencesKey("wx_is_day")

    fun flow(context: Context): Flow<AddonSettings> = context.addonDataStore.data.map { p ->
        AddonSettings(
            isArabic = p[KEY_IS_ARABIC] ?: false,
            watchAccentColor = p[KEY_WATCH_ACCENT] ?: 0xFFD93829.toInt(),
            watchBezelStyle = (p[KEY_WATCH_BEZEL] ?: 0).coerceIn(0, 3),
            watchDialStyle = (p[KEY_WATCH_DIAL] ?: 0).coerceIn(0, 4),
            watchShowHijriWindow = p[KEY_WATCH_HIJRI_WIN] ?: true,
            watchShowBottomDatePill = p[KEY_WATCH_BOTTOM_PILL] ?: false,
            watchLiveSecondsEnabled = p[KEY_WATCH_LIVE_SEC] ?: true,
            glassLevel = p[KEY_GLASS_LEVEL] ?: 1,
            otaManifestUrl = p[KEY_OTA_URL] ?: "https://raw.githubusercontent.com/makmirza/MakmirzaAddon/main/ota.json",
            cityNameEn = p[KEY_CITY_EN] ?: "Jeddah",
            cityNameAr = p[KEY_CITY_AR] ?: "جدة",
            lat = p[KEY_LAT] ?: 21.5433,
            lon = p[KEY_LON] ?: 39.1728,
            savedCitiesJson = p[KEY_SAVED_CITIES] ?: "",
            prayerMethodId = p[KEY_PRAYER_METHOD] ?: "UMM_AL_QURA",
            hanafiAsr = p[KEY_HANAFI_ASR] ?: false,
            highLatRuleId = p[KEY_HIGH_LAT_RULE] ?: "ANGLE_BASED",
            offsetFajr = p[KEY_OFF_FAJR] ?: 0,
            offsetDhuhr = p[KEY_OFF_DHUHR] ?: 0,
            offsetAsr = p[KEY_OFF_ASR] ?: 0,
            offsetMaghrib = p[KEY_OFF_MAGHRIB] ?: 0,
            offsetIsha = p[KEY_OFF_ISHA] ?: 0,
            voiceAlertsEnabled = p[KEY_VOICE_ALERTS] ?: false,
            hijriDayOffset = p[KEY_HIJRI_OFFSET] ?: 0,
            moeWesternRegion = p[KEY_MOE_WESTERN] ?: true,
            includeGovHolidays = p[KEY_INCLUDE_GOV] ?: true,
            moeCalendarUrl = p[KEY_MOE_CAL_URL] ?: "https://raw.githubusercontent.com/makmirza/MakmirzaAddon/main/school_calendar.json",
            cachedSchoolEventsJson = p[KEY_SCHOOL_CACHE_JSON] ?: "",
            schoolCalendarSource = p[KEY_SCHOOL_SYNC_SRC] ?: "",
            schoolCalendarLastSyncMs = p[KEY_SCHOOL_SYNC_MS] ?: 0L,
            customEventsJson = p[KEY_CUSTOM_EVENTS] ?: "",
            pod0CustomEnabled = p[KEY_POD0_ON] ?: false,
            pod0CustomTitle = p[KEY_POD0_TITLE] ?: "",
            pod0CustomTargetMs = p[KEY_POD0_MS] ?: 0L,
            pod1CustomEnabled = p[KEY_POD1_ON] ?: false,
            pod1CustomTitle = p[KEY_POD1_TITLE] ?: "",
            pod1CustomTargetMs = p[KEY_POD1_MS] ?: 0L,
            cachedTempC = p[KEY_WX_TEMP] ?: 29,
            cachedFeelsLikeC = p[KEY_WX_FEELS] ?: 30,
            cachedHighC = p[KEY_WX_HIGH] ?: 33,
            cachedLowC = p[KEY_WX_LOW] ?: 23,
            cachedHumidity = p[KEY_WX_HUM] ?: 48,
            cachedPressure = p[KEY_WX_PRESS] ?: 1013,
            cachedWind = p[KEY_WX_WIND] ?: 14,
            cachedWindDir = p[KEY_WX_WIND_DIR] ?: 320,
            cachedCloud = p[KEY_WX_CLOUD] ?: 10,
            cachedRainProb = p[KEY_WX_RAIN] ?: 0,
            cachedPrecipMm = p[KEY_WX_PRECIP] ?: 0.0,
            cachedUvIndex = p[KEY_WX_UV] ?: 5.0,
            cachedSunrise = p[KEY_WX_SUNRISE] ?: "06:35",
            cachedSunset = p[KEY_WX_SUNSET] ?: "17:42",
            cachedAqi = p[KEY_WX_AQI] ?: 38,
            cachedWmo = p[KEY_WX_WMO] ?: 0,
            cachedIsDay = p[KEY_WX_IS_DAY] ?: true
        )
    }

    suspend fun getSnapshot(context: Context): AddonSettings = flow(context).first()

    suspend fun update(context: Context, block: (MutablePreferences) -> Unit) {
        context.addonDataStore.edit(block)
    }

    private fun serializeCities(cities: List<CityPreset>): String {
        val arr = JSONArray()
        cities.take(10).forEach { c ->
            arr.put(JSONObject().apply {
                put("en", c.nameEn); put("ar", c.nameAr); put("lat", c.lat); put("lon", c.lon); put("country", c.country)
            })
        }
        return arr.toString()
    }

    private fun serializeCustomEvents(events: List<CustomCountdownEvent>): String {
        val arr = JSONArray()
        events.take(25).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("title", e.title); put("dateIso", e.dateIso); put("targetPod", e.targetPod)
            })
        }
        return arr.toString()
    }

    suspend fun addCustomEvent(context: Context, title: String, dateIso: String, targetPod: Int) {
        val current = getSnapshot(context).customEvents().toMutableList()
        if (targetPod == 0 || targetPod == 1) {
            for (i in current.indices) {
                if (current[i].targetPod == targetPod) current[i] = current[i].copy(targetPod = -1)
            }
        }
        current.add(CustomCountdownEvent(UUID.randomUUID().toString(), title.trim(), dateIso, targetPod))
        update(context) { it[KEY_CUSTOM_EVENTS] = serializeCustomEvents(current) }
    }

    suspend fun pinCustomEvent(context: Context, eventId: String, targetPod: Int) {
        val current = getSnapshot(context).customEvents().map { ev ->
            when {
                ev.id == eventId -> ev.copy(targetPod = targetPod)
                targetPod >= 0 && ev.targetPod == targetPod -> ev.copy(targetPod = -1)
                else -> ev
            }
        }
        update(context) { it[KEY_CUSTOM_EVENTS] = serializeCustomEvents(current) }
    }

    suspend fun removeCustomEvent(context: Context, eventId: String) {
        val current = getSnapshot(context).customEvents().filterNot { it.id == eventId }
        update(context) { it[KEY_CUSTOM_EVENTS] = serializeCustomEvents(current) }
    }

    suspend fun addSavedCity(context: Context, city: CityPreset): Boolean {
        val current = getSnapshot(context).savedCities().toMutableList()
        val exists = current.any { it.nameEn.equals(city.nameEn, ignoreCase = true) }
        if (!exists && current.size >= 10) return false
        if (!exists) current.add(city)
        update(context) {
            it[KEY_SAVED_CITIES] = serializeCities(current)
            it[KEY_CITY_EN] = city.nameEn; it[KEY_CITY_AR] = city.nameAr
            it[KEY_LAT] = city.lat; it[KEY_LON] = city.lon
        }
        return true
    }

    suspend fun removeSavedCity(context: Context, city: CityPreset) {
        val snap = getSnapshot(context)
        val current = snap.savedCities().filterNot { it.nameEn.equals(city.nameEn, ignoreCase = true) }
        if (current.isEmpty()) return
        update(context) {
            it[KEY_SAVED_CITIES] = serializeCities(current)
            if (snap.cityNameEn.equals(city.nameEn, ignoreCase = true)) {
                val first = current.first()
                it[KEY_CITY_EN] = first.nameEn; it[KEY_CITY_AR] = first.nameAr
                it[KEY_LAT] = first.lat; it[KEY_LON] = first.lon
            }
        }
    }

    suspend fun setLanguage(context: Context, isArabic: Boolean) = update(context) { it[KEY_IS_ARABIC] = isArabic }
    suspend fun setWatchAccent(context: Context, color: Int) = update(context) { it[KEY_WATCH_ACCENT] = color }
    suspend fun setWatchBezel(context: Context, styleId: Int) = update(context) { it[KEY_WATCH_BEZEL] = styleId.coerceIn(0, 3) }
    suspend fun setWatchDial(context: Context, styleId: Int) = update(context) { it[KEY_WATCH_DIAL] = styleId.coerceIn(0, 4) }
    suspend fun setWatchShowHijriWindow(context: Context, show: Boolean) = update(context) { it[KEY_WATCH_HIJRI_WIN] = show }
    suspend fun setWatchShowBottomDatePill(context: Context, show: Boolean) = update(context) { it[KEY_WATCH_BOTTOM_PILL] = show }
    suspend fun setWatchLiveSeconds(context: Context, enabled: Boolean) = update(context) { it[KEY_WATCH_LIVE_SEC] = enabled }
    suspend fun setGlassLevel(context: Context, level: Int) = update(context) { it[KEY_GLASS_LEVEL] = level.coerceIn(0, 2) }
    suspend fun setOtaManifestUrl(context: Context, url: String) = update(context) { it[KEY_OTA_URL] = url.trim() }
    suspend fun setCity(context: Context, city: CityPreset) = update(context) {
        it[KEY_CITY_EN] = city.nameEn; it[KEY_CITY_AR] = city.nameAr
        it[KEY_LAT] = city.lat; it[KEY_LON] = city.lon
    }
    suspend fun updateGpsCoordinates(context: Context, lat: Double, lon: Double) = update(context) {
        it[KEY_LAT] = lat
        it[KEY_LON] = lon
    }
    suspend fun setPrayerMethod(context: Context, id: String) = update(context) { it[KEY_PRAYER_METHOD] = id }
    suspend fun setHanafiAsr(context: Context, hanafi: Boolean) = update(context) { it[KEY_HANAFI_ASR] = hanafi }
    suspend fun setHighLatRule(context: Context, id: String) = update(context) { it[KEY_HIGH_LAT_RULE] = id }
    suspend fun setOffsets(context: Context, offsets: List<Int>) = update(context) {
        it[KEY_OFF_FAJR] = offsets.getOrElse(0) { 0 }.coerceIn(-15, 15)
        it[KEY_OFF_DHUHR] = offsets.getOrElse(1) { 0 }.coerceIn(-15, 15)
        it[KEY_OFF_ASR] = offsets.getOrElse(2) { 0 }.coerceIn(-15, 15)
        it[KEY_OFF_MAGHRIB] = offsets.getOrElse(3) { 0 }.coerceIn(-15, 15)
        it[KEY_OFF_ISHA] = offsets.getOrElse(4) { 0 }.coerceIn(-15, 15)
    }
    suspend fun setVoiceAlerts(context: Context, enabled: Boolean) = update(context) { it[KEY_VOICE_ALERTS] = enabled }
    suspend fun setHijriOffset(context: Context, offset: Int) = update(context) { it[KEY_HIJRI_OFFSET] = offset.coerceIn(-2, 2) }
    suspend fun setMoeWestern(context: Context, western: Boolean) = update(context) { it[KEY_MOE_WESTERN] = western }
    suspend fun setIncludeGovHolidays(context: Context, include: Boolean) = update(context) { it[KEY_INCLUDE_GOV] = include }
    suspend fun setMoeCalendarUrl(context: Context, url: String) = update(context) { it[KEY_MOE_CAL_URL] = url.trim() }
    suspend fun saveSyncedSchoolCalendar(context: Context, json: String, source: String, timestampMs: Long) = update(context) {
        it[KEY_SCHOOL_CACHE_JSON] = json
        it[KEY_SCHOOL_SYNC_SRC] = source
        it[KEY_SCHOOL_SYNC_MS] = timestampMs
    }
    suspend fun clearSyncedSchoolCalendar(context: Context) = update(context) {
        it[KEY_SCHOOL_CACHE_JSON] = ""
        it[KEY_SCHOOL_SYNC_SRC] = ""
        it[KEY_SCHOOL_SYNC_MS] = 0L
    }
    suspend fun setPodCustom(context: Context, index: Int, enabled: Boolean, title: String, targetMs: Long) = update(context) {
        if (index == 0) {
            it[KEY_POD0_ON] = enabled; it[KEY_POD0_TITLE] = title; it[KEY_POD0_MS] = targetMs
        } else {
            it[KEY_POD1_ON] = enabled; it[KEY_POD1_TITLE] = title; it[KEY_POD1_MS] = targetMs
        }
    }
    suspend fun cacheWeather(
        context: Context,
        tempC: Int, feelsLikeC: Int, highC: Int, lowC: Int,
        humidity: Int, pressure: Int, wind: Int, windDir: Int, cloud: Int,
        rainProb: Int, precipMm: Double, uvIndex: Double,
        sunrise: String, sunset: String, aqi: Int, wmo: Int, isDay: Boolean
    ) = update(context) {
        it[KEY_WX_TEMP] = tempC; it[KEY_WX_FEELS] = feelsLikeC
        it[KEY_WX_HIGH] = highC; it[KEY_WX_LOW] = lowC
        it[KEY_WX_HUM] = humidity; it[KEY_WX_PRESS] = pressure
        it[KEY_WX_WIND] = wind; it[KEY_WX_WIND_DIR] = windDir
        it[KEY_WX_CLOUD] = cloud; it[KEY_WX_RAIN] = rainProb
        it[KEY_WX_PRECIP] = precipMm; it[KEY_WX_UV] = uvIndex
        it[KEY_WX_SUNRISE] = sunrise; it[KEY_WX_SUNSET] = sunset
        it[KEY_WX_AQI] = aqi; it[KEY_WX_WMO] = wmo; it[KEY_WX_IS_DAY] = isDay
    }
}
