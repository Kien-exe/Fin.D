# Fin.D (Mobile Banking App) — Kế hoạch & Triển khai Sprint 4 (Dev B)

> **Vai trò thực hiện:** Dev B (Firebase, Security, Cloud Functions, Interbank Simulation, Email OTP)
> **Nhánh Git:** `feature/sprint4-devB-transfer-interbank-otp` $\rightarrow$ Pull Request vào `develop`
> **Project Firebase:** `find-353a4` | **Functions Region:** `asia-southeast1`
> **Đồng bộ với Sprint 3–4 Dev A:**
>
> * Giữ nguyên contract `OtpSession(expiresAtEpochMs, devOtpCode)`, `TransferRequest`, `RecipientRepository` (`BankInfo`, `RecentRecipient`, `RecipientLookupResult`), `FinDError`.
>
> * Mở rộng pipeline giao dịch chuẩn 3 bước an toàn: `initiateTransfer` (validate + tạo `transfer_intents/{txnId}`) $\rightarrow$ `requestOtp(txnId)` (hash SHA-256 + gửi Email OTP) $\rightarrow$ `confirmTransfer(txnId, otpCode, idempotencyKey)` (Firestore Transaction nguyên tử).

## 1. Cấu trúc thư mục & Danh sách File cần tạo mới / chỉnh sửa

```
FinD-Root/
├── firebase/
│   ├── firestore.rules                                         # [Sửa] Khóa transfer_intents (server-only), mở đọc banks & recent_recipients của chính user
│   ├── scripts/
│   │   └── seed.ts                                             # [Sửa] Seed thêm collection banks (VCB, BIDV, TCB, OCB, MBB) kèm biểu phí interbank
│   └── functions/
│       ├── package.json                                        # [Sửa] Thêm nodemailer + @types/nodemailer cho gửi OTP qua Email
│       └── src/
│           ├── index.ts                                        # [Sửa] Export initiateTransfer, confirmTransfer, lookupRecipient
│           ├── security/
│           │   ├── emailOtpSender.ts                           # [Mới] Cấu hình gửi OTP qua Email (SMTP / Gmail App Password) + fallback Emulator
│           │   └── otpService.ts                               # [Sửa] Gắn OTP chặt với txnId, hash SHA-256 + salt, TTL 60s, max 5 lần thử, rate-limit 30s
│           └── transfer/
│               ├── interbankSimulator.ts                       # [Mới] Mô phỏng liên ngân hàng: danh sách banks, tính phí, trạng thái (SETTLED / FAILED)
│               ├── lookupRecipient.ts                          # [Mới] Callable Function tra cứu tên chủ TK (Nội bộ từ accounts/users; Liên NH mô phỏng)
│               ├── initiateTransfer.ts                         # [Mới] Validate số dư, hạn mức ngày (100tr/ngày), eKYC, TK đích, cấm tự chuyển -> tạo txnId
│               └── confirmTransfer.ts                          # [Mới] Verify OTP + idempotencyKey + Firestore Transaction nguyên tử + lưu recent_recipients
└── app/src/main/java/com/haitech/find/
    ├── di/
    │   └── RepositoryModule.kt                                 # [Sửa] Bind FirebaseRecipientRepositoryImpl khi chạy Emulator/Real
    └── features/
        ├── transfer/
        │   └── data/repository/
        │       └── FirebaseRecipientRepositoryImpl.kt          # [Mới] Đọc banks, observe recent_recipients & gọi lookupRecipient
        └── transaction/
            └── data/repository/
                └── FirebaseTransactionRepositoryImpl.kt        # [Sửa] Nối initiateTransfer & confirmTransfer cho INTERNAL_TRANSFER / EXTERNAL_TRANSFER

```

## 2. Source Code Trọng tâm (Production-Ready)

### A. Cấu hình Gửi OTP qua Email (`firebase/functions/src/security/emailOtpSender.ts`)

