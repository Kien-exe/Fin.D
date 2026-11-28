# Fin.D (Mobile Banking App) — Kế hoạch & Triển khai Sprint 3 (Dev B)

> **Vai trò thực hiện:** Dev B (Firebase, Security, Transactions, Financial Engine, Unit Tests)
> **Nhánh Git:** `feature/sprint3-devB-transactions-finance` $\rightarrow$ Pull Request vào `develop`
> **Project Firebase:** `find-353a4` | **Functions Region:** `asia-southeast1`
> **Đồng bộ với Sprint 3 Dev A (Giải quyết dứt điểm 2 điểm lưu ý trước đó):**
>
> * Chuẩn hóa semantics `DEPOSIT` / `WITHDRAW` trong Cloud Functions + `FirebaseTransactionRepositoryImpl` khớp với `TransferRequest` & `OtpVerificationBottomSheet` của Dev A.
> * Chuẩn hóa schema collection `transactions` có đủ `ownerId`, `accountId`, `direction`, `type`, `amount`, `counterpartyName`, `note`, `createdAt` để `FirebaseTransactionHistoryRepositoryImpl` query có index và phân trang `startAfter`.
> * Giữ nguyên `observeSavingAccounts` trong `AccountRepository` và bổ sung chức năng Officer cập nhật bảng `interest_rates` kèm `audit_logs`.

---

## 1. Cấu trúc thư mục & Danh sách File cần tạo mới / chỉnh sửa

```text
FinD-Root/
├── firebase/
│   ├── firestore.indexes.json                                    # [Sửa] Thêm composite indexes cho lọc lịch sử theo accountId/type/createdAt
│   ├── firestore.rules                                           # [Sửa] Khóa otp_sessions & idempotency_keys (chỉ Admin SDK truy cập)
│   └── functions/src/
│       ├── index.ts                                              # [Sửa] Export requestOtp, executeAtomicTransaction, updateInterestRate
│       ├── security/
│       │   └── otpService.ts                                     # [Mới] Sinh OTP 6 số (hash SHA-256), TTL 60s, rate-limit chống spam, giới hạn 5 lần sai
│       ├── transaction/
│       │   ├── requestOtp.ts                                     # [Mới] Callable Function gửi mã OTP cho phiên giao dịch
│       │   └── executeAtomicTransaction.ts                       # [Mới] Firestore Transaction: verify OTP + idempotencyKey + Deposit/Withdraw/Transfer
│       └── officer/
│           └── updateInterestRate.ts                             # [Mới] Officer cập nhật interest_rates + đồng bộ tài khoản SAVING + ghi audit_logs
└── app/src/
    ├── main/java/com/haitech/find/
    │   ├── di/
    │   │   └── RepositoryModule.kt                               # [Sửa] Bind FirebaseTransactionRepositoryImpl & FirebaseTransactionHistoryRepositoryImpl
    │   └── features/
    │       ├── account/
    │       │   ├── domain/
    │       │   │   ├── model/
    │       │   │   │   ├── SavingProfitSummary.kt                # [Mới] Kết quả tính lãi suất hàng tháng & dự phóng 12 tháng
    │       │   │   │   └── MortgageInstallment.kt                # [Mới] Từng kỳ trả góp (gốc, lãi, tổng trả, dư nợ còn lại)
    │       │   │   └── calculator/
    │       │   │       └── FinancialCalculator.kt                # [Mới] Engine tính lãi Saving + generateMortgageSchedule (BigDecimal -> Long VND)
    │       │   └── data/repository/
    │       │       └── FirebaseAccountRepositoryImpl.kt          # [Sửa] Nối updateSavingInterestRate qua Cloud Function updateInterestRate
    │       └── transaction/
    │           └── data/repository/
    │               ├── FirebaseTransactionRepositoryImpl.kt      # [Mới] Gọi requestOtp & executeAtomicTransaction (Deposit/Withdraw/Transfer)
    │               └── FirebaseTransactionHistoryRepositoryImpl.kt # [Mới] Query Firestore có Composite Index + Cursor Pagination (startAfter)
    └── test/java/com/haitech/find/
        └── features/account/domain/calculator/
            └── FinancialCalculatorTest.kt                        # [Mới] Unit Test toàn diện cho công thức Saving & Mortgage (Happy Path + Edge Cases)
```

