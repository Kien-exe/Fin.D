package com.haitech.find.features.branchmap.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.domain.calculator.DistanceCalculator
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import javax.inject.Inject

/** Lấy toàn bộ chi nhánh + tính khoảng cách Haversine, sắp xếp tăng dần (gần → xa). */
class GetNearbyBranchesUseCase
    @Inject
    constructor(
        private val repository: BranchMapRepository,
    ) {
        suspend operator fun invoke(userLocation: GeoPoint): FinDResult<List<BranchWithDistance>> =
            when (val result = repository.getAllBranches()) {
                is FinDResult.Success ->
                    FinDResult.Success(
                        result.data
                            .map { branch ->
                                BranchWithDistance(
                                    branch = branch,
                                    distanceMeters =
                                        DistanceCalculator.haversineMeters(
                                            userLocation,
                                            branch.location,
                                        ),
                                )
                            }.sortedBy { it.distanceMeters },
                    )
                is FinDResult.Failure -> result
            }
    }
