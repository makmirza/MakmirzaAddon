package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.YearMonth
import java.util.UUID

private val Context.tasbeehDataStore by preferencesDataStore(name = "makmirza_tasbeeh_prefs")

data class ZikrItem(
    val id: String,
    val textAr: String,
    val shortTitleAr: String,
    val titleEn: String,
    val virtueAr: String,
    val virtueEn: String,
    val target: Int = 100,
    val sessionCount: Int = 0,
    val lifetimeCount: Long = 0L,
    val isCustom: Boolean = false
)

data class TasbeehState(
    val activeZikrId: String = "tahlil",
    val items: List<ZikrItem> = DEFAULT_ZIKR_LIST,
    val monthlyCounts: Map<String, Map<String, Long>> = emptyMap(), // "YYYY-MM" -> (zikrId -> count)
    val vibrateEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val volumeKeysEnabled: Boolean = true
) {
    fun activeItem(): ZikrItem = items.firstOrNull { it.id == activeZikrId } ?: items.first()
    fun customCount(): Int = items.count { it.isCustom }
    fun totalForMonth(monthKey: String): Long = monthlyCounts[monthKey]?.values?.sum() ?: 0L
    fun countForZikrInMonth(monthKey: String, zikrId: String): Long = monthlyCounts[monthKey]?.get(zikrId) ?: 0L
}

val DEFAULT_ZIKR_LIST = listOf(
    ZikrItem(
        id = "tahlil",
        textAr = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير",
        shortTitleAr = "لا إله إلا الله وحده",
        titleEn = "La ilaha illallah wahdahu...",
        virtueAr = "من قالها في يوم مائة مرة كانت له عدل عشر رقاب، وكتبت له مائة حسنة، وكانت له حرزاً من الشيطان.",
        virtueEn = "100x daily equals freeing 10 slaves, records 100 good deeds, and shields you all day."
    ),
    ZikrItem(
        id = "salawat",
        textAr = "اللهم صلِّ وسلِّم على سيدنا محمد",
        shortTitleAr = "الصلاة على النبي ﷺ",
        titleEn = "Salawat upon Prophet ﷺ",
        virtueAr = "قال ﷺ: من صلّى عليّ صلاةً واحدةً صلّى الله عليه بها عشراً، ورفعه بها عشر درجات.",
        virtueEn = "Whoever sends blessings upon the Prophet ﷺ once, Allah sends blessings upon him tenfold."
    ),
    ZikrItem(
        id = "hawqala",
        textAr = "لا حول ولا قوة إلا بالله",
        shortTitleAr = "لا حول ولا قوة إلا بالله",
        titleEn = "La hawla wa la quwwata",
        virtueAr = "كنزٌ من كنوز الجنة، وباب من أبوابها، وشفاءٌ للهم والضيق.",
        virtueEn = "A treasure from the treasures of Paradise and relief from hardship."
    ),
    ZikrItem(
        id = "subhan",
        textAr = "سبحان الله وبحمده",
        shortTitleAr = "سبحان الله وبحمده",
        titleEn = "SubhanAllah wa bihamdihi",
        virtueAr = "من قالها في يوم مائة مرة حُطَّت خطاياه وإن كانت مثل زبد البحر.",
        virtueEn = "100x daily wipes away sins even if they are like the foam of the sea."
    ),
    ZikrItem(
        id = "kalimatan",
        textAr = "سبحان الله وبحمده، سبحان الله العظيم",
        shortTitleAr = "سبحان الله العظيم",
        titleEn = "SubhanAllah al-Azim",
        virtueAr = "كلمتان خفيفتان على اللسان، ثقيلتان في الميزان، حبيبتان إلى الرحمن.",
        virtueEn = "Light on the tongue, heavy on the scale of deeds, beloved to the Most Merciful."
    ),
    ZikrItem(
        id = "istighfar",
        textAr = "أستغفر الله العظيم وأتوب إليه",
        shortTitleAr = "الاستغفار",
        titleEn = "Astaghfirullah al-Azim",
        virtueAr = "طوبى لمن وجد في صحيفته استغفاراً كثيراً؛ يفتح أبواب الرزق والفرج.",
        virtueEn = "Glad tidings to the one who finds abundant Istighfar in his record of deeds."
    ),
    ZikrItem(
        id = "baqiyat",
        textAr = "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر",
        shortTitleAr = "الباقيات الصالحات",
        titleEn = "Al-Baqiyat Al-Salihat",
        virtueAr = "أحبّ الكلام إلى الله أربع، وهنّ غراس الجنة وخيراً مما طلعت عليه الشمس.",
        virtueEn = "The four phrases most beloved to Allah and the trees planted in Paradise."
    ),
    ZikrItem(
        id = "yunus",
        textAr = "لا إله إلا أنت سبحانك إني كنت من الظالمين",
        shortTitleAr = "دعوة ذي النون",
        titleEn = "Dua of Prophet Yunus",
        virtueAr = "دعوة ذي النون؛ لم يدعُ بها رجلٌ مسلم في شيء قط إلا استجاب الله له.",
        virtueEn = "No believer supplicates with these words in distress except that Allah responds."
    )
)

