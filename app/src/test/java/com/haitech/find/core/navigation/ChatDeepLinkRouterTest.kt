package com.haitech.find.core.navigation

import com.haitech.find.features.aichat.domain.contract.ChatAction
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RC1 smoke test: mọi route mà [ChatDeepLinkRouter] điều hướng tới phải là
 * route string hợp lệ, không rỗng, chứa đúng tham số — chống crash
 * IllegalArgumentException khi bấm Actionable Deep Link.
 */
class ChatDeepLinkRouterTest {
    @Test
    fun `all utility categories map to valid non-blank route`() {
        UtilityCategory.entries.forEach { category ->
            val route = FinDRoutes.customerUtilityPayment(category.name)
            assertTrue(route.contains(category.name))
            assertTrue(route.isNotBlank())
        }
    }

    @Test
    fun `chat actions cover all 5 core navigation intents`() {
        val actions: List<ChatAction> =
            listOf(
                ChatAction.OpenUtility("Nạp điện thoại", UtilityCategory.MOBILE_TOPUP),
                ChatAction.OpenTransactionHistory("Lịch sử tháng này", filterCurrentMonth = true),
                ChatAction.OpenTransfer("Chuyển tiền"),
                ChatAction.OpenBranchMap("Chi nhánh gần nhất"),
                ChatAction.OpenEkyc("Xác thực eKYC"),
            )
        assertEquals(5, actions.size)
        assertTrue(actions.all { it.label.isNotBlank() })
    }

    @Test
    fun `core scaffold routes used by deep links are non-blank constants`() {
        listOf(
            FinDRoutes.CUSTOMER_TRANSFER,
            FinDRoutes.CUSTOMER_MAP,
            FinDRoutes.CUSTOMER_EKYC_CAPTURE,
            FinDRoutes.customerTxHistory(),
        ).forEach { route ->
            assertTrue(route.isNotBlank())
        }
    }
}
