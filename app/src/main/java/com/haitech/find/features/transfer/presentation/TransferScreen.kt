package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDOfflineBanner
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.transfer.domain.contract.RecentRecipient

private val TRANSFER_QUICK_AMOUNTS =
    listOf(
        100_000L to R.string.transfer_quick_100k,
        500_000L to R.string.transfer_quick_500k,
        1_000_000L to R.string.transfer_quick_1tr,
        5_000_000L to R.string.transfer_quick_5tr,
    )

/**
 * Màn Chuyển tiền: chọn nguồn, tab Nội bộ/Liên NH, danh bạ gần đây,
 * tra cứu tên chủ TK (debounce 400ms + Shimmer), nhập tiền & nội dung.
 *
 * UI Neo-Brutalism bám SCREEN 4 trong `change ui.html`. Giữ nguyên luồng nghiệp vụ + signature.
 */
@Composable
fun TransferScreen(
    onNavigateToConfirm: () -> Unit,
    viewModel: TransferViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.init() }
    val uiState by viewModel.uiState.collectAsState()
    val finD = LocalFinDColors.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinDOfflineBanner(
                isOffline = uiState.isOffline,
                onRetry = viewModel::retryLoadInitialData,
            )

            FinDStateHandler(
                state = uiState.accountsState,
                onRetry = viewModel::retryLoadInitialData,
                loadingContent = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShimmerBox(Modifier.fillMaxWidth().heightIn(min = 92.dp))
                        ShimmerBox(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                        ShimmerBox(Modifier.fillMaxWidth().heightIn(min = 56.dp))
                        ShimmerBox(Modifier.fillMaxWidth().heightIn(min = 56.dp))
                    }
                },
                successContent = { accounts ->
                    val selectedSource = uiState.selectedSourceAccount ?: accounts.first()

                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.transfer_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = finD.text,
                        )

                        // 1. Tài khoản nguồn
                        SourceAccountCard(account = selectedSource)

                        if (accounts.size > 1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                items(accounts, key = { it.id }) { account ->
                                    NeoSelectChip(
                                        label = "${account.type.name} • ••••${account.accountNumber.takeLast(4)}",
                                        selected = selectedSource.id == account.id,
                                        onClick = { viewModel.onSelectSourceAccount(account) },
                                    )
                                }
                            }
                        }

                        // 2. Loại chuyển tiền
                        TransferModeToggle(
                            isInternal = uiState.isInternalTransfer,
                            onSelect = viewModel::onSelectTransferMode,
                        )

                        // 2b. Chọn ngân hàng nhận (chỉ khi liên ngân hàng)
                        if (!uiState.isInternalTransfer && uiState.supportedBanks.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(uiState.supportedBanks, key = { it.code }) { bank ->
                                    NeoSelectChip(
                                        label = bank.shortName,
                                        selected = uiState.selectedBankCode == bank.code,
                                        onClick = { viewModel.onSelectBank(bank) },
                                    )
                                }
                            }
                        }

                        // 3. Danh bạ gần đây
                        if (uiState.recentRecipients.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.transfer_recent_recipients),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = finD.textMuted,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(uiState.recentRecipients, key = { it.id }) { recipient ->
                                    RecentRecipientChip(
                                        recipient = recipient,
                                        onClick = { viewModel.onSelectRecentRecipient(recipient) },
                                    )
                                }
                            }
                        }

                        // 4. Số tài khoản nhận + tra cứu tên chủ TK
                        FinDTextField(
                            value = uiState.recipientAccountNumber,
                            onValueChange = viewModel::onRecipientAccountChange,
                            label =
                                if (uiState.isInternalTransfer) {
                                    stringResource(R.string.transfer_recipient_internal)
                                } else {
                                    stringResource(R.string.transfer_recipient_external)
                                },
                            errorMessage = uiState.recipientError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )

                        when {
                            uiState.isLookingUpRecipient -> ShimmerBox(Modifier.fillMaxWidth().heightIn(min = 56.dp))
                            uiState.resolvedRecipientName != null ->
                                ResolvedRecipientCard(
                                    name = uiState.resolvedRecipientName.orEmpty(),
                                    bankLabel =
                                        if (uiState.isInternalTransfer) {
                                            stringResource(R.string.transfer_bank_internal)
                                        } else {
                                            stringResource(
                                                R.string.transfer_bank_interbank,
                                                uiState.recipientBankShortName,
                                            )
                                        },
                                )
                        }

                        // 5. Số tiền & nội dung
                        FinDTextField(
                            value = uiState.amountInput,
                            onValueChange = viewModel::onAmountChange,
                            label = stringResource(R.string.transfer_amount_label),
                            errorMessage = uiState.amountError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(TRANSFER_QUICK_AMOUNTS) { (amount, labelRes) ->
                                QuickAmountChip(
                                    label = stringResource(labelRes),
                                    onClick = { viewModel.onAmountChange(amount.toString()) },
                                )
                            }
                        }
                        FinDTextField(
                            value = uiState.note,
                            onValueChange = viewModel::onNoteChange,
                            label = stringResource(R.string.transfer_note_label),
                        )

                        FinDButton(
                            text = stringResource(R.string.transfer_continue),
                            enabled =
                                !uiState.isOffline &&
                                    uiState.resolvedRecipientName != null &&
                                    !uiState.isLookingUpRecipient &&
                                    !uiState.isSubmitting,
                            onClick = {
                                if (viewModel.validateBeforeConfirm()) {
                                    onNavigateToConfirm()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SourceAccountCard(account: BankAccount) {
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NeoBadge(
                    text = stringResource(R.string.transfer_source, account.type.name),
                    backgroundColor = finD.accentBlue,
                    contentColor = finD.text,
                )
                Text(
                    text = account.accountNumber,
                    style = FinDNumericStyles.BodyNumber,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.transfer_available),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.textMuted,
                )
                Text(
                    text = account.balance.formatVnd(),
                    style = FinDNumericStyles.BodyNumber,
                    fontWeight = FontWeight.ExtraBold,
                    color = finD.text,
                )
            }
        }
    }
}