data class IncrementResult(
    val newSessionCount: Int,
    val newLifetimeCount: Long,
    val target: Int,
    val zikr: ZikrItem
)

object TasbeehStore {
    private val KEY_ACTIVE_ID = stringPreferencesKey("active_zikr_id")
    private val KEY_ITEMS_JSON = stringPreferencesKey("zikr_items_json")
    private val KEY_MONTHLY_JSON = stringPreferencesKey("monthly_stats_json")
    private val KEY_VIBRATE = booleanPreferencesKey("tasbeeh_vibrate")
    private val KEY_SOUND = booleanPreferencesKey("tasbeeh_sound")
    private val KEY_VOL_KEYS = booleanPreferencesKey("tasbeeh_vol_keys")

    fun currentMonthKey(): String = YearMonth.now().toString() // e.g. "2026-11"

    fun flow(context: Context): Flow<TasbeehState> = context.tasbeehDataStore.data.map { p ->
        val items = parseItems(p[KEY_ITEMS_JSON] ?: "")
        val activeId = p[KEY_ACTIVE_ID] ?: items.first().id
        val monthly = parseMonthly(p[KEY_MONTHLY_JSON] ?: "")
        TasbeehState(
            activeZikrId = if (items.any { it.id == activeId }) activeId else items.first().id,
            items = items,
            monthlyCounts = monthly,
            vibrateEnabled = p[KEY_VIBRATE] ?: true,
            soundEnabled = p[KEY_SOUND] ?: false,
            volumeKeysEnabled = p[KEY_VOL_KEYS] ?: true
        )
    }

    suspend fun getSnapshot(context: Context): TasbeehState = flow(context).first()

    suspend fun selectActive(context: Context, zikrId: String) {
        context.tasbeehDataStore.edit { it[KEY_ACTIVE_ID] = zikrId }
    }

