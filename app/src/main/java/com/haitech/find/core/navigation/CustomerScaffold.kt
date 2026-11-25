package com.haitech.find.core.navigation

import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.account.presentation.AccountDashboardScreen

sealed class CustomerTab(val route: String, val title: String, val icon: ImageVector) {
    data object Home : CustomerTab(FinDRoutes.CUSTOMER_HOME, "Tài khoản", Icons.Default.AccountBalance)
    data object Transfer : CustomerTab(FinDRoutes.CUSTOMER_TRANSFER, "Giao dịch", Icons.AutoMirrored.Filled.Send)
    data object Map : CustomerTab(FinDRoutes.CUSTOMER_MAP, "Bản đồ", Icons.Default.Map)
    data object Chatbot : CustomerTab(FinDRoutes.CUSTOMER_CHATBOT, "AI Chat", Icons.Default.SmartToy)
    data object Profile : CustomerTab(FinDRoutes.CUSTOMER_PROFILE, "Hồ sơ", Icons.Default.Person)
}

@Composable
fun CustomerScaffold(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf<CustomerTab>(CustomerTab.Home) }
    val tabs = listOf(
        CustomerTab.Home,
        CustomerTab.Transfer,
        CustomerTab.Map,
        CustomerTab.Chatbot,
        CustomerTab.Profile
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = NavyDark,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                tabs.forEach { tab ->
                    val isSelected = selectedTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NavyDark,
                            selectedTextColor = EmeraldPrimary,
                            indicatorColor = EmeraldPrimary,
                            unselectedIconColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                            unselectedTextColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                is CustomerTab.Home -> {
                    AccountDashboardScreen()
                }
                is CustomerTab.Transfer -> {
                    PlaceholderScreen(title = "Chuyển tiền & Tiện ích", description = "Tính năng thanh toán VNPay/Stripe, tiền điện, nước (Sprint 2 & 3)")
                }
                is CustomerTab.Map -> {
                    PlaceholderScreen(title = "Bản đồ chi nhánh & ATM", description = "Tìm đường đi bộ ngắn nhất đến chi nhánh gần nhất (Sprint 4)")
                }
                is CustomerTab.Chatbot -> {
                    PlaceholderScreen(title = "Fin.D AI Assistant", description = "Tư vấn tài chính thông minh với Quick-Action Buttons (Sprint 4)")
                }
                is CustomerTab.Profile -> {
                    PlaceholderScreen(title = "Hồ sơ cá nhân & Bảo mật", description = "eKYC, thiết lập 2FA/OTP (Dev B - Sprint 2)", onLogout = onLogout)
                }
            }
        }
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    description: String,
    onLogout: (() -> Unit)? = null
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (onLogout != null) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(16.dp))
            com.haitech.find.core.designsystem.component.FinDButton(
                text = "Đăng xuất",
                onClick = onLogout
            )
        }
    }
}
