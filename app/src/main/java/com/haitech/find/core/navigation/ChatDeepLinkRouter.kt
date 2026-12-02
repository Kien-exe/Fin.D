package com.haitech.find.core.navigation

import androidx.navigation.NavHostController
import com.haitech.find.features.aichat.domain.contract.ChatAction

/**
 * Ánh xạ an toàn `ChatAction` (từ AI Chatbot) sang route trong CustomerScaffold.
 * Chỉ đi qua sealed type đã whitelist + `launchSingleTop` — chống crash route lạ
 * và chặn mở chồng màn hình khi bấm nhanh Deep Link 2 lần.
 */
class ChatDeepLinkRouter(
    private val navController: NavHostController,
) {
    fun navigate(action: ChatAction) {
        when (action) {
            is ChatAction.OpenUtility ->
                navController.navigate(FinDRoutes.customerUtilityPayment(action.category.name)) {
                    launchSingleTop = true
                }

            is ChatAction.OpenTransactionHistory ->
                navController.navigate(FinDRoutes.customerTxHistory()) {
                    launchSingleTop = true
                }

            is ChatAction.OpenTransfer ->
                navController.navigate(FinDRoutes.CUSTOMER_TRANSFER) {
                    launchSingleTop = true
                }

            is ChatAction.OpenBranchMap ->
                navController.navigate(FinDRoutes.CUSTOMER_MAP) {
                    launchSingleTop = true
                }

            is ChatAction.OpenEkyc ->
                navController.navigate(FinDRoutes.CUSTOMER_EKYC_CAPTURE) {
                    launchSingleTop = true
                }
        }
    }
}
