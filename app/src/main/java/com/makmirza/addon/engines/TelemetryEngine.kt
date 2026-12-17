package com.makmirza.addon.engines

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

data class DeviceTelemetry(
    val batteryPct: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val storageFreePct: Int,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val ramAvailPct: Int,
    val ramAvailGb: Float,
    val ramTotalGb: Float,
    val torchOn: Boolean
)

object TelemetryEngine {
    @Volatile
    var isTorchOn: Boolean = false
        private set

    fun read(context: Context): DeviceTelemetry {
        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val battPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 85
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val tempC = (tempTenths / 10f).coerceIn(0f, 70f)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.coerceAtLeast(1L)
        val freeBytes = stat.availableBytes.coerceAtLeast(0L)
        val freePct = ((freeBytes * 100.0) / totalBytes).toInt().coerceIn(0, 100)
        val gb = 1024f * 1024f * 1024f

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val ramTot = mi.totalMem.coerceAtLeast(1L)
        val ramAvail = mi.availMem.coerceAtLeast(0L)
        val ramPct = ((ramAvail * 100.0) / ramTot).toInt().coerceIn(0, 100)

        return DeviceTelemetry(
            batteryPct = battPct,
            isCharging = charging,
            batteryTempC = tempC,
            storageFreePct = freePct,
            storageFreeGb = freeBytes / gb,
            storageTotalGb = totalBytes / gb,
            ramAvailPct = ramPct,
            ramAvailGb = ramAvail / gb,
            ramTotalGb = ramTot / gb,
            torchOn = isTorchOn
        )
    }

    fun cleanTempStorageSilently(context: Context): Long {
        var freedBytes = 0L
        fun purgeDir(dir: File?) {
            if (dir == null || !dir.exists()) return
            dir.listFiles()?.forEach { child ->
                freedBytes += deleteRecursive(child)
            }
        }
        try { purgeDir(context.cacheDir) } catch (_: Throwable) { }
        try { purgeDir(context.codeCacheDir) } catch (_: Throwable) { }
        try { purgeDir(context.externalCacheDir) } catch (_: Throwable) { }
        return freedBytes
    }

    private fun deleteRecursive(f: File): Long {
        var bytes = 0L
        if (f.isDirectory) {
            f.listFiles()?.forEach { bytes += deleteRecursive(it) }
        } else {
            bytes += f.length().coerceAtLeast(0L)
        }
        try { f.delete() } catch (_: Throwable) { }
        return bytes
    }

    fun refreshRamSilently(context: Context): DeviceTelemetry {
        try {
            Runtime.getRuntime().gc()
            System.runFinalization()
            Runtime.getRuntime().gc()
        } catch (_: Throwable) { }
        return read(context)
    }

    fun toggleTorch(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            val next = !isTorchOn
            cm.setTorchMode(camId, next)
            isTorchOn = next
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun formatGb(v: Float): String = String.format(Locale.US, "%.1f GB", v)

    fun formatFreedSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }
}
