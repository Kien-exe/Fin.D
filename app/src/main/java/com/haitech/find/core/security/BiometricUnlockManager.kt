package com.haitech.find.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

sealed interface BiometricAvailability {
    data object Available : BiometricAvailability

    data object NotEnrolled : BiometricAvailability

    data object HardwareUnavailable : BiometricAvailability
}

/**
 * Wrapper AndroidX BiometricPrompt cho Fin.D.
 * Hỗ trợ BIOMETRIC_STRONG (vân tay/khuôn mặt) và fallback DEVICE_CREDENTIAL
 * (PIN/Pattern/Mật khẩu của thiết bị) trong cùng một prompt.
 */
object BiometricUnlockManager {
    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun checkAvailability(context: Context): BiometricAvailability {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NotEnrolled
            else -> BiometricAvailability.HardwareUnavailable
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Mở khóa Fin.D",
        subtitle: String = "Xác thực sinh trắc học hoặc mã PIN thiết bị",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback =
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }
            }

        val promptInfo =
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
                .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}