    suspend fun incrementActive(context: Context): IncrementResult {
        val monthKey = currentMonthKey()
        var result: IncrementResult? = null
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").toMutableList()
            val activeId = p[KEY_ACTIVE_ID] ?: items.first().id
            val idx = items.indexOfFirst { it.id == activeId }.let { if (it < 0) 0 else it }
            val cur = items[idx]
            val updated = cur.copy(
                sessionCount = cur.sessionCount + 1,
                lifetimeCount = cur.lifetimeCount + 1L
            )
            items[idx] = updated
            p[KEY_ITEMS_JSON] = serializeItems(items)

            val monthly = parseMonthly(p[KEY_MONTHLY_JSON] ?: "").mapValues { it.value.toMutableMap() }.toMutableMap()
            val monthMap = monthly.getOrPut(monthKey) { mutableMapOf() }
            monthMap[cur.id] = (monthMap[cur.id] ?: 0L) + 1L
            p[KEY_MONTHLY_JSON] = serializeMonthly(monthly)

            result = IncrementResult(updated.sessionCount, updated.lifetimeCount, updated.target, updated)
        }
        ActivityStatsStore.recordTasbeeh(context, 1)
        return result!!
    }

    suspend fun resetActiveSession(context: Context): Int {
        var previousCount = 0
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").toMutableList()
            val activeId = p[KEY_ACTIVE_ID] ?: items.first().id
            val idx = items.indexOfFirst { it.id == activeId }.let { if (it < 0) 0 else it }
            previousCount = items[idx].sessionCount
            items[idx] = items[idx].copy(sessionCount = 0)
            p[KEY_ITEMS_JSON] = serializeItems(items)
        }
        return previousCount
    }

    suspend fun restoreActiveSession(context: Context, countToRestore: Int) {
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").toMutableList()
            val activeId = p[KEY_ACTIVE_ID] ?: items.first().id
            val idx = items.indexOfFirst { it.id == activeId }.let { if (it < 0) 0 else it }
            items[idx] = items[idx].copy(sessionCount = countToRestore.coerceAtLeast(0))
            p[KEY_ITEMS_JSON] = serializeItems(items)
        }
    }

    suspend fun cycleActive(context: Context, step: Int) {
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "")
            val activeId = p[KEY_ACTIVE_ID] ?: items.first().id
            val idx = items.indexOfFirst { it.id == activeId }.let { if (it < 0) 0 else it }
            val nextIdx = ((idx + step) % items.size + items.size) % items.size
            p[KEY_ACTIVE_ID] = items[nextIdx].id
        }
    }

    suspend fun updateTarget(context: Context, zikrId: String, newTarget: Int) {
        val safeTarget = newTarget.coerceIn(1, 100000)
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").map { item ->
                if (item.id == zikrId) item.copy(target = safeTarget) else item
            }
            p[KEY_ITEMS_JSON] = serializeItems(items)
        }
    }

    suspend fun addCustomZikr(context: Context, text: String, target: Int): Boolean {
        val clean = text.trim()
        if (clean.isBlank()) return false
        var added = false
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").toMutableList()
            if (items.count { it.isCustom } < 4) {
                val newItem = ZikrItem(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    textAr = clean,
                    shortTitleAr = if (clean.length > 22) clean.take(21) + "…" else clean,
                    titleEn = if (clean.length > 24) clean.take(23) + "…" else clean,
                    virtueAr = "الذكر المستمر يطمئن به القلب ويُرفع به الدرجات.",
                    virtueEn = "Consistent remembrance brings tranquility to the heart.",
                    target = target.coerceIn(1, 100000),
                    isCustom = true
                )
                items.add(newItem)
                p[KEY_ITEMS_JSON] = serializeItems(items)
                p[KEY_ACTIVE_ID] = newItem.id
                added = true
            }
        }
        return added
    }

    suspend fun deleteCustomZikr(context: Context, zikrId: String) {
        context.tasbeehDataStore.edit { p ->
            val items = parseItems(p[KEY_ITEMS_JSON] ?: "").filterNot { it.id == zikrId && it.isCustom }
            p[KEY_ITEMS_JSON] = serializeItems(items)
            if (p[KEY_ACTIVE_ID] == zikrId) {
                p[KEY_ACTIVE_ID] = items.first().id
            }
        }
    }

    suspend fun setVibrate(context: Context, enabled: Boolean) {
        context.tasbeehDataStore.edit { it[KEY_VIBRATE] = enabled }
    }

    suspend fun setSound(context: Context, enabled: Boolean) {
        context.tasbeehDataStore.edit { it[KEY_SOUND] = enabled }
    }

    suspend fun setVolumeKeys(context: Context, enabled: Boolean) {
        context.tasbeehDataStore.edit { it[KEY_VOL_KEYS] = enabled }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val p = context.tasbeehDataStore.data.first()
        return JSONObject().apply {
            put("activeId", p[KEY_ACTIVE_ID] ?: "")
            put("itemsJson", p[KEY_ITEMS_JSON] ?: "")
            put("monthlyJson", p[KEY_MONTHLY_JSON] ?: "")
            put("vibrate", p[KEY_VIBRATE] ?: true)
            put("sound", p[KEY_SOUND] ?: false)
            put("volKeys", p[KEY_VOL_KEYS] ?: true)
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.tasbeehDataStore.edit { p ->
            obj.optString("activeId", "").takeIf { it.isNotBlank() }?.let { p[KEY_ACTIVE_ID] = it }
            obj.optString("itemsJson", "").takeIf { it.isNotBlank() }?.let { p[KEY_ITEMS_JSON] = it }
            obj.optString("monthlyJson", "").takeIf { it.isNotBlank() }?.let { p[KEY_MONTHLY_JSON] = it }
            if (obj.has("vibrate")) p[KEY_VIBRATE] = obj.optBoolean("vibrate", true)
            if (obj.has("sound")) p[KEY_SOUND] = obj.optBoolean("sound", false)
            if (obj.has("volKeys")) p[KEY_VOL_KEYS] = obj.optBoolean("volKeys", true)
        }
    }

    private fun serializeItems(items: List<ZikrItem>): String {
        val arr = JSONArray()
        items.forEach { z ->
            arr.put(JSONObject().apply {
                put("id", z.id)
                put("textAr", z.textAr)
                put("shortTitleAr", z.shortTitleAr)
                put("titleEn", z.titleEn)
                put("virtueAr", z.virtueAr)
                put("virtueEn", z.virtueEn)
                put("target", z.target)
                put("session", z.sessionCount)
                put("lifetime", z.lifetimeCount)
                put("custom", z.isCustom)
            })
        }
        return arr.toString()
    }

    private fun parseItems(json: String): List<ZikrItem> {
        if (json.isBlank()) return DEFAULT_ZIKR_LIST
        return try {
            val arr = JSONArray(json)
            val savedMap = LinkedHashMap<String, ZikrItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id", "")
                if (id.isBlank()) continue
                savedMap[id] = ZikrItem(
                    id = id,
                    textAr = o.optString("textAr", ""),
                    shortTitleAr = o.optString("shortTitleAr", ""),
                    titleEn = o.optString("titleEn", ""),
                    virtueAr = o.optString("virtueAr", ""),
                    virtueEn = o.optString("virtueEn", ""),
                    target = o.optInt("target", 100).coerceIn(1, 100000),
                    sessionCount = o.optInt("session", 0).coerceAtLeast(0),
                    lifetimeCount = o.optLong("lifetime", 0L).coerceAtLeast(0L),
                    isCustom = o.optBoolean("custom", false)
                )
            }
            val merged = ArrayList<ZikrItem>()
            for (def in DEFAULT_ZIKR_LIST) {
                val s = savedMap[def.id]
                merged.add(
                    if (s != null) def.copy(target = s.target, sessionCount = s.sessionCount, lifetimeCount = s.lifetimeCount)
                    else def
                )
            }
            savedMap.values.filter { it.isCustom }.take(4).forEach { merged.add(it) }
            merged
        } catch (_: Throwable) {
            DEFAULT_ZIKR_LIST
        }
    }

    private fun serializeMonthly(map: Map<String, Map<String, Long>>): String {
        val root = JSONObject()
        map.forEach { (month, counts) ->
            val mObj = JSONObject()
            counts.forEach { (zikrId, c) -> mObj.put(zikrId, c) }
            root.put(month, mObj)
        }
        return root.toString()
    }

    private fun parseMonthly(json: String): Map<String, Map<String, Long>> {
        if (json.isBlank()) return emptyMap()
        return try {
            val root = JSONObject(json)
            val res = LinkedHashMap<String, Map<String, Long>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val month = keys.next()
                val mObj = root.optJSONObject(month) ?: continue
                val inner = LinkedHashMap<String, Long>()
                val zKeys = mObj.keys()
                while (zKeys.hasNext()) {
                    val zid = zKeys.next()
                    inner[zid] = mObj.optLong(zid, 0L)
                }
                res[month] = inner
            }
            res
        } catch (_: Throwable) {
            emptyMap()
        }
    }
}
