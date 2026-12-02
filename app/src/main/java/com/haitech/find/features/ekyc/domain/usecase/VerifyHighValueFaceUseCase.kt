package com.haitech.find.features.ekyc.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import com.haitech.find.features.ekyc.domain.contract.FaceVerifyResult
import javax.inject.Inject

/** Xác thực khuôn mặt cho giao dịch >= 20tr → cấp faceVerifyToken (TTL 3 phút). */
class VerifyHighValueFaceUseCase
    @Inject
    constructor(
        private val ekycRepository: EkycRepository,
    ) {
        suspend operator fun invoke(probeEmbedding: List<Float>): FinDResult<FaceVerifyResult> =
            ekycRepository.verifyHighValueFace(probeEmbedding)
    }
