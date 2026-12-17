package com.makmirza.addon

import android.app.Application
import com.makmirza.addon.workers.WidgetRefreshWorker

class MakmirzaAddonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WidgetRefreshWorker.schedulePeriodic(this)
    }
}
