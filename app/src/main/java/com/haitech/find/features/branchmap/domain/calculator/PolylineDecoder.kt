package com.haitech.find.features.branchmap.domain.calculator

import com.haitech.find.features.branchmap.domain.contract.GeoPoint

/**
 * Giải mã chuỗi Encoded Polyline chuẩn Google / OSRM (`precision = 1e-5`).
 */
object PolylineDecoder {
    private const val COORDINATE_SCALE = 1e5
    private const val ASCII_OFFSET = 63
    private const val CHUNK_MASK = 0x1f
    private const val CONTINUE_BIT = 0x20
    private const val BITS_PER_CHUNK = 5

    fun decode(encoded: String): List<GeoPoint> {
        if (encoded.isEmpty()) return emptyList()
        val points = mutableListOf<GeoPoint>()
        var index = 0
        var lat = 0
        var lng = 0

        while (index < encoded.length) {
            val (nextIndexLat, dLat) = decodeNextValue(encoded, index)
            index = nextIndexLat
            lat += dLat

            if (index >= encoded.length) break
            val (nextIndexLng, dLng) = decodeNextValue(encoded, index)
            index = nextIndexLng
            lng += dLng

            points.add(GeoPoint(lat / COORDINATE_SCALE, lng / COORDINATE_SCALE))
        }
        return points
    }

    private fun decodeNextValue(
        encoded: String,
        startIndex: Int,
    ): Pair<Int, Int> {
        var index = startIndex
        var shift = 0
        var result = 0
        while (index < encoded.length) {
            val byte = encoded[index++].code - ASCII_OFFSET
            result = result or ((byte and CHUNK_MASK) shl shift)
            shift += BITS_PER_CHUNK
            if (byte < CONTINUE_BIT) break
        }
        val delta = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        return index to delta
    }
}
