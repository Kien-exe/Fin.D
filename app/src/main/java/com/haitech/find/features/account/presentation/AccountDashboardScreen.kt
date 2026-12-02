package com.haitech.find.features.account.presentation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerAccountCard
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.account.domain.contract.MortgageCycle
import java.text.NumberFormat
import java.util.Locale

/** Pastel Indigo #E0E7FF — icon-box eKYC (chưa có token tương ứng trong bộ màu). */
private val IndigoPastel = Color(0xFFE0E7FF)

/**
 * AccountDashboardScreen — Trang chủ Customer (SCREEN 2 của `change ui.html`).
 *
 * Neo-Brutalism: nền dot-field, hero "Tổng tài sản" (Navy + bóng Cobalt), lưới 4 quick action,
 * danh sách tài khoản có badge pastel + chi tiết nghiệp vụ (lãi dự kiến/tháng của Saving,
 * toggle chu kỳ trả góp của Mortgage). Giữ nguyên signature + [FinDStateHandler] (Loading/Empty/Error).
 */
@Composable
fun AccountDashboardScreen(
    modifier: Modifier = Modifier,
    onAccountClick: (BankAccount) -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    onNavigateTransfer: () -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onNavigateTopUp: () -> Unit = {},
    onNavigateEkyc: () -> Unit = {},
    viewModel: AccountDashboardViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        DashboardHeader(userName = "Nguyễn Văn Hải", onProfileClick = onNavigateProfile)

        // 4-State DoD Content (Loading / Empty / Error + Happy Path) — Offline không có trong ViewModel.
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
                    item { TotalAssetsHeroCard(accounts, onTransferClick = onNavigateTransfer) }

                    item {
                        QuickActionGrid(
                            onTransfer = onNavigateTransfer,
                            onHistory = onNavigateHistory,
                            onTopUp = onNavigateTopUp,
                            onEkyc = onNavigateEkyc,
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.dashboard_account_list),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = finD.text,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.dashboard_account_count,
                                        accounts.size.toString().padStart(2, '0'),
                                    ),
                                style = FinDNumericStyles.MetaNumber,
                                color = finD.textMuted,
                            )
                        }
                    }

                    items(accounts, key = { it.id }) { account ->
                        AccountCard(
                            account = account,
                            onClick = { onAccountClick(account) },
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
    onProfileClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.dashboard_greeting_morning),
                style = MaterialTheme.typography.labelMedium,
                color = finD.textMuted,
            )
            Text(
                text = stringResource(R.string.dashboard_greeting_hello, userName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
        }

        // Chip "Hồ sơ" — mở tab Hồ sơ qua callback điều hướng từ Scaffold
        Row(
            modifier =
                Modifier
                    .neoBrutalistSurface(
                        backgroundColor = finD.surface,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.CardSmall,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    )
                    .clickable(onClick = onProfileClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(finD.accentBlue)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "MA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
            }
            Text(
                text = stringResource(R.string.tab_profile),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = finD.text,
            )
        }
    }
}

@Composable
private fun TotalAssetsHeroCard(
    accounts: List<BankAccount>,
    onTransferClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    val clipboard = LocalClipboardManager.current
    val totalVnd = accounts.sumOf { it.balance.amountVnd }
    val primaryAccount = accounts.firstOrNull { it.type == AccountType.CHECKING } ?: accounts.firstOrNull()
    var isVisible by remember { mutableStateOf(true) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.heroBg,
                    borderColor = finD.heroBorder,
                    shadowColor = finD.heroShadow,
                    cornerRadius = FinDRadii.HeroCard,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(FinDRadii.Badge))
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(FinDRadii.Badge))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = stringResource(R.string.dashboard_total_assets),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White.copy(alpha = 0.9f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isVisible) "${formatter.format(totalVnd)} ₫" else "••••••••••• ₫",
                style = FinDNumericStyles.HeroBalance,
                color = Color.White,
            )
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(Color.White.copy(alpha = 0.1f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(FinDRadii.IconBox))
                        .clickable { isVisible = !isVisible },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isVisible) FinDIcons.Eye else FinDIcons.EyeOff,
                    contentDescription =
                        if (isVisible) {
                            stringResource(R.string.dashboard_hide_balance)
                        } else {
                            stringResource(R.string.dashboard_show_balance)
                        },
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.15f)),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dashboard_primary_checking),
                    style = MaterialTheme.typography.labelSmall,
                    color = finD.heroMuted,
                )
                Text(
                    text = primaryAccount?.accountNumber ?: "—",
                    style = FinDNumericStyles.MetaNumber,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeroActionButton(
                    label = stringResource(R.string.common_copy),
                    icon = FinDIcons.CreditCard,
                    textColor = Color.White,
                    backgroundColor = Color.White.copy(alpha = 0.1f),
                    borderColor = Color.White.copy(alpha = 0.25f),
                    onClick = {
                        primaryAccount?.let { clipboard.setText(AnnotatedString(it.accountNumber)) }
                    },
                )
                HeroActionButton(
                    label = stringResource(R.string.dashboard_transfer_action),
                    icon = FinDIcons.ArrowRight,
                    textColor = Color.White,
                    backgroundColor = finD.primary,
                    borderColor = Color.White.copy(alpha = 0.3f),
                    onClick = onTransferClick,
                )
            }
        }
    }
}

