package com.haitech.find.features.transfer.data.repository

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transfer.domain.contract.BankInfo
import com.haitech.find.features.transfer.domain.contract.RecentRecipient
import com.haitech.find.features.transfer.domain.contract.RecipientLookupResult
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mock danh sách ngân hàng VN + danh bạ gần đây + tra cứu tên chủ TK.
 * Sprint 4 Dev B sẽ thay bằng `FirebaseRecipientRepositoryImpl` (Cloud Function tra cứu).
 */
@Singleton
class FakeRecipientRepositoryImpl
    @Inject
    constructor() : RecipientRepository {
        private val banks =
            listOf(
                BankInfo("FIND", "Fin.D", "Ngân hàng số Fin.D"),
                BankInfo("VCB", "Vietcombank", "Ngân hàng TMCP Ngoại thương Việt Nam"),
                BankInfo("BIDV", "BIDV", "Ngân hàng TMCP Đầu tư và Phát triển Việt Nam"),
                BankInfo("TCB", "Techcombank", "Ngân hàng TMCP Kỹ thương Việt Nam"),
                BankInfo("OCB", "OCB", "Ngân hàng TMCP Phương Đông"),
                BankInfo("MBB", "MB Bank", "Ngân hàng TMCP Quân đội"),
            )

        private val recentRecipients =
            listOf(
                RecentRecipient("r1", "202-002-0002", "Trần Thị Bình", "FIND", "Fin.D", isInternal = true),
                RecentRecipient("r2", "0451000123456", "Nguyễn Văn An", "VCB", "Vietcombank", isInternal = false),
                RecentRecipient("r3", "1900123456789", "Lê Hoàng Nam", "TCB", "Techcombank", isInternal = false),
                RecentRecipient("r4", "1234567890123", "Đỗ Minh Quân", "MBB", "MB Bank", isInternal = false),
            )

        private val namePool =
            listOf("Nguyễn Văn An", "Trần Thị Bình", "Lê Hoàng Nam", "Phạm Thu Hà", "Võ Đức Thắng")

        override fun observeRecentRecipients(userId: String): Flow<FinDResult<List<RecentRecipient>>> =
            flow {
                delay(300)
                emit(FinDResult.Success(recentRecipients))
            }

        override suspend fun getSupportedBanks(): FinDResult<List<BankInfo>> {
            delay(200)
            return FinDResult.Success(banks)
        }

        override suspend fun lookupAccountHolder(
            bankCode: String,
            accountNumber: String,
        ): FinDResult<RecipientLookupResult> {
            delay(400) // Giả lập độ trễ tra cứu
            // Mock deterministic: số TK hợp lệ → tên lấy theo hash đơn giản
            val name = namePool[(accountNumber.hashCode() and Int.MAX_VALUE) % namePool.size]
            return FinDResult.Success(
                RecipientLookupResult(
                    accountNumber = accountNumber,
                    accountName = name,
                    bankCode = bankCode,
                ),
            )
        }
    }
