package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.LocalDate

private val Context.activityStatsDataStore by preferencesDataStore(name = "makmirza_activity_stats_prefs")

data class DayActivityStats(
    val date: String,
    val tasbeeh: Int = 0,
    val quranPages: Int = 0,
    val hifzPages: Float = 0f,
    val athkarDone: Int = 0,
    val waterCups: Int = 0,
    val fastsCompleted: Int = 0
) {
    fun score(): Int {
        val tScore = (tasbeeh / 5).coerceAtMost(25)
        val qScore = (quranPages * 5).coerceAtMost(30)
        val hScore = (hifzPages * 15f).toInt().coerceAtMost(20)
        val aScore = (athkarDone * 2).coerceAtMost(15)
        val wScore = (waterCups * 2).coerceAtMost(15)
        val fScore = (fastsCompleted * 20).coerceAtMost(20)
        return (tScore + qScore + hScore + aScore + wScore + fScore).coerceIn(0, 100)
    }

    fun isActive(): Boolean =
        tasbeeh > 0 || quranPages > 0 || hifzPages > 0f || athkarDone > 0 || waterCups > 0 || fastsCompleted > 0
}

data class PeriodSummary(
    val tasbeeh: Int,
    val quranPages: Int,
    val hifzPages: Float,
    val athkarDone: Int,
    val waterCups: Int,
    val fastsCompleted: Int,
    val activeDays: Int,
    val totalDays: Int,
    val totalScore: Int
)

data class ActivityStatsState(
    val days: Map<String, DayActivityStats> = emptyMap()
) {
    fun dayFor(date: LocalDate): DayActivityStats {
        val key = date.toString()
        return days[key] ?: DayActivityStats(date = key)
    }

    fun today(): DayActivityStats = dayFor(LocalDate.now())

    fun lastNDays(n: Int): List<DayActivityStats> {
        val now = LocalDate.now()
        return ((n - 1) downTo 0).map { offset -> dayFor(now.minusDays(offset.toLong())) }
    }

    fun summary(daysCount: Int, offsetDays: Int = 0): PeriodSummary {
        val end = LocalDate.now().minusDays(offsetDays.toLong())
        var t = 0
        var q = 0
        var h = 0f
        var a = 0
        var w = 0
        var f = 0
        var act = 0
        var sc = 0
        for (i in 0 until daysCount) {
            val d = dayFor(end.minusDays(i.toLong()))
            t += d.tasbeeh
            q += d.quranPages
            h += d.hifzPages
            a += d.athkarDone
            w += d.waterCups
            f += d.fastsCompleted
            if (d.isActive()) act++
            sc += d.score()
        }
        return PeriodSummary(t, q, h, a, w, f, act, daysCount, sc)
    }

    fun currentStreak(): Int {
        var cursor = LocalDate.now()
        if (!dayFor(cursor).isActive()) {
            cursor = cursor.minusDays(1)
        }
        var streak = 0
        while (streak < 365 && dayFor(cursor).isActive()) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun bestDayInLast(n: Int): DayActivityStats? =
        lastNDays(n).filter { it.isActive() }.maxByOrNull { it.score() }
}

object ActivityStatsStore {
    private val KEY_DAYS_JSON = stringPreferencesKey("daily_stats_json")

    fun flow(context: Context): Flow<ActivityStatsState> = context.activityStatsDataStore.data.map { p ->
        ActivityStatsState(days = parseDays(p[KEY_DAYS_JSON] ?: ""))
    }

    suspend fun getSnapshot(context: Context): ActivityStatsState = flow(context).first()

    suspend fun recordTasbeeh(context: Context, delta: Int) {
        if (delta <= 0) return
        mutateToday(context) { it.copy(tasbeeh = it.tasbeeh + delta) }
    }

    suspend fun recordQuranPages(context: Context, pages: Int) {
        if (pages <= 0) return
        mutateToday(context) { it.copy(quranPages = it.quranPages + pages) }
    }

    suspend fun recordHifz(context: Context, pages: Float) {
        if (pages <= 0f) return
        mutateToday(context) { it.copy(hifzPages = it.hifzPages + pages) }
    }

    suspend fun recordAthkar(context: Context, count: Int) {
        if (count <= 0) return
        mutateToday(context) { it.copy(athkarDone = it.athkarDone + count) }
    }

    suspend fun setWaterCupsToday(context: Context, cups: Int) {
        mutateToday(context) { it.copy(waterCups = cups.coerceAtLeast(0)) }
    }

    suspend fun recordFastCompleted(context: Context) {
        mutateToday(context) { it.copy(fastsCompleted = it.fastsCompleted + 1) }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val raw = context.activityStatsDataStore.data.first()[KEY_DAYS_JSON] ?: ""
        return try {
            if (raw.isBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Throwable) {
            JSONObject()
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        val parsed = parseDays(obj.toString())
        context.activityStatsDataStore.edit { p ->
            p[KEY_DAYS_JSON] = serializeDays(parsed)
        }
    }

    private suspend fun mutateToday(context: Context, transform: (DayActivityStats) -> DayActivityStats) {
        val todayKey = LocalDate.now().toString()
        val cutoffKey = LocalDate.now().minusDays(365).toString()
        context.activityStatsDataStore.edit { p ->
            val map = parseDays(p[KEY_DAYS_JSON] ?: "").toMutableMap()
            val cur = map[todayKey] ?: DayActivityStats(date = todayKey)
            map[todayKey] = transform(cur)
            val pruned = map.filterKeys { it >= cutoffKey }
            p[KEY_DAYS_JSON] = serializeDays(pruned)
        }
    }

    private fun serializeDays(map: Map<String, DayActivityStats>): String {
        val root = JSONObject()
        map.forEach { (date, d) ->
            root.put(date, JSONObject().apply {
                put("t", d.tasbeeh)
                put("q", d.quranPages)
                put("h", d.hifzPages.toDouble())
                put("a", d.athkarDone)
                put("w", d.waterCups)
                put("f", d.fastsCompleted)
            })
        }
        return root.toString()
    }

    private fun parseDays(json: String): Map<String, DayActivityStats> {
        if (json.isBlank()) return emptyMap()
        return try {
            val root = JSONObject(json)
            val out = LinkedHashMap<String, DayActivityStats>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val date = keys.next()
                val o = root.optJSONObject(date) ?: continue
                out[date] = DayActivityStats(
                    date = date,
                    tasbeeh = o.optInt("t", 0).coerceAtLeast(0),
                    quranPages = o.optInt("q", 0).coerceAtLeast(0),
                    hifzPages = o.optDouble("h", 0.0).toFloat().coerceAtLeast(0f),
                    athkarDone = o.optInt("a", 0).coerceAtLeast(0),
                    waterCups = o.optInt("w", 0).coerceAtLeast(0),
                    fastsCompleted = o.optInt("f", 0).coerceAtLeast(0)
                )
            }
            out
        } catch (_: Throwable) {
            emptyMap()
        }
    }
}
