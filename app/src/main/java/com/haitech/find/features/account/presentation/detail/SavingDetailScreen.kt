package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.presentation.AccountDetailViewModel
import com.haitech.find.features.account.presentation.component.SavingProfitProjectionCard
import java.util.Locale

/**
 * Chi tiết tài khoản SAVING: số dư, lãi suất %/năm, lợi nhuận tháng, biểu đồ dự phóng 12 tháng.
 */
@Composable
fun SavingDetailScreen(
    accountId: String,
    onNavigateDepositWithdraw: (String, Boolean) -> Unit,
    onNavigateHistory: (String) -> Unit,
    viewModel: AccountDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(accountId) { viewModel.loadAccount(accountId) }
    val uiState by viewModel.uiState.collectAsState()

    FinDStateHandler(
        state = uiState,
        onRetry = { viewModel.loadAccount(accountId) },
        loadingContent = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().height(150.dp))
                ShimmerBox(Modifier.fillMaxWidth().height(90.dp))
                ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
            }
        },
        successContent = { account ->
            val rate = account.interestRatePercent ?: 0.0
            val monthlyProfit =
                (account.balance.amountVnd * (rate / 100.0) / 12.0).toLong().coerceAtLeast(0L)

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FinDBalanceCard(
                    accountTypeLabel = "Tài khoản tiết kiệm (Saving)",
                    accountNumber = account.accountNumber,
                    balance = account.balance.amountVnd,
                    initialVisible = true,
                )

                // Thẻ thông số lãi suất & lợi nhuận tháng (tabular-nums)
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Lãi suất hiện hành", style = MaterialTheme.typography.labelSmall)
                            Text(String.format(Locale.US, "%.2f%%/năm", rate), style = FinDNumericStyles.HeadingNumber)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Lợi nhuận mỗi tháng", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "+${Money(monthlyProfit).formatVnd()}",
                                style = FinDNumericStyles.HeadingNumber,
                                color = FinDEmeraldAccent,
                            )
                        }
                    }
                }

                SavingProfitProjectionCard(
                    principalVnd = account.balance.amountVnd,
                    annualRatePercent = rate,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onNavigateHistory(account.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Lịch sử") }

                    Button(
                        onClick = { onNavigateDepositWithdraw(account.id, true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Nạp tiền") }
                }
            }
        },
    )
}
