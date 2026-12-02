package com.haitech.find.features.officer.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDColors
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerSummary

private const val SHIMMER_ROWS = 6

/**
 * OfficerHomeScreen — Data Table danh sách khách hàng, bám SCREEN 7 trong `change ui.html`:
 * dải KPI thống kê, bảng nét dày có sticky header, badge trạng thái eKYC và bulk actions.
 *
 * Màn hình chỉ render nội dung (không lồng `Scaffold`) để nhúng an toàn vào `OfficerScaffold`.
 */
@Composable
fun OfficerHomeScreen(
    onCreateCustomer: () -> Unit,
    onEditCustomer: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfficerViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedCustomerIds.collectAsState()

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (selectedIds.isNotEmpty()) {
                BulkActionBar(
                    selectedCount = selectedIds.size,
                    onClear = viewModel::clearSelection,
                )
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadCustomers,
                onEmptyAction = onCreateCustomer,
                loadingContent = { CustomerTableShimmer() },
                successContent = { customers ->
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OfficerKpiRow(customers = customers)
                        OfficerTableSectionHeader(
                            title = stringResource(R.string.officer_customer_list_title),
                            trailing = "FinDDataTable",
                        )
                        CustomerTableCard(
                            customers = customers,
                            selectedIds = selectedIds,
                            onToggleSelect = viewModel::toggleSelect,
                            onToggleSelectAll = { viewModel.toggleSelectAll(customers) },
                            onEditCustomer = onEditCustomer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            )
        }

        CreateCustomerFab(
            onClick = onCreateCustomer,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun OfficerKpiRow(customers: List<CustomerSummary>) {
    val finD = LocalFinDColors.current
    val pendingCount = customers.count { it.ekycStatus == EkycStatus.PENDING }
    val verifiedCount = customers.count { it.ekycStatus == EkycStatus.VERIFIED }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OfficerKpiCard(
            label = stringResource(R.string.officer_tab_customers),
            value = customers.size.toString(),
            valueColor = finD.text,
            modifier = Modifier.weight(1f),
        )
        OfficerKpiCard(
            label = stringResource(R.string.officer_kpi_pending),
            value = pendingCount.toString(),
            valueColor = finD.error,
            modifier = Modifier.weight(1f),
        )
        OfficerKpiCard(
            label = stringResource(R.string.officer_kpi_verified),
            value = verifiedCount.toString(),
            valueColor = finD.successText,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OfficerKpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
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
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = FinDNumericStyles.HeadingNumber,
            color = valueColor,
        )
    }
}

@Composable
private fun OfficerTableSectionHeader(
    title: String,
    trailing: String,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomerTableCard(
    customers: List<CustomerSummary>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onEditCustomer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val allSelected = customers.isNotEmpty() && selectedIds.size == customers.size

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Card)),
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            stickyHeader {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(finD.tableHead)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeoCheckbox(
                        checked = allSelected,
                        onCheckedChange = onToggleSelectAll,
                        contentDescription = stringResource(R.string.officer_select_all_desc),
                    )
                    Text(
                        text = stringResource(R.string.officer_table_header_customer),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1.4f),
                    )
                    Text(
                        text = stringResource(R.string.officer_table_header_phone_ekyc),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
            }

            items(customers, key = { it.uid }) { customer ->
                CustomerTableRow(
                    customer = customer,
                    isSelected = customer.uid in selectedIds,
                    onToggleSelect = { onToggleSelect(customer.uid) },
                    onClickEdit = { onEditCustomer(customer.uid) },
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(finD.border.copy(alpha = 0.2f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerTableRow(
    customer: CustomerSummary,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClickEdit: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClickEdit)
                .padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoCheckbox(
            checked = isSelected,
            onCheckedChange = onToggleSelect,
            contentDescription = stringResource(R.string.officer_select_one_desc, customer.fullName),
        )

        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip(
                    containerColor = finD.heroBg,
                    contentColor = finD.onPrimary,
                ) {
                    Text(text = "${customer.fullName} — ${customer.email}")
                }
            },
            state = rememberTooltipState(),
            modifier = Modifier.weight(1.4f),
        ) {
            Column {
                Text(
                    text = customer.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = customer.email,
                    style = MaterialTheme.typography.labelSmall,
                    color = finD.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = customer.phone,
                style = FinDNumericStyles.MetaNumber,
                color = finD.text,
                maxLines = 1,
            )
            EkycStatusBadge(status = customer.ekycStatus)
        }
    }
}

@Composable
private fun EkycStatusBadge(status: EkycStatus) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(status.badgeColor(finD))
                .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = status.officerLabel().uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun BulkActionBar(
    selectedCount: Int,
    onClear: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(finD.heroBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.officer_bulk_selected, selectedCount.toString()),
            style = FinDNumericStyles.BodyNumber,
            color = finD.onPrimary,
        )
        NeoSmallButton(
            text = stringResource(R.string.officer_bulk_clear),
            onClick = onClear,
            containerColor = finD.surface,
            contentColor = finD.text,
        )
    }
}

@Composable
private fun CreateCustomerFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val createDesc = stringResource(R.string.officer_create_customer_desc)
    Box(
        modifier =
            modifier
                .size(56.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.primary,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clickable(onClick = onClick)
                .semantics { contentDescription = createDesc },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FinDIcons.Plus,
            contentDescription = null,
            tint = finD.onPrimary,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun NeoCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clickable(onClick = onCheckedChange)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(FinDRadii.Badge))
                    .background(if (checked) finD.primary else finD.surface)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = FinDIcons.Check,
                    contentDescription = null,
                    tint = finD.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun NeoSmallButton(
    text: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(containerColor)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = contentColor,
        )
    }
}

@Composable
private fun CustomerTableShimmer() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(SHIMMER_ROWS) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(56.dp))
        }
    }
}

@Composable
private fun EkycStatus.officerLabel(): String =
    when (this) {
        EkycStatus.UNVERIFIED -> stringResource(R.string.officer_ekyc_unverified)
        EkycStatus.PENDING -> stringResource(R.string.officer_ekyc_pending)
        EkycStatus.VERIFIED -> stringResource(R.string.officer_ekyc_verified)
    }

private fun EkycStatus.badgeColor(finD: FinDColors): Color =
    when (this) {
        EkycStatus.UNVERIFIED -> finD.surfaceAlt
        EkycStatus.PENDING -> finD.accentSoft
        EkycStatus.VERIFIED -> finD.accentGreen
    }
