package com.makmirza.addon.engines

import android.location.Location
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

object QiblaEngine {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206

    fun bearingDegrees(lat: Double, lon: Double): Float {
        val phi1 = Math.toRadians(lat)
        val phi2 = Math.toRadians(KAABA_LAT)
        val dLon = Math.toRadians(KAABA_LON - lon)
        val y = sin(dLon)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return (((deg % 360.0) + 360.0) % 360.0).toFloat()
    }

    fun distanceKm(lat: Double, lon: Double): Double {
        val res = FloatArray(1)
        Location.distanceBetween(lat, lon, KAABA_LAT, KAABA_LON, res)
        return res[0] / 1000.0
    }

    fun shortestAngleDiff(a: Float, b: Float): Float {
        return (((a - b + 540f) % 360f) - 180f)
    }
}
