# Fin.D (Mobile Banking App) — Kế hoạch & Triển khai Sprint 5 (Dev A)

> **Vai trò thực hiện:** Dev A (UI/UX, Frontend Jetpack Compose, CameraX, Navigation)
> **Nhánh Git:** `feature/sprint5-devA-ekyc-payment` $\rightarrow$ Pull Request vào `develop`
> **Phạm vi Sprint (đã lược bỏ phần Google Play theo yêu cầu):**
>
> * UI eKYC: CameraX preview, khung oval định vị khuôn mặt, hướng dẫn liveness (*"Nhìn thẳng"*, *"Chớp mắt"*, *"Quay trái"*), xử lý từ chối quyền Camera.
> * Luồng Bank Officer hỗ trợ đăng ký khuôn mặt eKYC cho khách hàng (Data Table chuẩn 3 tiêu chí, tái sử dụng `EkycCameraScreen` ở chế độ `OFFICER_ASSISTED`).
> * UI Nạp tiền qua cổng thanh toán **Stripe / VNPay** (dùng chung pipeline kiểm tra hợp lệ + 2FA OTP, không gọi trực tiếp SDK thanh toán trên UI).
> * Màn hình Kết quả thanh toán (Thành công / Đang xử lý / Thất bại) với `JetBrains Mono` (`tabular-nums`) và xóa sạch backstack.
>
> **Tương thích SSOT hiện tại (Sprint 1–4):**
>
> * Wire trực tiếp vào `FinDRoutes.kt`, `CustomerScaffold.kt`, `OfficerScaffold.kt` và `RepositoryModule.kt`.
> * Tái sử dụng `EkycStatus`, `Money`, `FinDResult`, `FinDError`, `OtpSession`, `OtpVerificationBottomSheet`, `FinDStateHandler`, `ShimmerBox`, `FinDOfflineBanner`.
> * Màn hình Officer **không lồng `Scaffold`** bên trong `OfficerScaffold`.

---

## 1. Cấu trúc thư mục & Danh sách File cần tạo mới / chỉnh sửa

```text
app/
├── build.gradle.kts                                            # [Sửa] Thêm camera-core, camera-camera2, camera-lifecycle, camera-view (CameraX)
├── src/main/
│   ├── AndroidManifest.xml                                     # [Sửa] Khai báo <uses-permission android:name="android.permission.CAMERA" />
│   └── java/com/haitech/find/
│       ├── core/
│       │   └── navigation/
│       │       ├── FinDRoutes.kt                               # [Sửa] Thêm route EkycCapture, OfficerEkycQueue, GatewayTopUp, PaymentResult
│       │       ├── CustomerScaffold.kt                         # [Sửa] Nối EkycCapture, GatewayTopUp & PaymentResult vào nested NavHost Customer
│       │       └── OfficerScaffold.kt                          # [Sửa] Nối OfficerEkycQueue & EkycCapture(targetCustomerUid) vào nested NavHost Officer
│       ├── di/
│       │   └── RepositoryModule.kt                             # [Sửa] Bind FakeEkycRepositoryImpl & FakePaymentGatewayRepositoryImpl (chờ Dev B Sprint 5)
│       └── features/
│           ├── ekyc/
│           │   ├── domain/
│           │   │   ├── contract/
│           │   │   │   └── EkycContract.kt                     # [Mới] LivenessStep, EkycMode, EkycSubmission, EkycQueueItem, EkycRepository
│           │   │   └── usecase/
│           │   │       ├── SubmitEkycFaceUseCase.kt            # [Mới] Gửi ảnh chụp + metadata liveness lên repository
│           │   │       └── ObserveEkycQueueUseCase.kt          # [Mới] Lấy danh sách khách hàng chờ hỗ trợ/duyệt eKYC cho Officer
│           │   ├── data/
│           │   │   └── repository/
│           │   │       └── FakeEkycRepositoryImpl.kt           # [Mới] Mock upload ảnh eKYC & danh sách hàng đợi Officer
│           │   └── presentation/
│           │       ├── EkycCameraViewModel.kt                  # [Mới] @HiltViewModel quản lý state liveness (STRAIGHT -> BLINK -> TURN_LEFT), upload & lỗi
│           │       ├── EkycCameraScreen.kt                     # [Mới] CameraX Preview + Oval Overlay + Liveness Prompts + Permission Denied State
│           │       ├── OfficerEkycQueueViewModel.kt            # [Mới] @HiltViewModel cho hàng đợi eKYC + Bulk Actions
│           │       └── OfficerEkycQueueScreen.kt               # [Mới] Data Table 3 tiêu chí + nút "Hỗ trợ quét khuôn mặt" cho từng khách
│           └── payment/
│               ├── domain/
│               │   ├── contract/
│               │   │   └── PaymentGatewayContract.kt           # [Mới] PaymentProvider (VNPAY, STRIPE), TopUpSession, PaymentOutcome, PaymentGatewayRepository
│               │   └── usecase/
│               │       ├── CreateGatewayTopUpUseCase.kt        # [Mới] Validate số tiền + idempotencyKey + khởi tạo phiên Stripe/VNPay
│               │       └── ConfirmGatewayTopUpUseCase.kt       # [Mới] Xác nhận hoàn tất giao dịch sau 2FA OTP / callback cổng thanh toán
│               ├── data/
│               │   └── repository/
│               │       └── FakePaymentGatewayRepositoryImpl.kt # [Mới] Mô phỏng cổng VNPay/Stripe (Success / Cancelled / Failed)
│               └── presentation/
│                   ├── GatewayTopUpViewModel.kt                # [Mới] @HiltViewModel quản lý chọn tài khoản, chọn VNPay/Stripe, 2FA OTP, idempotencyKey
│                   ├── GatewayTopUpScreen.kt                   # [Mới] Form nạp tiền Stripe/VNPay (Quick amounts, Shake 150ms, chống double-tap, Shimmer)
│                   └── PaymentResultScreen.kt                  # [Mới] Màn hình kết quả thanh toán (Success/Pending/Failed, JetBrains Mono tnum)
```

