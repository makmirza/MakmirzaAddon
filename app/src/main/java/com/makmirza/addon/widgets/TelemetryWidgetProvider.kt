package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.engines.TelemetryEngine
import com.makmirza.addon.renderers.TelemetryBitmapRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class TelemetryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        val isAr = runBlocking { AddonPrefsRepository.getSnapshot(context).isArabic }
        when (act) {
            ACTION_TOGGLE_TORCH -> {
                TelemetryEngine.toggleTorch(context)
                TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                updateAll(context)
            }
            ACTION_CLEAN_STORAGE -> {
                val freed = TelemetryEngine.cleanTempStorageSilently(context)
                TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                val sz = TelemetryEngine.formatFreedSize(freed)
                val msg = if (isAr) "تم تنظيف الملفات المؤقتة ($sz)" else "Temp cache cleared ($sz freed)"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                updateAll(context)
            }
            ACTION_CLEAN_RAM -> {
                val fresh = TelemetryEngine.refreshRamSilently(context)
                TasbeehFeedback.trigger(context, TasbeehMilestone.NONE, vibrate = true, sound = false)
                val avail = TelemetryEngine.formatGb(fresh.ramAvailGb)
                val msg = if (isAr) "تم تنشيط الذاكرة • المتاح $avail (${fresh.ramAvailPct}%)"
                          else "RAM refreshed • $avail free (${fresh.ramAvailPct}%)"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                updateAll(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TORCH = "com.makmirza.addon.TELEMETRY_TOGGLE_TORCH"
        const val ACTION_CLEAN_STORAGE = "com.makmirza.addon.TELEMETRY_CLEAN_STORAGE"
        const val ACTION_CLEAN_RAM = "com.makmirza.addon.TELEMETRY_CLEAN_RAM"

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, TelemetryWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, TelemetryWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val telemetry = TelemetryEngine.read(context)
            val bmp = TelemetryBitmapRenderer.render(
                t = telemetry,
                isArabic = settings.isArabic,
                glassOpacity = settings.glassOpacity()
            )

            val openIntent = PendingIntent.getActivity(
                context, 123,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_TELEMETRY"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 9)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val torchBg = if (telemetry.torchOn) R.drawable.bg_prayer_tile_3d_active else R.drawable.bg_prayer_tile_3d

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_telemetry).apply {
                    setImageViewBitmap(R.id.iv_telemetry_dials, bmp)
                    setInt(R.id.btn_telemetry_torch, "setBackgroundResource", torchBg)
                    setTextViewText(R.id.btn_telemetry_torch, if (telemetry.torchOn) "💡" else "🔦")
                    setOnClickPendingIntent(R.id.hit_telemetry_battery_temp, openIntent)
                    setOnClickPendingIntent(R.id.hit_telemetry_storage, broadcastPi(context, ACTION_CLEAN_STORAGE, 334))
                    setOnClickPendingIntent(R.id.hit_telemetry_ram, broadcastPi(context, ACTION_CLEAN_RAM, 335))
                    setOnClickPendingIntent(R.id.btn_telemetry_torch, broadcastPi(context, ACTION_TOGGLE_TORCH, 333))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
