package com.haitech.find.di

import com.haitech.find.BuildConfig
import com.haitech.find.features.account.data.repository.FakeAccountRepositoryImpl
import com.haitech.find.features.account.data.repository.FirebaseAccountRepositoryImpl
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.auth.data.repository.FakeAuthRepositoryImpl
import com.haitech.find.features.auth.data.repository.FirebaseAuthRepositoryImpl
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.officer.data.repository.FakeOfficerRepositoryImpl
import com.haitech.find.features.officer.data.repository.FirebaseOfficerRepositoryImpl
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import com.haitech.find.features.profile.data.repository.FakeProfileRepositoryImpl
import com.haitech.find.features.profile.data.repository.FirebaseProfileRepositoryImpl
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import com.haitech.find.features.transaction.data.repository.FakeTransactionHistoryRepositoryImpl
import com.haitech.find.features.transaction.data.repository.FirebaseTransactionHistoryRepositoryImpl
import com.haitech.find.features.transaction.data.repository.FirebaseTransactionRepositoryImpl
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Dispatcher repository: chọn Fake hay Firebase theo `BuildConfig.USE_FIREBASE_EMULATOR`.
 *
 * - Mặc định (flag = false): trả về toàn bộ `Fake*RepositoryImpl` — Dev A chạy UI không đổi.
 * - `-PuseFirebaseEmulator=true`: trả về `Firebase*RepositoryImpl` trỏ vào Emulator Suite.
 */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun provideAuthRepository(
        fake: FakeAuthRepositoryImpl,
        firebase: FirebaseAuthRepositoryImpl,
    ): AuthRepository = if (BuildConfig.USE_FIREBASE_EMULATOR) firebase else fake

    @Provides
    @Singleton
    fun provideAccountRepository(
        fake: FakeAccountRepositoryImpl,
        firebase: FirebaseAccountRepositoryImpl,
    ): AccountRepository = if (BuildConfig.USE_FIREBASE_EMULATOR) firebase else fake

    @Provides
    @Singleton
    fun provideProfileRepository(
        fake: FakeProfileRepositoryImpl,
        firebase: FirebaseProfileRepositoryImpl,
    ): ProfileRepository = if (BuildConfig.USE_FIREBASE_EMULATOR) firebase else fake

    @Provides
    @Singleton
    fun provideOfficerRepository(
        fake: FakeOfficerRepositoryImpl,
        firebase: FirebaseOfficerRepositoryImpl,
    ): OfficerRepository = if (BuildConfig.USE_FIREBASE_EMULATOR) firebase else fake

    // Transaction chưa có bản Fake — giao dịch tiền chỉ đi qua Cloud Functions.
    @Provides
    @Singleton
    fun provideTransactionRepository(firebase: FirebaseTransactionRepositoryImpl): TransactionRepository = firebase

    @Provides
    @Singleton
    fun provideTransactionHistoryRepository(
        fake: FakeTransactionHistoryRepositoryImpl,
        firebase: FirebaseTransactionHistoryRepositoryImpl,
    ): TransactionHistoryRepository = if (BuildConfig.USE_FIREBASE_EMULATOR) firebase else fake
}
