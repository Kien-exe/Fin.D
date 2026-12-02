package com.haitech.find

import android.app.Application
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FinDApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // 1. Firebase App Check chống lạm dụng Cloud Functions từ script/app giả mạo.
        //    Play Integrity trên Release; Debug provider trên Debug/Emulator
        //    (token debug in ở logcat → đăng ký trong Firebase Console nếu cần).
        val appCheck = FirebaseAppCheck.getInstance()
        if (BuildConfig.DEBUG) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }

        // 2. Firebase Crashlytics — chỉ thu thập ở Release, KHÔNG gắn PII
        //    (số tài khoản, mã OTP, số dư) vào custom keys/log.
        FirebaseCrashlytics.getInstance().apply {
            setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
            setCustomKey("use_emulator", BuildConfig.USE_FIREBASE_EMULATOR)
        }
    }
}