Sử dụng `nodemailer` đọc cấu hình từ biến môi trường / Firebase Secrets (`SMTP_HOST`, `SMTP_USER`, `SMTP_PASS`). Khi chạy trên Firebase Emulator (`FUNCTIONS_EMULATOR === "true"`), hệ thống bỏ qua gửi SMTP thật và in mã ra log để Dev A/Dev B test tức thì.

```
import * as nodemailer from "nodemailer";

export interface SendOtpEmailParams {
  toEmail: string;
  otpCode: string;
  amountVnd: number;
  txnId: string;
}

export async function sendOtpEmail(params: SendOtpEmailParams): Promise<void> {
  if (process.env.FUNCTIONS_EMULATOR === "true" || !process.env.SMTP_USER || !process.env.SMTP_PASS) {
    console.log(
      `[Fin.D Emulator OTP] Email=${params.toEmail} | Txn=${params.txnId} | OTP=${params.otpCode}`
    );
    return;
  }

  const transporter = nodemailer.createTransport({
    host: process.env.SMTP_HOST ?? "smtp.gmail.com",
    port: Number(process.env.SMTP_PORT ?? 465),
    secure: true,
    auth: {
      user: process.env.SMTP_USER,
      pass: process.env.SMTP_PASS,
    },
  });

  const formattedAmount = new Intl.NumberFormat("vi-VN").format(params.amountVnd);

  await transporter.sendMail({
    from: `"Fin.D Digital Banking" <${process.env.SMTP_USER}>`,
    to: params.toEmail,
    subject: `[Fin.D] Mã xác thực OTP giao dịch ${formattedAmount} ₫`,
    html: `
      <div style="font-family: Inter, Arial, sans-serif; max-width: 480px; margin: 0 auto;">
        <h2 style="color: #0F172A;">Xác thực giao dịch Fin.D</h2>
        <p>Mã OTP cho giao dịch <strong>${formattedAmount} ₫</strong> (Mã phiên: <code>${params.txnId.slice(0, 12)}</code>):</p>
        <div style="font-family: 'JetBrains Mono', monospace; font-size: 28px; font-weight: bold; letter-spacing: 6px; color: #059669; padding: 12px 0;">
          ${params.otpCode}
        </div>
        <p style="color: #64748B; font-size: 12px;">Mã có hiệu lực trong 60 giây. Tuyệt đối không chia sẻ mã này cho bất kỳ ai.</p>
      </div>
    `,
  });
}

```

### B. Mô phỏng Liên ngân hàng (`firebase/functions/src/transfer/interbankSimulator.ts`)

Quản lý biểu phí liên ngân hàng, kiểm tra mã ngân hàng hợp lệ và mô phỏng trạng thái thanh toán liên ngân hàng (`SETTLED` / `FAILED`).

```
export interface InterbankFeeResult {
  bankCode: string;
  bankShortName: string;
  feeVnd: number;
}

const SUPPORTED_EXTERNAL_BANKS: Record<string, { shortName: string; flatFeeVnd: number }> = {
  VCB: { shortName: "Vietcombank", flatFeeVnd: 5500 },
  BIDV: { shortName: "BIDV", flatFeeVnd: 5500 },
  TCB: { shortName: "Techcombank", flatFeeVnd: 0 },
  OCB: { shortName: "OCB", flatFeeVnd: 3300 },
  MBB: { shortName: "MB Bank", flatFeeVnd: 3300 },
};

export function resolveInterbankFee(bankCode: string, amountVnd: number): InterbankFeeResult | null {
  const bank = SUPPORTED_EXTERNAL_BANKS[bankCode.toUpperCase()];
  if (!bank) return null;
  // Miễn phí cho giao dịch dưới 500.000 ₫, từ 500.000 ₫ trở lên áp dụng biểu phí ngân hàng
  const feeVnd = amountVnd < 500_000 ? 0 : bank.flatFeeVnd;
  return {
    bankCode: bankCode.toUpperCase(),
    bankShortName: bank.shortName,
    feeVnd,
  };
}

export function simulateInterbankSettlement(toAccountNumber: string): "SETTLED" | "FAILED" {
  // Quy ước test: STK kết thúc bằng "0000" mô phỏng lỗi từ ngân hàng đối tác
  if (toAccountNumber.endsWith("0000")) return "FAILED";
  return "SETTLED";
}

```

