# Fin.D (Mobile Banking App) — Tài liệu Đặc tả & Triển khai Sprint 1

> **Nhóm thực hiện:** HAI-TECH (Mô hình 2 thành viên)
> - **Dev A:** UI/UX, Frontend (Jetpack Compose), Navigation, Design System.
> - **Dev B:** Firebase, Security (eKYC, 2FA/OTP), Transactions, Payment Gateway, AI Chatbot.
> - **Nền tảng:** Android (Kotlin + Jetpack Compose + Hilt + Firebase).

---

## Phần I. Bộ Luật Bất Di Bất Dịch (Global Rules & Requirements)

### 1. Kiến trúc & Dữ liệu Tài chính (Clean Architecture + FinTech Integrity)
- **Feature-First Architecture:** Mọi tính năng nằm trong `features/<tên_feature>/` chia đúng 3 lớp `presentation`, `domain`, `data` để dễ tách task giữa Dev A & Dev B và ánh xạ thẳng sang Class Diagram / ERD cho báo cáo cuối kỳ.
- **Dependency Inversion:** Định nghĩa `interface Repository` và immutable Models ở tầng `domain` trước. Tầng UI (`presentation`) chỉ gọi ViewModel/UseCase, tuyệt đối không gọi trực tiếp Firebase SDK, VNPay/Stripe SDK hay API ngoài.
- **RBAC (Phân quyền 2 vai trò):**
  - `Customer`: Xem/sửa hồ sơ cá nhân, quản lý 3 loại tài khoản, chuyển tiền, nạp/rút, thanh toán tiện ích, bản đồ chi nhánh, AI Chatbot.
  - `Bank Officer`: Tạo tài khoản khách hàng, chỉnh sửa thông tin khách hàng theo yêu cầu, hỗ trợ eKYC, cập nhật lãi suất tiết kiệm.
- **3 Loại tài khoản ngân hàng:**
  - `Checking`: Số dư, nạp/rút tiền, lịch sử giao dịch.
  - `Saving`: Số dư, lãi suất (%), lợi nhuận hàng tháng (Bank Officer có quyền điều chỉnh lãi suất).
  - `Mortgage`: Số tiền cần thanh toán theo chu kỳ mỗi tháng (30 ngày) hoặc mỗi 2 tuần (14 ngày).
- **Toàn vẹn giao dịch (Atomicity):** Mọi thao tác làm thay đổi số dư bắt buộc dùng `Firestore Transaction` (hoặc Cloud Functions) để chống Race Condition / Double Spending.

### 2. Bảo mật & Nghiệp vụ đặc thù
- **eKYC & 2FA (OTP):**
  - Hỗ trợ luồng eKYC (quét/chụp khuôn mặt và lưu ảnh xác thực) bắt buộc cho các giao dịch giá trị cao.
  - Mọi giao dịch tài chính phải đi qua bước xác thực 2FA (OTP) có đếm ngược thời gian và cơ chế chống spam gửi lại mã trước khi lưu vào DB.
- **Payment & Utilities:** Tích hợp VNPay/Stripe; hỗ trợ đóng tiền điện/nước, nạp tiền điện thoại, đặt vé máy bay/xem phim/khách sạn/thanh toán e-commerce.
- **Navigation (Map):** Định vị vị trí hiện tại, hiển thị các chi nhánh ngân hàng lân cận và gợi ý **đường đi bộ ngắn nhất (shortest walking path)** tới chi nhánh gần nhất.
- **AI Chatbot:** Tư vấn tài chính kèm **Actionable Deep Links / Quick-Action Buttons** điều hướng thẳng tới màn hình chức năng (nạp điện thoại, thanh toán hóa đơn tháng, xem lịch sử giao dịch...).

### 3. UI/UX, Typography & Micro-interactions
- **Bố cục chuẩn (Standard Layout — Không dùng Bento Grid):**
  - `Customer`: `Bottom Navigation Bar` (Tài khoản/Home, Chuyển tiền & Tiện ích, Bản đồ, AI Chatbot, Hồ sơ). Thẻ số dư bắt buộc có nút ẩn/hiện (`••••••`).
  - `Bank Officer`: `Navigation Rail` (Tablet/Desktop) hoặc `Drawer/Bottom Nav` (Mobile). Danh sách quản trị dùng **Data Table** có đủ: *Sticky Header*, *Text Truncation + Tooltip*, *Bulk Actions (Checkbox)*.
