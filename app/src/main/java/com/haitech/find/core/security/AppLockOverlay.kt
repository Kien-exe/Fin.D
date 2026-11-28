package com.haitech.find.core.security

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom

private const val PREFS_NAME = "find_security"
private const val KEY_APP_PIN_HASH = "app_pin_hash"
private const val KEY_APP_PIN_SALT = "app_pin_salt"
private const val KEY_APP_PIN_LEGACY = "app_pin"
private const val PIN_LENGTH = 6
private const val SALT_BYTES = 16

private val secureRandom = SecureRandom()

private fun hashPin(
    pin: String,
    salt: String,
): String {
    val digest = MessageDigest.getInstance("SHA-256")
    return digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8)).joinToString("") { byte ->
        "%02x".format(byte.toInt() and 0xFF)
    }
}

private fun generateSalt(): String {
    val bytes = ByteArray(SALT_BYTES)
    secureRandom.nextBytes(bytes)
    return bytes.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}

/** Trả về cặp (salt, hash) của PIN đã lưu, tự migrate PIN plaintext cũ nếu có. */
private fun loadPinHash(context: Context): Pair<String, String>? {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val salt = prefs.getString(KEY_APP_PIN_SALT, null)
    val hash = prefs.getString(KEY_APP_PIN_HASH, null)
    if (salt != null && hash != null) {
        return salt to hash
    }
    // Migration: PIN plaintext thời Sprint 2 đầu → hash rồi xóa bản rõ
    val legacyPin = prefs.getString(KEY_APP_PIN_LEGACY, null)
    if (legacyPin != null) {
        val newSalt = generateSalt()
        savePinHash(context, newSalt, hashPin(legacyPin, newSalt))
        prefs.edit().remove(KEY_APP_PIN_LEGACY).apply()
        return newSalt to hashPin(legacyPin, newSalt)
    }
    return null
}

private fun savePinHash(
    context: Context,
    salt: String,
    hash: String,
) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString(KEY_APP_PIN_SALT, salt)
        .putString(KEY_APP_PIN_HASH, hash)
        .apply()
}

private fun verifyPin(
    context: Context,
    pin: String,
): Boolean {
    val (salt, expectedHash) = loadPinHash(context) ?: return false
    return hashPin(pin, salt) == expectedHash
}

/**
 * Lớp khóa ứng dụng: tự bật BiometricPrompt khi hiển thị,
 * fallback sang PIN nội bộ Fin.D (6 số, lưu SHA-256 + salt) hoặc Device Credential.
 */
@Composable
fun AppLockOverlay(
    visible: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    // 0=unlock (đã có PIN), 1=enter new, 2=confirm new
    var pinSetupStep by remember { mutableStateOf(if (loadPinHash(context) == null) 1 else 0) }
    var enteredPin by remember { mutableStateOf("") }
    var firstPinEntry by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    fun launchBiometric() {
        val act = activity ?: return
        if (BiometricUnlockManager.checkAvailability(act) == BiometricAvailability.Available) {
            BiometricUnlockManager.authenticate(
                activity = act,
                onSuccess = onUnlocked,
                onError = { errorMessage = it },
            )
        }
    }

    LaunchedEffect(Unit) {
        // Chưa cấu hình PIN và thiết bị không có biometric/credential → không có gì để xác thực
        if (loadPinHash(context) == null &&
            BiometricUnlockManager.checkAvailability(context) != BiometricAvailability.Available
        ) {
            onUnlocked()
            return@LaunchedEffect
        }
        launchBiometric()
    }

    fun onDigit(digit: String) {
        if (enteredPin.length >= PIN_LENGTH) return
        enteredPin += digit
        errorMessage = null
        if (enteredPin.length == PIN_LENGTH) {
            when (pinSetupStep) {
                0 -> {
                    if (verifyPin(context, enteredPin)) {
                        onUnlocked()
                    } else if (loadPinHash(context) == null) {
                        // PIN bị xóa giữa chừng → chuyển sang tạo mới
                        pinSetupStep = 1
                        enteredPin = ""
                    } else {
                        errorMessage = "Mã PIN không đúng"
                        enteredPin = ""
                    }
                }
                1 -> {
                    firstPinEntry = enteredPin
                    enteredPin = ""
                    pinSetupStep = 2
                }
                2 -> {
                    if (enteredPin == firstPinEntry) {
                        val salt = generateSalt()
                        savePinHash(context, salt, hashPin(enteredPin, salt))
                        onUnlocked()
                    } else {
                        errorMessage = "Mã PIN xác nhận không khớp"
                        pinSetupStep = 1
                        enteredPin = ""
                    }
                }
            }
        }
    }

    fun onDelete() {
        if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
    }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            // Shake 150ms khi nhập sai PIN
            repeat(3) {
                shakeOffset.animateTo(12f, tween(50))
                shakeOffset.animateTo(-12f, tween(50))
            }
            shakeOffset.animateTo(0f, tween(50))
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .graphicsLayer { translationX = shakeOffset.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Fin.D",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text =
                    when (pinSetupStep) {
                        0 -> "Nhập mã PIN 6 số hoặc dùng sinh trắc học"
                        1 -> "Tạo mã PIN mới (6 số)"
                        else -> "Nhập lại mã PIN để xác nhận"
                    },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )

            // Hiển thị PIN đã nhập (dạng chấm)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(PIN_LENGTH) { index ->
                    Box(
                        modifier =
                            Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index < enteredPin.length) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            // Keypad 3x4
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            keys.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Box(modifier = Modifier.size(72.dp, 56.dp))
                        } else {
                            Button(
                                onClick = {
                                    if (key == "⌫") onDelete() else onDigit(key)
                                },
                                modifier = Modifier.size(72.dp, 56.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(key, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }

            TextButton(onClick = { launchBiometric() }, modifier = Modifier.padding(top = 16.dp)) {
                Text("Dùng sinh trắc học / PIN thiết bị")
            }

            // Chỉ cho phép bỏ qua PIN nếu thiết bị có biometric/credential
            if (BiometricUnlockManager.checkAvailability(context) != BiometricAvailability.HardwareUnavailable) {
                Text(
                    text = "Sinh trắc học khả dụng trên thiết bị này",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
