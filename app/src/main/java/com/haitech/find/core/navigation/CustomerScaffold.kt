package com.haitech.find.core.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.presentation.AccountDashboardScreen
import com.haitech.find.features.account.presentation.detail.CheckingDetailScreen
import com.haitech.find.features.account.presentation.detail.MortgageDetailScreen
import com.haitech.find.features.account.presentation.detail.SavingDetailScreen
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.presentation.EkycCameraScreen
import com.haitech.find.features.payment.presentation.GatewayTopUpScreen
import com.haitech.find.features.payment.presentation.GatewayTopUpViewModel
import com.haitech.find.features.payment.presentation.PaymentResultScreen
import com.haitech.find.features.profile.presentation.CustomerProfileScreen
import com.haitech.find.features.transaction.domain.contract.TransactionType
import com.haitech.find.features.transaction.presentation.depositwithdraw.DepositWithdrawScreen
import com.haitech.find.features.transaction.presentation.history.TransactionHistoryScreen
import com.haitech.find.features.transfer.presentation.TransferConfirmScreen
import com.haitech.find.features.transfer.presentation.TransferReceiptScreen
import com.haitech.find.features.transfer.presentation.TransferScreen
import com.haitech.find.features.transfer.presentation.TransferViewModel

sealed class CustomerTab(val route: String, val title: String, val icon: ImageVector) {
    data object Home : CustomerTab(FinDRoutes.CUSTOMER_HOME, "Tài khoản", Icons.Default.AccountBalance)

    data object Transfer : CustomerTab(FinDRoutes.CUSTOMER_TRANSFER, "Giao dịch", Icons.AutoMirrored.Filled.Send)

    data object Map : CustomerTab(FinDRoutes.CUSTOMER_MAP, "Bản đồ", Icons.Default.Map)

    data object Chatbot : CustomerTab(FinDRoutes.CUSTOMER_CHATBOT, "AI Chat", Icons.Default.SmartToy)

    data object Profile : CustomerTab(FinDRoutes.CUSTOMER_PROFILE, "Hồ sơ", Icons.Default.Person)
}

/**
 * CustomerScaffold — Bottom Navigation + Nested NavHost riêng cho luồng Customer (RBAC tầng Navigation).
 *
 * Sở hữu [rememberNavController] nội bộ để điều hướng giữa các tab và giữ backstack riêng.
 */
