package com.haitech.find.core.utils

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.text.NumberFormat
import java.util.Locale

class FinDNumericFormattingTest {

    private val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))

    @Test
    fun formatCurrency_formatsVNDWithoutDecimalIssues() {
        val balance = 45_250_000L
        val formatted = formatter.format(balance)

        // Phân tách hàng nghìn bằng dấu chấm hoặc khoảng trắng tùy Locale
        assertThat(formatted.replace(".", "").replace(" ", "").replace("\u00A0", "")).isEqualTo("45250000")
    }

    @Test
    fun maskedBalance_hidesSensitiveFiguresProperly() {
        val isVisible = false
        val maskText = "••••••••••• VND"

        val displayText = if (isVisible) "45.250.000 VND" else maskText
        assertThat(displayText).isEqualTo("••••••••••• VND")
        assertThat(displayText).doesNotContain("45")
    }

    @Test
    fun largeNumbers_preserveLongPrecision() {
        // Tránh lỗi float overflow khi số dư lớn
        val largeBalance = 10_000_000_000L // 10 tỷ VND
        val addition = 500_000L
        val total = largeBalance + addition

        assertThat(total).isEqualTo(10_000_500_000L)
    }
}