@Composable
private fun HeroActionButton(
    label: String,
    icon: ImageVector,
    textColor: Color,
    backgroundColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .background(backgroundColor)
                .border(1.dp, borderColor, RoundedCornerShape(FinDRadii.CardSmall))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
        )
    }
}

@Composable
private fun QuickActionGrid(
    onTransfer: () -> Unit,
    onHistory: () -> Unit,
    onTopUp: () -> Unit,
    onEkyc: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickActionButton(
            icon = FinDIcons.SwapVertical,
            label = stringResource(R.string.dashboard_quick_transfer),
            boxColor = finD.accentBlue,
            onClick = onTransfer,
            modifier = Modifier.weight(1f),
        )
        QuickActionButton(
            icon = FinDIcons.Clock,
            label = stringResource(R.string.dashboard_quick_history),
            boxColor = finD.accentSoft,
            onClick = onHistory,
            modifier = Modifier.weight(1f),
        )
        QuickActionButton(
            icon = FinDIcons.CreditCard,
            label = stringResource(R.string.dashboard_quick_topup),
            boxColor = finD.accentMint,
            onClick = onTopUp,
            modifier = Modifier.weight(1f),
        )
        QuickActionButton(
            icon = FinDIcons.ShieldCheck,
            label = "eKYC",
            boxColor = IndigoPastel,
            onClick = onEkyc,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    boxColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) FinDBrutal.PressOffset else 0.dp,
        animationSpec = tween(durationMillis = 140),
        label = "quick_action_press",
    )

    Column(
        modifier =
            modifier
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.CardSmall,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    pressOffset = pressOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                .heightIn(min = 48.dp)
                .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(FinDRadii.IconBox))
                    .background(boxColor)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.IconBox)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = finD.text,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = finD.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun AccountCard(
    account: BankAccount,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }

    Column(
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
                .clip(RoundedCornerShape(FinDRadii.Card))
                .clickable(onClick = onClick)
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (account.type) {
            AccountType.CHECKING ->
                CheckingAccountBody(
                    account = account,
                    formatter = formatter,
                    onDepositWithdrawClick = onClick,
                )
            AccountType.SAVING -> SavingAccountBody(account = account, formatter = formatter)
            AccountType.MORTGAGE -> MortgageAccountBody(account = account, formatter = formatter)
        }
    }
}

@Composable
private fun AccountCardHeader(
    icon: ImageVector,
    iconBoxColor: Color,
    badgeText: String,
    badgeColor: Color,
    trailing: @Composable () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(iconBoxColor)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.IconBox)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(14.dp),
                )
            }
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(badgeColor)
                        .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
            }
        }
        trailing()
    }
}

@Composable
private fun AccountAmountBlock(
    label: String,
    amountVnd: Long,
    formatter: NumberFormat,
) {
    val finD = LocalFinDColors.current
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
        Text(
            text = "${formatter.format(amountVnd)} ₫",
            style = FinDNumericStyles.HeadingNumber,
            fontWeight = FontWeight.ExtraBold,
            color = finD.text,
        )
    }
}