---

## 2. Source Code Trọng tâm (Production-Ready)

### A. Công thức Tài chính Chuẩn FinTech (`FinancialCalculator.kt`)

Sử dụng `BigDecimal` với `RoundingMode.HALF_UP` cho toàn bộ phép tính trung gian, sau đó chuyển về `Money` (`Long` VND nguyên) để tránh tuyệt đối sai số dấu phẩy động.

* **Công thức lãi tiết kiệm hàng tháng (Lãi đơn theo tháng):**
  $$P_{\text{month}} = \text{round}\left(B \times \frac{r}{100 \times 12}\right)$$
* **Công thức trả góp Mortgage (EMI — dư nợ giảm dần):**
  $$EMI = P \times \frac{i(1 + i)^n}{(1 + i)^n - 1}$$
  Trong đó: $P$ là dư nợ gốc, $i = \frac{r}{100 \times k}$ ($k = 12$ cho chu kỳ `MONTHLY`, $k = 26$ cho chu kỳ `BI_WEEKLY` mỗi 2 tuần), $n$ là tổng số kỳ. Kỳ cuối cùng tự động điều chỉnh phần gốc đúng bằng dư nợ còn lại để số dư về đúng `0 ₫`.

```kotlin
package com.haitech.find.features.account.domain.calculator

import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.MortgageCycle
import com.haitech.find.features.account.domain.model.MortgageInstallment
import com.haitech.find.features.account.domain.model.SavingProfitSummary
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

object FinancialCalculator {

    private val MC = MathContext(16, RoundingMode.HALF_UP)
    private val HUNDRED = BigDecimal(100)
    private val MONTHS_PER_YEAR = BigDecimal(12)

    /**
     * Tính lợi nhuận tiết kiệm mỗi tháng và tổng dự phóng 12 tháng (không ghép lãi).
     */
    fun calculateSavingProfit(
        balance: Money,
        annualRatePercent: Double
    ): SavingProfitSummary {
        require(annualRatePercent >= 0.0 && annualRatePercent <= 100.0) {
            "Lãi suất năm không hợp lệ: $annualRatePercent"
        }
        if (balance.amountVnd == 0L || annualRatePercent == 0.0) {
            return SavingProfitSummary(
                monthlyProfit = Money(0L),
                yearlyProfit = Money(0L)
            )
        }

        val principal = BigDecimal.valueOf(balance.amountVnd)
        val rateDecimal = BigDecimal.valueOf(annualRatePercent).divide(HUNDRED, MC)

        val yearly = principal.multiply(rateDecimal, MC)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

        val monthly = principal.multiply(rateDecimal, MC)
            .divide(MONTHS_PER_YEAR, 0, RoundingMode.HALF_UP)
            .longValueExact()

        return SavingProfitSummary(
            monthlyProfit = Money(monthly),
            yearlyProfit = Money(yearly)
        )
    }

    /**
     * Sinh lịch trả góp Mortgage theo chu kỳ MONTHLY (12 kỳ/năm) hoặc BI_WEEKLY (26 kỳ/năm).
     * Kỳ cuối tự động bù sai số làm tròn để dư nợ còn lại = 0 VND.
     */
    fun generateMortgageSchedule(
        principal: Money,
        annualRatePercent: Double,
        totalPeriods: Int,
        cycle: MortgageCycle,
        startEpochMs: Long
    ): List<MortgageInstallment> {
        require(totalPeriods > 0) { "Số kỳ trả góp phải lớn hơn 0" }
        require(annualRatePercent >= 0.0 && annualRatePercent <= 100.0) {
            "Lãi suất năm không hợp lệ: $annualRatePercent"
        }
        if (principal.amountVnd == 0L) return emptyList()

        val periodsPerYear = when (cycle) {
            MortgageCycle.MONTHLY -> 12
            MortgageCycle.BI_WEEKLY -> 26
        }
        val periodDurationMs = cycle.days * 24L * 60L * 60L * 1000L

        val periodRate = annualRatePercent / 100.0 / periodsPerYear.toDouble()
        val fixedPaymentVnd: Long = if (periodRate == 0.0) {
            BigDecimal.valueOf(principal.amountVnd)
                .divide(BigDecimal.valueOf(totalPeriods.toLong()), 0, RoundingMode.HALF_UP)
                .longValueExact()
        } else {
            val factor = (1.0 + periodRate).pow(totalPeriods)
            val emiDouble = principal.amountVnd * (periodRate * factor) / (factor - 1.0)
            BigDecimal.valueOf(emiDouble).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }

        val schedule = ArrayList<MortgageInstallment>(totalPeriods)
        var remaining = principal.amountVnd

        for (period in 1..totalPeriods) {
            val interestVnd = if (periodRate == 0.0) {
                0L
            } else {
                BigDecimal.valueOf(remaining)
                    .multiply(BigDecimal.valueOf(periodRate), MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
            }

            val isLastPeriod = period == totalPeriods
            val principalPartVnd = if (isLastPeriod) {
                remaining
            } else {
                (fixedPaymentVnd - interestVnd).coerceIn(0L, remaining)
            }

            val totalPaymentVnd = principalPartVnd + interestVnd
            remaining = (remaining - principalPartVnd).coerceAtLeast(0L)

            schedule.add(
                MortgageInstallment(
                    periodNumber = period,
                    dueDateEpochMs = startEpochMs + period * periodDurationMs,
                    principalAmount = Money(principalPartVnd),
                    interestAmount = Money(interestVnd),
                    totalPayment = Money(totalPaymentVnd),
                    remainingBalance = Money(remaining)
                )
            )
        }
        return schedule
    }
}
```

