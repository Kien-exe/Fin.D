package com.haitech.find.core.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDBottomNavBar
import com.haitech.find.core.designsystem.component.FinDNavItem
import com.haitech.find.core.designsystem.component.FinDQuickSettingsActions
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.InterFontFamily
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.account.presentation.officer.OfficerInterestRateScreen
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.presentation.EkycCameraScreen
import com.haitech.find.features.ekyc.presentation.OfficerEkycQueueScreen
import com.haitech.find.features.officer.presentation.OfficerCustomerFormScreen
import com.haitech.find.features.officer.presentation.OfficerHomeScreen

sealed class OfficerTab(
    val route: String,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
) {
    data object Customers : OfficerTab(FinDRoutes.OFFICER_HOME, R.string.officer_tab_customers, Icons.Default.People)

    data object EkycQueue :
        OfficerTab(FinDRoutes.OFFICER_EKYC_QUEUE, R.string.officer_tab_ekyc, Icons.Default.VerifiedUser)

    data object InterestRates :
        OfficerTab(FinDRoutes.OFFICER_INTEREST_RATES, R.string.officer_tab_rates, Icons.Default.Percent)
}

/**
 * OfficerScaffold — TopAppBar + Bottom Navigation + Nested NavHost riêng cho role Bank Officer.
 *
 * Sở hữu [rememberNavController] nội bộ: giữ backstack cho các màn con (Tạo/Sửa khách hàng),
 * đảm bảo RBAC tầng Navigation tách biệt hoàn toàn với luồng Customer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficerScaffold(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val internalNavController = rememberNavController()
    val tabs =
        listOf(
            OfficerTab.Customers,
            OfficerTab.EkycQueue,
            OfficerTab.InterestRates,
        )
    val currentRoute = internalNavController.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    val finD = LocalFinDColors.current
                    // Chip logo Fin.D — đồng bộ với màn Login (Sapphire + bóng cứng)
                    Row(
                        modifier =
                            Modifier
                                .neoBrutalistSurface(
                                    backgroundColor = finD.assetCardBg,
                                    borderColor = finD.border,
                                    shadowColor = finD.assetCardShadow,
                                    cornerRadius = FinDRadii.CardSmall,
                                    borderWidth = FinDBrutal.BorderWidth,
                                    shadowOffset = FinDBrutal.ShadowOffset,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Fin.D",
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                        )
                    }
                },
                actions = {
                    FinDQuickSettingsActions(tint = MaterialTheme.colorScheme.onPrimary)
                    IconButton(onClick = onLogout) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.common_logout),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = NavyDark,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        },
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
                        popUpTo(FinDRoutes.OFFICER_HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = internalNavController,
            startDestination = FinDRoutes.OFFICER_HOME,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            composable(FinDRoutes.OFFICER_HOME) {
                OfficerHomeScreen(
                    onCreateCustomer = { internalNavController.navigate(FinDRoutes.OFFICER_CREATE_CUSTOMER) },
                    onEditCustomer = { customerId ->
                        internalNavController.navigate(FinDRoutes.officerEditCustomer(customerId))
                    },
                )
            }
            composable(FinDRoutes.OFFICER_EKYC_QUEUE) {
                OfficerEkycQueueScreen(
                    onAssistFaceScan = { customerUid, fullName ->
                        internalNavController.navigate(FinDRoutes.officerEkycCapture(customerUid, fullName))
                    },
                )
            }
            composable(
                route = FinDRoutes.OFFICER_EKYC_CAPTURE_WITH_ARGS,
                arguments =
                    listOf(
                        navArgument(FinDRoutes.ARG_CUSTOMER_UID) { type = NavType.StringType },
                        navArgument(FinDRoutes.ARG_CUSTOMER_NAME) { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val customerUid = backStackEntry.arguments?.getString(FinDRoutes.ARG_CUSTOMER_UID).orEmpty()
                val customerName = backStackEntry.arguments?.getString(FinDRoutes.ARG_CUSTOMER_NAME)
                EkycCameraScreen(
                    targetCustomerUid = customerUid,
                    targetCustomerName = customerName,
                    mode = EkycMode.OFFICER_ASSISTED_ENROLL,
                    onCompleted = { internalNavController.popBackStack() },
                    onBack = { internalNavController.popBackStack() },
                )
            }
            composable(FinDRoutes.OFFICER_INTEREST_RATES) {
                OfficerInterestRateScreen()
            }
            composable(FinDRoutes.OFFICER_CREATE_CUSTOMER) {
                OfficerCustomerFormScreen(
                    customerId = null,
                    onBack = { internalNavController.popBackStack() },
                )
            }
            composable(
                route = FinDRoutes.OFFICER_EDIT_CUSTOMER,
                arguments =
                    listOf(
                        navArgument(FinDRoutes.ARG_CUSTOMER_ID) { type = NavType.StringType },
                    ),
            ) { backStackEntry ->
                val customerId = backStackEntry.arguments?.getString(FinDRoutes.ARG_CUSTOMER_ID)
                OfficerCustomerFormScreen(
                    customerId = customerId,
                    onBack = { internalNavController.popBackStack() },
                )
            }
        }
    }
}
