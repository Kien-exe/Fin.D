package com.haitech.find.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.UserRole
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val generalError: String? = null,
    val isSubmitting: Boolean = false,
    val authenticatedRole: UserRole? = null,
)

@HiltViewModel
class LoginViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(LoginUiState())
        val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

        fun onEmailChange(value: String) {
            _uiState.update { it.copy(email = value, emailError = null, generalError = null) }
        }

        fun onPasswordChange(value: String) {
            _uiState.update { it.copy(password = value, passwordError = null, generalError = null) }
        }

        fun submitLogin() {
            val current = _uiState.value
            if (current.isSubmitting) {
                return
            }

            val emailError = if (current.email.isBlank()) "Email không được để trống" else null
            val passwordError = if (current.password.isBlank()) "Mật khẩu không được để trống" else null
            if (emailError != null || passwordError != null) {
                _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
                return
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, generalError = null) }
                when (val result = authRepository.login(current.email.trim(), current.password)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(isSubmitting = false, authenticatedRole = result.data.role)
                        }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(isSubmitting = false, generalError = result.error.toUiMessage())
                        }
                }
            }
        }
    }
