package com.haitech.find.core.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDBottomNavBar
import com.haitech.find.core.designsystem.component.FinDNavItem
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.presentation.AccountDashboardScreen
import com.haitech.find.features.account.presentation.detail.CheckingDetailScreen
import com.haitech.find.features.account.presentation.detail.MortgageDetailScreen
import com.haitech.find.features.account.presentation.detail.SavingDetailScreen
import com.haitech.find.features.aichat.presentation.AiChatScreen
import com.haitech.find.features.branchmap.presentation.BranchMapScreen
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
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import com.haitech.find.features.utilities.presentation.UtilitiesHomeScreen
import com.haitech.find.features.utilities.presentation.UtilityPaymentScreen
import com.haitech.find.features.utilities.presentation.UtilityPaymentViewModel
import com.haitech.find.features.utilities.presentation.UtilityReceiptScreen

sealed class CustomerTab(
    val route: String,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
) {
    data object Home : CustomerTab(FinDRoutes.CUSTOMER_HOME, R.string.tab_accounts, Icons.Default.AccountBalance)

    // Tab 2 gộp "Chuyển tiền & Tiện ích" — lưới tiện ích + lối tắt chuyển tiền.
    // CUSTOMER_TRANSFER vẫn là destination riêng (ẩn khỏi bottom bar).
    data object Utilities :
        CustomerTab(FinDRoutes.CUSTOMER_UTILITIES, R.string.tab_utilities, Icons.AutoMirrored.Filled.Send)

    data object Map : CustomerTab(FinDRoutes.CUSTOMER_MAP, R.string.tab_map, Icons.Default.Map)

    data object Chatbot : CustomerTab(FinDRoutes.CUSTOMER_CHATBOT, R.string.tab_chat, Icons.Default.SmartToy)

    data object Profile : CustomerTab(FinDRoutes.CUSTOMER_PROFILE, R.string.tab_profile, Icons.Default.Person)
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
            CustomerTab.Utilities,
            CustomerTab.Map,
            CustomerTab.Chatbot,
            CustomerTab.Profile,
        )
    val currentRoute = internalNavController.currentBackStackEntryAsState().value?.destination?.route
    val isTopLevelRoute = tabs.any { it.route == currentRoute }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (currentRoute != null && !isTopLevelRoute) {
                CustomerBackButton {
                    if (currentRoute == FinDRoutes.CUSTOMER_TRANSFER_RECEIPT) {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                            popUpTo(FinDRoutes.CUSTOMER_TRANSFER) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        internalNavController.popBackStack()
                    }
                }
            }
        },
        floatingActionButtonPosition = FabPosition.Start,
        bottomBar = {
            FinDBottomNavBar(
                items =
                    tabs.map { tab ->
                        FinDNavItem(
                            route = tab.route,
                            title = stringResource(tab.titleRes),
                            icon = tab.icon,
                        )
                    },
                selectedRoute = currentRoute.orEmpty(),
                onItemSelected = { item ->
                    internalNavController.navigate(item.route) {
                        popUpTo(FinDRoutes.CUSTOMER_HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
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
                    onNavigateTransfer = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_TRANSFER)
                    },
                    onNavigateHistory = {
                        internalNavController.navigate(FinDRoutes.customerTxHistory())
                    },
                    onNavigateTopUp = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_GATEWAY_TOPUP)
                    },
                    onNavigateEkyc = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_EKYC_CAPTURE)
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
            composable(FinDRoutes.CUSTOMER_UTILITIES) {
                UtilitiesHomeScreen(
                    onSelectCategory = { category ->
                        internalNavController.navigate(FinDRoutes.customerUtilityPayment(category.name))
                    },
                    onNavigateTransfer = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_TRANSFER)
                    },
                )
            }
            composable(
                route = FinDRoutes.CUSTOMER_UTILITY_PAYMENT,
                arguments =
                    listOf(navArgument(FinDRoutes.ARG_CATEGORY) { type = NavType.StringType }),
            ) { backStackEntry ->
                val categoryName = backStackEntry.arguments?.getString(FinDRoutes.ARG_CATEGORY).orEmpty()
                val category = runCatching { UtilityCategory.valueOf(categoryName) }.getOrNull()
                if (category != null) {
                    // Scope VM vào entry UTILITIES (tab, luôn sống) để receipt đọc được
                    // lastReceipt sau khi popUpTo PAYMENT inclusive.
                    val utilitiesEntry =
                        remember {
                            internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_UTILITIES)
                        }
                    val utilityViewModel: UtilityPaymentViewModel = hiltViewModel(utilitiesEntry)
                    UtilityPaymentScreen(
                        category = category,
                        onPaymentSuccess = {
                            // Xóa form thanh toán/OTP khỏi backstack trước khi sang biên lai
                            internalNavController.navigate(FinDRoutes.CUSTOMER_UTILITY_RECEIPT) {
                                popUpTo(FinDRoutes.CUSTOMER_UTILITY_PAYMENT) { inclusive = true }
                            }
                        },
                        viewModel = utilityViewModel,
                    )
                }
            }
            composable(FinDRoutes.CUSTOMER_UTILITY_RECEIPT) {
                val utilitiesEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_UTILITIES)
                    }
                val utilityViewModel: UtilityPaymentViewModel = hiltViewModel(utilitiesEntry)
                val receipt = utilityViewModel.uiState.collectAsState().value.lastReceipt
                if (receipt != null) {
                    UtilityReceiptScreen(
                        receipt = receipt,
                        onDoneToHome = {
                            utilityViewModel.clearSession()
                            // Xóa sạch backstack tiện ích/biên lai → về Home mới tinh
                            internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                                popUpTo(FinDRoutes.CUSTOMER_HOME) { inclusive = true }
                            }
                        },
                    )
                }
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
                    onRequireFaceVerify = {
                        internalNavController.navigate(FinDRoutes.CUSTOMER_FACE_VERIFY)
                    },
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
                    // System Back cũng không được quay lại form chuyển tiền cũ
                    androidx.activity.compose.BackHandler {
                        transferViewModel.clearReceipt()
                        internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                            popUpTo(FinDRoutes.CUSTOMER_TRANSFER) { inclusive = true }
                        }
                    }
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
                // Bản đồ chi nhánh Fin.D + đường đi bộ (Google Maps Compose)
                BranchMapScreen()
            }
            composable(FinDRoutes.CUSTOMER_CHATBOT) {
                // AI Chatbot — Deep Link Router điều hướng action buttons
                val chatRouter = remember { ChatDeepLinkRouter(internalNavController) }
                AiChatScreen(onActionClick = chatRouter::navigate)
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
            composable(FinDRoutes.CUSTOMER_FACE_VERIFY) {
                // GD >= 20tr: quét mặt → verifyHighValueFace → token vào FaceVerifyTokenStore.
                // Sau khi hoàn tất tự động tiếp tục initiateTransfer + OTP (không bắt bấm lại).
                val transferEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_TRANSFER)
                    }
                val transferViewModel: TransferViewModel = hiltViewModel(transferEntry)
                EkycCameraScreen(
                    targetCustomerUid = "",
                    targetCustomerName = null,
                    mode = EkycMode.HIGH_VALUE_VERIFY,
                    onCompleted = {
                        // Token đã store trước khi isCompleted → proceedToOtp consume và mở OTP sheet
                        transferViewModel.proceedToOtp()
                        internalNavController.popBackStack()
                    },
                    onBack = { internalNavController.popBackStack() },
                )
            }
            composable(FinDRoutes.CUSTOMER_GATEWAY_TOPUP) {
                // Scope VM vào entry HOME (startDestination, luôn sống) để paymentResult
                // còn đọc được sau khi popUpTo GATEWAY_TOPUP inclusive sang RESULT.
                val homeEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_HOME)
                    }
                val topUpViewModel: GatewayTopUpViewModel = hiltViewModel(homeEntry)
                GatewayTopUpScreen(
                    onPaymentFinished = {
                        // Xóa sạch màn nhập payment/OTP khỏi backstack (plan E2E)
                        internalNavController.navigate(FinDRoutes.CUSTOMER_PAYMENT_RESULT) {
                            popUpTo(FinDRoutes.CUSTOMER_GATEWAY_TOPUP) { inclusive = true }
                        }
                    },
                    viewModel = topUpViewModel,
                )
            }
            composable(FinDRoutes.CUSTOMER_PAYMENT_RESULT) {
                val homeEntry =
                    remember {
                        internalNavController.getBackStackEntry(FinDRoutes.CUSTOMER_HOME)
                    }
                val topUpViewModel: GatewayTopUpViewModel = hiltViewModel(homeEntry)
                val result = topUpViewModel.uiState.collectAsState().value.paymentResult
                if (result != null) {
                    PaymentResultScreen(
                        result = result,
                        onDoneToHome = {
                            topUpViewModel.clearPaymentResult()
                            internalNavController.navigate(FinDRoutes.CUSTOMER_HOME) {
                                popUpTo(FinDRoutes.CUSTOMER_HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onRetryPayment = {
                            topUpViewModel.clearPaymentResult()
                            // Quay lại form nạp mới tinh — không hồi sinh phiên cũ
                            internalNavController.navigate(FinDRoutes.CUSTOMER_GATEWAY_TOPUP) {
                                popUpTo(FinDRoutes.CUSTOMER_PAYMENT_RESULT) { inclusive = true }
                            }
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

/** Nút quay lại cố định gần thanh tab, dùng cùng bề mặt Neo-Brutalism của Fin.D. */
@Composable
private fun CustomerBackButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = FinDIcons.ArrowLeft,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(R.string.common_back),
            color = finD.text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}
