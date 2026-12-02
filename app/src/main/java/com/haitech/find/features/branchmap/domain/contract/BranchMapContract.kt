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

    suspend fun getWalkingRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        targetBranchId: String,
    ): FinDResult<WalkingRoute>

    /**
     * Chọn chi nhánh có quãng đường đi bộ THỰC TẾ ngắn nhất trong [candidates]
     * (server xếp hạng bằng Distance Matrix mode=walking rồi trả polyline của điểm thắng).
     */
    suspend fun getNearestWalkingRoute(
        origin: GeoPoint,
        candidates: List<WalkingCandidate>,
    ): FinDResult<WalkingRoute>
}
