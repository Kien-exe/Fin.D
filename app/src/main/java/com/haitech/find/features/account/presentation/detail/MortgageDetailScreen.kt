package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.haitech.find.features.account.domain.contract.MortgageCycle
import com.haitech.find.features.account.presentation.AccountDetailViewModel
import java.util.Locale

/**
 * Chi tiết tài khoản MORTGAGE: dư nợ, khoản trả theo chu kỳ 14/30 ngày, tiến độ trả nợ.
 *
 * UI Neo-Brutalism — bổ sung bộ chuyển tần suất trả nợ **"Hàng tháng / 2 tuần"** (chi tiết
 * nghiệp vụ mới trong `change ui.html`). Tần suất là trạng thái UI cục bộ (`remember`),
 * KHÔNG ghi ngược vào ViewModel; số tiền mỗi kỳ hiển thị theo tần suất đang chọn.
 *
 * Signature + luồng dữ liệu (ViewModel) được giữ nguyên.
 */
@Composable
fun MortgageDetailScreen(
    accountId: String,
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
                val nativeCycle = account.mortgageCycle ?: MortgageCycle.MONTHLY
                val nativePayment = account.mortgagePaymentAmount?.amountVnd ?: 0L

                // Tần suất xem là trạng thái UI cục bộ, khởi tạo theo chu kỳ gốc của tài khoản.
                var selectedCycle by remember(account.id) { mutableStateOf(nativeCycle) }

                // Quy đổi tương đương giữa 2 tuần (26 kỳ/năm) và hàng tháng (12 kỳ/năm).
                val monthlyEquivalent =
                    if (nativeCycle == MortgageCycle.MONTHLY) {
                        nativePayment
                    } else {
                        (nativePayment * WEEKS_PER_YEAR / MONTHS_PER_YEAR).toLong()
                    }
                val perPeriodPayment =
                    if (selectedCycle == MortgageCycle.MONTHLY) {
                        monthlyEquivalent
                    } else {
                        (monthlyEquivalent * MONTHS_PER_YEAR / WEEKS_PER_YEAR).toLong()
                    }

                // Ước tính tiến độ: dư nợ ban đầu ≈ balance hiện tại + 24 kỳ trả (giữ nguyên công thức cũ).
                val estimatedPrincipal = account.balance.amountVnd + nativePayment * ESTIMATED_PERIODS
                val progress =
                    if (estimatedPrincipal > 0L) {
                        (account.balance.amountVnd.toFloat() / estimatedPrincipal.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        FinDBalanceCard(
                            accountNumber = account.accountNumber,
                            accountTypeLabel = "Khoản vay trả góp",
                            balance = account.balance.amountVnd,
                            initialVisible = true,
                            subtitle = "Dư nợ còn lại",
                        )
                    }

                    item {
                        MortgageInfoCard(
                            selectedCycle = selectedCycle,
                            perPeriodPaymentVnd = perPeriodPayment,
                            progress = progress,
                            onSelectCycle = { selectedCycle = it },
                        )
                    }

                    item {
                        FinDButton(
                            text = "Xem lịch sử giao dịch",
                            onClick = { onNavigateHistory(account.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun MortgageInfoCard(
    selectedCycle: MortgageCycle,
    perPeriodPaymentVnd: Long,
    progress: Float,
    onSelectCycle: (MortgageCycle) -> Unit,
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
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = FinDIcons.Home,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                NeoBadge(text = "Trả góp", backgroundColor = finD.accentSoft, contentColor = finD.text)
            }

            MortgageCycleToggle(selected = selectedCycle, onSelect = onSelectCycle)

            RowDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Kỳ hạn trả",
                        style = MaterialTheme.typography.labelMedium,
                        color = finD.textMuted,
                    )
                    Text(
                        text = if (selectedCycle == MortgageCycle.BI_WEEKLY) "Mỗi 14 ngày" else "Mỗi 30 ngày",
                        style = FinDNumericStyles.HeadingNumber,
                        color = finD.text,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Số tiền mỗi kỳ",
                        style = MaterialTheme.typography.labelMedium,
                        color = finD.textMuted,
                    )
                    Text(
                        text = Money(perPeriodPaymentVnd).formatVnd(),
                        style = FinDNumericStyles.HeadingNumber,
                        color = finD.successText,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tiến độ trả nợ",
                        style = MaterialTheme.typography.labelMedium,
                        color = finD.textMuted,
                    )
                    Text(
                        text = String.format(Locale.US, "%.0f%%", progress * 100f),
                        style = FinDNumericStyles.BodyNumber,
                        fontWeight = FontWeight.Bold,
                        color = finD.text,
                    )
                }
                NeoProgressBar(progress = progress)
            }
        }
    }
}

/**
 * Bộ chuyển tần suất trả nợ "Hàng tháng / 2 tuần" — segmented control Neo-Brutalism.
 * Mỗi phân đoạn đạt touch target >= 48.dp.
 */
@Composable
private fun MortgageCycleToggle(
    selected: MortgageCycle,
    onSelect: (MortgageCycle) -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surfaceAlt,
                    borderColor = finD.border,
                    shadowColor = Color.Transparent,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = 0.dp,
                )
                .padding(4.dp),
    ) {
        CycleSegment(
            label = "Hàng tháng",
            isSelected = selected == MortgageCycle.MONTHLY,
            onClick = { onSelect(MortgageCycle.MONTHLY) },
            modifier = Modifier.weight(1f),
        )
        CycleSegment(
            label = "2 tuần",
            isSelected = selected == MortgageCycle.BI_WEEKLY,
            onClick = { onSelect(MortgageCycle.BI_WEEKLY) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CycleSegment(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(if (isSelected) finD.primary else Color.Transparent)
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) finD.onPrimary else finD.textMuted,
        )
    }
}

/** Thanh tiến độ nét dày Neo-Brutalism (thay cho LinearProgressIndicator của M3). */
@Composable
private fun NeoProgressBar(progress: Float) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Switch)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(shape)
                .background(finD.surfaceAlt)
                .border(FinDBrutal.BorderWidth, finD.border, shape),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(finD.success),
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

private const val ESTIMATED_PERIODS = 24L
private const val MONTHS_PER_YEAR = 12.0
private const val WEEKS_PER_YEAR = 26.0
