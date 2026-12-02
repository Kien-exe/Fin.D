# Fin.D — Bug Bash & Kiểm thử chéo RC1 (7 Hạng mục nghiệp vụ)

> Nhánh: `release/v1.0.0-rc1` | Tag: `v1.0.0-rc1`
> Dev A kiểm thử phần **Backend & Security** của Dev B; Dev B kiểm thử phần **UI/UX, 4 trạng thái DoD, JetBrains Mono (`tabular-nums`) và Skeleton Loading** của Dev A.
> Môi trường: `firebase emulators:start` + `npx ts-node firebase/scripts/seed.ts` (build `-PuseFirebaseEmulator=true`).

| # | Hạng mục nghiệp vụ | Dev A test phần Dev B (Backend & Security) | Dev B test phần Dev A (UI/UX & DoD) | Trạng thái |
| :--- | :--- | :--- | :--- | :---: |
| **1** | **Auth & RBAC (Customer / Officer)** | Đăng nhập Customer không thể gọi hàm Officer; `firestore.rules` chặn sửa `role`/`balance` trực tiếp. | Tách biệt `CustomerScaffold` & `OfficerScaffold`; Officer Data Table đủ **Sticky Header + Truncation/Tooltip + Bulk Checkbox**. | [ ] |
| **2** | **3 Loại Tài khoản (Checking, Saving, Mortgage)** | Nạp/Rút Checking dùng `Firestore Transaction` + OTP; cập nhật lãi suất Saving từ Officer phản ánh đúng. | Thẻ số dư có nút ẩn/hiện (`••••••`); mọi con số dùng `JetBrains Mono` (`tnum`); Skeleton Loading (không Spinner). | [ ] |
| **3** | **Chuyển tiền Nội bộ / Liên NH + 2FA OTP** | `initiateTransfer` chặn tự chuyển, vượt hạn mức `100tr/ngày`, thiếu số dư (gồm phí); `confirmTransfer` chống double-submit bằng `idempotencyKey`; Interbank `0000` rollback không trừ tiền. | 6 ô `SixDigitOtpInput` có Haptic + Shake 150ms khi sai; đếm ngược 60s khóa nút gửi lại; `TransferReceiptScreen` xóa backstack sạch. | [ ] |
| **4** | **eKYC (ML Kit + TFLite) & High-Value** | Chuyển ≥ 20 triệu bắt buộc `faceVerifyToken` (TTL 3 phút); ảnh nén Base64 < 250KB; người khác quét mặt bị từ chối. | CameraX khung oval + 3 bước Liveness; từ chối quyền Camera hiện Error State + nút cấp quyền; Officer quét mặt dùng camera sau. | [ ] |
| **5** | **Payment Gateway (VNPay / Stripe)** | Webhook/IPN cộng số dư nguyên tử + idempotent; xác thực OTP server-side trước khi tạo phiên. | Màn `GatewayTopUpScreen` hiện phí rõ ràng (`tnum`), chống double-tap; `PaymentResultScreen` xử lý đủ `SUCCESS`/`PENDING`/`FAILED`. | [ ] |
| **6** | **Utilities & Branch Map (Navigation)** | `payUtilityWithOtp` khóa ghế phim chống double-booking, chặn trả trùng hóa đơn `PAID`, whitelist nhà mạng; `getWalkingDirections` giấu API key + fallback mượt. | Bản đồ sắp xếp chi nhánh gần → xa, vẽ Polyline đi bộ + thời gian/khoảng cách (`tnum`); từ chối GPS hiện Error State + fallback Q.1. | [ ] |
| **7** | **AI Chatbot & Actionable Deep Links** | `chatWithAssistant` tổng hợp chi tiêu tháng thật, chặn prompt injection, fallback rule-based khi không có `GEMINI_API_KEY`; App Check & Crashlytics cấu hình đúng. | Bubble chat + `ChatTypingShimmerBubble` (không Spinner); Quick-Reply Chips; bấm Action Button mở đúng màn hình chức năng; Dark Mode & TalkBack đạt chuẩn. | [ ] |

## Cổng kiểm duyệt tự động

Chạy 1 lệnh trước mỗi commit `fix:` trên nhánh RC:

```powershell
.\scripts\verify_rc.ps1
```

Bao gồm: `ktlintCheck` + `detekt` + `testDebugUnitTest` + `assembleRelease` (hoặc `assembleDebug` nếu thiếu `keystore.properties`) + `functions build & vitest` + quét file nhạy cảm bị track trong Git.

## Quy tắc Feature Freeze

- Chỉ chấp nhận commit `fix:` (bug P0: crash/sai số dư — P1: lệch UI/lỗi luồng), `test:`, `docs:`.
- Không thêm tính năng mới kể từ khi cắt `release/v1.0.0-rc1`.
- Mọi commit `fix:` phải chạy lại `verify_rc.ps1` xanh 100% trước khi push.