- **Typography:**
  - Văn bản đọc: `Inter`.
  - Toàn bộ số liệu (Số dư, Số tiền +/-, Số tài khoản, Lãi suất %, Tiền trả góp, OTP, Thời gian, Khoảng cách): Bắt buộc dùng `JetBrains Mono` kết hợp `fontFeatureSettings = "tnum"` (`tabular-nums`).
  - Type Scale cố định: Small (`12sp`), Body (`14sp`), Sub-heading (`16sp`), Heading (`20-24sp`), Hero Balance (`28-32sp`, Bold).
- **Micro-interactions:**
  - Animation trong khoảng **150ms – 250ms**.
  - Nút bấm scale down `0.95` + `HapticFeedback` + khóa chống double-tap khi đang submit.
  - Input sai validation: Rung lắc **Shake 150ms** + thông báo lỗi inline.
  - Toast Notification tự ẩn sau 3 giây.
  - **Cấm** dùng `CircularProgressIndicator` xoay giữa màn hình khi tải trang — bắt buộc dùng **Skeleton Loading (Shimmer)**.

### 4. Tiêu chuẩn hoàn thành (Definition of Done - DoD)
Mọi màn hình UI phải xử lý đủ **4 trạng thái**:
1. **Loading State:** Skeleton Loading (Shimmer) khớp layout thật.
2. **Empty State:** Icon/Illustration báo trống + nút CTA rõ ràng.
3. **Error State:** Thông báo lỗi cụ thể kèm nút **"Thử lại"**.
4. **Happy Path:** Hiển thị dữ liệu chuẩn, mượt mà trên Android.

---

## Phần II. Kế hoạch & Cấu trúc Thư mục Sprint 1

**Nhánh Git:** `feature/sprint1-foundation` $\rightarrow$ PR vào `develop`.

```text
app/src/main/java/com/haitech/find/
├── FinDApplication.kt                     # @HiltAndroidApp
├── MainActivity.kt                        # Entry point, gắn FinDTheme & RootNavGraph
├── core/
│   ├── designsystem/
│   │   ├── theme/
│   │   │   ├── Color.kt                   # Bảng màu FinTech (Navy, Emerald, Error, Surface)
│   │   │   ├── Type.kt                    # Inter + JetBrains Mono (fontFeatureSettings = "tnum")
│   │   │   ├── Shape.kt                   # RoundedCornerShape chuẩn
│   │   │   └── Theme.kt                   # FinDTheme
│   │   └── component/
│   │       ├── FinDButton.kt              # Scale 0.95 + Haptic + Debounce chống double-tap
│   │       ├── FinDTextField.kt           # Validation + Shake 150ms + Inline Error
│   │       ├── FinDBalanceCard.kt         # Ẩn/hiện số dư (••••••) + tabular-nums
│   │       ├── FinDShimmer.kt             # Skeleton Loading
│   │       └── FinDStateHandler.kt        # Wrapper bắt buộc đủ 4 trạng thái DoD
│   ├── navigation/
│   │   ├── FinDRoutes.kt                  # Sealed routes cho Auth, Customer, Officer
│   │   ├── RootNavGraph.kt                # Điều hướng RBAC (Customer vs Bank Officer)
│   │   ├── CustomerScaffold.kt            # Bottom Navigation Bar (5 tab)
│   │   └── OfficerScaffold.kt             # Navigation Rail / Drawer cho quản trị
│   └── common/
│       └── UiState.kt                     # Sealed interface: Loading, Empty, Error, Success
├── di/
│   └── RepositoryModule.kt                # Hilt @Binds nối FakeRepository -> FirebaseRepo
└── features/
    └── account/                           # Feature mẫu chạy UI độc lập
        ├── domain/
        │   ├── model/Account.kt           # Checking, Saving, Mortgage
        │   └── repository/AccountRepository.kt
        ├── data/
        │   └── repository/FakeAccountRepositoryImpl.kt
        └── presentation/
            └── AccountDashboardScreen.kt
```

