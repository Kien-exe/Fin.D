package com.haitech.find.features.branchmap.domain.calculator

import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Công thức Haversine — khoảng cách đường chim bay (m), R = 6.371 km. */
object DistanceCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(
        from: GeoPoint,
        to: GeoPoint,
    ): Int {
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)

        val a =
            sin(dLat / 2).pow(2) +
                cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (EARTH_RADIUS_METERS * c).roundToInt().coerceAtLeast(0)
    }

    fun formatDistance(meters: Int): String =
        if (meters < 1000) {
            "$meters m"
        } else {
            String.format(Locale.US, "%.2f km", meters / 1000.0)
        }
}
