package com.haitech.find.core.navigation

enum class UserRole {
    CUSTOMER,
    BANK_OFFICER
}

object FinDRoutes {
    const val LOGIN = "auth/login"
    const val CUSTOMER_ROOT = "customer/root"
    const val OFFICER_ROOT = "officer/root"

    // Customer Sub-tabs
    const val CUSTOMER_HOME = "customer/home"
    const val CUSTOMER_TRANSFER = "customer/transfer"
    const val CUSTOMER_MAP = "customer/map"
    const val CUSTOMER_CHATBOT = "customer/chatbot"
    const val CUSTOMER_PROFILE = "customer/profile"

    // Officer Sub-screens
    const val OFFICER_CUSTOMERS = "officer/customers"
    const val OFFICER_EKYC_QUEUE = "officer/ekyc_queue"
    const val OFFICER_INTEREST_RATES = "officer/interest_rates"
}
