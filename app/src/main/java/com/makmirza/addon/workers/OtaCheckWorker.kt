package com.makmirza.addon.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.engines.OtaUpdateManager

class OtaCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!OtaUpdateManager.isAutoCheckEnabled(applicationContext)) {
            return Result.success()
        }
        val settings = AddonPrefsRepository.getSnapshot(applicationContext)
        val url = settings.otaManifestUrl.trim()
        if (url.isBlank()) return Result.success()

        val remote = OtaUpdateManager.fetchManifest(url) ?: return Result.retry()
        val currentCode = OtaUpdateManager.currentVersionCode(applicationContext)
        if (remote.versionCode > currentCode) {
            OtaUpdateManager.savePendingRelease(applicationContext, remote)
        } else {
            OtaUpdateManager.savePendingRelease(applicationContext, null)
        }
        return Result.success()
    }
}
