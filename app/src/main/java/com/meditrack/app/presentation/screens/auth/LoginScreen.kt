package com.meditrack.app.presentation.screens.auth

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CarePulsePrimaryButton
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.DancingScriptFontFamily
import com.meditrack.app.presentation.theme.MediTrackTheme

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit = onLoginSuccess,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var googleSignInError by remember { mutableStateOf<String?>(null) }
    val isDark = isCarePulseDark()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthEvent.Success -> onLoginSuccess()
                is AuthEvent.Info -> snackbarHostState.showSnackbar(event.message)
                is AuthEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(googleSignInError) {
        googleSignInError?.let {
            snackbarHostState.showSnackbar(it)
            googleSignInError = null
        }
    }

    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentTeal,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        focusedLabelColor = accentTeal
    )

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        CarePulseBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "CarePulse",
                    fontFamily = DancingScriptFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 52.sp,
                    color = accentTeal
                )
                Text(
                    text = "Health",
                    fontFamily = DancingScriptFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    color = titleCol
                )

                Spacer(modifier = Modifier.height(24.dp))

                CarePulseGlassCard {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text(
                            text = "Welcome Back",
                            style = MaterialTheme.typography.headlineSmall,
                            color = titleCol,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Sign in to unlock AI Prescription Scanner, weekly email reports, and cloud sync.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = subCol
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = uiState.email,
                            onValueChange = viewModel::onEmailChanged,
                            label = { Text("Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Email input" },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = uiState.password,
                            onValueChange = viewModel::onPasswordChanged,
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Password input" },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = viewModel::openForgotPassword) {
                                Text(
                                    text = "Forgot Password?",
                                    color = accentTeal,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage!!,
                                color = CarePulseRose,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }

                        CarePulsePrimaryButton(
                            text = "Sign In",
                            onClick = viewModel::signIn,
                            isLoading = uiState.isLoading
                        )

                        if (uiState.firebaseEnabled) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    val activity = context as? Activity
                                    if (activity == null) {
                                        googleSignInError = "Unable to start browser sign-in from this context"
                                        return@OutlinedButton
                                    }
                                    viewModel.signInWithGoogleInBrowser(activity)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = titleCol)
                            ) {
                                Text(
                                    text = "Continue with Google",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(
                            onClick = onNavigateToRegister,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Don't have an account? Create one",
                                color = accentTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(
                            onClick = onContinueAsGuest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Continue without signing in",
                                color = subCol,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showForgotPassword) {
        AlertDialog(
            onDismissRequest = viewModel::closeForgotPassword,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = if (uiState.isResetOtpSent) "Verify OTP & Reset" else "Forgot Password",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = uiState.resetEmail,
                        onValueChange = viewModel::onResetEmailChanged,
                        label = { Text("Account Email") },
                        enabled = !uiState.isResetOtpSent,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (uiState.isResetOtpSent) {
                        OutlinedTextField(
                            value = uiState.resetOtp,
                            onValueChange = viewModel::onResetOtpChanged,
                            label = { Text("6-Digit OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = uiState.newPassword,
                            onValueChange = viewModel::onNewPasswordChanged,
                            label = { Text("New Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = uiState.confirmNewPassword,
                            onValueChange = viewModel::onConfirmNewPasswordChanged,
                            label = { Text("Confirm New Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.errorMessage!!,
                            color = CarePulseRose,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isLoading,
                    onClick = {
                        if (uiState.isResetOtpSent) {
                            viewModel.confirmResetPassword()
                        } else {
                            viewModel.sendForgotPasswordOtp()
                        }
                    }
                ) {
                    Text(
                        text = when {
                            uiState.isLoading -> "Please wait..."
                            uiState.isResetOtpSent -> "Reset Password"
                            else -> "Send OTP"
                        },
                        color = accentTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::closeForgotPassword) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    MediTrackTheme {
        LoginScreen(onNavigateToRegister = {}, onLoginSuccess = {})
    }
}
