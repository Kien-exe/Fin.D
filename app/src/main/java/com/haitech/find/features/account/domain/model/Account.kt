package com.haitech.find.features.account.domain.model

enum class AccountType {
    CHECKING,
    SAVING,
    MORTGAGE
}

data class BankAccount(
    val id: String,
    val accountNumber: String,
    val type: AccountType,
    val balance: Long,                       // Đơn vị VND nguyên (tránh sai số Double/Float)
    val interestRatePercent: Double? = null, // Dành riêng cho SAVING
    val mortgagePaymentAmount: Long? = null, // Dành riêng cho MORTGAGE
    val mortgageCycleDays: Int? = null       // 14 (2 tuần) hoặc 30 (hàng tháng)
)
