package com.haitech.find.features.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import com.haitech.find.features.transaction.domain.usecase.SetTransactionPinUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileForm(
    val fullName: String = "",
    val phone: String = "",
    val address: String = "",
    val dateOfBirth: String = "",
    val nationalId: String = "",
)

data class ProfileFeedback(
    val message: String,
    val isError: Boolean = false,
)

data class PasswordChangeForm(
    val pin: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
)

@HiltViewModel
class CustomerProfileViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val authRepository: AuthRepository,
        private val setTransactionPinUseCase: SetTransactionPinUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<CustomerProfile>>(UiState.Loading)
        val uiState: StateFlow<UiState<CustomerProfile>> = _uiState.asStateFlow()

        private val _isEditing = MutableStateFlow(false)
        val isEditing: StateFlow<Boolean> = _isEditing.asStateFlow()

        private val _form = MutableStateFlow(ProfileForm())
        val form: StateFlow<ProfileForm> = _form.asStateFlow()

        private val _feedback = MutableStateFlow<ProfileFeedback?>(null)
        val feedback: StateFlow<ProfileFeedback?> = _feedback.asStateFlow()

        private val _showPinSetupSheet = MutableStateFlow(false)
        val showPinSetupSheet: StateFlow<Boolean> = _showPinSetupSheet.asStateFlow()

        private val _isPinSubmitting = MutableStateFlow(false)
        val isPinSubmitting: StateFlow<Boolean> = _isPinSubmitting.asStateFlow()

        private val _pinSetupError = MutableStateFlow<String?>(null)
        val pinSetupError: StateFlow<String?> = _pinSetupError.asStateFlow()

        private val _showPasswordChange = MutableStateFlow(false)
        val showPasswordChange: StateFlow<Boolean> = _showPasswordChange.asStateFlow()
        private val _passwordChangeForm = MutableStateFlow(PasswordChangeForm())
        val passwordChangeForm: StateFlow<PasswordChangeForm> = _passwordChangeForm.asStateFlow()
        private val _passwordChangeError = MutableStateFlow<String?>(null)
        val passwordChangeError: StateFlow<String?> = _passwordChangeError.asStateFlow()
        private val _isPasswordChanging = MutableStateFlow(false)
        val isPasswordChanging: StateFlow<Boolean> = _isPasswordChanging.asStateFlow()

        private var loadedProfile: CustomerProfile? = null

        init {
            loadProfile()
        }

        fun loadProfile(userId: String = "") {
            viewModelScope.launch {
                // Resolve uid thật từ phiên đăng nhập — không hardcode id giả
                val targetUid =
                    userId.ifBlank { getCurrentUserUseCase().first()?.uid.orEmpty() }
                if (targetUid.isEmpty()) {
                    _uiState.value = UiState.Error(message = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại")
                    return@launch
                }
                _uiState.value = UiState.Loading
                profileRepository
                    .observeProfile(targetUid)
                    .catch { exception ->
                        _uiState.value =
                            UiState.Error(
                                message = exception.localizedMessage ?: "Không thể tải hồ sơ cá nhân",
                            )
                    }
                    .collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success -> {
                                    loadedProfile = result.data
                                    UiState.Success(result.data)
                                }
                                is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                            }
                    }
            }
        }

        fun startEditing() {
            val profile = loadedProfile
            if (profile == null) {
                return
            }
            _form.value =
                ProfileForm(
                    fullName = profile.fullName,
                    phone = profile.phone,
                    address = profile.address,
                    dateOfBirth = profile.dateOfBirth,
                    nationalId = profile.nationalId,
                )
            _isEditing.value = true
        }

        fun cancelEditing() {
            _isEditing.value = false
        }

        fun onFullNameChange(value: String) {
            _form.update { it.copy(fullName = value) }
        }

        fun onPhoneChange(value: String) {
            _form.update { it.copy(phone = value) }
        }

        fun onAddressChange(value: String) {
            _form.update { it.copy(address = value) }
        }

        fun onDateOfBirthChange(value: String) {
            _form.update { it.copy(dateOfBirth = value) }
        }

        fun onNationalIdChange(value: String) {
            _form.update { it.copy(nationalId = value.filter(Char::isDigit).take(12)) }
        }

        fun save() {
            val current = loadedProfile
            if (current == null) {
                return
            }
            val editing = _form.value
            viewModelScope.launch {
                val updated =
                    current.copy(
                        fullName = editing.fullName.trim(),
                        phone = editing.phone.trim(),
                        address = editing.address.trim(),
                        dateOfBirth = editing.dateOfBirth.trim(),
                        nationalId = editing.nationalId.trim(),
                    )
                when (val result = profileRepository.requestProfileChange(updated)) {
                    is FinDResult.Success -> {
                        _isEditing.value = false
                        _feedback.value = ProfileFeedback(message = "Đã gửi yêu cầu thay đổi hồ sơ, chờ nhân viên xử lý")
                    }
                    is FinDResult.Failure ->
                        _feedback.value =
                            ProfileFeedback(
                                message = result.error.toUiMessage(),
                                isError = true,
                            )
                }
            }
        }

        fun openPasswordChange() {
            _passwordChangeForm.value = PasswordChangeForm()
            _passwordChangeError.value = null
            _showPasswordChange.value = true
        }

        fun dismissPasswordChange() {
            if (!_isPasswordChanging.value) _showPasswordChange.value = false
        }

        fun onPasswordPinChange(value: String) {
            _passwordChangeForm.update { it.copy(pin = value.filter(Char::isDigit).take(6)) }
            _passwordChangeError.value = null
        }

        fun onNewPasswordChange(value: String) {
            _passwordChangeForm.update { it.copy(newPassword = value) }
            _passwordChangeError.value = null
        }

        fun onConfirmNewPasswordChange(value: String) {
            _passwordChangeForm.update { it.copy(confirmPassword = value) }
            _passwordChangeError.value = null
        }

        fun submitPasswordChange() {
            val form = _passwordChangeForm.value
            if (_isPasswordChanging.value) return
            when {
                form.pin.length != 6 -> _passwordChangeError.value = "Nhập mã PIN giao dịch gồm 6 số"
                form.newPassword.length < 8 -> _passwordChangeError.value = "Mật khẩu mới cần ít nhất 8 ký tự"
                form.newPassword != form.confirmPassword -> _passwordChangeError.value = "Mật khẩu xác nhận chưa khớp"
                else -> Unit
            }
            if (_passwordChangeError.value != null) return

            viewModelScope.launch {
                _isPasswordChanging.value = true
                when (val result = authRepository.changePasswordWithPin(form.pin, form.newPassword)) {
                    is FinDResult.Success -> {
                        _feedback.value = ProfileFeedback(message = "Đã đổi mật khẩu sau khi xác thực PIN")
                        _passwordChangeForm.value = PasswordChangeForm()
                        _showPasswordChange.value = false
                    }
                    is FinDResult.Failure -> _passwordChangeError.value = result.error.toUiMessage()
                }
                _isPasswordChanging.value = false
            }
        }

        /** Mở sheet cài/đổi mã PIN giao dịch 6 số (server lưu hash, verify khi requestOtp). */
        fun openPinSetup() {
            _pinSetupError.value = null
            _showPinSetupSheet.value = true
        }

        fun dismissPinSetup() {
            if (!_isPinSubmitting.value) {
                _showPinSetupSheet.value = false
                _pinSetupError.value = null
            }
        }

        fun submitTransactionPin(pin: String) {
            if (_isPinSubmitting.value || pin.length != 6) return
            viewModelScope.launch {
                _isPinSubmitting.value = true
                _pinSetupError.value = null
                when (val result = setTransactionPinUseCase(pin)) {
                    is FinDResult.Success -> {
                        _isPinSubmitting.value = false
                        _showPinSetupSheet.value = false
                        _feedback.value =
                            ProfileFeedback(message = "Đã cài đặt mã PIN giao dịch")
                    }
                    is FinDResult.Failure -> {
                        _isPinSubmitting.value = false
                        _pinSetupError.value = result.error.toUiMessage()
                    }
                }
            }
        }

        fun consumeFeedback() {
            _feedback.value = null
        }
    }
