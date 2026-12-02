package com.haitech.find.features.auth.data.repository

import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.auth.domain.contract.UserProfile
import com.haitech.find.features.auth.domain.contract.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Auth repository trên Firebase Auth + Firestore.
 * Role (CUSTOMER / BANK_OFFICER) đọc từ Custom Claim trong JWT —
 * login luôn force-refresh token để nhận claim mới nhất.
 */
@Singleton
class FirebaseAuthRepositoryImpl
    @Inject
    constructor(
        private val firebaseAuth: FirebaseAuth,
        private val firestore: FirebaseFirestore,
    ) : AuthRepository {
        override fun observeCurrentUser(): Flow<UserProfile?> =
            callbackFlow {
                val listener =
                    FirebaseAuth.AuthStateListener { auth ->
                        val currentUser = auth.currentUser
                        if (currentUser == null) {
                            trySend(null)
                        } else {
                            launch {
                                trySend(
                                    fetchUserProfileWithClaims(
                                        currentUser.uid,
                                        forceRefreshToken = false,
                                    ),
                                )
                            }
                        }
                    }
                firebaseAuth.addAuthStateListener(listener)
                awaitClose { firebaseAuth.removeAuthStateListener(listener) }
            }

        override suspend fun login(
            email: String,
            password: String,
        ): FinDResult<UserProfile> =
            try {
                val authResult = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
                val uid =
                    authResult.user?.uid
                        ?: return FinDResult.Failure(FinDError.Unknown("Không lấy được phiên đăng nhập."))

                // Bắt buộc force-refresh token để nhận Custom Claims mới nhất
                val profile =
                    fetchUserProfileWithClaims(uid, forceRefreshToken = true)
                        ?: return FinDResult.Failure(FinDError.UnauthorizedRole)

                FinDResult.Success(profile)
            } catch (e: FirebaseAuthException) {
                FinDResult.Failure(e.toFinDError("Email hoặc mật khẩu không đúng."))
            } catch (e: FirebaseException) {
                FinDResult.Failure(e.toFinDError())
            } catch (e: java.io.IOException) {
                FinDResult.Failure(e.toFinDError())
            }

        override suspend fun resetPassword(email: String): FinDResult<Unit> =
            try {
                firebaseAuth.sendPasswordResetEmail(email.trim()).await()
                FinDResult.Success(Unit)
            } catch (e: FirebaseException) {
                // Không tiết lộ email có tồn tại hay không (chống User Enumeration)
                Log.w(TAG, "sendPasswordResetEmail failed", e)
                FinDResult.Success(Unit)
            } catch (e: java.io.IOException) {
                Log.w(TAG, "sendPasswordResetEmail network error", e)
                FinDResult.Success(Unit)
            }

        override suspend fun logout(): FinDResult<Unit> {
            firebaseAuth.signOut()
            return FinDResult.Success(Unit)
        }

        private suspend fun fetchUserProfileWithClaims(
            uid: String,
            forceRefreshToken: Boolean,
        ): UserProfile? {
            val user = firebaseAuth.currentUser ?: return null
            val tokenResult = fetchIdTokenOrNull(user, forceRefreshToken) ?: return null
            val claimRole = tokenResult.claims["role"] as? String

            val role =
                when (claimRole) {
                    "BANK_OFFICER" -> UserRole.BANK_OFFICER
                    "CUSTOMER" -> UserRole.CUSTOMER
                    else -> return null // Chặn truy cập nếu chưa có Custom Claim hợp lệ
                }

            val doc = fetchUserDocOrNull(uid)?.takeIf { it.exists() } ?: return null

            val ekyc =
                runCatching {
                    EkycStatus.valueOf(doc.getString(FIELD_EKYC_STATUS) ?: EkycStatus.UNVERIFIED.name)
                }.getOrDefault(EkycStatus.UNVERIFIED)

            return UserProfile(
                uid = uid,
                fullName = doc.getString(FIELD_FULL_NAME).orEmpty(),
                email = doc.getString(FIELD_EMAIL) ?: user.email.orEmpty(),
                phone = doc.getString(FIELD_PHONE).orEmpty(),
                role = role,
                ekycStatus = ekyc,
                ekycFaceImageUrl = doc.getString(FIELD_EKYC_FACE_URL),
            )
        }

        private suspend fun fetchIdTokenOrNull(
            user: FirebaseUser,
            forceRefreshToken: Boolean,
        ): GetTokenResult? =
            try {
                user.getIdToken(forceRefreshToken).await()
            } catch (e: FirebaseException) {
                Log.w(TAG, "getIdToken failed", e)
                firebaseAuth.signOut()
                null
            } catch (e: java.io.IOException) {
                Log.w(TAG, "getIdToken network error", e)
                null
            }

        private suspend fun fetchUserDocOrNull(uid: String): DocumentSnapshot? =
            try {
                firestore.collection(COLLECTION_USERS).document(uid).get().await()
            } catch (e: FirebaseException) {
                Log.w(TAG, "fetch user doc failed", e)
                null
            } catch (e: java.io.IOException) {
                Log.w(TAG, "fetch user doc network error", e)
                null
            }

        private companion object {
            const val TAG = "FirebaseAuthRepo"
            const val COLLECTION_USERS = "users"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FIELD_EKYC_FACE_URL = "ekycFaceImageUrl"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
        }
    }
