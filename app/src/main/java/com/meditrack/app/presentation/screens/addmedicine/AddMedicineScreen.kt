package com.meditrack.app.presentation.screens.addmedicine

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.alarm.AlarmToneCatalog
import com.meditrack.app.alarm.AlarmTonePlayer
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.CarePulsePrimaryButton
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseAmber
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.CarePulseTheme
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

val cardColors = listOf(
    0xFF006D77.toInt(),
    0xFF0D9488.toInt(),
    0xFFE29578.toInt(),
    0xFF1954A3.toInt(),
    0xFF7B1FA2.toInt(),
    0xFFC62828.toInt(),
    0xFF00838F.toInt(),
    0xFF37474F.toInt()
)

private fun formatToAmPm(time24: String): String {
    return runCatching {
        val input = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
        val output = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        LocalTime.parse(time24, input).format(output)
    }.getOrElse { time24 }
}

private fun frequencyShortLabel(freq: Frequency): String = when (freq) {
    Frequency.ONCE_DAILY -> "Once"
    Frequency.TWICE_DAILY -> "Twice"
    Frequency.THREE_TIMES_DAILY -> "3x Daily"
    Frequency.CUSTOM -> "Custom"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicineScreen(
    onNavigateBack: () -> Unit,
    onScanPrescription: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    viewModel: AddMedicineViewModel = hiltViewModel()
) {
    val formState by viewModel.formState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val isDark = isCarePulseDark()

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showTonePickerSheet by remember { mutableStateOf(false) }
    var previewingToneId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            AlarmTonePlayer.stop()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.saveResult.collect { result ->
            when (result) {
                is SaveResult.Success -> onNavigateBack()
                is SaveResult.Error -> snackbarHostState.showSnackbar(result.message)
            }
        }
    }

    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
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
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CarePulsePageHeader(
                    title = if (formState.isEditing) "Edit Medicine" else "Add Medicine",
                    onBack = onNavigateBack
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!formState.isEditing) {
                        CarePulseGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (formState.isLoggedIn) Icons.Filled.AutoAwesome else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = accentTeal
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Prescription Scanner",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = titleCol
                                    )
                                    Text(
                                        text = if (formState.isLoggedIn) {
                                            "Auto-fill medicines, dosages & schedule from an Rx photo"
                                        } else {
                                            "Sign in to unlock AI prescription OCR auto-entry"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subCol
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (formState.isLoggedIn) onScanPrescription()
                                        else onNavigateToLogin()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (formState.isLoggedIn) Icons.Filled.DocumentScanner else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = accentTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (formState.isLoggedIn) "Scan Rx" else "Sign In",
                                        color = accentTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Card 1: Medicine Details
                    CarePulseGlassCard {
                        Text(
                            text = "Medicine Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = accentTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = formState.name,
                            onValueChange = viewModel::onNameChanged,
                            label = { Text("Medicine Name") },
                            placeholder = { Text("e.g., Metformin 500mg") },
                            isError = formState.nameError != null,
                            supportingText = formState.nameError?.let { { Text(it) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Medicine name input" },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = formState.dosage,
                            onValueChange = viewModel::onDosageChanged,
                            label = { Text("Dosage") },
                            placeholder = { Text("e.g., 1 tablet after meal") },
                            isError = formState.dosageError != null,
                            supportingText = formState.dosageError?.let { { Text(it) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Dosage input" },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Label Color",
                            style = MaterialTheme.typography.labelLarge,
                            color = subCol
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            cardColors.forEach { color ->
                                val isSelected = formState.color == color
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(color))
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(3.dp, titleCol, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { viewModel.onColorSelected(color) }
                                        .semantics { contentDescription = "Color option" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Card 2: Schedule & Frequency
                    CarePulseGlassCard {
                        Text(
                            text = "Schedule & Frequency",
                            style = MaterialTheme.typography.titleMedium,
                            color = accentTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Frequency.entries.forEach { freq ->
                                val selected = formState.frequency == freq
                                val pillBg = if (selected) {
                                    if (isDark) CarePulseCyan else CarePulseTeal
                                } else {
                                    if (isDark) Color(0xFF0A2338) else Color(0xFFF1F5F9)
                                }
                                val pillFg = if (selected) {
                                    if (isDark) CarePulseNavy else Color.White
                                } else {
                                    subCol
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(pillBg)
                                        .clickable { viewModel.onFrequencyChanged(freq) }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .semantics { contentDescription = "${freq.displayName} frequency" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = frequencyShortLabel(freq),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = pillFg,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Scheduled Times",
                            style = MaterialTheme.typography.labelLarge,
                            color = subCol
                        )
                        if (formState.timesError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formState.timesError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            formState.scheduledTimes.forEachIndexed { index, time ->
                                val slotBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else Color(0xFFEAF4F4)
                                val slotBorder = if (isDark) CarePulseCyan.copy(alpha = 0.30f) else CarePulseTeal.copy(alpha = 0.28f)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(slotBg)
                                            .border(1.dp, slotBorder, RoundedCornerShape(16.dp))
                                            .clickable {
                                                val parts = time.split(":")
                                                val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
                                                val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, m ->
                                                        viewModel.onTimeUpdated(index, "%02d:%02d".format(h, m))
                                                    },
                                                    hour,
                                                    minute,
                                                    false
                                                ).show()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .semantics { contentDescription = "Time slot ${index + 1}" },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccessTime,
                                            contentDescription = null,
                                            tint = accentTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = formatToAmPm(time),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentTeal
                                        )
                                    }

                                    if (formState.scheduledTimes.size > 1) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        IconButton(
                                            onClick = { viewModel.onTimeRemoved(index) },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .semantics { contentDescription = "Remove time slot" }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = subCol
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (formState.frequency == Frequency.CUSTOM && formState.scheduledTimes.size < 6) {
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            val millis = LocalDate.now()
                                                .atTime(h, m)
                                                .atZone(ZoneId.systemDefault())
                                                .toInstant()
                                                .toEpochMilli()
                                            viewModel.onTimeAdded(millis)
                                        },
                                        12,
                                        0,
                                        false
                                    ).show()
                                },
                                modifier = Modifier.semantics { contentDescription = "Add time slot" }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = accentTeal)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Time", color = accentTeal, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val selectedTone = remember(formState.alarmTone) {
                            AlarmToneCatalog.findById(formState.alarmTone)
                        }
                        val toneBg = if (isDark) CarePulseCyan.copy(alpha = 0.12f) else Color(0xFFEAF4F4)
                        val toneBorder = if (isDark) CarePulseCyan.copy(alpha = 0.28f) else CarePulseTeal.copy(alpha = 0.24f)

                        Text(
                            text = "Alarm Tone",
                            style = MaterialTheme.typography.labelLarge,
                            color = subCol
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(toneBg)
                                .border(1.dp, toneBorder, RoundedCornerShape(16.dp))
                                .clickable { showTonePickerSheet = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .semantics { contentDescription = "Choose alarm tone" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = accentTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedTone.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = titleCol
                                )
                                Text(
                                    text = "${selectedTone.category} • ${selectedTone.subtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subCol,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (previewingToneId == selectedTone.id) {
                                        AlarmTonePlayer.stop()
                                        previewingToneId = null
                                    } else {
                                        previewingToneId = selectedTone.id
                                        AlarmTonePlayer.playPreview(context, selectedTone.id) {
                                            previewingToneId = null
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .semantics { contentDescription = "Preview selected alarm tone" }
                            ) {
                                Icon(
                                    imageVector = if (previewingToneId == selectedTone.id) {
                                        Icons.Filled.Stop
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = "Preview tone",
                                    tint = accentTeal
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Box {
                            OutlinedTextField(
                                value = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                                    .format(Date(formState.startDate)),
                                onValueChange = {},
                                label = { Text("Start Date") },
                                readOnly = true,
                                trailingIcon = {
                                    Icon(Icons.Default.DateRange, contentDescription = "Pick start date")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Start date" },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { showStartDatePicker = true }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Has End Date",
                                style = MaterialTheme.typography.bodyLarge,
                                color = titleCol
                            )
                            Switch(
                                checked = formState.hasEndDate,
                                onCheckedChange = viewModel::onHasEndDateChanged,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = accentTeal
                                ),
                                modifier = Modifier.semantics { contentDescription = "Toggle end date" }
                            )
                        }

                        if (formState.hasEndDate) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box {
                                OutlinedTextField(
                                    value = formState.endDate?.let {
                                        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(it))
                                    } ?: "",
                                    onValueChange = {},
                                    label = { Text("End Date") },
                                    readOnly = true,
                                    trailingIcon = {
                                        Icon(Icons.Default.DateRange, contentDescription = "Pick end date")
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentDescription = "End date" },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { showEndDatePicker = true }
                                )
                            }
                        }
                    }

                    // Card 3: Inventory & Notes
                    CarePulseGlassCard {
                        Text(
                            text = "Inventory & Notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = accentTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = formState.totalStock.toString(),
                                onValueChange = { viewModel.onStockChanged(it.toIntOrNull() ?: 0) },
                                label = { Text("Total Stock") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { contentDescription = "Total stock input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )

                            OutlinedTextField(
                                value = formState.refillThreshold.toString(),
                                onValueChange = { viewModel.onRefillThresholdChanged(it.toIntOrNull() ?: 5) },
                                label = { Text("Refill Alert At") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { contentDescription = "Refill threshold input" },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = formState.notes,
                            onValueChange = viewModel::onNotesChanged,
                            label = { Text("Doctor's Notes") },
                            placeholder = { Text("Optional notes or instructions") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .semantics { contentDescription = "Notes input" },
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors
                        )
                    }

                    CarePulsePrimaryButton(
                        text = if (formState.isEditing) "Update Medicine" else "Save Medicine",
                        onClick = viewModel::saveMedicine,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = formState.startDate)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { viewModel.onStartDateChanged(it) }
                    showStartDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEndDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = formState.endDate ?: formState.startDate
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { viewModel.onEndDateChanged(it) }
                    showEndDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTonePickerSheet) {
        val toneSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                AlarmTonePlayer.stop()
                previewingToneId = null
                showTonePickerSheet = false
            },
            sheetState = toneSheetState,
            containerColor = if (isDark) Color(0xFF0A2338) else Color(0xFFF8F9FA)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose Alarm Tone",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleCol
                )
                Text(
                    text = "Tap any of the 10 curated CarePulse tones to assign it, or press play to preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = subCol
                )
                Spacer(modifier = Modifier.height(4.dp))

                AlarmToneCatalog.tones.forEach { tone ->
                    val isSelected = formState.alarmTone == tone.id
                    val isPlaying = previewingToneId == tone.id
                    val rowBg = if (isSelected) {
                        accentTeal.copy(alpha = if (isDark) 0.18f else 0.12f)
                    } else if (isDark) {
                        Color(0xFF132F4C)
                    } else {
                        Color.White
                    }
                    val rowBorder = if (isSelected) {
                        accentTeal
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    }
                    val badgeCol = when (tone.category) {
                        "Gentle" -> CarePulseEmerald
                        "Priority" -> CarePulseAmber
                        else -> accentTeal
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(rowBg)
                            .border(1.dp, rowBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                viewModel.onAlarmToneSelected(tone.id)
                                AlarmTonePlayer.stop()
                                previewingToneId = null
                                showTonePickerSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .semantics { contentDescription = "Select ${tone.name} alarm tone" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.Check else Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = if (isSelected) accentTeal else subCol,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tone.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = titleCol
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tone.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeCol
                                )
                            }
                            Text(
                                text = tone.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = subCol
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isPlaying) {
                                    AlarmTonePlayer.stop()
                                    previewingToneId = null
                                } else {
                                    previewingToneId = tone.id
                                    AlarmTonePlayer.playPreview(context, tone.id) {
                                        previewingToneId = null
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Preview ${tone.name}" }
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Stop preview" else "Play preview",
                                tint = accentTeal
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
private fun AddMedicineScreenPreview() {
    CarePulseTheme {
        AddMedicineScreen(onNavigateBack = {})
    }
}
