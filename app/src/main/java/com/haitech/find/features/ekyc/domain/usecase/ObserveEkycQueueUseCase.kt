package com.haitech.find.features.ekyc.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.ekyc.domain.contract.EkycQueueItem
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Lấy danh sách khách hàng chờ hỗ trợ/duyệt eKYC cho Bank Officer. */
class ObserveEkycQueueUseCase
    @Inject
    constructor(
        private val ekycRepository: EkycRepository,
    ) {
        operator fun invoke(): Flow<FinDResult<List<EkycQueueItem>>> = ekycRepository.observeOfficerEkycQueue()
    }
