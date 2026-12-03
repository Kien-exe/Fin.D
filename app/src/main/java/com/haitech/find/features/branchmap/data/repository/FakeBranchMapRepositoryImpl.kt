package com.haitech.find.features.branchmap.data.repository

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
import javax.inject.Inject

/**
 * Repo bản đồ mặc định: dùng OSRM (đường bộ thực tế OpenStreetMap) và fallback sang
 * thuật toán tìm đường ngắn nhất A\* / Multi-Target Dijkstra trên [RoadGraphRouter].
 */
class FakeBranchMapRepositoryImpl
    @Inject
    constructor(
        private val osrmRoadRouter: OsrmRoadRouter,
    ) : BranchMapRepository {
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

        override suspend fun getAllBranches(): FinDResult<List<BankBranch>> = FinDResult.Success(branches)

        override suspend fun getBranchesRankedByRoad(origin: GeoPoint): FinDResult<List<BranchWithDistance>> {
            val osrmDistances = osrmRoadRouter.computeRoadDistances(origin, branches.map { it.location })
            val ranked =
                if (osrmDistances != null && osrmDistances.size == branches.size && osrmDistances.any { it < Int.MAX_VALUE }) {
                    val graphFallback by lazy {
                        RoadGraphRouter.rankBranches(origin, branches).associate { it.branch.id to it.distanceMeters }
                    }
                    branches
                        .mapIndexed { index, branch ->
                            val dist = osrmDistances[index].takeIf { it < Int.MAX_VALUE } ?: graphFallback.getValue(branch.id)
                            BranchWithDistance(branch = branch, distanceMeters = dist)
                        }.sortedBy { it.distanceMeters }
                } else {
                    RoadGraphRouter.rankBranches(origin, branches)
                }
            return FinDResult.Success(ranked)
        }

        override suspend fun getWalkingRoute(
            origin: GeoPoint,
            destination: GeoPoint,
            targetBranchId: String,
        ): FinDResult<WalkingRoute> {
            val route =
                osrmRoadRouter.findRoadRoute(origin, destination, targetBranchId)
                    ?: RoadGraphRouter.findShortestRoute(origin, destination, targetBranchId)
            return FinDResult.Success(route)
        }

        override suspend fun getNearestWalkingRoute(
            origin: GeoPoint,
            candidates: List<WalkingCandidate>,
        ): FinDResult<WalkingRoute> {
            if (candidates.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Danh sách chi nhánh ứng viên rỗng"))
            }

            val osrmDistances = osrmRoadRouter.computeRoadDistances(origin, candidates.map { it.location })
            if (osrmDistances != null && osrmDistances.size == candidates.size) {
                val winnerIndex = osrmDistances.indices.minByOrNull { osrmDistances[it] } ?: 0
                if (osrmDistances[winnerIndex] < Int.MAX_VALUE) {
                    val winner = candidates[winnerIndex]
                    val route =
                        osrmRoadRouter.findRoadRoute(origin, winner.location, winner.branchId)
                            ?: RoadGraphRouter.findShortestRoute(origin, winner.location, winner.branchId)
                    return FinDResult.Success(route)
                }
            }

            return FinDResult.Success(RoadGraphRouter.findNearestRoute(origin, candidates))
        }
    }
