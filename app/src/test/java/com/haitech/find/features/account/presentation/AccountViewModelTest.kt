package com.haitech.find.features.account.presentation

import com.google.common.truth.Truth.assertThat
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.auth.domain.contract.UserProfile
import com.haitech.find.features.auth.domain.contract.UserRole
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val mockRepository = mockk<AccountRepository>()
    private val mockGetCurrentUserUseCase = mockk<GetCurrentUserUseCase>()

    private val currentUser =
        UserProfile(
            uid = "uid_customer_123",
            fullName = "Nguyễn Văn Hải",
            email = "customer@find.vn",
            phone = "0901234567",
            role = UserRole.CUSTOMER,
            ekycStatus = EkycStatus.VERIFIED,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { mockGetCurrentUserUseCase.invoke() } returns flowOf(currentUser)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadAccounts_successWithData_emitsSuccessState() =
        runTest {
            val fakeAccounts =
                listOf(
                    BankAccount("1", "current_user", "1903 0001", AccountType.CHECKING, Money(10_000_000L)),
                )
            every { mockRepository.observeAccounts(any()) } returns flowOf(FinDResult.Success(fakeAccounts))

            val viewModel = AccountViewModel(mockRepository, mockGetCurrentUserUseCase)
            assertThat(viewModel.uiState.value).isEqualTo(UiState.Loading)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertThat(state).isInstanceOf(UiState.Success::class.java)
            assertThat((state as UiState.Success).data).isEqualTo(fakeAccounts)
        }

    @Test
    fun loadAccounts_emptyData_emitsEmptyDoDState() =
        runTest {
            every { mockRepository.observeAccounts(any()) } returns flowOf(FinDResult.Success(emptyList()))

            val viewModel = AccountViewModel(mockRepository, mockGetCurrentUserUseCase)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertThat(state).isInstanceOf(UiState.Empty::class.java)
            val emptyState = state as UiState.Empty
            assertThat(emptyState.message).contains("chưa có tài khoản")
            assertThat(emptyState.ctaLabel).isNotNull()
        }

    @Test
    fun loadAccounts_failure_emitsErrorDoDState() =
        runTest {
            val errorMessage = "Mạng không khả dụng"
            every { mockRepository.observeAccounts(any()) } returns
                flowOf(
                    FinDResult.Failure(FinDError.NetworkUnavailable),
                )

            val viewModel = AccountViewModel(mockRepository, mockGetCurrentUserUseCase)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertThat(state).isInstanceOf(UiState.Error::class.java)
            assertThat((state as UiState.Error).message).isEqualTo(errorMessage)
        }

    @Test
    fun loadAccounts_flowThrowsException_catchesAndEmitsError() =
        runTest {
            every { mockRepository.observeAccounts(any()) } returns
                flow {
                    throw IllegalStateException("Lỗi đường truyền socket")
                }

            val viewModel = AccountViewModel(mockRepository, mockGetCurrentUserUseCase)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertThat(state).isInstanceOf(UiState.Error::class.java)
            assertThat((state as UiState.Error).message).contains("Lỗi đường truyền socket")
        }
}
