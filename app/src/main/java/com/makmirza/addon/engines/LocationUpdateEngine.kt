package com.makmirza.addon.engines

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.CityPreset
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

sealed class GpsUpdateResult {
    data class Success(val city: CityPreset) : GpsUpdateResult()
    data object PermissionMissing : GpsUpdateResult()
    data object GpsDisabled : GpsUpdateResult()
    data object FixUnavailable : GpsUpdateResult()
}

object LocationUpdateEngine {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsOrLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    suspend fun detectAndApplyCurrentLocation(context: Context): GpsUpdateResult {
        if (!hasLocationPermission(context)) return GpsUpdateResult.PermissionMissing
        if (!isGpsOrLocationEnabled(context)) return GpsUpdateResult.GpsDisabled

        val loc = fetchSingleFix(context) ?: return GpsUpdateResult.FixUnavailable
        val resolved = resolveCityPreset(context, loc.latitude, loc.longitude)

        AddonPrefsRepository.setCity(context, resolved)
        WidgetRefreshWorker.refreshAllWidgets(context)
        WidgetRefreshWorker.triggerImmediate(context)
        return GpsUpdateResult.Success(resolved)
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchSingleFix(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val freshFix = withTimeoutOrNull(10_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val providers = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.allProviders.contains(LocationManager.FUSED_PROVIDER)) {
                        add(LocationManager.FUSED_PROVIDER)
                    }
                    if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
                    if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
                }
                for (provider in providers) {
                    val got = requestCurrentLocationApi30(context, lm, provider)
                    if (got != null) return@withTimeoutOrNull got
                }
                null
            } else {
                requestSingleLegacyFix(lm)
            }
        }

        if (freshFix != null) return freshFix

        // Fallback to best last-known fix if indoors
        val candidates = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { p ->
            try { lm.getLastKnownLocation(p) } catch (_: Throwable) { null }
        }
        return candidates.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrentLocationApi30(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = withTimeoutOrNull(6_500L) {
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } else {
                    if (cont.isActive) cont.resume(null)
                }
            } catch (_: Throwable) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun requestSingleLegacyFix(lm: LocationManager): Location? = withTimeoutOrNull(7_000L) {
        suspendCancellableCoroutine { cont ->
            val provider = when {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider == null) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    try { lm.removeUpdates(this) } catch (_: Throwable) { }
                    if (cont.isActive) cont.resume(location)
                }
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            cont.invokeOnCancellation {
                try { lm.removeUpdates(listener) } catch (_: Throwable) { }
            }
            try {
                Handler(Looper.getMainLooper()).post {
                    try {
                        lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } catch (_: Throwable) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun resolveCityPreset(context: Context, lat: Double, lon: Double): CityPreset =
        withContext(Dispatchers.IO) {
            val addrEn = geocodeOnce(context, lat, lon, Locale.US)
            val addrAr = geocodeOnce(context, lat, lon, Locale.forLanguageTag("ar"))

            val nameEn = extractCityName(addrEn)
            val nameAr = extractCityName(addrAr)
            val country = addrEn?.countryCode ?: addrEn?.countryName ?: ""

            if (!nameEn.isNullOrBlank() || !nameAr.isNullOrBlank()) {
                val enFinal = nameEn ?: nameAr ?: "Current Location"
                val arFinal = nameAr ?: nameEn ?: "موقعي الحالي"
                return@withContext CityPreset(
                    nameEn = enFinal,
                    nameAr = arFinal,
                    lat = lat,
                    lon = lon,
                    country = country
                )
            }

            // Offline fallback: match nearest saved city within 35 km if available
            val saved = try { AddonPrefsRepository.getSnapshot(context).savedCities() } catch (_: Throwable) { emptyList() }
            val nearest = saved.minByOrNull { c ->
                val out = FloatArray(1)
                Location.distanceBetween(lat, lon, c.lat, c.lon, out)
                out[0]
            }
            if (nearest != null) {
                val dist = FloatArray(1)
                Location.distanceBetween(lat, lon, nearest.lat, nearest.lon, dist)
                if (dist[0] <= 35_000f) {
                    return@withContext nearest.copy(lat = lat, lon = lon)
                }
            }

            CityPreset(
                nameEn = String.format(Locale.US, "GPS (%.2f, %.2f)", lat, lon),
                nameAr = String.format(Locale.US, "موقعي (%.2f, %.2f)", lat, lon),
                lat = lat,
                lon = lon,
                country = ""
            )
        }

    private fun extractCityName(addr: Address?): String? {
        if (addr == null) return null
        return listOf(addr.locality, addr.subAdminArea, addr.adminArea)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
    }

    @Suppress("DEPRECATION")
    private suspend fun geocodeOnce(context: Context, lat: Double, lon: Double, locale: Locale): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, locale)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4_000L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }
                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            try {
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            } catch (_: Throwable) {
                null
            }
        }
    }
}
