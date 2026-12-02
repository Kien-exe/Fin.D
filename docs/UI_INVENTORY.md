# Fin.D — UI Inventory & Design Handoff (cho Gemini / Designer)

> Mục đích: mô tả **toàn bộ giao diện hiện tại** của app Fin.D (Android, Jetpack Compose + Material 3)
> để AI/Designer viết lại (redesign) mà không cần đọc code. App ngân hàng số tiếng Việt,
> hỗ trợ **Light + Dark mode**, tuân thủ WCAG AA, chạy tốt font-scale lớn.
>
> Tech stack ràng buộc: **Jetpack Compose + Material3**, không dùng XML layout, không web.
> Đề xuất của Gemini phải map được về Compose (hoặc mô tả component tương đương).

---

## 1. Design Tokens hiện tại (sẽ được thay thế)

### 1.1. Màu sắc — Light theme

| Token | Hex | Dùng cho |
|---|---|---|
| `primary` (Navy) | `#0F172A` | Nút chính, top bar, text đậm |
| `secondary` (Emerald) | `#10B981` | Accent, trạng thái thành công, CTA phụ |
| `background` | `#F8FAFC` | Nền màn hình |
| `surface` | `#FFFFFF` | Card, bottom sheet |
| `textPrimary` | `#0F172A` | Chữ chính |
| `textSecondary` | `#64748B` | Chữ phụ/label |
| `textMuted` | `#94A3B8` | Placeholder, meta |
| `border`/`outline` | `#E2E8F0` | Viền card, divider |
| `error` | `#EF4444` | Lỗi, số tiền âm |
| `errorLight` | `#FEE2E2` | Nền error container |
| `warning` | `#F59E0B` | Cảnh báo |
| `success` | `#10B981` | Thành công |
| `navySurface` | `#1E293B` | Card navy (balance card) |
| `navyLight` | `#334155` | Navy phụ |
| `emeraldLight` | `#34D399` | Emerald sáng |

### 1.2. Màu sắc — Dark theme

| Token | Hex |
|---|---|
| `primary` | `#34D399` (Emerald sáng — nút nổi trên nền tối) |
| `secondary` | `#38BDF8` (Sky blue) |
| `background` | `#0F172A` (Deep Navy) |
| `surface` | `#1E293B` |
| `surfaceVariant` | `#334155` (bubble chat, card phụ) |
| `onSurfaceVariant` | `#CBD5E1` |
| `error` | `#F87171` |
| `onBackground` | `#F8FAFC` / `onSurface` `#F1F5F9` |

### 1.3. Typography

- **Font chữ**: `Inter` (toàn bộ UI text) — weights Regular/Medium/SemiBold/Bold.
- **Font số**: `JetBrains Mono` + `fontFeatureSettings="tnum"` (tabular numbers) — **BẮT BUỘC** cho mọi dữ liệu số: số dư, tiền +/-, số tài khoản, lãi suất %, số tiền OTP, khoảng cách/thời gian. Style sẵn có:
  - `HeroBalance` 30sp Bold — số dư tổng
  - `HeadingNumber` 20sp Bold
  - `AmountMedium` 16sp Medium
  - `BodyNumber` 14sp
  - `MetaNumber` 12sp
- **Scale chữ Material3**: headlineLarge 28sp, titleLarge 20sp SemiBold, bodyLarge 16sp, bodyMedium 14sp, labelSmall 12sp Medium.
- Quy tắc: số tiền luôn format `1.500.000 ₫` (dấu chấm ngăn nghìn, hậu tố ₫).

### 1.4. Shape & Spacing

- Corner radius: `small=8dp`, `medium=12dp`, `large=16dp`, `xlarge=24dp` (RoundedCornerShape).
- Nhịp spacing theo Material 8dp; card padding 16dp; section gap 16–24dp.
- Touch target tối thiểu 48dp (bắt buộc cho accessibility/font-scale).

---

## 2. Component library dùng chung (`core/designsystem/component/`)

| Component | Mô tả / đặc điểm UI |
|---|---|
| `FinDBalanceCard` | Card tổng số dư — nền navy gradient, số tiền JetBrains Mono trắng lớn, icon ẩn/hiện (eye), nút nhanh |
| `FinDButton` | Button primary/secondary/outline, loading state (thay text bằng progress), disabled state |
| `FinDTextField` | Text field outlined, label floating, error text đỏ bên dưới, leading/trailing icon |
| `SixDigitOtpInput` | **6 ô OTP riêng biệt**, auto-advance, paste support, Haptic + shake animation 150ms khi sai |
| `FinDTopBar` | Top app bar: title + back arrow + action icons |
| `FinDBottomNavBar` | Bottom nav 4 tab (customer) — icon + label, badge optional |
| `FinDDataTable` | Bảng officer: sticky header, sort, truncation + tooltip, bulk checkbox chọn nhiều dòng |
| `FinDDialog` / `FinDToast` | Dialog xác nhận + Toast nổi (success xanh nhạt / error đỏ nhạt / warning vàng nhạt) |
| `FinDShimmer` / `FinDStateHandler` | **Skeleton loading** (shimmer gradient `#E2E8F0→#F8FAFC`), KHÔNG dùng Spinner; state handler cho Empty/Error kèm icon + nút retry |
| `FinDOfflineBanner` | Banner vàng/amber ngang đỉnh khi mất mạng |
| `FinDLogo` | Logo Fin.D (wordmark) |
| `OtpVerificationBottomSheet` | Bottom sheet chứa 6-ô OTP + đếm ngược resend 60s + nút xác nhận |
| `ChatTypingShimmerBubble` | Bubble "đang nhập" — 3 chấm shimmer thay spinner |

