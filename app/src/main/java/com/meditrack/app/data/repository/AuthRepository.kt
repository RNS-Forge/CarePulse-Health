package com.meditrack.app.data.repository

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.meditrack.app.BuildConfig
import com.meditrack.app.data.local.dao.AuthAccountDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.local.entity.AuthAccountEntity
import com.meditrack.app.data.local.entity.UserEntity
import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.remote.EmailService
import com.meditrack.app.data.remote.SupabaseSyncRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private data class PendingSignUpOtp(
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val otp: String,
    val expiresAtMillis: Long
)

private data class PendingResetOtp(
    val email: String,
    val otp: String,
    val expiresAtMillis: Long
)

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authAccountDao: AuthAccountDao,
    private val userDao: UserDao,
    private val appPreferences: AppPreferences,
    private val emailService: EmailService,
    private val supabaseSyncRepository: SupabaseSyncRepository
) {
    val isFeatureEnabled: Boolean = BuildConfig.FEATURE_FIREBASE

    private val firebaseAuth: FirebaseAuth? by lazy {
        if (!isFeatureEnabled) return@lazy null
        runCatching {
            FirebaseApp.initializeApp(context)
            FirebaseAuth.getInstance()
        }.getOrNull()
    }

    private var pendingSignUp: PendingSignUpOtp? = null
    private var pendingReset: PendingResetOtp? = null
    private val random = SecureRandom()

    val currentUser: FirebaseUser?
        get() = firebaseAuth?.currentUser

    val isLoggedInFlow: Flow<Boolean> = appPreferences.state.map { prefs ->
        !prefs.loggedInEmail.isNullOrBlank() || (isFeatureEnabled && currentUser != null)
    }

    val loggedInEmailFlow: Flow<String?> = appPreferences.state.map { prefs ->
        prefs.loggedInEmail ?: currentUser?.email
    }

    suspend fun isLoggedInSync(): Boolean = isLoggedInFlow.first()

    suspend fun currentEmailSync(): String? = loggedInEmailFlow.first()

    suspend fun sendSignUpOtp(
        email: String,
        displayName: String,
        password: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val existing = authAccountDao.getAccountByEmail(cleanEmail)
            ?: supabaseSyncRepository.fetchAccount(cleanEmail)
        if (existing != null && existing.isVerified) {
            return@withContext Result.failure(IllegalStateException("An account with this email already exists"))
        }

        val otp = generateOtp()
        val hash = hashPassword(cleanEmail, password)
        val name = displayName.trim().ifBlank { cleanEmail.substringBefore("@") }

        pendingSignUp = PendingSignUpOtp(
            email = cleanEmail,
            displayName = name,
            passwordHash = hash,
            otp = otp,
            expiresAtMillis = System.currentTimeMillis() + OTP_TTL_MILLIS
        )

        emailService.sendOtpEmail(
            toEmail = cleanEmail,
            otp = otp,
            purposeTitle = "Verify Your Email",
            purposeSubtitle = "Use the verification code below to complete your CarePulse Health sign up."
        )
    }

    suspend fun verifySignUpOtp(
        email: String,
        otp: String,
        rawPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val pending = pendingSignUp
            ?: return@withContext Result.failure(IllegalStateException("No pending OTP found. Please request a new code."))

        if (pending.email != cleanEmail) {
            return@withContext Result.failure(IllegalArgumentException("Email does not match the OTP request"))
        }
        if (System.currentTimeMillis() > pending.expiresAtMillis) {
            return@withContext Result.failure(IllegalStateException("OTP expired. Please request a new code."))
        }
        if (pending.otp != otp.trim()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid verification code"))
        }

        val account = AuthAccountEntity(
            email = cleanEmail,
            displayName = pending.displayName,
            passwordHash = pending.passwordHash,
            isVerified = true
        )
        authAccountDao.insertAccount(account)
        supabaseSyncRepository.upsertAccount(account)

        if (isFeatureEnabled) {
            runCatching {
                firebaseAuth?.createUserWithEmailAndPassword(cleanEmail, rawPassword)?.await()
            }
        }

        activateUserSession(cleanEmail, pending.displayName)
        supabaseSyncRepository.upsertProfile(cleanEmail, pending.displayName, userDao.getUserSync()?.dateOfBirth)
        supabaseSyncRepository.pushAllForUser(cleanEmail)
        pendingSignUp = null
        Result.success(Unit)
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val localAccount = authAccountDao.getAccountByEmail(cleanEmail)
            ?: supabaseSyncRepository.fetchAccount(cleanEmail)?.also { remoteAcc ->
                authAccountDao.insertAccount(remoteAcc)
            }
        if (localAccount != null) {
            if (!localAccount.isVerified) {
                return@withContext Result.failure(IllegalStateException("Email is not verified yet"))
            }
            if (localAccount.passwordHash != hashPassword(cleanEmail, password)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid email or password"))
            }
            activateUserSession(cleanEmail, localAccount.displayName)
            supabaseSyncRepository.pullAllForUser(cleanEmail)
            supabaseSyncRepository.pushAllForUser(cleanEmail)
            if (isFeatureEnabled) {
                runCatching { firebaseAuth?.signInWithEmailAndPassword(cleanEmail, password)?.await() }
            }
            return@withContext Result.success(Unit)
        }

        if (!isFeatureEnabled) {
            return@withContext Result.failure(IllegalStateException("No account found for $cleanEmail. Please sign up first."))
        }
        val auth = firebaseAuth ?: return@withContext Result.failure(IllegalStateException("Authentication service unavailable"))
        runCatching {
            auth.signInWithEmailAndPassword(cleanEmail, password).await()
            activateUserSession(cleanEmail, auth.currentUser?.displayName ?: cleanEmail.substringBefore("@"))
        }
    }

    suspend fun sendPasswordResetOtp(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val account = authAccountDao.getAccountByEmail(cleanEmail)
            ?: supabaseSyncRepository.fetchAccount(cleanEmail)?.also { remoteAcc ->
                authAccountDao.insertAccount(remoteAcc)
            }
        if (account == null) {
            if (isFeatureEnabled && firebaseAuth != null) {
                return@withContext runCatching {
                    firebaseAuth!!.sendPasswordResetEmail(cleanEmail).await()
                    Unit
                }
            }
            return@withContext Result.failure(IllegalStateException("No account found for $cleanEmail"))
        }

        val otp = generateOtp()
        pendingReset = PendingResetOtp(
            email = cleanEmail,
            otp = otp,
            expiresAtMillis = System.currentTimeMillis() + OTP_TTL_MILLIS
        )

        emailService.sendOtpEmail(
            toEmail = cleanEmail,
            otp = otp,
            purposeTitle = "Reset Your Password",
            purposeSubtitle = "Enter this code in CarePulse Health to reset your password."
        )
    }

    suspend fun resetPasswordWithOtp(
        email: String,
        otp: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val pending = pendingReset
            ?: return@withContext Result.failure(IllegalStateException("No reset OTP requested"))

        if (pending.email != cleanEmail) {
            return@withContext Result.failure(IllegalArgumentException("Email does not match reset request"))
        }
        if (System.currentTimeMillis() > pending.expiresAtMillis) {
            return@withContext Result.failure(IllegalStateException("Reset OTP expired. Request a new code."))
        }
        if (pending.otp != otp.trim()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid reset OTP"))
        }

        val newHash = hashPassword(cleanEmail, newPassword)
        authAccountDao.updatePasswordHash(cleanEmail, newHash)
        val updatedAccount = authAccountDao.getAccountByEmail(cleanEmail)
        if (updatedAccount != null) {
            supabaseSyncRepository.upsertAccount(updatedAccount)
        }
        pendingReset = null
        Result.success(Unit)
    }

    suspend fun signInWithGoogle(idToken: String): Result<Unit> {
        if (!isFeatureEnabled) return Result.failure(IllegalStateException("Firebase feature is disabled"))
        val auth = firebaseAuth ?: return Result.failure(IllegalStateException("Firebase not initialized"))
        return runCatching {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential).await()
            val userEmail = auth.currentUser?.email
            if (!userEmail.isNullOrBlank()) {
                activateUserSession(userEmail, auth.currentUser?.displayName ?: userEmail.substringBefore("@"))
            }
        }
    }

    suspend fun signInWithGoogleInBrowser(activity: Activity): Result<Unit> {
        if (!isFeatureEnabled) return Result.failure(IllegalStateException("Firebase feature is disabled"))
        val auth = firebaseAuth ?: return Result.failure(IllegalStateException("Firebase not initialized"))
        return runCatching {
            val pending = auth.pendingAuthResult
            if (pending != null) {
                pending.await()
            } else {
                val provider = OAuthProvider.newBuilder("google.com").build()
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val userEmail = auth.currentUser?.email
            if (!userEmail.isNullOrBlank()) {
                activateUserSession(userEmail, auth.currentUser?.displayName ?: userEmail.substringBefore("@"))
            }
        }
    }

    suspend fun signOut() {
        withContext(Dispatchers.IO) {
            firebaseAuth?.signOut()
            appPreferences.setLoggedInEmail(null)
            val currentProfile = userDao.getUserSync()
            if (currentProfile != null && currentProfile.email != null) {
                userDao.insertUser(currentProfile.copy(email = null))
            }
        }
    }

    private suspend fun activateUserSession(email: String, displayName: String) {
        val currentProfile = userDao.getUserSync() ?: UserEntity()
        userDao.insertUser(
            currentProfile.copy(
                id = 1,
                email = email,
                displayName = if (currentProfile.displayName == "User" || currentProfile.displayName.isBlank()) {
                    displayName
                } else {
                    currentProfile.displayName
                }
            )
        )
        appPreferences.setLoggedInEmail(email)
    }

    private fun generateOtp(): String = (100000 + random.nextInt(900000)).toString()

    private fun hashPassword(email: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$email::$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val OTP_TTL_MILLIS = 10L * 60L * 1000L
    }
}
