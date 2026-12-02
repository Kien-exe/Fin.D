package com.haitech.find.core.security

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDLogo
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.settings.findFragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom

private const val PREFS_NAME = "find_security"
private const val KEY_APP_PIN_HASH = "app_pin_hash"
private const val KEY_APP_PIN_SALT = "app_pin_salt"
private const val KEY_APP_PIN_LEGACY = "app_pin"
private const val PIN_LENGTH = 6
private const val SALT_BYTES = 16
private const val KEY_DELETE = "DEL"

private val KEYPAD_ROWS =
    listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", KEY_DELETE),
    )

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
 * Phím bàn phím số Neo-Brutalism: bề mặt viền 2.dp + bóng cứng 3.dp + hiệu ứng "ấn cơ học"
 * (dịch 3.dp khi nhấn). Touch target mặc định được đặt ≥ 48.dp bởi màn hình gọi.
 */
@Composable
private fun NeoLockKey(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val finD = LocalFinDColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) FinDBrutal.PressOffset else 0.dp,
        animationSpec = tween(durationMillis = 140),
        label = "neoLockKeyPress",
    )
    Box(
        modifier =
            modifier
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    pressOffset = pressOffset,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Lớp khóa ứng dụng: tự bật BiometricPrompt khi hiển thị,
 * fallback sang PIN nội bộ Fin.D (6 số, lưu SHA-256 + salt) hoặc Device Credential.
 *
 * Giao diện Neo-Brutalism (nền chấm bi, bàn phím số viền 2.dp + bóng cứng, icon đơn sắc).
 * Toàn bộ logic xác thực/PIN được giữ nguyên.
 */
@Composable
fun AppLockOverlay(
    visible: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val finD = LocalFinDColors.current
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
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

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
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
            FinDLogo(iconSize = 44.dp, isDarkSurface = false)

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text =
                    when (pinSetupStep) {
                        0 -> "Nhập mã PIN 6 số"
                        1 -> "Tạo mã PIN mới (6 số)"
                        else -> "Nhập lại mã PIN để xác nhận"
                    },
                style = MaterialTheme.typography.headlineSmall,
                color = finD.text,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (pinSetupStep == 0) "hoặc dùng sinh trắc học" else "Mã PIN dùng để mở khoá ứng dụng",
                style = MaterialTheme.typography.bodySmall,
                color = finD.textMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Hiển thị PIN đã nhập (ô chấm viền 2.dp đặc trưng Neo-Brutalism)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(PIN_LENGTH) { index ->
                    val filled = index < enteredPin.length
                    Box(
                        modifier =
                            Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(FinDRadii.Badge))
                                .background(if (filled) finD.primary else finD.surface)
                                .border(
                                    width = FinDBrutal.BorderWidth,
                                    color = finD.border,
                                    shape = RoundedCornerShape(FinDRadii.Badge),
                                ),
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    color = finD.error,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bàn phím số 3x4
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KEYPAD_ROWS.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(modifier = Modifier.weight(1f).height(56.dp))
                            } else {
                                NeoLockKey(
                                    modifier = Modifier.weight(1f).height(56.dp),
                                    onClick = { if (key == KEY_DELETE) onDelete() else onDigit(key) },
                                ) {
                                    if (key == KEY_DELETE) {
                                        Icon(
                                            imageVector = FinDIcons.Backspace,
                                            contentDescription = "Xoá",
                                            tint = finD.text,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = FinDNumericStyles.HeadingNumber,
                                            color = finD.text,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            NeoLockKey(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = { launchBiometric() },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = FinDIcons.Fingerprint,
                        contentDescription = null,
                        tint = finD.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Dùng sinh trắc học / PIN thiết bị",
                        style = MaterialTheme.typography.labelMedium,
                        color = finD.text,
                    )
                }
            }

            // Chỉ hiển thị gợi ý khi thiết bị có biometric/credential
            if (BiometricUnlockManager.checkAvailability(context) != BiometricAvailability.HardwareUnavailable) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Sinh trắc học khả dụng trên thiết bị này",
                    style = MaterialTheme.typography.labelSmall,
                    color = finD.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
