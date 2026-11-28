package com.haitech.find.features.ekyc.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.EkycQueueItem
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import com.haitech.find.features.ekyc.domain.contract.EkycSubmission
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mock hàng đợi eKYC cho Officer + upload khuôn mặt.
 * Sprint 5 Dev B sẽ thay bằng FirebaseEkycRepositoryImpl (lưu ảnh base64 vào
 * `users/{uid}.ekycFaceImageBase64` theo quyết định ERD — không dùng Storage).
 */
@Singleton
class FakeEkycRepositoryImpl
    @Inject
    constructor() : EkycRepository {
        private val queue =
            mutableListOf(
                EkycQueueItem(
                    customerUid = "cus_01",
                    fullName = "Trần Thị Mai",
                    email = "mai.tran@find.vn",
                    phone = "0912 345 678",
                    status = EkycStatus.PENDING,
                    updatedAtEpochMs = System.currentTimeMillis() - 3_600_000,
                ),
                EkycQueueItem(
                    customerUid = "cus_02",
                    fullName = "Lê Hoàng Nam",
                    email = "nam.le@find.vn",
                    phone = "0938 111 222",
                    status = EkycStatus.UNVERIFIED,
                    updatedAtEpochMs = System.currentTimeMillis() - 7_200_000,
                ),
                EkycQueueItem(
                    customerUid = "cus_03",
                    fullName = "Phạm Thu Hà",
                    email = "ha.pham@find.vn",
                    phone = "0977 888 999",
                    status = EkycStatus.UNVERIFIED,
                    updatedAtEpochMs = System.currentTimeMillis() - 86_400_000,
                ),
                EkycQueueItem(
                    customerUid = "cus_04",
                    fullName = "Đỗ Minh Quân",
                    email = "quan.do@find.vn",
                    phone = "0905 654 321",
                    status = EkycStatus.VERIFIED,
                    updatedAtEpochMs = System.currentTimeMillis() - 172_800_000,
                ),
                EkycQueueItem(
                    customerUid = "cus_05",
                    fullName = "Vũ Thanh Tùng",
                    email = "tung.vu@find.vn",
                    phone = "0989 777 111",
                    status = EkycStatus.PENDING,
                    updatedAtEpochMs = System.currentTimeMillis() - 259_200_000,
                ),
            )

        override fun observeOfficerEkycQueue(): Flow<FinDResult<List<EkycQueueItem>>> =
            flow {
                delay(300)
                emit(FinDResult.Success(queue.sortedByDescending { it.updatedAtEpochMs }))
            }

        override suspend fun submitFaceVerification(submission: EkycSubmission): FinDResult<EkycStatus> {
            delay(800) // Giả lập upload + chấm điểm liveness
            if (submission.imageBytes.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Ảnh khuôn mặt rỗng"))
            }
            // Self enroll → PENDING chờ Officer duyệt; Officer hỗ trợ → VERIFIED luôn (demo)
            val newStatus =
                if (submission.mode == EkycMode.OFFICER_ASSISTED_ENROLL) {
                    EkycStatus.VERIFIED
                } else {
                    EkycStatus.PENDING
                }
            val index = queue.indexOfFirst { it.customerUid == submission.targetCustomerUid }
            if (index >= 0) {
                queue[index] = queue[index].copy(status = newStatus, updatedAtEpochMs = System.currentTimeMillis())
            }
            return FinDResult.Success(newStatus)
        }

        override suspend fun approveCustomersEkyc(customerUids: List<String>): FinDResult<Unit> {
            delay(400)
            customerUids.forEach { uid ->
                val index = queue.indexOfFirst { it.customerUid == uid }
                if (index >= 0) {
                    queue[index] =
                        queue[index].copy(status = EkycStatus.VERIFIED, updatedAtEpochMs = System.currentTimeMillis())
                }
            }
            return FinDResult.Success(Unit)
        }
    }
