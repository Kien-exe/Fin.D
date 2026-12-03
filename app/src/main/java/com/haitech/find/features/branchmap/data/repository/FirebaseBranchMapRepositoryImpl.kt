package com.haitech.find.features.branchmap.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.data.remote.OsrmRoadRouter
import com.haitech.find.features.branchmap.domain.calculator.RoadGraphRouter
import com.haitech.find.features.branchmap.domain.contract.BankBranch
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repo bản đồ thật: đọc collection `branches` (public read) + gọi Cloud Function
 * `getWalkingDirections` / `getNearestWalkingDirections` (Google Directions hoặc OSRM / A\*),
 * đồng thời xếp hạng toàn bộ chi nhánh theo khoảng cách đường bộ thực tế.
 */
@Singleton
class FirebaseBranchMapRepositoryImpl
    @Inject
    constructor(
        private val firestore: FirebaseFirestore,
        private val functions: FirebaseFunctions,
        private val osrmRoadRouter: OsrmRoadRouter,
    ) : BranchMapRepository {
        override suspend fun getAllBranches(): FinDResult<List<BankBranch>> =
            runCatching {
                firestore.collection(COLLECTION_BRANCHES).get().await()
            }.fold(
                onSuccess = { snapshot ->
                    FinDResult.Success(
                        snapshot.documents.mapNotNull { doc -> doc.toBranch() },
                    )
                },
                onFailure = { error -> FinDResult.Failure(error.toFinDError()) },
            )

        override suspend fun getBranchesRankedByRoad(origin: GeoPoint): FinDResult<List<BranchWithDistance>> =
            when (val branchesResult = getAllBranches()) {
                is FinDResult.Success -> {
                    val branches = branchesResult.data
                    val osrmDistances = osrmRoadRouter.computeRoadDistances(origin, branches.map { it.location })
                    val ranked =
                        if (osrmDistances != null && osrmDistances.size == branches.size && osrmDistances.any { it < Int.MAX_VALUE }) {
                            val graphFallback by lazy {
                                RoadGraphRouter.rankBranches(origin, branches).associate { it.branch.id to it.distanceMeters }
                            }
                            branches
                                .mapIndexed { index, branch ->
                                    val dist =
                                        osrmDistances[index].takeIf { it < Int.MAX_VALUE }
                                            ?: graphFallback.getValue(branch.id)
                                    BranchWithDistance(branch = branch, distanceMeters = dist)
                                }.sortedBy { it.distanceMeters }
                        } else {
                            RoadGraphRouter.rankBranches(origin, branches)
                        }
                    FinDResult.Success(ranked)
                }
                is FinDResult.Failure -> branchesResult
            }

        override suspend fun getWalkingRoute(
            origin: GeoPoint,
            destination: GeoPoint,
            targetBranchId: String,
        ): FinDResult<WalkingRoute> =
            runCatching {
                functions
                    .getHttpsCallable(FUNCTION_GET_DIRECTIONS)
                    .call(
                        mapOf(
                            FIELD_ORIGIN_LAT to origin.latitude,
                            FIELD_ORIGIN_LNG to origin.longitude,
                            FIELD_DEST_LAT to destination.latitude,
                            FIELD_DEST_LNG to destination.longitude,
                            FIELD_TARGET_BRANCH_ID to targetBranchId,
                        ),
                    ).await()
                    .data
            }.fold(
                onSuccess = { data -> data.toWalkingRoute(targetBranchId) },
                onFailure = { error ->
                    val fallback =
                        osrmRoadRouter.findRoadRoute(origin, destination, targetBranchId)
                            ?: RoadGraphRouter.findShortestRoute(origin, destination, targetBranchId)
                    if (fallback.polylinePoints.size >= 2) {
                        FinDResult.Success(fallback)
                    } else {
                        FinDResult.Failure(error.toFinDError())
                    }
                },
            )

        override suspend fun getNearestWalkingRoute(
            origin: GeoPoint,
            candidates: List<WalkingCandidate>,
        ): FinDResult<WalkingRoute> =
            runCatching {
                functions
                    .getHttpsCallable(FUNCTION_GET_NEAREST_DIRECTIONS)
                    .call(
                        mapOf(
                            FIELD_ORIGIN_LAT to origin.latitude,
                            FIELD_ORIGIN_LNG to origin.longitude,
                            FIELD_CANDIDATES to
                                candidates.map { candidate ->
                                    mapOf(
                                        FIELD_BRANCH_ID to candidate.branchId,
                                        FIELD_LAT to candidate.location.latitude,
                                        FIELD_LNG to candidate.location.longitude,
                                    )
                                },
                        ),
                    ).await()
                    .data
            }.fold(
                onSuccess = { data -> data.toWalkingRoute(candidates.firstOrNull()?.branchId.orEmpty()) },
                onFailure = {
                    if (candidates.isEmpty()) {
                        FinDResult.Failure(FinDError.Unknown("Danh sách chi nhánh ứng viên rỗng"))
                    } else {
                        val osrmDistances = osrmRoadRouter.computeRoadDistances(origin, candidates.map { it.location })
                        val winner =
                            if (osrmDistances != null && osrmDistances.size == candidates.size) {
                                val idx = osrmDistances.indices.minByOrNull { osrmDistances[it] } ?: 0
                                candidates[idx]
                            } else {
                                null
                            }
                        val route =
                            if (winner != null) {
                                osrmRoadRouter.findRoadRoute(origin, winner.location, winner.branchId)
                                    ?: RoadGraphRouter.findShortestRoute(origin, winner.location, winner.branchId)
                            } else {
                                RoadGraphRouter.findNearestRoute(origin, candidates)
                            }
                        FinDResult.Success(route)
                    }
                },
            )

        /** Parse payload chung của getWalkingDirections / getNearestWalkingDirections. */
        private fun Any?.toWalkingRoute(fallbackBranchId: String): FinDResult<WalkingRoute> {
            @Suppress("UNCHECKED_CAST")
            val map = this as? Map<String, Any?>
            if (map == null) {
                return FinDResult.Failure(FinDError.Unknown("Phản hồi chỉ đường không hợp lệ"))
            }
            val points =
                (map[FIELD_POLYLINE_POINTS] as? List<*>)
                    ?.mapNotNull { point ->
                        val p = point as? Map<*, *>
                        val lat = (p?.get(FIELD_LATITUDE) as? Number)?.toDouble()
                        val lng = (p?.get(FIELD_LONGITUDE) as? Number)?.toDouble()
                        if (lat != null && lng != null) GeoPoint(lat, lng) else null
                    } ?: emptyList()
            return FinDResult.Success(
                WalkingRoute(
                    targetBranchId = map[FIELD_TARGET_BRANCH_ID] as? String ?: fallbackBranchId,
                    polylinePoints = points,
                    distanceMeters = (map[FIELD_DISTANCE_METERS] as? Number)?.toInt() ?: 0,
                    durationMinutes = (map[FIELD_DURATION_MINUTES] as? Number)?.toInt() ?: 0,
                ),
            )
        }

        private fun DocumentSnapshot.toBranch(): BankBranch? {
            val locationMap = get(FIELD_LOCATION) as? Map<*, *>
            val locationLat = (locationMap?.get(FIELD_LATITUDE) as? Number)?.toDouble()
            val legacyLat = (get(FIELD_LAT) as? Number)?.toDouble()
            val locationLng = (locationMap?.get(FIELD_LONGITUDE) as? Number)?.toDouble()
            val legacyLng = (get(FIELD_LNG) as? Number)?.toDouble()
            val lat = locationLat ?: legacyLat
            val lng = locationLng ?: legacyLng
            if (lat == null || lng == null) return null
            return BankBranch(
                id = id,
                name = getString(FIELD_NAME) ?: "Chi nhánh Fin.D",
                address = getString(FIELD_ADDRESS) ?: "",
                openHours = getString(FIELD_OPEN_HOURS) ?: "08:00 - 17:00",
                phone = getString(FIELD_PHONE) ?: "1900 6868",
                location = GeoPoint(lat, lng),
            )
        }

        private companion object {
            const val COLLECTION_BRANCHES = "branches"
            const val FUNCTION_GET_DIRECTIONS = "getWalkingDirections"
            const val FUNCTION_GET_NEAREST_DIRECTIONS = "getNearestWalkingDirections"
            const val FIELD_CANDIDATES = "candidates"
            const val FIELD_BRANCH_ID = "branchId"
            const val FIELD_ORIGIN_LAT = "originLat"
            const val FIELD_ORIGIN_LNG = "originLng"
            const val FIELD_DEST_LAT = "destLat"
            const val FIELD_DEST_LNG = "destLng"
            const val FIELD_TARGET_BRANCH_ID = "targetBranchId"
            const val FIELD_POLYLINE_POINTS = "polylinePoints"
            const val FIELD_DISTANCE_METERS = "distanceMeters"
            const val FIELD_DURATION_MINUTES = "durationMinutes"
            const val FIELD_LATITUDE = "latitude"
            const val FIELD_LONGITUDE = "longitude"
            const val FIELD_LOCATION = "location"
            const val FIELD_LAT = "lat"
            const val FIELD_LNG = "lng"
            const val FIELD_NAME = "name"
            const val FIELD_ADDRESS = "address"
            const val FIELD_OPEN_HOURS = "openHours"
            const val FIELD_PHONE = "phone"
        }
    }
