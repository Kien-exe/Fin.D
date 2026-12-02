package com.haitech.find.features.branchmap.data.repository

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.domain.calculator.DistanceCalculator
import com.haitech.find.features.branchmap.domain.contract.BankBranch
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import kotlinx.coroutines.delay
import javax.inject.Inject
import kotlin.math.sin

/**
 * Fake repo Sprint 6 Dev A — 6 chi nhánh Fin.D tại TP.HCM + polyline đi bộ mô phỏng.
 * Dev B Sprint 6 sẽ thay bằng Firestore `branches` + Directions API.
 */
class FakeBranchMapRepositoryImpl
    @Inject
    constructor() : BranchMapRepository {
        private val branches =
            listOf(
                BankBranch(
                    id = "br-bitexco",
                    name = "Fin.D Bitexco",
                    address = "2 Hải Triều, Phường Bến Nghé, Quận 1, TP.HCM",
                    openHours = "08:00 - 17:00 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.7725, 106.7030),
                ),
                BankBranch(
                    id = "br-landmark",
                    name = "Fin.D Landmark 81",
                    address = "Landmark 81, 721 Điện Biên Phủ, Quận Bình Thạnh, TP.HCM",
                    openHours = "08:30 - 16:30 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.7945, 106.7220),
                ),
                BankBranch(
                    id = "br-diamond",
                    name = "Fin.D Diamond Plaza",
                    address = "34 Lê Duẩn, Bến Nghé, Quận 1, TP.HCM",
                    openHours = "08:00 - 17:00 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.7769, 106.7045),
                ),
                BankBranch(
                    id = "br-thuduc",
                    name = "Fin.D Thủ Đức",
                    address = "12 Nguyễn Văn Bảo, Phường 4, TP. Thủ Đức, TP.HCM",
                    openHours = "08:00 - 16:30 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.8500, 106.7700),
                ),
                BankBranch(
                    id = "br-tanphu",
                    name = "Fin.D Tân Phú",
                    address = "45 Âu Cơ, Phường 14, Quận Tân Phú, TP.HCM",
                    openHours = "08:00 - 16:30 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.7980, 106.6300),
                ),
                BankBranch(
                    id = "br-q7",
                    name = "Fin.D Quận 7",
                    address = "18 Nguyễn Thị Thập, Phường Tân Phú, Quận 7, TP.HCM",
                    openHours = "08:30 - 17:00 (T2 - T6)",
                    phone = "1900 6868",
                    location = GeoPoint(10.7320, 106.7200),
                ),
            )

        override suspend fun getAllBranches(): FinDResult<List<BankBranch>> {
            delay(NETWORK_DELAY_MS)
            return FinDResult.Success(branches)
        }

        override suspend fun getWalkingRoute(
            origin: GeoPoint,
            destination: GeoPoint,
            targetBranchId: String,
        ): FinDResult<WalkingRoute> {
            delay(NETWORK_DELAY_MS)
            val walkingMeters = simulatedWalkingMeters(origin, destination)
            val durationMinutes = (walkingMeters / METERS_PER_WALKING_MINUTE).toInt().coerceAtLeast(1)
            return FinDResult.Success(
                WalkingRoute(
                    targetBranchId = targetBranchId,
                    polylinePoints = buildPolyline(origin, destination),
                    distanceMeters = walkingMeters,
                    durationMinutes = durationMinutes,
                ),
            )
        }

        /**
         * Mô phỏng `getNearestWalkingDirections`: tính quãng đường đi bộ mô phỏng
         * cho từng ứng viên rồi chọn min — tương đương Distance Matrix mode=walking.
         */
        override suspend fun getNearestWalkingRoute(
            origin: GeoPoint,
            candidates: List<WalkingCandidate>,
        ): FinDResult<WalkingRoute> {
            delay(NETWORK_DELAY_MS)
            if (candidates.isEmpty()) {
                return FinDResult.Failure(
                    com.haitech.find.core.domain.FinDError.Unknown("Danh sách chi nhánh ứng viên rỗng"),
                )
            }
            val winner =
                candidates.minBy { simulatedWalkingMeters(origin, it.location) }
            val walkingMeters = simulatedWalkingMeters(origin, winner.location)
            val durationMinutes = (walkingMeters / METERS_PER_WALKING_MINUTE).toInt().coerceAtLeast(1)
            return FinDResult.Success(
                WalkingRoute(
                    targetBranchId = winner.branchId,
                    polylinePoints = buildPolyline(origin, winner.location),
                    distanceMeters = walkingMeters,
                    durationMinutes = durationMinutes,
                ),
            )
        }

        /** Đường chim bay * hệ số vòng = quãng đường đi bộ mô phỏng. */
        private fun simulatedWalkingMeters(
            origin: GeoPoint,
            destination: GeoPoint,
        ): Int {
            val straight = DistanceCalculator.haversineMeters(origin, destination)
            return (straight * WALKING_DETOUR_FACTOR).toInt().coerceAtLeast(50)
        }

        /** Polyline đường phố mô phỏng với jitter nhẹ để trông tự nhiên. */
        private fun buildPolyline(
            origin: GeoPoint,
            destination: GeoPoint,
        ): List<GeoPoint> {
            val points =
                (0..POLYLINE_STEPS).map { i ->
                    val t = i.toDouble() / POLYLINE_STEPS
                    // Lệch nhẹ đường thẳng để polyline trông tự nhiên như đường phố
                    val jitter = sin(t * Math.PI * 3) * JITTER_DEGREES
                    GeoPoint(
                        latitude = origin.latitude + (destination.latitude - origin.latitude) * t + jitter,
                        longitude = origin.longitude + (destination.longitude - origin.longitude) * t - jitter / 2,
                    )
                }
            // Đảm bảo điểm đầu/cuối trùng chính xác origin/destination
            return listOf(origin) + points.drop(1).dropLast(1) + listOf(destination)
        }

        private companion object {
            const val NETWORK_DELAY_MS = 600L
            const val POLYLINE_STEPS = 14
            const val WALKING_DETOUR_FACTOR = 1.35
            const val METERS_PER_WALKING_MINUTE = 83
            const val JITTER_DEGREES = 0.0004
        }
    }
