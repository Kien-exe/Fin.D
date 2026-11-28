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
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import com.haitech.find.features.account.domain.contract.MortgageCycle
import com.haitech.find.features.account.presentation.AccountDetailViewModel
import java.util.Locale

/**
 * Chi tiết tài khoản MORTGAGE: dư nợ, khoản trả theo chu kỳ 14/30 ngày, tiến độ trả nợ.
 */
@Composable
fun MortgageDetailScreen(
    accountId: String,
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
                ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
            }
        },
        successContent = { account ->
            val cycle = account.mortgageCycle ?: MortgageCycle.MONTHLY
            val payment = account.mortgagePaymentAmount?.amountVnd ?: 0L
            // Ước tính tiến độ: giả định dư nợ ban đầu = balance hiện tại + 12 kỳ trả
            val estimatedPrincipal = account.balance.amountVnd + payment * ESTIMATED_PERIODS
            val progress =
                if (estimatedPrincipal > 0L) {
                    (account.balance.amountVnd.toFloat() / estimatedPrincipal.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FinDBalanceCard(
                    accountTypeLabel = "Khoản vay trả góp (Mortgage)",
                    accountNumber = account.accountNumber,
                    balance = account.balance.amountVnd,
                    initialVisible = true,
                    subtitle = "Dư nợ còn lại",
                )

                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text("Kỳ hạn trả", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = if (cycle == MortgageCycle.BI_WEEKLY) "Mỗi 14 ngày" else "Mỗi 30 ngày",
                                    style = FinDNumericStyles.HeadingNumber,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Số tiền mỗi kỳ", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = Money(payment).formatVnd(),
                                    style = FinDNumericStyles.HeadingNumber,
                                    color = FinDEmeraldAccent,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Tiến độ trả nợ", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = String.format(Locale.US, "%.0f%%", progress * 100f),
                                    style = FinDNumericStyles.MetaNumber,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = FinDEmeraldAccent,
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onNavigateHistory(account.id) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Xem lịch sử giao dịch") }
            }
        },
    )
}

private const val ESTIMATED_PERIODS = 24L
