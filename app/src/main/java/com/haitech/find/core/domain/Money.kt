package com.haitech.find.core.domain

import java.text.NumberFormat
import java.util.Locale

/**
 * Value class tiền tệ chuẩn FinTech.
 *
 * Chốt cứng kiểu `Long` (đơn vị VND nguyên) để tránh tuyệt đối sai số dấu phẩy động
 * (`Double`/`Float`) khi tính toán số dư, lãi suất và giao dịch.
 */
@JvmInline
value class Money(val amountVnd: Long) {
    init {
        require(amountVnd >= 0L) { "Số tiền không được âm: $amountVnd" }
    }

    operator fun plus(other: Money): Money = Money(amountVnd + other.amountVnd)

    operator fun minus(other: Money): Money {
        require(amountVnd >= other.amountVnd) { "Số dư không đủ để trừ" }
        return Money(amountVnd - other.amountVnd)
    }

    fun formatVnd(withSymbol: Boolean = true): String {
        val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amountVnd)
        return if (withSymbol) "$formatted ₫" else formatted
    }
}
