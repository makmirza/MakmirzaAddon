package com.makmirza.addon.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID

private val Context.medicationDataStore by preferencesDataStore(name = "makmirza_medication_prefs")

enum class MedicationStatus { ACTIVE, COMPLETED, STOPPED }

data class MedicationItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val dose: String,
    val timesPerDay: Int = 1,
    val startHour: Int = 8,
    val startMinute: Int = 0,
    val durationDays: Int = 0, // 0 = Ongoing / Chronic
    val courseStartEpochDay: Long = LocalDate.now().toEpochDay(),
    val stopped: Boolean = false
) {
    /**
     * Evenly divides 24 hours into [timesPerDay] slots starting from [startHour]:[startMinute],
     * returned as sorted minutes-of-day (0..1439).
     */
    fun dailySlotMinutes(): List<Int> {
        val count = timesPerDay.coerceIn(1, 6)
        val startMin = (startHour.coerceIn(0, 23) * 60) + startMinute.coerceIn(0, 59)
        val step = 1440.0 / count.toDouble()
        return (0 until count)
            .map { i -> ((startMin + (i * step).toInt()) % 1440 + 1440) % 1440 }
            .distinct()
            .sorted()
    }

    fun formattedSlotTimes(): String = dailySlotMinutes().joinToString(" • ") { mins ->
        String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60)
    }

    fun status(todayEpochDay: Long = LocalDate.now().toEpochDay()): MedicationStatus = when {
        stopped -> MedicationStatus.STOPPED
        durationDays > 0 && todayEpochDay >= (courseStartEpochDay + durationDays) -> MedicationStatus.COMPLETED
        else -> MedicationStatus.ACTIVE
    }

    fun isActiveOnDay(epochDay: Long): Boolean {
        if (stopped) return false
        if (epochDay < courseStartEpochDay) return false
        if (durationDays > 0 && epochDay >= courseStartEpochDay + durationDays) return false
        return true
    }

    fun currentDayNumber(todayEpochDay: Long = LocalDate.now().toEpochDay()): Int =
        ((todayEpochDay - courseStartEpochDay).toInt() + 1).coerceAtLeast(1)

    fun remainingDays(todayEpochDay: Long = LocalDate.now().toEpochDay()): Int {
        if (durationDays <= 0) return -1
        return ((courseStartEpochDay + durationDays) - todayEpochDay).toInt().coerceAtLeast(0)
    }
}

data class ScheduledDose(
    val medication: MedicationItem,
    val epochDay: Long,
    val slotIndex: Int,
    val minuteOfDay: Int,
    val triggerAtMs: Long,
    val taken: Boolean
) {
    val slotKey: String get() = "${epochDay}_${medication.id}_$slotIndex"

    fun formattedTime(): String =
        String.format(Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)
}

data class MedicationState(
    val items: List<MedicationItem> = emptyList(),
    val takenKeys: Set<String> = emptySet()
) {
    fun activeCount(todayEpochDay: Long = LocalDate.now().toEpochDay()): Int =
        items.count { it.status(todayEpochDay) == MedicationStatus.ACTIVE }

    private fun generateDosesForDays(dayOffsets: IntRange, nowMs: Long): List<ScheduledDose> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val out = mutableListOf<ScheduledDose>()
        for (offset in dayOffsets) {
            val date = today.plusDays(offset.toLong())
            val epochDay = date.toEpochDay()
            for (med in items) {
                if (!med.isActiveOnDay(epochDay)) continue
                med.dailySlotMinutes().forEachIndexed { idx, mins ->
                    val triggerMs = ZonedDateTime.of(
                        date,
                        LocalTime.of(mins / 60, mins % 60),
                        zone
                    ).toInstant().toEpochMilli()
                    val key = "${epochDay}_${med.id}_$idx"
                    out.add(
                        ScheduledDose(
                            medication = med,
                            epochDay = epochDay,
                            slotIndex = idx,
                            minuteOfDay = mins,
                            triggerAtMs = triggerMs,
                            taken = takenKeys.contains(key)
                        )
                    )
                }
            }
        }
        return out.sortedBy { it.triggerAtMs }
    }

    /**
     * Doses whose time has arrived (within the last 3 hours up to 1 minute ahead) and not yet marked taken.
     */
    fun dueNowDoses(nowMs: Long = System.currentTimeMillis()): List<ScheduledDose> {
        val windowStart = nowMs - 3L * 3_600_000L
        val windowEnd = nowMs + 60_000L
        return generateDosesForDays(-1..1, nowMs).filter {
            !it.taken && it.triggerAtMs in windowStart..windowEnd
        }
    }

    /**
     * Earliest untaken dose strictly in the future (scans up to 2 days ahead).
     */
    fun nextUpcomingDose(nowMs: Long = System.currentTimeMillis()): ScheduledDose? =
        generateDosesForDays(0..2, nowMs).firstOrNull { !it.taken && it.triggerAtMs > nowMs + 10_000L }

    /**
     * All scheduled doses for today (both taken and untaken) in chronological order.
     */
    fun todaySchedule(nowMs: Long = System.currentTimeMillis()): List<ScheduledDose> =
        generateDosesForDays(0..0, nowMs)
}