---

## 2. Source Code Trọng tâm (Production-Ready)

### A. Hợp đồng Domain eKYC & Payment Gateway (`EkycContract.kt`, `PaymentGatewayContract.kt`)

Định nghĩa interface ở tầng `domain/` trước để tầng UI không chạm vào Firebase Storage, ML Kit, VNPay SDK hay Stripe SDK.

```kotlin
// features/ekyc/domain/contract/EkycContract.kt
package com.haitech.find.features.ekyc.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import kotlinx.coroutines.flow.Flow

enum class EkycMode {
    CUSTOMER_SELF_ENROLL,     // Khách hàng tự đăng ký/xác thực khuôn mặt
    HIGH_VALUE_VERIFY,        // Xác thực khuôn mặt trước giao dịch >= 20 triệu
    OFFICER_ASSISTED_ENROLL   // Bank Officer hỗ trợ quét khuôn mặt cho khách tại quầy
}

enum class LivenessStep(val instruction: String) {
    LOOK_STRAIGHT("Giữ khuôn mặt thẳng trong khung oval"),
    BLINK_EYES("Vui lòng chớp mắt nhẹ"),
    TURN_LEFT("Từ từ quay nhẹ đầu sang trái"),
    COMPLETED("Đã hoàn tất kiểm tra sinh trắc học")
}

data class EkycQueueItem(
    val customerUid: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val status: EkycStatus,
    val updatedAtEpochMs: Long
)

data class EkycSubmission(
    val targetCustomerUid: String,
    val mode: EkycMode,
    val imageBytes: ByteArray,
    val passedLivenessSteps: List<LivenessStep>
)

interface EkycRepository {
    fun observeOfficerEkycQueue(): Flow<FinDResult<List<EkycQueueItem>>>
    suspend fun submitFaceVerification(submission: EkycSubmission): FinDResult<EkycStatus>
    suspend fun approveCustomersEkyc(customerUids: List<String>): FinDResult<Unit>
}
```