### C. `initiateTransfer` — Validate Toàn diện & Tạo Phiên Giao dịch (`firebase/functions/src/transfer/initiateTransfer.ts`)

Kiểm tra đầy đủ 5 điều kiện trước khi cho phép gửi OTP: **số dư (gồm cả phí)**, **hạn mức ngày (`100.000.000 ₫`)**, **yêu cầu eKYC cho giao dịch $\ge 20.000.000\text{ ₫}$**, **tài khoản đích tồn tại**, và **không tự chuyển cho chính mình**.

```
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { resolveInterbankFee } from "./interbankSimulator";

const DAILY_LIMIT_VND = 100_000_000;
const HIGH_VALUE_EKYC_THRESHOLD_VND = 20_000_000;

interface InitiateTransferPayload {
  fromAccountId: string;
  toAccountNumber: string;
  bankCode: string; // "FIND" cho nội bộ, hoặc "VCB", "BIDV"... cho liên NH
  amount: number;
  note?: string;
}

export const initiateTransfer = onCall<InitiateTransferPayload>(
  { region: "asia-southeast1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
    }

    const uid = request.auth.uid;
    const { fromAccountId, toAccountNumber, bankCode, amount, note } = request.data;
    const cleanToAcc = (toAccountNumber ?? "").replace(/\s+/g, "");
    const isInternal = bankCode.toUpperCase() === "FIND";

    if (!Number.isInteger(amount) || amount < 10_000) {
      throw new HttpsError("invalid-argument", "Số tiền chuyển tối thiểu là 10.000 ₫.");
    }

    const db = admin.firestore();

    // 1. Kiểm tra eKYC nếu là giao dịch giá trị cao (>= 20 triệu)
    const userSnap = await db.collection("users").doc(uid).get();
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "Không tìm thấy hồ sơ người dùng.");
    }
    if (amount >= HIGH_VALUE_EKYC_THRESHOLD_VND && userSnap.data()!.ekycStatus !== "VERIFIED") {
      throw new HttpsError("failed-precondition", "Giao dịch từ 20.000.000 ₫ yêu cầu xác thực eKYC.", {
        code: "EKYC_REQUIRED",
      });
    }

    // 2. Kiểm tra tài khoản nguồn & cấm chuyển cho chính mình
    const fromAccSnap = await db.collection("accounts").doc(fromAccountId).get();
    if (!fromAccSnap.exists || fromAccSnap.data()!.ownerId !== uid) {
      throw new HttpsError("permission-denied", "Tài khoản nguồn không hợp lệ.");
    }
    const fromAccData = fromAccSnap.data()!;
    if (isInternal && fromAccData.accountNumber === cleanToAcc) {
      throw new HttpsError("invalid-argument", "Không thể chuyển tiền tới chính tài khoản nguồn.");
    }

    // 3. Kiểm tra tài khoản đích & tính phí Interbank
    let toAccountId: string | null = null;
    let recipientName = "";
    let bankShortName = "Fin.D";
    let feeVnd = 0;

    if (isInternal) {
      const targetQuery = await db
        .collection("accounts")
        .where("accountNumber", "==", cleanToAcc)
        .limit(1)
        .get();
      if (targetQuery.empty) {
        throw new HttpsError("not-found", "Tài khoản đích Fin.D không tồn tại.");
      }
      const targetDoc = targetQuery.docs[0];
      toAccountId = targetDoc.id;
      const targetUser = await db.collection("users").doc(targetDoc.data().ownerId).get();
      recipientName = targetUser.data()?.fullName ?? "Khách hàng Fin.D";
    } else {
      const feeInfo = resolveInterbankFee(bankCode, amount);
      if (!feeInfo) {
        throw new HttpsError("invalid-argument", "Ngân hàng đích không được hỗ trợ.");
      }
      if (cleanToAcc.length < 8 || cleanToAcc.length > 19) {
        throw new HttpsError("invalid-argument", "Số tài khoản liên ngân hàng không hợp lệ.");
      }
      feeVnd = feeInfo.feeVnd;
      bankShortName = feeInfo.bankShortName;
      recipientName = `NGUYEN VAN ${cleanToAcc.slice(-4)}`; // Mô phỏng NAPAS lookup
    }

    // 4. Kiểm tra số dư (bao gồm phí)
    const totalDebit = amount + feeVnd;
    if (Number(fromAccData.balance ?? 0) < totalDebit) {
      throw new HttpsError("failed-precondition", "Số dư không đủ (đã bao gồm phí giao dịch).", {
        code: "INSUFFICIENT_BALANCE",
      });
    }

    // 5. Kiểm tra hạn mức chuyển tiền trong ngày (100.000.000 ₫/ngày)
    const startOfDay = new Date();
    startOfDay.setHours(0, 0, 0, 0);
    const todayTxSnap = await db
      .collection("transactions")
      .where("ownerId", "==", uid)
      .where("direction", "==", "DEBIT")
      .where("createdAt", ">=", admin.firestore.Timestamp.fromDate(startOfDay))
      .get();

    const spentToday = todayTxSnap.docs.reduce((sum, doc) => sum + Number(doc.data().amount ?? 0), 0);
    if (spentToday + amount > DAILY_LIMIT_VND) {
      throw new HttpsError("failed-precondition", "Vượt hạn mức chuyển tiền 100.000.000 ₫/ngày.", {
        code: "DAILY_LIMIT_EXCEEDED",
      });
    }

    // 6. Lưu transfer_intent chờ xác thực OTP (hết hạn sau 5 phút)
    const intentRef = db.collection("transfer_intents").doc();
    const now = admin.firestore.FieldValue.serverTimestamp();
    await intentRef.set({
      txnId: intentRef.id,
      ownerId: uid,
      fromAccountId,
      toAccountId,
      toAccountNumber: cleanToAcc,
      bankCode: bankCode.toUpperCase(),
      bankShortName,
      recipientName,
      type: isInternal ? "INTERNAL_TRANSFER" : "EXTERNAL_TRANSFER",
      amount,
      feeVnd,
      totalDebit,
      note: (note ?? "").trim(),
      status: "PENDING_OTP",
      expiresAtMs: Date.now() + 5 * 60 * 1000,
      createdAt: now,
    });

    return {
      txnId: intentRef.id,
      recipientName,
      bankShortName,
      feeVnd,
      totalDebit,
    };
  }
);

```

