package com.haitech.find.features.branchmap.domain.contract

import com.haitech.find.core.domain.FinDResult

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

data class BankBranch(
    val id: String,
    val name: String,
    val address: String,
    val openHours: String,
    val phone: String,
    val location: GeoPoint,
)

data class BranchWithDistance(
    val branch: BankBranch,
    val distanceMeters: Int,
)

data class WalkingRoute(
    val targetBranchId: String,
    val polylinePoints: List<GeoPoint>,
    val distanceMeters: Int,
    val durationMinutes: Int,
)

/** Ứng viên chi nhánh để so sánh đường đi bộ thực tế (tối đa 5). */
data class WalkingCandidate(
    val branchId: String,
    val location: GeoPoint,
)

interface BranchMapRepository {
    suspend fun getAllBranches(): FinDResult<List<BankBranch>>

    /**
     * Lấy danh sách chi nhánh và xếp hạng tăng dần theo quãng đường ĐƯỜNG BỘ thực tế
     * (OSRM Distance Matrix hoặc Multi-Target Dijkstra trên đồ thị đường bộ).
     */
    suspend fun getBranchesRankedByRoad(origin: GeoPoint): FinDResult<List<BranchWithDistance>>

    suspend fun getWalkingRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        targetBranchId: String,
    ): FinDResult<WalkingRoute>

    /**
     * Chọn chi nhánh có quãng đường đường bộ THỰC TẾ ngắn nhất trong [candidates]
     * rồi trả về polyline đường bộ của chi nhánh thắng.
     */
    suspend fun getNearestWalkingRoute(
        origin: GeoPoint,
        candidates: List<WalkingCandidate>,
    ): FinDResult<WalkingRoute>
}