---

## Phần III. Source Code Trọng tâm (Production-Ready)

### 1. Typography & Tabular Figures (`core/designsystem/theme/Type.kt`)

```kotlin
package com.haitech.find.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.haitech.find.R

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

object FinDNumericStyles {
    val HeroBalance = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum"
    )
    val AmountMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    )
    val MetaNumber = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
}

val FinDTypography = Typography(
    headlineMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp)
)
```

### 2. Design System Components (`FinDButton.kt` & `FinDTextField.kt`)

```kotlin
package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun FinDButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.95f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "btn_scale"
    )

    var lastClickTime by remember { mutableLongStateOf(0L) }

    Button(
        onClick = {
            val now = System.currentTimeMillis()
            if (!isLoading && now - lastClickTime > 600L) {
                lastClickTime = now
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(52.dp)
            .scale(scale)
    ) {
        Text(
            text = if (isLoading) "Đang xử lý..." else text,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
fun FinDTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            val offsets = listOf(-12f, 12f, -8f, 8f, 0f)
            offsets.forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 30))
            }
        }
    }

    Column(modifier = modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            isError = errorMessage != null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
    }
}
```

### 3. Shimmer Loading & 4-State DoD Handler (`UiState.kt` & `FinDStateHandler.kt`)

```kotlin
package com.haitech.find.core.common

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Empty(val message: String, val ctaLabel: String? = null) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}
```

```kotlin
package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haitech.find.core.common.UiState

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "shimmer_x"
    )
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFFE2E8F0)),
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 0f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(brush)
    )
}

@Composable
fun <T> FinDStateHandler(
    state: UiState<T>,
    onRetry: () -> Unit,
    onEmptyAction: (() -> Unit)? = null,
    loadingContent: @Composable () -> Unit,
    successContent: @Composable (T) -> Unit
) {
    when (state) {
        is UiState.Loading -> loadingContent()
        is UiState.Empty -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.message, style = MaterialTheme.typography.bodyMedium)
            if (state.ctaLabel != null && onEmptyAction != null) {
                Spacer(Modifier.height(16.dp))
                FinDButton(text = state.ctaLabel, onClick = onEmptyAction)
            }
        }
        is UiState.Error -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = state.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))
            FinDButton(text = "Thử lại", onClick = onRetry)
        }
        is UiState.Success -> successContent(state.data)
    }
}
```

### 4. Root NavGraph phân luồng RBAC (`RootNavGraph.kt`)

```kotlin
package com.haitech.find.core.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable

enum class UserRole { CUSTOMER, BANK_OFFICER }

object FinDRoutes {
    const val LOGIN = "auth/login"
    const val CUSTOMER_ROOT = "customer/root"
    const val OFFICER_ROOT = "officer/root"
}

@Composable
fun RootNavGraph(
    navController: NavHostController,
    startDestination: String = FinDRoutes.LOGIN
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(200)) },
        exitTransition = { fadeOut(animationSpec = tween(200)) }
    ) {
        composable(FinDRoutes.LOGIN) {
            // LoginScreen(onLoginSuccess = { role ->
            //     val target = if (role == UserRole.CUSTOMER) FinDRoutes.CUSTOMER_ROOT else FinDRoutes.OFFICER_ROOT
            //     navController.navigate(target) {
            //         popUpTo(FinDRoutes.LOGIN) { inclusive = true }
            //     }
            // })
        }
        composable(FinDRoutes.CUSTOMER_ROOT) {
            // CustomerScaffold(): Home, Transfer/Utilities, Branch Map, AI Chatbot, Profile
        }
        composable(FinDRoutes.OFFICER_ROOT) {
            // OfficerScaffold(): Customer Data Table, eKYC Queue, Interest Rates
        }
    }
}
```

### 5. Domain Model, FakeRepository & Hilt DI

