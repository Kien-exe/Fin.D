package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerAccountCard
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.presentation.AccountDetailViewModel
import com.haitech.find.features.account.presentation.component.SavingProfitProjectionCard
import java.util.Locale

/**
 * Chi tiết tài khoản SAVING: số dư, lãi suất %/năm, **tiền lãi dự kiến/tháng** (chi tiết nghiệp vụ
 * mới trong `change ui.html`) và biểu đồ dự phóng 12 tháng.
 *
 * UI Neo-Brutalism — signature + luồng dữ liệu (ViewModel) được giữ nguyên.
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
    val finD = LocalFinDColors.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.loadAccount(accountId) },
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerAccountCard()
                    ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
                }
            },
            successContent = { account ->
                val rate = account.interestRatePercent ?: 0.0
                val monthlyProfit =
                    (account.balance.amountVnd * (rate / 100.0) / 12.0).toLong().coerceAtLeast(0L)
                val yearlyProfit =
                    (account.balance.amountVnd * (rate / 100.0)).toLong().coerceAtLeast(0L)

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        FinDBalanceCard(
                            accountNumber = account.accountNumber,
                            accountTypeLabel = "Tài khoản tiết kiệm",
                            balance = account.balance.amountVnd,
                            initialVisible = true,
                        )
                    }

                    item {
                        SavingsRateCard(
                            rate = rate,
                            monthlyProfitVnd = monthlyProfit,
                            yearlyProfitVnd = yearlyProfit,
                        )
                    }

                    item {
                        SavingProfitProjectionCard(
                            principalVnd = account.balance.amountVnd,
                            annualRatePercent = rate,
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FinDButton(
                                text = "Lịch sử",
                                onClick = { onNavigateHistory(account.id) },
                                modifier = Modifier.weight(1f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.surface,
                                        contentColor = finD.text,
                                    ),
                            )
                            FinDButton(
                                text = "Nạp tiền",
                                onClick = { onNavigateDepositWithdraw(account.id, true) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SavingsRateCard(
    rate: Double,
    monthlyProfitVnd: Long,
    yearlyProfitVnd: Long,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = FinDIcons.PiggyBank,
                        contentDescription = null,
                        tint = finD.text,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    NeoBadge(text = "Tiết kiệm", backgroundColor = finD.accentMint, contentColor = finD.text)
                }
                Text(
                    text = String.format(Locale.US, "%.2f%%/năm", rate),
                    style = FinDNumericStyles.HeadingNumber,
                    color = finD.text,
                )
            }

            RowDivider()

            StatRow(
                label = "Tiền lãi dự kiến / tháng",
                value = "+${Money(monthlyProfitVnd).formatVnd()}",
                valueColor = finD.successText,
            )
            StatRow(
                label = "Tiền lãi dự kiến / năm",
                value = "+${Money(yearlyProfitVnd).formatVnd()}",
                valueColor = finD.text,
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = finD.textMuted,
        )
        Text(
            text = value,
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
private fun NeoBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(backgroundColor)
                .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
    }
}

@Composable
private fun RowDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}