@Composable
private fun ResolvedRecipientCard(
    name: String,
    bankLabel: String,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.accentMint,
                    borderColor = finD.border,
                    shadowColor = Color.Transparent,
                    cornerRadius = FinDRadii.CardSmall,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = 0.dp,
                )
                .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name.uppercase(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                Text(
                    text = bankLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.textMuted,
                )
            }
            Icon(
                imageVector = FinDIcons.Check,
                contentDescription = null,
                tint = finD.successText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Segmented control Nội bộ ↔ Liên ngân hàng (mỗi phân đoạn đạt touch target >= 48.dp). */
@Composable
private fun TransferModeToggle(
    isInternal: Boolean,
    onSelect: (Boolean) -> Unit,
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
        TransferModeSegment(
            label = stringResource(R.string.transfer_mode_internal),
            isSelected = isInternal,
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f),
        )
        TransferModeSegment(
            label = stringResource(R.string.transfer_mode_interbank),
            isSelected = !isInternal,
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TransferModeSegment(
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

@Composable
private fun NeoSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Button)
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, shape)
                .clickable { onClick() }
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}

@Composable
private fun QuickAmountChip(
    label: String,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable { onClick() }
                .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.ExtraBold,
            color = finD.text,
        )
    }
}

@Composable
private fun RecentRecipientChip(
    recipient: RecentRecipient,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .width(172.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.CardSmall,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .clickable(onClick = onClick)
                .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = recipient.accountName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = finD.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = recipient.bankShortName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = finD.textMuted,
            )
            Text(
                text = recipient.accountNumber,
                style = FinDNumericStyles.MetaNumber,
                color = finD.text,
                maxLines = 1,
            )
        }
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
