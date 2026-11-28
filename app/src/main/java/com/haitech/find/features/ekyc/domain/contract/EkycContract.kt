package com.haitech.find.features.ekyc.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import kotlinx.coroutines.flow.Flow

enum class EkycMode {
    CUSTOMER_SELF_ENROLL, // Khách hàng tự đăng ký/xác thực khuôn mặt
    HIGH_VALUE_VERIFY, // Xác thực khuôn mặt trước giao dịch >= 20 triệu
    OFFICER_ASSISTED_ENROLL, // Bank Officer hỗ trợ quét khuôn mặt cho khách tại quầy
}

enum class LivenessStep(val instruction: String) {
    LOOK_STRAIGHT("Giữ khuôn mặt thẳng trong khung oval"),
    BLINK_EYES("Vui lòng chớp mắt nhẹ"),
    TURN_LEFT("Từ từ quay nhẹ đầu sang trái"),
    COMPLETED("Đã hoàn tất kiểm tra sinh trắc học"),
}

data class EkycQueueItem(
    val customerUid: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val status: EkycStatus,
    val updatedAtEpochMs: Long,
)

data class EkycSubmission(
    val targetCustomerUid: String,
    val mode: EkycMode,
    val imageBytes: ByteArray,
    val passedLivenessSteps: List<LivenessStep>,
)

interface EkycRepository {
    fun observeOfficerEkycQueue(): Flow<FinDResult<List<EkycQueueItem>>>

    suspend fun submitFaceVerification(submission: EkycSubmission): FinDResult<EkycStatus>

    suspend fun approveCustomersEkyc(customerUids: List<String>): FinDResult<Unit>
}
