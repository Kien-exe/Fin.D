package com.haitech.find.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.haitech.find.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Provide các singleton Firebase SDK.
 * - `USE_FIREBASE_EMULATOR == true`: trỏ về Emulator Suite (10.0.2.2).
 * - `false` (mặc định): môi trường thật `find-353a4`, Cloud Functions region
 *   `asia-southeast1` (Singapore) để giảm latency cho user Việt Nam.
 */
@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {
    // 10.0.2.2 = host loopback của PC khi chạy trong Android emulator.
    // Máy thật: build với `-PfirebaseEmulatorHost=127.0.0.1` + `adb reverse`.
    private val emulatorHost: String
        get() = BuildConfig.FIREBASE_EMULATOR_HOST.ifBlank { "10.0.2.2" }
    private const val FUNCTIONS_REGION = "asia-southeast1"

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth =
        FirebaseAuth.getInstance().apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) {
                useEmulator(emulatorHost, 9099)
            }
        }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore =
        FirebaseFirestore.getInstance().apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) {
                useEmulator(emulatorHost, 8180)
            }
            firestoreSettings =
                FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
        }

    @Provides
    @Singleton
    fun provideFirebaseFunctions(): FirebaseFunctions =
        FirebaseFunctions.getInstance(FUNCTIONS_REGION).apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) {
                useEmulator(emulatorHost, 5001)
            }
        }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage =
        FirebaseStorage.getInstance().apply {
            if (BuildConfig.USE_FIREBASE_EMULATOR) {
                useEmulator(emulatorHost, 9199)
            }
        }
}
