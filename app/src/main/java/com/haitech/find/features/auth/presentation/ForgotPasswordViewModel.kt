package com.haitech.find.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.contract.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AccountAccessMode {
    ACTIVATE,
    RESET_WITH_PIN,
}

data class ForgotPasswordUiState(
    val mode: AccountAccessMode = AccountAccessMode.ACTIVATE,
    val email: String = "",
    val temporaryPassword: String = "",
    val pin: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isSubmitting: Boolean = false,
    val feedback: String? = null,
    val isSuccess: Boolean = false,
    val emailError: String? = null,
    val credentialError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
)

@HiltViewModel
class ForgotPasswordViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ForgotPasswordUiState())
        val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

        fun toggleMode() {
            _uiState.update {
                it.copy(
                    mode = if (it.mode == AccountAccessMode.ACTIVATE) AccountAccessMode.RESET_WITH_PIN else AccountAccessMode.ACTIVATE,
                    feedback = null,
                    isSuccess = false,
                    credentialError = null,
                )
            }
        }

        fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, emailError = null, feedback = null) }

        fun onTemporaryPasswordChange(value: String) =
            _uiState.update { it.copy(temporaryPassword = value, credentialError = null, feedback = null) }

        fun onPinChange(value: String) =
            _uiState.update { it.copy(pin = value.filter(Char::isDigit).take(6), credentialError = null, feedback = null) }

        fun onNewPasswordChange(value: String) =
            _uiState.update { it.copy(newPassword = value, passwordError = null, confirmPasswordError = null, feedback = null) }

        fun onConfirmPasswordChange(value: String) =
            _uiState.update { it.copy(confirmPassword = value, confirmPasswordError = null, feedback = null) }

        fun submit() {
            val current = _uiState.value
            if (current.isSubmitting) return

            val emailError = if (!current.email.trim().contains('@')) "Nhập email hợp lệ" else null
            val credentialError =
                when {
                    current.mode == AccountAccessMode.ACTIVATE && current.temporaryPassword.length < 8 ->
                        "Nhập mật khẩu khởi tạo từ officer"
                    current.mode == AccountAccessMode.RESET_WITH_PIN && current.pin.length != 6 ->
                        "Nhập mã PIN giao dịch gồm 6 số"
                    else -> null
                }
            val passwordError = if (current.newPassword.length < 8) "Mật khẩu mới cần ít nhất 8 ký tự" else null
            val confirmError = if (current.confirmPassword != current.newPassword) "Mật khẩu xác nhận chưa khớp" else null
            if (emailError != null || credentialError != null || passwordError != null || confirmError != null) {
                _uiState.update {
                    it.copy(
                        emailError = emailError,
                        credentialError = credentialError,
                        passwordError = passwordError,
                        confirmPasswordError = confirmError,
                    )
                }
                return
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, feedback = null, isSuccess = false) }
                val result =
                    when (current.mode) {
                        AccountAccessMode.ACTIVATE ->
                            authRepository.activateAccount(
                                current.email.trim(),
                                current.temporaryPassword,
                                current.newPassword,
                            )
                        AccountAccessMode.RESET_WITH_PIN ->
                            authRepository.resetPasswordWithPin(
                                current.email.trim(),
                                current.pin,
                                current.newPassword,
                            )
                    }
                when (result) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                isSuccess = true,
                                feedback =
                                    if (current.mode == AccountAccessMode.ACTIVATE) {
                                        "Kích hoạt xong. Hãy đăng nhập bằng mật khẩu mới."
                                    } else {
                                        "Mật khẩu đã được đặt lại. Hãy đăng nhập bằng mật khẩu mới."
                                    },
                                temporaryPassword = "",
                                pin = "",
                                newPassword = "",
                                confirmPassword = "",
                            )
                        }
                    is FinDResult.Failure ->
                        _uiState.update { it.copy(isSubmitting = false, feedback = result.error.toUiMessage()) }
                }
            }
        }
    }
