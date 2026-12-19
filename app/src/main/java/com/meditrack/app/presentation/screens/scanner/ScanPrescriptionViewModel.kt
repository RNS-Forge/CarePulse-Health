package com.meditrack.app.presentation.screens.scanner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.remote.PrescriptionScannerService
import com.meditrack.app.data.remote.ScannedMedicineDraft
import com.meditrack.app.data.repository.AuthRepository
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.domain.usecase.AddMedicineUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScanPrescriptionUiState(
    val isLoggedIn: Boolean = false,
    val loggedInEmail: String? = null,
    val selectedImageUri: Uri? = null,
    val isScanning: Boolean = false,
    val isSaving: Boolean = false,
    val rawOcrText: String = "",
    val drafts: List<ScannedMedicineDraft> = emptyList(),
    val extractionMethod: String = "",
    val errorMessage: String? = null
)

sealed class ScanPrescriptionEvent {
    data class MedicinesSaved(val count: Int) : ScanPrescriptionEvent()
}

@HiltViewModel
class ScanPrescriptionViewModel @Inject constructor(
    private val scannerService: PrescriptionScannerService,
    private val addMedicineUseCase: AddMedicineUseCase,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanPrescriptionUiState())
    val uiState: StateFlow<ScanPrescriptionUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ScanPrescriptionEvent>()
    val events: SharedFlow<ScanPrescriptionEvent> = _events.asSharedFlow()

    private val paletteColors = listOf(
        0xFF006D77.toInt(),
        0xFF0D9488.toInt(),
        0xFFE29578.toInt(),
        0xFF2563EB.toInt(),
        0xFF7C3AED.toInt(),
        0xFF059669.toInt()
    )

    init {
        viewModelScope.launch {
            combine(
                authRepository.isLoggedInFlow,
                authRepository.loggedInEmailFlow
            ) { loggedIn, email ->
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = loggedIn,
                    loggedInEmail = email
                )
            }.collect { }
        }
    }

    fun onImageSelected(uri: Uri) {
        _uiState.value = _uiState.value.copy(
            selectedImageUri = uri,
            errorMessage = null,
            drafts = emptyList(),
            rawOcrText = ""
        )
        scanCurrentImage()
    }

    fun scanCurrentImage() {
        val uri = _uiState.value.selectedImageUri ?: return
        viewModelScope.launch {
            if (!authRepository.isLoggedInSync()) {
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = false,
                    errorMessage = "Please sign in first to use AI Prescription Scanner."
                )
                return@launch
            }

            _uiState.value = _uiState.value.copy(
                isScanning = true,
                errorMessage = null
            )

            scannerService.scanPrescription(uri).fold(
                onSuccess = { result ->
                    _uiState.value = _uiState.value.copy(
                        isScanning = false,
                        rawOcrText = result.rawOcrText,
                        drafts = result.medicines,
                        extractionMethod = result.extractionMethod,
                        errorMessage = if (result.medicines.isEmpty()) {
                            "Text was read via OCR, but no medicine pattern matched automatically. Check OCR text below or tap '+ Add Medicine Row'."
                        } else {
                            null
                        }
                    )
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isScanning = false,
                        errorMessage = error.message ?: "Failed to extract medicines from prescription."
                    )
                }
            )
        }
    }

    fun toggleSelection(localId: String) {
        updateDraft(localId) { it.copy(selected = !it.selected) }
    }

    fun addBlankDraft() {
        val blank = ScannedMedicineDraft(
            name = "",
            dosage = "1 tablet",
            frequency = Frequency.ONCE_DAILY,
            scheduledTimes = listOf("08:00"),
            totalStock = 14,
            refillThreshold = 5,
            durationDays = 14,
            notes = ""
        )
        _uiState.value = _uiState.value.copy(
            drafts = _uiState.value.drafts + blank,
            errorMessage = null
        )
    }

    fun updateName(localId: String, name: String) {
        updateDraft(localId) { it.copy(name = name) }
    }

    fun updateDosage(localId: String, dosage: String) {
        updateDraft(localId) { it.copy(dosage = dosage) }
    }

    fun updateFrequency(localId: String, frequency: Frequency) {
        val defaultTimes = when (frequency) {
            Frequency.ONCE_DAILY -> listOf("08:00")
            Frequency.TWICE_DAILY -> listOf("08:00", "20:00")
            Frequency.THREE_TIMES_DAILY -> listOf("08:00", "14:00", "20:00")
            Frequency.CUSTOM -> listOf("08:00")
        }
        updateDraft(localId) { it.copy(frequency = frequency, scheduledTimes = defaultTimes) }
    }

    fun updateTimesCsv(localId: String, csv: String) {
        val list = csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        updateDraft(localId) { it.copy(scheduledTimes = list) }
    }

    fun updateTotalStock(localId: String, stockStr: String) {
        val parsed = stockStr.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 500) ?: 1
        updateDraft(localId) {
            it.copy(
                totalStock = parsed,
                refillThreshold = it.refillThreshold.coerceIn(1, parsed)
            )
        }
    }

    fun updateNotes(localId: String, notes: String) {
        updateDraft(localId) { it.copy(notes = notes) }
    }

    fun saveSelectedMedicines() {
        val selectedDrafts = _uiState.value.drafts.filter { it.selected && it.name.isNotBlank() }
        if (selectedDrafts.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Select at least one medicine to save.")
            return
        }

        viewModelScope.launch {
            if (!authRepository.isLoggedInSync()) {
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = false,
                    errorMessage = "Sign in required before saving scanned prescriptions."
                )
                return@launch
            }

            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val ownerEmail = authRepository.currentEmailSync()

            var savedCount = 0
            selectedDrafts.forEachIndexed { idx, draft ->
                val color = paletteColors[idx % paletteColors.size]
                val medicine = draft.toMedicine(ownerEmail = ownerEmail, color = color)
                val result = addMedicineUseCase(medicine)
                if (result.isSuccess) {
                    savedCount++
                }
            }

            _uiState.value = _uiState.value.copy(isSaving = false)
            if (savedCount > 0) {
                _events.emit(ScanPrescriptionEvent.MedicinesSaved(savedCount))
            } else {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not save medicines. Check names and scheduled times (HH:mm)."
                )
            }
        }
    }

    private fun updateDraft(localId: String, transform: (ScannedMedicineDraft) -> ScannedMedicineDraft) {
        _uiState.value = _uiState.value.copy(
            drafts = _uiState.value.drafts.map { if (it.localId == localId) transform(it) else it }
        )
    }
}