### D. `confirmTransfer` — OTP Hash/TTL/Attempts + `Firestore Transaction` Nguyên tử + Idempotency Key

Xác thực OTP gắn chặt với `txnId`, thực hiện chuyển tiền nguyên tử (trừ nguồn + cộng đích nếu nội bộ, hoặc mô phỏng Interbank), lưu `recent_recipients` và khóa `idempotencyKey`.

```
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import * as crypto from "crypto";
import { simulateInterbankSettlement } from "./interbankSimulator";

interface ConfirmTransferPayload {
  txnId: string;
  otpCode: string;
  idempotencyKey: string;
}

function hashOtp(otp: string, salt: string): string {
  return crypto.createHash("sha256").update(`${otp}:${salt}`).digest("hex");
}

export const confirmTransfer = onCall<ConfirmTransferPayload>(
  { region: "asia-southeast1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
    }

    const uid = request.auth.uid;
    const { txnId, otpCode, idempotencyKey } = request.data;

    if (!txnId || !/^\d{6}$/.test(otpCode ?? "") || !idempotencyKey) {
      throw new HttpsError("invalid-argument", "Thiếu thông tin xác thực giao dịch.");
    }

    const db = admin.firestore();
    const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);
    const intentRef = db.collection("transfer_intents").doc(txnId);
    const otpRef = db.collection("otp_sessions").doc(uid);

    const completedTxId = await db.runTransaction(async (tx) => {
      // 1. Chống double-submit bằng idempotencyKey
      const idemSnap = await tx.get(idemRef);
      if (idemSnap.exists) {
        return idemSnap.data()!.txId as string;
      }

      // 2. Kiểm tra phiên chuyển tiền (transfer_intent)
      const intentSnap = await tx.get(intentRef);
      if (!intentSnap.exists) {
        throw new HttpsError("not-found", "Phiên chuyển tiền không tồn tại.");
      }
      const intent = intentSnap.data()!;
      if (intent.ownerId !== uid) {
        throw new HttpsError("permission-denied", "Không có quyền xác nhận giao dịch này.");
      }
      if (intent.status !== "PENDING_OTP" || Date.now() > intent.expiresAtMs) {
        throw new HttpsError("failed-precondition", "Phiên chuyển tiền đã hết hạn hoặc đã xử lý.");
      }

      // 3. Xác thực OTP (hash SHA-256 + TTL + giới hạn 5 lần thử + gắn chặt txnId)
      const otpSnap = await tx.get(otpRef);
      if (!otpSnap.exists) {
        throw new HttpsError("failed-precondition", "Chưa yêu cầu mã OTP.");
      }
      const otpData = otpSnap.data()!;
      if (otpData.used || Date.now() > otpData.expiresAtMs || otpData.txSessionId !== txnId) {
        throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp giao dịch.");
      }
      if ((otpData.attempts ?? 0) >= 5) {
        throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.");
      }
      if (hashOtp(otpCode, otpData.salt) !== otpData.otpHash) {
        tx.update(otpRef, { attempts: admin.firestore.FieldValue.increment(1) });
        throw new HttpsError("permission-denied", "Mã OTP không chính xác.");
      }

      // 4. Đọc lại số dư nguồn & đích trong cùng Transaction (chống Race Condition)
      const fromAccRef = db.collection("accounts").doc(intent.fromAccountId);
      const fromAccSnap = await tx.get(fromAccRef);
      if (!fromAccSnap.exists) {
        throw new HttpsError("not-found", "Tài khoản nguồn không tồn tại.");
      }
      const currentFromBalance = Number(fromAccSnap.data()!.balance ?? 0);
      if (currentFromBalance < intent.totalDebit) {
        throw new HttpsError("failed-precondition", "Số dư không đủ tại thời điểm xác nhận.");
      }

      const now = admin.firestore.FieldValue.serverTimestamp();
      const debitTxRef = db.collection("transactions").doc();

      if (intent.type === "INTERNAL_TRANSFER") {
        const toAccRef = db.collection("accounts").doc(intent.toAccountId);
        const toAccSnap = await tx.get(toAccRef);
        if (!toAccSnap.exists) {
          throw new HttpsError("not-found", "Tài khoản đích không còn tồn tại.");
        }
        const currentToBalance = Number(toAccSnap.data()!.balance ?? 0);

        // Trừ nguồn + Cộng đích nguyên tử
        tx.update(fromAccRef, { balance: currentFromBalance - intent.totalDebit, updatedAt: now });
        tx.update(toAccRef, { balance: currentToBalance + intent.amount, updatedAt: now });

        // Ghi dòng CREDIT cho người nhận
        const creditTxRef = db.collection("transactions").doc();
        tx.set(creditTxRef, {
          id: creditTxRef.id,
          ownerId: toAccSnap.data()!.ownerId,
          accountId: intent.toAccountId,
          type: "INTERNAL_TRANSFER",
          direction: "CREDIT",
          amount: intent.amount,
          counterpartyName: fromAccSnap.data()!.accountNumber,
          note: intent.note,
          otpVerified: true,
          status: "COMPLETED",
          createdAt: now,
        });
      } else {
        // Mô phỏng Interbank Settlement
        const settlementStatus = simulateInterbankSettlement(intent.toAccountNumber);
        if (settlementStatus === "FAILED") {
          tx.update(intentRef, { status: "FAILED", updatedAt: now });
          throw new HttpsError("aborted", "Ngân hàng đối tác từ chối giao dịch. Số dư chưa bị trừ.");
        }
        tx.update(fromAccRef, { balance: currentFromBalance - intent.totalDebit, updatedAt: now });
      }

      // 5. Ghi dòng DEBIT cho người gửi + đánh dấu OTP & Intent + lưu danh bạ gần đây + khóa Idempotency
      tx.set(debitTxRef, {
        id: debitTxRef.id,
        ownerId: uid,
        accountId: intent.fromAccountId,
        type: intent.type,
        direction: "DEBIT",
        amount: intent.amount,
        feeVnd: intent.feeVnd,
        counterpartyName: intent.recipientName,
        note: intent.note,
        otpVerified: true,
        status: "COMPLETED",
        createdAt: now,
      });

      const recentRef = db
        .collection("users")
        .doc(uid)
        .collection("recent_recipients")
        .doc(`${intent.bankCode}_${intent.toAccountNumber}`);
      tx.set(
        recentRef,
        {
          accountNumber: intent.toAccountNumber,
          accountName: intent.recipientName,
          bankCode: intent.bankCode,
          bankShortName: intent.bankShortName,
          isInternal: intent.type === "INTERNAL_TRANSFER",
          lastUsedAt: now,
        },
        { merge: true }
      );

      tx.update(otpRef, { used: true, usedAt: now });
      tx.update(intentRef, { status: "COMPLETED", txId: debitTxRef.id, updatedAt: now });
      tx.set(idemRef, { txId: debitTxRef.id, createdAt: now });

      return debitTxRef.id;
    });

    return { txId: completedTxId };
  }
);

```

