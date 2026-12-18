package com.makmirza.addon.data

import android.content.Context
import com.makmirza.addon.receivers.MedicationAlarmReceiver
import com.makmirza.addon.receivers.QuranReminderReceiver
import com.makmirza.addon.workers.WidgetRefreshWorker
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object BackupManager {
    private const val APP_TAG = "MakmirzaAddon"
    private const val SCHEMA_VERSION = 1

    fun defaultFileName(): String = "MakmirzaAddon_Backup_${LocalDate.now()}.json"

    suspend fun exportAll(context: Context): String {
        val root = JSONObject().apply {
            put("app", APP_TAG)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
            put("stats", ActivityStatsStore.exportJson(context))
            put("quran", QuranStore.exportJson(context))
            put("tasbeeh", TasbeehStore.exportJson(context))
            put("fasting", FastingStore.exportJson(context))
            put("athkar", AthkarStore.exportJson(context))
            put("wisdom", WisdomStore.exportJson(context))
            put("medications", MedicationStore.exportJson(context))
        }
        return root.toString(2)
    }

    suspend fun importAll(context: Context, rawJson: String, isArabic: Boolean): Result<String> {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("app") != APP_TAG) {
                return Result.failure(
                    IllegalArgumentException(
                        if (isArabic) "هذا الملف ليس نسخة احتياطية صالحة من MakmirzaAddon"
                        else "This file is not a valid MakmirzaAddon backup"
                    )
                )
            }
            root.optJSONObject("stats")?.let { ActivityStatsStore.importJson(context, it) }
            root.optJSONObject("quran")?.let { QuranStore.importJson(context, it) }
            root.optJSONObject("tasbeeh")?.let { TasbeehStore.importJson(context, it) }
            root.optJSONObject("fasting")?.let { FastingStore.importJson(context, it) }
            root.optJSONObject("athkar")?.let { AthkarStore.importJson(context, it) }
            root.optJSONObject("wisdom")?.let { WisdomStore.importJson(context, it) }
            root.optJSONObject("medications")?.let { MedicationStore.importJson(context, it) }

            try { QuranReminderReceiver.scheduleAll(context) } catch (_: Throwable) { }
            try { MedicationAlarmReceiver.scheduleNext(context) } catch (_: Throwable) { }
            WidgetRefreshWorker.refreshAllWidgets(context)

            val ts = root.optString("exportedAt", "").take(10)
            val msg = if (isArabic) {
                "✓ تمت الاستعادة بنجاح" + if (ts.isNotBlank()) " (نسخة $ts)" else ""
            } else {
                "✓ Backup restored cleanly" + if (ts.isNotBlank()) " ($ts)" else ""
            }
            Result.success(msg)
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    if (isArabic) "تعذّر قراءة ملف النسخة الاحتياطية" else "Could not parse backup file"
                )
            )
        }
    }
}