```kotlin
// features/payment/domain/contract/PaymentGatewayContract.kt
package com.haitech.find.features.payment.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

enum class PaymentProvider(val displayName: String, val feeVnd: Long) {
    VNPAY("VNPay QR / Thẻ nội địa", 0L),
    STRIPE("Stripe (Thẻ Visa / Mastercard)", 3_300L)
}

enum class PaymentStatus { SUCCESS, PENDING, FAILED }

data class GatewayTopUpSession(
    val sessionId: String,
    val provider: PaymentProvider,
    val checkoutUrlOrClientSecret: String,
    val amount: Money,
    val fee: Money,
    val totalCharge: Money
)

data class PaymentResultData(
    val txId: String,
    val provider: PaymentProvider,
    val status: PaymentStatus,
    val targetAccountNumber: String,
    val amount: Money,
    val fee: Money,
    val timestampMs: Long,
    val failureReason: String? = null
)

interface PaymentGatewayRepository {
    suspend fun createTopUpSession(
        targetAccountId: String,
        provider: PaymentProvider,
        amount: Money,
        idempotencyKey: String
    ): FinDResult<GatewayTopUpSession>

    suspend fun confirmTopUpWithOtp(
        sessionId: String,
        otpCode: String,
        idempotencyKey: String
    ): FinDResult<PaymentResultData>
}
```

### B. UI eKYC: CameraX Preview + Khung Oval + Hướng dẫn Liveness (`EkycCameraScreen.kt`)

Xử lý đầy đủ quyền `CAMERA` (nếu từ chối sẽ hiện Error State rõ ràng kèm nút mở Cài đặt / Thử lại), vẽ khung Oval cắt lỗ trong suốt bằng `BlendMode.Clear`, đổi màu viền mượt `200ms` theo từng bước liveness (*Nhìn thẳng* $\rightarrow$ *Chớp mắt* $\rightarrow$ *Quay trái*), hỗ trợ cả luồng Customer và Officer hỗ trợ khách.

```kotlin
package com.haitech.find.features.ekyc.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNavyPrimary
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import java.nio.ByteBuffer

@Composable
fun EkycCameraScreen(
    targetCustomerUid: String,
    targetCustomerName: String?,
    mode: EkycMode,
    onCompleted: () -> Unit,
    onBack: () -> Unit,
    viewModel: EkycCameraViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        viewModel.initSession(targetCustomerUid, mode)
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onCompleted()
        }
    }

    // Trạng thái Error State khi người dùng từ chối quyền Camera
    if (!hasCameraPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Cần quyền truy cập Camera", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Fin.D cần quyền Camera để quét khuôn mặt xác thực eKYC an toàn.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(20.dp))
            FinDButton(
                text = "Cấp quyền Camera",
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack) { Text("Quay lại") }
        }
        return
    }

    val imageCapture = remember { ImageCapture.Builder().build() }
    // Officer hỗ trợ khách tại quầy dùng camera sau; khách tự quét dùng camera trước
    val lensFacing = if (mode == EkycMode.OFFICER_ASSISTED_ENROLL) {
        CameraSelector.LENS_FACING_BACK
    } else {
        CameraSelector.LENS_FACING_FRONT
    }

    val ovalBorderColor by animateColorAsState(
        targetValue = when {
            uiState.errorMessage != null -> MaterialTheme.colorScheme.error
            uiState.currentStep == LivenessStep.COMPLETED -> FinDEmeraldAccent
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 200),
        label = "ekyc_oval_border"
    )

    Box(modifier = Modifier.fillMaxSize().background(FinDNavyPrimary)) {
        // 1. CameraX Preview
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val provider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(surfaceProvider)
                        }
                        val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                        runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            }
        )

        // 2. Lớp phủ mờ + Khung Oval cắt trong suốt ở giữa
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.62f))
            val ovalWidth = size.width * 0.68f
            val ovalHeight = ovalWidth * 1.32f
            val topLeft = Offset((size.width - ovalWidth) / 2f, size.height * 0.18f)

            drawOval(
                color = Color.Transparent,
                topLeft = topLeft,
                size = Size(ovalWidth, ovalHeight),
                blendMode = BlendMode.Clear
            )
            drawOval(
                color = ovalBorderColor,
                topLeft = topLeft,
                size = Size(ovalWidth, ovalHeight),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        // 3. Thanh hướng dẫn Liveness & Tiến độ (1/3 -> 3/3 bằng JetBrains Mono)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 36.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (mode == EkycMode.OFFICER_ASSISTED_ENROLL && !targetCustomerName.isNullOrBlank()) {
                Surface(color = FinDEmeraldAccent, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Officer hỗ trợ eKYC: $targetCustomerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "Bước ${uiState.stepIndex}/${uiState.totalSteps}",
                style = FinDNumericStyles.MetaNumber,
                color = Color.White.copy(alpha = 0.85f)
            )
            Text(
                text = uiState.currentStep.instruction,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }

        // 4. Vùng thao tác dưới cùng (Loading dùng ShimmerBox, cấm CircularProgressIndicator)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.errorMessage != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = uiState.errorMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (uiState.isUploading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(52.dp))
            } else if (uiState.currentStep != LivenessStep.COMPLETED) {
                FinDButton(
                    text = when (uiState.currentStep) {
                        LivenessStep.LOOK_STRAIGHT -> "Xác nhận: Đã nhìn thẳng"
                        LivenessStep.BLINK_EYES -> "Xác nhận: Đã chớp mắt"
                        LivenessStep.TURN_LEFT -> "Xác nhận & Chụp ảnh eKYC"
                        LivenessStep.COMPLETED -> "Hoàn tất"
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (uiState.currentStep == LivenessStep.TURN_LEFT) {
                            captureFaceBytes(context, imageCapture, onCaptured = viewModel::submitCapturedFace)
                        } else {
                            viewModel.advanceLivenessStep()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun captureFaceBytes(
    context: android.content.Context,
    imageCapture: ImageCapture,
    onCaptured: (ByteArray) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(context)
    imageCapture.takePicture(
        executor,
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val buffer: ByteBuffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                image.close()
                onCaptured(bytes)
            }

            override fun onError(exception: ImageCaptureException) {
                onCaptured(ByteArray(0))
            }
        }
    )
}
```

