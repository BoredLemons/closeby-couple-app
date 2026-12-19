package com.closeby.app.util

import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

object GeoUtils {
    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Generates a smooth curved route along the shortest on-screen horizontal delta
     * (never wrapping off the opposite edge of the map) with a gentle upward arc.
     */
    fun interpolateRoute(
        start: LatLon,
        end: LatLon,
        steps: Int = 28
    ): List<LatLon> {
        val count = steps.coerceAtLeast(2)
        var dLon = end.lon - start.lon
        // Keep shortest Mercator horizontal delta so the line stays visually connected
        if (dLon > 180.0) dLon -= 360.0
        if (dLon < -180.0) dLon += 360.0
        val dLat = end.lat - start.lat
        val span = sqrt(dLat * dLat + dLon * dLon)
        val arcLift = (span * 0.14).coerceAtMost(8.0)

        return (0..count).map { i ->
            val t = i.toDouble() / count.toDouble()
            val lat = (start.lat + dLat * t + sin(t * PI) * arcLift).coerceIn(-82.0, 82.0)
            var lon = start.lon + dLon * t
            while (lon > 180.0) lon -= 360.0
            while (lon < -180.0) lon += 360.0
            LatLon(lat, lon)
        }
    }

    fun formatDistance(km: Double): String {
        val safeKm = km.coerceAtLeast(0.0)
        return when {
            safeKm < 0.05 -> "Together"
            safeKm < 1.0 -> "${(safeKm * 1000).toInt()} m"
            safeKm < 100.0 -> String.format(Locale.US, "%.1f km", safeKm)
            else -> String.format(Locale.US, "%.0f km", safeKm)
        }
    }
}