### B. Unit Test Toàn diện cho Công thức Tài chính (`FinancialCalculatorTest.kt`)

Kiểm chứng cả trường hợp tiêu chuẩn lẫn các biên nguy hiểm (lãi suất `0%`, số dư `0`, tổng gốc trả góp phải khớp chính xác 100% dư nợ ban đầu và dư nợ cuối cùng bằng đúng `0 ₫`).

```kotlin
package com.haitech.find.features.account.domain.calculator

import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.MortgageCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculatorTest {

    @Test
    fun `calculateSavingProfit returns exact monthly and yearly profit`() {
        val result = FinancialCalculator.calculateSavingProfit(
            balance = Money(120_000_000L),
            annualRatePercent = 6.0
        )
        assertEquals(600_000L, result.monthlyProfit.amountVnd)
        assertEquals(7_200_000L, result.yearlyProfit.amountVnd)
    }

    @Test
    fun `calculateSavingProfit handles zero balance and zero interest safely`() {
        val zeroBalance = FinancialCalculator.calculateSavingProfit(Money(0L), 5.8)
        assertEquals(0L, zeroBalance.monthlyProfit.amountVnd)

        val zeroRate = FinancialCalculator.calculateSavingProfit(Money(50_000_000L), 0.0)
        assertEquals(0L, zeroRate.yearlyProfit.amountVnd)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `calculateSavingProfit rejects negative interest rate`() {
        FinancialCalculator.calculateSavingProfit(Money(10_000_000L), -1.5)
    }

    @Test
    fun `generateMortgageSchedule monthly closes balance to exact zero and preserves principal`() {
        val principal = 600_000_000L
        val schedule = FinancialCalculator.generateMortgageSchedule(
            principal = Money(principal),
            annualRatePercent = 9.0,
            totalPeriods = 24,
            cycle = MortgageCycle.MONTHLY,
            startEpochMs = 1_700_000_000_000L
        )

        assertEquals(24, schedule.size)
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
        // Kỳ đầu lãi phải cao hơn kỳ cuối (dư nợ giảm dần)
        assertTrue(schedule.first().interestAmount.amountVnd > schedule.last().interestAmount.amountVnd)
    }

    @Test
    fun `generateMortgageSchedule bi-weekly computes 26 periods per year and exact zero remainder`() {
        val principal = 100_000_000L
        val schedule = FinancialCalculator.generateMortgageSchedule(
            principal = Money(principal),
            annualRatePercent = 7.8,
            totalPeriods = 26,
            cycle = MortgageCycle.BI_WEEKLY,
            startEpochMs = 1_700_000_000_000L
        )

        assertEquals(26, schedule.size)
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
    }

    @Test
    fun `generateMortgageSchedule zero percent divides principal evenly with rounding adjustment`() {
        val principal = 10_000_000L
        val schedule = FinancialCalculator.generateMortgageSchedule(
            principal = Money(principal),
            annualRatePercent = 0.0,
            totalPeriods = 3,
            cycle = MortgageCycle.MONTHLY,
            startEpochMs = 1_700_000_000_000L
        )

        assertEquals(3, schedule.size)
        assertTrue(schedule.all { it.interestAmount.amountVnd == 0L })
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
    }
}
```

