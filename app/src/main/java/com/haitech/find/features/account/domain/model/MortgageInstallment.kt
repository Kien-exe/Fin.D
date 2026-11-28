package com.haitech.find.features.account.domain.model

import com.haitech.find.core.domain.Money

/** Một kỳ trả góp Mortgage: gốc, lãi, tổng trả và dư nợ còn lại sau kỳ đó. */
data class MortgageInstallment(
    val periodNumber: Int,
    val dueDateEpochMs: Long,
    val principalAmount: Money,
    val interestAmount: Money,
    val totalPayment: Money,
    val remainingBalance: Money,
)