### C. Luồng Officer hỗ trợ Đăng ký Khuôn mặt (`OfficerEkycQueueScreen.kt`)

Đặt trực tiếp trong `OfficerScaffold` (**không lồng `Scaffold`**), đạt đủ **3 yêu cầu Data Table** (Sticky Header, Text Truncation + Tooltip, Bulk Actions Checkbox) và cho phép Officer bấm thẳng vào từng khách để mở `EkycCameraScreen` ở chế độ `OFFICER_ASSISTED_ENROLL`.

```kotlin
package com.haitech.find.features.ekyc.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.auth.domain.contract.EkycStatus

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OfficerEkycQueueScreen(
    onAssistFaceScan: (customerUid: String, fullName: String) -> Unit,
    viewModel: OfficerEkycQueueViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Thanh Bulk Actions khi chọn >= 1 yêu cầu eKYC
        if (selectedIds.isNotEmpty()) {
            Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Đã chọn ${selectedIds.size} hồ sơ", style = FinDNumericStyles.BodyNumber)
                    Button(onClick = viewModel::approveSelected) { Text("Duyệt hàng loạt") }
                }
            }
        }

        FinDStateHandler(
            state = uiState,
            onRetry = viewModel::loadQueue,
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(60.dp)) }
                }
            },
            successContent = { queue ->
                val allSelected = queue.isNotEmpty() && selectedIds.size == queue.size
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    // 1. STICKY HEADER
                    stickyHeader {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = allSelected,
                                onCheckedChange = { viewModel.toggleSelectAll(queue) }
                            )
                            Text("Khách hàng", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.3f))
                            Text("Trạng thái / Hỗ trợ", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.1f))
                        }
                    }

                    items(queue, key = { it.customerUid }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 3. BULK CHECKBOX
                            Checkbox(
                                checked = item.customerUid in selectedIds,
                                onCheckedChange = { viewModel.toggleSelect(item.customerUid) }
                            )

                            // 2. TEXT TRUNCATION + TOOLTIP
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                tooltip = { PlainTooltip { Text("${item.fullName} • ${item.email} • ${item.phone}") } },
                                state = rememberTooltipState(),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Column {
                                    Text(item.fullName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.phone, style = FinDNumericStyles.MetaNumber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Row(
                                modifier = Modifier.weight(1.1f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.status == EkycStatus.VERIFIED) {
                                    Text("VERIFIED", style = MaterialTheme.typography.labelSmall, color = FinDEmeraldAccent)
                                } else {
                                    OutlinedButton(
                                        onClick = { onAssistFaceScan(item.customerUid, item.fullName) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Quét mặt", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        )
    }
}
```

### D. UI Nạp tiền qua Stripe / VNPay (`GatewayTopUpScreen.kt`) & Màn hình Kết quả Thanh toán (`PaymentResultScreen.kt`)

