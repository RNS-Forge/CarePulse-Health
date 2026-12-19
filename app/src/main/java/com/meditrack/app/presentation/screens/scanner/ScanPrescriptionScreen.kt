package com.meditrack.app.presentation.screens.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.data.remote.ScannedMedicineDraft
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.CarePulsePrimaryButton
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseRoseLight
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.CarePulseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ScanPrescriptionScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onSavedComplete: () -> Unit,
    viewModel: ScanPrescriptionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ScanPrescriptionEvent.MedicinesSaved -> {
                    snackbarHostState.showSnackbar("Saved ${event.count} medicine(s) to your CarePulse schedule")
                    onSavedComplete()
                }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            viewModel.onImageSelected(capturedUri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempScanUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.onImageSelected(uri)
        }
    }

    ScanPrescriptionContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onNavigateToLogin = onNavigateToLogin,
        onCapturePhoto = {
            if (!uiState.isLoggedIn) {
                onNavigateToLogin()
                return@ScanPrescriptionContent
            }
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                val uri = createTempScanUri(context)
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        onPickGallery = {
            if (!uiState.isLoggedIn) {
                onNavigateToLogin()
            } else {
                galleryLauncher.launch("image/*")
            }
        },
        onRescan = viewModel::scanCurrentImage,
        onAddBlankDraft = viewModel::addBlankDraft,
        onToggleDraft = viewModel::toggleSelection,
        onUpdateName = viewModel::updateName,
        onUpdateDosage = viewModel::updateDosage,
        onUpdateFrequency = viewModel::updateFrequency,
        onUpdateTimesCsv = viewModel::updateTimesCsv,
        onUpdateStock = viewModel::updateTotalStock,
        onUpdateNotes = viewModel::updateNotes,
        onSaveAll = viewModel::saveSelectedMedicines
    )
}

