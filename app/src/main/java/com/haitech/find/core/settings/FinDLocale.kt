package com.haitech.find.core.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import java.util.Locale

/**
 * Bọc toàn bộ cây Compose bằng một [Context] đã đổi Locale để `stringResource(...)` trả về
 * đúng chuỗi VI/EN ngay lập tức — KHÔNG cần `AppCompatDelegate`, KHÔNG recreate Activity
 * (nên không mất trạng thái màn hình hay làm bật lại lớp khoá app).
 *
 * Cách hoạt động: cung cấp [LocalContext] = [LocalizedContextWrapper] (chỉ ghi đè `resources`)
 * và [LocalConfiguration] tương ứng để Compose biết cần đọc lại chuỗi khi ngôn ngữ đổi.
 */
@Composable
fun FinDLocaleProvider(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val localizedContext =
        remember(context, language) {
            LocalizedContextWrapper(
                base = context,
                configuration = localizedConfiguration(context.resources.configuration, language),
            )
        }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
    ) {
        content()
    }
}

/** [Context] bao ngoài chỉ để trả về `resources` theo Locale đã chọn, giữ nguyên chuỗi context gốc. */
private class LocalizedContextWrapper(
    private val base: Context,
    configuration: Configuration,
) : ContextWrapper(base) {
    private val localizedContext: Context = base.createConfigurationContext(configuration)

    override fun getResources() = localizedContext.resources
}

private fun localizedConfiguration(
    base: Configuration,
    language: AppLanguage,
): Configuration =
    Configuration(base).apply {
        val locale = Locale(language.tag)
        setLocale(locale)
        setLayoutDirection(locale)
    }

/**
 * Lần ngược chuỗi [ContextWrapper] để lấy [FragmentActivity] gốc — cần cho BiometricPrompt
 * sau khi [LocalContext] bị bọc bởi [LocalizedContextWrapper].
 */
fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context? = this
    while (current != null) {
        if (current is FragmentActivity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}