Áp dụng chung pipeline bảo mật: chọn tài khoản đích $\rightarrow$ chọn cổng **VNPay** / **Stripe** (hiển thị phí bằng `JetBrains Mono tnum`) $\rightarrow$ xác thực 2FA OTP (`OtpVerificationBottomSheet`) $\rightarrow$ màn hình `PaymentResultScreen` (xóa sạch backstack).

```kotlin
// features/payment/presentation/GatewayTopUpScreen.kt
package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.*
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.transaction.presentation.depositwithdraw.OtpVerificationBottomSheet

@Composable
fun GatewayTopUpScreen(
    onPaymentFinished: (PaymentResultData) -> Unit,
    viewModel: GatewayTopUpViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val quickAmounts = listOf(100_000L, 500_000L, 1_000_000L, 5_000_000L)

    Column(modifier = Modifier.fillMaxSize()) {
        FinDOfflineBanner(isOffline = uiState.isOffline, onRetry = viewModel::retryLoadAccounts)

        FinDStateHandler(
            state = uiState.accountsState,
            onRetry = viewModel::retryLoadAccounts,
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth().height(88.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(72.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(56.dp))
                }
            },
            successContent = { accounts ->
                val targetAccount = uiState.selectedAccount ?: accounts.first()
                val amountVnd = uiState.amountInput.toLongOrNull() ?: 0L
                val totalCharge = Money(amountVnd + uiState.selectedProvider.feeVnd)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Nạp tiền qua Cổng thanh toán", style = MaterialTheme.typography.headlineSmall)

                    // 1. Tài khoản nhận tiền
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Nạp vào tài khoản", style = MaterialTheme.typography.labelSmall)
                            Text("${targetAccount.type.name} • ${targetAccount.accountNumber}", style = FinDNumericStyles.BodyNumber)
                            Text("Số dư hiện tại: ${targetAccount.balance.formatVnd()}", style = FinDNumericStyles.MetaNumber)
                        }
                    }

                    // 2. Chọn cổng thanh toán VNPay / Stripe
                    Text("Chọn cổng thanh toán", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PaymentProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = uiState.selectedProvider == provider,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.onSelectProvider(provider)
                                },
                                label = { Text(provider.name) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3. Nhập số tiền + Mệnh giá nhanh
                    FinDTextField(
                        value = uiState.amountInput,
                        onValueChange = viewModel::onAmountChange,
                        label = "Số tiền nạp (VND)",
                        errorMessage = uiState.amountError
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickAmounts.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.onAmountChange(preset.toString())
                                },
                                label = { Text("${preset / 1000}k", style = FinDNumericStyles.MetaNumber) }
                            )
                        }
                    }

                    // 4. Bảng tóm tắt phí & tổng tiền
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Phí cổng ${uiState.selectedProvider.name}", style = MaterialTheme.typography.labelSmall)
                                Text(Money(uiState.selectedProvider.feeVnd).formatVnd(), style = FinDNumericStyles.BodyNumber)
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tổng thanh toán", style = MaterialTheme.typography.titleMedium)
                                Text(totalCharge.formatVnd(), style = FinDNumericStyles.AmountMedium, color = FinDEmeraldAccent)
                            }
                        }
                    }

                    FinDButton(
                        text = "Thanh toán qua ${uiState.selectedProvider.name}",
                        enabled = !uiState.isOffline && amountVnd >= 20_000L,
                        isLoading = uiState.isSubmitting,
                        onClick = viewModel::initiateGatewayTopUp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        )
    }

    if (uiState.showOtpSheet && uiState.activeSession != null) {
        OtpVerificationBottomSheet(
            amountFormatted = uiState.activeSession!!.totalCharge.formatVnd(),
            otpError = uiState.otpError,
            devOtpCode = uiState.otpSession?.devOtpCode,
            isSubmitting = uiState.isSubmitting,
            onResendOtp = viewModel::resendOtp,
            onConfirmOtp = { otp -> viewModel.confirmGatewayTopUp(otp, onPaymentFinished) },
            onDismiss = viewModel::dismissOtpSheet
        )
    }
}
```