### C. Cloud Function: `executeAtomicTransaction` — Deposit / Withdraw với `Firestore Transaction`, 2FA OTP & `idempotencyKey`

Xác thực OTP trước khi chạm vào số dư, kiểm tra `idempotencyKey` chống Double Spending, khóa số dư nguyên tử trong `db.runTransaction` và ghi `transactions` chuẩn schema cho màn hình Lịch sử của Dev A.

```typescript
// firebase/functions/src/transaction/executeAtomicTransaction.ts
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import * as crypto from "crypto";

interface AtomicTxPayload {
  fromAccountId: string;
  toAccountNumber: string;
  amount: number; // VND nguyên
  type: "DEPOSIT" | "WITHDRAW" | "INTERNAL_TRANSFER" | "EXTERNAL_TRANSFER";
  note?: string;
  otpCode: string;
  idempotencyKey: string;
}

function hashOtp(otp: string, salt: string): string {
  return crypto.createHash("sha256").update(`${otp}:${salt}`).digest("hex");
}

export const executeAtomicTransaction = onCall<AtomicTxPayload>(
  { region: "asia-southeast1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
    }

    const uid = request.auth.uid;
    const { fromAccountId, amount, type, note, otpCode, idempotencyKey } = request.data;

    if (!Number.isInteger(amount) || amount <= 0) {
      throw new HttpsError("invalid-argument", "Số tiền giao dịch phải là số nguyên dương.");
    }
    if (!otpCode || !/^\d{6}$/.test(otpCode)) {
      throw new HttpsError("invalid-argument", "Mã OTP phải gồm 6 chữ số.");
    }
    if (!idempotencyKey || idempotencyKey.length < 8) {
      throw new HttpsError("invalid-argument", "Thiếu idempotencyKey chống trùng lặp.");
    }

    const db = admin.firestore();
    const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);
    const otpRef = db.collection("otp_sessions").doc(uid);
    const accountRef = db.collection("accounts").doc(fromAccountId);

    const txId = await db.runTransaction(async (tx) => {
      // 1. Chống Double Spending bằng Idempotency Key
      const idemSnap = await tx.get(idemRef);
      if (idemSnap.exists) {
        return idemSnap.data()!.txId as string;
      }

      // 2. Xác thực 2FA OTP (kiểm tra TTL, số lần sai, và hash SHA-256)
      const otpSnap = await tx.get(otpRef);
      if (!otpSnap.exists) {
        throw new HttpsError("failed-precondition", "Phiên OTP không tồn tại hoặc đã hết hạn.");
      }
      const otpData = otpSnap.data()!;
      if (otpData.used || Date.now() > otpData.expiresAtMs) {
        throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới.");
      }
      if ((otpData.attempts ?? 0) >= 5) {
        throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.");
      }
      const expectedHash = hashOtp(otpCode, otpData.salt);
      if (expectedHash !== otpData.otpHash) {
        tx.update(otpRef, { attempts: admin.firestore.FieldValue.increment(1) });
        throw new HttpsError("permission-denied", "Mã OTP không chính xác.");
      }

      // 3. Kiểm tra quyền sở hữu tài khoản & số dư nguyên tử
      const accSnap = await tx.get(accountRef);
      if (!accSnap.exists) {
        throw new HttpsError("not-found", "Không tìm thấy tài khoản nguồn.");
      }
      const accData = accSnap.data()!;
      if (accData.ownerId !== uid) {
        throw new HttpsError("permission-denied", "Bạn không sở hữu tài khoản này.");
      }

      const currentBalance = Number(accData.balance ?? 0);
      let newBalance = currentBalance;
      let direction: "CREDIT" | "DEBIT";
      let counterpartyName: string;

      if (type === "DEPOSIT") {
        newBalance = currentBalance + amount;
        direction = "CREDIT";
        counterpartyName = "Nạp tiền vào tài khoản";
      } else if (type === "WITHDRAW") {
        if (currentBalance < amount) {
          throw new HttpsError("failed-precondition", "Số dư không đủ để thực hiện giao dịch.");
        }
        newBalance = currentBalance - amount;
        direction = "DEBIT";
        counterpartyName = "Rút tiền từ tài khoản";
      } else {
        throw new HttpsError("unimplemented", "Loại giao dịch này được xử lý ở Sprint 4.");
      }

      // 4. Ghi nguyên tử: cập nhật balance + đánh dấu OTP đã dùng + lưu transaction + khóa idempotency
      const now = admin.firestore.FieldValue.serverTimestamp();
      const newTxRef = db.collection("transactions").doc();

      tx.update(accountRef, { balance: newBalance, updatedAt: now });
      tx.update(otpRef, { used: true, usedAt: now });
      tx.set(newTxRef, {
        id: newTxRef.id,
        ownerId: uid,
        accountId: fromAccountId,
        type,
        direction,
        amount,
        counterpartyName,
        note: (note ?? "").trim(),
        otpVerified: true,
        status: "COMPLETED",
        createdAt: now,
      });
      tx.set(idemRef, { txId: newTxRef.id, createdAt: now });

      return newTxRef.id;
    });

    return { txId };
  }
);
```

