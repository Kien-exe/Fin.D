package com.haitech.find.features.account.data.repository

import com.google.common.truth.Truth.assertThat
import com.haitech.find.features.account.domain.model.AccountType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class FakeAccountRepositoryTest {

    private lateinit var repository: FakeAccountRepositoryImpl

    @Before
    fun setUp() {
        repository = FakeAccountRepositoryImpl()
    }

    @Test
    fun observeAccounts_returnsAllThreeRequiredAccountTypes() = runTest {
        val result = repository.observeAccounts("test_user_id").first()

        assertThat(result.isSuccess).isTrue()
        val accounts = result.getOrNull()
        assertThat(accounts).isNotNull()
        assertThat(accounts).hasSize(3)

        val types = accounts!!.map { it.type }
        assertThat(types).containsExactly(
            AccountType.CHECKING,
            AccountType.SAVING,
            AccountType.MORTGAGE
        ).inOrder()
    }

    @Test
    fun observeAccounts_balancesMatchExpectedValues() = runTest {
        val result = repository.observeAccounts("test_user_id").first()
        val accounts = result.getOrThrow()

        val checking = accounts.first { it.type == AccountType.CHECKING }
        val saving = accounts.first { it.type == AccountType.SAVING }
        val mortgage = accounts.first { it.type == AccountType.MORTGAGE }

        assertThat(checking.balance).isEqualTo(45_250_000L)
        assertThat(saving.balance).isEqualTo(120_000_000L)
        assertThat(mortgage.balance).isEqualTo(850_000_000L)
    }
}
