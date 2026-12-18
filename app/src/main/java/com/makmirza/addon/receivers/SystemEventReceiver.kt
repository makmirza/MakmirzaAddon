package com.makmirza.addon.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.makmirza.addon.receivers.MedicationAlarmReceiver
import com.makmirza.addon.workers.WidgetRefreshWorker

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        WidgetRefreshWorker.refreshAllWidgets(context)
        try { MedicationAlarmReceiver.scheduleNext(context) } catch (_: Throwable) { }
        WidgetRefreshWorker.triggerImmediate(context)
    }
}
