package com.makmirza.addon.engines

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class OtaReleaseInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val notesEn: String,
    val notesAr: String
) {
    fun localizedNotes(isArabic: Boolean): String =
        if (isArabic) notesAr.ifBlank { notesEn } else notesEn.ifBlank { notesAr }
}

object OtaUpdateManager {
    private const val PREFS_NAME = "makmirza_ota_prefs"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private const val KEY_PENDING_CODE = "pending_version_code"
    private const val KEY_PENDING_NAME = "pending_version_name"
    private const val KEY_PENDING_URL = "pending_apk_url"
    private const val KEY_PENDING_NOTES_EN = "pending_notes_en"
    private const val KEY_PENDING_NOTES_AR = "pending_notes_ar"
    private const val WORK_NAME = "makmirza_auto_ota_check"

    fun isAutoCheckEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_CHECK, true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_CHECK, enabled)
            .apply()
        syncPeriodicWork(context, enabled)
    }

    fun syncPeriodicWork(context: Context, enabled: Boolean = isAutoCheckEnabled(context)) {
        val wm = try {
            WorkManager.getInstance(context.applicationContext)
        } catch (_: Throwable) {
            return
        }
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val req = PeriodicWorkRequestBuilder<com.makmirza.addon.workers.OtaCheckWorker>(24, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun savePendingRelease(context: Context, info: OtaReleaseInfo?) {
        val ed = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (info == null) {
            ed.remove(KEY_PENDING_CODE)
                .remove(KEY_PENDING_NAME)
                .remove(KEY_PENDING_URL)
                .remove(KEY_PENDING_NOTES_EN)
                .remove(KEY_PENDING_NOTES_AR)
        } else {
            ed.putLong(KEY_PENDING_CODE, info.versionCode)
                .putString(KEY_PENDING_NAME, info.versionName)
                .putString(KEY_PENDING_URL, info.apkUrl)
                .putString(KEY_PENDING_NOTES_EN, info.notesEn)
                .putString(KEY_PENDING_NOTES_AR, info.notesAr)
        }
        ed.apply()
    }

    fun getPendingRelease(context: Context, currentVersionCode: Long): OtaReleaseInfo? {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = p.getLong(KEY_PENDING_CODE, -1L)
        if (code <= currentVersionCode) return null
        val name = p.getString(KEY_PENDING_NAME, "") ?: return null
        val url = p.getString(KEY_PENDING_URL, "") ?: return null
        if (name.isBlank() || url.isBlank()) return null
        return OtaReleaseInfo(
            versionCode = code,
            versionName = name,
            apkUrl = url,
            notesEn = p.getString(KEY_PENDING_NOTES_EN, "") ?: "",
            notesAr = p.getString(KEY_PENDING_NOTES_AR, "") ?: ""
        )
    }

    fun currentVersionCode(context: Context): Long = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        PackageInfoCompat.getLongVersionCode(info)
    } catch (_: Throwable) {
        1L
    }

    fun currentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    } catch (_: Throwable) {
        "1.0.0"
    }

    suspend fun fetchManifest(urlStr: String): OtaReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(urlStr.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val obj = JSONObject(body)
            val vCode = obj.optLong("versionCode", 1L)
            val vName = obj.optString("versionName", "1.0.0")
            val apkUrl = obj.optString("apkUrl", "")
            val notesEn = obj.optString("notes", obj.optString("notesEn", ""))
            val notesAr = obj.optString("notesAr", "")
            if (apkUrl.isBlank()) return@withContext null
            OtaReleaseInfo(vCode, vName, apkUrl, notesEn, notesAr)
        } catch (_: Throwable) {
            null
        }
    }

    fun canInstallUnknownApps(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) { }
        }
    }

    fun triggerApkDownloadAndInstall(
        context: Context,
        release: OtaReleaseInfo,
        isArabic: Boolean,
        onStatus: (String) -> Unit
    ) {
        if (release.apkUrl.isBlank()) {
            onStatus(if (isArabic) "رابط ملف التحديث غير متوفر" else "Update APK URL is missing")
            return
        }
        if (!canInstallUnknownApps(context)) {
            openInstallUnknownAppsSettings(context)
            onStatus(
                if (isArabic) "يرجى تفعيل السماح بالتثبيت من هذا المصدر ثم إعادة المحاولة"
                else "Please allow installing from this source, then tap Download & Install again"
            )
            return
        }

        val appCtx = context.applicationContext
        val fileName = "MakmirzaAddon-v${release.versionName}.apk"
        val outDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appCtx.filesDir
        val destFile = File(outDir, fileName)
        if (destFile.exists()) {
            try { destFile.delete() } catch (_: Throwable) { }
        }

        try {
            val dm = appCtx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(release.apkUrl.trim())).apply {
                setTitle("makmirzaAddons v${release.versionName}")
                setDescription(
                    if (isArabic) "جاري تحميل التحديث الجديد..." else "Downloading update package..."
                )
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationUri(Uri.fromFile(destFile))
            }
            val downloadId = dm.enqueue(req)
            onStatus(
                if (isArabic) "⏳ جاري تحميل الإصدار v${release.versionName}..."
                else "⏳ Downloading v${release.versionName}..."
            )

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val doneId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                    if (doneId != downloadId) return
                    try { appCtx.unregisterReceiver(this) } catch (_: Throwable) { }

                    if (destFile.exists() && destFile.length() > 0L) {
                        val launched = launchPackageInstaller(appCtx, destFile)
                        if (launched) {
                            onStatus(
                                if (isArabic) "✓ اكتمل التحميل — تم فتح شاشة التثبيت"
                                else "✓ Download complete — launching installer"
                            )
                        } else {
                            onStatus(
                                if (isArabic) "اكتمل التحميل في مجلد التنزيلات"
                                else "Downloaded — open from Downloads to install"
                            )
                        }
                    } else {
                        try {
                            appCtx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(release.apkUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Throwable) { }
                        onStatus(
                            if (isArabic) "تعذّر التثبيت التلقائي — تم فتح الرابط في المتصفح"
                            else "Direct install fallback — opened release URL"
                        )
                    }
                }
            }

            val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appCtx.registerReceiver(receiver, filter)
            }
        } catch (_: Throwable) {
            try {
                appCtx.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(release.apkUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Throwable) { }
            onStatus(
                if (isArabic) "تم فتح رابط التحميل مباشرة"
                else "Opened release download link"
            )
        }
    }

    fun launchPackageInstaller(context: Context, apkFile: File): Boolean = try {
        val authority = "${context.packageName}.ota_fileprovider"
        val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        true
    } catch (_: Throwable) {
        false
    }
}
