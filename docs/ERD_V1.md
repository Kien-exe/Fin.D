# Fin.D — ERD v1 (Firestore)

> Thiết kế schema Firestore cho project `find-353a4` (package `com.haitech.find`).
> Tài liệu này là nguồn sự thật cho cả Android client (Dev A), Cloud Functions và Security Rules (Dev B).

## 1. Nguyên tắc chung

- **Tiền tệ**: mọi số dư / số tiền lưu dưới dạng `integer` (VND nguyên), **không** dùng `double`/`float` để tránh sai số dấu phẩy động. Field `balance` trên `accounts` chỉ được ghi bởi Cloud Functions (xem `firestore.rules`).
- **Khóa chính**: mỗi collection dùng `documentId` tự sinh trừ khi ghi chú khác; `accounts` dùng `accountNumber` làm documentId để tra cứu chuyển khoản.
- **Quan hệ**: Firestore không có FK cứng — quan hệ được duy trì bằng field tham chiếu (`ownerId`, `fromAccountId`...) và đảm bảo toàn vẹn bằng Cloud Functions + Security Rules.
- **Thời gian**: `createdAt` / `updatedAt` lưu `timestamp` (server timestamp khi ghi qua Functions/Admin SDK).
- **Đơn vị lãi suất**: `interestRatePercent` là `double` (ví dụ `5.5` = 5.5%/năm), chỉ áp dụng cho tài khoản `SAVING`.
- **File/ảnh**: dự án chạy Firebase gói Spark — **không dùng Cloud Storage** (tính phí). Mọi ảnh (eKYC chân dung) lưu dạng Base64 string ngay trong document Firestore; client phải resize/nén trước khi encode (doc limit 1MB).

## 2. Collections

### 2.1 `users/{uid}` — Hồ sơ người dùng (mirror của Firebase Auth)

| Field | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `fullName` | string | Họ tên đầy đủ |
| `email` | string | Trùng email đăng nhập Firebase Auth |
| `phone` | string | Số điện thoại |
| `role` | string enum | `CUSTOMER` \| `BANK_OFFICER` |
| `ekycStatus` | string enum | `UNVERIFIED` \| `PENDING` \| `VERIFIED` |
| `ekycFaceImageBase64` | string? | Ảnh chân dung eKYC **mã hóa Base64 lưu trực tiếp trong Firestore** — KHÔNG dùng Cloud Storage (dự án chạy gói Spark, Storage tính phí; ảnh phải resize/nén ~≤500KB trước khi encode vì giới hạn doc 1MB) |
| `ekycFaceImageUrl` | string? | (Legacy) URL ảnh trên Storage — giữ field để tương thích, không dùng nữa |
| `address` | string? | Địa chỉ (Customer) |
| `createdAt` | timestamp | |
| `updatedAt` | timestamp | |

**RBAC**: `role` chỉ được set lúc tạo bởi Admin SDK/Functions; client **không được** tự sửa `role`, `ekycStatus`.

### 2.2 `accounts/{accountNumber}` — Tài khoản ngân hàng

| Field | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `ownerId` | string | FK → `users/{uid}` |
| `accountNumber` | string | Trùng documentId, định dạng `xxx-xxx-xxxx` |
| `type` | string enum | `CHECKING` \| `SAVING` \| `MORTGAGE` |
| `balance` | integer (VND) | **Chỉ Functions ghi**; client read-only |
| `interestRatePercent` | double? | Chỉ `SAVING`; `%`/năm, cập nhật qua `UpdateSavingInterestRateUseCase` |
| `mortgagePaymentAmount` | integer? | Chỉ `MORTGAGE`; số tiền trả mỗi kỳ (VND) |
| `mortgageCycle` | string? | Chỉ `MORTGAGE`; `BI_WEEKLY` \| `MONTHLY` |
| `status` | string enum | `ACTIVE` \| `FROZEN` \| `CLOSED` |
| `createdAt` / `updatedAt` | timestamp | |

### 2.3 `transactions/{txId}` — Sổ giao dịch (append-only)

