package com.haitech.find.features.account.presentation

import com.google.common.truth.Truth.assertThat
import com.haitech.find.core.common.UiState
import com.haitech.find.features.account.domain.model.AccountType
import com.haitech.find.features.account.domain.model.BankAccount
import com.haitech.find.features.account.domain.repository.AccountRepository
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

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadAccounts_successWithData_emitsSuccessState() = runTest {
        val fakeAccounts = listOf(
            BankAccount("1", "1903 0001", AccountType.CHECKING, 10_000_000L)
        )
        every { mockRepository.observeAccounts(any()) } returns flowOf(Result.success(fakeAccounts))

        val viewModel = AccountViewModel(mockRepository)
        assertThat(viewModel.uiState.value).isEqualTo(UiState.Loading)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state).isInstanceOf(UiState.Success::class.java)
        assertThat((state as UiState.Success).data).isEqualTo(fakeAccounts)
    }

    @Test
    fun loadAccounts_emptyData_emitsEmptyDoDState() = runTest {
        every { mockRepository.observeAccounts(any()) } returns flowOf(Result.success(emptyList()))

        val viewModel = AccountViewModel(mockRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state).isInstanceOf(UiState.Empty::class.java)
        val emptyState = state as UiState.Empty
        assertThat(emptyState.message).contains("chưa có tài khoản")
        assertThat(emptyState.ctaLabel).isNotNull()
    }

    @Test
    fun loadAccounts_failure_emitsErrorDoDState() = runTest {
        val errorMessage = "Mạng không khả dụng"
        every { mockRepository.observeAccounts(any()) } returns flowOf(
            Result.failure(RuntimeException(errorMessage))
        )

        val viewModel = AccountViewModel(mockRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state).isInstanceOf(UiState.Error::class.java)
        assertThat((state as UiState.Error).message).isEqualTo(errorMessage)
    }

    @Test
    fun loadAccounts_flowThrowsException_catchesAndEmitsError() = runTest {
        every { mockRepository.observeAccounts(any()) } returns flow {
            throw IllegalStateException("Lỗi đường truyền socket")
        }

        val viewModel = AccountViewModel(mockRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state).isInstanceOf(UiState.Error::class.java)
        assertThat((state as UiState.Error).message).contains("Lỗi đường truyền socket")
    }
}