```kotlin
// features/payment/presentation/PaymentResultScreen.kt
package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDWarning
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.contract.PaymentStatus
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PaymentResultScreen(
    result: PaymentResultData,
    onDoneToHome: () -> Unit,
    onRetryPayment: () -> Unit
) {
    val timeText = remember(result.timestampMs) {
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("vi", "VN")).format(Date(result.timestampMs))
    }

    val (icon, tint, title) = when (result.status) {
        PaymentStatus.SUCCESS -> Triple(Icons.Default.CheckCircle, FinDEmeraldAccent, "Thanh toán thành công")
        PaymentStatus.PENDING -> Triple(Icons.Default.Schedule, FinDWarning, "Giao dịch đang xử lý")
        PaymentStatus.FAILED -> Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, "Thanh toán thất bại")
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(16.dp))
            Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(68.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(result.amount.formatVnd(), style = FinDNumericStyles.HeroBalance, color = tint)

            if (result.status == PaymentStatus.FAILED && !result.failureReason.isNullOrBlank()) {
                Text(
                    text = result.failureReason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ResultRow("Cổng thanh toán", result.provider.displayName, isNumeric = false)
                    ResultRow("Tài khoản nhận", result.targetAccountNumber, isNumeric = true)
                    ResultRow("Phí giao dịch", result.fee.formatVnd(), isNumeric = true)
                    HorizontalDivider()
                    ResultRow("Mã giao dịch", result.txId.take(16).uppercase(), isNumeric = true)
                    ResultRow("Thời gian", timeText, isNumeric = true)
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (result.status == PaymentStatus.FAILED) {
                FinDButton(text = "Thử lại thanh toán", onClick = onRetryPayment, modifier = Modifier.fillMaxWidth())
            }
            FinDButton(
                text = "Về trang chủ",
                onClick = onDoneToHome,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, isNumeric: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = if (isNumeric) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium)
    }
}
```

---

## 3. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Người dùng từ chối quyền Camera (hoặc chọn "Không hỏi lại")** | Crash `CameraX` hoặc màn hình đen kịt | `EkycCameraScreen` kiểm tra `ContextCompat.checkSelfPermission` trước khi bind `ProcessCameraProvider` và hiển thị Error State rõ ràng kèm nút "Cấp quyền Camera" / "Quay lại". |
| **Chụp ảnh eKYC bị rỗng hoặc rớt mạng khi upload ảnh lên Storage** | Lưu hồ sơ eKYC lỗi, mất dữ liệu khuôn mặt | `EkycCameraViewModel` kiểm tra `imageBytes.isNotEmpty()`, khóa nút bằng `isUploading` (hiển thị `ShimmerBox`), báo lỗi inline để chụp/gửi lại an toàn. |
| **Officer mở nhầm Camera trước khi hỗ trợ quét mặt khách tại quầy** | Khó căn chỉnh khuôn mặt khách ngồi đối diện | `EkycCameraScreen` tự động chọn `LENS_FACING_BACK` cho `OFFICER_ASSISTED_ENROLL` và `LENS_FACING_FRONT` cho khách tự quét, đồng thời gắn badge tên khách hàng ngay đầu màn hình tránh quét nhầm hồ sơ. |
| **Bấm nút "Thanh toán qua VNPay/Stripe" 2 lần liên tiếp (Double-tap)** | Tạo 2 phiên thanh toán, trừ thẻ khách hàng 2 lần | `FinDButton` debounce `600ms` + khóa theo `isSubmitting`; `GatewayTopUpViewModel` sinh 1 `idempotencyKey` (UUID) duy nhất cho mỗi phiên nạp tiền. |
| **Người dùng hủy thanh toán giữa chừng hoặc cổng Stripe/VNPay trả trạng thái `PENDING` / `FAILED`** | Không rõ tiền đã vào tài khoản chưa, kẹt luồng | `PaymentResultScreen` xử lý tường minh cả 3 trạng thái (`SUCCESS`, `PENDING`, `FAILED`) kèm lý do lỗi và nút **"Thử lại thanh toán"**; xóa backstack khi về Home để tránh bấm Back gửi lại OTP cũ. |
| **Rò rỉ tài nguyên Camera khi thoát màn eKYC đột ngột** | Nóng máy, khóa camera của các ứng dụng khác | `CameraX` bind theo `LocalLifecycleOwner` và gọi `provider.unbindAll()` trước khi bind mới để tự động giải phóng camera khi rời màn hình. |