---

## 3. Cấu trúc Navigation

```
Splash → Login / ForgotPassword
        └─ CUSTOMER (4 tab bottom nav):
           Tab1 Trang chủ (dashboard + accounts)
           Tab2 Tiện ích (utilities grid)
           Tab3 Bản đồ chi nhánh (Google Maps)
           Tab4 AI Chatbot
           └─ các màn push: Transfer → Confirm → Receipt
                          AccountDetail ×3 → TxHistory → Deposit/Withdraw
                          eKYC Camera → FaceVerify → GatewayTopUp → PaymentResult
                          UtilityPayment → UtilityReceipt
                          Profile
        └─ OFFICER (scaffold riêng):
           Home/Dashboard → EkycQueue → InterestRates → CustomerForm/Edit
           EkycCamera (chế độ officer)
```

---

## 4. Inventory từng màn hình

### 4.1. Auth

- **SplashScreen**: logo Fin.D căn giữa trên nền brand, auto chuyển sau ~1.5s.
- **LoginScreen**: logo trên cùng, card form giữa màn — email + password (icon con mắt hiện/ẩn), nút "Đăng nhập" full-width, link "Quên mật khẩu?". Lỗi hiển thị text đỏ dưới field / toast.
- **ForgotPasswordScreen**: 1 field email + nút gửi; luôn báo thành công (bảo mật).

### 4.2. Customer — Tab 1 Trang chủ (`AccountDashboardScreen`)

- `FinDBalanceCard` navy gradient: tổng tài sản, số dư khả dụng (JetBrains Mono 30sp trắng), icon mắt ẩn/hiện, greeting tên khách.
- **3 thẻ tài khoản** xếp dọc, mỗi thẻ: loại (CHECKING/SAVING/MORTGAGE badge màu khác nhau), số tài khoản (mono), số dư, lãi suất (Saving/Mortgage), nút tắt — bấm vào → màn detail.
- Quick actions grid (icon + label): Chuyển tiền, Lịch sử GD, Nạp qua cổng, eKYC.
- Skeleton shimmer khi loading; OfflineBanner khi mất mạng.

### 4.3. Tài khoản chi tiết (`CheckingDetail` / `SavingDetail` / `MortgageDetail`)

- Header: loại TK + số TK + số dư lớn (mono).
- Checking: nút Nạp/Rút → `DepositWithdrawScreen`.
- Saving: hiển thị lãi suất %, kỳ hạn, số dư khả dụng.
- Mortgage: dư nợ gốc, lãi suất, kỳ hạn còn lại, **máy tính khoản trả góp** (FinancialCalculator) — slider/nhập liệu → trả góp tháng.

### 4.4. Chuyển tiền (`TransferScreen` → `TransferConfirmScreen` → `TransferReceiptScreen`)

- **TransferScreen**: chọn TK nguồn (dropdown/chips), nhập STK đích + tên (mock/autocomplete nội bộ), số tiền (field mono + nút mệnh giá nhanh), chọn ngân hàng liên kết nếu liên NH. Validate inline. Nút "Tiếp tục" → nếu ≥20tr sẽ chèn bước face verify.
- **TransferConfirmScreen**: tóm tắt phiếu (từ/đến/số tiền/**phí**/tổng trừ) + nút "Xác nhận" → mở OTP sheet.
- **OTP sheet**: 6 ô mono, đếm ngược resend, shake khi sai.
- **FaceVerify** (GD ≥20tr): camera full-screen, khung oval hướng dẫn, 3 bước liveness (chớp/mở miệng/quay), auto-capture.
- **TransferReceiptScreen**: biên lai thành công — mã GD, thời gian, số tiền mono lớn, trạng thái badge xanh; nút về home (xóa backstack).

### 4.5. Customer — Tab 2 Tiện ích (`UtilitiesHomeScreen`)

- Grid 2 cột icon+label cho **7 danh mục**: Điện thoại, Hóa đơn điện, Nước, Vé máy bay, Khách sạn, Vé phim, (Khác). Mỗi item card bo góc medium.

### 4.6. Thanh toán tiện ích (`UtilityPaymentScreen` → `UtilityReceiptScreen`)

