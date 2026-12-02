package com.haitech.find.features.branchmap.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import javax.inject.Inject

/**
 * Tìm chi nhánh có đường đi bộ thực tế ngắn nhất trong nhóm ứng viên
 * (server so Distance Matrix mode=walking — KHÔNG phải khoảng cách chim bay).
 */
class GetNearestWalkingRouteUseCase
    @Inject
    constructor(
        private val repository: BranchMapRepository,
    ) {
        suspend operator fun invoke(
            origin: GeoPoint,
            candidates: List<WalkingCandidate>,
        ): FinDResult<WalkingRoute> = repository.getNearestWalkingRoute(origin, candidates)
    }
