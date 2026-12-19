package com.meditrack.app.presentation.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.remote.QuickCommerceSearchResult
import com.meditrack.app.data.remote.QuickCommerceService
import com.meditrack.app.data.repository.AuthRepository
import com.meditrack.app.data.repository.DoseLogRepository
import com.meditrack.app.data.repository.MedicineRepository
import com.meditrack.app.domain.model.DoseLog
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.domain.model.Medicine
import com.meditrack.app.domain.usecase.DeleteMedicineUseCase
import com.meditrack.app.domain.usecase.GetAllMedicinesUseCase
import com.meditrack.app.domain.usecase.LogDoseUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val weekDates: List<LocalDate> = currentWeekDates(),
    val todaySchedule: List<TodayDoseItem> = emptyList(),
    val buyRecommendations: List<Medicine> = emptyList(),
    val takenCount: Int = 0,
    val totalCount: Int = 0,
    val isFutureDate: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = true
)

data class BuySheetUiState(
    val medicine: Medicine? = null,
    val selectedPlatform: String = "PharmEasy",
    val isLoading: Boolean = false,
    val searchResult: QuickCommerceSearchResult? = null
)

data class TodayDoseItem(
    val medicine: Medicine,
    val slots: List<DoseSlot>
)

data class DoseSlot(
    val scheduledTimeMillis: Long,
    val logId: Int? = null,
    val status: DoseStatus = DoseStatus.PENDING,
    val timeString: String = ""
)

