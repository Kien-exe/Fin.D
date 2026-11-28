package com.haitech.find.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.contract.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: String? = null,
    val isSubmitting: Boolean = false,
    val cooldownSeconds: Int = 0,
    val feedback: String? = null,
    val isSuccess: Boolean = false,
)

@HiltViewModel
class ForgotPasswordViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ForgotPasswordUiState())
        val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

        private var cooldownJob: Job? = null

        fun onEmailChange(value: String) {
            _uiState.update { it.copy(email = value, emailError = null) }
        }

        fun submit() {
            val current = _uiState.value
            if (current.isSubmitting || current.cooldownSeconds > 0) {
                return
            }

            val email = current.email.trim()
            val emailError =
                when {
                    email.isBlank() -> "Email không được để trống"
                    !email.contains("@") -> "Email không hợp lệ"
                    else -> null
                }
            if (emailError != null) {
                _uiState.update { it.copy(emailError = emailError) }
                return
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, emailError = null, feedback = null) }
                when (val result = authRepository.resetPassword(email)) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(isSubmitting = false, isSuccess = true, feedback = RESET_SENT_MESSAGE)
                        }
                        startCooldown()
                    }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(isSubmitting = false, feedback = result.error.toUiMessage())
                        }
                }
            }
        }

        private fun startCooldown() {
            cooldownJob?.cancel()
            cooldownJob =
                viewModelScope.launch {
                    for (remaining in COOLDOWN_SECONDS downTo 1) {
                        _uiState.update { it.copy(cooldownSeconds = remaining) }
                        delay(COOLDOWN_TICK_MS)
                    }
                    _uiState.update { it.copy(cooldownSeconds = 0) }
                }
        }

        private companion object {
            const val COOLDOWN_SECONDS = 60
            const val COOLDOWN_TICK_MS = 1000L
            const val RESET_SENT_MESSAGE = "Nếu email tồn tại, liên kết khôi phục đã được gửi"
        }
    }
