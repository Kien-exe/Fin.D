package com.haitech.find.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.UserRole
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Đích đến sau khi Splash kiểm tra session. */
sealed interface SplashDestination {
    data object Loading : SplashDestination

    data object Unauthenticated : SplashDestination

    data class Authenticated(val role: UserRole) : SplashDestination
}

@HiltViewModel
class SplashViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _destination = MutableStateFlow<SplashDestination>(SplashDestination.Loading)
        val destination: StateFlow<SplashDestination> = _destination.asStateFlow()

        fun resolveSession() {
            if (_destination.value != SplashDestination.Loading) {
                return
            }
            viewModelScope.launch {
                delay(MIN_SPLASH_DURATION_MS)
                val role = authRepository.observeCurrentUser().first()?.role
                _destination.value =
                    if (role == null) {
                        SplashDestination.Unauthenticated
                    } else {
                        SplashDestination.Authenticated(role)
                    }
            }
        }

        private companion object {
            const val MIN_SPLASH_DURATION_MS = 800L
        }
    }
