package com.haitech.find.features.ekyc.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import com.haitech.find.features.ekyc.domain.contract.EkycSubmission
import javax.inject.Inject

/** Gửi ảnh chụp khuôn mặt + metadata liveness lên repository (upload eKYC). */
class SubmitEkycFaceUseCase
    @Inject
    constructor(
        private val ekycRepository: EkycRepository,
    ) {
        suspend operator fun invoke(submission: EkycSubmission): FinDResult<EkycStatus> {
            if (submission.targetCustomerUid.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Thiếu định danh khách hàng"))
            }
            if (submission.faceImageBase64.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Ảnh khuôn mặt không hợp lệ"))
            }
            if (submission.passedLivenessSteps.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Chưa hoàn tất kiểm tra sinh trắc học"))
            }
            return ekycRepository.submitFaceVerification(submission)
        }
    }
