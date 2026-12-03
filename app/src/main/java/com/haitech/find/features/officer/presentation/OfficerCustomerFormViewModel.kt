package com.haitech.find.features.officer.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerCreationResult
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OfficerCustomerFormState(
    val isEditMode: Boolean = false,
    val isSaving: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val dateOfBirth: String = "",
    val nationalId: String = "",
    val ekycStatus: EkycStatus = EkycStatus.UNVERIFIED,
    val fullNameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val dateOfBirthError: String? = null,
    val nationalIdError: String? = null,
    val feedback: String? = null,
    val isSaved: Boolean = false,
    val createdCustomerCredentials: CustomerCreationResult? = null,
)

@HiltViewModel
class OfficerCustomerFormViewModel
    @Inject
    constructor(
        private val officerRepository: OfficerRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(OfficerCustomerFormState())
        val state: StateFlow<OfficerCustomerFormState> = _state.asStateFlow()

        private var loadedCustomerId: String? = null

        /** Khởi tạo form: `null` = tạo mới, ngược lại nạp thông tin khách hàng để sửa. */
        fun start(customerId: String?) {
            if (loadedCustomerId == customerId) {
                return
            }
            loadedCustomerId = customerId
            if (customerId == null) {
                _state.value = OfficerCustomerFormState()
                return
            }

            _state.update { it.copy(isEditMode = true, isSaving = true) }
            viewModelScope.launch {
                when (val result = officerRepository.observeCustomers().first()) {
                    is FinDResult.Success -> {
                        val customer = result.data.firstOrNull { it.uid == customerId }
                        _state.update { current ->
                            if (customer == null) {
                                current.copy(isSaving = false, feedback = "Không tìm thấy khách hàng")
                            } else {
                                current.copy(
                                    isSaving = false,
                                    fullName = customer.fullName,
                                    email = customer.email,
                                    phone = customer.phone,
                                    address = customer.address,
                                    dateOfBirth = customer.dateOfBirth,
                                    nationalId = customer.nationalId,
                                    ekycStatus = customer.ekycStatus,
                                )
                            }
                        }
                    }
                    is FinDResult.Failure ->
                        _state.update { it.copy(isSaving = false, feedback = result.error.toUiMessage()) }
                }
            }
        }

        fun onFullNameChange(value: String) {
            _state.update { it.copy(fullName = value, fullNameError = null) }
        }

        fun onEmailChange(value: String) {
            _state.update { it.copy(email = value, emailError = null) }
        }

        fun onPhoneChange(value: String) {
            _state.update { it.copy(phone = value, phoneError = null) }
        }

        fun onAddressChange(value: String) {
            _state.update { it.copy(address = value) }
        }

        fun onDateOfBirthChange(value: String) {
            _state.update { it.copy(dateOfBirth = value, dateOfBirthError = null) }
        }

        fun onNationalIdChange(value: String) {
            _state.update { it.copy(nationalId = value.filter(Char::isDigit).take(12), nationalIdError = null) }
        }

        fun onEkycStatusChange(status: EkycStatus) {
            _state.update { it.copy(ekycStatus = status) }
        }

        fun submit() {
            val current = _state.value
            if (current.isSaving) {
                return
            }

            val fullNameError = if (current.fullName.isBlank()) "Họ tên không được để trống" else null
            val email = current.email.trim()
            val emailError =
                when {
                    email.isBlank() -> "Email không được để trống"
                    !email.contains("@") -> "Email không hợp lệ"
                    else -> null
                }
            val phoneError = if (current.phone.isBlank()) "Số điện thoại không được để trống" else null
            val dateOfBirthError =
                if (!current.dateOfBirth.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                    "Ngày sinh phải theo định dạng yyyy-MM-dd"
                } else {
                    null
                }
            val nationalIdError = if (!current.nationalId.matches(Regex("^\\d{12}$"))) "CCCD phải gồm 12 chữ số" else null
            if (fullNameError != null || emailError != null || phoneError != null || dateOfBirthError != null || nationalIdError != null) {
                _state.update {
                    it.copy(
                        fullNameError = fullNameError,
                        emailError = emailError,
                        phoneError = phoneError,
                        dateOfBirthError = dateOfBirthError,
                        nationalIdError = nationalIdError,
                    )
                }
                return
            }

            val customer =
                CustomerSummary(
                    uid = loadedCustomerId ?: newUid(),
                    fullName = current.fullName.trim(),
                    email = email,
                    phone = current.phone.trim(),
                    address = current.address.trim(),
                    ekycStatus = current.ekycStatus,
                    dateOfBirth = current.dateOfBirth.trim(),
                    nationalId = current.nationalId.trim(),
                )
            viewModelScope.launch {
                _state.update { it.copy(isSaving = true, feedback = null) }
                if (loadedCustomerId == null) {
                    when (val result = officerRepository.createCustomer(customer)) {
                        is FinDResult.Success ->
                            _state.update {
                                it.copy(
                                    isSaving = false,
                                    isSaved = true,
                                    createdCustomerCredentials = result.data,
                                )
                            }
                        is FinDResult.Failure ->
                            _state.update { it.copy(isSaving = false, feedback = result.error.toUiMessage()) }
                    }
                } else {
                    when (val result = officerRepository.updateCustomer(customer)) {
                        is FinDResult.Success -> _state.update { it.copy(isSaving = false, isSaved = true) }
                        is FinDResult.Failure ->
                            _state.update { it.copy(isSaving = false, feedback = result.error.toUiMessage()) }
                    }
                }
            }
        }

        fun consumeFeedback() {
            _state.update { it.copy(feedback = null) }
        }

        private fun newUid(): String = "cus_${System.currentTimeMillis()}"
    }