@Composable
private fun CheckingAccountBody(
    account: BankAccount,
    formatter: NumberFormat,
    onDepositWithdrawClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    AccountCardHeader(
        icon = FinDIcons.CreditCard,
        iconBoxColor = finD.accentBlue,
        badgeText = "CHECKING",
        badgeColor = finD.accentBlue,
    ) {
        Text(
            text = account.accountNumber,
            style = FinDNumericStyles.MetaNumber,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        AccountAmountBlock(
            label = stringResource(R.string.dashboard_account_checking),
            amountVnd = account.balance.amountVnd,
            formatter = formatter,
        )
        Box(
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onDepositWithdrawClick)
                    .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.dashboard_deposit_withdraw),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = finD.primary,
                textDecoration = TextDecoration.Underline,
            )
        }
    }
}

@Composable
private fun SavingAccountBody(
    account: BankAccount,
    formatter: NumberFormat,
) {
    val finD = LocalFinDColors.current
    val rate = account.interestRatePercent ?: 5.8
    val monthlyInterestVnd = (account.balance.amountVnd * rate / 100.0 / 12.0).toLong()

    AccountCardHeader(
        icon = FinDIcons.PiggyBank,
        iconBoxColor = finD.accentMint,
        badgeText = "SAVING",
        badgeColor = finD.accentMint,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(FinDRadii.Badge))
                    .background(finD.surfaceAlt)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.dashboard_rate_per_year, rate),
                style = FinDNumericStyles.MetaNumber,
                fontWeight = FontWeight.ExtraBold,
                color = finD.text,
            )
        }
    }

    AccountAmountBlock(
        label = stringResource(R.string.dashboard_account_saving),
        amountVnd = account.balance.amountVnd,
        formatter = formatter,
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .background(finD.surfaceAlt)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.CardSmall))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.dashboard_estimated_interest),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.text,
        )
        Text(
            text = "+${formatter.format(monthlyInterestVnd)} ₫",
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.ExtraBold,
            color = finD.successText,
        )
    }
}

@Composable
private fun MortgageAccountBody(
    account: BankAccount,
    formatter: NumberFormat,
) {
    val finD = LocalFinDColors.current
    val rate = account.interestRatePercent
    val paymentVnd = account.mortgagePaymentAmount?.amountVnd ?: 0L
    // Chu kỳ hiển thị theo dữ liệu model; toggle là UI-only (không ghi ngược vào ViewModel).
    var cycle by remember(account.id) { mutableStateOf(account.mortgageCycle ?: MortgageCycle.MONTHLY) }

    AccountCardHeader(
        icon = FinDIcons.Home,
        iconBoxColor = finD.accentCoral,
        badgeText = "MORTGAGE",
        badgeColor = finD.accentCoral,
    ) {
        Text(
            text = if (rate != null) stringResource(R.string.dashboard_rate_per_year, rate) else "—",
            style = FinDNumericStyles.MetaNumber,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
    }

    AccountAmountBlock(
        label = stringResource(R.string.dashboard_account_loan),
        amountVnd = account.balance.amountVnd,
        formatter = formatter,
    )

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .background(finD.surfaceAlt)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.CardSmall))
                .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CycleSegment(
                label = stringResource(R.string.dashboard_cycle_monthly),
                selected = cycle == MortgageCycle.MONTHLY,
                modifier = Modifier.weight(1f),
                onClick = { cycle = MortgageCycle.MONTHLY },
            )
            CycleSegment(
                label = stringResource(R.string.dashboard_cycle_biweekly),
                selected = cycle == MortgageCycle.BI_WEEKLY,
                modifier = Modifier.weight(1f),
                onClick = { cycle = MortgageCycle.BI_WEEKLY },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dashboard_next_payment),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = finD.textMuted,
            )
            Text(
                text =
                    if (cycle == MortgageCycle.MONTHLY) {
                        stringResource(
                            R.string.dashboard_payment_per_month,
                            "${formatter.format(paymentVnd)} ₫",
                        )
                    } else {
                        stringResource(
                            R.string.dashboard_payment_biweekly,
                            "${formatter.format(paymentVnd / 2)} ₫",
                        )
                    },
                style = FinDNumericStyles.BodyNumber,
                fontWeight = FontWeight.ExtraBold,
                color = finD.error,
            )
        }
    }
}

@Composable
private fun CycleSegment(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Input))
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Input))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}
