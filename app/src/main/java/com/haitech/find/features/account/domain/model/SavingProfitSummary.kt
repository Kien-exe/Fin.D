package com.haitech.find.features.account.domain.model

import com.haitech.find.core.domain.Money

/** Kết quả tính lãi tiết kiệm: lợi nhuận 1 tháng và tổng 1 năm (lãi đơn). */
data class SavingProfitSummary(
    val monthlyProfit: Money,
    val yearlyProfit: Money,
)
