package com.haitech.find.di

import com.haitech.find.BuildConfig
import com.haitech.find.features.account.data.repository.FakeAccountRepositoryImpl
import com.haitech.find.features.account.data.repository.FirebaseAccountRepositoryImpl
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.aichat.data.repository.FakeAiChatRepositoryImpl
import com.haitech.find.features.aichat.data.repository.FirebaseAiChatRepositoryImpl
import com.haitech.find.features.aichat.domain.contract.AiChatRepository
import com.haitech.find.features.auth.data.repository.FakeAuthRepositoryImpl
import com.haitech.find.features.auth.data.repository.FirebaseAuthRepositoryImpl
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.branchmap.data.repository.FakeBranchMapRepositoryImpl
import com.haitech.find.features.branchmap.data.repository.FirebaseBranchMapRepositoryImpl
import com.haitech.find.features.branchmap.domain.contract.BranchMapRepository
import com.haitech.find.features.ekyc.data.repository.FakeEkycRepositoryImpl
import com.haitech.find.features.ekyc.data.repository.FirebaseEkycRepositoryImpl
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import com.haitech.find.features.officer.data.repository.FakeOfficerRepositoryImpl
import com.haitech.find.features.officer.data.repository.FirebaseOfficerRepositoryImpl
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import com.haitech.find.features.payment.data.repository.FakePaymentGatewayRepositoryImpl
import com.haitech.find.features.payment.data.repository.FirebasePaymentGatewayRepositoryImpl
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.profile.data.repository.FakeProfileRepositoryImpl
import com.haitech.find.features.profile.data.repository.FirebaseProfileRepositoryImpl
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import com.haitech.find.features.transaction.data.repository.FakeTransactionHistoryRepositoryImpl
import com.haitech.find.features.transaction.data.repository.FirebaseTransactionHistoryRepositoryImpl
import com.haitech.find.features.transaction.data.repository.FirebaseTransactionRepositoryImpl
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transfer.data.repository.FakeRecipientRepositoryImpl
import com.haitech.find.features.transfer.data.repository.FirebaseRecipientRepositoryImpl
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import com.haitech.find.features.utilities.data.repository.FakeUtilityRepositoryImpl
import com.haitech.find.features.utilities.data.repository.FirebaseUtilityRepositoryImpl
import com.haitech.find.features.utilities.domain.contract.UtilityRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Dispatcher repository: chọn Fake hay Firebase theo backend flag.
 *
 * - Mặc định (cả 2 flag = false): trả về toàn bộ `Fake*RepositoryImpl` — Dev A chạy UI không đổi.
 * - `-PuseFirebaseEmulator=true`: `Firebase*RepositoryImpl` trỏ vào Emulator Suite.
 * - `-PuseFirebaseProd=true`: `Firebase*RepositoryImpl` trỏ PRODUCTION find-353a4 (demo máy thật).
 */
@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // Dispatcher repo — 1 provider/repo là chủ đích
object RepositoryModule {
    /** Backend Firebase thật: Emulator Suite (-PuseFirebaseEmulator) hoặc Production (-PuseFirebaseProd). */
    private fun useFirebaseBackend(): Boolean = BuildConfig.USE_FIREBASE_EMULATOR || BuildConfig.USE_FIREBASE_PROD

    @Provides
    @Singleton
    fun provideAuthRepository(
        fake: FakeAuthRepositoryImpl,
        firebase: FirebaseAuthRepositoryImpl,
    ): AuthRepository = if (useFirebaseBackend()) firebase else fake

    @Provides
    @Singleton
    fun provideAccountRepository(
        fake: FakeAccountRepositoryImpl,
        firebase: FirebaseAccountRepositoryImpl,
    ): AccountRepository = if (useFirebaseBackend()) firebase else fake

    @Provides
    @Singleton
    fun provideProfileRepository(
        fake: FakeProfileRepositoryImpl,
        firebase: FirebaseProfileRepositoryImpl,
    ): ProfileRepository = if (useFirebaseBackend()) firebase else fake

    @Provides
    @Singleton
    fun provideOfficerRepository(
        fake: FakeOfficerRepositoryImpl,
        firebase: FirebaseOfficerRepositoryImpl,
    ): OfficerRepository = if (useFirebaseBackend()) firebase else fake

    // Transaction chưa có bản Fake — giao dịch tiền chỉ đi qua Cloud Functions.
    @Provides
    @Singleton
    fun provideTransactionRepository(firebase: FirebaseTransactionRepositoryImpl): TransactionRepository = firebase

    @Provides
    @Singleton
    fun provideTransactionHistoryRepository(
        fake: FakeTransactionHistoryRepositoryImpl,
        firebase: FirebaseTransactionHistoryRepositoryImpl,
    ): TransactionHistoryRepository = if (useFirebaseBackend()) firebase else fake

    // Danh bạ người nhận — Firebase khi chạy Emulator/Production (flag),
    // Fake cho bản build không flag (preview UI không cần backend).
    @Provides
    @Singleton
    fun provideRecipientRepository(
        fake: FakeRecipientRepositoryImpl,
        firebase: FirebaseRecipientRepositoryImpl,
    ): RecipientRepository = if (useFirebaseBackend()) firebase else fake

    // eKYC + cổng thanh toán — Firebase khi chạy Emulator,
    // Fake cho bản build không flag (preview UI).
    @Provides
    @Singleton
    fun provideEkycRepository(
        fake: FakeEkycRepositoryImpl,
        firebase: FirebaseEkycRepositoryImpl,
    ): EkycRepository = if (useFirebaseBackend()) firebase else fake

    @Provides
    @Singleton
    fun providePaymentGatewayRepository(
        fake: FakePaymentGatewayRepositoryImpl,
        firebase: FirebasePaymentGatewayRepositoryImpl,
    ): PaymentGatewayRepository = if (useFirebaseBackend()) firebase else fake

    // Bản đồ chi nhánh + tiện ích — Firebase khi chạy Emulator/Production,
    // Fake cho bản build không flag (preview UI).
    @Provides
    @Singleton
    fun provideBranchMapRepository(
        fake: FakeBranchMapRepositoryImpl,
        firebase: FirebaseBranchMapRepositoryImpl,
    ): BranchMapRepository = if (useFirebaseBackend()) firebase else fake

    @Provides
    @Singleton
    fun provideUtilityRepository(
        fake: FakeUtilityRepositoryImpl,
        firebase: FirebaseUtilityRepositoryImpl,
    ): UtilityRepository = if (useFirebaseBackend()) firebase else fake

    // AI Chatbot — Firebase chatWithAssistant (Gemini + fallback
    // rule-based server-side) khi chạy Emulator/Production; Fake cho bản build không flag.
    @Provides
    @Singleton
    fun provideAiChatRepository(
        fake: FakeAiChatRepositoryImpl,
        firebase: FirebaseAiChatRepositoryImpl,
    ): AiChatRepository = if (useFirebaseBackend()) firebase else fake
}
