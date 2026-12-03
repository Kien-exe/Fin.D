package com.haitech.find.features.branchmap.data.remote

import com.haitech.find.features.branchmap.domain.calculator.PolylineDecoder
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Định tuyến đường bộ thực tế qua OSRM (dữ liệu đường phố OpenStreetMap, không cần API key).
 * Trả về `null` khi offline / timeout để tầng repository fallback về [RoadGraphRouter] (A\* / Dijkstra).
 */
@Singleton
class OsrmRoadRouter
    @Inject
    constructor() {
        suspend fun findRoadRoute(
            origin: GeoPoint,
            destination: GeoPoint,
            targetBranchId: String,
        ): WalkingRoute? =
            withContext(Dispatchers.IO) {
                runCatching {
                    val url =
                        String.format(
                            Locale.US,
                            "%s/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=polyline",
                            BASE_URL,
                            origin.longitude,
                            origin.latitude,
                            destination.longitude,
                            destination.latitude,
                        )
                    val body = fetchGet(url) ?: return@withContext null
                    val json = JSONObject(body)
                    if (json.optString("code") != STATUS_OK) return@withContext null
                    val routes = json.optJSONArray("routes") ?: return@withContext null
                    if (routes.length() == 0) return@withContext null

                    val route = routes.getJSONObject(0)
                    val distanceMeters = route.optDouble("distance", 0.0).roundToInt().coerceAtLeast(1)
                    val encodedPolyline = route.optString("geometry")
                    val points = PolylineDecoder.decode(encodedPolyline)
                    if (points.size < 2) return@withContext null

                    WalkingRoute(
                        targetBranchId = targetBranchId,
                        polylinePoints = points,
                        distanceMeters = distanceMeters,
                        durationMinutes = (distanceMeters / METERS_PER_MINUTE).roundToInt().coerceAtLeast(1),
                    )
                }.getOrNull()
            }

        suspend fun computeRoadDistances(
            origin: GeoPoint,
            destinations: List<GeoPoint>,
        ): List<Int>? =
            withContext(Dispatchers.IO) {
                if (destinations.isEmpty()) return@withContext emptyList()
                runCatching {
                    val coords =
                        buildString {
                            append(String.format(Locale.US, "%.6f,%.6f", origin.longitude, origin.latitude))
                            destinations.forEach { pt ->
                                append(String.format(Locale.US, ";%.6f,%.6f", pt.longitude, pt.latitude))
                            }
                        }
                    val destIndices = (1..destinations.size).joinToString(";")
                    val url = "$BASE_URL/table/v1/driving/$coords?sources=0&destinations=$destIndices&annotations=distance"
                    val body = fetchGet(url) ?: return@withContext null
                    val json = JSONObject(body)
                    if (json.optString("code") != STATUS_OK) return@withContext null
                    val distancesArray = json.optJSONArray("distances")?.optJSONArray(0) ?: return@withContext null
                    if (distancesArray.length() != destinations.size) return@withContext null

                    List(destinations.size) { index ->
                        val raw =
                            if (distancesArray.isNull(index)) {
                                -1.0
                            } else {
                                distancesArray.optDouble(index, -1.0)
                            }
                        if (raw < 0.0) {
                            Int.MAX_VALUE
                        } else {
                            raw.roundToInt().coerceAtLeast(1)
                        }
                    }
                }.getOrNull()
            }

        private fun fetchGet(urlString: String): String? {
            val connection = (URL(urlString).openConnection() as HttpURLConnection)
            return try {
                connection.requestMethod = "GET"
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("User-Agent", USER_AGENT)
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    null
                } else {
                    connection.inputStream.bufferedReader().use { it.readText() }
                }
            } finally {
                connection.disconnect()
            }
        }

        private companion object {
            const val BASE_URL = "https://router.project-osrm.org"
            const val STATUS_OK = "Ok"
            const val CONNECT_TIMEOUT_MS = 3_000
            const val READ_TIMEOUT_MS = 4_000
            const val METERS_PER_MINUTE = 80.0
            const val USER_AGENT = "FinD-Android/1.0"
        }
    }
