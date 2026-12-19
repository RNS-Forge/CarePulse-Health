package com.meditrack.app.presentation.screens.auth

import android.app.Activity
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.repository.AuthRepository
import com.meditrack.app.data.sync.FirestoreSyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val otpCode: String = "",
    val isOtpSent: Boolean = false,
    val resetEmail: String = "",
    val resetOtp: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isResetOtpSent: Boolean = false,
    val showForgotPassword: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val firebaseEnabled: Boolean = false
)

sealed class AuthEvent {
    data object Success : AuthEvent()
    data class Info(val message: String) : AuthEvent()
    data class Error(val message: String) : AuthEvent()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val firestoreSyncService: FirestoreSyncService
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(firebaseEnabled = authRepository.isFeatureEnabled))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    suspend fun hasActiveSession(): Boolean = authRepository.isLoggedInSync()

    private val _events = MutableSharedFlow<AuthEvent>()
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    fun onDisplayNameChanged(value: String) {
        _uiState.value = _uiState.value.copy(displayName = value, errorMessage = null)
    }

    fun onEmailChanged(value: String) {
        _uiState.value = _uiState.value.copy(email = value, errorMessage = null)
    }

    fun onPasswordChanged(value: String) {
        _uiState.value = _uiState.value.copy(password = value, errorMessage = null)
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.value = _uiState.value.copy(confirmPassword = value, errorMessage = null)
    }

    fun onOtpChanged(value: String) {
        _uiState.value = _uiState.value.copy(otpCode = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onEditRegistrationDetails() {
        _uiState.value = _uiState.value.copy(isOtpSent = false, otpCode = "", errorMessage = null)
    }

    fun openForgotPassword() {
        _uiState.value = _uiState.value.copy(
            showForgotPassword = true,
            resetEmail = _uiState.value.email,
            resetOtp = "",
            newPassword = "",
            confirmNewPassword = "",
            isResetOtpSent = false,
            errorMessage = null
        )
    }

    fun closeForgotPassword() {
        _uiState.value = _uiState.value.copy(showForgotPassword = false, errorMessage = null)
    }

    fun onResetEmailChanged(value: String) {
        _uiState.value = _uiState.value.copy(resetEmail = value, errorMessage = null)
    }

    fun onResetOtpChanged(value: String) {
        _uiState.value = _uiState.value.copy(resetOtp = value.filter { it.isDigit() }.take(6), errorMessage = null)
    }

    fun onNewPasswordChanged(value: String) {
        _uiState.value = _uiState.value.copy(newPassword = value, errorMessage = null)
    }

    fun onConfirmNewPasswordChanged(value: String) {
        _uiState.value = _uiState.value.copy(confirmNewPassword = value, errorMessage = null)
    }

    fun signIn() {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Email and password are required")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = authRepository.signInWithEmail(state.email.trim(), state.password)
            result.fold(
                onSuccess = {
                    if (authRepository.isFeatureEnabled) {
                        firestoreSyncService.pullFromCloud()
                        firestoreSyncService.pushAllToCloud()
                    }
                    _events.emit(AuthEvent.Success)
                },
                onFailure = {
                    val msg = it.message ?: "Sign in failed"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    _events.emit(AuthEvent.Error(msg))
                }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun sendSignUpOtp() {
        val state = _uiState.value
        val email = state.email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _uiState.value = state.copy(errorMessage = "Enter a valid email address")
            return
        }
        if (state.password.length < 6) {
            _uiState.value = state.copy(errorMessage = "Password must be at least 6 characters")
            return
        }
        if (state.password != state.confirmPassword) {
            _uiState.value = state.copy(errorMessage = "Passwords do not match")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = authRepository.sendSignUpOtp(email, state.displayName, state.password)
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isOtpSent = true, otpCode = "")
                    _events.emit(AuthEvent.Info("Verification OTP sent to $email"))
                },
                onFailure = {
                    val msg = it.message ?: "Could not send verification email"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    _events.emit(AuthEvent.Error(msg))
                }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun verifyOtpAndRegister() {
        val state = _uiState.value
        if (state.otpCode.length < 6) {
            _uiState.value = state.copy(errorMessage = "Enter the 6-digit OTP code")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = authRepository.verifySignUpOtp(state.email.trim(), state.otpCode, state.password)
            result.fold(
                onSuccess = {
                    if (authRepository.isFeatureEnabled) {
                        firestoreSyncService.pullFromCloud()
                        firestoreSyncService.pushAllToCloud()
                    }
                    _events.emit(AuthEvent.Success)
                },
                onFailure = {
                    val msg = it.message ?: "OTP verification failed"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    _events.emit(AuthEvent.Error(msg))
                }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun sendForgotPasswordOtp() {
        val state = _uiState.value
        val email = state.resetEmail.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _uiState.value = state.copy(errorMessage = "Enter a valid email address")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = authRepository.sendPasswordResetOtp(email)
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isResetOtpSent = true)
                    _events.emit(AuthEvent.Info("Password reset OTP sent to $email"))
                },
                onFailure = {
                    val msg = it.message ?: "Failed to send reset OTP"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    _events.emit(AuthEvent.Error(msg))
                }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun confirmResetPassword() {
        val state = _uiState.value
        if (state.resetOtp.length < 6) {
            _uiState.value = state.copy(errorMessage = "Enter the 6-digit OTP code")
            return
        }
        if (state.newPassword.length < 6) {
            _uiState.value = state.copy(errorMessage = "Password must be at least 6 characters")
            return
        }
        if (state.newPassword != state.confirmNewPassword) {
            _uiState.value = state.copy(errorMessage = "Passwords do not match")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = authRepository.resetPasswordWithOtp(
                email = state.resetEmail.trim(),
                otp = state.resetOtp,
                newPassword = state.newPassword
            )
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        showForgotPassword = false,
                        email = state.resetEmail.trim(),
                        password = "",
                        isResetOtpSent = false
                    )
                    _events.emit(AuthEvent.Info("Password updated! Please sign in."))
                },
                onFailure = {
                    val msg = it.message ?: "Password reset failed"
                    _uiState.value = _uiState.value.copy(errorMessage = msg)
                    _events.emit(AuthEvent.Error(msg))
                }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun signInWithGoogleInBrowser(activity: Activity) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = authRepository.signInWithGoogleInBrowser(activity)
            result.fold(
                onSuccess = {
                    firestoreSyncService.pullFromCloud()
                    firestoreSyncService.pushAllToCloud()
                    _events.emit(AuthEvent.Success)
                },
                onFailure = { _events.emit(AuthEvent.Error(it.message ?: "Google web sign in failed")) }
            )
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }
}