private fun currentWeekDates(reference: LocalDate = LocalDate.now()): List<LocalDate> {
    val monday = reference.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..6L).map { monday.plusDays(it) }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getAllMedicinesUseCase: GetAllMedicinesUseCase,
    private val logDoseUseCase: LogDoseUseCase,
    private val deleteMedicineUseCase: DeleteMedicineUseCase,
    private val doseLogRepository: DoseLogRepository,
    private val medicineRepository: MedicineRepository,
    private val authRepository: AuthRepository,
    private val quickCommerceService: QuickCommerceService
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _buySheetState = MutableStateFlow(BuySheetUiState())
    val buySheetState: StateFlow<BuySheetUiState> = _buySheetState.asStateFlow()

    init {
        loadScheduleForSelectedDate()
    }

    fun onDateSelected(date: LocalDate) {
        _selectedDate.value = date
    }

    private fun loadScheduleForSelectedDate() {
        viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val logsFlow = _selectedDate.flatMapLatest { date ->
                val startOfDay = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val endOfDay = date.atTime(23, 59, 59, 999_999_999).atZone(zone).toInstant().toEpochMilli()
                doseLogRepository.getDoseLogsBetween(startOfDay, endOfDay)
            }

            combine(
                getAllMedicinesUseCase(),
                logsFlow,
                _selectedDate,
                authRepository.isLoggedInFlow
            ) { medicines, logs, date, loggedIn ->
                buildSchedule(medicines, logs, date, loggedIn)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun buildSchedule(
        medicines: List<Medicine>,
        dayLogs: List<DoseLog>,
        date: LocalDate,
        isLoggedIn: Boolean
    ): HomeUiState {
        val zone = ZoneId.systemDefault()
        val activeForDate = medicines.filter { med ->
            val start = Instant.ofEpochMilli(med.startDate).atZone(zone).toLocalDate()
            val end = med.endDate?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            !date.isBefore(start) && (end == null || !date.isAfter(end))
        }

        val items = activeForDate.map { medicine ->
            val slots = medicine.scheduledTimes.map { timeStr ->
                try {
                    val parts = timeStr.split(":")
                    val hour = parts[0].toInt()
                    val minute = parts[1].toInt()
                    val scheduledMillis = date.atTime(hour, minute)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()

                    val matchingLog = dayLogs.find {
                        it.medicineId == medicine.id && it.scheduledTime == scheduledMillis
                    }

                    DoseSlot(
                        scheduledTimeMillis = scheduledMillis,
                        logId = matchingLog?.id,
                        status = matchingLog?.status ?: DoseStatus.PENDING,
                        timeString = timeStr
                    )
                } catch (_: Exception) {
                    DoseSlot(
                        scheduledTimeMillis = 0L,
                        timeString = timeStr
                    )
                }
            }

            TodayDoseItem(medicine = medicine, slots = slots)
        }

        val allSlots = items.flatMap { it.slots }
        val takenCount = allSlots.count { it.status == DoseStatus.TAKEN }
        val totalCount = allSlots.size

        val endOfToday = LocalDate.now().atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        val completedTodayIds = items
            .filter { it.slots.isNotEmpty() && it.slots.all { slot -> slot.status == DoseStatus.TAKEN } }
            .map { it.medicine.id }
            .toSet()

        val recommendations = medicines.filter { med ->
            med.remainingStock <= med.refillThreshold ||
                (med.endDate != null && med.endDate <= endOfToday) ||
                med.id in completedTodayIds
        }.sortedWith(
            compareBy<Medicine> { it.remainingStock }
                .thenBy { it.endDate ?: Long.MAX_VALUE }
        )

        return HomeUiState(
            selectedDate = date,
            weekDates = currentWeekDates(),
            todaySchedule = items,
            buyRecommendations = recommendations,
            takenCount = takenCount,
            totalCount = totalCount,
            isFutureDate = date.isAfter(LocalDate.now()),
            isLoggedIn = isLoggedIn,
            isLoading = false
        )
    }

    fun openBuyRecommendations(medicine: Medicine) {
        val platform = _buySheetState.value.selectedPlatform
        loadQuickCommerceResults(medicine, platform)
    }

    fun selectBuyPlatform(platform: String) {
        val medicine = _buySheetState.value.medicine ?: return
        loadQuickCommerceResults(medicine, platform)
    }

    fun dismissBuySheet() {
        _buySheetState.value = BuySheetUiState()
    }

    private fun loadQuickCommerceResults(medicine: Medicine, platform: String) {
        _buySheetState.value = BuySheetUiState(
            medicine = medicine,
            selectedPlatform = platform,
            isLoading = true,
            searchResult = null
        )
        viewModelScope.launch {
            val result = quickCommerceService.searchMedicineToBuy(
                medicineName = medicine.name,
                dosage = medicine.dosage,
                platform = platform
            )
            _buySheetState.value = BuySheetUiState(
                medicine = medicine,
                selectedPlatform = platform,
                isLoading = false,
                searchResult = result
            )
        }
    }

    fun markDose(logId: Int?, medicineId: Int, scheduledTimeMillis: Long, status: DoseStatus) {
        viewModelScope.launch {
            if (logId != null) {
                logDoseUseCase(logId, status, System.currentTimeMillis())
            } else {
                val medicine = _uiState.value.todaySchedule.find { it.medicine.id == medicineId }?.medicine
                if (medicine != null) {
                    val doseLog = DoseLog(
                        medicineId = medicineId,
                        medicineName = medicine.name,
                        scheduledTime = scheduledTimeMillis,
                        loggedTime = if (status == DoseStatus.TAKEN) null else System.currentTimeMillis(),
                        status = if (status == DoseStatus.TAKEN) DoseStatus.PENDING else status
                    )
                    val insertedId = doseLogRepository.insertDoseLog(doseLog)
                    val resolvedId = if (insertedId > 0L) {
                        insertedId.toInt()
                    } else {
                        doseLogRepository.getDoseLogByMedicineAndTime(medicineId, scheduledTimeMillis)?.id
                    }
                    if (resolvedId != null && (status == DoseStatus.TAKEN || insertedId <= 0L)) {
                        logDoseUseCase(resolvedId, status, System.currentTimeMillis())
                    }
                }
            }
        }
    }

    fun revertDose(logId: Int, previousStatus: DoseStatus, medicineId: Int) {
        viewModelScope.launch {
            doseLogRepository.updateDoseStatus(logId, DoseStatus.PENDING, 0L)
            if (previousStatus == DoseStatus.TAKEN) {
                val item = _uiState.value.todaySchedule.find { it.medicine.id == medicineId }
                val medicine = item?.medicine
                if (medicine != null) {
                    val restored = (medicine.remainingStock + 1).coerceAtMost(medicine.totalStock)
                    medicineRepository.updateRemainingStock(medicineId, restored)
                }
            }
        }
    }

    fun deleteMedicine(medicine: Medicine) {
        viewModelScope.launch {
            deleteMedicineUseCase(medicine.id)
        }
    }
}
