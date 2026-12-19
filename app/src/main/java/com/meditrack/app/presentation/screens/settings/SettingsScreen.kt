package com.meditrack.app.presentation.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.CarePulsePrimaryButton
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseRoseLight
import com.meditrack.app.presentation.theme.CarePulseTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onSignedOut: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isCarePulseDark()

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showDobPicker by remember { mutableStateOf(false) }
    var showThemeDropdown by remember { mutableStateOf(false) }
    var showFontSizeDropdown by remember { mutableStateOf(false) }
    var showLeadTimeDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.DataCleared -> snackbarHostState.showSnackbar("All data has been cleared")
                is SettingsEvent.SignedOut -> onSignedOut()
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
            ) {
                CarePulsePageHeader(
                    title = "Settings",
                    rightActionLabel = if (uiState.isLoggedIn) "Log Out" else "Log In",
                    rightActionIcon = if (uiState.isLoggedIn) Icons.AutoMirrored.Filled.Logout else Icons.AutoMirrored.Filled.Login,
                    onRightAction = {
                        if (uiState.isLoggedIn) viewModel.signOut()
                        else onNavigateToLogin()
                    }
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CarePulseGlassCard {
                        Text(
                            text = "ACCOUNT",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = accentTeal
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (uiState.isLoggedIn) {
                            Text(
                                text = "Signed in as ${uiState.email.ifBlank { "CarePulse Member" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = titleCol
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "AI Prescription Scanner, weekly email reports, and out-of-stock alerts are active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = subCol
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            CarePulsePrimaryButton(
                                text = "Log Out",
                                leadingIcon = Icons.AutoMirrored.Filled.Logout,
                                onClick = { viewModel.signOut() }
                            )
                        } else {
                            Text(
                                text = "Guest Mode (Not Signed In)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = titleCol
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Log in or create an account to unlock AI Prescription Scanner, OTP-verified email alerts, and weekly adherence reports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = subCol
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            CarePulsePrimaryButton(
                                text = "Log In / Create Account",
                                leadingIcon = Icons.AutoMirrored.Filled.Login,
                                onClick = onNavigateToLogin
                            )
                        }
                    }

                    CarePulseGlassCard {
                        Text(
                            text = "PROFILE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = accentTeal
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uiState.displayName,
                            onValueChange = viewModel::onDisplayNameChanged,
                            label = { Text("Display Name") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Display name input" },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Box {
                            OutlinedTextField(
                                value = uiState.dateOfBirth?.let {
                                    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(it))
                                } ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Date of Birth") },
                                placeholder = { Text("Select date") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Date of birth selector" },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { showDobPicker = true }
                            )
                        }
                    }

                    CarePulseGlassCard {
                        Text(
                            text = "NOTIFICATIONS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = accentTeal
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reminders Enabled",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = titleCol
                            )
                            Switch(
                                checked = uiState.notificationsEnabled,
                                onCheckedChange = viewModel::onNotificationsEnabledChanged,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = accentTeal
                                ),
                                modifier = Modifier.semantics { contentDescription = "Toggle notifications" }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        ExposedDropdownMenuBox(
                            expanded = showLeadTimeDropdown,
                            onExpandedChange = { showLeadTimeDropdown = it }
                        ) {
                            OutlinedTextField(
                                value = if (uiState.reminderLeadMinutes == 0) "At scheduled time" else "${uiState.reminderLeadMinutes} min before",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Reminder Lead Time") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showLeadTimeDropdown) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .semantics { contentDescription = "Reminder lead time selector" },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            ExposedDropdownMenu(
                                expanded = showLeadTimeDropdown,
                                onDismissRequest = { showLeadTimeDropdown = false }
                            ) {
                                listOf(0, 5, 10, 15).forEach { minutes ->
                                    DropdownMenuItem(
                                        text = { Text(if (minutes == 0) "At scheduled time" else "$minutes min before") },
                                        onClick = {
                                            viewModel.onReminderLeadMinutesChanged(minutes)
                                            showLeadTimeDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    CarePulseGlassCard {
                        Text(
                            text = "APPEARANCE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = accentTeal
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        ExposedDropdownMenuBox(
                            expanded = showThemeDropdown,
                            onExpandedChange = { showThemeDropdown = it }
                        ) {
                            OutlinedTextField(
                                value = when (uiState.themeMode) {
                                    "LIGHT" -> "Light"
                                    "DARK" -> "Dark"
                                    else -> "System Default"
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Theme") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showThemeDropdown) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .semantics { contentDescription = "Theme selector" },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            ExposedDropdownMenu(
                                expanded = showThemeDropdown,
                                onDismissRequest = { showThemeDropdown = false }
                            ) {
                                listOf("LIGHT" to "Light", "DARK" to "Dark", "SYSTEM" to "System Default").forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            viewModel.onThemeModeChanged(value)
                                            showThemeDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        ExposedDropdownMenuBox(
                            expanded = showFontSizeDropdown,
                            onExpandedChange = { showFontSizeDropdown = it }
                        ) {
                            OutlinedTextField(
                                value = when (uiState.fontSize) {
                                    "LARGE" -> "Large"
                                    "EXTRA_LARGE" -> "Extra Large"
                                    else -> "Normal"
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Font Size") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showFontSizeDropdown) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .semantics { contentDescription = "Font size selector" },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            ExposedDropdownMenu(
                                expanded = showFontSizeDropdown,
                                onDismissRequest = { showFontSizeDropdown = false }
                            ) {
                                listOf("NORMAL" to "Normal", "LARGE" to "Large", "EXTRA_LARGE" to "Extra Large").forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            viewModel.onFontSizeChanged(value)
                                            showFontSizeDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    CarePulseGlassCard {
                        Text(
                            text = "ABOUT",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = accentTeal
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "CarePulse Health v1.0.0",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = titleCol
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Smart Medicine Reminder & Dose Tracker",
                            style = MaterialTheme.typography.bodySmall,
                            color = subCol
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Developer: CarePulse Health Team",
                            style = MaterialTheme.typography.bodySmall,
                            color = subCol
                        )
                    }

                    val dangerBg = if (isDark) Color(0xFF3B1B22) else CarePulseRoseLight.copy(alpha = 0.75f)
                    val dangerFg = if (isDark) Color(0xFFFCA5A5) else CarePulseRose
                    val dangerBorder = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFCA5A5)

                    OutlinedButton(
                        onClick = { showClearDataDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 54.dp)
                            .semantics { contentDescription = "Clear all data" },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = dangerBg,
                            contentColor = dangerFg
                        ),
                        border = BorderStroke(1.dp, dangerBorder)
                    ) {
                        Text(
                            text = "Clear All Data",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear All Data?", fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently delete all medicines, dose logs, and settings.") },
            shape = RoundedCornerShape(24.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showClearDataDialog = false
                    }
                ) {
                    Text("Confirm", color = CarePulseRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDobPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = uiState.dateOfBirth)
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onDateOfBirthChanged(pickerState.selectedDateMillis)
                        showDobPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDobPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    SettingsScreen()
}
