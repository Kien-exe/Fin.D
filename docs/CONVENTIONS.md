# Fin.D — Quy ước Phát triển (Conventions)

> Áp dụng cho cả Dev A & Dev B (Nhóm HAI-TECH). Mọi Pull Request vào `develop` phải tuân thủ tài liệu này.

## 1. Quy ước Đặt tên & Git Branching

| Hạng mục | Quy ước bắt buộc | Ví dụ chuẩn |
| :--- | :--- | :--- |
| **Tên nhánh Git** | `feature/<sprint>-<dev>-<mô-tả>`, `fix/<mô-tả>` | `feature/sprint2-devB-otp-transaction` |
| **Commit Message** | Conventional Commits (`feat`, `fix`, `chore`, `docs`, `refactor`) | `feat(account): add saving profit calculation` |
| **Tên Screen (Compose)** | `<Feature><Name>Screen.kt` | `TransferConfirmScreen.kt` |
| **Tên ViewModel** | `<Feature><Name>ViewModel.kt` | `TransferConfirmViewModel.kt` |
| **Tên Repository** | Interface: `<Feature>Repository`; Impl: `Firebase<Feature>RepositoryImpl` / `Fake<Feature>RepositoryImpl` | `AccountRepository` → `FakeAccountRepositoryImpl` |
| **Tên UseCase** | `<ĐộngTừ><ĐốiTượng>UseCase.kt` | `ExecuteTransferUseCase.kt` |

## 2. Git Branching Model

- `main`: nhánh ổn định, chỉ nhận merge từ `develop` khi phát hành.
- `develop`: nhánh tích hợp chung — mọi `feature/*` merge vào đây.
- `feature/<sprint>-<dev>-<mô-tả>`: nhánh làm việc của từng thành viên.
- `fix/<mô-tả>`: nhánh sửa lỗi.

Luồng làm việc: `feature/*` → Pull Request → review → merge vào `develop`.

## 3. Kiến trúc (Feature-First)

Mỗi feature tổ chức theo 3 tầng:

```text
features/<feature>/
├── presentation/   # Screen, ViewModel, UI state
├── domain/         # model, contract (interface repository), usecase
└── data/           # repository implementation (Firebase/Fake)
```

- UI **không** gọi trực tiếp Firebase/Payment SDK — phải đi qua `domain`.
- Hợp đồng tầng `domain/contract/` là nguồn sự thật dùng chung giữa Dev A & Dev B.

## 4. Kiểm tra chất lượng bắt buộc

```bash
./gradlew ktlintCheck detekt
```

- Phải **pass 100%** (đã bật fail-on-violation) trước khi mở Pull Request.
- Dùng `./gradlew ktlintFormat` để tự sửa lỗi định dạng.

## 5. Definition of Done (DoD)

DoD đầy đủ nằm trong [`.github/pull_request_template.md`](../.github/pull_request_template.md), tóm tắt:

1. **Kiến trúc & Code:** đúng Feature-First, pass `ktlintCheck detekt`, tiền tệ dùng `Money` (Long).
2. **UI/UX:** đủ 4 trạng thái (Loading Shimmer / Empty / Error / Happy Path), số liệu dùng `JetBrains Mono` + `tnum`, animation `150ms–250ms`.
3. **Bảo mật & Tài chính:** kiểm tra RBAC (`CUSTOMER` vs `BANK_OFFICER`), giao dịch qua 2FA (OTP) + `Firestore Transaction` + `idempotencyKey`.
