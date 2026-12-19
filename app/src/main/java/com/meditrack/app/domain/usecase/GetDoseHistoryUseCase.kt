package com.meditrack.app.domain.usecase

import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.repository.DoseLogRepository
import com.meditrack.app.data.repository.MedicineRepository
import com.meditrack.app.domain.model.DoseLog
import com.meditrack.app.domain.model.DoseStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class GetDoseHistoryUseCase @Inject constructor(
    private val doseLogRepository: DoseLogRepository,
    private val medicineRepository: MedicineRepository,
    private val appPreferences: AppPreferences
) {
    operator fun invoke(
        startTime: Long,
        endTime: Long,
        statusFilter: DoseStatus? = null
    ): Flow<List<DoseLog>> {
        val rawFlow = if (statusFilter != null) {
            doseLogRepository.getDoseLogsByStatus(startTime, endTime, statusFilter)
        } else {
            doseLogRepository.getDoseLogsBetween(startTime, endTime)
        }
        return scopeLogsToUser(rawFlow)
    }

    fun all(): Flow<List<DoseLog>> = scopeLogsToUser(doseLogRepository.getAllDoseLogs())

    private fun scopeLogsToUser(logsFlow: Flow<List<DoseLog>>): Flow<List<DoseLog>> {
        return combine(
            logsFlow,
            medicineRepository.getAllMedicines(),
            appPreferences.state
        ) { logs, medicines, prefs ->
            val email = prefs.loggedInEmail?.trim()?.lowercase()
            if (email.isNullOrBlank()) {
                logs
            } else {
                val allowedIds = medicines
                    .filter { it.ownerEmail == null || it.ownerEmail.equals(email, ignoreCase = true) }
                    .map { it.id }
                    .toSet()
                logs.filter { it.medicineId in allowedIds }
            }
        }
    }
}
