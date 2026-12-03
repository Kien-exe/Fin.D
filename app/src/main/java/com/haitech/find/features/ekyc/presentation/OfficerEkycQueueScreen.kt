package com.haitech.find.features.ekyc.presentation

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDSearchField
import com.haitech.find.core.designsystem.component.FinDSearchSectionHeader
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDColors
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.ekyc.domain.contract.EkycQueueItem
import java.text.Normalizer

/**
 * Hàng đợi eKYC của Bank Officer — bám SCREEN 7 trong `change ui.html`:
 * bảng nét dày có sticky header, badge trạng thái, bulk actions checkbox và nút "Quét mặt".
 * Đặt trực tiếp trong OfficerScaffold (không lồng Scaffold).
 */
@Composable
fun OfficerEkycQueueScreen(
    onAssistFaceScan: (customerUid: String, fullName: String) -> Unit,
    viewModel: OfficerEkycQueueViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Thanh Bulk Actions khi chọn >= 1 hồ sơ
            if (selectedIds.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(finD.heroBg)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Đã chọn ${selectedIds.size} hồ sơ",
                        style = FinDNumericStyles.BodyNumber,
                        color = finD.onPrimary,
                    )
                    FinDButton(
                        text = "Duyệt hồ sơ đã chọn",
                        onClick = viewModel::approveSelected,
                    )
                }
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadQueue,
                loadingContent = {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(60.dp)) }
                    }
                },
                successContent = { queue ->
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val filteredQueue = queue.filter { it.matchesSearch(searchQuery) }
                        FinDSearchSectionHeader(
                            title = "Hàng đợi duyệt eKYC",
                            trailing = "FinDData",
                            searchActive = searchActive,
                            onToggleSearch = {
                                searchActive = !searchActive
                                if (!searchActive) searchQuery = ""
                            },
                            searchContentDescription = stringResource(R.string.officer_search_toggle_desc),
                        )
                        if (searchActive) {
                            FinDSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = stringResource(R.string.officer_search_label),
                                placeholder = stringResource(R.string.officer_search_placeholder),
                                clearContentDescription = stringResource(R.string.officer_search_clear_desc),
                            )
                        }
                        if (searchQuery.isNotBlank() && filteredQueue.isEmpty()) {
                            Text(
                                text = "Không tìm thấy hồ sơ eKYC phù hợp",
                                style = MaterialTheme.typography.bodyMedium,
                                color = finD.textMuted,
                            )
                        }
                        QueueTableCard(
                            queue = filteredQueue,
                            selectedIds = selectedIds,
                            onToggleSelect = viewModel::toggleSelect,
                            onToggleSelectAll = { viewModel.toggleSelectAll(filteredQueue) },
                            onAssistFaceScan = onAssistFaceScan,
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            )
        }

        toastMessage?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.SUCCESS),
                onDismiss = viewModel::clearToast,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueTableCard(
    queue: List<EkycQueueItem>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onAssistFaceScan: (customerUid: String, fullName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val queueIds = queue.map { it.customerUid }.toSet()
    val allSelected = queueIds.isNotEmpty() && selectedIds.containsAll(queueIds)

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
                    QueueCheckbox(
                        checked = allSelected,
                        onCheckedChange = onToggleSelectAll,
                        contentDescription = "Chọn tất cả hồ sơ eKYC",
                    )
                    Text(
                        text = "KHÁCH HÀNG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1.2f),
                    )
                    Text(
                        text = "TRẠNG THÁI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
            }

            items(queue, key = { it.customerUid }) { item ->
                QueueRow(
                    item = item,
                    isSelected = item.customerUid in selectedIds,
                    onToggleSelect = { onToggleSelect(item.customerUid) },
                    onAssistFaceScan = { onAssistFaceScan(item.customerUid, item.fullName) },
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
private fun QueueRow(
    item: EkycQueueItem,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onAssistFaceScan: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QueueCheckbox(
            checked = isSelected,
            onCheckedChange = onToggleSelect,
            contentDescription = "Chọn hồ sơ ${item.fullName}",
        )

        // Text truncation + tooltip: hover để xem đầy đủ tên / email / SĐT
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip(
                    containerColor = finD.heroBg,
                    contentColor = finD.onPrimary,
                ) {
                    Text("${item.fullName} • ${item.email} • ${item.phone}")
                }
            },
            state = rememberTooltipState(),
            modifier = Modifier.weight(1.2f),
        ) {
            Column {
                Text(
                    text = item.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.phone,
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EkycStateBadge(status = item.status)
            if (item.status != EkycStatus.VERIFIED) {
                QueueRowButton(
                    text = "Quét mặt",
                    onClick = onAssistFaceScan,
                )
            }
        }
    }
}

@Composable
private fun EkycStateBadge(status: EkycStatus) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(status.queueBadgeColor(finD))
                .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = status.queueLabel().uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun QueueRowButton(
    text: String,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.accentBlue)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp)
                .semantics { contentDescription = "Quét khuôn mặt hỗ trợ" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = FinDIcons.Camera,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun QueueCheckbox(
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

private fun EkycStatus.queueLabel(): String =
    when (this) {
        EkycStatus.UNVERIFIED -> "Chưa eKYC"
        EkycStatus.PENDING -> "Chờ duyệt"
        EkycStatus.VERIFIED -> "Đã duyệt"
    }

private fun EkycStatus.queueBadgeColor(finD: FinDColors): Color =
    when (this) {
        EkycStatus.UNVERIFIED -> finD.surfaceAlt
        EkycStatus.PENDING -> finD.accentSoft
        EkycStatus.VERIFIED -> finD.accentGreen
    }

private fun EkycQueueItem.matchesSearch(query: String): Boolean {
    val keyword = query.foldSearch()
    if (keyword.isEmpty()) return true
    return fullName.foldSearch().contains(keyword) ||
        email.foldSearch().contains(keyword) ||
        phone.foldSearch().contains(keyword) ||
        customerUid.foldSearch().contains(keyword)
}

private fun String.foldSearch(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFD)
        .replace("\\p{M}+".toRegex(), "")
        .lowercase()