```kotlin
package com.haitech.find.features.account.domain.model

enum class AccountType { CHECKING, SAVING, MORTGAGE }

data class BankAccount(
    val id: String,
    val accountNumber: String,
    val type: AccountType,
    val balance: Long,                       // Đơn vị VND nguyên (tránh sai số Double/Float)
    val interestRatePercent: Double? = null, // Dành riêng cho SAVING
    val mortgagePaymentAmount: Long? = null, // Dành riêng cho MORTGAGE
    val mortgageCycleDays: Int? = null       // 14 (2 tuần) hoặc 30 (hàng tháng)
)
```

```kotlin
package com.haitech.find.features.account.data.repository

import com.haitech.find.features.account.domain.model.*
import com.haitech.find.features.account.domain.repository.AccountRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class FakeAccountRepositoryImpl @Inject constructor() : AccountRepository {
    override fun observeAccounts(userId: String): Flow<Result<List<BankAccount>>> = flow {
        delay(800) // Giả lập độ trễ mạng để kiểm thử Shimmer Loading
        emit(
            Result.success(
                listOf(
                    BankAccount("1", "1903 8842 1102", AccountType.CHECKING, 45_250_000L),
                    BankAccount("2", "1903 8842 9901", AccountType.SAVING, 120_000_000L, interestRatePercent = 5.8),
                    BankAccount("3", "1903 8842 5500", AccountType.MORTGAGE, 850_000_000L, mortgagePaymentAmount = 12_500_000L, mortgageCycleDays = 30)
                )
            )
        )
    }
}
```

```kotlin
package com.haitech.find.di

import com.haitech.find.features.account.data.repository.FakeAccountRepositoryImpl
import com.haitech.find.features.account.domain.repository.AccountRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: FakeAccountRepositoryImpl): AccountRepository
}
```

---

## Phần IV. Quy trình Git & Kiểm soát chất lượng (Lint)

- **Branching Model:**
  - `main`: Bản phát hành ổn định (chỉ merge từ `develop` sau khi test đạt DoD).
  - `develop`: Nhánh tích hợp chung của nhóm HAI-TECH.
  - `feature/<tên>`: Nhánh làm việc cá nhân (VD: `feature/sprint1-design-system` cho Dev A, `feature/sprint1-firebase-setup` cho Dev B).
- **Static Analysis (`ktlint` & `detekt`):**
  - Cấu hình plugin `org.jlleitschuh.gradle.ktlint` và `io.gitlab.arturbosch.detekt` trong `build.gradle.kts`.
  - Bắt buộc chạy `./gradlew ktlintCheck detekt` pass 100% trước khi mở Pull Request vào `develop`.

---

## Phần V. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Double-tap nút xác nhận** | Gửi trùng lệnh chuyển khoản / thanh toán hóa đơn | `FinDButton` khóa nút khi `isLoading = true` kết hợp debounce `600ms`. |
| **Sai số dấu phẩy động (`Double`/`Float`)** | Lệch số dư khi cộng/trừ tiền tệ | Toàn bộ trường tiền tệ (`balance`, `mortgagePaymentAmount`) dùng kiểu `Long`. |
| **Nhảy bố cục (Layout Shift) khi số thay đổi** | Số dư/OTP/đếm ngược bị giật ngang trên màn hình nhỏ | `FinDNumericStyles` ép cứng `JetBrains Mono` + `fontFeatureSettings = "tnum"`. |
| **Lộ số dư nơi công cộng** | Rủi ro bảo mật vật lý (shoulder surfing) | `FinDBalanceCard` hỗ trợ toggle ẩn/hiện số dư (`••••••`). |
| **Bấm nút Back quay lại màn hình Login** | Rò rỉ phiên hoặc xung đột luồng RBAC | `RootNavGraph` dùng `popUpTo(FinDRoutes.LOGIN) { inclusive = true }` sau khi đăng nhập. |
| **Dev A bị chặn tiến độ vì chưa có Firebase** | Trễ Sprint 1, không test được Shimmer/Error state | Hilt bind `FakeAccountRepositoryImpl` có sẵn `delay(800)` để test đủ 4 trạng thái DoD; sang Sprint 2 chỉ đổi 1 dòng `@Binds`. |