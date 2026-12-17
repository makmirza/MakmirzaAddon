package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.wisdomDataStore by preferencesDataStore(name = "makmirza_wisdom_prefs")

data class WisdomEntry(
    val id: String,
    val textAr: String,
    val sourceAr: String,
    val textEn: String,
    val sourceEn: String,
    val isCustom: Boolean = false
)

val BUILTIN_WISDOM = listOf(
    WisdomEntry(
        id = "rad_28",
        textAr = "﴿أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ﴾",
        sourceAr = "سورة الرعد: ٢٨",
        textEn = "Verily, in the remembrance of Allah do hearts find rest.",
        sourceEn = "Surah Ar-Ra'd 13:28"
    ),
    WisdomEntry(
        id = "sharh_5",
        textAr = "﴿فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾",
        sourceAr = "سورة الشرح: ٥-٦",
        textEn = "For indeed, with hardship comes ease. Indeed, with hardship comes ease.",
        sourceEn = "Surah Ash-Sharh 94:5-6"
    ),
    WisdomEntry(
        id = "talaq_3",
        textAr = "﴿وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ﴾",
        sourceAr = "سورة الطلاق: ٣",
        textEn = "And whoever relies upon Allah — then He is sufficient for him.",
        sourceEn = "Surah At-Talaq 65:3"
    ),
    WisdomEntry(
        id = "baqarah_286",
        textAr = "﴿لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا﴾",
        sourceAr = "سورة البقرة: ٢٨٦",
        textEn = "Allah does not burden a soul beyond that it can bear.",
        sourceEn = "Surah Al-Baqarah 2:286"
    ),
    WisdomEntry(
        id = "taha_114",
        textAr = "﴿وَقُل رَّبِّ زِدْنِي عِلْمًا﴾",
        sourceAr = "سورة طه: ١١٤",
        textEn = "And say: My Lord, increase me in knowledge.",
        sourceEn = "Surah Ta-Ha 20:114"
    ),
    WisdomEntry(
        id = "duha_5",
        textAr = "﴿وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰ﴾",
        sourceAr = "سورة الضحى: ٥",
        textEn = "And your Lord is going to give you, and you will be satisfied.",
        sourceEn = "Surah Ad-Duha 93:5"
    ),
    WisdomEntry(
        id = "baqarah_153",
        textAr = "﴿إِنَّ اللَّهَ مَعَ الصَّابِرِينَ﴾",
        sourceAr = "سورة البقرة: ١٥٣",
        textEn = "Indeed, Allah is with the patient.",
        sourceEn = "Surah Al-Baqarah 2:153"
    ),
    WisdomEntry(
        id = "baqarah_201",
        textAr = "﴿رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ﴾",
        sourceAr = "سورة البقرة: ٢٠١",
        textEn = "Our Lord, grant us good in this world and good in the Hereafter.",
        sourceEn = "Surah Al-Baqarah 2:201"
    ),
    WisdomEntry(
        id = "hadith_ilm",
        textAr = "من سلك طريقاً يلتمس فيه علماً سهّل الله له به طريقاً إلى الجنة",
        sourceAr = "حديث شريف — رواه مسلم",
        textEn = "Whoever travels a path in search of knowledge, Allah makes easy for him a path to Paradise.",
        sourceEn = "Sahih Muslim"
    ),
    WisdomEntry(
        id = "hikmah_time",
        textAr = "الوقتُ كالسيفِ إن لم تقطعهُ قطعك",
        sourceAr = "حكمة عربية مأثورة",
        textEn = "Time is like a sword: if you do not cut it with purpose, it cuts you.",
        sourceEn = "Classical Arabic Maxim"
    )
)

data class WisdomState(
    val entries: List<WisdomEntry> = BUILTIN_WISDOM,
    val activeIndex: Int = 0,
    val bookmarkedIds: Set<String> = emptySet()
) {
    fun current(): WisdomEntry = entries[activeIndex.coerceIn(0, entries.lastIndex)]
    fun isBookmarked(id: String): Boolean = bookmarkedIds.contains(id)
}

object WisdomStore {
    private val KEY_ACTIVE_IDX = intPreferencesKey("wisdom_active_idx")
    private val KEY_BOOKMARKS = stringPreferencesKey("wisdom_bookmarks_json")
    private val KEY_CUSTOM = stringPreferencesKey("wisdom_custom_json")