| Field | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `idempotencyKey` | string | UUID/phiên giao dịch — **unique**, chống double-spending |
| `type` | string enum | `DEPOSIT` \| `WITHDRAW` \| `INTERNAL_TRANSFER` \| `EXTERNAL_TRANSFER` \| `UTILITY_BILL` \| `PHONE_TOPUP` \| `BOOKING_ECOMMERCE` |
| `fromAccountId` | string? | FK → `accounts` (null với DEPOSIT) |
| `toAccountNumber` | string? | FK → `accounts` (null với WITHDRAW) |
| `amountVnd` | integer | Số tiền (VND) |
| `note` | string | Ghi chú người dùng |
| `otpVerified` | boolean | OTP đã xác thực qua Functions |
| `status` | string enum | `PENDING` \| `COMPLETED` \| `FAILED` |
| `createdAt` | timestamp | **Sort key** — composite index `(ownerId, createdAt DESC)` |

Client **chỉ đọc** collection này; mọi bản ghi do Cloud Functions `executeTransfer` ghi trong cùng Firestore transaction với cập nhật `balance`.

### 2.4 `branches/{branchId}` — Chi nhánh ATM/Chi nhánh

| Field | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `name` | string | Tên chi nhánh |
| `address` | string | Địa chỉ đầy đủ |
| `lat` | double | Vĩ độ (TP.HCM ~ 10.7–10.9) |
| `lng` | double | Kinh độ (TP.HCM ~ 106.6–106.8) |
| `phone` | string? | |
| `openingHours` | string? | VD: `08:00–17:00 T2–T6` |

Read public cho mọi user đã đăng nhập.

### 2.5 `interest_rates/{rateId}` — Bảng lãi suất niêm yết

| Field | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `accountType` | string enum | `SAVING` \| `CHECKING` \| `MORTGAGE` |
| `termMonths` | integer | Kỳ hạn (tháng); `0` = không kỳ hạn |
| `ratePercent` | double | Lãi suất `%`/năm |
| `effectiveFrom` | timestamp | Hiệu lực từ |
| `description` | string? | VD: "Lãi suất tiết kiệm không kỳ hạn" |

Read public; `UpdateSavingInterestRateUseCase` tham chiếu bảng này để đề xuất rate.

## 3. Sơ đồ ERD (Mermaid)

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : "owns (ownerId)"
    ACCOUNTS ||--o{ TRANSACTIONS : "fromAccountId"
    ACCOUNTS ||--o{ TRANSACTIONS : "toAccountNumber"
    INTEREST_RATES ||--o{ ACCOUNTS : "ratePercent (SAVING)"

    USERS {
        string uid PK
        string fullName
        string email
        string phone
        string role "CUSTOMER|BANK_OFFICER"
        string ekycStatus "UNVERIFIED|PENDING|VERIFIED"
        string ekycFaceImageUrl "nullable"
        timestamp createdAt
        timestamp updatedAt
    }
    ACCOUNTS {
        string accountNumber PK
        string ownerId FK
        string type "CHECKING|SAVING|MORTGAGE"
        int balance "VND, Functions-only write"
        double interestRatePercent "nullable, SAVING"
        int mortgagePaymentAmount "nullable, MORTGAGE"
        string mortgageCycle "nullable, BI_WEEKLY|MONTHLY"
        string status "ACTIVE|FROZEN|CLOSED"
        timestamp createdAt
        timestamp updatedAt
    }
    TRANSACTIONS {
        string txId PK
        string idempotencyKey "unique"
        string type
        string fromAccountId FK "nullable"
        string toAccountNumber FK "nullable"
        int amountVnd
        string status "PENDING|COMPLETED|FAILED"
        boolean otpVerified
        timestamp createdAt
    }
    BRANCHES {
        string branchId PK
        string name
        string address
        double lat
        double lng
        string phone
    }
    INTEREST_RATES {
        string rateId PK
        string accountType
        int termMonths
        double ratePercent
        timestamp effectiveFrom
    }
```

## 4. Storage (bổ sung)

```
ekyc/{userId}/face_{timestamp}.jpg   # ảnh chân dung eKYC
```

- Customer chỉ upload/đọc trong prefix `ekyc/{uid}` của chính mình.
- `BANK_OFFICER` được đọc mọi `ekyc/*` để duyệt; không được ghi/xóa.
- Content-type giới hạn `image/jpeg`, `image/png`; max 5MB.

## 5. Indexes

- `transactions`: composite `(ownerId ASC, createdAt DESC)` — phục vụ màn lịch sử giao dịch.
- Chi tiết: `firebase/firestore.indexes.json`.
