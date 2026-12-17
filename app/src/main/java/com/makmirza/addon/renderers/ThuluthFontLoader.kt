package com.makmirza.addon.renderers

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock

object ThuluthFontLoader {
    const val PERSONAL_FONT_PACK_PKG = "com.makmirza.fontpack.thuluth"
    private const val PACK_FONT_ASSET = "fonts/thuluth.ttf"
    private const val BUNDLED_FONT_ASSET = "fonts/hijazi.ttf"
    private const val RECHECK_INTERVAL_MS = 4_000L

    @Volatile private var cachedTypeface: Typeface? = null
    @Volatile private var cachedPackStamp: Long = Long.MIN_VALUE
    @Volatile private var lastCheckedElapsedMs: Long = 0L
    @Volatile private var usingPersonalPack: Boolean = false

    fun isPersonalPackActive(context: Context): Boolean {
        get(context)
        return usingPersonalPack
    }

    fun invalidateCache() {
        synchronized(this) {
            cachedTypeface = null
            cachedPackStamp = Long.MIN_VALUE
            lastCheckedElapsedMs = 0L
        }
    }

    fun get(context: Context): Typeface {
        val now = SystemClock.elapsedRealtime()
        val existing = cachedTypeface
        if (existing != null && (now - lastCheckedElapsedMs) < RECHECK_INTERVAL_MS) {
            return existing
        }

        synchronized(this) {
            val nowInner = SystemClock.elapsedRealtime()
            val cur = cachedTypeface
            if (cur != null && (nowInner - lastCheckedElapsedMs) < RECHECK_INTERVAL_MS) {
                return cur
            }
            lastCheckedElapsedMs = nowInner

            val packStamp = queryPackUpdateTime(context)
            if (cur != null && packStamp == cachedPackStamp) {
                return cur
            }

            val loaded = if (packStamp >= 0L) {
                loadFromPersonalPack(context)?.also {
                    usingPersonalPack = true
                }
            } else {
                null
            } ?: run {
                usingPersonalPack = false
                loadBundledHijazi(context)
            }

            cachedPackStamp = packStamp
            cachedTypeface = loaded
            return loaded
        }
    }

    private fun queryPackUpdateTime(context: Context): Long = try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(PERSONAL_FONT_PACK_PKG, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(PERSONAL_FONT_PACK_PKG, 0)
        }
        info.lastUpdateTime
    } catch (_: Throwable) {
        -1L
    }

    private fun loadFromPersonalPack(context: Context): Typeface? = try {
        val pkgRes = context.packageManager.getResourcesForApplication(PERSONAL_FONT_PACK_PKG)
        Typeface.createFromAsset(pkgRes.assets, PACK_FONT_ASSET)
    } catch (_: Throwable) {
        null
    }

    private fun loadBundledHijazi(context: Context): Typeface = try {
        Typeface.createFromAsset(context.assets, BUNDLED_FONT_ASSET)
    } catch (_: Throwable) {
        Typeface.SERIF
    }
}
