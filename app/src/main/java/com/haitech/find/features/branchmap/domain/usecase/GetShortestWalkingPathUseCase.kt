package com.haitech.find.features.branchmap.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import javax.inject.Inject

/** Lấy polyline + khoảng cách + thời gian đi bộ tới chi nhánh đích. */
class GetShortestWalkingPathUseCase
    @Inject
    constructor(
        private val repository: BranchMapRepository,
    ) {
        suspend operator fun invoke(
            origin: GeoPoint,
            destination: GeoPoint,
            targetBranchId: String,
        ): FinDResult<WalkingRoute> = repository.getWalkingRoute(origin, destination, targetBranchId)
    }
