package com.haitech.find.features.account.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerAccountCard
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.domain.contract.AccountType.CHECKING
import com.haitech.find.features.account.domain.contract.AccountType.MORTGAGE
import com.haitech.find.features.account.domain.contract.AccountType.SAVING
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.account.presentation.component.BalanceAllocationChartCard

@Composable
fun AccountDashboardScreen(
    modifier: Modifier = Modifier,
    onAccountClick: (BankAccount) -> Unit = {},
    viewModel: AccountDashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        DashboardHeader(
            userName = "Nguyễn Văn Hải",
            onNotificationClick = { /* Sprint 3 */ },
        )

        // 4-State DoD Content
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.retry() },
            onEmptyAction = { viewModel.retry() },
            loadingContent = {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ShimmerAccountCard()
                    ShimmerAccountCard()
                    ShimmerAccountCard()
                }
            },
            successContent = { accounts ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        QuickActionGrid()
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Danh sách tài khoản",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "${accounts.size} tài khoản",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            )
                        }
                    }

                    item {
                        BalanceAllocationChartCard(
                            checkingVnd = accounts.filter { it.type == CHECKING }.sumOf { it.balance.amountVnd },
                            savingVnd = accounts.filter { it.type == SAVING }.sumOf { it.balance.amountVnd },
                            mortgageVnd = accounts.filter { it.type == MORTGAGE }.sumOf { it.balance.amountVnd },
                        )
                    }

                    items(accounts, key = { it.id }) { account ->
                        val (label, subtitle) =
                            when (account.type) {
                                AccountType.CHECKING -> Pair("Tài khoản thanh toán (Checking)", "Giao dịch hàng ngày • Miễn phí")
                                AccountType.SAVING ->
                                    Pair(
                                        "Tài khoản tiết kiệm (Saving)",
                                        "Lãi suất: ${account.interestRatePercent ?: 5.8}% / năm",
                                    )
                                AccountType.MORTGAGE ->
                                    Pair(
                                        "Tài khoản trả góp (Mortgage)",
                                        "Định kỳ ${account.mortgageCycle?.days ?: 30} ngày: " +
                                            "${(account.mortgagePaymentAmount?.amountVnd ?: 0L) / 1_000_000} tr VND",
                                    )
                            }

                        FinDBalanceCard(
                            accountNumber = account.accountNumber,
                            accountTypeLabel = label,
                            balance = account.balance.amountVnd,
                            subtitle = subtitle,
                            initialVisible = account.type == AccountType.CHECKING,
                            modifier = Modifier.clickable { onAccountClick(account) },
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun DashboardHeader(
    userName: String,
    onNotificationClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(NavyDark)
                .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Xin chào,",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
                Text(
                    text = userName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }

            IconButton(
                onClick = onNotificationClick,
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f)),
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Thông báo",
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun QuickActionGrid() {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            QuickActionButton(icon = Icons.AutoMirrored.Filled.Send, label = "Chuyển tiền") {}
            QuickActionButton(icon = Icons.Default.AddCard, label = "Nạp/Rút") {}
            QuickActionButton(icon = Icons.AutoMirrored.Filled.ReceiptLong, label = "Hóa đơn") {}
            QuickActionButton(icon = Icons.Default.QrCodeScanner, label = "Quét QR") {}
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EmeraldPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = EmeraldPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
