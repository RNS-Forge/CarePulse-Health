package com.meditrack.app.presentation.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
fun RegisterScreen(
    onNavigateBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isCarePulseDark()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthEvent.Success -> onRegisterSuccess()
                is AuthEvent.Info -> snackbarHostState.showSnackbar(event.message)
                is AuthEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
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
                            text = if (uiState.isOtpSent) "Verify Email OTP" else "Create Account",
                            style = MaterialTheme.typography.headlineSmall,
                            color = titleCol,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (uiState.isOtpSent) {
                                "Enter the 6-digit verification code sent to ${uiState.email.trim()}."
                            } else {
                                "Join CarePulse Health with email OTP verification."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = subCol
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (!uiState.isOtpSent) {
                            OutlinedTextField(
                                value = uiState.displayName,
                                onValueChange = viewModel::onDisplayNameChanged,
                                label = { Text("Full Name") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Register name input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = uiState.email,
                                onValueChange = viewModel::onEmailChanged,
                                label = { Text("Email") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Register email input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = uiState.password,
                                onValueChange = viewModel::onPasswordChanged,
                                label = { Text("Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Register password input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = uiState.confirmPassword,
                                onValueChange = viewModel::onConfirmPasswordChanged,
                                label = { Text("Confirm Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Register confirm password input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )

                            if (!uiState.errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = uiState.errorMessage!!,
                                    color = CarePulseRose,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            CarePulsePrimaryButton(
                                text = "Send Verification OTP",
                                onClick = viewModel::sendSignUpOtp,
                                isLoading = uiState.isLoading
                            )
                        } else {
                            OutlinedTextField(
                                value = uiState.otpCode,
                                onValueChange = viewModel::onOtpChanged,
                                label = { Text("6-Digit OTP") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "OTP verification input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )

                            if (!uiState.errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = uiState.errorMessage!!,
                                    color = CarePulseRose,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            CarePulsePrimaryButton(
                                text = "Verify & Create Account",
                                onClick = viewModel::verifyOtpAndRegister,
                                isLoading = uiState.isLoading
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(onClick = viewModel::onEditRegistrationDetails) {
                                    Text("Edit Details", color = subCol)
                                }
                                TextButton(
                                    enabled = !uiState.isLoading,
                                    onClick = viewModel::sendSignUpOtp
                                ) {
                                    Text("Resend OTP", color = accentTeal, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Already have an account? Sign In",
                                color = accentTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterPreview() {
    MediTrackTheme {
        RegisterScreen(onNavigateBack = {}, onRegisterSuccess = {})
    }
}
