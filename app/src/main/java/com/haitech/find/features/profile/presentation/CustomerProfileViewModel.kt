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
)

data class ProfileFeedback(
    val message: String,
    val isError: Boolean = false,
)

@HiltViewModel
class CustomerProfileViewModel
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<CustomerProfile>>(UiState.Loading)
        val uiState: StateFlow<UiState<CustomerProfile>> = _uiState.asStateFlow()

        private val _isEditing = MutableStateFlow(false)
        val isEditing: StateFlow<Boolean> = _isEditing.asStateFlow()

        private val _form = MutableStateFlow(ProfileForm())
        val form: StateFlow<ProfileForm> = _form.asStateFlow()

        private val _feedback = MutableStateFlow<ProfileFeedback?>(null)
        val feedback: StateFlow<ProfileFeedback?> = _feedback.asStateFlow()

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
                    )
                when (val result = profileRepository.updateProfile(updated)) {
                    is FinDResult.Success -> {
                        loadedProfile = result.data
                        _uiState.value = UiState.Success(result.data)
                        _isEditing.value = false
                        _feedback.value = ProfileFeedback(message = "Cập nhật hồ sơ thành công")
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

        /** Gửi email đặt lại mật khẩu tới email của tài khoản đang đăng nhập. */
        fun sendPasswordResetEmail() {
            val email = loadedProfile?.email?.trim().orEmpty()
            if (email.isEmpty()) {
                _feedback.value =
                    ProfileFeedback(message = "Không tìm thấy email tài khoản", isError = true)
                return
            }
            viewModelScope.launch {
                when (val result = authRepository.resetPassword(email)) {
                    is FinDResult.Success ->
                        _feedback.value =
                            ProfileFeedback(message = "Đã gửi liên kết đặt lại mật khẩu tới $email")
                    is FinDResult.Failure ->
                        _feedback.value =
                            ProfileFeedback(
                                message = result.error.toUiMessage(),
                                isError = true,
                            )
                }
            }
        }

        fun consumeFeedback() {
            _feedback.value = null
        }
    }
