## Mô tả thay đổi

- **Branch:** `feature/<tên-ngắn>` -> `develop`
- **Thành viên:** [ ] Dev A  [ ] Dev B

## Checklist Definition of Done (Bắt buộc trước khi Merge)

### 1. Kiến trúc & Code

- [ ] Tuân thủ Feature-First (`presentation` / `domain` / `data`), UI không gọi trực tiếp Firebase/Payment SDK.
- [ ] Chạy pass `./gradlew ktlintCheck detekt`.
- [ ] Mọi dữ liệu tiền tệ dùng `Money` (`Long`), không dùng `Double`/`Float`.

### 2. UI/UX & 4 Trạng thái DoD (nếu có màn hình UI)

- [ ] **Loading State:** Dùng Shimmer Skeleton Loading (KHÔNG dùng `CircularProgressIndicator` toàn màn hình).
- [ ] **Empty State:** Có minh họa + nút CTA.
- [ ] **Error State:** Hiển thị lỗi cụ thể + nút "Thử lại".
- [ ] **Happy Path:** Đã test trên thiết bị/emulator Android.
- [ ] Toàn bộ số liệu dùng `JetBrains Mono` + `fontFeatureSettings = "tnum"`.
- [ ] Animation trong khoảng `150ms–250ms`; Input lỗi có Shake `150ms`; Button khóa chống double-tap.

### 3. Bảo mật & Tài chính (nếu đụng tới giao dịch/RBAC)

- [ ] Đã kiểm tra phân quyền `CUSTOMER` vs `BANK_OFFICER`.
- [ ] Giao dịch tài chính đi qua 2FA (OTP) + `Firestore Transaction` + `idempotencyKey`.