@Composable
fun CustomerScaffold(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val internalNavController = rememberNavController()
    val tabs =
        listOf(
            CustomerTab.Home,
            CustomerTab.Transfer,
            CustomerTab.Map,
            CustomerTab.Chatbot,
            CustomerTab.Profile,
        )
    val currentRoute = internalNavController.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = NavyDark,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            internalNavController.navigate(tab.route) {
                                popUpTo(FinDRoutes.CUSTOMER_HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        colors =
                            NavigationBarItemDefaults.colors(
                                selectedIconColor = NavyDark,
                                selectedTextColor = EmeraldPrimary,
                                indicatorColor = EmeraldPrimary,
                                unselectedIconColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                                unselectedTextColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                            ),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = internalNavController,
            startDestination = FinDRoutes.CUSTOMER_HOME,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            composable(FinDRoutes.CUSTOMER_HOME) {
                AccountDashboardScreen(
                    onAccountClick = { account ->
                        val route =
                            when (account.type) {
                                AccountType.CHECKING -> FinDRoutes.customerCheckingDetail(account.id)
                                AccountType.SAVING -> FinDRoutes.customerSavingDetail(account.id)
                                AccountType.MORTGAGE -> FinDRoutes.customerMortgageDetail(account.id)
                            }
                        internalNavController.navigate(route)
                    },
                )
            }
            composable(
                route = FinDRoutes.CUSTOMER_CHECKING_DETAIL,
                arguments =
                    listOf(navArgument(FinDRoutes.ARG_ACCOUNT_ID) { type = NavType.StringType }),
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getString(FinDRoutes.ARG_ACCOUNT_ID).orEmpty()
                CheckingDetailScreen(
                    accountId = accountId,
                    onNavigateDepositWithdraw = { id, type ->
                        internalNavController.navigate(
                            FinDRoutes.customerDepositWithdraw(id, type == TransactionType.DEPOSIT),
                        )
                    },
                    onNavigateHistory = { id ->
                        internalNavController.navigate(FinDRoutes.customerTxHistory(id))
                    },
                    onNavigateGatewayTopUp = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_GATEWAY_TOPUP)
                    },
                )
            }
            composable(
                route = FinDRoutes.CUSTOMER_SAVING_DETAIL,
                arguments =
                    listOf(navArgument(FinDRoutes.ARG_ACCOUNT_ID) { type = NavType.StringType }),
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getString(FinDRoutes.ARG_ACCOUNT_ID).orEmpty()
                SavingDetailScreen(
                    accountId = accountId,
                    onNavigateDepositWithdraw = { id, isDeposit ->
                        internalNavController.navigate(FinDRoutes.customerDepositWithdraw(id, isDeposit))
                    },
                    onNavigateHistory = { id ->
                        internalNavController.navigate(FinDRoutes.customerTxHistory(id))
                    },
                )
            }
            composable(
                route = FinDRoutes.CUSTOMER_MORTGAGE_DETAIL,
                arguments =
                    listOf(navArgument(FinDRoutes.ARG_ACCOUNT_ID) { type = NavType.StringType }),
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getString(FinDRoutes.ARG_ACCOUNT_ID).orEmpty()
                MortgageDetailScreen(
                    accountId = accountId,
                    onNavigateHistory = { id ->
                        internalNavController.navigate(FinDRoutes.customerTxHistory(id))
                    },
                )
            }
            composable(
                route = FinDRoutes.CUSTOMER_TX_HISTORY_WITH_ACCOUNT,
                arguments =
                    listOf(
                        navArgument(FinDRoutes.ARG_ACCOUNT_ID) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
            ) { backStackEntry ->
                TransactionHistoryScreen(
                    accountId = backStackEntry.arguments?.getString(FinDRoutes.ARG_ACCOUNT_ID),
                )
            }
            composable(FinDRoutes.CUSTOMER_TX_HISTORY) {
                TransactionHistoryScreen(accountId = null)
            }
            composable(
                route = FinDRoutes.CUSTOMER_DEPOSIT_WITHDRAW,
                arguments =
                    listOf(
                        navArgument(FinDRoutes.ARG_ACCOUNT_ID) { type = NavType.StringType },
                        navArgument(FinDRoutes.ARG_IS_DEPOSIT) { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getString(FinDRoutes.ARG_ACCOUNT_ID).orEmpty()
                val isDeposit = backStackEntry.arguments?.getString(FinDRoutes.ARG_IS_DEPOSIT) == "true"
                DepositWithdrawScreen(
                    accountId = accountId,
                    isDeposit = isDeposit,
                    onBack = { internalNavController.popBackStack() },
                )
            }
            composable(FinDRoutes.CUSTOMER_TRANSFER) {
                // ViewModel scope vào entry của tab Transfer → Confirm/Receipt dùng chung state
                val transferEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_TRANSFER)
                    }
                val transferViewModel: TransferViewModel = hiltViewModel(transferEntry)
                TransferScreen(
                    onNavigateToConfirm = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_TRANSFER_CONFIRM)
                    },
                    viewModel = transferViewModel,
                )
            }
            composable(FinDRoutes.CUSTOMER_TRANSFER_CONFIRM) {
                val transferEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_TRANSFER)
                    }
                val transferViewModel: TransferViewModel = hiltViewModel(transferEntry)
                TransferConfirmScreen(
                    onNavigateToReceipt = {
                        // Xóa Confirm (+OTP sheet) khỏi backstack — Back từ Receipt không quay lại OTP
                        internalNavController.navigate(FinDRoutes.CUSTOMER_TRANSFER_RECEIPT) {
                            popUpTo(FinDRoutes.CUSTOMER_TRANSFER_CONFIRM) { inclusive = true }
                        }
                    },
                    onBack = { internalNavController.popBackStack() },
                    viewModel = transferViewModel,
                )
            }
            composable(FinDRoutes.CUSTOMER_TRANSFER_RECEIPT) {
                val transferEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_TRANSFER)
                    }
                val transferViewModel: TransferViewModel = hiltViewModel(transferEntry)
                val receipt = transferViewModel.uiState.collectAsState().value.receipt
                if (receipt != null) {
                    TransferReceiptScreen(
                        receipt = receipt,
                        onDone = {
                            transferViewModel.clearReceipt()
                            internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                                popUpTo(FinDRoutes.CUSTOMER_TRANSFER) { inclusive = true }
                            }
                        },
                        onNewTransfer = {
                            transferViewModel.clearReceipt()
                            internalNavController.popBackStack()
                        },
                    )
                }
            }
            composable(FinDRoutes.CUSTOMER_MAP) {
                PlaceholderScreen(
                    title = "Bản đồ chi nhánh & ATM",
                    description = "Tìm đường đi bộ ngắn nhất đến chi nhánh gần nhất (Sprint 4)",
                )
            }
            composable(FinDRoutes.CUSTOMER_CHATBOT) {
                PlaceholderScreen(
                    title = "Fin.D AI Assistant",
                    description = "Tư vấn tài chính thông minh với Quick-Action Buttons (Sprint 4)",
                )
            }
            composable(FinDRoutes.CUSTOMER_EKYC_CAPTURE) {
                // Customer tự enroll — uid rỗng, ViewModel tự resolve user hiện tại
                EkycCameraScreen(
                    targetCustomerUid = "",
                    targetCustomerName = null,
                    mode = EkycMode.CUSTOMER_SELF_ENROLL,
                    onCompleted = { internalNavController.popBackStack() },
                    onBack = { internalNavController.popBackStack() },
                )
            }
            composable(FinDRoutes.CUSTOMER_GATEWAY_TOPUP) {
                GatewayTopUpScreen(
                    onPaymentFinished = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_PAYMENT_RESULT)
                    },
                )
            }
            composable(FinDRoutes.CUSTOMER_PAYMENT_RESULT) {
                // ViewModel scope vào entry GATEWAY_TOPUP → đọc paymentResult vừa lưu
                val topUpEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_GATEWAY_TOPUP)
                    }
                val topUpViewModel: GatewayTopUpViewModel = hiltViewModel(topUpEntry)
                val result = topUpViewModel.uiState.collectAsState().value.paymentResult
                if (result != null) {
                    PaymentResultScreen(
                        result = result,
                        onDoneToHome = {
                            topUpViewModel.clearPaymentResult()
                            internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                                popUpTo(FinDRoutes.CUSTOMER_GATEWAY_TOPUP) { inclusive = true }
                            }
                        },
                        onRetryPayment = {
                            topUpViewModel.clearPaymentResult()
                            internalNavController.popBackStack()
                        },
                    )
                }
            }
            composable(FinDRoutes.CUSTOMER_PROFILE) {
                CustomerProfileScreen(
                    onLogout = onLogout,
                    onNavigateEkyc = { internalNavController.navigate(FinDRoutes.CUSTOMER_EKYC_CAPTURE) },
                )
            }
        }
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    description: String,
    onLogout: (() -> Unit)? = null,
) {
    androidx.compose.foundation.layout.Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (onLogout != null) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(16.dp))
            com.haitech.find.core.designsystem.component.FinDButton(
                text = "Đăng xuất",
                onClick = onLogout,
            )
        }
    }
}