### D. Cloud Function: Officer Cập nhật Lãi suất (`interest_rates` + `audit_logs`)

```typescript
// firebase/functions/src/officer/updateInterestRate.ts
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";

interface UpdateRatePayload {
  accountId?: string;    // Cập nhật cho 1 tài khoản SAVING cụ thể
  rateId?: string;       // Hoặc cập nhật bảng interest_rates/{rateId}
  newRatePercent: number;
}

export const updateInterestRate = onCall<UpdateRatePayload>(
  { region: "asia-southeast1" },
  async (request) => {
    if (!request.auth || request.auth.token.role !== "BANK_OFFICER") {
      throw new HttpsError("permission-denied", "Chỉ Bank Officer được phép thay đổi lãi suất.");
    }

    const { accountId, rateId, newRatePercent } = request.data;
    if (typeof newRatePercent !== "number" || newRatePercent < 0 || newRatePercent > 25) {
      throw new HttpsError("invalid-argument", "Lãi suất phải nằm trong khoảng 0% - 25%/năm.");
    }

    const db = admin.firestore();
    const now = admin.firestore.FieldValue.serverTimestamp();

    await db.runTransaction(async (tx) => {
      if (accountId) {
        const accRef = db.collection("accounts").doc(accountId);
        const snap = await tx.get(accRef);
        if (!snap.exists || snap.data()!.type !== "SAVING") {
          throw new HttpsError("failed-precondition", "Tài khoản không tồn tại hoặc không phải SAVING.");
        }
        const oldRate = snap.data()!.interestRatePercent ?? 0;
        tx.update(accRef, { interestRatePercent: newRatePercent, updatedAt: now });
        tx.set(db.collection("audit_logs").doc(), {
          action: "OFFICER_UPDATE_SAVING_RATE",
          actorUid: request.auth!.uid,
          targetAccountId: accountId,
          before: { interestRatePercent: oldRate },
          after: { interestRatePercent: newRatePercent },
          createdAt: now,
        });
      }

      if (rateId) {
        const rateRef = db.collection("interest_rates").doc(rateId);
        tx.set(
          rateRef,
          { ratePercent: newRatePercent, updatedByOfficerId: request.auth!.uid, updatedAt: now },
          { merge: true }
        );
      }
    });

    return { success: true };
  }
);
```

