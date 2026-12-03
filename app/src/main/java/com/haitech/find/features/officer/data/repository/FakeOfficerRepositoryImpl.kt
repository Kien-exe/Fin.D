package com.haitech.find.features.officer.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.CustomerCreationResult
import com.haitech.find.features.officer.domain.contract.CustomerProfileChangeRequest
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject

class FakeOfficerRepositoryImpl
    @Inject
    constructor() : OfficerRepository {
        private val customers = MutableStateFlow(defaultCustomers())

        override fun observeCustomers(): Flow<FinDResult<List<CustomerSummary>>> =
            flow {
                delay(700)
                emit(FinDResult.Success(customers.value))
            }

        override fun observeProfileChangeRequests(): Flow<FinDResult<List<CustomerProfileChangeRequest>>> =
            flow { emit(FinDResult.Success(emptyList())) }

        override suspend fun processProfileChangeRequest(requestId: String, approve: Boolean): FinDResult<Unit> =
            FinDResult.Success(Unit)

        override suspend fun createCustomer(customer: CustomerSummary): FinDResult<CustomerCreationResult> {
            delay(500)
            if (customers.value.any { it.email.equals(customer.email, ignoreCase = true) }) {
                return FinDResult.Failure(FinDError.Unknown("Email khách hàng đã tồn tại"))
            }
            customers.value = customers.value + customer
            return FinDResult.Success(
                CustomerCreationResult(
                    customer = customer,
                    oneTimePassword = generateOneTimePassword(),
                ),
            )
        }

        override suspend fun updateCustomer(customer: CustomerSummary): FinDResult<CustomerSummary> {
            delay(500)
            val index = customers.value.indexOfFirst { it.uid == customer.uid }
            if (index == -1) {
                return FinDResult.Failure(FinDError.Unknown("Không tìm thấy khách hàng: ${customer.uid}"))
            }
            val updated = customers.value.toMutableList()
            updated[index] = customer
            customers.value = updated
            return FinDResult.Success(customer)
        }

        private fun defaultCustomers(): List<CustomerSummary> =
            listOf(
                CustomerSummary("cus_01", "Trần Thị Mai", "mai.tran@find.vn", "0912 345 678", EkycStatus.VERIFIED, "1985-04-12", "000000000001"),
                CustomerSummary("cus_02", "Lê Hoàng Nam", "nam.le@find.vn", "0938 111 222", EkycStatus.PENDING, "1988-08-24", "000000000002"),
                CustomerSummary("cus_03", "Phạm Thu Hà", "ha.pham@find.vn", "0977 888 999", EkycStatus.UNVERIFIED, "1992-01-09", "000000000003"),
                CustomerSummary("cus_04", "Đỗ Minh Quân", "quan.do@find.vn", "0905 654 321", EkycStatus.VERIFIED, "1982-06-30", "000000000004"),
                CustomerSummary("cus_05", "Vũ Thanh Tùng", "tung.vu@find.vn", "0989 777 111", EkycStatus.PENDING, "1991-11-18", "000000000005"),
            )

        private companion object {
            const val TEMP_PASSWORD_BYTES = 12
            val SECURE_RANDOM = SecureRandom()
        }

        private fun generateOneTimePassword(): String {
            val bytes = ByteArray(TEMP_PASSWORD_BYTES)
            SECURE_RANDOM.nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
