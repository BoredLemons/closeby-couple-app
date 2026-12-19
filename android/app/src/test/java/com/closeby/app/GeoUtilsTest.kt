package com.closeby.app

import com.closeby.app.util.GeoUtils
import com.closeby.app.util.LatLon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {

    @Test
    fun haversineReturnsZeroForSameCoordinates() {
        val dist = GeoUtils.haversineKm(37.7749, -122.4194, 37.7749, -122.4194)
        assertEquals(0.0, dist, 0.0001)
    }

    @Test
    fun haversineMatchesKnownSanFranciscoDistance() {
        // Approx 4.2 km between Civic Center and Presidio/Marina area
        val dist = GeoUtils.haversineKm(37.7749, -122.4194, 37.8044, -122.4484)
        assertTrue("Expected ~4.1 km, got $dist", dist in 3.9..4.3)
    }

    @Test
    fun formatDistanceHandlesTogetherMetersAndKilometers() {
        assertEquals("Together", GeoUtils.formatDistance(0.02))
        assertEquals("450 m", GeoUtils.formatDistance(0.45))
        assertEquals("4.2 km", GeoUtils.formatDistance(4.23))
        assertEquals("142 km", GeoUtils.formatDistance(142.4))
    }

    @Test
    fun interpolateRouteUsesShortestHorizontalDeltaAndStaysInBounds() {
        // Across the Pacific (e.g., Manila to San Francisco)
        val route = GeoUtils.interpolateRoute(
            start = LatLon(14.5995, 120.9842),
            end = LatLon(37.7749, -122.4194),
            steps = 20
        )
        assertEquals(21, route.size)
        assertTrue(route.all { it.lat in -82.0..82.0 && it.lon in -180.0..180.0 })
        // Check endpoints match closely
        assertEquals(14.5995, route.first().lat, 0.01)
        assertEquals(37.7749, route.last().lat, 0.01)
        // Check mid-route crosses near the dateline (~179/-179) rather than Europe
        val midLon = route[10].lon
        assertTrue("Expected Pacific midpoint near dateline, got $midLon", midLon > 140.0 || midLon < -140.0)
    }
}
