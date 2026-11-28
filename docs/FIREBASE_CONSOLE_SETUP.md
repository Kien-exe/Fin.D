# Hướng dẫn Setup Firebase Console — Fin.D (`find-353a4`)

> Tài liệu dành cho Dev B / admin project khi cần thao tác trực tiếp trên
> [Firebase Console](https://console.firebase.google.com) → project **`find-353a4`**.
> Mọi thứ có thể chạy bằng **Emulator** local (xem `README`/sprint doc) — tài liệu này
> dành cho môi trường **production/staging thật** hoặc khi cần kiểm tra trên Console.

---

## 1. Tạo / kiểm tra Firestore Database

1. Vào **Build → Firestore Database**.
2. Nếu chưa có database: **Create database** → chọn **Production mode** (đã có
   `firestore.rules` nên an toàn) → chọn location gần user nhất (vd: `asia-southeast1`
   cho TP.HCM, hoặc `nam5`/`eur3` tùy yêu cầu dữ liệu).
3. Nếu đã có database ở region khác — **không đổi được**, phải tạo project mới.
4. Collections sẽ tự sinh khi có document đầu tiên (seed script hoặc app ghi).

## 2. Deploy Security Rules & Indexes

Hai cách — chọn 1:

### Cách A — Firebase CLI (khuyên dùng, đồng bộ với repo)

```powershell
cd D:\fin.d\Fin.D\firebase
firebase deploy --only firestore:rules,firestore:indexes
```

Rules/indexes trong repo (`firestore.rules`, `firestore.indexes.json`) sẽ được
publish thẳng lên Console → tab **Rules** / **Indexes**.

### Cách B — Copy thủ công trên Console

1. **Firestore Database → Rules** → paste nội dung `firebase/firestore.rules` → **Publish**.
2. **Firestore Database → Indexes → Composite** → tạo index:

   | Collection | Field 1 | Field 2 | Query scope |
   |---|---|---|---|
   | `transactions` | `ownerId` ASC | `createdAt` DESC | Collection |

   (Tương đương `firebase/firestore.indexes.json`.)

## 3. Authentication — bật providers & tạo user mẫu

1. **Build → Authentication → Get started**.
2. Tab **Sign-in method** → Enable **Email/Password**.
3. Tab **Users → Add user** tạo thủ công (nếu không dùng seed script):

   | Email | Password | Ghi chú |
   |---|---|---|
   | `customer@find.vn` | `Customer@123` | Role CUSTOMER |
   | `officer@find.vn` | `Officer@123` | Role BANK_OFFICER |

4. **⚠️ Bắt buộc Custom Claims** — Security Rules v2 đọc `request.auth.token.role`:
   - Console **không gán được custom claims** → phải chạy script Node với
     `firebase-admin` + service account key, hoặc dùng Cloud Function.
   - Script mẫu (chạy local, trỏ project thật):

   ```powershell
   cd D:\fin.d\Fin.D\firebase
   # Tải service account key từ Console → Project settings → Service accounts
   $env:GOOGLE_APPLICATION_CREDENTIALS = "D:\path\to\serviceAccountKey.json"
   npx ts-node scripts/seed.ts   # upsertAuthUser đã gọi setCustomUserClaims
   ```

   > `seed.ts` hiện ép `FIRESTORE_EMULATOR_HOST`/`FIREBASE_AUTH_EMULATOR_HOST`.
   > Để chạy production cần sửa/xóa các dòng ép emulator đó trước.

## 4. Cloud Storage — rules cho ảnh eKYC

1. **Build → Storage → Get started** → chọn bucket (đã có
   `find-353a4.firebasestorage.app` theo `google-services.json`).
2. Tab **Rules** → paste `firebase/storage.rules` → **Publish**.
3. App upload ảnh vào path `ekyc/{userId}/...` — customer chỉ ghi trong prefix
   của mình, officer chỉ đọc.

## 5. Cloud Functions — deploy

```powershell
cd D:\fin.d\Fin.D\firebase
firebase deploy --only functions
```

- `functions/package.json` đã build sẵn (`npm run build` chạy trong predeploy).
- Lưu ý: deploy Functions thường yêu cầu project ở **Blaze (pay-as-you-go)** plan.
- Sau deploy kiểm tra tab **Functions** trên Console thấy: `healthCheck`,
  `executeTransfer`, `createCustomer`, `updateCustomerByOfficer`, `requestOtp`,
  `createCustomerAccount`.

## 6. Firestore Data — dữ liệu mẫu (nếu không dùng Emulator)

Collections cần có sẵn trên production:

| Collection | Nội dung |
|---|---|
| `users` | Mirror hồ sơ Auth (tạo qua `createCustomer` hoặc seed) |
| `accounts` | Tài khoản CHECKING/SAVING/MORTGAGE — **chỉ Functions ghi `balance`** |
| `transactions` | Append-only, ghi bởi `executeTransfer` |
| `branches` | 5 chi nhánh TP.HCM (có `lat`/`lng`) — xem `seed.ts` |
| `interest_rates` | Bảng lãi suất niêm yết — xem `seed.ts` |
| `audit_logs` | Ghi tự động bởi `createCustomer`/`updateCustomerByOfficer` |

## 7. Kiểm tra sau setup

- [ ] `firestore.rules` đã publish (tab Rules hiển thị đúng version mới)
- [ ] Index `transactions(ownerId, createdAt DESC)` ở trạng thái **Enabled**
- [ ] Authentication provider Email/Password = Enabled
- [ ] Custom claims `role` đã set cho cả 2 user test (verify bằng cách login app:
      officer vào được màn hình officer = claim OK)
- [ ] Storage rules published
- [ ] Functions deployed (hoặc đang chạy Emulator local)
- [ ] `google-services.json` trong `app/` khớp project `find-353a4`

---

## Tham chiếu file trong repo

```
firebase/
├── .firebaserc                 # project default = find-353a4
├── firebase.json               # emulator ports + rules/indexes/functions mapping
├── firestore.rules             # Security Rules v2 (RBAC + audit_logs)
├── firestore.indexes.json      # composite index transactions
├── storage.rules               # eKYC image rules
├── functions/src/              # Cloud Functions TypeScript
└── scripts/seed.ts             # seed Auth users + claims + Firestore data
```