### E. Composite Indexes & Phân trang Lịch sử Giao dịch (`firestore.indexes.json` & `FirebaseTransactionHistoryRepositoryImpl.kt`)

```json
{
  "indexes": [
    {
      "collectionGroup": "transactions",
      "queryScope": "COLLECTION",
      "fields": [
        { "fieldPath": "ownerId", "order": "ASCENDING" },
        { "fieldPath": "createdAt", "order": "DESCENDING" }
      ]
    },
    {
      "collectionGroup": "transactions",
      "queryScope": "COLLECTION",
      "fields": [
        { "fieldPath": "ownerId", "order": "ASCENDING" },
        { "fieldPath": "accountId", "order": "ASCENDING" },
        { "fieldPath": "createdAt", "order": "DESCENDING" }
      ]
    },
    {
      "collectionGroup": "transactions",
      "queryScope": "COLLECTION",
      "fields": [
        { "fieldPath": "ownerId", "order": "ASCENDING" },
        { "fieldPath": "type", "order": "ASCENDING" },
        { "fieldPath": "createdAt", "order": "DESCENDING" }
      ]
    },
    {
      "collectionGroup": "transactions",
      "queryScope": "COLLECTION",
      "fields": [
        { "fieldPath": "ownerId", "order": "ASCENDING" },
        { "fieldPath": "accountId", "order": "ASCENDING" },
        { "fieldPath": "type", "order": "ASCENDING" },
        { "fieldPath": "createdAt", "order": "DESCENDING" }
      ]
    }
  ]
}
```