@Composable
private fun ScanPrescriptionContent(
    uiState: ScanPrescriptionUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onCapturePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onRescan: () -> Unit,
    onAddBlankDraft: () -> Unit,
    onToggleDraft: (String) -> Unit,
    onUpdateName: (String, String) -> Unit,
    onUpdateDosage: (String, String) -> Unit,
    onUpdateFrequency: (String, Frequency) -> Unit,
    onUpdateTimesCsv: (String, String) -> Unit,
    onUpdateStock: (String, String) -> Unit,
    onUpdateNotes: (String, String) -> Unit,
    onSaveAll: () -> Unit
) {
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val context = LocalContext.current

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showRawOcr by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.selectedImageUri) {
        val uri = uiState.selectedImageUri
        previewBitmap = if (uri != null) {
            withContext(Dispatchers.IO) { decodeThumbnail(context, uri) }
        } else {
            null
        }
    }

    LaunchedEffect(uiState.rawOcrText, uiState.drafts.size) {
        if (uiState.rawOcrText.isNotBlank() && uiState.drafts.isEmpty()) {
            showRawOcr = true
        }
    }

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
                    title = "Rx OCR Scanner",
                    onBack = onNavigateBack
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!uiState.isLoggedIn) {
                        CarePulseGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Login required",
                                    tint = accentTeal,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Sign In Required to Scan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = titleCol
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Prescription Scanner uses on-device ML Kit OCR and maps extracted medicines directly to your authenticated CarePulse Health profile.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = subCol
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            CarePulsePrimaryButton(
                                text = "Sign In to Unlock Scanner",
                                onClick = onNavigateToLogin
                            )
                        }
                    } else {
                        CarePulseGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentTeal,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "OFFLINE ON-DEVICE RX SCANNER",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = accentTeal
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Snap or upload a prescription. Works offline using ML Kit Spatial OCR (main) + Clinical Lexicon parser (fallback) for ${uiState.loggedInEmail ?: "your account"}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = subCol
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCapturePhoto,
                                    enabled = !uiState.isScanning && !uiState.isSaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 50.dp)
                                        .semantics { contentDescription = "Capture prescription camera photo" },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.5f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = null,
                                        tint = accentTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Camera", color = accentTeal, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = onPickGallery,
                                    enabled = !uiState.isScanning && !uiState.isSaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 50.dp)
                                        .semantics { contentDescription = "Upload prescription from gallery" },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.5f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = null,
                                        tint = accentTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gallery", color = accentTeal, fontWeight = FontWeight.Bold)
                                }
                            }

                            previewBitmap?.let { bmp ->
                                Spacer(modifier = Modifier.height(14.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Selected prescription image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, accentTeal.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                )
                                if (!uiState.isScanning) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = onRescan) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Re-run OCR Scan")
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.isScanning) {
                            CarePulseGlassCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = accentTeal,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Scanning Prescription...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = titleCol
                                        )
                                        Text(
                                            text = "Running on-device ML Kit OCR + clinical parser",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subCol
                                        )
                                    }
                                }
                            }
                        }

                        uiState.errorMessage?.let { err ->
                            val errBg = if (isDark) Color(0xFF3B1B22) else CarePulseRoseLight.copy(alpha = 0.85f)
                            val errFg = if (isDark) Color(0xFFFCA5A5) else CarePulseRose
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(errBg)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = errFg
                                )
                            }
                        }

                        if (uiState.rawOcrText.isNotBlank()) {
                            CarePulseGlassCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showRawOcr = !showRawOcr },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "OCR TRANSCRIPTION",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentTeal
                                    )
                                    Text(
                                        text = if (showRawOcr) "Hide" else "View",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentTeal
                                    )
                                }
                                if (showRawOcr) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = uiState.rawOcrText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subCol
                                    )
                                }
                            }
                        }

                        if (uiState.drafts.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Extracted Medicines (${uiState.drafts.count { it.selected }})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = titleCol
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = CarePulseEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = uiState.extractionMethod.ifBlank { "DB Mapped" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CarePulseEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            uiState.drafts.forEach { draft ->
                                ScannedMedicineDraftCard(
                                    draft = draft,
                                    onToggle = { onToggleDraft(draft.localId) },
                                    onUpdateName = { onUpdateName(draft.localId, it) },
                                    onUpdateDosage = { onUpdateDosage(draft.localId, it) },
                                    onUpdateFrequency = { onUpdateFrequency(draft.localId, it) },
                                    onUpdateTimesCsv = { onUpdateTimesCsv(draft.localId, it) },
                                    onUpdateStock = { onUpdateStock(draft.localId, it) },
                                    onUpdateNotes = { onUpdateNotes(draft.localId, it) }
                                )
                            }

                            OutlinedButton(
                                onClick = onAddBlankDraft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.4f))
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = accentTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Another Medicine Row", color = accentTeal, fontWeight = FontWeight.Bold)
                            }

                            val selectedCount = uiState.drafts.count { it.selected && it.name.isNotBlank() }
                            CarePulsePrimaryButton(
                                text = "Save $selectedCount Medicine(s) to Schedule",
                                onClick = onSaveAll,
                                enabled = selectedCount > 0,
                                isLoading = uiState.isSaving
                            )
                        } else if (uiState.rawOcrText.isNotBlank()) {
                            OutlinedButton(
                                onClick = onAddBlankDraft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.4f))
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = accentTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Medicine Row from OCR", color = accentTeal, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScannedMedicineDraftCard(
    draft: ScannedMedicineDraft,
    onToggle: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateDosage: (String) -> Unit,
    onUpdateFrequency: (Frequency) -> Unit,
    onUpdateTimesCsv: (String) -> Unit,
    onUpdateStock: (String) -> Unit,
    onUpdateNotes: (String) -> Unit
) {
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentTeal,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        focusedLabelColor = accentTeal
    )

    CarePulseGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = draft.selected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = accentTeal)
            )
            Text(
                text = draft.name.ifBlank { "Unnamed Medicine" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = titleCol,
                modifier = Modifier.weight(1f)
            )
        }

        if (draft.selected) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = onUpdateName,
                    label = { Text("Medicine Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = draft.dosage,
                    onValueChange = onUpdateDosage,
                    label = { Text("Dosage") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Frequency.entries.forEach { freq ->
                    val selected = draft.frequency == freq
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateFrequency(freq) },
                        label = { Text(freq.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentTeal.copy(alpha = 0.16f),
                            selectedLabelColor = accentTeal
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.scheduledTimes.joinToString(", "),
                    onValueChange = onUpdateTimesCsv,
                    label = { Text("Times (HH:mm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = draft.totalStock.toString(),
                    onValueChange = onUpdateStock,
                    label = { Text("Stock") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.notes,
                onValueChange = onUpdateNotes,
                label = { Text("Notes / Meal Instructions") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun createTempScanUri(context: Context): Uri {
    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
    val photoFile = File(scanDir, "rx_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}

private fun decodeThumbnail(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }.getOrNull()
}

@Preview(showBackground = true)
@Composable
private fun ScanPrescriptionLoggedInPreview() {
    CarePulseTheme {
        ScanPrescriptionContent(
            uiState = ScanPrescriptionUiState(
                isLoggedIn = true,
                loggedInEmail = "sanjay@carepulse.health",
                drafts = listOf(
                    ScannedMedicineDraft(
                        name = "Amoxicillin",
                        dosage = "500 mg",
                        frequency = Frequency.TWICE_DAILY,
                        scheduledTimes = listOf("08:00", "20:00"),
                        totalStock = 14,
                        notes = "After food"
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onNavigateBack = {},
            onNavigateToLogin = {},
            onCapturePhoto = {},
            onPickGallery = {},
            onRescan = {},
            onAddBlankDraft = {},
            onToggleDraft = {},
            onUpdateName = { _, _ -> },
            onUpdateDosage = { _, _ -> },
            onUpdateFrequency = { _, _ -> },
            onUpdateTimesCsv = { _, _ -> },
            onUpdateStock = { _, _ -> },
            onUpdateNotes = { _, _ -> },
            onSaveAll = {}
        )
    }
}