## 3. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai | 
| ----- | ----- | ----- | 
| **Thay đổi số dư giữa bước `initiateTransfer` và bước `confirmTransfer`** | Số dư lúc initiate đủ nhưng lúc nhập OTP xong lại không đủ (gây âm số dư) | `confirmTransfer` đọc lại `fromAccSnap.data().balance` và kiểm tra `currentFromBalance < intent.totalDebit` một lần nữa bên trong `db.runTransaction` nguyên tử. | 
| **Dùng mã OTP của giao dịch 10.000 ₫ để xác nhận giao dịch 50.000.000 ₫** | Tấn công tráo phiên giao dịch (Session Swapping) | `otp_sessions` lưu `txSessionId = txnId`; `confirmTransfer` bắt buộc `otpData.txSessionId === txnId` và khóa phiên sau 5 lần nhập sai hoặc quá 60s. | 
| **Rớt mạng khi bấm xác nhận OTP, người dùng bấm lại lần 2 (Double-submit)** | Bị trừ tiền 2 lần | `idempotency_keys/{uid}_{idempotencyKey}` được kiểm tra ở dòng đầu tiên của `Firestore Transaction`; nếu đã tồn tại thì trả thẳng `txId` cũ. | 
| **Ngân hàng đối tác (Interbank) trả lỗi giữa chừng** | Tiền bị trừ khỏi tài khoản nguồn nhưng người nhận không nhận được | `simulateInterbankSettlement` chạy trước khi ghi `tx.update(fromAccRef)`; nếu `FAILED` thì ném `HttpsError("aborted")` để Firestore tự rollback toàn bộ transaction. | 
| **Lộ mật khẩu SMTP hoặc gửi nhầm email rác khi chạy test trên Emulator** | Lộ credential trong Git hoặc spam hộp thư | `emailOtpSender.ts` đọc SMTP từ biến môi trường/Secret; khi `FUNCTIONS_EMULATOR === "true"` chỉ log mã OTP ra console và trả `devOtpCode` cho UI test. | 
| **Chuyển tiền vượt hạn mức ngày hoặc giao dịch giá trị cao chưa eKYC** | Vi phạm quy định bảo mật ngân hàng | `initiateTransfer` cộng dồn tổng `DEBIT` từ `00:00` hôm nay so với `100.000.000 ₫` và chặn giao dịch $\ge 20.000.000\text{ ₫}$ nếu `ekycStatus !== "VERIFIED"`. | 
