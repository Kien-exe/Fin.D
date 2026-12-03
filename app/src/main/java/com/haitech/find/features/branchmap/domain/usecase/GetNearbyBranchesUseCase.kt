package com.haitech.find.features.branchmap.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import javax.inject.Inject

/** Lấy toàn bộ chi nhánh và xếp hạng tăng dần theo khoảng cách đường bộ thực tế (gần → xa). */
class GetNearbyBranchesUseCase
    @Inject
    constructor(
        private val repository: BranchMapRepository,
    ) {
        suspend operator fun invoke(userLocation: GeoPoint): FinDResult<List<BranchWithDistance>> =
            repository.getBranchesRankedByRoad(userLocation)
    }