- Form động theo category: SĐT/nhà mạng chips (topup), mã khách hàng (điện/nước — nút "Tra cứu" gọi bill inquiry), phim: chọn suất chiếu → **sơ đồ ghế** (ô ghế disable khi đã bán).
- OTP sheet dùng chung → confirm.
- **UtilityReceiptScreen**: biên lai/vé — mã biên lai mono, chi tiết (ghế, tnum, provider), nút "Về trang chủ".

### 4.7. Customer — Tab 3 Bản đồ (`BranchMapScreen`)

- Google Map full-screen: markers 6 chi nhánh (icon bank), polyline tuyến bộ tới CN gần nhất.
- Danh sách CN sắp xếp gần→xa (card nổi trên map): tên, địa chỉ, khoảng cách `850 m`/`1.25 km` (mono), giờ mở cửa, nút "Dẫn đường".
- Bottom sheet chi tiết CN khi tap marker; GPS denied → error state + fallback Q.1.

### 4.8. Customer — Tab 4 AI Chat (`AiChatScreen`)

- Header "Trợ lý Fin.D" + subtitle.
- Danh sách bubble: **User** = bong bóng primary bên phải; **Assistant** = surfaceVariant bên trái + icon bot.
- Typing: `ChatTypingShimmerBubble` 3 chấm.
- **Action buttons** dưới reply (nền primaryContainer, chữ ngắn "Mở Tiện ích", "Xem lịch sử"...) — deep link điều hướng.
- **Quick-reply chips** ngang (ẩn khi typing).
- Input bar: text field + nút gửi (icon), `ImeAction.Send`, nút mic optional.
- Tin lỗi: bubble đỏ nhạt + nút "Thử lại".

### 4.9. Payment Gateway (`GatewayTopUpScreen` → `PaymentResultScreen`)

- Form: số tiền (mono), chọn TK nguồn, **bảng phí hiển thị rõ** (phí + tổng), chọn cổng (VNPay/Stripe badge).
- OTP sheet → tạo phiên → auto-mở checkout URL https (sandbox bỏ qua).
- **PaymentResultScreen**: icon lớn SUCCESS/PENDING/FAILED (xanh/vàng/đỏ), chi tiết giao dịch mono, nút "Thử lại" / "Về trang chủ".

### 4.10. Officer (`OfficerHomeScreen` + các màn con)

- **OfficerHome**: dashboard — stats cards (khách hàng, GD hôm nay, eKYC pending), quick actions.
- **OfficerEkycQueueScreen**: `FinDDataTable` — sticky header, cột Khách hàng/CCCD/Ngày gửi/Trạng thái, bulk checkbox, truncation + tooltip, phân trang/scroll.
- **OfficerEkycCapture**: camera sau chụp mặt khách, preview + nút duyệt/từ chối.
- **OfficerInterestRateScreen**: form chỉnh lãi suất Saving (input % mono + preview số tiền lãi).
- **OfficerCustomerForm/Edit**: form khách hàng đầy đủ (họ tên, CCCD, SĐT, email, chọn loại TK mở).

### 4.11. Cross-cutting UI states

- **4 trạng thái bắt buộc mọi màn**: Loading = **Skeleton/Shimmer** (cấm Spinner), Empty = icon + text + gợi ý, Error = icon + message + nút Thử lại, Offline = banner + cached data.
- **Toast**: top/bottom nổi, màu theo loại, tự ẩn ~3s.
- **App lock**: overlay biometric/PIN khi mở lại app (`AppLockOverlay`, `BiometricUnlockManager`).

---

## 5. Gợi ý prompt gửi Gemini

```
Bạn là Product Designer + Android Compose expert. Redesign toàn bộ UI app ngân hàng
"Fin.D" (tiếng Việt) theo design language mới bên dưới, giữ nguyên:
- Toàn bộ màn hình & navigation đã liệt kê ở mục 4 (không thêm/bớt màn)
- Ràng buộc: Jetpack Compose Material3, Light + Dark mode, WCAG AA contrast,
  font-scale lớn không vỡ layout, touch target >= 48dp
- Quy tắc số: mọi số tiền/STK/lãi suất dùng font monospace tabular (JetBrains Mono
  hoặc tương đương), format 1.500.000 ₫
- Loading = skeleton shimmer (không spinner), 4 states Loading/Empty/Error/Offline
  bắt buộc mọi màn

Yêu cầu output cho mỗi màn hình:
1. ASCII wireframe/layout mô tả
2. Design tokens riêng của màn (nếu override theme)
3. Component mapping sang Material3/Compose
4. Micro-interaction (animation, transition) nếu có

[Chèn design language mới tại đây — vd: "Glassmorphism ngân hàng số, primary #6366F1...",
hoặc "giữ navy+emerald nhưng bo góc lớn hơn, card nổi..."]
```

---

## 6. File tham chiếu nhanh (nếu Gemini đọc được code)

- Theme/màu: `core/designsystem/theme/{Color,Type,Shape,Theme}.kt`
- Components: `core/designsystem/component/*.kt`
- Routes: `core/navigation/FinDRoutes.kt`
- Screens: `features/*/presentation/*Screen.kt` (25 màn, danh sách ở trên)