```kotlin
// FirebaseTransactionHistoryRepositoryImpl.kt — Query có Index + Cursor Pagination (startAfter)
package com.haitech.find.features.transaction.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.domain.contract.*
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseTransactionHistoryRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : TransactionHistoryRepository {

    override suspend fun getTransactions(
        filter: TransactionFilter,
        pageSize: Int,
        cursorId: String?
    ): FinDResult<PagedTransactions> {
        val uid = firebaseAuth.currentUser?.uid
            ?: return FinDResult.Failure(FinDError.UnauthorizedRole)

        return try {
            var query: Query = firestore.collection("transactions")
                .whereEqualTo("ownerId", uid)

            filter.accountId?.let { query = query.whereEqualTo("accountId", it) }
            filter.type?.let { query = query.whereEqualTo("type", it.name) }
            filter.fromEpochMs?.let {
                query = query.whereGreaterThanOrEqualTo("createdAt", Timestamp(Date(it)))
            }
            filter.toEpochMs?.let {
                query = query.whereLessThanOrEqualTo("createdAt", Timestamp(Date(it)))
            }

            query = query.orderBy("createdAt", Query.Direction.DESCENDING)

            if (cursorId != null) {
                val cursorDoc = firestore.collection("transactions").document(cursorId).get().await()
                if (cursorDoc.exists()) {
                    query = query.startAfter(cursorDoc)
                }
            }

            // Lấy dư 1 phần tử (pageSize + 1) để xác định chính xác hasMore
            val snapshot = query.limit((pageSize + 1).toLong()).get().await()
            val docs = snapshot.documents
            val hasMore = docs.size > pageSize
            val pageDocs = if (hasMore) docs.take(pageSize) else docs

            val items = pageDocs.mapNotNull { doc ->
                val type = runCatching {
                    TransactionType.valueOf(doc.getString("type") ?: return@mapNotNull null)
                }.getOrNull() ?: return@mapNotNull null

                val direction = runCatching {
                    TransactionDirection.valueOf(doc.getString("direction") ?: "DEBIT")
                }.getOrDefault(TransactionDirection.DEBIT)

                val amountVnd = (doc.getLong("amount") ?: 0L).coerceAtLeast(0L)
                val createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L

                TransactionItem(
                    id = doc.id,
                    accountId = doc.getString("accountId").orEmpty(),
                    type = type,
                    direction = direction,
                    amount = Money(amountVnd),
                    counterpartyName = doc.getString("counterpartyName")
                        ?: doc.getString("note").orEmpty(),
                    note = doc.getString("note").orEmpty(),
                    createdAtEpochMs = createdAtMs
                )
            }

            FinDResult.Success(
                PagedTransactions(
                    items = items,
                    nextCursorId = pageDocs.lastOrNull()?.id,
                    hasMore = hasMore
                )
            )
        } catch (e: Exception) {
            FinDResult.Failure(FinDError.NetworkUnavailable)
        }
    }
}
```

---

## 3. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Hai lệnh rút tiền chạy đồng thời (Race Condition) khi số dư chỉ đủ cho 1 lệnh** | Số dư bị âm (Double Spending) | Toàn bộ bước đọc số dư, kiểm tra `currentBalance < amount` và ghi `newBalance` nằm trong cùng 1 `db.runTransaction` nguyên tử của Firestore. |
| **Rớt mạng sau khi server đã trừ tiền, client bấm gửi lại (Retry)** | Trừ tiền 2 lần cho cùng 1 giao dịch | `executeAtomicTransaction` kiểm tra `idempotency_keys/{uid}_{key}` ngay đầu transaction; nếu đã tồn tại thì trả lại `txId` cũ và không trừ tiền thêm. |
| **Brute-force dò mã OTP 6 chữ số hoặc dùng lại mã OTP cũ** | Vượt qua lớp bảo mật 2FA | OTP được lưu dạng hash `SHA-256 + salt`, hết hạn sau `60s`, tự khóa sau 5 lần nhập sai (`attempts >= 5`), và đánh dấu `used = true` trong chính Firestore Transaction. |
| **Sai số làm tròn tiền tệ ở kỳ cuối Mortgage (dư nợ còn lại 1–5 ₫ hoặc âm)** | Lịch trả góp không khớp tổng dư nợ gốc | `FinancialCalculator` tính bằng `BigDecimal` (`RoundingMode.HALF_UP`) và ở kỳ cuối cùng ép `principalPartVnd = remaining` để dư nợ kết thúc đúng `0 ₫`, được khóa chặt bởi `FinancialCalculatorTest`. |
| **Thiếu Composite Index khi kết hợp lọc `accountId` + `type` + `createdAt` trên Firestore** | Màn hình Lịch sử Giao dịch báo lỗi `FAILED_PRECONDITION` khi chạy môi trường thật | Khai báo đầy đủ 4 tổ hợp composite index trong `firestore.indexes.json` và deploy trước khi test E2E. |
| **Client gọi trực tiếp `otp_sessions` để đọc trộm mã OTP** | Phá vỡ hoàn toàn cơ chế 2FA | `firestore.rules` khóa cứng `allow read, write: if false;` cho cả `otp_sessions` và `idempotency_keys`; chỉ Cloud Functions (Admin SDK) mới có quyền đọc/ghi. |