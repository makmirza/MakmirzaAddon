package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.makmirza.addon.engines.PrayerSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.LocalDate
import java.util.Calendar

private val Context.athkarDataStore by preferencesDataStore(name = "makmirza_athkar_prefs")

enum class AthkarPeriod { MORNING, EVENING }
enum class AthkarMode { AUTO, MORNING, EVENING }

data class AthkarEntry(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val morningAr: String,
    val eveningAr: String,
    val summaryEn: String,
    val target: Int
) {
    fun textFor(period: AthkarPeriod): String =
        if (period == AthkarPeriod.MORNING) morningAr else eveningAr
}

data class AthkarState(
    val mode: AthkarMode = AthkarMode.AUTO,
    val dayKey: String = LocalDate.now().toString(),
    val morningIndex: Int = 0,
    val eveningIndex: Int = 0,
    val progressMap: Map<String, Int> = emptyMap()
) {
    fun resolvedPeriod(prayer: PrayerSnapshot): AthkarPeriod = when (mode) {
        AthkarMode.MORNING -> AthkarPeriod.MORNING
        AthkarMode.EVENING -> AthkarPeriod.EVENING
        AthkarMode.AUTO -> {
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val fajrMin = prayer.fajrMin
            val asrMin = prayer.prayerMinutes.getOrElse(2) { 920 }
            if (nowMin in fajrMin until asrMin) AthkarPeriod.MORNING else AthkarPeriod.EVENING
        }
    }

    fun keyFor(period: AthkarPeriod, id: String): String =
        (if (period == AthkarPeriod.MORNING) "M_" else "E_") + id

    fun countFor(period: AthkarPeriod, id: String): Int = progressMap[keyFor(period, id)] ?: 0

    fun currentIndex(period: AthkarPeriod): Int =
        (if (period == AthkarPeriod.MORNING) morningIndex else eveningIndex)
            .coerceIn(0, ATHKAR_DECK.lastIndex)

    fun completedEntries(period: AthkarPeriod): Int =
        ATHKAR_DECK.count { countFor(period, it.id) >= it.target }
}

val ATHKAR_DECK = listOf(
    AthkarEntry("kursi", "آية الكرسي", "Ayat al-Kursi",
        "قراءة آية الكرسي (البقرة: ٢٥٥) — حرز وحفظ بإذن الله حتى المساء.",
        "قراءة آية الكرسي (البقرة: ٢٥٥) — حرز وحفظ بإذن الله حتى الصباح.",
        "Recite Ayat al-Kursi (2:255) for divine protection through the day or night.", 1),
    AthkarEntry("muawwidhat", "الإخلاص والمعوذتان", "Al-Ikhlas, Al-Falaq & An-Nas",
        "قراءة سورة الإخلاص وسورة الفلق وسورة الناس ثلاث مرات.",
        "قراءة سورة الإخلاص وسورة الفلق وسورة الناس ثلاث مرات.",
        "Recite Al-Ikhlas, Al-Falaq, and An-Nas three times each.", 3),
    AthkarEntry("asbahna", "ذكر الإصباح والإمساء", "Opening Remembrance",
        "أصبحنا وأصبح الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير.",
        "أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير.",
        "Affirming sovereignty and praise belong solely to Allah.", 1),
    AthkarEntry("sayyid", "سيد الاستغفار", "Master Istighfar",
        "اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، أبوء لك بنعمتك عليّ وأبوء بذنبي فاغفر لي.",
        "اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، أبوء لك بنعمتك عليّ وأبوء بذنبي فاغفر لي.",
        "Acknowledging Allah's blessings and seeking sincere forgiveness.", 1),
    AthkarEntry("bismillah", "التحصين بسم الله", "Shielding in Allah's Name",
        "بسم الله الذي لا يضر مع اسمه شيء في الأرض ولا في السماء وهو السميع العليم.",
        "بسم الله الذي لا يضر مع اسمه شيء في الأرض ولا في السماء وهو السميع العليم.",
        "Seeking safeguard in the name of the All-Hearing, All-Knowing.", 3),
    AthkarEntry("raditu", "الرضا بالله والإسلام", "Contentment in Faith",
        "رضيت بالله رباً، وبالإسلام ديناً، وبمحمد ﷺ نبياً ورسولاً.",
        "رضيت بالله رباً، وبالإسلام ديناً، وبمحمد ﷺ نبياً ورسولاً.",
        "Renewing contentment with Allah, Islam, and Prophet Muhammad ﷺ.", 3),
    AthkarEntry("afiyah", "سؤال العافية", "Well-Being & Peace",
        "اللهم عافني في بدني، اللهم عافني في سمعي، اللهم عافني في بصري، لا إله إلا أنت.",
        "اللهم عافني في بدني، اللهم عافني في سمعي، اللهم عافني في بصري، لا إله إلا أنت.",
        "Asking Allah for sound health in body, hearing, and sight.", 3),
    AthkarEntry("hasbi", "التوكل على الله", "Reliance Upon Allah",
        "حسبي الله لا إله إلا هو، عليه توكلت وهو رب العرش العظيم.",
        "حسبي الله لا إله إلا هو، عليه توكلت وهو رب العرش العظيم.",
        "Placing complete trust in Allah, Lord of the Mighty Throne.", 7),
    AthkarEntry("salawat_athkar", "الصلاة على النبي ﷺ", "Blessings Upon Prophet ﷺ",
        "اللهم صلِّ وسلِّم على نبينا محمد ﷺ.",
        "اللهم صلِّ وسلِّم على نبينا محمد ﷺ.",
        "Sending peace and blessings upon Prophet Muhammad ﷺ ten times.", 10),
    AthkarEntry("subhan_athkar", "التسبيح والتهليل", "Glorification (100x)",
        "سبحان الله وبحمده.",
        "سبحان الله وبحمده.",
        "Concluding the daily remembrance with praise and glorification.", 100)
)