    fun flow(context: Context): Flow<WisdomState> = context.wisdomDataStore.data.map { p ->
        val all = BUILTIN_WISDOM + parseCustom(p[KEY_CUSTOM] ?: "")
        val idx = (p[KEY_ACTIVE_IDX] ?: 0).coerceIn(0, all.lastIndex)
        WisdomState(
            entries = all,
            activeIndex = idx,
            bookmarkedIds = parseSet(p[KEY_BOOKMARKS] ?: "")
        )
    }

    suspend fun getSnapshot(context: Context): WisdomState = flow(context).first()

    suspend fun navigate(context: Context, delta: Int) {
        context.wisdomDataStore.edit { p ->
            val all = BUILTIN_WISDOM + parseCustom(p[KEY_CUSTOM] ?: "")
            val cur = (p[KEY_ACTIVE_IDX] ?: 0).coerceIn(0, all.lastIndex)
            p[KEY_ACTIVE_IDX] = ((cur + delta) % all.size + all.size) % all.size
        }
    }

    suspend fun selectIndex(context: Context, index: Int) {
        context.wisdomDataStore.edit { p ->
            val all = BUILTIN_WISDOM + parseCustom(p[KEY_CUSTOM] ?: "")
            p[KEY_ACTIVE_IDX] = index.coerceIn(0, all.lastIndex)
        }
    }

    suspend fun toggleBookmark(context: Context, id: String) {
        context.wisdomDataStore.edit { p ->
            val set = parseSet(p[KEY_BOOKMARKS] ?: "").toMutableSet()
            if (!set.add(id)) set.remove(id)
            p[KEY_BOOKMARKS] = JSONArray(set.toList()).toString()
        }
    }

    suspend fun addCustom(context: Context, textAr: String, source: String) {
        val clean = textAr.trim()
        if (clean.isBlank()) return
        context.wisdomDataStore.edit { p ->
            val custom = parseCustom(p[KEY_CUSTOM] ?: "").toMutableList()
            val entry = WisdomEntry(
                id = "cw_${UUID.randomUUID().toString().take(8)}",
                textAr = clean,
                sourceAr = source.trim().ifBlank { "مختاراتي" },
                textEn = clean,
                sourceEn = source.trim().ifBlank { "Personal Selection" },
                isCustom = true
            )
            custom.add(entry)
            p[KEY_CUSTOM] = serializeCustom(custom.take(20))
            p[KEY_ACTIVE_IDX] = BUILTIN_WISDOM.size + custom.size - 1
        }
    }

    suspend fun deleteCustom(context: Context, id: String) {
        context.wisdomDataStore.edit { p ->
            val custom = parseCustom(p[KEY_CUSTOM] ?: "").filterNot { it.id == id }
            p[KEY_CUSTOM] = serializeCustom(custom)
            val total = BUILTIN_WISDOM.size + custom.size
            p[KEY_ACTIVE_IDX] = (p[KEY_ACTIVE_IDX] ?: 0).coerceIn(0, (total - 1).coerceAtLeast(0))
        }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val p = context.wisdomDataStore.data.first()
        return JSONObject().apply {
            put("activeIdx", p[KEY_ACTIVE_IDX] ?: 0)
            put("bookmarks", p[KEY_BOOKMARKS] ?: "")
            put("custom", p[KEY_CUSTOM] ?: "")
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        context.wisdomDataStore.edit { p ->
            if (obj.has("activeIdx")) p[KEY_ACTIVE_IDX] = obj.optInt("activeIdx", 0)
            if (obj.has("bookmarks")) p[KEY_BOOKMARKS] = obj.optString("bookmarks", "")
            if (obj.has("custom")) p[KEY_CUSTOM] = obj.optString("custom", "")
        }
    }

    private fun serializeCustom(list: List<WisdomEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("textAr", e.textAr); put("sourceAr", e.sourceAr)
            })
        }
        return arr.toString()
    }

    private fun parseCustom(json: String): List<WisdomEntry> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val res = ArrayList<WisdomEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val t = o.optString("textAr", "")
                val s = o.optString("sourceAr", "مختاراتي")
                if (t.isNotBlank()) {
                    res.add(WisdomEntry(o.optString("id", "cw_$i"), t, s, t, s, isCustom = true))
                }
            }
            res
        } catch (_: Throwable) { emptyList() }
    }

    private fun parseSet(json: String): Set<String> {
        if (json.isBlank()) return emptySet()
        return try {
            val arr = JSONArray(json)
            val res = LinkedHashSet<String>()
            for (i in 0 until arr.length()) res.add(arr.getString(i))
            res
        } catch (_: Throwable) { emptySet() }
    }
}
