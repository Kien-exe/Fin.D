package com.haitech.find.features.profile.presentation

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.ErrorRed
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.core.designsystem.theme.SuccessGreen
import com.haitech.find.core.designsystem.theme.WarningAmber
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.profile.domain.contract.CustomerProfile

/**
 * CustomerProfileScreen — xem/sửa hồ sơ cá nhân, hiển thị trạng thái eKYC và cho phép đăng xuất.
 *
 * Áp dụng đủ 4 trạng thái DoD qua [FinDStateHandler] (Shimmer / Empty / Error + Thử lại / Happy Path).
 */
@Composable
fun CustomerProfileScreen(
    onLogout: () -> Unit,
    onNavigateEkyc: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CustomerProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isEditing by viewModel.isEditing.collectAsState()
    val form by viewModel.form.collectAsState()
    val feedback by viewModel.feedback.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.loadProfile() },
            loadingContent = { ProfileShimmer() },
            successContent = { profile ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item { ProfileHeader(profile) }
                    item { EkycStatusCard(profile.ekycStatus, onNavigateEkyc) }
                    item {
                        if (isEditing) {
                            ProfileEditCard(
                                form = form,
                                onFullNameChange = viewModel::onFullNameChange,
                                onPhoneChange = viewModel::onPhoneChange,
                                onAddressChange = viewModel::onAddressChange,
                                onSave = viewModel::save,
                                onCancel = viewModel::cancelEditing,
                            )
                        } else {
                            ProfileInfoCard(
                                profile = profile,
                                onEdit = viewModel::startEditing,
                            )
                        }
                    }
                    item {
                        FinDButton(
                            text = "Đăng xuất",
                            onClick = onLogout,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
        )

        feedback?.let { fb ->
            FinDToastHost(
                toastData =
                    ToastData(
                        message = fb.message,
                        type = if (fb.isError) ToastType.ERROR else ToastType.SUCCESS,
                    ),
                onDismiss = viewModel::consumeFeedback,
            )
        }
    }
}

@Composable
private fun ProfileHeader(profile: CustomerProfile) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyDark),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(EmeraldPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(32.dp),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = profile.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = profile.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun EkycStatusCard(
    status: EkycStatus,
    onNavigateEkyc: () -> Unit,
) {
    val visual = status.toVisual()
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Trạng thái eKYC", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = visual.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = visual.color,
                )
            }
            if (status != EkycStatus.VERIFIED) {
                Spacer(modifier = Modifier.height(12.dp))
                FinDButton(
                    text = "Chụp ảnh eKYC",
                    onClick = onNavigateEkyc,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProfileInfoCard(
    profile: CustomerProfile,
    onEdit: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Thông tin cá nhân", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sửa")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            InfoRow(label = "Họ và tên", value = profile.fullName)
            InfoRow(label = "Số điện thoại", value = profile.phone)
            InfoRow(label = "Địa chỉ", value = profile.address)
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ProfileEditCard(
    form: ProfileForm,
    onFullNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Chỉnh sửa thông tin", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))

            FinDTextField(
                value = form.fullName,
                onValueChange = onFullNameChange,
                label = "Họ và tên",
            )
            Spacer(modifier = Modifier.height(12.dp))

            FinDTextField(
                value = form.phone,
                onValueChange = onPhoneChange,
                label = "Số điện thoại",
            )
            Spacer(modifier = Modifier.height(12.dp))

            FinDTextField(
                value = form.address,
                onValueChange = onAddressChange,
                label = "Địa chỉ",
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Huỷ")
                }
                FinDButton(
                    text = "Lưu",
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProfileShimmer() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(96.dp),
        )
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(56.dp),
        )
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(180.dp),
        )
    }
}

private data class EkycVisual(
    val label: String,
    val color: Color,
)

private fun EkycStatus.toVisual(): EkycVisual =
    when (this) {
        EkycStatus.UNVERIFIED -> EkycVisual("Chưa xác thực", ErrorRed)
        EkycStatus.PENDING -> EkycVisual("Đang chờ duyệt", WarningAmber)
        EkycStatus.VERIFIED -> EkycVisual("Đã xác thực", SuccessGreen)
    }
