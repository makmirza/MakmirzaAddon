package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.QuranCatalog
import com.makmirza.addon.data.QuranStore
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class QuranWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act !in listOf(ACTION_PLUS_1, ACTION_SESSION_DONE, ACTION_SWITCH_SLOT)) return
        runBlocking {
            val state = QuranStore.getSnapshot(context)
            val k = state.activeKhatmah()
            when (act) {
                ACTION_PLUS_1 -> {
                    QuranStore.advancePages(context, k.slotNumber, 1)
                    TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                }
                ACTION_SESSION_DONE -> {
                    QuranStore.advancePages(context, k.slotNumber, k.pagesPerReminder().coerceAtLeast(1))
                    TasbeehFeedback.trigger(context, TasbeehMilestone.STEP_33, vibrate = true, sound = false)
                }
                ACTION_SWITCH_SLOT -> QuranStore.toggleActiveSlot(context)
            }
        }
        updateAll(context)
    }

    companion object {
        const val ACTION_PLUS_1 = "com.makmirza.addon.QURAN_PLUS_1"
        const val ACTION_SESSION_DONE = "com.makmirza.addon.QURAN_SESSION_DONE"
        const val ACTION_SWITCH_SLOT = "com.makmirza.addon.QURAN_SWITCH_SLOT"

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, reqCode,
                Intent(context, QuranWidgetProvider::class.java).apply { this.action = action },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, QuranWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val state = runBlocking { QuranStore.getSnapshot(context) }
            val k = state.activeKhatmah()
            val s = k.surah()
            val h = state.hifz
            val hFrom = QuranCatalog.surah(h.fromSurah)
            val hTo = QuranCatalog.surah(h.toSurah)
            val sessPages = k.pagesPerReminder().coerceAtLeast(1)

            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val openPi = PendingIntent.getActivity(
                context, 128,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_QURAN"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 8)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val header = if (settings.isArabic) {
                "📖 ختمة ${k.slotNumber} • ${k.qiraah().riwayahAr}"
            } else {
                "📖 Khatmah ${k.slotNumber} • ${k.qiraah().labelEn}"
            }
            val switchLbl = if (settings.isArabic) {
                "ختمة ${if (k.slotNumber == 1) 2 else 1} ⇄"
            } else {
                "Khatmah ${if (k.slotNumber == 1) 2 else 1} ⇄"
            }
            val stopLine = if (settings.isArabic) {
                "سورة ${s.nameAr} • آية ${k.ayahNum}  (ص ${k.currentPage} • جزء ${k.juz()})"
            } else {
                "${s.nameEn} • Ayah ${k.ayahNum}  (p.${k.currentPage} • Juz ${k.juz()})"
            }
            val planLine = if (settings.isArabic) {
                "اليومي: ${k.pagesPerDay()} ص ($sessPages / جلسة) • متبقي ${k.daysLeft()} يوم"
            } else {
                "Daily: ${k.pagesPerDay()}p ($sessPages/session) • ${k.daysLeft()}d left"
            }
            val hifzLine = if (settings.isArabic) {
                "الحفظ: ${hFrom.nameAr} ${h.fromAyah} ← ${hTo.nameAr} ${h.toAyah}"
            } else {
                "Hifz: ${hFrom.nameEn} ${h.fromAyah} → ${hTo.nameEn} ${h.toAyah}"
            }
            val plus1Lbl = if (settings.isArabic) "+١ صفحة" else "+1 Page"
            val sessLbl = if (settings.isArabic) "✓ ورد الجلسة (+$sessPages)" else "✓ Session (+$sessPages p)"

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_quran).apply {
                    setInt(R.id.widget_quran_root, "setBackgroundResource", glassBg)
                    setTextViewText(R.id.tv_quran_header, header)
                    setTextViewText(R.id.btn_quran_switch_slot, switchLbl)
                    setTextViewText(R.id.tv_quran_stop, stopLine)
                    setTextViewText(R.id.tv_quran_plan, planLine)
                    setTextViewText(R.id.tv_quran_hifz, hifzLine)
                    setTextViewText(R.id.btn_quran_plus1, plus1Lbl)
                    setTextViewText(R.id.btn_quran_session, sessLbl)

                    setOnClickPendingIntent(R.id.widget_quran_root, openPi)
                    setOnClickPendingIntent(R.id.quran_body_box, openPi)
                    setOnClickPendingIntent(R.id.btn_quran_switch_slot, broadcastPi(context, ACTION_SWITCH_SLOT, 340))
                    setOnClickPendingIntent(R.id.btn_quran_plus1, broadcastPi(context, ACTION_PLUS_1, 341))
                    setOnClickPendingIntent(R.id.btn_quran_session, broadcastPi(context, ACTION_SESSION_DONE, 342))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