object AthkarStore {
    private val KEY_MODE = stringPreferencesKey("athkar_mode")
    private val KEY_DAY = stringPreferencesKey("athkar_day_key")
    private val KEY_M_IDX = intPreferencesKey("athkar_morning_idx")
    private val KEY_E_IDX = intPreferencesKey("athkar_evening_idx")
    private val KEY_PROGRESS = stringPreferencesKey("athkar_progress_json")

    fun flow(context: Context): Flow<AthkarState> = context.athkarDataStore.data.map { p ->
        val today = LocalDate.now().toString()
        val savedDay = p[KEY_DAY] ?: today
        val mode = try { AthkarMode.valueOf(p[KEY_MODE] ?: "AUTO") } catch (_: Throwable) { AthkarMode.AUTO }
        if (savedDay != today) {
            AthkarState(mode = mode, dayKey = today)
        } else {
            AthkarState(
                mode = mode,
                dayKey = savedDay,
                morningIndex = p[KEY_M_IDX] ?: 0,
                eveningIndex = p[KEY_E_IDX] ?: 0,
                progressMap = parseMap(p[KEY_PROGRESS] ?: "")
            )
        }
    }

    suspend fun getSnapshot(context: Context): AthkarState = flow(context).first()

    suspend fun setMode(context: Context, mode: AthkarMode) {
        context.athkarDataStore.edit { it[KEY_MODE] = mode.name }
    }

    suspend fun setIndex(context: Context, period: AthkarPeriod, index: Int) {
        val safe = index.coerceIn(0, ATHKAR_DECK.lastIndex)
        context.athkarDataStore.edit { p ->
            if (period == AthkarPeriod.MORNING) p[KEY_M_IDX] = safe else p[KEY_E_IDX] = safe
        }
    }

    suspend fun navigate(context: Context, period: AthkarPeriod, delta: Int) {
        context.athkarDataStore.edit { p ->
            val cur = if (period == AthkarPeriod.MORNING) (p[KEY_M_IDX] ?: 0) else (p[KEY_E_IDX] ?: 0)
            val next = ((cur + delta) % ATHKAR_DECK.size + ATHKAR_DECK.size) % ATHKAR_DECK.size
            if (period == AthkarPeriod.MORNING) p[KEY_M_IDX] = next else p[KEY_E_IDX] = next
        }
    }

    suspend fun tapCurrent(context: Context, period: AthkarPeriod): Boolean {
        val today = LocalDate.now().toString()
        var completedItem = false
        context.athkarDataStore.edit { p ->
            val map = if (p[KEY_DAY] == today) parseMap(p[KEY_PROGRESS] ?: "").toMutableMap() else mutableMapOf()
            p[KEY_DAY] = today

            val curIdx = (if (period == AthkarPeriod.MORNING) (p[KEY_M_IDX] ?: 0) else (p[KEY_E_IDX] ?: 0))
                .coerceIn(0, ATHKAR_DECK.lastIndex)
            val entry = ATHKAR_DECK[curIdx]
            val k = (if (period == AthkarPeriod.MORNING) "M_" else "E_") + entry.id
            val nextVal = ((map[k] ?: 0) + 1).coerceAtMost(entry.target)
            map[k] = nextVal
            p[KEY_PROGRESS] = serializeMap(map)

            if (nextVal >= entry.target) {
                completedItem = true
                if (curIdx < ATHKAR_DECK.lastIndex) {
                    val nextIdx = curIdx + 1
                    if (period == AthkarPeriod.MORNING) p[KEY_M_IDX] = nextIdx else p[KEY_E_IDX] = nextIdx
                }
            }
        }
        if (completedItem) ActivityStatsStore.recordAthkar(context, 1)
        return completedItem
    }

    suspend fun resetPeriod(context: Context, period: AthkarPeriod) {
        val today = LocalDate.now().toString()
        val prefix = if (period == AthkarPeriod.MORNING) "M_" else "E_"
        context.athkarDataStore.edit { p ->
            val map = parseMap(p[KEY_PROGRESS] ?: "").filterKeys { !it.startsWith(prefix) }
            p[KEY_DAY] = today
            p[KEY_PROGRESS] = serializeMap(map)
            if (period == AthkarPeriod.MORNING) p[KEY_M_IDX] = 0 else p[KEY_E_IDX] = 0
        }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val p = context.athkarDataStore.data.first()
        return JSONObject().apply {
            put("mode", p[KEY_MODE] ?: "AUTO")
            put("day", p[KEY_DAY] ?: "")
            put("mIdx", p[KEY_M_IDX] ?: 0)
            put("eIdx", p[KEY_E_IDX] ?: 0)
            put("progress", p[KEY_PROGRESS] ?: "")
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.athkarDataStore.edit { p ->
            obj.optString("mode", "").takeIf { it.isNotBlank() }?.let { p[KEY_MODE] = it }
            obj.optString("day", "").takeIf { it.isNotBlank() }?.let { p[KEY_DAY] = it }
            if (obj.has("mIdx")) p[KEY_M_IDX] = obj.optInt("mIdx", 0)
            if (obj.has("eIdx")) p[KEY_E_IDX] = obj.optInt("eIdx", 0)
            if (obj.has("progress")) p[KEY_PROGRESS] = obj.optString("progress", "")
        }
    }

    private fun serializeMap(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseMap(json: String): Map<String, Int> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val res = LinkedHashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                res[k] = obj.optInt(k, 0)
            }
            res
        } catch (_: Throwable) {
            emptyMap()
        }
    }
}
