import { onCall, HttpsError } from "firebase-functions/v2/https";
import { setGlobalOptions } from "firebase-functions/v2";
import { requireBankOfficer } from "./middleware/verifyOfficer";
import { createCustomer } from "./officer/createCustomer";
import { updateCustomerByOfficer } from "./officer/updateCustomerByOfficer";
import { updateInterestRate } from "./officer/updateInterestRate";
import { requestOtp } from "./transaction/requestOtp";
import { executeAtomicTransaction } from "./transaction/executeAtomicTransaction";
import { initiateTransfer } from "./transfer/initiateTransfer";
import { confirmTransfer } from "./transfer/confirmTransfer";
import { lookupRecipient } from "./transfer/lookupRecipient";
import { enrollEkycProfile } from "./ekyc/enrollEkycProfile";
import { verifyHighValueFace } from "./ekyc/verifyHighValueFace";
import { approveEkycProfiles } from "./ekyc/approveEkycProfiles";
import { createPaymentTopUp } from "./payment/createPaymentTopUp";
import { stripeWebhook } from "./payment/stripeWebhook";
import { vnpayIpn } from "./payment/vnpayIpn";
import { devSimulatePaymentCallback } from "./payment/devSimulatePaymentCallback";
import { inquireUtilityBill } from "./utilities/inquireUtilityBill";
import { payUtilityWithOtp } from "./utilities/payUtilityWithOtp";
import { getWalkingDirections } from "./map/getWalkingDirections";
import { getNearestWalkingDirections } from "./map/getNearestWalkingDirections";
import { chatWithAssistant } from "./ai/chatWithAssistant";

// Region Singapore — khớp FUNCTIONS_REGION trong FirebaseModule.kt (giảm latency VN)
setGlobalOptions({ region: "asia-southeast1" });

/**
 * Hàm mẫu kiểm tra sức khỏe hệ thống.
 * Trả về projectId + timestamp để xác nhận Functions + Admin SDK đã kết nối đúng project.
 */
export const healthCheck = onCall(async (_request) => {
    return {
        status: "ok",
        projectId: process.env.GCLOUD_PROJECT ?? "find-353a4",
        timestamp: Date.now(),
    };
});

/**
 * TODO: Bank Officer mở tài khoản cho Customer.
 * - RBAC: chỉ cho phép caller có role == BANK_OFFICER.
 * - Ghi vào accounts/{accountNumber} với balance dạng integer VND.
 */
export const createCustomerAccount = onCall(async (request) => {
    requireBankOfficer(request);
    const payload = request.data as {
        readonly ownerId?: string;
        readonly accountNumber?: string;
        readonly type?: "CHECKING" | "SAVING" | "MORTGAGE";
        readonly initialBalanceVnd?: number;
        readonly interestRatePercent?: number;
    };
    if (!payload?.ownerId || !payload.accountNumber || !payload.type) {
        throw new HttpsError("invalid-argument", "Payload mở tài khoản không hợp lệ");
    }
    // TODO: validate accountNumber, sinh doc accounts/{accountNumber}, balance integer VND
    throw new HttpsError("unimplemented", "createCustomerAccount chưa triển khai");
});

// Sprint 2 Dev B: quản lý khách hàng bởi Bank Officer (Custom Claims + audit_logs)
// Sprint 3 Dev B: 2FA OTP + giao dịch nguyên tử Deposit/Withdraw + lãi suất Officer
// Sprint 4 Dev B: pipeline chuyển tiền initiateTransfer → requestOtp(txnId) → confirmTransfer
// + tra cứu người nhận (lookupRecipient) + mô phỏng liên ngân hàng
// Sprint 5 Dev B: eKYC (enrollEkycProfile/verifyHighValueFace) + cổng thanh toán
// (createPaymentTopUp + stripeWebhook/vnpayIpn + devSimulatePaymentCallback)
export {
    createCustomer,
    updateCustomerByOfficer,
    updateInterestRate,
    requestOtp,
    executeAtomicTransaction,
    initiateTransfer,
    confirmTransfer,
    lookupRecipient,
    enrollEkycProfile,
    verifyHighValueFace,
    approveEkycProfiles,
    createPaymentTopUp,
    stripeWebhook,
    vnpayIpn,
    devSimulatePaymentCallback,
    inquireUtilityBill,
    payUtilityWithOtp,
    getWalkingDirections,
    getNearestWalkingDirections,
    chatWithAssistant,
};
