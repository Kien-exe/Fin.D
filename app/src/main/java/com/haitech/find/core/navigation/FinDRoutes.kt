package com.haitech.find.core.navigation

object FinDRoutes {
    // Auth
    const val SPLASH = "auth/splash"
    const val LOGIN = "auth/login"
    const val FORGOT_PASSWORD = "auth/forgot_password"

    // Customer Root (Nested NavHost của role Customer)
    const val CUSTOMER_ROOT = "customer/root"

    // Customer Sub-tabs
    const val CUSTOMER_HOME = "customer/home"
    const val CUSTOMER_TRANSFER = "customer/transfer"
    const val CUSTOMER_TRANSFER_CONFIRM = "customer/transfer/confirm"
    const val CUSTOMER_TRANSFER_RECEIPT = "customer/transfer/receipt"
    const val CUSTOMER_MAP = "customer/map"
    const val CUSTOMER_CHATBOT = "customer/chatbot"
    const val CUSTOMER_PROFILE = "customer/profile"

    // Officer Root (Nested NavHost của role Bank Officer)
    const val OFFICER_ROOT = "officer/root"

    // Officer Sub-screens
    const val OFFICER_HOME = "officer/home"
    const val OFFICER_EKYC_QUEUE = "officer/ekyc_queue"
    const val OFFICER_INTEREST_RATES = "officer/interest_rates"
    const val OFFICER_CREATE_CUSTOMER = "officer/customer/create"

    const val ARG_CUSTOMER_ID = "customerId"
    const val OFFICER_EDIT_CUSTOMER = "officer/customer/edit/{$ARG_CUSTOMER_ID}"

    /** Tạo route chỉnh sửa khách hàng với [customerId] cụ thể. */
    fun officerEditCustomer(customerId: String): String = "officer/customer/edit/$customerId"

    // ---------- Customer: Account Detail / History / Deposit-Withdraw (Sprint 3) ----------
    const val ARG_ACCOUNT_ID = "accountId"
    const val ARG_IS_DEPOSIT = "isDeposit"

    const val CUSTOMER_CHECKING_DETAIL = "customer/account/checking/{$ARG_ACCOUNT_ID}"
    const val CUSTOMER_SAVING_DETAIL = "customer/account/saving/{$ARG_ACCOUNT_ID}"
    const val CUSTOMER_MORTGAGE_DETAIL = "customer/account/mortgage/{$ARG_ACCOUNT_ID}"
    const val CUSTOMER_TX_HISTORY = "customer/transactions"
    const val CUSTOMER_TX_HISTORY_WITH_ACCOUNT = "customer/transactions?accountId={$ARG_ACCOUNT_ID}"
    const val CUSTOMER_DEPOSIT_WITHDRAW = "customer/deposit/{$ARG_ACCOUNT_ID}/{$ARG_IS_DEPOSIT}"

    fun customerCheckingDetail(accountId: String): String = "customer/account/checking/$accountId"

    fun customerSavingDetail(accountId: String): String = "customer/account/saving/$accountId"

    fun customerMortgageDetail(accountId: String): String = "customer/account/mortgage/$accountId"

    fun customerTxHistory(accountId: String? = null): String =
        if (accountId == null) CUSTOMER_TX_HISTORY else "customer/transactions?accountId=$accountId"

    fun customerDepositWithdraw(
        accountId: String,
        isDeposit: Boolean,
    ): String = "customer/deposit/$accountId/$isDeposit"

    // ---------- Sprint 5: eKYC camera + Nạp qua cổng thanh toán ----------
    const val CUSTOMER_EKYC_CAPTURE = "customer/ekyc/capture"
    const val CUSTOMER_FACE_VERIFY = "customer/face_verify" // GD >= 20tr: verifyHighValueFace
    const val CUSTOMER_GATEWAY_TOPUP = "customer/gateway_topup"
    const val CUSTOMER_PAYMENT_RESULT = "customer/payment_result"

    const val OFFICER_EKYC_CAPTURE = "officer/ekyc/capture"
    const val ARG_CUSTOMER_UID = "customerUid"
    const val ARG_CUSTOMER_NAME = "customerName"
    const val OFFICER_EKYC_CAPTURE_WITH_ARGS =
        "officer/ekyc/capture?customerUid={$ARG_CUSTOMER_UID}&customerName={$ARG_CUSTOMER_NAME}"

    fun officerEkycCapture(
        customerUid: String,
        customerName: String,
    ): String = "officer/ekyc/capture?customerUid=$customerUid&customerName=${java.net.URLEncoder.encode(customerName, "UTF-8")}"

    // Sprint 6 Dev A: Tiện ích & thanh toán hóa đơn
    const val CUSTOMER_UTILITIES = "customer/utilities"
    const val ARG_CATEGORY = "category"

    const val CUSTOMER_UTILITY_PAYMENT = "customer/utility/payment/{$ARG_CATEGORY}"

    // Dev B: biên lai đọc UtilityReceiptData từ ViewModel state — không cần args
    const val CUSTOMER_UTILITY_RECEIPT = "customer/utility/receipt"

    fun customerUtilityPayment(categoryName: String): String = "customer/utility/payment/$categoryName"
}
