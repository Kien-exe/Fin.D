import * as admin from "firebase-admin";
import { onCall } from "firebase-functions/v2/https";
import { setGlobalOptions } from "firebase-functions/v2";
import { createCustomer } from "./officer/createCustomer";
import { updateCustomerByOfficer } from "./officer/updateCustomerByOfficer";
import { requestCustomerProfileChange } from "./officer/requestCustomerProfileChange";
import { processCustomerProfileChangeRequest } from "./officer/processCustomerProfileChangeRequest";
import { updateInterestRate } from "./officer/updateInterestRate";
import { requestOtp } from "./transaction/requestOtp";
import { setTransactionPin } from "./security/setTransactionPin";
import { resetPasswordWithPin } from "./security/resetPasswordWithPin";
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

// Khởi tạo Admin SDK — bắt buộc trước khi dùng Firestore/Auth trong mọi function.
// Trên emulator tự động trỏ tới các emulator qua biến môi trường do CLI inject.
admin.initializeApp();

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

// Danh sách Cloud Functions theo nhóm nghiệp vụ — implementation ở các thư mục con
// (officer, security, transaction, transfer, ekyc, payment, utilities, map, ai).
export {
    createCustomer,
    updateCustomerByOfficer,
    requestCustomerProfileChange,
    processCustomerProfileChangeRequest,
    updateInterestRate,
    requestOtp,
    setTransactionPin,
    resetPasswordWithPin,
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