object MedicationStore {
    private val KEY_ITEMS_JSON = stringPreferencesKey("med_items_json")
    private val KEY_TAKEN_JSON = stringPreferencesKey("med_taken_keys_json")

    fun flow(context: Context): Flow<MedicationState> = context.medicationDataStore.data.map { p ->
        MedicationState(
            items = parseItems(p[KEY_ITEMS_JSON] ?: ""),
            takenKeys = parseTakenKeys(p[KEY_TAKEN_JSON] ?: "")
        )
    }

    suspend fun getSnapshot(context: Context): MedicationState = flow(context).first()

    suspend fun addMedication(
        context: Context,
        name: String,
        dose: String,
        timesPerDay: Int,
        startHour: Int,
        startMinute: Int,
        durationDays: Int
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val item = MedicationItem(
            id = UUID.randomUUID().toString(),
            name = cleanName.take(60),
            dose = dose.trim().take(40),
            timesPerDay = timesPerDay.coerceIn(1, 6),
            startHour = startHour.coerceIn(0, 23),
            startMinute = startMinute.coerceIn(0, 59),
            durationDays = durationDays.coerceIn(0, 365),
            courseStartEpochDay = LocalDate.now().toEpochDay(),
            stopped = false
        )
        context.medicationDataStore.edit { p ->
            val list = parseItems(p[KEY_ITEMS_JSON] ?: "").toMutableList()
            list.add(0, item)
            p[KEY_ITEMS_JSON] = serializeItems(list)
        }
    }

    suspend fun setStopped(context: Context, id: String, stopped: Boolean) {
        context.medicationDataStore.edit { p ->
            val list = parseItems(p[KEY_ITEMS_JSON] ?: "").map {
                if (it.id == id) it.copy(stopped = stopped) else it
            }
            p[KEY_ITEMS_JSON] = serializeItems(list)
        }
    }

    suspend fun renewMedication(context: Context, id: String) {
        val today = LocalDate.now().toEpochDay()
        context.medicationDataStore.edit { p ->
            val list = parseItems(p[KEY_ITEMS_JSON] ?: "").map {
                if (it.id == id) it.copy(courseStartEpochDay = today, stopped = false) else it
            }
            p[KEY_ITEMS_JSON] = serializeItems(list)
        }
    }

    suspend fun deleteMedication(context: Context, id: String) {
        context.medicationDataStore.edit { p ->
            val list = parseItems(p[KEY_ITEMS_JSON] ?: "").filterNot { it.id == id }
            p[KEY_ITEMS_JSON] = serializeItems(list)
        }
    }

    suspend fun toggleDoseTaken(context: Context, slotKey: String) {
        val minKeepDay = LocalDate.now().toEpochDay() - 2L
        context.medicationDataStore.edit { p ->
            val set = parseTakenKeys(p[KEY_TAKEN_JSON] ?: "")
                .filter { k -> (k.substringBefore("_").toLongOrNull() ?: minKeepDay) >= minKeepDay }
                .toMutableSet()
            if (set.contains(slotKey)) set.remove(slotKey) else set.add(slotKey)
            p[KEY_TAKEN_JSON] = serializeTakenKeys(set)
        }
    }

    suspend fun exportJson(context: Context): JSONObject {
        val snap = getSnapshot(context)
        return JSONObject().apply {
            put("items", JSONArray(serializeItems(snap.items)))
            put("taken", JSONArray(serializeTakenKeys(snap.takenKeys)))
        }
    }

    suspend fun importJson(context: Context, obj: JSONObject) {
        val itemsArr = obj.optJSONArray("items")?.toString() ?: "[]"
        val takenArr = obj.optJSONArray("taken")?.toString() ?: "[]"
        context.medicationDataStore.edit { p ->
            p[KEY_ITEMS_JSON] = serializeItems(parseItems(itemsArr))
            p[KEY_TAKEN_JSON] = serializeTakenKeys(parseTakenKeys(takenArr))
        }
    }

    private fun serializeItems(list: List<MedicationItem>): String {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("dose", m.dose)
                put("times", m.timesPerDay)
                put("sh", m.startHour)
                put("sm", m.startMinute)
                put("days", m.durationDays)
                put("startDay", m.courseStartEpochDay)
                put("stopped", m.stopped)
            })
        }
        return arr.toString()
    }

    private fun parseItems(raw: String): List<MedicationItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isBlank()) continue
                    add(
                        MedicationItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = name,
                            dose = o.optString("dose", ""),
                            timesPerDay = o.optInt("times", 1).coerceIn(1, 6),
                            startHour = o.optInt("sh", 8).coerceIn(0, 23),
                            startMinute = o.optInt("sm", 0).coerceIn(0, 59),
                            durationDays = o.optInt("days", 0).coerceIn(0, 365),
                            courseStartEpochDay = o.optLong("startDay", LocalDate.now().toEpochDay()),
                            stopped = o.optBoolean("stopped", false)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun serializeTakenKeys(keys: Set<String>): String {
        val arr = JSONArray()
        keys.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseTakenKeys(raw: String): Set<String> {
        if (raw.isBlank()) return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Throwable) {
            emptySet()
        }
    }
}
